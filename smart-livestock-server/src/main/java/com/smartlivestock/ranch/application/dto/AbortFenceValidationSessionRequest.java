package com.smartlivestock.ranch.application.dto;

/** Abort body; the reason is stored on the session for audit. */
public record AbortFenceValidationSessionRequest(String reason) {
}
