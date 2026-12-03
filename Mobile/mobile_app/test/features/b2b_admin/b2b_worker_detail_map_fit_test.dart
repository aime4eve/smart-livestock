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

import 'package:hkt_livestock_agentic/core/map/fence_camera.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/domain/b2b_worker_management_repository.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_worker_detail_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_worker_management_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// GitLab #59 residue on the B-side worker detail page: _MapPreview mounts
/// while the page data is still in flight (empty fences, no tile provider),
/// so its initState post-frame fit has nothing to aim at and returns early.
/// When the overview/tile data finally arrives via setState, the camera must
/// be re-fitted to the fence bounds in the painted datum (GCJ-02 on 高德
/// tiles) instead of staying at the initial center.

const _fenceVertices = [
  LatLng(28.0, 112.0),
  LatLng(28.1, 112.0),
  LatLng(28.1, 112.1),
];

/// 1x1 transparent PNG served for every tile NetworkImage request.
final _transparentImage = base64Decode(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==',
);

class _ImageHttpOverrides extends HttpOverrides {
  @override
  HttpClient createHttpClient(SecurityContext? context) => _ImageHttpClient();
}

class _ImageHttpClient extends Fake implements HttpClient {
  // Fields flutter's NetworkImage machinery touches on the shared client;
  // leaving them to Fake's noSuchMethod surfaces UnimplementedError noise.
  @override
  bool autoUncompress = true;
  @override
  Duration idleTimeout = const Duration(seconds: 15);
  @override
  Duration? connectionTimeout;
  @override
  int? maxConnectionsPerHost;
  @override
  bool Function(X509Certificate cert, String host, int port)?
      badCertificateCallback;
  @override
  String Function(Uri url)? findProxy;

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

/// Fakes the B2B management data so the page content (including _MapPreview)
/// mounts immediately while the map overview HTTP call stays gated.
class _FakeWorkerRepo implements B2bWorkerManagementRepository {
  const _FakeWorkerRepo();

  @override
  Future<B2bWorkerManagementViewData> getSubFarms() async =>
      const B2bWorkerManagementViewData(
        subFarms: [
          B2bSubFarm(id: 'F1', name: '演示牧场', workerCount: 1, livestockCount: 3),
        ],
        totalWorkers: 1,
      );

  @override
  Future<List<B2bSubFarmWorker>> getSubFarmWorkers(String farmId) async =>
      const [];

