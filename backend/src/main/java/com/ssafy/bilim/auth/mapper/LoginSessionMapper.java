package com.ssafy.bilim.auth.mapper;

import com.ssafy.bilim.auth.domain.LoginSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LoginSessionMapper {

    // DB에 로그인 세션 저장
    int insert(LoginSession loginSession);

    // DB에서 세션 정보 가져오기
    LoginSession findByIdAndMemberId(@Param("sessionId") Long sessionId, @Param("memberId") Long memberId);

    // 해시 토큰으로 회원 id, 세션 id 조회
    LoginSession findByTokenHash(@Param("tokenHash") byte[] tokenHash);

    // 최신 세션 잠금 조회
    LoginSession findByIdAndMemberIdForUpdate(@Param("id") Long sessionId, @Param("memberId") Long memberId);

    // refresh token 해시 변경
    int updateTokenHash(@Param("tokenHash") byte[]  tokenHash, @Param("newTokenHash") byte[] newTokenHash);

    int revokeSession(@Param("memberId") Long memberId, @Param("sessionId") Long sessionId);

    int revokeAllSessions(@Param("memberId") Long memberId);
}
