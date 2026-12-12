import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/permissions/role_permission.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/alerts/data/alerts_api_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alerts_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/estrus_feedback_actions.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/fence_phase_style.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

Future<void> showAlertWorkbenchDetailSheet(
  BuildContext context, {
  required WorkbenchItem item,
  required UserRole role,
  required Future<void> Function(WorkbenchItem item) onMarkRead,
  required Future<void> Function(WorkbenchItem item) onDismiss,
  required void Function(String route) onNavigate,
  required void Function(WorkbenchItem item) onTrajectory,
  void Function(WorkbenchItem item)? onMarkSource,
  Future<AlertFeedbackResult> Function(String alertId,
      {required bool confirmed})? onEstrusFeedback,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (_) => AlertWorkbenchDetailSheet(
      item: item,
      role: role,
      onMarkRead: onMarkRead,
      onDismiss: onDismiss,
      onNavigate: onNavigate,
      onTrajectory: onTrajectory,
      onMarkSource: onMarkSource,
      onEstrusFeedback: onEstrusFeedback,
    ),
  );
}

class AlertWorkbenchDetailSheet extends StatelessWidget {
  const AlertWorkbenchDetailSheet({
    super.key,
    required this.item,
    required this.role,
    required this.onMarkRead,
    required this.onDismiss,
    required this.onNavigate,
    required this.onTrajectory,
    this.onMarkSource,
    this.onEstrusFeedback,
  });

  final WorkbenchItem item;
  final UserRole role;
  final Future<void> Function(WorkbenchItem item) onMarkRead;
  final Future<void> Function(WorkbenchItem item) onDismiss;
  final void Function(String route) onNavigate;
  final void Function(WorkbenchItem item) onTrajectory;

  /// "Mark as source" quick action for EPIDEMIC livestock items (epidemic
  /// spec §5.2 entry ③, prototype P5). Null hides the trigger.
  final void Function(WorkbenchItem item)? onMarkSource;

  /// NIX-286: estrus confirm/reject submission for ESTRUS items. Null hides
  /// the trigger (host resolves the farm id and data refresh).
  final Future<AlertFeedbackResult> Function(String alertId,
      {required bool confirmed})? onEstrusFeedback;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final accent = _accent();
    return Container(
      constraints: BoxConstraints(
        maxHeight: MediaQuery.of(context).size.height * 0.88,
      ),
      decoration: const BoxDecoration(
        color: AppColors.surface,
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
          Stack(
            children: [
              Column(
                children: [
                  const SizedBox(height: 8),
                  Container(
                    width: 32,
                    height: 3,
                    decoration: BoxDecoration(
                      color: AppColors.border,
                      borderRadius: BorderRadius.circular(2),
                    ),
                  ),
                ],
              ),
              Positioned(
                top: 7,
                right: 10,
                child: _CloseButton(onTap: () => Navigator.of(context).pop()),
              ),
            ],
          ),
          Flexible(
            child: SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(10, 6, 10, 56),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  _Hero(item: item, accent: accent),
                  const SizedBox(height: 8),
                  _Verdict(item: item),
                  const SizedBox(height: 8),
                  _Section(
                    title: l10n.workbenchKeyMetrics,
                    trailing: _time(item.occurredAt),
                    child: _Metrics(item: item),
                  ),
                  const SizedBox(height: 8),
                  _Section(
                    title: l10n.workbenchEvidence,
                    count: item.reasons.length,
                    trailing: l10n.workbenchTechnicalEvidence,
                    child: Column(
                      children: [
                        for (var i = 0; i < item.reasons.length; i++)
                          _EvidenceRow(
                            reason: item.reasons[i],
                            showTopBorder: i > 0,
                          ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 8),
                  _Section(
                    title: l10n.workbenchLifecycle,
                    child: _Lifecycle(item: item),
                  ),
                ],
              ),
            ),
          ),
          _ActionBar(
            item: item,
            role: role,
            onEstrusFeedback: onEstrusFeedback,
            onMarkRead: (target) async {
              await onMarkRead(item);
              if (context.mounted) Navigator.of(context).pop();
            },
            onDismiss: (target) async {
              await onDismiss(item);
              if (context.mounted) Navigator.of(context).pop();
            },
            onNavigate: onNavigate,
            onTrajectory: onTrajectory,
            onMarkSource: onMarkSource,
          ),
        ],
      ),
    );
  }

  Color _accent() => switch (item.bucket) {
    'immediate' => AppColors.danger,
    'field' => AppColors.warning,
    'observe' => AppColors.info,
    _ => AppColors.success,
  };

  String _time(DateTime? value) {
    if (value == null) return '-';
    final local = value.toLocal();
    return '${local.hour.toString().padLeft(2, '0')}:${local.minute.toString().padLeft(2, '0')}';
  }
}

