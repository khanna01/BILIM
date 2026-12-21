package com.ssafy.bilim.member.controller;

import com.ssafy.bilim.member.service.ProfileImageService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

// 프로필 사진 파일 조회. <img src>는 로그인 토큰을 보낼 수 없어 로그인 없이 열린다(SecurityConfig).
@RestController
@RequestMapping("/api/v1/profile-images")
@RequiredArgsConstructor
public class ProfileImageController {

    private final ProfileImageService profileImageService;

    @Operation(summary = "프로필 사진 파일 조회")
    @GetMapping("/{storageKey}")
    public ResponseEntity<Resource> getImage(@PathVariable String storageKey) {
        Resource image = profileImageService.load(storageKey);
        // 파일 이름의 확장자(jpg·png)는 서버가 내용을 확인하고 붙인 것이다.
        MediaType type = MediaTypeFactory.getMediaType(image).orElseThrow();

        // private: 본인 브라우저에만 보관한다. 중간의 Cloudflare가 보관하면 지운 사진이 계속 열릴 수 있다.
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                .body(image);
    }
}
