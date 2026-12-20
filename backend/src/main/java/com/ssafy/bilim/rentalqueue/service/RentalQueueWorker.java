package com.ssafy.bilim.rentalqueue.service;

import com.ssafy.bilim.rentalqueue.mapper.RentalQueueMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 기다리는 접수를 주기적으로 찾아 처리한다.
// 할 일을 메모리에 두지 않고 매번 DB에서 찾으므로, 서버가 다시 시작돼도 남은 접수를 이어서 처리한다.
@Slf4j
@Component
@RequiredArgsConstructor
public class RentalQueueWorker {

    private final RentalQueueMapper rentalQueueMapper;
    private final RentalQueueProcessor rentalQueueProcessor;

    @Scheduled(fixedDelayString = "${bilim.rental-queue.poll-delay-ms}")
    public void processWaiting() {
        for (Long itemId : rentalQueueMapper.findWaitingItemIds()) {
            try {
                while (rentalQueueProcessor.processNext(itemId)) {
                    // 이 물품의 다음 접수로 이어 간다.
                }
            } catch (RuntimeException e) {
                // 한 물품의 오류가 다른 물품을 막지 않게 한다. 접수는 WAITING으로 남아 다음 주기에 다시 처리된다.
                log.error("대기열 처리 실패 (itemId={})", itemId, e);
            }
        }
    }
}
