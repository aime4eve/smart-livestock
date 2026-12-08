import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/features/auth/data/deployment_info.dart';
import 'package:hkt_livestock_agentic/features/auth/login_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Credential login always rejected. When [serverMessage] is set the backend
/// supplied a localized reason, mirroring what ApiClient throws on a 401.
class _RejectingSessionController extends SessionController {
  _RejectingSessionController({this.serverMessage});

  final String? serverMessage;

  @override
  AppSession build() => AppSession.loggedOut;

  @override
  Future<bool> login({
    required String identifier,
    required String password,
  }) async {
    lastLoginError = serverMessage;
    return false;
  }
}

Future<void> _pump(WidgetTester tester, {String? serverMessage}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        sessionControllerProvider.overrideWith(
          () => _RejectingSessionController(serverMessage: serverMessage),
        ),
        deploymentInfoProvider.overrideWith(
          (ref) async => const DeploymentInfo(mode: 'HOSTED'),
        ),
      ],
      child: const MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: LoginPage(),
      ),
    ),
  );
  await tester.pumpAndSettle();
}

Future<void> _submit(WidgetTester tester, String identifier) async {
  await tester.enterText(find.byKey(const Key('login-identifier')), identifier);
  await tester.enterText(find.byKey(const Key('login-password')), 'secret1');
  await tester.pump();
  await tester.tap(find.byKey(const Key('login-submit')));
  await tester.pumpAndSettle();
}

/// Text inside the inline error row (the row also holds an icon).
String? _errorText(WidgetTester tester) {
  final row = find.byKey(const Key('login-error'));
  expect(row, findsOneWidget);
  final text = tester.widget<Text>(
    find.descendant(of: row, matching: find.byType(Text)),
  );
  return text.data;
}

void main() {
  // The identifier field's validator only accepts email or phone-shaped input,
  // so the account-name fallback in the page is defensive rather than
  // reachable from a normal submit.

  // GitLab #47: the +86 selector belongs to phone numbers only.
  testWidgets('dial-code selector hides for an email or an account name',
      (tester) async {
    await _pump(tester);

    // Empty field is the phone-first default, so the selector is visible.
    expect(find.byKey(const Key('login-dial-code')), findsOneWidget);

    await tester.enterText(
        find.byKey(const Key('login-identifier')), 'admin@hktagentic.ai');
    await tester.pump();
    expect(find.byKey(const Key('login-dial-code')), findsNothing);

    await tester.enterText(
        find.byKey(const Key('login-identifier')), 'admin');
    await tester.pump();
    expect(find.byKey(const Key('login-dial-code')), findsNothing);

    await tester.enterText(
        find.byKey(const Key('login-identifier')), '13800138000');
    await tester.pump();
    expect(find.byKey(const Key('login-dial-code')), findsOneWidget);
  });

  // GitLab #50: the failure copy must match what the user typed, and it shows
  // inline under the fields instead of a bottom snackbar.
  testWidgets('rejected email login shows the email-specific inline copy',
      (tester) async {
    await _pump(tester);
    await _submit(tester, 'admin@hktagentic.ai');

    expect(_errorText(tester), '登录失败，请检查邮箱和密码');
  });

  testWidgets('rejected phone login keeps the phone copy', (tester) async {
    await _pump(tester);
    await _submit(tester, '13800138000');

    expect(_errorText(tester), '登录失败，请检查手机号和密码');
  });

  testWidgets('backend reason wins over the local guess', (tester) async {
    await _pump(tester, serverMessage: '账号已被锁定，请联系管理员');
    await _submit(tester, '13800138000');

    expect(_errorText(tester), '账号已被锁定，请联系管理员');
  });
}
