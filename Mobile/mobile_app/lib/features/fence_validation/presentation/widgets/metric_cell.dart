// TODO(i18n): replace with AppLocalizations in T7
import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';

/// Result tone of a report metric.
///
/// [success] = threshold met, [danger] = threshold missed, [neutral] = no
/// pass/fail judgement (uses `textPrimary`).
enum MetricCellTone { success, danger, neutral }

/// One cell of the report's 2x4 metric grid: title, big value (+ optional
/// unit), and threshold sub-copy tinted by [tone].
class MetricCell extends StatelessWidget {
  const MetricCell({
    super.key,
    required this.title,
    required this.value,
    this.unit,
    this.threshold,
    this.tone = MetricCellTone.neutral,
  });

  final String title;

  /// Pre-formatted value, e.g. `92` or `3.8`.
  final String value;

  /// Optional unit rendered smaller next to [value], e.g. `%` or `次/天`.
  final String? unit;

  /// Threshold / supporting line, e.g. `门槛 ≥95%`.
  final String? threshold;

  final MetricCellTone tone;

  Color get _valueColor => switch (tone) {
    MetricCellTone.success => AppColors.successStrong,
    MetricCellTone.danger => AppColors.dangerStrong,
    MetricCellTone.neutral => AppColors.textPrimary,
  };

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.md,
        vertical: AppSpacing.sm,
      ),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            title,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 10,
              fontWeight: FontWeight.w600,
              height: 1.2,
              color: AppColors.textSecondary,
            ),
          ),
          const SizedBox(height: 2),
          Text.rich(
            TextSpan(
              children: [
                TextSpan(
                  text: value,
                  style: TextStyle(
                    fontSize: 20,
                    fontWeight: FontWeight.w800,
                    height: 1.1,
                    letterSpacing: -0.2,
                    color: _valueColor,
                  ),
                ),
                if (unit != null)
                  TextSpan(
                    text: ' $unit',
                    style: const TextStyle(
                      fontSize: 10,
                      fontWeight: FontWeight.w600,
                      color: AppColors.textSecondary,
                    ),
                  ),
              ],
            ),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
          ),
          if (threshold != null) ...[
            const SizedBox(height: 3),
            Text(
              threshold!,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w700,
                color: _valueColor,
              ),
            ),
          ],
        ],
      ),
    );
  }
}
