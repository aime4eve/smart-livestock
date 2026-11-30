// Widget test for the fence-validation guide page (issue #28 wrap-up):
// renders the four stages, the eight metric cards and the FAQ accordion.
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_guide_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

Widget _host() {
  return const MaterialApp(
    locale: Locale('zh'),
    localizationsDelegates: AppLocalizations.localizationsDelegates,
    supportedLocales: AppLocalizations.supportedLocales,
    home: ValidationGuidePage(),
  );
}

void main() {
  testWidgets('guide renders four stages, eight metric cards and the dock', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 6000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(_host());
    await tester.pumpAndSettle();

    expect(
      find.byKey(const Key('fence-validation-guide-scroll')),
      findsOneWidget,
    );
    expect(
      find.byKey(const Key('fence-validation-guide-hero')),
      findsOneWidget,
    );
    expect(
      find.byKey(const Key('fence-validation-guide-flow')),
      findsOneWidget,
    );
    expect(find.text('就绪检查'), findsOneWidget);
    expect(find.text('受控验证'), findsOneWidget);
    expect(find.text('自然观察'), findsOneWidget);
    expect(find.text('验证报告'), findsOneWidget);

    for (final key in const [
      'detectRate',
      'missRate',
      'falseAlarmRate',
      'falseAlarmsPerDay',
      'p95Latency',
      'recoveryRate',
      'typeAccuracy',
      'duplicateRate',
    ]) {
      expect(
        find.byKey(Key('fence-validation-guide-metric-$key')),
        findsOneWidget,
      );
    }

    expect(
      find.byKey(const Key('fence-validation-guide-dock')),
      findsOneWidget,
    );
    expect(find.text('返回列表，开始验证'), findsOneWidget);
  });

  testWidgets('faq starts with the first answer expanded and toggles', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 6000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(_host());
    await tester.pumpAndSettle();

    // First question expanded by default: its answer text is visible.
    expect(find.textContaining('上一轮告警'), findsOneWidget);

    // Tap the second question: its answer expands, the first collapses.
    await tester.tap(find.byKey(const Key('fence-validation-guide-faq-q-1')));
    await tester.pumpAndSettle();

    expect(find.textContaining('长按该事件'), findsOneWidget);
    expect(find.textContaining('上一轮告警'), findsNothing);

    // Tap again: collapses.
    await tester.tap(find.byKey(const Key('fence-validation-guide-faq-q-1')));
    await tester.pumpAndSettle();
    expect(find.textContaining('长按该事件'), findsNothing);
  });
}
