import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';

/// M3 before/after compare card (tokens doc §2.8): old value struck through
/// in text-tertiary ("superseded"), arrow + new value in primary ("now in
/// effect"), optional why-changed footnote.
class BeforeAfterCompare extends StatelessWidget {
  const BeforeAfterCompare({
    super.key,
    required this.title,
    required this.oldLabel,
    required this.newLabel,
    required this.oldText,
    required this.newText,
    this.reason,
  });

  final String title;
  final String oldLabel;
  final String newLabel;

  /// Rendered values including the unit (e.g. "93.9 m").
  final String oldText;
  final String newText;

  /// Optional explanation line under the divider (hidden when the old value
  /// came from the model baseline — the in-pen-movement story does not apply).
  final String? reason;

  @override
  Widget build(BuildContext context) {
    return Container(
      key: const Key('calibration-before-after'),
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
            title,
            style: const TextStyle(
              fontSize: 15,
              fontWeight: FontWeight.w600,
              color: AppColors.calibrationText,
            ),
          ),
          const SizedBox(height: AppSpacing.md),
          Row(
            children: [
              Expanded(child: _valueColumn(oldLabel, oldText, old: true)),
              const Padding(
                padding: EdgeInsets.symmetric(horizontal: AppSpacing.sm),
                child: Icon(
                  Icons.arrow_forward,
                  size: 22,
                  color: AppColors.calibrationPrimary,
                ),
              ),
              Expanded(child: _valueColumn(newLabel, newText, old: false)),
            ],
          ),
          if (reason != null) ...[
            const SizedBox(height: AppSpacing.md),
            Container(height: 1, color: AppColors.calibrationOutline),
            const SizedBox(height: AppSpacing.sm),
            Text(
              reason!,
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

  Widget _valueColumn(String label, String value, {required bool old}) {
    final color = old
        ? AppColors.calibrationTextTertiary
        : AppColors.calibrationPrimary;
    return Column(
      children: [
        Text(
          label,
          textAlign: TextAlign.center,
          style: const TextStyle(
            fontSize: 12,
            color: AppColors.calibrationTextTertiary,
          ),
        ),
        const SizedBox(height: 2),
        Text(
          key: Key(old
              ? 'calibration-compare-old-value'
              : 'calibration-compare-new-value'),
          value,
          style: TextStyle(
            fontSize: 24,
            fontWeight: FontWeight.w700,
            color: color,
            decoration: old ? TextDecoration.lineThrough : TextDecoration.none,
            fontFeatures: const [FontFeature.tabularFigures()],
          ),
        ),
      ],
    );
  }
}
