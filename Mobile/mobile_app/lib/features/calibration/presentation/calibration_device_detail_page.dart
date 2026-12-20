import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_device_quality_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_format.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_source_badge.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/guardrail_slider.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/threshold_ruler.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// M4 · device calibration detail (Task 15). Reached from the M1 list row
/// tap; hosts the threshold-tuning section inline so a future richer device
/// detail can add more sections around it without re-routing.
class CalibrationDeviceDetailPage extends ConsumerWidget {
  const CalibrationDeviceDetailPage({super.key, required this.device});

  final DeviceItem device;
  String _fieldLabel(AppLocalizations l10n) {
    final eui = device.devEui;
    final typeLabel = device.deviceTypeName ?? l10n.deviceTypeGps;
    final tail =
        eui == null || eui.length < 6 ? eui : eui.substring(eui.length - 6);
    if (tail == null || tail.isEmpty) return device.name;
    return '${device.name} · $typeLabel $tail';
  }


  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final asyncState =
        ref.watch(calibrationDeviceQualityProvider(device.id));

    return Scaffold(
      key: const Key('page-calibration-device-detail'),
      backgroundColor: AppColors.calibrationSurfaceAlt,
      // Field-label discipline: same identity as the M1 row (code · type +
      // EUI last-6) so on-site staff can match the collar tag from any page.
      appBar: AppBar(
          title: Text(l10n.thresholdOverrideTitle(_fieldLabel(l10n)))),
      body: asyncState.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (e, _) => Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                userFacingErrorMessage(e, L10n.instance),
                textAlign: TextAlign.center,
                style: const TextStyle(
                  fontSize: 13,
                  color: AppColors.calibrationTextSecondary,
                ),
              ),
              const SizedBox(height: AppSpacing.md),
              TextButton(
                key: const Key('calibration-detail-retry'),
                onPressed: () => ref.invalidate(
                    calibrationDeviceQualityProvider(device.id)),
                child: Text(l10n.commonRetry),
              ),
            ],
          ),
        ),
        data: (state) {
          final quality = state.quality;
          if (quality == null) {
            // No quality row yet (404 degrade) — tuning stays hidden until
            // the backend has computed the device's first baseline.
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(AppSpacing.xl),
                child: Text(
                  key: const Key('calibration-detail-no-quality'),
                  l10n.thresholdOverrideNoQuality,
                  textAlign: TextAlign.center,
                  style: CalibrationTypography.caption,
                ),
              ),
            );
          }
          return ThresholdTuningSection(device: device);
        },
      ),
    );
  }
}

/// The M4 tuning section (spec §6.2): effective-threshold card +
/// guardrail slider card + sensitivity preview ruler + save/clear actions.
/// Inline-embeddable — the detail page mounts it directly. An active valid
/// override offers a secondary "clear" next to save (ZCode #141 finding D1:
/// after saving, the rancher must be able to revert to the pure baseline
/// without dragging the slider back); a stale override (overrideValid=false,
/// spec §4 B4) greys the slider and offers the stale-clear action instead
/// of a save.
class ThresholdTuningSection extends ConsumerWidget {
  const ThresholdTuningSection({super.key, required this.device});

  final DeviceItem device;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    // Mounted only from the page's data branch — the layers are non-null.
    final state = ref.watch(calibrationDeviceQualityProvider(device.id)).value!;
    final quality = state.quality!;
    final notifier =
        ref.read(calibrationDeviceQualityProvider(device.id).notifier);

    // Null-safe local copies: the override exists only when the API sent a
    // value, and its validity splits the stale vs active paths below.
    final overrideM = quality.threshold?.overrideM;
    final overrideValid = quality.threshold?.overrideValid ?? false;
    final staleOverride = overrideM != null && !overrideValid;
    final activeOverride = overrideM != null && overrideValid;
    final sliderValue = state.resolvedSliderM(quality);
    final range = state.guardrailRange(quality);
    final baseline = quality.currentBaselineM ??
        quality.eStaticM ??
        kCalibrationModelBaselineM;

