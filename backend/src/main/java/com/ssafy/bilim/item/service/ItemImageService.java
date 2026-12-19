package com.ssafy.bilim.item.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemImage;
import com.ssafy.bilim.item.dto.ItemImageResponse;
import com.ssafy.bilim.item.mapper.ItemImageMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

// 사진 파일과 DB 기록의 순서를 맞춤
// 파일은 DB처럼 롤백되지 않으므로 [검사 → 새 파일 저장 → DB 커밋 → 이전 파일 삭제] 순서로 처리하고,
// DB 기록이 실패하면 방금 저장한 파일을 직접 지움
// 바깥에서 이미 트랜잭션을 열고 부르면 ItemImageWriter가 끝나도 커밋되지 않아 이 순서가 깨짐
// 그래서 파일을 바꾸는 메서드에는 NEVER(트랜잭션 안에서 부르면 바로 예외)를 붙임
// 이 메서드들의 DB 작업은 ItemImageWriter에만 맡김 (mapper를 직접 부르면 파일을 저장하는 동안 DB 연결을 붙잡음)
@Service
@RequiredArgsConstructor
public class ItemImageService {

    // 서버가 만드는 파일 이름 형식 (UUID + 확장자)
    private static final Pattern STORAGE_KEY = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png)");

    private final ItemImageProcessor processor;
    private final ItemImageStorage storage;
    private final ItemImageWriter writer;
    private final ItemImageMapper itemImageMapper;

    // 사진 파일과 응답에 쓸 형식
    public record ImageContent(Resource resource, String mimeType) {}

    // 사진 추가 (여러 장 중 하나라도 잘못되면 한 장도 저장하지 않음)
    @Transactional(propagation = Propagation.NEVER)
    public List<ItemImageResponse> upload(Long itemId, List<MultipartFile> uploads) {
        if (uploads.size() > ItemImageWriter.MAX_IMAGES) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_LIMIT_EXCEEDED);
        }

        // 1. 전부 검사하고 저장용으로 다시 만든 뒤에 저장 시작
        List<ItemImageFile> files = uploads.stream().map(processor::process).toList();

        List<String> storageKeys = new ArrayList<>();
        try {
            // 2. 새 파일 저장
            for (ItemImageFile file : files) {
                storageKeys.add(storage.save(file));
            }

            // 3. DB 기록 (이 호출이 끝나면 커밋된 상태)
            return writer.add(itemId, storageKeys, files).stream()
                    .map(ItemImageResponse::from)
                    .toList();
        } catch (RuntimeException e) {
            storageKeys.forEach(storage::delete);
            throw e;
        }
    }

    // 사진 교체 (자리 유지)
    @Transactional(propagation = Propagation.NEVER)
    public ItemImageResponse replace(Long itemId, Long imageId, MultipartFile upload) {
        ItemImageFile file = processor.process(upload);
        String newKey = storage.save(file);

        ItemImage before;
        try {
            before = writer.replace(itemId, imageId, newKey, file);
        } catch (RuntimeException e) {
            storage.delete(newKey);
            throw e;
        }

        storage.delete(before.getStorageKey());
        return ItemImageResponse.of(imageId, before.getPosition(), newKey);
    }

    // 사진 삭제
    @Transactional(propagation = Propagation.NEVER)
    public void delete(Long itemId, Long imageId) {
        ItemImage before = writer.delete(itemId, imageId);
        storage.delete(before.getStorageKey());
    }

    // 사진 파일 조회 (DB에 등록된 이름일 때만 파일을 엶)
    public ImageContent getContent(String storageKey) {
        // 로그인 없이 열리는 경로라, 형식이 다른 이름은 DB를 조회하지 않고 거절
        ItemImage image = STORAGE_KEY.matcher(storageKey).matches()
                ? itemImageMapper.findByStorageKey(storageKey)
                : null;
        if (image == null) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_NOT_FOUND);
        }

        Resource resource = storage.load(image.getStorageKey());
        if (!resource.exists()) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_NOT_FOUND);
        }
        return new ImageContent(resource, image.getMimeType());
    }
}
