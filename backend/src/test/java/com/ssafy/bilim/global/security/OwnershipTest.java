package com.ssafy.bilim.global.security;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.exception.ErrorResponse;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

// 대여 기능 담당자를 위한 예시. 운영 API와 DB 매퍼는 각 기능에서 검증한다.
@SpringJUnitWebConfig({AccessControlTest.Config.class, OwnershipTest.RentalController.class})
@TestPropertySource(properties = "bilim.cors.allowed-origins=")
class OwnershipTest {
    record Rental(long id, long memberId) {}

    static class RentalService {
        private final Map<Long, Rental> rentals = Map.of(
                100L, new Rental(100, 1), 200L, new Rental(200, 2));

        Optional<Rental> findMine(long rentalId, long memberId) {
            return Optional.ofNullable(rentals.get(rentalId))
                    .filter(rental -> rental.memberId() == memberId);
        }
    }

    @RestController
    static class RentalController {
        private final RentalService service = new RentalService();

        @GetMapping("/api/v1/rentals/{rentalId}")
        ResponseEntity<?> detail(@PathVariable("rentalId") long rentalId,
                @AuthenticationPrincipal AuthenticatedMember member) {
            var rental = service.findMine(rentalId, member.getMemberId());
            if (rental.isEmpty()) {
                return ResponseEntity.status(404)
                        .body(new ErrorResponse("RENTAL_NOT_FOUND", "대여 기록을 찾을 수 없습니다."));
            }
            return ResponseEntity.ok(Map.of("id", rental.get().id()));
        }
    }

    @MockitoBean MemberMapper members;
    @MockitoBean LoginSessionService sessions;
    @Autowired JwtTokenProvider jwt;
    private MockMvc mvc;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(members.findById(1L)).thenReturn(new Member("회원1", "one@example.com", "unused"));
        when(members.findById(2L)).thenReturn(new Member("회원2", "two@example.com", "unused"));
    }

    @Test
    void ownerCanReadRental() throws Exception {
        mvc.perform(get("/api/v1/rentals/200")
                        .header("Authorization", "Bearer " + jwt.createAccessToken(2L, 22L)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(200));
    }

    @ParameterizedTest
    @ValueSource(longs = {200, 999})
    void hidesForeignAndMissingRentalsEvenWithForgedMemberId(long rentalId) throws Exception {
        mvc.perform(get("/api/v1/rentals/{id}", rentalId).queryParam("memberId", "2")
                        .header("Authorization", "Bearer " + jwt.createAccessToken(1L, 11L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RENTAL_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("대여 기록을 찾을 수 없습니다."))
                .andExpect(jsonPath("$.id").doesNotExist());
    }
}
