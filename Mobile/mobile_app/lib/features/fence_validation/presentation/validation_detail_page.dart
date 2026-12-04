// Screen 5 (process) and screen 6 (report) of the fence-validation pilot
// (docs/prototypes/fence-validation-pilot-prototype.html). The process tab
// records ground-truth exit/return events; the report tab renders the eight
// fixed metrics, the pairing table and the L2 review queue.
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/widgets/resource_not_found_view.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_format.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/bottom_dock.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/metric_cell.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/section_header.dart';
import 'package:hkt_livestock_agentic/features/livestock/data/map_api_repository.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

class ValidationDetailPage extends ConsumerWidget {
  const ValidationDetailPage({super.key, required this.sessionId});

  final int sessionId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final role = ref.watch(sessionControllerProvider).role;
    final canManage = role?.isOwner == true || role?.isB2bAdmin == true;
    final asyncState = ref.watch(
      fenceValidationDetailControllerProvider(sessionId),
    );
    final state = asyncState.value;
    final session = state?.currentSession;
    final isActive = session?.isActive == true;

    return Scaffold(
      key: const Key('page-fence-validation-detail'),
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        backgroundColor: AppColors.surfaceAlt,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        leading: IconButton(
          key: const Key('fence-validation-detail-back'),
          icon: const Icon(Icons.arrow_back_ios_new, size: 18),
          color: AppColors.textPrimary,
          onPressed: () => context.pop(),
        ),
        titleSpacing: 0,
        title: Text(
          session?.siteFenceName ?? l10n.fenceValidationDetailTitle,
          style: const TextStyle(
            fontSize: 15,
            fontWeight: FontWeight.w800,
            color: AppColors.textPrimary,
          ),
        ),
        actions: [
          if (canManage && session?.status == ValidationSessionStatus.ready)
            Padding(
              padding: const EdgeInsets.only(right: AppSpacing.sm),
              child: TextButton(
                key: const Key('fence-validation-detail-start'),
                onPressed: () => _startFromDetail(context, ref),
                child: Text(
                  l10n.fenceValidationStart,
                  style: const TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w800,
                    color: AppColors.primary,
                  ),
                ),
              ),
            ),
          if (canManage && isActive)
            PopupMenuButton<String>(
              key: const Key('fence-validation-detail-actions'),
              icon: const Icon(Icons.more_horiz, color: AppColors.textPrimary),
              onSelected: (value) =>
                  _onLifecycleSelected(context, ref, state, value),
              itemBuilder: (context) => [
                if (session?.status == ValidationSessionStatus.running)
                  PopupMenuItem(
                    value: 'natural',
                    // Gate on effective exits: the backend rejects enter-natural
                    // with 409 until validControlledExits reaches the minimum,
                    // so gray the item out instead of letting the tap fail.
                    enabled: (session?.validControlledExits ?? 0) >=
                        (session?.params.minControlledEvents ?? 0),
                    child: Text(l10n.fenceValidationEnterNatural),
                  ),
                if (session?.status == ValidationSessionStatus.natural)
                  PopupMenuItem(
                    value: 'complete',
                    child: Text(l10n.fenceValidationComplete),
                  ),
                PopupMenuItem(
                  value: 'abort',
                  child: Text(
                    l10n.fenceValidationAbort,
                    style: const TextStyle(color: AppColors.dangerStrong),
                  ),
                ),
              ],
            ),
        ],
      ),
      body: asyncState.when(
        loading: () => const Center(
          key: Key('fence-validation-detail-loading'),
          child: CircularProgressIndicator(),
        ),
        error: (error, _) => error is NotFoundException
            // GitLab #60: the session belongs to another farm (or is gone).
            ? const ResourceNotFoundView()
            : _DetailError(
                message: l10n.fenceValidationDetailLoadFailed,
                retryLabel: l10n.fenceValidationRetry,
                onRetry: () => ref
                    .read(
                      fenceValidationDetailControllerProvider(sessionId)
                          .notifier,
                    )
                    .refresh(),
              ),
        data: (state) {
          if (state.currentSession == null) {
            return _DetailError(
              message: l10n.fenceValidationDetailLoadFailed,
              retryLabel: l10n.fenceValidationRetry,
              onRetry: () => ref
                  .read(
                    fenceValidationDetailControllerProvider(sessionId).notifier,
                  )
                  .refresh(),
            );
          }
          return DefaultTabController(
            length: 2,
            child: Column(
              children: [
                const _DetailTabs(),
                Expanded(
                  child: TabBarView(
                    children: [
                      _ProcessTab(sessionId: sessionId),
                      _ReportTab(sessionId: sessionId),
                    ],
                  ),
                ),
              ],
            ),
          );
        },
      ),
    );
  }

  Future<void> _startFromDetail(BuildContext context, WidgetRef ref) async {
    final l10n = AppLocalizations.of(context)!;
    final notifier = ref.read(
      fenceValidationDetailControllerProvider(sessionId).notifier,
    );
    final error = await notifier.start();
    if (!context.mounted) return;
    if (error != null) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(l10n.fenceValidationActionFailed(error))),
      );
    }
  }

  Future<void> _onLifecycleSelected(
    BuildContext context,
    WidgetRef ref,
    FenceValidationDetailState? state,
    String action,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final session = state?.session;
    final title = switch (action) {
      'natural' => l10n.fenceValidationEnterNaturalConfirm,
      'complete' => l10n.fenceValidationCompleteConfirm,
      _ => l10n.fenceValidationAbortConfirm,
    };
    // Natural observation: show the current exit-round progress so the
    // operator confirms against real numbers, not from memory.
    final roundHint = (action == 'natural' && session != null)
        ? l10n.fenceValidationNaturalRoundHint(
            session.validControlledExits,
            session.params.minControlledEvents,
          )
        : null;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(switch (action) {
          'natural' => l10n.fenceValidationEnterNatural,
          'complete' => l10n.fenceValidationComplete,
          _ => l10n.fenceValidationAbort,
        }),
        content: roundHint == null
            ? Text(title)
            : Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title),
                  const SizedBox(height: 8),
                  Text(
                    roundHint,
                    style: const TextStyle(
                      fontSize: 12.5,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ],
              ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: Text(l10n.fenceValidationCancel),
          ),
          FilledButton(
            onPressed: () => Navigator.of(context).pop(true),
            child: Text(l10n.fenceValidationConfirm),
          ),
        ],
      ),
    );
    if (confirmed != true || !context.mounted) return;
    final notifier = ref.read(
      fenceValidationDetailControllerProvider(sessionId).notifier,
    );
    final error = switch (action) {
      'natural' => await notifier.enterNatural(),
      'complete' => await notifier.complete(),
      _ => await notifier.abort(),
    };
    if (!context.mounted) return;
    final messenger = ScaffoldMessenger.of(context);
    if (error != null) {
      messenger.showSnackBar(
        SnackBar(content: Text(l10n.fenceValidationActionFailed(error))),
      );
    }
  }
}

