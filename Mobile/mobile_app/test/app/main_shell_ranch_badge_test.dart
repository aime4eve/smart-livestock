import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/main_shell.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// The bottom-nav 牧场 badge shares its source with the ranch-page 告警 tab
/// badge (alert-count unification, Task 8): both read the current-alert
/// scope (ACTIVE + NEEDS_ON_SITE via summary.currentTotal), not the unread
/// count. Legacy summaries without the needsOnSite fields degrade to the
/// ACTIVE-only total.

class _OwnerSession extends SessionController {
  @override
  AppSession build() => const AppSession.authenticated(
        role: UserRole.owner,
        accessToken: 'test-token',
        userId: 1,
        userName: '测试牧场主',
        phone: '13800138000',
        tenantId: 1,
        username: 'testowner',
        activeFarmId: 'F1',
      );
}

class _FarmController extends FarmSwitcherController {
  @override
  FarmSwitcherState build() => const FarmSwitcherState(
        farms: [FarmInfo(id: 'F1', name: '测试牧场')],
        activeFarmId: 'F1',
        isLoading: false,
      );

  @override
  Future<void> loadFarms() async {
    // no-op: state is already loaded
  }
}

class _FakeAlertSummaryController extends AlertSummaryController {
  _FakeAlertSummaryController(this._summary);

  final RanchAlertSummary _summary;

  @override
  Future<RanchAlertSummary> build() async => _summary;

  @override
  Future<void> silentRefresh() async {}
}

Widget _wrap(RanchAlertSummary summary) => ProviderScope(
      overrides: [
        sessionControllerProvider.overrideWith(() => _OwnerSession()),
        farmSwitcherControllerProvider.overrideWith(() => _FarmController()),
        alertSummaryControllerProvider.overrideWith(
          () => _FakeAlertSummaryController(summary),
        ),
      ],
      child: const MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: MainShell(location: '/ranch', child: SizedBox.shrink()),
      ),
    );

void main() {
  testWidgets(
      'ranch nav badge shows the current-alert total, not the unread count',
      (tester) async {
    // 14 active + 2 NEEDS_ON_SITE = 16 current alerts, 11 of them unread.
    await tester.pumpWidget(_wrap(const RanchAlertSummary(
      activeTotal: 14,
      unread: 11,
      critical: 5,
      warning: 9,
      info: 0,
      byGroup: GroupCounts(fence: 5, health: 0, device: 7, presence: 0),
      byGroupUnread: GroupCounts(fence: 5, health: 0, device: 5, presence: 0),
      resolved: 0,
      needsOnSite: 2,
      needsOnSiteByGroup: GroupCounts(device: 2),
      needsOnSiteUnread: 2,
    )));
    await tester.pumpAndSettle();

    expect(
      find.text('16'),
      findsOneWidget,
      reason: 'nav badge must show currentTotal (16), not unread (11)',
    );
    expect(find.text('11'), findsNothing);
  });

  testWidgets(
      'ranch nav badge falls back to the active total on legacy summaries',
      (tester) async {
    await tester.pumpWidget(_wrap(RanchAlertSummary.fromJson(const {
      'active': {
        'total': 9,
        'unread': 9,
        'critical': 2,
        'warning': 7,
        'info': 0,
        'byGroup': {'fence': 0, 'health': 0, 'device': 9, 'presence': 0},
        'byGroupUnread': {'fence': 0, 'health': 0, 'device': 9, 'presence': 0},
      },
      'resolved': 3,
    })));
    await tester.pumpAndSettle();

    expect(
      find.text('9'),
      findsOneWidget,
      reason: 'without needsOnSite fields the badge degrades to the '
          'active total (9)',
    );
  });

  testWidgets('ranch nav badge is hidden when current alerts are zero',
      (tester) async {
    await tester.pumpWidget(_wrap(const RanchAlertSummary(
      activeTotal: 0,
      unread: 0,
      critical: 0,
      warning: 0,
      info: 0,
      byGroup: GroupCounts(),
      byGroupUnread: GroupCounts(),
      resolved: 5,
    )));
    await tester.pumpAndSettle();

    // Zero stays hidden (existing _NavButton behavior, badge > 0 only).
    expect(find.text('0'), findsNothing);
  });
}
