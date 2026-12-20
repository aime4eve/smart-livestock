import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Lifecycle calibration status badge (lifecycle plan 2026-12-19 Task 14,
/// spec §3.2 A3): compact pill rendering the four-state
/// [DeviceCalibrationStatus] derived by the backend from the calibration
/// session table. Tokens follow the locked #141 palette
/// (docs/prototypes/2026-12-18-device-static-calibration-tokens.md §1.1
/// badge variants):
///
/// - VALID       → green  (`calibrationOk` on `calibrationOkWeak`)
/// - EXPIRED     → amber  (`calibrationAmber` on `calibrationAmberWeak`)
/// - INVALIDATED → red    (`calibrationDanger` on `calibrationDangerWeak`,
///   the badge.dead variant the prototype reserved for invalidation)
/// - MISSING     → gray   (`calibrationTextTertiary` on `calibrationOutline`,
///   the "从未标定" muted style)
class CalibrationStatusBadge extends StatelessWidget {
  const CalibrationStatusBadge({super.key, required this.status});

  /// Raw backend enum name (VALID/EXPIRED/INVALIDATED/MISSING); unknown
  /// values render nothing so an enum addition degrades to "no badge".
  final String status;

  @override
  Widget build(BuildContext context) {
    final state = deviceCalibrationStatusFromApi(status);
    if (state == null) return const SizedBox.shrink();
    final l10n = AppLocalizations.of(context)!;
    return Container(
      key: Key('calibration-badge-${state.name}'),
      clipBehavior: Clip.antiAlias,
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      decoration: BoxDecoration(
        color: _background(state),
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        _label(l10n, state),
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: TextStyle(
          fontSize: 11,
          fontWeight: FontWeight.w600,
          height: 1.4,
          color: _foreground(state),
        ),
      ),
    );
  }

  String _label(AppLocalizations l10n, DeviceCalibrationStatus state) =>
      switch (state) {
        DeviceCalibrationStatus.valid => l10n.calibrationStatusValid,
        DeviceCalibrationStatus.expired => l10n.calibrationStatusExpired,
        DeviceCalibrationStatus.invalidated =>
          l10n.calibrationStatusInvalidated,
        DeviceCalibrationStatus.missing => l10n.calibrationStatusMissing,
      };

  Color _foreground(DeviceCalibrationStatus state) => switch (state) {
        DeviceCalibrationStatus.valid => AppColors.calibrationOk,
        DeviceCalibrationStatus.expired => AppColors.calibrationAmber,
        DeviceCalibrationStatus.invalidated => AppColors.calibrationDanger,
        DeviceCalibrationStatus.missing => AppColors.calibrationTextTertiary,
      };

  Color _background(DeviceCalibrationStatus state) => switch (state) {
        DeviceCalibrationStatus.valid => AppColors.calibrationOkWeak,
        DeviceCalibrationStatus.expired => AppColors.calibrationAmberWeak,
        DeviceCalibrationStatus.invalidated => AppColors.calibrationDangerWeak,
        DeviceCalibrationStatus.missing => AppColors.calibrationOutline,
      };
}
