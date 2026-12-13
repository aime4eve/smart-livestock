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

  group('trajectoryQueryTs (#71)', () {
    test('local +08:00 wall clock encodes as true UTC, not fake UTC', () {
      // Parsed with an explicit offset, this is host-TZ independent:
      // 17:00 local (+08:00) is 09:00Z — the old DateTime.utc(dt.year,...)
      // encoding would have emitted 17:00Z (+8h window shift).
      final local = DateTime.parse('2026-12-13T17:00:00+08:00');
      final out = trajectoryQueryTs(local);
      expect(out, '2026-12-13T09:00:00.000Z');
    });

    test('output is always a UTC instant representing the same moment', () {
      final local = DateTime.parse('2026-06-01T00:30:00+08:00');
      final out = trajectoryQueryTs(local);
      final parsed = DateTime.parse(out);
      expect(parsed.isUtc, isTrue);
      expect(parsed.isAtSameMomentAs(local), isTrue);
    });
  });
}
