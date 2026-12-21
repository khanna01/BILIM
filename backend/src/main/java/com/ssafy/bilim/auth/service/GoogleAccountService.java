package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.dto.GoogleAccount;
import com.ssafy.bilim.auth.dto.LoginResponse;
import com.ssafy.bilim.auth.dto.LoginSessionResult;
import com.ssafy.bilim.auth.mapper.OauthIdentityMapper;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

// 검증된 구글 계정으로 회원을 찾거나 만들고 로그인시킨다. DB만 다룬다.
@Service
@RequiredArgsConstructor
public class GoogleAccountService {

    public static final String PROVIDER = "GOOGLE";
    private static final int NAME_MAX_LENGTH = 100;

    private final OauthIdentityMapper identityMapper;
    private final MemberMapper memberMapper;
    private final LoginSessionService loginSessionService;
    private final JwtTokenProvider jwtTokenProvider;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoginResponse login(GoogleAccount account) {
        // 1. 이메일이 아니라 구글 계정 번호로 찾는다. 이메일은 바뀔 수 있다.
        //    같은 이메일의 회원은 연결보다 먼저 조회해야 한다. 회원과 연결은 함께 커밋되므로, 같은 구글 계정의 첫 로그인이
        //    동시에 와서 방금 생긴 회원이 보였다면 뒤에 읽는 연결도 보인다. 반대로 읽으면 남의 계정으로 잘못 보고 거절한다.
        Member sameEmail = memberMapper.findByEmail(account.email());
        Long memberId = identityMapper.findMemberId(PROVIDER, account.subject());
        if (memberId == null) {
            memberId = signup(account, sameEmail);
        }

        // 2. 구글 인증에 성공해도 빌림의 회원 상태를 다시 확인한다. 이용 정지 회원은 로그인할 수 있다.
        //    회원 행을 잠가, 탈퇴와 겹쳤을 때 세션이 남지 않게 한다.
        Member member = memberMapper.findByIdForUpdate(memberId);
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.WITHDRAWN_ACCOUNT);
        }

        // 3. 비밀번호 로그인과 같은 토큰을 준다.
        LoginSessionResult session = loginSessionService.createSession(memberId);
        String accessToken = jwtTokenProvider.createAccessToken(memberId, session.sessionId());
        return new LoginResponse(accessToken, session.refreshToken());
    }

    // 비밀번호가 없는 회원과 구글 계정 연결을 함께 만든다.
    private Long signup(GoogleAccount account, Member sameEmail) {
        // 이메일이 같다는 이유로 기존 계정과 합치지 않는다. 가입할 때 이메일을 확인하지 않아 남이 만든 계정일 수 있다.
        if (sameEmail != null) {
            throw new BusinessException(sameEmail.getStatus() == MemberStatus.WITHDRAWN
                    ? ErrorCode.WITHDRAWN_ACCOUNT : ErrorCode.EMAIL_ALREADY_REGISTERED);
        }

        Member member = new Member(nameOf(account), account.email(), null);
        requireOne(memberMapper.insert(member));
        requireOne(identityMapper.insert(member.getId(), PROVIDER, account.subject()));
        return member.getId();
    }

    // 구글 이름이 없으면 이메일의 @ 앞부분을 쓴다. 「내 정보」에서 바꿀 수 있다.
    private String nameOf(GoogleAccount account) {
        String name = account.name() == null || account.name().isBlank()
                ? account.email().substring(0, account.email().indexOf('@'))
                : account.name().strip();
        // 이모지가 반으로 잘리지 않게 글자(code point) 수로 자른다.
        return name.codePointCount(0, name.length()) <= NAME_MAX_LENGTH ? name
                : name.substring(0, name.offsetByCodePoints(0, NAME_MAX_LENGTH));
    }

    private void requireOne(int affected) {
        if (affected != 1) {
            throw new IllegalStateException("구글 계정으로 가입하지 못했습니다.");
        }
    }
}
