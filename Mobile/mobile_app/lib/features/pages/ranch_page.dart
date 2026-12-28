import 'dart:async';

import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:latlong2/latlong.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/map/map_constants.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/tile_source_watermark.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/map/farm_map_center.dart';
import 'package:hkt_livestock_agentic/core/map/fence_camera.dart';
import 'package:hkt_livestock_agentic/core/permissions/role_permission.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/track_draft_area.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_scope.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_status_banner.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/twin_overview/presentation/twin_overview_controller.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_widget.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_type_labels.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/data/alerts_api_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alert_workbench_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_workbench_detail_sheet.dart';
import 'package:hkt_livestock_agentic/features/epidemic/presentation/widgets/mark_diseased_alert_entry.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_detail_sheet.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_workbench_view.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/widgets/trajectory_sheet.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/livestock_map_marker.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_fence_tab.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/livestock_detail_sheet.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/fence_buffer_layer.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/site_map_layers.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_summary_tile.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/health_scene_tile.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class RanchPage extends ConsumerStatefulWidget {
  const RanchPage({super.key});

  @override
  ConsumerState<RanchPage> createState() => _RanchPageState();
}

class _RanchPageState extends ConsumerState<RanchPage>
    with TickerProviderStateMixin {
  final _mapController = MapController();
  SmartTileProvider? _tileProvider;
  String? _selectedFenceId;

  /// flutter_map polygon hit notifier: tapping a fence polygon selects it
  /// (integration-test feedback 2026-11-13 — the buffer band only shows for
  /// the selected fence, so tapping the fence on the map must select it too,
  /// not just the list row).
  // flutter_map 8's LayerHitNotifier is a ValueNotifier (not a callback):
  // the layer writes .value on hit/miss. Nobody LISTENS to it — the page
  // only reads it at press time ([_handleMapPointerDown]); the polygon
  // painter also runs its hit test on plain mouse hover moves, so a
  // listening pipeline would select/restores fences while the cursor
  // merely travels across the map (web regression reported on test,
  // 2026-12-16: the camera swung between the fence fit and the whole-farm
  // view on every mouse move).
  late final _FenceHitNotifier _fenceTapNotifier = _FenceHitNotifier();

  /// hitTestSeq snapshot taken after the previous dispatched pointer event.
  /// Flutter hit-tests every pointer event BEFORE dispatching it, so by the
  /// time [_handleMapPointerDown] runs, the down's own painter hit test has
  /// already written the notifier. "hitTestSeq moved since the previous
  /// pointer event" therefore means the press itself ran the polygon hit
  /// test — as opposed to a press on an absorbing child (livestock marker),
  /// which skips the polygon painter and must leave the selection pipeline
  /// untouched (parity with the marker's own sheet handling).
  int _seenHitTestSeq = -1;

  /// Press on the map (MapOptions.onPointerDown): select the pressed fence
  /// and fit the camera to it (c7228e8a), or on a miss clear the selection
  /// and restore the whole-farm view.
  //
  // Press time, not MapOptions.onTap time: the single-tap callback is
  // delayed behind the double-tap detection window and swallowed outright
  // by a second tap (GitLab #59 round 2, deployed-build verification
  // 2026-12-14) — the natural "select, then press away" rhythm would break
  // again. Press time is immune to both.
  //
  // Press time, not notifier-listener time: the painter hit tests plain
  // hover moves too, so a listening pipeline could not tell a press from
  // cursor travel (the web regression above).
  void _handleMapPointerDown() {
    final pressRanHitTest = _fenceTapNotifier.hitTestSeq != _seenHitTestSeq;
    _seenHitTestSeq = _fenceTapNotifier.hitTestSeq;
    if (!pressRanHitTest) return;
    final fenceId = _fenceTapNotifier.latestHitValues.firstOrNull;
    if (fenceId == null) {
      // Blank press: clear the selection and bring the whole-farm view
      // back (GitLab #59 acceptance). No selection → nothing to do.
      if (_selectedFenceId == null) return;
      setState(() {
        _selectedFenceId = null;
        _restoreFarmCamera(_mapFences, _mapShouldTransform);
      });
      return;
    }
    if (_selectedFenceId == fenceId) return;
    setState(() {
      _selectedFenceId = fenceId;
      final fence = _mapFences.where((f) => f.id == fenceId).firstOrNull;
      if (fence != null) {
        _fitCameraToFence(fence, _mapShouldTransform);
      }
    });
  }

  /// Refreshes the seq snapshot for pointer events that do not start a
  /// press, so the next press's freshness check cannot mistake a hover
  /// hit test for its own.
  void _bumpSeenHitTestSeq() {
    _seenHitTestSeq = _fenceTapNotifier.hitTestSeq;
  }

  /// Test seam: drives the same press pipeline the polygon layer's painter
  /// feeds ([hitFenceId] null = blank-press miss), without needing a
  /// pixel-accurate gesture in the widget-test environment.
  @visibleForTesting
  void debugHandlePolygonHit({String? hitFenceId}) {
    // Record through the same notifier state the painter writes: the
    // record bumps hitTestSeq unconditionally — a plain ValueNotifier
    // would dedup an equal rewrite (e.g. the miss after the painter
    // already recorded null), and the press gate keys on the seq, not the
    // notification.
    _fenceTapNotifier.debugRecordHitTest(hitFenceId: hitFenceId);
    _handleMapPointerDown();
  }

  /// Map-layer inputs as of the latest build. The press gate
  /// ([_handleMapPointerDown]) runs outside build with no element context,
  /// so it reads these to resolve the pressed fence and the tile datum for
  /// the camera fit.
  List<RanchFenceData> _mapFences = const [];
  bool _mapShouldTransform = false;

  /// Fits the camera to one fence (c7228e8a): bounds above the bottom
  /// sheet when the ring is drawable, center-move for degenerate rings.
  /// Shared by the fence-list selection callback and the map-tap selection
  /// (GitLab #59 wiring) so both entries keep identical framing.
  void _fitCameraToFence(RanchFenceData fence, bool shouldTransform) {
    if (fence.points.length >= 3) {
      _mapController.fitCamera(
        CameraFit.bounds(
          bounds: LatLngBounds.fromPoints(
            fenceDisplayPoints(
              fence.points,
              gcjTiles: shouldTransform,
            ),
          ),
          padding: EdgeInsets.fromLTRB(
            48,
            48,
            48,
            _sheetOcclusionHeight(context) + 16,
          ),
          maxZoom: 16,
        ),
      );
      return;
    }
    // Degenerate ring (< 3 vertices): center on it.
    final center = fenceDisplayCenter(
      fence.points,
      gcjTiles: shouldTransform,
    );
    if (center != null) {
      _mapController.move(center, 16.0);
    }
  }

  String? _centeredFarmId;
  int _sheetTab = 0; // 0=overview, 1=fence, 2=alerts

  int _sheetSnap = 1; // 0=peek(tabs only), 1=half(40%), 2=full(85%)
  late final AnimationController _breathingController;
  Timer? _freshnessTicker;
  DateTime _freshnessNow = DateTime.now();

  @override
  void initState() {
    super.initState();
    _breathingController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1500),
    );
    _initTileProvider();
    _freshnessTicker = Timer.periodic(const Duration(seconds: 1), (_) {
      if (!mounted) return;
      // Issue #25: while a route transition covers/replaces this page (the
      // outgoing side of a slide transition still composites on iOS), stop
      // repainting the map so its texture cannot ghost onto the new tab.
      final routeCurrent = ModalRoute.of(context)?.isCurrent ?? true;
      if (!routeCurrent) {
        if (_breathingController.isAnimating) _breathingController.stop();
        return;
      }
      if (_selectedFenceId != null && !_breathingController.isAnimating) {
        _breathingController.repeat(reverse: true);
      }
      setState(() => _freshnessNow = DateTime.now());
    });
  }

  Future<void> _initTileProvider() async {
    _tileProvider = await loadSmartTileProvider(
      ref,
      onSourceChanged: () {
        if (context.mounted) setState(() {});
      },
    );
    if (context.mounted) setState(() {});
  }

  @override
  void dispose() {
    _tileProvider?.dispose();
    _freshnessTicker?.cancel();
    _breathingController.dispose();
    _mapController.dispose();
    _fenceTapNotifier.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final asyncData = ref.watch(ranchControllerProvider);
    final farmName = ref.watch(farmSwitcherControllerProvider).activeFarmName;
    final activeFarmId = ref.watch(farmSwitcherControllerProvider).activeFarmId;
    final role = ref.watch(sessionControllerProvider).role;
    ref.listen(signalSyncControllerProvider, (previous, next) {
      if (!next.mapLoaded) return;
      if (previous?.cursor == next.cursor) return;
      ref.read(ranchControllerProvider.notifier).silentRefresh();
      ref.read(alertSummaryControllerProvider.notifier).silentRefresh();
    });

    return Scaffold(
      key: const Key('page-ranch'),
      appBar: AppBar(
        title: Text(farmName.isNotEmpty ? farmName : l10n.navRanch),
        actions: const [
          FarmSwitcher(),
          SizedBox(width: AppSpacing.sm),
        ],
      ),
      body: SignalSyncScope(
        mode: SignalSyncMode.map,
        child: asyncData.when(
          data: (overview) =>
              _buildMapWithSheet(context, overview, role, activeFarmId),
          loading: () => _buildSkeletonMap(context),
          error: (e, _) => _buildError(context, e.toString()),
        ),
      ),
    );
  }

  Widget _buildMapWithSheet(
    BuildContext context,
    RanchOverview overview,
    dynamic role,
    String? activeFarmId,
  ) {
    final canManage = role != null && RolePermission.canEditFence(role);
    final signalState = ref.watch(signalSyncControllerProvider);
    final signalPositions = ref.watch(ranchMapPositionsProvider);
    final signalByLivestock = ref.watch(ranchMapSignalsProvider);
    // Signal-geometry fences carry no generation provenance of their own;
    // merge it from the overview payload by fence id so the detail card's
    // "generation source" section can render (spec §4.3).
    final metaById = {
      for (final f in overview.fences) f.id: f.generationMetadata,
    };
    // Same merge pattern for the buffer ring: signal geometry only carries
    // the fence body, so the backend JTS bufferPolygon (the exact geometry
    // the alert engine tests against, NIX-412) is merged by fence id —
    // otherwise FenceBufferLayer silently skips every fence.
    final bufferById = {
      for (final f in overview.fences) f.id: f.bufferPoints,
    };
    final liveSignalFences = ref
        .watch(ranchMapGeometryProvider)
        .values
        .map((s) => _signalFenceToRanchFence(
              s,
              metaById[s.fenceId],
              bufferById[s.fenceId],
            ))
        .toList();
    // Permission-denied fallback (ruling 2026-11-24): when the live-signal
    // endpoint refuses this identity (e.g. a B2B admin without farm
    // membership), paint the fences the ranch overview already delivered —
    // same geometry, snapshot counts, no live status — instead of an empty map.
    // Issue #26 extends the same fallback to the window before the first
    // successful live frame: until then the signal store holds no geometry,
    // so without it the fence section rendered as a title with no rows.
    final fences = liveSignalFences.isNotEmpty
        ? liveSignalFences
        // No successful live frame yet — first login, a farm switch, or a
        // first fetch that failed/timed out: show the overview snapshot
        // instead of an empty map and list (issue #26); the first live frame
        // replaces it.
        : !signalState.mapLoaded || signalState.forbidden
        ? overview.fences
        : const <RanchFenceData>[];
    // Transform decision follows the tiles actually serving the farm area:
    // 高德 online → GCJ-02, local offline/server OSM tiles → none.
    final refPoint =
        fences.isNotEmpty && fences.first.points.isNotEmpty
        ? fences.first.points.first
        : overview.livestockMarkers.isNotEmpty
        ? overview.livestockMarkers.first.toLatLng()
        : null;
    final shouldTransform = refPoint != null
        ? (_tileProvider?.shouldTransformAt(refPoint) ?? false)
        // Empty farm (no fences, no livestock): anchor the per-tile decision
        // at the registered farm center instead of the coarse online-source
        // check — the coarse check ignores local mbtiles coverage and would
        // mis-transform WGS-84 offline tiles under 高德 online (issue #39,
        // same anchor precedent as fence_form_page NIX-237).
        : _shouldTransformAtFarmCenter();
    // T3: include the livestock markers that are about to be rendered, so the
    // first framing can never crop animals that stand outside the fence rings
    // (e.g. south of them) below the bottom-sheet edge.
    final rawLivestockPoints = signalState.mapLoaded && signalPositions.isNotEmpty
        ? [
            for (final entry in signalPositions.entries)
              if (entry.value.freshness != SignalFreshness.missing &&
                  entry.value.latitude != 0 &&
                  entry.value.longitude != 0)
                LatLng(entry.value.latitude, entry.value.longitude),
          ]
        : [
            for (final m in overview.livestockMarkers)
              if (m.latitude != 0 && m.longitude != 0) m.toLatLng(),
          ];
    final fitLivestockPoints = shouldTransform
        ? [for (final point in rawLivestockPoints) CoordTransform.wgs84ToGcj02(point)]
        : rawLivestockPoints;
    _centerOnFarmOnce(
      overview,
      activeFarmId,
      shouldTransform,
      fitLivestockPoints,
    );
    // Keep the tap-listener's view of the layer inputs current (GitLab #59
    // wiring): assignments only — no rebuild loop.
    _mapFences = fences;
    _mapShouldTransform = shouldTransform;

    if (_selectedFenceId != null) {
      if (!_breathingController.isAnimating) {
        _breathingController.repeat(reverse: true);
      }
    } else {
      if (_breathingController.isAnimating) {
        _breathingController.stop();
        _breathingController.value = 0;
      }
    }

    // Fence status is authoritative in Signal Store; overview alerts remain
    // only for the transition-period bottom-sheet lists.
    final fenceStatusMap = {
      for (final entry in signalByLivestock.entries)
        if (entry.value.fence.status != 'NORMAL')
          entry.key: entry.value.fence.status,
    };
    final signalOutsideFenceCount = _outsideFenceLivestock(overview).length;
    final signalNoPositionCodes = [
      for (final entry in signalByLivestock.entries)
        if (signalPositions[entry.key] == null ||
            signalPositions[entry.key]!.freshness == SignalFreshness.missing ||
            signalPositions[entry.key]!.freshness == SignalFreshness.stale)
          entry.value.livestockCode,
    ]..sort();

    return Stack(
      children: [
        // Map layer
        FlutterMap(
          mapController: _mapController,
          options: MapOptions(
            initialCenter:
                _activeFarmCenter(shouldTransform) ?? MapConstants.mapCenter,
            initialZoom: MapConstants.defaultZoom,
            onPointerDown: (_, __) => _handleMapPointerDown(),
            // Non-press pointer events only refresh the seq snapshot; the
            // hover callback exists so cursor travel cannot leave a stale
            // snapshot behind (see _seenHitTestSeq).
            onPointerUp: (_, __) => _bumpSeenHitTestSeq(),
            onPointerCancel: (_, __) => _bumpSeenHitTestSeq(),
            onPointerHover: (_, __) => _bumpSeenHitTestSeq(),
          ),
          children: [
            TileLayer(
              key: ValueKey(_tileProvider?.activeSourceName),
              tileProvider: _tileProvider ?? _PlaceholderTileProvider(),
              urlTemplate: '',
            ),
            SiteMapLayers(shouldTransform: shouldTransform),
            if (_selectedFenceId == null)
              PolygonLayer<String>(
                hitNotifier: _fenceTapNotifier,
                polygons: [
                  for (final fence in fences)
                    Polygon<String>(
                      points: shouldTransform
                          ? CoordTransform.wgs84ToGcj02All(fence.points)
                          : fence.points,
                      color: Color(fence.colorValue).withValues(alpha: 0.15),
                      borderColor: Color(fence.colorValue),
                      borderStrokeWidth: 2,
                      // 点围栏多边形即可选中（2026-11-13 集成测试反馈：聚焦
                      // 后缓冲带只在选中时显示，而此前只有列表项能选中——
                      // 地图点围栏必须同样可达）。
                      hitValue: fence.id,
                    ),
                ],
              )
            else
              AnimatedBuilder(
                animation: _breathingController,
                builder: (context, _) => PolygonLayer<String>(
                  hitNotifier: _fenceTapNotifier,
                  polygons: [
                    for (final fence in fences)
                      Polygon<String>(
                        points: shouldTransform
                            ? CoordTransform.wgs84ToGcj02All(fence.points)
                            : fence.points,
                        color: fence.id == _selectedFenceId
                            ? Color(fence.colorValue).withValues(
                                alpha: 0.3 + 0.1 * _breathingController.value,
                              )
                            : Color(fence.colorValue).withValues(alpha: 0.08),
                        borderColor: fence.id == _selectedFenceId
                            ? Color(fence.colorValue)
                            : Color(fence.colorValue).withValues(alpha: 0.4),
                        borderStrokeWidth: fence.id == _selectedFenceId
                            ? 3.0 + 1.5 * _breathingController.value
                            : 1.5,
                        hitValue: fence.id,
                      ),
                  ],
                ),
              ),
            // 缓冲带聚焦当前关注对象（2026-11-13 用户裁决）：只在选中某个
            // 围栏时显示该围栏的 50m 预警缓冲带（几何单源 NIX-412：外环
            // 用后端 JTS bufferPolygon，与告警判定同一份几何）。
            if (_selectedFenceId != null)
              FenceBufferLayer(
                fences: [
                  for (final fence in fences)
                    if (fence.id == _selectedFenceId) fence,
                ],
                shouldTransform: shouldTransform,
              ),
            MarkerLayer(
              markers: [
                // Fence name labels
                for (final fence in fences)
                  if (fence.points.isNotEmpty)
                    Marker(
                      point: _fenceCenter(
                        shouldTransform
                            ? CoordTransform.wgs84ToGcj02All(fence.points)
                            : fence.points,
                      ),
                      width: 120,
                      height: 28,
                      child: _FenceMapNameChip(
                        name: fence.name,
                        colorValue: fence.colorValue,
                        selected: fence.id == _selectedFenceId,
                      ),
                    ),
                // Livestock markers are owned by Signal Store in Phase 1b.
                // Before the first live frame (or when it holds no positions)
                // fall back to the ranch-overview snapshot (issue #26 pattern;
                // acceptance F1: the fixture farm showed fences but no animals).
                if (signalState.mapLoaded && signalPositions.isNotEmpty)
                  for (final entry in signalPositions.entries)
                    ...() {
                      final position = entry.value;
                      final signal = signalByLivestock[entry.key];
                      if (signal == null || position.freshness == 'MISSING') {
                        return const <Marker>[];
                      }
                      final marker = RanchLivestockMarker(
                        livestockId: signal.livestockId,
                        livestockCode: signal.livestockCode,
                        latitude: position.latitude,
                        longitude: position.longitude,
                        healthStatus: signal.health.status,
                        primaryAlert:
                            signal.health.activeAlertTypes.firstOrNull ?? '',
                        hasHealthTicket:
                            signal.hasHealthAlert ||
                            signal.ai.status == 'ALERT',
                      );
                      final effectiveFreshness = position.effectiveFreshness(
                        _freshnessNow,
                      );
                      final opacity = livestockPositionOpacity(
                        effectiveFreshness,
                      );
                      return [
                        Marker(
                          point: shouldTransform
                              ? CoordTransform.wgs84ToGcj02(marker.toLatLng())
                              : marker.toLatLng(),
                          width: 32,
                          height: 32,
                          child: Opacity(
                            opacity: opacity,
                            child: LivestockMapMarker(
                              key: Key('livestock-${marker.livestockId}'),
                              livestockCode: marker.livestockCode,
                              healthStatus: marker.healthStatus,
                              primaryAlert: marker.primaryAlert,
                              hasHealthTicket: marker.hasHealthTicket,
                              fenceStatus: signal.fence.status,
                              aiStatus: signal.ai.status,
                              presenceStatus: signal.presence.status,
                              onTap: () => _showLivestockDetail(
                                context,
                                marker,
                                overview,
                              ),
                            ),
                          ),
                        ),
                      ];
                    }()
                else
                  for (final marker in overview.livestockMarkers)
                    Marker(
                      point: shouldTransform
                          ? CoordTransform.wgs84ToGcj02(marker.toLatLng())
                          : marker.toLatLng(),
                      width: 32,
                      height: 32,
                      child: LivestockMapMarker(
                        key: Key('livestock-overview-${marker.livestockId}'),
                        livestockCode: marker.livestockCode,
                        healthStatus: marker.healthStatus,
                        primaryAlert: marker.primaryAlert,
                        hasHealthTicket: marker.hasHealthTicket,
                        fenceStatus:
                            _overviewFenceStatus(overview, marker.livestockId),
                        aiStatus: 'NONE',
                        presenceStatus: 'NORMAL',
                        onTap: () => _showLivestockDetail(
                          context,
                          marker,
                          overview,
                        ),
                      ),
                    ),
              ],
            ),
          ],
        ), // end FlutterMap Stack

        // Ranch-only: the fence list/map above may show the overview snapshot
        // while the first live frame is still owed, so the page opts into the
        // banner's "connecting" notice (issue #26).
        const Positioned(
          left: 0,
          right: 0,
          top: 0,
          child: SignalSyncStatusBanner(showConnecting: true),
        ),

        // Bottom sheet with segmented tabs (overview / fence / alerts)
        Positioned(
          left: 0,
          right: 0,
          bottom: 0,
          child: _buildBottomSheet(
            context,
            overview,
            canManage,
            shouldTransform: shouldTransform,
            fenceStatusMap: fenceStatusMap,
            outsideFenceCount: signalOutsideFenceCount,
            noPositionCodes: signalNoPositionCodes,
            fences: fences,
            signalLivestockTotal: signalByLivestock.length,
          ),
        ),
        TileSourceWatermark(provider: _tileProvider),
      ],
    );
  }

  void _showLivestockDetail(
    BuildContext context,
    RanchLivestockMarker marker,
    RanchOverview overview,
  ) {
    final relatedAlerts = overview.alerts
        .where((a) => a.livestockId == marker.livestockId)
        .toList();
    showModalBottomSheet(
      context: context,
      // Detail content (cards + related alerts) exceeds the default 9/16
      // sheet cap on small phones (issue #37): lift the cap so the sheet's
      // own maxHeight (0.82) governs and the alerts list stays reachable.
      isScrollControlled: true,
      builder: (_) =>
          LivestockDetailSheet(marker: marker, relatedAlerts: relatedAlerts),
    );
  }

  // ── Bottom sheet with segmented tabs ──

  /// Height of the screen currently (potentially) covered by the bottom
  /// sheet at its snap position — the single source for both the sheet's
  /// maxHeight and the fence-selection camera padding (GitLab #59), so the
  /// two can never drift apart.
  double _sheetOcclusionHeight(BuildContext context) {
    return switch (_sheetSnap) {
      0 => 80.0, // peek: handle + tab bar only
      1 => MediaQuery.of(context).size.height * 0.40,
      _ => MediaQuery.of(context).size.height * 0.85,
    };
  }

  Widget _buildBottomSheet(
    BuildContext context,
    RanchOverview overview,
    bool canManage, {
    required bool shouldTransform,
    required Map<String, String> fenceStatusMap,
    required int outsideFenceCount,
    required List<String> noPositionCodes,
    required List<RanchFenceData> fences,
    required int signalLivestockTotal,
  }) {
    final l10n = AppLocalizations.of(context)!;
    // Badge = current alerts (ACTIVE + NEEDS_ON_SITE, farm-visible scope),
    // the same source as the bottom-nav badge. Marking everything read must
    // not change it; only resolving/dismissing alerts does.
    final summary = ref.watch(alertSummaryControllerProvider).value;
    final currentAlerts = summary?.currentTotal ?? 0;

    return AnimatedContainer(
      duration: const Duration(milliseconds: 280),
      curve: Curves.easeOutCubic,
      constraints: BoxConstraints(maxHeight: _sheetOcclusionHeight(context)),
      decoration: const BoxDecoration(
        color: AppColors.surfaceAlt,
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
          // Drag handle — tap to toggle expand/collapse, drag to swipe
          GestureDetector(
            onTap: () => setState(() {
              // Cycle: peek(0) -> half(1) -> full(2) -> half(1) -> peek(0)
              if (_sheetSnap == 0) {
                _sheetSnap = 1;
              } else if (_sheetSnap == 1) {
                _sheetSnap = 2;
              } else {
                _sheetSnap = 0;
              }
            }),
            onVerticalDragEnd: (details) {
              final vel = details.primaryVelocity ?? 0;
              if (vel > 100) {
                // Swipe down: collapse
                setState(
                  () => _sheetSnap = _sheetSnap > 0 ? _sheetSnap - 1 : 0,
                );
              } else if (vel < -100) {
                // Swipe up: expand
                setState(
                  () => _sheetSnap = _sheetSnap < 2 ? _sheetSnap + 1 : 2,
                );
              }
            },
            behavior: HitTestBehavior.opaque,
            child: Padding(
              padding: const EdgeInsets.fromLTRB(0, 6, 0, 6),
              child: Container(
                width: 32,
                height: 3,
                margin: const EdgeInsets.only(top: 8),
                decoration: BoxDecoration(
                  color: AppColors.border,
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
          ),
          // Segmented tabs
          Container(
            padding: const EdgeInsets.symmetric(
              horizontal: AppSpacing.md,
              vertical: 4,
            ),
            decoration: const BoxDecoration(
              border: Border(bottom: BorderSide(color: AppColors.border)),
            ),
            child: Row(
              children: [
                _SheetTab(
                  icon: Icons.dashboard_outlined,
                  label: l10n.ranchTabOverview,
                  isActive: _sheetTab == 0,
                  onTap: () => setState(() => _sheetTab = 0),
                ),
                _SheetTab(
                  icon: Icons.fence,
                  label: l10n.ranchTabFence,
                  isActive: _sheetTab == 1,
                  onTap: () => setState(() => _sheetTab = 1),
                ),
                _SheetTab(
                  icon: Icons.notifications,
                  label: l10n.ranchTabAlerts,
                  badge: currentAlerts,
                  isActive: _sheetTab == 2,
                  onTap: () => setState(() => _sheetTab = 2),
                ),
              ],
            ),
          ),
          // Tab content (hidden in peek mode)
          if (_sheetSnap > 0)
            Flexible(
              child: switch (_sheetTab) {
                0 => _buildOverviewTab(
                  context,
                  overview,
                  summary,
                  outsideFenceCount: outsideFenceCount,
                ),
                1 => SingleChildScrollView(
                  child: RanchFenceTab(
                    fences: fences,
                    alerts: overview.alerts,
                    // Fence-group current count + stage rows (plan T9):
                    // same source as the overview fence tile.
                    fenceAlertCount: summary?.currentByGroup.fence ??
                        _clientGroupCount(overview, 'fence'),
                    fenceAlertRows: _fenceBreakdownRows(
                      l10n,
                      summary?.currentByGroup.fence ??
                          _clientGroupCount(overview, 'fence'),
                      summary,
                      overview,
                    ),
                    noGpsCount: noPositionCodes.length,
                    outsideFenceCount: outsideFenceCount,
                    noPositionCodes: noPositionCodes,
                    totalLivestock: signalLivestockTotal,
                    fenceStatusMap: fenceStatusMap,
                    livestockMarkers: overview.livestockMarkers,
                    selectedFenceId: _selectedFenceId,
                    canManage: canManage,
                    onFenceSelected: (id) {
                      // Row-level toggle is enough when the row rebuilds, but
                      // a stale row closure must not be able to re-select:
                      // the parent also treats "same fence again" as clear.
                      final nextId =
                          id.isNotEmpty && id == _selectedFenceId ? '' : id;
                      setState(() {
                        final hadSelection = _selectedFenceId != null;
                        _selectedFenceId = nextId.isEmpty ? null : nextId;
                        if (nextId.isNotEmpty) {
                          final fence = fences
                              .where((f) => f.id == nextId)
                              .firstOrNull;
                          // Camera target must live in the same datum as the
                          // polygon layer (GitLab #59): raw WGS-84 targets on
                          // GCJ-02 tiles land ~660 m away from the drawn fence.
                          if (fence != null && fence.points.isNotEmpty) {
                            _fitCameraToFence(fence, shouldTransform);
                          }
                        } else if (hadSelection) {
                          // GitLab #59 acceptance: collapsing a selection
                          // restores the whole-farm view (never fires when
                          // switching fence → fence).
                          _restoreFarmCamera(fences, shouldTransform);
                        }
                      });
                    },
                  ),
                ),
                _ => _buildAlertsTab(context, overview, summary),
              },
            ),
        ],
      ),
    );
  }

  // ── 方案 D「晨报看板」（NIX-246 裁决 23）：Hero + 三色瓷砖 + 2×2 场景 + AI ──
  // 1:1 蓝本 = docs/prototypes/health-scenario-alert-integration-prototype.html 屏 1/1b

  static const Color _heroGrad1 = Color(0xFF1C3F25);
  static const Color _heroGrad2 = Color(0xFF2F6B3B);
  static const Color _heroGrad3 = Color(0xFF3E7F4C);
  static const Color _heroRing = Color(0xFF8FD694);

  Widget _buildOverviewTab(
    BuildContext context,
    RanchOverview overview,
    RanchAlertSummary? summary, {
    required int outsideFenceCount,
  }) {
    final l10n = AppLocalizations.of(context)!;
    // Card numbers come from the shared summary endpoint (same source as the
    // alert center); client-side grouping is only the fallback until it loads.
    // Current-alert scope (ACTIVE + NEEDS_ON_SITE, farm-visible): the
    // presence group feeds the conditional entry row below the tiles.
    final byGroup = summary?.currentByGroup;
    final fenceTotal =
        byGroup?.fence ?? _clientGroupCount(overview, 'fence');
    final healthTotal =
        byGroup?.health ?? _clientGroupCount(overview, 'health');
    final deviceAlerts =
        byGroup?.device ?? _clientGroupCount(overview, 'device');
    final presenceAlerts =
        byGroup?.presence ?? _clientPresenceCount(overview);
    final currentAlertsTotal = summary?.currentTotal ??
        fenceTotal + healthTotal + deviceAlerts + presenceAlerts;

    final twinAsync = ref.watch(twinOverviewControllerProvider);
    final stats = twinAsync.value?.stats;
    final scene = twinAsync.value?.sceneSummary;
    final farmName = ref.watch(farmSwitcherControllerProvider).activeFarmName;

    // Hero severe-alert count and the "fever over 6 hours" singles derive
    // from the same active alert list (no extra query).
    final now = DateTime.now();
    final activeAlerts = overview.alerts
        .where((a) => a.status == 'ACTIVE')
        .toList();
    final feverOver6h = overview.alerts.where((a) {
      if (a.status != 'ACTIVE' || a.type != 'TEMPERATURE_ABNORMAL') {
        return false;
      }
      final t = DateTime.tryParse(a.occurredAt ?? '');
      return t != null && now.difference(t).inHours >= 6;
    }).length;

    // Breakdown mini rows inside the three tiles (plan T9): server summary
    // breakdown when loaded, client-side fallback from the alert list
    // otherwise.
    final fenceRows = _fenceBreakdownRows(l10n, fenceTotal, summary, overview);
    final healthRows =
        _healthBreakdownRows(l10n, healthTotal, summary, overview);
    final deviceRows =
        _deviceBreakdownRows(l10n, deviceAlerts, summary, overview);
    final deviceNeedsOnSite = summary?.deviceBreakdown.needsOnSite ?? 0;

    return SingleChildScrollView(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.md,
        vertical: AppSpacing.sm,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          _buildHeroCard(
            context,
            stats: stats,
            farmName: farmName,
            overview: overview,
            criticalCount: overview.overallStats.criticalCount,
            outsideFenceCount: outsideFenceCount,
            severeAlertCount: activeAlerts
                .where((a) => a.severity == 'CRITICAL')
                .length,
          ),
          _buildNeedsAttentionSection(
            context,
            fenceTotal: fenceTotal,
            healthTotal: healthTotal,
            deviceAlerts: deviceAlerts,
            presenceAlerts: presenceAlerts,
            currentTotal: currentAlertsTotal,
            fenceRows: fenceRows,
            healthRows: healthRows,
            deviceRows: deviceRows,
            deviceNeedsOnSite: deviceNeedsOnSite,
          ),
          if (scene != null) ...[
            _buildSceneSection(
              context,
              scene,
              // NIX-389: server-driven three-state gating + calving counts
              // come from the ranch-overview sceneSummary (Task 1), while the
              // four-scene counts above keep coming from /health/overview.
              gating: overview.sceneSummary.gating,
              calving: overview.sceneSummary.calving,
              feverOver6h: feverOver6h,
            ),
            const SizedBox(height: AppSpacing.sm),
            ?buildHealthAiTile(context, scene.ai, overview.sceneSummary.gating.ai),
          ],
        ],
      ),
    );
  }

  /// Hero 晨报卡：渐变 + 日期/牧场名 + 按健康率生成标题（裁决 24）+ 环形 + 两枚 chip。
  Widget _buildHeroCard(
    BuildContext context, {
    required dynamic stats,
    required String farmName,
    required RanchOverview overview,
    required int criticalCount,
    required int outsideFenceCount,
    required int severeAlertCount,
  }) {
    final l10n = AppLocalizations.of(context)!;
    final now = DateTime.now();
    final weekdays = [
      l10n.weekday0,
      l10n.weekday1,
      l10n.weekday2,
      l10n.weekday3,
      l10n.weekday4,
      l10n.weekday5,
      l10n.weekday6,
    ];
    final dateText = l10n.heroDatePattern(
      now.month,
      now.day,
      weekdays[now.weekday % 7],
    );

    final double rate = stats?.healthyRate ?? 0;
    final total = stats?.totalLivestock ?? 0;
    final healthy = (rate * total).round();
    final attentionLabels = <String>[
      if (criticalCount > 0) l10n.heroAttentionHealth(criticalCount),
      if (outsideFenceCount > 0) l10n.heroAttentionOutside(outsideFenceCount),
      if (severeAlertCount > 0) l10n.heroAttentionAlerts(severeAlertCount),
    ];
    final isCalm =
        rate >= 0.95 &&
        criticalCount == 0 &&
        outsideFenceCount == 0 &&
        severeAlertCount == 0;
    final title = isCalm
        ? l10n.heroTitleCalm
        : attentionLabels.length == 1
        ? attentionLabels.single
        : l10n.heroTitleNeedsAttention;
    // null = 租户无设备 → "—"（不再假显 100%/92%）
    final online = stats?.deviceOnlineRate as double?;
    final criticalLivestock = overview.livestockMarkers
        .where((marker) => marker.healthStatus == 'CRITICAL')
        .toList();
    final outsideFenceLivestock = _outsideFenceLivestock(overview);
    final severeAlerts = overview.alerts
        .where(
          (alert) => alert.status == 'ACTIVE' && alert.severity == 'CRITICAL',
        )
        .toList();

    return Container(
      padding: const EdgeInsets.fromLTRB(14, 13, 14, 12),
      decoration: BoxDecoration(
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          stops: [0, 0.62, 1],
          colors: [_heroGrad1, _heroGrad2, _heroGrad3],
        ),
        borderRadius: BorderRadius.circular(16),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withValues(alpha: 0.12),
            blurRadius: 16,
            offset: const Offset(0, 4),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            farmName.isNotEmpty ? '$dateText · $farmName' : dateText,
            style: TextStyle(
              fontSize: 10,
              color: Colors.white.withValues(alpha: 0.75),
            ),
          ),
          const SizedBox(height: 5),
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: const TextStyle(
                        fontSize: 17,
                        fontWeight: FontWeight.w700,
                        color: Colors.white,
                        height: 1.3,
                      ),
                    ),
                    const SizedBox(height: 3),
                    Text(
                      l10n.heroSub(healthy, total),
                      style: TextStyle(
                        fontSize: 10,
                        color: Colors.white.withValues(alpha: 0.8),
                        height: 1.5,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 10),
              SizedBox(
                width: 64,
                height: 64,
                child: CustomPaint(
                  painter: _RingProgressPainter(
                    progress: rate.clamp(0.0, 1.0),
                    track: Colors.white.withValues(alpha: 0.22),
                    progressColor: _heroRing,
                  ),
                  child: Center(
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Text(
                          '${(rate * 100).round()}%',
                          style: const TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w700,
                            color: Colors.white,
                          ),
                        ),
                        Text(
                          l10n.heroRingLabel,
                          style: TextStyle(
                            fontSize: 7,
                            color: Colors.white.withValues(alpha: 0.75),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),
          if (attentionLabels.isNotEmpty) ...[
            Wrap(
              spacing: 6,
              runSpacing: 6,
              children: [
                if (criticalCount > 0)
                  _buildAttentionChip(
                    label: l10n.heroAttentionHealth(criticalCount),
                    icon: Icons.monitor_heart_outlined,
                    color: AppColors.danger,
                    onTap: () => _showCriticalLivestockSheet(
                      context,
                      overview,
                      criticalLivestock,
                    ),
                  ),
                if (outsideFenceCount > 0)
                  _buildAttentionChip(
                    label: l10n.heroAttentionOutside(outsideFenceCount),
                    icon: Icons.fence,
                    color: AppColors.warning,
                    onTap: () => _showOutsideFenceSheet(
                      context,
                      overview,
                      outsideFenceLivestock,
                    ),
                  ),
                if (severeAlertCount > 0)
                  _buildAttentionChip(
                    label: l10n.heroAttentionAlerts(severeAlertCount),
                    icon: Icons.warning_amber_rounded,
                    color: AppColors.danger,
                    onTap: () =>
                        _showSevereAlertSheet(context, overview, severeAlerts),
                  ),
              ],
            ),
            const SizedBox(height: 10),
          ],
          Row(
            children: [
              Expanded(child: _heroChip('$total', l10n.heroChipHead)),
              const SizedBox(width: 7),
              Expanded(
                child: _heroChip(
                  online == null ? '—' : '${(online * 100).round()}%',
                  l10n.heroChipDevice,
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  void _showCriticalLivestockSheet(
    BuildContext context,
    RanchOverview overview,
    List<RanchLivestockMarker> livestock,
  ) {
    showModalBottomSheet(
      context: context,
      // Honor the designed 0.55 cap: without this the modal clamps the sheet
      // to the default 9/16, squeezing the list (issue #37).
      isScrollControlled: true,
      builder: (sheetContext) {
        final l10n = AppLocalizations.of(sheetContext)!;
        return Container(
          constraints: BoxConstraints(
            maxHeight: MediaQuery.of(sheetContext).size.height * 0.55,
          ),
          decoration: const BoxDecoration(
            color: AppColors.surfaceAlt,
            borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
          ),
          child: SafeArea(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 14, 14, 6),
                  child: Row(
                    children: [
                      const Icon(
                        Icons.monitor_heart_outlined,
                        size: 16,
                        color: AppColors.danger,
                      ),
                      const SizedBox(width: 7),
                      Expanded(
                        child: Text(
                          l10n.ranchCriticalLivestockTitle,
                          style: const TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.w700,
                            color: AppColors.textPrimary,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 0, 14, 6),
                  child: Text(
                    livestock.isEmpty
                        ? l10n.ranchCriticalLivestockEmpty
                        : l10n.ranchCriticalLivestockHint,
                    style: const TextStyle(
                      fontSize: 10,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ),
                Flexible(
                  child: ListView.separated(
                    shrinkWrap: true,
                    padding: const EdgeInsets.fromLTRB(14, 0, 14, 8),
                    itemCount: livestock.length,
                    separatorBuilder: (_, _) => const SizedBox(height: 6),
                    itemBuilder: (sheetContext, index) {
                      final marker = livestock[index];
                      final reason = _criticalAlertLabel(
                        marker.primaryAlert,
                        AppLocalizations.of(sheetContext)!,
                      );
                      return Material(
                        color: AppColors.surface,
                        borderRadius: BorderRadius.circular(10),
                        child: InkWell(
                          borderRadius: BorderRadius.circular(10),
                          onTap: () {
                            Navigator.of(sheetContext).pop();
                            _showLivestockDetail(context, marker, overview);
                          },
                          child: Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 10,
                              vertical: 9,
                            ),
                            child: Row(
                              children: [
                                Container(
                                  width: 8,
                                  height: 8,
                                  decoration: const BoxDecoration(
                                    color: AppColors.danger,
                                    shape: BoxShape.circle,
                                  ),
                                ),
                                const SizedBox(width: 8),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Text(
                                        marker.livestockCode,
                                        style: const TextStyle(
                                          fontSize: 12,
                                          fontWeight: FontWeight.w700,
                                          color: AppColors.textPrimary,
                                        ),
                                      ),
                                      const SizedBox(height: 2),
                                      Text(
                                        reason == null
                                            ? l10n.ranchHealthStatusCritical
                                            : '${l10n.ranchHealthStatusCritical} · $reason',
                                        style: const TextStyle(
                                          fontSize: 10,
                                          color: AppColors.textSecondary,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                                const Icon(
                                  Icons.chevron_right,
                                  size: 16,
                                  color: AppColors.textSecondary,
                                ),
                              ],
                            ),
                          ),
                        ),
                      );
                    },
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 2, 14, 12),
                  child: TextButton(
                    onPressed: () {
                      Navigator.of(sheetContext).pop();
                      context.push(
                        '${AppRoute.alerts.path}?asset=health&source=hero',
                      );
                    },
                    child: Text(l10n.ranchCriticalAlertHistory),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  /// Snapshot fence status for the pre-live-frame map fallback: derives the
  /// phase from the overview alerts (FAR > JUST_LEFT > APPROACHING), falling
  /// back to the legacy type strings.
  String _overviewFenceStatus(RanchOverview overview, String livestockId) {
    final alerts = overview.alerts
        .where((alert) =>
            alert.status.toUpperCase() == 'ACTIVE' &&
            alert.livestockId == livestockId &&
            (alert.type == 'FENCE_BREACH' ||
                alert.type == 'FENCE_APPROACH' ||
                alert.type == 'ZONE_APPROACH'))
        .toList();
    bool hasPhase(String phase) => alerts.any((a) => a.phase == phase);
    if (hasPhase('FAR')) return 'FAR';
    if (hasPhase('JUST_LEFT')) return 'JUST_LEFT';
    if (hasPhase('APPROACHING')) return 'APPROACH';
    if (alerts.any((a) => a.type == 'FENCE_BREACH')) return 'BREACH';
    if (alerts.isNotEmpty) return 'APPROACH';
    return 'NORMAL';
  }

  List<RanchLivestockMarker> _outsideFenceLivestock(RanchOverview overview) {
    final signalState = ref.watch(signalSyncControllerProvider);
    if (!signalState.mapLoaded) return const [];

    return signalState.positions.values
        .where((position) => position.freshness != SignalFreshness.missing)
        .map((position) {
          final signal = signalState.livestockSignal(position.livestockId);
          if (signal == null ||
              (signal.fence.status != 'BREACH' &&
                  signal.fence.status != 'FAR' &&
                  signal.fence.status != 'JUST_LEFT')) {
            return null;
          }
          return RanchLivestockMarker(
            livestockId: signal.livestockId,
            livestockCode: signal.livestockCode,
            latitude: position.latitude,
            longitude: position.longitude,
            healthStatus: signal.health.status,
            primaryAlert: signal.health.activeAlertTypes.firstOrNull ?? '',
            hasHealthTicket:
                signal.hasHealthAlert || signal.ai.status == 'ALERT',
          );
        })
        .whereType<RanchLivestockMarker>()
        .toList();
  }

  RanchFenceData _signalFenceToRanchFence(
    MapFenceSignal fence,
    Map<String, dynamic>? generationMetadata,
    List<LatLng>? bufferPoints,
  ) {
    final rawColor = fence.color.replaceFirst('#', '');
    final normalizedColor = rawColor.length == 6 ? 'FF$rawColor' : rawColor;
    final colorValue = int.tryParse(normalizedColor, radix: 16) ?? 0xFF4C9A5F;
    return RanchFenceData(
      id: fence.fenceId,
      name: fence.name,
      active: fence.active,
      // Persisted shape (NIX-410), uppercased for the type-label switch;
      // older payloads fall back inside MapFenceSignal to 'polygon'.
      type: fence.shape.toUpperCase(),
      colorValue: colorValue,
      points: fence.geometry
          .where((point) => point.length >= 2)
          .map((point) => LatLng(point[0], point[1]))
          .toList(),
      // Signal payload carries no area (NIX-410): compute it locally with
      // the same planar formula as the fence editor instead of showing 0.0.
      areaHectares: polygonAreaM2(
        fence.geometry
            .where((point) => point.length >= 2)
            .map((point) => LatLng(point[0], point[1]))
            .toList(),
      ) /
      10000.0,
      livestockCount: fence.livestockCount,
      version: fence.version,
      generationMetadata: generationMetadata,
      // Backend JTS buffer ring merged by fence id; absent → empty → no
      // warning band (never recomputed client-side, NIX-412).
      bufferPoints: bufferPoints ?? const [],
    );
  }

  void _showAttentionDetailSheet(
    BuildContext context, {
    required IconData icon,
    required Color iconColor,
    required String title,
    required String hint,
    required int itemCount,
    required Widget Function(BuildContext sheetContext, int index) itemBuilder,
    required String actionLabel,
    required VoidCallback onAction,
  }) {
    showModalBottomSheet(
      context: context,
      // Designed 0.62 cap exceeds the default 9/16 sheet limit, so without
      // this flag the modal clipped the sheet (issue #37); the bounded
      // Flexible list below already absorbs the remaining space.
      isScrollControlled: true,
      builder: (sheetContext) {
        return Container(
          constraints: BoxConstraints(
            maxHeight: MediaQuery.of(sheetContext).size.height * 0.62,
          ),
          decoration: const BoxDecoration(
            color: AppColors.surfaceAlt,
            borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
          ),
          child: SafeArea(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 14, 14, 6),
                  child: Row(
                    children: [
                      Icon(icon, size: 16, color: iconColor),
                      const SizedBox(width: 7),
                      Expanded(
                        child: Text(
                          title,
                          style: const TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.w700,
                            color: AppColors.textPrimary,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 0, 14, 6),
                  child: Text(
                    itemCount == 0
                        ? AppLocalizations.of(
                            sheetContext,
                          )!.ranchCriticalLivestockEmpty
                        : hint,
                    style: const TextStyle(
                      fontSize: 10,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ),
                Flexible(
                  child: ListView.separated(
                    shrinkWrap: true,
                    padding: const EdgeInsets.fromLTRB(14, 0, 14, 8),
                    itemCount: itemCount,
                    separatorBuilder: (_, _) => const SizedBox(height: 6),
                    itemBuilder: (sheetContext, index) =>
                        itemBuilder(sheetContext, index),
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 2, 14, 12),
                  child: TextButton(
                    onPressed: () {
                      Navigator.of(sheetContext).pop();
                      onAction();
                    },
                    child: Text(actionLabel),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  void _showOutsideFenceSheet(
    BuildContext context,
    RanchOverview overview,
    List<RanchLivestockMarker> livestock,
  ) {
    final l10n = AppLocalizations.of(context)!;
    _showAttentionDetailSheet(
      context,
      icon: Icons.fence,
      iconColor: AppColors.warning,
      title: l10n.ranchOutsideFenceTitle,
      hint: l10n.ranchOutsideFenceHint,
      itemCount: livestock.length,
      itemBuilder: (sheetContext, index) => _outsideFenceLivestockRow(
        context,
        overview,
        livestock[index],
        sheetContext,
      ),
      actionLabel: l10n.ranchOutsideFenceView,
      onAction: () => setState(() {
        _sheetTab = 1;
        _sheetSnap = math.max(_sheetSnap, 1);
      }),
    );
  }

  Widget _outsideFenceLivestockRow(
    BuildContext context,
    RanchOverview overview,
    RanchLivestockMarker marker,
    BuildContext sheetContext,
  ) {
    final l10n = AppLocalizations.of(sheetContext)!;
    return Material(
      color: AppColors.surface,
      borderRadius: BorderRadius.circular(10),
      child: InkWell(
        borderRadius: BorderRadius.circular(10),
        onTap: () {
          _showLivestockDetail(context, marker, overview);
        },
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 9),
          child: Row(
            children: [
              Container(
                width: 8,
                height: 8,
                decoration: const BoxDecoration(
                  color: AppColors.warning,
                  shape: BoxShape.circle,
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      marker.livestockCode,
                      style: const TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w700,
                        color: AppColors.textPrimary,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      l10n.ranchOutsideFenceStatus,
                      style: const TextStyle(
                        fontSize: 10,
                        color: AppColors.textSecondary,
                      ),
                    ),
                  ],
                ),
              ),
              const Icon(
                Icons.chevron_right,
                size: 16,
                color: AppColors.textSecondary,
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _showSevereAlertSheet(
    BuildContext context,
    RanchOverview overview,
    List<RanchAlertData> alerts,
  ) {
    final l10n = AppLocalizations.of(context)!;
    _showAttentionDetailSheet(
      context,
      icon: Icons.warning_amber_rounded,
      iconColor: AppColors.danger,
      title: l10n.ranchSevereAlertTitle,
      hint: l10n.ranchSevereAlertHint,
      itemCount: alerts.length,
      itemBuilder: (sheetContext, index) =>
          _severeAlertRow(context, overview, alerts[index], sheetContext),
      actionLabel: l10n.ranchSevereAlertCenter,
      onAction: () => setState(() {
        _sheetTab = 2;
        _sheetSnap = math.max(_sheetSnap, 1);
      }),
    );
  }

  Widget _severeAlertRow(
    BuildContext context,
    RanchOverview overview,
    RanchAlertData alert,
    BuildContext sheetContext,
  ) {
    final l10n = AppLocalizations.of(sheetContext)!;
    return Material(
      color: AppColors.surface,
      borderRadius: BorderRadius.circular(10),
      child: InkWell(
        borderRadius: BorderRadius.circular(10),
        onTap: () {
          _openSevereAlertDetail(context, overview, alert);
        },
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 9),
          child: Row(
            children: [
              Container(
                width: 8,
                height: 8,
                decoration: const BoxDecoration(
                  color: AppColors.danger,
                  shape: BoxShape.circle,
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      alert.message,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w700,
                        color: AppColors.textPrimary,
                        height: 1.25,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      formatSevereAlertOccurredAt(
                        alert.occurredAt,
                        l10n.ranchTimeUnknown,
                      ),
                      style: const TextStyle(
                        fontSize: 10,
                        color: AppColors.textSecondary,
                      ),
                    ),
                  ],
                ),
              ),
              const Icon(
                Icons.chevron_right,
                size: 16,
                color: AppColors.textSecondary,
              ),
            ],
          ),
        ),
      ),
    );
  }

  Future<void> _openSevereAlertDetail(
    BuildContext context,
    RanchOverview overview,
    RanchAlertData alert,
  ) async {
    final role = ref.watch(sessionControllerProvider).role;
    if (role == null) return;
    await showAlertDetailSheet(
      context,
      role: role,
      alert: AlertItem(
        id: alert.id,
        title: alert.message,
        // Health-specific short label first; codes it does not cover fall
        // back to the single full-name mapping instead of the raw enum (#154).
        subtitle:
            _criticalAlertLabel(alert.type, AppLocalizations.of(context)!) ??
            alertTypeLabel(AppLocalizations.of(context)!, alert.type),
        priority: alert.severity,
        type: alert.type,
        // The sheet expects the lowercase wire-format stage (same values the
        // API repository normalizes to); the raw enum ('ACTIVE') leaked into
        // the status badge and disabled the sheet actions. (issue #6)
        stage: alert.status.toLowerCase(),
        livestockCode:
            overview.livestockMarkers
                .where((marker) => marker.livestockId == alert.livestockId)
                .firstOrNull
                ?.livestockCode ??
            '',
        livestockId: alert.livestockId,
        severity: alert.severity,
        read: alert.read,
        occurredAt: alert.occurredAt,
        fenceName: _fenceNameFor(overview, alert.fenceId),
        fenceId: alert.fenceId,
        deviceCode: alert.deviceCode,
      ),
    );
  }

  String? _fenceNameFor(RanchOverview overview, String? fenceId) {
    if (fenceId == null || fenceId.isEmpty) return null;
    for (final fence in overview.fences) {
      if (fence.id == fenceId) return fence.name;
    }
    return null;
  }

  String? _criticalAlertLabel(String primaryAlert, AppLocalizations l10n) =>
      criticalAlertLabel(primaryAlert, l10n);


  Widget _buildAttentionChip({
    required String label,
    required IconData icon,
    required Color color,
    required VoidCallback onTap,
  }) {
    return Material(
      color: Colors.white.withValues(alpha: 0.14),
      shape: StadiumBorder(
        side: BorderSide(color: color.withValues(alpha: 0.55)),
      ),
      child: InkWell(
        onTap: onTap,
        customBorder: const StadiumBorder(),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 5),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(icon, size: 12, color: color),
              const SizedBox(width: 4),
              Text(
                label,
                style: const TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w700,
                  color: Colors.white,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _heroChip(String value, String label) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
    decoration: BoxDecoration(
      color: Colors.white.withValues(alpha: 0.12),
      borderRadius: BorderRadius.circular(8),
    ),
    child: Row(
      children: [
        Text(
          value,
          style: const TextStyle(
            fontSize: 12,
            fontWeight: FontWeight.w700,
            color: Colors.white,
          ),
        ),
        const SizedBox(width: 4),
        Text(
          label,
          style: TextStyle(
            fontSize: 9,
            color: Colors.white.withValues(alpha: 0.78),
          ),
        ),
      ],
    ),
  );

  /// Overview "current alerts" section: red fence / orange health / device
  /// tiles (zero = muted surface with a border, > 0 = gradient), the
  /// optional presence entry row, then the scene sections below.
  Widget _buildNeedsAttentionSection(
    BuildContext context, {
    required int fenceTotal,
    required int healthTotal,
    required int deviceAlerts,
    required int presenceAlerts,
    required int currentTotal,
    required List<RanchTileMiniRow> fenceRows,
    required List<RanchTileMiniRow> healthRows,
    required List<RanchTileMiniRow> deviceRows,
    required int deviceNeedsOnSite,
  }) {
    final l10n = AppLocalizations.of(context)!;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: 13),
        // Section header (prototype `.section-head`): 3x11 red bar, 6px gap,
        // 12/w800 title in text-primary, 10px text-secondary total on the
        // right.
        Row(
          children: [
            Container(
              width: 3,
              height: 11,
              decoration: BoxDecoration(
                color: AppColors.danger,
                borderRadius: BorderRadius.circular(2),
              ),
            ),
            const SizedBox(width: 6),
            Text(
              l10n.secNeedsAttention,
              style: const TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w800,
                color: AppColors.textPrimary,
              ),
            ),
            const Spacer(),
            Text(
              l10n.secNeedsAttentionTotal(currentTotal),
              style: const TextStyle(
                fontSize: 10,
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ),
        const SizedBox(height: 7),
        IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(
                child: RanchSummaryTile(
                  colored: fenceTotal > 0,
                  c1: AppColors.tileRed1,
                  c2: AppColors.tileRed2,
                  label: l10n.tileFence,
                  big: '$fenceTotal',
                  miniRows: fenceRows,
                  onTap: () => context.push(
                    '${AppRoute.alerts.path}?asset=fence&source=overview',
                  ),
                ),
              ),
              const SizedBox(width: 7),
              Expanded(
                child: RanchSummaryTile(
                  colored: healthTotal > 0,
                  c1: AppColors.tileOrange1,
                  c2: AppColors.tileOrange2,
                  label: l10n.tileHealth,
                  big: '$healthTotal',
                  miniRows: healthRows,
                  onTap: () => context.push(
                    '${AppRoute.alerts.path}?asset=health&source=overview',
                  ),
                ),
              ),
              const SizedBox(width: 7),
              Expanded(
                child: RanchSummaryTile(
                  colored: deviceAlerts > 0,
                  c1: AppColors.tileOrange1,
                  c2: AppColors.tileOrange2,
                  label: l10n.tileDevice,
                  big: '$deviceAlerts',
                  miniRows: deviceRows,
                  amberRow: deviceNeedsOnSite > 0
                      ? RanchTileMiniRow(
                          l10n.workbenchNeedsOnSite, '$deviceNeedsOnSite')
                      : null,
                  onTap: () => context.push(
                    '${AppRoute.alerts.path}?asset=device&source=overview',
                  ),
                ),
              ),
            ],
          ),
        ),
        // Presence entry row (M3): only when the presence group has current
        // alerts; zero takes no space. Taps into the alert center filtered
        // by the two presence types.
        if (presenceAlerts > 0) ...[
          const SizedBox(height: 7),
          _buildPresenceEntryRow(context, presenceAlerts),
        ],
      ],
    );
  }

  /// Presence entry row ("presence {n} ›", prototype `.presence-row`):
  /// white surface, 1px border, radius 10, shadow 0/1/3 rgba(38,49,38,.05).
  /// The sub label carries the "tap to view" hint from the prototype.
  Widget _buildPresenceEntryRow(BuildContext context, int presenceAlerts) {
    final l10n = AppLocalizations.of(context)!;
    return InkWell(
      onTap: () => context.push(
        '${AppRoute.alerts.path}?source=presence&types=RETURN_HOME,OUTLIER',
      ),
      borderRadius: BorderRadius.circular(10),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
        decoration: BoxDecoration(
          color: AppColors.surfaceAlt,
          border: Border.all(color: AppColors.border),
          borderRadius: BorderRadius.circular(10),
          boxShadow: const [
            BoxShadow(
              offset: Offset(0, 1),
              blurRadius: 3,
              color: Color.fromRGBO(38, 49, 38, 0.05),
            ),
          ],
        ),
        child: Row(
          children: [
            Container(
              width: 6,
              height: 6,
              decoration: const BoxDecoration(
                color: AppColors.warningStrong,
                shape: BoxShape.circle,
              ),
            ),
            const SizedBox(width: 6),
            Text(
              l10n.tilePresenceLabel,
              style: const TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w800,
                color: AppColors.textPrimary,
              ),
            ),
            const SizedBox(width: 6),
            Text(
              '$presenceAlerts',
              style: const TextStyle(
                fontSize: 14,
                height: 1,
                fontWeight: FontWeight.w800,
                color: AppColors.warningStrong,
              ),
            ),
            const SizedBox(width: 6),
            Expanded(
              child: Text(
                l10n.tilePresenceSub,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  fontSize: 9,
                  color: AppColors.textSecondary,
                ),
              ),
            ),
            const Text(
              '›',
              style: TextStyle(
                fontSize: 13,
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ),
      ),
    );
  }

  /// 健康管理段：2×2 场景卡（状态胶囊 + 人话副标）。NIX-389 起六场景
  /// （含分娩）按服务端 gating 三态渲染，HIDDEN 场景不占位。
  Widget _buildSceneSection(
    BuildContext context,
    dynamic scene, {
    required RanchSceneGating gating,
    required RanchSceneSummaryCalving calving,
    required int feverOver6h,
  }) {
    final l10n = AppLocalizations.of(context)!;
    const open = SceneGatingState.open;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: 13),
        Row(
          children: [
            Container(
              width: 3,
              height: 10,
              decoration: BoxDecoration(
                color: AppColors.primary,
                borderRadius: BorderRadius.circular(2),
              ),
            ),
            const SizedBox(width: 5),
            Text(
              l10n.secHealthMgmt,
              style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w700),
            ),
            const Spacer(),
            // Was a bare Text styled like a link: visible but not tappable, so
            // "健康管理 → 全部" did nothing (GitLab #99). Route it to the health
            // alert workbench, the same destination the critical-list entry uses.
            InkWell(
              key: const Key('ranch-health-view-all'),
              borderRadius: BorderRadius.circular(6),
              onTap: () => context.push(
                '${AppRoute.alerts.path}?asset=health&source=hero',
              ),
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 2),
                child: Semantics(
                  button: true,
                  label: l10n.secHealthAllTapHint,
                  child: Text(
                    l10n.secHealthAll,
                    style: const TextStyle(
                      fontSize: 9,
                      fontWeight: FontWeight.w700,
                      color: AppColors.primary,
                    ),
                  ),
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 7),
        GridView.count(
          crossAxisCount: 2,
          shrinkWrap: true,
          physics: const NeverScrollableScrollPhysics(),
          mainAxisSpacing: 7,
          crossAxisSpacing: 7,
          // Fixed tile height matching the RanchSummaryTile row above
          // (~66px): childAspectRatio made height scale with tile width,
          // blowing the tiles up to ~260px on desktop-wide viewports
          // (user report 2026-10-06). 66 also fits the two-line footBold
          // worst case that the 2026-09-28 overflow fix targeted.
          mainAxisExtent: 66,
          children: buildHealthSceneTiles(
            context,
            scene: scene,
            gating: gating,
            calving: calving,
            feverOver6h: feverOver6h,
          ),
        ),
        // 对账提示：仅场景异常数 ≠ 活跃单数时出现（裁决 23）。
        // NIX-389：锁定/隐藏场景的活跃单对用户不可见，双方都只累计
        // gating==OPEN 的场景，避免误报不一致。
        _buildReconcileLine(
          context,
          (gating.fever == open ? scene.fever.abnormalCount : 0) +
              (gating.digestive == open ? scene.digestive.abnormalCount : 0) +
              (gating.estrus == open ? scene.estrus.highScoreCount : 0),
          (gating.fever == open ? scene.fever.activeAlertCount : 0) +
              (gating.digestive == open
                  ? scene.digestive.activeAlertCount
                  : 0) +
              (gating.estrus == open ? scene.estrus.activeAlertCount : 0) +
              (gating.epidemic == open ? scene.epidemic.activeAlertCount : 0) +
              (gating.ai == open ? (scene.ai?.activeAlertCount ?? 0) : 0),
        ),
      ],
    );
  }

  /// 琥珀对账条：场景异常数与活跃健康单不一致时提醒（一致时不渲染）。
  Widget _buildReconcileLine(
    BuildContext context,
    int sceneAbnormal,
    int tickets,
  ) {
    final l10n = AppLocalizations.of(context)!;
    if (sceneAbnormal == tickets) return const SizedBox.shrink();
    final diff = (tickets - sceneAbnormal).abs();
    return Padding(
      padding: const EdgeInsets.only(top: 8),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 5),
        decoration: BoxDecoration(
          color: AppColors.warning.withValues(alpha: 0.08),
          borderRadius: BorderRadius.circular(9),
          border: Border.all(color: AppColors.warning.withValues(alpha: 0.25)),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            const Icon(Icons.error_outline, size: 12, color: AppColors.warning),
            const SizedBox(width: 4),
            Flexible(
              child: Text(
                '${l10n.reconcileSceneAbnormal} $sceneAbnormal ${l10n.reconcileHeadUnit} · ${l10n.reconcileActiveTickets} $tickets ${l10n.reconcileTicketUnit} · ${l10n.reconcileOffBy}$diff${l10n.recHint}',
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 9,
                  fontWeight: FontWeight.w600,
                  color: AppColors.warning.withValues(alpha: 0.95),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  /// Fallback grouping of overview alerts while the summary endpoint loads.
  /// The health set mirrors backend AlertApplicationService.GROUP_HEALTH;
  /// the device set mirrors GROUP_DEVICE (5 types) so the fallback matches
  /// the server summary, including LINK_QUALITY and DEVICE_CLOCK_ABNORMAL.
  int _clientGroupCount(RanchOverview overview, String group) {
    const fenceTypes = {'FENCE_BREACH', 'FENCE_APPROACH', 'ZONE_APPROACH'};
    const deviceTypes = {
      'DEVICE_TAMPER',
      'DEVICE_LOW_BATTERY',
      'DEVICE_OFFLINE',
      'LINK_QUALITY',
      'DEVICE_CLOCK_ABNORMAL',
    };
    final groups = <String, Set<String>>{
      'fence': fenceTypes,
      'device': deviceTypes,
      'health': const {
        'TEMPERATURE_ABNORMAL',
        'DIGESTIVE_ABNORMAL',
        'ESTRUS',
        'EPIDEMIC',
        'AI_ANOMALY',
        'CALVING_WARNING',
      },
      'presence': const {'RETURN_HOME', 'OUTLIER'},
    };
    final types = groups[group]!;
    return overview.alerts
        .where((a) => a.status == 'ACTIVE' && types.contains(a.type))
        .length;
  }

  int _clientPresenceCount(RanchOverview overview) =>
      _clientGroupCount(overview, 'presence');

  /// Picks the source of a tile's breakdown segments: the server segments
  /// only when their sum equals the tile's group total (the server-side
  /// invariant, spec §3.1 "各行之和 = 大数字"); otherwise the whole set falls
  /// back to the client-side segments. A server (or a cached response) that
  /// reports group counts without — or with all-zero — breakdown fields must
  /// not render a big number over rows summing to zero.
  List<int> _pickBreakdownSegments({
    required int total,
    required List<int> server,
    required List<int> fallback,
  }) {
    final sum = server.fold(0, (a, b) => a + b);
    return sum == total ? server : fallback;
  }

  /// Client-side fence phase breakdown while the summary loads (same row
  /// shape as the server `fenceBreakdown`): rows with a phase go into that
  /// stage; legacy rows without one fall back by type — FENCE_BREACH → far,
  /// the other fence types → approaching (plan §0.2 / spec §3.1).
  (int, int, int) _clientFenceBreakdown(RanchOverview overview) {
    const fenceTypes = {'FENCE_BREACH', 'FENCE_APPROACH', 'ZONE_APPROACH'};
    var approaching = 0;
    var justLeft = 0;
    var far = 0;
    for (final a in overview.alerts) {
      if (a.status != 'ACTIVE' || !fenceTypes.contains(a.type)) continue;
      switch (a.phase) {
        case 'APPROACHING':
          approaching++;
        case 'JUST_LEFT':
          justLeft++;
        case 'FAR':
          far++;
        default:
          a.type == 'FENCE_BREACH' ? far++ : approaching++;
      }
    }
    return (approaching, justLeft, far);
  }

  /// Fence tile rows: three fixed stage rows (including zeros, sum == big
  /// number); a single numberless "no breaches" row at zero.
  List<RanchTileMiniRow> _fenceBreakdownRows(
    AppLocalizations l10n,
    int fenceTotal,
    RanchAlertSummary? summary,
    RanchOverview overview,
  ) {
    if (fenceTotal <= 0) {
      return [RanchTileMiniRow(l10n.tileFenceSubClear, '')];
    }
    final sb = summary?.fenceBreakdown;
    final fb = _clientFenceBreakdown(overview);
    final segments = _pickBreakdownSegments(
      total: fenceTotal,
      server: sb == null
          ? const []
          : [sb.approaching, sb.justLeft, sb.far],
      fallback: [fb.$1, fb.$2, fb.$3],
    );
    return [
      RanchTileMiniRow(l10n.tileFencePhaseApproach, '${segments[0]}'),
      RanchTileMiniRow(l10n.tileFencePhaseJustLeft, '${segments[1]}'),
      RanchTileMiniRow(l10n.tileFencePhaseFar, '${segments[2]}'),
    ];
  }

  /// Top-three breakdown rows by type: non-zero types sorted by count desc,
  /// ties in the fixed order of [counts]; more than three types appends a
  /// numberless "+N more" row; a single numberless [emptyLabel] row at zero.
  List<RanchTileMiniRow> _typeBreakdownRows(
    AppLocalizations l10n, {
    required int total,
    required List<(String label, int count)> counts,
    required String emptyLabel,
  }) {
    if (total <= 0) return [RanchTileMiniRow(emptyLabel, '')];
    final nonZero = counts.indexed.where((e) => e.$2.$2 > 0).toList()
      ..sort((a, b) {
        final byCount = b.$2.$2.compareTo(a.$2.$2);
        return byCount != 0 ? byCount : a.$1.compareTo(b.$1);
      });
    final rows = nonZero
        .take(3)
        .map((e) => RanchTileMiniRow(e.$2.$1, '${e.$2.$2}'))
        .toList();
    if (nonZero.length > 3) {
      rows.add(RanchTileMiniRow(l10n.tileBreakdownMore(nonZero.length - 3), ''));
    }
    return rows;
  }

  /// Health tile rows from the server breakdown, or the client fallback.
  List<RanchTileMiniRow> _healthBreakdownRows(
    AppLocalizations l10n,
    int healthTotal,
    RanchAlertSummary? summary,
    RanchOverview overview,
  ) {
    if (healthTotal <= 0) {
      return [RanchTileMiniRow(l10n.tileHealthSubNone, '')];
    }
    final hb = summary?.healthBreakdown;
    final fb = _clientHealthBreakdown(overview);
    final segments = _pickBreakdownSegments(
      total: healthTotal,
      server: hb == null
          ? const []
          : [hb.fever, hb.digestive, hb.estrus, hb.epidemic, hb.ai, hb.calving],
      fallback: [
        fb.fever,
        fb.digestive,
        fb.estrus,
        fb.epidemic,
        fb.ai,
        fb.calving,
      ],
    );
    return _typeBreakdownRows(
      l10n,
      total: healthTotal,
      // Fixed tie-break order: fever, digestive, estrus, epidemic, AI,
      // calving (plan T9).
      counts: [
        (l10n.tileHealthTypeFever, segments[0]),
        (l10n.tileHealthTypeDigestive, segments[1]),
        (l10n.tileHealthTypeEstrus, segments[2]),
        (l10n.tileHealthTypeEpidemic, segments[3]),
        (l10n.tileHealthTypeAi, segments[4]),
        (l10n.tileHealthTypeCalving, segments[5]),
      ],
      emptyLabel: l10n.tileHealthSubNone,
    );
  }

  /// Device tile rows from the server breakdown, or the client fallback.
  /// The amber "needs on-site" row is appended by the section, not here.
  List<RanchTileMiniRow> _deviceBreakdownRows(
    AppLocalizations l10n,
    int deviceTotal,
    RanchAlertSummary? summary,
    RanchOverview overview,
  ) {
    if (deviceTotal <= 0) {
      return [RanchTileMiniRow(l10n.tileDeviceSubView, '')];
    }
    final db = summary?.deviceBreakdown;
    final fb = _clientDeviceBreakdown(overview);
    final segments = _pickBreakdownSegments(
      total: deviceTotal,
      server: db == null
          ? const []
          : [db.offline, db.lowBattery, db.tamper, db.clockAbnormal,
              db.linkQuality],
      fallback: [
        fb.offline,
        fb.lowBattery,
        fb.tamper,
        fb.clockAbnormal,
        fb.linkQuality,
      ],
    );
    return _typeBreakdownRows(
      l10n,
      total: deviceTotal,
      // Fixed tie-break order: offline, low battery, tamper, clock, link
      // (plan T9). needsOnSite is not part of the per-type sum.
      counts: [
        (l10n.tileDeviceTypeOffline, segments[0]),
        (l10n.tileDeviceTypeLowBattery, segments[1]),
        (l10n.tileDeviceTypeTamper, segments[2]),
        (l10n.tileDeviceTypeClock, segments[3]),
        (l10n.tileDeviceTypeLink, segments[4]),
      ],
      emptyLabel: l10n.tileDeviceSubView,
    );
  }

  /// Client-side health breakdown while the summary loads (same six types
  /// as the server healthBreakdown).
  ({int fever, int digestive, int estrus, int epidemic, int ai, int calving})
      _clientHealthBreakdown(
    RanchOverview overview,
  ) {
    var fever = 0, digestive = 0, estrus = 0, epidemic = 0, ai = 0, calving = 0;
    for (final a in overview.alerts) {
      if (a.status != 'ACTIVE') continue;
      switch (a.type) {
        case 'TEMPERATURE_ABNORMAL':
          fever++;
        case 'DIGESTIVE_ABNORMAL':
          digestive++;
        case 'ESTRUS':
          estrus++;
        case 'EPIDEMIC':
          epidemic++;
        case 'AI_ANOMALY':
          ai++;
        case 'CALVING_WARNING':
          calving++;
      }
    }
    return (
      fever: fever,
      digestive: digestive,
      estrus: estrus,
      epidemic: epidemic,
      ai: ai,
      calving: calving,
    );
  }

  /// Client-side device breakdown while the summary loads (same five types
  /// as the server deviceBreakdown; needsOnSite stays 0 — aged rows are not
  /// in the overview alert list).
  ({
    int offline,
    int lowBattery,
    int tamper,
    int clockAbnormal,
    int linkQuality,
  }) _clientDeviceBreakdown(
    RanchOverview overview,
  ) {
    var offline = 0, lowBattery = 0, tamper = 0, clock = 0, link = 0;
    for (final a in overview.alerts) {
      if (a.status != 'ACTIVE') continue;
      switch (a.type) {
        case 'DEVICE_OFFLINE':
          offline++;
        case 'DEVICE_LOW_BATTERY':
          lowBattery++;
        case 'DEVICE_TAMPER':
          tamper++;
        case 'DEVICE_CLOCK_ABNORMAL':
          clock++;
        case 'LINK_QUALITY':
          link++;
      }
    }
    return (
      offline: offline,
      lowBattery: lowBattery,
      tamper: tamper,
      clockAbnormal: clock,
      linkQuality: link,
    );
  }

  Widget _buildAlertsTab(
    BuildContext context,
    RanchOverview overview,
    RanchAlertSummary? summary,
  ) {
    final farmId = ref.watch(farmSwitcherControllerProvider).activeFarmId;
    final asyncData = farmId == null
        ? const AsyncLoading<AlertWorkbenchData>()
        : ref.watch(ranchAlertWorkbenchProvider(farmId));
    // Mark-as-source is manager-only (spec §5.4): pass null to hide the
    // trigger for other roles.
    final markSourceHandler = isEpidemicManagerRole(
      ref.watch(sessionControllerProvider).role,
    )
        ? _markDiseasedFromAlert
        : null;
    return asyncData.when(
      data: (data) => Padding(
        padding: const EdgeInsets.symmetric(horizontal: AppSpacing.md),
        child: AlertWorkbenchView(
          data: data,
          selectedBucket: 'all',
          selectedAsset: const {'all'},
          onBucket: (bucket) => context.push(
            '${AppRoute.alerts.path}?bucket=$bucket&source=overview',
          ),
          onAsset: (asset) {
            final value = asset.first;
            context.push(
              '${AppRoute.alerts.path}?asset=$value&source=${value == 'fence' ? 'fence' : 'overview'}',
            );
          },
          onItem: (item) => _openWorkbenchDetail(context, item),
          onLoadMore: () async {},
          onRanking: () => showAiRankingSheet(context, data.items),
          compact: true,
          onMarkSource: markSourceHandler,
        ),
      ),
      loading: () => const Center(child: CircularProgressIndicator()),
      error: (error, _) => Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(
              '$error',
              textAlign: TextAlign.center,
              style: const TextStyle(
                fontSize: 9,
                color: AppColors.textSecondary,
              ),
            ),
            const SizedBox(height: AppSpacing.sm),
            if (farmId != null)
              TextButton(
                onPressed: () =>
                    ref.invalidate(ranchAlertWorkbenchProvider(farmId)),
                child: Text(AppLocalizations.of(context)!.commonRetry),
              ),
          ],
        ),
      ),
    );
  }

  /// Mark-as-source handler for EPIDEMIC alert entries on the ranch alerts
  /// tab (spec §5.2 ③): shared helper runs the manager/subscription fork.
  Future<void> _markDiseasedFromAlert(WorkbenchItem item) {
    return showMarkDiseasedFromAlarm(
      context,
      ref,
      livestockId: item.asset.id,
      livestockCode: item.asset.name,
    );
  }

  Future<void> _openWorkbenchDetail(
    BuildContext context,
    WorkbenchItem item,
  ) async {
    final role = ref.read(sessionControllerProvider).role;
    final farmId = ref.read(farmSwitcherControllerProvider).activeFarmId;
    if (role == null || farmId == null) return;
    await showAlertWorkbenchDetailSheet(
      context,
      item: item,
      role: role,
      onMarkRead: (detail) async {
        final ids = detail.reasons
            .where((reason) => !reason.read)
            .map((reason) => reason.alertId)
            .toList();
        if (ids.isNotEmpty) {
          await const AlertsApiRepository().batchRead(ids);
        }
        ref.invalidate(ranchAlertWorkbenchProvider(farmId));
        ref.invalidate(alertSummaryControllerProvider);
      },
      onDismiss: (detail) async {
        for (final reason in detail.reasons) {
          await const AlertsApiRepository().dismiss(reason.alertId);
        }
        ref.invalidate(ranchAlertWorkbenchProvider(farmId));
        ref.invalidate(alertSummaryControllerProvider);
      },
      onNavigate: (route) => context.push(route),
      onTrajectory: (detail) => showTrajectorySheet(
        context,
        detail.asset.id,
        livestockCode: detail.asset.name,
      ),
      onMarkSource: isEpidemicManagerRole(role)
          ? _markDiseasedFromAlert
          : null,
    );
  }

  /// Restores the whole-farm camera after a fence is deselected (GitLab #59
  /// acceptance): the same bounds/center computation as the first-frame
  /// [_centerOnFarmOnce], but with the panel-aware padding so the fences
  /// stay above the bottom sheet. Call sites guard on a non-null → null
  /// selection transition, so this never fights the one-shot first framing
  /// (_centeredFarmId is untouched) nor fence→fence switches.
  void _restoreFarmCamera(
    List<RanchFenceData> fences,
    bool shouldTransform,
  ) {
    final allFencePoints = _allFenceDisplayPoints(fences, shouldTransform);
    if (allFencePoints.length >= 3) {
      _mapController.fitCamera(
        CameraFit.bounds(
          bounds: LatLngBounds.fromPoints(allFencePoints),
          padding: EdgeInsets.fromLTRB(
            48,
            48,
            48,
            _sheetOcclusionHeight(context) + 16,
          ),
        ),
      );
      return;
    }
    // No fences: fall back to the registered ranch coordinate and the
    // default zoom (same fallback as the initial positioning).
    final farm = ref.read(farmSwitcherControllerProvider).activeFarm;
    final center = resolveFarmMapCenter(
      fenceRings: [for (final f in fences) f.points],
      farmLatitude: farm?.latitude,
      farmLongitude: farm?.longitude,
      shouldTransform: shouldTransform,
    );
    if (center != null) {
      _mapController.move(center, MapConstants.defaultZoom);
    }
  }

  LatLng _fenceCenter(List<LatLng> points) {
    double lat = 0, lng = 0;
    for (final p in points) {
      lat += p.latitude;
      lng += p.longitude;
    }
    return LatLng(lat / points.length, lng / points.length);
  }

  /// 当前牧场的登记坐标（WGS-84，按瓦片源需要转换）；未登记时返回 null
  LatLng? _activeFarmCenter(bool shouldTransform) {
    final center = ref.read(farmSwitcherControllerProvider).activeFarmCenter;
    if (center == null) return null;
    return shouldTransform ? CoordTransform.wgs84ToGcj02(center) : center;
  }

  /// 空牧场（无围栏无牲畜）的逐瓦片判定：锚定登记坐标——本地离线包覆盖时
  /// 瓦片是 WGS-84 不转换；未登记坐标才退回粗粒度在线源判断（issue #39）。
  bool _shouldTransformAtFarmCenter() {
    final provider = _tileProvider;
    if (provider == null) return false;
    final center = ref.read(farmSwitcherControllerProvider).activeFarmCenter;
    if (center != null) return provider.shouldTransformAt(center);
    return provider.shouldTransformCoordinates();
  }

  /// All fence vertices converted to the display CRS — the exact
  /// computation the polygon layers use, shared by the first framing
  /// (_centerOnFarmOnce) and the deselected restore (_restoreFarmCamera).
  List<LatLng> _allFenceDisplayPoints(
    Iterable<RanchFenceData> fenceList,
    bool shouldTransform,
  ) {
    return [
      for (final ring in fenceList.map((f) => f.points))
        if (ring.isNotEmpty)
          ...fenceDisplayPoints(ring, gcjTiles: shouldTransform),
    ];
  }

  /// 首次加载/切换牧场后把地图定位到当前牧场的实际范围：
  /// 已画围栏→fitCamera 到全部围栏 bounds（缩放级别自动适配「正好看全」）；
  /// 尚未画围栏→退回登记坐标+默认缩放，避免停在演示默认点。
  /// （集成测试反馈 2026-11-12：固定 zoom 在大围栏牧场看不全、小围栏浪费视野。）
  void _centerOnFarmOnce(
    RanchOverview overview,
    String? farmId,
    bool shouldTransform,
    List<LatLng> livestockPoints,
  ) {
    final farmKey = farmId ?? '';
    if (_centeredFarmId == farmKey) return;
    if (_tileProvider == null) return;

    final farm = ref.read(farmSwitcherControllerProvider).activeFarm;
    final fenceRings = overview.fences
        .map((f) => f.points)
        .where((ring) => ring.isNotEmpty)
        .toList();
    final allFencePoints = _allFenceDisplayPoints(
      overview.fences,
      shouldTransform,
    );

    _centeredFarmId = farmKey;
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted || _centeredFarmId != farmKey) return;
      final displayPoints = [...allFencePoints, ...livestockPoints];
      if (displayPoints.length >= 3) {
        // T3: the first framing must reserve the bottom-sheet occlusion
        // (default snap 1 = 40% of the screen), otherwise livestock markers
        // on the southern part of the farm land behind the sheet. Same
        // padding as the fence focus / deselect restore; clamped to half the
        // screen so a tall sheet can never collapse the fit bounds.
        final bottomPadding = math.min(
          _sheetOcclusionHeight(context) + 16,
          MediaQuery.of(context).size.height / 2,
        );
        _mapController.fitCamera(
          CameraFit.bounds(
            bounds: LatLngBounds.fromPoints(displayPoints),
            padding: EdgeInsets.fromLTRB(48, 48, 48, bottomPadding),
          ),
        );
        return;
      }
      // 无围栏：退回牧场登记坐标 + 默认缩放（原行为）。
      final center = resolveFarmMapCenter(
        fenceRings: fenceRings,
        farmLatitude: farm?.latitude,
        farmLongitude: farm?.longitude,
        shouldTransform: shouldTransform,
      );
      if (center != null) {
        _mapController.move(center, MapConstants.defaultZoom);
      }
    });
  }

  /// Skeleton map shown while ranch data loads — shows map background immediately
  /// with a small loading indicator, instead of a blank spinner screen.
  Widget _buildSkeletonMap(BuildContext context) {
    return Stack(
      children: [
        FlutterMap(
          mapController: _mapController,
          options: const MapOptions(
            initialCenter: MapConstants.mapCenter,
            initialZoom: MapConstants.defaultZoom,
          ),
          children: [
            TileLayer(
              tileProvider: _tileProvider ?? _PlaceholderTileProvider(),
              urlTemplate: '',
            ),
          ],
        ),
        Positioned(
          left: 0,
          right: 0,
          bottom: AppSpacing.xl,
          child: Center(
            child: Card(
              elevation: 4,
              child: Padding(
                padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.md,
                  vertical: AppSpacing.sm,
                ),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    const SizedBox(
                      width: 18,
                      height: 18,
                      child: CircularProgressIndicator(strokeWidth: 2.5),
                    ),
                    const SizedBox(width: AppSpacing.sm),
                    Text(AppLocalizations.of(context)!.commonLoading),
                  ],
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }

  Widget _buildError(BuildContext context, String error) {
    final l10n = AppLocalizations.of(context)!;
    return Center(
      child: Card(
        margin: const EdgeInsets.all(AppSpacing.xl),
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.lg),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(
                Icons.error_outline,
                size: 48,
                color: Theme.of(context).colorScheme.error,
              ),
              const SizedBox(height: AppSpacing.md),
              Text(
                l10n.commonLoadFailed,
                style: Theme.of(context).textTheme.titleMedium,
              ),
              const SizedBox(height: AppSpacing.md),
              FilledButton(
                onPressed: () =>
                    ref.read(ranchControllerProvider.notifier).refresh(),
                child: Text(l10n.commonRetry),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Placeholder tile provider used before SmartTileProvider initializes.
class _PlaceholderTileProvider extends TileProvider {
  _PlaceholderTileProvider();
  @override
  ImageProvider getImage(TileCoordinates coords, TileLayer layer) {
    // Transparent (AssetImage('') here threw per tile and left the map white).
    return MemoryImage(TileProvider.transparentImage);
  }
}

// ── Fence name chip on map ──────────────────────────────────────────────

/// Polygon hit notifier with a write counter.
///
/// flutter_map's PolygonLayer writes [value] on every hit test that crosses
/// the layer — pointer downs AND plain mouse hover moves alike — and a
/// plain [ValueNotifier] silently dedups writes whose value equals the
/// current one (e.g. repeated misses over blank map, or a hover that re-hit
/// the fence the cursor already sits on). The counter gives the press gate
/// ([_RanchPageState._handleMapPointerDown]) an unconditional "the painter
/// ran for this press" signal that change notifications cannot provide.
class _FenceHitNotifier extends ValueNotifier<LayerHitResult<String>?> {
  _FenceHitNotifier() : super(null);

  /// Bumped on every write, including rewrites of an equal value.
  int hitTestSeq = 0;

  /// Hit values of the latest write (empty = miss). Kept alongside [value]
  /// so the press gate and the test seam can work with plain fence ids —
  /// LayerHitResult's constructor is internal to flutter_map.
  List<String> latestHitValues = const [];

  @override
  set value(LayerHitResult<String>? newValue) {
    hitTestSeq++;
    latestHitValues = newValue?.hitValues ?? const [];
    super.value = newValue;
  }

  /// Test seam: records a hit/miss as if the painter had written it.
  @visibleForTesting
  void debugRecordHitTest({String? hitFenceId}) {
    latestHitValues = hitFenceId == null ? const [] : <String>[hitFenceId];
    hitTestSeq++;
  }
}

class _FenceMapNameChip extends StatelessWidget {
  const _FenceMapNameChip({
    required this.name,
    required this.colorValue,
    required this.selected,
  });

  final String name;
  final int colorValue;
  final bool selected;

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
            vertical: AppSpacing.xs,
          ),
          decoration: BoxDecoration(
            color: Colors.white.withValues(alpha: 0.92),
            borderRadius: BorderRadius.circular(AppSpacing.sm),
            border: Border.all(
              color: selected ? accent : accent.withValues(alpha: 0.45),
              width: selected ? 2 : 1,
            ),
            boxShadow: const [BoxShadow(color: Colors.black26, blurRadius: 3)],
          ),
          child: Text(
            name,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            textAlign: TextAlign.center,
            style: Theme.of(context).textTheme.labelLarge?.copyWith(
              fontSize: 12,
              fontWeight: selected ? FontWeight.w700 : FontWeight.w600,
              color: AppColors.textPrimary,
            ),
          ),
        ),
      ),
    );
  }
}

// ── Bottom sheet tab button ──

class _SheetTab extends StatelessWidget {
  const _SheetTab({
    required this.icon,
    required this.label,
    required this.isActive,
    required this.onTap,
    this.badge,
  });

  final IconData icon;
  final String label;
  final bool isActive;
  final VoidCallback onTap;
  final int? badge;

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: GestureDetector(
        onTap: onTap,
        behavior: HitTestBehavior.opaque,
        child: Container(
          padding: const EdgeInsets.symmetric(vertical: 7),
          decoration: BoxDecoration(
            border: Border(
              bottom: BorderSide(
                color: isActive ? AppColors.primary : Colors.transparent,
                width: 2,
              ),
            ),
          ),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(
                icon,
                size: 14,
                color: isActive ? AppColors.primary : AppColors.textSecondary,
              ),
              const SizedBox(width: 3),
              Text(
                label,
                style: TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w600,
                  color: isActive ? AppColors.primary : AppColors.textSecondary,
                ),
              ),
              if (badge != null && badge! > 0) ...[
                const SizedBox(width: 3),
                Container(
                  key: const ValueKey('ranch-alert-tab-badge'),
                  padding: const EdgeInsets.symmetric(horizontal: 4),
                  constraints: const BoxConstraints(minWidth: 12),
                  decoration: BoxDecoration(
                    color: AppColors.danger,
                    borderRadius: BorderRadius.circular(6),
                  ),
                  child: Text(
                    '$badge',
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 8,
                      fontWeight: FontWeight.w700,
                      color: Colors.white,
                    ),
                  ),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

/// 健康率环形进度（方案 D Hero 卡，#8FD694）。
class _RingProgressPainter extends CustomPainter {
  _RingProgressPainter({
    required this.progress,
    required this.track,
    required this.progressColor,
  });

  final double progress;
  final Color track;
  final Color progressColor;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final radius = (size.shortestSide / 2) - 4;
    const startAngle = -math.pi / 2;

    final trackPaint = Paint()
      ..color = track
      ..style = PaintingStyle.stroke
      ..strokeWidth = 6;
    canvas.drawCircle(center, radius, trackPaint);

    final progressPaint = Paint()
      ..color = progressColor
      ..style = PaintingStyle.stroke
      ..strokeWidth = 6
      ..strokeCap = StrokeCap.round;
    canvas.drawArc(
      Rect.fromCircle(center: center, radius: radius),
      startAngle,
      2 * math.pi * progress,
      false,
      progressPaint,
    );
  }

  @override
  bool shouldRepaint(_RingProgressPainter old) =>
      old.progress != progress ||
      old.track != track ||
      old.progressColor != progressColor;
}

/// Localized label for the overview's primary health/fence alert codes.
/// Returns null for unmapped codes so callers can fall back instead of
/// leaking the raw enum into the UI (issue #6: TEMPERATURE_ABNORMAL leak).
String? criticalAlertLabel(String primaryAlert, AppLocalizations l10n) {
  return switch (primaryAlert) {
    'FEVER' => l10n.ranchAlertTypeFever,
    'TEMPERATURE_ABNORMAL' => l10n.alertTypeTemperatureAbnormal,
    'DIGESTIVE_ABNORMAL' => l10n.ranchAlertTypeDigestive,
    'ESTRUS' => l10n.ranchAlertTypeEstrus,
    'CALVING_WARNING' => l10n.ranchAlertTypeCalving,
    'EPIDEMIC' => l10n.ranchAlertTypeEpidemic,
    _ => null,
  };
}

/// Resolves a fence display name from the overview payload by fence id.
String? fenceNameFor(Iterable<RanchFenceData> fences, String? fenceId) {
  if (fenceId == null || fenceId.isEmpty) return null;
  for (final fence in fences) {
    if (fence.id == fenceId) return fence.name;
  }
  return null;
}

/// Formats a severe-alert row timestamp for the attention sheet: the API
/// string is UTC, so it must go through [parseApiTime] to land on the
/// active presentation timezone like the alert list/detail times do
/// (issue #168: the row used to render the raw UTC wall clock).
/// [unknownLabel] is returned for null/blank/unparseable input.
String formatSevereAlertOccurredAt(String? occurredAt, String unknownLabel) {
  final parsed = parseApiTime(occurredAt);
  return parsed == null ? unknownLabel : formatMdhm(parsed);
}
