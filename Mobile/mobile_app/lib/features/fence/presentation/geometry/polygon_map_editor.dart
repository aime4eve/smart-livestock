import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:geolocator/geolocator.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/map/map_config.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_toast.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// Reusable polygon map editor for P4 boundaries/zones.
///
/// Points enter/leave in WGS-84; the map keeps them in the tile provider's
/// screen datum (GCJ-02 under AMap), the same NIX-237 rule as FenceFormPage.
class PolygonMapEditor extends ConsumerStatefulWidget {
  const PolygonMapEditor({
    super.key,
    required this.points,
    required this.onChanged,
    this.boundary,
    this.height = 240,
    this.minVertices = 3,
    this.maxVertices = 12,
    this.allowMapTap = false,
    this.boundaryColor,
    this.selectedVertexColor,
    this.cornerLabel,
    this.showLegend = false,
    this.showLocateButton = false,
    this.outsideVertices = const [],
  });

  final List<LatLng> points;
  final List<LatLng>? boundary;
  final ValueChanged<List<LatLng>> onChanged;
  final double height;
  final int minVertices;
  final int maxVertices;
  final bool allowMapTap;
  final Color? boundaryColor;
  final Color? selectedVertexColor;
  final String? cornerLabel;
  final bool showLegend;

  /// GitLab #56: offer a "locate to current position" button that centres
  /// the map on the device's GPS fix (fence_form_page _locateToGps
  /// precedent, incl. Web permission degradation to a toast).
  final bool showLocateButton;

  /// GitLab #117: vertices of the zones that the revalidation flags as
  /// falling outside the edited boundary. Rendered as red dots plus a
  /// matching legend item, so "将越界" in the zone list is locatable on the
  /// map. Read-only reference dots — they never replace the editable
  /// vertices.
  final List<LatLng> outsideVertices;

  @override
  ConsumerState<PolygonMapEditor> createState() => _PolygonMapEditorState();
}

class _PolygonMapEditorState extends ConsumerState<PolygonMapEditor> {
  final MapController _mapController = MapController();
  final GlobalKey _mapKey = GlobalKey();
  SmartTileProvider? _tileProvider;
  late List<LatLng> _screenPoints;
  List<LatLng>? _screenBoundary;
  List<LatLng>? _screenOutside;
  int? _selectedIndex;
  bool _fitted = false;

  /// GitLab #134 symptom 2: index of the vertex whose hit window currently
  /// holds the pressed pointer, null when no vertex drag is in flight.
  /// While non-null the map interaction flags drop to none so the map's
  /// recognisers cannot out-race the vertex pan (see _onVertexPressDown).
  int? _draggingVertexIndex;

  /// Half of the 44x44 marker box: the vertex hit window radius in screen
  /// px used by _vertexIndexAt.
  static const double _vertexHitRadius = 22;

  bool get _shouldTransform =>
      _tileProvider?.shouldTransformAt(_center) ?? false;

  LatLng get _center {
    final all = [...widget.points, ...?widget.boundary];
    if (all.isEmpty) return const LatLng(28.229, 112.938);
    final lat = all.map((p) => p.latitude).reduce((a, b) => a + b) / all.length;
    final lng =
        all.map((p) => p.longitude).reduce((a, b) => a + b) / all.length;
    return LatLng(lat, lng);
  }

  @override
  void initState() {
    super.initState();
    _screenPoints = [...widget.points];
    _screenBoundary = widget.boundary == null ? null : [...widget.boundary!];
    _screenOutside = widget.outsideVertices.isEmpty
        ? null
        : [...widget.outsideVertices];
    _loadTiles();
  }

  @override
  void didUpdateWidget(covariant PolygonMapEditor oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (!_samePoints(oldWidget.points, widget.points)) {
      _screenPoints = _toScreen(widget.points);
    }
    if (!_samePoints(
      oldWidget.boundary ?? const [],
      widget.boundary ?? const [],
    )) {
      _screenBoundary = widget.boundary == null
          ? null
          : _toScreen(widget.boundary!);
    }
    if (!_samePoints(oldWidget.outsideVertices, widget.outsideVertices)) {
      _screenOutside = widget.outsideVertices.isEmpty
          ? null
          : _toScreen(widget.outsideVertices);
    }
  }

