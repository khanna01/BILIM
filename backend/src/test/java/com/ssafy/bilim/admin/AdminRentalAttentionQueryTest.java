package com.ssafy.bilim.admin;

import com.ssafy.bilim.admin.service.AdminRentalAttentionQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static com.ssafy.bilim.rentalattention.domain.AttentionType.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AdminRentalAttentionQueryTest {
    private static final LocalDateTime AT = LocalDateTime.of(2099, 12, 20, 0, 0, 0, 123456000);
    @Autowired JdbcTemplate db;
    @Autowired AdminRentalAttentionQueryService queries;

    // 같은 테스트 트랜잭션에서 Batch 실행 이력과 집계 데이터를 만들고 모두 롤백한다.
    private void record(long id, LocalDateTime at, int hours, String status) {
        db.update("INSERT INTO BATCH_JOB_INSTANCE(JOB_INSTANCE_ID, JOB_NAME, JOB_KEY) VALUES (?, ?, ?)",
                id, "rentalAttentionJob", UUID.randomUUID().toString().replace("-", ""));
        db.update("""
                INSERT INTO BATCH_JOB_EXECUTION(JOB_EXECUTION_ID, JOB_INSTANCE_ID, CREATE_TIME, STATUS)
                VALUES (?, ?, NOW(), ?)
                """, id, id, status);
        db.update("""
                INSERT INTO BATCH_JOB_EXECUTION_PARAMS
                    (JOB_EXECUTION_ID, PARAMETER_NAME, PARAMETER_TYPE, PARAMETER_VALUE, IDENTIFYING)
                VALUES (?, 'snapshotAt', 'java.time.LocalDateTime', ?, 'Y'),
                       (?, 'dueSoonHours', 'java.lang.Long', ?, 'N')
                """, id, at.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), id, String.valueOf(hours));
    }

    private long add(long memberId, int hours) {
        var fixture = new RentalFixture(db, AT);
        long id = fixture.rental(memberId, "우산", AT.plusHours(hours));
        db.update("""
                INSERT INTO rental_attention_snapshots
                    (snapshot_at, rental_id, attention_type, due_at_snapshot, evaluated_at)
                VALUES (?, ?, ?, ?, ?)
                """, AT, id, hours < 0 ? "OVERDUE" : "DUE_SOON", AT.plusHours(hours), AT);
        return id;
    }

    @Test
    void latestSuccessUsesCutoffThenExecutionIdAndStablePages() {
        record(-4, AT, 6, "COMPLETED");
        record(-3, AT, 12, "COMPLETED");
        record(-2, AT.minusDays(1), 2, "COMPLETED");
        record(-1, AT.plusDays(1), 24, "FAILED");
        var fixture = new RentalFixture(db, AT);
        var member = fixture.member("테스트 회원");
        long overdue = add(member, -1);
        long first = add(member, 3);
        long second = add(member, 3);
        new RentalFixture(db, AT.plusHours(1)).complete(overdue, AT);

        var summary = queries.summary();
        assertEquals(AT, summary.snapshotAt());
        assertEquals(12, summary.dueSoonHours());
        assertEquals(1, summary.overdueCount());
        assertEquals(2, summary.dueSoonCount());
        var all = queries.list(null, new PageQuery(1, 20));
        assertEquals(3, all.total());
        assertEquals(AT, all.snapshotAt());
        assertEquals(overdue, all.items().getFirst().rentalId());
        var late = queries.list(OVERDUE, new PageQuery(1, 1));
        assertEquals(1, late.total());
        assertEquals(OVERDUE, late.items().getFirst().attentionType());
        assertEquals("테스트 회원", late.items().getFirst().memberName());
        assertEquals(AT.minusHours(1), late.items().getFirst().dueAt());
        assertEquals(AT, late.items().getFirst().evaluatedAt());
        assertEquals(first, queries.list(DUE_SOON, new PageQuery(1, 1)).items().getFirst().rentalId());
        var next = queries.list(DUE_SOON, new PageQuery(2, 1));
        assertEquals(second, next.items().getFirst().rentalId());
        assertEquals(2, next.total());
        assertTrue(queries.list(DUE_SOON, new PageQuery(3, 1)).items().isEmpty());
    }

    @Test
    void emptySuccessDoesNotFallBackToPreviousResults() {
        record(-2, AT, 24, "COMPLETED");
        add(new RentalFixture(db, AT).member("테스트 회원"), -1);
        var next = AT.plusDays(1).withNano(0);
        record(-1, next, 6, "COMPLETED");
        var summary = queries.summary();
        assertEquals(next, summary.snapshotAt());
        assertEquals(6, summary.dueSoonHours());
        assertEquals(0, summary.overdueCount());
        var page = queries.list(null, new PageQuery(1, 20));
        assertEquals(next, page.snapshotAt());
        assertTrue(page.items().isEmpty());
        assertEquals(0, page.total());
    }
}
