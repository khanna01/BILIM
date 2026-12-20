package com.ssafy.bilim.chat.dto;

// AI에 보내는 물품 정보는 이 네 가지뿐. 관리번호처럼 보낼 필요가 없는 값은 조회하지도 않음
public record ChatItem(Long id, String name, String categoryName, String description) {
}
