package com.ssafy.bilim.auth.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface PasswordResetTokenMapper {

    int insert(@Param("memberId") Long memberId,
               @Param("tokenHash") byte[] tokenHash,
               @Param("now") LocalDateTime now,
               @Param("expiresAt") LocalDateTime expiresAt);

    // since부터 발급한 토큰 수. memberId가 null이면 모든 회원을 센다.
    int countIssuedSince(@Param("memberId") Long memberId, @Param("since") LocalDateTime since);

    // 아직 쓸 수 있는 토큰의 회원 ID. 없거나 만료됐거나 이미 썼으면 null
    Long findMemberIdByUsableToken(@Param("tokenHash") byte[] tokenHash);

    // 토큰을 쓴 것으로 표시한다. 동시에 불러도 한 번만 1을 돌려준다.
    int consume(@Param("tokenHash") byte[] tokenHash);

    int invalidateAll(@Param("memberId") Long memberId);
}
