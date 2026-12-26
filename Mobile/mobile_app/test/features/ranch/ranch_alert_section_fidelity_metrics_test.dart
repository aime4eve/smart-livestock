// Numeric fidelity lock for the overview "current alerts" section against
// the finalised prototype (option C of
// docs/prototypes/2026-12-25-alert-count-ui-design.html).
//
// Every expected value below is the prototype's own computed value,
// measured in a headless browser at 390 logical width: tile 76 high with the
// content inset 11 from the left / 9 from the top edge (1px border + 10 / 8
// padding on colored and plain tiles alike), head line 18, mini rows 11.2
// spaced 1 apart, amber row 2 below the previous row, header bar 3x11 with
// a 6px gap, no legend row, presence row 7 under the tiles. Glyph-width
// dependent positions are deliberately not asserted: the test font differs
// from the device font, and the prototype does not constrain them either.
import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/ranch_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_summary_tile.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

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

/// The prototype's demo data: fence 5 (1 / 1 / 3), health 0, device 9
/// (offline 7 / link 2), unread 11 — "current" demo state, plus the two
/// optional segments of the "needs on-site" and "presence" demo states.
RanchAlertSummary _summary({int needsOnSite = 0, int presence = 0}) =>
    RanchAlertSummary(
      activeTotal: 14 + presence,
      unread: 11 + presence,
      critical: 5,
      warning: 9 + presence,
      info: 0,
      byGroup: GroupCounts(fence: 5, health: 0, device: 9, presence: presence),
      byGroupUnread: const GroupCounts(),
      resolved: 0,
      fenceBreakdown: const FenceBreakdown(
        approaching: 1,
        justLeft: 1,
        far: 3,
      ),
      deviceBreakdown: DeviceBreakdown(
        offline: 7,
        linkQuality: 2,
        needsOnSite: needsOnSite,
      ),
    );

Future<void> _pumpPage(WidgetTester tester, RanchAlertSummary summary) async {
  tester.view.physicalSize = const Size(390, 1600);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.resetPhysicalSize);
  addTearDown(tester.view.resetDevicePixelRatio);

  final router = GoRouter(
    initialLocation: '/',
    routes: [
      GoRoute(
        path: '/',
        builder: (_, __) => const Scaffold(body: RanchPage()),
      ),
    ],
  );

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
        child: MaterialApp.router(
          routerConfig: router,
          locale: const Locale('zh'),
          localizationsDelegates: AppLocalizations.localizationsDelegates,
          supportedLocales: AppLocalizations.supportedLocales,
        ),
      ),
    );
    for (var i = 0; i < 8; i++) {
      await tester.pump(const Duration(milliseconds: 120));
    }
  },
      () => MockClient(
            (req) async => http.Response(
              jsonEncode({'code': 'OK', 'data': const {}}),
              200,
              headers: {'content-type': 'application/json; charset=utf-8'},
            ),
          ));
}

/// Collects "measured vs prototype" lines and fails once with every
/// mismatch, so one run shows the whole deviation table.
class _Metrics {
  final lines = <String>[];
  final failures = <String>[];

  /// [lineBox] widens the tolerance for text line boxes: the Flutter engine
  /// rounds a line's ascent / descent to whole pixels, so a 12 x 1.2 line is
  /// 14 (prototype 14.4) and an 8 x 1.4 line is 11 (prototype 11.2).
  void close(String name, double actual, double expected,
      {bool lineBox = false}) {
    final ok = (actual - expected).abs() <= (lineBox ? 0.5 : 0.05);
    lines.add('${ok ? '  ok  ' : ' FAIL '} $name: measured '
        '${actual.toStringAsFixed(2)} / prototype ${expected.toStringAsFixed(2)}');
    if (!ok) {
      failures.add('$name: measured ${actual.toStringAsFixed(2)}, '
          'prototype ${expected.toStringAsFixed(2)}');
    }
  }

  void same<T>(String name, T actual, T expected) {
    final ok = actual == expected;
    lines.add('${ok ? '  ok  ' : ' FAIL '} $name: measured $actual / '
        'prototype $expected');
    if (!ok) failures.add('$name: measured $actual, prototype $expected');
  }

  void report() {
    debugPrint(lines.join('\n'));
    expect(
      failures,
      isEmpty,
      reason: 'fidelity deviations:\n${failures.join('\n')}',
    );
  }
}

