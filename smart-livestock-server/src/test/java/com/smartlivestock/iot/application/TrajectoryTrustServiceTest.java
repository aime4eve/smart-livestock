package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.dto.GpsLogDto;
import com.smartlivestock.iot.application.dto.TrajectoryPointDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GitLab issue #29 trusted-trajectory marking, on a fixed 24-point sequence
 * (plain JVM, fixed instants — no Docker, no real clock): 19 normal walking
 * fixes at the 30-min cadence + one 500 m / 30 min slow-drift excursion (the
 * issue #24 signature the species ceiling cannot catch) + its fallback fix +
 * one 100 m / 10 s high-speed jump + a landing fix.
 */
class TrajectoryTrustServiceTest {

    private static final double CATTLE_CEILING_MPS = 5.0;

    // issue #24 test-device base coordinates.
    private static final double BASE_LAT = 28.246370;
    private static final double BASE_LNG = 112.852180;
    private static final Instant START = Instant.parse("2026-11-28T08:00:00Z");

    private final TrajectoryTrustService service = new TrajectoryTrustService();

    @Test
    void marksSlowDriftAndHighSpeedJump_trustsNormalWalk_keepsFirstAndLast() {
        List<GpsLogDto> sequence = walkingSequence();

        List<TrajectoryPointDto> marked = service.mark(sequence, CATTLE_CEILING_MPS);

        assertThat(marked).hasSize(24);
        // Endpoints survive the walk: first and last are trusted.
        assertThat(marked.get(0).trusted()).isTrue();
        assertThat(marked.get(23).trusted()).isTrue();

        for (int i = 0; i < marked.size(); i++) {
            TrajectoryPointDto point = marked.get(i);
            switch (i) {
                // Index 19: the 500 m / 30 min slow-drift excursion. Its implied
                // speed (~0.28 m/s) is far under the ceiling — only the
                // single-step jump criterion catches it (issue #29 / #24).
                case 19 -> {
                    assertThat(point.trusted()).isFalse();
                    assertThat(point.untrustedReason())
                            .isEqualTo(TrajectoryTrustService.REASON_SINGLE_STEP_JUMP);
                }
                // Index 22: 100 m in 10 s = 10 m/s > the cattle ceiling.
                case 22 -> {
                    assertThat(point.trusted()).isFalse();
                    assertThat(point.untrustedReason())
                            .isEqualTo(TrajectoryTrustService.REASON_SPEED_CEILING);
                }
                // Every normal walking fix, the fallback fix (index 20, back
                // near the trusted path) and the landing fix (index 23) are
                // all trusted.
                default -> {
                    assertThat(point.trusted())
                            .as("point %d at %s should be trusted", i, point.recordedAt())
                            .isTrue();
                    assertThat(point.untrustedReason()).isNull();
                }
            }
        }
    }

    @Test
    void marksUnorderedInputTheSameAsAscendingInput() {
        // The repository returns newest-first; the verdict must not depend on
        // the caller's order.
        List<GpsLogDto> reversed = new ArrayList<>(walkingSequence());
        java.util.Collections.reverse(reversed);

        List<TrajectoryPointDto> marked = service.mark(reversed, CATTLE_CEILING_MPS);

        assertThat(marked).extracting(TrajectoryPointDto::trusted)
                .containsExactlyElementsOf(
                        service.mark(walkingSequence(), CATTLE_CEILING_MPS)
                                .stream().map(TrajectoryPointDto::trusted).toList());
    }

    @Test
    void gapOverTwelveHoursRebaselinesInsteadOfSuppressing() {
        // Overnight stall: 1 km apart but 13 h later — no speed can be
        // inferred, continuity is broken, both fixes stay trusted (issue #23).
        List<GpsLogDto> logs = List.of(
                log(1L, BASE_LAT, BASE_LNG, "2026-11-28T08:00:00Z"),
                log(2L, BASE_LAT + 0.009, BASE_LNG, "2026-11-28T21:00:00Z"));

        List<TrajectoryPointDto> marked = service.mark(logs, CATTLE_CEILING_MPS);

        assertThat(marked).allSatisfy(p -> assertThat(p.trusted()).isTrue());
    }

    @Test
    void noFixPointIsFlaggedInvalid() {
        List<GpsLogDto> logs = List.of(
                log(1L, BASE_LAT, BASE_LNG, "2026-11-28T08:00:00Z"),
                log(2L, 0.0, 0.0, "2026-11-28T08:30:00Z"),
                log(3L, BASE_LAT + 0.00054, BASE_LNG, "2026-11-28T09:00:00Z"));

        List<TrajectoryPointDto> marked = service.mark(logs, CATTLE_CEILING_MPS);

        assertThat(marked.get(1).trusted()).isFalse();
        assertThat(marked.get(1).untrustedReason())
                .isEqualTo(TrajectoryTrustService.REASON_INVALID_COORD);
        // The walk resumes against the last trusted fix, not the invalid one.
        assertThat(marked.get(2).trusted()).isTrue();
    }

    @Test
    void duplicateTimestampFixIsNeverSuppressed() {
        // Same convention as MovementPhysics.assess for a zero elapsed gap:
        // nothing inferrable, never suppress. (A strictly clock-reversed pair
        // cannot exist after the ascending sort — it collapses into an
        // ordinary step — so the non-inferable case here is equal stamps.)
        List<GpsLogDto> logs = List.of(
                log(1L, BASE_LAT, BASE_LNG, "2026-11-28T08:00:00Z"),
                log(2L, BASE_LAT + 0.009, BASE_LNG, "2026-11-28T08:00:00Z"));

        List<TrajectoryPointDto> marked = service.mark(logs, CATTLE_CEILING_MPS);

        assertThat(marked).allSatisfy(p -> assertThat(p.trusted()).isTrue());
    }

    // ── fixtures ──────────────────────────────────────────────────────────

    /**
     * 24 ascending fixes: indices 0-18 walk ~60 m north every 30 min; 19 is
     * the 500 m / 30 min slow drift; 20 lands back on the path (回落点); 21
     * keeps walking; 22 jumps 100 m in 10 s; 23 lands back on the path.
     */
    private List<GpsLogDto> walkingSequence() {
        List<GpsLogDto> logs = new ArrayList<>(24);
        long id = 1;
        double lat = BASE_LAT;
        for (int i = 0; i < 19; i++) {
            logs.add(log(id++, lat, BASE_LNG, START.plusSeconds(1800L * i).toString()));
            lat += 0.00054; // ~60 m per 30-min step
        }
        // Index 19 — drift: ~500 m east of the walking path in one 30-min step.
        logs.add(log(id++, lat, BASE_LNG + 0.0051, START.plusSeconds(1800L * 19).toString()));
        // Index 20 — fallback: back on the path, as if the walk never stopped.
        lat += 0.00054;
        logs.add(log(id++, lat, BASE_LNG, START.plusSeconds(1800L * 20).toString()));
        // Index 21 — normal walking resumes.
        lat += 0.00054;
        logs.add(log(id++, lat, BASE_LNG, START.plusSeconds(1800L * 21).toString()));
        // Index 22 — high-speed jump: 100 m in 10 s.
        lat += 0.0009;
        logs.add(log(id++, lat, BASE_LNG, START.plusSeconds(1800L * 21 + 10).toString()));
        // Index 23 — landing fix back on the path.
        lat -= 0.0009 - 0.00054;
        logs.add(log(id, lat, BASE_LNG, START.plusSeconds(1800L * 22).toString()));
        return logs;
    }

    private GpsLogDto log(long id, double lat, double lng, String recordedAt) {
        return new GpsLogDto(id, 359L,
                BigDecimal.valueOf(lat).setScale(6, java.math.RoundingMode.HALF_UP),
                BigDecimal.valueOf(lng).setScale(6, java.math.RoundingMode.HALF_UP),
                null, Instant.parse(recordedAt));
    }
}
