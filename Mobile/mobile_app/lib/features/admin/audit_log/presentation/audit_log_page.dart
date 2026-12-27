import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/domain/audit_log_models.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/presentation/audit_log_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class AuditLogPage extends ConsumerStatefulWidget {
  const AuditLogPage({super.key});

  // Issue #107: must mirror the action values actually written by the
  // backend audit writers (grep auditLogRepository.save across
  // smart-livestock-server); the previous list contained fictional values
  // (TENANT_CREATED / USER_CREATED / API_KEY_* ...) that never match any
  // record, while real values were missing from the filter. Issue #169:
  // DATAGEN_CONTROL_CHANGED / DATAGEN_DATA_CLEARED were event types, not
  // actions, so they were dropped and the 8 missing actions were added.
  /// Filter options exposed for tests; must mirror backend audit actions.
  static const List<String> auditLogActionOptions = <String>[
    'TENANT_STATUS_CHANGED',
    'TENANT_DELETED',
    'TENANT_RESTORED',
    'AUTH_CONTEXT_SWITCHED',
    'USER_LOGIN_IDENTIFIER_CHANGED',
    'DEVICE_TENANT_TRANSFERRED',
    'DATA_EXPORT_REQUESTED',
    'DATA_EXPORT_REQUEST_DENIED',
    'DATA_EXPORT_DELIVERED',
    'DATA_EXPORT_CLEANED',
    'PLATFORM_DISPLAY_SETTINGS_UPDATED',
    'SUBSCRIPTION_HEALTH_SETTINGS_UPDATED',
    'TB_DEVICE_PROVISIONED',
    'TB_DEVICE_IMPORTED',
    'DEVICEHUB_DEVICE_PROVISIONED',
    'DEVICEHUB_DEVICES_IMPORTED',
    'DEVICE_PROFILE_RULE_CREATED',
    'DEVICE_PROFILE_RULE_UPDATED',
    'DEVICE_PROFILE_RULE_DELETED',
    'CALIBRATION_INVALIDATED',
    'CALIBRATION_TRUST_START_SET',
    'INSTALLATION_FORCED',
    'PILOT_LICENSE_GRANT',
    'PILOT_LICENSE_REJECTED',
    // Datagen console operation types (issue #169).
    'START',
    'STOP',
    'UPDATE_DEVICES',
    'UPDATE_RULES',
    'CLEAR_DATA',
  ];

  // Issue #123: showDateRangePicker hands back LOCAL MIDNIGHT for both
  // ends. Serializing the end day's midnight straight to UTC made a
  // single-day range a zero-width window (start == end → always empty)
  // and dropped the final picked day from every multi-day range. The
  // filter upper bound must be the END of the picked local day; the
  // backend compares occurredAt <= endTime (inclusive), so .999999 keeps
  // the boundary inside the day.
  @visibleForTesting
  static String endOfDayFilterUtc(DateTime localDay) {
    final endOfDay = localDay.copyWith(
      hour: 23, minute: 59, second: 59, millisecond: 999, microsecond: 999,
    );
    return endOfDay.toUtc().toIso8601String();
  }

  @override
  ConsumerState<AuditLogPage> createState() => _AuditLogPageState();
}

class _AuditLogPageState extends ConsumerState<AuditLogPage> {
  String? _selectedAction;
  DateTimeRange? _dateRange;
  int _currentPage = 1;

