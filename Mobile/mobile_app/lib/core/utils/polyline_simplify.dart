import 'dart:math' as math;

/// Douglas–Peucker polyline simplification (GitLab issue #29): keeps the
/// shape of a dense GPS track within [toleranceMeters] instead of blindly
/// striding points away, so bends survive downsampling.
///
/// Tolerance semantics: a point is dropped only when its perpendicular
/// deviation from the current segment is at most [toleranceMeters] — a
/// deviation of exactly the tolerance is removable, anything larger is kept.
/// The first and last points are always kept. Pure function, no allocation
/// beyond the result; runs on raw WGS-84 coordinates.
List<({double lat, double lng})> simplifyPolyline(
  List<({double lat, double lng})> points, {
  double toleranceMeters = 30.0,
}) {
  if (points.length <= 2) return List.of(points);

  // Local equirectangular projection (metres): fine at paddock scale, where
  // the curvature distortion across a few kilometres is negligible next to
  // the tolerance itself.
  const earthRadius = 6371000.0;
  final latRef = _toRad(points.first.lat);
  ({double x, double y}) project(double lat, double lng) => (
        x: _toRad(lng) * earthRadius * math.cos(latRef),
        y: _toRad(lat) * earthRadius,
      );

  final projected = points.map((p) => project(p.lat, p.lng)).toList();
  final keep = List<bool>.filled(points.length, false);
  keep[0] = true;
  keep[points.length - 1] = true;

  // Iterative depth-first stack of [start, end] segment ranges — no
  // recursion, so a 500-point track cannot blow the call stack.
  final stack = <(int, int)>[(0, points.length - 1)];
  while (stack.isNotEmpty) {
    final (start, end) = stack.removeLast();
    if (end - start < 2) continue;
    final a = projected[start];
    final b = projected[end];
    var maxIndex = -1;
    var maxDistance = -1.0;
    for (var i = start + 1; i < end; i++) {
      final d = _perpendicularDistance(projected[i], a, b);
      if (d > maxDistance) {
        maxDistance = d;
        maxIndex = i;
      }
    }
    if (maxDistance > toleranceMeters && maxIndex > 0) {
      keep[maxIndex] = true;
      stack.add((start, maxIndex));
      stack.add((maxIndex, end));
    }
  }

  return [
    for (var i = 0; i < points.length; i++)
      if (keep[i]) points[i],
  ];
}

/// Perpendicular distance from [p] to the infinite line through [a] and [b]
/// in projected metres. Degenerate segments (a == b) degrade to the
/// point-to-point distance.
double _perpendicularDistance(
  ({double x, double y}) p,
  ({double x, double y}) a,
  ({double x, double y}) b,
) {
  final dx = b.x - a.x;
  final dy = b.y - a.y;
  final lengthSquared = dx * dx + dy * dy;
  if (lengthSquared == 0) {
    final ex = p.x - a.x;
    final ey = p.y - a.y;
    return math.sqrt(ex * ex + ey * ey);
  }
  final cross = (p.y - a.y) * dx - (p.x - a.x) * dy;
  return (cross / math.sqrt(lengthSquared)).abs();
}

double _toRad(double deg) => deg * math.pi / 180;
