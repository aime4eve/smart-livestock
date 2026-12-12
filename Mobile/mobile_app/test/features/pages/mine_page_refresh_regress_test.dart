import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/features/mine/domain/mine_repository.dart';
import 'package:hkt_livestock_agentic/features/mine/presentation/mine_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/mine_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// GitLab #103 / #106 regression harness for the「我的」page.
//
// #106: MineController must follow the session identity — after A logs out
// and B logs in, the cached profile of A must never leak into B's page.
// The fake session controller flips userId, which is exactly the
// activeUserKey signal MineController.build is expected to watch.
//
// #103: the settings section derives the active farm timezone from
// farmSwitcherControllerProvider; after switchFarm the label must follow the
// new activeFarmId without leaving the page.
//
// Profile/subscription endpoints are not mocked beyond the mine repository:
// assertions anchor on the fake profile names and IANA timezone ids only.

UserProfile _profileFor(String name, int userId) => UserProfile(
      id: userId,
      username: 'user$userId',
      name: name,
      phone: '1380013800$userId',
      account: 'account$userId',
      role: 'OWNER',
      tenantId: 1,
      active: true,
    );

/// Mutable current identity — the "logged-in user" of the moment.
int _currentUserId = 1;

class _FakeMineRepository implements MineRepository {
  @override
  Future<UserProfile> loadProfile() async =>
      _profileFor('User-${_currentUserId}', _currentUserId);

  @override
  Future<UserProfile> updateProfile(Map<String, dynamic> body) async =>
      _profileFor('User-${_currentUserId}', _currentUserId);

  @override
  Future<void> changePassword(String oldPassword, String newPassword) async {}

  @override
  Future<TenantInfo> loadTenantInfo() async =>
      const TenantInfo(id: 1, name: 'Tenant-1');
}

class _FakeSessionController extends SessionController {
  @override
  AppSession build() => AppSession.authenticated(
        role: UserRole.owner,
        accessToken: 'test-token',
        userId: _currentUserId,
        userName: 'User-$_currentUserId',
        phone: '1380013800$_currentUserId',
        tenantId: 1,
        username: 'user$_currentUserId',
        activeFarmId: 'farm-1',
      );

  /// Simulates the logout → login boundary: the session identity changes.
  void switchUser(int userId) {
    state = AppSession.authenticated(
      role: UserRole.owner,
      accessToken: 'test-token',
      userId: userId,
      userName: 'User-$userId',
      phone: '1380013800$userId',
      tenantId: 1,
      username: 'user$userId',
      activeFarmId: 'farm-1',
    );
  }
}

class _FakeFarmSwitcherController extends FarmSwitcherController {
  @override
  FarmSwitcherState build() => FarmSwitcherState(
        farms: const [
          FarmInfo(id: 'farm-1', name: 'Ranch One', timezone: 'Asia/Shanghai'),
          FarmInfo(id: 'farm-2', name: 'Ranch Two', timezone: 'Asia/Tokyo'),
        ],
        activeFarmId: 'farm-1',
      );

  /// Switches the active farm without touching ApiClient/JwtStorage side
  /// effects (this harness only verifies page-level reactivity).
  void selectFarm(String farmId) {
    state = FarmSwitcherState(farms: state.farms, activeFarmId: farmId);
  }
}

Future<ProviderContainer> _pumpMinePage(WidgetTester tester) async {
  final container = ProviderContainer(overrides: [
    sessionControllerProvider.overrideWith(() => _FakeSessionController()),
    farmSwitcherControllerProvider
        .overrideWith(() => _FakeFarmSwitcherController()),
    mineRepositoryProvider.overrideWithValue(_FakeMineRepository()),
  ]);
  addTearDown(container.dispose);
  await tester.pumpWidget(
    UncontrolledProviderScope(
      container: container,
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: MinePage(),
      ),
    ),
  );
  await _pump(tester);
  return container;
}

Future<void> _pump(WidgetTester tester) async {
  try {
    await tester.pumpAndSettle(const Duration(seconds: 3));
  } catch (_) {
    for (var i = 0; i < 5; i++) {
      await tester.pump(const Duration(milliseconds: 100));
    }
  }
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    _currentUserId = 1;
  });

  testWidgets('#106 换账号后「我的」页显示新账号的资料', (tester) async {
    final container = await _pumpMinePage(tester);
    expect(find.textContaining('User-1'), findsWidgets);

    // Logout → login as B: the session identity flips.
    _currentUserId = 2;
    (container.read(sessionControllerProvider.notifier)
            as _FakeSessionController)
        .switchUser(2);
    await _pump(tester);

    expect(find.textContaining('User-1'), findsNothing);
    expect(find.textContaining('User-2'), findsWidgets);
  });

  testWidgets('#103 切换牧场后时区标签跟随 activeFarmId', (tester) async {
    final container = await _pumpMinePage(tester);
    expect(find.textContaining('Asia/Shanghai'), findsWidgets);
    expect(find.textContaining('Asia/Tokyo'), findsNothing);

    (container.read(farmSwitcherControllerProvider.notifier)
            as _FakeFarmSwitcherController)
        .selectFarm('farm-2');
    await _pump(tester);

    expect(find.textContaining('Asia/Shanghai'), findsNothing);
    expect(find.textContaining('Asia/Tokyo'), findsWidgets);
  });
}
