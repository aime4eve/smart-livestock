package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.port.HealthQueryPort;
import com.smartlivestock.ranch.domain.port.dto.DeviceBrief;
import com.smartlivestock.ranch.domain.service.HealthStatusDeriver;
import org.springframework.lang.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record LivestockDto(
        Long id,
        Long farmId,
        String livestockCode,
        String breed,
        /** Speed-ceiling profile code: CATTLE / SHEEP / HORSE / CAMEL (issue #23). */
        String species,
        String gender,
        LocalDate birthDate,
        BigDecimal weight,
        String healthStatus,
        BigDecimal lastLatitude,
        BigDecimal lastLongitude,
        Instant lastPositionAt,
        BigDecimal bodyTemp,
        String activityLevel,
        String ruminationFreq,
        List<DeviceBrief> devices,
        MarkedSource markedSource,
        Long siteId,
        String siteName
) {
    public LivestockDto {
        if (devices == null) {
            devices = List.of();
        }
    }

    /**
     * Nullable epidemic state for the detail page's mark-diseased entry
     * (plan Task 6): null = not marked, non-null = this livestock is a
     * marked suspected source with the given disease, stamp and claimed
     * contact count.
     */
    public record MarkedSource(
            String diseaseType,
            Instant markedAt,
            int contactCount
    ) {}

    public static LivestockDto from(Livestock livestock) {
        return from(livestock, null);
    }

    /**
     * NIX-198: healthStatus derives from the health snapshot (the same rules
     * the map markers use) — the static {@code health_status} column is a
     * registration default with no business writer. A null snapshot yields
     * NORMAL (never alarming), e.g. freshly saved animals on write paths.
     */
    public static LivestockDto from(Livestock livestock,
            @Nullable HealthQueryPort.LivestockHealthState health) {
        return new LivestockDto(
                livestock.getId(),
                livestock.getFarmId(),
                livestock.getLivestockCode(),
                livestock.getBreed(),
                livestock.getSpecies().name(),
                livestock.getGender(),
                livestock.getBirthDate(),
                livestock.getWeight(),
                HealthStatusDeriver.deriveHealthStatus(health),
                livestock.getLastLatitude(),
                livestock.getLastLongitude(),
                livestock.getLastPositionAt(),
                null, null, null,
                List.of(),
                null,
                livestock.getSiteId(), null
        );
    }

    /**
     * Build detail DTO enriched with latest health-snapshot data.
     */
    public static LivestockDto detail(Livestock livestock, HealthQueryPort.LivestockHealthState health) {
        BigDecimal bodyTemp = null;
        String activityLevel = null;
        String ruminationFreq = null;

        if (health != null) {
            if (health.currentTemp() != null) {
                bodyTemp = health.currentTemp().setScale(2, RoundingMode.HALF_UP);
            }
            if (health.currentMotility() != null) {
                ruminationFreq = health.currentMotility().setScale(1, RoundingMode.HALF_UP).toPlainString();
            }
            if (health.activityStatus() != null) {
                activityLevel = health.activityStatus();
            }
        }

        return new LivestockDto(
                livestock.getId(),
                livestock.getFarmId(),
                livestock.getLivestockCode(),
                livestock.getBreed(),
                livestock.getSpecies().name(),
                livestock.getGender(),
                livestock.getBirthDate(),
                livestock.getWeight(),
                HealthStatusDeriver.deriveHealthStatus(health),
                livestock.getLastLatitude(),
                livestock.getLastLongitude(),
                livestock.getLastPositionAt(),
                bodyTemp, activityLevel, ruminationFreq,
                List.of(),
                null,
                livestock.getSiteId(), null
        );
    }

    /**
     * Create a copy of the given DTO with devices populated.
     */
    public LivestockDto withDevices(List<DeviceBrief> devices) {
        return new LivestockDto(
                id, farmId, livestockCode, breed, species, gender, birthDate, weight,
                healthStatus, lastLatitude, lastLongitude, lastPositionAt,
                bodyTemp, activityLevel, ruminationFreq,
                devices != null ? devices : List.of(),
                markedSource,
                siteId, siteName
        );
    }

    /**
     * Create a copy of the given DTO with the epidemic mark state populated.
     */
    public LivestockDto withMarkedSource(HealthQueryPort.MarkedSourceState state) {
        return new LivestockDto(
                id, farmId, livestockCode, breed, species, gender, birthDate, weight,
                healthStatus, lastLatitude, lastLongitude, lastPositionAt,
                bodyTemp, activityLevel, ruminationFreq,
                devices,
                state != null
                        ? new MarkedSource(state.diseaseType(), state.markedAt(), state.contactCount())
                        : null,
                siteId, siteName
        );
    }

    /**
     * Create a copy of the given DTO with the site name resolved (issue #131);
     * callers batch-resolve names in one query to avoid N+1.
     */
    public LivestockDto withSiteName(String siteName) {
        return new LivestockDto(
                id, farmId, livestockCode, breed, species, gender, birthDate, weight,
                healthStatus, lastLatitude, lastLongitude, lastPositionAt,
                bodyTemp, activityLevel, ruminationFreq,
                devices, markedSource,
                siteId, siteName
        );
    }
}
