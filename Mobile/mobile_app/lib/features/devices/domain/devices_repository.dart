import 'package:hkt_livestock_agentic/core/models/core_models.dart';

class DevicesListData {
  const DevicesListData({
    required this.items,
    required this.total,
    required this.page,
    required this.pageSize,
  });

  final List<DeviceItem> items;
  final int total;
  final int page;
  final int pageSize;
}

class DeviceLicense {
  const DeviceLicense({
    required this.id,
    required this.deviceId,
    required this.licenseKey,
    required this.status,
  });

  final String id;
  final String deviceId;
  final String licenseKey;
  final String status;
}

class Installation {
  const Installation({
    required this.id,
    required this.deviceId,
    required this.livestockId,
    required this.installedAt,
    this.active = true,
  });

  final String id;
  final String deviceId;
  final String livestockId;
  final String installedAt;
  final bool active;
}

/// Issue #78 P3: persisted per-device GPS error estimate.
class DeviceGpsQuality {
  const DeviceGpsQuality({
    required this.deviceId,
    this.eP50M,
    this.eP95M,
    this.deviceQualityConfidence,
    this.source,
    this.sampleCount = 0,
    this.restSampleCount = 0,
    this.snrMedian,
    this.windowStart,
    this.windowEnd,
    this.updatedAt,
    this.eStaticM,
    this.eStaticSource,
    this.thresholdOverrideM,
    this.thresholdOverrideValid,
  });

  final String deviceId;
  final double? eP50M;
  final double? eP95M;
  final String? deviceQualityConfidence;
  final String? source;
  final int sampleCount;
  final int restSampleCount;
  final double? snrMedian;
  final String? windowStart;
  final String? windowEnd;
  final String? updatedAt;

  /// Engine's effective static layer (#141, D-W1 fix 2026-12-21); null while
  /// the row predates the static resolver or E_static is unresolved.
  final double? eStaticM;

  /// Provenance of [eStaticM] (CALIBRATION_SESSION / CALIBRATION_POINT /
  /// REPORTED_ACCURACY / MODEL_DEFAULT); null on legacy rows.
  final String? eStaticSource;

  /// Rancher's in-guardrail threshold adjustment in meters; null = none.
  final double? thresholdOverrideM;

  /// Minimal read caliber: override inside [0.5 × E_static, 2 × E_static].
  /// Full-predicate status stays on the tuning endpoint (backend
  /// ThresholdOverrideService.status).
  final bool? thresholdOverrideValid;

  factory DeviceGpsQuality.fromJson(Map<String, dynamic> m) {
    return DeviceGpsQuality(
      deviceId: (m['deviceId'] ?? '').toString(),
      eP50M: (m['eP50M'] as num?)?.toDouble(),
      eP95M: (m['eP95M'] as num?)?.toDouble(),
      deviceQualityConfidence: m['deviceQualityConfidence'] as String?,
      source: m['source'] as String?,
      sampleCount: (m['sampleCount'] as num?)?.toInt() ?? 0,
      restSampleCount: (m['restSampleCount'] as num?)?.toInt() ?? 0,
      snrMedian: (m['snrMedian'] as num?)?.toDouble(),
      windowStart: m['windowStart'] as String?,
      windowEnd: m['windowEnd'] as String?,
      updatedAt: m['updatedAt'] as String?,
      eStaticM: (m['eStaticM'] as num?)?.toDouble(),
      eStaticSource: m['eStaticSource'] as String?,
      thresholdOverrideM: (m['thresholdOverrideM'] as num?)?.toDouble(),
      thresholdOverrideValid: m['thresholdOverrideValid'] as bool?,
    );
  }
}

class StationaryCandidate {
  const StationaryCandidate({
    required this.deviceId,
    this.livestockId,
    required this.deviceCode,
    required this.windowStart,
    required this.windowEnd,
    required this.frameCount,
    required this.spreadP95M,
  });

  final String deviceId;
  final String? livestockId;
  final String? deviceCode;
  final String windowStart;
  final String windowEnd;
  final int frameCount;
  final double spreadP95M;

  factory StationaryCandidate.fromJson(Map<String, dynamic> m) {
    return StationaryCandidate(
      deviceId: (m['deviceId'] ?? '').toString(),
      livestockId: m['livestockId']?.toString(),
      deviceCode: m['deviceCode'] as String?,
      windowStart: m['windowStart'] as String? ?? '',
      windowEnd: m['windowEnd'] as String? ?? '',
      frameCount: (m['frameCount'] as num?)?.toInt() ?? 0,
      spreadP95M: (m['spreadP95M'] as num?)?.toDouble() ?? 0,
    );
  }
}

