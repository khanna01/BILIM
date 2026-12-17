package com.ssafy.bilim.member.mapper;

import com.ssafy.bilim.member.domain.Member;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberMapper {
    boolean existsByEmail(@Param("email") String email);

    int insert(Member member);

    // 이메일로 회원 정보 가져오기!
    Member findByEmail(@Param("email") String email);

    // 회원 id로 회원 정보 가져오기
    Member findById(@Param("id") Long id);

    // 회원 잠금 조회
    Member findByIdForUpdate(@Param("id") Long id);
}