class _CloseButton extends StatelessWidget {
  const _CloseButton({required this.onTap});
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: AppColors.surfaceAlt,
      shape: const CircleBorder(side: BorderSide(color: AppColors.border)),
      child: InkWell(
        customBorder: const CircleBorder(),
        onTap: onTap,
        child: const SizedBox(
          width: 22,
          height: 22,
          child: Icon(Icons.close, size: 12, color: AppColors.textSecondary),
        ),
      ),
    );
  }
}

class _Hero extends StatelessWidget {
  const _Hero({required this.item, required this.accent});

  final WorkbenchItem item;
  final Color accent;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      padding: const EdgeInsets.fromLTRB(10, 8, 30, 10),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Container(
                width: 34,
                height: 34,
                decoration: BoxDecoration(
                  color: accent.withValues(alpha: 0.11),
                  borderRadius: BorderRadius.circular(11),
                ),
                child: Icon(_icon, size: 16, color: accent),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      _kindLabel(l10n),
                      style: const TextStyle(
                        fontSize: 7.5,
                        fontWeight: FontWeight.w900,
                        color: AppColors.textSecondary,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      item.title,
                      maxLines: 4,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 15,
                        fontWeight: FontWeight.w900,
                        height: 1.15,
                      ),
                    ),
                    const SizedBox(height: 3),
                    Text(
                      '${item.asset.name}${item.asset.subtitle.isEmpty ? '' : ' · ${item.asset.subtitle}'}',
                      style: const TextStyle(
                        fontSize: 8,
                        color: AppColors.textSecondary,
                      ),
                    ),
                    if (item.phase != null) ...[
                      const SizedBox(height: 4),
                      Wrap(
                        spacing: 4,
                        runSpacing: 3,
                        children: [
                          _phaseTag(
                            FencePhaseStyle.label(l10n, item.phase),
                            FencePhaseStyle.color(item.phase, item.severity),
                          ),
                          if (item.phaseConfidence != null)
                            _phaseTag(
                              FencePhaseStyle.confidenceLabel(
                                  l10n, item.phaseConfidence),
                              FencePhaseStyle.confidenceColors(
                                      item.phaseConfidence)
                                  .$2,
                            ),
                          if (item.isRebased)
                            _phaseTag(
                              l10n.alertFenceRebasedTag,
                              AppColors.textSecondary,
                            ),
                          if (FencePhaseStyle.distanceLabel(
                                  l10n, item.signedDistanceM) !=
                              null)
                            Text(
                              FencePhaseStyle.distanceLabel(
                                  l10n, item.signedDistanceM)!,
                              style: const TextStyle(
                                fontSize: 8,
                                color: AppColors.textSecondary,
                              ),
                            ),
                        ],
                      ),
                    ],
                  ],
                ),
              ),
              Column(
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 7,
                      vertical: 3,
                    ),
                    decoration: BoxDecoration(
                      color: accent,
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Text(
                      _bucketLabel(l10n),
                      style: const TextStyle(
                        fontSize: 8,
                        fontWeight: FontWeight.w900,
                        color: Colors.white,
                      ),
                    ),
                  ),
                  const SizedBox(height: 3),
                  Text(
                    item.unread
                        ? l10n.workbenchUnread
                        : _severityLabel(l10n, item.severity),
                    style: const TextStyle(
                      fontSize: 7.5,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ],
              ),
            ],
          ),
          const SizedBox(height: 8),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 5),
            decoration: BoxDecoration(
              color: AppColors.surface,
              borderRadius: BorderRadius.circular(8),
              border: Border.all(
                color: AppColors.border.withValues(alpha: 0.6),
              ),
            ),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  l10n.workbenchNow,
                  style: const TextStyle(
                    fontSize: 7.5,
                    fontWeight: FontWeight.w900,
                    color: AppColors.textSecondary,
                  ),
                ),
                const SizedBox(width: 6),
                Expanded(
                  child: Text(
                    item.reasons.firstOrNull?.message ?? item.title,
                    style: const TextStyle(
                      fontSize: 9,
                      height: 1.35,
                      color: AppColors.textPrimary,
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

  Widget _phaseTag(String label, Color color) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 2),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.1),
        borderRadius: BorderRadius.circular(5),
      ),
      child: Text(
        label,
        style: TextStyle(
          fontSize: 7.5,
          fontWeight: FontWeight.w900,
          color: color,
        ),
      ),
    );
  }

  IconData get _icon => switch (item.asset.kind) {
    'fence' => Icons.fence,
    'device' => Icons.sensors,
    'herd' => Icons.shield_outlined,
    'livestock' => Icons.pets,
    _ => Icons.notifications,
  };

  String _kindLabel(AppLocalizations l10n) => switch (item.asset.kind) {
    'fence' => l10n.workbenchFence,
    'device' => l10n.workbenchDevice,
    'herd' => l10n.workbenchHerd,
    _ => l10n.workbenchLivestock,
  };

  String _bucketLabel(AppLocalizations l10n) => switch (item.bucket) {
    'immediate' => l10n.workbenchImmediate,
    'field' => l10n.workbenchField,
    'observe' => l10n.workbenchObserve,
    _ => l10n.workbenchResolved,
  };
}

