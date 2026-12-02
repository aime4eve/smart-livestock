import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/utils/polyline_simplify.dart';

typedef Pt = ({double lat, double lng});

/// GitLab issue #29: Douglas–Peucker shape-preserving simplification for
/// dense trajectories. Coordinates near 112.85 E / 28.25 N (issue #24 device
/// area) so the metre projections are the ones real data will hit.
void main() {
  group('simplifyPolyline', () {
    test('degenerate inputs pass through unchanged', () {
      expect(simplifyPolyline(const []), isEmpty);
      final one = <Pt>[(lat: 28.25, lng: 112.85)];
      expect(simplifyPolyline(one), hasLength(1));
      final two = <Pt>[
        (lat: 28.25, lng: 112.85),
        (lat: 28.26, lng: 112.85),
      ];
      expect(simplifyPolyline(two), two);
    });

    test('a straight line collapses to its two endpoints', () {
      // 10 collinear points, ~111 m apart northward — zero deviation from
      // the segment, so everything between the endpoints is removable.
      final line = <Pt>[
        for (var i = 0; i < 10; i++) (lat: 28.25 + i * 0.001, lng: 112.85),
      ];
      final simplified = simplifyPolyline(line, toleranceMeters: 20);
      expect(simplified, hasLength(2));
      expect(simplified.first, line.first);
      expect(simplified.last, line.last);
    });

    test('a corner is kept even when both legs collapse onto it', () {
      final corner = <Pt>[
        (lat: 28.25, lng: 112.85), // start
        (lat: 28.251, lng: 112.85), // on leg 1 (~111 m)
        (lat: 28.252, lng: 112.85), // on leg 1
        (lat: 28.253, lng: 112.85), // corner leg end
        (lat: 28.253, lng: 112.851), // corner itself, ~98 m east
        (lat: 28.253, lng: 112.852), // on leg 2
        (lat: 28.253, lng: 112.853), // end
      ];
      // 100 m tolerance exceeds every leg point's deviation from its chord
      // (the largest is ~94 m), so both legs collapse — but the corner turn
      // sits ~221 m off the start-end diagonal (index 3, the leg-1 top) and
      // must survive.
      final simplified = simplifyPolyline(corner, toleranceMeters: 100);
      expect(simplified, hasLength(3));
      expect(simplified[1], corner[3]);
    });

    test('tolerance decides: sub-tolerance deviation drops, larger keeps', () {
      const base = <Pt>[
        (lat: 28.25, lng: 112.85),
        (lat: 28.26, lng: 112.85),
      ];
      // Midpoint ~55 m off the segment: removed at 60 m, kept at 20 m.
      final mid = <Pt>[
        base.first,
        (lat: 28.25, lng: 112.8505),
        base.last,
      ];
      expect(simplifyPolyline(mid, toleranceMeters: 60), hasLength(2));
      expect(simplifyPolyline(mid, toleranceMeters: 20), hasLength(3));
      expect(base, hasLength(2));
    });

    test('endpoints are always kept however flat the middle is', () {
      final flat = <Pt>[
        (lat: 28.25, lng: 112.85),
        (lat: 28.25, lng: 112.85),
        (lat: 28.25, lng: 112.85),
      ];
      final simplified = simplifyPolyline(flat, toleranceMeters: 30);
      expect(simplified.first, flat.first);
      expect(simplified.last, flat.last);
    });

    test('alternating zigzag keeps its peaks at a tight tolerance', () {
      final zigzag = <Pt>[
        for (var i = 0; i < 21; i++)
          (
            lat: 28.25 + i * 0.001,
            lng: 112.85 + (i.isOdd ? 0.0005 : 0.0),
          ),
      ];
      final simplified = simplifyPolyline(zigzag, toleranceMeters: 10);
      // Every odd point deviates ~49 m east of the running segment: all of
      // them must survive a 10 m tolerance.
      expect(simplified.length, greaterThanOrEqualTo(11));
      expect(simplified.contains(zigzag[1]), isTrue);
      expect(simplified.contains(zigzag[19]), isTrue);
    });
  });
}
