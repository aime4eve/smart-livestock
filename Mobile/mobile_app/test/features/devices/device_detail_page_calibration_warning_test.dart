import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/device_detail_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Lifecycle plan 2026-12-19 Task 15 (spec §1.5.4, review ISS-07): the device
// detail quality card shows the invalidated/expired calibration warning
// banner (the "质量页警示" the spec reserves for the front end) with the
// "去标定" jump. R1.5-D1 (walkthrough 2026-12-21): the banner prefers the
// detail payload's own calibrationStatus (backend detail endpoint now fills
// the A3 triple); the wide first-page list lookup stays as the fallback for
// an older backend whose detail answers null.
void main() {
  DeviceDetailPage buildPage({
    String? detailStatus,
    String? listStatus,
    bool listHasDevice = true,
    bool withQuality = false,
  }) =>
      DeviceDetailPage(
        deviceId: '153',
        loadDetailOverride: (id) async => DeviceItem(
          id: id,
          name: 'TB-89',
          type: DeviceType.gps,
          status: DeviceStatus.online,
          boundLivestockCode: '',
          calibrationStatus: detailStatus,
          lastSessionAt:
              detailStatus == null ? null : '2026-12-01T08:00:00Z',
          eStaticSource: detailStatus == null ? null : 'MODEL_DEFAULT',
        ),
        loadInstallationsOverride: ({pageSize}) async => const <Installation>[],
        // D-W1 fix: withQuality=false must seam an explicit null quality —
        // leaving the override null would fall through to the real API
        // client, whose device-scoped HTTP never settles in fake-async (the
        // pre-fix farmGet failed fast on the missing active farm instead).
        loadQualityOverride: withQuality
            ? (id) async => const DeviceGpsQuality(
                  deviceId: '153',
                  eP95M: 12.5,
                  deviceQualityConfidence: 'MEDIUM',
                  source: 'HISTORICAL_REST',
                  sampleCount: 80,
                  restSampleCount: 40,
                )
            : (id) async => null,
        loadDevicesOverride: ({page, pageSize}) async => DevicesListData(
          items: [
            if (listHasDevice)
              DeviceItem(
                id: '153',
                name: 'TB-89',
                type: DeviceType.gps,
                status: DeviceStatus.online,
                boundLivestockCode: '',
                calibrationStatus: listStatus,
                lastSessionAt:
                    listStatus == null ? null : '2026-12-01T08:00:00Z',
                eStaticSource: listStatus == null ? null : 'MODEL_DEFAULT',
              ),
          ],
          total: listHasDevice ? 1 : 0,
          page: page ?? 1,
          pageSize: pageSize ?? 20,
        ),
      );

  Future<void> pumpDetail(
    WidgetTester tester, {
    String? detailStatus,
    String? listStatus,
    bool listHasDevice = true,
    bool withQuality = false,
  }) async {
    // The detail page mounts on the '/' route so the "去标定" action can
    // legitimately push '/calibration' through the real GoRouter.
    final router = GoRouter(
      initialLocation: '/',
      routes: [
        GoRoute(
          path: '/',
          builder: (_, __) => Scaffold(
            body: buildPage(
              detailStatus: detailStatus,
              listStatus: listStatus,
              listHasDevice: listHasDevice,
              withQuality: withQuality,
            ),
          ),
        ),
        GoRoute(
          path: '/calibration',
          builder: (_, __) =>
              const Scaffold(body: Center(child: Text('CALIBRATION_PAGE'))),
        ),
      ],
    );
    await tester.pumpWidget(ProviderScope(
      child: MaterialApp.router(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        routerConfig: router,
      ),
    ));
    // Finite pumps until the injected futures resolve and the page settles.
    await tester.pump();
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 50));
  }

  testWidgets('an invalidated calibration warns on the quality card and '
      'the 去标定 action jumps to the calibration route', (tester) async {
    await pumpDetail(tester,
        detailStatus: 'INVALIDATED', listStatus: 'INVALIDATED');

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.byKey(const Key('calibration-guide-banner')), findsOneWidget);
    expect(find.text('该设备标定已失效（更换硬件或固件升级后登记），历史标定不再参与定位误差估算，建议尽快重新标定。'),
        findsOneWidget);
    expect(find.byKey(const Key('calibration-guide-go')), findsOneWidget);
    expect(find.text('去标定'), findsOneWidget);

    await tester.tap(find.byKey(const Key('calibration-guide-go')));
    await tester.pump();
    await tester.pumpAndSettle();
    expect(find.text('CALIBRATION_PAGE'), findsOneWidget);
  });

  testWidgets('an expired calibration warns with the expired wording',
      (tester) async {
    await pumpDetail(tester,
        detailStatus: 'EXPIRED', listStatus: 'EXPIRED', withQuality: true);

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    // Bound device with quality rows: the warning sits above the deep
    // quality figures (spec §1.5.4 已绑定设备质量页警示), both visible.
    expect(find.byKey(const Key('calibration-guide-banner')), findsOneWidget);
    expect(find.text('该设备标定已过有效期，历史标定不再参与定位误差估算，建议重新标定。'),
        findsOneWidget);
    expect(find.text('40 / 80'), findsOneWidget);
  });

  testWidgets('a valid calibration shows no warning banner', (tester) async {
    await pumpDetail(tester, detailStatus: 'VALID', listStatus: 'VALID');

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.byKey(const Key('calibration-guide-banner')), findsNothing);
    expect(find.byKey(const Key('calibration-guide-go')), findsNothing);
  });

  testWidgets('R1.5-D1: the detail payload alone raises the banner even '
      'when the wide list lookup finds nothing', (tester) async {
    // The regression from the walkthrough: on a 466-device farm the device
    // sits beyond the fetched first page (list empty here), so the old
    // list-only sourcing hid the strip forever. The detail payload now
    // carries the INVALIDATED triple and the banner must render.
    await pumpDetail(tester, detailStatus: 'INVALIDATED', listHasDevice: false);

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.byKey(const Key('calibration-guide-banner')), findsOneWidget);
    expect(find.text('该设备标定已失效（更换硬件或固件升级后登记），历史标定不再参与定位误差估算，建议尽快重新标定。'),
        findsOneWidget);
  });

  testWidgets('R1.5-D1 fallback: a null detail status still warns through '
      'the wide list lookup', (tester) async {
    // Older backend compatibility: the detail endpoint answers null, the
    // first-page wide query still carries the device — the degraded
    // sourcing must keep working.
    await pumpDetail(tester, detailStatus: null, listStatus: 'INVALIDATED');

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.byKey(const Key('calibration-guide-banner')), findsOneWidget);
    expect(find.text('该设备标定已失效（更换硬件或固件升级后登记），历史标定不再参与定位误差估算，建议尽快重新标定。'),
        findsOneWidget);
  });

  testWidgets('a device missing from the A3 list lookup degrades to no banner',
      (tester) async {
    await tester.pumpWidget(ProviderScope(
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: DeviceDetailPage(
            deviceId: '153',
            loadDetailOverride: (id) async => DeviceItem(
              id: id,
              name: 'TB-89',
              type: DeviceType.gps,
              status: DeviceStatus.online,
              boundLivestockCode: '',
            ),
            loadInstallationsOverride: ({pageSize}) async =>
                const <Installation>[],
            // D-W1 fix: seam the quality read like every other fetch —
            // real sockets never settle inside the fake-async zone.
            loadQualityOverride: (id) async => null,
            // Empty list: the device sits beyond the fetched page (large
            // fleet bound) — the banner stays hidden, the page stays usable.
            loadDevicesOverride: ({page, pageSize}) async => DevicesListData(
              items: const [],
              total: 0,
              page: page ?? 1,
              pageSize: pageSize ?? 20,
            ),
          ),
        ),
      ),
    ));
    await tester.pump();
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 50));

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.byKey(const Key('calibration-guide-banner')), findsNothing);
  });
}
