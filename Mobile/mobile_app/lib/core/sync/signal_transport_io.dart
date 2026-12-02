import 'dart:async';
import 'dart:convert';

import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:http/http.dart' as http;

import 'signal_transport.dart';
import 'sse_parser.dart';

/// Native (dart:io) SSE transport for the signal stream.
///
/// Mirrors the browser EventSource flow of [signal_transport_web]: the
/// authorization token is exchanged for a one-time ticket before connecting,
/// and the stream itself is unauthenticated (the path is permitAll) but must
/// echo the HttpOnly cookie issued with that ticket — native platforms have
/// no cookie jar, so the transport carries the cookie pair explicitly.
class PlatformSignalTransport implements SignalRealtimeTransport {
  PlatformSignalTransport({
    http.Client Function()? clientFactory,
    Future<SignalStreamTicket> Function(String farmId)? requestTicket,
    this.connectTimeout = const Duration(seconds: 5),
    this.idleTimeout = const Duration(seconds: 45),
    this.retryDelays = const [
      Duration(seconds: 1),
      Duration(seconds: 2),
      Duration(seconds: 4),
    ],
  })  : _clientFactory = clientFactory ?? (() => http.Client()),
        _requestTicket = requestTicket ??
            ((farmId) => ApiClient.instance.requestSignalStreamTicket(farmId));

  /// Covers client.send() and the wait for the `:connected` comment. A
  /// reverse proxy that buffers the whole response produces no bytes at all;
  /// this timeout is what gives up on such a path and falls back to polling.
  final Duration connectTimeout;

  /// Re-armed on every parsed frame (heartbeats included) once connected;
  /// fires when a half-open socket goes silent after a network change.
  final Duration idleTimeout;

  /// Delays between reconnect attempts (each with a fresh ticket); the list
  /// length caps the retries at [retryDelays.length].
  final List<Duration> retryDelays;

  final http.Client Function() _clientFactory;
  final Future<SignalStreamTicket> Function(String farmId) _requestTicket;

  bool _closed = false;
  // True from start() until close() or the terminal `failed` — the controller
  // uses it to avoid duplicate starts and to decide whether close() is needed.
  bool _sessionActive = false;
  // Bumped for every new connection attempt and teardown. Async continuations
  // (ticket response, send()) capture the value they were started with and
  // ignore their completion when it no longer matches — the io equivalent of
  // the web transport's _closed flag, which cannot cover mid-flight awaits.
  int _generation = 0;
  int _retries = 0;

  String? _farmId;
  String _cursor = '';
  // Set by start() before any connection attempt; every emission path is
  // guarded by _closed/generation checks.
  late void Function(SignalSseMessage message) _onMessage;

  http.Client? _client;
  StreamSubscription<SseEvent>? _events;
  Timer? _connectTimer;
  Timer? _idleTimer;
  Timer? _retryTimer;
  bool _connected = false;
  bool _reconnectExpected = false;

  @override
  bool get supported => true;

  @override
  bool get isActive => _sessionActive && !_closed;

  @override
  void start({
    required String farmId,
    required String cursor,
    required void Function(SignalSseMessage message) onMessage,
  }) {
    close();
    _closed = false;
    _farmId = farmId;
    _cursor = cursor;
    _onMessage = onMessage;
    _retries = 0;
    _sessionActive = true;
    _connect();
  }

  @override
  void close() {
    _closed = true;
    _teardown();
    _retryTimer?.cancel();
    _retryTimer = null;
    _sessionActive = false;
  }

  Future<void> _connect() async {
    if (_closed) return;
    final generation = ++_generation;
    final client = _clientFactory();
    _client = client;
    _connected = false;
    _reconnectExpected = false;
    final SignalStreamTicket ticket;
    try {
      ticket = await _requestTicket(_farmId!);
    } catch (_) {
      if (generation != _generation || _closed) return;
      // A failing ticket request is an auth/config problem that does not
      // self-heal; give up at once, like the web transport does.
      _fail();
      return;
    }
    if (generation != _generation || _closed) {
      client.close();
      return;
    }
    // The connect watchdog starts here — it covers client.send() and the
    // wait for the `:connected` comment, not the ticket phase: the ticket
    // POST is already bounded by ApiClient's own timeout, and a slow ticket
    // on a weak link must not starve a network where the stream works.
    _connectTimer = Timer(connectTimeout, () {
      if (generation != _generation) return;
      _drop();
    });
    try {
      await _openStream(client, ticket, generation);
    } catch (_) {
      // Belt-and-braces: every anticipated failure is handled inside
      // _openStream; anything else still goes through the retry logic.
      if (generation != _generation || _closed) return;
      _drop();
    }
  }

