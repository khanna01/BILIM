package com.ssafy.bilim.admin.mapper;

import com.ssafy.bilim.admin.dto.ItemStatusCount;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ItemCountMapper {
    // 물품이 하나도 없는 상태는 결과에 나오지 않는다.
    List<ItemStatusCount> countByStatus();
}
