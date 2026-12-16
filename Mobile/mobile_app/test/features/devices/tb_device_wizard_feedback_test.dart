import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/widgets/tb_device_wizard_sheet.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

const _eui = '001a0103ff000262';

// Expected zh copy from lib/l10n/app_zh.arb (single source of truth for UI
// wording): tbWizardDeviceExists / tbWizardErrorGeneric / tbWizardResultPending
// and the "未安装"/"未启用" failure wording of tbWizardSkipped/tbWizardDisabled.
const _deviceExistsText = '该设备已存在，重复提交只会更新绑定，不会重复创建设备。';
const _errorGenericText = '操作失败，请稍后重试或联系管理员。';
const _pendingText = '待确认';

Widget _buildApp(_FakeDevicesRepository repo) => ProviderScope(
  overrides: [
    devicesRepositoryProvider.overrideWithValue(repo),
    livestockRepositoryProvider.overrideWithValue(_FakeLivestockRepository()),
    sessionControllerProvider.overrideWith(_FakeSessionController.new),
  ],
  child: const MaterialApp(
    locale: Locale('zh'),
    localizationsDelegates: AppLocalizations.localizationsDelegates,
    supportedLocales: AppLocalizations.supportedLocales,
    home: Scaffold(body: TbDeviceWizardSheet()),
  ),
);

/// Opens the sheet, enters the EUI and runs the preflight so the wizard sits
/// on the confirm step. Finite pumps only: the sheet contains animated
/// pickers, so pumpAndSettle may never return.
Future<void> _openAndPreflight(WidgetTester tester, _FakeDevicesRepository repo) async {
  await tester.pumpWidget(_buildApp(repo));
  await tester.pump();
  await tester.enterText(find.byKey(const Key('tb-wizard-eui')), _eui);
  await tester.pump();
  await tester.tap(find.byKey(const Key('tb-wizard-preflight')));
  await tester.pump();
  await tester.pump();
}

