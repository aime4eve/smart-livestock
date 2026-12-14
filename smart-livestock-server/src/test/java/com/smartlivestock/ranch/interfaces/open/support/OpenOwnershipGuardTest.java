package com.smartlivestock.ranch.interfaces.open.support;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * NIX-333: every Open API detail endpoint must prove the addressed resource
 * belongs to the path farm; cross-farm and unknown ids both answer 404 so the
 * response never reveals that the id exists in another farm.
 */
@ExtendWith(MockitoExtension.class)
class OpenOwnershipGuardTest {

    private static final long FARM_A = 10L;
    private static final long FARM_B = 20L;

    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;

    private OpenOwnershipGuard guard;

    @BeforeEach
    void setUp() {
        guard = new OpenOwnershipGuard(livestockRepository, fenceRepository, alertRepository);
    }

    private static void assertNotFound(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private static ApiException capture(Runnable call) {
        try {
            call.run();
        } catch (ApiException e) {
            return e;
        }
        throw new AssertionError("expected ApiException");
    }

    /**
     * 议题 #70 防回潮：unknown-id 与 cross-farm 两条 404 分支的 message 必须逐字
     * 相同（code AND message）——文案不同即存在性 oracle，调用方可据差异探测某 id
     * 是否存在于其他牧场。回显的 id 两次调用天然不同，比较「: 」之前的模板部分。
     */
    private static void assertIndistinguishable(Runnable unknownCall, Runnable foreignCall) {
        ApiException unknown = capture(unknownCall);
        ApiException foreign = capture(foreignCall);
        assertThat(foreign.getCode()).as("errorCode").isEqualTo(unknown.getCode());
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
        void sameFarm_returnsEntity() {
            when(livestockRepository.findById(1L)).thenReturn(Optional.of(inFarmA()));
            assertThat(guard.requireLivestockInFarm(1L, FARM_A).getId()).isEqualTo(1L);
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
        void sameFarm_returnsEntity() {
            when(fenceRepository.findById(2L)).thenReturn(Optional.of(inFarmA()));
            assertThat(guard.requireFenceInFarm(2L, FARM_A).getId()).isEqualTo(2L);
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
        void sameFarm_returnsEntity() {
            when(alertRepository.findById(3L)).thenReturn(Optional.of(inFarmA()));
            assertThat(guard.requireAlertInFarm(3L, FARM_A).getId()).isEqualTo(3L);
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
    }

    @Test
    void livestockIdsOf_collectsFarmIds() {
        Livestock a = new Livestock();
        a.setId(1L);
        Livestock b = new Livestock();
        b.setId(2L);
        when(livestockRepository.findByFarmId(FARM_A)).thenReturn(List.of(a, b));

        assertThat(guard.livestockIdsOf(FARM_A)).containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    void livestockIdsOf_emptyFarm() {
        when(livestockRepository.findByFarmId(FARM_B)).thenReturn(List.of());
        assertThat(guard.livestockIdsOf(FARM_B)).isEmpty();
    }

    /**
     * 议题 #70：三类资源的 unknown-id 与 cross-farm 两条 404 分支 message 必须逐字
     * 相同（模板级），否则文案差异即存在性 oracle（2026-12-14 Web 回归复现）。
     */
    @Nested
    class MessageIndistinguishability {

        @Test
        void livestock_unknownVsCrossFarm_sameMessage() {
            Livestock inFarmA = new Livestock();
            inFarmA.setId(1L);
            inFarmA.setFarmId(FARM_A);
            when(livestockRepository.findById(1L)).thenReturn(Optional.of(inFarmA));
            when(livestockRepository.findById(99L)).thenReturn(Optional.empty());

            assertIndistinguishable(
                    () -> guard.requireLivestockInFarm(99L, FARM_A),
                    () -> guard.requireLivestockInFarm(1L, FARM_B));
        }

        @Test
        void fence_unknownVsCrossFarm_sameMessage() {
            Fence inFarmA = new Fence();
            inFarmA.setId(2L);
            inFarmA.setFarmId(FARM_A);
            when(fenceRepository.findById(2L)).thenReturn(Optional.of(inFarmA));
            when(fenceRepository.findById(99L)).thenReturn(Optional.empty());

            assertIndistinguishable(
                    () -> guard.requireFenceInFarm(99L, FARM_A),
                    () -> guard.requireFenceInFarm(2L, FARM_B));
        }

        @Test
        void alert_unknownVsCrossFarm_sameMessage() {
            Alert inFarmA = new Alert();
            inFarmA.setId(3L);
            inFarmA.setFarmId(FARM_A);
            when(alertRepository.findById(3L)).thenReturn(Optional.of(inFarmA));
            when(alertRepository.findById(99L)).thenReturn(Optional.empty());

            assertIndistinguishable(
                    () -> guard.requireAlertInFarm(99L, FARM_A),
                    () -> guard.requireAlertInFarm(3L, FARM_B));
        }
    }
}
