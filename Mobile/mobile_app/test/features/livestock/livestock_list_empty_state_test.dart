import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/livestock_list_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Empty-state copy must follow the list's own module (issue #89): a livestock
/// list that finds nothing may not borrow the device module's wording.
class _EmptyLivestockRepository implements LivestockRepository {
  final List<String?> keywords = <String?>[];

  @override
  Future<LivestockListData> loadAll({
    int page = 1,
    int pageSize = 20,
    String? status,
    String? keyword,
  }) async {
    keywords.add(keyword);
    return LivestockListData(
      items: const <LivestockSummary>[],
      total: 0,
      page: page,
      pageSize: pageSize,
    );
  }

  @override
  Future<LivestockDetail> loadDetail(String id) async =>
      throw UnimplementedError();

  @override
  Future<LivestockDetail> create(Map<String, dynamic> body) async =>
      throw UnimplementedError();

  @override
  Future<LivestockDetail> update(String id, Map<String, dynamic> body) async =>
      throw UnimplementedError();

  @override
  Future<void> delete(String id) async {}

  @override
  Future<void> assignSite(List<int> livestockIds, int siteId) async {}

  @override
  Future<void> unassignSite(List<int> livestockIds) async {}
}

/// Keeps SignalSyncScope inert: no polling, no transport, fixed state.
class _InertSignalSyncController extends SignalSyncController {
  @override
  SignalSyncState build() =>
      const SignalSyncState(farmId: 'F1', mapLoaded: true);

  @override
  Object subscribeLivestock() => Object();

  @override
  Object subscribeMap() => Object();

  @override
  void unsubscribe(Object token) {}

  @override
  void resume() {}

  @override
  void pause() {}

  @override
  void setLivestockPage(List<String> livestockIds) {}

  @override
  Future<void> refreshNow() async {}
}

Future<_EmptyLivestockRepository> _pumpPage(WidgetTester tester) async {
  final repo = _EmptyLivestockRepository();
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        livestockRepositoryProvider.overrideWithValue(repo),
        initialSessionProvider.overrideWithValue(
          const AppSession.authenticated(
            role: UserRole.owner,
            accessToken: 'test-token',
            activeFarmId: 'F1',
          ),
        ),
        signalSyncControllerProvider.overrideWith(
          _InertSignalSyncController.new,
        ),
      ],
      child: const MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: LivestockListPage(),
      ),
    ),
  );
  for (var i = 0; i < 6; i++) {
    await tester.pump(const Duration(milliseconds: 50));
  }
  return repo;
}

void main() {
  setUp(() => FlutterSecureStorage.setMockInitialValues({}));

  testWidgets('an empty farm shows the livestock copy, not the device copy', (
    tester,
  ) async {
    await _pumpPage(tester);

    expect(find.byKey(const Key('livestock-empty-state')), findsOneWidget);
    expect(find.text('暂无牲畜'), findsOneWidget);
    expect(find.text('暂无设备'), findsNothing);
  });

  testWidgets('a search with no match explains it instead of claiming no data', (
    tester,
  ) async {
    final repo = await _pumpPage(tester);

    await tester.enterText(
      find.byKey(const Key('livestock-search')),
      'NOPE-9999',
    );
    await tester.pump(const Duration(milliseconds: 600));
    for (var i = 0; i < 6; i++) {
      await tester.pump(const Duration(milliseconds: 50));
    }

    expect(repo.keywords.last, 'NOPE-9999');
    expect(find.text('未找到匹配的牲畜'), findsOneWidget);
    expect(find.text('搜索结果：0 条'), findsOneWidget);
    expect(find.text('暂无牲畜'), findsNothing);
    expect(find.text('暂无设备'), findsNothing);
  });
}