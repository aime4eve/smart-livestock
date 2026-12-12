import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';

/// S1 map hierarchy: boundaries dashed #454F45, zones solid #2F6B3B.
class SiteMapLayers extends ConsumerWidget {
  const SiteMapLayers({super.key, this.shouldTransform = false});

  final bool shouldTransform;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final data = ref.watch(siteManagementControllerProvider).value;
    if (data == null || data.sites.isEmpty) return const SizedBox.shrink();
    final polygons = <Polygon>[];
    for (final site in data.sites) {
      final detail = data.detailOf(site.id);
      if (detail == null) continue;
      final boundary = detail.boundary;
      if (boundary != null && boundary.points.length >= 3) {
        final points = shouldTransform
            ? CoordTransform.wgs84ToGcj02All(boundary.points)
            : boundary.points;
        polygons.add(
          Polygon(
            points: points,
            color: AppColors.fenceApproach.withValues(alpha: 0.05),
            borderColor: AppColors.fenceApproach,
            borderStrokeWidth: 2,
            pattern: StrokePattern.dashed(segments: const [6, 4]),
          ),
        );
      }
      for (final zone in detail.zones) {
        if (zone.points.length < 3) continue;
        final points = shouldTransform
            ? CoordTransform.wgs84ToGcj02All(zone.points)
            : zone.points;
        polygons.add(
          Polygon(
            points: points,
            color: AppColors.primary.withValues(alpha: 0.08),
            borderColor: AppColors.primary,
            borderStrokeWidth: 1.6,
          ),
        );
      }
    }
    if (polygons.isEmpty) return const SizedBox.shrink();
    return PolygonLayer(polygons: polygons);
  }
}
