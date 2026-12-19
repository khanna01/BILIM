package com.ssafy.bilim.admin;

import com.ssafy.bilim.admin.controller.AdminDashboardController;
import com.ssafy.bilim.admin.controller.AdminOverdueController;
import com.ssafy.bilim.admin.controller.AdminReturnRequestController;
import com.ssafy.bilim.admin.dto.AdminDashboardResponse;
import com.ssafy.bilim.admin.service.AdminDashboardService;
import com.ssafy.bilim.admin.service.AdminReturnRequestQueryService;
import com.ssafy.bilim.admin.service.OverdueQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminStatusControllerTest {
    private final AdminReturnRequestQueryService requests = mock(AdminReturnRequestQueryService.class);
    private final OverdueQueryService overdue = mock(OverdueQueryService.class);
    private final AdminDashboardService dashboard = mock(AdminDashboardService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminReturnRequestController(requests),
                    new AdminOverdueController(overdue), new AdminDashboardController(dashboard))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void showsPendingRequestsByDefault() throws Exception {
        mvc.perform(get("/api/v1/admin/return-requests")).andExpect(status().isOk());
        verify(requests).getRequests(ReturnRequestStatus.PENDING, new PageQuery(1, 20));
        mvc.perform(get("/api/v1/admin/return-requests?status=COMPLETED&page=2&size=5")).andExpect(status().isOk());
        verify(requests).getRequests(ReturnRequestStatus.COMPLETED, new PageQuery(2, 5));
    }

    @Test
    void separatesOverdueRentalsAndMembers() throws Exception {
        mvc.perform(get("/api/v1/admin/overdue-rentals")).andExpect(status().isOk());
        verify(overdue).getOverdueRentals(new PageQuery(1, 20));
        mvc.perform(get("/api/v1/admin/overdue-members?page=3")).andExpect(status().isOk());
        verify(overdue).getOverdueMembers(new PageQuery(3, 20));
    }

    @Test
    void returnsItemCountsByStatusName() throws Exception {
        when(dashboard.getDashboard()).thenReturn(
                new AdminDashboardResponse(1, 2, 1, 0, Map.of(ItemStatus.AVAILABLE, 3L)));
        mvc.perform(get("/api/v1/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdueRentalCount").value(2))
                .andExpect(jsonPath("$.itemCounts.AVAILABLE").value(3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"return-requests?status=DONE", "return-requests?size=0",
            "overdue-rentals?page=0", "overdue-members?size=101"})
    void rejectsInvalidQuery(String path) throws Exception {
        mvc.perform(get("/api/v1/admin/" + path))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(requests, overdue);
    }
}
