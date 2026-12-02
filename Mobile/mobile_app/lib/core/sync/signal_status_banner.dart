import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_store.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_sync_controller.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class SignalSyncStatusBanner extends ConsumerStatefulWidget {
  const SignalSyncStatusBanner({super.key, this.showConnecting = false});

  /// Enables the "connecting" notice for pages whose fence list/map falls
  /// back to the overview snapshot until the first live frame lands (issue
  /// #26, ranch page only). Off by default: other scopes' "loaded" flag has
  /// different semantics and would keep the notice up forever.
  final bool showConnecting;

  @override
  ConsumerState<SignalSyncStatusBanner> createState() =>
      _SignalSyncStatusBannerState();
}

class _SignalSyncStatusBannerState
    extends ConsumerState<SignalSyncStatusBanner> {
  // The notice must not flash on a healthy load: only show it once the
  // missing first frame has been owed for this long.
  static const _connectingDelay = Duration(seconds: 2);

  Timer? _connectingTimer;
  bool _connectingVisible = false;

  /// True while the first live frame is owed: the ranch page needs map data,
  /// the scope is active, and nothing has answered yet (no success, no
  /// failure, no denial, not paused).
  bool _frameOwed(SignalSyncState state) =>
      widget.showConnecting &&
      state.hasFarm &&
      !state.paused &&
      !state.mapLoaded &&
      !state.stale &&
      !state.forbidden;

  /// Starts the one-shot timer when the owed state begins and tears both the
  /// timer and the notice down when it ends. Called from build, so every
  /// provider or widget-config change reconciles it; the hide path assigns
  /// the flag directly because setState is not allowed during build (the
  /// show path runs in the timer callback, outside build).
  void _reconcileConnectingTimer(bool owed) {
    if (owed) {
      if (_connectingVisible) return;
      _connectingTimer ??= Timer(_connectingDelay, () {
        _connectingTimer = null;
        if (mounted) setState(() => _connectingVisible = true);
      });
      return;
    }
    _connectingTimer?.cancel();
    _connectingTimer = null;
    _connectingVisible = false;
  }

  @override
  void dispose() {
    _connectingTimer?.cancel();
    _connectingTimer = null;
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(signalSyncControllerProvider);
    _reconcileConnectingTimer(_frameOwed(state));
    if (!state.stale && !_connectingVisible) return const SizedBox.shrink();
    final l10n = AppLocalizations.of(context)!;

    // Precedence: an outage or denial is a real problem and wins over the
    // softer "still connecting" notice.
    if (state.stale) {
      // A permission denial is not an outage: it neither recovers on its own
      // nor changes on retry, so the banner says so and offers no retry.
      if (state.forbidden) {
        return _banner(
          icon: Icons.lock_outline,
          message: l10n.signalSyncForbidden,
        );
      }

      return _banner(
        icon: Icons.sync_problem,
        message: l10n.signalSyncStale,
        action: TextButton(
          onPressed: () =>
              ref.read(signalSyncControllerProvider.notifier).refreshNow(),
          child: Text(l10n.signalSyncRetry),
        ),
      );
    }

    return _banner(
      icon: Icons.sync,
      message: l10n.signalSyncConnecting,
    );
  }

  Widget _banner({
    required IconData icon,
    required String message,
    Widget? action,
  }) {
    return Material(
      color: AppColors.warningSoft,
      child: Padding(
        padding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.md,
          vertical: AppSpacing.sm,
        ),
        child: Row(
          children: [
            Icon(icon, size: 14, color: AppColors.warningStrong),
            const SizedBox(width: AppSpacing.sm),
            Expanded(
              child: Text(
                message,
                style: const TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w600,
                  color: AppColors.warningStrong,
                ),
              ),
            ),
            if (action != null) action,
          ],
        ),
      ),
    );
  }
}
