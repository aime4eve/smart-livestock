package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.application.service.AlertFenceNameResolver;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Issue #78 §10.2: the signed-distance snapshot rides in message_args[4]. */
class AlertDtoTest {

    @Test
    void readsTheFifthMessageArgumentAsSignedDistance() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\",-18.0]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isEqualTo(-18.0);
    }

    @Test
    void exposesTheMessageKeySoRebaselineRowsAreIdentifiable() {
        Alert alert = alert("[]");
        alert.setMessageKey("alert.fence.escape.rebased");

        assertThat(AlertDto.from(alert).messageKey())
                .isEqualTo("alert.fence.escape.rebased");
    }

    @Test
    void legacyFourArgumentAlertsHaveNoDistance() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\"]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isNull();
    }

    @Test
    void malformedArgumentsDoNotBreakTheList() {
        Alert alert = alert("not-json");

        assertThat(AlertDto.from(alert).signedDistanceM()).isNull();
    }

    @Test
    void nullDistanceIsAccepted() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\",null]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isNull();
    }

    @Test
    void textualDistanceStillParses() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\",\"12.5\"]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isEqualTo(12.5);
    }

    @Test
    void fenceNameDefaultsToNullUntilTheDetailEndpointEnriches() {
        // The list path constructs the DTO without enrichment (#154).
        assertThat(AlertDto.from(alert("[]")).fenceName()).isNull();
    }

    @Test
    void withReadKeepsTheFenceName() {
        AlertDto enriched = AlertDto.from(alert("[]")).withFenceName("North Boundary");

        AlertDto result = enriched.withRead(true);

        assertThat(result.fenceName()).isEqualTo("North Boundary");
        assertThat(result.read()).isTrue();
    }

    @Test
    void fenceNameComesFromTheAlertsOwnFence() {
        FenceRepository fences = mock(FenceRepository.class);
        LivestockRepository livestockRepository = mock(LivestockRepository.class);
        when(fences.findById(20L)).thenReturn(Optional.of(fence(20L, "boundary", 5L, "North")));

        String name = new AlertFenceNameResolver(fences, livestockRepository)
                .resolve(alert("[]"));

        assertThat(name).isEqualTo("North");
        verifyNoInteractions(livestockRepository);
    }

    @Test
    void fenceNameFallsBackToTheLivestockSiteBoundary() {
        FenceRepository fences = mock(FenceRepository.class);
        LivestockRepository livestockRepository = mock(LivestockRepository.class);
        Livestock livestock = new Livestock();
        livestock.setId(10L);
        livestock.setSiteId(5L);
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(livestock));
        when(fences.findByFarmId(1L)).thenReturn(List.of(
                fence(21L, "sub", 5L, "Paddock"),
                fence(22L, "boundary", 6L, "South Boundary"),
                fence(23L, "boundary", 5L, "North Boundary")));

        // No fence id on the alert, but livestock 10 belongs to site 5.
        Alert alert = new Alert(1L, 10L, null, AlertType.FENCE_APPROACH,
                Severity.WARNING, "fallback");

        assertThat(new AlertFenceNameResolver(fences, livestockRepository).resolve(alert))
                .isEqualTo("North Boundary");
    }

    @Test
    void fenceNameIsNullWhenNoFenceAndNoLivestockSite() {
        FenceRepository fences = mock(FenceRepository.class);
        LivestockRepository livestockRepository = mock(LivestockRepository.class);
        // Livestock not assigned to any site.
        Livestock livestock = new Livestock();
        livestock.setId(10L);
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(livestock));
        when(fences.findByFarmId(1L)).thenReturn(List.of(
                fence(21L, "boundary", 6L, "South Boundary")));

        // Livestock-carried alert without a site: step 2 cannot resolve.
        Alert withoutSite = new Alert(1L, 10L, null, AlertType.TEMPERATURE_ABNORMAL,
                Severity.WARNING, "fallback");
        // Pure device alert: no fence, no livestock at all.
        Alert deviceAlert = new Alert(1L, null, null, 30L, AlertType.DEVICE_LOW_BATTERY,
                Severity.WARNING, "fallback");

        AlertFenceNameResolver resolver = new AlertFenceNameResolver(fences, livestockRepository);

        assertThat(resolver.resolve(withoutSite)).isNull();
        assertThat(resolver.resolve(deviceAlert)).isNull();
    }

    /** Farm 1 / livestock 10 / fence 20 — the fence-scoped baseline alert. */
    private static Alert alert(String messageArgs) {
        Alert alert = new Alert(1L, 10L, 20L, AlertType.FENCE_APPROACH,
                Severity.WARNING, "fallback");
        alert.setId(5L);
        alert.setMessageKey("alert.fence.zoneExit");
        alert.setMessageArgs(messageArgs);
        alert.setPhase("JUST_LEFT");
        return alert;
    }

    private static Fence fence(Long id, String fenceType, Long siteId, String name) {
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFenceType(fenceType);
        fence.setSiteId(siteId);
        fence.setName(name);
        return fence;
    }
}
