import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_repository.dart';

class CalibrationApiRepository implements CalibrationRepository {
  const CalibrationApiRepository();

  @override
  Future<QualityLayers?> loadDeviceQuality(String deviceId) async {
    try {
      final data =
          await ApiClient.instance.farmGet('/devices/$deviceId/quality');
      return QualityLayers.fromJson(data);
    } on NotFoundException {
      // No quality row yet (device never recomputed) — the overview row
      // degrades to the model baseline instead of failing the whole list.
      return null;
    }
  }
}
