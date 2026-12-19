import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';

/// Slider thumb (tokens §2.10): 26×26 white disc with a 3 px primary ring
/// and the card shadow; grey ring when disabled (stale-override state).
class _GuardrailThumbShape extends SliderComponentShape {
  const _GuardrailThumbShape({this.enabled = true});

  final bool enabled;

  static const _radius = 13.0;

  @override
  Size getPreferredSize(bool isEnabled, bool isDiscrete) =>
      const Size(_radius * 2, _radius * 2);

  @override
  void paint(
    PaintingContext context,
    Offset center, {
    required Animation<double> activationAnimation,
    required Animation<double> enableAnimation,
    required bool isDiscrete,
    required TextPainter labelPainter,
    required RenderBox parentBox,
    required SliderThemeData sliderTheme,
    required TextDirection textDirection,
    required double value,
    required double textScaleFactor,
    required Size sizeWithOverflow,
  }) {
    final canvas = context.canvas;
    // Soft shadow under the disc (prototype .knob box-shadow).
    canvas.drawCircle(
      center + const Offset(0, 1),
      _radius,
      Paint()
        ..color = AppShadows.card.first.color
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 3),
    );
    canvas.drawCircle(center, _radius, Paint()..color = AppColors.surface);
    canvas.drawCircle(
      center,
      _radius - 1.5,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 3
        ..color = enabled
            ? AppColors.calibrationPrimary
            : AppColors.calibrationTextTertiary,
    );
  }
}

/// Vertical dashed guard line (tokens §2.10: 3 px wide, 22 px tall,
/// 3-on/3-off dashes, text-tertiary) drawn at both guardrail endpoints.
class _DashedGuardLine extends StatelessWidget {
  const _DashedGuardLine();

  @override
  Widget build(BuildContext context) {
    return CustomPaint(
      size: const Size(3, 22),
      painter: _DashedGuardPainter(),
    );
  }
}

class _DashedGuardPainter extends CustomPainter {
  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()..color = AppColors.calibrationTextTertiary;
    const dash = 3.0;
    for (var y = 0.0; y < size.height; y += dash * 2) {
      canvas.drawRect(
        Rect.fromLTWH(0, y, size.width, dash),
        paint,
      );
    }
  }

  @override
  bool shouldRepaint(covariant _DashedGuardPainter oldDelegate) => false;
}

/// M4 guardrail slider (tokens doc §2.10): 10 px pill track, primary fill,
/// white 26 px thumb with a primary ring, dashed guard lines at both
/// endpoints, and the min/max labels ("more sensitive"/"quieter") below.
/// The stale-override state renders the whole control grey and disabled.
class GuardrailSlider extends StatelessWidget {
  const GuardrailSlider({
    super.key,
    required this.minM,
    required this.maxM,
    required this.valueM,
    required this.lowLabel,
    required this.highLabel,
    required this.onChanged,
    this.enabled = true,
  });

  final double minM;
  final double maxM;
  final double valueM;
  final String lowLabel;
  final String highLabel;
  final ValueChanged<double> onChanged;
  final bool enabled;

  @override
  Widget build(BuildContext context) {
    final greyed = !enabled;
    final activeColor = greyed
        ? AppColors.calibrationTextTertiary
        : AppColors.calibrationPrimary;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        SizedBox(
          key: const Key('guardrail-slider'),
          height: 34,
          child: Stack(
            clipBehavior: Clip.none,
            alignment: Alignment.center,
            children: [
              // Dashed guardrails at both endpoints (left:0 / right:0).
              const Positioned(
                left: 0,
                child: _DashedGuardLine(),
              ),
              const Positioned(
                right: 0,
                child: _DashedGuardLine(),
              ),
              Positioned.fill(
                left: 6,
                right: 6,
                child: SliderTheme(
                  data: SliderTheme.of(context).copyWith(
                    trackHeight: 10,
                    trackShape: const RoundedRectSliderTrackShape(),
                    activeTrackColor: activeColor,
                    inactiveTrackColor: AppColors.calibrationOutline,
                    thumbColor: AppColors.surface,
                    overlayShape:
                        const RoundSliderOverlayShape(overlayRadius: 18),
                    overlayColor:
                        AppColors.calibrationPrimary.withValues(alpha: 0.12),
                    thumbShape: _GuardrailThumbShape(enabled: enabled),
                    disabledActiveTrackColor:
                        AppColors.calibrationTextTertiary,
                    disabledInactiveTrackColor: AppColors.calibrationOutline,
                    disabledThumbColor: AppColors.surface,
                  ),
                  child: Slider(
                    value: valueM.clamp(minM, maxM),
                    min: minM,
                    max: maxM,
                    // No `enabled` flag on Slider — a null onChanged is the
                    // disabled state (grey track + grey ring thumb).
                    onChanged: enabled ? onChanged : null,
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 4),
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Flexible(
              child: Text(
                key: const Key('guardrail-slider-min-label'),
                lowLabel,
                style: const TextStyle(
                  fontSize: 12,
                  color: AppColors.calibrationTextTertiary,
                ),
              ),
            ),
            const SizedBox(width: 12),
            Flexible(
              child: Text(
                key: const Key('guardrail-slider-max-label'),
                highLabel,
                textAlign: TextAlign.right,
                style: const TextStyle(
                  fontSize: 12,
                  color: AppColors.calibrationTextTertiary,
                ),
              ),
            ),
          ],
        ),
      ],
    );
  }
}
