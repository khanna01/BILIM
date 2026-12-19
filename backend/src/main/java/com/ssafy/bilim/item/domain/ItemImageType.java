package com.ssafy.bilim.item.domain;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 올릴 수 있는 사진 형식
@Getter
@RequiredArgsConstructor
public enum ItemImageType {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png");

    private final String mimeType;
    private final String extension;

    // ImageIO가 파일 내용을 보고 알려 준 형식 이름("JPEG", "png")으로 찾음
    public static Optional<ItemImageType> fromFormatName(String formatName) {
        return Arrays.stream(values())
                .filter(type -> type.name().equalsIgnoreCase(formatName))
                .findFirst();
    }
}
