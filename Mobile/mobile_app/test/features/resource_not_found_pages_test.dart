import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

import 'package:hkt_livestock_agentic/app/app_provider_retry.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/models/health_models.dart'
    show EpidemicWorkbenchData;
import 'package:hkt_livestock_agentic/core/models/subscription_tier.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/device_detail_page.dart';
import 'package:hkt_livestock_agentic/features/digestive/presentation/digestive_controller.dart';
import 'package:hkt_livestock_agentic/features/epidemic/domain/epidemic_repository.dart';
import 'package:hkt_livestock_agentic/features/epidemic/presentation/epidemic_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_detail_page.dart';
import 'package:hkt_livestock_agentic/features/fever_warning/presentation/fever_controller.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/digestive_detail_page.dart';
import 'package:hkt_livestock_agentic/features/pages/epidemic_workbench_page.dart';
import 'package:hkt_livestock_agentic/features/pages/estrus_detail_page.dart';
import 'package:hkt_livestock_agentic/features/pages/fever_detail_page.dart';
import 'package:hkt_livestock_agentic/features/estrus/presentation/estrus_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/livestock_detail_page.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/subscription_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// GitLab #60: every farm-scoped detail page shows the friendly 404 view
/// (instead of a raw load error) when its resource is not on this farm.
/// The 404 is injected by overriding each page controller's build with a
/// thrown [NotFoundException] (riverpod overrideWithBuild), mirroring what
/// AsyncValue.guard stores when the repository reports 404.
http.Client _okClient() => MockClient((req) async => http.Response(
      '{"code":"OK","data":{}}',
      200,
      headers: {'content-type': 'application/json; charset=utf-8'},
    ));

Future<void> pumpPage(
  WidgetTester tester,
  Widget page, {
  List<dynamic> extra = const [],
  Duration? Function(int, Object)? retry,
}) async {
  // Tall viewport so the whole error view is inside the test surface.
  tester.view.physicalSize = const Size(430, 1400);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.resetPhysicalSize);
  addTearDown(tester.view.resetDevicePixelRatio);
    await http.runWithClient(() async {
    await tester.pumpWidget(
      ProviderScope(
        // Default: keep the riverpod-3 build-retry disabled so an injected
        // 404 stays put. Callers can pass the production [appProviderRetry]
        // instead to pin the real policy.
        retry: retry ?? (int _, Object __) => null,
        overrides: [
          initialSessionProvider.overrideWithValue(
            const AppSession.authenticated(
              role: UserRole.owner,
              accessToken: 'test-token',
              activeFarmId: 'F1',
            ),
          ),
          ...extra,
        ],
        child: MaterialApp(
          locale: const Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
          home: page,
        ),
      ),
    );
    for (var i = 0; i < 6; i++) {
      await tester.pump(const Duration(milliseconds: 120));
    }
  }, _okClient);
}

void expectFriendlyNotFound() {
  expect(find.byKey(const Key('resource-not-found-view')), findsOneWidget);
  expect(find.text('该记录不在当前牧场或已被删除'), findsOneWidget);
  expect(find.text('返回牧场'), findsOneWidget);
}

/// Every workbench fetch 404s — mirrors a farm-scoped traced animal that
/// is absent from the active farm.
class _NotFoundEpidemicRepository extends Fake implements EpidemicRepository {
  @override
  Future<EpidemicWorkbenchData> fetchWorkbench({
    String? sourceLivestockId,
    required int windowHours,
    int maxDepth = 2,
  }) async =>
      throw const NotFoundException();
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('livestock detail shows the friendly view on 404',
      (tester) async {
    // Production retry policy (no test-scope bypass): the 404 must surface
    // immediately instead of riding riverpod's default ~38 s backoff.
    await pumpPage(
      tester,
      const LivestockDetailPage(livestockId: '42'),
      retry: appProviderRetry,
      extra: [
        livestockDetailControllerProvider.overrideWithBuild(
          (ref, notifier) async => throw const NotFoundException(),
        ),
      ],
    );
    expectFriendlyNotFound();
  });

  testWidgets('livestock detail keeps the retry branch on other errors',
      (tester) async {
    await pumpPage(
      tester,
      const LivestockDetailPage(livestockId: '42'),
      extra: [
        livestockDetailControllerProvider.overrideWithBuild(
          (ref, notifier) async => throw const ServerException(message: 'boom'),
        ),
      ],
    );
    expect(find.byKey(const Key('resource-not-found-view')), findsNothing);
    // GitLab #63: the server-provided message now surfaces verbatim
    // (REQ-LVS-001.2) instead of being prefixed with "加载失败: ".
    expect(find.textContaining('boom'), findsOneWidget);
  });

  testWidgets('device detail shows the friendly view on 404', (tester) async {
    await pumpPage(
      tester,
      DeviceDetailPage(
        deviceId: 'dev-9',
        loadDetailOverride: (_) async => throw const NotFoundException(),
      ),
    );
    expectFriendlyNotFound();
  });

  testWidgets('fever detail shows the friendly view on 404', (tester) async {
    await pumpPage(
      tester,
      const FeverDetailPage(livestockId: '42'),
      extra: [
        feverDetailControllerProvider.overrideWithBuild(
          (ref, notifier) async => throw const NotFoundException(),
        ),
      ],
    );
    expectFriendlyNotFound();
  });

  testWidgets('digestive detail shows the friendly view on 404',
      (tester) async {
    await pumpPage(
      tester,
      const DigestiveDetailPage(livestockId: '42'),
      extra: [
        digestiveDetailControllerProvider.overrideWithBuild(
          (ref, notifier) async => throw const NotFoundException(),
        ),
      ],
    );
    expectFriendlyNotFound();
  });

  testWidgets('estrus detail shows the friendly view on 404', (tester) async {
    await pumpPage(
      tester,
      const EstrusDetailPage(livestockId: '42'),
      extra: [
        estrusDetailControllerProvider.overrideWithBuild(
          (ref, notifier) async => throw const NotFoundException(),
        ),
      ],
    );
    expectFriendlyNotFound();
  });

  testWidgets(
      'epidemic workbench (traced animal) shows the friendly view on 404',
      (tester) async {
    await pumpPage(
      tester,
      const EpidemicWorkbenchPage(
        sourceLivestockId: '42',
        initialView: EpidemicWorkbenchView.network,
      ),
      extra: [
        // The traced-animal 404 is injected through the repository (not the
        // controller build) because the page's initState calls setSource →
        // refresh, which refetches after the initial build. Both passes 404
        // then, exactly like production.
        epidemicRepositoryProvider.overrideWithValue(
          _NotFoundEpidemicRepository(),
        ),
        // Premium tier so the workbench feature gate opens (basic would
        // render the locked state before the error branch is reached).
        subscriptionControllerProvider.overrideWithBuild(
          (ref, notifier) async => const SubscriptionStatus(
            id: 'sub-1',
            tenantId: 'T1',
            tier: SubscriptionTier.premium,
            status: 'active',
            livestockCount: 1,
          ),
        ),
      ],
    );
    expectFriendlyNotFound();
  });

  testWidgets('fence validation detail shows the friendly view on 404',
      (tester) async {
    await pumpPage(
      tester,
      const ValidationDetailPage(sessionId: 42),
      extra: [
        fenceValidationDetailControllerProvider.overrideWithBuild(
          (ref, notifier) async => throw const NotFoundException(),
        ),
      ],
    );
    expectFriendlyNotFound();
  });
}
