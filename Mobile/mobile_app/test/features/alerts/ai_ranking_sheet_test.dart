import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_workbench_view.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

WorkbenchItem _item(String id, String kind, String name, double score) =>
    WorkbenchItem(
      id: id,
      bucket: 'pending',
      asset: WorkbenchAsset(kind: kind, id: id, name: name, subtitle: ''),
      title: 'title $id',
      subtitle: '',
      severity: 'WARNING',
      unread: false,
      occurredAt: null,
      resolvedAt: null,
      resolvedType: null,
      reasons: const [],
      ai: WorkbenchAi(
        band: 'high',
        findingCode: 'FEVER',
        score: score,
        assessedAt: DateTime.utc(2026, 1, 2),
      ),
      actions: const [],
      targetRoute: '/ranch',
    );

Future<void> _openSheet(WidgetTester tester, List<WorkbenchItem> items) async {
  await tester.pumpWidget(MaterialApp(
    localizationsDelegates: const [AppLocalizations.delegate],
    supportedLocales: const [Locale('en'), Locale('zh')],
    home: Scaffold(
      body: Builder(
        builder: (context) => Center(
          child: TextButton(
            onPressed: () => showAiRankingSheet(context, items),
            child: const Text('OPEN'),
          ),
        ),
      ),
    ),
  ));
  await tester.tap(find.text('OPEN'));
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 300));
}

void main() {
  testWidgets('ranking sheet lists only livestock rows (issue #36)', (
    tester,
  ) async {
    final items = [
      // A fence row with a higher score — its AI view belongs to an animal
      // inside the group and must not be ranked as a standalone row.
      _item('f-1', 'fence', 'HKT 围栏', 0.95),
      _item('l-1', 'livestock', 'HKT-001', 0.90),
      _item('l-2', 'livestock', 'HKT-002', 0.42),
      _item('d-1', 'device', 'DEV-9', 0.88),
    ];

    await _openSheet(tester, items);

    expect(find.text('HKT-001'), findsOneWidget);
    expect(find.text('HKT-002'), findsOneWidget);
    expect(find.text('HKT 围栏'), findsNothing);
    expect(find.text('DEV-9'), findsNothing);
  });

  testWidgets('empty livestock ranking shows the not-ready hint', (
    tester,
  ) async {
    final items = [_item('f-1', 'fence', 'HKT 围栏', 0.95)];

    await _openSheet(tester, items);

    expect(find.text('HKT 围栏'), findsNothing);
    expect(find.byType(ListView), findsNothing);
  });
}
