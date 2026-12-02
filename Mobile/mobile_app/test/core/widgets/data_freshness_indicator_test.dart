import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/widgets/data_freshness_indicator.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #30: the freshness strip shows the client REFRESH wall clock, so it
// must use the dataRefreshedAt key ("刷新于") — not dataUpdatedAt ("数据更新于"),
// which stands for the device data time.
void main() {
  Widget wrap(Locale locale, PreferredSizeWidget child) => MaterialApp(
        locale: locale,
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          appBar: AppBar(bottom: child),
          body: const SizedBox.shrink(),
        ),
      );

  testWidgets('zh renders 刷新于 (dataRefreshedAt), not 数据更新于', (tester) async {
    await tester.pumpWidget(wrap(
      const Locale('zh'),
      DataFreshnessIndicator(refreshedAt: DateTime(2026, 11, 26, 17, 21, 57)),
    ));
    await tester.pump();

    expect(find.textContaining('刷新于'), findsOneWidget);
    expect(find.textContaining('数据更新于'), findsNothing);
    expect(find.textContaining('17:21:57'), findsOneWidget);
  });

  testWidgets('en renders Refreshed at', (tester) async {
    await tester.pumpWidget(wrap(
      const Locale('en'),
      DataFreshnessIndicator(refreshedAt: DateTime(2026, 11, 26, 17, 21, 57)),
    ));
    await tester.pump();

    expect(find.textContaining('Refreshed at'), findsOneWidget);
    expect(find.textContaining('Updated at'), findsNothing);
  });

  testWidgets('hidden until first refresh completes', (tester) async {
    await tester.pumpWidget(wrap(
      const Locale('zh'),
      const DataFreshnessIndicator(refreshedAt: null),
    ));
    await tester.pump();

    expect(find.textContaining('刷新于'), findsNothing);
  });
}
