import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:latlong2/latlong.dart';

/// P4 site management data source. Farm-scoped: every call goes through
/// [ApiClient.farmGet] and rebuilds on farm switch via the controller.
abstract class SiteRepository {
  Future<List<SiteSummary>> loadSites();

  Future<SiteQuota> loadQuota();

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

  Future<SiteDetail> createSite({
    required String name,
    Map<String, dynamic>? boundary,
    List<Map<String, dynamic>> zones,
  });

  Future<void> createBoundary({
    required String siteId,
    required String name,
    required List<Map<String, num>> vertices,
    String? source,
  });

  Future<void> createZone({
    required String siteId,
    required String name,
    required List<Map<String, num>> vertices,
    required String mode,
    String? source,
  });

  Future<void> updateFenceGeometry({
    required String fenceId,
    required String name,
    required List<Map<String, num>> vertices,
    int? expectedVersion,
  });

  Future<void> moveZoneToSite({
    required String fenceId,
    required String siteId,
    int? expectedVersion,
  });

  Future<List<LatLng>> clipZone({
    required List<LatLng> boundary,
    required List<LatLng> zone,
  });

  Future<double> overlapPercent({
    required List<LatLng> boundary,
    required List<LatLng> other,
  });
}
