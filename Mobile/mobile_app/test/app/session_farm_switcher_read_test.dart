import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';

/// Records loadFarms() calls without touching the network: markPasswordChanged()
/// must trigger exactly one farm reload through the farm switcher.
class _RecordingFarmSwitcher extends FarmSwitcherController {
  static int loadFarmsCount = 0;

  @override
  Future<void> loadFarms() async {
    loadFarmsCount += 1;
  }
}

/// Regression tests for the Riverpod 3 debug-only dependency-loop check:
/// FarmSwitcherController.build() watches the session, so any `ref.read` of
/// the farm switcher from inside SessionController throws
/// CircularDependencyError in debug builds (release compiles the check out).
/// The session must read the switcher through `ref.container` instead.
void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    _RecordingFarmSwitcher.loadFarmsCount = 0;
    // ApiClient is a global singleton; activeFarmId leaks across tests, so
    // reset it before every case.
    ApiClient.instance.setActiveFarmId(null);
  });

  ProviderContainer buildContainer(
    UserRole role, {
    bool mustChangePassword = false,
  }) {
    return ProviderContainer(
      overrides: [
        farmSwitcherControllerProvider.overrideWith(
          () => _RecordingFarmSwitcher(),
        ),
        initialSessionProvider.overrideWithValue(
          AppSession.authenticated(
            role: role,
            accessToken: 'test-token',
            mustChangePassword: mustChangePassword,
          ),
        ),
      ],
    );
  }

  test('warm: switcher already listening, markPasswordChanged reloads farms once', () {
    final container = buildContainer(
      UserRole.owner,
      mustChangePassword: true,
    );
    addTearDown(container.dispose);

    // Warm: build the farm switcher FIRST so it is already listening to the
    // session — the exact setup that trips Riverpod's debug-only loop check
    // when the session reads the switcher back.
    container.read(farmSwitcherControllerProvider);

    // Must not throw (CircularDependencyError before the fix)...
    container.read(sessionControllerProvider.notifier).markPasswordChanged();
    // ...must clear the forced password-change lock...
    expect(container.read(sessionControllerProvider).mustChangePassword, false);
    // ...and reload farms exactly once.
    expect(_RecordingFarmSwitcher.loadFarmsCount, 1);
  });

  test('cold: switcher never built before, markPasswordChanged still works', () {
    final container = buildContainer(
      UserRole.owner,
      mustChangePassword: true,
    );
    addTearDown(container.dispose);

    // Cold: the switcher is created lazily *by* markPasswordChanged's read,
    // which must not throw either.
    container.read(sessionControllerProvider.notifier).markPasswordChanged();
    expect(container.read(sessionControllerProvider).mustChangePassword, false);
    expect(_RecordingFarmSwitcher.loadFarmsCount, 1);
  });

  test('role gate: super admin session does not trigger loadFarms', () {
    final container = buildContainer(
      UserRole.superAdmin,
      mustChangePassword: true,
    );
    addTearDown(container.dispose);

    container.read(farmSwitcherControllerProvider);

    // Super admin is neither owner nor worker: the lock clears but no farm
    // reload is triggered.
    container.read(sessionControllerProvider.notifier).markPasswordChanged();
    expect(container.read(sessionControllerProvider).mustChangePassword, false);
    expect(_RecordingFarmSwitcher.loadFarmsCount, 0);
  });
}