class _DetailTabs extends StatelessWidget {
  const _DetailTabs();

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      decoration: const BoxDecoration(
        color: AppColors.surfaceAlt,
        border: Border(bottom: BorderSide(color: AppColors.border)),
      ),
      child: TabBar(
        labelColor: AppColors.primary,
        unselectedLabelColor: AppColors.textSecondary,
        labelStyle: const TextStyle(fontSize: 12, fontWeight: FontWeight.w800),
        unselectedLabelStyle: const TextStyle(
          fontSize: 12,
          fontWeight: FontWeight.w600,
        ),
        indicator: const UnderlineTabIndicator(
          borderSide: BorderSide(color: AppColors.primary, width: 2.5),
          insets: EdgeInsets.symmetric(horizontal: 28),
        ),
        indicatorSize: TabBarIndicatorSize.label,
        dividerColor: Colors.transparent,
        tabs: [
          Tab(
            key: const Key('fence-validation-tab-process'),
            text: l10n.fenceValidationProcessTab,
          ),
          Tab(
            key: const Key('fence-validation-tab-report'),
            text: l10n.fenceValidationReportTab,
          ),
        ],
      ),
    );
  }
}

class _DetailError extends StatelessWidget {
  const _DetailError({
    required this.message,
    required this.retryLabel,
    required this.onRetry,
  });

  final String message;
  final String retryLabel;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      key: const Key('fence-validation-detail-error'),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(
              Icons.cloud_off_outlined,
              size: 36,
              color: AppColors.textSecondary,
            ),
            const SizedBox(height: AppSpacing.sm),
            Text(
              message,
              textAlign: TextAlign.center,
              style: const TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w600,
                color: AppColors.textSecondary,
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            OutlinedButton(onPressed: onRetry, child: Text(retryLabel)),
          ],
        ),
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Process tab (prototype screen 5)
// ---------------------------------------------------------------------------

class _ProcessTab extends ConsumerWidget {
  const _ProcessTab({required this.sessionId});

  final int sessionId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final state = ref
        .watch(fenceValidationDetailControllerProvider(sessionId))
        .value;
    final session = state?.currentSession;
    if (state == null || session == null) {
      return const Center(
        key: Key('fence-validation-process-loading'),
        child: CircularProgressIndicator(),
      );
    }
    final events = [...(state.report?.events ?? const <ValidationEvent>[])]
      ..sort((a, b) {
        final left = a.occurredAt?.millisecondsSinceEpoch ?? 0;
        final right = b.occurredAt?.millisecondsSinceEpoch ?? 0;
        return right.compareTo(left);
      });
    final isActive = session.isActive;
    final canRecord =
        isActive && session.status != ValidationSessionStatus.natural;

    return Column(
      children: [
        Expanded(
          child: ListView(
            key: const Key('fence-validation-process-scroll'),
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.lg,
              AppSpacing.md,
              AppSpacing.lg,
              AppSpacing.lg,
            ),
            children: [
              _StageStrip(session: session),
              const SizedBox(height: AppSpacing.md),
              _RoundCard(session: session),
              if (state.report == null && isActive) ...[
                const SizedBox(height: AppSpacing.sm),
                _InfoNote(
                  icon: Icons.info_outline,
                  text: l10n.fenceValidationNoReportFallback,
                ),
              ],
              const SizedBox(height: AppSpacing.lg),
              SectionHeader(
                title: l10n.fenceValidationEventStream,
                actionLabel: events.isEmpty
                    ? null
                    : (_isToday(events.first.occurredAt)
                          ? l10n.fenceValidationToday
                          : formatDay(events.first.occurredAt)),
              ),
              if (events.isEmpty)
                _EmptyEvents(
                  title: l10n.fenceValidationNoEvents,
                  hint: l10n.fenceValidationNoEventsHint,
                )
              else
                for (final event in events) ...[
                  _EventTile(
                    event: event,
                    alertTimeoutSeconds: session.params.alertTimeoutSeconds,
                    onL3Review: () => _openL3Sheet(context, ref, event, state),
                  ),
                  const SizedBox(height: AppSpacing.sm),
                ],
              const SizedBox(height: AppSpacing.sm),
              _TrajectoryCard(fence: state.fence, trajectory: state.trajectory),
            ],
          ),
        ),
        if (canRecord)
          BottomDock(
            child: _DockActions(
              onExit: () => _recordEvent(context, ref, state, 'EXIT'),
              onReturn: () => _recordEvent(context, ref, state, 'RETURN'),
            ),
          ),
      ],
    );
  }

  bool _isToday(DateTime? value) {
    if (value == null) return false;
    final now = DateTime.now();
    final local = value.toLocal();
    return now.year == local.year &&
        now.month == local.month &&
        now.day == local.day;
  }

  Future<void> _recordEvent(
    BuildContext context,
    WidgetRef ref,
    FenceValidationDetailState state,
    String kind,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final livestockId = await showDialog<int>(
      context: context,
      builder: (dialogContext) => SimpleDialog(
        title: Text(l10n.fenceValidationPickLivestock),
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.xl,
              0,
              AppSpacing.xl,
              AppSpacing.sm,
            ),
            child: Text(
              l10n.fenceValidationPickLivestockHint,
              style: const TextStyle(
                fontSize: 11,
                color: AppColors.textSecondary,
              ),
            ),
          ),
          for (final participant in state.participants)
            SimpleDialogOption(
              key: Key('pick-livestock-${participant.livestockId}'),
              onPressed: () =>
                  Navigator.of(dialogContext).pop(participant.livestockId),
              child: Text(
                participant.displayCode,
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w700,
                  color: AppColors.textPrimary,
                ),
              ),
            ),
        ],
      ),
    );
    if (livestockId == null || !context.mounted) return;
    final error = await ref
        .read(fenceValidationDetailControllerProvider(sessionId).notifier)
        .registerEvent(kind: kind, livestockId: livestockId);
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          error == null
              ? l10n.fenceValidationEventRegistered
              : l10n.fenceValidationEventFailed(error),
        ),
      ),
    );
  }
}

class _StageStrip extends StatelessWidget {
  const _StageStrip({required this.session});

  final ValidationSession session;

  int get _stage => switch (session.status) {
    ValidationSessionStatus.draft || ValidationSessionStatus.ready => 0,
    ValidationSessionStatus.running => 1,
    ValidationSessionStatus.natural => 2,
    ValidationSessionStatus.completed || ValidationSessionStatus.aborted => 3,
    ValidationSessionStatus.unknown => 0,
  };

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final labels = [
      l10n.fenceValidationStageReady,
      l10n.fenceValidationStageControlled,
      l10n.fenceValidationStageNatural,
      l10n.fenceValidationStageReport,
    ];
    final current = _stage;
    return Container(
      key: const Key('fence-validation-stage-strip'),
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.md,
        vertical: 10,
      ),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: Row(
        children: [
          for (var index = 0; index < 4; index++) ...[
            _StageStep(
              label: labels[index],
              done: index < current,
              current: index == current,
              index: index,
            ),
            if (index != 3)
              Expanded(
                child: Container(
                  height: 1.5,
                  margin: const EdgeInsets.symmetric(horizontal: 4),
                  color: index < current
                      ? AppColors.successStrong
                      : AppColors.border,
                ),
              ),
          ],
        ],
      ),
    );
  }
}

