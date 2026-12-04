import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/main_shell.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/auth/data/deployment_info.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class _PlatformAdminSession extends SessionController {
  @override
  AppSession build() => const AppSession.authenticated(
        role: UserRole.platformAdmin,
        accessToken: 'test-token',
        userId: 1,
        userName: 'Platform Admin',
        phone: '13800000000',
        tenantId: null,
        username: 'platform-admin',
      );
}

GoRouter _router() => GoRouter(
      initialLocation: '/ops/admin',
      routes: [
        GoRoute(
          path: '/ops/admin',
          builder: (context, state) => MainShell(
            location: state.uri.toString(),
            child: const SizedBox.shrink(),
          ),
        ),
        GoRoute(
          path: '/admin/:rest',
          builder: (context, state) => MainShell(
            location: state.uri.toString(),
            child: const SizedBox.shrink(),
          ),
        ),
      ],
    );

Widget _wrap(DeploymentInfo? info) => ProviderScope(
      overrides: [
        sessionControllerProvider.overrideWith(() => _PlatformAdminSession()),
        deploymentInfoProvider.overrideWith((ref) async => info),
      ],
      child: MaterialApp.router(
        routerConfig: _router(),
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
      ),
    );

void main() {
  // REQ-LVS-001.4: the contracts entry shows only when the deployment is
  // *positively known* to be cloud-hosted.
  testWidgets('HOSTED deployment shows the contracts entry', (tester) async {
    await tester.pumpWidget(_wrap(const DeploymentInfo(mode: 'HOSTED')));
    await tester.pumpAndSettle();
    expect(find.byTooltip('合同信息'), findsOneWidget);
  });

  testWidgets('ONPREM deployment hides the contracts entry', (tester) async {
    await tester.pumpWidget(_wrap(const DeploymentInfo(mode: 'ONPREM')));
    await tester.pumpAndSettle();
    expect(find.byTooltip('合同管理'), findsNothing);
  });

  testWidgets('unknown deployment (fetch failed) hides the contracts entry',
      (tester) async {
    await tester.pumpWidget(_wrap(null));
    await tester.pumpAndSettle();
    expect(find.byTooltip('合同管理'), findsNothing);
  });
}