  Future<void> _openStream(
    http.Client client,
    SignalStreamTicket ticket,
    int generation,
  ) async {
    final base = ApiClient.instance.baseUrl;
    // The stream path is permitAll: browsers cannot send an Authorization
    // header on EventSource either, so the cookie alone authenticates this
    // request and none must be attached here.
    final uri = Uri.parse('$base/farms/$_farmId/signals/stream').replace(
      queryParameters: {
        'ticket': ticket.ticket,
        'cursor': _cursor,
      },
    );
    final request = http.Request('GET', uri)
      ..headers['Accept'] = 'text/event-stream'
      ..headers['Cookie'] = ticket.cookie;
    final http.StreamedResponse response;
    try {
      response = await client.send(request);
    } catch (_) {
      if (generation != _generation || _closed) return;
      _drop();
      return;
    }
    if (generation != _generation || _closed) {
      client.close();
      return;
    }
    if (response.statusCode != 200) {
      // A non-200 (401 SIGNAL_STREAM_TICKET_INVALID, proxy error page) is not
      // transient; retries would only repeat it. The status is decided, so
      // the connect watchdog must stop now — the error-body drain below runs
      // on the same clock and must not race it into a retry. Drain the body
      // so the socket can be released, but never wait longer than the
      // connect window (a buffering proxy may keep the body hanging).
      _connectTimer?.cancel();
      _connectTimer = null;
      try {
        await response.stream.drain<void>().timeout(connectTimeout);
      } catch (_) {}
      if (generation != _generation || _closed) {
        client.close();
        return;
      }
      _fail();
      return;
    }
    final events = parseSseEvents(response.stream);
    _events = events.listen(
      (event) {
        if (generation != _generation || _closed) return;
        _handleEvent(event);
      },
      onError: (Object _) {
        if (generation != _generation || _closed) return;
        _drop();
      },
      onDone: () {
        if (generation != _generation || _closed) return;
        if (_reconnectExpected) {
          // signal-reconnect: the server closed on purpose and the controller
          // is already resyncing; this close must not trigger a retry. End
          // the session without a message — only a new start() resumes.
          _sessionActive = false;
          _teardown();
          return;
        }
        _drop();
      },
      cancelOnError: true,
    );
  }

  void _handleEvent(SseEvent event) {
    if (_connected) {
      // Every parsed frame (heartbeat comments included) proves the socket
      // is alive; re-arm the watchdog so silence is dropped within
      // [idleTimeout].
      _idleTimer?.cancel();
      _idleTimer = Timer(idleTimeout, _drop);
    }
    final comment = event.comment;
    if (comment == 'connected') {
      if (_connected) return;
      // The stream is live: stop the connect watchdog, start the idle one.
      _connected = true;
      _connectTimer?.cancel();
      _connectTimer = null;
      _idleTimer?.cancel();
      _idleTimer = Timer(idleTimeout, _drop);
      _onMessage(const SignalSseMessage(SignalSseControl.connected));
      return;
    }
    switch (event.event) {
      case 'signal-changed':
        _onMessage(
          SignalSseMessage(SignalSseControl.changed, data: _decode(event.data)),
        );
      case 'signal-reconnect':
        // The server closes the stream right after this frame; onDone is
        // expected and must not look like a drop.
        _reconnectExpected = true;
        _onMessage(
          SignalSseMessage(
            SignalSseControl.reconnect,
            data: _decode(event.data),
          ),
        );
      default:
        // Heartbeats, id/retry fields and unknown frames only refresh the
        // watchdog above.
        break;
    }
  }

  /// JSON payload of a changed/reconnect frame; a malformed hint must not
  /// break the stream loop, it only weakens the reconciliation signal.
  Map<String, dynamic>? _decode(String? data) {
    if (data == null || data.isEmpty) return null;
    try {
      final decoded = jsonDecode(data);
      return decoded is Map ? Map<String, dynamic>.from(decoded) : null;
    } catch (_) {
      return null;
    }
  }

  /// The current attempt died (stream error, unexpected end, watchdog):
  /// retry with a fresh ticket while attempts remain, otherwise stop.
  void _drop() {
    _teardown();
    if (_closed) return;
    if (_retries >= retryDelays.length) {
      _fail();
      return;
    }
    final delay = retryDelays[_retries];
    _retries++;
    _retryTimer = Timer(delay, () {
      _retryTimer = null;
      _connect();
    });
  }

  /// Terminal failure: emit `failed` with no timer left armed. The controller
  /// closes the transport and keeps polling; start() comes back only on the
  /// next farm change / resume / new subscription.
  void _fail() {
    _teardown();
    _sessionActive = false;
    _onMessage(const SignalSseMessage(SignalSseControl.failed));
  }

  /// Aborts the current connection and invalidates every continuation that
  /// was started for it. Does not touch the retry timer.
  void _teardown() {
    _generation++;
    _connectTimer?.cancel();
    _connectTimer = null;
    _idleTimer?.cancel();
    _idleTimer = null;
    _events?.cancel();
    _events = null;
    // The server caps streams per user per farm; every aborted attempt must
    // release its socket.
    _client?.close();
    _client = null;
    _connected = false;
    _reconnectExpected = false;
  }
}

SignalRealtimeTransport createSignalTransport() => PlatformSignalTransport();
