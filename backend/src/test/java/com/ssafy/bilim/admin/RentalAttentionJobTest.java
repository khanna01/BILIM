package com.ssafy.bilim.admin;

import com.ssafy.bilim.rentalattention.batch.RentalAttentionJobRunner;
import com.ssafy.bilim.rentalattention.mapper.RentalAttentionMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.ThreadLocalRandom;

import static com.ssafy.bilim.rentalattention.domain.AttentionType.DUE_SOON;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doThrow;

// JobOperator는 기존 트랜잭션 밖에서 실행해야 한다. 준비 데이터는 별도 커밋 후 직접 정리한다.
@SpringBootTest(properties = "bilim.batch.rental-attention.due-soon-hours=6")
class RentalAttentionJobTest {
    @Autowired RentalAttentionJobRunner runner;
    @Autowired JobOperator operator;
    @Autowired JobRepository repository;
    @Autowired @Qualifier("rentalAttentionJob") Job job;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate transactions;
    @MockitoSpyBean RentalAttentionMapper mapper;

    // 일반 테스트 대여보다 앞선 시각을 사용하고 재실행 시 JobInstance 충돌을 피한다.
    private final LocalDateTime at = LocalDateTime.of(2001, 1, 1, 0, 0)
            .plusSeconds(ThreadLocalRandom.current().nextInt(31_536_000))
            .withNano(ThreadLocalRandom.current().nextInt(1_000_000) * 1_000);
    private long memberId;
    private JobExecution execution;

    private long rental(int hours) {
        return transactions.execute(status -> {
            var fixture = new RentalFixture(db, at);
            if (memberId == 0) memberId = fixture.member("집계 Job 테스트");
            return fixture.rental(memberId, "우산", at.plusHours(hours));
        });
    }

    @AfterEach
    void cleanUp() {
        if (execution != null) repository.deleteJobInstance(execution.getJobInstance());
        if (memberId == 0) return;
        transactions.executeWithoutResult(status -> {
            var items = db.queryForList("SELECT item_id FROM rentals WHERE member_id=?", Long.class, memberId);
            db.update("DELETE FROM rental_attention_snapshots WHERE snapshot_at=?", at);
            db.update("DELETE FROM rentals WHERE member_id=?", memberId);
            for (long item : items) db.update("DELETE FROM items WHERE id=?", item);
            db.update("DELETE FROM members WHERE id=?", memberId);
        });
    }

    @Test
    void commitsSnapshotAndRecordsWrittenCount() throws Exception {
        var included = rental(6);
        rental(7);
        execution = runner.run(at.toInstant(ZoneOffset.UTC).plusNanos(999));

        assertEquals(BatchStatus.COMPLETED, execution.getStatus());
        assertEquals(at, execution.getJobParameters().getLocalDateTime("snapshotAt"));
        assertEquals(6L, execution.getJobParameters().getLong("dueSoonHours"));
        assertEquals(1, execution.getJobParameters().getIdentifyingParameters().size());
        var rows = mapper.findBySnapshotAt(at);
        assertEquals(1, rows.size());
        assertEquals(included, rows.getFirst().rentalId());
        assertEquals(DUE_SOON, rows.getFirst().attentionType());
        assertEquals(1L, db.queryForObject(
                "SELECT WRITE_COUNT FROM BATCH_STEP_EXECUTION WHERE JOB_EXECUTION_ID=? AND STATUS='COMPLETED'",
                Long.class, execution.getId()));
    }

    @Test
    void completesWithZeroWritesWhenNoRentalsAreDue() throws Exception {
        rental(7);
        execution = runner.run(at.toInstant(ZoneOffset.UTC));
        assertEquals(BatchStatus.COMPLETED, execution.getStatus());
        assertEquals(0, execution.getStepExecutions().iterator().next().getWriteCount());
        assertTrue(mapper.findBySnapshotAt(at).isEmpty());
    }

    @Test
    void rollsBackDeletionWhenInsertFails() throws Exception {
        rental(3);
        mapper.insertSnapshots(at, at.plusHours(6));
        var previous = mapper.findBySnapshotAt(at);
        assertEquals(1, previous.size());
        doThrow(new IllegalStateException("집계 실패 테스트")).when(mapper).insertSnapshots(at, at.plusHours(6));

        execution = runner.run(at.toInstant(ZoneOffset.UTC));

        assertEquals(BatchStatus.FAILED, execution.getStatus());
        assertEquals(previous, mapper.findBySnapshotAt(at));
    }

    @Test
    void rejectsInvalidParametersBeforeExecutingStep() {
        var invalid = new JobParametersBuilder().addLocalDateTime("snapshotAt", at)
                .addLong("dueSoonHours", 0L, false).toJobParameters();
        assertThrows(InvalidJobParametersException.class, () -> operator.start(job, invalid));
    }
}
