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
    this.draft,
    this.onMoveSite,
  });

  final String siteName;
  final List<LatLng> initialPoints;
  final List<LatLng>? boundary;
  final String? siteId;
  final SiteGeometry? editing;
  final ZoneDraft? draft;
  final void Function(SiteGeometry zone)? onMoveSite;

  @override
  ConsumerState<ZoneFormPage> createState() => _ZoneFormPageState();
}

class _ZoneFormPageState extends ConsumerState<ZoneFormPage> {
  final _nameController = TextEditingController();
  late List<LatLng> _points;
  String _mode = 'STATUS_ONLY';
  String? _source;
  late String? _siteId;
  late String _siteName;
  late List<LatLng>? _boundary;
  bool _ackNoBoundary = false;
  bool _saving = false;
  bool _clipping = false;
  int _step = 0;
  List<LatLng>? _clipOriginal;

  bool get _wizardMode => widget.siteId == null;

  @override
  void initState() {
    super.initState();
    _points = [...widget.initialPoints];
    _siteId = widget.siteId;
    _siteName = widget.siteName;
    _boundary = widget.boundary;
    _step = widget.editing == null ? 0 : 1;
    final editing = widget.editing;
    if (editing != null) {
      _nameController.text = editing.name;
      _mode = editing.mode;
      _points = [...editing.points];
      _source = editing.source;
    } else if (widget.draft != null) {
      _nameController.text = widget.draft!.name;
      _mode = widget.draft!.mode;
      _points = [...widget.draft!.points];
      _source = widget.draft!.source;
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
          _StepHeader(step: _step),
          const SizedBox(height: AppSpacing.md),
          if (_step == 0) _basicStep(l10n) else _geometryStep(l10n, validation),
        ],
      ),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.lg),
          child: Row(
            children: [
              if (_step == 0)
                Expanded(
                  child: OutlinedButton(
                    onPressed: () => Navigator.of(context).pop(),
                    child: Text(l10n.commonCancel),
                  ),
                )
              else
                Expanded(
                  child: OutlinedButton(
                    key: const ValueKey('zone-form-previous'),
                    onPressed: () => setState(() => _step = 0),
                    child: Text(l10n.commonPrevious),
                  ),
                ),
              const SizedBox(width: AppSpacing.sm),
              Expanded(
                child: FilledButton(
                  key: _step == 0
                      ? const ValueKey('zone-form-next')
                      : const ValueKey('zone-form-save'),
                  onPressed: _saving
                      ? null
                      : _step == 0
                      ? _next
                      : (canSave ? () => _save(context) : null),
                  child: Text(_step == 0 ? l10n.commonNext : l10n.commonSave),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _next() {
    final l10n = AppLocalizations.of(context)!;
    if (_nameController.text.trim().isEmpty) {
      SiteToast.show(context, l10n.fenceZoneNameRequired);
      return;
    }
    setState(() => _step = 1);
  }

  Widget _basicStep(AppLocalizations l10n) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (_siteId != null) ...[
          Container(
            padding: const EdgeInsets.symmetric(
              horizontal: AppSpacing.md,
              vertical: 10,
            ),
            decoration: BoxDecoration(
              color: AppColors.surfaceAlt,
              borderRadius: AppRadius.mdAll,
              border: Border.all(color: AppColors.border),
            ),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        l10n.fenceZoneSite,
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                      Text(
                        _siteName,
                        style: Theme.of(context).textTheme.bodyMedium,
                      ),
                    ],
                  ),
                ),
                if (widget.editing != null)
                  TextButton(
                    key: const ValueKey('zone-form-change-site'),
                    onPressed: _changeSite,
                    child: Text(l10n.fenceZoneChangeSite),
                  )
                else
                  Text(
                    l10n.fenceZoneSiteFromEntry,
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
              ],
            ),
          ),
          const SizedBox(height: AppSpacing.sm),
        ],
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
          (
            'STATUS_ONLY',
            l10n.fenceZoneModeStatus,
            l10n.fenceZoneModeStatusDesc,
          ),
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
          l10n.fenceZoneGeometryNote,
          style: Theme.of(context).textTheme.bodySmall,
        ),
      ],
    );
  }

  Widget _geometryStep(AppLocalizations l10n, _Validation validation) {
    final sources = [
      ('DEVICE_TRACK', l10n.fenceZoneDeviceTrack, l10n.fenceZoneDeviceTrackSub),
      ('PHONE_TRACK', l10n.fenceZonePhoneTrack, l10n.fenceZonePhoneTrackSub),
      ('MANUAL', l10n.fenceZoneManualTrack, l10n.fenceZoneManualSub),
      ('GPX', l10n.fenceZoneGpxTitle, l10n.fenceZoneGpxSub),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          l10n.fenceWizardSourceNote,
          style: Theme.of(context).textTheme.labelMedium,
        ),
        const SizedBox(height: AppSpacing.sm),
        for (final source in sources) ...[
          _SourceCard(
            key: ValueKey('zone-form-source-${source.$1}'),
            title: source.$2,
            subtitle: source.$3,
            selected: _source == source.$1,
            onTap: () => _chooseSource(source.$1),
          ),
          const SizedBox(height: AppSpacing.sm),
        ],
        const SizedBox(height: AppSpacing.sm),
        PolygonMapEditor(
          points: _points,
          boundary: _boundary,
          height: 260,
          allowMapTap: _source == 'MANUAL',
          showLocateButton: true, // #56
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
        if (!validation.ok && _boundary != null && _points.length >= 3)
          Padding(
            padding: const EdgeInsets.only(top: 3),
            child: Text(
              l10n.fenceZoneAdjustHint,
              key: const ValueKey('zone-form-adjust-hint'),
              style: Theme.of(
                context,
              ).textTheme.bodySmall?.copyWith(color: AppColors.danger),
            ),
          ),
        if (_boundary != null && _clipOriginal != null) ...[
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.fenceZoneClipResult(
              _siteName,
              SiteGeo.areaHectares(_points).toStringAsFixed(1),
            ),
            key: const ValueKey('zone-form-clip-result'),
            style: Theme.of(
              context,
            ).textTheme.bodySmall?.copyWith(color: AppColors.infoStrong),
          ),
          Row(
            children: [
              Expanded(
                child: FilledButton(
                  key: const ValueKey('zone-form-apply-clip'),
                  onPressed: () {
                    setState(() => _clipOriginal = null);
                    SiteToast.show(context, l10n.fenceZoneClipApplied);
                  },
                  child: Text(l10n.fenceZoneApplyClip),
                ),
              ),
              const SizedBox(width: AppSpacing.sm),
              Expanded(
                child: OutlinedButton(
                  key: const ValueKey('zone-form-cancel-clip'),
                  onPressed: () => setState(() {
                    _points = [..._clipOriginal!];
                    _clipOriginal = null;
                  }),
                  child: Text(l10n.fenceZoneCancelClip),
                ),
              ),
            ],
          ),
        ] else if (_boundary != null &&
            !validation.ok &&
            _points.length >= 3) ...[
          const SizedBox(height: AppSpacing.sm),
          OutlinedButton(
            key: const ValueKey('zone-form-clip-preview'),
            onPressed: _clipping ? null : _clip,
            child: Text(l10n.fenceZoneClipPreview),
          ),
        ],
        if (_points.length >= 3 &&
            SiteGeo.equivalentRadiusMeters(_points) <= 50) ...[
          const SizedBox(height: AppSpacing.sm),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(AppSpacing.md),
            decoration: BoxDecoration(
              color: AppColors.warningSoft,
              borderRadius: AppRadius.mdAll,
            ),
            child: Text(
              l10n.fenceSmallFenceApproachUnavailable,
              key: const ValueKey('zone-form-small-fence'),
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ),
        ],
        if (_boundary == null)
          CheckboxListTile(
            key: const ValueKey('zone-form-ack-no-boundary'),
            contentPadding: EdgeInsets.zero,
            value: _ackNoBoundary,
            title: Text(l10n.fenceZoneAckNoBoundary),
            onChanged: (value) =>
                setState(() => _ackNoBoundary = value ?? false),
          ),
      ],
    );
  }

  Future<void> _chooseSource(String source) async {
    if (source == 'MANUAL') {
      setState(() {
        _source = source;
        final boundary = _boundary;
        _points = boundary == null
            ? samplePolygonForSource(source)
            : insideSeedPolygon(boundary);
      });
      return;
    }
    final picked = await pickNonManualGeometry(context, source);
    if (picked == null || !mounted) return;
    setState(() {
      _source = picked.source;
      _clipOriginal = null;
      _points = capVertices(picked.points);
    });
  }

  Future<void> _changeSite() async {
    final l10n = AppLocalizations.of(context)!;
    final data = ref.read(siteManagementControllerProvider).value;
    if (data == null) return;
    final candidates = data.sites
        .where((site) => site.active && site.id != _siteId)
        .toList();
    if (candidates.isEmpty) {
      SiteToast.show(context, l10n.fenceZoneNoOtherSite);
      return;
    }
    final selected = await showModalBottomSheet<String>(
      context: context,
      builder: (sheetContext) => Padding(
        padding: const EdgeInsets.all(AppSpacing.lg),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              l10n.fenceZoneChangeSiteTitle,
              style: Theme.of(sheetContext).textTheme.titleMedium,
            ),
            const SizedBox(height: 4),
            Text(
              l10n.fenceZoneChangeSiteNote,
              style: Theme.of(sheetContext).textTheme.bodySmall,
            ),
            const SizedBox(height: AppSpacing.sm),
            for (final site in candidates)
              ListTile(
                key: ValueKey('zone-change-site-${site.id}'),
                contentPadding: EdgeInsets.zero,
                title: Text(site.name),
                subtitle: Text(
                  site.boundaryAreaHectares == null
                      ? l10n.fenceSiteNoBoundary
                      : l10n.fenceSiteSubtitleBoundary(
                          site.boundaryAreaHectares!.toStringAsFixed(1),
                        ),
                ),
                onTap: () => Navigator.of(sheetContext).pop(site.id),
              ),
            Align(
              alignment: Alignment.centerRight,
              child: TextButton(
                onPressed: () => Navigator.of(sheetContext).pop(),
                child: Text(l10n.commonCancel),
              ),
            ),
          ],
        ),
      ),
    );
    if (selected == null || !mounted) return;
    final target = data.sites.where((site) => site.id == selected).firstOrNull;
    final targetDetail = data.detailOf(selected);
    if (target == null) return;
    setState(() {
      _siteId = selected;
      _siteName = target.name;
      _boundary = targetDetail?.boundary?.points;
    });
    SiteToast.show(context, l10n.fenceZoneChangedSite);
  }

  _Validation _validation(AppLocalizations l10n) {
    final boundary = _boundary;
    if (_points.length < 3) {
      return _Validation(false, l10n.fenceZoneNeedVertices);
    }
    // TODO #36: self-intersecting zone ring (track envelope tightening or
    // manual vertex drags) — same gate as the wizard boundary, so the
    // backend invalidGeometry rejection can never be reached from the UI.
    if (!SiteGeo.isValidBoundary(_points)) {
      return _Validation(false, l10n.fenceWizardGeometryInvalid);
    }
    if (boundary == null) {
      return _Validation(_ackNoBoundary, l10n.fenceZoneNoBoundary);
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
    return _Validation(true, l10n.fenceZoneInside(widget.siteName, area));
  }

  Future<void> _clip() async {
    final l10n = AppLocalizations.of(context)!;
    final boundary = _boundary;
    if (boundary == null) {
      SiteToast.show(context, l10n.fenceZoneClipNoBoundary);
      return;
    }
    setState(() => _clipping = true);
    try {
      final clipped = await ref
          .read(siteRepositoryProvider)
          .clipZone(boundary: boundary, zone: _points);
      if (!mounted) return;
      if (clipped.length < 3) {
        SiteToast.show(context, l10n.fenceZoneClipEmpty);
        return;
      }
      setState(() {
        _clipOriginal = [..._points];
        _points = clipped;
      });
    } catch (error) {
      if (mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    } finally {
      if (mounted) setState(() => _clipping = false);
    }
  }

  Future<void> _save(BuildContext context) async {
    final l10n = AppLocalizations.of(context)!;
    final name = _nameController.text.trim();
    if (_wizardMode) {
      Navigator.of(context).pop(
        ZoneDraft(name: name, points: _points, mode: _mode, source: _source),
      );
      return;
    }
    setState(() => _saving = true);
    try {
      final editing = widget.editing;
      if (editing == null) {
        await ref
            .read(siteRepositoryProvider)
            .createZone(
              siteId: widget.siteId!,
              name: name,
              vertices: verticesToMaps(_points),
              mode: _mode,
              source: _source,
            );
      } else {
        await ref
            .read(siteRepositoryProvider)
            .updateFenceGeometry(
              fenceId: editing.fenceId,
              name: name,
              vertices: verticesToMaps(_points),
              expectedVersion: editing.version,
            );
        if (_mode != editing.mode) {
          await ref
              .read(siteRepositoryProvider)
              .changeZoneMode(_siteId!, editing.fenceId, _mode);
        }
        if (_siteId != widget.siteId) {
          await ref
              .read(siteRepositoryProvider)
              .moveZoneToSite(fenceId: editing.fenceId, siteId: _siteId!);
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

class _StepHeader extends StatelessWidget {
  const _StepHeader({required this.step});

  final int step;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final labels = [l10n.fenceZoneStepBasic, l10n.fenceZoneStepGeometry];
    return Row(
      children: [
        for (var i = 0; i < labels.length; i++) ...[
          if (i > 0) const Expanded(child: Divider(color: AppColors.border)),
          CircleAvatar(
            radius: 11,
            backgroundColor: i <= step
                ? AppColors.primary
                : AppColors.surfaceMuted,
            child: Text(
              i < step ? '✓' : '${i + 1}',
              style: TextStyle(
                fontSize: 10,
                color: i <= step ? Colors.white : AppColors.textSecondary,
              ),
            ),
          ),
          const SizedBox(width: 6),
          Text(labels[i], style: Theme.of(context).textTheme.labelSmall),
        ],
      ],
    );
  }
}

class _SourceCard extends StatelessWidget {
  const _SourceCard({
    super.key,
    required this.title,
    required this.subtitle,
    required this.selected,
    required this.onTap,
  });

  final String title;
  final String subtitle;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: AppRadius.mdAll,
      child: Container(
        padding: const EdgeInsets.all(AppSpacing.md),
        decoration: BoxDecoration(
          color: selected ? AppColors.primarySoft : AppColors.surfaceAlt,
          borderRadius: AppRadius.mdAll,
          border: Border.all(
            color: selected ? AppColors.primary : AppColors.border,
          ),
        ),
        child: Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    title,
                    style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  Text(subtitle, style: Theme.of(context).textTheme.bodySmall),
                ],
              ),
            ),
            if (selected)
              const Icon(
                Icons.check_circle,
                color: AppColors.primary,
                size: 18,
              ),
          ],
        ),
      ),
    );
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
      final x =
          (point.longitude - minLng) /
              (maxLng - minLng == 0 ? 1 : maxLng - minLng) *
              (size.width - pad * 2) +
          pad;
      final y =
          (maxLat - point.latitude) /
              (maxLat - minLat == 0 ? 1 : maxLat - minLat) *
              (size.height - pad * 2) +
          pad;
      return Offset(x, y);
    }

    void draw(List<LatLng> points, Color color, bool dashed) {
      if (points.length < 3) return;
      final path = Path()
        ..addPolygon([for (final p in points) project(p)], true);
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
