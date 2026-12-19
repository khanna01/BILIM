package com.ssafy.bilim.member.mapper;

import com.ssafy.bilim.member.domain.MemberStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

// 회원 탈퇴에 필요한 검사와 변경
@Mapper
public interface WithdrawalMapper {
    // 반납 신청 대기·분실 여부와 관계없이 관리자 확인이 끝나지 않은 대여가 있는지
    boolean existsUnreturnedRental(@Param("memberId") Long memberId);

    int withdraw(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

    int insertHistory(@Param("memberId") Long memberId,
                      @Param("fromStatus") MemberStatus fromStatus,
                      @Param("reason") String reason,
                      @Param("now") LocalDateTime now);

    int invalidateResetTokens(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

    int failWaitingQueue(@Param("memberId") Long memberId,
                         @Param("resultCode") String resultCode,
                         @Param("now") LocalDateTime now);
}
