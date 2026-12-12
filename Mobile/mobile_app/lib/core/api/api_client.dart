// lib/core/api/api_client.dart

import 'dart:async';
import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import 'api_exception.dart';
import '../file/save_downloaded_file.dart';
import 'jwt_storage.dart';

class ApiClient {
  ApiClient._();
  static final ApiClient instance = ApiClient._();

  static const _timeout = Duration(seconds: 15);

  bool _refreshInProgress = false;
  Future<String?>? _refreshFuture;

  String _baseUrl = _resolveBaseUrl();
  String? _localeHeader;

  static String _resolveBaseUrl() {
    const env = String.fromEnvironment('API_BASE_URL');
    if (kIsWeb) {
      const defaultValue = '/api/v1';
      final raw = env.isNotEmpty ? env : defaultValue;
      // If already absolute (has scheme), use as-is
      if (raw.startsWith('http://') || raw.startsWith('https://')) return raw;
      // Resolve relative path against the page origin
      return Uri.base.origin + (raw.startsWith('/') ? raw : '/$raw');
    }
    return env.isNotEmpty ? env : 'http://localhost:18080/api/v1';
  }
  String? _activeFarmId;

  String get baseUrl => _baseUrl;
  String? get activeFarmId => _activeFarmId;

  void setBaseUrl(String url) => _baseUrl = url;
  void setActiveFarmId(String? id) => _activeFarmId = id;
  Future<String?> getStoredToken() => JwtStorage.instance.getAccessToken();

  Future<Map<String, String>> _headers() async {
    final token = await JwtStorage.instance.getAccessToken();
    return {
      'Content-Type': 'application/json',
      if (_localeHeader != null) 'Accept-Language': _localeHeader!,
      if (token != null) 'Authorization': 'Bearer $token',
    };
  }

  /// Public accessor for auth headers (used by OfflineTileManager downloads).
  Future<Map<String, String>> authHeaders() => _headers();

  /// Downloads a binary file with auth headers and saves it for the user
  /// (NIX-324 export package). Returns the saved file name/path.
  Future<String> downloadFile(String path, {String? fileName}) async {
    final uri = Uri.parse('$_baseUrl$path');
    // Same 401-refresh-retry contract as the JSON verbs (#98): this used to
    // be the only request path bypassing _withRefreshRetry, so an expired
    // access token turned every CSV export into an instant 401.
    final response = await _withRefreshRetry(() async {
      return http.get(uri, headers: await _headers())
        .timeout(const Duration(minutes: 5));
    });
    if (response.statusCode != 200) {
      _throwDownloadError(response);
    }
    final name = fileName ??
        path.split('/').where((s) => s.isNotEmpty).last;
    return saveDownloadedFile(response.bodyBytes, name);
  }

  /// Maps a failed binary download to a typed [ApiException] so it flows
  /// through [userFacingErrorMessage] exactly like the JSON verbs: a JSON
  /// error envelope keeps its backend message, anything else falls back to
  /// the status-code defaults. A bare 401 always carries AUTH_INVALID_TOKEN
  /// so [_withRefreshRetry] gets its chance to refresh and retry once.
  Never _throwDownloadError(http.Response response) {
    Map<String, dynamic>? body;
    try {
      body = jsonDecode(response.body) as Map<String, dynamic>;
    } catch (_) {
      // Binary/HTML error bodies stay unmapped; fall through to defaults.
    }
    // A bare 401 without an envelope must still trigger refresh retry.
    if (response.statusCode == 401 && body?['code'] == null) {
      throw const AuthException(
        message: '认证失败',
        statusCode: 401,
        code: 'AUTH_INVALID_TOKEN',
      );
    }
    throw _interpretBody(response.statusCode, body);
  }

  // ── Public CRUD methods (with auto-refresh retry) ────────────────

  Future<Map<String, dynamic>> get(String path) =>
      _withRefreshRetry(() => _doGet(path));

 Future<Map<String, dynamic>> post(String path, {Object? body}) =>
     _withRefreshRetry(() => _doPost(path, body: body));
 
   /// POST with a custom timeout (for known heavy operations like LINE refresh).
   Future<Map<String, dynamic>> postWithTimeout(String path,
       {Object? body, required Duration timeout}) =>
      _withRefreshRetry(() => _doPost(path, body: body, timeout: timeout));

  Future<Map<String, dynamic>> put(String path, {Object? body}) =>
      _withRefreshRetry(() => _doPut(path, body: body));

