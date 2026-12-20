package com.ssafy.bilim.rentalattention.batch;

import com.ssafy.bilim.rentalattention.service.RentalAttentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import static com.ssafy.bilim.rentalattention.batch.RentalAttentionJobConfig.*;

@Component
@RequiredArgsConstructor
public class RentalAttentionTasklet implements Tasklet {
    private final RentalAttentionService service;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext context) {
        var parameters = contribution.getStepExecution().getJobParameters();
        var snapshotAt = parameters.getLocalDateTime(SNAPSHOT_AT);
        int hours = Math.toIntExact(parameters.getLong(DUE_SOON_HOURS));

        // 삭제와 재삽입은 같은 Step 트랜잭션에서 실행한다. 실패는 Batch에 그대로 전달한다.
        int inserted = service.replaceSnapshot(snapshotAt, hours);
        contribution.incrementWriteCount(inserted);
        return RepeatStatus.FINISHED;
    }
}
