import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_cards.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// S2 围栏预警区域管理列表。
class SiteManagementListPage extends ConsumerWidget {
  const SiteManagementListPage({
    super.key,
    this.onCreate,
    this.onOpenSite,
    this.quotaText,
  });

  final VoidCallback? onCreate;
  final void Function(SiteSummary summary)? onOpenSite;
  final String? quotaText;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final async = ref.watch(siteManagementControllerProvider);

    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        title: Text(l10n.fenceSiteTitle),
        leading: IconButton(
          key: const ValueKey('site-management-back'),
          icon: const Icon(Icons.arrow_back),
          onPressed: () => Navigator.of(context).maybePop(),
        ),
        actions: [
          TextButton(
            key: const ValueKey('site-management-create'),
            onPressed: onCreate,
            child: Text(l10n.fenceSiteAdd),
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: () =>
            ref.read(siteManagementControllerProvider.notifier).refresh(),
        child: ListView(
          key: const ValueKey('site-management-list'),
          padding: const EdgeInsets.all(AppSpacing.lg),
          children: [
            _IntroCard(text: l10n.fenceSiteIntro),
            if (quotaText != null ||
                async.value?.quota?.limit != null) ...[
              const SizedBox(height: AppSpacing.sm),
              Text(
                quotaText ??
                    l10n.fenceSiteQuotaUsage(
                      '${async.value!.quota!.used}',
                      '${async.value!.quota!.limit}',
                    ),
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
            const SizedBox(height: AppSpacing.md),
            async.when(
              loading: () => const Padding(
                padding: EdgeInsets.symmetric(vertical: AppSpacing.xl),
                child: Center(child: CircularProgressIndicator()),
              ),
              error: (error, _) => _ErrorCard(
                message: userFacingErrorMessage(error, l10n),
                retryLabel: l10n.commonRetry,
                onRetry: () => ref
                    .read(siteManagementControllerProvider.notifier)
                    .refresh(),
              ),
              data: (data) {
                if (data.sites.isEmpty) {
                  return _EmptyCard(
                    title: l10n.fenceSiteEmptyTitle,
                    body: l10n.fenceSiteEmptyBody,
                  );
                }
                return Column(
                  children: [
                    for (final site in data.sites)
                      SiteSummaryCard(
                        summary: site,
                        onTap: onOpenSite == null
                            ? null
                            : () => onOpenSite!(site),
                      ),
                  ],
                );
              },
            ),
            const SizedBox(height: AppSpacing.md),
            Text(
              l10n.fenceSiteDeleteRule,
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
        ),
      ),
    );
  }
}

class _IntroCard extends StatelessWidget {
  const _IntroCard({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.primarySoft,
        borderRadius: AppRadius.mdAll,
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Icon(Icons.info_outline, size: 16, color: AppColors.primary),
          const SizedBox(width: 8),
          Expanded(
            child: Text(text, style: Theme.of(context).textTheme.bodySmall),
          ),
        ],
      ),
    );
  }
}

class _EmptyCard extends StatelessWidget {
  const _EmptyCard({required this.title, required this.body});

  final String title;
  final String body;

  @override
  Widget build(BuildContext context) {
    return Container(
      key: const ValueKey('site-management-empty'),
      padding: const EdgeInsets.symmetric(vertical: AppSpacing.xxl),
      child: Column(
        children: [
          const Icon(Icons.landscape_outlined, size: 42, color: AppColors.textSecondary),
          const SizedBox(height: AppSpacing.sm),
          Text(title, style: Theme.of(context).textTheme.titleSmall),
          const SizedBox(height: 4),
          Text(body, style: Theme.of(context).textTheme.bodySmall),
        ],
      ),
    );
  }
}

class _ErrorCard extends StatelessWidget {
  const _ErrorCard({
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
