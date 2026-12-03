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
/// catch. Two fixes pinned here: the request path must be
/// `/api/v1/farms/<farm>/devices/<id>/health`, and the card must render
/// the payload directly — farmGet already unwraps the response envelope,
/// so the payload arrives as `{deviceId, score, grade, dimensions}` (real
/// device 5 response shape below); an extra ['data'] lookup would keep the
/// card hidden forever.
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
      // Real test-environment response shape (device 5): single-layer data
      // envelope, which ApiClient unwraps before the card sees it.
      return http.Response(
        jsonEncode({
          'code': 'OK',
          'message': 'success',
          'requestId': 'req-1',
          'data': {
            'deviceId': 5,
            'score': 38,
            'grade': 'CRITICAL',
            'dimensions': {
              'battery': 10,
              'reporting': 20,
              'tamper': 100,
              'signal': 80,
              'online': 10,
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
    // The fetched health data actually renders (the swallowed 404, then the
    // double-unwrap, used to hide the score card entirely).
    expect(find.text('38'), findsOneWidget);
    expect(find.text('CRITICAL'), findsOneWidget);
  });
}
