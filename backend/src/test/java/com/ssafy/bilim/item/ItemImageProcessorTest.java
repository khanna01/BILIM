package com.ssafy.bilim.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemImageType;
import com.ssafy.bilim.item.service.ItemImageProcessor;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ItemImageProcessorTest {

    private static final int MAX_UPLOAD_BYTES = 20_971_520; // 20MB
    private static final int MAX_SAVED_BYTES = 5_242_880; // 5MB

    private final ItemImageProcessor processor = new ItemImageProcessor();

    private MockMultipartFile file(String name, String contentType, byte[] bytes) {
        return new MockMultipartFile("file", name, contentType, bytes);
    }

    private void assertRejected(ErrorCode code, byte[] bytes) {
        BusinessException error = assertThrows(BusinessException.class,
                () -> processor.process(file("photo.jpg", "image/jpeg", bytes)));
        assertEquals(code, error.getErrorCode());
    }

    @Test
    void typeComesFromContentNotFromNameOrContentType() {
        // 이름과 Content-Type은 JPG라고 적었지만 내용은 PNG
        var result = processor.process(file("photo.jpg", "image/jpeg", TestImages.png()));
        assertEquals(ItemImageType.PNG, result.type());
        assertEquals(40, TestImages.read(result.bytes()).getWidth());

        assertEquals(ItemImageType.JPEG,
                processor.process(file("x", "text/plain", TestImages.jpeg())).type());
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
        assertTrue(bomb.length < MAX_UPLOAD_BYTES);
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, bomb);
    }

    @Test
    void acceptsPhonePhotosUpToPixelLimit() {
        // 5,000만 화소 휴대폰 사진. 용량도 20MB를 꽉 채움
        byte[] phone = TestImages.write(new BufferedImage(8_160, 6_120, BufferedImage.TYPE_BYTE_GRAY), "jpg");
        BufferedImage saved = saved(Arrays.copyOf(phone, MAX_UPLOAD_BYTES));
        assertEquals(2_000, saved.getWidth());
        assertEquals(1_500, saved.getHeight());

        // 상한은 8,192 x 6,144
        saved = saved(TestImages.write(new BufferedImage(8_192, 6_144, BufferedImage.TYPE_BYTE_BINARY), "png"));
        assertEquals(2_000, saved.getWidth());
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE,
                TestImages.write(new BufferedImage(8_193, 6_144, BufferedImage.TYPE_BYTE_BINARY), "png"));
    }

    @Test
    void rejectsPhotoWithTooLongSide() {
        assertEquals(2_000, saved(TestImages.write(
                new BufferedImage(20_000, 10, BufferedImage.TYPE_BYTE_BINARY), "png")).getWidth());
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE,
                TestImages.write(new BufferedImage(20_001, 10, BufferedImage.TYPE_BYTE_BINARY), "png"));
    }

    @Test
    void unknownJpegStructureIsTreatedAsProgressive() {
        // 시작 표시 뒤에 규격에 없는 구역(FF 00)을 끼워, 뒤의 구역을 잘못 읽게 만든 파일
        byte[] jpeg = TestImages.write(new BufferedImage(5_000, 2_501, BufferedImage.TYPE_BYTE_GRAY), "jpg");
        assertEquals(2_000, saved(jpeg).getWidth());
        byte[] strange = ByteBuffer.allocate(jpeg.length + 2)
                .put(jpeg, 0, 2).put((byte) 0xFF).put((byte) 0).put(jpeg, 2, jpeg.length - 2).array();
        assertRejected(ErrorCode.ITEM_IMAGE_NOT_STORABLE, strange);
    }

    @Test
    void progressiveJpegHasLowerPixelLimit() {
        // 펼칠 때 메모리를 많이 쓰는 progressive JPG는 1,250만 화소까지만 받음
        byte[] limit = TestImages.progressiveJpeg(new BufferedImage(5_000, 2_500, BufferedImage.TYPE_BYTE_GRAY));
        assertEquals(2_000, saved(limit).getWidth());
        assertRejected(ErrorCode.ITEM_IMAGE_NOT_STORABLE,
                TestImages.progressiveJpeg(new BufferedImage(5_001, 2_500, BufferedImage.TYPE_BYTE_GRAY)));
    }

    @Test
    void acceptsExactly20MbAndRejectsOneByteMore() {
        // JPEG는 끝 표시 뒤에 붙은 바이트를 무시하므로 크기만 늘릴 수 있음
        byte[] limit = Arrays.copyOf(TestImages.jpeg(), MAX_UPLOAD_BYTES);
        assertEquals(ItemImageType.JPEG, processor.process(file("a.jpg", "image/jpeg", limit)).type());
        assertRejected(ErrorCode.ITEM_IMAGE_TOO_LARGE, Arrays.copyOf(limit, MAX_UPLOAD_BYTES + 1));
    }

    private BufferedImage saved(byte[] bytes) {
        return TestImages.read(processor.process(file("photo.jpg", "image/jpeg", bytes)).bytes());
    }

    private void assertColor(Color expected, int rgb) {
        // JPG는 색이 조금 달라질 수 있어 여유를 둠
        Color actual = new Color(rgb);
        int difference = Math.abs(expected.getRed() - actual.getRed())
                + Math.abs(expected.getGreen() - actual.getGreen())
                + Math.abs(expected.getBlue() - actual.getBlue());
        assertTrue(difference < 60, "기대 " + expected + ", 실제 " + actual);
    }

    @Test
    void photoInformationIsRemoved() {
        byte[] original = TestImages.withExif(TestImages.jpeg(), 1);
        assertTrue(new String(original, StandardCharsets.ISO_8859_1).contains(TestImages.LOCATION));

        byte[] saved = processor.process(file("photo.jpg", "image/jpeg", original)).bytes();

        String content = new String(saved, StandardCharsets.ISO_8859_1);
        assertFalse(content.contains("Exif"));
        assertFalse(content.contains(TestImages.LOCATION));
    }

    @Test
    void photoIsTurnedUprightForEveryOrientation() {
        // 네 귀퉁이 색이 다른 바로 선 그림 (가로 40, 세로 60)
        Color[] corners = {Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW}; // 왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래

        // 방향 번호별로 카메라가 저장한 그림의 네 귀퉁이에 바로 선 그림의 어느 귀퉁이가 와 있는지 (EXIF 규격)
        int[][] stored = {
                {0, 1, 2, 3}, {1, 0, 3, 2}, {3, 2, 1, 0}, {2, 3, 0, 1},
                {0, 2, 1, 3}, {1, 3, 0, 2}, {3, 1, 2, 0}, {2, 0, 3, 1}};

        for (int orientation = 1; orientation <= 8; orientation++) {
            int width = orientation >= 5 ? 60 : 40;
            int height = orientation >= 5 ? 40 : 60;
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            for (int i = 0; i < 4; i++) {
                graphics.setColor(corners[stored[orientation - 1][i]]);
                graphics.fillRect(i % 2 * width / 2, i / 2 * height / 2, width / 2, height / 2);
            }
            graphics.dispose();

            BufferedImage saved = saved(TestImages.withExif(TestImages.write(image, "jpg"), orientation));

            assertEquals(40, saved.getWidth(), "방향 " + orientation);
            assertEquals(60, saved.getHeight(), "방향 " + orientation);
            assertColor(corners[0], saved.getRGB(10, 15));
            assertColor(corners[1], saved.getRGB(30, 15));
            assertColor(corners[2], saved.getRGB(10, 45));
            assertColor(corners[3], saved.getRGB(30, 45));
        }
    }

    @Test
    void transparentPngStaysTransparent() {
        BufferedImage image = new BufferedImage(40, 30, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(5, 5, 0x80FF0000); // 반투명 빨강
        BufferedImage saved = saved(TestImages.write(image, "png"));

        assertEquals(0, saved.getRGB(0, 0) >>> 24);
        assertEquals(0x80, saved.getRGB(5, 5) >>> 24);
    }

    @Test
    void rejectsPhotoWhenSavedFileExceeds5Mb() {
        // 256색 PNG는 작지만, 다시 만들면 색을 화소마다 저장해 5MB를 넘음
        Random random = new Random(1);
        byte[] palette = new byte[256 * 3];
        random.nextBytes(palette);
        BufferedImage noise = new BufferedImage(2_000, 1_800, BufferedImage.TYPE_BYTE_INDEXED,
                new IndexColorModel(8, 256, palette, 0, false));
        byte[] pixels = new byte[2_000 * 1_800];
        random.nextBytes(pixels);
        noise.getRaster().setDataElements(0, 0, 2_000, 1_800, pixels);
        byte[] original = TestImages.write(noise, "png");

        assertTrue(original.length < MAX_SAVED_BYTES);
        assertRejected(ErrorCode.ITEM_IMAGE_NOT_STORABLE, original);
    }

    @Test
    void largePhotoIsShrunkAndTurnedTogether() {
        // 위쪽 절반이 빨강인 세로 사진을 휴대폰처럼 왼쪽으로 눕혀 저장 → 누운 그림에서는 왼쪽 절반이 빨강
        BufferedImage image = new BufferedImage(4_200, 2_800, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, 2_100, 2_800);
        graphics.setColor(Color.BLUE);
        graphics.fillRect(2_100, 0, 2_100, 2_800);
        graphics.dispose();

        BufferedImage saved = saved(TestImages.withExif(TestImages.write(image, "jpg"), 6));

        assertEquals(1_333, saved.getWidth());
        assertEquals(2_000, saved.getHeight());
        assertColor(Color.RED, saved.getRGB(0, 0));
        assertColor(Color.RED, saved.getRGB(1_332, 990));
        assertColor(Color.BLUE, saved.getRGB(0, 1_010));
        assertColor(Color.BLUE, saved.getRGB(1_332, 1_999));
    }

    @Test
    void large16BitPngIsReadSparsely() {
        // 색 하나를 2바이트로 담은 PNG. 메모리를 아끼려고 절반만 읽어 긴 변이 2,000보다 조금 작아질 수 있음
        ComponentColorModel model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_sRGB),
                true, false, Transparency.TRANSLUCENT, DataBuffer.TYPE_USHORT);
        BufferedImage image = new BufferedImage(model, model.createCompatibleWritableRaster(3_000, 200), false, null);
        assertEquals(1_500, saved(TestImages.write(image, "png")).getWidth());

        BufferedImage small = new BufferedImage(model, model.createCompatibleWritableRaster(2_000, 200), false, null);
        assertEquals(2_000, saved(TestImages.write(small, "png")).getWidth());
    }

    @Test
    void textInPngIsRemoved() {
        // PNG 첫 구역(33바이트) 뒤에 글자 구역(tEXt)을 끼워 넣음: [길이][이름][내용][검사값]
        byte[] png = TestImages.png();
        byte[] text = ("tEXtComment\0" + TestImages.LOCATION).getBytes(StandardCharsets.ISO_8859_1);
        CRC32 crc = new CRC32();
        crc.update(text);
        byte[] original = ByteBuffer.allocate(png.length + text.length + 8)
                .put(png, 0, 33).putInt(text.length - 4).put(text).putInt((int) crc.getValue())
                .put(png, 33, png.length - 33).array();

        byte[] saved = processor.process(file("photo.png", "image/png", original)).bytes();

        assertFalse(new String(saved, StandardCharsets.ISO_8859_1).contains(TestImages.LOCATION));
    }

    @Test
    void grayPngWithAlphaKeepsBrightness() {
        for (int dataType : new int[]{DataBuffer.TYPE_BYTE, DataBuffer.TYPE_USHORT}) {
            ComponentColorModel model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_GRAY),
                    true, false, Transparency.TRANSLUCENT, dataType);
            BufferedImage image = new BufferedImage(
                    model, model.createCompatibleWritableRaster(10, 10), false, null);
            int scale = dataType == DataBuffer.TYPE_BYTE ? 1 : 257; // 16비트는 0~65535
            image.getRaster().setPixel(3, 3, new int[]{100 * scale, 200 * scale});

            BufferedImage saved = saved(TestImages.write(image, "png"));

            Color pixel = new Color(saved.getRGB(3, 3), true);
            assertEquals(200, pixel.getAlpha());
            assertEquals(100, pixel.getRed(), 1); // 반투명을 옮겨 그릴 때의 반올림 차이 1까지 허용
            assertEquals(pixel.getRed(), pixel.getBlue());
        }
    }
}
