package com.ssafy.bilim.member;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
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

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class WithdrawalIntegrationTest {
    private static final String WITHDRAWAL = "/api/v1/members/me/withdrawal";
    private static final String PASSWORD = "old-password1";

    @Autowired MockMvc mvc;
    @Autowired MemberMapper members;
    @Autowired LoginSessionService sessions;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider jwt;
    @Autowired JdbcTemplate db;
    @Autowired SqlSession sqlSession;
    @Autowired ObjectMapper json;

    private Member member;
    private String token;

    @BeforeEach
    void createMember() {
        member = new Member("탈퇴", UUID.randomUUID() + "@example.com", encoder.encode(PASSWORD));
        members.insert(member);
        token = login();
    }

    private String login() {
        return "Bearer " + jwt.createAccessToken(member.getId(), sessions.createSession(member.getId()).sessionId());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Object body) throws Exception {
        // JdbcTemplate으로 바꾼 값이 같은 트랜잭션의 MyBatis 캐시에 가려지지 않게 한다.
        sqlSession.clearCache();
        return mvc.perform(request.contentType("application/json").content(json.writeValueAsBytes(body)));
    }

    private ResultActions withdraw(String password) throws Exception {
        return send(post(WITHDRAWAL).header("Authorization", token), Map.of("password", password));
    }

    private int count(String sql) {
        return db.queryForObject(sql, Integer.class, member.getId());
    }

    private void assertNotWithdrawn() {
        assertEquals(1, count("SELECT COUNT(*) FROM members WHERE id=? AND status<>'WITHDRAWN' AND withdrawn_at IS NULL"));
        assertEquals(0, count("SELECT COUNT(*) FROM member_status_history WHERE member_id=?"));
        assertEquals(1, count("SELECT COUNT(*) FROM refresh_sessions WHERE member_id=? AND revoked_at IS NULL"));
    }

    private long item(String status) {
        String code = "T" + UUID.randomUUID();
        db.update("INSERT INTO items(name,management_code,status) VALUES ('우산',?,?)", code, status);
        return db.queryForObject("SELECT id FROM items WHERE management_code=?", Long.class, code);
    }

    private long rent(String itemStatus) {
        long item = item(itemStatus);
        db.update("""
                INSERT INTO rentals(member_id,item_id,rental_days,item_name_snapshot,management_code_snapshot,rented_at,due_at)
                SELECT ?, id, 1, name, management_code, UTC_TIMESTAMP(6) - INTERVAL 1 HOUR, UTC_TIMESTAMP(6) + INTERVAL 23 HOUR
                FROM items WHERE id=?
                """, member.getId(), item);
        return db.queryForObject("SELECT id FROM rentals WHERE item_id=?", Long.class, item);
    }

    private void issueTokenAndQueue(Long memberId) {
        db.update("""
                INSERT INTO password_reset_tokens(member_id,token_hash,expires_at)
                VALUES (?, UNHEX(SHA2(UUID(),256)), UTC_TIMESTAMP(6) + INTERVAL 1 HOUR)
                """, memberId);
        // 접수 시각이 앱 시계보다 조금 앞서도 ck_queue_time에 걸리지 않아야 한다.
        db.update("""
                INSERT INTO rental_queue(item_id,member_id,rental_days,requested_at)
                VALUES (?, ?, 1, UTC_TIMESTAMP(6) + INTERVAL 1 MINUTE)
                """, item("AVAILABLE"), memberId);
    }

    @Test
    void withdrawsAndInvalidatesEverythingButKeepsHistory() throws Exception {
        String otherDevice = login();
        long rental = rent("AVAILABLE");
        db.update("UPDATE rentals SET returned_at=UTC_TIMESTAMP(6), return_effective_at=UTC_TIMESTAMP(6) WHERE id=?", rental);
        issueTokenAndQueue(member.getId());
        var other = new Member("다른회원", UUID.randomUUID() + "@example.com", encoder.encode(PASSWORD));
        members.insert(other);
        sessions.createSession(other.getId());
        issueTokenAndQueue(other.getId());

        withdraw(PASSWORD).andExpect(status().isNoContent()).andExpect(content().string(""));

        assertEquals(1, count("SELECT COUNT(*) FROM members WHERE id=? AND status='WITHDRAWN' AND withdrawn_at IS NOT NULL"));
        assertEquals(0, count("SELECT COUNT(*) FROM refresh_sessions WHERE member_id=? AND revoked_at IS NULL"));
        assertEquals(0, count("SELECT COUNT(*) FROM password_reset_tokens WHERE member_id=? AND used_at IS NULL"));
        assertEquals(1, count("SELECT COUNT(*) FROM rental_queue WHERE member_id=? AND status='FAILED' AND result_code='MEMBER_WITHDRAWN'"));
        assertEquals(1, count("SELECT COUNT(*) FROM rentals WHERE member_id=?"));
        assertEquals(1, count("""
                SELECT COUNT(*) FROM member_status_history h JOIN members m ON m.id=h.member_id
                WHERE h.member_id=? AND h.from_status='ACTIVE' AND h.to_status='WITHDRAWN'
                  AND h.actor_id=h.member_id AND h.created_at=m.withdrawn_at
                """));

        // 다른 회원의 세션·토큰·대기열은 그대로다.
        assertEquals(3, db.queryForObject("""
                SELECT (SELECT COUNT(*) FROM refresh_sessions WHERE member_id=m.id AND revoked_at IS NULL)
                     + (SELECT COUNT(*) FROM password_reset_tokens WHERE member_id=m.id AND used_at IS NULL)
                     + (SELECT COUNT(*) FROM rental_queue WHERE member_id=m.id AND status='WAITING')
                FROM members m WHERE m.id=? AND m.status='ACTIVE'
                """, Integer.class, other.getId()));

        sqlSession.clearCache();
        for (String old : new String[]{token, otherDevice}) {
            mvc.perform(get("/api/v1/members/me").header("Authorization", old)).andExpect(status().isUnauthorized());
        }
        send(post("/api/v1/auth/login"), Map.of("email", member.getEmail(), "password", PASSWORD))
                .andExpect(status().isUnauthorized());
        send(post("/api/v1/members"), Map.of("name", "재가입", "email", member.getEmail(), "password", PASSWORD))
                .andExpect(status().isConflict());
    }

    @Test
    void suspendedMemberCanWithdraw() throws Exception {
        db.update("UPDATE members SET status='SUSPENDED' WHERE id=?", member.getId());
        withdraw(PASSWORD).andExpect(status().isNoContent());
        assertEquals(1, count("SELECT COUNT(*) FROM member_status_history WHERE member_id=? AND from_status='SUSPENDED'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RENTED", "LOST"})
    void unreturnedRentalBlocksWithdrawal(String itemStatus) throws Exception {
        rent(itemStatus);
        withdraw(PASSWORD).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("UNRETURNED_RENTAL_EXISTS"));
        assertNotWithdrawn();
    }

    @Test
    void pendingReturnRequestStillBlocksWithdrawal() throws Exception {
        db.update("INSERT INTO return_requests(rental_id) VALUES (?)", rent("RENTED"));
        withdraw(PASSWORD).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("UNRETURNED_RENTAL_EXISTS"));
        assertNotWithdrawn();
    }

    @Test
    void requiresMyPassword() throws Exception {
        withdraw("wrong-password").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
        withdraw(" ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        send(post(WITHDRAWAL), Map.of("password", PASSWORD)).andExpect(status().isUnauthorized());
        assertNotWithdrawn();
    }

    @Test
    void adminCannotWithdraw() throws Exception {
        db.update("UPDATE members SET role='ADMIN' WHERE id=?", member.getId());
        withdraw(PASSWORD).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assertNotWithdrawn();
    }
}
