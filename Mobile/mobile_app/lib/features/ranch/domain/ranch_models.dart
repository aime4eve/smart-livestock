import 'package:latlong2/latlong.dart';

// ── Overall Stats ──────────────────────────────────────────

class RanchOverviewStats {
  const RanchOverviewStats({
    required this.totalLivestock,
    required this.healthyRate,
    required this.alertCount,
    required this.criticalCount,
    required this.deviceOnlineRate,
    required this.inFenceRate,
    this.noGpsCount = 0,
    this.outsideFenceCount = 0,
  });

  final int totalLivestock;
  final double? healthyRate;
  final int alertCount;
  final int criticalCount;
  final double deviceOnlineRate;
  final double? inFenceRate;

  /// Livestock without any GPS fix — they belong to no fence.
  final int noGpsCount;

  /// Livestock with a GPS fix but outside every active fence.
  final int outsideFenceCount;

  factory RanchOverviewStats.fromJson(Map<String, dynamic> m) {
    return RanchOverviewStats(
      totalLivestock: m['totalLivestock'] as int? ?? 0,
      healthyRate: (m['healthyRate'] as num?)?.toDouble(),
      alertCount: m['alertCount'] as int? ?? 0,
      criticalCount: m['criticalCount'] as int? ?? 0,
      deviceOnlineRate: (m['deviceOnlineRate'] as num?)?.toDouble() ?? 0.0,
      inFenceRate: (m['inFenceRate'] as num?)?.toDouble(),
      noGpsCount: m['noGpsCount'] as int? ?? 0,
      outsideFenceCount: m['outsideFenceCount'] as int? ?? 0,
    );
  }
}

// ── Scene Summary ──────────────────────────────────────────

/// NIX-389 three-state gating of a health scene tile. The server is the
/// single source of truth (ranch-overview sceneSummary.gating); the client
/// never derives gating from tier or feature flags.
enum SceneGatingState { open, locked, hidden }

/// Loose parse of one gating value: unknown or non-string values fall back
/// to locked so an unrecognized server state never leaks gated content.
SceneGatingState sceneGatingStateFromRaw(String? raw) {
  switch (raw) {
    case 'OPEN':
      return SceneGatingState.open;
    case 'HIDDEN':
      return SceneGatingState.hidden;
    case 'LOCKED':
      return SceneGatingState.locked;
    default:
      return SceneGatingState.locked;
  }
}

/// Calving scene counts (NIX-389): heads in the alert band (>= 70) and the
/// watch band (50-69) of the current calving risk snapshot.
class RanchSceneSummaryCalving {
  const RanchSceneSummaryCalving({
    required this.highRiskCount,
    required this.watchCount,
  });
  final int highRiskCount;
  final int watchCount;

  static const zero = RanchSceneSummaryCalving(highRiskCount: 0, watchCount: 0);

  factory RanchSceneSummaryCalving.fromJson(Map<String, dynamic>? m) {
    return RanchSceneSummaryCalving(
      highRiskCount: m?['highRiskCount'] as int? ?? 0,
      watchCount: m?['watchCount'] as int? ?? 0,
    );
  }
}

/// Gating states of the six health tiles in the fixed
/// fever/digestive/estrus/epidemic/ai/calving order of the backend.
class RanchSceneGating {
  const RanchSceneGating({
    required this.fever,
    required this.digestive,
    required this.estrus,
    required this.epidemic,
    required this.ai,
    required this.calving,
  });

  final SceneGatingState fever;
  final SceneGatingState digestive;
  final SceneGatingState estrus;
  final SceneGatingState epidemic;
  final SceneGatingState ai;
  final SceneGatingState calving;

  /// Legacy payloads without the gating object mean no gating contract —
  /// every tile renders as before.
  const RanchSceneGating.allOpen()
      : fever = SceneGatingState.open,
        digestive = SceneGatingState.open,
        estrus = SceneGatingState.open,
        epidemic = SceneGatingState.open,
        ai = SceneGatingState.open,
        calving = SceneGatingState.open;

