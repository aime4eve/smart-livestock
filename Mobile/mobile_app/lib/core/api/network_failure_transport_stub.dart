// lib/core/api/network_failure_transport_stub.dart
//
// Browser (Flutter Web) classification. The browser never discloses why a
// fetch failed — offline, refused and bad certificates all look identical
// to JS — so any http.ClientException is reported as "network unavailable";
// only the client-side timeout is distinguishable.

import 'dart:async';

import 'package:http/http.dart' show ClientException;

import 'network_failure.dart';

NetworkFailureKind? classifyTransport(Object? error) {
  if (error is TimeoutException) return NetworkFailureKind.timeout;
  if (error is ClientException) return NetworkFailureKind.offline;
  return null;
}
