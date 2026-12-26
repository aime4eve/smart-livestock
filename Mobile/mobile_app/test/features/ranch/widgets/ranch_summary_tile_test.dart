import 'dart:io' show File;

import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart' show FontLoader, ByteData;
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_theme.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_summary_tile.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Plan T9 widget tests for the shared summary tile: mini-row breakdown
/// layout (label left / number right), amber separator row, muted
/// zero-state surface, and zh/en completeness at 390 logical width
/// (token mapping doc §1.3 A / prototype `-C*.png` baselines).
///
/// Tile labels are caller-supplied strings, so the fixtures use the arb
/// values verbatim (zh + en) and assert against the same literals. The real
/// Roboto/NotoSansSC fonts are loaded so the 390-width completeness checks
/// measure true glyph widths (the default test font is a 1em-per-glyph
/// square that would falsely overflow Latin text).

Future<void> _loadFont(String family, List<String> paths) async {
  final loader = FontLoader(family);
  for (final path in paths) {
    final bytes = await File(path).readAsBytes();
    loader.addFont(Future.value(ByteData.view(bytes.buffer)));
  }
  await loader.load();
}

Future<void> _loadFonts() => Future.wait([
      _loadFont('Roboto', [
        'assets/fonts/Roboto-Regular.ttf',
        'assets/fonts/Roboto-Medium.ttf',
        'assets/fonts/Roboto-Bold.ttf',
      ]),
      _loadFont('NotoSansSC', [
        'assets/fonts/NotoSansSC-Regular.ttf',
        'assets/fonts/NotoSansSC-Medium.ttf',
        'assets/fonts/NotoSansSC-Bold.ttf',
      ]),
    ]);

Future<void> _pump390(
  WidgetTester tester,
  Locale locale,
  List<RanchSummaryTile> tiles,
) async {
  tester.view.physicalSize = const Size(390, 844);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.resetPhysicalSize);
  addTearDown(tester.view.resetDevicePixelRatio);

  await tester.pumpWidget(
    MaterialApp(
      theme: AppTheme.light(),
      locale: locale,
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: Scaffold(
        body: Padding(
          // Mirror the overview section: page gutters 12 (AppSpacing.md) +
          // 7px tile gaps, and IntrinsicHeight so tiles take their intrinsic
          // height just like the real section (min 76).
          padding: const EdgeInsets.symmetric(horizontal: 12),
          child: IntrinsicHeight(
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                for (var i = 0; i < tiles.length; i++) ...[
                  if (i > 0) const SizedBox(width: 7),
                  Expanded(child: tiles[i]),
                ],
              ],
            ),
          ),
        ),
      ),
    ),
  );
}

/// Every text row must fit on one line at this width — the prototype
/// renders mini rows with `white-space: nowrap` and the acceptance requires
/// no truncation in either language.
void _expectNoTruncation(WidgetTester tester) {
  for (final paragraph
      in tester.renderObjectList<RenderParagraph>(find.byType(Text))) {
    expect(
      paragraph.didExceedMaxLines,
      isFalse,
      reason: 'text "${paragraph.text}" was truncated at 390 width',
    );
  }
}

/// The three overview tiles in the "current" demo state (fence 5 = 1/1/3,
/// health 0, device 9 = offline 7 / link 2 + amber "needs on-site 2").
List<RanchSummaryTile> _currentTiles({
  required String Function(String zh, String en) t,
}) {
  return [
    RanchSummaryTile(
      colored: true,
      c1: AppColors.tileRed1,
      c2: AppColors.tileRed2,
      label: t('围栏', 'Fence'),
      big: '5',
      miniRows: [
        RanchTileMiniRow(t('接近', 'Near'), '1'),
        RanchTileMiniRow(t('刚离开', 'Just left'), '1'),
        RanchTileMiniRow(t('远离', 'Far'), '3'),
      ],
    ),
    RanchSummaryTile(
      colored: false,
      c1: AppColors.tileOrange1,
      c2: AppColors.tileOrange2,
      label: t('健康', 'Health'),
      big: '0',
      miniRows: [RanchTileMiniRow(t('暂无异常', 'No anomalies'), '')],
    ),
    RanchSummaryTile(
      colored: true,
      c1: AppColors.tileOrange1,
      c2: AppColors.tileOrange2,
      label: t('设备', 'Devices'),
      big: '9',
      miniRows: [
        RanchTileMiniRow(t('离线', 'Offline'), '7'),
        RanchTileMiniRow(t('链路', 'Link'), '2'),
      ],
      amberRow: RanchTileMiniRow(t('待现场处理', 'On-site'), '2'),
    ),
  ];
}