  factory RanchSceneGating.fromJson(Map<String, dynamic>? m) {
    if (m == null) return const RanchSceneGating.allOpen();
    // Loose read: values arrive as strings from the server, but a malformed
    // payload (wrong JSON type) must fall back to locked, never throw.
    String? raw(Object? v) => v?.toString();
    return RanchSceneGating(
      fever: sceneGatingStateFromRaw(raw(m['fever'])),
      digestive: sceneGatingStateFromRaw(raw(m['digestive'])),
      estrus: sceneGatingStateFromRaw(raw(m['estrus'])),
      epidemic: sceneGatingStateFromRaw(raw(m['epidemic'])),
      ai: sceneGatingStateFromRaw(raw(m['ai'])),
      calving: sceneGatingStateFromRaw(raw(m['calving'])),
    );
  }
}

class RanchSceneSummaryFever {
  const RanchSceneSummaryFever({required this.abnormalCount, required this.criticalCount});
  final int abnormalCount;
  final int criticalCount;

  factory RanchSceneSummaryFever.fromJson(Map<String, dynamic>? m) {
    return RanchSceneSummaryFever(
      abnormalCount: m?['abnormalCount'] as int? ?? 0,
      criticalCount: m?['criticalCount'] as int? ?? 0,
    );
  }
}

class RanchSceneSummaryDigestive {
  const RanchSceneSummaryDigestive({required this.abnormalCount, required this.watchCount});
  final int abnormalCount;
  final int watchCount;

  factory RanchSceneSummaryDigestive.fromJson(Map<String, dynamic>? m) {
    return RanchSceneSummaryDigestive(
      abnormalCount: m?['abnormalCount'] as int? ?? 0,
      watchCount: m?['watchCount'] as int? ?? 0,
    );
  }
}

class RanchSceneSummaryEstrus {
  const RanchSceneSummaryEstrus({required this.highScoreCount});
  final int highScoreCount;

  factory RanchSceneSummaryEstrus.fromJson(Map<String, dynamic>? m) {
    return RanchSceneSummaryEstrus(
      highScoreCount: m?['highScoreCount'] as int? ?? 0,
    );
  }
}

class RanchSceneSummaryEpidemic {
  const RanchSceneSummaryEpidemic({required this.abnormalRate});
  final double abnormalRate;

  factory RanchSceneSummaryEpidemic.fromJson(Map<String, dynamic>? m) {
    return RanchSceneSummaryEpidemic(
      abnormalRate: (m?['abnormalRate'] as num?)?.toDouble() ?? 0.0,
    );
  }
}

class RanchSceneSummary {
  const RanchSceneSummary({
    required this.fever,
    required this.digestive,
    required this.estrus,
    required this.epidemic,
    this.calving = RanchSceneSummaryCalving.zero,
    this.gating = const RanchSceneGating.allOpen(),
  });

  final RanchSceneSummaryFever fever;
  final RanchSceneSummaryDigestive digestive;
  final RanchSceneSummaryEstrus estrus;
  final RanchSceneSummaryEpidemic epidemic;

  /// NIX-389 calving tile counts (ranch-overview only).
  final RanchSceneSummaryCalving calving;

  /// NIX-389 server-driven three-state gating of the six health tiles
  /// (ranch-overview only; legacy payloads default to all open).
  final RanchSceneGating gating;

  factory RanchSceneSummary.fromJson(Map<String, dynamic>? m) {
    return RanchSceneSummary(
      fever: RanchSceneSummaryFever.fromJson(m?['fever'] != null ? Map<String, dynamic>.from(m?['fever'] as Map) : null),
      digestive: RanchSceneSummaryDigestive.fromJson(m?['digestive'] != null ? Map<String, dynamic>.from(m?['digestive'] as Map) : null),
      estrus: RanchSceneSummaryEstrus.fromJson(m?['estrus'] != null ? Map<String, dynamic>.from(m?['estrus'] as Map) : null),
      epidemic: RanchSceneSummaryEpidemic.fromJson(m?['epidemic'] != null ? Map<String, dynamic>.from(m?['epidemic'] as Map) : null),
      calving: RanchSceneSummaryCalving.fromJson(m?['calving'] != null ? Map<String, dynamic>.from(m?['calving'] as Map) : null),
      gating: RanchSceneGating.fromJson(m?['gating'] != null ? Map<String, dynamic>.from(m?['gating'] as Map) : null),
    );
  }
}

// ── Pending Task ───────────────────────────────────────────

class RanchPendingTask {
  const RanchPendingTask({
    required this.id,
    required this.title,
    required this.subtitle,
    required this.routePath,
    required this.severity,
  });

