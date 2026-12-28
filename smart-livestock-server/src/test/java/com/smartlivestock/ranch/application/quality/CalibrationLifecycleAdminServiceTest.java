package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.identity.domain.model.AuditLog;
import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Lifecycle plan 2026-12-19 Task 6: the ranch-side A5/A6 admin writers
 * (spec §2.1 writers 2/3). Pins the review-mandated behaviours — S2
 * (invalidation scope = ALL completed sessions via the repository carrier),
 * S7 (operator audit mandatory + audit log written), S4 + P2-3 (future
 * trust start rejected 400 BEFORE any write; explicit null CLEARS the
 * column; pre-floor values clamped) and the writer-2 "reset, not
 * NULL-only" semantics that deliberately differ from markTrustStart.
 */
@ExtendWith(MockitoExtension.class)
class CalibrationLifecycleAdminServiceTest {

    private static final Long DEVICE_ID = 7L;
    private static final Long OPERATOR_USER_ID = 2L;
    private static final Instant LOWER_BOUND =
            TrustStartPolicy.TRUST_START_LOWER_BOUND;

    @Mock
    private DeviceCalibrationSessionRepository sessionRepository;
    @Mock
    private DeviceGpsQualityRepository qualityRepository;
    @Mock
    private DeviceGpsQualityRecomputeService recomputeService;
    @Mock
    private IoTQueryPort iotQueryPort;
    @Mock
    private AuditLogRepository auditLogRepository;

    private CalibrationLifecycleAdminService service;

    @BeforeEach
    void setUp() {
        service = new CalibrationLifecycleAdminService(sessionRepository,
                qualityRepository, recomputeService, iotQueryPort, auditLogRepository);
    }

