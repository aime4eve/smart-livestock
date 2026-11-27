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
  });

  ValidationSession? activeSession;
  final List<ValidationSession> sessions;
  final List<FenceItem> fences;
  final List<LivestockOption> livestock;
  final ValidationReport? reportValue;
  final ReadinessCheck? readiness;

  int createCalls = 0;
  int patchCalls = 0;
  int readinessCalls = 0;
  int startCalls = 0;
  int abortCalls = 0;
  int? abortedSessionId;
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
