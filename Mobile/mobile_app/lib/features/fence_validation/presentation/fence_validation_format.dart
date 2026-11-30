// Shared formatting helpers for the fence-validation detail/compare pages.
//
// Metric keys and directions are fixed by the backend
// (FenceValidationMetricsCalculator): keep the ordering stable so the report
// grid and the compare table always show the same eight rows in the same
// order as prototype screens 6 and 7.
import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/metric_cell.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/validation_status_chip.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Display order of the eight report metrics.
const List<String> validationMetricOrder = [
  'detectRate',
  'missRate',
  'falseAlarmRate',
  'falseAlarmsPerDay',
  'p95Latency',
  'recoveryRate',
  'typeAccuracy',
  'duplicateRate',
];

/// Metrics where a smaller value is better.
const Set<String> _lowerIsBetter = {
  'missRate',
  'falseAlarmRate',
  'falseAlarmsPerDay',
  'p95Latency',
  'duplicateRate',
};

bool validationMetricLowerIsBetter(String key) => _lowerIsBetter.contains(key);

String validationMetricLabel(AppLocalizations l10n, String key) {
  return switch (key) {
    'detectRate' => l10n.fenceValidationDetectRate,
    'missRate' => l10n.fenceValidationMetricMissRate,
    'falseAlarmRate' => l10n.fenceValidationMetricFalseAlarmRate,
    'falseAlarmsPerDay' => l10n.fenceValidationMetricFalseAlarmsPerDay,
    'p95Latency' => l10n.fenceValidationP95Latency,
    'recoveryRate' => l10n.fenceValidationMetricRecoveryRate,
    'typeAccuracy' => l10n.fenceValidationMetricTypeAccuracy,
    'duplicateRate' => l10n.fenceValidationMetricDuplicateRate,
    _ => key,
  };
}

String validationConclusionLabel(AppLocalizations l10n, String? conclusion) {
  return switch (conclusion) {
    'PASS' => l10n.fenceValidationPassed,
    'FAIL' => l10n.fenceValidationFailed,
    'INSUFFICIENT_SAMPLE' => l10n.fenceValidationInsufficient,
    null => l10n.fenceValidationInsufficient,
    _ => conclusion,
  };
}

ValidationChipStatus validationConclusionChipStatus(String? conclusion) {
  return switch (conclusion) {
    'PASS' => ValidationChipStatus.passed,
    'FAIL' => ValidationChipStatus.failed,
    _ => ValidationChipStatus.insufficient,
  };
}

Color validationConclusionColor(String? conclusion) {
  return switch (conclusion) {
    'PASS' => AppColors.successStrong,
    'FAIL' => AppColors.dangerStrong,
    _ => AppColors.warningStrong,
  };
}

Color validationConclusionBackground(String? conclusion) {
  return switch (conclusion) {
    'PASS' => AppColors.successSoft,
    'FAIL' => AppColors.dangerSoft,
    _ => AppColors.warningSoft,
  };
}

String validationUnitSuffix(AppLocalizations l10n, String? unit) {
  return switch (unit) {
    'PERCENT' => '%',
    'SECONDS' => l10n.fenceValidationUnitSeconds,
    'COUNT_PER_DAY' => l10n.fenceValidationUnitPerDay,
    _ => '',
  };
}

/// `92`, `3.8`, `78.4` — drops a trailing `.0` for readability.
String formatMetricNumber(double? value, {int decimals = 1}) {
  if (value == null) return '—';
  if (value == value.roundToDouble()) return value.toStringAsFixed(0);
  return value.toStringAsFixed(decimals);
}

String formatMetricValue(
  AppLocalizations l10n,
  String key,
  double? value, {
  String? unit,
}) {
  final resolvedUnit = unit ?? validationMetricUnit(key);
  final suffix = validationUnitSuffix(l10n, resolvedUnit);
  final decimals = resolvedUnit == 'COUNT_PER_DAY' ? 1 : 1;
  return '${formatMetricNumber(value, decimals: decimals)}$suffix';
}

String? validationMetricUnit(String key) {
  return switch (key) {
    'detectRate' || 'missRate' || 'falseAlarmRate' || 'recoveryRate' ||
    'typeAccuracy' || 'duplicateRate' => 'PERCENT',
    'p95Latency' => 'SECONDS',
    'falseAlarmsPerDay' => 'COUNT_PER_DAY',
    _ => null,
  };
}

