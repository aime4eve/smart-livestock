package com.smartlivestock.identity.interfaces.b2b;

import com.smartlivestock.identity.application.FarmApplicationService;
import com.smartlivestock.identity.application.dto.FarmDto;
import com.smartlivestock.identity.application.facade.B2bFacade;
import com.smartlivestock.identity.domain.model.Farm;
import com.smartlivestock.identity.domain.model.Role;
import com.smartlivestock.identity.domain.model.User;
import com.smartlivestock.identity.domain.repository.FarmRepository;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.domain.port.dto.InstallationDto;
import com.smartlivestock.identity.domain.port.dto.LivestockDto;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.security.PasswordHasher;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * NIX-202: B-side dashboard device caliber — farm device counts come from
 * the IoT port (active installations, deduplicated) and the online rate is
 * runtimeStatus-based over the farm-bound fleet, null when the fleet is empty.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class B2bControllerTest {

    private static final Long TENANT_ID = 7L;
    private static final Long FARM_ID = 1L;

    @Mock
    private FarmRepository farmRepository;
    @Mock
    private FarmApplicationService farmApplicationService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserFarmAssignmentRepository assignmentRepository;
    @Mock
    private B2bFacade b2bFacade;
    @Mock
    private PasswordHasher passwordHasher;

    private B2bController controller;

    @BeforeEach
    void setUp() {
        controller = new B2bController(farmRepository, farmApplicationService, userRepository,
                assignmentRepository, b2bFacade, passwordHasher);
        TenantContext.setCurrentTenant(TENANT_ID);
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(
                9L, "n", List.of(new SimpleGrantedAuthority("ROLE_B2B_ADMIN"))));
        when(farmApplicationService.listFarmsForCaller(TENANT_ID)).thenReturn(List.of(farmDto()));
        when(assignmentRepository.countByFarmIdAndStatus(FARM_ID, "ACTIVE")).thenReturn(0L);
        when(assignmentRepository.findByFarmIdAndRoleAndStatus(FARM_ID, "OWNER", "ACTIVE"))
                .thenReturn(Optional.empty());
        when(b2bFacade.findLivestockByFarmId(FARM_ID)).thenReturn(List.of(
                new LivestockDto(10L, FARM_ID, "LIV-010", "ANGUS", "FEMALE", null)));
        when(b2bFacade.findAlertsByFarmId(FARM_ID)).thenReturn(List.of());
        when(b2bFacade.findActiveContract(TENANT_ID)).thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private static FarmDto farmDto() {
        return new FarmDto(FARM_ID, TENANT_ID, "Farm A", BigDecimal.ZERO, BigDecimal.ZERO,
                null, "Asia/Shanghai", 480);
    }

    @Test
    @SuppressWarnings("unchecked")
    void dashboardCountsDistinctFarmDevicesAndComputesOnlineRate() {
        // Device 7 re-bound (two live-looking rows from the port) must count once.
        when(b2bFacade.findInstallationsByFarmId(FARM_ID)).thenReturn(List.of(
                new InstallationDto(1L, 7L, 10L, null, null),
                new InstallationDto(2L, 7L, 11L, null, null),
                new InstallationDto(3L, 8L, 11L, null, null)));
        when(b2bFacade.countOnlineDevicesByFarm(FARM_ID)).thenReturn(1L);

        Map<String, Object> data = controller.dashboard().getBody().getData();

        assertThat(((Number) data.get("totalDevices")).longValue()).isEqualTo(2L);
        assertThat((Double) data.get("deviceOnlineRate")).isEqualTo(0.5);
        List<Map<String, Object>> farms = (List<Map<String, Object>>) data.get("farms");
        assertThat(((Number) farms.get(0).get("deviceCount")).longValue()).isEqualTo(2L);
        verify(b2bFacade).findInstallationsByFarmId(FARM_ID);
    }

    @Test
    @SuppressWarnings("unchecked")
    void dashboardOnlineRateIsNullWhenTenantHasNoFarmDevices() {
        when(b2bFacade.findInstallationsByFarmId(FARM_ID)).thenReturn(List.of());
        when(b2bFacade.countOnlineDevicesByFarm(FARM_ID)).thenReturn(0L);

        Map<String, Object> data = bodyOf(controller.dashboard());

        assertThat(((Number) data.get("totalDevices")).longValue()).isZero();
        assertThat(data.get("deviceOnlineRate")).isNull();
    }

    @Test
    void countDevicesForFarmDeduplicatesReboundDevices() {
        when(b2bFacade.findInstallationsByFarmId(FARM_ID)).thenReturn(List.of(
                new InstallationDto(1L, 7L, 10L, null, null),
                new InstallationDto(2L, 7L, 11L, null, null)));

        long count = controller.countDevicesForFarm(FARM_ID);

        assertThat(count).isEqualTo(1L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void dashboardCountsActiveAlertsAsPendingAndSummaries() {
        // Issue #126 顺手修: the dashboard's alert buckets used the V26-retired
        // PENDING/ACKNOWLEDGED spellings and were permanently zero. Only the
        // ACTIVE status counts as open now; resolved/archived rows stay out.
        when(b2bFacade.findInstallationsByFarmId(FARM_ID)).thenReturn(List.of());
        when(b2bFacade.countOnlineDevicesByFarm(FARM_ID)).thenReturn(0L);
        when(b2bFacade.findAlertsByFarmId(FARM_ID)).thenReturn(List.of(
                alert("ACTIVE", "WARNING"),
                alert("ACTIVE", "CRITICAL"),
                alert("PENDING", "WARNING"),          // retired spelling — not open
                alert("AUTO_RESOLVED", "WARNING"),
                alert("NEEDS_ON_SITE", "WARNING")));  // platform-ops only

        Map<String, Object> data = bodyOf(controller.dashboard());

        assertThat(((Number) data.get("pendingAlerts")).intValue()).isEqualTo(2);
        List<Map<String, Object>> summary = (List<Map<String, Object>>) data.get("alertSummary");
        assertThat(summary).hasSize(2);
        assertThat(summary.get(0).get("severity")).isEqualTo("WARNING");
        assertThat(summary.get(1).get("severity")).isEqualTo("CRITICAL");
    }

    private static com.smartlivestock.identity.domain.port.dto.AlertDto alert(
            String status, String severity) {
        return new com.smartlivestock.identity.domain.port.dto.AlertDto(
                31L, FARM_ID, 10L, "DEVICE_OFFLINE", severity, status, "offline");
    }

    private Map<String, Object> bodyOf(ResponseEntity<com.smartlivestock.shared.common.ApiResponse<Map<String, Object>>> response) {
        return response.getBody().getData();
    }

    // ── assignWorker re-add semantics (#168 item 6) ────────────

    private static final Long WORKER_ID = 12L;

    private final org.springframework.context.MessageSource messageSource = messageSource();

    private void farmInTenant() {
        Farm farm = new Farm();
        farm.setTenantId(TENANT_ID);
        when(farmRepository.findById(FARM_ID)).thenReturn(Optional.of(farm));
    }

    private void workerInTenant() {
        when(userRepository.findById(WORKER_ID))
                .thenReturn(Optional.of(new User("hash", "Worker", Role.WORKER, TENANT_ID)));
    }

    private static com.smartlivestock.identity.infrastructure.persistence.entity.UserFarmAssignmentJpaEntity
            assignment(String status) {
        var entity = new com.smartlivestock.identity.infrastructure.persistence.entity.UserFarmAssignmentJpaEntity();
        entity.setUserId(WORKER_ID);
        entity.setFarmId(FARM_ID);
        entity.setRole("WORKER");
        entity.setStatus(status);
        return entity;
    }

    @Test
    void assignWorker_newWorker_savesActiveAssignment() {
        farmInTenant();
        workerInTenant();
        when(assignmentRepository.findByUserIdAndFarmId(WORKER_ID, FARM_ID)).thenReturn(Optional.empty());

        ResponseEntity<com.smartlivestock.shared.common.ApiResponse<Map<String, Object>>> response =
                controller.assignWorker(FARM_ID, Map.of("workerId", WORKER_ID));

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(assignmentRepository).save(WORKER_ID, FARM_ID, "WORKER", "ACTIVE");
        verify(assignmentRepository, never()).updateRoleAndStatus(any(), any(), any(), any());
    }

    @Test
    void assignWorker_activeRow_conflictWithoutWrite() {
        farmInTenant();
        workerInTenant();
        when(assignmentRepository.findByUserIdAndFarmId(WORKER_ID, FARM_ID))
                .thenReturn(Optional.of(assignment("ACTIVE")));

        assertThatThrownBy(() -> controller.assignWorker(FARM_ID, Map.of("workerId", WORKER_ID)))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> {
                    ApiException apiException = (ApiException) e;
                    assertThat(apiException.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                    // The raw key rides on the exception; the GlobalExceptionHandler
                    // resolves it per Accept-Language, so both bundles must know it.
                    assertThat(apiException.getMessage()).isEqualTo("identity.workerAlreadyInFarm");
                    assertThat(messageSource.getMessage(
                                    "identity.workerAlreadyInFarm", null, Locale.SIMPLIFIED_CHINESE))
                            .isNotBlank().isNotEqualTo("identity.workerAlreadyInFarm");
                    assertThat(messageSource.getMessage(
                                    "identity.workerAlreadyInFarm", null, Locale.ENGLISH))
                            .isNotBlank().isNotEqualTo("identity.workerAlreadyInFarm");
                });
        verify(assignmentRepository, never()).save(any(), any(), any(), any());
        verify(assignmentRepository, never()).updateRoleAndStatus(any(), any(), any(), any());
    }

    @Test
    void assignWorker_disabledRow_reactivatesAsWorker() {
        farmInTenant();
        workerInTenant();
        when(assignmentRepository.findByUserIdAndFarmId(WORKER_ID, FARM_ID))
                .thenReturn(Optional.of(assignment("DISABLED")));

        ResponseEntity<com.smartlivestock.shared.common.ApiResponse<Map<String, Object>>> response =
                controller.assignWorker(FARM_ID, Map.of("workerId", WORKER_ID));

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(assignmentRepository).updateRoleAndStatus(WORKER_ID, FARM_ID, "WORKER", "ACTIVE");
        verify(assignmentRepository, never()).save(any(), any(), any(), any());
    }

    @Test
    void assignWorker_unknownWorker_reportsMessageKeyWithId() {
        farmInTenant();
        when(userRepository.findById(WORKER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.assignWorker(FARM_ID, Map.of("workerId", WORKER_ID)))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> {
                    ApiException apiException = (ApiException) e;
                    assertThat(apiException.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
                    assertThat(apiException.getMessage()).isEqualTo("identity.userNotFoundWithId");
                    assertThat(apiException.getMessageArgs()).containsExactly(WORKER_ID);
                });
        // Both bundles resolve the key and interpolate the id verbatim (no
        // locale number grouping), never falling back to the raw key.
        assertThat(messageSource.getMessage("identity.userNotFoundWithId",
                new Object[]{WORKER_ID}, Locale.SIMPLIFIED_CHINESE))
                .contains(String.valueOf(WORKER_ID)).isNotEqualTo("identity.userNotFoundWithId");
        assertThat(messageSource.getMessage("identity.userNotFoundWithId",
                new Object[]{WORKER_ID}, Locale.ENGLISH))
                .contains(String.valueOf(WORKER_ID)).isNotEqualTo("identity.userNotFoundWithId");
    }

    /**
     * Spring Boot's auto-configured MessageSource equivalent (basename
     * "messages", UTF-8): the very bundle the GlobalExceptionHandler's
     * MessageResolver falls back to, so key equality in the assertions above
     * proves the controller raises exactly that key and the key resolves to
     * real copy rather than falling back to itself.
     */
    private static org.springframework.context.MessageSource messageSource() {
        org.springframework.context.support.ResourceBundleMessageSource source =
                new org.springframework.context.support.ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding("UTF-8");
        return source;
    }
}
