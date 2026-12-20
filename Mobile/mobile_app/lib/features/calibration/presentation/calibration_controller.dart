// Riverpod controller for the device-calibration overview (M1).
//
// Farm-scoped: `build()` starts with `watchActiveFarmId()` so switching farms
// rebuilds and reloads (AGENTS.md §5). The list consumes only the A3 device
// list triple (lifecycle plan 2026-12-19 Task 15, spec §3.2 A3) — no
// per-device quality calls (legacy-item A3 N+1/404 redundancy retired).
// Deep quality layers stay on the detail pages, which keep using the Task 10
// three-layer API. The device list itself is walked page by page until the
// farm total is covered (DL-1, 2026-12-20 integration test).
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

  /// Devices needing (re-)calibration — MISSING + EXPIRED + INVALIDATED per
  /// the A3 four-state — drives the M0 entry-tile pending badge. Derived from
  /// the full M1 row set (rows without a parseable A3 status never inflate
  /// it), so badge / list / backend now share one basis: [rows] covers every
  /// page of the farm's trackers (DL-2 fix — the badge used to count only
  /// the first 100 rows while the backend total ran to hundreds). The rows
  /// are GPS-only (see [CalibrationOverviewController.build]), which is the
  /// locating-type scope until the OQ10 server-side whitelist lands.
  int get pendingCount => rows.where((r) => r.needsCalibration).length;

  /// Model static baseline shown on the M1 baseline card. The A3 list triple
  /// carries no numeric E value, so the card shows the 15 m spec constant —
  /// the same figure as the backend default (`staticModelMeters=15.0`); if
  /// ops re-configures that constant the card cannot follow it (known A3
  /// limitation, deep quality pages still show the real value).
  double get modelBaselineM => kCalibrationModelBaselineM;
}

/// Loads the farm's trackers (existing devices API) and wraps each one in a
/// row. The A3 triple rides on the same list response, so unbound devices
/// waiting for their first calibration show up here and can start a session
/// (spec §1.6 row 5 — the old per-device 404 drop filter is gone with the
/// quality requests it guarded).
class CalibrationOverviewController
    extends FarmScopedAsyncNotifier<CalibrationOverviewState> {
  /// Wide page so small/medium farms load their trackers in one call.
  static const _pageSize = 100;

  /// Guard rail against a runaway walk (a misbehaving `total` that never
  /// catches up with the accumulated rows): hard cap of 20 pages = 2000
  /// devices per farm — far above the largest known ranch (466 trackers).
  static const _maxPages = 20;

  @override
  Future<CalibrationOverviewState> build() async {
    watchActiveFarmId();
    // DL-1 fix (2026-12-20 lifecycle integration test): the old single
    // `page=1` request left tracker #101+ invisible on large farms — every
    // VALID row and the verification devices sat beyond the first 100. Walk
    // pages until the API's total is covered so the M1 list (and the M0
    // badge derived from it) reflects the whole farm.
    final devicesRepo = ref.read(devicesRepositoryProvider);
    final items = <DeviceItem>[];
    for (var page = 1; page <= _maxPages; page++) {
      final data =
          await devicesRepo.loadDevices(page: page, pageSize: _pageSize);
      items.addAll(data.items);
      // Stop as soon as the server has nothing more: an empty page, or the
      // accumulated rows reaching the reported total (the first page alone
      // covers small/medium farms — their single-request behavior is kept).
      if (data.items.isEmpty || items.length >= data.total) break;
    }
    // Location calibration only applies to GPS trackers; capsules and ear
    // tags carry no positioning and would render meaningless E values.
    // (OQ10: the locating-type whitelist is decided server-side; the front
    // end keeps this GPS-only precedent until that ruling lands.)
    final trackers = items.where((d) => d.type == DeviceType.gps).toList();

    final rows =
        trackers.map((d) => DeviceCalibrationRow(device: d)).toList();
    sortCalibrationRows(rows);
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

/// Sort key helper shared by the M1 list: devices needing (re-)calibration
/// first, then most-recently-calibrated first (rows without a parseable
/// session time last). The old effective-E ascending order died with the
/// per-device quality fetches — the A3 triple carries no E value.
void sortCalibrationRows(List<DeviceCalibrationRow> rows) {
  int rank(DeviceCalibrationRow r) => r.needsCalibration ? 0 : 1;
  rows.sort((a, b) {
    final byPending = rank(a).compareTo(rank(b));
    if (byPending != 0) return byPending;
    final aT = a.lastEndedAt;
    final bT = b.lastEndedAt;
    if (aT == null && bT == null) return 0;
    if (aT == null) return 1;
    if (bT == null) return -1;
    return bT.compareTo(aT);
  });
}