Rect _rect(WidgetTester tester, Finder finder) => tester.getRect(finder);

/// Global rects of a Row's direct children.
List<Rect> _rowChildren(WidgetTester tester, Finder rowFinder) {
  final out = <Rect>[];
  tester.element(rowFinder).visitChildren((child) {
    final box = child.renderObject;
    if (box is RenderBox) {
      out.add(box.localToGlobal(Offset.zero) & box.size);
    }
  });
  return out;
}

final _container = find.byWidgetPredicate(
  (w) => w is Container && w.decoration is BoxDecoration,
);

BoxDecoration _decoration(WidgetTester tester, Finder finder) =>
    tester.widget<Container>(finder).decoration! as BoxDecoration;

TextStyle _style(WidgetTester tester, Finder textFinder) =>
    tester.widget<Text>(textFinder).style ?? const TextStyle();

int _argb(Color? c) => c!.toARGB32();

String _hex(List<Color> colors) => colors.map(_argb).join(',');

Future<_Metrics> _measureSection(
  WidgetTester tester,
  RanchAlertSummary summary,
) async {
  await _pumpPage(tester, summary);
  final m = _Metrics();

  // ── Header row ────────────────────────────────────────────────────────
  final title = find.text('当前告警');
  final headerRow = find.ancestor(of: title, matching: find.byType(Row)).first;
  final header = _rowChildren(tester, headerRow);
  // Row children: [bar, gap, title, spacer, total].
  m.same('header.bar size', header[0].size, const Size(3, 11));
  m.close('header.bar→title gap', header[2].left - header[0].right, 6);
  final bar = _decoration(
    tester,
    find.descendant(of: headerRow, matching: find.byType(Container)).first,
  );
  m.same('header.bar colour', _argb(bar.color), _argb(AppColors.danger));
  final titleStyle = _style(tester, title);
  m.same('header.title font size', titleStyle.fontSize, 12.0);
  m.same('header.title weight', titleStyle.fontWeight, FontWeight.w800);
  final effectiveTitle = DefaultTextStyle.of(tester.element(title))
      .style
      .merge(titleStyle);
  m.same('header.title colour', _argb(effectiveTitle.color),
      _argb(AppColors.textPrimary));
  final right = find.text('共 ${summary.currentTotal} 起 · 点击进入');
  final rightStyle = _style(tester, right);
  m.same('header.total font size', rightStyle.fontSize, 10.0);
  m.same(
    'header.total colour',
    _argb(rightStyle.color),
    _argb(AppColors.textSecondary),
  );

  // ── Tiles ─────────────────────────────────────────────────────────────
  final tiles = find.byType(RanchSummaryTile);
  final tileRects = [for (var i = 0; i < 3; i++) _rect(tester, tiles.at(i))];
  m.close(
    'header→tiles gap',
    tileRects[0].top - _rect(tester, headerRow).bottom,
    7,
  );
  for (var i = 0; i < 3; i++) {
    m.close('tile[$i].height', tileRects[i].height, 76);
    m.close('tile[$i].width', tileRects[i].width, 117.33);
  }
  m.close('tiles.gap 0→1', tileRects[1].left - tileRects[0].right, 7);

  const labels = ['围栏', '健康', '设备'];
  const bigs = ['5', '0', '9'];
  const rowLabels = [
    ['接近', '刚离开', '远离'],
    ['暂无异常'],
    ['离线', '链路'],
  ];
  for (var i = 0; i < 3; i++) {
    final tile = tiles.at(i);
    final r = tileRects[i];
    final colored = i != 1;
    final label = find.descendant(of: tile, matching: find.text(labels[i]));
    final big = find.descendant(of: tile, matching: find.text(bigs[i]));
    final labelRect = _rect(tester, label);
    final bigRect = _rect(tester, big);
    // 1px border + 10 / 8 padding on every tile, colored or not.
    m.close('tile[$i].content inset left', labelRect.left - r.left, 11);
    m.close('tile[$i].content inset top', labelRect.top - r.top, 10.8,
        lineBox: true);
    m.close('tile[$i].label line height', labelRect.height, 14.4,
        lineBox: true);
    m.close('tile[$i].big top', bigRect.top - r.top, 9);
    m.close('tile[$i].big height', bigRect.height, 18);
    m.close('tile[$i].big right inset', r.right - bigRect.right, 11);

    final labelStyle = _style(tester, label);
    final bigStyle = _style(tester, big);
    m.same('tile[$i].label font size', labelStyle.fontSize, 12.0);
    m.same('tile[$i].label weight', labelStyle.fontWeight, FontWeight.w700);
    m.same('tile[$i].label letter spacing', labelStyle.letterSpacing, 0.3);
    m.same('tile[$i].label line height', labelStyle.height, 1.2);
    m.same(
      'tile[$i].label colour',
      _argb(labelStyle.color),
      colored ? 0xE6FFFFFF : _argb(AppColors.textSecondary),
    );
    m.same('tile[$i].big font size', bigStyle.fontSize, 18.0);
    m.same('tile[$i].big weight', bigStyle.fontWeight, FontWeight.w800);
    m.same(
      'tile[$i].big colour',
      _argb(bigStyle.color),
      colored ? 0xFFFFFFFF : _argb(AppColors.textPrimary),
    );

    final deco = _decoration(tester, _decoratedBoxOf(tile));
    final border = deco.border;
    m.same('tile[$i].border width', border?.top.width, 1.0);
    m.same(
      'tile[$i].border colour',
      border?.top.color.toARGB32(),
      colored ? 0x00000000 : _argb(AppColors.border),
    );
    final gradient = deco.gradient;
    if (colored) {
      m.same(
        'tile[$i].gradient',
        gradient is LinearGradient ? _hex(gradient.colors) : null,
        i == 0
            ? _hex(const [AppColors.tileRed1, AppColors.tileRed2])
            : _hex(const [AppColors.tileOrange1, AppColors.tileOrange2]),
      );
      m.same(
        'tile[$i].shadow',
        deco.boxShadow?.single.color.toARGB32(),
        0x1A000000,
      );
    } else {
      m.same('tile[$i].surface', _argb(deco.color), _argb(AppColors.surfaceMuted));
    }
    m.same('tile[$i].radius', deco.borderRadius, BorderRadius.circular(12));

    Rect? previous;
    for (final text in rowLabels[i]) {
      final row = _rect(
        tester,
        find.descendant(of: tile, matching: find.text(text)),
      );
      m.close('tile[$i]."$text" line height', row.height, 11.2,
          lineBox: true);
      if (previous == null) {
        m.close('tile[$i].first row below head', row.top - bigRect.bottom, 2);
      } else {
        m.close('tile[$i]."$text" row gap', row.top - previous.bottom, 1);
      }
      previous = row;
    }
  }
  // A number sits 6 after its label and is right-aligned to the content box.
  final device = tiles.at(2);
  final offlineLabelRect = _rect(
    tester,
    find.descendant(of: device, matching: find.text('离线')),
  );
  final offlineValue = find.descendant(of: device, matching: find.text('7'));
  final offlineValueRect = _rect(tester, offlineValue);
  m.close('tile[2]."离线" value gap',
      offlineValueRect.left - offlineLabelRect.right, 6);
  m.close(
    'tile[2]."离线" value right inset',
    tileRects[2].right - offlineValueRect.right,
    11,
  );
  m.same(
    'tile[2]."离线" value font size',
    _style(tester, offlineValue).fontSize,
    8.0,
  );
  m.same(
    'tile[2]."离线" value weight',
    _style(tester, offlineValue).fontWeight,
    FontWeight.w800,
  );
  final offlineLabelStyle =
      _style(tester, find.descendant(of: device, matching: find.text('离线')));
  m.same('tile[2]."离线" label colour', _argb(offlineLabelStyle.color),
      0xD9FFFFFF);

  // ── No legend row under the tiles (option C hides it) ────────────────
  m.same(
    'legend row absent',
    find.textContaining('副标 = 告警构成拆解').evaluate().length,
    0,
  );

  m.report();
  return m;
}

