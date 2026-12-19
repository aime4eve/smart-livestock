import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Shared "session voided" verdict view — first rendered by the M2 session
/// page when a poll/GET surfaces ABANDONED (Task 14), now also the M3 landing
/// for a finish answered 409 because the session had already ended (Task 15).
/// The body copy is resolved by the caller via [calibrationAbandonedBodyText]
/// so the reason mapping stays next to the status enum.
class CalibrationVoidedView extends StatelessWidget {
  const CalibrationVoidedView({super.key, required this.bodyText});

  final String bodyText;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          key: const Key('calibration-session-abandoned'),
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.cancel_outlined,
                size: 48, color: AppColors.danger),
            const SizedBox(height: AppSpacing.lg),
            Text(
              l10n.calibrationAbandonedTitle,
              key: const Key('calibration-abandoned-title'),
              style: const TextStyle(
                fontSize: 17,
                fontWeight: FontWeight.w600,
                color: AppColors.danger,
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            Text(
              bodyText,
              textAlign: TextAlign.center,
              style: CalibrationTypography.caption,
            ),
            const SizedBox(height: AppSpacing.xl),
            SizedBox(
              width: double.infinity,
              height: 48,
              child: OutlinedButton(
                key: const Key('calibration-abandoned-back-btn'),
                style: OutlinedButton.styleFrom(
                  foregroundColor: AppColors.calibrationPrimary,
                  side: const BorderSide(color: AppColors.calibrationPrimary),
                  shape: const RoundedRectangleBorder(
                      borderRadius: AppRadius.mdAll),
                  textStyle: const TextStyle(
                      fontSize: 16, fontWeight: FontWeight.w600),
                ),
                onPressed: () => Navigator.of(context).pop(),
                child: Text(l10n.calibrationAbandonedBackBtn),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