  Future<void> _loadTiles() async {
    _tileProvider = await loadSmartTileProvider(
      ref,
      onSourceChanged: () {
        if (!mounted) return;
        setState(() {
          _syncScreenLists();
        });
      },
    );
    if (!mounted) return;
    setState(_syncScreenLists);
  }

  /// Re-derives every screen-datum list from the widget inputs (WGS-84 in,
  /// tile datum out). One place so the transform decision can never drift
  /// between points/boundary/outside vertices.
  void _syncScreenLists() {
    _screenPoints = _toScreen(widget.points);
    _screenBoundary = widget.boundary == null
        ? null
        : _toScreen(widget.boundary!);
    _screenOutside = widget.outsideVertices.isEmpty
        ? null
        : _toScreen(widget.outsideVertices);
  }

  List<LatLng> _toScreen(List<LatLng> points) {
    if (_shouldTransform) return CoordTransform.wgs84ToGcj02All(points);
    return [...points];
  }

  List<LatLng> _toWgs(List<LatLng> points) {
    if (_shouldTransform) return CoordTransform.gcj02ToWgs84All(points);
    return [...points];
  }

  void _emit() {
    widget.onChanged(_toWgs(_screenPoints));
  }

  void _fit() {
    if (_fitted || _screenPoints.isEmpty) return;
    final all = [..._screenPoints, ...?_screenBoundary];
    if (all.isEmpty) return;
    _fitted = true;
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      final lats = all.map((p) => p.latitude);
      final lngs = all.map((p) => p.longitude);
      final bounds = LatLngBounds(
        LatLng(
          lats.reduce((a, b) => a < b ? a : b),
          lngs.reduce((a, b) => a < b ? a : b),
        ),
        LatLng(
          lats.reduce((a, b) => a > b ? a : b),
          lngs.reduce((a, b) => a > b ? a : b),
        ),
      );
      _mapController.fitCamera(
        CameraFit.bounds(bounds: bounds, padding: const EdgeInsets.all(32)),
      );
    });
  }

  void _addVertex() {
    final l10n = AppLocalizations.of(context)!;
    if (_screenPoints.length >= widget.maxVertices) {
      SiteToast.show(context, l10n.fenceBoundaryMaxVertices);
      return;
    }
    setState(() {
      if (_screenPoints.length >= 2) {
        var bestIndex = 0;
        var bestDistance = 0.0;
        for (var i = 0; i < _screenPoints.length; i++) {
          final a = _screenPoints[i];
          final b = _screenPoints[(i + 1) % _screenPoints.length];
          final d =
              (a.latitude - b.latitude).abs() +
              (a.longitude - b.longitude).abs();
          if (d > bestDistance) {
            bestDistance = d;
            bestIndex = i;
          }
        }
        final a = _screenPoints[bestIndex];
        final b = _screenPoints[(bestIndex + 1) % _screenPoints.length];
        _screenPoints.insert(
          bestIndex + 1,
          LatLng(
            (a.latitude + b.latitude) / 2,
            (a.longitude + b.longitude) / 2,
          ),
        );
        _selectedIndex = bestIndex + 1;
      } else {
        _screenPoints.add(_mapController.camera.center);
        _selectedIndex = _screenPoints.length - 1;
      }
    });
    _emit();
  }

  void _deleteSelected() {
    final l10n = AppLocalizations.of(context)!;
    if (_selectedIndex == null) return;
    if (_screenPoints.length <= widget.minVertices) {
      SiteToast.show(context, l10n.fenceBoundaryMinVertices);
      return;
    }
    setState(() {
      _screenPoints.removeAt(_selectedIndex!);
      _selectedIndex = null;
    });
    _emit();
  }

  /// FenceFormPage._locateToGps precedent: ask once, request when still
  /// denied; degrade to a toast on Web/denied/failed — never crash.
  Future<void> _locateToCurrentPosition() async {
    final l10n = AppLocalizations.of(context)!;
    try {
      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (!mounted) return;
      if (permission == LocationPermission.denied ||
          permission == LocationPermission.deniedForever) {
        SiteToast.show(context, l10n.fenceFormLocatePermissionDenied);
        return;
      }
      final pos = await Geolocator.getCurrentPosition();
      if (!mounted) return;
      // The GPS fix is WGS-84; convert into the tile screen datum the same
      // way drawn vertices are converted (_toScreen, NIX-237).
      final fix = _shouldTransform
          ? CoordTransform.wgs84ToGcj02(LatLng(pos.latitude, pos.longitude))
          : LatLng(pos.latitude, pos.longitude);
      _mapController.move(fix, 16);
    } catch (_) {
      // Browser/device location may be unavailable; editing stays usable.
      if (mounted) SiteToast.show(context, l10n.fenceFormLocateFailed);
    }
  }

  void _reset() {
    final l10n = AppLocalizations.of(context)!;
    setState(() {
      _screenPoints = _toScreen(widget.points);
      _selectedIndex = null;
    });
    _emit();
    // GitLab #115: the reset semantics already worked (screen points snap
    // back to the parent's draft) — only the completion toast was missing.
    SiteToast.show(context, l10n.fenceBoundaryResetToast);
  }

  void _onVertexDrag(int index, Offset globalPosition) {
    final context = _mapKey.currentContext;
    if (context == null) return;
    final box = context.findRenderObject();
    if (box is! RenderBox) return;
    final local = box.globalToLocal(globalPosition);
    final camera = _mapController.camera;
    final next = camera.screenOffsetToLatLng(local);
    setState(() => _screenPoints[index] = next);
    _emit();
  }

  /// GitLab #134 symptom 2: on touch devices flutter_map's
  /// MapInteractiveViewer puts its ScaleGestureRecognizer into a
  /// GestureArenaTeam as captain, and its axis drag recognisers declare at
  /// kTouchSlop (18 px) while the vertex pan only declares at kPanSlop
  /// (36 px) — so on touch the map wins the arena and swallows the drag
  /// (mouse wins because its slop is ~1 px and the vertex pan declares
  /// first). Raw pointer events bypass the arena entirely, so the per-marker
  /// Listener claims the press here: when it lands inside a vertex hit
  /// window we drop the map interaction flags to none via setState — the
  /// rebuild makes flutter_map dispose its drag recognisers, which leave the
  /// pointer's arena, and the vertex pan wins uncontested. Flags are
  /// restored in _endVertexDrag (onPanEnd/onPanCancel/onPointerUp/
  /// onPointerCancel). Worst case (the frame lands after the slop threshold)
  /// degrades to the previous behaviour: that one drag becomes a map pan.
  void _onVertexPressDown(PointerDownEvent event) {
    if (_draggingVertexIndex != null) return;
    final index = _vertexIndexAt(event.position);
    if (index == null) return;
    setState(() => _draggingVertexIndex = index);
  }

  /// Nearest editable vertex within its 44x44 hit window of the given
  /// global position, or null. Marker screen positions come from the live
  /// map camera, so they stay correct while zoomed/panned/fitted.
  int? _vertexIndexAt(Offset globalPosition) {
    final context = _mapKey.currentContext;
    if (context == null) return null;
    final box = context.findRenderObject();
    if (box is! RenderBox) return null;
    final camera = _mapController.camera;
    final mapOrigin = box.localToGlobal(Offset.zero);
    int? nearest;
    var nearestDistance = _vertexHitRadius;
    for (var i = 0; i < _screenPoints.length; i++) {
      final screen = mapOrigin + camera.latLngToScreenOffset(_screenPoints[i]);
      final distance = (globalPosition - screen).distance;
      if (distance <= nearestDistance) {
        nearestDistance = distance;
        nearest = i;
      }
    }
    return nearest;
  }

  /// Ends a claimed vertex drag and restores the map interaction flags.
  void _endVertexDrag() {
    if (_draggingVertexIndex == null) return;
    setState(() => _draggingVertexIndex = null);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    _fit();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        ClipRRect(
          borderRadius: AppRadius.mdAll,
          child: SizedBox(
            height: widget.height,
            child: Stack(
              children: [
                Positioned.fill(
                  child: Listener(
                    key: _mapKey,
                    behavior: HitTestBehavior.translucent,
                    child: FlutterMap(
                      mapController: _mapController,
                      options: MapOptions(
                        initialCenter: _screenPoints.isEmpty
                            ? _center
                            : _screenPoints.first,
                        initialZoom: 15,
                        onTap: widget.allowMapTap
                            ? (_, point) {
                                if (_screenPoints.length >=
                                    widget.maxVertices) {
                                  SiteToast.show(
                                    context,
                                    AppLocalizations.of(
                                      context,
                                    )!.fenceBoundaryMaxVertices,
                                  );
                                  return;
                                }
                                setState(() {
                                  _screenPoints.add(point);
                                  _selectedIndex = _screenPoints.length - 1;
                                });
                                _emit();
                              }
                            : null,
                        interactionOptions: InteractionOptions(
                          // GitLab #134 symptom 2: none while a vertex drag
                          // is claimed (see _onVertexPressDown), the usual
                          // all-minus-rotate otherwise.
                          flags: _draggingVertexIndex == null
                              ? InteractiveFlag.all & ~InteractiveFlag.rotate
                              : InteractiveFlag.none,
                        ),
                      ),
                      children: [
                        TileLayer(
                          key: ValueKey(_tileProvider?.activeSourceName),
                          urlTemplate: _tileProvider == null
                              ? MapConfig.tileUrlTemplate
                              : null,
                          tileProvider: _tileProvider,
                          userAgentPackageName: 'com.smartlivestock.demo',
                        ),
                        if (_screenBoundary != null &&
                            _screenBoundary!.length >= 3)
                          PolygonLayer(
                            polygons: [
                              Polygon(
                                points: _screenBoundary!,
                                color: AppColors.fenceApproach.withValues(
                                  alpha: 0.06,
                                ),
                                borderColor:
                                    widget.boundaryColor ??
                                    AppColors.fenceApproach,
                                borderStrokeWidth: 2,
                                pattern: StrokePattern.dashed(
                                  segments: const [6, 4],
                                ),
                              ),
                            ],
                          ),
                        if (_screenPoints.length >= 3)
                          PolygonLayer(
                            polygons: [
                              Polygon(
                                points: _screenPoints,
                                color: AppColors.primary.withValues(
                                  alpha: 0.14,
                                ),
                                borderColor: AppColors.primary,
                                borderStrokeWidth: 2,
                              ),
                            ],
                          ),
                        MarkerLayer(
                          markers: [
                            for (var i = 0; i < _screenPoints.length; i++)
                              Marker(
                                key: ValueKey('polygon-vertex-$i'),
                                point: _screenPoints[i],
                                width: 44,
                                height: 44,
                                alignment: Alignment.center,
                                child: Listener(
                                  // GitLab #134 symptom 2: raw pointer
                                  // events bypass the gesture arena, so this
                                  // Listener always sees the press and can
                                  // reclaim the map's interaction flags
                                  // before the arena race is decided.
                                  onPointerDown: _onVertexPressDown,
                                  onPointerUp: (_) => _endVertexDrag(),
                                  onPointerCancel: (_) => _endVertexDrag(),
                                  child: GestureDetector(
                                    behavior: HitTestBehavior.opaque,
                                    onTap: () =>
                                        setState(() => _selectedIndex = i),
                                    onPanUpdate: (details) => _onVertexDrag(
                                      _draggingVertexIndex ?? i,
                                      details.globalPosition,
                                    ),
                                    onPanEnd: (_) => _endVertexDrag(),
                                    onPanCancel: () => _endVertexDrag(),
                                    child: Center(
                                      child: Container(
                                        width: _selectedIndex == i ? 28 : 24,
                                        height: _selectedIndex == i ? 28 : 24,
                                        decoration: BoxDecoration(
                                          color: _selectedIndex == i
                                              ? (widget.selectedVertexColor ??
                                                    AppColors.warning)
                                              : AppColors.primary,
                                          shape: BoxShape.circle,
                                          border: Border.all(
                                            color: Colors.white,
                                            width: 2,
                                          ),
                                        ),
                                      ),
                                    ),
                                  ),
                                ),
                              ),
                          ],
                        ),
                        // GitLab #117: red dots on the zone vertices the
                        // revalidation flagged as outside the boundary.
                        // Read-only (no gesture child), so they can never
                        // steal a tap from the editable vertices above.
                        if (_screenOutside != null &&
                            _screenOutside!.isNotEmpty)
                          MarkerLayer(
                            markers: [
                              for (var i = 0; i < _screenOutside!.length; i++)
                                Marker(
                                  key: ValueKey('polygon-outside-vertex-$i'),
                                  point: _screenOutside![i],
                                  width: 32,
                                  height: 32,
                                  alignment: Alignment.center,
                                  child: Center(
                                    child: Container(
                                      width: 12,
                                      height: 12,
                                      decoration: BoxDecoration(
                                        color: AppColors.danger,
                                        shape: BoxShape.circle,
                                        border: Border.all(
                                          color: Colors.white,
                                          width: 2,
                                        ),
                                      ),
                                    ),
                                  ),
                                ),
                            ],
                          ),
                      ],
                    ),
                  ),
                ),
                if (widget.showLocateButton)
                  Positioned(
                    right: 8,
                    bottom: 8,
                    child: Material(
                      color: Colors.white.withValues(alpha: 0.9),
                      borderRadius: BorderRadius.circular(20),
                      child: IconButton(
                        key: const ValueKey('polygon-editor-locate'),
                        tooltip: l10n.fenceFormLocate,
                        icon: const Icon(Icons.my_location, size: 20),
                        onPressed: _locateToCurrentPosition,
                      ),
                    ),
                  ),
                if (widget.cornerLabel != null)
                  Positioned(
                    top: 8,
                    left: 8,
                    child: Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 7,
                        vertical: 3,
                      ),
                      decoration: BoxDecoration(
                        color: Colors.white.withValues(alpha: 0.9),
                        borderRadius: BorderRadius.circular(6),
                      ),
                      child: Text(
                        widget.cornerLabel!,
                        style: const TextStyle(fontSize: 10),
                      ),
                    ),
                  ),
                if (widget.showLegend)
                  Positioned(
                    left: 8,
                    bottom: 8,
                    child: Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 7,
                        vertical: 4,
                      ),
                      decoration: BoxDecoration(
                        color: Colors.white.withValues(alpha: 0.9),
                        borderRadius: BorderRadius.circular(6),
                      ),
                      // GitLab #117: when the boundary editor flags zone
                      // vertices as outside, the legend grows the matching
                      // "越界顶点" item so the red dots on the map read.
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Container(
                                width: 8,
                                height: 8,
                                decoration: const BoxDecoration(
                                  color: AppColors.primary,
                                  shape: BoxShape.circle,
                                ),
                              ),
                              const SizedBox(width: 5),
                              Text(
                                AppLocalizations.of(
                                  context,
                                )!.fenceBoundaryLegendEditing,
                                style: const TextStyle(fontSize: 10),
                              ),
                            ],
                          ),
                          if (_screenOutside != null &&
                              _screenOutside!.isNotEmpty) ...[
                            const SizedBox(height: 3),
                            Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Container(
                                  width: 8,
                                  height: 8,
                                  decoration: const BoxDecoration(
                                    color: AppColors.danger,
                                    shape: BoxShape.circle,
                                  ),
                                ),
                                const SizedBox(width: 5),
                                Text(
                                  AppLocalizations.of(
                                    context,
                                  )!.fenceBoundaryLegendOutside,
                                  style: const TextStyle(
                                    fontSize: 10,
                                    color: AppColors.danger,
                                  ),
                                ),
                              ],
                            ),
                          ],
                        ],
                      ),
                    ),
                  ),
              ],
            ),
          ),
        ),
        const SizedBox(height: AppSpacing.sm),
        Row(
          children: [
            Expanded(
              child: OutlinedButton.icon(
                key: const ValueKey('polygon-editor-add'),
                onPressed: _addVertex,
                icon: const Icon(Icons.add, size: 16),
                label: Text(l10n.commonAdd),
              ),
            ),
            const SizedBox(width: AppSpacing.sm),
            Expanded(
              child: OutlinedButton.icon(
                key: const ValueKey('polygon-editor-delete'),
                onPressed:
                    _selectedIndex == null ||
                        _screenPoints.length <= widget.minVertices
                    ? null
                    : _deleteSelected,
                icon: const Icon(Icons.remove, size: 16),
                label: Text(l10n.commonDelete),
              ),
            ),
            const SizedBox(width: AppSpacing.sm),
            Expanded(
              child: OutlinedButton.icon(
                key: const ValueKey('polygon-editor-reset'),
                onPressed: _reset,
                icon: const Icon(Icons.restart_alt, size: 16),
                label: Text(l10n.fenceFormReset),
              ),
            ),
          ],
        ),
      ],
    );
  }
}

bool _samePoints(List<LatLng> a, List<LatLng> b) {
  if (a.length != b.length) return false;
  for (var i = 0; i < a.length; i++) {
    if ((a[i].latitude - b[i].latitude).abs() > 1e-9 ||
        (a[i].longitude - b[i].longitude).abs() > 1e-9) {
      return false;
    }
  }
  return true;
}
