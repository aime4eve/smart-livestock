import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/database/app_database.dart';
import 'package:hkt_livestock_agentic/features/offline_fences/data/fence_sync_service.dart';

/// Only farmDelete is hit on the deletion-replay path; `extends Fake`
/// keeps the rest of ApiClient untouched.
class _FakeApiClient extends Fake implements ApiClient {
  final deletedPaths = <String>[];
  @override
  Future<void> farmDelete(String suffix, {String? farmId}) async {
    deletedPaths.add(suffix);
  }
}

/// GitLab #55: when the offline sync service replays a pending local
/// deletion to the server, it must also drop the fence from the global
/// in-memory fence cache (via the injected callback), not only from the
/// SQLite offline cache.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  late Directory tempDir;
  late AppDatabase db;

  setUp(() async {
    tempDir = Directory.systemTemp.createTempSync('fence-sync-delete-test');
    const MethodChannel('plugins.flutter.io/path_provider')
        .setMockMethodCallHandler((call) async {
      if (call.method == 'getApplicationSupportDirectory') {
        return tempDir.path;
      }
      return null;
    });
    db = await AppDatabase.createAsync();
  });

  tearDown(() {
    const MethodChannel('plugins.flutter.io/path_provider')
        .setMockMethodCallHandler(null);
    db.dispose();
    tempDir.deleteSync(recursive: true);
  });

  test(
      'replaying a local deletion notifies the global cache and clears the row',
      () async {
    // Pending local deletion for remote fence 42 (unsynced, delete-flagged).
    db.insertCachedFence(
      remoteId: 42,
      farmId: 1,
      name: 'Zone A',
      vertices: '[]',
      synced: false,
      localDeleteFlag: true,
    );
    // A synced, untouched row that the replay must not affect.
    db.insertCachedFence(
      remoteId: 43,
      farmId: 1,
      name: 'Zone B',
      vertices: '[]',
      synced: true,
    );

    final api = _FakeApiClient();
    final deletedFromCache = <String>[];
    final service = FenceSyncService(
      db,
      api,
      onFenceDeleted: deletedFromCache.add,
    );

    await service.pushUnsyncedFences(1);

    // The server deletion was replayed exactly once, for fence 42.
    expect(api.deletedPaths, ['/fences/42']);
    // The global fence cache was told to drop fence id '42'.
    expect(deletedFromCache, ['42']);
    // The offline cache row is gone; the unrelated synced row survives.
    expect(db.getUnsyncedFences(), isEmpty);
    expect(db.getCachedFenceByRemoteId(42), isNull);
    expect(db.getCachedFenceByRemoteId(43), isNotNull);
  });
}
