import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/farm_scoped_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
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
    final role = ref.watch(sessionControllerProvider.select((s) => s.role));
    if (farmId == null) return const SiteManagementData.empty();
    // Workers read site monitoring too (#124): the backend allows WORKER on
    // the GET endpoints, and the fence tab shows the site cards / zone rows
    // read-only. Write actions stay owner/b2b — the read-only S1 surface
    // never calls them, and the backend still 403s worker writes.
    final canRead = role == UserRole.owner ||
        role == UserRole.b2bAdmin ||
        role == UserRole.worker;
    if (!canRead) return const SiteManagementData.empty();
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
    final sites = await repository.loadSites();
    // One malformed detail must not blank the whole S1 list.
    final details = await Future.wait(
      sites.map((site) async {
        try {
          return await repository.loadSite(site.id);
        } catch (_) {
          return null;
        }
      }),
    );
    SiteQuota quota;
    try {
      quota = await repository.loadQuota();
    } catch (_) {
      quota = const SiteQuota(used: 0);
    }
    return SiteManagementData(
      sites: sites,
      details: {
        for (final detail in details)
          if (detail != null) detail.id: detail,
      },
      quota: quota,
    );
  }
}
