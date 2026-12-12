package com.smartlivestock.ranch.application;

import com.smartlivestock.iot.domain.repository.InstallationRepository;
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
    private final InstallationRepository installationRepository;

    @Transactional
    public void apply(Long deviceId, Long livestockId) {
        Long resolvedDeviceId = deviceId;
        if (resolvedDeviceId == null && livestockId != null) {
            resolvedDeviceId = installationRepository.findActiveByLivestockId(livestockId)
                    .map(com.smartlivestock.iot.domain.model.Installation::getDeviceId)
                    .orElse(null);
        }
        if (resolvedDeviceId == null) return;
        final Long qualityDeviceId = resolvedDeviceId;
        Map<String, Long> counts = feedbackRepository.countByDeviceSince(
                qualityDeviceId, Instant.now().minus(Duration.ofDays(30)));
        long yes = counts.getOrDefault("TRUE", 0L);
        long no = counts.getOrDefault("FALSE", 0L);
        long total = yes + no;
        if (total == 0 || (double) no / total <= 0.30) return;
        qualityRepository.findById(qualityDeviceId).ifPresent(quality -> {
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
                        qualityDeviceId, current, next, (double) no / total);
            }
        });
    }
}
