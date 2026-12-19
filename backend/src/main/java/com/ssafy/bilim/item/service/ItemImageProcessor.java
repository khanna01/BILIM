package com.ssafy.bilim.item.service;

import com.drew.imaging.jpeg.JpegMetadataReader;
import com.drew.imaging.jpeg.JpegProcessingException;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifReader;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemImageType;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

// 올라온 파일이 진짜 JPG·PNG 사진인지 확인하고, 저장할 파일을 새로 만듦
// - 확장자와 Content-Type은 보내는 쪽이 마음대로 적을 수 있어 믿지 않고, 실제로 열어 봄
// - 원본에는 촬영 위치·시각 같은 정보(EXIF)가 들어 있을 수 있어, 그림만 옮겨 그린 새 파일을 저장함
@Component
public class ItemImageProcessor {

    private static final long MAX_BYTES = 5_242_880; // 5MB

    // 용량은 작아도 펼치면 메모리를 크게 쓰는 파일(압축 폭탄)을 막는 가로×세로 상한
    private static final long MAX_PIXELS = 25_000_000;

    // 저장할 사진의 긴 변 화소 수. 다시 만든 파일이 원본보다 커져 5MB를 넘는 일을 줄임 (PNG는 그래도 넘을 수 있음)
    private static final int MAX_SIDE = 2_000;

    // 저장용. 올린 형식(JPG·PNG) 그대로 만듦
    public ItemImageFile process(MultipartFile upload) {
        return process(upload, false);
    }

    // AI 전송용. PNG도 JPG로 만듦
    public ItemImageFile processAsJpeg(MultipartFile upload) {
        return process(upload, true);
    }

    private ItemImageFile process(MultipartFile upload, boolean asJpeg) {
        if (upload.getSize() > MAX_BYTES) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_TOO_LARGE);
        }

        ItemImageFile file;
        try {
            file = rebuild(upload.getBytes(), asJpeg);
        } catch (IOException | RuntimeException e) {
            // ImageIO는 깨진 파일에 IOException 말고도 여러 RuntimeException을 던짐
            throw new BusinessException(ErrorCode.INVALID_ITEM_IMAGE);
        }

        // 실제로 저장할 파일도 제한 안이어야 함
        if (file.bytes().length > MAX_BYTES) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_TOO_LARGE);
        }
        return file;
    }

    private ItemImageFile rebuild(byte[] original, boolean asJpeg) throws IOException {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(original))) {

            // 1. 파일 내용으로 형식 확인
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("이미지가 아닌 파일");
            }

            ImageReader reader = readers.next();
            try {
                ItemImageType type = ItemImageType.fromFormatName(reader.getFormatName())
                        .orElseThrow(() -> new IOException("허용하지 않는 형식"));

                // 2. 펼치기 전에 크기부터 확인
                reader.setInput(input, true, true); // 한 번만 읽고, 사진에 딸린 부가 정보는 건너뜀
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) {
                    throw new IOException("화소 수 초과");
                }

                // 3. 펼치기. 아주 큰 사진은 step 화소마다 하나씩만 읽어 메모리를 아낌
                // 뒤가 조금 잘린 JPG는 브라우저처럼 남은 부분만 보여 주므로 통과함
                int step = Math.max(1, Math.max(width, height) / MAX_SIDE);
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage image = fixGrayWithAlpha(reader.read(0, param));

                // 4. 바로 세우고 줄여서 새 파일로 만들기
                int orientation = type == ItemImageType.JPEG ? readOrientation(original) : 1;
                ItemImageType savedType = asJpeg ? ItemImageType.JPEG : type;
                return new ItemImageFile(write(redraw(image, orientation, savedType), savedType), savedType);
            } finally {
                reader.dispose();
            }
        }
    }

    // 휴대폰은 세로로 찍어도 그림은 눕혀 저장하고 「돌려서 보여 달라」는 번호(1~8)만 EXIF에 적음
    // EXIF를 버리면 이 번호도 사라지므로 먼저 읽어 둠. 없거나 읽을 수 없으면 1(그대로)
    private int readOrientation(byte[] original) {
        try {
            ExifIFD0Directory exif = JpegMetadataReader
                    .readMetadata(new ByteArrayInputStream(original), List.of(new ExifReader()))
                    .getFirstDirectoryOfType(ExifIFD0Directory.class);
            Integer orientation = exif == null ? null : exif.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
            return orientation == null ? 1 : orientation;
        } catch (JpegProcessingException | IOException | RuntimeException e) {
            return 1;
        }
    }

    // 「회색 + 투명」 PNG는 그대로 옮겨 그리면 Java가 회색의 밝기를 다르게 해석해 밝아짐
    // 그래서 회색 값을 빨강·초록·파랑에 똑같이 넣은 보통 그림으로 바꿔 둠
    private BufferedImage fixGrayWithAlpha(BufferedImage image) {
        if (image.getRaster().getNumBands() != 2) {
            return image;
        }

        int shift = image.getSampleModel().getSampleSize(0) - 8; // 16비트 값은 8비트로 줄임
        BufferedImage fixed = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int gray = image.getRaster().getSample(x, y, 0) >> shift;
                int alpha = image.getRaster().getSample(x, y, 1) >> shift;
                fixed.setRGB(x, y, alpha << 24 | gray << 16 | gray << 8 | gray);
            }
        }
        return fixed;
    }

    // 새 그림판에 바로 세워 옮겨 그림. PNG의 투명한 부분은 유지하고, 투명을 담지 못하는 JPG에는 흰 바탕을 깖
    private BufferedImage redraw(BufferedImage image, int orientation, ItemImageType savedType) {
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));

        // 5~8번은 90도 돌아간 사진이라 가로와 세로가 바뀜
        boolean sideways = orientation >= 5 && orientation <= 8;
        boolean transparent = savedType == ItemImageType.PNG && image.getColorModel().hasAlpha();
        BufferedImage result = new BufferedImage(
                sideways ? height : width,
                sideways ? width : height,
                transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);

        Graphics2D graphics = result.createGraphics();
        if (!transparent) {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, result.getWidth(), result.getHeight());
        }
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.transform(uprightTransform(orientation, width, height));
        graphics.drawImage(image, 0, 0, width, height, null);
        graphics.dispose();
        return result;
    }

    // EXIF 방향 번호별로 똑바로 세우는 이동·회전·뒤집기. 여섯 숫자는 아래 식의 계수
    // 새 x = a*x + c*y + e, 새 y = b*x + d*y + f  (a, b, c, d, e, f 순서)
    private AffineTransform uprightTransform(int orientation, int width, int height) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, width, 0); // 좌우 뒤집힘
            case 3 -> new AffineTransform(-1, 0, 0, -1, width, height); // 180도
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, height); // 위아래 뒤집힘
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0); // 왼쪽으로 눕고 뒤집힘
            case 6 -> new AffineTransform(0, 1, -1, 0, height, 0); // 왼쪽으로 누움 (세로 사진에 흔함)
            case 7 -> new AffineTransform(0, -1, -1, 0, height, width); // 오른쪽으로 눕고 뒤집힘
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, width); // 오른쪽으로 누움
            default -> new AffineTransform();
        };
    }

    private byte[] write(BufferedImage image, ItemImageType type) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, type.getExtension(), output)) {
            throw new IOException("사진 파일을 만들지 못함");
        }
        return output.toByteArray();
    }
}
