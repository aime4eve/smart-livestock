import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_detail_page.dart';
import 'package:hkt_livestock_agentic/features/livestock/data/map_api_repository.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'fake_fence_validation_repository.dart';

class _FakeMapRepository extends MapApiRepository {
  const _FakeMapRepository();

  @override
  Future<List<GpsPoint>> loadTrajectory(String livestockId) async {
    return const [
      GpsPoint(
        lat: 28.0,
        lng: 112.0,
        timestamp: '2026-11-25T14:02:31Z',
        livestockId: '11',
      ),
      GpsPoint(
        lat: 28.001,
        lng: 112.001,
        timestamp: '2026-11-25T14:03:05Z',
        livestockId: '11',
      ),
    ];
  }
}

Widget _host(FakeFenceValidationRepository repository, {int sessionId = 55}) {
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
      fenceValidationMapRepositoryProvider.overrideWithValue(
        const _FakeMapRepository(),
      ),
    ],
    child: MaterialApp(
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: ValidationDetailPage(sessionId: sessionId),
    ),
  );
}

ValidationSession _session({
  ValidationSessionStatus status = ValidationSessionStatus.completed,
}) {
  return ValidationSession(
    id: 55,
    siteFenceId: 3,
    siteFenceName: '东区 3 号栏',
    status: status,
    params: const ValidationParams(minControlledEvents: 10),
    controlledRounds: 10,
    validControlledExits: 10,
    startedAt: DateTime.utc(2026, 11, 25, 8),
    completedAt: status == ValidationSessionStatus.completed
        ? DateTime.utc(2026, 11, 28, 8)
        : null,
    conclusion: 'FAIL',
  );
}

