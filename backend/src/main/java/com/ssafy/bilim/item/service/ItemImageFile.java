package com.ssafy.bilim.item.service;

import com.ssafy.bilim.item.domain.ItemImageType;
import java.awt.image.BufferedImage;

// 검사를 통과한 사진 파일
// type: 파일 내용으로 확인한 형식, preview: 검사하면서 줄여 펼친 그림 (AI 분석에 사용)
public record ItemImageFile(byte[] bytes, ItemImageType type, BufferedImage preview) {}
