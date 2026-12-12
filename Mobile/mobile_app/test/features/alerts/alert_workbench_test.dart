import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alerts_repository.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_workbench_detail_sheet.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/alert_workbench_view.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

WorkbenchItem _item({
  String id = 'fence-1',
  String bucket = 'immediate',
  String asset = 'fence',
  bool unread = true,
  String reasonType = 'FENCE_BREACH',
  String reasonAlertId = '101',
}) {
  return WorkbenchItem(
    id: id,
    bucket: bucket,
    asset: WorkbenchAsset(
      kind: asset,
      id: '3',
      name: asset == 'fence' ? 'North fence' : 'SL-7',
      subtitle: '',
    ),
    title: 'SL-7 breached North fence',
    subtitle: '',
    severity: 'CRITICAL',
    unread: unread,
    occurredAt: DateTime.parse('2026-09-25T01:00:00Z'),
    resolvedAt: null,
    resolvedType: null,
    reasons: [
      WorkbenchReason(
        alertId: reasonAlertId,
        type: reasonType,
        severity: 'CRITICAL',
        message: 'SL-7 breached the fence',
        occurredAt: null,
        read: false,
      ),
    ],
    ai: null,
    actions: const ['VIEW_FENCE', 'MARK_READ', 'DISMISS'],
    targetRoute: '/alerts?asset=fence',
  );
}

AlertWorkbenchData _data() {
  return AlertWorkbenchData(
    summary: const WorkbenchSummary(
      buckets: [
        WorkbenchBucket(key: 'immediate', total: 1, unread: 1),
        WorkbenchBucket(key: 'field', total: 2, unread: 1),
        WorkbenchBucket(key: 'observe', total: 3, unread: 0),
        WorkbenchBucket(key: 'resolved', total: 4, unread: 0),
      ],
      assets: [
        WorkbenchAssetCount(key: 'livestock', total: 1, unread: 1),
        WorkbenchAssetCount(key: 'herd', total: 0, unread: 0),
        WorkbenchAssetCount(key: 'fence', total: 1, unread: 1),
        WorkbenchAssetCount(key: 'device', total: 1, unread: 0),
      ],
    ),
    items: [_item()],
    page: 1,
    pageSize: 50,
    total: 1,
  );
}

