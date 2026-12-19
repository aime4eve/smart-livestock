import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';

/// Read-only access to the three-layer quality view (Task 10 API).
///
/// The M1 device list itself reuses [DevicesRepository.loadDevices] — the
/// calibration feature owns no second device-list source.
abstract class CalibrationRepository {
  /// Farm-scoped quality for one device. Returns null when the backend has
  /// no quality row for the device (404) — callers render the model fallback.
  Future<QualityLayers?> loadDeviceQuality(String deviceId);
}
