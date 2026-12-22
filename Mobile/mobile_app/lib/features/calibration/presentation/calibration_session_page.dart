import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_format.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_result_page.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_session_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/anchor_map.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_voided_view.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/session_progress_ring.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

/// Stats polling cadence (Task 14 ruling): 30 s GET; the server applies the
/// lazy TTL / out-of-circle rulings on each read, so an ABANDONED verdict
/// surfaces on the next poll at the latest.
const Duration kCalibrationPollInterval = Duration(seconds: 30);

/// Why an IN_PROGRESS session became ABANDONED (server abortReason values),
/// mapped to the matching user-facing copy.
String calibrationAbandonedBodyText(AppLocalizations l10n, String? reason) =>
    switch (reason) {
      'LEFT_ANCHOR_RADIUS' => l10n.calibrationAbandonedLeftCircle,
      'SESSION_TIMEOUT' => l10n.calibrationAbandonedTimeout,
      'MANUAL' => l10n.calibrationAbandonedManual,
      _ => l10n.calibrationAbandonedGeneric,
    };

/// EUI tail (last 6) for titles — on-site label cross-check discipline
/// (ruling 2026-12-15).
String calibrationEuiTail(String? eui) =>
    eui == null || eui.length < 6 ? (eui ?? '') : eui.substring(eui.length - 6);

/// TODO #28: minimal IN_PROGRESS stand-in for the read-only M1 row-tap
/// entry. Only the id matters — it keys the session controller family and
/// its GET supplies every rendered figure (the page shows its loading state
/// until that lands, so the zero anchor never reaches the map).
CalibrationSessionDetail calibrationReadOnlySessionPlaceholder({
  required String sessionId,
  required String deviceId,
}) =>
    CalibrationSessionDetail(
      id: sessionId,
      deviceId: deviceId,
      anchorLat: 0,
      anchorLng: 0,
      startedAt: DateTime.now().toUtc().toIso8601String(),
      status: CalibrationSessionStatus.inProgress,
    );

/// M2 · calibration session in progress (Task 14, replaces the Task 13
/// placeholder): anchor map + progress ring + status lines + abandon warning
/// card + 30 s stats polling + manual abandon; at ≥20 frames the finish
/// button routes to the M3 result page (Task 15).
///
/// TODO #28: [readOnly] opens the same live view from the M1 row tap —
/// everything renders as usual (map / ring / stats / 30 s polling), the
/// abandon button is hidden, and the ≥20-frames finish button stays so QA
/// can complete the session from the read-only entry too.
class CalibrationSessionPage extends ConsumerStatefulWidget {
  const CalibrationSessionPage({
    super.key,
    required this.device,
    required this.session,
    required this.beforeEM,
    this.readOnly = false,
  });

  final DeviceItem device;

  /// Session as created (IN_PROGRESS) — the controller re-GETs for live stats.
  /// Read-only entries pass a minimal placeholder carrying only the session
  /// id; the controller's own GET replaces every rendered figure.
  final CalibrationSessionDetail session;

  /// Display baseline captured before the session opened (anchor-page
  /// quality snapshot) — carried through to the M3 before/after card.
  /// Read-only entries have no pre-session snapshot; the M3 card falls back
  /// to the model baseline label.
  final double? beforeEM;

  /// True on the M1 row-tap entry: hides the manual abandon button; the
  /// finish button and the live polling stay untouched.
  final bool readOnly;

  @override
  ConsumerState<CalibrationSessionPage> createState() =>
      _CalibrationSessionPageState();
}