class GpsPoint {
  const GpsPoint({
    required this.lat,
    required this.lng,
    required this.timestamp,
    this.livestockId,
  });

  final double lat;
  final double lng;
  final String timestamp;
  final String? livestockId;
}

class TbDeviceCandidate {
  const TbDeviceCandidate({
    required this.tbDeviceId,
    required this.tbDeviceName,
    required this.profileId,
    required this.profileName,
    required this.deviceType,
    required this.profileValid,
  });

  final String tbDeviceId;
  final String tbDeviceName;
  final String profileId;
  final String profileName;
  final String? deviceType;
  final bool profileValid;
}

class TbDevicePreflight {
  const TbDevicePreflight({
    required this.eui,
    required this.status,
    required this.nsProjectId,
    required this.nsAppId,
    required this.candidates,
    required this.latestTelemetryAt,
    required this.localDeviceId,
    required this.localDeviceCode,
    required this.bindingStatus,
    required this.activeInstallation,
    required this.activeInstallationLivestockId,
    // A4 (lifecycle plan 2026-12-19 Task 7): four-state calibration status
    // name (VALID/EXPIRED/INVALIDATED/MISSING); null before the device row
    // exists locally.
    this.calibrationStatus,
    // P1-2 triage flag: false = the EUI is NOT ingested locally yet, so the
    // wizard must guide the livestock-less provision first (an enforce=on
    // gate 409 would roll back the transaction-local device row). Defaults
    // to true so test doubles and older backends keep the previous shape.
    this.localDeviceIngested = true,
  });

  final String eui;
  final String status;
  final int? nsProjectId;
  final int? nsAppId;
  final List<TbDeviceCandidate> candidates;
  final String? latestTelemetryAt;
  final String? localDeviceId;
  final String? localDeviceCode;
  final String? bindingStatus;
  final bool activeInstallation;
  final String? activeInstallationLivestockId;
  final String? calibrationStatus;
  final bool localDeviceIngested;

  /// Parsed lifecycle state for badge rendering; null when the backend did
  /// not report a local device (or an unknown enum name arrived).
  DeviceCalibrationStatus? get calibrationLifecycle =>
      deviceCalibrationStatusFromApi(calibrationStatus);

  TbDeviceCandidate? get selectedCandidate =>
      candidates.length == 1 ? candidates.first : null;

  bool get canProvision =>
      selectedCandidate != null && selectedCandidate!.profileValid;
}

class TbDeviceProvisionResult {
  const TbDeviceProvisionResult({
    required this.eui,
    required this.localDeviceId,
    required this.deviceCode,
    required this.deviceStatus,
    required this.bindingStatus,
    required this.livestockId,
    required this.installationCreated,
    required this.deviceType,
    required this.firstTelemetryTrigger,
  });

  final String eui;
  final String localDeviceId;
  final String deviceCode;
  final String deviceStatus;
  final String bindingStatus;
  final String? livestockId;
  final bool installationCreated;
  final String? deviceType;
  final String firstTelemetryTrigger;
}

abstract class DevicesRepository {
  Future<DevicesListData> loadDevices({
    int page = 1,
    int pageSize = 20,
    String? keyword,
    bool? unboundOnly,
  });

  Future<DeviceItem> loadDetail(String id);

  /// Persisted GPS quality; null when the device has no row yet. Default null
  /// keeps test doubles source-compatible.
  Future<DeviceGpsQuality?> loadGpsQuality(String id) async => null;

  Future<List<StationaryCandidate>> loadStationaryCandidates() async => const [];

  Future<void> submitStationaryFeedback({
    required String deviceId,
    required String windowStart,
    required String windowEnd,
    required String verdict,
  }) async {}

  Future<DeviceItem> create(Map<String, dynamic> body);

  Future<DeviceItem> update(String id, Map<String, dynamic> body);

  Future<void> activate(String id);

  Future<void> decommission(String id);

  Future<void> delete(String id);

  Future<List<DeviceLicense>> loadLicenses();

  Future<List<Installation>> loadInstallations({int? pageSize, String? livestockId});

  Future<void> uninstall(String installationId);

  Future<List<GpsPoint>> loadLatestGps();

  Future<List<GpsPoint>> loadGpsHistory(String livestockId);

  Future<Map<String, dynamic>> loadDeviceHealth(String deviceId);

  Future<TbDevicePreflight> preflightTbDevice(String eui);

  Future<TbDeviceProvisionResult> provisionTbDevice({
    required String eui,
    String? deviceCode,
    String? deviceType,
    String? livestockId,
  });
}
