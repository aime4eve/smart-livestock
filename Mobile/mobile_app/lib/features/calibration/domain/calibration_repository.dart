import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';

/// The quality API answered 404 RESOURCE_NOT_FOUND ("device not on this farm
/// or not installed") — the device sits outside the quality-ownership scope
/// and cannot be calibrated at all, as opposed to a transport/5xx failure
/// where the overview keeps the row with the model-baseline fallback
/// (ZCode #141 integration finding O2).
class DeviceNotCalibratableException implements Exception {
  const DeviceNotCalibratableException(this.deviceId);

  final String deviceId;

  @override
  String toString() =>
      'DeviceNotCalibratableException(device: $deviceId not on this farm)';
}

/// Access to the three-layer quality view (Task 10 API) and the self-service
/// calibration session API (Task 7 backend, M2 client flow).
///
/// The M1 device list itself reuses [DevicesRepository.loadDevices] — the
/// calibration feature owns no second device-list source.
abstract class CalibrationRepository {
  /// Farm-scoped quality for one device.
  ///
  /// Throws [DeviceNotCalibratableException] on 404 (device not on this farm
  /// / not installed — the M1 overview drops the row entirely). Any other
  /// failure (network, 5xx) propagates as-is so callers keep their degrade
  /// path; the backend never answers 200-with-no-row — a device on the farm
  /// without a quality row triggers a lazy recompute server-side.
  Future<QualityLayers> loadDeviceQuality(String deviceId);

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

  /// Finishes the session (Task 15 / spec §4): ≥20 frames → COMPLETED with
  /// eP90M and the E_static write-back already effective; fewer →
  /// INSUFFICIENT. Throws [ConflictException] (409) when the session is
  /// already terminal — the caller then re-GETs to learn which verdict won.
  Future<CalibrationSessionDetail> finishSession(String sessionId);

  /// Persists the threshold adjustment (PUT, body {meters}). A value outside
  /// the server-side guardrail [0.5×E, 2×E] throws with the localized
  /// `error.thresholdOutOfGuardrail` message (400).
  Future<void> saveThresholdOverride({
    required String deviceId,
    required double meters,
  });

  /// Clears the threshold adjustment (DELETE) — back to the pure E_static.
  Future<void> clearThresholdOverride({required String deviceId});
}
