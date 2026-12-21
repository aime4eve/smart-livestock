import 'package:flutter/gestures.dart';
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/geometry/polygon_map_editor.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

// GitLab #134 symptom 2 (v2 rework): on touch devices, dragging a vertex
// inside PolygonMapEditor did nothing but pan the map. !128 reclaimed the
// map's interaction flags on pointer-down, but the flip only lands on the
// NEXT frame, and QA proved (CDP touchStart + 12 touchMove) that a real
// touch stream can complete a whole gesture inside one frame — the map's
// scale recogniser still won the arena and panned. The v2 fix claims the
// pointer's arena at pointer-down inside the down dispatch itself
// (_VertexDragGestureRecognizer), so the map's recognisers are rejected
// before any move event exists, whatever the frame timing.
//
// Coverage rule from the QA lesson: the burst test below dispatches
// down → moves → up WITHOUT a single pump between them, reproducing the
// one-frame CDP scenario that the old frame-paced tests could not catch
// (tester.startGesture hands events to the gesture system synchronously;
// frames only happen on tester.pump, so a pump between steps masked the
// race). The per-move onChanged emissions double as the probe assertion:
// raw pointer moves are reaching the drag path and converting to map
// coordinates. Camera-parked assertions pin the "map must not pan" half.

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

  LatLng cameraCenter(WidgetTester tester) {
    final map = tester.widget<FlutterMap>(find.byType(FlutterMap));
    return map.mapController!.camera.center;
  }

  bool sameSpot(LatLng a, LatLng b) =>
      (a.latitude - b.latitude).abs() < 1e-9 &&
      (a.longitude - b.longitude).abs() < 1e-9;

  bool firstVertexMoved(List<List<LatLng>> emissions) {
    if (emissions.isEmpty) return false;
    final first = emissions.last.first;
    return (first.latitude - _demoPoints.first.latitude).abs() > 1e-7 ||
        (first.longitude - _demoPoints.first.longitude).abs() > 1e-7;
  }

  /// QA A5 one-frame burst: touchStart + 12 touchMoves of 8 px (96 px total,
  /// well past both the map's 18 px slop and the old 36 px pan slop) +
  /// touchEnd, all dispatched before any frame pump — the exact event shape
  /// of the CDP script that defeated the !128 fix.
  Future<void> burstDragVertex(
    WidgetTester tester,
    List<List<LatLng>> captured,
  ) async {
    final vertex = find.byKey(const ValueKey('polygon-vertex-0'));
    expect(vertex, findsOneWidget);
    final gesture = await tester.startGesture(
      tester.getCenter(vertex),
      kind: PointerDeviceKind.touch,
    );
    // No tester.pump() anywhere in this sequence on purpose: the whole
    // gesture must complete inside one frame, so no rebuild (flags flip,
    // IgnorePointer) can happen mid-gesture — only the pointer-down arena
    // claim can win it.
    for (var i = 0; i < 12; i++) {
      await gesture.moveBy(const Offset(8, 0));
    }
    await gesture.up();
    await tester.pump();
  }

  testWidgets(
    'touch burst drag (whole gesture in one frame) moves the vertex, emits '
    'onChanged per move, and leaves the camera parked (#134 A5 scenario)',
    (tester) async {
      final captured = await pumpEditor(tester);
      final centerBefore = cameraCenter(tester);

      await burstDragVertex(tester, captured);

      expect(
        captured.length,
        greaterThanOrEqualTo(3),
        reason:
            'raw pointer moves must reach the drag path and emit onChanged '
            'per move (probe for the routed PointerMoveEvents)',
      );
      expect(
        firstVertexMoved(captured),
        isTrue,
        reason: 'the dragged vertex (index 0) must change coordinates',
      );
      expect(
        sameSpot(cameraCenter(tester), centerBefore),
        isTrue,
        reason: 'the map must not pan while a vertex drag is live',
      );
    },
  );

  testWidgets(
    'frame-paced touch drag on a vertex moves it and emits onChanged',
    (tester) async {
      final captured = await pumpEditor(tester);
      final centerBefore = cameraCenter(tester);
      final vertex = find.byKey(const ValueKey('polygon-vertex-0'));
      expect(vertex, findsOneWidget);
      final gesture = await tester.startGesture(
        tester.getCenter(vertex),
        kind: PointerDeviceKind.touch,
      );
      // Frame between press and moves — a deliberate slow-finger stream.
      await tester.pump();
      for (var i = 0; i < 8; i++) {
        await gesture.moveBy(const Offset(8, 0));
        await tester.pump();
      }
      await gesture.up();
      await tester.pump();

      expect(
        captured,
        isNotEmpty,
        reason:
            'touch drag on a vertex must emit onChanged '
            '(the map may not swallow the drag)',
      );
      expect(firstVertexMoved(captured), isTrue);
      expect(
        sameSpot(cameraCenter(tester), centerBefore),
        isTrue,
        reason: 'the map must not pan while a vertex drag is live',
      );
    },
  );

  testWidgets(
    'mouse drag on a vertex moves it and emits onChanged (unchanged path)',
    (tester) async {
      final captured = await pumpEditor(tester);
      final vertex = find.byKey(const ValueKey('polygon-vertex-0'));
      expect(vertex, findsOneWidget);
      final gesture = await tester.startGesture(
        tester.getCenter(vertex),
        kind: PointerDeviceKind.mouse,
      );
      await tester.pump();
      for (var i = 0; i < 4; i++) {
        await gesture.moveBy(const Offset(8, 0));
        await tester.pump();
      }
      await gesture.up();
      await tester.pump();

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
