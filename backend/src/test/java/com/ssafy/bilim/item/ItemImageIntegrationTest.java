package com.ssafy.bilim.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.service.ItemImageService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// 실제 MySQL과 임시 폴더에서 사진 파일과 DB 기록이 함께 움직이는지 확인
// 커밋 뒤 파일 삭제와 동시 업로드를 보려면 실제로 커밋해야 하므로, 테스트에 @Transactional을 붙이지 않고 직접 지움
@SpringBootTest
@AutoConfigureMockMvc
class ItemImageIntegrationTest {

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void useTempDir(DynamicPropertyRegistry registry) {
        registry.add("bilim.upload.dir", uploadDir::toString);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired ItemImageService service;
    @Autowired PlatformTransactionManager transactionManager;

    private Long itemId;
    private Long otherItemId;

    @BeforeEach
    void createItems() {
        itemId = insertItem();
        otherItemId = insertItem();
    }

    @AfterEach
    void removeItems() throws IOException {
        for (Long id : List.of(itemId, otherItemId)) {
            db.update("DELETE FROM item_images WHERE item_id = ?", id);
            db.update("DELETE FROM items WHERE id = ?", id);
        }
        for (Path file : savedFiles()) {
            Files.delete(file);
        }
    }

    private Long insertItem() {
        String code = "IMG-" + UUID.randomUUID();
        db.update("INSERT INTO items(name, management_code) VALUES ('전동드릴', ?)", code);
        return db.queryForObject("SELECT id FROM items WHERE management_code = ?", Long.class, code);
    }

    private List<Path> savedFiles() throws IOException {
        try (var files = Files.list(uploadDir)) {
            return files.toList();
        }
    }

    private List<Integer> positions() {
        return db.queryForList("SELECT position FROM item_images WHERE item_id = ? ORDER BY position",
                Integer.class, itemId);
    }

    private MockMultipartFile photo(String part, byte[] bytes) {
        return new MockMultipartFile(part, "../../photo.jpg", "image/jpeg", bytes);
    }

    private ResultActions upload(Long id, byte[]... photos) throws Exception {
        var request = multipart("/api/v1/admin/items/{id}/images", id);
        for (byte[] bytes : photos) {
            request.file(photo("files", bytes));
        }
        return mvc.perform(request.with(user("admin").roles("ADMIN")));
    }

    private JsonNode uploaded(byte[]... photos) throws Exception {
        return json.readTree(upload(itemId, photos).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private ResultActions replace(Long id, long imageId, byte[] bytes) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, "/api/v1/admin/items/{id}/images/{imageId}", id, imageId)
                .file(photo("file", bytes)).with(user("admin").roles("ADMIN")));
    }

    private ResultActions remove(Long id, long imageId) throws Exception {
        return mvc.perform(delete("/api/v1/admin/items/{id}/images/{imageId}", id, imageId)
                .with(user("admin").roles("ADMIN")));
    }

