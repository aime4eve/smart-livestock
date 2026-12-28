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
//
// Issue #169: this hand-copied list still needs MANUAL sync against the
// backend audit writers on every change — there is no single backend
// constant to import. Note: DATAGEN_CONTROL_CHANGED / DATAGEN_DATA_CLEARED
// are EVENT TYPES, not actions, and must stay out of the action list.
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
    'TB_DEVICE_PROVISIONED',
    'TB_DEVICE_IMPORTED',
    'DEVICEHUB_DEVICE_PROVISIONED',
    'DEVICEHUB_DEVICES_IMPORTED',
    'DEVICE_PROFILE_RULE_CREATED',
    'DEVICE_PROFILE_RULE_UPDATED',
    'DEVICE_PROFILE_RULE_DELETED',
    'CALIBRATION_INVALIDATED',
    'CALIBRATION_TRUST_START_SET',
    'INSTALLATION_FORCED',
    'PILOT_LICENSE_GRANT',
    'PILOT_LICENSE_REJECTED',
    // Datagen console operation types (issue #169).
    'START',
    'STOP',
    'UPDATE_DEVICES',
    'UPDATE_RULES',
    'CLEAR_DATA',
  ];

  test('action filter options mirror backend-written audit actions (#107)', () {
    expect(AuditLogPage.auditLogActionOptions, unorderedEquals(backendActions));
    expect(AuditLogPage.auditLogActionOptions.length, 29);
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

  // Issue #123: showDateRangePicker returns local midnight for BOTH ends.
  // Serializing the end day's midnight straight to UTC produced a zero-width
  // window for single-day picks (start == end → backend returned 0 rows) and
  // dropped the final picked day from multi-day ranges. The end bound must
  // be the last instant of the picked local day.
  group('endOfDayFilterUtc (#123)', () {
    test('single-day pick yields a strictly positive-width window', () {
      final day = DateTime(2026, 12, 20); // local midnight from the picker
      final startIso = day.toUtc().toIso8601String();
      final endIso = AuditLogPage.endOfDayFilterUtc(day);
      final start = DateTime.parse(startIso);
      final end = DateTime.parse(endIso);
      expect(end.isAfter(start), isTrue,
          reason: 'single-day range must not be a zero-width window');
      expect(end.difference(start).inHours, greaterThan(22));
      expect(end.difference(start).inHours, lessThan(25));
    });

    test('end bound is the last microsecond of the picked day', () {
      // TZ-robust assertions (CI runners may be UTC; the dev Mac is CST):
      // the bound must land on 23:59:59.999999 of the picked LOCAL day,
      // not at the day's midnight.
      final endIso = AuditLogPage.endOfDayFilterUtc(DateTime(2026, 12, 20));
      expect(endIso.endsWith('59.999999Z'), isTrue,
          reason: 'must serialize the full microsecond precision');
      final localEnd = DateTime.parse(endIso).toLocal();
      expect(localEnd.year, 2026);
      expect(localEnd.month, 12);
      expect(localEnd.day, 20);
      expect(localEnd.hour, 23);
      expect(localEnd.minute, 59);
      expect(localEnd.second, 59);
    });
  });
}
