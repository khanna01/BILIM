package com.ssafy.bilim.admin.service;

import com.ssafy.bilim.admin.dto.RentalAttentionPage;
import com.ssafy.bilim.admin.dto.RentalAttentionSummary;
import com.ssafy.bilim.admin.mapper.AdminRentalAttentionMapper;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.rentalattention.domain.AttentionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AdminRentalAttentionQueryService {
    private final AdminRentalAttentionMapper mapper;

    public RentalAttentionSummary summary() {
        var latest = mapper.latestSummary();
        return latest == null ? new RentalAttentionSummary(null, null, 0, 0) : latest;
    }

    public RentalAttentionPage list(AttentionType type, PageQuery page) {
        var summary = summary();
        long total = switch (type) {
            case OVERDUE -> summary.overdueCount();
            case DUE_SOON -> summary.dueSoonCount();
            case null -> summary.overdueCount() + summary.dueSoonCount();
        };
        var at = summary.snapshotAt();
        return new RentalAttentionPage(at,
                page.offset() >= total ? List.of() : mapper.findItems(at, type, page),
                page.page(), page.size(), total);
    }
}
