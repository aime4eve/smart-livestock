import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';

class LivestockApiRepository implements LivestockRepository {
  const LivestockApiRepository();

  @override
  Future<LivestockListData> loadAll({
    int page = 1,
    int pageSize = 20,
    String? status,
    String? keyword,
  }) async {
    var path = '/livestock?page=$page&pageSize=$pageSize';
    if (status != null) path += '&status=$status';
    if (keyword != null && keyword.isNotEmpty) {
      path += '&keyword=${Uri.encodeQueryComponent(keyword)}';
    }
    final data = await ApiClient.instance.farmGet(path);
    final itemsRaw = data['items'];
    final items = itemsRaw is List
        ? itemsRaw
            .whereType<Map<String, dynamic>>()
            .map(_livestockSummaryFromMap)
            .toList()
        : <LivestockSummary>[];
    return LivestockListData(
      items: items,
      total: data['total'] as int? ?? items.length,
      page: data['page'] as int? ?? page,
      pageSize: data['pageSize'] as int? ?? pageSize,
    );
  }

  @override
  Future<LivestockDetail> loadDetail(String id) async {
    final data = await ApiClient.instance.farmGet('/livestock/$id');
    return _livestockDetailFromMap(data);
  }

  @override
  Future<LivestockDetail> create(Map<String, dynamic> body) async {
    final data =
        await ApiClient.instance.farmPost('/livestock', body: body);
    return _livestockDetailFromMap(data);
  }

  @override
  Future<LivestockDetail> update(String id, Map<String, dynamic> body) async {
    final data =
        await ApiClient.instance.farmPut('/livestock/$id', body: body);
    return _livestockDetailFromMap(data);
  }

  @override
  Future<void> delete(String id) async {
    await ApiClient.instance.farmDelete('/livestock/$id');
  }

  @override
  Future<void> assignSite(List<int> livestockIds, int siteId) async {
    // Explicit null is kept out: assignment always carries a siteId.
    await ApiClient.instance.farmPut(
      '/livestock/site',
      body: {'siteId': siteId, 'livestockIds': livestockIds},
    );
  }

  @override
  Future<void> unassignSite(List<int> livestockIds) async {
    // jsonEncode keeps an explicit "siteId": null — the backend treats a
    // null siteId as "remove from current site" (issue #131).
    await ApiClient.instance.farmPut(
      '/livestock/site',
      body: {'siteId': null, 'livestockIds': livestockIds},
    );
  }

  static LivestockSummary _livestockSummaryFromMap(Map<String, dynamic> m) {
    final rawId = m['id'];
    final id = rawId is int ? rawId.toString() : (rawId as String? ?? '');
    final healthStr =
        (m['healthStatus'] as String?)?.toUpperCase() ?? 'HEALTHY';
    final health = healthStr == 'WARNING'
        ? LivestockHealth.watch
        : healthStr == 'CRITICAL'
            ? LivestockHealth.abnormal
            : LivestockHealth.healthy;
    final rawBirth = m['birthDate'] as String?;
    final devicesRaw = m['devices'];
    final deviceCodes = devicesRaw is List
        ? devicesRaw
            .whereType<Map<String, dynamic>>()
            .map((d) => (d['deviceCode'] ?? d['devEui'] ?? '') as String)
            .where((s) => s.isNotEmpty)
            .toList()
        : <String>[];
    return LivestockSummary(
     id: id,
    livestockCode: m['livestockCode'] as String? ?? m['earTag'] as String? ?? '',
     breed: Breed.fromString(m['breed'] as String?),
      health: health,
      fenceId: (m['fenceId'] ?? '').toString(),
      lat: (m['lastLatitude'] as num?)?.toDouble(),
      lng: (m['lastLongitude'] as num?)?.toDouble(),
      gender: m['gender'] as String?,
      birthDate: rawBirth != null ? DateTime.tryParse(rawBirth) : null,
      weight: (m['weight'] as num?)?.toDouble(),
      deviceCodes: deviceCodes,
      siteId: _parseInt(m['siteId']),
      siteName: m['siteName'] as String?,
    );
  }

