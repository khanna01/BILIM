package com.ssafy.bilim.member;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.core.env.Environment;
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
@ExtendWith(OutputCaptureExtension.class)
@Transactional
class MyInfoIntegrationTest {
    private static final String ME = "/api/v1/members/me";
    private static final String PASSWORD = "old-password1";
    private static final String NEW_PASSWORD = "new-password2";

    @Autowired MockMvc mvc;
    @Autowired MemberMapper members;
    @Autowired LoginSessionService sessions;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider jwt;
    @Autowired JdbcTemplate db;
    @Autowired SqlSession sqlSession;
    @Autowired ObjectMapper json;
    @Autowired Environment environment;

    private Member member;
    private String token;

    @BeforeEach
    void createMember() {
        member = insertMember();
        token = login(member);
    }

    private Member insertMember() {
        var created = new Member("내정보", UUID.randomUUID() + "@example.com", encoder.encode(PASSWORD));
        members.insert(created);
        return created;
    }

    private String login(Member target) {
        return "Bearer " + jwt.createAccessToken(target.getId(), sessions.createSession(target.getId()).sessionId());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String authorization, Object body) throws Exception {
        // JdbcTemplate으로 바꾼 값이 같은 트랜잭션의 MyBatis 캐시에 가려지지 않게 한다.
        sqlSession.clearCache();
        if (body != null) {
            request.contentType("application/json").content(json.writeValueAsBytes(body));
        }
        return mvc.perform(request.header("Authorization", authorization));
    }

    private ResultActions changePassword(String current, String next) throws Exception {
        return send(put(ME + "/password"), token, Map.of("currentPassword", current, "newPassword", next));
    }

    private String storedHash() {
        return db.queryForObject("SELECT password_hash FROM members WHERE id=?", String.class, member.getId());
    }

    private int activeSessions(Member target) {
        return db.queryForObject("SELECT COUNT(*) FROM refresh_sessions WHERE member_id=? AND revoked_at IS NULL",
                Integer.class, target.getId());
    }

    // 기한이 dueInDays일 뒤(음수면 지남)인 미종료 대여를 만든다.
    private long rent(int dueInDays) {
        String code = "T" + UUID.randomUUID();
        db.update("INSERT INTO items(name,management_code,status) VALUES ('우산',?,'RENTED')", code);
        db.update("""
                INSERT INTO rentals(member_id,item_id,rental_days,item_name_snapshot,management_code_snapshot,rented_at,due_at)
                SELECT ?, id, 1, name, management_code, UTC_TIMESTAMP(6) + INTERVAL ? DAY, UTC_TIMESTAMP(6) + INTERVAL ? DAY
                FROM items WHERE management_code=?
                """, member.getId(), dueInDays - 1, dueInDays, code);
        return db.queryForObject("SELECT id FROM rentals WHERE management_code_snapshot=?", Long.class, code);
    }

