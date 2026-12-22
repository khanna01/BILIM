package com.ssafy.bilim.chat;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bilim.ai.client.AiClient;
import com.ssafy.bilim.ai.client.AiRequest;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.member.domain.MemberRole;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// 실제 MySQL과 권한 설정으로 챗봇을 확인 (AI만 가짜, 테스트가 끝나면 롤백)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChatIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @MockitoBean AiClient aiClient;

    private final String tag = UUID.randomUUID().toString().substring(0, 12).toUpperCase();

    private int item(String name, ItemStatus status, String availableFrom) {
        db.update("INSERT INTO items(name, management_code, category_name, description, status, available_from)"
                        + " VALUES (?, ?, '공구', ?, ?, ?)",
                name + tag, "SECRET-" + UUID.randomUUID(), "설명".repeat(200), status.name(), availableFrom);
        return db.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
    }

    private MockHttpServletRequestBuilder ask() {
        return post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"추천해 주세요\"}");
    }

    private MockHttpServletRequestBuilder askAs(long memberId, MemberRole role) {
        return ask().with(authentication(new TestingAuthenticationToken(
                new AuthenticatedMember(memberId, 1L, role), null, "ROLE_" + role)));
    }

    @Test
    void onlyMembersCanAsk() throws Exception {
        mvc.perform(ask()).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(askAs(1, MemberRole.ADMIN)).andExpect(status().isForbidden());
        verifyNoInteractions(aiClient);
    }

    @Test
    void separatesRentableItemsFromPublicStatusesWithoutManagementCode() throws Exception {
        int available = item("대여가능", ItemStatus.AVAILABLE, null);
        for (ItemStatus hidden : new ItemStatus[]{ItemStatus.RENTED, ItemStatus.REPAIR, ItemStatus.LOST,
                ItemStatus.DISPOSED}) {
            item(hidden.name(), hidden, null);
        }
        item("시각오픈전", ItemStatus.AVAILABLE, "2099-01-01 00:00:00");
        item("시각오픈뒤", ItemStatus.AVAILABLE, "2020-01-01 00:00:00");
        when(aiClient.generate(any())).thenReturn("{\"answer\":\"권합니다.\",\"itemIds\":[" + available + "]}");

        mvc.perform(askAs(-1, MemberRole.MEMBER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", contains(available)))
                .andExpect(jsonPath("$.items[0].name").value("대여가능" + tag))
                .andExpect(jsonPath("$.items[0].categoryName").value("공구"));

        ArgumentCaptor<AiRequest> sent = ArgumentCaptor.forClass(AiRequest.class);
        verify(aiClient).generate(sent.capture());
        String input = sent.getValue().text();
        assertFalse(input.contains("SECRET-"));

        // 다른 데이터가 있는 DB에서도 이 테스트가 넣은 물품만 봄
        int seen = 0;
        JsonNode listed = json.readTree(input).path("availableItems");
        for (JsonNode item : listed) {
            if (item.path("name").asString().endsWith(tag)) {
                seen++;
                assertEquals(available, item.path("id").asInt());
                assertEquals(150, item.path("description").asString().length());
            }
        }
        assertEquals(1, seen);
        assertTrue(listed.size() <= 50);

        // 대여 중·수리 중·선착순은 공개 이름과 상태만 보낸다.
        var statuses = new java.util.HashMap<String, String>();
        for (JsonNode row : json.readTree(input).path("otherItems")) {
            String name = row.path("name").asString();
            if (name.endsWith(tag)) {
                assertEquals(2, row.size());
                statuses.put(name, row.path("status").asString());
            }
        }
        assertEquals(java.util.Map.of("RENTED" + tag, "RENTED", "REPAIR" + tag, "REPAIR",
                "시각오픈전" + tag, "TIMED", "시각오픈뒤" + tag, "TIMED"), statuses);
    }

    private long member(String name) {
        db.update("INSERT INTO members(email, name) VALUES (?, ?)", name + tag + "@example.com", name + tag);
        return db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private long rental(long memberId, String name, LocalDateTime dueAt) {
        // 공개 목록의 현재 이름과 대여 당시 이름을 구분해 타인·완료 기록의 노출을 검사한다.
        int itemId = item("공개물품" + UUID.randomUUID(), ItemStatus.RENTED, null);
        db.update("""
                INSERT INTO rentals(member_id, item_id, rental_days, item_name_snapshot,
                                    management_code_snapshot, rented_at, due_at)
                VALUES (?, ?, 7, ?, ?, ?, ?)
                """, memberId, itemId, name, "SECRET-" + itemId, dueAt.minusDays(7), dueAt);
        return db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private void request(long rentalId, String status, LocalDateTime requestedAt) {
        boolean pending = status.equals("PENDING");
        db.update("""
                INSERT INTO return_requests(rental_id, status, member_message, requested_at,
                                            resolved_at, resolved_by, public_reason)
                SELECT id, ?, 'SECRET-전달 사항', ?, ?, IF(?, NULL, member_id), '사유' FROM rentals WHERE id = ?
                """, status, requestedAt, pending ? null : requestedAt, pending, rentalId);
    }

    // 로그인한 본인의 진행 중인 대여만, 정해 둔 네 가지 값으로만 나감
    @Test
    void aiSeesOnlyMyUnreturnedRentals() throws Exception {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        long me = member("본인");
        long other = member("남");
        rental(me, "여유", now.plusDays(2).plusMinutes(30));
        rental(me, "연체물품", now.minusHours(3).minusMinutes(1));
        request(rental(me, "제때신청", now.minusHours(1)), "PENDING", now.minusHours(2));
        request(rental(me, "늦게신청", now.minusHours(5)), "PENDING", now.minusHours(4));
        request(rental(me, "반려됨", now.minusMinutes(10)), "REJECTED", now.minusHours(1));
        long returned = rental(me, "반납끝", now.minusDays(3));
        request(returned, "COMPLETED", now.minusDays(4));
        db.update("UPDATE rentals SET returned_at = ?, return_effective_at = ? WHERE id = ?",
                now.minusDays(4), now.minusDays(4), returned);
        rental(other, "남의물품", now.plusDays(1));
        when(aiClient.generate(any())).thenReturn("{\"answer\":\"답\",\"itemIds\":[]}");

        // 본문에 다른 회원의 ID를 넣어도 로그인한 회원의 것만 조회함
        mvc.perform(askAs(me, MemberRole.MEMBER)
                        .content("{\"message\":\"제 기한은요?\",\"memberId\":%d,\"myRentals\":[]}".formatted(other)))
                .andExpect(status().isOk());

        ArgumentCaptor<AiRequest> sent = ArgumentCaptor.forClass(AiRequest.class);
        verify(aiClient).generate(sent.capture());
        String input = sent.getValue().text();
        for (String secret : new String[]{"남의물품", "반납끝", "SECRET-", "본인" + tag, "@example.com", "memberId"}) {
            assertFalse(input.contains(secret), secret);
        }

        JsonNode rentals = json.readTree(input).path("myRentals");
        List<String> rows = new ArrayList<>();
        for (JsonNode rental : rentals) {
            assertEquals(4, rental.size());
            rows.add(String.join("/", rental.path("itemName").asString(), rental.path("status").asString(),
                    rental.path("timeLeft").asString()));
        }
        assertEquals(List.of(
                "늦게신청/연체, 반납 신청함/1시간 지남",
                "연체물품/연체/3시간 1분 지남",
                "제때신청/반납 신청함/기한 안에 신청해 연체가 아님",
                "반려됨/연체/10분 지남",
                "여유/대여 중/2일 남음"), rows);
    }

    @Test
    void memberWithoutRentalsSendsEmptyList() throws Exception {
        when(aiClient.generate(any())).thenReturn("{\"answer\":\"답\",\"itemIds\":[]}");
        mvc.perform(askAs(member("빈손"), MemberRole.MEMBER)).andExpect(status().isOk());

        ArgumentCaptor<AiRequest> sent = ArgumentCaptor.forClass(AiRequest.class);
        verify(aiClient).generate(sent.capture());
        JsonNode rentals = json.readTree(sent.getValue().text()).path("myRentals");
        assertTrue(rentals.isArray() && rentals.isEmpty());
    }
}
