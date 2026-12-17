package com.ssafy.bilim.item.domain;

public enum ItemStatus {
    AVAILABLE, // 대여 가능
    RENTED, // 대여중
    REPAIR, // 수리중
    LOST, // 분실
    DISPOSED; // 폐기

    // enum 값은 프로그램 안에 하나씩만 존재하므로 equals 대신 == 로 비교해도 안전

    public boolean isInitialStatus() {
        return this == AVAILABLE || this == REPAIR || this == LOST;
    }

    public boolean isHiddenFromMember() {
        return this == LOST || this == DISPOSED;
    }

    public boolean isDisposable() {
        return this == AVAILABLE || this == REPAIR || this == LOST;
    }
}
