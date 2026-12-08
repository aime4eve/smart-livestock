package com.smartlivestock.ranch.application.quality;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Issue #78 P3-T2: daily roll of {@code device_gps_quality}. The cron is
 * overridable so a test/ops run can pick a different hour without a deploy.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeviceGpsQualityRecomputeScheduler {

    private final DeviceGpsQualityRecomputeService recomputeService;

    @Scheduled(cron = "${smartlivestock.gps-quality.recompute-cron:0 20 3 * * *}")
    public void recomputeDaily() {
        try {
            int devices = recomputeService.recomputeAll();
            log.info("GPS quality recompute finished for {} device(s)", devices);
        } catch (Exception e) {
            // A scheduler failure must not take the application down; the next
            // run retries idempotently.
            log.error("GPS quality recompute failed: {}", e.toString(), e);
        }
    }
}
