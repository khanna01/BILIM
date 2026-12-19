package com.ssafy.bilim.admin;

import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.UUID;

// 관리자 조회 테스트용 데이터. 호출하는 테스트의 트랜잭션에서 만들어지고 함께 롤백된다.
class RentalFixture {
    private final JdbcTemplate db;
    private final LocalDateTime now;

    RentalFixture(JdbcTemplate db, LocalDateTime now) {
        this.db = db;
        this.now = now;
    }

    private long lastId() {
        return db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    long member(String name) {
        db.update("INSERT INTO members(email, name) VALUES (?, ?)", UUID.randomUUID() + "@example.com", name);
        return lastId();
    }

    long item(String name, String code, String status) {
        db.update("INSERT INTO items(name, management_code, status) VALUES (?, ?, ?)", name, code, status);
        return lastId();
    }

    // 대여 기간은 1일로 고정하고 반납 기한을 기준으로 만든다.
    long rental(long memberId, String itemName, LocalDateTime dueAt) {
        String code = "T-" + UUID.randomUUID().toString().substring(0, 13);
        long itemId = item(itemName, code, "RENTED");
        db.update("""
                INSERT INTO rentals(member_id, item_id, rental_days, item_name_snapshot,
                                    management_code_snapshot, rented_at, due_at)
                VALUES (?, ?, 1, ?, ?, ?, ?)
                """, memberId, itemId, itemName, code, dueAt.minusDays(1), dueAt);
        return lastId();
    }

    long request(long rentalId, String status, LocalDateTime requestedAt) {
        boolean pending = status.equals("PENDING");
        db.update("""
                INSERT INTO return_requests(rental_id, status, member_message, requested_at,
                                            resolved_at, resolved_by, public_reason)
                SELECT id, ?, '구성품 포함', ?, ?, IF(?, NULL, member_id), ? FROM rentals WHERE id = ?
                """, status, requestedAt, pending ? null : now, pending,
                status.equals("REJECTED") ? "구성품 누락" : null, rentalId);
        return lastId();
    }

    long complete(long rentalId, LocalDateTime requestedAt) {
        long requestId = request(rentalId, "COMPLETED", requestedAt);
        db.update("UPDATE rentals SET returned_at = ?, return_effective_at = ? WHERE id = ?",
                now, requestedAt, rentalId);
        return requestId;
    }
}
