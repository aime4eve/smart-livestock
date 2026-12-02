// lib/core/api/jwt_storage.dart

import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'secure_backend_io.dart'
    if (dart.library.html) 'secure_backend_web.dart';
import 'package:shared_preferences/shared_preferences.dart';

class JwtStorage {
  JwtStorage._();
  static final JwtStorage instance = JwtStorage._();

  static const _accessTokenKey = 'access_token';
  static const _userInfoKey = 'user_info';
  static const _activeFarmIdKey = 'active_farm_id';
  // Super-admin context entry (design 2026-10-19 §4.2): the root token +
  // root user info survive while a switched context session is active, so
  // exit/quick-switch needs no re-login within the token lifetime.
  static const _rootTokenKey = 'root_token';
  static const _rootUserInfoKey = 'root_user_info';
  static const _recentContextsKey = 'super_recent_contexts';

  // Access-token memory cache (native only). Every authenticated request used
  // to read the keychain just to attach the Authorization header; the token
  // already lives in memory inside AppSession, so caching it adds no exposure
  // — it removes a per-request platform-channel round trip. The web branch
  // already reads an in-memory SharedPreferences instance and is untouched.
  String? _accessTokenCache;
  // Distinguishes "not cached yet" from "cached null" (nothing writes the
  // token outside JwtStorage, so null results are cacheable too).
  bool _accessTokenCached = false;
  // De-duplicates concurrent cold reads into one channel round trip.
  Future<String?>? _accessTokenRead;
  // Bumped by every write/clear (before and after) so an in-flight read that
  // raced a mutation can detect it must not poison the cache.
  int _accessTokenGeneration = 0;

