package com.smartlivestock.ranch.interfaces.support;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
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
    @Mock private SiteRepository siteRepository;

    private AppOwnershipGuard guard;

    @BeforeEach
    void setUp() {
        guard = new AppOwnershipGuard(livestockRepository, fenceRepository, alertRepository, siteRepository);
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

    /** Captures the ApiException thrown by the call (test helper). */
    private static ApiException capture(Runnable call) {
        try {
            call.run();
        } catch (ApiException e) {
            return e;
        }
        throw new AssertionError("expected ApiException");
    }

    /**
     * The unknown-id rejection and the cross-farm rejection must be byte-for-byte
     * identical (code AND message) — differing messages would let a caller
     * enumerate which ids exist in someone else's farm (existence leak).
     */
    private static void assertIndistinguishable(Runnable unknownCall, Runnable foreignCall) {
        ApiException unknown = capture(unknownCall);
        ApiException foreign = capture(foreignCall);
        assertThat(foreign.getCode()).as("errorCode").isEqualTo(unknown.getCode());
        // The echoed id naturally differs between the two calls; the MESSAGE
        // TEMPLATE before it must not — a suffix like "不存在于该牧场" would
        // let a caller enumerate which ids exist in someone else's scope.
        String unknownTemplate = templateOf(unknown.getMessage());
        String foreignTemplate = templateOf(foreign.getMessage());
        assertThat(foreignTemplate).as("message template").isEqualTo(unknownTemplate);
    }

    private static String templateOf(String message) {
        int suffix = message.lastIndexOf(": ");
        return suffix < 0 ? message : message.substring(0, suffix);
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
        void crossFarm_and_unknown_areIndistinguishable() {
            when(livestockRepository.findById(1L)).thenReturn(Optional.of(inFarmA()));
            when(livestockRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireLivestockInFarm(99L, FARM_A),
                    () -> guard.requireLivestockInFarm(1L, FARM_B));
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
        void crossFarm_and_unknown_areIndistinguishable() {
            when(fenceRepository.findById(2L)).thenReturn(Optional.of(inFarmA()));
            when(fenceRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireFenceInFarm(99L, FARM_A),
                    () -> guard.requireFenceInFarm(2L, FARM_B));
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
    class SiteInFarm {
        private Site inFarmA() {
            Site s = new Site();
            s.setId(4L);
            s.setFarmId(FARM_A);
            return s;
        }

        @Test
        void sameFarm_passes() {
            when(siteRepository.findById(4L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireSiteInFarm(4L, FARM_A)).doesNotThrowAnyException();
        }

        @Test
        void crossFarm_is404() {
            when(siteRepository.findById(4L)).thenReturn(Optional.of(inFarmA()));
            assertNotFound(() -> guard.requireSiteInFarm(4L, FARM_B));
        }

        @Test
        void crossFarm_and_unknown_areIndistinguishable() {
            when(siteRepository.findById(4L)).thenReturn(Optional.of(inFarmA()));
            when(siteRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireSiteInFarm(99L, FARM_A),
                    () -> guard.requireSiteInFarm(4L, FARM_B));
        }

        @Test
        void unknownId_is404() {
            when(siteRepository.findById(99L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireSiteInFarm(99L, FARM_A));
        }

        @Test
        void emptyTenantContext_skipsValidation() {
            TenantContext.clear(); // platform admin direct login
            lenient().when(siteRepository.findById(4L)).thenReturn(Optional.of(inFarmA()));
            assertThatCode(() -> guard.requireSiteInFarm(4L, FARM_B)).doesNotThrowAnyException();
            verifyNoInteractions(siteRepository);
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
        void crossFarm_and_unknown_areIndistinguishable() {
            when(alertRepository.findById(3L)).thenReturn(Optional.of(inFarmA()));
            when(alertRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireAlertInFarm(99L, FARM_A),
                    () -> guard.requireAlertInFarm(3L, FARM_B));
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
