package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Review P2-1 (calibration lifecycle Task 2): the effective_since carrier
 * must decide UPDATE vs INSERT by a SELECT existence check — never by the
 * affected-row count, because a 0-row UPDATE cannot distinguish "row
 * absent" from "row present, value already equal". Pure interaction test;
 * the real-DB behaviour lives in the integration testbed (AGENTS §5b).
 */
@ExtendWith(MockitoExtension.class)
class JpaDeviceGpsQualityRepositoryImplTest {

    private static final Long DEVICE_ID = 7L;
    private static final Instant TRUST_START = Instant.parse("2026-12-20T03:00:00Z");

    @Mock
    private SpringDataDeviceGpsQualityRepository springDataRepo;

    @InjectMocks
    private JpaDeviceGpsQualityRepositoryImpl repository;

    @Test
    void existingRow_routesToTargetedUpdateAndNeverInserts() {
        when(springDataRepo.existsById(DEVICE_ID)).thenReturn(true);

        repository.updateEffectiveSince(DEVICE_ID, TRUST_START);

        verify(springDataRepo).updateEffectiveSince(DEVICE_ID, TRUST_START);
        verify(springDataRepo, never())
                .insertMinimalRowWithEffectiveSince(anyLong(), any());
    }

    @Test
    void missingRow_routesToMinimalInsertAndNeverUpdates() {
        when(springDataRepo.existsById(DEVICE_ID)).thenReturn(false);

        repository.updateEffectiveSince(DEVICE_ID, null);

        // null instant (A6 clear on an absent row) goes through the same
        // INSERT carrier — the minimal row then simply has no trust start.
        verify(springDataRepo).insertMinimalRowWithEffectiveSince(DEVICE_ID, null);
        verify(springDataRepo, never()).updateEffectiveSince(anyLong(), any());
    }

    /**
     * The full-row save path (recompute) must stay untouched by the new
     * carrier — same object, same findById→updateEntity→save shape.
     */
    @Test
    void save_keepsExistingFindIdUpdateShape() {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(DEVICE_ID);
        quality.setConfidence("UNCALIBRATED");
        quality.setSource("DEFAULT");
        when(springDataRepo.findById(DEVICE_ID)).thenReturn(Optional.empty());
        when(springDataRepo.save(any(DeviceGpsQualityJpaEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        repository.save(quality);

        verify(springDataRepo).save(any(DeviceGpsQualityJpaEntity.class));
    }
}
