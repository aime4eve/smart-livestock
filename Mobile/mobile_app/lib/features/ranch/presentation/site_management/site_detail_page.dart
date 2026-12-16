import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/permissions/role_permission.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/site_geometry.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/boundary_editor_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_cards.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_toast.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/site_draft.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/zone_form_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// S4 预警区域管理详情。
class SiteDetailPage extends ConsumerWidget {
  const SiteDetailPage({
    super.key,
    required this.siteId,
    this.onEditBoundary,
    this.onAddZone,
    this.onEditZone,
    this.onAdjacency,
  });

  final String siteId;
  final VoidCallback? onEditBoundary;
  final VoidCallback? onAddZone;
  final void Function(SiteGeometry zone)? onEditZone;
  final VoidCallback? onAdjacency;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final async = ref.watch(siteManagementControllerProvider);
    final summary =
        async.value?.sites.where((site) => site.id == siteId).firstOrNull;
    final detail = async.value?.detailOf(siteId);

    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        title: Text(detail?.name ?? summary?.name ?? l10n.fenceSiteTitle),
        actions: [
          TextButton(
            key: const ValueKey('site-detail-rename'),
            onPressed: detail == null
                ? null
                : () => _rename(context, ref, detail),
            child: Text(l10n.fenceSiteRename),
          ),
        ],
      ),
      body: async.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (error, _) => Center(
          child: Text(userFacingErrorMessage(error, l10n)),
        ),
        data: (data) {
          final current = data.detailOf(siteId);
          if (current == null) {
            return Center(child: Text(l10n.fenceSiteNoBoundary));
          }
          final summary = data.sites
              .where((site) => site.id == siteId)
              .firstOrNull;
          final role = ref.watch(sessionControllerProvider).role;
          final canAddLivestock =
              role != null && RolePermission.canAssignLivestockSite(role);
          return ListView(
            key: const ValueKey('site-detail-page'),
            padding: const EdgeInsets.all(AppSpacing.lg),
            children: [
              Text(
                '${l10n.navRanch} › ${current.name}',
                style: Theme.of(context).textTheme.bodySmall,
              ),
              const SizedBox(height: AppSpacing.sm),
              _BoundaryCard(
                detail: current,
                overlap: current.boundaryOverlapPercent == null
                    ? null
                    : (
                        site: current.boundaryOverlapSite ?? '',
                        percent: current.boundaryOverlapPercent!,
                      ),
                onEdit: onEditBoundary ?? () => _editBoundary(context, current),
                onRemove: () => _removeBoundary(context, ref, current),
              ),
              const SizedBox(height: AppSpacing.md),
              _ZonesSection(
                detail: current,
                onAdd: onAddZone ??
                    () => _addZone(context, ref, current),
                onEdit: onEditZone ??
                    (zone) => _editZone(context, ref, current, zone),
                onBadge: (zone) => _changeMode(context, ref, current, zone),
                onDelete: (zone) => _deleteZone(context, ref, current, zone),
              ),
              const SizedBox(height: AppSpacing.md),
              // Issue #131: batch "add livestock to this site" entry,
              // manager roles only (same gating as PUT /livestock/site),
              // and only while the site is ACTIVE — the backend rejects
              // assignments to disabled sites with 404, so a visible
              // entry would only lead into a misleading error.
              if (canAddLivestock && current.active) ...[
                SizedBox(
                  width: double.infinity,
                  child: FilledButton.tonal(
                    key: const ValueKey('site-detail-add-livestock'),
                    onPressed: () =>
                        _addLivestock(context, ref, current),
                    child: Text(
                      '＋ ${AppLocalizations.of(context)!.livestockSiteAddLivestock}',
                    ),
                  ),
                ),
                const SizedBox(height: AppSpacing.md),
              ],
              _DeviceQualityCard(items: current.deviceQuality),
              const SizedBox(height: AppSpacing.md),
              _SettingsCard(
                detail: current,
                summary: summary,
                onAdjacency: onAdjacency,
                onToggleStatus: () => _toggleStatus(context, ref, current),
                onDelete: () => _deleteSite(context, ref, current),
              ),
              const SizedBox(height: AppSpacing.md),
              Text(
                l10n.fenceSiteDeleteNote,
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
          );
        },
      ),
    );
  }

  Future<void> _editBoundary(BuildContext context, SiteDetail detail) async {
    await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => BoundaryEditorPage(
          siteId: detail.id,
          siteName: detail.name,
          boundary: detail.boundary,
          zones: detail.zones,
        ),
      ),
    );
  }

  Future<void> _addZone(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
  ) async {
    final boundary = detail.boundary?.points;
    final points = boundary == null
        ? samplePolygonForSource('MANUAL')
        : insideSeedPolygon(boundary);
    final created = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => ZoneFormPage(
          siteName: detail.name,
          siteId: detail.id,
          boundary: boundary,
          initialPoints: points,
        ),
      ),
    );
    if (created == true && context.mounted) {
      SiteToast.show(context, AppLocalizations.of(context)!.fenceZoneAdded);
    }
  }

  Future<void> _editZone(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
    SiteGeometry zone,
  ) async {
    final saved = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => ZoneFormPage(
          siteName: detail.name,
          siteId: detail.id,
          boundary: detail.boundary?.points,
          initialPoints: zone.points,
          editing: zone,
        ),
      ),
    );
    if (saved == true && context.mounted) {
      SiteToast.show(context, AppLocalizations.of(context)!.fenceZoneSaved);
    }
  }

  Future<void> _rename(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final controller = TextEditingController(text: detail.name);
    final saved = await showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      builder: (sheetContext) => Padding(
        padding: EdgeInsets.only(
          left: AppSpacing.lg,
          right: AppSpacing.lg,
          top: AppSpacing.lg,
          bottom: MediaQuery.of(sheetContext).viewInsets.bottom + AppSpacing.lg,
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              l10n.fenceSiteRenameTitle,
              style: Theme.of(sheetContext).textTheme.titleMedium,
            ),
            const SizedBox(height: 4),
            Text(
              l10n.fenceSiteRenameNote,
              style: Theme.of(sheetContext).textTheme.bodySmall,
            ),
            const SizedBox(height: AppSpacing.md),
            TextField(
              key: const ValueKey('site-rename-input'),
              controller: controller,
              autofocus: true,
              decoration: InputDecoration(
                labelText: l10n.fenceSiteName,
                hintText: l10n.fenceSiteNameHint,
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                TextButton(
                  onPressed: () => Navigator.of(sheetContext).pop(false),
                  child: Text(l10n.commonCancel),
                ),
                const SizedBox(width: AppSpacing.sm),
                FilledButton(
                  key: const ValueKey('site-rename-save'),
                  onPressed: () {
                    if (controller.text.trim().isEmpty) {
                      SiteToast.show(sheetContext, l10n.fenceSiteNameEmpty);
                      return;
                    }
                    Navigator.of(sheetContext).pop(true);
                  },
                  child: Text(l10n.commonSave),
                ),
              ],
            ),
          ],
        ),
      ),
    );
    if (saved != true || !context.mounted) return;
    try {
      await ref
          .read(siteManagementControllerProvider.notifier)
          .rename(detail.id, controller.text.trim());
      if (context.mounted) SiteToast.show(context, l10n.fenceSiteRenamed);
    } catch (error) {
      if (context.mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }

  Future<void> _toggleStatus(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final active = !detail.active;
    final ok = await _confirm(
      context,
      title: active ? l10n.fenceSiteEnableTitle : l10n.fenceSiteDisableTitle,
      body: active ? l10n.fenceSiteEnableBody : l10n.fenceSiteDisableBody,
      confirmLabel: active ? l10n.fenceSiteSettingEnable : l10n.fenceSiteSettingDisable,
      danger: !active,
    );
    if (ok != true || !context.mounted) return;
    try {
      await ref
          .read(siteManagementControllerProvider.notifier)
          .setActive(detail.id, active: active);
      if (context.mounted) {
        SiteToast.show(
          context,
          active ? l10n.fenceSiteEnabledToast : l10n.fenceSiteDisabledToast,
        );
      }
    } catch (error) {
      if (context.mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }

  Future<void> _deleteSite(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    if (detail.zones.isNotEmpty || detail.livestockCount > 0) {
      await _blocked(context, detail);
      return;
    }
    final ok = await _confirm(
      context,
      title: l10n.fenceSiteDeleteTitle,
      body: l10n.fenceSiteDeleteBody(detail.name),
      confirmLabel: l10n.commonDelete,
      danger: true,
    );
    if (ok != true || !context.mounted) return;
    await _runAndPop(context, ref, () async {
      await ref.read(siteManagementControllerProvider.notifier).delete(detail.id);
      if (context.mounted) SiteToast.show(context, l10n.fenceSiteDeleted);
    });
  }

  Future<void> _blocked(BuildContext context, SiteDetail detail) async {
    final l10n = AppLocalizations.of(context)!;
    await showModalBottomSheet<void>(
      context: context,
      builder: (sheetContext) => Padding(
        padding: const EdgeInsets.all(AppSpacing.lg),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              l10n.fenceSiteDeleteBlockedTitle,
              style: Theme.of(sheetContext).textTheme.titleMedium,
            ),
            const SizedBox(height: AppSpacing.sm),
            Text(
              l10n.fenceSiteDeleteBlockedBody(
                detail.name,
                '${detail.zones.length}',
                '${detail.livestockCount}',
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            Align(
              alignment: Alignment.centerRight,
              child: FilledButton(
                onPressed: () => Navigator.of(sheetContext).pop(),
                child: Text(l10n.commonGotIt),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _removeBoundary(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final boundary = detail.boundary;
    if (boundary == null) return;
    final hasZones = detail.zones.isNotEmpty;
    final ok = await _confirm(
      context,
      title: hasZones
          ? l10n.fenceBoundaryRemoveTitle
          : l10n.fenceBoundaryDeleteTitle,
      body: hasZones
          ? l10n.fenceBoundaryRemoveBody(detail.name, '${detail.zones.length}')
          : l10n.fenceBoundaryDeleteBody,
      confirmLabel:
          hasZones ? l10n.fenceBoundaryRemoveConfirm : l10n.commonDelete,
      danger: true,
    );
    if (ok != true || !context.mounted) return;
    try {
      await ref
          .read(siteManagementControllerProvider.notifier)
          .removeBoundary(detail.id, boundary.fenceId);
      if (context.mounted) {
        SiteToast.show(
          context,
          hasZones
              ? l10n.fenceBoundaryRemoved
              : l10n.fenceBoundaryDeleted,
        );
      }
    } catch (error) {
      if (context.mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }

  Future<void> _deleteZone(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
    SiteGeometry zone,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final ok = await _confirm(
      context,
      title: l10n.fenceZoneDeleteTitle,
      body: l10n.fenceZoneDeleteBody(zone.name),
      confirmLabel: l10n.commonDelete,
      danger: true,
    );
    if (ok != true || !context.mounted) return;
    try {
      await ref
          .read(siteManagementControllerProvider.notifier)
          .deleteZone(detail.id, zone.fenceId);
      if (context.mounted) {
        SiteToast.show(context, l10n.fenceZoneDeleted);
      }
    } catch (error) {
      if (context.mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }

  Future<void> _changeMode(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
    SiteGeometry zone,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final selected = await showModalBottomSheet<String>(
      context: context,
      builder: (sheetContext) => _ParticipationSheet(zone: zone),
    );
    if (selected == null || !context.mounted) return;
    final rank = {'ALERTS': 2, 'STATUS_ONLY': 1, 'OFF': 0};
    final downgrade = (rank[selected] ?? 0) < (rank[zone.mode] ?? 0);
    if (downgrade) {
      final ok = await _confirm(
        context,
        title: selected == 'OFF'
            ? l10n.fenceZoneModeDowngradeOffTitle
            : l10n.fenceZoneModeDowngradeStatusTitle,
        body: selected == 'OFF'
            ? l10n.fenceZoneModeDowngradeOff
            : l10n.fenceZoneModeDowngradeStatus,
        confirmLabel: l10n.fenceZoneModeSwitch,
        danger: selected == 'OFF',
      );
      if (ok != true || !context.mounted) return;
    }
    try {
      await ref
          .read(siteManagementControllerProvider.notifier)
          .changeZoneMode(detail.id, zone.fenceId, selected);
      if (context.mounted) {
        final label = switch (selected) {
          'ALERTS' => l10n.fenceZoneModeAlert,
          'STATUS_ONLY' => l10n.fenceZoneModeStatus,
          _ => l10n.fenceZoneModeOff,
        };
        SiteToast.show(context, l10n.fenceZoneModeSwitched(label));
      }
    } catch (error) {
      if (context.mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }

  /// Issue #131: batch-add livestock to this site via the multi-select
  /// sheet; the backend is all-or-nothing, so any failure surfaces the
  /// whole-batch reason (site inactive / over 200 / unauthorized).
  Future<void> _addLivestock(
    BuildContext context,
    WidgetRef ref,
    SiteDetail detail,
  ) async {
    final addedIds = await showModalBottomSheet<List<int>>(
      context: context,
      isScrollControlled: true,
      builder: (sheetContext) => _AddLivestockToSiteSheet(
        siteId: detail.id,
        siteName: detail.name,
      ),
    );
    if (addedIds == null || addedIds.isEmpty || !context.mounted) return;
    // Refresh the site detail (livestockCount) and the livestock list cache.
    ref.invalidate(siteManagementControllerProvider);
    ref.invalidate(livestockListControllerProvider);
    // The detail controller family is keep-alive: any livestock page the
    // farmer opened earlier would keep its stale siteName unless the
    // affected entries are dropped (issue #131 review P2-1).
    for (final id in addedIds) {
      ref.invalidate(livestockDetailControllerProvider('$id'));
    }
    SiteToast.show(
      context,
      AppLocalizations.of(context)!.livestockSiteAddSuccess(addedIds.length),
    );
  }

  Future<void> _runAndPop(
    BuildContext context,
    WidgetRef ref,
    Future<void> Function() action,
  ) async {
    try {
      await action();
      if (context.mounted) Navigator.of(context).pop();
    } catch (error) {
      if (context.mounted) {
        final l10n = AppLocalizations.of(context)!;
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }
}

Future<bool?> _confirm(
  BuildContext context, {
  required String title,
  required String body,
  required String confirmLabel,
  bool danger = false,
}) {
  final l10n = AppLocalizations.of(context)!;
  return showModalBottomSheet<bool>(
    context: context,
    builder: (sheetContext) => Padding(
      padding: const EdgeInsets.all(AppSpacing.lg),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: Theme.of(sheetContext).textTheme.titleMedium),
          const SizedBox(height: AppSpacing.sm),
          Text(body),
          const SizedBox(height: AppSpacing.md),
          Row(
            mainAxisAlignment: MainAxisAlignment.end,
            children: [
              TextButton(
                onPressed: () => Navigator.of(sheetContext).pop(false),
                child: Text(l10n.commonCancel),
              ),
              const SizedBox(width: AppSpacing.sm),
              FilledButton(
                style: danger
                    ? FilledButton.styleFrom(backgroundColor: AppColors.danger)
                    : null,
                onPressed: () => Navigator.of(sheetContext).pop(true),
                child: Text(confirmLabel),
              ),
            ],
          ),
        ],
      ),
    ),
  );
}

class _BoundaryCard extends StatelessWidget {
  const _BoundaryCard({
    required this.detail,
    required this.overlap,
    required this.onEdit,
    required this.onRemove,
  });

  final SiteDetail detail;
  final ({String site, double percent})? overlap;
  final VoidCallback? onEdit;
  final VoidCallback onRemove;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final boundary = detail.boundary;
    return _Card(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  l10n.fenceSiteBoundary,
                  style: Theme.of(context).textTheme.titleSmall?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                ),
              ),
              Text(
                l10n.fenceSiteBoundaryScopeNote,
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
          ),
          const SizedBox(height: 4),
          Text(
            boundary == null
                ? l10n.fenceBoundaryNoBoundaryStatus
                : l10n.fenceBoundaryStatus(
                    boundary.areaHectares.toStringAsFixed(1),
                  ),
            style: Theme.of(context).textTheme.bodySmall?.copyWith(
                  color: boundary == null ? AppColors.warningStrong : null,
                  fontWeight: FontWeight.w600,
                ),
          ),
          const SizedBox(height: AppSpacing.sm),
          _InfoRow(
            label: l10n.fenceBoundaryD,
            value: l10n.fenceBoundaryDValue,
          ),
          _InfoRow(
            label: l10n.fenceBoundaryZones,
            value: '${detail.zones.length}',
          ),
          _InfoRow(
            label: l10n.fenceSiteBoundaryParticipation,
            value: l10n.fenceSiteBoundaryParticipationValue,
          ),
          _InfoRow(
            label: l10n.fenceSiteBoundaryOverlap,
            value: overlap == null
                ? l10n.fenceSiteBoundaryOverlapNone
                : l10n.fenceSiteBoundaryOverlapValue(
                    overlap!.percent.toStringAsFixed(0),
                  ),
            warning: overlap != null,
          ),
          const SizedBox(height: AppSpacing.sm),
          Row(
            children: [
              Expanded(
                child: OutlinedButton(
                  key: const ValueKey('site-boundary-edit'),
                  onPressed: onEdit,
                  child: Text(
                    boundary == null
                        ? l10n.fenceBoundaryConfigTitle
                        : l10n.fenceBoundaryEditTitle,
                  ),
                ),
              ),
              if (boundary != null) ...[
                const SizedBox(width: AppSpacing.sm),
                Expanded(
                  child: TextButton(
                    key: const ValueKey('site-boundary-remove'),
                    onPressed: onRemove,
                    child: Text(
                      detail.zones.isEmpty
                          ? l10n.fenceBoundaryDelete
                          : l10n.fenceBoundaryRemove,
                      style: const TextStyle(color: AppColors.danger),
                    ),
                  ),
                ),
              ],
            ],
          ),
        ],
      ),
    );
  }
}

class _ZonesSection extends StatelessWidget {
  const _ZonesSection({
    required this.detail,
    required this.onAdd,
    required this.onEdit,
    required this.onBadge,
    required this.onDelete,
  });

  final SiteDetail detail;
  final VoidCallback? onAdd;
  final void Function(SiteGeometry zone)? onEdit;
  final void Function(SiteGeometry zone) onBadge;
  final void Function(SiteGeometry zone) onDelete;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return _Card(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  l10n.fenceBoundaryZones,
                  style: Theme.of(context).textTheme.titleSmall?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                ),
              ),
              Text(
                l10n.fenceSiteZoneSummary(
                  '${detail.zones.length}',
                  '${detail.participatingZoneCount}',
                ),
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
          ),
          const SizedBox(height: AppSpacing.sm),
          if (detail.zones.isEmpty)
            // GitLab #115: mounts the O8 copy fenceBoundaryNoZonesShort as
            // the empty-state headline; the pre-existing guidance line
            // (fenceSiteZoneEmpty) stays as the secondary explanation.
            Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  l10n.fenceBoundaryNoZonesShort,
                  key: const ValueKey('site-detail-zones-empty'),
                  style: Theme.of(context).textTheme.titleSmall?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                ),
                const SizedBox(height: 2),
                Text(
                  l10n.fenceSiteZoneEmpty,
                  style: Theme.of(context).textTheme.bodySmall,
                ),
              ],
            )
          else
            for (final zone in detail.zones)
              Padding(
                key: ValueKey('site-detail-zone-${zone.fenceId}'),
                padding: const EdgeInsets.symmetric(vertical: 4),
                child: Row(
                  children: [
                    const Icon(Icons.crop_din, size: 13, color: AppColors.primary),
                    const SizedBox(width: 6),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(zone.name),
                          Text(
                            '${l10n.alertFenceArea(zone.areaHectares.toStringAsFixed(1))} · ${_modeHint(l10n, zone.mode)}',
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                        ],
                      ),
                    ),
                    InkWell(
                      key: ValueKey('site-detail-zone-badge-${zone.fenceId}'),
                      onTap: () => onBadge(zone),
                      child: ZoneModeBadge(mode: zone.mode),
                    ),
                    IconButton(
                      key: ValueKey('site-detail-zone-edit-${zone.fenceId}'),
                      visualDensity: VisualDensity.compact,
                      icon: const Icon(Icons.edit_outlined, size: 16),
                      onPressed: onEdit == null ? null : () => onEdit!(zone),
                    ),
                    IconButton(
                      key: ValueKey('site-detail-zone-delete-${zone.fenceId}'),
                      visualDensity: VisualDensity.compact,
                      icon: const Icon(Icons.delete_outline, size: 16),
                      onPressed: () => onDelete(zone),
                    ),
                  ],
                ),
              ),
          const SizedBox(height: AppSpacing.sm),
          SizedBox(
            width: double.infinity,
            child: FilledButton.tonal(
              key: const ValueKey('site-detail-add-zone'),
              onPressed: onAdd,
              child: Text('＋ ${l10n.fenceZoneAddTitle}'),
            ),
          ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.fenceSiteParticipationNote,
            style: Theme.of(context).textTheme.bodySmall,
          ),
        ],
      ),
    );
  }

  String _modeHint(AppLocalizations l10n, String mode) => switch (mode) {
        'ALERTS' => l10n.fenceZoneModeHintAlert,
        'STATUS_ONLY' => l10n.fenceZoneModeHintStatus,
        _ => l10n.fenceZoneModeHintOff,
      };
}

