import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/admin/device_alerts/data/device_alert_api_repository.dart';
import 'package:hkt_livestock_agentic/features/admin/device_alerts/presentation/device_alerts_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Platform-admin device alert archive view (issue #126): status buckets
/// (进行中 / 需现场处理 / 已归档 / 全部), tenant/farm/device filters and the
/// per-device history drill-down. Non farm-scoped — no FarmScoped base.
class DeviceAlertsPage extends ConsumerWidget {
  const DeviceAlertsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final asyncData = ref.watch(deviceAlertsControllerProvider);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.adminDeviceAlertsTitle)),
      body: asyncData.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (e, _) => Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.cloud_off, size: 48, color: AppColors.textSecondary),
              const SizedBox(height: AppSpacing.md),
              Text(userFacingErrorMessage(e, l10n)),
              const SizedBox(height: AppSpacing.lg),
              ElevatedButton.icon(
                onPressed: () =>
                    ref.read(deviceAlertsControllerProvider.notifier).refresh(),
                icon: const Icon(Icons.refresh),
                label: Text(l10n.commonRetry),
              ),
            ],
          ),
        ),
        data: (data) => _AlertsBody(data: data),
      ),
    );
  }
}

class _AlertsBody extends ConsumerStatefulWidget {
  const _AlertsBody({required this.data});

  final DeviceAlertPageData data;

  @override
  ConsumerState<_AlertsBody> createState() => _AlertsBodyState();
}

class _AlertsBodyState extends ConsumerState<_AlertsBody> {
  final _deviceFieldController = TextEditingController();

  @override
  void dispose() {
    _deviceFieldController.dispose();
    super.dispose();
  }

  DeviceAlertsController get _controller =>
      ref.read(deviceAlertsControllerProvider.notifier);