    @Test
    void uploadedPhotosAppearInItemAndOpenWithoutLogin() throws Exception {
        JsonNode images = uploaded(TestImages.png(), TestImages.jpeg());
        String url = images.get(0).get("url").asString();

        // 회원 상세와 목록에 자리 순서대로 나옴
        mvc.perform(get("/api/v1/items/{id}", itemId).with(user("member").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(2))
                .andExpect(jsonPath("$.images[0].position").value(1))
                .andExpect(jsonPath("$.images[0].url").value(url))
                .andExpect(jsonPath("$.images[1].position").value(2));
        mvc.perform(get("/api/v1/items").with(user("member").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == %d)].images.length()".formatted(itemId)).value(2))
                .andExpect(jsonPath("$.items[?(@.id == %d)].images.length()".formatted(otherItemId)).value(0));

        // 사진 파일은 토큰 없이 열리고, 형식은 파일 내용 기준(PNG)
        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("Cache-Control", "max-age=604800"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        assertEquals(2, savedFiles().size());
    }

    @Test
    void savedFileHasNoLocationAndMatchesRecordedSize() throws Exception {
        String url = uploaded(TestImages.withExif(TestImages.jpeg(), 6)).get(0).get("url").asString();

        byte[] downloaded = mvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertFalse(new String(downloaded, StandardCharsets.ISO_8859_1).contains(TestImages.LOCATION));
        assertEquals(30, TestImages.read(downloaded).getWidth()); // 가로 40 x 세로 30으로 누워 있던 사진을 세움
        assertEquals(downloaded.length, db.queryForObject(
                "SELECT byte_size FROM item_images WHERE item_id = ?", Integer.class, itemId));
    }

    @Test
    void changingPhotosInsideTransactionIsRefused() throws Exception {
        long imageId = uploaded(TestImages.jpeg()).get(0).get("id").asLong();
        MockMultipartFile photo = photo("file", TestImages.png());

        // 바깥 트랜잭션이 있으면 커밋 전에 이전 파일을 지우게 되므로, 아무것도 하지 않고 예외
        for (Runnable change : List.<Runnable>of(
                () -> service.upload(itemId, List.of(photo)),
                () -> service.replace(itemId, imageId, photo),
                () -> service.delete(itemId, imageId))) {
            assertThrows(IllegalTransactionStateException.class,
                    () -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> change.run()));
        }
        assertEquals(List.of(1), positions());
        assertEquals(1, savedFiles().size());
    }

    @Test
    void onlyAdminCanChangePhotos() throws Exception {
        long imageId = uploaded(TestImages.jpeg()).get(0).get("id").asLong();

        mvc.perform(multipart("/api/v1/admin/items/{id}/images", itemId).file(photo("files", TestImages.jpeg()))
                        .with(user("member").roles("MEMBER")))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/v1/admin/items/draft").file(photo("file", TestImages.jpeg()))
                        .with(user("member").roles("MEMBER")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/admin/items/{id}/images/{imageId}", itemId, imageId))
                .andExpect(status().isUnauthorized());
        assertEquals(List.of(1), positions());
    }

    @Test
    void replaceKeepsPositionAndRemovesOldFile() throws Exception {
        JsonNode images = uploaded(TestImages.jpeg(), TestImages.jpeg());
        String oldUrl = images.get(0).get("url").asString();

        String body = replace(itemId, images.get(0).get("id").asLong(), TestImages.png())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(images.get(0).get("id").asLong()))
                .andExpect(jsonPath("$.position").value(1))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get(json.readTree(body).get("url").asString()))
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
        mvc.perform(get(oldUrl)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_IMAGE_NOT_FOUND"));
        assertEquals(2, savedFiles().size());
    }

    @Test
    void deletedPositionIsFilledByNextUpload() throws Exception {
        JsonNode images = uploaded(TestImages.jpeg(), TestImages.jpeg(), TestImages.jpeg());

        remove(itemId, images.get(1).get("id").asLong()).andExpect(status().isNoContent());
        assertEquals(List.of(1, 3), positions());
        assertEquals(2, savedFiles().size());

        uploaded(TestImages.jpeg());
        assertEquals(List.of(1, 2, 3), positions());
    }

    @Test
    void failedUploadLeavesNoFileOrRow() throws Exception {
        // 두 번째가 사진이 아님 → 첫 번째도 저장하지 않음
        upload(itemId, TestImages.jpeg(), "not image".getBytes())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ITEM_IMAGE"));
        // 파일을 저장한 뒤 DB 단계에서 실패 → 저장한 파일을 지움
        upload(0L, TestImages.jpeg())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
        assertEquals(0, savedFiles().size());
        assertEquals(List.of(), positions());
    }

    @Test
    void sixthPhotoIsRejectedWithoutPartialSave() throws Exception {
        uploaded(TestImages.jpeg(), TestImages.jpeg(), TestImages.jpeg(), TestImages.jpeg());

        upload(itemId, TestImages.jpeg(), TestImages.jpeg())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ITEM_IMAGE_LIMIT_EXCEEDED"));
        assertEquals(List.of(1, 2, 3, 4), positions());
        assertEquals(4, savedFiles().size());
    }

    @Test
    void photoOfAnotherItemIsNotFound() throws Exception {
        long imageId = uploaded(TestImages.jpeg()).get(0).get("id").asLong();

        replace(otherItemId, imageId, TestImages.png()).andExpect(status().isNotFound());
        remove(otherItemId, imageId).andExpect(status().isNotFound());
        assertEquals(List.of(1), positions());
        assertEquals(1, savedFiles().size());
    }

    @Test
    void requestWithoutPhotoReturns400And415() throws Exception {
        upload(itemId).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        // 파트 이름을 files 대신 file로 보낸 경우
        mvc.perform(multipart("/api/v1/admin/items/{id}/images", itemId).file(photo("file", TestImages.jpeg()))
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mvc.perform(post("/api/v1/admin/items/{id}/images", itemId)
                        .contentType(MediaType.APPLICATION_JSON).content("{}")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void unknownFileNamesReturn404() throws Exception {
        for (String name : new String[]{"사진.jpg", "pom.xml", UUID.randomUUID() + ".jpg", UUID.randomUUID() + ".gif"}) {
            mvc.perform(get("/api/v1/item-images/{name}", name))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("ITEM_IMAGE_NOT_FOUND"));
        }
    }

    @Test
    void concurrentUploadsNeverExceedFive() throws Exception {
        int requests = 8;
        CyclicBarrier start = new CyclicBarrier(requests);
        List<Future<Boolean>> results = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        service.upload(itemId, List.of(photo("files", TestImages.jpeg())));
                        return true;
                    } catch (BusinessException e) {
                        assertEquals(ErrorCode.ITEM_IMAGE_LIMIT_EXCEEDED, e.getErrorCode());
                        return false;
                    }
                }));
            }
            int success = 0;
            for (Future<Boolean> result : results) {
                success += result.get(15, TimeUnit.SECONDS) ? 1 : 0;
            }
            assertEquals(5, success);
        }
        assertEquals(List.of(1, 2, 3, 4, 5), positions());
        assertEquals(5, savedFiles().size());
    }
}
