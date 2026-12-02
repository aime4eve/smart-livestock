import 'dart:ui';

import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/domain/b2b_repository.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_dashboard_page.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// NIX-202: a tenant without farm-bound devices reports a null online rate
/// (unknown), and the UI renders N/A — never a fake 0%.
void main() {
  final zh = lookupAppLocalizations(const Locale('zh'));
  final en = lookupAppLocalizations(const Locale('en'));

  test('deviceOnlineRate defaults to null (unknown, not zero)', () {
    const data = B2bDashboardData();

    expect(data.deviceOnlineRate, isNull);
  });

  test('null rate renders N/A in zh and en', () {
    expect(b2bDeviceOnlineRateText(zh, null), '暂无');
    expect(b2bDeviceOnlineRateText(en, null), 'N/A');
  });

  test('non-null rate renders percentage', () {
    expect(b2bDeviceOnlineRateText(zh, 0.5), '50%');
    expect(b2bDeviceOnlineRateText(zh, 0.0), '0%');
    expect(b2bDeviceOnlineRateText(zh, 0.129), '13%');
  });
}
