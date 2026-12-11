import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';

/// P4 site management data source. Farm-scoped: every call goes through
/// [ApiClient.farmGet] and rebuilds on farm switch via the controller.
abstract class SiteRepository {
  Future<List<SiteSummary>> loadSites();

  Future<SiteDetail> loadSite(String siteId);

  Future<SiteDetail> renameSite(String siteId, String name);

  Future<SiteDetail> updateStatus(String siteId, {required bool active});

  Future<void> deleteSite(String siteId);

  Future<SiteDetail> removeBoundary(String siteId, String fenceId);

  Future<void> changeZoneMode(String siteId, String fenceId, String mode);

  Future<void> deleteZone(String siteId, String fenceId);

  Future<List<SiteSummary>> loadAdjacency(String siteId);

  Future<void> addAdjacency(String siteId, String otherSiteId);

  Future<void> removeAdjacency(String siteId, String otherSiteId);
}
