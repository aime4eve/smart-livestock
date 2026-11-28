import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';

Map<String, dynamic> _reportJson() => {
  'session': {
    'id': 55,
    'siteFenceId': 3,
    'siteFenceName': '东区 3 号栏',
    'status': 'COMPLETED',
    'controlledRounds': 10,
    'validControlledExits': 10,
    'conclusion': 'FAIL',
    'minControlledEvents': 10,
    'startedAt': '2026-11-25T08:00:00Z',
    'completedAt': '2026-11-28T08:00:00Z',
  },
  'participants': [
    {'livestockId': 11, 'livestockCode': 'COW-011'},
    {'livestockId': 12, 'livestockCode': 'COW-012'},
  ],
  'forced': true,
  'aborted': false,
  'conclusion': 'FAIL',
  'metrics': [
    {
      'key': 'detectRate',
      'value': 92.0,
      'threshold': 95.0,
      'direction': 'GTE',
      'met': false,
      'insufficientSample': false,
      'unit': 'PERCENT',
    },
    {
      'key': 'missRate',
      'value': 8.0,
      'threshold': null,
      'direction': 'REFERENCE',
      'met': null,
      'insufficientSample': false,
      'unit': 'PERCENT',
    },
    {
      'key': 'falseAlarmRate',
      'value': 3.8,
      'threshold': 5.0,
      'direction': 'LTE',
      'met': true,
      'insufficientSample': false,
      'unit': 'PERCENT',
    },
    {
      'key': 'falseAlarmsPerDay',
      'value': 2.4,
      'threshold': 2.0,
      'direction': 'LTE',
      'met': false,
      'insufficientSample': false,
      'unit': 'COUNT_PER_DAY',
    },
    {
      'key': 'p95Latency',
      'value': 78.0,
      'threshold': 90.0,
      'direction': 'LTE',
      'met': true,
      'insufficientSample': false,
      'unit': 'SECONDS',
    },
    {
      'key': 'recoveryRate',
      'value': 88.0,
      'threshold': 90.0,
      'direction': 'GTE',
      'met': false,
      'insufficientSample': true,
      'unit': 'PERCENT',
    },
    {
      'key': 'typeAccuracy',
      'value': 100.0,
      'threshold': 95.0,
      'direction': 'GTE',
      'met': true,
      'insufficientSample': false,
      'unit': 'PERCENT',
    },
    {
      'key': 'duplicateRate',
      'value': 1.2,
      'threshold': 10.0,
      'direction': 'LTE',
      'met': true,
      'insufficientSample': false,
      'unit': 'PERCENT',
    },
  ],
  'failed': [
    {
      'key': 'detectRate',
      'actual': 92.0,
      'threshold': 95.0,
      'direction': 'GTE',
    },
    {
      'key': 'falseAlarmsPerDay',
      'actual': 2.4,
      'threshold': 2.0,
      'direction': 'LTE',
    },
  ],
  'insufficientReasons': ['effectiveExits', 'returns'],
  'datagenExcluded': 2,
  'window': {
    'startedAt': '2026-11-25T08:00:00Z',
    'controlledEndedAt': '2026-11-26T08:00:00Z',
    'naturalStartedAt': '2026-11-26T08:00:00Z',
    'completedAt': '2026-11-28T08:00:00Z',
  },
  'events': [
    {
      'id': 9001,
      'occurredAt': '2026-11-25T14:02:31Z',
      'round': 7,
      'livestockId': 11,
      'kind': 'EXIT',
      'outcome': 'HIT',
      'matchedAlertId': 501,
      'matchedAlertType': 'FENCE_BREACH',
      'latencySeconds': 34,
      'l3Verdict': 'ALGORITHM',
      'reviewVerdict': 'TRUE',
      'note': 'crossed the north edge',
    },
    {
      'id': 9002,
      'occurredAt': '2026-11-25T14:12:00Z',
      'round': 8,
      'livestockId': 12,
      'kind': 'EXIT',
      'outcome': 'MISS',
      'matchedAlertId': null,
      'matchedAlertType': null,
      'latencySeconds': null,
      'l3Verdict': null,
      'reviewVerdict': null,
      'note': null,
    },
  ],
  'fromSnapshot': true,
};

Map<String, dynamic> _compareJson() => {
  'sessionIdA': 54,
  'sessionIdB': 55,
  'conclusionA': 'FAIL',
  'conclusionB': 'FAIL',
  'conclusionChanged': false,
  'metrics': [
    for (final key in const [
      'detectRate',
      'missRate',
      'falseAlarmRate',
      'falseAlarmsPerDay',
      'p95Latency',
      'recoveryRate',
      'typeAccuracy',
      'duplicateRate',
    ])
      {'key': key, 'a': 89.0, 'b': 92.0, 'delta': 3.0},
  ],
  'flags': {'crossSite': false, 'containsForced': true},
};

void main() {
  test('report JSON parses the full FenceValidationReportDto shape', () {
    final report = ValidationReport.fromJson(_reportJson());

    expect(report.session?.id, 55);
    expect(report.session?.siteFenceName, '东区 3 号栏');
    expect(report.participants, hasLength(2));
    expect(report.participants.first.displayCode, 'COW-011');
    expect(report.conclusion, 'FAIL');
    expect(report.forced, isTrue);
    expect(report.aborted, isFalse);
    expect(report.metrics, hasLength(8));
    expect(report.metric('detectRate')?.value, 92.0);
    expect(report.metric('detectRate')?.direction, 'GTE');
    expect(report.metric('detectRate')?.met, isFalse);
    expect(report.metric('recoveryRate')?.insufficientSample, isTrue);
    expect(report.failed, hasLength(2));
    expect(report.failed.first.actual, 92.0);
    expect(report.insufficientReasons, ['effectiveExits', 'returns']);
    expect(report.datagenExcluded, 2);
    expect(report.window?.naturalStartedAt, isNotNull);
    expect(report.events, hasLength(2));
    expect(report.events.first.id, 9001);
    expect(report.events.first.round, 7);
    expect(report.events.first.kind, 'EXIT');
    expect(report.events.first.outcome, 'HIT');
    expect(report.events.first.matchedAlertId, 501);
    expect(report.events.first.matchedAlertType, 'FENCE_BREACH');
    expect(report.events.first.latencySeconds, 34);
    expect(report.events.first.l3Verdict, 'ALGORITHM');
    expect(report.events.first.reviewVerdict, 'TRUE');
    expect(report.events.first.hasL3Verdict, isTrue);
    expect(report.fromSnapshot, isTrue);
    expect(report.participantCode(11), 'COW-011');
    expect(report.reviewVerdictForAlert(501), 'TRUE');
    expect(report.unalertedCount, 1);
  });

  test('compare JSON parses metrics plus flags', () {
    final compare = ValidationCompareResult.fromJson(_compareJson());

    expect(compare.sessionIdA, 54);
    expect(compare.sessionIdB, 55);
    expect(compare.conclusionA, 'FAIL');
    expect(compare.conclusionB, 'FAIL');
    expect(compare.conclusionChanged, isFalse);
    expect(compare.metrics, hasLength(8));
    expect(compare.metric('detectRate')?.a, 89.0);
    expect(compare.metric('detectRate')?.b, 92.0);
    expect(compare.metric('detectRate')?.delta, 3.0);
    expect(compare.crossSite, isFalse);
    expect(compare.containsForced, isTrue);
  });
}
