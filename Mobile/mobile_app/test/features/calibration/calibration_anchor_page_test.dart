import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:geolocator/geolocator.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_anchor_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_calibration_repositories.dart';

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
    if (throwOnGetCurrent) throw Exception('location unavailable');
    return _positionOf(const LatLng(28.55, 112.75));
  }
}

GeolocatorPlatform? _originalGeolocator;

/// Fixed-step pump — the anchor page arms a 20 s one-shot fix guard, and the
/// hand-off M2 page owns a 30 s periodic poll; pumpAndSettle under the fake
/// clock would chase those timers instead of settling.
Future<void> _pumpAnchor(
    WidgetTester tester, FakeCalibrationRepository repo) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        calibrationRepositoryProvider.overrideWithValue(repo),
      ],
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: CalibrationAnchorPage(
          device: makeTracker('1', '00956906000fba16'),
        ),
      ),
    ),
  );
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 400));
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    // TODO #28: the create-session controller remembers the deviceId→
    // sessionId pair (SharedPreferences) — the mock keeps the channel
    // call synchronous under the fake async env.
    SharedPreferences.setMockInitialValues({});
    // The M2 page the confirm button hands over to loads a map — force the
    // offline/no-network test provider so nothing touches ref/network.
    debugTileProviderOverride = SmartTileProvider(
      mbtilesProviders: const [],
      onlineUrl: 'http://127.0.0.1:1/{z}/{x}/{y}.png',
      onlineIsGcj02: false,
    );
    _originalGeolocator = GeolocatorPlatform.instance;
  });

  tearDown(() {
    debugTileProviderOverride = null;
    GeolocatorPlatform.instance = _originalGeolocator!;
  });

  testWidgets('GPS fix acquired → confirm creates the session and hands over',
      (tester) async {
    GeolocatorPlatform.instance = _MockGeolocator(
        permission: LocationPermission.whileInUse);
    final repo = FakeCalibrationRepository(
      createdSession: calibrationSessionJson(id: 101, deviceId: 1),
    );

    await _pumpAnchor(tester, repo);

    // Success card + filled coordinate boxes.
    expect(find.byKey(const Key('page-calibration-anchor')), findsOneWidget);
    expect(find.text('定位成功 · 精度约 5 m'), findsOneWidget);
    expect(find.text('28.5500000'), findsOneWidget);
    expect(
      find.byKey(const Key('calibration-anchor-confirm-btn')),
      findsOneWidget,
    );

    // Confirm → POST → M2 session page replaces this step.
    await tester.tap(find.byKey(const Key('calibration-anchor-confirm-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(repo.createCallCount, 1);
    expect(find.byKey(const Key('page-calibration-session')), findsOneWidget);
    expect(find.byKey(const Key('page-calibration-anchor')), findsNothing);
  });

  testWidgets('permission denied → error card + retry, no confirm',
      (tester) async {
    GeolocatorPlatform.instance =
        _MockGeolocator(permission: LocationPermission.deniedForever);
    final repo = FakeCalibrationRepository();

    await _pumpAnchor(tester, repo);

    expect(find.text('未获得定位权限，请在系统设置中开启定位后重试'), findsOneWidget);
    expect(find.byKey(const Key('calibration-anchor-retry-btn')),
        findsOneWidget);
    // Confirm stays disabled without a fix; no create was fired.
    final confirm = tester.widget<FilledButton>(
      find.byKey(const Key('calibration-anchor-confirm-btn')),
    );
    expect(confirm.onPressed, isNull);
    expect(repo.createCallCount, 0);
  });

  testWidgets('GPS fix failure → unavailable error + retry keeps flow alive',
      (tester) async {
    GeolocatorPlatform.instance = _MockGeolocator(
      permission: LocationPermission.whileInUse,
      throwOnGetCurrent: true,
    );
    final repo = FakeCalibrationRepository();

    await _pumpAnchor(tester, repo);

    expect(find.text('暂时无法获取定位，请到空旷处或开启定位服务后重试'), findsOneWidget);
    expect(repo.createCallCount, 0);
  });

  testWidgets('create failure surfaces the error and stays on the anchor page',
      (tester) async {
    GeolocatorPlatform.instance = _MockGeolocator(
        permission: LocationPermission.whileInUse);
    final repo = FakeCalibrationRepository(
      createError: Exception('create failed'),
    );

    await _pumpAnchor(tester, repo);

    await tester.tap(find.byKey(const Key('calibration-anchor-confirm-btn')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));

    expect(repo.createCallCount, 1);
    // Still on the anchor page (hand-off blocked).
    expect(find.byKey(const Key('page-calibration-anchor')), findsOneWidget);
    expect(find.byKey(const Key('page-calibration-session')), findsNothing);
  });
}
