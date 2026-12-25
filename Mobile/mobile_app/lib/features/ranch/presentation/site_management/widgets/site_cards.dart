import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Status pill used by S1/S2 site cards.
class SiteStatusPill extends StatelessWidget {
  const SiteStatusPill({super.key, required this.active});

  final bool active;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
      decoration: BoxDecoration(
        color: active ? AppColors.successSoft : AppColors.surfaceMuted,
        borderRadius: AppRadius.pillAll,
      ),
      child: Text(
        active ? l10n.fenceSiteActive : l10n.fenceSiteStatusDisabled,
        style: Theme.of(context).textTheme.labelSmall?.copyWith(
              color: active ? AppColors.successStrong : AppColors.textSecondary,
              fontWeight: FontWeight.w600,
            ),
      ),
    );
  }
}

/// ALERTS / STATUS_ONLY / OFF badge.
class ZoneModeBadge extends StatelessWidget {
  const ZoneModeBadge({super.key, required this.mode});

  final String mode;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final (label, color, soft) = switch (mode) {
      'ALERTS' => (
          l10n.fenceZoneModeAlert,
          AppColors.successStrong,
          AppColors.successSoft,
        ),
      'STATUS_ONLY' => (
          l10n.fenceZoneModeBadgeStatus,
          AppColors.warningStrong,
          AppColors.warningSoft,
        ),
      _ => (l10n.fenceZoneModeOff, AppColors.textSecondary, AppColors.surfaceMuted),
    };
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
      decoration: BoxDecoration(color: soft, borderRadius: AppRadius.pillAll),
      child: Text(
        label,
        key: ValueKey('zone-mode-badge-$mode'),
        style: Theme.of(context).textTheme.labelSmall?.copyWith(
              color: color,
              fontWeight: FontWeight.w600,
            ),
      ),
    );
  }
}

/// S1 read-only grouped card: boundary row + zone rows.
class SiteGroupCard extends StatelessWidget {
  const SiteGroupCard({
    super.key,
    required this.summary,
    this.detail,
    this.activeAlertsByFence = const {},
    this.selectedFenceId,
    this.onZoneSelected,
  });

  final SiteSummary summary;
  final SiteDetail? detail;

  /// GitLab #34: active fence alerts per fence id. A zone row with a
  /// non-zero count renders a tappable badge that opens the alert center
  /// filtered to that fence (available to every role, read-only).
  final Map<String, int> activeAlertsByFence;

  /// GitLab #59: the zone row is the "select a fence below" entry that the
  /// site-monitoring rework left without an onTap. Selecting a row drives
  /// the same onFenceSelected camera fit the map polygon tap uses.
  final String? selectedFenceId;
  final void Function(String fenceId)? onZoneSelected;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final boundary = detail?.boundary;
    final zones = detail?.zones ?? const <SiteGeometry>[];
    final theme = Theme.of(context);

