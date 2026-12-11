import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/admin/presentation/api_auth_page.dart';
import 'package:hkt_livestock_agentic/features/api_authorization/domain/api_authorization_repository.dart';
import 'package:hkt_livestock_agentic/features/api_authorization/presentation/api_authorization_controller.dart';
import 'package:hkt_livestock_agentic/core/theme/app_theme.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Records destructive calls so the test can assert what actually reached the API.
class _FakeApiAuthorizationRepository implements ApiAuthorizationRepository {
  final List<String> statusCalls = [];
  final List<String> revokeCalls = [];

  @override
  Future<ApiKeyListResult> loadApiKeys() async => const ApiKeyListResult(
        items: [
          ApiKeyItem(id: 'k1', name: '演示 Key', status: 'ACTIVE'),
          ApiKeyItem(id: 'k2', name: '已禁用 Key', status: 'DISABLED'),
          ApiKeyItem(id: 'k3', name: '已吊销 Key', status: 'REVOKED'),
        ],
        total: 3,
      );

  @override
  Future<ApiKeyCreateResult> createApiKey(Map<String, dynamic> body) async =>
      throw UnimplementedError();

  @override
  Future<void> updateApiKeyStatus(String keyId, String status) async {
    statusCalls.add('$keyId:$status');
  }

  @override
  Future<void> revokeApiKey(String keyId) async {
    revokeCalls.add(keyId);
  }

  @override
  Future<UsageOverview> loadDashboard(String from, String to) async =>
      const UsageOverview(
        totalCalls: 0,
        successCalls: 0,
        errorCalls: 0,
        avgResponseMs: 0,
      );
}

Future<_FakeApiAuthorizationRepository> _pump(WidgetTester tester) async {
  final repo = _FakeApiAuthorizationRepository();
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        apiAuthorizationRepositoryProvider.overrideWithValue(repo),
      ],
      child: MaterialApp(
        locale: const Locale('zh'),
        theme: AppTheme.light(),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: const ApiAuthPage(),
      ),
    ),
  );
  await tester.pumpAndSettle();
  return repo;
}

void main() {
  // GitLab #46: disabling an API key must ask first and must do nothing when
  // the operator backs out.
  testWidgets('cancelling the disable confirmation leaves the key untouched',
      (tester) async {
    final repo = await _pump(tester);

    await tester.tap(find.byKey(const Key('disable-k1')));
    await tester.pumpAndSettle();

    expect(find.byType(AlertDialog), findsOneWidget);
    expect(find.text('禁用这个 API Key？'), findsOneWidget);

    await tester.tap(find.widgetWithText(TextButton, '取消'));
    await tester.pumpAndSettle();

    expect(find.byType(AlertDialog), findsNothing);
    expect(repo.statusCalls, isEmpty);
  });

  testWidgets('confirming the disable dialog performs the disable',
      (tester) async {
    final repo = await _pump(tester);

    await tester.tap(find.byKey(const Key('disable-k1')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('apikey-confirm-destructive')));
    await tester.pumpAndSettle();

    expect(repo.statusCalls, ['k1:disabled']);
  });

  testWidgets('cancelling the delete confirmation leaves the key untouched',
      (tester) async {
    final repo = await _pump(tester);

    await tester.tap(find.byKey(const Key('revoke-k1')));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(TextButton, '取消'));
    await tester.pumpAndSettle();

    expect(repo.revokeCalls, isEmpty);
  });

  // A second tap while the dialog is up must not queue another action
  // (GitLab #46 follow-up).
  testWidgets('a second tap while confirming does not apply the action twice',
      (tester) async {
    final repo = await _pump(tester);

    await tester.tap(find.byKey(const Key('disable-k1')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('apikey-confirm-destructive')));
    await tester.pumpAndSettle();

    expect(repo.statusCalls, ['k1:disabled']);
  });

  // GitLab #45/#46: only DISABLED keys offer enable; a revoked key is terminal.
  testWidgets('disabled key offers enable, revoked key offers nothing',
      (tester) async {
    await _pump(tester);

    expect(find.byKey(const Key('enable-k2')), findsOneWidget);
    expect(find.byKey(const Key('disable-k2')), findsNothing);

    expect(find.byKey(const Key('revoked-hint-k3')), findsOneWidget);
    expect(find.byKey(const Key('enable-k3')), findsNothing);
    expect(find.byKey(const Key('disable-k3')), findsNothing);
  });

  // GitLab #45: on a short viewport the create dialog's body used to push the
  // action row below the screen edge, so the create button was invisible.
  testWidgets('create dialog keeps its action row on a short screen',
      (tester) async {
    tester.view.physicalSize = const Size(420, 640);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await _pump(tester);
    await tester.tap(find.byKey(const Key('apikey-create')));
    await tester.pumpAndSettle();

    final submit = find.byKey(const Key('apikey-create-submit'));
    expect(submit, findsOneWidget);
    final rect = tester.getRect(submit);
    expect(rect.bottom, lessThanOrEqualTo(640),
        reason: 'create button must stay inside the viewport');
    expect(rect.top, greaterThanOrEqualTo(0));
  });

  // GitLab #45: the global ElevatedButton theme sets an infinite minimum width,
  // which collapses the create button when it sits in a Row — the page rendered
  // no visible "创建 Key" at all on a 1912x956 desktop window.
  testWidgets('create button is visible on a desktop-width page',
      (tester) async {
    tester.view.physicalSize = const Size(1912, 956);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await _pump(tester);

    final create = find.byKey(const Key('apikey-create'));
    expect(create, findsOneWidget);
    final rect = tester.getRect(create);
    expect(rect.width.isFinite && rect.width > 0, isTrue,
        reason: 'button must have a finite width');
    expect(rect.right, lessThanOrEqualTo(1912));
    expect(rect.top, greaterThanOrEqualTo(0));
    expect(rect.bottom, lessThanOrEqualTo(956));
  });

  // GitLab #45: create and refresh must sit on the same line (both AppBar
  // actions); the refresh icon used to live in the body header below it.
  testWidgets('create and refresh share the AppBar line', (tester) async {
    tester.view.physicalSize = const Size(1912, 956);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await _pump(tester);

    final create = tester.getRect(find.byKey(const Key('apikey-create')));
    final refresh = tester.getRect(find.byKey(const Key('apikey-refresh')));
    expect((create.center.dy - refresh.center.dy).abs(), lessThan(8),
        reason: 'both controls must share the same horizontal band');
    expect(refresh.right, lessThanOrEqualTo(create.left));
  });

  // GitLab #45: the title was rendered twice (AppBar + body header).
  testWidgets('page title appears once', (tester) async {
    await _pump(tester);
    expect(find.text('API授权管理'), findsOneWidget);
  });
}
