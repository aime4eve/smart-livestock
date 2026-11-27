import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/data/fence_validation_api_repository.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

Map<String, dynamic> _sessionJson() => {
  'id': 12,
  'farmId': 7,
  'siteFenceId': 3,
  'siteFenceName': '东区 3 号栏',
  'siteSource': 'EXISTING',
  'status': 'READY',
  'params': {
    'alertTimeoutSeconds': 90,
    'minDetectRate': 95.0,
    'maxFalseAlarmRate': 5.0,
    'maxFalseAlarmsPerDay': 2.0,
    'minControlledEvents': 10,
    'observationHours': 72,
    'maxLatencySeconds': 90,
  },
  'participantLivestockIds': [11, 12],
  'readiness': {
    'passed': false,
    'blocked': false,
    'forced': true,
    'blocking': <String>[],
    'items': [
      {
        'key': 'GEOMETRY',
        'name': '围栏几何',
        'passed': true,
        'blocking': true,
        'value': 'vertices=6',
      },
      {
        'key': 'DEVICE_ONLINE',
        'name': '设备在线',
        'passed': false,
        'blocking': false,
        'value': 'online=2/3',
        'detail': '1 台设备离线',
      },
    ],
  },
  'controlledRounds': 7,
  'validControlledExits': 7,
  'conclusion': null,
};

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  test('ValidationParams parses defaults and overrides', () {
    const defaults = ValidationParams();
    expect(defaults.alertTimeoutSeconds, 90);
    expect(defaults.minControlledEvents, 10);
    expect(defaults.observationHours, 72);

    final parsed = ValidationParams.fromJson({
      'alertTimeoutSeconds': 120,
      'minDetectRate': 97.5,
      'minControlledEvents': 20,
    });
    expect(parsed.alertTimeoutSeconds, 120);
    expect(parsed.minDetectRate, 97.5);
    expect(parsed.minControlledEvents, 20);
    // Missing fields fall back to the pilot defaults.
    expect(parsed.observationHours, 72);
  });

  test('ValidationSession parses readiness, params and counters', () {
    final session = ValidationSession.fromJson(_sessionJson());
    expect(session.id, 12);
    expect(session.siteFenceName, '东区 3 号栏');
    expect(session.status, ValidationSessionStatus.ready);
    expect(session.participantLivestockIds, [11, 12]);
    expect(session.controlledRounds, 7);
    expect(session.params.minDetectRate, 95.0);
    expect(session.readiness, isNotNull);
    expect(session.readiness!.forced, isTrue);
    expect(session.readiness!.hardFailures, isEmpty);
    expect(session.readiness!.softFailures.single.key, 'DEVICE_ONLINE');
  });

  test(
    'active-session JSON uses sessionId and top-level minControlledEvents',
    () {
      final session = ValidationSession.fromJson({
        'sessionId': 55,
        'siteFenceId': 3,
        'siteFenceName': '东区 3 号栏',
        'status': 'RUNNING',
        'controlledRounds': 4,
        'minControlledEvents': 20,
        'gpsAccuracyLabel': '6.8m',
        'forced': false,
      });
      expect(session.id, 55);
      expect(session.status, ValidationSessionStatus.running);
      expect(session.controlledRounds, 4);
      expect(session.params.minControlledEvents, 20);
      expect(session.isActive, isTrue);
    },
  );

  test('ValidationSessionPage parses the paginated envelope', () {
    final page = ValidationSessionPage.fromJson({
      'items': [_sessionJson()],
      'page': 1,
      'pageSize': 20,
      'total': 1,
    });
    expect(page.items.single.id, 12);
    expect(page.page, 1);
    expect(page.total, 1);
  });

  test('ValidationReport exposes metrics and unalerted count', () {
    final report = ValidationReport.fromJson({
      'metrics': [
        {'key': 'detectRate', 'value': 92.5, 'unit': 'PERCENT'},
        {'key': 'p95Latency', 'value': 78.0, 'unit': 'SECONDS'},
      ],
      'events': [
        {'outcome': 'HIT'},
        {'outcome': 'MISS'},
        {'outcome': 'MISS'},
      ],
      'conclusion': 'INSUFFICIENT_SAMPLE',
    });
    expect(report.metric('detectRate')!.value, 92.5);
    expect(report.metric('p95Latency')!.value, 78.0);
    expect(report.metric('falseAlarmRate'), isNull);
    expect(report.unalertedCount, 2);
    expect(report.conclusion, 'INSUFFICIENT_SAMPLE');
  });

  test('GET /active maps an omitted data field to null', () async {
    ApiClient.instance.setActiveFarmId('7');
    await http.runWithClient(
      () async {
        const repository = FenceValidationApiRepository();
        expect(await repository.active(), isNull);
      },
      () => MockClient((request) async {
        expect(request.url.path, contains('farms/7/fence-validation/active'));
        return http.Response(
          jsonEncode({'code': 'OK'}),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }),
    );
  });

  test('GET /active parses the active session payload', () async {
    ApiClient.instance.setActiveFarmId('7');
    await http.runWithClient(
      () async {
        const repository = FenceValidationApiRepository();
        final session = await repository.active();
        expect(session, isNotNull);
        expect(session!.id, 55);
        expect(session.params.minControlledEvents, 20);
      },
      () => MockClient((request) async {
        return http.Response(
          jsonEncode({
            'code': 'OK',
            'data': {
              'sessionId': 55,
              'siteFenceName': '东区 3 号栏',
              'status': 'RUNNING',
              'controlledRounds': 4,
              'minControlledEvents': 20,
            },
          }),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }),
    );
  });
}
