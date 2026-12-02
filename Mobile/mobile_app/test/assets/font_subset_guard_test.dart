import 'dart:io';

import 'package:flutter_test/flutter_test.dart';

/// Guard against regression of the GitLab issue #4 fix: the bundled
/// NotoSansSC TTFs must stay subsetted (previously ~10.5MB per weight,
/// ~31.6MB total, which froze the first Web visit before any CJK glyph
/// rendered). The subset pipeline lives in tooling/subset_fonts.py.
///
/// Pure file checks (dart:io) — runs anywhere flutter test runs, including
/// CI, no font parsing needed.
void main() {
  // The 2MB ceiling leaves generous headroom over the ~0.34MB per-weight
  // subset output while still catching an accidental re-import of a full
  // NotoSansSC build.
  const maxBytesPerFont = 2 * 1024 * 1024;

  test('bundled NotoSansSC fonts are subsetted (<2MB each)', () {
    final pubspec = File('pubspec.yaml').readAsStringSync();
    final declaredPaths = RegExp(r'assets/fonts/\S+\.ttf')
        .allMatches(pubspec)
        .map((m) => m.group(0)!)
        .toSet();

    final notoPaths = declaredPaths
        .where((p) => p.contains('NotoSansSC-'))
        .toSet()
        .toList()
      ..sort();

    // Three weights are declared in pubspec and shipped as assets.
    expect(notoPaths, hasLength(3), reason: 'pubspec should declare exactly '
        'three NotoSansSC weights, got: $notoPaths');

    for (final path in notoPaths) {
      final file = File(path);
      expect(file.existsSync(), isTrue, reason: 'missing font asset: $path');
      final bytes = file.lengthSync();
      expect(
        bytes,
        lessThan(maxBytesPerFont),
        reason: '$path is ${(bytes / 1024 / 1024).toStringAsFixed(2)}MB — the '
            'full CJK font regressed into the bundle (see '
            'tooling/subset_fonts.py; re-run it instead of replacing assets '
            'with full NotoSansSC TTFs)',
      );
    }
  });
}
