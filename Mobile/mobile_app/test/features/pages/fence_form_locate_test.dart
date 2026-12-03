import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:geolocator/geolocator.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:latlong2/latlong.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/models/view_state.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_state.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/fence_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/fence_form_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Desensitised GPS fixture (Changsha area, uniform offset).
const _fix = LatLng(28.55, 112.75);

Position _positionOf(LatLng p) => Position(
      latitude: p.latitude,
      longitude: p.longitude,
      timestamp: DateTime.fromMillisecondsSinceEpoch(0),
      accuracy: 5,
      altitude: 0,
      altitudeAccuracy: 0,
      heading: 0,
      headingAccuracy: 0,
      speed: 0,
      speedAccuracy: 0,
    );

class _MockGeolocator extends GeolocatorPlatform {
  _MockGeolocator({
    required this.permission,
    this.throwOnGetCurrent = false,
  });

  final LocationPermission permission;
  final bool throwOnGetCurrent;

  @override
  Future<LocationPermission> checkPermission() async => permission;

  @override
  Future<LocationPermission> requestPermission() async => permission;

  @override
  Future<Position> getCurrentPosition({
    LocationSettings? locationSettings,
  }) async {
    if (throwOnGetCurrent) {
      throw Exception('location unavailable');
    }
    return _positionOf(_fix);
  }
}

/// Seeds the fence controller so its listenManual subscription never hits
/// the network; the locate feature itself does not read the fence list.
class _FakeFenceController extends FenceController {
  @override
  FenceState build() => const FenceState(
        fences: [
          FenceItem(
            id: '42',
            name: 'Zone A',
            type: FenceType.polygon,
            alarmEnabled: true,
            active: true,
            areaHectares: 1,
            livestockCount: 0,
            colorValue: 0xFF4C9A5F,
            points: [
              LatLng(28.0, 112.0),
              LatLng(28.01, 112.0),
              LatLng(28.01, 112.01),
            ],
          ),
        ],
        viewState: ViewState.normal,
      );
}

http.Client _okClient() => MockClient((req) async => http.Response(
      '{"code":"OK","data":{}}',
      200,
      headers: {'content-type': 'application/json; charset=utf-8'},
    ));

Future<SmartTileProvider> _tileProvider({required bool gcj}) =>
    SmartTileProvider.create(
      mbtilesProviders: const [],
      onlineUrl: 'https://tiles.invalid/{z}/{x}/{y}.png',
      onlineIsGcj02: gcj,
    );

