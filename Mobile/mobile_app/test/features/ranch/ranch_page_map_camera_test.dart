import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/gestures.dart' show PointerDeviceKind;
import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:latlong2/latlong.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_models.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// GitLab #59 camera behaviour on the ranch map, re-established after the
/// site-monitoring rework (6d4044cb) deleted
/// ranch_page_fence_source_card_test.dart together with the deselect
/// coverage. Deployed-build verification (2026-12-14) showed the blank-tap
/// deselect leaving the camera wherever the selection fit had put it, so
/// "map-tap select → fit" and "blank-tap deselect → whole-farm view" must
/// both stay under test.

/// dart:io HttpClient stub so NetworkImage widgets resolve to a 1x1 PNG
/// instead of throwing NetworkImageLoadException, which the flutter_test
/// zone counts as unexpected exceptions.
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

/// Fake that skips the polling/transport machinery (periodic timer +
/// websocket) which would hang the fake-async widget-test zone. Carries TWO
/// fences: far enough apart that the whole-farm bounds differ from the
/// selected-fence bounds, so "camera restored" is observable on screen.
class _FakeSignalSyncController extends SignalSyncController {
  @override
  SignalSyncState build() => const SignalSyncState(
        farmId: 'F1',
        fences: {
          '7': _northSignalFence,
          '8': _southSignalFence,
        },
        mapLoaded: true,
      );
}

class _FakeRanchController extends RanchController {
  _FakeRanchController(this._overview);
  final RanchOverview _overview;

  @override
  Future<RanchOverview> build() async => _overview;
}

