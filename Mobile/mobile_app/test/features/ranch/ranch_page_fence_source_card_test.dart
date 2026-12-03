import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/foundation.dart' show listEquals;
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:latlong2/latlong.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/fence_buffer_layer.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_models.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_fence_tab.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// dart:io HttpClient stub so NetworkImage widgets (farm header etc.)
/// resolve to a 1x1 PNG instead of throwing NetworkImageLoadException,
/// which the flutter_test zone counts as unexpected exceptions.
/// 1x1 transparent PNG bytes (kTransparentImage equivalent).
final _transparentImage = base64Decode(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==',
);

class _ImageHttpOverrides extends HttpOverrides {
  @override
  HttpClient createHttpClient(SecurityContext? context) => _ImageHttpClient();
}

class _ImageHttpClient extends Fake implements HttpClient {
  @override
  Future<HttpClientRequest> getUrl(Uri url) async => _ImageHttpRequest();
  @override
  void close({bool force = false}) {}
}

class _ImageHttpRequest extends Fake implements HttpClientRequest {
  @override
  final HttpHeaders headers = _ImageHttpHeaders();
  @override
  Future<HttpClientResponse> close() async => _ImageHttpResponse();
}

class _ImageHttpHeaders extends Fake implements HttpHeaders {
  @override
  void add(String name, Object value, {bool preserveHeaderCase = false}) {}
  @override
  void set(String name, Object value, {bool preserveHeaderCase = false}) {}
}

class _ImageHttpResponse extends Fake implements HttpClientResponse {
  @override
  int get statusCode => 200;
  @override
  int get contentLength => _transparentImage.length;
  @override
  bool get isRedirect => false;
  @override
  List<RedirectInfo> get redirects => const [];
  @override
  HttpClientResponseCompressionState get compressionState =>
      HttpClientResponseCompressionState.notCompressed;
  @override
  StreamSubscription<List<int>> listen(
    void Function(List<int> event)? onData, {
    Function? onError,
    void Function()? onDone,
    bool? cancelOnError,
  }) =>
      Stream<List<int>>.value(_transparentImage).listen(
        onData,
        onError: onError,
        onDone: onDone,
        cancelOnError: cancelOnError,
      );
}

/// Fakes that skip the polling/transport machinery (3s periodic timer +
/// websocket) which would hang the fake-async widget-test zone.
class _FakeSignalSyncController extends SignalSyncController {
  _FakeSignalSyncController([this.extraFences = const {}]);

  final Map<String, MapFenceSignal> extraFences;

  @override
  SignalSyncState build() => SignalSyncState(
        farmId: 'F1',
        fences: {'7': _signalFence, ...extraFences},
        mapLoaded: true,
      );
}

/// Publishes a caller-chosen sync state (e.g. the permission-denied one).
class _StateSignalSyncController extends SignalSyncController {
  _StateSignalSyncController(this._state);

  final SignalSyncState _state;

  @override
  SignalSyncState build() => _state;
}

class _FakeRanchController extends RanchController {
  _FakeRanchController(this._overview);
  final RanchOverview _overview;

  @override
  Future<RanchOverview> build() async => _overview;
}

const _signalFence = MapFenceSignal(
  fenceId: '7',
  name: 'North Pasture',
  revision: 1,
  status: 'OK',
  activeAlertTypes: [],
  livestockCount: 2,
  active: true,
  color: '#4C9A5F',
  fenceType: 'sub',
  version: 1,
  geometry: [
    [28.0, 112.0],
    [28.01, 112.0],
    [28.01, 112.01],
  ],
);

/// Second fence used only by the deselect-restore test: far enough from
/// 'North Pasture' (~5 km) that the whole-farm bounds differ from the
/// selected-fence bounds, so "camera restored" is observable on screen.
const _secondSignalFence = MapFenceSignal(
  fenceId: '8',
  name: 'South Pasture',
  revision: 1,
  status: 'OK',
  activeAlertTypes: [],
  livestockCount: 0,
  active: true,
  color: '#2196F3',
  fenceType: 'sub',
  version: 1,
  geometry: [
    [27.95, 112.05],
    [27.955, 112.05],
    [27.955, 112.055],
  ],
);

