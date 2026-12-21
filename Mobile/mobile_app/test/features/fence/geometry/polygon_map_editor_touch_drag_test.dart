import 'package:flutter/gestures.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/polygon_map_editor.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

// GitLab #134 symptom 2: on touch devices, dragging a vertex inside
// PolygonMapEditor did nothing but pan the map. flutter_map's
// MapInteractiveViewer registers its ScaleGestureRecognizer as the gesture
// arena team captain, so on touch (18 px slop) the map scale recogniser
// declares first and the vertex PanGestureRecognizer is rejected; with a
// mouse (~1 px precise slop) the vertex pan declares first and wins. These
// tests pin both input kinds plus the tap-to-select path around the
// Listener-based interaction-flags reclaim (see _onVertexPressDown in
// polygon_map_editor.dart).

const _demoPoints = <LatLng>[
  LatLng(28.229, 112.938),
  LatLng(28.231, 112.941),
  LatLng(28.227, 112.943),
];

const _selectedColor = Color(0xFF123456);

void main() {
  setUp(() {
    // Unroutable loopback tiles — the test must never touch the network, and
    // onlineIsGcj02=false keeps the editor's WGS-84 in/out transform identity
    // (calibration/trajectory-sheet map-test precedent).
    debugTileProviderOverride = SmartTileProvider(
      mbtilesProviders: const [],
      onlineUrl: 'http://127.0.0.1:1/{z}/{x}/{y}.png',
      onlineIsGcj02: false,
    );
  });

  tearDown(() {
    debugTileProviderOverride = null;
  });

  Future<List<List<LatLng>>> pumpEditor(WidgetTester tester) async {
    final captured = <List<LatLng>>[];
    await tester.pumpWidget(
      ProviderScope(
        child: MaterialApp(
          locale: const Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: Scaffold(
            body: PolygonMapEditor(
              points: _demoPoints,
              onChanged: captured.add,
              selectedVertexColor: _selectedColor,
            ),
          ),
        ),
      ),
    );
    // Post-frame bounds fit (_fit) runs one frame after mount.
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));
    return captured;
  }

  Future<void> dragVertex(WidgetTester tester, PointerDeviceKind kind) async {
    final vertex = find.byKey(const ValueKey('polygon-vertex-0'));
    expect(vertex, findsOneWidget);
    final gesture = await tester.startGesture(
      tester.getCenter(vertex),
      kind: kind,
    );
    // One frame for the press to reclaim the map's interaction flags before
    // the pointer travels past the touch slop (the fix's reclaim window).
    await tester.pump();
    // Small steps, like a real finger: the map's axis drag recognisers
    // declare at kTouchSlop (18 px) while the vertex pan only declares at
    // kPanSlop (36 px). A single jump past both thresholds lets the vertex
    // pan win by hit-path dispatch order and masks the arena race, so the
    // sequence must cross 18 px on its own event first.
    for (var i = 0; i < 3; i++) {
      await gesture.moveBy(const Offset(8, 0));
      await tester.pump();
    }
    await gesture.moveBy(const Offset(8, 0));
    await tester.pump();
    await gesture.moveBy(const Offset(10, 0));
    await tester.pump();
    // Once past kPanSlop the vertex pan owns the gesture; keep moving so
    // onPanUpdate fires and the editor emits onChanged before the pointer
    // goes up.
    await gesture.moveBy(const Offset(12, 0));
    await tester.pump();
    await gesture.moveBy(const Offset(12, 0));
    await tester.pump();
    await gesture.up();
    await tester.pump();
  }

  bool firstVertexMoved(List<List<LatLng>> emissions) {
    if (emissions.isEmpty) return false;
    final first = emissions.last.first;
    return (first.latitude - _demoPoints.first.latitude).abs() > 1e-7 ||
        (first.longitude - _demoPoints.first.longitude).abs() > 1e-7;
  }

  testWidgets(
    'touch drag on a vertex moves it and emits onChanged (#134 symptom 2)',
    (tester) async {
      final captured = await pumpEditor(tester);
      await dragVertex(tester, PointerDeviceKind.touch);
      expect(
        captured,
        isNotEmpty,
        reason:
            'touch drag on a vertex must emit onChanged '
            '(the map may not swallow the drag)',
      );
      expect(
        firstVertexMoved(captured),
        isTrue,
        reason: 'the dragged vertex (index 0) must change coordinates',
      );
    },
  );

  testWidgets(
    'mouse drag on a vertex moves it and emits onChanged (unchanged path)',
    (tester) async {
      final captured = await pumpEditor(tester);
      await dragVertex(tester, PointerDeviceKind.mouse);
      expect(captured, isNotEmpty);
      expect(firstVertexMoved(captured), isTrue);
    },
  );

  testWidgets('tap on a vertex selects it without emitting onChanged', (
    tester,
  ) async {
    final captured = await pumpEditor(tester);
    await tester.tap(find.byKey(const ValueKey('polygon-vertex-0')));
    await tester.pump();
    final selectedDot = find.byWidgetPredicate(
      (w) =>
          w is Container &&
          w.decoration is BoxDecoration &&
          (w.decoration as BoxDecoration).color == _selectedColor,
    );
    expect(selectedDot, findsOneWidget);
    expect(captured, isEmpty, reason: 'tap only selects, never edits');
  });
}
