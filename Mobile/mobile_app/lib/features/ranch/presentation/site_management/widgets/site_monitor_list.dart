import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_cards.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// S1 围栏 Tab 的只读预警区域分组列表。
class SiteMonitorList extends ConsumerWidget {
  const SiteMonitorList({
    super.key,
    this.canManage = false,
    this.onManage,
    this.unassignedFences = 0,
    this.unassignedLivestock = 0,
    this.activeAlertsByFence = const {},
    this.selectedFenceId,
    this.onZoneSelected,
  });

  final bool canManage;
  final VoidCallback? onManage;
  final int unassignedFences;
  final int unassignedLivestock;

  /// GitLab #34: active fence alerts per fence id; a zone row with a
  /// non-zero count shows a tappable badge into the fence-filtered
  /// alert center.
  final Map<String, int> activeAlertsByFence;

  /// GitLab #59: zone rows are the "select a fence below" entry; the
  /// selected row drives the map camera and tapping it again clears.
  final String? selectedFenceId;
  final void Function(String fenceId)? onZoneSelected;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final async = ref.watch(siteManagementControllerProvider);

    return Column(
      key: const ValueKey('site-monitor-list'),
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Container(width: 3, height: 14, color: AppColors.primary),
            const SizedBox(width: 7),
            Text(
              l10n.fenceSiteTitle,
              style: Theme.of(context).textTheme.titleSmall?.copyWith(
                    fontWeight: FontWeight.w700,
                  ),
            ),
            const SizedBox(width: 7),
            _ReadOnlyTag(label: l10n.fenceSiteReadOnly),
            const Spacer(),
            if (canManage)
              OutlinedButton(
                key: const ValueKey('site-manage-button'),
                onPressed: onManage,
                style: OutlinedButton.styleFrom(
                  visualDensity: VisualDensity.compact,
                  padding: const EdgeInsets.symmetric(horizontal: 10),
                  side: const BorderSide(color: AppColors.primary),
                  shape: const RoundedRectangleBorder(
                    borderRadius: AppRadius.pillAll,
                  ),
                ),
                child: Text(l10n.fenceSiteManage),
              ),
          ],
        ),
        const SizedBox(height: AppSpacing.sm),
        async.when(
          loading: () => const Padding(
            padding: EdgeInsets.symmetric(vertical: AppSpacing.lg),
            child: Center(child: CircularProgressIndicator()),
          ),
          error: (error, _) => error is ForbiddenException
              ? _EmptyLine(text: l10n.fenceSiteEmptyForbidden)
              : _ErrorLine(
                  message: userFacingErrorMessage(error, l10n),
                  retryLabel: l10n.commonRetry,
                  onRetry: () => ref
                      .read(siteManagementControllerProvider.notifier)
                      .refresh(),
                ),
          data: (data) {
            if (data.sites.isEmpty) {
              return _EmptyLine(
                text: canManage
                    ? l10n.fenceSiteEmptyMonitor
                    : l10n.fenceSiteEmptyForbidden,
              );
            }
            return Column(
              children: [
                for (final site in data.sites)
                  SiteGroupCard(
                    summary: site,
                    detail: data.detailOf(site.id),
                    activeAlertsByFence: activeAlertsByFence,
                    selectedFenceId: selectedFenceId,
                    onZoneSelected: onZoneSelected,
                  ),
                const SizedBox(height: 2),
                Align(
                  alignment: Alignment.centerLeft,
                  child: Text(
                    l10n.fenceSiteUnassigned(
                      '$unassignedFences',
                      '$unassignedLivestock',
                    ),
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                ),
              ],
            );
          },
        ),
      ],
    );
  }
}

class _ReadOnlyTag extends StatelessWidget {
  const _ReadOnlyTag({required this.label});

  final String label;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
      decoration: BoxDecoration(
        color: AppColors.surfaceMuted,
        borderRadius: AppRadius.smAll,
      ),
      child: Text(label, style: Theme.of(context).textTheme.labelSmall),
    );
  }
}

class _EmptyLine extends StatelessWidget {
  const _EmptyLine({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      key: const ValueKey('site-monitor-empty'),
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
      ),
      child: Text(text, style: Theme.of(context).textTheme.bodySmall),
    );
  }
}

class _ErrorLine extends StatelessWidget {
  const _ErrorLine({
    required this.message,
    required this.retryLabel,
    required this.onRetry,
  });

  final String message;
  final String retryLabel;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.dangerSoft,
        borderRadius: AppRadius.mdAll,
      ),
      child: Row(
        children: [
          Expanded(child: Text(message)),
          TextButton(onPressed: onRetry, child: Text(retryLabel)),
        ],
      ),
    );
  }
}
