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
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Regression (alert-count unification, Task 8): the ranch page's 告警 tab
/// badge used to read the per-user unread total. It must now read the
/// current-alert scope — ACTIVE + NEEDS_ON_SITE (summary.currentTotal) —
/// so marking everything read no longer moves it, while NEEDS_ON_SITE rows
/// do. Older summaries without the needsOnSite fields fall back to the
/// ACTIVE-only total.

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
        alerts: const [],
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

/// The alerts tab badge container (rendered only while the count > 0).
Finder get _badgeFinder => find.byKey(const ValueKey('ranch-alert-tab-badge'));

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

  Future<void> pumpRanchPage(
    WidgetTester tester,
    RanchAlertSummary summary,
  ) async {
    tester.view.physicalSize = const Size(430, 1400);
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
            ranchControllerProvider.overrideWith(_FakeRanchController.new),
            signalSyncControllerProvider.overrideWith(
              _FakeSignalSyncController.new,
            ),
            alertSummaryControllerProvider.overrideWith(
              () => _FakeAlertSummaryController(summary),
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
      for (var i = 0; i < 8; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
    }, catchAllClient);
  }

  testWidgets(
      'alert-tab badge shows the current-alert total (active + needsOnSite), '
      'not the unread count', (tester) async {
    // 14 active + 2 NEEDS_ON_SITE = 16 current alerts, of which 11 unread.
    // The old badge showed 11; the new one must show 16.
    await pumpRanchPage(
      tester,
      const RanchAlertSummary(
        activeTotal: 14,
        unread: 11,
        critical: 5,
        warning: 9,
        info: 0,
        byGroup: GroupCounts(fence: 5, health: 0, device: 7, presence: 0),
        byGroupUnread: GroupCounts(fence: 5, health: 0, device: 5, presence: 0),
        resolved: 0,
        needsOnSite: 2,
        needsOnSiteByGroup: GroupCounts(fence: 0, health: 0, device: 2),
        needsOnSiteUnread: 2,
      ),
    );

    expect(_badgeFinder, findsOneWidget);
    expect(
      find.descendant(of: _badgeFinder, matching: find.text('16')),
      findsOneWidget,
      reason: 'alert-tab badge must show currentTotal (14 active + 2 '
          'NEEDS_ON_SITE = 16), not the unread count (11)',
    );
    expect(
      find.descendant(of: _badgeFinder, matching: find.text('11')),
      findsNothing,
    );
  });

  testWidgets(
      'alert-tab badge is unchanged after everything is read', (tester) async {
    // Same current-alert scope as above but unread = 0 (all read): the
    // badge must still show 16 — read state lives in the alert center only.
    await pumpRanchPage(
      tester,
      const RanchAlertSummary(
        activeTotal: 14,
        unread: 0,
        critical: 5,
        warning: 9,
        info: 0,
        byGroup: GroupCounts(fence: 5, health: 0, device: 7, presence: 0),
        byGroupUnread: GroupCounts(),
        resolved: 0,
        needsOnSite: 2,
        needsOnSiteByGroup: GroupCounts(fence: 0, health: 0, device: 2),
        needsOnSiteUnread: 0,
      ),
    );

    expect(_badgeFinder, findsOneWidget);
    expect(
      find.descendant(of: _badgeFinder, matching: find.text('16')),
      findsOneWidget,
      reason: 'marking everything read must not change the badge',
    );
  });

  testWidgets(
      'NEEDS_ON_SITE rows count into the badge', (tester) async {
    // No unread at all and a single aged NEEDS_ON_SITE row: the badge shows
    // 1 (would have been hidden/0 under the old unread scope).
    await pumpRanchPage(
      tester,
      const RanchAlertSummary(
        activeTotal: 0,
        unread: 0,
        critical: 0,
        warning: 0,
        info: 0,
        byGroup: GroupCounts(),
        byGroupUnread: GroupCounts(),
        resolved: 0,
        needsOnSite: 1,
        needsOnSiteByGroup: GroupCounts(device: 1),
        needsOnSiteUnread: 0,
      ),
    );

    expect(_badgeFinder, findsOneWidget);
    expect(
      find.descendant(of: _badgeFinder, matching: find.text('1')),
      findsOneWidget,
      reason: 'a lone NEEDS_ON_SITE row must still badge the tab',
    );
  });

  testWidgets(
      'legacy summary without needsOnSite fields: badge falls back to the '
      'active total', (tester) async {
    // Old server payloads (pre-needsOnSite cache or old backend) parse the
    // missing segment as zeros → currentTotal == activeTotal.
    await pumpRanchPage(
      tester,
      RanchAlertSummary.fromJson(const {
        'active': {
          'total': 9,
          'unread': 9,
          'critical': 2,
          'warning': 7,
          'info': 0,
          'byGroup': {'fence': 0, 'health': 0, 'device': 9, 'presence': 0},
          'byGroupUnread': {
            'fence': 0,
            'health': 0,
            'device': 9,
            'presence': 0,
          },
        },
        'resolved': 3,
      }),
    );

    expect(_badgeFinder, findsOneWidget);
    expect(
      find.descendant(of: _badgeFinder, matching: find.text('9')),
      findsOneWidget,
      reason: 'without needsOnSite fields the badge degrades to the active '
          'total (9)',
    );
  });
}