const _northSignalFence = MapFenceSignal(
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

const _southSignalFence = MapFenceSignal(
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

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId('F1');
    HttpOverrides.global = _ImageHttpOverrides();
  });
  tearDown(() {
    ApiClient.instance.setActiveFarmId(null);
    HttpOverrides.global = null;
  });

  http.Client catchAllClient() => MockClient((req) async => http.Response(
        jsonEncode({'code': 'OK', 'data': const {}}),
        200,
        headers: {'content-type': 'application/json; charset=utf-8'},
      ));

  PolygonLayer<String> mainFenceLayer(WidgetTester tester) =>
      tester.widget<PolygonLayer<String>>(
        find.byWidgetPredicate((w) => w is PolygonLayer<String>),
      );

  /// The 50m buffer band only paints while a fence is selected — a direct
  /// observable for the selection state.
  bool selectionVisible(WidgetTester tester) => tester
      .widgetList(
        find.byWidgetPredicate(
            (w) => w is PolygonLayer && w is! PolygonLayer<String>),
      )
      .isNotEmpty;

  Future<void> pumpRanchPage(WidgetTester tester) async {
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
              () => _FakeRanchController(
                RanchOverview(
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
                  fences: [
                    const RanchFenceData(
                      id: '7',
                      name: 'North Pasture',
                      active: true,
                      type: 'POLYGON',
                      colorValue: 0xFF4C9A5F,
                      points: [
                        LatLng(28.0, 112.0),
                        LatLng(28.01, 112.0),
                        LatLng(28.01, 112.01),
                      ],
                      // Backend JTS buffer ring (NIX-412): non-empty so the
                      // selected-fence band layer paints — the observable the
                      // test uses to detect the selection state.
                      bufferPoints: [
                        LatLng(27.9995, 111.9995),
                        LatLng(28.0105, 111.9995),
                        LatLng(28.0105, 112.0105),
                        LatLng(27.9995, 112.0105),
                      ],
                      areaHectares: 1,
                      livestockCount: 2,
                      version: 1,
                    ),
                  ],
                  livestockMarkers: const [],
                  alerts: const [],
                  fenceAlertSummary: const {},
                  healthAlertSummary: const {},
                  fenceZones: const [],
                ),
              ),
            ),
            signalSyncControllerProvider.overrideWith(
              _FakeSignalSyncController.new,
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
    }, catchAllClient);
  }

  testWidgets(
      'real gesture chain: polygon tap selects+fits; blank miss restores (#59)',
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

    await pumpRanchPage(tester);

    // Select North Pasture by tapping the painted polygon — the real
    // gesture chain (pointer down runs the layer hit test, which sets the
    // hitNotifier and drives the same pipeline the deployed build uses).
    // The painted polygon follows the tile datum: under AMap probing the
    // vertices are GCJ-02, so aim the camera and the tap at the GCJ centre
    // (the widget centre — the camera is moved there first), otherwise the
    // tap lands on the raw-WGS position and misses the painted ring.
    const northCenterWgs = LatLng(28.005, 112.0033);
    final northCenterGcj = CoordTransform.wgs84ToGcj02(northCenterWgs);
    final mapController = tester
        .widget<FlutterMap>(find.byType(FlutterMap))
        .mapController!;
    mapController.move(northCenterGcj, 15);
    await settle();
    // The camera centre now sits on the painted polygon centre; its global
    // position is the map viewport centre (below the app bar).
    final mapRender = tester.renderObject<RenderBox>(
      find.byWidgetPredicate((w) => w is FlutterMap),
    );
    final centreGlobal = mapRender.localToGlobal(
      Offset(mapRender.size.width / 2, mapRender.size.height / 2),
    );
    expect(
      centreGlobal.dy,
      inInclusiveRange(70, 780),
      reason: 'fence centre must sit above the bottom sheet',
    );
    await tester.tapAt(centreGlobal);
    await settle();

    expect(
      selectionVisible(tester),
      isTrue,
      reason: 'tapping the painted fence polygon must select it',
    );

    // The selection fit must take South Pasture (~5 km away) out of the
    // visible area, so the whole-farm assertion can only pass if the camera
    // actually moves back.
    final cameraAfterSelect = tester
        .widget<FlutterMap>(find.byType(FlutterMap))
        .mapController!
        .camera;
    final southVertex = cameraAfterSelect.latLngToScreenOffset(
      const LatLng(27.95, 112.05),
    );
    expect(
      southVertex.dy > 825 || southVertex.dy < 47,
      isTrue,
      reason: 'selection fit must take South Pasture out of the visible area',
    );

    // Blank tap after the double-tap window: the fitted polygon fills the
    // viewport, so aim ABOVE its top edge (centre minus the fitted half
    // height plus margin) where the hit test provably misses. The painter's
    // hitNotifier then flips from the fence value to null — a real
    // ValueNotifier change, so the miss branch fires, clearing the
    // selection and restoring the whole-farm view.
    await tester.runAsync(
      () => Future.delayed(const Duration(milliseconds: 200)),
    );
    // Livestock markers sit inside the fence; the map's top-left corner is
    // clear of both the painted polygon and any marker gesture layer.
    await tester.tapAt(const Offset(100, 150));
    await settle();

    expect(
      selectionVisible(tester),
      isFalse,
      reason: 'tapping blank must clear the selection',
    );
    expectWholeFarmVisible();
  });

  testWidgets(
      'hit pipeline state machine: hit keeps, miss clears and restores (#59)',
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

    await pumpRanchPage(tester);
    final state = tester.state(find.byType(RanchPage));

    // Hit: select + fit.
    (state as dynamic).debugHandlePolygonHit(hitFenceId: '7');
    await settle();
    expect(selectionVisible(tester), isTrue);

    // Miss: clear + restore.
    (state as dynamic).debugHandlePolygonHit(hitFenceId: null);
    await settle();
    expect(selectionVisible(tester), isFalse);
    expectWholeFarmVisible();

    // Re-hit, then repeat-hit the SAME fence: the selection must survive
    // (a repeat hit of the already-selected fence early-returns in
    // _handleMapPointerDown, so nothing resets the selection).
    (state as dynamic).debugHandlePolygonHit(hitFenceId: '7');
    await settle();
    (state as dynamic).debugHandlePolygonHit(hitFenceId: '7');
    await settle();
    expect(
      selectionVisible(tester),
      isTrue,
      reason: 'repeat-hitting the selected fence must keep it selected',
    );

    // Press away: a blank press clears the selection at press time — there
    // is no delayed-tap window anymore (the old 700 ms recentFenceTap guard
    // and its selecting-tap self-deselect hazard died with the onTap path;
    // GitLab #59 round 2 rationale is preserved by acting at pointer-down).
    await tester.tapAt(const Offset(100, 150));
    await settle();
    expect(
      selectionVisible(tester),
      isFalse,
      reason: 'a blank press must clear the selection',
    );
    expectWholeFarmVisible();

    // A blank press with nothing selected must be a no-op: the whole-farm
    // camera stays exactly where it was.
    final cameraBefore = tester
        .widget<FlutterMap>(find.byType(FlutterMap))
        .mapController!
        .camera;
    await tester.tapAt(const Offset(100, 150));
    await settle();
    final cameraAfter = tester
        .widget<FlutterMap>(find.byType(FlutterMap))
        .mapController!
        .camera;
    expect(cameraAfter.center, cameraBefore.center);
    expect(cameraAfter.zoom, cameraBefore.zoom);
    expectWholeFarmVisible();
  });

  testWidgets(
      'mouse hover across fences must not select, deselect, or move the '
      'camera (web regression)', (tester) async {
    Future<void> settle() async {
      for (var i = 0; i < 4; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
    }

    ({LatLng center, double zoom}) cameraNow(WidgetTester tester) {
      final camera = tester
          .widget<FlutterMap>(find.byType(FlutterMap))
          .mapController!
          .camera;
      return (center: camera.center, zoom: camera.zoom);
    }

    await pumpRanchPage(tester);
    final mapController = tester
        .widget<FlutterMap>(find.byType(FlutterMap))
        .mapController!;
    final initialCamera = cameraNow(tester);

    // The reported web regression: moving the mouse across the ranch map
    // made the camera swing between the fence fit and the whole-farm view,
    // because the polygon hit test also runs for hover moves and the old
    // pipeline reacted to every notifier write. Reproduce the travel: a
    // mouse pointer sweeping across the North Pasture polygon and the
    // blank space around it.
    const northCenterWgs = LatLng(28.005, 112.0033);
    final northCenterGcj = CoordTransform.wgs84ToGcj02(northCenterWgs);
    final fenceScreen = mapController.camera.latLngToScreenOffset(
      northCenterGcj,
    );
    final gesture = await tester.createGesture(kind: PointerDeviceKind.mouse);
    await gesture.addPointer(location: fenceScreen - const Offset(60, 40));
    await tester.pump();
    for (var i = 1; i <= 8; i++) {
      // Walk a zig-zag through the polygon and out over blank map.
      await gesture.moveBy(
        Offset(i.isEven ? 18 : -14, 12),
      );
      await tester.pump(const Duration(milliseconds: 16));
    }
    await settle();

    expect(
      selectionVisible(tester),
      isFalse,
      reason: 'hovering a fence must not select it',
    );
    expect(cameraNow(tester).center, initialCamera.center,
        reason: 'hovering must not move the camera');
    expect(cameraNow(tester).zoom, initialCamera.zoom);

    // A real press still selects (the pipeline is press-gated, not dead).
    await tester.tapAt(fenceScreen);
    await settle();
    expect(
      selectionVisible(tester),
      isTrue,
      reason: 'pressing the fence after hover travel must select it',
    );
    final fittedCamera = cameraNow(tester);
    expect(fittedCamera.zoom, greaterThan(initialCamera.zoom));

    // The money shot: hovering AWAY from the selected fence must neither
    // clear the selection (deselect rides on press only) nor restore the
    // whole-farm view — this exact sequence was the wild jumping.
    await gesture.moveBy(const Offset(-160, -100));
    await tester.pump(const Duration(milliseconds: 16));
    await gesture.moveBy(const Offset(-60, -40));
    await tester.pump(const Duration(milliseconds: 16));
    await settle();

    expect(
      selectionVisible(tester),
      isTrue,
      reason: 'hovering off the selected fence must keep it selected',
    );
    expect(cameraNow(tester).center, fittedCamera.center);
    expect(cameraNow(tester).zoom, fittedCamera.zoom);

    await gesture.removePointer();
  });
}
