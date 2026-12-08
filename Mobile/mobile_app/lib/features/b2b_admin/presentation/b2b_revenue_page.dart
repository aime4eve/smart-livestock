import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/utils/currency_formatter.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/widgets/async_fallback_views.dart';
import 'package:hkt_livestock_agentic/features/revenue/domain/revenue_repository.dart';
import 'package:hkt_livestock_agentic/features/revenue/presentation/b2b_revenue_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';

class B2bRevenuePage extends ConsumerStatefulWidget {
  const B2bRevenuePage({super.key});

  @override
  ConsumerState<B2bRevenuePage> createState() => _B2bRevenuePageState();
}

class _B2bRevenuePageState extends ConsumerState<B2bRevenuePage> {
  _FilterOption _selectedFilter = _FilterOption.all;

  @override
  Widget build(BuildContext context) {
    final asyncData = ref.watch(b2bRevenueControllerProvider);

    return asyncData.when(
      data: (data) => data.isEmpty
          ? const _EmptyView(key: Key('b2b-revenue-empty'))
          : _buildContent(context, data),
      loading: () => const Center(
          key: Key('b2b-revenue-loading'),
          child: CircularProgressIndicator(),
        ),
      error: (e, _) => B2bErrorView(
          key: const Key('b2b-revenue-error'),
          message: userFacingErrorMessage(e, L10n.instance),
        ),
    );
  }

  Widget _buildContent(BuildContext context, RevenueListViewData data) {
    final l10n = AppLocalizations.of(context)!;
    final theme = Theme.of(context);
    final filteredPeriods = _applyFilter(data.periods);

    final totalPartnerShare = data.periods.fold<double>(
      0,
      (sum, p) => sum + p.partnerShare,
    );
    final pendingCount = data.periods.where((p) => p.isPending).length;
    final confirmedCount = data.periods.where((p) => p.isSettled).length;

    return SingleChildScrollView(
      key: const Key('page-b2b-revenue'),
      padding: const EdgeInsets.all(AppSpacing.lg),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(l10n.b2bRevenueTitle, style: theme.textTheme.headlineMedium?.copyWith(
            fontWeight: FontWeight.bold,
          )),
          const SizedBox(height: AppSpacing.lg),
          Row(
            children: [
              Expanded(
                child: _MetricCard(
                  key: const Key('b2b-revenue-metric-total'),
                  label: '累计分润',
                  value: formatCurrency(totalPartnerShare),
                  backgroundColor: const Color(0xFFE8F5E9),
                  valueColor: const Color(0xFF2E7D32),
                ),
              ),
              const SizedBox(width: AppSpacing.sm),
              Expanded(
                child: _MetricCard(
                  key: const Key('b2b-revenue-metric-pending'),
                  label: '待确认数',
                  value: '$pendingCount',
                  backgroundColor: const Color(0xFFFFF3E0),
                  valueColor: const Color(0xFFE65100),
                ),
              ),
              const SizedBox(width: AppSpacing.sm),
              Expanded(
                child: _MetricCard(
                  key: const Key('b2b-revenue-metric-confirmed'),
                  label: '已结算数',
                  value: '$confirmedCount',
                  backgroundColor: const Color(0xFFE3F2FD),
                  valueColor: const Color(0xFF1565C0),
                ),
              ),
            ],
          ),
          const SizedBox(height: AppSpacing.lg),
          Row(
            children: _FilterOption.values.map((option) {
              final isSelected = option == _selectedFilter;
              return Padding(
                padding: const EdgeInsets.only(right: AppSpacing.sm),
                child: ChoiceChip(
                  key: Key('b2b-revenue-filter-${option.name}'),
                  label: Text(option.label),
                  selected: isSelected,
                  onSelected: (_) {
                    setState(() => _selectedFilter = option);
                  },
                ),
              );
            }).toList(),
          ),
          const SizedBox(height: AppSpacing.lg),
          if (filteredPeriods.isEmpty)
            const _EmptyView(key: Key('b2b-revenue-filter-empty'))
          else
            ...filteredPeriods.map((period) => _PeriodCard(
                  key: Key('b2b-period-${period.id}'),
                  period: period,
                  onTap: () => context.go('/b2b/admin/revenue/${period.id}'),
                )),
        ],
      ),
    );
  }

  List<RevenuePeriod> _applyFilter(List<RevenuePeriod> periods) {
    return switch (_selectedFilter) {
      _FilterOption.all => periods,
      _FilterOption.pending =>
        periods.where((p) => p.isPending || p.isPlatformConfirmed).toList(),
      _FilterOption.confirmed =>
        periods.where((p) => p.isSettled || p.isPartnerConfirmed).toList(),
    };
  }
}

class _MetricCard extends StatelessWidget {
  const _MetricCard({
    super.key,
    required this.label,
    required this.value,
    required this.backgroundColor,
    required this.valueColor,
  });