class _DeviceQualityCard extends StatelessWidget {
  const _DeviceQualityCard({required this.items});

  final List<DeviceQuality> items;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return _Card(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            l10n.fenceSiteDeviceQuality,
            style: Theme.of(context).textTheme.titleSmall?.copyWith(
                  fontWeight: FontWeight.w700,
                ),
          ),
          const SizedBox(height: AppSpacing.sm),
          if (items.isEmpty)
            Text(
              l10n.fenceSiteDeviceQualityNone,
              style: Theme.of(context).textTheme.bodySmall,
            )
          else
            for (final item in items)
              Padding(
                key: ValueKey('site-device-quality-${item.deviceId}'),
                padding: const EdgeInsets.symmetric(vertical: 3),
                child: Row(
                  children: [
                    Expanded(
                      child: Text(
                        item.livestockCode.isEmpty
                            ? '#${item.deviceId}'
                            : item.livestockCode,
                        style: Theme.of(context).textTheme.bodyMedium,
                      ),
                    ),
                    Text(
                      item.eP95M == null
                          ? l10n.deviceQualityMissing
                          : l10n.deviceQualityMeters(
                              item.eP95M!.toStringAsFixed(0),
                            ),
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                    const SizedBox(width: AppSpacing.sm),
                    Text(
                      _confidenceLabel(l10n, item.confidence),
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                            color: item.lowConfidence
                                ? AppColors.warningStrong
                                : AppColors.successStrong,
                            fontWeight: FontWeight.w600,
                          ),
                    ),
                  ],
                ),
              ),
        ],
      ),
    );
  }

  String _confidenceLabel(AppLocalizations l10n, String confidence) {
    return switch (confidence) {
      'HIGH' => l10n.deviceQualityHigh,
      'MEDIUM' => l10n.deviceQualityMedium,
      'LOW' => l10n.deviceQualityLow,
      _ => l10n.deviceQualityUncalibrated,
    };
  }
}

