import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_repository.dart';
import 'package:latlong2/latlong.dart';

class SiteApiRepository implements SiteRepository {
  const SiteApiRepository();

  @override
  Future<List<SiteSummary>> loadSites() async {
    final data = await ApiClient.instance.farmGet('/sites');
    final rows = data['value'] ?? data['items'];
    if (rows is! List) return const [];
    return rows
        .whereType<Map<String, dynamic>>()
        .map(SiteSummary.fromJson)
        .toList();
  }

  @override
  Future<SiteQuota> loadQuota() async {
    final data = await ApiClient.instance.farmGet('/sites/quota');
    return SiteQuota.fromJson(data);
  }

  @override
  Future<SiteDetail> loadSite(String siteId) async {
    final data = await ApiClient.instance.farmGet('/sites/$siteId');
    return SiteDetail.fromJson(data);
  }

  @override
  Future<SiteDetail> renameSite(String siteId, String name) async {
    final data = await ApiClient.instance
        .farmPut('/sites/$siteId', body: {'name': name});
    return SiteDetail.fromJson(data);
  }

  @override
  Future<SiteDetail> updateStatus(String siteId, {required bool active}) async {
    final data = await ApiClient.instance.farmPut(
      '/sites/$siteId/status',
      body: {'status': active ? 'ACTIVE' : 'DISABLED'},
    );
    return SiteDetail.fromJson(data);
  }

  @override
  Future<void> deleteSite(String siteId) async {
    await ApiClient.instance.farmDeleteJson('/sites/$siteId');
  }

  @override
  Future<SiteDetail> removeBoundary(String siteId, String fenceId) async {
    final data =
        await ApiClient.instance.farmPost('/fences/$fenceId/remove-boundary');
    return SiteDetail.fromJson(data);
  }

  @override
  Future<void> changeZoneMode(String siteId, String fenceId, String mode) async {
    await ApiClient.instance.farmPut(
      '/fences/$fenceId/participation',
      body: {'mode': mode},
    );
  }

  @override
  Future<void> deleteZone(String siteId, String fenceId) async {
    await ApiClient.instance.farmDeleteJson('/fences/$fenceId');
  }

  @override
  Future<List<SiteSummary>> loadAdjacency(String siteId) async {
    final data = await ApiClient.instance.farmGet('/sites/$siteId/adjacency');
    final rows = data['value'] ?? data['items'];
    if (rows is! List) return const [];
    return rows
        .whereType<Map<String, dynamic>>()
        .map(SiteSummary.fromJson)
        .toList();
  }

  @override
  Future<void> addAdjacency(String siteId, String otherSiteId) async {
    await ApiClient.instance.farmPost(
      '/sites/$siteId/adjacency',
      body: {'otherSiteId': int.tryParse(otherSiteId) ?? otherSiteId},
    );
  }

  @override
  Future<void> removeAdjacency(String siteId, String otherSiteId) async {
    await ApiClient.instance
        .farmDeleteJson('/sites/$siteId/adjacency/$otherSiteId');
  }

  @override
  Future<SiteDetail> createSite({
    required String name,
    Map<String, dynamic>? boundary,
    List<Map<String, dynamic>> zones = const [],
  }) async {
    final data = await ApiClient.instance.farmPost('/sites', body: {
      'name': name,
      if (boundary != null) 'boundary': boundary,
      if (zones.isNotEmpty) 'zones': zones,
    });
    return SiteDetail.fromJson(data);
  }

  @override
  Future<void> createBoundary({
    required String siteId,
    required String name,
    required List<Map<String, num>> vertices,
    String? source,
  }) async {
    await ApiClient.instance.farmPost('/fences', body: {
      'name': name,
      'siteId': int.tryParse(siteId) ?? siteId,
      'fenceType': 'boundary',
      'shape': 'polygon',
      'vertices': vertices,
      if (source != null) 'generationMetadata': {'source': source},
    });
  }

  @override
  Future<void> createZone({
    required String siteId,
    required String name,
    required List<Map<String, num>> vertices,
    required String mode,
    String? source,
  }) async {
    final data = await ApiClient.instance.farmPost('/fences', body: {
      'name': name,
      'siteId': int.tryParse(siteId) ?? siteId,
      'fenceType': 'sub',
      'shape': 'polygon',
      'vertices': vertices,
      'alertOnExit': mode == 'ALERTS',
      if (source != null) 'generationMetadata': {'source': source},
    });
    final fenceId = data['id'];
    if (mode == 'OFF' && fenceId != null) {
      await changeZoneMode(siteId, fenceId.toString(), 'OFF');
    }
  }

  @override
  Future<void> updateFenceGeometry({
    required String fenceId,
    required String name,
    required List<Map<String, num>> vertices,
    int? expectedVersion,
  }) async {
    await ApiClient.instance.farmPut('/fences/$fenceId', body: {
      'name': name,
      'vertices': vertices,
      'shape': 'polygon',
      if (expectedVersion != null) 'expectedVersion': expectedVersion,
    });
  }

  @override
  Future<List<LatLng>> clipZone({
    required List<LatLng> boundary,
    required List<LatLng> zone,
  }) async {
    final data = await ApiClient.instance.farmPost('/sites/clip-zone', body: {
      'boundaryVertices': _vertexPayload(boundary),
      'zoneVertices': _vertexPayload(zone),
    });
    final rows = data['vertices'];
    if (rows is! List) return const [];
    return [
      for (final row in rows.whereType<Map<String, dynamic>>())
        LatLng(
          (row['lat'] as num).toDouble(),
          (row['lng'] as num).toDouble(),
        ),
    ];
  }

  @override
  Future<double> overlapPercent({
    required List<LatLng> boundary,
    required List<LatLng> other,
  }) async {
    final data = await ApiClient.instance.farmPost('/sites/overlap', body: {
      'boundaryVertices': _vertexPayload(boundary),
      'otherBoundaryVertices': _vertexPayload(other),
    });
    return (data['percent'] as num?)?.toDouble() ?? 0;
  }

  List<Map<String, num>> _vertexPayload(List<LatLng> points) => [
        for (final point in points)
          {'lat': point.latitude, 'lng': point.longitude},
      ];

  @override
  Future<void> moveZoneToSite({
    required String fenceId,
    required String siteId,
    int? expectedVersion,
  }) async {
    await ApiClient.instance.farmPut('/fences/$fenceId/site', body: {
      'siteId': int.tryParse(siteId) ?? siteId,
      if (expectedVersion != null) 'expectedVersion': expectedVersion,
    });
  }
}