  Future<void> delete(String path) =>
      _withRefreshRetry(() => _doDelete(path));

  /// DELETE that returns the parsed JSON response body.
  Future<Map<String, dynamic>> deleteJson(String path) =>
      _withRefreshRetry(() => _doDeleteJson(path));

  Future<Map<String, dynamic>> patch(String path, {Object? body}) =>
      _withRefreshRetry(() => _doPatch(path, body: body));

  Future<Map<String, dynamic>> farmGet(String suffix, {String? farmId}) async {
    final id = farmId ?? _activeFarmId;
    if (id == null) throw StateError('No active farm');
    return get('/farms/$id$suffix');
  }

  Future<Map<String, dynamic>> farmPost(String suffix,
      {Object? body, String? farmId}) async {
    final id = farmId ?? _activeFarmId;
    if (id == null) throw StateError('No active farm');
    return post('/farms/$id$suffix', body: body);
  }

  Future<Map<String, dynamic>> farmPut(String suffix,
      {Object? body, String? farmId}) async {
    final id = farmId ?? _activeFarmId;
    if (id == null) throw StateError('No active farm');
    return put('/farms/$id$suffix', body: body);
  }

  /// Farm-scoped PATCH (NIX-256 drinking label marking; same shape as
  /// [farmPut] but going through the raw PATCH verb).
  Future<Map<String, dynamic>> farmPatch(String suffix,
      {Object? body, String? farmId}) async {
    final id = farmId ?? _activeFarmId;
    if (id == null) throw StateError('No active farm');
    return patch('/farms/$id$suffix', body: body);
  }

  Future<void> farmDelete(String suffix, {String? farmId}) async {
    final id = farmId ?? _activeFarmId;
    if (id == null) throw StateError('No active farm');
    return delete('/farms/$id$suffix');
  }

  /// Farm-scoped multipart upload (e.g. fence GPX track parse, NIX-213).
  Future<Map<String, dynamic>> farmUploadFile(String suffix, List<int> bytes,
      String fileName, {String? farmId, Map<String, String>? fields}) async {
    final id = farmId ?? _activeFarmId;
    if (id == null) throw StateError('No active farm');
    return uploadFile('/farms/$id$suffix', bytes, fileName, fields: fields);
  }

  /// Farm-scoped DELETE that returns the parsed JSON response body
  /// (e.g. fence deletion returns {deletedAlerts: n}).
  Future<Map<String, dynamic>> farmDeleteJson(String suffix,
      {String? farmId}) async {
    final id = farmId ?? _activeFarmId;
    if (id == null) throw StateError('No active farm');
    return deleteJson('/farms/$id$suffix');
  }

  // ── Signal stream ticket (issue #26 native SSE) ─────────────────

  /// Signal stream ticket plus the HttpOnly cookie that carries the reconnect
  /// token. Browsers hand that cookie to EventSource themselves; native
  /// platforms have no cookie jar, so the io stream transport must echo it.
  Future<SignalStreamTicket> requestSignalStreamTicket(String farmId) =>
      _withRefreshRetry(
        () => _doPostWithSetCookie('/farms/$farmId/signals/stream-ticket'),
      );

  Future<SignalStreamTicket> _doPostWithSetCookie(String path) async {
    // Dedicated client: the top-level http.post used by _doPost discards
    // response headers, and the Set-Cookie header is the whole point here.
    // Closed in finally so an aborted attempt cannot leak a connection.
    final client = http.Client();
    try {
      final request = http.Request('POST', Uri.parse('$_baseUrl$path'))
        ..headers.addAll(await _headers());
      final response = await client.send(request).timeout(_timeout);
      final setCookie = response.headers['set-cookie'];
      // Response.fromStream does not decompress gzip; decompression happens
      // in the underlying dart:io HttpClient (it adds Accept-Encoding: gzip
      // itself and transparently decodes), so the JSON body is plain bytes
      // here. Do not set Accept-Encoding manually on this request — that
      // would switch the transparent decoding off.
      final body = await http.Response.fromStream(response).timeout(_timeout);
      final data = await _handleResponse(body);
      final ticket = data['ticket']?.toString();
      if (ticket == null || ticket.isEmpty) {
        throw ServerException(
          message: 'signal stream ticket missing in response',
          statusCode: body.statusCode,
        );
      }
      final cookiePair = _leadingCookiePair(setCookie);
      if (cookiePair == null) {
        throw ServerException(
          message: 'signal stream Set-Cookie header missing',
          statusCode: body.statusCode,
        );
      }
      return SignalStreamTicket(ticket: ticket, cookie: cookiePair);
    } finally {
      client.close();
    }
  }

