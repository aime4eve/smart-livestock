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
    expect(SiteGeo.pointInPolygon(const LatLng(28.1, 112.1), _square),
        isTrue);
    expect(SiteGeo.pointInPolygon(const LatLng(28.3, 112.1), _square),
        isFalse);
    expect(SiteGeo.pointInPolygon(const LatLng(28.0, 112.1), _square),
        isTrue);
  });

  test('contains requires every vertex and no edge crossing', () {
    const inside = [
      LatLng(28.05, 112.05),
      LatLng(28.05, 112.1),
      LatLng(28.1, 112.1),
    ];
    expect(SiteGeo.polygonContainsPolygon(_square, inside), isTrue);

    const outside = [
      LatLng(28.05, 112.05),
      LatLng(28.05, 112.3),
      LatLng(28.1, 112.3),
    ];
    expect(SiteGeo.polygonContainsPolygon(_square, outside), isFalse);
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
    expect(zone.every((point) => SiteGeo.pointInPolygon(point, _uShape)),
        isTrue);
    expect(SiteGeo.polygonContainsPolygon(_uShape, zone), isFalse);
  });

  test('identical polygon is not a valid contained zone', () {
    expect(SiteGeo.polygonsEqual(_square, _square), isTrue);
    expect(
      SiteGeo.polygonsEqual(_square, _square.reversed.toList()),
      isTrue,
    );
    expect(SiteGeo.polygonContainsPolygon(_square, _square), isFalse);
  });

  test('area is positive and orientation independent', () {
    final forward = SiteGeo.areaHectares(_square);
    final reverse = SiteGeo.areaHectares(_square.reversed.toList());
    expect(forward, greaterThan(0));
    expect(reverse, closeTo(forward, 1e-9));
  });

  group('isSimpleRing / isValidBoundary (TODO #36)', () {
    // Bowtie: edges (0,0)->(4,4) and (0,4)->(4,0) cross at the center.
    const bowtie = [
      LatLng(0, 0),
      LatLng(4, 4),
      LatLng(0, 4),
      LatLng(4, 0),
    ];

    test('simple shapes pass', () {
      expect(SiteGeo.isSimpleRing(_square), isTrue);
      expect(SiteGeo.isSimpleRing(_uShape), isTrue, reason: 'concave ≠ crossed');
      expect(SiteGeo.isValidBoundary(_square), isTrue);
      expect(SiteGeo.isValidBoundary(_uShape), isTrue);
      expect(
        SiteGeo.isValidBoundary(_uShape.reversed.toList()),
        isTrue,
        reason: 'winding direction is irrelevant',
      );
    });

    test('bowtie is rejected', () {
      expect(SiteGeo.isSimpleRing(bowtie), isFalse);
      expect(SiteGeo.isValidBoundary(bowtie), isFalse);
    });

    test('triangle passes', () {
      const triangle = [
        LatLng(28.0, 112.0),
        LatLng(28.0, 112.1),
        LatLng(28.1, 112.05),
      ];
      expect(SiteGeo.isSimpleRing(triangle), isTrue);
      expect(SiteGeo.isValidBoundary(triangle), isTrue);
    });

    test('duplicate and closing vertices are tolerated', () {
      final doubled = <LatLng>[..._square]..insert(2, _square[2]);
      expect(SiteGeo.isSimpleRing(doubled), isTrue);
      final closed = [..._square, _square.first];
      expect(SiteGeo.isSimpleRing(closed), isTrue);
      expect(SiteGeo.isValidBoundary(closed), isTrue);
    });

    test('collinear ring is simple but not a valid boundary (zero area)', () {
      const collinear = [
        LatLng(28.0, 112.0),
        LatLng(28.0, 112.1),
        LatLng(28.0, 112.2),
        LatLng(28.0, 112.3),
      ];
      expect(SiteGeo.isSimpleRing(collinear), isTrue,
          reason: 'no edge crossings');
      expect(SiteGeo.isValidBoundary(collinear), isFalse,
          reason: 'zero area fails the full gate');
    });

    test('too few points are never a valid boundary', () {
      expect(SiteGeo.isValidBoundary(const []), isFalse);
      expect(
        SiteGeo.isValidBoundary(
            const [LatLng(28.0, 112.0), LatLng(28.1, 112.1)]),
        isFalse,
      );
    });
  });
}
