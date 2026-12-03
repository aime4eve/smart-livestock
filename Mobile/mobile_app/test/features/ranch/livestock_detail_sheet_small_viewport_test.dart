import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_models.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/livestock_detail_sheet.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// dart:io HttpClient stub so NetworkImage widgets resolve to a 1x1 PNG
/// instead of throwing NetworkImageLoadException, which the flutter_test
/// zone counts as unexpected exceptions (same pattern as the fence source
/// card test).
final _transparentImage = base64Decode(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==',
);

class _ImageHttpOverrides extends HttpOverrides {
  @override
  HttpClient createHttpClient(SecurityContext? context) => _ImageHttpClient();
}

class _ImageHttpClient extends Fake implements HttpClient {
  @override
  Future<HttpClientRequest> getUrl(Uri url) async => _ImageHttpRequest();
  @override
  void close({bool force = false}) {}
}

class _ImageHttpRequest extends Fake implements HttpClientRequest {
  @override
  final HttpHeaders headers = _ImageHttpHeaders();
  @override
  Future<HttpClientResponse> close() async => _ImageHttpResponse();
}

class _ImageHttpHeaders extends Fake implements HttpHeaders {
  @override
  void add(String name, Object value, {bool preserveHeaderCase = false}) {}
  @override
  void set(String name, Object value, {bool preserveHeaderCase = false}) {}
}

class _ImageHttpResponse extends Fake implements HttpClientResponse {
  @override
  int get statusCode => 200;
  @override
  int get contentLength => _transparentImage.length;
  @override
  bool get isRedirect => false;
  @override
  List<RedirectInfo> get redirects => const [];
  @override
  HttpClientResponseCompressionState get compressionState =>
      HttpClientResponseCompressionState.notCompressed;
  @override
  StreamSubscription<List<int>> listen(
    void Function(List<int> event)? onData, {
    Function? onError,
    void Function()? onDone,
    bool? cancelOnError,
  }) => Stream<List<int>>.value(_transparentImage).listen(
    onData,
    onError: onError,
    onDone: onDone,
    cancelOnError: cancelOnError,
  );
}

/// Skips the polling/transport machinery (periodic timer + websocket) which
/// would hang the fake-async widget-test zone.
class _BreachSignalSyncController extends SignalSyncController {
  @override
  SignalSyncState build() => SignalSyncState(
    farmId: 'F1',
    mapLoaded: true,
    livestockSignals: {
      'L1': const LivestockSignal(
        livestockId: 'L1',
        livestockCode: 'NLN-001',
        revision: 1,
        health: HealthSignal(
          status: 'CRITICAL',
          activeAlertTypes: ['FENCE_BREACH'],
        ),
        ai: AiSignal(status: 'NONE'),
        fence: FenceSignal(status: 'BREACH'),
        presence: PresenceSignal(status: 'NORMAL'),
        device: DeviceSignal(status: 'NORMAL'),
        alerts: AlertSummarySignal(activeCount: 12, unreadCount: 12),
      ),
    },
    positions: {
      'L1': PositionSignal(
        livestockId: 'L1',
        revision: 1,
        latitude: 28.0,
        longitude: 112.0,
        recordedAt: DateTime.utc(2026, 11, 20, 8),
        ageSeconds: 5,
        freshness: SignalFreshness.fresh,
        source: 'LIVE',
      ),
    },
  );
}

class _FakeRanchController extends RanchController {
  _FakeRanchController(this._overview);
  final RanchOverview _overview;

  @override
  Future<RanchOverview> build() async => _overview;
}

/// Issue #37 regression fixture: one outside-fence (and health-critical)
/// animal carrying 12 active WARNING alerts, so the related-alerts list in
/// the detail sheet overflows its bounded area on a small phone.
RanchOverview _overview() {
  final alerts = List<RanchAlertData>.generate(
    12,
    (i) => RanchAlertData(
      id: 'AL-${i + 1}',
      type: 'FENCE_BREACH',
      severity: 'WARNING',
      status: 'ACTIVE',
      // Fixed data strings (not i18n): assertions anchor on these messages.
      message: 'FENCE-ALERT-${(i + 1).toString().padLeft(2, '0')}',
      livestockId: 'L1',
      occurredAt: '2026-11-20T08:00:00Z',
    ),
  );
  return RanchOverview(
    overallStats: const RanchOverviewStats(
      totalLivestock: 1,
      healthyRate: 0.0,
      alertCount: 12,
      criticalCount: 1,
      deviceOnlineRate: 1.0,
      inFenceRate: 0.0,
    ),
    sceneSummary: RanchSceneSummary.fromJson(null),
    pendingTasks: const [],
    fences: const [],
    livestockMarkers: const [
      RanchLivestockMarker(
        livestockId: 'L1',
        livestockCode: 'NLN-001',
        latitude: 28.0,
        longitude: 112.0,
        healthStatus: 'CRITICAL',
        primaryAlert: 'FENCE_BREACH',
      ),
    ],
    alerts: alerts,
    fenceAlertSummary: const {},
    healthAlertSummary: const {},
    fenceZones: const [],
  );
}

