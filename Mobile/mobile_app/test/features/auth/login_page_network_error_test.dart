import 'dart:async';
import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/features/auth/data/deployment_info.dart';
import 'package:hkt_livestock_agentic/features/auth/login_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Session controller whose `login` always fails with the given error,
/// standing in for the transport failures ApiClient.login throws when the
/// server is unreachable (the GitLab #63 scene).
class _FailingSessionController extends SessionController {
  _FailingSessionController(this.error);

  final Object error;

  @override
  AppSession build() => AppSession.loggedOut;

  @override
  Future<bool> login({
    required String identifier,
    required String password,
  }) async {
    throw error;
  }
}

Widget _wrap(Object error) {
  return ProviderScope(
    overrides: [
      sessionControllerProvider
          .overrideWith(() => _FailingSessionController(error)),
      deploymentInfoProvider.overrideWith(
        (ref) async => const DeploymentInfo(mode: 'HOSTED'),
      ),
    ],
    child: MaterialApp(
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: const LoginPage(),
    ),
  );
}

Future<void> _submitLogin(WidgetTester tester) async {
  await tester.pumpAndSettle();
  await tester.enterText(find.byKey(const Key('login-identifier')), '13800138000');
  await tester.enterText(find.byKey(const Key('login-password')), 'secret1');
  await tester.tap(find.byKey(const Key('login-submit')));
  // Start the snackbar entrance animation.
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 400));
}

/// Lets the snackbar auto-dismiss timer expire so no Timer stays pending
/// when the test ends.
Future<void> _drainSnackbarTimer(WidgetTester tester) async {
  await tester.pump(const Duration(seconds: 4));
  await tester.pump(const Duration(seconds: 1));
}

void main() {
  testWidgets('login timeout shows the localized copy, not the exception',
      (tester) async {
    await tester.pumpWidget(_wrap(
        TimeoutException('after 0:00:15.000000: Future not completed')));
    await _submitLogin(tester);

    expect(find.textContaining('连接服务器超时'), findsOneWidget);
    expect(find.textContaining('TimeoutException'), findsNothing);
    expect(find.textContaining('加载失败'), findsNothing);

    await _drainSnackbarTimer(tester);
  });

  testWidgets('login offline (socket failure) shows the localized copy',
      (tester) async {
    await tester.pumpWidget(_wrap(const SocketException(
        'Connection attempt failed',
        osError: OSError('Network is unreachable', 51))));
    await _submitLogin(tester);

    expect(find.textContaining('网络连接不可用'), findsOneWidget);
    expect(find.textContaining('SocketException'), findsNothing);
    expect(find.textContaining('加载失败'), findsNothing);

    await _drainSnackbarTimer(tester);
  });
}
