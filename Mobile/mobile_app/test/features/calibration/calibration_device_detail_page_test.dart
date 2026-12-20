import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_device_detail_page.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_device_quality_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'fake_calibration_repositories.dart';

const _validationError = ValidationException(
  message: '调节值超出护栏区间：合法范围 4.95 – 19.8 米',
);

Map<String, dynamic> _qualityJson({
  double? eStaticM = 9.9,
  double? currentBaselineM = 9.9,
  Map<String, dynamic>? threshold,
}) =>
    {
      'eStaticM': eStaticM,
      'eStaticSource': 'CALIBRATION_SESSION',
      'eP95M': 39.5,
      'confidence': 'HIGH',
      'lastSession': <String, dynamic>{},
      'threshold':
          threshold ?? <String, dynamic>{},
      'currentBaselineM': currentBaselineM,
    };

/// Active override, still inside the guardrail (M4 happy path).
Map<String, dynamic> _validOverrideJson() => _qualityJson(
      threshold: {
        'overrideM': 12.4,
        'overrideValid': true,
        'guardrailMinM': 4.95,
        'guardrailMaxM': 19.8,
      },
    );

/// Override left outside the new guardrail after a recalibration (B4).
Map<String, dynamic> _staleOverrideJson() => _qualityJson(
      currentBaselineM: 9.9,
      threshold: {
        'overrideM': 30.0,
        'overrideValid': false,
        'guardrailMinM': 4.95,
        'guardrailMaxM': 19.8,
      },
    );

Future<ProviderContainer> _pumpDetail(
  WidgetTester tester,
  FakeCalibrationRepository repo,
) async {
  // Tall surface: the section is a lazy ListView — save/clear buttons at
  // its tail would not build (and not be findable) on the 600 px default.
  tester.view.physicalSize = const Size(1170, 2532);
  tester.view.devicePixelRatio = 3.0;
  addTearDown(tester.view.reset);
  final container = ProviderContainer(overrides: [
    calibrationRepositoryProvider.overrideWithValue(repo),
    initialSessionProvider.overrideWithValue(
      AppSession.loggedOut.copyWith(activeFarmId: '7'),
    ),
  ]);
  await tester.pumpWidget(
    UncontrolledProviderScope(
      container: container,
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: CalibrationDeviceDetailPage(
          device: makeTracker('1', '00956906000fba16'),
        ),
      ),
    ),
  );
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 400));
  return container;
}

