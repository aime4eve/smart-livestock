import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/dashboard/domain/dashboard_repository.dart';

class DashboardApiRepository implements DashboardRepository {
  const DashboardApiRepository();

  @override
  Future<DashboardViewData> load() async {
    final data = await ApiClient.instance.farmGet('/dashboard/summary');
    return DashboardViewData(metrics: dashboardMetricsFromSummary(data));
  }
}

/// Summary payload → stat tiles. Titles are semantic field keys —
/// the presentation layer resolves localized labels via l10n (NIX-202:
/// the data layer must not hardcode user-facing strings). The legacy
/// server-driven `metrics` list passes its titles through unchanged.
List<DashboardMetric> dashboardMetricsFromSummary(Map<String, dynamic> data) {
  final metricsRaw = data['metrics'];
  if (metricsRaw is List) {
    return metricsRaw.whereType<Map<String, dynamic>>().map((m) {
      final key = m['key'];
      return DashboardMetric(
        widgetKey: 'dashboard-metric-${key is int ? key : key ?? ''}',
        title: m['title'] as String? ?? '',
        value: m['value']?.toString() ?? '',
      );
    }).toList();
  }

  // Flat Spring Boot format
  const entries = <String>{
    'livestockCount',
    'onlineDeviceCount',
    'activeAlertCount',
    'fenceCount',
  };
  final metrics = <DashboardMetric>[];
  for (final key in entries) {
    final raw = data[key];
    if (raw != null) {
      metrics.add(DashboardMetric(
        widgetKey: 'dashboard-metric-$key',
        title: key,
        value: raw.toString(),
      ));
    }
  }
  final health = data['healthSummary'] as Map<String, dynamic>?;
  if (health != null) {
    for (final key in ['healthy', 'warning', 'critical']) {
      final raw = health[key];
      if (raw != null) {
        metrics.add(DashboardMetric(
          widgetKey: 'dashboard-metric-health-$key',
          title: key,
          value: raw.toString(),
        ));
      }
    }
  }
  return metrics;
}
