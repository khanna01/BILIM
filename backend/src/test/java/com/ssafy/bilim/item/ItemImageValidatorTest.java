package com.ssafy.bilim.item;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemImageType;
import com.ssafy.bilim.item.service.ItemImageValidator;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ItemImageValidatorTest {

    private static final int MAX_BYTES = 5_242_880;

    private final ItemImageValidator validator = new ItemImageValidator();

    private MockMultipartFile file(String name, String contentType, byte[] bytes) {
        return new MockMultipartFile("file", name, contentType, bytes);
    }

    private void assertRejected(ErrorCode code, byte[] bytes) {
        BusinessException error = assertThrows(BusinessException.class,
                () -> validator.validate(file("photo.jpg", "image/jpeg", bytes)));
        assertEquals(code, error.getErrorCode());
    }

    @Test
    void typeComesFromContentNotFromNameOrContentType() {
        // 이름과 Content-Type은 JPG라고 적었지만 내용은 PNG
        var result = validator.validate(file("photo.jpg", "image/jpeg", TestImages.png()));
        assertEquals(ItemImageType.PNG, result.type());
        assertArrayEquals(TestImages.png(), result.bytes());

        assertEquals(ItemImageType.JPEG,
                validator.validate(file("x", "text/plain", TestImages.jpeg())).type());
    }

    @Test
    void rejectsFilesThatAreNotJpegOrPng() {
        byte[] gif = TestImages.write(new BufferedImage(10, 10, BufferedImage.TYPE_BYTE_INDEXED), "gif");
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, gif);
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, "<script>alert(1)</script>".getBytes());
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, new byte[0]);
    }

    @Test
    void rejectsBrokenImages() {
        byte[] png = TestImages.png();
        // 앞부분(PNG 표시)만 맞고 뒤가 잘린 파일
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, Arrays.copyOf(png, png.length / 2));
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, Arrays.copyOf(png, 8));
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, Arrays.copyOf(TestImages.jpeg(), 20));
    }

    @Test
    void rejectsSmallFileWithTooManyPixels() {
        // 단색이라 파일은 작지만 1억 화소
        byte[] bomb = TestImages.write(new BufferedImage(10_000, 10_000, BufferedImage.TYPE_BYTE_BINARY), "png");
        assertEquals(true, bomb.length < MAX_BYTES);
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, bomb);
    }

    @Test
    void acceptsExactly5MbAndRejectsOneByteMore() {
        // JPEG는 끝 표시 뒤에 붙은 바이트를 무시하므로 크기만 늘릴 수 있음
        byte[] limit = Arrays.copyOf(TestImages.jpeg(), MAX_BYTES);
        assertEquals(ItemImageType.JPEG, validator.validate(file("a.jpg", "image/jpeg", limit)).type());
        assertRejected(ErrorCode.ITEM_IMAGE_TOO_LARGE, Arrays.copyOf(limit, MAX_BYTES + 1));
    }
}
