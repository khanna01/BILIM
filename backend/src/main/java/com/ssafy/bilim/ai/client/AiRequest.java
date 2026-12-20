package com.ssafy.bilim.ai.client;

// AI에 보낼 내용. 사진은 선택이라 글자만 보내는 기능에서도 그대로 쓸 수 있음
// instruction: 서버가 정한 지시문, text: 이번 요청 내용, jpegImage: 함께 볼 사진(없으면 null)
// maxOutputTokens: 답의 길이 제한(없으면 null). 토큰은 AI가 글을 세는 단위이고 요금도 이 단위로 매겨짐
public record AiRequest(String instruction, String text, byte[] jpegImage, Integer maxOutputTokens) {

    public static AiRequest ofText(String instruction, String text) {
        return new AiRequest(instruction, text, null, null);
    }

    public static AiRequest ofText(String instruction, String text, int maxOutputTokens) {
        return new AiRequest(instruction, text, null, maxOutputTokens);
    }

    public static AiRequest ofImage(String instruction, String text, byte[] jpegImage) {
        return new AiRequest(instruction, text, jpegImage, null);
    }
}
