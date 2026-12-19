package com.ssafy.bilim.item.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemImage {
    private Long id;
    private Long itemId;
    private String storageKey; // 업로드 폴더 안의 파일 이름 (서버가 만든 UUID + 확장자)
    private int position; // 1~5, 가장 작은 값이 대표 사진
    private String mimeType;
    private long byteSize;

    public ItemImage(Long itemId, String storageKey, int position, String mimeType, long byteSize) {
        this.itemId = itemId;
        this.storageKey = storageKey;
        this.position = position;
        this.mimeType = mimeType;
        this.byteSize = byteSize;
    }
}
