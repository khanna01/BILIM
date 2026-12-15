package com.ssafy.bilim.auth;

import com.ssafy.bilim.auth.util.RefreshTokenGenerator;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class LoginIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired MemberMapper members;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate db;
    @Autowired JwtTokenProvider jwt;
    @Autowired RefreshTokenGenerator tokens;
    @Autowired ObjectMapper json;

    private final String email = UUID.randomUUID() + "@example.com";
    private final String password = UUID.randomUUID().toString();
    private Member member;

    @BeforeEach
    void createMember() {
        member = new Member("로그인테스트", email, encoder.encode(password));
        members.insert(member);
    }

    private ResultActions login(String address, String secret) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content(json.writeValueAsBytes(java.util.Map.of("email", address, "password", secret))));
    }

    private int sessionCount() {
        return db.queryForObject("SELECT COUNT(*) FROM refresh_sessions WHERE member_id = ?",
                Integer.class, member.getId());
    }

    private long loginAndCheckSession(String address) throws Exception {
        var response = login(address, password).andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn().getResponse();
        var body = json.readTree(response.getContentAsByteArray());
        assertEquals(2, body.size());
        var claims = jwt.getClaims(body.get("accessToken").asString());
        assertEquals(member.getId().toString(), claims.getSubject());
        long sid = claims.get("sid", Number.class).longValue();
        String refresh = body.get("refreshToken").asString();
        assertTrue(refresh.matches("[a-zA-Z0-9_-]{43}"));
        byte[] stored = db.queryForObject("""
                SELECT token_hash FROM refresh_sessions
                WHERE id = ? AND member_id = ? AND revoked_at IS NULL
                  AND expires_at > UTC_TIMESTAMP(6) AND expires_at > created_at
                """, byte[].class, sid, member.getId());
        assertTrue(Arrays.equals(tokens.hashRefreshToken(refresh), stored));
        return sid;
    }

    @Test
    void twoLoginsKeepBothSessions() throws Exception {
        long first = loginAndCheckSession(email);
        long second = loginAndCheckSession("  " + email.toUpperCase(java.util.Locale.ROOT) + "  ");
        assertNotEquals(first, second);
        assertEquals(2, sessionCount());
        assertEquals(2, db.queryForObject("""
                SELECT COUNT(DISTINCT token_hash) FROM refresh_sessions
                WHERE member_id = ? AND revoked_at IS NULL
                """, Integer.class, member.getId()));
    }

    @Test
    void invalidCredentialsDoNotCreateSessions() throws Exception {
        login(email, "incorrect").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        login("unknown-" + email, password).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        assertEquals(0, sessionCount());
    }

    @Test
    void withdrawnMemberCannotLogin() throws Exception {
        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP() WHERE id=?",
                member.getId());
        login(email, password).andExpect(status().isUnauthorized());
        assertEquals(0, sessionCount());
    }

    @Test
    void malformedInputIsRejected() throws Exception {
        login("invalid", password).andExpect(status().isBadRequest());
        login(email, "").andExpect(status().isBadRequest());
        assertEquals(0, sessionCount());
    }
}
