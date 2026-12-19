// Riverpod controllers for the M2 calibration-session flow (Task 14) and
// the M3 finish wiring (Task 15).
//
// Deliberately NOT FarmScoped*: a session is addressed by its own id, not by
// farm-scoped list data — the API path still resolves the farm via
// ApiClient.farmGet/farmPost with the active farm at call time, but the M2
// page is a short-lived flow (create → poll → finish → abandon) where a
// farm switch mid-session should not silently rebuild the controller
// (AGENTS.md §5 targets list pages; this is a command flow anchored to one
// session row).
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart'
    show calibrationRepositoryProvider;

/// Creation flow state: null = no session created yet; the resolved detail
/// carries the new session id for the M2 navigation.
typedef CalibrationSessionCreationState = CalibrationSessionDetail?;

/// Opens a session from the anchor page. Kept as a controller (instead of a
/// bare repository call) so the create success/failure paths are unit
/// testable and the anchor page stays a thin view.
class CalibrationSessionCreationController
    extends AsyncNotifier<CalibrationSessionCreationState> {
  @override
  Future<CalibrationSessionCreationState> build() async => null;

  /// POSTs the anchor and returns the created session, or null on failure
  /// (the error stays on [state] for the page to surface).
  Future<CalibrationSessionDetail?> createSession({
    required String deviceId,
    required double anchorLat,
    required double anchorLng,
  }) async {
    state = const AsyncLoading();
    final nextState = await AsyncValue.guard(() => ref
        .read(calibrationRepositoryProvider)
        .createSession(
            deviceId: deviceId, anchorLat: anchorLat, anchorLng: anchorLng));
    state = nextState;
    return nextState.value;
  }
}

final calibrationSessionCreationControllerProvider =
    AsyncNotifierProvider<CalibrationSessionCreationController,
        CalibrationSessionCreationState>(
  CalibrationSessionCreationController.new,
);

/// One live session: load on build, silent stat refresh (30 s polling from
/// the page), manual abandon. GET can flip the status to ABANDONED — the
/// server applies the lazy TTL / out-of-circle rulings on every read.
class CalibrationSessionController extends AsyncNotifier<CalibrationSessionDetail> {
  CalibrationSessionController(this.sessionId);
  final String sessionId;

  @override
  Future<CalibrationSessionDetail> build() {
    return ref.read(calibrationRepositoryProvider).loadSession(sessionId);
  }

  /// Polling refresh: keeps the previous stats visible when the GET fails
  /// (flaky link must not blank the in-progress page) and reports whether
  /// the refresh succeeded so the page can stamp "last check" time.
  Future<bool> refreshStats() async {
    try {
      final detail = await ref
          .read(calibrationRepositoryProvider)
          .loadSession(sessionId);
      state = AsyncData(detail);
      return true;
    } catch (_) {
      return false;
    }
  }

  /// Manual abandon (danger button). Rethrows so the page can render the
  /// user-facing error; on success the state flips to the ABANDONED detail.
  Future<void> abandon() async {
    final detail = await ref
        .read(calibrationRepositoryProvider)
        .abandonSession(sessionId);
    state = AsyncData(detail);
  }

  /// POSTs finish (Task 15, spec §4). Returns the terminal detail for the
  /// M3 routing, or null when the session had already ended ABANDONED —
  /// the state then carries the voided verdict and the page renders the
  /// shared voided view in place (409 path).
  Future<CalibrationSessionDetail?> finish() async {
    try {
      final detail = await ref
          .read(calibrationRepositoryProvider)
          .finishSession(sessionId);
      state = AsyncData(detail);
      return detail;
    } on ConflictException {
      // 409: already terminal (another client / lazy ruling won the race).
      // Re-GET to learn which verdict stands — COMPLETED/INSUFFICIENT still
      // route to M3 with it; ABANDONED renders the voided view here.
      final detail =
          await ref.read(calibrationRepositoryProvider).loadSession(sessionId);
      state = AsyncData(detail);
      return detail.isAbandoned ? null : detail;
    }
  }
}

final calibrationSessionControllerProvider = AsyncNotifierProvider.family<
    CalibrationSessionController, CalibrationSessionDetail, String>(
  CalibrationSessionController.new,
);
