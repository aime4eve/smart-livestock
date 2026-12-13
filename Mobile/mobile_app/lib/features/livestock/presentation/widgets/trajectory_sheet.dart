import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/core/utils/geo_utils.dart';
import 'package:hkt_livestock_agentic/core/utils/polyline_simplify.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/fence_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// Encodes a local wall-clock [dt] as a true UTC instant for backend query
/// windows (forensics #71). The backend stores real UTC, so the window must
/// carry the actual instant — never the local wall clock re-labeled as UTC
/// (the old `DateTime.utc(dt.year, ...)` shifted the window by the device
/// offset, e.g. +8h on UTC+8 phones, hiding data older than ~16h).
@visibleForTesting
String trajectoryQueryTs(DateTime dt) => dt.toUtc().toIso8601String();

/// Shows a bottom sheet displaying livestock GPS trajectory with a time
/// slider for dynamic playback.
///
/// [debugGpsItems] is a test seam (issue #29): when non-null the sheet parses
/// these raw API item maps instead of fetching, so widget tests can pin the
/// trusted/raw rendering against fixed data.
void showTrajectorySheet(
  BuildContext context,
  String livestockId, {
  String? livestockCode,
  String? breedLabel,
  String? deviceName,
  @visibleForTesting List<Map<String, dynamic>>? debugGpsItems,
}) {
  showModalBottomSheet(
    context: context,
    isScrollControlled: true,
    builder: (ctx) => _TrajectorySheet(
      livestockId: livestockId,
      livestockCode: livestockCode,
      breedLabel: breedLabel,
      deviceName: deviceName,
      debugGpsItems: debugGpsItems,
    ),
  );
}
 
/// Shows a device trajectory bottom sheet (admin / GPS quality context).
/// When [useFarmScope] is false (default), loads GPS logs via admin API
/// by deviceId — no farm or livestock scope (GPS quality check context).
/// When [useFarmScope] is true, loads via farm-scoped app API
/// (device overview context, accessible by any authenticated role).
void showDeviceTrajectorySheet(
  BuildContext context,
  int deviceId,
  String deviceCode,
  {bool useFarmScope = false}
) {
  showModalBottomSheet(
    context: context,
    isScrollControlled: true,
    builder: (ctx) => _TrajectorySheet(
      livestockId: '',
      deviceId: deviceId,
      deviceCode: deviceCode,
      useFarmScope: useFarmScope,
    ),
  );
}

/// Time range options for trajectory data loading.
enum _TrajectoryRange { h24, d7, d30, custom }

/// GPS report interval — used to estimate expected point count and decide
/// whether server-side sampling is needed.
/// Current: 30 min. Future: may change to 5 min.
const Duration _gpsReportInterval = Duration(minutes: 30);

/// Maximum points for comfortable slider interaction (physical constraint:
/// phone slider width ~350px, 500 points = 0.7px per point).
const int _maxSliderPoints = 500;

/// Above this point count the drawn polyline is simplified with
/// Douglas–Peucker (issue #29): stride/threshold sampling can still hand the
/// sheet slightly more points than the slider budget, and a naive stride
/// flattens bends. [polylineSimplifyToleranceMeters] keeps the shape within
/// ~30 m of the real track.
const int _simplifyAbovePoints = 500;
const double _simplifyToleranceMeters = 30.0;

/// `MM-dd HH:mm:ss` wall clock for a GPS point timestamp.
///
/// [dt] must already be resolved through [parseApiTime] — the active
/// presentation timezone chain (user override → farm → platform), never the
/// host timezone (issue #30).
String formatTrajectoryStamp(DateTime dt) {
  String two(int v) => v.toString().padLeft(2, '0');
  return '${two(dt.month)}-${two(dt.day)} '
      '${two(dt.hour)}:${two(dt.minute)}:${two(dt.second)}';
}

/// Compute server sampleSize for a given range duration.
/// Returns null (no sampling) when expected points ≤ limit.
int? _computeSampleSize(Duration rangeDuration) {
  final expected = rangeDuration.inSeconds ~/ _gpsReportInterval.inSeconds;
  return expected > _maxSliderPoints ? _maxSliderPoints : null;
}

class _GpsPoint {
  const _GpsPoint({
    required this.lat,
    required this.lng,
    required this.recordedAt,
    this.accuracy,
    this.trusted = true,
    this.untrustedReason,
  });
  final double lat;
  final double lng;
  final DateTime recordedAt;
  final double? accuracy;

  /// Query-time trusted-trajectory verdict (GitLab issue #29). Null in
  /// responses from endpoints that do not mark (admin paths) — treated as
  /// trusted so old payloads keep rendering.
  final bool? trusted;

  /// Why the fix was marked untrusted (SPEED_CEILING / SINGLE_STEP_JUMP /
  /// INVALID_COORD); null when trusted or unmarked.
  final String? untrustedReason;

  bool get isTrusted => trusted ?? true;
}

