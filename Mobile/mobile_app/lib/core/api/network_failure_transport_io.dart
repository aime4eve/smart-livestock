// lib/core/api/network_failure_transport_io.dart
//
// Native (dart:io) classification of transport-level request failures.
//
// Verified against Dart 3.11 / package:http 1.6 (probe, 2026-12-05):
//  - connection-phase SocketExceptions surface as a private package:http
//    type that *implements both* http.ClientException and dart:io
//    SocketException (osError is delegated), so `is SocketException`
//    catches them too;
//  - TLS failures surface as HandshakeException, a subtype of TlsException;
//  - client-side timeouts surface as TimeoutException (dart:async).

import 'dart:async';
import 'dart:io';

import 'network_failure.dart';

/// Errnos meaning "the peer actively refused the connection":
/// macOS/BSD ECONNREFUSED (61), Linux ECONNREFUSED (111) and
/// Windows WSAECONNREFUSED (10061). The three constants belong to distinct
/// OS families; the worst case of a collision is a refused vs offline
/// wording swap, both of which are readable.
const _connectionRefusedErrnos = {61, 111, 10061};

NetworkFailureKind? classifyTransport(Object? error) {
  if (error is TimeoutException) return NetworkFailureKind.timeout;
  // HandshakeException extends TlsException — one check covers both.
  if (error is TlsException) return NetworkFailureKind.tls;
  if (error is SocketException) {
    final errno = error.osError?.errorCode;
    if (errno != null && _connectionRefusedErrnos.contains(errno)) {
      return NetworkFailureKind.connectionRefused;
    }
    // No OS error (e.g. "Failed host lookup") or any other socket errno:
    // the machine cannot reach the server.
    return NetworkFailureKind.offline;
  }
  return null;
}
