import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_repository.dart';

class CalibrationApiRepository implements CalibrationRepository {
  const CalibrationApiRepository();

  @override
  Future<QualityLayers> loadDeviceQuality(String deviceId) async {
    try {
      final data =
          await ApiClient.instance.farmGet('/devices/$deviceId/quality');
      return QualityLayers.fromJson(data);
    } on NotFoundException {
      // 404 = "设备暂无定位质量数据" (no quality row yet). Under the A7
      // release (lifecycle plan Task 7) unbound devices with a finished
      // session answer 200, so this is genuinely a no-data case — rethrown
      // as the domain signal and degraded to "no data" by the caller, never
      // used to drop a device from a list (Task 15 retired that filter).
      throw DeviceQualityUnavailableException(deviceId);
    }
    // Network/5xx failures propagate: callers degrade to the model baseline.
  }

  @override
  Future<CalibrationSessionDetail> createSession({
    required String deviceId,
    required double anchorLat,
    required double anchorLng,
  }) async {
    // Server (Task 7) replies 201 with the session detail; _interpretBody
    // unwraps the ApiResponse envelope to the DTO map.
    final data = await ApiClient.instance
        .farmPost('/calibration/sessions', body: {
      'deviceId': int.parse(deviceId),
      'anchorLat': anchorLat,
      'anchorLng': anchorLng,
    });
    return CalibrationSessionDetail.fromJson(data);
  }

  @override
  Future<CalibrationSessionDetail> loadSession(String sessionId) async {
    final data =
        await ApiClient.instance.farmGet('/calibration/sessions/$sessionId');
    return CalibrationSessionDetail.fromJson(data);
  }

  @override
  Future<CalibrationSessionDetail> abandonSession(String sessionId) async {
    final data = await ApiClient.instance
        .farmPost('/calibration/sessions/$sessionId/abandon');
    return CalibrationSessionDetail.fromJson(data);
  }

  @override
  Future<CalibrationSessionDetail> finishSession(String sessionId) async {
    // Task 7 backend replies with the terminal DTO (COMPLETED + eP90M once
    // E_static is written back, or INSUFFICIENT on too few frames); 409
    // surfaces as ConflictException when the session already ended.
    final data = await ApiClient.instance
        .farmPost('/calibration/sessions/$sessionId/finish');
    return CalibrationSessionDetail.fromJson(data);
  }

  @override
  Future<void> saveThresholdOverride({
    required String deviceId,
    required double meters,
  }) async {
    // 400 out-of-guardrail arrives as ValidationException carrying the
    // localized error.thresholdOutOfGuardrail message (error_message.dart
    // keeps ApiException messages verbatim for the snackbar).
    await ApiClient.instance
        .farmPut('/devices/$deviceId/threshold-override', body: {
      'meters': meters,
    });
  }

  @override
  Future<void> clearThresholdOverride({required String deviceId}) async {
    await ApiClient.instance
        .farmDelete('/devices/$deviceId/threshold-override');
  }
}
