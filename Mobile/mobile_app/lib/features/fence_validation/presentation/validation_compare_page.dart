// Screen 7 of the fence-validation pilot
// (docs/prototypes/fence-validation-pilot-prototype.html): dual session pick
// cards, conclusion transition, and the eight-row metric delta table.
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_format.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/bottom_dock.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class ValidationComparePage extends ConsumerWidget {
  const ValidationComparePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final asyncState = ref.watch(fenceValidationCompareControllerProvider);

    return Scaffold(
      key: const Key('page-fence-validation-compare'),
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        backgroundColor: AppColors.surfaceAlt,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        leading: IconButton(
          key: const Key('fence-validation-compare-close'),
          icon: const Icon(Icons.close, size: 20),
          color: AppColors.textPrimary,
          onPressed: () => context.pop(),
        ),
        title: Text(
          l10n.fenceValidationCompareTitle,
          style: const TextStyle(
            fontSize: 15,
            fontWeight: FontWeight.w800,
            color: AppColors.textPrimary,
          ),
        ),
      ),
      body: asyncState.when(
        loading: () => const Center(
          key: Key('fence-validation-compare-loading'),
          child: CircularProgressIndicator(),
        ),
        error: (error, _) => Center(
          key: const Key('fence-validation-compare-error'),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                l10n.fenceValidationDetailLoadFailed,
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w600,
                  color: AppColors.textSecondary,
                ),
              ),
              const SizedBox(height: AppSpacing.md),
              OutlinedButton(
                onPressed: () => ref
                    .read(fenceValidationCompareControllerProvider.notifier)
                    .refreshComparison(),
                child: Text(l10n.fenceValidationRetry),
              ),
            ],
          ),
        ),
        data: (state) {
          if (!state.canCompare) {
            return _CompareEmpty(
              title: l10n.fenceValidationCompareEmpty,
              hint: l10n.fenceValidationCompareEmptyHint,
            );
          }
          final result = state.result;
          final a = state.sessionA;
          final b = state.sessionB;
          return Column(
            children: [
              Expanded(
                child: ListView(
                  key: const Key('fence-validation-compare-scroll'),
                  padding: const EdgeInsets.fromLTRB(
                    AppSpacing.lg,
                    AppSpacing.md,
                    AppSpacing.lg,
                    AppSpacing.lg,
                  ),
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: _PickCard(
                            key: const Key('compare-pick-a'),
                            slot: l10n.fenceValidationCompareA,
                            session: a,
                            borderColor: AppColors.info,
                            onTap: () => _pickSession(
                              context,
                              ref,
                              l10n,
                              state,
                              isA: true,
                            ),
                          ),
                        ),
                        const SizedBox(width: AppSpacing.sm),
                        Expanded(
                          child: _PickCard(
                            key: const Key('compare-pick-b'),
                            slot: l10n.fenceValidationCompareB,
                            session: b,
                            borderColor: AppColors.primary,
                            onTap: () => _pickSession(
                              context,
                              ref,
                              l10n,
                              state,
                              isA: false,
                            ),
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: AppSpacing.md),
                    if (result != null) ...[
                      _ConclusionFlow(result: result),
                      if (result.crossSite || result.containsForced) ...[
                        const SizedBox(height: AppSpacing.sm),
                        _CompareNote(
                          text: [
                            if (result.crossSite)
                              l10n.fenceValidationCompareCrossSite,
                            if (result.containsForced)
                              l10n.fenceValidationCompareContainsForced,
                          ].join(' · '),
                        ),
                      ],
                      const SizedBox(height: AppSpacing.lg),
                      Text(
                        l10n.fenceValidationCompareTableTitle,
                        style: const TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w800,
                          color: AppColors.textPrimary,
                        ),
                      ),
                      const SizedBox(height: AppSpacing.sm),
                      _CompareTable(result: result),
                    ],
                  ],
                ),
              ),
              BottomDock(
                child: Row(
                  children: [
                    Expanded(
                      child: OutlinedButton(
                        key: const Key('compare-current-only'),
                        onPressed: b == null
                            ? null
                            : () => context.push('/fence-validation/${b.id}'),
                        style: OutlinedButton.styleFrom(
                          foregroundColor: AppColors.primary,
                          side: const BorderSide(color: AppColors.border),
                          minimumSize: const Size.fromHeight(44),
                          shape: const RoundedRectangleBorder(
                            borderRadius: AppRadius.mdAll,
                          ),
                          textStyle: const TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                        child: Text(l10n.fenceValidationCompareCurrent),
                      ),
                    ),
                    const SizedBox(width: AppSpacing.sm),
                    Expanded(
                      child: FilledButton(
                        key: const Key('compare-export'),
                        onPressed: result == null
                            ? null
                            : () => _copyComparison(
                                context,
                                l10n,
                                result,
                                a,
                                b,
                              ),
                        style: FilledButton.styleFrom(
                          backgroundColor: AppColors.primary,
                          foregroundColor: Colors.white,
                          minimumSize: const Size.fromHeight(44),
                          shape: const RoundedRectangleBorder(
                            borderRadius: AppRadius.mdAll,
                          ),
                          textStyle: const TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                        child: Text(l10n.fenceValidationCompareExport),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          );
        },
      ),
    );
  }

  Future<void> _pickSession(
    BuildContext context,
    WidgetRef ref,
    AppLocalizations l10n,
    FenceValidationCompareState state, {
    required bool isA,
  }) async {
    final selected = await showModalBottomSheet<int>(
      context: context,
      isScrollControlled: true,
      backgroundColor: AppColors.surfaceAlt,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
      ),
      builder: (sheetContext) => SafeArea(
        child: DraggableScrollableSheet(
          expand: false,
          initialChildSize: 0.6,
          maxChildSize: 0.9,
          builder: (context, controller) => Column(
            children: [
              Padding(
                padding: const EdgeInsets.all(AppSpacing.lg),
                child: Row(
                  children: [
                    Expanded(
                      child: Text(
                        l10n.fenceValidationPickSession,
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w800,
                          color: AppColors.textPrimary,
                        ),
                      ),
                    ),
                    IconButton(
                      onPressed: () => Navigator.of(sheetContext).pop(),
                      icon: const Icon(Icons.close, size: 18),
                    ),
                  ],
                ),
              ),
              Expanded(
                child: ListView.separated(
                  controller: controller,
                  itemCount: state.sessions.length,
                  separatorBuilder: (_, __) => const Divider(
                    height: 1,
                    color: AppColors.border,
                  ),
                  itemBuilder: (context, index) {
                    final session = state.sessions[index];
                    final disabled = !isA
                        ? session.id == state.sessionA?.id
                        : session.id == state.sessionB?.id;
                    return ListTile(
                      key: Key('compare-pick-session-${session.id}-${isA ? 'a' : 'b'}'),
                      enabled: !disabled,
                      title: Text(
                        session.siteFenceName,
                        style: const TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w700,
                          color: AppColors.textPrimary,
                        ),
                      ),
                      subtitle: Text(
                        formatDateRange(
                          session.displayStart,
                          session.displayEnd,
                        ),
                        style: const TextStyle(
                          fontSize: 10,
                          color: AppColors.textSecondary,
                        ),
                      ),
                      trailing: Text(
                        validationConclusionLabel(l10n, session.conclusion),
                        style: TextStyle(
                          fontSize: 10,
                          fontWeight: FontWeight.w700,
                          color: validationConclusionColor(
                            session.conclusion,
                          ),
                        ),
                      ),
                      onTap: disabled
                          ? null
                          : () => Navigator.of(sheetContext).pop(session.id),
                    );
                  },
                ),
              ),
            ],
          ),
        ),
      ),
    );
    if (selected == null || !context.mounted) return;
    final notifier = ref.read(
      fenceValidationCompareControllerProvider.notifier,
    );
    final error = isA
        ? await notifier.selectA(selected)
        : await notifier.selectB(selected);
    if (error == null || !context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(l10n.fenceValidationActionFailed(error))),
    );
  }

  Future<void> _copyComparison(
    BuildContext context,
    AppLocalizations l10n,
    ValidationCompareResult result,
    ValidationSession? a,
    ValidationSession? b,
  ) async {
    final buffer = StringBuffer()
      ..writeln(l10n.fenceValidationCompareTitle)
      ..writeln(
        'A ${a?.siteFenceName ?? '—'} ${validationConclusionLabel(l10n, result.conclusionA)}',
      )
      ..writeln(
        'B ${b?.siteFenceName ?? '—'} ${validationConclusionLabel(l10n, result.conclusionB)}',
      );
    for (final metric in result.metrics) {
      buffer.writeln(
        '${validationMetricLabel(l10n, metric.key)}: '
        '${formatMetricValue(l10n, metric.key, metric.a)} → '
        '${formatMetricValue(l10n, metric.key, metric.b)} '
        '(${formatDelta(l10n, metric.key, metric.delta)})',
      );
    }
    await Clipboard.setData(ClipboardData(text: buffer.toString()));
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(l10n.fenceValidationCompareExportDone)),
    );
  }
}

