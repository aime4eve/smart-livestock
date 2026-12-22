import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_session_active_badge.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_source_badge.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_status_badge.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// One M1 list row: device title + lifecycle subtitle on the left, the
/// four-state calibration badge (Task 14 component) + E-source badge on the
/// right. Lifecycle plan 2026-12-19 Task 15: the row is driven by the A3
/// device-list triple, so the numeric E metric is gone from the list (no
/// per-device quality calls; the deep values live on the detail page the row
/// taps into). Degraded rows carry recalibration guidance (spec §1.5.4):
/// INVALIDATED keeps the short subtitle pointer, EXPIRED gets the fuller red
/// hint line below (E-lifecycle customer-facing docs, 2026-12-22).
class DeviceCalibrationListRow extends StatelessWidget {
  const DeviceCalibrationListRow({super.key, required this.row, this.onTap});

  final DeviceCalibrationRow row;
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
    final lastCalibrated = endedAt == null
        ? l10n.calibrationNeverCalibrated
        : l10n.calibrationDeviceLastCalibrated(formatDashMdhm(endedAt));
    // Short pointer only for INVALIDATED (admin invalidation, spec §1.5.4);
    // the EXPIRED row shows the red hint line instead, so the recalibration
    // guidance never renders twice on one row. MISSING already reads as
    // "never calibrated · model baseline".
    if (row.needsCalibration &&
        row.lifecycle == DeviceCalibrationStatus.invalidated) {
      return '$lastCalibrated · ${l10n.calibrationRecalibrateHint}';
    }
    return lastCalibrated;
  }

  /// E-lifecycle hint line (customer docs 2026-12-22), straight off the A3
  /// triple: amber countdown inside the last 7 days of a still-VALID window,
  /// red explanation once the session is EXPIRED; null otherwise.
  Widget? _expiryHint(AppLocalizations l10n) {
    if (row.lifecycle == DeviceCalibrationStatus.expired) {
      return Text(
        l10n.calibrationExpiredHint,
        key: Key('calibration-row-hint-${row.device.id}'),
        maxLines: 2,
        overflow: TextOverflow.ellipsis,
        style: CalibrationTypography.caption.copyWith(
          fontSize: 11,
          height: 1.4,
          color: AppColors.calibrationDanger,
        ),
      );
    }
    if (row.isExpiringSoon()) {
      return Text(
        l10n.calibrationExpiryHint(formatYmd(row.expiresAt!)),
        key: Key('calibration-row-hint-${row.device.id}'),
        maxLines: 2,
        overflow: TextOverflow.ellipsis,
        style: CalibrationTypography.caption.copyWith(
          fontSize: 11,
          height: 1.4,
          color: AppColors.calibrationAmber,
        ),
      );
    }
    return null;
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final status = row.device.calibrationStatus;
    final hint = _expiryHint(l10n);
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
                  if (hint != null) ...[
                    const SizedBox(height: 2),
                    hint,
                  ],
                ],
              ),
            ),
            const SizedBox(width: AppSpacing.sm),
            Column(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                // TODO #28: amber "session in progress" pill above the
                // lifecycle badge while the device owns an IN_PROGRESS
                // session — the row tap opens the M2 read-only view then.
                if (row.device.hasActiveSession) ...[
                  CalibrationSessionActiveBadge(
                    key: Key('calibration-row-session-active-${row.device.id}'),
                  ),
                  const SizedBox(height: 2),
                ],
                // Four-state lifecycle badge (T14 component); renders
                // nothing when the backend did not fill the A3 status.
                if (status != null) CalibrationStatusBadge(status: status),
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
