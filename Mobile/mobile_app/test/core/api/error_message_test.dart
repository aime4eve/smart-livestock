import 'dart:async';
import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/api/network_failure.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations_en.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations_zh.dart';
import 'package:http/http.dart' show ClientException;

/// Mimics package:http's private `_ClientSocketException`: a
/// `ClientException` that *also implements* `SocketException` and
/// delegates `osError` (verified by probe on Dart 3.11 / http 1.6.0,
/// 2026-12-05 — the shape http uses to wrap connection-phase socket
/// errors on dart:io).
class _WrappedSocketError extends ClientException implements SocketException {
  _WrappedSocketError(this.cause, Uri uri) : super(cause.message, uri);

  final SocketException cause;

  @override
  InternetAddress? get address => cause.address;
  @override
  OSError? get osError => cause.osError;
  @override
  int? get port => cause.port;
}

void main() {
  final zh = AppLocalizationsZh();
  final en = AppLocalizationsEn();

  group('classifyTransportFailure — REQ-LVS-001.5 whitelist', () {
    test('TimeoutException is a timeout', () {
      expect(
        classifyTransportFailure(
            TimeoutException('Future not completed')),
        NetworkFailureKind.timeout,
      );
    });

    test('refused errno maps to connectionRefused (mac 61 / linux 111 / win 10061)',
        () {
      expect(
        classifyTransportFailure(const SocketException(
            'Connection refused',
            osError: OSError('Connection refused', 61))),
        NetworkFailureKind.connectionRefused,
      );
      expect(
        classifyTransportFailure(const SocketException(
            'Connection refused',
            osError: OSError('Connection refused', 111))),
        NetworkFailureKind.connectionRefused,
      );
      expect(
        classifyTransportFailure(const SocketException(
            'Connection refused',
            osError: OSError('Connection refused', 10061))),
        NetworkFailureKind.connectionRefused,
      );
    });

    test('socket errors without a refused errno map to offline', () {
      // DNS lookup failure carries no OS error on some platforms.
      expect(
        classifyTransportFailure(
            const SocketException('Failed host lookup')),
        NetworkFailureKind.offline,
      );
      // macOS ENETUNREACH (51) / Linux ENETUNREACH (101).
      expect(
        classifyTransportFailure(const SocketException('Network is unreachable',
            osError: OSError('Network is unreachable', 51))),
        NetworkFailureKind.offline,
      );
      expect(
        classifyTransportFailure(const SocketException('Network is unreachable',
            osError: OSError('Network is unreachable', 101))),
        NetworkFailureKind.offline,
      );
    });

    test('HandshakeException and TlsException are tls (incl. certificate failures)',
        () {
      expect(
        classifyTransportFailure(const HandshakeException(
            'Handshake error in client (OS Error: '
            'CERTIFICATE_VERIFY_FAILED: application verification failure)')),
        NetworkFailureKind.tls,
      );
      expect(
        classifyTransportFailure(
            const TlsException('certificate verify failed')),
        NetworkFailureKind.tls,
      );
    });

    test('package:http-wrapped socket errors are classified via SocketException',
        () {
      expect(
        classifyTransportFailure(_WrappedSocketError(
          const SocketException('Connection refused',
              osError: OSError('Connection refused', 61)),
          Uri.parse('http://127.0.0.1:9/x'),
        )),
        NetworkFailureKind.connectionRefused,
      );
      expect(
        classifyTransportFailure(_WrappedSocketError(
          const SocketException('Failed host lookup'),
          Uri.parse('http://offline.invalid/x'),
        )),
        NetworkFailureKind.offline,
      );
    });

    test('everything outside the whitelist falls through (null)', () {
      expect(
          classifyTransportFailure(ClientException(
              'Connection closed while receiving data')), // native, non-socket
          isNull);
      expect(classifyTransportFailure(StateError('Bad state')), isNull);
      expect(
          classifyTransportFailure(const ServerException(message: '服务器异常')),
          isNull);
      expect(classifyTransportFailure(null), isNull);
    });

    test('web-style ClientException is only handled by the stub, not the io build',
        () {
      // On the VM (this test runs on dart:io) a plain ClientException is NOT
      // a whitelisted transport failure — the stub (web build) maps it to
      // offline there. This pins the io behaviour so the two platform builds
      // stay deliberate.
      expect(
        classifyTransportFailure(
            ClientException('Failed fetch: network error')),
        isNull,
      );
    });
  });

  group('userFacingErrorMessage — zh copy (REQ-LVS-001.1)', () {
    test('timeout copy is readable and never embeds the exception', () {
      final msg = userFacingErrorMessage(
          TimeoutException('after 0:00:15.000000: Future not completed'),
          zh);
      expect(msg, zh.networkErrorTimeout);
      expect(msg, contains('连接服务器超时'));
      expect(msg, contains('VPN'));
      expect(msg.contains('TimeoutException'), isFalse);
    });

    test('offline copy for socket failures', () {
      final msg = userFacingErrorMessage(
          const SocketException('Failed host lookup'), zh);
      expect(msg, zh.networkErrorOffline);
      expect(msg, contains('网络连接不可用'));
      expect(msg.contains('SocketException'), isFalse);
    });

    test('refused copy for refused errno', () {
      final msg = userFacingErrorMessage(
        const SocketException('Connection refused',
            osError: OSError('Connection refused', 61)),
        zh,
      );
      expect(msg, zh.networkErrorRefused);
      expect(msg, contains('无法连接到服务器'));
      expect(msg.contains('Connection refused'), isFalse);
    });

    test('tls copy for certificate failures', () {
      final msg = userFacingErrorMessage(
          const HandshakeException(
              'Handshake error in client (OS Error: '
              'CERTIFICATE_VERIFY_FAILED: application verification failure)'),
          zh);
      expect(msg, zh.networkErrorTls);
      expect(msg, contains('安全连接校验失败'));
      expect(msg.contains('CERTIFICATE'), isFalse);
      expect(msg.contains('HandshakeException'), isFalse);
    });

    test('unknown exceptions fall back to the generic copy', () {
      final msg =
          userFacingErrorMessage(StateError('Bad state: No active farm'), zh);
      expect(msg, zh.networkErrorGeneric);
      expect(msg, contains('连接服务器失败'));
      expect(msg.contains('Bad state'), isFalse);
    });

    test('null error yields the generic copy', () {
      expect(userFacingErrorMessage(null, zh), zh.networkErrorGeneric);
    });
  });

  group('userFacingErrorMessage — en copy', () {
    test('timeout', () {
      final msg = userFacingErrorMessage(
          TimeoutException('Future not completed'), en);
      expect(msg, en.networkErrorTimeout);
      expect(msg, contains('timed out'));
      expect(msg.contains('TimeoutException'), isFalse);
    });

    test('refused', () {
      final msg = userFacingErrorMessage(
        const SocketException('Connection refused',
            osError: OSError('Connection refused', 10061)),
        en,
      );
      expect(msg, en.networkErrorRefused);
      expect(msg, contains('Could not reach the server'));
      expect(msg.contains('Connection refused'), isFalse);
    });

    test('tls', () {
      final msg = userFacingErrorMessage(
          const TlsException('CERTIFICATE_VERIFY_FAILED'), en);
      expect(msg, en.networkErrorTls);
      expect(msg, contains('Secure connection check failed'));
      expect(msg.contains('CERTIFICATE'), isFalse);
    });

    test('generic fallback', () {
      final msg = userFacingErrorMessage(const FormatException('bad'), en);
      expect(msg, en.networkErrorGeneric);
      expect(msg, contains('Could not connect to the server'));
      expect(msg.contains('FormatException'), isFalse);
    });
  });

  group('userFacingErrorMessage — server business copy untouched (REQ-LVS-001.2)',
      () {
    test('ApiException messages pass through verbatim', () {
      const cases = <ApiException>[
        AuthException(message: '认证失败', statusCode: 401),
        ForbiddenException(message: '无权限访问', statusCode: 403),
        NotFoundException(message: '资源不存在', statusCode: 404),
        ConflictException(message: '数据冲突', statusCode: 409),
        ValidationException(message: '数据校验失败', statusCode: 422),
        ServerException(message: '服务器异常', statusCode: 500),
      ];
      for (final e in cases) {
        expect(userFacingErrorMessage(e, zh), e.message);
        expect(userFacingErrorMessage(e, en), e.message);
      }
    });

    test('backend-enriched message with server wording is not rewritten', () {
      const e = ValidationException(
          message: 'The field phone must be a valid phone number',
          statusCode: 400,
          code: 'VALIDATION_FAILED');
      expect(userFacingErrorMessage(e, zh),
          'The field phone must be a valid phone number');
    });

    test('a thrown bare String (validation copy) passes through', () {
      // tenant_detail/worker_detail throw bare Strings for the
      // "标识符至少一项" check.
      expect(userFacingErrorMessage('用户账号/手机号/邮箱至少填写一项', zh),
          '用户账号/手机号/邮箱至少填写一项');
    });

    test('a plain Exception carrying readable business copy passes through', () {
      // Project convention: local validation throws Exception('文案').
      final e = Exception('用户账号/手机号/邮箱至少填写一项');
      expect(userFacingErrorMessage(e, zh), '用户账号/手机号/邮箱至少填写一项');
    });

    test('an empty plain Exception falls back to the operation copy', () {
      expect(userFacingErrorMessage(Exception(''), zh),
          zh.commonOperationFailed);
    });

    test('a FormatException still falls back to the generic copy', () {
      // FormatException is a technical error, not business copy.
      expect(userFacingErrorMessage(const FormatException('bad'), zh),
          zh.networkErrorGeneric);
    });

    test('an ApiException without a message body falls back to the generic copy',
        () {
      // Envelopes without text must not render as an empty snackbar —
      // the old "加载失败: " prefix at least showed something.
      const e = ServerException(message: '', statusCode: 500);
      expect(userFacingErrorMessage(e, zh), zh.commonOperationFailed);
    });
  });

  group('logging keeps the raw exception out of the UI (REQ-LVS-001.5)', () {
    test('logTransportFailure runs without throwing for any input', () {
      logTransportFailure(
          TimeoutException('after 0:00:15.000000: Future not completed'),
          NetworkFailureKind.timeout);
      logTransportFailure(
          const SocketException('Failed host lookup'),
          NetworkFailureKind.offline);
      logTransportFailure(StateError('Bad state'), null);
      logTransportFailure(null, null);
    });
  });
}
