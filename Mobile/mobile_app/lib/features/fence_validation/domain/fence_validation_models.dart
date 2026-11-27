// Domain models for the fence-validation pilot (spec §8.2).
//
// The backend DTOs are flat records; these models keep only what the T5
// entry, list and wizard screens need. Every parser tolerates omitted fields
// because `GET /active` answers 200 with an empty payload when no session is
// running, and older sessions may not carry a readiness snapshot.

enum ValidationSessionStatus {
  draft('DRAFT'),
  ready('READY'),
  running('RUNNING'),
  natural('NATURAL'),
  completed('COMPLETED'),
  aborted('ABORTED'),
  unknown('');

  const ValidationSessionStatus(this.apiValue);

  final String apiValue;

  static ValidationSessionStatus parse(Object? raw) {
    final value = raw?.toString();
    if (value == null || value.isEmpty) return ValidationSessionStatus.unknown;
    for (final status in ValidationSessionStatus.values) {
      if (status.apiValue == value) return status;
    }
    return ValidationSessionStatus.unknown;
  }

  bool get isActive =>
      this == ValidationSessionStatus.running ||
      this == ValidationSessionStatus.natural;

  bool get isHistory =>
      this == ValidationSessionStatus.completed ||
      this == ValidationSessionStatus.aborted;
}

/// Tunable thresholds for a validation session (backend defaults in
/// `FenceValidationSessionDto.Params`).
class ValidationParams {
  const ValidationParams({
    this.alertTimeoutSeconds = defaultAlertTimeoutSeconds,
    this.minDetectRate = defaultMinDetectRate,
    this.maxFalseAlarmRate = defaultMaxFalseAlarmRate,
    this.maxFalseAlarmsPerDay = defaultMaxFalseAlarmsPerDay,
    this.minControlledEvents = defaultMinControlledEvents,
    this.observationHours = defaultObservationHours,
    this.maxLatencySeconds = defaultMaxLatencySeconds,
  });

  static const int defaultAlertTimeoutSeconds = 90;
  static const double defaultMinDetectRate = 95.0;
  static const double defaultMaxFalseAlarmRate = 5.0;
  static const double defaultMaxFalseAlarmsPerDay = 2.0;
  static const int defaultMinControlledEvents = 10;
  static const int defaultObservationHours = 72;
  static const int defaultMaxLatencySeconds = 90;

  final int alertTimeoutSeconds;
  final double minDetectRate;
  final double maxFalseAlarmRate;
  final double maxFalseAlarmsPerDay;
  final int minControlledEvents;
  final int observationHours;
  final int maxLatencySeconds;

  factory ValidationParams.fromJson(Map<String, dynamic>? json) {
    if (json == null) return const ValidationParams();
    return ValidationParams(
      alertTimeoutSeconds: _asInt(
        json['alertTimeoutSeconds'],
        defaultAlertTimeoutSeconds,
      ),
      minDetectRate: _asDouble(json['minDetectRate'], defaultMinDetectRate),
      maxFalseAlarmRate: _asDouble(
        json['maxFalseAlarmRate'],
        defaultMaxFalseAlarmRate,
      ),
      maxFalseAlarmsPerDay: _asDouble(
        json['maxFalseAlarmsPerDay'],
        defaultMaxFalseAlarmsPerDay,
      ),
      minControlledEvents: _asInt(
        json['minControlledEvents'],
        defaultMinControlledEvents,
      ),
      observationHours: _asInt(
        json['observationHours'],
        defaultObservationHours,
      ),
      maxLatencySeconds: _asInt(
        json['maxLatencySeconds'],
        defaultMaxLatencySeconds,
      ),
    );
  }

  Map<String, dynamic> toJson() => {
    'alertTimeoutSeconds': alertTimeoutSeconds,
    'minDetectRate': minDetectRate,
    'maxFalseAlarmRate': maxFalseAlarmRate,
    'maxFalseAlarmsPerDay': maxFalseAlarmsPerDay,
    'minControlledEvents': minControlledEvents,
    'observationHours': observationHours,
    'maxLatencySeconds': maxLatencySeconds,
  };

