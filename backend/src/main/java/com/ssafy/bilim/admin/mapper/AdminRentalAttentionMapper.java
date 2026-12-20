package com.ssafy.bilim.admin.mapper;

import com.ssafy.bilim.admin.dto.RentalAttentionItem;
import com.ssafy.bilim.admin.dto.RentalAttentionSummary;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.rentalattention.domain.AttentionType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AdminRentalAttentionMapper {
    RentalAttentionSummary latestSummary();

    List<RentalAttentionItem> findItems(@Param("snapshotAt") LocalDateTime snapshotAt,
                                       @Param("type") AttentionType type,
                                       @Param("page") PageQuery page);
}