void main() {
  testWidgets(
    'a successful provision lands on the result page and shows a success snackbar',
    (tester) async {
      final repo = _FakeDevicesRepository();
      await _openAndPreflight(tester, repo);

      await tester.ensureVisible(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.tap(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.pump();
      // Result page shows the local device id reported by the backend.
      expect(find.text('153'), findsOneWidget);

      // Confirm closes the sheet and the page behind shows the snackbar.
      await tester.ensureVisible(find.byType(FilledButton));
      await tester.pump();
      await tester.tap(find.byType(FilledButton));
      await tester.pump();
      await tester.pump();
      expect(find.textContaining('添加成功'), findsOneWidget);
    },
  );

  testWidgets(
    'a hub-shaped result without status fields stays neutral instead of failing',
    (tester) async {
      final repo = _FakeDevicesRepository(hubShapedResult: true);
      await _openAndPreflight(tester, repo);

      await tester.ensureVisible(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.tap(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.pump();

      // Missing status fields must not read as "not installed / disabled".
      expect(find.text('未安装'), findsNothing);
      expect(find.text('未启用'), findsNothing);
      expect(find.text(_pendingText), findsWidgets);
    },
  );

  testWidgets(
    'a conflict error with an empty message renders the generic fallback',
    (tester) async {
      final repo = _FakeDevicesRepository(
        provisionException: const ConflictException(message: ''),
      );
      await _openAndPreflight(tester, repo);

      await tester.ensureVisible(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.tap(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.pump();

      expect(find.textContaining('ConflictException'), findsNothing);
      expect(find.text(_errorGenericText), findsOneWidget);
    },
  );

  testWidgets(
    'the confirm step warns when the device already exists locally',
    (tester) async {
      final repo = _FakeDevicesRepository(localDeviceId: '153');
      await _openAndPreflight(tester, repo);

      expect(find.byKey(const Key('tb-wizard-code')), findsOneWidget);
      expect(find.text(_deviceExistsText), findsOneWidget);
    },
  );

  testWidgets(
    'the already-installed warning shows the livestock code, not the raw id (#52)',
    (tester) async {
      final repo = _FakeDevicesRepository(
        activeInstallationLivestockId: _installedLivestockId,
      );
      await _openAndPreflight(tester, repo);

      // The warning resolves the livestock id to its display code from the
      // picker list instead of leaking the raw UUID.
      expect(find.textContaining(_installedLivestockId), findsNothing);
      expect(
        find.text('该设备已安装在牲畜 $_livestockDisplayCode；更换目标前请先解绑。'),
        findsOneWidget,
      );
    },
  );
}

class _FakeSessionController extends SessionController {
  @override
  AppSession build() => const AppSession.authenticated(
    role: UserRole.owner,
    accessToken: 'test-token',
    userId: 1,
    userName: 'Test User',
    phone: '13800138000',
    tenantId: 1,
    username: 'testuser',
    activeFarmId: '1',
  );
}

class _FakeLivestockRepository implements LivestockRepository {
  @override
  Future<LivestockListData> loadAll({
    int page = 1,
    int pageSize = 20,
    String? status,
    String? keyword,
  }) async => LivestockListData(
    items: const [
      LivestockSummary(
        id: _installedLivestockId,
        livestockCode: _livestockDisplayCode,
        breed: Breed.other,
        health: LivestockHealth.healthy,
        fenceId: '1',
      ),
    ],
    total: 1,
    page: page,
    pageSize: pageSize,
  );

  @override
  Future<LivestockDetail> loadDetail(String id) async =>
      throw UnimplementedError();

  @override
  Future<LivestockDetail> create(Map<String, dynamic> body) async =>
      throw UnimplementedError();

  @override
  Future<LivestockDetail> update(String id, Map<String, dynamic> body) async =>
      throw UnimplementedError();

  @override
  Future<void> delete(String id) async {}

  @override
  Future<void> assignSite(List<int> livestockIds, int siteId) async {}

  @override
  Future<void> unassignSite(List<int> livestockIds) async {}
}

const _livestockDisplayCode = 'A-00188';
const _installedLivestockId = '9c1f6d2e-4b70-4e8a-9f3d-2a1c5b7e8d90';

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


  _FakeDevicesRepository({
    this.localDeviceId,
    this.provisionException,
    this.hubShapedResult = false,
    this.activeInstallationLivestockId,
  });

  /// Non-empty emulates a preflight for an EUI that already maps to a local
  /// device (GitLab issue #27).
  final String? localDeviceId;

  /// Thrown by [provisionTbDevice] to exercise the error tile fallback.
  final Object? provisionException;

  /// Emulates an older hub-form result whose status fields are empty.
  final bool hubShapedResult;

  /// Non-null emulates a device already installed on a livestock (#52).
  final String? activeInstallationLivestockId;

  static const _candidate = TbDeviceCandidate(
    tbDeviceId: 'f80c52a0-a295-11f1-8ac2-9b57e1be74c1',
    tbDeviceName: _eui,
    profileId: 'a687f540-3334-11f1-8ac2-9b57e1be74c1',
    profileName: '瘤胃胶囊-OC-配置-v2',
    deviceType: 'CAPSULE',
    profileValid: true,
  );

  @override
  Future<TbDevicePreflight> preflightTbDevice(String eui) async =>
      TbDevicePreflight(
        eui: _eui,
        status: 'READY_TO_INGEST',
        nsProjectId: 89,
        nsAppId: 18,
        candidates: [_candidate],
        latestTelemetryAt: '2026-08-29 09:31',
        localDeviceId: localDeviceId,
        localDeviceCode: localDeviceId,
        bindingStatus: null,
        activeInstallation: activeInstallationLivestockId != null,
        activeInstallationLivestockId: activeInstallationLivestockId,
      );

  @override
  Future<TbDeviceProvisionResult> provisionTbDevice({
    required String eui,
    String? deviceCode,
    String? deviceType,
    String? livestockId,
  }) async {
    final exception = provisionException;
    if (exception != null) throw exception;
    if (hubShapedResult) {
      return const TbDeviceProvisionResult(
        eui: _eui,
        localDeviceId: '',
        deviceCode: '',
        deviceStatus: '',
        bindingStatus: '',
        livestockId: null,
        installationCreated: false,
        deviceType: null,
        firstTelemetryTrigger: 'TB_TRIGGER_SKIPPED_DISABLED',
      );
    }
    return TbDeviceProvisionResult(
      eui: _eui,
      localDeviceId: '153',
      deviceCode: deviceCode ?? '',
      deviceStatus: 'ACTIVE',
      bindingStatus: 'RESOLVED',
      livestockId: livestockId,
      installationCreated: livestockId != null,
      deviceType: 'CAPSULE',
      firstTelemetryTrigger: 'TB_TRIGGERED',
    );
  }

  @override
  Future<DevicesListData> loadDevices({
    int page = 1,
    int pageSize = 20,
    String? keyword,
    bool? unboundOnly,
  }) async => DevicesListData(
    items: const [],
    total: 0,
    page: page,
    pageSize: pageSize,
  );

  @override
  Future<DeviceItem> loadDetail(String id) async => throw UnimplementedError();

  @override
  Future<DeviceItem> create(Map<String, dynamic> body) async =>
      throw UnimplementedError();

  @override
  Future<DeviceItem> update(String id, Map<String, dynamic> body) async =>
      throw UnimplementedError();

  @override
  Future<void> activate(String id) async {}

  @override
  Future<void> decommission(String id) async {}

  @override
  Future<void> delete(String id) async {}

  @override
  Future<List<DeviceLicense>> loadLicenses() async => const [];

  @override
  Future<List<Installation>> loadInstallations({
    int? pageSize,
    String? livestockId,
  }) async => const [];

  @override
  Future<void> uninstall(String installationId) async {}

  @override
  Future<List<GpsPoint>> loadLatestGps() async => const [];

  @override
  Future<List<GpsPoint>> loadGpsHistory(String livestockId) async => const [];

  @override
  Future<Map<String, dynamic>> loadDeviceHealth(String deviceId) async =>
      const {};
}