class _CalibrationSessionPageState
    extends ConsumerState<CalibrationSessionPage> {
  Timer? _pollTimer;
  SmartTileProvider? _tileProvider;

  /// POST finish in flight — the finish button shows the submitting copy
  /// and stays disabled (anchor-page _submitting precedent).
  bool _finishing = false;

  /// Last successful stats GET — drives the "上次检测" warning-card line.
  DateTime? _lastCheckAt;

  /// Wall-clock basis for the elapsed line, advanced by every poll tick so
  /// the duration stays live without a second ticker.
  DateTime _now = DateTime.now();

  @override
  void initState() {
    super.initState();
    // The create response already carries the first stats snapshot.
    _lastCheckAt = DateTime.now();
    _pollTimer = Timer.periodic(kCalibrationPollInterval, (_) => _onPollTick());
    _initTileProvider();
  }

  @override
  void dispose() {
    _pollTimer?.cancel();
    _tileProvider?.dispose();
    super.dispose();
  }

  Future<void> _initTileProvider() async {
    final provider = await loadSmartTileProvider(
      ref,
      onSourceChanged: () {
        if (mounted) setState(() {});
      },
    );
    if (mounted) setState(() => _tileProvider = provider);
  }

  Future<void> _onPollTick() async {
    final ok = await ref
        .read(calibrationSessionControllerProvider(widget.session.id).notifier)
        .refreshStats();
    if (!mounted) return;
    // Terminal state — the server has voided the session, keep polling off.
    if (ref.read(calibrationSessionControllerProvider(widget.session.id)).value?.isAbandoned ??
        false) {
      _pollTimer?.cancel();
    }
    setState(() {
      _now = DateTime.now();
      if (ok) _lastCheckAt = _now;
    });
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final asyncDetail =
        ref.watch(calibrationSessionControllerProvider(widget.session.id));

    return Scaffold(
      key: const Key('page-calibration-session'),
      backgroundColor: AppColors.calibrationSurfaceAlt,
      appBar: AppBar(
        title: Text(l10n.calibrationSessionTitle(
          widget.device.name,
          calibrationEuiTail(widget.device.devEui),
        )),
        actions: [
          if (asyncDetail.value?.isInProgress ?? false)
            Padding(
              padding: const EdgeInsets.only(right: AppSpacing.md),
              child: Chip(
                key: const Key('calibration-session-badge'),
                label: Text(l10n.calibrationBadgeInProgress,
                    style: const TextStyle(
                        fontSize: 11, color: AppColors.calibrationPrimary)),
                backgroundColor: AppColors.calibrationPrimaryWeak,
                visualDensity: VisualDensity.compact,
                side: BorderSide.none,
              ),
            ),
        ],
      ),
      body: asyncDetail.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (e, _) => Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                userFacingErrorMessage(e, L10n.instance),
                textAlign: TextAlign.center,
                style: const TextStyle(
                  fontSize: 13,
                  color: AppColors.calibrationTextSecondary,
                ),
              ),
              const SizedBox(height: AppSpacing.md),
              TextButton(
                key: const Key('calibration-session-retry'),
                onPressed: () => ref.invalidate(
                    calibrationSessionControllerProvider(widget.session.id)),
                child: Text(l10n.commonRetry),
              ),
            ],
          ),
        ),
        data: (detail) => detail.isAbandoned
            ? CalibrationVoidedView(
                bodyText: calibrationAbandonedBodyText(l10n, detail.abortReason),
              )
            : _liveView(l10n, detail),
      ),
    );
  }

  // ── IN_PROGRESS live view ──

  Widget _liveView(AppLocalizations l10n, CalibrationSessionDetail detail) {
    return ListView(
      key: const Key('calibration-session-live'),
      padding: const EdgeInsets.all(AppSpacing.lg),
      children: [
        Container(
          height: 240,
          decoration: BoxDecoration(
            borderRadius: AppRadius.lgAll,
            boxShadow: AppShadows.card,
          ),
          clipBehavior: Clip.antiAlias,
          child: AnchorMap(
            anchor: LatLng(detail.anchorLat, detail.anchorLng),
            tileProvider: _tileProvider,
            basis: (detail.basisLat != null && detail.basisLng != null)
                ? LatLng(detail.basisLat!, detail.basisLng!)
                : null,
          ),
        ),
        const SizedBox(height: AppSpacing.lg),
        _progressCard(l10n, detail),
        const SizedBox(height: AppSpacing.lg),
        _abortWarningCard(l10n, detail),
        const SizedBox(height: AppSpacing.xl),
        // Task 15: the finish button only appears once the backend quality
        // gate is reachable (≥20 frames) — before that the session simply
        // keeps collecting. TODO #28: shown in read-only mode too, so QA
        // can finish from the M1 read-only entry.
        if (detail.frameCount >= kCalibrationTargetFrames) ...[
          _finishButton(l10n),
          const SizedBox(height: AppSpacing.md),
        ],
        // TODO #28: read-only viewers cannot void the session — the manual
        // abandon button renders only on the create flow.
        if (!widget.readOnly) _abandonButton(l10n, detail),
      ],
    );
  }

  Widget _finishButton(AppLocalizations l10n) {
    return SizedBox(
      width: double.infinity,
      height: 48,
      child: FilledButton(
        key: const Key('calibration-finish-btn'),
        style: FilledButton.styleFrom(
          backgroundColor: AppColors.calibrationPrimary,
          disabledBackgroundColor: AppColors.textSecondary,
          shape: const RoundedRectangleBorder(borderRadius: AppRadius.mdAll),
          textStyle:
              const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
        ),
        onPressed: _finishing ? null : () => _finishSession(l10n),
        child: Text(_finishing
            ? l10n.commonSubmitting
            : l10n.calibrationFinishBtn),
      ),
    );
  }

  /// POST finish → route to M3 by the returned verdict (Task 15). A 409
  /// means the session already ended elsewhere: the controller re-GETs and
  /// either still routes to M3 (COMPLETED/INSUFFICIENT) or leaves the
  /// shared voided view rendered in place (ABANDONED → null).
  Future<void> _finishSession(AppLocalizations l10n) async {
    if (_finishing) return;
    setState(() => _finishing = true);
    try {
      final routed = await ref
          .read(calibrationSessionControllerProvider(widget.session.id)
              .notifier)
          .finish();
      if (!mounted) return;
      if (routed == null) return;
      await Navigator.of(context).pushReplacement(MaterialPageRoute<void>(
        builder: (_) => CalibrationResultPage(
          device: widget.device,
          session: routed,
          beforeEM: widget.beforeEM,
        ),
      ));
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(userFacingErrorMessage(e, l10n)),
      ));
    } finally {
      if (mounted) setState(() => _finishing = false);
    }
  }

  Widget _progressCard(AppLocalizations l10n, CalibrationSessionDetail detail) {
    final elapsed = _now
        .difference(parseApiTime(detail.startedAt) ?? _now)
        .clampZero();
    final distanceM = detail.anchorDistanceM;
    final outOfCircle =
        distanceM != null && distanceM > kCalibrationGuardCircleM;
    return Container(
      padding: const EdgeInsets.all(AppSpacing.lg),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.center,
        children: [
          SessionProgressRing(frameCount: detail.frameCount),
          const SizedBox(width: AppSpacing.lg),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  l10n.calibrationStatusGood,
                  style: CalibrationTypography.body
                      .copyWith(fontWeight: FontWeight.w600),
                ),
                const SizedBox(height: AppSpacing.xs),
                Text(
                  l10n.calibrationFramesCollected(
                    detail.frameCount,
                    kCalibrationTargetFrames,
                  ),
                  style: CalibrationTypography.caption,
                ),
                const SizedBox(height: AppSpacing.xs),
                Text(
                  l10n.calibrationSessionElapsedOnly(
                      formatCalibrationDuration(elapsed, l10n)),
                  style: CalibrationTypography.caption,
                ),
                if (distanceM != null) ...[
                  const SizedBox(height: AppSpacing.xs),
                  Text(
                    key: Key(outOfCircle
                        ? 'calibration-distance-out-of-range'
                        : 'calibration-distance-in-range'),
                    outOfCircle
                        ? l10n.calibrationCenterOutOfRange(
                            '${formatCalibrationM(distanceM)} m')
                        : l10n.calibrationCenterInRange(
                            '${formatCalibrationM(distanceM)} m'),
                    style: CalibrationTypography.caption.copyWith(
                      fontSize: 11,
                      color: outOfCircle
                          ? AppColors.danger
                          : AppColors.calibrationTextTertiary,
                    ),
                  ),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _abortWarningCard(
      AppLocalizations l10n, CalibrationSessionDetail detail) {
    return Container(
      key: const Key('calibration-abort-warning'),
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.dangerSoft,
        border: Border.all(color: AppColors.danger),
        borderRadius: AppRadius.mdAll,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            l10n.calibrationAbortWarning,
            style: const TextStyle(
              color: AppColors.danger,
              fontWeight: FontWeight.w600,
              fontSize: 14,
            ),
          ),
          const SizedBox(height: AppSpacing.xs),
          Text(
            _lastCheckAt == null
                ? l10n.calibrationAnchorLocating
                : l10n.calibrationLastCheckOk(formatHms(_lastCheckAt!)),
            style: const TextStyle(color: AppColors.danger, fontSize: 11),
          ),
        ],
      ),
    );
  }

  Widget _abandonButton(AppLocalizations l10n, CalibrationSessionDetail detail) {
    return SizedBox(
      width: double.infinity,
      height: 48,
      child: OutlinedButton(
        key: const Key('calibration-abort-btn'),
        style: OutlinedButton.styleFrom(
          foregroundColor: AppColors.danger,
          side: const BorderSide(color: AppColors.danger),
          shape: const RoundedRectangleBorder(borderRadius: AppRadius.mdAll),
          textStyle:
              const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
        ),
        onPressed: () => _confirmAbandon(l10n, detail),
        child: Text(l10n.calibrationAbortBtn),
      ),
    );
  }

  Future<void> _confirmAbandon(
      AppLocalizations l10n, CalibrationSessionDetail detail) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        key: const Key('calibration-abort-confirm-dialog'),
        title: Text(l10n.calibrationAbortConfirmTitle),
        content: Text(l10n.calibrationAbortConfirmBody(detail.frameCount)),
        actions: [
          TextButton(
            key: const Key('calibration-abort-cancel-btn'),
            onPressed: () => Navigator.pop(ctx, false),
            child: Text(l10n.commonCancel),
          ),
          FilledButton(
            key: const Key('calibration-abort-confirm-btn'),
            style: FilledButton.styleFrom(
              backgroundColor: AppColors.danger,
            ),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(l10n.calibrationAbortConfirmBtn),
          ),
        ],
      ),
    );
    if (confirmed != true || !mounted) return;
    try {
      await ref
          .read(
              calibrationSessionControllerProvider(widget.session.id).notifier)
          .abandon();
      if (!mounted) return;
      // Manual abandon closes the flow back on the M1 overview.
      Navigator.of(context).pop();
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(userFacingErrorMessage(e, l10n)),
      ));
    }
  }
}

extension on Duration {
  /// Negative elapsed (clock skew / parse fallback) clamps to zero.
  Duration clampZero() => isNegative ? Duration.zero : this;
}

/// "3 小时 12 分" / "12 分钟" style elapsed copy (arb-driven, no hardcoded
/// locale strings).
String formatCalibrationDuration(Duration d, AppLocalizations l10n) {
  final hours = d.inHours;
  final minutes = d.inMinutes - hours * 60;
  if (hours > 0 && minutes > 0) return l10n.calibrationDurationHm(hours, minutes);
  if (hours > 0) return l10n.calibrationDurationH(hours);
  return l10n.calibrationDurationM(minutes);
}
