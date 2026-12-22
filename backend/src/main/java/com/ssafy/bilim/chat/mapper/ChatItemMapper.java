package com.ssafy.bilim.chat.mapper;

import com.ssafy.bilim.chat.dto.ChatItem;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatItemMapper {

    // 지금 바로 빌릴 수 있는 물품. 최근 등록한 것부터 limit개
    List<ChatItem> findRentable(@Param("limit") int limit);

    record PublicStatus(String name, String status) {
    }

    List<PublicStatus> findOtherPublicItems(@Param("limit") int limit);

    // ids 중 지금도 빌릴 수 있는 물품 (ids가 비어 있으면 부르지 않음)
    List<ChatItem> findRentableByIds(@Param("ids") List<Long> ids);
}
