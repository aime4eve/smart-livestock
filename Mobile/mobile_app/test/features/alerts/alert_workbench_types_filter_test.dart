import 'dart:async';
import 'dart:convert';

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
import 'package:hkt_livestock_agentic/features/alerts/data/alert_workbench_api_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alert_workbench_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/alerts_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Plan T10: the `types` deep-link filter must travel router → AlertsPage →
/// AlertWorkbenchController → AlertWorkbenchApiRepository, and dismiss
/// actions (batch + detail sheet) must re-fetch /alerts/summary so the ranch
/// badges realign immediately.

WorkbenchItem _item({String? status}) => WorkbenchItem(
      id: 'fence-1',
      bucket: 'field',
      asset: const WorkbenchAsset(
          kind: 'fence', id: '3', name: 'North fence', subtitle: ''),
      title: 'SL-7 breached North fence',
      subtitle: '',
      severity: 'CRITICAL',
      unread: true,
      occurredAt: DateTime.parse('2026-09-25T01:00:00Z'),
      resolvedAt: null,
      resolvedType: null,
      status: status,
      reasons: [
        const WorkbenchReason(
          alertId: '101',
          type: 'FENCE_BREACH',
          severity: 'CRITICAL',
          message: 'SL-7 breached the fence',
          occurredAt: null,
          read: false,
        ),
      ],
      ai: null,
      actions: const ['MARK_READ', 'DISMISS'],
      targetRoute: '/alerts?asset=fence',
    );

class RecordingWorkbenchRepository implements AlertWorkbenchRepository {
  String? lastBucket;
  Set<String>? lastAsset;
  String? lastFenceId;
  String? lastTypes;

  @override
  Future<AlertWorkbenchData> load({
    String bucket = 'all',
    Set<String> asset = const {'all'},
    String? fenceId,
    String? types,
    int page = 1,
    int pageSize = 50,
  }) async {
    lastBucket = bucket;
    lastAsset = asset;
    lastFenceId = fenceId;
    lastTypes = types;
    return AlertWorkbenchData(
      summary: const WorkbenchSummary(
        buckets: [
          WorkbenchBucket(key: 'field', total: 1, unread: 1),
          WorkbenchBucket(key: 'immediate', total: 0, unread: 0),
          WorkbenchBucket(key: 'observe', total: 0, unread: 0),
          WorkbenchBucket(key: 'resolved', total: 0, unread: 0),
        ],
        assets: [
          WorkbenchAssetCount(key: 'fence', total: 1, unread: 1),
          WorkbenchAssetCount(key: 'livestock', total: 0, unread: 0),
          WorkbenchAssetCount(key: 'herd', total: 0, unread: 0),
          WorkbenchAssetCount(key: 'device', total: 0, unread: 0),
        ],
      ),
      items: [_item(status: 'NEEDS_ON_SITE')],
      page: 1,
      pageSize: 50,
      total: 1,
    );
  }
}

class RecordingSummaryController extends AlertSummaryController {
  int silentRefreshCalls = 0;

  @override
  Future<RanchAlertSummary> build() async => const RanchAlertSummary(
        activeTotal: 5,
        unread: 2,
        critical: 1,
        warning: 4,
        info: 0,
        byGroup: GroupCounts(fence: 5),
        byGroupUnread: GroupCounts(),
        resolved: 0,
      );

  @override
  Future<void> silentRefresh() async {
    silentRefreshCalls++;
  }
}

Future<http.Response> _okResponse(http.Request request) async => http.Response(
      jsonEncode({'code': 'OK', 'data': const {}}),
      200,
      headers: {'content-type': 'application/json; charset=utf-8'},
    );

/// Repository whose second load (the stale request) completes only when the
/// test says so, while the third (the newest filter) resolves at once. The
/// payload total identifies which request produced it.
class _StaleThenFreshRepository implements AlertWorkbenchRepository {
  final stale = Completer<AlertWorkbenchData>();
  int calls = 0;

  static AlertWorkbenchData _data(int total) => AlertWorkbenchData(
        summary: const WorkbenchSummary(buckets: [], assets: []),
        items: const [],
        page: 1,
        pageSize: 50,
        total: total,
      );

  @override
  Future<AlertWorkbenchData> load({
    String bucket = 'all',
    Set<String> asset = const {'all'},
    String? fenceId,
    String? types,
    int page = 1,
    int pageSize = 50,
  }) {
    calls++;
    if (calls == 1) return Future.value(_data(0));
    if (calls == 2) return stale.future;
    return Future.value(_data(2));
  }
}

