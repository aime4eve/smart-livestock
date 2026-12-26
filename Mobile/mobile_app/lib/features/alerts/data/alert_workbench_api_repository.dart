import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench.dart';
import 'package:hkt_livestock_agentic/features/alerts/domain/alert_workbench_repository.dart';

class AlertWorkbenchApiRepository implements AlertWorkbenchRepository {
  const AlertWorkbenchApiRepository();

  @override
  Future<AlertWorkbenchData> load({
    String bucket = 'all',
    Set<String> asset = const {'all'},
    String? fenceId,
    String? types,
    int page = 1,
    int pageSize = 50,
  }) async {
    final assets = asset.isEmpty ? 'all' : asset.join(',');
    var path = '/alerts/workbench'
        '?bucket=${Uri.encodeQueryComponent(bucket)}'
        '&asset=${Uri.encodeQueryComponent(assets)}'
        '&page=$page&pageSize=$pageSize';
    if (fenceId != null && fenceId.isNotEmpty) {
      path += '&fenceId=${Uri.encodeQueryComponent(fenceId)}';
    }
    // Type filter (plan T10): forward the raw comma-separated string
    // URL-encoded; the server splits on commas case-insensitively.
    if (types != null && types.isNotEmpty) {
      path += '&types=${Uri.encodeQueryComponent(types)}';
    }
    final data = await ApiClient.instance.farmGet(path);
    return AlertWorkbenchJson.fromMap(data);
  }
}