  final String id;
  final String title;
  final String subtitle;
  final String routePath;
  final String severity;

  factory RanchPendingTask.fromJson(Map<String, dynamic> m) {
    return RanchPendingTask(
      id: (m['id'] ?? '').toString(),
      title: m['title'] as String? ?? '',
      subtitle: m['subtitle'] as String? ?? '',
      routePath: m['routePath'] as String? ?? '',
      severity: m['severity'] as String? ?? 'INFO',
    );
  }
}

// ── Fence Data ─────────────────────────────────────────────

class RanchFenceData {
  const RanchFenceData({
    required this.id,
    required this.name,
    required this.active,
    required this.type,
    required this.colorValue,
    required this.points,
    required this.areaHectares,
    required this.livestockCount,
    required this.version,
    this.generationMetadata,
    this.bufferPoints = const [],
    this.bufferDistance = 50,
  });

  final String id;
  final String name;
  final bool active;
  final String type;
  final int colorValue;
  final List<LatLng> points;
  final double areaHectares;
  final int livestockCount;
  final int version;

  /// Generation provenance (spec §4.3); null for manually drawn fences.
  final Map<String, dynamic>? generationMetadata;

  /// Pre-computed JTS buffer ring (WGS-84) from the backend — the exact
  /// geometry the alert engine tests against. Empty when the fence has no
  /// stored buffer polygon (NIX-412: never recompute locally; skip the band).
  final List<LatLng> bufferPoints;
  final int bufferDistance;

  factory RanchFenceData.fromJson(Map<String, dynamic> m) {
    final rawColor = m['color'] as String? ?? '#FF4C9A5F';
    final colorValue = _parseColor(rawColor);
    final rawPoints = (m['points'] as List?)
            ?.whereType<Map<String, dynamic>>()
            .map((p) => LatLng(
                  (p['lat'] as num?)?.toDouble() ?? 0.0,
                  (p['lng'] as num?)?.toDouble() ?? 0.0,
                ))
            .toList() ??
        [];
    // NIX-412: backend-computed JTS buffer ring; empty when absent — the
    // warning band is skipped (never recomputed client-side).
    final rawBufferPoints = (m['bufferPolygon'] as List?)
            ?.whereType<Map<String, dynamic>>()
            .map((p) => LatLng(
                  (p['lat'] as num?)?.toDouble() ?? 0.0,
                  (p['lng'] as num?)?.toDouble() ?? 0.0,
                ))
            .toList() ??
        const <LatLng>[];
    return RanchFenceData(
      id: (m['id'] ?? '').toString(),
      name: m['name'] as String? ?? '',
      active: m['active'] as bool? ?? true,
      type: m['type'] as String? ?? 'POLYGON',
      colorValue: colorValue,
      points: rawPoints,
      areaHectares: (m['areaHectares'] as num?)?.toDouble() ?? 0.0,
      livestockCount: m['livestockCount'] as int? ?? 0,
      version: m['version'] as int? ?? 1,
      // Keep the JSON object as-is; malformed shapes degrade to null.
      generationMetadata: m['generationMetadata'] is Map
          ? Map<String, dynamic>.from(m['generationMetadata'] as Map)
          : null,
      bufferPoints: rawBufferPoints,
      bufferDistance: (m['bufferDistance'] as num?)?.toInt() ?? 50,
    );
  }
}

// ── Fence Zone Data ────────────────────────────────────────

class FenceZoneData {
  const FenceZoneData({
    required this.id,
    required this.fenceId,
    required this.name,
    required this.zoneType,
    required this.alertRadius,
    required this.severity,
  });

  final String id;
  final String fenceId;
  final String name;
  final String zoneType;
  final int alertRadius;
  final String severity;

  factory FenceZoneData.fromJson(Map<String, dynamic> m) {
    return FenceZoneData(
      id: (m['id'] ?? '').toString(),
      fenceId: (m['fenceId'] ?? '').toString(),
      name: m['name'] as String? ?? '',
      zoneType: m['zoneType'] as String? ?? '',
      alertRadius: m['alertRadius'] as int? ?? 20,
      severity: m['severity'] as String? ?? 'INFO',
    );
  }
}

// ── Livestock Marker ───────────────────────────────────────

