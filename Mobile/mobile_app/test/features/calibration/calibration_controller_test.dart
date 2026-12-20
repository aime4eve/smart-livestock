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

// Fixtures: one device per A3 lifecycle state (lifecycle plan Task 15 — the
// M1 list consumes the devices-list calibrationStatus triple, not the
// per-device quality API), plus one legacy row without the triple.
final _validDevice = makeTracker(
  '1',
  '00956906000fba16',
  calibrationStatus: 'VALID',
  lastSessionAt: '2026-12-18T20:12:00Z',
  eStaticSource: 'CALIBRATION_SESSION',
);
final _missingDevice = makeTracker(
  '2',
  '00956906000fba3f',
  calibrationStatus: 'MISSING',
  eStaticSource: 'MODEL_DEFAULT',
);
final _expiredDevice = makeTracker(
  '3',
  '00956906000fb98e',
  calibrationStatus: 'EXPIRED',
  lastSessionAt: '2026-11-01T10:00:00Z',
  eStaticSource: 'MODEL_DEFAULT',
);
final _invalidatedDevice = makeTracker(
  '4',
  '00956906000fb9c4',
  calibrationStatus: 'INVALIDATED',
  lastSessionAt: '2026-12-10T09:30:00Z',
  eStaticSource: 'MODEL_DEFAULT',
);

void main() {
  late FakeCalibrationRepository calibrationRepo;
  late FakeDevicesRepository devicesRepo;

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    calibrationRepo = FakeCalibrationRepository();
    devicesRepo = FakeDevicesRepository(devices: [
      _validDevice,
      _missingDevice,
      _expiredDevice,
      _invalidatedDevice,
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

  test('build reads the A3 triple only — zero per-device quality calls',
      () async {
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    // Legacy-item A3 closure (plan Task 15): the list no longer issues the
    // per-device quality requests — the fake's call counter must stay at 0.
    expect(calibrationRepo.loadCallCount, 0);

    // Pending-first order: MISSING/EXPIRED/INVALIDATED on top (most recent
    // session first: 12-10 > 11-01 > never), the VALID device last.
    expect(state.rows.map((r) => r.device.id).toList(), ['4', '3', '2', '1']);

    // Pending = MISSING + EXPIRED + INVALIDATED (spec §1.5.4 puts an
    // invalidated device back into the pending state).
    expect(state.pendingCount, 3);
    expect(
        state.rows.firstWhere((r) => r.device.id == '1').needsCalibration,
        isFalse);
    expect(
        state.rows.firstWhere((r) => r.device.id == '4').needsCalibration,
        isTrue);

    // Source badge comes from the A3 eStaticSource name.
    expect(
        state.rows.firstWhere((r) => r.device.id == '1').source,
        CalibrationSource.calibrationSession);
    expect(
        state.rows.firstWhere((r) => r.device.id == '2').source,
        CalibrationSource.modelDefault);

    // Baseline card falls back to the 15 m spec constant (A3 carries no
    // numeric E value).
    expect(state.modelBaselineM, kCalibrationModelBaselineM);
    sub.close();
  });

  test('unbound devices stay in the list and can be pending (A3 coverage)',
      () async {
    // Devices without a binding (empty boundLivestockCode — the devices
    // list enumerates the whole tenant) previously dropped via the quality
    // 404 filter; now every tracker reaches a row.
    devicesRepo.devices = [_missingDevice];
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    expect(state.rows, hasLength(1));
    expect(state.rows.single.device.id, '2');
    expect(state.rows.single.device.boundLivestockCode, isEmpty);
    expect(state.rows.single.needsCalibration, isTrue);
    expect(state.pendingCount, 1);
    sub.close();
  });

  test('rows without a parseable A3 status neither badge nor inflate pending',
      () async {
    devicesRepo.devices = [
      _validDevice,
      makeTracker('9', '00956906000fb9a1'),
    ];
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    final legacy = state.rows.firstWhere((r) => r.device.id == '9');
    expect(legacy.lifecycle, isNull);
    expect(legacy.needsCalibration, isFalse);
    // Unknown eStaticSource degrades to the model badge.
    expect(legacy.source, CalibrationSource.modelDefault);
    expect(state.pendingCount, 0);
    sub.close();
  });

  test('non-GPS devices are excluded from the calibration list', () async {
    devicesRepo.devices = [
      _validDevice,
      const DeviceItem(
        id: '8',
        name: 'CAP-8',
        type: DeviceType.rumenCapsule,
        status: DeviceStatus.online,
        boundLivestockCode: '',
        calibrationStatus: 'MISSING',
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

  test('farm switch rebuilds the controller and reloads the list', () async {
    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    await container.read(calibrationOverviewControllerProvider.future);
    expect(devicesRepo.loadCallCount, 1);
    // No quality fan-out on either farm.
    expect(calibrationRepo.loadCallCount, 0);

    container
        .read(sessionControllerProvider.notifier)
        .updateActiveFarm('farm-2');
    await container.read(calibrationOverviewControllerProvider.future);

    expect(devicesRepo.loadCallCount, greaterThanOrEqualTo(2));
    expect(calibrationRepo.loadCallCount, 0);
    sub.close();
  });
}
