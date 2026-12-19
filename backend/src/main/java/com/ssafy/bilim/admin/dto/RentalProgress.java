package com.ssafy.bilim.admin.dto;

// 관리자 대여 목록의 진행 구분. 요청에서 생략하면 전체를 조회한다.
public enum RentalProgress {
    UNRETURNED, // 미반납 (반납 대기·연체 포함)
    RETURNED // 반납 완료
}
