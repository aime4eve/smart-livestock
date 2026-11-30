// TODO(i18n): replace with AppLocalizations in T7
import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';

/// Lifecycle state of a fence-validation session, rendered as a compact chip.
enum ValidationChipStatus {
  validating,
  passed,
  failed,
  insufficient,
  forced;

  /// Placeholder Chinese copy; T7 replaces it with AppLocalizations.
  String get label => switch (this) {
    ValidationChipStatus.validating => '验证中',
    ValidationChipStatus.passed => '通过',
    ValidationChipStatus.failed => '未通过',
    ValidationChipStatus.insufficient => '样本不足',
    ValidationChipStatus.forced => '强制开验',
  };

  /// Semantic hue: primary / success / danger / warning / info.
  Color get color => switch (this) {
    ValidationChipStatus.validating => AppColors.primary,
    ValidationChipStatus.passed => AppColors.success,
    ValidationChipStatus.failed => AppColors.danger,
    ValidationChipStatus.insufficient => AppColors.warning,
    ValidationChipStatus.forced => AppColors.info,
  };

  /// Readable foreground on [background]; strong hues match the prototype's
  /// `verdict-txt` chips (e.g. `--success-strong` on `--success-soft`).
  Color get foreground => switch (this) {
    ValidationChipStatus.validating => AppColors.primaryDark,
    ValidationChipStatus.passed => AppColors.successStrong,
    ValidationChipStatus.failed => AppColors.dangerStrong,
    ValidationChipStatus.insufficient => AppColors.warningStrong,
    ValidationChipStatus.forced => AppColors.infoStrong,
  };

  /// Soft background token paired with [foreground].
  Color get background => switch (this) {
    ValidationChipStatus.validating => AppColors.primarySoft,
    ValidationChipStatus.passed => AppColors.successSoft,
    ValidationChipStatus.failed => AppColors.dangerSoft,
    ValidationChipStatus.insufficient => AppColors.warningSoft,
    ValidationChipStatus.forced => AppColors.infoSoft,
  };
}

/// Compact badge for the fence-validation pilot.
///
/// Colors are driven entirely by [ValidationChipStatus] tokens, so the chip
/// follows the app theme without a dedicated ThemeExtension.
class ValidationStatusChip extends StatelessWidget {
  const ValidationStatusChip({super.key, required this.status, this.label});

  final ValidationChipStatus status;

  /// Overrides the default label, e.g. `验证中 · 7/10` or a localized string.
  final String? label;

  @override
  Widget build(BuildContext context) {
    final text = label ?? status.label;
    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.sm,
        vertical: AppSpacing.xs,
      ),
      decoration: BoxDecoration(
        color: status.background,
        borderRadius: AppRadius.smAll,
      ),
      child: Text(
        text,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: TextStyle(
          fontSize: 10,
          fontWeight: FontWeight.w700,
          height: 1.2,
          color: status.foreground,
        ),
      ),
    );
  }
}
