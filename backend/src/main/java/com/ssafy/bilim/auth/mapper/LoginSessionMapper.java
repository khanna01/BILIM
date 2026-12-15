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
}
