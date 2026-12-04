import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:hkt_livestock_agentic/app/app_provider_retry.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';

/// GitLab #60: a 404 is a permanent answer, so the app retry policy must
/// stop retrying it immediately while delegating everything else to the
/// riverpod default backoff.
void main() {
  test('NotFoundException → null (no retry) at any attempt count', () {
    expect(appProviderRetry(0, const NotFoundException()), isNull);
    expect(appProviderRetry(3, const NotFoundException()), isNull);
    expect(appProviderRetry(9, const NotFoundException()), isNull);
  });

  test('other errors follow the riverpod default policy', () {
    final error = Exception('boom');
    for (var retryCount = 0; retryCount < 12; retryCount++) {
      expect(
        appProviderRetry(retryCount, error),
        ProviderContainer.defaultRetry(retryCount, error),
        reason: 'retryCount=$retryCount must match the default strategy',
      );
    }
  });
}
