import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_delete_dialog.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

void main() {
  testWidgets('delete dialog warns that validation sessions will be aborted',
      (tester) async {
    FenceDeleteAlertsChoice? captured;

    await tester.pumpWidget(MaterialApp(
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      locale: const Locale('zh'),
      home: Scaffold(
        body: Builder(
          builder: (context) => Center(
            child: FilledButton(
              onPressed: () async {
                captured = await showFenceDeleteConfirmDialog(
                  context,
                  fenceName: '轨迹围栏 11-26o',
                );
              },
              child: const Text('open'),
            ),
          ),
        ),
      ),
    ));

    await tester.tap(find.text('open'));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('fence-delete-validation-warning')),
        findsOneWidget);
    expect(find.text('该围栏关联的进行中验证会话将被自动中止，历史记录保留。'),
        findsOneWidget);

    await tester.tap(find.byKey(const Key('fence-delete-confirm')));
    await tester.pumpAndSettle();

    expect(captured, FenceDeleteAlertsChoice.keep);
  });
}
