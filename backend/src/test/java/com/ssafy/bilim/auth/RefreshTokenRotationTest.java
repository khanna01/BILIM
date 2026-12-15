package com.ssafy.bilim.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.bilim.auth.dto.LoginSessionResult;
import com.ssafy.bilim.auth.mapper.LoginSessionMapper;
import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.auth.util.RefreshTokenGenerator;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Transactional
class RefreshTokenRotationTest {
    @Autowired LoginSessionService sessions;
    @Autowired LoginSessionMapper mapper;
    @Autowired MemberMapper members;
    @Autowired RefreshTokenGenerator tokens;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate transactions;

    private Member createMember() {
        Member member = new Member("갱신테스트", UUID.randomUUID() + "@example.invalid", null);
        members.insert(member);
        return member;
    }

    private void assertStored(LoginSessionResult session) {
        byte[] hash = db.queryForObject("""
                SELECT token_hash FROM refresh_sessions
                WHERE id = ? AND member_id = ?
                """, byte[].class, session.sessionId(), session.memberId());
        assertTrue(MessageDigest.isEqual(hash, tokens.hashRefreshToken(session.refreshToken())));
    }

    private void assertRejected(String token, ErrorCode expected) {
        var error = assertThrows(BusinessException.class, () -> sessions.rotateRefreshToken(token));
        assertEquals(expected, error.getErrorCode());
        assertEquals(HttpStatus.UNAUTHORIZED, error.getErrorCode().getStatus());
    }

    @Test
    void rotatesOnlyOneSessionAndPreservesItsExpiry() {
        Long id = createMember().getId();
        var original = sessions.createSession(id);
        var other = sessions.createSession(id);
        String expirySql = "SELECT expires_at FROM refresh_sessions WHERE id = ?";
        var expiry = db.queryForObject(expirySql, LocalDateTime.class, original.sessionId());

        var rotated = sessions.rotateRefreshToken(original.refreshToken());

        assertEquals(id, rotated.memberId());
        assertEquals(original.sessionId(), rotated.sessionId());
        assertFalse(original.refreshToken().equals(rotated.refreshToken()));
        assertEquals(expiry, db.queryForObject(expirySql, LocalDateTime.class, rotated.sessionId()));
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM refresh_sessions WHERE member_id=?", Integer.class, id));
        assertStored(rotated);
        assertStored(other);
        assertRejected(original.refreshToken(), ErrorCode.INVALID_REFRESH_TOKEN);
        assertStored(sessions.rotateRefreshToken(rotated.refreshToken()));
    }

    @Test
    void rejectsUnknownToken() {
        assertRejected(tokens.createRefreshToken(), ErrorCode.INVALID_REFRESH_TOKEN);
    }

