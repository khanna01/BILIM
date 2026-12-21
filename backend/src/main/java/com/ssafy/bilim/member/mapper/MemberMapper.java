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

    // 내 정보 화면에 보여 줄 회원 정보 (비밀번호 해시 제외)
    Member findProfileById(@Param("id") Long id);

    // 구글로 가입하고 비밀번호를 만들지 않은 회원은 false
    boolean hasPassword(@Param("id") Long id);

    // 본인 확인용 비밀번호 해시 잠금 조회. 소셜 전용 계정과 탈퇴 회원은 null
    String findPasswordHashByIdForUpdate(@Param("id") Long id);

    int updateName(@Param("id") Long id, @Param("name") String name);

    // profileImageKey가 null이면 사진을 지움
    int updateProfileImageKey(@Param("id") Long id, @Param("profileImageKey") String profileImageKey);

    boolean existsByProfileImageKey(@Param("profileImageKey") String profileImageKey);

    int updatePasswordHash(@Param("id") Long id, @Param("passwordHash") String passwordHash);
}