class _Verdict extends StatelessWidget {
  const _Verdict({required this.item});

  final WorkbenchItem item;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(11),
      decoration: BoxDecoration(
        gradient: const LinearGradient(
          colors: [AppColors.primaryDark, AppColors.primary],
        ),
        borderRadius: BorderRadius.circular(12),
        boxShadow: const [
          BoxShadow(
            color: Color.fromRGBO(36, 79, 45, 0.16),
            blurRadius: 8,
            offset: Offset(0, 2),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            l10n.workbenchNextStep,
            style: TextStyle(
              fontSize: 7.5,
              fontWeight: FontWeight.w900,
              color: Colors.white.withValues(alpha: 0.72),
            ),
          ),
          const SizedBox(height: 3),
          Text(
            _recommendation(l10n),
            style: const TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w900,
              color: Colors.white,
            ),
          ),
          const SizedBox(height: 4),
          Text(
            item.reasons.firstOrNull?.message ?? item.subtitle,
            style: TextStyle(
              fontSize: 8.5,
              height: 1.35,
              color: Colors.white.withValues(alpha: 0.86),
            ),
          ),
        ],
      ),
    );
  }

  String _recommendation(AppLocalizations l10n) {
    if (item.bucket == 'resolved') return l10n.workbenchRecommendResolved;
    return switch (item.asset.kind) {
      'fence' => l10n.workbenchRecommendFence,
      'device' => l10n.workbenchRecommendDevice,
      'herd' => l10n.workbenchRecommendHerd,
      _ => l10n.workbenchRecommendLivestock,
    };
  }
}

class _Section extends StatelessWidget {
  const _Section({
    required this.title,
    required this.child,
    this.count,
    this.trailing,
  });

