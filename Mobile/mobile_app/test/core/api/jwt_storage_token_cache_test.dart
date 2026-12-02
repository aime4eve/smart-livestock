import 'dart:async';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/jwt_storage.dart';

void main() {
  // Native secure storage is unavailable in tests; back the platform
  // channel with an in-memory map (kIsWeb is false under `flutter test`).
  TestWidgetsFlutterBinding.ensureInitialized();
  const channel =
      MethodChannel('plugins.it_nomads.com/flutter_secure_storage');
  const accessTokenKey = 'access_token';
  final store = <String, String>{};

  // Channel `read` counter for the access-token key, reset in setUp.
  var accessTokenReads = 0;
  // Gates to park one read/delete of the access-token key inside the mock
  // handler while the test drives a racing write/clear against it.
  Completer<void>? readGate;
  Completer<void>? readParked;
  Completer<void>? deleteGate;
  Completer<void>? deleteParked;

  setUp(() {
    store.clear();
    accessTokenReads = 0;
    readGate = null;
    readParked = null;
    deleteGate = null;
    deleteParked = null;
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, (call) async {
      final key = call.arguments['key'] as String;
      switch (call.method) {
        case 'write':
          store[key] = call.arguments['value'] as String;
          return null;
        case 'read':
          if (key == accessTokenKey) {
            accessTokenReads++;
            final gate = readGate;
            if (gate != null) {
              final valueAtParkTime = store[key];
              readParked!.complete();
              await gate.future;
              // Replay the snapshot taken when the read entered the handler,
              // so releasing the gate does not leak the newer storage value
              // into the parked read.
              return valueAtParkTime;
            }
          }
          return store[key];
        case 'delete':
          if (key == accessTokenKey) {
            final gate = deleteGate;
            if (gate != null) {
              deleteParked!.complete();
              await gate.future;
            }
          }
          store.remove(key);
          return null;
        case 'readAll':
          return Map<String, String>.of(store);
        case 'deleteAll':
          store.clear();
          return null;
      }
      return null;
    });
  });

  // JwtStorage is a singleton: drop any cached token left over from a
  // previous test so the read counter starts from a cold cache. (clear()
  // only issues deletes, never reads.)
  Future<void> resetCacheState() async {
    readGate = null;
    deleteGate = null;
    await JwtStorage.instance.clear();
  }

  group('access-token 内存缓存（issue #26）', () {
    test('多次读取只在通道 read 一次', () async {
      await resetCacheState();
      store[accessTokenKey] = 'seed-token';

      final concurrent = await Future.wait(List.generate(8, (_) {
        return JwtStorage.instance.getAccessToken();
      }));
      expect(concurrent, everyElement('seed-token'));
      expect(accessTokenReads, 1);

      // Warm cache: further sequential reads must not touch the channel.
      for (var i = 0; i < 5; i++) {
        expect(await JwtStorage.instance.getAccessToken(), 'seed-token');
      }
      expect(accessTokenReads, 1);
    });

    test('saveAccessToken 后读取直接取内存新值，存储同步更新', () async {
      await resetCacheState();
      expect(accessTokenReads, 0);

      await JwtStorage.instance.saveAccessToken('fresh-token');

      expect(store[accessTokenKey], 'fresh-token');
      expect(await JwtStorage.instance.getAccessToken(), 'fresh-token');
      expect(accessTokenReads, 0);
    });

    test('clear() 后下一次读取重新走通道并返回 null', () async {
      await resetCacheState();
      await JwtStorage.instance.saveAccessToken('token-to-drop');
      expect(await JwtStorage.instance.getAccessToken(), 'token-to-drop');
      expect(accessTokenReads, 0);

      await JwtStorage.instance.clear();

      expect(await JwtStorage.instance.getAccessToken(), isNull);
      expect(accessTokenReads, 1);
    });

    test('与写入竞态的旧读取不污染缓存', () async {
      await resetCacheState();
      store[accessTokenKey] = 'stale-token';

      readParked = Completer<void>();
      readGate = Completer<void>();
      final racingRead = JwtStorage.instance.getAccessToken();
      await readParked!.future; // read is now parked inside the channel mock

      await JwtStorage.instance.saveAccessToken('new-token');

      readGate!.complete();
      // The parked read still hands its own snapshot to its caller...
      expect(await racingRead, 'stale-token');
      // ...but the cache must hold the freshly written token, not the stale
      // one, and without any extra channel read.
      expect(await JwtStorage.instance.getAccessToken(), 'new-token');
      expect(accessTokenReads, 1);
      expect(store[accessTokenKey], 'new-token');
    });

    test('与 clear() 竞态的读取不会复活旧 token', () async {
      await resetCacheState();
      await JwtStorage.instance.saveAccessToken('old-token');

      deleteParked = Completer<void>();
      deleteGate = Completer<void>();
      final clearDone = JwtStorage.instance.clear();
      await deleteParked!.future; // access-token delete is parked

      // Read issued while the delete is parked: still sees the old value.
      expect(await JwtStorage.instance.getAccessToken(), 'old-token');
      expect(accessTokenReads, 1);

      deleteGate!.complete();
      await clearDone;

      // The stale in-flight read result must not survive the clear: the next
      // read goes back to the (now empty) channel and returns null.
      expect(await JwtStorage.instance.getAccessToken(), isNull);
      expect(accessTokenReads, 2);
      expect(store[accessTokenKey], isNull);
    });
  });
}
