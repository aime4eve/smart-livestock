import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/admin/device_alerts/data/device_alert_api_repository.dart';
import 'package:hkt_livestock_agentic/features/admin/device_alerts/presentation/device_alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/admin/device_alerts/presentation/device_alerts_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

DeviceAlertRow _row({
  int id = 1,
  String status = 'NEEDS_ON_SITE',
  String? resolvedType = 'OFFLINE_AGING',
  String? devEui = '00956906000fb9c4',
  int? deviceId = 21,
}) =>
    DeviceAlertRow(
      alertId: id,
      deviceId: deviceId,
      deviceName: 'CAP-21',
      devEui: devEui,
      lastOnlineAt: '2026-12-09T00:00:00Z',
      type: 'DEVICE_OFFLINE',
      severity: 'WARNING',
      status: status,
      resolvedType: resolvedType,
      resolvedAt: '2026-12-15T08:00:00Z',
      createdAt: '2026-12-08T08:00:00Z',
      farmId: 1,
      livestockId: 7,
    );

class _FakeRepo implements DeviceAlertApiRepository {
  _FakeRepo(this._pages);

  final List<DeviceAlertPageData> _pages;
  final List<DeviceAlertsQuery> fetches = [];

  @override
  Future<DeviceAlertPageData> fetchAlerts(DeviceAlertsQuery query) async {
    fetches.add(query);
    if (_pages.isEmpty) {
      return const DeviceAlertPageData(items: [], total: 0, page: 1, pageSize: 20);
    }
    // Serve the scripted pages in order, then repeat the last one.
    final index = (fetches.length - 1).clamp(0, _pages.length - 1);
    return _pages[index];
  }

  @override
  Future<DeviceAlertPageData> fetchDeviceHistory(int deviceId,
          {int page = 1, int pageSize = 20}) async =>
      const DeviceAlertPageData(items: [], total: 0, page: 1, pageSize: 20);

  @override
  Future<List<FarmOption>> fetchFarmOptions({int? tenantId}) async =>
      const [FarmOption(id: 5, name: '演示牧场', tenantId: 9)];

  @override
  Future<List<TenantOption>> fetchTenantOptions() async =>
      const [TenantOption(id: 9, name: '演示租户')];
}

Widget _buildApp(_FakeRepo repo) => ProviderScope(
      overrides: [
        deviceAlertRepositoryProvider.overrideWithValue(repo),
      ],
      child: const MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: DeviceAlertsPage(),
      ),
    );

void main() {
  testWidgets('renders device rows with EUI suffix, status and archive reason',
      (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    final repo = _FakeRepo([
      DeviceAlertPageData(items: [_row()], total: 1, page: 1, pageSize: 20),
    ]);
    await tester.pumpWidget(_buildApp(repo));
    await tester.pumpAndSettle();

    // Device name + truncated EUI suffix only (6 chars, never the full EUI).
    expect(find.text('CAP-21'), findsOneWidget);
    expect(find.text('EUI 尾号 0fb9c4'), findsOneWidget);
    expect(find.textContaining('00956906000'), findsNothing);
    // Status + archive-reason l10n mapping. 「需现场处理」 appears twice:
    // once as the filter chip label, once in the row's status cell.
    expect(find.text('需现场处理'), findsNWidgets(2));
    expect(find.text('离线超时'), findsOneWidget);
    expect(find.text('共 1 条'), findsOneWidget);
    expect(find.text('2026-12-15 16:00'), findsOneWidget); // resolvedAt UTC+8
  });

  testWidgets('status chip switch reloads with the mapped query', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    final repo = _FakeRepo([
      DeviceAlertPageData(items: [_row()], total: 1, page: 1, pageSize: 20),
    ]);
    await tester.pumpWidget(_buildApp(repo));
    await tester.pumpAndSettle();
    expect(repo.fetches.single.status.apiValue, 'active'); // default bucket

    await tester.tap(find.text('已归档'));
    await tester.pumpAndSettle();

    expect(repo.fetches.length, 2);
    expect(repo.fetches.last.status.apiValue, 'archived');
    expect(repo.fetches.last.page, 1);
  });

  testWidgets('empty bucket shows the empty state', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(_buildApp(_FakeRepo(const [])));
    await tester.pumpAndSettle();

    expect(find.text('暂无设备告警'), findsOneWidget);
  });

  testWidgets('rows without a known device hide the EUI line', (tester) async {
    tester.view.physicalSize = const Size(1400, 1000);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    final repo = _FakeRepo([
      DeviceAlertPageData(
        items: [_row(devEui: null, deviceId: null, resolvedType: 'DEVICE_UNBOUND', status: 'AUTO_RESOLVED')],
        total: 1,
        page: 1,
        pageSize: 20,
      ),
    ]);
    await tester.pumpWidget(_buildApp(repo));
    await tester.pumpAndSettle();

    expect(find.textContaining('EUI 尾号'), findsNothing);
    expect(find.text('设备已解绑'), findsOneWidget);
    expect(find.text('已自动解除'), findsOneWidget);
  });
}
