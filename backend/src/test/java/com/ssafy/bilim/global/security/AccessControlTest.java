package com.ssafy.bilim.global.security;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ssafy.bilim.admin.controller.AdminRentalAttentionController;
import com.ssafy.bilim.admin.service.AdminRentalAttentionQueryService;
import com.ssafy.bilim.auth.service.AuthenticationService;
import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.config.SecurityConfig;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.mapper.MemberMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;

@SpringJUnitWebConfig({AccessControlTest.Config.class, AdminRentalAttentionController.class})
@TestPropertySource(properties = "bilim.cors.allowed-origins=http://localhost:5173, http://localhost:5174")
class AccessControlTest {
    private static final String ADMIN = "/api/v1/admin/test";
    private static final String RENTALS = "/api/v1/rentals";
    private static final String COMMON = "/api/v1/test/me";

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
            AuthenticationService.class, TestController.class})
    static class Config {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        JwtTokenProvider jwtTokenProvider() {
            var key = Jwts.SIG.HS256.key().build();
            return new JwtTokenProvider(5, Encoders.BASE64.encode(key.getEncoded()));
        }
    }

    // 실제 API 구현과 독립적으로 필터 체인의 접근 정책만 확인한다.
    @RestController
    static class TestController {
        @PostMapping({"/api/v1/members", "/api/v1/auth/login", "/api/v1/auth/refresh"})
        void publicEndpoint() {}

        @PostMapping({ADMIN, RENTALS, RENTALS + "/1", COMMON})
        Map<String, Object> me(@AuthenticationPrincipal AuthenticatedMember member) {
            return Map.of("memberId", member.memberId(), "sessionId", member.sessionId(),
                    "role", member.role());
        }
    }

    @MockitoBean AdminRentalAttentionQueryService attention;
    @MockitoBean MemberMapper members;
    @MockitoBean LoginSessionService sessions;
    @Autowired JwtTokenProvider jwt;
    private MockMvc mvc;
    private String memberToken;
    private String adminToken;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = new Member("관리자", "admin@example.com", "unused");
        ReflectionTestUtils.setField(admin, "role", MemberRole.ADMIN);
        when(members.findById(1L)).thenReturn(new Member("회원", "member@example.com", "unused"));
        when(members.findById(2L)).thenReturn(admin);
        memberToken = "Bearer " + jwt.createAccessToken(1L, 11L);
        adminToken = "Bearer " + jwt.createAccessToken(2L, 22L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/members", "/api/v1/auth/login", "/api/v1/auth/refresh"})
    void publicEndpointsAllowAnonymousPostOnly(String path) throws Exception {
        mvc.perform(post(path)).andExpect(status().isOk());
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {ADMIN, RENTALS, COMMON})
    void requiresAuthentication(String path) throws Exception {
        mvc.perform(post(path)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {RENTALS, RENTALS + "/summary"})
    void memberRentalQueriesRequireMemberToken(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", adminToken)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/admin/rental-attention", "/api/v1/admin/rental-attention/summary"})
    void attentionSnapshotsRequireAdmin(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", memberToken)).andExpect(status().isForbidden());
        mvc.perform(get(path).header("Authorization", adminToken)).andExpect(status().isOk());
    }

    @Test
    void returnRoutesRejectWrongRole() throws Exception {
        mvc.perform(patch("/api/v1/admin/return-requests/1/complete").header("Authorization", memberToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/rentals/1").header("Authorization", memberToken))
                .andExpect(status().isForbidden());
        mvc.perform(post(RENTALS + "/1/return-requests").header("Authorization", adminToken))
                .andExpect(status().isForbidden());
        mvc.perform(get(RENTALS + "/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void memberCannotClaimAdminRole() throws Exception {
        mvc.perform(post(ADMIN).header("Authorization", memberToken).queryParam("role", "ADMIN")
                        .contentType("application/json").content("{\"memberId\":2,\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("접근 권한이 없습니다."));
        mvc.perform(post(ADMIN).header("Authorization", adminToken)).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {RENTALS, RENTALS + "/1"})
    void onlyMembersCanRent(String path) throws Exception {
        mvc.perform(post(path).header("Authorization", adminToken)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(post(path).header("Authorization", memberToken)).andExpect(status().isOk());
    }

    @Test
    void sharedEndpointUsesAuthenticatedIdentity() throws Exception {
        mvc.perform(post(COMMON).header("Authorization", memberToken).queryParam("memberId", "2")
                        .contentType("application/json").content("{\"memberId\":2,\"role\":\"ADMIN\",\"sessionId\":22}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.memberId").value(1))
                .andExpect(jsonPath("$.sessionId").value(11)).andExpect(jsonPath("$.role").value("MEMBER"));
        mvc.perform(post(COMMON).header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void rejectsInvalidTokenBeforeCheckingRole() throws Exception {
        mvc.perform(post(ADMIN).header("Authorization", memberToken + "invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"));
    }

    @Test
    void rejectsRevokedSession() throws Exception {
        when(sessions.getValidSession(11L, 1L)).thenThrow(new BusinessException(ErrorCode.INVALID_SESSION));
        mvc.perform(post(RENTALS).header("Authorization", memberToken)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SESSION"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:5173", "http://localhost:5174"})
    void allowsPreflightButRequiresAuthenticationOnActualRequest(String origin) throws Exception {
        mvc.perform(options(RENTALS).header("Origin", origin)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Allow-Headers", "Authorization, Content-Type"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"))
                .andExpect(header().string("Access-Control-Max-Age", "3600"));
        mvc.perform(post(RENTALS).header("Origin", origin)).andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", origin));
    }

    @Test
    void rejectsUnknownOrigin() throws Exception {
        mvc.perform(options(RENTALS).header("Origin", "https://unknown.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
