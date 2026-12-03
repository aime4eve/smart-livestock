import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/widgets/device_health_card.dart';

/// Task C of the #60 front-end companion: the device health card fetched
/// `devices/<id>/health` WITHOUT a leading slash, so farmGet produced
/// `/farms/<farm>devices/...` — a permanent 404 silently swallowed by the
/// catch, and the health score never rendered. The request path must be
/// `/farms/<farm>/devices/<id>/health` and the payload must reach the UI.
void main() {
  setUp(() {
    // _headers() reads the token from secure storage; without the mock the
    // plugin channel never settles inside the fake-async zone.
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId('F1');
  });

  tearDown(() {
    ApiClient.instance.setActiveFarmId(null);
  });

  testWidgets('health card requests the correct path and renders the score',
      (tester) async {
    final requestPaths = <String>[];
    Future<http.Response> mockClient(http.Request req) async {
      requestPaths.add('${req.method} ${req.url.path}');
      // farmGet unwraps the envelope (returns body['data']) and the card
      // then reads health['data'] — so the mock nests accordingly.
      return http.Response(
        jsonEncode({
          'code': 'OK',
          'data': {
            'data': {
              'score': 88,
              'grade': 'HEALTHY',
              'dimensions': const {'battery': 90, 'signal': 80},
            },
          },
        }),
        200,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
    }

    await http.runWithClient(() async {
      await tester.pumpWidget(const MaterialApp(
        home: DeviceHealthDialog(
          device: DeviceItem(
            id: '153',
            name: 'TB-89',
            type: DeviceType.gps,
            status: DeviceStatus.online,
            boundLivestockCode: '',
            runtimeStatus: 'ONLINE',
          ),
        ),
      ));
      await tester.pump();
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 50));
    }, () => MockClient(mockClient));

    expect(
      requestPaths,
      contains('GET /api/v1/farms/F1/devices/153/health'),
    );
    // The fetched health data actually renders (the swallowed 404 used to
    // hide the score card entirely).
    expect(find.text('88'), findsOneWidget);
    expect(find.text('HEALTHY'), findsOneWidget);
  });
}
