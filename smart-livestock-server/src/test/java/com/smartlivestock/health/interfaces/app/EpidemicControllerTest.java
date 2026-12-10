package com.smartlivestock.health.interfaces.app;

import com.smartlivestock.health.application.dto.HealthDtos;
import com.smartlivestock.health.application.service.EpidemicWorkbenchService;
import com.smartlivestock.health.application.service.HealthApplicationService;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.model.Livestock;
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

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: epidemic mark / unmark must prove the addressed animal
 * belongs to the path farm. POST writes a foreign livestockId into this
 * farm's trace rows and DELETE clears another tenant's marks and cancels
 * its disposition tasks — both need the guard before the service runs. Real
 * guard wired to mocked repositories; standalone MockMvc does not evaluate
 * role checks (same limitation as {@code EstrusFeedbackControllerTest}).
 */
@ExtendWith(MockitoExtension.class)
class EpidemicControllerTest {

    private static final long FARM_ID = 10L;
    private static final long OTHER_FARM_ID = 20L;
    private static final long TENANT_ID = 42L;
    private static final long LIVESTOCK_ID = 7L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/health/epidemic";

    @Mock
    private HealthApplicationService healthService;

    @Mock
    private EpidemicWorkbenchService workbenchService;

    @Mock
    private LivestockRepository livestockRepository;

    @Mock
    private FenceRepository fenceRepository;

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
        mvc = MockMvcBuilders.standaloneSetup(new EpidemicController(
                        healthService, workbenchService, guard))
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

    private void givenLivestock(Long id, Long farmId) {
        Livestock livestock = new Livestock();
        livestock.setId(id);
        livestock.setFarmId(farmId);
        when(livestockRepository.findById(id)).thenReturn(Optional.of(livestock));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    @Nested
    class DispositionCreateContract {

        /** GitLab #94: the create path must receive the window/depth the client
         *  is displaying, otherwise an on-screen item is re-derived under the
         *  72h default and rejected as "not found". */
        @Test
        void createDispositionForwardsClientWindowAndDepth() throws Exception {
            loginAs();
            when(workbenchService.createDisposition(
                    org.mockito.ArgumentMatchers.eq(FARM_ID),
                    argThat(request -> request != null
                            && request.windowHours() != null
                            && request.windowHours() == 0
                            && request.maxDepth() != null
                            && request.maxDepth() == 3
                            && request.actionCode().equals("CONTINUE_TRACING")),
                    org.mockito.ArgumentMatchers.anyBoolean()))
                    .thenReturn(new HealthDtos.EpidemicDispositionResponse(
                            1L, "4", "1", "TRACKING", "CONTINUE_TRACING", "PENDING",
                            List.of("PATH_EXPOSURE"), null, null, true));

            mvc.perform(post(BASE + "/dispositions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockId\":4,\"sourceLivestockId\":1,"
                                    + "\"actionCode\":\"CONTINUE_TRACING\","
                                    + "\"windowHours\":0,\"maxDepth\":3}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.created").value(true))
                    .andExpect(jsonPath("$.data.tier").value("TRACKING"));
        }
    }

    @Nested
    class MarkOwnershipGuard {

        @Test
        void crossFarmMarkYieldsNotFound() throws Exception {
            loginAs();
            givenLivestock(LIVESTOCK_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE + "/mark")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockId\":" + LIVESTOCK_ID
                                    + ",\"diseaseType\":\"牛结核疑似\",\"windowHours\":72}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(healthService, workbenchService);
        }

        @Test
        void unknownLivestockMarkYieldsNotFound() throws Exception {
            loginAs();
            when(livestockRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(post(BASE + "/mark")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockId\":999,\"diseaseType\":\"牛结核疑似\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(healthService, workbenchService);
        }

        /** Same-farm animal reaches the service; zero contacts keeps the warning. */
        @Test
        void sameFarmMarkPasses() throws Exception {
            loginAs();
            givenLivestock(LIVESTOCK_ID, FARM_ID);
            when(healthService.markDiseased(
                    org.mockito.ArgumentMatchers.eq(FARM_ID),
                    org.mockito.ArgumentMatchers.eq(LIVESTOCK_ID),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any()))
                    .thenReturn(new HealthApplicationService.MarkDiseasedResult(0));

            mvc.perform(post(BASE + "/mark")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockId\":" + LIVESTOCK_ID
                                    + ",\"diseaseType\":\"牛结核疑似\",\"windowHours\":72}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.contactsGenerated").value(0))
                    .andExpect(jsonPath("$.data.warning").value("error.epidemicNoGpsWindow"));

            verify(healthService).markDiseased(
                    org.mockito.ArgumentMatchers.eq(FARM_ID),
                    org.mockito.ArgumentMatchers.eq(LIVESTOCK_ID),
                    org.mockito.ArgumentMatchers.eq("牛结核疑似"),
                    org.mockito.ArgumentMatchers.eq(72));
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsMarkGuard() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            Livestock livestock = new Livestock();
            livestock.setId(LIVESTOCK_ID);
            livestock.setFarmId(OTHER_FARM_ID);
            lenient().when(livestockRepository.findById(LIVESTOCK_ID))
                    .thenReturn(Optional.of(livestock));
            when(healthService.markDiseased(
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any()))
                    .thenReturn(new HealthApplicationService.MarkDiseasedResult(1));

            mvc.perform(post(BASE + "/mark")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockId\":" + LIVESTOCK_ID
                                    + ",\"diseaseType\":\"牛结核疑似\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.contactsGenerated").value(1));

            verify(healthService).markDiseased(
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any());
            verifyNoInteractions(livestockRepository);
        }

        @Test
        void crossFarmUnmarkYieldsNotFound() throws Exception {
            loginAs();
            givenLivestock(LIVESTOCK_ID, OTHER_FARM_ID);

            mvc.perform(delete(BASE + "/mark/" + LIVESTOCK_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(healthService, workbenchService);
        }

        /** Same-farm unmark reaches both services (flags + disposition tasks). */
        @Test
        void sameFarmUnmarkPasses() throws Exception {
            loginAs();
            givenLivestock(LIVESTOCK_ID, FARM_ID);

            mvc.perform(delete(BASE + "/mark/" + LIVESTOCK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(healthService).unmarkDiseased(FARM_ID, LIVESTOCK_ID);
            verify(workbenchService).cancelActiveBySource(LIVESTOCK_ID);
        }
    }
}
