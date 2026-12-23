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
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/zone_form_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart' hide Path;

/// S3 新建预警区域三步向导。
class SiteWizardPage extends ConsumerStatefulWidget {
  const SiteWizardPage({super.key});

  @override
  ConsumerState<SiteWizardPage> createState() => _SiteWizardPageState();
}

class _SiteWizardPageState extends ConsumerState<SiteWizardPage> {
  final _nameController = TextEditingController();
  final _draft = SiteDraft();
  int _step = 0;
  bool _saving = false;
  String? _saveError;
  ({String site, double percent})? _overlap;
  int _overlapRequest = 0;

  @override
  void dispose() {
    _nameController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        title: Text(l10n.fenceWizardTitle),
        leading: IconButton(
          icon: const Icon(Icons.close),
          onPressed: () => _cancel(context),
        ),
        actions: [
          TextButton(
            onPressed: () => _cancel(context),
            child: Text(l10n.commonCancel),
          ),
        ],
      ),
      body: ListView(
        key: const ValueKey('site-wizard-page'),
        padding: const EdgeInsets.all(AppSpacing.lg),
        children: [
          _Stepper(step: _step),
          if (_saveError != null) ...[
            const SizedBox(height: AppSpacing.sm),
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(AppSpacing.md),
              decoration: BoxDecoration(
                color: AppColors.dangerSoft,
                borderRadius: AppRadius.mdAll,
              ),
              child: Text(
                _saveError!,
                key: const ValueKey('site-wizard-save-error'),
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                      color: AppColors.dangerStrong,
                    ),
              ),
            ),
          ],
          const SizedBox(height: AppSpacing.md),
          if (_step == 0) _basicStep(l10n),
          if (_step == 1) _boundaryStep(l10n),
          if (_step == 2) _zonesStep(l10n),
        ],
      ),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.lg),
          child: Row(
            children: [
              if (_step > 0)
                Expanded(
                  child: OutlinedButton(
                    key: const ValueKey('site-wizard-previous'),
                    onPressed: _saving
                        ? null
                        : () => setState(() => _step -= 1),
                    child: Text(l10n.commonPrevious),
                  ),
                ),
              if (_step > 0) const SizedBox(width: AppSpacing.sm),
              Expanded(
                child: FilledButton(
                  key: ValueKey(
                    _step == 2 ? 'site-wizard-finish' : 'site-wizard-next',
                  ),
                  // TODO #36: a self-intersecting boundary must not reach
                  // step 3 — the backend would reject the save with
                  // error.fence.invalidGeometry (QA 2026-12-22).
                  onPressed: _saving || _boundaryInvalid
                      ? null
                      : () => _next(context),
                  child: Text(
                    _step == 2 ? l10n.fenceWizardFinish : l10n.commonNext,
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _basicStep(AppLocalizations l10n) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(l10n.fenceWizardBasicNote,
            style: Theme.of(context).textTheme.bodySmall),
        const SizedBox(height: AppSpacing.md),
        TextField(
          key: const ValueKey('site-wizard-name'),
          controller: _nameController,
          decoration: InputDecoration(
            labelText: l10n.fenceSiteName,
            hintText: l10n.fenceSiteNameHint,
          ),
          onChanged: (value) => _draft.name = value,
        ),
        const SizedBox(height: AppSpacing.md),
        TextField(
          key: const ValueKey('site-wizard-notes'),
          decoration: InputDecoration(
            labelText: l10n.fenceSiteNotes,
            hintText: l10n.fenceSiteNotesHint,
          ),
        ),
      ],
    );
  }

  Widget _boundaryStep(AppLocalizations l10n) {
    final sources = [
      ('DEVICE_TRACK', l10n.fenceSourceDevice),
      ('PHONE_TRACK', l10n.fenceSourcePhone),
      ('MANUAL', l10n.fenceSourceManual),
      ('GPX', l10n.fenceSourceGpx),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(l10n.fenceWizardSourceNote,
            style: Theme.of(context).textTheme.labelMedium),
        const SizedBox(height: AppSpacing.sm),
        Wrap(
          spacing: AppSpacing.sm,
          runSpacing: AppSpacing.sm,
          children: [
            for (final source in sources)
              ChoiceChip(
                key: ValueKey('site-wizard-source-${source.$1}'),
                label: Text(source.$2),
                selected: _draft.boundarySource == source.$1,
                onSelected: (_) => _chooseBoundarySource(source.$1),
              ),
          ],
        ),
        const SizedBox(height: AppSpacing.md),
        if (_draft.boundary == null)
          _HintCard(
            text: l10n.fenceWizardBoundaryMissing,
            warning: true,
          )
        else ...[
          Text(
            l10n.fenceWizardBoundaryNote,
            style: Theme.of(context).textTheme.labelMedium,
          ),
          const SizedBox(height: AppSpacing.xs),
          PolygonMapEditor(
            points: _draft.boundary!,
            height: 220,
            allowMapTap: _draft.boundarySource == 'MANUAL',
            onChanged: _updateBoundary,
          ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.fenceWizardBoundaryGenerated('${_draft.boundary!.length}'),
            style: Theme.of(context).textTheme.bodySmall,
          ),
          // TODO #36: live self-intersection guard — the concave envelope
          // (phone/device track tightening) and manual vertex drags can both
          // produce a crossed ring; block progression until it is fixed.
          if (_boundaryInvalid) ...[
            const SizedBox(height: AppSpacing.sm),
            _HintCard(
              key: const ValueKey('site-wizard-geometry-invalid'),
              text: l10n.fenceWizardGeometryInvalid,
              warning: true,
            ),
          ],
          _OverlapWarning(overlap: _overlap),
        ],
        const SizedBox(height: AppSpacing.sm),
        Align(
          alignment: Alignment.centerLeft,
          child: TextButton(
            key: const ValueKey('site-wizard-skip-boundary'),
            onPressed: () => setState(() {
              _draft.boundary = null;
              _draft.boundarySource = null;
              _step = 2;
            }),
            child: Text(l10n.fenceWizardSkip),
          ),
        ),
      ],
    );
  }

  Future<void> _chooseBoundarySource(String source) async {
    if (source == 'MANUAL') {
      setState(() {
        _draft.boundarySource = source;
        _draft.boundary = samplePolygonForSource(source);
      });
      return;
    }
    final picked = await pickNonManualGeometry(context, source);
    if (picked == null || !mounted) return;
    setState(() {
      _draft.boundarySource = picked.source;
      _draft.boundary = capVertices(picked.points);
      _overlap = null;
    });
    _refreshOverlap();
    if (picked.source == 'GPX' && mounted) {
      SiteToast.show(
        context,
        AppLocalizations.of(context)!.fenceBoundaryGpxImported,
      );
    }
  }

  Widget _zonesStep(AppLocalizations l10n) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(l10n.fenceWizardZonesNote,
            style: Theme.of(context).textTheme.bodySmall),
        const SizedBox(height: AppSpacing.md),
        if (_draft.boundary == null)
          _HintCard(text: l10n.fenceWizardNoBoundaryWarning, warning: true),
        if (_draft.zones.isEmpty)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: AppSpacing.md),
            child: Text(
              l10n.fenceWizardZoneEmpty,
              style: Theme.of(context).textTheme.bodySmall,
            ),
          )
        else
          for (final zone in _draft.zones)
            Container(
              key: ValueKey('site-wizard-zone-${zone.name}'),
              margin: const EdgeInsets.only(bottom: AppSpacing.sm),
              padding: const EdgeInsets.all(AppSpacing.md),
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
                        Text(zone.name),
                        Text(
                          '${SiteGeo.areaHectares(zone.points).toStringAsFixed(1)} ha · ${_modeHint(l10n, zone.mode)}',
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
                  IconButton(
                    key: ValueKey('site-wizard-zone-edit-${zone.name}'),
                    icon: const Icon(Icons.edit_outlined, size: 18),
                    onPressed: () => _editZone(zone),
                  ),
                  IconButton(
                    key: ValueKey('site-wizard-zone-delete-${zone.name}'),
                    icon: const Icon(Icons.delete_outline, size: 18),
                    onPressed: () {
                      setState(() => _draft.zones.remove(zone));
                      SiteToast.show(
                        context,
                        AppLocalizations.of(context)!.fenceZoneStagedDeleted,
                      );
                    },
                  ),
                ],
              ),
            ),
        const SizedBox(height: AppSpacing.sm),
        SizedBox(
          width: double.infinity,
          child: FilledButton.tonal(
            key: const ValueKey('site-wizard-add-zone'),
            onPressed: _addZone,
            child: Text(l10n.fenceWizardAddZone),
          ),
        ),
      ],
    );
  }

  String _modeHint(AppLocalizations l10n, String mode) => switch (mode) {
        'ALERTS' => l10n.fenceZoneModeHintAlert,
        'STATUS_ONLY' => l10n.fenceZoneModeHintStatus,
        _ => l10n.fenceZoneModeHintOff,
      };

  Future<void> _editZone(ZoneDraft zone) async {
    final edited = await Navigator.of(context).push<ZoneDraft>(
      MaterialPageRoute(
        builder: (_) => ZoneFormPage(
          siteName: _draft.name,
          initialPoints: zone.points,
          boundary: _draft.boundary,
          draft: zone,
        ),
      ),
    );
    if (edited == null || !mounted) return;
    setState(() {
      final index = _draft.zones.indexOf(zone);
      if (index >= 0) _draft.zones[index] = edited;
    });
    if (mounted) {
      SiteToast.show(context, AppLocalizations.of(context)!.fenceZoneSaved);
    }
  }

  void _updateBoundary(List<LatLng> points) {
    setState(() {
      _draft.boundary = points;
      _overlap = null;
    });
    _refreshOverlap();
  }

  /// TODO #36: boundary fails the simple-ring + positive-area gate. Null
  /// boundary (skipped step) is a valid state and never counts as invalid.
  bool get _boundaryInvalid =>
      _draft.boundary != null && !SiteGeo.isValidBoundary(_draft.boundary!);

  Future<void> _refreshOverlap() async {
    final boundary = _draft.boundary;
    if (boundary == null || boundary.length < 3) return;
    final request = ++_overlapRequest;
    final data = ref.read(siteManagementControllerProvider).value;
    if (data == null) return;
    ({String site, double percent})? best;
    for (final site in data.sites) {
      final other = data.detailOf(site.id)?.boundary;
      if (other == null || other.points.length < 3) continue;
      final percent = await ref.read(siteRepositoryProvider).overlapPercent(
            boundary: boundary,
            other: other.points,
          );
      if (!mounted || request != _overlapRequest) return;
      if (best == null || percent > best.percent) {
        best = (site: site.name, percent: percent);
      }
    }
    if (!mounted || request != _overlapRequest) return;
    setState(() {
      _overlap = best != null && best.percent >= 0.5 ? best : null;
    });
  }

  Future<void> _addZone() async {
    final boundary = _draft.boundary;
    final points = boundary == null
        ? samplePolygonForSource('MANUAL')
        : insideSeedPolygon(boundary);
    final zone = await Navigator.of(context).push<ZoneDraft>(
      MaterialPageRoute(
        builder: (_) => ZoneFormPage(
          siteName: _draft.name,
          initialPoints: points,
          boundary: boundary,
        ),
      ),
    );
    if (zone != null) {
      setState(() => _draft.zones.add(zone));
      if (mounted) {
        SiteToast.show(
          context,
          AppLocalizations.of(context)!.fenceZoneStaged,
        );
      }
    }
  }

  Future<void> _next(BuildContext context) async {
    final l10n = AppLocalizations.of(context)!;
    if (_step == 0) {
      if (_nameController.text.trim().isEmpty) {
        SiteToast.show(context, l10n.fenceWizardNameRequired);
        return;
      }
      _draft.name = _nameController.text.trim();
      setState(() => _step = 1);
      return;
    }
    if (_step == 1) {
      // Defense in depth next to the disabled button (TODO #36): a crossed
      // boundary must never advance to the zones step.
      if (_boundaryInvalid) return;
      setState(() => _step = 2);
      return;
    }
    await _finish(context);
  }

  Future<void> _finish(BuildContext context) async {
    final l10n = AppLocalizations.of(context)!;
    setState(() {
      _saving = true;
      _saveError = null;
    });
    try {
      final detail = await ref.read(siteRepositoryProvider).createSite(
            name: _draft.name,
            boundary: _draft.boundary == null
                ? null
                : {
                    'vertices': verticesToMaps(_draft.boundary!),
                    if (_draft.boundarySource != null)
                      'source': _draft.boundarySource,
                  },
            zones: [
              for (final zone in _draft.zones)
                {
                  'name': zone.name,
                  'vertices': verticesToMaps(zone.points),
                  'mode': zone.mode,
                  if (zone.source != null) 'source': zone.source,
                },
            ],
          );
      await ref.read(siteManagementControllerProvider.notifier).refresh();
      if (mounted) Navigator.of(context).pop(detail.id);
    } catch (error) {
      final message = userFacingErrorMessage(error, l10n);
      if (mounted) {
        setState(() => _saveError = message);
        SiteToast.show(context, message);
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _cancel(BuildContext context) async {
    final l10n = AppLocalizations.of(context)!;
    final hasContent = _draft.name.isNotEmpty ||
        _draft.boundary != null ||
        _draft.zones.isNotEmpty;
    if (!hasContent) {
      Navigator.of(context).pop();
      return;
    }
    final discard = await showModalBottomSheet<bool>(
      context: context,
      builder: (sheetContext) => Padding(
        padding: const EdgeInsets.all(AppSpacing.lg),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              l10n.fenceWizardDiscardTitle,
              style: Theme.of(sheetContext).textTheme.titleMedium,
            ),
            const SizedBox(height: AppSpacing.sm),
            Text(l10n.fenceWizardDiscardBody),
            const SizedBox(height: AppSpacing.md),
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                TextButton(
                  onPressed: () => Navigator.of(sheetContext).pop(false),
                  child: Text(l10n.commonCancel),
                ),
                const SizedBox(width: AppSpacing.sm),
                FilledButton(
                  style: FilledButton.styleFrom(backgroundColor: AppColors.danger),
                  onPressed: () => Navigator.of(sheetContext).pop(true),
                  child: Text(l10n.fenceWizardDiscardConfirm),
                ),
              ],
            ),
          ],
        ),
      ),
    );
    if (discard == true && context.mounted) Navigator.of(context).pop();
  }
}

