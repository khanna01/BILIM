package com.ssafy.bilim.item.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.mapper.ItemMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TranslationStore {
    private static final List<String> LANGUAGES = List.of("ko", "en", "ja", "zh-CN");
    private final JdbcTemplate db;
    private final ItemMapper items;

    public record Text(String name, String description) {}
    public record Entry(long sourceVersion, long revision, String state, boolean manual, Text text) {}
    public record Job(long id, String locale, long version, long revision, Text source, String sourceLocale) {}

    // 원문 저장 트랜잭션에서 작업도 함께 기록한다. 교정본은 번역 당시 버전과 내용을 보존한다.
    public void enqueue(Item item) {
        for (String locale : LANGUAGES) {
            if (locale.equals(item.getSourceLocale())) continue;
            db.update("""
                    INSERT INTO item_translations(item_id,locale,source_version,state) VALUES (?,?,?,'PENDING')
                    ON DUPLICATE KEY UPDATE revision=revision+1,
                      state=IF(manual,'REVIEW','PENDING'), source_version=IF(manual,source_version,?)
                    """, item.getId(), locale, item.getSourceVersion(), item.getSourceVersion());
        }
    }

    public List<String> needsReview(long id) {
        return db.queryForList("SELECT locale FROM item_translations WHERE item_id=? AND state='REVIEW'",
                String.class, id);
    }

    public Item source(long id, String locale) {
        Item item = items.findById(id);
        if (item == null) throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        if (!LANGUAGES.contains(locale) || locale.equals(item.getSourceLocale()))
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        return item;
    }

    @Transactional(readOnly = true)
    public Entry read(long id, String locale) {
        Item item = source(id, locale);
        return db.query("""
                SELECT revision,state,manual,name,description FROM item_translations WHERE item_id=? AND locale=?
                """, rs -> {
            long version = item.getSourceVersion();
            if (!rs.next()) return new Entry(version, 0, "EMPTY", false, new Text("", ""));
            boolean editable = rs.getBoolean("manual") || "READY".equals(rs.getString("state"));
            return new Entry(version, rs.getLong("revision"), rs.getString("state"), rs.getBoolean("manual"),
                    editable ? new Text(rs.getString("name"), rs.getString("description")) : new Text("", ""));
        }, id, locale);
    }

    @Transactional
    public Entry save(long id, String locale, long version, long revision, Text text, boolean autoUpdate) {
        Item item = items.findByIdForUpdate(id);
        if (item == null) throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        if (item.getSourceVersion() != version) throw new BusinessException(ErrorCode.TRANSLATION_CONFLICT);
        Entry current = read(id, locale);
        if (current.revision() != revision) throw new BusinessException(ErrorCode.TRANSLATION_CONFLICT);
        if (hasDescription(item.getDescription()) && !hasDescription(text.description()))
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        boolean manual = !autoUpdate;
        if (revision == 0) {
            db.update("""
                    INSERT INTO item_translations(item_id,locale,source_version,name,description,manual,state)
                    VALUES(?,?,?,?,?,?,'READY')
                    """, id, locale, version, text.name(), text.description(), manual);
        } else if (db.update("""
                UPDATE item_translations SET name=?,description=?,source_version=?,manual=?,
                    state='READY',revision=revision+1 WHERE item_id=? AND locale=? AND revision=?
                """, text.name(), text.description(), version, manual, id, locale, revision) != 1) {
            throw new BusinessException(ErrorCode.TRANSLATION_CONFLICT);
        }
        return new Entry(version, revision + 1, "READY", manual, text);
    }

    static boolean hasDescription(String value) {
        return value != null && !value.isBlank();
    }

    public List<Job> next() {
        return db.query("""
                SELECT i.id,t.locale,i.source_version,t.revision,i.name,i.description,i.source_locale
                FROM item_translations t JOIN items i ON i.id=t.item_id AND i.source_version=t.source_version
                WHERE t.state='PENDING' AND t.manual=FALSE ORDER BY t.updated_at,t.item_id,t.locale LIMIT 1
                """, (rs, index) -> new Job(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getLong(4),
                        new Text(rs.getString(5), rs.getString(6)), rs.getString(7)));
    }

    // 늦게 도착한 응답은 원문 변경·관리자 저장·다른 작업 완료 후 모두 무시한다.
    public int finish(Job job, Text result) {
        return db.update("""
                UPDATE item_translations SET name=?,description=?,state=?,revision=revision+1
                WHERE item_id=? AND locale=? AND source_version=? AND revision=? AND manual=FALSE AND state='PENDING'
                """, result == null ? null : result.name(), result == null ? null : result.description(),
                result == null ? "FAILED" : "READY", job.id(), job.locale(), job.version(), job.revision());
    }
}
