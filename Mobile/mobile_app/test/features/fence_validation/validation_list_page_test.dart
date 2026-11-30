import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_list_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'fake_fence_validation_repository.dart';

Widget _host(FakeFenceValidationRepository repository) {
  return ProviderScope(
    overrides: [
      initialSessionProvider.overrideWithValue(
        const AppSession.authenticated(
          role: UserRole.owner,
          accessToken: 'test-token',
          activeFarmId: '7',
        ),
      ),
      fenceValidationRepositoryProvider.overrideWithValue(repository),
    ],
    child: const MaterialApp(
      locale: Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: ValidationListPage(),
    ),
  );
}

ValidationSession _activeSession() => const ValidationSession(
  id: 55,
  siteFenceId: 3,
  siteFenceName: '东区 3 号栏',
  status: ValidationSessionStatus.running,
  params: ValidationParams(minControlledEvents: 10),
  controlledRounds: 7,
  validControlledExits: 7,
);

ValidationSession _historySession() => ValidationSession(
  id: 10,
  siteFenceId: 3,
  siteFenceName: '西区 1 号栏',
  status: ValidationSessionStatus.completed,
  params: const ValidationParams(minControlledEvents: 10),
  validControlledExits: 12,
  startedAt: DateTime(2026, 11, 18),
  completedAt: DateTime(2026, 11, 21),
  conclusion: 'PASS',
);

ValidationSession _historySessionWithSummary() => ValidationSession(
  id: 11,
  siteFenceId: 3,
  siteFenceName: '东区 3 号栏',
  status: ValidationSessionStatus.completed,
  params: const ValidationParams(minControlledEvents: 10),
  validControlledExits: 10,
  startedAt: DateTime(2026, 11, 25),
  completedAt: DateTime(2026, 11, 28),
  conclusion: 'FAIL',
  summary: const ValidationSummary(
    conclusion: 'FAIL',
    detectRate: 92,
    p95LatencySeconds: 78,
    falseAlarmRate: 3.8,
  ),
);

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('empty state renders the first-run guidance', (tester) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(_host(FakeFenceValidationRepository()));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('page-fence-validation')), findsOneWidget);
    expect(find.byKey(const Key('fence-validation-empty')), findsOneWidget);
    expect(find.byKey(const Key('fence-validation-live-card')), findsNothing);
    expect(find.text('还没有验证会话'), findsOneWidget);
  });

  testWidgets('live card renders three metrics and the continue action', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(
          activeSession: _activeSession(),
          sessions: [_activeSession()],
          reportValue: const ValidationReport(
            metrics: [
              ValidationMetric(key: 'detectRate', value: 92.4),
              ValidationMetric(key: 'p95Latency', value: 78.0),
            ],
            events: [
              ValidationEvent(outcome: 'HIT'),
              ValidationEvent(outcome: 'MISS'),
            ],
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('fence-validation-live-card')), findsOneWidget);
    expect(find.text('东区 3 号栏'), findsOneWidget);
    expect(find.text('92%'), findsOneWidget);
    expect(find.text('78s'), findsOneWidget);
    expect(find.text('1'), findsOneWidget);
    expect(find.byKey(const Key('fence-validation-continue')), findsOneWidget);
    expect(find.text('进行中'), findsOneWidget);
  });

  testWidgets('history list renders verdict, date range and events', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(FakeFenceValidationRepository(sessions: [_historySession()])),
    );
    await tester.pumpAndSettle();

    expect(
      find.byKey(const Key('fence-validation-history-10')),
      findsOneWidget,
    );
    expect(find.text('西区 1 号栏'), findsOneWidget);
    expect(find.text('通过'), findsOneWidget);
    expect(find.textContaining('11-18'), findsOneWidget);
    expect(find.textContaining('12/10'), findsOneWidget);
  });

  testWidgets('history row prefers the frozen headline metrics', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(sessions: [_historySessionWithSummary()]),
      ),
    );
    await tester.pumpAndSettle();

    // Summary metrics replace the event-count fallback (spec §8.3 screen 2).
    expect(find.textContaining('检出 92%'), findsOneWidget);
    expect(find.textContaining('P95 78s'), findsOneWidget);
    expect(find.textContaining('误报 3.8%'), findsOneWidget);
    expect(find.textContaining('10/10'), findsNothing);
  });
}
