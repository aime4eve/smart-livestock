import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_repository.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_transport.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';

class _FakeTransport implements SignalRealtimeTransport {
  _FakeTransport({this.fail = false, this.supported = false});

  final bool fail;
  @override
  final bool supported;
  final List<String> startedCursors = [];
  int closeCount = 0;
  bool connected = false;
  void Function(SignalSseMessage message)? messageHandler;

  @override
  bool get isActive => connected;

  @override
  void start({
    required String farmId,
    required String cursor,
    required void Function(SignalSseMessage message) onMessage,
  }) {
    startedCursors.add(cursor);
    messageHandler = onMessage;
    Future<void>.microtask(() {
      if (fail) {
        onMessage(const SignalSseMessage(SignalSseControl.failed));
      } else {
        connected = true;
        onMessage(const SignalSseMessage(SignalSseControl.connected));
        onMessage(const SignalSseMessage(SignalSseControl.changed));
      }
    });
  }

  @override
  void close() {
    closeCount++;
    connected = false;
    messageHandler = null;
  }
}

class _FakeSessionController extends SessionController {
  @override
  AppSession build() => const AppSession.authenticated(
    role: UserRole.owner,
    accessToken: 'test-token',
    userId: 9,
    tenantId: 1,
    activeFarmId: '1',
  );
}

/// Session controller whose active farm can be changed between rebuilds.
String _mutableFarmId = '1';

class _MutableSessionController extends SessionController {
  @override
  AppSession build() => AppSession.authenticated(
    role: UserRole.owner,
    accessToken: 'test-token',
    userId: 9,
    tenantId: 1,
    activeFarmId: _mutableFarmId,
  );
}

class _FakeSignalRepository implements SignalRepository {
  _FakeSignalRepository({
    this.forbidMap = false,
    this.cursorTooOldOnCall = 2,
    this.gateOnCall,
    this.failingMapCalls = 0,
  });

  /// When true, every map fetch is refused the way the backend refuses an
  /// identity without farm-signal access (403 AUTH_FORBIDDEN).
  bool forbidMap;

  /// Map-call number that throws SIGNAL_CURSOR_TOO_OLD (0 = never).
  int cursorTooOldOnCall;

  /// Map-call number to park inside the fetch until [releaseGate] — lets a
  /// test observe the in-flight moment (poll started, fetch suspended).
  int? gateOnCall;
  final Map<int, Completer<void>> _gates = {};

  /// One-shot exception for the next map call (non-denial failure tests);
  /// consumed before the cursor-too-old stub.
  ApiException? failNextMapWith;

  /// Number of upcoming map calls to fail with a transient server error
  /// (503) before succeeding — drives the poll-backoff tests.
  int failingMapCalls;

  void releaseGate(int callNumber) {
    _gates.remove(callNumber)?.complete();
  }

  int mapCalls = 0;
  int livestockCalls = 0;
  int statusRevision = 1;

  @override
  Future<LivestockSignalResponse> fetchLivestockSignals({
    required String farmId,
    required List<String> livestockIds,
    required String cursor,
  }) async {
    livestockCalls++;
    return LivestockSignalResponse(
      farmId: farmId,
      statusRevision: statusRevision,
      changed: cursor == '0',
      items: const [],
    );
  }

  @override
  Future<MapSignalResponse> fetchMapSignals({
    required String farmId,
    required String cursor,
    required bool includeGeometry,
  }) async {
    mapCalls++;
    if (gateOnCall == mapCalls) {
      final gate = _gates.putIfAbsent(mapCalls, () => Completer<void>());
      await gate.future;
    }
    if (failingMapCalls > 0) {
      failingMapCalls--;
      throw const ServerException(
        message: 'transient outage',
        statusCode: 503,
        code: 'SERVICE_UNAVAILABLE',
      );
    }
    if (forbidMap) {
      throw const ForbiddenException(
        statusCode: 403,
        code: 'AUTH_FORBIDDEN',
      );
    }
    final oneShot = failNextMapWith;
    if (oneShot != null) {
      failNextMapWith = null;
      throw oneShot;
    }
    if (cursorTooOldOnCall == mapCalls) {
      throw const ConflictException(
        message: 'cursor too old',
        statusCode: 410,
        code: 'SIGNAL_CURSOR_TOO_OLD',
      );
    }
    return MapSignalResponse(
      farmId: farmId,
      statusRevision: statusRevision,
      positionRevision: 1,
      fenceGeometryRevision: 1,
      cursor: '$statusRevision:1:1',
      changed: true,
      statusChanged: true,
      positionChanged: true,
      fenceGeometryChanged: true,
      fences: [],
      livestockSignals: [],
      positionUpdates: [],
    );
  }
}

