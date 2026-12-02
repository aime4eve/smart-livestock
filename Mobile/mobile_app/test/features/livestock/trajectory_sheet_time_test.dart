import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/widgets/trajectory_sheet.dart';

// Issue #30: trajectory timestamps must render through the presentation
// timezone chain (user override -> farm -> platform), never the host
// timezone. Fixed UTC inputs + fixed chain offsets pin the expected wall
// clock regardless of the machine running the tests.
void main() {
  tearDown(() {
    setUserOverrideOffsetMinutes(null);
    setFarmChainOffsetMinutes(null);
  });

  group('formatTrajectoryStamp', () {
    test('farm chain UTC+8 renders fixed wall clock (host-TZ independent)',
        () {
      setUserOverrideOffsetMinutes(null);
      setFarmChainOffsetMinutes(480);
      final dt = parseApiTime('2026-11-26T09:21:57Z')!;
      expect(formatTrajectoryStamp(dt), '11-26 17:21:57');
    });

    test('user manual override wins over farm chain', () {
      setUserOverrideOffsetMinutes(0);
      setFarmChainOffsetMinutes(480);
      final dt = parseApiTime('2026-11-26T09:21:57Z')!;
      expect(formatTrajectoryStamp(dt), '11-26 09:21:57');
    });

    test('output never depends on DateTime.toLocal()', () {
      // Same instant + same chain must give the same stamp as a
      // hand-computed UTC+8 wall clock (20:00Z + 8h = 04:00 next day);
      // toLocal() would drift with the host timezone instead.
      setUserOverrideOffsetMinutes(480);
      final dt = parseApiTime('2026-01-01T20:00:00Z')!;
      expect(formatTrajectoryStamp(dt), '01-02 04:00:00');
    });
  });
}