Finder _decoratedBoxOf(Finder of) =>
    find.descendant(of: of, matching: _container).first;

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

  testWidgets(
      'overview section matches the prototype metrics (current state)',
      (tester) async {
    await _measureSection(tester, _summary());
  });

  testWidgets(
      'amber separator row matches the prototype metrics (needs state)',
      (tester) async {
    final m = await _measureSection(tester, _summary(needsOnSite: 2));
    final tile = find.byType(RanchSummaryTile).at(2);
    final linkRow = _rect(
      tester,
      find.descendant(of: tile, matching: find.text('链路')),
    );
    final amberLabel = find.descendant(
      of: tile,
      matching: find.text('待现场处理'),
    );
    final amberBox = find
        .ancestor(of: amberLabel, matching: _container)
        .first;
    final amberRect = _rect(tester,
        find.descendant(of: amberBox, matching: find.byType(DecoratedBox)).first);
    // gap 1 (tile-sub) + margin-top 1 = 2 between the last mini row and the
    // separator; border 1 + padding 1 = 2 before its text.
    m.close('amber row below last mini row', amberRect.top - linkRow.bottom, 2);
    m.close(
      'amber text top inset',
      _rect(tester, amberLabel).top - amberRect.top,
      2,
    );
    m.close('amber row height', amberRect.height, 13.19, lineBox: true);
    final container = tester.widget<Container>(amberBox);
    m.same('amber border top width',
        (container.decoration! as BoxDecoration).border!.top.width, 1.0);
    m.same(
      'amber border top colour',
      _argb(
          ((container.decoration! as BoxDecoration).border! as Border).top.color),
      0x59FFFFFF,
    );
    final labelStyle = _style(tester, amberLabel);
    m.same('amber label colour', _argb(labelStyle.color), 0xD9FFE0A3);
    m.same('amber label weight', labelStyle.fontWeight, FontWeight.w400);
    final value = find.descendant(of: amberBox, matching: find.text('2'));
    final valueStyle = _style(tester, value);
    m.same('amber value colour', _argb(valueStyle.color), 0xFFFFE0A3);
    m.same('amber value weight', valueStyle.fontWeight, FontWeight.w800);
    m.report();
  });

  testWidgets('presence entry row matches the prototype metrics',
      (tester) async {
    await _measureSection(tester, _summary(presence: 1));
    final m = _Metrics();
    final tilesBottom =
        _rect(tester, find.byType(RanchSummaryTile).at(1)).bottom;
    final label = find.text('出场');
    final row = find.ancestor(of: label, matching: find.byType(InkWell)).first;
    final box = _decoratedBoxOf(row);
    final boxRect = _rect(tester, box);
    m.close('presence row below tiles', boxRect.top - tilesBottom, 7);
    // Inner row: [dot, gap, label, gap, count, gap, sub, chevron] — the dot
    // sits 11 in from the row's left edge (1px border + 10px padding).
    final inner = _rowChildren(
      tester,
      find.descendant(of: box, matching: find.byType(Row)).first,
    );
    m.close('presence dot left inset', inner[0].left - boxRect.left, 11);
    m.same('presence dot size', inner[0].size, const Size(6, 6));
    final count = find.descendant(of: row, matching: find.text('1'));
    final sub = find.descendant(
      of: row,
      matching: find.text('离群 / 待归栏 · 点进告警中心'),
    );
    expect(sub, findsOneWidget, reason: 'presence sub carries the hint');
    final chevron = find.descendant(of: row, matching: find.text('›'));
    m.close('presence label→count gap',
        _rect(tester, count).left - _rect(tester, label).right, 6);
    m.close('presence count→sub gap',
        _rect(tester, sub).left - _rect(tester, count).right, 6);
    m.close('presence chevron right inset',
        boxRect.right - _rect(tester, chevron).right, 11);
    m.same('presence label font size', _style(tester, label).fontSize, 11.0);
    m.same('presence label weight', _style(tester, label).fontWeight,
        FontWeight.w800);
    m.same('presence label colour', _argb(_style(tester, label).color),
        _argb(AppColors.textPrimary));
    m.same('presence count font size', _style(tester, count).fontSize, 14.0);
    m.same('presence count colour', _argb(_style(tester, count).color),
        _argb(AppColors.warningStrong));
    m.same('presence sub font size', _style(tester, sub).fontSize, 9.0);
    m.same('presence sub colour', _argb(_style(tester, sub).color),
        _argb(AppColors.textSecondary));
    m.same(
        'presence chevron font size', _style(tester, chevron).fontSize, 13.0);
    final deco = _decoration(tester, box);
    m.same('presence surface', _argb(deco.color), _argb(AppColors.surfaceAlt));
    m.same('presence border colour',
        _argb((deco.border! as Border).top.color), _argb(AppColors.border));
    m.same('presence radius', deco.borderRadius, BorderRadius.circular(10));
    m.same(
      'presence padding',
      tester.widget<Container>(box).padding,
      const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
    );
    m.report();
  });
}