  final String title;
  final Widget child;
  final int? count;
  final String? trailing;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(9),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Text(
                title,
                style: const TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w900,
                ),
              ),
              if (count != null) ...[
                const SizedBox(width: 4),
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 4,
                    vertical: 1,
                  ),
                  decoration: BoxDecoration(
                    color: AppColors.primarySoft,
                    borderRadius: BorderRadius.circular(7),
                  ),
                  child: Text(
                    '$count',
                    style: const TextStyle(
                      fontSize: 7.5,
                      fontWeight: FontWeight.w900,
                      color: AppColors.primaryDark,
                    ),
                  ),
                ),
              ],
              if (trailing != null) ...[
                const Spacer(),
                Text(
                  trailing!,
                  style: const TextStyle(
                    fontSize: 7.5,
                    color: AppColors.textSecondary,
                  ),
                ),
              ],
            ],
          ),
          const SizedBox(height: 5),
          child,
        ],
      ),
    );
  }
}

class _Metrics extends StatelessWidget {
  const _Metrics({required this.item});

  final WorkbenchItem item;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final metrics = [
      (
        l10n.workbenchAffected,
        item.reasons.length.toString(),
        '',
        item.bucket == 'immediate' ? AppColors.danger : AppColors.textPrimary,
      ),
      (
        l10n.workbenchSeverity,
        _severityLabel(l10n, item.severity),
        '',
        item.severity == 'CRITICAL'
            ? AppColors.danger
            : item.severity == 'WARNING'
            ? AppColors.warning
            : AppColors.textPrimary,
      ),
      (
        item.ai == null ? l10n.workbenchFirstReport : l10n.workbenchAiScore,
        item.ai == null
            ? _date(item.occurredAt)
            : item.ai!.score.toStringAsFixed(2),
        '',
        item.ai == null ? AppColors.textPrimary : AppColors.info,
      ),
    ];
    return Row(
      children: [
        for (var i = 0; i < metrics.length; i++) ...[
          if (i > 0) const SizedBox(width: 5),
          Expanded(
            child: Container(
              padding: const EdgeInsets.all(6),
              decoration: BoxDecoration(
                color: AppColors.surface,
                borderRadius: BorderRadius.circular(8),
                border: Border.all(
                  color: AppColors.border.withValues(alpha: 0.5),
                ),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    metrics[i].$1,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 7.5,
                      fontWeight: FontWeight.w800,
                      color: AppColors.textSecondary,
                    ),
                  ),
                  const SizedBox(height: 2),
                  Text(
                    metrics[i].$2,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w900,
                      color: metrics[i].$4,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ],
    );
  }

  String _date(DateTime? value) {
    if (value == null) return '-';
    final local = value.toLocal();
    return '${local.month.toString().padLeft(2, '0')}/${local.day.toString().padLeft(2, '0')}';
  }
}

class _EvidenceRow extends StatelessWidget {
  const _EvidenceRow({required this.reason, required this.showTopBorder});

  final WorkbenchReason reason;
  final bool showTopBorder;

  @override
  Widget build(BuildContext context) {
    final color = switch (reason.severity) {
      'CRITICAL' => AppColors.danger,
      'WARNING' => AppColors.warning,
      _ => AppColors.info,
    };
    return Container(
      padding: const EdgeInsets.symmetric(vertical: 6),
      decoration: showTopBorder
          ? const BoxDecoration(
              border: Border(top: BorderSide(color: Color(0xFFF0ECE1))),
            )
          : null,
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 5,
            height: 5,
            margin: const EdgeInsets.only(top: 4),
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          ),
          const SizedBox(width: 6),
          Expanded(
            child: Text(
              reason.message,
              style: const TextStyle(
                fontSize: 9,
                height: 1.35,
                color: AppColors.textPrimary,
              ),
            ),
          ),
          if (reason.occurredAt != null)
            Text(
              _time(reason.occurredAt!),
              style: const TextStyle(
                fontSize: 7.5,
                color: AppColors.textSecondary,
              ),
            ),
        ],
      ),
    );
  }

  String _time(DateTime value) {
    final local = value.toLocal();
    return '${local.month.toString().padLeft(2, '0')}-${local.day.toString().padLeft(2, '0')}';
  }
}

