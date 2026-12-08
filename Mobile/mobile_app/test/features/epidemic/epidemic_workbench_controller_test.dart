import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/health_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/epidemic/domain/epidemic_repository.dart';
import 'package:hkt_livestock_agentic/features/epidemic/presentation/epidemic_controller.dart';

/// GitLab #94: registering a disposition re-derives the item server-side from
/// the workbench view; if the request does not carry the window the user is
/// looking at, an on-screen item is rejected as "not found". The controller
/// must forward its active window.
class _RecordingEpidemicRepository implements EpidemicRepository {
  int? lastWindowHours;
  int? lastMaxDepth;
  String? lastLivestockId;
  String? lastSourceLivestockId;
  String? lastActionCode;

  @override
  Future<EpidemicWorkbenchData> fetchWorkbench({
    String? sourceLivestockId,
    required int windowHours,
    int maxDepth = 2,
  }) async {
    return EpidemicWorkbenchData.fromJson({
      'context': {
        'source': {
          'livestockId': '1',
          'livestockCode': 'HKT14',
          'status': 'MARKED',
        },
        'windowHours': windowHours,
      },
      'tiers': const [],
      'livestock': const [],
      'events': const [],
      'network': const {},
    });
  }

  @override
  Future<DispositionRegistration> createDisposition({
    required String livestockId,
    required String sourceLivestockId,
    required String actionCode,
    int? eventId,
    int? windowHours,
    int? maxDepth,
  }) async {
    lastLivestockId = livestockId;
    lastSourceLivestockId = sourceLivestockId;
    lastActionCode = actionCode;
    lastWindowHours = windowHours;
    lastMaxDepth = maxDepth;
    return const DispositionRegistration(created: true, id: 7);
  }

  @override
  Future<EpidemicData> fetchEpidemicOverview() async => throw UnimplementedError();

  @override
  Future<ContactNetworkResponse> fetchContactNetwork(String livestockId) async =>
      throw UnimplementedError();

  @override
  Future<void> completeDisposition(int dispositionId) async {}

  @override
  Future<void> cancelDisposition(int dispositionId, {String? reason}) async {}

  @override
  Future<MarkDiseasedResult> markDiseased(
    String livestockId,
    String diseaseType, {
    int? windowHours,
  }) async =>
      throw UnimplementedError();

  @override
  Future<void> unmarkDiseased(String livestockId) async {}
}

EpidemicLivestockItem _item() => const EpidemicLivestockItem(
      livestockId: '4',
      livestockCode: 'SL-2024-004',
      dispositionTier: 'TRACKING',
      rank: 2,
      recommendedAction: 'CONTINUE_TRACING',
      actionStatus: 'NONE',
      directSourceContact: false,
      shortestDepth: 2,
      directContactCount: 0,
      maxRiskScore: 12,
      maxRiskLevel: 'LOW',
      health: EpidemicHealthSignal(
        tempStatus: 'NORMAL',
        hasActiveHealthAlert: false,
      ),
      reasonCodes: ['PATH_EXPOSURE'],
      eventIds: [],
      pathIds: [],
    );

void main() {
  setUp(() => FlutterSecureStorage.setMockInitialValues({}));

  ProviderContainer containerWith(_RecordingEpidemicRepository repo) {
    return ProviderContainer(
      overrides: [
        epidemicRepositoryProvider.overrideWithValue(repo),
        initialSessionProvider.overrideWithValue(
          const AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'token',
            activeFarmId: 'F1',
          ),
        ),
      ],
    );
  }

  test('markDisposition forwards the active window so the item can be '
      'classified against the same view', () async {
    final repo = _RecordingEpidemicRepository();
    final container = containerWith(repo);
    addTearDown(container.dispose);
    final sub = container.listen(epidemicWorkbenchControllerProvider, (_, __) {});
    await container.read(epidemicWorkbenchControllerProvider.future);

    final controller =
        container.read(epidemicWorkbenchControllerProvider.notifier);
    controller.windowHours = 0; // "all time" view, as the tester used
    final registration = await controller.markDisposition(_item());

    expect(repo.lastWindowHours, 0);
    expect(repo.lastLivestockId, '4');
    expect(repo.lastSourceLivestockId, '1');
    expect(repo.lastActionCode, 'CONTINUE_TRACING');
    expect(registration.created, isTrue);
    sub.close();
  });
}
