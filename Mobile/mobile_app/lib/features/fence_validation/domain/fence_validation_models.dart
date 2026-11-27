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
    this.met,
    this.insufficientSample = false,
  });

  final String key;
  final double? value;
  final double? threshold;
  final String? unit;
  final bool? met;
  final bool insufficientSample;

  factory ValidationMetric.fromJson(Map<String, dynamic> json) =>
      ValidationMetric(
        key: _asString(json['key']),
        value: _asNullableDouble(json['value']),
        threshold: _asNullableDouble(json['threshold']),
        unit: _asNullableString(json['unit']),
        met: json['met'] is bool ? json['met'] as bool : null,
        insufficientSample: _asBool(json['insufficientSample']),
      );
}

class ValidationEvent {
  const ValidationEvent({this.outcome, this.kind});

  final String? outcome;
  final String? kind;

  factory ValidationEvent.fromJson(Map<String, dynamic> json) =>
      ValidationEvent(
        outcome: _asNullableString(json['outcome']),
        kind: _asNullableString(json['kind']),
      );
}

/// Live report used by the list page's in-progress card. The backend computes
/// a snapshot on demand for RUNNING/NATURAL sessions, so this is safe to call
/// before completion.
class ValidationReport {
  const ValidationReport({
    required this.metrics,
    required this.events,
    this.conclusion,
    this.forced = false,
    this.aborted = false,
  });

  final List<ValidationMetric> metrics;
  final List<ValidationEvent> events;
  final String? conclusion;
  final bool forced;
  final bool aborted;

  ValidationMetric? metric(String key) {
    for (final metric in metrics) {
      if (metric.key == key) return metric;
    }
    return null;
  }

  int get unalertedCount =>
      events.where((event) => event.outcome == 'MISS').length;

  factory ValidationReport.fromJson(Map<String, dynamic> json) {
    final rawMetrics = json['metrics'];
    final rawEvents = json['events'];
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
      conclusion: _asNullableString(json['conclusion']),
      forced: _asBool(json['forced']),
      aborted: _asBool(json['aborted']),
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
