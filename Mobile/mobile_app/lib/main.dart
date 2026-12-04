import 'package:flutter/foundation.dart';
import 'package:flutter/semantics.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/app/app_provider_retry.dart';
import 'package:hkt_livestock_agentic/app/demo_app.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/app/url_strategy.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/l10n/locale_controller.dart';
import 'package:hkt_livestock_agentic/core/api/jwt_decoder.dart';
import 'package:hkt_livestock_agentic/core/api/jwt_storage.dart';
import 'package:hkt_livestock_agentic/core/database/app_database.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/push/push_service.dart';
import 'package:hkt_livestock_agentic/core/timezone/time_zone_controller.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';

SemanticsHandle? _webSemanticsHandle;

void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  configureUrlStrategyIfWeb();
  if (kIsWeb) {
    _webSemanticsHandle ??= WidgetsBinding.instance.ensureSemantics();
  }

  const apiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: '',
  );
  if (apiBaseUrl.isNotEmpty) {
    ApiClient.instance.setBaseUrl(apiBaseUrl);
  }

  // Seed AppDatabase via path_provider (correct sandbox path on every
  // platform) before any provider touches AppDatabase.instance, whose sync
  // constructor cannot resolve an app-support dir on iOS.
  await AppDatabase.createAsync();

  // Restore session from stored JWT token (survives page refresh).
  final initialSession = await _restoreSession();
  debugPrint('boot: session restored (${initialSession.isLoggedIn})');
  // Restore persisted locale so the language choice survives a page refresh.
  final initialLocale = await LocaleController.restore();
  debugPrint('boot: locale restored ($initialLocale)');
  // Restore persisted time zone so map tile source choice survives restart.
  final initialTimeZoneId = await TimeZoneController.restore();
  debugPrint('boot: time zone restored ($initialTimeZoneId)');
  // Manual user choice outranks the farm chain (ruling 2026-10-12); null
  // keeps the farm chain in charge.
  setUserOverrideOffsetMinutes(timeZoneStandardOffset(initialTimeZoneId));

  // NIX-430: APNs push init (iOS only; no-op elsewhere). Best-effort —
  // a failed authorization/registration never blocks the boot.
  initPush();

  debugPrint('boot: runApp');
  runApp(
    ProviderScope(
      // Stop retrying 404s immediately (permanent answers, GitLab #60);
      // everything else keeps riverpod's default backoff.
      retry: appProviderRetry,
      overrides: [
        initialSessionProvider.overrideWithValue(initialSession),
        initialLocaleProvider.overrideWithValue(initialLocale),
        initialTimeZoneIdProvider.overrideWithValue(initialTimeZoneId),
      ],
      child: const DemoApp(),
    ),
  );
}

/// Read stored token + user info, decode JWT to check expiry,
/// and return an authenticated session if valid.
Future<AppSession> _restoreSession() async {
  final token = await JwtStorage.instance.getAccessToken();
  if (token == null) return AppSession.loggedOut;

  final payload = JwtDecoder.tryDecode(token);
  final tokenDead = payload == null || JwtDecoder.isExpired(payload);
  if (tokenDead) {
    // Super-admin context entry (design 2026-10-19 §4.2): when the context
    // token is gone but the root token is still alive, restore the root
    // (picker) session instead of a full logout — quick switch stays
    // passwordless within the token lifetime.
    final rootToken = await JwtStorage.instance.getRootToken();
    final rootInfo = await JwtStorage.instance.getRootUserInfo();
    final rootPayload =
        rootToken == null ? null : JwtDecoder.tryDecode(rootToken);
    if (rootToken != null &&
        rootInfo != null &&
        rootPayload != null &&
        !JwtDecoder.isExpired(rootPayload)) {
      await JwtStorage.instance.saveAccessToken(rootToken);
      await JwtStorage.instance.saveUserInfo(rootInfo);
      await JwtStorage.instance.clearRoot();
      await JwtStorage.instance.deleteActiveFarmId();
      return AppSession.authenticated(
        role: UserRole.fromString(rootPayload['role'] as String? ?? ''),
        accessToken: rootToken,
        userId: rootInfo['id'] as int?,
        userName: rootInfo['name'] as String?,
        phone: rootInfo['phone'] as String?,
        tenantId: rootInfo['tenantId'] as int?,
        username: rootInfo['username'] as String?,
        mustChangePassword: rootInfo['mustChangePassword'] == true,
      );
    }
    await JwtStorage.instance.clear();
    return AppSession.loggedOut;
  }

  final userInfo = await JwtStorage.instance.getUserInfo();
  if (userInfo == null) {
    await JwtStorage.instance.clear();
    return AppSession.loggedOut;
  }

  // Restore active farmId so farm-scoped APIs work after page refresh.
  final activeFarmId = await JwtStorage.instance.getActiveFarmId();
  if (activeFarmId != null) {
    ApiClient.instance.setActiveFarmId(activeFarmId);
  }

  return AppSession.authenticated(
    role: UserRole.fromString(payload['role'] as String? ?? ''),
    accessToken: token,
    userId: userInfo['id'] as int?,
    userName: userInfo['name'] as String?,
    phone: userInfo['phone'] as String?,
    tenantId: userInfo['tenantId'] as int?,
    username: userInfo['username'] as String?,
    activeFarmId: activeFarmId,
    // NIX-191: 登录响应里的 mustChangePassword 已随 userInfo 持久化，
    // 恢复会话时必须还原，否则刷新后强制改密锁失效，
    // 业务接口全部 403 PASSWORD_CHANGE_REQUIRED 被当成"暂无关联牧场"。
    mustChangePassword: userInfo['mustChangePassword'] == true,
    // Super-admin context token: the act claim marks the switched session;
    // the banner needs the display tenant name stashed at switch time.
    impersonated: payload['act'] != null,
    impersonatedTenantName: userInfo['impersonatedTenantName'] as String?,
  );
}
// build-1783647087
