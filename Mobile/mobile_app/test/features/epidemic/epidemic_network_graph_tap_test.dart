// Widget test for the chain-tab contact graph tap-to-detail (issue #86).
//
// Regression guard for the coordinate-space fix: the hit-test must lay nodes
// out with the SAME size the painter draws with (graph box minus its 1px
// border), not an outer ancestor box. Taps the SOURCE node at its computed
// bubble center and asserts the livestock detail route is pushed.
//
// Chinese text assertions require the explicit zh locale (known project
// pitfall), matching the estrus/tenant page test precedents.

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/core/models/health_models.dart';
import 'package:hkt_livestock_agentic/features/pages/epidemic_workbench_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

EpidemicNetworkData _network() => const EpidemicNetworkData(
      sourceLivestockId: 'SRC-1',
      maxDepth: 1,
      nodes: [
        EpidemicGraphNode(
          livestockId: 'SRC-1',
          livestockCode: 'ST-21',
          kind: 'SOURCE',
        ),
        EpidemicGraphNode(
          livestockId: 'CT-2',
          livestockCode: 'ST-30',
          kind: 'CONTACT',
        ),
      ],
      edges: [
        EpidemicGraphEdge(
          edgeId: 'e1',
          fromLivestockId: 'SRC-1',
          toLivestockId: 'CT-2',
          eventId: 1,
          depth: 1,
          riskScore: 80,
          riskLevel: 'HIGH',
        ),
      ],
      paths: [],
    );

GoRouter _router() => GoRouter(
      initialLocation: '/epidemic',
      routes: [
        GoRoute(
          path: '/epidemic',
          // Center gives the graph loose constraints like the real scroll
          // view does — tight full-screen constraints would override its
          // fixed 250px height and skew the coordinate-space assertion.
          builder: (context, state) => Center(
            child: EpidemicNetworkGraph(
              key: const Key('graph-under-test'),
              network: _network(),
            ),
          ),
        ),
        GoRoute(
          path: '/livestock/:id',
          builder: (context, state) =>
              Text('detail:${state.pathParameters['id']}'),
        ),
      ],
    );

Future<void> _pumpGraph(WidgetTester tester) async {
  final router = _router();
  await tester.pumpWidget(
    MaterialApp.router(
      routerConfig: router,
      localizationsDelegates: const [
        AppLocalizations.delegate,
        GlobalMaterialLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
      ],
      supportedLocales: const [Locale('zh')],
      locale: const Locale('zh'),
    ),
  );
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('tap on the source bubble center pushes livestock detail',
      (tester) async {
    await _pumpGraph(tester);

    final graphRect = tester.getRect(
      find.byKey(const Key('epidemic-network-graph')),
    );
    // The source node sits at the graph center — the exact position
    // _networkNodePositions computes with the painter-shared graph size.
    final center = graphRect.center;
    await tester.tapAt(center);
    await tester.pumpAndSettle();

    expect(find.text('detail:SRC-1'), findsOneWidget);
  });

  testWidgets('tap far from any bubble does not navigate', (tester) async {
    await _pumpGraph(tester);

    final graphRect = tester.getRect(
      find.byKey(const Key('epidemic-network-graph')),
    );
    // Top-left corner is outside the 30px hit radius of both nodes.
    await tester.tapAt(graphRect.topLeft + const Offset(4, 4));
    await tester.pumpAndSettle();

    expect(find.textContaining('detail:'), findsNothing);
  });
}
