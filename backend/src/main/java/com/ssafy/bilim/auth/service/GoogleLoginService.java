package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.dto.GoogleAccount;
import com.ssafy.bilim.auth.dto.GoogleClientIdResponse;
import com.ssafy.bilim.auth.dto.LoginResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

// 구글 로그인: 토큰을 확인한 뒤(구글과 통신할 수 있음) DB 작업을 시작한다.
@Service
@RequiredArgsConstructor
public class GoogleLoginService {

    private final GoogleTokenVerifier tokenVerifier;
    private final GoogleAccountService accountService;

    public GoogleClientIdResponse getClientId() {
        return new GoogleClientIdResponse(tokenVerifier.getClientId());
    }

    public LoginResponse login(String credential) {
        GoogleAccount account = tokenVerifier.verify(credential);
        try {
            return accountService.login(account);
        } catch (DuplicateKeyException e) {
            // 같은 구글 계정의 첫 로그인이 동시에 와서 다른 요청이 먼저 가입했다. 다시 하면 그 회원을 찾는다.
            return accountService.login(account);
        }
    }
}
