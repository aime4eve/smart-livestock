import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/features/admin/device_alerts/data/device_alert_api_repository.dart';

final deviceAlertRepositoryProvider = Provider<DeviceAlertApiRepository>(
  (_) => const DeviceAlertApiRepository(),
);

/// Tenant dropdown source (plain platform endpoint, not farm-scoped).
final deviceAlertTenantsProvider =
    FutureProvider<List<TenantOption>>((ref) async =>
        ref.read(deviceAlertRepositoryProvider).fetchTenantOptions());

/// Farm dropdown source, keyed by the selected tenant (null = all farms).
final deviceAlertFarmsProvider = FutureProvider.family<List<FarmOption>, int?>(
    (ref, tenantId) =>
        ref.read(deviceAlertRepositoryProvider).fetchFarmOptions(tenantId: tenantId));

/// Platform device-alert listing controller (issue #126). Plain AsyncNotifier
/// on purpose — PLATFORM_ADMIN has no activeFarmId, so the farm-scoped
/// controller base classes (FarmScoped*) must NOT be used here; the page data
/// never refreshes on farm switches because it is not farm-scoped.
class DeviceAlertsController extends AsyncNotifier<DeviceAlertPageData> {
  DeviceAlertsQuery _query = const DeviceAlertsQuery();

  DeviceAlertsQuery get query => _query;

  @override
  Future<DeviceAlertPageData> build() =>
      ref.read(deviceAlertRepositoryProvider).fetchAlerts(_query);

  Future<void> refresh() async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(() => ref
        .read(deviceAlertRepositoryProvider)
        .fetchAlerts(_query));
  }

  /// Replace the whole query (filter chips / tenant / farm / device / page).
  Future<void> applyQuery(DeviceAlertsQuery next) async {
    _query = next;
    state = const AsyncLoading();
    state = await AsyncValue.guard(() => ref
        .read(deviceAlertRepositoryProvider)
        .fetchAlerts(_query));
  }
}

final deviceAlertsControllerProvider =
    AsyncNotifierProvider<DeviceAlertsController, DeviceAlertPageData>(
  DeviceAlertsController.new,
);