class _Lifecycle extends StatelessWidget {
  const _Lifecycle({required this.item});

  final WorkbenchItem item;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final current = item.isResolved
        ? (item.resolvedType ?? l10n.ranchAlertStatusAutoResolved)
        : l10n.ranchAlertStatusActive;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _step(
          l10n.alertDetailTimelineTriggered,
          _date(item.occurredAt),
          AppColors.info,
        ),
        _step(
          current,
          '',
          item.isResolved ? AppColors.success : AppColors.danger,
          currentStep: true,
        ),
        if (item.resolvedAt != null)
          _step(
            l10n.workbenchResolvedAt,
            _date(item.resolvedAt),
            AppColors.success,
          ),
      ],
    );
  }

  Widget _step(
    String title,
    String time,
    Color color, {
    bool currentStep = false,
  }) {
    // The current-step highlight used a negative left margin (-6) to overhang
    // the timeline gutter — but Container asserts non-negative margins, which
    // crashed every debug-mode open of this sheet (and every widget test that
    // pumps it). A -6 Transform.translate on a zero-margin container keeps the
    // dot/text geometry identical (box shifted 6 left, padding pushes content
    // back); only the chip's right edge ends 6px short of the original.
    final chip = Container(
      padding: EdgeInsets.symmetric(
        vertical: 5,
        horizontal: currentStep ? 6 : 0,
      ),
      decoration: currentStep
          ? BoxDecoration(
              color: AppColors.surface,
              borderRadius: BorderRadius.circular(7),
            )
          : null,
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 5,
            height: 5,
            margin: const EdgeInsets.only(top: 4),
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          ),
          const SizedBox(width: 7),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  style: TextStyle(
                    fontSize: 8,
                    fontWeight: FontWeight.w900,
                    color: currentStep ? color : AppColors.textPrimary,
                  ),
                ),
                if (time.isNotEmpty)
                  Text(
                    time,
                    style: const TextStyle(
                      fontSize: 7.5,
                      color: AppColors.textSecondary,
                    ),
                  ),
              ],
            ),
          ),
        ],
      ),
    );
    return currentStep
        ? Transform.translate(offset: const Offset(-6, 0), child: chip)
        : chip;
  }

  String _date(DateTime? value) {
    if (value == null) return '-';
    final local = value.toLocal();
    return '${local.month.toString().padLeft(2, '0')}-${local.day.toString().padLeft(2, '0')} '
        '${local.hour.toString().padLeft(2, '0')}:${local.minute.toString().padLeft(2, '0')}';
  }
}

class _ActionBar extends StatelessWidget {
  const _ActionBar({
    required this.item,
    required this.role,
    required this.onMarkRead,
    required this.onDismiss,
    required this.onNavigate,
    required this.onTrajectory,
    this.onMarkSource,
    this.onEstrusFeedback,
  });

