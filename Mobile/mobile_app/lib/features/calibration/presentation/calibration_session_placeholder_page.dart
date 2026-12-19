import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Task 13 placeholder for the M2 calibration-session flow (row taps and the
/// start button land here until Task 14 ships the anchor map + progress ring).
/// Copy reuses the M1 session-prep hint — no new placeholder copy.
class CalibrationSessionPlaceholderPage extends StatelessWidget {
  const CalibrationSessionPlaceholderPage({super.key});

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Scaffold(
      key: const Key('page-calibration-placeholder'),
      backgroundColor: AppColors.calibrationSurfaceAlt,
      appBar: AppBar(title: Text(l10n.calibrationTitle)),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.xl),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.gps_fixed,
                  size: 48, color: AppColors.calibrationPrimary),
              const SizedBox(height: AppSpacing.lg),
              Text(
                l10n.calibrationStartSessionHint,
                textAlign: TextAlign.center,
                style: CalibrationTypography.caption,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
