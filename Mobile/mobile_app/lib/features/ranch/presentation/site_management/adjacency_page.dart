import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_toast.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// S8 预警区域相邻关系。
class AdjacencyPage extends ConsumerStatefulWidget {
  const AdjacencyPage({super.key, required this.siteId});

  final String siteId;

  @override
  ConsumerState<AdjacencyPage> createState() => _AdjacencyPageState();
}

class _AdjacencyPageState extends ConsumerState<AdjacencyPage> {
  late Future<List<SiteSummary>> _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<List<SiteSummary>> _load() =>
      ref.read(siteRepositoryProvider).loadAdjacency(widget.siteId);

  void _reload() {
    setState(() {
      _future = _load();
    });
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final data = ref.watch(siteManagementControllerProvider).value;
    final siteName =
        data?.sites.where((site) => site.id == widget.siteId).firstOrNull?.name ??
            l10n.fenceAdjacencyTitle;

    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        title: Text(l10n.fenceAdjacencyTitle),
        actions: [
          TextButton(
            key: const ValueKey('adjacency-add'),
            onPressed: () => _add(context, data?.sites ?? const []),
            child: const Text('＋'),
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: () async {
          _reload();
          await _future;
        },
        child: ListView(
          key: const ValueKey('adjacency-page'),
          padding: const EdgeInsets.all(AppSpacing.lg),
          children: [
            Text(
              l10n.fenceAdjacencyNote,
              style: Theme.of(context).textTheme.bodySmall,
            ),
            const SizedBox(height: AppSpacing.md),
            FutureBuilder<List<SiteSummary>>(
              future: _future,
              builder: (context, snapshot) {
                if (snapshot.connectionState != ConnectionState.done) {
                  return const Padding(
                    padding: EdgeInsets.symmetric(vertical: AppSpacing.xl),
                    child: Center(child: CircularProgressIndicator()),
                  );
                }
                if (snapshot.hasError) {
                  return Text(
                    userFacingErrorMessage(snapshot.error, l10n),
                    style: const TextStyle(color: AppColors.danger),
                  );
                }
                final adjacent = snapshot.data ?? const [];
                if (adjacent.isEmpty) {
                  return Text(
                    l10n.fenceAdjacencyEmpty,
                    key: const ValueKey('adjacency-empty'),
                    style: Theme.of(context).textTheme.bodySmall,
                  );
                }
                return Column(
                  children: [
                    for (final other in adjacent)
                      Container(
                        key: ValueKey('adjacency-${other.id}'),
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
                              child: Text('$siteName ↔ ${other.name}'),
                            ),
                            TextButton(
                              key: ValueKey('adjacency-remove-${other.id}'),
                              onPressed: () => _remove(context, other),
                              child: Text(l10n.fenceAdjacencyRemove),
                            ),
                          ],
                        ),
                      ),
                  ],
                );
              },
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _add(BuildContext context, List<SiteSummary> sites) async {
    final l10n = AppLocalizations.of(context)!;
    if (sites.length < 2) {
      SiteToast.show(context, l10n.fenceAdjacencyNeedTwo);
      return;
    }
    String? a = sites.first.id;
    String? b = sites.length > 1 ? sites[1].id : null;
    final result = await showModalBottomSheet<(String, String)>(
      context: context,
      isScrollControlled: true,
      builder: (sheetContext) => StatefulBuilder(
        builder: (sheetContext, setSheetState) => Padding(
          padding: EdgeInsets.only(
            left: AppSpacing.lg,
            right: AppSpacing.lg,
            top: AppSpacing.lg,
            bottom: MediaQuery.of(sheetContext).viewInsets.bottom + AppSpacing.lg,
          ),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                l10n.fenceAdjacencyAddTitle,
                style: Theme.of(sheetContext).textTheme.titleMedium,
              ),
              const SizedBox(height: 4),
              Text(
                l10n.fenceAdjacencyModalNote,
                style: Theme.of(sheetContext).textTheme.bodySmall,
              ),
              const SizedBox(height: AppSpacing.md),
              DropdownButtonFormField<String>(
                key: const ValueKey('adjacency-dropdown-a'),
                value: a,
                decoration: InputDecoration(labelText: l10n.fenceAdjacencyA),
                items: _items(sites, l10n),
                onChanged: (value) => setSheetState(() => a = value),
              ),
              const SizedBox(height: AppSpacing.sm),
              DropdownButtonFormField<String>(
                key: const ValueKey('adjacency-dropdown-b'),
                value: b,
                decoration: InputDecoration(labelText: l10n.fenceAdjacencyB),
                items: _items(sites, l10n),
                onChanged: (value) => setSheetState(() => b = value),
              ),
              const SizedBox(height: AppSpacing.md),
              Row(
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  TextButton(
                    onPressed: () => Navigator.of(sheetContext).pop(),
                    child: Text(l10n.commonCancel),
                  ),
                  const SizedBox(width: AppSpacing.sm),
                  FilledButton(
                    key: const ValueKey('adjacency-save'),
                    onPressed: () {
                      if (a == null || b == null) {
                        SiteToast.show(sheetContext, l10n.fenceAdjacencySelectTwo);
                        return;
                      }
                      if (a == b) {
                        SiteToast.show(sheetContext, l10n.fenceAdjacencySelf);
                        return;
                      }
                      Navigator.of(sheetContext).pop((a!, b!));
                    },
                    child: Text(l10n.fenceAdjacencySave),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
    if (result == null || !mounted) return;
    if (result.$1 == widget.siteId) {
      final existing = await _future;
      if (existing.any((site) => site.id == result.$2)) {
        if (mounted) {
          SiteToast.show(context, l10n.fenceAdjacencyDuplicate);
        }
        return;
      }
    }
    try {
      await ref
          .read(siteRepositoryProvider)
          .addAdjacency(result.$1, result.$2);
      if (mounted) {
        SiteToast.show(context, l10n.fenceAdjacencySaved);
        _reload();
      }
    } catch (error) {
      if (mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }

  Future<void> _remove(BuildContext context, SiteSummary other) async {
    final l10n = AppLocalizations.of(context)!;
    try {
      await ref
          .read(siteRepositoryProvider)
          .removeAdjacency(widget.siteId, other.id);
      if (mounted) {
        SiteToast.show(context, l10n.fenceAdjacencyRemoved);
        _reload();
      }
    } catch (error) {
      if (mounted) {
        SiteToast.show(context, userFacingErrorMessage(error, l10n));
      }
    }
  }

  List<DropdownMenuItem<String>> _items(
    List<SiteSummary> sites,
    AppLocalizations l10n,
  ) {
    return [
      for (final site in sites)
        DropdownMenuItem(
          value: site.id,
          child: Text(
            site.name.isEmpty ? l10n.fenceAdjacencyDeleted : site.name,
          ),
        ),
    ];
  }
}
