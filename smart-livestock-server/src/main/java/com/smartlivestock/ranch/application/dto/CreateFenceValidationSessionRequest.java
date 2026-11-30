package com.smartlivestock.ranch.application.dto;

import java.util.List;

/** Request body for creating a fence-validation session (spec §5.3). */
public record CreateFenceValidationSessionRequest(
        Long siteFenceId,
        String siteSource,
        List<Long> participantLivestockIds,
        FenceValidationSessionDto.Params params
) {
}
