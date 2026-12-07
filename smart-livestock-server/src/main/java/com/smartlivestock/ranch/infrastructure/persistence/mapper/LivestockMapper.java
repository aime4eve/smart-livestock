package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.HealthStatus;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.infrastructure.persistence.entity.LivestockJpaEntity;
import com.smartlivestock.shared.domain.LivestockSpecies;

public final class LivestockMapper {

    private LivestockMapper() {}

    public static LivestockJpaEntity toJpaEntity(Livestock livestock) {
        LivestockJpaEntity jpa = new LivestockJpaEntity();
        jpa.setId(livestock.getId());
        jpa.setFarmId(livestock.getFarmId());
        jpa.setSiteId(livestock.getSiteId());
        jpa.setLivestockCode(livestock.getLivestockCode());
        jpa.setBreed(livestock.getBreed());
        jpa.setGender(livestock.getGender());
        jpa.setBirthDate(livestock.getBirthDate());
        jpa.setWeight(livestock.getWeight());
        jpa.setHealthStatus(livestock.getHealthStatus().name());
        jpa.setLastLatitude(livestock.getLastLatitude());
        jpa.setLastLongitude(livestock.getLastLongitude());
        jpa.setLastPositionAt(livestock.getLastPositionAt());
        jpa.setLastFixLatitude(livestock.getLastFixLatitude());
        jpa.setLastFixLongitude(livestock.getLastFixLongitude());
        jpa.setLastFixAt(livestock.getLastFixAt());
        jpa.setDriftStreak(livestock.getDriftStreak());
        jpa.setDriftPrevBearing(livestock.getDriftPrevBearing());
        jpa.setSpecies(livestock.getSpecies().name());
        jpa.setMovementState(livestock.getMovementState().name());
        return jpa;
    }

    public static Livestock toDomain(LivestockJpaEntity jpa) {
        Livestock livestock = new Livestock();
        livestock.setId(jpa.getId());
        livestock.setFarmId(jpa.getFarmId());
        livestock.setSiteId(jpa.getSiteId());
        livestock.setLivestockCode(jpa.getLivestockCode());
        livestock.setBreed(jpa.getBreed());
        livestock.setGender(jpa.getGender());
        livestock.setBirthDate(jpa.getBirthDate());
        livestock.setWeight(jpa.getWeight());
        livestock.setHealthStatus(HealthStatus.valueOf(jpa.getHealthStatus()));
        livestock.reconstitutePosition(jpa.getLastLatitude(), jpa.getLastLongitude(), jpa.getLastPositionAt());
        livestock.reconstituteLastFix(jpa.getLastFixLatitude(), jpa.getLastFixLongitude(), jpa.getLastFixAt());
        livestock.reconstituteDrift(jpa.getDriftStreak() != null ? jpa.getDriftStreak() : 0, jpa.getDriftPrevBearing());
        livestock.setSpecies(LivestockSpecies.fromCode(jpa.getSpecies()));
        livestock.setMovementState(MovementState.valueOf(jpa.getMovementState()));
        return livestock;
    }

    /**
     * Copy domain fields from Livestock onto an existing managed LivestockJpaEntity.
     * Preserves the entity's original createdAt while allowing @PreUpdate to update updatedAt.
     */
    public static void copyToJpaEntity(Livestock livestock, LivestockJpaEntity jpa) {
        jpa.setFarmId(livestock.getFarmId());
        jpa.setSiteId(livestock.getSiteId());
        jpa.setLivestockCode(livestock.getLivestockCode());
        jpa.setBreed(livestock.getBreed());
        jpa.setGender(livestock.getGender());
        jpa.setBirthDate(livestock.getBirthDate());
        jpa.setWeight(livestock.getWeight());
        jpa.setHealthStatus(livestock.getHealthStatus().name());
        jpa.setLastLatitude(livestock.getLastLatitude());
        jpa.setLastLongitude(livestock.getLastLongitude());
        jpa.setLastPositionAt(livestock.getLastPositionAt());
        jpa.setLastFixLatitude(livestock.getLastFixLatitude());
        jpa.setLastFixLongitude(livestock.getLastFixLongitude());
        jpa.setLastFixAt(livestock.getLastFixAt());
        jpa.setDriftStreak(livestock.getDriftStreak());
        jpa.setDriftPrevBearing(livestock.getDriftPrevBearing());
        jpa.setSpecies(livestock.getSpecies().name());
        jpa.setMovementState(livestock.getMovementState().name());
    }


}
