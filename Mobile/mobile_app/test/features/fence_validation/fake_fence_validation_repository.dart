import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_repository.dart';
import 'package:latlong2/latlong.dart';

/// In-memory repository shared by the fence-validation widget tests.
class FakeFenceValidationRepository implements FenceValidationRepository {
  FakeFenceValidationRepository({
    this.activeSession,
    this.sessions = const [],
    this.fences = const [],
    this.livestock = const [],
    this.reportValue,
    this.readiness,
    this.compareValue,
    this.sessionAlertsValue = const [],
  });

  ValidationSession? activeSession;
  final List<ValidationSession> sessions;
  final List<FenceItem> fences;
  final List<LivestockOption> livestock;
  final ValidationReport? reportValue;
  final ReadinessCheck? readiness;
  final ValidationCompareResult? compareValue;
  final List<ValidationAlertCandidate> sessionAlertsValue;

  int createCalls = 0;
  int patchCalls = 0;
  int readinessCalls = 0;
  int startCalls = 0;
  int abortCalls = 0;
  int? abortedSessionId;
  int eventCalls = 0;
  String? lastEventKind;
  int? lastEventLivestockId;
  int voidCalls = 0;
  int l3Calls = 0;
  String? lastL3Verdict;
  int alertReviewCalls = 0;
  int? lastReviewedAlertId;
  String? lastAlertVerdict;
  int enterNaturalCalls = 0;
  int completeCalls = 0;
  int reportCsvCalls = 0;
  int compareCalls = 0;
  List<int>? lastParticipantIds;
  ValidationParams? lastParams;

  @override
  Future<ValidationSession?> active() async => activeSession;

  @override
  Future<ValidationSessionPage> listSessions({
    int page = 1,
    int pageSize = 20,
  }) async {
    return ValidationSessionPage(
      items: sessions,
      page: page,
      pageSize: pageSize,
      total: sessions.length,
    );
  }

  @override
  Future<ValidationSession> createSession({
    required int siteFenceId,
    required List<int> participantLivestockIds,
    required ValidationParams params,
  }) async {
    createCalls++;
    lastParticipantIds = participantLivestockIds;
    lastParams = params;
    return ValidationSession(
      id: 99,
      siteFenceId: siteFenceId,
      siteFenceName: '测试围栏',
      status: ValidationSessionStatus.draft,
      params: params,
      participantLivestockIds: participantLivestockIds,
    );
  }

  @override
  Future<ValidationSession> patchSession({
    required int sessionId,
    int? siteFenceId,
    List<int>? participantLivestockIds,
    ValidationParams? params,
  }) async {
    patchCalls++;
    lastParticipantIds = participantLivestockIds;
    lastParams = params;
    return ValidationSession(
      id: sessionId,
      siteFenceId: siteFenceId,
      siteFenceName: '测试围栏',
      status: ValidationSessionStatus.draft,
      params: params ?? const ValidationParams(),
      participantLivestockIds: participantLivestockIds ?? const [],
    );
  }

  @override
  Future<ReadinessCheck> readinessCheck(int sessionId) async {
    readinessCalls++;
    return readiness ?? passedReadiness();
  }

  @override
  Future<ValidationSession> startSession(int sessionId) async {
    startCalls++;
    return ValidationSession(
      id: sessionId,
      siteFenceName: '测试围栏',
      status: ValidationSessionStatus.running,
      params: const ValidationParams(),
    );
  }

  @override
  Future<void> abortSession(int sessionId) async {
    abortCalls++;
    abortedSessionId = sessionId;
  }

  @override
  Future<ValidationReport> report(int sessionId) async {
    return reportValue ?? const ValidationReport(metrics: [], events: []);
  }

  @override
  Future<List<FenceItem>> listFences() async => fences;

  @override
  Future<List<LivestockOption>> listLivestock() async => livestock;

  @override
  Future<ValidationSession> sessionDetail(int sessionId) async {
    if (activeSession != null && activeSession!.id == sessionId) {
      return activeSession!;
    }
    return sessions.firstWhere(
      (session) => session.id == sessionId,
      orElse: () => ValidationSession(
        id: sessionId,
        siteFenceName: '测试围栏',
        status: ValidationSessionStatus.running,
        params: const ValidationParams(),
      ),
    );
  }

  @override
  Future<ValidationEvent> registerEvent({
    required int sessionId,
    required String kind,
    required int livestockId,
    DateTime? occurredAt,
    String? note,
  }) async {
    eventCalls++;
    lastEventKind = kind;
    lastEventLivestockId = livestockId;
    return ValidationEvent(
      id: 700 + eventCalls,
      occurredAt: occurredAt ?? DateTime(2026, 11, 25, 14, 2),
      round: 8,
      livestockId: livestockId,
      kind: kind,
      outcome: 'PENDING',
    );
  }