class _SettingsCard extends StatelessWidget {
  const _SettingsCard({
    required this.detail,
    required this.summary,
    required this.onAdjacency,
    required this.onToggleStatus,
    required this.onDelete,
  });

  final SiteDetail detail;
  final SiteSummary? summary;
  final VoidCallback? onAdjacency;
  final VoidCallback onToggleStatus;
  final VoidCallback onDelete;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final blocked = detail.zones.isNotEmpty || detail.livestockCount > 0;
    return _Card(
      child: Column(
        children: [
          _SettingRow(
            key: const ValueKey('site-detail-adjacency'),
            title: l10n.fenceAdjacencyTitle,
            sub: summary?.hasAdjacency == true
                ? l10n.fenceSiteAdjacencySub
                : l10n.fenceSiteAdjacencySubNone,
            onTap: onAdjacency,
          ),
          const Divider(height: 18),
          _SettingRow(
            key: const ValueKey('site-detail-toggle-status'),
            title: detail.active
                ? l10n.fenceSiteSettingDisable
                : l10n.fenceSiteSettingEnable,
            sub: detail.active
                ? l10n.fenceSiteDisableSub
                : l10n.fenceSiteEnableSub,
            onTap: onToggleStatus,
          ),
          const Divider(height: 18),
          _SettingRow(
            key: const ValueKey('site-detail-delete'),
            title: l10n.fenceSiteSettingDelete,
            sub: blocked
                ? l10n.fenceSiteDeleteBlocked(
                    '${detail.zones.length}',
                    '${detail.livestockCount}',
                  )
                : l10n.fenceSiteDeleteAvailable,
            danger: true,
            onTap: onDelete,
          ),
        ],
      ),
    );
  }
}

