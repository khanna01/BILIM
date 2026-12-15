package com.ssafy.bilim.item.mapper;

import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ItemMapper {
    boolean existsByManagementCode(@Param("managementCode") String managementCode);

    int insert(Item item);

    // 상태 이력 1줄 기록 (등록 시 fromStatus는 null)
    int insertStatusHistory(@Param("itemId") Long itemId,
                            @Param("fromStatus") ItemStatus fromStatus,
                            @Param("toStatus") ItemStatus toStatus,
                            @Param("reason") String reason,
                            @Param("actorId") Long actorId);

    Item findById(@Param("id") Long id);
}
