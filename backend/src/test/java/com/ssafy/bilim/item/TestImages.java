package com.ssafy.bilim.item;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;

// 테스트용 사진 파일 생성
public final class TestImages {

    private TestImages() {}

    public static byte[] jpeg() {
        return write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "jpg");
    }

    // 투명한 부분이 있는 PNG
    public static byte[] png() {
        return write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_ARGB), "png");
    }

    public static byte[] write(BufferedImage image, String format) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, format, output)) {
                throw new IllegalStateException("테스트 사진을 만들지 못했습니다: " + format);
            }
            return output.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
