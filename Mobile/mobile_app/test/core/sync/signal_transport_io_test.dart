import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_transport.dart';
import 'package:hkt_livestock_agentic/core/sync/signal_transport_io.dart';
import 'package:http/http.dart' as http;

/// Records requests and close() calls — MockClient cannot be subclassed (its
/// constructors are private) and does not track close(), which the transport
/// contract requires us to verify.
class _RecordingClient extends http.BaseClient {
  _RecordingClient(this._handler);

  final Future<http.StreamedResponse> Function(http.BaseRequest request)
      _handler;
  bool closed = false;

  @override
  Future<http.StreamedResponse> send(http.BaseRequest request) =>
      _handler(request);

  @override
  void close() => closed = true;
}

/// One connection attempt seen by the fake server.
class _Attempt {
  _Attempt(this.request);

  final http.BaseRequest request;
  final StreamController<List<int>> controller = StreamController<List<int>>();
  bool _ended = false;

  http.Request get asRequest => request as http.Request;

  void addFrame(String frame) => controller.add(utf8.encode(frame));

  void addError(Object error) => controller.addError(error);

  Future<void> end() async {
    if (_ended) return;
    _ended = true;
    await controller.close();
  }
}

/// Shared plumbing: fake one-time tickets, recording clients with one
/// StreamController per attempt, and short injected timeouts so the whole
/// file runs on the real event loop in well under a second.
class _Fixture {
  _Fixture({int Function(int attempt)? statusFor, this.throwOnTicket = false})
      : _statusFor = statusFor;

  static const connectTimeout = Duration(milliseconds: 40);
  static const idleTimeout = Duration(milliseconds: 120);
  static const retryDelays = [
    Duration(milliseconds: 15),
    Duration(milliseconds: 15),
    Duration(milliseconds: 15),
  ];

  final int Function(int attempt)? _statusFor;
  final bool throwOnTicket;

  final attempts = <_Attempt>[];
  final clients = <_RecordingClient>[];
  final messages = <SignalSseMessage>[];
  int tickets = 0;

  late final PlatformSignalTransport transport = PlatformSignalTransport(
    connectTimeout: _Fixture.connectTimeout,
    idleTimeout: _Fixture.idleTimeout,
    retryDelays: _Fixture.retryDelays,
    requestTicket: _ticket,
    clientFactory: _newClient,
  );

  Future<SignalStreamTicket> _ticket(String farmId) async {
    tickets++;
    if (throwOnTicket) throw StateError('ticket endpoint down');
    return SignalStreamTicket(
      ticket: 'ticket-$tickets',
      cookie: 'sl_signal_stream_ticket-$tickets=token-$tickets',
    );
  }

  http.Client _newClient() {
    final client = _RecordingClient(_handle);
    clients.add(client);
    return client;
  }

  Future<http.StreamedResponse> _handle(http.BaseRequest request) async {
    final attempt = _Attempt(request);
    attempts.add(attempt);
    return http.StreamedResponse(
      attempt.controller.stream,
      _statusFor?.call(attempts.length - 1) ?? 200,
      headers: const {'content-type': 'text/event-stream'},
    );
  }

  /// Polls the real event loop until [condition] holds.
  Future<void> pumpUntil(
    bool Function() condition, {
    Duration limit = const Duration(seconds: 3),
  }) async {
    final deadline = DateTime.now().add(limit);
    while (!condition() && DateTime.now().isBefore(deadline)) {
      await Future<void>.delayed(const Duration(milliseconds: 5));
    }
    expect(condition(), isTrue, reason: 'condition not reached within $limit');
  }

  /// Closes everything and waits past a full retry delay + watchdog, so a
  /// timer the transport forgot to cancel would have fired by now.
  Future<void> dispose() async {
    transport.close();
    for (final attempt in attempts) {
      await attempt.end();
    }
    await Future<void>.delayed(const Duration(milliseconds: 100));
  }
}

