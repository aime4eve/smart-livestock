import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_device_quality_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_format.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_session_page.dart'
    show calibrationAbandonedBodyText, calibrationEuiTail, formatCalibrationDuration;
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/before_after_compare.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_source_badge.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_voided_view.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/threshold_ruler.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// M3 · calibration result (Task 15). Replaces the M2 session page via
/// pushReplacement once POST finish answers; renders one of three verdicts:
///
/// - COMPLETED    → eP90 hero + before/after compare + impact ruler +
///   "apply" primary button. The write-back is already effective server
///   side, so the button's only honest semantics is "back to the overview,
///   reloaded" — the prototype's "save only (not applied)" has no
///   counterpart and is intentionally not rendered (deviation logged).
/// - INSUFFICIENT → amber not-enough-frames state with a retry guide.
/// - ABANDONED    → the shared voided view (409: session already terminal —
///   the caller re-GETs and lands here with the winning verdict).
class CalibrationResultPage extends ConsumerWidget {
  const CalibrationResultPage({
    super.key,
    required this.device,
    required this.session,
    required this.beforeEM,
  });

  final DeviceItem device;

  /// Terminal session detail as returned by POST finish.
  final CalibrationSessionDetail session;

  /// Display baseline captured before the session started (the M1
  /// currentBaselineM snapshot); null → the old value falls back to the
  /// model baseline card figure.
  final double? beforeEM;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    return Scaffold(
      key: const Key('page-calibration-result'),
      backgroundColor: AppColors.calibrationSurfaceAlt,
      appBar: AppBar(title: Text(_appbarTitle(l10n))),
      body: switch (session.status) {
        CalibrationSessionStatus.completed =>
          _completedView(context, l10n, ref),
        CalibrationSessionStatus.insufficient =>
          _insufficientView(context, l10n, ref),
        _ => CalibrationVoidedView(
            bodyText: calibrationAbandonedBodyText(l10n, session.abortReason),
          ),
      },
    );
  }

  String _appbarTitle(AppLocalizations l10n) {
    final tail = calibrationEuiTail(device.devEui);
    return switch (session.status) {
      CalibrationSessionStatus.completed =>
        l10n.calibrationResultTitle(device.name, tail),
      CalibrationSessionStatus.insufficient =>
        l10n.calibrationResultInsufficientAppbarTitle(device.name, tail),
      _ => l10n.calibrationSessionTitle(device.name, tail),
    };
  }

  /// Old value rendered on the compare card: the cached pre-session
  /// baseline, else the model constant.
  double get _oldEM => beforeEM ?? kCalibrationModelBaselineM;

  /// Session elapsed time for the summary badge; '--' when unusable.
  Duration? get _sessionDuration {
    final start = parseApiTime(session.startedAt);
    final end = parseApiTime(session.endedAt);
    if (start == null || end == null) return null;
    return end.difference(start);
  }

  // ── COMPLETED ──

  Widget _completedView(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref,
  ) {
    final asyncQuality =
        ref.watch(calibrationDeviceQualityProvider(device.id));
    final eP90 = session.eP90M;
    final quality = asyncQuality.value?.quality;
    // Ruler baseline: the freshly recomputed display baseline (the engine
    // threshold floor max(10, E)); falls back to the session eP90 while the
    // quality GET is in flight or failed.
    final rulerThreshold =
        quality?.currentBaselineM ?? quality?.eStaticM ?? eP90 ?? 10.0;
    final duration = _sessionDuration;

    return ListView(
      key: const Key('calibration-result-completed'),
      padding: const EdgeInsets.all(AppSpacing.lg),
      children: [
        _heroCard(l10n, eP90, duration),
        const SizedBox(height: AppSpacing.lg),
        if (eP90 != null)
          BeforeAfterCompare(
            title: l10n.calibrationCompareTitle,
            oldLabel: beforeEM != null
                ? l10n.calibrationCompareOldLabel
                : l10n.calibrationCompareOldModelLabel,
            newLabel: l10n.calibrationCompareNewLabel,
            oldText: '${formatCalibrationM(_oldEM)} m',
            newText: '${formatCalibrationM(eP90)} m',
            // The in-pen-movement story only holds for a historical
            // estimate; against the model constant the card stays
            // figures-only.
            reason: beforeEM != null ? l10n.calibrationCompareReason : null,
          ),
        const SizedBox(height: AppSpacing.lg),
        _impactCard(context, l10n, rulerThreshold, eP90),
        const SizedBox(height: AppSpacing.xl),
        _applyButton(context, l10n, ref),
      ],
    );
  }

  Widget _heroCard(AppLocalizations l10n, double? eP90, Duration? duration) {
    return Container(
      key: const Key('calibration-result-hero'),
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        children: [
          Text(
            l10n.calibrationResultMeasuredLabel,
            textAlign: TextAlign.center,
            style: CalibrationTypography.caption,
          ),
          const SizedBox(height: AppSpacing.sm),
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            crossAxisAlignment: CrossAxisAlignment.baseline,
            textBaseline: TextBaseline.alphabetic,
            children: [
              Text(
                key: const Key('calibration-result-ep90'),
                eP90 == null ? '--' : formatCalibrationM(eP90),
                style: CalibrationTypography.metric.copyWith(
                  // Prototype M3 hero: 44px inline override on --font-metric.
                  fontSize: 44,
                  color: AppColors.calibrationPrimary,
                ),
              ),
              const SizedBox(width: 2),
              const Text('m', style: CalibrationTypography.metricUnit),
            ],
          ),
          const SizedBox(height: AppSpacing.sm),
          const CalibrationSourceBadge(
              source: CalibrationSource.calibrationSession),
          const SizedBox(height: AppSpacing.xs),
          Text(
            l10n.calibrationResultMetaBadge(
              session.frameCount,
              duration == null ? '--' : formatCalibrationDuration(duration, l10n),
            ),
            style: const TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w600,
              color: AppColors.calibrationOk,
            ),
          ),
        ],
      ),
    );
  }

  Widget _impactCard(
    BuildContext context,
    AppLocalizations l10n,
    double threshold,
    double? eP90,
  ) {
    return Container(
      key: const Key('calibration-result-impact'),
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
            l10n.calibrationAlertImpactTitle,
            style: CalibrationTypography.body
                .copyWith(fontWeight: FontWeight.w600),
          ),
          const SizedBox(height: AppSpacing.lg),
          ThresholdRuler(
            thresholdM: threshold,
            tickLabel: '${formatCalibrationM(threshold)} m',
            holdLabel: l10n.calibrationRulerHoldLabel,
            openLabel: l10n.calibrationRulerOpenLabel,
            fenceEdgeLabel: l10n.calibrationRulerFenceEdge,
            bufferOutsideLabel: l10n.calibrationRulerBufferOutside,
          ),
          Theme(
            data: Theme.of(context).copyWith(dividerColor: Colors.transparent),
            child: ExpansionTile(
              key: const Key('calibration-impact-explain-toggle'),
              tilePadding: EdgeInsets.zero,
              childrenPadding: EdgeInsets.zero,
              iconColor: AppColors.calibrationTextTertiary,
              collapsedIconColor: AppColors.calibrationTextTertiary,
              title: Text(
                l10n.calibrationAlertImpactExplainToggle,
                style: const TextStyle(
                  fontSize: 13,
                  color: AppColors.calibrationTextSecondary,
                ),
              ),
              children: [
                Align(
                  alignment: Alignment.centerLeft,
                  child: Text(
                    l10n.calibrationAlertImpactExplain(
                      formatCalibrationM(eP90 ?? threshold),
                      formatCalibrationM(_oldEM),
                    ),
                    style: const TextStyle(
                      fontSize: 12,
                      height: 1.5,
                      color: AppColors.calibrationTextTertiary,
                    ),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _applyButton(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref,
  ) {
    return SizedBox(
      width: double.infinity,
      height: 48,
      child: FilledButton(
        key: const Key('calibration-apply-btn'),
        style: FilledButton.styleFrom(
          backgroundColor: AppColors.calibrationPrimary,
          shape:
              const RoundedRectangleBorder(borderRadius: AppRadius.mdAll),
          textStyle:
              const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
        ),
        // finish already wrote e_static back server-side — applying means
        // "back to the overview, showing the new figure".
        onPressed: () {
          ref.invalidate(calibrationOverviewControllerProvider);
          Navigator.of(context).pop();
        },
        child: Text(l10n.calibrationApplyBtn),
      ),
    );
  }

  // ── INSUFFICIENT ──

  Widget _insufficientView(
    BuildContext context,
    AppLocalizations l10n,
    WidgetRef ref,
  ) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          key: const Key('calibration-result-insufficient'),
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.hourglass_bottom,
                size: 48, color: AppColors.calibrationAmber),
            const SizedBox(height: AppSpacing.lg),
            Text(
              l10n.calibrationResultInsufficientTitle,
              key: const Key('calibration-insufficient-title'),
              textAlign: TextAlign.center,
              style: const TextStyle(
                fontSize: 17,
                fontWeight: FontWeight.w600,
                color: AppColors.calibrationAmber,
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            Text(
              l10n.calibrationResultInsufficientBody(
                session.frameCount,
                kCalibrationTargetFrames,
              ),
              textAlign: TextAlign.center,
              style: CalibrationTypography.caption,
            ),
            const SizedBox(height: AppSpacing.xl),
            SizedBox(
              width: double.infinity,
              height: 48,
              child: OutlinedButton(
                key: const Key('calibration-insufficient-retry-btn'),
                style: OutlinedButton.styleFrom(
                  foregroundColor: AppColors.calibrationPrimary,
                  side:
                      const BorderSide(color: AppColors.calibrationPrimary),
                  shape: const RoundedRectangleBorder(
                      borderRadius: AppRadius.mdAll),
                  textStyle: const TextStyle(
                      fontSize: 16, fontWeight: FontWeight.w600),
                ),
                onPressed: () {
                  ref.invalidate(calibrationOverviewControllerProvider);
                  Navigator.of(context).pop();
                },
                child: Text(l10n.calibrationResultInsufficientRetryBtn),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