  static LivestockDetail _livestockDetailFromMap(Map<String, dynamic> m) {
    final rawId = m['id'];
    final id = rawId is int ? rawId.toString() : (rawId as String? ?? '');
    final healthStr =
        (m['healthStatus'] as String?)?.toUpperCase() ?? 'HEALTHY';
    final health = healthStr == 'WARNING'
        ? LivestockHealth.watch
        : healthStr == 'CRITICAL'
            ? LivestockHealth.abnormal
            : LivestockHealth.healthy;
    return LivestockDetail(
      livestockCode: m['livestockCode'] as String? ?? '',
      livestockId: id,
      breed: Breed.fromString(m['breed'] as String?),
      ageMonths: _parseInt(m['ageMonths']) ?? 24,
      weightKg: _parseDouble(m['weightKg'] ?? m['weight']) ?? 0.0,
      health: health,
      fenceId: (m['fenceId'] ?? '').toString(),
      devices: _parseDevices(m['devices']),
      bodyTemp: _parseDouble(m['bodyTemp']) ?? 38.5,
      activityLevel: (m['activityLevel'] ?? '正常').toString(),
      ruminationFreq: (m['ruminationFreq'] ?? '--').toString(),
      lastLocation: '${m['lastLatitude'] ?? '--'}, ${m['lastLongitude'] ?? '--'}',
      markedSource: _parseMarkedSource(m['markedSource']),
      // Presentation-timezone chain (user override → farm → platform), not
      // the host timezone — see core/utils/app_time.dart (issue #30).
      lastPositionAt: parseApiTime(m['lastPositionAt'] as String?),
      gender: m['gender'] as String?,
      birthDate: m['birthDate'] != null
          ? DateTime.tryParse(m['birthDate'] as String)
          : null,
      siteId: _parseInt(m['siteId']),
      siteName: m['siteName'] as String?,
    );
  }

  /// Nullable epidemic mark state appended by the backend detail endpoint
  /// (plan Task 6). Malformed payloads fall back to "not marked".
  static MarkedSourceInfo? _parseMarkedSource(dynamic raw) {
    if (raw is! Map<String, dynamic>) return null;
    final diseaseType = raw['diseaseType'] as String?;
    final markedAt = DateTime.tryParse(raw['markedAt'] as String? ?? '');
    if (diseaseType == null || diseaseType.isEmpty || markedAt == null) {
      return null;
    }
    final contactCount = _parseInt(raw['contactCount']) ?? 0;
    return MarkedSourceInfo(
      diseaseType: diseaseType,
      markedAt: markedAt,
      contactCount: contactCount,
    );
  }

  static int? _parseInt(dynamic v) =>
      v is int ? v : v is String ? int.tryParse(v) : null;

  static double? _parseDouble(dynamic v) =>
      v is double ? v : v is num ? v.toDouble() : null;

  static List<DeviceItem> _parseDevices(dynamic raw) {
    if (raw is! List) return const [];
    return raw
        .whereType<Map<String, dynamic>>()
        .map((d) {
          final typeStr = (d['deviceType'] as String?)?.toUpperCase() ?? '';
          final type = switch (typeStr) {
            'TRACKER' || 'GPS' => DeviceType.gps,
            'CAPSULE' || 'RUMEN_CAPSULE' => DeviceType.rumenCapsule,
            'EAR_TAG' || 'EARTAG' => DeviceType.earTag,
            _ => DeviceType.gps,
          };
          return DeviceItem(
            id: (d['deviceId'] ?? d['id'] ?? '').toString(),
            name: (d['deviceCode'] ?? d['devEui'] ?? '') as String,
            type: type,
            status: DeviceStatus.online,
            boundLivestockCode: '',
            devEui: d['devEui'] as String?,
          );
        })
        .toList();
  }

  // Test-only accessors for private parsing methods
  static LivestockSummary livestockSummaryFromMapForTest(Map<String, dynamic> m) =>
      _livestockSummaryFromMap(m);
  static LivestockDetail livestockDetailFromMapForTest(Map<String, dynamic> m) =>
      _livestockDetailFromMap(m);
}
