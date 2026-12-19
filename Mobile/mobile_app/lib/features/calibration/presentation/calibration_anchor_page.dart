import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/theme/app_typography.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_session_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_session_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Anchor acquisition step between M1 and M2 (Task 14): take a single phone
/// GPS fix (geolocator chain already provisioned app-wide — permission
/// declarations + gateway/fence precedents), let the rancher confirm it, then
/// POST the session and hand over to the M2 in-progress page.
///
/// No manual lat/lng fallback by design: the mobile app is the calibration
/// surface and the permission chain is fully wired — a half-gated manual
/// entry would silently accept an anchor far from the device.
class CalibrationAnchorPage extends ConsumerStatefulWidget {
  const CalibrationAnchorPage({super.key, required this.device});

  final DeviceItem device;

  @override
  ConsumerState<CalibrationAnchorPage> createState() =>
      _CalibrationAnchorPageState();
}

class _CalibrationAnchorPageState extends ConsumerState<CalibrationAnchorPage> {
  Position? _position;
  String? _error;
  bool _locating = true;
  bool _submitting = false;
  Timer? _locatingTimeout;

  @override
  void initState() {
    super.initState();
    _startLocation();
  }

  @override
  void dispose() {
    _locatingTimeout?.cancel();
    super.dispose();
  }

  Future<bool> _ensurePermission() async {
    var permission = await Geolocator.checkPermission();
    if (permission == LocationPermission.denied) {
      permission = await Geolocator.requestPermission();
    }
    return !(permission == LocationPermission.denied ||
        permission == LocationPermission.deniedForever ||
        permission == LocationPermission.unableToDetermine);
  }

