import 'dart:io' show File;

import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter/services.dart' show ByteData, FontLoader;
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/features/mine/domain/mine_repository.dart';
import 'package:hkt_livestock_agentic/features/mine/presentation/mine_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/mine_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #168: the edit-profile dialog on the mine page hardcoded ~10 Chinese
// strings (title, field labels, action buttons, snackbar). Every one of them
// must come from a localization key so the English UI reads English.
//
// Harness mirrors mine_page_edit_profile_tooltip_test.dart: the mine
// repository is faked so the profile card actually renders; session and
// farm-switcher controllers are faked to keep ApiClient/secure-storage side
// effects out of the widget test.

UserProfile _profile() => const UserProfile(
      id: 1,
      username: 'user1',
      name: 'User-1',
      phone: '138001380001',
      account: 'account1',
      email: 'user1@example.com',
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

/// Loads the same real font faces the alert workbench test uses, so the
/// no-truncation assertions below measure actual glyph widths instead of the
/// Ahem test font (which is wider than production fonts and would produce
/// false failures).
Future<void> _ensureDialogTestFonts() {
  Future<void> loadFont(String family, List<String> paths) async {
    final loader = FontLoader(family);
    for (final path in paths) {
      final bytes = await File(path).readAsBytes();
      loader.addFont(Future.value(ByteData.view(bytes.buffer)));
    }
    await loader.load();
  }

  return Future.wait([
    loadFont('Roboto', [
      'assets/fonts/Roboto-Regular.ttf',
      'assets/fonts/Roboto-Medium.ttf',
      'assets/fonts/Roboto-Bold.ttf',
    ]),
    loadFont('NotoSansSC', [
      'assets/fonts/NotoSansSC-Regular.ttf',
      'assets/fonts/NotoSansSC-Medium.ttf',
      'assets/fonts/NotoSansSC-Bold.ttf',
    ]),
  ]);
}

Future<void> _pumpMinePage(WidgetTester tester) async {
  FlutterSecureStorage.setMockInitialValues({});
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
}

void main() {
  testWidgets('英文界面编辑资料弹窗的标题与字段标签均为英文 (#168)', (tester) async {
    await _pumpMinePage(tester);

    await tester.tap(find.byKey(const Key('mine-edit-profile')));
    await tester.pumpAndSettle();

    // Dialog title + action buttons.
    expect(find.text('Edit profile'), findsOneWidget);
    expect(find.text('Cancel'), findsOneWidget);
    expect(find.text('Save'), findsOneWidget);

    // Short field labels (labelText of each input). The long explanation
    // moved out of the labels so they never ellipsize on a 390lp dialog.
    expect(find.text('Name'), findsOneWidget);
    expect(find.text('Account'), findsOneWidget);
    expect(find.text('Phone'), findsOneWidget);
    expect(find.text('Email'), findsOneWidget);
    expect(find.text('Current password'), findsOneWidget);

    // Helper text below each input (InputDecoration.helperText).
    expect(find.text('Used to sign in. Changes need your password'),
        findsOneWidget);
    // Phone and email share the same helper sentence; the password field's
    // helper is the "Required to change sign-in details" sentence above.
    expect(find.text('Changes need your password'), findsNWidgets(2));
    expect(find.text('Required to change sign-in details'), findsOneWidget);

    // Profile card body labels rendered from the same localization file.
    expect(find.text('Account: account1'), findsOneWidget);
    expect(find.text('Email: user1@example.com'), findsOneWidget);

    // None of the pre-fix hardcoded Chinese strings may survive.
    const hardcodedChinese = [
      '编辑资料',
      '用户名',
      '用户账号（登录用，改需验密码）',
      '手机号（改需验密码）',
      '邮箱（改需验密码）',
      '当前密码（修改登录方式时必填）',
      '取消',
      '保存',
      '资料已更新',
      '账号: ',
      '邮箱: ',
    ];
    for (final text in hardcodedChinese) {
      expect(find.text(text), findsNothing, reason: '$text must be localized');
    }
  });

  testWidgets('390lp 英文界面下弹窗四个字段标签均不被截断', (tester) async {
    // Real file I/O must run outside the fake-async zone, or the awaited
    // font load never completes and the test hangs until its timeout.
    await tester.runAsync(_ensureDialogTestFonts);
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await _pumpMinePage(tester);
    await tester.tap(find.byKey(const Key('mine-edit-profile')));
    await tester.pumpAndSettle();

    const labels = ['Account', 'Phone', 'Email', 'Current password'];
    for (final label in labels) {
      final matched = find.text(label);
      expect(matched, findsOneWidget, reason: '$label must be findable in full');
      final paragraph = tester.renderObject<RenderParagraph>(matched);
      expect(paragraph.didExceedMaxLines, isFalse,
          reason: '$label must not be ellipsized on a 390lp dialog');
      // A wrapped label lays out at the constraint width, strictly below the
      // single-line intrinsic width; equality proves it stayed on one line.
      expect(
        paragraph.size.width,
        moreOrLessEquals(
          paragraph.getMaxIntrinsicWidth(double.infinity),
          epsilon: 0.1,
        ),
        reason: '$label must render on a single line',
      );
    }
  });
}