class _OverlapWarning extends StatelessWidget {
  const _OverlapWarning({required this.overlap});

  final ({String site, double percent})? overlap;

  @override
  Widget build(BuildContext context) {
    final value = overlap;
    if (value == null) return const SizedBox.shrink();
    final l10n = AppLocalizations.of(context)!;
    return Padding(
      padding: const EdgeInsets.only(top: AppSpacing.sm),
      child: _HintCard(
        text: l10n.fenceWizardOverlap(
          value.site,
          value.percent.toStringAsFixed(0),
        ),
        warning: true,
      ),
    );
  }
}

class _Stepper extends StatelessWidget {
  const _Stepper({required this.step});

  final int step;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final labels = [
      l10n.fenceWizardStepBasic,
      l10n.fenceWizardStepBoundary,
      l10n.fenceWizardStepZones,
    ];
    return Row(
      children: [
        for (var i = 0; i < labels.length; i++) ...[
          if (i > 0)
            const Expanded(
              child: Divider(color: AppColors.border, thickness: 1),
            ),
          Column(
            children: [
              CircleAvatar(
                radius: 11,
                backgroundColor:
                    i <= step ? AppColors.primary : AppColors.surfaceMuted,
                child: Text(
                  i < step ? '✓' : '${i + 1}',
                  style: TextStyle(
                    fontSize: 10,
                    color: i <= step ? Colors.white : AppColors.textSecondary,
                  ),
                ),
              ),
              const SizedBox(height: 3),
              Text(labels[i], style: Theme.of(context).textTheme.labelSmall),
            ],
          ),
        ],
      ],
    );
  }
}

