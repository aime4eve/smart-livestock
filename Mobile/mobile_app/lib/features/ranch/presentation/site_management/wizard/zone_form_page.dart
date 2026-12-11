import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/geometry_source_picker.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/polygon_map_editor.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/site_geometry.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_toast.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/site_draft.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart' hide Path;

/// S5/S6 区域表单。In the wizard it returns a [ZoneDraft]; from S4 it
/// creates or updates the fence through the API.
class ZoneFormPage extends ConsumerStatefulWidget {
  const ZoneFormPage({
    super.key,
    required this.siteName,
    required this.initialPoints,
    this.boundary,
    this.siteId,
    this.editing,
    this.onMoveSite,
  });

  final String siteName;
  final List<LatLng> initialPoints;
  final List<LatLng>? boundary;
  final String? siteId;
  final SiteGeometry? editing;
  final void Function(SiteGeometry zone)? onMoveSite;

  @override
  ConsumerState<ZoneFormPage> createState() => _ZoneFormPageState();
}

class _ZoneFormPageState extends ConsumerState<ZoneFormPage> {
  final _nameController = TextEditingController();
  late List<LatLng> _points;
  String _mode = 'STATUS_ONLY';
  String? _source;
  bool _ackNoBoundary = false;
  bool _saving = false;

  bool get _wizardMode => widget.siteId == null;

  @override
  void initState() {
    super.initState();
    _points = [...widget.initialPoints];
    final editing = widget.editing;
    if (editing != null) {
      _nameController.text = editing.name;
      _mode = editing.mode;
      _points = [...editing.points];
      _source = editing.source;
    }
  }

