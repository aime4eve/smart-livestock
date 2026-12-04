import 'dart:async';
import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations_zh.dart';
import 'package:http/http.dart' as http;

/// Live-stack counterpart to error_message_test.dart: instead of hand-built
/// exceptions, these hit a real package:http/dart:io stack so the private
/// `_ClientSocketException` wrapper and a genuine HandshakeException are
/// what the classifier sees.
void main() {
  final zh = AppLocalizationsZh();

  test('live refused connection maps to the refused copy', () async {
    // Bind a port, release it, then hit it: nothing listens there any more.
    final socket = await ServerSocket.bind(InternetAddress.loopbackIPv4, 0);
    final port = socket.port;
    await socket.close();

    Object? caught;
    try {
      await http
          .get(Uri.parse('http://127.0.0.1:$port/x'))
          .timeout(const Duration(seconds: 5));
    } catch (e) {
      caught = e;
    }
    expect(caught, isNotNull);
    final msg = userFacingErrorMessage(caught, zh);
    expect(msg, zh.networkErrorRefused);
    expect(msg.contains('Connection refused'), isFalse);
  });

  test('live self-signed TLS endpoint maps to the tls copy', () async {
    // Paths are relative to the package root, which is flutter test's cwd.
    final context = SecurityContext()
      ..useCertificateChain('test/fixtures/tls/localhost_cert.pem')
      ..usePrivateKey('test/fixtures/tls/localhost_key.pem');
    // Keep the accepted sockets open so the client completes its handshake
    // and fails certificate verification (a destroy() mid-handshake would
    // surface as a plain closed connection instead).
    final server =
        await SecureServerSocket.bind(InternetAddress.loopbackIPv4, 0, context);
    server.listen((_) {}, onError: (_) {});
    try {
      Object? caught;
      try {
        await http
            .get(Uri.parse('https://127.0.0.1:${server.port}/x'))
            .timeout(const Duration(seconds: 5));
      } catch (e) {
        caught = e;
      }
      expect(caught, isNotNull);
      final msg = userFacingErrorMessage(caught, zh);
      expect(msg, zh.networkErrorTls);
      expect(msg.contains('CERTIFICATE'), isFalse);
    } finally {
      await server.close();
    }
  });
}