class _StageStep extends StatelessWidget {
  const _StageStep({
    required this.label,
    required this.done,
    required this.current,
    required this.index,
  });

  final String label;
  final bool done;
  final bool current;
  final int index;

  @override
  Widget build(BuildContext context) {
    final color = done
        ? AppColors.successStrong
        : current
        ? AppColors.primary
        : AppColors.textSecondary;
    return Column(
      key: Key('stage-step-$index'),
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 13,
          height: 13,
          decoration: BoxDecoration(
            color: done
                ? AppColors.successStrong
                : current
                ? AppColors.primary
                : Colors.transparent,
            shape: BoxShape.circle,
            border: Border.all(
              color: done
                  ? AppColors.successStrong
                  : current
                  ? AppColors.primary
                  : AppColors.border,
              width: 1.5,
            ),
          ),
          child: done
              ? const Icon(Icons.check, size: 8, color: Colors.white)
              : null,
        ),
        const SizedBox(height: 3),
        Text(
          label,
          style: TextStyle(
            fontSize: 9,
            fontWeight: current ? FontWeight.w800 : FontWeight.w600,
            color: color,
          ),
        ),
      ],
    );
  }
}

class _RoundCard extends StatelessWidget {
  const _RoundCard({required this.session});

  final ValidationSession session;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final valid = session.validControlledExits;
    final minimum = session.params.minControlledEvents;
    final progress = minimum <= 0 ? 0.0 : (valid / minimum).clamp(0.0, 1.0);
    return Container(
      key: const Key('fence-validation-round-card'),
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: Row(
        children: [
          Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                l10n.fenceValidationRoundN(session.controlledRounds),
                style: const TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w600,
                  color: AppColors.textSecondary,
                ),
              ),
              const SizedBox(height: 2),
              Row(
                crossAxisAlignment: CrossAxisAlignment.baseline,
                textBaseline: TextBaseline.alphabetic,
                children: [
                  Text(
                    '$valid',
                    style: const TextStyle(
                      fontSize: 20,
                      fontWeight: FontWeight.w800,
                      color: AppColors.primary,
                    ),
                  ),
                  Text(
                    ' / $minimum',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ],
              ),
            ],
          ),
          const SizedBox(width: AppSpacing.lg),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        l10n.fenceValidationValidProgress(valid, minimum),
                        style: const TextStyle(
                          fontSize: 10,
                          fontWeight: FontWeight.w600,
                          color: AppColors.textSecondary,
                        ),
                      ),
                    ),
                    Text(
                      '${(progress * 100).round()}%',
                      style: const TextStyle(
                        fontSize: 10,
                        fontWeight: FontWeight.w800,
                        color: AppColors.primary,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 5),
                ClipRRect(
                  borderRadius: BorderRadius.circular(3),
                  child: LinearProgressIndicator(
                    key: const Key('fence-validation-round-progress'),
                    value: progress,
                    minHeight: 6,
                    backgroundColor: AppColors.surfaceMuted,
                    valueColor: const AlwaysStoppedAnimation<Color>(
                      AppColors.primary,
                    ),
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

class _InfoNote extends StatelessWidget {
  const _InfoNote({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.md,
        vertical: AppSpacing.sm,
      ),
      decoration: BoxDecoration(
        color: AppColors.infoSoft,
        borderRadius: AppRadius.smAll,
        border: Border.all(color: AppColors.info.withValues(alpha: 0.25)),
      ),
      child: Row(
        children: [
          Icon(icon, size: 13, color: AppColors.infoStrong),
          const SizedBox(width: 6),
          Expanded(
            child: Text(
              text,
              style: const TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w600,
                color: AppColors.infoStrong,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _EmptyEvents extends StatelessWidget {
  const _EmptyEvents({required this.title, required this.hint});

  final String title;
  final String hint;

  @override
  Widget build(BuildContext context) {
    return Container(
      key: const Key('fence-validation-events-empty'),
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.lg,
        vertical: AppSpacing.xl,
      ),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        children: [
          const Icon(
            Icons.pets_outlined,
            size: 28,
            color: AppColors.textSecondary,
          ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            title,
            style: const TextStyle(
              fontSize: 12,
              fontWeight: FontWeight.w700,
              color: AppColors.textPrimary,
            ),
          ),
          const SizedBox(height: 3),
          Text(
            hint,
            textAlign: TextAlign.center,
            style: const TextStyle(
              fontSize: 10,
              color: AppColors.textSecondary,
              height: 1.5,
            ),
          ),
        ],
      ),
    );
  }
}

class _EventTile extends StatelessWidget {
  const _EventTile({
    required this.event,
    required this.alertTimeoutSeconds,
    required this.onL3Review,
  });

  final ValidationEvent event;
  final int alertTimeoutSeconds;
  final VoidCallback onL3Review;

  Color get _borderColor {
    if (event.isVoid) return AppColors.border;
    if (event.isReturn) return AppColors.info;
    if (event.isHit) return AppColors.successStrong;
    if (event.isMiss) return AppColors.dangerStrong;
    return AppColors.warning;
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final outcome = _outcomeLabel(l10n);
    return Container(
      key: Key('event-tile-${event.id}'),
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: IntrinsicHeight(
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Container(width: 3, color: _borderColor),
            Expanded(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(
                  AppSpacing.md,
                  AppSpacing.sm,
                  AppSpacing.md,
                  AppSpacing.sm,
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Text(
                          l10n.fenceValidationRoundN(event.round),
                          style: const TextStyle(
                            fontSize: 9,
                            fontWeight: FontWeight.w600,
                            color: AppColors.textSecondary,
                          ),
                        ),
                        const SizedBox(width: 6),
                        Text(
                          formatTime(event.occurredAt),
                          style: const TextStyle(
                            fontSize: 11,
                            fontWeight: FontWeight.w700,
                            color: AppColors.textSecondary,
                          ),
                        ),
                        const SizedBox(width: 5),
                        Expanded(
                          child: Text(
                            event.isReturn
                                ? l10n.fenceValidationReturnTruth
                                : l10n.fenceValidationExitTruth,
                            style: const TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w800,
                              color: AppColors.textPrimary,
                            ),
                          ),
                        ),
                        _OutcomeChip(label: outcome.$1, color: outcome.$2),
                      ],
                    ),
                    if (!event.isVoid) ...[
                      const SizedBox(height: 6),
                      _eventChain(context, l10n),
                    ],
                    if (event.hasL3Verdict) ...[
                      const SizedBox(height: 4),
                      Text(
                        l10n.fenceValidationL3Saved(
                          _l3Label(l10n, event.l3Verdict),
                        ),
                        style: const TextStyle(
                          fontSize: 9,
                          fontWeight: FontWeight.w600,
                          color: AppColors.infoStrong,
                        ),
                      ),
                    ],
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  (String, Color) _outcomeLabel(AppLocalizations l10n) {
    if (event.isVoid) {
      return (l10n.fenceValidationOutcomeVoid, AppColors.textSecondary);
    }
    if (event.isReturn) {
      return (l10n.fenceValidationOutcomeRecovered, AppColors.infoStrong);
    }
    if (event.isHit) {
      return (l10n.fenceValidationOutcomeHit, AppColors.successStrong);
    }
    if (event.isMiss) {
      return (l10n.fenceValidationOutcomeMiss, AppColors.dangerStrong);
    }
    return (l10n.fenceValidationOutcomePending, AppColors.warningStrong);
  }

  Widget _eventChain(BuildContext context, AppLocalizations l10n) {
    if (event.isReturn) {
      final seconds = event.latencySeconds;
      return _chainRow(
        icon: Icons.check_circle_outline,
        color: AppColors.infoStrong,
        text: seconds == null
            ? l10n.fenceValidationOutcomeRecovered
            : l10n.fenceValidationRecoveredIn(seconds),
      );
    }
    if (event.isHit) {
      final type = event.matchedAlertType ?? 'FENCE_BREACH';
      return _chainRow(
        icon: Icons.satellite_alt_outlined,
        color: AppColors.successStrong,
        text:
            '${l10n.fenceValidationAlertTriggered(formatTime(event.occurredAt), type)}'
            '${event.latencySeconds == null ? '' : ' · ${l10n.fenceValidationLatency(event.latencySeconds!)}'}',
      );
    }
    if (event.isMiss) {
      return Row(
        children: [
          Expanded(
            child: _chainRow(
              icon: Icons.schedule,
              color: AppColors.dangerStrong,
              text: l10n.fenceValidationNoAlertInWindow(alertTimeoutSeconds),
            ),
          ),
          const SizedBox(width: 6),
          InkWell(
            key: Key('event-l3-review-${event.id}'),
            onTap: onL3Review,
            borderRadius: AppRadius.smAll,
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 2, vertical: 2),
              child: Text(
                l10n.fenceValidationReviewTrajectory,
                style: const TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w800,
                  color: AppColors.primary,
                ),
              ),
            ),
          ),
        ],
      );
    }
    return const SizedBox.shrink();
  }

  Widget _chainRow({
    required IconData icon,
    required Color color,
    required String text,
  }) {
    return Row(
      children: [
        Icon(icon, size: 12, color: color),
        const SizedBox(width: 4),
        Expanded(
          child: Text(
            text,
            style: const TextStyle(
              fontSize: 10,
              fontWeight: FontWeight.w500,
              color: AppColors.textSecondary,
            ),
          ),
        ),
      ],
    );
  }
}

class _OutcomeChip extends StatelessWidget {
  const _OutcomeChip({required this.label, required this.color});

  final String label;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.12),
        borderRadius: AppRadius.smAll,
      ),
      child: Text(
        label,
        style: TextStyle(
          fontSize: 9,
          fontWeight: FontWeight.w800,
          color: color,
        ),
      ),
    );
  }
}

class _DockActions extends StatelessWidget {
  const _DockActions({required this.onExit, required this.onReturn});

  final VoidCallback onExit;
  final VoidCallback onReturn;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Expanded(
          child: _DockButton(
            key: const Key('fence-validation-record-exit'),
            primary: true,
            icon: Icons.pets,
            title: l10n.fenceValidationDockExit,
            subtitle: l10n.fenceValidationDockExitHint,
            hint: l10n.fenceValidationDockExitTip,
            onTap: onExit,
          ),
        ),
        const SizedBox(width: AppSpacing.sm),
        Expanded(
          child: _DockButton(
            key: const Key('fence-validation-record-return'),
            primary: false,
            icon: Icons.u_turn_left,
            title: l10n.fenceValidationDockReturn,
            subtitle: l10n.fenceValidationDockReturnHint,
            hint: l10n.fenceValidationDockReturnTip,
            onTap: onReturn,
          ),
        ),
      ],
    );
  }
}

