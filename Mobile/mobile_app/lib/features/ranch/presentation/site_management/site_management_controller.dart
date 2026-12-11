import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/farm_scoped_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/data/site_api_repository.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_repository.dart';

final siteRepositoryProvider = Provider<SiteRepository>((ref) {
  return const SiteApiRepository();
});

final siteManagementControllerProvider =
    AsyncNotifierProvider<SiteManagementController, SiteManagementData>(
  SiteManagementController.new,
);

class SiteManagementData {
  const SiteManagementData({
    required this.sites,
    required this.details,
    this.quota,
  });

  const SiteManagementData.empty()
      : sites = const [],
        details = const {},
        quota = null;

  final List<SiteSummary> sites;
  final Map<String, SiteDetail> details;
  final SiteQuota? quota;

  SiteDetail? detailOf(String siteId) => details[siteId];
}

class SiteManagementController extends FarmScopedAsyncNotifier<SiteManagementData> {
  @override
  Future<SiteManagementData> build() async {
    final farmId = watchActiveFarmId();
    // Rebuild on account/role change: otherwise a worker logging in after an
    // owner in the same browser could momentarily see cached owner data.
    ref.watch(sessionControllerProvider.select((s) => s.accessToken));
    ref.watch(sessionControllerProvider.select((s) => s.role));
    if (farmId == null) return const SiteManagementData.empty();
    return _load();
  }

  Future<void> refresh() async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(_load);
  }

  Future<void> rename(String siteId, String name) async {
    await ref.read(siteRepositoryProvider).renameSite(siteId, name);
    await refresh();
  }

  Future<void> setActive(String siteId, {required bool active}) async {
    await ref.read(siteRepositoryProvider).updateStatus(siteId, active: active);
    await refresh();
  }

  Future<void> delete(String siteId) async {
    await ref.read(siteRepositoryProvider).deleteSite(siteId);
    await refresh();
  }

  Future<void> removeBoundary(String siteId, String fenceId) async {
    await ref.read(siteRepositoryProvider).removeBoundary(siteId, fenceId);
    await refresh();
  }

  Future<void> changeZoneMode(
    String siteId,
    String fenceId,
    String mode,
  ) async {
    await ref
        .read(siteRepositoryProvider)
        .changeZoneMode(siteId, fenceId, mode);
    await refresh();
  }

  Future<void> deleteZone(String siteId, String fenceId) async {
    await ref.read(siteRepositoryProvider).deleteZone(siteId, fenceId);
    await refresh();
  }

  Future<SiteManagementData> _load() async {
    final repository = ref.read(siteRepositoryProvider);
    final results = await Future.wait([
      repository.loadSites(),
      repository.loadQuota(),
    ]);
    final sites = results[0] as List<SiteSummary>;
    final details = await Future.wait(
      sites.map((site) => repository.loadSite(site.id)),
    );
    return SiteManagementData(
      sites: sites,
      details: {for (final detail in details) detail.id: detail},
      quota: results[1] as SiteQuota,
    );
  }
}
