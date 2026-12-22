import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Local deviceId → active-sessionId map for the M2 read-only entry (TODO
/// #28).
///
/// The A3 device list only carries the `hasActiveSession` boolean — the
/// backend exposes no per-device lookup of the IN_PROGRESS session id (the
/// create 409 gate answers with a message, not the id), so the client must
/// remember the id from the moment it created the session (anchor flow) to
/// keep the M1 row-tap read-only entry working. SharedPreferences gives the
/// map an app-restart lifespan; the server stays the single authority — a
/// stale id is harmless because the M2 page's own GET renders the terminal
/// verdict (voided view), and a missing entry simply falls back to the M4
/// detail page.
class ActiveCalibrationSessionStore {
  const ActiveCalibrationSessionStore();

  static const _keyPrefix = 'calibration.activeSession.';

  String _key(String deviceId) => '$_keyPrefix$deviceId';

  /// Session id remembered for [deviceId], or null when this app install
  /// never created (or has forgotten) the device's running session.
  Future<String?> sessionIdFor(String deviceId) async {
    final prefs = await SharedPreferences.getInstance();
    return prefs.getString(_key(deviceId));
  }

  /// Records the session the anchor flow just created.
  Future<void> remember({
    required String deviceId,
    required String sessionId,
  }) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_key(deviceId), sessionId);
  }

  /// Drops the mapping once the session reached a terminal verdict, so a
  /// later session for the same device can never resolve to the old id.
  Future<void> forget(String deviceId) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove(_key(deviceId));
  }
}

final activeCalibrationSessionStoreProvider =
    Provider<ActiveCalibrationSessionStore>(
  (ref) => const ActiveCalibrationSessionStore(),
);
