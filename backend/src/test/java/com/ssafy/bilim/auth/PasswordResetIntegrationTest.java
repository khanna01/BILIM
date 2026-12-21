package com.ssafy.bilim.auth;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.auth.util.RefreshTokenGenerator;
import com.ssafy.bilim.global.mail.Mail;
import com.ssafy.bilim.global.mail.MailSender;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.dto.ChangePasswordRequest;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.service.MyInfoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 메일은 응답 뒤 다른 스레드에서 보내므로 테스트 트랜잭션 없이 실제로 커밋하고, 끝나면 지운다.
@SpringBootTest(properties = "bilim.web.base-url=https://bilim.test/")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import(PasswordResetIntegrationTest.FakeMail.class)
@ExtendWith(OutputCaptureExtension.class)
class PasswordResetIntegrationTest {
    private static final String LINK = "https://bilim.test/reset-password#token=";
    private static final String PASSWORD = "old-password1";
    private static final String NEW_PASSWORD = "new-password2";

    // 실제로 보내지 않고 받은 메일을 모아 두는 가짜 발송
    @TestConfiguration
    static class FakeMail {
        @Bean
        @Primary
        FakeMailSender fakeMailSender() {
            return new FakeMailSender();
        }
    }

    static class FakeMailSender implements MailSender {
        final List<Mail> sent = new CopyOnWriteArrayList<>();
        volatile boolean configured = true;
        volatile boolean failing;
        volatile boolean sentInTransaction;

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public void send(Mail mail) {
            sentInTransaction |= TransactionSynchronizationManager.isActualTransactionActive();
            if (failing) {
                throw new IllegalStateException("메일 발송 실패: HTTP 500");
            }
            sent.add(mail);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired FakeMailSender mail;
    @Autowired @Qualifier("applicationTaskExecutor") ThreadPoolTaskExecutor executor;
    @Autowired MemberMapper members;
    @Autowired LoginSessionService sessions;
    @Autowired MyInfoService myInfo;
    @Autowired RefreshTokenGenerator tokens;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider jwt;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    private final List<Long> createdIds = new ArrayList<>();
    private Member member;

    @BeforeEach
    void commitMember() {
        mail.sent.clear();
        mail.configured = true;
        mail.failing = false;
        mail.sentInTransaction = false;
        member = insertMember();
    }

    @AfterEach
    void removeMembers() throws Exception {
        awaitBackground();
        for (Long id : createdIds) {
            db.update("DELETE FROM password_reset_tokens WHERE member_id=?", id);
            db.update("DELETE FROM refresh_sessions WHERE member_id=?", id);
            db.update("DELETE FROM members WHERE id=?", id);
        }
    }

    private Member insertMember() {
        var created = new Member("재설정", UUID.randomUUID() + "@example.invalid", encoder.encode(PASSWORD));
        members.insert(created);
        createdIds.add(created.getId());
        return created;
    }

    // 뒤에서 하는 메일 발송이 모두 끝날 때까지 기다린다. 맡긴 일이 없으면 바로 돌아온다.
    // 스레드 수만큼 표시용 작업을 맡겨 서로 만나게 한다. 맡긴 순서대로 시작하므로, 모두 만났으면 앞의 일은 다 끝난 것이다.
    // 일하는 스레드 수(getActiveCount)로 보면 스레드가 일을 막 꺼낸 순간에는 0이라, 메일을 보내기 전에 지나칠 수 있다.
    private void awaitBackground() throws Exception {
        var everyThreadIsFree = new CyclicBarrier(executor.getCorePoolSize());
        List<Future<?>> markers = new ArrayList<>();
        for (int i = 0; i < executor.getCorePoolSize(); i++) {
            markers.add(executor.submit(() -> everyThreadIsFree.await(10, TimeUnit.SECONDS)));
        }
        for (Future<?> marker : markers) {
            marker.get(10, TimeUnit.SECONDS);
        }
    }

    private ResultActions request(String email) throws Exception {
        var result = mvc.perform(post("/api/v1/auth/password-reset/request").contentType("application/json")
                .header("Host", "evil.example").content(json.writeValueAsBytes(Map.of("email", email))));
        awaitBackground();
        return result;
    }

    private ResultActions confirm(String token, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/password-reset/confirm").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("token", token, "newPassword", password))));
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("email", member.getEmail(), "password", password))));
    }

    // 메일에 든 링크에서 토큰만 꺼낸다.
    private String tokenOf(Mail sent) {
        String text = sent.text();
        int start = text.indexOf(LINK);
        assertTrue(start >= 0, "메일에 설정한 주소의 링크가 없음");
        return text.substring(start + LINK.length(), text.indexOf('\n', start));
    }

    private String requestToken() throws Exception {
        mail.sent.clear();
        request(member.getEmail()).andExpect(status().isAccepted());
        assertEquals(1, mail.sent.size());
        return tokenOf(mail.sent.getFirst());
    }

    // 발급 시각을 앞으로 옮겨 1분 간격을 지난 것으로 만든다.
    private void passInterval() {
        db.update("UPDATE password_reset_tokens SET created_at = created_at - INTERVAL 61 SECOND WHERE member_id=?",
                member.getId());
    }

    private int tokenCount() {
        return db.queryForObject("SELECT COUNT(*) FROM password_reset_tokens WHERE member_id=?",
                Integer.class, member.getId());
    }

    private void assertInvalid(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
    }

    @Test
    void resetsPasswordAndEndsEverySession() throws Exception {
        String device = "Bearer " + jwt.createAccessToken(member.getId(),
                sessions.createSession(member.getId()).sessionId());
        sessions.createSession(member.getId());
        String earlier = requestToken();
        passInterval();
        String token = requestToken();

        confirm(token, NEW_PASSWORD).andExpect(status().isNoContent()).andExpect(content().string(""));

        login(PASSWORD).andExpect(status().isUnauthorized());
        login(NEW_PASSWORD).andExpect(status().isOk());
        mvc.perform(get("/api/v1/members/me").header("Authorization", device)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SESSION"));
        // 쓴 링크와, 함께 받아 둔 앞의 링크 모두 더는 쓸 수 없다.
        assertInvalid(confirm(token, PASSWORD));
        assertInvalid(confirm(earlier, PASSWORD));
        login(NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void storesOnlyHashAndSendsShortKoreanMail(CapturedOutput output) throws Exception {
        String token = requestToken();

        var row = db.queryForMap("""
                SELECT token_hash, used_at, TIMESTAMPDIFF(MINUTE, created_at, expires_at) AS minutes
                FROM password_reset_tokens WHERE member_id=?
                """, member.getId());
        assertTrue(token.matches("[a-zA-Z0-9_-]{43}"));
        assertArrayEquals(tokens.hashRefreshToken(token), (byte[]) row.get("token_hash"));
        assertNull(row.get("used_at"));
        assertEquals(30L, ((Number) row.get("minutes")).longValue());

        Mail sent = mail.sent.getFirst();
        assertEquals(member.getEmail(), sent.to());
        assertEquals("[빌림] 비밀번호 재설정 안내", sent.subject());
        assertTrue(sent.html().contains("href=\"" + LINK + token + "\""));
        assertTrue(sent.html().contains("새 비밀번호 정하기"));
        assertFalse(sent.html().contains("{{"));
        assertFalse(sent.html().contains("DEMO_ONLY"));
        for (String body : new String[]{sent.text(), sent.html()}) {
            assertTrue(body.contains(LINK + token));
            assertTrue(body.contains("30분"));
            assertTrue(body.contains("요청하지 않았다면"));
            assertFalse(body.contains("evil.example"));
        }
        assertFalse(mail.sentInTransaction);
        assertFalse(output.getAll().contains(token));
    }

    @Test
    void answersTheSameWhetherOrNotTheEmailIsRegistered() throws Exception {
        Member withdrawn = insertMember();
        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP(6) WHERE id=?", withdrawn.getId());

        for (String email : new String[]{"unknown-" + member.getEmail(), withdrawn.getEmail()}) {
            request(email).andExpect(status().isAccepted()).andExpect(content().string(""));
        }
        assertEquals(0, mail.sent.size());

        request("  " + member.getEmail().toUpperCase(java.util.Locale.ROOT) + " ")
                .andExpect(status().isAccepted()).andExpect(content().string(""));
        assertEquals(1, mail.sent.size());
        // 간격 안의 두 번째 요청도 같은 응답이지만 보내지 않는다.
        request(member.getEmail()).andExpect(status().isAccepted()).andExpect(content().string(""));
        assertEquals(1, mail.sent.size());
        assertEquals(1, tokenCount());
    }

    @Test
    void changingPasswordAfterLoginEndsEarlierLinks() throws Exception {
        String token = requestToken();
        myInfo.changePassword(member.getId(), new ChangePasswordRequest(PASSWORD, NEW_PASSWORD));
        assertInvalid(confirm(token, PASSWORD));
        login(NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void suspendedMemberCanReset() throws Exception {
        db.update("UPDATE members SET status='SUSPENDED' WHERE id=?", member.getId());
        confirm(requestToken(), NEW_PASSWORD).andExpect(status().isNoContent());
        login(NEW_PASSWORD).andExpect(status().isOk());
        assertEquals("SUSPENDED",
                db.queryForObject("SELECT status FROM members WHERE id=?", String.class, member.getId()));
    }

    @Test
    void simultaneousRequestsSendOneMail() throws Exception {
        together(8, () -> mvc.perform(post("/api/v1/auth/password-reset/request").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("email", member.getEmail())))).andReturn().getResponse().getStatus())
                .forEach(status -> assertEquals(202, status));
        awaitBackground();
        assertEquals(1, mail.sent.size());
        assertEquals(1, tokenCount());
    }

    @Test
    void limitsMailsPerMemberAndPerDay() throws Exception {
        // 날이 바뀌는 순간에 돌아도 같은 날로 세도록 오늘 0시 이후의 시각으로 넣는다.
        insertTokens(member, 4);
        request(member.getEmail()).andExpect(status().isAccepted());
        assertEquals(1, mail.sent.size());
        db.update("UPDATE password_reset_tokens SET created_at = UTC_DATE() WHERE member_id=?", member.getId());
        request(member.getEmail()).andExpect(status().isAccepted());
        assertEquals(1, mail.sent.size());

        // 전체 상한에 닿으면 이메일과 관계없이 모두에게 같은 안내를 준다.
        insertTokens(insertMember(), 80);
        for (String email : new String[]{member.getEmail(), "unknown-" + member.getEmail()}) {
            request(email).andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.code").value("PASSWORD_RESET_CLOSED"));
        }
        assertEquals(1, mail.sent.size());
    }

    private void insertTokens(Member target, int count) {
        for (int i = 0; i < count; i++) {
            db.update("""
                    INSERT INTO password_reset_tokens(member_id, token_hash, expires_at, created_at)
                    VALUES (?, ?, UTC_DATE() + INTERVAL 2 DAY, UTC_DATE())
                    """, target.getId(), tokens.hashRefreshToken(UUID.randomUUID().toString()));
        }
    }

    @Test
    void rejectsUnknownExpiredAndWithdrawnTokensTheSameWay() throws Exception {
        String token = requestToken();
        assertInvalid(confirm("no-such-token", NEW_PASSWORD));

        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP(6) WHERE id=?", member.getId());
        assertInvalid(confirm(token, NEW_PASSWORD));
        db.update("UPDATE members SET status='ACTIVE', withdrawn_at=NULL WHERE id=?", member.getId());

        db.update("""
                UPDATE password_reset_tokens
                SET created_at = UTC_TIMESTAMP(6) - INTERVAL 31 MINUTE, expires_at = UTC_TIMESTAMP(6) - INTERVAL 1 MINUTE
                WHERE member_id=?
                """, member.getId());
        assertInvalid(confirm(token, NEW_PASSWORD));
        login(PASSWORD).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"short1!", "aaaaaaaaaaaaaaaaaaaaa", "has space1", "secret한글12"})
    void invalidNewPasswordDoesNotUseUpTheToken(String wrong, CapturedOutput output) throws Exception {
        String token = requestToken();
        confirm(token, wrong).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        assertFalse(output.getAll().contains(wrong));
        confirm(token, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void sameTokenSucceedsOnlyOnceWhenUsedTogether() throws Exception {
        String token = requestToken();
        List<Integer> statuses = together(6, () -> confirm(token, NEW_PASSWORD).andReturn().getResponse().getStatus());
        assertEquals(1, statuses.stream().filter(status -> status == 204).count(), statuses::toString);
        assertEquals(5, statuses.stream().filter(status -> status == 400).count(), statuses::toString);
    }

    private <T> List<T> together(int count, Callable<T> action) throws Exception {
        try (var pool = Executors.newFixedThreadPool(count)) {
            var start = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return action.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    @Test
    void mailFailureIsNotToldToTheCaller(CapturedOutput output) throws Exception {
        mail.failing = true;
        request(member.getEmail()).andExpect(status().isAccepted());
        assertTrue(output.getAll().contains("비밀번호 재설정 메일을 보내지 못함: 메일 발송 실패: HTTP 500"));
        assertFalse(output.getAll().contains(member.getEmail()));
    }

    @Test
    void rejectsEveryoneWhenTooManyRequestsAreWaiting() throws Exception {
        var release = new CountDownLatch(1);
        List<Future<?>> waiting = new ArrayList<>();
        try {
            // 메일을 보내는 자리 2개와 기다리는 자리 100개를 모두 채운다.
            for (int i = 0; i < 102; i++) {
                waiting.add(executor.submit(() -> assertDoesNotThrow(() -> release.await())));
            }
            mvc.perform(post("/api/v1/auth/password-reset/request").contentType("application/json")
                            .content(json.writeValueAsBytes(Map.of("email", member.getEmail()))))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.code").value("PASSWORD_RESET_CLOSED"));
        } finally {
            release.countDown();
            // 자리가 비어야 다음에 맡기는 일이 거절되지 않는다.
            for (Future<?> task : waiting) {
                task.get(10, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    void withoutMailSettingsOnlyPasswordResetIsUnavailable() throws Exception {
        mail.configured = false;
        for (String email : new String[]{member.getEmail(), "unknown-" + member.getEmail()}) {
            request(email).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("MAIL_NOT_CONFIGURED"));
        }
        assertEquals(0, tokenCount());
        login(PASSWORD).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not-an-email"})
    void rejectsMalformedEmail(String email) throws Exception {
        request(email).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }
}