  ValidationParams copyWith({
    int? alertTimeoutSeconds,
    double? minDetectRate,
    double? maxFalseAlarmRate,
    double? maxFalseAlarmsPerDay,
    int? minControlledEvents,
    int? observationHours,
    int? maxLatencySeconds,
  }) => ValidationParams(
    alertTimeoutSeconds: alertTimeoutSeconds ?? this.alertTimeoutSeconds,
    minDetectRate: minDetectRate ?? this.minDetectRate,
    maxFalseAlarmRate: maxFalseAlarmRate ?? this.maxFalseAlarmRate,
    maxFalseAlarmsPerDay: maxFalseAlarmsPerDay ?? this.maxFalseAlarmsPerDay,
    minControlledEvents: minControlledEvents ?? this.minControlledEvents,
    observationHours: observationHours ?? this.observationHours,
    maxLatencySeconds: maxLatencySeconds ?? this.maxLatencySeconds,
  );
}

/// One row of the readiness checklist. The backend marks the first three
/// items as hard gates (`blocking == true`) and the last two as soft gates.
class ReadinessItem {
  const ReadinessItem({
    required this.key,
    required this.name,
    required this.passed,
    required this.blocking,
    this.value,
    this.detail,
  });

  final String key;
  final String name;
  final bool passed;
  final bool blocking;
  final String? value;
  final String? detail;

  bool get isHardGate => blocking;

  factory ReadinessItem.fromJson(Map<String, dynamic> json) => ReadinessItem(
    key: _asString(json['key']),
    name: _asString(json['name']),
    passed: _asBool(json['passed']),
    blocking: _asBool(json['blocking']),
    value: _asNullableString(json['value']),
    detail: _asNullableString(json['detail']),
  );
}

/// Response of `POST /sessions/{id}/readiness-check`.
class ReadinessCheck {
  const ReadinessCheck({
    required this.passed,
    required this.blocked,
    required this.forced,
    required this.items,
    required this.blockingKeys,
    this.gpsAccuracyMedianMeters,
    this.checkedAt,
  });

  final bool passed;
  final bool blocked;
  final bool forced;
  final List<ReadinessItem> items;
  final List<String> blockingKeys;
  final double? gpsAccuracyMedianMeters;
  final DateTime? checkedAt;

  List<ReadinessItem> get hardFailures => items
      .where((item) => item.blocking && !item.passed)
      .toList(growable: false);

  List<ReadinessItem> get softFailures => items
      .where((item) => !item.blocking && !item.passed)
      .toList(growable: false);

  factory ReadinessCheck.fromJson(Map<String, dynamic> json) {
    final rawItems = json['items'];
    final items = rawItems is List
        ? rawItems
              .whereType<Map<String, dynamic>>()
              .map(ReadinessItem.fromJson)
              .toList(growable: false)
        : const <ReadinessItem>[];
    final rawBlocking = json['blocking'];
    final blockingKeys = rawBlocking is List
        ? rawBlocking.map((e) => e.toString()).toList(growable: false)
        : const <String>[];
    return ReadinessCheck(
      passed: _asBool(json['passed']),
      blocked: _asBool(json['blocked']),
      forced: _asBool(json['forced']),
      items: items,
      blockingKeys: blockingKeys,
      gpsAccuracyMedianMeters: _asNullableDouble(
        json['gpsAccuracyMedianMeters'],
      ),
      checkedAt: _asDateTime(json['checkedAt']),
    );
  }
}

/// `FenceValidationSessionDto` (list/detail/create/patch) plus the lighter
/// `ActiveSessionDto` (`id` is serialized as `sessionId` there).
class ValidationSession {
  const ValidationSession({
    required this.id,
    required this.siteFenceName,
    required this.status,
    required this.params,
    this.siteFenceId,
    this.siteSource,
    this.participantLivestockIds = const [],
    this.readiness,
    this.controlledRounds = 0,
    this.validControlledExits = 0,
    this.startedAt,
    this.controlledEndedAt,
    this.naturalStartedAt,
    this.completedAt,
    this.createdAt,
    this.abortReason,
    this.conclusion,
    this.summary,
    this.gpsAccuracyLabel,
  });

