import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/main_shell.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// #108：未分配牧场的牧场主登录后，MainShell 曾在每次 build 重新触发
/// loadFarms（请求风暴闪屏），且空态引导页没有退出登录入口。
class _CountingEmptyController extends FarmSwitcherController {
  static int loadFarmsCount = 0;
  static FarmSwitcherState Function() stateBuilder =
      () => const FarmSwitcherState.loadedEmpty();

  @override
  FarmSwitcherState build() => stateBuilder();

  @override
  Future<void> loadFarms() async {
    loadFarmsCount += 1;
  }
}

class _OwnerSession extends SessionController {
  @override
  AppSession build() => const AppSession.authenticated(
        role: UserRole.owner,
        accessToken: 'test-token',
        userId: 1,
        userName: '测试牧场主',
        tenantId: 1,
        username: 'testowner',
      );
}

void main() {
  setUp(() {
    _CountingEmptyController.loadFarmsCount = 0;
    _CountingEmptyController.stateBuilder =
        () => const FarmSwitcherState.loadedEmpty();
  });

  Widget app() => ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(() => _OwnerSession()),
          farmSwitcherControllerProvider
              .overrideWith(() => _CountingEmptyController()),
        ],
        child: const MaterialApp(
          locale: Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: MainShell(location: '/ranch', child: SizedBox.shrink()),
        ),
      );

  testWidgets('loadedEmpty 终态：空态引导页出现且不再重复 loadFarms',
      (tester) async {
    await tester.pumpWidget(app());
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('farm-empty-guidance')), findsOneWidget);
    // 连续多帧后仍只发起一次 loadFarms（初始那次为 0——loadedEmpty 下不触发）。
    await tester.pump();
    await tester.pump(const Duration(seconds: 1));
    expect(_CountingEmptyController.loadFarmsCount, 0);
  });

  testWidgets('空态引导页提供退出登录入口：确认对话框出现，取消不退出',
      (tester) async {
    await tester.pumpWidget(app());
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('farm-empty-logout')), findsOneWidget);

    await tester.tap(find.byKey(const Key('farm-empty-logout')));
    await tester.pumpAndSettle();
    expect(find.text('确定要退出登录吗？'), findsOneWidget);

    await tester.tap(find.text('取消'));
    await tester.pumpAndSettle();
    expect(find.text('确定要退出登录吗？'), findsNothing);
    // 会话仍在（session provider 未被 logout 重置）
    final container = ProviderScope.containerOf(
      tester.element(find.byKey(const Key('farm-empty-guidance'))),
    );
    expect(container.read(sessionControllerProvider).isLoggedIn, isTrue);
  });
}
