import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/widgets/usage_progress_bar.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #168: the unlimited quota label was hardcoded Chinese ('无限制').
// It must come from the gateTypeNone localization key so the English UI
// shows "Unlimited".

Future<void> _pumpBar(WidgetTester tester, {required Locale locale}) async {
  await tester.pumpWidget(MaterialApp(
    locale: locale,
    localizationsDelegates: AppLocalizations.localizationsDelegates,
    supportedLocales: AppLocalizations.supportedLocales,
    home: const Scaffold(
      body: Padding(
        padding: EdgeInsets.all(16),
        child: UsageProgressBar(current: 3, limit: 0, label: 'Livestock'),
      ),
    ),
  ));
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('英文界面不限额显示 Unlimited，且不出现写死的中文', (tester) async {
    await _pumpBar(tester, locale: const Locale('en'));

    expect(find.text('Unlimited'), findsOneWidget);
    expect(find.text('无限制'), findsNothing);
  });

  testWidgets('中文界面不限额显示 无限制', (tester) async {
    await _pumpBar(tester, locale: const Locale('zh'));

    expect(find.text('无限制'), findsOneWidget);
  });
}
