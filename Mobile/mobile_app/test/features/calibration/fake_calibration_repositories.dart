import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';

/// Configurable quality payload per device id for overview tests.
class FakeCalibrationRepository implements CalibrationRepository {
  FakeCalibrationRepository({
    this.qualityByDevice = const {},
    Set<String>? failFor,
  }) : failFor = failFor ?? <String>{};

  final Map<String, Map<String, dynamic>> qualityByDevice;

  /// Device ids whose quality fetch throws — exercises the per-row degrade.
  final Set<String> failFor;
  int loadCallCount = 0;

  @override
  Future<QualityLayers?> loadDeviceQuality(String deviceId) async {
    loadCallCount++;
    if (failFor.contains(deviceId)) throw Exception('quality fetch failed');
    final raw = qualityByDevice[deviceId];
    return raw == null ? null : QualityLayers.fromJson(raw);
  }
}

/// Fake devices source: returns GPS trackers for the overview list.
class FakeDevicesRepository implements DevicesRepository {
  FakeDevicesRepository({this.devices = const [], this.throwOnLoad = false});

  List<DeviceItem> devices;

  /// When true, [loadDevices] throws — exercises the overview error state.
  bool throwOnLoad;
  int loadCallCount = 0;

  @override
  Future<DevicesListData> loadDevices({
    int page = 1,
    int pageSize = 20,
    String? keyword,
    bool? unboundOnly,
  }) async {
    loadCallCount++;
    if (throwOnLoad) throw Exception('devices load failed');
    return DevicesListData(
      items: devices,
      total: devices.length,
      page: page,
      pageSize: pageSize,
    );
  }

  @override
  Future<DeviceItem> loadDetail(String id) async => devices.first;

  @override
  Future<DeviceGpsQuality?> loadGpsQuality(String id) async => null;

  @override
  Future<List<StationaryCandidate>> loadStationaryCandidates() async =>
      const [];

  @override
  Future<void> submitStationaryFeedback({
    required String deviceId,
    required String windowStart,
    required String windowEnd,
    required String verdict,
  }) async {}

  @override
  Future<DeviceItem> create(Map<String, dynamic> body) async => devices.first;

  @override
  Future<DeviceItem> update(String id, Map<String, dynamic> body) async =>
      devices.first;

  @override
  Future<void> activate(String id) async {}

  @override
  Future<void> decommission(String id) async {}

  @override
  Future<void> delete(String id) async {}

  @override
  Future<List<DeviceLicense>> loadLicenses() async => const [];

  @override
  Future<List<Installation>> loadInstallations(
          {int? pageSize, String? livestockId}) async =>
      const [];

  @override
  Future<void> uninstall(String installationId) async {}

  @override
  Future<List<GpsPoint>> loadLatestGps() async => const [];

  @override
  Future<List<GpsPoint>> loadGpsHistory(String livestockId) async => const [];

  @override
  Future<Map<String, dynamic>> loadDeviceHealth(String deviceId) async => {};

  @override
  Future<TbDevicePreflight> preflightTbDevice(String eui) async {
    throw UnimplementedError();
  }

  @override
  Future<TbDeviceProvisionResult> provisionTbDevice({
    required String eui,
    String? deviceCode,
    String? deviceType,
    String? livestockId,
  }) async {
    throw UnimplementedError();
  }
}

/// GPS tracker with the given id/EUI tail for list fixtures.
DeviceItem makeTracker(String id, String eui) => DeviceItem(
      id: id,
      name: 'DEV-$id',
      type: DeviceType.gps,
      status: DeviceStatus.online,
      boundLivestockCode: '',
      devEui: eui,
    );
