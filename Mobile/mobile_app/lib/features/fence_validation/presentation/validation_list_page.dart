// Screen 2 of the fence-validation pilot (docs/prototypes/
// fence-validation-pilot-prototype.html): active-session card, history list
// and the dashed "new validation" action.
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/bottom_dock.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/section_header.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/validation_status_chip.dart';
import 'package:hkt_livestock_agentic/features/highfi/widgets/highfi_card.dart';
import 'package:intl/intl.dart';

class ValidationListPage extends ConsumerWidget {
  const ValidationListPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final role = ref.watch(sessionControllerProvider).role;
    final asyncState = ref.watch(fenceValidationListControllerProvider);
    final loaded = asyncState.value;
    // One session per farm: hide the create button while a live or pending
    // session exists instead of letting the POST fail with 409.
    final canCreate = (role?.isOwner == true || role?.isB2bAdmin == true) &&
        (loaded?.canCreateAnother ?? true);
    final showDock =
        loaded != null &&
        !loaded.isEmpty &&
        (loaded.active != null || loaded.history.length > 2);

    return Scaffold(
      key: const Key('page-fence-validation'),
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        backgroundColor: AppColors.surfaceAlt,
        surfaceTintColor: Colors.transparent,
        title: Text(l10n.fenceValidationTitle),
        leading: BackButton(
          key: const Key('fence-validation-back'),
          onPressed: () => context.go(AppRoute.mine.path),
        ),
        actions: [
          IconButton(
            key: const Key('fence-validation-guide-entry'),
            tooltip: l10n.fenceValidationGuideTitle,
            onPressed: () => context.push(AppRoute.fenceValidationGuide.path),
            icon: const Icon(Icons.help_outline, size: 20),
            color: AppColors.primary,
          ),
          // Compare needs at least two past sessions to be meaningful.
          if ((loaded?.history.length ?? 0) >= 2)
            TextButton.icon(
              key: const Key('fence-validation-compare-entry'),
              onPressed: () =>
                  context.push(AppRoute.fenceValidationCompare.path),
              icon: const Icon(
                Icons.compare_arrows,
                size: 16,
                color: AppColors.primary,
              ),
              label: Text(
                l10n.fenceValidationCompareTitle,
                style: const TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w700,
                  color: AppColors.primary,
                ),
              ),
            ),
        ],
      ),
      bottomNavigationBar: showDock && canCreate
          ? BottomDock(
              child: _NewValidationButton(
                label: l10n.fenceValidationNew,
                onTap: () => _openWizard(context),
              ),
            )
          : null,
      body: asyncState.when(
        loading: () => const Center(
          key: Key('fence-validation-loading'),
          child: CircularProgressIndicator(),
        ),
        error: (error, _) => _ErrorState(
          message: error.toString(),
          onRetry: () => ref
              .read(fenceValidationListControllerProvider.notifier)
              .refresh(),
        ),
        data: (state) {
          if (state.isEmpty) {
            return _EmptyState(
              canCreate: canCreate,
              onCreate: () => _openWizard(context),
              onGuide: () =>
                  context.push(AppRoute.fenceValidationGuide.path),
            );
          }
          return ListView(
            key: const Key('fence-validation-scroll'),
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.lg,
              AppSpacing.md,
              AppSpacing.lg,
              AppSpacing.xl,
            ),
            children: [
              if (state.active != null) ...[
                _LiveSessionCard(
                  session: state.active!,
                  report: state.activeReport,
                  onContinue: () => _openDetail(context, state.active!.id),
                ),
                const SizedBox(height: AppSpacing.lg),
                SectionHeader(title: l10n.fenceValidationHowTitle),
                _HowStep(
                  index: 1,
                  title: l10n.fenceValidationHow1Title,
                  description: l10n.fenceValidationHow1Desc(
                    math.max<int>(
                      0,
                      state.active!.params.minControlledEvents -
                          state.active!.controlledRounds,
                    ),
                    state.active!.params.minControlledEvents,
                  ),
                ),
                _HowStep(
                  index: 2,
                  title: l10n.fenceValidationHow2Title,
                  description: l10n.fenceValidationHow2Desc,
                ),
                _HowStep(
                  index: 3,
                  title: l10n.fenceValidationHow3Title,
                  description: l10n.fenceValidationHow3Desc,
                ),
                const SizedBox(height: AppSpacing.lg),
              ],
              if (state.pending.isNotEmpty) ...[
                SectionHeader(
                  title: l10n.fenceValidationPendingSection(state.pending.length),
                ),
                for (final session in state.pending)
                  Padding(
                    padding: const EdgeInsets.only(bottom: AppSpacing.sm),
                    child: _PendingTile(
                      session: session,
                      onTap: () => _openDetail(context, session.id),
                    ),
                  ),
                const SizedBox(height: AppSpacing.lg),
              ],
              if (state.history.isNotEmpty) ...[
                SectionHeader(
                  title: l10n.fenceValidationHistoryCount(state.history.length),
                ),
                for (final session in state.history)
                  Padding(
                    padding: const EdgeInsets.only(bottom: AppSpacing.sm),
                    child: _HistoryTile(
                      session: session,
                      onTap: () => _openDetail(context, session.id),
                    ),
                  ),
              ],
              if (!showDock && canCreate) ...[
                const SizedBox(height: AppSpacing.md),
                _NewValidationButton(
                  label: l10n.fenceValidationNew,
                  onTap: () => _openWizard(context),
                ),
              ],
            ],
          );
        },
      ),
    );
  }

  void _openWizard(BuildContext context) {
    context.push(AppRoute.fenceValidationNew.path);
  }

  void _openDetail(BuildContext context, int sessionId) {
    context.push('/fence-validation/$sessionId');
  }
}

