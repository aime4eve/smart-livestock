import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_format.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_source_badge.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// One M1 list row: device title + last-calibration subtitle on the left,
/// effective E value (22px metric) + source badge on the right
/// (prototype `.card` device row). Tapping opens the per-device calibration
/// page (placeholder until Task 14).
class DeviceCalibrationListRow extends StatelessWidget {
  const DeviceCalibrationListRow({
    super.key,
    required this.row,
    required this.fallbackBaselineM,
    this.onTap,
  });

  final DeviceCalibrationRow row;
  final double fallbackBaselineM;
  final VoidCallback? onTap;

  /// `666 · GPS定位器 0fba16` — device code + type + EUI last-6 (field-label
  /// discipline: on-site checks match the tag by the EUI tail).
  String _title(AppLocalizations l10n) {
    final eui = row.device.devEui;
    final typeLabel = row.device.deviceTypeName ?? l10n.deviceTypeGps;
    final tail =
        eui == null || eui.length < 6 ? eui : eui.substring(eui.length - 6);
    if (tail == null || tail.isEmpty) return row.device.name;
    return '${row.device.name} · $typeLabel $tail';
  }

  String _subtitle(AppLocalizations l10n) {
    final endedAt = row.lastEndedAt;
    if (endedAt == null) return l10n.calibrationNeverCalibrated;
    return l10n.calibrationDeviceLastCalibrated(formatDashMdhm(endedAt));
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final eValue = row.effectiveEM ?? fallbackBaselineM;
    return InkWell(
      key: Key('calibration-device-row-${row.device.id}'),
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: AppSpacing.md),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    _title(l10n),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: CalibrationTypography.body
                        .copyWith(fontWeight: FontWeight.w600),
                  ),
                  const SizedBox(height: 2),
                  Text(
                    _subtitle(l10n),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: CalibrationTypography.caption,
                  ),
                ],
              ),
            ),
            const SizedBox(width: AppSpacing.sm),
            Column(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                Row(
                  crossAxisAlignment: CrossAxisAlignment.end,
                  children: [
                    Text(
                      formatCalibrationM(eValue),
                      // Prototype inlines 22px on `.metric` for list rows.
                      style: CalibrationTypography.metric
                          .copyWith(fontSize: 22),
                    ),
                    const SizedBox(width: 2),
                    const Padding(
                      padding: EdgeInsets.only(bottom: 2),
                      child: Text('m', style: CalibrationTypography.metricUnit),
                    ),
                  ],
                ),
                const SizedBox(height: 2),
                CalibrationSourceBadge(
                  key: Key('calibration-row-badge-${row.device.id}'),
                  source: row.source,
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
