package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.FenceZoneApplicationService;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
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

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: POST /fence-zones must prove the body fenceId belongs to
 * the path farm before the zone is created — a foreign fenceId would mount
 * this farm's zone onto another tenant's fence. The controller's other
 * endpoints carry no second resource id (GET lists by farmId), so creation
 * is the only guarded surface. Real guard wired to mocked repositories;
 * the farm-level verifyFarmOwnership is stubbed via the IdentityQueryPort
 * mock. Standalone MockMvc does not evaluate {@code @PreAuthorize} (same
 * limitation as {@code EstrusFeedbackControllerTest}).
 */
@ExtendWith(MockitoExtension.class)
class FenceZoneControllerTest {

    private static final long FARM_ID = 10L;
    private static final long OTHER_FARM_ID = 20L;
    private static final long TENANT_ID = 42L;
    private static final long FENCE_ID = 101L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/fence-zones";

    @Mock
    private FenceZoneApplicationService fenceZoneService;

    @Mock
    private IdentityQueryPort identityQueryPort;

    @Mock
    private FenceRepository fenceRepository;

    @Mock
    private LivestockRepository livestockRepository;

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private SiteRepository siteRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        AppOwnershipGuard guard = new AppOwnershipGuard(livestockRepository, fenceRepository, alertRepository, siteRepository);
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new FenceZoneController(
                        fenceZoneService, identityQueryPort, guard))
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
                new TestingAuthenticationToken(9L, "n/a", "ROLE_OWNER"));
    }

    private void givenFarmOwned() {
        when(identityQueryPort.findFarmById(FARM_ID))
                .thenReturn(Optional.of(new FarmInfo(FARM_ID, TENANT_ID, "示范牧场", null, null)));
    }

    private void givenFence(Long id, Long farmId) {
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(farmId);
        when(fenceRepository.findById(id)).thenReturn(Optional.of(fence));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    @Nested
    class CreateFenceZoneOwnershipGuard {

        private static final String CREATE_BODY =
                "{\"fenceId\":" + FENCE_ID + ",\"name\":\"休息区\",\"zoneType\":\"rest\","
                        + "\"vertices\":[{\"lat\":37.123,\"lng\":122.654}],"
                        + "\"alertRadius\":20,\"severity\":\"INFO\"}";

        @Test
        void crossFarmFenceIdYieldsNotFound() throws Exception {
            loginAs();
            givenFarmOwned();
            givenFence(FENCE_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(CREATE_BODY))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(fenceZoneService);
        }

        @Test
        void unknownFenceIdYieldsNotFound() throws Exception {
            loginAs();
            givenFarmOwned();
            when(fenceRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fenceId\":999,\"name\":\"x\",\"zoneType\":\"rest\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(fenceZoneService);
        }

        /** Same-farm fence passes the guard and the zone is created. */
        @Test
        void sameFarmFenceIdPasses() throws Exception {
            loginAs();
            givenFarmOwned();
            givenFence(FENCE_ID, FARM_ID);
            when(fenceZoneService.create(anyLong(), anyLong(), any(), any(), any(), anyInt(), any()))
                    .thenReturn(null);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(CREATE_BODY))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(fenceZoneService).create(anyLong(), anyLong(), any(), any(), any(), anyInt(), any());
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsFenceGuard() throws Exception {
            loginAs();
            givenFarmOwned();
            TenantContext.clear(); // platform admin direct login
            Fence fence = new Fence();
            fence.setId(FENCE_ID);
            fence.setFarmId(OTHER_FARM_ID);
            lenient().when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence));
            when(fenceZoneService.create(anyLong(), anyLong(), any(), any(), any(), anyInt(), any()))
                    .thenReturn(null);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(CREATE_BODY))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(fenceZoneService).create(anyLong(), anyLong(), any(), any(), any(), anyInt(), any());
            verifyNoInteractions(fenceRepository);
        }
    }
}
