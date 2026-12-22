package com.ssafy.bilim.rental;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import com.ssafy.bilim.rental.dto.CompleteReturnRequest;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import com.ssafy.bilim.rental.service.ReturnRequestService;
import com.ssafy.bilim.rental.service.ReturnRequestValidator;
import com.ssafy.bilim.rental.service.RentalQueryService;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import com.ssafy.bilim.rental.service.RentalService;
import com.ssafy.bilim.rental.service.RentalValidator;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.time.LocalDateTime;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

// 전용 MySQL 인스턴스의 빈 rental_test 스키마에 대여 관련 테이블을 준비하고 실행한다.
@EnabledIfEnvironmentVariable(named = "RENTAL_TEST_MYSQL_PORT", matches = "[0-9]+")
class RentalMySqlTest {
    @EnableTransactionManagement
    static class Transactions {}

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private JdbcTemplate db;
    private RentalService service;
    private ReturnRequestService returns;
    private RentalQueryService queries;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:mysql://127.0.0.1:" + System.getenv("RENTAL_TEST_MYSQL_PORT")
                + "/rental_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true";
        var source = new DriverManagerDataSource(url, "rental_test", System.getenv("RENTAL_TEST_MYSQL_PASSWORD"));
        db = new JdbcTemplate(source);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        var config = new org.apache.ibatis.session.Configuration();
        config.setMapUnderscoreToCamelCase(true);
        factory.setConfiguration(config);
        factory.setTypeAliasesPackage("com.ssafy.bilim.member.domain,com.ssafy.bilim.auth.domain");
        factory.setMapperLocations(new PathMatchingResourcePatternResolver()
                .getResources("classpath:mappers/*Mapper.xml"));
        var session = new SqlSessionTemplate(factory.getObject());
        context.register(Transactions.class, RentalValidator.class, RentalService.class);
        context.registerBean(DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(source));
        context.registerBean(MemberMapper.class, () -> session.getMapper(MemberMapper.class));
        context.registerBean(ItemMapper.class, () -> session.getMapper(ItemMapper.class));
        context.registerBean(RentalMapper.class, () -> session.getMapper(RentalMapper.class));
        context.registerBean(ReturnRequestMapper.class, () -> session.getMapper(ReturnRequestMapper.class));
        context.register(ReturnRequestValidator.class, ReturnRequestService.class, RentalQueryService.class);
        context.refresh();
        returns = context.getBean(ReturnRequestService.class);
        queries = context.getBean(RentalQueryService.class);
        service = context.getBean(RentalService.class);
    }

    @AfterEach
    void close() {
        context.close();
    }

    private CreateRentalRequest fixture(long id) {
        db.update("INSERT INTO members(id,email,name) VALUES (?, ?, '회원')", id, id + "@example.com");
        db.update("INSERT INTO items(id,name,management_code) VALUES (?, '우산', ?)", id, "A" + id);
        return new CreateRentalRequest(id, 3);
    }

    private void checkCounts(long id, int count) {
        assertEquals(count, db.queryForObject("SELECT COUNT(*) FROM rentals WHERE item_id=?", Integer.class, id));
        assertEquals(count, db.queryForObject("SELECT COUNT(*) FROM item_status_history WHERE item_id=?", Integer.class, id));
        assertEquals(count == 0 ? "AVAILABLE" : "RENTED",
                db.queryForObject("SELECT status FROM items WHERE id=?", String.class, id));
    }

    @Test
    void savesSnapshotsAndLinkedHistory() {
        var response = service.createRental(1L, fixture(1));
        checkCounts(1, 1);
        db.queryForObject("""
                SELECT r.*, h.actor_id, h.from_status, h.to_status
                FROM rentals r JOIN item_status_history h ON h.rental_id=r.id AND h.item_id=r.item_id
                WHERE r.item_id=1
                """, (row, index) -> {
            assertEquals(row.getLong("id"), response.rentalId());
            assertEquals(1L, row.getLong("member_id"));
            assertEquals(1L, row.getLong("actor_id"));
            assertEquals("AVAILABLE", row.getString("from_status"));
            assertEquals("RENTED", row.getString("to_status"));
            assertEquals("우산", row.getString("item_name_snapshot"));
            assertEquals("A1", row.getString("management_code_snapshot"));
            assertEquals(row.getObject("rented_at", LocalDateTime.class).plusDays(3),
                    row.getObject("due_at", LocalDateTime.class));
            return true;
        });
    }

    @Test
    void suspendedMemberCannotRent() {
        var request = fixture(2);
        db.update("UPDATE members SET status='SUSPENDED' WHERE id=2");
        var error = assertThrows(BusinessException.class, () -> service.createRental(2L, request));
        assertEquals(ErrorCode.MEMBER_NOT_RENTABLE, error.getErrorCode());
        checkCounts(2, 0);
    }

    @Test
    void historyFailureRollsBackRentalAndItem() {
        var request = fixture(3);
        db.execute("ALTER TABLE item_status_history ADD CONSTRAINT reject_test_item CHECK (item_id <> 3)");
        try {
            var error = assertThrows(DataAccessException.class, () -> service.createRental(3L, request));
            assertTrue(error.getMostSpecificCause().getMessage().contains("reject_test_item"));
            checkCounts(3, 0);
        } finally {
            db.execute("ALTER TABLE item_status_history DROP CHECK reject_test_item");
        }
    }

    @Test
    void onlyOneConcurrentRequestCanRent() throws Exception {
        var request = fixture(4);
        db.update("INSERT INTO members(id,email,name) VALUES (5,'5@example.com','회원')");
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attempt(4L, request, start));
            var second = pool.submit(() -> attempt(5L, request, start));
            assertNotEquals(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        }
        checkCounts(4, 1);
    }

    private boolean attempt(long id, CreateRentalRequest request, CyclicBarrier start) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try {
            service.createRental(id, request);
            return true;
        } catch (BusinessException e) {
            assertEquals(ErrorCode.ITEM_NOT_AVAILABLE, e.getErrorCode());
            return false;
        }
    }

    private long rent(long id) {
        service.createRental(id, fixture(id));
        db.update("INSERT INTO members(id,email,name,role) VALUES (?,?,'관리자','ADMIN')",
                id + 100, "admin" + id + "@example.com");
        return db.queryForObject("SELECT id FROM rentals WHERE item_id=?", Long.class, id);
    }

    private static final CompleteReturnRequest NORMAL =
            new CompleteReturnRequest(ItemStatus.AVAILABLE, "정상 회수", null);

    @Test
    void suspendedBorrowerCanReturnAndOnTimeRequestStopsOverdue() {
        long rental = rent(11);
        db.update("UPDATE members SET status='SUSPENDED' WHERE id=11");
        var pending = returns.apply(11L, rental, "구성품 포함");
        assertNotNull(pending.returnRequestId());
        checkCounts(11, 1);
        var detail = queries.memberDetail(11L, rental);
        assertNull(detail.returnedAt());
        assertNull(detail.returnEffectiveAt());
        assertEquals("구성품 포함", detail.returnHistory().getFirst().memberMessage());
        assertEquals(0, context.getBean(RentalMapper.class).existsOverdueRental(11L, detail.dueAt().plusDays(1)));
    }

    @Test
    void cancellationPreservesRentalAndProtectsNewRequest() {
        long rental = rent(16);
        var due = queries.memberDetail(16L, rental).dueAt();
        var request = returns.apply(16L, rental, null).returnRequestId();
        assertEquals(request, queries.memberRentals(16L, com.ssafy.bilim.admin.dto.RentalProgress.UNRETURNED,
                new com.ssafy.bilim.global.dto.PageQuery(1, 10)).items().getFirst().pendingReturnRequestId());
        fails(ErrorCode.FORBIDDEN, () -> returns.cancel(116L, rental, request));
        returns.cancel(16L, rental, request);
        var detail = queries.memberDetail(16L, rental);
        assertFalse(detail.returnPending());
        assertFalse(detail.overdue());
        assertEquals(due, detail.dueAt());
        assertEquals("CANCELLED", detail.returnHistory().getFirst().status().name());
        fails(ErrorCode.RETURN_CONFLICT, () -> returns.complete(116L, request, NORMAL));
        var next = returns.apply(16L, rental, null).returnRequestId();
        fails(ErrorCode.RETURN_CONFLICT, () -> returns.cancel(16L, rental, request));
        returns.complete(116L, next, NORMAL);
        fails(ErrorCode.RETURN_CONFLICT, () -> returns.cancel(16L, rental, next));
    }

    @Test
    void cancellingAfterDeadlineRestoresOverdue() {
        long rental = rent(17);
        var request = returns.apply(17L, rental, null).returnRequestId();
        db.update("UPDATE rentals SET rented_at=rented_at-INTERVAL 4 DAY, due_at=due_at-INTERVAL 4 DAY WHERE id=?", rental);
        db.update("UPDATE return_requests SET requested_at=requested_at-INTERVAL 2 DAY WHERE id=?", request);
        assertEquals(0, queries.memberSummary(17L).overdueCount());
        returns.cancel(17L, rental, request);
        assertEquals(1, queries.memberSummary(17L).overdueCount());
        assertTrue(queries.memberDetail(17L, rental).overdue());
    }

    @Test
    void enforcesOwnershipRoleAndItemState() {
        long rental = rent(12);
        fails(ErrorCode.FORBIDDEN, () -> returns.apply(112L, rental, null));
        fails(ErrorCode.FORBIDDEN, () -> queries.memberDetail(112L, rental));
        fails(ErrorCode.FORBIDDEN, () -> queries.adminDetail(12L, rental));
        db.update("UPDATE items SET status='LOST' WHERE id=12");
        fails(ErrorCode.RETURN_CONFLICT, () -> returns.apply(12L, rental, null));
        db.update("UPDATE items SET status='RENTED' WHERE id=12");
        Long request = returns.apply(12L, rental, null).returnRequestId();
        fails(ErrorCode.FORBIDDEN, () -> returns.complete(12L, request, NORMAL));
        fails(ErrorCode.INVALID_INPUT, () -> returns.complete(112L, request,
                new CompleteReturnRequest(ItemStatus.LOST, "분실", null)));
    }

    @Test
    void lateRepairSeparatesInternalNotesAndPublicHistory() {
        long rental = rent(13);
        db.update("UPDATE rentals SET rented_at=rented_at-INTERVAL 5 DAY, due_at=due_at-INTERVAL 5 DAY WHERE id=?", rental);
        db.update("""
                INSERT INTO return_requests(rental_id,status,public_reason,requested_at,resolved_at,resolved_by)
                VALUES (?, 'REJECTED', '구성품 누락', UTC_TIMESTAMP(), UTC_TIMESTAMP(), 113)
                """, rental);
        var request = returns.apply(13L, rental, null);
        assertEquals(1, context.getBean(RentalMapper.class).existsOverdueRental(13L, request.requestedAt()));
        var result = returns.complete(113L, request.returnRequestId(),
                new CompleteReturnRequest(ItemStatus.REPAIR, "파손", "내부 메모"));
        var detail = queries.memberDetail(13L, rental);
        assertEquals(request.requestedAt(), detail.returnEffectiveAt());
        assertEquals(result.returnedAt(), detail.returnedAt());
        assertTrue(detail.returnEffectiveAt().isAfter(detail.dueAt()));
        assertEquals(2, detail.returnHistory().size());
        assertEquals("구성품 누락", detail.returnHistory().getFirst().publicReason());
        assertEquals("내부 메모", queries.adminDetail(113L, rental).adminNotes().getFirst().body());
        assertEquals("REPAIR", db.queryForObject("SELECT status FROM items WHERE id=13", String.class));
        assertEquals(1, db.queryForObject("""
                SELECT COUNT(*) FROM item_status_history WHERE item_id=13 AND actor_id=113
                AND from_status='RENTED' AND to_status='REPAIR' AND reason='파손' AND created_at=?
                """, Integer.class, result.returnedAt()));
    }

    @Test
    void concurrentApplicationsAndCompletionsOnlySucceedOnce() throws Exception {
        long rental = rent(14);
        race(() -> returns.apply(14L, rental, null), ErrorCode.RETURN_PENDING);
        var history = queries.memberDetail(14L, rental).returnHistory();
        assertEquals(1, history.size());
        long request = history.getFirst().returnRequestId();
        race(() -> returns.complete(114L, request, NORMAL), ErrorCode.RETURN_CONFLICT);
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM item_status_history WHERE item_id=14", Integer.class));
        service.createRental(14L, new CreateRentalRequest(14L, 1));
        fails(ErrorCode.RETURN_CONFLICT, () -> returns.complete(114L, request, NORMAL));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM rentals WHERE item_id=14 AND returned_at IS NULL", Integer.class));
    }

    @Test
    void noteFailureRollsBackAllChanges() {
        long rental = rent(15);
        var request = returns.apply(15L, rental, null);
        db.execute("ALTER TABLE return_admin_notes ADD CONSTRAINT reject_test_note CHECK (author_id <> 115)");
        try {
            var failure = assertThrows(DataAccessException.class, () -> returns.complete(115L, request.returnRequestId(),
                    new CompleteReturnRequest(ItemStatus.REPAIR, "파손", "메모")));
            assertTrue(failure.getMostSpecificCause().getMessage().contains("reject_test_note"));
            checkCounts(15, 1);
            var detail = queries.memberDetail(15L, rental);
            assertNull(detail.returnedAt());
            assertEquals(ReturnRequestStatus.PENDING, detail.returnHistory().getFirst().status());
        } finally {
            db.execute("ALTER TABLE return_admin_notes DROP CHECK reject_test_note");
        }
    }

    private void fails(ErrorCode code, Runnable action) {
        assertEquals(code, assertThrows(BusinessException.class, action::run).getErrorCode());
    }

    private void race(Runnable action, ErrorCode conflict) throws Exception {
        var start = new CyclicBarrier(2);
        Callable<Boolean> task = () -> {
            start.await(5, TimeUnit.SECONDS);
            try {
                action.run();
                return true;
            } catch (BusinessException e) {
                assertEquals(conflict, e.getErrorCode());
                return false;
            }
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(task);
            var second = pool.submit(task);
            assertNotEquals(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        }
    }
}
