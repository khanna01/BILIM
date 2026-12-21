package com.ssafy.bilim.member;

import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.item.TestImages;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.service.ProfileImageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 실제 MySQL과 임시 폴더에서 사진 파일과 회원 행이 함께 움직이는지 확인한다.
// 커밋된 뒤의 파일 삭제를 봐야 하므로 @Transactional을 붙이지 않고, 만든 회원을 직접 지운다.
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class ProfileImageIntegrationTest {
    private static final String ME = "/api/v1/members/me";
    private static final String IMAGE = ME + "/profile-image";
    private static final String PASSWORD = "old-password1";

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void useTempDir(DynamicPropertyRegistry registry) {
        registry.add("bilim.upload.dir", uploadDir::toString);
    }

    @Autowired MockMvc mvc;
    @Autowired MemberMapper members;
    @Autowired LoginSessionService sessions;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider jwt;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired ProfileImageService service;

    private final List<Long> created = new ArrayList<>();
    private Long memberId;
    private String token;

    @BeforeEach
    void createMember() {
        memberId = insertMember();
        token = login(memberId);
    }

    @AfterEach
    void cleanUp() throws IOException {
        for (Long id : created) {
            for (String table : List.of("member_status_history WHERE member_id=?", "refresh_sessions WHERE member_id=?",
                    "members WHERE id=?")) {
                db.update("DELETE FROM " + table, id);
            }
        }
        for (Path file : savedFiles()) {
            Files.delete(file);
        }
    }

    private Long insertMember() {
        var member = new Member("사진", UUID.randomUUID() + "@example.com", encoder.encode(PASSWORD));
        members.insert(member);
        created.add(member.getId());
        return member.getId();
    }

    private String login(Long id) {
        return "Bearer " + jwt.createAccessToken(id, sessions.createSession(id).sessionId());
    }

    private List<Path> savedFiles() throws IOException {
        try (var files = Files.list(uploadDir)) {
            return files.toList();
        }
    }

    private ResultActions send(AbstractMockHttpServletRequestBuilder<?> request, String authorization) throws Exception {
        return mvc.perform(request.header("Authorization", authorization));
    }

    private ResultActions upload(String authorization, byte[] bytes) throws Exception {
        return send(multipart(HttpMethod.PUT, IMAGE)
                .file(new MockMultipartFile("file", "../../photo.jpg", "image/jpeg", bytes)), authorization);
    }

    // 올리고 사진 주소를 돌려준다.
    private String uploaded(String authorization, byte[] bytes) throws Exception {
        return json.readTree(upload(authorization, bytes).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray()).get("profileImageUrl").asString();
    }

    private ResultActions withdraw(String password) throws Exception {
        return send(post(ME + "/withdrawal").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("password", password))), token);
    }

    private String savedKey(Long id) {
        return db.queryForObject("SELECT profile_image_key FROM members WHERE id=?", String.class, id);
    }

    // 회원에게 남은 사진은 이 하나이고, 폴더에도 그 파일만 있다.
    private void assertOnlyFile(String url) throws Exception {
        assertEquals(List.of(url.substring(url.lastIndexOf('/') + 1)),
                savedFiles().stream().map(path -> path.getFileName().toString()).toList());
        mvc.perform(get(url)).andExpect(status().isOk());
    }

    @Test
    void uploadedPhotoAppearsInMyInfoAndOpensWithoutLogin() throws Exception {
        send(get(ME), token).andExpect(jsonPath("$.profileImageUrl").isEmpty());

        String url = uploaded(token, TestImages.withExif(TestImages.jpeg(), 6));

        send(get(ME), token).andExpect(jsonPath("$.profileImageUrl").value(url));
        byte[] saved = mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", "max-age=604800, private"))
                .andReturn().getResponse().getContentAsByteArray();
        // 위치 정보는 지우고, 눕혀 찍은 40x30 사진은 바로 세운다.
        assertFalse(new String(saved, StandardCharsets.ISO_8859_1).contains(TestImages.LOCATION));
        assertEquals(30, TestImages.read(saved).getWidth());
        assertOnlyFile(url);
    }

    @Test
    void replacingRemovesOldFile() throws Exception {
        String before = uploaded(token, TestImages.jpeg());
        String after = uploaded(token, TestImages.png());

        assertNotEquals(before, after);
        mvc.perform(get(before)).andExpect(status().isNotFound());
        mvc.perform(get(after)).andExpect(content().contentType("image/png"));
        assertOnlyFile(after);
    }

    @Test
    void deletingRemovesFileAndCanBeRepeated() throws Exception {
        String url = uploaded(token, TestImages.jpeg());

        for (int i = 0; i < 2; i++) {
            send(delete(IMAGE), token).andExpect(status().isOk()).andExpect(jsonPath("$.profileImageUrl").isEmpty());
        }
        mvc.perform(get(url)).andExpect(status().isNotFound());
        assertEquals(List.of(), savedFiles());
    }

    @Test
    void rejectedFileKeepsCurrentPhoto() throws Exception {
        String url = uploaded(token, TestImages.jpeg());

        upload(token, "<svg onload='alert(1)'/>".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_ITEM_IMAGE"));
        upload(token, new byte[5 * 1024 * 1024 + 1])
                .andExpect(status().is(413)).andExpect(jsonPath("$.code").value("ITEM_IMAGE_TOO_LARGE"));
        send(multipart(HttpMethod.PUT, IMAGE), token).andExpect(status().isBadRequest());

        assertOnlyFile(url);
    }

    @Test
    void loginIsRequiredToChange() throws Exception {
        String url = uploaded(token, TestImages.jpeg());

        mvc.perform(multipart(HttpMethod.PUT, IMAGE).file("file", TestImages.png())).andExpect(status().isUnauthorized());
        mvc.perform(delete(IMAGE)).andExpect(status().isUnauthorized());
        // 공개한 것은 사진 조회(GET)뿐이다.
        mvc.perform(delete(url)).andExpect(status().isUnauthorized());

        assertOnlyFile(url);
    }

    @Test
    void changesOnlyMyPhoto() throws Exception {
        String mine = uploaded(token, TestImages.jpeg());
        Long otherId = insertMember();
        String otherToken = login(otherId);

        // 요청에 남의 회원 번호를 섞어도 대상은 토큰의 회원이다.
        send(multipart(HttpMethod.PUT, IMAGE).file("file", TestImages.png())
                .param("memberId", memberId.toString()).param("id", memberId.toString()), otherToken)
                .andExpect(status().isOk());
        assertTrue(mine.endsWith(savedKey(memberId)));
        assertNotNull(savedKey(otherId));

        send(delete(IMAGE), otherToken).andExpect(status().isOk());
        assertOnlyFile(mine);
    }

    @ParameterizedTest
    @ValueSource(strings = {"status='SUSPENDED'", "role='ADMIN'"})
    void suspendedMemberAndAdminCanChange(String state) throws Exception {
        db.update("UPDATE members SET " + state + " WHERE id=?", memberId);
        assertOnlyFile(uploaded(token, TestImages.jpeg()));
    }

    @Test
    void memberAndItemPhotosDoNotOpenThroughEachOther() throws Exception {
        String url = uploaded(token, TestImages.jpeg());
        String memberKey = savedKey(memberId);
        String itemKey = UUID.randomUUID() + ".jpg";
        String code = "P-" + UUID.randomUUID();
        Files.write(uploadDir.resolve(itemKey), TestImages.jpeg());
        db.update("INSERT INTO items(name, management_code) VALUES ('우산', ?)", code);
        Long itemId = db.queryForObject("SELECT id FROM items WHERE management_code=?", Long.class, code);
        try {
            db.update("INSERT INTO item_images(item_id, storage_key, position, mime_type, byte_size) VALUES (?,?,1,'image/jpeg',10)",
                    itemId, itemKey);

            mvc.perform(get("/api/v1/item-images/" + itemKey)).andExpect(status().isOk());
            mvc.perform(get("/api/v1/profile-images/" + itemKey)).andExpect(status().isNotFound());
            mvc.perform(get(url)).andExpect(status().isOk());
            mvc.perform(get("/api/v1/item-images/" + memberKey)).andExpect(status().isNotFound());
        } finally {
            db.update("DELETE FROM item_images WHERE item_id=?", itemId);
            db.update("DELETE FROM items WHERE id=?", itemId);
        }
        mvc.perform(get("/api/v1/profile-images/{key}", "한글.jpg")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/profile-images/" + UUID.randomUUID() + ".jpg")).andExpect(status().isNotFound());
    }

    @Test
    void newFileIsRemovedWhenMemberCannotBeChanged() throws Exception {
        db.update("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP(6) WHERE id=?", memberId);
        var photo = new MockMultipartFile("file", TestImages.jpeg());

        assertThrows(BusinessException.class, () -> service.save(memberId, photo));
        assertEquals(List.of(), savedFiles());
        assertNull(savedKey(memberId));
    }

    @Test
    void simultaneousUploadsLeaveOneFile() throws Exception {
        int requests = 6;
        var start = new CyclicBarrier(requests);
        try (var pool = Executors.newFixedThreadPool(requests)) {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    service.save(memberId, new MockMultipartFile("file", TestImages.jpeg()));
                    return null;
                }));
            }
            for (Future<?> result : results) {
                result.get(30, TimeUnit.SECONDS);
            }
        }
        assertOnlyFile("/api/v1/profile-images/" + savedKey(memberId));
    }

    @Test
    void withdrawalRemovesPhotoOnlyAfterItSucceeds() throws Exception {
        String url = uploaded(token, TestImages.jpeg());

        withdraw("wrong-password").andExpect(status().isBadRequest());
        assertOnlyFile(url);

        withdraw(PASSWORD).andExpect(status().isNoContent());
        assertNull(savedKey(memberId));
        assertEquals(List.of(), savedFiles());
        mvc.perform(get(url)).andExpect(status().isNotFound());
    }

    @Test
    void photoStaysWhenWithdrawalRollsBack() throws Exception {
        String url = uploaded(token, TestImages.jpeg());
        // 사진을 지우겠다고 등록한 뒤의 단계에서 실패시킨다.
        db.execute("CREATE TRIGGER fail_profile_withdrawal BEFORE INSERT ON member_status_history "
                + "FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test'");
        try {
            withdraw(PASSWORD).andExpect(status().isInternalServerError());
        } finally {
            db.execute("DROP TRIGGER fail_profile_withdrawal");
        }
        assertTrue(url.endsWith(savedKey(memberId)));
        assertOnlyFile(url);
    }
}
