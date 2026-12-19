import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';

/// Arc sweep (degrees) for the collected-frames progress ring: capped at a
/// full circle once the target is reached (prototype 70% ring at 14/20).
double calibrationProgressSweepDegrees(int frameCount) {
  final ratio = (frameCount / kCalibrationTargetFrames).clamp(0.0, 1.0);
  return ratio * 360;
}

/// M2 session progress ring (prototype 92 px, stroke 8, primary arc on an
/// outline track, round caps). The centre shows the raw frame count "n/20" —
/// overshoot (24/20) stays honest while the arc itself caps at 100%.
class SessionProgressRing extends StatelessWidget {
  const SessionProgressRing({super.key, required this.frameCount});

  final int frameCount;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      key: const Key('calibration-progress-ring'),
      width: 92,
      height: 92,
      child: CustomPaint(
        painter: _RingPainter(frameCount: frameCount),
        child: Center(
          child: Text(
            key: const Key('calibration-progress-label'),
            '$frameCount/$kCalibrationTargetFrames',
            style: const TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.w600,
              color: AppColors.calibrationText,
              fontFeatures: [FontFeature.tabularFigures()],
            ),
          ),
        ),
      ),
    );
  }
}

class _RingPainter extends CustomPainter {
  const _RingPainter({required this.frameCount});

  final int frameCount;

  @override
  void paint(Canvas canvas, Size size) {
    const strokeWidth = 8.0;
    final radius = (size.shortestSide - strokeWidth) / 2;
    final centre = size.center(Offset.zero);
    final trackPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = strokeWidth
      ..color = AppColors.calibrationOutline;
    final progressPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = strokeWidth
      ..strokeCap = StrokeCap.round
      ..color = AppColors.calibrationPrimary;

    canvas.drawCircle(centre, radius, trackPaint);

    final sweepDegrees = calibrationProgressSweepDegrees(frameCount);
    if (sweepDegrees <= 0) return;
    // Start at 12 o'clock, clockwise — matches the prototype SVG arc.
    const startAngle = -math.pi / 2;
    final sweep = sweepDegrees * math.pi / 180;
    if (sweepDegrees >= 360) {
      canvas.drawCircle(centre, radius, progressPaint);
    } else {
      canvas.drawArc(
        Rect.fromCircle(center: centre, radius: radius),
        startAngle,
        sweep,
        false,
        progressPaint,
      );
    }
  }

  @override
  bool shouldRepaint(covariant _RingPainter old) =>
      old.frameCount != frameCount;
}
