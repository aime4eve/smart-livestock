/// Farm-global alert counters from GET /alerts/summary.
///
/// Invariant (guaranteed server-side): critical + warning + info == activeTotal.
/// Unread counts are per current user.
///
/// "Current alerts" (spec 2026-12-25 §2.1) = ACTIVE + NEEDS_ON_SITE rows that
/// are not suppressed by the farm. The server reports the two segments in
/// separate fields (`active` and `needsOnSite`); the [currentTotal],
/// [currentByGroup] and [currentUnread] getters merge them. Responses from
/// older servers without the needsOnSite fields parse as zeros, so the
/// getters then fall back to the legacy ACTIVE-only scope.
class RanchAlertSummary {
  const RanchAlertSummary({
    required this.activeTotal,
    required this.unread,
    required this.critical,
    required this.warning,
    required this.info,
    required this.byGroup,
    required this.byGroupUnread,
    required this.resolved,
    this.needsOnSite = 0,
    this.needsOnSiteByGroup = const GroupCounts(),
    this.needsOnSiteUnread = 0,
    this.fenceBreakdown = const FenceBreakdown(),
    this.healthBreakdown = const HealthBreakdown(),
    this.deviceBreakdown = const DeviceBreakdown(),
  });

  final int activeTotal;
  final int unread;
  final int critical;
  final int warning;
  final int info;
  final GroupCounts byGroup;
  final GroupCounts byGroupUnread;
  final int resolved;

  /// NEEDS_ON_SITE rows (device-offline aged "needs on-site visit") that are
  /// not farm-suppressed; part of the current-alert scope.
  final int needsOnSite;

  /// Per-group NEEDS_ON_SITE counts (same four groups as [byGroup]).
  final GroupCounts needsOnSiteByGroup;

  /// Per-user unread count within the NEEDS_ON_SITE segment.
  final int needsOnSiteUnread;

  /// Fence composition by phase (approaching / justLeft / far).
  final FenceBreakdown fenceBreakdown;

  /// Health composition by type (fever / digestive / estrus / epidemic /
  /// ai / calving).
  final HealthBreakdown healthBreakdown;

  /// Device composition by type (offline / lowBattery / tamper /
  /// clockAbnormal / linkQuality / needsOnSite).
  final DeviceBreakdown deviceBreakdown;

  /// Current-alert total = ACTIVE + NEEDS_ON_SITE (farm-visible scope).
  int get currentTotal => activeTotal + needsOnSite;

  /// Current-alert counts per group = [byGroup] + [needsOnSiteByGroup].
  GroupCounts get currentByGroup => GroupCounts(
        fence: byGroup.fence + needsOnSiteByGroup.fence,
        health: byGroup.health + needsOnSiteByGroup.health,
        device: byGroup.device + needsOnSiteByGroup.device,
        presence: byGroup.presence + needsOnSiteByGroup.presence,
      );

  /// Unread within the current-alert scope (only surfaced inside the alert
  /// center); = [unread] + [needsOnSiteUnread].
  int get currentUnread => unread + needsOnSiteUnread;

  factory RanchAlertSummary.fromJson(Map<String, dynamic> m) {
    final active = m['active'] is Map<String, dynamic>
        ? m['active'] as Map<String, dynamic>
        : <String, dynamic>{};
    return RanchAlertSummary(
      activeTotal: active['total'] as int? ?? 0,
      unread: active['unread'] as int? ?? 0,
      critical: active['critical'] as int? ?? 0,
      warning: active['warning'] as int? ?? 0,
      info: active['info'] as int? ?? 0,
      byGroup: GroupCounts.fromJson(active['byGroup']),
      byGroupUnread: GroupCounts.fromJson(active['byGroupUnread']),
      resolved: m['resolved'] as int? ?? 0,
      needsOnSite: _asInt(m['needsOnSite']),
      needsOnSiteByGroup: GroupCounts.fromJson(m['needsOnSiteByGroup']),
      needsOnSiteUnread: _asInt(m['needsOnSiteUnread']),
      fenceBreakdown: FenceBreakdown.fromJson(m['fenceBreakdown']),
      healthBreakdown: HealthBreakdown.fromJson(m['healthBreakdown']),
      deviceBreakdown: DeviceBreakdown.fromJson(m['deviceBreakdown']),
    );
  }
}

