package com.ssafy.bilim.rental;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ChangeItemStatusRequest;
import com.ssafy.bilim.item.mapper.ItemImageMapper;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.item.service.ItemService;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.dto.ChangeMemberStatusRequest;
import com.ssafy.bilim.member.mapper.AdminMemberMapper;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.service.AdminMemberQueryService;
import com.ssafy.bilim.member.service.MemberStatusService;
import com.ssafy.bilim.rental.dto.CompleteReturnRequest;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import com.ssafy.bilim.rental.service.RentalService;
import com.ssafy.bilim.rental.service.RentalValidator;
import com.ssafy.bilim.rental.service.ReturnRequestService;
import com.ssafy.bilim.rental.service.ReturnRequestValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

// 실행 방법과 결과: docs/test/RENTAL_CONCURRENCY.md
@EnabledIfEnvironmentVariable(named = "RENTAL_RACE_DB_URL", matches = ".+")
class RentalConcurrencyTest {
    private static final int REPEAT = 10;
    private static final Set<ErrorCode> ALREADY_RENTED =
            Set.of(ErrorCode.ITEM_NOT_AVAILABLE, ErrorCode.ACTIVE_RENTAL_EXISTS);

    @EnableTransactionManagement
    static class Transactions {}

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private DriverManagerDataSource source;
    private JdbcTemplate db;
    private RentalService rentals;
    private ReturnRequestService returns;
    private ItemService items;
    private MemberStatusService memberStatuses;

    @BeforeEach
    void setUp() throws Exception {
        // 연결 풀이 없어 요청마다 DB 연결이 따로 열린다.
        source = new DriverManagerDataSource(System.getenv("RENTAL_RACE_DB_URL"),
                System.getenv("RENTAL_RACE_DB_USERNAME"), System.getenv("RENTAL_RACE_DB_PASSWORD"));
        db = new JdbcTemplate(source);
        String database = db.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(database != null && database.matches(".+_race"),
                "테스트 전용 DB가 아닙니다: " + database);

        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        var config = new org.apache.ibatis.session.Configuration();
        config.setMapUnderscoreToCamelCase(true);
        factory.setConfiguration(config);
        factory.setTypeAliasesPackage("com.ssafy.bilim.member.domain,com.ssafy.bilim.auth.domain");
        factory.setMapperLocations(new PathMatchingResourcePatternResolver()
                .getResources("classpath:mappers/*Mapper.xml"));
        var session = new SqlSessionTemplate(factory.getObject());
        context.registerBean(DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(source));
        context.registerBean(MemberMapper.class, () -> session.getMapper(MemberMapper.class));
        context.registerBean(AdminMemberMapper.class, () -> session.getMapper(AdminMemberMapper.class));
        context.registerBean(JdbcTemplate.class, () -> db);
        context.registerBean(com.ssafy.bilim.item.service.TranslationStore.class);
        context.registerBean(ItemMapper.class, () -> session.getMapper(ItemMapper.class));
        context.registerBean(ItemImageMapper.class, () -> session.getMapper(ItemImageMapper.class));
        context.registerBean(RentalMapper.class, () -> session.getMapper(RentalMapper.class));
        context.registerBean(ReturnRequestMapper.class, () -> session.getMapper(ReturnRequestMapper.class));
        context.register(Transactions.class, RentalValidator.class, RentalService.class,
                ReturnRequestValidator.class, ReturnRequestService.class, ItemService.class,
                AdminMemberQueryService.class, MemberStatusService.class);
        context.refresh();
        rentals = context.getBean(RentalService.class);
        returns = context.getBean(ReturnRequestService.class);
        items = context.getBean(ItemService.class);
        memberStatuses = context.getBean(MemberStatusService.class);
    }

    @AfterEach
    void close() {
        context.close();
    }

