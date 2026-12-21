package com.ssafy.bilim.rentalqueue;

import com.ssafy.bilim.auth.mapper.OauthIdentityMapper;
import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.dto.ChangeMemberStatusRequest;
import com.ssafy.bilim.member.dto.WithdrawRequest;
import com.ssafy.bilim.member.mapper.AdminMemberMapper;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.mapper.WithdrawalMapper;
import com.ssafy.bilim.member.service.AdminMemberQueryService;
import com.ssafy.bilim.member.service.MemberStatusService;
import com.ssafy.bilim.member.service.ProfileImageService;
import com.ssafy.bilim.member.service.WithdrawalService;
import com.ssafy.bilim.rental.dto.CompleteReturnRequest;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import com.ssafy.bilim.rental.service.RentalService;
import com.ssafy.bilim.rental.service.RentalValidator;
import com.ssafy.bilim.rental.service.ReturnRequestService;
import com.ssafy.bilim.rental.service.ReturnRequestValidator;
import com.ssafy.bilim.rentalqueue.mapper.RentalQueueMapper;
import com.ssafy.bilim.rentalqueue.service.RentalQueueProcessor;
import com.ssafy.bilim.rentalqueue.service.RentalQueueService;
import com.ssafy.bilim.rentalqueue.service.RentalQueueValidator;
import com.ssafy.bilim.rentalqueue.service.RentalQueueWorker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

// 실행 방법과 결과: docs/test/RENTAL_QUEUE.md
@EnabledIfEnvironmentVariable(named = "RENTAL_RACE_DB_URL", matches = ".+")
class RentalQueueConcurrencyTest {
    private static final int REPEAT = 5;
    private static final String PASSWORD = "password1";

    @EnableTransactionManagement
    static class Transactions {}

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private DriverManagerDataSource source;
    private JdbcTemplate db;
    private RentalQueueMapper queueMapper; // 실제 DB에 연결된 Mapper를 감싼 spy. 원하는 지점에서 오류를 낸다.
    private RentalQueueService queue;
    private RentalQueueProcessor processor;
    private RentalQueueWorker worker;
    private RentalService rentals;
    private ReturnRequestService returns;
    private WithdrawalService withdrawals;
    private MemberStatusService memberStatuses;