void main() {
  late GeolocatorPlatform originalGeolocator;

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    originalGeolocator = GeolocatorPlatform.instance;
  });

  tearDown(() {
    GeolocatorPlatform.instance = originalGeolocator;
    debugTileProviderOverride = null;
  });

  Widget wrap() => ProviderScope(
        overrides: [
          initialSessionProvider.overrideWithValue(
            const AppSession.authenticated(
              role: UserRole.owner,
              accessToken: 'test-token',
              activeFarmId: 'F1',
            ),
          ),
          fenceControllerProvider.overrideWith(_FakeFenceController.new),
        ],
        child: const MaterialApp(
          locale: Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: FenceFormPage(),
        ),
      );

  Future<void> pumpForm(WidgetTester tester) async {
    // Tall viewport so the whole form (map included) stays on screen for taps.
    tester.view.physicalSize = const Size(430, 2200);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await http.runWithClient(() async {
      await tester.pumpWidget(wrap());
      for (var i = 0; i < 6; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
    }, _okClient);
  }

  /// Lets a snackbar's auto-dismiss timer fire so no timer is pending at
  /// widget-tree teardown.
  Future<void> drainSnackbar(WidgetTester tester) async {
    await tester.pump(const Duration(seconds: 5));
    await tester.pump(const Duration(milliseconds: 400));
  }

  testWidgets('locate button exists with the localized semantic label',
      (tester) async {
    final semantics = tester.ensureSemantics();
    GeolocatorPlatform.instance = _MockGeolocator(
      permission: LocationPermission.whileInUse,
    );
    debugTileProviderOverride = await _tileProvider(gcj: false);

    await pumpForm(tester);

    expect(find.byKey(const Key('fence-form-locate')), findsOneWidget);
    expect(find.bySemanticsLabel('定位到当前位置'), findsOneWidget);
    semantics.dispose();
  });

  testWidgets('granted permission moves the camera above the bottom overlays '
      'on WGS-84 tiles', (tester) async {
    GeolocatorPlatform.instance = _MockGeolocator(
      permission: LocationPermission.whileInUse,
    );
    debugTileProviderOverride = await _tileProvider(gcj: false);

    await pumpForm(tester);

    final mapSize = tester.getSize(find.byKey(const Key('fence-form-map')));
    final controller = tester
        .widget<FlutterMap>(
          find.byKey(const ValueKey<String>('fence-form-flutter-map')),
        )
        .mapController!;
    final centerBefore = controller.camera.center;

    await tester.tap(find.byKey(const Key('fence-form-locate')));
    for (var i = 0; i < 5; i++) {
      await tester.pump(const Duration(milliseconds: 120));
    }

    final camera = controller.camera;
    expect(camera.zoom, closeTo(16, 0.01));
    expect(camera.center, isNot(centerBefore));
    // The GPS fix (WGS-84 datum, untransformed tiles) is lifted 40 px above
    // the map centre so the bottom overlay bar cannot cover it.
    final screen = camera.latLngToScreenOffset(_fix);
    expect(screen.dx, closeTo(mapSize.width / 2, 2));
    expect(screen.dy, closeTo(mapSize.height / 2 - 40, 2));
  });

  testWidgets('granted permission moves the camera to the GCJ-02 transform '
      'of the fix on 高德 tiles', (tester) async {
    GeolocatorPlatform.instance = _MockGeolocator(
      permission: LocationPermission.whileInUse,
    );
    debugTileProviderOverride = await _tileProvider(gcj: true);

    await pumpForm(tester);

    final controller = tester
        .widget<FlutterMap>(
          find.byKey(const ValueKey<String>('fence-form-flutter-map')),
        )
        .mapController!;

    await tester.tap(find.byKey(const Key('fence-form-locate')));
    for (var i = 0; i < 5; i++) {
      await tester.pump(const Duration(milliseconds: 120));
    }

    // The camera must share the polygon layer's datum: the fix is shown at
    // its GCJ-02 transform, lifted 40 px above centre. The raw WGS-84 fix
    // (~660 m / 300+ px away at zoom 16) must NOT sit there.
    final displayFix = CoordTransform.wgs84ToGcj02(_fix);
    final screen = controller.camera.latLngToScreenOffset(displayFix);
    final mapSize = tester.getSize(find.byKey(const Key('fence-form-map')));
    expect(screen.dx, closeTo(mapSize.width / 2, 2));
    expect(screen.dy, closeTo(mapSize.height / 2 - 40, 2));
    final rawScreen = controller.camera.latLngToScreenOffset(_fix);
    expect(
      (rawScreen.dy - screen.dy).abs(),
      greaterThan(50),
      reason: 'the camera must be on the transformed datum, not the raw fix',
    );
    // The fix is lifted above centre, so the camera centre sits 40 px south
    // of it in pixel space (smaller latitude).
    expect(controller.camera.center.latitude, lessThan(displayFix.latitude));
  });

  testWidgets('denied permission shows a message and never throws',
      (tester) async {
    GeolocatorPlatform.instance = _MockGeolocator(
      permission: LocationPermission.deniedForever,
    );
    debugTileProviderOverride = await _tileProvider(gcj: false);

    await pumpForm(tester);

    await tester.tap(find.byKey(const Key('fence-form-locate')));
    for (var i = 0; i < 5; i++) {
      await tester.pump(const Duration(milliseconds: 120));
    }

    expect(tester.takeException(), isNull);
    expect(find.text('未获得定位权限，请在系统设置中开启'), findsOneWidget);
    await drainSnackbar(tester);
  });

  testWidgets('location failure shows a message and never throws',
      (tester) async {
    GeolocatorPlatform.instance = _MockGeolocator(
      permission: LocationPermission.whileInUse,
      throwOnGetCurrent: true,
    );
    debugTileProviderOverride = await _tileProvider(gcj: false);

    await pumpForm(tester);

    await tester.tap(find.byKey(const Key('fence-form-locate')));
    for (var i = 0; i < 5; i++) {
      await tester.pump(const Duration(milliseconds: 120));
    }

    expect(tester.takeException(), isNull);
    expect(find.text('定位失败，请检查设备定位是否可用'), findsOneWidget);
    await drainSnackbar(tester);
  });
}
