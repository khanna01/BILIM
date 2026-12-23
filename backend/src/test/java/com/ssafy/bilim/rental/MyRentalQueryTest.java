package com.ssafy.bilim.rental;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.rental.dto.RentalSummaryResponse;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.ssafy.bilim.admin.dto.RentalProgress.*;
import static org.junit.jupiter.api.Assertions.*;

class MyRentalQueryTest {
    private static final LocalDateTime DUE = LocalDateTime.of(2026, 12, 17, 3, 0);
    private static final PageQuery PAGE = new PageQuery(1, 10);
    private RentalMapper mapper;
    private JdbcTemplate db;

    @BeforeEach
    void setup() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        db = new JdbcTemplate(source);
        db.execute("""
                CREATE TABLE rentals(id BIGINT PRIMARY KEY, member_id BIGINT, item_id BIGINT,
                    item_name_snapshot VARCHAR, management_code_snapshot VARCHAR, rented_at TIMESTAMP,
                    due_at TIMESTAMP, return_effective_at TIMESTAMP, returned_at TIMESTAMP)
                """);
        db.execute("CREATE TABLE items(id BIGINT PRIMARY KEY, status VARCHAR, source_version BIGINT)");
        db.execute("CREATE TABLE item_translations(item_id BIGINT, locale VARCHAR, source_version BIGINT, state VARCHAR, name VARCHAR)");
        db.execute("CREATE TABLE return_requests(id BIGINT, rental_id BIGINT, status VARCHAR, requested_at TIMESTAMP)");
        db.update("INSERT INTO rentals VALUES(1,7,3,'우산','A',?,?,NULL,NULL),(2,8,4,'가방','B',?,?,NULL,NULL)",
                DUE.minusDays(1), DUE, DUE.minusDays(1), DUE);
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setMapperLocations(new ClassPathResource("mappers/RentalMapper.xml"));
        mapper = new SqlSessionTemplate(factory.getObject()).getMapper(RentalMapper.class);
    }

    @Test
    void currentTranslationLeavesRentalSnapshotIntact() {
        db.update("INSERT INTO items VALUES(3,'RENTED',2)");
        db.update("INSERT INTO item_translations VALUES(3,'en',2,'READY','Umbrella')");
        var row = mapper.findLocalizedRentals(7L, UNRETURNED, PAGE, DUE, "en").getFirst();
        assertEquals("Umbrella", row.translatedName());
        assertEquals("우산", row.itemName());
        db.update("UPDATE items SET source_version=3");
        assertNull(mapper.findLocalizedRentals(7L, UNRETURNED, PAGE, DUE, "en").getFirst().translatedName());
    }

    @Test
    void pendingFreezesDurationAndOnlyLateRequestsBlockRental() {
        var now = DUE.plusHours(1);
        assertFalse(mapper.findMyRentals(7L, UNRETURNED, PAGE, DUE).getFirst().overdue());
        assertEquals(1, mapper.existsOverdueRental(7L, now));
        db.update("INSERT INTO return_requests VALUES(1,1,'PENDING',?)", DUE);
        for (int seconds : new int[]{-1, 0, 1}) {
            db.update("UPDATE return_requests SET requested_at=?", DUE.plusSeconds(seconds));
            var row = mapper.findMyRentals(7L, UNRETURNED, PAGE, now).getFirst();
            assertTrue(row.returnPending());
            assertEquals(seconds > 0, row.overdue());
            assertEquals(Math.max(seconds, 0), row.overdueSeconds());
            int overdue = seconds > 0 ? 1 : 0;
            assertEquals(new RentalSummaryResponse(1, 1, overdue), mapper.summarize(7L, now));
            assertEquals(overdue, mapper.existsOverdueRental(7L, now));
        }
    }

    @Test
    void ignoresCancelledAndRejectedRequestsAndOtherMembers() {
        db.update("INSERT INTO return_requests VALUES(1,1,'CANCELLED',?),(2,1,'REJECTED',?)", DUE, DUE);
        var now = DUE.plusHours(1);
        assertEquals(new RentalSummaryResponse(1, 0, 1), mapper.summarize(7L, now));
        assertEquals(3600, mapper.findMyRentals(7L, UNRETURNED, PAGE, now).getFirst().overdueSeconds());
        assertEquals(1, mapper.countMyRentals(7L, UNRETURNED));
        assertTrue(mapper.findMyRentals(7L, UNRETURNED, new PageQuery(2, 1), now).isEmpty());
        assertEquals(new RentalSummaryResponse(0, 0, 0), mapper.summarize(9L, now));
    }

    @Test
    void completionUsesEffectiveTimeAndReleasesOverdueRestriction() {
        var now = DUE.plusHours(1);
        db.update("UPDATE rentals SET return_effective_at=?, returned_at=? WHERE id=1", DUE, now);
        assertEquals(0, mapper.countMyRentals(7L, UNRETURNED));
        assertEquals(1, mapper.countMyRentals(7L, RETURNED));
        assertFalse(mapper.findMyRentals(7L, RETURNED, PAGE, now).getFirst().returnedLate());
        db.update("UPDATE rentals SET return_effective_at=? WHERE id=1", DUE.plusSeconds(1));
        var row = mapper.findMyRentals(7L, RETURNED, PAGE, now).getFirst();
        assertTrue(row.returnedLate());
        assertFalse(row.overdue());
        assertEquals(0, mapper.existsOverdueRental(7L, now));
        assertEquals(new RentalSummaryResponse(0, 0, 0), mapper.summarize(7L, now));
    }
}
