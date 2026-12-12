import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:latlong2/latlong.dart';

enum SiteGeometryKind { boundary, zone, editing, outside, clipPreview }

/// Map layer for P4 boundary/zone polygons (S1/S3b/S5b/S6/S7).
class FenceGeometryLayer extends StatelessWidget {
  const FenceGeometryLayer({
    super.key,
    required this.points,
    this.kind = SiteGeometryKind.zone,
    this.shouldTransform = false,
  });

  final List<LatLng> points;
  final SiteGeometryKind kind;
  final bool shouldTransform;

  @override
  Widget build(BuildContext context) {
    if (points.length < 3) return const SizedBox.shrink();
    final screen = shouldTransform
        ? CoordTransform.wgs84ToGcj02All(points)
        : points;
    final style = switch (kind) {
      SiteGeometryKind.boundary => (
          AppColors.fenceApproach.withValues(alpha: 0.06),
          AppColors.fenceApproach,
          2.0,
          true,
        ),
      SiteGeometryKind.zone => (
          AppColors.primary.withValues(alpha: 0.08),
          AppColors.primary,
          1.6,
          false,
        ),
      SiteGeometryKind.editing => (
          AppColors.primary.withValues(alpha: 0.14),
          AppColors.primary,
          2.2,
          false,
        ),
      SiteGeometryKind.outside => (
          AppColors.danger.withValues(alpha: 0.10),
          AppColors.danger,
          2.0,
          false,
        ),
      SiteGeometryKind.clipPreview => (
          AppColors.info.withValues(alpha: 0.12),
          AppColors.info,
          1.6,
          true,
        ),
    };
    return PolygonLayer(
      polygons: [
        Polygon(
          points: screen,
          color: style.$1,
          borderColor: style.$2,
          borderStrokeWidth: style.$3,
          pattern: style.$4
              ? StrokePattern.dashed(segments: const [6, 4])
              : StrokePattern.solid(),
        ),
      ],
    );
  }
}
