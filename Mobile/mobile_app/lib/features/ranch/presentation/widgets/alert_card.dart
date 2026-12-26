import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_type_labels.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/fence_phase_style.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';

/// A single alert item in the drill-down list.
///
/// Visually distinguishes read vs unread alerts and shows
/// type-specific metadata (distance/direction for fence, etc.).
class AlertCard extends StatelessWidget {
  const AlertCard({
    super.key,
    required this.alert,
    this.onTap,
    this.onDismiss,
    this.showDismiss = false,
  });

  final RanchAlertData alert;
  final VoidCallback? onTap;
  final VoidCallback? onDismiss;
  final bool showDismiss;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final isUnread = !alert.read;
    final isPhase = FencePhaseStyle.hasPhase(alert.phase);
    final severityColor = isPhase
        ? FencePhaseStyle.color(alert.phase, alert.severity)
        : _severityColor(alert.severity);
    final typeIcon =
        isPhase ? FencePhaseStyle.icon(alert.phase) : _typeIcon(alert.type);

    return Material(
      color: isUnread
          ? severityColor.withValues(alpha: 0.04)
          : theme.colorScheme.surface,
      borderRadius: BorderRadius.circular(10),
      child: InkWell(
        key: Key('alert-card-${alert.id}'),
        borderRadius: BorderRadius.circular(10),
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(
            horizontal: AppSpacing.md,
            vertical: AppSpacing.sm,
          ),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(10),
            border: Border.all(
              color: isUnread
                  ? severityColor.withValues(alpha: 0.3)
                  : AppColors.border.withValues(alpha: 0.5),
              width: isUnread ? 1.5 : 0.5,
            ),
          ),
          child: Row(
            children: [
              // Unread indicator dot
              if (isUnread)
                Container(
                  width: 8,
                  height: 8,
                  margin: const EdgeInsets.only(right: AppSpacing.sm),
                  decoration: BoxDecoration(
                    color: severityColor,
                    shape: BoxShape.circle,
                  ),
                )
              else
                const SizedBox(width: 8 + AppSpacing.sm),

              // Type icon
              Container(
                width: 32,
                height: 32,
                decoration: BoxDecoration(
                  color: severityColor.withValues(alpha: 0.1),
                  borderRadius: BorderRadius.circular(6),
                ),
                child: Icon(typeIcon, color: severityColor, size: 18),
              ),
              const SizedBox(width: AppSpacing.sm),

              // Content
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      alert.message,
                      style: theme.textTheme.bodyMedium?.copyWith(
                        fontWeight: isUnread ? FontWeight.w600 : FontWeight.normal,
                        color: isUnread ? AppColors.textPrimary : AppColors.textSecondary,
                      ),
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
                    const SizedBox(height: 2),
                    Row(
                      children: [
                        Text(
                          isPhase
                              ? FencePhaseStyle.label(
                                  L10n.instance, alert.phase)
                              : _typeLabel(alert.type),
                          style: theme.textTheme.labelSmall?.copyWith(
                            color: severityColor,
                          ),
                        ),
                        if (alert.isRebased) ...[
                          const SizedBox(width: 4),
                          Text(
                            L10n.instance.alertFenceRebasedTag,
                            style: theme.textTheme.labelSmall?.copyWith(
                              color: AppColors.textSecondary,
                            ),
                          ),
                        ],
                        if (isPhase &&
                            FencePhaseStyle.distanceLabel(
                                    L10n.instance, alert.signedDistanceM) !=
                                null) ...[
                          const SizedBox(width: AppSpacing.sm),
                          Text(
                            FencePhaseStyle.distanceLabel(
                                L10n.instance, alert.signedDistanceM)!,
                            style: theme.textTheme.labelSmall?.copyWith(
                              color: AppColors.textSecondary,
                            ),
                          ),
                        ],
                        if (alert.distance != null) ...[
                          const SizedBox(width: AppSpacing.sm),
                          Text(
                            '${alert.distance!.toStringAsFixed(0)}m',
                            style: theme.textTheme.labelSmall?.copyWith(
                              color: AppColors.textSecondary,
                            ),
                          ),
                        ],
                        if (alert.direction != null) ...[
                          const SizedBox(width: 4),
                          Text(
                            alert.direction!,
                            style: theme.textTheme.labelSmall?.copyWith(
                              color: AppColors.textSecondary,
                            ),
                          ),
                        ],
                        const Spacer(),
                        if (alert.occurredAt != null)
                          Text(
                            _formatTime(alert.occurredAt!),
                            style: theme.textTheme.labelSmall?.copyWith(
                              color: AppColors.textSecondary,
                            ),
                          ),
                      ],
                    ),
                  ],
                ),
              ),

