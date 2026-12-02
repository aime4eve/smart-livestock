import 'dart:ui';

import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/dashboard/data/dashboard_api_repository.dart';
import 'package:hkt_livestock_agentic/features/pages/dashboard_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// NIX-202: dashboard metric titles must travel as semantic field keys from
/// the repository and be localized in the presentation layer — no hardcoded
/// user-facing strings in the data layer.
void main() {
  final zh = lookupAppLocalizations(const Locale('zh'));
  final en = lookupAppLocalizations(const Locale('en'));

  test('repository maps flat summary to semantic field keys', () {
    final metrics = dashboardMetricsFromSummary({
      'livestockCount': 51,
      'onlineDeviceCount': 74,
      'activeAlertCount': 6,
      'fenceCount': 5,
      'healthSummary': {'healthy': 46, 'warning': 2, 'critical': 3},
    });

    expect(metrics, hasLength(7));
    expect(
      metrics.map((m) => m.title),
      containsAllInOrder(<String>[
        'livestockCount',
        'onlineDeviceCount',
        'activeAlertCount',
        'fenceCount',
      ]),
    );
    expect(
      metrics.where((m) => m.widgetKey.startsWith('dashboard-metric-health-')).map((m) => m.title),
      containsAll(<String>['healthy', 'warning', 'critical']),
    );
  });

  test('legacy server-driven metrics list passes titles through unchanged', () {
    final metrics = dashboardMetricsFromSummary({
      'metrics': [
        {'key': 1, 'title': 'Server Title', 'value': 3},
      ],
    });

    expect(metrics, hasLength(1));
    expect(metrics.first.title, 'Server Title');
  });

  test('every semantic key resolves to a localized zh label', () {
    final keys = [
      'livestockCount',
      'onlineDeviceCount',
      'activeAlertCount',
      'fenceCount',
      'healthy',
      'warning',
      'critical',
    ];
    for (final key in keys) {
      final metric = DashboardMetric(widgetKey: 'k-$key', title: key, value: '0');
      final label = dashboardMetricTitle(zh, metric);
      // Resolved (not passed through) and non-empty.
      expect(label, isNot(key), reason: 'key $key 未走 arb');
      expect(label, isNotEmpty);
    }
    expect(dashboardMetricTitle(zh, const DashboardMetric(widgetKey: 'a', title: 'livestockCount', value: '0')), '牲畜总数');
    expect(dashboardMetricTitle(zh, const DashboardMetric(widgetKey: 'b', title: 'onlineDeviceCount', value: '0')), '在线设备');
    expect(dashboardMetricTitle(zh, const DashboardMetric(widgetKey: 'c', title: 'activeAlertCount', value: '0')), '活跃告警');
    expect(dashboardMetricTitle(zh, const DashboardMetric(widgetKey: 'd', title: 'fenceCount', value: '0')), '围栏数');
    expect(dashboardMetricTitle(zh, const DashboardMetric(widgetKey: 'e', title: 'healthy', value: '0')), '健康');
    expect(dashboardMetricTitle(zh, const DashboardMetric(widgetKey: 'f', title: 'warning', value: '0')), '关注');
    expect(dashboardMetricTitle(zh, const DashboardMetric(widgetKey: 'g', title: 'critical', value: '0')), '异常');
  });

  test('en labels come from arb too', () {
    const metric = DashboardMetric(widgetKey: 'a', title: 'onlineDeviceCount', value: '0');
    expect(dashboardMetricTitle(en, metric), 'Online Devices');
  });

  test('unknown (server-driven) titles pass through unchanged', () {
    const metric = DashboardMetric(widgetKey: 'x', title: 'Server Title', value: '0');
    expect(dashboardMetricTitle(zh, metric), 'Server Title');
  });
}
