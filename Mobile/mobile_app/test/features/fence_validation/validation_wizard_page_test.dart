import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_wizard_page.dart';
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
      home: ValidationWizardPage(),
    ),
  );
}

FakeFenceValidationRepository _repository(ReadinessCheck readiness) {
  return FakeFenceValidationRepository(
    fences: [fakeFence(id: '1', name: '东区 3 号栏')],
    livestock: const [
      LivestockOption(id: 11, code: 'COW-011'),
      LivestockOption(id: 12, code: 'COW-012'),
    ],
    readiness: readiness,
  );
}

/// Advances from the site step to the readiness step with one fence and one
/// participant selected.
Future<void> _reachReadiness(WidgetTester tester) async {
  await tester.tap(find.byKey(const Key('wizard-fence-1')));
  await tester.pump();
  await tester.tap(find.byKey(const Key('wizard-next')));
  await tester.pumpAndSettle();

  expect(
    find.byKey(const Key('wizard-param-alertTimeoutSeconds')),
    findsOneWidget,
  );
  await tester.tap(find.byKey(const Key('wizard-participant-11')));
  await tester.pump();
  await tester.tap(find.byKey(const Key('wizard-next')));
  await tester.pumpAndSettle();
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('hard gate failure disables start', (tester) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(_host(_repository(blockedReadiness())));
    await tester.pumpAndSettle();

    await _reachReadiness(tester);

    expect(find.byKey(const Key('wizard-verdict')), findsOneWidget);
    expect(find.textContaining('硬门禁'), findsWidgets);
    expect(find.text('开始验证'), findsOneWidget);

    final start = tester.widget<ElevatedButton>(
      find.byKey(const Key('wizard-start')),
    );
    expect(start.onPressed, isNull);
    expect(find.byKey(const Key('wizard-forced-badge')), findsNothing);
  });

  testWidgets('soft gate failure allows a forced start', (tester) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(_host(_repository(softFailedReadiness())));
    await tester.pumpAndSettle();

    await _reachReadiness(tester);

    expect(find.byKey(const Key('wizard-verdict')), findsOneWidget);
    expect(find.byKey(const Key('wizard-forced-badge')), findsOneWidget);
    expect(find.text('强制开验'), findsWidgets);

    final start = tester.widget<ElevatedButton>(
      find.byKey(const Key('wizard-start')),
    );
    expect(start.onPressed, isNotNull);
  });
}
