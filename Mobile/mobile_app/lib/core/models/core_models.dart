import 'package:latlong2/latlong.dart';

enum TrajectoryRange { h24, d7, d30 }

class GeoPoint {
  const GeoPoint({
    required this.lat,
    required this.lng,
    required this.timestamp,
  });
  final double lat;
  final double lng;
  final String timestamp;

  LatLng toLatLng() => LatLng(lat, lng);
}

class FencePolygon {
  const FencePolygon({
    required this.id,
    required this.name,
    required this.points,
    required this.colorValue,
    this.type = 'polygon',
    this.alarmEnabled = true,
    this.active = true,
    this.areaHectares = 1.0,
  });

  final String id;
  final String name;
  final List<LatLng> points;
  final int colorValue;
  final String type;
  final bool alarmEnabled;
  final bool active;
  final double areaHectares;
}

class DashboardMetric {
  const DashboardMetric({
    required this.widgetKey,
    required this.title,
    required this.value,
  });

  final String widgetKey;
  final String title;
  final String value;
}

enum LivestockHealth { healthy, watch, abnormal }

enum Breed {
  angus,
  wagyu,
  simmental,
  limousin,
  other;

  /// Parse from API string code (e.g. 'ANGUS', 'Simmental', '安格斯').
  static Breed fromString(String? raw) {
    if (raw == null) return Breed.other;
    final code = raw.toUpperCase();
    const map = {
      'ANGUS': Breed.angus,
      'WAGYU': Breed.wagyu,
      'SIMMENTAL': Breed.simmental,
      'LIMOUSIN': Breed.limousin,
    };
    return map[code] ?? Breed.other;
  }
}

class LivestockInfo {
  const LivestockInfo({
    required this.livestockCode,
    required this.livestockId,
    required this.breed,
    required this.ageMonths,
    required this.weightKg,
    required this.health,
    required this.fenceId,
    required this.lat,
    required this.lng,
  });

  final String livestockCode;
  final String livestockId;
  final Breed breed;
  final int ageMonths;
  final double weightKg;
  final LivestockHealth health;
  final String fenceId;
  final double lat;
  final double lng;
}

class MarkedSourceInfo {
  const MarkedSourceInfo({
    required this.diseaseType,
    required this.markedAt,
    required this.contactCount,
  });

  /// Disease preset text submitted at mark time (backend stores verbatim).
  final String diseaseType;
  /// When the latest outbound row was stamped (backend `markedAt`, UTC).
  final DateTime markedAt;
  /// Marked outbound contact rows = animals claimed by this epidemic source.
  final int contactCount;
}

class LivestockDetail {
  const LivestockDetail({
    required this.livestockCode,
    required this.livestockId,
    required this.breed,
    required this.ageMonths,
    required this.weightKg,
    required this.health,
    required this.fenceId,
    required this.devices,
    required this.bodyTemp,
    required this.activityLevel,
    required this.ruminationFreq,
    required this.lastLocation,
    this.markedSource,
    this.lastPositionAt,
    this.gender,
    this.birthDate,
    this.siteId,
    this.siteName,
  });

  final String livestockCode;
  final String livestockId;
  final Breed breed;
  final int ageMonths;
  final double weightKg;
  final LivestockHealth health;
  final String fenceId;
  final List<DeviceItem> devices;
  final double bodyTemp;
  final String activityLevel;
  final String ruminationFreq;
  final String lastLocation;
  /// Epidemic mark state for the detail-page mark-diseased entry
  /// (plan Task 6); null = not marked.
  final MarkedSourceInfo? markedSource;
  /// When the last GPS fix was recorded (backend `lastPositionAt`, UTC).
  final DateTime? lastPositionAt;
  final String? gender;
  final DateTime? birthDate;
  /// Home fence-alert site (issue #131); null = unassigned (older backends
  /// never send it, so the UI shows the unassigned placeholder).
  final int? siteId;
  final String? siteName;
}

enum DeviceType { gps, rumenCapsule, earTag }

extension DeviceTypeCapabilities on DeviceType {
  bool get supportsGps => this == DeviceType.gps || this == DeviceType.earTag;
}

