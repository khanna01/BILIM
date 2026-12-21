package com.ssafy.bilim.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.ssafy.bilim.auth.dto.GoogleAccount;
import com.ssafy.bilim.auth.dto.LoginResponse;
import com.ssafy.bilim.auth.mapper.OauthIdentityMapper;
import com.ssafy.bilim.auth.service.GoogleAccountService;
import com.ssafy.bilim.auth.service.GoogleLoginService;
import com.ssafy.bilim.auth.service.GoogleTokenVerifier;
import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.auth.service.PasswordResetTokenService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 진짜 구글 대신 테스트에서 만든 열쇠로 토큰에 서명하고, 공개 키도 테스트 안의 작은 HTTP 서버가 준다.
// 동시 가입은 서로의 커밋을 봐야 하므로 실제로 커밋하고, 끝나면 지운다.
@SpringBootTest(properties = "bilim.google.client-id=bilim-test-app")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ExtendWith(OutputCaptureExtension.class)
class GoogleLoginIntegrationTest {
    private static final String LOGIN = "/api/v1/auth/google";
    private static final String ME = "/api/v1/members/me";
    private static final String PASSWORD = "old-password1";

    private static final RSAKey GOOGLE_KEY = newKey("google");
    private static final HttpServer GOOGLE = startGoogle();

    @DynamicPropertySource
    static void useFakeGoogle(DynamicPropertyRegistry registry) {
        registry.add("bilim.google.jwk-set-uri", GoogleLoginIntegrationTest::certsUri);
    }

