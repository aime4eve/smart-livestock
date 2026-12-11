import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/site_geometry.dart';
import 'package:latlong2/latlong.dart';

const _square = [
  LatLng(28.0, 112.0),
  LatLng(28.0, 112.2),
  LatLng(28.2, 112.2),
  LatLng(28.2, 112.0),
];

// U-shaped boundary: the notch (x 1..3, y 1..4) is outside.
const _uShape = [
  LatLng(0, 0),
  LatLng(0, 4),
  LatLng(1, 4),
  LatLng(1, 1),
  LatLng(3, 1),
  LatLng(3, 4),
  LatLng(4, 4),
  LatLng(4, 0),
];

void main() {
  test('point in polygon includes the edge', () {
    expect(SiteGeometry.pointInPolygon(const LatLng(28.1, 112.1), _square),
        isTrue);
    expect(SiteGeometry.pointInPolygon(const LatLng(28.3, 112.1), _square),
        isFalse);
    expect(SiteGeometry.pointInPolygon(const LatLng(28.0, 112.1), _square),
        isTrue);
  });

  test('contains requires every vertex and no edge crossing', () {
    const inside = [
      LatLng(28.05, 112.05),
      LatLng(28.05, 112.1),
      LatLng(28.1, 112.1),
    ];
    expect(SiteGeometry.polygonContainsPolygon(_square, inside), isTrue);

    const outside = [
      LatLng(28.05, 112.05),
      LatLng(28.05, 112.3),
      LatLng(28.1, 112.3),
    ];
    expect(SiteGeometry.polygonContainsPolygon(_square, outside), isFalse);
  });

  test('concave notch rejects a zone whose vertices are all inside', () {
    // All four vertices sit in the arms/bottom, but the top edge crosses
    // the notch — this must be rejected.
    const zone = [
      LatLng(0.5, 0.5),
      LatLng(0.5, 3.0),
      LatLng(3.5, 3.0),
      LatLng(3.5, 0.5),
    ];
    expect(zone.every((point) => SiteGeometry.pointInPolygon(point, _uShape)),
        isTrue);
    expect(SiteGeometry.polygonContainsPolygon(_uShape, zone), isFalse);
  });

  test('identical polygon is not a valid contained zone', () {
    expect(SiteGeometry.polygonsEqual(_square, _square), isTrue);
    expect(
      SiteGeometry.polygonsEqual(_square, _square.reversed.toList()),
      isTrue,
    );
    expect(SiteGeometry.polygonContainsPolygon(_square, _square), isFalse);
  });

  test('area is positive and orientation independent', () {
    final forward = SiteGeometry.areaHectares(_square);
    final reverse = SiteGeometry.areaHectares(_square.reversed.toList());
    expect(forward, greaterThan(0));
    expect(reverse, closeTo(forward, 1e-9));
  });
}
