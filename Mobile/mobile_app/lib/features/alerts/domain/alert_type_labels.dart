import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Single mapping from backend alert type codes to localized display names
/// (issue #154 / plan T10). Covers ALL 16 backend alert types in both
/// locales via the `alertType*` full-name keys.
///
/// The guard test (`test/features/alerts/alert_type_labels_test.dart`)
/// enumerates the full backend set and fails if any code maps to itself or
/// to an empty string, so adding a backend type without a label breaks the
/// build instead of leaking the enum into the UI.
String alertTypeLabel(AppLocalizations l10n, String type) {
  return switch (type) {
    // Fence
    'FENCE_BREACH' => l10n.alertTypeFenceBreach,
    'FENCE_APPROACH' => l10n.alertTypeFenceApproach,
    'ZONE_APPROACH' => l10n.alertTypeZoneApproach,
    // Health
    'TEMPERATURE_ABNORMAL' => l10n.alertTypeTemperatureAbnormal,
    'DIGESTIVE_ABNORMAL' => l10n.alertTypeDigestiveAbnormal,
    'ESTRUS' => l10n.alertTypeEstrus,
    'EPIDEMIC' => l10n.alertTypeEpidemic,
    'AI_ANOMALY' => l10n.alertTypeAiAnomaly,
    'CALVING_WARNING' => l10n.alertTypeCalvingWarning,
    // Device
    'DEVICE_TAMPER' => l10n.alertTypeDeviceTamper,
    'DEVICE_LOW_BATTERY' => l10n.alertTypeDeviceLowBattery,
    'DEVICE_OFFLINE' => l10n.alertTypeDeviceOffline,
    'LINK_QUALITY' => l10n.alertTypeLinkQuality,
    'DEVICE_CLOCK_ABNORMAL' => l10n.alertTypeDeviceClockAbnormal,
    // Presence
    'OUTLIER' => l10n.alertTypeOutlier,
    'RETURN_HOME' => l10n.alertTypeReturnHome,
    // Forward compatibility: codes outside the backend enum keep the raw
    // fallback (legacy payloads can still carry retired codes).
    _ => type,
  };
}
