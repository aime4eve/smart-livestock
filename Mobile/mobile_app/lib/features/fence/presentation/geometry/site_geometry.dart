import 'dart:math' as math;

import 'package:latlong2/latlong.dart';

/// P4 geometry checks shared by the zone form and the boundary editor.
/// Backend JTS remains authoritative; this is the client-side pre-check.
abstract final class SiteGeo {
  static const double _epsilon = 1e-9;

  /// Point inside or on the ring (0.75px-equivalent tolerance at API scale).
  static bool pointInPolygon(LatLng point, List<LatLng> ring) {
    if (ring.length < 3) return false;
    final x = point.longitude;
    final y = point.latitude;
    var inside = false;
    for (var i = 0, j = ring.length - 1; i < ring.length; j = i++) {
      final xi = ring[i].longitude;
      final yi = ring[i].latitude;
      final xj = ring[j].longitude;
      final yj = ring[j].latitude;
      if (_onSegment(point, ring[j], ring[i])) return true;
      final intersects = ((yi > y) != (yj > y)) &&
          (x < (xj - xi) * (y - yi) / (yj - yi) + xi);
      if (intersects) inside = !inside;
    }
    return inside;
  }

  /// Full polygon containment, not just vertices: a concave boundary with an
  /// edge crossing the notch is rejected.
  static bool polygonContainsPolygon(
    List<LatLng> boundary,
    List<LatLng> zone,
  ) {
    if (boundary.length < 3 || zone.length < 3) return false;
    if (polygonsEqual(boundary, zone)) return false;
    for (final vertex in zone) {
      if (!pointInPolygon(vertex, boundary)) return false;
    }
    for (var i = 0; i < zone.length; i++) {
      final a = zone[i];
      final b = zone[(i + 1) % zone.length];
      for (var j = 0; j < boundary.length; j++) {
        final c = boundary[j];
        final d = boundary[(j + 1) % boundary.length];
        if (_properlyIntersects(a, b, c, d)) return false;
      }
    }
    return true;
  }

  /// Same vertices in the same cyclic order, either winding direction.
  static bool polygonsEqual(List<LatLng> a, List<LatLng> b) {
    if (a.length != b.length || a.length < 3) return false;
    return _sameCycle(a, b, reversed: false) ||
        _sameCycle(a, b, reversed: true);
  }

  /// Simple (non-self-intersecting) ring check — the client-side mirror of
  /// the backend JTS `polygon.isValid()` pre-check (TODO #36). Any two
  /// non-adjacent edges must not properly cross; adjacent edges share one
  /// endpoint by construction. Consecutive duplicate vertices are tolerated
  /// (GPS jitter emits near-identical points), and so is an explicitly
  /// closed ring (first == last). A ring with fewer than 3 distinct
  /// vertices has no crossing by definition — pair it with [areaHectares]
  /// via [isValidBoundary] for the full gate.
  static bool isSimpleRing(List<LatLng> ring) {
    final points = <LatLng>[];
    for (final p in ring) {
      if (points.isNotEmpty && _samePoint(points.last, p)) continue;
      points.add(p);
    }
    if (points.length > 2 && _samePoint(points.first, points.last)) {
      points.removeLast();
    }
    if (points.length < 3) return true;
    for (var i = 0; i < points.length; i++) {
      final a = points[i];
      final b = points[(i + 1) % points.length];
      // Edge i legitimately touches edges i-1 and i+1 (shared endpoints);
      // the wrap-around pair (first edge, closing edge) is adjacent too.
      for (var j = i + 2; j < points.length; j++) {
        if (i == 0 && j == points.length - 1) continue;
        final c = points[j];
        final d = points[(j + 1) % points.length];
        if (_properlyIntersects(a, b, c, d)) return false;
      }
    }
    return true;
  }

  /// Full boundary gate the backend `error.fence.invalidGeometry` enforces:
  /// a simple ring with positive area.
  static bool isValidBoundary(List<LatLng> ring) =>
      ring.length >= 3 && isSimpleRing(ring) && areaHectares(ring) > 0;

  /// Equirectangular shoelace area in hectares (display only).
  static double areaHectares(List<LatLng> ring) {
    if (ring.length < 3) return 0;
    final meanLat =
        ring.map((point) => point.latitude).reduce((a, b) => a + b) /
            ring.length;
    const metersPerDegree = 111320.0;
    final metersPerLng =
        metersPerDegree * math.cos(meanLat * math.pi / 180);
    var sum = 0.0;
    for (var i = 0; i < ring.length; i++) {
      final p = ring[i];
      final q = ring[(i + 1) % ring.length];
      sum += p.longitude * metersPerLng * q.latitude * metersPerDegree -
          q.longitude * metersPerLng * p.latitude * metersPerDegree;
    }
    return sum.abs() / 2 / 10000;
  }

