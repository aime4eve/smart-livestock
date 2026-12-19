import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';

class AppTypography {
  const AppTypography._();

  static TextTheme build(TextTheme base) {
    return base.copyWith(
      headlineSmall: base.headlineSmall?.copyWith(
        color: AppColors.textPrimary,
        fontWeight: FontWeight.w700,
      ),
      titleLarge: base.titleLarge?.copyWith(
        color: AppColors.textPrimary,
        fontWeight: FontWeight.w700,
      ),
      titleMedium: base.titleMedium?.copyWith(
        color: AppColors.textPrimary,
        fontWeight: FontWeight.w600,
      ),
      bodyLarge: base.bodyLarge?.copyWith(
        color: AppColors.textPrimary,
        height: 1.4,
      ),
      bodyMedium: base.bodyMedium?.copyWith(
        color: AppColors.textPrimary,
        height: 1.4,
      ),
      bodySmall: base.bodySmall?.copyWith(
        color: AppColors.textSecondary,
        height: 1.3,
      ),
      labelLarge: base.labelLarge?.copyWith(
        color: AppColors.textPrimary,
        fontWeight: FontWeight.w600,
      ),
    );
  }
}

/// Feature-local typography for device static calibration (issue #141,
/// prototype `--font-*` tokens; ruling D4). The prototype pixel sizes
/// (17/15/13/28) are not Material role values and [AppTypography] carries no
/// pixel constants, so they land here instead of the global TextTheme.
/// Weights and colors mirror the prototype usage sites (`.muted` is 13px on
/// text-2nd, `.metric .unit` is 13px w500 on text-2nd); call sites may
/// `copyWith` where the prototype overrides inline (e.g. progress-ring
/// percent is 17px w700).
class CalibrationTypography {
  const CalibrationTypography._();

  /// `--font-title` 17px w600 — appbar titles, progress-ring percent base.
  static const TextStyle title = TextStyle(
    fontSize: 17,
    fontWeight: FontWeight.w600,
    color: AppColors.calibrationText,
  );

  /// `--font-body` 15px — body copy (outlined button / web topbar use w600
  /// at usage).
  static const TextStyle body = TextStyle(
    fontSize: 15,
    color: AppColors.calibrationText,
  );

  /// `--font-caption` 13px — `.muted` secondary text.
  static const TextStyle caption = TextStyle(
    fontSize: 13,
    color: AppColors.calibrationTextSecondary,
  );

  /// `--font-metric` 28px w700 — baseline / threshold big numbers.
  static const TextStyle metric = TextStyle(
    fontSize: 28,
    fontWeight: FontWeight.w700,
    color: AppColors.calibrationText,
  );

  /// `--font-metric-unit` 13px w500 — unit suffix next to metric numbers
  /// (the 2px leading gap is layout spacing, applied at usage).
  static const TextStyle metricUnit = TextStyle(
    fontSize: 13,
    fontWeight: FontWeight.w500,
    color: AppColors.calibrationTextSecondary,
  );
}
