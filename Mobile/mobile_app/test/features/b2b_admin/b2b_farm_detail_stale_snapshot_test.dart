import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

import 'package:hkt_livestock_agentic/features/b2b_admin/domain/b2b_worker_management_repository.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_worker_detail_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_worker_management_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// GitLab #96: the farm detail page resolved its farm against the keep-alive
/// `b2bWorkerManagementControllerProvider` snapshot. Farm creation only
/// invalidated the dashboard controller, so clicking a freshly created farm
/// resolved to null and rendered the whole-page empty state ("暂无数据").
/// The page must refetch the snapshot on entry and render the farm once the
/// fresh list arrives.
class _StaleThenFreshRepo implements B2bWorkerManagementRepository {
  _StaleThenFreshRepo();

  int subFarmsCalls = 0;

  @override
  Future<B2bWorkerManagementViewData> getSubFarms() async {
    subFarmsCalls++;
    if (subFarmsCalls == 1) {
      // Warm-up call: snapshot as it was BEFORE farm F9 was created.
      return const B2bWorkerManagementViewData(
        subFarms: [
          B2bSubFarm(id: 'F1', name: '存量牧场', workerCount: 1, livestockCount: 3),
        ],
        totalWorkers: 1,
      );
    }
    return const B2bWorkerManagementViewData(
      subFarms: [
        B2bSubFarm(id: 'F1', name: '存量牧场', workerCount: 1, livestockCount: 3),
        B2bSubFarm(id: 'F9', name: '新建牧场', workerCount: 0, livestockCount: 0),
      ],
      totalWorkers: 1,
    );
  }

  @override
  Future<List<B2bSubFarmWorker>> getSubFarmWorkers(String farmId) async =>
      const [];

  @override
  Future<bool> assignWorker(String farmId, String workerId) async =>
      throw UnimplementedError();
  @override
  Future<bool> removeWorker(String farmId, String workerId) async =>
      throw UnimplementedError();
  @override
  Future<List<B2bSubFarmWorker>> getAvailableWorkers() async =>
      throw UnimplementedError();
  @override
  Future<B2bSubFarmWorker> createWorker({
    required String name,
    required String password,
    String? phone,
    String? account,
    String? email,
    String? username,
  }) async =>
      throw UnimplementedError();
  @override
  Future<B2bSubFarmWorker> updateWorker(String userId,
          {String? name, String? phone}) async =>
      throw UnimplementedError();
  @override
  Future<bool> updateWorkerStatus(String userId, String status) async =>
      throw UnimplementedError();
  @override
  Future<bool> resetWorkerPassword(String userId, String newPassword) async =>
      throw UnimplementedError();
}

/// Watches the provider once so its snapshot is built BEFORE the detail
/// page opens — the exact state a B2B admin session is in after visiting
/// any farm detail (or the worker management page) before creating a farm.
class _ProviderWarmUp extends ConsumerWidget {
  const _ProviderWarmUp();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    ref.watch(b2bWorkerManagementControllerProvider);
    return const SizedBox.shrink();
  }
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets(
      'farm detail refetches a stale snapshot and renders the new farm '
      'instead of the whole-page empty state (#96)', (tester) async {
    final repo = _StaleThenFreshRepo();

    // Every ApiClient call (map overview / farm / tiles) fails fast with an
    // ApiException from a 401; _loadMapData catches and the page still
    // renders its farm content.
    final client = MockClient((request) async => http.Response(
          jsonEncode({'code': 'UNAUTHENTICATED', 'message': 'denied'}),
          401,
          headers: {'content-type': 'application/json; charset=utf-8'},
        ));

    tester.view.physicalSize = const Size(430, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await http.runWithClient(() async {
      final scopeKey = GlobalKey();
      // Phase 1: warm the keep-alive provider with the stale snapshot.
      await tester.pumpWidget(
        ProviderScope(
          key: scopeKey,
          overrides: [
            b2bWorkerManagementRepositoryProvider.overrideWithValue(repo),
          ],
          child: const MaterialApp(
            locale: Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: _ProviderWarmUp(),
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(repo.subFarmsCalls, 1,
          reason: 'provider must be warm (stale) before the page opens');

      // Phase 2: open the detail page of a farm that only exists in the
      // fresh snapshot — same ProviderScope, i.e. same app session.
      await tester.pumpWidget(
        ProviderScope(
          key: scopeKey,
          overrides: [
            b2bWorkerManagementRepositoryProvider.overrideWithValue(repo),
          ],
          child: const MaterialApp(
            locale: Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: B2bWorkerDetailPage(farmId: 'F9'),
          ),
        ),
      );

      for (var i = 0;
          i < 60 &&
              find
                  .byKey(const Key('page-b2b-worker-detail'))
                  .evaluate()
                  .isEmpty;
          i++) {
        await tester.pump(const Duration(milliseconds: 25));
      }

      expect(find.byKey(const Key('page-b2b-worker-detail')).evaluate(),
          isNotEmpty,
          reason: 'fresh snapshot must resolve farm F9 and render content');
      expect(find.byKey(const Key('b2b-worker-detail-not-found')).evaluate(),
          isEmpty,
          reason: 'stale snapshot must not surface the whole-page empty state');
      expect(repo.subFarmsCalls, greaterThanOrEqualTo(2),
          reason: 'page entry must trigger a snapshot refetch');
    }, () => client);
  });
}
