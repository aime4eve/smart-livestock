import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

RanchFenceData _fence(String id, String name) => RanchFenceData(
      id: id,
      name: name,
      active: true,
      type: 'polygon',
      colorValue: 0xFF000000,
      points: const [],
      areaHectares: 1,
      livestockCount: 0,
      version: 1,
    );

void main() {
  Future<(AppLocalizations, BuildContext)> pumpL10n(WidgetTester tester) async {
    late (AppLocalizations, BuildContext) captured;
    await tester.pumpWidget(MaterialApp(
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      locale: const Locale('zh'),
      home: Builder(
        builder: (context) {
          captured =
              (AppLocalizations.of(context)!, context);
          return const SizedBox.shrink();
        },
      ),
    ));
    return captured;
  }

  testWidgets('criticalAlertLabel maps temperature alerts to 体温异常', (tester) async {
    final (l10n, _) = await pumpL10n(tester);

    expect(criticalAlertLabel('TEMPERATURE_ABNORMAL', l10n), '体温异常');
    expect(criticalAlertLabel('FEVER', l10n), '发热');
    expect(criticalAlertLabel('DIGESTIVE_ABNORMAL', l10n), l10n.ranchAlertTypeDigestive);
    expect(criticalAlertLabel('ESTRUS', l10n), l10n.ranchAlertTypeEstrus);
    expect(criticalAlertLabel('CALVING_WARNING', l10n), l10n.ranchAlertTypeCalving);
    expect(criticalAlertLabel('EPIDEMIC', l10n), l10n.ranchAlertTypeEpidemic);
  });

  testWidgets('criticalAlertLabel returns null for unmapped codes', (tester) async {
    final (l10n, _) = await pumpL10n(tester);

    // Unmapped codes must fall back upstream, never leak the raw enum (#6).
    expect(criticalAlertLabel('FENCE_BREACH', l10n), isNull);
    expect(criticalAlertLabel('AI_ANOMALY', l10n), isNull);
  });

  test('fenceNameFor resolves by id and tolerates missing ids', () {
    final fences = [_fence('f-1', 'HKT 围栏'), _fence('f-2', '北栏')];

    expect(fenceNameFor(fences, 'f-2'), '北栏');
    expect(fenceNameFor(fences, 'missing'), isNull);
    expect(fenceNameFor(fences, null), isNull);
    expect(fenceNameFor(fences, ''), isNull);
  });
}