class _TrajectorySheet extends ConsumerStatefulWidget {
  const _TrajectorySheet({
    required this.livestockId,
    this.livestockCode,
    this.breedLabel,
    this.deviceName,
   this.deviceId,
   this.deviceCode,
   this.useFarmScope = false,
   this.debugGpsItems,
 });
  final String livestockId;
  final String? livestockCode;
  final String? breedLabel;
  final String? deviceName;
 final int? deviceId;
 final String? deviceCode;
 final bool useFarmScope;

  /// Test seam: raw API item maps rendered instead of a network fetch.
  final List<Map<String, dynamic>>? debugGpsItems;

  @override
  ConsumerState<_TrajectorySheet> createState() => _TrajectorySheetState();
}

class _TrajectorySheetState extends ConsumerState<_TrajectorySheet> {
  _TrajectoryRange _range = _TrajectoryRange.h24;
  DateTimeRange? _customRange;

  List<_GpsPoint> _points = [];
  bool _loading = true;

  /// 默认画可信轨迹（GitLab issue #29）：不可信点不进主折线，只以灰色小点
  /// 标记；切到原始轨迹时全部点连线。仅当数据里确实有不可信点时才出切换
  /// Chip，干净数据不添乱。
  bool _trustedOnly = true;

  // Playback state
  int _currentIdx = 0;
  bool _playing = false;
  int _speed = 1;
  Timer? _playTimer;

  // Map state
  SmartTileProvider? _tileProvider;
  final _mapController = MapController();
  bool _followMode = true;
  bool _lastTransformed = false;
  LatLngBounds? _lastBounds;

  @override
  void initState() {
    super.initState();
    _initTileProvider();
    _load();
    // Hardening (GitLab #55): refresh the global fence cache from the
    // server once when the sheet opens, so the boundary drawn here never
    // lingers on a fence deleted elsewhere (e.g. offline replay while the
    // cache was stale).
    ref.read(fenceControllerProvider.notifier).ensureLoaded();
  }

  Future<void> _initTileProvider() async {
    _tileProvider = await loadSmartTileProvider(
      ref,
      onSourceChanged: () {
        if (mounted) setState(() {});
      },
    );
    if (mounted) setState(() {});
  }

  @override
  void dispose() {
    _playTimer?.cancel();
    _tileProvider?.dispose();
    _mapController.dispose();
    super.dispose();
  }

  // === Data loading ===

