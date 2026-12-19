/// Shared formatting for calibration metric values (prototype `.metric`).
///
/// `9.9` stays one decimal, whole numbers render without a trailing `.0`
/// (prototype: 9.9 m vs 15 m).
String formatCalibrationM(double value) {
  if (value % 1 == 0) return value.toStringAsFixed(0);
  return value.toStringAsFixed(1);
}
