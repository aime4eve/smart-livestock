import 'dart:math' show min;

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:latlong2/latlong.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/map/map_constants.dart';
import 'package:hkt_livestock_agentic/core/map/map_config.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/tile_source_watermark.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/map/fence_camera.dart';
import 'package:hkt_livestock_agentic/core/models/view_state.dart';
import 'package:hkt_livestock_agentic/core/permissions/role_permission.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_edit_session.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_polygon_contains.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_state.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/fence_controller.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/fence_hit_detection.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_candidate_sheet.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_delete_dialog.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_generation_source_card.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_edit_toolbar.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_mini_title_bar.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_unsaved_dialog.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_widget.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';

class FencePage extends ConsumerStatefulWidget {
  const FencePage({super.key});

  @override
  ConsumerState<FencePage> createState() => _FencePageState();
}

class _FencePageState extends ConsumerState<FencePage>
    with TickerProviderStateMixin {
  final _mapController = MapController();
  final _gestureKey = GlobalKey();
  bool _panelOpen = false;

  late final AnimationController _breathingController;


  int _activePointerCount = 0;
  bool _isMultiTouch = false;
  int? _draggingVertexIndex;
  bool _translatingFence = false;
  Offset? _lastTranslateOffset;

  SmartTileProvider? _tileProvider;

  @override
  void initState() {
    super.initState();
    _breathingController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1500),
    );
    _initTileProvider();
  }

  Future<void> _initTileProvider() async {
    _tileProvider = await loadSmartTileProvider(
      ref,
      onSourceChanged: () { if (mounted) setState(() {}); },
    );
    if (mounted) setState(() {});
  }

  /// 初始位置：当前牧场登记坐标（屏幕坐标系）；未登记时退回演示默认点
  LatLng get _initialMapCenter {
    final center = ref.read(farmSwitcherControllerProvider).activeFarmCenter;
    final target = center ?? MapConstants.mapCenter;
    return _shouldTransformAt(target)
        ? CoordTransform.wgs84ToGcj02(target)
        : target;
  }

  /// NIX-237: per-tile GCJ-02 decision anchored at the WGS-84 point the map
  /// actually renders there. Local mbtiles (WGS-84) and the server tileserver
  /// fallback (WGS-84) must NOT be transformed even when the online source is
  /// 高德 — the global flag mis-offline-tile devices by ~500-660 m. No anchor
  /// → global-flag fallback (ranch_page mixed pattern).
  bool _shouldTransformAt(LatLng? anchor) {
    final provider = _tileProvider;
    if (provider == null) return false;
    return anchor == null
        ? provider.shouldTransformCoordinates()
        : provider.shouldTransformAt(anchor);
  }

  /// Browse-mode anchor: the first real point on the map decides which tile
  /// source serves this farm's area (same refPoint pattern as ranch_page).
  LatLng? _browseAnchor(FenceState fenceState) {
    for (final fence in fenceState.fences) {
      if (fence.points.isNotEmpty) return fence.points.first;
    }
    for (final position in fenceState.livestockPositions) {
      return position.toLatLng();
    }
    return null;
  }

  /// Edit-session anchor: the drawn polygon's first vertex (WGS-84, in
  /// memory) — every render/tap/save decision of the session must agree.
  LatLng? _sessionAnchorOf(FenceEditSession session) =>
      session.points.isEmpty ? null : session.points.first;


  @override
  void dispose() {
    _tileProvider?.dispose();
    _breathingController.dispose();
    _mapController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final fenceState = ref.watch(fenceControllerProvider);
    final role = ref.watch(sessionControllerProvider).role!;
    final farmName = ref.watch(farmSwitcherControllerProvider).activeFarmName;


    final canManage = RolePermission.canEditFence(role);
    final isEditing = fenceState.editSession != null;

    if (fenceState.selectedFenceId != null && !isEditing) {
      if (!_breathingController.isAnimating) {
        _breathingController.repeat(reverse: true);
      }
    } else {
      if (_breathingController.isAnimating) {
        _breathingController.stop();
        _breathingController.value = 0;
      }
    }

    return PopScope<void>(
      canPop: !isEditing,
      onPopInvokedWithResult: (didPop, _) async {
        if (didPop) return;
        await _handlePagePop(context);
      },
      child: Scaffold(
        key: const Key('page-fence'),
        appBar: isEditing
            ? null
            : AppBar(
                title: Text(farmName.isNotEmpty ? farmName : '围栏管理'),
                actions: const [
                  FarmSwitcher(),
                ],
              ),
        body: _buildBody(
          context,
          fenceState,
          ref.read(fenceControllerProvider.notifier),
          canManage,
          false,
        ),
      ),
    );
  }

  Widget _buildBody(
    BuildContext context,
    FenceState fenceState,
    FenceController controller,
    bool canManage,
    dynamic appMode,
  ) {
    switch (fenceState.viewState) {
      case ViewState.loading:
        return const Center(child: CircularProgressIndicator());
      case ViewState.error:
      case ViewState.forbidden:
      case ViewState.offline:
        return Center(
          child: Text(
            fenceState.message ?? '围栏不可用',
            style: Theme.of(context).textTheme.bodyLarge,
          ),
        );
      case ViewState.normal:
      case ViewState.empty:
        return _buildMap(
          context, fenceState, controller, canManage, appMode,
        );
    }
  }

  Widget _buildMap(
    BuildContext context,
    FenceState fenceState,
    FenceController controller,
    bool canManage,
    dynamic appMode,
  ) {
    const panelAnimDuration = Duration(milliseconds: 280);
    const panelCurve = Curves.easeOutCubic;
    final editSession = fenceState.editSession;
    final isEditing = editSession != null;
    final isSaving = fenceState.editMode == FenceEditMode.saving;
    final selectedFenceId = fenceState.selectedFenceId;

    return LayoutBuilder(
      builder: (context, constraints) {
        final l10n = AppLocalizations.of(context)!;
        final panelW = min(300.0, constraints.maxWidth * 0.82);

        return Stack(
          clipBehavior: Clip.none,
          children: [
            Positioned.fill(
              child: Listener(
                onPointerDown: _onPointerDown,
                onPointerMove: _onPointerMove,
                onPointerUp: _onPointerUp,
                onPointerCancel: _onPointerCancel,
                child: Stack(
                  children: [
                    Container(
                      key: _gestureKey,
                      child: FlutterMap(
                        key: const Key('fence-map'),
                        mapController: _mapController,
                        options: MapOptions(
                          initialCenter: _initialMapCenter,
                          initialZoom: MapConstants.defaultZoom,
                          // Vertex drags and fence translation must not pan the
                          // map; every other touch keeps panning available.
                          interactionOptions: InteractionOptions(
                            flags: _draggingVertexIndex != null ||
                                    _translatingFence
                                ? InteractiveFlag.all & ~InteractiveFlag.drag
                                : InteractiveFlag.all,
                          ),
                          onTap: isEditing
                              ? (editSession.tool ==
                                      FenceEditTool.insertVertex
                                  ? (tapPos, _) =>
                                      _handleEditMapTapInsert(
                                        tapPos, editSession, controller,
                                      )
                                  : null)
                              : (tapPosition, point) =>
                                  _handleMapTap(
                                    tapPosition,
                                    point,
                                    fenceState,
                                    controller,
                                  ),
                        ),
                        children: [
                          TileLayer(
                           key: ValueKey(_tileProvider?.activeSourceName),
                           urlTemplate: _tileProvider == null
                               ? MapConfig.tileUrlTemplate
                               : null,
                           tileProvider: _tileProvider,
                           userAgentPackageName:
                               'com.smartlivestock.demo',
                         ),
                          if (!isEditing)
                            AnimatedBuilder(
                              animation: _breathingController,
                              builder: (context, _) => PolygonLayer(
                                polygons:
                                    _buildBrowsePolygons(fenceState),
                              ),
                            )
                          else
                            PolygonLayer(
                              polygons:
                                  _buildEditPolygons(editSession),
                            ),
                          if (isEditing &&
                              editSession.points.length >= 2)
                            PolylineLayer(
                              polylines: [
                                Polyline(
                                  points: _shouldTransformAt(
                                      _sessionAnchorOf(editSession))
                                  ? CoordTransform.wgs84ToGcj02All(
                                      [...editSession.points, editSession.points.first])
                                  : [...editSession.points, editSession.points.first],
                                  color: AppColors.primary,
                                  strokeWidth: 2.5,
                                ),
                              ],
                            ),
                          MarkerLayer(
                            markers: [
                              if (!isEditing)
                                ..._buildLivestockMarkers(fenceState),
                              if (!isEditing)
                                ..._buildFenceNameMarkers(fenceState),
                              if (isEditing)
                                ..._buildVertexMarkers(
                                  editSession, controller, isSaving,
                                ),
                              if (isEditing &&
                                  editSession.tool ==
                                      FenceEditTool.insertVertex)
                                ..._buildEdgeMidpointMarkers(
                                  editSession, controller, isSaving,
                                ),
                            ],
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),

            if (isEditing)
              Positioned(
                top: 0,
                left: 0,
                right: 0,
                child: FenceMiniTitleBar(
                  fenceName: fenceState.selectedFence?.name ?? '',
                  onBack: () => _handleEditExit(context, controller),
                  onUndo: controller.undoEdit,
                  onRedo: controller.redoEdit,
                  canUndo: editSession.canUndo && !isSaving,
                  canRedo: editSession.canRedo && !isSaving,
                ),
              ),

            if (isEditing)
              Positioned(
                bottom: 0,
                left: 0,
                right: 0,
                child: FenceEditToolbar(
                  activeTool: editSession.tool,
                  onSave: () =>
                      _handleEditSave(context, controller, appMode),
                  canSave:
                      controller.canSaveSession(editSession),
                  canExit: !isSaving,
                  onExit: () =>
                      _handleEditExit(context, controller),
                  canSelectTool: !isSaving,
                  onSelectTool: controller.selectEditTool,
                ),
              ),

            if (!isEditing)
              AnimatedPositioned(
                duration: panelAnimDuration,
                curve: panelCurve,
                left: _panelOpen ? 0 : -panelW,
                top: 0,
                bottom: 0,
                width: panelW,
                child: Material(
                  elevation: 8,
                  shadowColor: Colors.black38,
                  color: Theme.of(context).colorScheme.surface,
                  shape: const RoundedRectangleBorder(
                    borderRadius: BorderRadius.horizontal(
                      right: Radius.circular(AppSpacing.lg),
                    ),
                  ),
                  clipBehavior: Clip.antiAlias,
                  child: SafeArea(
                    right: false,
                    child: SingleChildScrollView(
                      padding: const EdgeInsets.all(AppSpacing.lg),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Row(
                            mainAxisAlignment:
                                MainAxisAlignment.spaceBetween,
                            children: [
                              Text(
                                '牧场 (${fenceState.fences.length})',
                                key: const Key('fence-drawer-title'),
                                style: Theme.of(context)
                                    .textTheme
                                    .titleMedium,
                              ),
                              if (canManage)
                                IconButton(
                                  key: const Key('fence-add'),
                                  onPressed: () => context
                                      .push(AppRoute.fenceSites.path)
                                      .then((_) {
                                    if (true) {
                                      ref
                                          .read(fenceControllerProvider
                                              .notifier)
                                          .reloadFromRepository();
                                    }
                                  }),
                                  icon: const Icon(
                                      Icons.add_circle_outline),
                                  tooltip: '新建围栏',
                                ),
                            ],
                          ),
                          if (fenceState.fences.isEmpty)
                            Padding(
                              padding: const EdgeInsets.symmetric(
                                vertical: AppSpacing.xl,
                              ),
                              child: Center(
                                child: Text(
                                  '暂无围栏，打开菜单后点 + 创建',
                                  key: const Key('fence-empty-hint'),
                                  style: Theme.of(context)
                                      .textTheme
                                      .bodyMedium
                                      ?.copyWith(
                                        color:
                                            AppColors.textSecondary,
                                      ),
                                ),
                              ),
                            )
                          else
                            for (final fence in fenceState.fences)
                              _FenceCard(
                                fence: fence,
                                isSelected: fence.id ==
                                    fenceState.selectedFenceId,
                                canManage: canManage,
                                onTap: () {
                                  controller.select(fence.id);
                                  // Camera target must share the polygon
                                  // layer's datum (GitLab #59): the browse
                                  // polygons are drawn transformed on GCJ-02
                                  // tiles, so the camera must be too.
                                  final center = fenceDisplayCenter(
                                    fence.points,
                                    gcjTiles: _shouldTransformAt(
                                      _browseAnchor(fenceState),
                                    ),
                                  );
                                  if (center != null) {
                                    _mapController.move(center, 16.0);
                                  }
                                  setState(
                                      () => _panelOpen = false);
                                },
                                onEdit: () {
                                  controller.select(fence.id);
                                  controller
                                      .startEditing(fence.id);
                                  final center = fenceDisplayCenter(
                                    fence.points,
                                    gcjTiles: _shouldTransformAt(
                                      _browseAnchor(fenceState),
                                    ),
                                  );
                                  if (center != null) {
                                    _mapController.move(center, 16.0);
                                  }
                                  setState(
                                      () => _panelOpen = false);
                                },
                                onDelete: () =>
                                    _showDeleteDialog(
                                  context,
                                  fence,
                                  controller,
                                  appMode,
                                ),
                              ),
                        ],
                      ),
                    ),
                  ),
                ),
              ),

            if (!isEditing)
              AnimatedPositioned(
                duration: panelAnimDuration,
                curve: panelCurve,
                left: _panelOpen ? panelW + 12 : 12,
                top: 0,
                bottom: 0,
                child: Align(
                  alignment: Alignment.center,
                  child: FloatingActionButton.small(
                    key: const Key('fence-panel-toggle'),
                    heroTag: 'fence-panel-toggle',
                    onPressed: () =>
                        setState(() => _panelOpen = !_panelOpen),
                    tooltip:
                        _panelOpen ? '收起牧场列表' : '牧场列表',
                    child: Icon(_panelOpen
                        ? Icons.chevron_left
                        : Icons.menu),
                  ),
                ),
              ),

            if (!isEditing &&
                canManage &&
                fenceState.fences.isNotEmpty)
              Positioned(
                right: AppSpacing.md,
                bottom: AppSpacing.md,
                child: FloatingActionButton.extended(
                  key: const Key('fence-start-edit'),
                  heroTag: 'fence-start-edit',
                  onPressed: () {
                    if (selectedFenceId == null) {
                      ScaffoldMessenger.of(context)
                        ..hideCurrentSnackBar()
                        ..showSnackBar(
                          SnackBar(
                            content: Text(l10n.fencePleaseSelectFarm),
                          ),
                        );
                      return;
                    }
                    controller.startEditing(selectedFenceId);
                    setState(() => _panelOpen = false);
                  },
                  icon: const Icon(
                      Icons.edit_location_alt_outlined),
                  label: Text(l10n.ranchEditBoundary),
                ),
             ),
            TileSourceWatermark(provider: _tileProvider),
         ],
       );
     },
   );
 }

  List<Polygon> _buildBrowsePolygons(FenceState fenceState) {
    final t = _breathingController.value;
    final hasSelection = fenceState.selectedFenceId != null;
    final shouldTransform = _shouldTransformAt(_browseAnchor(fenceState));
    return fenceState.fences.map((fence) {
      final color = Color(fence.colorValue);
      final selected = fence.id == fenceState.selectedFenceId;
      final points = shouldTransform
          ? CoordTransform.wgs84ToGcj02All(fence.points)
          : fence.points;
      if (selected) {
        return Polygon(
          points: points,
          color: color.withValues(alpha: 0.3 + 0.1 * t),
          borderColor: color,
          borderStrokeWidth: 3.0 + 1.5 * t,
        );
      }
      return Polygon(
        points: points,
        color: color.withValues(alpha: hasSelection ? 0.08 : 0.15),
        borderColor:
            hasSelection ? color.withValues(alpha: 0.4) : color,
        borderStrokeWidth: hasSelection ? 1.5 : 2.0,
      );
    }).toList();
  }

  List<Polygon> _buildEditPolygons(FenceEditSession editSession) {
    if (editSession.points.length < 3) return const [];
    final pts = _shouldTransformAt(_sessionAnchorOf(editSession))
        ? CoordTransform.wgs84ToGcj02All(editSession.points)
        : editSession.points;
    return [
      Polygon(
        points: pts,
        color: AppColors.primary.withValues(alpha: 0.22),
        borderColor: AppColors.primary,
        borderStrokeWidth: 2.5,
      ),
    ];
  }

  List<Marker> _buildVertexMarkers(
    FenceEditSession editSession,
    FenceController controller,
    bool isSaving,
  ) {
    final isInteractive = !isSaving;
    final shouldTransform = _shouldTransformAt(_sessionAnchorOf(editSession));
    return [
      for (var i = 0; i < editSession.points.length; i++)
        Marker(
          key: Key('fence-edit-vertex-marker-$i'),
          point: shouldTransform ? CoordTransform.wgs84ToGcj02(editSession.points[i]) : editSession.points[i],
          width: 88,
          height: 88,
          alignment: Alignment.center,
          child: GestureDetector(
            key: Key('fence-edit-vertex-$i'),
            behavior: HitTestBehavior.opaque,
            onTap: isInteractive
                ? () {
                    if (editSession.tool == FenceEditTool.deleteVertex) {
                      _handleRemoveVertex(
                        context, controller, editSession, i,
                      );
                    }
                  }
                : null,
            onPanStart: isInteractive &&
                    editSession.tool == FenceEditTool.moveVertex
                ? (_) {
                    if (_isMultiTouch) return;
                    setState(() => _draggingVertexIndex = i);
                  }
                : null,
            onPanUpdate: isInteractive &&
                    editSession.tool == FenceEditTool.moveVertex
                ? (details) {
                    if (_isMultiTouch || _draggingVertexIndex != i) {
                      return;
                    }
                    _handleVertexPanUpdate(i, details.globalPosition, controller);
                  }
                : null,
            onPanEnd: isInteractive &&
                    editSession.tool == FenceEditTool.moveVertex
                ? (_) {
                    setState(() => _draggingVertexIndex = null);
                  }
                : null,
            onPanCancel: isInteractive &&
                    editSession.tool == FenceEditTool.moveVertex
                ? () {
                    setState(() => _draggingVertexIndex = null);
                  }
                : null,
            child: Center(
              child: _VertexHandle(
                highlight:
                    editSession.tool == FenceEditTool.moveVertex ||
                        editSession.tool == FenceEditTool.deleteVertex,
              ),
            ),
          ),
        ),
    ];
  }

  List<Marker> _buildEdgeMidpointMarkers(
    FenceEditSession editSession,
    FenceController controller,
    bool isSaving,
  ) {
    final shouldTransform = _shouldTransformAt(_sessionAnchorOf(editSession));
    return [
      for (var i = 0; i < editSession.points.length; i++)
        Marker(
          key: Key('fence-edit-edge-marker-$i'),
          point: shouldTransform ? CoordTransform.wgs84ToGcj02(_midPointForEdge(editSession.points, i)) : _midPointForEdge(editSession.points, i),
          width: 28,
          height: 28,
          child: GestureDetector(
            key: Key('fence-edit-edge-$i'),
            behavior: HitTestBehavior.opaque,
            onTap: !isSaving
                ? () => controller.insertDraftVertex(
                      i,
                      _midPointForEdge(editSession.points, i),
                    )
                : null,
            child: Container(
              decoration: BoxDecoration(
                color: AppColors.primary,
                shape: BoxShape.circle,
                border: Border.all(color: Colors.white, width: 2),
                boxShadow: const [
                  BoxShadow(color: Colors.black26, blurRadius: 4),
                ],
              ),
              child: const Icon(Icons.add, size: 16, color: Colors.white),
            ),
          ),
        ),
    ];
  }

  void _onPointerDown(PointerDownEvent event) {
    _activePointerCount++;
    if (_activePointerCount >= 2) {
      _isMultiTouch = true;
      if (_draggingVertexIndex != null ||
          _translatingFence ||
          _lastTranslateOffset != null) {
        setState(() {
          _draggingVertexIndex = null;
          _translatingFence = false;
          _lastTranslateOffset = null;
        });
      }
      return;
    }
    _maybeBeginFenceTranslate(event);
  }

  /// 平移工具语义：按下点在选中围栏内 → 本次拖动平移围栏（地图拖动临时禁用）；
  /// 未点中围栏（或非平移工具）→ 不拦截，交给地图平移。
  void _maybeBeginFenceTranslate(PointerDownEvent event) {
    final fenceState = ref.read(fenceControllerProvider);
    final session = fenceState.editSession;
    if (session == null ||
        fenceState.editMode == FenceEditMode.saving ||
        session.tool != FenceEditTool.translate ||
        session.points.length < 3) {
      return;
    }
    final local = _localFromGlobal(event.position);
    if (local == null) return;
    final raw = _latLngFromLocal(local);
    if (raw == null) return;
    final shouldTransform = _shouldTransformAt(_sessionAnchorOf(session));
    final point = shouldTransform ? CoordTransform.gcj02ToWgs84(raw) : raw;
    if (!fencePolygonContainsLatLng(point, session.points)) return;
    setState(() {
      _translatingFence = true;
      _lastTranslateOffset = local;
    });
  }

  void _onPointerMove(PointerMoveEvent event) {
    if (!_translatingFence || _isMultiTouch || !mounted) return;
    final local = _localFromGlobal(event.position);
    if (local == null) return;
    final previous = _lastTranslateOffset;
    if (previous == null) {
      _lastTranslateOffset = local;
      return;
    }
    final prevRaw = _latLngFromLocal(previous);
    final currRaw = _latLngFromLocal(local);
    if (prevRaw == null || currRaw == null) {
      _lastTranslateOffset = local;
      return;
    }
    // 地图屏幕坐标 → GCJ-02（高德降级），转 WGS-84 后算 delta，保证平移量与 WGS-84 存储一致
    final session = ref.read(fenceControllerProvider).editSession;
    final shouldTransform = _shouldTransformAt(
        session == null ? null : _sessionAnchorOf(session));
    final previousLatLng = shouldTransform ? CoordTransform.gcj02ToWgs84(prevRaw) : prevRaw;
    final currentLatLng = shouldTransform ? CoordTransform.gcj02ToWgs84(currRaw) : currRaw;
    ref.read(fenceControllerProvider.notifier).translateDraft(
          currentLatLng.latitude - previousLatLng.latitude,
          currentLatLng.longitude - previousLatLng.longitude,
        );
    _lastTranslateOffset = local;
  }

  Offset? _localFromGlobal(Offset global) {
    final context = _gestureKey.currentContext;
    if (context == null) return null;
    final renderBox = context.findRenderObject();
    if (renderBox is! RenderBox) return null;
    return renderBox.globalToLocal(global);
  }

  void _onPointerUp(PointerUpEvent event) {
    _activePointerCount--;
    if (_activePointerCount <= 0) {
      _activePointerCount = 0;
      _isMultiTouch = false;
    }
    if (_translatingFence && mounted) {
      setState(() {
        _translatingFence = false;
        _lastTranslateOffset = null;
      });
    } else {
      _lastTranslateOffset = null;
    }
  }

  void _onPointerCancel(PointerCancelEvent event) {
    _activePointerCount--;
    if (_activePointerCount <= 0) {
      _activePointerCount = 0;
      _isMultiTouch = false;
    }
    if (_translatingFence && mounted) {
      setState(() {
        _translatingFence = false;
        _lastTranslateOffset = null;
      });
    } else {
      _lastTranslateOffset = null;
    }
  }

  void _handleMapTap(
    TapPosition tapPosition,
    LatLng point,
    FenceState fenceState,
    FenceController controller,
  ) {
    final screenPoint = tapPosition.relative;
    if (screenPoint == null) return;
    final camera = _mapController.camera;
    final shouldTransform = _shouldTransformAt(_browseAnchor(fenceState));

    Offset project(LatLng ll) {
      // fence.points 为 WGS-84，高德降级时先转 GCJ-02 再投影到瓦片屏幕坐标
      final projected = shouldTransform ? CoordTransform.wgs84ToGcj02(ll) : ll;
      final p = camera.latLngToScreenOffset(projected);
      return Offset((p.dx as num).toDouble(), (p.dy as num).toDouble());
    }

    final hits = detectFenceHits(
      tapScreenPoint: screenPoint,
      tapLatLng: point,
      fences: fenceState.fences,
      project: project,
    );

    if (hits.isEmpty) {
      controller.select(null);
      return;
    }

    // Tier 1: inside-polygon hit — select directly, ignore boundary hits
    if (hits.first.isInside) {
      controller.select(hits.first.fenceId);
      return;
    }

    // Tier 2: boundary-only hits
    if (hits.length == 1) {
      controller.select(hits.first.fenceId);
      return;
    }

    // Multiple boundary hits — check distance ratio
    if (hits.first.boundaryDistance < 1.0) {
      // Practically on the boundary — no ambiguity.
      // Also guards against boundaryDistance == 0 (division by zero).
      controller.select(hits.first.fenceId);
      return;
    }
    final ratio = hits[1].boundaryDistance / hits.first.boundaryDistance;
    if (ratio >= 1.5) {
      // Closest fence is significantly nearer
      controller.select(hits.first.fenceId);
      return;
    }

    // Ambiguous — show candidate BottomSheet
    final candidates = <FenceItem>[];
    for (final hit in hits) {
      for (final fence in fenceState.fences) {
        if (fence.id == hit.fenceId) {
          candidates.add(fence);
          break;
        }
      }
    }
    showFenceCandidateSheet(context, candidates).then((selectedId) {
      if (selectedId != null) {
        controller.select(selectedId);
      }
    });
  }

  void _handleEditMapTapInsert(
    TapPosition tapPosition,
    FenceEditSession editSession,
    FenceController controller,
  ) {
    final local = tapPosition.relative;
    if (local == null) return;
    final edgeHit = _findNearestEdge(local, editSession.points);
    if (edgeHit == null || edgeHit.distance > 24.0) return;
    final raw = _latLngFromLocal(local);
    if (raw == null) return;
    // NIX-237: the tapped screen point is GCJ-02 under 高德 tiles — store
    // WGS-84 with the same per-tile decision the session renders with.
    final shouldTransform = _shouldTransformAt(_sessionAnchorOf(editSession));
    final insertPoint = shouldTransform ? CoordTransform.gcj02ToWgs84(raw) : raw;
    controller.insertDraftVertex(edgeHit.edgeStartIndex, insertPoint);
  }

  void _handleVertexPanUpdate(
    int vertexIndex,
    Offset globalPosition,
    FenceController controller,
  ) {
    final context = _gestureKey.currentContext;
    if (context == null) return;
    final renderBox = context.findRenderObject();
    if (renderBox is! RenderBox) return;
    final local = renderBox.globalToLocal(globalPosition);
    final raw = _latLngFromLocal(local);
    if (raw == null) return;
    final session = ref.read(fenceControllerProvider).editSession;
    final shouldTransform =
        _shouldTransformAt(session == null ? null : _sessionAnchorOf(session));
    final nextPoint = shouldTransform ? CoordTransform.gcj02ToWgs84(raw) : raw;
    controller.moveDraftVertex(vertexIndex, nextPoint);
  }

  LatLng? _latLngFromLocal(Offset localPosition) {
    try {
      final camera = _mapController.camera;
      if (camera.size.width == 0 || camera.size.height == 0) return null;
      return camera.screenOffsetToLatLng(localPosition);
    } catch (_) {
      return null;
    }
  }

  Offset? _offsetForPoint(LatLng point) {
    try {
      // NIX-237: project in screen space (GCJ-02 under 高德 tiles) so edge
      // detection matches the rendered polygon; the session anchor decides.
      final session = ref.read(fenceControllerProvider).editSession;
      final projected =
          _shouldTransformAt(session == null ? null : _sessionAnchorOf(session))
              ? CoordTransform.wgs84ToGcj02(point)
              : point;
      final offset = _mapController.camera.latLngToScreenOffset(projected);
      return Offset(
        (offset.dx as num).toDouble(),
        (offset.dy as num).toDouble(),
      );
    } catch (_) {
      return null;
    }
  }

  _EdgeHit? _findNearestEdge(Offset localPosition, List<LatLng> points) {
    if (points.length < 2) return null;
    _EdgeHit? best;
    for (var i = 0; i < points.length; i++) {
      final start = _offsetForPoint(points[i]);
      final end = _offsetForPoint(points[(i + 1) % points.length]);
      if (start == null || end == null) continue;
      final d = distanceToSegment(localPosition, start, end);
      if (best == null || d < best.distance) {
        best = _EdgeHit(edgeStartIndex: i, distance: d);
      }
    }
    return best;
  }

  static LatLng _midPointForEdge(List<LatLng> points, int edgeStartIndex) {
    final start = points[edgeStartIndex];
    final end = points[(edgeStartIndex + 1) % points.length];
    return LatLng(
      (start.latitude + end.latitude) / 2,
      (start.longitude + end.longitude) / 2,
    );
  }

  LatLng _fenceCenter(List<LatLng> points) {
    double lat = 0, lng = 0;
    for (final p in points) {
      lat += p.latitude;
      lng += p.longitude;
    }
    return LatLng(lat / points.length, lng / points.length);
  }

  Future<void> _handleEditExit(
    BuildContext context,
    FenceController controller,
  ) async {
    final fenceState = ref.read(fenceControllerProvider);
    if (fenceState.editMode == FenceEditMode.saving) return;
    final hasChanges = fenceState.editSession?.hasChanges ?? false;
    if (!hasChanges) {
      controller.cancelEditing();
      if (mounted) setState(() => _panelOpen = true);
      return;
    }
    final action = await showFenceUnsavedDialog(context);
    if (!context.mounted || action == null) return;
    switch (action) {
      case FenceUnsavedAction.save:
        await _handleEditSave(
          context, controller, false,
        );
        return;
      case FenceUnsavedAction.discard:
        controller.discardEditing();
        setState(() => _panelOpen = true);
        return;
      case FenceUnsavedAction.continueEditing:
        return;
    }
  }

  Future<void> _handleEditSave(
    BuildContext context,
    FenceController controller,
    dynamic appMode,
  ) async {
    final session = ref.read(fenceControllerProvider).editSession;
    if (session == null || !session.hasChanges) return;
    final geometryError =
        FenceController.validateDraftGeometry(session.points);
    if (geometryError != null) {
      _showSnackBar(context, geometryError);
      return;
    }
    final sessionInstanceId = session.sessionInstanceId;
    final fenceId = session.fenceId;
    // Guard against the fence being deleted concurrently while the edit
    // sheet is open: an unguarded firstWhere white-screens in release.
    FenceItem? fenceItem;
    for (final f in ref.read(fenceControllerProvider).fences) {
      if (f.id == fenceId) fenceItem = f;
    }
    if (fenceItem == null) {
      _showSnackBar(
          context, AppLocalizations.of(context)!.fenceEditTargetMissing);
      controller.discardEditing();
      return;
    }
    controller.markSavingEdit();
    try {
      await ApiClient.instance.farmPut('/fences/$fenceId', body: {
        'name': fenceItem.name,
        'vertices': [
          for (final point in session.points)
            {'lat': point.latitude, 'lng': point.longitude},
        ],
        'color': '#${fenceItem.colorValue.toRadixString(16).substring(2).toUpperCase()}',
      });
    } catch (e) {
      final restored =
          controller.restoreEditingAfterSaveFailureIfCurrent(
        sessionInstanceId: sessionInstanceId,
        fenceId: fenceId,
      );
      if (restored && context.mounted) {
        _showSnackBar(context, L10n.instance.commonSaveFailedWith(userFacingErrorMessage(e, L10n.instance)));
      }
      return;
    }
    final saved = controller.saveEditingIfCurrent(
      sessionInstanceId: sessionInstanceId,
      fenceId: fenceId,
    );
    if (!saved) return;
    controller.reloadFromRepository();
    if (context.mounted) setState(() => _panelOpen = true);
  }

  Future<void> _handlePagePop(BuildContext context) async {
    final fenceState = ref.read(fenceControllerProvider);
    final controller = ref.read(fenceControllerProvider.notifier);
    if (fenceState.editSession == null ||
        fenceState.editMode == FenceEditMode.saving) {
      return;
    }
    await _handleEditExit(context, controller);
  }

  void _showSnackBar(BuildContext context, String message) {
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(message)));
  }

  void _handleRemoveVertex(
    BuildContext context,
    FenceController controller,
    FenceEditSession editSession,
    int vertexIndex,
  ) {
    if (editSession.points.length <= 3) {
      _showSnackBar(context, '边界至少保留 3 个点');
      return;
    }
    controller.removeDraftVertex(vertexIndex);
  }

  List<Marker> _buildFenceNameMarkers(FenceState fenceState) {
    final shouldTransform = _shouldTransformAt(_browseAnchor(fenceState));
    return [
      for (final fence in fenceState.fences)
        if (fence.points.isNotEmpty)
          Marker(
            key: Key('fence-map-name-${fence.id}'),
            point: shouldTransform ? CoordTransform.wgs84ToGcj02(_fenceCenter(fence.points)) : _fenceCenter(fence.points),
            width: 140,
            height: 40,
            alignment: Alignment.center,
            child: _FenceMapNameChip(
              name: fence.name,
              colorValue: fence.colorValue,
              selected: fence.id == fenceState.selectedFenceId,
            ),
          ),
    ];
  }

  List<Marker> _buildLivestockMarkers(FenceState fenceState) {
    if (fenceState.livestockPositions.isEmpty) return const [];
    final shouldTransform = _shouldTransformAt(_browseAnchor(fenceState));
    return fenceState.livestockPositions.map((p) {
      final label = p.livestockCode ?? p.livestockId ?? '';
      return Marker(
        point: shouldTransform ? CoordTransform.wgs84ToGcj02(p.toLatLng()) : p.toLatLng(),
        width: 32,
        height: 32,
        child: Tooltip(
          message: label,
          preferBelow: false,
          child: Container(
            decoration: const BoxDecoration(
              color: AppColors.primary,
              shape: BoxShape.circle,
              boxShadow: [BoxShadow(color: Colors.black26, blurRadius: 3)],
            ),
            child: Center(
              child: Text(
                label.isNotEmpty ? label.replaceAll('SL-2024-', '') : '?',
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 9,
                  fontWeight: FontWeight.bold,
                ),
              ),
            ),
          ),
        ),
      );
    }).toList();
  }

  Future<void> _showDeleteDialog(
    BuildContext context,
    FenceItem fence,
    FenceController controller,
    dynamic appMode,
  ) async {
    final l10n = AppLocalizations.of(context)!;
    final choice = await showFenceDeleteConfirmDialog(
      context,
      fenceName: fence.name,
    );
    if (choice == null || !context.mounted) return;
    final deleteAlerts = choice == FenceDeleteAlertsChoice.deleteWithAlerts;
    try {
      final result = await ApiClient.instance
          .farmDeleteJson('/fences/${fence.id}?deleteAlerts=$deleteAlerts');
      if (!context.mounted) return;
      controller.reloadFromRepository();
      final deletedAlerts = (result['deletedAlerts'] as num?)?.toInt() ?? 0;
      final abortedSessions =
          (result['abortedSessions'] as num?)?.toInt() ?? 0;
      final String message;
      if (abortedSessions > 0) {
        message = l10n.ranchFenceDeletedWithSessions(
            fence.name, abortedSessions);
      } else if (deleteAlerts && deletedAlerts > 0) {
        message = l10n.ranchFenceDeletedWithAlerts(fence.name, deletedAlerts);
      } else {
        message = l10n.ranchFenceDeleted(fence.name);
      }
      ScaffoldMessenger.of(context)
        ..hideCurrentSnackBar()
        ..showSnackBar(
          SnackBar(content: Text(message)),
        );
    } catch (e) {
      if (!context.mounted) return;
      ScaffoldMessenger.of(context)
        ..hideCurrentSnackBar()
        ..showSnackBar(
          SnackBar(content: Text(l10n.commonDeleteFailed(userFacingErrorMessage(e, l10n)))),
        );
    }
  }
}

class _VertexHandle extends StatelessWidget {
  const _VertexHandle({required this.highlight});

  static const double _outerDiameter = 44;
  final bool highlight;

  @override
  Widget build(BuildContext context) {
    final outerColor = highlight ? AppColors.primary : Colors.white;
    const borderColor = AppColors.primary;
    final innerColor = highlight ? Colors.white : AppColors.primary;

    return SizedBox(
      width: _outerDiameter,
      height: _outerDiameter,
      child: Container(
        decoration: BoxDecoration(
          color: outerColor,
          shape: BoxShape.circle,
          border: Border.all(color: borderColor, width: 2),
          boxShadow: const [
            BoxShadow(color: Colors.black26, blurRadius: 4),
          ],
        ),
        child: Center(
          child: Container(
            width: 10,
            height: 10,
            decoration: BoxDecoration(
              color: innerColor,
              shape: BoxShape.circle,
            ),
          ),
        ),
      ),
    );
  }
}

class _EdgeHit {
  const _EdgeHit({required this.edgeStartIndex, required this.distance});
  final int edgeStartIndex;
  final double distance;
}

class _FenceCard extends StatelessWidget {
  const _FenceCard({
    required this.fence,
    required this.isSelected,
    required this.canManage,
    required this.onTap,
    required this.onEdit,
    required this.onDelete,
  });

  final FenceItem fence;
  final bool isSelected;
  final bool canManage;
  final VoidCallback onTap;
  final VoidCallback onEdit;
  final VoidCallback onDelete;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Card(
      key: Key('fence-card-${fence.id}'),
      margin: const EdgeInsets.only(bottom: AppSpacing.sm),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(AppSpacing.md),
        side: isSelected
            ? BorderSide(color: Color(fence.colorValue), width: 2)
            : BorderSide.none,
      ),
      child: InkWell(
        borderRadius: BorderRadius.circular(AppSpacing.md),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.md),
          child: Row(
            children: [
              Container(
                width: 4,
                height: 40,
                decoration: BoxDecoration(
                  color: Color(fence.colorValue),
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
              const SizedBox(width: AppSpacing.md),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      fence.name,
                      style:
                          Theme.of(context).textTheme.titleSmall,
                    ),
                    const SizedBox(height: AppSpacing.xs),
                    Row(
                      children: [
                        _StatusLabel(active: fence.active),
                        const SizedBox(width: AppSpacing.sm),
                        Flexible(
                          child: Text(
                            l10n.fenceHeadCount('${fence.livestockCount}'),
                            style: Theme.of(context)
                                .textTheme
                                .bodySmall,
                          ),
                        ),
                      ],
                    ),
                    // Generation provenance (spec §4.3); hidden when null.
                    if (fence.generationMetadata != null) ...[
                      const SizedBox(height: AppSpacing.sm),
                      FenceGenerationSourceCard(
                        metadata: fence.generationMetadata!,
                      ),
                    ],
                  ],
                ),
              ),
              if (canManage) ...[
                IconButton(
                  key: Key('fence-edit-${fence.id}'),
                  onPressed: onEdit,
                  icon:
                      const Icon(Icons.edit_outlined, size: 20),
                  tooltip: '编辑',
                ),
                IconButton(
                  key: Key('fence-delete-${fence.id}'),
                  onPressed: onDelete,
                  icon: const Icon(Icons.delete_outline,
                      size: 20),
                  tooltip: '删除',
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _StatusLabel extends StatelessWidget {
  const _StatusLabel({required this.active});
  final bool active;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.sm, vertical: 2),
      decoration: BoxDecoration(
        color: active
            ? AppColors.success.withValues(alpha: 0.1)
            : AppColors.textSecondary.withValues(alpha: 0.1),
        borderRadius: BorderRadius.circular(4),
      ),
      child: Text(
        active ? '启用' : '停用',
        style: Theme.of(context).textTheme.bodySmall?.copyWith(
              color: active
                  ? AppColors.success
                  : AppColors.textSecondary,
              fontSize: 11,
            ),
      ),
    );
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
          constraints: const BoxConstraints(maxWidth: 132),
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
            boxShadow: const [
              BoxShadow(color: Colors.black26, blurRadius: 3),
            ],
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
