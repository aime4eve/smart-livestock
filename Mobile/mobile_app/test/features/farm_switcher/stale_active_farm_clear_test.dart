import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/api/jwt_storage.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';

/// #108/#103 回归：持久化残留 activeFarmId（指向已软删/无权限牧场）时，
/// /farms 返回空或列表中无该牧场，都必须清空内存与持久化的 activeFarmId，
/// 让 MainShell 落到空态引导页（建场向导入口可达）。
class _FakeFarmListController extends FarmSwitcherController {
  _FakeFarmListController(this.items);
  final List<Map<String, dynamic>> items;

  @override
  FarmSwitcherState build() {
    ref.watch(sessionControllerProvider.select((s) => s.isLoggedIn));
    return const FarmSwitcherState.empty();
  }

  @override
  Future<Map<String, dynamic>> fetchFarms() async =>
      {'items': items, 'total': items.length};
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId(null);
  });

  Future<ProviderContainer> buildContainer(AppSession session) async {
    final container = ProviderContainer(overrides: [
      sessionControllerProvider.overrideWith(() => _SeededSession(session)),
      farmSwitcherControllerProvider
          .overrideWith(() => _FakeFarmListController(const [])),
    ]);
    addTearDown(container.dispose);
    // Simulate a persisted stale activeFarmId from a previous login.
    await JwtStorage.instance.saveActiveFarmId('6');
    return container;
  }

  test('farms 为空：恢复的 activeFarmId 被清空（内存 + ApiClient + 持久化）',
      () async {
    final container = await buildContainer(const AppSession.authenticated(
      role: UserRole.owner,
      accessToken: 'test-token',
      userId: 1,
      tenantId: 1,
      username: 'owner',
      activeFarmId: '6', // 残留：farm 6 已软删
    ));
    ApiClient.instance.setActiveFarmId('6');

    final controller =
        container.read(farmSwitcherControllerProvider.notifier);
    await controller.loadFarms();

    final state = container.read(farmSwitcherControllerProvider);
    expect(state.loadedEmpty, isTrue);
    expect(container.read(sessionControllerProvider).activeFarmId, isNull);
    expect(ApiClient.instance.activeFarmId, isNull);
    expect(await JwtStorage.instance.getActiveFarmId(), isNull);
  });

  test('farms 非空但不含残留 activeFarmId：回落第一个可见牧场并清残留',
      () async {
    final container = ProviderContainer(overrides: [
      sessionControllerProvider.overrideWith(
        () => _SeededSession(const AppSession.authenticated(
          role: UserRole.owner,
          accessToken: 'test-token',
          userId: 1,
          tenantId: 1,
          username: 'owner',
          activeFarmId: '6',
        )),
      ),
      farmSwitcherControllerProvider
          .overrideWith(() => _FakeFarmListController([
                {'id': 2, 'name': '牧场二'},
              ])),
    ]);
    addTearDown(container.dispose);
    await JwtStorage.instance.saveActiveFarmId('6');
    ApiClient.instance.setActiveFarmId('6');

    final controller =
        container.read(farmSwitcherControllerProvider.notifier);
    await controller.loadFarms();

    final state = container.read(farmSwitcherControllerProvider);
    expect(state.activeFarmId, '2');
    expect(container.read(sessionControllerProvider).activeFarmId, '2');
    expect(await JwtStorage.instance.getActiveFarmId(), '2');
    expect(ApiClient.instance.activeFarmId, '2');
  });

  test('farms 非空且包含 activeFarmId：保留原值不清空', () async {
    final container = ProviderContainer(overrides: [
      sessionControllerProvider.overrideWith(
        () => _SeededSession(const AppSession.authenticated(
          role: UserRole.owner,
          accessToken: 'test-token',
          userId: 1,
          tenantId: 1,
          username: 'owner',
          activeFarmId: '6',
        )),
      ),
      farmSwitcherControllerProvider
          .overrideWith(() => _FakeFarmListController([
                {'id': 6, 'name': '我的牧场'},
              ])),
    ]);
    addTearDown(container.dispose);
    await JwtStorage.instance.saveActiveFarmId('6');
    ApiClient.instance.setActiveFarmId('6');

    final controller =
        container.read(farmSwitcherControllerProvider.notifier);
    await controller.loadFarms();

    expect(container.read(sessionControllerProvider).activeFarmId, '6');
    expect(await JwtStorage.instance.getActiveFarmId(), '6');
  });
}

class _SeededSession extends SessionController {
  _SeededSession(this.session);
  final AppSession session;

  @override
  AppSession build() => session;
}
