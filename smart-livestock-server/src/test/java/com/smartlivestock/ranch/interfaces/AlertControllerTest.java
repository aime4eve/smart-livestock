package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.AlertApplicationService;
import com.smartlivestock.ranch.application.AlertFeedbackService;
import com.smartlivestock.ranch.domain.model.Alert;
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

import java.util.Locale;
import java.util.Optional;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: alert detail / state endpoints must prove the addressed
 * alert belongs to the path farm before the application service runs;
 * cross-farm and unknown ids answer 404 without revealing existence. Batch
 * endpoints are all-or-nothing: every id is validated first, so one foreign
 * id fails the whole batch (404) and the service is never invoked — no
 * partial mutation. The real {@link AppOwnershipGuard} is wired to mocked
 * repositories so assertions exercise the production check. /acknowledge and
 * /handle delegate to /read and /dismiss respectively, so the guard lives in
 * the two delegate methods and covers both spellings.
 *
 * <p>Assembly note (same limitation as {@code EstrusFeedbackControllerTest}):
 * standalone MockMvc does not evaluate {@code @PreAuthorize} role guards;
 * they are enforced by method security in the full application context and
 * out of scope here. {@code FarmScopeInterceptor} is likewise not part of
 * the standalone chain.</p>
 */
@ExtendWith(MockitoExtension.class)
class AlertControllerTest {

    private static final long FARM_ID = 10L;
    private static final long OTHER_FARM_ID = 20L;
    private static final long TENANT_ID = 42L;
    private static final long ALERT_ID = 11L;
    private static final long OTHER_ALERT_ID = 12L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/alerts";
    private static final Long USER_ID = 9L;

    @Mock
    private AlertApplicationService alertApplicationService;
    @Mock
    private AlertFeedbackService alertFeedbackService;

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private SiteRepository siteRepository;

    @Mock
    private LivestockRepository livestockRepository;

