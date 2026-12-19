// Riverpod controller for the device-calibration overview (M1).
//
// Farm-scoped: `build()` starts with `watchActiveFarmId()` so switching farms
// rebuilds and reloads (AGENTS.md §5). The device list reuses the existing
// devices data source; the per-device quality layers come from the Task 10
// three-layer API.
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/farm_scoped_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/data/calibration_api_repository.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';

final calibrationRepositoryProvider = Provider<CalibrationRepository>((ref) {
  return const CalibrationApiRepository();
});

/// M1 overview state: one row per farm tracker plus derived figures.
class CalibrationOverviewState {
  const CalibrationOverviewState({required this.rows});

  final List<DeviceCalibrationRow> rows;

  /// Devices still on the model baseline that never completed a session —
  /// drives the M0 entry-tile pending badge (ruling: derived from the M1
  /// list, no dedicated backend endpoint).
  int get pendingCount => rows
      .where((r) =>
          r.source == CalibrationSource.modelDefault && !r.hasSession)
      .length;

  /// Model static baseline shown on the M1 baseline card: taken from the
  /// first MODEL_DEFAULT row (the backend-configurable constant) with the
  /// hardcoded 15 m spec fallback.
  double get modelBaselineM {
    for (final row in rows) {
      if (row.source == CalibrationSource.modelDefault &&
          row.quality?.eStaticM != null) {
        return row.quality!.eStaticM!;
      }
    }
    return kCalibrationModelBaselineM;
  }
}

/// Loads the farm's trackers (existing devices API) and joins each with its
/// quality layers. A quality 404 (device not on this farm — quality scope
/// mismatch, ZCode finding O2) drops the row entirely; any other per-device
/// failure degrades that row to null quality instead of failing the whole
/// overview.
class CalibrationOverviewController
    extends FarmScopedAsyncNotifier<CalibrationOverviewState> {
  /// Wide page so small/medium farms load their trackers in one call.
  static const _pageSize = 100;

  @override
  Future<CalibrationOverviewState> build() async {
    watchActiveFarmId();
    final devices = await ref
        .read(devicesRepositoryProvider)
        .loadDevices(page: 1, pageSize: _pageSize);
    // Location calibration only applies to GPS trackers; capsules and ear
    // tags carry no positioning and would render meaningless E values.
    final trackers =
        devices.items.where((d) => d.type == DeviceType.gps).toList();

    final rows = (await Future.wait(trackers.map((device) async {
      try {
        final quality = await ref
            .read(calibrationRepositoryProvider)
            .loadDeviceQuality(device.id);
        return DeviceCalibrationRow(device: device, quality: quality);
      } on DeviceNotCalibratableException {
        // 404 "not on this farm / not installed": the device cannot be
        // calibrated — drop it from the list instead of showing a
        // meaningless model-baseline row (O2).
        return null;
      } catch (_) {
        // Network/5xx: keep the row on the model-baseline fallback.
        return DeviceCalibrationRow(device: device);
      }
    })))
        .whereType<DeviceCalibrationRow>()
        .toList();

    sortByEffectiveE(rows);
    return CalibrationOverviewState(rows: rows);
  }

  /// Reloads the overview (M1 error retry).
  Future<void> refresh() async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(build);
  }
}

/// autoDispose mirrors the devices controller — re-entering the page reloads
/// fresh instead of showing a stale list after a background session.
final calibrationOverviewControllerProvider = AsyncNotifierProvider.autoDispose<
    CalibrationOverviewController, CalibrationOverviewState>(
  CalibrationOverviewController.new,
);

/// Sort key helper shared by the M1 list: effective E ascending, rows with
/// unknown E last (prototype "按误差从小到大").
void sortByEffectiveE(List<DeviceCalibrationRow> rows) {
  rows.sort((a, b) {
    final aE = a.effectiveEM;
    final bE = b.effectiveEM;
    if (aE == null && bE == null) return 0;
    if (aE == null) return 1;
    if (bE == null) return -1;
    return aE.compareTo(bE);
  });
}
