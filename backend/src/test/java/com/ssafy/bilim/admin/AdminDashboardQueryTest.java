package com.ssafy.bilim.admin;

import com.ssafy.bilim.admin.dto.AdminDashboardResponse;
import com.ssafy.bilim.admin.dto.AdminRentalResponse;
import com.ssafy.bilim.admin.dto.AdminRentalSearch;
import com.ssafy.bilim.admin.dto.AdminReturnRequestResponse;
import com.ssafy.bilim.admin.dto.OverdueMemberResponse;
import com.ssafy.bilim.admin.dto.OverdueRentalResponse;
import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.admin.mapper.OverdueMapper;
import com.ssafy.bilim.admin.service.AdminDashboardService;
import com.ssafy.bilim.admin.service.AdminRentalQueryService;
import com.ssafy.bilim.admin.service.AdminReturnRequestQueryService;
import com.ssafy.bilim.admin.service.OverdueQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.service.ItemService;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

// 실제 MySQL에서 실행하고 롤백한다. 기존 데이터가 있어도 통과하도록 준비 전후의 증가분을 비교한다.
@SpringBootTest
@Transactional
class AdminDashboardQueryTest {
    @Autowired AdminDashboardService dashboard;
    @Autowired AdminRentalQueryService rentals;
    @Autowired AdminReturnRequestQueryService requests;
    @Autowired OverdueQueryService overdue;
    @Autowired ItemService items;
    @Autowired OverdueMapper overdueMapper;
    @Autowired RentalMapper rentalMapper;
    @Autowired JdbcTemplate db;
    @Autowired SqlSession sqlSession;

    private final LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    private RentalFixture data;
    private AdminDashboardResponse before;
    private long first;
    private long second;
    private long late;
    private long lateRequest;
    private long lost;
    private long onTimePending;
    private long latePending;

    @BeforeEach
    void prepare() {
        before = dashboard.getDashboard();
        data = new RentalFixture(db, now);
        first = data.member("첫째");
        second = data.member("둘째");
        // 첫째: 연체 3건(신청 없음, 늦은 신청, 분실), 둘째: 연체 1건(반려 뒤)
        late = data.rental(first, "신청 없음", now.minusMinutes(90));
        lateRequest = data.rental(first, "늦은 신청", now.minusMinutes(120));
        latePending = data.request(lateRequest, "PENDING", now.minusMinutes(75));
        lost = data.rental(first, "분실", now.minusDays(2));
        db.update("UPDATE items SET status = 'LOST' WHERE id = (SELECT item_id FROM rentals WHERE id = ?)", lost);
        long rejected = data.rental(second, "반려", now.minusMinutes(90)); // "신청 없음"과 기한이 같다
        data.request(rejected, "REJECTED", now.minusHours(2));
        // 연체가 아닌 대여: 기한 내 신청, 기한 전, 지연 반납 완료
        onTimePending = data.request(data.rental(second, "기한 내 신청", now.minusHours(1)),
                "PENDING", now.minusHours(2));
        data.rental(second, "기한 전", now.plusDays(1));
        data.complete(data.rental(second, "지연 반납", now.minusHours(3)), now.minusHours(1));
        // JdbcTemplate으로 넣은 데이터는 MyBatis가 모르므로, before 조회 때 기억한 결과를 비운다.
        sqlSession.clearCache();
    }

    private static <T> List<T> allPages(Function<PageQuery, PageResponse<T>> list) {
        var all = new ArrayList<T>();
        PageResponse<T> current;
        int page = 1;
        do {
            current = list.apply(new PageQuery(page++, 2));
            all.addAll(current.items());
        } while (!current.items().isEmpty());
        assertEquals(current.total(), all.size());
        assertEquals(all.size(), new HashSet<>(all).size(), "페이지끼리 겹치는 행이 없어야 한다");
        return all;
    }

    @Test
    void countsOnlyCurrentPendingAndOverdue() {
        var after = dashboard.getDashboard();
        assertEquals(2, after.returnPendingCount() - before.returnPendingCount());
        assertEquals(4, after.overdueRentalCount() - before.overdueRentalCount());
        assertEquals(2, after.overdueMemberCount() - before.overdueMemberCount());
        assertEquals(1, after.overduePendingCount() - before.overduePendingCount());
        assertEquals(6, after.itemCounts().get(ItemStatus.RENTED) - before.itemCounts().get(ItemStatus.RENTED));
        assertEquals(1, after.itemCounts().get(ItemStatus.LOST) - before.itemCounts().get(ItemStatus.LOST));
        assertEquals(ItemStatus.values().length, after.itemCounts().size());
    }