  void _apply(DeviceAlertsQuery next) => _controller.applyQuery(next);

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final query = _controller.query;
    final data = widget.data;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(
              AppSpacing.lg, AppSpacing.md, AppSpacing.lg, 0),
          child: Wrap(
            spacing: AppSpacing.sm,
            runSpacing: AppSpacing.sm,
            children: [
              // Status buckets (spec §2.3).
              for (final filter in DeviceAlertStatusFilter.values)
                ChoiceChip(
                  label: Text(_filterLabel(l10n, filter)),
                  selected: query.status == filter,
                  onSelected: (_) => _apply(
                      query.copyWith(status: filter, page: 1)),
                ),
              const SizedBox(width: AppSpacing.sm),
              _TenantDropdown(
                value: query.tenantId,
                onChanged: (tenantId) => _apply(query.copyWith(
                    tenantId: tenantId,
                    // Farm belongs to the tenant — reset it on tenant change.
                    farmId: null,
                    page: 1)),
              ),
              _FarmDropdown(
                tenantId: query.tenantId,
                value: query.farmId,
                onChanged: (farmId) =>
                    _apply(query.copyWith(farmId: farmId, page: 1)),
              ),
              SizedBox(
                width: 180,
                child: TextField(
                  controller: _deviceFieldController,
                  decoration: InputDecoration(
                    isDense: true,
                    hintText: l10n.adminDeviceAlertsDeviceHint,
                    border: const OutlineInputBorder(),
                    prefixIcon: const Icon(Icons.search, size: 18),
                  ),
                  keyboardType: TextInputType.number,
                  onSubmitted: (value) {
                    final id = int.tryParse(value.trim());
                    _apply(query.copyWith(deviceId: id, page: 1));
                  },
                ),
              ),
              OutlinedButton.icon(
                icon: const Icon(Icons.refresh, size: 18),
                label: Text(l10n.commonRetry),
                onPressed: _controller.refresh,
              ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(
              AppSpacing.lg, AppSpacing.sm, AppSpacing.lg, 0),
          child: Text(
            l10n.adminDeviceAlertsTotalCount(data.total),
            style: Theme.of(context).textTheme.bodySmall?.copyWith(
                  color: AppColors.textSecondary,
                ),
          ),
        ),
        Expanded(
          child: data.items.isEmpty
              ? Center(child: Text(l10n.adminDeviceAlertsEmpty))
              : SingleChildScrollView(
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(
                        AppSpacing.lg, 0, AppSpacing.lg, AppSpacing.lg),
                    child: Card(
                      elevation: 0,
                      margin: EdgeInsets.zero,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(AppSpacing.md),
                        side: const BorderSide(color: AppColors.border),
                      ),
                      clipBehavior: Clip.antiAlias,
                      child: SingleChildScrollView(
                        scrollDirection: Axis.horizontal,
                        child: ConstrainedBox(
                          constraints: const BoxConstraints(minWidth: 980),
                          child: Table(
                            columnWidths: const {
                              0: FlexColumnWidth(2),
                              1: FixedColumnWidth(140),
                              2: FixedColumnWidth(110),
                              3: FixedColumnWidth(110),
                              4: FixedColumnWidth(140),
                              5: FixedColumnWidth(140),
                              6: FixedColumnWidth(80),
                            },
                            children: [
                              _headerRow(l10n),
                              for (final row in data.items)
                                _row(context, l10n, row),
                            ],
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
        ),
        _PaginationBar(data: data, onPage: (page) => _apply(query.copyWith(page: page))),
      ],
    );
  }

  TableRow _headerRow(AppLocalizations l10n) => TableRow(
        decoration: const BoxDecoration(color: Color(0xFFF8F9FA)),
        children: [
          _cell(l10n.adminDeviceAlertsColDevice, bold: true),
          _cell(l10n.adminDeviceAlertsColType, bold: true),
          _cell(l10n.adminDeviceAlertsColStatus, bold: true),
          _cell(l10n.adminDeviceAlertsColArchiveReason, bold: true),
          _cell(l10n.adminDeviceAlertsColArchivedAt, bold: true),
          _cell(l10n.adminDeviceAlertsColLastOnline, bold: true),
          _cell(l10n.adminDeviceAlertsColFarm, bold: true),
        ],
      );

  TableRow _row(BuildContext context, AppLocalizations l10n, DeviceAlertRow row) {
    final archivedAt = parseApiTime(row.resolvedAt);
    final lastOnline = parseApiTime(row.lastOnlineAt);
    return TableRow(
      decoration: BoxDecoration(
        color: row.status == 'NEEDS_ON_SITE' ? const Color(0xFFFFF8E1) : null,
      ),
      children: [
        TableCell(
          verticalAlignment: TableCellVerticalAlignment.middle,
          child: InkWell(
            onTap: row.deviceId == null
                ? null
                : () => _openHistory(context, row),
            child: Padding(
              padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.md, vertical: AppSpacing.sm),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(row.deviceName ?? '—',
                      style: const TextStyle(fontWeight: FontWeight.w600)),
                  if (row.devEuiSuffix.isNotEmpty)
                    Text(
                      l10n.deviceAlertEuiSuffix(row.devEuiSuffix),
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                            color: AppColors.textSecondary,
                          ),
                    ),
                ],
              ),
            ),
          ),
        ),
        _cell(typeText(l10n, row.type)),
        _cell(statusText(l10n, row.status)),
        _cell(reasonText(l10n, row.resolvedType)),
        _cell(archivedAt == null ? '—' : formatYmdhm(archivedAt)),
        _cell(lastOnline == null ? '—' : formatYmdhm(lastOnline)),
        _cell(row.farmId?.toString() ?? '—'),
      ],
    );
  }

  Future<void> _openHistory(BuildContext context, DeviceAlertRow row) async {
    final l10n = AppLocalizations.of(context)!;
    final repo = ref.read(deviceAlertRepositoryProvider);
    showDialog<void>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text(l10n.adminDeviceAlertsHistoryTitle(
            row.deviceName ?? row.deviceId?.toString() ?? '')),
        content: SizedBox(
          width: 560,
          height: 380,
          child: FutureBuilder<DeviceAlertPageData>(
            future: repo.fetchDeviceHistory(row.deviceId!),
            builder: (context, snapshot) {
              if (snapshot.connectionState != ConnectionState.done) {
                return const Center(child: CircularProgressIndicator());
              }
              final data = snapshot.data;
              if (data == null || data.items.isEmpty) {
                return Center(child: Text(l10n.adminDeviceAlertsEmpty));
              }
              return Column(
                children: [
                  Expanded(
                    child: ListView.builder(
                      itemCount: data.items.length,
                      itemBuilder: (context, index) {
                        final historyRow = data.items[index];
                        final archivedAt = parseApiTime(historyRow.resolvedAt);
                        return ListTile(
                          dense: true,
                          title: Text(typeText(l10n, historyRow.type)),
                          subtitle: Text(
                            '${statusText(l10n, historyRow.status)}'
                            '${historyRow.resolvedType == null ? '' : ' · ${reasonText(l10n, historyRow.resolvedType)}'}'
                            '${archivedAt == null ? '' : ' · ${formatYmdhm(archivedAt)}'}',
                          ),
                        );
                      },
                    ),
                  ),
                  // Single-window fetch (latest 20) — state the limit so it
                  // never reads as the device's full history.
                  Padding(
                    padding: const EdgeInsets.only(top: AppSpacing.sm),
                    child: Text(
                      l10n.adminDeviceAlertsHistoryLimit,
                      style: Theme.of(dialogContext).textTheme.bodySmall
                          ?.copyWith(color: AppColors.textSecondary),
                    ),
                  ),
                ],
              );
            },
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(),
            child: Text(MaterialLocalizations.of(context).closeButtonLabel),
          ),
        ],
      ),
    );
  }
}

