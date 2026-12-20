import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/widgets/resource_not_found_view.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_guide_banner.dart';
import 'package:hkt_livestock_agentic/features/devices/data/devices_api_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/stationary_candidates_page.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_source_badge.dart';

class DeviceDetailPage extends ConsumerStatefulWidget {
  const DeviceDetailPage({
    super.key,
    required this.deviceId,
    this.loadDetailOverride,
    this.loadInstallationsOverride,
    this.loadQualityOverride,
    this.loadDevicesOverride,
  });

  final String deviceId;

  /// Test seams (same pattern as DeviceHealthDialog.healthLoader): widget
  /// tests inject fixed data instead of reaching the real API client, whose
  /// sockets never settle inside the fake-async test zone. Null in production
  /// — the default DevicesApiRepository path is unchanged.
  @visibleForTesting
  final Future<DeviceItem> Function(String id)? loadDetailOverride;
  @visibleForTesting
  final Future<List<Installation>> Function({int? pageSize})?
      loadInstallationsOverride;
  @visibleForTesting
  final Future<DeviceGpsQuality?> Function(String id)? loadQualityOverride;
  @visibleForTesting
  final Future<DevicesListData> Function({int? page, int? pageSize})?
      loadDevicesOverride;

  @override
  ConsumerState<DeviceDetailPage> createState() => _DeviceDetailPageState();
}

class _DeviceDetailData {
  const _DeviceDetailData({
    required this.device,
    this.livestockId,
    this.livestockCode,
    this.quality,
    this.calibrationStatus,
  });

  final DeviceItem device;
  final String? livestockId;
  final String? livestockCode;
  final DeviceGpsQuality? quality;

  /// Parsed A3 four-state calibration status (lifecycle plan Task 15, spec
  /// §1.5.4): drives the invalidated/expired warning banner on the quality
  /// card. Null when the list lookup found nothing or failed — the banner
  /// simply stays hidden.
  final DeviceCalibrationStatus? calibrationStatus;
}

