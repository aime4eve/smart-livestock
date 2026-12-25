package com.smartlivestock.ranch.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.command.CreateFenceCommand;
import com.smartlivestock.ranch.application.command.UpdateFenceCommand;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.dto.FenceDeletionResult;
import com.smartlivestock.ranch.application.dto.FenceDto;
import com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService;
import com.smartlivestock.ranch.application.fence.FenceAssociationService;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.application.service.FenceValidationApplicationService;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.FenceZoneRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.BufferPolygonCalculator;
import com.smartlivestock.ranch.domain.service.FenceLivestockCounter;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import com.smartlivestock.ranch.application.service.FenceGeometryValidator;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.TopologyException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class FenceApplicationService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final FenceRepository fenceRepository;
    private final AlertRepository alertRepository;
    private final FenceZoneRepository fenceZoneRepository;
    private final LivestockRepository livestockRepository;
    private final com.smartlivestock.ranch.domain.repository.SiteRepository siteRepository;
    private final BufferPolygonCalculator bufferPolygonCalculator;
    private final FenceLivestockCounter fenceLivestockCounter;
    private final SignalRevisionService signalRevisionService;
    private final FenceValidationApplicationService fenceValidationApplicationService;
    private final SignedDistanceService signedDistanceService;
    private final FenceAlertInvalidationService fenceAlertInvalidationService;
    private final FenceGeometryValidator fenceGeometryValidator;
    private final FenceAssociationService fenceAssociationService;
    private final FenceLivestockAssociationRepository fenceLivestockAssociationRepository;
    /** Task 4: deleting a fence must not leave its suppressions behind. */
    private final AlertSuppressionService suppressionService;
    private final com.smartlivestock.ranch.infrastructure.persistence.LivestockLocationSnapshotJpaRepository
            livestockLocationSnapshotRepository;
    private final com.smartlivestock.ranch.domain.port.IdentityQueryPort identityQueryPort;

    /** Persisted form shapes (NIX-410) — mirrors the front-end FenceType enum. */
    private static final List<String> VALID_SHAPES = List.of("polygon", "circle", "rectangle");
    /** Fence roles — the only values V13's fence_type column may carry. */
    private static final List<String> VALID_FENCE_ROLES = List.of("sub", "boundary");

    @Transactional
    public FenceDto createFence(CreateFenceCommand command) {
        validateVertices(command.vertices());
        fenceGeometryValidator.validateFence(command.vertices());
        Fence fence = new Fence(command.farmId(), command.name(), command.vertices(), command.color());
        if (command.fenceType() != null) {
            validateFenceRole(command.fenceType());
            fence.setFenceType(command.fenceType());
        }
        fence.setShape(command.shape() == null ? "polygon" : validateShape(command.shape()));
        fence.setGenerationMetadata(serializeGenerationMetadata(command.generationMetadata()));
        fence.setAlertOnExit(command.alertOnExit());
        // Issue #78: fences.site_id is NOT NULL; the create path used to leave
        // it null, so every POST /fences failed with a 409 (found on dev during
        // the P2 walkthrough).
        com.smartlivestock.ranch.domain.model.Site site =
                resolveSite(command.farmId(), command.siteId());
        fence.setSiteId(site.getId());
        if ("boundary".equals(fence.getFenceType()) && command.alertOnExit()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidField");
        }
        if (!"boundary".equals(fence.getFenceType())) {
            fenceRepository.findByFarmId(command.farmId()).stream()
                    .filter(existing -> existing.isActive()
                            && "boundary".equals(existing.getFenceType())
                            && site.getId().equals(existing.getSiteId()))
                    .findFirst()
                    .ifPresent(boundary -> fenceGeometryValidator
                            .requireZoneInsideBoundary(boundary.getVertices(), command.vertices()));
        }
        if ("boundary".equals(fence.getFenceType())) {
            boolean boundaryExists = fenceRepository.findByFarmId(command.farmId()).stream()
                    .anyMatch(existing -> existing.isActive()
                            && "boundary".equals(existing.getFenceType())
                            && site.getId().equals(existing.getSiteId()));
            if (boundaryExists) {
                throw new ApiException(ErrorCode.STATE_CONFLICT, "error.fence.boundaryExists");
            }
        }
        computeBufferPolygon(fence);
        Fence saved;
        try {
            saved = fenceRepository.save(fence);
        } catch (DataIntegrityViolationException e) {
            // Unique active boundary per site (uq_fences_site_boundary race).
            log.warn("Fence create rejected by a database constraint", e);
            throw new ApiException(ErrorCode.STATE_CONFLICT, "error.fence.boundaryExists");
        }
        signalRevisionService.bumpStatus(
                command.farmId(), SignalEventType.FENCE_SIGNAL_CHANGED,
                "FENCE", saved.getId());
        signalRevisionService.bumpFenceGeometry(
                command.farmId(), SignalEventType.FENCE_GEOMETRY_CHANGED,
                "FENCE", saved.getId());
        // Issue #53: batch pre-associate the animals already inside the new
        // fence (credible fixes from livestock_location_snapshots). The anti
        // fan-out rule (#78 §4.8) does not apply to creation-time
        // initialization; without it such a fence can never raise an exit
        // alert. Failures are logged, never fail the create.
        initializeAssociations(saved);
        return FenceDto.from(saved);
    }

    /**
     * Issue #53: write one association row per animal whose credible fix is
     * inside / APPROACHING the given fence. The engine reads these rows with
     * the same 7-day window as FENCE_* alerts, so stale rows expire.
     */
    private void initializeAssociations(Fence fence) {
        try {
            Map<Long, GpsCoordinate> positions = new java.util.HashMap<>();
            livestockLocationSnapshotRepository.findByFarmId(fence.getFarmId())
                    .forEach(snapshot -> positions.put(snapshot.getLivestockId(),
                            new GpsCoordinate(java.math.BigDecimal.valueOf(snapshot.getLatitude()),
                                    java.math.BigDecimal.valueOf(snapshot.getLongitude()))));
            List<Long> insideIds = fenceAssociationService.filterInsideLivestock(fence, positions);
            fenceLivestockAssociationRepository.replaceForFence(
                    fence.getFarmId(), fence.getId(), insideIds, "FENCE_CREATE_INIT");
            if (!insideIds.isEmpty()) {
                log.info("audit.fence.initAssociation fenceId={} livestockIds={}",
                        fence.getId(), insideIds);
            }
        } catch (Exception e) {
            log.warn("Fence {} association initialization failed; exits fall back "
                    + "to per-fix geometry association: {}", fence.getId(), e.toString());
        }
    }

    @Transactional(readOnly = true)
    public FenceDto getFence(Long id) {
        return getFence(id, null);
    }

    /**
     * @param livestockId optional animal whose live position feeds
     *                    {@code realtimeSignedDistanceM}; null keeps it null
     */
    @Transactional(readOnly = true)
    public FenceDto getFence(Long id, Long livestockId) {
        Fence fence = fenceRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        Livestock livestock = loadLivestock(fence.getFarmId(), livestockId);
        return FenceDto.from(fence, 0, realtimeDistance(fence, livestock));
    }

    @Transactional(readOnly = true)
    public List<FenceDto> listByFarm(Long farmId) {
        return listByFarm(farmId, null);
    }

    /**
     * @param livestockId optional animal whose live position feeds every
     *                    row's {@code realtimeSignedDistanceM}
     */
    @Transactional(readOnly = true)
    public List<FenceDto> listByFarm(Long farmId, Long livestockId) {
        List<Fence> fences = fenceRepository.findByFarmId(farmId);
        // One livestock load for all fences: count = GPS fix inside the active
        // polygon, same semantics as ranch-overview (FenceLivestockCounter).
        List<Livestock> livestockList = livestockRepository.findByFarmId(farmId);
        Livestock tracked = loadLivestock(farmId, livestockId);
        return fences.stream()
                .map(f -> FenceDto.from(f,
                        fenceLivestockCounter.countInFence(livestockList, f),
                        realtimeDistance(f, tracked)))
                .toList();
    }

    /**
     * The owning site for a new fence: an explicit site when supplied (must be
     * ACTIVE and belong to the farm), else the farm's lowest-id ACTIVE site,
     * else any site, else a freshly created fallback (pre-P4 farms).
     */
    private com.smartlivestock.ranch.domain.model.Site resolveSite(Long farmId, Long requestedSiteId) {
        if (requestedSiteId != null) {
            return siteRepository.findById(requestedSiteId)
                    .filter(site -> farmId.equals(site.getFarmId()) && site.isActive())
                    .orElseThrow(() -> new ApiException(
                            ErrorCode.VALIDATION_ERROR, "error.fence.siteNotFound"));
        }
        List<com.smartlivestock.ranch.domain.model.Site> active =
                siteRepository.findByFarmIdAndStatus(farmId, "ACTIVE");
        if (!active.isEmpty()) {
            return active.stream()
                    .min(java.util.Comparator.comparing(
                            com.smartlivestock.ranch.domain.model.Site::getId))
                    .orElseThrow();
        }
        List<com.smartlivestock.ranch.domain.model.Site> all = siteRepository.findByFarmId(farmId);
        if (!all.isEmpty()) {
            return all.stream()
                    .min(java.util.Comparator.comparing(
                            com.smartlivestock.ranch.domain.model.Site::getId))
                    .orElseThrow();
        }
        com.smartlivestock.ranch.domain.model.Site created = siteRepository.save(
                new com.smartlivestock.ranch.domain.model.Site(farmId, "默认围栏预警区域"));
        if (created == null || created.getId() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.siteRequired");
        }
        return created;
    }

    private boolean isThreeLevel(Long farmId) {
        return identityQueryPort.findFarmById(farmId)
                .map(com.smartlivestock.ranch.domain.port.dto.FarmInfo::alertMode)
                .map("THREE_LEVEL"::equalsIgnoreCase)
                .orElse(false);
    }

    private Livestock loadLivestock(Long farmId, Long livestockId) {
        if (livestockId == null) {
            return null;
        }
        return livestockRepository.findById(livestockId)
                .filter(l -> farmId == null || farmId.equals(l.getFarmId()))
                .orElse(null);
    }

    /** §10.2: live s of the animal's last credible fix; never persisted. */
    private Double realtimeDistance(Fence fence, Livestock livestock) {
        if (livestock == null
                || livestock.getLastLatitude() == null
                || livestock.getLastLongitude() == null) {
            return null;
        }
        SignedDistanceService.FenceDistance distance = signedDistanceService.evaluate(
                fence, new GpsCoordinate(livestock.getLastLatitude(), livestock.getLastLongitude()));
        if (!distance.valid()) {
            return null;
        }
        return BigDecimal.valueOf(distance.signedDistance())
                .setScale(1, java.math.RoundingMode.HALF_UP)
                .doubleValue();
    }

    @Transactional
    public FenceDto updateSite(Long farmId, Long fenceId, Long siteId, Integer expectedVersion) {
        Fence fence = fenceRepository.findById(fenceId)
                .filter(f -> farmId.equals(f.getFarmId()))
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        if (isBoundary(fence)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidField");
        }
        if (expectedVersion != null && fence.getVersion() != expectedVersion) {
            throw new ApiException(ErrorCode.STATE_CONFLICT, "error.fence.versionConflict");
        }
        com.smartlivestock.ranch.domain.model.Site target = siteRepository.findById(siteId)
                .filter(site -> farmId.equals(site.getFarmId()) && site.isActive())
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.siteNotFound"));
        fenceRepository.findByFarmId(farmId).stream()
                .filter(existing -> existing.isActive()
                        && "boundary".equals(existing.getFenceType())
                        && target.getId().equals(existing.getSiteId()))
                .findFirst()
                .ifPresent(boundary -> fenceGeometryValidator
                        .requireZoneInsideBoundary(boundary.getVertices(), fence.getVertices()));
        fence.setSiteId(target.getId());
        Fence saved = fenceRepository.save(fence);
        if (isThreeLevel(farmId)) {
            fenceAlertInvalidationService.invalidateGeometry(saved);
        }
        signalRevisionService.bumpStatus(farmId, SignalEventType.FENCE_SIGNAL_CHANGED, "FENCE", fenceId);
        signalRevisionService.bumpFenceGeometry(farmId, SignalEventType.FENCE_GEOMETRY_CHANGED, "FENCE", fenceId);
        log.info("audit.zone.siteTransfer farmId={} fenceId={} siteId={}", farmId, fenceId, siteId);
        return FenceDto.from(saved);
    }

    @Transactional
    public FenceDto updateFence(Long id, UpdateFenceCommand command) {
        validateVertices(command.vertices());
        fenceGeometryValidator.validateFence(command.vertices());
        Fence fence = fenceRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        if (isBoundary(fence)) {
            java.util.List<java.util.List<GpsCoordinate>> childZones =
                    fenceRepository.findByFarmId(fence.getFarmId()).stream()
                            .filter(zone -> !isBoundary(zone) && fence.getSiteId() != null
                                    && fence.getSiteId().equals(zone.getSiteId()))
                            .map(Fence::getVertices)
                            .toList();
            fenceGeometryValidator.requireZonesInsideBoundary(command.vertices(), childZones);
        } else {
            fenceRepository.findByFarmId(fence.getFarmId()).stream()
                    .filter(existing -> existing.isActive()
                            && "boundary".equals(existing.getFenceType())
                            && fence.getSiteId() != null
                            && fence.getSiteId().equals(existing.getSiteId()))
                    .findFirst()
                    .ifPresent(boundary -> fenceGeometryValidator
                            .requireZoneInsideBoundary(boundary.getVertices(), command.vertices()));
        }

        if (command.expectedVersion() != null && fence.getVersion() != command.expectedVersion()) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.fence.versionConflict");
        }

        fence.setName(command.name());
        fence.setVertices(command.vertices());
        fence.setColor(command.color());
        if (command.shape() != null) {
            fence.setShape(validateShape(command.shape()));
        }
        computeBufferPolygon(fence);
        try {
            Fence saved = fenceRepository.save(fence);
            signalRevisionService.bumpStatus(
                    fence.getFarmId(), SignalEventType.FENCE_SIGNAL_CHANGED,
                    "FENCE", saved.getId());
            signalRevisionService.bumpFenceGeometry(
                    fence.getFarmId(), SignalEventType.FENCE_GEOMETRY_CHANGED,
                    "FENCE", saved.getId());
            // §4.9: recompute against the current credible positions and
            // resolve only the rows the new geometry invalidates. LEGACY farms
            // keep the pre-#78 behaviour unchanged (review H2).
            if (isThreeLevel(fence.getFarmId())) {
                fenceAlertInvalidationService.invalidateGeometry(saved);
            }
            return FenceDto.from(saved);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.fence.versionConflict");
        }
    }

    @Transactional
    public FenceDto forceUpdateFence(Long id, List<GpsCoordinate> vertices,
                                      String name, String color, String shape, int version) {
        validateVertices(vertices);
        Fence fence = fenceRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        fence.setName(name);
        fence.setVertices(vertices);
        fence.setColor(color);
        if (shape != null) {
            fence.setShape(validateShape(shape));
        }
        computeBufferPolygon(fence);
        try {
            Fence saved = fenceRepository.save(fence);
            signalRevisionService.bumpStatus(
                    fence.getFarmId(), SignalEventType.FENCE_SIGNAL_CHANGED,
                    "FENCE", saved.getId());
            signalRevisionService.bumpFenceGeometry(
                    fence.getFarmId(), SignalEventType.FENCE_GEOMETRY_CHANGED,
                    "FENCE", saved.getId());
            // §4.9: recompute against the current credible positions and
            // resolve only the rows the new geometry invalidates. LEGACY farms
            // keep the pre-#78 behaviour unchanged (review H2).
            if (isThreeLevel(fence.getFarmId())) {
                fenceAlertInvalidationService.invalidateGeometry(saved);
            }
            return FenceDto.from(saved);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.fence.versionConflict");
        }
    }

    /**
     * Deletes a fence together with its zones. Alerts referencing the fence
     * would violate the FK constraint, so the caller decides their fate:
     * delete them along with the fence, or keep the rows and just detach
     * them (alerts.fence_id = NULL; rendered text carries the fence name
     * snapshot, so display is unaffected).
     *
     * <p>Validation sessions attached to the fence are aborted when they are
     * still non-terminal, so a pilot in progress can never block deletion.
     * The database detaches every remaining reference via
     * {@code ON DELETE SET NULL}; a leftover constraint is surfaced as a 409
     * instead of a 500.</p>
     *
     * @return deleted alert count plus the number of auto-aborted sessions
     */
    @Transactional
    public FenceDeletionResult deleteFence(Long id, boolean deleteAlerts) {
        Fence fence = fenceRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        if (deleteAlerts && isThreeLevel(fence.getFarmId())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.deleteAlertsNotAllowed");
        }
        String resolvedType = isBoundary(fence) ? "FENCE_DISABLED" : "ZONE_DELETED";
        if (isBoundary(fence)) {
            requireNoZones(fence);
        }
        return doDelete(fence, deleteAlerts, resolvedType);
    }

    /** P4: delete one zone; its ACTIVE rows are auto-resolved as ZONE_DELETED. */
    @Transactional
    public FenceDeletionResult deleteZone(Long id) {
        Fence fence = fenceRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        if (isBoundary(fence)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.boundary.hasZones");
        }
        return doDelete(fence, false, "ZONE_DELETED");
    }

    /** P4: delete a boundary only when it has no zones. */
    @Transactional
    public FenceDeletionResult deleteBoundary(Long id) {
        Fence fence = fenceRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        if (!isBoundary(fence)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidField");
        }
        requireNoZones(fence);
        return doDelete(fence, false, "FENCE_DISABLED");
    }

    /**
     * P4: remove a boundary and downgrade the site; zones stay.
     *
     * @return the site id the removed boundary belonged to
     */
    @Transactional
    public Long removeBoundary(Long farmId, Long fenceId) {
        Fence boundary = fenceRepository.findById(fenceId)
                .filter(f -> farmId.equals(f.getFarmId()))
                .filter(this::isBoundary)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        Long siteId = boundary.getSiteId();
        doDelete(boundary, false, "FENCE_DISABLED");
        log.info("audit.boundary.remove farmId={} siteId={} fenceId={}", farmId, siteId, fenceId);
        return siteId;
    }

    private FenceDeletionResult doDelete(Fence fence, boolean deleteAlerts, String resolvedType) {
        Long id = fence.getId();
        Long farmId = fence.getFarmId();
        int abortedSessions = fenceValidationApplicationService
                .abortSessionsForFenceDeletion(farmId, id);
        int deletedAlerts = 0;
        if (deleteAlerts) {
            alertRepository.deleteReadStatusByFenceId(id);
            deletedAlerts = alertRepository.deleteByFenceId(id);
        } else {
            if (isThreeLevel(farmId)) {
                fenceAlertInvalidationService.resolveAll(id, resolvedType);
            }
            alertRepository.clearFenceReference(id);
        }
        // Task 4: the fence is going away — its suppressions must not outlive
        // it. Both branches clear here: the legacy-ranch path never reaches
        // resolveAll, and the deleteAlerts branch removes rows outright (the
        // suppressions would otherwise dangle with no alert to key off).
        suppressionService.clearFenceScopes(id,
                AlertSuppressionService.REASON_FENCE_CHANGED);
        fenceZoneRepository.deleteByFenceId(id);
        fenceLivestockAssociationRepository.deleteByFenceId(id);
        fenceRepository.deleteById(id);
        try {
            fenceRepository.flush();
        } catch (DataIntegrityViolationException e) {
            log.warn("Fence {} still referenced after delete; aborting transaction", id, e);
            throw new ApiException(ErrorCode.STATE_CONFLICT, "error.fence.deleteBlocked");
        }
        signalRevisionService.bumpStatus(
                farmId, SignalEventType.FENCE_SIGNAL_CHANGED, "FENCE", id);
        signalRevisionService.bumpFenceGeometry(
                farmId, SignalEventType.FENCE_GEOMETRY_CHANGED, "FENCE", id);
        return new FenceDeletionResult(deletedAlerts, abortedSessions);
    }

    private void requireNoZones(Fence boundary) {
        boolean hasZones = fenceRepository.findByFarmId(boundary.getFarmId()).stream()
                .anyMatch(f -> !isBoundary(f) && boundary.getSiteId() != null
                        && boundary.getSiteId().equals(f.getSiteId()));
        if (hasZones) {
            throw new ApiException(ErrorCode.STATE_CONFLICT, "error.boundary.hasZones");
        }
    }

    private boolean isBoundary(Fence fence) {
        return "boundary".equals(fence.getFenceType());
    }

    /**
     * Pre-compute buffer polygon for the fence using JTS.
     * Uses the first vertex latitude as reference for metric projection.
     */
    private void computeBufferPolygon(Fence fence) {
        if (fence.getVertices() == null || fence.getVertices().size() < 3) return;
        BigDecimal refLat = fence.getVertices().get(0).latitude();
        try {
            List<GpsCoordinate> buffer = bufferPolygonCalculator.computeBuffer(
                    fence.getVertices(), fence.getBufferDistance(), refLat);
            fence.setBufferPolygon(buffer);
        } catch (TopologyException e) {
            // A raw GPS-derived ring can be self-intersecting; surface it as a
            // 400 validation error instead of letting JTS blow up as a 500
            // (NIX-213 defensive guard; the client envelope never produces
            // self-intersections, but manual coordinate entry can).
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceInvalidGeometry");
        }
    }

    /** NIX-213 defensive guard: a fence below 3 vertices can never contain a point. */
    private static void validateVertices(List<GpsCoordinate> vertices) {
        if (vertices == null || vertices.size() < 3) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceTooFewVertices");
        }
    }

    /** NIX-410: reject unknown shapes instead of persisting them raw. */
    private static String validateShape(String shape) {
        if (!VALID_SHAPES.contains(shape)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceInvalidShape");
        }
        return shape;
    }

    /** NIX-410: the role column is a closed domain — reject arbitrary strings. */
    private static void validateFenceRole(String fenceType) {
        if (!VALID_FENCE_ROLES.contains(fenceType)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceInvalidType");
        }
    }

    /**
     * Serialize generation metadata for storage. A serialization failure
     * must never fail fence creation: degrade to null and log a warning.
     */
    private static String serializeGenerationMetadata(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(metadata);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize fence generation metadata, storing null: {}", e.getMessage());
            return null;
        }
    }
}