  final int id;
  final int? siteFenceId;
  final String siteFenceName;
  final String? siteSource;
  final ValidationSessionStatus status;
  final ValidationParams params;
  final List<int> participantLivestockIds;
  final ReadinessCheck? readiness;
  final int controlledRounds;
  final int validControlledExits;
  final DateTime? startedAt;
  final DateTime? controlledEndedAt;
  final DateTime? naturalStartedAt;
  final DateTime? completedAt;
  final DateTime? createdAt;
  final String? abortReason;
  final String? conclusion;

  /// Qualitative GPS label returned by the active-session endpoint
  /// (`良好` / `一般` / `差` / `未知`, localised by the backend). Only used by
  /// the fence-list badge; the report keeps the numeric median instead.
  final String? gpsAccuracyLabel;

  /// Headline metrics from the frozen conclusion snapshot; only completed
  /// sessions carry them. Null means "no snapshot yet / aborted".
  final ValidationSummary? summary;

  bool get isActive => status.isActive;
  bool get isHistory => status.isHistory;

  /// Display range for the history row; falls back to creation time.
  DateTime? get displayStart => startedAt ?? createdAt;
  DateTime? get displayEnd => completedAt ?? controlledEndedAt;

  factory ValidationSession.fromJson(Map<String, dynamic> json) {
    final rawParams = json['params'];
    final rawReadiness = json['readiness'];
    final rawParticipants = json['participantLivestockIds'];
    // ActiveSessionDto carries minControlledEvents at the top level instead of
    // nesting a Params object.
    final baseParams = ValidationParams.fromJson(
      rawParams is Map<String, dynamic> ? rawParams : null,
    );
    final params = json['minControlledEvents'] is num
        ? baseParams.copyWith(
            minControlledEvents: _asInt(json['minControlledEvents'], 10),
          )
        : baseParams;
    final participants = rawParticipants is List
        ? rawParticipants
              .map((e) => _asInt(e, 0))
              .where((id) => id > 0)
              .toList(growable: false)
        : const <int>[];
    return ValidationSession(
      id: _asInt(json['id'] ?? json['sessionId'], 0),
      siteFenceId: json['siteFenceId'] == null
          ? null
          : _asInt(json['siteFenceId'], 0),
      siteFenceName: _asString(json['siteFenceName']),
      siteSource: _asNullableString(json['siteSource']),
      status: ValidationSessionStatus.parse(json['status']),
      params: params,
      participantLivestockIds: participants,
      readiness: rawReadiness is Map<String, dynamic>
          ? ReadinessCheck.fromJson(rawReadiness)
          : null,
      controlledRounds: _asInt(json['controlledRounds'], 0),
      validControlledExits: _asInt(json['validControlledExits'], 0),
      startedAt: _asDateTime(json['startedAt']),
      controlledEndedAt: _asDateTime(json['controlledEndedAt']),
      naturalStartedAt: _asDateTime(json['naturalStartedAt']),
      completedAt: _asDateTime(json['completedAt']),
      createdAt: _asDateTime(json['createdAt']),
      abortReason: _asNullableString(json['abortReason']),
      conclusion: _asNullableString(json['conclusion']),
      summary: json['summary'] is Map<String, dynamic>
          ? ValidationSummary.fromJson(json['summary'] as Map<String, dynamic>)
          : null,
      gpsAccuracyLabel: _asNullableString(json['gpsAccuracyLabel']),
    );
  }
}

/// Three headline numbers the backend lifts out of the frozen conclusion
/// snapshot, so the history list renders without one report call per row.
class ValidationSummary {
  const ValidationSummary({
    this.conclusion,
    this.detectRate,
    this.p95LatencySeconds,
    this.falseAlarmRate,
  });

  final String? conclusion;
  final double? detectRate;
  final double? p95LatencySeconds;
  final double? falseAlarmRate;

