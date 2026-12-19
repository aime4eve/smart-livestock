import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';

/// Access to the three-layer quality view (Task 10 API) and the self-service
/// calibration session API (Task 7 backend, M2 client flow).
///
/// The M1 device list itself reuses [DevicesRepository.loadDevices] — the
/// calibration feature owns no second device-list source.
abstract class CalibrationRepository {
  /// Farm-scoped quality for one device. Returns null when the backend has
  /// no quality row for the device (404) — callers render the model fallback.
  Future<QualityLayers?> loadDeviceQuality(String deviceId);

  /// Opens a session with the phone-GPS anchor. Returns the created session
  /// detail (status IN_PROGRESS) with its first live statistics snapshot.
  Future<CalibrationSessionDetail> createSession({
    required String deviceId,
    required double anchorLat,
    required double anchorLng,
  });

  /// Loads the session detail + live statistics. The server applies the
  /// lazy TTL / out-of-circle rulings on read, so a previously IN_PROGRESS
  /// session can come back ABANDONED.
  Future<CalibrationSessionDetail> loadSession(String sessionId);

  /// Manually voids the session. Returns the ABANDONED detail.
  Future<CalibrationSessionDetail> abandonSession(String sessionId);
}
