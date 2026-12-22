package com.ssafy.bilim.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ChangeItemStatusRequest;
import com.ssafy.bilim.item.dto.DisposeItemRequest;
import com.ssafy.bilim.item.service.ItemService;
import com.ssafy.bilim.rental.dto.CompleteReturnRequest;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.service.RentalService;
import com.ssafy.bilim.rental.service.ReturnRequestService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// 실제 MySQL에서 상태 변경 SQL과 이력을 확인 (테스트가 끝나면 롤백)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ItemStatusIntegrationTest {
    @Autowired ItemService service;
    @Autowired ReturnRequestService returns;
    @Autowired RentalService rentals;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;

    private final String code = "TEST-" + UUID.randomUUID();
    private Long memberId;
    private Long itemId;

    @BeforeEach
    void createItem() {
        db.update("INSERT INTO members(email, name) VALUES (?, '상태테스트')", code + "@example.com");
        memberId = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        db.update("INSERT INTO items(name, management_code) VALUES ('전동드릴', ?)", code);
        itemId = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    @Test
    void adminCanPageThroughRepairsNewestFirst() throws Exception {
        change(ItemStatus.REPAIR, "배터리 고장");
        change(ItemStatus.AVAILABLE, "배터리 교체 완료");
        String path = "/api/v1/admin/items/" + itemId + "/status-history";
        mvc.perform(get(path).param("size", "1").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].fromStatus").value("REPAIR"))
                .andExpect(jsonPath("$.items[0].toStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.items[0].actorName").value("상태테스트"))
                .andExpect(jsonPath("$.items[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.items[0].reason").value("배터리 교체 완료"));
        mvc.perform(get(path).param("page", "2").param("size", "1").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].reason").value("배터리 고장"));
    }

    @Test
    void statusHistoryIsAdminOnlyAndRequiresExistingItem() throws Exception {
        String path = "/api/v1/admin/items/{id}/status-history";
        mvc.perform(get(path, itemId).with(user("member").roles("MEMBER"))).andExpect(status().isForbidden());
        mvc.perform(get(path, 0).with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound());
        mvc.perform(get(path, itemId).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
    }

    private ItemStatus change(ItemStatus status, String reason) {
        return change(status, reason, null);
    }

    private ItemStatus change(ItemStatus status, String reason, Long rentalId) {
        ChangeItemStatusRequest request = new ChangeItemStatusRequest();
        ReflectionTestUtils.setField(request, "status", status);
        ReflectionTestUtils.setField(request, "rentalId", rentalId);
        request.setReason(reason);
        return service.changeStatus(itemId, request, memberId).status();
    }

    private void insertRental(String returnedAt) {
        db.update("""
                INSERT INTO rentals(member_id, item_id, rental_days, item_name_snapshot, management_code_snapshot,
                                    rented_at, due_at, returned_at, return_effective_at)
                VALUES (?, ?, 1, '전동드릴', ?, '2026-12-01 00:00:00', '2026-12-02 00:00:00', ?, ?)
                """, memberId, itemId, code, returnedAt, returnedAt);
    }

    private List<String> histories() {
        return db.queryForList("""
                SELECT CONCAT(from_status, '>', to_status, ':', reason, ':', actor_id)
                FROM item_status_history WHERE item_id = ? ORDER BY id
                """, String.class, itemId);
    }

    @Test
    void repairAndLostRoundTripIsRecordedInOrder() {
        // 반납이 끝난 대여 이력은 상태 변경을 막지 않음
        insertRental("2026-12-01 12:00:00");

        assertEquals(ItemStatus.REPAIR, change(ItemStatus.REPAIR, "배터리 고장"));
        assertEquals(ItemStatus.AVAILABLE, change(ItemStatus.AVAILABLE, "수리 완료"));
        assertEquals(ItemStatus.LOST, change(ItemStatus.LOST, "보관함에 없음"));
        assertEquals(ItemStatus.AVAILABLE, change(ItemStatus.AVAILABLE, "다시 찾음"));

        assertEquals(List.of(
                "AVAILABLE>REPAIR:배터리 고장:" + memberId,
                "REPAIR>AVAILABLE:수리 완료:" + memberId,
                "AVAILABLE>LOST:보관함에 없음:" + memberId,
                "LOST>AVAILABLE:다시 찾음:" + memberId), histories());
    }

    @Test
    void itemLostDuringRentalStaysLost() {
        insertRental(null);
        db.update("UPDATE items SET status = 'LOST' WHERE id = ?", itemId);

        BusinessException error = assertThrows(BusinessException.class,
                () -> change(ItemStatus.AVAILABLE, "찾음"));

        assertEquals(ErrorCode.ACTIVE_RENTAL_EXISTS, error.getErrorCode());
        assertEquals("LOST", db.queryForObject("SELECT status FROM items WHERE id = ?", String.class, itemId));
        assertEquals(List.of(), histories());
    }

    private Long rentNow() {
        return rentals.createRental(memberId, new CreateRentalRequest(itemId, 3)).rentalId();
    }

    private Long insertAdmin() {
        db.update("INSERT INTO members(email, name, role) VALUES (?, '관리자', 'ADMIN')", code + "-a@example.com");
        return db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private void fails(ErrorCode code, Executable action) {
        assertEquals(code, assertThrows(BusinessException.class, action).getErrorCode());
    }

    @Test
    void losingRentedItemKeepsRentalOpenAndRejectsPendingReturn() {
        Long rentalId = rentNow();
        Long requestId = returns.apply(memberId, rentalId, "반납할게요").returnRequestId();

        assertEquals(ItemStatus.LOST, change(ItemStatus.LOST, "회원이 잃어버렸다고 함", rentalId));

        assertNull(db.queryForObject("SELECT returned_at FROM rentals WHERE id = ?", Object.class, rentalId));
        Map<String, Object> request = db.queryForMap("SELECT * FROM return_requests WHERE id = ?", requestId);
        assertEquals("REJECTED", request.get("status"));
        assertEquals(memberId, ((Number) request.get("resolved_by")).longValue());
        assertNotNull(request.get("resolved_at"));
        assertTrue(request.get("public_reason").toString().startsWith("대여 중인 물품이 분실로 처리되어"));
        assertEquals("RENTED>LOST:회원이 잃어버렸다고 함:" + memberId, histories().getLast());
        assertEquals(rentalId, db.queryForObject(
                "SELECT rental_id FROM item_status_history WHERE item_id = ? AND to_status = 'LOST'",
                Long.class, itemId));
    }

    @Test
    void itemLostDuringRentalCannotSkipReturn() {
        Long rentalId = rentNow();
        change(ItemStatus.LOST, "분실", rentalId); // 대기 신청이 없어도 처리됨

        fails(ErrorCode.ACTIVE_RENTAL_EXISTS, () -> change(ItemStatus.AVAILABLE, "찾음", rentalId));
        fails(ErrorCode.ITEM_STATUS_NOT_CHANGEABLE, () -> change(ItemStatus.REPAIR, "파손", rentalId));
        DisposeItemRequest dispose = new DisposeItemRequest();
        ReflectionTestUtils.setField(dispose, "reason", "폐기");
        fails(ErrorCode.ITEM_IN_USE, () -> service.dispose(itemId, dispose, memberId));
        fails(ErrorCode.RETURN_CONFLICT, () -> returns.apply(memberId, rentalId, null));
    }

    @Test
    void foundItemCanBeReturnedWithNewRequest() {
        Long rentalId = rentNow();
        Long adminId = insertAdmin();
        Long rejected = returns.apply(memberId, rentalId, null).returnRequestId();
        change(ItemStatus.LOST, "분실", rentalId);
        assertEquals(ItemStatus.RENTED, change(ItemStatus.RENTED, "회원이 찾음", rentalId));

        var input = new CompleteReturnRequest(ItemStatus.AVAILABLE, "정상 회수", null);
        Long requested = returns.apply(memberId, rentalId, null).returnRequestId();
        fails(ErrorCode.RETURN_CONFLICT, () -> returns.complete(adminId, rejected, input));
        returns.complete(adminId, requested, input);

        assertEquals("AVAILABLE", db.queryForObject("SELECT status FROM items WHERE id = ?", String.class, itemId));
        assertNotNull(db.queryForObject("SELECT returned_at FROM rentals WHERE id = ?", Object.class, rentalId));
        assertEquals(List.of("REJECTED", "COMPLETED"), db.queryForList(
                "SELECT status FROM return_requests WHERE rental_id = ? ORDER BY id", String.class, rentalId));
    }

    @Test
    void itemLostWithoutRentalCannotBecomeRented() {
        insertRental("2026-12-01 12:00:00");
        Long returned = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        change(ItemStatus.LOST, "보관함에 없음");

        fails(ErrorCode.ITEM_STATUS_NOT_CHANGEABLE, () -> change(ItemStatus.RENTED, "찾음"));
        fails(ErrorCode.ITEM_STATUS_NOT_CHANGEABLE, () -> change(ItemStatus.RENTED, "찾음", returned));
    }

    @Test
    void memberCannotCallAdminItemApis() throws Exception {
        String items = "/api/v1/admin/items";
        for (var request : List.of(
                get(items), get(items + "/" + itemId), post(items), put(items + "/" + itemId),
                patch(items + "/" + itemId + "/status"), post(items + "/" + itemId + "/dispose"))) {
            mvc.perform(request.with(user("member").roles("MEMBER"))).andExpect(status().isForbidden());
        }
        assertEquals(List.of(), histories());
    }
}
