import 'package:flutter/gestures.dart';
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

  /// GitLab #134 symptom 2 (v2 rework): index of the vertex currently being
  /// dragged, null when no drag is in flight. Claimed by the per-marker
  /// _VertexDragGestureRecognizer at pointer-down. While non-null the map
  /// interaction flags drop to none and the map sits behind an IgnorePointer
  /// — both are secondary guards now (the recogniser's arena claim already
  /// rejects every map recogniser for the dragging pointer before the first
  /// move event); they suppress gestures started by a SECOND finger during
  /// the drag.
  int? _draggingVertexIndex;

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

  /// GitLab #134 symptom 2 (v2 rework): claims a vertex drag from the
  /// per-marker _VertexDragGestureRecognizer at pointer-down time. The flag
  /// flip below is not load-bearing any more — the recogniser already
  /// resolved its arena entry as accepted inside the down dispatch, so the
  /// map's scale/drag recognisers are rejected for that pointer before any
  /// move event exists (see _VertexDragGestureRecognizer). The flags drop
  /// remains as a guard against gestures started by a second finger while
  /// the drag is live.
  void _startVertexDrag(int index) {
    if (_draggingVertexIndex != null) return;
    setState(() => _draggingVertexIndex = index);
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
                    child: IgnorePointer(
                      // GitLab #134 symptom 2 (v2 rework): while a vertex
                      // drag is live no new pointer may start a map gesture.
                      // This does not need to interrupt an in-flight map
                      // gesture — the dragging pointer's arena was already
                      // claimed by the marker recogniser at pointer-down, so
                      // the map holds no recognisers for it — and the drag
                      // itself keeps flowing through the pointer router,
                      // which ignores hit-test blockers.
                      ignoring: _draggingVertexIndex != null,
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
                            // GitLab #134 symptom 2 (v2): none while a vertex
                            // drag is claimed (secondary guard only — see
                            // _startVertexDrag), the usual all-minus-rotate
                            // otherwise.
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
                                  child: RawGestureDetector(
                                    // GitLab #134 symptom 2 (v2 rework): the
                                    // drag runs on a raw-pointer recogniser
                                    // that claims the arena at pointer-down —
                                    // flutter_map's scale recogniser can never
                                    // out-race it on touch again (the old
                                    // PanGestureRecognizer lost the 18 px vs
                                    // 36 px slop race, and the !128
                                    // interaction-flags reclaim could not land
                                    // when real touch events arrive within one
                                    // frame). Tap-to-select lives in the same
                                    // recogniser: up within tap slop is a tap.
                                    behavior: HitTestBehavior.opaque,
                                    gestures: <Type, GestureRecognizerFactory>{
                                      _VertexDragGestureRecognizer:
                                          GestureRecognizerFactoryWithHandlers<
                                            _VertexDragGestureRecognizer
                                          >(
                                            () => _VertexDragGestureRecognizer(
                                              debugOwner: this,
                                            ),
                                            (instance) {
                                              instance.onDragStart = () =>
                                                  _startVertexDrag(i);
                                              instance.onDragMove =
                                                  (position) => _onVertexDrag(
                                                    i,
                                                    position,
                                                  );
                                              instance.onDragEnd =
                                                  _endVertexDrag;
                                              instance.onDragCancel =
                                                  _endVertexDrag;
                                              instance.onTap = () => setState(
                                                () => _selectedIndex = i,
                                              );
                                            },
                                          ),
                                    },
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

/// GitLab #134 symptom 2 (v2 rework): raw-pointer vertex drag recogniser.
///
/// Why it exists: flutter_map 8.4.0's MapInteractiveViewer keeps its
/// ScaleGestureRecognizer in every pointer's gesture arena, and on touch it
/// declares at kTouchSlop (18 px) while a PanGestureRecognizer only declares
/// at kPanSlop (36 px) — the map won the arena race and swallowed vertex
/// drags. The !128 fix rebuilt the map with InteractiveFlag.none on press,
/// but that flag flip only lands on the NEXT frame; QA proved that real
/// touch streams (CDP touchStart + 12 touchMove bursts) complete entire
/// gestures inside one frame, so the flip never took effect and the map
/// still panned.
///
/// How it wins instead: this recogniser is the DEEPEST recogniser in the
/// pointer's hit-test path (the marker is inside the map's subtree), so it
/// joins the pointer's arena first and resolves accepted immediately inside
/// the down dispatch (the EagerGestureRecognizer pattern). The gesture
/// binding closes the arena as soon as the down dispatch completes, the
/// first member that declared wins, and every other member — including the
/// map's scale/drag recognisers — is rejected without ever seeing a single
/// move event. The map therefore cannot pan this pointer regardless of
/// frame timing.
///
/// The drag itself runs on the raw routed pointer events (PointerRouter
/// route registered by startTrackingPointer): no slop, no arena dependence,
/// and immune to hit-test changes (IgnorePointer during the drag).
class _VertexDragGestureRecognizer extends OneSequenceGestureRecognizer {
  _VertexDragGestureRecognizer({super.debugOwner});

  /// Fired at pointer down, right after the arena claim, so the editor can
  /// flip its secondary guards (interaction flags + IgnorePointer).
  VoidCallback? onDragStart;

  /// Raw pointer move while dragging, in global coordinates. First fires on
  /// the move that crosses the tap window below, then on every move.
  ValueChanged<Offset>? onDragMove;

  /// Pointer up after moving past the tap window: the drag committed.
  VoidCallback? onDragEnd;

  /// Pointer cancelled by the system: end the drag without any commit.
  VoidCallback? onDragCancel;

  /// Pointer up within the tap window: a tap (select the vertex).
  VoidCallback? onTap;

  /// The single claimed pointer, null while idle. A second finger on the
  /// same marker is ignored — one drag at a time, mirroring the editor's
  /// _draggingVertexIndex guard.
  int? _pointer;

  /// Down position (global) — origin of the tap/drag discrimination.
  Offset _downPosition = Offset.zero;

  /// Whether the pointer has moved past the tap window (sticky: a drag that
  /// wanders back to its origin is still a drag, not a tap).
  bool _moved = false;

  @override
  void addAllowedPointer(PointerDownEvent event) {
    if (_pointer != null) return;
    _pointer = event.pointer;
    _downPosition = event.position;
    _moved = false;
    startTrackingPointer(event.pointer, event.transform);
    onDragStart?.call();
    // Claim NOW, before flutter_map's scale recogniser crosses its slop: the
    // arena closes when the down dispatch completes, and the first member
    // that declared wins it outright.
    resolve(GestureDisposition.accepted);
  }

  @override
  void handleEvent(PointerEvent event) {
    if (event.pointer != _pointer) return;
    // Precise devices (mouse) get the tighter window, like the framework's
    // own recognisers do via their gesture settings.
    final slop = event.kind == PointerDeviceKind.mouse
        ? kPrecisePointerPanSlop
        : kTouchSlop;
    if (event is PointerMoveEvent) {
      if (!_moved && (event.position - _downPosition).distance > slop) {
        _moved = true;
      }
      if (_moved) onDragMove?.call(event.position);
    } else if (event is PointerUpEvent) {
      final moved = _moved || (event.position - _downPosition).distance > slop;
      _stopTracking();
      if (moved) {
        onDragEnd?.call();
      } else {
        onTap?.call();
      }
    } else if (event is PointerCancelEvent) {
      _stopTracking();
      onDragCancel?.call();
    }
  }

  void _stopTracking() {
    final pointer = _pointer;
    if (pointer == null) return;
    _pointer = null;
    stopTrackingPointer(pointer);
  }

  @override
  void didStopTrackingLastPointer(int pointer) {}

  @override
  String get debugDescription => 'polygon vertex drag';
}