ValidationReport _fullReport() {
  return ValidationReport(
    metrics: const [
      ValidationMetric(
        key: 'detectRate',
        value: 92,
        threshold: 95,
        unit: 'PERCENT',
        met: false,
      ),
      ValidationMetric(
        key: 'missRate',
        value: 8,
        unit: 'PERCENT',
        direction: 'REFERENCE',
      ),
      ValidationMetric(
        key: 'falseAlarmRate',
        value: 3.8,
        threshold: 5,
        unit: 'PERCENT',
        met: true,
      ),
      ValidationMetric(
        key: 'falseAlarmsPerDay',
        value: 2.4,
        threshold: 2,
        unit: 'COUNT_PER_DAY',
        met: false,
      ),
      ValidationMetric(
        key: 'p95Latency',
        value: 78,
        threshold: 90,
        unit: 'SECONDS',
        met: true,
      ),
      ValidationMetric(
        key: 'recoveryRate',
        value: 88,
        threshold: 90,
        unit: 'PERCENT',
        met: false,
        insufficientSample: true,
      ),
      ValidationMetric(
        key: 'typeAccuracy',
        value: 100,
        threshold: 95,
        unit: 'PERCENT',
        met: true,
      ),
      ValidationMetric(
        key: 'duplicateRate',
        value: 1.2,
        threshold: 10,
        unit: 'PERCENT',
        met: true,
      ),
    ],
    events: [
      ValidationEvent(
        id: 9001,
        occurredAt: DateTime.utc(2026, 11, 25, 14, 2, 31),
        round: 7,
        livestockId: 11,
        kind: 'EXIT',
        outcome: 'HIT',
        matchedAlertType: 'FENCE_BREACH',
        latencySeconds: 34,
        reviewVerdict: 'TRUE',
      ),
      ValidationEvent(
        id: 9002,
        occurredAt: DateTime.utc(2026, 11, 25, 14, 12),
        round: 8,
        livestockId: 12,
        kind: 'EXIT',
        outcome: 'MISS',
      ),
      ValidationEvent(
        id: 9003,
        occurredAt: DateTime.utc(2026, 11, 25, 14, 20),
        round: 8,
        livestockId: 11,
        kind: 'RETURN',
        outcome: 'HIT',
        latencySeconds: 35,
      ),
    ],
    conclusion: 'FAIL',
    participants: const [
      ValidationParticipant(livestockId: 11, livestockCode: 'COW-011'),
      ValidationParticipant(livestockId: 12, livestockCode: 'COW-012'),
    ],
    failed: const [
      ValidationFailedMetric(
        key: 'detectRate',
        actual: 92,
        threshold: 95,
        direction: 'GTE',
      ),
      ValidationFailedMetric(
        key: 'falseAlarmsPerDay',
        actual: 2.4,
        threshold: 2,
        direction: 'LTE',
      ),
    ],
    window: ValidationWindow(
      startedAt: DateTime.utc(2026, 11, 25, 8),
      controlledEndedAt: DateTime.utc(2026, 11, 26, 8),
      naturalStartedAt: DateTime.utc(2026, 11, 26, 8),
      completedAt: DateTime.utc(2026, 11, 28, 8),
    ),
    datagenExcluded: 2,
    fromSnapshot: true,
  );
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('report tab renders all eight metrics and the conclusion', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(
          sessions: [_session()],
          activeSession: _session(),
          reportValue: _fullReport(),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('fence-validation-tab-report')));
    await tester.pumpAndSettle();

    expect(
      find.byKey(const Key('fence-validation-conclusion')),
      findsOneWidget,
    );
    expect(find.text('未通过'), findsWidgets);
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
      expect(find.byKey(Key('metric-$key')), findsOneWidget);
    }
    expect(
      find.byKey(const Key('fence-validation-metric-grid')),
      findsOneWidget,
    );
    expect(find.textContaining('92'), findsWidgets);

    await tester.drag(
      find.byKey(const Key('fence-validation-report-scroll')),
      const Offset(0, -700),
    );
    await tester.pumpAndSettle();
    expect(
      find.byKey(const Key('fence-validation-pairing-table')),
      findsOneWidget,
    );
  });

  testWidgets('process tab renders the event stream with semantic outcomes', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(
          sessions: [_session(status: ValidationSessionStatus.running)],
          activeSession: _session(status: ValidationSessionStatus.running),
          reportValue: _fullReport(),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(
      find.byKey(const Key('fence-validation-stage-strip')),
      findsOneWidget,
    );
    expect(find.byKey(const Key('event-tile-9001')), findsOneWidget);
    expect(find.byKey(const Key('event-tile-9002')), findsOneWidget);
    expect(find.byKey(const Key('event-tile-9003')), findsOneWidget);
    expect(find.text('检出'), findsWidgets);
    expect(find.text('超时未告警'), findsWidgets);
    expect(find.text('已解除'), findsWidgets);
    expect(
      find.byKey(const Key('fence-validation-record-exit')),
      findsOneWidget,
    );
    expect(
      find.byKey(const Key('fence-validation-record-return')),
      findsOneWidget,
    );
  });

  testWidgets('report tab shows the empty state when the report has no data', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(
          sessions: [_session()],
          activeSession: _session(),
          reportValue: const ValidationReport(metrics: [], events: []),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('fence-validation-tab-report')));
    await tester.pumpAndSettle();

    expect(
      find.byKey(const Key('fence-validation-report-empty')),
      findsOneWidget,
    );
    expect(find.byKey(const Key('fence-validation-metric-grid')), findsNothing);
  });

  testWidgets('enter-natural confirm dialog shows the current round hint', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(
          sessions: [_session(status: ValidationSessionStatus.running)],
          activeSession: _session(status: ValidationSessionStatus.running),
          reportValue: _fullReport(),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('fence-validation-detail-actions')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('进入自然观察'));
    await tester.pumpAndSettle();

    // Round hint must reflect the live session state (10 valid exits / min 10).
    expect(find.textContaining('当前有效赶出 10 轮'), findsOneWidget);
    expect(find.textContaining('最低要求 10 轮'), findsOneWidget);

    await tester.tap(find.text('取消'));
    await tester.pumpAndSettle();
    expect(find.textContaining('当前有效赶出'), findsNothing);
  });
}
