package com.ssafy.bilim.admin;

import com.ssafy.bilim.admin.dto.AdminRentalResponse;
import com.ssafy.bilim.admin.dto.AdminRentalSearch;
import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.admin.service.AdminRentalQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// 실제 MySQL에서 실행하고 롤백한다. 기존 데이터와 섞이지 않도록 매번 고유한 이름으로 검색한다.
@SpringBootTest
@Transactional
class AdminRentalQueryTest {
    private static final PageQuery FIRST_PAGE = new PageQuery(1, 20);

    @Autowired AdminRentalQueryService queries;
    @Autowired RentalMapper rentals;
    @Autowired JdbcTemplate db;

    private final String key = UUID.randomUUID().toString().substring(0, 8);
    private final LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    private long memberId;

    @BeforeEach
    void createMember() {
        memberId = insertMember("회원" + key);
    }

    private long lastId() {
        return db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private long insertMember(String name) {
        db.update("INSERT INTO members(email, name) VALUES (?, ?)", UUID.randomUUID() + "@example.com", name);
        return lastId();
    }

    // 대여 기간은 1일로 고정하고 반납 기한을 기준으로 만든다.
    private long insertRental(long member, String itemName, LocalDateTime dueAt) {
        String code = "T-" + UUID.randomUUID().toString().substring(0, 13);
        db.update("INSERT INTO items(name, management_code, status) VALUES (?, ?, 'RENTED')", itemName, code);
        db.update("""
                INSERT INTO rentals(member_id, item_id, rental_days, item_name_snapshot,
                                    management_code_snapshot, rented_at, due_at)
                VALUES (?, ?, 1, ?, ?, ?, ?)
                """, member, lastId(), itemName, code, dueAt.minusDays(1), dueAt);
        return lastId();
    }

    private void request(long rentalId, String status, LocalDateTime requestedAt) {
        boolean pending = status.equals("PENDING");
        db.update("""
                INSERT INTO return_requests(rental_id, status, requested_at, resolved_at, resolved_by, public_reason)
                VALUES (?, ?, ?, ?, ?, ?)
                """, rentalId, status, requestedAt, pending ? null : now, pending ? null : memberId,
                status.equals("REJECTED") ? "구성품 누락" : null);
    }

    private void complete(long rentalId, LocalDateTime requestedAt) {
        request(rentalId, "COMPLETED", requestedAt);
        db.update("UPDATE rentals SET returned_at = ?, return_effective_at = ? WHERE id = ?",
                now, requestedAt, rentalId);
    }

    private PageResponse<AdminRentalResponse> search(String keyword, RentalProgress progress) {
        return queries.getRentals(new AdminRentalSearch(keyword, progress, null, null), FIRST_PAGE);
    }

    private static List<Long> ids(PageResponse<AdminRentalResponse> page) {
        return page.items().stream().map(AdminRentalResponse::rentalId).toList();
    }

    private AdminRentalResponse only(long rentalId) {
        return search(key, null).items().stream()
                .filter(rental -> rental.rentalId() == rentalId).findFirst().orElseThrow();
    }

    @Test
    void searchesMemberNameItemNameAndManagementCode() {
        long rental = insertRental(memberId, "우산" + key, now.plusDays(1));
        insertRental(insertMember("다른 회원"), "다른 물품", now.plusDays(1));

        var found = only(rental);
        assertEquals(memberId, found.memberId());
        assertEquals("회원" + key, found.memberName());
        assertEquals("우산" + key, found.itemName());
        assertEquals(now, found.rentedAt());
        assertEquals(now.plusDays(1), found.dueAt());

        assertEquals(List.of(rental), ids(search("회원" + key, null)));
        assertEquals(List.of(rental), ids(search("우산" + key, null)));
        assertEquals(List.of(rental), ids(search(found.managementCode(), null)));
        assertEquals(0, search("없는이름" + key, null).total());
    }

    @Test
    void separatesUnreturnedAndReturned() {
        long open = insertRental(memberId, "우산", now.plusDays(1));
        long done = insertRental(memberId, "충전기", now.minusDays(1));
        complete(done, now.minusDays(2));

        assertEquals(List.of(open, done), ids(search(key, null)));
        assertEquals(List.of(open), ids(search(key, RentalProgress.UNRETURNED)));
        assertEquals(List.of(done), ids(search(key, RentalProgress.RETURNED)));
        assertEquals(now, only(done).returnedAt());
    }

    @Test
    void filtersByItemAndMember() {
        long rental = insertRental(memberId, "우산", now.plusDays(1));
        insertRental(memberId, "충전기", now.plusDays(1));
        long itemId = only(rental).itemId();

        assertEquals(List.of(rental), ids(queries.getRentals(
                new AdminRentalSearch(null, null, itemId, null), FIRST_PAGE)));
        assertEquals(2, queries.getRentals(
                new AdminRentalSearch(null, null, null, memberId), FIRST_PAGE).total());
    }

    @Test
    void pagesDoNotOverlapAndShareTotal() {
        for (int i = 0; i < 5; i++) {
            insertRental(memberId, "우산", now.plusDays(1)); // 대여 시각이 같아도 순서가 고정돼야 한다.
        }
        var search = new AdminRentalSearch(key, null, null, null);
        var first = queries.getRentals(search, new PageQuery(1, 2));
        var second = queries.getRentals(search, new PageQuery(2, 2));
        var third = queries.getRentals(search, new PageQuery(3, 2));
        var beyond = queries.getRentals(search, new PageQuery(4, 2));

        var all = new java.util.ArrayList<>(ids(first));
        all.addAll(ids(second));
        all.addAll(ids(third));
        assertEquals(5, all.stream().distinct().count());
        assertEquals(List.of(2, 2, 1, 0), List.of(first.items().size(), second.items().size(),
                third.items().size(), beyond.items().size()));
        assertEquals(List.of(5L, 5L, 5L, 5L),
                List.of(first.total(), second.total(), third.total(), beyond.total()));
    }

    @Test
    void marksPendingAndOverdueSeparately() {
        long late = insertRental(memberId, "신청 없음", now.minusHours(1));
        long onTimeRequest = insertRental(memberId, "기한 내 신청", now.minusHours(2));
        request(onTimeRequest, "PENDING", now.minusHours(3));
        long sameTimeRequest = insertRental(memberId, "기한과 같은 신청", now.minusHours(2));
        request(sameTimeRequest, "PENDING", now.minusHours(2));
        long lateRequest = insertRental(memberId, "늦은 신청", now.minusHours(2));
        request(lateRequest, "PENDING", now.minusHours(1));
        long rejected = insertRental(memberId, "반려", now.minusHours(2));
        request(rejected, "REJECTED", now.minusHours(3));
        long lateReturn = insertRental(memberId, "지연 반납 완료", now.minusHours(2));
        complete(lateReturn, now.minusHours(1));
        long notDue = insertRental(memberId, "기한 전", now.plusHours(1));

        assertFlags(late, false, true);
        assertFlags(onTimeRequest, true, false);
        assertFlags(sameTimeRequest, true, false);
        assertFlags(lateRequest, true, true);
        assertFlags(rejected, false, true);
        assertFlags(lateReturn, false, false);
        assertFlags(notDue, false, false);
    }

    private void assertFlags(long rentalId, boolean pending, boolean overdue) {
        var rental = only(rentalId);
        assertEquals(pending, rental.returnPending(), rental.itemName());
        assertEquals(overdue, rental.overdue(), rental.itemName());
    }

    @Test
    void overdueFlagMatchesRentalRestriction() {
        insertRental(memberId, "연체", now.minusHours(1));
        long other = insertMember("정상" + key);
        long pending = insertRental(other, "기한 내 신청", now.minusHours(1));
        request(pending, "PENDING", now.minusHours(2));

        assertEquals(1, rentals.existsOverdueRental(memberId, now));
        assertEquals(0, rentals.existsOverdueRental(other, now));
        assertEquals(1, search(key, null).items().stream().filter(AdminRentalResponse::overdue).count());
    }
}
