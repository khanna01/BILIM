package com.ssafy.bilim.item;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bilim.item.domain.ItemStatus;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// 실제 MySQL에서 물품 목록의 페이지·건수·검색 SQL을 확인 (테스트가 끝나면 롤백)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ItemListIntegrationTest {
    private static final String MEMBER = "/api/v1/items";
    private static final String ADMIN = "/api/v1/admin/items";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;

    // 다른 데이터가 있는 DB에서도 이 테스트의 물품만 검색되도록 이름과 관리번호에 넣는다.
    private final String tag = UUID.randomUUID().toString().substring(0, 12).toUpperCase();

    private int item(String name, String code, String category, ItemStatus status) {
        db.update("INSERT INTO items(name, management_code, category_name, status) VALUES (?, ?, ?, ?)",
                name, code, category, status.name());
        return db.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
    }

    private ResultActions read(String path, Object... variables) throws Exception {
        String role = path.startsWith(ADMIN) ? "ADMIN" : "MEMBER";
        return mvc.perform(get(path, variables).with(user("tester").roles(role))).andExpect(status().isOk());
    }

    @Test
    void pagesKeepOrderAndTotalWithoutOverlap() throws Exception {
        int[] ids = new int[5];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = item("드릴" + tag, i + "-" + tag, null, ItemStatus.AVAILABLE);
        }

        for (String path : new String[]{MEMBER, ADMIN}) {
            read(path + "?keyword={k}&page=1&size=2", tag)
                    .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.size").value(2))
                    .andExpect(jsonPath("$.total").value(5))
                    .andExpect(jsonPath("$.items[*].id", contains(ids[4], ids[3])));
            read(path + "?keyword={k}&page=2&size=2", tag)
                    .andExpect(jsonPath("$.items[*].id", contains(ids[2], ids[1])));
            read(path + "?keyword={k}&page=3&size=2", tag)
                    .andExpect(jsonPath("$.items[*].id", contains(ids[0])));
            // 마지막 페이지를 넘어도 건수는 그대로
            read(path + "?keyword={k}&page=4&size=2", tag)
                    .andExpect(jsonPath("$.items").isEmpty())
                    .andExpect(jsonPath("$.total").value(5));
        }
    }

    @Test
    void bothRolesMatchManagementCode() throws Exception {
        int byName = item("카메라 " + tag, "N-" + UUID.randomUUID(), null, ItemStatus.AVAILABLE);
        int byCode = item("삼각대", "C-" + tag, null, ItemStatus.AVAILABLE);

        // 저장된 관리번호는 대문자지만 소문자로 찾아도 나옴
        for (String keyword : new String[]{tag, tag.toLowerCase()}) {
            read(ADMIN + "?keyword={k}", keyword)
                    .andExpect(jsonPath("$.total").value(2))
                    .andExpect(jsonPath("$.items[*].id", contains(byCode, byName)));
            read(MEMBER + "?keyword={k}", keyword)
                    .andExpect(jsonPath("$.total").value(2))
                    .andExpect(jsonPath("$.items[*].id", contains(byCode, byName)));
        }
    }

    @Test
    void sortsBeforePagingWithNewestFirstForEqualNames() throws Exception {
        int first = item("AAA", "1-" + tag, null, ItemStatus.AVAILABLE);
        int second = item("AAA", "2-" + tag, null, ItemStatus.AVAILABLE);
        item("ZZZ", "3-" + tag, null, ItemStatus.AVAILABLE);
        read(MEMBER + "?keyword={k}&sort=name&size=2", tag)
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items[*].id", contains(second, first)));
    }

    @Test
    void memberListGroupsByStatusBeforeSortingAndPaging() throws Exception {
        int old = item("B", "1-" + tag, null, ItemStatus.AVAILABLE);
        int newer = item("Z", "2-" + tag, null, ItemStatus.AVAILABLE);
        int rented = item("A", "3-" + tag, null, ItemStatus.RENTED);
        int repair = item("C", "4-" + tag, null, ItemStatus.REPAIR);

        read(MEMBER + "?keyword={k}&size=2", tag)
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.items[*].id", contains(newer, old)));
        read(MEMBER + "?keyword={k}&size=2&page=2", tag)
                .andExpect(jsonPath("$.items[*].id", contains(rented, repair)));
        read(MEMBER + "?keyword={k}&sort=name", tag)
                .andExpect(jsonPath("$.items[*].id", contains(old, newer, rented, repair)));
        read(ADMIN + "?keyword={k}", tag)
                .andExpect(jsonPath("$.items[*].id", contains(repair, rented, newer, old)));
    }

    // 관리번호 컬럼은 ascii라 한글과 바로 비교하면 SQL 오류(1267)가 난다.
    @Test
    void adminCanSearchKoreanName() throws Exception {
        int id = item("한글" + tag, "K-" + tag, null, ItemStatus.AVAILABLE);

        read(ADMIN + "?keyword={k}", "한글" + tag)
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id));
    }

    @Test
    void keywordIsCombinedWithStatusCategoryAndVisibility() throws Exception {
        int available = item("드릴", "A-" + tag, "공구" + tag, ItemStatus.AVAILABLE);
        int repair = item("드릴" + tag, "R-" + tag, "공구" + tag, ItemStatus.REPAIR);
        int lost = item("드릴" + tag, "L-" + tag, null, ItemStatus.LOST);
        int disposed = item("드릴" + tag, "D-" + tag, null, ItemStatus.DISPOSED);

        read(ADMIN + "?keyword={k}", tag).andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.items[*].id", containsInAnyOrder(available, repair, lost, disposed)));
        // 관리번호로 찾을 때도 상태·분류 조건이 함께 적용됨
        read(ADMIN + "?keyword={k}&status=AVAILABLE", tag).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(available));
        read(ADMIN + "?keyword={k}&categoryName={c}", tag, "공구" + tag).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[*].id", contains(repair, available)));

        // 회원에게는 분실·폐기가 목록에도 건수에도 없음
        read(MEMBER + "?keyword={k}", tag).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[*].id", contains(available, repair)));
        read(MEMBER + "?keyword={k}&status=LOST", tag).andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
    }
}
