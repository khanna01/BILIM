package com.ssafy.bilim.member.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.service.ItemImageProcessor;
import com.ssafy.bilim.item.service.ItemImageStorage;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

// 회원의 프로필 사진. 사진 검사와 파일 저장은 물품 사진의 코드를 그대로 쓴다.
// 순서도 물품 사진과 같다: 검사 → 새 파일 저장 → DB 커밋 → 옛 파일 삭제 (이유는 ItemImageService에 적혀 있다)
// 그래서 파일을 바꾸는 메서드는 트랜잭션 안에서 부를 수 없다(NEVER).
@Service
@RequiredArgsConstructor
public class ProfileImageService {

    private final ItemImageProcessor processor;
    private final ItemImageStorage storage;
    private final ProfileImageWriter writer;
    private final MemberMapper memberMapper;

    // 처음 올리기와 바꾸기
    @Transactional(propagation = Propagation.NEVER)
    public void save(Long memberId, MultipartFile upload) {
        String newKey = storage.save(processor.process(upload));

        String oldKey;
        try {
            oldKey = writer.change(memberId, newKey);
        } catch (RuntimeException e) {
            storage.delete(newKey);
            throw e;
        }
        deleteFile(oldKey);
    }

    // 사진이 없어도 성공으로 본다.
    @Transactional(propagation = Propagation.NEVER)
    public void delete(Long memberId) {
        deleteFile(writer.change(memberId, null));
    }

    // 탈퇴처럼 다른 트랜잭션 안에서 사진을 지울 때 쓴다. 취소(롤백)되면 사진이 남아야 하므로 커밋된 뒤에 지운다.
    public void deleteFileAfterCommit(String storageKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteFile(storageKey);
            }
        });
    }

    // 회원의 사진으로 등록된 이름일 때만 파일을 연다. 같은 폴더에 있는 물품 사진은 열리지 않는다.
    public Resource load(String storageKey) {
        if (ItemImageStorage.isStorageKey(storageKey) && memberMapper.existsByProfileImageKey(storageKey)) {
            Resource resource = storage.load(storageKey);
            if (resource.exists()) {
                return resource;
            }
        }
        throw new BusinessException(ErrorCode.ITEM_IMAGE_NOT_FOUND);
    }

    private void deleteFile(String storageKey) {
        if (storageKey != null) {
            storage.delete(storageKey);
        }
    }
}
