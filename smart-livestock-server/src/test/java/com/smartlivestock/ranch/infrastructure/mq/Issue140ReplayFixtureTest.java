package com.smartlivestock.ranch.infrastructure.mq;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure-geometry proof that the issue #140 fixture behaves as documented,
 * evaluated with the REAL {@link SignedDistanceService} and
 * {@link FenceStateClassifier} (no database, no container):
 * every row of the 7-day export is classified against both substitute
 * contours (50 m buffer), so the replay tests downstream can rely on the
 * contour semantics instead of trusting the task description.
 */
class Issue140ReplayFixtureTest {

    private static final int BUFFER_METERS = 50;

    private final SignedDistanceService signedDistanceService = new SignedDistanceService();
    private final FenceStateClassifier classifier = new FenceStateClassifier();

    @Test
    void fixtureLoads143RowsAscendingWithTheDocumentedIncidentSplit() {
        List<Issue140ReplayFixture.GpsFix> all = Issue140ReplayFixture.all();
        assertThat(all).hasSize(143);
        assertThat(Issue140ReplayFixture.incidentFrames()).hasSize(12);
        assertThat(Issue140ReplayFixture.history()).hasSize(131);

        List<Instant> timestamps = all.stream().map(Issue140ReplayFixture.GpsFix::recordedAt).toList();
        assertThat(timestamps).isSorted();
        assertThat(Set.copyOf(timestamps)).hasSameSizeAs(timestamps);
    }

    @Test
    void noRowEverEntersTheStandInContourOrItsBuffer() {
        Fence standIn = fence(Issue140ReplayFixture.standInContour());
        for (Issue140ReplayFixture.GpsFix fix : Issue140ReplayFixture.all()) {
            FenceState state = classify(standIn, fix);
            assertThat(state)
                    .as("row %s must stay outside the moved-away contour", fix.recordedAt())
                    .isNotIn(FenceState.SAFE, FenceState.APPROACHING);
        }
    }

    @Test
    void controlContourMatchesTheDocumentedIncidentSemantics() {
        Fence control = fence(Issue140ReplayFixture.controlContour());
        List<Issue140ReplayFixture.GpsFix> incident = Issue140ReplayFixture.incidentFrames();

        // Frames 1-7, 10, 11 rest inside the pen; frame 8 is ~172 m beyond
        // the edge (FAR); frames 9 and 12 are the drift points (not asserted
        // beyond "never inside": the engine treats them as untrusted).
        for (int i = 0; i < incident.size(); i++) {
            FenceState state = classify(control, incident.get(i));
            if (i == 7) {
                assertThat(state).as("incident frame 8").isEqualTo(FenceState.FAR);
            } else if (i != 8 && i != 11) {
                assertThat(state).as("incident frame " + (i + 1)).isEqualTo(FenceState.SAFE);
            }
        }
    }

    @Test
    void historyFramesRestInsideControlExceptTwoDocumentedOutliers() {
        Fence control = fence(Issue140ReplayFixture.controlContour());

        // The real export carries two pre-incident frames off the resting
        // cluster; they are part of the device's true 7-day history and the
        // replay relies on them being harmless (both are fed while no fence
        // exists yet): the 2026-12-15 drift point ~4.7 km out, and the
        // shallow 2026-12-16 02:49 excursion 6.8 m beyond the edge (inside
        // the buffer band, engine state JUST_LEFT).
        Set<Instant> outliers = Set.of(
                Instant.parse("2026-12-15T08:33:05.000Z"),
                Instant.parse("2026-12-16T02:49:00.000Z"));

        List<Issue140ReplayFixture.GpsFix> history = Issue140ReplayFixture.history();
        // (the two outlier instants are indeed part of the history set)
        assertThat(history.stream().map(Issue140ReplayFixture.GpsFix::recordedAt))
                .containsAll(outliers);

        List<Instant> unexpected = history.stream()
                .filter(fix -> !outliers.contains(fix.recordedAt()))
                .filter(fix -> {
                    FenceState state = classify(control, fix);
                    return state != FenceState.SAFE && state != FenceState.APPROACHING;
                })
                .map(Issue140ReplayFixture.GpsFix::recordedAt)
                .toList();
        assertThat(unexpected)
                .as("history rows outside the resting cluster besides the two outliers")
                .isEmpty();

        // The outliers themselves stay pinned to their exact states so any
        // fixture drift surfaces here instead of as a confusing replay failure.
        assertThat(classify(control, fixAt(history, "2026-12-15T08:33:05.000Z")))
                .isEqualTo(FenceState.FAR);
        assertThat(classify(control, fixAt(history, "2026-12-16T02:49:00.000Z")))
                .isEqualTo(FenceState.JUST_LEFT);
    }

    private static Issue140ReplayFixture.GpsFix fixAt(List<Issue140ReplayFixture.GpsFix> rows,
                                                      String instant) {
        Instant at = Instant.parse(instant);
        return rows.stream().filter(fix -> fix.recordedAt().equals(at)).findFirst().orElseThrow();
    }

    private Fence fence(List<GpsCoordinate> vertices) {
        Fence fence = new Fence();
        fence.setVertices(vertices);
        fence.setBufferDistance(BUFFER_METERS);
        return fence;
    }

    private FenceState classify(Fence fence, Issue140ReplayFixture.GpsFix fix) {
        SignedDistanceService.FenceDistance distance = signedDistanceService.evaluate(
                fence, new GpsCoordinate(fix.latitude(), fix.longitude()));
        assertThat(distance.valid()).as("valid ring for %s", fence.getVertices()).isTrue();
        return classifier.classify(distance.signedDistance(), fence.getBufferDistance());
    }
}
