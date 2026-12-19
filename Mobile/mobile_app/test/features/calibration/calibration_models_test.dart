import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';

/// Deserialization fixtures mirroring the backend `QualityLayersDto`
/// (Task 10) — one sample per `e_static_source` CHECK value plus the
/// null-heavy fallback shape.
void main() {
  group('QualityLayers.fromJson', () {
    test('parses CALIBRATION_SESSION sample with lastSession + threshold',
        () {
      final q = QualityLayers.fromJson({
        'eStaticM': 9.9,
        'eStaticSource': 'CALIBRATION_SESSION',
        'eP95M': 21.4,
        'confidence': 'HIGH',
        'lastSession': {
          'startedAt': '2026-12-18T16:32:00Z',
          'endedAt': '2026-12-18T20:12:00Z',
          'frameCount': 28,
          'eP90M': 9.9,
        },
        'threshold': {
          'overrideM': null,
          'overrideValid': false,
          'guardrailMinM': 5.0,
          'guardrailMaxM': 20.0,
        },
        'currentBaselineM': 9.9,
      });

      expect(q.source, CalibrationSource.calibrationSession);
      expect(q.eStaticM, 9.9);
      expect(q.eP95M, 21.4);
      expect(q.confidence, 'HIGH');
      expect(q.lastSession?.frameCount, 28);
      expect(q.lastSession?.endedAt, '2026-12-18T20:12:00Z');
      expect(q.lastSession?.eP90M, 9.9);
      expect(q.threshold?.overrideValid, isFalse);
      expect(q.threshold?.guardrailMinM, 5.0);
      expect(q.currentBaselineM, 9.9);
    });

    test('parses CALIBRATION_POINT sample without a session', () {
      final q = QualityLayers.fromJson({
        'eStaticM': 12.0,
        'eStaticSource': 'CALIBRATION_POINT',
        'eP95M': null,
        'confidence': 'MEDIUM',
        'lastSession': null,
        'threshold': null,
        'currentBaselineM': 12.0,
      });

      expect(q.source, CalibrationSource.calibrationPoint);
      expect(q.eStaticM, 12.0);
      expect(q.lastSession, isNull);
      expect(q.threshold, isNull);
      expect(q.currentBaselineM, 12.0);
    });

    test('parses REPORTED_ACCURACY (P6) sample', () {
      final q = QualityLayers.fromJson({
        'eStaticM': 8.5,
        'eStaticSource': 'REPORTED_ACCURACY',
        'eP95M': 14.2,
        'confidence': 'LOW',
        'lastSession': null,
        'threshold': null,
        'currentBaselineM': 8.5,
      });

      expect(q.source, CalibrationSource.reportedAccuracy);
      expect(q.currentBaselineM, 8.5);
    });

    test('parses MODEL_DEFAULT sample with integer-valued numbers', () {
      // Jackson serializes BigDecimal 15 as `15` (int) — num parsing must
      // accept both shapes.
      final q = QualityLayers.fromJson({
        'eStaticM': 15,
        'eStaticSource': 'MODEL_DEFAULT',
        'eP95M': null,
        'confidence': null,
        'lastSession': null,
        'threshold': null,
        'currentBaselineM': 15,
      });

      expect(q.source, CalibrationSource.modelDefault);
      expect(q.eStaticM, 15.0);
      expect(q.currentBaselineM, 15.0);
      expect(q.lastSession, isNull);
    });

    test('falls back to MODEL_DEFAULT on unknown or missing source', () {
      final unknown = QualityLayers.fromJson({'eStaticSource': 'LEGACY'});
      final missing = QualityLayers.fromJson(const {});

      expect(unknown.source, CalibrationSource.modelDefault);
      expect(missing.source, CalibrationSource.modelDefault);
      expect(missing.eStaticM, isNull);
      expect(missing.currentBaselineM, isNull);
      expect(missing.lastSession, isNull);
      expect(missing.threshold, isNull);
    });

    test('empty-object lastSession/threshold maps stay null', () {
      final q = QualityLayers.fromJson({
        'eStaticM': 10,
        'eStaticSource': 'MODEL_DEFAULT',
        'lastSession': <String, dynamic>{},
        'threshold': <String, dynamic>{},
      });

      expect(q.lastSession, isNull);
      expect(q.threshold, isNull);
    });
  });

  group('CalibrationLastSession.fromJson', () {
    test('returns null for an empty map', () {
      expect(CalibrationLastSession.fromJson(const {}), isNull);
    });
  });
}