class RanchLivestockMarker {
  const RanchLivestockMarker({
    required this.livestockId,
    required this.livestockCode,
    required this.latitude,
    required this.longitude,
    required this.healthStatus,
    required this.primaryAlert,
    this.hasHealthTicket = false,
  });

  final String livestockId;
  final String livestockCode;
  final double latitude;
  final double longitude;
  final String healthStatus;
  final String primaryAlert;
  /// NIX-245：有活跃健康单（地图红点）。
  final bool hasHealthTicket;

  LatLng toLatLng() => LatLng(latitude, longitude);

  factory RanchLivestockMarker.fromJson(Map<String, dynamic> m) {
    return RanchLivestockMarker(
      livestockId: (m['livestockId'] ?? '').toString(),
      livestockCode: (m['livestockCode'] ?? '') as String,
      latitude: (m['latitude'] as num?)?.toDouble() ?? 0.0,
      longitude: (m['longitude'] as num?)?.toDouble() ?? 0.0,
      healthStatus: (m['healthStatus'] ?? 'NORMAL') as String,
      primaryAlert: (m['primaryAlert'] ?? '') as String,
      hasHealthTicket: m['hasHealthTicket'] as bool? ?? false,
    );
  }
}

// ── Alert Data ─────────────────────────────────────────────

class RanchAlertData {
  const RanchAlertData({
    required this.id,
    required this.type,
    required this.severity,
    required this.status,
    required this.message,
    this.livestockId,
    this.fenceId,
    this.occurredAt,
    this.read = false,
    this.distance,
    this.direction,
    this.resolvedType,
    this.resolvedAt,
    this.deviceCode,
    this.phase,
    this.alertConfidence,
    this.qualitySource,
    this.signedDistanceM,
    this.messageKey,
  });

  final String id;
  final String type;
  final String severity;
  final String status;
  final String message;
  final String? livestockId;
  final String? fenceId;
  final String? occurredAt;
  final bool read;
  final double? distance;
  final String? direction;
  final String? resolvedType;
  final String? resolvedAt;

  /// Device serial for device-originated alerts (low battery, tamper).
  final String? deviceCode;

  /// Issue #78: three-level fence phase / confidence; null for legacy rows.
  final String? phase;
  final String? alertConfidence;
  final String? qualitySource;
  final double? signedDistanceM;
  final String? messageKey;

  bool get isRebased => messageKey?.endsWith('.rebased') ?? false;

  factory RanchAlertData.fromJson(Map<String, dynamic> m) {
    return RanchAlertData(
      id: (m['id'] ?? '').toString(),
      type: (m['type'] ?? '') as String,
      severity: (m['severity'] ?? '') as String,
      status: (m['status'] ?? '') as String,
      message: (m['message'] ?? '') as String,
      livestockId: m['livestockId']?.toString(),
      fenceId: m['fenceId']?.toString(),
      occurredAt: m['occurredAt'] as String?,
      read: m['read'] as bool? ?? false,
      distance: (m['distance'] as num?)?.toDouble(),
      direction: m['direction'] as String?,
      resolvedType: m['resolvedType'] as String?,
      resolvedAt: m['resolvedAt'] as String?,
      deviceCode: m['deviceCode'] as String?,
      phase: m['phase'] as String?,
      alertConfidence: m['alertConfidence'] as String?,
      qualitySource: m['qualitySource'] as String?,
      signedDistanceM: (m['signedDistanceM'] as num?)?.toDouble(),
      messageKey: m['messageKey'] as String?,
    );
  }

  RanchAlertData copyWith({
    bool? read,
    double? distance,
    String? direction,
    String? resolvedType,
    String? resolvedAt,
  }) {
    return RanchAlertData(
      id: id,
      type: type,
      severity: severity,
      status: status,
      message: message,
      livestockId: livestockId,
      fenceId: fenceId,
      occurredAt: occurredAt,
      read: read ?? this.read,
      distance: distance ?? this.distance,
      direction: direction ?? this.direction,
      resolvedType: resolvedType ?? this.resolvedType,
      resolvedAt: resolvedAt ?? this.resolvedAt,
      deviceCode: deviceCode,
      // Issue #78: a read-state copy must not downgrade a phase row to legacy
      // rendering (incremental review N3).
      phase: phase,
      alertConfidence: alertConfidence,
      qualitySource: qualitySource,
      signedDistanceM: signedDistanceM,
      messageKey: messageKey,
    );
  }
}

