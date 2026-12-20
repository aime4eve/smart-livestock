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

  test('multi-page farm: the overview walks every page and the M0 badge '
      'matches the full row set (DL-1/DL-2)', () async {
    // 217 trackers → 3 fake pages (100 + 100 + 17). The three MISSING
    // devices sit on pages 2 and 3 — the old badge (first page only) could
    // never see all of them; the VALID row on page 3 mirrors the test farm's
    // verification devices that page-1-only loading hid (DL-1).
    String eui(String id) => '009569060000$id';
    final missingOnPage2 = makeTracker(
      'd150',
      eui('d150'),
      calibrationStatus: 'MISSING',
      eStaticSource: 'MODEL_DEFAULT',
    );
    final missingOnPage3 = makeTracker(
      'd205',
      eui('d205'),
      calibrationStatus: 'MISSING',
      eStaticSource: 'MODEL_DEFAULT',
    );
    final missingOnLastPage = makeTracker(
      'd217',
      eui('d217'),
      calibrationStatus: 'MISSING',
      eStaticSource: 'MODEL_DEFAULT',
    );
    final validOnPage3 = makeTracker(
      'd216',
      eui('d216'),
      calibrationStatus: 'VALID',
      lastSessionAt: '2026-12-18T20:12:00Z',
      eStaticSource: 'CALIBRATION_SESSION',
    );
    final trackers = <DeviceItem>[
      for (var i = 1; i <= 217; i++)
        switch ('d$i') {
          'd150' => missingOnPage2,
          'd205' => missingOnPage3,
          'd216' => validOnPage3,
          'd217' => missingOnLastPage,
          final id => makeTracker(id, eui(id)),
        },
    ];
    devicesRepo.devices = trackers;

    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    // Exactly pages 1-3 requested — the walk stops once the reported total
    // is covered (no phantom page 4).
    expect(devicesRepo.requestedPages, [1, 2, 3]);

    // Every tracker reached a row, not just the first 100 (DL-1).
    expect(state.rows, hasLength(217));
    expect(
      state.rows.any((r) => r.device.id == validOnPage3.id),
      isTrue,
    );
    expect(
      state.rows.any((r) => r.device.id == missingOnLastPage.id),
      isTrue,
    );

    // Badge = pending rows across the whole farm (DL-2: 1st-page basis used
    // to undercount at 1; full-farm basis gives the same figure as the M1
    // list). Rows without an A3 triple never inflate it.
    expect(state.pendingCount, 3);

    // Pending-first order still holds over the full set.
    expect(
      state.rows.take(3).map((r) => r.device.id).toSet(),
      {'d150', 'd205', 'd217'},
    );
    expect(
      state.rows.skip(3).every((r) => !r.needsCalibration),
      isTrue,
    );
    sub.close();
  });

  test('page walk stops at the 20-page guard rail (2000-device cap)',
      () async {
    // 2050 trackers would need 21 pages; the guard rail cuts the walk at
    // 20 pages / 2000 rows instead of looping forever.
    devicesRepo.devices = [
      for (var i = 1; i <= 2050; i++)
        makeTracker('x$i', '0095690600x${i.toString().padLeft(4, '0')}'),
    ];

    final container = setupContainer();
    addTearDown(container.dispose);
    final sub =
        container.listen(calibrationOverviewControllerProvider, (_, __) {});

    final state =
        await container.read(calibrationOverviewControllerProvider.future);

    expect(devicesRepo.loadCallCount, 20);
    expect(devicesRepo.requestedPages,
        [for (var p = 1; p <= 20; p++) p]);
    expect(state.rows, hasLength(2000));
    sub.close();
  });
}
