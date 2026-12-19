package com.ssafy.bilim.item.mapper;

import com.ssafy.bilim.item.domain.ItemImage;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ItemImageMapper {

    // 여러 물품의 사진을 한 번에 조회 (물품 순, 자리 순). itemIds가 비어 있으면 호출하지 않음
    List<ItemImage> findByItemIds(@Param("itemIds") List<Long> itemIds);

    // 다른 물품의 사진 id를 섞어 보낸 요청을 거르기 위해 물품 id도 함께 확인
    ItemImage findByIdAndItemId(@Param("id") Long id, @Param("itemId") Long itemId);

    ItemImage findByStorageKey(@Param("storageKey") String storageKey);

    int insert(ItemImage image);

    // 사진 교체: 자리(position)는 그대로 두고 파일 정보만 바꿈
    int updateFile(@Param("id") Long id,
                   @Param("storageKey") String storageKey,
                   @Param("mimeType") String mimeType,
                   @Param("byteSize") long byteSize);

    int delete(@Param("id") Long id);
}
