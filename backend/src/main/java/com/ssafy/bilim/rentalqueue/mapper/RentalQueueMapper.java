package com.ssafy.bilim.rentalqueue.mapper;

import com.ssafy.bilim.rentalqueue.domain.RentalQueueEntry;
import com.ssafy.bilim.rentalqueue.dto.RentalQueueResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalQueueMapper {
    int insert(@Param("itemId") Long itemId, @Param("memberId") Long memberId,
               @Param("rentalDays") Integer rentalDays, @Param("requestedAt") LocalDateTime requestedAt);

    boolean existsWaiting(@Param("itemId") Long itemId, @Param("memberId") Long memberId);

    // 이 물품에 대한 회원의 가장 최근 접수
    RentalQueueResponse findLatest(@Param("itemId") Long itemId, @Param("memberId") Long memberId);

    // 상태와 관계없이 접수가 한 번이라도 있었는지
    boolean existsByItemId(@Param("itemId") Long itemId);

    // 대기열로 빌려 아직 반납이 끝나지 않은 대여가 있는지 (시각 오픈 물품 1인 1개)
    boolean existsUnreturnedQueuedRental(@Param("memberId") Long memberId);

    List<Long> findWaitingItemIds();

    RentalQueueEntry findFirstWaiting(@Param("itemId") Long itemId);

    List<Long> findWaitingIds(@Param("itemId") Long itemId);

    int succeed(@Param("id") Long id, @Param("rentalId") Long rentalId,
                @Param("resultCode") String resultCode, @Param("now") LocalDateTime now);

    int fail(@Param("ids") List<Long> ids, @Param("resultCode") String resultCode, @Param("now") LocalDateTime now);
}
