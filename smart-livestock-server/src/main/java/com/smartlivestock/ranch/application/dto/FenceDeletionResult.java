package com.smartlivestock.ranch.application.dto;

/**
 * Result of deleting a fence.
 *
 * @param deletedAlerts     alerts removed when the caller asked to delete them
 * @param abortedSessions   non-terminal validation sessions auto-aborted so the
 *                          fence could be deleted (history is preserved)
 */
public record FenceDeletionResult(int deletedAlerts, int abortedSessions) {
}
