package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.MovementProfile;
import com.smartlivestock.ranch.infrastructure.persistence.entity.MovementProfileJpaEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Red-green guard for the natural-key insert defect: livestock_id is the
 * @Id without generation, so the fresh-entity path of {@code save} must carry
 * it — otherwise the first insert dies on a null PK and the learned movement
 * threshold silently falls back to the species ceiling (#29 follow-up).
 */
class JpaMovementProfileRepositoryImplTest {

    private SpringDataMovementProfileRepository springDataRepo;
    private JpaMovementProfileRepositoryImpl repo;

    @BeforeEach
    void setUp() {
        springDataRepo = mock(SpringDataMovementProfileRepository.class);
        repo = new JpaMovementProfileRepositoryImpl(springDataRepo);
    }

    private MovementProfile profile(Long livestockId) {
        MovementProfile p = new MovementProfile();
        p.setLivestockId(livestockId);
        p.setFarmId(1L);
        p.setSource(MovementProfile.Source.LEARNED);
        p.setSpeedP50Mps(new BigDecimal("0.4"));
        p.setSpeedP95Mps(new BigDecimal("1.2"));
        p.setSpeedMaxMps(new BigDecimal("2.5"));
        p.setThresholdMps(new BigDecimal("1.5"));
        p.setSampleCount(30);
        p.setQualifiedDays(7);
        return p;
    }

    @Test
    void insertCarriesTheNaturalKeyOnTheFreshEntity() {
        when(springDataRepo.findById(42L)).thenReturn(Optional.empty());
        when(springDataRepo.save(any(MovementProfileJpaEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        repo.save(profile(42L));

        ArgumentCaptor<MovementProfileJpaEntity> captor =
                ArgumentCaptor.forClass(MovementProfileJpaEntity.class);
        verify(springDataRepo).save(captor.capture());
        assertNotNull(captor.getValue().getLivestockId(), "fresh entity must carry livestock_id");
        assertEquals(42L, captor.getValue().getLivestockId());
        assertEquals(MovementProfile.Source.LEARNED, captor.getValue().getSource());
    }

    @Test
    void updateKeepsTheExistingRowAndCopiesFields() {
        MovementProfileJpaEntity existing = new MovementProfileJpaEntity();
        existing.setLivestockId(42L);
        existing.setFarmId(9L);
        when(springDataRepo.findById(42L)).thenReturn(Optional.of(existing));
        when(springDataRepo.save(any(MovementProfileJpaEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        MovementProfile saved = repo.save(profile(42L));

        assertEquals(42L, saved.getLivestockId());
        assertEquals(1L, saved.getFarmId());
        assertEquals(new BigDecimal("1.5"), saved.getThresholdMps());
        assertEquals(30, saved.getSampleCount());
    }
}
