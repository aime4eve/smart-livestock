import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/site_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/widgets/site_cards.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Plan T9 / GitLab #34: the site card "告警 {n}" pill (rendered on the site
/// management page) gains a trailing chevron and taps through to the alert
/// center filtered by fence assets. It only exists when n > 0.

SiteSummary _site(int activeAlertCount) => SiteSummary(
      id: '1',
      name: '主放牧区',
      active: true,
      boundaryAreaHectares: 2.4,
      zoneCount: 2,
      participatingZoneCount: 1,
      livestockCount: 12,
      activeAlertCount: activeAlertCount,
      hasAdjacency: false,
    );

GoRouter _routerThatCaptures(List<String> pushed, Widget child) {
  return GoRouter(
    initialLocation: '/sites',
    routes: [
      GoRoute(
        path: '/sites',
        builder: (_, __) => Scaffold(body: SingleChildScrollView(child: child)),
      ),
      GoRoute(
        path: '/alerts',
        builder: (_, state) {
          pushed.add(state.uri.toString());
          return const Text('alerts-target');
        },
      ),
    ],
  );
}

Widget _app(GoRouter router) => MaterialApp.router(
      routerConfig: router,
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
    );

void main() {
  testWidgets('alerts pill with n>0 is tappable, carries a trailing chevron '
      'and routes to the fence-filtered alert center', (tester) async {
    tester.view.physicalSize = const Size(390, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final pushed = <String>[];
    final router = _routerThatCaptures(
      pushed,
      SiteSummaryCard(summary: _site(4)),
    );
    await tester.pumpWidget(_app(router));

    // The localized pill with the count.
    expect(find.text('告警 4'), findsOneWidget);
    // The trailing chevron sits next to the pill text.
    expect(find.text('›'), findsOneWidget);

    await tester.tap(find.text('告警 4'));
    await tester.pumpAndSettle();

    expect(pushed, hasLength(1));
    expect(
      pushed.single.startsWith('/alerts?asset=fence&source=fence'),
      isTrue,
      reason: 'pill must open the alert center filtered by fence assets, got '
          '${pushed.single}',
    );
  });

  testWidgets('alerts pill is not rendered at all when the count is zero',
      (tester) async {
    tester.view.physicalSize = const Size(390, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final pushed = <String>[];
    final router = _routerThatCaptures(
      pushed,
      SiteSummaryCard(summary: _site(0)),
    );
    await tester.pumpWidget(_app(router));

    expect(find.text('告警 0'), findsNothing);
    expect(find.text('›'), findsNothing);
    expect(pushed, isEmpty);
  });
}
