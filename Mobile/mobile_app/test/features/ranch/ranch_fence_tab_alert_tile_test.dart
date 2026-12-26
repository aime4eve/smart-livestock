import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_repository.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_repository.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_fence_tab.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_summary_tile.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// Plan T9 / GitLab #34: the fence tab "alerts" tile shows the fence-group
/// current-alert count (same source as the overview fence tile), the stage
/// breakdown rows as its subtitle, and taps through to the alert center
/// filtered by fence assets.

const _fenceAlertCount = 5;

Future<void> _pump(
  WidgetTester tester,
  GoRouter router, {
  int fenceAlertCount = _fenceAlertCount,
}) async {
  tester.view.physicalSize = const Size(390, 1400);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.resetPhysicalSize);
  addTearDown(tester.view.resetDevicePixelRatio);

  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        initialSessionProvider.overrideWithValue(
          const AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'test-token',
            activeFarmId: 'F1',
          ),
        ),
        siteRepositoryProvider.overrideWithValue(_EmptySiteRepository()),
        fenceValidationRepositoryProvider.overrideWithValue(
          _NoValidationRepository(),
        ),
      ],
      child: MaterialApp.router(
        routerConfig: router,
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
      ),
    ),
  );
  // Let the async controllers settle into their (empty) data states.
  await tester.pump(const Duration(milliseconds: 300));
  await tester.pump(const Duration(milliseconds: 300));
}

GoRouter _routerThatCaptures(List<String> pushed) {
  return GoRouter(
    initialLocation: '/fence-tab',
    routes: [
      GoRoute(
        path: '/fence-tab',
        builder: (_, __) => Scaffold(
          body: SingleChildScrollView(
            child: RanchFenceTab(
              fences: const [
                RanchFenceData(
                  id: 'f1',
                  name: '1号放牧区',
                  active: true,
                  type: 'BOUNDARY',
                  colorValue: 0xFF2F6B3B,
                  points: [
                    LatLng(28.0, 112.0),
                    LatLng(28.0, 112.2),
                    LatLng(28.2, 112.2),
                    LatLng(28.2, 112.0),
                  ],
                  areaHectares: 2.4,
                  livestockCount: 4,
                  version: 1,
                ),
              ],
              alerts: const [],
              fenceAlertCount: _fenceAlertCount,
              fenceAlertRows: const [
                RanchTileMiniRow('接近', '1'),
                RanchTileMiniRow('刚离开', '1'),
                RanchTileMiniRow('远离', '3'),
              ],
              noGpsCount: 0,
              outsideFenceCount: 0,
              noPositionCodes: const [],
              totalLivestock: 8,
              fenceStatusMap: const {},
              livestockMarkers: const [],
              selectedFenceId: null,
              onFenceSelected: (_) {},
            ),
          ),
        ),
      ),
      GoRoute(
        path: '/alerts',
        builder: (_, state) {
          pushed.add(state.uri.queryParameters.isEmpty
              ? 'alerts'
              : state.uri.toString());
          return const Text('alerts-target');
        },
      ),
    ],
  );
}

Finder get _alertTile => find
    .ancestor(of: find.text('告警'), matching: find.byType(RanchSummaryTile))
    .first;

/// The fence tab runs a repeating sandbox animation (22.8s loop), so
/// pumpAndSettle would never settle — pump a fixed number of frames
/// instead, and unmount the tree before the test body ends (the repeating
/// ticker otherwise trips a framework assertion while the test harness
/// finalizes the widget tree).
Future<void> _pumpFrames(WidgetTester tester) async {
  for (var i = 0; i < 3; i++) {
    await tester.pump(const Duration(milliseconds: 100));
  }
}

void main() {
  testWidgets('alert tile shows the fence-group current count and the stage '
      'rows, and taps through to the alert center filtered by fence assets',
      (tester) async {
    final pushed = <String>[];
    await _pump(tester, _routerThatCaptures(pushed));

    // Same number as the overview fence tile (passed in from ranch_page).
    expect(
      find.descendant(of: _alertTile, matching: find.text('$_fenceAlertCount')),
      findsOneWidget,
      reason: 'fence-tab alert tile must show the fence-group current count',
    );
    // Stage breakdown rows replace the old "{n} fences involved" subtitle.
    expect(
      find.descendant(of: _alertTile, matching: find.text('接近')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: _alertTile, matching: find.text('刚离开')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: _alertTile, matching: find.text('远离')),
      findsOneWidget,
    );

    await tester.tap(_alertTile);
    await _pumpFrames(tester);

    expect(pushed, hasLength(1));
    expect(
      pushed.single.startsWith('/alerts?asset=fence&source=fence'),
      isTrue,
      reason: 'tile must open the alert center with asset=fence, got '
          '${pushed.single}',
    );

    await tester.pumpWidget(const SizedBox.shrink());
    await _pumpFrames(tester);
  });

  testWidgets('zero fence alerts render the clear-state tile, tap still '
      'routes to the fence-filtered alert center', (tester) async {
    final pushed = <String>[];
    final router = GoRouter(
      initialLocation: '/fence-tab',
      routes: [
        GoRoute(
          path: '/fence-tab',
          builder: (_, __) => Scaffold(
            body: SingleChildScrollView(
              child: RanchFenceTab(
                fences: const [],
                alerts: const [],
                fenceAlertCount: 0,
                fenceAlertRows: const [RanchTileMiniRow('无越界', '')],
                noGpsCount: 0,
                outsideFenceCount: 0,
                noPositionCodes: const [],
                totalLivestock: 0,
                fenceStatusMap: const {},
                livestockMarkers: const [],
                selectedFenceId: null,
                onFenceSelected: (_) {},
              ),
            ),
          ),
        ),
        GoRoute(
          path: '/alerts',
          builder: (_, state) {
            pushed.add(state.uri.toString());
            return const Text('alerts-target');
          },
        ),
      ],
    );
    await _pump(tester, router, fenceAlertCount: 0);

    expect(
      find.descendant(of: _alertTile, matching: find.text('无越界')),
      findsOneWidget,
    );

    await tester.tap(_alertTile);
    await _pumpFrames(tester);
    expect(pushed, hasLength(1));
    expect(pushed.single.startsWith('/alerts?asset=fence&source=fence'), isTrue);

    await tester.pumpWidget(const SizedBox.shrink());
    await _pumpFrames(tester);
  });
}

class _EmptySiteRepository implements SiteRepository {
  @override
  Future<List<SiteSummary>> loadSites() async => const [];

  // Only loadSites() is reached from the fence tab's site summary controller;
  // everything else is out of scope for these tests.
  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError();
}

class _NoValidationRepository implements FenceValidationRepository {
  @override
  Future<ValidationSessionPage> listSessions({
    int page = 1,
    int pageSize = 20,
  }) async =>
      const ValidationSessionPage(
          items: [], page: 1, pageSize: 20, total: 0);

  @override
  Future<ValidationSession?> active() async => null;

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError();
}