  bool get hasMetrics =>
      detectRate != null ||
      p95LatencySeconds != null ||
      falseAlarmRate != null;

  factory ValidationSummary.fromJson(Map<String, dynamic> json) {
    return ValidationSummary(
      conclusion: _asNullableString(json['conclusion']),
      detectRate: _asNullableDouble(json['detectRate']),
      p95LatencySeconds: _asNullableDouble(json['p95LatencySeconds']),
      falseAlarmRate: _asNullableDouble(json['falseAlarmRate']),
    );
  }
}

/// One page of `GET /sessions`.
class ValidationSessionPage {
  const ValidationSessionPage({
    required this.items,
    required this.page,
    required this.pageSize,
    required this.total,
  });

  final List<ValidationSession> items;
  final int page;
  final int pageSize;
  final int total;

  factory ValidationSessionPage.fromJson(Map<String, dynamic> json) {
    final rawItems = json['items'];
    final items = rawItems is List
        ? rawItems
              .whereType<Map<String, dynamic>>()
              .map(ValidationSession.fromJson)
              .toList(growable: false)
        : const <ValidationSession>[];
    return ValidationSessionPage(
      items: items,
      page: _asInt(json['page'], 1),
      pageSize: _asInt(json['pageSize'], 20),
      total: _asInt(json['total'], items.length),
    );
  }
}

class ValidationMetric {
  const ValidationMetric({
    required this.key,
    this.value,
    this.threshold,
    this.unit,
    this.direction,
    this.met,
    this.insufficientSample = false,
  });

  final String key;
  final double? value;
  final double? threshold;
  final String? unit;
  final String? direction;
  final bool? met;
  final bool insufficientSample;

  factory ValidationMetric.fromJson(Map<String, dynamic> json) =>
      ValidationMetric(
        key: _asString(json['key']),
        value: _asNullableDouble(json['value']),
        threshold: _asNullableDouble(json['threshold']),
        unit: _asNullableString(json['unit']),
        direction: _asNullableString(json['direction']),
        met: json['met'] is bool ? json['met'] as bool : null,
        insufficientSample: _asBool(json['insufficientSample']),
      );
}

/// One controlled ground-truth event registered by an operator (L1 truth).
///
/// `outcome` is `PENDING` / `HIT` / `MISS` / `VOID`; `kind` is `EXIT` or
/// `RETURN`. `l3Verdict` is set by the manual trajectory review and is only
/// meaningful on MISS events.
class ValidationEvent {
  const ValidationEvent({
    this.id = 0,
    this.occurredAt,
    this.round = 0,
    this.livestockId,
    this.outcome,
    this.kind,
    this.matchedAlertId,
    this.matchedAlertType,
    this.latencySeconds,
    this.l3Verdict,
    this.reviewVerdict,
    this.note,
    this.voidReason,
  });

  final int id;
  final DateTime? occurredAt;
  final int round;
  final int? livestockId;
  final String? outcome;
  final String? kind;
  final int? matchedAlertId;
  final String? matchedAlertType;
  final int? latencySeconds;
  final String? l3Verdict;
  final String? reviewVerdict;
  final String? note;
  final String? voidReason;

  bool get isExit => kind == 'EXIT';
  bool get isReturn => kind == 'RETURN';
  bool get isHit => outcome == 'HIT';
  bool get isMiss => outcome == 'MISS';
  bool get isVoid => outcome == 'VOID';

  /// True when a human L3 review has already been recorded.
  bool get hasL3Verdict => l3Verdict != null && l3Verdict != 'NONE';

  factory ValidationEvent.fromJson(Map<String, dynamic> json) {
    return ValidationEvent(
      id: _asInt(json['id'], 0),
      occurredAt: _asDateTime(json['occurredAt']),
      round: _asInt(json['round'], 0),
      livestockId: json['livestockId'] == null
          ? null
          : _asInt(json['livestockId'], 0),
      outcome: _asNullableString(json['outcome']),
      kind: _asNullableString(json['kind']),
      matchedAlertId: json['matchedAlertId'] == null
          ? null
          : _asInt(json['matchedAlertId'], 0),
      matchedAlertType: _asNullableString(json['matchedAlertType']),
      latencySeconds: json['latencySeconds'] == null
          ? null
          : _asInt(json['latencySeconds'], 0),
      l3Verdict: _asNullableString(json['l3Verdict']),
      reviewVerdict: _asNullableString(json['reviewVerdict']),
      note: _asNullableString(json['note']),
      voidReason: _asNullableString(json['voidReason']),
    );
  }
}

