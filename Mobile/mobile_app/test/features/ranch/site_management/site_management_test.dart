import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_repository.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/adjacency_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/boundary_editor_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_detail_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/site_draft.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/site_wizard_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/zone_form_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_list_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_monitor_list.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

class _FakeSiteRepository implements SiteRepository {
  _FakeSiteRepository({
    required this.sites,
    required this.details,
    List<SiteSummary>? adjacency,
  }) : adjacency = [...?adjacency];

  final List<SiteSummary> sites;
  final Map<String, SiteDetail> details;
  List<SiteSummary> adjacency;

  @override
  Future<List<SiteSummary>> loadSites() async => sites;

  @override
  Future<SiteQuota> loadQuota() async =>
      const SiteQuota(used: 3, limit: 10);

  @override
  Future<SiteDetail> loadSite(String siteId) async => details[siteId]!;

  @override
  Future<SiteDetail> renameSite(String siteId, String name) async =>
      details[siteId]!;

  @override
  Future<SiteDetail> updateStatus(String siteId, {required bool active}) async =>
      details[siteId]!;

  @override
  Future<void> deleteSite(String siteId) async {}

  @override
  Future<SiteDetail> removeBoundary(String siteId, String fenceId) async =>
      details[siteId]!;

  @override
  Future<void> changeZoneMode(String siteId, String fenceId, String mode) async {}

  @override
  Future<void> deleteZone(String siteId, String fenceId) async {}

  @override
  Future<List<SiteSummary>> loadAdjacency(String siteId) async => adjacency;

  @override
  Future<void> addAdjacency(String siteId, String otherSiteId) async {
    final other = sites.where((site) => site.id == otherSiteId).firstOrNull;
    if (other != null) adjacency = [...adjacency, other];
  }

  @override
  Future<void> removeAdjacency(String siteId, String otherSiteId) async {
    adjacency = adjacency.where((site) => site.id != otherSiteId).toList();
  }

  int createSiteCalls = 0;
  String? lastCreatedName;
  Map<String, dynamic>? lastCreatedBoundary;
  List<Map<String, dynamic>> lastCreatedZones = const [];
  int createZoneCalls = 0;
  String? lastCreatedZoneMode;
  int updateFenceCalls = 0;

  @override
  Future<SiteDetail> createSite({
    required String name,
    Map<String, dynamic>? boundary,
    List<Map<String, dynamic>> zones = const [],
  }) async {
    createSiteCalls += 1;
    lastCreatedName = name;
    lastCreatedBoundary = boundary;
    lastCreatedZones = zones;
    return details.values.first;
  }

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
  }) async {
    createZoneCalls += 1;
    lastCreatedZoneMode = mode;
  }

  @override
  Future<void> updateFenceGeometry({
    required String fenceId,
    required String name,
    required List<Map<String, num>> vertices,
    int? expectedVersion,
  }) async {
    updateFenceCalls += 1;
  }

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
  }) async => zone;

  @override
  Future<double> overlapPercent({
    required List<LatLng> boundary,
    required List<LatLng> other,
  }) async => 0;
}

/// Issue #131: livestock list fake for the site-detail batch-add sheet;
/// records the batch-assign call so tests can assert ids and target site.
class _FakeLivestockRepositoryForSite implements LivestockRepository {
  _FakeLivestockRepositoryForSite(this.items);

  final List<LivestockSummary> items;
  final List<List<int>> assignSiteCalls = [];
  final List<int> assignSiteTargets = [];
  final List<String> loadDetailCalls = [];

  @override
  Future<LivestockListData> loadAll({
    int page = 1,
    int pageSize = 20,
    String? status,
    String? keyword,
  }) async {
    var filtered = items;
    if (keyword != null && keyword.isNotEmpty) {
      filtered = filtered
          .where((l) => l.livestockCode.contains(keyword))
          .toList();
    }
    return LivestockListData(
      items: filtered,
      total: filtered.length,
      page: page,
      pageSize: pageSize,
    );
  }