  /// Quick-switch history: last three distinct {role, tenantId, tenantName}
  /// entries, newest first (picker sheet §2.5). Cleared together with the
  /// session on logout.
  Future<void> saveRecentContexts(List<Map<String, dynamic>> recents) async {
    final raw = jsonEncode(recents);
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_recentContextsKey, raw);
    } else {
      await SecureBackend.write(_recentContextsKey, raw);
    }
  }

  Future<List<Map<String, dynamic>>> getRecentContexts() async {
    final String? raw;
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      raw = prefs.getString(_recentContextsKey);
    } else {
      raw = await SecureBackend.read(_recentContextsKey);
    }
    if (raw == null) return const [];
    try {
      final decoded = jsonDecode(raw);
      if (decoded is List) {
        return decoded
            .whereType<Map<String, dynamic>>()
            .toList(growable: false);
      }
      return const [];
    } catch (_) {
      return const [];
    }
  }

  Future<void> saveAccessToken(String token) async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_accessTokenKey, token);
    } else {
      // Bump before the write: reads started earlier are stale.
      _accessTokenGeneration++;
      try {
        await SecureBackend.write(_accessTokenKey, token);
        // Only trust the cache once storage confirmed the write; if the write
        // throws, the cache still matches storage as it is.
        _accessTokenCache = token;
        _accessTokenCached = true;
      } finally {
        // Bump again and drop the shared read: reads that raced with the
        // write must not overwrite the fresh cache value afterwards.
        _accessTokenGeneration++;
        _accessTokenRead = null;
      }
    }
  }

  Future<String?> getAccessToken() async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      return prefs.getString(_accessTokenKey);
    } else {
      if (_accessTokenCached) return _accessTokenCache;
      return _accessTokenRead ??= _readAccessTokenOnce();
    }
  }

  /// Single-flight cold read of the access token from secure storage.
  /// Concurrent callers share one channel round trip; the result (even null)
  /// is cached only if no write/clear happened meanwhile — a read that raced
  /// a mutation still returns what it read to its own caller, but never
  /// caches it.
  Future<String?> _readAccessTokenOnce() async {
    final generation = _accessTokenGeneration;
    try {
      final token = await SecureBackend.read(_accessTokenKey);
      if (generation == _accessTokenGeneration) {
        _accessTokenCache = token;
        _accessTokenCached = true;
      }
      return token;
    } finally {
      if (generation == _accessTokenGeneration) {
        _accessTokenRead = null;
      }
    }
  }

  /// Drops the cached token and marks every in-flight read stale.
  void _invalidateAccessTokenCache() {
    _accessTokenGeneration++;
    _accessTokenCache = null;
    _accessTokenCached = false;
    _accessTokenRead = null;
  }

  /// Save user info (role, userId, userName, phone, tenantId, username) for session restoration.
  Future<void> saveUserInfo(Map<String, dynamic> info) async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_userInfoKey, jsonEncode(info));
    } else {
      await SecureBackend.write(_userInfoKey, jsonEncode(info));
    }
  }

  Future<Map<String, dynamic>?> getUserInfo() async {
    final String? raw;
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      raw = prefs.getString(_userInfoKey);
    } else {
      raw = await SecureBackend.read(_userInfoKey);
    }
    if (raw == null) return null;
    try {
      return jsonDecode(raw) as Map<String, dynamic>;
    } catch (_) {
      return null;
    }
  }

  Future<void> saveRootToken(String token) async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_rootTokenKey, token);
    } else {
      await SecureBackend.write(_rootTokenKey, token);
    }
  }

  Future<String?> getRootToken() async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      return prefs.getString(_rootTokenKey);
    } else {
      return SecureBackend.read(_rootTokenKey);
    }
  }

  Future<void> saveRootUserInfo(Map<String, dynamic> info) async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_rootUserInfoKey, jsonEncode(info));
    } else {
      await SecureBackend.write(_rootUserInfoKey, jsonEncode(info));
    }
  }

  Future<Map<String, dynamic>?> getRootUserInfo() async {
    final String? raw;
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      raw = prefs.getString(_rootUserInfoKey);
    } else {
      raw = await SecureBackend.read(_rootUserInfoKey);
    }
    if (raw == null) return null;
    try {
      return jsonDecode(raw) as Map<String, dynamic>;
    } catch (_) {
      return null;
    }
  }

  /// Drops only the root credentials (used when the root session is
  /// restored as the active one, e.g. on exit or dead context token).
  Future<void> clearRoot() async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.remove(_rootTokenKey);
      await prefs.remove(_rootUserInfoKey);
    } else {
      await SecureBackend.delete(_rootTokenKey);
      await SecureBackend.delete(_rootUserInfoKey);
    }
  }

  Future<void> clear() async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.remove(_accessTokenKey);
      await prefs.remove(_userInfoKey);
      await prefs.remove(_activeFarmIdKey);
      await prefs.remove(_rootTokenKey);
      await prefs.remove(_rootUserInfoKey);
      await prefs.remove(_recentContextsKey);
    } else {
      // Invalidate before the deletes: reads issued while the keys are being
      // deleted must go back to the channel, not to a cached token.
      _invalidateAccessTokenCache();
      try {
        await SecureBackend.delete(_accessTokenKey);
        await SecureBackend.delete(_userInfoKey);
        await SecureBackend.delete(_activeFarmIdKey);
        await SecureBackend.delete(_rootTokenKey);
        await SecureBackend.delete(_rootUserInfoKey);
        await SecureBackend.delete(_recentContextsKey);
      } finally {
        // Invalidate again: a read that raced with the deletes could have
        // cached the old token mid-delete and must not resurrect it after
        // logout.
        _invalidateAccessTokenCache();
      }
    }
  }

  Future<void> saveActiveFarmId(String farmId) async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_activeFarmIdKey, farmId);
    } else {
      await SecureBackend.write(_activeFarmIdKey, farmId);
    }
  }

  Future<String?> getActiveFarmId() async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      return prefs.getString(_activeFarmIdKey);
    } else {
      return SecureBackend.read(_activeFarmIdKey);
    }
  }

  Future<void> deleteActiveFarmId() async {
    if (kIsWeb) {
      final prefs = await SharedPreferences.getInstance();
      await prefs.remove(_activeFarmIdKey);
    } else {
      await SecureBackend.delete(_activeFarmIdKey);
    }
  }
}
