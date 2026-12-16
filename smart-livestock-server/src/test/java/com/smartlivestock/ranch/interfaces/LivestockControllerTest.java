package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.LivestockApplicationService;
import com.smartlivestock.ranch.application.LivestockSiteService;
import com.smartlivestock.ranch.application.service.LivestockMovementSummaryService;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Site;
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
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Locale;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch 1: the livestock detail endpoints must prove the
 * addressed {@code livestockId} belongs to the path farm before the
 * application service runs; cross-farm and unknown ids answer 404 without
 * revealing existence, and the empty-tenant (platform admin direct login)
 * case keeps its by-design cross-tenant passthrough. The real
 * {@link AppOwnershipGuard} is wired to mocked repositories so the
 * assertions exercise the production check, not a stub.
 *
 * <p>Assembly note (same limitation as {@code EstrusFeedbackControllerTest}):
 * plain standalone MockMvc does not evaluate {@code @PreAuthorize} role
 * guards — the write-endpoint role checks are enforced by method security in
 * the full application context and are out of scope here; {@code
 * FarmScopeInterceptor} is likewise not part of the standalone chain.</p>
 */
@ExtendWith(MockitoExtension.class)
class LivestockControllerTest {

    private static final long FARM_ID = 10L;
    private static final long OTHER_FARM_ID = 20L;
    private static final long TENANT_ID = 42L;
    private static final long LIVESTOCK_ID = 1L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/livestock";

    @Mock
    private LivestockApplicationService livestockApplicationService;

    @Mock
    private LivestockMovementSummaryService movementSummaryService;

    @Mock
    private LivestockRepository livestockRepository;