    return Container(
      key: ValueKey('site-group-${summary.id}'),
      margin: const EdgeInsets.only(bottom: AppSpacing.sm),
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              const Icon(Icons.home_outlined, size: 16, color: AppColors.primary),
              const SizedBox(width: 6),
              Expanded(
                child: Text(
                  summary.name,
                  style: theme.textTheme.titleSmall?.copyWith(
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
              SiteStatusPill(active: summary.active),
            ],
          ),
          const SizedBox(height: 4),
          Text(
            _subtitle(l10n),
            style: theme.textTheme.bodySmall,
          ),
          if ((detail?.deviceQuality.isNotEmpty ?? false))
            Text(
              l10n.fenceSiteDeviceQualitySummary(
                '${detail!.deviceQuality.length}',
                '${detail!.deviceQuality.where((q) => q.lowConfidence).length}',
              ),
              key: const ValueKey('site-group-device-quality'),
              style: theme.textTheme.bodySmall?.copyWith(
                color: detail!.deviceQuality.any((q) => q.lowConfidence)
                    ? AppColors.warningStrong
                    : null,
              ),
            ),
          const SizedBox(height: AppSpacing.sm),
          if (boundary == null)
            _WarningRow(
              title: l10n.fenceSiteNoBoundaryLineTitle,
              sub: l10n.fenceSiteNoBoundaryLineSub,
            )
          else
            Material(
              color: selectedFenceId == boundary.fenceId
                  ? AppColors.primary.withValues(alpha: 0.08)
                  : AppColors.surfaceMuted,
              borderRadius: AppRadius.smAll,
              child: InkWell(
                key: ValueKey('site-boundary-row-${boundary.fenceId}'),
                borderRadius: AppRadius.smAll,
                onTap: onZoneSelected == null
                    ? null
                    : () => onZoneSelected!(
                          selectedFenceId == boundary.fenceId
                              ? ''
                              : boundary.fenceId,
                        ),
                child: Padding(
                  padding: const EdgeInsets.symmetric(
                    horizontal: AppSpacing.sm,
                    vertical: 7,
                  ),
                  child: Row(
                    children: [
                      Icon(
                        Icons.crop_square,
                        size: 14,
                        color: selectedFenceId == boundary.fenceId
                            ? AppColors.primary
                            : AppColors.textSecondary,
                      ),
                      const SizedBox(width: 6),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              l10n.fenceSiteBoundaryScope,
                              style: theme.textTheme.labelMedium?.copyWith(
                                fontWeight:
                                    selectedFenceId == boundary.fenceId
                                        ? FontWeight.w700
                                        : FontWeight.w600,
                              ),
                            ),
                            Text(
                              l10n.fenceSiteBoundaryLine(
                                boundary.areaHectares.toStringAsFixed(1),
                              ),
                              style: theme.textTheme.bodySmall,
                            ),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.fenceSiteZoneCount('${zones.length}'),
            style: theme.textTheme.labelMedium?.copyWith(
              fontWeight: FontWeight.w700,
            ),
          ),
          const SizedBox(height: 4),
          if (zones.isEmpty)
            Padding(
              padding: const EdgeInsets.only(left: 20),
              child: Text(
                '${l10n.fenceSiteNoZones} / ${l10n.fenceSiteNoZonesSub}',
                style: theme.textTheme.bodySmall,
              ),
            )
          else
            for (final zone in zones)
              _ZoneRow(
                zone: zone,
                activeAlerts: activeAlertsByFence[zone.fenceId] ?? 0,
                selected: selectedFenceId == zone.fenceId,
                onTap: onZoneSelected == null
                    ? null
                    : () => onZoneSelected!(
                          selectedFenceId == zone.fenceId ? '' : zone.fenceId,
                        ),
              ),
        ],
      ),
    );
  }

  String _subtitle(AppLocalizations l10n) {
    final area = detail?.boundary?.areaHectares ?? summary.boundaryAreaHectares;
    final boundary = area == null
        ? l10n.fenceSiteNoBoundary
        : l10n.fenceSiteSubtitleBoundary(area.toStringAsFixed(1));
    return '$boundary · ${l10n.fenceSiteLivestockCount('${summary.livestockCount}')}';
  }
}

class _ZoneRow extends StatelessWidget {
  const _ZoneRow({
    required this.zone,
    this.activeAlerts = 0,
    this.selected = false,
    this.onTap,
  });

  final SiteGeometry zone;

  /// Active fence alerts on this zone's fence (GitLab #34).
  final int activeAlerts;

  /// GitLab #59: selected zone row; tapping it again clears the selection
  /// and restores the whole-farm camera through onFenceSelected('').
  final bool selected;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final hint = switch (zone.mode) {
      'ALERTS' => l10n.fenceZoneModeHintAlert,
      'STATUS_ONLY' => l10n.fenceZoneModeHintStatus,
      _ => l10n.fenceZoneModeHintOff,
    };
    return Padding(
      key: ValueKey('site-group-zone-${zone.fenceId}'),
      padding: const EdgeInsets.symmetric(vertical: 3),
      child: Material(
        color: selected
            ? AppColors.primary.withValues(alpha: 0.08)
            : Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: AppRadius.smAll,
          side: selected
              ? BorderSide(color: AppColors.primary.withValues(alpha: 0.45))
              : BorderSide.none,
        ),
        child: Semantics(
          selected: selected,
          button: onTap != null,
          child: InkWell(
            key: ValueKey('site-zone-row-${zone.fenceId}'),
            borderRadius: AppRadius.smAll,
            onTap: onTap,
            child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 3),
            child: Row(
              children: [
                const SizedBox(width: 16),
                Icon(
                  Icons.crop_din,
                  size: 12,
                  color: selected ? AppColors.primary : AppColors.textSecondary,
                ),
                const SizedBox(width: 6),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        zone.name,
                        style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                              fontWeight:
                                  selected ? FontWeight.w700 : FontWeight.w400,
                            ),
                      ),
                      Text(
                        '${l10n.alertFenceArea(zone.areaHectares.toStringAsFixed(1))} · $hint',
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                    ],
                  ),
                ),
                // GitLab #34: restore the fence-alert entry lost in the site
                // monitoring rework — a count>0 badge taps through to the alert
                // center filtered by this fence. Read-only, every role.
                if (activeAlerts > 0)
                  GestureDetector(
                    key: ValueKey('site-zone-alert-badge-${zone.fenceId}'),
                    behavior: HitTestBehavior.opaque,
                    onTap: () => context.push(
                      '${AppRoute.alerts.path}?asset=fence&fenceId=${zone.fenceId}&source=fence',
                    ),
                    child: Container(
                      margin: const EdgeInsets.only(left: 4),
                      padding:
                          const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                      decoration: BoxDecoration(
                        color: AppColors.danger.withValues(alpha: 0.1),
                        borderRadius: AppRadius.pillAll,
                      ),
                      child: Text(
                        '⚠ ${l10n.alertFenceAlertCount(activeAlerts)}',
                        style: Theme.of(context).textTheme.labelSmall?.copyWith(
                              fontWeight: FontWeight.w700,
                              color: AppColors.danger,
                            ),
                      ),
                    ),
                  ),
                const SizedBox(width: 4),
                ZoneModeBadge(mode: zone.mode),
              ],
            ),
          ),
        ),
      ),
      ),
    );
  }
}

