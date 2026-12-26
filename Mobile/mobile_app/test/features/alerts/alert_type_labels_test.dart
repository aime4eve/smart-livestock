import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_type_labels.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/alert_card.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// The full backend alert type set (plan T10 guard, issue #154). A new
/// backend type without a label breaks these tests instead of leaking the
/// raw enum code into the UI.
const backendAlertTypes = <String>[
  'FENCE_BREACH',
  'FENCE_APPROACH',
  'ZONE_APPROACH',
  'TEMPERATURE_ABNORMAL',
  'DIGESTIVE_ABNORMAL',
  'ESTRUS',
  'EPIDEMIC',
  'AI_ANOMALY',
  'DEVICE_TAMPER',
  'DEVICE_LOW_BATTERY',
  'DEVICE_OFFLINE',
  'LINK_QUALITY',
  'OUTLIER',
  'RETURN_HOME',
  'DEVICE_CLOCK_ABNORMAL',
  'CALVING_WARNING',
];

void main() {
  Future<AppLocalizations> pumpL10n(WidgetTester tester, Locale locale) async {
    late AppLocalizations captured;
    await tester.pumpWidget(MaterialApp(
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      locale: locale,
      home: Builder(
        builder: (context) {
          captured = AppLocalizations.of(context)!;
          return const SizedBox.shrink();
        },
      ),
    ));
    return captured;
  }

  testWidgets('alertTypeLabel covers all 16 backend types in Chinese',
      (tester) async {
    final l10n = await pumpL10n(tester, const Locale('zh'));

    for (final type in backendAlertTypes) {
      final label = alertTypeLabel(l10n, type);
      expect(label, isNotEmpty, reason: 'zh label missing for $type');
      expect(label, isNot(type),
          reason: 'zh label for $type fell back to the raw code');
    }
  });

  testWidgets('alertTypeLabel covers all 16 backend types in English',
      (tester) async {
    final l10n = await pumpL10n(tester, const Locale('en'));

    for (final type in backendAlertTypes) {
      final label = alertTypeLabel(l10n, type);
      expect(label, isNotEmpty, reason: 'en label missing for $type');
      expect(label, isNot(type),
          reason: 'en label for $type fell back to the raw code');
    }
  });

  testWidgets('ranch alert card never renders a raw type code, including '
      'the four new presence/device types', (tester) async {
    // L10n.instance (used by the ranch card, no BuildContext) defaults to zh.
    for (final type in backendAlertTypes) {
      await tester.pumpWidget(MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        locale: const Locale('zh'),
        home: Scaffold(
          body: AlertCard(
            alert: RanchAlertData(
              id: 'a-1',
              type: type,
              severity: 'WARNING',
              status: 'ACTIVE',
              message: 'payload message',
            ),
          ),
        ),
      ));
      await tester.pump();

      expect(find.text(type), findsNothing,
          reason: 'ranch card leaked the raw type code for $type');
      // The rendered label must be some non-empty localized text.
      expect(find.textContaining('payload message'), findsOneWidget);
    }
  });
}
