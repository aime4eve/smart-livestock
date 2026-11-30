package com.smartlivestock.ranch.infrastructure.scheduler;

import com.smartlivestock.ranch.application.service.FenceValidationApplicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Hourly sweeper for orphan fence-validation sessions (DRAFT/READY older
 * than 24h — the wizard was abandoned mid-way). Never lets one failure kill
 * the recurring task.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceValidationOrphanSweeper {

    private final FenceValidationApplicationService applicationService;

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 600_000)
    public void sweep() {
        try {
            int cleaned = applicationService.cleanupOrphanSessions();
            if (cleaned > 0) {
                log.info("Fence validation orphan sweep aborted {} session(s)", cleaned);
            }
        } catch (Exception e) {
            log.error("Fence validation orphan sweep failed: {}", e.getMessage(), e);
        }
    }
}
