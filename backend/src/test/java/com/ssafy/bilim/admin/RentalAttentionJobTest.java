package com.ssafy.bilim.admin;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.rental.service.RentalValidator;
import com.ssafy.bilim.rentalattention.batch.RentalAttentionJobRunner;
import com.ssafy.bilim.rentalattention.mapper.RentalAttentionMapper;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import static com.ssafy.bilim.rentalattention.domain.AttentionType.DUE_SOON;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// JobOperator는 기존 트랜잭션 밖에서 실행해야 한다. 준비 데이터는 별도 커밋 후 직접 정리한다.
@SpringBootTest(properties = {"bilim.batch.rental-attention.due-soon-hours=6",
        "bilim.batch.rental-attention.enabled=false"})
class RentalAttentionJobTest {
    @Autowired RentalAttentionJobRunner runner;
    @Autowired JobOperator operator;
    @Autowired JobRepository repository;
    @Autowired @Qualifier("rentalAttentionJob") Job job;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate transactions;
    @Autowired SqlSession sqlSession;
    @MockitoSpyBean RentalAttentionMapper mapper;

    // 일반 테스트 대여보다 앞선 시각을 사용하고 재실행 시 JobInstance 충돌을 피한다.
    private LocalDateTime at = LocalDateTime.of(2001, 1, 1, 0, 0)
            .plusSeconds(ThreadLocalRandom.current().nextInt(31_536_000))
            .withNano(ThreadLocalRandom.current().nextInt(1_000_000) * 1_000);
    private long memberId;
    private JobExecution execution;
    private JobExecution replacement;

    private long rental(int hours) {
        return transactions.execute(status -> {
            var fixture = new RentalFixture(db, at);
            if (memberId == 0) memberId = fixture.member("집계 Job 테스트");
            return fixture.rental(memberId, "우산", at.plusHours(hours));
        });
    }

    @AfterEach
    void cleanUp() {
        if (replacement != null) repository.deleteJobInstance(replacement.getJobInstance());
        if (execution != null) repository.deleteJobInstance(execution.getJobInstance());
        if (memberId == 0) return;
        transactions.executeWithoutResult(status -> {
            var items = db.queryForList("SELECT item_id FROM rentals WHERE member_id=?", Long.class, memberId);
            db.update("DELETE FROM rental_attention_snapshots WHERE snapshot_at=?", at);
            db.update("DELETE FROM return_requests WHERE rental_id IN (SELECT id FROM rentals WHERE member_id=?)",
                    memberId);
            db.update("DELETE FROM rentals WHERE member_id=?", memberId);
            for (long item : items) db.update("DELETE FROM items WHERE id=?", item);
            db.update("DELETE FROM members WHERE id=?", memberId);
        });
    }

    @Test
    void regeneratedSnapshotRemainsVisibleAfterLiveRestrictionIsLifted(
            @Autowired WebApplicationContext context, @Autowired RentalValidator validator) throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("admin").roles("ADMIN");
        var path = "/api/v1/admin/rental-attention";
        long rentalId = rental(-1);
        execution = runner.run(at.toInstant(ZoneOffset.UTC));
        assertEquals(BatchStatus.COMPLETED, execution.getStatus());
        var error = assertThrows(BusinessException.class, () -> validator.validateOverdue(memberId));
        assertEquals(ErrorCode.OVERDUE_RENTAL_EXISTS, error.getErrorCode());

        // 집계 이후의 반납 완료를 재현한다. 기준시각에는 여전히 미반납이었다.
        transactions.executeWithoutResult(tx ->
                new RentalFixture(db, at.plusHours(2)).complete(rentalId, at.plusHours(1)));
        replacement = runner.regenerate(execution.getId());
        assertEquals(BatchStatus.COMPLETED, replacement.getStatus());
        assertDoesNotThrow(() -> validator.validateOverdue(memberId));

        String cutoff = at.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        mvc.perform(get(path + "/summary").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshotAt").value(cutoff))
                .andExpect(jsonPath("$.dueSoonHours").value(6))
                .andExpect(jsonPath("$.overdueCount").value(1))
                .andExpect(jsonPath("$.dueSoonCount").value(0));
        mvc.perform(get(path).param("type", "OVERDUE").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshotAt").value(cutoff))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].rentalId").value(rentalId))
                .andExpect(jsonPath("$.items[0].attentionType").value("OVERDUE"));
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
    void repeatedRunKeepsCompletedSnapshotAndRegenerationReplacesItOnlyOnce() throws Exception {
        rental(3);
        var cutoff = at.toInstant(ZoneOffset.UTC);
        execution = runner.run(cutoff);
        var original = mapper.findBySnapshotAt(at);
        assertEquals(1, original.size());
        rental(4);
        assertEquals(execution.getId(), runner.run(cutoff.plusNanos(999)).getId());
        assertEquals(original, mapper.findBySnapshotAt(at));

        replacement = runner.regenerate(execution.getId());
        assertEquals(BatchStatus.COMPLETED, replacement.getStatus());
        assertNotEquals(execution.getJobInstanceId(), replacement.getJobInstanceId());
        var regenerated = mapper.findBySnapshotAt(at);
        assertEquals(2, regenerated.size());
        assertEquals(replacement.getId(), runner.regenerate(execution.getId()).getId());
        assertEquals(regenerated, mapper.findBySnapshotAt(at));
    }

