import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';

/// Public deployment descriptor from `GET /api/v1/deployment-info`
/// (unauthenticated; consumed by the login screen badge).
class DeploymentInfo {
  final String mode; // HOSTED | ONPREM
  final String? runtimeStatus; // ONPREM only: PENDING_ACTIVATION/VALID/EXPIRED/SUSPENDED

  const DeploymentInfo({required this.mode, this.runtimeStatus});

  bool get isOnprem => mode == 'ONPREM';
}

/// REQ-LVS-001.6 backoff schedule: at most three retries per trigger,
/// spaced 2s / 5s / 10s. Failures are silent; login never waits on these.
const deploymentRetryDelays = <Duration>[
  Duration(seconds: 2),
  Duration(seconds: 5),
  Duration(seconds: 10),
];

Future<DeploymentInfo?> fetchDeploymentInfo() async {
  try {
    final data = await ApiClient.instance.get('/deployment-info');
    return DeploymentInfo(
      mode: data['mode'] as String,
      runtimeStatus: data['runtimeStatus'] as String?,
    );
  } catch (e) {
    debugPrint('[deployment-info] fetch failed: $e');
    return null;
  }
}

/// Data-layer retry engine (REQ-LVS-001.3/.6). One trigger runs at most
/// [delays.length] retries with the given backoff and stops early on
/// success; every attempt is logged, nothing is surfaced to the UI.
/// [fetch] and [delays] are injectable so tests run instantly.
Future<DeploymentInfo?> fetchDeploymentInfoWithRetries({
  Future<DeploymentInfo?> Function()? fetch,
  List<Duration>? delays,
  void Function(int attempt, int total)? onRetryScheduled,
}) async {
  final realFetch = fetch ?? fetchDeploymentInfo;
  final schedule = delays ?? deploymentRetryDelays;

  var current = await realFetch();
  if (current != null) return current;

  for (var attempt = 1; attempt <= schedule.length; attempt++) {
    onRetryScheduled?.call(attempt, schedule.length);
    debugPrint(
        '[deployment-info] retry $attempt/${schedule.length} in '
        '${schedule[attempt - 1].inSeconds}s');
    await Future<void>.delayed(schedule[attempt - 1]);
    current = await realFetch();
    if (current != null) {
      debugPrint('[deployment-info] retry $attempt succeeded');
      return current;
    }
  }
  debugPrint(
      '[deployment-info] retries exhausted; will retry on next '
      'foreground / re-login');
  return null;
}

/// autoDispose so the retry trigger #2 (re-entering the login page) rebuilds
/// this provider naturally: leaving the page disposes the attempt, coming
/// back re-fetches within the retry budget. Trigger #1 (app resumed) is
/// wired in [DemoApp] via an invalidation. Failures degrade to null — the
/// badge hides and login never blocks.
final deploymentInfoProvider =
    FutureProvider.autoDispose<DeploymentInfo?>((ref) async {
  return fetchDeploymentInfoWithRetries();
});
