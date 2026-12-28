import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/data/audit_log_api_repository.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/domain/audit_log_models.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/presentation/audit_log_controller.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/presentation/audit_log_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #169 widget-level coverage for the audit-log filter bar:
// 1. the operation-type dropdown must expose the 8 actions that were missing
//    (3 calibration/installation + 5 datagen console operations) and must no
//    longer offer the DATAGEN_* entries, which are event types, not actions;
// 2. once a date range is picked, a clear entry must appear; clearing resets
//    the label without re-querying, and the next query carries no time bounds.

class _CapturingAuditLogRepository extends AuditLogApiRepository {
  final List<({String? action, String? startTime, String? endTime})> calls =
      <({String? action, String? startTime, String? endTime})>[];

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
    calls.add((action: action, startTime: startTime, endTime: endTime));
    return const AuditLogListResult(items: [], page: 1, pageSize: 20, total: 0);
  }
}

Future<_CapturingAuditLogRepository> _pumpPage(
  WidgetTester tester, {
  required Locale locale,
  Size viewport = const Size(1600, 900),
}) async {
  tester.view.physicalSize = viewport;
  tester.view.devicePixelRatio = 1.0;
  addTearDown(tester.view.reset);
  final repo = _CapturingAuditLogRepository();
  await tester.pumpWidget(ProviderScope(
    overrides: [
      auditLogRepositoryProvider.overrideWithValue(repo),
    ],
    child: MaterialApp(
      locale: locale,
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: const AuditLogPage(),
    ),
  ));
  await tester.pumpAndSettle();
  return repo;
}

void main() {
  // The dropdown menu renders one row per option (30 rows ≈ 1450px), so the
  // viewport must be tall enough for every menu item to build and be found
  // without scrolling.
  const tallViewport = Size(1200, 1600);

  testWidgets('操作类型下拉补 8 个动作项，且不再包含 DATAGEN_* 两个事件类型 (#169)',
      (tester) async {
    await _pumpPage(tester, locale: const Locale('zh'), viewport: tallViewport);

    await tester.tap(find.byKey(const Key('audit-log-filter-action')));
    await tester.pumpAndSettle();

    const added = <String>[
      'CALIBRATION_INVALIDATED',
      'CALIBRATION_TRUST_START_SET',
      'INSTALLATION_FORCED',
      'START',
      'STOP',
      'UPDATE_DEVICES',
      'UPDATE_RULES',
      'CLEAR_DATA',
    ];
    for (final action in added) {
      expect(find.text(action), findsOneWidget, reason: '$action 应出现在下拉中');
    }
    // Removed on purpose: these are event types, never written as actions.
    expect(find.text('DATAGEN_CONTROL_CHANGED'), findsNothing);
    expect(find.text('DATAGEN_DATA_CLEARED'), findsNothing);

    // A new option is actually selectable: tapping it updates the field.
    await tester.tap(find.text('CALIBRATION_INVALIDATED'));
    await tester.pumpAndSettle();
    expect(find.text('CALIBRATION_INVALIDATED'), findsOneWidget);
  });

  testWidgets('选范围后出现清除入口，清除回到「选择范围」且不自动重查，再查询参数为空 (#169)',
      (tester) async {
    final repo = await _pumpPage(tester, locale: const Locale('zh'));

    // No range picked yet → no clear entry.
    expect(find.byKey(const Key('audit-log-clear-range')), findsNothing);

    // Pick a two-day range through the real date-range picker (portrait
    // viewport keeps the picker on the single-month layout).
    await tester.tap(find.text('选择范围'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('15'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('16'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('保存'));
    await tester.pumpAndSettle();

    expect(find.text('2026-12-15 ~ 2026-12-16'), findsOneWidget);
    expect(find.byKey(const Key('audit-log-clear-range')), findsOneWidget);

    // Clearing only resets the state — no repository call must fire.
    final callsBeforeClear = repo.calls.length;
    await tester.tap(find.byKey(const Key('audit-log-clear-range')));
    await tester.pumpAndSettle();
    expect(find.text('选择范围'), findsOneWidget);
    expect(find.byKey(const Key('audit-log-clear-range')), findsNothing);
    expect(repo.calls.length, callsBeforeClear, reason: '清除不自动重新查询');

    // The next query must carry no time bounds after the range was cleared.
    await tester.tap(find.text('查询'));
    await tester.pumpAndSettle();
    expect(repo.calls, hasLength(callsBeforeClear + 1));
    final last = repo.calls.last;
    expect(last.action, isNull);
    expect(last.startTime, isNull);
    expect(last.endTime, isNull);
  });
}
