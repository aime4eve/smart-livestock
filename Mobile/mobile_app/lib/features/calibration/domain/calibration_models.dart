import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';

/// Where a device's static error (E_static) currently comes from — mirrors
/// the backend `e_static_source` CHECK constraint (issue #141, spec §2 B1).
enum CalibrationSource {
  /// Rancher self-service session (Task 7) or admin write-back (Task 9).
  calibrationSession,

  /// Passive near-point frames at an RTK calibration point (legacy !111).
  calibrationPoint,

  /// P6: reported accuracy P90 (feature flag, default off).
  reportedAccuracy,

  /// Fallback model constant (15 m) — never null downstream.
  modelDefault;

  static CalibrationSource fromName(String? name) => switch (name) {
        'CALIBRATION_SESSION' => calibrationSession,
        'CALIBRATION_POINT' => calibrationPoint,
        'REPORTED_ACCURACY' => reportedAccuracy,
        _ => modelDefault,
      };
}

/// Model default used when the backend gives no static value to display
/// (spec §2: model constant 15 m from RTK sampling, backend-configurable).
const double kCalibrationModelBaselineM = 15.0;

/// Frames a session should collect before finishing (backend quality gate:
/// FRAMES_INSUFFICIENT below this; prototype "建议至少 20 帧").
const int kCalibrationTargetFrames = 20;

/// Anchor keep-in radius in meters (server LEFT_ANCHOR_RADIUS gauge).
const double kCalibrationGuardCircleM = 50.0;

/// Session validity window in days — mirrors the backend
/// `CalibrationProperties.sessionValidityDays` default (30). The backend
/// stays the single authority for validity decisions (resolver + A3 status
/// derivation); this constant only drives the client-side countdown render
/// (E-lifecycle customer-facing docs, 2026-12-22).
const int kCalibrationValidityDays = 30;

/// Lead time before expiry at which the M1 row starts warning — inside the
/// final week of a still-VALID window the amber "expiring soon" hint shows
/// (E-lifecycle customer-facing docs, 2026-12-22).
const int kCalibrationExpiryWarningDays = 7;

/// Session lifecycle — mirrors the backend status CHECK constraint
/// (IN_PROGRESS / COMPLETED / ABANDONED / INSUFFICIENT).
enum CalibrationSessionStatus {
  inProgress,
  completed,
  abandoned,
  insufficient;

  static CalibrationSessionStatus fromName(String? name) => switch (name) {
        'COMPLETED' => completed,
        'ABANDONED' => abandoned,
        'INSUFFICIENT' => insufficient,
        _ => inProgress,
      };
}

/// One self-service calibration session (backend `CalibrationSessionDto`).
/// While IN_PROGRESS the frame figures are live server-side statistics —
/// the API exposes the frame-cluster median (basis) only, never individual
/// frames, so the client renders the cluster, not a fake frame cloud.
class CalibrationSessionDetail {
  const CalibrationSessionDetail({
    required this.id,
    required this.deviceId,
    required this.anchorLat,
    required this.anchorLng,
    required this.startedAt,
    required this.status,
    this.basisLat,
    this.basisLng,
    this.endedAt,
    this.frameCount = 0,
    this.scatterP90M,
    this.anchorDistanceM,
    this.eP90M,
    this.abortReason,
  });

  /// Numeric API ids normalised to String — navigation/params and DeviceItem
  /// comparisons are String-typed across the app.
  final String id;
  final String deviceId;

  /// Anchor the rancher confirmed with the phone GPS (WGS-84).
  final double anchorLat;
  final double anchorLng;

  /// Live frame-cluster median (null until the first frame arrives).
  final double? basisLat;
  final double? basisLng;

  /// Raw UTC ISO strings — render via [parseApiTime] (ruling 2026-10-12).
  final String? startedAt;
  final String? endedAt;

  final CalibrationSessionStatus status;
  final int frameCount;
  final double? scatterP90M;

  /// Live median-to-anchor distance (the 50 m keep-in gauge).
  final double? anchorDistanceM;
  final double? eP90M;

