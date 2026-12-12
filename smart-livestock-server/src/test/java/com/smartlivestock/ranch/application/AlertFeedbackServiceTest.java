package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertFeedback;
import com.smartlivestock.ranch.domain.repository.AlertFeedbackRepository;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AlertFeedbackServiceTest {

    @Test
    void upsertsTheUserVerdict() {
        AlertRepository alerts = mock(AlertRepository.class);
        AlertFeedbackRepository feedbacks = mock(AlertFeedbackRepository.class);
        FeedbackQualityAdjuster adjuster = mock(FeedbackQualityAdjuster.class);
        AlertFeedbackService service = new AlertFeedbackService(alerts, feedbacks, adjuster);
        Alert alert = new Alert();
        alert.setId(5L);
        alert.setFarmId(1L);
        when(alerts.findById(5L)).thenReturn(Optional.of(alert));
        when(feedbacks.findByAlertIdAndUserId(5L, 9L)).thenReturn(Optional.empty());
        when(feedbacks.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AlertFeedback saved = service.submit(1L, 5L, 9L, "false", "visible");

        assertThat(saved.getVerdict()).isEqualTo("FALSE");
        assertThat(saved.getNote()).isEqualTo("visible");
    }

    @Test
    void rejectsAnUnknownVerdict() {
        AlertRepository alerts = mock(AlertRepository.class);
        AlertFeedbackRepository feedbacks = mock(AlertFeedbackRepository.class);
        FeedbackQualityAdjuster adjuster = mock(FeedbackQualityAdjuster.class);
        AlertFeedbackService service = new AlertFeedbackService(alerts, feedbacks, adjuster);
        Alert alert = new Alert();
        alert.setId(5L);
        alert.setFarmId(1L);
        when(alerts.findById(5L)).thenReturn(Optional.of(alert));

        assertThatThrownBy(() -> service.submit(1L, 5L, 9L, "MAYBE", null))
                .isInstanceOf(ApiException.class);
    }
}
