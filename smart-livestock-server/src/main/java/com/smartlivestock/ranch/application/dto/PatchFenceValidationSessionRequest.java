package com.smartlivestock.ranch.application.dto;

import java.util.List;

/**
 * PATCH body for a DRAFT/READY session (spec §6.1). Besides the tunable
 * parameters it may replace the site fence and the participant livestock.
 * Any patch moves the session back to DRAFT and drops the readiness snapshot,
 * so the readiness check must run again before start.
 */
public record PatchFenceValidationSessionRequest(
        FenceValidationSessionDto.Params params,
        Long siteFenceId,
        List<Long> participantLivestockIds
) {
}
