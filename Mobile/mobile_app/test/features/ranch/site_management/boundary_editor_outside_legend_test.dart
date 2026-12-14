import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/polygon_map_editor.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_repository.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/boundary_editor_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_detail_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// GitLab #115 / #117: the boundary editor's O8/S7 acceptance surface —
/// the reset action completes with the `fenceBoundaryResetToast` toast, the
/// zone vertices the revalidation flags as outside render as red dots with
/// the `fenceBoundaryLegendOutside` legend item, and the site detail's
/// empty-zones state mounts `fenceBoundaryNoZonesShort`.
void main() {
  const boundaryPoints = <LatLng>[
    LatLng(28.0, 112.0),
    LatLng(28.0, 112.2),
    LatLng(28.2, 112.2),
    LatLng(28.2, 112.0),
  ];

  // A zone whose second vertex sits just outside the boundary ring: the
  // containment pre-check must flag it and the editor must paint its
  // vertices red. Vertices stay near the ring so the default camera fit
  // (which frames the edited boundary) keeps them on screen.
  const outsideZone = SiteGeometry(
    fenceId: 'z1',
    name: '越界区',
    points: [
      LatLng(28.05, 112.05),
      LatLng(28.3, 112.3),
      LatLng(28.1, 112.15),
    ],
    mode: 'ALERTS',
    areaHectares: 0.8,
    active: true,
  );

  const containedZone = SiteGeometry(
    fenceId: 'z2',
    name: '圈内区',
    points: [
      LatLng(28.05, 112.05),
      LatLng(28.06, 112.15),
      LatLng(28.1, 112.1),
    ],
    mode: 'ALERTS',
    areaHectares: 0.5,
    active: true,
  );

  Widget app(Widget child) {
    return ProviderScope(
      overrides: [
        initialSessionProvider.overrideWithValue(
          const AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'test-token',
            activeFarmId: 'F1',
          ),
        ),
      ],
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(body: child),
      ),
    );
  }

  void pumpSizes(WidgetTester tester) {
    tester.view.physicalSize = const Size(430, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
  }

  BoundaryEditorPage editor({
    SiteGeometry? boundary,
    List<SiteGeometry> zones = const [],
  }) {
    return BoundaryEditorPage(
      siteId: '1',
      siteName: '主放牧区',
      boundary:
          boundary, // null → draft starts from initialPoints/sample below
      zones: zones,
      initialPoints: boundaryPoints,
    );
  }

  testWidgets('重校验失败：越界区域顶点标红并补「越界顶点」图例（#117）',
      (tester) async {
    pumpSizes(tester);
    await tester.pumpWidget(app(editor(zones: [outsideZone])));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    // Legend grew the outside-vertices item…
    expect(find.text('正在编辑的边界'), findsOneWidget);
    expect(find.text('越界顶点'), findsOneWidget);
    // …and the offending zone's vertices paint as red dots (flutter_map
    // culls markers outside the camera view, so assert the in-view one).
    expect(
      find.byKey(const ValueKey('polygon-outside-vertex-0')),
      findsOneWidget,
    );
    // Revalidation failure is surfaced and save stays disabled.
    expect(find.textContaining('将越界'), findsWidgets);
  });

  testWidgets('重校验通过：图例不出现「越界顶点」项（#117）', (tester) async {
    pumpSizes(tester);
    await tester.pumpWidget(app(editor(zones: [containedZone])));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(find.text('正在编辑的边界'), findsOneWidget);
    expect(find.text('越界顶点'), findsNothing);
    expect(
      find.byKey(const ValueKey('polygon-outside-vertex-0')),
      findsNothing,
    );
  });

  testWidgets('AppBar 重置动作完成时弹「已重置为默认多边形」toast（#115）',
      (tester) async {
    pumpSizes(tester);
    await tester.pumpWidget(app(editor(zones: [outsideZone])));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    await tester.tap(find.byKey(const ValueKey('boundary-editor-reset')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.byKey(const ValueKey('site-toast')), findsOneWidget);
    expect(find.text('已重置为默认多边形'), findsOneWidget);
  });

  testWidgets('PolygonMapEditor 图例默认只有编辑项（#117 向导用法不变）',
      (tester) async {
    pumpSizes(tester);
    await tester.pumpWidget(app(
      PolygonMapEditor(
        points: boundaryPoints,
        showLegend: true,
        onChanged: (_) {},
      ),
    ));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(find.text('正在编辑的边界'), findsOneWidget);
    expect(find.text('越界顶点'), findsNothing);
  });

  testWidgets('PolygonMapEditor 行内重置弹「已重置为默认多边形」toast（#115）',
      (tester) async {
    pumpSizes(tester);
    await tester.pumpWidget(app(
      PolygonMapEditor(
        points: boundaryPoints,
        onChanged: (_) {},
      ),
    ));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    await tester.tap(find.byKey(const ValueKey('polygon-editor-reset')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.byKey(const ValueKey('site-toast')), findsOneWidget);
    expect(find.text('已重置为默认多边形'), findsOneWidget);
  });

  testWidgets('站点详情无区域态挂载「当前没有区域」标题（#115）', (tester) async {
    pumpSizes(tester);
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
          siteRepositoryProvider.overrideWithValue(_NoZoneSiteRepository()),
        ],
        child: MaterialApp(
          locale: const Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: const Scaffold(body: SiteDetailPage(siteId: '1')),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(
      find.byKey(const ValueKey('site-detail-zones-empty')),
      findsOneWidget,
    );
    expect(find.text('当前没有区域'), findsOneWidget);
    // The pre-existing guidance line stays as the secondary explanation.
    expect(find.text('还没有区域。区域可选，先加安全边界也可以。'), findsOneWidget);
  });
}

/// Minimal fake serving one site with a boundary but no zones.
class _NoZoneSiteRepository implements SiteRepository {
  static const _points = <LatLng>[
    LatLng(28.0, 112.0),
    LatLng(28.0, 112.2),
    LatLng(28.2, 112.2),
    LatLng(28.2, 112.0),
  ];

  @override
  Future<List<SiteSummary>> loadSites() async => const [
        SiteSummary(
          id: '1',
          name: '主放牧区',
          active: true,
          boundaryAreaHectares: 2.4,
          zoneCount: 0,
          participatingZoneCount: 0,
          livestockCount: 0,
          activeAlertCount: 0,
          hasAdjacency: false,
        ),
      ];

  @override
  Future<SiteQuota> loadQuota() async => const SiteQuota(used: 1, limit: 10);

  @override
  Future<SiteDetail> loadSite(String siteId) async => const SiteDetail(
        id: '1',
        name: '主放牧区',
        active: true,
        boundary: SiteGeometry(
          fenceId: 'b1',
          name: '主放牧区',
          points: _points,
          mode: 'ALERTS',
          areaHectares: 2.4,
          active: true,
        ),
        zones: [],
        livestockCount: 0,
      );

  @override
  Future<SiteDetail> renameSite(String siteId, String name) async =>
      loadSite(siteId);

  @override
  Future<SiteDetail> updateStatus(
    String siteId, {
    required bool active,
  }) async =>
      loadSite(siteId);

  @override
  Future<void> deleteSite(String siteId) async {}

  @override
  Future<SiteDetail> removeBoundary(String siteId, String fenceId) async =>
      loadSite(siteId);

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
      loadSite('1');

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
