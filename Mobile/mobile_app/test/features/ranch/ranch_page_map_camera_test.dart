import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/material.dart';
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
      'map-tap selection fits the fence; blank tap restores the whole farm (#59)',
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

    // Selection through the map hit pipeline (the surviving entry after the
    // site-monitoring rework removed the list-row selection): fitCamera
    // aims at the selected fence and South Pasture (~5 km away) leaves the
    // viewport, so the whole-farm assertion below can only pass if the
    // camera actually moves back.
    final state = tester.state(find.byType(RanchPage));
    (state as dynamic).debugHandlePolygonHit(hitFenceId: '7');
    await settle();
    expect(
      selectionVisible(tester),
      isTrue,
      reason: 'polygon hit must select the fence',
    );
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

    // Blank tap path A — real gesture through the map-level onTap: after
    // the double-tap detection window has passed (runAsync advances the
    // real wall clock), a blank tap must clear the selection AND restore
    // the whole-farm view (d29c0169).
    await tester.runAsync(
      () => Future.delayed(const Duration(milliseconds: 200)),
    );
    await tester.tapAt(const Offset(215, 500));
    await settle();

    expect(
      selectionVisible(tester),
      isFalse,
      reason: 'tapping blank must clear the selection',
    );
    expectWholeFarmVisible();

    // Blank tap path B — the hitNotifier miss itself (the fix under test):
    // the layer hit test runs at pointer-down, ahead of the tap
    // recognizer's double-tap window, so the restore must fire even when
    // the tap lands inside that window (the natural "select, then tap
    // away" rhythm that used to leave the camera parked).
    (state as dynamic).debugHandlePolygonHit(hitFenceId: '7');
    await settle();
    expect(selectionVisible(tester), isTrue);

    (state as dynamic).debugHandlePolygonHit(hitFenceId: null);
    await settle();

    expect(
      selectionVisible(tester),
      isFalse,
      reason: 'a blank-tap miss must clear the selection',
    );
    expectWholeFarmVisible();
  });
}
