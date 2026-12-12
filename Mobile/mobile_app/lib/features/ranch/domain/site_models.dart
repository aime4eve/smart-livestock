import 'package:latlong2/latlong.dart';

/// P4 site (围栏预警区域) projections shared by S1/S2/S4.
class SiteSummary {
  const SiteSummary({
    required this.id,
    required this.name,
    required this.active,
    this.boundaryAreaHectares,
    this.zoneCount = 0,
    this.participatingZoneCount = 0,
    this.livestockCount = 0,
    this.activeAlertCount = 0,
    this.hasAdjacency = false,
  });

  factory SiteSummary.fromJson(Map<String, dynamic> raw) {
    return SiteSummary(
      id: _id(raw['id']),
      name: raw['name'] as String? ?? '',
      active: (raw['status'] as String? ?? 'ACTIVE').toUpperCase() == 'ACTIVE',
      boundaryAreaHectares: (raw['boundaryAreaHectares'] as num?)?.toDouble(),
      zoneCount: (raw['zoneCount'] as num?)?.toInt() ?? 0,
      participatingZoneCount:
          (raw['participatingZoneCount'] as num?)?.toInt() ?? 0,
      livestockCount: (raw['livestockCount'] as num?)?.toInt() ?? 0,
      activeAlertCount: (raw['activeAlertCount'] as num?)?.toInt() ?? 0,
      hasAdjacency: raw['hasAdjacency'] as bool? ?? false,
    );
  }

  final String id;
  final String name;
  final bool active;
  final double? boundaryAreaHectares;
  final int zoneCount;
  final int participatingZoneCount;
  final int livestockCount;
  final int activeAlertCount;
  final bool hasAdjacency;
}

class SiteGeometry {
  const SiteGeometry({
    required this.fenceId,
    required this.name,
    required this.points,
    this.mode = 'OFF',
    this.areaHectares = 0,
    this.source,
    this.alertOnExit = false,
    this.active = false,
    this.version = 1,
  });

  factory SiteGeometry.fromJson(Map<String, dynamic> raw) {
    final mode = (raw['mode'] as String? ?? '').toUpperCase();
    final active = raw['active'] as bool? ?? false;
    final alertOnExit = raw['alertOnExit'] as bool? ?? false;
    final metadata = raw['generationMetadata'];
    final source = metadata is Map<String, dynamic>
        ? metadata['source'] as String?
        : null;
    return SiteGeometry(
      fenceId: _id(raw['id']),
      name: raw['name'] as String? ?? '',
      points: _points(raw),
      mode: mode.isNotEmpty
          ? mode
          : !active
              ? 'OFF'
              : alertOnExit
                  ? 'ALERTS'
                  : 'STATUS_ONLY',
      areaHectares: (raw['areaHectares'] as num?)?.toDouble() ?? 0,
      source: source,
      alertOnExit: alertOnExit,
      active: active,
      version: (raw['version'] as num?)?.toInt() ?? 1,
    );
  }

  final String fenceId;
  final String name;
  final List<LatLng> points;
  final String mode;
  final double areaHectares;
  final String? source;
  final bool alertOnExit;
  final bool active;
  final int version;

  bool get participatesInAlerts => active && mode == 'ALERTS';
}

class SiteQuota {
  const SiteQuota({required this.used, this.limit});

  factory SiteQuota.fromJson(Map<String, dynamic> raw) {
    return SiteQuota(
      used: (raw['used'] as num?)?.toInt() ?? 0,
      limit: (raw['limit'] as num?)?.toInt(),
    );
  }

  final int used;
  final int? limit;
}

class DeviceQuality {
  const DeviceQuality({
    required this.deviceId,
    required this.livestockId,
    required this.livestockCode,
    this.eP95M,
    this.confidence = 'UNCALIBRATED',
    this.source = 'DEFAULT',
    this.lowConfidence = true,
  });

  factory DeviceQuality.fromJson(Map<String, dynamic> raw) {
    return DeviceQuality(
      deviceId: _id(raw['deviceId']),
      livestockId: _id(raw['livestockId']),
      livestockCode: raw['livestockCode'] as String? ?? '',
      eP95M: (raw['eP95M'] as num?)?.toDouble(),
      confidence: raw['confidence'] as String? ?? 'UNCALIBRATED',
      source: raw['source'] as String? ?? 'DEFAULT',
      lowConfidence: raw['lowConfidence'] as bool? ?? true,
    );
  }

  final String deviceId;
  final String livestockId;
  final String livestockCode;
  final double? eP95M;
  final String confidence;
  final String source;
  final bool lowConfidence;
}

class SiteDetail {
  const SiteDetail({
    required this.id,
    required this.name,
    required this.active,
    required this.zones,
    this.boundary,
    this.livestockCount = 0,
    this.deviceQuality = const [],
    this.boundaryOverlapPercent,
    this.boundaryOverlapSite,
  });

  factory SiteDetail.fromJson(Map<String, dynamic> raw) {
    final boundaryRaw = raw['boundary'];
    final zonesRaw = raw['zones'];
    return SiteDetail(
      id: _id(raw['id']),
      name: raw['name'] as String? ?? '',
      active: (raw['status'] as String? ?? 'ACTIVE').toUpperCase() == 'ACTIVE',
      boundary: boundaryRaw is Map<String, dynamic>
          ? SiteGeometry.fromJson(boundaryRaw)
          : null,
      zones: zonesRaw is List
          ? zonesRaw
              .whereType<Map<String, dynamic>>()
              .map(SiteGeometry.fromJson)
              .toList()
          : const [],
      livestockCount: (raw['livestockCount'] as num?)?.toInt() ?? 0,
      deviceQuality: raw['deviceQuality'] is List
          ? (raw['deviceQuality'] as List)
              .whereType<Map<String, dynamic>>()
              .map(DeviceQuality.fromJson)
              .toList()
          : const [],
      boundaryOverlapPercent:
          (raw['boundaryOverlapPercent'] as num?)?.toDouble(),
      boundaryOverlapSite: raw['boundaryOverlapSite'] as String?,
    );
  }

  final String id;
  final String name;
  final bool active;
  final SiteGeometry? boundary;
  final List<SiteGeometry> zones;
  final int livestockCount;
  final List<DeviceQuality> deviceQuality;
  final double? boundaryOverlapPercent;
  final String? boundaryOverlapSite;

  int get participatingZoneCount =>
      zones.where((zone) => zone.participatesInAlerts).length;
}

String _id(Object? value) {
  if (value is int) return value.toString();
  if (value is num) return value.toInt().toString();
  return value as String? ?? '';
}

List<LatLng> _points(Map<String, dynamic> raw) {
  final vertices = raw['vertices'];
  if (vertices is! List) return const [];
  return [
    for (final vertex in vertices)
      if (vertex is Map)
        LatLng(
          ((vertex['lat'] ?? vertex['latitude']) as num?)?.toDouble() ?? 0,
          ((vertex['lng'] ?? vertex['longitude']) as num?)?.toDouble() ?? 0,
        ),
  ];
}
