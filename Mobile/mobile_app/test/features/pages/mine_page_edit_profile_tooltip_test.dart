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

// Issue #168: the profile edit button's screen-reader tooltip was hardcoded
// Chinese ('编辑资料'). It must come from the mineEditProfile localization
// key so the English UI reads "Edit profile".
//
// Harness mirrors mine_page_refresh_regress_test.dart: the mine repository
// is faked so the profile card (and with it the edit button) actually
// renders; session/farm-switcher controllers are faked to keep
// ApiClient/secure-storage side effects out of the widget test.

UserProfile _profile() => const UserProfile(
      id: 1,
      username: 'user1',
      name: 'User-1',
      phone: '138001380001',
      account: 'account1',
      role: 'OWNER',
      tenantId: 1,
      active: true,
    );

class _FakeMineRepository implements MineRepository {
  @override
  Future<UserProfile> loadProfile() async => _profile();

  @override
  Future<UserProfile> updateProfile(Map<String, dynamic> body) async =>
      _profile();

  @override
  Future<void> changePassword(String oldPassword, String newPassword) async {}

  @override
  Future<TenantInfo> loadTenantInfo() async =>
      const TenantInfo(id: 1, name: 'Tenant-1');
}

class _FakeSessionController extends SessionController {
  @override
  AppSession build() => const AppSession.authenticated(
        role: UserRole.owner,
        accessToken: 'test-token',
        userId: 1,
        userName: 'User-1',
        phone: '13800138000',
        tenantId: 1,
        username: 'user1',
        activeFarmId: 'farm-1',
      );
}

class _FakeFarmSwitcherController extends FarmSwitcherController {
  @override
  FarmSwitcherState build() => const FarmSwitcherState(
        farms: [
          FarmInfo(id: 'farm-1', name: 'Ranch One', timezone: 'Asia/Shanghai'),
        ],
        activeFarmId: 'farm-1',
      );
}

void main() {
  setUp(() {
    // Keep platform channels quiet while the faked repositories serve.
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('英文界面编辑按钮的读屏名称为 Edit profile (#168)', (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(() => _FakeSessionController()),
          farmSwitcherControllerProvider
              .overrideWith(() => _FakeFarmSwitcherController()),
          mineRepositoryProvider.overrideWithValue(_FakeMineRepository()),
        ],
        child: const MaterialApp(
          locale: Locale('en'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: MinePage(),
        ),
      ),
    );
    try {
      await tester.pumpAndSettle(const Duration(seconds: 3));
    } catch (_) {
      for (var i = 0; i < 5; i++) {
        await tester.pump(const Duration(milliseconds: 100));
      }
    }

    // This Flutter version's IconButton nests the Tooltip INSIDE the button
    // (wrapping the icon), so match descendants, not ancestors.
    final tooltipFinder = find.descendant(
      of: find.byKey(const Key('mine-edit-profile')),
      matching: find.byType(Tooltip),
    );
    final tooltip = tester.widget<Tooltip>(tooltipFinder.first);
    expect(tooltip.message, 'Edit profile');
    expect(find.text('编辑资料'), findsNothing);
  });
}