class _DockButton extends StatelessWidget {
  const _DockButton({
    super.key,
    required this.primary,
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.hint,
    required this.onTap,
  });

  final bool primary;
  final IconData icon;
  final String title;
  final String subtitle;

  /// Instant-action hint shown right below the button (guide copy).
  final String hint;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final foreground = primary ? Colors.white : AppColors.primaryDark;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        InkWell(
          onTap: onTap,
          borderRadius: AppRadius.mdAll,
          child: Container(
            height: 46,
            padding: const EdgeInsets.symmetric(horizontal: AppSpacing.sm),
            decoration: BoxDecoration(
              color: primary ? AppColors.primary : AppColors.surfaceAlt,
              borderRadius: AppRadius.mdAll,
              border: primary
                  ? null
                  : Border.all(color: AppColors.primary, width: 1.5),
            ),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(icon, size: 16, color: foreground),
                const SizedBox(width: 6),
                Flexible(
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        title,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          fontSize: 11,
                          fontWeight: FontWeight.w800,
                          color: foreground,
                        ),
                      ),
                      Text(
                        subtitle,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          fontSize: 8.5,
                          fontWeight: FontWeight.w500,
                          color: primary
                              ? Colors.white.withValues(alpha: 0.8)
                              : AppColors.textSecondary,
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 3),
        Text(
          hint,
          style: const TextStyle(
            fontSize: 10.5,
            height: 1.35,
            color: AppColors.textSecondary,
          ),
        ),
      ],
    );
  }
}

// ---------------------------------------------------------------------------
// Trajectory mini map
// ---------------------------------------------------------------------------

class _TrajectoryCard extends StatelessWidget {
  const _TrajectoryCard({required this.fence, required this.trajectory});