class _SettingRow extends StatelessWidget {
  const _SettingRow({
    super.key,
    required this.title,
    required this.sub,
    required this.onTap,
    this.danger = false,
  });

  final String title;
  final String sub;
  final VoidCallback? onTap;
  final bool danger;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 4),
        child: Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    title,
                    style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                          color: danger ? AppColors.danger : null,
                          fontWeight: FontWeight.w600,
                        ),
                  ),
                  Text(sub, style: Theme.of(context).textTheme.bodySmall),
                ],
              ),
            ),
            const Icon(Icons.chevron_right, size: 18),
          ],
        ),
      ),
    );
  }
}

class _InfoRow extends StatelessWidget {
  const _InfoRow({
    required this.label,
    required this.value,
    this.warning = false,
  });

  final String label;
  final String value;
  final bool warning;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 1),
      child: Row(
        children: [
          Text(label, style: Theme.of(context).textTheme.bodySmall),
          const Spacer(),
          Text(
            value,
            style: Theme.of(context).textTheme.bodySmall?.copyWith(
                  color: warning ? AppColors.warningStrong : null,
                ),
          ),
        ],
      ),
    );
  }
}

class _Card extends StatelessWidget {
  const _Card({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
      ),
      child: child,
    );
  }
}

class _ParticipationSheet extends StatelessWidget {
  const _ParticipationSheet({required this.zone});

