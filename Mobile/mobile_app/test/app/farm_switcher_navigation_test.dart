import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';

import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_widget.dart';

/// Two farms so the switcher renders at all.
class _FakeFarmSwitcherController extends FarmSwitcherController {
  @override
  FarmSwitcherState build() => const FarmSwitcherState(
        farms: [
          FarmInfo(id: 'F1', name: 'Farm One'),
          FarmInfo(id: 'F2', name: 'Farm Two'),
        ],
        activeFarmId: 'F1',
      );
}

/// The persisted activeFarmId ('F9') is no longer in the farm list, so the
/// dropdown falls back to showing farms.first. Records switchFarm calls so
/// the self-healing pick can be asserted.
class _RecordingFarmSwitcherController extends FarmSwitcherController {
  final List<String> switchCalls = [];

  @override
  FarmSwitcherState build() => const FarmSwitcherState(
        farms: [
          FarmInfo(id: 'F1', name: 'Farm One'),
          FarmInfo(id: 'F2', name: 'Farm Two'),
        ],
        activeFarmId: 'F9',
      );

  @override
  void switchFarm(String farmId) {
    switchCalls.add(farmId);
  }
}

class _StaticPage extends StatelessWidget {
  const _StaticPage(this.label);

  final String label;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(actions: const [FarmSwitcher()]),
      body: Center(child: Text(label, key: Key(label))),
    );
  }
}

GoRouter _router({required String initial}) => GoRouter(
      initialLocation: initial,
      routes: [
        GoRoute(
          path: AppRoute.ranch.path,
          builder: (_, __) => const _StaticPage('page-ranch'),
        ),
        GoRoute(
          path: '/livestock/:id',
          builder: (_, __) => const _StaticPage('page-livestock-detail'),
        ),
        GoRoute(
          path: '/devices',
          builder: (_, __) => const _StaticPage('page-devices'),
        ),
      ],
    );

/// GitLab #60 companion: after the back end starts 404ing resource ids from
/// another farm, switching farms on a resource-detail page must leave the
/// page for the ranch home; list pages stay put (they refetch instead).
void main() {
  Future<void> switchToFarmTwo(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('farm-switcher')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Farm Two').last);
    await tester.pumpAndSettle();
  }

  testWidgets('switching farms on a resource-detail route lands on /ranch',
      (tester) async {
    final router = _router(initial: '/livestock/42');
    await tester.pumpWidget(
      ProviderScope(
        overrides: [farmSwitcherControllerProvider.overrideWith(
          _FakeFarmSwitcherController.new,
        )],
        child: MaterialApp.router(routerConfig: router),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('page-livestock-detail'), findsOneWidget);

    await switchToFarmTwo(tester);

    expect(find.text('page-ranch'), findsOneWidget);
    expect(find.text('page-livestock-detail'), findsNothing);
  });

  testWidgets('switching farms on a list route keeps the page',
      (tester) async {
    final router = _router(initial: '/devices');
    await tester.pumpWidget(
      ProviderScope(
        overrides: [farmSwitcherControllerProvider.overrideWith(
          _FakeFarmSwitcherController.new,
        )],
        child: MaterialApp.router(routerConfig: router),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('page-devices'), findsOneWidget);

    await switchToFarmTwo(tester);

    expect(find.text('page-devices'), findsOneWidget);
    expect(find.text('page-ranch'), findsNothing);
  });

  testWidgets('picking the already-active farm does not navigate',
      (tester) async {
    final router = _router(initial: '/livestock/42');
    await tester.pumpWidget(
      ProviderScope(
        overrides: [farmSwitcherControllerProvider.overrideWith(
          _FakeFarmSwitcherController.new,
        )],
        child: MaterialApp.router(routerConfig: router),
      ),
    );
    await tester.pumpAndSettle();

    // Select the currently active farm (Farm One) from the menu.
    await tester.tap(find.byKey(const Key('farm-switcher')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Farm One').last);
    await tester.pumpAndSettle();

    expect(find.text('page-livestock-detail'), findsOneWidget);
    expect(find.text('page-ranch'), findsNothing);
  });

  // The persisted activeFarmId ('F9') was dropped from the farm list: the
  // dropdown shows the farms.first fallback (F1). Picking that shown farm
  // must STILL call switchFarm — a guard against the fallback value would
  // swallow the pick and leave every request on the stale farm (#60).
  testWidgets('stale persisted farm id: picking the shown farm switches',
      (tester) async {
    final controller = _RecordingFarmSwitcherController();
    final router = _router(initial: '/devices');
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          farmSwitcherControllerProvider.overrideWith(() => controller),
        ],
        child: MaterialApp.router(routerConfig: router),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('page-devices'), findsOneWidget);

    await tester.tap(find.byKey(const Key('farm-switcher')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Farm One').last);
    await tester.pumpAndSettle();

    expect(controller.switchCalls, ['F1']);
    expect(find.text('page-devices'), findsOneWidget);
  });
}
