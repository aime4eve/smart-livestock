import 'package:flutter/painting.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';

/// Elevation tokens mirrored from the prototype `:root` (`--shadow-*`).
/// The tint derives from [AppColors.textPrimary] so shadows stay on-palette
/// instead of hardcoding a separate shadow color.
class AppShadows {
  const AppShadows._();

  /// `--shadow-card`: 0 1px 3px rgba(38,49,38,.06), 0 1px 2px rgba(38,49,38,.04)
  static final List<BoxShadow> card = List<BoxShadow>.unmodifiable([
    BoxShadow(
      color: AppColors.textPrimary.withValues(alpha: 0.06),
      blurRadius: 3,
      offset: const Offset(0, 1),
    ),
    BoxShadow(
      color: AppColors.textPrimary.withValues(alpha: 0.04),
      blurRadius: 2,
      offset: const Offset(0, 1),
    ),
  ]);

  /// `--shadow-elev`: 0 4px 16px rgba(38,49,38,.12)
  static final List<BoxShadow> elev = List<BoxShadow>.unmodifiable([
    BoxShadow(
      color: AppColors.textPrimary.withValues(alpha: 0.12),
      blurRadius: 16,
      offset: const Offset(0, 4),
    ),
  ]);

  /// `--shadow-dock`: 0 -2px 12px rgba(38,49,38,.10)
  static final List<BoxShadow> dock = List<BoxShadow>.unmodifiable([
    BoxShadow(
      color: AppColors.textPrimary.withValues(alpha: 0.10),
      blurRadius: 12,
      offset: const Offset(0, -2),
    ),
  ]);
}
