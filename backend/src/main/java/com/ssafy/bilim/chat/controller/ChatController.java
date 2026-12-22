package com.ssafy.bilim.chat.controller;

import com.ssafy.bilim.chat.dto.ChatRequest;
import com.ssafy.bilim.chat.dto.ChatResponse;
import com.ssafy.bilim.chat.service.ChatService;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "챗봇")
@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    // 최근 다섯 질문과 카드 순서만 선택적으로 받고 서버에 대화를 저장하지 않음
    @Operation(summary = "챗봇에 질문하기")
    @PostMapping
    public ChatResponse ask(@AuthenticationPrincipal AuthenticatedMember member,
                            @Valid @RequestBody ChatRequest request) {
        return chatService.ask(member.memberId(), request.message(), request.previousQuestion(), request.previousItemIds(),
                request.history(), request.locale());
    }
}