void main() {
  setUpAll(() async {
    await _loadFonts();
  });

  testWidgets('current-state tiles render at 390 in Chinese without overflow',
      (tester) async {
    await _pump390(tester, const Locale('zh'), _currentTiles(
      t: (zh, _) => zh,
    ));

    expect(tester.takeException(), isNull);
    _expectNoTruncation(tester);

    // Head line: label left + big number right.
    expect(find.text('围栏'), findsOneWidget);
    expect(find.text('5'), findsOneWidget);
    // Fence stage rows with counts (sum 1+1+3 == 5).
    expect(find.text('接近'), findsOneWidget);
    expect(find.text('刚离开'), findsOneWidget);
    expect(find.text('远离'), findsOneWidget);
    expect(find.text('1'), findsNWidgets(2));
    expect(find.text('3'), findsOneWidget);
    // Zero tile keeps the single numberless empty-state row.
    expect(find.text('暂无异常'), findsOneWidget);
    // Device rows + amber separator row.
    expect(find.text('离线'), findsOneWidget);
    expect(find.text('7'), findsOneWidget);
    expect(find.text('链路'), findsOneWidget);
    expect(find.text('2'), findsNWidgets(2));
    expect(find.text('待现场处理'), findsOneWidget);

    // Minimum tile height (token mapping A-1).
    for (final tile in find.byType(RanchSummaryTile).evaluate()) {
      final size = tester.getSize(find.byWidget(tile.widget));
      expect(size.height, greaterThanOrEqualTo(76));
    }
  });

  testWidgets('same three tiles in English without overflow', (tester) async {
    await _pump390(tester, const Locale('en'), _currentTiles(
      t: (_, en) => en,
    ));

    expect(tester.takeException(), isNull);
    _expectNoTruncation(tester);

    expect(find.text('Fence'), findsOneWidget);
    expect(find.text('Near'), findsOneWidget);
    expect(find.text('Just left'), findsOneWidget);
    expect(find.text('Far'), findsOneWidget);
    expect(find.text('No anomalies'), findsOneWidget);
    expect(find.text('Offline'), findsOneWidget);
    expect(find.text('Link'), findsOneWidget);
    expect(find.text('On-site'), findsOneWidget);
  });

  testWidgets('amber separator row only renders when provided',
      (tester) async {
    await _pump390(tester, const Locale('zh'), [
      const RanchSummaryTile(
        colored: true,
        c1: AppColors.tileOrange1,
        c2: AppColors.tileOrange2,
        label: '设备',
        big: '3',
        miniRows: [RanchTileMiniRow('离线', '3')],
      ),
    ]);
    expect(tester.takeException(), isNull);
    expect(find.text('待现场处理'), findsNothing);
  });

  testWidgets('amber separator row: regular-weight label, w800 number',
      (tester) async {
    // Like the regular mini rows the label is regular weight (prototype
    // .tsub-label); only the number is w800 (.tsub-n).
    await _pump390(tester, const Locale('zh'), [
      const RanchSummaryTile(
        colored: true,
        c1: AppColors.tileOrange1,
        c2: AppColors.tileOrange2,
        label: '设备',
        big: '9',
        miniRows: [
          RanchTileMiniRow('离线', '7'),
          RanchTileMiniRow('链路', '2'),
        ],
        amberRow: RanchTileMiniRow('待现场处理', '2'),
      ),
    ]);
    expect(tester.takeException(), isNull);

    final labelStyle =
        tester.widget<Text>(find.text('待现场处理')).style;
    expect(labelStyle?.fontWeight, FontWeight.w400);
    final numberStyle = tester
        .widget<Text>(
          find.descendant(
            of: find.byType(RanchSummaryTile),
            matching: find.text('2'),
          ).last,
        )
        .style;
    expect(numberStyle?.fontWeight, FontWeight.w800);
  });

  testWidgets('zero-state fence tile renders the numberless clear row on the '
      'muted surface', (tester) async {
    await _pump390(tester, const Locale('zh'), [
      const RanchSummaryTile(
        colored: false,
        c1: AppColors.tileRed1,
        c2: AppColors.tileRed2,
        label: '围栏',
        big: '0',
        miniRows: [RanchTileMiniRow('无越界', '')],
      ),
    ]);

    expect(tester.takeException(), isNull);
    _expectNoTruncation(tester);
    expect(find.text('无越界'), findsOneWidget);
    // Zero tile sits on surfaceMuted (token mapping A-8).
    final rendering = tester.renderObject<RenderDecoratedBox>(
      find.descendant(
        of: find.byType(RanchSummaryTile),
        matching: find.byType(DecoratedBox),
      ),
    );
    final decoration = rendering.decoration as BoxDecoration;
    expect(decoration.color, AppColors.surfaceMuted);
  });

  testWidgets('fence stage rows sum to the big number (data contract)',
      (tester) async {
    const stageRows = [1, 1, 3];
    final sum = stageRows.fold<int>(0, (a, b) => a + b);
    await _pump390(tester, const Locale('zh'), [
      RanchSummaryTile(
        colored: true,
        c1: AppColors.tileRed1,
        c2: AppColors.tileRed2,
        label: '围栏',
        big: '$sum',
        miniRows: [
          RanchTileMiniRow('接近', '${stageRows[0]}'),
          RanchTileMiniRow('刚离开', '${stageRows[1]}'),
          RanchTileMiniRow('远离', '${stageRows[2]}'),
        ],
      ),
    ]);

    // The three stage values and the head number all render; the sum shown
    // in the head equals the row values.
    expect(find.text('$sum'), findsOneWidget);
    expect(find.text('1'), findsNWidgets(2));
    expect(find.text('3'), findsOneWidget);
  });

  testWidgets('tap callback fires (fence-tab alert tile entry)',
      (tester) async {
    var taps = 0;
    await _pump390(tester, const Locale('zh'), [
      RanchSummaryTile(
        colored: true,
        c1: AppColors.tileRed1,
        c2: AppColors.tileRed2,
        label: '告警',
        big: '5',
        miniRows: const [
          RanchTileMiniRow('接近', '1'),
          RanchTileMiniRow('刚离开', '1'),
          RanchTileMiniRow('远离', '3'),
        ],
        onTap: () => taps++,
      ),
    ]);

    await tester.tap(find.byType(RanchSummaryTile));
    expect(taps, 1);
  });

  testWidgets(
      'visual self-check (plan T9 §7.4): tile sizes and per-row truncation '
      'for the current / needs-on-site / presence demo states', (tester) async {
    // Current + needs-on-site state in one row (the device tile carries the
    // amber row); the presence state is asserted end-to-end by
    // ranch_page_presence_entry_test.dart.
    await _pump390(tester, const Locale('zh'), _currentTiles(
      t: (zh, _) => zh,
    ));
    expect(tester.takeException(), isNull);

    final log = StringBuffer('\n[visual self-check @ 390 logical width]\n');
    for (final element in find.byType(RanchSummaryTile).evaluate()) {
      final size = tester.getSize(find.byWidget(element.widget));
      final label = tester.widget<Text>(
        find.descendant(
          of: find.byWidget(element.widget),
          matching: find.byType(Text),
        ).first,
      );
      log.writeln(
          'tile "${label.data}" size=${size.width.toStringAsFixed(1)}x${size.height.toStringAsFixed(1)}');
    }
    for (final paragraph
        in tester.renderObjectList<RenderParagraph>(find.byType(Text))) {
      log.writeln(
          'row "${paragraph.text}" didExceedMaxLines=${paragraph.didExceedMaxLines}');
    }
    // ignore: avoid_print
    print(log);

    _expectNoTruncation(tester);
  });
}
