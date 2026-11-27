package com.smartlivestock.ranch.application.dto;

/** Body for voiding a registered event (spec §5.3); the reason is mandatory. */
public record VoidFenceValidationEventRequest(String reason) {
}
