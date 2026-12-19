package com.ssafy.bilim.rental;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.rental.controller.RentalController;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.dto.CreateRentalResponse;
import com.ssafy.bilim.rental.service.RentalService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RentalControllerTest {
    private final RentalService service = mock(RentalService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var member = new AuthenticatedMember(7L, 11L, MemberRole.MEMBER);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(member, null, List.of()));
        mvc = MockMvcBuilders.standaloneSetup(new RentalController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsRentalForAuthenticatedMember() throws Exception {
        when(service.createRental(7L, new CreateRentalRequest(3L, 2)))
                .thenReturn(new CreateRentalResponse(42L));
        mvc.perform(post("/api/v1/rentals").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":3,\"rentalDays\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rentalId").value(42));
        verify(service).createRental(7L, new CreateRentalRequest(3L, 2));
    }

    @Test
    void rejectsInvalidPeriodBeforeServiceCall() throws Exception {
        mvc.perform(post("/api/v1/rentals").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":3,\"rentalDays\":8}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void activeRentalReturnsConflict() throws Exception {
        doThrow(new BusinessException(ErrorCode.ACTIVE_RENTAL_EXISTS))
                .when(service).createRental(7L, new CreateRentalRequest(3L, 2));
        mvc.perform(post("/api/v1/rentals").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":3,\"rentalDays\":2}"))
                .andExpect(status().isConflict());
    }
}