    @RepeatedTest(REPEAT)
    void onlyOneOfTwentyMembersCanRentSameItem() throws Exception {
        long item = newItem();
        List<Long> members = new ArrayList<>();
        for (int i = 0; i < 20; i++) members.add(newMember("MEMBER"));

        var results = race(item, members.stream().map(member -> rent(member, item)).toList());

        assertOnlyOneRented(results, item);
        long winner = members.get(results.indexOf(null));
        assertEquals(winner, activeBorrower(item));
        assertEquals(winner, db.queryForObject(
                "SELECT actor_id FROM item_status_history WHERE item_id=?", Long.class, item));
    }

    @RepeatedTest(REPEAT)
    void sameMemberRepeatedRequestsRentOnlyOnce() throws Exception {
        long item = newItem();
        long member = newMember("MEMBER");

        var results = race(item, Collections.nCopies(10, rent(member, item)));

        assertOnlyOneRented(results, item);
        assertEquals(member, activeBorrower(item));
    }

    @RepeatedTest(REPEAT)
    void staleCompletionsCannotEndNewRentalStartedAtSameTime() throws Exception {
        long item = newItem();
        long borrower = newMember("MEMBER");
        long next = newMember("MEMBER");
        long admin = newMember("ADMIN");
        rentals.createRental(borrower, new CreateRentalRequest(item, 3));
        long rental = db.queryForObject("SELECT id FROM rentals WHERE item_id=?", Long.class, item);
        long request = returns.apply(borrower, rental, null).returnRequestId();
        var input = new CompleteReturnRequest(ItemStatus.AVAILABLE, "정상 회수", null);
        returns.complete(admin, request, input);

        List<Runnable> actions = new ArrayList<>(Collections.nCopies(5, () -> returns.complete(admin, request, input)));
        actions.add(rent(next, item));
        var results = race(item, actions);

        assertEquals(Collections.nCopies(5, ErrorCode.RETURN_CONFLICT), results.subList(0, 5));
        assertNull(results.get(5), "새 대여는 성공해야 한다");
        assertEquals(next, activeBorrower(item));
        assertEquals("RENTED", itemStatus(item));
        assertEquals(3, count("item_status_history", item)); // 첫 대여, 반납, 새 대여
    }

    @RepeatedTest(REPEAT)
    void onlyOneOfCancellationAndCompletionWins() throws Exception {
        var r = rentWithPendingReturn(1);
        var results = race(r.item, List.of(
                () -> returns.cancel(r.member, r.rental, r.request), complete(r)));
        boolean cancelled = results.getFirst() == null;
        assertEquals(cancelled ? Arrays.asList(null, ErrorCode.RETURN_CONFLICT)
                : Arrays.asList(ErrorCode.RETURN_CONFLICT, null), results);
        assertEquals(cancelled ? "CANCELLED" : "COMPLETED", requestStatus(r.request));
        assertEquals(cancelled ? "RENTED" : "AVAILABLE", itemStatus(r.item));
        assertEquals(cancelled ? 1 : 0, activeRentals(r.item));
    }

    @RepeatedTest(REPEAT)
    void returnCompletedFirstIsNotOverwrittenByLost() throws Exception {
        var r = rentWithPendingReturn(1);

        var results = raceInOrder(r.item, List.of(complete(r), lose(r.admin, r.item, r.rental)));

        assertEquals(Arrays.asList(null, ErrorCode.ITEM_STATUS_NOT_CHANGEABLE), results);
        assertEquals("AVAILABLE", itemStatus(r.item));
        assertEquals("COMPLETED", requestStatus(r.request));
        assertEquals(0, activeRentals(r.item));
        assertEquals(2, count("item_status_history", r.item)); // 대여, 반납
    }

    @RepeatedTest(REPEAT)
    void lostFirstRejectsReturnCompletion() throws Exception {
        var r = rentWithPendingReturn(1);

        var results = raceInOrder(r.item, List.of(lose(r.admin, r.item, r.rental), complete(r)));

        assertEquals(Arrays.asList(null, ErrorCode.RETURN_CONFLICT), results);
        assertEquals("LOST", itemStatus(r.item));
        assertEquals("REJECTED", requestStatus(r.request));
        assertEquals(1, activeRentals(r.item));
        assertEquals(2, count("item_status_history", r.item)); // 대여, 분실
    }