  Duration get _rangeDuration {
    switch (_range) {
      case _TrajectoryRange.h24:
        return const Duration(hours: 24);
      case _TrajectoryRange.d7:
        return const Duration(days: 7);
      case _TrajectoryRange.d30:
        return const Duration(days: 30);
      case _TrajectoryRange.custom:
        final r = _customRange;
        if (r != null) {
          return r.end.difference(r.start);
        }
        return const Duration(hours: 24);
    }
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final now = DateTime.now();
      late DateTime start;
      // #102: custom mode must query exactly the picked window — the end
      // used to be pinned to `now`, so any past range silently expanded to
      // "start day → today".
      late DateTime end;
      switch (_range) {
        case _TrajectoryRange.h24:
          start = now.subtract(const Duration(hours: 24));
          break;
        case _TrajectoryRange.d7:
          start = now.subtract(const Duration(days: 7));
          break;
        case _TrajectoryRange.d30:
          start = now.subtract(const Duration(days: 30));
          break;
        case _TrajectoryRange.custom:
          final r = _customRange;
          if (r != null) {
            // Defensive swap in case the picker ever yields start > end.
            final (from, to) =
                !r.start.isAfter(r.end) ? (r.start, r.end) : (r.end, r.start);
            start = DateTime(from.year, from.month, from.day);
            // Inclusive of the whole last picked day.
            end = DateTime(to.year, to.month, to.day, 23, 59, 59, 999);
          } else {
            start = now.subtract(const Duration(hours: 24));
            end = now;
          }
          break;
      }
      if (_range != _TrajectoryRange.custom || _customRange == null) {
        end = now;
      }

      final sampleSize = _computeSampleSize(_rangeDuration);
      String ts(DateTime dt) => trajectoryQueryTs(dt);

      List<Map<String, dynamic>> raw;
      if (widget.debugGpsItems != null) {
        // Test seam: fixed data, no network.
        raw = widget.debugGpsItems!;
      } else {
        var url =
           '/livestock/${widget.livestockId}/gps-logs?startTime=${ts(start)}&endTime=${ts(end)}';
       if (sampleSize != null) {
         url += '&sampleSize=$sampleSize';
       }

      // Device mode: admin API (no farm scope); livestock mode: farm-scoped.
      final isDeviceMode = widget.deviceId != null;
      final deviceGpsPath =
          '/devices/${widget.deviceId}/gps-logs'
          '?startTime=${ts(start)}&endTime=${ts(end)}'
          '${sampleSize != null ? '&sampleSize=$sampleSize' : ''}';
      final data = isDeviceMode
          ? (widget.useFarmScope
              ? await ApiClient.instance.farmGet(deviceGpsPath)
              : await ApiClient.instance.get(
                  '/admin/gps-quality$deviceGpsPath'))
          : await ApiClient.instance.farmGet(url);
      final items = data['items'];
        raw = items is List
            ? items.whereType<Map<String, dynamic>>().toList()
            : <Map<String, dynamic>>[];
      }

      final parsed = raw
          .map((m) {
            final lat = (m['latitude'] as num?)?.toDouble();
            final lng = (m['longitude'] as num?)?.toDouble();
            final acc = (m['accuracy'] as num?)?.toDouble();
            // recordedAt is the backend field name; resolve through the
            // presentation-timezone chain instead of the host timezone.
            final timeStr = (m['recordedAt'] ?? m['timestamp']) as String?;
            final recordedAt = parseApiTime(timeStr);
            // Trusted-trajectory verdict from the backend (issue #29);
            // absent flag (old payloads / admin paths) means trusted.
            final trustedFlag = m['trusted'];
            return _GpsPoint(
              lat: lat ?? 0.0,
              lng: lng ?? 0.0,
              recordedAt: recordedAt ?? now,
              accuracy: acc,
              trusted: trustedFlag is bool ? trustedFlag : true,
              untrustedReason: m['untrustedReason'] as String?,
            );
          })
          .where((p) => p.lat != 0.0 || p.lng != 0.0)
          .toList();

      // Sort ascending by recordedAt for correct slider playback order
      parsed.sort((a, b) => a.recordedAt.compareTo(b.recordedAt));

      if (mounted) {
        setState(() {
          _points = parsed;
          _loading = false;
          _currentIdx = parsed.isEmpty ? 0 : parsed.length - 1;
        });
        // Fit camera after data loads
        WidgetsBinding.instance.addPostFrameCallback((_) {
          if (mounted && _points.isNotEmpty) _fitAll();
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  // === Playback ===

  void _play() {
    if (_points.length <= 1) return;
    setState(() => _playing = true);
    final tickMs = (300 / _speed).round().clamp(50, 300);
    _playTimer = Timer.periodic(Duration(milliseconds: tickMs), (_) {
      if (_currentIdx >= _points.length - 1) {
        _pause();
        return;
      }
      setState(() => _currentIdx++);
    });
  }

  void _pause() {
    _playTimer?.cancel();
    _playTimer = null;
    if (mounted) setState(() => _playing = false);
  }

  void _togglePlay() {
    if (_points.length <= 1) return;
    if (_playing) {
      _pause();
    } else {
      if (_currentIdx >= _points.length - 1) {
        setState(() => _currentIdx = 0);
      }
      _play();
    }
  }

  void _setSpeed(int s) {
    setState(() => _speed = s);
    if (_playing) {
      _playTimer?.cancel();
      _playTimer = null;
      _play();
    }
  }

  void _skipStart() {
    _pause();
    setState(() => _currentIdx = 0);
  }

  void _skipEnd() {
    _pause();
    setState(() => _currentIdx = _points.isEmpty ? 0 : _points.length - 1);
  }

  // === Map helpers ===

 void _fitAll() {
   if (_points.isEmpty) return;
   final latLngs = _displayPolyline(_points.length - 1);
   if (latLngs.isEmpty) return;
   final bounds = LatLngBounds.fromPoints(latLngs);
    _fitBounds(bounds);
  }

 /// Fit camera to bounds, expanding degenerate (single-point or zero-span)
 /// bounds to avoid Infinity.round() in flutter_map's zoom calculation.
 void _fitBounds(LatLngBounds bounds) {
    _mapController.fitCamera(
      CameraFit.bounds(bounds: _safeBounds(bounds), padding: const EdgeInsets.all(30)),
    );
  }

  /// Expand degenerate bounds (all points at same coordinate) by a small
  /// epsilon (~50m) to avoid Infinity zoom in flutter_map.
  LatLngBounds _safeBounds(LatLngBounds bounds) {
    var b = bounds;
    if (b.north == b.south && b.east == b.west) {
      const eps = 0.0005;
      b = LatLngBounds(
        LatLng(b.south - eps, b.west - eps),
        LatLng(b.north + eps, b.east + eps),
      );
    }
    return b;
}

  /// Transform decision follows the tiles actually serving the track area:
  /// 高德 online → GCJ-02; local offline/server OSM tiles → none.
  ///
  /// Anchor at the registered farm center when available (issue #39 pattern
  /// from ranch_page): probing the FIRST trajectory fix is unstable because
  /// a drift spike can drag the first fix far off the real coverage area and
  /// shift the whole line (issue #29). Fallback chain: farm center → first
  /// fix → coarse online-source check.
  bool _shouldTransformAtAnchor() {
    final t = _tileProvider;
    if (t == null) return false;
    final center = ref.read(farmSwitcherControllerProvider).activeFarmCenter;
    if (center != null) return t.shouldTransformAt(center);
    if (_points.isEmpty) return t.shouldTransformCoordinates();
    return t.shouldTransformAt(LatLng(_points.first.lat, _points.first.lng));
  }

  /// Points the current mode draws, in ascending raw order up to [idx]:
  /// trusted mode drops untrusted fixes from the polyline (issue #29), raw
  /// mode keeps everything.
  List<_GpsPoint> _displayPoints(int idx) {
    if (_points.isEmpty) return [];
    final end = (idx + 1).clamp(0, _points.length);
    final upTo = _points.sublist(0, end);
    if (!_trustedOnly) return upTo;
    return upTo.where((p) => p.isTrusted).toList();
  }

  /// Polyline for the current mode and playback position [idx]: display set
  /// → Douglas–Peucker simplification when dense (>[_simplifyAbovePoints],
  /// shape-preserving, unlike stride sampling) → coordinate transform.
  List<LatLng> _displayPolyline(int idx) {
    final display = _displayPoints(idx);
    if (display.isEmpty) return [];
    var records = display.map((p) => (lat: p.lat, lng: p.lng)).toList();
    if (records.length > _simplifyAbovePoints) {
      records =
          simplifyPolyline(records, toleranceMeters: _simplifyToleranceMeters);
    }
    final raw = records.map((r) => LatLng(r.lat, r.lng)).toList();
    return _shouldTransformAtAnchor()
        ? CoordTransform.wgs84ToGcj02All(raw)
        : raw;
  }

  /// Raw (WGS-84) records of the current display set — the single source the
  /// polyline and the distance/area cards share, so the numbers always match
  /// what is drawn (issue #29). Measured untransformed: the GCJ-02 offset is
  /// display-only and would skew haversine sums slightly.
  List<({double lat, double lng})> _displayRecords(int idx) =>
      _displayPoints(idx).map((p) => (lat: p.lat, lng: p.lng)).toList();

  /// Current raw fix position (pulse marker), regardless of mode: the slider
  /// walks the raw sequence, and in trusted mode an untrusted current fix is
  /// also marked by its gray dot.
  LatLng? _currentFix(int idx) {
    if (_points.isEmpty) return null;
    final i = idx.clamp(0, _points.length - 1);
    final p = _points[i];
    final raw = LatLng(p.lat, p.lng);
    return _shouldTransformAtAnchor() ? CoordTransform.wgs84ToGcj02(raw) : raw;
  }

  /// Average of ring vertices — label anchor for a fence polygon.
  LatLng _polygonCenter(List<LatLng> points) {
    var lat = 0.0, lng = 0.0;
    for (final p in points) {
      lat += p.latitude;
      lng += p.longitude;
    }
    return LatLng(lat / points.length, lng / points.length);
  }

  String _fmtTime(DateTime dt) {
    // Always include date: 月-日 时:分:秒 — rendered in the presentation
    // timezone resolved at parse time (no host-timezone toLocal() here).
    return formatTrajectoryStamp(dt);
 }

  double _calcArea(List<({double lat, double lng})> points) {
    if (points.length < 3) return 0;
    final lats = points.map((p) => p.lat).toList();
    final lngs = points.map((p) => p.lng).toList();
    final minLat = lats.reduce((a, b) => a < b ? a : b);
    final maxLat = lats.reduce((a, b) => a > b ? a : b);
    final minLng = lngs.reduce((a, b) => a < b ? a : b);
    final maxLng = lngs.reduce((a, b) => a > b ? a : b);
    final latDist = haversineDistance(minLat, minLng, maxLat, minLng);
    final lngDist = haversineDistance(minLat, minLng, minLat, maxLng);
    return (latDist * lngDist) / 1_000_000; // km²
  }

  // === Build ===

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final height = MediaQuery.of(context).size.height * 0.75;

    return SafeArea(
      child: SizedBox(
        height: height,
        child: Column(
          children: [
            // Drag handle
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: Center(
                child: Container(
                  width: 36,
                  height: 4,
                  decoration: BoxDecoration(
                    color: Colors.grey[300],
                    borderRadius: BorderRadius.circular(2),
                  ),
                ),
              ),
            ),
            // Header row
            _buildHeaderRow(l10n),
            const SizedBox(height: AppSpacing.sm),
            // Map (flex: 1)
            Expanded(child: _buildContent(l10n)),
            const SizedBox(height: AppSpacing.sm),
            // Slider
            _buildSliderSection(l10n),
            // Controls
            _buildControls(l10n),
            const SizedBox(height: AppSpacing.xs),
            // Stats
            _buildStats(l10n),
            const SizedBox(height: AppSpacing.sm),
          ],
        ),
      ),
    );
  }

  // === Header row ===

  /// Combined display: "#A001 湘西黄牛 · GPS-3201"
  String get _livestockSummary {
   final parts = <String>[];
    // Device mode: show device code only.
    if (widget.deviceId != null) {
      return widget.deviceCode ?? 'Device #${widget.deviceId}';
    }
    // Livestock mode: code · breed · device name.
    if (widget.livestockCode != null && widget.livestockCode!.isNotEmpty) {
      parts.add('#${widget.livestockCode}');
    }
    if (widget.breedLabel != null && widget.breedLabel!.isNotEmpty) {
      parts.add(widget.breedLabel!);
    }
    if (widget.deviceName != null && widget.deviceName!.isNotEmpty) {
      parts.add(widget.deviceName!);
    }
    return parts.isEmpty ? '#${widget.livestockId}' : parts.join(' · ');
 }

  Widget _buildHeaderRow(AppLocalizations l10n) {
    // MM-DD label for the picked custom range (#102).
    String fmtMd(DateTime d) =>
        '${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

    final rangeLabel = switch (_range) {
      _TrajectoryRange.h24 => l10n.livestockTrajectoryRange24h,
      _TrajectoryRange.d7 => l10n.livestockTrajectoryRange7d,
      _TrajectoryRange.d30 => l10n.livestockTrajectoryRange30d,
      // #102: show the actually picked dates, not a bare "custom" chip.
      _TrajectoryRange.custom => _customRange != null
          ? l10n.livestockTrajectoryRangeCustomDates(
              fmtMd(_customRange!.start), fmtMd(_customRange!.end))
          : l10n.livestockTrajectoryRangeCustom,
    };

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: AppSpacing.lg),
      child: Row(
        children: [
          Text(l10n.livestockTrajectoryTitle,
              style: Theme.of(context).textTheme.titleSmall),
          const SizedBox(width: AppSpacing.sm),
          Expanded(
            child: Text(
              _livestockSummary,
              style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: AppColors.textSecondary,
                  ),
              overflow: TextOverflow.ellipsis,
            ),
          ),
          // Range selector
          PopupMenuButton<_TrajectoryRange>(
            onSelected: (r) async {
              if (r == _TrajectoryRange.custom) {
                final now = DateTime.now();
                final picked = await showDateRangePicker(
                  context: context,
                  firstDate: now.subtract(const Duration(days: 365)),
                  lastDate: now,
                  initialDateRange: DateTimeRange(
                    start: now.subtract(const Duration(hours: 24)),
                    end: now,
                  ),
                );
                if (picked == null) return;
                setState(() {
                  _range = _TrajectoryRange.custom;
                  _customRange = picked;
                });
              } else {
                setState(() => _range = r);
              }
              _load();
            },
            itemBuilder: (ctx) => [
              _rangeMenuItem(l10n.livestockTrajectoryRange24h,
                  _TrajectoryRange.h24),
              _rangeMenuItem(l10n.livestockTrajectoryRange7d,
                  _TrajectoryRange.d7),
              _rangeMenuItem(l10n.livestockTrajectoryRange30d,
                  _TrajectoryRange.d30),
              _rangeMenuItem(l10n.livestockTrajectoryRangeCustom,
                  _TrajectoryRange.custom),
            ],
            child: Container(
              padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.sm, vertical: 4),
              decoration: BoxDecoration(
                color: AppColors.surfaceAlt,
                border: Border.all(color: AppColors.border),
                borderRadius: BorderRadius.circular(6),
              ),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(rangeLabel,
                      style: Theme.of(context).textTheme.labelSmall?.copyWith(
                            color: AppColors.primary,
                            fontWeight: FontWeight.w500,
                          )),
                  const Icon(Icons.arrow_drop_down,
                      size: 16, color: AppColors.primary),
                ],
              ),
            ),
          ),
          IconButton(
            icon: const Icon(Icons.close, size: 20),
            onPressed: () => Navigator.of(context).pop(),
            padding: EdgeInsets.zero,
            constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
          ),
        ],
      ),
    );
  }

  PopupMenuItem<_TrajectoryRange> _rangeMenuItem(
      String label, _TrajectoryRange value) {
    return PopupMenuItem(
      value: value,
      child: Row(
        children: [
          Text(label),
          const Spacer(),
          if (_range == value)
            const Icon(Icons.check, size: 16, color: AppColors.primary),
        ],
      ),
    );
  }

  // === Map content ===

  Widget _buildContent(AppLocalizations l10n) {
    if (_loading) {
      return Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const CircularProgressIndicator(strokeWidth: 2),
            const SizedBox(height: AppSpacing.sm),
            Text(l10n.livestockTrajectoryLoading,
                style: Theme.of(context).textTheme.bodySmall),
          ],
        ),
      );
    }
    if (_points.isEmpty) {
      return Center(child: Text(l10n.livestockTrajectoryEmpty));
    }

    // Main polyline + bounds follow the current mode's display set: in
    // trusted mode drift spikes neither draw nor stretch the camera
    // viewport (issue #29).
    final visible = _displayPolyline(_currentIdx);
    // Degenerate case: every fix untrusted (display set empty) — fall back
    // to the raw points so the camera still centers on the data instead of
    // tripping LatLngBounds' empty-list assert.
    var boundsSource = _displayPolyline(_points.length - 1);
    if (boundsSource.isEmpty) boundsSource = _transformAll(_points);
    final bounds = LatLngBounds.fromPoints(boundsSource);

    // Re-fit camera when tile source switches coordinate system
    final shouldTransform = _shouldTransformAtAnchor();

    // Farm fences: only in farm-scoped contexts (livestock / farm device
    // overview). Admin device mode has no farm scope — skip entirely.
    final fences = (widget.deviceId == null || widget.useFarmScope)
        ? ref.watch(fenceControllerProvider).fences
        : const <FenceItem>[];
    final fenceShapes = [
      for (final fence in fences)
        if (fence.points.length >= 3)
          (
            fence: fence,
            ring: shouldTransform
                ? CoordTransform.wgs84ToGcj02All(fence.points)
                : fence.points,
          ),
    ];
    if (_lastTransformed != shouldTransform) {
      _lastTransformed = shouldTransform;
     _lastBounds = bounds;
     WidgetsBinding.instance.addPostFrameCallback((_) {
       if (mounted && _lastBounds != null) {
          _fitBounds(_lastBounds!);
       }
     });
    }

    // Trail: last 5 visible points highlighted
    final trailStart = visible.length > 5 ? visible.length - 5 : 0;
    final trail = visible.sublist(trailStart);

    final currentPoint = _currentFix(_currentIdx);
    // Grey dots for untrusted fixes of the visible window: kept out of the
    // trusted polyline but still visible so the raw story stays readable
    // (issue #29). Hidden in raw mode — everything draws there anyway.
    final untrustedDots = _trustedOnly
        ? _transformAll([
            for (final p in _visibleRawRange())
              if (!p.isTrusted) p,
          ])
        : const <LatLng>[];

    return Stack(
      children: [
        ClipRRect(
          borderRadius: BorderRadius.circular(10),
          child: FlutterMap(
            mapController: _mapController,
           options: MapOptions(
              initialCameraFit:
                  CameraFit.bounds(bounds: _safeBounds(bounds), padding: const EdgeInsets.all(30)),
           ),
            children: [
              TileLayer(
                key: ValueKey(_tileProvider?.activeSourceName),
                tileProvider: _tileProvider,
                urlTemplate: '',
              ),
              if (fenceShapes.isNotEmpty) ...[
                PolygonLayer(
                  polygons: [
                    for (final shape in fenceShapes)
                      Polygon(
                        points: shape.ring,
                        color:
                            Color(shape.fence.colorValue).withValues(alpha: 0.15),
                        borderColor: Color(shape.fence.colorValue),
                        borderStrokeWidth: 2,
                      ),
                  ],
                ),
                MarkerLayer(
                  markers: [
                    for (final shape in fenceShapes)
                      Marker(
                        point: _polygonCenter(shape.ring),
                        width: 120,
                        height: 24,
                        child: _FenceNameChip(
                          name: shape.fence.name,
                          colorValue: shape.fence.colorValue,
                        ),
                      ),
                  ],
                ),
              ],
              if (visible.length > 1)
                PolylineLayer(
                  polylines: [
                    Polyline(
                      points: visible,
                      color: AppColors.primary,
                      strokeWidth: 3.5,
                    ),
                  ],
                ),
              if (trail.length > 1)
                PolylineLayer(
                  polylines: [
                    Polyline(
                      points: trail,
                      color: AppColors.accent,
                      strokeWidth: 4.5,
                    ),
                  ],
                ),
              MarkerLayer(
                markers: [
                  for (final dot in untrustedDots)
                    Marker(
                      point: dot,
                      width: 8,
                      height: 8,
                      child: Container(
                        decoration: BoxDecoration(
                          color: Colors.grey,
                          shape: BoxShape.circle,
                          border:
                              Border.all(color: Colors.white, width: 1),
                        ),
                      ),
                    ),
                  if (visible.isNotEmpty)
                    Marker(
                      point: visible.first,
                      width: 14,
                      height: 14,
                      child: Container(
                        decoration: BoxDecoration(
                          color: AppColors.accent,
                          shape: BoxShape.circle,
                          border:
                              Border.all(color: Colors.white, width: 2),
                        ),
                      ),
                    ),
                  if (currentPoint != null)
                    Marker(
                      point: currentPoint,
                      width: 20,
                      height: 20,
                      child: const _PulseMarker(),
                    ),
                ],
              ),
            ],
          ),
        ),
        // Trusted/raw toggle (issue #29): only when the data actually has
        // untrusted fixes — clean trajectories need no mode switch.
        if (_points.any((p) => !p.isTrusted))
          Positioned(
            top: 8,
            left: 8,
            child: _modeToggleChip(l10n),
          ),
        // Map overlay buttons
        Positioned(
          top: 8,
          right: 8,
          child: Column(
            children: [
              _overlayButton(
                Icons.gps_fixed,
                _followMode,
                () => setState(() {
                  _followMode = !_followMode;
                  if (_followMode && currentPoint != null) {
                    _mapController.move(currentPoint,
                        _mapController.camera.zoom);
                  }
                }),
              ),
              const SizedBox(height: 4),
              _overlayButton(
                Icons.fit_screen_outlined,
                false,
                _fitAll,
                alwaysActive: false,
              ),
            ],
          ),
        ),
      ],
    );
  }

  /// Raw fixes of the visible playback window (0..idx), ascending.
  List<_GpsPoint> _visibleRawRange() {
    final end = (_currentIdx + 1).clamp(0, _points.length);
    return _points.sublist(0, end);
  }

  /// Transform a raw point list per the anchored decision (no-op on empty).
  List<LatLng> _transformAll(List<_GpsPoint> points) {
    if (points.isEmpty) return [];
    final raw = points.map((p) => LatLng(p.lat, p.lng)).toList();
    return _shouldTransformAtAnchor()
        ? CoordTransform.wgs84ToGcj02All(raw)
        : raw;
  }

  /// 可信/原始双态 Chip：当前态显示自己（可信态 → 「可信轨迹」），点击切换。
  Widget _modeToggleChip(AppLocalizations l10n) {
    final active = _trustedOnly;
    return GestureDetector(
      onTap: () => setState(() => _trustedOnly = !_trustedOnly),
      child: Container(
        padding:
            const EdgeInsets.symmetric(horizontal: AppSpacing.sm, vertical: 4),
        decoration: BoxDecoration(
          color: Colors.white.withValues(alpha: 0.92),
          border: Border.all(
              color: active ? AppColors.primary : AppColors.border),
          borderRadius: BorderRadius.circular(6),
          boxShadow: const [BoxShadow(color: Colors.black12, blurRadius: 3)],
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(
              active ? Icons.verified_outlined : Icons.route_outlined,
              size: 14,
              color: active ? AppColors.primary : AppColors.textSecondary,
            ),
            const SizedBox(width: 4),
            Text(
              active
                  ? l10n.trajectoryTrustedToggle
                  : l10n.trajectoryRawToggle,
              style: Theme.of(context).textTheme.labelSmall?.copyWith(
                    color: active ? AppColors.primary : AppColors.textSecondary,
                    fontWeight: FontWeight.w500,
                  ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _overlayButton(
      IconData icon, bool active, VoidCallback onTap,
      {bool alwaysActive = true}) {
    return GestureDetector(
      onTap: onTap,
      child: Container(
        width: 30,
        height: 30,
        decoration: BoxDecoration(
          color: AppColors.surfaceAlt,
          border: Border.all(
              color: active ? AppColors.primary : AppColors.border),
          borderRadius: BorderRadius.circular(6),
        ),
        child: Icon(icon,
            size: 16,
            color: active ? AppColors.primary : AppColors.textSecondary),
      ),
    );
  }

  // === Slider section ===

  Widget _buildSliderSection(AppLocalizations l10n) {
    if (_points.isEmpty) return const SizedBox.shrink();
    final max = _points.length - 1;
    final cur = _points[_currentIdx.clamp(0, max)];
    final canInteract = _points.length > 1;

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: AppSpacing.lg),
      child: Column(
        children: [
          // Current time
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Text(l10n.livestockTrajectoryCurrentTime,
                  style: Theme.of(context).textTheme.labelSmall?.copyWith(
                        color: AppColors.textSecondary,
                      )),
              const SizedBox(width: AppSpacing.xs),
              Text(_fmtTime(cur.recordedAt),
                  style: Theme.of(context).textTheme.bodySmall?.copyWith(
                        fontWeight: FontWeight.w600,
                        color: AppColors.primary,
                      )),
            ],
          ),
          // Slider
          if (canInteract)
            Slider(
              value: _currentIdx.toDouble().clamp(0, max.toDouble()),
              min: 0,
              max: max.toDouble(),
              divisions: max,
              activeColor: AppColors.primary,
              inactiveColor: AppColors.border,
              onChanged: (v) {
                if (_playing) _pause();
                setState(() => _currentIdx = v.round());
              },
            )
         else
           Padding(
             padding: const EdgeInsets.symmetric(vertical: AppSpacing.sm),
              child: Text(_fmtTime(cur.recordedAt),
                 style: Theme.of(context).textTheme.labelSmall),
           ),
          // Start / end labels
          if (_points.isNotEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: AppSpacing.sm),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
               children: [
                  Text(_fmtTime(_points.first.recordedAt),
                     style: Theme.of(context).textTheme.labelSmall?.copyWith(
                           color: AppColors.textSecondary,
                           fontSize: 10,
                         )),
                  Text(_fmtTime(_points.last.recordedAt),
                     style: Theme.of(context).textTheme.labelSmall?.copyWith(
                           color: AppColors.textSecondary,
                           fontSize: 10,
                         )),
               ],
              ),
            ),
        ],
      ),
    );
  }

  // === Playback controls ===

  Widget _buildControls(AppLocalizations l10n) {
    if (_points.isEmpty) return const SizedBox.shrink();
    final canPlay = _points.length > 1;
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: AppSpacing.lg),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          IconButton(
            icon: const Icon(Icons.skip_previous, size: 20),
            onPressed: canPlay ? _skipStart : null,
            padding: EdgeInsets.zero,
            constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
            color: AppColors.textSecondary,
          ),
          GestureDetector(
            onTap: canPlay ? _togglePlay : null,
            child: Container(
              width: 40,
              height: 40,
              decoration: BoxDecoration(
                color: canPlay ? AppColors.primary : AppColors.border,
                shape: BoxShape.circle,
              ),
              child: Icon(
                _playing ? Icons.pause : Icons.play_arrow,
                color: Colors.white,
                size: 20,
              ),
            ),
          ),
          IconButton(
            icon: const Icon(Icons.skip_next, size: 20),
            onPressed: canPlay ? _skipEnd : null,
            padding: EdgeInsets.zero,
            constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
            color: AppColors.textSecondary,
          ),
          const SizedBox(width: AppSpacing.sm),
          // Speed selector
          for (final s in [1, 2, 4, 8]) ...[
            GestureDetector(
              onTap: () => _setSpeed(s),
              child: Container(
                padding: const EdgeInsets.symmetric(
                    horizontal: 7, vertical: 3),
                decoration: BoxDecoration(
                  color: _speed == s ? AppColors.primary : AppColors.surfaceAlt,
                  border: Border.all(
                      color: _speed == s
                          ? AppColors.primary
                          : AppColors.border),
                  borderRadius: BorderRadius.circular(5),
                ),
                child: Text(
                  '${s}x',
                  style: TextStyle(
                    fontSize: 11,
                    fontWeight: FontWeight.w500,
                    color: _speed == s
                        ? Colors.white
                        : AppColors.textSecondary,
                  ),
                ),
              ),
            ),
            if (s != 8) const SizedBox(width: 3),
          ],
        ],
      ),
    );
  }

  // === Stats ===

  Widget _buildStats(AppLocalizations l10n) {
    if (_points.isEmpty) return const SizedBox.shrink();
    // Stats measure the same display set the polyline draws (issue #29):
    // trusted mode accumulates trusted segments only, so a 500 m drift
    // excursion no longer lands in the distance card.
    final records = _displayRecords(_currentIdx);
    final distance = totalPathDistance(records);
    final area = _calcArea(records);

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: AppSpacing.lg),
      child: Row(
        children: [
          _statCard(
            l10n.livestockTrajectoryPoints,
            '${records.length}/${_points.length}',
          ),
          const SizedBox(width: AppSpacing.xs),
          _statCard(
            l10n.livestockTrajectoryDistance,
            '${(distance / 1000).toStringAsFixed(2)} km',
          ),
          const SizedBox(width: AppSpacing.xs),
          _statCard(
            l10n.livestockTrajectoryRange,
            '${area.toStringAsFixed(2)} km²',
          ),
        ],
      ),
    );
  }

  Widget _statCard(String label, String value) {
    return Expanded(
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 6, horizontal: 4),
        decoration: BoxDecoration(
          color: AppColors.surfaceAlt,
          border: Border.all(color: AppColors.border),
          borderRadius: BorderRadius.circular(8),
        ),
        child: Column(
          children: [
            Text(label,
                style: Theme.of(context).textTheme.labelSmall?.copyWith(
                      fontSize: 10,
                      color: AppColors.textSecondary,
                    ),
                textAlign: TextAlign.center),
            const SizedBox(height: 2),
            Text(value,
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                      fontWeight: FontWeight.w700,
                      color: AppColors.primary,
                      fontSize: 13,
                    ),
                textAlign: TextAlign.center),
          ],
        ),
      ),
    );
  }
}