    @Test
    void rejectsWithdrawnMember() {
        var original = sessions.createSession(createMember().getId());
        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP(6) WHERE id=?",
                original.memberId());
        assertRejected(original.refreshToken(), ErrorCode.INVALID_SESSION);
        assertStored(original);
    }

    @Test
    void rejectsExpiredSessionEvenAtUpdate() {
        var original = sessions.createSession(createMember().getId());
        db.update("""
                UPDATE refresh_sessions SET created_at=UTC_TIMESTAMP(6) - INTERVAL 2 DAY,
                    expires_at=UTC_TIMESTAMP(6) - INTERVAL 1 DAY WHERE id=?
                """, original.sessionId());
        assertInactive(original);
    }

    @Test
    void rejectsRevokedSessionEvenAtUpdate() {
        var original = sessions.createSession(createMember().getId());
        db.update("UPDATE refresh_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE id=?", original.sessionId());
        assertInactive(original);
    }

    private void assertInactive(LoginSessionResult original) {
        assertRejected(original.refreshToken(), ErrorCode.INVALID_SESSION);
        assertEquals(0, mapper.updateTokenHash(tokens.hashRefreshToken(original.refreshToken()),
                tokens.hashRefreshToken(tokens.createRefreshToken())));
        assertStored(original);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentRefreshHasOnlyOneWinner() throws Exception {
        // 두 스레드가 독립 트랜잭션에서 같은 세션을 읽도록 준비 데이터를 먼저 커밋한다.
        Member member = createMember();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var original = sessions.createSession(member.getId());
            var start = new CyclicBarrier(2);
            Callable<Optional<LoginSessionResult>> attempt = () -> {
                start.await(5, TimeUnit.SECONDS);
                try {
                    return Optional.of(sessions.rotateRefreshToken(original.refreshToken()));
                } catch (BusinessException e) {
                    assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, e.getErrorCode());
                    return Optional.empty();
                }
            };
            var futures = pool.invokeAll(List.of(attempt, attempt), 15, TimeUnit.SECONDS);
            var first = futures.get(0).get();
            var second = futures.get(1).get();
            assertTrue(first.isPresent() ^ second.isPresent());
            var winner = first.orElseGet(second::orElseThrow);
            assertEquals(original.sessionId(), winner.sessionId());
            assertRejected(original.refreshToken(), ErrorCode.INVALID_REFRESH_TOKEN);
            assertStored(winner);
        } finally {
            removeCommittedMember(member);
        }
    }

    private void removeCommittedMember(Member member) {
        transactions.executeWithoutResult(status -> {
            db.update("DELETE FROM refresh_sessions WHERE member_id=?", member.getId());
            db.update("DELETE FROM members WHERE id=? AND email=?", member.getId(), member.getEmail());
        });
    }

    @Test
    void revokeAllAllowsZeroSessionsAndPreservesOriginalRevocationTime() {
        Long id = createMember().getId();
        sessions.revokeAllSessions(id);
        var first = sessions.createSession(id);
        db.update("UPDATE refresh_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE id=?", first.sessionId());
        String sql = "SELECT revoked_at FROM refresh_sessions WHERE id=?";
        var initial = db.queryForObject(sql, LocalDateTime.class, first.sessionId());
        sessions.createSession(id);
        sessions.revokeAllSessions(id);
        sessions.revokeAllSessions(id);
        assertEquals(initial, db.queryForObject(sql, LocalDateTime.class, first.sessionId()));
    }

    @Test
    void cannotRevokeAnotherMembersSession() {
        var original = sessions.createSession(createMember().getId());
        Long otherId = createMember().getId();
        var error = assertThrows(BusinessException.class,
                () -> sessions.revokeSession(otherId, original.sessionId()));
        assertEquals(ErrorCode.INVALID_SESSION, error.getErrorCode());
        assertEquals(1, db.queryForObject(
                "SELECT COUNT(*) FROM refresh_sessions WHERE id=? AND revoked_at IS NULL",
                Integer.class, original.sessionId()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentRefreshCannotUndoRevocation(boolean allSessions) throws Exception {
        Member member = createMember();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var original = sessions.createSession(member.getId());
            var start = new CyclicBarrier(2);
            var rotation = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                try {
                    return Optional.of(sessions.rotateRefreshToken(original.refreshToken()));
                } catch (BusinessException e) {
                    assertEquals(ErrorCode.INVALID_SESSION, e.getErrorCode());
                    return Optional.<LoginSessionResult>empty();
                }
            });
            var revocation = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                if (allSessions) {
                    sessions.revokeAllSessions(member.getId());
                } else {
                    sessions.revokeSession(member.getId(), original.sessionId());
                }
                return null;
            });
            revocation.get(15, TimeUnit.SECONDS);
            var rotated = rotation.get(15, TimeUnit.SECONDS);
            assertEquals(1, db.queryForObject(
                    "SELECT COUNT(*) FROM refresh_sessions WHERE id=? AND revoked_at IS NOT NULL",
                    Integer.class, original.sessionId()));
            // 갱신이 먼저 끝나도 새 토큰으로 세션을 되살릴 수 없어야 한다.
            assertRejected(original.refreshToken(), rotated.isPresent()
                    ? ErrorCode.INVALID_REFRESH_TOKEN : ErrorCode.INVALID_SESSION);
            rotated.ifPresent(pair -> assertRejected(pair.refreshToken(), ErrorCode.INVALID_SESSION));
        } finally {
            removeCommittedMember(member);
        }
    }
}