void main() {
  group('PlatformSignalTransport (io)', () {
    test('stream request carries Accept, Cookie pair, query, no Authorization',
        () async {
      final fixture = _Fixture();
      fixture.transport.start(
        farmId: '7',
        cursor: '9:8:7',
        onMessage: fixture.messages.add,
      );
      await fixture.pumpUntil(() => fixture.attempts.isNotEmpty);
      await Future<void>.delayed(const Duration(milliseconds: 10));

      expect(fixture.tickets, 1);
      final request = fixture.attempts.single.asRequest;
      expect(
        request.url.toString(),
        '${ApiClient.instance.baseUrl}'
        '/farms/7/signals/stream?ticket=ticket-1&cursor=9%3A8%3A7',
      );
      expect(request.headers['Accept'], 'text/event-stream');
      expect(request.headers['Cookie'], 'sl_signal_stream_ticket-1=token-1');
      expect(
        request.headers.keys
            .where((name) => name.toLowerCase() == 'authorization'),
        isEmpty,
      );
      expect(fixture.transport.isActive, isTrue);

      await fixture.dispose();
      expect(fixture.messages, isEmpty);
    });

    test('frame mapping: connected, changed with decoded JSON, '
        'reconnect + expected close emits nothing further', () async {
      final fixture = _Fixture();
      fixture.transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: fixture.messages.add,
      );
      await fixture.pumpUntil(() => fixture.attempts.isNotEmpty);

      fixture.attempts[0].addFrame(':connected\n\n');
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.connected),
      );

      fixture.attempts[0].addFrame(
        'id:5:6:7\nevent:signal-changed\n'
        'data:{"farmId":"7","livestockIds":[6,1],"fenceIds":[],'
        '"statusRevision":5,"positionRevision":6,"fenceGeometryRevision":7}\n\n',
      );
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.changed),
      );

      fixture.attempts[0].addFrame(
        'event:signal-reconnect\ndata:{"reason":"session-refresh"}\n\n',
      );
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.reconnect),
      );
      // The server closes the stream right after signal-reconnect.
      await fixture.attempts[0].end();
      await Future<void>.delayed(const Duration(milliseconds: 30));

      expect(
        [for (final m in fixture.messages) m.control],
        [
          SignalSseControl.connected,
          SignalSseControl.changed,
          SignalSseControl.reconnect,
        ],
      );
      final changed = fixture.messages[1].data!;
      expect(changed['farmId'], '7');
      expect(changed['statusRevision'], 5);
      expect(changed['livestockIds'], [6, 1]);
      final reconnect = fixture.messages[2].data!;
      expect(reconnect['reason'], 'session-refresh');
      // The server-intended close ends the session by itself (no message,
      // isActive false); the controller normally closes before onDone lands.
      expect(fixture.transport.isActive, isFalse);

      await fixture.dispose();
      expect(fixture.messages, hasLength(3));
    });

    test('connect watchdog: no connected frame → retries with fresh tickets '
        '→ failed, aborted clients closed', () async {
      // Handlers answer 200 but never send a byte (buffering proxy shape).
      final fixture = _Fixture();
      fixture.transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: fixture.messages.add,
      );
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.failed),
      );
      await Future<void>.delayed(const Duration(milliseconds: 20));

      // Initial attempt + three retries, each with a fresh ticket.
      expect(fixture.tickets, 4);
      expect(fixture.attempts, hasLength(4));
      expect(
        [
          for (final attempt in fixture.attempts)
            attempt.asRequest.url.queryParameters['ticket'],
        ],
        ['ticket-1', 'ticket-2', 'ticket-3', 'ticket-4'],
      );
      expect(
        [for (final m in fixture.messages) m.control],
        [SignalSseControl.failed],
      );
      expect(fixture.clients.every((client) => client.closed), isTrue);
      expect(fixture.transport.isActive, isFalse);

      await fixture.dispose();
      expect(fixture.messages, hasLength(1));
    });

    test('a slow ticket alone does not trigger the connect watchdog', () async {
      // The watchdog only covers send() and the wait for `:connected`; the
      // ticket phase is bounded by ApiClient's own timeout, so parking the
      // ticket longer than connectTimeout must not drop or retry anything.
      final ticketCompleter = Completer<SignalStreamTicket>();
      final attempts = <_Attempt>[];
      final clients = <_RecordingClient>[];
      final messages = <SignalSseMessage>[];
      final transport = PlatformSignalTransport(
        connectTimeout: _Fixture.connectTimeout,
        idleTimeout: _Fixture.idleTimeout,
        retryDelays: _Fixture.retryDelays,
        requestTicket: (_) => ticketCompleter.future,
        clientFactory: () {
          final client = _RecordingClient((request) async {
            final attempt = _Attempt(request);
            attempts.add(attempt);
            return http.StreamedResponse(
              attempt.controller.stream,
              200,
              headers: const {'content-type': 'text/event-stream'},
            );
          });
          clients.add(client);
          return client;
        },
      );
      transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: messages.add,
      );

      // Park the ticket well past the connect window.
      await Future<void>.delayed(const Duration(milliseconds: 90));
      expect(messages, isEmpty);
      expect(attempts, isEmpty, reason: 'no stream attempt before the ticket');

      ticketCompleter.complete(
        const SignalStreamTicket(ticket: 'slow-1', cookie: 'a=b'),
      );
      await Future<void>.delayed(const Duration(milliseconds: 15));
      expect(attempts, hasLength(1), reason: 'stream starts after the ticket');
      attempts[0].addFrame(':connected\n\n');
      await Future<void>.delayed(const Duration(milliseconds: 15));

      expect(
        [for (final m in messages) m.control],
        [SignalSseControl.connected],
      );
      expect(transport.isActive, isTrue);
      expect(clients, hasLength(1));

      transport.close();
      await attempts[0].end();
      await Future<void>.delayed(const Duration(milliseconds: 120));
      expect(messages, hasLength(1));
    });

    test('unexpected drop → three retries → failed', () async {
      final fixture = _Fixture();
      fixture.transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: fixture.messages.add,
      );
      // Every attempt: connect, then a bare EOF (no signal-reconnect).
      for (var i = 0; i < 4; i++) {
        await fixture.pumpUntil(() => fixture.attempts.length > i);
        fixture.attempts[i].addFrame(':connected\n\n');
        await fixture.pumpUntil(
          () =>
              fixture.messages.where((m) => m.control == SignalSseControl.connected).length >
                  i,
        );
        await fixture.attempts[i].end();
      }
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.failed),
      );

      expect(fixture.tickets, 4);
      expect(
        [
          for (final m in fixture.messages) m.control,
        ],
        [
          SignalSseControl.connected,
          SignalSseControl.connected,
          SignalSseControl.connected,
          SignalSseControl.connected,
          SignalSseControl.failed,
        ],
      );
      expect(fixture.clients.every((client) => client.closed), isTrue);
      expect(fixture.transport.isActive, isFalse);

      await fixture.dispose();
      expect(fixture.messages, hasLength(5));
    });

    test('stream error → retries → failed', () async {
      final fixture = _Fixture();
      fixture.transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: fixture.messages.add,
      );
      for (var i = 0; i < 4; i++) {
        await fixture.pumpUntil(() => fixture.attempts.length > i);
        fixture.attempts[i].addError(StateError('socket reset'));
      }
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.failed),
      );

      expect(fixture.tickets, 4);
      expect(
        [for (final m in fixture.messages) m.control],
        [SignalSseControl.failed],
      );
      expect(fixture.clients.every((client) => client.closed), isTrue);

      await fixture.dispose();
      expect(fixture.messages, hasLength(1));
    });

    test('close() during a pending ticket: timers cancelled, client closed, '
        'no callbacks afterwards, isActive false', () async {
      final ticketCompleter = Completer<SignalStreamTicket>();
      var tickets = 0;
      final clients = <_RecordingClient>[];
      final messages = <SignalSseMessage>[];
      final transport = PlatformSignalTransport(
        connectTimeout: _Fixture.connectTimeout,
        retryDelays: _Fixture.retryDelays,
        requestTicket: (_) => ticketCompleter.future,
        clientFactory: () {
          final client = _RecordingClient((request) async {
            throw StateError('no stream expected');
          });
          clients.add(client);
          return client;
        },
      );
      transport.start(farmId: '7', cursor: '0:0:0', onMessage: messages.add);
      await Future<void>.delayed(const Duration(milliseconds: 10));
      expect(transport.isActive, isTrue);
      expect(clients, hasLength(1));

      transport.close();
      expect(transport.isActive, isFalse);
      // The ticket answers AFTER close — its completion must be ignored.
      tickets++;
      ticketCompleter.complete(
        SignalStreamTicket(ticket: 'late-$tickets', cookie: 'a=b'),
      );
      await Future<void>.delayed(const Duration(milliseconds: 120));

      expect(messages, isEmpty);
      expect(clients.single.closed, isTrue);
    });

    test('close() during a live stream: no callbacks afterwards, isActive false',
        () async {
      final fixture = _Fixture();
      fixture.transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: fixture.messages.add,
      );
      await fixture.pumpUntil(() => fixture.attempts.isNotEmpty);
      fixture.attempts[0].addFrame(':connected\n\n');
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.connected),
      );

      fixture.transport.close();
      expect(fixture.transport.isActive, isFalse);
      expect(fixture.clients.single.closed, isTrue);
      // Frames arriving after close must not reach onMessage.
      fixture.attempts[0].addFrame(
        'event:signal-changed\ndata:{"late":true}\n\n',
      );
      await Future<void>.delayed(const Duration(milliseconds: 120));
      expect(
        [for (final m in fixture.messages) m.control],
        [SignalSseControl.connected],
      );

      await fixture.dispose();
      expect(fixture.messages, hasLength(1));
    });

    test('non-200 on the stream → failed at once, no retry', () async {
      final fixture = _Fixture(statusFor: (_) => 401);
      fixture.transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: fixture.messages.add,
      );
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.failed),
      );
      // Let the drain finish; no retry may follow.
      await Future<void>.delayed(const Duration(milliseconds: 60));

      expect(fixture.tickets, 1);
      expect(fixture.attempts, hasLength(1));
      expect(
        [for (final m in fixture.messages) m.control],
        [SignalSseControl.failed],
      );
      expect(fixture.clients.single.closed, isTrue);
      expect(fixture.transport.isActive, isFalse);

      await fixture.dispose();
      expect(fixture.messages, hasLength(1));
    });

    test('ticket request throws → failed at once, no retry', () async {
      final fixture = _Fixture(throwOnTicket: true);
      fixture.transport.start(
        farmId: '7',
        cursor: '0:0:0',
        onMessage: fixture.messages.add,
      );
      await fixture.pumpUntil(
        () => fixture.messages.any((m) => m.control == SignalSseControl.failed),
      );
      await Future<void>.delayed(const Duration(milliseconds: 60));

      expect(fixture.tickets, 1);
      expect(fixture.attempts, isEmpty);
      expect(
        [for (final m in fixture.messages) m.control],
        [SignalSseControl.failed],
      );
      expect(fixture.clients.single.closed, isTrue);
      expect(fixture.transport.isActive, isFalse);

      await fixture.dispose();
      expect(fixture.messages, hasLength(1));
    });
  });

  test('end-to-end: loopback server, real ApiClient ticket + cookie stream',
      () async {
    TestWidgetsFlutterBinding.ensureInitialized();
    // The binding installs an HttpOverrides stub (answers 400) at
    // initialization; drop it AFTER that so real loopback sockets work.
    // (In this SDK HttpOverrides.global is write-only; current is the getter.)
    final previousOverrides = HttpOverrides.current;
    HttpOverrides.global = null;
    addTearDown(() => HttpOverrides.global = previousOverrides);
    // JwtStorage reads the access token through the flutter_secure_storage
    // method channel; unit tests have no plugin, so mock a read.
    const secureChannel =
        MethodChannel('plugins.it_nomads.com/flutter_secure_storage');
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(secureChannel, (call) async {
      if (call.method == 'read') return 'e2e-access-token';
      return null;
    });
    addTearDown(() {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockMethodCallHandler(secureChannel, null);
    });

    final server = await HttpServer.bind(InternetAddress.loopbackIPv4, 0);
    addTearDown(server.close);

    final ticketAuthHeaders = <String?>[];
    final streamCookieHeaders = <String?>[];
    final streamAuthHeaders = <String?>[];
    server.listen((request) async {
      if (request.uri.path.endsWith('/signals/stream-ticket')) {
        ticketAuthHeaders.add(request.headers.value('authorization'));
        request.response.headers.set(
          'set-cookie',
          'sl_signal_stream_e2e=tok-1; Path=/; Max-Age=600; HttpOnly; SameSite=Lax',
        );
        request.response.headers
            .set('content-type', 'application/json; charset=utf-8');
        request.response.write(
          jsonEncode({'code': 'OK', 'data': {'ticket': 'e2e'}}),
        );
        await request.response.close();
        return;
      }
      if (request.uri.path.endsWith('/signals/stream')) {
        streamCookieHeaders.add(request.headers.value('cookie'));
        streamAuthHeaders.add(request.headers.value('authorization'));
        final response = request.response;
        response.headers.set('content-type', 'text/event-stream');
        response.bufferOutput = false;
        response.write(':connected\n\n');
        await response.flush();
        await Future<void>.delayed(const Duration(milliseconds: 20));
        response.write(
          'id:1:2:3\nevent:signal-changed\n'
          'data:{"farmId":"1","livestockIds":[6],"fenceIds":[],'
          '"statusRevision":1,"positionRevision":2,"fenceGeometryRevision":3}\n\n',
        );
        await response.flush();
        // Deliberately left open; the test closes the transport.
        return;
      }
      request.response.statusCode = 404;
      await request.response.close();
    });

    final previousBaseUrl = ApiClient.instance.baseUrl;
    addTearDown(() => ApiClient.instance.setBaseUrl(previousBaseUrl));
    ApiClient.instance.setBaseUrl('http://127.0.0.1:${server.port}/api/v1');

    final messages = <SignalSseMessage>[];
    final transport = PlatformSignalTransport();
    addTearDown(transport.close);
    transport.start(
      farmId: '1',
      cursor: '0:0:0',
      onMessage: messages.add,
    );

    final deadline = DateTime.now().add(const Duration(seconds: 5));
    while (messages.length < 2 && DateTime.now().isBefore(deadline)) {
      await Future<void>.delayed(const Duration(milliseconds: 10));
    }
    await Future<void>.delayed(const Duration(milliseconds: 30));

    expect(messages.length, 2, reason: 'messages: ${messages.map((m) => m.control)}');
    expect(messages[0].control, SignalSseControl.connected);
    expect(messages[1].control, SignalSseControl.changed);
    expect(messages[1].data?['statusRevision'], 1);
    expect(messages[1].data?['farmId'], '1');
    // The ticket went through the real ApiClient (Authorization attached);
    // the stream itself carries the echoed cookie and no Authorization.
    expect(ticketAuthHeaders.single, 'Bearer e2e-access-token');
    expect(streamCookieHeaders.single, 'sl_signal_stream_e2e=tok-1');
    expect(streamAuthHeaders.single, isNull);

    transport.close();
    expect(transport.isActive, isFalse);
    await Future<void>.delayed(const Duration(milliseconds: 30));
    expect(messages, hasLength(2));
  });
}
