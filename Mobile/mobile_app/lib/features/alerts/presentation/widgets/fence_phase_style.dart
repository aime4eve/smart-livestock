import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Issue #78 §9.4: fence alerts are rendered by phase + severity, never by
/// type alone. The prototype's phase bar/icon palette lives here so the list,
/// the detail sheet and the status card stay one system.
class FencePhaseStyle {
  const FencePhaseStyle._();

  static bool hasPhase(String? phase) => phase != null && phase.isNotEmpty;

  static String label(AppLocalizations l10n, String? phase) {
    return switch (phase) {
      'APPROACHING' => l10n.fencePhaseApproaching,
      'JUST_LEFT' => l10n.fencePhaseJustLeft,
      'FAR' => l10n.fencePhaseFar,
      _ => '',
    };
  }

  /// Bar / accent colour: approaching amber, just-left dark amber, far red.
  /// Severity participates (§9.4): a WARNING FAR (zone / unassigned-outside)
  /// must not look like a CRITICAL escape.
  static Color color(String? phase, [String? severity]) {
    return switch (phase) {
      'APPROACHING' => AppColors.warning,
      'JUST_LEFT' => AppColors.warningStrong,
      'FAR' => severity == 'CRITICAL' ? AppColors.danger : AppColors.warningStrong,
      _ => AppColors.warning,
    };
  }

  static Color softColor(String? phase, [String? severity]) {
    return switch (phase) {
      'APPROACHING' || 'JUST_LEFT' => AppColors.warningSoft,
      'FAR' => severity == 'CRITICAL' ? AppColors.dangerSoft : AppColors.warningSoft,
      _ => AppColors.warningSoft,
    };
  }

  static Color inkColor(String? phase, [String? severity]) {
    return switch (phase) {
      'APPROACHING' || 'JUST_LEFT' => AppColors.warningStrong,
      'FAR' => severity == 'CRITICAL' ? AppColors.dangerStrong : AppColors.warningStrong,
      _ => AppColors.warningStrong,
    };
  }

  static IconData icon(String? phase) {
    return switch (phase) {
      'APPROACHING' => Icons.warning_amber_rounded,
      'JUST_LEFT' => Icons.login,
      'FAR' => Icons.warning_rounded,
      _ => Icons.fence,
    };
  }

  static String confidenceLabel(AppLocalizations l10n, String? confidence) {
    return switch (confidence) {
      'OK' => l10n.fenceConfidenceOk,
      'MARGINAL' => l10n.fenceConfidenceMarginal,
      'LOW' => l10n.fenceConfidenceLow,
      _ => '',
    };
  }

  static (Color bg, Color fg) confidenceColors(String? confidence) {
    return switch (confidence) {
      'OK' => (AppColors.successSoft, AppColors.successStrong),
      'MARGINAL' => (AppColors.warningSoft, AppColors.warningStrong),
      'LOW' => (AppColors.dangerSoft, AppColors.dangerStrong),
      _ => (AppColors.surfaceMuted, AppColors.textSecondary),
    };
  }

  static String qualityLabel(AppLocalizations l10n, String? source) {
    return switch (source) {
      'REPORTED' => l10n.fenceQualityReported,
      'HISTORICAL' => l10n.fenceQualityHistorical,
      'DEFAULT' => l10n.fenceQualityDefault,
      _ => '',
    };
  }

  /// 「距边界 18m」/「已出界 12m」; null when the card has no snapshot.
  static String? distanceLabel(AppLocalizations l10n, double? signedDistanceM) {
    if (signedDistanceM == null) return null;
    final meters = signedDistanceM.abs().round().toString();
    return signedDistanceM <= 0
        ? l10n.alertFenceDistanceInside(meters)
        : l10n.alertFenceDistanceOutside(meters);
  }

  /// Title used by the prototype: 「刚离开围栏 · 3号放牧区」.
  static String title(AppLocalizations l10n, String? phase, String? fenceName) {
    final phaseLabel = label(l10n, phase);
    if (phaseLabel.isEmpty) return '';
    return fenceName == null || fenceName.isEmpty
        ? phaseLabel
        : l10n.alertFencePhaseTitle(phaseLabel, fenceName);
  }
}
