package com.ssafy.bilim.rentalattention.batch;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.batch.core.repository.JobRepository;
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
    private final JobRepository repository;
    private final RentalAttentionRunLock runLock;
    private final Job job;
    private final int dueSoonHours;

    public RentalAttentionJobRunner(JobOperator operator, JobRepository repository,
                                    RentalAttentionRunLock runLock, @Qualifier("rentalAttentionJob") Job job,
                                    @Value("${bilim.batch.rental-attention.due-soon-hours}") int dueSoonHours) {
        this.operator = operator;
        this.repository = repository;
        this.runLock = runLock;
        this.job = job;
        this.dueSoonHours = dueSoonHours;
    }

    public JobExecution run(Instant cutoff) throws JobExecutionException {
        var snapshotAt = LocalDateTime.ofInstant(cutoff, ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        return launch(snapshotAt, null);
    }

    // 완료된 실행 하나당 후속 재집계는 하나만 허용한다. 같은 요청을 다시 보내도 새 회차가 생기지 않는다.
    public JobExecution regenerate(long completedExecutionId) throws JobExecutionException {
        var source = repository.getJobExecution(completedExecutionId);
        if (source == null || !job.getName().equals(source.getJobInstance().getJobName())
                || source.getStatus() != BatchStatus.COMPLETED) {
            throw new JobRestartException("완료된 연체·반납 임박 집계 실행 ID가 필요합니다.");
        }
        return launch(source.getJobParameters().getLocalDateTime(SNAPSHOT_AT), completedExecutionId);
    }

    private JobExecution launch(LocalDateTime at, Long sourceId) throws JobExecutionException {
        var builder = new JobParametersBuilder()
                .addLocalDateTime(SNAPSHOT_AT, at, true)
                .addLong(DUE_SOON_HOURS, (long) dueSoonHours, false);
        if (sourceId != null) {
            builder.addLong("sourceExecutionId", sourceId, true);
        }
        var parameters = builder.toJobParameters();
        return runLock.withLock(at, () -> startOrResume(parameters));
    }

    private JobExecution startOrResume(JobParameters parameters) throws JobExecutionException {
        var previous = repository.getLastJobExecution(job.getName(), parameters);
        if (previous != null) {
            switch (previous.getStatus()) {
                case COMPLETED -> {
                    log.info("이미 완료된 연체·반납 임박 집계 executionId={}", previous.getId());
                    return previous;
                }
                case FAILED, STOPPED -> {
                    // 재시작 시 운영 설정이 바뀌었더라도 최초 실행의 임박 기간을 사용한다.
                    parameters = previous.getJobParameters();
                }
                case STARTING, STARTED, STOPPING ->
                        throw new JobExecutionAlreadyRunningException("집계 실행 중: " + previous.getId());
                default -> throw new JobRestartException("재시작할 수 없는 집계 상태: " + previous.getStatus());
            }
        }

        JobExecution execution = operator.start(job, parameters);
        log.info("연체·반납 임박 집계 executionId={}, snapshotAt={} UTC, status={}, writeCount={}",
                execution.getId(), parameters.getLocalDateTime(SNAPSHOT_AT), execution.getStatus(),
                execution.getStepExecutions().stream().mapToLong(step -> step.getWriteCount()).sum());
        return execution;
    }
}
