package com.ssafy.bilim.auth.mapper;

import com.ssafy.bilim.auth.domain.LoginSession;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LoginSessionMapper {

    // DB에 로그인 세션 저장
    int insert(LoginSession loginSession);
}
