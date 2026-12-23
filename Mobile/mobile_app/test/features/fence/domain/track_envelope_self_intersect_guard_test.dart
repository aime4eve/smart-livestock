import 'dart:math';

import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/track_point.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/track_to_envelope_converter.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/site_geometry.dart';

/// TODO #36 self-intersection guard (2026-12-23): the concave tightening
/// (`_tightenHull`, farthest-first insertion) crosses on realistic
/// backtrack/corridor tracks. Verified with an unguarded reference replica
/// during development: the fixtures below all cross without the guard
/// (insertions hit the 600 cap and the ring self-intersects — the QA
/// 2026-12-22 field bug). The contract under test: whatever the track, the
/// shipped ring is always simple with positive area, and the method label
/// records the convex fallback honestly.
void main() {
  const anchorLat = 28.20;
  const anchorLng = 112.90;
  final mPerDegLng = 111320.0 * cos(anchorLat * pi / 180.0);
  TrackPoint m(double x, double y) => TrackPoint(
        lat: anchorLat + y / 111320.0,
        lng: anchorLng + x / mPerDegLng,
        accuracyMeters: 0,
      );

  /// Back-and-forth lawnmower walk over a 120×100 field with slight slope —
  /// the canonical "现场走圈带折返" shape.
  List<TrackPoint> zigzag() {
    final pts = <TrackPoint>[];
    for (var y = 0; y <= 100; y += 10) {
      if ((y ~/ 10).isEven) {
        for (var x = 0; x <= 120; x += 6) {
          pts.add(m(x.toDouble(), y.toDouble() + (x / 12)));
        }
      } else {
        for (var x = 120; x >= 0; x -= 6) {
          pts.add(m(x.toDouble(), y.toDouble() - (x / 12)));
        }
      }
    }
    return pts;
  }

  /// L-shaped corridor walk (horizontal bar + vertical bar) — even this
  /// benign concave shape crosses under farthest-first insertion.
  List<TrackPoint> lCorridor() {
    final pts = <TrackPoint>[];
    for (var x = 0; x <= 120; x += 4) {
      pts.add(m(x.toDouble(), 2.0));
      pts.add(m(x.toDouble(), 18.0));
    }
    for (var y = 20; y <= 100; y += 4) {
      pts.add(m(102.0, y.toDouble()));
      pts.add(m(118.0, y.toDouble()));
    }
    return pts;
  }

  for (final fixture in {'zigzag': zigzag(), 'lCorridor': lCorridor()}.entries) {
    group('guard on ${fixture.key}', () {
      test('convert ships a simple convex ring and says so', () {
        final result = TrackToEnvelopeConverter.convert(fixture.value);

        expect(result.isSuccess, isTrue, reason: '${result.failure}');
        expect(result.method, HullMethod.convex,
            reason: 'crossed tighten must fall back and label honestly');
        expect(result.vertices.length, greaterThanOrEqualTo(3));
        expect(SiteGeo.isSimpleRing(result.vertices), isTrue,
            reason: 'no crossed ring may ship');
        expect(SiteGeo.areaHectares(result.vertices), greaterThan(0));
      });

      test('all three candidates stay simple with honest labels', () {
        final cands =
            TrackToEnvelopeConverter.buildTrackDraftCandidates(fixture.value);

        for (final c in cands) {
          expect(c.isAvailable, isTrue, reason: '${c.method}: ${c.result.failure}');
          expect(SiteGeo.isSimpleRing(c.result.vertices), isTrue,
              reason: '${c.method} output must stay a simple ring');
          expect(c.method, HullMethod.convex,
              reason: 'every tightened slot crossed on this fixture');
        }
        // The concave slot ships the convex ring exactly (shared fallback).
        expect(cands[1].result.vertexCount, cands[2].result.vertexCount);
      });
    });
  }
}
