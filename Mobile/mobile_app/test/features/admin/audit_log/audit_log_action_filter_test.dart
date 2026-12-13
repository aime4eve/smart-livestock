import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/presentation/audit_log_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #107: the audit-log filter dropdown must offer exactly the action
// values the backend audit writers actually persist (grep
// `auditLogRepository.save` across smart-livestock-server). The previous
// fictional values (TENANT_CREATED / USER_CREATED / API_KEY_* ...) matched
// no record, while real values were unfilterable.
void main() {
  // Source of truth: action literals passed to AuditLogRepository.save by
  // backend audit writers (services listed in docs; see audit_log_page.dart
  // comment on auditLogActionOptions).
  const backendActions = <String>[
    'TENANT_STATUS_CHANGED',
    'TENANT_DELETED',
    'TENANT_RESTORED',
    'AUTH_CONTEXT_SWITCHED',
    'USER_LOGIN_IDENTIFIER_CHANGED',
    'DEVICE_TENANT_TRANSFERRED',
    'DATA_EXPORT_REQUESTED',
    'DATA_EXPORT_REQUEST_DENIED',
    'DATA_EXPORT_DELIVERED',
    'DATA_EXPORT_CLEANED',
    'PLATFORM_DISPLAY_SETTINGS_UPDATED',
    'SUBSCRIPTION_HEALTH_SETTINGS_UPDATED',
    'DATAGEN_CONTROL_CHANGED',
    'DATAGEN_DATA_CLEARED',
    'TB_DEVICE_PROVISIONED',
    'TB_DEVICE_IMPORTED',
    'DEVICEHUB_DEVICE_PROVISIONED',
    'DEVICEHUB_DEVICES_IMPORTED',
    'DEVICE_PROFILE_RULE_CREATED',
    'DEVICE_PROFILE_RULE_UPDATED',
    'DEVICE_PROFILE_RULE_DELETED',
    'PILOT_LICENSE_GRANT',
    'PILOT_LICENSE_REJECTED',
  ];

  test('action filter options mirror backend-written audit actions (#107)', () {
    expect(AuditLogPage.auditLogActionOptions, unorderedEquals(backendActions));
    expect(AuditLogPage.auditLogActionOptions.length, 23);
  });

  testWidgets('page still builds with filter bar intact (#107)', (tester) async {
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(const ProviderScope(
      child: MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: AuditLogPage(),
      ),
    ));
    // Finite pumps: the list keeps a loading spinner animating.
    await tester.pump();
    await tester.pump(const Duration(seconds: 1));
    expect(find.byKey(const Key('audit-log-filter-action')), findsOneWidget);
  });
}
