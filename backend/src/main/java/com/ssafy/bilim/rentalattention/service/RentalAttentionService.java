package com.ssafy.bilim.rentalattention.service;

import com.ssafy.bilim.rentalattention.mapper.RentalAttentionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class RentalAttentionService {
    private final RentalAttentionMapper mapper;

    // UTC 기준시각을 MySQL DATETIME(6) 정밀도로 맞춰 같은 회차의 결과만 교체한다.
    @Transactional
    public int replaceSnapshot(LocalDateTime snapshotAt, int dueSoonHours) {
        if (snapshotAt == null || dueSoonHours <= 0) {
            throw new IllegalArgumentException("집계 기준시각과 양수인 임박 기간이 필요합니다.");
        }
        LocalDateTime at = snapshotAt.truncatedTo(ChronoUnit.MICROS);
        LocalDateTime until = at.plusHours(dueSoonHours);
        mapper.deleteBySnapshotAt(at);
        return mapper.insertSnapshots(at, until);
    }
}
