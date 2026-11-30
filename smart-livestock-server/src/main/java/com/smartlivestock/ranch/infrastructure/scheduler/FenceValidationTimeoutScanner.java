package com.smartlivestock.ranch.infrastructure.scheduler;

import com.smartlivestock.ranch.domain.service.FenceValidationTimeoutSweeper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduler entry point for the fence-validation timeout scanner
 * (spec §6.4). All judging lives in {@link FenceValidationTimeoutSweeper};
 * this class only decides when to run it and never lets one failure kill the
 * recurring task.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceValidationTimeoutScanner {

    private final FenceValidationTimeoutSweeper sweeper;

    @Scheduled(fixedDelay = 30_000)
    public void scan() {
        try {
            int marked = sweeper.sweep(FenceValidationTimeoutSweeper.MAX_PER_ROUND);
            if (marked > 0) {
                log.info("Fence validation timeout sweep marked {} event(s) as MISS", marked);
            }
        } catch (Exception e) {
            log.error("Fence validation timeout sweep failed: {}", e.getMessage(), e);
        }
    }
}