  final SiteGeometry zone;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final current = switch (zone.mode) {
      'ALERTS' => l10n.fenceZoneModeAlert,
      'STATUS_ONLY' => l10n.fenceZoneModeStatus,
      _ => l10n.fenceZoneModeOff,
    };
    return Padding(
      padding: const EdgeInsets.all(AppSpacing.lg),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            l10n.fenceZoneParticipationTitle,
            style: Theme.of(context).textTheme.titleMedium,
          ),
          const SizedBox(height: 4),
          Text(
            l10n.fenceZoneParticipationCurrent(zone.name, current),
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(height: AppSpacing.sm),
          for (final entry in [
            ('ALERTS', l10n.fenceZoneModeAlert, l10n.fenceZoneModeAlertDesc),
            ('STATUS_ONLY', l10n.fenceZoneModeStatus, l10n.fenceZoneModeStatusDesc),
            ('OFF', l10n.fenceZoneModeOff, l10n.fenceZoneModeOffDesc),
          ])
            ListTile(
              key: ValueKey('participation-option-${entry.$1}'),
              contentPadding: EdgeInsets.zero,
              title: Text(entry.$2),
              subtitle: Text(entry.$3),
              trailing: zone.mode == entry.$1
                  ? const Icon(Icons.check, color: AppColors.primary)
                  : null,
              onTap: () => Navigator.of(context).pop(entry.$1),
            ),
          const SizedBox(height: AppSpacing.sm),
          Align(
            alignment: Alignment.centerRight,
            child: TextButton(
              onPressed: () => Navigator.of(context).pop(),
              child: Text(l10n.commonCancel),
            ),
          ),
        ],
      ),
    );
  }
}

