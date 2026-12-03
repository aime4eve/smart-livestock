package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.GatewayRegistryService;
import com.smartlivestock.iot.domain.model.GatewayRegistry;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: PUT /gateways/{gatewayId}/position. gateway_registry has
 * no ownership column (one global row per physical gateway), so the markable
 * set is defined by visibility — the gateway must appear in the farm's
 * discovery window, computed by the SAME service method the discovery list
 * uses ({@code isGatewayVisibleFromFarm} over {@code farmGatewayUsage}).
 * Invisible ids answer 404 ("网关不存在") and markPosition is never invoked;
 * an empty tenant context (platform admin direct login) skips the check.
 * Standalone MockMvc does not evaluate {@code @PreAuthorize} (same
 * limitation as {@code EstrusFeedbackControllerTest}).
 */
@ExtendWith(MockitoExtension.class)
class GatewayRegistryControllerTest {

    private static final long FARM_ID = 10L;
    private static final long TENANT_ID = 42L;
    private static final String GATEWAY_ID = "gw-visible-01";
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/gateways/" + GATEWAY_ID + "/position";
    private static final Long USER_ID = 9L;

    private static final String MARK_BODY =
            "{\"latitude\":37.123,\"longitude\":122.654}";

    @Mock
    private GatewayRegistryService gatewayRegistryService;

    @Mock
    private IdentityQueryPort identityQueryPort;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new GatewayRegistryController(
                        gatewayRegistryService, identityQueryPort))
                .setControllerAdvice(advice)
                .build();
        TenantContext.setCurrentTenant(TENANT_ID);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
        LocaleContextHolder.setLocale(null);
    }

    private void loginAs() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(USER_ID, "n/a", "ROLE_OWNER"));
    }

    private void givenFarmOwned() {
        when(identityQueryPort.findFarmById(FARM_ID))
                .thenReturn(Optional.of(new FarmInfo(FARM_ID, TENANT_ID, "示范牧场", null, null)));
    }

    /** Registry row the stubbed markPosition returns — response needs non-null coords. */
    private GatewayRegistry markedRegistry() {
        GatewayRegistry registry = new GatewayRegistry();
        registry.setGatewayId(GATEWAY_ID);
        registry.setLatitude(new BigDecimal("37.1230000"));
        registry.setLongitude(new BigDecimal("122.6540000"));
        return registry;
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    @Nested
    class MarkPositionVisibilityGuard {

        @Test
        void visibleGatewayMarksSuccessfully() throws Exception {
            loginAs();
            givenFarmOwned();
            when(gatewayRegistryService.isGatewayVisibleFromFarm(GATEWAY_ID, FARM_ID)).thenReturn(true);
            when(gatewayRegistryService.markPosition(
                    anyString(), anyDouble(), anyDouble(), any(), any()))
                    .thenReturn(new GatewayRegistryService.MarkResult(
                            false, null, null, markedRegistry()));

            mvc.perform(put(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(MARK_BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.gatewayId").value(GATEWAY_ID))
                    .andExpect(jsonPath("$.data.overwritten").value(false));

            verify(gatewayRegistryService).markPosition(
                    eq(GATEWAY_ID), eq(37.123), eq(122.654), eq(USER_ID), eq("APP"));
        }

        @Test
        void invisibleGatewayYields404AndNeverMarks() throws Exception {
            loginAs();
            givenFarmOwned();
            when(gatewayRegistryService.isGatewayVisibleFromFarm(GATEWAY_ID, FARM_ID)).thenReturn(false);

            mvc.perform(put(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(MARK_BODY))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verify(gatewayRegistryService, never()).markPosition(
                    anyString(), anyDouble(), anyDouble(), any(), any());
        }

        /** Unknown gateway id is simply not in the discovery window → 404. */
        @Test
        void unknownGatewayYields404() throws Exception {
            loginAs();
            givenFarmOwned();
            when(gatewayRegistryService.isGatewayVisibleFromFarm("gw-unknown", FARM_ID))
                    .thenReturn(false);

            mvc.perform(put("/api/v1/farms/" + FARM_ID + "/gateways/gw-unknown/position")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(MARK_BODY))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verify(gatewayRegistryService, never()).markPosition(
                    anyString(), anyDouble(), anyDouble(), any(), any());
        }

        /** Empty tenant context (platform admin direct login) skips the check. */
        @Test
        void emptyTenantContextSkipsVisibilityCheck() throws Exception {
            loginAs();
            givenFarmOwned();
            TenantContext.clear(); // platform admin direct login
            when(gatewayRegistryService.markPosition(
                    anyString(), anyDouble(), anyDouble(), any(), any()))
                    .thenReturn(new GatewayRegistryService.MarkResult(
                            true, 7L, null, markedRegistry()));

            mvc.perform(put(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(MARK_BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.overwritten").value(true));

            verify(gatewayRegistryService, never()).isGatewayVisibleFromFarm(anyString(), any());
            verify(gatewayRegistryService).markPosition(
                    anyString(), anyDouble(), anyDouble(), any(), any());
        }
    }
}
