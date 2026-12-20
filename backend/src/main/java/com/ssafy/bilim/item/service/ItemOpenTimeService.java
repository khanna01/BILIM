package com.ssafy.bilim.item.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.dto.ItemResponse;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.rentalqueue.mapper.RentalQueueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

// 시각 오픈 물품의 오픈 시각 관리 (관리자)
@Service
@RequiredArgsConstructor
public class ItemOpenTimeService {

    private final ItemMapper itemMapper;
    private final RentalQueueMapper rentalQueueMapper;
    private final ItemService itemService;

    // availableFrom이 null이면 오픈 시각을 지워 일반(즉시 대여) 물품으로 되돌린다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ItemResponse change(Long itemId, OffsetDateTime availableFrom) {
        // 대기열 접수도 물품 행을 잠그므로, 확인과 변경 사이에 새 접수가 끼어들지 못한다.
        if (itemMapper.findByIdForUpdate(itemId) == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }
        if (rentalQueueMapper.existsByItemId(itemId)) {
            throw new BusinessException(ErrorCode.OPEN_TIME_LOCKED);
        }

        itemMapper.updateAvailableFrom(itemId, availableFrom == null ? null
                : availableFrom.withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime());
        return itemService.getItemForAdmin(itemId);
    }
}
