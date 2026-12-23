package com.ssafy.bilim.item;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.item.controller.AdminItemController;
import com.ssafy.bilim.item.controller.ItemController;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ItemStatusHistoryResponse;
import com.ssafy.bilim.item.dto.ItemSearch;
import com.ssafy.bilim.item.mapper.ItemImageMapper;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.item.service.ItemService;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

// DB 없이 가짜 Mapper로 물품 API(회원·관리자)의 응답과 오류 코드를 확인
// 보안 필터 없이 컨트롤러만 띄우므로 권한 검사(/api/v1/admin/** → ADMIN)는 AccessControlTest 몫
class ItemErrorTest {

    // 가짜 Mapper가 받은 이력 기록 호출
    private record History(Long itemId, ItemStatus fromStatus, ItemStatus toStatus, String reason, Long actorId,
                           Long rentalId) {}

    private final List<Item> savedItems = new ArrayList<>();
    private final List<History> histories = new ArrayList<>();

    // 가짜 Mapper가 받은 목록 검색 조건
    private record Search(ItemSearch condition, PageQuery page) {}

    private final List<Search> searches = new ArrayList<>();

    // 가짜 Mapper가 받은 상태 변경 호출
    private record StatusChange(Long id, ItemStatus fromStatus, ItemStatus toStatus) {}

    private final List<StatusChange> statusChanges = new ArrayList<>();

    // 가짜 Mapper가 수정한 물품 (id → 수정 후 물품)
    private final Map<Long, Item> updatedItems = new HashMap<>();

    private final ItemMapper mapper = new ItemMapper() {
        public boolean existsByManagementCode(String managementCode) {
            return managementCode.equals("USED-01");
        }

        public int insert(Item item) {
            // 사전 조회는 통과했지만 동시에 먼저 저장된 경우
            if (item.getManagementCode().equals("RACE-01")) {
                throw new DuplicateKeyException("Duplicate entry for key 'items.uq_management_code'");
            }
            if (item.getManagementCode().equals("FAIL-01")) {
                return 0;
            }
            Long id = item.getManagementCode().equals("NOHIST-01") ? 8L : 7L;
            ReflectionTestUtils.setField(item, "id", id);
            savedItems.add(item);
            return 1;
        }

        public List<ItemStatusHistoryResponse> findStatusHistory(Long itemId, PageQuery page) {
            return List.of();
        }

        public long countStatusHistory(Long itemId) {
            return 0;
        }

        public int insertStatusHistory(Long itemId, ItemStatus fromStatus, ItemStatus toStatus,
                                       String reason, Long actorId, Long rentalId) {
            if (itemId == 8L) {
                return 0;
            }
            histories.add(new History(itemId, fromStatus, toStatus, reason, actorId, rentalId));
            return 1;
        }

        // id 1~3은 상태별 저장된 물품, 그 외는 없는 물품
        public Item localized(Long id, String locale) { return findById(id); }

        public Item findById(Long id) {
            if (updatedItems.containsKey(id)) {
                return updatedItems.get(id);
            }
            ItemStatus status = switch (id.intValue()) {
                case 1 -> ItemStatus.RENTED;
                case 2 -> ItemStatus.LOST;
                case 3 -> ItemStatus.DISPOSED;
                default -> null;
            };
            if (status == null) {
                return null;
            }
            Item item = new Item("전동드릴", null, "18V 충전식", "DR-0" + id, status);
            ReflectionTestUtils.setField(item, "id", id);
            return item;
        }

        // 받은 검색 조건을 기록하고 id 1번 물품 하나를 돌려줌
        public List<Item> findItems(ItemSearch search, PageQuery page) {
            searches.add(new Search(search, page));
            return List.of(findById(1L));
        }

        public long countItems(ItemSearch search) {
            return 57;
        }

        // 폐기·상태 변경용 물품: 10 AVAILABLE, 11 REPAIR, 12 LOST, 13 RENTED, 14 DISPOSED,
        // 15 LOST(대여 중 분실 — 미종료 대여 있음), 16 AVAILABLE(WAITING 대기열 있음), 17 AVAILABLE(그 사이 상태가 바뀜)
        public Item findByIdForUpdate(Long id) {
            ItemStatus status = switch (id.intValue()) {
                case 10, 16, 17 -> ItemStatus.AVAILABLE;
                case 11 -> ItemStatus.REPAIR;
                case 12, 15 -> ItemStatus.LOST;
                case 13 -> ItemStatus.RENTED;
                case 14 -> ItemStatus.DISPOSED;
                default -> null;
            };
            if (status == null) {
                return findById(id);
            }
            Item item = new Item("전동드릴", null, "18V 충전식", "DR-" + id, status);
            ReflectionTestUtils.setField(item, "id", id);
            return item;
        }

        public boolean existsActiveRentalOrWaitingQueue(Long itemId) {
            return itemId == 15L || itemId == 16L;
        }

        // 미종료 대여: 13 RENTED → 대여 130, 15 LOST(대여 중 분실) → 대여 150
        public Long findActiveRentalIdForUpdate(Long itemId) {
            return itemId == 13L || itemId == 15L ? itemId * 10 : null;
        }

        public int updateStatus(Long id, ItemStatus fromStatus, ItemStatus toStatus) {
            if (id == 17L) {
                return 0;
            }
            statusChanges.add(new StatusChange(id, fromStatus, toStatus));
            // 바뀐 상태로 다시 읽히도록 저장
            Item before = findByIdForUpdate(id);
            Item after = new Item(before.getName(), before.getCategoryName(), before.getDescription(),
                    before.getManagementCode(), toStatus);
            ReflectionTestUtils.setField(after, "id", id);
            updatedItems.put(id, after);
            return 1;
        }

        public int updateAvailableFrom(Long id, java.time.LocalDateTime availableFrom) {
            throw new UnsupportedOperationException();
        }

        // id 1~3만 수정 성공(1행), 그 외는 없는 물품(0행). 관리번호·상태는 원래 값 유지
        public int updateInfo(Long id, String name, String categoryName, String description) {
            Item before = findById(id);
            if (before == null) {
                return 0;
            }
            Item after = new Item(name, categoryName, description, before.getManagementCode(), before.getStatus());
            ReflectionTestUtils.setField(after, "id", id);
            updatedItems.put(id, after);
            return 1;
        }
    };

