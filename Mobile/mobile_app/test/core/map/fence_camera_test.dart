import 'package:flutter_test/flutter_test.dart';
import 'package:latlong2/latlong.dart';

import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/map/fence_camera.dart';

/// Regression for GitLab #59: the fence-selection camera aimed at the raw
/// WGS-84 centroid while the polygon layer drew the fence transformed to
/// GCJ-02 on 高德 tiles — around Changsha the two are ~660 m apart, so the
/// camera landed off the drawn fence.
void main() {
  // Real ranch ring shape (Changsha area), uniformly shifted (+0.5 lat,
  // -0.3 lng) to keep the relative geometry without exposing real
  // coordinates. Still well inside the GCJ-02 coverage (mainland box).
  const fencePoints = [
    LatLng(28.70123, 112.64567),
    LatLng(28.70456, 112.64890),
    LatLng(28.70789, 112.64456),
    LatLng(28.70321, 112.64234),
  ];

  LatLng rawCentroid(List<LatLng> points) {
    final lat = points.fold<double>(0, (s, p) => s + p.latitude) /
        points.length;
    final lng = points.fold<double>(0, (s, p) => s + p.longitude) /
        points.length;
    return LatLng(lat, lng);
  }

  group('fenceDisplayCenter', () {
    test('gcjTiles: true → the GCJ-02 transform of the raw centroid', () {
      final center = fenceDisplayCenter(fencePoints, gcjTiles: true);
      expect(center, CoordTransform.wgs84ToGcj02(rawCentroid(fencePoints)));
    });

    test('gcjTiles: false → the raw centroid untouched', () {
      final center = fenceDisplayCenter(fencePoints, gcjTiles: false);
      expect(center, rawCentroid(fencePoints));
    });

    test('GCJ-02 vs WGS-84 camera targets are > 300 m apart (the bug gap)', () {
      final gcj = fenceDisplayCenter(fencePoints, gcjTiles: true)!;
      final wgs = fenceDisplayCenter(fencePoints, gcjTiles: false)!;
      final meters = const Distance().as(LengthUnit.Meter, gcj, wgs);
      expect(meters, greaterThan(300));
    });

    test('empty ring → null (nothing to aim at)', () {
      expect(fenceDisplayCenter(const [], gcjTiles: true), isNull);
      expect(fenceDisplayCenter(const [], gcjTiles: false), isNull);
    });
  });

  group('fenceDisplayPoints', () {
    test('gcjTiles: true → every vertex transformed to GCJ-02', () {
      final points = fenceDisplayPoints(fencePoints, gcjTiles: true);
      expect(points, CoordTransform.wgs84ToGcj02All(fencePoints));
    });

    test('gcjTiles: false → raw vertices untouched', () {
      final points = fenceDisplayPoints(fencePoints, gcjTiles: false);
      expect(points, fencePoints);
    });
  });
}
