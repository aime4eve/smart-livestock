package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.QualityLayersDto;
import com.smartlivestock.ranch.application.quality.QualityLayersService;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Task 10 (#141): GET /farms/{farmId}/devices/{deviceId}/quality — the
 * farm-level ownership guard (unknown farm → 404, foreign tenant → 403)
 * sits in the controller, the device-membership guard in the service
 * (covered by {@code QualityLayersServiceTest}). Standalone MockMvc does
 * not evaluate {@code @PreAuthorize} (same limitation as
 * {@code FenceZoneControllerTest}); the endpoint itself carries no role
 * restriction on reads.
 */
@ExtendWith(MockitoExtension.class)
class DeviceQualityLayersControllerTest {

    private static final long FARM_ID = 10L;
    private static final long DEVICE_ID = 7L;
    private static final long TENANT_ID = 42L;
    private static final String BASE =
            "/api/v1/farms/" + FARM_ID + "/devices/" + DEVICE_ID + "/quality";

    @Mock
    private QualityLayersService qualityLayersService;

    @Mock
    private IdentityQueryPort identityQueryPort;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new DeviceQualityLayersController(
                        qualityLayersService, identityQueryPort))
                .setControllerAdvice(advice)
                .build();
        TenantContext.setCurrentTenant(TENANT_ID);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        LocaleContextHolder.setLocale(null);
    }

    @Test
    void unknownFarm_yieldsNotFound_serviceUntouched() throws Exception {
        when(identityQueryPort.findFarmById(FARM_ID)).thenReturn(Optional.empty());

        mvc.perform(get(BASE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        verifyNoInteractions(qualityLayersService);
    }

    @Test
    void foreignTenantFarm_yieldsForbidden_serviceUntouched() throws Exception {
        when(identityQueryPort.findFarmById(FARM_ID))
                .thenReturn(Optional.of(new FarmInfo(FARM_ID, 99L, "别人家的牧场", null, null)));

        mvc.perform(get(BASE))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        verifyNoInteractions(qualityLayersService);
    }

    @Test
    void ownedFarm_returnsLayersPassthrough() throws Exception {
        when(identityQueryPort.findFarmById(FARM_ID))
                .thenReturn(Optional.of(new FarmInfo(FARM_ID, TENANT_ID, "示范牧场", null, null)));
        when(qualityLayersService.get(FARM_ID, DEVICE_ID)).thenReturn(new QualityLayersDto(
                BigDecimal.valueOf(12), "CALIBRATION_POINT",
                BigDecimal.valueOf(40), BigDecimal.valueOf(21),
                "MEDIUM", 10, 8,
                java.time.OffsetDateTime.parse("2026-12-18T03:20:00Z"),
                null,
                new QualityLayersDto.Threshold(
                        BigDecimal.valueOf(18.00), true,
                        BigDecimal.valueOf(6.00), BigDecimal.valueOf(24.00)),
                BigDecimal.valueOf(18.00)));

        mvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eStaticM").value(12))
                .andExpect(jsonPath("$.data.eStaticSource").value("CALIBRATION_POINT"))
                .andExpect(jsonPath("$.data.eP95M").value(40))
                .andExpect(jsonPath("$.data.eP50M").value(21))
                .andExpect(jsonPath("$.data.confidence").value("MEDIUM"))
                .andExpect(jsonPath("$.data.sampleCount").value(10))
                .andExpect(jsonPath("$.data.restSampleCount").value(8))
                .andExpect(jsonPath("$.data.lastSession").value(nullValue()))
                .andExpect(jsonPath("$.data.threshold.overrideM").value(18.00))
                .andExpect(jsonPath("$.data.threshold.overrideValid").value(true))
                .andExpect(jsonPath("$.data.threshold.guardrailMinM").value(6.00))
                .andExpect(jsonPath("$.data.threshold.guardrailMaxM").value(24.00))
                .andExpect(jsonPath("$.data.currentBaselineM").value(18.00));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }
}