enum DeviceStatus { online, offline }

/// Four-state calibration lifecycle status of one device (lifecycle plan
/// 2026-12-19 Task 7, spec §3.2 A3/A4). The backend derives it from the
/// calibration session table, so it also covers unbound devices.
enum DeviceCalibrationStatus { valid, expired, invalidated, missing }

/// Lenient parse of the backend enum name; unknown/null API values yield
/// null so callers simply hide the badge instead of guessing a state.
DeviceCalibrationStatus? deviceCalibrationStatusFromApi(String? raw) =>
    switch (raw?.toUpperCase()) {
      'VALID' => DeviceCalibrationStatus.valid,
      'EXPIRED' => DeviceCalibrationStatus.expired,
      'INVALIDATED' => DeviceCalibrationStatus.invalidated,
      'MISSING' => DeviceCalibrationStatus.missing,
      _ => null,
    };

class DeviceItem {
  const DeviceItem({
    required this.id,
    required this.name,
    required this.type,
    required this.status,
    required this.boundLivestockCode,
    this.batteryPercent,
    this.signalStrength,
    this.lastSync,
    this.platformDeviceId,
    this.rssi,
    this.snr,
    this.lastGateway,
    this.antiDisassemblyStatus,
    this.lastTelemetrySyncedAt,
    this.devEui,
    this.serialNo,
    this.runtimeStatus,
    this.softwareVersion,
    this.hardwareVersion,
    this.deviceTypeName,
    this.lifecycleStatus,
    this.lastOnlineAt,
    // A3 (lifecycle plan Task 7): raw backend enum name, filled only by the
    // device list endpoint; null on other construction paths.
    this.calibrationStatus,
    this.lastSessionAt,
    this.eStaticSource,
    // TODO #30 (2026-12-21): true while the device owns an IN_PROGRESS
    // calibration session (backend DeviceDto.hasActiveSession — same finder
    // as the session-create 409 gate). Older backends omit it → false, so
    // the picker badge simply stays hidden.
    this.hasActiveSession = false,
  });

  final String id;
  final String name;
  final DeviceType type;
  final DeviceStatus status;
  final String boundLivestockCode;
  final int? batteryPercent;
  final String? signalStrength;
  final String? lastSync;
  final String? platformDeviceId;
  final int? rssi;
  final String? snr;
  final String? lastGateway;
  final int? antiDisassemblyStatus;
  final String? lastTelemetrySyncedAt;
  final String? devEui;
  final String? serialNo;
  final String? runtimeStatus;
  final String? softwareVersion;
  final String? hardwareVersion;
  final String? deviceTypeName;
  final String? lifecycleStatus;

  /// Backend DeviceDto.lastOnlineAt (raw ISO string) — issue #126 made the
  /// platform views need it explicitly; [lastSync] keeps the legacy fallback
  /// role for older callers.
  final String? lastOnlineAt;

  /// A3 lifecycle triple (lifecycle plan Task 7): raw four-state calibration
  /// status name plus the observability pair. Null when the endpoint did not
  /// fill them (older backend / non-list construction).
  final String? calibrationStatus;
  final String? lastSessionAt;
  final String? eStaticSource;

  /// TODO #30: the device owns an IN_PROGRESS calibration session right now
  /// (A3 list flag; see the constructor doc). MISSING is deliberately not
  /// split — this boolean is how a running session shows through.
  final bool hasActiveSession;

  /// Parsed lifecycle state; null when unparseable so UI hides the badge.
  DeviceCalibrationStatus? get calibrationLifecycle =>
      deviceCalibrationStatusFromApi(calibrationStatus);

  bool get isPlatformRegistered => platformDeviceId != null;
  bool get hasTamperAlert =>
      antiDisassemblyStatus != null && antiDisassemblyStatus != 0;
  bool get isActivated =>
      lifecycleStatus == null || lifecycleStatus!.toUpperCase() == 'ACTIVE';

