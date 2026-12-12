import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/track_collect_page.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/track_draft_controller.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/track_draft_wizard_page.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/widgets/fence_track_import_dialog.dart';
import 'package:latlong2/latlong.dart';

/// Result of a geometry-source flow. [source] is the API value persisted in
/// generationMetadata; MANUAL is handled by the caller because it only seeds
/// the map.
class PickedGeometry {
  const PickedGeometry({
    required this.points,
    required this.source,
    this.metadata,
  });

  final List<LatLng> points;
  final String source;
  final Map<String, Object>? metadata;
}

/// Opens the existing device-track wizard, phone-track collector or GPX
/// import dialog and returns WGS-84 vertices. Returns null when cancelled.
Future<PickedGeometry?> pickNonManualGeometry(
  BuildContext context,
  String source,
) async {
  switch (source) {
    case 'DEVICE_TRACK':
      final result = await Navigator.of(context).push<TrackDraftCompletion>(
        MaterialPageRoute(builder: (_) => const TrackDraftWizardPage()),
      );
      if (result == null) return null;
      return PickedGeometry(
        points: result.vertices,
        source: source,
        metadata: result.metadata,
      );
    case 'PHONE_TRACK':
      final result = await Navigator.of(context).push<TrackCollectResult>(
        MaterialPageRoute(builder: (_) => const TrackCollectPage()),
      );
      if (result == null) return null;
      return PickedGeometry(points: result.vertices, source: source);
    case 'GPX':
      final result = await showDialog<FenceTrackImportResult>(
        context: context,
        builder: (_) => const FenceTrackImportDialog(),
      );
      if (result == null) return null;
      return PickedGeometry(points: result.vertices, source: source);
    default:
      return null;
  }
}