  /// The leading `name=value` pair of a Set-Cookie header value. Some reverse
  /// proxies rewrite the header (extra attributes glued in front of the
  /// original ones); only the leading pair matters — everything before the
  /// first ";" is echoed back verbatim in the stream request's Cookie header.
  String? _leadingCookiePair(String? setCookie) {
    if (setCookie == null) return null;
    final pair = setCookie.split(';').first.trim();
    if (pair.isEmpty || !pair.contains('=')) return null;
    return pair;
  }

  // ── Raw HTTP methods (no retry) ──────────────────────────────────

  Future<Map<String, dynamic>> _doGet(String path) async {
    // Append cache-buster to prevent browser caching on Flutter Web.
    final bustPath = path.contains('?')
        ? '$path&_t=${DateTime.now().millisecondsSinceEpoch}'
        : '$path?_t=${DateTime.now().millisecondsSinceEpoch}';
    final headers = await _headers();
    final response = await http.get(
      Uri.parse('$_baseUrl$bustPath'),
      headers: headers,
    ).timeout(_timeout);
    return _handleResponse(response);
  }

  Future<Map<String, dynamic>> _doPost(String path,
      {Object? body, Duration? timeout}) async {
    final headers = await _headers();
    final response = await http.post(
      Uri.parse('$_baseUrl$path'),
      headers: headers,
      body: body != null ? jsonEncode(body) : null,
    ).timeout(timeout ?? _timeout);
    return _handleResponse(response);
  }

  Future<Map<String, dynamic>> _doPut(String path, {Object? body}) async {
    final headers = await _headers();
    final response = await http.put(
      Uri.parse('$_baseUrl$path'),
      headers: headers,
      body: body != null ? jsonEncode(body) : null,
    ).timeout(_timeout);
    return _handleResponse(response);
  }

  Future<Map<String, dynamic>> _doPatch(String path, {Object? body}) async {
    final headers = await _headers();
    final response = await http.patch(
      Uri.parse('$_baseUrl$path'),
      headers: headers,
      body: body != null ? jsonEncode(body) : null,
    ).timeout(_timeout);
    return _handleResponse(response);
  }

  Future<void> _doDelete(String path) async {
    final headers = await _headers();
    final response = await http.delete(
      Uri.parse('$_baseUrl$path'),
      headers: headers,
    ).timeout(_timeout);
    await _handleResponse(response);
  }

  Future<Map<String, dynamic>> _doDeleteJson(String path) async {
    final headers = await _headers();
    final response = await http.delete(
      Uri.parse('$_baseUrl$path'),
      headers: headers,
    ).timeout(_timeout);
    return _handleResponse(response);
  }

  // ── Auto-refresh retry wrapper ───────────────────────────────────

  Future<T> _withRefreshRetry<T>(Future<T> Function() request) async {
    try {
      return await request();
    } on AuthException catch (e) {
      if (e.statusCode == 401 && e.code == 'AUTH_INVALID_TOKEN') {
        final newToken = await _tryRefresh();
        if (newToken != null) {
          return await request();
        }
      }
      rethrow;
    }
  }

  // ── Token refresh ────────────────────────────────────────────────

  Future<String?> _tryRefresh() async {
    // Coalesce concurrent refresh attempts.
    if (_refreshInProgress) {
      return _refreshFuture;
    }
    _refreshInProgress = true;
    _refreshFuture = _doRefresh();
    try {
      return await _refreshFuture;
    } finally {
      _refreshInProgress = false;
      _refreshFuture = null;
    }
  }

  Future<String?> _doRefresh() async {
    try {
      final currentToken = await JwtStorage.instance.getAccessToken();
      if (currentToken == null) return null;

      final response = await http.post(
        Uri.parse('$_baseUrl/auth/refresh'),
        headers: const {'Content-Type': 'application/json'},
        body: jsonEncode({'accessToken': currentToken}),
      ).timeout(_timeout);

      if (response.statusCode != 200) {
        await JwtStorage.instance.clear();
        return null;
      }

      final body = jsonDecode(response.body) as Map<String, dynamic>;
      final data = body['data'] as Map<String, dynamic>?;
      if (data == null) {
        await JwtStorage.instance.clear();
        return null;
      }

      final newToken = data['accessToken'] as String?;
      if (newToken == null) {
        await JwtStorage.instance.clear();
        return null;
      }

      await JwtStorage.instance.saveAccessToken(newToken);

      // Also update user info if returned.
      final user = data['user'] as Map<String, dynamic>?;
      if (user != null) {
        await JwtStorage.instance.saveUserInfo(user);
      }

      return newToken;
    } catch (_) {
      await JwtStorage.instance.clear();
      return null;
    }
  }

