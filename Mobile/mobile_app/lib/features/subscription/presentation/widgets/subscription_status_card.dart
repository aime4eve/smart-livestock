import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/utils/currency_formatter.dart';
import 'package:hkt_livestock_agentic/core/models/subscription_tier.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/subscription_controller.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/widgets/usage_progress_bar.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';

class SubscriptionStatusCard extends ConsumerWidget {
  const SubscriptionStatusCard({super.key});

  String _statusLabel(String status, AppLocalizations l10n) {
    switch (status) {
      case 'trial':
        return l10n.subscriptionStatusTrial;
      case 'active':
        return l10n.subscriptionStatusActive;
      case 'cancelled':
        return l10n.subscriptionStatusCancelled;
      case 'expired':
        return l10n.subscriptionStatusExpired;
      case 'free':
        return l10n.subscriptionStatusFree;
      case 'suspended':
        return l10n.subscriptionStatusSuspended;
      case 'renewal_failed':
        return l10n.subscriptionStatusRenewalFailed;
      default:
        return status;
    }
  }

  Color _statusColor(String status) {
    switch (status) {
      case 'trial':
        return AppColors.info;
      case 'active':
        return AppColors.success;
      case 'cancelled':
        return AppColors.textSecondary;
      case 'expired':
        return AppColors.danger;
      case 'free':
        return AppColors.success;
      case 'suspended':
        return AppColors.warning;
      case 'renewal_failed':
        return AppColors.dangerStrong;
      default:
        return AppColors.textSecondary;
    }
  }

  String _tierName(SubscriptionTier tier) => localizedTierName(tier);

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final asyncStatus = ref.watch(subscriptionControllerProvider);