    private static RSAKey newKey(String id) {
        try {
            return new RSAKeyGenerator(2048).keyID(id).algorithm(JWSAlgorithm.RS256).generate();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer startGoogle() {
        try {
            var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            byte[] body = new JWKSet(GOOGLE_KEY.toPublicJWK()).toString().getBytes();
            server.createContext("/certs", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String certsUri() {
        return "http://127.0.0.1:" + GOOGLE.getAddress().getPort() + "/certs";
    }

    @AfterAll
    static void stopGoogle() {
        GOOGLE.stop(0);
    }

    @Autowired MockMvc mvc;
    @Autowired GoogleTokenVerifier verifier;
    @Autowired GoogleLoginService googleLogin;
    @Autowired OauthIdentityMapper identities;
    @Autowired LoginSessionService sessions;
    @Autowired JwtTokenProvider jwt;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired PasswordResetTokenService resetTokens;
    @Autowired MemberMapper members;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    private final String subject = "1" + System.nanoTime();
    private final String domain = UUID.randomUUID() + ".invalid";
    private final String email = "tester@" + domain;

    @AfterEach
    void removeMembers() {
        for (Long id : db.queryForList("SELECT id FROM members WHERE email LIKE ?", Long.class, "%@" + domain)) {
            for (String table : new String[]{"oauth_identities", "refresh_sessions", "password_reset_tokens",
                    "member_status_history"}) {
                db.update("DELETE FROM " + table + " WHERE member_id=?", id);
            }
            db.update("DELETE FROM members WHERE id=?", id);
        }
    }

    private JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer("https://accounts.google.com").audience("bilim-test-app")
                .subject(subject).claim("email", email).claim("email_verified", true).claim("name", "김구글")
                .issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(3600)));
    }

    private String sign(JWTClaimsSet claims, RSAKey key) throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private String credential() throws Exception {
        return sign(claims().build(), GOOGLE_KEY);
    }

    private String credential(Consumer<JWTClaimsSet.Builder> change) throws Exception {
        var claims = claims();
        change.accept(claims);
        return sign(claims.build(), GOOGLE_KEY);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return mvc.perform(request.contentType("application/json").content(json.writeValueAsBytes(body)));
    }

    private ResultActions google(String credential) throws Exception {
        return send(post(LOGIN), Map.of("credential", credential));
    }

    private void assertFails(ResultActions result, ErrorCode code) throws Exception {
        result.andExpect(status().is(code.getStatus().value())).andExpect(jsonPath("$.code").value(code.name()));
    }

    // 로그인해 받은 액세스 토큰의 Authorization 헤더 값
    private String loggedIn(String credential) throws Exception {
        var body = google(credential).andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsByteArray();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    private int count(String table) {
        return db.queryForObject("SELECT COUNT(*) FROM " + table + " t JOIN members m ON m.id="
                + (table.equals("members") ? "t.id" : "t.member_id") + " WHERE m.email LIKE ?",
                Integer.class, "%@" + domain);
    }

    private Long memberId() {
        return db.queryForObject("SELECT id FROM members WHERE email=?", Long.class, email);
    }

    @Test
    void firstLoginCreatesMemberWithoutPassword() throws Exception {
        String token = loggedIn(credential());
        mvc.perform(get(ME).header("Authorization", token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name").value("김구글"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.hasPassword").value(false));

        var identity = db.queryForMap("SELECT provider, provider_subject FROM oauth_identities WHERE member_id=?", memberId());
        assertEquals(Map.of("provider", "GOOGLE", "provider_subject", subject), identity);
    }

    @Test
    void laterLoginFindsMemberBySubjectEvenIfEmailChanged() throws Exception {
        loggedIn(credential());
        String token = loggedIn(credential(claims -> claims.claim("email", "changed@" + domain)));
        mvc.perform(get(ME).header("Authorization", token)).andExpect(jsonPath("$.email").value(email));
        assertEquals(1, count("members"));
        assertEquals(2, count("refresh_sessions"));
    }

    @Test
    void sameEmailWithAnotherGoogleAccountDoesNotTakeOver() throws Exception {
        loggedIn(credential());
        assertFails(google(credential(claims -> claims.subject("2" + subject))), ErrorCode.EMAIL_ALREADY_REGISTERED);
        assertEquals(1, count("refresh_sessions"));
    }

    @Test
    void doesNotMergeWithPasswordAccountOfTheSameEmail() throws Exception {
        members.insert(new Member("비밀번호회원", email, encoder.encode(PASSWORD)));
        assertFails(google(credential(claims -> claims.claim("email", email.toUpperCase(java.util.Locale.ROOT)))),
                ErrorCode.EMAIL_ALREADY_REGISTERED);
        assertEquals(0, count("oauth_identities"));
        assertEquals(0, count("refresh_sessions"));
        passwordLogin(PASSWORD).andExpect(status().isOk());
    }

    private ResultActions passwordLogin(String password) throws Exception {
        return send(post("/api/v1/auth/login"), Map.of("email", email, "password", password));
    }

    @Test
    void rejectsForgedOrMisusedTokens() throws Exception {
        List<String> wrong = new ArrayList<>(List.of("not-a-token",
                sign(claims().build(), newKey("google")), // 이름만 같은 다른 열쇠
                sign(claims().build(), newKey("unknown")),
                new PlainJWT(claims().build()).serialize(),
                credential(claims -> claims.audience("another-app")),
                credential(claims -> claims.audience((String) null)),
                credential(claims -> claims.audience(List.of("another-app", "bilim-test-app"))),
                credential(claims -> claims.issuer("https://accounts.google.com.evil.example")),
                credential(claims -> claims.issuer(null)),
                credential(claims -> claims.expirationTime(Date.from(Instant.now().minusSeconds(120)))),
                credential(claims -> claims.expirationTime(null)),
                credential(claims -> claims.claim("email_verified", false)),
                credential(claims -> claims.claim("email_verified", null)),
                credential(claims -> claims.claim("email", null)),
                credential(claims -> claims.claim("email", "no-at-sign")),
                credential(claims -> claims.claim("email", "a".repeat(250) + "@" + domain)),
                credential(claims -> claims.subject(null))));
        // 공개 키를 비밀 키처럼 써서 HS256으로 서명한 토큰
        var hmac = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("google").build(), claims().build());
        hmac.sign(new MACSigner(GOOGLE_KEY.toPublicJWK().toJSONString().getBytes()));
        wrong.add(hmac.serialize());

        for (int i = 0; i < wrong.size(); i++) {
            int status = google(wrong.get(i)).andReturn().getResponse().getStatus();
            assertEquals(401, status, i + "번째 토큰");
        }
        assertFails(google(wrong.getFirst()), ErrorCode.INVALID_GOOGLE_TOKEN);
        assertEquals(0, count("members"));
        // 발급자는 https:// 없이 오기도 한다.
        loggedIn(credential(claims -> claims.issuer("accounts.google.com")));
    }

    @Test
    void doesNotLogTheToken(CapturedOutput output) throws Exception {
        String credential = credential();
        google(credential).andExpect(status().isOk());
        google(credential + "x").andExpect(status().isUnauthorized());
        assertFalse(output.getAll().contains(credential.substring(credential.lastIndexOf('.'))));
        assertFalse(output.getAll().contains(email));
    }

    @Test
    void missingNameUsesEmailAndLongNameIsCut() throws Exception {
        loggedIn(credential(claims -> claims.claim("name", " ")));
        assertEquals("tester", db.queryForObject("SELECT name FROM members WHERE email=?", String.class, email));

        String other = "long@" + domain;
        loggedIn(credential(claims -> claims.subject("3" + subject).claim("email", other).claim("name", "😀".repeat(120))));
        assertEquals("😀".repeat(100), db.queryForObject("SELECT name FROM members WHERE email=?", String.class, other));
    }

    @Test
    void simultaneousFirstLoginsCreateOneMember() throws Exception {
        String credential = credential();
        int requests = 8;
        try (var pool = Executors.newFixedThreadPool(requests)) {
            var start = new CountDownLatch(1);
            List<Future<Integer>> logins = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                logins.add(pool.submit(() -> {
                    start.await();
                    return google(credential).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (var login : logins) {
                assertEquals(200, login.get(30, TimeUnit.SECONDS));
            }
        }
        assertEquals(1, count("members"));
        assertEquals(1, count("oauth_identities"));
        assertEquals(requests, count("refresh_sessions"));
    }

    // 위 테스트는 요청이 겹치는 순간이 그때그때 다르다. 여기서는 한 요청이 회원을 조회한 직후에
    // 다른 요청이 가입을 마치게 해서, 어느 틈에 끼어들어도 같은 회원으로 로그인하는지 확인한다.
    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void firstLoginSucceedsWhenAnotherOneFinishesInBetween(int lookup) throws Exception {
        String credential = credential();
        var lookups = new AtomicInteger();
        Runnable afterLookup = () -> {
            if (lookups.incrementAndGet() == lookup) {
                try (var other = Executors.newSingleThreadExecutor()) {
                    assertDoesNotThrow(() -> other.submit(() -> googleLogin.login(credential)).get(10, TimeUnit.SECONDS));
                }
            }
        };
        var readCommitted = new TransactionTemplate(transactionManager);
        readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        var interrupted = new GoogleAccountService(watchLookups(OauthIdentityMapper.class, identities, afterLookup),
                watchLookups(MemberMapper.class, members, afterLookup), sessions, jwt) {
            @Override
            public LoginResponse login(GoogleAccount account) {
                return readCommitted.execute(status -> super.login(account));
            }
        };

        assertNotNull(new GoogleLoginService(verifier, interrupted).login(credential).accessToken());

        assertTrue(lookups.get() >= lookup);
        assertEquals(1, count("members"));
        assertEquals(1, count("oauth_identities"));
        assertEquals(2, count("refresh_sessions"));
    }

    // mapper의 find 메서드가 결과를 읽은 직후 afterLookup을 실행한다.
    private <T> T watchLookups(Class<T> type, T mapper, Runnable afterLookup) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            Object result;
            try {
                result = method.invoke(mapper, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
            if (method.getName().startsWith("find")) {
                afterLookup.run();
            }
            return result;
        }));
    }

    @Test
    void suspendedMemberCanLoginButWithdrawnCannot() throws Exception {
        loggedIn(credential());
        db.update("UPDATE members SET status='SUSPENDED' WHERE id=?", memberId());
        loggedIn(credential());

        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP(6) WHERE id=?", memberId());
        int sessions = count("refresh_sessions");
        assertFails(google(credential()), ErrorCode.WITHDRAWN_ACCOUNT);
        // 다른 구글 계정이라도 탈퇴한 이메일로는 가입할 수 없다.
        assertFails(google(credential(claims -> claims.subject("4" + subject))), ErrorCode.WITHDRAWN_ACCOUNT);
        assertEquals(sessions, count("refresh_sessions"));
    }

    @Test
    void memberWithoutPasswordGetsNormalErrorsFromPasswordFeatures() throws Exception {
        String token = loggedIn(credential());
        assertFails(passwordLogin(PASSWORD), ErrorCode.INVALID_CREDENTIALS);
        assertFails(send(put(ME + "/password").header("Authorization", token),
                Map.of("currentPassword", PASSWORD, "newPassword", "new-password2")), ErrorCode.PASSWORD_MISMATCH);
        assertFails(send(post(ME + "/withdrawal").header("Authorization", token),
                Map.of("password", PASSWORD)), ErrorCode.PASSWORD_MISMATCH);
        mvc.perform(get(ME).header("Authorization", token)).andExpect(status().isOk());
    }

    @Test
    void canMakePasswordByMailAndThenUseBoth() throws Exception {
        loggedIn(credential());
        String resetToken = resetTokens.issue(email);
        send(post("/api/v1/auth/password-reset/confirm"), Map.of("token", resetToken, "newPassword", PASSWORD))
                .andExpect(status().isNoContent());

        passwordLogin(PASSWORD).andExpect(status().isOk());
        String token = loggedIn(credential());
        mvc.perform(get(ME).header("Authorization", token)).andExpect(jsonPath("$.hasPassword").value(true));
        assertEquals(1, count("members"));
    }

    @Test
    void withdrawsAfterConfirmingTheSameGoogleAccount() throws Exception {
        String token = loggedIn(credential());
        String withdrawal = ME + "/withdrawal/google";

        assertFails(send(post(withdrawal).header("Authorization", token),
                Map.of("credential", credential(claims -> claims.subject("5" + subject)))), ErrorCode.GOOGLE_ACCOUNT_MISMATCH);
        assertFails(send(post(withdrawal).header("Authorization", token), Map.of("credential", "wrong")),
                ErrorCode.INVALID_GOOGLE_TOKEN);
        send(post(withdrawal), Map.of("credential", credential())).andExpect(status().isUnauthorized());
        assertEquals("ACTIVE", db.queryForObject("SELECT status FROM members WHERE id=?", String.class, memberId()));

        send(post(withdrawal).header("Authorization", token), Map.of("credential", credential()))
                .andExpect(status().isNoContent());
        assertEquals("WITHDRAWN", db.queryForObject("SELECT status FROM members WHERE id=?", String.class, memberId()));
        mvc.perform(get(ME).header("Authorization", token)).andExpect(status().isUnauthorized());
        assertFails(google(credential()), ErrorCode.WITHDRAWN_ACCOUNT);
    }

    @Test
    void clientIdIsPublic() throws Exception {
        mvc.perform(get(LOGIN)).andExpect(status().isOk()).andExpect(jsonPath("$.clientId").value("bilim-test-app"));
    }

    @Test
    void withoutClientIdOrGoogleKeys() throws Exception {
        var notConfigured = new GoogleTokenVerifier(" ", certsUri());
        assertNull(notConfigured.getClientId());
        assertCode(ErrorCode.GOOGLE_NOT_CONFIGURED, notConfigured);
        // 구글 공개 키를 받지 못한 것은 토큰이 틀린 것과 구분한다.
        assertCode(ErrorCode.GOOGLE_UNAVAILABLE, new GoogleTokenVerifier("bilim-test-app", "http://127.0.0.1:1/certs"));
        assertEquals(subject, verifier.verify(credential()).subject());
    }

    private void assertCode(ErrorCode code, GoogleTokenVerifier verifier) throws Exception {
        String credential = credential();
        assertEquals(code, assertThrows(BusinessException.class, () -> verifier.verify(credential)).getErrorCode());
    }
}
