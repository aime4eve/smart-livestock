import 'dart:math' as math;

import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/site_geometry.dart';
import 'package:latlong2/latlong.dart';

/// Wizard-local draft. Nothing is persisted until the final create call.
class SiteDraft {
  SiteDraft();

  String name = '';
  List<LatLng>? boundary;
  String? boundarySource;
  final List<ZoneDraft> zones = [];

  bool get hasContent => name.trim().isNotEmpty || boundary != null || zones.isNotEmpty;
}

class ZoneDraft {
  ZoneDraft({
    required this.name,
    required this.points,
    required this.mode,
    this.source,
  });

  String name;
  List<LatLng> points;
  String mode;
  String? source;
}

/// Prototype-style sample polygon; the real editor replaces it in T9c.
List<LatLng> samplePolygonForSource(String source) {
  final shift = switch (source) {
    'PHONE_TRACK' => 0.002,
    'MANUAL' => -0.002,
    'GPX' => 0.004,
    _ => 0.0,
  };
  const center = LatLng(28.229, 112.938);
  final points = [
    LatLng(center.latitude + 0.012 + shift, center.longitude - 0.014),
    LatLng(center.latitude + 0.014 + shift, center.longitude + 0.004),
    LatLng(center.latitude + 0.006 + shift, center.longitude + 0.016),
    LatLng(center.latitude - 0.006 + shift, center.longitude + 0.010),
    LatLng(center.latitude - 0.010 + shift, center.longitude - 0.006),
  ];
  return points;
}

/// Scale a polygon toward its centroid; used as the zone starting geometry
/// so the visible draft already sits inside the boundary.
List<LatLng> insetPolygon(List<LatLng> ring, {double factor = 0.6}) {
  if (ring.length < 3) return const [];
  final centerLat =
      ring.map((point) => point.latitude).reduce((a, b) => a + b) / ring.length;
  final centerLng =
      ring.map((point) => point.longitude).reduce((a, b) => a + b) / ring.length;
  return [
    for (final point in ring)
      LatLng(
        centerLat + (point.latitude - centerLat) * factor,
        centerLng + (point.longitude - centerLng) * factor,
      ),
  ];
}

/// A small polygon guaranteed to sit inside a possibly concave boundary.
List<LatLng> insideSeedPolygon(List<LatLng> boundary) {
  if (boundary.length < 3) return const [];
  final lats = boundary.map((p) => p.latitude);
  final lngs = boundary.map((p) => p.longitude);
  final minLat = lats.reduce((a, b) => a < b ? a : b);
  final maxLat = lats.reduce((a, b) => a > b ? a : b);
  final minLng = lngs.reduce((a, b) => a < b ? a : b);
  final maxLng = lngs.reduce((a, b) => a > b ? a : b);
  final half = math.min(maxLat - minLat, maxLng - minLng) * 0.05;
  if (half <= 0) return insetPolygon(boundary, factor: 0.2);
  const steps = 25;
  for (var i = 1; i < steps; i++) {
    for (var j = 1; j < steps; j++) {
      final lat = minLat + (maxLat - minLat) * i / steps;
      final lng = minLng + (maxLng - minLng) * j / steps;
      final square = [
        LatLng(lat - half, lng - half),
        LatLng(lat - half, lng + half),
        LatLng(lat + half, lng + half),
        LatLng(lat + half, lng - half),
      ];
      if (square.every((point) => SiteGeo.pointInPolygon(point, boundary))) {
        return square;
      }
    }
  }
  return insetPolygon(boundary, factor: 0.2);
}

/// Keep the backend/editor contract at 12 vertices while preserving the
/// polygon's shape (evenly sample, always keep the first and last).
List<LatLng> capVertices(List<LatLng> points, {int max = 12}) {
  if (points.length <= max) return [...points];
  final out = <LatLng>[];
  for (var i = 0; i < max; i++) {
    final index = (i * (points.length - 1) / (max - 1)).round();
    out.add(points[index]);
  }
  return out;
}

List<Map<String, num>> verticesToMaps(List<LatLng> points) {
  return [
    for (final point in points)
      {
        'lat': double.parse(point.latitude.toStringAsFixed(7)),
        'lng': double.parse(point.longitude.toStringAsFixed(7)),
      },
  ];
}

double distanceBetween(LatLng a, LatLng b) {
  const metersPerDegree = 111320.0;
  final dy = (a.latitude - b.latitude) * metersPerDegree;
  final dx = (a.longitude - b.longitude) *
      metersPerDegree *
      math.cos(((a.latitude + b.latitude) / 2) * math.pi / 180);
  return math.sqrt(dx * dx + dy * dy);
}
