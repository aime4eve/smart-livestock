import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_repository.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_monitor_list.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// GitLab #34: the site-monitoring rework removed the fence-alert entry
/// (count chip + button) along with the legacy fence cards. The zone rows
/// of the new read-only site cards carry the entry again: a count>0 badge
/// taps through to the alert center filtered by that fence.
void main() {
  Widget app({
    required Map<String, int> activeAlertsByFence,
    required GoRouter router,
  }) {
    return ProviderScope(
      overrides: [
        initialSessionProvider.overrideWithValue(
          const AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'test-token',
            activeFarmId: 'F1',
          ),
        ),
        siteRepositoryProvider.overrideWithValue(_FakeSiteRepository()),
      ],
      child: MaterialApp.router(
        routerConfig: router,
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
      ),
    );
  }

  GoRouter routerThatCaptures(
    List<String> pushed,
    Map<String, int> activeAlertsByFence, {
    void Function(String)? onZoneSelected,
  }) {
    return GoRouter(
      initialLocation: '/monitor',
      routes: [
        GoRoute(
          path: '/monitor',
          builder: (_, __) => Scaffold(
            body: SingleChildScrollView(
              child: SiteMonitorList(
                canManage: false,
                activeAlertsByFence: activeAlertsByFence,
                onZoneSelected: onZoneSelected,
              ),
            ),
          ),
        ),
        GoRoute(
          path: '/alerts',
          builder: (_, state) {
            final fenceId = state.uri.queryParameters['fenceId'] ?? '';
            pushed.add('alerts?asset=${state.uri.queryParameters['asset'] ?? ''}&fenceId=$fenceId');
            return Text('alerts-target-$fenceId');
          },
        ),
      ],
    );
  }

  testWidgets('活跃告警围栏行渲染可点徽标并按 fenceId 过滤跳告警中心',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final pushed = <String>[];
    final selected = <String>[];
    final router = routerThatCaptures(
      pushed,
      const {'z1': 2},
      onZoneSelected: selected.add,
    );

    await tester.pumpWidget(app(
      activeAlertsByFence: const {'z1': 2},
      router: router,
    ));
    // SiteMonitorList loads its data from the (fake) repository.
    await tester.pumpAndSettle();

    // Sanity: the list, the group card and the zone row rendered at all.
    expect(find.byKey(const ValueKey('site-monitor-list')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-group-1')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-group-zone-z1')), findsOneWidget);

    // Zone with active alerts: badge visible with the localized count.
    expect(
      find.byKey(const ValueKey('site-zone-alert-badge-z1')),
      findsOneWidget,
    );
    expect(find.text('⚠ 2 条告警'), findsOneWidget);

    // Zone without active alerts: no badge.
    expect(
      find.byKey(const ValueKey('site-zone-alert-badge-z2')),
      findsNothing,
    );

    await tester.tap(find.byKey(const ValueKey('site-zone-alert-badge-z1')));
    await tester.pumpAndSettle();

    expect(pushed, hasLength(1));
    expect(pushed.single, 'alerts?asset=fence&fenceId=z1');
    expect(find.text('alerts-target-z1'), findsOneWidget);
    // The alert badge must not also select the zone row (GitLab #59 wiring
    // added the row's onTap underneath it).
    expect(selected, isEmpty);
  });

  testWidgets('零计数不渲染徽标（count>0 才渲染）', (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final pushed = <String>[];
    final router = routerThatCaptures(pushed, const {'z1': 0, 'z2': 3});

    await tester.pumpWidget(app(
      activeAlertsByFence: const {'z1': 0, 'z2': 3},
      router: router,
    ));
    await tester.pumpAndSettle();

    expect(
      find.byKey(const ValueKey('site-zone-alert-badge-z1')),
      findsNothing,
    );
    expect(
      find.byKey(const ValueKey('site-zone-alert-badge-z2')),
      findsOneWidget,
    );
    expect(pushed, isEmpty);
  });

  testWidgets('选中围栏行回调 fenceId，已选行再次点击回调空串（#59）',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final picked = <String>[];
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
          siteRepositoryProvider.overrideWithValue(_FakeSiteRepository()),
        ],
        child: MaterialApp(
          locale: const Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: Scaffold(
            body: SingleChildScrollView(
              child: SiteMonitorList(
                canManage: false,
                selectedFenceId: 'z1',
                onZoneSelected: picked.add,
              ),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    // A different zone selects that fence.
    await tester.tap(find.byKey(const ValueKey('site-zone-row-z2')));
    await tester.pumpAndSettle();
    expect(picked, ['z2']);

    // Tapping the already selected zone clears the selection.
    await tester.tap(find.byKey(const ValueKey('site-zone-row-z1')));
    await tester.pumpAndSettle();
    expect(picked, ['z2', '']);

    // The site boundary is also a selectable fence row (#59).
    await tester.tap(find.byKey(const ValueKey('site-boundary-row-b1')));
    await tester.pumpAndSettle();
    expect(picked, ['z2', '', 'b1']);
  });
}

