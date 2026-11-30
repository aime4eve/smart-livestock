// HTTP implementation of the fence-validation endpoints (spec §5.2 #1–#17).
import '../../../core/api/api_client.dart';
import '../../fence/data/fence_api_repository.dart';
import '../../fence/domain/fence_item.dart';
import '../domain/fence_validation_models.dart';
import '../domain/fence_validation_repository.dart';

class FenceValidationApiRepository implements FenceValidationRepository {
  const FenceValidationApiRepository();

  static const String _base = '/fence-validation';

  @override
  Future<ValidationSessionPage> listSessions({
    int page = 1,
    int pageSize = 20,
  }) async {
    final data = await ApiClient.instance.farmGet(
      '$_base/sessions?page=$page&pageSize=$pageSize',
    );
    return ValidationSessionPage.fromJson(data);
  }

  @override
  Future<ValidationSession?> active() async {
    final data = await ApiClient.instance.farmGet('$_base/active');
    // ApiResponse uses @JsonInclude(NON_NULL): "no active session" arrives as
    // 200 with the data field omitted, which ApiClient unwraps to an empty map.
    final raw = data['session'] is Map<String, dynamic>
        ? data['session'] as Map<String, dynamic>
        : data;
    if (raw.isEmpty || raw['id'] == null && raw['sessionId'] == null) {
      return null;
    }
    return ValidationSession.fromJson(raw);
  }

  @override
  Future<ValidationSession> createSession({
    required int siteFenceId,
    required List<int> participantLivestockIds,
    required ValidationParams params,
  }) async {
    final data = await ApiClient.instance.farmPost(
      '$_base/sessions',
      body: {
        'siteFenceId': siteFenceId,
        'siteSource': 'EXISTING',
        'participantLivestockIds': participantLivestockIds,
        'params': params.toJson(),
      },
    );
    return ValidationSession.fromJson(data);
  }

  @override
  Future<ValidationSession> patchSession({
    required int sessionId,
    int? siteFenceId,
    List<int>? participantLivestockIds,
    ValidationParams? params,
  }) async {
    final data = await ApiClient.instance.farmPatch(
      '$_base/sessions/$sessionId',
      body: {
        if (siteFenceId != null) 'siteFenceId': siteFenceId,
        if (participantLivestockIds != null)
          'participantLivestockIds': participantLivestockIds,
        if (params != null) 'params': params.toJson(),
      },
    );
    return ValidationSession.fromJson(data);
  }

  @override
  Future<ReadinessCheck> readinessCheck(int sessionId) async {
    final data = await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/readiness-check',
    );
    return ReadinessCheck.fromJson(data);
  }

  @override
  Future<ValidationSession> startSession(int sessionId) async {
    final data = await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/start',
    );
    return ValidationSession.fromJson(data);
  }

  @override
  Future<ValidationSession> sessionDetail(int sessionId) async {
    final data = await ApiClient.instance.farmGet(
      '$_base/sessions/$sessionId',
    );
    return ValidationSession.fromJson(data);
  }

  @override
  Future<ValidationEvent> registerEvent({
    required int sessionId,
    required String kind,
    required int livestockId,
    DateTime? occurredAt,
    String? note,
  }) async {
    final data = await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/events',
      body: {
        'kind': kind,
        'livestockId': livestockId,
        if (occurredAt != null)
          'occurredAt': occurredAt.toUtc().toIso8601String(),
        if (note != null && note.isNotEmpty) 'note': note,
      },
    );
    return ValidationEvent.fromJson(data);
  }

  @override
  Future<void> voidEvent({
    required int sessionId,
    required int eventId,
    String? reason,
  }) async {
    await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/events/$eventId/void',
      body: {if (reason != null && reason.isNotEmpty) 'reason': reason},
    );
  }

  @override
  Future<void> l3Review({
    required int sessionId,
    required int eventId,
    required String l3Verdict,
    String? l3Note,
  }) async {
    await ApiClient.instance.farmPatch(
      '$_base/sessions/$sessionId/events/$eventId/l3',
      body: {
        'l3Verdict': l3Verdict,
        if (l3Note != null && l3Note.isNotEmpty) 'l3Note': l3Note,
      },
    );
  }

  @override
  Future<void> alertReview({
    required int sessionId,
    required int alertId,
    required String verdict,
    String? note,
  }) async {
    await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/alert-reviews',
      body: {
        'alertId': alertId,
        'verdict': verdict,
        if (note != null && note.isNotEmpty) 'note': note,
      },
    );
  }

  @override
  Future<ValidationSession> enterNatural(int sessionId) async {
    final data = await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/enter-natural',
    );
    return ValidationSession.fromJson(data);
  }

  @override
  Future<ValidationSession> completeSession(int sessionId) async {
    final data = await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/complete',
    );
    return ValidationSession.fromJson(data);
  }

  @override
  Future<String> reportCsv(int sessionId) async {
    final farmId = ApiClient.instance.activeFarmId;
    if (farmId == null) throw StateError('No active farm');
    return ApiClient.instance.downloadFile(
      '/farms/$farmId$_base/sessions/$sessionId/report.csv',
      fileName: 'fence-validation-$sessionId.csv',
    );
  }

  @override
  Future<ValidationCompareResult> compare({
    required int a,
    required int b,
  }) async {
    final data = await ApiClient.instance.farmGet(
      '$_base/sessions/compare?a=$a&b=$b',
    );
    return ValidationCompareResult.fromJson(data);
  }

  @override
  Future<List<ValidationAlertCandidate>> sessionAlerts(int sessionId) async {
    final data = await ApiClient.instance.farmGet(
      '$_base/sessions/$sessionId/alerts',
    );
    // A bare JSON array is unwrapped by ApiClient into {"value": [...]}; the
    // paginated endpoints use {"items": [...]}. Accept both.
    final raw = (data['value'] ?? data['items']) as List? ?? const [];
    return raw
        .whereType<Map>()
        .map((item) => ValidationAlertCandidate.fromJson(
              Map<String, dynamic>.from(item),
            ))
        .toList();
  }

  @override
  Future<void> abortSession(int sessionId) async {
    await ApiClient.instance.farmPost(
      '$_base/sessions/$sessionId/abort',
      body: const {'reason': 'ABANDONED'},
    );
  }

  @override
  Future<ValidationReport> report(int sessionId) async {
    final data = await ApiClient.instance.farmGet(
      '$_base/sessions/$sessionId/report',
    );
    return ValidationReport.fromJson(data);
  }

  @override
  Future<List<FenceItem>> listFences() => const FenceApiRepository().loadAll();

  @override
  Future<List<LivestockOption>> listLivestock() async {
    final data = await ApiClient.instance.farmGet('/livestock?pageSize=200');
    final rawItems = data['items'] ?? data['value'];
    if (rawItems is! List) return const [];
    return rawItems
        .whereType<Map<String, dynamic>>()
        .map(LivestockOption.fromJson)
        .where((option) => option.id > 0)
        .toList(growable: false);
  }
}