  @override
  Future<void> voidEvent({
    required int sessionId,
    required int eventId,
    String? reason,
  }) async {
    voidCalls++;
  }

  @override
  Future<ValidationEvent> l3Review({
    required int sessionId,
    required int eventId,
    required String l3Verdict,
    String? l3Note,
  }) async {
    l3Calls++;
    lastL3Verdict = l3Verdict;
    return ValidationEvent(
      id: eventId,
      round: 8,
      outcome: 'MISS',
      l3Verdict: l3Verdict,
      note: l3Note,
    );
  }

  @override
  Future<void> alertReview({
    required int sessionId,
    required int alertId,
    required String verdict,
    String? note,
  }) async {
    alertReviewCalls++;
    lastReviewedAlertId = alertId;
    lastAlertVerdict = verdict;
  }

  @override
  Future<ValidationSession> enterNatural(int sessionId) async {
    enterNaturalCalls++;
    return ValidationSession(
      id: sessionId,
      siteFenceName: '测试围栏',
      status: ValidationSessionStatus.natural,
      params: const ValidationParams(),
      naturalStartedAt: DateTime(2026, 11, 25, 12),
    );
  }

  @override
  Future<ValidationSession> completeSession(int sessionId) async {
    completeCalls++;
    return ValidationSession(
      id: sessionId,
      siteFenceName: '测试围栏',
      status: ValidationSessionStatus.completed,
      params: const ValidationParams(),
      conclusion: 'PASS',
    );
  }

  @override
  Future<String> reportCsv(int sessionId) async {
    reportCsvCalls++;
    return '/tmp/fence-validation-$sessionId.csv';
  }

  @override
  Future<ValidationCompareResult> compare({
    required int a,
    required int b,
  }) async {
    compareCalls++;
    return compareValue ??
        ValidationCompareResult(
          sessionIdA: a,
          sessionIdB: b,
          conclusionA: 'FAIL',
          conclusionB: 'FAIL',
          conclusionChanged: false,
          metrics: [
            for (final key in const [
              'detectRate',
              'missRate',
              'falseAlarmRate',
              'falseAlarmsPerDay',
              'p95Latency',
              'recoveryRate',
              'typeAccuracy',
              'duplicateRate',
            ])
              ValidationMetricComparison(key: key, a: 89, b: 92, delta: 3),
          ],
        );
  }

  @override
  Future<List<ValidationAlertCandidate>> sessionAlerts(int sessionId) async =>
      sessionAlertsValue;
}

FenceItem fakeFence({
  String id = '1',
  String name = '东区 3 号栏',
  double areaHectares = 3.2,
  List<LatLng> points = const [],
}) {
  return FenceItem(
    id: id,
    name: name,
    type: FenceType.polygon,
    alarmEnabled: true,
    active: true,
    areaHectares: areaHectares,
    livestockCount: 4,
    colorValue: 0xFF4C9A5F,
    points: points,
    version: 1,
    fenceType: 'sub',
  );
}

ReadinessCheck passedReadiness() => const ReadinessCheck(
  passed: true,
  blocked: false,
  forced: false,
  items: [
    ReadinessItem(
      key: 'GEOMETRY',
      name: '围栏几何',
      passed: true,
      blocking: false,
      value: 'vertices=6, areaHectares=3.2, closed=implicit, simple=true',
    ),
  ],
  blockingKeys: [],
);

ReadinessCheck blockedReadiness() => const ReadinessCheck(
  passed: false,
  blocked: true,
  forced: false,
  items: [
    ReadinessItem(
      key: 'AREA',
      name: '围栏面积',
      passed: false,
      blocking: true,
      value: '1.2 ha (min 2.0)',
      detail: '围栏面积不足 2.0 公顷',
    ),
    ReadinessItem(
      key: 'GPS_ACCURACY',
      name: 'GPS 精度',
      passed: true,
      blocking: false,
      value: 'samples=412, median=6.8m',
    ),
  ],
  blockingKeys: ['AREA'],
);

ReadinessCheck softFailedReadiness() => const ReadinessCheck(
  passed: false,
  blocked: false,
  forced: true,
  items: [
    ReadinessItem(
      key: 'GEOMETRY',
      name: '围栏几何',
      passed: true,
      blocking: true,
      value: 'vertices=6, areaHectares=3.2, closed=implicit, simple=true',
    ),
    ReadinessItem(
      key: 'DEVICE_ONLINE',
      name: '设备在线',
      passed: false,
      blocking: false,
      value: 'online=2/3, offlineLivestock=[11]',
      detail: '1 台设备近 10 分钟无上报',
    ),
    ReadinessItem(
      key: 'GPS_ACCURACY',
      name: 'GPS 精度',
      passed: false,
      blocking: false,
      value: 'samples=12, median=18.4m',
      detail: '样本不足或精度超过 15 m',
    ),
  ],
  blockingKeys: [],
);
