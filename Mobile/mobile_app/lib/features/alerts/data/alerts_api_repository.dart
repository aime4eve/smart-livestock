import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alerts_repository.dart';

class AlertsApiRepository implements AlertsRepository {
  const AlertsApiRepository();

  @override
  Future<AlertsListData> loadAlerts({
    int page = 1,
    int pageSize = 20,
    String? status,
    String? severity,
    Set<String>? types,
    String? fenceId,
    bool unreadOnly = false,
  }) async {
    var path = '/alerts?page=$page&pageSize=$pageSize';
    if (status != null) path += '&status=$status';
    if (severity != null) path += '&severity=$severity';
    if (types != null && types.isNotEmpty) path += '&types=${types.join(',')}';
    if (fenceId != null) path += '&fenceId=$fenceId';
    if (unreadOnly) path += '&unreadOnly=true';
    final data = await ApiClient.instance.farmGet(path);
    final itemsRaw = data['items'];
    final items = itemsRaw is List
        ? itemsRaw
            .whereType<Map<String, dynamic>>()
            .map(_alertItemFromMap)
            .toList()
        : <AlertItem>[];
    return AlertsListData(
      items: items,
      total: data['total'] as int? ?? items.length,
      page: data['page'] as int? ?? page,
      pageSize: data['pageSize'] as int? ?? pageSize,
    );
  }

  @override
  Future<RanchAlertSummary> loadSummary({Set<String>? types}) async {
    var path = '/alerts/summary';
    if (types != null && types.isNotEmpty) {
      path += '?types=${types.join(',')}';
    }
    final data = await ApiClient.instance.farmGet(path);
    return RanchAlertSummary.fromJson(data);
  }

  @override
  Future<AlertDetail> loadDetail(String alertId) async {
    final data = await ApiClient.instance.farmGet('/alerts/$alertId');
    return _alertDetailFromMap(data);
  }

  @override
  Future<void> markRead(String alertId) async {
    await ApiClient.instance.farmPost('/alerts/$alertId/read');
  }

  @override
  Future<void> dismiss(String alertId) async {
    await ApiClient.instance.farmPost('/alerts/$alertId/dismiss');
  }

  @override
  Future<void> submitFeedback(String alertId, String verdict) async {
    await ApiClient.instance.farmPost(
      '/alerts/$alertId/feedback',
      body: {'verdict': verdict},
    );
  }

  @override
  Future<void> batchRead(List<String> alertIds) async {
    await ApiClient.instance
       .farmPost('/alerts/batch-read', body: {'alertIds': alertIds});
  }

  @override
  Future<void> batchDismiss(List<String> alertIds) async {
    await ApiClient.instance
        .farmPost('/alerts/batch-dismiss', body: {'alertIds': alertIds});
  }

  @override
  Future<AlertFeedbackResult> submitEstrusFeedback(
    String farmId,
    String alertId, {
    required bool confirmed,
  }) async {
    // Single-object endpoint: farmPost already unwraps the `data` envelope
    // (_handleResponse returns the `data` map verbatim), so the result parses
    // directly — the List-endpoint `value` wrapper does not apply here.
    final data = await ApiClient.instance.farmPost(
      '/alerts/$alertId/estrus-feedback',
      body: {'confirmed': confirmed},
      farmId: farmId,
    );
    return AlertFeedbackResult.fromJson(data);
  }

