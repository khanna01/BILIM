package com.ssafy.bilim.rentalqueue;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 주기적으로 도는 작업자가 접수를 볼 수 있어야 하므로 테스트 트랜잭션 없이 실제로 커밋하고, 끝나면 지운다.
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class RentalQueueApiTest {
    private static final String QUEUE = "/api/v1/rentals/queue";
    private static final String PAST = "{\"availableFrom\":\"2026-12-01T09:00:00+09:00\"}";
    private static final String FUTURE = "{\"availableFrom\":\"2099-01-01T09:00:00+09:00\"}";

    @Autowired MockMvc mvc;
    @Autowired LoginSessionService sessions;
    @Autowired JwtTokenProvider jwt;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    private final String code = "QUEUE-" + UUID.randomUUID();
    private long itemId;
    private String openTime;
    private String admin;
    private String member;
    private String other;

    @BeforeEach
    void commitFixture() {
        db.update("INSERT INTO items(name,management_code) VALUES (?,?)", "쿠폰 " + code, code);
        itemId = db.queryForObject("SELECT id FROM items WHERE management_code=?", Long.class, code);
        openTime = "/api/v1/admin/items/" + itemId + "/available-from";
        admin = login("ADMIN", "a");
        member = login("MEMBER", "b");
        other = login("MEMBER", "c");
    }

    @AfterEach
    void removeFixture() {
        db.update("DELETE FROM item_status_history WHERE item_id=?", itemId);
        db.update("DELETE FROM rental_queue WHERE item_id=?", itemId);
        db.update("DELETE FROM rentals WHERE item_id=?", itemId);
        db.update("DELETE FROM items WHERE id=?", itemId);
        String mine = "SELECT id FROM members WHERE email LIKE '" + code + "%'";
        db.update("DELETE FROM refresh_sessions WHERE member_id IN (" + mine + ")");
        db.update("DELETE FROM members WHERE email LIKE ?", code + "%");
    }

    private String login(String role, String name) {
        String email = code + name + "@example.com";
        db.update("INSERT INTO members(email,name,role) VALUES (?,'회원',?)", email, role);
        long id = db.queryForObject("SELECT id FROM members WHERE email=?", Long.class, email);
        return "Bearer " + jwt.createAccessToken(id, sessions.createSession(id).sessionId());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        return mvc.perform(request.header("Authorization", token).contentType("application/json").content(body));
    }

    private ResultActions apply(String token) throws Exception {
        return send(post(QUEUE), token, rentalBody(1));
    }

    private ResultActions myEntry(String token) throws Exception {
        return mvc.perform(get(QUEUE).param("itemId", String.valueOf(itemId)).header("Authorization", token));
    }

    private String rentalBody(int days) {
        return "{\"itemId\":" + itemId + ",\"rentalDays\":" + days + "}";
    }

    private void rejects(ResultActions result, int status, String error) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(error));
    }

    @Test
    void adminSetsAndClearsOpenTime() throws Exception {
        send(put(openTime), admin, FUTURE).andExpect(status().isOk())
                .andExpect(jsonPath("$.availableFrom").value("2099-01-01T00:00:00")); // UTC로 바꿔 저장
        mvc.perform(get("/api/v1/items/" + itemId).header("Authorization", member))
                .andExpect(jsonPath("$.availableFrom").value("2099-01-01T00:00:00"));
        mvc.perform(get("/api/v1/items").param("keyword", code).header("Authorization", member))
                .andExpect(jsonPath("$.items[0].availableFrom").value("2099-01-01T00:00:00"));

        rejects(apply(member), 409, "ITEM_NOT_OPEN_YET");
        rejects(send(post("/api/v1/rentals"), member, rentalBody(1)), 409, "QUEUE_REQUIRED");

        mvc.perform(delete(openTime).header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.availableFrom").isEmpty());
        rejects(apply(member), 409, "QUEUE_NOT_USED");
        send(post("/api/v1/rentals"), member, rentalBody(1)).andExpect(status().isCreated());
        rejects(send(put("/api/v1/admin/items/999999999/available-from"), admin, FUTURE), 404, "ITEM_NOT_FOUND");
    }

    @Test
    void scheduledWorkerTurnsEntryIntoRental() throws Exception {
        send(put(openTime), admin, PAST).andExpect(status().isOk());
        rejects(myEntry(member), 404, "QUEUE_ENTRY_NOT_FOUND");

        apply(member).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.queueId").isNumber()).andExpect(jsonPath("$.itemId").value(itemId));

        // 화면처럼 결과가 나올 때까지 짧은 간격으로 조회한다.
        long deadline = System.nanoTime() + 10_000_000_000L;
        String body;
        do {
            Thread.sleep(100);
            body = myEntry(member).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        } while (body.contains("WAITING") && System.nanoTime() < deadline);
        var result = json.readTree(body);
        assertEquals("SUCCEEDED", result.get("status").asString());
        assertEquals("RENTAL_CREATED", result.get("resultCode").asString());
        assertTrue(result.get("waitingAhead").isNull());
        mvc.perform(get("/api/v1/rentals/" + result.get("rentalId").asLong()).header("Authorization", member))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itemId").value(itemId));

        // 다른 회원은 남의 접수를 볼 수 없고, 접수가 생긴 물품의 오픈 시각은 바꿀 수 없다.
        rejects(myEntry(other), 404, "QUEUE_ENTRY_NOT_FOUND");
        rejects(apply(other), 409, "ITEM_NOT_AVAILABLE");
        rejects(send(put(openTime), admin, FUTURE), 409, "OPEN_TIME_LOCKED");
        rejects(mvc.perform(delete(openTime).header("Authorization", admin)), 409, "OPEN_TIME_LOCKED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"availableFrom\":null}", "{\"availableFrom\":\"2026-12-24T10:30:00\"}",
            "{\"availableFrom\":\"내일\"}"})
    void openTimeRequiresTimeZone(String body) throws Exception {
        rejects(send(put(openTime), admin, body), 400, "INVALID_INPUT");
    }

    @Test
    void checksRoleAndInput() throws Exception {
        rejects(send(put(openTime), member, FUTURE), 403, "FORBIDDEN");
        rejects(mvc.perform(delete(openTime).header("Authorization", member)), 403, "FORBIDDEN");
        rejects(apply(admin), 403, "FORBIDDEN");
        rejects(myEntry(admin), 403, "FORBIDDEN");
        mvc.perform(get(QUEUE).param("itemId", "1")).andExpect(status().isUnauthorized());
        mvc.perform(get(QUEUE).header("Authorization", member)).andExpect(status().isBadRequest());
        rejects(send(post(QUEUE), member, rentalBody(8)), 400, "INVALID_INPUT");
    }
}