    // NFR-15: 현황 카드의 숫자와 연결된 목록의 전체 행 수가 같아야 한다.
    @Test
    void dashboardMatchesEveryLinkedList() {
        var counts = dashboard.getDashboard();
        var pending = allPages(page -> requests.getRequests(ReturnRequestStatus.PENDING, page));
        var overdueRentals = allPages(overdue::getOverdueRentals);
        var overdueMembers = allPages(overdue::getOverdueMembers);
        var unreturned = allPages(page -> rentals.getRentals(
                new AdminRentalSearch(null, RentalProgress.UNRETURNED, null, null), page));

        assertEquals(counts.returnPendingCount(), pending.size());
        assertEquals(counts.overdueRentalCount(), overdueRentals.size());
        assertEquals(counts.overdueMemberCount(), overdueMembers.size());
        assertEquals(counts.overduePendingCount(),
                overdueRentals.stream().filter(OverdueRentalResponse::returnPending).count());
        assertEquals(counts.overdueRentalCount(),
                overdueMembers.stream().mapToLong(OverdueMemberResponse::overdueCount).sum());

        // 전체 대여 목록의 표시와도 같고, 반납 대기·연체는 모두 미반납에 포함된다.
        assertEquals(new HashSet<>(overdueRentals.stream().map(OverdueRentalResponse::rentalId).toList()),
                new HashSet<>(unreturned.stream().filter(AdminRentalResponse::overdue)
                        .map(AdminRentalResponse::rentalId).toList()));
        assertEquals(new HashSet<>(pending.stream().map(AdminReturnRequestResponse::rentalId).toList()),
                new HashSet<>(unreturned.stream().filter(AdminRentalResponse::returnPending)
                        .map(AdminRentalResponse::rentalId).toList()));
        for (Map.Entry<ItemStatus, Long> count : counts.itemCounts().entrySet()) {
            assertEquals(count.getValue(), items.getItemsForAdmin(null, null, count.getKey(), new PageQuery(1, 1)).total());
        }
    }

    @Test
    void overdueTimeStopsAtPendingRequest() {
        var rows = allPages(overdue::getOverdueRentals);
        var noRequest = find(rows, late);
        assertFalse(noRequest.returnPending());
        assertTrue(noRequest.overdueMinutes() >= 90 && noRequest.overdueMinutes() < 95);
        var pending = find(rows, lateRequest);
        assertTrue(pending.returnPending());
        assertEquals(45, pending.overdueMinutes());
        assertFalse(find(rows, lost).returnPending());
    }

    private static OverdueRentalResponse find(List<OverdueRentalResponse> rows, long rentalId) {
        return rows.stream().filter(row -> row.rentalId() == rentalId).findFirst().orElseThrow();
    }

    // 같은 기준 시각을 넘겨 기한 경계와 신규 대여 제한이 목록과 같은 판정을 하는지 확인한다.
    @Test
    void dueTimeItselfIsNotOverdueInListAndRentalRestriction() {
        long member = data.member("경계");
        var dueAt = now.plusHours(1);
        long rental = data.rental(member, "경계", dueAt);

        assertFalse(isOverdue(rental, dueAt));
        assertEquals(0, rentalMapper.existsOverdueRental(member, dueAt));

        var justAfter = dueAt.plus(1, ChronoUnit.MICROS);
        assertTrue(isOverdue(rental, justAfter));
        assertEquals(1, rentalMapper.existsOverdueRental(member, justAfter));
        assertEquals(overdueMapper.countOverdueRentals(dueAt) + 1, overdueMapper.countOverdueRentals(justAfter));
        assertEquals(overdueMapper.countOverdueMembers(dueAt) + 1, overdueMapper.countOverdueMembers(justAfter));
    }

    private boolean isOverdue(long rentalId, LocalDateTime at) {
        int size = 100;
        for (int page = 1; ; page++) {
            var rows = overdueMapper.findOverdueRentals(at, new PageQuery(page, size));
            if (rows.stream().anyMatch(row -> row.rentalId() == rentalId)) return true;
            if (rows.size() < size) return false;
        }
    }

    @Test
    void groupsOverdueByMember() {
        var members = allPages(overdue::getOverdueMembers);
        var row = members.stream().filter(member -> member.memberId() == first).findFirst().orElseThrow();
        assertEquals("첫째", row.memberName());
        assertEquals(3, row.overdueCount());
        assertEquals(now.minusDays(2), row.earliestDueAt());
        assertEquals(1, members.stream().filter(member -> member.memberId() == second)
                .findFirst().orElseThrow().overdueCount());
    }

    @Test
    void separatesRequestsByStatusAndShowsOldestPendingFirst() {
        var pending = allPages(page -> requests.getRequests(ReturnRequestStatus.PENDING, page));
        var ids = pending.stream().map(AdminReturnRequestResponse::returnRequestId).toList();
        assertTrue(ids.indexOf(onTimePending) >= 0 && ids.indexOf(onTimePending) < ids.indexOf(latePending));
        var row = pending.get(ids.indexOf(latePending));
        assertEquals("첫째", row.memberName());
        assertEquals("늦은 신청", row.itemName());
        assertEquals("구성품 포함", row.memberMessage());
        assertEquals(now.minusMinutes(75), row.requestedAt());
        assertNull(row.resolvedAt());

        var completed = allPages(page -> requests.getRequests(ReturnRequestStatus.COMPLETED, page));
        assertTrue(completed.stream().allMatch(request -> request.status() == ReturnRequestStatus.COMPLETED
                && request.resolvedAt() != null));
        assertTrue(completed.stream().anyMatch(request -> request.memberId() == second));
    }
}