class _PickCard extends StatelessWidget {
  const _PickCard({
    super.key,
    required this.slot,
    required this.session,
    required this.borderColor,
    required this.onTap,
  });

  final String slot;
  final ValidationSession? session;
  final Color borderColor;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return InkWell(
      onTap: onTap,
      borderRadius: AppRadius.mdAll,
      child: Container(
        padding: const EdgeInsets.all(10),
        decoration: BoxDecoration(
          color: AppColors.surfaceAlt,
          borderRadius: AppRadius.mdAll,
          border: Border.all(color: borderColor, width: 1.4),
          boxShadow: AppShadows.card,
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              slot,
              style: const TextStyle(
                fontSize: 9,
                fontWeight: FontWeight.w700,
                color: AppColors.textSecondary,
              ),
            ),
            const SizedBox(height: 3),
            Text(
              session?.siteFenceName ?? '—',
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w800,
                color: AppColors.textPrimary,
              ),
            ),
            const SizedBox(height: 2),
            Text(
              formatDateRange(session?.displayStart, session?.displayEnd),
              style: const TextStyle(
                fontSize: 8.5,
                color: AppColors.textSecondary,
              ),
            ),
            const SizedBox(height: 5),
            Text(
              '${validationConclusionLabel(l10n, session?.conclusion)}'
              '${session?.summary?.detectRate == null ? '' : ' · ${l10n.fenceValidationDetectRate} ${formatMetricNumber(session!.summary!.detectRate)}%'}',
              style: TextStyle(
                fontSize: 9,
                fontWeight: FontWeight.w700,
                color: validationConclusionColor(session?.conclusion),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ConclusionFlow extends StatelessWidget {
  const _ConclusionFlow({required this.result});

  final ValidationCompareResult result;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final detect = result.metric('detectRate');
    final bValue = detect?.b;
    final delta = detect?.delta;
    const threshold = 95.0;
    final gap = bValue == null
        ? null
        : (threshold - bValue).clamp(0.0, double.infinity).toDouble();
    final note = detect == null
        ? l10n.fenceValidationCompareChanged(
            validationConclusionLabel(l10n, result.conclusionA),
            validationConclusionLabel(l10n, result.conclusionB),
          )
        : l10n.fenceValidationCompareImproved(
            formatDelta(l10n, 'detectRate', delta),
            gap == null || gap <= 0
                ? l10n.fenceValidationCompareReached
                : l10n.fenceValidationCompareStillShort(formatMetricNumber(gap)),
          );
    return Container(
      key: const Key('compare-conclusion-flow'),
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.md,
        vertical: AppSpacing.sm,
      ),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: Column(
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Text(
                validationConclusionLabel(l10n, result.conclusionA),
                style: TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w800,
                  color: validationConclusionColor(result.conclusionA),
                ),
              ),
              const Padding(
                padding: EdgeInsets.symmetric(horizontal: 8),
                child: Icon(
                  Icons.arrow_forward,
                  size: 13,
                  color: AppColors.textSecondary,
                ),
              ),
              Text(
                validationConclusionLabel(l10n, result.conclusionB),
                style: TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w800,
                  color: validationConclusionColor(result.conclusionB),
                ),
              ),
            ],
          ),
          const SizedBox(height: 3),
          Text(
            note,
            key: const Key('compare-conclusion-note'),
            textAlign: TextAlign.center,
            style: const TextStyle(
              fontSize: 10,
              fontWeight: FontWeight.w600,
              color: AppColors.textSecondary,
            ),
          ),
        ],
      ),
    );
  }
}

