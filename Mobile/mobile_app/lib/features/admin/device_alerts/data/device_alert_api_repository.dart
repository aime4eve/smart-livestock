import 'package:flutter/foundation.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';

/// Status bucket of the platform device-alert list (issue #126). Maps 1:1
/// onto the backend `status` query param of GET /admin/device-alerts.
enum DeviceAlertStatusFilter { active, needsOnSite, archived, all }

extension DeviceAlertStatusFilterX on DeviceAlertStatusFilter {
  String get apiValue => switch (this) {
        DeviceAlertStatusFilter.active => 'active',
        DeviceAlertStatusFilter.needsOnSite => 'needs_on_site',
        DeviceAlertStatusFilter.archived => 'archived',
        DeviceAlertStatusFilter.all => 'all',
      };
}

/// One row of the platform device-alert listing. `devEui` is rendered by the
/// UI as its LAST 6 chars only (现场按标签核对口径), never the full EUI.
@immutable
class DeviceAlertRow {
  const DeviceAlertRow({
    required this.alertId,
    required this.type,
    required this.severity,
    required this.status,
    required this.createdAt,
    this.deviceId,
    this.deviceName,
    this.devEui,
    this.lastOnlineAt,
    this.deletedAt,
    this.resolvedType,
    this.resolvedAt,
    this.farmId,
    this.livestockId,
  });

  final int alertId;
  final int? deviceId;
  final String? deviceName;
  final String? devEui;
  final String? lastOnlineAt;
  final String? deletedAt;
  final String type;
  final String severity;
  final String status;
  final String? resolvedType;
  final String? resolvedAt;
  final String? createdAt;
  final int? farmId;
  final int? livestockId;

  /// Last 6 chars of the EUI (empty when the device row is unknown).
  String get devEuiSuffix =>
      (devEui == null || devEui!.length < 6) ? '' : devEui!.substring(devEui!.length - 6);

  static DeviceAlertRow fromJson(Map<String, dynamic> json) => DeviceAlertRow(
        alertId: (json['alertId'] as num?)?.toInt() ?? 0,
        deviceId: (json['deviceId'] as num?)?.toInt(),
        deviceName: json['deviceName'] as String?,
        devEui: json['devEui'] as String?,
        lastOnlineAt: json['lastOnlineAt'] as String?,
        deletedAt: json['deletedAt'] as String?,
        type: json['type'] as String? ?? '',
        severity: json['severity'] as String? ?? 'INFO',
        status: json['status'] as String? ?? '',
        resolvedType: json['resolvedType'] as String?,
        resolvedAt: json['resolvedAt'] as String?,
        createdAt: json['createdAt'] as String?,
        farmId: (json['farmId'] as num?)?.toInt(),
        livestockId: (json['livestockId'] as num?)?.toInt(),
      );
}

/// Paged listing payload (backend admin shape: items/page/pageSize/total).
@immutable
class DeviceAlertPageData {
  const DeviceAlertPageData({
    required this.items,
    required this.total,
    required this.page,
    required this.pageSize,
  });

  final List<DeviceAlertRow> items;
  final int total;
  final int page;
  final int pageSize;

  int get totalPages => pageSize <= 0 ? 1 : (total / pageSize).ceil().clamp(1, 1 << 31);

  static DeviceAlertPageData fromJson(Map<String, dynamic> json) {
    final itemsRaw = json['items'];
    final items = itemsRaw is List
        ? itemsRaw
            .whereType<Map<String, dynamic>>()
            .map(DeviceAlertRow.fromJson)
            .toList()
        : <DeviceAlertRow>[];
    return DeviceAlertPageData(
      items: items,
      total: (json['total'] as num?)?.toInt() ?? items.length,
      page: (json['page'] as num?)?.toInt() ?? 1,
      pageSize: (json['pageSize'] as num?)?.toInt() ?? 20,
    );
  }
}