    @Test
    void returnsMyInfoWithoutSecrets() throws Exception {
        var body = send(get(ME), token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(member.getId()))
                .andExpect(jsonPath("$.email").value(member.getEmail()))
                .andExpect(jsonPath("$.name").value("내정보"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.overdue").value(false))
                .andExpect(jsonPath("$.hasPassword").value(true))
                .andExpect(jsonPath("$.profileImageUrl").isEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        assertEquals(9, json.readTree(body).size());
        assertFalse(body.contains(storedHash()));
    }

    @Test
    void overdueFollowsRentalEligibilityRule() throws Exception {
        rent(1);
        send(get(ME), token, null).andExpect(jsonPath("$.overdue").value(false));
        long late = rent(-2);
        send(get(ME), token, null).andExpect(jsonPath("$.overdue").value(true));
        // 기한 안에 신청했다면 관리자 확인이 늦어도 연체가 아니다.
        db.update("INSERT INTO return_requests(rental_id,requested_at) SELECT id, due_at FROM rentals WHERE id=?", late);
        send(get(ME), token, null).andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void adminAndSuspendedMemberCanReadMyInfo() throws Exception {
        db.update("UPDATE members SET role='ADMIN', status='SUSPENDED' WHERE id=?", member.getId());
        send(get(ME), token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get(ME)).andExpect(status().isUnauthorized());
        mvc.perform(patch(ME)).andExpect(status().isUnauthorized());
        mvc.perform(put(ME + "/password")).andExpect(status().isUnauthorized());
    }

    @Test
    void updatesOnlyMyName() throws Exception {
        Member other = insertMember();
        send(patch(ME), token, Map.of("name", "새이름", "email", "changed@example.com", "role", "ADMIN",
                "status", "SUSPENDED", "id", other.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("새이름"))
                .andExpect(jsonPath("$.email").value(member.getEmail()));
        var row = db.queryForMap("SELECT name,email,role,status FROM members WHERE id=?", member.getId());
        assertEquals(Map.of("name", "새이름", "email", member.getEmail(), "role", "MEMBER", "status", "ACTIVE"), row);
        assertEquals("내정보", db.queryForObject("SELECT name FROM members WHERE id=?", String.class, other.getId()));
        // 같은 이름으로 다시 저장해도 실패하지 않는다.
        send(patch(ME), token, Map.of("name", "새이름")).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejectsBlankName(String name) throws Exception {
        send(patch(ME), token, Map.of("name", name)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void limitsNameTo100Characters() throws Exception {
        send(patch(ME), token, Map.of("name", "가".repeat(100))).andExpect(status().isOk());
        send(patch(ME), token, Map.of("name", "가".repeat(101))).andExpect(status().isBadRequest());
        send(patch(ME), token, Map.of()).andExpect(status().isBadRequest());
    }

    @Test
    void changingPasswordRevokesEverySessionOfTheMember() throws Exception {
        String otherDevice = login(member);
        Member other = insertMember();
        login(other);

        changePassword(PASSWORD, NEW_PASSWORD).andExpect(status().isNoContent()).andExpect(content().string(""));

        assertTrue(encoder.matches(NEW_PASSWORD, storedHash()));
        assertEquals(0, activeSessions(member));
        assertEquals(1, activeSessions(other));
        for (String old : new String[]{token, otherDevice}) {
            send(get(ME), old, null).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_SESSION"));
        }
        loginRequest(PASSWORD).andExpect(status().isUnauthorized());
        loginRequest(NEW_PASSWORD).andExpect(status().isOk());
    }

    private ResultActions loginRequest(String password) throws Exception {
        sqlSession.clearCache();
        return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("email", member.getEmail(), "password", password))));
    }

    @Test
    void wrongCurrentPasswordKeepsPasswordAndSessions() throws Exception {
        String before = storedHash();
        changePassword("wrong-password", NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
        assertEquals(before, storedHash());
        assertEquals(1, activeSessions(member));
    }

    @Test
    void memberWithoutPasswordCannotChangeIt() throws Exception {
        db.update("UPDATE members SET password_hash=NULL WHERE id=?", member.getId());
        changePassword(PASSWORD, NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"short1!", "aaaaaaaaaaaaaaaaaaaaa", "has space1", "secret한글12"})
    void rejectsInvalidNewPasswordWithoutLoggingIt(String next, CapturedOutput output) throws Exception {
        changePassword(PASSWORD, next).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        assertFalse(output.getAll().contains(next));
        assertFalse(output.getAll().contains(PASSWORD));
        assertEquals(1, activeSessions(member));
    }

    // devtools는 테스트에서 꺼지므로 로그 검사만으로는 설정이 빠진 것을 알 수 없다.
    @Test
    void rejectedInputLoggingStaysDisabled() {
        assertEquals("false", environment.getProperty("spring.mvc.log-resolved-exception"));
    }
}
