package com.smartlivestock.iot.domain.port;

import com.smartlivestock.iot.domain.port.dto.FenceInfo;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;

import java.util.List;
import java.util.Optional;

/**
 * ACL query port for IoT context to read Ranch context data.
 * Implementation in infrastructure/acl/ layer calls Ranch repositories.
 */
public interface RanchQueryPort {
    Optional<LivestockInfo> findLivestockById(Long livestockId);
    List<LivestockInfo> findAllByFarmId(Long farmId);
    List<FenceInfo> findFencesByFarmId(Long farmId);

    /**
     * The movement ruler for this animal (GitLab issue #29 trusted-trajectory
     * read path): its learned threshold when a movement profile is LEARNED,
     * else its species ceiling ({@code MovementProfileService.thresholdFor}
     * semantics). Empty when the livestock no longer exists.
     */
    Optional<Double> findMovementThresholdMps(Long livestockId);
}