/// Minimal marker shared by the sheet-only pumps.
const _sheetMarker = RanchLivestockMarker(
  livestockId: 'L1',
  livestockCode: 'NLN-001',
  latitude: 28.0,
  longitude: 112.0,
  healthStatus: 'NORMAL',
  primaryAlert: '',
);

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId('F1');
    HttpOverrides.global = _ImageHttpOverrides();
  });
  tearDown(() {
    ApiClient.instance.setActiveFarmId(null);
    HttpOverrides.global = null;
  });

  http.Client catchAllClient() => MockClient(
    (req) async => http.Response(
      jsonEncode({'code': 'OK', 'data': const {}}),
      200,
      headers: {'content-type': 'application/json; charset=utf-8'},
    ),
  );

  /// Issue #37 reproduces on small phones; the default test surface is too
  /// large to hit the sheet height cap. 430x600 is the shortest supported
  /// phone viewport, so it is the worst case for the sheet's 0.82 cap.
  const smallPhone = Size(375, 667);
  const shortPhone = Size(430, 600);

  Future<void> pumpRanchPageSmallPhone(
    WidgetTester tester, {
    Size viewport = smallPhone,
  }) async {
    tester.view.physicalSize = viewport;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await http.runWithClient(() async {
      await tester.pumpWidget(
        ProviderScope(
          overrides: [
            initialSessionProvider.overrideWithValue(
              const AppSession.authenticated(
                role: UserRole.owner,
                accessToken: 'test-token',
                activeFarmId: 'F1',
              ),
            ),
            ranchControllerProvider.overrideWith(
              () => _FakeRanchController(_overview()),
            ),
            signalSyncControllerProvider.overrideWith(
              _BreachSignalSyncController.new,
            ),
          ],
          child: const MaterialApp(
            locale: Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: RanchPage(),
          ),
        ),
      );
      // Bounded pumps only: the page runs repeat animations / periodic
      // timers, so pumpAndSettle would time out.
      for (var i = 0; i < 8; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
    }, catchAllClient);
  }

  Future<void> pumpFrames(WidgetTester tester) async {
    for (var i = 0; i < 6; i++) {
      await tester.pump(const Duration(milliseconds: 100));
    }
  }

  /// Pumps the sheet on its own so the zero-related-alert layout can be
  /// asserted without going through the outside-fence journey (which always
  /// carries alerts).
  Future<void> pumpSheetDirect(
    WidgetTester tester, {
    Size viewport = smallPhone,
    List<RanchAlertData> alerts = const [],
  }) async {
    tester.view.physicalSize = viewport;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    const marker = _sheetMarker;
    await http.runWithClient(() async {
      await tester.pumpWidget(
        ProviderScope(
          overrides: [
            initialSessionProvider.overrideWithValue(
              const AppSession.authenticated(
                role: UserRole.owner,
                accessToken: 'test-token',
                activeFarmId: 'F1',
              ),
            ),
          ],
          child: MaterialApp(
            locale: const Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: Scaffold(
              body: Align(
                alignment: Alignment.bottomCenter,
                child: LivestockDetailSheet(
                  marker: marker,
                  relatedAlerts: alerts,
                ),
              ),
            ),
          ),
        ),
      );
      await pumpFrames(tester);
    }, catchAllClient);
  }

  /// Pumps the sheet inside a real modal bottom-sheet route so the
  /// handle-row close button's `Navigator.pop` has a route to pop.
  /// [pumpSheetDirect] mounts the sheet below a plain Scaffold, where there
  /// is nothing to pop, so it cannot cover the close-button journey.
  Future<void> pumpSheetInRoute(
    WidgetTester tester, {
    Size viewport = smallPhone,
    List<RanchAlertData> alerts = const [],
  }) async {
    tester.view.physicalSize = viewport;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await http.runWithClient(() async {
      await tester.pumpWidget(
        ProviderScope(
          overrides: [
            initialSessionProvider.overrideWithValue(
              const AppSession.authenticated(
                role: UserRole.owner,
                accessToken: 'test-token',
                activeFarmId: 'F1',
              ),
            ),
          ],
          child: MaterialApp(
            locale: const Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: Builder(
              builder: (context) => Scaffold(
                body: Center(
                  child: TextButton(
                    onPressed: () {
                      showModalBottomSheet<void>(
                        context: context,
                        isScrollControlled: true,
                        backgroundColor: Colors.transparent,
                        builder: (_) =>
                            LivestockDetailSheet(marker: _sheetMarker, relatedAlerts: alerts),
                      );
                    },
                    child: const Text('open-sheet'),
                  ),
                ),
              ),
            ),
          ),
        ),
      );
      await tester.tap(find.text('open-sheet'));
      await pumpFrames(tester);
    }, catchAllClient);
  }

  for (final viewport in const [smallPhone, shortPhone]) {
    final viewportLabel =
        '${viewport.width.toInt()}x${viewport.height.toInt()}';

    testWidgets(
      'issue #37: outside-fence row opens the detail sheet with a bounded, '
      'gesture-reachable related-alerts list on a $viewportLabel phone',
      (tester) async {
        await pumpRanchPageSmallPhone(tester, viewport: viewport);
        expect(tester.takeException(), isNull);

        // 「需要处理」hero chips live inside the overview tab scroll area.
        final outsideChip = find.text('1 头越栏').last;
        await tester.ensureVisible(outsideChip);
        await pumpFrames(tester);
        await tester.tap(outsideChip);
        await pumpFrames(tester);

        // The outside-fence sheet itself must not overflow and its action button
        // must stay reachable on the small viewport.
        expect(tester.takeException(), isNull);
        final outsideAction = find.text('查看围栏状态');
        expect(outsideAction.hitTestable(), findsOneWidget);

        // Open the livestock detail sheet from the outside-fence row (the exact
        // journey from the issue: 需要处理 → 越栏牲畜 → 详情).
        final row = find.descendant(
          of: find.byType(BottomSheet),
          matching: find.text('NLN-001'),
        );
        expect(row, findsOneWidget);
        await tester.tap(row);
        await pumpFrames(tester);

        // No RenderFlex overflow anywhere in the stacked sheets.
        expect(tester.takeException(), isNull);
        final sheetFinder = find.byType(LivestockDetailSheet);
        expect(sheetFinder, findsOneWidget);

        // The sheet body must answer drag gestures and reveal the last related
        // alert. The old layout pinned the cards and the alerts list into two
        // competing scroll areas, so the tail alert was unreachable.
        final bodyScroll = find.descendant(
          of: sheetFinder,
          matching: find.byType(SingleChildScrollView),
        );
        expect(bodyScroll, findsOneWidget);
        await tester.drag(bodyScroll, const Offset(0, -240));
        await pumpFrames(tester);
        await tester.drag(bodyScroll, const Offset(0, -240));
        await pumpFrames(tester);
        expect(tester.takeException(), isNull);
        expect(find.text('FENCE-ALERT-12').hitTestable(), findsOneWidget);
      },
    );

    testWidgets(
      'issue #37: the sheet body itself scrolls tall content into reach on a '
      '$viewportLabel phone',
      (tester) async {
        await pumpRanchPageSmallPhone(tester, viewport: viewport);
        expect(tester.takeException(), isNull);

        final outsideChip = find.text('1 头越栏').last;
        await tester.ensureVisible(outsideChip);
        await pumpFrames(tester);
        await tester.tap(outsideChip);
        await pumpFrames(tester);

        final row = find.descendant(
          of: find.byType(BottomSheet),
          matching: find.text('NLN-001'),
        );
        expect(row, findsOneWidget);
        await tester.tap(row);
        await pumpFrames(tester);

        final sheetFinder = find.byType(LivestockDetailSheet);
        expect(sheetFinder, findsOneWidget);
        final bodyScroll = find.descendant(
          of: sheetFinder,
          matching: find.byType(SingleChildScrollView),
        );
        expect(bodyScroll, findsOneWidget);

        // The quick actions sit below the fold on this viewport. Scrolling the
        // body must move them up and keep them reachable in the new layout.
        final trajectory = find.text('查看轨迹');
        final before = tester.getTopLeft(trajectory).dy;
        await tester.drag(bodyScroll, const Offset(0, -180));
        await pumpFrames(tester);
        expect(tester.takeException(), isNull);
        expect(tester.getTopLeft(trajectory).dy, lessThan(before));
        expect(trajectory.hitTestable(), findsOneWidget);
      },
    );

    testWidgets(
      'issue #37: a $viewportLabel sheet without related alerts shows the '
      'existing cards and quick actions and no empty alerts block',
      (tester) async {
        await pumpSheetDirect(tester, viewport: viewport);
        expect(tester.takeException(), isNull);

        // Health header, stat cards, distance card, movement card and quick
        // actions all survive the zero-alert branch.
        expect(find.text('NLN-001'), findsOneWidget);
        expect(find.text('健康状态'), findsOneWidget);
        expect(find.text('最后定位'), findsOneWidget);
        expect(find.text('通讯距离'), findsOneWidget);
        expect(find.text('运动信息'), findsOneWidget);

        // No related-alert header, list, or trailing blank block.
        expect(find.textContaining('关联告警'), findsNothing);

        final bodyScroll = find.descendant(
          of: find.byType(LivestockDetailSheet),
          matching: find.byType(SingleChildScrollView),
        );
        expect(bodyScroll, findsOneWidget);
        await tester.drag(bodyScroll, const Offset(0, -400));
        await pumpFrames(tester);
        expect(tester.takeException(), isNull);
        final locate = find.text('地图定位');
        expect(locate.hitTestable(), findsOneWidget);
        // The quick-action row is the last block, so the sheet must end right
        // below it instead of leaving an empty alerts region.
        final sheetBottom = tester
            .getBottomLeft(find.byType(LivestockDetailSheet))
            .dy;
        expect(tester.getBottomLeft(locate).dy, greaterThan(sheetBottom - 30));
      },
    );
  }

  testWidgets(
    'the handle-row close button is hit-testable and pops the sheet route '
    'on a 375x667 phone',
    (tester) async {
      await pumpSheetInRoute(tester);
      expect(tester.takeException(), isNull);
      expect(find.byType(LivestockDetailSheet), findsOneWidget);

      // Regression: the handle Stack was only 11px tall (drag handle only),
      // so the Positioned close button (top 10, height 24) hung 13px below
      // the row and was clipped away. The button must be fully inside the
      // row for both painting and hit testing.
      final close = find.byIcon(Icons.close);
      expect(close, findsOneWidget);
      expect(close.hitTestable(), findsOneWidget);

      // The close button exposes the l10n.commonClose label (关闭) for
      // screen readers and tooltips.
      expect(find.byTooltip('关闭'), findsOneWidget);

      await tester.tap(close);
      await pumpFrames(tester);
      expect(tester.takeException(), isNull);

      // Tapping the close icon must actually reach the button and close
      // the sheet route.
      expect(find.byType(LivestockDetailSheet), findsNothing);
    },
  );

  testWidgets(
    'issue #37: the handle-row close button anchors to the sheet top-right '
    'corner on a 375x667 phone',
    (tester) async {
      await pumpSheetInRoute(tester);
      expect(tester.takeException(), isNull);
      expect(find.byType(LivestockDetailSheet), findsOneWidget);

      // The handle Stack shrink-wraps its non-positioned children (the 32px
      // drag handle), so without a stretched row `Positioned(right: 14)`
      // measures from the handle's right edge and the button lands near the
      // sheet center. The button must sit at the sheet's top-right corner:
      // its right edge 14px from the sheet's right edge (tolerance up to 24px
      // absorbs rounding) and its top edge 10px below the sheet's top edge
      // (tolerance up to 14px).
      final sheetRect = tester.getRect(find.byType(LivestockDetailSheet));
      final closeRect = tester.getRect(find.byIcon(Icons.close));
      final rightGap = sheetRect.right - closeRect.right;
      final topGap = closeRect.top - sheetRect.top;
      expect(rightGap, greaterThanOrEqualTo(14));
      expect(rightGap, lessThanOrEqualTo(24));
      expect(topGap, greaterThanOrEqualTo(10));
      expect(topGap, lessThanOrEqualTo(14));
    },
  );

  testWidgets(
    'issue #37: critical-livestock sheet keeps its action button reachable '
    'on a small phone',
    (tester) async {
      await pumpRanchPageSmallPhone(tester);
      expect(tester.takeException(), isNull);

      final criticalChip = find.text('1 只健康严重').last;
      await tester.ensureVisible(criticalChip);
      await pumpFrames(tester);
      await tester.tap(criticalChip);
      await pumpFrames(tester);

      expect(tester.takeException(), isNull);
      expect(find.text('健康严重牲畜'), findsOneWidget);
      expect(find.text('NLN-001').hitTestable(), findsWidgets);
      expect(find.text('查看健康告警记录').hitTestable(), findsOneWidget);
    },
  );
}
