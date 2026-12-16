package com.smartlivestock.ranch.interfaces.admin;

import com.smartlivestock.ranch.application.dto.DeviceAlertAdminRowDto;
import com.smartlivestock.ranch.application.service.DeviceAlertAdminQueryService;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Issue #126: platform device-alert endpoints — platform-admin guard
 * (explicit in-body guard so standalone MockMvc can assert 403, same
 * limitation note as {@code SubscriptionHealthSettingsAdminControllerTest}),
 * filter/page parameter forwarding and row shape.
 */
@ExtendWith(MockitoExtension.class)
class DeviceAlertAdminControllerTest {

    private static final String BASE = "/api/v1/admin/device-alerts";
    private static final String BY_DEVICE = "/api/v1/admin/devices/21/device-alerts";

    @Mock
    private DeviceAlertAdminQueryService queryService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions

        var source = new org.springframework.context.support.ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);

        mvc = MockMvcBuilders.standaloneSetup(new DeviceAlertAdminController(queryService))
                .setControllerAdvice(new GlobalExceptionHandler(new MessageResolver(source)))
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        LocaleContextHolder.setLocale(null);
    }

    private void loginAs(String... roles) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(1L, "n/a", roles));
    }

    private static DeviceAlertAdminRowDto row() {
        return new DeviceAlertAdminRowDto(
                11L, 21L, "CAP-21", "00956906000fb9c4",
                Instant.parse("2026-12-09T08:00:00Z"), null,
                "DEVICE_OFFLINE", "WARNING", "NEEDS_ON_SITE",
                "OFFLINE_AGING", Instant.parse("2026-12-15T08:00:00Z"),
                Instant.parse("2026-12-08T08:00:00Z"), 1L, 7L);
    }

    @Nested
    class PlatformAdminGuard {

        @Test
        void nonPlatformAdminsAreRejectedOnBothEndpoints() throws Exception {
            loginAs("ROLE_OWNER");
            mvc.perform(get(BASE)).andExpect(status().isForbidden());
            mvc.perform(get(BY_DEVICE)).andExpect(status().isForbidden());
            verifyNoInteractions(queryService);

            loginAs("ROLE_B2B_ADMIN");
            mvc.perform(get(BASE)).andExpect(status().isForbidden());
            verifyNoInteractions(queryService);

            loginAs("ROLE_WORKER");
            mvc.perform(get(BASE)).andExpect(status().isForbidden());
            verifyNoInteractions(queryService);
        }

        @Test
        void platformAdminGetsPagedRows() throws Exception {
            loginAs("ROLE_PLATFORM_ADMIN");
            when(queryService.list("active", null, null, null, 1, 20))
                    .thenReturn(new AlertRepository.AlertPage<>(List.of(row()), 1));

            mvc.perform(get(BASE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items.length()").value(1))
                    .andExpect(jsonPath("$.data.items[0].alertId").value(11))
                    .andExpect(jsonPath("$.data.items[0].deviceId").value(21))
                    .andExpect(jsonPath("$.data.items[0].deviceName").value("CAP-21"))
                    .andExpect(jsonPath("$.data.items[0].devEui").value("00956906000fb9c4"))
                    .andExpect(jsonPath("$.data.items[0].status").value("NEEDS_ON_SITE"))
                    .andExpect(jsonPath("$.data.items[0].resolvedType").value("OFFLINE_AGING"))
                    .andExpect(jsonPath("$.data.items[0].farmId").value(1))
                    .andExpect(jsonPath("$.data.items[0].livestockId").value(7))
                    .andExpect(jsonPath("$.data.page").value(1))
                    .andExpect(jsonPath("$.data.pageSize").value(20))
                    .andExpect(jsonPath("$.data.total").value(1));
        }
    }

    @Nested
    class Filters {

        @Test
        void statusDeviceTenantFarmAndPagingAreForwarded() throws Exception {
            loginAs("ROLE_PLATFORM_ADMIN");
            when(queryService.list("archived", 21L, 9L, 5L, 2, 50))
                    .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

            mvc.perform(get(BASE)
                            .param("status", "archived")
                            .param("deviceId", "21")
                            .param("tenantId", "9")
                            .param("farmId", "5")
                            .param("page", "2")
                            .param("pageSize", "50"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items.length()").value(0))
                    .andExpect(jsonPath("$.data.total").value(0));
        }

        @Test
        void perDeviceHistoryDefaultsToAllStatuses() throws Exception {
            loginAs("ROLE_PLATFORM_ADMIN");
            when(queryService.list("all", 21L, null, null, 1, 20))
                    .thenReturn(new AlertRepository.AlertPage<>(List.of(row()), 1));

            mvc.perform(get(BY_DEVICE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items[0].alertId").value(11))
                    .andExpect(jsonPath("$.data.total").value(1));
        }

        @Test
        void perDeviceHistoryAcceptsStatusFilter() throws Exception {
            loginAs("ROLE_PLATFORM_ADMIN");
            when(queryService.list("needs_on_site", 21L, null, null, 1, 20))
                    .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

            mvc.perform(get(BY_DEVICE).param("status", "needs_on_site"))
                    .andExpect(status().isOk());
        }
    }
}
