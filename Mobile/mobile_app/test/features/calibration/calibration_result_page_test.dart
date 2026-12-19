import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_result_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'fake_calibration_repositories.dart';

Map<String, dynamic> _qualityJson({
  double eStaticM = 12.5,
  double? currentBaselineM = 12.5,
  Map<String, dynamic>? threshold,
}) =>
    {
      'eStaticM': eStaticM,
      'eStaticSource': 'MODEL_DEFAULT',
      'eP95M': 39.5,
      'confidence': 'LOW',
      'lastSession': <String, dynamic>{},
      'threshold': threshold ?? <String, dynamic>{},
      'currentBaselineM': currentBaselineM,
    };

/// Pushes the M3 page over a dummy M1 stand-in so the apply/retry pop is
/// observable. Fixed-step pumps: the page itself owns no timer, but the
/// notifier build + family provider need a couple of frames.
Future<void> _pushResultPage(
  WidgetTester tester,
  FakeCalibrationRepository repo, {
  required Map<String, dynamic> sessionJson,
  double? beforeEM,
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        calibrationRepositoryProvider.overrideWithValue(repo),
        initialSessionProvider.overrideWithValue(
          AppSession.loggedOut.copyWith(activeFarmId: '7'),
        ),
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
    builder: (_) => CalibrationResultPage(
      device: makeTracker('1', '00956906000fba16'),
      session: CalibrationSessionDetail.fromJson(sessionJson),
      beforeEM: beforeEM,
    ),
  )));
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 400));
}

void main() {
  testWidgets('COMPLETED renders hero, compare card, ruler, expandable note',
      (tester) async {
    final repo = FakeCalibrationRepository(
      qualityByDevice: {
        '1': _qualityJson(eStaticM: 9.9, currentBaselineM: 9.9),
      },
    );

    await _pushResultPage(
      tester,
      repo,
      beforeEM: 93.9,
      sessionJson: calibrationSessionJson(
        id: 101,
        frameCount: 28,
        status: 'COMPLETED',
        eP90M: 9.9,
        endedAt: '2026-12-19T12:00:00Z',
      ),
    );

    // Hero: label, 44 px figure, session summary badge copy.
    expect(find.text('本次会话测得静态误差（P90）'), findsOneWidget);
    expect(find.byKey(const Key('calibration-result-ep90')), findsOneWidget);
    expect(find.text('9.9'), findsOneWidget);
    expect(find.textContaining('会话标定 · 28 帧'), findsOneWidget);

    // Compare card: historical-estimate label + struck-through old value.
    expect(find.byKey(const Key('calibration-before-after')), findsOneWidget);
    expect(find.text('与前值对比'), findsOneWidget);
    expect(find.text('原 E（历史估算）'), findsOneWidget);
    expect(find.text('新 E（本次标定）'), findsOneWidget);
    expect(find.text('93.9 m'), findsOneWidget);
    expect(find.text('变化原因：原值把牛在栏内的走动算进了误差；新值只反映设备本身的定位误差。'),
        findsOneWidget);

    // Impact ruler: M3 instance ticks + zone verdicts (fresh baseline 9.9).
    expect(find.byKey(const Key('threshold-ruler')), findsOneWidget);
    expect(find.byKey(const Key('threshold-ruler-tick')), findsOneWidget);
    expect(find.text('暂不告警 · 可能是定位波动'), findsOneWidget);
    expect(find.text('确认出栏 · 发出告警'), findsOneWidget);
    expect(find.text('围栏边'), findsOneWidget);
    expect(find.text('50 m 缓冲带外'), findsOneWidget);

    // Long explanation collapses behind the toggle.
    expect(find.textContaining('固有误差'), findsNothing);
    await tester.tap(find.byKey(const Key('calibration-impact-explain-toggle')));
    await tester.pumpAndSettle();
    expect(find.textContaining('固有误差'), findsOneWidget);

    // No "save only (not applied)" — finish is already effective.
    expect(find.text('仅保存不生效'), findsNothing);
    // Apply button below the fold on the 600 px test surface — scroll to it.
    await tester.scrollUntilVisible(
      find.byKey(const Key('calibration-apply-btn')),
      200,
    );
    expect(find.byKey(const Key('calibration-apply-btn')), findsOneWidget);
  });

  testWidgets('COMPLETED without a pre-session snapshot labels the model '
      'baseline as the old value and drops the movement footnote',
      (tester) async {
    final repo = FakeCalibrationRepository();

    await _pushResultPage(
      tester,
      repo,
      beforeEM: null,
      sessionJson: calibrationSessionJson(
        id: 101,
        frameCount: 28,
        status: 'COMPLETED',
        eP90M: 9.9,
        endedAt: '2026-12-19T12:00:00Z',
      ),
    );

    expect(find.text('原 E（型号基准）'), findsOneWidget);
    expect(find.text('15 m'), findsOneWidget);
    // The in-pen-movement reason does not hold for the model constant.
    expect(find.textContaining('变化原因'), findsNothing);
  });

  testWidgets('INSUFFICIENT renders the amber retry state with the frame '
      'figures', (tester) async {
    final repo = FakeCalibrationRepository();

    await _pushResultPage(
      tester,
      repo,
      sessionJson: calibrationSessionJson(
        id: 101,
        frameCount: 12,
        status: 'INSUFFICIENT',
        endedAt: '2026-12-19T12:00:00Z',
      ),
    );

    expect(find.byKey(const Key('calibration-result-insufficient')),
        findsOneWidget);
    expect(find.text('标定未完成 · DEV-1（0fba16）'), findsOneWidget);
    expect(find.text('帧数不足，未能完成标定'), findsOneWidget);
    expect(find.textContaining('仅收集 12 帧'), findsOneWidget);
    expect(find.byKey(const Key('calibration-insufficient-retry-btn')),
        findsOneWidget);
    // No completed-view chrome.
    expect(find.byKey(const Key('calibration-result-ep90')), findsNothing);

    // Retry pops back to M1.
    await tester.tap(
        find.byKey(const Key('calibration-insufficient-retry-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));
    expect(find.text('M1-stand-in'), findsOneWidget);
  });

  testWidgets('ABANDONED verdict lands on the shared voided view',
      (tester) async {
    final repo = FakeCalibrationRepository();

    await _pushResultPage(
      tester,
      repo,
      sessionJson: calibrationSessionJson(
        id: 101,
        frameCount: 6,
        status: 'ABANDONED',
        abortReason: 'SESSION_TIMEOUT',
        endedAt: '2026-12-20T08:00:00Z',
      ),
    );

    expect(find.byKey(const Key('calibration-session-abandoned')),
        findsOneWidget);
    expect(find.text('会话已作废'), findsOneWidget);
    expect(find.text('会话超过 24 小时未完成，已自动作废'), findsOneWidget);
    expect(find.byKey(const Key('calibration-abandoned-back-btn')),
        findsOneWidget);
  });
}
