import 'dart:math' as math;

import 'package:latlong2/latlong.dart';

/// P4 geometry checks shared by the zone form and the boundary editor.
/// Backend JTS remains authoritative; this is the client-side pre-check.
abstract final class SiteGeometry {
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