    @Test
    void restartsFailedInstanceWithItsOriginalWindow() throws Exception {
        rental(5);
        var parameters = new JobParametersBuilder().addLocalDateTime("snapshotAt", at)
                .addLong("dueSoonHours", 4L, false).toJobParameters();
        doThrow(new IllegalStateException("첫 시도 실패")).when(mapper).insertSnapshots(at, at.plusHours(4));
        execution = operator.start(job, parameters);
        assertEquals(BatchStatus.FAILED, execution.getStatus());
        assertThrows(JobRestartException.class, () -> runner.regenerate(execution.getId()));
        reset(mapper);

        var restarted = runner.run(at.toInstant(ZoneOffset.UTC));
        assertEquals(BatchStatus.COMPLETED, restarted.getStatus());
        assertEquals(execution.getJobInstanceId(), restarted.getJobInstanceId());
        assertNotEquals(execution.getId(), restarted.getId());
        assertEquals(4L, restarted.getJobParameters().getLong("dueSoonHours"));
        assertTrue(mapper.findBySnapshotAt(at).isEmpty());
    }

    @Test
    void blocksConcurrentLaunchAndReleasesLockAfterFailedRegeneration() throws Exception {
        rental(2);
        var cutoff = at.toInstant(ZoneOffset.UTC);
        execution = runner.run(cutoff);
        var original = mapper.findBySnapshotAt(at);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        doAnswer(invocation -> {
            entered.countDown();
            if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("대기 시간 초과");
            throw new IllegalStateException("재집계 실패 테스트");
        }).when(mapper).insertSnapshots(at, at.plusHours(6));

        try (var pool = Executors.newSingleThreadExecutor()) {
            var first = pool.submit(() -> runner.regenerate(execution.getId()));
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                assertThrows(JobExecutionAlreadyRunningException.class, () -> runner.run(cutoff));
                assertThrows(JobExecutionAlreadyRunningException.class, () -> runner.regenerate(execution.getId()));
            } finally {
                release.countDown();
                replacement = first.get(10, TimeUnit.SECONDS);
            }
        }
        assertEquals(BatchStatus.FAILED, replacement.getStatus());
        assertEquals(original, mapper.findBySnapshotAt(at));
        reset(mapper);
        var retry = runner.regenerate(execution.getId());
        assertEquals(BatchStatus.COMPLETED, retry.getStatus());
        assertEquals(replacement.getJobInstanceId(), retry.getJobInstanceId());
        assertEquals(1, mapper.findBySnapshotAt(at).size());
    }

    // 매일 한국 09:00 실행의 기준시각은 초와 소수 초가 모두 0이다.
    @Test
    void summaryFindsSnapshotTakenExactlyOnTheHour(@Autowired WebApplicationContext context) throws Exception {
        at = at.truncatedTo(ChronoUnit.DAYS);
        rental(6);
        execution = runner.run(at.toInstant(ZoneOffset.UTC));
        assertEquals(BatchStatus.COMPLETED, execution.getStatus());

        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(get("/api/v1/admin/rental-attention/summary").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshotAt").value(at.toLocalDate() + "T00:00:00"))
                .andExpect(jsonPath("$.dueSoonCount").value(1));
    }

    @Test
    void newRentalDoesNotWaitForRunningSnapshot() throws Exception {
        rental(6);
        runWhileOtherConnection(fixture -> fixture.rental(memberId, "새 대여", at.plusDays(1)));
    }

    @Test
    void returnOutsideSnapshotDoesNotWaitForRunningSnapshot() throws Exception {
        rental(6);
        long outside = rental(7);
        runWhileOtherConnection(fixture -> fixture.complete(outside, at));
    }

    // 집계가 커밋되기 전에 다른 연결에서 쓴다. 잠금을 기다리면 3초 뒤 취소되어 집계가 FAILED로 끝난다.
    private void runWhileOtherConnection(Consumer<RentalFixture> write) throws Exception {
        var other = new TransactionTemplate(transactions.getTransactionManager());
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        other.setTimeout(3);
        var written = new AtomicBoolean();
        doAnswer(invocation -> {
            int inserted = sqlSession.getMapper(RentalAttentionMapper.class).insertSnapshots(at, at.plusHours(6));
            other.executeWithoutResult(tx -> {
                tx.setRollbackOnly();
                write.accept(new RentalFixture(db, at.plusMinutes(1)));
                written.set(true);
            });
            return inserted;
        }).when(mapper).insertSnapshots(at, at.plusHours(6));

        execution = runner.run(at.toInstant(ZoneOffset.UTC));

        assertEquals(BatchStatus.COMPLETED, execution.getStatus(),
                () -> "집계 중 쓰기 실패: " + execution.getAllFailureExceptions());
        assertTrue(written.get());
        assertEquals(1, mapper.findBySnapshotAt(at).size());
    }

    @Test
    void rejectsInvalidParametersBeforeExecutingStep() {
        var invalid = new JobParametersBuilder().addLocalDateTime("snapshotAt", at)
                .addLong("dueSoonHours", 0L, false).toJobParameters();
        assertThrows(InvalidJobParametersException.class, () -> operator.start(job, invalid));
    }
}
