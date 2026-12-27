import 'dart:io' show File;

import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart' show ByteData, FontLoader;
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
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
  String? status,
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
    status: status,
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

AlertWorkbenchData _data([List<WorkbenchItem>? items]) {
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
    items: items ?? [_item()],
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
          'status': 'NEEDS_ON_SITE',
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
    // Plan T10: the item-level lifecycle status is parsed off the entry.
    expect(data.items.single.status, 'NEEDS_ON_SITE');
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

  // ── Plan T10: NEEDS_ON_SITE tag, summary row, status parsing ──

  RanchAlertSummary summary({int unread = 3, int needsOnSite = 0}) =>
      RanchAlertSummary(
        activeTotal: 14,
        unread: unread,
        critical: 0,
        warning: 0,
        info: 0,
        byGroup: const GroupCounts(),
        byGroupUnread: const GroupCounts(),
        resolved: 0,
        needsOnSite: needsOnSite,
      );

  Future<void> pumpView(
    WidgetTester tester, {
    Locale locale = const Locale('zh'),
    RanchAlertSummary? summary,
    bool compact = false,
    List<WorkbenchItem>? items,
  }) async {
    await tester.pumpWidget(
      MaterialApp(
        locale: locale,
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: AlertWorkbenchView(
            data: _data(items),
            summary: summary,
            compact: compact,
            selectedBucket: 'all',
            selectedAsset: const {'all'},
            onBucket: (_) {},
            onAsset: (_) {},
            onItem: (_) {},
            onLoadMore: () {},
            onRanking: () {},
          ),
        ),
      ),
    );
    await tester.pump();
  }

  Text summaryText(WidgetTester tester) => tester.widget<Text>(
        find.descendant(
          of: find.byKey(const Key('alert-workbench-summary')),
          matching: find.byType(Text),
        ).first,
      );

  testWidgets('NEEDS_ON_SITE item shows the on-site tag', (tester) async {
    await pumpView(tester, items: [_item(status: 'NEEDS_ON_SITE')]);
    expect(find.text('待现场处理'), findsOneWidget);
  });

  testWidgets('items without NEEDS_ON_SITE status show no on-site tag',
      (tester) async {
    // AI observation row: no status at all.
    await pumpView(tester, items: [_item()]);
    expect(find.text('待现场处理'), findsNothing);
    // Plain ACTIVE row.
    await pumpView(tester, items: [_item(status: 'ACTIVE')]);
    expect(find.text('待现场处理'), findsNothing);
  });

  testWidgets('summary row renders current/unread counters (zh)', (
    tester,
  ) async {
    // currentTotal = 14 active + 1 needsOnSite = 15.
    await pumpView(tester, summary: summary(unread: 3, needsOnSite: 1));
    expect(find.byKey(const Key('alert-workbench-summary')), findsOneWidget);
    expect(summaryText(tester).textSpan!.toPlainText(), '15 当前告警 · 3 未读');
  });

  testWidgets('summary row renders current/unread counters (en)', (
    tester,
  ) async {
    await pumpView(
      tester,
      locale: const Locale('en'),
      summary: summary(unread: 3, needsOnSite: 1),
    );
    expect(
      summaryText(tester).textSpan!.toPlainText(),
      '15 current alerts · 3 unread',
    );
  });

  testWidgets('unread counter dims to 55% opacity when zero', (
    tester,
  ) async {
    await pumpView(tester, summary: summary(unread: 0));
    final spans = (summaryText(tester).textSpan! as TextSpan)
        .children!
        .whereType<TextSpan>()
        .toList();
    final unreadSpan = spans.firstWhere((span) => span.text == '0');
    expect(unreadSpan.style!.color, AppColors.danger.withValues(alpha: 0.55));
    // The current counter keeps the full primary color.
    final currentSpan = spans.firstWhere((span) => span.text == '14');
    expect(currentSpan.style!.color, AppColors.primary);
  });

  testWidgets('unread counter uses full danger color when nonzero', (
    tester,
  ) async {
    await pumpView(tester, summary: summary(unread: 3));
    final spans = (summaryText(tester).textSpan! as TextSpan)
        .children!
        .whereType<TextSpan>()
        .toList();
    final unreadSpan = spans.firstWhere((span) => span.text == '3');
    expect(unreadSpan.style!.color, AppColors.danger);
  });

  testWidgets('compact mode never renders the summary row', (tester) async {
    await pumpView(
      tester,
      compact: true,
      summary: summary(unread: 3),
      items: [_item(status: 'NEEDS_ON_SITE')],
    );
    expect(find.byKey(const Key('alert-workbench-summary')), findsNothing);
    // The on-site tag itself renders in compact mode too.
    expect(find.text('待现场处理'), findsOneWidget);
  });

  test('AI observation rows without a status parse with null status', () {
    final data = AlertWorkbenchJson.fromMap(const {
      'items': [
        {
          'id': 'obs-1',
          'bucket': 'observe',
          'title': 'AI observation',
          'asset': {'kind': 'livestock', 'id': '7', 'name': 'SL-9'},
          'reasons': <Map<String, dynamic>>[],
        },
      ],
    });
    expect(data.items.single.status, isNull);
  });

  // ── Issue #168: tile subtitles must not be ellipsized ──
  //
  // On a phone-width (390lp) viewport each bucket tile reserves a ~72px
  // text area. The full subtitle keys ("Breach · epidemic · tamper" ...)
  // overflowed and got cut to "Breach · epid…", so the tiles now use the
  // dedicated short-label keys. These tests pin the rendered (not just
  // localized) behavior: the English short subtitles must be found in full
  // AND their RenderParagraph must not exceed maxLines.
  //
  // Real Roboto/NotoSansSC fonts are loaded in-test (same approach as
  // ranch_summary_tile_test.dart): the default test font renders every
  // glyph as a 1em square, which would falsely wrap the tile labels at
  // this width and throw unrelated RenderFlex overflow assertions. The
  // load happens inside these tests (not setUpAll) so the earlier tests
  // in this file keep the default metrics they were written against.

  Future<void>? _tileTestFonts;

  Future<void> _ensureTileTestFonts() {
    Future<void> loadFont(String family, List<String> paths) async {
      final loader = FontLoader(family);
      for (final path in paths) {
        final bytes = await File(path).readAsBytes();
        loader.addFont(Future.value(ByteData.view(bytes.buffer)));
      }
      await loader.load();
    }

    return _tileTestFonts ??= Future.wait([
      loadFont('Roboto', [
        'assets/fonts/Roboto-Regular.ttf',
        'assets/fonts/Roboto-Medium.ttf',
        'assets/fonts/Roboto-Bold.ttf',
      ]),
      loadFont('NotoSansSC', [
        'assets/fonts/NotoSansSC-Regular.ttf',
        'assets/fonts/NotoSansSC-Medium.ttf',
        'assets/fonts/NotoSansSC-Bold.ttf',
      ]),
    ]);
  }

  testWidgets('en tile subtitles render fully without ellipsis at phone width',
      (tester) async {
    // Real file I/O must run outside the fake-async zone, or the awaited
    // font load never completes and the test hangs until its timeout.
    await tester.runAsync(_ensureTileTestFonts);
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await pumpView(tester, locale: const Locale('en'));

    const shortSubs = [
      'Breach · tamper',
      'Near · offline',
      'AI · no ticket',
    ];
    for (final sub in shortSubs) {
      final matched = find.text(sub);
      expect(matched, findsOneWidget, reason: '$sub must be findable in full');
      final paragraph = tester.renderObject<RenderParagraph>(matched);
      expect(paragraph.didExceedMaxLines, isFalse,
          reason: '$sub must not be ellipsized on a 390lp viewport');
    }
  });

  testWidgets('zh tile subtitles keep the original wording', (tester) async {
    // Same as above: real async I/O needs runAsync under fake async.
    await tester.runAsync(_ensureTileTestFonts);
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await pumpView(tester);

    expect(find.text('越界 · 疫病 · 拆卸'), findsOneWidget);
    expect(find.text('接近 · 低电 · 离线'), findsOneWidget);
    expect(find.text('AI 留意 · 未开单'), findsOneWidget);
    expect(find.text('今日关单'), findsOneWidget);
  });
}