class _CompareNote extends StatelessWidget {
  const _CompareNote({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.md,
        vertical: 6,
      ),
      decoration: const BoxDecoration(
        color: AppColors.infoSoft,
        borderRadius: AppRadius.smAll,
      ),
      child: Text(
        text,
        style: const TextStyle(
          fontSize: 9,
          fontWeight: FontWeight.w600,
          color: AppColors.infoStrong,
        ),
      ),
    );
  }
}

class _CompareTable extends StatelessWidget {
  const _CompareTable({required this.result});

  final ValidationCompareResult result;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      key: const Key('compare-metric-table'),
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        children: [
          Container(
            color: AppColors.surfaceMuted,
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
            child: Row(
              children: [
                _cell(l10n.fenceValidationColMetric, 3, header: true),
                _cell(l10n.fenceValidationColA, 2, header: true),
                _cell(l10n.fenceValidationColB, 2, header: true),
                _cell(l10n.fenceValidationColDelta, 2, header: true),
              ],
            ),
          ),
          for (final key in validationMetricOrder)
            _row(l10n, key, result.metric(key)),
        ],
      ),
    );
  }

  Widget _row(
    AppLocalizations l10n,
    String key,
    ValidationMetricComparison? metric,
  ) {
    return Container(
      key: Key('compare-row-$key'),
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
      decoration: const BoxDecoration(
        border: Border(top: BorderSide(color: AppColors.border)),
      ),
      child: Row(
        children: [
          _cell(validationMetricLabel(l10n, key), 3, bold: true),
          _cell(formatMetricValue(l10n, key, metric?.a), 2),
          _cell(formatMetricValue(l10n, key, metric?.b), 2),
          _cell(
            formatDelta(l10n, key, metric?.delta),
            2,
            color: deltaColor(key, metric?.delta),
            bold: true,
          ),
        ],
      ),
    );
  }

  Widget _cell(
    String text,
    int flex, {
    bool header = false,
    bool bold = false,
    Color? color,
  }) {
    return Expanded(
      flex: flex,
      child: Text(
        text,
        style: TextStyle(
          fontSize: header ? 9 : 10,
          fontWeight: header
              ? FontWeight.w700
              : bold
              ? FontWeight.w700
              : FontWeight.w600,
          color: color ??
              (header ? AppColors.textSecondary : AppColors.textPrimary),
        ),
      ),
    );
  }
}

