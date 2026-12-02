import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_status_banner.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Publishes a fixed sync state so the banner can be exercised without the
/// polling/transport machinery.
class _FixedStateController extends SignalSyncController {
  _FixedStateController(this._state);

  final SignalSyncState _state;

  @override
  SignalSyncState build() => _state;
}

/// Publishes a caller-chosen sync state; [publish] lets a test move the state
/// forward after the first pump (e.g. the first frame landing).
class _MutableStateController extends SignalSyncController {
  @override
  SignalSyncState build() => const SignalSyncState(farmId: '1');

  /// The state class uses identity equality, so a new instance must be
  /// published for listeners to rebuild.
  void publish(SignalSyncState next) => state = next;
}

const _staleText = '实时信号同步中断，正在自动恢复';
const _retryText = '立即重试';
const _forbiddenText = '当前账号无权获取该牧场的实时信号，实时位置与状态不可用';
const _connectingText = '正在连接实时信号…';

Future<void> _pumpBanner(
  WidgetTester tester,
  SignalSyncState state, {
  bool showConnecting = false,
  _MutableStateController? controller,
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        signalSyncControllerProvider.overrideWith(
          () => controller ?? _FixedStateController(state),
        ),
      ],
      child: MaterialApp(
        locale: const Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          // Exactly 2s+ of pumping in the delay tests proves the notice is
          // gated by the delay; everything the banner needs is in the state.
          body: SignalSyncStatusBanner(showConnecting: showConnecting),
        ),
      ),
    ),
  );
  await tester.pump();
}

void main() {
  testWidgets('a transient outage keeps the recovering text and retry button', (
    tester,
  ) async {
    await _pumpBanner(tester, const SignalSyncState(farmId: '1', stale: true));

    expect(find.text(_staleText), findsOneWidget);
    expect(find.text(_retryText), findsOneWidget);
    expect(find.byType(TextButton), findsOneWidget);
    expect(find.text(_forbiddenText), findsNothing);
  });

  // A permission denial neither recovers on its own nor changes on retry, so
  // "recovering automatically" would be false and the retry button useless.
  testWidgets('a permission denial states it and offers no retry', (
    tester,
  ) async {
    await _pumpBanner(
      tester,
      const SignalSyncState(farmId: '1', stale: true, forbidden: true),
    );

    expect(find.text(_forbiddenText), findsOneWidget);
    expect(find.text(_staleText), findsNothing);
    expect(find.text(_retryText), findsNothing);
    expect(find.byType(TextButton), findsNothing);
  });

  testWidgets('a healthy sync renders nothing', (tester) async {
    // mapLoaded: true — after issue #26 a not-yet-loaded store is the
    // "connecting" case, so healthy now means the first frame has landed.
    await _pumpBanner(
      tester,
      const SignalSyncState(farmId: '1', mapLoaded: true),
    );

    expect(find.byType(Row), findsNothing);
    expect(find.text(_staleText), findsNothing);
    expect(find.text(_forbiddenText), findsNothing);
  });

  testWidgets('the first frame owed shows the connecting notice only after '
      'the delay', (tester) async {
    await _pumpBanner(
      tester,
      const SignalSyncState(farmId: '1'),
      showConnecting: true,
    );

    // Owed but under 2s: no notice yet (no flash on a normal load).
    expect(find.text(_connectingText), findsNothing);
    await tester.pump(const Duration(milliseconds: 1900));
    expect(find.text(_connectingText), findsNothing);
    await tester.pump(const Duration(milliseconds: 200));
    expect(find.text(_connectingText), findsOneWidget);
    // The connecting notice offers no retry button.
    expect(find.byType(TextButton), findsNothing);
  });

  testWidgets('the notice disappears once the first frame lands', (
    tester,
  ) async {
    final controller = _MutableStateController();
    await _pumpBanner(
      tester,
      const SignalSyncState(farmId: '1'),
      showConnecting: true,
      controller: controller,
    );

    // Owed for over 2s → the notice is up.
    await tester.pump(const Duration(milliseconds: 2100));
    expect(find.text(_connectingText), findsOneWidget);

    // First frame lands → the notice must go immediately.
    controller.publish(const SignalSyncState(farmId: '1', mapLoaded: true));
    await tester.pump();
    expect(find.text(_connectingText), findsNothing);
  });

  testWidgets('no notice when the page does not enable connecting', (
    tester,
  ) async {
    // Livestock-list scope: showConnecting defaults to false, so a
    // not-yet-loaded store shows nothing no matter how long it takes.
    await _pumpBanner(tester, const SignalSyncState(farmId: '1'));

    await tester.pump(const Duration(seconds: 5));
    expect(find.text(_connectingText), findsNothing);
    expect(find.byType(Row), findsNothing);
  });

  testWidgets('failure and denial take precedence over the connecting notice',
      (tester) async {
    // One scope for the whole arc: not loaded → fetch fails (stale) → the
    // failure turns out to be a denial.
    final controller = _MutableStateController();
    await _pumpBanner(
      tester,
      const SignalSyncState(farmId: '1'),
      showConnecting: true,
      controller: controller,
    );

    // Owed for over 2s → the connecting notice is up.
    await tester.pump(const Duration(milliseconds: 2100));
    expect(find.text(_connectingText), findsOneWidget);

    // The fetch then fails: a real problem outranks the softer notice, and
    // the outage text offers the retry button.
    controller.publish(const SignalSyncState(farmId: '1', stale: true));
    await tester.pump();
    expect(find.text(_staleText), findsOneWidget);
    expect(find.byType(TextButton), findsOneWidget);
    expect(find.text(_connectingText), findsNothing);

    // The failure turns out to be a denial: only the forbidden text shows,
    // no recovery promise and no retry.
    controller.publish(
      const SignalSyncState(farmId: '1', stale: true, forbidden: true),
    );
    await tester.pump();
    expect(find.text(_forbiddenText), findsOneWidget);
    expect(find.text(_staleText), findsNothing);
    expect(find.text(_connectingText), findsNothing);
    expect(find.byType(TextButton), findsNothing);
  });
}
