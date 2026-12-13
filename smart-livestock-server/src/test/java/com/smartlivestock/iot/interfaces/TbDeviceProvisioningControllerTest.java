package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.DeviceHubProvisioningService;
import com.smartlivestock.iot.application.TbDeviceProvisioningService;
import com.smartlivestock.iot.application.TbTelemetryChannel;
import com.smartlivestock.iot.infrastructure.client.ns.NsProperties;
import com.smartlivestock.iot.infrastructure.client.thingsboard.TbProperties;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Locale;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Issue #67 follow-up: the tb/provision endpoint mapped unknown deviceType
 * values through {@code DeviceType.valueOf} and surfaced a 500 INTERNAL_ERROR
 * (batch7 zcode regression). Unknown values must answer 400 VALIDATION_ERROR
 * without touching the provisioning services.
 */
@ExtendWith(MockitoExtension.class)
class TbDeviceProvisioningControllerTest {

    private static final long FARM_ID = 10L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/devices/tb";

    @Mock
    private TbDeviceProvisioningService provisioningService;

    @Mock
    private NsProperties nsProperties;

    @Mock
    private TbProperties tbProperties;

    @Mock
    private ObjectProvider<TbTelemetryChannel> telemetryChannelProvider;

    @Mock
    private ObjectProvider<DeviceHubProvisioningService> deviceHubProvisioningProvider;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new TbDeviceProvisioningController(
                        provisioningService, nsProperties, tbProperties,
                        telemetryChannelProvider, deviceHubProvisioningProvider))
                .setControllerAdvice(advice)
                .build();
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.setLocale(null);
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    @Nested
    class DeviceTypeValidation {

        @Test
        void unknownDeviceTypeYieldsValidationErrorNotServerError() throws Exception {
            mvc.perform(post(BASE + "/provision")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"eui": "70b3d57ed0069a12",
                                     "deviceCode": "TB-01",
                                     "deviceType": "DEVICE_NOT_A_TYPE"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(provisioningService, deviceHubProvisioningProvider);
        }

        @Test
        void unparseableFreeTextDeviceTypeYieldsValidationError() throws Exception {
            mvc.perform(post(BASE + "/provision")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"eui": "70b3d57ed0069a12",
                                     "deviceCode": "TB-02",
                                     "deviceType": "not a type"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(provisioningService, deviceHubProvisioningProvider);
        }

        @Test
        void missingDeviceTypeStillPassesValidationGate() throws Exception {
            // Blank deviceType resolves to null (legacy behavior preserved);
            // the request must reach requireAutoconfigEnabled, which fails as
            // VALIDATION_ERROR because the mocked TbProperties is disabled.
            // requireAutoconfigEnabled checks nsProperties first and short-circuits.
            org.mockito.Mockito.when(nsProperties.isEnabled()).thenReturn(false);

            mvc.perform(post(BASE + "/provision")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"eui": "70b3d57ed0069a12",
                                     "deviceCode": "TB-03"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(provisioningService);
        }
    }
}
