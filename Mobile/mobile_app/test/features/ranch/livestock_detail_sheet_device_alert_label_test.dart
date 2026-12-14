import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/livestock_detail_sheet.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// GitLab #101: the health card's device-state line leaked the raw enum
/// (DEVICE_OFFLINE) into the livestock detail sheet, untranslated in both
/// locales. The primaryAlert switch must map the device alert types the
/// backend puts there onto localized labels.
void main() {
  // Fixed-device markers covering every device enum the backend can emit
  // into primaryAlert (ranch overview LivestockMarker.primaryAlert).
  for (final (primaryAlert, String zhLabel, String enLabel)
      in const [
        ('DEVICE_OFFLINE', '离线', 'Offline'),
        ('DEVICE_TAMPER', '设备拆卸', 'Device Tamper'),
        ('DEVICE_LOW_BATTERY', '低电量', 'Low Battery'),
        ('DEVICE_CLOCK_ABNORMAL', '设备时钟异常', 'Device Clock Abnormal'),
      ]) {
    testWidgets(
      '健康状态卡设备状态位随语言翻译：$primaryAlert → $zhLabel/$enLabel',
      (tester) async {
        Future<void> pumpWithLocale(WidgetTester tester, Locale locale) async {
          final marker = RanchLivestockMarker(
            livestockId: 'L1',
            livestockCode: 'NLN-001',
            latitude: 28.0,
            longitude: 112.0,
            healthStatus: 'NORMAL',
            primaryAlert: primaryAlert,
          );
          await tester.pumpWidget(
            ProviderScope(
              overrides: [
                initialSessionProvider.overrideWithValue(
                  const AppSession.authenticated(
                    role: UserRole.owner,
                    accessToken: 'test-token',
                    activeFarmId: 'F1',
                  ),
                ),
              ],
              child: MaterialApp(
                locale: locale,
                localizationsDelegates: AppLocalizations.localizationsDelegates,
                supportedLocales: AppLocalizations.supportedLocales,
                home: Scaffold(
                  body: Align(
                    alignment: Alignment.bottomCenter,
                    child: LivestockDetailSheet(marker: marker),
                  ),
                ),
              ),
            ),
          );
          for (var i = 0; i < 6; i++) {
            await tester.pump(const Duration(milliseconds: 100));
          }
        }

        final client = MockClient(
          (req) async => http.Response(
            jsonEncode({'code': 'OK', 'data': const {}}),
            200,
            headers: {'content-type': 'application/json; charset=utf-8'},
          ),
        );

        await http.runWithClient(() async {
          await pumpWithLocale(tester, const Locale('zh'));
          // Localized label renders, no raw enum leaks.
          expect(find.text(zhLabel), findsOneWidget);
          expect(find.text(primaryAlert), findsNothing);

          await pumpWithLocale(tester, const Locale('en'));
          expect(find.text(enLabel), findsOneWidget);
          expect(find.text(primaryAlert), findsNothing);
        }, () => client);
      },
    );
  }
}
