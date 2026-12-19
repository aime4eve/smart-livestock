import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_format.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_source_badge.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// M1 top card: model static-error baseline (15 m) + hint
/// (prototype `.card` — white face, radius 16, metric 28px + model badge).
class ModelBaselineCard extends StatelessWidget {
  const ModelBaselineCard({super.key, required this.baselineM});

  final double baselineM;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      key: const Key('calibration-baseline-card'),
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Text(
                  l10n.calibrationBaselineCardTitle,
                  style: CalibrationTypography.body
                      .copyWith(fontWeight: FontWeight.w600),
                ),
              ),
              const SizedBox(width: AppSpacing.sm),
              Row(
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  Text(
                    formatCalibrationM(baselineM),
                    style: CalibrationTypography.metric,
                  ),
                  const SizedBox(width: 2),
                  const Padding(
                    padding: EdgeInsets.only(bottom: 3),
                    child: Text('m', style: CalibrationTypography.metricUnit),
                  ),
                  const SizedBox(width: AppSpacing.sm),
                  const CalibrationSourceBadge(
                    key: Key('calibration-baseline-badge'),
                    source: CalibrationSource.modelDefault,
                  ),
                ],
              ),
            ],
          ),
          const SizedBox(height: AppSpacing.md),
          Container(height: 1, color: AppColors.calibrationOutline),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.calibrationBaselineHint,
            style: CalibrationTypography.caption.copyWith(
              fontSize: 12,
              color: AppColors.calibrationTextTertiary,
            ),
          ),
        ],
      ),
    );
  }
}
