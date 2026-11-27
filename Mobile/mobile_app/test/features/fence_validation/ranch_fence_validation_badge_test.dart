import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_fence_tab.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

import 'fake_fence_validation_repository.dart';

RanchFenceData _fence(String id, String name) => RanchFenceData(
  id: id,
  name: name,
  active: true,
  type: 'POLYGON',
  colorValue: 0xFF4C9A5F,
  points: const [
    LatLng(28.0, 112.0),
    LatLng(28.01, 112.0),
    LatLng(28.01, 112.01),
  ],
  areaHectares: 3.2,
  livestockCount: 3,
  version: 1,
);

ValidationSession _activeSession({int siteFenceId = 3}) => ValidationSession(
  id: 55,
  siteFenceId: siteFenceId,
  siteFenceName: '东区 3 号栏',
  status: ValidationSessionStatus.running,
  params: const ValidationParams(minControlledEvents: 10),
  controlledRounds: 7,
  validControlledExits: 7,
  readiness: const ReadinessCheck(
    passed: true,
    blocked: false,
    forced: false,
    items: [],
    blockingKeys: [],
    gpsAccuracyMedianMeters: 6.8,
  ),
);

Widget _host(
  FakeFenceValidationRepository repository, {
  required List<RanchFenceData> fences,
}) {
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
    child: MaterialApp(
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: Scaffold(
        body: SingleChildScrollView(
          child: RanchFenceTab(
            fences: fences,
            alerts: const [],
            noGpsCount: 0,
            outsideFenceCount: 0,
            noPositionCodes: const [],
            totalLivestock: 3,
            fenceUnread: 0,
            fenceStatusMap: const {},
            livestockMarkers: const [],
            selectedFenceId: null,
            onFenceSelected: (_) {},
          ),
        ),
      ),
    ),
  );
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('fence matching the active session shows the validation badge', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(
          activeSession: _activeSession(),
          sessions: [_activeSession()],
        ),
        fences: [_fence('3', '东区 3 号栏'), _fence('4', '西区 1 号栏')],
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.byKey(const Key('fence-validation-badge')), findsOneWidget);
    expect(find.text('验证中 · 7/10'), findsOneWidget);
    expect(find.textContaining('受控验证进行中'), findsOneWidget);
  });

  testWidgets('no badge when there is no active session', (tester) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      _host(
        FakeFenceValidationRepository(),
        fences: [_fence('3', '东区 3 号栏'), _fence('4', '西区 1 号栏')],
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.byKey(const Key('fence-validation-badge')), findsNothing);
    expect(find.textContaining('受控验证进行中'), findsNothing);
  });
}
