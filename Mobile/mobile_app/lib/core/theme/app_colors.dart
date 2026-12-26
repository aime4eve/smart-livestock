import 'package:flutter/material.dart';

class AppColors {
  const AppColors._();

  static const Color primary = Color(0xFF2F6B3B);
  static const Color primaryDark = Color(0xFF244F2D);
  static const Color primarySoft = Color(0xFFE3F0E4);
  static const Color accent = Color(0xFF8BA95A);

  /// Live-session hero card gradient trio (prototype `--hero-g1..g3`,
  /// fence-validation pilot). [heroG2] duplicates [primary] on purpose: the
  /// prototype declares a distinct hero token even though the hue matches.
  static const Color heroG1 = Color(0xFF1C3F25);
  static const Color heroG2 = Color(0xFF2F6B3B);
  static const Color heroG3 = Color(0xFF3E7F4C);

  static const Color surface = Color(0xFFF8F6F0);
  static const Color surfaceAlt = Color(0xFFFFFFFF);
  static const Color surfaceMuted = Color(0xFFF2F0EA);
  static const Color border = Color(0xFFD7D2C6);
  /// Visible neutral band for the estrus 0-50 score segment (NIX-390): a
  /// deepened khaki — `border` itself is near-white and reads as blank space
  /// on the white card (integration-test feedback 2026-11-10).
  static const Color scaleNone = Color(0xFFC9C1AC);

  static const Color textPrimary = Color(0xFF263126);
  static const Color textSecondary = Color(0xFF617061);

  static const Color success = Color(0xFF4C9A5F);
  static const Color successStrong = Color(0xFF2F7D44);
  static const Color successSoft = Color(0xFFE4F3E8);
  static const Color warning = Color(0xFFD28A2D);
  static const Color warningStrong = Color(0xFFB36A16);
  static const Color warningSoft = Color(0xFFFFF2DE);
  static const Color danger = Color(0xFFC2564B);
  static const Color dangerStrong = Color(0xFFB3352C);
  static const Color dangerSoft = Color(0xFFFBE8E6);
  static const Color info = Color(0xFF4A7F9D);
  static const Color infoStrong = Color(0xFF315F79);
  static const Color infoSoft = Color(0xFFE7F1F6);
  static const Color estrus = Color(0xFFC25689);
  static const Color aiAnomaly = Color(0xFF7C3AED);

  /// Fever / active illness-window chip accent (NIX-256, prototype --fever).
  static const Color fever = Color(0xFFD97B29);

  /// Drinking semantic color (NIX-256, prototype --drinking): big numbers,
  /// mini bars, chips and diamond markers.
  static const Color drinking = Color(0xFF3D7FA8);

  /// Drinking chip soft background (prototype --drinking-soft).
  static const Color drinkingSoft = Color(0xFFE2EDF4);

  /// Drinking valley marker on temperature curves (prototype
  /// --drinking-event, white stroke ring).
  static const Color drinkingEvent = Color(0xFF2C6486);

  /// Map / vegetation green (design token --map-green) — reused as the
  /// drinking peak reference-zone fill (NIX-256 prototype screen 2).
  static const Color mapGreen = Color(0xFFDCE8D5);

  /// LINE check type color (NIX-68, spec §9 --c-line).
  static const Color lineTeal = Color(0xFF0F766E);
  static const Color fenceApproach = Color(0xFF454F45);
  static const Color fenceBreach = Color(0xFF1A1F1A);

  /// Summary tile gradients ("current alerts" unification, plan T0/T9;
  /// prototype `--color-tile-red-1..2` / `--color-tile-orange-1..2`,
  /// token mapping doc §1.1). Red = fence tile, orange = health/device
  /// tiles and the alert-center bucket cards. The green tile needs no new
  /// token — it reuses [primary] → [heroG3].
  static const Color tileRed1 = Color(0xFFB3453B);
  static const Color tileRed2 = Color(0xFFC9664F);
  static const Color tileOrange1 = Color(0xFFC07A22);
  static const Color tileOrange2 = Color(0xFFDB9C40);

  /// Role identity colors for the super-admin context picker
  /// (2026-10-19 UI spec §1.1): main hue + soft background pair per
  /// role, all reused from the existing palette family.
  static const Color rolePlatform = Color(0xFF4A7F9D);
  static const Color rolePlatformSoft = Color(0xFFE2EDF3);
  static const Color roleB2b = Color(0xFF8D6E4F);
  static const Color roleB2bSoft = Color(0xFFF0E9E0);
  static const Color roleOwner = Color(0xFF2F6B3B);
  static const Color roleOwnerSoft = Color(0xFFE3F0E4);
  static const Color roleWorker = Color(0xFF8BA95A);
  static const Color roleWorkerSoft = Color(0xFFEFF3E7);

  static const Color overlayDark = Color(0xB3000000);

  // ---------------------------------------------------------------------------
  // Device static calibration (issue #141) feature-local palette.
  // Source: docs/prototypes/2026-12-18-device-static-calibration-tokens.md §1.1
  // (ruling D1). The prototype uses a cold-green palette deliberately distinct
  // from the global warm scheme, so — following the `heroG*`/`fever` precedent
  // — these are appended as feature-local constants; the global ColorScheme,
  // scaffold and text colors stay untouched. Reused without a constant:
  // card face = [surfaceAlt] (white), on-primary = Colors.white.
  // ---------------------------------------------------------------------------
  /// Primary actions, progress arc, slider fill, W2 cold bars.
  static const Color calibrationPrimary = Color(0xFF2E7D32);

  /// Weak primary background: W2 regular bars, M0 avatar disc, badge.session.
  static const Color calibrationPrimaryWeak = Color(0xFFE8F5E9);

  /// Secondary surface / screen body background (prototype
  /// `--color-surface-alt`, cold gray — global [surface] is warm white).
  static const Color calibrationSurfaceAlt = Color(0xFFF5F7F5);

  /// Separators, card borders, slider track, progress-ring base arc
  /// (prototype `--color-outline`; global [border] is warm khaki).
  static const Color calibrationOutline = Color(0xFFDDE3DD);

  /// Main text (prototype `--color-text`; global [textPrimary] #263126).
  static const Color calibrationText = Color(0xFF1C231C);

  /// Secondary/muted text (prototype `--color-text-2nd`).
  static const Color calibrationTextSecondary = Color(0xFF5C675C);

  /// Weak text: tiny labels, ruler ticks, table headers, strikethrough old
  /// values, baseline fallback figures (prototype `--color-text-3rd`; no
  /// global equivalent — new token).
  static const Color calibrationTextTertiary = Color(0xFF8A948A);

  /// Stale / in-progress accent (prototype `--color-accent-amber`).
  static const Color calibrationAmber = Color(0xFFF59E0B);
  static const Color calibrationAmberWeak = Color(0xFFFEF3E2);

  /// Voided / abnormal accent: abort banner, abort button, exit-confirmed
  /// ruler segment, badge.dead (prototype `--color-danger`).
  static const Color calibrationDanger = Color(0xFFD93025);
  static const Color calibrationDangerWeak = Color(0xFFFDECEA);

  /// Anchor pin, map legend, model-baseline badge (prototype `--color-info`).
  static const Color calibrationInfo = Color(0xFF1A73E8);
  static const Color calibrationInfoWeak = Color(0xFFE8F0FE);

  /// Success state (frame-group center, parking-window bars, badge.session).
  /// The prototype declares `--color-ok` with the same value as
  /// `--color-primary`; these aliases deliberately share the constants above.
  static const Color calibrationOk = calibrationPrimary;
  static const Color calibrationOkWeak = calibrationPrimaryWeak;
}