              // Status badge or dismiss
              if (showDismiss && alert.status == 'ACTIVE')
                IconButton(
                  onPressed: onDismiss,
                  icon: const Icon(Icons.close, size: 18, color: AppColors.textSecondary),
                  tooltip: L10n.instance.ranchActionDismiss,
                  padding: EdgeInsets.zero,
                  constraints: const BoxConstraints(minWidth: 28, minHeight: 28),
                )
              else if (alert.status != 'ACTIVE')
                _StatusBadge(status: alert.status),
            ],
          ),
        ),
      ),
    );
  }

  Color _severityColor(String severity) => switch (severity) {
    'CRITICAL' || 'HIGH' => AppColors.danger,
    'WARNING' || 'MEDIUM' => AppColors.warning,
    _ => AppColors.info,
  };

  IconData _typeIcon(String type) => switch (type) {
    'FENCE_BREACH' || 'FENCE_APPROACH' || 'ZONE_APPROACH' => Icons.fence,
    'TEMPERATURE_ABNORMAL' || 'FEVER' => Icons.thermostat,
    'DIGESTIVE_ABNORMAL' || 'BEHAVIOR_ABNORMAL' => Icons.pets,
    'ESTRUS' => Icons.favorite,
    'CALVING_WARNING' => Icons.pregnant_woman,
    'EPIDEMIC' => Icons.shield,
    _ => Icons.warning,
  };

  String _typeLabel(String type) {
    final l = L10n.instance;
    // Ranch tab keeps its short labels; codes without a short label fall
    // back to the single full-name mapping instead of the raw enum (#154).
    return switch (type) {
      'FENCE_BREACH' => l.ranchAlertTypeFenceBreach,
      'FENCE_APPROACH' => l.ranchAlertTypeFenceApproach,
      'ZONE_APPROACH' => l.ranchAlertTypeZoneApproach,
      'TEMPERATURE_ABNORMAL' || 'FEVER' => l.ranchAlertTypeFever,
      'DIGESTIVE_ABNORMAL' || 'BEHAVIOR_ABNORMAL' => l.ranchAlertTypeDigestive,
      'ESTRUS' => l.ranchAlertTypeEstrus,
      'CALVING_WARNING' => l.ranchAlertTypeCalving,
      'EPIDEMIC' => l.ranchAlertTypeEpidemic,
      _ => alertTypeLabel(l, type),
    };
  }

  String _formatTime(String iso) {
    try {
      final dt = DateTime.parse(iso);
      final now = DateTime.now();
      final diff = now.difference(dt);
      final l = L10n.instance;
      if (diff.inMinutes < 60) return l.ranchTimeMinutesAgo(diff.inMinutes);
      if (diff.inHours < 24) return l.ranchTimeHoursAgo(diff.inHours);
      return l.ranchTimeDaysAgo(diff.inDays);
    } catch (_) {
      return '';
    }
  }
}

class _StatusBadge extends StatelessWidget {
  const _StatusBadge({required this.status});
  final String status;

  @override
  Widget build(BuildContext context) {
    final l = L10n.instance;
    final (label, color) = switch (status) {
      'DISMISSED' => (l.ranchAlertStatusDismissed, AppColors.textSecondary),
      'AUTO_RESOLVED' => (l.ranchAlertStatusAutoResolved, AppColors.success),
      'HANDLED' => (l.ranchAlertStatusHandled, AppColors.success),
      'ARCHIVED' => (l.ranchAlertStatusArchived, AppColors.textSecondary),
      _ => ('', AppColors.textSecondary),
    };
    if (label.isEmpty) return const SizedBox.shrink();
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.1),
        borderRadius: BorderRadius.circular(4),
      ),
      child: Text(
        label,
        style: TextStyle(color: color, fontSize: 11),
      ),
    );
  }
}