void main() {
  testWidgets('renders four buckets, unread state, and asset card', (
    tester,
  ) async {
    var opened = false;
    await tester.pumpWidget(
      MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: AlertWorkbenchView(
            data: _data(),
            selectedBucket: 'all',
            selectedAsset: const {'all'},
            onBucket: (_) {},
            onAsset: (_) {},
            onItem: (_) => opened = true,
            onLoadMore: () {},
            onRanking: () {},
          ),
        ),
      ),
    );
    await tester.pump();

    expect(find.text('Immediate'), findsWidgets);
    expect(find.text('Field check'), findsOneWidget);
    expect(find.text('Observe'), findsOneWidget);
    expect(find.text('Handled today'), findsOneWidget);
    expect(find.text('SL-7 breached North fence'), findsOneWidget);
    expect(find.text('Evidence 1'), findsOneWidget);

    await tester.tap(find.text('SL-7 breached North fence'));
    expect(opened, isTrue);
  });

  test('parses workbench payload and reconciles unread total', () {
    final payload = {
      'summary': {
        'buckets': [
          {'key': 'immediate', 'total': 5, 'unread': 3},
          {'key': 'field', 'total': 7, 'unread': 2},
          {'key': 'observe', 'total': 5, 'unread': 0},
          {'key': 'resolved', 'total': 12, 'unread': 0},
        ],
        'assets': [
          {'key': 'fence', 'total': 2, 'unread': 1},
        ],
      },
      'items': [
        {
          'id': 'fence-01',
          'bucket': 'immediate',
          'asset': {'kind': 'fence', 'id': '3', 'name': 'North'},
          'title': '3 breached',
          'severity': 'CRITICAL',
          'unread': true,
          'reasons': [
            {
              'alertId': 101,
              'type': 'FENCE_BREACH',
              'severity': 'CRITICAL',
              'message': 'SL-07 breached',
              'read': false,
              'phase': 'FAR',
              'confidence': 'LOW',
              'qualitySource': 'DEFAULT',
              'signedDistanceM': 120.0,
              'messageKey': 'alert.fence.escape.rebased',
            },
          ],
          'ai': {'band': 'alarm', 'findingCode': 'temp_spike', 'score': 0.86},
          'actions': ['VIEW_FENCE'],
        },
      ],
      'page': 1,
      'pageSize': 50,
      'total': 1,
    };

    final data = AlertWorkbenchJson.fromMap(payload);
    expect(data.summary.immediate, 5);
    expect(data.summary.unreadTotal, 5);
    expect(data.items.single.reasons.single.alertId, '101');
    expect(data.items.single.phase, 'FAR');
    expect(data.items.single.phaseConfidence, 'LOW');
    // Fence items group several animals, so no single distance is shown.
    expect(data.items.single.signedDistanceM, isNull);
    expect(data.items.single.isRebased, isTrue);
    expect(data.items.single.ai?.band, 'alarm');
  });

  // ── Issue #78 F2: phase aggregation must not mix animals ──

  WorkbenchReason reason(String phase, double distance, {String? key}) {
    return WorkbenchReason(
      alertId: '1',
      type: 'FENCE_APPROACH',
      severity: 'WARNING',
      message: 'm',
      occurredAt: null,
      read: false,
      phase: phase,
      confidence: 'LOW',
      qualitySource: 'DEFAULT',
      signedDistanceM: distance,
      messageKey: key,
    );
  }

  WorkbenchItem item(String kind, List<WorkbenchReason> reasons) {
    return WorkbenchItem(
      id: 'x',
      bucket: 'field',
      asset: WorkbenchAsset(kind: kind, id: '1', name: 'A', subtitle: ''),
      title: 'title',
      subtitle: '',
      severity: 'WARNING',
      unread: false,
      occurredAt: null,
      resolvedAt: null,
      resolvedType: null,
      reasons: reasons,
      ai: null,
      actions: const [],
      targetRoute: '/',
    );
  }

  test('grouped fence item hides a phase that not every animal shares', () {
    final grouped = item('fence', [
      reason('FAR', 60),
      reason('APPROACHING', -30),
    ]);

    expect(grouped.phase, isNull);
    expect(grouped.signedDistanceM, isNull);
  });

  test('grouped fence item shows a homogeneous phase but hides distance', () {
    final grouped = item('fence', [reason('FAR', 60), reason('FAR', 70)]);

    expect(grouped.phase, 'FAR');
    expect(grouped.signedDistanceM, isNull);
  });

  test('livestock item keeps the most severe phase and its distance', () {
    final animal = item('livestock', [
      reason('APPROACHING', -30),
      reason('FAR', 60, key: 'alert.fence.escape.rebased'),
    ]);

    expect(animal.phase, 'FAR');
    expect(animal.signedDistanceM, 60);
    expect(animal.isRebased, isTrue);
  });

  // ── NIX-286: estrus confirm/reject actions in the detail sheet ──

  Future<void> pumpDetailSheet(
    WidgetTester tester,
    WorkbenchItem item, {
    Future<AlertFeedbackResult> Function(String alertId,
            {required bool confirmed})?
        onEstrusFeedback,
  }) async {
    await tester.pumpWidget(
      MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: AlertWorkbenchDetailSheet(
            item: item,
            role: UserRole.owner,
            onMarkRead: (_) async {},
            onDismiss: (_) async {},
            onNavigate: (_) {},
            onTrajectory: (_) {},
            onEstrusFeedback: onEstrusFeedback,
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  // GitLab #34: a resolved row used to keep the livestock label while its
  // route was null for other asset kinds, so the button was disabled but
  // promised a page. Label and route now follow the asset kind.
  testWidgets('resolved non-livestock row keeps a working primary action',
      (tester) async {
    final navigations = <String>[];
    await tester.pumpWidget(
      MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: AlertWorkbenchDetailSheet(
            item: _item(id: 'fence-r', bucket: 'resolved', asset: 'fence'),
            role: UserRole.owner,
            onMarkRead: (_) async {},
            onDismiss: (_) async {},
            onNavigate: navigations.add,
            onTrajectory: (_) {},
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('联动地图'), findsOneWidget);
    expect(find.text('牛详情'), findsNothing);

    await tester.tap(find.text('联动地图'));
    await tester.pumpAndSettle();
    expect(navigations, isNotEmpty);
    expect(navigations.single, contains('tab=fence'));
  });

  // #100: a resolved device row must show its own asset entry point, never
  // a cattle label pointing at a livestock page that cannot open.
  testWidgets('resolved device row navigates to the device detail page',
      (tester) async {
    final navigations = <String>[];
    await tester.pumpWidget(
      MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: AlertWorkbenchDetailSheet(
            item: _item(id: 'device-r', bucket: 'resolved', asset: 'device'),
            role: UserRole.owner,
            onMarkRead: (_) async {},
            onDismiss: (_) async {},
            onNavigate: navigations.add,
            onTrajectory: (_) {},
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('牛详情'), findsNothing);
    expect(find.text('设备'), findsWidgets);
    // A route exists, so the button must be enabled (no dead disabled state).
    await tester.tap(find.byKey(const Key('alert-primary-action-device-r')));
    await tester.pumpAndSettle();
    expect(navigations.single, '/devices/3');
  });

  // #105: the primary action must pop the bottom sheet before navigating,
  // otherwise the sheet stays stacked on the target page and breaks the
  // back chain.
  testWidgets('primary action pops the sheet before navigating', (tester) async {
    final navigations = <String>[];
    late BuildContext capturedContext;
    await tester.pumpWidget(
      MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: Builder(
            builder: (context) {
              capturedContext = context;
              return TextButton(
                key: const Key('open-sheet'),
                onPressed: () => showAlertWorkbenchDetailSheet(
                  context,
                  item: _item(id: 'pop-1', bucket: 'resolved', asset: 'fence'),
                  role: UserRole.owner,
                  onMarkRead: (_) async {},
                  onDismiss: (_) async {},
                  onNavigate: navigations.add,
                  onTrajectory: (_) {},
                ),
                child: const Text('open'),
              );
            },
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.byKey(const Key('open-sheet')));
    await tester.pumpAndSettle();
    expect(find.text('联动地图'), findsOneWidget);

    await tester.tap(find.text('联动地图'));
    await tester.pumpAndSettle();

    // The sheet closed itself and the route was still delivered.
    expect(find.text('联动地图'), findsNothing);
    expect(navigations.single, contains('tab=fence'));
    expect(capturedContext, isNotNull);
  });

  testWidgets(
    'ESTRUS item shows confirm/reject actions wired to the underlying alertId',
    (tester) async {
      final submissions = <(String alertId, bool confirmed)>[];
      await pumpDetailSheet(
        tester,
        _item(id: 'estrus-1', asset: 'livestock', reasonType: 'ESTRUS'),
        onEstrusFeedback: (alertId, {required confirmed}) async {
          submissions.add((alertId, confirmed));
          return AlertFeedbackResult(
            alertId: alertId,
            verdict: 'CONFIRMED',
          );
        },
      );

      expect(find.text('确认发情'), findsOneWidget);
      expect(find.text('不是发情'), findsOneWidget);
      // NIX-400 follow-up: the sheet localizes severity (previously the raw
      // backend enum 'CRITICAL' leaked into the 关键指标 card). Fixture
      // severity is CRITICAL → 严重, and no raw enum text survives.
      expect(find.text('严重'), findsWidgets);
      expect(find.text('CRITICAL'), findsNothing);

      // Confirm flow reaches the callback with the ESTRUS reason's alertId.
      await tester.tap(find.text('确认发情'));
      await tester.pumpAndSettle();
      expect(find.text('确认发情？'), findsOneWidget);
      await tester.tap(find.text('确认'));
      await tester.pumpAndSettle();

      expect(submissions, hasLength(1));
      expect(submissions.single.$1, '101');
      expect(submissions.single.$2, isTrue);
      expect(find.text('已确认发情'), findsOneWidget);
    },
  );

  testWidgets('non-ESTRUS item shows no estrus confirm/reject actions', (
    tester,
  ) async {
    await pumpDetailSheet(tester, _item());
    expect(find.text('确认发情'), findsNothing);
    expect(find.text('不是发情'), findsNothing);
  });
}