    return asyncStatus.when(
      data: (status) => _buildCard(context, ref, status),
      loading: () => const Card(
        key: Key('subscription-status-card'),
        child: Padding(
          padding: EdgeInsets.all(AppSpacing.lg),
          child: Center(child: CircularProgressIndicator()),
        ),
      ),
      error: (e, _) => Card(
        key: const Key('subscription-status-card'),
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.lg),
          child: Text(userFacingErrorMessage(e, l10n)),
        ),
      ),
    );
  }

  Widget _buildCard(BuildContext context, WidgetRef ref, SubscriptionStatus status) {
    final l10n = AppLocalizations.of(context)!;
    final hasTrialEnd = status.trialEndsAt != null;
    final hasPeriodEnd = status.currentPeriodEnd != null;
    final isActive = status.status == 'active' || status.status == 'trial';
    final theme = Theme.of(context);

    return Card(
      key: const Key('subscription-status-card'),
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(AppSpacing.md),
        side: const BorderSide(color: AppColors.border),
      ),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.lg),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  _tierName(status.tier),
                  style: theme.textTheme.titleMedium,
                ),
                Container(
                  key: const Key('status-badge'),
                  padding: const EdgeInsets.symmetric(
                    horizontal: AppSpacing.sm,
                    vertical: 4,
                  ),
                  decoration: BoxDecoration(
                    color: _statusColor(status.status).withValues(alpha: 0.12),
                    borderRadius: BorderRadius.circular(AppSpacing.xs),
                  ),
                  child: Text(
                    _statusLabel(status.status, l10n),
                    style: TextStyle(
                      color: _statusColor(status.status),
                      fontWeight: FontWeight.w600,
                      fontSize: 12,
                    ),
                  ),
                ),
              ],
            ),
            const SizedBox(height: AppSpacing.md),

            if (hasTrialEnd && status.status == 'trial') ...[
              Row(
                children: [
                  const Icon(Icons.access_time, size: 16, color: AppColors.info),
                  const SizedBox(width: AppSpacing.xs),
                  Text(
                    l10n.subTrialEndsAt(_formatDate(status.trialEndsAt!), '${_daysRemaining(status.trialEndsAt!)}'),
                    style: theme.textTheme.bodySmall?.copyWith(
                      color: AppColors.info,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: AppSpacing.sm),
            ],
            if (hasPeriodEnd && status.status == 'active') ...[
              Row(
                children: [
                  const Icon(Icons.calendar_today, size: 16, color: AppColors.success),
                  const SizedBox(width: AppSpacing.xs),
                  Text(
                    l10n.subValidUntil(_formatDate(status.currentPeriodEnd!)),
                    style: theme.textTheme.bodySmall,
                  ),
                ],
              ),
              const SizedBox(height: AppSpacing.sm),
            ],
            if (status.status == 'cancelled') ...[
              Row(
                children: [
                  const Icon(Icons.cancel_outlined, size: 16, color: AppColors.textSecondary),
                  const SizedBox(width: AppSpacing.xs),
                  Text(
                    hasPeriodEnd
                        ? l10n.subExpiresOn(_formatDate(status.currentPeriodEnd!))
                        : l10n.subSubscriptionCancelled,
                    style: theme.textTheme.bodySmall?.copyWith(
                      color: AppColors.textSecondary,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: AppSpacing.sm),
            ],

            UsageProgressBar(
              current: status.livestockCount,
              limit: status.livestockCap ?? -1,
              label: l10n.subLivestockCountLabel,
            ),
            const SizedBox(height: AppSpacing.md),

            if (status.monthlyFeeUsdCents != null) ...[
              const Divider(),
              const SizedBox(height: AppSpacing.sm),
              _priceRow(
                context,
                l10n.subUnitPriceLabel,
                status.unitPriceUsdCents == null || status.unitPriceUsdCents == 0
                    ? l10n.subFreeTier
                    : l10n.subPerHeadMonth(formatUsdCents(status.unitPriceUsdCents!)),
              ),
              const SizedBox(height: AppSpacing.xs),
              const Divider(),
              const SizedBox(height: AppSpacing.xs),
              _priceRow(
                context,
                l10n.subTotal,
                status.unitPriceUsdCents == 0
                    ? l10n.subFreeTier
                    : formatUsdCents(status.monthlyFeeUsdCents!),
                bold: true,
              ),
              const SizedBox(height: AppSpacing.lg),
            ],

            Row(
              children: [
                if (status.tier != SubscriptionTier.enterprise)
                  // Weighted 3:2 flex. Equal 1:1 flex already wraps the longer
                  // "Upgrade Plan" label on a 390lp device whose web font
                  // metrics run wider than the bundled Roboto (dev screenshot:
                  // 85.1lp intrinsic width vs ~97lp of label room at 1:1).
                  // Giving the upgrade button the larger share keeps the label
                  // on one line in both locales without touching button
                  // styling.
                  Expanded(
                    flex: 3,
                    child: OutlinedButton.icon(
                      key: const Key('upgrade-plan-button'),
                      onPressed: () {
                        _navigateToPlans(context);
                      },
                      icon: const Icon(Icons.upgrade, size: 18),
                      label: Text(l10n.subscriptionUpgradeTier),
                    ),
                  ),
                if (status.tier != SubscriptionTier.enterprise)
                  const SizedBox(width: AppSpacing.sm),
                if (isActive)
                  Expanded(
                    flex: 2,
                    child: OutlinedButton.icon(
                      key: const Key('renew-button'),
                      onPressed: () {
                        ref
                            .read(subscriptionControllerProvider.notifier)
                            .checkout(
                              tier: status.tier.name,
                              livestockCount: status.livestockCount,
                            );
                      },
                      icon: const Icon(Icons.refresh, size: 18),
                      label: Text(l10n.subscriptionRenew),
                    ),
                  ),
              ],
            ),
            if (isActive && status.status != 'trial') ...[
              const SizedBox(height: AppSpacing.sm),
              TextButton.icon(
                key: const Key('cancel-subscription-button'),
                onPressed: () => _confirmCancel(context, ref),
                icon: const Icon(
                  Icons.cancel_outlined,
                  size: 18,
                  color: AppColors.danger,
                ),
                label: Text(
                  l10n.subCancelSubscription,
                  style: const TextStyle(color: AppColors.danger),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }

  Widget _priceRow(
    BuildContext context,
    String label,
    String value, {
    bool bold = false,
  }) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        Text(
          label,
          style: Theme.of(context).textTheme.bodySmall,
        ),
        Text(
          value,
          style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                fontWeight: bold ? FontWeight.w700 : FontWeight.w400,
              ),
        ),
      ],
    );
  }

  String _formatDate(DateTime dt) {
    return '${dt.year}-${dt.month.toString().padLeft(2, '0')}-${dt.day.toString().padLeft(2, '0')}';
  }

  int _daysRemaining(DateTime end) {
    return end.difference(DateTime.now()).inDays.clamp(0, 999);
  }

  void _navigateToPlans(BuildContext context) {
    context.push(AppRoute.subscriptionPlan.path);
  }

  void _confirmCancel(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(l10n.subscriptionConfirmCancel),
        content: Text(l10n.subscriptionCancelWarning),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: Text(l10n.subscriptionKeepSubscription),
          ),
          TextButton(
            onPressed: () {
              ref.read(subscriptionControllerProvider.notifier).cancel();
              Navigator.of(ctx).pop();
              ScaffoldMessenger.of(context).showSnackBar(
                SnackBar(content: Text(l10n.subscriptionCancelled)),
              );
            },
            style: TextButton.styleFrom(foregroundColor: AppColors.danger),
            child: Text(l10n.subscriptionConfirmCancel),
          ),
        ],
      ),
    );
  }
}