/// Participant row (`livestockId` + display code) from the report payload.
class ValidationParticipant {
  const ValidationParticipant({
    required this.livestockId,
    required this.livestockCode,
  });

  final int livestockId;
  final String livestockCode;

  String get displayCode =>
      livestockCode.isEmpty ? '#$livestockId' : livestockCode;

  factory ValidationParticipant.fromJson(Map<String, dynamic> json) {
    return ValidationParticipant(
      livestockId: _asInt(json['livestockId'], 0),
      livestockCode: _asString(json['livestockCode']),
    );
  }
}

/// A metric that missed its threshold, as computed by the backend.
class ValidationFailedMetric {
  const ValidationFailedMetric({
    required this.key,
    this.actual,
    this.threshold,
    this.direction,
  });

  final String key;
  final double? actual;
  final double? threshold;
  final String? direction;

  factory ValidationFailedMetric.fromJson(Map<String, dynamic> json) {
    return ValidationFailedMetric(
      key: _asString(json['key']),
      actual: _asNullableDouble(json['actual']),
      threshold: _asNullableDouble(json['threshold']),
      direction: _asNullableString(json['direction']),
    );
  }
}

/// Reporting window of a validation session.
class ValidationWindow {
  const ValidationWindow({
    this.startedAt,
    this.controlledEndedAt,
    this.naturalStartedAt,
    this.completedAt,
  });

  final DateTime? startedAt;
  final DateTime? controlledEndedAt;
  final DateTime? naturalStartedAt;
  final DateTime? completedAt;

  DateTime? get displayStart => startedAt;
  DateTime? get displayEnd => completedAt ?? naturalStartedAt;

  factory ValidationWindow.fromJson(Map<String, dynamic> json) {
    return ValidationWindow(
      startedAt: _asDateTime(json['startedAt']),
      controlledEndedAt: _asDateTime(json['controlledEndedAt']),
      naturalStartedAt: _asDateTime(json['naturalStartedAt']),
      completedAt: _asDateTime(json['completedAt']),
    );
  }
}

/// One natural-period alert attributed to the session, joined with its L2
/// review by the backend (`GET /sessions/{id}/alerts`).
class ValidationAlertCandidate {
  const ValidationAlertCandidate({
    required this.alertId,
    required this.type,
    this.severity,
    this.status,
    this.livestockId,
    this.livestockCode,
    this.occurredAt,
    this.resolvedAt,
    this.message,
    this.source,
    this.reviewVerdict,
    this.reviewNote,
    this.reviewedAt,
  });

  factory ValidationAlertCandidate.fromJson(Map<String, dynamic> json) {
    return ValidationAlertCandidate(
      alertId: _asInt(json['alertId'], 0),
      type: json['type'] as String? ?? '',
      severity: json['severity'] as String?,
      status: json['status'] as String?,
      livestockId: json['livestockId']?.toString(),
      livestockCode: json['livestockCode'] as String?,
      occurredAt: _asDateTime(json['createdAt']),
      resolvedAt: _asDateTime(json['resolvedAt']),
      message: json['message'] as String?,
      source: json['source'] as String?,
      reviewVerdict: json['reviewVerdict'] as String?,
      reviewNote: json['reviewNote'] as String?,
      reviewedAt: _asDateTime(json['reviewedAt']),
    );
  }

  final int alertId;
  final String type;
  final String? severity;
  final String? status;
  final String? livestockId;
  final String? livestockCode;
  final DateTime? occurredAt;
  final DateTime? resolvedAt;
  final String? message;
  final String? source;
  final String? reviewVerdict;
  final String? reviewNote;
  final DateTime? reviewedAt;

