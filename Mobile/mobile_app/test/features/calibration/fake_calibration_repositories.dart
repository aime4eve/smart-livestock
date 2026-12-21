import 'dart:math' as math;

import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';

/// Session DTO fixture with the figures M2 renders (frame count, basis
/// median, keep-in distance, abort reason).
Map<String, dynamic> calibrationSessionJson({
  int id = 101,
  int deviceId = 1,
  double anchorLat = 28.2280,
  double anchorLng = 112.9400,
  double? basisLat,
  double? basisLng,
  String startedAt = '2026-12-19T08:00:00Z',
  String endedAt = '',
  String status = 'IN_PROGRESS',
  int frameCount = 0,
  double? scatterP90M,
  double? anchorDistanceM,
  double? eP90M,
  String? abortReason,
}) =>
    {
      'id': id,
      'deviceId': deviceId,
      'farmId': 7,
      'anchorLat': anchorLat,
      'anchorLng': anchorLng,
      'basisLat': basisLat,
      'basisLng': basisLng,
      'startedAt': startedAt,
      'endedAt': endedAt.isEmpty ? null : endedAt,
      'status': status,
      'frameCount': frameCount,
      'scatterP90M': scatterP90M,
      'anchorDistanceM': anchorDistanceM,
      'eP90M': eP90M,
      'abortReason': abortReason,
      'source': 'SELF_SERVICE',
      'createdBy': 3,
      'createdAt': startedAt,
    };

/// Configurable quality payload per device id for overview tests, plus the
/// session API fixtures for the M2 controller/widget tests.
class FakeCalibrationRepository implements CalibrationRepository {
  FakeCalibrationRepository({
    this.qualityByDevice = const {},
    Set<String>? failFor,
    this.createdSession,
    this.createError,
    List<Map<String, dynamic>>? sessionDetailQueue,
    this.failLoadSessionAfter,
    this.abandonedSession,
    this.abandonError,
  })  : failFor = failFor ?? <String>{},
        sessionDetailQueue = sessionDetailQueue ?? const [];

  final Map<String, Map<String, dynamic>> qualityByDevice;

  /// Device ids whose quality fetch throws a plain exception (network/5xx)
  /// — exercises the error degrade; 404 semantics ("no quality row yet",
  /// Task 15 narrowing) are modelled by a device missing from
  /// [qualityByDevice] (throws [DeviceQualityUnavailableException], matching
  /// the real API repository).
  final Set<String> failFor;
  int loadCallCount = 0;

  /// POST create: response fixture / throwable.
  Map<String, dynamic>? createdSession;
  Object? createError;
  int createCallCount = 0;

  /// GET detail responses consumed in order; the last one repeats so an
  /// unbounded poll sequence stays on the terminal state.
  List<Map<String, dynamic>> sessionDetailQueue;
  int loadSessionCallCount = 0;

  /// When set, GET calls after this many succeed-throws — simulates a flaky
  /// link after the initial load (null = never fails).
  int? failLoadSessionAfter;

  /// POST abandon: response fixture / throwable.
  Map<String, dynamic>? abandonedSession;
  Object? abandonError;
  int abandonCallCount = 0;

  /// POST finish: response fixture / throwable (409 ConflictException for
  /// the already-terminal path, ValidationException for M4 guardrails).
  Map<String, dynamic>? finishedSession;
  Object? finishError;
  int finishCallCount = 0;

  /// PUT threshold-override: last meters value / throwable.
  double? savedOverrideMeters;
  Object? saveOverrideError;
  int saveOverrideCallCount = 0;

  /// DELETE threshold-override call counter (clear path).
  int clearOverrideCallCount = 0;

  @override
  Future<QualityLayers> loadDeviceQuality(String deviceId) async {
    loadCallCount++;
    if (failFor.contains(deviceId)) throw Exception('quality fetch failed');
    final raw = qualityByDevice[deviceId];
    // Missing fixture = the quality API's 404 (no quality row yet).
    if (raw == null) throw DeviceQualityUnavailableException(deviceId);
    return QualityLayers.fromJson(raw);
  }

  @override
  Future<CalibrationSessionDetail> createSession({
    required String deviceId,
    required double anchorLat,
    required double anchorLng,
  }) async {
    createCallCount++;
    final error = createError;
    if (error != null) throw error;
    return CalibrationSessionDetail.fromJson(createdSession!);
  }

  @override
  Future<CalibrationSessionDetail> loadSession(String sessionId) async {
    loadSessionCallCount++;
    final failing = failLoadSessionAfter != null &&
        loadSessionCallCount > failLoadSessionAfter!;
    if (failing || sessionDetailQueue.isEmpty) {
      throw const NotFoundException(message: 'no session fixture');
    }
    final index =
        loadSessionCallCount - 1 < sessionDetailQueue.length
            ? loadSessionCallCount - 1
            : sessionDetailQueue.length - 1;
    return CalibrationSessionDetail.fromJson(sessionDetailQueue[index]);
  }

