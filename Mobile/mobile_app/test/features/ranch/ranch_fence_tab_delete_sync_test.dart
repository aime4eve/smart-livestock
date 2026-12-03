import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:latlong2/latlong.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/models/view_state.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_state.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/fence_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_fence_tab.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import '../fence_validation/fake_fence_validation_repository.dart';

RanchFenceData _ranchFence(String id, String name) => RanchFenceData(
      id: id,
      name: name,
      active: true,
      type: 'POLYGON',
      colorValue: 0xFF4C9A5F,
      points: const [
        LatLng(28.0, 112.0),
        LatLng(28.01, 112.0),
        LatLng(28.01, 112.01),
      ],
      areaHectares: 1,
      livestockCount: 2,
      version: 1,
    );

FenceItem _fenceItem(String id, String name) => FenceItem(
      id: id,
      name: name,
      type: FenceType.polygon,
      alarmEnabled: true,
      active: true,
      areaHectares: 1,
      livestockCount: 2,
      colorValue: 0xFF4C9A5F,
      points: const [
        LatLng(28.0, 112.0),
        LatLng(28.01, 112.0),
        LatLng(28.01, 112.01),
      ],
    );

/// Seeds the global fence cache with two fences; only the overridden build
/// runs — delete() itself is the production code under test here.
class _FakeFenceController extends FenceController {
  @override
  FenceState build() => FenceState(
        fences: [_fenceItem('42', 'Zone A'), _fenceItem('43', 'Zone B')],
        viewState: ViewState.normal,
      );
}

/// Keeps RanchFenceTab's refresh() call a no-op (no HTTP, no reload).
class _FakeRanchController extends RanchController {
  final RanchOverview _overview = RanchOverview(
    overallStats: const RanchOverviewStats(
      totalLivestock: 2,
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

  @override
  Future<RanchOverview> build() async => _overview;

  @override
  Future<void> refresh() async {}
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId('F1');
  });

  tearDown(() {
    ApiClient.instance.setActiveFarmId(null);
  });

  testWidgets(
      'deleting a fence on the ranch tab drops it from the global cache (#55)',
      (tester) async {
    final requestLog = <String>[];
    http.Client mockClient() => MockClient((req) async {
          requestLog.add('${req.method} ${req.url.path}');
          return http.Response(
            jsonEncode({'code': 'OK', 'data': const {}}),
            200,
            headers: {'content-type': 'application/json; charset=utf-8'},
          );
        });

    Widget wrap() => ProviderScope(
          overrides: [
            initialSessionProvider.overrideWithValue(
              const AppSession.authenticated(
                role: UserRole.owner,
                accessToken: 'test-token',
                activeFarmId: 'F1',
              ),
            ),
            fenceValidationRepositoryProvider.overrideWithValue(
              FakeFenceValidationRepository(),
            ),
            fenceControllerProvider.overrideWith(_FakeFenceController.new),
            ranchControllerProvider.overrideWith(_FakeRanchController.new),
          ],
          child: MaterialApp(
            locale: const Locale('zh'),
            localizationsDelegates: AppLocalizations.localizationsDelegates,
            supportedLocales: AppLocalizations.supportedLocales,
            home: Scaffold(
              body: SingleChildScrollView(
                child: RanchFenceTab(
                  fences: [_ranchFence('42', 'Zone A'), _ranchFence('43', 'Zone B')],
                  alerts: const [],
                  noGpsCount: 0,
                  outsideFenceCount: 0,
                  noPositionCodes: const [],
                  totalLivestock: 2,
                  fenceUnread: 0,
                  fenceStatusMap: const {},
                  livestockMarkers: const [],
                  selectedFenceId: null,
                  canManage: true,
                  onFenceSelected: (_) {},
                ),
              ),
            ),
          ),
        );

    await http.runWithClient(() async {
      await tester.pumpWidget(wrap());
      for (var i = 0; i < 4; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }

      final container = ProviderScope.containerOf(
        tester.element(find.byType(RanchFenceTab)),
      );
      expect(
        container.read(fenceControllerProvider).fences.map((f) => f.id),
        ['42', '43'],
      );

      // Delete Zone A from its list-row delete button, confirm the dialog.
      await tester.tap(find.byIcon(Icons.delete_outline).first);
      for (var i = 0; i < 4; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
      expect(
        find.text('确认删除「Zone A」？删除后无法恢复。'),
        findsOneWidget,
      );
      await tester.tap(find.text('删除'));
      for (var i = 0; i < 6; i++) {
        await tester.pump(const Duration(milliseconds: 120));
      }
      // Let the snackbar's auto-dismiss timer fire so no timer is pending
      // when the widget tree is torn down.
      await tester.pump(const Duration(seconds: 5));
      await tester.pump(const Duration(milliseconds: 400));

      // The server deletion went through (success path ran)...
      expect(
        requestLog.where((r) => r.startsWith('DELETE') && r.contains('/fences/42')),
        hasLength(1),
      );
      // ...and the global fence cache no longer holds the deleted fence.
      expect(
        container.read(fenceControllerProvider).fences.map((f) => f.id),
        ['43'],
      );
    }, mockClient);
  });
}
