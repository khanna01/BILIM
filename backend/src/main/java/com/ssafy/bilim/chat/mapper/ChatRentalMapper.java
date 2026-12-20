package com.ssafy.bilim.chat.mapper;

import com.ssafy.bilim.chat.dto.ChatRental;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatRentalMapper {

    // 이 회원이 아직 반납을 끝내지 않은 대여. 기한이 이른 것부터 전부
    // memberId에는 로그인 정보의 회원 ID만 넣음. 요청 본문의 값을 넣으면 남의 기록이 나감
    List<ChatRental.Row> findUnreturned(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);
}