  ValidationAlertCandidate copyWithReview(String verdict) {
    return ValidationAlertCandidate(
      alertId: alertId,
      type: type,
      severity: severity,
      status: status,
      livestockId: livestockId,
      livestockCode: livestockCode,
      occurredAt: occurredAt,
      resolvedAt: resolvedAt,
      message: message,
      source: source,
      reviewVerdict: verdict,
      reviewNote: reviewNote,
      reviewedAt: reviewedAt,
    );
  }
}

/// Full `GET /sessions/{id}/report` payload.
///
/// The backend computes a snapshot on demand for RUNNING/NATURAL sessions, so
/// calling this before completion is safe.
class ValidationReport {
  const ValidationReport({
    required this.metrics,
    required this.events,
    this.session,
    this.participants = const [],
    this.conclusion,
    this.forced = false,
    this.aborted = false,
    this.failed = const [],
    this.insufficientReasons = const [],
    this.datagenExcluded = 0,
    this.window,
    this.fromSnapshot = false,
  });

  final List<ValidationMetric> metrics;
  final List<ValidationEvent> events;
  final ValidationSession? session;
  final List<ValidationParticipant> participants;
  final String? conclusion;
  final bool forced;
  final bool aborted;
  final List<ValidationFailedMetric> failed;
  final List<String> insufficientReasons;
  final int datagenExcluded;
  final ValidationWindow? window;
  final bool fromSnapshot;

  ValidationMetric? metric(String key) {
    for (final metric in metrics) {
      if (metric.key == key) return metric;
    }
    return null;
  }

  int get unalertedCount =>
      events.where((event) => event.outcome == 'MISS').length;

  /// Display code for a livestock id, or null when the report has no
  /// participant list (older snapshots).
  String? participantCode(int? livestockId) {
    if (livestockId == null) return null;
    for (final participant in participants) {
      if (participant.livestockId == livestockId) {
        return participant.displayCode;
      }
    }
    return null;
  }

  /// Review verdict already recorded for a matched alert, if any. Used to
  /// pre-fill the L2 review list because the backend exposes no
  /// review-queue endpoint.
  String? reviewVerdictForAlert(int alertId) {
    for (final event in events) {
      if (event.matchedAlertId == alertId && event.reviewVerdict != null) {
        return event.reviewVerdict;
      }
    }
    return null;
  }

  factory ValidationReport.fromJson(Map<String, dynamic> json) {
    final rawMetrics = json['metrics'];
    final rawEvents = json['events'];
    final rawParticipants = json['participants'];
    final rawFailed = json['failed'];
    final rawReasons = json['insufficientReasons'];
    final rawWindow = json['window'];
    final rawSession = json['session'];
    return ValidationReport(
      metrics: rawMetrics is List
          ? rawMetrics
                .whereType<Map<String, dynamic>>()
                .map(ValidationMetric.fromJson)
                .toList(growable: false)
          : const <ValidationMetric>[],
      events: rawEvents is List
          ? rawEvents
                .whereType<Map<String, dynamic>>()
                .map(ValidationEvent.fromJson)
                .toList(growable: false)
          : const <ValidationEvent>[],
      session: rawSession is Map<String, dynamic>
          ? ValidationSession.fromJson(rawSession)
          : null,
      participants: rawParticipants is List
          ? rawParticipants
                .whereType<Map<String, dynamic>>()
                .map(ValidationParticipant.fromJson)
                .toList(growable: false)
          : const <ValidationParticipant>[],
      conclusion: _asNullableString(json['conclusion']),
      forced: _asBool(json['forced']),
      aborted: _asBool(json['aborted']),
      failed: rawFailed is List
          ? rawFailed
                .whereType<Map<String, dynamic>>()
                .map(ValidationFailedMetric.fromJson)
                .toList(growable: false)
          : const <ValidationFailedMetric>[],
      insufficientReasons: rawReasons is List
          ? rawReasons.map((e) => e.toString()).toList(growable: false)
          : const <String>[],
      datagenExcluded: _asInt(json['datagenExcluded'], 0),
      window: rawWindow is Map<String, dynamic>
          ? ValidationWindow.fromJson(rawWindow)
          : null,
      fromSnapshot: _asBool(json['fromSnapshot']),
    );
  }
}

