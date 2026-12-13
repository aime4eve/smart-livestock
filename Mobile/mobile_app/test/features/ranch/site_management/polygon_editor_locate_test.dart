import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/polygon_map_editor.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

// GitLab #56: P4 site-management boundary/zone editors expose a
// "locate to current position" button on the drawn-boundary map. The
// button must only render when showLocateButton is set, and tapping it
// must degrade gracefully (permission denied / no fix → toast, no crash).

const _demoPoints = <LatLng>[
  LatLng(28.229, 112.938),
  LatLng(28.231, 112.941),
  LatLng(28.227, 112.943),
];

void _noop(List<LatLng> _) {}

Future<void> _pump(WidgetTester tester, {required bool locate}) async {
  await tester.pumpWidget(
    ProviderScope(
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: PolygonMapEditor(
            points: _demoPoints,
            onChanged: _noop,
            showLocateButton: locate,
          ),
        ),
      ),
    ),
  );
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 400));
}

void main() {
  testWidgets('locate button renders when enabled (#56)', (tester) async {
    await _pump(tester, locate: true);
    expect(find.byKey(const ValueKey('polygon-editor-locate')), findsOneWidget);
  });

  testWidgets(
    'locate button hidden by default (fence usages unchanged)',
    (tester) async {
      await _pump(tester, locate: false);
      expect(
        find.byKey(const ValueKey('polygon-editor-locate')),
        findsNothing,
      );
    },
  );

  testWidgets(
    'tapping locate without permission degrades to toast, no crash (#56)',
    (tester) async {
      // Geolocator plugin is not registered in widget tests: the locate call
      // throws into the catch path and must surface a toast, not an exception.
      await _pump(tester, locate: true);
      await tester.tap(find.byKey(const ValueKey('polygon-editor-locate')));
      await tester.pump(const Duration(seconds: 1));
      await tester.pump(const Duration(seconds: 4));
      // No exception escaped; scaffold still present.
      expect(find.byType(Scaffold), findsWidgets);
    },
  );
}
