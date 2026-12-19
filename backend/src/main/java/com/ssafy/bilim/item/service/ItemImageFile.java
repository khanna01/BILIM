package com.ssafy.bilim.item.service;

import com.ssafy.bilim.item.domain.ItemImageType;

// 검사를 마치고 새로 만든, 저장할 사진 파일 (원본의 촬영 정보는 들어 있지 않음)
public record ItemImageFile(byte[] bytes, ItemImageType type) {}
