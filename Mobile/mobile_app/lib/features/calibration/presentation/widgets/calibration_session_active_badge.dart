import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Amber "session in progress" pill (TODO #30/#28): mirrors the
/// [CalibrationStatusBadge] geometry with the amber token pair — the same
/// palette the EXPIRED variant uses, so the visual grammar stays
/// "amber = attention, not failure".
///
/// Renders on the M1 picker rows (TODO #30, key
/// `calibration-sheet-session-active`) and, since TODO #28, on the M1
/// overview rows (key `calibration-row-session-active-<deviceId>`) — each
/// mount point passes its own [Key] so tests can tell the surfaces apart.
class CalibrationSessionActiveBadge extends StatelessWidget {
  const CalibrationSessionActiveBadge({super.key});

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      clipBehavior: Clip.antiAlias,
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      decoration: BoxDecoration(
        color: AppColors.calibrationAmberWeak,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        // Copy reused from the picker badge — one string, two surfaces.
        l10n.calibrationPickDeviceSessionActive,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: const TextStyle(
          fontSize: 11,
          fontWeight: FontWeight.w600,
          height: 1.4,
          color: AppColors.calibrationAmber,
        ),
      ),
    );
  }
}
