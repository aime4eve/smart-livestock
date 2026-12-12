package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.FenceDto;
import com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** P4 zone participation: ALERTS / STATUS_ONLY / OFF. Boundaries are site-scoped. */
@Slf4j
@Service
@RequiredArgsConstructor
public class FenceParticipationService {

    private final FenceRepository fenceRepository;
    private final FenceAlertInvalidationService invalidationService;
    private final SignalRevisionService signalRevisionService;

    @Transactional
    public FenceDto changeMode(Long farmId, Long fenceId, String mode) {
        Fence fence = fenceRepository.findById(fenceId)
                .filter(f -> farmId.equals(f.getFarmId()))
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fence.notFound"));
        if ("boundary".equals(fence.getFenceType())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.boundary.participationNotAllowed");
        }
        String next = mode == null ? "" : mode.trim().toUpperCase();
        if (!next.equals("ALERTS") && !next.equals("STATUS_ONLY") && !next.equals("OFF")) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidParticipation");
        }
        String current = currentMode(fence);
        if (current.equals(next)) {
            return FenceDto.from(fence);
        }
        if (rank(next) < rank(current)) {
            if ("OFF".equals(next)) {
                invalidationService.resolveAll(fenceId, "ZONE_DISABLED");
            } else {
                invalidationService.resolveAll(fenceId, "ZONE_ALERT_OFF");
            }
        }
        if ("OFF".equals(next)) {
            fence.disable();
        } else {
            fence.enable();
            fence.setAlertOnExit("ALERTS".equals(next));
        }
        Fence saved = fenceRepository.save(fence);
        signalRevisionService.bumpStatus(farmId, SignalEventType.FENCE_SIGNAL_CHANGED, "FENCE", fenceId);
        log.info("audit.zone.participation farmId={} fenceId={} mode={}", farmId, fenceId, next);
        return FenceDto.from(saved);
    }

    private String currentMode(Fence fence) {
        if (!fence.isActive()) return "OFF";
        return fence.isAlertOnExit() ? "ALERTS" : "STATUS_ONLY";
    }

    private int rank(String mode) {
        return switch (mode) {
            case "ALERTS" -> 2;
            case "STATUS_ONLY" -> 1;
            default -> 0;
        };
    }
}