    @RepeatedTest(REPEAT)
    void returnRequestedJustBeforeLostIsAlsoRejected() throws Exception {
        var r = rentWithPendingReturn(0);

        var results = raceInOrder(r.item, List.of(
                () -> returns.apply(r.member, r.rental, null), lose(r.admin, r.item, r.rental)));

        assertEquals(Arrays.asList(null, null), results);
        assertEquals("LOST", itemStatus(r.item));
        assertEquals("REJECTED", db.queryForObject(
                "SELECT status FROM return_requests WHERE rental_id=?", String.class, r.rental));
    }

    @RepeatedTest(REPEAT)
    void itemRentedJustBeforeIdleLostStaysRented() throws Exception {
        long item = newItem();
        long member = newMember("MEMBER");

        // 관리자는 대여 가능한 물품을 보고 분실 처리했지만 그 직전에 대여됨
        var results = raceInOrder(item, List.of(rent(member, item), lose(newMember("ADMIN"), item, null)));

        assertEquals(Arrays.asList(null, ErrorCode.ACTIVE_RENTAL_EXISTS), results);
        assertEquals("RENTED", itemStatus(item));
        assertEquals(member, activeBorrower(item));
    }

    @RepeatedTest(REPEAT)
    void borrowerBecomesOverdueBeforeRentingAnotherItem() throws Exception {
        // 기한 안에 반납을 신청해 연체가 아니던 회원. 기한은 지났으므로 신청이 반려되면 연체가 됨
        var r = rentWithPendingReturn(1);
        db.update("UPDATE rentals SET rented_at=rented_at-INTERVAL 4 DAY, due_at=due_at-INTERVAL 4 DAY WHERE id=?",
                r.rental);
        db.update("UPDATE return_requests SET requested_at=requested_at-INTERVAL 2 DAY WHERE id=?", r.request);
        long other = newItem();

        var results = raceInOrder(r.item, List.of(lose(r.admin, r.item, r.rental), rent(r.member, other)));

        assertEquals(Arrays.asList(null, ErrorCode.OVERDUE_RENTAL_EXISTS), results);
        assertEquals("AVAILABLE", itemStatus(other));
    }

    @Test
    void failedHistoryRollsBackLostAndRejection() {
        var r = rentWithPendingReturn(1);

        // 이력의 사유 칸(1000자)을 넘겨 마지막 단계인 이력 저장을 실패시킴
        assertThrows(DataAccessException.class,
                () -> items.changeStatus(r.item, lostRequest("가".repeat(1001), r.rental), r.admin));

        assertEquals("RENTED", itemStatus(r.item));
        assertEquals("PENDING", requestStatus(r.request));
        assertEquals(1, count("item_status_history", r.item));
    }

    @RepeatedTest(REPEAT)
    void suspensionFirstBlocksRental() throws Exception {
        long item = newItem();
        long member = newMember("MEMBER");

        var results = raceOnMember(member, List.of(suspend(member), rent(member, item)), true);

        assertEquals(Arrays.asList(null, ErrorCode.MEMBER_NOT_RENTABLE), results);
        assertEquals(0, count("rentals", item));
        assertEquals("AVAILABLE", itemStatus(item));
    }

    @RepeatedTest(REPEAT)
    void rentalJustBeforeSuspensionIsKept() throws Exception {
        long item = newItem();
        long member = newMember("MEMBER");

        var results = raceOnMember(member, List.of(rent(member, item), suspend(member)), true);

        assertEquals(Arrays.asList(null, null), results);
        assertEquals(member, activeBorrower(item));
        assertEquals("SUSPENDED", memberStatus(member));
    }

