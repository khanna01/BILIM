package com.ssafy.bilim.member.controller;

import com.ssafy.bilim.auth.dto.GoogleCredentialRequest;
import com.ssafy.bilim.auth.service.GoogleTokenVerifier;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.member.dto.ChangePasswordRequest;
import com.ssafy.bilim.member.dto.MyInfoResponse;
import com.ssafy.bilim.member.dto.UpdateMyInfoRequest;
import com.ssafy.bilim.member.dto.WithdrawRequest;
import com.ssafy.bilim.member.service.MyInfoService;
import com.ssafy.bilim.member.service.ProfileImageService;
import com.ssafy.bilim.member.service.WithdrawalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

// 대상 회원은 항상 액세스 토큰에서 가져온다. 요청으로 회원 ID를 받지 않는다.
@RestController
@RequestMapping("/api/v1/members/me")
@RequiredArgsConstructor
public class MyInfoController {

    private final MyInfoService myInfoService;
    private final ProfileImageService profileImageService;
    private final WithdrawalService withdrawalService;
    private final GoogleTokenVerifier googleTokenVerifier;

    @Operation(summary = "내 정보 조회")
    @GetMapping
    public MyInfoResponse getMyInfo(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member) {
        return myInfoService.getMyInfo(member.memberId());
    }

    @Operation(summary = "내 정보 수정", description = "이름만 수정할 수 있습니다. 이메일은 수정할 수 없습니다.")
    @PatchMapping
    public MyInfoResponse updateMyInfo(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @Valid @RequestBody UpdateMyInfoRequest request) {
        return myInfoService.updateMyInfo(member.memberId(), request);
    }

    @Operation(summary = "프로필 사진 올리기·바꾸기", description = "JPG·PNG 한 장. 크기 제한은 물품 사진과 같습니다. 이미 있으면 새 사진으로 바뀝니다.")
    @PutMapping(value = "/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MyInfoResponse saveProfileImage(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @RequestPart("file") MultipartFile file) {
        profileImageService.save(member.memberId(), file);
        return myInfoService.getMyInfo(member.memberId());
    }

    @Operation(summary = "프로필 사진 지우기", description = "사진이 없어도 성공합니다.")
    @DeleteMapping("/profile-image")
    public MyInfoResponse deleteProfileImage(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member) {
        profileImageService.delete(member.memberId());
        return myInfoService.getMyInfo(member.memberId());
    }

    @Operation(summary = "비밀번호 변경", description = "성공하면 모든 기기의 로그인이 풀립니다. 새 비밀번호로 다시 로그인합니다.")
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @Valid @RequestBody ChangePasswordRequest request) {
        myInfoService.changePassword(member.memberId(), request);
    }

    @Operation(summary = "회원 탈퇴", description = "반납이 끝나지 않은 대여가 있으면 탈퇴할 수 없습니다. 관리자는 탈퇴할 수 없습니다.")
    @PostMapping("/withdrawal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @Valid @RequestBody WithdrawRequest request) {
        withdrawalService.withdraw(member.memberId(), request);
    }

    @Operation(summary = "구글로 확인하고 탈퇴", description = "비밀번호가 없는 회원이 씁니다. 가입할 때 쓴 구글 계정의 ID 토큰을 보냅니다.")
    @PostMapping("/withdrawal/google")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdrawWithGoogle(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @Valid @RequestBody GoogleCredentialRequest request) {
        // 구글과 통신할 수 있는 검증은 탈퇴 트랜잭션을 시작하기 전에 끝낸다.
        String googleSubject = googleTokenVerifier.verify(request.credential()).subject();
        withdrawalService.withdrawWithGoogle(member.memberId(), googleSubject);
    }
}
