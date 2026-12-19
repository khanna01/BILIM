package com.ssafy.bilim.admin;

import com.ssafy.bilim.admin.controller.AdminRentalController;
import com.ssafy.bilim.admin.dto.AdminRentalResponse;
import com.ssafy.bilim.admin.dto.AdminRentalSearch;
import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.admin.service.AdminRentalQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminRentalControllerTest {
    private final AdminRentalQueryService queries = mock(AdminRentalQueryService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminRentalController(queries))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void usesDefaultPageAndReturnsCommonPageFormat() throws Exception {
        when(queries.getRentals(any(), any())).thenReturn(new PageResponse<>(List.of(
                new AdminRentalResponse(3L, 7L, "회원", 5L, "우산", "A5",
                        null, null, null, true, false, false)), 1, 20, 1));

        mvc.perform(get("/api/v1/admin/rentals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].rentalId").value(3))
                .andExpect(jsonPath("$.items[0].returnPending").value(true))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.total").value(1));
        verify(queries).getRentals(new AdminRentalSearch(null, null, null, null), new PageQuery(1, 20));
    }

    @Test
    void trimsKeywordAndPassesFilters() throws Exception {
        mvc.perform(get("/api/v1/admin/rentals")
                        .param("keyword", " 우산 ").param("progress", "RETURNED")
                        .param("itemId", "5").param("memberId", "7")
                        .param("page", "2").param("size", "10"))
                .andExpect(status().isOk());
        verify(queries).getRentals(new AdminRentalSearch("우산", RentalProgress.RETURNED, 5L, 7L),
                new PageQuery(2, 10));
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=0", "page=-1", "page=abc", "size=0", "size=101", "progress=UNKNOWN", "itemId=abc"})
    void rejectsInvalidQuery(String query) throws Exception {
        mvc.perform(get("/api/v1/admin/rentals?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(queries);
    }
}