/// Task 5 follow-up: the ranch fence tab renders signal-geometry fences
/// (ranchMapGeometryProvider), which carry no generation provenance of their
/// own. RanchPage merges `generationMetadata` from overview.fences by id so
/// the detail card's "generation source" section renders (spec §4.3).
/// NIX-412: the backend JTS bufferPolygon rides the same overview merge —
/// signal fences carry only the fence body, so without the by-id merge the
/// warning band layer would silently skip every fence.
void main() {
  // Backend-computed buffer ring (JTS output echoed by ranch-overview).
  const overviewBufferRing = [
    LatLng(27.9995, 111.9995),
    LatLng(28.0105, 111.9995),
    LatLng(28.0105, 112.0105),
    LatLng(27.9995, 112.0105),
  ];
  const metadata = <String, dynamic>{
    'method': 'DEVICE_TRACK',
    'deviceIds': [101, 102],
    'startTime': '2026-10-29T00:00:00Z',
    'endTime': '2026-11-11T00:00:00Z',
    'rawPointCount': 16088,
    'usedPoints': 7412,
    'outlierTrimmed': 371,
    'hullMethod': 'concave',
    'generatedAt': '2026-11-11T08:00:00Z',
  };

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId('F1');
    HttpOverrides.global = _ImageHttpOverrides();
  });
  tearDown(() {
    ApiClient.instance.setActiveFarmId(null);
    HttpOverrides.global = null;
  });

  RanchFenceData overviewFence({
    Map<String, dynamic>? meta,
    List<LatLng> buffer = const [],
  }) => RanchFenceData(
        id: '7',
        name: 'North Pasture',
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
        generationMetadata: meta,
        bufferPoints: buffer,
      );

  RanchOverview overview({
    bool withMetadata = true,
    bool withBuffer = true,
  }) => RanchOverview(
        overallStats: const RanchOverviewStats(
          totalLivestock: 2,
          healthyRate: 1.0,
          alertCount: 0,
          criticalCount: 0,
          deviceOnlineRate: 1.0,
          inFenceRate: 1.0,
        ),
        sceneSummary: RanchSceneSummary.fromJson(null),
        pendingTasks: const [],
        // withMetadata=false models a signal fence with NO matching
        // overview fence (merge misses → metadata stays null). withBuffer=
        // false models the overview fence lacking a stored buffer ring
        // (merge misses → empty bufferPoints → band silently skipped).
        fences: withMetadata
            ? [
                overviewFence(
                  meta: metadata,
                  buffer: withBuffer ? overviewBufferRing : const [],
                ),
              ]
            : const [],
        livestockMarkers: const [],
        alerts: const [],
        fenceAlertSummary: const {},
        healthAlertSummary: const {},
        fenceZones: const [],
      );

  http.Client catchAllClient() => MockClient((req) async => http.Response(
        jsonEncode({'code': 'OK', 'data': const {}}),
        200,
        headers: {'content-type': 'application/json; charset=utf-8'},
      ));

  Future<void> pumpRanchPage(
    WidgetTester tester, {
    required bool withMetadata,
    bool withBuffer = true,
    SignalSyncController Function() signalSync = _FakeSignalSyncController.new,
    bool openFenceTab = true,
    bool selectFence = true,
    bool twoFences = false,
  }) async {
    tester.view.physicalSize = const Size(430, 1400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await http.runWithClient(() async {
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
            ranchControllerProvider.overrideWith(
              () => _FakeRanchController(overview(
                withMetadata: withMetadata,
                withBuffer: withBuffer,
              )),
            ),
            signalSyncControllerProvider.overrideWith(
              twoFences
                  ? () => _FakeSignalSyncController(const {
                        '8': _secondSignalFence,
                      })
                  : signalSync,
            ),
          ],
          child: const MaterialApp(
            locale: Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: RanchPage(),
          ),
        ),
      );
      // Bounded pumps: the breathing animation (repeat) starts once a fence
      // is selected, so pumpAndSettle would time out afterwards.
      for (var i = 0; i < 8; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
      if (!openFenceTab) return;
      // Switch the bottom sheet to the fence tab (围栏). '围栏' also heads
      // the overview section, so take the tab label (first in tree order).
      await tester.tap(find.text('围栏').first);
      for (var i = 0; i < 4; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
      if (!selectFence) return;
      // Select the fence to open the detail card. The map also paints a
      // name chip (IgnorePointer), so scope the tap to the fence tab list.
      final listItemName = find.descendant(
        of: find.byType(RanchFenceTab),
        matching: find.text('North Pasture'),
      );
      await tester.ensureVisible(listItemName.first);
      await tester.pump(const Duration(milliseconds: 120));
      await tester.tap(listItemName.first);
      for (var i = 0; i < 4; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
    }, catchAllClient);
  }

  testWidgets(
      'signal fence with matching overview metadata renders the source card',
      (tester) async {
    await pumpRanchPage(tester, withMetadata: true);
    expect(
      find.byKey(const Key('fence-generation-source-card')),
      findsOneWidget,
    );
    expect(find.text('生成来源'), findsOneWidget);
    expect(find.text('2 台设备'), findsOneWidget);
  });

  testWidgets(
      'signal fence without matching overview fence hides the source card',
      (tester) async {
    await pumpRanchPage(tester, withMetadata: false);
    // Detail card is open (name pill visible) but no source card.
    expect(find.text('North Pasture'), findsWidgets);
    expect(
      find.byKey(const Key('fence-generation-source-card')),
      findsNothing,
    );
  });
  // 缓冲带聚焦（2026-11-13 用户裁决）：50m 橙色缓冲带只在选中某个围栏时
  // 显示该围栏的；未选中任何围栏时整体隐藏（多围栏缓冲带常显=视觉噪声）。
  // 断言锚点=FenceBufferLayer 是否出现在牧场页 widget 树。
  testWidgets('buffer layer shows while a fence is selected (pumpRanchPage '
      'opens the detail card by default)', (tester) async {
    await pumpRanchPage(tester, withMetadata: true);
    // pumpRanchPage 已选中围栏（打开详情卡是源卡断言前提）→ 缓冲带层出现。
    expect(find.byType(FenceBufferLayer), findsOneWidget);
  });

  testWidgets('buffer layer hides after deselecting the fence', (tester) async {
    await pumpRanchPage(tester, withMetadata: true);
    expect(find.byType(FenceBufferLayer), findsOneWidget);
    // 取消选中（点详情卡头部「收起」按钮）→ 缓冲带层随之隐藏。
    await tester.tap(find.text('收起').first);
    for (var i = 0; i < 4; i++) {
      await tester.pump(const Duration(milliseconds: 120));
    }
    expect(find.byType(FenceBufferLayer), findsNothing);
  });

  // NIX-412 geometry single-source: the band's outer ring must be the
  // overview-merged backend JTS bufferPolygon (merged by id into the signal
  // fence), with the signal fence body as the hole. FenceBufferLayer renders
  // SizedBox.shrink when the merge misses, so anchor the assertion to the
  // descendant PolygonLayer, not the layer widget itself.
  testWidgets('selected fence renders the band from the overview-merged '
      'buffer ring', (tester) async {
    await pumpRanchPage(tester, withMetadata: true);
    final bandLayer = find.descendant(
      of: find.byType(FenceBufferLayer),
      matching: find.byType(PolygonLayer),
    );
    expect(bandLayer, findsOneWidget);
    final polygons = tester.widget<PolygonLayer>(bandLayer).polygons;
    expect(polygons, hasLength(1));
    // shouldTransform depends on tile connectivity probing (AutoNavi online
    // reachable locally → GCJ-02; CI runners have no egress → raw WGS-84),
    // so the environment-dependent transform may NOT be a deterministic
    // assertion input. What must hold everywhere: the ring is EXACTLY the
    // overview-merged geometry (raw or transformed, never anything else)
    // and ring + hole share the same coordinate space (no misaligned band).
    const rawRing = overviewBufferRing;
    final gcjRing = CoordTransform.wgs84ToGcj02All(rawRing);
    const rawHole = [
      LatLng(28.0, 112.0),
      LatLng(28.01, 112.0),
      LatLng(28.01, 112.01),
    ];
    final gcjHole = CoordTransform.wgs84ToGcj02All(rawHole);
    final ringGcj = listEquals(polygons.single.points, gcjRing);
    expect(
      ringGcj || listEquals(polygons.single.points, rawRing),
      isTrue,
      reason: 'band ring must be the overview-merged backend geometry, '
          'either raw WGS-84 (offline tiles) or its GCJ-02 transform '
          '(AutoNavi online) — nothing else',
    );
    expect(
      polygons.single.holePointsList!.single,
      ringGcj ? gcjHole : rawHole,
    );
  });

  testWidgets('overview fence without a buffer ring skips the band entirely',
      (tester) async {
    await pumpRanchPage(tester, withMetadata: true, withBuffer: false);
    // Layer widget exists (selected) but renders nothing — no PolygonLayer
    // under it, never a client-side recomputed ring.
    expect(find.byType(FenceBufferLayer), findsOneWidget);
    expect(
      find.descendant(
        of: find.byType(FenceBufferLayer),
        matching: find.byType(PolygonLayer),
      ),
      findsNothing,
    );
  });

  // Permission-denied fallback (ruling 2026-11-24): when the live-signal
  // endpoint refuses the caller the signal store holds no fence geometry, so
  // the map paints the fences the overview payload already delivered (same
  // geometry, snapshot counts, no live status) instead of an empty map.
  // Issue #26 extends the fallback to the window before the first successful
  // live frame (not loaded yet); a store that HAS loaded and holds no fences
  // still draws nothing — an empty farm is then the truth, not a first-frame
  // gap.
  const forbiddenBannerText = '当前账号无权获取该牧场的实时信号，实时位置与状态不可用';

  PolygonLayer<String> mainFenceLayer(WidgetTester tester) =>
      tester.widget<PolygonLayer<String>>(
        // With no fence selected the page paints exactly one typed layer; the
        // buffer band's own layer is untyped and must not match here.
        find.byWidgetPredicate((w) => w is PolygonLayer<String>),
      );

  testWidgets('refused live signals fall back to the overview fences', (
    tester,
  ) async {
    await pumpRanchPage(
      tester,
      withMetadata: true,
      selectFence: false,
      signalSync: () => _StateSignalSyncController(
        const SignalSyncState(farmId: 'F1', stale: true, forbidden: true),
      ),
    );

    final polygons = mainFenceLayer(tester).polygons;
    expect(polygons, hasLength(1));
    expect(polygons.single.hitValue, '7');
    // The fallback fence gets its name chip on the map...
    expect(find.text('North Pasture'), findsWidgets);
    // ...is listed in the fence tab...
    expect(
      find.descendant(
        of: find.byType(RanchFenceTab),
        matching: find.text('North Pasture'),
      ),
      findsOneWidget,
    );
    // ...and the banner states the denial instead of promising a recovery.
    expect(find.text(forbiddenBannerText), findsOneWidget);
    expect(find.text('实时信号同步中断，正在自动恢复'), findsNothing);
    expect(find.text('立即重试'), findsNothing);
  });

  testWidgets(
      'overview fences stay undrawn once the signal store has loaded empty', (
    tester,
  ) async {
    // Loaded-and-empty (mapLoaded: true), not the pre-first-frame gap: the
    // store answered successfully and holds no fences, so an empty map is
    // truthful and the overview fallback must NOT kick in (issue #26 only
    // covers the not-yet-loaded window).
    await pumpRanchPage(
      tester,
      withMetadata: true,
      openFenceTab: false,
      signalSync: () => _StateSignalSyncController(
        const SignalSyncState(farmId: 'F1', mapLoaded: true),
      ),
    );

    expect(mainFenceLayer(tester).polygons, isEmpty);
    expect(find.text('North Pasture'), findsNothing);
    expect(find.text(forbiddenBannerText), findsNothing);
  });

  testWidgets('first live frame not yet arrived → overview fences are listed',
      (tester) async {
    // Not loaded yet (mapLoaded: false, no fences in the store): the ranch
    // page must show the overview snapshot instead of a title with no rows,
    // while the banner stays quiet (no outage, no denial yet).
    await pumpRanchPage(
      tester,
      withMetadata: true,
      selectFence: false,
      signalSync: () =>
          _StateSignalSyncController(const SignalSyncState(farmId: 'F1')),
    );

    final polygons = mainFenceLayer(tester).polygons;
    expect(polygons, hasLength(1));
    expect(polygons.single.hitValue, '7');
    // The fallback fence gets its name chip on the map...
    expect(find.text('North Pasture'), findsWidgets);
    // ...and is listed in the fence tab...
    expect(
      find.descendant(
        of: find.byType(RanchFenceTab),
        matching: find.text('North Pasture'),
      ),
      findsOneWidget,
    );
    // ...while neither banner error text shows (nothing has failed yet).
    expect(find.text(forbiddenBannerText), findsNothing);
    expect(find.text('实时信号同步中断，正在自动恢复'), findsNothing);
  });

  // GitLab #59 regression: selecting a fence must aim the camera at the SAME
  // datum the polygon layer paints (GCJ-02 on 高德 tiles, raw WGS-84 on
  // offline/OSM tiles) and place the fence fully inside the visible area
  // above the bottom sheet. Asserted through the painted vertices' screen
  // positions, so it holds whether this environment's tile probing picks
  // GCJ-02 or WGS-84 tiles — a stale raw-WGS-84 camera target on GCJ-02
  // tiles is ~660 m (~300 px at zoom 16) off and fails either range.
  testWidgets(
      'selected fence is fitted above the bottom sheet in the painted datum',
      (tester) async {
    await pumpRanchPage(tester, withMetadata: true);
    final camera = tester
        .widget<FlutterMap>(find.byType(FlutterMap))
        .mapController!
        .camera;
    final painted = mainFenceLayer(tester).polygons.single.points;
    // Viewport is 430x1400 logical px; the sheet sits at snap 1 (40% height)
    // → its top edge is at y = 840. The camera fit must keep every painted
    // vertex inside [48, 1400-560-16] × [48, 430-48] (±1 px rounding).
    const sheetTop = 840.0;
    for (final vertex in painted) {
      final screen = camera.latLngToScreenOffset(vertex);
      expect(
        screen.dy,
        inInclusiveRange(47, sheetTop - 15),
        reason: 'painted fence vertex must sit fully above the bottom sheet',
      );
      expect(
        screen.dx,
        inInclusiveRange(47, 430 - 47),
        reason: 'painted fence vertex must respect the horizontal padding',
      );
    }
  });

  // GitLab #59 acceptance: deselecting a fence (list-card collapse AND a
  // blank map tap) restores the whole-farm view. With a second fence ~5 km
  // away the whole-farm bounds differ from the selected-fence bounds, so
  // "both fences' painted vertices are back inside the visible area" fails
  // if the camera was never restored (South Pasture stays ~1700 px off
  // screen at the selection fit).
  testWidgets(
      'deselecting restores the whole-farm view via collapse and blank tap',
      (tester) async {
    Future<void> settle() async {
      for (var i = 0; i < 4; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
    }

    void expectWholeFarmVisible() {
      final camera = tester
          .widget<FlutterMap>(find.byType(FlutterMap))
          .mapController!
          .camera;
      final polygons = mainFenceLayer(tester).polygons;
      expect(polygons, hasLength(2));
      for (final polygon in polygons) {
        for (final vertex in polygon.points) {
          final screen = camera.latLngToScreenOffset(vertex);
          expect(
            screen.dy,
            inInclusiveRange(47, 825),
            reason: 'whole-farm view: ${polygon.hitValue ?? 'band'} vertex '
                'must sit above the bottom sheet',
          );
          expect(
            screen.dx,
            inInclusiveRange(47, 383),
            reason: 'whole-farm view: ${polygon.hitValue ?? 'band'} vertex '
                'must respect the horizontal padding',
          );
        }
      }
    }

    await pumpRanchPage(tester, withMetadata: true, twoFences: true);

    // Path 1: collapse the selection via the detail card ('收起').
    await tester.tap(find.text('收起').first);
    await settle();
    expectWholeFarmVisible();

    // Path 2: re-select North Pasture, then tap a blank map spot (below the
    // fitted fence, above the bottom sheet at y=840).
    final northCard = find.descendant(
      of: find.byType(RanchFenceTab),
      matching: find.text('North Pasture'),
    );
    await tester.ensureVisible(northCard.first);
    await tester.pump(const Duration(milliseconds: 120));
    await tester.tap(northCard.first);
    await settle();
    await tester.tapAt(const Offset(215, 780));
    await settle();
    expectWholeFarmVisible();
  });
}
