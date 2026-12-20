import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';

/// The quality API answered 404 RESOURCE_NOT_FOUND ("设备暂无定位质量数据").
/// Lifecycle plan 2026-12-19 Task 15 (spec §3.2 A7): unbound devices with a
/// finished session now answer 200, so a 404 genuinely means "no quality row
/// yet" — callers degrade to a no-data state, they must not drop the device
/// from any list. Transport/5xx failures propagate as-is so callers keep
/// their error path.
class DeviceQualityUnavailableException implements Exception {
  const DeviceQualityUnavailableException(this.deviceId);

  final String deviceId;

  @override
  String toString() =>
      'DeviceQualityUnavailableException(device: $deviceId has no quality row)';
}

/// Access to the three-layer quality view (Task 10 API) and the self-service
/// calibration session API (Task 7 backend, M2 client flow).
///
/// The M1 device list itself reuses [DevicesRepository.loadDevices] — the
/// calibration feature owns no second device-list source.
abstract class CalibrationRepository {
  /// Farm-scoped quality for one device.
  ///
  /// Throws [DeviceQualityUnavailableException] on 404 ("no quality row yet"
  /// — the device exists, is reachable through A7, but nothing has been
  /// computed). Any other failure (network, 5xx) propagates as-is so callers
  /// keep their degrade path; a reachable device without a row still answers
  /// 200 via the backend's lazy recompute.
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
