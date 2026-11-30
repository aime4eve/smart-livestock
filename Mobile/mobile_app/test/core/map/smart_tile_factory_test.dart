import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/map/map_config.dart';
import 'package:hkt_livestock_agentic/core/map/smart_tile_factory.dart';
import 'package:hkt_livestock_agentic/core/map/tile_source_resolver.dart';

TileSource _src(String url) => TileSource(sourceName: 'server', tileUrl: url);

void main() {
  group('resolveUseChinaTileSource — datum decision (2026-10-12/11-28)', () {
    test('长沙牧场无时区 → 回退用户/设备启发式', () {
      // farm 1 实况（test 库 timezone 为空）
      expect(
        resolveUseChinaTileSource(
          farmTimezone: null,
          farmLatitude: 28.229,
          farmLongitude: 112.938,
          userDeviceUseChina: true,
        ),
        isTrue,
      );
      expect(
        resolveUseChinaTileSource(
          farmTimezone: null,
          farmLatitude: 28.229,
          farmLongitude: 112.938,
          userDeviceUseChina: false,
        ),
        isFalse,
      );
    });

    test('海外牧场无时区 + 中国设备判 China → 坐标兜底强制 OSM（farm 2 场景）', () {
      expect(
        resolveUseChinaTileSource(
          farmTimezone: null,
          farmLatitude: -34.9203,
          farmLongitude: -57.9696,
          userDeviceUseChina: true,
        ),
        isFalse,
      );
    });

    test('牧场时区显式声明 → 不受用户设置影响', () {
      expect(
        resolveUseChinaTileSource(
          farmTimezone: 'Australia/Sydney',
          farmLatitude: -37.8136,
          farmLongitude: 144.9631,
          userDeviceUseChina: true,
        ),
        isFalse,
      );
      expect(
        resolveUseChinaTileSource(
          farmTimezone: 'Asia/Shanghai',
          farmLatitude: 28.229,
          farmLongitude: 112.938,
          userDeviceUseChina: false,
        ),
        isTrue,
      );
    });

    test('坐标在覆盖外时单向强制 OSM，即使时区误设为中国时区', () {
      expect(
        resolveUseChinaTileSource(
          farmTimezone: 'Asia/Shanghai',
          farmLatitude: -37.8136,
          farmLongitude: 144.9631,
          userDeviceUseChina: false,
        ),
        isFalse,
      );
    });

    test('未登记坐标的牧场 → 纯时区/启发式判定（兜底不生效）', () {
      expect(
        resolveUseChinaTileSource(
          farmTimezone: null,
          farmLatitude: null,
          farmLongitude: null,
          userDeviceUseChina: true,
        ),
        isTrue,
      );
    });
  });

  group('buildSmartTileProvider — tile source by client time zone', () {
    test('China time zone → single 高德 source with GCJ-02 transform', () async {
      final provider = await buildSmartTileProvider(
        mbtilesProviders: const [],
        useChinaTileSource: true,
      );
      expect(provider.onlineUrl, MapConfig.chinaFallbackUrl);
      expect(provider.shouldTransformCoordinates(), isTrue);
      expect(provider.activeSourceName, '高德');
      provider.dispose();
    });

    test('non-China time zone → single OSM source, no transform', () async {
      final provider = await buildSmartTileProvider(
        mbtilesProviders: const [],
        useChinaTileSource: false,
      );
      expect(provider.onlineUrl, MapConfig.overseasFallbackUrl);
      expect(provider.shouldTransformCoordinates(), isFalse);
      expect(provider.activeSourceName, 'OSM');
      provider.dispose();
    });

    test('tile-source resolve failure never blocks provider creation',
        () async {
      final provider = await buildSmartTileProvider(
        mbtilesProviders: const [],
        useChinaTileSource: true,
        resolveTileSources: () async {
          await Future<void>.delayed(const Duration(seconds: 30));
          return [_src('http://server/{z}/{x}/{y}.png')];
        },
      );
      // resolve() is slow (>5s timeout) → serverTileUrl stays null, provider
      // is still created and online-capable.
      expect(provider.isOnline, isTrue);
      provider.dispose();
    }, timeout: const Timeout(Duration(seconds: 30)));

    test('offline probe falls back to server tiles when online unreachable',
        () async {
      final provider = await buildSmartTileProvider(
        mbtilesProviders: const [],
        useChinaTileSource: true,
        resolveTileSources: () async => [_src('http://server/{z}/{x}/{y}.png')],
      );
      provider.simulateOffline();
      expect(provider.shouldTransformCoordinates(), isFalse);
      expect(provider.activeSourceName, 'Server');
      provider.dispose();
    });
  });
}
