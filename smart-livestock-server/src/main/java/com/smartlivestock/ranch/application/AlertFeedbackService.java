package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertFeedback;
import com.smartlivestock.ranch.domain.repository.AlertFeedbackRepository;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** P5-T1: idempotent customer verdict on one alert. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertFeedbackService {

    private final AlertRepository alertRepository;
    private final AlertFeedbackRepository feedbackRepository;
    private final FeedbackQualityAdjuster feedbackQualityAdjuster;

    @Transactional
    public AlertFeedback submit(Long farmId, Long alertId, Long userId,
                                String verdict, String note) {
        Alert alert = alertRepository.findById(alertId)
                .filter(a -> farmId.equals(a.getFarmId()))
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.alertNotFound"));
        String normalized = verdict == null ? "" : verdict.trim().toUpperCase(Locale.ROOT);
        if (!normalized.equals("TRUE") && !normalized.equals("FALSE")
                && !normalized.equals("UNSURE")) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.alert.feedbackInvalid");
        }
        if (userId == null) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "error.accessDenied");
        }
        AlertFeedback feedback = feedbackRepository
                .findByAlertIdAndUserId(alertId, userId)
                .orElseGet(AlertFeedback::new);
        feedback.setAlertId(alertId);
        feedback.setUserId(userId);
        feedback.setVerdict(normalized);
        feedback.setNote(note);
        AlertFeedback saved = feedbackRepository.save(feedback);
        log.info("audit.alert.feedback farmId={} alertId={} userId={} verdict={}",
                farmId, alertId, userId, normalized);
        feedbackQualityAdjuster.apply(alert.getDeviceId(), alert.getLivestockId());
        return saved;
    }
}
