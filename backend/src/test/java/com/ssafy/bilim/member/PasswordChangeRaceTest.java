package com.ssafy.bilim.member;

import com.ssafy.bilim.auth.dto.LoginRequest;
import com.ssafy.bilim.auth.service.AuthService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.dto.ChangePasswordRequest;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.service.MyInfoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

// 여러 연결이 서로의 커밋을 봐야 하므로 테스트 트랜잭션 없이 실제로 커밋하고, 끝나면 지운다.
@SpringBootTest
class PasswordChangeRaceTest {
    private static final String PASSWORD = "old-password1";
    private static final String NEW_PASSWORD = "new-password2";

    @Autowired AuthService auth;
    @Autowired MyInfoService myInfo;
    @Autowired MemberMapper members;
    @MockitoSpyBean PasswordEncoder encoder;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate transactions;

    private Member member;

    @BeforeEach
    void commitMember() {
        member = new Member("경합테스트", UUID.randomUUID() + "@example.invalid", encoder.encode(PASSWORD));
        members.insert(member);
    }

    @AfterEach
    void removeMember() {
        db.update("DELETE FROM refresh_sessions WHERE member_id=?", member.getId());
        db.update("DELETE FROM members WHERE id=? AND email=?", member.getId(), member.getEmail());
    }

    @Test
    void loginWithOldPasswordCannotOutliveTheChange() throws Exception {
        try (var pool = Executors.newSingleThreadExecutor()) {
            // 옛 비밀번호 로그인이 대조를 마친 것을 확인한 뒤에 변경을 커밋한다.
            var compared = new CountDownLatch(1);
            Future<?> login = transactions.execute(status -> {
                myInfo.changePassword(member.getId(), new ChangePasswordRequest(PASSWORD, NEW_PASSWORD));
                doAnswer(call -> {
                    Object matched = call.callRealMethod();
                    compared.countDown();
                    return matched;
                }).when(encoder).matches(any(), any());
                var waiting = pool.submit(() -> auth.login(new LoginRequest(member.getEmail(), PASSWORD)));
                assertTrue(assertDoesNotThrow(() -> compared.await(20, TimeUnit.SECONDS)));
                assertThrows(TimeoutException.class, () -> waiting.get(300, TimeUnit.MILLISECONDS));
                return waiting;
            });
            var failure = assertThrows(ExecutionException.class, () -> login.get(10, TimeUnit.SECONDS));
            var cause = assertInstanceOf(BusinessException.class, failure.getCause());
            assertEquals(ErrorCode.INVALID_CREDENTIALS, cause.getErrorCode());
        }
        assertEquals(0, db.queryForObject(
                "SELECT COUNT(*) FROM refresh_sessions WHERE member_id=? AND revoked_at IS NULL",
                Integer.class, member.getId()));
        assertNotNull(auth.login(new LoginRequest(member.getEmail(), NEW_PASSWORD)).accessToken());
    }
}
