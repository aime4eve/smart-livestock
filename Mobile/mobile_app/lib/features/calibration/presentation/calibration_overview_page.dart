import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/active_session_store.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_anchor_page.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_device_detail_page.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_session_page.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_session_active_badge.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_status_badge.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/device_calibration_list_row.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/model_baseline_card.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// M1 · calibration overview (route /calibration): model baseline card +
/// per-device list (E value + source badge) + start-session primary button.
class CalibrationOverviewPage extends ConsumerWidget {
  const CalibrationOverviewPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final asyncOverview = ref.watch(calibrationOverviewControllerProvider);

    return Scaffold(
      backgroundColor: AppColors.calibrationSurfaceAlt,
      appBar: AppBar(title: Text(l10n.calibrationTitle)),
      body: asyncOverview.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (e, _) => Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                userFacingErrorMessage(e, L10n.instance),
                textAlign: TextAlign.center,
                style: const TextStyle(
                  fontSize: 13,
                  color: AppColors.calibrationTextSecondary,
                ),
              ),
              const SizedBox(height: AppSpacing.md),
              TextButton(
                key: const Key('calibration-retry'),
                onPressed: () => ref
                    .read(calibrationOverviewControllerProvider.notifier)
                    .refresh(),
                child: Text(l10n.commonRetry),
              ),
            ],
          ),
        ),
        data: (state) => ListView(
          key: const Key('page-calibration'),
          padding: const EdgeInsets.all(AppSpacing.lg),
          children: [
            ModelBaselineCard(baselineM: state.modelBaselineM),
            const SizedBox(height: AppSpacing.lg),
            _buildDeviceListCard(context, state),
            const SizedBox(height: AppSpacing.xl),
            _buildStartButton(context),
          ],
        ),
      ),
    );
  }

  Widget _buildDeviceListCard(BuildContext context, CalibrationOverviewState state) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  l10n.calibrationMyDevicesTitle(state.rows.length),
                  style: CalibrationTypography.body
                      .copyWith(fontWeight: FontWeight.w600),
                ),
              ),
              Text(
                l10n.calibrationSortPendingFirst,
                style: CalibrationTypography.caption,
              ),
            ],
          ),
          const SizedBox(height: AppSpacing.xs),
          if (state.rows.isEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: AppSpacing.lg),
              child: Center(
                child: Text(
                  key: const Key('calibration-device-empty'),
                  l10n.calibrationEmptyDevices,
                  style: CalibrationTypography.caption,
                ),
              ),
            )
          else
            ..._buildRows(context, state),
        ],
      ),
    );
  }

  List<Widget> _buildRows(BuildContext context, CalibrationOverviewState state) {
    final dividers = <Widget>[];
    for (var i = 0; i < state.rows.length; i++) {
      if (i > 0) {
        dividers.add(Container(height: 1, color: AppColors.calibrationOutline));
      }
      final row = state.rows[i];
      dividers.add(
        DeviceCalibrationListRow(
          row: row,
          // Task 15: a tapped row opens the device's calibration detail
          // (M4 threshold tuning inside); starting a session stays on the
          // primary button below (device picker → anchor flow).
          // TODO #28: while a session is IN_PROGRESS the tap opens the M2
          // live view read-only instead — the M4 tuning page stays the
          // destination for session-less devices.
          onTap: () => _openDeviceDetail(context, row.device),
        ),
      );
    }
    return dividers;
  }

  Widget _buildStartButton(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Column(
      children: [
        SizedBox(
          width: double.infinity,
          height: 48,
          child: FilledButton(
            key: const Key('calibration-start-session-btn'),
            style: FilledButton.styleFrom(
              backgroundColor: AppColors.calibrationPrimary,
              shape: const RoundedRectangleBorder(
                  borderRadius: AppRadius.mdAll),
              textStyle: const TextStyle(
                fontSize: 16,
                fontWeight: FontWeight.w600,
              ),
            ),
            // TODO(T15): the M2 session page offers no finish wiring yet —
            // this flow stops at the in-progress screen until Task 15 ships
            // the result page.
            // Task 15 shipped the M3 result page — the picker → anchor →
            // session → result chain is complete end to end.
            onPressed: () => _showDevicePicker(context),            child: Text(l10n.calibrationStartSessionBtn),
          ),
        ),
        const SizedBox(height: AppSpacing.sm),
        Text(
          l10n.calibrationStartSessionHint,
          textAlign: TextAlign.center,
          style: CalibrationTypography.caption.copyWith(
            fontSize: 12,
            color: AppColors.calibrationTextTertiary,
          ),
        ),
      ],
    );
  }

  /// Task 14 entry: no pre-selected row → simple device picker sheet first.
  /// Rows come straight from the controller (no need to thread selection
  /// state through the page).
  Future<void> _showDevicePicker(BuildContext context) async {
    final container = ProviderScope.containerOf(context, listen: false);
    final state = container.read(calibrationOverviewControllerProvider);
    final devices = state.value?.rows ?? const <DeviceCalibrationRow>[];

    final selected = await showModalBottomSheet<DeviceItem>(
      context: context,
      builder: (ctx) => _CalibrationDevicePickerSheet(devices: devices),
    );
    if (selected == null || !context.mounted) return;
    await _openAnchorFlow(context, selected);
  }

  /// Anchor acquisition → POST create → M2 session page (pushReplacement so
  /// back from M2 lands on this overview).
  Future<void> _openAnchorFlow(
      BuildContext context, DeviceItem device) async {
    await Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => CalibrationAnchorPage(device: device),
      ),
    );
  }

  /// Row tap → TODO #28 routing: a device with an IN_PROGRESS session opens
  /// the M2 live view read-only (sessionId resolved from the local map the
  /// anchor flow wrote; the backend has no per-device active-session lookup).
  /// Without a remembered id — session created on another install, storage
  /// cleared — and for session-less devices the tap keeps opening the M4
  /// threshold-tuning detail (Task 15 behavior, unchanged).
  Future<void> _openDeviceDetail(
      BuildContext context, DeviceItem device) async {
    if (device.hasActiveSession) {
      final store = ProviderScope.containerOf(context, listen: false)
          .read(activeCalibrationSessionStoreProvider);
      final sessionId = await store.sessionIdFor(device.id);
      if (sessionId != null && context.mounted) {
        await Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => CalibrationSessionPage(
              device: device,
              session: calibrationReadOnlySessionPlaceholder(
                sessionId: sessionId,
                deviceId: device.id,
              ),
              beforeEM: null,
              readOnly: true,
            ),
          ),
        );
        return;
      }
      // Store lookup crossed an async gap — the row's page may be gone.
      if (!context.mounted) return;
    }
    await Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => CalibrationDeviceDetailPage(device: device),
      ),
    );
  }
}

