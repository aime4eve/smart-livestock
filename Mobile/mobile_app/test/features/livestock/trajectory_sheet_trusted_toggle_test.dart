import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/models/view_state.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_state.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/fence_controller.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/widgets/trajectory_sheet.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// GitLab issue #29: the trajectory sheet must draw the TRUSTED polyline by
/// default — a drift fix (marked untrusted by the backend) never enters the
/// main Polyline point set, the distance card re-measures from the same
/// display set, and the trusted/raw toggle chip switches both back to the
/// full raw sequence.
///
/// Pump discipline: the sheet contains a repeating pulse animation, so
/// pumpAndSettle would hang — fixed short pumps only. Data comes through the
/// [showTrajectorySheet] debugGpsItems seam; the tile provider comes through
/// the debugTileProviderOverride seam (no network, no timers).
void main() {
  // Fixed ascending sequence near the issue #24 device area:
  // P1 → P2 walk, P3 = 500 m east drift (untrusted), P4 lands back, P5 walks.
  const driftLatLng = LatLng(28.246910, 112.857280);
  final items = <Map<String, dynamic>>[
    {
      'id': 1,
      'latitude': 28.246370,
      'longitude': 112.852180,
      'recordedAt': '2026-11-28T08:00:00Z',
      'trusted': true,
    },
    {
      'id': 2,
      'latitude': 28.246910,
      'longitude': 112.852180,
      'recordedAt': '2026-11-28T08:30:00Z',
      'trusted': true,
    },
    {
      'id': 3,
      'latitude': 28.246910,
      'longitude': 112.857280,
      'recordedAt': '2026-11-28T09:00:00Z',
      'trusted': false,
      'untrustedReason': 'SINGLE_STEP_JUMP',
    },
    {
      'id': 4,
      'latitude': 28.247450,
      'longitude': 112.852180,
      'recordedAt': '2026-11-28T09:30:00Z',
      'trusted': true,
    },
    {
      'id': 5,
      'latitude': 28.247990,
      'longitude': 112.852180,
      'recordedAt': '2026-11-28T10:00:00Z',
      'trusted': true,
    },
  ];

  setUp(() {
    debugTileProviderOverride = SmartTileProvider(
      mbtilesProviders: const [],
      // Unroutable loopback: tile loads fail fast locally — the test must
      // never touch the network (CI discipline).
      onlineUrl: 'http://127.0.0.1:1/{z}/{x}/{y}.png',
      // WGS-84 source: no GCJ-02 transform in this test, so drawn points
      // compare 1:1 with the fixture coordinates.
      onlineIsGcj02: false,
    );
  });

  tearDown(() {
    debugTileProviderOverride = null;
  });

  Future<void> pumpSheet(WidgetTester tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          fenceControllerProvider.overrideWith(() => _FakeFenceController()),
          farmSwitcherControllerProvider
              .overrideWith(() => _FakeFarmSwitcherController()),
        ],
        child: MaterialApp(
          locale: const Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: Scaffold(
            body: Center(
              child: Builder(
                builder: (ctx) => ElevatedButton(
                  onPressed: () =>
                      showTrajectorySheet(ctx, '42', debugGpsItems: items),
                  child: const Text('open-sheet'),
                ),
              ),
            ),
          ),
        ),
      ),
    );
    await tester.tap(find.text('open-sheet'));
    // Fixed pumps, no pumpAndSettle: the pulse marker repeats forever.
    await tester.pump(const Duration(milliseconds: 400));
    await tester.pump(const Duration(milliseconds: 200));
    await tester.pump(const Duration(milliseconds: 200));
  }

  /// Every point drawn by every Polyline on the map (flutter_map 8: a
  /// Polyline is plain data — read it off its PolylineLayer widget).
  Iterable<LatLng> drawnPoints(WidgetTester tester) => tester
      .widgetList<PolylineLayer>(find.byType(PolylineLayer))
      .expand((layer) => layer.polylines)
      .expand((p) => p.points);

  testWidgets('trusted mode hides the drift point from polylines',
      (tester) async {
    await pumpSheet(tester);

    // Default mode chip announces 可信轨迹.
    expect(find.text('可信轨迹'), findsOneWidget);
    // No spike: the untrusted drift fix is in NO polyline point set.
    expect(
      drawnPoints(tester).where((p) => p == driftLatLng),
      isEmpty,
    );
    // The trusted walk IS drawn (its four trusted fixes are).
    expect(
      drawnPoints(tester),
      containsAll(const [
        LatLng(28.246370, 112.852180),
        LatLng(28.247990, 112.852180),
      ]),
    );
    // Stats come from the same display set: 3 trusted segments ≈ 0.18 km,
    // 4 of 5 points shown.
    expect(find.text('0.18 km'), findsOneWidget);
    expect(find.text('4/5'), findsOneWidget);
  });

  testWidgets('raw mode draws the drift spike and re-measures distance',
      (tester) async {
    await pumpSheet(tester);

    await tester.tap(find.text('可信轨迹'));
    await tester.pump(const Duration(milliseconds: 200));

    // Chip flipped to 原始轨迹; the raw sequence includes the drift fix.
    expect(find.text('原始轨迹'), findsOneWidget);
    expect(drawnPoints(tester), contains(driftLatLng));
    // Distance card re-measures from the raw set: +500 m out and ~504 m
    // back ≈ 1.12 km, 5 of 5 points.
    expect(find.text('1.12 km'), findsOneWidget);
    expect(find.text('5/5'), findsOneWidget);
  });
}

class _FakeFenceController extends FenceController {
  @override
  FenceState build() =>
      const FenceState(fences: [], viewState: ViewState.empty);
}

/// Farm with a registered center near the fixture coordinates: the transform
/// decision anchors at the farm center (issue #39 pattern) instead of
/// probing the first trajectory fix (issue #29). WGS-84 source → no transform.
class _FakeFarmSwitcherController extends FarmSwitcherController {
  @override
  FarmSwitcherState build() {
    super.build();
    return const FarmSwitcherState(
      farms: [
        FarmInfo(id: '1', name: 'Demo 牧场', latitude: 28.2464, longitude: 112.8522),
      ],
      activeFarmId: '1',
    );
  }
}
