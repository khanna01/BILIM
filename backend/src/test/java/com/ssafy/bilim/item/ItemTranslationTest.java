package com.ssafy.bilim.item;

import com.ssafy.bilim.ai.client.AiClient;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.item.dto.UpdateItemRequest;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.item.service.ItemService;
import com.ssafy.bilim.item.service.ItemTranslator;
import com.ssafy.bilim.item.service.TranslationStore;
import com.ssafy.bilim.item.service.TranslationStore.Text;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "bilim.translations.enabled=false")
@AutoConfigureMockMvc
@Transactional
class ItemTranslationTest {
    @Autowired JdbcTemplate db;
    @Autowired ItemMapper mapper;
    @Autowired TranslationStore store;
    @Autowired ItemService service;
    @Autowired ObjectMapper json;
    @Autowired MockMvc mvc;
    long id;
    String tag = UUID.randomUUID().toString();

    @BeforeEach
    void setup() {
        db.update("INSERT INTO items(name,description,management_code,status) VALUES ('카메라','방수 안 됨',?,'AVAILABLE')", tag);
        id = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        store.enqueue(mapper.findById(id));
    }

    private TranslationStore.Job job() {
        var item = mapper.findById(id);
        return new TranslationStore.Job(id, "en", item.getSourceVersion(), store.read(id, "en").revision(),
                new Text(item.getName(), item.getDescription()), "ko");
    }

    @Test
    void registeringJapaneseQueuesOnlyOtherLanguages() {
        db.update("INSERT INTO members(email,name,role) VALUES (?, '관리자', 'ADMIN')", tag + "@example.com");
        Long actor = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        var input = json.readValue("""
                {"sourceLocale":"ja","name":"カメラ","managementCode":"NEW-%s","status":"AVAILABLE"}
                """.formatted(tag), com.ssafy.bilim.item.dto.CreateItemRequest.class);
        var registered = service.register(input, actor);
        assertEquals("ja", registered.sourceLocale());
        assertEquals(java.util.List.of("en", "ko", "zh-CN"), db.queryForList(
                "SELECT locale FROM item_translations WHERE item_id=? ORDER BY locale", String.class, registered.id()));
        assertEquals("カメラ", service.getItem(registered.id(), "ko").name());
        assertThrows(BusinessException.class, () -> store.read(registered.id(), "ja"));
    }

    @Test
    void pendingFailedAndStaleFallBackToSource() {
        var old = job();
        assertEquals("카메라", service.getItem(id, "en").name());
        assertEquals(1, store.finish(old, null));
        assertEquals("FAILED", store.read(id, "en").state());
        assertEquals("카메라", service.getItem(id, "en").name());
        update("카메라", "공구");
        assertEquals("FAILED", store.read(id, "en").state());
        update("카메라2", "공구");
        assertEquals("PENDING", store.read(id, "en").state());
        assertEquals(0, store.finish(old, new Text("old", "old")));
        assertEquals("카메라2", service.getItem(id, "en").name());
    }

    private void update(String name, String category) {
        var request = json.readValue(json.writeValueAsString(java.util.Map.of(
                "name", name, "categoryName", category, "description", "방수 안 됨")), UpdateItemRequest.class);
        service.update(id, request);
    }

    @Test
    void manualCorrectionSurvivesLateWorkAndSourceEdits() {
        var pending = job();
        Text corrected = new Text("Camera", "Not waterproof");
        store.save(id, "en", 1, pending.revision(), corrected);
        assertEquals(0, store.finish(pending, new Text("late", "late")));
        assertEquals("Camera", service.getItem(id, "en").name());
        assertEquals("카메라", service.getItem(id, "ja").name());
        update("새 카메라", "기타");
        var review = store.read(id, "en");
        assertEquals("REVIEW", review.state());
        assertEquals(java.util.List.of("en"), store.needsReview(id));
        assertEquals(corrected, review.text());
        assertEquals("새 카메라", service.getItem(id, "en").name());
        assertThrows(BusinessException.class, () -> store.save(id, "en", 1, review.revision(), corrected));
        store.save(id, "en", 2, review.revision(), corrected);
        assertEquals("Camera", service.getItem(id, "en").name());
        assertThrows(BusinessException.class, () -> store.save(id, "en", 2, review.revision(), corrected));
    }

    @Test
    void translatedSearchAndOriginalDetail() throws Exception {
        String keyword = "Camera-" + tag;
        assertEquals(1, store.finish(job(), new Text(keyword, "Not waterproof")));
        mvc.perform(get("/api/v1/items").param("locale", "en").param("keyword", keyword)
                .param("sort", "name").with(user("tester").roles("MEMBER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].name").value(keyword));
        mvc.perform(get("/api/v1/items/{id}", id).param("locale", "en").with(user("tester").roles("MEMBER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.original.name").value("카메라"))
                .andExpect(jsonPath("$.description").value("Not waterproof"));
        mvc.perform(get("/api/v1/admin/items/{id}/translations/en", id).with(user("tester").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aiDraftDoesNotChangeDatabaseOrOmitWarnings() {
        var client = mock(AiClient.class);
        when(client.generate(any())).thenReturn("{\"name\":\"Camera\",\"description\":\"Keep dry\"}",
                "{\"name\":\"Camera\"}", "bad");
        var translator = new ItemTranslator(client, json);
        assertEquals("Keep dry", translator.translate(job().source(), "ko", "en").description());
        verify(client).generate(argThat(request -> request.backupAllowed() && request.jpegImage() == null));
        assertEquals("PENDING", store.read(id, "en").state());
        for (int i = 0; i < 2; i++) {
            assertThrows(BusinessException.class, () -> translator.translate(job().source(), "ko", "en"));
        }
    }
}