  final WorkbenchItem item;
  final UserRole role;
  final Future<void> Function(WorkbenchItem item) onMarkRead;
  final Future<void> Function(WorkbenchItem item) onDismiss;
  final void Function(String route) onNavigate;
  final void Function(WorkbenchItem item) onTrajectory;
  final void Function(WorkbenchItem item)? onMarkSource;
  final Future<AlertFeedbackResult> Function(String alertId,
      {required bool confirmed})? onEstrusFeedback;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final canDismiss = RolePermission.canHandleAlert(role) && !item.isResolved;
    final (primaryLabel, primaryRoute) = _primaryAction(context);
    final showMarkSource = onMarkSource != null && item.canMarkDiseasedSource;
    // Estrus confirm/reject (NIX-286): shown under the same visibility
    // condition as the dismiss button (active items only), enabled under the
    // same permission gate (canHandleAlert) that disables dismiss.
    final estrusAlertId = item.estrusAlertId;
    final showEstrusFeedback =
        onEstrusFeedback != null && item.isEstrus && !item.isResolved;
    final feedbackAlertId =
        item.reasons.isEmpty ? null : item.reasons.first.alertId;
    return Container(
      padding: const EdgeInsets.fromLTRB(10, 7, 10, 10),
      decoration: const BoxDecoration(
        color: Colors.white,
        border: Border(top: BorderSide(color: AppColors.border)),
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (feedbackAlertId != null) ...[
            Row(
              children: [
                Expanded(
                  child: _feedbackButton(
                    context,
                    key: Key('alert-feedback-true-${item.id}'),
                    label: l10n.alertFeedbackTrue,
                    color: AppColors.successSoft,
                    foreground: AppColors.successStrong,
                    alertId: feedbackAlertId,
                    verdict: 'TRUE',
                  ),
                ),
                const SizedBox(width: 5),
                Expanded(
                  child: _feedbackButton(
                    context,
                    key: Key('alert-feedback-false-${item.id}'),
                    label: l10n.alertFeedbackFalse,
                    color: AppColors.dangerSoft,
                    foreground: AppColors.danger,
                    alertId: feedbackAlertId,
                    verdict: 'FALSE',
                  ),
                ),
                const SizedBox(width: 5),
                Expanded(
                  child: _feedbackButton(
                    context,
                    key: Key('alert-feedback-unsure-${item.id}'),
                    label: l10n.alertFeedbackUnsure,
                    color: AppColors.surfaceMuted,
                    foreground: AppColors.textSecondary,
                    alertId: feedbackAlertId,
                    verdict: 'UNSURE',
                  ),
                ),
              ],
            ),
            const SizedBox(height: 5),
          ],
          // Estrus confirm/reject quick actions (NIX-286): full-width pair
          // above the regular row, same slot as the mark-as-source trigger.
          if (showEstrusFeedback && estrusAlertId != null) ...[
            EstrusFeedbackActions(
              alertId: estrusAlertId,
              onSubmit: onEstrusFeedback!,
              enabled: canDismiss,
            ),
            const SizedBox(height: 5),
          ],
          // Mark-as-source quick action (prototype P5): full-width small
          // danger-solid button above the regular row. It pops this detail
          // sheet first so the mark sheet never stacks on another modal.
          if (showMarkSource) ...[
            SizedBox(
              key: Key('alert-mark-source-${item.id}'),
              width: double.infinity,
              height: 32,
              child: TextButton(
                onPressed: () {
                  Navigator.of(context).pop();
                  onMarkSource!(item);
                },
                style: TextButton.styleFrom(
                  backgroundColor: AppColors.danger,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(9),
                  ),
                ),
                child: Text(
                  l10n.alertsMarkAsSource,
                  style: const TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w900,
                    color: Colors.white,
                  ),
                ),
              ),
            ),
            const SizedBox(height: 5),
          ],
          Row(
            children: [
              // #100: only render the primary action when a route exists —
              // a disabled dead button that promises a page never reached is
              // worse than no button at all.
              if (primaryRoute != null) ...[
                Expanded(
                  flex: 3,
                  child: _button(
                    context,
                    key: Key('alert-primary-action-${item.id}'),
                    label: primaryLabel,
                    color: AppColors.primary,
                    foreground: Colors.white,
                    onTap: () {
                      // #105: pop the bottom sheet first so the target page
                      // is not stacked under a lingering modal and the
                      // back chain stays intact (mirrors the trajectory
                      // button below).
                      Navigator.of(context).pop();
                      onNavigate(primaryRoute);
                    },
                  ),
                ),
              ],
              if (_canTrajectory) ...[
                const SizedBox(width: 5),
                Expanded(
                  flex: 2,
                  child: _button(
                    context,
                    label: l10n.workbenchActionTrajectory,
                    color: AppColors.surfaceAlt,
                    foreground: AppColors.textPrimary,
                    border: true,
                    onTap: () {
                      Navigator.of(context).pop();
                      onTrajectory(item);
                    },
                  ),
                ),
              ],
              if (!item.isResolved) ...[
                const SizedBox(width: 5),
                Expanded(
                  flex: 2,
                  child: _button(
                    context,
                    label: l10n.workbenchActionMarkRead,
                    color: AppColors.surfaceAlt,
                    foreground: AppColors.textPrimary,
                    border: true,
                    onTap: item.unread ? () => onMarkRead(item) : null,
                  ),
                ),
                const SizedBox(width: 5),
                Expanded(
                  flex: 2,
                  child: _button(
                    context,
                    label: l10n.workbenchActionProcess,
                    color: AppColors.danger,
                    foreground: Colors.white,
                    onTap: canDismiss ? () => onDismiss(item) : null,
                  ),
                ),
              ],
            ],
          ),
        ],
      ),
    );
  }

  Widget _feedbackButton(
    BuildContext context, {
    Key? key,
    required String label,
    required Color color,
    required Color foreground,
    required String alertId,
    required String verdict,
  }) {
    return SizedBox(
      key: key,
      height: 32,
      child: TextButton(
        onPressed: () async {
          final l10n = AppLocalizations.of(context)!;
          try {
            await const AlertsApiRepository().submitFeedback(alertId, verdict);
            if (context.mounted) {
              ScaffoldMessenger.of(context).showSnackBar(
                SnackBar(content: Text(l10n.alertFeedbackSubmitted)),
              );
            }
          } catch (error) {
            if (context.mounted) {
              ScaffoldMessenger.of(context).showSnackBar(
                SnackBar(content: Text(userFacingErrorMessage(error, l10n))),
              );
            }
          }
        },
        style: TextButton.styleFrom(
          backgroundColor: color,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(9),
          ),
        ),
        child: Text(
          label,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: TextStyle(
            fontSize: 9,
            fontWeight: FontWeight.w900,
            color: foreground,
          ),
        ),
      ),
    );
  }

  Widget _button(
    BuildContext context, {
    Key? key,
    required String label,
    required Color color,
    required Color foreground,
    required VoidCallback? onTap,
    bool border = false,
  }) {
    return SizedBox(
      key: key,
      height: 32,
      child: TextButton(
        onPressed: onTap,
        style: TextButton.styleFrom(
          backgroundColor: color,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(9),
            side: border
                ? const BorderSide(color: AppColors.border)
                : BorderSide.none,
          ),
        ),
        child: Text(
          label,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: TextStyle(
            fontSize: 9,
            fontWeight: FontWeight.w900,
            color: foreground,
          ),
        ),
      ),
    );
  }

  bool get _canTrajectory =>
      item.asset.kind == 'livestock' &&
      item.reasons.any(
        (reason) =>
            reason.type != 'DEVICE_TAMPER' &&
            reason.type != 'DEVICE_LOW_BATTERY' &&
            reason.type != 'DEVICE_OFFLINE',
      );

  (String, String?) _primaryAction(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    // Resolved rows used to force the livestock label while their route was
    // null for every other asset kind, leaving a disabled button whose text
    // promised a page that never opened (GitLab #34). Label and route now
    // always come from the same kind switch.
    return switch (item.asset.kind) {
      'fence' => (
        l10n.workbenchActionMap,
        '${AppRoute.ranch.path}?tab=fence&fenceId=${item.asset.id}',
      ),
      'device' => (
        l10n.workbenchActionDevice,
        '/devices/${item.asset.id}',
      ),
      'herd' => (l10n.livestockListTitle, AppRoute.livestockList.path),
      _ => (
        l10n.workbenchActionLivestock,
        '/livestock/${item.asset.id}?section=health',
      ),
    };
  }
}

/// Localized severity name (NIX-400 follow-up: the workbench sheet leaked the
/// raw backend enum — legacy alert_detail_sheet already had this mapping,
/// mirror it here; unknown values fall back to the raw string). File-level so
/// both the sheet class and _Hero can use it.
String _severityLabel(AppLocalizations l10n, String severity) {
  return switch (severity) {
    'CRITICAL' => l10n.alertSeverityCritical,
    'WARNING' => l10n.alertSeverityWarning,
    'INFO' => l10n.alertSeverityInfo,
    _ => severity,
  };
}
