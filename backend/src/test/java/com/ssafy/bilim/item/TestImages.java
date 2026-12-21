package com.ssafy.bilim.item;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

// 테스트용 사진 파일 생성
public final class TestImages {

    // 촬영 정보 구역에 넣어 두고, 결과 파일에 남았는지 찾아볼 글자
    public static final String LOCATION = "GPS 37.5,127.0";

    private TestImages() {}

    public static byte[] jpeg() {
        return write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "jpg");
    }

    // 전부 투명한 PNG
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

    // 여러 번에 나눠 점점 선명해지게 담은 JPG
    public static byte[] progressiveJpeg(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
            writer.setOutput(output);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    public static BufferedImage read(byte[] bytes) {
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // 휴대폰 사진처럼 촬영 정보(EXIF) 구역을 JPG의 시작 표시(2바이트) 뒤에 끼워 넣음
    // EXIF에는 방향 번호 한 칸과, 위치 정보를 흉내 낸 글자가 들어 있음
    public static byte[] withExif(byte[] jpeg, int orientation) {
        byte[] location = LOCATION.getBytes(StandardCharsets.US_ASCII);
        ByteBuffer exif = ByteBuffer.allocate(6 + 8 + 2 + 12 + 4 + location.length);
        exif.put("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
        exif.put("MM".getBytes(StandardCharsets.US_ASCII)).putShort((short) 42).putInt(8);
        exif.putShort((short) 1); // 항목 수
        exif.putShort((short) 0x0112).putShort((short) 3).putInt(1) // 방향(0x0112), 2바이트 정수 1개
                .putShort((short) orientation).putShort((short) 0);
        exif.putInt(0); // 다음 구역 없음
        exif.put(location);

        ByteBuffer result = ByteBuffer.allocate(jpeg.length + 4 + exif.capacity());
        result.put(jpeg, 0, 2);
        result.putShort((short) 0xFFE1).putShort((short) (exif.capacity() + 2)).put(exif.array());
        result.put(jpeg, 2, jpeg.length - 2);
        return result.array();
    }
}
