import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';

// Issue #168: the severe-alert sheet row parsed the UTC API string with
// DateTime.tryParse and rendered the UTC wall clock, one day off from the
// local times shown by the alert list/detail. The row must go through the
// shared parseApiTime entry point; this pins the string-in → text-out
// contract of formatSevereAlertOccurredAt.

void main() {
  setUp(() {
    // Fixed UTC+8 so the expected local wall clock is deterministic
    // regardless of the machine running the tests.
    setUserOverrideOffsetMinutes(480);
  });

  tearDown(() {
    setUserOverrideOffsetMinutes(null);
  });

  test('UTC 时间串按活跃时区偏移换算为 M/d HH:mm', () {
    expect(
      formatSevereAlertOccurredAt('2026-12-25T01:29:00Z', '未知'),
      '12/25 09:29',
    );
  });

  test('空串与无法解析的串回退到未知文案', () {
    expect(formatSevereAlertOccurredAt('', '未知'), '未知');
    expect(formatSevereAlertOccurredAt('not-a-time', '未知'), '未知');
    expect(formatSevereAlertOccurredAt(null, '未知'), '未知');
  });
}
