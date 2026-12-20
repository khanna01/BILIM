package com.ssafy.bilim.rentalattention.scheduler;

import com.ssafy.bilim.rentalattention.batch.RentalAttentionJobRunner;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.SimpleTriggerContext;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class RentalAttentionSchedulerTest {
    private static final String PREFIX = "bilim.batch.rental-attention.";
    private final RentalAttentionJobRunner runner = mock(RentalAttentionJobRunner.class);
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withBean(RentalAttentionJobRunner.class, () -> runner)
            .withUserConfiguration(RentalAttentionScheduler.class);

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    static class Scheduling {}

    @Test
    void disabledOrAbsentDoesNotRegisterScheduler() {
        context.run(ctx -> assertThat(ctx).doesNotHaveBean(RentalAttentionScheduler.class));
        context.withPropertyValues(PREFIX + "enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(RentalAttentionScheduler.class));
        verifyNoInteractions(runner);
    }

    @Test
    void passesScheduledSeoulTimeEvenWhenExecutionIsDelayed() {
        context.withPropertyValues(PREFIX + "enabled=true", PREFIX + "cron=0 0 9 * * *",
                PREFIX + "zone=Asia/Seoul").run(ctx -> {
            var registrar = new ScheduledTaskRegistrar();
            ctx.getBean(RentalAttentionScheduler.class).configureTasks(registrar);
            var task = registrar.getTriggerTaskList().getFirst();
            var at = Instant.parse("2026-12-20T00:00:00Z");
            var times = new SimpleTriggerContext(Clock.fixed(at.minusSeconds(1), ZoneOffset.UTC));
            var result = mock(JobExecution.class);
            when(result.getStatus()).thenReturn(BatchStatus.COMPLETED);
            when(runner.run(any())).thenReturn(result);

            assertThat(task.getTrigger().nextExecution(times)).isEqualTo(at);
            task.getRunnable().run();
            verify(runner).run(at);
            times.update(at, at.plusSeconds(2), at.plusSeconds(20));
            assertThat(task.getTrigger().nextExecution(times)).isEqualTo(at.plusSeconds(86400));
        });
    }

    @Test
    void actualTimerContinuesAfterDuplicateAndFailure() throws JobExecutionException {
        var result = mock(JobExecution.class);
        when(result.getStatus()).thenReturn(BatchStatus.COMPLETED);
        when(runner.run(any())).thenThrow(new JobExecutionAlreadyRunningException("중복"))
                .thenThrow(new JobExecutionException("실패 테스트")).thenReturn(result);

        context.withUserConfiguration(Scheduling.class)
                .withPropertyValues(PREFIX + "enabled=true", PREFIX + "cron=* * * * * *", PREFIX + "zone=UTC")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(RentalAttentionScheduler.class);
                    verify(runner, timeout(6000).atLeast(3)).run(any());
                });
    }
}
