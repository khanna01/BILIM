package com.ssafy.bilim.item.service;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemImage;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ItemStatusHistoryResponse;
import com.ssafy.bilim.item.dto.ChangeItemStatusRequest;
import com.ssafy.bilim.item.dto.CreateItemRequest;
import com.ssafy.bilim.item.dto.DisposeItemRequest;
import com.ssafy.bilim.item.dto.ItemImageResponse;
import com.ssafy.bilim.item.dto.ItemResponse;
import com.ssafy.bilim.item.dto.ItemSearch;
import com.ssafy.bilim.item.dto.UpdateItemRequest;
import com.ssafy.bilim.item.mapper.ItemImageMapper;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemService {

    // 등록 이력에 남기는 서버 고정 사유
    private static final String REGISTER_REASON = "물품 등록";

    // 대여 중 분실로 반려된 반납 신청에 남기는 회원 공개 사유 (관리자가 적은 사유는 관리자용 이력에만 남김)
    private static final String LOST_PUBLIC_REASON =
            "대여 중인 물품이 분실로 처리되어 반납 신청이 반려되었습니다. 물품을 찾으면 관리자에게 알린 뒤 다시 신청해 주세요.";

    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;
    private final MemberMapper memberMapper;
    private final ReturnRequestMapper returnRequestMapper;
    private final TranslationStore translations;

    // 물품 등록 (actorId: 등록을 처리한 관리자 id)
    @Transactional
    public ItemResponse register(CreateItemRequest request, Long actorId) {

        // 1. 초기 상태 확인 (AVAILABLE / REPAIR / LOST만 허용)
        if (!request.getStatus().isInitialStatus()) {
            throw new BusinessException(ErrorCode.INVALID_ITEM_STATUS);
        }

        // 2. 관리번호 중복 확인
        if (itemMapper.existsByManagementCode(request.getManagementCode())) {
            throw new BusinessException(ErrorCode.DUPLICATE_MANAGEMENT_CODE);
        }

        // 3. 물품 객체 생성
        Item item = new Item(
                request.getName(),
                request.getCategoryName(),
                request.getDescription(),
                request.getManagementCode(),
                request.getStatus()
        );

        item.setSourceLocale(request.getSourceLocale());

        // 4. 물품 저장 (동시 등록으로 UNIQUE 발생 시에도 중복 오류로 응답)
        try {
            int result = itemMapper.insert(item);

            if (result != 1) {
                throw new IllegalStateException("물품 등록에 실패했습니다.");
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_MANAGEMENT_CODE);
        }

        // 5. 등록 이력 기록 (등록이므로 fromStatus는 null)
        int historyResult = itemMapper.insertStatusHistory(
                item.getId(),
                null,
                item.getStatus(),
                REGISTER_REASON,
                actorId,
                null
        );

        if (historyResult != 1) {
            throw new IllegalStateException("물품 이력 기록에 실패했습니다.");
        }

        translations.enqueue(item);
        // 6. 등록 결과 응답 반환 (사진은 등록 뒤 별도 API로 추가)
        return ItemResponse.from(item, List.of());
    }

    // 회원용 물품 상세 (LOST 및 DISPOSED는 404)
    public ItemResponse getItem(Long id, String locale) {
        Item item = itemMapper.localized(id, locale);

        if (item == null || item.getStatus().isHiddenFromMember()) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        return toResponse(item);
    }

    // 회원용 물품 목록 (LOST, DISPOSED 제외)
    public PageResponse<ItemResponse> getItems(String keyword, String categoryName, ItemStatus status,
                                               boolean byName, PageQuery page, String locale) {
        return searchItems(new ItemSearch(keyword, categoryName, status, true, byName, locale), page);
    }

    // 관리자용 물품 목록 (LOST, DISPOSED 포함 전체 상태)
    public PageResponse<ItemResponse> getItemsForAdmin(String keyword, String categoryName, ItemStatus status,
                                                       PageQuery page) {
        return searchItems(new ItemSearch(keyword, categoryName, status, false), page);
    }

    public PageResponse<ItemStatusHistoryResponse> getStatusHistory(Long id, PageQuery page) {
        if (itemMapper.findById(id) == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }
        return PageResponse.of(itemMapper.findStatusHistory(id, page), page, itemMapper.countStatusHistory(id));
    }

    // 관리자용 물품 상세
    public ItemResponse getItemForAdmin(Long id) {
        Item item = itemMapper.findById(id);

        if (item == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        return toResponse(item);
    }

    // 물품 정보 수정
    @Transactional
    public ItemResponse update(Long id, UpdateItemRequest request) {
        Item before = itemMapper.findByIdForUpdate(id);
        if (before == null) throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        int result = itemMapper.updateInfo(
                id,
                request.getName(),
                request.getCategoryName(),
                request.getDescription()
        );

        if (result == 0) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        Item updated = itemMapper.findById(id);
        if (updated.getSourceVersion() != before.getSourceVersion()) translations.enqueue(updated);
        return toResponse(updated);
    }

    // 물품 상태 변경 (수리·분실)
    // AVAILABLE ↔ REPAIR, AVAILABLE ↔ LOST, 대여 중 분실·되찾음은 RENTED ↔ LOST
    // 변경 사유 & 처리 유저 기록
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ItemResponse changeStatus(Long id, ChangeItemStatusRequest request, Long actorId) {

        // 1. 대여 중 전환이면 대여자부터 lock (대여·반납과 같은 순서: 회원 → 물품 → 대여 → 반납 신청)
        // 반납 신청을 반려하면 연체 여부가 달라지므로, 같은 회원의 새 대여와 순서대로 처리돼야 함
        if (request.getRentalId() != null) {
            Rental rental = returnRequestMapper.findRental(request.getRentalId());

            // 없는 대여이거나 다른 물품의 대여
            if (rental == null || !rental.getItemId().equals(id)) {
                throw new BusinessException(ErrorCode.ITEM_STATUS_NOT_CHANGEABLE);
            }

            memberMapper.findByIdForUpdate(rental.getMemberId());
        }

        // 2. 물품 행 lock 조회 (대여·반납·폐기와 같은 행을 잠가 순서대로 처리됨)
        Item item = itemMapper.findByIdForUpdate(id);

        if (item == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        // 3. 허용된 상태 전환인지 확인
        ItemStatus from = item.getStatus();
        ItemStatus to = request.getStatus();

        if (!from.canChangeTo(to)) {
            throw new BusinessException(ErrorCode.ITEM_STATUS_NOT_CHANGEABLE);
        }

        // 4. 미종료 대여 lock 조회 후 전환과 맞는지 확인
        Long activeRentalId = itemMapper.findActiveRentalIdForUpdate(id);
        checkRental(from == ItemStatus.RENTED || to == ItemStatus.RENTED, request.getRentalId(), activeRentalId);

        // 5. 상태 변경
        int result = itemMapper.updateStatus(id, from, to);

        if (result == 0) {
            throw new BusinessException(ErrorCode.ITEM_STATUS_NOT_CHANGEABLE);
        }

        // 6. 대여 중 분실이면 대기 중인 반납 신청을 반려 (대여는 미종료로 둠. 신청이 없으면 바뀌는 행도 없음)
        if (from == ItemStatus.RENTED) {
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
            returnRequestMapper.rejectPending(activeRentalId, actorId, LOST_PUBLIC_REASON, now);
        }

        // 7. 상태 변경 이력 기록
        int historyResult = itemMapper.insertStatusHistory(
                id,
                from,
                to,
                request.getReason(),
                actorId,
                activeRentalId
        );

        if (historyResult != 1) {
            throw new IllegalStateException("물품 이력 기록에 실패했습니다.");
        }

        // 8. 변경된 물품 응답
        return toResponse(itemMapper.findById(id));
    }

    // 상태 전환과 미종료 대여가 서로 맞는지 확인
    // duringRental: 대여 중 전환(RENTED ↔ LOST)인지, seenRentalId: 관리자가 화면에서 본 대여
    private void checkRental(boolean duringRental, Long seenRentalId, Long activeRentalId) {

        // 대여가 남아 있는데 AVAILABLE로 바꾸면 반납 절차를 건너뛰게 됨
        // 대여를 보지 못하고 보낸 요청(화면을 연 뒤에 대여됨)도 남의 대여를 분실로 만들지 않게 거절
        if (activeRentalId != null && (!duringRental || seenRentalId == null)) {
            throw new BusinessException(ErrorCode.ACTIVE_RENTAL_EXISTS);
        }

        // 대여 중 전환인데 대여가 없거나, 그 사이 반납되어 다른 대여로 바뀜
        if (duringRental != (activeRentalId != null) || !Objects.equals(seenRentalId, activeRentalId)) {
            throw new BusinessException(ErrorCode.ITEM_STATUS_NOT_CHANGEABLE);
        }
    }

    // 물품 폐기
    // AVAILABLE·REPAIR·LOST → DISPOSED
    // 폐기 사유 & 처리 유저 기록
    @Transactional
    public ItemResponse dispose(Long id, DisposeItemRequest request, Long actorId) {

        // 1. 물품 행 lock 조회
        Item item = itemMapper.findByIdForUpdate(id);

        if (item == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        // 2. 폐기 가능한 상태인지 확인
        if (!item.getStatus().isDisposable()) {
            throw new BusinessException(ErrorCode.ITEM_NOT_DISPOSABLE);
        }

        // 3. 미종료 대여 & WAITING 대기 요청 있나 확인
        if (itemMapper.existsActiveRentalOrWaitingQueue(id)) {
            throw new BusinessException(ErrorCode.ITEM_IN_USE);
        }

        // 4. 상태 변경
        int result = itemMapper.updateStatus(id, item.getStatus(), ItemStatus.DISPOSED);

        if (result == 0) {
            throw new BusinessException(ErrorCode.ITEM_NOT_DISPOSABLE);
        }

        // 5. 폐기 이력 기록
        int historyResult = itemMapper.insertStatusHistory(
                id,
                item.getStatus(),
                ItemStatus.DISPOSED,
                request.getReason(),
                actorId,
                null
        );

        if (historyResult != 1) {
            throw new IllegalStateException("물품 이력 기록에 실패했습니다.");
        }

        // 6. 폐기된 물품 응답
        return toResponse(itemMapper.findById(id));
    }

    // 한 페이지의 물품과, 같은 조건의 전체 건수를 함께 조회
    private PageResponse<ItemResponse> searchItems(ItemSearch search, PageQuery page) {
        return PageResponse.of(toResponses(itemMapper.findItems(search, page)), page, itemMapper.countItems(search));
    }

    private ItemResponse toResponse(Item item) {
        return toResponses(List.of(item)).getFirst();
    }

    // 물품들의 사진을 한 번에 조회해 물품별로 나눠 붙임 (물품마다 조회하면 쿼리가 물품 수만큼 늘어남)
    private List<ItemResponse> toResponses(List<Item> items) {
        if (items.isEmpty()) {
            return List.of();
        }

        List<Long> itemIds = items.stream().map(Item::getId).toList();
        Map<Long, List<ItemImageResponse>> imagesByItem = itemImageMapper.findByItemIds(itemIds).stream()
                .collect(Collectors.groupingBy(ItemImage::getItemId,
                        Collectors.mapping(ItemImageResponse::from, Collectors.toList())));

        return items.stream()
                .map(item -> ItemResponse.from(item, imagesByItem.getOrDefault(item.getId(), List.of())))
                .toList();
    }

}