  // ── Response handling ────────────────────────────────────────────

  /// Bodies at or above this size are JSON-decoded in a background isolate,
  /// so parsing a multi-hundred-KB report does not stall the UI isolate.
  static const int _isolateDecodeMinBytes = 64 * 1024;

  Future<Map<String, dynamic>> _handleResponse(http.Response response) async {
    // Lenient decode: a non-JSON body yields null and is interpreted below.
    Map<String, dynamic>? body;
    if (response.bodyBytes.length >= _isolateDecodeMinBytes) {
      // compute() falls back to inline execution on the web.
      try {
        body = await compute(_decodeJsonMap, response.body);
      } catch (_) {}
    } else {
      try {
        body = jsonDecode(response.body) as Map<String, dynamic>;
      } catch (_) {}
    }
    return _interpretBody(response.statusCode, body);
  }

  /// Error mapping + envelope unwrap, split from [_handleResponse] so the
  /// decode step can run in a background isolate.
  Map<String, dynamic> _interpretBody(int statusCode, Map<String, dynamic>? body) {
    if (statusCode == 401) {
      // Do NOT clear the token here. _withRefreshRetry relies on the stored
      // (possibly expired) token to call /auth/refresh. Clearing it now would
      // starve _doRefresh and turn any single 401 into a permanent logout.
      // Token lifecycle is owned by _doRefresh, which clears on real failure.
      throw AuthException(
        message: body?['message'] as String? ?? '认证失败',
        statusCode: 401,
        code: body?['code'] as String?,
      );
    }

    if (body == null && statusCode >= 400) {
      throw ServerException(message: '服务器异常', statusCode: statusCode);
    }
    if (body == null) return {};

    final code = body['code'] as String?;
    final message = body['message'] as String? ?? '';

    if (statusCode >= 500) {
      throw ServerException(message: message, statusCode: statusCode, code: code);
    }

    switch (statusCode) {
      case 403:
        if (code == 'TENANT_DISABLED') {
          throw ForbiddenException(message: '租户已禁用', statusCode: 403, code: code);
        }
        if (code == 'QUOTA_EXCEEDED') {
          throw QuotaExceededException(message: message, statusCode: 403, code: code);
        }
        throw ForbiddenException(message: message, statusCode: 403, code: code);
      case 404:
        throw NotFoundException(message: message, statusCode: 404, code: code);
      case 409:
        throw ConflictException(message: message, statusCode: 409, code: code, data: body['data'] as Map<String, dynamic>?);
    }

    if (statusCode >= 400) {
      throw ValidationException(message: message, statusCode: statusCode, code: code);
    }

    if (code != 'OK') {
      throw ServerException(message: message, statusCode: statusCode, code: code);
    }

    final data = body['data'];
    if (data is Map<String, dynamic>) return data;
    if (data == null) return {};
    return {'value': data};
  }

  // ── Login / Logout (no auto-refresh) ─────────────────────────────

  Future<Map<String, dynamic>> login({
    required String identifier,
    required String password,
  }) async {
    final response = await http.post(
      Uri.parse('$_baseUrl/auth/login'),
      headers: const {'Content-Type': 'application/json'},
      body: jsonEncode({'identifier': identifier, 'password': password}),
    ).timeout(_timeout);

    final body = jsonDecode(response.body) as Map<String, dynamic>;

    if (response.statusCode != 200) {
      throw AuthException(
        message: body['message'] as String? ?? '登录失败',
        statusCode: response.statusCode,
        code: body['code'] as String?,
      );
    }

    final data = body['data'] as Map<String, dynamic>;
    final token = data['accessToken'] as String;
    final user = data['user'] as Map<String, dynamic>;

    await JwtStorage.instance.saveAccessToken(token);
    await JwtStorage.instance.saveUserInfo(user);
    return user;
  }

  Future<void> logout() async {
    await JwtStorage.instance.clear();
  }

  // ── Super-admin context entry (design 2026-10-19 §4.3) ───────────
  // Both calls authorize with the ROOT super-admin token explicitly: they
  // must keep working while a context token is the active session, and the
  // server rejects any non-root caller (anti escalation).

