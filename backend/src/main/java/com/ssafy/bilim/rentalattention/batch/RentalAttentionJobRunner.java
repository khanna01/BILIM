package com.ssafy.bilim.rentalattention.batch;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static com.ssafy.bilim.rentalattention.batch.RentalAttentionJobConfig.*;

@Slf4j
@Component
public class RentalAttentionJobRunner {
    private final JobOperator operator;
    private final Job job;
    private final int dueSoonHours;

    public RentalAttentionJobRunner(JobOperator operator, @Qualifier("rentalAttentionJob") Job job,
                                    @Value("${bilim.batch.rental-attention.due-soon-hours}") int dueSoonHours) {
        this.operator = operator;
        this.job = job;
        this.dueSoonHours = dueSoonHours;
    }

    public JobExecution run(Instant cutoff) throws JobExecutionException {
        var snapshotAt = LocalDateTime.ofInstant(cutoff, ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        // 같은 UTC 기준시각은 동일 회차다. 임박 기간은 실행 기록에만 포함한다.
        var parameters = new JobParametersBuilder()
                .addLocalDateTime(SNAPSHOT_AT, snapshotAt, true)
                .addLong(DUE_SOON_HOURS, (long) dueSoonHours, false)
                .toJobParameters();

        JobExecution execution = operator.start(job, parameters);
        log.info("연체·반납 임박 집계 executionId={}, snapshotAt={} UTC, status={}, writeCount={}",
                execution.getId(), snapshotAt, execution.getStatus(),
                execution.getStepExecutions().stream().mapToLong(step -> step.getWriteCount()).sum());
        return execution;
    }
}
