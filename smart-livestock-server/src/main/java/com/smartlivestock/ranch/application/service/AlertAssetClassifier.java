package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.Alert;

/**
 * REQ-LVS-002.1: the single source of truth for an alert's primary asset
 * attribution. Field-completeness order — livestockId, then fenceId, then
 * deviceId, otherwise the farm-level "herd" — deliberately ignores the alert
 * type so a fence-breach alert that carries both a livestock and a fence is
 * attributed to the livestock (it still surfaces in fence-scoped queries —
 * the workbench fence scope matches any group carrying a fence-type alert —
 * not on the primary kind).
 */
public final class AlertAssetClassifier {

    private AlertAssetClassifier() {
    }

    public static String assetKind(Alert alert) {
        if (alert.getLivestockId() != null) {
            return "livestock";
        }
        if (alert.getFenceId() != null) {
            return "fence";
        }
        if (alert.getDeviceId() != null) {
            return "device";
        }
        return "herd";
    }
}
