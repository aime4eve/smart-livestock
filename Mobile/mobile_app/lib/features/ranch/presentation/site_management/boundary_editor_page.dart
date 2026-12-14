import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/polygon_map_editor.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/site_geometry.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_toast.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/site_draft.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// S7 安全边界多边形编辑。The editor keeps the polygon simple (vertex list)
/// and runs the same containment pre-check as the backend before saving.
class BoundaryEditorPage extends ConsumerStatefulWidget {
  const BoundaryEditorPage({
    super.key,
    required this.siteId,
    required this.siteName,
    required this.boundary,
    required this.zones,
    this.initialPoints,
  });

  final String siteId;
  final String siteName;
  final SiteGeometry? boundary;
  final List<SiteGeometry> zones;
  final List<LatLng>? initialPoints;

  @override
  ConsumerState<BoundaryEditorPage> createState() => _BoundaryEditorPageState();
}

class _BoundaryEditorPageState extends ConsumerState<BoundaryEditorPage> {
  late List<LatLng> _points;
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    _points = [
      ...(widget.boundary?.points ??
          widget.initialPoints ??
          samplePolygonForSource('MANUAL')),
    ];
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final validation = _validation(l10n);
    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        title: Text(
          widget.boundary == null
              ? l10n.fenceBoundaryConfigTitle
              : l10n.fenceBoundaryEditTitle,
        ),
        leading: IconButton(
          icon: const Icon(Icons.close),
          onPressed: () => Navigator.of(context).pop(),
        ),
        actions: [
          TextButton(
            key: const ValueKey('boundary-editor-reset'),
            onPressed: () {
              setState(() {
                _points = [
                  ...(widget.boundary?.points ??
                      widget.initialPoints ??
                      samplePolygonForSource('MANUAL')),
                ];
              });
              // GitLab #115: reset already restored the draft — surface the
              // O8 completion toast so the action is observable.
              SiteToast.show(context, l10n.fenceBoundaryResetToast);
            },
            child: Text(l10n.fenceFormReset),
          ),
        ],
      ),
      body: ListView(
        key: const ValueKey('boundary-editor-page'),
        padding: const EdgeInsets.all(AppSpacing.lg),
        children: [
          PolygonMapEditor(
            points: _points,
            height: 260,
            boundaryColor: AppColors.info,
            selectedVertexColor: AppColors.successStrong,
            cornerLabel: l10n.fenceBoundaryMapHint,
            showLocateButton: true, // #56
            showLegend: true,
            // GitLab #117: vertices of the zones the revalidation flags as
            // crossing the boundary — drawn as red dots with a legend item.
            outsideVertices: [
              for (final zone in validation.outsideZones) ...zone.points,
            ],
            onChanged: (points) => setState(() => _points = points),
          ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.fenceBoundaryVertexCount('${_points.length}'),
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(height: AppSpacing.sm),
          for (var i = 0; i < _points.length; i++)
            Container(
              key: ValueKey('boundary-vertex-$i'),
              margin: const EdgeInsets.only(bottom: AppSpacing.sm),
              padding: const EdgeInsets.symmetric(
                horizontal: AppSpacing.md,
                vertical: 6,
              ),
              decoration: BoxDecoration(
                color: AppColors.surfaceAlt,
                borderRadius: AppRadius.mdAll,
                border: Border.all(color: AppColors.border),
              ),
              child: Row(
                children: [
                  Expanded(
                    child: Text(
                      '${_points[i].latitude.toStringAsFixed(6)}, '
                      '${_points[i].longitude.toStringAsFixed(6)}',
                    ),
                  ),
                  IconButton(
                    key: ValueKey('boundary-vertex-edit-$i'),
                    visualDensity: VisualDensity.compact,
                    icon: const Icon(Icons.edit_outlined, size: 16),
                    onPressed: () => _editVertex(i),
                  ),
                  IconButton(
                    key: ValueKey('boundary-vertex-delete-$i'),
                    visualDensity: VisualDensity.compact,
                    icon: const Icon(Icons.delete_outline, size: 16),
                    onPressed: _points.length <= 3
                        ? null
                        : () => setState(() => _points.removeAt(i)),
                  ),
                ],
              ),
            ),
          SizedBox(
            width: double.infinity,
            child: OutlinedButton(
              key: const ValueKey('boundary-add-vertex'),
              onPressed: _addVertex,
              child: Text(l10n.commonAdd),
            ),
          ),
          const SizedBox(height: AppSpacing.md),
          Text(
            validation.message,
            key: const ValueKey('boundary-editor-validation'),
            style: Theme.of(context).textTheme.bodySmall?.copyWith(
              color: validation.ok ? AppColors.successStrong : AppColors.danger,
            ),
          ),
          if (widget.zones.isNotEmpty) ...[
            const SizedBox(height: AppSpacing.sm),
            for (final zone in widget.zones)
              _AffectedZoneRow(zone: zone, boundary: _points),
          ],
          const SizedBox(height: AppSpacing.md),
          FilledButton(
            key: const ValueKey('boundary-editor-save'),
            onPressed: validation.ok && !_saving ? () => _save(context) : null,
            child: Text(l10n.fenceBoundarySave),
          ),
        ],
      ),
    );
  }

  ({bool ok, String message, List<SiteGeometry> outsideZones})
      _validation(AppLocalizations l10n) {
    if (_points.length < 3) {
      return (
        ok: false,
        message: l10n.fenceBoundaryMinVertices,
        outsideZones: const [],
      );
    }
    if (widget.zones.isEmpty) {
      return (
        ok: true,
        message: l10n.fenceBoundaryNoZones,
        outsideZones: const [],
      );
    }
    final outsideZones = <SiteGeometry>[];
    for (final zone in widget.zones) {
      if (!SiteGeo.polygonContainsPolygon(_points, zone.points)) {
        outsideZones.add(zone);
      }
    }
    if (outsideZones.isEmpty) {
      return (
        ok: true,
        message: l10n.fenceBoundaryRevalidateOk('${widget.zones.length}'),
        outsideZones: const [],
      );
    }
    return (
      ok: false,
      message: l10n.fenceBoundaryRevalidateBad(
        '${widget.zones.length - outsideZones.length}',
        '${outsideZones.length}',
        outsideZones.map((zone) => zone.name).join('、'),
      ),
      outsideZones: outsideZones,
    );
  }

  void _addVertex() {
    final last = _points.last;
    final first = _points.first;
    setState(() {
      _points.add(
        LatLng(
          (last.latitude + first.latitude) / 2,
          (last.longitude + first.longitude) / 2,
        ),
      );
    });
  }

  Future<void> _editVertex(int index) async {
    final l10n = AppLocalizations.of(context)!;
    final point = _points[index];
    final lat = TextEditingController(text: point.latitude.toStringAsFixed(6));
    final lng = TextEditingController(text: point.longitude.toStringAsFixed(6));
    final saved = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text(l10n.fenceWizardSourceNote),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              key: const ValueKey('boundary-vertex-lat'),
              controller: lat,
              keyboardType: TextInputType.number,
            ),
            const SizedBox(height: 8),
            TextField(
              key: const ValueKey('boundary-vertex-lng'),
              controller: lng,
              keyboardType: TextInputType.number,
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: Text(l10n.commonCancel),
          ),
          FilledButton(
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: Text(l10n.commonSave),
          ),
        ],
      ),
    );
    if (saved == true) {
      final newLat = double.tryParse(lat.text);
      final newLng = double.tryParse(lng.text);
      if (newLat != null && newLng != null) {
        setState(() => _points[index] = LatLng(newLat, newLng));
      }
    }
  }

  Future<void> _save(BuildContext context) async {
    final l10n = AppLocalizations.of(context)!;
    setState(() => _saving = true);
    try {
      final boundary = widget.boundary;
      if (boundary == null) {
        await ref
            .read(siteRepositoryProvider)
            .createBoundary(
              siteId: widget.siteId,
              name: widget.siteName,
              vertices: verticesToMaps(_points),
            );
      } else {
        await ref
            .read(siteRepositoryProvider)
            .updateFenceGeometry(
              fenceId: boundary.fenceId,
              name: boundary.name.isEmpty ? widget.siteName : boundary.name,
              vertices: verticesToMaps(_points),
              expectedVersion: boundary.version,
            );
      }
      await ref.read(siteManagementControllerProvider.notifier).refresh();
      if (context.mounted) {
        SiteToast.show(context, l10n.fenceBoundarySaved);
        Navigator.of(context).pop(true);
      }
    } catch (error) {
      if (context.mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }
}

class _AffectedZoneRow extends StatelessWidget {
  const _AffectedZoneRow({required this.zone, required this.boundary});

  final SiteGeometry zone;
  final List<LatLng> boundary;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final equal = SiteGeo.polygonsEqual(boundary, zone.points);
    final inside =
        !equal && SiteGeo.polygonContainsPolygon(boundary, zone.points);
    final status = equal
        ? l10n.fenceBoundaryEqual
        : inside
        ? l10n.fenceBoundaryInRange
        : l10n.fenceBoundaryWillCross;
    final color = inside ? AppColors.successStrong : AppColors.danger;
    return Padding(
      padding: const EdgeInsets.only(bottom: 3),
      child: Row(
        children: [
          Expanded(child: Text(zone.name)),
          Text(
            '${SiteGeo.areaHectares(zone.points).toStringAsFixed(1)} ha',
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(width: AppSpacing.sm),
          Text(
            status,
            style: Theme.of(context).textTheme.bodySmall?.copyWith(
              color: color,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
      ),
    );
  }
}
