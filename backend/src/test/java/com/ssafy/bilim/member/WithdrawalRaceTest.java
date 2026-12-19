package com.ssafy.bilim.member;

import com.ssafy.bilim.auth.dto.LoginRequest;
import com.ssafy.bilim.auth.service.AuthService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.dto.WithdrawRequest;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.service.WithdrawalService;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.service.RentalService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

// 여러 연결이 서로의 커밋을 봐야 하므로 테스트 트랜잭션 없이 실제로 커밋하고, 끝나면 지운다.
@SpringBootTest
class WithdrawalRaceTest {
    private static final WithdrawRequest REQUEST = new WithdrawRequest("old-password1");

    @Autowired WithdrawalService withdrawals;
    @Autowired RentalService rentals;
    @Autowired AuthService auth;
    @Autowired MemberMapper members;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate transactions;

    private final String code = "T" + UUID.randomUUID();
    private final String email = UUID.randomUUID() + "@example.invalid";
    private Long memberId;
    private Long itemId;

    @BeforeEach
    void commitFixture() {
        var member = new Member("경합테스트", email, encoder.encode(REQUEST.password()));
        members.insert(member);
        memberId = member.getId();
        db.update("INSERT INTO items(name,management_code) VALUES ('우산',?)", code);
        itemId = db.queryForObject("SELECT id FROM items WHERE management_code=?", Long.class, code);
    }

    @AfterEach
    void removeFixture() {
        db.update("DELETE FROM item_status_history WHERE item_id=?", itemId);
        db.update("DELETE FROM rentals WHERE item_id=?", itemId);
        db.update("DELETE FROM items WHERE id=?", itemId);
        db.update("DELETE FROM refresh_sessions WHERE member_id=?", memberId);
        db.update("DELETE FROM member_status_history WHERE member_id=?", memberId);
        db.update("DELETE FROM members WHERE id=?", memberId);
    }

    private void rent() {
        rentals.createRental(memberId, new CreateRentalRequest(itemId, 1));
    }

    private void withdraw() {
        withdrawals.withdraw(memberId, REQUEST);
    }

    // first를 커밋하기 직전에 second를 시작해, 잠금을 기다린 뒤 커밋된 결과를 보고 거절하는지 확인한다.
    private void secondWaitsAndFails(Runnable first, Runnable second, ErrorCode expected) throws Exception {
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<?> waiting = transactions.execute(status -> {
                first.run();
                var submitted = pool.submit(second);
                assertThrows(TimeoutException.class, () -> submitted.get(1, TimeUnit.SECONDS));
                return submitted;
            });
            var failure = assertThrows(ExecutionException.class, () -> waiting.get(10, TimeUnit.SECONDS));
            assertEquals(expected, assertInstanceOf(BusinessException.class, failure.getCause()).getErrorCode());
        }
    }

    private int count(String sql, Long id) {
        return db.queryForObject(sql, Integer.class, id);
    }

    @Test
    void rentalCommittedFirstBlocksWithdrawal() throws Exception {
        secondWaitsAndFails(this::rent, this::withdraw, ErrorCode.UNRETURNED_RENTAL_EXISTS);
        assertEquals(1, count("SELECT COUNT(*) FROM members WHERE id=? AND status='ACTIVE'", memberId));
    }

    @Test
    void withdrawalCommittedFirstBlocksRental() throws Exception {
        secondWaitsAndFails(this::withdraw, this::rent, ErrorCode.MEMBER_NOT_RENTABLE);
        assertEquals(0, count("SELECT COUNT(*) FROM rentals WHERE member_id=?", memberId));
        assertEquals(1, count("SELECT COUNT(*) FROM items WHERE id=? AND status='AVAILABLE'", itemId));
    }

    @Test
    void loginDuringWithdrawalCannotCreateSession() throws Exception {
        secondWaitsAndFails(this::withdraw, () -> auth.login(new LoginRequest(email, REQUEST.password())),
                ErrorCode.INVALID_CREDENTIALS);
        assertEquals(0, count("SELECT COUNT(*) FROM refresh_sessions WHERE member_id=?", memberId));
    }

    @Test
    void repeatedWithdrawalIsProcessedOnce() throws Exception {
        secondWaitsAndFails(this::withdraw, this::withdraw, ErrorCode.INVALID_SESSION);
        assertEquals(1, count("SELECT COUNT(*) FROM member_status_history WHERE member_id=?", memberId));
    }
}