  @override
  Future<CalibrationSessionDetail> abandonSession(String sessionId) async {
    abandonCallCount++;
    final error = abandonError;
    if (error != null) throw error;
    return CalibrationSessionDetail.fromJson(abandonedSession!);
  }

  @override
  Future<CalibrationSessionDetail> finishSession(String sessionId) async {
    finishCallCount++;
    final error = finishError;
    if (error != null) throw error;
    return CalibrationSessionDetail.fromJson(finishedSession!);
  }

  @override
  Future<void> saveThresholdOverride({
    required String deviceId,
    required double meters,
  }) async {
    saveOverrideCallCount++;
    savedOverrideMeters = meters;
    final error = saveOverrideError;
    if (error != null) throw error;
  }

  @override
  Future<void> clearThresholdOverride({required String deviceId}) async {
    clearOverrideCallCount++;
  }
}

/// Fake devices source: returns GPS trackers for the overview list.
class FakeDevicesRepository implements DevicesRepository {
  FakeDevicesRepository({this.devices = const [], this.throwOnLoad = false});

  List<DeviceItem> devices;

  /// When true, [loadDevices] throws — exercises the overview error state.
  bool throwOnLoad;
  int loadCallCount = 0;

  /// Page numbers requested so far, in order — lets tests assert the
  /// overview walks exactly the pages it needs (DL-1 fix coverage).
  final List<int> requestedPages = [];

  @override
  Future<DevicesListData> loadDevices({
    int page = 1,
    int pageSize = 20,
    String? keyword,
    bool? unboundOnly,
  }) async {
    loadCallCount++;
    requestedPages.add(page);
    if (throwOnLoad) throw Exception('devices load failed');
    // Slice like the real server: page 1 = first `pageSize` rows, an
    // out-of-range page yields an empty list, `total` stays the full count.
    final start = (page - 1) * pageSize;
    final paged = (start < 0 || start >= devices.length)
        ? const <DeviceItem>[]
        : devices.sublist(start, math.min(start + pageSize, devices.length));
    return DevicesListData(
      items: paged,
      total: devices.length,
      page: page,
      pageSize: pageSize,
    );
  }

  @override
  Future<DeviceItem> loadDetail(String id) async => devices.first;

  @override
  Future<DeviceGpsQuality?> loadGpsQuality(String id) async => null;

  @override
  Future<List<StationaryCandidate>> loadStationaryCandidates() async =>
      const [];

  @override
  Future<void> submitStationaryFeedback({
    required String deviceId,
    required String windowStart,
    required String windowEnd,
    required String verdict,
  }) async {}

  @override
  Future<DeviceItem> create(Map<String, dynamic> body) async => devices.first;

  @override
  Future<DeviceItem> update(String id, Map<String, dynamic> body) async =>
      devices.first;

  @override
  Future<void> activate(String id) async {}

  @override
  Future<void> decommission(String id) async {}

  @override
  Future<void> delete(String id) async {}

  @override
  Future<List<DeviceLicense>> loadLicenses() async => const [];

  @override
  Future<List<Installation>> loadInstallations(
          {int? pageSize, String? livestockId}) async =>
      const [];

  @override
  Future<void> uninstall(String installationId) async {}

  @override
  Future<List<GpsPoint>> loadLatestGps() async => const [];

  @override
  Future<List<GpsPoint>> loadGpsHistory(String livestockId) async => const [];

  @override
  Future<Map<String, dynamic>> loadDeviceHealth(String deviceId) async => {};

  @override
  Future<TbDevicePreflight> preflightTbDevice(String eui) async {
    throw UnimplementedError();
  }

  @override
  Future<TbDeviceProvisionResult> provisionTbDevice({
    required String eui,
    String? deviceCode,
    String? deviceType,
    String? livestockId,
  }) async {
    throw UnimplementedError();
  }
}

/// GPS tracker with the given id/EUI tail for list fixtures. The optional
/// A3 triple (calibrationStatus/lastSessionAt/eStaticSource) mirrors the
/// farm device-list response the M1 overview consumes (lifecycle Task 15);
/// [hasActiveSession] is the TODO #30 IN_PROGRESS-session flag.
DeviceItem makeTracker(
  String id,
  String eui, {
  String? calibrationStatus,
  String? lastSessionAt,
  String? eStaticSource,
  bool hasActiveSession = false,
}) =>
    DeviceItem(
      id: id,
      name: 'DEV-$id',
      type: DeviceType.gps,
      status: DeviceStatus.online,
      boundLivestockCode: '',
      devEui: eui,
      calibrationStatus: calibrationStatus,
      lastSessionAt: lastSessionAt,
      eStaticSource: eStaticSource,
      hasActiveSession: hasActiveSession,
    );
