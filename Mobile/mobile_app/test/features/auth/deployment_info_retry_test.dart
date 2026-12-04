import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/auth/data/deployment_info.dart';

void main() {
  const instant = [Duration.zero, Duration.zero, Duration.zero];
  const info = DeploymentInfo(mode: 'HOSTED');

  test('first fetch success: no retries, no backoff waits', () async {
    var calls = 0;
    var scheduled = <int>[];
    final result = await fetchDeploymentInfoWithRetries(
      fetch: () async {
        calls++;
        return info;
      },
      delays: instant,
      onRetryScheduled: (attempt, total) => scheduled.add(attempt),
    );
    expect(result, same(info));
    expect(calls, 1);
    expect(scheduled, isEmpty);
  });

  test('retry succeeds on the second fetch (one backoff step)', () async {
    var calls = 0;
    var scheduled = <int>[];
    final result = await fetchDeploymentInfoWithRetries(
      fetch: () async {
        calls++;
        return calls >= 2 ? info : null;
      },
      delays: instant,
      onRetryScheduled: (attempt, total) => scheduled.add(attempt),
    );
    expect(result, same(info));
    expect(calls, 2);
    expect(scheduled, [1]);
  });

  test('exhausts the three retries and returns null silently', () async {
    var calls = 0;
    var scheduled = <int>[];
    final result = await fetchDeploymentInfoWithRetries(
      fetch: () async {
        calls++;
        return null;
      },
      delays: instant,
      onRetryScheduled: (attempt, total) {
        scheduled.add(attempt);
        expect(total, 3);
      },
    );
    expect(result, isNull);
    expect(calls, 4); // first attempt + 3 retries (REQ-LVS-001.6 cap)
    expect(scheduled, [1, 2, 3]);
  });

  test('default schedule is the 2s/5s/10s backoff', () {
    expect(
      deploymentRetryDelays,
      [const Duration(seconds: 2), const Duration(seconds: 5), const Duration(seconds: 10)],
    );
  });
}
