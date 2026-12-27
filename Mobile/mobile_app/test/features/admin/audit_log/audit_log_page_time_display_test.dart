import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/data/audit_log_api_repository.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/domain/audit_log_models.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/presentation/audit_log_controller.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/presentation/audit_log_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #169: the audit-log list leaked the raw UTC occurredAt string
// (e.g. 2026-12-20T17:03:02.122426Z) and the expanded detail rows carried
// hardcoded Chinese labels. The time column must render through the shared
// time entry point in the active presentation timezone (fixed here via the
// user override), falling back to the raw string when unparseable; the
// detail labels must come from the localization bundle.

AuditLogEntry _entry({
  required int id,
  required String occurredAt,
  Map<String, dynamic>? details,
}) {
  return AuditLogEntry(
    id: id,
    eventId: 'evt-$id',
    eventType: 'AUTH',
    tenantId: '1',
    userId: '1',
    action: 'TENANT_STATUS_CHANGED',
    details: details,
    occurredAt: occurredAt,
  );
}

class _FakeAuditLogRepository extends AuditLogApiRepository {
  _FakeAuditLogRepository(this.entries);

  final List<AuditLogEntry> entries;

  @override
  Future<AuditLogListResult> load({
    int page = 1,
    int pageSize = 20,
    String? tenantId,
    String? userId,
    String? action,
    String? startTime,
    String? endTime,
  }) async {
    return AuditLogListResult(
      items: entries,
      page: page,
      pageSize: pageSize,
      total: entries.length,
    );
  }
}

Future<void> _pumpPage(
  WidgetTester tester, {
  required Locale locale,
  required List<AuditLogEntry> entries,
}) async {
  await tester.pumpWidget(ProviderScope(
    overrides: [
      auditLogRepositoryProvider
          .overrideWithValue(_FakeAuditLogRepository(entries)),
    ],
    child: MaterialApp(
      locale: locale,
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: const AuditLogPage(),
    ),
  ));
  await tester.pumpAndSettle();
}

void main() {
  setUp(() {
    // Fixed UTC+8 so the expected local wall clock is deterministic
    // regardless of the machine running the tests.
    setUserOverrideOffsetMinutes(480);
  });

  tearDown(() {
    setUserOverrideOffsetMinutes(null);
  });

  testWidgets('时间列把 UTC occurredAt 换算成活跃时区显示，无法解析时回显原串 (#169)',
      (tester) async {
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await _pumpPage(
      tester,
      locale: const Locale('zh'),
      entries: [
        _entry(id: 1, occurredAt: '2026-12-20T17:03:02.122426Z'),
        _entry(id: 2, occurredAt: 'not-a-time'),
      ],
    );

    // 17:03 UTC + 480min → 2026-12-21 01:03 local.
    expect(find.text('2026-12-21 01:03'), findsOneWidget);
    // Unparseable input falls back to the raw API string.
    expect(find.text('not-a-time'), findsOneWidget);
  });

  testWidgets('英文界面展开记录后详情标签为 Event ID / Event Type / Details (#169)',
      (tester) async {
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await _pumpPage(
      tester,
      locale: const Locale('en'),
      entries: [
        _entry(id: 1, occurredAt: '2026-12-20T17:03:02.122426Z', details: {
          'from': 'ACTIVE',
          'to': 'SUSPENDED',
        }),
      ],
    );

    await tester.tap(find.text('2026-12-21 01:03'));
    await tester.pumpAndSettle();

    expect(find.text('Event ID'), findsOneWidget);
    expect(find.text('Event Type'), findsOneWidget);
    expect(find.text('Details'), findsOneWidget);
    expect(find.text('事件ID'), findsNothing);
    expect(find.text('事件类型'), findsNothing);
    expect(find.text('详情'), findsNothing);
  });
}
