package com.ssafy.bilim.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ChangeItemStatusRequest;
import com.ssafy.bilim.item.service.ItemService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

    private ItemStatus change(ItemStatus status, String reason) {
        ChangeItemStatusRequest request = new ChangeItemStatusRequest();
        ReflectionTestUtils.setField(request, "status", status);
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