    @SuppressWarnings("deprecation") // 탈퇴의 본인 확인을 빠르게 통과시키려고 평문 비교를 쓴다.
    @BeforeEach
    void setUp() throws Exception {
        // 연결 풀이 없어 요청마다 DB 연결이 따로 열린다.
        source = new DriverManagerDataSource(System.getenv("RENTAL_RACE_DB_URL"),
                System.getenv("RENTAL_RACE_DB_USERNAME"), System.getenv("RENTAL_RACE_DB_PASSWORD"));
        db = new JdbcTemplate(source);
        String database = db.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(database != null && database.matches(".+_race"), "테스트 전용 DB가 아닙니다: " + database);

        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        var config = new org.apache.ibatis.session.Configuration();
        config.setMapUnderscoreToCamelCase(true);
        factory.setConfiguration(config);
        factory.setTypeAliasesPackage("com.ssafy.bilim.member.domain,com.ssafy.bilim.auth.domain");
        factory.setMapperLocations(new PathMatchingResourcePatternResolver()
                .getResources("classpath:mappers/*Mapper.xml"));
        var session = new SqlSessionTemplate(factory.getObject());
        queueMapper = mock(RentalQueueMapper.class, delegatesTo(session.getMapper(RentalQueueMapper.class)));

        // 가짜 로그인 세션 서비스도 @Value 필드를 채우므로 값이 있어야 한다.
        context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("test", Map.of("bilim.jwt.refresh-expmin", "60")));
        context.registerBean(DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(source));
        context.registerBean(MemberMapper.class, () -> session.getMapper(MemberMapper.class));
        context.registerBean(AdminMemberMapper.class, () -> session.getMapper(AdminMemberMapper.class));
        context.registerBean(ItemMapper.class, () -> session.getMapper(ItemMapper.class));
        context.registerBean(RentalMapper.class, () -> session.getMapper(RentalMapper.class));
        context.registerBean(ReturnRequestMapper.class, () -> session.getMapper(ReturnRequestMapper.class));
        context.registerBean(WithdrawalMapper.class, () -> session.getMapper(WithdrawalMapper.class));
        context.registerBean(OauthIdentityMapper.class, () -> session.getMapper(OauthIdentityMapper.class));
        context.registerBean(RentalQueueMapper.class, () -> queueMapper);
        context.registerBean(PasswordEncoder.class, NoOpPasswordEncoder::getInstance);
        context.registerBean(LoginSessionService.class, () -> mock(LoginSessionService.class));
        context.registerBean(ProfileImageService.class, () -> mock(ProfileImageService.class));
        context.register(Transactions.class, RentalValidator.class, RentalService.class,
                ReturnRequestValidator.class, ReturnRequestService.class, WithdrawalService.class,
                RentalQueueValidator.class, RentalQueueService.class, RentalQueueProcessor.class,
                RentalQueueWorker.class, AdminMemberQueryService.class, MemberStatusService.class);
        context.refresh();
        queue = context.getBean(RentalQueueService.class);
        processor = context.getBean(RentalQueueProcessor.class);
        worker = context.getBean(RentalQueueWorker.class);
        rentals = context.getBean(RentalService.class);
        returns = context.getBean(ReturnRequestService.class);
        withdrawals = context.getBean(WithdrawalService.class);
        memberStatuses = context.getBean(MemberStatusService.class);
    }

    @AfterEach
    void close() {
        context.close();
    }

    @RepeatedTest(REPEAT)
    void onlyFirstOfHundredMembersRents() throws Exception {
        long item = openItem();
        List<Long> members = members(100);

        // 100건이 모두 DB 안에서 물품 행을 기다리는 것을 확인한 뒤 한꺼번에 놓아준다.
        var results = race(item, members.stream().map(member -> apply(member, item)).toList());
        assertEquals(Collections.nCopies(100, null), results, "오픈 뒤 접수는 모두 성공해야 한다");
        worker.processWaiting();

        assertEquals(1, count("rentals", item));
        assertEquals(1, count("item_status_history", item));
        assertEquals("RENTED", itemStatus(item));
        assertEquals(db.queryForObject("SELECT MIN(id) FROM rental_queue WHERE item_id=?", Long.class, item),
                db.queryForObject("SELECT id FROM rental_queue WHERE item_id=? AND status='SUCCEEDED'", Long.class, item),
                "가장 먼저 접수된 요청이 성공해야 한다");
        assertEquals(99, db.queryForObject("""
                SELECT COUNT(*) FROM rental_queue
                WHERE item_id=? AND status='FAILED' AND result_code='ITEM_ALREADY_RENTED'
                """, Integer.class, item));
    }

    @RepeatedTest(REPEAT)
    void threeItemsGoToThreeDifferentMembers() throws Exception {
        List<Long> items = List.of(openItem(), openItem(), openItem());
        List<Long> members = members(100);

        // 100명이 세 물품 모두에 신청한다. 작업자도 둘이 함께 돌며 접수와 겹친다.
        try (var pool = Executors.newFixedThreadPool(32)) {
            List<Future<?>> futures = new ArrayList<>();
            for (long member : members) {
                for (long item : items) {
                    futures.add(pool.submit(() -> attempt(apply(member, item))));
                }
            }
            for (int i = 0; i < 20; i++) futures.add(pool.submit(() -> processAll(items)));
            for (var future : futures) future.get(60, TimeUnit.SECONDS);
        }
        worker.processWaiting();

        var winners = new HashSet<Long>();
        for (long item : items) {
            assertEquals(1, count("rentals", item));
            assertEquals(0, waiting(item));
            winners.add(activeBorrower(item));
        }
        assertEquals(3, winners.size(), "한 회원이 두 개를 가져가면 안 된다");
    }

    @RepeatedTest(REPEAT)
    void memberFirstInEveryQueueGetsOnlyOne() throws Exception {
        List<Long> items = List.of(openItem(), openItem(), openItem());
        long greedy = member();
        long other = member();
        for (long item : items) {
            apply(greedy, item).run();
            apply(other, item).run();
        }

        // 세 물품의 첫 접수가 모두 같은 회원인 상태에서, 물품마다 다른 작업자가 동시에 처리한다.
        var results = raceOnMember(greedy, items.stream()
                .<Runnable>map(item -> () -> processor.processNext(item)).toList());
        assertEquals(Collections.nCopies(3, null), results);
        worker.processWaiting();

        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM rentals WHERE member_id=?", Integer.class, greedy));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM rentals WHERE member_id=?", Integer.class, other));
        assertEquals(2, db.queryForObject("""
                SELECT COUNT(*) FROM rental_queue WHERE member_id=? AND result_code='QUEUED_RENTAL_EXISTS'
                """, Integer.class, greedy));
    }

    @RepeatedTest(REPEAT)
    void repeatedClicksKeepOneEntry() throws Exception {
        long item = openItem();
        long member = member();

        var results = race(item, Collections.nCopies(10, apply(member, item)));

        assertEquals(Collections.nCopies(10, null), results);
        assertEquals(1, count("rental_queue", item));
        assertEquals(queue.getMine(member, item), queue.apply(member, new CreateRentalRequest(item, 5)),
                "다시 누르면 기존 접수를 그대로 돌려줘야 한다");
    }

    @RepeatedTest(REPEAT)
    void withdrawalsDuringProcessingNeverBreakTheQueue() throws Exception {
        List<Long> items = List.of(openItem(), openItem(), openItem());
        List<Long> members = members(40);
        for (long member : members) {
            for (long item : items) apply(member, item).run();
        }

        // 절반이 탈퇴하는 동안 작업자 둘이 처리한다. 남은 접수를 한꺼번에 끝내는 순간과 탈퇴가 겹친다.
        // 교착 같은 DB 오류가 나면 업무 오류가 아니므로 테스트가 실패한다.
        List<Future<ErrorCode>> leaving = new ArrayList<>();
        List<Future<?>> processing = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(12)) {
            for (long member : members.subList(0, 20)) leaving.add(pool.submit(() -> attempt(() -> withdraw(member))));
            for (int i = 0; i < 2; i++) processing.add(pool.submit(() -> processAll(items)));
        }
        for (var future : processing) future.get();
        processAll(items);

        var winners = items.stream().map(this::activeBorrower).toList();
        assertEquals(3, new HashSet<>(winners).size());
        for (int i = 0; i < leaving.size(); i++) {
            boolean rented = winners.contains(members.get(i));
            assertEquals(rented ? ErrorCode.UNRETURNED_RENTAL_EXISTS : null, leaving.get(i).get());
            assertEquals(rented ? "ACTIVE" : "WITHDRAWN",
                    db.queryForObject("SELECT status FROM members WHERE id=?", String.class, members.get(i)));
        }
        for (long item : items) assertEquals(0, waiting(item));
    }

    @Test
    void withdrawalLocksItemBeforeQueueEntry() throws Exception {
        long item = openItem();
        long member = member();
        apply(member, item).run();

        // 작업자처럼 물품 행을 쥔 채로 탈퇴를 시작한다. 탈퇴는 접수를 건드리기 전에 물품에서 기다려야 한다.
        // 접수를 먼저 잠그면 아래 잠금이 탈퇴를 기다리고 탈퇴는 물품을 기다려 교착이 된다.
        try (var pool = Executors.newSingleThreadExecutor(); var gate = source.getConnection();
             var sql = gate.createStatement()) {
            gate.setAutoCommit(false);
            sql.execute("SELECT id FROM items WHERE id=" + item + " FOR UPDATE");
            Future<?> leaving = pool.submit(() -> withdraw(member));
            awaitLockWaits(1);
            assertDoesNotThrow(() -> sql.execute(
                    "SELECT id FROM rental_queue WHERE item_id=" + item + " FOR UPDATE NOWAIT"));
            gate.rollback();
            leaving.get(15, TimeUnit.SECONDS);
        }
        assertEquals("MEMBER_WITHDRAWN", queue.getMine(member, item).resultCode());
    }

    @Test
    void withdrawnFirstApplicantIsSkippedByWaitingWorker() throws Exception {
        long item = openItem();
        long first = member();
        long second = member();
        apply(first, item).run();
        apply(second, item).run();

        // 작업자가 첫 회원을 고른 뒤 회원 행에서 기다리는 사이에 탈퇴가 먼저 커밋된다.
        try (var pool = Executors.newSingleThreadExecutor(); var gate = source.getConnection()) {
            gate.setAutoCommit(false);
            Future<?> processing;
            try (var sql = gate.createStatement()) {
                sql.execute("UPDATE members SET status='WITHDRAWN', withdrawn_at=UTC_TIMESTAMP(6) WHERE id=" + first);
                processing = pool.submit(worker::processWaiting);
                awaitLockWaits(1);
                sql.execute("""
                        UPDATE rental_queue SET status='FAILED', result_code='MEMBER_WITHDRAWN',
                               processed_at=GREATEST(requested_at, UTC_TIMESTAMP(6)) WHERE member_id=""" + first);
            }
            gate.commit();
            processing.get(15, TimeUnit.SECONDS);
        }

        assertEquals("MEMBER_WITHDRAWN", queue.getMine(first, item).resultCode());
        assertEquals(second, activeBorrower(item));
    }

    @Test
    void suspendedFirstApplicantIsSkippedByWaitingWorker() throws Exception {
        long item = openItem();
        long first = member();
        long second = member();
        apply(first, item).run();
        apply(second, item).run();

        // 작업자가 첫 회원을 고른 뒤 회원 행에서 기다리는 사이에 이용 정지가 먼저 커밋된다.
        try (var pool = Executors.newFixedThreadPool(2); var gate = source.getConnection()) {
            gate.setAutoCommit(false);
            Future<?> suspending;
            Future<?> processing;
            try (var sql = gate.createStatement()) {
                sql.execute("SELECT id FROM members WHERE id=" + first + " FOR UPDATE");
                suspending = pool.submit(() -> suspend(first));
                awaitLockWaits(1);
                processing = pool.submit(worker::processWaiting);
                awaitLockWaits(2);
            }
            gate.rollback();
            suspending.get(15, TimeUnit.SECONDS);
            processing.get(15, TimeUnit.SECONDS);
        }

        assertEquals("MEMBER_NOT_RENTABLE", queue.getMine(first, item).resultCode());
        assertEquals(second, activeBorrower(item));
        assertEquals(ErrorCode.MEMBER_NOT_RENTABLE, attempt(apply(first, openItem())), "정지된 회원은 접수도 할 수 없다");
    }

    @Test
    void interruptedProcessingIsRolledBackAndResumed() {
        long item = openItem();
        long first = member();
        long second = member();
        apply(first, item).run();
        apply(second, item).run();

        // 대여를 저장한 직후, 접수 결과를 남기기 전에 작업자가 멈춘 상황
        doThrow(new IllegalStateException("작업자 중단")).when(queueMapper).succeed(anyLong(), anyLong(), anyString(), any());
        worker.processWaiting();
        verify(queueMapper).succeed(anyLong(), anyLong(), anyString(), any());
        assertEquals(0, count("rentals", item));
        assertEquals(0, count("item_status_history", item));
        assertEquals("AVAILABLE", itemStatus(item));
        assertEquals(2, waiting(item));

        // 새로 뜬 서버처럼 DB에 남은 접수만 보고 이어서 처리한다.
        close();
        assertDoesNotThrow(() -> new RentalQueueConcurrencyTest().resume(item, first));
        assertEquals("ITEM_ALREADY_RENTED", resultCode(second, item));
    }

    private void resume(long item, long expectedWinner) throws Exception {
        setUp();
        try {
            worker.processWaiting();
            assertEquals(expectedWinner, activeBorrower(item));
            assertEquals("RENTAL_CREATED", queue.getMine(expectedWinner, item).resultCode());
        } finally {
            close();
        }
    }

    @Test
    void oldEntriesDoNotComeBackAfterReturn() {
        long item = openItem();
        long winner = member();
        long loser = member();
        apply(winner, item).run();
        apply(loser, item).run();
        assertEquals(0, queue.getMine(winner, item).waitingAhead());
        assertEquals(1, queue.getMine(loser, item).waitingAhead());
        worker.processWaiting();
        assertNull(queue.getMine(loser, item).waitingAhead());

        giveBack(winner, item);
        worker.processWaiting();
        assertEquals(1, count("rentals", item), "지난 접수로 새 대여가 생기면 안 된다");
        assertEquals("AVAILABLE", itemStatus(item));

        // 반납된 뒤 새로 접수하면 빌릴 수 있고, 조회에는 새 접수가 나온다.
        apply(loser, item).run();
        worker.processWaiting();
        assertEquals(loser, activeBorrower(item));
        assertEquals("SUCCEEDED", queue.getMine(loser, item).status().name());
    }

    @Test
    void ineligibleApplicantsAreSkippedWithReason() {
        long item = openItem();
        long suspended = member();
        long overdue = member();
        long eligible = member();
        for (long member : List.of(suspended, overdue, eligible)) apply(member, item).run();
        db.update("UPDATE members SET status='SUSPENDED' WHERE id=?", suspended);
        rentals.createRental(overdue, new CreateRentalRequest(normalItem(), 1));
        db.update("""
                UPDATE rentals SET rented_at=rented_at - INTERVAL 3 DAY, due_at=due_at - INTERVAL 3 DAY WHERE member_id=?
                """, overdue);

        worker.processWaiting();

        assertEquals("MEMBER_NOT_RENTABLE", queue.getMine(suspended, item).resultCode());
        assertEquals("OVERDUE_RENTAL_EXISTS", queue.getMine(overdue, item).resultCode());
        assertEquals(eligible, activeBorrower(item));
    }

    @Test
    void itemTakenAwayAfterApplyingFailsEveryEntry() {
        long item = openItem();
        long first = member();
        long second = member();
        apply(first, item).run();
        apply(second, item).run();
        db.update("UPDATE items SET status='REPAIR' WHERE id=?", item);

        worker.processWaiting();

        assertEquals("ITEM_NOT_AVAILABLE", queue.getMine(first, item).resultCode());
        assertEquals("ITEM_NOT_AVAILABLE", queue.getMine(second, item).resultCode());
        assertEquals(0, count("rentals", item));
    }

    @Test
    void oneItemFailureDoesNotStopOthers() {
        long broken = openItem();
        long healthy = openItem();
        long member = member();
        apply(member(), broken).run();
        apply(member, healthy).run();
        doThrow(new IllegalStateException("DB 오류")).when(queueMapper).findFirstWaiting(broken);

        worker.processWaiting();

        assertEquals(member, activeBorrower(healthy));
        assertEquals(1, waiting(broken));
        reset(queueMapper);
        db.update("DELETE FROM rental_queue WHERE item_id=?", broken);
    }

    @Test
    void onePerMemberLimitCountsOnlyQueuedRentals() {
        long member = member();
        rentals.createRental(member, new CreateRentalRequest(normalItem(), 1));
        long first = openItem();
        long second = openItem();

        apply(member, first).run();
        worker.processWaiting();
        assertEquals(member, activeBorrower(first), "일반 대여가 있어도 시각 오픈 물품은 빌릴 수 있다");

        assertEquals(ErrorCode.QUEUED_RENTAL_EXISTS, attempt(apply(member, second)));
        assertNull(attempt(() -> rentals.createRental(member, new CreateRentalRequest(normalItem(), 1))),
                "일반 대여에는 제한이 없다");

        giveBack(member, first);
        assertNull(attempt(apply(member, second)), "반납이 끝나면 다시 신청할 수 있다");
        worker.processWaiting();
    }

    @Test
    void openTimeDecidesWhichRentalPathIsAllowed() {
        long member = member();
        long normal = normalItem();
        long notOpen = item("UTC_TIMESTAMP(6) + INTERVAL 1 HOUR");
        long open = openItem();

        assertEquals(ErrorCode.ITEM_NOT_OPEN_YET, attempt(apply(member, notOpen)));
        assertEquals(ErrorCode.QUEUE_NOT_USED, attempt(apply(member, normal)));
        assertEquals(ErrorCode.ITEM_NOT_FOUND, attempt(apply(member, Long.MAX_VALUE)));
        for (long item : List.of(notOpen, open)) {
            assertEquals(ErrorCode.QUEUE_REQUIRED,
                    attempt(() -> rentals.createRental(member, new CreateRentalRequest(item, 1))));
            assertEquals(0, count("rentals", item));
            assertEquals(0, count("rental_queue", item));
        }

        apply(member, open).run();
        worker.processWaiting();
        assertEquals(ErrorCode.ITEM_NOT_AVAILABLE, attempt(apply(member(), open)), "마감된 뒤에는 접수하지 않는다");
    }

    // 작업자는 오류를 기록만 하고 넘어가므로, 처리 중 난 DB 오류를 테스트가 알 수 있게 직접 부른다.
    private void processAll(List<Long> items) {
        for (long item : items) {
            while (processor.processNext(item)) {
                // 다음 접수로 이어 간다.
            }
        }
    }

    private Runnable apply(long member, long item) {
        return () -> queue.apply(member, new CreateRentalRequest(item, 1));
    }

    private void withdraw(long member) {
        withdrawals.withdraw(member, new WithdrawRequest(PASSWORD));
    }

    private void suspend(long member) {
        memberStatuses.changeStatus(member,
                new ChangeMemberStatusRequest(MemberStatus.SUSPENDED, "이용 정지"), newMember("ADMIN"));
    }

    private void giveBack(long member, long item) {
        long rental = db.queryForObject("SELECT id FROM rentals WHERE item_id=? AND returned_at IS NULL", Long.class, item);
        long request = returns.apply(member, rental, null).returnRequestId();
        returns.complete(newMember("ADMIN"), request,
                new CompleteReturnRequest(ItemStatus.AVAILABLE, "정상 회수", null));
    }

    private List<ErrorCode> race(long item, List<Runnable> actions) throws Exception {
        return raceOnRow("SELECT id FROM items WHERE id=? FOR UPDATE", item, actions);
    }

    private List<ErrorCode> raceOnMember(long member, List<Runnable> actions) throws Exception {
        return raceOnRow("SELECT id FROM members WHERE id=? FOR UPDATE", member, actions);
    }

    // 성공은 null, 실패는 오류 코드로 요청 순서대로 돌려준다. 업무 오류가 아닌 예외는 테스트를 실패시킨다.
    private List<ErrorCode> raceOnRow(String lockSql, long id, List<Runnable> actions) throws Exception {
        List<Future<ErrorCode>> futures = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(actions.size()); var gate = source.getConnection()) {
            // 행을 먼저 잡아 두고, 요청이 DB 안에서 잠금을 기다리는 것을 확인한 뒤 놓아준다.
            gate.setAutoCommit(false);
            try (var lock = gate.prepareStatement(lockSql)) {
                lock.setLong(1, id);
                lock.executeQuery();
                for (Runnable action : actions) futures.add(pool.submit(() -> attempt(action)));
                awaitLockWaits(actions.size());
            } finally {
                gate.rollback();
            }
            List<ErrorCode> results = new ArrayList<>();
            for (var future : futures) results.add(future.get(30, TimeUnit.SECONDS));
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
        assertTrue(waiting >= expected, "동시에 잠금을 기다리는 요청 수: " + waiting);
    }

    // 미반납 대여가 한 건이 아니면 queryForObject가 예외를 던진다.
    private long activeBorrower(long item) {
        return db.queryForObject("SELECT member_id FROM rentals WHERE item_id=? AND returned_at IS NULL", Long.class, item);
    }

    private int count(String table, long item) {
        return db.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE item_id=?", Integer.class, item);
    }

    private int waiting(long item) {
        return db.queryForObject("SELECT COUNT(*) FROM rental_queue WHERE item_id=? AND status='WAITING'", Integer.class, item);
    }

    private String resultCode(long member, long item) {
        return db.queryForObject("SELECT result_code FROM rental_queue WHERE member_id=? AND item_id=?",
                String.class, member, item);
    }

    private String itemStatus(long item) {
        return db.queryForObject("SELECT status FROM items WHERE id=?", String.class, item);
    }

    // 매번 새 회원과 물품을 만들어 DB를 비우지 않고도 다시 실행할 수 있다.
    private List<Long> members(int size) {
        List<Long> members = new ArrayList<>();
        for (int i = 0; i < size; i++) members.add(member());
        return members;
    }

    private long member() {
        return newMember("MEMBER");
    }

    private long newMember(String role) {
        String email = UUID.randomUUID() + "@example.com";
        db.update("INSERT INTO members(email,name,role,password_hash) VALUES (?,'회원',?,?)", email, role, PASSWORD);
        return db.queryForObject("SELECT id FROM members WHERE email=?", Long.class, email);
    }

    private long openItem() {
        return item("UTC_TIMESTAMP(6) - INTERVAL 1 MINUTE");
    }

    private long normalItem() {
        return item("NULL");
    }

    private long item(String availableFrom) {
        String code = "QUEUE-" + UUID.randomUUID();
        db.update("INSERT INTO items(name,management_code,available_from) VALUES ('쿠폰',?," + availableFrom + ")", code);
        return db.queryForObject("SELECT id FROM items WHERE management_code=?", Long.class, code);
    }
}