/// One metric row of `GET /sessions/compare`.
class ValidationMetricComparison {
  const ValidationMetricComparison({
    required this.key,
    this.a,
    this.b,
    this.delta,
  });

  final String key;
  final double? a;
  final double? b;
  final double? delta;

  factory ValidationMetricComparison.fromJson(Map<String, dynamic> json) {
    return ValidationMetricComparison(
      key: _asString(json['key']),
      a: _asNullableDouble(json['a']),
      b: _asNullableDouble(json['b']),
      delta: _asNullableDouble(json['delta']),
    );
  }
}

/// Result of `GET /sessions/compare?a={id}&b={id}`.
class ValidationCompareResult {
  const ValidationCompareResult({
    required this.sessionIdA,
    required this.sessionIdB,
    this.conclusionA,
    this.conclusionB,
    this.conclusionChanged = false,
    this.metrics = const [],
    this.crossSite = false,
    this.containsForced = false,
  });

  final int sessionIdA;
  final int sessionIdB;
  final String? conclusionA;
  final String? conclusionB;
  final bool conclusionChanged;
  final List<ValidationMetricComparison> metrics;
  final bool crossSite;
  final bool containsForced;

  ValidationMetricComparison? metric(String key) {
    for (final metric in metrics) {
      if (metric.key == key) return metric;
    }
    return null;
  }

  factory ValidationCompareResult.fromJson(Map<String, dynamic> json) {
    final rawMetrics = json['metrics'];
    final rawFlags = json['flags'];
    bool flag(String name) {
      if (rawFlags is Map<String, dynamic>) {
        return _asBool(rawFlags[name]);
      }
      return false;
    }

    return ValidationCompareResult(
      sessionIdA: _asInt(json['sessionIdA'], 0),
      sessionIdB: _asInt(json['sessionIdB'], 0),
      conclusionA: _asNullableString(json['conclusionA']),
      conclusionB: _asNullableString(json['conclusionB']),
      conclusionChanged: _asBool(json['conclusionChanged']),
      metrics: rawMetrics is List
          ? rawMetrics
                .whereType<Map<String, dynamic>>()
                .map(ValidationMetricComparison.fromJson)
                .toList(growable: false)
          : const <ValidationMetricComparison>[],
      crossSite: flag('crossSite'),
      containsForced: flag('containsForced'),
    );
  }
}

/// Minimal livestock row for the participant multi-select.
class LivestockOption {
  const LivestockOption({
    required this.id,
    required this.code,
    this.breed,
    this.gender,
  });

  final int id;
  final String code;
  final String? breed;
  final String? gender;

  factory LivestockOption.fromJson(Map<String, dynamic> json) =>
      LivestockOption(
        id: _asInt(json['id'], 0),
        code: _asString(json['livestockCode'] ?? json['code']),
        breed: _asNullableString(json['breed']),
        gender: _asNullableString(json['gender']),
      );
}

String _asString(Object? value) => value?.toString() ?? '';

String? _asNullableString(Object? value) {
  if (value == null) return null;
  final text = value.toString();
  return text.isEmpty ? null : text;
}

int _asInt(Object? value, int fallback) {
  if (value is int) return value;
  if (value is num) return value.toInt();
  return int.tryParse(value?.toString() ?? '') ?? fallback;
}

double? _asNullableDouble(Object? value) {
  if (value == null) return null;
  if (value is num) return value.toDouble();
  return double.tryParse(value.toString());
}

double _asDouble(Object? value, double fallback) =>
    _asNullableDouble(value) ?? fallback;

bool _asBool(Object? value) => value == true || value?.toString() == 'true';

DateTime? _asDateTime(Object? value) {
  if (value == null) return null;
  return DateTime.tryParse(value.toString());
}