  // Issue #107: must mirror the action values actually written by the
  // backend audit writers (grep auditLogRepository.save across
  // smart-livestock-server); the previous list contained fictional values
  // (TENANT_CREATED / USER_CREATED / API_KEY_* ...) that never match any
  // record, while real values were missing from the filter.
  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final asyncLogs = ref.watch(auditLogControllerProvider);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.auditLogTitle)),
      body: Column(
        children: [
          _buildFilterBar(context),
          Expanded(
            child: asyncLogs.when(
              loading: () => const Center(child: CircularProgressIndicator()),
              error: (e, _) => Center(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    const Icon(Icons.cloud_off, size: 48, color: AppColors.textSecondary),
                    const SizedBox(height: 12),
                    Text('$e', style: const TextStyle(fontSize: 12, color: AppColors.textSecondary)),
                    const SizedBox(height: 16),
                    ElevatedButton.icon(
                      onPressed: _applyFilter,
                      icon: const Icon(Icons.refresh),
                      label: Text(l10n.commonRetry),
                    ),
                  ],
                ),
              ),
              data: (result) => _buildList(result),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildFilterBar(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Card(
      margin: const EdgeInsets.all(AppSpacing.md),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.md),
        child: Row(
          children: [
            Expanded(
              child: DropdownButtonFormField<String>(
                key: const Key('audit-log-filter-action'),
                initialValue: _selectedAction,
                decoration: InputDecoration(
                  labelText: l10n.auditLogOperationType,
                  isDense: true,
                  border: const OutlineInputBorder(),
                ),
                items: [
                  DropdownMenuItem(value: null, child: Text(l10n.commonAll)),
                  ...AuditLogPage.auditLogActionOptions.map((a) => DropdownMenuItem(value: a, child: Text(a))),
                ],
                onChanged: (v) => setState(() => _selectedAction = v),
              ),
            ),
            const SizedBox(width: AppSpacing.md),
            FilledButton.tonalIcon(
              onPressed: _pickDateRange,
              icon: const Icon(Icons.date_range, size: 18),
              label: Text(
                _dateRange != null
                    ? '${_formatDate(_dateRange!.start)} ~ ${_formatDate(_dateRange!.end)}'
                    : l10n.analyticsSelectRange,
                style: const TextStyle(fontSize: 13),
              ),
            ),
            // Issue #169: give the picked range a clear entry point. Reset
            // only — the filter still applies on the next "query" tap.
            if (_dateRange != null) ...[
              const SizedBox(width: AppSpacing.sm),
              IconButton(
                key: const Key('audit-log-clear-range'),
                onPressed: () => setState(() => _dateRange = null),
                icon: const Icon(Icons.cancel_outlined, size: 18),
                tooltip: l10n.auditLogClearRange,
                visualDensity: VisualDensity.compact,
              ),
            ],
            const SizedBox(width: AppSpacing.sm),
            FilledButton.icon(
              onPressed: _applyFilter,
              icon: const Icon(Icons.search, size: 18),
              label: Text(l10n.auditLogQuery),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildList(AuditLogListResult result) {
    final l10n = AppLocalizations.of(context)!;
    if (result.isEmpty) {
      return Center(child: Text(l10n.auditLogNoData));
    }
    return Column(
      children: [
        Expanded(
          child: ListView.builder(
            key: const Key('audit-log-list'),
            itemCount: result.items.length,
            itemBuilder: (context, index) {
              final entry = result.items[index];
              return _AuditLogTile(entry: entry);
            },
          ),
        ),
        _buildPagination(result),
      ],
    );
  }

  Widget _buildPagination(AuditLogListResult result) {
    final l10n = AppLocalizations.of(context)!;
    final totalPages = (result.total / result.pageSize).ceil();
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: AppSpacing.md, vertical: AppSpacing.sm),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          IconButton(
            onPressed: _currentPage > 1 ? () => _goToPage(_currentPage - 1) : null,
            icon: const Icon(Icons.chevron_left),
          ),
          Text('$_currentPage / $totalPages'),
          IconButton(
            onPressed: _currentPage < totalPages ? () => _goToPage(_currentPage + 1) : null,
            icon: const Icon(Icons.chevron_right),
          ),
          const Spacer(),
          Text(l10n.auditLogTotalCount(result.total.toString()), style: Theme.of(context).textTheme.bodySmall),
        ],
      ),
    );
  }

  Future<void> _pickDateRange() async {
    final picked = await showDateRangePicker(
      context: context,
      firstDate: DateTime(2026, 1, 1),
      lastDate: DateTime.now(),
      initialDateRange: _dateRange,
    );
    if (picked != null) {
      setState(() => _dateRange = picked);
    }
  }

  void _applyFilter() {
    _currentPage = 1;
    ref.read(auditLogControllerProvider.notifier).refresh(
      filter: AuditLogFilter(
        action: _selectedAction,
        startTime: _dateRange?.start.toUtc().toIso8601String(),
        endTime: _dateRange == null
            ? null
            : AuditLogPage.endOfDayFilterUtc(_dateRange!.end),
      ),
    );
  }

  void _goToPage(int page) {
    _currentPage = page;
    ref.read(auditLogControllerProvider.notifier).refresh(
      page: page,
      filter: AuditLogFilter(
        action: _selectedAction,
        startTime: _dateRange?.start.toUtc().toIso8601String(),
        endTime: _dateRange == null
            ? null
            : AuditLogPage.endOfDayFilterUtc(_dateRange!.end),
      ),
    );
  }

  String _formatDate(DateTime d) => '${d.year}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';
}

class _AuditLogTile extends StatelessWidget {
  const _AuditLogTile({required this.entry});
  final AuditLogEntry entry;

  @override
  Widget build(BuildContext context) {
    // Issue #169: the API serves occurredAt as a UTC ISO string; render it
    // through the shared time entry point instead of leaking the raw UTC
    // wall clock. Fall back to the raw string when blank/unparseable.
    final occurredAt = parseApiTime(entry.occurredAt);
    final l10n = AppLocalizations.of(context)!;
    return ExpansionTile(
      tilePadding: const EdgeInsets.symmetric(horizontal: AppSpacing.md),
      title: Row(
        children: [
          Expanded(
            flex: 2,
            child: Text(
              occurredAt == null ? entry.occurredAt : formatYmdhm(occurredAt),
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ),
          Expanded(
            flex: 2,
            child: Chip(
              label: Text(entry.action, style: const TextStyle(fontSize: 11)),
              visualDensity: VisualDensity.compact,
            ),
          ),
          Expanded(
            flex: 1,
            child: Text(entry.tenantId ?? '-', style: Theme.of(context).textTheme.bodySmall),
          ),
          Expanded(
            flex: 1,
            child: Text(entry.userId ?? '-', style: Theme.of(context).textTheme.bodySmall),
          ),
        ],
      ),
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: AppSpacing.md, vertical: AppSpacing.sm),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              _detailRow(context, l10n.auditLogDetailEventId, entry.eventId),
              _detailRow(context, l10n.auditLogDetailEventType, entry.eventType),
              if (entry.details != null && entry.details!.isNotEmpty)
                _detailRow(context, l10n.auditLogDetailDetails, entry.details.toString()),
            ],
          ),
        ),
      ],
    );
  }

  Widget _detailRow(BuildContext context, String label, String value) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 4),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 80,
            child: Text(label, style: Theme.of(context).textTheme.bodySmall?.copyWith(fontWeight: FontWeight.bold)),
          ),
          Expanded(child: Text(value, style: Theme.of(context).textTheme.bodySmall)),
        ],
      ),
    );
  }
}