    @RepeatedTest(REPEAT)
    void noRentalStartsAfterSuspension() throws Exception {
        long member = newMember("MEMBER");
        List<Runnable> actions = new ArrayList<>();
        for (int i = 0; i < 10; i++) actions.add(rent(member, newItem()));
        actions.add(5, suspend(member));

        // 물품 10개의 대여 사이에 정지가 끼어든다. 어느 순서로 처리되든 정지 뒤에 시작된 대여는 없어야 한다.
        var results = raceOnMember(member, actions, false);

        assertNull(results.remove(5), "정지는 성공해야 한다");
        assertTrue(results.stream().allMatch(code -> code == null || code == ErrorCode.MEMBER_NOT_RENTABLE),
                () -> "대여는 성공하거나 정지로 거절되어야 한다: " + results);
        assertEquals(Collections.frequency(results, null), db.queryForObject(
                "SELECT COUNT(*) FROM rentals WHERE member_id=?", Integer.class, member));
        assertEquals(0, db.queryForObject("""
                SELECT COUNT(*) FROM rentals r JOIN member_status_history h ON h.member_id=r.member_id
                WHERE r.member_id=? AND r.rented_at > h.created_at
                """, Integer.class, member));
    }

    @RepeatedTest(REPEAT)
    void repeatedSuspensionIsRecordedOnce() throws Exception {
        long member = newMember("MEMBER");

        var results = raceOnMember(member, Collections.nCopies(5, suspend(member)), false);

        assertEquals(1, Collections.frequency(results, null));
        assertEquals(4, Collections.frequency(results, ErrorCode.MEMBER_STATUS_NOT_CHANGEABLE));
        assertEquals(1, db.queryForObject(
                "SELECT COUNT(*) FROM member_status_history WHERE member_id=?", Integer.class, member));
    }

    private Runnable suspend(long member) {
        long admin = newMember("ADMIN");
        return () -> memberStatuses.changeStatus(member,
                new ChangeMemberStatusRequest(MemberStatus.SUSPENDED, "이용 정지"), admin);
    }

    private String memberStatus(long member) {
        return db.queryForObject("SELECT status FROM members WHERE id=?", String.class, member);
    }

    private record Rented(long item, long member, long admin, long rental, Long request) {}

    private Rented rentWithPendingReturn(int requests) {
        long item = newItem();
        long member = newMember("MEMBER");
        long rental = rentals.createRental(member, new CreateRentalRequest(item, 3)).rentalId();
        Long request = requests == 0 ? null : returns.apply(member, rental, null).returnRequestId();
        return new Rented(item, member, newMember("ADMIN"), rental, request);
    }

    private Runnable complete(Rented r) {
        return () -> returns.complete(r.admin, r.request,
                new CompleteReturnRequest(ItemStatus.AVAILABLE, "정상 회수", null));
    }

    private Runnable lose(long admin, long item, Long rental) {
        return () -> items.changeStatus(item, lostRequest("분실 확인", rental), admin);
    }

    private ChangeItemStatusRequest lostRequest(String reason, Long rental) {
        var request = new ChangeItemStatusRequest();
        ReflectionTestUtils.setField(request, "status", ItemStatus.LOST);
        ReflectionTestUtils.setField(request, "rentalId", rental);
        request.setReason(reason);
        return request;
    }

    private String requestStatus(long request) {
        return db.queryForObject("SELECT status FROM return_requests WHERE id=?", String.class, request);
    }

    private int activeRentals(long item) {
        return db.queryForObject("SELECT COUNT(*) FROM rentals WHERE item_id=? AND returned_at IS NULL",
                Integer.class, item);
    }

    private List<ErrorCode> race(long item, List<Runnable> actions) throws Exception {
        return raceOnRow("SELECT id FROM items WHERE id=? FOR UPDATE", item, actions, false);
    }

    // 앞 요청이 잠금을 기다리기 시작한 뒤 다음 요청을 보내, 겹치면서도 적은 순서대로 처리되게 한다.
    private List<ErrorCode> raceInOrder(long item, List<Runnable> actions) throws Exception {
        return raceOnRow("SELECT id FROM items WHERE id=? FOR UPDATE", item, actions, true);
    }

