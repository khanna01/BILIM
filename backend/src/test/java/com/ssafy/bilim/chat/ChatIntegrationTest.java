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
    void aiSeesOnlyRentableItemsWithoutManagementCode() throws Exception {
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
    }
}