  /// Approximate overlap percentage of the smaller polygon, using a
  /// deterministic grid sample. Used only for the non-blocking warning.
  /// R = 2A/P in metres; D=50 >= R means APPROACHING is not computable.
  static double equivalentRadiusMeters(List<LatLng> ring) {
    if (ring.length < 3) return 0;
    final perimeter = perimeterMeters(ring);
    if (perimeter <= 0) return 0;
    return 2 * areaHectares(ring) * 10000 / perimeter;
  }

  static double perimeterMeters(List<LatLng> ring) {
    if (ring.length < 2) return 0;
    var total = 0.0;
    for (var i = 0; i < ring.length; i++) {
      final a = ring[i];
      final b = ring[(i + 1) % ring.length];
      const metersPerDegree = 111320.0;
      final meanLat = (a.latitude + b.latitude) / 2;
      final dy = (a.latitude - b.latitude) * metersPerDegree;
      final dx = (a.longitude - b.longitude) *
          metersPerDegree *
          math.cos(meanLat * math.pi / 180);
      total += math.sqrt(dx * dx + dy * dy);
    }
    return total;
  }

  static double overlapPercent(List<LatLng> a, List<LatLng> b) {
    if (a.length < 3 || b.length < 3) return 0;
    final areaA = areaHectares(a);
    final areaB = areaHectares(b);
    final small = areaA <= areaB ? a : b;
    final other = areaA <= areaB ? b : a;
    final box = _bbox(small);
    const steps = 80;
    var smallHits = 0;
    var bothHits = 0;
    for (var i = 0; i < steps; i++) {
      final lat = box.$1 + (box.$2 - box.$1) * (i + 0.5) / steps;
      for (var j = 0; j < steps; j++) {
        final lng = box.$3 + (box.$4 - box.$3) * (j + 0.5) / steps;
        final point = LatLng(lat, lng);
        if (!pointInPolygon(point, small)) continue;
        smallHits++;
        if (pointInPolygon(point, other)) bothHits++;
      }
    }
    if (smallHits == 0) return 0;
    return (bothHits / smallHits * 100).clamp(0, 100).toDouble();
  }

  static (double, double, double, double) _bbox(List<LatLng> points) {
    final lats = points.map((p) => p.latitude);
    final lngs = points.map((p) => p.longitude);
    return (
      lats.reduce(math.min),
      lats.reduce(math.max),
      lngs.reduce(math.min),
      lngs.reduce(math.max),
    );
  }

  static bool _sameCycle(
    List<LatLng> a,
    List<LatLng> b, {
    required bool reversed,
  }) {
    for (var start = 0; start < b.length; start++) {
      var match = true;
      for (var i = 0; i < a.length; i++) {
        final index = reversed
            ? (start - i + b.length * 2) % b.length
            : (start + i) % b.length;
        if (!_samePoint(a[i], b[index])) {
          match = false;
          break;
        }
      }
      if (match) return true;
    }
    return false;
  }

  static bool _samePoint(LatLng a, LatLng b) {
    return (a.latitude - b.latitude).abs() <= 1e-7 &&
        (a.longitude - b.longitude).abs() <= 1e-7;
  }

  static bool _onSegment(LatLng p, LatLng a, LatLng b) {
    final cross = (b.longitude - a.longitude) * (p.latitude - a.latitude) -
        (b.latitude - a.latitude) * (p.longitude - a.longitude);
    if (cross.abs() > 1e-12) return false;
    return p.longitude >= math.min(a.longitude, b.longitude) - _epsilon &&
        p.longitude <= math.max(a.longitude, b.longitude) + _epsilon &&
        p.latitude >= math.min(a.latitude, b.latitude) - _epsilon &&
        p.latitude <= math.max(a.latitude, b.latitude) + _epsilon;
  }

  static bool _properlyIntersects(LatLng a, LatLng b, LatLng c, LatLng d) {
    final o1 = _orientation(a, b, c);
    final o2 = _orientation(a, b, d);
    final o3 = _orientation(c, d, a);
    final o4 = _orientation(c, d, b);
    if (o1 == 0 || o2 == 0 || o3 == 0 || o4 == 0) return false;
    return o1 != o2 && o3 != o4;
  }

  static int _orientation(LatLng a, LatLng b, LatLng c) {
    final value = (b.longitude - a.longitude) * (c.latitude - a.latitude) -
        (b.latitude - a.latitude) * (c.longitude - a.longitude);
    if (value.abs() < 1e-12) return 0;
    return value > 0 ? 1 : -1;
  }
}
