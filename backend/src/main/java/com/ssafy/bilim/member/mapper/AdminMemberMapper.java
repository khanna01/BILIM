package com.ssafy.bilim.member.mapper;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.dto.AdminMemberResponse;
import com.ssafy.bilim.member.dto.AdminMemberSearch;
import com.ssafy.bilim.member.dto.MemberStatusHistoryResponse;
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

    List<MemberStatusHistoryResponse> findStatusHistory(@Param("memberId") Long memberId);

    int updateStatus(@Param("memberId") Long memberId,
                     @Param("from") MemberStatus from,
                     @Param("to") MemberStatus to);

    int insertStatusHistory(@Param("memberId") Long memberId,
                            @Param("from") MemberStatus from,
                            @Param("to") MemberStatus to,
                            @Param("reason") String reason,
                            @Param("actorId") Long actorId,
                            @Param("now") LocalDateTime now);
}
