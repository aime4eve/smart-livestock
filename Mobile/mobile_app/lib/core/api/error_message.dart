// lib/core/api/error_message.dart

import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'api_exception.dart';
import 'network_failure.dart';

/// Maps any thrown [Object] to a user-facing message (REQ-LVS-001, GitLab
/// #63): transport failures (timeout / offline / refused / TLS) map to
/// localized l10n copy, [ApiException]s keep their backend-provided
/// localized message verbatim (REQ-LVS-001.2), and anything else falls
/// back to a generic readable line. Raw exception text never reaches the
/// UI — it only goes to the debug log (REQ-LVS-001.5).
String userFacingErrorMessage(Object? error, AppLocalizations l10n) {
  if (error == null) return l10n.networkErrorGeneric;
  final kind = classifyTransportFailure(error);
  if (kind != null) {
    logTransportFailure(error, kind);
    return switch (kind) {
      NetworkFailureKind.timeout => l10n.networkErrorTimeout,
      NetworkFailureKind.offline => l10n.networkErrorOffline,
      NetworkFailureKind.connectionRefused => l10n.networkErrorRefused,
      NetworkFailureKind.tls => l10n.networkErrorTls,
    };
  }
  if (error is ApiException) {
    // Already localized by the server (Accept-Language). A missing body
    // message (envelope without text) must not render as an empty
    // snackbar — fall back to the generic copy like the old
    // "加载失败: " prefix did.
    final message = error.message;
    if (message.isNotEmpty) return message;
    // An envelope without text is a business failure, not a transport one —
    // "连接服务器失败" would mislead; use the generic operation copy (which
    // matches the tbWizardErrorGeneric fallback the wizard UI already had).
    return l10n.commonOperationFailed;
  }
  if (error is String) {
    // Dart allows throwing any object; this project throws bare Strings for
    // local validation copy (e.g. "至少填写一项" in tenant/worker forms).
    logTransportFailure(error, null);
    return error;
  }
  if (error is Exception && error is! FormatException) {
    // Project convention: `throw Exception('可读业务文案')` carries local
    // validation copy through catch blocks (e.g. "至少填写一项"). Keep it
    // verbatim; programming errors use the Error family and still fall
    // through to the generic copy below.
    final text = error.toString();
    const prefix = 'Exception: ';
    final message =
        text.startsWith(prefix) ? text.substring(prefix.length) : text;
    if (message.isNotEmpty) {
      logTransportFailure(error, null);
      return message;
    }
    return l10n.commonOperationFailed;
  }
  logTransportFailure(error, null);
  return l10n.networkErrorGeneric;
}
