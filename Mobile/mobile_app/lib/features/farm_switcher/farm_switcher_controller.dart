import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:latlong2/latlong.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';

class FarmInfo {
  const FarmInfo({
    required this.id,
    required this.name,
    this.latitude,
    this.longitude,
    this.timezone,
    this.utcOffsetMinutes,
  });
  final String id;
  final String name;

  /// WGS-84 登记坐标，来自 GET /farms 的 FarmDto；历史数据可能为空
  final double? latitude;
  final double? longitude;

  /// IANA timezone + resolved offset from the farm → tenant → platform
  /// chain (ruling 2026-10-12); null = not configured → device fallback.
  final String? timezone;
  final int? utcOffsetMinutes;
}

class FarmSwitcherState {
  const FarmSwitcherState({
    required this.farms,
    this.activeFarmId,
    this.isLoading = false,
    this.error,
    this.loadFailed = false,
    this.loadedEmpty = false,
  });
  const FarmSwitcherState.empty()
      : farms = const [],
        activeFarmId = null,
        isLoading = false,
        error = null,
        loadFailed = false,
        loadedEmpty = false;

  /// #108 终态哨兵：本次登录已确认没有关联牧场。区别于 initial empty
  ///（尚未加载），MainShell 看到 loadedEmpty 后不再重触发 loadFarms，
  /// 避免空牧场账号每次 build 重打 /farms 的请求风暴。
  const FarmSwitcherState.loadedEmpty()
      : farms = const [],
        activeFarmId = null,
        isLoading = false,
        error = null,
        loadFailed = false,
        loadedEmpty = true;

  final List<FarmInfo> farms;
  final String? activeFarmId;
  final bool isLoading;
  final String? error;

  /// 终态标记：本次加载已失败，MainShell 不得再自动触发
  ///（否则 build→loadFarms→失败→重建 形成每秒 ~30 次的请求风暴）。
  final bool loadFailed;

  /// #108：farms 已确认为空（服务器返回空列表）的终态标记。
  final bool loadedEmpty;

  bool get hasMultipleFarms => farms.length > 1;
  bool get hasFarms => farms.isNotEmpty;
  String get activeFarmName {
    if (activeFarmId == null) return '';
    for (final farm in farms) {
      if (farm.id == activeFarmId) return farm.name;
    }
    return farms.isNotEmpty ? farms.first.name : '';
  }

  FarmInfo? get activeFarm {
    if (activeFarmId == null) return farms.isNotEmpty ? farms.first : null;
    for (final farm in farms) {
      if (farm.id == activeFarmId) return farm;
    }
    return farms.isNotEmpty ? farms.first : null;
  }

  /// 当前牧场登记坐标（WGS-84）；未登记或无牧场时为 null
  LatLng? get activeFarmCenter {
    final farm = activeFarm;
    final lat = farm?.latitude;
    final lng = farm?.longitude;
    if (lat == null || lng == null) return null;
    return LatLng(lat, lng);
  }
}

class FarmSwitcherController extends Notifier<FarmSwitcherState> {
  @override
  FarmSwitcherState build() {
    // 登录/退出边界变化时重建：logout 后回到 empty，避免 hasFarms=true 残留
    // 导致下次登录 MainShell 跳过 loadFarms、activeFarmId 不恢复，进而让
    // farm-scoped 页面（/fence 等）的 farmGet 抛 StateError 后永久卡 loading/error。
    // select(isLoggedIn) 只在登录边界触发，切农场（updateActiveFarm）不会重建。
    ref.watch(sessionControllerProvider.select((s) => s.isLoggedIn));
    return const FarmSwitcherState.empty();
  }

  Future<void> loadFarms() async {
    if (state.isLoading) return;
    state = const FarmSwitcherState(farms: [], isLoading: true);
    try {
      final data = await fetchFarms();
      final items = data['items'] as List<dynamic>? ?? [];
      final farms = items.whereType<Map<String, dynamic>>().map((json) {
        final rawId = json['id'];
        return FarmInfo(
          id: rawId is int ? rawId.toString() : (rawId as String? ?? ''),
          name: json['name'] as String? ?? '',
          latitude: (json['latitude'] as num?)?.toDouble(),
          longitude: (json['longitude'] as num?)?.toDouble(),
          timezone: json['timezone'] as String?,
          utcOffsetMinutes: json['utcOffsetMinutes'] as int?,
        );
      }).toList();

      if (farms.isEmpty) {
        // #108/#103: 无关联牧场时清掉残留 activeFarmId（可能指向已软删或
        // 无权限的牧场），否则会话恢复后始终走"有牧场"分支，空态引导页
        // 与建场向导入口不可达。
        ref.read(sessionControllerProvider.notifier).clearActiveFarm();
        state = const FarmSwitcherState.loadedEmpty();
        return;
      }

      final session = ref.read(sessionControllerProvider);
      final requested = session.activeFarmId;
      final valid = requested != null && farms.any((farm) => farm.id == requested);
      // #108/#103: 残留 activeFarmId 不在可见牧场列表中（已软删/无权限）时
      // 回落第一个可见牧场，并清空内存与持久化的残留值。
      final activeFarmId = valid ? requested : farms.first.id;
      if (!valid) {
        ref.read(sessionControllerProvider.notifier).clearActiveFarm();
      }

      ApiClient.instance.setActiveFarmId(activeFarmId);
      if (!valid) {
        ref.read(sessionControllerProvider.notifier).updateActiveFarm(activeFarmId);
      }

      _applyPresentationOffset(farms, activeFarmId);
      state = FarmSwitcherState(farms: farms, activeFarmId: activeFarmId);
    } on AuthException {
      state = const FarmSwitcherState.empty();
    } on ApiException catch (e) {
      // 页面刷新后 _restoreSession 会丢失强制改密锁（NIX-191），第一个被拒的
      // /farms 在这里把锁装回 session，让路由把用户送回改密页，
      // 而不是把 403 当成"暂无关联牧场"。
      if (e.code == 'PASSWORD_CHANGE_REQUIRED') {
        ref.read(sessionControllerProvider.notifier).lockForPasswordChange();
      }
      state = const FarmSwitcherState(farms: [], error: '加载牧场失败', loadFailed: true);
    } catch (e) {
      state = const FarmSwitcherState(farms: [], error: '加载牧场失败', loadFailed: true);
    }
  }

  /// GET /farms data source; overridable in tests to avoid real network.
  Future<Map<String, dynamic>> fetchFarms() => ApiClient.instance.get('/farms');

  void switchFarm(String farmId) {
    final exists = state.farms.any((farm) => farm.id == farmId);
    if (!exists) return;
    _applyPresentationOffset(state.farms, farmId);
    state = FarmSwitcherState(farms: state.farms, activeFarmId: farmId);
    ref.read(sessionControllerProvider.notifier).updateActiveFarm(farmId);
  }

  void _applyPresentationOffset(List<FarmInfo> farms, String? activeFarmId) {
    final active = farms.where((f) => f.id == activeFarmId).toList();
    setFarmChainOffsetMinutes(active.isEmpty ? null : active.first.utcOffsetMinutes);
  }
}

final farmSwitcherControllerProvider =
    NotifierProvider<FarmSwitcherController, FarmSwitcherState>(
  FarmSwitcherController.new,
);

class FarmDataReadyNotifier extends Notifier<bool> {
  @override
  bool build() => false;
  void markReady() => state = true;
  void reset() => state = false;
}

final farmDataReadyProvider =
    NotifierProvider<FarmDataReadyNotifier, bool>(FarmDataReadyNotifier.new);
