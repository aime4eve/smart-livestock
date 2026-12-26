import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/permissions/role_permission.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/widgets/auto_refresh_listener.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/data/alerts_api_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alerts_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alert_workbench_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_batch_bar.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_workbench_detail_sheet.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_workbench_view.dart';
import 'package:hkt_livestock_agentic/features/epidemic/presentation/widgets/mark_diseased_alert_entry.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/widgets/trajectory_sheet.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';

class AlertsPage extends ConsumerStatefulWidget {
  const AlertsPage({
    super.key,
    required this.role,
    this.bucket,
    this.asset,
    this.category,
    this.fenceId,
    this.source,
    this.types,
  });

  final UserRole role;
  final String? bucket;
  final String? asset;
  final String? category;
  final String? fenceId;
  final String? source;

  /// Comma-separated backend alert type filter (plan T10): deep links such
  /// as the presence entry (`?source=presence&types=RETURN_HOME,OUTLIER`)
  /// scope the workbench list to the given types. Null/empty = no filtering.
  final String? types;

  @override
  ConsumerState<AlertsPage> createState() => _AlertsPageState();
}

class _AlertsPageState extends ConsumerState<AlertsPage> {
  bool _batchMode = false;
  bool _detailOpen = false;
  bool _loadingMore = false;
  final Set<String> _selectedItemIds = {};

  bool get _refreshPaused => _batchMode || _detailOpen;