  @override
  Future<bool> assignWorker(String farmId, String workerId) async =>
      throw UnimplementedError();
  @override
  Future<bool> removeWorker(String farmId, String workerId) async =>
      throw UnimplementedError();
  @override
  Future<List<B2bSubFarmWorker>> getAvailableWorkers() async =>
      throw UnimplementedError();
  @override
  Future<B2bSubFarmWorker> createWorker({
    required String name,
    required String password,
    String? phone,
    String? account,
    String? email,
    String? username,
  }) async =>
      throw UnimplementedError();
  @override
  Future<B2bSubFarmWorker> updateWorker(String userId,
      {String? name, String? phone}) async =>
      throw UnimplementedError();
  @override
  Future<bool> updateWorkerStatus(String userId, String status) async =>
      throw UnimplementedError();
  @override
  Future<bool> resetWorkerPassword(String userId, String newPassword) async =>
      throw UnimplementedError();
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    HttpOverrides.global = _ImageHttpOverrides();
  });
  tearDown(() {
    HttpOverrides.global = null;
  });

  Future<http.Response> okJson(Map<String, dynamic> data) async => http.Response(
        jsonEncode({'code': 'OK', 'data': data}),
        200,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );

  testWidgets(
      'worker-detail map camera refits to the fence bounds when async data '
      'arrives after mount', (tester) async {
    // Holds /map/overview until the pre-data frame has been rendered, so the
    // "map mounted before data" window is explicit and deterministic.
    final overviewGate = Completer<void>();

    // Deterministic GCJ-02 tile source: shouldTransformAt() is true for any
    // point (online 高德, no local mbtiles), so the painted datum is fixed.
    final gcjProvider = SmartTileProvider(
      mbtilesProviders: const [],
      onlineUrl: 'https://tiles.example.com/{z}/{x}/{y}.png',
      onlineIsGcj02: true,
    );
    debugTileProviderOverride = gcjProvider;
    addTearDown(() => debugTileProviderOverride = null);

    tester.view.physicalSize = const Size(430, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await http.runWithClient(() async {
      await tester.pumpWidget(
        ProviderScope(
          overrides: [
            b2bWorkerManagementRepositoryProvider
                .overrideWithValue(const _FakeWorkerRepo()),
          ],
          child: const MaterialApp(
            locale: Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: B2bWorkerDetailPage(farmId: 'F1'),
          ),
        ),
      );

      // Phase 1: the page content is up and _MapPreview is mounted with
      // EMPTY fences and a null tile provider (loaded=false placeholder).
      // Farm JSON carries no lat/lng, so farmCenter stays null too.
      for (var i = 0;
          i < 40 &&
              find.byKey(const Key('page-b2b-worker-detail')).evaluate().isEmpty;
          i++) {
        await tester.pump(const Duration(milliseconds: 25));
      }
      expect(find.byKey(const Key('page-b2b-worker-detail')), findsOneWidget);
      expect(find.byType(FlutterMap), findsNothing);

      // Phase 2: deliver the overview data. The parent setState flips
      // loaded=true and hands fences + the GCJ-02 provider to the already
      // mounted _MapPreview in one go.
      overviewGate.complete();
      for (var i = 0; i < 10; i++) {
        await tester.pump(const Duration(milliseconds: 100));
      }
    }, () => MockClient((request) async {
      final path = request.url.path;
      if (path.endsWith('/map/overview')) {
        await overviewGate.future;
        return okJson({
          'fences': [
            {
              'id': 1,
              'name': '北栏区',
              'active': true,
              'fenceType': 'sub',
              'color': '#4C9A5F',
              'vertices': [
                for (final p in _fenceVertices)
                  {'lat': p.latitude, 'lng': p.longitude},
              ],
            },
          ],
        });
      }
      if (path.endsWith('/farms/F1')) {
        // No latitude/longitude → farmCenter stays null → the map's
        // initial center is the hardcoded fallback, clearly off-fence.
        return okJson({'id': 'F1', 'name': '演示牧场'});
      }
      if (path.endsWith('/tile-source')) return okJson({'value': []});
      if (path.endsWith('/tile-status')) return okJson({'regions': []});
      return okJson(const {});
    }));

    expect(find.byType(FlutterMap), findsOneWidget);
    final camera = tester
        .widget<FlutterMap>(find.byType(FlutterMap))
        .mapController!
        .camera;

    // Same computation as _MapPreviewState._fitBounds: the polygon layer
    // paints fenceDisplayPoints(gcjTiles: true), so the fitted camera center
    // must be the display-datum bounds center (symmetric padding → exact
    // projected midpoint; sub-pixel rounding stays within 1e-4 degrees).
    final displayPoints = fenceDisplayPoints(_fenceVertices, gcjTiles: true);
    final expected = LatLngBounds.fromPoints(displayPoints).center;
    expect(
      camera.center.latitude,
      closeTo(expected.latitude, 1e-4),
      reason: 'once the async fences/tile provider arrive, the camera must be '
          're-fitted to the painted fence bounds instead of staying at the '
          'initial center (initialCenter is the GCJ-02 fallback '
          '(28.229, 112.938), ~0.2° away from the fence)',
    );
    expect(
      camera.center.longitude,
      closeTo(expected.longitude, 1e-4),
      reason: 'once the async fences/tile provider arrive, the camera must be '
          're-fitted to the painted fence bounds instead of staying at the '
          'initial center',
    );
  });
}
