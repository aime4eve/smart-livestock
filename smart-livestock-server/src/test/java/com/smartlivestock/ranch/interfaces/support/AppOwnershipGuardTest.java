package com.smartlivestock.ranch.interfaces.support;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * GitLab #60 batch 1: app-side resource-in-farm guards must answer 404 for
 * cross-farm and unknown ids (existence not revealed), pass same-farm ids,
 * and be skipped entirely when the tenant context is empty (platform admin
 * direct login — by design cross-tenant). Mirrors
 * {@code OpenOwnershipGuardTest} plus the tenant-empty semantics.
 */
@ExtendWith(MockitoExtension.class)
class AppOwnershipGuardTest {

    private static final long FARM_A = 10L;
    private static final long FARM_B = 20L;
    private static final long TENANT_ID = 42L;

    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;

    private AppOwnershipGuard guard;

    @BeforeEach
    void setUp() {
        guard = new AppOwnershipGuard(livestockRepository, fenceRepository, alertRepository);
        TenantContext.setCurrentTenant(TENANT_ID);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private static void assertNotFound(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> org.assertj.core.api.Assertions.assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    @Nested
    class LivestockInFarm {
        private Livestock inFarmA() {
            Livestock l = new Livestock();
            l.setId(1L);
            l.setFarmId(FARM_A);
            return l;
        }

        @Test
        void sameFarm_passes() {
            when(livestockRepository.findById(1L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireLivestockInFarm(1L, FARM_A)).doesNotThrowAnyException();
        }

        @Test
        void crossFarm_is404() {
            when(livestockRepository.findById(1L)).thenReturn(Optional.of(inFarmA()));
            assertNotFound(() -> guard.requireLivestockInFarm(1L, FARM_B));
        }

        @Test
        void unknownId_is404() {
            when(livestockRepository.findById(99L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireLivestockInFarm(99L, FARM_A));
        }

        @Test
        void emptyTenantContext_skipsValidation() {
            TenantContext.clear(); // platform admin direct login
            lenient().when(livestockRepository.findById(1L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireLivestockInFarm(1L, FARM_B)).doesNotThrowAnyException();
            verifyNoInteractions(livestockRepository);
        }
    }

    @Nested
    class FenceInFarm {
        private Fence inFarmA() {
            Fence f = new Fence();
            f.setId(2L);
            f.setFarmId(FARM_A);
            return f;
        }

        @Test
        void sameFarm_passes() {
            when(fenceRepository.findById(2L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireFenceInFarm(2L, FARM_A)).doesNotThrowAnyException();
        }

        @Test
        void crossFarm_is404() {
            when(fenceRepository.findById(2L)).thenReturn(Optional.of(inFarmA()));
            assertNotFound(() -> guard.requireFenceInFarm(2L, FARM_B));
        }

        @Test
        void unknownId_is404() {
            when(fenceRepository.findById(99L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireFenceInFarm(99L, FARM_A));
        }

        @Test
        void emptyTenantContext_skipsValidation() {
            TenantContext.clear(); // platform admin direct login
            lenient().when(fenceRepository.findById(2L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireFenceInFarm(2L, FARM_B)).doesNotThrowAnyException();
            verifyNoInteractions(fenceRepository);
        }
    }

    @Nested
    class AlertInFarm {
        private Alert inFarmA() {
            Alert a = new Alert();
            a.setId(3L);
            a.setFarmId(FARM_A);
            return a;
        }

        @Test
        void sameFarm_passes() {
            when(alertRepository.findById(3L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireAlertInFarm(3L, FARM_A)).doesNotThrowAnyException();
        }

        @Test
        void crossFarm_is404() {
            when(alertRepository.findById(3L)).thenReturn(Optional.of(inFarmA()));
            assertNotFound(() -> guard.requireAlertInFarm(3L, FARM_B));
        }

        @Test
        void unknownId_is404() {
            when(alertRepository.findById(99L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireAlertInFarm(99L, FARM_A));
        }

        @Test
        void emptyTenantContext_skipsValidation() {
            TenantContext.clear(); // platform admin direct login
            lenient().when(alertRepository.findById(3L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireAlertInFarm(3L, FARM_B)).doesNotThrowAnyException();
            verifyNoInteractions(alertRepository);
        }
    }
}