  Future<Map<String, dynamic>> entryContexts() async {
    final token = await JwtStorage.instance.getRootToken() ??
        await JwtStorage.instance.getAccessToken();
    final response = await http.get(
      Uri.parse('$_baseUrl/auth/entry-contexts'),
      headers: {
        'Content-Type': 'application/json',
        if (_localeHeader != null) 'Accept-Language': _localeHeader!,
        if (token != null) 'Authorization': 'Bearer $token',
      },
    ).timeout(_timeout);
    return _handleResponse(response);
  }

  /// Returns the switch response data {accessToken, user, impersonated} and
  /// persists it as the active session; the root token stays untouched in
  /// storage for exit / quick switch. [tenantName] is display-only metadata
  /// stored alongside the user info for the acting-as banner.
  Future<Map<String, dynamic>> switchContext({
    required String role,
    int? tenantId,
    String? tenantName,
  }) async {
    final rootToken = await JwtStorage.instance.getRootToken() ??
        await JwtStorage.instance.getAccessToken();
    final response = await http.post(
      Uri.parse('$_baseUrl/auth/switch-context'),
      headers: {
        'Content-Type': 'application/json',
        if (_localeHeader != null) 'Accept-Language': _localeHeader!,
        if (rootToken != null) 'Authorization': 'Bearer $rootToken',
      },
      body: jsonEncode({
        'role': role,
        if (tenantId != null) 'tenantId': tenantId,
      }),
    ).timeout(_timeout);

    final body = jsonDecode(response.body) as Map<String, dynamic>;
    if (response.statusCode != 200) {
      throw AuthException(
        message: body['message'] as String? ?? '切换身份失败',
        statusCode: response.statusCode,
        code: body['code'] as String?,
      );
    }

    final data = body['data'] as Map<String, dynamic>;
    final token = data['accessToken'] as String;
    final user = data['user'] as Map<String, dynamic>;
    if (tenantName != null) {
      user['impersonatedTenantName'] = tenantName;
    }
    await JwtStorage.instance.saveAccessToken(token);
    await JwtStorage.instance.saveUserInfo(user);
    return data;
  }

  /// Upload a file via multipart/form-data POST.
  /// The response is parsed through the standard JSON handler.
  /// Optional [fields] are added as extra multipart form fields.
  Future<Map<String, dynamic>> uploadFile(
      String path, List<int> bytes, String fileName,
      {Map<String, String>? fields}) async {
    final uri = Uri.parse('$_baseUrl$path');
    final authHeaders = await _headers();
    final request = http.MultipartRequest('POST', uri);
    // Include auth headers; remove Content-Type so multipart boundary is auto-set.
    request.headers.addAll(authHeaders);
    request.headers.remove('Content-Type');
    if (fields != null) request.fields.addAll(fields);
    request.files
        .add(http.MultipartFile.fromBytes('file', bytes, filename: fileName));
    final streamedResponse =
        await request.send().timeout(const Duration(seconds: 30));
    final response = await http.Response.fromStream(streamedResponse);
    return _handleResponse(response);
  }

  /// Download raw bytes from a GET endpoint (e.g. binary template download).
  /// Does NOT go through the JSON _handleResponse pipeline.
  Future<List<int>> getBytes(String path) async {
    final headers = await _headers();
    final uri = Uri.parse('$_baseUrl$path');
    final response =
        await http.get(uri, headers: headers).timeout(const Duration(seconds: 15));
    if (response.statusCode != 200) {
      throw ServerException(
        message: 'Download failed: HTTP ${response.statusCode}',
        statusCode: response.statusCode,
      );
    }
    return response.bodyBytes;
  }

 void setLocale(String? localeHeader) {
   _localeHeader = localeHeader;
 }
}

/// Top-level so [compute] can run it in a background isolate.
Map<String, dynamic> _decodeJsonMap(String body) => jsonDecode(body) as Map<String, dynamic>;

/// One-time ticket for the signal stream plus the `name=value` cookie pair
/// issued with it. The ticket authorizes exactly one stream connection; the
/// cookie carries the reconnect token the server validates against it.
class SignalStreamTicket {
  const SignalStreamTicket({required this.ticket, required this.cookie});

  final String ticket;

  /// Leading `name=value` pair of the ticket's Set-Cookie header, echoed back
  /// verbatim in the stream request's Cookie header.
  final String cookie;
}
