package com.ssafy.bilim.rental;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import com.ssafy.bilim.rental.service.RentalValidator;
import jakarta.validation.Validation;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class RentalEligibilityTest {
    private static final LocalDateTime DUE = LocalDateTime.of(2026, 12, 18, 12, 0);
    private SqlSession session;
    private RentalMapper mapper;
    private RentalValidator validator;

    @BeforeEach
    void setUp() throws Exception {
        var db = new JdbcDataSource();
        db.setURL("jdbc:h2:mem:;MODE=MySQL");
        var config = new Configuration(new Environment("test", new JdbcTransactionFactory(), db));
        String xml = "mappers/RentalMapper.xml";
        try (var stream = Resources.getResourceAsStream(xml)) {
            new XMLMapperBuilder(stream, config, xml, config.getSqlFragments()).parse();
        }
        session = new SqlSessionFactoryBuilder().build(config).openSession();
        mapper = session.getMapper(RentalMapper.class);
        validator = new RentalValidator(mapper);
        try (var sql = session.getConnection().createStatement()) {
            sql.execute("CREATE TABLE rentals(id BIGINT AUTO_INCREMENT PRIMARY KEY, member_id BIGINT, item_id BIGINT, due_at TIMESTAMP, returned_at TIMESTAMP, rental_days INT, item_name_snapshot VARCHAR(200), management_code_snapshot VARCHAR(64), rented_at TIMESTAMP)");
            sql.execute("CREATE TABLE return_requests(rental_id BIGINT, status VARCHAR(20), requested_at TIMESTAMP)");
        }
    }

    @AfterEach
    void close() {
        if (session != null) session.close();
    }

    private void addRental(LocalDateTime due) throws Exception {
        try (var sql = session.getConnection().prepareStatement("INSERT INTO rentals (id, member_id, item_id, due_at, returned_at) VALUES (1, 10, 20, ?, NULL)")) {
            sql.setObject(1, due);
            sql.executeUpdate();
        }
    }

    private void rejects(ErrorCode code, Executable action) {
        assertEquals(code, assertThrows(BusinessException.class, action).getErrorCode());
    }

    @ParameterizedTest
    @CsvSource({"1,1,true", "1,7,true", "1,0,false", "1,8,false", "1,,false", ",1,false", "0,1,false", "-1,1,false"})
    void requestBoundaries(Long itemId, Integer days, boolean valid) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var request = new CreateRentalRequest(itemId, days);
            assertEquals(valid, factory.getValidator().validate(request).isEmpty());
        }
    }

    @Test
    void snapshotsAndDeadline() {
        var rental = new Rental(10L, 20L, 3, "우산", "A01", DUE.minusDays(3));
        assertEquals(DUE, rental.getDueAt());
        assertEquals("우산", rental.getItemNameSnapshot());
        assertEquals("A01", rental.getManagementCodeSnapshot());
        assertNull(rental.getReturnedAt());
    }

    @Test
    void activeMemberAndAvailableItemPass() {
        validator.validateMember(new Member("회원", "test@example.com", "hash"));
        validator.validateOverdue(10L);
        validator.validateItem(item(ItemStatus.AVAILABLE));
    }

    @ParameterizedTest
    @CsvSource({"MEMBER,SUSPENDED", "MEMBER,WITHDRAWN", "ADMIN,ACTIVE"})
    void rejectsIneligibleMember(MemberRole role, MemberStatus status) {
        var member = new Member("회원", "test@example.com", "hash");
        ReflectionTestUtils.setField(member, "role", role);
        ReflectionTestUtils.setField(member, "status", status);
        rejects(ErrorCode.MEMBER_NOT_RENTABLE, () -> validator.validateMember(member));
    }

    private Item item(ItemStatus status) {
        var item = new Item("우산", "생활", "", "A01", status);
        ReflectionTestUtils.setField(item, "id", 20L);
        return item;
    }

    @Test
    void missingRecords() {
        rejects(ErrorCode.INVALID_SESSION, () -> validator.validateMember(null));
        rejects(ErrorCode.ITEM_NOT_FOUND, () -> validator.validateItem(null));
    }

    @ParameterizedTest
    @EnumSource(value = ItemStatus.class, names = "AVAILABLE", mode = EnumSource.Mode.EXCLUDE)
    void rejectsUnavailableItem(ItemStatus status) {
        rejects(ErrorCode.ITEM_NOT_AVAILABLE, () -> validator.validateItem(item(status)));
    }

    @Test
    void overdueStartsAfterDeadline() throws Exception {
        addRental(DUE);
        assertEquals(0, mapper.existsOverdueRental(10L, DUE.minusSeconds(1)));
        assertEquals(0, mapper.existsOverdueRental(10L, DUE));
        assertEquals(1, mapper.existsOverdueRental(10L, DUE.plusSeconds(1)));
        assertEquals(0, mapper.existsOverdueRental(11L, DUE.plusSeconds(1)));
        assertEquals(0, mapper.existsActiveRentalByItemId(21L));
    }

    @ParameterizedTest
    @CsvSource({"PENDING,-1,0", "PENDING,0,0", "PENDING,1,1", "REJECTED,-1,1", "CANCELLED,-1,1"})
    void returnRequestDoesNotReleaseItem(String status, int seconds, int overdue) throws Exception {
        addRental(DUE);
        try (var sql = session.getConnection().prepareStatement("INSERT INTO return_requests VALUES (1, ?, ?)")) {
            sql.setString(1, status);
            sql.setObject(2, DUE.plusSeconds(seconds));
            sql.executeUpdate();
        }
        assertEquals(overdue, mapper.existsOverdueRental(10L, DUE.plusDays(1)));
        rejects(ErrorCode.ACTIVE_RENTAL_EXISTS, () -> validator.validateItem(item(ItemStatus.AVAILABLE)));
    }

    @Test
    void onlyMatchingOpenRentalCounts() throws Exception {
        addRental(LocalDateTime.now(ZoneOffset.UTC).minusDays(1));
        try (var sql = session.getConnection().createStatement()) {
            sql.execute("INSERT INTO rentals (id, member_id, item_id, due_at, returned_at) VALUES (2, 10, 21, '2025-01-01', NULL), (3, 10, 22, '2025-01-01', '2025-01-02')");
            sql.execute("INSERT INTO return_requests VALUES (2, 'PENDING', '2024-12-31')");
        }
        rejects(ErrorCode.OVERDUE_RENTAL_EXISTS, () -> validator.validateOverdue(10L));
        assertEquals(0, mapper.existsActiveRentalByItemId(22L));
        assertEquals(0, mapper.existsOverdueRental(10L, LocalDateTime.of(2025, 1, 3, 0, 0)));
    }

    @Test
    void historyUsesGeneratedRentalIdAndSuppliedValues() throws Exception {
        var rental = new Rental(10L, 20L, 3, "우산", "A01", DUE.minusDays(3));
        try (var sql = session.getConnection().createStatement()) {
            sql.execute("""
                CREATE TABLE item_status_history (
                    item_id BIGINT, from_status VARCHAR(16), to_status VARCHAR(16),
                    reason VARCHAR(1000), actor_id BIGINT, rental_id BIGINT REFERENCES rentals(id)
                )
                """);
            assertEquals(1, mapper.insertRental(rental));
            assertNotNull(rental.getId());
            assertEquals(1, mapper.insertRentalStatusHistory(
                    rental, ItemStatus.AVAILABLE, ItemStatus.RENTED, "대여 이력 테스트"));
            try (var row = sql.executeQuery("SELECT * FROM item_status_history")) {
                assertTrue(row.next());
                assertEquals(rental.getId(), row.getLong("rental_id"));
                assertEquals(20L, row.getLong("item_id"));
                assertEquals(10L, row.getLong("actor_id"));
                assertEquals("AVAILABLE", row.getString("from_status"));
                assertEquals("RENTED", row.getString("to_status"));
                assertEquals("대여 이력 테스트", row.getString("reason"));
            }
        }
    }
}
