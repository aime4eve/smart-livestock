package com.smartlivestock.ranch.domain.model;

import com.smartlivestock.shared.domain.AggregateRoot;
import com.smartlivestock.shared.domain.LivestockSpecies;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Livestock aggregate root representing an animal on a farm.
 */
public class Livestock extends AggregateRoot {

    private Long farmId;
    private Long siteId;
    private String livestockCode;
    private String breed;
    private String gender;
    private LocalDate birthDate;
    private BigDecimal weight;
    /**
     * @deprecated 以 PhysiologyQueryPort/告警为准（NIX-256）；仅注册默认，无业务写入口
     */
    private HealthStatus healthStatus;
    private BigDecimal lastLatitude;
    private BigDecimal lastLongitude;
    private Instant lastPositionAt;
    /** Speed-ceiling profile for movement evaluation; CATTLE unless set. */
    private LivestockSpecies species = LivestockSpecies.CATTLE;
    /** Fence-alert movement state machine (issue #23); written only by GpsLogEventConsumer. */
    private MovementState movementState = MovementState.NORMAL;
    /**
     * Raw latest processed fix (always advances), kept apart from the credible
     * position above, which stops advancing on a drift fix.
     */
    private BigDecimal lastFixLatitude;
    private BigDecimal lastFixLongitude;
    private Instant lastFixAt;
    /** Consecutive drift fixes (issue #23); reset by any trusted fix. */
    private int driftStreak;
    /** Compass bearing of the latest drift step; null while not drifting. */
    private Double driftPrevBearing;

    public Livestock() {
        this.healthStatus = HealthStatus.HEALTHY;
    }

    public Livestock(Long farmId, String livestockCode, String breed,
                     String gender, LocalDate birthDate, BigDecimal weight) {
        this.farmId = farmId;
        this.livestockCode = livestockCode;
        this.breed = breed;
        this.gender = gender;
        this.birthDate = birthDate;
        this.weight = weight;
        this.healthStatus = HealthStatus.HEALTHY;
    }

    /**
     * Update the last known GPS position of this livestock.
     */
   public void updatePosition(BigDecimal latitude, BigDecimal longitude) {
       this.lastLatitude = latitude;
       this.lastLongitude = longitude;
       this.lastPositionAt = Instant.now();
   }

   public void updatePosition(BigDecimal latitude, BigDecimal longitude, Instant positionAt) {
       this.lastLatitude = latitude;
       this.lastLongitude = longitude;
       this.lastPositionAt = positionAt != null ? positionAt : Instant.now();
   }

    /**
     * Update editable livestock info fields.
     */
    public void updateInfo(String livestockCode, String breed, String gender,
                           LocalDate birthDate, BigDecimal weight) {
        this.livestockCode = livestockCode;
        this.breed = breed;
        this.gender = gender;
        this.birthDate = birthDate;
        this.weight = weight;
    }

   public void markWarning() {
        this.healthStatus = HealthStatus.WARNING;
    }

    public void markCritical() {
        this.healthStatus = HealthStatus.CRITICAL;
    }

    public void markHealthy() {
        this.healthStatus = HealthStatus.HEALTHY;
    }

    // --- Getters and Setters ---

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getLivestockCode() { return livestockCode; }
    public void setLivestockCode(String livestockCode) { this.livestockCode = livestockCode; }

    public String getBreed() { return breed; }
    public void setBreed(String breed) { this.breed = breed; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }

    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }

    public HealthStatus getHealthStatus() { return healthStatus; }
    public void setHealthStatus(HealthStatus healthStatus) { this.healthStatus = healthStatus; }

    public BigDecimal getLastLatitude() { return lastLatitude; }

    public BigDecimal getLastLongitude() { return lastLongitude; }

    public Instant getLastPositionAt() { return lastPositionAt; }

    /**
     * Reconstitute last known position from persistence.
     */
    public void reconstitutePosition(BigDecimal latitude, BigDecimal longitude, Instant positionAt) {
        this.lastLatitude = latitude;
        this.lastLongitude = longitude;
        this.lastPositionAt = positionAt;
    }

    public LivestockSpecies getSpecies() { return species; }
    public void setSpecies(LivestockSpecies species) { if (species != null) this.species = species; }

    public MovementState getMovementState() { return movementState; }
    public void setMovementState(MovementState movementState) { if (movementState != null) this.movementState = movementState; }

    public BigDecimal getLastFixLatitude() { return lastFixLatitude; }
    public BigDecimal getLastFixLongitude() { return lastFixLongitude; }
    public Instant getLastFixAt() { return lastFixAt; }

    /** Reconstitute the raw latest fix from persistence. */
    public void reconstituteLastFix(BigDecimal latitude, BigDecimal longitude, Instant recordedAt) {
        this.lastFixLatitude = latitude;
        this.lastFixLongitude = longitude;
        this.lastFixAt = recordedAt;
    }

    /** Advance the raw latest fix (every non-stale fix, trusted or not). */
    public void recordFix(BigDecimal latitude, BigDecimal longitude, Instant recordedAt) {
        reconstituteLastFix(latitude, longitude, recordedAt);
    }

    public int getDriftStreak() { return driftStreak; }
    public Double getDriftPrevBearing() { return driftPrevBearing; }

    /** Reconstitute the drift bookkeeping from persistence. */
    public void reconstituteDrift(int streak, Double previousBearing) {
        this.driftStreak = streak;
        this.driftPrevBearing = previousBearing;
    }

    /**
     * Book-keeping of a fix: a trusted fix resets the drift streak; a
     * drift fix extends it and, when it actually moved, remembers the
     * compass bearing of its step (from the previous raw fix) for the
     * three-fixes-same-heading rule. The same point reported again has no
     * direction and never makes a transport (issue #23 review).
     */
    public void recordDrift(boolean trusted, Double stepBearing) {
        if (trusted) {
            this.driftStreak = 0;
            this.driftPrevBearing = null;
        } else {
            this.driftStreak = this.driftStreak + 1;
            this.driftPrevBearing = stepBearing;
        }
    }
}