  final FenceItem? fence;
  final List<GpsPoint> trajectory;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final fencePoints = fence?.points ?? const <LatLng>[];
    final track = trajectory.map((point) => point.toLatLng()).toList();
    final hasFence = fencePoints.length >= 3;
    final hasTrack = track.length >= 2;
    if (!hasFence && !hasTrack) {
      return Container(
        key: const Key('fence-validation-map-empty'),
        height: 160,
        decoration: BoxDecoration(
          color: AppColors.surfaceMuted,
          borderRadius: AppRadius.mdAll,
          border: Border.all(color: AppColors.border),
        ),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            const Icon(
              Icons.map_outlined,
              size: 22,
              color: AppColors.textSecondary,
            ),
            const SizedBox(height: 4),
            Text(
              l10n.fenceValidationMapEmpty,
              style: const TextStyle(
                fontSize: 9,
                fontWeight: FontWeight.w600,
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ),
      );
    }

    final center = hasFence ? _centroid(fencePoints) : track.first;
    final buffer = hasFence ? _bufferRing(fencePoints, 50) : const <LatLng>[];

    return Column(
      key: const Key('fence-validation-map-card'),
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        ClipRRect(
          borderRadius: AppRadius.mdAll,
          child: SizedBox(
            height: 220,
            child: Stack(
              children: [
                FlutterMap(
                  options: MapOptions(
                    initialCenter: center,
                    initialZoom: 16,
                    interactionOptions: const InteractionOptions(
                      flags: InteractiveFlag.none,
                    ),
                  ),
                  children: [
                    TileLayer(
                      urlTemplate:
                          'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
                      userAgentPackageName: 'hkt_livestock_agentic',
                    ),
                    if (hasFence)
                      PolygonLayer(
                        polygons: [
                          Polygon(
                            points: fencePoints,
                            color: AppColors.primary.withValues(alpha: 0.13),
                            borderColor: AppColors.primary,
                            borderStrokeWidth: 2.5,
                          ),
                        ],
                      ),
                    if (buffer.length >= 3)
                      PolylineLayer(
                        polylines: [
                          Polyline(
                            points: [...buffer, buffer.first],
                            color: AppColors.accent.withValues(alpha: 0.75),
                            strokeWidth: 1.5,
                            pattern: StrokePattern.dashed(
                              segments: const [5, 4],
                            ),
                          ),
                        ],
                      ),
                    if (hasTrack)
                      PolylineLayer(
                        polylines: [
                          Polyline(
                            points: track,
                            color: AppColors.danger,
                            strokeWidth: 1.8,
                            pattern: StrokePattern.dashed(
                              segments: const [5, 4],
                            ),
                          ),
                        ],
                      ),
                    if (hasTrack)
                      MarkerLayer(
                        markers: [
                          _dot(track.first, AppColors.primary),
                          _dot(track.last, AppColors.dangerStrong),
                        ],
                      ),
                  ],
                ),
                Positioned(
                  right: 6,
                  top: 6,
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 6,
                      vertical: 2,
                    ),
                    decoration: BoxDecoration(
                      color: AppColors.surfaceAlt.withValues(alpha: 0.9),
                      borderRadius: AppRadius.smAll,
                    ),
                    child: Text(
                      l10n.fenceValidationMapTitle,
                      style: const TextStyle(
                        fontSize: 8,
                        fontWeight: FontWeight.w700,
                        color: AppColors.textSecondary,
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 6),
        Wrap(
          spacing: AppSpacing.md,
          runSpacing: 4,
          children: [
            _legend(AppColors.primary, l10n.fenceValidationMapInside),
            _legend(AppColors.dangerStrong, l10n.fenceValidationMapOutside),
            _legend(AppColors.accent, l10n.fenceValidationMapBuffer),
            if (fence != null)
              Text(
                fence!.name,
                style: const TextStyle(
                  fontSize: 9,
                  fontWeight: FontWeight.w600,
                  color: AppColors.textSecondary,
                ),
              ),
          ],
        ),
      ],
    );
  }

  Marker _dot(LatLng point, Color color) {
    return Marker(
      point: point,
      width: 10,
      height: 10,
      child: Container(
        decoration: BoxDecoration(
          color: color,
          shape: BoxShape.circle,
          border: Border.all(color: Colors.white, width: 1.5),
        ),
      ),
    );
  }

  Widget _legend(Color color, String label) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 7,
          height: 7,
          decoration: BoxDecoration(color: color, shape: BoxShape.circle),
        ),
        const SizedBox(width: 3),
        Text(
          label,
          style: const TextStyle(
            fontSize: 9,
            fontWeight: FontWeight.w500,
            color: AppColors.textSecondary,
          ),
        ),
      ],
    );
  }

  LatLng _centroid(List<LatLng> points) {
    var lat = 0.0;
    var lng = 0.0;
    for (final point in points) {
      lat += point.latitude;
      lng += point.longitude;
    }
    return LatLng(lat / points.length, lng / points.length);
  }

  /// Approximates the 50 m buffer ring by scaling the fence polygon outward
  /// from its centroid. The backend buffer geometry is not exposed to the app,
  /// so this is a visual approximation only (documented in the hand-off).
  List<LatLng> _bufferRing(List<LatLng> points, double meters) {
    final center = _centroid(points);
    var radius = 0.0;
    for (final point in points) {
      final dy = (point.latitude - center.latitude) * 111320;
      final dx =
          (point.longitude - center.longitude) *
          111320 *
          math.cos(center.latitude * math.pi / 180);
      radius += math.sqrt(dx * dx + dy * dy);
    }
    radius /= points.length;
    if (radius <= 0) return const [];
    final scale = (radius + meters) / radius;
    return [
      for (final point in points)
        LatLng(
          center.latitude + (point.latitude - center.latitude) * scale,
          center.longitude + (point.longitude - center.longitude) * scale,
        ),
    ];
  }
}

// ---------------------------------------------------------------------------
// Report tab (prototype screen 6)
// ---------------------------------------------------------------------------

class _ReportTab extends ConsumerWidget {
  const _ReportTab({required this.sessionId});

  final int sessionId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final state = ref
        .watch(fenceValidationDetailControllerProvider(sessionId))
        .value;
    final session = state?.currentSession;
    final report = state?.report;
    if (state == null || session == null) {
      return const Center(
        key: Key('fence-validation-report-loading'),
        child: CircularProgressIndicator(),
      );
    }
    final loadedReport = report;
    if (loadedReport == null ||
        (loadedReport.metrics.isEmpty && loadedReport.events.isEmpty)) {
      return _ReportEmpty(
        title: l10n.fenceValidationReportEmpty,
        hint: l10n.fenceValidationReportEmptyHint,
      );
    }
    final metrics = loadedReport.metrics;
    final ordered = [
      for (final key in validationMetricOrder)
        metrics.where((metric) => metric.key == key).firstOrNull ??
            ValidationMetric(key: key),
    ];
    final events = [...loadedReport.events]
      ..sort((a, b) {
        final left = a.occurredAt?.millisecondsSinceEpoch ?? 0;
        final right = b.occurredAt?.millisecondsSinceEpoch ?? 0;
        return right.compareTo(left);
      });