/// Name chip drawn at a fence polygon center (same look as the ranch map).
class _FenceNameChip extends StatelessWidget {
  const _FenceNameChip({required this.name, required this.colorValue});

  final String name;
  final int colorValue;

  @override
  Widget build(BuildContext context) {
    final accent = Color(colorValue);
    return IgnorePointer(
      child: FittedBox(
        fit: BoxFit.scaleDown,
        child: Container(
          constraints: const BoxConstraints(maxWidth: 116),
          padding: const EdgeInsets.symmetric(
            horizontal: AppSpacing.sm,
            vertical: 2,
          ),
          decoration: BoxDecoration(
            color: Colors.white.withValues(alpha: 0.92),
            borderRadius: BorderRadius.circular(AppSpacing.sm),
            border: Border.all(color: accent.withValues(alpha: 0.45)),
            boxShadow: const [BoxShadow(color: Colors.black26, blurRadius: 3)],
          ),
          child: Text(
            name,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            textAlign: TextAlign.center,
            style: Theme.of(context).textTheme.labelLarge?.copyWith(
                  fontSize: 11,
                  fontWeight: FontWeight.w600,
                  color: AppColors.textPrimary,
                ),
          ),
        ),
      ),
    );
  }
}

/// Pulsing marker widget for current GPS position.
class _PulseMarker extends StatefulWidget {
  const _PulseMarker();

  @override
  State<_PulseMarker> createState() => _PulseMarkerState();
}

class _PulseMarkerState extends State<_PulseMarker>
    with SingleTickerProviderStateMixin {
  late AnimationController _controller;

  @override
  void initState() {
    super.initState();
    _controller = AnimationController(
      duration: const Duration(milliseconds: 1500),
      vsync: this,
    )..repeat();
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Stack(
        alignment: Alignment.center,
        children: [
          AnimatedBuilder(
            animation: _controller,
            builder: (_, child) {
              final scale = 1.0 + _controller.value * 1.5;
              return Opacity(
                opacity: (1 - _controller.value) * 0.4,
                child: Transform.scale(
                  scale: scale,
                  child: child,
                ),
              );
            },
            child: Container(
              width: 12,
              height: 12,
              decoration: const BoxDecoration(
                color: AppColors.primary,
                shape: BoxShape.circle,
              ),
            ),
          ),
          Container(
            width: 12,
            height: 12,
            decoration: BoxDecoration(
              color: AppColors.primary,
              shape: BoxShape.circle,
              border: Border.all(color: Colors.white, width: 2),
            ),
          ),
        ],
      ),
    );
  }
}
