package com.ssafy.bilim.item.mapper;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ItemStatusHistoryResponse;
import com.ssafy.bilim.item.dto.ItemSearch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ItemMapper {
    boolean existsByManagementCode(@Param("managementCode") String managementCode);

    int insert(Item item);

    // 상태 이력 1줄 기록 (등록 시 fromStatus는 null, 대여와 관련 없는 변경이면 rentalId는 null)
    int insertStatusHistory(@Param("itemId") Long itemId,
                            @Param("fromStatus") ItemStatus fromStatus,
                            @Param("toStatus") ItemStatus toStatus,
                            @Param("reason") String reason,
                            @Param("actorId") Long actorId,
                            @Param("rentalId") Long rentalId);

    List<ItemStatusHistoryResponse> findStatusHistory(@Param("itemId") Long itemId,
                                                      @Param("page") PageQuery page);

    long countStatusHistory(@Param("itemId") Long itemId);

    // 번역은 JdbcTemplate으로도 저장하므로 같은 트랜잭션 안에서도 새로 조회한다.
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    @Select("""
            SELECT items.*, t.name AS translated_name, t.description AS translated_description,
                   COALESCE(t.manual, FALSE) AS manual
            FROM items LEFT JOIN item_translations t ON t.item_id = items.id AND t.locale = #{locale}
                AND t.source_version = items.source_version AND t.state = 'READY'
            WHERE items.id = #{id}
            """)
    Item localized(@Param("id") Long id, @Param("locale") String locale);

    Item findById(@Param("id") Long id);

    List<Item> findItems(@Param("search") ItemSearch search, @Param("page") PageQuery page);

    // 페이지와 관계없이 조건에 맞는 전체 건수
    long countItems(@Param("search") ItemSearch search);

    int updateInfo(@Param("id") Long id,
                   @Param("name") String name,
                   @Param("categoryName") String categoryName,
                   @Param("description") String description);

    // 오픈 시각 변경 (null이면 즉시 대여)
    int updateAvailableFrom(@Param("id") Long id, @Param("availableFrom") LocalDateTime availableFrom);

    // 물품 단건 조회 + lock
    Item findByIdForUpdate(@Param("id") Long id);

    // Active Rental(미종료 대여) 또는 Waiting Queue(대기 요청)이 있으면 true
    boolean existsActiveRentalOrWaitingQueue(@Param("itemId") Long itemId);

    // 미종료 대여의 id 조회 + lock (없으면 null)
    Long findActiveRentalIdForUpdate(@Param("itemId") Long itemId);

    // 상태 변경 - 현재 상태가 fromStatus인지를 확인해서 (그 사이에 변동이 없는지) toStatus로 변경
    int updateStatus(@Param("id") Long id,
                     @Param("fromStatus") ItemStatus fromStatus,
                     @Param("toStatus") ItemStatus toStatus);
}
