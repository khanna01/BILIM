package com.ssafy.bilim.member;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class AdminMemberIntegrationTest {
    private static final String MEMBERS = "/api/v1/admin/members";

    @Autowired MockMvc mvc;
    @Autowired MemberMapper members;
    @Autowired RentalMapper rentals;
    @Autowired LoginSessionService sessions;
    @Autowired JwtTokenProvider jwt;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    // 다른 데이터가 있는 DB에서도 이 테스트의 회원만 검색되도록 이름에 넣는다.
    private final String tag = UUID.randomUUID().toString().substring(0, 12);
    private String adminToken;

    @BeforeEach
    void createAdmin() {
        Long admin = member("관리자", "ACTIVE");
        db.update("UPDATE members SET role='ADMIN' WHERE id=?", admin);
        adminToken = token(admin);
    }

    private String token(Long id) {
        return "Bearer " + jwt.createAccessToken(id, sessions.createSession(id).sessionId());
    }

    private Long member(String name, String status) {
        var created = new Member(name, UUID.randomUUID() + "@example.com", "stored-hash-" + tag);
        members.insert(created);
        db.update("UPDATE members SET status=?, withdrawn_at=IF(?='WITHDRAWN', UTC_TIMESTAMP(6), NULL) WHERE id=?",
                status, status, created.getId());
        return created.getId();
    }

    // 기한이 dueInDays일 뒤(음수면 지남)인 대여를 만든다.
    private long rent(Long memberId, int dueInDays) {
        String code = "T" + UUID.randomUUID();
        db.update("INSERT INTO items(name,management_code,status) VALUES ('우산',?,'RENTED')", code);
        db.update("""
                INSERT INTO rentals(member_id,item_id,rental_days,item_name_snapshot,management_code_snapshot,rented_at,due_at)
                SELECT ?, id, 1, name, management_code, UTC_TIMESTAMP(6) + INTERVAL ? DAY, UTC_TIMESTAMP(6) + INTERVAL ? DAY
                FROM items WHERE management_code=?
                """, memberId, dueInDays - 1, dueInDays, code);
        return db.queryForObject("SELECT id FROM rentals WHERE management_code_snapshot=?", Long.class, code);
    }

    private void requestReturn(long rentalId, String requestedAt) {
        db.update("INSERT INTO return_requests(rental_id,requested_at) SELECT id, " + requestedAt
                + " FROM rentals WHERE id=?", rentalId);
    }

    private ResultActions read(String path, Object... variables) throws Exception {
        return mvc.perform(get(path, variables).header("Authorization", adminToken));
    }

    @Test
    void countsUseTheSameOverdueRuleAsRentalRestriction() throws Exception {
        Long id = member("건수" + tag, "ACTIVE");
        rent(id, 1);
        rent(id, -2);
        requestReturn(rent(id, -2), "due_at");
        requestReturn(rent(id, -2), "due_at + INTERVAL 1 HOUR");
        long returned = rent(id, -2);
        db.update("UPDATE rentals SET returned_at=UTC_TIMESTAMP(6), return_effective_at=UTC_TIMESTAMP(6) WHERE id=?",
                returned);
        Long clean = member("정상" + tag, "ACTIVE");
        rent(clean, 1);

        // 미종료 4건 중 신청 없이 지난 것과 늦게 신청한 것만 연체다.
        var body = read(MEMBERS + "/{id}", id).andExpect(status().isOk())
                .andExpect(jsonPath("$.unreturnedRentalCount").value(4))
                .andExpect(jsonPath("$.overdueRentalCount").value(2))
                .andReturn().getResponse().getContentAsString();
        read(MEMBERS + "?keyword={k}", "건수" + tag).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].unreturnedRentalCount").value(4))
                .andExpect(jsonPath("$.items[0].overdueRentalCount").value(2));
        read(MEMBERS + "/{id}", clean).andExpect(jsonPath("$.overdueRentalCount").value(0));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        assertEquals(1, rentals.existsOverdueRental(id, now));
        assertEquals(0, rentals.existsOverdueRental(clean, now));
        assertEquals(10, json.readTree(body).size());
        assertFalse(body.contains("stored-hash"));
    }

    @Test
    void searchesNameAndEmailWithStatusAndPages() throws Exception {
        Long first = member("가" + tag, "ACTIVE");
        Long second = member("나" + tag, "SUSPENDED");
        Long third = member("다" + tag, "WITHDRAWN");
        String email = db.queryForObject("SELECT email FROM members WHERE id=?", String.class, first);

        read(MEMBERS + "?keyword={k}&size=2", "  " + tag + " ").andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.total").value(3)).andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(third))
                .andExpect(jsonPath("$.items[0].withdrawnAt").isNotEmpty())
                .andExpect(jsonPath("$.items[1].id").value(second));
        read(MEMBERS + "?keyword={k}&size=2&page=2", tag).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(first));
        read(MEMBERS + "?keyword={k}&status=SUSPENDED", tag).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(second));
        read(MEMBERS + "?keyword={k}", email).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(first));
        read(MEMBERS + "?keyword={k}", "없음" + tag).andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
        read(MEMBERS).andExpect(status().isOk()).andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        for (String query : new String[]{"?page=0", "?size=0", "?size=101", "?status=UNKNOWN", "/abc"}) {
            read(MEMBERS + query).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        read(MEMBERS + "/0").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));
    }

    @Test
    void onlyAdminsCanReadMembers() throws Exception {
        Long id = member("회원" + tag, "ACTIVE");
        String memberToken = token(id);
        for (String path : new String[]{MEMBERS, MEMBERS + "/" + id}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization", memberToken)).andExpect(status().isForbidden());
        }
    }
}