  static AlertItem _alertItemFromMap(Map<String, dynamic> m) {
    final rawId = m['id'];
    final id = rawId is int ? rawId.toString() : (rawId as String? ?? '');
    final message = m['message'] as String? ?? '';
    final severity = (m['severity'] as String? ?? 'WARNING').toUpperCase();
    final priority = switch (severity) {
      'CRITICAL' => 'P0',
      'WARNING' => 'P1',
      _ => 'P2',
    };
    final readVal = m['read'];
    final isRead = readVal is bool ? readVal : false;
    final type = m['type'] as String? ?? 'unknown';
    final stageStr = (m['status'] as String? ?? 'ACTIVE').toLowerCase();
    final stage = switch (stageStr) {
      'active' => AlertStage.active,
      'dismissed' => AlertStage.dismissed,
      'auto_resolved' => AlertStage.autoResolved,
      // NEEDS_ON_SITE is a current-alert state (plan T10): the legacy
      // list/detail UI has no dedicated stage, so it renders as active
      // ("in handling") instead of falling into the default branch blind.
      'needs_on_site' => AlertStage.active,
      // Legacy compatibility
      'pending' => AlertStage.active,
      'acknowledged' => AlertStage.active,
      'handled' => AlertStage.dismissed,
      'archived' => AlertStage.autoResolved,
      _ => AlertStage.active,
    };
    final rawLivestockId = m['livestockId'];
    final livestockId = rawLivestockId is int
        ? rawLivestockId.toString()
        : (rawLivestockId as String?);
    return AlertItem(
      id: id,
      title: message,
      subtitle: '',
      priority: priority,
      type: type,
      // Wire format consumed by alert widgets — NOT the Dart enum name
      // (`autoResolved` camelCase leaked into badges as raw English text).
      stage: switch (stage) {
        AlertStage.active => 'active',
        AlertStage.dismissed => 'dismissed',
        AlertStage.autoResolved => 'auto_resolved',
      },
      livestockCode: livestockId ?? '-',
      livestockId: livestockId,
      source: (m['source'] as String?) ?? 'RULE',
      severity: severity,
      read: isRead,
      occurredAt: _extractTimestamp(m, 'occurredAt', 'resolvedAt'),
      resolvedAt: m['resolvedAt'] as String?,
     fenceName: m['fenceName'] as String?,
     resolvedType: m['resolvedType'] as String?,
      fenceId: m['fenceId']?.toString(),
      deviceCode: m['deviceCode'] as String?,
      deviceId: m['deviceId']?.toString(),
      phase: m['phase'] as String?,
      alertConfidence: m['alertConfidence'] as String?,
      qualitySource: m['qualitySource'] as String?,
      signedDistanceM: (m['signedDistanceM'] as num?)?.toDouble(),
      messageKey: m['messageKey'] as String?,
   );
 }

 static AlertDetail _alertDetailFromMap(Map<String, dynamic> m) {
   final item = _alertItemFromMap(m);
   final rawFenceId = m['fenceId'];
    final fenceId = rawFenceId is int
        ? rawFenceId.toString()
        : (rawFenceId as String?);
    return AlertDetail(
      id: item.id,
      title: item.title,
      subtitle: item.subtitle,
      priority: item.priority,
      type: item.type,
      stage: item.stage,
      livestockCode: item.livestockCode,
      livestockId: item.livestockId,
      occurredAt: item.occurredAt,
      resolvedAt: item.resolvedAt,
      description: m['message'] as String?,
      severity: item.severity,
      source: item.source,
      fenceName: item.fenceName,
      resolvedType: item.resolvedType,
      read: item.read,
      fenceId: fenceId,
      deviceCode: item.deviceCode,
      deviceId: item.deviceId,
      phase: item.phase,
      alertConfidence: item.alertConfidence,
      qualitySource: item.qualitySource,
      signedDistanceM: item.signedDistanceM,
      messageKey: item.messageKey,
    );
  }

  /// Tries multiple possible timestamp field names from the DTO.
  static String? _extractTimestamp(
      Map<String, dynamic> m, String primary, String fallback) {
    final v = m[primary];
    if (v is String && v.isNotEmpty) return v;
    if (v is num) {
      // Defensive: a numeric Instant serialization would silently null the
      // detail sheet's 发生时间. <1e11 is seconds-since-epoch, else millis.
      final millis = v.toInt() < 100000000000 ? v.toInt() * 1000 : v.toInt();
      return DateTime.fromMillisecondsSinceEpoch(millis, isUtc: true)
          .toIso8601String();
    }
    final f = m[fallback];
    if (f is String && f.isNotEmpty) return f;
    if (f is num) {
      final millis = f.toInt() < 100000000000 ? f.toInt() * 1000 : f.toInt();
      return DateTime.fromMillisecondsSinceEpoch(millis, isUtc: true)
          .toIso8601String();
    }
    return null;
  }

  // Test-only accessors for private parsing methods
  static AlertItem alertItemFromMapForTest(Map<String, dynamic> m) =>
      _alertItemFromMap(m);
  static AlertDetail alertDetailFromMapForTest(Map<String, dynamic> m) =>
      _alertDetailFromMap(m);
}
