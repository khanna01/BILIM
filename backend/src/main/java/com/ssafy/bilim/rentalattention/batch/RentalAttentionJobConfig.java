package com.ssafy.bilim.rentalattention.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;

@Configuration(proxyBeanMethods = false)
public class RentalAttentionJobConfig {
    static final String SNAPSHOT_AT = "snapshotAt";
    static final String DUE_SOON_HOURS = "dueSoonHours";

    @Bean
    Job rentalAttentionJob(JobRepository repository, @Qualifier("rentalAttentionStep") Step step) {
        return new JobBuilder("rentalAttentionJob", repository)
                .validator(parameters -> {
                    var at = parameters.getLocalDateTime(SNAPSHOT_AT);
                    Long hours = parameters.getLong(DUE_SOON_HOURS);
                    if (at == null || at.getNano() % 1_000 != 0) {
                        throw new InvalidJobParametersException("UTC 기준시각은 마이크로초 정밀도까지 지정해야 합니다.");
                    }
                    if (hours == null || hours <= 0 || hours > Integer.MAX_VALUE) {
                        throw new InvalidJobParametersException("반납 임박 기간은 양의 정수여야 합니다.");
                    }
                })
                .start(step)
                .build();
    }

    @Bean
    Step rentalAttentionStep(JobRepository repository, PlatformTransactionManager transactionManager,
                             RentalAttentionTasklet tasklet) {
        // 기본값 REPEATABLE READ의 INSERT ... SELECT는 읽은 대여 행을 잠가, 집계 중 대여와 반납을 기다리게 한다.
        var readCommitted = new DefaultTransactionAttribute();
        readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return new StepBuilder("rentalAttentionStep", repository)
                .tasklet(tasklet, transactionManager)
                .transactionAttribute(readCommitted)
                .build();
    }
}
