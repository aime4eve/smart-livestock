import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Source badge for the calibration overview rows (prototype `.badge`,
/// radius-pill 11px w600). Four states per the Task 13 ruling:
///
/// - session  → green  (`calibrationOk` on `calibrationOkWeak`)
/// - point    → blue   (`calibrationInfo`)
/// - reported → blue   (`calibrationInfo`)
/// - model    → blue   (`calibrationInfo`, per approved prototype)
///
/// Note: the prototype/tokens doc styles `.badge.model` with `--color-info`;
/// Task 13 explicitly ruled the model state amber so uncalibrated devices
/// read as "needs attention" (same hue family as the M0 pending badge).
class CalibrationSourceBadge extends StatelessWidget {
  const CalibrationSourceBadge({super.key, required this.source});

  final CalibrationSource source;

  String _label(AppLocalizations l10n) => switch (source) {
        CalibrationSource.calibrationSession => l10n.calibrationBadgeSession,
        CalibrationSource.calibrationPoint => l10n.calibrationBadgePoint,
        CalibrationSource.reportedAccuracy => l10n.calibrationBadgeReported,
        CalibrationSource.modelDefault => l10n.calibrationBadgeModel,
      };

  Color get _foreground => switch (source) {
        CalibrationSource.calibrationSession => AppColors.calibrationOk,
        CalibrationSource.calibrationPoint => AppColors.calibrationInfo,
        CalibrationSource.reportedAccuracy => AppColors.calibrationInfo,
        CalibrationSource.modelDefault => AppColors.calibrationInfo,
      };

  Color get _background => switch (source) {
        CalibrationSource.calibrationSession => AppColors.calibrationOkWeak,
        CalibrationSource.calibrationPoint => AppColors.calibrationInfoWeak,
        CalibrationSource.reportedAccuracy => AppColors.calibrationInfoWeak,
        CalibrationSource.modelDefault => AppColors.calibrationInfoWeak,
      };

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      clipBehavior: Clip.antiAlias,
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      decoration: BoxDecoration(
        color: _background,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        _label(l10n),
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: TextStyle(
          fontSize: 11,
          fontWeight: FontWeight.w600,
          height: 1.4,
          color: _foreground,
        ),
      ),
    );
  }
}
