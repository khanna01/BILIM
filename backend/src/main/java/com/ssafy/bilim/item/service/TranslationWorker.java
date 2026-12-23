package com.ssafy.bilim.item.service;

import com.ssafy.bilim.item.service.TranslationStore.Text;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// 대여 대기열 스케줄러와 분리한다. 재시작하면 DB에 남은 PENDING부터 계속한다.
@Component
@ConditionalOnProperty(name = "bilim.translations.enabled", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class TranslationWorker {
    private final TranslationStore store;
    private final ItemTranslator translator;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

    @PostConstruct
    void start() {
        executor.scheduleWithFixedDelay(this::poll, 3, 3, TimeUnit.SECONDS);
    }

    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }

    void poll() {
        try {
            for (var job : store.next()) {
                Text result = null;
                try {
                    result = translator.translate(job.source(), job.sourceLocale(), job.locale());
                } catch (RuntimeException failure) {
                    log.warn("물품 번역 실패 id={} locale={}", job.id(), job.locale());
                }
                store.finish(job, result);
            }
        } catch (RuntimeException failure) {
            log.warn("물품 번역 작업 처리 실패: {}", failure.getClass().getSimpleName());
        }
    }
}
