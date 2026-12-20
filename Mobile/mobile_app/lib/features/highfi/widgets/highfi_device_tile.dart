import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/l10n/enum_labels.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_status_badge.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class HighfiDeviceTile extends StatelessWidget {
  const HighfiDeviceTile({
    super.key,
    required this.device,
    this.onUnbind,
    this.onViewLocation,
    this.onViewHealth,
    this.onViewTrajectory,
    this.onStationary,
    this.onActivate,
    this.onInstall,
    this.onDelete,
  });

  final DeviceItem device;
  final VoidCallback? onUnbind;
  final VoidCallback? onViewLocation;
  final VoidCallback? onViewHealth;
  final VoidCallback? onViewTrajectory;
  final VoidCallback? onStationary;
  final VoidCallback? onActivate;
  final VoidCallback? onInstall;
  final VoidCallback? onDelete;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      key: Key('device-tile-${device.id}'),
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: Theme.of(context).colorScheme.surface,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: Theme.of(context).dividerColor),
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(_typeIcon, size: 28, color: _statusColor),
          const SizedBox(width: AppSpacing.md),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        device.name,
                        style: Theme.of(context).textTheme.titleMedium,
                      ),
                    ),
                    // A3 lifecycle badge (lifecycle plan Task 14): only for
                    // locating devices with a backend-derived status —
                    // capsules are outside the calibration gate.
                    if (device.type.supportsGps &&
                        device.calibrationStatus != null)
                      Padding(
                        padding: const EdgeInsets.only(left: AppSpacing.sm),
                        child: CalibrationStatusBadge(
                          status: device.calibrationStatus!,
                        ),
                      ),
                  ],
                ),
                const SizedBox(height: AppSpacing.xs),
                Text(
                  _subtitle(l10n),
                  style: Theme.of(context).textTheme.bodySmall,
                ),
                if (device.batteryPercent != null) ...[
                  const SizedBox(height: AppSpacing.xs),
                  _BatteryBar(percent: device.batteryPercent!),
                ],
                if (device.hasTamperAlert) ...[
                  const SizedBox(height: AppSpacing.xs),
                  Row(
                    children: [
                      const Icon(
                        Icons.warning,
                        size: 14,
                        color: AppColors.danger,
                      ),
                      const SizedBox(width: 4),
                      Text(
                        '防拆卸告警',
                        style: Theme.of(context).textTheme.labelSmall?.copyWith(
                          color: AppColors.danger,
                        ),
                      ),
                    ],
                  ),
                ],
                const SizedBox(height: AppSpacing.xs),
                Row(
                  children: [
                    Icon(
                      device.isPlatformRegistered
                          ? Icons.cloud_done
                          : Icons.cloud_off,
                      size: 14,
                      color: device.isPlatformRegistered
                          ? AppColors.success
                          : AppColors.textSecondary,
                    ),
                    const SizedBox(width: 4),
                    Text(
                      device.isPlatformRegistered
                          ? '已注册平台 ${device.platformDeviceId}'
                          : '未注册平台',
                      style: Theme.of(context).textTheme.labelSmall?.copyWith(
                        color: device.isPlatformRegistered
                            ? AppColors.success
                            : AppColors.textSecondary,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: AppSpacing.sm),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [
                    if (onActivate != null)
                      TextButton(
                        key: Key('device-activate-${device.id}'),
                        onPressed: onActivate,
                        child: Text(l10n.deviceActivate),
                      ),
                    if (onInstall != null)
                      TextButton(
                        key: Key('device-install-${device.id}'),
                        onPressed: onInstall,
                        child: Text(l10n.deviceInstallTo),
                      ),
                    if (onStationary != null)
                      TextButton(
                        key: Key('device-stationary-${device.id}'),
                        onPressed: onStationary,
                        child: Text(l10n.stationaryCandidatesTitle),
                      ),
                    if (onUnbind != null)
                      TextButton(
                        key: Key('device-unbind-${device.id}'),
                        onPressed: onUnbind,
                        child: Text(l10n.deviceUnbind),
                      ),
                    if (onViewLocation != null)
                      TextButton(
                        key: Key('device-locate-${device.id}'),
                        onPressed: onViewLocation,
                        child: Text(l10n.deviceViewLocation),
                      ),
                    if (onViewHealth != null)
                      TextButton(
                        key: Key('device-health-${device.id}'),
                        onPressed: onViewHealth,
                        child: Text(l10n.deviceViewHealth),
                      ),
                    if (onViewTrajectory != null)
                      TextButton(
                        key: Key('device-trajectory-${device.id}'),
                        onPressed: onViewTrajectory,
                        child: Text(l10n.deviceViewTrajectory),
                      ),
                    if (onDelete != null)
                      TextButton(
                        key: Key('device-delete-${device.id}'),
                        style: TextButton.styleFrom(
                          foregroundColor: AppColors.danger,
                        ),
                        onPressed: onDelete,
                        child: Text(l10n.commonDelete),
                      ),
                  ],
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  IconData get _typeIcon => switch (device.type) {
    DeviceType.gps => Icons.gps_fixed,
    DeviceType.rumenCapsule => Icons.medication,
    DeviceType.earTag => Icons.tag,
  };

  Color get _statusColor => switch (device.status) {
    DeviceStatus.online => AppColors.success,
    DeviceStatus.offline => AppColors.textSecondary,
  };

  String _subtitle(AppLocalizations l10n) {
    final parts = <String>[
      device.boundLivestockCode,
      device.status.localizedLabel(l10n),
    ];
    if (device.rssi != null) parts.add('RSSI ${device.rssi}dBm');
    if (device.signalStrength != null) parts.add('信号${device.signalStrength}');
    // Formatted through the presentation-timezone chain — never the raw
    // ISO string (issue #30).
    final lastSync = parseApiTime(device.lastSync);
    if (lastSync != null) parts.add('同步 ${formatMdhm(lastSync)}');
    return parts.join(' · ');
  }
}

class _BatteryBar extends StatelessWidget {
  const _BatteryBar({required this.percent});

  final int percent;

  @override
  Widget build(BuildContext context) {
    final color = percent > 50
        ? AppColors.success
        : percent > 20
        ? AppColors.warning
        : AppColors.danger;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Text(
          '$percent%',
          style: Theme.of(context).textTheme.labelSmall?.copyWith(color: color),
        ),
        const SizedBox(width: AppSpacing.xs),
        Container(
          width: 60,
          height: 6,
          decoration: BoxDecoration(
            color: AppColors.border,
            borderRadius: BorderRadius.circular(3),
          ),
          child: FractionallySizedBox(
            alignment: Alignment.centerLeft,
            widthFactor: percent / 100,
            child: Container(
              decoration: BoxDecoration(
                color: color,
                borderRadius: BorderRadius.circular(3),
              ),
            ),
          ),
        ),
      ],
    );
  }
}
