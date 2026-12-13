package com.ssafy.bilim.member.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.dto.SignupRequest;
import com.ssafy.bilim.member.dto.SignupResponse;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    // 객체 주입
    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;

    // 회원가입
    @Transactional
    public SignupResponse signup(SignupRequest request) {
        // 1. 이메일 중복 확인
        if (memberMapper.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        // 2. 비밀번호 해시 생성
        String passwordHash = passwordEncoder.encode(request.getPassword());

        // 3. 회원 객체 생성
        Member member = new Member(request.getName(), request.getEmail(), passwordHash);

        // 4. 멤버 DB에 저장
        try {
            int result = memberMapper.insert(member);

            if (result != 1) {
                throw new IllegalStateException("회원가입에 실패했습니다.");
            }

        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        // 5. 회원가입 처리 응답 반환
        return new SignupResponse(member.getId(), member.getName(), member.getEmail());
    }
}
