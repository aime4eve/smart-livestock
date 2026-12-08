package com.smartlivestock.shared.ratelimit;

import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Brute-force protection for {@code POST /api/v1/auth/login} (issue #51).
 *
 * <p>Two sliding-window counters are evaluated before the credentials are
 * checked: one per submitted identifier and one per source IP. Successful
 * logins count as attempts as well, so the limits stay high enough for
 * honest users while credential stuffing gets expensive.
 *
 * <p>Identifiers and IPs are hashed before they become Redis keys so the
 * rate-limit store never holds raw account data.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LoginThrottleService {

    /** Max login attempts per account identifier within {@link #WINDOW}. */
    static final int PER_ACCOUNT_LIMIT = 10;
    /** Max login attempts per source IP within {@link #WINDOW}. */
    static final int PER_IP_LIMIT = 30;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final String MESSAGE_KEY = "error.rateLimit.login";

    private final RateLimitService rateLimitService;

    /**
     * Records the attempt and rejects it when either counter is exhausted.
     *
     * @throws ApiException {@code RATE_LIMIT_EXCEEDED} (HTTP 429) when throttled
     */
    public void check(HttpServletRequest request, String identifier) {
        String account = normalize(identifier);
        boolean accountAllowed = rateLimitService
                .checkAndRecord("login:account:" + sha256(account), PER_ACCOUNT_LIMIT, WINDOW)
                .allowed();
        if (!accountAllowed) {
            log.warn("Login throttled: account attempt limit reached");
            throw tooManyAttempts();
        }

        String ip = clientIp(request);
        boolean ipAllowed = rateLimitService
                .checkAndRecord("login:ip:" + sha256(ip), PER_IP_LIMIT, WINDOW)
                .allowed();
        if (!ipAllowed) {
            log.warn("Login throttled: source IP attempt limit reached");
            throw tooManyAttempts();
        }
    }

    private static ApiException tooManyAttempts() {
        return new ApiException(ErrorCode.RATE_LIMIT_EXCEEDED, MESSAGE_KEY);
    }

    /**
     * Resolves the client address as seen by our own nginx, which always
     * overwrites {@code X-Real-IP}. When the request arrives without that
     * header (direct call / tests), the right-most X-Forwarded-For hop is
     * used because nginx appends the socket peer address there — the
     * left-most entries are client-supplied and can be spoofed.
     */
    static String clientIp(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] hops = forwarded.split(",");
            return hops[hops.length - 1].trim();
        }
        String remote = request.getRemoteAddr();
        return remote == null ? "unknown" : remote;
    }

    private static String normalize(String identifier) {
        return identifier == null ? "" : identifier.trim().toLowerCase();
    }

    private static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            // SHA-256 is guaranteed to exist in the JDK
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