    return Column(
      children: [
        Expanded(
          child: ListView(
            key: const Key('fence-validation-report-scroll'),
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.lg,
              AppSpacing.md,
              AppSpacing.lg,
              AppSpacing.lg,
            ),
            children: [
              _ConclusionCard(session: session, report: loadedReport),
              const SizedBox(height: AppSpacing.md),
              GridView.count(
                key: const Key('fence-validation-metric-grid'),
                crossAxisCount: 2,
                shrinkWrap: true,
                physics: const NeverScrollableScrollPhysics(),
                mainAxisSpacing: AppSpacing.sm,
                crossAxisSpacing: AppSpacing.sm,
                childAspectRatio: 1.55,
                children: [
                  for (final metric in ordered)
                    MetricCell(
                      key: Key('metric-${metric.key}'),
                      title: validationMetricLabel(l10n, metric.key),
                      value: formatMetricNumber(metric.value),
                      unit: validationUnitSuffix(l10n, metric.unit),
                      threshold: metricThresholdLabel(l10n, metric),
                      tone: metricCellTone(metric),
                    ),
                ],
              ),
              const SizedBox(height: AppSpacing.lg),
              SectionHeader(
                title: l10n.fenceValidationPairingTitle,
                actionLabel: events.length > 10
                    ? l10n.fenceValidationViewAll
                    : l10n.fenceValidationPairingRounds(events.length),
                onAction: events.length > 10
                    ? () => _showAllEvents(context, l10n, events)
                    : null,
              ),
              _PairingTable(events: events),
              const SizedBox(height: AppSpacing.lg),
              _L2ReviewSection(sessionId: sessionId, state: state),
              if (loadedReport.datagenExcluded > 0 ||
                  loadedReport.fromSnapshot) ...[
                const SizedBox(height: AppSpacing.md),
                Text(
                  [
                    if (loadedReport.datagenExcluded > 0)
                      l10n.fenceValidationDatagenExcluded(
                        loadedReport.datagenExcluded,
                      ),
                    if (loadedReport.fromSnapshot)
                      l10n.fenceValidationFromSnapshot,
                  ].join(' · '),
                  style: const TextStyle(
                    fontSize: 9,
                    color: AppColors.textSecondary,
                  ),
                ),
              ],
            ],
          ),
        ),
        BottomDock(
          child: Row(
            children: [
              Expanded(
                child: OutlinedButton.icon(
                  key: const Key('fence-validation-export-csv'),
                  onPressed: state.busy
                      ? null
                      : () => _exportCsv(context, ref, l10n),
                  icon: const Icon(Icons.download_outlined, size: 16),
                  label: Text(l10n.fenceValidationExportCsv),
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
                ),
              ),
              const SizedBox(width: AppSpacing.sm),
              Expanded(
                child: FilledButton.icon(
                  key: const Key('fence-validation-copy-summary'),
                  onPressed: () => _copySummary(context, l10n, loadedReport),
                  icon: const Icon(Icons.copy_all_outlined, size: 16),
                  label: Text(l10n.fenceValidationCopySummary),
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
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }

  Future<void> _exportCsv(
    BuildContext context,
    WidgetRef ref,
    AppLocalizations l10n,
  ) async {
    final result = await ref
        .read(fenceValidationDetailControllerProvider(sessionId).notifier)
        .exportCsv();
    if (!context.mounted) return;
    final messenger = ScaffoldMessenger.of(context);
    if (result.path != null) {
      messenger.showSnackBar(
        SnackBar(content: Text(l10n.fenceValidationExportDone(result.path!))),
      );
    } else {
      messenger.showSnackBar(
        SnackBar(
          content: Text(
            l10n.fenceValidationExportFailed(result.error ?? 'unknown'),
          ),
        ),
      );
    }
  }

  Future<void> _copySummary(
    BuildContext context,
    AppLocalizations l10n,
    ValidationReport report,
  ) async {
    final buffer = StringBuffer()
      ..writeln(
        '${l10n.fenceValidationConclusionTitle}: '
        '${validationConclusionLabel(l10n, report.conclusion)}',
      );
    for (final metric in report.metrics) {
      buffer.writeln(
        '${validationMetricLabel(l10n, metric.key)}: '
        '${formatMetricValue(l10n, metric.key, metric.value, unit: metric.unit)}',
      );
    }
    await Clipboard.setData(ClipboardData(text: buffer.toString()));
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          '${l10n.fenceValidationCopied} · ${l10n.fenceValidationNoPrintHint}',
        ),
      ),
    );
  }

  Future<void> _showAllEvents(
    BuildContext context,
    AppLocalizations l10n,
    List<ValidationEvent> events,
  ) {
    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: AppColors.surfaceAlt,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
      ),
      builder: (sheetContext) => DraggableScrollableSheet(
        expand: false,
        initialChildSize: 0.75,
        maxChildSize: 0.95,
        builder: (context, controller) => Column(
          children: [
            Padding(
              padding: const EdgeInsets.all(AppSpacing.lg),
              child: Row(
                children: [
                  Expanded(
                    child: Text(
                      l10n.fenceValidationPairingTitle,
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
              child: ListView(
                controller: controller,
                padding: const EdgeInsets.fromLTRB(
                  AppSpacing.lg,
                  0,
                  AppSpacing.lg,
                  AppSpacing.xl,
                ),
                children: [_PairingTable(events: events)],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ReportEmpty extends StatelessWidget {
  const _ReportEmpty({required this.title, required this.hint});

  final String title;
  final String hint;

  @override
  Widget build(BuildContext context) {
    return Center(
      key: const Key('fence-validation-report-empty'),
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
                  Icons.insert_chart_outlined,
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

class _ConclusionCard extends StatelessWidget {
  const _ConclusionCard({required this.session, required this.report});

  final ValidationSession session;
  final ValidationReport report;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final conclusion = report.conclusion ?? session.conclusion;
    final tone = validationConclusionColor(conclusion);
    final background = validationConclusionBackground(conclusion);
    final window = report.window;
    final failed = report.failed;
    return Container(
      key: const Key('fence-validation-conclusion'),
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        gradient: LinearGradient(
          colors: [background, AppColors.surfaceAlt],
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
        ),
        borderRadius: AppRadius.lgAll,
        border: Border.all(color: tone.withValues(alpha: 0.35)),
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      validationConclusionLabel(l10n, conclusion),
                      style: TextStyle(
                        fontSize: 26,
                        fontWeight: FontWeight.w900,
                        color: tone,
                        height: 1.05,
                      ),
                    ),
                    const SizedBox(height: 6),
                    Text(
                      '${l10n.fenceValidationControlledRoundsCount(session.controlledRounds)}'
                      ' · ${l10n.fenceValidationNaturalObserved(formatDurationHours(window?.naturalStartedAt ?? session.naturalStartedAt, window?.completedAt ?? session.completedAt))}'
                      ' · ${formatDateRange(window?.startedAt ?? session.startedAt, window?.completedAt ?? session.completedAt)}',
                      style: const TextStyle(
                        fontSize: 9.5,
                        fontWeight: FontWeight.w500,
                        color: AppColors.textSecondary,
                        height: 1.5,
                      ),
                    ),
                  ],
                ),
              ),
              if (failed.isNotEmpty)
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 8,
                    vertical: 3,
                  ),
                  decoration: const BoxDecoration(
                    color: AppColors.danger,
                    borderRadius: AppRadius.pillAll,
                  ),
                  child: Text(
                    l10n.fenceValidationFailedCount(failed.length),
                    style: const TextStyle(
                      fontSize: 9,
                      fontWeight: FontWeight.w800,
                      color: Colors.white,
                    ),
                  ),
                ),
            ],
          ),
          if (report.forced) ...[
            const SizedBox(height: AppSpacing.sm),
            Row(
              children: [
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 7,
                    vertical: 2,
                  ),
                  decoration: BoxDecoration(
                    color: AppColors.warningSoft,
                    borderRadius: AppRadius.smAll,
                    border: Border.all(
                      color: AppColors.warning.withValues(alpha: 0.4),
                    ),
                  ),
                  child: Text(
                    l10n.fenceValidationForcedBadge,
                    style: const TextStyle(
                      fontSize: 9,
                      fontWeight: FontWeight.w800,
                      color: AppColors.warningStrong,
                    ),
                  ),
                ),
              ],
            ),
          ],
          if (failed.isNotEmpty) ...[
            const SizedBox(height: AppSpacing.md),
            for (final item in failed) ...[
              Container(
                width: double.infinity,
                margin: const EdgeInsets.only(bottom: 5),
                padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.sm,
                  vertical: 6,
                ),
                decoration: BoxDecoration(
                  color: Colors.white.withValues(alpha: 0.6),
                  borderRadius: AppRadius.smAll,
                ),
                child: Text(
                  failedMetricLine(l10n, item, report.metric(item.key)),
                  style: const TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w600,
                    color: AppColors.dangerStrong,
                  ),
                ),
              ),
            ],
          ],
          if (report.insufficientReasons.isNotEmpty) ...[
            const SizedBox(height: AppSpacing.sm),
            Text(
              l10n.fenceValidationInsufficientReasons,
              style: const TextStyle(
                fontSize: 9,
                fontWeight: FontWeight.w800,
                color: AppColors.warningStrong,
              ),
            ),
            const SizedBox(height: 2),
            for (final reason in report.insufficientReasons)
              Text(
                '· ${_reasonLabel(l10n, reason)}',
                style: const TextStyle(
                  fontSize: 9.5,
                  color: AppColors.textSecondary,
                  height: 1.5,
                ),
              ),
          ],
        ],
      ),
    );
  }

