import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_summary_tile.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Plan T9 (M3): the presence entry row under the overview tiles renders
/// only when the presence group has current alerts, shows "出场 {n}" with
/// the localized sub label, and taps through to the alert center filtered
/// by the two presence types (RETURN_HOME, OUTLIER).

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
  }) =>
      Stream<List<int>>.value(_transparentImage).listen(
        onData,
        onError: onError,
        onDone: onDone,
        cancelOnError: cancelOnError,
      );
}

class _FakeSignalSyncController extends SignalSyncController {
  @override
  SignalSyncState build() => const SignalSyncState(
        farmId: 'F1',
        mapLoaded: true,
      );
}

class _FakeRanchController extends RanchController {
  _FakeRanchController([this.alerts = const []]);

  /// Active overview alerts (drive the client-side fallback breakdown).
  final List<RanchAlertData> alerts;

  @override
  Future<RanchOverview> build() async => RanchOverview(
        overallStats: const RanchOverviewStats(
          totalLivestock: 0,
          healthyRate: 1.0,
          alertCount: 0,
          criticalCount: 0,
          deviceOnlineRate: 1.0,
          inFenceRate: 1.0,
        ),
        sceneSummary: RanchSceneSummary.fromJson(null),
        pendingTasks: const [],
        fences: const [],
        livestockMarkers: const [],
        alerts: alerts,
        fenceAlertSummary: const {},
        healthAlertSummary: const {},
        fenceZones: const [],
      );
}

class _FakeAlertSummaryController extends AlertSummaryController {
  _FakeAlertSummaryController(this._summary);

  final RanchAlertSummary _summary;

  @override
  Future<RanchAlertSummary> build() async => _summary;

  @override
  Future<void> silentRefresh() async {}
}

RanchAlertSummary _summaryWithPresence(int presence) => RanchAlertSummary(
      activeTotal: 15,
      unread: 12,
      critical: 5,
      warning: 10,
      info: 0,
      byGroup: GroupCounts(fence: 5, health: 0, device: 9, presence: presence),
      byGroupUnread: const GroupCounts(),
      resolved: 0,
    );

/// A legacy-server-shaped summary: group counts present, all three
/// breakdown objects at their defaults (every segment 0).
RanchAlertSummary _legacySummaryWithoutBreakdowns() => const RanchAlertSummary(
      activeTotal: 17,
      unread: 0,
      critical: 5,
      warning: 12,
      info: 0,
      byGroup: GroupCounts(fence: 5, health: 3, device: 9),
      byGroupUnread: GroupCounts(),
      resolved: 0,
    );

/// Overview alerts matching the legacy summary's group counts, so the
/// client-side fallback can rebuild a consistent breakdown:
/// fence 5 (approaching 1 / just left 1 / far 3 — regional rows all carry
/// type FENCE_APPROACH with the phase in its own column), health 3
/// (fever 1 / digestive 2), device 9 (offline 7 / link quality 2).
List<RanchAlertData> _alertsForFallbackBreakdown() => [
      for (var i = 0; i < 1; i++)
        _alert('fa$i', 'FENCE_APPROACH', phase: 'APPROACHING'),
      for (var i = 0; i < 1; i++)
        _alert('fj$i', 'FENCE_APPROACH', phase: 'JUST_LEFT'),
      for (var i = 0; i < 3; i++) _alert('ff$i', 'FENCE_APPROACH', phase: 'FAR'),
      _alert('h1', 'TEMPERATURE_ABNORMAL'),
      _alert('h2', 'DIGESTIVE_ABNORMAL'),
      _alert('h3', 'DIGESTIVE_ABNORMAL'),
      for (var i = 0; i < 7; i++) _alert('do$i', 'DEVICE_OFFLINE'),
      for (var i = 0; i < 2; i++) _alert('lq$i', 'LINK_QUALITY'),
    ];

