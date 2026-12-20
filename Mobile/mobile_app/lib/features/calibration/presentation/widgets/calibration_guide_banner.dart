import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Binding-guidance banner for the calibration lifecycle (lifecycle plan
/// 2026-12-19 Task 14, spec §1.6): shown in the binding surfaces (TB wizard
/// confirm step, device install dialog) when the device has no valid
/// calibration yet or is not ingested locally.
///
/// Advisory only — the banner never disables the surrounding action. With
/// `enforce-before-install=off` the flow stays open as today; with the
/// switch on, the server rejects with DEVICE_CALIBRATION_REQUIRED and the
/// backend i18n message surfaces through the ApiException passthrough.
class CalibrationGuideBanner extends StatelessWidget {
  const CalibrationGuideBanner({
    super.key,
    required this.message,
    this.onGoCalibrate,
  });

  final String message;

  /// Non-null adds the "去标定" action navigating to the calibration page
  /// (route `AppRoute.calibration`). Omitted when leaving the surface would
  /// lose the in-progress guidance context (e.g. the not-yet-ingested
  /// wizard branch).
  final VoidCallback? onGoCalibrate;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      key: const Key('calibration-guide-banner'),
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.warningSoft,
        borderRadius: BorderRadius.circular(AppSpacing.sm),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Icon(
                Icons.info_outline,
                color: AppColors.warningStrong,
                size: 18,
              ),
              const SizedBox(width: AppSpacing.sm),
              Expanded(
                child: Text(
                  message,
                  style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: AppColors.textPrimary,
                  ),
                ),
              ),
            ],
          ),
          if (onGoCalibrate != null) ...[
            const SizedBox(height: AppSpacing.xs),
            Align(
              alignment: Alignment.centerRight,
              child: TextButton(
                key: const Key('calibration-guide-go'),
                onPressed: onGoCalibrate,
                child: Text(l10n.calibrationGuideGoCalibrate),
              ),
            ),
          ],
        ],
      ),
    );
  }
}