    private List<ErrorCode> raceOnMember(long member, List<Runnable> actions, boolean inOrder) throws Exception {
        return raceOnRow("SELECT id FROM members WHERE id=? FOR UPDATE", member, actions, inOrder);
    }

    // 성공은 null, 실패는 오류 코드로 요청 순서대로 돌려준다. 업무 오류가 아닌 예외는 테스트를 실패시킨다.
    private List<ErrorCode> raceOnRow(String lockSql, long id, List<Runnable> actions, boolean inOrder)
            throws Exception {
        List<Future<ErrorCode>> futures = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(actions.size()); var gate = source.getConnection()) {
            // 물품이나 회원 행을 먼저 잡아 두고, 모든 요청이 DB 안에서 잠금을 기다리는 것을 확인한 뒤 놓아준다.
            gate.setAutoCommit(false);
            try (var lock = gate.prepareStatement(lockSql)) {
                lock.setLong(1, id);
                lock.executeQuery();
                for (Runnable action : actions) {
                    futures.add(pool.submit(() -> attempt(action)));
                    if (inOrder) awaitLockWaits(futures.size());
                }
                awaitLockWaits(actions.size());
            } finally {
                gate.rollback();
            }
            List<ErrorCode> results = new ArrayList<>();
            for (var future : futures) results.add(future.get(15, TimeUnit.SECONDS));
            return results;
        }
    }

    private ErrorCode attempt(Runnable action) {
        try {
            action.run();
            return null;
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
    }

    private void awaitLockWaits(int expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        int waiting;
        do {
            Thread.sleep(120); // INNODB_TRX는 0.1초 간격으로 갱신된다.
            waiting = db.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.innodb_trx t
                    JOIN performance_schema.threads p ON p.processlist_id=t.trx_mysql_thread_id
                    WHERE t.trx_state='LOCK WAIT' AND p.processlist_db=DATABASE()
                    """, Integer.class);
        } while (waiting < expected && System.nanoTime() < deadline);
        assertEquals(expected, waiting, "동시에 잠금을 기다리는 요청 수");
    }

    private void assertOnlyOneRented(List<ErrorCode> results, long item) {
        assertEquals(1, Collections.frequency(results, null), () -> "성공(null)은 1건이어야 한다: " + results);
        assertTrue(results.stream().allMatch(code -> code == null
                        || ALREADY_RENTED.contains(code) && code.getStatus() == HttpStatus.CONFLICT),
                () -> "실패는 모두 이미 대여됨(409)이어야 한다: " + results);
        assertEquals(1, count("rentals", item));
        assertEquals(1, count("item_status_history", item));
        assertEquals("RENTED", itemStatus(item));
    }

    private Runnable rent(long member, long item) {
        return () -> rentals.createRental(member, new CreateRentalRequest(item, 3));
    }

    // 미반납 대여가 한 건이 아니면 queryForObject가 예외를 던진다.
    private long activeBorrower(long item) {
        return db.queryForObject("SELECT member_id FROM rentals WHERE item_id=? AND returned_at IS NULL",
                Long.class, item);
    }

    private int count(String table, long item) {
        return db.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE item_id=?", Integer.class, item);
    }

    private String itemStatus(long item) {
        return db.queryForObject("SELECT status FROM items WHERE id=?", String.class, item);
    }

    // 매번 새 회원과 물품을 만들어 DB를 비우지 않고도 다시 실행할 수 있다.
    private long newMember(String role) {
        String email = UUID.randomUUID() + "@example.com";
        db.update("INSERT INTO members(email,name,role) VALUES (?,'회원',?)", email, role);
        return db.queryForObject("SELECT id FROM members WHERE email=?", Long.class, email);
    }

    private long newItem() {
        String code = "RACE-" + UUID.randomUUID();
        db.update("INSERT INTO items(name,management_code) VALUES ('우산',?)", code);
        return db.queryForObject("SELECT id FROM items WHERE management_code=?", Long.class, code);
    }
}
