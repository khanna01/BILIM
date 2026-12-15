package com.ssafy.bilim.auth;

import com.ssafy.bilim.auth.dto.LoginResponse;
import com.ssafy.bilim.auth.service.AuthenticationService;
import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.auth.util.RefreshTokenGenerator;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import java.util.Arrays;
import java.util.UUID;
import org.apache.ibatis.session.SqlSession;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(LoginIntegrationTest.ProtectedController.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class LoginIntegrationTest {
    @Autowired AuthenticationService authentication;
    @Autowired LoginSessionService sessions;
    @Autowired SqlSession sqlSession;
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

    private void assertInvalidSession(String token) {
        var error = assertThrows(BusinessException.class, () -> authentication.authenticate(token));
        assertEquals(ErrorCode.INVALID_SESSION, error.getErrorCode());
    }

    @Test
    void verifiesSessionOwnerAndRejectsRevokedSession() throws Exception {
        long sid = loginAndCheckSession(email);
        String token = jwt.createAccessToken(member.getId(), sid);
        var principal = authentication.authenticate(token);
        assertEquals(member.getId(), principal.getMemberId());
        assertEquals(sid, principal.getSessionId());
        assertEquals(MemberRole.MEMBER, principal.getRole());
        assertInvalidSession(jwt.createAccessToken(member.getId() + 1, sid));

        db.update("UPDATE refresh_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE id=?", sid);
        // JdbcTemplate 변경은 같은 테스트 트랜잭션의 MyBatis 캐시를 무효화하지 않는다.
        sqlSession.clearCache();
        assertInvalidSession(token);
    }

    @Test
    void rejectsWithdrawalAfterLoginButAllowsSuspension() throws Exception {
        long sid = loginAndCheckSession(email);
        String token = jwt.createAccessToken(member.getId(), sid);
        db.update("UPDATE members SET status='SUSPENDED' WHERE id=?", member.getId());
        assertEquals(member.getId(), authentication.authenticate(token).getMemberId());
        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP() WHERE id=?",
                member.getId());
        sqlSession.clearCache();
        assertInvalidSession(token);
    }

    private static final String PROTECTED = "/test/auth/me";

    @RestController
    static class ProtectedController {
        @GetMapping(PROTECTED)
        java.util.Map<String, Object> me(@AuthenticationPrincipal AuthenticatedMember member,
                Authentication authentication) {
            return java.util.Map.of("memberId", member.getMemberId(), "sessionId", member.getSessionId(),
                    "authority", authentication.getAuthorities().iterator().next().getAuthority());
        }
    }

    private String loginAccessToken() throws Exception {
        var response = login(email, password).andExpect(status().isOk()).andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).get("accessToken").asString();
    }

    private void assertRejected(String header, ErrorCode expected) throws Exception {
        var request = get(PROTECTED);
        if (header != null) {
            request.header("Authorization", header);
        }
        mvc.perform(request).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.code").value(expected.name()))
                .andExpect(jsonPath("$.message").value(expected.getMessage()));
    }

    @Test
    void authenticatesOnlyTheRequestCarryingTheToken() throws Exception {
        String token = loginAccessToken();
        Long sid = jwt.getClaims(token).get("sid", Long.class);
        mvc.perform(get(PROTECTED).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(member.getId()))
                .andExpect(jsonPath("$.sessionId").value(sid))
                .andExpect(jsonPath("$.authority").value("ROLE_MEMBER"))
                .andExpect(header().doesNotExist("Set-Cookie"));
        assertRejected(null, ErrorCode.UNAUTHORIZED);
    }

    @Test
    void filterRejectsInvalidHeadersAndExpiredTokens(
            @Value("${bilim.jwt.secret-string}") String secret) throws Exception {
        assertRejected("Basic abc", ErrorCode.INVALID_ACCESS_TOKEN);
        assertRejected("Bearer ", ErrorCode.INVALID_ACCESS_TOKEN);
        assertRejected("Bearer broken", ErrorCode.INVALID_ACCESS_TOKEN);
        var expired = new JwtTokenProvider(-1, secret).createAccessToken(member.getId(), 1L);
        assertRejected("Bearer " + expired, ErrorCode.EXPIRED_ACCESS_TOKEN);
    }

    @Test
    void filterRejectsRevokedSessionEvenWithSignedToken() throws Exception {
        String token = loginAccessToken();
        db.update("UPDATE refresh_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE member_id=?", member.getId());
        sqlSession.clearCache();
        assertRejected("Bearer " + token, ErrorCode.INVALID_SESSION);
    }

    private static final String REFRESH = "/api/v1/auth/refresh";

    private String refreshBody(String refreshToken) throws Exception {
        return json.writeValueAsString(java.util.Map.of("refreshToken", refreshToken));
    }

    @Test
    void refreshWithoutAuthorizationRotatesTokenAndKeepsSession() throws Exception {
        var login = login(email, password).andExpect(status().isOk()).andReturn().getResponse();
        var original = json.readTree(login.getContentAsByteArray());
        String oldToken = original.get("refreshToken").asString();
        Long sid = jwt.getClaims(original.get("accessToken").asString()).get("sid", Long.class);

        var response = mvc.perform(post(REFRESH).contentType("application/json").content(refreshBody(oldToken)))
                .andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn().getResponse();
        var body = json.readTree(response.getContentAsByteArray());
        assertEquals(2, body.size());
        String next = body.get("refreshToken").asString();
        assertFalse(next.equals(oldToken));
        mvc.perform(get(PROTECTED).header("Authorization", "Bearer " + body.get("accessToken").asString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(member.getId()))
                .andExpect(jsonPath("$.sessionId").value(sid));
        mvc.perform(post(REFRESH).contentType("application/json").content(refreshBody(next)))
                .andExpect(status().isOk());
        assertEquals(1, sessionCount());
        mvc.perform(post(REFRESH).contentType("application/json").content(refreshBody(oldToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void expiredAuthorizationRejectsRequestWithoutConsumingRefreshToken(
            @Value("${bilim.jwt.secret-string}") String secret) throws Exception {
        var session = login(email, password).andExpect(status().isOk()).andReturn().getResponse();
        var body = json.readTree(session.getContentAsByteArray());
        String request = refreshBody(body.get("refreshToken").asString());
        Long sid = jwt.getClaims(body.get("accessToken").asString()).get("sid", Long.class);
        String expired = new JwtTokenProvider(-1, secret).createAccessToken(member.getId(), sid);
        mvc.perform(post(REFRESH).header("Authorization", "Bearer " + expired)
                        .contentType("application/json").content(request))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("EXPIRED_ACCESS_TOKEN"));
        mvc.perform(post(REFRESH).contentType("application/json").content(request))
                .andExpect(status().isOk());
    }

    @Test
    void blankRefreshTokenIsRejected() throws Exception {
        mvc.perform(post(REFRESH).contentType("application/json").content(refreshBody(" ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    private static final String LOGOUT = "/api/v1/auth/logout";

    private LoginResponse loginTokens() throws Exception {
        var response = login(email, password).andExpect(status().isOk()).andReturn().getResponse();
        return json.readValue(response.getContentAsByteArray(), LoginResponse.class);
    }

    private void assertSessionClosed(LoginResponse pair) throws Exception {
        assertRejected("Bearer " + pair.accessToken(), ErrorCode.INVALID_SESSION);
        mvc.perform(post(REFRESH).contentType("application/json").content(refreshBody(pair.refreshToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SESSION"));
    }

    @Test
    void logoutRequiresAuthentication() throws Exception {
        mvc.perform(post(LOGOUT)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void logoutOnlyClosesTheCurrentDevice() throws Exception {
        var current = loginTokens();
        var other = loginTokens();
        mvc.perform(post(LOGOUT).header("Authorization", "Bearer " + current.accessToken()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        assertSessionClosed(current);
        mvc.perform(get(PROTECTED).header("Authorization", "Bearer " + other.accessToken()))
                .andExpect(status().isOk());
        mvc.perform(post(REFRESH).contentType("application/json").content(refreshBody(other.refreshToken())))
                .andExpect(status().isOk());
    }

    @Test
    void revokeAllClosesBothDevicesButKeepsOtherMembersSignedIn() throws Exception {
        var first = loginTokens();
        var second = loginTokens();
        Member other = new Member("다른회원", UUID.randomUUID() + "@example.invalid", null);
        members.insert(other);
        var independent = sessions.createSession(other.getId());
        String access = jwt.createAccessToken(other.getId(), independent.sessionId());

        sessions.revokeAllSessions(member.getId());

        assertSessionClosed(first);
        assertSessionClosed(second);
        mvc.perform(get(PROTECTED).header("Authorization", "Bearer " + access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.memberId").value(other.getId()));
        mvc.perform(post(REFRESH).contentType("application/json").content(refreshBody(independent.refreshToken())))
                .andExpect(status().isOk());
    }
}
