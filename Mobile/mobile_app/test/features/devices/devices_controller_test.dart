import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/devices/data/devices_api_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';

/// Fake repo that returns configurable device lists for testing controller state.
class _FakeDevicesRepository implements DevicesRepository {
  @override
  Future<DeviceGpsQuality?> loadGpsQuality(String id) async => null;

  @override
  Future<List<StationaryCandidate>> loadStationaryCandidates() async => const [];

  @override
  Future<void> submitStationaryFeedback({
    required String deviceId,
    required String windowStart,
    required String windowEnd,
    required String verdict,
  }) async {}


  _FakeDevicesRepository({this.total = 0});

  final int total;
  int loadCallCount = 0;
  String? lastKeyword;
  int? lastPage;

  List<DeviceItem> _devices = [];

  void setDevices(List<DeviceItem> devices) => _devices = devices;

  @override
  Future<DevicesListData> loadDevices({
    int page = 1,
    int pageSize = 20,
    String? keyword,
  bool? unboundOnly,
  }) async {
    loadCallCount++;
    lastKeyword = keyword;
    lastPage = page;
    return DevicesListData(
      items: _devices,
      total: total,
      page: page,
      pageSize: pageSize,
    );
  }

  @override
  Future<DeviceItem> loadDetail(String id) async => _devices.first;

  @override
  Future<DeviceItem> create(Map<String, dynamic> body) async => _devices.first;

  @override
  Future<DeviceItem> update(String id, Map<String, dynamic> body) async =>
      _devices.first;

  @override
  Future<void> activate(String id) async {}

  @override
  Future<void> decommission(String id) async {}

  @override
  Future<void> delete(String id) async {}

  @override
  Future<List<DeviceLicense>> loadLicenses() async => [];

  @override
  Future<List<Installation>> loadInstallations({int? pageSize, String? livestockId}) async => [];

  @override
  Future<void> uninstall(String installationId) async {}

  @override
  Future<List<GpsPoint>> loadLatestGps() async => [];

  @override
  Future<List<GpsPoint>> loadGpsHistory(String livestockId) async => [];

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

DeviceItem _makeDevice(String id) => DeviceItem(
      id: id,
      name: 'DEV-$id',
      type: DeviceType.gps,
      status: DeviceStatus.online,
      boundLivestockCode: '',
    );

void main() {
  late _FakeDevicesRepository repo;

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  ProviderContainer setup({String farmId = 'farm-1'}) {
    repo = _FakeDevicesRepository(total: 25);
    repo.setDevices(List.generate(20, (i) => _makeDevice('$i')));
    return ProviderContainer(
      overrides: [
        devicesRepositoryProvider.overrideWithValue(repo),
        initialSessionProvider.overrideWithValue(
          AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'token',
            activeFarmId: farmId,
          ),
        ),
      ],
    );
  }

  test('build loads first page with correct defaults', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);

    final state = container.read(devicesControllerProvider);
    expect(state.value, isNotNull);
    expect(state.value!.items.length, 20);
    expect(repo.lastPage, 1);
    expect(repo.lastKeyword, isNull);
    sub.close();
  });

  test('search sets keyword and resets to page 1', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);
    await container
        .read(devicesControllerProvider.notifier)
        .search('GPS-001');

    expect(repo.lastKeyword, 'GPS-001');
    expect(repo.lastPage, 1);
    sub.close();
  });

  test('goToPage fetches the requested page', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);

    final controller = container.read(devicesControllerProvider.notifier);
    // total=25, pageSize=20 -> 2 pages
    expect(controller.totalPages, 2);

    await controller.goToPage(2);
    expect(repo.lastPage, 2);
    sub.close();
  });

  test('goToPage ignores invalid page numbers', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);

    final controller = container.read(devicesControllerProvider.notifier);
    final callsBefore = repo.loadCallCount;

    await controller.goToPage(0);
    await controller.goToPage(99);
    await controller.goToPage(1); // same page

    expect(repo.loadCallCount, callsBefore);
    sub.close();
  });

  test('refresh reloads current page', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);

    final controller = container.read(devicesControllerProvider.notifier);
    await controller.goToPage(2);
    final callsBefore = repo.loadCallCount;

    await controller.refresh();
    expect(repo.loadCallCount, callsBefore + 1);
    expect(repo.lastPage, 2);
    sub.close();
  });

  test('farm switch rebuilds controller and clears the keyword', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);
    await container
        .read(devicesControllerProvider.notifier)
        .search('GPS-001');
    expect(repo.lastKeyword, 'GPS-001');

    container
        .read(sessionControllerProvider.notifier)
        .updateActiveFarm('farm-2');
    await container.read(devicesControllerProvider.future);

    expect(repo.loadCallCount, greaterThanOrEqualTo(2));
    expect(repo.lastKeyword, isNull);
    expect(repo.lastPage, 1);
    sub.close();
  });

  test('re-entering the page after dispose starts unfiltered', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);
    await container
        .read(devicesControllerProvider.notifier)
        .search('GPS-001');
    sub.close();

    // Leaving the page drops the last listener so the autoDispose controller
    // is destroyed; re-entering must rebuild from a clean keyword, otherwise
    // the list stays filtered while the search box is empty and the
    // "show all" affordance is gone (issue #84).
    container.invalidate(devicesControllerProvider);
    final sub2 = container.listen(devicesControllerProvider, (_, __) {});
    await container.read(devicesControllerProvider.future);

    expect(repo.lastKeyword, isNull);
    expect(repo.lastPage, 1);
    sub2.close();
  });

  test('totalPages computed from total / pageSize', () async {
    final container = setup();
    addTearDown(container.dispose);
    final sub = container.listen(devicesControllerProvider, (_, __) {});

    await container.read(devicesControllerProvider.future);

    final controller = container.read(devicesControllerProvider.notifier);
    // total=25, pageSize=20 -> ceil(25/20) = 2
    expect(controller.totalPages, 2);
    expect(controller.pageSize, 20);
    sub.close();
  });

  test('parses TB preflight payload', () {
    final preflight = DevicesApiRepository.parseTbPreflightForTest({
      'eui': '001a0103ff000262',
      'status': 'READY_TO_INGEST',
      'nsDevice': {'projectId': 89, 'appId': 18},
      'tbCandidates': [
        {
          'tbDeviceId': 'tb-1',
          'tbDeviceName': '001a0103ff000262',
          'profileId': 'profile-1',
          'profileName': '瘤胃胶囊-OC-配置-v2',
          'deviceType': 'CAPSULE',
          'profileValid': true,
        }
      ],
      'latestTelemetryAt': '2026-08-29T01:31:23Z',
      'activeInstallation': false,
    });

    expect(preflight.nsProjectId, 89);
    expect(preflight.selectedCandidate?.tbDeviceId, 'tb-1');
    expect(preflight.selectedCandidate?.deviceType, 'CAPSULE');
    expect(preflight.canProvision, isTrue);
  });
}