/// Tolerant int parse for the needsOnSite-family fields: missing values and
/// values of an unexpected type both count as 0 (spec: stale cache entries
/// from before the deploy must deserialize as zeros).
int _asInt(Object? v) {
  if (v is int) return v;
  if (v is num) return v.toInt();
  return 0;
}

/// Fence composition by phase (server-side fenceBreakdown). Legacy engine
/// rows have no phase and are mapped by type server-side
/// (FENCE_APPROACH → approaching, FENCE_BREACH → far).
class FenceBreakdown {
  const FenceBreakdown({
    this.approaching = 0,
    this.justLeft = 0,
    this.far = 0,
  });

  final int approaching;
  final int justLeft;
  final int far;

  factory FenceBreakdown.fromJson(dynamic raw) {
    if (raw is! Map<String, dynamic>) {
      return const FenceBreakdown();
    }
    return FenceBreakdown(
      approaching: _asInt(raw['approaching']),
      justLeft: _asInt(raw['justLeft']),
      far: _asInt(raw['far']),
    );
  }
}

/// Health composition by type (server-side healthBreakdown).
class HealthBreakdown {
  const HealthBreakdown({
    this.fever = 0,
    this.digestive = 0,
    this.estrus = 0,
    this.epidemic = 0,
    this.ai = 0,
    this.calving = 0,
  });

  final int fever;
  final int digestive;
  final int estrus;
  final int epidemic;
  final int ai;
  final int calving;

  factory HealthBreakdown.fromJson(dynamic raw) {
    if (raw is! Map<String, dynamic>) {
      return const HealthBreakdown();
    }
    return HealthBreakdown(
      fever: _asInt(raw['fever']),
      digestive: _asInt(raw['digestive']),
      estrus: _asInt(raw['estrus']),
      epidemic: _asInt(raw['epidemic']),
      ai: _asInt(raw['ai']),
      calving: _asInt(raw['calving']),
    );
  }
}

/// Device composition by type (server-side deviceBreakdown). [needsOnSite]
/// is the aged-offline subset reported separately and is NOT part of the
/// per-type sum (mirrors the server contract).
class DeviceBreakdown {
  const DeviceBreakdown({
    this.offline = 0,
    this.lowBattery = 0,
    this.tamper = 0,
    this.clockAbnormal = 0,
    this.linkQuality = 0,
    this.needsOnSite = 0,
  });

  final int offline;
  final int lowBattery;
  final int tamper;
  final int clockAbnormal;
  final int linkQuality;
  final int needsOnSite;

  factory DeviceBreakdown.fromJson(dynamic raw) {
    if (raw is! Map<String, dynamic>) {
      return const DeviceBreakdown();
    }
    return DeviceBreakdown(
      offline: _asInt(raw['offline']),
      lowBattery: _asInt(raw['lowBattery']),
      tamper: _asInt(raw['tamper']),
      clockAbnormal: _asInt(raw['clockAbnormal']),
      linkQuality: _asInt(raw['linkQuality']),
      needsOnSite: _asInt(raw['needsOnSite']),
    );
  }
}

/// fence = FENCE_BREACH+FENCE_APPROACH+ZONE_APPROACH,
/// health = TEMPERATURE_ABNORMAL+DIGESTIVE_ABNORMAL+ESTRUS+EPIDEMIC+AI_ANOMALY
///   +CALVING_WARNING,
/// device = DEVICE_TAMPER+DEVICE_LOW_BATTERY+DEVICE_OFFLINE+LINK_QUALITY
///   +DEVICE_CLOCK_ABNORMAL,
/// presence = RETURN_HOME+OUTLIER.
class GroupCounts {
  const GroupCounts({
    this.fence = 0,
    this.health = 0,
    this.device = 0,
    this.presence = 0,
  });

  final int fence;
  final int health;
  final int device;
  final int presence;

  factory GroupCounts.fromJson(dynamic raw) {
    if (raw is! Map<String, dynamic>) {
      return const GroupCounts();
    }
    return GroupCounts(
      fence: raw['fence'] as int? ?? 0,
      health: raw['health'] as int? ?? 0,
      device: raw['device'] as int? ?? 0,
      presence: raw['presence'] as int? ?? 0,
    );
  }
}
