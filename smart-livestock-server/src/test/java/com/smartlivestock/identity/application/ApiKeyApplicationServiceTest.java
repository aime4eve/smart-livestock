package com.smartlivestock.identity.application;

import com.smartlivestock.identity.domain.model.ApiKey;
import com.smartlivestock.identity.domain.repository.ApiKeyRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApiKeyApplicationServiceTest {

    @Mock private ApiKeyRepository apiKeyRepository;

    @Test
    void createApiKey_returnsSkLivePrefix() {
        when(apiKeyRepository.save(any())).thenAnswer(inv -> {
            ApiKey k = inv.getArgument(0);
            k.setId(1L);
            return k;
        });

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);
        Map<String, Object> result = svc.createApiKey(1L, "test-key", "admin", "livestock:read,fence:read");

        String rawKey = (String) result.get("rawKey");
        assertTrue(rawKey.startsWith("sk_live_"));
        assertTrue(((String) result.get("prefix")).startsWith("sk_live_"));
        assertEquals("test-key", result.get("keyName"));
        assertEquals("livestock:read,fence:read", result.get("scopes"));
        verify(apiKeyRepository).save(argThat(k ->
                "livestock:read,fence:read".equals(k.getScopes())
                        && Integer.valueOf(60).equals(k.getRequestsPerMinute())
                        && Integer.valueOf(20000).equals(k.getDailyQuota())));
    }

    @Test
    void validateApiKey_succeedsWithCorrectKey() {
        when(apiKeyRepository.save(any())).thenAnswer(inv -> {
            ApiKey k = inv.getArgument(0);
            k.setId(1L);
            return k;
        });

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);

        Map<String, Object> created = svc.createApiKey(1L, "test", "admin", null);
        String rawKey = (String) created.get("rawKey");

        ApiKey stored = new ApiKey();
        stored.setId(1L);
        stored.setStatus("ACTIVE");
        stored.setRole("admin");

        when(apiKeyRepository.findByKeyHash(anyString())).thenReturn(Optional.of(stored));

        ApiKey validated = svc.validateApiKey(rawKey);
        assertNotNull(validated);
        verify(apiKeyRepository).save(argThat(k -> k.getLastUsedAt() != null));
    }

    @Test
    void revokeApiKey_setsRevoked() {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(1L);
        apiKey.setStatus("ACTIVE");
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(apiKey));
        when(apiKeyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);
        svc.revokeApiKey(1L);

        verify(apiKeyRepository).save(argThat(k -> "REVOKED".equals(k.getStatus())));
    }

    @Test
    void deleteApiKey_rejectsActiveKey() {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(1L);
        apiKey.setStatus("ACTIVE");
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(apiKey));

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);
        assertThrows(ApiException.class, () -> svc.deleteApiKey(1L));
    }

    // GitLab #45/#46: disabling must be reversible, revoking must be terminal.

    @Test
    void disableApiKey_setsDisabledNotRevoked() {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(1L);
        apiKey.setStatus("ACTIVE");
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(apiKey));
        when(apiKeyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);
        ApiKey updated = svc.disableApiKey(1L);

        assertEquals("DISABLED", updated.getStatus());
        verify(apiKeyRepository).save(argThat(k -> "DISABLED".equals(k.getStatus())));
    }

    @Test
    void enableApiKey_reactivatesDisabledKey() {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(1L);
        apiKey.setStatus("DISABLED");
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(apiKey));
        when(apiKeyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);
        ApiKey updated = svc.enableApiKey(1L);

        assertEquals("ACTIVE", updated.getStatus());
    }

    @Test
    void enableApiKey_rejectsRevokedKey() {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(1L);
        apiKey.setStatus("REVOKED");
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(apiKey));

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);
        ApiException error = assertThrows(ApiException.class, () -> svc.enableApiKey(1L));
        assertEquals("error.apiKeyRevokedCannotEnable", error.getMessage());
        verify(apiKeyRepository, never()).save(any());
    }

    @Test
    void disableApiKey_rejectsRevokedKey() {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(1L);
        apiKey.setStatus("REVOKED");
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(apiKey));

        ApiKeyApplicationService svc = new ApiKeyApplicationService(apiKeyRepository);
        assertThrows(ApiException.class, () -> svc.disableApiKey(1L));
        verify(apiKeyRepository, never()).save(any());
    }
}
