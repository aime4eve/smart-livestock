import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';

import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/widgets/resource_not_found_view.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// GitLab #60 companion: the friendly 404 view shows localized copy and
/// its only action routes back to the ranch home.
void main() {
  testWidgets('renders l10n copy and the button routes back to /ranch',
      (tester) async {
    final router = GoRouter(
      initialLocation: '/livestock/42',
      routes: [
        GoRoute(
          path: '/livestock/:id',
          builder: (_, __) =>
              const Scaffold(body: ResourceNotFoundView()),
        ),
        GoRoute(
          path: AppRoute.ranch.path,
          builder: (_, __) =>
              const Scaffold(body: Center(child: Text('page-ranch'))),
        ),
      ],
    );
    await tester.pumpWidget(MaterialApp.router(
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      routerConfig: router,
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('resource-not-found-view')), findsOneWidget);
    expect(find.text('该记录不在当前牧场或已被删除'), findsOneWidget);
    expect(find.text('可切换到该记录所在的牧场后再试'), findsOneWidget);
    expect(find.text('返回牧场'), findsOneWidget);

    await tester.tap(find.byKey(const Key('resource-not-found-back')));
    await tester.pumpAndSettle();

    expect(find.text('page-ranch'), findsOneWidget);
  });
}
