package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.command.CreateLivestockCommand;
import com.smartlivestock.ranch.application.command.UpdateLivestockCommand;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.port.HealthQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.domain.port.IoTCommandPort;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class LivestockApplicationServiceTest {

    @Mock
    private LivestockRepository livestockRepository;

    @Mock
    private HealthQueryPort healthQueryPort;

    @Mock
    private IoTQueryPort iotQueryPort;

    @Mock
    private IoTCommandPort iotCommandPort;

    @Mock
    private SignalRevisionService signalRevisionService;

    @Mock
    private SignalLocationProjectionService signalLocationProjectionService;

    @InjectMocks
    private LivestockApplicationService service;

    private CreateLivestockCommand createCommand() {
        return new CreateLivestockCommand(1L, "COW-001", "安格斯", "MALE",
                LocalDate.of(2024, 3, 15), new BigDecimal("450.5"));
    }

    @Test
    void shouldCreateLivestockWithAllFields() {
        when(livestockRepository.findByLivestockCode("COW-001")).thenReturn(Optional.empty());
        when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> {
            Livestock l = inv.getArgument(0);
            l.setId(10L);
            return l;
        });

        var result = service.createLivestock(createCommand());

        assertThat(result.livestockCode()).isEqualTo("COW-001");
        // Chinese alias is normalized to the canonical code (V20260702150000).
        assertThat(result.breed()).isEqualTo("ANGUS");
        assertThat(result.gender()).isEqualTo("MALE");
        assertThat(result.weight()).isEqualByComparingTo(new BigDecimal("450.5"));
        verify(signalRevisionService).bumpStatus(
                1L, SignalEventType.LIVESTOCK_CHANGED, "LIVESTOCK", 10L);
    }

    @Test
    void shouldNormalizeLowercaseBreedAndGender() {
        when(livestockRepository.findByLivestockCode("COW-002")).thenReturn(Optional.empty());
        when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> {
            Livestock l = inv.getArgument(0);
            l.setId(11L);
            return l;
        });

        var cmd = new CreateLivestockCommand(1L, "COW-002", "simmental", "female",
                LocalDate.of(2025, 1, 10), new BigDecimal("380"));
        var result = service.createLivestock(cmd);

        assertThat(result.breed()).isEqualTo("SIMMENTAL");
        assertThat(result.gender()).isEqualTo("FEMALE");
    }

    @Test
    void shouldDefaultBlankBreedToOther() {
        when(livestockRepository.findByLivestockCode("COW-003")).thenReturn(Optional.empty());
        when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> {
            Livestock l = inv.getArgument(0);
            l.setId(12L);
            return l;
        });

        var cmd = new CreateLivestockCommand(1L, "COW-003", null, null,
                LocalDate.of(2025, 1, 10), new BigDecimal("380"));
        var result = service.createLivestock(cmd);

        assertThat(result.breed()).isEqualTo("OTHER");
        assertThat(result.gender()).isNull();
    }

    @Test
    void shouldRejectUnknownBreedWithValidationError() {
        when(livestockRepository.findByLivestockCode("COW-004")).thenReturn(Optional.empty());

        var cmd = new CreateLivestockCommand(1L, "COW-004", "夏洛莱", "FEMALE",
                LocalDate.of(2025, 1, 10), new BigDecimal("380"));

        assertThatThrownBy(() -> service.createLivestock(cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
        verify(livestockRepository, never()).save(any());
    }

    @Test
    void shouldRejectInvalidGenderWithValidationError() {
        when(livestockRepository.findByLivestockCode("COW-005")).thenReturn(Optional.empty());

        var cmd = new CreateLivestockCommand(1L, "COW-005", "ANGUS", "unknown",
                LocalDate.of(2025, 1, 10), new BigDecimal("380"));

        assertThatThrownBy(() -> service.createLivestock(cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void shouldRejectDuplicateLivestockCode() {
        Livestock existing = new Livestock();
        existing.setId(99L);
        when(livestockRepository.findByLivestockCode("COW-001")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.createLivestock(createCommand()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                });
    }

    @Test
    void shouldUpdateLivestockFields() {
        Livestock existing = new Livestock(1L, "COW-001", "安格斯", "MALE",
                LocalDate.of(2024, 3, 15), new BigDecimal("450"));
        existing.setId(10L);
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> inv.getArgument(0));

        var cmd = new UpdateLivestockCommand("COW-001", "和牛", "FEMALE",
                LocalDate.of(2024, 5, 1), new BigDecimal("500"));
        var result = service.updateLivestock(10L, cmd);

        assertThat(result.breed()).isEqualTo("WAGYU");
        assertThat(result.gender()).isEqualTo("FEMALE");
        assertThat(result.weight()).isEqualByComparingTo(new BigDecimal("500"));
        verify(signalRevisionService).bumpStatus(
                1L, SignalEventType.LIVESTOCK_CHANGED, "LIVESTOCK", 10L);
    }

    @Test
    void shouldRejectUpdateWithDuplicateCode() {
        Livestock existing = new Livestock(1L, "COW-001", "安格斯", "MALE",
                LocalDate.of(2024, 3, 15), new BigDecimal("450"));
        existing.setId(10L);
        Livestock other = new Livestock(2L, "COW-002", "和牛", "FEMALE",
                LocalDate.of(2024, 5, 1), new BigDecimal("500"));
        other.setId(20L);

        when(livestockRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(livestockRepository.findByLivestockCode("COW-002")).thenReturn(Optional.of(other));

        var cmd = new UpdateLivestockCommand("COW-002", "和牛", "FEMALE",
                LocalDate.of(2024, 5, 1), new BigDecimal("500"));
        assertThatThrownBy(() -> service.updateLivestock(10L, cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                });
    }

    @Test
    void shouldCascadeUninstallDevicesOnDelete() {
        Livestock existing = new Livestock(1L, "COW-001", "安格斯", "MALE",
                LocalDate.of(2024, 3, 15), new BigDecimal("450"));
        existing.setId(10L);
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(existing));
        // No exception expected — cascade uninstall should happen silently
        service.deleteLivestock(10L);
        verify(iotCommandPort).removeAllActiveInstallations(10L);
        verify(livestockRepository).deleteById(10L);
        verify(signalRevisionService).bumpStatus(
                1L, SignalEventType.LIVESTOCK_CHANGED, "LIVESTOCK", 10L);
    }

    // ── Detail markedSource enrichment (plan Task 6) ──────────────

    private Livestock detailLivestock() {
        Livestock livestock = new Livestock(1L, "COW-001", "安格斯", "MALE",
                LocalDate.of(2024, 3, 15), new BigDecimal("450"));
        livestock.setId(10L);
        return livestock;
    }

    @Test
    void detailCarriesMarkedSourceWhenLivestockIsMarked() {
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(detailLivestock()));
        when(iotQueryPort.findActiveDevicesByLivestockIds(any())).thenReturn(java.util.Map.of());
        var markedAt = java.time.Instant.parse("2026-09-29T02:00:00Z");
        when(healthQueryPort.findMarkedSourceByLivestockId(10L))
                .thenReturn(Optional.of(new HealthQueryPort.MarkedSourceState(
                        "口蹄疫疑似", markedAt, 12)));

        var result = service.getLivestock(10L);

        assertThat(result.markedSource()).isNotNull();
        assertThat(result.markedSource().diseaseType()).isEqualTo("口蹄疫疑似");
        assertThat(result.markedSource().markedAt()).isEqualTo(markedAt);
        assertThat(result.markedSource().contactCount()).isEqualTo(12);
    }

    @Test
    void detailLeavesMarkedSourceNullWhenUnmarked() {
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(detailLivestock()));
        when(iotQueryPort.findActiveDevicesByLivestockIds(any())).thenReturn(java.util.Map.of());
        when(healthQueryPort.findMarkedSourceByLivestockId(10L)).thenReturn(Optional.empty());

        var result = service.getLivestock(10L);

        assertThat(result.markedSource()).isNull();
    }

    @Test
    void listByFarmDerivesHealthFromSnapshotsInsteadOfStaticColumn() {
        Livestock sick = detailLivestock();
        Livestock plain = new Livestock(1L, "COW-002", "和牛", "FEMALE",
                LocalDate.of(2024, 5, 1), new BigDecimal("500"));
        plain.setId(20L);
        when(livestockRepository.findByFarmId(1L)).thenReturn(java.util.List.of(sick, plain));
        // The snapshot says FEVER; the static column would report HEALTHY.
        when(healthQueryPort.findHealthByFarmId(1L)).thenReturn(java.util.List.of(
                new HealthQueryPort.LivestockHealthState(10L, "FEVER", "NORMAL",
                        0, null, null, null, null)));

        var result = service.listByFarm(1L);

        // NIX-198: the snapshot drives the status on every list surface.
        assertThat(result.get(0).healthStatus()).isEqualTo("WARNING");
        // No snapshot → never alarming.
        assertThat(result.get(1).healthStatus()).isEqualTo("NORMAL");
    }

    @Test
    void listByFarmResolvesLocalizedBreedNamesToCanonicalCodes() {
        when(healthQueryPort.findHealthByFarmId(1L)).thenReturn(java.util.List.of());
        when(livestockRepository.findByFarmIdAndKeyword(eq(1L), eq("安格斯"), any(), eq(0), eq(20)))
                .thenReturn(java.util.List.of());
        when(livestockRepository.countByFarmIdAndKeyword(eq(1L), eq("安格斯"), any()))
                .thenReturn(0L);

        var result = service.listByFarm(1L, "安格斯", 1, 20);

        assertThat(result.items()).isEmpty();
        // The localized label must reach the query as its canonical breed code.
        verify(livestockRepository).countByFarmIdAndKeyword(1L, "安格斯", java.util.List.of("ANGUS"));
    }

    @Test
    void detailDerivesHealthStatusFromSnapshot() {
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(detailLivestock()));
        when(healthQueryPort.findHealthByLivestockId(10L)).thenReturn(Optional.of(
                new HealthQueryPort.LivestockHealthState(10L, "CRITICAL", "NORMAL",
                        0, new BigDecimal("41.2"), null, null, null)));
        when(iotQueryPort.findActiveDevicesByLivestockIds(any())).thenReturn(java.util.Map.of());
        when(healthQueryPort.findMarkedSourceByLivestockId(10L)).thenReturn(Optional.empty());

        var result = service.getLivestock(10L);

        assertThat(result.healthStatus()).isEqualTo("CRITICAL");
        assertThat(result.bodyTemp()).isEqualByComparingTo(new BigDecimal("41.2"));
    }
}