  final String label;
  final String value;
  final Color backgroundColor;
  final Color valueColor;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: backgroundColor,
        borderRadius: BorderRadius.circular(12),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label, style: TextStyle(
            fontSize: 12,
            color: valueColor.withValues(alpha: 0.8),
          )),
          const SizedBox(height: AppSpacing.xs),
          Text(value, style: TextStyle(
            fontSize: 18,
            fontWeight: FontWeight.bold,
            color: valueColor,
          )),
        ],
      ),
    );
  }
}

class _PeriodCard extends StatelessWidget {
  const _PeriodCard({
    super.key,
    required this.period,
    required this.onTap,
  });

  final RevenuePeriod period;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final tagStyle = _periodTagStyle(period);

    return Padding(
      padding: const EdgeInsets.only(bottom: AppSpacing.sm),
      child: Material(
        color: Colors.white,
        borderRadius: BorderRadius.circular(12),
        elevation: 1,
        child: InkWell(
          borderRadius: BorderRadius.circular(12),
          onTap: onTap,
          child: Container(
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(12),
            ),
            // Left accent bar via stretched container: a non-uniform Border
            // is not allowed with borderRadius (paint-time assertion).
            child: ClipRRect(
              borderRadius: BorderRadius.circular(12),
              child: IntrinsicHeight(
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Container(width: 4, color: tagStyle.borderColor),
                    Expanded(
                      child: Padding(
                        padding: const EdgeInsets.all(AppSpacing.md),
                        child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      formatCurrency(period.partnerShare),
                      style: theme.textTheme.titleLarge?.copyWith(
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                    _StatusTag(style: tagStyle),
                  ],
                ),
                const SizedBox(height: AppSpacing.xs),
                Text(
                  period.periodLabel,
                  style: theme.textTheme.bodyMedium?.copyWith(
                    color: theme.hintColor,
                  ),
                ),
                const SizedBox(height: AppSpacing.sm),
                Text(
                  '点击查看明细',
                  style: theme.textTheme.bodySmall?.copyWith(
                    color: theme.disabledColor,
                  ),
                ),
              ],
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _StatusTagStyle {
  const _StatusTagStyle({
    required this.label,
    required this.icon,
    required this.bgColor,
    required this.textColor,
    this.borderColor = const Color(0xFFE65100),
  });

  final String label;
  final IconData icon;
  final Color bgColor;
  final Color textColor;
  final Color borderColor;
}

_StatusTagStyle _periodTagStyle(RevenuePeriod period) {
  if (period.isSettled) {
    return const _StatusTagStyle(
      label: '已结算',
      icon: Icons.check_circle_outline,
      bgColor: Color(0xFFE8F5E9),
      textColor: Color(0xFF2E7D32),
      borderColor: Color(0xFF2E7D32),
    );
  }
  if (period.isPartnerConfirmed) {
    return const _StatusTagStyle(
      label: '双方确认',
      icon: Icons.check_circle_outline,
      bgColor: Color(0xFFE3F2FD),
      textColor: Color(0xFF1565C0),
      borderColor: Color(0xFF1565C0),
    );
  }
  if (period.isPlatformConfirmed) {
    return const _StatusTagStyle(
      label: '平台已确认',
      icon: Icons.check_circle_outline,
      bgColor: Color(0xFFE3F2FD),
      textColor: Color(0xFF1565C0),
      borderColor: Color(0xFF1565C0),
    );
  }
  return const _StatusTagStyle(
    label: '待确认',
    icon: Icons.pending_outlined,
    bgColor: Color(0xFFFFF3E0),
    textColor: Color(0xFFE65100),
    borderColor: Color(0xFFE65100),
  );
}

class _StatusTag extends StatelessWidget {
  const _StatusTag({required this.style});

  final _StatusTagStyle style;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.sm,
        vertical: AppSpacing.xs,
      ),
      decoration: BoxDecoration(
        color: style.bgColor,
        borderRadius: BorderRadius.circular(6),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(style.icon, size: 14, color: style.textColor),
          const SizedBox(width: 4),
          Text(
            style.label,
            style: TextStyle(
              fontSize: 12,
              fontWeight: FontWeight.w500,
              color: style.textColor,
            ),
          ),
        ],
      ),
    );
  }
}

class _EmptyView extends StatelessWidget {
  const _EmptyView({super.key});

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final theme = Theme.of(context);
    return Center(
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: AppSpacing.xxl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(Icons.inbox_outlined, size: 48, color: theme.disabledColor),
            const SizedBox(height: AppSpacing.md),
            Text(l10n.b2bRevenueNoData,
                style: theme.textTheme.bodyMedium, textAlign: TextAlign.center),
          ],
        ),
      ),
    );
  }
}

enum _FilterOption {
  all('全部'),
  pending('待确认'),
  confirmed('已确认');

  const _FilterOption(this.label);
  final String label;
}
