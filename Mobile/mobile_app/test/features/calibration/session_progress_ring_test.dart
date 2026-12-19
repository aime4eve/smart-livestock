import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/session_progress_ring.dart';

void main() {
  // Arc-sweep mapping: capped at a full circle past the target frames.
  test('progress sweep maps 0 / mid / target / overshoot frames', () {
    expect(calibrationProgressSweepDegrees(0), 0);
    expect(calibrationProgressSweepDegrees(7), closeTo(126, 0.01));
    expect(calibrationProgressSweepDegrees(kCalibrationTargetFrames), 360);
    expect(calibrationProgressSweepDegrees(kCalibrationTargetFrames + 4), 360);
  });

  // Widget three-state check (Task 14 ruling): 0 / ~70% / overshoot. The
  // centre label always shows the raw frame count "n/20" (92 px box).
  testWidgets('progress ring renders 0 / 14 / 24 frame states', (tester) async {
    Future<Size> pumpWith(int frameCount) async {
      await tester.pumpWidget(
        MaterialApp(
          home: Scaffold(
            body: Center(child: SessionProgressRing(frameCount: frameCount)),
          ),
        ),
      );
      return tester.getSize(find.byKey(const Key('calibration-progress-ring')));
    }

    // 0 frames: empty ring with the 0/20 label.
    var size = await pumpWith(0);
    expect(size, const Size(92, 92));
    expect(find.text('0/$kCalibrationTargetFrames'), findsOneWidget);

    // ~70% state (prototype figure): 14/20 → 252°.
    size = await pumpWith(14);
    expect(size, const Size(92, 92));
    expect(find.text('14/$kCalibrationTargetFrames'), findsOneWidget);

    // Overshoot: the label stays honest while the arc caps at 100%.
    size = await pumpWith(24);
    expect(size, const Size(92, 92));
    expect(find.text('24/$kCalibrationTargetFrames'), findsOneWidget);
  });
}
