package com.ssafy.bilim.rental;

import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.rental.controller.AdminReturnController;
import com.ssafy.bilim.rental.controller.ReturnRequestController;
import com.ssafy.bilim.rental.dto.RentalDetailResponse;
import com.ssafy.bilim.rental.service.RentalQueryService;
import com.ssafy.bilim.rental.service.ReturnRequestService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReturnControllerTest {
    private final ReturnRequestService returns = mock(ReturnRequestService.class);
    private final RentalQueryService queries = mock(RentalQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var member = new AuthenticatedMember(7L, 11L, MemberRole.MEMBER);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(member, null, List.of()));
        mvc = MockMvcBuilders.standaloneSetup(new ReturnRequestController(returns, queries),
                        new AdminReturnController(returns, queries))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void usesAuthenticatedMemberAndAllowsEmptyBody() throws Exception {
        mvc.perform(post("/api/v1/rentals/3/return-requests")).andExpect(status().isCreated());
        verify(returns).apply(7L, 3L, null);
    }

    @Test
    void cancelsOnlyAsAuthenticatedMember() throws Exception {
        mvc.perform(patch("/api/v1/rentals/3/return-requests/9/cancel?memberId=99"))
                .andExpect(status().isNoContent());
        verify(returns).cancel(7L, 3L, 9L);
    }

    @Test
    void rejectsOversizedMessageAndBlankReason() throws Exception {
        mvc.perform(post("/api/v1/rentals/3/return-requests").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberMessage\":\"" + "a".repeat(1001) + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/v1/admin/return-requests/1/complete").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemStatus\":\"REPAIR\",\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(returns);
    }

    @Test
    void readsOnlyAuthenticatedMemberEvenWithAnotherIdInQuery() throws Exception {
        mvc.perform(get("/api/v1/rentals?memberId=99")).andExpect(status().isOk());
        verify(queries).memberRentals(7L, RentalProgress.UNRETURNED, new PageQuery(1, 10));
        mvc.perform(get("/api/v1/rentals/summary?memberId=99")).andExpect(status().isOk());
        verify(queries).memberSummary(7L);
    }

    @Test
    void rejectsInvalidFilters() throws Exception {
        for (String param : List.of("page=0", "size=101", "progress=UNKNOWN")) {
            mvc.perform(get("/api/v1/rentals?" + param)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(queries);
    }

    @Test
    void memberResponseOmitsAdminNotes() throws Exception {
        when(queries.memberDetail(7L, 3L)).thenReturn(new RentalDetailResponse(
                3L, 5L, "우산", "A5", 3, null, null, null, null, List.of(), false, false, false));
        mvc.perform(get("/api/v1/rentals/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managementCode").value("A5"))
                .andExpect(jsonPath("$.adminNotes").doesNotHaveJsonPath());
    }
}
