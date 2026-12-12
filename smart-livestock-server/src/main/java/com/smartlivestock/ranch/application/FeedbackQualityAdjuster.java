package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.domain.repository.AlertFeedbackRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/** P5-T6: FALSE-rate > 30% downgrades the device confidence one step. */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackQualityAdjuster {

    private final AlertFeedbackRepository feedbackRepository;
    private final DeviceGpsQualityRepository qualityRepository;

    @Transactional
    public void apply(Long deviceId) {
        if (deviceId == null) return;
        Map<String, Long> counts = feedbackRepository.countByDeviceSince(
                deviceId, Instant.now().minus(Duration.ofDays(30)));
        long yes = counts.getOrDefault("TRUE", 0L);
        long no = counts.getOrDefault("FALSE", 0L);
        long total = yes + no;
        if (total == 0 || (double) no / total <= 0.30) return;
        qualityRepository.findById(deviceId).ifPresent(quality -> {
            String current = quality.getConfidence();
            String next = switch (current == null ? "" : current) {
                case "HIGH" -> "MEDIUM";
                case "MEDIUM", "LOW", "UNCALIBRATED" -> "LOW";
                default -> "LOW";
            };
            if (!next.equals(current)) {
                quality.setConfidence(next);
                qualityRepository.save(quality);
                log.info("audit.device.qualityDowngrade deviceId={} from={} to={} falseRate={}",
                        deviceId, current, next, (double) no / total);
            }
        });
    }
}
