package com.ssafy.bilim.rentalattention.mapper;

import com.ssafy.bilim.rentalattention.domain.RentalAttentionSnapshot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalAttentionMapper {
    int deleteBySnapshotAt(@Param("snapshotAt") LocalDateTime snapshotAt);

    int insertSnapshots(@Param("snapshotAt") LocalDateTime snapshotAt,
                        @Param("dueSoonUntil") LocalDateTime dueSoonUntil);

    List<RentalAttentionSnapshot> findBySnapshotAt(@Param("snapshotAt") LocalDateTime snapshotAt);
}
