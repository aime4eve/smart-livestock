import 'dart:math' show pi;
import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';

/// Maps health status + primary alert type to fill color.
Color livestockHealthColor(String healthStatus, String primaryAlert) {
  if (healthStatus == 'NORMAL') return AppColors.success;
  return switch (primaryAlert) {
    'RETURN_HOME' =>
      healthStatus == 'CRITICAL' ? AppColors.danger : AppColors.warning,
    'FEVER' => AppColors.danger,
    'TEMPERATURE_ABNORMAL' => AppColors.danger,
    'DIGESTIVE' || 'DIGESTIVE_ABNORMAL' => AppColors.warning,
    'ESTRUS' => AppColors.estrus,
    // WARNING-level health ticket: shares the health WARNING tone instead of
    // falling through to the danger default (NIX-381).
    'CALVING_WARNING' => AppColors.warning,
    'EPIDEMIC' => AppColors.info,
    // WATCH without a clinical primary alert: device/fence alerts no longer
    // enter the health channel upstream, so a bare WATCH (metric-level watch
    // or a leaked non-clinical type) shows the warning tone instead of the
    // danger default.
    _ => healthStatus == 'WATCH' ? AppColors.warning : AppColors.danger,
  };
}

/// Dedicated channel color for a livestock that has not returned home yet.
Color livestockPresenceColor() => AppColors.warning;

/// FAR is the three-level form of the legacy BREACH (issue #78).
bool _isFar(String fenceStatus) =>
    fenceStatus == 'FAR' || fenceStatus == 'BREACH';

/// Position freshness is a separate marker channel: recent markers stay
/// opaque, delayed markers are dimmed, and stale markers are weakest.
double livestockPositionOpacity(String freshness) {
  return switch (freshness) {
    'STALE' => 0.45,
    'DELAYED' => 0.75,
    _ => 1.0,
  };
}

/// Unified map marker for livestock showing health status (fill color)
/// and fence status (border style) as two independent visual channels.
///
/// Fill color encodes health type:
///   NORMAL=green, FEVER=red, DIGESTIVE=orange, ESTRUS=pink, EPIDEMIC=blue,
///   CALVING_WARNING=orange
///
/// AI and return-home are small independent dots, not health fill colors.
/// Border style encodes fence status:
///   SAFE=none, APPROACH=dashed dark gray, JUST_LEFT=solid amber + halo,
///   FAR/BREACH=solid red + pulse glow
class LivestockMapMarker extends StatefulWidget {
  const LivestockMapMarker({
    super.key,
    required this.livestockCode,
    required this.healthStatus,
    required this.primaryAlert,
    required this.fenceStatus,
    required this.aiStatus,
    required this.presenceStatus,
    this.hasHealthTicket = false,
    this.onTap,
  });

  final String livestockCode;
  final String healthStatus; // NORMAL / WARNING / CRITICAL
  final String primaryAlert; // FEVER / DIGESTIVE / ESTRUS / EPIDEMIC / CALVING_WARNING / '' / ...
  final String fenceStatus; // SAFE / APPROACH / BREACH
  final String aiStatus; // NONE / OBSERVE / ALERT
  final String presenceStatus; // NORMAL / RETURN_HOME
  final bool hasHealthTicket; // NIX-245: open health ticket → red dot
  final VoidCallback? onTap;

  @override
  State<LivestockMapMarker> createState() => _LivestockMapMarkerState();
}

