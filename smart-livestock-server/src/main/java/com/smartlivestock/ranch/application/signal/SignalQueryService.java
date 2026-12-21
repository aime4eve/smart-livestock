package com.smartlivestock.ranch.application.signal;

import com.smartlivestock.health.domain.model.HealthSnapshot;
import com.smartlivestock.health.domain.repository.HealthSnapshotRepository;
import com.smartlivestock.health.infrastructure.persistence.jpa.AnomalyScoreJpaRepository;
import com.smartlivestock.ranch.application.signal.SignalDtos.AiSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.AlertSummarySignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.DeviceSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.FenceSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.HealthMetricSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.HealthSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.LivestockSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.LivestockSignalResponse;
import com.smartlivestock.ranch.application.signal.SignalDtos.MapFenceSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.MapSignalResponse;
import com.smartlivestock.ranch.application.signal.SignalDtos.PositionSignal;
import com.smartlivestock.ranch.application.signal.SignalRevisionService.FarmSignalRevision;
import com.smartlivestock.ranch.application.signal.SignalRevisionService.MapCursor;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceLivestockCounter;
import com.smartlivestock.ranch.infrastructure.persistence.LivestockLocationSnapshotJpaRepository;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.LivestockLocationSnapshotJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SignalQueryService {

    private static final int MAX_LIVESTOCK_IDS = 200;
    private static final int MAX_MAP_LIVESTOCK = 1_000;

    // Clinical alert types allowed into the health channel. Mirrors the
    // healthTicketLivestockIds whitelist in RanchOverviewApplicationService so
    // the live frame and the overview agree: device (DEVICE_*), fence
    // (FENCE_*/ZONE_*), link and presence (RETURN_HOME) alerts have their own
    // signal channels and must not tint the animal's health status.
    private static final Set<AlertType> HEALTH_CHANNEL_TYPES = Set.of(
            AlertType.TEMPERATURE_ABNORMAL,
            AlertType.DIGESTIVE_ABNORMAL,
            AlertType.ESTRUS,
            AlertType.EPIDEMIC,
            AlertType.AI_ANOMALY,
            AlertType.CALVING_WARNING
    );

    private final SignalRevisionService revisionService;
    private final LivestockRepository livestockRepository;
    private final LivestockLocationSnapshotJpaRepository locationRepository;
    private final HealthSnapshotRepository healthSnapshotRepository;
    private final AnomalyScoreJpaRepository anomalyScoreRepository;
    private final SpringDataAlertRepository alertRepository;
    private final FenceRepository fenceRepository;
    private final IoTQueryPort ioTQueryPort;
    private final IdentityQueryPort identityQueryPort;
    private final SignalFarmAccessPolicy farmAccessPolicy;
    private final FenceLivestockCounter fenceLivestockCounter;

    @Transactional(readOnly = true)
    public LivestockSignalResponse getLivestockSignals(
            Long farmId, List<Long> requestedLivestockIds, String cursor, Long userId) {
        try {
            farmAccessPolicy.requireFarmAccess(farmId, userId);
            List<Long> livestockIds = normalizeLivestockIds(requestedLivestockIds, MAX_LIVESTOCK_IDS);
            FarmSignalRevision revision = revisionService.ensureFarm(farmId);
            long cursorRevision = parseListCursor(cursor);
            revisionService.validateListCursor(revision, cursorRevision);

            boolean initialSync = cursorRevision == 0;
            boolean changed = initialSync || cursorRevision < revision.statusRevision();
            List<LivestockSignal> items = changed
                    ? buildLivestockSignals(farmId, livestockIds, userId, revision.statusRevision())
                    : List.of();
            return new LivestockSignalResponse(
                    farmId, revision.statusRevision(), changed, items
            );
        } catch (IllegalArgumentException e) {
            throw new com.smartlivestock.shared.common.ApiException(
                    com.smartlivestock.shared.common.ErrorCode.VALIDATION_ERROR, e.getMessage());
        } catch (SignalCursorInvalidException e) {
            throw new com.smartlivestock.shared.common.ApiException(
                    com.smartlivestock.shared.common.ErrorCode.SIGNAL_CURSOR_INVALID, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public MapSignalResponse getMapSignals(
            Long farmId, String cursor, boolean includeGeometry, Long userId) {
        try {
            farmAccessPolicy.requireFarmAccess(farmId, userId);
            FarmSignalRevision revision = revisionService.ensureFarm(farmId);
            MapCursor cursorState = revisionService.validateMapCursor(revision, cursor);

            boolean statusChanged = revision.statusRevision() > cursorState.statusRevision();
            boolean positionChanged = revision.positionRevision() > cursorState.positionRevision();
            boolean fenceGeometryChanged =
                    revision.fenceGeometryRevision() > cursorState.fenceGeometryRevision();
            boolean initialStatus = cursorState.statusRevision() == 0;
            boolean initialPosition = cursorState.positionRevision() == 0;
            boolean initialGeometry = cursorState.fenceGeometryRevision() == 0;
            statusChanged = initialStatus || statusChanged;
            positionChanged = initialPosition || positionChanged;
            fenceGeometryChanged = initialGeometry || fenceGeometryChanged;
            boolean changed = statusChanged || positionChanged || fenceGeometryChanged;

            if (!changed) {
                return unchangedMapResponse(farmId, revision);
            }

            long activeLivestockCount = livestockRepository.countByFarmIdPaged(farmId);
            if (activeLivestockCount > MAX_MAP_LIVESTOCK) {
                throw new SignalMapTooLargeException(
                        "Map signal endpoint is limited to 1,000 active livestock");
            }

            List<Livestock> livestock = activeLivestock(farmId, null);
            List<Long> livestockIds = livestock.stream().map(Livestock::getId).toList();

            List<LivestockSignal> signals = statusChanged
                    ? buildLivestockSignals(farmId, livestockIds, userId, revision.statusRevision())
                    : List.of();
            List<PositionSignal> positions = positionChanged
                    ? (initialPosition
                            ? locationRepository.findByFarmId(farmId)
                            : locationRepository.findByFarmIdAndPositionRevisionGreaterThan(
                                    farmId, cursorState.positionRevision()))
                            .stream()
                            .map(this::toPositionSignal)
                            .toList()
                    : List.of();

            List<Fence> fences = statusChanged || fenceGeometryChanged
                    ? fenceRepository.findByFarmId(farmId)
                    : List.of();
            List<Alert> activeAlerts = statusChanged || fenceGeometryChanged
                    ? alertRepository.findByFarmIdAndStatus(farmId, "ACTIVE")
                            .stream().map(this::toAlert).toList()
                    : List.of();
            List<LivestockLocationSnapshotJpaEntity> snapshots =
                    statusChanged || fenceGeometryChanged
                            ? locationRepository.findByFarmId(farmId)
                            : List.of();
            boolean threeLevel = isThreeLevel(farmId);
            List<MapFenceSignal> fenceSignals = changed
                    ? buildFenceSignals(
                            fences,
                            activeAlerts,
                            snapshots,
                            fenceGeometryChanged || includeGeometry,
                            revision.fenceGeometryRevision(),
                            threeLevel
                    )
                    : List.of();

            return new MapSignalResponse(
                farmId,
                revision.statusRevision(),
                revision.positionRevision(),
                revision.fenceGeometryRevision(),
                revision.statusRevision() + ":" + revision.positionRevision() + ":"
                        + revision.fenceGeometryRevision(),
                changed,
                statusChanged,
                positionChanged,
                fenceGeometryChanged,
                fenceSignals,
                signals,
                positions
            );
        } catch (IllegalArgumentException e) {
            throw new com.smartlivestock.shared.common.ApiException(
                    com.smartlivestock.shared.common.ErrorCode.VALIDATION_ERROR, e.getMessage());
        } catch (SignalCursorInvalidException e) {
            // Same conversion as the list endpoint above: a malformed map
            // cursor is the caller's fault and must not fall through to the
            // generic 500 (issue #61).
            throw new com.smartlivestock.shared.common.ApiException(
                    com.smartlivestock.shared.common.ErrorCode.SIGNAL_CURSOR_INVALID, e.getMessage());
        } catch (SignalMapTooLargeException e) {
            throw new com.smartlivestock.shared.common.ApiException(
                    com.smartlivestock.shared.common.ErrorCode.SIGNAL_MAP_TOO_LARGE, e.getMessage());
        }
    }

    private MapSignalResponse unchangedMapResponse(Long farmId, FarmSignalRevision revision) {
        String cursor = revision.statusRevision() + ":" + revision.positionRevision() + ":"
                + revision.fenceGeometryRevision();
        return new MapSignalResponse(
                farmId,
                revision.statusRevision(),
                revision.positionRevision(),
                revision.fenceGeometryRevision(),
                cursor,
                false,
                false,
                false,
                false,
                List.of(),
                List.of(),
                List.of()
        );
    }

    private List<LivestockSignal> buildLivestockSignals(
            Long farmId, List<Long> requestedIds, Long userId, long revision) {
        List<Livestock> livestock = activeLivestock(farmId, requestedIds);
        if (livestock.isEmpty()) return List.of();

        List<Long> livestockIds = livestock.stream().map(Livestock::getId).toList();
        List<Alert> activeAlerts = alertRepository.findByFarmIdAndStatus(farmId, "ACTIVE")
                .stream().map(this::toAlert).toList();
        Map<Long, List<Alert>> alertsByLivestock = activeAlerts.stream()
                .filter(alert -> alert.getLivestockId() != null)
                .collect(java.util.stream.Collectors.groupingBy(Alert::getLivestockId));
        Map<Long, Integer> unreadCounts = unreadCountMap(farmId, userId);
        Map<Long, HealthSnapshot> snapshots = healthSnapshotRepository.findByFarmId(farmId)
                .stream()
                .collect(java.util.stream.Collectors.toMap(
                        HealthSnapshot::getLivestockId, snapshot -> snapshot, (a, b) -> a));
        Map<Long, AnomalyScoreJpaRepository.LatestScoreProjection> aiScores =
                anomalyScoreRepository.findLatestByLivestockIds(farmId, livestockIds)
                        .stream()
                        .collect(java.util.stream.Collectors.toMap(
                                AnomalyScoreJpaRepository.LatestScoreProjection::getLivestockId,
                                score -> score,
                                (a, b) -> a));
        Map<Long, List<com.smartlivestock.ranch.domain.port.dto.DeviceBrief>> devices =
                ioTQueryPort.findActiveDevicesByLivestockIds(livestockIds);
        List<Fence> fences = fenceRepository.findByFarmId(farmId);
        Map<Long, LivestockLocationSnapshotJpaEntity> locations =
                locationRepository.findByFarmId(farmId).stream()
                        .collect(java.util.stream.Collectors.toMap(
                                LivestockLocationSnapshotJpaEntity::getLivestockId,
                                snapshot -> snapshot,
                                (a, b) -> a));

        boolean threeLevel = isThreeLevel(farmId);
        return livestock.stream()
                .map(animal -> toSignal(
                        animal,
                        revision,
                        alertsByLivestock.getOrDefault(animal.getId(), List.of()),
                        unreadCounts.getOrDefault(animal.getId(), 0),
                        snapshots.get(animal.getId()),
                        aiScores.get(animal.getId()),
                        devices.getOrDefault(animal.getId(), List.of()),
                        fences,
                        locations.get(animal.getId()),
                        threeLevel
                ))
                .toList();
    }

    private boolean isThreeLevel(Long farmId) {
        return identityQueryPort.findFarmById(farmId)
                .map(FarmInfo::alertMode)
                .map("THREE_LEVEL"::equalsIgnoreCase)
                .orElse(false);
    }

    private LivestockSignal toSignal(
            Livestock livestock,
            long revision,
            List<Alert> activeAlerts,
            int unreadCount,
            HealthSnapshot snapshot,
            AnomalyScoreJpaRepository.LatestScoreProjection aiScore,
            List<com.smartlivestock.ranch.domain.port.dto.DeviceBrief> devices,
            List<Fence> fences,
            LivestockLocationSnapshotJpaEntity location,
            boolean threeLevel
    ) {
        List<String> activeTypes = activeAlerts.stream()
                .map(alert -> alert.getType().name())
                .distinct()
                .toList();
        // Health channel whitelist (clinical alerts only). RETURN_HOME is a
        // presence signal; DEVICE_*/FENCE_*/LINK_QUALITY alerts feed the
        // device/fence channels instead and must not flip healthStatus to
        // WATCH — otherwise an offline device would render a healthy animal
        // red on the map.
        List<Alert> healthAlerts = activeAlerts.stream()
                .filter(alert -> HEALTH_CHANNEL_TYPES.contains(alert.getType()))
                .toList();
        List<String> healthAlertTypes = healthAlerts.stream()
                .map(alert -> alert.getType().name())
                .distinct()
                .toList();
        boolean critical = healthAlerts.stream()
                .anyMatch(alert -> alert.getSeverity() == Severity.CRITICAL);
        boolean warning = healthAlerts.stream()
                .anyMatch(alert -> alert.getSeverity() == Severity.WARNING);

        HealthMetricSignal temp = metricSignal(
                snapshot == null ? null : snapshot.getCurrentTemp(),
                "CELSIUS",
                snapshot == null ? null : mapTemperatureStatus(snapshot.getTempStatus().name()),
                snapshot == null ? null : snapshot.getCurrentTempRecordedAt(),
                snapshot == null ? null : snapshot.getCurrentTempSource()
        );
        HealthMetricSignal motility = metricSignal(
                snapshot == null ? null : snapshot.getCurrentMotility(),
                "TIMES_PER_MINUTE",
                snapshot == null ? null : mapMotilityStatus(snapshot.getMotilityStatus().name()),
                snapshot == null ? null : snapshot.getCurrentMotilityRecordedAt(),
                snapshot == null ? null : snapshot.getCurrentMotilitySource()
        );

        String healthStatus = critical ? "CRITICAL" : warning ? "WATCH" :
                "CRITICAL".equals(temp.status()) || "CRITICAL".equals(motility.status())
                        ? "CRITICAL" : "WATCH".equals(temp.status()) || "WATCH".equals(motility.status())
                        ? "WATCH" : "NORMAL";

        boolean aiAlert = activeAlerts.stream()
                .anyMatch(alert -> "AI".equals(alert.getSource())
                        || alert.getType() == com.smartlivestock.ranch.domain.model.AlertType.AI_ANOMALY);
        Double aiScoreValue = snapshot == null ? null
                : snapshot.getAiAnomalyScore() == null ? null : snapshot.getAiAnomalyScore().doubleValue();
        String aiScoreType = snapshot == null ? null : snapshot.getAiAnomalyType();
        Instant aiScoreAt = snapshot == null ? null : snapshot.getAiAssessedAt();
        String aiStatus = aiAlert ? "ALERT"
                : aiScoreValue == null ? "NONE"
                : com.smartlivestock.health.application.service.AiHealthBands.band(aiScoreValue).equals("watch")
                ? "OBSERVE" : "NONE";
        AiSignal ai = new AiSignal(aiStatus, aiScoreValue, aiScoreType, aiScoreAt);

        GpsCoordinate position = location == null ? null : new GpsCoordinate(
                BigDecimal.valueOf(location.getLatitude()),
                BigDecimal.valueOf(location.getLongitude())
        );
        boolean insideAnyFence = position != null && fences.stream()
                .filter(Fence::isActive)
                .anyMatch(fence -> fence.contains(position));
        // Issue #78: three-level rows carry a phase. The map keeps its four
        // states; a legacy row without a phase still maps by type.
        String fenceStatus = fenceStatus(activeAlerts,
                activeTypes.contains("FENCE_BREACH"), activeTypes.contains("FENCE_APPROACH")
                        || activeTypes.contains("ZONE_APPROACH"),
                position != null && !fences.isEmpty() && !insideAnyFence, threeLevel);

        List<String> deviceFaults = activeTypes.stream()
                .filter(type -> type.equals("DEVICE_OFFLINE")
                        || type.equals("DEVICE_LOW_BATTERY")
                        || type.equals("DEVICE_TAMPER"))
                .toList();
        DeviceSignal device = new DeviceSignal(
                deviceFaults.contains("DEVICE_OFFLINE") ? "OFFLINE"
                        : deviceFaults.isEmpty() ? "NORMAL" : "FAULT",
                deviceFaults,
                devices.size()
        );

        return new LivestockSignal(
                livestock.getId(),
                livestock.getLivestockCode(),
                revision,
                new HealthSignal(
                        healthStatus,
                        healthAlertTypes,
                        new com.smartlivestock.ranch.application.signal.SignalDtos.HealthMetricsSignal(temp, motility)
                ),
                ai,
                new FenceSignal(fenceStatus, activeTypes.stream()
                        .filter(type -> type.equals("FENCE_BREACH")
                                || type.equals("FENCE_APPROACH")
                        || type.equals("ZONE_APPROACH"))
                        .toList()),
                new com.smartlivestock.ranch.application.signal.SignalDtos.PresenceSignal(
                        activeTypes.contains("RETURN_HOME") ? "RETURN_HOME" : "NORMAL",
                        activeTypes.stream().filter(type -> type.equals("RETURN_HOME")).toList()
                ),
                device,
                new AlertSummarySignal(activeAlerts.size(), unreadCount)
        );
    }

    /**
     * Four-state fence signal (issue #78): phase wins over the legacy type
     * mapping; rows without a phase keep the pre-#78 behaviour.
     */
    private static String fenceStatus(List<Alert> alerts, boolean legacyBreach,
                                      boolean legacyApproach, boolean outsideAnyFence,
                                      boolean threeLevel) {
        boolean far = false;
        boolean justLeft = false;
        boolean approaching = false;
        for (Alert alert : alerts) {
            String phase = alert.getPhase();
            if (phase == null) {
                continue;
            }
            switch (phase) {
                case "FAR" -> far = true;
                case "JUST_LEFT" -> justLeft = true;
                case "APPROACHING" -> approaching = true;
                default -> { }
            }
        }
        if (far) {
            return "FAR";
        }
        if (justLeft) {
            return "JUST_LEFT";
        }
        if (approaching) {
            return "APPROACH";
        }
        if (legacyBreach) {
            return "BREACH";
        }
        if (legacyApproach) {
            return "APPROACH";
        }
        if (threeLevel) {
            // §9.2: the geometry fallback is a LEGACY-only inference. In
            // THREE_LEVEL, no phase row means no current fence alert.
            return "NORMAL";
        }
        return outsideAnyFence ? "BREACH" : "NORMAL";
    }

    private List<MapFenceSignal> buildFenceSignals(
            List<Fence> fences,
            List<Alert> activeAlerts,
            List<LivestockLocationSnapshotJpaEntity> snapshots,
            boolean includeGeometry,
            long revision,
            boolean threeLevel
    ) {
        // Count through FenceLivestockCounter so live frames report the same
        // number as the ranch overview (GitLab issue #35): only the latest
        // fix of TRACKER-equipped livestock, inside ACTIVE fences, within
        // the freshness window. Cost is one farm-level device lookup plus
        // livestock x fences point-in-polygon tests (farm-scale numbers are
        // small, e.g. 500 fixes x 10 fences x ~30 vertices), so no caching
        // layer is added here.
        List<FenceLivestockCounter.PositionFix> fixes = trackerFixes(snapshots);
        return fences.stream()
                .map(fence -> {
                    List<String> types = activeAlerts.stream()
                            .filter(alert -> fence.getId().equals(alert.getFenceId()))
                            .map(alert -> alert.getType().name())
                            .distinct()
                            .toList();
                    int count = fenceLivestockCounter.countFixesInFence(fixes, fence);
                    List<Alert> fenceAlerts = activeAlerts.stream()
                            .filter(alert -> fence.getId().equals(alert.getFenceId()))
                            .toList();
                    return new MapFenceSignal(
                            fence.getId(),
                            fence.getName(),
                            revision,
                            fenceStatus(fenceAlerts, types.contains("FENCE_BREACH"),
                                    types.contains("FENCE_APPROACH")
                                            || types.contains("ZONE_APPROACH"), false, threeLevel),
                            types,
                            count,
                            fence.isActive(),
                            fence.getColor(),
                            fence.getFenceType(),
                            fence.getShape(),
                            fence.getVersion(),
                            includeGeometry ? fence.getVertices().stream()
                                    .map(point -> List.of(point.latitude(), point.longitude()))
                                    .toList() : null
                    );
                })
                .toList();
    }

    /**
     * Latest position of TRACKER-equipped livestock only, mapped for
     * {@link FenceLivestockCounter}. Mirrors the ranch-overview TRACKER
     * filter so both surfaces count the same population (GitLab issue #35);
     * one batched port call for all fences.
     */
    private List<FenceLivestockCounter.PositionFix> trackerFixes(
            List<LivestockLocationSnapshotJpaEntity> snapshots) {
        if (snapshots.isEmpty()) return List.of();
        List<Long> snapshotLivestockIds = snapshots.stream()
                .map(LivestockLocationSnapshotJpaEntity::getLivestockId)
                .distinct()
                .toList();
        Set<Long> trackedLivestockIds = ioTQueryPort
                .findActiveDevicesByLivestockIds(snapshotLivestockIds)
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue().stream()
                        .anyMatch(device -> "TRACKER".equals(device.deviceType())))
                .map(java.util.Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toSet());
        return snapshots.stream()
                .filter(snapshot -> trackedLivestockIds.contains(snapshot.getLivestockId()))
                .map(snapshot -> new FenceLivestockCounter.PositionFix(
                        snapshot.getLivestockId(),
                        BigDecimal.valueOf(snapshot.getLatitude()),
                        BigDecimal.valueOf(snapshot.getLongitude()),
                        snapshot.getRecordedAt()
                ))
                .toList();
    }

    private PositionSignal toPositionSignal(LivestockLocationSnapshotJpaEntity snapshot) {
        long age = Math.max(0, Duration.between(snapshot.getRecordedAt(), Instant.now()).getSeconds());
        return new PositionSignal(
                snapshot.getLivestockId(),
                snapshot.getPositionRevision(),
                BigDecimal.valueOf(snapshot.getLatitude()),
                BigDecimal.valueOf(snapshot.getLongitude()),
                snapshot.getRecordedAt(),
                age,
                locationFreshness(age),
                snapshot.getSource()
        );
    }

    private HealthMetricSignal metricSignal(
            BigDecimal rawValue, String unit, String status, Instant recordedAt, String source) {
        // A value without a backend-verified time cannot safely be shown as current.
        if (rawValue == null || recordedAt == null) {
            return new HealthMetricSignal(null, unit, "MISSING", null, null, "MISSING", null);
        }
        long age = Math.max(0, Duration.between(recordedAt, Instant.now()).getSeconds());
        String freshness = metricFreshness(age);
        return new HealthMetricSignal(
                rawValue.doubleValue(),
                unit,
                status == null ? "NORMAL" : status,
                recordedAt,
                age,
                freshness,
                normalizeMetricSource(source)
        );
    }

    private String mapTemperatureStatus(String raw) {
        return switch (raw) {
            case "ELEVATED", "FEVER" -> "WATCH";
            case "CRITICAL" -> "CRITICAL";
            default -> "NORMAL";
        };
    }

    private String mapMotilityStatus(String raw) {
        return switch (raw) {
            case "LOW" -> "WATCH";
            case "ABNORMAL" -> "CRITICAL";
            default -> "NORMAL";
        };
    }

    private String locationFreshness(long ageSeconds) {
        if (ageSeconds <= 120) return "FRESH";
        if (ageSeconds <= 600) return "DELAYED";
        return "STALE";
    }

    private String metricFreshness(long ageSeconds) {
        if (ageSeconds <= 1800) return "FRESH";
        if (ageSeconds <= 3600) return "DELAYED";
        return "STALE";
    }

    private String normalizeMetricSource(String source) {
        return source != null
                && Set.of("AGENTIC_PLATFORM", "THINGSBOARD", "DATAGEN", "HTTP", "MANUAL_IMPORT")
                .contains(source) ? source : null;
    }

    private Map<Long, Integer> unreadCountMap(Long farmId, Long userId) {
        if (userId == null) return Map.of();
        Map<Long, Integer> result = new HashMap<>();
        alertRepository.countActiveUnreadByLivestock(farmId, userId)
                .forEach(row -> result.put(row.getLivestockId(), (int) row.getCnt()));
        return result;
    }

    private List<Livestock> activeLivestock(Long farmId, List<Long> requestedIds) {
        List<Livestock> all = livestockRepository.findByFarmId(farmId);
        if (requestedIds == null || requestedIds.isEmpty()) return all;
        Set<Long> wanted = new HashSet<>(requestedIds);
        return all.stream().filter(item -> wanted.contains(item.getId())).toList();
    }

    private List<Long> normalizeLivestockIds(List<Long> requested, int limit) {
        if (requested == null || requested.isEmpty()) {
            throw new IllegalArgumentException("livestockIds is required");
        }
        List<Long> normalized = new ArrayList<>(new LinkedHashSet<>(requested));
        if (normalized.size() > limit) {
            throw new IllegalArgumentException("livestockIds is limited to " + limit);
        }
        return normalized;
    }

    private long parseListCursor(String cursor) {
        try {
            long value = Long.parseLong(cursor == null || cursor.isBlank() ? "0" : cursor);
            if (value < 0) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("cursor must be a non-negative integer", e);
        }
    }

    private Alert toAlert(com.smartlivestock.ranch.infrastructure.persistence.entity.AlertJpaEntity entity) {
        Alert alert = new Alert(
                entity.getFarmId(),
                entity.getLivestockId(),
                entity.getFenceId(),
                entity.getDeviceId(),
                com.smartlivestock.ranch.domain.model.AlertType.valueOf(entity.getType()),
                Severity.valueOf(entity.getSeverity()),
                entity.getMessage()
        );
        alert.setId(entity.getId());
        alert.setSource(entity.getSource());
        return alert;
    }
}
