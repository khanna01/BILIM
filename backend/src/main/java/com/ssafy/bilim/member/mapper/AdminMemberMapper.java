package com.ssafy.bilim.member.mapper;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.member.dto.AdminMemberResponse;
import com.ssafy.bilim.member.dto.AdminMemberSearch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AdminMemberMapper {
    List<AdminMemberResponse> findMembers(@Param("search") AdminMemberSearch search,
                                          @Param("now") LocalDateTime now,
                                          @Param("page") PageQuery page);

    long countMembers(@Param("search") AdminMemberSearch search);

    AdminMemberResponse findMember(@Param("id") Long id, @Param("now") LocalDateTime now);
}
