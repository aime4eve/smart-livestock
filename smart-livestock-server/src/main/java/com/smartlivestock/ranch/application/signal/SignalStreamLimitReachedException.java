package com.smartlivestock.ranch.application.signal;

/**
 * Thrown when a stream request asks for one more signal stream connection
 * than the configured per-user-per-farm limit allows. It is a deliberate
 * rejection, not a server failure, so it maps to HTTP 429 (rate limit)
 * instead of the generic 500 (issue #61); existing connections are left
 * untouched.
 */
public class SignalStreamLimitReachedException extends RuntimeException {
    public SignalStreamLimitReachedException(String message) {
        super(message);
    }
}