  /// Why the session was abandoned (SESSION_TIMEOUT / LEFT_ANCHOR_RADIUS /
  /// FRAMES_INSUFFICIENT / MANUAL); null while in progress.
  final String? abortReason;

  bool get isInProgress => status == CalibrationSessionStatus.inProgress;
  bool get isAbandoned => status == CalibrationSessionStatus.abandoned;

  static CalibrationSessionDetail fromJson(Map<String, dynamic> m) {
    return CalibrationSessionDetail(
      id: _idToString(m['id']),
      deviceId: _idToString(m['deviceId']),
      anchorLat: (m['anchorLat'] as num?)?.toDouble() ?? 0,
      anchorLng: (m['anchorLng'] as num?)?.toDouble() ?? 0,
      basisLat: (m['basisLat'] as num?)?.toDouble(),
      basisLng: (m['basisLng'] as num?)?.toDouble(),
      startedAt: m['startedAt'] as String?,
      endedAt: m['endedAt'] as String?,
      status: CalibrationSessionStatus.fromName(m['status'] as String?),
      frameCount: (m['frameCount'] as num?)?.toInt() ?? 0,
      scatterP90M: (m['scatterP90M'] as num?)?.toDouble(),
      anchorDistanceM: (m['anchorDistanceM'] as num?)?.toDouble(),
      eP90M: (m['eP90M'] as num?)?.toDouble(),
      abortReason: m['abortReason'] as String?,
    );
  }

  /// API ids arrive as JSON numbers (Java Long); tolerate String bodies too.
  static String _idToString(Object? raw) {
    if (raw is num) return raw.toInt().toString();
    return raw?.toString() ?? '';
  }
}

/// Summary of the most recent completed calibration session
/// (backend `QualityLayersDto.LastSession`); null = never completed one.
class CalibrationLastSession {
  const CalibrationLastSession({
    required this.startedAt,
    required this.endedAt,
    required this.frameCount,
    required this.eP90M,
  });

  /// Raw UTC ISO strings — render via [parseApiTime] (ruling 2026-10-12).
  final String? startedAt;
  final String? endedAt;
  final int frameCount;
  final double? eP90M;

  static CalibrationLastSession? fromJson(Map<String, dynamic> m) {
    // Absent (or non-object) lastSession means the device never completed
    // a session — the M0 pending badge and the row subtitle key off null.
    if (m.isEmpty) return null;
    return CalibrationLastSession(
      startedAt: m['startedAt'] as String?,
      endedAt: m['endedAt'] as String?,
      frameCount: (m['frameCount'] as num?)?.toInt() ?? 0,
      eP90M: (m['eP90M'] as num?)?.toDouble(),
    );
  }
}

/// Threshold-override state (backend `QualityLayersDto.Threshold`, Task 8).
class CalibrationThreshold {
  const CalibrationThreshold({
    required this.overrideM,
    required this.overrideValid,
    required this.guardrailMinM,
    required this.guardrailMaxM,
  });

  final double? overrideM;
  final bool overrideValid;
  final double? guardrailMinM;
  final double? guardrailMaxM;

  static CalibrationThreshold? fromJson(Map<String, dynamic> m) {
    if (m.isEmpty) return null;
    return CalibrationThreshold(
      overrideM: (m['overrideM'] as num?)?.toDouble(),
      overrideValid: m['overrideValid'] == true,
      guardrailMinM: (m['guardrailMinM'] as num?)?.toDouble(),
      guardrailMaxM: (m['guardrailMaxM'] as num?)?.toDouble(),
    );
  }
}

/// Three-layer quality view of one device — deserialized from
/// `GET /api/v1/farms/{farmId}/devices/{deviceId}/quality`
/// (backend `QualityLayersDto`, Task 10; M1 list rows + M4 tuning read it).
class QualityLayers {
  const QualityLayers({
    required this.eStaticM,
    required this.source,
    required this.eP95M,
    required this.confidence,
    required this.lastSession,
    required this.threshold,
    required this.currentBaselineM,
  });

