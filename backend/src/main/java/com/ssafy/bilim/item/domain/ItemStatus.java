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

    // 관리자가 직접 바꿀 수 있는 전환: AVAILABLE ↔ REPAIR, AVAILABLE ↔ LOST, RENTED ↔ LOST(대여 중 분실·되찾음)
    // 그 밖의 RENTED는 대여·반납 API, DISPOSED는 폐기 API로만 바뀜
    public boolean canChangeTo(ItemStatus target) {
        return switch (this) {
            case AVAILABLE -> target == REPAIR || target == LOST;
            case REPAIR -> target == AVAILABLE;
            case LOST -> target == AVAILABLE || target == RENTED;
            case RENTED -> target == LOST;
            case DISPOSED -> false;
        };
    }
}
