import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/theme/app_theme.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/widgets/tb_device_wizard_sheet.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// GitLab #83: the TB-device wizard's livestock picker advertised gender
/// search in its hint while the haystack only carried the raw MALE/FEMALE
/// value — a localized term like「公」never matched. Per the ruling in issue
/// note 3621 (no gender search), the hint must promise only what actually
/// matches and gender must not participate in matching.
const _eui = '001a0103ff000262';

Widget _buildApp() => ProviderScope(
  overrides: [
    devicesRepositoryProvider.overrideWithValue(_FakeDevicesRepository()),
    livestockRepositoryProvider.overrideWithValue(_FakeLivestockRepository()),
    sessionControllerProvider.overrideWith(_FakeSessionController.new),
  ],
  child: MaterialApp(
    theme: AppTheme.light(),
    locale: const Locale('zh'),
    localizationsDelegates: AppLocalizations.localizationsDelegates,
    supportedLocales: AppLocalizations.supportedLocales,
    home: const Scaffold(
      body: Center(child: TbDeviceWizardSheet()),
    ),
  ),
);

/// enterText alone leaves the picker's 180 ms debounce timer pending: with
/// no frames scheduled pumpAndSettle can exit before fake time reaches the
/// timer. Pump past the debounce explicitly, then settle the rebuild.
Future<void> _search(WidgetTester tester, String query) async {
  await tester.enterText(
    find.byKey(const Key('tb-wizard-livestock-search')),
    query,
  );
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 250));
  await tester.pumpAndSettle();
}

Future<void> _openPicker(WidgetTester tester) async {
  await tester.pumpWidget(_buildApp());
  await tester.pumpAndSettle();
  await tester.enterText(find.byKey(const Key('tb-wizard-eui')), _eui);
  await tester.pump();
  await tester.tap(find.byKey(const Key('tb-wizard-preflight')));
  await tester.pumpAndSettle();
}

void main() {

  testWidgets('picker search hint promises no gender and matches none (#83)', (
    tester,
  ) async {
    await _openPicker(tester);
    final l10n = AppLocalizations.of(
      tester.element(find.byKey(const Key('tb-wizard-livestock-search'))),
    )!;

    // Regression 1: hint must not advertise gender search.
    final field = tester.widget<TextField>(
      find.byKey(const Key('tb-wizard-livestock-search')),
    );
    final hint = field.decoration?.hintText ?? '';
    expect(hint, isNot(contains('性别')));
    expect(hint, l10n.tbWizardLivestockSearchHint);

    // Regression 2: localized gender term「公」matches nothing and shows the
    // no-match copy (188 is male in the fixture).
    await _search(tester, '公');
    expect(find.text(l10n.tbWizardLivestockNoMatch), findsOneWidget);
    expect(find.widgetWithText(ListTile, '188'), findsNothing);

    // Regression 3: the raw MALE/FEMALE value no longer matches either.
    await _search(tester, 'male');
    expect(find.text(l10n.tbWizardLivestockNoMatch), findsOneWidget);
    expect(find.widgetWithText(ListTile, '188'), findsNothing);

    // Sanity: livestock code still matches, and device code still matches.
    await _search(tester, '188');
    expect(find.widgetWithText(ListTile, '188'), findsOneWidget);
    await _search(tester, 'GPS-0095690a00008c93');
    expect(find.widgetWithText(ListTile, '188'), findsOneWidget);
  });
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
        id: '188',
        livestockCode: '188',
        breed: Breed.other,
        health: LivestockHealth.healthy,
        fenceId: '1',
        gender: 'MALE',
        deviceCodes: ['GPS-0095690a00008c93'],
      ),
      LivestockSummary(
        id: '999',
        livestockCode: '999',
        breed: Breed.angus,
        health: LivestockHealth.watch,
        fenceId: '2',
        gender: 'FEMALE',
        lat: 28.2458,
        lng: 112.8519,
      ),
    ],
    total: 2,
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

class _FakeDevicesRepository implements DevicesRepository {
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
      const TbDevicePreflight(
        eui: _eui,
        status: 'READY_TO_INGEST',
        nsProjectId: 89,
        nsAppId: 18,
        candidates: [_candidate],
        latestTelemetryAt: '2026-08-29 09:31',
        localDeviceId: null,
        localDeviceCode: null,
        bindingStatus: null,
        activeInstallation: false,
        activeInstallationLivestockId: null,
      );

  @override
  Future<TbDeviceProvisionResult> provisionTbDevice({
    required String eui,
    String? deviceCode,
    String? deviceType,
    String? livestockId,
  }) async => TbDeviceProvisionResult(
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
  Future<DeviceItem> loadDetail(String id) async =>
      throw UnimplementedError();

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
