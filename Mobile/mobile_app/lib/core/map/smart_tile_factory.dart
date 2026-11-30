import 'package:flutter/foundation.dart';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/database/app_database_provider.dart';
import 'package:hkt_livestock_agentic/core/map/coord_transform.dart';
import 'package:hkt_livestock_agentic/core/map/map_config.dart';
import 'package:hkt_livestock_agentic/core/map/mbtiles_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_provider.dart';
import 'package:hkt_livestock_agentic/core/map/tile_source_resolver.dart';
import 'package:hkt_livestock_agentic/core/timezone/time_zone_controller.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';

/// Datum decision for the online tile source (rulings 2026-10-12 / 2026-11-28):
/// 1. A farm's explicit timezone declares its datum (China zone → GCJ/高德,
///    else WGS-84/OSM);
/// 2. Coordinate guard: registered farm coordinates outside GCJ coverage
///    force OSM — one-way only. GCJ-02 is a geographic coverage, not a
///    time-zone property; an overseas farm with no explicit timezone viewed
///    from a China-zone device would otherwise land its WGS-84 data on
///    blank/unreliable 高德 tiles. Coordinates inside coverage never force
///    高德 — the timezone declaration still rules there;
/// 3. Otherwise fall back to the user/device heuristic.
bool resolveUseChinaTileSource({
  required String? farmTimezone,
  required double? farmLatitude,
  required double? farmLongitude,
  required bool userDeviceUseChina,
}) {
  final outsideGcj = farmLatitude != null &&
      farmLongitude != null &&
      CoordTransform.isOutsideGcjCoverage(farmLatitude, farmLongitude);
  if (outsideGcj) return false;
  final farmVerdict = farmTimezoneTileDatumIsChina(farmTimezone);
  return farmVerdict ?? userDeviceUseChina;
}

/// Builds the app-wide [SmartTileProvider] from explicit inputs.
///
/// The online tile source is fixed by the client time zone: China
/// (北京/上海时区, [useChinaTileSource]) → 高德 (GCJ-02), otherwise OSM
/// (WGS-84). No cross-source switching; the connectivity probe only decides
/// when to fall back to the self-hosted tileserver ([serverTileUrl]).
Future<SmartTileProvider> buildSmartTileProvider({
  required List<MBTilesTileProvider> mbtilesProviders,
  required bool useChinaTileSource,
  Future<List<TileSource>> Function()? resolveTileSources,
  VoidCallback? onSourceChanged,
}) async {
  // Server-side offline fallback (best effort, never blocks map init).
  String? serverTileUrl;
  if (resolveTileSources != null) {
    try {
      final sources =
          await resolveTileSources().timeout(const Duration(seconds: 5));
      serverTileUrl = sources.isEmpty ? null : sources.first.tileUrl;
    } catch (_) {}
  }

  final provider = await SmartTileProvider.create(
    mbtilesProviders: mbtilesProviders,
    onlineUrl:
        useChinaTileSource ? MapConfig.chinaFallbackUrl : MapConfig.overseasFallbackUrl,
    onlineIsGcj02: useChinaTileSource,
    serverTileUrl: serverTileUrl,
    onSourceChanged: onSourceChanged,
  );

  provider.probeConnectivity();
  provider.startConnectivityMonitor();
  return provider;
}

/// Test seam: when non-null, [loadSmartTileProvider] hands this instance
/// back instead of building one — skipping the ref reads and the
/// connectivity probe (no timers, no HTTP) so widget tests can force the
/// 高德/OSM/offline states deterministically (NIX-237).
@visibleForTesting
SmartTileProvider? debugTileProviderOverride;

/// Widget-side adapter: collects local state and delegates to
/// [buildSmartTileProvider].
Future<SmartTileProvider> loadSmartTileProvider(
  WidgetRef ref, {
  VoidCallback? onSourceChanged,
}) async {
  final override = debugTileProviderOverride;
  if (override != null) return override;

  // Locally available mbtiles (user-downloaded regions only).
  final mbtilesProviders = <MBTilesTileProvider>[];
  if (!kIsWeb) {
    final mgr = ref.read(offlineTileManagerProvider);
    for (final path in mgr.getLocalMbtilesFiles()) {
      try {
        mbtilesProviders.add(MBTilesTileProvider.open(path));
      } catch (_) {}
    }
  }

    // Tile source follows the farm's country (rulings 2026-10-12 / 2026-11-28,
    // see [resolveUseChinaTileSource]). Matches strictly by activeFarmId —
    // no match means "no farm", same as before the coordinate guard.
    final switcher = ref.read(farmSwitcherControllerProvider);
    final activeFarmList = switcher.farms
        .where((f) => f.id == switcher.activeFarmId)
        .toList();
    final activeFarm = activeFarmList.isEmpty ? null : activeFarmList.first;
    final useChina = resolveUseChinaTileSource(
      farmTimezone: activeFarm?.timezone,
      farmLatitude: activeFarm?.latitude,
      farmLongitude: activeFarm?.longitude,
      userDeviceUseChina: ref
          .read(timeZoneControllerProvider.notifier)
          .useChinaTileSource,
    );

  return buildSmartTileProvider(
    mbtilesProviders: mbtilesProviders,
    useChinaTileSource: useChina,
    resolveTileSources: ApiClient.instance.activeFarmId == null
        ? null
        : () => ref.read(tileSourceResolverProvider).resolve(),
    onSourceChanged: onSourceChanged,
  );
}
