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
                {"name":" 소니 A7M4 ","categoryName":"촬영 장비",
                 "notes":"사진에서 보이는 하자 없음","parts":"본체 1, 렌즈 1","size":"약 131×96×80mm, 658g",
                 "specs":"3300만 화소 / E마운트","model":"Sony A7 IV",
                 "managementCode":"HACK-1","status":"DISPOSED"}
                ```
                """;
        draft(TestImages.jpeg())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("소니 A7M4"))
                .andExpect(jsonPath("$.categoryName").value("촬영 장비"))
                .andExpect(jsonPath("$.description").value(
                        "모델: Sony A7 IV\n사양: 3300만 화소 / E마운트 [확인]\n크기·무게: 약 131×96×80mm, 658g [확인]\n"
                                + "구성품: 본체 1, 렌즈 1\n특이사항: 사진에서 보이는 하자 없음"))
                .andExpect(jsonPath("$.managementCode").doesNotExist())
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void everyCategoryIsInInstructionAndAccepted() throws Exception {
        assertEquals("촬영 장비, 컴퓨터, 음향·발표, 충전·케이블, 공구, 문구, 생활, 여가, 기타",
                String.join(", ", ItemDraftService.CATEGORIES));
        for (String category : ItemDraftService.CATEGORIES) {
            answer = json.writeValueAsString(Map.of("name", "물품", "categoryName", category));
            draft(TestImages.jpeg())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.categoryName").value(category));
            assertTrue(received.instruction().contains("\n  - " + category + ": "), category);
        }
    }

    @Test
    void unknownCategoryAndMissingValuesBecomeNull() throws Exception {
        answer = "{\"name\":\"우산\",\"categoryName\":\"생활용품\",\"model\":null}";
        draft(TestImages.jpeg())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("우산"))
                .andExpect(jsonPath("$.categoryName").value(nullValue()))
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    @Test
    void withoutModelSizeIsLeftOutAndSpecsNeedNoCheck() throws Exception {
        // 모델을 모르면 사양은 사진에서 본 것이라 표시가 없고, 크기·무게는 어림짐작이라 버림
        for (String model : new String[]{"\"model\":null,", "\"model\":\" \",", "\"model\":\"모델:\",", "\"model\":7,", ""}) {
            answer = "{" + model + "\"specs\":\"HDMI A타입\",\"size\":\"약 2m, 100g\",\"notes\":\"피복 긁힘\"}";
            draft(TestImages.jpeg())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(nullValue()))
                    .andExpect(jsonPath("$.description").value("사양: HDMI A타입\n특이사항: 피복 긁힘"));
        }
    }

    @Test
    void onlyRememberedPartsAreMarked() throws Exception {
        answer = "{\"model\":\"모델: Sony A7 IV\",\"size\":\"크기·무게: 약 658g\",\"parts\":\"본체 1, 렌즈 1\"}";
        draft(TestImages.jpeg())
                .andExpect(jsonPath("$.description").value("모델: Sony A7 IV\n크기·무게: 약 658g [확인]\n구성품: 본체 1, 렌즈 1"));
    }

    @Test
    void unknownOrMalformedPartsAreLeftOut() throws Exception {
        // 모르는 항목(null·빈 글자·빠짐)과 글자가 아닌 값은 줄째로 뺌
        for (String others : new String[]{"\"parts\":null,\"notes\":\"  \"", "\"parts\":[\"본체\"],\"notes\":3",
                "\"description\":\"약속하지 않은 자유 문장\""}) {
            answer = "{\"name\":\"우산\",\"specs\":\"장우산 / 자동 펼침\"," + others + "}";
            draft(TestImages.jpeg())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.description").value("사양: 장우산 / 자동 펼침"));
        }
    }

    @Test
    void eachPartStaysOnOneLineWithOneLabel() throws Exception {
        // 항목 안의 줄바꿈은 빈칸으로 바꾸고, AI가 항목 이름까지 적으면 한 번만 남김
        answer = json.writeValueAsString(Map.of(
                "specs", "사양: 접이식\n\n / 4단", "parts", "구성품 : 삼각대 1, 가방 1", "notes", "특이사항:"));
        draft(TestImages.jpeg())
                .andExpect(jsonPath("$.description").value("사양: 접이식 / 4단\n구성품: 삼각대 1, 가방 1"));
    }

    @Test
    void longValuesAreCut() throws Exception {
        answer = json.writeValueAsString(Map.of("name", "가".repeat(300), "model", "나".repeat(3000),
                "specs", "다".repeat(3000), "size", "라".repeat(3000), "parts", "마".repeat(3000), "notes", "바".repeat(3000)));
        // 앞 항목이 길어도 뒤 항목과 확인 표시가 사라지지 않음
        draft(TestImages.jpeg())
                .andExpect(jsonPath("$.name").value("가".repeat(200)))
                .andExpect(jsonPath("$.description").value("모델: " + "나".repeat(200)
                        + "\n사양: " + "다".repeat(200) + " [확인]\n크기·무게: " + "라".repeat(200) + " [확인]"
                        + "\n구성품: " + "마".repeat(200) + "\n특이사항: " + "바".repeat(200)));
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
                "{\"name\":\"  \",\"categoryName\":\"촬영 장비\"}", "{\"name\":123}",
                "{\"description\":\"약속하지 않은 자유 문장\"}", "{\"notes\":\"특이사항:\"}", "{\"size\":\"약 10cm\"}"}) {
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