    return ListView(
      key: const Key('calibration-tuning-section'),
      padding: const EdgeInsets.all(AppSpacing.lg),
      children: [
        _effectiveThresholdCard(l10n, quality, range),
        const SizedBox(height: AppSpacing.lg),
        _sliderCard(
          context,
          l10n,
          ref,
          state: state,
          staleOverride: staleOverride,
          activeOverride: activeOverride,
          overrideM: overrideM,
          sliderValue: sliderValue,
          range: range,
          baseline: baseline,
        ),
        const SizedBox(height: AppSpacing.lg),
        _previewCard(l10n, sliderValue),
        const SizedBox(height: AppSpacing.xl),
        if (staleOverride) ...[
          _clearButton(
            context,
            l10n,
            ref,
            notifier,
            key: const Key('calibration-clear-stale-btn'),
            label: l10n.thresholdOverrideClearInvalidBtn,
            busy: state.busy,
          ),
          const SizedBox(height: AppSpacing.md),
        ],
        _saveButton(context, l10n, ref, notifier,
            enabled: !staleOverride && !state.busy && state.draftM != null),
        // Active override (D1): the clear action below save — DELETE then
        // reload, so the slider falls back to the pure E_static baseline.
        if (activeOverride) ...[
          const SizedBox(height: AppSpacing.md),
          _clearButton(
            context,
            l10n,
            ref,
            notifier,
            key: const Key('calibration-clear-override-btn'),
            label: l10n.thresholdOverrideClearBtn,
            busy: state.busy,
          ),
        ],
      ],
    );
  }

  Widget _effectiveThresholdCard(
    AppLocalizations l10n,
    QualityLayers quality,
    ({double minM, double maxM}) range,
  ) {
    return Container(
      key: const Key('calibration-effective-threshold-card'),
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            l10n.thresholdOverrideCurrentLabel,
            style: CalibrationTypography.body
                .copyWith(fontWeight: FontWeight.w600),
          ),
          const SizedBox(height: AppSpacing.sm),
          Row(
            children: [
              Text(
                key: const Key('calibration-effective-threshold-value'),
                formatCalibrationM(quality.currentBaselineM ??
                    quality.eStaticM ??
                    kCalibrationModelBaselineM),
                style: CalibrationTypography.metric,
              ),
              const SizedBox(width: 2),
              const Text('m', style: CalibrationTypography.metricUnit),
              const SizedBox(width: AppSpacing.md),
              CalibrationSourceBadge(source: quality.source),
            ],
          ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.thresholdOverrideRangeHint(
              formatCalibrationM(range.minM),
              formatCalibrationM(range.maxM),
            ),
            style: CalibrationTypography.caption.copyWith(fontSize: 12),
          ),
        ],
      ),
    );
  }

  Widget _sliderCard(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref, {
    required CalibrationDeviceQualityState state,
    required bool staleOverride,
    required bool activeOverride,
    required double? overrideM,
    required double sliderValue,
    required ({double minM, double maxM}) range,
    required double baseline,
  }) {
    return Container(
      key: const Key('calibration-slider-card'),
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                l10n.thresholdOverrideThresholdLabel,
                style: CalibrationTypography.body
                    .copyWith(fontWeight: FontWeight.w600),
              ),
              Text(
                key: const Key('calibration-slider-value'),
                '${formatCalibrationM(sliderValue)} m',
                style: CalibrationTypography.metric.copyWith(
                  fontSize: 20,
                  color: staleOverride
                      ? AppColors.calibrationTextTertiary
                      : AppColors.calibrationPrimary,
                ),
              ),
            ],
          ),
          const SizedBox(height: AppSpacing.lg),
          GuardrailSlider(
            minM: range.minM,
            maxM: range.maxM,
            valueM: sliderValue,
            enabled: !staleOverride && !state.busy,
            lowLabel: l10n.thresholdOverrideLowLabel(
                formatCalibrationM(range.minM)),
            highLabel: l10n.thresholdOverrideHighLabel(
                formatCalibrationM(range.maxM)),
            onChanged: (m) => ref
                .read(calibrationDeviceQualityProvider(device.id).notifier)
                .setDraft(m),
          ),
          if (staleOverride) ...[
            const SizedBox(height: AppSpacing.md),
            Container(
              key: const Key('calibration-stale-warning'),
              width: double.infinity,
              padding: const EdgeInsets.all(AppSpacing.md),
              decoration: const BoxDecoration(
                color: AppColors.calibrationAmberWeak,
                borderRadius: AppRadius.mdAll,
              ),
              child: Text(
                l10n.thresholdOverrideInvalidMessage,
                style: const TextStyle(
                  fontSize: 12,
                  height: 1.5,
                  color: AppColors.calibrationAmber,
                ),
              ),
            ),
          ] else ...[
            const SizedBox(height: AppSpacing.md),
            Container(height: 1, color: AppColors.calibrationOutline),
            const SizedBox(height: AppSpacing.sm),
            Text(
              // P3 (walkthrough 2026-12-21): an active override must not be
              // presented as the "default" — currentBaselineM folds the
              // override in, so the wording below names the currently
              // effective value (the override itself); the plain "default"
              // hint stays for the override-free baseline path.
              activeOverride
                  ? l10n.thresholdOverrideEffectiveHint(
                      formatCalibrationM(overrideM ?? baseline))
                  : l10n.thresholdOverrideHint(formatCalibrationM(baseline)),
              style: const TextStyle(
                fontSize: 12,
                height: 1.5,
                color: AppColors.calibrationTextTertiary,
              ),
            ),
          ],
        ],
      ),
    );
  }

  Widget _previewCard(AppLocalizations l10n, double sliderValue) {
    return Container(
      key: const Key('calibration-preview-card'),
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            l10n.thresholdOverridePreviewTitle,
            style: CalibrationTypography.body
                .copyWith(fontWeight: FontWeight.w600),
          ),
          const SizedBox(height: AppSpacing.lg),
          ThresholdRuler(
            thresholdM: sliderValue,
            tickLabel: '${formatCalibrationM(sliderValue)} m',
            holdLabel: l10n.thresholdOverrideRulerHold,
            openLabel: l10n.thresholdOverrideRulerOpen,
          ),
        ],
      ),
    );
  }

  Widget _saveButton(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref,
    CalibrationDeviceQualityController notifier, {
    required bool enabled,
  }) {
    return SizedBox(
      width: double.infinity,
      height: 48,
      child: FilledButton(
        key: const Key('calibration-save-override-btn'),
        style: FilledButton.styleFrom(
          backgroundColor: AppColors.calibrationPrimary,
          disabledBackgroundColor: AppColors.textSecondary,
          shape: const RoundedRectangleBorder(borderRadius: AppRadius.mdAll),
          textStyle:
              const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
        ),
        onPressed:
            enabled ? () => _saveOverride(context, l10n, ref, notifier) : null,
        child: Text(l10n.thresholdOverrideSaveBtn),
      ),
    );
  }

  /// Outlined secondary action shared by both clear paths (D1 refactor):
  /// the stale-override clear and the active-override clear render the same
  /// outlined style and go through the same DELETE-then-reload flow; only
  /// the test key and the label differ.
  Widget _clearButton(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref,
    CalibrationDeviceQualityController notifier, {
    required Key key,
    required String label,
    required bool busy,
  }) {
    return SizedBox(
      width: double.infinity,
      height: 48,
      child: OutlinedButton(
        key: key,
        style: OutlinedButton.styleFrom(
          foregroundColor: AppColors.calibrationPrimary,
          side: const BorderSide(color: AppColors.calibrationPrimary),
          shape: const RoundedRectangleBorder(borderRadius: AppRadius.mdAll),
          textStyle:
              const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
        ),
        onPressed: busy
            ? null
            : () => _clearOverride(context, l10n, ref, notifier),
        child: Text(label),
      ),
    );
  }

  Future<void> _saveOverride(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref,
    CalibrationDeviceQualityController notifier,
  ) async {
    try {
      await notifier.saveOverride();
      if (!context.mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(l10n.thresholdOverrideSaved)),
      );
    } catch (e) {
      // 400 out-of-guardrail: the controller already snapped the slider
      // back to the last effective value; surface the localized message.
      if (!context.mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(userFacingErrorMessage(e, l10n)),
      ));
    }
  }

  Future<void> _clearOverride(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref,
    CalibrationDeviceQualityController notifier,
  ) async {
    try {
      await notifier.clearOverride();
      if (!context.mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(l10n.thresholdOverrideCleared)),
      );
    } catch (e) {
      if (!context.mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(userFacingErrorMessage(e, l10n)),
      ));
    }
  }
}