  String _reasonLabel(AppLocalizations l10n, String reason) {
    return switch (reason) {
      'effectiveExits' => l10n.fenceValidationInsufficientExits,
      'returns' => l10n.fenceValidationInsufficientReturns,
      'naturalReviewCoverage' => l10n.fenceValidationInsufficientReview,
      'hits' => l10n.fenceValidationInsufficientHits,
      _ => reason,
    };
  }
}

class _PairingTable extends StatelessWidget {
  const _PairingTable({required this.events});

  final List<ValidationEvent> events;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    if (events.isEmpty) {
      return Container(
        padding: const EdgeInsets.all(AppSpacing.lg),
        decoration: BoxDecoration(
          color: AppColors.surfaceAlt,
          borderRadius: AppRadius.mdAll,
          border: Border.all(color: AppColors.border),
        ),
        child: Text(
          l10n.fenceValidationPairingEmpty,
          style: const TextStyle(fontSize: 10, color: AppColors.textSecondary),
        ),
      );
    }
    final visible = events.take(10).toList();
    return Container(
      key: const Key('fence-validation-pairing-table'),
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
                _cell(l10n.fenceValidationColTime, 3, header: true),
                _cell(l10n.fenceValidationColTruth, 2, header: true),
                _cell(l10n.fenceValidationColResult, 2, header: true),
                _cell(l10n.fenceValidationColLatency, 2, header: true),
              ],
            ),
          ),
          for (final event in visible)
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
              decoration: const BoxDecoration(
                border: Border(top: BorderSide(color: AppColors.border)),
              ),
              child: Row(
                children: [
                  _cell(formatTime(event.occurredAt), 3),
                  _cell(
                    event.isReturn
                        ? l10n.fenceValidationReturnTruth
                        : l10n.fenceValidationExitTruth,
                    2,
                  ),
                  _cell(
                    _resultLabel(l10n, event).$1,
                    2,
                    color: _resultLabel(l10n, event).$2,
                    bold: true,
                  ),
                  _cell(
                    event.latencySeconds == null
                        ? '—'
                        : '${event.latencySeconds}s',
                    2,
                  ),
                ],
              ),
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
              ? FontWeight.w800
              : FontWeight.w600,
          color:
              color ??
              (header ? AppColors.textSecondary : AppColors.textPrimary),
        ),
      ),
    );
  }

  (String, Color) _resultLabel(AppLocalizations l10n, ValidationEvent event) {
    if (event.isVoid) {
      return (l10n.fenceValidationOutcomeVoid, AppColors.textSecondary);
    }
    if (event.isReturn) {
      return (l10n.fenceValidationOutcomeRecovered, AppColors.infoStrong);
    }
    if (event.isHit) {
      return (l10n.fenceValidationOutcomeHit, AppColors.successStrong);
    }
    if (event.isMiss) {
      return (l10n.fenceValidationOutcomeMiss, AppColors.dangerStrong);
    }
    return (l10n.fenceValidationOutcomePending, AppColors.warningStrong);
  }
}

class _L2ReviewSection extends ConsumerWidget {
  const _L2ReviewSection({required this.sessionId, required this.state});

  final int sessionId;
  final FenceValidationDetailState state;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final alerts = state.alerts;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        SectionHeader(title: l10n.fenceValidationL2Title),
        Text(
          l10n.fenceValidationL2Hint,
          style: const TextStyle(
            fontSize: 9.5,
            color: AppColors.textSecondary,
            height: 1.5,
          ),
        ),
        const SizedBox(height: AppSpacing.sm),
        if (alerts.isEmpty)
          Container(
            key: const Key('fence-validation-l2-empty'),
            width: double.infinity,
            padding: const EdgeInsets.all(AppSpacing.md),
            decoration: BoxDecoration(
              color: AppColors.surfaceAlt,
              borderRadius: AppRadius.mdAll,
              border: Border.all(color: AppColors.border),
            ),
            child: Text(
              l10n.fenceValidationL2Empty,
              style: const TextStyle(
                fontSize: 10,
                color: AppColors.textSecondary,
              ),
            ),
          )
        else
          for (final alert in alerts.take(10)) ...[
            _L2AlertCard(
              sessionId: sessionId,
              alert: alert,
              verdict:
                  state.reviewVerdicts[alert.alertId] ??
                  state.report?.reviewVerdictForAlert(alert.alertId),
            ),
            const SizedBox(height: AppSpacing.sm),
          ],
      ],
    );
  }
}

class _L2AlertCard extends ConsumerWidget {
  const _L2AlertCard({
    required this.sessionId,
    required this.alert,
    required this.verdict,
  });

