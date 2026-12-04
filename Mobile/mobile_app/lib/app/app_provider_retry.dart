import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:hkt_livestock_agentic/core/api/api_exception.dart';

/// Riverpod 3 retry policy for the app's [ProviderScope].
///
/// A 404 ([NotFoundException]) is a permanent answer — the resource does not
/// exist on the active farm (GitLab #60) — so retrying with backoff only
/// keeps the user on a spinner (~38 s across the default 10 attempts)
/// before the error UI can show. Return null to stop immediately for 404s;
/// every other failure keeps riverpod's default backoff strategy.
Duration? appProviderRetry(int retryCount, Object error) {
  if (error is NotFoundException) return null;
  return ProviderContainer.defaultRetry(retryCount, error);
}
