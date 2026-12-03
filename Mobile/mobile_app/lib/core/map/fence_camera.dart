import 'package:latlong2/latlong.dart';

import 'coord_transform.dart';

/// Camera-target helpers for fence geometry (GitLab #59).
///
/// Contract: fence geometry served by `/farms/{id}/fences` and
/// `/signals/map` is always WGS-84, regardless of the tile source.
/// Conversion to the display CRS happens only at the display layer —
/// polygon layers built on 高德 (GCJ-02) tiles draw
/// `CoordTransform.wgs84ToGcj02All(points)`; layers on WGS-84 tiles
/// (offline mbtiles / server OSM) draw the raw vertices.
///
/// Camera moves (center / bounds / fly-to) must apply the same conversion
/// as the polygon layer on the same page: aiming the camera at the raw
/// WGS-84 centroid while the fence is drawn in GCJ-02 lands it several
/// hundred metres off the drawn fence (~660 m around Changsha).
///
/// [gcjTiles] must be the exact flag that decided the polygon layer's
/// transformation on the same page (e.g. `provider.shouldTransformAt(anchor)`)
/// — never re-derive a separate judgment here.
List<LatLng> fenceDisplayPoints(List<LatLng> points, {required bool gcjTiles}) {
  return gcjTiles ? CoordTransform.wgs84ToGcj02All(points) : points;
}

/// Vertex-average centroid of a WGS-84 fence ring, in the display CRS.
/// Returns null for an empty ring (nothing to aim the camera at).
LatLng? fenceDisplayCenter(List<LatLng> points, {required bool gcjTiles}) {
  if (points.isEmpty) return null;
  double lat = 0, lng = 0;
  for (final p in points) {
    lat += p.latitude;
    lng += p.longitude;
  }
  final center = LatLng(lat / points.length, lng / points.length);
  return gcjTiles ? CoordTransform.wgs84ToGcj02(center) : center;
}
