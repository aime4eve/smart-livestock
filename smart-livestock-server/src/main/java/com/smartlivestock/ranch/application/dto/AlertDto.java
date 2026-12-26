package com.smartlivestock.ranch.application.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.Alert;

import java.time.Instant;

public record AlertDto(
        Long id,
        Long farmId,
        Long livestockId,
        Long fenceId,
        Long deviceId,
        String deviceCode,
        String type,
        String status,
        String severity,
        String message,
        Instant occurredAt,
       boolean read,
        String resolvedType,
        Instant resolvedAt,
        // Legacy fields retained for backward compatibility
        Long acknowledgedBy,
        Instant acknowledgedAt,
        Long handledBy,
        Instant handledAt,
        String source,
        String phase,
        String alertConfidence,
        String qualitySource,
        /** Signed distance snapshot at alert creation; null for legacy rows. */
        Double signedDistanceM,
        /** Rule message key (e.g. alert.fence.zoneExit.rebased); null for legacy. */
        String messageKey,
        /**
         * Issue #154: fence display name for the detail sheet ("所在围栏").
         * Populated only by the detail endpoint (direct fence, else the
         * boundary fence of the livestock's site); null elsewhere.
         */
        String fenceName
) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static AlertDto from(Alert alert) {
        return from(alert, alert.getMessage());
    }

    public static AlertDto from(Alert alert, String message) {
        return from(alert, message, null);
    }

    /**
     * @param deviceCode resolved device serial for device-originated alerts
     *                   (null when the caller did not enrich, or the alert
     *                   has no deviceId)
     * @param occurredAt alias of the alert's creation time, fed to the
     *                   clients' "occurred at" display
     */
    public static AlertDto from(Alert alert, String message, String deviceCode) {
        return new AlertDto(
                alert.getId(),
                alert.getFarmId(),
                alert.getLivestockId(),
                alert.getFenceId(),
                alert.getDeviceId(),
                deviceCode,
                alert.getType().name(),
                alert.getStatus().name(),
                alert.getSeverity().name(),
                message,
                alert.getCreatedAt(),
                false, // read status is populated separately via alert_read_status join
                alert.getResolvedType(),
                alert.getResolvedAt(),
                alert.getAcknowledgedBy(),
                alert.getAcknowledgedAt(),
                alert.getHandledBy(),
                alert.getHandledAt(),
                alert.getSource(),
                alert.getPhase(),
                alert.getConfidence(),
                alert.getQualitySource(),
                signedDistance(alert.getMessageArgs()),
                alert.getMessageKey(),
                null // fenceName is resolved per-alert by AlertFenceNameResolver (detail endpoint only)
        );
    }

    public AlertDto withRead(boolean read) {
        return new AlertDto(
                id, farmId, livestockId, fenceId, deviceId, deviceCode,
                type, status, severity, message, occurredAt,
                read, resolvedType, resolvedAt,
                acknowledgedBy, acknowledgedAt, handledBy, handledAt, source,
                phase, alertConfidence, qualitySource, signedDistanceM, messageKey,
                fenceName
        );
    }

    /** Detail-only enrichment (#154): attaches the resolved fence display name. */
    public AlertDto withFenceName(String name) {
        return new AlertDto(
                id, farmId, livestockId, fenceId, deviceId, deviceCode,
                type, status, severity, message, occurredAt,
                read, resolvedType, resolvedAt,
                acknowledgedBy, acknowledgedAt, handledBy, handledAt, source,
                phase, alertConfidence, qualitySource, signedDistanceM, messageKey,
                name
        );
    }

    /**
     * §10.2: the engine writes the signed-distance snapshot as the fifth
     * {@code message_args} element. Legacy alerts have four args → null.
     */
    private static Double signedDistance(String messageArgs) {
        if (messageArgs == null || messageArgs.isBlank()) {
            return null;
        }
        try {
            JsonNode root = MAPPER.readTree(messageArgs);
            if (!root.isArray() || root.size() < 5) {
                return null;
            }
            JsonNode node = root.get(4);
            if (node.isNumber()) {
                return node.asDouble();
            }
            if (node.isTextual()) {
                return Double.parseDouble(node.asText());
            }
        } catch (Exception ignored) {
            // Malformed snapshot must not break the alert list.
        }
        return null;
    }
}
