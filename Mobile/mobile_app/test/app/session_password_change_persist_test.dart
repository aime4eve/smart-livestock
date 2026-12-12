import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/jwt_storage.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';

/// No-op switcher: keeps loadFarms() away from the network in this storage-
/// focused test (network behavior is covered by session_farm_switcher_read_test).
class _NoopFarmSwitcher extends FarmSwitcherController {
  @override
  Future<void> loadFarms() async {}
}

/// GitLab #110: markPasswordChanged 只清内存锁的话，杀进程 / Web 刷新后
/// _restoreSession 读持久化 userInfo 会把 mustChangePassword 锁重新装回来。
/// 修复后必须同步回写持久化 userInfo。
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  const channel =
      MethodChannel('plugins.it_nomads.com/flutter_secure_storage');
  final store = <String, String>{};

  setUp(() {
    store.clear();
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, (call) async {
      switch (call.method) {
        case 'write':
          store[call.arguments['key'] as String] =
              call.arguments['value'] as String;
          return null;
        case 'read':
          return store[call.arguments['key'] as String];
        case 'delete':
          store.remove(call.arguments['key'] as String);
          return null;
        case 'readAll':
          return Map<String, String>.of(store);
        case 'deleteAll':
          store.clear();
          return null;
      }
      return null;
    });
  });

  tearDown(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, null);
  });

  ProviderContainer buildContainer() {
    return ProviderContainer(
      overrides: [
        farmSwitcherControllerProvider.overrideWith(() => _NoopFarmSwitcher()),
        initialSessionProvider.overrideWithValue(
          const AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'test-token',
            mustChangePassword: true,
          ),
        ),
      ],
    );
  }

  Map<String, dynamic>? storedUserInfo() {
    final raw = store['user_info'];
    if (raw == null) return null;
    return Map<String, dynamic>.from(jsonDecode(raw) as Map<dynamic, dynamic>);
  }

  test('markPasswordChanged 回写持久化 userInfo 的 mustChangePassword=false',
      () async {
    await JwtStorage.instance.saveUserInfo({
      'id': 7,
      'role': 'OWNER',
      'username': 'owner1',
      'mustChangePassword': true,
    });

    final container = buildContainer();
    addTearDown(container.dispose);

    container.read(sessionControllerProvider.notifier).markPasswordChanged();
    await pumpEventQueue();

    expect(container.read(sessionControllerProvider).mustChangePassword, false);
    expect(storedUserInfo()!['mustChangePassword'], false);
    // 其余字段保留
    expect(storedUserInfo()!['username'], 'owner1');
  });

  test('旧持久化数据无 mustChangePassword 键时安全跳过', () async {
    await JwtStorage.instance.saveUserInfo({
      'id': 7,
      'role': 'OWNER',
      'username': 'legacy',
    });

    final container = buildContainer();
    addTearDown(container.dispose);

    container.read(sessionControllerProvider.notifier).markPasswordChanged();
    await pumpEventQueue();

    expect(storedUserInfo(), isNotNull);
    expect(storedUserInfo()!.containsKey('mustChangePassword'), isFalse);
  });

  test('无持久化 userInfo 时不落盘也不抛错', () async {
    final container = buildContainer();
    addTearDown(container.dispose);

    container.read(sessionControllerProvider.notifier).markPasswordChanged();
    await pumpEventQueue();

    expect(store.containsKey('user_info'), isFalse);
    expect(container.read(sessionControllerProvider).mustChangePassword, false);
  });
}
