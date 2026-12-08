import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/app/app_router.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/l10n/locale_controller.dart';
import 'package:hkt_livestock_agentic/core/push/push_service.dart';
import 'package:hkt_livestock_agentic/features/auth/data/deployment_info.dart';
import 'package:hkt_livestock_agentic/core/theme/app_theme.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class DemoApp extends ConsumerStatefulWidget {
  const DemoApp({super.key});

  @override
  ConsumerState<DemoApp> createState() => _DemoAppState();
}

class _DemoAppState extends ConsumerState<DemoApp> {
  AppLifecycleListener? _lifecycleListener;
  // REQ-LVS-001.6: only two retry triggers exist; debounce the foreground
  // one so quick window switches cannot spam the endpoint. The retry
  // budget/backoff itself lives in the data layer.
  DateTime _lastForegroundRefresh = DateTime.fromMillisecondsSinceEpoch(0);

  @override
  void initState() {
    super.initState();
    _lifecycleListener = AppLifecycleListener(
      onResume: _refreshDeploymentInfoOnForeground,
    );
  }

  @override
  void dispose() {
    _lifecycleListener?.dispose();
    super.dispose();
  }

  void _refreshDeploymentInfoOnForeground() {
    final now = DateTime.now();
    if (now.difference(_lastForegroundRefresh) < const Duration(seconds: 10)) {
      return;
    }
    _lastForegroundRefresh = now;
    ref.invalidate(deploymentInfoProvider);
  }

  @override
  Widget build(BuildContext context) {
    final router = ref.watch(appRouterProvider);
    // NIX-430: push taps deep-link through this router (idempotent).
    attachPushRouter(router);
    // NIX-430: token lifecycle follows the session — re-upload on login
    // (covers first-install-before-login), release on sign-out.
    final session = ref.watch(sessionControllerProvider);
    ref.listen(sessionControllerProvider, (previous, next) {
      final wasIn = previous?.isLoggedIn ?? false;
      final isIn = next.isLoggedIn;
      if (!wasIn && isIn) {
        retryPushTokenUpload();
      } else if (wasIn && !isIn) {
        notifyPushSignedOut();
      }
    });
    if (session.isLoggedIn) {
      retryPushTokenUpload();
    }
    final locale = ref.watch(localeControllerProvider);
    return MaterialApp.router(
      // Browser tab title on web (brand name, not localized copy).
      title: 'hkt-livestock-agentic',
      routerConfig: router,
      theme: AppTheme.light(),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      locale: locale,
    );
  }
}
