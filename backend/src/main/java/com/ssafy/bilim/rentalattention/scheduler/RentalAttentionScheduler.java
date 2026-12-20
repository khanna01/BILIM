package com.ssafy.bilim.rentalattention.scheduler;

import com.ssafy.bilim.rentalattention.batch.RentalAttentionJobRunner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "bilim.batch.rental-attention", name = "enabled", havingValue = "true")
public class RentalAttentionScheduler implements SchedulingConfigurer {
    private final RentalAttentionJobRunner runner;
    private final CronTrigger trigger;

    public RentalAttentionScheduler(RentalAttentionJobRunner runner,
                                    @Value("${bilim.batch.rental-attention.cron}") String cron,
                                    @Value("${bilim.batch.rental-attention.zone}") String zone) {
        this.runner = runner;
        this.trigger = new CronTrigger(cron, ZoneId.of(zone));
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        // 실제 시작이 늦어져도 모든 서버가 같은 예정 시각을 JobInstance 식별자로 사용한다.
        // Spring은 이 작업이 끝난 뒤 다음 실행 시각을 계산한다.
        var scheduledAt = new AtomicReference<Instant>();
        registrar.addTriggerTask(() -> run(scheduledAt.get()), context -> {
            Instant next = trigger.nextExecution(context);
            scheduledAt.set(next);
            return next;
        });
    }

    private void run(Instant scheduledAt) {
        try {
            var execution = runner.run(scheduledAt);
            if (execution.getStatus() != BatchStatus.COMPLETED) {
                log.error("연체·반납 임박 정기 집계 미완료 snapshotAt={}, executionId={}, status={}",
                        scheduledAt, execution.getId(), execution.getStatus());
            }
        } catch (JobExecutionAlreadyRunningException e) {
            log.info("이미 실행 중인 연체·반납 임박 집계 건너뜀 snapshotAt={}", scheduledAt);
        } catch (JobExecutionException | RuntimeException e) {
            log.error("연체·반납 임박 정기 집계 실행 실패 snapshotAt={}", scheduledAt, e);
        }
    }
}