class _DeviceDetailPageState extends ConsumerState<DeviceDetailPage> {
  late Future<_DeviceDetailData> _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<_DeviceDetailData> _load() async {
    const repository = DevicesApiRepository();
    final device = widget.loadDetailOverride != null
        ? await widget.loadDetailOverride!(widget.deviceId)
        : await repository.loadDetail(widget.deviceId);
    String? livestockId;
    String? livestockCode;

    try {
      final installations = widget.loadInstallationsOverride != null
          ? await widget.loadInstallationsOverride!(pageSize: 500)
          : await repository.loadInstallations(pageSize: 500);
      final active = installations
          .where(
            (item) =>
                item.deviceId == widget.deviceId &&
                item.active &&
                item.livestockId.isNotEmpty,
          )
          .toList();
      if (active.isNotEmpty) {
        livestockId = active.first.livestockId;
        try {
          final livestock = await ref
              .read(livestockRepositoryProvider)
              .loadDetail(livestockId);
          livestockCode = livestock.livestockCode;
        } catch (_) {
          livestockCode = livestockId;
        }
      }
    } catch (_) {
      // Binding info is supplementary; the device detail remains usable.
    }

    DeviceGpsQuality? quality;
    try {
      quality = widget.loadQualityOverride != null
          ? await widget.loadQualityOverride!(widget.deviceId)
          : await repository.loadGpsQuality(widget.deviceId);
    } catch (_) {
      // Quality is supplementary; the device detail remains usable.
    }

    // A3 calibration status (lifecycle plan Task 15, spec §1.5.4).
    // R1.5-D1 (walkthrough 2026-12-21): the detail payload now carries the
    // same four-state triple as the farm device list (backend detail endpoint
    // fills it through the same CalibrationQueryPort derivation), so the
    // banner works no matter where the device sits in a large fleet — on a
    // 466-device farm the wide first-page lookup never saw device ~#450 and
    // the strip stayed hidden forever. The wide lookup survives only as the
    // fallback for an older backend whose detail still answers null (beyond
    // page 1 it degrades to hidden, as before). Never blocks the page: any
    // failure just leaves the banner off.
    DeviceCalibrationStatus? calibrationStatus = device.calibrationLifecycle;
    if (calibrationStatus == null) {
      try {
        final devicesPage = widget.loadDevicesOverride != null
            ? await widget.loadDevicesOverride!(page: 1, pageSize: 100)
            : await repository.loadDevices(page: 1, pageSize: 100);
        final match = devicesPage.items
            .where((item) => item.id == widget.deviceId)
            .firstOrNull;
        calibrationStatus = match?.calibrationLifecycle;
      } catch (_) {
        // Status is supplementary; the device detail remains usable.
      }
    }

    return _DeviceDetailData(
      device: device,
      livestockId: livestockId,
      livestockCode: livestockCode,
      quality: quality,
      calibrationStatus: calibrationStatus,
    );
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.deviceDetailTitle)),
      body: FutureBuilder<_DeviceDetailData>(
        future: _future,
        builder: (context, snapshot) {
          if (snapshot.connectionState != ConnectionState.done) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.hasError) {
            // GitLab #60: a 404 means the device is not on this farm (or is
            // gone) — friendly view instead of a raw error.
            if (snapshot.error is NotFoundException) {
              return const ResourceNotFoundView();
            }
            return Center(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    userFacingErrorMessage(snapshot.error, l10n),
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 12,
                      color: AppColors.textSecondary,
                    ),
                  ),
                  const SizedBox(height: AppSpacing.md),
                  TextButton(
                    onPressed: () => setState(() => _future = _load()),
                    child: Text(l10n.commonRetry),
                  ),
                ],
              ),
            );
          }

          final data = snapshot.data!;
          return ListView(
            padding: const EdgeInsets.all(AppSpacing.lg),
            children: [
              _Header(device: data.device),
              const SizedBox(height: AppSpacing.md),
              _Card(
                title: l10n.deviceDetailBasic,
                children: [
                  _Row(
                    label: l10n.devicesManagement,
                    value:
                        data.device.deviceTypeName ??
                        _deviceType(l10n, data.device.type),
                  ),
                  _Row(label: l10n.deviceDetailEui, value: data.device.devEui),
                  _Row(
                    label: l10n.deviceDetailSerial,
                    value: data.device.serialNo,
                  ),
                ],
              ),
              const SizedBox(height: AppSpacing.md),
              _Card(
                title: l10n.deviceDetailSignal,
                children: [
                  _Row(
                    label: l10n.deviceDetailRuntime,
                    value: data.device.runtimeStatus ?? data.device.status.name,
                  ),
                  if (data.device.batteryPercent != null)
                    _Row(
                      label: l10n.deviceDetailSignal,
                      value:
                          '${data.device.batteryPercent}% · ${data.device.signalStrength ?? '-'}',
                    ),
                  if (data.device.rssi != null)
                    _Row(label: 'RSSI', value: '${data.device.rssi} dBm'),
                  if (data.device.lastGateway != null)
                    _Row(
                      label: l10n.deviceDetailGateway,
                      value: data.device.lastGateway,
                    ),
                  if (data.device.lastTelemetrySyncedAt != null)
                    _Row(
                      label: l10n.deviceDetailLastReport,
                      value: _fmtReportTime(data.device.lastTelemetrySyncedAt),
                    ),
                ],
              ),
              const SizedBox(height: AppSpacing.md),
              _Card(
                title: l10n.deviceDetailBinding,
                children: [
                  _Row(
                    label: l10n.deviceDetailBinding,
                    value:
                        data.livestockCode ??
                        data.device.boundLivestockCode.ifEmptyNull,
                    fallback: l10n.deviceDetailNone,
                  ),
                  if (data.livestockId != null)
                    _Row(label: 'ID', value: data.livestockId),
                ],
              ),
              const SizedBox(height: AppSpacing.md),
              // Quality card (D-W1 fix 2026-12-21): the card reads the
              // device-scoped A7 endpoint, which now carries the static
              // layer — the "静态误差" row renders E_static with its source
              // badge (CalibrationSourceBadge, #141 Task 13 palette).
              //
              // DL-2 caliber note (lifecycle walkthrough 2026-12-20, no code
              // change): the M0 "91 台待标定" badge counts MISSING devices of
              // locating types (TRACKER whitelist) only, while the platform
              // quality statistics cover every device type incl. rumen
              // capsules (463). The narrower badge base is by design —
              // calibration applies to locating devices — so the badge and
              // the platform number are different calibers, not a bug.
              _Card(
                key: const Key('device-quality-card'),
                title: l10n.deviceQualityTitle,
                children: [
                  // Lifecycle warning (Task 15, spec §1.5.4): invalidated /
                  // expired calibrations warn on the quality card for bound
                  // and unbound devices alike, with the existing "去标定"
                  // jump (same route as the entry card below).
                  ...?_calibrationWarning(context, data.calibrationStatus),
                  if (data.quality == null) ...[
                    Text(
                      l10n.deviceQualityMissing,
                      style: const TextStyle(
                        fontSize: 11,
                        color: AppColors.textSecondary,
                      ),
                    ),
                    TextButton(
                      key: const Key('device-stationary-candidates'),
                      onPressed: () => Navigator.of(context).push(
                        MaterialPageRoute(
                          builder: (_) => StationaryCandidatesPage(
                            deviceId: widget.deviceId,
                          ),
                        ),
                      ),
                      child: Text(l10n.stationaryCandidatesTitle),
                    ),
                  ] else ...[
                    // Engine's effective static layer first (#141): the row
                    // stays hidden until E_static is resolved (legacy rows /
                    // fresh devices), then shows value + provenance badge.
                    if (data.quality!.eStaticM != null)
                      _Row(
                        key: const Key('device-quality-estatic-row'),
                        label: l10n.deviceQualityEStatic,
                        value: l10n.deviceQualityMeters(
                            data.quality!.eStaticM!.toStringAsFixed(1)),
                        trailing: CalibrationSourceBadge(
                          key: const Key('device-quality-estatic-badge'),
                          source: CalibrationSource.fromName(
                              data.quality!.eStaticSource),
                        ),
                      ),
                    _Row(
                      label: l10n.deviceQualityE,
                      value: data.quality!.eP95M == null
                          ? '--'
                          : l10n.deviceQualityMeters(
                              data.quality!.eP95M!.toStringAsFixed(0)),
                    ),
                    if (data.quality!.eP50M != null)
                      _Row(
                        label: l10n.deviceQualityEP50,
                        value: l10n.deviceQualityMeters(
                            data.quality!.eP50M!.toStringAsFixed(0)),
                      ),
                    _Row(
                      label: l10n.deviceQualityConfidence,
                      value: _qualityConfidence(
                          l10n, data.quality!.deviceQualityConfidence),
                    ),
                    _Row(
                      label: l10n.deviceQualitySource,
                      value: _qualitySource(l10n, data.quality!.source),
                    ),
                    _Row(
                      label: l10n.deviceQualitySamples,
                      value:
                          '${data.quality!.restSampleCount} / ${data.quality!.sampleCount}',
                    ),
                    if (data.quality!.updatedAt != null)
                      _Row(
                        label: l10n.deviceQualityUpdated,
                        value: _fmtReportTime(data.quality!.updatedAt),
                      ),
                    TextButton(
                      key: const Key('device-stationary-candidates'),
                      onPressed: () => Navigator.of(context).push(
                        MaterialPageRoute(
                          builder: (_) => StationaryCandidatesPage(
                            deviceId: widget.deviceId,
                          ),
                        ),
                      ),
                      child: Text(l10n.stationaryCandidatesTitle),
                    ),
                  ],
                ],
              ),
              const SizedBox(height: AppSpacing.md),
              // Issue #141 entry 2: device-detail card straight to the M1
              // calibration overview (prototype navigation annotation).
              _Card(
                key: const Key('device-detail-calibration-entry'),
                title: l10n.calibrationEntryTileTitle,
                children: [
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    title: Text(l10n.calibrationTitle),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: () => context.push(AppRoute.calibration.path),
                  ),
                ],
              ),
            ],
          );
        },
      ),
    );
  }

  /// Warning banner for the two degraded lifecycle states (Task 15, spec
  /// §1.5.4 — the "质量页警示" the spec reserves for the front end): null
  /// for VALID/MISSING/unknown, so only genuinely degraded calibrations
  /// raise the strip. The message text carries the state distinction
  /// (invalidated vs expired); the "去标定" action reuses the T14 guide
  /// banner and the existing `AppRoute.calibration` route.
  List<Widget>? _calibrationWarning(
      BuildContext context, DeviceCalibrationStatus? status) {
    if (status != DeviceCalibrationStatus.invalidated &&
        status != DeviceCalibrationStatus.expired) {
      return null;
    }
    final l10n = AppLocalizations.of(context)!;
    final message = status == DeviceCalibrationStatus.invalidated
        ? l10n.calibrationQualityInvalidatedNotice
        : l10n.calibrationQualityExpiredNotice;
    return [
      Padding(
        padding: const EdgeInsets.only(bottom: AppSpacing.sm),
        child: CalibrationGuideBanner(
          message: message,
          onGoCalibrate: () => context.push(AppRoute.calibration.path),
        ),
      ),
    ];
  }

  String _qualityConfidence(AppLocalizations l10n, String? confidence) {
    return switch (confidence) {
      'HIGH' => l10n.deviceQualityHigh,
      'MEDIUM' => l10n.deviceQualityMedium,
      'LOW' => l10n.deviceQualityLow,
      _ => l10n.deviceQualityUncalibrated,
    };
  }

  String _qualitySource(AppLocalizations l10n, String? source) {
    return switch (source) {
      'REPORTED' || 'REPORTED_ACCURACY' => l10n.fenceQualityReported,
      'HISTORICAL' || 'HISTORICAL_REST' => l10n.fenceQualityHistorical,
      _ => l10n.fenceQualityDefault,
    };
  }

  String _deviceType(AppLocalizations l10n, DeviceType type) {
    return switch (type) {
      DeviceType.gps => l10n.deviceTypeGps,
      DeviceType.rumenCapsule => l10n.deviceTypeRumenCapsule,
      DeviceType.earTag => l10n.deviceTypeEarTag,
    };
  }

  /// Last telemetry report time rendered through the presentation-timezone
  /// chain (issue #30) — never the raw ISO string. '--' for unparseable
  /// input.
  String _fmtReportTime(String? raw) {
    final dt = parseApiTime(raw);
    return dt == null ? '--' : formatMdhm(dt);
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.device});

  final DeviceItem device;

  @override
  Widget build(BuildContext context) {
    final online =
        device.runtimeStatus == 'online' ||
        device.status == DeviceStatus.online;
    final color = online ? AppColors.success : AppColors.warning;
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppColors.border),
      ),
      child: Row(
        children: [
          Container(
            width: 40,
            height: 40,
            decoration: BoxDecoration(
              color: color.withValues(alpha: 0.12),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Icon(Icons.sensors, size: 20, color: color),
          ),
          const SizedBox(width: AppSpacing.md),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  device.name,
                  style: const TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w900,
                  ),
                ),
                const SizedBox(height: 3),
                Text(
                  device.runtimeStatus ?? device.status.name,
                  style: TextStyle(fontSize: 10, color: color),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _Card extends StatelessWidget {
  const _Card({super.key, required this.title, required this.children});

  final String title;
  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            title,
            style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w900),
          ),
          const SizedBox(height: AppSpacing.sm),
          ...children,
        ],
      ),
    );
  }
}

