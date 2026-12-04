// lib/core/api/network_failure.dart

import 'package:flutter/foundation.dart';

import 'network_failure_transport_stub.dart'
    if (dart.library.io) 'network_failure_transport_io.dart';

/// Whitelisted transport-level failure kinds (REQ-LVS-001.5, GitLab #63).
///
/// These are the "could not reach the server" cases the requirement
/// mandates readable copy for; anything outside this list falls back to a
/// generic message instead of showing raw exception text.
enum NetworkFailureKind {
  /// The request outlived the client timeout (dart `TimeoutException`).
  timeout,

  /// The machine cannot reach the network: offline, DNS lookup failure,
  /// network unreachable.
  offline,

  /// The TCP connection was actively refused (wrong port / service down).
  connectionRefused,

  /// The TLS handshake or certificate verification failed.
  tls,
}

/// Stable tag used in debug logs, independent of the UI wording.
extension NetworkFailureKindLabel on NetworkFailureKind {
  String get label => switch (this) {
        NetworkFailureKind.timeout => 'timeout',
        NetworkFailureKind.offline => 'offline',
        NetworkFailureKind.connectionRefused => 'connection-refused',
        NetworkFailureKind.tls => 'tls',
      };
}

/// Returns the whitelisted transport failure kind of [error], or null when
/// [error] is not a network-level failure — server business errors and
/// unexpected exceptions fall through to the caller's fallback.
NetworkFailureKind? classifyTransportFailure(Object? error) =>
    classifyTransport(error);

/// Logs the raw exception together with its classification. UI copy never
/// embeds this text; the debug log is the only place the original error
/// survives (REQ-LVS-001.5: 界面与日志分离).
void logTransportFailure(Object? error, NetworkFailureKind? kind) {
  debugPrint('[network-error] ${kind?.label ?? 'non-transport'}: $error');
}