class _FakeSiteRepository implements SiteRepository {
  @override
  Future<List<SiteSummary>> loadSites() async => [
        const SiteSummary(
          id: '1',
          name: '主放牧区',
          active: true,
          boundaryAreaHectares: 2.4,
          zoneCount: 2,
          participatingZoneCount: 1,
          livestockCount: 12,
          activeAlertCount: 2,
          hasAdjacency: false,
        ),
      ];

  @override
  Future<SiteQuota> loadQuota() async => const SiteQuota(used: 1, limit: 10);

  @override
  Future<SiteDetail> loadSite(String siteId) async {
    const points = [
      LatLng(28.0, 112.0),
      LatLng(28.0, 112.2),
      LatLng(28.2, 112.2),
      LatLng(28.2, 112.0),
    ];
    return SiteDetail(
      id: '1',
      name: '主放牧区',
      active: true,
      boundary: const SiteGeometry(
        fenceId: 'b1',
        name: '主放牧区',
        points: points,
        mode: 'ALERTS',
        areaHectares: 2.4,
        active: true,
      ),
      zones: const [
        SiteGeometry(
          fenceId: 'z1',
          name: '饮水区',
          points: points,
          mode: 'ALERTS',
          areaHectares: 0.8,
          active: true,
        ),
        SiteGeometry(
          fenceId: 'z2',
          name: '休息区',
          points: points,
          mode: 'STATUS_ONLY',
          areaHectares: 0.8,
          active: true,
        ),
      ],
      livestockCount: 12,
    );
  }

  @override
  Future<SiteDetail> renameSite(String siteId, String name) async =>
      throw UnimplementedError();

  @override
  Future<SiteDetail> updateStatus(
    String siteId, {
    required bool active,
  }) async =>
      throw UnimplementedError();

  @override
  Future<void> deleteSite(String siteId) async {}

  @override
  Future<SiteDetail> removeBoundary(String siteId, String fenceId) async =>
      throw UnimplementedError();

  @override
  Future<void> changeZoneMode(
    String siteId,
    String fenceId,
    String mode,
  ) async {}

  @override
  Future<void> deleteZone(String siteId, String fenceId) async {}

  @override
  Future<List<SiteSummary>> loadAdjacency(String siteId) async => const [];

  @override
  Future<void> addAdjacency(String siteId, String otherSiteId) async {}

  @override
  Future<void> removeAdjacency(String siteId, String otherSiteId) async {}

  @override
  Future<SiteDetail> createSite({
    required String name,
    Map<String, dynamic>? boundary,
    List<Map<String, dynamic>> zones = const [],
  }) async =>
      throw UnimplementedError();

  @override
  Future<void> createBoundary({
    required String siteId,
    required String name,
    required List<Map<String, num>> vertices,
    String? source,
  }) async {}

  @override
  Future<void> createZone({
    required String siteId,
    required String name,
    required List<Map<String, num>> vertices,
    required String mode,
    String? source,
  }) async {}

  @override
  Future<void> updateFenceGeometry({
    required String fenceId,
    required String name,
    required List<Map<String, num>> vertices,
    int? expectedVersion,
  }) async {}

  @override
  Future<void> moveZoneToSite({
    required String fenceId,
    required String siteId,
    int? expectedVersion,
  }) async {}

  @override
  Future<List<LatLng>> clipZone({
    required List<LatLng> boundary,
    required List<LatLng> zone,
  }) async =>
      throw UnimplementedError();

  @override
  Future<double> overlapPercent({
    required List<LatLng> boundary,
    required List<LatLng> other,
  }) async =>
      throw UnimplementedError();
}
