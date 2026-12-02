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
}
