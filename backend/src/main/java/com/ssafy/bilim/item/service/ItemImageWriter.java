package com.ssafy.bilim.item.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemImage;
import com.ssafy.bilim.item.mapper.ItemImageMapper;
import com.ssafy.bilim.item.mapper.ItemMapper;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

// 사진 정보를 DB에 기록 (파일은 ItemImageService가 다룸)
// 같은 클래스 안에서 부르면 @Transactional이 적용되지 않아 ItemImageService와 나눔
@Component
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ItemImageWriter {

    static final int MAX_IMAGES = 5;

    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;

    // 저장해 둔 파일들을 물품의 빈 자리에 앞에서부터 연결
    public List<ItemImage> add(Long itemId, List<String> storageKeys, List<ItemImageFile> files) {

        // 1. 물품 행 lock (동시에 올려도 한 요청씩 빈 자리를 세게 됨)
        lockItem(itemId);

        // 2. 빈 자리 확인
        List<Integer> emptyPositions = findEmptyPositions(itemId);
        if (files.size() > emptyPositions.size()) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_LIMIT_EXCEEDED);
        }

        // 3. 사진 정보 저장
        for (int i = 0; i < files.size(); i++) {
            ItemImageFile file = files.get(i);
            requireOne(itemImageMapper.insert(new ItemImage(itemId, storageKeys.get(i), emptyPositions.get(i),
                    file.type().getMimeType(), file.bytes().length)));
        }

        return itemImageMapper.findByItemIds(List.of(itemId));
    }

    // 자리는 그대로 두고 파일만 교체. 교체 전 사진 정보를 돌려줌 (이전 파일을 지우는 데 씀)
    public ItemImage replace(Long itemId, Long imageId, String storageKey, ItemImageFile file) {
        lockItem(itemId);
        ItemImage before = findImage(itemId, imageId);
        requireOne(itemImageMapper.updateFile(imageId, storageKey, file.type().getMimeType(), file.bytes().length));
        return before;
    }

    // 삭제한 사진 정보를 돌려줌
    public ItemImage delete(Long itemId, Long imageId) {
        lockItem(itemId);
        ItemImage before = findImage(itemId, imageId);
        requireOne(itemImageMapper.delete(imageId));
        return before;
    }

    private void lockItem(Long itemId) {
        if (itemMapper.findByIdForUpdate(itemId) == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }
    }

    private ItemImage findImage(Long itemId, Long imageId) {
        ItemImage image = itemImageMapper.findByIdAndItemId(imageId, itemId);
        if (image == null) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_NOT_FOUND);
        }
        return image;
    }

    private List<Integer> findEmptyPositions(Long itemId) {
        List<Integer> used = itemImageMapper.findByItemIds(List.of(itemId)).stream()
                .map(ItemImage::getPosition)
                .toList();
        List<Integer> empty = new ArrayList<>();
        for (int position = 1; position <= MAX_IMAGES; position++) {
            if (!used.contains(position)) {
                empty.add(position);
            }
        }
        return empty;
    }

    private void requireOne(int result) {
        if (result != 1) {
            throw new IllegalStateException("물품 사진 정보 저장에 실패했습니다.");
        }
    }
}