  DeviceItem copyWith({
    String? boundLivestockCode,
    int? batteryPercent,
    int? rssi,
    String? platformDeviceId,
  }) {
    return DeviceItem(
      id: id,
      name: name,
      type: type,
      status: status,
      boundLivestockCode: boundLivestockCode ?? this.boundLivestockCode,
      batteryPercent: batteryPercent ?? this.batteryPercent,
      signalStrength: signalStrength,
      lastSync: lastSync,
      platformDeviceId: platformDeviceId ?? this.platformDeviceId,
      rssi: rssi ?? this.rssi,
      snr: snr,
      lastGateway: lastGateway,
      antiDisassemblyStatus: antiDisassemblyStatus,
      lastTelemetrySyncedAt: lastTelemetrySyncedAt,
      devEui: devEui,
      runtimeStatus: runtimeStatus,
      softwareVersion: softwareVersion,
      hardwareVersion: hardwareVersion,
      deviceTypeName: deviceTypeName,
      lifecycleStatus: lifecycleStatus,
      calibrationStatus: calibrationStatus,
      lastSessionAt: lastSessionAt,
      eStaticSource: eStaticSource,
      hasActiveSession: hasActiveSession,
    );
  }
}

class StatsChartData {
  const StatsChartData({
    required this.label,
    required this.value,
    required this.color,
  });

  final String label;
  final double value;
  final int color;
}

class StatsHealthSummary {
  const StatsHealthSummary({
    required this.healthyCount,
    required this.watchCount,
    required this.abnormalCount,
  });

  final int healthyCount;
  final int watchCount;
  final int abnormalCount;
}

class StatsAlertSummary {
  const StatsAlertSummary({
    required this.fenceBreachCount,
    required this.signalLostCount,
    required this.dailyTrend,
  });

  final int fenceBreachCount;
  final int signalLostCount;
  final List<StatsChartData> dailyTrend;
}

class StatsDeviceSummary {
  const StatsDeviceSummary({
    required this.totalDevices,
    required this.onlineCount,
    required this.weeklyOnlineRate,
    required this.weeklyTrend,
  });

  final int totalDevices;
  final int onlineCount;
  final double weeklyOnlineRate;
  final List<StatsChartData> weeklyTrend;
}

enum StatsTimeRange { d7, d30 }

class AlertItem {
  const AlertItem({
    required this.id,
    required this.title,
    required this.subtitle,
    required this.priority,
    required this.type,
    required this.stage,
    required this.livestockCode,
    this.livestockId,
    this.source = 'RULE',
    this.severity = 'WARNING',
    this.read = false,
    this.occurredAt,
    this.resolvedAt,
    this.fenceName,
    this.resolvedType,
    this.fenceId,
    this.deviceCode,
    this.deviceId,
    this.phase,
    this.alertConfidence,
    this.qualitySource,
    this.signedDistanceM,
    this.messageKey,
  });

  final String id;
  final String title;
  final String subtitle;
  final String priority;
  final String type;
  final String stage;
  final String livestockCode;
  final String? livestockId;
  final String source; // RULE / AI
  final String severity; // INFO | WARNING | CRITICAL
  final bool read;
  final String? occurredAt;
  final String? resolvedAt;
  final String? fenceName;
  final String? resolvedType; // AUTO | MANUAL_DISMISS
  final String? fenceId;

  /// Device serial for device-originated alerts (DEVICE_LOW_BATTERY etc.).
  final String? deviceCode;

  /// Device row id, used to load the persisted GPS quality (P3-T5).
  final String? deviceId;

  /// Issue #78: APPROACHING / JUST_LEFT / FAR for three-level fence alerts;
  /// null for legacy rows (render by [type]).
  final String? phase;

  /// Alert confidence OK / MARGINAL / LOW (§4.6); null for legacy rows.
  final String? alertConfidence;

  /// Quality source REPORTED / HISTORICAL / DEFAULT; null for legacy rows.
  final String? qualitySource;

  /// Signed distance snapshot at creation (negative inside); null for legacy.
  final double? signedDistanceM;

  /// Rule message key; a `.rebased` suffix marks a rebaseline alert.
  final String? messageKey;

  bool get isThreeLevelFenceAlert => phase != null && phase!.isNotEmpty;
  bool get isRebased => messageKey?.endsWith('.rebased') ?? false;
}
