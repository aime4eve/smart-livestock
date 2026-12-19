import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';

import 'fake_calibration_repositories.dart';

// Fixtures: one device per e_static_source so every derived figure below is
// exercised (sort, pending count, model baseline).
final _sessionDevice = makeTracker('1', '00956906000fba16');
final _pointDevice = makeTracker('2', '00956906000fba3f');
final _reportedDevice = makeTracker('3', '00956906000fb98e');
final _modelDevice = makeTracker('4', '00956906000fb9c4');

Map<String, Map<String, dynamic>> _qualityByDevice() => {
      '1': {
        'eStaticM': 9.9,
        'eStaticSource': 'CALIBRATION_SESSION',
        'eP95M': 21.4,
        'lastSession': {
          'startedAt': '2026-12-18T16:32:00Z',
          'endedAt': '2026-12-18T20:12:00Z',
          'frameCount': 28,
          'eP90M': 9.9,
        },
        'currentBaselineM': 9.9,
      },
      '2': {
        'eStaticM': 12.0,
        'eStaticSource': 'CALIBRATION_POINT',
        'currentBaselineM': 12.0,
      },
      '3': {
        'eStaticM': 8.5,
        'eStaticSource': 'REPORTED_ACCURACY',
        'currentBaselineM': 8.5,
      },
      '4': {
        'eStaticM': 15,
        'eStaticSource': 'MODEL_DEFAULT',
        'currentBaselineM': 15,
      },
    };

void main() {
  late FakeCalibrationRepository calibrationRepo;
  late FakeDevicesRepository devicesRepo;

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    calibrationRepo = FakeCalibrationRepository(
      qualityByDevice: _qualityByDevice(),
    );
    devicesRepo = FakeDevicesRepository(devices: [
      _sessionDevice,
      _pointDevice,
      _reportedDevice,
      _modelDevice,
    ]);
  });

  ProviderContainer setupContainer({String farmId = 'farm-1'}) {
    return ProviderContainer(
      overrides: [
        devicesRepositoryProvider.overrideWithValue(devicesRepo),
        calibrationRepositoryProvider.overrideWithValue(calibrationRepo),
        initialSessionProvider.overrideWithValue(
          AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'token',
            activeFarmId: farmId,
          ),
        ),
      ],
    );
  }

  test('build moves loading → data with sorted rows and derived figures',
      () async {
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    expect(
        container.read(calibrationOverviewControllerProvider).isLoading,
        isTrue);

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    // Sorted by effective E ascending: 8.5 < 9.9 < 12 < 15.
    expect(state.rows.map((r) => r.device.id).toList(), ['3', '1', '2', '4']);
    expect(
        state.rows.map((r) => r.effectiveEM).toList(),
        [8.5, 9.9, 12.0, 15.0]);
    // Only the MODEL_DEFAULT device never had a session.
    expect(state.pendingCount, 1);
    expect(state.modelBaselineM, 15.0);
    expect(
        state.rows.firstWhere((r) => r.device.id == '1').hasSession, isTrue);
    expect(
        state.rows.firstWhere((r) => r.device.id == '4').hasSession, isFalse);
    sub.close();
  });

  test('non-GPS devices are excluded from the calibration list', () async {
    devicesRepo.devices = [
      _sessionDevice,
      const DeviceItem(
        id: '9',
        name: 'CAP-9',
        type: DeviceType.rumenCapsule,
        status: DeviceStatus.online,
        boundLivestockCode: '',
      ),
    ];
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    expect(state.rows, hasLength(1));
    expect(state.rows.single.device.id, '1');
    sub.close();
  });

  test('quality failure degrades the row instead of failing the overview',
      () async {
    calibrationRepo.failFor.add('1');
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    expect(state.rows, hasLength(4));
    final degraded =
        state.rows.firstWhere((r) => r.device.id == '1');
    expect(degraded.quality, isNull);
    expect(degraded.source, CalibrationSource.modelDefault);
    expect(degraded.effectiveEM, isNull);
    // With quality data missing the row falls back to model semantics, so
    // it joins the pending count alongside the real MODEL_DEFAULT device.
    expect(state.pendingCount, 2);
    sub.close();
  });

  test('quality 404 drops the device row entirely (not calibratable)', () async {
    // Device '5' comes from the devices API but sits outside the quality
    // scope (loadDeviceQuality throws DeviceNotCalibratableException in the
    // fake for a missing fixture) — the M1 list must not show it (ZCode O2).
    devicesRepo.devices = [
      _sessionDevice,
      makeTracker('5', '00956906000fb9a1'),
    ];
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    // The 404 device never reaches a row; only the calibratable one stays.
    expect(state.rows, hasLength(1));
    expect(state.rows.single.device.id, '1');
    expect(state.rows.single.quality, isNotNull);
    // Pending badge counts calibratable devices only — the dropped device
    // must not inflate it.
    expect(state.pendingCount, 0);
    sub.close();
  });

  test('build surfaces the error when the device list fails', () async {
    devicesRepo.throwOnLoad = true;
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    // Plain async test (no fake clock): let the failing build settle, then
    // read the terminal AsyncError state — reading `.future` on an
    // autoDispose provider whose build threw races its disposal.
    await Future<void>.delayed(const Duration(milliseconds: 50));

    expect(
      container.read(calibrationOverviewControllerProvider).hasError,
      isTrue,
    );
    sub.close();
  });

  test('farm switch rebuilds the controller and reloads', () async {
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    await container.read(calibrationOverviewControllerProvider.future);
    final callsBefore = devicesRepo.loadCallCount;
    expect(callsBefore, 1);

    container
        .read(sessionControllerProvider.notifier)
        .updateActiveFarm('farm-2');
    await container.read(calibrationOverviewControllerProvider.future);

    expect(devicesRepo.loadCallCount, greaterThanOrEqualTo(2));
    expect(calibrationRepo.loadCallCount, greaterThanOrEqualTo(8));
    sub.close();
  });
}
