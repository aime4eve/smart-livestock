package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.StationaryCandidateDto;
import com.smartlivestock.ranch.application.quality.HistoricalRestQualityProvider;
import com.smartlivestock.ranch.domain.model.StationaryFeedback;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.StationaryFeedbackRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** P5-T2/T3: farm candidates and idempotent stationary confirmation. */
@Slf4j
@Service
@RequiredArgsConstructor
public class StationaryFeedbackService {

    private final DeviceSignalPort deviceSignalPort;
    private final HistoricalRestQualityProvider historicalProvider;
    private final StationaryFeedbackRepository feedbackRepository;

    @Transactional(readOnly = true)
    public List<StationaryCandidateDto> candidates(Long farmId) {
        Instant now = Instant.now();
        return deviceSignalPort.findInstalledDeviceSignals().stream()
                .filter(signal -> farmId.equals(signal.farmId()))
                .flatMap(signal -> historicalProvider.candidates(signal.deviceId(), now)
                        .stream()
                        .map(window -> new StationaryCandidateDto(
                                signal.deviceId(),
                                signal.livestockId(),
                                signal.deviceCode(),
                                window.windowStart(),
                                window.windowEnd(),
                                window.frameCount(),
                                Math.round(window.spreadP95M() * 10.0) / 10.0)))
                .toList();
    }

    @Transactional
    public StationaryFeedback submit(Long farmId, Long userId, Long deviceId,
                                     Instant windowStart, Instant windowEnd,
                                     String verdict, String note) {
        if (deviceId == null || windowStart == null || windowEnd == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.stationary.feedbackInvalid");
        }
        if (windowStart.isAfter(windowEnd) || windowEnd.isAfter(Instant.now())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.stationary.feedbackInvalid");
        }
        String normalized = verdict == null ? "" : verdict.trim().toUpperCase(Locale.ROOT);
        if (!normalized.equals("YES") && !normalized.equals("NO")
                && !normalized.equals("UNSURE")) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.stationary.feedbackInvalid");
        }
        var signal = deviceSignalPort.findInstalledDeviceSignals().stream()
                .filter(item -> deviceId.equals(item.deviceId()))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.device.notFound"));
        if (!farmId.equals(signal.farmId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.device.notFound");
        }
        boolean knownWindow = historicalProvider.candidates(deviceId, Instant.now()).stream()
                .anyMatch(window -> window.windowStart().equals(windowStart)
                        && window.windowEnd().equals(windowEnd));
        if (!knownWindow) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.stationary.windowNotCandidate");
        }
        StationaryFeedback feedback = feedbackRepository
                .findByDeviceIdAndWindowStartAndWindowEndAndUserId(
                        deviceId, windowStart, windowEnd, userId)
                .orElseGet(StationaryFeedback::new);
        feedback.setDeviceId(deviceId);
        feedback.setLivestockId(signal.livestockId());
        feedback.setWindowStart(windowStart);
        feedback.setWindowEnd(windowEnd);
        feedback.setUserId(userId);
        feedback.setVerdict(normalized);
        feedback.setNote(note);
        StationaryFeedback saved = feedbackRepository.save(feedback);
        log.info("audit.stationary.feedback farmId={} deviceId={} userId={} verdict={}",
                farmId, deviceId, userId, normalized);
        return saved;
    }
}
