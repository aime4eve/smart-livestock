// HTTP implementation of the fence-validation endpoints (spec §5.2 #1–#16).
// Only the subset needed by the T5 entry/list/wizard is exposed here; the
// event/review/export endpoints belong to later tasks.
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