    // 로그인한 관리자 (처리자 id가 상수 1이 아니라 로그인 회원 id로 넘어가는지 보려고 5로 둠)
    private static final Long ADMIN_ID = 5L;

    private final MemberMapper members = Mockito.mock(MemberMapper.class);
    private final ReturnRequestMapper returnRequests = Mockito.mock(ReturnRequestMapper.class);

    // 사진 조회는 ItemImageIntegrationTest에서 확인하므로 여기서는 항상 빈 목록
    private final ItemService service =
            new ItemService(mapper, Mockito.mock(ItemImageMapper.class), members, returnRequests,
                    Mockito.mock(com.ssafy.bilim.item.service.TranslationStore.class));

    // @AuthenticationPrincipal이 SecurityContext의 로그인 회원을 꺼내도록 resolver 등록
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ItemController(service), new AdminItemController(service))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @BeforeEach
    void loginAsAdmin() {
        AuthenticatedMember admin = new AuthenticatedMember(ADMIN_ID, 1L, MemberRole.ADMIN);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                admin, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    private ResultActions register(String body) throws Exception {
        return mvc.perform(post("/api/v1/admin/items").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String request(String name, String managementCode, String status) {
        return """
                {"name":"%s","categoryName":"공구","description":"18V 충전식","managementCode":"%s","status":"%s"}
                """.formatted(name, managementCode, status);
    }

    @Test
    void successfulRegisterReturns201WithNormalizedCodeAndHistory() throws Exception {
        String body = """
                {"name":"전동드릴","categoryName":"   ","description":"18V 충전식","managementCode":" dr-01 ","status":"REPAIR"}
                """;
        register(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.name").value("전동드릴"))
                .andExpect(jsonPath("$.categoryName").value(nullValue()))
                .andExpect(jsonPath("$.description").value("18V 충전식"))
                .andExpect(jsonPath("$.managementCode").value("DR-01"))
                .andExpect(jsonPath("$.status").value("REPAIR"));

        assertEquals(List.of(new History(7L, null, ItemStatus.REPAIR, "물품 등록", ADMIN_ID, null)), histories);
    }

    @Test
    void acceptsNameAndManagementCodeAtLimits() throws Exception {
        String name = "가".repeat(200);
        String code = "A".repeat(64);
        register(request(name, code, "AVAILABLE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.managementCode").value(code));
    }

    @Test
    void rejectsNameAndManagementCodeOverLimits() throws Exception {
        register(request("가".repeat(201), "DR-01", "AVAILABLE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("물품 이름은 200자 이하로 입력해주세요."));
        register(request("전동드릴", "A".repeat(65), "AVAILABLE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("관리번호는 64자 이하로 입력해주세요."));
    }

    @Test
    void rejectsNonAsciiOrSpacedManagementCode() throws Exception {
        for (String code : new String[]{"관리-01", "DR 01"}) {
            register(request("전동드릴", code, "AVAILABLE"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("관리번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다."));
        }
    }

    @Test
    void invalidInputReturns400() throws Exception {
        String missingStatus = """
                {"name":"전동드릴","managementCode":"DR-01"}
                """;
        for (String body : new String[]{"", "{", "{}", missingStatus,
                request(" ", "DR-01", "AVAILABLE"), request("전동드릴", " ", "AVAILABLE"),
                request("전동드릴", "DR-01", "BROKEN")}) {
            register(body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
        assertTrue(savedItems.isEmpty());
    }

    @Test
    void nonInitialStatusReturns400() throws Exception {
        for (String status : new String[]{"RENTED", "DISPOSED"}) {
            register(request("전동드릴", "DR-01", status))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_ITEM_STATUS"))
                    .andExpect(jsonPath("$.message").value("등록할 수 없는 물품 상태입니다."));
        }
        assertTrue(savedItems.isEmpty());
    }

    @Test
    void bothDuplicatePathsReturn409() throws Exception {
        for (String code : new String[]{" used-01 ", "RACE-01"}) {
            register(request("전동드릴", code, "AVAILABLE"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_MANAGEMENT_CODE"))
                    .andExpect(jsonPath("$.message").value("이미 등록된 관리번호입니다."));
        }
        assertTrue(histories.isEmpty());
    }

    @Test
    void visibleItemDetailReturns200() throws Exception {
        mvc.perform(get("/api/v1/items/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("전동드릴"))
                .andExpect(jsonPath("$.categoryName").value(nullValue()))
                .andExpect(jsonPath("$.managementCode").value("DR-01"))
                .andExpect(jsonPath("$.status").value("RENTED"));
    }

    @Test
    void hiddenOrMissingItemDetailReturns404() throws Exception {
        // 2: LOST, 3: DISPOSED, 99: 없는 물품 — 회원에게는 모두 같은 404
        for (String id : new String[]{"2", "3", "99"}) {
            mvc.perform(get("/api/v1/items/" + id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"))
                    .andExpect(jsonPath("$.message").value("물품을 찾을 수 없습니다."));
        }
    }

    @Test
    void failedInsertOrHistoryReturns500() throws Exception {
        for (String code : new String[]{"FAIL-01", "NOHIST-01"}) {
            register(request("전동드릴", code, "AVAILABLE"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
        }
        assertTrue(histories.isEmpty());
    }
    @Test
    void oldRegisterPathIsNoLongerAvailable() throws Exception {
        // 등록은 /api/v1/admin/items로 이동 — 회원 경로에는 GET만 남음
        mvc.perform(post("/api/v1/items").contentType(MediaType.APPLICATION_JSON)
                        .content(request("전동드릴", "DR-01", "AVAILABLE")))
                .andExpect(status().isMethodNotAllowed());
        assertTrue(savedItems.isEmpty());
    }

    @Test
    void memberListUsesVisibleOnlyAndBlankConditionsBecomeNull() throws Exception {
        mvc.perform(get("/api/v1/items").param("keyword", "   ").param("categoryName", " 공구 ")
                        .param("status", "RENTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(1))
                .andExpect(jsonPath("$.items[0].status").value("RENTED"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.total").value(57));

        assertEquals(List.of(new Search(new ItemSearch(null, "공구", ItemStatus.RENTED, true),
                new PageQuery(1, 20))), searches);
    }

    @Test
    void adminListShowsAllStatusesWithoutConditions() throws Exception {
        mvc.perform(get("/api/v1/admin/items").param("page", "3").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(1))
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.total").value(57));

        assertEquals(List.of(new Search(new ItemSearch(null, null, null, false), new PageQuery(3, 10))), searches);
    }

    @Test
    void unknownStatusFilterReturns400() throws Exception {
        for (String path : new String[]{"/api/v1/items", "/api/v1/admin/items"}) {
            mvc.perform(get(path).param("status", "BROKEN"))
                    .andExpect(status().isBadRequest());
        }
        assertTrue(searches.isEmpty());
    }

    @Test
    void invalidPageReturns400() throws Exception {
        for (String path : new String[]{"/api/v1/items", "/api/v1/admin/items"}) {
            for (String query : new String[]{"page=0", "page=abc", "size=0", "size=101"}) {
                mvc.perform(get(path + "?" + query))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
            }
        }
        assertTrue(searches.isEmpty());
    }

    @Test
    void adminDetailShowsHiddenStatusesButMissingIs404() throws Exception {
        // 2: LOST, 3: DISPOSED — 회원에게는 404였지만 관리자에게는 보임
        mvc.perform(get("/api/v1/admin/items/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"));
        mvc.perform(get("/api/v1/admin/items/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISPOSED"));
        mvc.perform(get("/api/v1/admin/items/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
    }
    private ResultActions update(String id, String body) throws Exception {
        return mvc.perform(put("/api/v1/admin/items/" + id).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void updateChangesOnlyNameCategoryAndDescription() throws Exception {
        // 관리번호·상태를 같이 보내도 무시되고, 공백 분류명은 미분류(null)
        String body = """
                {"name":"충전 드릴","categoryName":"  ","description":"배터리 2개","managementCode":"HACK-99","status":"AVAILABLE"}
                """;
        update("2", body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.name").value("충전 드릴"))
                .andExpect(jsonPath("$.categoryName").value(nullValue()))
                .andExpect(jsonPath("$.description").value("배터리 2개"))
                .andExpect(jsonPath("$.managementCode").value("DR-02"))
                .andExpect(jsonPath("$.status").value("LOST"));
    }

    @Test
    void updateWithInvalidInputReturns400() throws Exception {
        for (String body : new String[]{"", "{}", "{\"name\":\" \"}",
                "{\"name\":\"%s\"}".formatted("가".repeat(201))}) {
            update("1", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        assertTrue(updatedItems.isEmpty());
    }

    @Test
    void updateMissingItemReturns404() throws Exception {
        update("99", "{\"name\":\"전동드릴\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
    }
    private ResultActions dispose(String id, String body) throws Exception {
        return mvc.perform(post("/api/v1/admin/items/" + id + "/dispose")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void disposableStatusesBecomeDisposedWithHistory() throws Exception {
        // 10 AVAILABLE, 11 REPAIR, 12 LOST → DISPOSED, 사유는 앞뒤 공백 제거, 처리자는 로그인 관리자
        String[][] cases = {{"10", "AVAILABLE"}, {"11", "REPAIR"}, {"12", "LOST"}};
        for (String[] c : cases) {
            dispose(c[0], "{\"reason\":\"  수리 불가 파손  \"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(Long.parseLong(c[0])))
                    .andExpect(jsonPath("$.status").value("DISPOSED"));
        }

        assertEquals(List.of(
                new StatusChange(10L, ItemStatus.AVAILABLE, ItemStatus.DISPOSED),
                new StatusChange(11L, ItemStatus.REPAIR, ItemStatus.DISPOSED),
                new StatusChange(12L, ItemStatus.LOST, ItemStatus.DISPOSED)), statusChanges);
        assertEquals(List.of(
                new History(10L, ItemStatus.AVAILABLE, ItemStatus.DISPOSED, "수리 불가 파손", ADMIN_ID, null),
                new History(11L, ItemStatus.REPAIR, ItemStatus.DISPOSED, "수리 불가 파손", ADMIN_ID, null),
                new History(12L, ItemStatus.LOST, ItemStatus.DISPOSED, "수리 불가 파손", ADMIN_ID, null)), histories);
    }

    @Test
    void rentedOrDisposedItemCannotBeDisposed() throws Exception {
        // 13 RENTED, 14 DISPOSED, 17 확인 뒤 그 사이 상태가 바뀜(UPDATE 0행)
        for (String id : new String[]{"13", "14", "17"}) {
            dispose(id, "{\"reason\":\"파손\"}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ITEM_NOT_DISPOSABLE"))
                    .andExpect(jsonPath("$.message").value("폐기할 수 없는 물품 상태입니다."));
        }
        assertTrue(histories.isEmpty());
    }

    @Test
    void itemWithActiveRentalOrWaitingQueueCannotBeDisposed() throws Exception {
        // 15 LOST(대여 중 분실 — 미종료 대여), 16 AVAILABLE(WAITING 대기열)
        for (String id : new String[]{"15", "16"}) {
            dispose(id, "{\"reason\":\"파손\"}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ITEM_IN_USE"));
        }
        assertTrue(statusChanges.isEmpty());
        assertTrue(histories.isEmpty());
    }

    @Test
    void disposeWithoutValidReasonReturns400() throws Exception {
        for (String body : new String[]{"", "{}", "{\"reason\":\"   \"}",
                "{\"reason\":\"%s\"}".formatted("가".repeat(1001))}) {
            dispose("10", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        assertTrue(statusChanges.isEmpty());
    }

    @Test
    void disposeMissingItemReturns404() throws Exception {
        dispose("99", "{\"reason\":\"파손\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
    }

    private ResultActions changeStatus(String id, String body) throws Exception {
        return mvc.perform(patch("/api/v1/admin/items/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String statusRequest(String status) {
        return "{\"status\":\"%s\",\"reason\":\"  점검 결과  \"}".formatted(status);
    }

    @Test
    void allowedStatusChangesAreSavedWithHistory() throws Exception {
        // 10 AVAILABLE, 11 REPAIR, 12 LOST — 사유는 앞뒤 공백 제거, 처리자는 로그인 관리자
        String[][] cases = {{"10", "REPAIR"}, {"10", "LOST"}, {"11", "AVAILABLE"}, {"12", "AVAILABLE"}};
        for (String[] c : cases) {
            changeStatus(c[0], statusRequest(c[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(Long.parseLong(c[0])))
                    .andExpect(jsonPath("$.status").value(c[1]));
        }

        assertEquals(List.of(
                new History(10L, ItemStatus.AVAILABLE, ItemStatus.REPAIR, "점검 결과", ADMIN_ID, null),
                new History(10L, ItemStatus.AVAILABLE, ItemStatus.LOST, "점검 결과", ADMIN_ID, null),
                new History(11L, ItemStatus.REPAIR, ItemStatus.AVAILABLE, "점검 결과", ADMIN_ID, null),
                new History(12L, ItemStatus.LOST, ItemStatus.AVAILABLE, "점검 결과", ADMIN_ID, null)), histories);
    }

    @Test
    void notAllowedStatusChangesReturn409() throws Exception {
        // 10 AVAILABLE, 11 REPAIR, 12 LOST, 13 RENTED, 14 DISPOSED, 17 확인 뒤 그 사이 상태가 바뀜(UPDATE 0행)
        String[][] cases = {
                {"10", "AVAILABLE"}, {"10", "RENTED"}, {"10", "DISPOSED"},
                {"11", "LOST"}, {"12", "REPAIR"}, {"12", "RENTED"},
                {"13", "AVAILABLE"}, {"13", "REPAIR"}, {"14", "AVAILABLE"}, {"17", "REPAIR"}};
        for (String[] c : cases) {
            changeStatus(c[0], statusRequest(c[1]))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ITEM_STATUS_NOT_CHANGEABLE"));
        }
        assertTrue(statusChanges.isEmpty());
        assertTrue(histories.isEmpty());
    }

    @Test
    void lostItemWithActiveRentalCannotBecomeAvailable() throws Exception {
        // 15 LOST(대여 중 분실) — 상태만 AVAILABLE로 바꿔 반납 절차를 건너뛰지 못함
        changeStatus("15", statusRequest("AVAILABLE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACTIVE_RENTAL_EXISTS"));
        assertTrue(statusChanges.isEmpty());
        assertTrue(histories.isEmpty());
    }

    private String statusRequest(String status, long rentalId) {
        return "{\"status\":\"%s\",\"reason\":\"  점검 결과  \",\"rentalId\":%d}".formatted(status, rentalId);
    }

    private void saveRental(long rentalId, long memberId, long itemId) {
        Rental rental = new Rental(memberId, itemId, 3, "전동드릴", "DR-" + itemId, LocalDateTime.now());
        ReflectionTestUtils.setField(rental, "id", rentalId);
        Mockito.when(returnRequests.findRental(rentalId)).thenReturn(rental);
    }

    @Test
    void rentedItemBecomesLostAndPendingReturnIsRejected() throws Exception {
        saveRental(130L, 77L, 13L);

        changeStatus("13", statusRequest("LOST", 130))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"));

        Mockito.verify(members).findByIdForUpdate(77L);
        // 관리자가 적은 사유(점검 결과)가 아니라 고정 문구가 회원에게 공개됨
        Mockito.verify(returnRequests).rejectPending(Mockito.eq(130L), Mockito.eq(ADMIN_ID),
                Mockito.startsWith("대여 중인 물품이 분실로 처리되어"), Mockito.any());
        assertEquals(List.of(new History(13L, ItemStatus.RENTED, ItemStatus.LOST, "점검 결과", ADMIN_ID, 130L)),
                histories);
    }

    @Test
    void itemLostDuringRentalGoesBackToRented() throws Exception {
        saveRental(150L, 77L, 15L);

        changeStatus("15", statusRequest("RENTED", 150))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RENTED"));

        Mockito.verify(members).findByIdForUpdate(77L);
        Mockito.verify(returnRequests, Mockito.never())
                .rejectPending(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
        assertEquals(List.of(new History(15L, ItemStatus.LOST, ItemStatus.RENTED, "점검 결과", ADMIN_ID, 150L)),
                histories);
    }

    @Test
    void rentalSeenByAdminMustMatchActiveRental() throws Exception {
        saveRental(150L, 77L, 15L);
        saveRental(999L, 88L, 13L);
        saveRental(100L, 88L, 10L);
        saveRental(120L, 88L, 12L);
        String[][] cases = {
                // 대여를 보지 못하고 보낸 요청 (화면을 연 뒤에 대여됨)
                {"13", statusRequest("LOST"), "ACTIVE_RENTAL_EXISTS"},
                {"15", statusRequest("RENTED"), "ACTIVE_RENTAL_EXISTS"},
                // 대여 번호를 알아도 반납 절차는 건너뛸 수 없음
                {"15", statusRequest("AVAILABLE", 150), "ACTIVE_RENTAL_EXISTS"},
                {"15", statusRequest("REPAIR", 150), "ITEM_STATUS_NOT_CHANGEABLE"},
                // 그 사이 반납되고 다른 회원이 빌림, 다른 물품의 대여, 없는 대여
                {"13", statusRequest("LOST", 999), "ITEM_STATUS_NOT_CHANGEABLE"},
                {"13", statusRequest("LOST", 150), "ITEM_STATUS_NOT_CHANGEABLE"},
                {"13", statusRequest("LOST", 1), "ITEM_STATUS_NOT_CHANGEABLE"},
                // 그 사이 반납이 끝나 대여가 없음
                {"10", statusRequest("LOST", 100), "ITEM_STATUS_NOT_CHANGEABLE"},
                {"12", statusRequest("RENTED", 120), "ITEM_STATUS_NOT_CHANGEABLE"}};
        for (String[] c : cases) {
            changeStatus(c[0], c[1])
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value(c[2]));
        }
        assertTrue(statusChanges.isEmpty());
        assertTrue(histories.isEmpty());
        Mockito.verify(returnRequests, Mockito.never())
                .rejectPending(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    void statusChangeWithInvalidInputReturns400() throws Exception {
        for (String body : new String[]{"", "{}", "{\"reason\":\"점검\"}", "{\"status\":\"REPAIR\"}",
                "{\"status\":\"REPAIR\",\"reason\":\"   \"}", "{\"status\":\"BROKEN\",\"reason\":\"점검\"}",
                "{\"status\":\"REPAIR\",\"reason\":\"%s\"}".formatted("가".repeat(1001))}) {
            changeStatus("10", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        assertTrue(statusChanges.isEmpty());
    }

    @Test
    void statusChangeOfMissingItemReturns404() throws Exception {
        changeStatus("99", statusRequest("REPAIR"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
    }
}
