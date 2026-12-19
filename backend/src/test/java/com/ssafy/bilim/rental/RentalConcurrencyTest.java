package com.ssafy.bilim.rental;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.mapper.MemberMapper;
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
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.ArrayList;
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
        context.registerBean(ItemMapper.class, () -> session.getMapper(ItemMapper.class));
        context.registerBean(RentalMapper.class, () -> session.getMapper(RentalMapper.class));
        context.registerBean(ReturnRequestMapper.class, () -> session.getMapper(ReturnRequestMapper.class));
        context.register(Transactions.class, RentalValidator.class, RentalService.class,
                ReturnRequestValidator.class, ReturnRequestService.class);
        context.refresh();
        rentals = context.getBean(RentalService.class);
        returns = context.getBean(ReturnRequestService.class);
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

    // 성공은 null, 실패는 오류 코드로 요청 순서대로 돌려준다. 업무 오류가 아닌 예외는 테스트를 실패시킨다.
    private List<ErrorCode> race(long item, List<Runnable> actions) throws Exception {
        List<Future<ErrorCode>> futures = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(actions.size()); var gate = source.getConnection()) {
            // 물품 행을 먼저 잡아 두고, 모든 요청이 DB 안에서 잠금을 기다리는 것을 확인한 뒤 놓아준다.
            gate.setAutoCommit(false);
            try (var lock = gate.prepareStatement("SELECT id FROM items WHERE id=? FOR UPDATE")) {
                lock.setLong(1, item);
                lock.executeQuery();
                for (Runnable action : actions) futures.add(pool.submit(() -> attempt(action)));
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