/// Pumps the alert center with recording workbench / summary controllers.
Future<(RecordingWorkbenchRepository, RecordingSummaryController)>
    _pumpAlertsWithRecording(WidgetTester tester) async {
  final repo = RecordingWorkbenchRepository();
  final summary = RecordingSummaryController();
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
          alertWorkbenchRepositoryProvider.overrideWithValue(repo),
          alertSummaryControllerProvider.overrideWith(() => summary),
        ],
        child: const MaterialApp(
          locale: Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: AlertsPage(role: UserRole.owner),
        ),
      ),
    );
    for (var i = 0; i < 8; i++) {
      await tester.pump(const Duration(milliseconds: 100));
    }
  }, () => MockClient(_okResponse));
  return (repo, summary);
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId('F1');
  });

  tearDown(() {
    ApiClient.instance.setActiveFarmId(null);
  });

  group('AlertWorkbenchApiRepository request shape', () {
    test('appends a URL-encoded types parameter when given', () async {
      Uri? captured;
      await http.runWithClient(() async {
        await const AlertWorkbenchApiRepository().load(
          types: 'RETURN_HOME,OUTLIER',
        );
      }, () => MockClient((req) async {
              captured = req.url;
              return _okResponse(req);
            }));

      // The raw query keeps the comma encoded; the decoded parameter equals
      // the original string.
      expect(captured!.query, contains('types=RETURN_HOME%2COUTLIER'));
      expect(captured!.queryParameters['types'], 'RETURN_HOME,OUTLIER');
    });

    test('omits the types parameter when absent', () async {
      Uri? captured;
      await http.runWithClient(() async {
        await const AlertWorkbenchApiRepository().load();
      }, () => MockClient((req) async {
              captured = req.url;
              return _okResponse(req);
            }));

      expect(captured!.queryParameters.containsKey('types'), isFalse);
    });
  });

  group('AlertsPage types deep link', () {
    Future<RecordingWorkbenchRepository> pumpAlertsPage(
      WidgetTester tester, {
      String? types,
      UserRole role = UserRole.owner,
    }) async {
      final repo = RecordingWorkbenchRepository();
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
              alertWorkbenchRepositoryProvider.overrideWithValue(repo),
              alertSummaryControllerProvider.overrideWith(
                RecordingSummaryController.new,
              ),
            ],
            child: MaterialApp(
              locale: const Locale('zh'),
              localizationsDelegates: AppLocalizations.localizationsDelegates,
              supportedLocales: AppLocalizations.supportedLocales,
              home: AlertsPage(role: role, types: types),
            ),
          ),
        );
        for (var i = 0; i < 8; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
      }, () => MockClient(_okResponse));
      return repo;
    }

    testWidgets('forwards the types parameter through to the repository',
        (tester) async {
      final repo = await pumpAlertsPage(tester,
          types: 'RETURN_HOME,OUTLIER');

      expect(repo.lastTypes, 'RETURN_HOME,OUTLIER');
      expect(repo.lastBucket, 'all');
    });

    testWidgets('sends no type filter without the deep link', (tester) async {
      final repo = await pumpAlertsPage(tester);

      expect(repo.lastTypes, isNull);
    });
  });

  group('dismiss refresh linkage', () {
    testWidgets('batch dismiss triggers a summary silentRefresh',
        (tester) async {
      final (_, summary) = await _pumpAlertsWithRecording(tester);

      // Opening the alert center already silent-refreshed once (#77).
      final baseline = summary.silentRefreshCalls;

      await http.runWithClient(() async {
        await tester.tap(find.text('批量管理'));
        await tester.pump();
        await tester.tap(find.text('SL-7 breached North fence'));
        await tester.pump();
        await tester.tap(find.text('批量忽略'));
        for (var i = 0; i < 8; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
      }, () => MockClient(_okResponse));

      expect(summary.silentRefreshCalls, greaterThan(baseline));
    });

    testWidgets('detail sheet dismiss triggers a summary silentRefresh',
        (tester) async {
      final (_, summary) = await _pumpAlertsWithRecording(tester);

      final baseline = summary.silentRefreshCalls;

      await http.runWithClient(() async {
        await tester.tap(find.text('SL-7 breached North fence'));
        for (var i = 0; i < 6; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
        // The detail sheet's primary "process" (dismiss) button.
        await tester.tap(find.text('处理'));
        for (var i = 0; i < 8; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
      }, () => MockClient(_okResponse));

      expect(summary.silentRefreshCalls, greaterThan(baseline));
    });
  });

  group('AlertWorkbenchController refresh race', () {
    test('a stale refresh response does not overwrite a newer filter result',
        () async {
      final repo = _StaleThenFreshRepository();
      final container = ProviderContainer(
        overrides: [
          alertWorkbenchRepositoryProvider.overrideWithValue(repo),
          initialSessionProvider.overrideWithValue(
            const AppSession.authenticated(
              role: UserRole.owner,
              accessToken: 'test-token',
              activeFarmId: 'F1',
            ),
          ),
        ],
      );
      addTearDown(container.dispose);
      final notifier =
          container.read(alertWorkbenchControllerProvider.notifier);
      await container.read(alertWorkbenchControllerProvider.future);

      final stale = notifier.setFilters(types: 'RETURN_HOME');
      final newest = notifier.setFilters(types: 'OUTLIER');
      await newest;
      repo.stale.complete(_StaleThenFreshRepository._data(1));
      await stale;

      final state = container.read(alertWorkbenchControllerProvider);
      expect(state.value?.total, 2,
          reason: 'the newest filter result must win');
      expect(state.isLoading, isFalse);
    });
  });

  group('read refresh linkage', () {
    testWidgets('mark all read triggers a summary silentRefresh',
        (tester) async {
      final (_, summary) = await _pumpAlertsWithRecording(tester);

      final baseline = summary.silentRefreshCalls;

      await http.runWithClient(() async {
        await tester.tap(find.text('全部已读'));
        for (var i = 0; i < 8; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
      }, () => MockClient(_okResponse));

      expect(summary.silentRefreshCalls, greaterThan(baseline));
    });

    testWidgets('detail sheet mark read triggers a summary silentRefresh',
        (tester) async {
      final (_, summary) = await _pumpAlertsWithRecording(tester);

      final baseline = summary.silentRefreshCalls;

      await http.runWithClient(() async {
        await tester.tap(find.text('SL-7 breached North fence'));
        for (var i = 0; i < 6; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
        await tester.tap(find.text('标记已读'));
        for (var i = 0; i < 8; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
      }, () => MockClient(_okResponse));

      expect(summary.silentRefreshCalls, greaterThan(baseline));
    });
  });
}
