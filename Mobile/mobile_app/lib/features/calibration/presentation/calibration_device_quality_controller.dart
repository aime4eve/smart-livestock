// Riverpod controller for one device's quality layers + threshold tuning
// (Task 15: M3 reads the layers for the impact ruler, M4 drives the override
// PUT/DELETE and the slider draft).
//
// Farm-scoped per AGENTS.md §5: quality is farm-scoped data via
// ApiClient.farmGet/farmPut/farmDelete, so build() declares the
// activeFarmId dependency and a farm switch rebuilds the section.
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/farm_scoped_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_repository.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart'
    show calibrationRepositoryProvider;

/// State of the M4 tuning section: the freshly loaded quality layers plus
/// the in-flight slider draft. [draftM] is null whenever the slider sits at
/// its resolved value (no pending edit) — save/clear always end with a
/// reload, which naturally re-derives the slider position.
class CalibrationDeviceQualityState {
  const CalibrationDeviceQualityState({
    required this.quality,
    this.draftM,
    this.busy = false,
  });

  /// null when the quality API answered 404 "no quality row yet"
  /// ([DeviceQualityUnavailableException]) — the section degrades to a
  /// "not available yet" notice; it never drops the device.
  final QualityLayers? quality;

  /// Slider draft while the rancher drags; null = resolved value.
  final double? draftM;

  /// A PUT/DELETE is in flight — buttons disabled, snackbar errors follow.
  final bool busy;

  /// Slider position: the draft, else the effective value per spec §4 B4 —
  /// the valid override, else the current display baseline (E_static),
  /// else the model constant.
  double resolvedSliderM(QualityLayers quality) {
    final threshold = quality.threshold;
    final override = threshold?.overrideM;
    if (draftM != null) return draftM!;
    if (override != null && (threshold?.overrideValid ?? false)) return override;
    return quality.currentBaselineM ??
        quality.eStaticM ??
        kCalibrationModelBaselineM;
  }

  /// Guardrail rails: backend values when present (they mirror
  /// [0.5×E, 2×E]), else the same formula over the display baseline.
  ({double minM, double maxM}) guardrailRange(QualityLayers quality) {
    final base = quality.currentBaselineM ??
        quality.eStaticM ??
        kCalibrationModelBaselineM;
    final threshold = quality.threshold;
    final min = threshold?.guardrailMinM ?? base * 0.5;
    final max = threshold?.guardrailMaxM ?? base * 2.0;
    return (minM: min, maxM: max);
  }

  CalibrationDeviceQualityState copyWith({
    QualityLayers? quality,
    double? draftM,
    bool? busy,
    bool clearDraft = false,
  }) {
    return CalibrationDeviceQualityState(
      quality: quality ?? this.quality,
      draftM: clearDraft ? null : (draftM ?? this.draftM),
      busy: busy ?? this.busy,
    );
  }
}

class CalibrationDeviceQualityController
    extends FarmScopedAsyncNotifier<CalibrationDeviceQualityState> {
  CalibrationDeviceQualityController(this.deviceId);
  final String deviceId;

  @override
  Future<CalibrationDeviceQualityState> build() async {
    watchActiveFarmId();
    try {
      final quality = await ref
          .read(calibrationRepositoryProvider)
          .loadDeviceQuality(deviceId);
      return CalibrationDeviceQualityState(quality: quality);
    } on DeviceQualityUnavailableException {
      // 404 narrowed to "no data" semantics (Task 15, spec §3.2 A7): the
      // device is reachable — unbound calibrated devices answer 200 — but
      // has no quality row yet. Kept as a null-quality state so the M4 page
      // shows the not-available notice instead of a retry-forever error.
      return const CalibrationDeviceQualityState(quality: null);
    }
  }

  /// Slider drag — a pure UI-draft write, no API.
  void setDraft(double meters) {
    final current = state.value;
    if (current == null) return;
    state = AsyncData(current.copyWith(draftM: meters));
  }

  /// PUT the draft, then re-GET so currentBaselineM/threshold all refresh.
  /// On failure (400 out-of-guardrail etc.) the draft is dropped — the
  /// slider snaps back to the last effective value — and the error
  /// rethrows so the page surfaces the localized backend message.
  Future<void> saveOverride() async {
    final current = state.value;
    final quality = current?.quality;
    final draft = current?.draftM;
    if (current == null || quality == null || draft == null) return;
    _markBusy(true);
    try {
      await ref
          .read(calibrationRepositoryProvider)
          .saveThresholdOverride(deviceId: deviceId, meters: draft);
      final fresh =
          await ref.read(calibrationRepositoryProvider).loadDeviceQuality(deviceId);
      state = AsyncData(CalibrationDeviceQualityState(quality: fresh));
    } catch (_) {
      // Snap back: draft cleared, stale layers kept, busy off.
      state = AsyncData(CalibrationDeviceQualityState(quality: quality));
      rethrow;
    }
  }

  /// DELETE the override, then re-GET — the threshold falls back to pure
  /// E_static and the slider re-derives from the fresh baseline.
  Future<void> clearOverride() async {
    final current = state.value;
    final quality = current?.quality;
    if (current == null || quality == null) return;
    _markBusy(true);
    try {
      await ref
          .read(calibrationRepositoryProvider)
          .clearThresholdOverride(deviceId: deviceId);
      final fresh =
          await ref.read(calibrationRepositoryProvider).loadDeviceQuality(deviceId);
      state = AsyncData(CalibrationDeviceQualityState(quality: fresh));
    } catch (_) {
      state = AsyncData(CalibrationDeviceQualityState(quality: quality));
      rethrow;
    }
  }

  void _markBusy(bool busy) {
    final current = state.value;
    if (current != null) {
      state = AsyncData(current.copyWith(busy: busy));
    }
  }
}

/// family keyed by the String device id (same normalisation as the session
/// controller family — DeviceItem ids are String across the app).
final calibrationDeviceQualityProvider = AsyncNotifierProvider.family<
    CalibrationDeviceQualityController,
    CalibrationDeviceQualityState,
    String>(CalibrationDeviceQualityController.new);
