package com.ssafy.bilim.admin;

import com.ssafy.bilim.rentalattention.domain.RentalAttentionSnapshot;
import com.ssafy.bilim.rentalattention.mapper.RentalAttentionMapper;
import com.ssafy.bilim.rentalattention.service.RentalAttentionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.ssafy.bilim.rentalattention.domain.AttentionType.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RentalAttentionSnapshotTest {
    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 20, 0, 0);

    @Autowired JdbcTemplate db;
    @Autowired RentalAttentionService service;
    @Autowired RentalAttentionMapper mapper;
    private RentalFixture fixture;
    private long member;

    @BeforeEach
    void setUp() {
        fixture = new RentalFixture(db, AT);
        member = fixture.member("집계 테스트");
    }

    private long rent(LocalDateTime due) {
        return fixture.rental(member, "우산", due);
    }

    private Map<Long, RentalAttentionSnapshot> rows(LocalDateTime at) {
        return mapper.findBySnapshotAt(at).stream()
                .filter(row -> db.queryForObject("SELECT member_id FROM rentals WHERE id = ?",
                        Long.class, row.rentalId()) == member)
                .collect(Collectors.toMap(RentalAttentionSnapshot::rentalId, Function.identity()));
    }

    @Test
    void includesBothEndsOfWindowAndExcludesFutureRentals() {
        long late = rent(AT.minusSeconds(1));
        long now = rent(AT);
        long end = rent(AT.plusHours(12));
        rent(AT.plusHours(12).plusSeconds(1));
        long future = rent(AT.plusHours(25));
        service.replaceSnapshot(AT, 12);
        var result = rows(AT);
        assertEquals(3, result.size());
        assertEquals(OVERDUE, result.get(late).attentionType());
        assertEquals(DUE_SOON, result.get(now).attentionType());
        assertEquals(DUE_SOON, result.get(end).attentionType());
        assertEquals(AT.plusHours(12), result.get(end).dueAtSnapshot());
        assertEquals(AT, result.get(late).evaluatedAt());
        service.replaceSnapshot(AT, 48);
        assertFalse(rows(AT).containsKey(future));
    }

    @Test
    void ignoresResolvedRequestsAndFreezesLateRequestTime() {
        var due = AT.minusHours(1);
        fixture.request(rent(due), "PENDING", due);
        fixture.request(rent(AT.plusHours(2)), "PENDING", AT);
        long late = rent(due);
        fixture.request(late, "PENDING", due.plusMinutes(5));
        long cancelled = rent(due);
        fixture.request(cancelled, "CANCELLED", due);
        long rejected = rent(due);
        fixture.request(rejected, "REJECTED", due);
        fixture.complete(rent(due), due);

        service.replaceSnapshot(AT, 24);
        var result = rows(AT);
        assertEquals(3, result.size());
        assertEquals(OVERDUE, result.get(late).attentionType());
        assertEquals(due.plusMinutes(5), result.get(late).evaluatedAt());
        assertEquals(AT, result.get(cancelled).evaluatedAt());
        assertEquals(AT, result.get(rejected).evaluatedAt());
    }

    @Test
    void rerunUsesStateAtCutoffEvenAfterLaterCompletionOrRejection() {
        var due = AT.minusHours(1);
        var later = new RentalFixture(db, AT.plusHours(2));
        later.complete(rent(due), due);
        later.request(rent(due), "REJECTED", due);
        long late = rent(due);
        later.complete(late, due.plusMinutes(1));
        long futureRequest = rent(AT.plusHours(3));
        fixture.request(futureRequest, "PENDING", AT.plusHours(1));

        service.replaceSnapshot(AT, 24);
        var result = rows(AT);
        assertEquals(2, result.size());
        assertEquals(due.plusMinutes(1), result.get(late).evaluatedAt());
        assertEquals(DUE_SOON, result.get(futureRequest).attentionType());
    }

    @Test
    void replacesOnlySelectedRunAndRejectsInvalidWindow() {
        rent(AT.plusHours(3));
        var other = AT.minusMinutes(1);
        service.replaceSnapshot(other, 24);
        service.replaceSnapshot(AT, 24);
        service.replaceSnapshot(AT, 24);
        assertEquals(1, rows(AT).size());
        assertThrows(IllegalArgumentException.class, () -> service.replaceSnapshot(AT, 0));
        assertEquals(1, rows(AT).size());
        service.replaceSnapshot(AT, 1);
        assertTrue(rows(AT).isEmpty());
        assertEquals(1, rows(other).size());
    }
}
