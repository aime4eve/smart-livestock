package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * REQ-LVS-002.1: the four-level field-completeness attribution order
 * (livestockId -> fenceId -> deviceId -> herd) with the mixed-field rule
 * (a fence breach carrying both ids attributes to the livestock).
 */
class AlertAssetClassifierTest {

    private Alert alert(Long livestockId, Long fenceId, Long deviceId) {
        Alert alert = new Alert(1L, livestockId, fenceId, deviceId,
                AlertType.FENCE_BREACH, Severity.CRITICAL, "test");
        return alert;
    }

    @Test
    void livestockIdAloneAttributesToLivestock() {
        assertThat(AlertAssetClassifier.assetKind(alert(7L, null, null)))
                .isEqualTo("livestock");
    }

    @Test
    void fenceIdWithoutLivestockAttributesToFence() {
        assertThat(AlertAssetClassifier.assetKind(alert(null, 3L, null)))
                .isEqualTo("fence");
    }

    @Test
    void deviceIdWithoutTheOthersAttributesToDevice() {
        assertThat(AlertAssetClassifier.assetKind(alert(null, null, 9L)))
                .isEqualTo("device");
    }

    @Test
    void allFieldsEmptyAttributesToHerd() {
        assertThat(AlertAssetClassifier.assetKind(alert(null, null, null)))
                .isEqualTo("herd");
    }

    @Test
    void mixedLivestockAndFenceAttributesToLivestock() {
        // REQ-LVS-002.1: "某牛越界某围栏" carries both ids; the primary kind
        // is livestock so the alert lands in that animal's list (A2).
        assertThat(AlertAssetClassifier.assetKind(alert(7L, 3L, null)))
                .isEqualTo("livestock");
    }
}
