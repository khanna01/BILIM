package com.ssafy.bilim.item.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.CreateItemRequest;
import com.ssafy.bilim.item.dto.ItemResponse;
import com.ssafy.bilim.item.dto.UpdateItemRequest;
import com.ssafy.bilim.item.mapper.ItemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemService {

    // 등록 이력에 남기는 서버 고정 사유
    private static final String REGISTER_REASON = "물품 등록";

    private final ItemMapper itemMapper;

    // 물품 등록 (actorId: 등록을 처리한 관리자 id)
    @Transactional
    public ItemResponse register(CreateItemRequest request, Long actorId) {

        // 1. 초기 상태 확인 (AVAILABLE / REPAIR / LOST만 허용)
        if (!request.getStatus().isInitialStatus()) {
            throw new BusinessException(ErrorCode.INVALID_ITEM_STATUS);
        }

        // 2. 관리번호 중복 확인
        if (itemMapper.existsByManagementCode(request.getManagementCode())) {
            throw new BusinessException(ErrorCode.DUPLICATE_MANAGEMENT_CODE);
        }

        // 3. 물품 객체 생성
        Item item = new Item(
                request.getName(),
                request.getCategoryName(),
                request.getDescription(),
                request.getManagementCode(),
                request.getStatus()
        );

        // 4. 물품 저장 (동시 등록으로 UNIQUE 발생 시에도 중복 오류로 응답)
        try {
            int result = itemMapper.insert(item);

            if (result != 1) {
                throw new IllegalStateException("물품 등록에 실패했습니다.");
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_MANAGEMENT_CODE);
        }

        // 5. 등록 이력 기록 (등록이므로 fromStatus는 null)
        int historyResult = itemMapper.insertStatusHistory(
                item.getId(),
                null,
                item.getStatus(),
                REGISTER_REASON,
                actorId
        );

        if (historyResult != 1) {
            throw new IllegalStateException("물품 이력 기록에 실패했습니다.");
        }

        // 6. 등록 결과 응답 반환
        return ItemResponse.from(item);
    }

    // 회원용 물품 상세 (LOST 및 DISPOSED는 404)
    public ItemResponse getItem(Long id) {
        Item item = itemMapper.findById(id);

        if (item == null || item.getStatus().isHiddenFromMember()) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        return ItemResponse.from(item);
    }

    // 회원용 물품 목록 (LOST, DISPOSED 제외)
    public List<ItemResponse> getItems(String keyword, String categoryName, ItemStatus status) {
        return searchItems(keyword, categoryName, status, true);
    }

    // 관리자용 물품 목록 (LOST, DISPOSED 포함 전체 상태)
    public List<ItemResponse> getItemsForAdmin(String keyword, String categoryName, ItemStatus status) {
        return searchItems(keyword, categoryName, status, false);
    }

    // 관리자용 물품 상세
    public ItemResponse getItemForAdmin(Long id) {
        Item item = itemMapper.findById(id);

        if (item == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        return ItemResponse.from(item);
    }

    // 물품 정보 수정
    @Transactional
    public ItemResponse update(Long id, UpdateItemRequest request) {
        int result = itemMapper.updateInfo(
                id,
                request.getName(),
                request.getCategoryName(),
                request.getDescription()
        );

        if (result == 0) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        // 수정된 값을 DB에서 다시 읽어 응답
        return ItemResponse.from(itemMapper.findById(id));
    }

    // blankToNull 메서드 이용 : 공백뿐인 검색어 & 분류명은 -> 조건 없음(null)으로 바꿔 조회
    private List<ItemResponse> searchItems(String keyword, String categoryName, ItemStatus status, boolean visibleOnly) {
        return itemMapper.findItems(blankToNull(keyword), blankToNull(categoryName), status, visibleOnly)
                .stream()
                .map(ItemResponse::from)
                .toList();
    }

    // blankToNull 메서드
    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

}
