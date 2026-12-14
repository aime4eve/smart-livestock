import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/models/subscription_tier.dart';
import 'package:hkt_livestock_agentic/features/ai_anomaly/presentation/widgets/anomaly_score_chip.dart';
import 'package:hkt_livestock_agentic/features/gateways/presentation/gateway_distance_card.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/livestock_movement_card.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/widgets/trajectory_sheet.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/subscription_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Enhanced livestock quick panel shown when tapping a map marker.
class LivestockDetailSheet extends StatelessWidget {
  const LivestockDetailSheet({
    super.key,
    required this.marker,
    this.relatedAlerts = const [],
  });

  final RanchLivestockMarker marker;
  final List<RanchAlertData> relatedAlerts;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final activeAlerts = relatedAlerts
        .where((a) => a.status == 'ACTIVE')
        .toList();
    final healthColor = _healthColor(marker.healthStatus);

    return Container(
      constraints: BoxConstraints(
        maxHeight: MediaQuery.of(context).size.height * 0.82,
      ),
      decoration: const BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
        boxShadow: [
          BoxShadow(
            offset: Offset(0, -4),
            blurRadius: 24,
            color: Color.fromRGBO(38, 49, 38, 0.15),
          ),
        ],
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          // Handle + close
          _buildHandle(context),
          // Single scroll body (issue #37): the cards and the related-alerts
          // list share one scroll view. Two competing scroll areas left the
          // fixed cards clipped in one and an oversized empty list in the
          // other on small phones.
          Flexible(
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  // Health row: dot + code + status + detail link
                  Padding(
                    padding: const EdgeInsets.fromLTRB(14, 10, 14, 6),
                    child: Row(
                      children: [
                        Container(
                          width: 12,
                          height: 12,
                          decoration: BoxDecoration(
                            color: healthColor,
                            shape: BoxShape.circle,
                          ),
                        ),
                        const SizedBox(width: 8),
                        Text(
                          marker.livestockCode,
                          style: const TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w700,
                            color: AppColors.textPrimary,
                          ),
                        ),
                        const SizedBox(width: 6),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 8,
                            vertical: 2,
                          ),
                          decoration: BoxDecoration(
                            color: healthColor.withValues(alpha: 0.1),
                            borderRadius: BorderRadius.circular(8),
                          ),
                          child: Text(
                            _healthLabel(marker.healthStatus, l10n),
                            style: TextStyle(
                              fontSize: 9,
                              fontWeight: FontWeight.w600,
                              color: healthColor,
                            ),
                          ),
                        ),
                        // AI anomaly badge (Standard+, hidden when score negligible)
                        Consumer(
                          builder: (context, ref, _) {
                            final tier =
                                ref
                                    .watch(subscriptionControllerProvider)
                                    .value
                                    ?.tier ??
                                SubscriptionTier.basic;
                            if (!checkTierAccess(
                              tier,
                              FeatureFlags.healthScore,
                            )) {
                              return const SizedBox.shrink();
                            }
                            return Padding(
                              padding: const EdgeInsets.only(left: 6),
                              child: AnomalyScoreChip(
                                livestockId: marker.livestockId,
                              ),
                            );
                          },
                        ),
                        const Spacer(),
                        GestureDetector(
                          behavior: HitTestBehavior.opaque,
                          onTap: () {
                            Navigator.of(context).pop();
                            context.push('/livestock/${marker.livestockId}');
                          },
                          child: Container(
                            // Padded tap target: bare 9px text was untappable on phones.
                            padding: const EdgeInsets.symmetric(
                              horizontal: 10,
                              vertical: 8,
                            ),
                            margin: const EdgeInsets.only(left: 8),
                            child: Text(
                              l10n.ranchLivestockDetailBtn,
                              style: const TextStyle(
                                fontSize: 12,
                                fontWeight: FontWeight.w600,
                                color: AppColors.primary,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                  // Active alert banner
                  if (activeAlerts.isNotEmpty)
                    _buildAlertBanner(context, activeAlerts.first, l10n),
                  // Stats grid 2x2
                  Padding(
                    padding: const EdgeInsets.fromLTRB(14, 6, 14, 6),
                    child: Row(
                      children: [
                        Expanded(
                          child: _StatCard(
                            label: l10n.livestockSheetLastLoc,
                            value:
                                '${marker.latitude.toStringAsFixed(2)}°\n${marker.longitude.toStringAsFixed(2)}°',
                            valueSize: 10,
                            sub: l10n.livestockSheetCurrentPos,
                          ),
                        ),
                        const SizedBox(width: 6),
                        Expanded(
                          child: _StatCard(
                            label: l10n.livestockSheetHealthStatus,
                            value: _healthLabel(marker.healthStatus, l10n),
                            valueColor: healthColor,
                            sub: marker.primaryAlert.isNotEmpty
                                ? _alertLabel(marker.primaryAlert, l10n)
                                : l10n.livestockSheetNormal,
                          ),
                        ),
                      ],
                    ),
                  ),
                  // 通讯距离（NIX-219 F2/F9）
                  GatewayDistanceCard(livestockId: marker.livestockId),
                  // 运动信息（issue #23）：当前速度 / 今日行程 / 今日活动量对自身基线
                  LivestockMovementCard(livestockId: marker.livestockId),
                  // Quick actions
                  Padding(
                    padding: const EdgeInsets.fromLTRB(14, 4, 14, 8),
                    child: Row(
                      children: [
                        Expanded(
                          child: _QuickAction(
                            label: l10n.alertActionTrajectory,
                            icon: Icons.show_chart,
                            bgColor: AppColors.aiAnomaly.withValues(alpha: 0.1),
                            fgColor: AppColors.aiAnomaly,
                            onTap: () {
                              Navigator.of(context).pop();
                              showTrajectorySheet(
                                context,
                                marker.livestockId,
                                livestockCode: marker.livestockCode,
                              );
                            },
                          ),
                        ),
                        const SizedBox(width: 5),
                        Expanded(
                          child: _QuickAction(
                            label: l10n.alertActionLocate,
                            icon: Icons.location_on,
                            bgColor: AppColors.info,
                            fgColor: Colors.white,
                            onTap: () => Navigator.of(context).pop(),
                          ),
                        ),
                        if (activeAlerts.isNotEmpty) ...[
                          const SizedBox(width: 5),
                          Expanded(
                            child: _QuickAction(
                              label: l10n.ranchSectionFenceAlerts,
                              icon: Icons.notifications,
                              bgColor: AppColors.danger.withValues(alpha: 0.1),
                              fgColor: AppColors.danger,
                              onTap: () {
                                Navigator.of(context).pop();
                                context.push(AppRoute.alerts.path);
                              },
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                  if (relatedAlerts.isNotEmpty) _buildRelatedAlerts(l10n),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildHandle(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    // The row must span the sheet's full width: a Stack sizes itself to its
    // non-positioned children (the 32px drag handle), so a shrink-wrapped row
    // made `Positioned(right: 14)` measure from the handle's edge and parked
    // the close button on top of the drag handle instead of the sheet's
    // top-right corner. Stretching the row (the parent Column hands out a
    // loose but bounded width constraint, so double.infinity resolves to the
    // sheet width) re-anchors `right: 14` to the sheet's corner.
    // The row must also be tall enough to hold the close button (top 10 + 24
    // = 34); when it was only 11px tall the button below y=11 was clipped
    // (default Clip.hardEdge) and could not be tapped.
    return SizedBox(
      width: double.infinity,
      height: 34,
      child: Stack(
        alignment: Alignment.topCenter,
        children: [
          Container(
            width: 32,
            height: 3,
            margin: const EdgeInsets.only(top: 8),
            decoration: BoxDecoration(
              color: AppColors.border,
              borderRadius: BorderRadius.circular(2),
            ),
          ),
          Positioned(
            top: 10,
            right: 14,
            child: Semantics(
              button: true,
              label: l10n.commonClose,
              child: Tooltip(
                message: l10n.commonClose,
                child: GestureDetector(
                  onTap: () => Navigator.of(context).pop(),
                  child: Container(
                    width: 24,
                    height: 24,
                    decoration: const BoxDecoration(
                      color: AppColors.surface,
                      shape: BoxShape.circle,
                    ),
                    child: const Icon(
                      Icons.close,
                      size: 14,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildAlertBanner(
    BuildContext context,
    RanchAlertData alert,
    AppLocalizations l10n,
  ) {
    final sevColor = _alertColor(alert.severity);
    return GestureDetector(
      onTap: () {
        Navigator.of(context).pop();
        context.push(AppRoute.alerts.path);
      },
      child: Container(
        margin: const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
        decoration: BoxDecoration(
          color: sevColor.withValues(alpha: 0.06),
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: sevColor.withValues(alpha: 0.2)),
        ),
        child: Row(
          children: [
            Container(
              width: 28,
              height: 28,
              decoration: BoxDecoration(
                color: sevColor.withValues(alpha: 0.1),
                borderRadius: BorderRadius.circular(7),
              ),
              child: Icon(_alertIcon(alert.type), size: 14, color: sevColor),
            ),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                alert.message,
                style: TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w600,
                  height: 1.3,
                  color: sevColor,
                ),
              ),
            ),
            const Icon(
              Icons.chevron_right,
              size: 14,
              color: AppColors.textSecondary,
            ),
          ],
        ),
      ),
    );
  }

  /// Related alerts live inside the sheet's single scroll body. A separate
  /// bounded list competed with the card area for height and left one half
  /// clipped and the other half empty on small phones (issue #37).
  Widget _buildRelatedAlerts(AppLocalizations l10n) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(14, 4, 14, 4),
          child: Align(
            alignment: Alignment.centerLeft,
            child: Text(
              '${l10n.livestockSheetRelatedAlerts} (${relatedAlerts.length})',
              style: const TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w600,
                color: AppColors.textSecondary,
              ),
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(14, 0, 14, 14),
          child: Column(
            children: [
              for (final alert in relatedAlerts)
                Padding(
                  padding: const EdgeInsets.symmetric(vertical: 4),
                  child: Row(
                    children: [
                      Container(
                        width: 20,
                        height: 20,
                        decoration: BoxDecoration(
                          color: _alertColor(
                            alert.severity,
                          ).withValues(alpha: 0.1),
                          borderRadius: BorderRadius.circular(5),
                        ),
                        child: Icon(
                          _alertIcon(alert.type),
                          size: 11,
                          color: _alertColor(alert.severity),
                        ),
                      ),
                      const SizedBox(width: 6),
                      Expanded(
                        child: Text(
                          alert.message,
                          style: const TextStyle(
                            fontSize: 9,
                            color: AppColors.textSecondary,
                          ),
                        ),
                      ),
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 5,
                          vertical: 1,
                        ),
                        decoration: BoxDecoration(
                          color: _alertColor(
                            alert.severity,
                          ).withValues(alpha: 0.1),
                          borderRadius: BorderRadius.circular(3),
                        ),
                        child: Text(
                          alert.severity == 'CRITICAL'
                              ? l10n.alertSeverityCritical
                              : l10n.alertSeverityWarning,
                          style: TextStyle(
                            fontSize: 8,
                            fontWeight: FontWeight.w600,
                            color: _alertColor(alert.severity),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
            ],
          ),
        ),
      ],
    );
  }

  Color _healthColor(String status) {
    return switch (status) {
      'CRITICAL' => AppColors.danger,
      'WARNING' => AppColors.warning,
      _ => AppColors.success,
    };
  }

  String _healthLabel(String status, AppLocalizations l10n) {
    return switch (status) {
      'CRITICAL' => l10n.ranchHealthStatusCritical,
      'WARNING' => l10n.ranchHealthStatusWarning,
      _ => l10n.ranchHealthStatusNormal,
    };
  }

  String _alertLabel(String alert, AppLocalizations l10n) {
    return switch (alert) {
      'FENCE_BREACH' => l10n.alertTypeFenceBreach,
      'FENCE_APPROACH' => l10n.alertTypeFenceApproach,
      'ZONE_APPROACH' => l10n.alertTypeZoneApproach,
      'TEMPERATURE_ABNORMAL' => l10n.alertTypeTemperatureAbnormal,
      'DIGESTIVE_ABNORMAL' => l10n.alertTypeDigestiveAbnormal,
      'ESTRUS' => l10n.alertTypeEstrus,
      'CALVING_WARNING' => l10n.alertTypeCalvingWarning,
      'EPIDEMIC' => l10n.alertTypeEpidemic,
      'AI_ANOMALY' => l10n.alertTypeAiAnomaly,
      // GitLab #101: device-originated primary alerts were falling through
      // the switch and leaking the raw enum (DEVICE_OFFLINE) into the health
      // card, untranslated in both locales. Map every device type the
      // backend can put into primaryAlert.
      'DEVICE_OFFLINE' => l10n.highfiStateOffline,
      'DEVICE_TAMPER' => l10n.alertTypeDeviceTamper,
      'DEVICE_LOW_BATTERY' => l10n.alertTypeDeviceLowBattery,
      'DEVICE_CLOCK_ABNORMAL' => l10n.alertTypeDeviceClockAbnormal,
      _ => alert,
    };
  }

  Color _alertColor(String severity) {
    return switch (severity) {
      'CRITICAL' => AppColors.danger,
      'WARNING' => AppColors.warning,
      'INFO' => AppColors.info,
      _ => AppColors.warning,
    };
  }

  IconData _alertIcon(String type) {
    return switch (type) {
      'FENCE_BREACH' || 'FENCE_APPROACH' || 'ZONE_APPROACH' => Icons.fence,
      'TEMPERATURE_ABNORMAL' => Icons.thermostat,
      'DIGESTIVE_ABNORMAL' => Icons.pets,
      'ESTRUS' => Icons.favorite,
      'CALVING_WARNING' => Icons.pregnant_woman,
      'EPIDEMIC' => Icons.shield,
      'AI_ANOMALY' => Icons.psychology,
      'DEVICE_TAMPER' => Icons.sensors,
      'DEVICE_LOW_BATTERY' => Icons.battery_alert,
      _ => Icons.warning,
    };
  }
}

// ── Helper widgets ──

class _StatCard extends StatelessWidget {
  const _StatCard({
    required this.label,
    required this.value,
    this.sub,
    this.valueColor,
    this.valueSize = 13,
  });
  final String label;
  final String value;
  final String? sub;
  final Color? valueColor;
  final double valueSize;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: BorderRadius.circular(8),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            label,
            style: const TextStyle(fontSize: 8, color: AppColors.textSecondary),
          ),
          const SizedBox(height: 2),
          Text(
            value,
            style: TextStyle(
              fontSize: valueSize,
              fontWeight: FontWeight.w700,
              color: valueColor ?? AppColors.textPrimary,
            ),
          ),
          if (sub != null) ...[
            const SizedBox(height: 2),
            Text(
              sub!,
              style: const TextStyle(
                fontSize: 8,
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ],
      ),
    );
  }
}

class _QuickAction extends StatelessWidget {
  const _QuickAction({
    required this.label,
    required this.icon,
    required this.bgColor,
    required this.fgColor,
    required this.onTap,
  });
  final String label;
  final IconData icon;
  final Color bgColor;
  final Color fgColor;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 8),
        decoration: BoxDecoration(
          color: bgColor,
          borderRadius: BorderRadius.circular(6),
        ),
        child: Column(
          children: [
            Icon(icon, size: 14, color: fgColor),
            const SizedBox(height: 2),
            Text(
              label,
              style: TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w600,
                color: fgColor,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
