package com.ssafy.bilim.member.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

// 회원의 사진 이름을 DB에 기록한다. 파일은 ProfileImageService가 다룬다.
// 같은 클래스 안에서 부르면 @Transactional이 적용되지 않아 나눴다.
@Component
@RequiredArgsConstructor
public class ProfileImageWriter {

    private final MemberMapper memberMapper;

    // 바꾸기 전 사진 이름을 돌려준다(없었으면 null). newKey가 null이면 사진을 지운다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String change(Long memberId, String newKey) {
        // 회원 행을 잠가 동시에 온 사진 변경이나 탈퇴와 순서를 정한다. 그래야 옛 파일이 빠짐없이 지워진다.
        Member member = memberMapper.findByIdForUpdate(memberId);
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }
        if (memberMapper.updateProfileImageKey(memberId, newKey) != 1) {
            throw new IllegalStateException("프로필 사진 정보 저장에 실패했습니다.");
        }
        return member.getProfileImageKey();
    }
}
