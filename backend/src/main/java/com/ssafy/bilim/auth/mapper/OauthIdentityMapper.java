package com.ssafy.bilim.auth.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// 회원과 소셜 계정의 연결. provider는 schema.sql의 KAKAO / GITHUB / GOOGLE 중 하나
@Mapper
public interface OauthIdentityMapper {

    // 연결된 회원 ID. 없으면 null
    Long findMemberId(@Param("provider") String provider, @Param("subject") String subject);

    int insert(@Param("memberId") Long memberId,
               @Param("provider") String provider,
               @Param("subject") String subject);
}