String _filterLabel(AppLocalizations l10n, DeviceAlertStatusFilter filter) =>
    switch (filter) {
      DeviceAlertStatusFilter.active => l10n.adminDeviceAlertsFilterActive,
      DeviceAlertStatusFilter.needsOnSite =>
        l10n.adminDeviceAlertsFilterNeedsOnSite,
      DeviceAlertStatusFilter.archived => l10n.adminDeviceAlertsFilterArchived,
      DeviceAlertStatusFilter.all => l10n.adminDeviceAlertsFilterAll,
    };

/// Alert status display (all five backend states incl. the farm-model ones
/// the history dialog can show).
String statusText(AppLocalizations l10n, String status) => switch (status) {
      'ACTIVE' => l10n.deviceAlertStatusActive,
      'NEEDS_ON_SITE' => l10n.deviceAlertStatusNeedsOnSite,
      'ARCHIVED' => l10n.deviceAlertStatusArchived,
      'DISMISSED' => l10n.deviceAlertStatusDismissed,
      'AUTO_RESOLVED' => l10n.deviceAlertStatusAutoResolved,
      _ => status,
    };

/// resolvedType → display text (archive reason). Null / unknown → '—'/raw.
String reasonText(AppLocalizations l10n, String? resolvedType) =>
    switch (resolvedType) {
      null || '' => '—',
      'OFFLINE_AGING' => l10n.deviceAlertReasonOfflineAging,
      'DEVICE_UNBOUND' => l10n.deviceAlertReasonDeviceUnbound,
      'DEVICE_DELETED' => l10n.deviceAlertReasonDeviceDeleted,
      'MANUAL_DISMISS' => l10n.deviceAlertReasonManualDismiss,
      'AUTO' => l10n.deviceAlertReasonAuto,
      _ => resolvedType,
    };