/// Device picker bottom sheet with a search box (#27): on herds with hundreds
/// of trackers a scroll-only list is unusable, so the sheet filters rows by
/// EUI tail (device identification discipline: last 6 chars) or name
/// substring. Extracted as a StatefulWidget so the search controller lives
/// and dies with the sheet route. Search box mirrors the livestock picker in
/// tb_device_wizard_sheet.dart.
class _CalibrationDevicePickerSheet extends StatefulWidget {
  const _CalibrationDevicePickerSheet({required this.devices});

  final List<DeviceCalibrationRow> devices;

  @override
  State<_CalibrationDevicePickerSheet> createState() =>
      _CalibrationDevicePickerSheetState();
}

class _CalibrationDevicePickerSheetState
    extends State<_CalibrationDevicePickerSheet> {
  final _searchController = TextEditingController();

  @override
  void initState() {
    super.initState();
    _searchController.addListener(_onSearchChanged);
  }

  @override
  void dispose() {
    _searchController.removeListener(_onSearchChanged);
    _searchController.dispose();
    super.dispose();
  }

  void _onSearchChanged() => setState(() {});

  /// Case-insensitive match on a name substring or an EUI tail: `endsWith`
  /// covers both the partial typing of the last-6 identifier and a pasted
  /// full EUI (a full EUI ends with itself).
  List<DeviceCalibrationRow> get _filteredRows {
    final query = _searchController.text.trim().toLowerCase();
    if (query.isEmpty) return widget.devices;
    return widget.devices.where((row) {
      final eui = row.device.devEui?.toLowerCase();
      if (eui != null && eui.endsWith(query)) return true;
      return row.device.name.toLowerCase().contains(query);
    }).toList();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final rows = _filteredRows;
    return SafeArea(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.lg,
              AppSpacing.sm,
              AppSpacing.lg,
              AppSpacing.xs,
            ),
            child: Text(
              l10n.calibrationPickDeviceTitle,
              style: CalibrationTypography.body
                  .copyWith(fontWeight: FontWeight.w600),
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.lg,
              0,
              AppSpacing.lg,
              AppSpacing.xs,
            ),
            child: TextField(
              key: const Key('calibration-device-search'),
              controller: _searchController,
              decoration: InputDecoration(
                isDense: true,
                hintText: l10n.calibrationPickDeviceSearchHint,
                prefixIcon: const Icon(Icons.search),
                suffixIcon: _searchController.text.isEmpty
                    ? null
                    : IconButton(
                        key: const Key('calibration-device-search-clear'),
                        icon: const Icon(Icons.clear),
                        onPressed: _searchController.clear,
                      ),
                border: const OutlineInputBorder(),
              ),
            ),
          ),
          Flexible(
            child: ListView(
              key: const Key('calibration-device-sheet'),
              shrinkWrap: true,
              padding: const EdgeInsets.symmetric(vertical: AppSpacing.sm),
              children: [
                if (widget.devices.isEmpty)
                  Padding(
                    padding: const EdgeInsets.all(AppSpacing.lg),
                    child: Center(
                      child: Text(l10n.calibrationEmptyDevices,
                          style: CalibrationTypography.caption),
                    ),
                  )
                else if (rows.isEmpty)
                  Padding(
                    key: const Key('calibration-device-search-empty'),
                    padding: const EdgeInsets.all(AppSpacing.lg),
                    child: Center(
                      child: Text(l10n.calibrationPickDeviceNoMatch,
                          style: CalibrationTypography.caption),
                    ),
                  )
                else
                  for (final row in rows)
                    ListTile(
                      key: Key('calibration-sheet-device-${row.device.id}'),
                      leading: const Icon(Icons.gps_fixed,
                          color: AppColors.calibrationPrimary),
                      title: Text(row.device.name),
                      subtitle: Text(
                        row.device.devEui == null
                            ? ''
                            : row.device.devEui!.substring(
                                row.device.devEui!.length >= 6
                                    ? row.device.devEui!.length - 6
                                    : 0,
                              ),
                        style: const TextStyle(
                            fontSize: 11,
                            fontFeatures: [FontFeature.tabularFigures()]),
                      ),
                      // Task 15: the lifecycle badge rides along so a rancher
                      // picking an invalidated/expired device sees why the
                      // recalibration is needed before entering the anchor flow.
                      // TODO #30: the amber "session in progress" badge warns
                      // BEFORE the anchor flow — the create would only 409
                      // after the whole anchor confirmation walk.
                      trailing: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          if (row.device.hasActiveSession)
                            const CalibrationSessionActiveBadge(
                              key: Key('calibration-sheet-session-active'),
                            ),
                          if (row.device.calibrationStatus != null) ...[
                            const SizedBox(width: 4),
                            CalibrationStatusBadge(
                                status: row.device.calibrationStatus!),
                          ],
                          const SizedBox(width: 4),
                          const Icon(Icons.chevron_right),
                        ],
                      ),
                      onTap: () => Navigator.pop(context, row.device),
                    ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