/// Issue #131: multi-select livestock picker (pagination + debounced search
/// skeleton mirrors _BindDeviceSheet). Each row shows the animal's current
/// home site; animals already in this site are filtered out. Pops with the
/// number of livestock to add; the caller performs the batch assign.
class _AddLivestockToSiteSheet extends ConsumerStatefulWidget {
  const _AddLivestockToSiteSheet({
    required this.siteId,
    required this.siteName,
  });

  final String siteId;
  final String siteName;

  @override
  ConsumerState<_AddLivestockToSiteSheet> createState() =>
      _AddLivestockToSiteSheetState();
}

class _AddLivestockToSiteSheetState
    extends ConsumerState<_AddLivestockToSiteSheet> {
  static const _pageSize = 20;

  final _searchCtrl = TextEditingController();
  final _scrollCtrl = ScrollController();
  Timer? _debounce;

  final List<LivestockSummary> _candidates = [];
  final Set<int> _selected = {};
  bool _loading = true;
  bool _loadingMore = false;
  bool _hasMore = true;
  int _page = 0;

  @override
  void initState() {
    super.initState();
    _scrollCtrl.addListener(_onScroll);
    _loadPage();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _scrollCtrl.dispose();
    _searchCtrl.dispose();
    super.dispose();
  }

  void _onScroll() {
    if (!_hasMore || _loadingMore || _loading) return;
    if (_scrollCtrl.position.pixels >=
        _scrollCtrl.position.maxScrollExtent - 200) {
      _loadPage();
    }
  }

  void _onSearchChanged(String value) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 350), () {
      if (mounted) _reload();
    });
  }

  Future<void> _reload() async {
    setState(() {
      _candidates.clear();
      _page = 0;
      _hasMore = true;
      _loading = true;
    });
    await _loadPage();
  }

  Future<void> _loadPage() async {
    if (_loadingMore) return;
    final isInitial = _page == 0;
    if (!isInitial) setState(() => _loadingMore = true);
    try {
      final keyword = _searchCtrl.text.trim();
      final data = await ref
          .read(livestockRepositoryProvider)
          .loadAll(
            page: _page + 1,
            pageSize: _pageSize,
            keyword: keyword.isNotEmpty ? keyword : null,
          );
      if (!mounted) return;
      setState(() {
        _page += 1;
        // Livestock already assigned to THIS site are not addable.
        _candidates.addAll(
          data.items.where((l) => l.siteId?.toString() != widget.siteId),
        );
        _hasMore = data.items.length >= _pageSize;
        _loading = false;
        _loadingMore = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _loadingMore = false;
      });
    }
  }

  Future<void> _submit() async {
    if (_selected.isEmpty) return;
    final ids = _selected.toList();
    try {
      await ref.read(livestockRepositoryProvider).assignSite(ids, int.parse(widget.siteId));
      // Hand the affected ids back so the caller can drop the keep-alive
      // detail-family caches for exactly those animals.
      if (mounted) Navigator.of(context).pop(ids);
    } catch (e) {
      // All-or-nothing backend: surface the whole-batch reason (site
      // inactive / over 200 / unauthorized, already localized by the server)
      // and keep the sheet open so the farmer can retry or adjust.
      if (!mounted) return;
      final l10n = AppLocalizations.of(context)!;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(userFacingErrorMessage(e, l10n))),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final keyword = _searchCtrl.text.trim();
    return SafeArea(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.lg),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Center(
              child: Container(
                width: 40,
                height: 4,
                decoration: BoxDecoration(
                  color: Colors.grey[300],
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            Text(
              l10n.livestockSitePickTitle,
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: AppSpacing.md),
            TextField(
              key: const Key('site-pick-livestock-search'),
              controller: _searchCtrl,
              decoration: InputDecoration(
                hintText: l10n.livestockSitePickSearchHint,
                prefixIcon: const Icon(Icons.search),
                isDense: true,
                border: const OutlineInputBorder(),
                suffixIcon: _searchCtrl.text.isEmpty
                    ? null
                    : IconButton(
                        icon: const Icon(Icons.clear),
                        onPressed: () {
                          _searchCtrl.clear();
                          _reload();
                        },
                      ),
              ),
              onChanged: _onSearchChanged,
            ),
            const SizedBox(height: AppSpacing.md),
            if (_loading)
              const Center(child: CircularProgressIndicator())
            else if (_candidates.isEmpty)
              Center(
                child: Padding(
                  padding: const EdgeInsets.symmetric(vertical: AppSpacing.lg),
                  child: Text(
                    key: const Key('site-pick-livestock-empty'),
                    keyword.isNotEmpty
                        ? l10n.livestockSitePickNoMatch
                        : l10n.livestockSitePickEmpty,
                  ),
                ),
              )
            else
              ConstrainedBox(
                constraints: BoxConstraints(
                  maxHeight: MediaQuery.of(context).size.height * 0.4,
                ),
                child: ListView.builder(
                  controller: _scrollCtrl,
                  shrinkWrap: true,
                  itemCount: _candidates.length + (_hasMore ? 1 : 0),
                  itemBuilder: (ctx, i) {
                    if (i >= _candidates.length) {
                      return const Padding(
                        padding: EdgeInsets.all(AppSpacing.md),
                        child: Center(
                          child: SizedBox(
                            width: 20,
                            height: 20,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          ),
                        ),
                      );
                    }
                    final l = _candidates[i];
                    final livestockInt = int.tryParse(l.id);
                    final checked = livestockInt != null &&
                        _selected.contains(livestockInt);
                    return CheckboxListTile(
                      key: Key('site-pick-livestock-${l.id}'),
                      controlAffinity: ListTileControlAffinity.leading,
                      value: checked,
                      onChanged: livestockInt == null
                          ? null
                          : (_) => setState(() {
                                if (checked) {
                                  _selected.remove(livestockInt);
                                } else {
                                  _selected.add(livestockInt);
                                }
                              }),
                      title: Text(l.livestockCode),
                      subtitle: Text(
                        l.siteName != null
                            ? l10n.livestockSitePickCurrentSite(l.siteName!)
                            : l10n.livestockSiteUnassignedValue,
                      ),
                    );
                  },
                ),
              ),
            const SizedBox(height: AppSpacing.md),
            FilledButton(
              key: const Key('site-pick-livestock-submit'),
              onPressed: _selected.isEmpty ? null : _submit,
              child: Text(l10n.livestockSiteAddSelected(_selected.length)),
            ),
          ],
        ),
      ),
    );
  }
}
