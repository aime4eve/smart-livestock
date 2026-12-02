import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/pages/mine_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// GitLab issue #4: the farm-scoped livestock/device management rows used to
// render for every role, but the route guard redirects platformAdmin and
// b2bAdmin back to their consoles, so a tap silently snapped back. Only
// owner/worker keep the rows now.
//
// MinePage is pumped directly (no router): the admin redirect would bounce
// /mine before the page ever mounts, which would make a findsNothing
// assertion pass vacuously. The profile/subscription endpoints are NOT
// mocked — they resolve into their error branches here, so assertions use
// Keys only and never anchor on localized copy.

Future<void> _pumpMinePage(WidgetTester tester, UserRole role) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        sessionControllerProvider
            .overrideWith(() => _FakeSessionController(role)),
      ],
      child: const MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: MinePage(),
      ),
    ),
  );
  try {
    await tester.pumpAndSettle(const Duration(seconds: 3));
  } catch (_) {
    // The unmocked HTTP futures keep the schedulers busy for a while; a
    // bounded pump loop is enough for the error branches to render.
    for (var i = 0; i < 5; i++) {
      await tester.pump(const Duration(milliseconds: 100));
    }
  }
}

class _FakeSessionController extends SessionController {
  final UserRole _role;

  _FakeSessionController(this._role);

  @override
  AppSession build() => AppSession.authenticated(
        role: _role,
        accessToken: 'test-token',
        userId: 1,
        userName: 'Test User',
        phone: '13800138000',
        tenantId: 1,
        username: 'testuser',
        activeFarmId: '1',
      );
}

void main() {
  setUp(() {
    // Keep platform channels quiet while the unmocked repositories fail.
    FlutterSecureStorage.setMockInitialValues({});
  });

  group('「我的」页工具行角色可见性（GitLab issue #4）', () {
    for (final role in [UserRole.platformAdmin, UserRole.b2bAdmin]) {
      testWidgets('$role 不显示牲畜/设备管理行', (tester) async {
        await _pumpMinePage(tester, role);

        expect(find.byKey(const Key('mine-livestock-mgmt')), findsNothing);
        expect(find.byKey(const Key('mine-device-mgmt')), findsNothing);
      });
    }

    for (final role in [UserRole.owner, UserRole.worker]) {
      testWidgets('$role 显示牲畜/设备管理行', (tester) async {
        await _pumpMinePage(tester, role);

        expect(find.byKey(const Key('mine-livestock-mgmt')), findsOneWidget);
        expect(find.byKey(const Key('mine-device-mgmt')), findsOneWidget);
      });
    }
  });
}
