import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';
import 'package:hkt_livestock_agentic/core/models/view_state.dart';
import 'package:hkt_livestock_agentic/features/highfi/widgets/highfi_status_chip.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations_en.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations_zh.dart';

/// GitLab #101: the view-state chip rendered hardcoded Chinese, so an English
/// build showed「离线」in the map popup.
void main() {
  tearDown(() => L10n.update(const Locale('zh')));

  Widget wrap(Widget child) => MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(body: child),
      );

  testWidgets('offline chip follows the active locale', (tester) async {
    L10n.update(const Locale('en'));
    await tester.pumpWidget(wrap(HighfiStatusChip.fromViewState(viewState: ViewState.offline)));
    await tester.pumpAndSettle();
    expect(find.text('Offline'), findsOneWidget);
    expect(find.text('离线'), findsNothing);

    L10n.update(const Locale('zh'));
    await tester.pumpWidget(wrap(HighfiStatusChip.fromViewState(viewState: ViewState.offline)));
    await tester.pumpAndSettle();
    expect(find.text('离线'), findsOneWidget);
  });

  testWidgets('every view state is localized', (tester) async {
    const expectedEn = {
      ViewState.normal: 'Normal',
      ViewState.loading: 'Loading',
      ViewState.empty: 'Empty',
      ViewState.error: 'Error',
      ViewState.forbidden: 'No permission',
      ViewState.offline: 'Offline',
    };
    L10n.update(const Locale('en'));
    for (final entry in expectedEn.entries) {
      await tester.pumpWidget(wrap(HighfiStatusChip.fromViewState(viewState: entry.key)));
      await tester.pumpAndSettle();
      expect(find.text(entry.value), findsOneWidget,
          reason: 'state ${entry.key} must use the English copy');
    }
  });

  // GitLab #80/#101 acceptance: no hardcoded Chinese prefixes left in lib/.
  // Kept as a source-level guard so the regression cannot come back silently.
  test('no hardcoded failure prefixes remain in lib', () {
    final offenders = <String>[];
    final dir = Directory('lib');
    final pattern = RegExp(r"'[^']*(加载失败|更新失败|操作失败|删除失败|移除失败|保存失败|创建失败)");
    for (final entity in dir.listSync(recursive: true)) {
      if (entity is! File || !entity.path.endsWith('.dart')) continue;
      if (entity.path.contains('/l10n/gen/')) continue;
      final lines = entity.readAsLinesSync();
      for (var i = 0; i < lines.length; i++) {
        final line = lines[i];
        final trimmed = line.trimLeft();
        if (trimmed.startsWith('//')) continue;
        if (pattern.hasMatch(line)) offenders.add('${entity.path}:${i + 1}');
      }
    }
    expect(offenders, isEmpty, reason: 'localize these: $offenders');
  });
}