    @Mock
    private FenceRepository fenceRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        AppOwnershipGuard guard = new AppOwnershipGuard(livestockRepository, fenceRepository, alertRepository, siteRepository);
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new AlertController(alertApplicationService, alertFeedbackService, guard))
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

    private void givenAlert(Long id, Long farmId) {
        Alert alert = new Alert();
        alert.setId(id);
        alert.setFarmId(farmId);
        when(alertRepository.findById(id)).thenReturn(Optional.of(alert));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    // ── Single-alert ownership guard (GitLab #60) ─────────────────

    @Nested
    class SingleAlertOwnershipGuard {

        @Test
        void crossFarmAlertDetailYieldsNotFound() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, OTHER_FARM_ID);

            mvc.perform(get(BASE + "/" + ALERT_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void unknownAlertDetailYieldsNotFound() throws Exception {
            loginAs();
            when(alertRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(get(BASE + "/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void crossFarmMarkReadYieldsNotFound() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE + "/" + ALERT_ID + "/read"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void crossFarmDismissYieldsNotFound() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE + "/" + ALERT_ID + "/dismiss"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void crossFarmAcknowledgeYieldsNotFound() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE + "/" + ALERT_ID + "/acknowledge"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void crossFarmHandleYieldsNotFound() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE + "/" + ALERT_ID + "/handle"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void crossFarmArchiveYieldsNotFound() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE + "/" + ALERT_ID + "/archive"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        /** Same-farm id passes the guard and reaches the service. */
        @Test
        void sameFarmMarkReadPasses() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, FARM_ID);
            when(alertApplicationService.markRead(ALERT_ID, USER_ID)).thenReturn(null);

            mvc.perform(post(BASE + "/" + ALERT_ID + "/read"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(alertApplicationService).markRead(ALERT_ID, USER_ID);
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsAlertGuard() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            lenient().when(alertRepository.findById(ALERT_ID))
                    .thenReturn(Optional.of(alertOf(ALERT_ID, OTHER_FARM_ID)));
            when(alertApplicationService.markRead(ALERT_ID, USER_ID)).thenReturn(null);

            mvc.perform(post(BASE + "/" + ALERT_ID + "/read"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(alertApplicationService).markRead(ALERT_ID, USER_ID);
            verifyNoInteractions(alertRepository);
        }
    }

    // ── Batch endpoints: all-or-nothing ownership ─────────────────

    @Nested
    class BatchOwnershipGuard {

        private static final String batchBody =
                "{\"alertIds\":[\"" + ALERT_ID + "\",\"" + OTHER_ALERT_ID + "\"]}";

        /** alert 11 same farm, alert 12 on another farm. */
        private void givenMixedFarms() {
            givenAlert(ALERT_ID, FARM_ID);
            givenAlert(OTHER_ALERT_ID, OTHER_FARM_ID);
        }

        private void givenSameFarmBatch() {
            givenAlert(ALERT_ID, FARM_ID);
            givenAlert(OTHER_ALERT_ID, FARM_ID);
        }

        @Test
        void batchReadWithForeignIdIsAllOrNothing() throws Exception {
            loginAs();
            givenMixedFarms();

            mvc.perform(post(BASE + "/batch-read")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchBody))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void batchDismissWithForeignIdIsAllOrNothing() throws Exception {
            loginAs();
            givenMixedFarms();

            mvc.perform(post(BASE + "/batch-dismiss")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchBody))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void batchHandleWithForeignIdIsAllOrNothing() throws Exception {
            loginAs();
            givenMixedFarms();

            mvc.perform(post(BASE + "/batch-handle")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchBody))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(alertApplicationService);
        }

        @Test
        void batchReadAllSameFarmCallsServiceOnce() throws Exception {
            loginAs();
            givenSameFarmBatch();
            when(alertApplicationService.batchRead(
                    org.mockito.ArgumentMatchers.anyList(), org.mockito.ArgumentMatchers.eq(USER_ID)))
                    .thenReturn(2);

            mvc.perform(post(BASE + "/batch-read")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.count").value(2));

            verify(alertApplicationService, times(1)).batchRead(
                    org.mockito.ArgumentMatchers.anyList(), org.mockito.ArgumentMatchers.eq(USER_ID));
        }

        @Test
        void batchDismissAllSameFarmInvokesPerAlertDismiss() throws Exception {
            loginAs();
            givenSameFarmBatch();
            when(alertApplicationService.dismiss(
                    org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.eq(USER_ID)))
                    .thenReturn(null);

            mvc.perform(post(BASE + "/batch-dismiss")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.dismissed").value(2))
                    .andExpect(jsonPath("$.data.skipped").value(0));

            verify(alertApplicationService, times(2)).dismiss(
                    org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.eq(USER_ID));
        }

        @Test
        void batchHandleAllSameFarmInvokesPerAlertHandle() throws Exception {
            loginAs();
            givenSameFarmBatch();
            when(alertApplicationService.handle(
                    org.mockito.ArgumentMatchers.any(
                            com.smartlivestock.ranch.application.command.HandleAlertCommand.class)))
                    .thenReturn(null);

            mvc.perform(post(BASE + "/batch-handle")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.handledCount").value(2));

            verify(alertApplicationService, times(2)).handle(
                    org.mockito.ArgumentMatchers.any(
                            com.smartlivestock.ranch.application.command.HandleAlertCommand.class));
        }
    }

    private static Alert alertOf(Long id, Long farmId) {
        Alert alert = new Alert();
        alert.setId(id);
        alert.setFarmId(farmId);
        return alert;
    }

    // ── NEEDS_ON_SITE dismiss (alert-count-unification spec §2.2): the ──
    // ── ranch-side confirm path must answer 200, not a 4xx skip.      ──

    @Nested
    class NeedsOnSiteDismiss {

        @Test
        void dismissEndpointAnswersOkForNeedsOnSiteRow() throws Exception {
            loginAs();
            givenAlert(ALERT_ID, FARM_ID);
            Alert row = alertOf(ALERT_ID, FARM_ID);
            row.setStatus(com.smartlivestock.ranch.domain.model.AlertStatus.NEEDS_ON_SITE);
            row.setType(com.smartlivestock.ranch.domain.model.AlertType.DEVICE_OFFLINE);
            row.setSeverity(com.smartlivestock.ranch.domain.model.Severity.WARNING);
            when(alertApplicationService.dismiss(ALERT_ID, USER_ID))
                    .thenReturn(com.smartlivestock.ranch.application.dto.AlertDto.from(row, "msg", null));

            mvc.perform(post(BASE + "/" + ALERT_ID + "/dismiss"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"))
                    .andExpect(jsonPath("$.data.status").value("NEEDS_ON_SITE"));

            verify(alertApplicationService).dismiss(ALERT_ID, USER_ID);
        }
    }
}
