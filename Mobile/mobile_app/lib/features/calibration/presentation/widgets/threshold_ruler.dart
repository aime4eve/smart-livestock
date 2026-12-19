import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';

/// Ruler span for the hold/open split: the 50 m fence buffer is the natural
/// right edge (prototype: 9.9 m at 20%, 12.4 m at 25% — both ≈ value/50).
const double kThresholdRulerMaxM = 50.0;

/// Hold-segment fraction for [thresholdM] on the 50 m ruler, clamped so the
/// tick label never touches the ruler edges (prototype 20%/25% instances).
double thresholdRulerHoldFraction(double thresholdM) =>
    (thresholdM / kThresholdRulerMaxM).clamp(0.12, 0.85);

/// Two-zone alert ruler shared by the M3 impact card and the M4 sensitivity
/// preview (tokens doc §2.9): amber "hold" segment + danger "open" segment
/// split at the threshold tick, zone verdicts above, tick label below.
///
/// Layout follows the prototype stack: verdict labels at top (12px w600),
/// 12 px-high pill bar at top 26, 2×20 tick mark across it, tick text at
/// top 42 (11px, text-tertiary).
class ThresholdRuler extends StatelessWidget {
  const ThresholdRuler({
    super.key,
    required this.thresholdM,
    required this.tickLabel,
    required this.holdLabel,
    required this.openLabel,
    this.fenceEdgeLabel,
    this.bufferOutsideLabel,
    this.bufferOutsideAnchor = 0.6,
  });

  /// Threshold value in meters — drives the hold/open split position.
  final double thresholdM;

  /// Text under the tick mark (e.g. "9.9 m").
  final String tickLabel;

  /// Amber verdict above the hold zone (left of the tick).
  final String holdLabel;

  /// Danger verdict above the open zone (right of the tick).
  final String openLabel;

  /// Static "fence edge" scale label at the far left (M3 only).
  final String? fenceEdgeLabel;

  /// Static scale label anchored at [bufferOutsideAnchor] of the width
  /// (prototype M3: "50 m 缓冲带外" at 60%).
  final String? bufferOutsideLabel;
  final double bufferOutsideAnchor;

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        final width = constraints.maxWidth;
        final holdFraction = thresholdRulerHoldFraction(thresholdM);
        // Alignment.x maps 0..100% → -1..1 (tick/label centring on the split).
        final splitAlignment = Alignment(holdFraction * 2 - 1, 0);
        return SizedBox(
          key: const Key('threshold-ruler'),
          height: 64,
          width: width,
          child: Stack(
            clipBehavior: Clip.none,
            children: [
              // Zone verdicts (prototype .arrow, 12px w600). The amber one
              // anchors just right of the split but stays on-screen; the
              // danger one right-aligns so long copy never overflows.
              Positioned(
                top: 0,
                left: (width * holdFraction + 4).clamp(width * 0.04, width * 0.5),
                child: Text(
                  key: const Key('threshold-ruler-hold-label'),
                  holdLabel,
                  style: const TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                    color: AppColors.calibrationAmber,
                  ),
                ),
              ),
              Positioned(
                top: 0,
                right: 0,
                child: Text(
                  key: const Key('threshold-ruler-open-label'),
                  openLabel,
                  textAlign: TextAlign.right,
                  style: const TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                    color: AppColors.calibrationDanger,
                  ),
                ),
              ),
              // Bar: hold (amber-weak/amber) + open (danger-weak/danger).
              Positioned(
                top: 26,
                left: 0,
                right: 0,
                child: SizedBox(
                  height: 12,
                  child: Row(
                    children: [
                      Expanded(
                        flex: (holdFraction * 1000).round(),
                        child: Container(
                          decoration: BoxDecoration(
                            color: AppColors.calibrationAmberWeak,
                            border:
                                Border.all(color: AppColors.calibrationAmber),
                            borderRadius: const BorderRadius.horizontal(
                              left: Radius.circular(999),
                            ),
                          ),
                        ),
                      ),
                      Expanded(
                        flex: 1000 - (holdFraction * 1000).round(),
                        child: Container(
                          decoration: BoxDecoration(
                            color: AppColors.calibrationDangerWeak,
                            border:
                                Border.all(color: AppColors.calibrationDanger),
                            borderRadius: const BorderRadius.horizontal(
                              right: Radius.circular(999),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              // Tick mark across the bar (2×20, text-tertiary).
              Positioned(
                top: 22,
                left: 0,
                right: 0,
                child: Align(
                  alignment: splitAlignment,
                  child: Container(
                    width: 2,
                    height: 20,
                    color: AppColors.calibrationTextTertiary,
                  ),
                ),
              ),
              // Tick label under the mark (11px).
              Positioned(
                top: 42,
                left: 0,
                right: 0,
                child: Align(
                  alignment: splitAlignment,
                  child: Text(
                    key: const Key('threshold-ruler-tick'),
                    tickLabel,
                    style: const TextStyle(
                      fontSize: 11,
                      color: AppColors.calibrationTextTertiary,
                    ),
                  ),
                ),
              ),
              // Optional static scale labels (M3 instance only).
              if (fenceEdgeLabel != null)
                Positioned(
                  top: 42,
                  left: width * 0.02,
                  child: Text(
                    fenceEdgeLabel!,
                    style: const TextStyle(
                      fontSize: 11,
                      color: AppColors.calibrationTextTertiary,
                    ),
                  ),
                ),
              if (bufferOutsideLabel != null)
                Positioned(
                  top: 42,
                  left: width * bufferOutsideAnchor,
                  child: Text(
                    bufferOutsideLabel!,
                    style: const TextStyle(
                      fontSize: 11,
                      color: AppColors.calibrationTextTertiary,
                    ),
                  ),
                ),
            ],
          ),
        );
      },
    );
  }
}
