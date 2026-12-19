import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// Points sampled along a circle of [radiusM] around [centre] (WGS-84).
/// Rendered as a closed dashed polyline — flutter_map's CircleLayer cannot
/// dash, and the prototype guard circle is dashed.
List<LatLng> guardCirclePoints(LatLng centre, double radiusM,
    {int segments = 64}) {
  // Metres → degrees: latitude is constant; longitude shrinks by cos(lat).
  final dLat = radiusM / 111320.0;
  final dLng = radiusM / (111320.0 * math.cos(centre.latitude * math.pi / 180));
  return List.generate(
    segments,
    (i) {
      final angle = 2 * math.pi * i / segments;
      return LatLng(
        centre.latitude + dLat * math.sin(angle),
        centre.longitude + dLng * math.cos(angle),
      );
    },
    growable: false,
  );
}

/// M2 anchor map (prototype screen M2): anchor pin (info colour) + 50 m
/// dashed guard circle + frame-cluster centre ring + the anchor→centre
/// connecting line + legend. The API exposes the cluster median only — no
/// individual frames — so the "frame cloud" of the prototype degrades to the
/// centre ring + distance line + the frame count in the progress card; no
/// synthetic per-frame dots are drawn.
class AnchorMap extends StatefulWidget {
  const AnchorMap({
    super.key,
    required this.anchor,
    required this.tileProvider,
    this.basis,
  });

  final LatLng anchor;
  final SmartTileProvider? tileProvider;

  /// Live frame-cluster median (null until the first frame arrives).
  final LatLng? basis;

  @override
  State<AnchorMap> createState() => _AnchorMapState();
}

class _AnchorMapState extends State<AnchorMap> {
  // Coordinate rule (gateway NIX-219 precedent): [anchor]/[basis] are always
  // WGS-84 (what the GPS pipeline stores and the server distance math
  // expects). The display transform follows the serving tiles (高德 → GCJ-02).
  LatLng _toDisplay(LatLng p) {
    final t = widget.tileProvider;
    return t != null && t.shouldTransformAt(p)
        ? CoordTransform.wgs84ToGcj02(p)
        : p;
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final tileProvider = widget.tileProvider;
    final anchor = _toDisplay(widget.anchor);
    final basis = widget.basis == null ? null : _toDisplay(widget.basis!);

    if (tileProvider == null) {
      return const Center(child: CircularProgressIndicator());
    }

    // Guard-circle vertices are computed in WGS-84 then converted the same
    // way as every other data point (高德 tiles → GCJ-02).
    final circlePoints = guardCirclePoints(
      widget.anchor,
      kCalibrationGuardCircleM,
    ).map(_toDisplay).toList(growable: false);

    return Stack(
      key: const Key('calibration-anchor-map'),
      children: [
        FlutterMap(
          options: MapOptions(
            initialCenter: anchor,
            initialZoom: 16,
            // Read-only status map: pan/zoom allowed, no editing.
            interactionOptions: const InteractionOptions(
              flags: InteractiveFlag.drag | InteractiveFlag.pinchZoom,
            ),
          ),
          children: [
            TileLayer(
              key: ValueKey(tileProvider.activeSourceName),
              tileProvider: tileProvider,
              userAgentPackageName: 'com.smartlivestock.demo',
            ),
            // 50 m guard circle: closed dashed polyline (info colour).
            PolylineLayer(polylines: [
              Polyline(
                points: circlePoints,
                strokeWidth: 1.5,
                color: AppColors.calibrationInfo,
                pattern: StrokePattern.dashed(segments: const [6, 4]),
              ),
              if (basis != null)
                Polyline(
                  points: [anchor, basis],
                  strokeWidth: 2,
                  color: AppColors.calibrationPrimary,
                  pattern: StrokePattern.dashed(segments: const [6, 4]),
                ),
            ]),
            MarkerLayer(markers: [
              // Anchor pin (info colour).
              Marker(
                key: const Key('calibration-anchor-pin'),
                point: anchor,
                width: 30,
                height: 30,
                child: const Icon(Icons.location_on,
                    color: AppColors.calibrationInfo, size: 30),
              ),
              // Frame-cluster centre ring (hollow, primary colour).
              if (basis != null)
                Marker(
                  key: const Key('calibration-basis-ring'),
                  point: basis,
                  width: 14,
                  height: 14,
                  child: Container(
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      border: Border.all(
                        color: AppColors.calibrationPrimary,
                        width: 2.5,
                      ),
                    ),
                  ),
                ),
            ]),
          ],
        ),
        Positioned(
          left: AppSpacing.md,
          bottom: AppSpacing.md,
          child: Container(
            key: const Key('calibration-map-legend'),
            padding: const EdgeInsets.symmetric(
              horizontal: AppSpacing.md,
              vertical: AppSpacing.sm,
            ),
            decoration: BoxDecoration(
              color: Colors.white.withValues(alpha: 0.92),
              borderRadius: BorderRadius.circular(AppSpacing.sm),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                _legendDot(
                  color: AppColors.calibrationInfo,
                  label: l10n.calibrationLegendAnchor,
                ),
                _legendDot(
                  color: AppColors.calibrationPrimary.withValues(alpha: 0.75),
                  label: l10n.calibrationLegendFrame,
                ),
                _legendDot(
                  color: Colors.transparent,
                  border: AppColors.calibrationPrimary,
                  label: l10n.calibrationLegendCenter,
                ),
                _legendDot(
                  color: Colors.transparent,
                  border: AppColors.calibrationInfo,
                  dashed: true,
                  label: l10n.calibrationLegendGuardCircle,
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }

  Widget _legendDot({
    required Color color,
    required String label,
    Color? border,
    bool dashed = false,
  }) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 1),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 9,
            height: 9,
            decoration: BoxDecoration(
              color: color,
              shape: BoxShape.circle,
              border: border == null
                  ? null
                  : Border.all(color: border, width: 1.5),
            ),
          ),
          const SizedBox(width: 6),
          Text(label, style: const TextStyle(fontSize: 10)),
        ],
      ),
    );
  }
}