  @override
  void dispose() {
    _nameController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final validation = _validation(l10n);
    final canSave = validation.ok && _nameController.text.trim().isNotEmpty;
    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        title: Text(
          widget.editing == null
              ? l10n.fenceZoneAddTitle
              : l10n.fenceZoneEditTitle,
        ),
        leading: IconButton(
          icon: const Icon(Icons.close),
          onPressed: () => Navigator.of(context).pop(),
        ),
      ),
      body: ListView(
        key: const ValueKey('zone-form-page'),
        padding: const EdgeInsets.all(AppSpacing.lg),
        children: [
          TextField(
            key: const ValueKey('zone-form-name'),
            controller: _nameController,
            decoration: InputDecoration(
              labelText: l10n.fenceZoneName,
              hintText: l10n.fenceZoneNameHint,
            ),
            onChanged: (_) => setState(() {}),
          ),
          const SizedBox(height: AppSpacing.md),
          Text(
            l10n.fenceZoneParticipation,
            style: Theme.of(context).textTheme.labelMedium,
          ),
          const SizedBox(height: AppSpacing.sm),
          for (final entry in [
            ('ALERTS', l10n.fenceZoneModeAlert, l10n.fenceZoneModeAlertDesc),
            ('STATUS_ONLY', l10n.fenceZoneModeStatus, l10n.fenceZoneModeStatusDesc),
            ('OFF', l10n.fenceZoneModeOff, l10n.fenceZoneModeOffDesc),
          ])
            RadioListTile<String>(
              key: ValueKey('zone-form-mode-${entry.$1}'),
              value: entry.$1,
              groupValue: _mode,
              contentPadding: EdgeInsets.zero,
              title: Text(entry.$2),
              subtitle: Text(entry.$3),
              onChanged: (value) => setState(() => _mode = value!),
            ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.fenceWizardSourceNote,
            style: Theme.of(context).textTheme.labelMedium,
          ),
          const SizedBox(height: AppSpacing.sm),
          Wrap(
            spacing: AppSpacing.sm,
            runSpacing: AppSpacing.sm,
            children: [
              for (final source in [
                ('DEVICE_TRACK', l10n.fenceSourceDevice),
                ('PHONE_TRACK', l10n.fenceSourcePhone),
                ('MANUAL', l10n.fenceSourceManual),
                ('GPX', l10n.fenceSourceGpx),
              ])
                ChoiceChip(
                  key: ValueKey('zone-form-source-${source.$1}'),
                  label: Text(source.$2),
                  selected: _source == source.$1,
                  onSelected: (_) => _chooseSource(source.$1),
                ),
            ],
          ),
          const SizedBox(height: AppSpacing.md),
          PolygonMapEditor(
            points: _points,
            boundary: widget.boundary,
            height: 260,
            onChanged: (points) => setState(() => _points = points),
          ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            validation.message,
            key: const ValueKey('zone-form-validation'),
            style: Theme.of(context).textTheme.bodySmall?.copyWith(
                  color: validation.ok ? AppColors.successStrong : AppColors.danger,
                ),
          ),
          if (widget.boundary == null)
            CheckboxListTile(
              key: const ValueKey('zone-form-ack-no-boundary'),
              contentPadding: EdgeInsets.zero,
              value: _ackNoBoundary,
              title: Text(l10n.fenceZoneAckNoBoundary),
              onChanged: (value) => setState(() => _ackNoBoundary = value ?? false),
            ),
          const SizedBox(height: AppSpacing.md),
          FilledButton(
            key: const ValueKey('zone-form-save'),
            onPressed: canSave && !_saving ? () => _save(context) : null,
            child: Text(l10n.commonSave),
          ),
        ],
      ),
    );
  }

  Future<void> _chooseSource(String source) async {
    if (source == 'MANUAL') {
      setState(() {
        _source = source;
        final boundary = widget.boundary;
        _points = boundary == null
            ? samplePolygonForSource(source)
            : insetPolygon(boundary, factor: 0.5);
      });
      return;
    }
    final picked = await pickNonManualGeometry(context, source);
    if (picked == null || !mounted) return;
    setState(() {
      _source = picked.source;
      _points = picked.points;
    });
  }

  _Validation _validation(AppLocalizations l10n) {
    final boundary = widget.boundary;
    if (_points.length < 3) {
      return _Validation(false, l10n.fenceZoneNeedVertices);
    }
    if (boundary == null) {
      return _Validation(
        _ackNoBoundary,
        l10n.fenceZoneNoBoundary,
      );
    }
    if (SiteGeo.polygonsEqual(boundary, _points)) {
      return _Validation(false, l10n.fenceZoneEqual);
    }
    if (!SiteGeo.polygonContainsPolygon(boundary, _points)) {
      return _Validation(
        false,
        l10n.fenceZoneOutside('${_points.length}', widget.siteName),
      );
    }
    final area = SiteGeo.areaHectares(_points).toStringAsFixed(1);
    return _Validation(
      true,
      l10n.fenceZoneInside(widget.siteName, area),
    );
  }

  Future<void> _save(BuildContext context) async {
    final l10n = AppLocalizations.of(context)!;
    final name = _nameController.text.trim();
    if (_wizardMode) {
      Navigator.of(context).pop(
        ZoneDraft(
          name: name,
          points: _points,
          mode: _mode,
          source: _source,
        ),
      );
      return;
    }
    setState(() => _saving = true);
    try {
      final editing = widget.editing;
      if (editing == null) {
        await ref.read(siteRepositoryProvider).createZone(
              siteId: widget.siteId!,
              name: name,
              vertices: verticesToMaps(_points),
              mode: _mode,
              source: _source,
            );
      } else {
        await ref.read(siteRepositoryProvider).updateFenceGeometry(
              fenceId: editing.fenceId,
              name: name,
              vertices: verticesToMaps(_points),
              expectedVersion: editing.version,
            );
        if (_mode != editing.mode) {
          await ref.read(siteRepositoryProvider).changeZoneMode(
                widget.siteId!,
                editing.fenceId,
                _mode,
              );
        }
      }
      await ref.read(siteManagementControllerProvider.notifier).refresh();
      if (context.mounted) Navigator.of(context).pop(true);
    } catch (error) {
      if (context.mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }
}

class _Validation {
  const _Validation(this.ok, this.message);

  final bool ok;
  final String message;
}

class _ZonePreviewPainter extends CustomPainter {
  _ZonePreviewPainter({required this.boundary, required this.zone});

  final List<LatLng>? boundary;
  final List<LatLng> zone;

  @override
  void paint(Canvas canvas, Size size) {
    final all = [...?boundary, ...zone];
    if (all.isEmpty) return;
    final lats = all.map((point) => point.latitude);
    final lngs = all.map((point) => point.longitude);
    final minLat = lats.reduce((a, b) => a < b ? a : b);
    final maxLat = lats.reduce((a, b) => a > b ? a : b);
    final minLng = lngs.reduce((a, b) => a < b ? a : b);
    final maxLng = lngs.reduce((a, b) => a > b ? a : b);
    const pad = 14.0;
    Offset project(LatLng point) {
      final x = (point.longitude - minLng) /
              (maxLng - minLng == 0 ? 1 : maxLng - minLng) *
              (size.width - pad * 2) +
          pad;
      final y = (maxLat - point.latitude) /
              (maxLat - minLat == 0 ? 1 : maxLat - minLat) *
              (size.height - pad * 2) +
          pad;
      return Offset(x, y);
    }

    void draw(List<LatLng> points, Color color, bool dashed) {
      if (points.length < 3) return;
      final path = Path()..addPolygon([for (final p in points) project(p)], true);
      canvas.drawPath(
        path,
        Paint()
          ..color = color.withValues(alpha: 0.10)
          ..style = PaintingStyle.fill,
      );
      canvas.drawPath(
        path,
        Paint()
          ..color = color
          ..strokeWidth = 1.6
          ..style = PaintingStyle.stroke,
      );
    }

    if (boundary != null) {
      draw(boundary!, AppColors.fenceApproach, true);
    }
    draw(zone, AppColors.primary, false);
  }

  @override
  bool shouldRepaint(covariant _ZonePreviewPainter oldDelegate) =>
      oldDelegate.zone != zone || oldDelegate.boundary != boundary;
}