class _CompareEmpty extends StatelessWidget {
  const _CompareEmpty({required this.title, required this.hint});

  final String title;
  final String hint;

  @override
  Widget build(BuildContext context) {
    return Center(
      key: const Key('fence-validation-compare-empty'),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Container(
          padding: const EdgeInsets.all(AppSpacing.xl),
          decoration: BoxDecoration(
            color: AppColors.surfaceAlt,
            borderRadius: AppRadius.lgAll,
            border: Border.all(color: AppColors.border),
            boxShadow: AppShadows.card,
          ),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 44,
                height: 44,
                decoration: const BoxDecoration(
                  color: AppColors.primarySoft,
                  shape: BoxShape.circle,
                ),
                child: const Icon(
                  Icons.compare_arrows,
                  color: AppColors.primary,
                  size: 22,
                ),
              ),
              const SizedBox(height: AppSpacing.md),
              Text(
                title,
                style: const TextStyle(
                  fontSize: 14,
                  fontWeight: FontWeight.w800,
                  color: AppColors.textPrimary,
                ),
              ),
              const SizedBox(height: 4),
              Text(
                hint,
                textAlign: TextAlign.center,
                style: const TextStyle(
                  fontSize: 11,
                  color: AppColors.textSecondary,
                  height: 1.5,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