/// Device-level alert type display; unknown types fall back to the raw value.
String typeText(AppLocalizations l10n, String type) => switch (type) {
      'DEVICE_OFFLINE' => l10n.deviceAlertTypeDeviceOffline,
      'LINK_QUALITY' => l10n.deviceAlertTypeLinkQuality,
      'DEVICE_LOW_BATTERY' => l10n.deviceAlertTypeDeviceLowBattery,
      'DEVICE_TAMPER' => l10n.deviceAlertTypeDeviceTamper,
      'DEVICE_CLOCK_ABNORMAL' => l10n.deviceAlertTypeDeviceClockAbnormal,
      _ => type,
    };

TableCell _cell(String text, {bool bold = false}) => TableCell(
      verticalAlignment: TableCellVerticalAlignment.middle,
      child: Padding(
        padding: const EdgeInsets.symmetric(
            horizontal: AppSpacing.md, vertical: AppSpacing.sm),
        child: Text(text,
            style: bold ? const TextStyle(fontWeight: FontWeight.w600) : null),
      ),
    );

class _TenantDropdown extends ConsumerWidget {
  const _TenantDropdown({required this.value, required this.onChanged});

  final int? value;
  final ValueChanged<int?> onChanged;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final tenants = ref.watch(deviceAlertTenantsProvider);
    return tenants.when(
      loading: () => const SizedBox(
          width: 160, child: LinearProgressIndicator(minHeight: 2)),
      error: (_, __) => DropdownButton<int?>(
        items: [
          DropdownMenuItem<int?>(
              value: null, child: Text(l10n.adminDeviceAlertsTenantAll)),
        ],
        value: null,
        onChanged: onChanged,
      ),
      data: (list) => DropdownButton<int?>(
        value: value,
        hint: Text(l10n.adminDeviceAlertsTenantAll),
        items: [
          DropdownMenuItem<int?>(
              value: null, child: Text(l10n.adminDeviceAlertsTenantAll)),
          ...list.map((t) => DropdownMenuItem<int?>(
                value: t.id,
                child: Text(t.name),
              )),
        ],
        onChanged: onChanged,
      ),
    );
  }
}

class _FarmDropdown extends ConsumerWidget {
  const _FarmDropdown({
    required this.tenantId,
    required this.value,
    required this.onChanged,
  });

  final int? tenantId;
  final int? value;
  final ValueChanged<int?> onChanged;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final farms = ref.watch(deviceAlertFarmsProvider(tenantId));
    return farms.maybeWhen(
      data: (list) {
        // Keep the current selection only if it belongs to the visible set.
        final visible =
            list.any((f) => f.id == value) || value == null;
        return DropdownButton<int?>(
          value: visible ? value : null,
          hint: Text(l10n.adminDeviceAlertsFarmAll),
          items: [
            DropdownMenuItem<int?>(
                value: null, child: Text(l10n.adminDeviceAlertsFarmAll)),
            ...list.map((f) => DropdownMenuItem<int?>(
                  value: f.id,
                  child: Text(f.name),
                )),
          ],
          onChanged: onChanged,
        );
      },
      orElse: () => DropdownButton<int?>(
        items: [
          DropdownMenuItem<int?>(
              value: null, child: Text(l10n.adminDeviceAlertsFarmAll)),
        ],
        value: null,
        onChanged: onChanged,
      ),
    );
  }
}

class _PaginationBar extends StatelessWidget {
  const _PaginationBar({required this.data, required this.onPage});

  final DeviceAlertPageData data;
  final ValueChanged<int> onPage;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Padding(
      padding: const EdgeInsets.fromLTRB(
          AppSpacing.lg, 0, AppSpacing.lg, AppSpacing.md),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.end,
        children: [
          TextButton(
            onPressed: data.page > 1 ? () => onPage(data.page - 1) : null,
            child: Text(l10n.adminDeviceAlertsPrev),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: AppSpacing.sm),
            child: Text(l10n.adminDeviceAlertsPageOf(data.page, data.totalPages)),
          ),
          TextButton(
            onPressed: data.page < data.totalPages
                ? () => onPage(data.page + 1)
                : null,
            child: Text(l10n.adminDeviceAlertsNext),
          ),
        ],
      ),
    );
  }
}
