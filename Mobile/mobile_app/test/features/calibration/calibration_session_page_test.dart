import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_session_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_calibration_repositories.dart';

CalibrationSessionDetail _detailOf(Map<String, dynamic> json) =>
    CalibrationSessionDetail.fromJson(json);

/// Fixed-step pump helper — deliberately NOT pumpAndSettle: the page owns a
/// 30 s periodic polling timer, which under the fake clock would keep
/// scheduling frames forever and never settle.
Future<void> _settle(WidgetTester tester) async {
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 400));
}

/// Pushes the M2 page over a dummy M1 stand-in so the manual-abandon pop
/// (back to the overview) is observable.
Future<void> _pushSessionPage(
  WidgetTester tester,
  FakeCalibrationRepository repo,
  CalibrationSessionDetail session, {
  double? beforeEM,
  bool readOnly = false,
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        calibrationRepositoryProvider.overrideWithValue(repo),
      ],
      child: const MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(key: Key('dummy-m1'), body: Text('M1-stand-in')),
      ),
    ),
  );
  final nav = tester.state<NavigatorState>(find.byType(Navigator));
  unawaited(nav.push(MaterialPageRoute<void>(
    builder: (_) => CalibrationSessionPage(
      device: makeTracker('1', '00956906000fba16'),
      session: session,
      beforeEM: beforeEM,
      readOnly: readOnly,
    ),
  )));
  await _settle(tester);
  await _settle(tester);
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    // TODO #28: the terminal verdicts (abandon/finish) drop the deviceId→
    // sessionId entry mapping (SharedPreferences) — the mock keeps the
    // channel call synchronous under the fake async env.
    SharedPreferences.setMockInitialValues({});
    // Unroutable loopback tiles — the test must never touch the network
    // (trajectory-sheet test precedent for map widget tests).
    debugTileProviderOverride = SmartTileProvider(
      mbtilesProviders: const [],
      onlineUrl: 'http://127.0.0.1:1/{z}/{x}/{y}.png',
      onlineIsGcj02: false,
    );
  });

  tearDown(() {
    debugTileProviderOverride = null;
  });

  testWidgets('in-progress session renders map, progress ring, warning card',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(
        id: 101,
        frameCount: 8,
        basisLat: 28.22803,
        basisLng: 112.94002,
        anchorDistanceM: 4,
      ),
    ];

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 8)),
      beforeEM: 93.9,
    );

    // App bar title with EUI tail + in-progress badge.
    expect(find.text('正在标定 · DEV-1（0fba16）'), findsOneWidget);
    expect(find.byKey(const Key('calibration-session-badge')), findsOneWidget);

    // Map stack (anchor pin, basis ring, legend) rendered from the tile
    // override — read-only status map.
    expect(find.byKey(const Key('calibration-anchor-map')), findsOneWidget);
    expect(find.byKey(const Key('calibration-anchor-pin')), findsOneWidget);
    expect(find.byKey(const Key('calibration-basis-ring')), findsOneWidget);
    expect(find.byKey(const Key('calibration-map-legend')), findsOneWidget);
    expect(find.text('锚点（手机定位）'), findsOneWidget);
    expect(find.text('锚点 50 m 看护圈'), findsOneWidget);

    // Progress card: ring + status lines.
    expect(find.byKey(const Key('calibration-progress-ring')), findsOneWidget);
    expect(find.text('8/20'), findsOneWidget);
    expect(find.text('采集良好 · 请保持设备不动'), findsOneWidget);
    expect(find.text('已收集 8 帧 · 建议至少 20 帧'), findsOneWidget);
    expect(find.textContaining('进行 '), findsOneWidget);
    expect(find.textContaining('帧群中心距锚点 4 m'), findsOneWidget);

    // Abandon warning card + button.
    expect(find.byKey(const Key('calibration-abort-warning')), findsOneWidget);
    expect(find.text('⚠ 若设备离开看护圈，会话自动作废'), findsOneWidget);
    expect(find.byKey(const Key('calibration-abort-btn')), findsOneWidget);
  });

  testWidgets('frame cluster beyond 50 m renders the out-of-range line',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(
        id: 101,
        frameCount: 2,
        anchorDistanceM: 63.4,
      ),
    ];

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 2)),
    );

    expect(
      find.byKey(const Key('calibration-distance-out-of-range')),
      findsOneWidget,
    );
    expect(find.textContaining('已超出看护圈'), findsOneWidget);
  });

  testWidgets('ABANDONED session renders the voided view with the reason',
      (tester) async {
    final repo = FakeCalibrationRepository();
    final abandoned = calibrationSessionJson(
      id: 101,
      frameCount: 3,
      status: 'ABANDONED',
      abortReason: 'LEFT_ANCHOR_RADIUS',
      endedAt: '2026-12-19T08:12:00Z',
    );
    repo.sessionDetailQueue = [abandoned];

    await _pushSessionPage(tester, repo, _detailOf(abandoned));

    // Voided view: icon, title, left-circle reason copy, back button.
    expect(find.byKey(const Key('calibration-session-abandoned')),
        findsOneWidget);
    expect(find.text('会话已作废'), findsOneWidget);
    expect(find.text('设备离开了锚点 50 m 看护圈，会话自动作废'), findsOneWidget);
    expect(find.byKey(const Key('calibration-abandoned-back-btn')),
        findsOneWidget);
    // No live view chrome on the voided state.
    expect(find.byKey(const Key('calibration-abort-btn')), findsNothing);
    expect(find.byKey(const Key('calibration-anchor-map')), findsNothing);

    // Back button pops to the M1 stand-in.
    await tester.tap(find.byKey(const Key('calibration-abandoned-back-btn')));
    await _settle(tester);
    expect(find.text('M1-stand-in'), findsOneWidget);
  });

  testWidgets('abandon flow: confirm dialog → POST → back to M1',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.abandonedSession = calibrationSessionJson(
      id: 101,
      frameCount: 8,
      status: 'ABANDONED',
      abortReason: 'MANUAL',
    );
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 8),
    ];

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 8)),
    );

    // Open the confirm dialog.
    await tester.tap(find.byKey(const Key('calibration-abort-btn')));
    await _settle(tester);
    expect(find.byKey(const Key('calibration-abort-confirm-dialog')),
        findsOneWidget);
    expect(find.text('放弃本次标定？'), findsOneWidget);
    expect(find.text('已收集的 8 帧将作废，不影响已有标定结果。'), findsOneWidget);

    // Cancel keeps the session alive (no API call).
    await tester.tap(find.byKey(const Key('calibration-abort-cancel-btn')));
    await _settle(tester);
    expect(repo.abandonCallCount, 0);
    expect(find.byKey(const Key('page-calibration-session')), findsOneWidget);

    // Confirm → POST abandon → pop back to the M1 stand-in.
    await tester.tap(find.byKey(const Key('calibration-abort-btn')));
    await _settle(tester);
    await tester.tap(find.byKey(const Key('calibration-abort-confirm-btn')));
    await _settle(tester);
    await _settle(tester);

    expect(repo.abandonCallCount, 1);
    expect(find.text('M1-stand-in'), findsOneWidget);
    expect(find.byKey(const Key('page-calibration-session')), findsNothing);
  });

  testWidgets('30 s polling refreshes the live stats', (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 8, anchorDistanceM: 4),
      calibrationSessionJson(id: 101, frameCount: 12, anchorDistanceM: 5),
    ];

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 8)),
    );
    expect(find.text('8/20'), findsOneWidget);

    // Advance past the poll interval — the timer fires one refresh.
    await tester.pump(kCalibrationPollInterval + const Duration(seconds: 1));
    await tester.pump(const Duration(milliseconds: 400));

    expect(repo.loadSessionCallCount, greaterThanOrEqualTo(2));
    expect(find.text('12/20'), findsOneWidget);
  });

  testWidgets('polling stops once the session reached the ABANDONED verdict',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 8),
      calibrationSessionJson(
        id: 101,
        frameCount: 8,
        status: 'ABANDONED',
        abortReason: 'SESSION_TIMEOUT',
      ),
    ];

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 8)),
    );
    expect(find.byKey(const Key('calibration-session-live')), findsOneWidget);

    // First tick flips the state to ABANDONED and cancels the timer.
    await tester.pump(kCalibrationPollInterval + const Duration(seconds: 1));
    await tester.pump(const Duration(milliseconds: 400));
    expect(find.text('会话已作废'), findsOneWidget);

    final callsAfterVerdict = repo.loadSessionCallCount;
    // A second interval must NOT hit the API again.
    await tester.pump(kCalibrationPollInterval * 2);
    expect(repo.loadSessionCallCount, callsAfterVerdict);
  });

  testWidgets('finish button hidden below 20 frames, shown at 20+',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 8),
    ];

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 8)),
    );

    expect(find.byKey(const Key('calibration-finish-btn')), findsNothing);

    // Poll crosses the backend quality gate (≥20 frames) — button appears.
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 21, anchorDistanceM: 4),
    ];
    await tester.pump(kCalibrationPollInterval + const Duration(seconds: 1));
    await tester.pump(const Duration(milliseconds: 400));

    expect(find.byKey(const Key('calibration-finish-btn')), findsOneWidget);
    expect(find.text('完成标定'), findsOneWidget);
  });

  testWidgets('finish COMPLETED routes to M3 with the before snapshot',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 21, anchorDistanceM: 4),
    ];
    repo.finishedSession = calibrationSessionJson(
      id: 101,
      frameCount: 28,
      status: 'COMPLETED',
      eP90M: 9.9,
      endedAt: '2026-12-19T12:00:00Z',
    );

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 21)),
      beforeEM: 93.9,
    );

    await tester.tap(find.byKey(const Key('calibration-finish-btn')));
    await _settle(tester);
    await _settle(tester);

    expect(repo.finishCallCount, 1);
    // M3 completed view replaced the session page.
    expect(find.byKey(const Key('page-calibration-session')), findsNothing);
    expect(find.byKey(const Key('calibration-result-completed')),
        findsOneWidget);
    expect(find.text('标定完成 · DEV-1（0fba16）'), findsOneWidget);
    // Hero + compare card driven by the finish payload and the snapshot.
    expect(find.byKey(const Key('calibration-result-ep90')), findsOneWidget);
    expect(find.text('9.9'), findsOneWidget);
    expect(find.byKey(const Key('calibration-before-after')), findsOneWidget);
    expect(find.text('原 E（历史估算）'), findsOneWidget);
    expect(find.byKey(const Key('calibration-compare-old-value')),
        findsOneWidget);
    expect(find.text('93.9 m'), findsOneWidget);
    expect(find.text('9.9 m'), findsWidgets);
    // Apply button sits below the fold on the 600 px test surface —
    // scroll it into view before tapping.
    await tester.scrollUntilVisible(
      find.byKey(const Key('calibration-apply-btn')),
      200,
      scrollable: find.descendant(
        of: find.byKey(const Key('page-calibration-result')),
        matching: find.byType(Scrollable),
      ).first,
    );
    await _settle(tester);
    // Apply closes back to the M1 stand-in.
    await tester.tap(find.byKey(const Key('calibration-apply-btn')));
    await _settle(tester);
    expect(find.text('M1-stand-in'), findsOneWidget);
  });

  testWidgets('finish INSUFFICIENT routes to the amber retry state',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 20, anchorDistanceM: 4),
    ];
    repo.finishedSession = calibrationSessionJson(
      id: 101,
      frameCount: 12,
      status: 'INSUFFICIENT',
      endedAt: '2026-12-19T12:00:00Z',
    );

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 20)),
    );

    await tester.tap(find.byKey(const Key('calibration-finish-btn')));
    await _settle(tester);
    await _settle(tester);

    expect(find.byKey(const Key('calibration-result-insufficient')),
        findsOneWidget);
    expect(find.text('帧数不足，未能完成标定'), findsOneWidget);
    expect(find.textContaining('仅收集 12 帧'), findsOneWidget);
    // Retry pops back to M1.
    await tester.tap(
        find.byKey(const Key('calibration-insufficient-retry-btn')));
    await _settle(tester);
    expect(find.text('M1-stand-in'), findsOneWidget);
  });

  testWidgets('finish 409 with an ABANDONED verdict renders the voided view',
      (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 20, anchorDistanceM: 4),
      // Re-GET after the 409: the lazy ruling voided it meanwhile.
      calibrationSessionJson(
        id: 101,
        frameCount: 20,
        status: 'ABANDONED',
        abortReason: 'LEFT_ANCHOR_RADIUS',
        endedAt: '2026-12-19T11:00:00Z',
      ),
    ];
    repo.finishError = const ConflictException(
      message: '仅进行中且未离圈的标定会话可以结束',
    );

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 20)),
    );

    await tester.tap(find.byKey(const Key('calibration-finish-btn')));
    await _settle(tester);
    await _settle(tester);

    expect(repo.finishCallCount, 1);
    // The voided view renders in place (no M3 navigation, no snackbar).
    expect(find.byKey(const Key('calibration-session-abandoned')),
        findsOneWidget);
    expect(find.text('设备离开了锚点 50 m 看护圈，会话自动作废'), findsOneWidget);
    expect(find.byKey(const Key('page-calibration-result')), findsNothing);
  });

  testWidgets('TODO #28 read-only: live view renders but the abandon button '
      'is hidden', (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(
        id: 101,
        frameCount: 8,
        basisLat: 28.22803,
        basisLng: 112.94002,
        anchorDistanceM: 4,
      ),
    ];

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 8)),
      readOnly: true,
    );

    // Everything of the live view stays: map, ring, warning card, badge.
    expect(find.byKey(const Key('page-calibration-session')), findsOneWidget);
    expect(find.byKey(const Key('calibration-session-badge')), findsOneWidget);
    expect(find.byKey(const Key('calibration-anchor-map')), findsOneWidget);
    expect(find.byKey(const Key('calibration-progress-ring')), findsOneWidget);
    expect(find.text('8/20'), findsOneWidget);
    expect(find.byKey(const Key('calibration-abort-warning')), findsOneWidget);
    // Below the gate: no finish button either.
    expect(find.byKey(const Key('calibration-finish-btn')), findsNothing);
    // The read-only difference: no manual abandon button.
    expect(find.byKey(const Key('calibration-abort-btn')), findsNothing);
  });

  testWidgets('TODO #28 read-only entry works from the placeholder: polling '
      'fetches live stats into the view', (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 9, anchorDistanceM: 3),
    ];

    // The M1 row tap builds the page from the local id map — the placeholder
    // carries only ids (zero anchor, epoch-less start), the controller GET
    // fills every rendered figure.
    await _pushSessionPage(
      tester,
      repo,
      calibrationReadOnlySessionPlaceholder(sessionId: '101', deviceId: '1'),
      readOnly: true,
    );

    expect(repo.loadSessionCallCount, greaterThanOrEqualTo(1));
    expect(find.text('9/20'), findsOneWidget);
    expect(find.byKey(const Key('calibration-abort-btn')), findsNothing);

    // The 30 s poll keeps working in read-only mode too.
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 14, anchorDistanceM: 4),
    ];
    await tester.pump(kCalibrationPollInterval + const Duration(seconds: 1));
    await tester.pump(const Duration(milliseconds: 400));
    expect(find.text('14/20'), findsOneWidget);
  });

  testWidgets('TODO #28 read-only: finish stays available at 20+ frames and '
      'routes to M3', (tester) async {
    final repo = FakeCalibrationRepository();
    repo.sessionDetailQueue = [
      calibrationSessionJson(id: 101, frameCount: 22, anchorDistanceM: 4),
    ];
    repo.finishedSession = calibrationSessionJson(
      id: 101,
      frameCount: 28,
      status: 'COMPLETED',
      eP90M: 9.9,
      endedAt: '2026-12-19T12:00:00Z',
    );

    await _pushSessionPage(
      tester,
      repo,
      _detailOf(calibrationSessionJson(id: 101, frameCount: 22)),
      readOnly: true,
    );

    // QA can finish from the read-only entry (no before-snapshot — the M3
    // card falls back to the model baseline label).
    expect(find.byKey(const Key('calibration-finish-btn')), findsOneWidget);
    expect(find.byKey(const Key('calibration-abort-btn')), findsNothing);

    await tester.tap(find.byKey(const Key('calibration-finish-btn')));
    await _settle(tester);
    await _settle(tester);

    expect(repo.finishCallCount, 1);
    expect(find.byKey(const Key('page-calibration-session')), findsNothing);
    expect(find.byKey(const Key('calibration-result-completed')),
        findsOneWidget);
    // No snapshot: the before/after card labels the old value as the model
    // baseline instead of a historical estimate.
    expect(find.text('原 E（型号基准）'), findsOneWidget);
  });
}
