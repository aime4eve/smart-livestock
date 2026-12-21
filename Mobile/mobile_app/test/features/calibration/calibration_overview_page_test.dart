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

// One device per A3 lifecycle state (Task 15: the M1 list renders the
// four-state badge from the devices-list triple, not quality rows). The
// quality fixture below only feeds the M4 detail page the row taps into.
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

  testWidgets('renders baseline card, A3 lifecycle badges and pending-first '
      'order with zero per-device quality calls', (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      // Row order after the pending-first sort: invalidated (12-10) →
      // expired (11-01) → missing (never) → valid.
      makeTracker(
        '4',
        '00956906000fb9c4',
        calibrationStatus: 'INVALIDATED',
        lastSessionAt: '2026-12-10T09:30:00Z',
        eStaticSource: 'MODEL_DEFAULT',
      ),
      makeTracker(
        '3',
        '00956906000fb98e',
        calibrationStatus: 'EXPIRED',
        lastSessionAt: '2026-11-01T10:00:00Z',
        eStaticSource: 'MODEL_DEFAULT',
      ),
      makeTracker(
        '2',
        '00956906000fba3f',
        calibrationStatus: 'MISSING',
        eStaticSource: 'MODEL_DEFAULT',
      ),
      makeTracker(
        '1',
        '00956906000fba16',
        calibrationStatus: 'VALID',
        lastSessionAt: '2026-12-18T20:12:00Z',
        eStaticSource: 'CALIBRATION_SESSION',
      ),
    ]);

    useTallSurface(tester);
    await tester.pumpWidget(
      _host(calibrationRepo, devicesRepo),
    );
    await tester.pumpAndSettle();

    // Legacy-item A3 closure: the list itself issues no per-device quality
    // requests (the deep fetch only happens after a row tap opens the M4
    // page, which this test never does).
    expect(calibrationRepo.loadCallCount, 0);

    // Baseline card: the 15 m constant renders once — rows carry no numeric
    // E metric any more.
    expect(find.byKey(const Key('calibration-baseline-card')), findsOneWidget);
    expect(find.text('15'), findsOneWidget);
    expect(find.text('型号基准'), findsAtLeastNWidgets(1));

    // Device list header with the farm count + the new sort caption.
    expect(find.text('我的设备（4）'), findsOneWidget);
    expect(find.text('待标定在前'), findsOneWidget);

    // Four-state lifecycle badges, one per row (T14 badge component).
    expect(find.byKey(const Key('calibration-badge-invalidated')),
        findsOneWidget);
    expect(find.byKey(const Key('calibration-badge-expired')), findsOneWidget);
    expect(find.byKey(const Key('calibration-badge-missing')), findsOneWidget);
    expect(find.byKey(const Key('calibration-badge-valid')), findsOneWidget);
    expect(find.text('标定已失效'), findsOneWidget);
    expect(find.text('标定已过期'), findsOneWidget);
    expect(find.text('未标定'), findsOneWidget);
    expect(find.text('标定有效'), findsOneWidget);

    // Source badges (A3 eStaticSource): session badge on the valid row,
    // model badge on the three degraded rows.
    expect(find.byKey(const Key('calibration-row-badge-4')), findsOneWidget);
    expect(find.text('会话标定'), findsOneWidget);
    expect(find.text('型号基准'), findsNWidgets(4)); // baseline card + 3 rows

    // Subtitles: recalibration hint on the two degraded rows, plain history
    // on the valid one, never-calibrated on the missing one.
    expect(find.textContaining('建议重新标定'), findsNWidgets(2));
    expect(find.textContaining('上次标定'), findsNWidgets(3));
    expect(find.textContaining('从未标定'), findsOneWidget);

    // Start-session primary button + hint.
    expect(
        find.byKey(const Key('calibration-start-session-btn')), findsOneWidget);
    expect(find.text('开始新标定会话'), findsOneWidget);
  });

  testWidgets('row tap opens the device calibration detail (M4 page)',
      (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      makeTracker(
        '1',
        '00956906000fba16',
        calibrationStatus: 'VALID',
        lastSessionAt: '2026-12-18T20:12:00Z',
        eStaticSource: 'CALIBRATION_SESSION',
      ),
    ]);

    useTallSurface(tester);
    await tester.pumpWidget(_host(calibrationRepo, devicesRepo));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('calibration-device-row-1')));
    // Fixed pumps: the detail page loads the quality layers in a notifier.
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(
        find.byKey(const Key('page-calibration-device-detail')),
        findsOneWidget);
    expect(find.text('预警误差调节 · DEV-1 · GPS定位器 0fba16'), findsOneWidget);
    expect(find.byKey(const Key('page-calibration-anchor')), findsNothing);
  });

  testWidgets('start button opens the picker with lifecycle badges — '
      'invalidated devices stay selectable for recalibration', (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      makeTracker(
        '1',
        '00956906000fba16',
        calibrationStatus: 'VALID',
        lastSessionAt: '2026-12-18T20:12:00Z',
        eStaticSource: 'CALIBRATION_SESSION',
      ),
      makeTracker(
        '4',
        '00956906000fb9c4',
        calibrationStatus: 'INVALIDATED',
        lastSessionAt: '2026-12-10T09:30:00Z',
        eStaticSource: 'MODEL_DEFAULT',
      ),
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
    expect(find.byKey(const Key('calibration-sheet-device-4')), findsOneWidget);
    // The invalidated entry carries its red badge (重标定引导 at pick time);
    // scoped to the sheet — the list row behind it renders the same badge.
    expect(
      find.descendant(
        of: find.byKey(const Key('calibration-device-sheet')),
        matching: find.byKey(const Key('calibration-badge-invalidated')),
      ),
      findsOneWidget,
    );
  });

  testWidgets('#27 picker search: EUI tail filter hits, clear restores all',
      (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      makeTracker(
        '1',
        '00956906000fba16',
        calibrationStatus: 'VALID',
        lastSessionAt: '2026-12-18T20:12:00Z',
        eStaticSource: 'CALIBRATION_SESSION',
      ),
      makeTracker(
        '4',
        '00956906000fb9c4',
        calibrationStatus: 'INVALIDATED',
        lastSessionAt: '2026-12-10T09:30:00Z',
        eStaticSource: 'MODEL_DEFAULT',
      ),
    ]);

    useTallSurface(tester);
    await tester.pumpWidget(_host(calibrationRepo, devicesRepo));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('calibration-start-session-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    // Full list before filtering.
    expect(find.byKey(const Key('calibration-sheet-device-1')), findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-device-4')), findsOneWidget);

    // EUI-discipline input: last 6 chars of the target device only.
    await tester.enterText(
        find.byKey(const Key('calibration-device-search')), '0fb9c4');
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('calibration-sheet-device-4')), findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-device-1')), findsNothing);

    // Name substring also matches.
    await tester.enterText(
        find.byKey(const Key('calibration-device-search')), 'DEV-1');
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('calibration-sheet-device-1')), findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-device-4')), findsNothing);

    // No match → dedicated empty hint, no rows.
    await tester.enterText(
        find.byKey(const Key('calibration-device-search')), 'zzzz');
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('calibration-device-search-empty')),
        findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-device-1')), findsNothing);

    // Clear restores the unfiltered list.
    await tester.tap(
        find.byKey(const Key('calibration-device-search-clear')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('calibration-sheet-device-1')), findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-device-4')), findsOneWidget);
    expect(find.byKey(const Key('calibration-device-search-empty')),
        findsNothing);
  });

  testWidgets('#30 picker flags a device with an IN_PROGRESS session with the '
      'amber session-active badge — others stay clean', (tester) async {
    final calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice,
    );
    final devicesRepo = FakeDevicesRepository(devices: [
      makeTracker(
        '1',
        '00956906000fba16',
        calibrationStatus: 'VALID',
        lastSessionAt: '2026-12-18T20:12:00Z',
        eStaticSource: 'CALIBRATION_SESSION',
      ),
      // TODO #30 subject: never-calibrated (MISSING) but a session is
      // running right now — the exact state the create gate would 409.
      makeTracker(
        '2',
        '00956906000fba3f',
        calibrationStatus: 'MISSING',
        eStaticSource: 'MODEL_DEFAULT',
        hasActiveSession: true,
      ),
    ]);

    useTallSurface(tester);
    await tester.pumpWidget(_host(calibrationRepo, devicesRepo));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('calibration-start-session-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    // Amber badge exactly once, inside the sheet, on the flagged row only.
    expect(find.text('会话进行中'), findsOneWidget);
    final sheet = find.byKey(const Key('calibration-device-sheet'));
    expect(
      find.descendant(
        of: sheet,
        matching: find.byKey(const Key('calibration-sheet-session-active')),
      ),
      findsOneWidget,
    );
    // The badge sits on device 2's row, not on the clean valid row.
    final flaggedRow = find.ancestor(
      of: find.byKey(const Key('calibration-sheet-session-active')),
      matching: find.byKey(const Key('calibration-sheet-device-2')),
    );
    expect(flaggedRow, findsOneWidget);
    expect(
      find.descendant(
        of: find.byKey(const Key('calibration-sheet-device-1')),
        matching: find.text('会话进行中'),
      ),
      findsNothing,
    );

    // The flag does not leak into the M1 list behind the sheet: the M1 row
    // for device 2 carries no session-active badge (picker-scoped change).
    expect(
      find.descendant(
        of: find.byKey(const Key('calibration-device-row-2')),
        matching: find.byKey(const Key('calibration-sheet-session-active')),
      ),
      findsNothing,
    );

    // Search narrows to the flagged row and the badge survives the filter.
    await tester.enterText(
        find.byKey(const Key('calibration-device-search')), '0fba3f');
    await tester.pumpAndSettle();
    expect(find.text('会话进行中'), findsOneWidget);
    expect(find.byKey(const Key('calibration-sheet-session-active')),
        findsOneWidget);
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
