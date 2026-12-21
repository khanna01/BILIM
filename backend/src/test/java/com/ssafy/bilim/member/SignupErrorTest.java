package com.ssafy.bilim.member;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import com.ssafy.bilim.member.controller.MemberController;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.service.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SignupErrorTest {

    private static final String MAX_EMAIL = "a".repeat(64) + "@"
            + ("b".repeat(63) + ".").repeat(2) + "c".repeat(57) + ".com";

    private final MemberMapper mapper = new MemberMapper() {
        public boolean existsByEmail(String email) {
            return email.equals("used@example.com");
        }

        public int insert(Member member) {
            if (member.getEmail().equals("race@example.com")) {
                throw new DuplicateKeyException("Duplicate entry for key 'members.uq_members_email'");
            }
            if ("success@example.com".equals(member.getEmail()) || MAX_EMAIL.equals(member.getEmail())) {
                ReflectionTestUtils.setField(member, "id", 42L);
                return 1;
            }
            return 0;
        }

        @Override
        public Member findByEmail(String email) {
            return null;
        }

        @Override
        public Member findById(Long id) {
            throw new AssertionError("회원가입 중 회원 ID 조회가 호출되었습니다.");
        }

        @Override
        public Member findByIdForUpdate(Long id) {
            throw new AssertionError("회원가입 중 회원 잠금 조회가 호출되었습니다.");
        }

        @Override
        public int updateProfileImageKey(Long id, String profileImageKey) {
            throw new AssertionError("회원가입 중 프로필 사진 변경이 호출되었습니다.");
        }

        @Override
        public boolean existsByProfileImageKey(String profileImageKey) {
            throw new AssertionError("회원가입 중 프로필 사진 조회가 호출되었습니다.");
        }

        @Override
        public Member findProfileById(Long id) {
            throw new AssertionError("회원가입 중 내 정보 조회가 호출되었습니다.");
        }

        @Override
        public boolean hasPassword(Long id) {
            throw new AssertionError("회원가입 중 비밀번호 여부 조회가 호출되었습니다.");
        }

        @Override
        public String findPasswordHashByIdForUpdate(Long id) {
            throw new AssertionError("회원가입 중 비밀번호 해시 조회가 호출되었습니다.");
        }

        @Override
        public int updateName(Long id, String name) {
            throw new AssertionError("회원가입 중 이름 수정이 호출되었습니다.");
        }

        @Override
        public int updatePasswordHash(Long id, String passwordHash) {
            throw new AssertionError("회원가입 중 비밀번호 변경이 호출되었습니다.");
        }
    };

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MemberController(
            new MemberService(mapper, new BCryptPasswordEncoder(4))))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    private ResultActions signup(String body) throws Exception {
        return mvc.perform(post("/api/v1/members").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String request(String email) {
        return """
                {"name":"테스트","email":"%s","password":"test-only-password"}
                """.formatted(email);
    }

    @Test
    void successfulSignupReturns201WithoutPassword() throws Exception {
        signup(request(" Success@Example.com "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.name").value("테스트"))
                .andExpect(jsonPath("$.email").value("success@example.com"))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath());
    }

    @Test
    void acceptsNameAndEmailAtLimits() throws Exception {
        String name = "가".repeat(100);
        signup(request(" " + MAX_EMAIL + " ").replace("테스트", name))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.email").value(MAX_EMAIL));
    }

    @Test
    void rejectsNameAndEmailOverLimits() throws Exception {
        signup(request(MAX_EMAIL).replace("테스트", "가".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이름은 100자 이하로 입력해주세요."));
        signup(request(MAX_EMAIL + "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이메일은 254자 이하로 입력해주세요."));
    }

    @Test
    void invalidInputReturns400() throws Exception {
        for (String body : new String[]{"", "{", "{}", request("bad-email")}) {
            signup(body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
    }

    @Test
    void validationDoesNotEchoPassword() throws Exception {
        signup(request("new@example.com").replace("test-only-password", "secret"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("비밀번호는 8자 이상 20자 이하로 입력해주세요."))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void bothDuplicatePathsReturn409() throws Exception {
        for (String email : new String[]{" USED@example.com ", "race@example.com"}) {
            signup(request(email)).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"))
                    .andExpect(jsonPath("$.message").value("이미 가입된 이메일입니다."));
        }
    }

    @Test
    void rejectsInvalidPasswords() throws Exception {
        for (String password : new String[]{"a".repeat(7), "a".repeat(21), "abcdefg한", "abc defg", "abcdefg😀"}) {
            signup(request("new@example.com").replace("test-only-password", password))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
    }

    @Test
    void validPasswordsReachDuplicateCheck() throws Exception {
        for (String password : new String[]{"abcdefgh", "1".repeat(20), "!~@#$%^&", "Abc123!~"}) {
            signup(request("used@example.com").replace("test-only-password", password))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
        }
    }

    @Test
    void failedInsertReturns500() throws Exception {
        signup(request("new@example.com")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
    }
}