class _Row extends StatelessWidget {
  const _Row({
    super.key,
    required this.label,
    required this.value,
    this.fallback,
    this.trailing,
  });

  final String label;
  final String? value;
  final String? fallback;

  /// Optional widget rendered inline after the value text (the D-W1 static
  /// error row hangs the source badge here); null = text-only row.
  final Widget? trailing;

  @override
  Widget build(BuildContext context) {
    final effectiveValue = (value == null || value!.isEmpty)
        ? (fallback ?? '-')
        : value!;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 110,
            child: Text(
              label,
              style: const TextStyle(
                fontSize: 10,
                color: AppColors.textSecondary,
              ),
            ),
          ),
          Expanded(
            child: trailing == null
                ? Text(
                    effectiveValue,
                    style: const TextStyle(
                        fontSize: 10, fontWeight: FontWeight.w700),
                  )
                : Wrap(
                    crossAxisAlignment: WrapCrossAlignment.center,
                    spacing: 6,
                    runSpacing: 2,
                    children: [
                      Text(
                        effectiveValue,
                        style: const TextStyle(
                            fontSize: 10, fontWeight: FontWeight.w700),
                      ),
                      trailing!,
                    ],
                  ),
          ),
        ],
      ),
    );
  }
}

extension on String {
  String? get ifEmptyNull => isEmpty ? null : this;
}
