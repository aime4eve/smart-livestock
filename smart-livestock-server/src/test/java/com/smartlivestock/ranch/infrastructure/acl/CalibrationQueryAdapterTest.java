package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Lifecycle plan 2026-12-19 Task 3: the ranch adapter behind
 * {@code CalibrationQueryPort} — the four-state calibrationStatus matrix,
 * the validity-window freshness read from configuration (review ISS-05),
 * and the markTrustStart clamp + three-branch semantics (review P2-1:
 * row-absent / row-NULL / row-non-NULL, with the INSERT-vs-UPDATE
 * discrimination left to the T2 repository carrier).
 */
@ExtendWith(MockitoExtension.class)
class CalibrationQueryAdapterTest {

    /** V20261219100000 effective moment — the trust-start floor. */
    private static final Instant LOWER_BOUND = Instant.parse("2026-12-18T12:00:00Z");
    private static final Long DEVICE_ID = 7L;

    @Mock
    private DeviceCalibrationSessionRepository sessionRepository;
    @Mock
    private DeviceGpsQualityRepository qualityRepository;

    private CalibrationQueryAdapter adapter() {
        return adapter(new CalibrationProperties());
    }

    private CalibrationQueryAdapter adapter(CalibrationProperties properties) {
        return new CalibrationQueryAdapter(sessionRepository, qualityRepository, properties);
    }

    // ── helpers ──────────────────────────────────────────────────────────