    private void deviceExists() {
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.of("ACTIVE"));
    }

    // ── A5: invalidation registration ────────────────────────────────────

    @Nested
    class Invalidate {

        @Test
        void invalidatesThroughBulkCarrierAndReturnsCount() {
            deviceExists();
            // The S2 scope lives in the repository carrier; the service must
            // route through it (all COMPLETED sessions) and surface the row
            // count — second-newest sessions included by construction.
            when(sessionRepository.invalidateCompletedSessions(
                    eq(DEVICE_ID), any(Instant.class), eq("FIRMWARE_UPGRADE"))).thenReturn(2);

            CalibrationLifecycleAdminService.InvalidationResult result =
                    service.invalidate(DEVICE_ID, "FIRMWARE_UPGRADE", "ops@platform", OPERATOR_USER_ID);

            assertThat(result.deviceId()).isEqualTo(DEVICE_ID);
            assertThat(result.invalidatedCount()).isEqualTo(2);
            verify(sessionRepository).invalidateCompletedSessions(
                    eq(DEVICE_ID), any(Instant.class), eq("FIRMWARE_UPGRADE"));
        }

        @Test
        void resetsEffectiveSinceToEventMoment_writer2Unconditional() {
            deviceExists();
            when(sessionRepository.invalidateCompletedSessions(
                    anyLong(), any(Instant.class), any())).thenReturn(1);

            CalibrationLifecycleAdminService.InvalidationResult result =
                    service.invalidate(DEVICE_ID, "MANUAL", "ops@platform", OPERATOR_USER_ID);

            // Writer 2 (spec §2.1): the event moment, not a NULL-only policy —
            // an invalidation RESETS an existing trust start. "now" is always
            // past the floor, so the reported value is the raw event moment.
            ArgumentCaptor<Instant> since = ArgumentCaptor.forClass(Instant.class);
            verify(qualityRepository).updateEffectiveSince(eq(DEVICE_ID), since.capture());
            Instant written = since.getValue();
            assertThat(written).isAfter(Instant.now().minusSeconds(60));
            assertThat(written).isBeforeOrEqualTo(Instant.now());
            assertThat(result.effectiveSince()).isEqualTo(written);
        }

        @Test
        void triggersSingleDeviceRecompute() {
            deviceExists();
            when(sessionRepository.invalidateCompletedSessions(
                    anyLong(), any(Instant.class), any())).thenReturn(1);

            service.invalidate(DEVICE_ID, "HARDWARE_SWAP", "ops@platform", OPERATOR_USER_ID);

            // Observable resolver fallthrough: the recompute AFTER the
            // session invalidation is what makes priority 1 empty (S2 4②).
            verify(recomputeService).recompute(DEVICE_ID);
        }

        @Test
        void writesAuditLogWithOperatorReasonAndCount() {
            deviceExists();
            when(sessionRepository.invalidateCompletedSessions(
                    anyLong(), any(Instant.class), any())).thenReturn(3);

            service.invalidate(DEVICE_ID, "LOCATION_PARAM_CHANGE", "ops@platform", OPERATOR_USER_ID);

            ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
            verify(auditLogRepository).save(audit.capture());
            AuditLog saved = audit.getValue();
            assertThat(saved.getEventType()).isEqualTo("CALIBRATION_INVALIDATED");
            assertThat(saved.getUserId()).isEqualTo(OPERATOR_USER_ID);
            assertThat(saved.getOperatorRole()).isEqualTo("PLATFORM_ADMIN");
            Map<String, Object> details = saved.getDetails();
            assertThat(details.get("deviceId")).isEqualTo(DEVICE_ID);
            assertThat(details.get("reason")).isEqualTo("LOCATION_PARAM_CHANGE");
            assertThat(details.get("operator")).isEqualTo("ops@platform");
            assertThat(details.get("invalidatedSessionCount")).isEqualTo(3);
        }

        @Test
        void rejectsUnknownReason400() {
            // No deviceExists() stub here: the reason whitelist check throws
            // BEFORE the device lookup, so a stub would go unconsumed (strict).
            assertThatThrownBy(() -> service.invalidate(
                    DEVICE_ID, "NOT_A_REASON", "ops@platform", OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.calibrationReasonInvalid"));
            verify(sessionRepository, never()).invalidateCompletedSessions(
                    anyLong(), any(), any());
            verify(qualityRepository, never()).updateEffectiveSince(anyLong(), any());
        }

        @Test
        void rejectsMissingOperator400() {
            // No stubs: the operator check precedes everything (review S7).
            assertThatThrownBy(() -> service.invalidate(
                    DEVICE_ID, "MANUAL", " ", OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.operatorRequired"));
            verify(auditLogRepository, never()).save(any());
        }

        @Test
        void rejectsUnknownDevice404() {
            when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.invalidate(
                    DEVICE_ID, "MANUAL", "ops@platform", OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.deviceNotFound"));
            verify(qualityRepository, never()).updateEffectiveSince(anyLong(), any());
            verify(recomputeService, never()).recompute(anyLong());
        }
    }

    // ── A6: manual trust start ───────────────────────────────────────────

    @Nested
    class SetTrustStart {

        @Test
        void writesRequestedValueThroughTargetedCarrier() {
            deviceExists();
            Instant requested = Instant.parse("2026-12-19T08:30:00Z");

            CalibrationLifecycleAdminService.TrustStartResult result =
                    service.setTrustStart(DEVICE_ID, requested, "ops@platform", OPERATOR_USER_ID);

            verify(qualityRepository).updateEffectiveSince(DEVICE_ID, requested);
            assertThat(result.effectiveSince()).isEqualTo(requested);
            // Plan Task 6: A6 does NOT trigger a recompute — the pruning
            // consumes the value at the next recompute (Task 8 wiring).
            verify(recomputeService, never()).recompute(anyLong());
        }

        @Test
        void explicitNullClearsTheColumn_p2_3RollbackHatch() {
            deviceExists();

            CalibrationLifecycleAdminService.TrustStartResult result =
                    service.setTrustStart(DEVICE_ID, null, "ops@platform", OPERATOR_USER_ID);

            // "A null clears the column" — same precedent as
            // updateThresholdOverride (review P2-3).
            verify(qualityRepository).updateEffectiveSince(DEVICE_ID, null);
            assertThat(result.effectiveSince()).isNull();
        }

        @Test
        void futureValueRejected400BeforeAnyWrite_s4() {
            deviceExists();
            Instant future = Instant.now().plusSeconds(3600);

            assertThatThrownBy(() -> service.setTrustStart(
                    DEVICE_ID, future, "ops@platform", OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.trustStartInFuture"));
            // The rejection must precede the write — no silent clamping.
            verify(qualityRepository, never()).updateEffectiveSince(anyLong(), any());
            verify(auditLogRepository, never()).save(any());
        }

        @Test
        void preFloorValueClampedDownToHdopMoment() {
            deviceExists();
            Instant beforeFloor = Instant.parse("2026-12-01T00:00:00Z");

            CalibrationLifecycleAdminService.TrustStartResult result =
                    service.setTrustStart(DEVICE_ID, beforeFloor, "ops@platform", OPERATOR_USER_ID);

            verify(qualityRepository).updateEffectiveSince(DEVICE_ID, LOWER_BOUND);
            assertThat(result.effectiveSince()).isEqualTo(LOWER_BOUND);
        }

        @Test
        void writesAuditLogIncludingClearanceFlag() {
            deviceExists();

            service.setTrustStart(DEVICE_ID, null, "ops@platform", OPERATOR_USER_ID);

            ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
            verify(auditLogRepository).save(audit.capture());
            AuditLog saved = audit.getValue();
            assertThat(saved.getEventType()).isEqualTo("CALIBRATION_TRUST_START_SET");
            assertThat(saved.getDetails().get("operator")).isEqualTo("ops@platform");
            assertThat(saved.getDetails().get("cleared")).isEqualTo(Boolean.TRUE);
        }

        @Test
        void rejectsMissingOperator400() {
            // No stubs: the operator check precedes everything (review S7).
            assertThatThrownBy(() -> service.setTrustStart(
                    DEVICE_ID, Instant.now(), null, OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.operatorRequired"));
            verify(qualityRepository, never()).updateEffectiveSince(anyLong(), any());
        }

        @Test
        void rejectsUnknownDevice404() {
            when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.setTrustStart(
                    DEVICE_ID, Instant.now(), "ops@platform", OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.deviceNotFound"));
            verify(qualityRepository, never()).updateEffectiveSince(anyLong(), any());
        }
    }

    // ── T1-A3: manual synchronous recompute (2026-12-28) ──

    @Nested
    class Recompute {

        @Test
        void recomputesAndReturnsThePersistedQualityRow() {
            deviceExists();
            Instant windowStart = Instant.parse("2026-12-22T00:00:00Z");
            Instant windowEnd = Instant.parse("2026-12-28T00:00:00Z");
            Instant effectiveSince = Instant.parse("2026-12-22T01:34:28Z");
            DeviceGpsQuality row = new DeviceGpsQuality();
            row.setDeviceId(DEVICE_ID);
            row.setSource("HISTORICAL_REST");
            row.setConfidence("HIGH");
            row.setEP95M(new BigDecimal("9.73"));
            row.setEP50M(new BigDecimal("7.10"));
            row.setEStaticM(new BigDecimal("9.73"));
            row.setEStaticSource("CALIBRATION_SESSION");
            row.setSampleCount(34);
            row.setRestSampleCount(34);
            row.setWindowStart(windowStart);
            row.setWindowEnd(windowEnd);
            row.setEffectiveSince(effectiveSince);
            when(recomputeService.recompute(DEVICE_ID)).thenReturn(row);
            when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(row));

            CalibrationLifecycleAdminService.RecomputeResult result =
                    service.recompute(DEVICE_ID, "ops@platform", OPERATOR_USER_ID);

            assertThat(result.deviceId()).isEqualTo(DEVICE_ID);
            assertThat(result.source()).isEqualTo("HISTORICAL_REST");
            assertThat(result.confidence()).isEqualTo("HIGH");
            assertThat(result.eP95M()).isEqualByComparingTo("9.73");
            assertThat(result.eStaticSource()).isEqualTo("CALIBRATION_SESSION");
            assertThat(result.windowStart()).isEqualTo(windowStart);
            assertThat(result.effectiveSince()).isEqualTo(effectiveSince);
            verify(recomputeService).recompute(DEVICE_ID);
            ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
            verify(auditLogRepository).save(audit.capture());
            assertThat(audit.getValue().getEventType()).isEqualTo("GPS_QUALITY_RECOMPUTED");
            assertThat(audit.getValue().getDetails().get("deviceId")).isEqualTo(DEVICE_ID);
        }

        @Test
        void rejectsMissingOperator400() {
            assertThatThrownBy(() -> service.recompute(DEVICE_ID, " ", OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.operatorRequired"));
            verify(recomputeService, never()).recompute(anyLong());
        }

        @Test
        void rejectsUnknownDevice404() {
            when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.recompute(DEVICE_ID, "ops@platform", OPERATOR_USER_ID))
                    .isInstanceOfSatisfying(ApiException.class, e ->
                            assertThat(e.getMessage()).contains("error.deviceNotFound"));
            verify(recomputeService, never()).recompute(anyLong());
        }
    }
}