  Set<String> get _initialAsset {
    if (widget.asset == 'health') return {'livestock', 'herd'};
    if (widget.asset != null && widget.asset!.isNotEmpty) {
      return {widget.asset!};
    }
    final mapped = switch (widget.category) {
      'fence' => {'fence'},
      'health' => {'livestock', 'herd'},
      'device' => {'device'},
      _ => <String>{},
    };
    return mapped.isEmpty ? {'all'} : mapped;
  }

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      ref
          .read(alertWorkbenchControllerProvider.notifier)
          .setFilters(
            bucket: widget.bucket ?? 'all',
            asset: _initialAsset,
            fenceId: widget.fenceId,
            types: widget.types,
          );
      // #77: opening the alert center forces a silent refresh of the
      // /alerts/summary badge counters, so the ranch badges realign with the
      // list instead of lingering on the last poll (10s Redis cache window
      // on /alerts/summary previously left badge and list inconsistent).
      ref.read(alertSummaryControllerProvider.notifier).silentRefresh();
      // Ranch tab snapshot provider is autoDispose; invalidating makes the
      // next ranch visit rebuild from a fresh fetch too.
      ref.invalidate(ranchAlertWorkbenchProvider);
    });
  }

  @override
  void didUpdateWidget(covariant AlertsPage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.bucket != widget.bucket ||
        oldWidget.asset != widget.asset ||
        oldWidget.category != widget.category ||
        oldWidget.fenceId != widget.fenceId ||
        oldWidget.types != widget.types) {
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (!mounted) return;
        ref
            .read(alertWorkbenchControllerProvider.notifier)
            .setFilters(
              bucket: widget.bucket ?? 'all',
              asset: _initialAsset,
              fenceId: widget.fenceId,
              types: widget.types,
            );
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final asyncData = ref.watch(alertWorkbenchControllerProvider);
    final controller = ref.read(alertWorkbenchControllerProvider.notifier);
    // Summary row source (plan T10): the /alerts/summary current-alert and
    // unread counters, NOT the aggregated workbench bucket rows.
    final summary = ref.watch(alertSummaryControllerProvider).value;
    // Mark-as-source is a manager action (spec §5.4): non-manager roles get
    // no trigger at all.
    final markSourceHandler = isEpidemicManagerRole(widget.role)
        ? _markDiseasedFromAlert
        : null;

    return Scaffold(
      key: const Key('page-alerts'),
      backgroundColor: AppColors.surface,
      appBar: _appBar(context, l10n),
      body: AutoRefreshListener(
        interval: const Duration(seconds: 30),
        onTick: () {
          if (_refreshPaused) return;
          ref.read(alertWorkbenchControllerProvider.notifier).silentRefresh();
        },
        child: asyncData.when(
          data: (data) => RefreshIndicator(
            onRefresh: controller.refresh,
            child: AlertWorkbenchView(
              data: data,
              summary: summary,
              selectedBucket: controller.bucket,
              selectedAsset: controller.asset,
              onBucket: (bucket) => controller.setFilters(
                bucket: bucket,
                asset: controller.asset,
                fenceId: controller.fenceId,
                types: controller.types,
              ),
              onAsset: (asset) => controller.setFilters(
                bucket: controller.bucket,
                asset: asset,
                fenceId: controller.fenceId,
                types: controller.types,
              ),
              onItem: (item) => _openDetail(context, item),
              onLoadMore: _loadMore,
              onRanking: () => showAiRankingSheet(context, data.items),
              loadingMore: _loadingMore,
              batchMode: _batchMode,
              selectedAlertIds: _selectedItemIds,
              onToggleSelection: _toggleSelection,
              source: widget.source,
              onMarkSource: markSourceHandler,
            ),
          ),
          loading: () => const Center(child: CircularProgressIndicator()),
          error: (error, _) => Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 24),
                  child: Text(
                    userFacingErrorMessage(error, l10n),
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 10,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ),
                const SizedBox(height: AppSpacing.md),
                TextButton(
                  onPressed: controller.refresh,
                  child: Text(l10n.commonRetry),
                ),
              ],
            ),
          ),
        ),
      ),
      bottomNavigationBar: _batchMode ? _batchBar(context) : null,
    );
  }

  PreferredSizeWidget _appBar(BuildContext context, AppLocalizations l10n) {
    if (_batchMode) {
      final allIds =
          ref
              .read(alertWorkbenchControllerProvider)
              .value
              ?.items
              .map((item) => item.id)
              .toSet() ??
          <String>{};
      return AppBar(
        backgroundColor: AppColors.primaryDark,
        foregroundColor: Colors.white,
        leading: IconButton(
          icon: const Icon(Icons.close, size: 18),
          onPressed: _exitBatchMode,
        ),
        title: Text(
          '${l10n.alertBatchTitle} (${_selectedItemIds.length})',
          style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w700),
        ),
        actions: [
          TextButton(
            onPressed: () => setState(() {
              if (_selectedItemIds.length == allIds.length) {
                _selectedItemIds.clear();
              } else {
                _selectedItemIds
                  ..clear()
                  ..addAll(allIds);
              }
            }),
            child: Text(
              l10n.alertBatchSelectAll,
              style: const TextStyle(fontSize: 10, color: Colors.white),
            ),
          ),
        ],
      );
    }

    return AppBar(
      backgroundColor: AppColors.primary,
      foregroundColor: Colors.white,
      leading: IconButton(
        icon: const Icon(Icons.chevron_left, size: 18),
        onPressed: () => Navigator.of(context).maybePop(),
      ),
      title: Text(
        l10n.alertCenterTitle,
        style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w700),
      ),
      actions: [
        TextButton(
          onPressed: _markAllLoadedRead,
          child: Text(
            l10n.alertActionMarkAllRead,
            style: const TextStyle(fontSize: 10, color: Colors.white),
          ),
        ),
        TextButton(
          onPressed: () => setState(() => _batchMode = true),
          child: Text(
            l10n.alertBatchTitle,
            style: const TextStyle(fontSize: 10, color: Colors.white),
          ),
        ),
      ],
    );
  }

  Widget _batchBar(BuildContext context) {
    return AlertBatchBar(
      selectedCount: _selectedItemIds.length,
      canDismiss: RolePermission.canHandleAlert(widget.role),
      onBatchRead: () async {
        await _batchAction(markRead: true);
        if (mounted) _exitBatchMode();
      },
      onBatchDismiss: () async {
        await _batchAction(markRead: false);
        if (mounted) _exitBatchMode();
      },
    );
  }

  void _toggleSelection(String id) {
    setState(() {
      if (_selectedItemIds.contains(id)) {
        _selectedItemIds.remove(id);
      } else {
        _selectedItemIds.add(id);
      }
    });
  }

  void _exitBatchMode() {
    setState(() {
      _batchMode = false;
      _selectedItemIds.clear();
    });
  }

  Future<void> _loadMore() async {
    setState(() => _loadingMore = true);
    await ref.read(alertWorkbenchControllerProvider.notifier).loadMore();
    if (mounted) setState(() => _loadingMore = false);
  }

  Future<void> _markAllLoadedRead() async {
    final data = ref.read(alertWorkbenchControllerProvider).value;
    if (data == null) return;
    final ids = data.items
        .expand((item) => item.reasons)
        .where((reason) => !reason.read)
        .map((reason) => reason.alertId)
        .toSet();
    if (ids.isEmpty) return;
    await const AlertsApiRepository().batchRead(ids.toList());
    await ref.read(alertWorkbenchControllerProvider.notifier).silentRefresh();
    await _refreshSummaryAfterRead();
  }

  /// Read-state changes (mark read / mark all read) leave the current-alert
  /// scope untouched but move the unread counter, so the
  /// /alerts/summary-backed summary row is re-fetched right after the
  /// workbench refresh — same linkage as the dismiss paths.
  Future<void> _refreshSummaryAfterRead() => ref
      .read(alertSummaryControllerProvider.notifier)
      .silentRefresh();

  Future<void> _batchAction({required bool markRead}) async {
    final data = ref.read(alertWorkbenchControllerProvider).value;
    if (data == null) return;
    final selected = data.items
        .where((item) => _selectedItemIds.contains(item.id))
        .toList();
    const repo = AlertsApiRepository();
    if (markRead) {
      final ids = selected
          .expand((item) => item.reasons)
          .map((reason) => reason.alertId)
          .toSet();
      if (ids.isNotEmpty) await repo.batchRead(ids.toList());
    } else {
      for (final item in selected) {
        for (final reason in item.reasons) {
          await repo.dismiss(reason.alertId);
        }
      }
    }
    await ref.read(alertWorkbenchControllerProvider.notifier).refresh();
    // Plan T10 refresh linkage: dismissals move alerts out of the current
    // scope, so the /alerts/summary counters (ranch badges) must re-fetch
    // immediately instead of waiting for the next poll.
    await ref.read(alertSummaryControllerProvider.notifier).silentRefresh();
  }

  /// Mark-as-source handler for EPIDEMIC alert entries (spec §5.2 ③): the
  /// shared helper runs the subscription fork — subscribed managers get the
  /// prefilled mark sheet, free managers get the upsell sheet.
  Future<void> _markDiseasedFromAlert(WorkbenchItem item) {
    return showMarkDiseasedFromAlarm(
      context,
      ref,
      livestockId: item.asset.id,
      livestockCode: item.asset.name,
    );
  }

  /// NIX-286: estrus confirm/reject submission for the detail sheet. The
  /// sheet surfaces server errors itself, so failures are rethrown here.
  /// Estrus feedback does not change alert status/buckets, so no list
  /// refresh is triggered (no feedback read-back endpoint yet — NIX-156).
  Future<AlertFeedbackResult> _submitEstrusFeedback(
    String alertId, {
    required bool confirmed,
  }) {
    final farmId = ref.read(sessionControllerProvider).activeFarmId;
    if (farmId == null) throw StateError('No active farm');
    return const AlertsApiRepository()
        .submitEstrusFeedback(farmId, alertId, confirmed: confirmed);
  }

  Future<void> _openDetail(BuildContext context, WorkbenchItem item) async {
    setState(() => _detailOpen = true);
    try {
      await showAlertWorkbenchDetailSheet(
        context,
        item: item,
        role: widget.role,
        onMarkRead: (detail) async {
          await ref
              .read(alertWorkbenchControllerProvider.notifier)
              .markRead(detail);
          await _refreshSummaryAfterRead();
        },
        onDismiss: (detail) async {
          await ref
              .read(alertWorkbenchControllerProvider.notifier)
              .dismiss(detail);
          // Plan T10 refresh linkage: realign the summary counters (ranch
          // badges) right after the sheet's dismiss, same as batch dismiss.
          await ref
              .read(alertSummaryControllerProvider.notifier)
              .silentRefresh();
        },
        onNavigate: (route) => context.push(route),
        onTrajectory: (detail) => showTrajectorySheet(
          context,
          detail.asset.id,
          livestockCode: detail.asset.name,
        ),
        onMarkSource: isEpidemicManagerRole(widget.role)
            ? _markDiseasedFromAlert
            : null,
        onEstrusFeedback: _submitEstrusFeedback,
      );
    } finally {
      if (mounted) setState(() => _detailOpen = false);
    }
  }
}
