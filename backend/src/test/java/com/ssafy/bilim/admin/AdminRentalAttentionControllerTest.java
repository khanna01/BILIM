package com.ssafy.bilim.admin;

import com.ssafy.bilim.admin.controller.AdminRentalAttentionController;
import com.ssafy.bilim.admin.mapper.AdminRentalAttentionMapper;
import com.ssafy.bilim.admin.service.AdminRentalAttentionQueryService;
import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminRentalAttentionControllerTest {
    private static final String PATH = "/api/v1/admin/rental-attention";
    private final AdminRentalAttentionMapper mapper = mock(AdminRentalAttentionMapper.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new AdminRentalAttentionController(new AdminRentalAttentionQueryService(mapper)))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void returnsEmptyPageBeforeFirstSuccessfulRun() throws Exception {
        mvc.perform(get(PATH + "/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshotAt").value(nullValue()))
                .andExpect(jsonPath("$.dueSoonHours").value(nullValue()))
                .andExpect(jsonPath("$.overdueCount").value(0))
                .andExpect(jsonPath("$.dueSoonCount").value(0));
        mvc.perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshotAt").value(nullValue()))
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.total").value(0));
        verify(mapper, never()).findItems(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"type=UNKNOWN", "page=0", "size=101", "size=0"})
    void rejectsInvalidFilters(String param) throws Exception {
        mvc.perform(get(PATH + "?" + param)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(mapper);
    }
}