// ── Ranch Overview Response ────────────────────────────────

class RanchOverview {
  const RanchOverview({
    required this.overallStats,
    required this.sceneSummary,
    required this.pendingTasks,
    required this.fences,
    required this.livestockMarkers,
    required this.alerts,
    required this.fenceAlertSummary,
    required this.healthAlertSummary,
    required this.fenceZones,
  });

  final RanchOverviewStats overallStats;
  final RanchSceneSummary sceneSummary;
  final List<RanchPendingTask> pendingTasks;
  final List<RanchFenceData> fences;
  final List<RanchLivestockMarker> livestockMarkers;
  final List<RanchAlertData> alerts;
  final Map<String, int> fenceAlertSummary;
  final Map<String, int> healthAlertSummary;
  final List<FenceZoneData> fenceZones;

  factory RanchOverview.fromJson(Map<String, dynamic> m) {
    return RanchOverview(
      overallStats: RanchOverviewStats.fromJson(
          m['overallStats'] != null ? Map<String, dynamic>.from(m['overallStats']) : <String, dynamic>{}),
      sceneSummary: RanchSceneSummary.fromJson(m['sceneSummary'] != null ? Map<String, dynamic>.from(m['sceneSummary'] as Map) : null),
      pendingTasks: (m['pendingTasks'] as List?)
              ?.whereType<Map<String, dynamic>>()
              .map(RanchPendingTask.fromJson)
              .toList() ??
          [],
      fences: (m['fences'] as List?)
              ?.whereType<Map<String, dynamic>>()
              .map(RanchFenceData.fromJson)
              .toList() ??
          [],
      livestockMarkers: (m['livestockMarkers'] as List?)
              ?.whereType<Map<String, dynamic>>()
              .map(RanchLivestockMarker.fromJson)
              .toList() ??
          [],
      alerts: (m['alerts'] as List?)
              ?.whereType<Map<String, dynamic>>()
              .map(RanchAlertData.fromJson)
              .toList() ??
          [],
      fenceAlertSummary: _parseIntMap(m['fenceAlertSummary']),
      healthAlertSummary: _parseIntMap(m['healthAlertSummary']),
      fenceZones: (m['fenceZones'] as List?)
              ?.whereType<Map<String, dynamic>>()
              .map(FenceZoneData.fromJson)
              .toList() ??
          [],
    );
  }

  RanchOverview copyWith({
    RanchOverviewStats? overallStats,
    RanchSceneSummary? sceneSummary,
    List<RanchPendingTask>? pendingTasks,
    List<RanchFenceData>? fences,
    List<RanchLivestockMarker>? livestockMarkers,
    List<RanchAlertData>? alerts,
    Map<String, int>? fenceAlertSummary,
    Map<String, int>? healthAlertSummary,
    List<FenceZoneData>? fenceZones,
  }) {
    return RanchOverview(
      overallStats: overallStats ?? this.overallStats,
      sceneSummary: sceneSummary ?? this.sceneSummary,
      pendingTasks: pendingTasks ?? this.pendingTasks,
      fences: fences ?? this.fences,
      livestockMarkers: livestockMarkers ?? this.livestockMarkers,
      alerts: alerts ?? this.alerts,
      fenceAlertSummary: fenceAlertSummary ?? this.fenceAlertSummary,
      healthAlertSummary: healthAlertSummary ?? this.healthAlertSummary,
      fenceZones: fenceZones ?? this.fenceZones,
    );
  }

  static Map<String, int> _parseIntMap(dynamic m) {
    if (m is Map<String, dynamic>) {
      return m.map((k, v) => MapEntry(k, v is int ? v : (v as num).toInt()));
    }
    return {};
  }
}

// ── Helpers ────────────────────────────────────────────────

int _parseColor(String color) {
  if (color.startsWith('#')) {
    final hex = color.replaceFirst('#', '');
    if (hex.length == 8) return int.parse('0x$hex');
    if (hex.length == 6) return int.parse('0xFF$hex');
  }
  if (color.startsWith('0x') || color.startsWith('0X')) {
    return int.parse(color);
  }
  return 0xFF4C9A5F;
}