  /// One-shot fix (no stream — the anchor is a single confirmed point, not a
  /// follow-mode marking like gateway NIX-219). l10n reads stay after the
  /// first await: inherited-widget lookups are illegal in initState itself
  /// (gateway page precedent).
  Future<void> _startLocation() async {
    if (mounted) setState(() => _locating = true);
    // Guard against GPS modules that hang: bound the fix attempt.
    _locatingTimeout = Timer(const Duration(seconds: 20), () {
      if (mounted && _locating) {
        setState(() {
          _locating = false;
          _error = AppLocalizations.of(context)!.calibrationAnchorUnavailable;
        });
      }
    });
    try {
      if (!await _ensurePermission()) {
        if (!mounted) return;
        _cancelLocating();
        setState(() {
          _locating = false;
          _error =
              AppLocalizations.of(context)!.calibrationAnchorPermDenied;
        });
        return;
      }
      final pos = await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(
          accuracy: LocationAccuracy.high,
          timeLimit: Duration(seconds: 15),
        ),
      );
      if (!mounted) return;
      _cancelLocating();
      setState(() {
        _position = pos;
        _locating = false;
        _error = null;
      });
    } catch (_) {
      // Browser/desktop location may be unavailable — keep the retry loop.
      if (!mounted) return;
      _cancelLocating();
      setState(() {
        _locating = false;
        _error = AppLocalizations.of(context)!.calibrationAnchorUnavailable;
      });
    }
  }

  void _cancelLocating() => _locatingTimeout?.cancel();

  Future<void> _confirmAnchor() async {
    final l10n = AppLocalizations.of(context)!;
    final pos = _position;
    if (pos == null || _submitting) return;
    setState(() => _submitting = true);
    // Snapshot the pre-session display baseline for the M3 before/after
    // card (Task 15): currentBaselineM now, E_static as fallback, model
    // constant when the device has no quality row at all.
    double? beforeEM;
    try {
      final quality = await ref
          .read(calibrationRepositoryProvider)
          .loadDeviceQuality(widget.device.id);
      beforeEM =
          quality?.currentBaselineM ?? quality?.eStaticM;
    } catch (_) {
      // Snapshot is best-effort — the M3 card falls back to the model
      // baseline label; the calibration itself must not be blocked.
      beforeEM = null;
    }
    final detail =
        await ref.read(calibrationSessionCreationControllerProvider.notifier)
            .createSession(
      deviceId: widget.device.id,
      anchorLat: pos.latitude,
      anchorLng: pos.longitude,
    );
    if (!mounted) return;
    setState(() => _submitting = false);
    final created = detail;
    if (created == null) {
      final error = ref.read(calibrationSessionCreationControllerProvider)
          .error;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(
          error != null
              ? userFacingErrorMessage(error, l10n)
              : l10n.calibrationAnchorUnavailable,
        ),
      ));
      return;
    }
    // Session is live: replace this step so back from M2 lands on M1.
    await Navigator.of(context).pushReplacement(MaterialPageRoute<void>(
      builder: (_) => CalibrationSessionPage(
        device: widget.device,
        session: created,
        beforeEM: beforeEM,
      ),
    ));
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final pos = _position;

    return Scaffold(
      key: const Key('page-calibration-anchor'),
      backgroundColor: AppColors.calibrationSurfaceAlt,
      appBar: AppBar(title: Text(l10n.calibrationAnchorTitle)),
      body: ListView(
        padding: const EdgeInsets.all(AppSpacing.lg),
        children: [
          // Location card only in the acquiring/ready states — when a fix
          // fails the error card below carries the full message.
          if (_locating || pos != null) _locationCard(l10n),
          const SizedBox(height: AppSpacing.md),
          Row(children: [
            Expanded(child: _coordBox(l10n.calibrationLat, pos?.latitude.toStringAsFixed(7))),
            const SizedBox(width: AppSpacing.sm),
            Expanded(child: _coordBox(l10n.calibrationLng, pos?.longitude.toStringAsFixed(7))),
          ]),
          if (_error != null) ...[
            const SizedBox(height: AppSpacing.md),
            Container(
              padding: const EdgeInsets.all(AppSpacing.md),
              decoration: const BoxDecoration(
                color: AppColors.dangerSoft,
                borderRadius: AppRadius.mdAll,
              ),
              child: Row(children: [
                const Icon(Icons.location_off,
                    size: 18, color: AppColors.danger),
                const SizedBox(width: AppSpacing.sm),
                Expanded(
                  child: Text(
                    _error!,
                    style: const TextStyle(
                        fontSize: 13, color: AppColors.danger),
                  ),
                ),
                TextButton(
                  key: const Key('calibration-anchor-retry-btn'),
                  onPressed: _locating ? null : _startLocation,
                  child: Text(l10n.commonRetry),
                ),
              ]),
            ),
          ],
          const SizedBox(height: AppSpacing.lg),
          SizedBox(
            width: double.infinity,
            height: 48,
            child: FilledButton(
              key: const Key('calibration-anchor-confirm-btn'),
              style: FilledButton.styleFrom(
                backgroundColor: AppColors.calibrationPrimary,
                disabledBackgroundColor: AppColors.textSecondary,
                shape: const RoundedRectangleBorder(
                    borderRadius: AppRadius.mdAll),
                textStyle: const TextStyle(
                    fontSize: 16, fontWeight: FontWeight.w600),
              ),
              onPressed: pos == null || _locating || _submitting
                  ? null
                  : _confirmAnchor,
              child: Text(_submitting
                  ? l10n.commonSubmitting
                  : l10n.calibrationAnchorConfirmBtn),
            ),
          ),
          const SizedBox(height: AppSpacing.sm),
          Text(
            l10n.calibrationAnchorHint,
            textAlign: TextAlign.center,
            style: CalibrationTypography.caption.copyWith(
              fontSize: 12,
              color: AppColors.calibrationTextTertiary,
            ),
          ),
        ],
      ),
    );
  }

  Widget _locationCard(AppLocalizations l10n) {
    final pos = _position;
    final ready = pos != null;
    final accuracyText = ready ? pos.accuracy.toStringAsFixed(0) : '--';
    return Container(
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: ready
            ? AppColors.calibrationInfoWeak
            : _error != null
                ? AppColors.dangerSoft
                : AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
      ),
      child: Row(children: [
        Container(
          width: 44,
          height: 44,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            border: Border.all(
              color: ready
                  ? AppColors.calibrationInfo
                  : _error != null
                      ? AppColors.danger
                      : AppColors.calibrationTextTertiary,
              width: 2,
            ),
            color: AppColors.surface,
          ),
          child: _locating
              ? const Padding(
                  padding: EdgeInsets.all(12),
                  child: CircularProgressIndicator(strokeWidth: 2),
                )
              : Icon(
                  ready ? Icons.gps_fixed : Icons.location_off,
                  size: 18,
                  color: ready
                      ? AppColors.calibrationInfo
                      : AppColors.danger,
                ),
        ),
        const SizedBox(width: AppSpacing.md),
        Expanded(
          child: Text(
            ready
                ? l10n.calibrationAnchorAccuracy(accuracyText)
                : _locating
                    ? l10n.calibrationAnchorLocating
                    : _error ?? l10n.calibrationAnchorLocating,
            style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600),
          ),
        ),
      ]),
    );
  }

  Widget _coordBox(String label, String? value) => Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label,
              style: const TextStyle(
                  fontSize: 12, color: AppColors.calibrationTextSecondary)),
          const SizedBox(height: AppSpacing.xs),
          Container(
            height: 40,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              color: AppColors.surface,
              border: Border.all(color: AppColors.calibrationOutline),
              borderRadius: BorderRadius.circular(AppSpacing.sm),
            ),
            child: Text(value ?? '--',
                style: const TextStyle(
                    fontSize: 14,
                    color: AppColors.calibrationText,
                    fontFeatures: [FontFeature.tabularFigures()])),
          ),
        ],
      );
}