/// Query of one listing request (mirrors the backend filters).
@immutable
class DeviceAlertsQuery {
  const DeviceAlertsQuery({
    this.status = DeviceAlertStatusFilter.active,
    this.deviceId,
    this.tenantId,
    this.farmId,
    this.page = 1,
    this.pageSize = 20,
  });

  final DeviceAlertStatusFilter status;
  final int? deviceId;
  final int? tenantId;
  final int? farmId;
  final int page;
  final int pageSize;

  DeviceAlertsQuery copyWith({
    DeviceAlertStatusFilter? status,
    Object? deviceId = _sentinel,
    Object? tenantId = _sentinel,
    Object? farmId = _sentinel,
    int? page,
  }) =>
      DeviceAlertsQuery(
        status: status ?? this.status,
        deviceId: deviceId == _sentinel ? this.deviceId : deviceId as int?,
        tenantId: tenantId == _sentinel ? this.tenantId : tenantId as int?,
        farmId: farmId == _sentinel ? this.farmId : farmId as int?,
        page: page ?? this.page,
        pageSize: pageSize,
      );

  static const _sentinel = Object();
}

/// Tenant entry of the admin tenant dropdown (GET /admin/tenants).
@immutable
class TenantOption {
  const TenantOption({required this.id, required this.name});

  final int id;
  final String name;
}

/// Farm entry of the admin farm dropdown (GET /admin/farms).
@immutable
class FarmOption {
  const FarmOption({required this.id, required this.name, required this.tenantId});

  final int id;
  final String name;
  final int tenantId;
}

/// Platform-level (non farm-scoped) repository for the device-alert admin
/// API (issue #126). Uses plain ApiClient.get — PLATFORM_ADMIN has no
/// activeFarmId dependency, farm-scoped helpers do not apply.
class DeviceAlertApiRepository {
  const DeviceAlertApiRepository();

  static const _base = '/admin/device-alerts';

  Future<DeviceAlertPageData> fetchAlerts(DeviceAlertsQuery query) async {
    final params = <String>[
      'status=${query.status.apiValue}',
      'page=${query.page}',
      'pageSize=${query.pageSize}',
      if (query.deviceId != null) 'deviceId=${query.deviceId}',
      if (query.tenantId != null) 'tenantId=${query.tenantId}',
      if (query.farmId != null) 'farmId=${query.farmId}',
    ];
    final data = await ApiClient.instance.get('$_base?${params.join('&')}');
    return DeviceAlertPageData.fromJson(data);
  }

  /// Full alert history of one device across its lifetime (archived rows
  /// included) — the per-device drill-down dialog data source.
  Future<DeviceAlertPageData> fetchDeviceHistory(int deviceId,
          {int page = 1, int pageSize = 20}) =>
      fetchAlerts(DeviceAlertsQuery(
        status: DeviceAlertStatusFilter.all,
        deviceId: deviceId,
        page: page,
        pageSize: pageSize,
      ));

  Future<List<TenantOption>> fetchTenantOptions() async {
    final data =
        await ApiClient.instance.get('/admin/tenants?page=1&pageSize=100');
    final itemsRaw = data['items'] ?? data['value'];
    if (itemsRaw is! List) return const [];
    return itemsRaw.whereType<Map<String, dynamic>>().map((t) {
      final id = int.tryParse('${t['id']}') ?? 0;
      return TenantOption(id: id, name: t['name'] as String? ?? '#$id');
    }).toList();
  }

  Future<List<FarmOption>> fetchFarmOptions({int? tenantId}) async {
    final qs = tenantId != null ? '?tenantId=$tenantId&page=1&pageSize=100' : '?page=1&pageSize=100';
    final data = await ApiClient.instance.get('/admin/farms$qs');
    final itemsRaw = data['items'] ?? data['value'];
    if (itemsRaw is! List) return const [];
    return itemsRaw.whereType<Map<String, dynamic>>().map((f) {
      final id = int.tryParse('${f['id']}') ?? 0;
      return FarmOption(
        id: id,
        name: f['name'] as String? ?? '#$id',
        tenantId: int.tryParse('${f['tenantId']}') ?? 0,
      );
    }).toList();
  }
}