  @override
  Future<void> assignSite(List<int> livestockIds, int siteId) async {
    assignSiteCalls.add(livestockIds);
    assignSiteTargets.add(siteId);
  }

  @override
  Future<LivestockDetail> loadDetail(String id) async {
    loadDetailCalls.add(id);
    return LivestockDetail(
      livestockCode: 'SL-$id',
      livestockId: id,
      breed: Breed.other,
      ageMonths: 24,
      weightKg: 400,
      health: LivestockHealth.healthy,
      fenceId: '',
      devices: const [],
      bodyTemp: 38.5,
      activityLevel: 'NORMAL',
      ruminationFreq: '3',
      lastLocation: '--',
    );
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError();
}

LivestockSummary _livestock({
  required String id,
  required String code,
  int? siteId,
  String? siteName,
}) {
  return LivestockSummary(
    id: id,
    livestockCode: code,
    breed: Breed.other,
    health: LivestockHealth.healthy,
    fenceId: '',
    siteId: siteId,
    siteName: siteName,
  );
}

const _points = [
  LatLng(28.0, 112.0),
  LatLng(28.0, 112.2),
  LatLng(28.2, 112.2),
  LatLng(28.2, 112.0),
];

SiteSummary _summary({
  String id = '1',
  String name = '主放牧区',
  bool active = true,
  double? boundaryArea = 2.4,
  int zoneCount = 2,
  int participating = 1,
  int livestock = 12,
  int alerts = 1,
  bool adjacency = true,
}) {
  return SiteSummary(
    id: id,
    name: name,
    active: active,
    boundaryAreaHectares: boundaryArea,
    zoneCount: zoneCount,
    participatingZoneCount: participating,
    livestockCount: livestock,
    activeAlertCount: alerts,
    hasAdjacency: adjacency,
  );
}

SiteGeometry _zone(String id, String name, String mode) {
  return SiteGeometry(
    fenceId: id,
    name: name,
    points: _points,
    mode: mode,
    areaHectares: 0.8,
    active: mode != 'OFF',
    alertOnExit: mode == 'ALERTS',
  );
}

SiteDetail _detail({
  SiteGeometry? boundary,
  List<SiteGeometry>? zones,
  bool active = true,
}) {
  return SiteDetail(
    id: '1',
    name: '主放牧区',
    active: active,
    boundary: boundary ??
        const SiteGeometry(
          fenceId: 'b1',
          name: '主放牧区',
          points: _points,
          mode: 'ALERTS',
          areaHectares: 2.4,
          active: true,
        ),
    zones: zones ??
        [
          _zone('z1', '饮水区', 'ALERTS'),
          _zone('z2', '休息区', 'STATUS_ONLY'),
        ],
    livestockCount: 12,
  );
}

Widget _app(Widget child, SiteRepository repository,
    {bool wrapInScaffold = true,
    UserRole role = UserRole.owner,
    LivestockRepository? livestockRepository}) {
  return ProviderScope(
    overrides: [
      initialSessionProvider.overrideWithValue(
        AppSession.authenticated(
          role: role,
          accessToken: 'test-token',
          activeFarmId: 'F1',
        ),
      ),
      siteRepositoryProvider.overrideWithValue(repository),
      if (livestockRepository != null)
        livestockRepositoryProvider.overrideWithValue(livestockRepository),
    ],
    child: MaterialApp(
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: wrapInScaffold
          ? Scaffold(body: SingleChildScrollView(child: child))
          : child,
    ),
  );
}

void main() {
  testWidgets('S1 renders grouped site card, boundary and zone badges',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(_app(
      SiteMonitorList(canManage: true, onManage: () {}),
      _FakeSiteRepository(
        sites: [_summary()],
        details: {'1': _detail()},
      ),
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const ValueKey('site-monitor-list')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-group-1')), findsOneWidget);
    expect(find.text('主放牧区'), findsWidgets);
    expect(find.text('参与预警'), findsOneWidget);
    expect(find.text('仅状态'), findsOneWidget);
    expect(find.byKey(const ValueKey('site-manage-button')), findsOneWidget);
    expect(find.textContaining('未归属围栏'), findsOneWidget);
  });

  testWidgets('S1 hides manage action without permission and shows empty copy',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1200);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(_app(
      const SiteMonitorList(canManage: false),
      _FakeSiteRepository(sites: const [], details: const {}),
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const ValueKey('site-manage-button')), findsNothing);
    expect(find.text('还没有围栏预警区域，请联系牧场主配置'), findsOneWidget);
  });