    private DeviceCalibrationSession completedSession(Instant endedAt, String eP90) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(DEVICE_ID);
        session.setStatus("COMPLETED");
        session.setStartedAt(endedAt.minusSeconds(3600));
        session.setEndedAt(endedAt);
        session.setEP90M(eP90 == null ? null : new BigDecimal(eP90));
        return session;
    }

    private DeviceCalibrationSession invalidatedSession(Instant endedAt) {
        DeviceCalibrationSession session = completedSession(endedAt, "8.4");
        session.setInvalidatedAt(Instant.now());
        session.setInvalidationReason("FIRMWARE_UPGRADE");
        return session;
    }

    private void givenTopSession(DeviceCalibrationSession session) {
        when(sessionRepository.findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                DEVICE_ID, "COMPLETED")).thenReturn(Optional.of(session));
    }

    private void givenNoTopSession() {
        when(sessionRepository.findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                DEVICE_ID, "COMPLETED")).thenReturn(Optional.empty());
    }

    private DeviceGpsQuality qualityRow(String eStaticSource, Instant effectiveSince) {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(DEVICE_ID);
        quality.setEStaticSource(eStaticSource);
        quality.setEffectiveSince(effectiveSince);
        return quality;
    }

    // ── four-state matrix (plan Task 3 verification) ─────────────────────

    @Test
    void freshCompletedSessionWithEP90IsValid() {
        Instant endedAt = Instant.now().minusSeconds(3600);
        givenTopSession(completedSession(endedAt, "8.40"));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("CALIBRATION_SESSION", null)));

        CalibrationStatusInfo status = adapter().calibrationStatus(DEVICE_ID);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.VALID);
        assertThat(status.lastSessionAt()).isEqualTo(endedAt);
        assertThat(status.eStaticSource()).isEqualTo("CALIBRATION_SESSION");
        assertThat(adapter().hasValidCalibration(DEVICE_ID)).isTrue();
    }

    @Test
    void expiredSessionIsExpiredAndNotValid() {
        givenTopSession(completedSession(Instant.now().minusSeconds(31L * 86400), "8.40"));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("MODEL_DEFAULT", null)));

        CalibrationStatusInfo status = adapter().calibrationStatus(DEVICE_ID);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.EXPIRED);
        assertThat(adapter().hasValidCalibration(DEVICE_ID)).isFalse();
    }

    @Test
    void freshCompletedSessionWithoutEP90IsDegenerateExpired() {
        givenTopSession(completedSession(Instant.now().minusSeconds(3600), null));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("MODEL_DEFAULT", null)));

        assertThat(adapter().calibrationStatus(DEVICE_ID).status())
                .isEqualTo(CalibrationStatusInfo.Status.EXPIRED);
        assertThat(adapter().hasValidCalibration(DEVICE_ID)).isFalse();
    }

    @Test
    void invalidatedHistoryWithNoUsableSessionIsInvalidated() {
        givenNoTopSession();
        when(sessionRepository.existsByDeviceIdAndInvalidatedAtIsNotNull(DEVICE_ID))
                .thenReturn(true);
        Instant lastActivity = Instant.now().minusSeconds(2L * 86400);
        DeviceCalibrationSession mostRecent = invalidatedSession(lastActivity);
        when(sessionRepository.findByDeviceIdOrderByStartedAtDesc(DEVICE_ID, 1))
                .thenReturn(List.of(mostRecent));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("MODEL_DEFAULT", null)));

        CalibrationStatusInfo status = adapter().calibrationStatus(DEVICE_ID);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.INVALIDATED);
        assertThat(status.lastSessionAt()).isEqualTo(lastActivity.minusSeconds(3600));
        assertThat(adapter().hasValidCalibration(DEVICE_ID)).isFalse();
    }

    @Test
    void noSessionsAtAllIsMissing() {
        givenNoTopSession();
        when(sessionRepository.existsByDeviceIdAndInvalidatedAtIsNotNull(DEVICE_ID))
                .thenReturn(false);
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());

        CalibrationStatusInfo status = adapter().calibrationStatus(DEVICE_ID);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.MISSING);
        assertThat(status.lastSessionAt()).isNull();
        assertThat(status.eStaticSource()).isNull();
        assertThat(adapter().hasValidCalibration(DEVICE_ID)).isFalse();
    }

    /** Same-source guard (review S1): the invalidated-excluding finder is the only read. */
    @Test
    void validityReadsTheInvalidatedExcludingFinderOnly() {
        givenNoTopSession();
        when(sessionRepository.existsByDeviceIdAndInvalidatedAtIsNotNull(DEVICE_ID))
                .thenReturn(false);
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());

        adapter().calibrationStatus(DEVICE_ID);

        verify(sessionRepository)
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        DEVICE_ID, "COMPLETED");
    }

    // ── hasActiveSession flag (TODO #30, 2026-12-21) ─────────────────────

    private DeviceCalibrationSession inProgressSession(Instant startedAt) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(DEVICE_ID);
        session.setStatus("IN_PROGRESS");
        session.setStartedAt(startedAt);
        return session;
    }

    /**
     * The exact TODO #30 scenario: a never-calibrated (MISSING) device with a
     * running session must be distinguishable from a plain never-calibrated
     * one — the flag rides the SAME finder the create gate 409s on.
     */
    @Test
    void inProgressSessionFlagsActiveOnMissingDevice() {
        givenNoTopSession();
        when(sessionRepository.findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                DEVICE_ID, "IN_PROGRESS"))
                .thenReturn(Optional.of(inProgressSession(Instant.now())));
        when(sessionRepository.existsByDeviceIdAndInvalidatedAtIsNotNull(DEVICE_ID))
                .thenReturn(false);
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());

        CalibrationStatusInfo status = adapter().calibrationStatus(DEVICE_ID);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.MISSING);
        assertThat(status.hasActiveSession()).isTrue();
        verify(sessionRepository).findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                DEVICE_ID, "IN_PROGRESS");
    }

    /** No IN_PROGRESS row → the gate would let the create through, flag stays false. */
    @Test
    void withoutInProgressSessionTheFlagStaysDown() {
        givenTopSession(completedSession(Instant.now().minusSeconds(3600), "8.40"));
        when(sessionRepository.findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                DEVICE_ID, "IN_PROGRESS")).thenReturn(Optional.empty());
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("CALIBRATION_SESSION", null)));

        CalibrationStatusInfo status = adapter().calibrationStatus(DEVICE_ID);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.VALID);
        assertThat(status.hasActiveSession()).isFalse();
    }

    /** Re-calibration while the old calibration is still VALID also flags true. */
    @Test
    void recalibrationInProgressFlagsActiveOnValidDevice() {
        givenTopSession(completedSession(Instant.now().minusSeconds(3600), "8.40"));
        when(sessionRepository.findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                DEVICE_ID, "IN_PROGRESS"))
                .thenReturn(Optional.of(inProgressSession(Instant.now())));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("CALIBRATION_SESSION", null)));

        CalibrationStatusInfo status = adapter().calibrationStatus(DEVICE_ID);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.VALID);
        assertThat(status.hasActiveSession()).isTrue();
    }

    /** Freshness reads the configured window — one authority with the resolver (ISS-05). */
    @Test
    void validityWindowFollowsSessionValidityDaysConfig() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setSessionValidityDays(45);
        // 40 days old: outside the default 30, inside the configured 45.
        givenTopSession(completedSession(Instant.now().minusSeconds(40L * 86400), "8.40"));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("CALIBRATION_SESSION", null)));

        assertThat(adapter(properties).hasValidCalibration(DEVICE_ID)).isTrue();
        assertThat(adapter(properties).calibrationStatus(DEVICE_ID).status())
                .isEqualTo(CalibrationStatusInfo.Status.VALID);
    }

    @Test
    void nullDeviceIdShortCircuitsWithoutRepositoryCalls() {
        assertThat(adapter().hasValidCalibration(null)).isFalse();
        assertThat(adapter().calibrationStatus(null).status())
                .isEqualTo(CalibrationStatusInfo.Status.MISSING);
        verifyNoInteractions(sessionRepository, qualityRepository);
    }

    // ── markTrustStart: three branches (review P2-1) ─────────────────────

    @Test
    void markTrustStartOnRowAbsentWritesThroughTheCarrier() {
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());
        Instant requested = Instant.parse("2026-12-19T10:00:00Z");

        adapter().markTrustStart(DEVICE_ID, requested);

        // INSERT vs UPDATE stays inside the carrier — one targeted call.
        verify(qualityRepository).updateEffectiveSince(DEVICE_ID, requested);
    }

    @Test
    void markTrustStartOnRowWithNullEffectiveSinceWritesThroughTheCarrier() {
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("MODEL_DEFAULT", null)));
        Instant requested = Instant.parse("2026-12-19T10:00:00Z");

        adapter().markTrustStart(DEVICE_ID, requested);

        verify(qualityRepository).updateEffectiveSince(DEVICE_ID, requested);
    }

    /** Rebind must not reset (review ISS-05): existing value is kept untouched. */
    @Test
    void markTrustStartOnExistingValueIsAnIdempotentNoop() {
        Instant existing = Instant.parse("2026-12-19T08:00:00Z");
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(qualityRow("CALIBRATION_SESSION", existing)));
        Instant requested = Instant.parse("2026-12-20T10:00:00Z");

        adapter().markTrustStart(DEVICE_ID, requested);

        verify(qualityRepository, never()).updateEffectiveSince(DEVICE_ID, requested);
        verify(qualityRepository, never())
                .updateEffectiveSince(DEVICE_ID, existing);
    }

    // ── markTrustStart: bidirectional clamp (spec §2.1, review S4) ───────

    @Test
    void markTrustStartClampsToLowerBound() {
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());

        adapter().markTrustStart(DEVICE_ID, Instant.parse("2026-12-01T00:00:00Z"));

        verify(qualityRepository).updateEffectiveSince(DEVICE_ID, LOWER_BOUND);
    }

    @Test
    void markTrustStartClampsToUpperBoundAtNow() {
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());
        Instant beforeCall = Instant.now();

        adapter().markTrustStart(DEVICE_ID, beforeCall.plusSeconds(3600));

        ArgumentCaptor<Instant> captor = ArgumentCaptor.forClass(Instant.class);
        verify(qualityRepository).updateEffectiveSince(
                org.mockito.ArgumentMatchers.eq(DEVICE_ID), captor.capture());
        assertThat(captor.getValue())
                .isAfterOrEqualTo(beforeCall)
                .isBeforeOrEqualTo(Instant.now().plusSeconds(5));
    }

    @Test
    void markTrustStartInsideBoundsPassesThroughUnchanged() {
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());
        Instant requested = LOWER_BOUND.plusSeconds(3600);

        adapter().markTrustStart(DEVICE_ID, requested);

        verify(qualityRepository).updateEffectiveSince(DEVICE_ID, requested);
    }

    @Test
    void markTrustStartWithDegenerateArgumentsSkipsTheWrite() {
        adapter().markTrustStart(null, Instant.now());
        adapter().markTrustStart(DEVICE_ID, null);

        verifyNoInteractions(sessionRepository, qualityRepository);
    }
}