class _LiveSessionCard extends StatelessWidget {
  const _LiveSessionCard({
    required this.session,
    required this.report,
    required this.onContinue,
  });

  final ValidationSession session;
  final ValidationReport? report;
  final VoidCallback onContinue;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final detectRate = report?.metric('detectRate')?.value;
    final p95 = report?.metric('p95Latency')?.value;
    final unalerted = report?.unalertedCount ?? 0;
    final minEvents = session.params.minControlledEvents;
    final rounds = session.controlledRounds;
    final progress = minEvents <= 0
        ? 0.0
        : (rounds / minEvents).clamp(0.0, 1.0).toDouble();
    final stage = session.status == ValidationSessionStatus.natural ? 2 : 1;

    return Container(
      key: const Key('fence-validation-live-card'),
      decoration: BoxDecoration(
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [AppColors.heroG1, AppColors.heroG2, AppColors.heroG3],
          stops: [0, 0.65, 1],
        ),
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.elev,
      ),
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                decoration: const BoxDecoration(
                  color: Color(0xFF8FD694),
                  borderRadius: AppRadius.pillAll,
                ),
                child: Text(
                  l10n.mineFenceValidationInProgress,
                  style: const TextStyle(
                    color: AppColors.heroG1,
                    fontSize: 9,
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ),
              const SizedBox(width: 7),
              Expanded(
                child: Text(
                  session.siteFenceName,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 15,
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ),
              const Icon(Icons.chevron_right, size: 18, color: Colors.white70),
            ],
          ),
          const SizedBox(height: 12),
          _StageBar(stage: stage),
          const SizedBox(height: 11),
          Row(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              Text(
                '$rounds / $minEvents',
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 13,
                  fontWeight: FontWeight.w800,
                ),
              ),
              const SizedBox(width: 5),
              Padding(
                padding: const EdgeInsets.only(bottom: 1),
                child: Text(
                  l10n.fenceValidationControlledRounds,
                  style: const TextStyle(
                    color: Colors.white70,
                    fontSize: 10,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ),
              const Spacer(),
              Text(
                l10n.fenceValidationValidEvents,
                style: const TextStyle(
                  color: Colors.white70,
                  fontSize: 10,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ],
          ),
          const SizedBox(height: 5),
          ClipRRect(
            borderRadius: BorderRadius.circular(3),
            child: LinearProgressIndicator(
              value: progress,
              minHeight: 5,
              backgroundColor: Colors.white.withValues(alpha: 0.22),
              valueColor: const AlwaysStoppedAnimation(Color(0xFF8FD694)),
            ),
          ),
          const SizedBox(height: 11),
          Row(
            children: [
              Expanded(
                child: _MiniMetric(
                  label: l10n.fenceValidationDetectRate,
                  value: detectRate == null ? '—' : '${detectRate.round()}%',
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: _MiniMetric(
                  label: l10n.fenceValidationP95Latency,
                  value: p95 == null ? '—' : '${p95.round()}s',
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: _MiniMetric(
                  label: l10n.fenceValidationUnalerted,
                  value: '$unalerted',
                  suffix: l10n.fenceValidationTimes,
                  highlight: unalerted > 0,
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          Material(
            color: Colors.white,
            borderRadius: AppRadius.smAll,
            child: InkWell(
              key: const Key('fence-validation-continue'),
              borderRadius: AppRadius.smAll,
              onTap: onContinue,
              child: Container(
                alignment: Alignment.center,
                padding: const EdgeInsets.symmetric(vertical: 9),
                child: Text(
                  '${l10n.fenceValidationContinue}  ›',
                  style: const TextStyle(
                    color: AppColors.primaryDark,
                    fontSize: 12,
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _StageBar extends StatelessWidget {
  const _StageBar({required this.stage});

  /// 1 = controlled validation running, 2 = natural observation.
  final int stage;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final labels = [
      l10n.fenceValidationStageReady,
      l10n.fenceValidationStageControlled,
      l10n.fenceValidationStageNatural,
      l10n.fenceValidationStageReport,
    ];
    return Row(
      children: [
        for (var index = 0; index < labels.length; index++) ...[
          _StageDot(label: labels[index], index: index, stage: stage),
          if (index < labels.length - 1)
            Expanded(
              child: Container(
                height: 1.5,
                margin: const EdgeInsets.symmetric(horizontal: 5),
                color: index < stage
                    ? const Color(0xE68FD694)
                    : Colors.white.withValues(alpha: 0.28),
              ),
            ),
        ],
      ],
    );
  }
}

class _StageDot extends StatelessWidget {
  const _StageDot({
    required this.label,
    required this.index,
    required this.stage,
  });

  final String label;
  final int index;
  final int stage;

  @override
  Widget build(BuildContext context) {
    final done = index < stage;
    final current = index == stage;
    final color = done
        ? const Color(0xFF8FD694)
        : current
        ? Colors.white
        : Colors.transparent;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 13,
          height: 13,
          decoration: BoxDecoration(
            color: done || current ? color : Colors.transparent,
            shape: BoxShape.circle,
            border: Border.all(
              color: done
                  ? const Color(0xFF8FD694)
                  : Colors.white.withValues(alpha: 0.45),
              width: 1.5,
            ),
          ),
          child: done
              ? const Icon(Icons.check, size: 9, color: AppColors.heroG1)
              : null,
        ),
        const SizedBox(width: 4),
        Text(
          label,
          style: TextStyle(
            color: index == 0
                ? const Color(0xFFCFEBD3)
                : current
                ? Colors.white
                : Colors.white.withValues(alpha: 0.65),
            fontSize: 9,
            fontWeight: FontWeight.w700,
          ),
        ),
      ],
    );
  }
}

class _MiniMetric extends StatelessWidget {
  const _MiniMetric({
    required this.label,
    required this.value,
    this.suffix,
    this.highlight = false,
  });

  final String label;
  final String value;
  final String? suffix;
  final bool highlight;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 7),
      decoration: BoxDecoration(
        color: Colors.white.withValues(alpha: 0.12),
        borderRadius: AppRadius.smAll,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            label,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(
              color: Colors.white.withValues(alpha: 0.75),
              fontSize: 8.5,
              fontWeight: FontWeight.w600,
            ),
          ),
          const SizedBox(height: 1),
          Text.rich(
            TextSpan(
              text: value,
              children: [
                if (suffix != null)
                  TextSpan(
                    text: ' $suffix',
                    style: const TextStyle(
                      fontSize: 9,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
              ],
            ),
            style: TextStyle(
              color: highlight ? const Color(0xFFF5C97B) : Colors.white,
              fontSize: 16,
              fontWeight: FontWeight.w800,
              height: 1.1,
            ),
          ),
        ],
      ),
    );
  }
}

class _HowStep extends StatelessWidget {
  const _HowStep({
    required this.index,
    required this.title,
    required this.description,
  });

  final int index;
  final String title;
  final String description;

  @override
  Widget build(BuildContext context) {
    return Container(
      margin: const EdgeInsets.only(bottom: AppSpacing.sm),
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 9),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 19,
            height: 19,
            alignment: Alignment.center,
            decoration: const BoxDecoration(
              color: AppColors.primarySoft,
              shape: BoxShape.circle,
            ),
            child: Text(
              '$index',
              style: const TextStyle(
                color: AppColors.primaryDark,
                fontSize: 10,
                fontWeight: FontWeight.w800,
              ),
            ),
          ),
          const SizedBox(width: 9),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  style: const TextStyle(
                    color: AppColors.textPrimary,
                    fontSize: 12,
                    fontWeight: FontWeight.w800,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  description,
                  style: const TextStyle(
                    color: AppColors.textSecondary,
                    fontSize: 10,
                    height: 1.45,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _HistoryTile extends StatelessWidget {
  const _HistoryTile({required this.session, required this.onTap});

  final ValidationSession session;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final chip = _chipStatus(session);
    final (dotColor, label) = switch (chip) {
      ValidationChipStatus.passed => (
        AppColors.success,
        l10n.fenceValidationPassed,
      ),
      ValidationChipStatus.failed => (
        AppColors.danger,
        l10n.fenceValidationFailed,
      ),
      ValidationChipStatus.insufficient => (
        AppColors.warning,
        l10n.fenceValidationInsufficient,
      ),
      _ => (AppColors.textSecondary, l10n.fenceValidationCompleted),
    };
    final aborted = session.status == ValidationSessionStatus.aborted;
    return Material(
      color: Colors.transparent,
      child: InkWell(
        key: Key('fence-validation-history-${session.id}'),
        borderRadius: AppRadius.mdAll,
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
          decoration: BoxDecoration(
            color: AppColors.surfaceAlt,
            borderRadius: AppRadius.mdAll,
            border: Border.all(color: AppColors.border),
            boxShadow: AppShadows.card,
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Container(
                    width: 9,
                    height: 9,
                    decoration: BoxDecoration(
                      color: dotColor,
                      shape: BoxShape.circle,
                    ),
                  ),
                  const SizedBox(width: 7),
                  Expanded(
                    child: Text(
                      session.siteFenceName,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        color: AppColors.textPrimary,
                        fontSize: 13,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                  const SizedBox(width: 6),
                  ValidationStatusChip(
                    status: chip,
                    label: aborted ? l10n.fenceValidationAborted : label,
                  ),
                  const SizedBox(width: 4),
                  const Icon(
                    Icons.chevron_right,
                    size: 16,
                    color: AppColors.textSecondary,
                  ),
                ],
              ),
              const SizedBox(height: 4),
              Text.rich(
                TextSpan(
                  text: '${_range(session)}  ·  ',
                  children: [
                    TextSpan(
                      text: _metricsLine(l10n),
                      style: const TextStyle(
                        color: AppColors.textPrimary,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ],
                ),
                style: const TextStyle(
                  color: AppColors.textSecondary,
                  fontSize: 10,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  /// Headline metrics come from the frozen conclusion snapshot when the
  /// backend lifted them (completed sessions); older/aborted rows fall back to
  /// the controlled-event count the list DTO always carries.
  String _metricsLine(AppLocalizations l10n) {
    final summary = session.summary;
    if (summary == null || !summary.hasMetrics) {
      return l10n.fenceValidationHistoryEvents(
        session.validControlledExits,
        session.params.minControlledEvents,
      );
    }
    final parts = <String>[
      if (summary.detectRate != null)
        l10n.fenceValidationHistoryDetect(_trim(summary.detectRate!)),
      if (summary.p95LatencySeconds != null)
        l10n.fenceValidationHistoryP95(_trim(summary.p95LatencySeconds!)),
      if (summary.falseAlarmRate != null)
        l10n.fenceValidationHistoryFalseAlarm(_trim(summary.falseAlarmRate!)),
    ];
    return parts.join(' · ');
  }

  static String _trim(double value) {
    if (value == value.roundToDouble()) {
      return value.toStringAsFixed(0);
    }
    return value.toStringAsFixed(1).replaceFirst(RegExp(r'\.0$'), '');
  }

  ValidationChipStatus _chipStatus(ValidationSession session) {
    if (session.status == ValidationSessionStatus.aborted) {
      return ValidationChipStatus.failed;
    }
    return switch (session.conclusion) {
      'PASS' => ValidationChipStatus.passed,
      'FAIL' => ValidationChipStatus.failed,
      'INSUFFICIENT_SAMPLE' => ValidationChipStatus.insufficient,
      _ => ValidationChipStatus.validating,
    };
  }

  String _range(ValidationSession session) {
    final formatter = DateFormat('MM-dd');
    final start = session.displayStart;
    final end = session.displayEnd;
    if (start == null && end == null) return '—';
    final startText = start == null ? '—' : formatter.format(start);
    final endText = end == null ? '—' : formatter.format(end);
    return '$startText ~ $endText';
  }
}

class _EmptyState extends StatelessWidget {
  const _EmptyState({
    required this.canCreate,
    required this.onCreate,
    required this.onGuide,
  });

  final bool canCreate;
  final VoidCallback onCreate;
  final VoidCallback onGuide;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Center(
      key: const Key('fence-validation-empty'),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 56,
              height: 56,
              decoration: const BoxDecoration(
                color: AppColors.primarySoft,
                shape: BoxShape.circle,
              ),
              child: const Icon(
                Icons.fence_outlined,
                color: AppColors.primaryDark,
                size: 28,
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            Text(
              l10n.fenceValidationEmptyTitle,
              style: const TextStyle(
                color: AppColors.textPrimary,
                fontSize: 15,
                fontWeight: FontWeight.w800,
              ),
            ),
            const SizedBox(height: AppSpacing.xs),
            Text(
              l10n.fenceValidationEmptyDesc,
              textAlign: TextAlign.center,
              style: const TextStyle(
                color: AppColors.textSecondary,
                fontSize: 12,
                height: 1.5,
              ),
            ),
            const SizedBox(height: AppSpacing.lg),
            OutlinedButton(
              key: const Key('fence-validation-guide-empty'),
              onPressed: onGuide,
              child: Text(l10n.fenceValidationGuideEmptyEntry),
            ),
            if (canCreate) ...[
              const SizedBox(height: AppSpacing.sm),
              _NewValidationButton(
                label: l10n.fenceValidationNew,
                onTap: onCreate,
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _ErrorState extends StatelessWidget {
  const _ErrorState({required this.message, required this.onRetry});

  final String message;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Center(
      key: const Key('fence-validation-error'),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(
              Icons.cloud_off_outlined,
              size: 40,
              color: AppColors.textSecondary,
            ),
            const SizedBox(height: AppSpacing.md),
            Text(
              l10n.fenceValidationLoadFailed,
              style: const TextStyle(
                color: AppColors.textPrimary,
                fontSize: 14,
                fontWeight: FontWeight.w700,
              ),
            ),
            const SizedBox(height: AppSpacing.xs),
            Text(
              message,
              textAlign: TextAlign.center,
              style: const TextStyle(
                color: AppColors.textSecondary,
                fontSize: 11,
              ),
            ),
            const SizedBox(height: AppSpacing.lg),
            OutlinedButton(
              key: const Key('fence-validation-retry'),
              onPressed: onRetry,
              child: Text(l10n.fenceValidationRetry),
            ),
          ],
        ),
      ),
    );
  }
}

class _NewValidationButton extends StatelessWidget {
  const _NewValidationButton({required this.label, required this.onTap});

  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      key: const Key('fence-validation-new'),
      onTap: onTap,
      child: CustomPaint(
        painter: const _DashedRRectPainter(
          color: AppColors.primary,
          radius: AppRadius.md,
          strokeWidth: 1.5,
        ),
        child: Container(
          width: double.infinity,
          padding: const EdgeInsets.symmetric(vertical: 12),
          decoration: const BoxDecoration(
            color: AppColors.primarySoft,
            borderRadius: AppRadius.mdAll,
          ),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              const Icon(Icons.add, size: 16, color: AppColors.primaryDark),
              const SizedBox(width: 6),
              Text(
                label,
                style: const TextStyle(
                  color: AppColors.primaryDark,
                  fontSize: 12.5,
                  fontWeight: FontWeight.w800,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _DashedRRectPainter extends CustomPainter {
  const _DashedRRectPainter({
    required this.color,
    required this.radius,
    required this.strokeWidth,
  });

  final Color color;
  final double radius;
  final double strokeWidth;

  @override
  void paint(Canvas canvas, Size size) {
    final path = Path()
      ..addRRect(
        RRect.fromRectAndRadius(Offset.zero & size, Radius.circular(radius)),
      );
    final paint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = strokeWidth
      ..color = color;
    const dash = 6.0;
    const gap = 4.0;
    for (final metric in path.computeMetrics()) {
      var distance = 0.0;
      while (distance < metric.length) {
        final next = math.min(distance + dash, metric.length);
        canvas.drawPath(metric.extractPath(distance, next), paint);
        distance = next + gap;
      }
    }
  }

  @override
  bool shouldRepaint(_DashedRRectPainter oldDelegate) =>
      oldDelegate.color != color ||
      oldDelegate.radius != radius ||
      oldDelegate.strokeWidth != strokeWidth;
}

class _PendingTile extends StatelessWidget {
  const _PendingTile({required this.session, required this.onTap});

  final ValidationSession session;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return HighfiCard(
      child: ListTile(
        contentPadding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.md,
          vertical: AppSpacing.xs,
        ),
        onTap: onTap,
        title: Text(
          session.siteFenceName,
          style: const TextStyle(
            fontSize: 13,
            fontWeight: FontWeight.w800,
            color: AppColors.textPrimary,
          ),
        ),
        subtitle: Text(
          l10n.fenceValidationPendingSubtitle,
          style: const TextStyle(
            fontSize: 11,
            color: AppColors.textSecondary,
          ),
        ),
        trailing: const Icon(Icons.chevron_right, color: AppColors.textSecondary),
      ),
    );
  }
}