class _SubscriptionProbe extends ConsumerStatefulWidget {
  const _SubscriptionProbe({required this.onSubscribed});

  final void Function(Object? mapToken) onSubscribed;

  @override
  ConsumerState<_SubscriptionProbe> createState() => _SubscriptionProbeState();
}

class _SubscriptionProbeState extends ConsumerState<_SubscriptionProbe> {
  Object? mapToken;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      ref.read(signalSyncControllerProvider.notifier).setLivestockPage(const [
        '14',
      ]);
      final controller = ref.read(signalSyncControllerProvider.notifier);
      controller.subscribeLivestock();
      mapToken = controller.subscribeMap();
      widget.onSubscribed(mapToken);
    });
  }

  @override
  Widget build(BuildContext context) => const SizedBox.shrink();
}

void main() {
  testWidgets('unsubscribe removes only the matching transport mode', (
    tester,
  ) async {
    final repository = _FakeSignalRepository();
    Object? mapToken;

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(
          onSubscribed: (map) {
            mapToken = map;
          },
        ),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));
    expect(repository.mapCalls, greaterThanOrEqualTo(1));

    containerOf(
      tester,
    ).read(signalSyncControllerProvider.notifier).unsubscribe(mapToken!);
    final livestockCallsBefore = repository.livestockCalls;
    await tester.pump(const Duration(seconds: 3));

    expect(repository.mapCalls, 1);
    expect(repository.livestockCalls, greaterThan(livestockCallsBefore));
  });

  testWidgets('cursor-too-old resets cursor and performs full resync', (
    tester,
  ) async {
    final repository = _FakeSignalRepository();

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));
    expect(repository.mapCalls, 1);

    await tester.pump(const Duration(seconds: 3));
    expect(repository.mapCalls, greaterThan(1));

    await tester.pump(const Duration(milliseconds: 150));
    expect(repository.mapCalls, greaterThanOrEqualTo(3));
  });

  testWidgets('livestock refresh publishes status cursor to listeners', (
    tester,
  ) async {
    final repository = _FakeSignalRepository();

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));

    repository.statusRevision = 2;
    await tester.pump(const Duration(seconds: 3));

    expect(
      containerOf(tester).read(signalSyncControllerProvider).cursor,
      '2:1:1',
    );
  });

  testWidgets('connected SSE stops polling and events refresh once', (
    tester,
  ) async {
    final repository = _FakeSignalRepository();
    final transport = _FakeTransport(supported: true);

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(transport),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 150));

    expect(transport.startedCursors, isNotEmpty);
    expect(transport.closeCount, 0);
    expect(
      containerOf(tester).read(signalTransportStatusProvider),
      'sse',
    );

    final mapCallsAfterEvent = repository.mapCalls;
    await tester.pump(const Duration(seconds: 3));
    expect(repository.mapCalls, mapCallsAfterEvent);
  });

  testWidgets('SSE failure falls back to three-second polling', (
    tester,
  ) async {
    final repository = _FakeSignalRepository();

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(
            _FakeTransport(fail: true, supported: true),
          ),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 150));
    expect(
      containerOf(tester).read(signalTransportStatusProvider),
      'polling',
    );

    final mapCallsBeforeWindow = repository.mapCalls;
    await tester.pump(const Duration(seconds: 3));
    expect(repository.mapCalls, greaterThan(mapCallsBeforeWindow));
  });

  testWidgets('a refused map fetch flags the state forbidden, stably', (
    tester,
  ) async {
    final repository = _FakeSignalRepository(forbidMap: true);

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));
    final container = containerOf(tester);
    expect(container.read(signalSyncControllerProvider).forbidden, isTrue);
    expect(container.read(signalSyncControllerProvider).stale, isTrue);

    // Sticky across later polls: every poll clears `error` while in flight,
    // so a flag that followed the error would flicker on every poll. Failed
    // polls now back off (3s → 6s → …), so the second pump spans the 6s
    // backoff step that follows the first failed poll to reach poll three.
    await tester.pump(const Duration(seconds: 3));
    await tester.pump(const Duration(seconds: 7));
    expect(repository.mapCalls, greaterThanOrEqualTo(3));
    expect(container.read(signalSyncControllerProvider).forbidden, isTrue);
    expect(container.read(signalSyncControllerProvider).stale, isTrue);
  });

  testWidgets('a poll start clears the error but keeps the forbidden flag', (
    tester,
  ) async {
    // Gate the second fetch mid-flight so the moment the poll STARTS — after
    // the controller cleared `error`, before the fetch resolves — is actually
    // observable. Boundary-only assertions cannot see that moment.
    final repository = _FakeSignalRepository(
      forbidMap: true,
      cursorTooOldOnCall: 0,
      gateOnCall: 2,
    );

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));
    final container = containerOf(tester);
    expect(container.read(signalSyncControllerProvider).forbidden, isTrue);

    await tester.pump(const Duration(seconds: 3));
    await tester.pump();
    final inFlight = container.read(signalSyncControllerProvider);
    expect(inFlight.refreshing, isTrue, reason: 'fetch is parked at the gate');
    expect(inFlight.error, isNull, reason: 'poll start cleared the error');
    expect(
      inFlight.forbidden,
      isTrue,
      reason: 'poll start must NOT reset the forbidden flag',
    );

    repository.releaseGate(2);
    await tester.pump(const Duration(milliseconds: 50));
    expect(container.read(signalSyncControllerProvider).forbidden, isTrue);
  });

  testWidgets('a successful map fetch clears the forbidden flag', (
    tester,
  ) async {
    // cursorTooOldOnCall=0: the second call walks the REAL success path
    // (_applyMap) instead of the cursor-reset detour the default stub would
    // take — deleting `forbidden: false` from _applyMap must fail this test.
    final repository = _FakeSignalRepository(
      forbidMap: true,
      cursorTooOldOnCall: 0,
    );

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));
    final container = containerOf(tester);
    expect(container.read(signalSyncControllerProvider).forbidden, isTrue);

    repository.forbidMap = false;
    await tester.pump(const Duration(seconds: 3));
    await tester.pump(const Duration(milliseconds: 150));

    final state = container.read(signalSyncControllerProvider);
    expect(state.forbidden, isFalse);
    expect(state.stale, isFalse);
    expect(state.mapLoaded, isTrue);
  });

  testWidgets('a non-denial failure clears the forbidden flag', (tester) async {
    // Timeout / socket drop after a denial: the situation is no longer a
    // denial, so the banner falls back to the outage text with a retry.
    final repository = _FakeSignalRepository(
      forbidMap: true,
      cursorTooOldOnCall: 0,
    );

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(_FakeSessionController.new),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));
    final container = containerOf(tester);
    expect(container.read(signalSyncControllerProvider).forbidden, isTrue);

    repository.forbidMap = false;
    repository.failNextMapWith = const ServerException(
      message: 'boom',
      statusCode: 503,
      code: 'INTERNAL',
    );
    await tester.pump(const Duration(seconds: 3));
    await tester.pump(const Duration(milliseconds: 50));

    final state = container.read(signalSyncControllerProvider);
    expect(state.stale, isTrue);
    expect(state.forbidden, isFalse);
    expect(state.error, isA<ServerException>());
  });

  testWidgets('polling keeps running after a cursor-too-old resync', (
    tester,
  ) async {
    // Regression: the old cursor-reset branch called _stopTimer(), which
    // cancelled the periodic poll and nothing restarted it — with two more
    // poll intervals producing zero map calls while the state still claimed
    // a healthy polling loop. On iOS (no SSE events) the map froze silently.
    final repository = _FakeSignalRepository();
    await _pumpController(tester, repository: repository);

    await tester.pump(const Duration(milliseconds: 150));
    await tester.pump(const Duration(seconds: 3)); // poll 2 → cursor reset
    await tester.pump(const Duration(milliseconds: 150)); // poll 3 = resync
    final callsAfterResync = repository.mapCalls;
    expect(callsAfterResync, 3);
    expect(
      containerOf(tester).read(signalSyncControllerProvider).stale,
      isFalse,
      reason: 'the resync restored a healthy state',
    );

    // The loop must keep polling on its own after the resync.
    await tester.pump(const Duration(seconds: 3));
    expect(repository.mapCalls, greaterThan(callsAfterResync));
    await tester.pump(const Duration(seconds: 3));
    expect(repository.mapCalls, greaterThan(callsAfterResync + 1));
  });

  testWidgets('cursor-too-old resync does not flash the outage banner', (
    tester,
  ) async {
    // A SIGNAL_CURSOR_TOO_OLD answer is a normal protocol step: the client
    // resets to cursor zero and refetches. It must not raise `stale`, or the
    // ranch-page outage banner flashes on every poll of a quiet farm.
    final repository = _FakeSignalRepository();
    await _pumpController(tester, repository: repository);

    await tester.pump(const Duration(milliseconds: 150)); // initial fetch
    expect(repository.mapCalls, 1);
    expect(
      containerOf(tester).read(signalSyncControllerProvider).stale,
      isFalse,
    );

    // Advance to the second poll (three seconds after subscribing) while
    // stopping short of the 100ms resync debounce, so the state raised by
    // the cursor-too-old branch is observable before the resync lands.
    await tester.pump(const Duration(milliseconds: 2850));
    await tester.pump();
    expect(repository.mapCalls, 2);
    final reset = containerOf(tester).read(signalSyncControllerProvider);
    expect(reset.cursor, '0:0:0');
    expect(
      reset.stale,
      isFalse,
      reason: 'a protocol resync is not an outage',
    );
    expect(
      reset.error,
      isA<ConflictException>(),
      reason: 'the error is still recorded for diagnostics',
    );

    await tester.pump(const Duration(milliseconds: 150)); // resync completes
    final resynced = containerOf(tester).read(signalSyncControllerProvider);
    expect(resynced.stale, isFalse);
    expect(resynced.error, isNull);
  });

  testWidgets('a session/farm rebuild keeps the live-signal loop running', (
    tester,
  ) async {
    // ref.onDispose fires on every dependency rebuild, not only on real
    // disposal. A farm switch used to mark the controller disposed for good,
    // leaving the ranch page on the "connecting" banner with no requests.
    _mutableFarmId = '1';
    final repository = _FakeSignalRepository(cursorTooOldOnCall: 0);
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionControllerProvider.overrideWith(
            _MutableSessionController.new,
          ),
          signalRepositoryProvider.overrideWithValue(repository),
          signalTransportProvider.overrideWithValue(_FakeTransport()),
        ],
        child: _SubscriptionProbe(onSubscribed: (_) {}),
      ),
    );
    await tester.pump(const Duration(milliseconds: 150));
    final callsBefore = repository.mapCalls;
    expect(callsBefore, greaterThanOrEqualTo(1));

    // Mirror the ranch page: something must listen to the sync provider for
    // a dependency invalidation to rebuild it promptly.
    final container = containerOf(tester);
    final listener = container.listen(
      signalSyncControllerProvider,
      (_, _) {},
      fireImmediately: true,
    );
    addTearDown(listener.close);

    // Simulate the farm switch: the session provider rebuilds, which rebuilds
    // the signal controller through its watched dependency.
    _mutableFarmId = '2';
    container.invalidate(sessionControllerProvider);
    await tester.pump();

    await tester.pump(const Duration(seconds: 4));
    expect(
      repository.mapCalls,
      greaterThan(callsBefore),
      reason: 'the poll loop must survive the rebuild',
    );
    final state = containerOf(tester).read(signalSyncControllerProvider);
    expect(state.farmId, '2');
    expect(state.mapLoaded, isTrue);
  });

  testWidgets('failed polls back off and the delay caps at sixty seconds', (
    tester,
  ) async {
    final repository = _FakeSignalRepository(
      cursorTooOldOnCall: 0,
      failingMapCalls: 6, // every poll inside the measured window fails
    );
    await _pumpController(tester, repository: repository);

    // Call 1 fails on the subscribe-debounce path, which never consults
    // _nextPollDelay — the backoff steps only start after the first failed
    // poll (the timer-driven one below).
    await tester.pump(const Duration(milliseconds: 150));
    await tester.pump(const Duration(seconds: 3)); // first poll fails → 6s step
    final callsAfterFirstFailure = repository.mapCalls;
    expect(callsAfterFirstFailure, 2);

    // 6s: no request before the backoff elapses, one right after.
    await tester.pump(const Duration(seconds: 5));
    expect(repository.mapCalls, callsAfterFirstFailure);
    await tester.pump(const Duration(seconds: 1));
    expect(repository.mapCalls, callsAfterFirstFailure + 1);

    // 12s.
    await tester.pump(const Duration(seconds: 11));
    expect(repository.mapCalls, callsAfterFirstFailure + 1);
    await tester.pump(const Duration(seconds: 2));
    expect(repository.mapCalls, callsAfterFirstFailure + 2);

    // 24s.
    await tester.pump(const Duration(seconds: 22));
    expect(repository.mapCalls, callsAfterFirstFailure + 2);
    await tester.pump(const Duration(seconds: 2));
    expect(repository.mapCalls, callsAfterFirstFailure + 3);

    // 48s.
    await tester.pump(const Duration(seconds: 46));
    expect(repository.mapCalls, callsAfterFirstFailure + 3);
    await tester.pump(const Duration(seconds: 2));
    expect(repository.mapCalls, callsAfterFirstFailure + 4);

    // Cap: 60s — no request within 59s of the previous one, then exactly
    // one more (an uncapped delay would be 96s and would not have fired).
    await tester.pump(const Duration(seconds: 58));
    expect(repository.mapCalls, callsAfterFirstFailure + 4);
    await tester.pump(const Duration(seconds: 2));
    expect(repository.mapCalls, callsAfterFirstFailure + 5);
  });

  testWidgets('a successful poll restores the three-second cadence', (
    tester,
  ) async {
    final repository = _FakeSignalRepository(
      cursorTooOldOnCall: 0,
      failingMapCalls: 2,
    );
    await _pumpController(tester, repository: repository);

    await tester.pump(
      const Duration(milliseconds: 150),
    ); // debounced fetch fails
    await tester.pump(const Duration(seconds: 3)); // first poll fails → 6s step
    await tester.pump(const Duration(seconds: 7)); // backed-off poll succeeds
    final callsAfterRecovery = repository.mapCalls;
    expect(callsAfterRecovery, 3);
    expect(
      containerOf(tester).read(signalSyncControllerProvider).stale,
      isFalse,
    );

    // Back at the healthy cadence: the next automatic poll follows 3s after
    // the recovery, not another 6s backoff step.
    await tester.pump(const Duration(seconds: 1));
    expect(repository.mapCalls, callsAfterRecovery);
    await tester.pump(const Duration(seconds: 1));
    expect(repository.mapCalls, callsAfterRecovery + 1);
  });

  testWidgets('refreshNow re-arms the base cadence after backoff', (
    tester,
  ) async {
    final repository = _FakeSignalRepository(
      cursorTooOldOnCall: 0,
      failingMapCalls: 2,
    );
    await _pumpController(tester, repository: repository);

    await tester.pump(
      const Duration(milliseconds: 150),
    ); // debounced fetch fails
    await tester.pump(const Duration(seconds: 3)); // poll fails → arms 6s step
    final callsBeforeRetry = repository.mapCalls;
    expect(callsBeforeRetry, 2);

    // Manual retry succeeds and must restart the loop at the base cadence.
    await containerOf(
      tester,
    ).read(signalSyncControllerProvider.notifier).refreshNow();
    final callsAfterRetry = repository.mapCalls;
    expect(callsAfterRetry, callsBeforeRetry + 1);
    expect(
      containerOf(tester).read(signalSyncControllerProvider).stale,
      isFalse,
    );

    // The next automatic poll comes 3s after the manual one — the armed 6s
    // backoff timer was replaced, not kept.
    await tester.pump(const Duration(seconds: 2));
    expect(repository.mapCalls, callsAfterRetry);
    await tester.pump(const Duration(seconds: 2));
    expect(repository.mapCalls, callsAfterRetry + 1);
  });

  testWidgets('a connected stream keeps a thirty-second safety poll', (
    tester,
  ) async {
    final repository = _FakeSignalRepository(cursorTooOldOnCall: 0);
    final transport = _FakeTransport(supported: true);
    await _pumpController(tester, repository: repository, transport: transport);

    await tester.pump(); // transport connects; fast poll replaced by 30s
    await tester.pump(const Duration(milliseconds: 150)); // initial fetch
    final container = containerOf(tester);
    expect(container.read(signalTransportStatusProvider), 'sse');
    final callsAfterConnect = repository.mapCalls;
    expect(callsAfterConnect, 1);

    await tester.pump(const Duration(seconds: 29));
    expect(
      repository.mapCalls,
      callsAfterConnect,
      reason: 'no fast poll may run under a live stream',
    );
    await tester.pump(const Duration(seconds: 2));
    expect(
      repository.mapCalls,
      callsAfterConnect + 1,
      reason: 'exactly one safety poll just after 30s',
    );
  });

  testWidgets('a later subscriber under a live stream keeps the slow cadence', (
    tester,
  ) async {
    final repository = _FakeSignalRepository(cursorTooOldOnCall: 0);
    final transport = _FakeTransport(supported: true);
    await _pumpController(tester, repository: repository, transport: transport);

    await tester.pump(); // transport connects
    await tester.pump(const Duration(milliseconds: 150));

    // A second map subscriber joins while the stream is live: its one
    // debounced refresh runs, but it must not restart fast 3s polling.
    containerOf(
      tester,
    ).read(signalSyncControllerProvider.notifier).subscribeMap();
    await tester.pump(const Duration(milliseconds: 150));
    final callsAfterJoin = repository.mapCalls;
    expect(callsAfterJoin, 2);

    await tester.pump(const Duration(seconds: 3));
    expect(
      repository.mapCalls,
      callsAfterJoin,
      reason: 'no 3s poll may start under a live stream',
    );
  });

  testWidgets('a dead stream hands polling back at the fast cadence', (
    tester,
  ) async {
    final repository = _FakeSignalRepository(cursorTooOldOnCall: 0);
    final transport = _FakeTransport(supported: true);
    await _pumpController(tester, repository: repository, transport: transport);

    await tester.pump(); // transport connects; 30s safety poll armed
    await tester.pump(const Duration(milliseconds: 150)); // debounced fetch
    final callsAfterConnect = repository.mapCalls;

    // The stream dies: the armed 30s safety timer must be dropped so 3s
    // polling resumes immediately (regression: the safety timer used to
    // survive the handover and delay the next poll by up to 30s).
    transport.messageHandler!(const SignalSseMessage(SignalSseControl.failed));
    final container = containerOf(tester);
    expect(container.read(signalTransportStatusProvider), 'polling');

    await tester.pump(const Duration(seconds: 3));
    expect(repository.mapCalls, greaterThan(callsAfterConnect));
  });

  testWidgets('pause during an in-flight refresh stops the poll loop', (
    tester,
  ) async {
    // Regression: the self-rescheduling loop used to re-arm its timer after
    // a refresh that was in flight when pause() ran, ticking through the
    // whole pause (Timer.periodic could not do that — it died with pause()).
    final repository = _FakeSignalRepository(
      cursorTooOldOnCall: 0,
      gateOnCall: 2,
    );
    await _pumpController(tester, repository: repository);

    await tester.pump(const Duration(milliseconds: 150)); // debounced fetch
    await tester.pump(const Duration(seconds: 3)); // poll 2 parks at the gate
    await tester.pump();

    final controller = containerOf(
      tester,
    ).read(signalSyncControllerProvider.notifier);
    controller.pause();
    repository.releaseGate(2);
    await tester.pump(const Duration(milliseconds: 50)); // refresh completes

    final callsAtPause = repository.mapCalls;
    await tester.pump(const Duration(seconds: 10));
    final container = containerOf(tester);
    expect(
      repository.mapCalls,
      callsAtPause,
      reason: 'no polls may run while paused',
    );
    expect(container.read(signalTransportStatusProvider), 'paused');

    controller.resume();
    await tester.pump(const Duration(seconds: 3));
    expect(repository.mapCalls, greaterThan(callsAtPause));
  });
}

/// Pumps the subscription probe with the given fakes — shared setup for the
/// poll-scheduler tests.
Future<void> _pumpController(
  WidgetTester tester, {
  required _FakeSignalRepository repository,
  _FakeTransport? transport,
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        sessionControllerProvider.overrideWith(_FakeSessionController.new),
        signalRepositoryProvider.overrideWithValue(repository),
        signalTransportProvider.overrideWithValue(
          transport ?? _FakeTransport(),
        ),
      ],
      child: _SubscriptionProbe(onSubscribed: (_) {}),
    ),
  );
}

ProviderContainer containerOf(WidgetTester tester) {
  final element = tester.element(find.byType(_SubscriptionProbe));
  return ProviderScope.containerOf(element);
}