  /// Static error from the resolver chain (may be null before first recompute).
  final double? eStaticM;
  final CalibrationSource source;
  final double? eP95M;
  final String? confidence;
  final CalibrationLastSession? lastSession;
  final CalibrationThreshold? threshold;

  /// Display baseline the engine injects today: the valid override, else
  /// E_static (backend javadoc); null → UI falls back to the model baseline.
  final double? currentBaselineM;

  static QualityLayers fromJson(Map<String, dynamic> m) {
    return QualityLayers(
      eStaticM: (m['eStaticM'] as num?)?.toDouble(),
      source: CalibrationSource.fromName(m['eStaticSource'] as String?),
      eP95M: (m['eP95M'] as num?)?.toDouble(),
      confidence: m['confidence'] as String?,
      lastSession: CalibrationLastSession.fromJson(
        m['lastSession'] is Map<String, dynamic>
            ? m['lastSession'] as Map<String, dynamic>
            : const {},
      ),
      threshold: CalibrationThreshold.fromJson(
        m['threshold'] is Map<String, dynamic>
            ? m['threshold'] as Map<String, dynamic>
            : const {},
      ),
      currentBaselineM: (m['currentBaselineM'] as num?)?.toDouble(),
    );
  }
}

/// One row of the M1 overview list. Data comes straight from the A3 device
/// list triple (lifecycle plan 2026-12-19 Task 7/15, spec §3.2 A3) — the
/// overview no longer issues per-device quality requests (legacy-item A3
/// N+1/404 redundancy retired); deep quality layers stay on the detail
/// pages (`calibration_device_quality_controller`). The backend derives the
/// status from the session table, so unbound devices reach the list too.
class DeviceCalibrationRow {
  const DeviceCalibrationRow({required this.device});

  final DeviceItem device;

  /// Parsed four-state lifecycle; null when the backend did not fill the A3
  /// triple (older backend / non-list construction) — UI hides the badge and
  /// the row is not counted as pending.
  DeviceCalibrationStatus? get lifecycle => device.calibrationLifecycle;

  bool get isValid => lifecycle == DeviceCalibrationStatus.valid;

  /// Needs (re-)calibration: never calibrated, expired, or invalidated —
  /// spec §1.5.4 puts invalidated devices back into the "待标定" state, and
  /// an expired session no longer carries the static error either.
  bool get needsCalibration =>
      lifecycle != null && lifecycle != DeviceCalibrationStatus.valid;

  /// Where the current static error comes from (A3 `eStaticSource`), for the
  /// compact source badge; unknown/absent names degrade to the model badge.
  CalibrationSource get source =>
      CalibrationSource.fromName(device.eStaticSource);

  /// True when a completed calibration session exists (A3 `lastSessionAt`).
  bool get hasSession => device.lastSessionAt != null;

  /// Last completed session end in the active presentation timezone.
  DateTime? get lastEndedAt => parseApiTime(device.lastSessionAt);

  /// When the newest COMPLETED session leaves the validity window
  /// (ended_at + [kCalibrationValidityDays], the backend's rolling window);
  /// null without a session (E-lifecycle docs 2026-12-22).
  DateTime? get expiresAt {
    final ended = lastEndedAt;
    if (ended == null) return null;
    return ended.add(const Duration(days: kCalibrationValidityDays));
  }

  /// Still VALID but inside the final [kCalibrationExpiryWarningDays] of the
  /// window — the amber "expiring soon" hint state. EXPIRED/INVALIDATED/
  /// MISSING and session-less rows never warn this way (they have their own
  /// badge / hint states).
  bool isExpiringSoon({DateTime? now}) {
    if (lifecycle != DeviceCalibrationStatus.valid) return false;
    final expiry = expiresAt;
    if (expiry == null) return false;
    final at = now ?? DateTime.now();
    // Strictly inside the lead window: at exactly N days left the customer
    // copy still reads "有效期 30 天", so the countdown starts the day after.
    return !expiry.isBefore(at) &&
        expiry
            .isBefore(at.add(const Duration(days: kCalibrationExpiryWarningDays)));
  }
}
