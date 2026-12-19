package com.ssafy.bilim.item.service;

import com.ssafy.bilim.item.domain.ItemImageType;

// 검사를 통과한 사진 파일 (type은 파일 내용으로 확인한 형식)
public record ItemImageFile(byte[] bytes, ItemImageType type) {}
