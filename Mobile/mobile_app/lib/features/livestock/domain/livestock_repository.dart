import 'package:hkt_livestock_agentic/core/models/core_models.dart';

class LivestockSummary {
  const LivestockSummary({
    required this.id,
    required this.livestockCode,
    required this.breed,
    required this.health,
    required this.fenceId,
    this.lat,
    this.lng,
    this.gender,
    this.birthDate,
    this.weight,
    this.deviceCodes = const [],
    this.siteId,
    this.siteName,
  });

  final String id;
  final String livestockCode;
  final Breed breed;
  final LivestockHealth health;
  final String fenceId;
  final double? lat;
  final double? lng;
  final String? gender;
  final DateTime? birthDate;
  final double? weight;
  final List<String> deviceCodes;
  /// Home fence-alert site (issue #131); null = unassigned.
  final int? siteId;
  final String? siteName;
}

class LivestockListData {
  const LivestockListData({
    required this.items,
    required this.total,
    required this.page,
    required this.pageSize,
  });

  final List<LivestockSummary> items;
  final int total;
  final int page;
  final int pageSize;
}

abstract class LivestockRepository {
  Future<LivestockListData> loadAll({
    int page = 1,
    int pageSize = 20,
    String? status,
    String? keyword,
  });

  Future<LivestockDetail> loadDetail(String id);

  Future<LivestockDetail> create(Map<String, dynamic> body);

  Future<LivestockDetail> update(String id, Map<String, dynamic> body);

  Future<void> delete(String id);

  /// Issue #131: batch-assign livestock to a fence-alert site
  /// (PUT /livestock/site, all-or-nothing, max 200).
  Future<void> assignSite(List<int> livestockIds, int siteId);

  /// Issue #131: remove livestock from their current site
  /// (PUT /livestock/site with siteId=null, same batch semantics).
  Future<void> unassignSite(List<int> livestockIds);
}