String formatDelta(AppLocalizations l10n, String key, double? delta) {
  if (delta == null) return '—';
  if (delta.abs() < 0.05) return '0';
  final sign = delta > 0 ? '+' : '-';
  final unit = validationMetricUnit(key);
  if (unit == 'PERCENT') {
    return '$sign${formatMetricNumber(delta.abs())}pt';
  }
  final suffix = validationUnitSuffix(l10n, unit);
  return '$sign${formatMetricNumber(delta.abs())}$suffix';
}

Color deltaColor(String key, double? delta) {
  if (delta == null || delta.abs() < 0.05) return AppColors.textSecondary;
  final improved = validationMetricLowerIsBetter(key) ? delta < 0 : delta > 0;
  return improved ? AppColors.successStrong : AppColors.dangerStrong;
}

String metricThresholdLabel(
  AppLocalizations l10n,
  ValidationMetric metric,
) {
  final threshold = metric.threshold;
  if (threshold == null) return '';
  final suffix = validationUnitSuffix(l10n, metric.unit);
  final formatted = '${formatMetricNumber(threshold)}$suffix';
  return switch (metric.direction ?? (validationMetricLowerIsBetter(metric.key) ? 'LTE' : 'GTE')) {
    'LTE' => l10n.fenceValidationThresholdLte(formatted),
    'REFERENCE' => '',
    _ => l10n.fenceValidationThresholdGte(formatted),
  };
}

MetricCellTone metricCellTone(ValidationMetric metric) {
  if (metric.insufficientSample) return MetricCellTone.neutral;
  return switch (metric.met) {
    true => MetricCellTone.success,
    false => MetricCellTone.danger,
    null => MetricCellTone.neutral,
  };
}

/// Formats the two failed-metric gap lines (`检出率 92% < 95%（差 3 个百分点）`).
String failedMetricLine(
  AppLocalizations l10n,
  ValidationFailedMetric failed,
  ValidationMetric? metric,
) {
  final unit = metric?.unit ?? validationMetricUnit(failed.key);
  final suffix = validationUnitSuffix(l10n, unit);
  final label = validationMetricLabel(l10n, failed.key);
  final actual = '${formatMetricNumber(failed.actual)}$suffix';
  final threshold = '${formatMetricNumber(failed.threshold)}$suffix';
  final rawDiff = (failed.actual ?? 0) - (failed.threshold ?? 0);
  final diff = rawDiff.abs();
  final diffText = switch (unit) {
    'PERCENT' => l10n.fenceValidationDeltaPoints(formatMetricNumber(diff)),
    'COUNT_PER_DAY' => '${formatMetricNumber(diff)}$suffix',
    'SECONDS' => '${formatMetricNumber(diff)}$suffix',
    _ => formatMetricNumber(diff),
  };
  final isLte = (failed.direction ?? 'GTE') == 'LTE';
  return isLte
      ? l10n.fenceValidationGapAbove(label, actual, threshold, diffText)
      : l10n.fenceValidationGapBelow(label, actual, threshold, diffText);
}

String formatShortDate(DateTime? value) {
  if (value == null) return '—';
  final local = value.toLocal();
  return '${_two(local.month)}-${_two(local.day)} ${_two(local.hour)}:${_two(local.minute)}';
}

String formatTime(DateTime? value) {
  if (value == null) return '--:--:--';
  final local = value.toLocal();
  return '${_two(local.hour)}:${_two(local.minute)}:${_two(local.second)}';
}

String formatDateRange(DateTime? start, DateTime? end) {
  return '${formatShortDate(start)} ~ ${formatShortDate(end)}';
}

String formatDay(DateTime? value) {
  if (value == null) return '—';
  final local = value.toLocal();
  return '${_two(local.month)}-${_two(local.day)}';
}

String formatDurationHours(DateTime? start, DateTime? end) {
  if (start == null) return '0';
  final resolvedEnd = end ?? DateTime.now();
  final hours = resolvedEnd.difference(start).inHours;
  return hours <= 0 ? '0' : '$hours';
}

String _two(int value) => value.toString().padLeft(2, '0');