class _WarningRow extends StatelessWidget {
  const _WarningRow({required this.title, required this.sub});

  final String title;
  final String sub;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.sm,
        vertical: 7,
      ),
      decoration: BoxDecoration(
        color: AppColors.warningSoft,
        borderRadius: AppRadius.smAll,
      ),
      child: Row(
        children: [
          const Icon(Icons.warning_amber, size: 14, color: AppColors.warningStrong),
          const SizedBox(width: 6),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  style: Theme.of(context).textTheme.labelMedium?.copyWith(
                        fontWeight: FontWeight.w600,
                      ),
                ),
                Text(sub, style: Theme.of(context).textTheme.bodySmall),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// S2 management card with meta pills and a trailing chevron.
class SiteSummaryCard extends StatelessWidget {
  const SiteSummaryCard({
    super.key,
    required this.summary,
    this.onTap,
  });

  final SiteSummary summary;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final theme = Theme.of(context);
    final area = summary.boundaryAreaHectares;
    final zonePill = summary.participatingZoneCount > 0
        ? l10n.fenceSitePillZonesParticipating(
            '${summary.zoneCount}',
            '${summary.participatingZoneCount}',
          )
        : l10n.fenceSitePillZones('${summary.zoneCount}');

    return Padding(
      padding: const EdgeInsets.only(bottom: AppSpacing.sm),
      child: Material(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        child: InkWell(
          key: ValueKey('site-card-${summary.id}'),
          onTap: onTap,
          borderRadius: AppRadius.mdAll,
          child: Container(
            padding: const EdgeInsets.all(AppSpacing.md),
            decoration: BoxDecoration(
              borderRadius: AppRadius.mdAll,
              border: Border.all(color: AppColors.border),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        summary.name,
                        style: theme.textTheme.titleSmall?.copyWith(
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                    SiteStatusPill(active: summary.active),
                    const SizedBox(width: 4),
                    const Icon(Icons.chevron_right, size: 18),
                  ],
                ),
                const SizedBox(height: 3),
                Text(
                  area == null
                      ? l10n.fenceSiteNoBoundary
                      : l10n.fenceSiteSubtitleBoundary(area.toStringAsFixed(1)),
                  style: theme.textTheme.bodySmall,
                ),
                const SizedBox(height: AppSpacing.sm),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    _MetaPill(label: zonePill),
                    _MetaPill(
                      label: l10n.fenceSitePillLivestock('${summary.livestockCount}'),
                    ),
                    if (summary.activeAlertCount > 0)
                      // GitLab #34: the alerts pill is tappable (site
                      // management page is owner/B2B-only) and opens the
                      // alert center filtered by fence assets.
                      _MetaPill(
                        label: l10n.fenceSitePillAlerts('${summary.activeAlertCount}'),
                        warning: true,
                        trailingChevron: true,
                        onTap: () => context.push(
                          '${AppRoute.alerts.path}?asset=fence&source=fence',
                        ),
                      ),
                    _MetaPill(
                      label: area == null
                          ? l10n.fenceSiteBoundaryMissingPill
                          : l10n.fenceSiteBoundaryNormalPill,
                      warning: area == null,
                    ),
                    _MetaPill(
                      label: summary.hasAdjacency
                          ? l10n.fenceSitePillAdjacency
                          : l10n.fenceSitePillAdjacencyNone,
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _MetaPill extends StatelessWidget {
  const _MetaPill({
    required this.label,
    this.warning = false,
    this.onTap,
    this.trailingChevron = false,
  });

  final String label;
  final bool warning;

  /// Optional tap (GitLab #34): only the alerts pill is tappable today.
  final VoidCallback? onTap;

  /// Trailing "›" chevron (12sp, same colour as the pill text, 1px left
  /// gap) marking the pill as tappable.
  final bool trailingChevron;

  @override
  Widget build(BuildContext context) {
    final pill = Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
      decoration: BoxDecoration(
        color: warning ? AppColors.warningSoft : AppColors.surfaceMuted,
        borderRadius: AppRadius.pillAll,
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            label,
            style: Theme.of(context).textTheme.labelSmall?.copyWith(
                  color:
                      warning ? AppColors.warningStrong : AppColors.textSecondary,
                ),
          ),
          if (trailingChevron) ...[
            const SizedBox(width: 1),
            Text(
              '›',
              style: Theme.of(context).textTheme.labelSmall?.copyWith(
                    fontSize: 12,
                    color: warning
                        ? AppColors.warningStrong
                        : AppColors.textSecondary,
                  ),
            ),
          ],
        ],
      ),
    );
    if (onTap == null) return pill;
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: onTap,
      child: pill,
    );
  }
}
