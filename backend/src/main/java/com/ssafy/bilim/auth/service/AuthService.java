package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.dto.LoginRequest;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;

    // 로그인 처리
    @Transactional
    public void login(LoginRequest request) {
        // 회원 정보 가져오기
        Member member = memberMapper.findByEmail(request.getEmail());
        // 회원이 존재하지 않으면
        if (member == null) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        // 탈퇴 회원이라면
        if (member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        // 비밀번호가 일치하는지 - matches로
        if (!passwordEncoder.matches(request.getPassword(), member.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

    }
}