void main() {
  testWidgets('renders effective threshold card, slider rails and preview',
      (tester) async {
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _validOverrideJson()},
    );
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    // AppBar per the M4 prototype.
    expect(find.text('预警误差调节 · DEV-1 · GPS定位器 0fba16'), findsOneWidget);

    // Effective threshold card: display baseline + source badge + rails.
    expect(find.byKey(const Key('calibration-effective-threshold-card')),
        findsOneWidget);
    expect(find.text('当前生效阈值'), findsOneWidget);
    // currentBaselineM folds the valid override in (12.4, backend figure).
    expect(find.byKey(const Key('calibration-effective-threshold-value')),
        findsOneWidget);
    // One-decimal display rounding of the 4.95 lower rail (shared
    // calibration_format semantics).
    expect(find.text('调节范围：5.0 – 19.8 m（标定值 × 0.5 – × 2.0）'),
        findsOneWidget);

    // Slider card: threshold value + rails + hint.
    expect(find.byKey(const Key('guardrail-slider')), findsOneWidget);
    expect(find.byKey(const Key('guardrail-slider-min-label')), findsOneWidget);
    expect(find.byKey(const Key('guardrail-slider-max-label')), findsOneWidget);
    expect(find.text('5.0 m（更灵敏）'), findsOneWidget);
    expect(find.text('19.8 m（更安静）'), findsOneWidget);

    // Sensitivity preview ruler bound to the slider value.
    expect(find.byKey(const Key('threshold-ruler')), findsOneWidget);
    expect(find.text('暂不告警'), findsOneWidget);
    expect(find.text('出栏告警'), findsOneWidget);

    // Save is idle (no draft yet) — disabled until the rancher drags.
    expect(
      tester
          .widget<FilledButton>(
              find.byKey(const Key('calibration-save-override-btn')))
          .onPressed,
      isNull,
    );
  });

  testWidgets('P3: an active override names the currently effective value, '
      'not the "default"', (tester) async {
    // Walkthrough 2026-12-21: with override=12.4 valid over baseline 9.9 the
    // old hint read "默认 9.9 m" off the folded baseline — misleading, since
    // 9.9 is neither the default nor the effective value. The override-active
    // path must speak of the currently effective value (the override).
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _validOverrideJson()},
    );
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    expect(
      find.text('当前生效 12.4 m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。'),
      findsOneWidget,
    );
    expect(find.textContaining('默认 9.9 m'), findsNothing);
  });

  testWidgets('P3: without an override the hint keeps the default wording',
      (tester) async {
    // Pure baseline (no threshold object): "默认 {baseline} m" stays exact.
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _qualityJson(currentBaselineM: 9.9)},
    );
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    expect(
      find.text('默认 9.9 m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。'),
      findsOneWidget,
    );
    // Exact effective-wording text must stay off this path ("当前生效阈值"
    // is the always-present card title, so a substring probe would false-hit).
    expect(
      find.text('当前生效 9.9 m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。'),
      findsNothing,
    );
  });

  testWidgets('dragging the slider updates the draft and the preview ruler',
      (tester) async {
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _validOverrideJson()},
    );
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    // Drag the thumb towards the quiet end (slider spans 4.95 – 19.8 with
    // 6 px insets inside a ~800 px-wide default test surface).
    final center = tester.getCenter(find.byKey(const Key('guardrail-slider')));
    await tester.dragFrom(center, const Offset(200, 0));
    await tester.pump();

    final state =
        container.read(calibrationDeviceQualityProvider('1')).value!;
    expect(state.draftM, isNotNull);
    expect(state.draftM, greaterThan(12.4));
    // The preview ruler tick follows the draft.
    expect(
      find.byKey(const Key('threshold-ruler-tick')),
      findsOneWidget,
    );
    // Save unlocks once a draft exists.
    expect(
      tester
          .widget<FilledButton>(
              find.byKey(const Key('calibration-save-override-btn')))
          .onPressed,
      isNotNull,
    );
  });

  testWidgets('save PUTs the draft, reloads and clears it',
      (tester) async {
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _validOverrideJson()},
    );
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    final notifier =
        container.read(calibrationDeviceQualityProvider('1').notifier);
    notifier.setDraft(15.0);
    await tester.pump();

    // Reload answers with the saved override folded into the baseline.
    repo.qualityByDevice['1'] = _qualityJson(
      currentBaselineM: 15.0,
      threshold: {
        'overrideM': 15.0,
        'overrideValid': true,
        'guardrailMinM': 4.95,
        'guardrailMaxM': 19.8,
      },
    );

    await tester.tap(find.byKey(const Key('calibration-save-override-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(repo.saveOverrideCallCount, 1);
    expect(repo.savedOverrideMeters, 15.0);
    expect(repo.loadCallCount, 2); // initial + post-save re-GET
    final state =
        container.read(calibrationDeviceQualityProvider('1')).value!;
    expect(state.draftM, isNull);
    expect(state.busy, isFalse);
    expect(find.text('调节已保存'), findsOneWidget);
    // ZCode D1: once an active override exists, the clear entry appears
    // next to save so the rancher can revert without dragging back.
    expect(find.byKey(const Key('calibration-clear-override-btn')),
        findsOneWidget);
  });

  testWidgets('PUT 400 snaps the slider back and surfaces the message',
      (tester) async {
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _validOverrideJson()},
    );
    repo.saveOverrideError = _validationError;
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    final notifier =
        container.read(calibrationDeviceQualityProvider('1').notifier);
    notifier.setDraft(30.0); // beyond the 19.8 guardrail
    await tester.pump();

    await tester.tap(find.byKey(const Key('calibration-save-override-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(repo.saveOverrideCallCount, 1);
    // Draft dropped → the slider re-derives the last effective value.
    final state =
        container.read(calibrationDeviceQualityProvider('1')).value!;
    expect(state.draftM, isNull);
    expect(state.busy, isFalse);
    expect(state.resolvedSliderM(state.quality!), closeTo(12.4, 0.01));
    // The localized backend message reaches the snackbar.
    expect(find.textContaining('调节值超出护栏区间'), findsOneWidget);
  });

  testWidgets('stale override greys the slider and offers the clear action',
      (tester) async {
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _staleOverrideJson()},
    );
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    // Stale warning + clear button; save disabled; slider disabled.
    expect(find.byKey(const Key('calibration-stale-warning')), findsOneWidget);
    expect(find.text('调节已失效（设备误差已更新），请重新设置'), findsOneWidget);
    expect(find.byKey(const Key('calibration-clear-stale-btn')),
        findsOneWidget);
    expect(
      tester
          .widget<FilledButton>(
              find.byKey(const Key('calibration-save-override-btn')))
          .onPressed,
      isNull,
    );
    expect(
      tester
          .widget<Slider>(find.byType(Slider))
          .onChanged,
      isNull,
    );

    // Clear → DELETE → re-GET answers the pure-E baseline; slider re-derives.
    repo.qualityByDevice['1'] = _qualityJson(currentBaselineM: 9.9);
    await tester.tap(find.byKey(const Key('calibration-clear-stale-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(repo.clearOverrideCallCount, 1);
    expect(repo.loadCallCount, 2);
    final state =
        container.read(calibrationDeviceQualityProvider('1')).value!;
    // Fresh fixture carries no threshold object — the override is gone and
    // the slider re-derives from the pure E baseline.
    expect(state.quality!.threshold, isNull);
    expect(state.resolvedSliderM(state.quality!), closeTo(9.9, 0.01));
    expect(find.byKey(const Key('calibration-stale-warning')), findsNothing);
    expect(find.text('调节已清除'), findsOneWidget);
  });

  testWidgets('no quality row degrades to the not-available notice',
      (tester) async {
    final repo = FakeCalibrationRepository();
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    // Missing fixture = quality 404 (device not on this farm): the page
    // keeps the not-available notice, not a retry-forever error state.
    expect(find.byKey(const Key('calibration-detail-no-quality')),
        findsOneWidget);
    expect(find.byKey(const Key('guardrail-slider')), findsNothing);
  });

  testWidgets('active override offers clear; clearing reverts to baseline',
      (tester) async {
    final repo = FakeCalibrationRepository(
      qualityByDevice: {'1': _validOverrideJson()},
    );
    final container = await _pumpDetail(tester, repo);
    addTearDown(container.dispose);

    // D1: an active override shows the secondary outlined clear next to
    // save; the stale-clear button stays out of the active path.
    expect(find.byKey(const Key('calibration-clear-override-btn')),
        findsOneWidget);
    expect(find.text('清除调节'), findsOneWidget);
    expect(find.byKey(const Key('calibration-clear-stale-btn')), findsNothing);
    expect(find.byKey(const Key('calibration-stale-warning')), findsNothing);

    // Clear → DELETE → re-GET answers the pure-E baseline; the slider falls
    // back to it and the "cleared" feedback shows (shared clear flow).
    repo.qualityByDevice['1'] = _qualityJson(currentBaselineM: 9.9);
    await tester.tap(find.byKey(const Key('calibration-clear-override-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(repo.clearOverrideCallCount, 1);
    expect(repo.loadCallCount, 2); // initial + post-clear re-GET
    final state =
        container.read(calibrationDeviceQualityProvider('1')).value!;
    expect(state.quality!.threshold, isNull);
    expect(state.resolvedSliderM(state.quality!), closeTo(9.9, 0.01));
    expect(find.text('调节已清除'), findsOneWidget);
    expect(find.byKey(const Key('calibration-clear-override-btn')),
        findsNothing);
  });
}
