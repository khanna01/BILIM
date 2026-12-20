package com.ssafy.bilim.member;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 관리자의 이용 정지·해제. 대여와 겹칠 때는 RentalConcurrencyTest와 RentalQueueConcurrencyTest에서 확인한다.
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class MemberStatusIntegrationTest {
    private static final String MEMBERS = "/api/v1/admin/members/";
    private static final String PASSWORD = "password1";

    @Autowired MockMvc mvc;
    @Autowired MemberMapper members;
    @Autowired LoginSessionService sessions;
    @Autowired JwtTokenProvider jwt;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    private Long adminId;
    private Long memberId;
    private String email;
    private String adminToken;
    private String memberToken;

    @BeforeEach
    void createAccounts() {
        adminId = member("관리자");
        db.update("UPDATE members SET role='ADMIN' WHERE id=?", adminId);
        adminToken = token(adminId);
        memberId = member("회원");
        email = db.queryForObject("SELECT email FROM members WHERE id=?", String.class, memberId);
        memberToken = token(memberId);
    }

    private Long member(String name) {
        var created = new Member(name, UUID.randomUUID() + "@example.com", encoder.encode(PASSWORD));
        members.insert(created);
        return created.getId();
    }

    private String token(Long id) {
        return "Bearer " + jwt.createAccessToken(id, sessions.createSession(id).sessionId());
    }

    private long item(String status) {
        String code = "T" + UUID.randomUUID();
        db.update("INSERT INTO items(name,management_code,status) VALUES ('우산',?,?)", code, status);
        return db.queryForObject("SELECT id FROM items WHERE management_code=?", Long.class, code);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        return mvc.perform(request.header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private ResultActions sendPublic(String path, Object body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private ResultActions change(Object id, String status, String reason) throws Exception {
        return send(patch(MEMBERS + id + "/status"), adminToken, Map.of("status", status, "reason", reason));
    }

    private ResultActions rent(long itemId) throws Exception {
        return send(post("/api/v1/rentals"), memberToken, Map.of("itemId", itemId, "rentalDays", 1));
    }

    private void assertUnchanged(Long id, String status) {
        assertEquals(status, db.queryForObject("SELECT status FROM members WHERE id=?", String.class, id));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM member_status_history WHERE member_id=?",
                Integer.class, id));
    }

    @Test
    void suspensionAndReleaseAreRecordedWithReasonAndAdmin() throws Exception {
        mvc.perform(get(MEMBERS + memberId).header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statusHistory").isEmpty());

        change(memberId, "SUSPENDED", "  물품 반복 훼손  ").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(memberId))
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusHistory.length()").value(1));
        change(memberId, "ACTIVE", "변상 완료").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 최근 것부터 보인다.
        mvc.perform(get(MEMBERS + memberId).header("Authorization", adminToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.statusHistory.length()").value(2))
                .andExpect(jsonPath("$.statusHistory[0].fromStatus").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusHistory[0].toStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.statusHistory[0].reason").value("변상 완료"))
                .andExpect(jsonPath("$.statusHistory[1].fromStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.statusHistory[1].toStatus").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusHistory[1].reason").value("물품 반복 훼손"))
                .andExpect(jsonPath("$.statusHistory[1].actorName").value("관리자"))
                .andExpect(jsonPath("$.statusHistory[1].createdAt").isNotEmpty());
        assertEquals(2, db.queryForObject(
                "SELECT COUNT(*) FROM member_status_history WHERE member_id=? AND actor_id=?",
                Integer.class, memberId, adminId));
    }

    @Test
    void suspendedMemberCanDoEverythingExceptRentUntilReleased() throws Exception {
        long item = item("AVAILABLE");
        rent(item).andExpect(status().isCreated());
        long rental = db.queryForObject("SELECT id FROM rentals WHERE item_id=?", Long.class, item);
        long other = item("AVAILABLE");
        String login = sendPublic("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD))
                .andReturn().getResponse().getContentAsString();
        change(memberId, "SUSPENDED", "hidden-reason").andExpect(status().isOk());

        // 정지 전에 받은 두 토큰을 그대로 쓸 수 있고, 관리자가 적은 사유는 보이지 않는다.
        String me = mvc.perform(get("/api/v1/members/me").header("Authorization", memberToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(me.contains("hidden-reason"));
        sendPublic("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD)).andExpect(status().isOk());
        sendPublic("/api/v1/auth/refresh", Map.of("refreshToken", json.readTree(login).get("refreshToken").asString()))
                .andExpect(status().isOk());
        for (String path : new String[]{"/api/v1/items", "/api/v1/rentals", "/api/v1/rentals/" + rental}) {
            mvc.perform(get(path).header("Authorization", memberToken)).andExpect(status().isOk());
        }
        send(post("/api/v1/rentals/" + rental + "/return-requests"), memberToken, Map.of())
                .andExpect(status().isCreated());

        rent(other).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("MEMBER_NOT_RENTABLE"));
        change(memberId, "ACTIVE", "해제").andExpect(status().isOk());
        rent(other).andExpect(status().isCreated());
    }

    @Test
    void clearingOverdueRentalDoesNotLiftSuspension() throws Exception {
        long item = item("AVAILABLE");
        rent(item).andExpect(status().isCreated());
        long rental = db.queryForObject("SELECT id FROM rentals WHERE item_id=?", Long.class, item);
        db.update("UPDATE rentals SET rented_at=rented_at-INTERVAL 3 DAY, due_at=due_at-INTERVAL 3 DAY WHERE id=?", rental);
        change(memberId, "SUSPENDED", "장기 연체").andExpect(status().isOk())
                .andExpect(jsonPath("$.overdueRentalCount").value(1));

        send(post("/api/v1/rentals/" + rental + "/return-requests"), memberToken, Map.of())
                .andExpect(status().isCreated());
        long request = db.queryForObject("SELECT id FROM return_requests WHERE rental_id=?", Long.class, rental);
        send(patch("/api/v1/admin/return-requests/" + request + "/complete"), adminToken,
                Map.of("itemStatus", "AVAILABLE", "reason", "정상 회수")).andExpect(status().isOk());

        mvc.perform(get("/api/v1/members/me").header("Authorization", memberToken))
                .andExpect(jsonPath("$.overdue").value(false)).andExpect(jsonPath("$.status").value("SUSPENDED"));
        rent(item).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("MEMBER_NOT_RENTABLE"));
    }

    @Test
    void sameStatusWithdrawnAndAdminAccountsAreRejected() throws Exception {
        Long withdrawn = member("탈퇴");
        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP(6) WHERE id=?", withdrawn);
        Long otherAdmin = member("다른 관리자");
        db.update("UPDATE members SET role='ADMIN' WHERE id=?", otherAdmin);

        expectNotChangeable(memberId, "ACTIVE");
        expectNotChangeable(withdrawn, "ACTIVE");
        expectNotChangeable(withdrawn, "SUSPENDED");
        expectNotChangeable(adminId, "SUSPENDED");
        expectNotChangeable(otherAdmin, "SUSPENDED");
        assertUnchanged(memberId, "ACTIVE");
        assertUnchanged(withdrawn, "WITHDRAWN");
        assertUnchanged(adminId, "ACTIVE");
        assertUnchanged(otherAdmin, "ACTIVE");

        change(memberId, "SUSPENDED", "첫 정지").andExpect(status().isOk());
        expectNotChangeable(memberId, "SUSPENDED");
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM member_status_history WHERE member_id=?",
                Integer.class, memberId));
    }

    private void expectNotChangeable(Long id, String status) throws Exception {
        change(id, status, "사유").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_STATUS_NOT_CHANGEABLE"));
    }

    @Test
    void withdrawalAlsoAppearsInHistory() throws Exception {
        change(memberId, "SUSPENDED", "정지").andExpect(status().isOk());
        send(post("/api/v1/members/me/withdrawal"), memberToken, Map.of("password", PASSWORD))
                .andExpect(status().isNoContent());

        mvc.perform(get(MEMBERS + memberId).header("Authorization", adminToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.statusHistory.length()").value(2))
                .andExpect(jsonPath("$.statusHistory[0].fromStatus").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusHistory[0].toStatus").value("WITHDRAWN"))
                .andExpect(jsonPath("$.statusHistory[0].actorName").value("회원"));
    }

    @Test
    void invalidRequestsAreRejected() throws Exception {
        for (Object body : new Object[]{
                Map.of("status", "SUSPENDED"), Map.of("reason", "사유"),
                Map.of("status", "SUSPENDED", "reason", "   "),
                Map.of("status", "SUSPENDED", "reason", "가".repeat(1001)),
                Map.of("status", "WITHDRAWN", "reason", "사유"),
                Map.of("status", "UNKNOWN", "reason", "사유")}) {
            send(patch(MEMBERS + memberId + "/status"), adminToken, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        assertUnchanged(memberId, "ACTIVE");
        change(0, "SUSPENDED", "사유").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));
        change(memberId, "SUSPENDED", "가".repeat(1000)).andExpect(status().isOk());
    }

    @Test
    void onlyAdminsCanChangeStatus() throws Exception {
        var body = Map.of("status", "SUSPENDED", "reason", "사유");
        mvc.perform(patch(MEMBERS + memberId + "/status").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isUnauthorized());
        send(patch(MEMBERS + memberId + "/status"), memberToken, body).andExpect(status().isForbidden());
        assertUnchanged(memberId, "ACTIVE");
    }
}