  final int sessionId;
  final ValidationAlertCandidate alert;
  final String? verdict;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      key: Key('l2-alert-${alert.alertId}'),
      padding: const EdgeInsets.all(AppSpacing.md),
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
              const Icon(
                Icons.notifications_active_outlined,
                size: 13,
                color: AppColors.infoStrong,
              ),
              const SizedBox(width: 4),
              Expanded(
                child: Text(
                  '${alert.type} · ${alert.livestockCode ?? alert.livestockId ?? '—'}',
                  style: const TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w800,
                    color: AppColors.textPrimary,
                  ),
                ),
              ),
              Text(
                formatShortDate(alert.occurredAt),
                style: const TextStyle(
                  fontSize: 9,
                  color: AppColors.textSecondary,
                ),
              ),
            ],
          ),
          if (alert.message != null && alert.message!.isNotEmpty) ...[
            const SizedBox(height: 3),
            Text(
              alert.message!,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                fontSize: 9.5,
                color: AppColors.textSecondary,
              ),
            ),
          ],
          const SizedBox(height: AppSpacing.sm),
          Row(
            children: [
              _VerdictChip(
                key: Key('l2-true-${alert.alertId}'),
                label: l10n.fenceValidationVerdictTrue,
                selected: verdict == 'TRUE',
                color: AppColors.successStrong,
                onTap: () => _review(context, ref, 'TRUE'),
              ),
              const SizedBox(width: 6),
              _VerdictChip(
                key: Key('l2-false-${alert.alertId}'),
                label: l10n.fenceValidationVerdictFalse,
                selected: verdict == 'FALSE',
                color: AppColors.dangerStrong,
                onTap: () => _review(context, ref, 'FALSE'),
              ),
              const SizedBox(width: 6),
              _VerdictChip(
                key: Key('l2-unsure-${alert.alertId}'),
                label: l10n.fenceValidationVerdictUnsure,
                selected: verdict == 'UNSURE',
                color: AppColors.warningStrong,
                onTap: () => _review(context, ref, 'UNSURE'),
              ),
            ],
          ),
        ],
      ),
    );
  }

  Future<void> _review(
    BuildContext context,
    WidgetRef ref,
    String reviewVerdict,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final error = await ref
        .read(fenceValidationDetailControllerProvider(sessionId).notifier)
        .reviewAlert(alertId: alert.alertId, verdict: reviewVerdict);
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(error ?? l10n.fenceValidationReviewSaved)),
    );
  }
}

class _VerdictChip extends StatelessWidget {
  const _VerdictChip({
    super.key,
    required this.label,
    required this.selected,
    required this.color,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final Color color;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: InkWell(
        onTap: onTap,
        borderRadius: AppRadius.smAll,
        child: Container(
          height: 30,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: selected
                ? color.withValues(alpha: 0.14)
                : AppColors.surfaceAlt,
            borderRadius: AppRadius.smAll,
            border: Border.all(
              color: selected ? color : AppColors.border,
              width: selected ? 1.4 : 1,
            ),
          ),
          child: Text(
            label,
            style: TextStyle(
              fontSize: 10,
              fontWeight: selected ? FontWeight.w800 : FontWeight.w600,
              color: selected ? color : AppColors.textSecondary,
            ),
          ),
        ),
      ),
    );
  }
}

String _l3Label(AppLocalizations l10n, String? verdict) {
  return switch (verdict) {
    'DATA_GAP' => l10n.fenceValidationL3DataGap,
    'ALGORITHM' => l10n.fenceValidationL3Algorithm,
    _ => verdict ?? '—',
  };
}

Future<void> _openL3Sheet(
  BuildContext context,
  WidgetRef ref,
  ValidationEvent event,
  FenceValidationDetailState state,
) async {
  final l10n = AppLocalizations.of(context)!;
  final selected = await showModalBottomSheet<String>(
    context: context,
    backgroundColor: AppColors.surfaceAlt,
    shape: const RoundedRectangleBorder(
      borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
    ),
    builder: (sheetContext) => SafeArea(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              l10n.fenceValidationL3Title,
              style: const TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.w800,
                color: AppColors.textPrimary,
              ),
            ),
            const SizedBox(height: 4),
            Text(
              l10n.fenceValidationL3Desc,
              style: const TextStyle(
                fontSize: 11,
                color: AppColors.textSecondary,
                height: 1.5,
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            _L3Option(
              key: const Key('l3-option-data-gap'),
              title: l10n.fenceValidationL3DataGap,
              subtitle: 'DATA_GAP',
              selected: event.l3Verdict == 'DATA_GAP',
              onTap: () => Navigator.of(sheetContext).pop('DATA_GAP'),
            ),
            const SizedBox(height: AppSpacing.sm),
            _L3Option(
              key: const Key('l3-option-algorithm'),
              title: l10n.fenceValidationL3Algorithm,
              subtitle: 'ALGORITHM',
              selected: event.l3Verdict == 'ALGORITHM',
              onTap: () => Navigator.of(sheetContext).pop('ALGORITHM'),
            ),
            const SizedBox(height: AppSpacing.sm),
            Align(
              alignment: Alignment.centerRight,
              child: TextButton(
                onPressed: () => Navigator.of(sheetContext).pop(),
                child: Text(l10n.fenceValidationCancel),
              ),
            ),
          ],
        ),
      ),
    ),
  );
  if (selected == null || !context.mounted) return;
  final error = await ref
      .read(
        fenceValidationDetailControllerProvider(
          state.currentSession!.id,
        ).notifier,
      )
      .reviewL3(eventId: event.id, l3Verdict: selected);
  if (!context.mounted) return;
  ScaffoldMessenger.of(context).showSnackBar(
    SnackBar(
      content: Text(
        error == null
            ? l10n.fenceValidationL3Saved(_l3Label(l10n, selected))
            : l10n.fenceValidationActionFailed(error),
      ),
    ),
  );
}

class _L3Option extends StatelessWidget {
  const _L3Option({
    super.key,
    required this.title,
    required this.subtitle,
    required this.selected,
    required this.onTap,
  });

  final String title;
  final String subtitle;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: AppRadius.mdAll,
      child: Container(
        width: double.infinity,
        padding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.md,
          vertical: 10,
        ),
        decoration: BoxDecoration(
          color: selected ? AppColors.primarySoft : AppColors.surfaceAlt,
          borderRadius: AppRadius.mdAll,
          border: Border.all(
            color: selected ? AppColors.primary : AppColors.border,
            width: selected ? 1.4 : 1,
          ),
        ),
        child: Row(
          children: [
            Expanded(
              child: Text(
                title,
                style: const TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w700,
                  color: AppColors.textPrimary,
                ),
              ),
            ),
            Text(
              subtitle,
              style: const TextStyle(
                fontSize: 9,
                color: AppColors.textSecondary,
              ),
            ),
            if (selected) ...[
              const SizedBox(width: 6),
              const Icon(Icons.check, size: 14, color: AppColors.primary),
            ],
          ],
        ),
      ),
    );
  }
}