    @Mock
    private FenceRepository fenceRepository;

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private SiteRepository siteRepository;
    @Mock
    private LivestockSiteService livestockSiteService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        AppOwnershipGuard guard = new AppOwnershipGuard(livestockRepository, fenceRepository, alertRepository, siteRepository);
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new LivestockController(
                        livestockApplicationService, movementSummaryService, livestockSiteService, guard))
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

    private void loginAs(Long userId, String... roles) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(userId, "n/a", roles));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    private void givenLivestockOnOtherFarm() {
        Livestock livestock = new Livestock();
        livestock.setId(LIVESTOCK_ID);
        livestock.setFarmId(OTHER_FARM_ID);
        when(livestockRepository.findById(LIVESTOCK_ID)).thenReturn(java.util.Optional.of(livestock));
    }

    // ── Livestock-level ownership guard (GitLab #60) ──────────────

    @Nested
    class LivestockResourceOwnershipGuard {

        @Test
        void crossFarmLivestockDetailYieldsNotFound() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            givenLivestockOnOtherFarm();

            mvc.perform(get(BASE + "/" + LIVESTOCK_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(livestockApplicationService);
        }

        @Test
        void crossFarmLivestockUpdateYieldsNotFound() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            givenLivestockOnOtherFarm();

            mvc.perform(put(BASE + "/" + LIVESTOCK_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockCode\":\"N001\",\"breed\":\"西门塔尔\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(livestockApplicationService);
        }

        @Test
        void crossFarmLivestockDeleteYieldsNotFound() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            givenLivestockOnOtherFarm();

            mvc.perform(delete(BASE + "/" + LIVESTOCK_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(livestockApplicationService);
        }

        @Test
        void crossFarmMovementSummaryYieldsNotFound() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            givenLivestockOnOtherFarm();

            mvc.perform(get(BASE + "/" + LIVESTOCK_ID + "/movement-summary"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(movementSummaryService);
        }

        @Test
        void unknownLivestockDetailYieldsNotFound() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            when(livestockRepository.findById(999L)).thenReturn(java.util.Optional.empty());

            mvc.perform(get(BASE + "/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(livestockApplicationService);
        }

        /** Same-farm id passes the guard and reaches the service. */
        @Test
        void sameFarmLivestockDetailPasses() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            Livestock livestock = new Livestock();
            livestock.setId(LIVESTOCK_ID);
            livestock.setFarmId(FARM_ID);
            when(livestockRepository.findById(LIVESTOCK_ID))
                    .thenReturn(java.util.Optional.of(livestock));
            when(livestockApplicationService.getLivestock(LIVESTOCK_ID)).thenReturn(null);

            mvc.perform(get(BASE + "/" + LIVESTOCK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(livestockApplicationService).getLivestock(LIVESTOCK_ID);
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsLivestockGuard() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            TenantContext.clear(); // platform admin direct login
            Livestock livestock = new Livestock();
            livestock.setId(LIVESTOCK_ID);
            livestock.setFarmId(OTHER_FARM_ID);
            lenient().when(livestockRepository.findById(LIVESTOCK_ID))
                    .thenReturn(java.util.Optional.of(livestock));
            when(livestockApplicationService.getLivestock(LIVESTOCK_ID)).thenReturn(null);

            mvc.perform(get(BASE + "/" + LIVESTOCK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(livestockApplicationService).getLivestock(LIVESTOCK_ID);
            verifyNoInteractions(livestockRepository);
        }
    }

    // ── PUT /site endpoint (issue #131: assign + unassign) ───────────

    /**
     * Same method-security activation as {@code FenceControllerTest}: plain
     * standalone MockMvc skips {@code @PreAuthorize} entirely, so the
     * WORKER-403 assertion needs the proxied controller bean.
     */
    @Nested
    class SiteAssignmentEndpoint {

        private static final long SITE_ID = 5L;

        private AnnotationConfigApplicationContext securityContext;

        @BeforeEach
        void setUpMethodSecurity() {
            securityContext = new AnnotationConfigApplicationContext();
            securityContext.register(MethodSecurityConfiguration.class);
            AppOwnershipGuard guard = new AppOwnershipGuard(
                    livestockRepository, fenceRepository, alertRepository, siteRepository);
            securityContext.registerBean(LivestockApplicationService.class,
                    () -> livestockApplicationService);
            securityContext.registerBean(LivestockMovementSummaryService.class,
                    () -> movementSummaryService);
            securityContext.registerBean(LivestockSiteService.class, () -> livestockSiteService);
            securityContext.registerBean(AppOwnershipGuard.class, () -> guard);
            securityContext.registerBean(LivestockController.class, () -> new LivestockController(
                    livestockApplicationService, movementSummaryService, livestockSiteService, guard));
            securityContext.refresh();
            GlobalExceptionHandler advice = new GlobalExceptionHandler(
                    new MessageResolver(testMessageSource()));
            // Proxied bean so @PreAuthorize actually fires.
            mvc = MockMvcBuilders.standaloneSetup(securityContext.getBean(LivestockController.class))
                    .setControllerAdvice(advice)
                    .build();
        }

        @AfterEach
        void tearDownMethodSecurity() {
            securityContext.close();
        }

        private void givenSiteInFarm() {
            Site site = new Site(FARM_ID, "北区");
            site.setId(SITE_ID);
            when(siteRepository.findById(SITE_ID)).thenReturn(java.util.Optional.of(site));
        }

        @Test
        void ownerAssignsBatchToSite() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            givenSiteInFarm();

            mvc.perform(put(BASE + "/site")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"siteId\":" + SITE_ID + ",\"livestockIds\":[1,2]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(livestockSiteService).assign(FARM_ID, List.of(1L, 2L), SITE_ID);
            verify(livestockSiteService, never()).unassign(anyLong(), anyList());
        }

        @Test
        void ownerRemovesBatchWithNullSiteId() throws Exception {
            loginAs(9L, "ROLE_OWNER");

            mvc.perform(put(BASE + "/site")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"siteId\":null,\"livestockIds\":[1,2]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(livestockSiteService).unassign(FARM_ID, List.of(1L, 2L));
            verifyNoInteractions(siteRepository);
            verify(livestockSiteService, never()).assign(anyLong(), anyList(), anyLong());
        }

        /** Absent siteId key means unassign too — same as explicit null. */
        @Test
        void ownerRemovesBatchWhenSiteIdKeyMissing() throws Exception {
            loginAs(9L, "ROLE_OWNER");

            mvc.perform(put(BASE + "/site")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockIds\":[1,2]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(livestockSiteService).unassign(FARM_ID, List.of(1L, 2L));
            verify(livestockSiteService, never()).assign(anyLong(), anyList(), anyLong());
        }

        /**
         * A present-but-malformed siteId (e.g. a JSON string) must 400
         * instead of falling through to a silent destructive unassign —
         * the baseline rejected the same input with the same message key.
         */
        @Test
        void malformedSiteIdTypeYieldsBadRequest() throws Exception {
            loginAs(9L, "ROLE_OWNER");

            mvc.perform(put(BASE + "/site")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"siteId\":\"5\",\"livestockIds\":[1,2]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(livestockSiteService, siteRepository);
        }

        @Test
        void workerIsDeniedSiteAssignment() throws Exception {
            loginAs(9L, "ROLE_WORKER");

            mvc.perform(put(BASE + "/site")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"siteId\":" + SITE_ID + ",\"livestockIds\":[1]}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

            verifyNoInteractions(livestockSiteService, siteRepository);
        }

        @Test
        void crossFarmSiteYieldsNotFound() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            Site otherFarmSite = new Site(OTHER_FARM_ID, "别家站点");
            otherFarmSite.setId(SITE_ID);
            when(siteRepository.findById(SITE_ID)).thenReturn(java.util.Optional.of(otherFarmSite));

            mvc.perform(put(BASE + "/site")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"siteId\":" + SITE_ID + ",\"livestockIds\":[1]}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(livestockSiteService);
        }

        @Test
        void unknownSiteYieldsNotFound() throws Exception {
            loginAs(9L, "ROLE_OWNER");
            when(siteRepository.findById(999L)).thenReturn(java.util.Optional.empty());

            mvc.perform(put(BASE + "/site")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"siteId\":999,\"livestockIds\":[1]}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(livestockSiteService);
        }
    }

    /**
     * Minimal method-security activation (same as {@code FenceControllerTest}):
     * gives the controller bean the {@code @PreAuthorize} interceptor the
     * production {@code SecurityConfig} installs, without the JWT filter chain.
     */
    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurityConfiguration {
    }
}