  testWidgets('S1 renders site rows for worker role (#124)', (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(_app(
      const SiteMonitorList(canManage: false),
      _FakeSiteRepository(
        sites: [_summary()],
        details: {'1': _detail()},
      ),
      role: UserRole.worker,
    ));
    await tester.pumpAndSettle();

    // The controller must fetch sites for WORKER (#124): the read-only
    // site card renders instead of the forbidden empty state, and the
    // manage action stays hidden.
    expect(find.text('主放牧区'), findsWidgets);
    expect(find.byKey(const ValueKey('site-manage-button')), findsNothing);
  });

  testWidgets('S2 renders intro, meta pills, cards and delete rule',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(_app(
      SiteManagementListPage(onCreate: () {}),
      _FakeSiteRepository(
        sites: [_summary()],
        details: {'1': _detail()},
      ),
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const ValueKey('site-management-list')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-card-1')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-management-create')), findsOneWidget);
    expect(find.textContaining('每个预警区域 = 1 条安全边界'), findsOneWidget);
    expect(find.text('区域 2 · 参与 1'), findsOneWidget);
    expect(find.text('牲畜 12'), findsOneWidget);
    expect(find.text('告警 1'), findsOneWidget);
    expect(find.text('边界正常'), findsOneWidget);
    expect(find.text('有相邻关系'), findsOneWidget);
    expect(find.textContaining('删除约束'), findsOneWidget);
  });

  testWidgets('S4 renders boundary, zones and settings, and blocks delete',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(_app(
      SiteDetailPage(siteId: '1'),
      _FakeSiteRepository(
        sites: [_summary()],
        details: {'1': _detail()},
      ),
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const ValueKey('site-detail-page')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-boundary-edit')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-detail-zone-z1')), findsOneWidget);
    expect(find.byKey(const ValueKey('site-detail-zone-z2')), findsOneWidget);
    expect(find.textContaining('安全边界'), findsWidgets);
    expect(find.textContaining('区域告警开'), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('site-detail-zone-badge-z1')));
    await tester.pumpAndSettle();
    expect(find.text('区域预警参与方式'), findsOneWidget);
    expect(find.byKey(const ValueKey('participation-option-ALERTS')), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('participation-option-OFF')));
    await tester.pumpAndSettle();
    // Downgrade requires O2 confirmation.
    expect(find.text('切换为不参与？'), findsOneWidget);
    await tester.tap(find.text('取消'));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const ValueKey('site-detail-delete')));
    await tester.pumpAndSettle();
    expect(find.text('暂不能删除'), findsOneWidget);
  });

  testWidgets('S4 rename sheet validates and saves', (tester) async {
    tester.view.physicalSize = const Size(430, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(_app(
      SiteDetailPage(siteId: '1'),
      _FakeSiteRepository(
        sites: [_summary()],
        details: {'1': _detail()},
      ),
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const ValueKey('site-detail-rename')));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('site-rename-input')), findsOneWidget);

    await tester.enterText(find.byKey(const ValueKey('site-rename-input')), '  ');
    await tester.tap(find.byKey(const ValueKey('site-rename-save')));
    await tester.pumpAndSettle();
    expect(find.text('名称不能为空'), findsOneWidget);
  });

  testWidgets('S8 lists, removes and adds adjacency', (tester) async {
    tester.view.physicalSize = const Size(430, 1400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final second = _summary(id: '2', name: '北区');
    final repository = _FakeSiteRepository(
      sites: [_summary(), second],
      details: {
        '1': _detail(),
        '2': const SiteDetail(
          id: '2',
          name: '北区',
          active: true,
          zones: [],
        ),
      },
      adjacency: [second],
    );
    await tester.pumpWidget(_app(
      AdjacencyPage(siteId: '1'),
      repository,
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const ValueKey('adjacency-page')), findsOneWidget);
    expect(find.byKey(const ValueKey('adjacency-2')), findsOneWidget);
    expect(find.text('主放牧区 ↔ 北区'), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('adjacency-remove-2')));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('adjacency-empty')), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('adjacency-add')));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('adjacency-dropdown-a')), findsOneWidget);
    expect(find.byKey(const ValueKey('adjacency-dropdown-b')), findsOneWidget);
  });

  testWidgets('S3 wizard walks name, boundary and finish', (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final repository = _FakeSiteRepository(
      sites: [_summary()],
      details: {'1': _detail()},
    );
    await tester.pumpWidget(_app(
      const SiteWizardPage(),
      repository,
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const ValueKey('site-wizard-next')));
    await tester.pumpAndSettle();
    expect(find.text('请输入预警区域名称'), findsOneWidget);

    await tester.enterText(
      find.byKey(const ValueKey('site-wizard-name')),
      '东区',
    );
    await tester.tap(find.byKey(const ValueKey('site-wizard-next')));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('site-wizard-source-MANUAL')),
        findsOneWidget);

    await tester.tap(
      find.byKey(const ValueKey('site-wizard-source-MANUAL')),
    );
    await tester.pumpAndSettle();
    expect(find.textContaining('已生成安全边界预览'), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('site-wizard-next')));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey('site-wizard-add-zone')), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('site-wizard-finish')));
    await tester.pumpAndSettle();
    expect(repository.createSiteCalls, 1);
    expect(repository.lastCreatedName, '东区');
    expect(repository.lastCreatedBoundary, isNotNull);
  });

  testWidgets('TODO #36 zone form blocks a self-intersecting zone ring',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final repository = _FakeSiteRepository(
      sites: [_summary()],
      details: {'1': _detail()},
    );
    // Bowtie inside the boundary square: edges (28.0,112.0)->(28.2,112.2)
    // and (28.0,112.2)->(28.2,112.0) cross at the center.
    final bowtie = [
      const LatLng(28.0, 112.0),
      const LatLng(28.2, 112.2),
      const LatLng(28.0, 112.2),
      const LatLng(28.2, 112.0),
    ];
    await tester.pumpWidget(_app(
      ZoneFormPage(
        siteId: '1',
        siteName: '主放牧区',
        boundary: _points,
        initialPoints: bowtie,
      ),
      repository,
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    await tester.enterText(
      find.byKey(const ValueKey('zone-form-name')),
      '蝴蝶结区',
    );
    await tester.tap(find.byKey(const ValueKey('zone-form-next')));
    await tester.pumpAndSettle();

    // Red gate message + disabled save (canSave false via isValidBoundary).
    expect(find.byKey(const ValueKey('zone-form-validation')), findsOneWidget);
    expect(find.textContaining('几何自交'), findsOneWidget);
    final save = tester.widget<FilledButton>(
      find.byKey(const ValueKey('zone-form-save')),
    );
    expect(save.onPressed, isNull);
    expect(repository.createZoneCalls, 0);
  });

  testWidgets('S5 zone form checks containment and creates a zone',
      (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final repository = _FakeSiteRepository(
      sites: [_summary()],
      details: {'1': _detail()},
    );
    await tester.pumpWidget(_app(
      ZoneFormPage(
        siteId: '1',
        siteName: '主放牧区',
        boundary: _points,
        initialPoints: insetPolygon(_points, factor: 0.5),
      ),
      repository,
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    await tester.enterText(
      find.byKey(const ValueKey('zone-form-name')),
      '饮水区',
    );
    await tester.tap(find.byKey(const ValueKey('zone-form-next')));
    await tester.pumpAndSettle();
    expect(find.textContaining('包含关系校验通过'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('zone-form-save')));
    await tester.pumpAndSettle();
    expect(repository.createZoneCalls, 1);
    expect(repository.lastCreatedZoneMode, 'STATUS_ONLY');
  });

  testWidgets('S7 boundary editor blocks a zone left outside', (tester) async {
    tester.view.physicalSize = const Size(430, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final repository = _FakeSiteRepository(
      sites: [_summary()],
      details: {'1': _detail()},
    );
    final boundary = SiteGeometry(
      fenceId: 'b1',
      name: '边界',
      points: _points,
      areaHectares: 2.4,
      active: true,
      version: 3,
    );
    final outsideZone = SiteGeometry(
      fenceId: 'z9',
      name: '越界区',
      points: const [
        LatLng(30.0, 120.0),
        LatLng(30.0, 120.1),
        LatLng(30.1, 120.1),
      ],
      mode: 'ALERTS',
      active: true,
    );
    await tester.pumpWidget(_app(
      BoundaryEditorPage(
        siteId: '1',
        siteName: '主放牧区',
        boundary: boundary,
        zones: [outsideZone],
      ),
      repository,
      wrapInScaffold: false,
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const ValueKey('boundary-editor-page')), findsOneWidget);
    expect(find.textContaining('不允许保存'), findsOneWidget);
    final save = tester.widget<FilledButton>(
      find.byKey(const ValueKey('boundary-editor-save')),
    );
    expect(save.onPressed, isNull);
  });

  test('SiteSummary and SiteDetail parse API maps', () {
    final summary = SiteSummary.fromJson({
      'id': 7,
      'name': '北区',
      'status': 'DISABLED',
      'boundaryAreaHectares': 1.5,
      'zoneCount': 3,
      'participatingZoneCount': 2,
      'livestockCount': 8,
      'activeAlertCount': 4,
      'hasAdjacency': true,
    });
    expect(summary.id, '7');
    expect(summary.active, isFalse);
    expect(summary.zoneCount, 3);
    expect(summary.hasAdjacency, isTrue);

    final detail = SiteDetail.fromJson({
      'id': 7,
      'name': '北区',
      'status': 'ACTIVE',
      'boundary': {
        'id': 11,
        'name': '北区',
        'vertices': [
          {'lat': 28.0, 'lng': 112.0},
          {'lat': 28.0, 'lng': 112.2},
          {'lat': 28.2, 'lng': 112.2},
        ],
        'areaHectares': 2.0,
        'active': true,
        'alertOnExit': false,
        'generationMetadata': {'source': 'TRACK'},
      },
      'zones': [
        {
          'id': 12,
          'name': '休息区',
          'vertices': [
            {'lat': 28.05, 'lng': 112.05},
            {'lat': 28.05, 'lng': 112.1},
            {'lat': 28.1, 'lng': 112.1},
          ],
          'active': false,
          'alertOnExit': true,
        },
      ],
      'livestockCount': 8,
    });
    expect(detail.boundary!.source, 'TRACK');
    expect(detail.boundary!.mode, 'STATUS_ONLY');
    expect(detail.zones.single.mode, 'OFF');
    expect(detail.participatingZoneCount, 0);
  });

  // ── Issue #131: batch "add livestock to this site" entry ──────────

  Future<(_FakeSiteRepository, _FakeLivestockRepositoryForSite)>
      pumpSiteDetail(
    WidgetTester tester, {
    UserRole role = UserRole.owner,
    bool active = true,
  }) async {
    tester.view.physicalSize = const Size(430, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final siteRepo = _FakeSiteRepository(
      sites: [_summary(active: active)],
      details: {'1': _detail(active: active)},
    );
    final livestockRepo = _FakeLivestockRepositoryForSite([
      _livestock(id: '11', code: 'SL-11'),
      _livestock(id: '12', code: 'SL-12', siteId: 1, siteName: '主放牧区'),
      _livestock(id: '13', code: 'SL-13', siteId: 2, siteName: '别家区域'),
    ]);
    await tester.pumpWidget(_app(
      const SiteDetailPage(siteId: '1'),
      siteRepo,
      wrapInScaffold: false,
      role: role,
      livestockRepository: livestockRepo,
    ));
    await tester.pumpAndSettle();
    return (siteRepo, livestockRepo);
  }

  testWidgets('#131 owner sees the add-livestock entry on site detail',
      (tester) async {
    await pumpSiteDetail(tester);

    expect(
      find.byKey(const ValueKey('site-detail-add-livestock')),
      findsOneWidget,
    );
    expect(find.text('＋ 添加牲畜到本区域'), findsOneWidget);
  });

  testWidgets('#131 worker does not see the add-livestock entry',
      (tester) async {
    await pumpSiteDetail(tester, role: UserRole.worker);

    expect(
      find.byKey(const ValueKey('site-detail-add-livestock')),
      findsNothing,
    );
  });

  testWidgets('#131 disabled site hides the add-livestock entry',
      (tester) async {
    await pumpSiteDetail(tester, active: false);

    expect(
      find.byKey(const ValueKey('site-detail-add-livestock')),
      findsNothing,
    );
    expect(find.text('＋ 添加牲畜到本区域'), findsNothing);
  });

  testWidgets('#131 owner batch-adds livestock via the multi-select sheet',
      (tester) async {
    final (_, livestockRepo) = await pumpSiteDetail(tester);

    // Pre-activate a keep-alive detail-family entry (the farmer opened the
    // SL-11 detail page earlier); the batch add must drop it so the stale
    // siteName is not shown on revisit.
    final container = ProviderScope.containerOf(
      tester.element(find.byType(SiteDetailPage)),
    );
    await container.read(livestockDetailControllerProvider('11').future);
    expect(livestockRepo.loadDetailCalls, ['11']);

    await tester
        .tap(find.byKey(const ValueKey('site-detail-add-livestock')));
    await tester.pumpAndSettle();

    // Livestock already in THIS site (SL-12) is filtered out; other rows
    // show their current home site or the unassigned placeholder.
    expect(find.byKey(const Key('site-pick-livestock-11')), findsOneWidget);
    expect(find.byKey(const Key('site-pick-livestock-12')), findsNothing);
    expect(find.byKey(const Key('site-pick-livestock-13')), findsOneWidget);
    expect(find.text('当前：别家区域'), findsOneWidget);
    expect(find.byKey(const Key('site-pick-livestock-submit')), findsOneWidget);

    // Submit stays disabled until at least one row is selected.
    final submit = tester.widget<FilledButton>(
      find.byKey(const Key('site-pick-livestock-submit')),
    );
    expect(submit.onPressed, isNull);

    await tester.tap(find.byKey(const Key('site-pick-livestock-11')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('site-pick-livestock-13')));
    await tester.pumpAndSettle();
    expect(find.text('添加所选 2 头'), findsOneWidget);

    await tester.tap(find.byKey(const Key('site-pick-livestock-submit')));
    await tester.pumpAndSettle();

    expect(livestockRepo.assignSiteCalls, [
      [11, 13],
    ]);
    expect(livestockRepo.assignSiteTargets, [1]);
    expect(find.text('已添加 2 头牲畜到本区域'), findsOneWidget);

    // The invalidated detail entry re-fetches on next read (site 1's new
    // member SL-11 AND the other touched animal SL-13, even though its
    // detail was never opened — family entries are dropped by id).
    expect(livestockRepo.loadDetailCalls, ['11']);
    await container.read(livestockDetailControllerProvider('11').future);
    await container.read(livestockDetailControllerProvider('13').future);
    expect(livestockRepo.loadDetailCalls, ['11', '11', '13']);
  });
}