RanchAlertData _alert(String id, String type, {String? phase}) =>
    RanchAlertData(
      id: id,
      type: type,
      severity: 'WARNING',
      status: 'ACTIVE',
      message: 'test $id',
      phase: phase,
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

  /// Pumps the ranch page with the given presence-group count and returns
  /// the URIs pushed to the (capturing) router.
  Future<List<String>> pumpPresence(
    WidgetTester tester,
    int presence, {
    RanchAlertSummary? summary,
    List<RanchAlertData> alerts = const [],
  }) async {
    tester.view.physicalSize = const Size(390, 1600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final pushed = <String>[];
    final router = GoRouter(
      initialLocation: '/',
      routes: [
        GoRoute(
          path: '/',
          builder: (_, __) => const Scaffold(body: RanchPage()),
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
              () => _FakeRanchController(alerts),
            ),
            signalSyncControllerProvider.overrideWith(
              _FakeSignalSyncController.new,
            ),
            alertSummaryControllerProvider.overrideWith(
              () => _FakeAlertSummaryController(
                summary ?? _summaryWithPresence(presence),
              ),
            ),
          ],
          child: MaterialApp.router(
            routerConfig: router,
            locale: const Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
          ),
        ),
      );
      for (var i = 0; i < 8; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
    },
        () => MockClient(
              (req) async => http.Response(
                jsonEncode({'code': 'OK', 'data': const {}}),
                200,
                headers: {'content-type': 'application/json; charset=utf-8'},
              ),
            ));
    return pushed;
  }

  testWidgets('presence entry row renders when presence > 0 and taps into '
      'the alert center filtered by the two presence types', (tester) async {
    final pushed = await pumpPresence(tester, 1);

    expect(find.text('出场'), findsOneWidget);
    expect(find.text('离群 / 待归栏 · 点进告警中心'), findsOneWidget);

    await tester.tap(find.text('出场'));
    for (var i = 0; i < 3; i++) {
      await tester.pump(const Duration(milliseconds: 100));
    }

    expect(pushed, hasLength(1));
    expect(
      pushed.single.startsWith('/alerts?source=presence&types='),
      isTrue,
      reason: 'presence row must filter by presence types, got '
          '${pushed.single}',
    );
    expect(
      pushed.single.contains('RETURN_HOME,OUTLIER'),
      isTrue,
      reason: 'types filter must be RETURN_HOME,OUTLIER, got '
          '${pushed.single}',
    );
  });

  testWidgets('presence entry row takes no space when presence == 0',
      (tester) async {
    await pumpPresence(tester, 0);

    expect(find.text('出场'), findsNothing);
    expect(find.text('离群 / 待归栏 · 点进告警中心'), findsNothing);
  });

  testWidgets('legacy summary (group counts only, all-zero breakdowns) still '
      'renders mini rows that sum to each tile big number via the client '
      'fallback', (tester) async {
    await pumpPresence(
      tester,
      0,
      summary: _legacySummaryWithoutBreakdowns(),
      alerts: _alertsForFallbackBreakdown(),
    );

    // The three overview tiles (fence / health / device), each mini row
    // taken from the client-side fallback, summing to the big number.
    final tiles = find.byType(RanchSummaryTile);
    expect(tiles, findsAtLeastNWidgets(3));
    final fenceTile = find.descendant(
      of: tiles.at(0),
      matching: find.text('5'),
    );
    expect(fenceTile, findsOneWidget, reason: 'fence big number');
    // Stage rows rebuilt client-side: 1 + 1 + 3 == 5.
    expect(
      find.descendant(of: tiles.at(0), matching: find.text('接近')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: tiles.at(0), matching: find.text('刚离开')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: tiles.at(0), matching: find.text('远离')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: tiles.at(0), matching: find.text('1')),
      findsNWidgets(2),
    );
    expect(
      find.descendant(of: tiles.at(0), matching: find.text('3')),
      findsOneWidget,
    );

    // Health tile: 3 = fever 1 + digestive 2 (top-two of the fallback).
    expect(
      find.descendant(of: tiles.at(1), matching: find.text('3')),
      findsOneWidget,
      reason: 'health big number',
    );
    expect(
      find.descendant(of: tiles.at(1), matching: find.text('发热')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: tiles.at(1), matching: find.text('消化')),
      findsOneWidget,
    );

    // Device tile: 9 = offline 7 + link 2 (top-two of the fallback).
    expect(
      find.descendant(of: tiles.at(2), matching: find.text('9')),
      findsOneWidget,
      reason: 'device big number',
    );
    expect(
      find.descendant(of: tiles.at(2), matching: find.text('离线')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: tiles.at(2), matching: find.text('7')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: tiles.at(2), matching: find.text('链路')),
      findsOneWidget,
    );
    expect(
      find.descendant(of: tiles.at(2), matching: find.text('2')),
      findsOneWidget,
    );
  });
}
