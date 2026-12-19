package com.ssafy.bilim.item.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemImageType;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

// 올라온 파일이 진짜 JPG·PNG 사진인지 확인
// 확장자와 Content-Type은 보내는 쪽이 마음대로 적을 수 있어 믿지 않고, 실제로 열어 봄
@Component
public class ItemImageValidator {

    static final long MAX_BYTES = 5_242_880; // 5MB

    // 용량은 작아도 펼치면 수 GB가 되는 파일(압축 폭탄)을 막는 가로×세로 상한
    private static final long MAX_PIXELS = 50_000_000;

    // 확인용으로 펼칠 때 남길 긴 변의 화소 수 (전체를 메모리에 올리지 않기 위함)
    private static final int CHECK_SIZE = 1_000;

    public ItemImageFile validate(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_TOO_LARGE);
        }

        try {
            return read(file.getBytes());
        } catch (IOException | RuntimeException e) {
            // ImageIO는 깨진 파일에 IOException 말고도 여러 RuntimeException을 던짐
            throw new BusinessException(ErrorCode.INVALID_ITEM_IMAGE);
        }
    }

    private ItemImageFile read(byte[] bytes) throws IOException {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {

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

                // 3. 끝까지 펼쳐 보기 (step 화소마다 하나씩만 남김)
                // 뒤가 조금 잘린 JPG는 브라우저처럼 남은 부분만 보여 주므로 통과함
                int step = Math.max(1, Math.max(width, height) / CHECK_SIZE);
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage preview = reader.read(0, param);

                return new ItemImageFile(bytes, type, preview);
            } finally {
                reader.dispose();
            }
        }
    }
}
