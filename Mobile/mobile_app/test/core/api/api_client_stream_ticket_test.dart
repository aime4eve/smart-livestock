import 'dart:convert';
import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';

/// Real-loopback tests for ApiClient.requestSignalStreamTicket: the method
/// goes through a dedicated http.Client with send() (the top-level http.post
/// discards response headers, Set-Cookie is the point here), so the tests
/// exercise the genuine dart:io header pipeline including the lowercase
/// 'set-cookie' key the IOClient reports.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  // JwtStorage reads the access token through the flutter_secure_storage
  // method channel; unit tests have no plugin, so mock a read.
  const secureChannel =
      MethodChannel('plugins.it_nomads.com/flutter_secure_storage');
  setUpAll(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(secureChannel, (call) async {
      if (call.method == 'read') return 'e2e-access-token';
      return null;
    });
    // The binding installs an HttpOverrides stub (answers 400) at
    // initialization; drop it so real loopback sockets work.
    final previousOverrides = HttpOverrides.current;
    HttpOverrides.global = null;
    addTearDown(() => HttpOverrides.global = previousOverrides);
  });

  late String previousBaseUrl;
  setUp(() {
    previousBaseUrl = ApiClient.instance.baseUrl;
  });
  tearDown(() {
    ApiClient.instance.setBaseUrl(previousBaseUrl);
  });

  /// Binds a loopback server that answers every request via [handle] and
  /// points ApiClient.instance at it. The server records the request's
  /// method, path and auth header into [seen].
  Future<HttpServer> startTicketServer(
    List<({String method, String path, String? auth, String? cookie})> seen,
    Future<void> Function(HttpRequest request) handle,
  ) async {
    final server = await HttpServer.bind(InternetAddress.loopbackIPv4, 0);
    addTearDown(server.close);
    server.listen((request) async {
      seen.add((
        method: request.method,
        path: request.uri.path,
        auth: request.headers.value('authorization'),
        cookie: request.headers.value('cookie'),
      ));
      try {
        await handle(request);
      } catch (_) {
        // A failing handler must not hang the client; fail loudly instead.
        request.response.statusCode = 500;
        await request.response.close();
      }
    });
    ApiClient.instance.setBaseUrl('http://127.0.0.1:${server.port}/api/v1');
    return server;
  }

  Future<void> respondJson(
    HttpRequest request,
    int status,
    Map<String, String> extraHeaders,
    Map<String, dynamic> body,
  ) async {
    request.response.statusCode = status;
    request.response.headers.set(
      'content-type',
      'application/json; charset=utf-8',
    );
    extraHeaders.forEach(request.response.headers.set);
    request.response.write(jsonEncode(body));
    await request.response.close();
  }

  test('returns the ticket and the leading name=value pair from Set-Cookie',
      () async {
    final seen =
        <({String method, String path, String? auth, String? cookie})>[];
    await startTicketServer(seen, (request) async {
      await respondJson(request, 200, {
        'set-cookie':
            'sl_signal_stream_abc123=tok-1; '
                'Path=/api/v1/farms/42/signals/stream; '
                'Max-Age=600; HttpOnly; SameSite=Lax',
      }, {
        'code': 'OK',
        'data': {'ticket': 'abc123'},
      });
    });

    final ticket = await ApiClient.instance.requestSignalStreamTicket('42');
    expect(ticket.ticket, 'abc123');
    expect(ticket.cookie, 'sl_signal_stream_abc123=tok-1');
    // The ticket request is the normal authorized POST.
    expect(seen.single.method, 'POST');
    expect(seen.single.path, '/api/v1/farms/42/signals/stream-ticket');
    expect(seen.single.auth, contains('Bearer '));
    expect(seen.single.cookie, isNull);
  });

  test('a missing Set-Cookie header fails the request', () async {
    final seen =
        <({String method, String path, String? auth, String? cookie})>[];
    await startTicketServer(seen, (request) async {
      await respondJson(request, 200, {}, {
        'code': 'OK',
        'data': {'ticket': 'abc123'},
      });
    });

    await expectLater(
      ApiClient.instance.requestSignalStreamTicket('42'),
      throwsA(isA<ServerException>()
          .having((e) => e.message, 'message', contains('Set-Cookie'))),
    );
    expect(seen, hasLength(1));
  });

  test('a rewritten Set-Cookie header still yields the right pair', () async {
    final seen =
        <({String method, String path, String? auth, String? cookie})>[];
    await startTicketServer(seen, (request) async {
      // Some reverse proxies glue their own attributes in front of the
      // original ones; only the leading name=value pair may survive.
      await respondJson(request, 200, {
        'set-cookie':
            'sl_signal_stream_rw=tok-2; Path=/; SameSite=Strict; Secure; '
                'Path=/api/v1/farms/42/signals/stream; '
                'Max-Age=600; HttpOnly; SameSite=Lax',
      }, {
        'code': 'OK',
        'data': {'ticket': 'rw'},
      });
    });

    final ticket = await ApiClient.instance.requestSignalStreamTicket('42');
    expect(ticket.ticket, 'rw');
    expect(ticket.cookie, 'sl_signal_stream_rw=tok-2');
  });

  test('an envelope without a ticket fails the request', () async {
    final seen =
        <({String method, String path, String? auth, String? cookie})>[];
    await startTicketServer(seen, (request) async {
      await respondJson(request, 200, {
        'set-cookie': 'sl_signal_stream_x=y; Path=/; HttpOnly',
      }, {
        'code': 'OK',
        'data': <String, dynamic>{},
      });
    });

    await expectLater(
      ApiClient.instance.requestSignalStreamTicket('42'),
      throwsA(isA<ServerException>()
          .having((e) => e.message, 'message', contains('ticket'))),
    );
  });

  test('a gzip ticket body is decoded (dart:io decompresses transparently)',
      () async {
    final seen =
        <({String method, String path, String? auth, String? cookie})>[];
    await startTicketServer(seen, (request) async {
      final gzipped = gzip.encode(
        utf8.encode(jsonEncode({
          'code': 'OK',
          'data': {'ticket': 'gz'},
        })),
      );
      request.response.statusCode = 200;
      request.response.headers.set('content-type', 'application/json');
      request.response.headers.set('content-encoding', 'gzip');
      request.response.headers.set(
        'set-cookie',
        'sl_signal_stream_gz=tok-4; Path=/; HttpOnly',
      );
      request.response.add(gzipped);
      await request.response.close();
    });

    final ticket = await ApiClient.instance.requestSignalStreamTicket('42');
    expect(ticket.ticket, 'gz');
    expect(ticket.cookie, 'sl_signal_stream_gz=tok-4');
  });

  test('401 triggers one token refresh and retries the ticket', () async {
    final seen =
        <({String method, String path, String? auth, String? cookie})>[];
    var ticketCalls = 0;
    await startTicketServer(seen, (request) async {
      if (request.uri.path.endsWith('/stream-ticket')) {
        ticketCalls++;
        if (ticketCalls == 1) {
          await respondJson(request, 401, {}, {
            'code': 'AUTH_INVALID_TOKEN',
            'message': 'expired',
          });
          return;
        }
        await respondJson(request, 200, {
          'set-cookie': 'sl_signal_stream_retry=tok-3; Path=/; HttpOnly',
        }, {
          'code': 'OK',
          'data': {'ticket': 'retry'},
        });
        return;
      }
      if (request.uri.path.endsWith('/auth/refresh')) {
        await respondJson(request, 200, {}, {
          'code': 'OK',
          'data': {
            'accessToken': 'refreshed-token',
            'user': {'userId': 'u1'},
          },
        });
        return;
      }
      request.response.statusCode = 404;
      await request.response.close();
    });

    final ticket = await ApiClient.instance.requestSignalStreamTicket('42');
    expect(ticket.ticket, 'retry');
    expect(ticket.cookie, 'sl_signal_stream_retry=tok-3');
    expect(ticketCalls, 2);
    // The retried ticket request carries the refreshed token.
    final auths =
        seen.where((r) => r.path.endsWith('/stream-ticket')).map((r) => r.auth);
    expect(auths, everyElement(contains('Bearer ')));
    expect(
      seen.lastWhere((r) => r.path.endsWith('/stream-ticket')).auth,
      'Bearer refreshed-token',
    );
  });
}
