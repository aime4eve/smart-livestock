package com.smartlivestock.ranch.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One anchor-guided static calibration attempt (issue #141, spec v1.2 §3).
 *
 * <p>Anchor-ruler split (#141 user ruling): the {@code anchor} lat/lng is
 * the rancher's phone GPS fix and serves only as the session legality
 * gauge (50 m keep-in radius — it guards against calibrating a device
 * that has been carried away); the {@code basis} lat/lng is the session
 * frame-median device position and is the ruler every E computation is
 * measured against, which removes the phone's own ±5–15 m error.
 * {@code eP90M} is the frame-spread P90 against the basis, clamped to
 * [5, 50] m.</p>
 *
 * <p>{@code source} is the session-origin dimension (RANCHER_SESSION vs
 * ADMIN_SESSION). It is orthogonal to
 * {@link DeviceGpsQuality#getEStaticSource()}, the effective-value
 * dimension of e_static_m — do not conflate the two.</p>
 *
 * <p>Status lifecycle: {@code IN_PROGRESS} → {@code COMPLETED}
 * (&ge; 20 frames at finish) / {@code INSUFFICIENT} (finish with fewer
 * frames) / {@code ABANDONED} (left anchor radius, manual abandon, or
 * 24 h TTL lazy timeout — see {@code abortReason}).</p>
 */
public class DeviceCalibrationSession {

    private Long id;
    private Long deviceId;
    private Long farmId;
    private BigDecimal anchorLat;
    private BigDecimal anchorLng;
    /** Session frame median; written at finish, {@code null} while in progress. */
    private BigDecimal basisLat;
    private BigDecimal basisLng;
    private Instant startedAt;
    private Instant endedAt;
    /** IN_PROGRESS / COMPLETED / ABANDONED / INSUFFICIENT (DB CHECK mirrors this). */
    private String status = "IN_PROGRESS";
    private Integer frameCount = 0;
    /** Frame-spread P90 in meters, clamp [5, 50]; set at finish when COMPLETED. */
    private BigDecimal eP90M;
    /** LEFT_ANCHOR_RADIUS / FRAMES_INSUFFICIENT / MANUAL / SESSION_TIMEOUT. */
    private String abortReason;
    /** Session origin: RANCHER_SESSION / ADMIN_SESSION (see orthogonality note above). */
    private String source = "RANCHER_SESSION";
    /**
     * Event-level invalidation (lifecycle spec §1.5): set on a hardware swap /
     * firmware upgrade / location parameter change / manual ruling. A session
     * with a non-null {@code invalidatedAt} is dead for every consumer — the
     * repository's top-session query excludes it outright, so the resolver
     * falls through to CALIBRATION_POINT / P6 / MODEL_DEFAULT.
     */
    private Instant invalidatedAt;
    /** HARDWARE_SWAP / FIRMWARE_UPGRADE / LOCATION_PARAM_CHANGE / MANUAL. */
    private String invalidationReason;
    private Long createdBy;
    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public BigDecimal getAnchorLat() { return anchorLat; }
    public void setAnchorLat(BigDecimal anchorLat) { this.anchorLat = anchorLat; }

    public BigDecimal getAnchorLng() { return anchorLng; }
    public void setAnchorLng(BigDecimal anchorLng) { this.anchorLng = anchorLng; }

    public BigDecimal getBasisLat() { return basisLat; }
    public void setBasisLat(BigDecimal basisLat) { this.basisLat = basisLat; }

    public BigDecimal getBasisLng() { return basisLng; }
    public void setBasisLng(BigDecimal basisLng) { this.basisLng = basisLng; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getEndedAt() { return endedAt; }
    public void setEndedAt(Instant endedAt) { this.endedAt = endedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getFrameCount() { return frameCount; }
    public void setFrameCount(Integer frameCount) { this.frameCount = frameCount; }

    public BigDecimal getEP90M() { return eP90M; }
    public void setEP90M(BigDecimal eP90M) { this.eP90M = eP90M; }

    public String getAbortReason() { return abortReason; }
    public void setAbortReason(String abortReason) { this.abortReason = abortReason; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public Instant getInvalidatedAt() { return invalidatedAt; }
    public void setInvalidatedAt(Instant invalidatedAt) {
        this.invalidatedAt = invalidatedAt;
    }

    public String getInvalidationReason() { return invalidationReason; }
    public void setInvalidationReason(String invalidationReason) {
        this.invalidationReason = invalidationReason;
    }

    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
