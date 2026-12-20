import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/device_detail_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #30: the device detail "最近上报" row must render lastTelemetrySyncedAt
// through the presentation timezone chain and the M/d HH:mm formatter — the
// raw backend ISO string must never reach the screen. The page is driven via
// its @visibleForTesting loader seams because real sockets never settle
// inside the fake-async widget test zone.
void main() {
  tearDown(() {
    setUserOverrideOffsetMinutes(null);
    setFarmChainOffsetMinutes(null);
  });

  testWidgets(
      'device detail renders formatted last report time, never raw ISO (issue #30)',
      (tester) async {
    setUserOverrideOffsetMinutes(null);
    setFarmChainOffsetMinutes(480); // fixed farm UTC+8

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
              runtimeStatus: 'ONLINE',
              lastTelemetrySyncedAt: '2026-11-26T02:33:35.126486Z',
            ),
            loadInstallationsOverride: ({pageSize}) async =>
                const <Installation>[],
            // D-W1 fix: the quality read is device-scoped HTTP now, so seam
            // it too — real sockets never settle inside fake-async (the
            // pre-fix farmGet used to fail fast on the missing active farm,
            // which these pumps silently relied on).
            loadQualityOverride: (id) async => null,
            // A3 status lookup (Task 15): seam the list fetch so the test
            // never reaches the real API client.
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

    // Finite pumps until the injected futures resolve and the page settles.
    await tester.pump();
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 50));

    // 02:33:35Z + 8h => 10:33 wall clock on 11/26.
    expect(find.text('最近上报'), findsOneWidget);
    expect(find.text('11/26 10:33'), findsOneWidget);
    // No raw ISO timestamps anywhere on the page.
    expect(find.textContaining(RegExp(r'\d{4}-\d{2}-\d{2}T')), findsNothing);
  });

  testWidgets('device detail renders the persisted GPS quality (P3-T5)',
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
              runtimeStatus: 'ONLINE',
            ),
            loadInstallationsOverride: ({pageSize}) async =>
                const <Installation>[],
            loadDevicesOverride: ({page, pageSize}) async => DevicesListData(
              items: const [],
              total: 0,
              page: page ?? 1,
              pageSize: pageSize ?? 20,
            ),
            loadQualityOverride: (id) async => const DeviceGpsQuality(
              deviceId: '153',
              eP95M: 12.5,
              eP50M: 8.0,
              deviceQualityConfidence: 'MEDIUM',
              source: 'HISTORICAL_REST',
              sampleCount: 80,
              restSampleCount: 40,
            ),
          ),
        ),
      ),
    ));
    await tester.pump();
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 50));

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.text('定位质量'), findsOneWidget);
    expect(find.textContaining('米'), findsWidgets);
    expect(find.text('历史估计'), findsOneWidget);
    expect(find.text('中'), findsOneWidget);
    expect(find.text('40 / 80'), findsOneWidget);
  });
}