class _LivestockMapMarkerState extends State<LivestockMapMarker>
    with SingleTickerProviderStateMixin {
  late final AnimationController _breachController;

  @override
  void initState() {
    super.initState();
    _breachController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1200),
    );
    _updateAnimation();
  }

  @override
  void didUpdateWidget(covariant LivestockMapMarker oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.fenceStatus != oldWidget.fenceStatus) {
      _updateAnimation();
    }
  }

  void _updateAnimation() {
    if (_isFar(widget.fenceStatus)) {
      _breachController.repeat(reverse: true);
    } else {
      _breachController.stop();
      _breachController.value = 0;
    }
  }

  @override
  void dispose() {
    _breachController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final shortLabel = widget.livestockCode.replaceAll('SL-2024-', '');
    final fillColor = livestockHealthColor(
      widget.healthStatus,
      widget.primaryAlert,
    );

    return GestureDetector(
      onTap: widget.onTap,
      child: SizedBox(
        width: 32,
        height: 32,
        child: AnimatedBuilder(
          animation: _breachController,
          builder: (context, child) {
            return CustomPaint(
              painter: _LivestockMarkerPainter(
                fillColor: fillColor,
                fenceStatus: widget.fenceStatus,
                breachProgress: _isFar(widget.fenceStatus)
                    ? _breachController.value
                    : 0.0,
                hasHealthTicket: widget.hasHealthTicket,
                hasAiSignal:
                    widget.aiStatus == 'ALERT' || widget.aiStatus == 'OBSERVE',
                hasPresenceSignal: widget.presenceStatus == 'RETURN_HOME',
              ),
              child: child,
            );
          },
          child: Center(
            child: Text(
              shortLabel.isNotEmpty ? shortLabel : '?',
              style: const TextStyle(
                color: Colors.white,
                fontSize: 9,
                fontWeight: FontWeight.bold,
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// CustomPainter for the livestock marker.
///
/// Draws a filled circle (health color) and an optional fence border:
/// - APPROACH: dashed dark gray circle
/// - BREACH: solid thick black circle with pulsing glow
class _LivestockMarkerPainter extends CustomPainter {
  const _LivestockMarkerPainter({
    required this.fillColor,
    required this.fenceStatus,
    required this.breachProgress,
    this.hasHealthTicket = false,
    this.hasAiSignal = false,
    this.hasPresenceSignal = false,
  });

  final Color fillColor;
  final String fenceStatus;
  final double breachProgress;
  final bool hasHealthTicket;
  final bool hasAiSignal;
  final bool hasPresenceSignal;

  static const double _baseRadius = 12.0;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);

    // FAR / BREACH: red pulsing glow ring
    if (_isFar(fenceStatus)) {
      final glowAlpha = 0.2 + 0.5 * breachProgress;
      final glowRadius = _baseRadius + 2 + 3 * breachProgress;
      final glowPaint = Paint()
        ..color = AppColors.danger.withValues(alpha: glowAlpha)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 5);
      canvas.drawCircle(center, glowRadius, glowPaint);
    } else if (fenceStatus == 'JUST_LEFT') {
      // Static amber halo: left the fence but still within the warning band.
      canvas.drawCircle(
        center,
        _baseRadius + 5,
        Paint()..color = AppColors.warningStrong.withValues(alpha: 0.2),
      );
    }

    // Filled circle (health color)
    canvas.drawCircle(center, _baseRadius, Paint()..color = fillColor);

    // Shadow for depth
    final shadowPaint = Paint()
      ..color = Colors.black.withValues(alpha: 0.15)
      ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 2);
    canvas.drawCircle(center, _baseRadius + 1, shadowPaint);

    // NIX-245: open health ticket → small red dot at top-right
    if (hasHealthTicket) {
      final dotCenter = Offset(
        center.dx + _baseRadius * 0.85,
        center.dy - _baseRadius * 0.85,
      );
      canvas.drawCircle(dotCenter, 5.5, Paint()..color = Colors.white);
      canvas.drawCircle(dotCenter, 4.0, Paint()..color = AppColors.danger);
    }

    _drawStatusDot(canvas, center, -1, 1, AppColors.aiAnomaly, hasAiSignal);
    _drawStatusDot(
      canvas,
      center,
      1,
      1,
      livestockPresenceColor(),
      hasPresenceSignal,
    );

    // Fence border
    if (fenceStatus == 'APPROACH') {
      _drawDashedCircle(canvas, center, _baseRadius + 2);
    } else if (fenceStatus == 'JUST_LEFT') {
      canvas.drawCircle(
        center,
        _baseRadius + 1.5,
        Paint()
          ..color = AppColors.warningStrong
          ..style = PaintingStyle.stroke
          ..strokeWidth = 3,
      );
    } else if (_isFar(fenceStatus)) {
      final borderAlpha = 0.5 + 0.5 * breachProgress;
      final borderPaint = Paint()
        ..color = AppColors.danger.withValues(alpha: borderAlpha)
        ..style = PaintingStyle.stroke
        ..strokeWidth = 3;
      canvas.drawCircle(center, _baseRadius + 1.5, borderPaint);
    }
  }

  void _drawDashedCircle(Canvas canvas, Offset center, double radius) {
    const dashCount = 16;
    const sweepAngle = 2 * pi / 16;
    const halfDash = sweepAngle * 0.4;

    final paint = Paint()
      ..color = AppColors.fenceApproach
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2;

    final rect = Rect.fromCircle(center: center, radius: radius);
    for (int i = 0; i < dashCount; i++) {
      final startAngle = i * sweepAngle;
      canvas.drawArc(rect, startAngle, halfDash, false, paint);
    }
  }

  void _drawStatusDot(
    Canvas canvas,
    Offset center,
    double dx,
    double dy,
    Color color,
    bool visible,
  ) {
    if (!visible) return;
    final dotCenter = Offset(
      center.dx + _baseRadius * 0.85 * dx,
      center.dy + _baseRadius * 0.85 * dy,
    );
    canvas.drawCircle(dotCenter, 5.0, Paint()..color = Colors.white);
    canvas.drawCircle(dotCenter, 3.5, Paint()..color = color);
  }

  @override
  bool shouldRepaint(covariant _LivestockMarkerPainter old) {
    return fillColor != old.fillColor ||
        fenceStatus != old.fenceStatus ||
        breachProgress != old.breachProgress ||
        hasHealthTicket != old.hasHealthTicket ||
        hasAiSignal != old.hasAiSignal ||
        hasPresenceSignal != old.hasPresenceSignal;
  }
}
