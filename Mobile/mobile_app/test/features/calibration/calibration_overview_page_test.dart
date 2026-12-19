import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_overview_page.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'fake_calibration_repositories.dart';

Widget _host(FakeCalibrationRepository calibrationRepo,
    FakeDevicesRepository devicesRepo) {
  return ProviderScope(
    overrides: [
      initialSessionProvider.overrideWithValue(
        const AppSession.authenticated(
          role: UserRole.owner,
          accessToken: 'test-token',
          activeFarmId: '7',
        ),
      ),
      devicesRepositoryProvider.overrideWithValue(devicesRepo),
      calibrationRepositoryProvider.overrideWithValue(calibrationRepo),
    ],
    child: const MaterialApp(
      locale: Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: CalibrationOverviewPage(),
    ),
  );
}

// One device per source — badge four-state rendering + per-row figures.
final _qualityByDevice = <String, Map<String, dynamic>>{
  '1': {
    'eStaticM': 9.9,
    'eStaticSource': 'CALIBRATION_SESSION',
    'lastSession': {
      'startedAt': '2026-12-18T16:32:00Z',
      'endedAt': '2026-12-18T20:12:00Z',
      'frameCount': 28,
      'eP90M': 9.9,
    },
    'currentBaselineM': 9.9,
  },
  '2': {
    'eStaticM': 12.0,
    'eStaticSource': 'CALIBRATION_POINT',
    'currentBaselineM': 12.0,
  },
  '3': {
    'eStaticM': 8.5,
    'eStaticSource': 'REPORTED_ACCURACY',
    'currentBaselineM': 8.5,
  },
  '4': {
    'eStaticM': 15,
    'eStaticSource': 'MODEL_DEFAULT',
    'currentBaselineM': 15,
  },
};

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  // Tall surface so every list row and the bottom button stay on-screen
  // (ListView builds lazily — off-screen rows would not be findable).
  void useTallSurface(WidgetTester tester) {
    tester.view.physicalSize = const Size(1170, 2532);
    tester.view.devicePixelRatio = 3.0;
    addTearDown(tester.view.reset);
  }

  testWidgets('renders baseline card, sorted rows and all four source badges',
      (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      makeTracker('1', '00956906000fba16'),
      makeTracker('2', '00956906000fba3f'),
      makeTracker('3', '00956906000fb98e'),
      makeTracker('4', '00956906000fb9c4'),
    ]);

    useTallSurface(tester);
    await tester.pumpWidget(
      _host(calibrationRepo, devicesRepo),
    );
    await tester.pumpAndSettle();

    // Baseline card: model constant 15 m (the same "15" also renders on the
    // MODEL_DEFAULT row).
    expect(find.byKey(const Key('calibration-baseline-card')), findsOneWidget);
    expect(find.text('15'), findsNWidgets(2));
    expect(find.text('型号基准'), findsAtLeastNWidgets(1));

    // Device list header with the farm count.
    expect(find.text('我的设备（4）'), findsOneWidget);
    expect(find.text('按误差从小到大'), findsOneWidget);

    // Four-state badges: one per row.
    expect(find.byKey(const Key('calibration-row-badge-1')), findsOneWidget);
    expect(find.byKey(const Key('calibration-row-badge-2')), findsOneWidget);
    expect(find.byKey(const Key('calibration-row-badge-3')), findsOneWidget);
    expect(find.byKey(const Key('calibration-row-badge-4')), findsOneWidget);
    expect(find.text('会话标定'), findsOneWidget);
    expect(find.text('标定点'), findsOneWidget);
    expect(find.text('P6'), findsOneWidget);
    expect(find.text('型号基准'), findsNWidgets(2)); // baseline card + row 4

    // Sorted ascending: first visible row is the 8.5 m (P6) device.
    expect(find.text('8.5'), findsOneWidget);
    expect(find.text('9.9'), findsOneWidget);
    expect(find.text('12'), findsOneWidget);

    // Last calibration summary renders for the session device.
    expect(find.textContaining('上次标定'), findsOneWidget);
    expect(find.textContaining('从未标定'), findsNWidgets(3));

    // Start-session primary button + hint.
    expect(
        find.byKey(const Key('calibration-start-session-btn')), findsOneWidget);
    expect(find.text('开始新标定会话'), findsOneWidget);
  });

  testWidgets('row tap opens the device calibration detail (Task 15 flow)',
      (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      makeTracker('1', '00956906000fba16'),
    ]);

    useTallSurface(tester);
    await tester.pumpWidget(_host(calibrationRepo, devicesRepo));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('calibration-device-row-1')));
    // Fixed pumps: the detail page loads the quality layers in a notifier.
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    // Task 15: rows lead to the M4 tuning page; starting a session stays
    // on the primary button below.
    expect(
        find.byKey(const Key('page-calibration-device-detail')),
        findsOneWidget);
    expect(find.text('预警误差调节 · DEV-1 · GPS定位器 0fba16'), findsOneWidget);
    expect(find.byKey(const Key('page-calibration-anchor')), findsNothing);
  });

  testWidgets('start button opens the device picker sheet (Task 14 flow)',
      (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      makeTracker('1', '00956906000fba16'),
      makeTracker('2', '00956906000fba3f'),
    ]);

    useTallSurface(tester);
    await tester.pumpWidget(_host(calibrationRepo, devicesRepo));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('calibration-start-session-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(find.byKey(const Key('calibration-device-sheet')), findsOneWidget);
    expect(find.text('选择要标定的设备'), findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-device-1')), findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-device-2')), findsOneWidget);
  });

  testWidgets('empty device list renders the empty state with baseline card',
      (tester) async {
    final calibrationRepo = FakeCalibrationRepository();
    final devicesRepo = FakeDevicesRepository(devices: []);

    useTallSurface(tester);
    await tester.pumpWidget(_host(calibrationRepo, devicesRepo));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('calibration-baseline-card')), findsOneWidget);
    expect(find.text('我的设备（0）'), findsOneWidget);
    expect(find.byKey(const Key('calibration-device-empty')), findsOneWidget);
    expect(find.text('当前牧场暂无定位设备'), findsOneWidget);
    expect(find.byKey(const Key('calibration-start-session-btn')),
        findsOneWidget);
  });
}