class _HintCard extends StatelessWidget {
  const _HintCard({super.key, required this.text, this.warning = false});

  final String text;
  final bool warning;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: warning ? AppColors.warningSoft : AppColors.primarySoft,
        borderRadius: AppRadius.mdAll,
      ),
      child: Text(text, style: Theme.of(context).textTheme.bodySmall),
    );
  }
}

class _PolygonPreview extends StatelessWidget {
  const _PolygonPreview({required this.points});

  final List<LatLng> points;

  @override
  Widget build(BuildContext context) {
    return Container(
      height: 150,
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
      ),
      child: CustomPaint(
        painter: _PolygonPainter(points),
        child: const SizedBox.expand(),
      ),
    );
  }
}

class _PolygonPainter extends CustomPainter {
  _PolygonPainter(this.points);

  final List<LatLng> points;

  @override
  void paint(Canvas canvas, Size size) {
    if (points.length < 3) return;
    final lats = points.map((point) => point.latitude);
    final lngs = points.map((point) => point.longitude);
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

    final path = Path()..addPolygon([for (final p in points) project(p)], true);
    canvas.drawPath(
      path,
      Paint()
        ..color = AppColors.primary.withValues(alpha: 0.12)
        ..style = PaintingStyle.fill,
    );
    canvas.drawPath(
      path,
      Paint()
        ..color = AppColors.primary
        ..strokeWidth = 1.6
        ..style = PaintingStyle.stroke,
    );
  }

  @override
  bool shouldRepaint(covariant _PolygonPainter oldDelegate) =>
      oldDelegate.points != points;
}
