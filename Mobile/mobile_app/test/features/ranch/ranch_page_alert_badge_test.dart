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

/// Regression: the ranch page's 告警 tab badge used to sum byGroupUnread,
/// which omitted types outside the four groups (LINK_QUALITY /
/// DEVICE_CLOCK_ABNORMAL). It must use the same farm-wide unread total as
/// the bottom-nav 牧场 badge so both show 11 in this fixture (5 fence + 5
/// device offline + 1 LINK_QUALITY), not 10.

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
  @override
  Future<RanchAlertSummary> build() async => const RanchAlertSummary(
        activeTotal: 14,
        // 5 fence + 5 device offline unread + 1 unread LINK_QUALITY.
        unread: 11,
        critical: 5,
        warning: 9,
        info: 0,
        byGroup: GroupCounts(fence: 5, health: 0, device: 7, presence: 0),
        // Four-group sum is 10: LINK_QUALITY is not in any bucket here.
        byGroupUnread: GroupCounts(fence: 5, health: 0, device: 5, presence: 0),
        resolved: 0,
      );

  @override
  Future<void> silentRefresh() async {}
}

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

  testWidgets('ranch alert-tab badge uses farm-wide unread total (11), not group sum (10)',
      (tester) async {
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
              _FakeAlertSummaryController.new,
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

      final badge = find.byKey(const ValueKey('ranch-alert-tab-badge'));
      expect(badge, findsOneWidget);
      expect(
        find.descendant(of: badge, matching: find.text('11')),
        findsOneWidget,
        reason: 'alert-tab badge must show summary.unread (11), not the '
            'byGroupUnread sum (10)',
      );
    }, catchAllClient);
  });
}
