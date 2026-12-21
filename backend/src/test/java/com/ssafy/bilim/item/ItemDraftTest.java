package com.ssafy.bilim.item;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bilim.ai.client.AiRequest;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import com.ssafy.bilim.item.controller.AdminItemDraftController;
import com.ssafy.bilim.item.service.ItemDraftService;
import com.ssafy.bilim.item.service.ItemImageProcessor;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

// 가짜 AI로 초안 API의 응답과 오류를 확인 (진짜 AI는 부르지 않음)
class ItemDraftTest {

    private final ObjectMapper json = new ObjectMapper();

    // 가짜 AI가 받은 요청과 돌려줄 답
    private AiRequest received;
    private String answer = "";
    private ErrorCode failure;

    private final ItemDraftService service = new ItemDraftService(new ItemImageProcessor(), request -> {
        received = request;
        if (failure != null) {
            throw new BusinessException(failure);
        }
        return answer;
    }, json);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminItemDraftController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    private ResultActions draft(byte[] photo) throws Exception {
        return mvc.perform(multipart("/api/v1/admin/items/draft")
                .file(new MockMultipartFile("file", "photo.png", "image/png", photo)));
    }

    @Test
    void answerBecomesDraftWithOnlyAllowedFields() throws Exception {
        // 표시(```json)가 붙고, 요청하지 않은 관리번호·상태까지 섞인 답
        answer = """
                ```json
                {"name":" 소니 A7M4 ","categoryName":"카메라","description":"검은색 미러리스 카메라입니다.",
                 "managementCode":"HACK-1","status":"DISPOSED"}
                ```
                """;
        draft(TestImages.jpeg())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("소니 A7M4"))
                .andExpect(jsonPath("$.categoryName").value("카메라"))
                .andExpect(jsonPath("$.description").value("검은색 미러리스 카메라입니다."))
                .andExpect(jsonPath("$.managementCode").doesNotExist())
                .andExpect(jsonPath("$.status").doesNotExist());
        assertTrue(received.instruction().contains("카메라, 노트북, 촬영 장비, 음향, 기타"));
    }

    @Test
    void unknownCategoryAndMissingValuesBecomeNull() throws Exception {
        answer = "{\"name\":\"우산\",\"categoryName\":\"생활용품\",\"description\":null}";
        draft(TestImages.jpeg())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("우산"))
                .andExpect(jsonPath("$.categoryName").value(nullValue()))
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    @Test
    void longValuesAreCutToRegisterLimits() throws Exception {
        answer = json.writeValueAsString(Map.of("name", "가".repeat(300), "description", "나".repeat(3000)));
        draft(TestImages.jpeg())
                .andExpect(jsonPath("$.name").value("가".repeat(200)))
                .andExpect(jsonPath("$.description").value("나".repeat(2000)));
    }

    @Test
    void photoIsSentAsSmallJpeg() throws Exception {
        answer = "{\"name\":\"우산\"}";
        // 투명 PNG도 JPG로 바뀌고, 긴 변이 2,000화소로 줄어듦
        byte[] large = TestImages.write(new BufferedImage(4000, 3000, BufferedImage.TYPE_INT_ARGB), "png");
        draft(large).andExpect(status().isOk());

        BufferedImage sent = TestImages.read(received.jpegImage());
        assertEquals((byte) 0xFF, received.jpegImage()[0]);
        assertEquals((byte) 0xD8, received.jpegImage()[1]);
        assertEquals(2000, sent.getWidth());
        assertEquals(1500, sent.getHeight());
        assertFalse(sent.getColorModel().hasAlpha());
        assertEquals(0xFFFFFFFF, sent.getRGB(0, 0)); // 투명했던 곳은 흰색
    }

    @Test
    void phonePhotoOver5MbIsSentAsSmallJpeg() throws Exception {
        answer = "{\"name\":\"우산\"}";
        // 세로로 찍은 5,000만 화소 사진. 끝에 빈 바이트를 붙여 19MB로 만듦
        byte[] jpeg = TestImages.write(new BufferedImage(8160, 6120, BufferedImage.TYPE_BYTE_GRAY), "jpg");
        byte[] photo = Arrays.copyOf(TestImages.withExif(jpeg, 6), 19 * 1024 * 1024);
        draft(photo).andExpect(status().isOk());

        BufferedImage sent = TestImages.read(received.jpegImage());
        assertEquals(1500, sent.getWidth());
        assertEquals(2000, sent.getHeight());
        assertTrue(received.jpegImage().length < 1024 * 1024);
    }

    @Test
    void photoIsSentUprightWithoutLocation() throws Exception {
        byte[] photo = TestImages.withExif(TestImages.jpeg(), 6);

        answer = "{\"name\":\"우산\"}";
        draft(photo).andExpect(status().isOk());

        assertFalse(new String(received.jpegImage(), StandardCharsets.ISO_8859_1).contains(TestImages.LOCATION));
        assertEquals(30, TestImages.read(received.jpegImage()).getWidth()); // 가로 40 x 세로 30으로 누워 있던 사진을 세움
    }

    @Test
    void unreadableAnswerReturns502() throws Exception {
        for (String wrong : new String[]{"사진을 알아볼 수 없습니다.", "{name: 우산", "{\"name\": }", "{}",
                "{\"name\":\"  \",\"categoryName\":\"카메라\"}", "{\"name\":123}"}) {
            answer = wrong;
            draft(TestImages.jpeg())
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.code").value("AI_REQUEST_FAILED"));
        }
    }

    @Test
    void aiFailureIsReturnedAsIs() throws Exception {
        failure = ErrorCode.AI_NOT_CONFIGURED;
        draft(TestImages.jpeg())
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_NOT_CONFIGURED"));
        failure = ErrorCode.AI_REQUEST_FAILED;
        draft(TestImages.jpeg())
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_REQUEST_FAILED"));
    }

    @Test
    void invalidPhotoIsRejectedBeforeCallingAi() throws Exception {
        draft("not image".getBytes())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ITEM_IMAGE"));
        assertNull(received);
    }
}
