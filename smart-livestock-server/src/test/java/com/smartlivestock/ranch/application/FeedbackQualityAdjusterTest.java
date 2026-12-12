package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.AlertFeedbackRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FeedbackQualityAdjusterTest {

    @Test
    void downgradesConfidenceWhenFalseRateExceedsThirtyPercent() {
        AlertFeedbackRepository feedbacks = mock(AlertFeedbackRepository.class);
        DeviceGpsQualityRepository qualityRepo = mock(DeviceGpsQualityRepository.class);
        InstallationRepository installations = mock(InstallationRepository.class);
        FeedbackQualityAdjuster adjuster = new FeedbackQualityAdjuster(feedbacks, qualityRepo, installations);

        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(11L);
        quality.setConfidence("HIGH");
        when(feedbacks.countByDeviceSince(any(), any()))
                .thenReturn(Map.of("TRUE", 2L, "FALSE", 2L));
        when(qualityRepo.findById(11L)).thenReturn(Optional.of(quality));
        when(qualityRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        adjuster.apply(11L, null);

        assertThat(quality.getConfidence()).isEqualTo("MEDIUM");
    }
}
