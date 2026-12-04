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
    return l10n.networkErrorGeneric;
  }
  logTransportFailure(error, null);
  return l10n.networkErrorGeneric;
}
