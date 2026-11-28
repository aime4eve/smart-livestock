import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_compare_page.dart';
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
      home: ValidationComparePage(),
    ),
  );
}

ValidationSession _history() => ValidationSession(
  id: 54,
  siteFenceId: 3,
  siteFenceName: '东区 3 号栏',
  status: ValidationSessionStatus.completed,
  params: const ValidationParams(minControlledEvents: 10),
  controlledRounds: 10,
  validControlledExits: 10,
  startedAt: DateTime(2026, 11, 18, 8),
  completedAt: DateTime(2026, 11, 21, 8),
  conclusion: 'FAIL',
  summary: const ValidationSummary(detectRate: 89),
);

ValidationSession _current() => const ValidationSession(
  id: 55,
  siteFenceId: 3,
  siteFenceName: '东区 3 号栏',
  status: ValidationSessionStatus.running,
  params: ValidationParams(minControlledEvents: 10),
  controlledRounds: 8,
  validControlledExits: 7,
);

ValidationCompareResult _compare() => ValidationCompareResult(
  sessionIdA: 54,
  sessionIdB: 55,
  conclusionA: 'FAIL',
  conclusionB: 'FAIL',
  conclusionChanged: false,
  metrics: [
    for (final key in const [
      'detectRate',
      'missRate',
      'falseAlarmRate',
      'falseAlarmsPerDay',
      'p95Latency',
      'recoveryRate',
      'typeAccuracy',
      'duplicateRate',
    ])
      ValidationMetricComparison(key: key, a: 89, b: 92, delta: 3),
  ],
);

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('compare page renders the eight metric rows and deltas', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(
          activeSession: _current(),
          sessions: [_history(), _current()],
          compareValue: _compare(),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(
      find.byKey(const Key('fence-validation-compare-scroll')),
      findsOneWidget,
    );
    expect(find.byKey(const Key('compare-pick-a')), findsOneWidget);
    expect(find.byKey(const Key('compare-pick-b')), findsOneWidget);
    expect(find.byKey(const Key('compare-conclusion-flow')), findsOneWidget);
    expect(find.byKey(const Key('compare-metric-table')), findsOneWidget);
    for (final key in const [
      'detectRate',
      'missRate',
      'falseAlarmRate',
      'falseAlarmsPerDay',
      'p95Latency',
      'recoveryRate',
      'typeAccuracy',
      'duplicateRate',
    ]) {
      expect(find.byKey(Key('compare-row-$key')), findsOneWidget);
    }
    expect(find.text('+3pt'), findsWidgets);
    expect(find.text('未通过'), findsWidgets);
  });

  testWidgets(
    'compare page shows an empty state with fewer than two sessions',
    (tester) async {
      tester.view.physicalSize = const Size(390, 844);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.reset);

      await tester.pumpWidget(_host(FakeFenceValidationRepository()));
      await tester.pumpAndSettle();

      expect(
        find.byKey(const Key('fence-validation-compare-empty')),
        findsOneWidget,
      );
      expect(find.byKey(const Key('compare-metric-table')), findsNothing);
    },
  );
}
