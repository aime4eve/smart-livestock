package com.smartlivestock.shared.ratelimit;

import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link LoginThrottleService} (issue #51).
 */
@ExtendWith(MockitoExtension.class)
class LoginThrottleServiceTest {

    @Mock
    private RateLimitService rateLimitService;

    @InjectMocks
    private LoginThrottleService service;

    private static RateLimitService.RateLimitResult allowed() {
        return new RateLimitService.RateLimitResult(true, 10, 9, System.currentTimeMillis() + 60_000);
    }

    private static RateLimitService.RateLimitResult denied() {
        return new RateLimitService.RateLimitResult(false, 10, 0, System.currentTimeMillis() + 60_000);
    }

    @Test
    void recordsAccountAndIpCountersWhenUnderLimit() {
        when(rateLimitService.checkAndRecord(any(), anyInt(), any())).thenReturn(allowed());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");

        service.check(request, "Farmer@Example.com");

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        verify(rateLimitService, times(2)).checkAndRecord(keys.capture(), anyInt(), any());
        assertThat(keys.getAllValues().get(0)).startsWith("login:account:");
        assertThat(keys.getAllValues().get(1)).startsWith("login:ip:");
    }

    @Test
    void rejectsWith429WhenAccountLimitExceeded() {
        when(rateLimitService.checkAndRecord(startsWith("login:account:"), anyInt(), any()))
                .thenReturn(denied());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");

        assertThatThrownBy(() -> service.check(request, "farmer"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getCode()).isEqualTo(ErrorCode.RATE_LIMIT_EXCEEDED);
                    assertThat(api.getMessage()).isEqualTo("error.rateLimit.login");
                });

        // The IP counter is not consulted once the account gate already failed.
        verify(rateLimitService, never()).checkAndRecord(startsWith("login:ip:"), anyInt(), any());
    }

    @Test
    void rejectsWith429WhenIpLimitExceeded() {
        when(rateLimitService.checkAndRecord(startsWith("login:account:"), anyInt(), any()))
                .thenReturn(allowed());
        when(rateLimitService.checkAndRecord(startsWith("login:ip:"), anyInt(), any()))
                .thenReturn(denied());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");

        assertThatThrownBy(() -> service.check(request, "farmer"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.RATE_LIMIT_EXCEEDED);
    }

    @Test
    void redisKeysDoNotLeakRawIdentifierOrIp() {
        when(rateLimitService.checkAndRecord(any(), anyInt(), any())).thenReturn(allowed());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Real-IP", "203.0.113.9");

        service.check(request, "farmer@example.com");

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        verify(rateLimitService, times(2)).checkAndRecord(keys.capture(), anyInt(), any());
        verify(rateLimitService).checkAndRecord(startsWith("login:account:"), eq(10), eq(Duration.ofMinutes(1)));
        verify(rateLimitService).checkAndRecord(startsWith("login:ip:"), eq(30), eq(Duration.ofMinutes(1)));
        assertThat(keys.getAllValues()).noneMatch(key -> key.contains("farmer"));
        assertThat(keys.getAllValues()).noneMatch(key -> key.contains("203.0.113.9"));
    }

    @Test
    void clientIpPrefersNginxRealIpHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Real-IP", "198.51.100.7");
        request.addHeader("X-Forwarded-For", "1.2.3.4");
        request.setRemoteAddr("10.0.0.1");

        assertThat(LoginThrottleService.clientIp(request)).isEqualTo("198.51.100.7");
    }

    @Test
    void clientIpUsesRightMostForwardedHopToIgnoreSpoofedEntries() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "6.6.6.6, 198.51.100.7");
        request.setRemoteAddr("10.0.0.1");

        assertThat(LoginThrottleService.clientIp(request)).isEqualTo("198.51.100.7");
    }

    @Test
    void clientIpFallsBackToRemoteAddress() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");

        assertThat(LoginThrottleService.clientIp(request)).isEqualTo("10.0.0.1");
    }

    @Test
    void limitsMatchDocumentedValues() {
        assertThat(List.of(LoginThrottleService.PER_ACCOUNT_LIMIT, LoginThrottleService.PER_IP_LIMIT))
                .containsExactly(10, 30);
    }
}
