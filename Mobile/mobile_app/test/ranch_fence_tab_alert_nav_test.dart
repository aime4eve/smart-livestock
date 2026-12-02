import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:latlong2/latlong.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_fence_tab.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'features/fence_validation/fake_fence_validation_repository.dart';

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
  areaHectares: 1,
  livestockCount: 2,
  version: 1,
);

RanchAlertData _alert(String id, String fenceId) => RanchAlertData(
      id: id,
      type: 'FENCE_BREACH',
      severity: 'WARNING',
      status: 'ACTIVE',
      message: 'alert $id',
      fenceId: fenceId,
    );

Widget _wrap(UserRole role, GlobalKey<NavigatorState> navKey) => ProviderScope(
  overrides: [
    initialSessionProvider.overrideWithValue(
      AppSession.authenticated(
        role: role,
        accessToken: 'test-token',
        activeFarmId: '7',
      ),
    ),
    fenceValidationRepositoryProvider.overrideWithValue(
      FakeFenceValidationRepository(),
    ),
  ],
  child: MaterialApp.router(
    localizationsDelegates: const [AppLocalizations.delegate],
    supportedLocales: const [Locale('en'), Locale('zh')],
    routerConfig: GoRouter(
      navigatorKey: navKey,
      initialLocation: '/fences',
      routes: [
        GoRoute(
          path: '/fences',
          builder: (_, __) => Scaffold(
            body: SingleChildScrollView(
              child: RanchFenceTab(
                fences: [_fence('f1', 'Zone A')],
                alerts: [
                  _alert('a1', 'f1'),
                  _alert('a2', 'f1'),
                  _alert('a3', 'f1'),
                ],
                noGpsCount: 0,
                outsideFenceCount: 0,
                noPositionCodes: const [],
                totalLivestock: 5,
                fenceUnread: 0,
                fenceStatusMap: const {},
                livestockMarkers: const [],
                selectedFenceId: 'f1',
                onFenceSelected: (_) {},
              ),
            ),
          ),
        ),
        GoRoute(
          path: '/alerts',
          builder: (context, state) {
            // Record the query the tab navigated with.
            capturedAlertsQuery = state.uri.toString();
            return const Scaffold(body: Text('ALERTS_PAGE'));
          },
        ),
      ],
    ),
  ),
);

String? capturedAlertsQuery;

void main() {
  setUp(() => capturedAlertsQuery = null);

  testWidgets('detail alert count taps through to the fence-filtered list',
      (tester) async {
    final navKey = GlobalKey<NavigatorState>();
    await tester.pumpWidget(_wrap(UserRole.owner, navKey));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    await tester.tap(find.byKey(const Key('fence-alert-count-f1')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(capturedAlertsQuery,
        '/alerts?asset=fence&fenceId=f1&source=fence');
    expect(find.text('ALERTS_PAGE'), findsOneWidget);
  });

  testWidgets('list warning chip taps through to the same list',
      (tester) async {
    final navKey = GlobalKey<NavigatorState>();
    await tester.pumpWidget(_wrap(UserRole.owner, navKey));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    await tester.tap(find.byKey(const Key('fence-alert-chip-f1')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(capturedAlertsQuery,
        '/alerts?asset=fence&fenceId=f1&source=fence');
  });

  testWidgets('worker keeps the fence-alerts entry while manage actions stay gated',
      (tester) async {
    final navKey = GlobalKey<NavigatorState>();
    await tester.pumpWidget(_wrap(UserRole.worker, navKey));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    // Alerts entry reachable for every role...
    await tester.tap(find.byKey(const Key('fence-alert-count-f1')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(capturedAlertsQuery,
        '/alerts?asset=fence&fenceId=f1&source=fence');

    // ...but edit/delete stay manage-gated: no worker edit button.
    expect(find.byIcon(Icons.edit_location_alt), findsNothing);
  });
}
