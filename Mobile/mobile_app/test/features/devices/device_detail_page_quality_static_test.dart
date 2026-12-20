import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/device_detail_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// D-W1 (lifecycle walkthrough 2026-12-20): the device detail quality card
// renders the engine's effective static layer (E_static + provenance badge)
// once the A7 endpoint serves it, and keeps the legacy rows / empty wording
// when the static value is absent. The static fields ride the
// loadQualityOverride seam, mirroring the production DevicesApiRepository
// parse of the enriched DeviceQualityDto.
void main() {
  DeviceItem device(String id) => DeviceItem(
        id: id,
        name: 'TB-511',
        type: DeviceType.gps,
        status: DeviceStatus.online,
        boundLivestockCode: '',
      );

  Future<void> pumpDetail(
    WidgetTester tester, {
    DeviceGpsQuality? quality,
  }) async {
    await tester.pumpWidget(ProviderScope(
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: DeviceDetailPage(
            deviceId: '511',
            loadDetailOverride: (id) async => device(id),
            loadInstallationsOverride: ({pageSize}) async => const <Installation>[],
            loadQualityOverride: (id) async => quality,
            loadDevicesOverride: ({page, pageSize}) async => DevicesListData(
              items: [device('511')],
              total: 1,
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
  }

  testWidgets('a resolved static layer shows the 静态误差 row with the '
      'session provenance badge', (tester) async {
    await pumpDetail(
      tester,
      quality: const DeviceGpsQuality(
        deviceId: '511',
        eP95M: 12.5,
        deviceQualityConfidence: 'HIGH',
        source: 'HISTORICAL_REST',
        sampleCount: 286,
        restSampleCount: 286,
        eStaticM: 5.0,
        eStaticSource: 'CALIBRATION_SESSION',
        thresholdOverrideM: 6.0,
        thresholdOverrideValid: true,
      ),
    );

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.byKey(const Key('device-quality-estatic-row')), findsOneWidget);
    // One decimal keeps sub-meter baselines readable ("5.0" not "5").
    expect(find.text('5.0 米'), findsOneWidget);
    expect(find.text('静态误差'), findsOneWidget);
    // Source badge (Task 13 component) with the session wording.
    expect(find.byKey(const Key('device-quality-estatic-badge')), findsOneWidget);
    expect(find.text('会话标定'), findsOneWidget);
    // Legacy rows stay alongside the new one.
    expect(find.text('40 / 80'), findsNothing);
    expect(find.text('286 / 286'), findsOneWidget);
  });

  testWidgets('a quality row without a static value keeps the legacy card '
      'and hides the static row', (tester) async {
    await pumpDetail(
      tester,
      quality: const DeviceGpsQuality(
        deviceId: '511',
        eP95M: 12.5,
        deviceQualityConfidence: 'MEDIUM',
        source: 'HISTORICAL_REST',
        sampleCount: 80,
        restSampleCount: 40,
      ),
    );

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.byKey(const Key('device-quality-estatic-row')), findsNothing);
    expect(find.byKey(const Key('device-quality-estatic-badge')), findsNothing);
    // The pre-existing figures still render (fallback wording untouched).
    expect(find.text('40 / 80'), findsOneWidget);
  });

  testWidgets('a missing quality row keeps the existing empty wording',
      (tester) async {
    await pumpDetail(tester, quality: null);

    expect(find.byKey(const Key('device-quality-card')), findsOneWidget);
    expect(find.text('暂无定位质量数据，将在每日重算后生成'), findsOneWidget);
    expect(find.byKey(const Key('device-quality-estatic-row')), findsNothing);
  });

  testWidgets('fromJson parses the enriched DTO fields tolerantly',
      (tester) async {
    // Repository parse level: new fields land, absent fields stay null, so
    // an older backend degrades to the legacy card shape.
    final enriched = DeviceGpsQuality.fromJson(const {
      'deviceId': 511,
      'eP95M': 12.5,
      'eStaticM': 5.0,
      'eStaticSource': 'CALIBRATION_SESSION',
      'thresholdOverrideM': 6.0,
      'thresholdOverrideValid': true,
    });
    expect(enriched.eStaticM, 5.0);
    expect(enriched.eStaticSource, 'CALIBRATION_SESSION');
    expect(enriched.thresholdOverrideM, 6.0);
    expect(enriched.thresholdOverrideValid, isTrue);

    final legacy = DeviceGpsQuality.fromJson(const {'deviceId': 511});
    expect(legacy.eStaticM, isNull);
    expect(legacy.eStaticSource, isNull);
    expect(legacy.thresholdOverrideM, isNull);
    expect(legacy.thresholdOverrideValid, isNull);
  });
}
