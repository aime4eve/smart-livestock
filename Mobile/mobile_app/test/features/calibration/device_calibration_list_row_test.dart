import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/utils/app_time.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/device_calibration_list_row.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Expected zh copy from lib/l10n/app_zh.arb (single source of truth for UI
// wording): calibrationExpiryHint / calibrationExpiredHint (E-lifecycle
// customer-facing docs, 2026-12-22).
const _expiredHintText =
    '标定已过期，当前使用自动估算的误差值（精度可能低于标定值）。建议重新标定以恢复精度。';

/// UTC ISO `daysAgo` days before the test run — mirrors how the backend
/// stamps `lastSessionAt` (UTC ISO with Z, parseApiTime rendering).
String _isoDaysAgo(int days) =>
    DateTime.now().toUtc().subtract(Duration(days: days)).toIso8601String();

DeviceItem _tracker(
  String id, {
  String? calibrationStatus,
  String? lastSessionAt,
  bool hasActiveSession = false,
}) =>
    DeviceItem(
      id: id,
      name: 'DEV-$id',
      type: DeviceType.gps,
      status: DeviceStatus.online,
      boundLivestockCode: '',
      devEui: '00956906000001',
      calibrationStatus: calibrationStatus,
      lastSessionAt: lastSessionAt,
      hasActiveSession: hasActiveSession,
    );

Widget _host(DeviceCalibrationRow row) => MaterialApp(
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      home: Scaffold(
        body: DeviceCalibrationListRow(row: row),
      ),
    );

void main() {
  testWidgets('VALID with a fresh session renders no expiry hint',
      (tester) async {
    final row = DeviceCalibrationRow(
      device: _tracker(
        '1',
        calibrationStatus: 'VALID',
        lastSessionAt: _isoDaysAgo(3), // 27 validity days left
      ),
    );
    await tester.pumpWidget(_host(row));

    expect(find.byKey(const Key('calibration-row-hint-1')), findsNothing);
    // Plain history subtitle, no recalibration pointer.
    expect(find.textContaining('上次标定'), findsOneWidget);
    expect(find.textContaining('建议重新标定'), findsNothing);
  });

  testWidgets('VALID inside the final week renders the amber expiry hint',
      (tester) async {
    final row = DeviceCalibrationRow(
      device: _tracker(
        '2',
        calibrationStatus: 'VALID',
        lastSessionAt: _isoDaysAgo(24), // 6 validity days left (< 7)
      ),
    );
    await tester.pumpWidget(_host(row));

    final hintFinder = find.byKey(const Key('calibration-row-hint-2'));
    expect(hintFinder, findsOneWidget);
    // Countdown copy carries the expiry day (same parse+format path as the
    // widget, so the assertion holds in any test-run timezone).
    final expectedDate =
        formatYmd(row.expiresAt!);
    expect(find.textContaining('上次标定将于 $expectedDate 过期'), findsOneWidget);
    final hint = tester.widget<Text>(hintFinder);
    expect(hint.style?.color, AppColors.calibrationAmber);
  });

  testWidgets('EXPIRED renders the red expired hint with the restored copy',
      (tester) async {
    final row = DeviceCalibrationRow(
      device: _tracker(
        '3',
        calibrationStatus: 'EXPIRED',
        lastSessionAt: _isoDaysAgo(40), // outside the 30-day window
      ),
    );
    await tester.pumpWidget(_host(row));

    final hintFinder = find.byKey(const Key('calibration-row-hint-3'));
    expect(hintFinder, findsOneWidget);
    expect(find.text(_expiredHintText), findsOneWidget);
    final hint = tester.widget<Text>(hintFinder);
    expect(hint.style?.color, AppColors.calibrationDanger);
    // The full hint line replaces the short subtitle pointer on EXPIRED rows
    // — the guidance must not render twice on one row.
    expect(find.textContaining('· 建议重新标定'), findsNothing);
  });

  testWidgets('INVALIDATED keeps the short subtitle pointer and no hint line',
      (tester) async {
    final row = DeviceCalibrationRow(
      device: _tracker(
        '4',
        calibrationStatus: 'INVALIDATED',
        lastSessionAt: _isoDaysAgo(2),
      ),
    );
    await tester.pumpWidget(_host(row));

    expect(find.byKey(const Key('calibration-row-hint-4')), findsNothing);
    expect(find.textContaining('· 建议重新标定'), findsOneWidget);
  });

  testWidgets('TODO #28: hasActiveSession renders the amber session-active '
      'badge above the lifecycle badge', (tester) async {
    final row = DeviceCalibrationRow(
      device: _tracker(
        '5',
        calibrationStatus: 'MISSING',
        hasActiveSession: true,
      ),
    );
    await tester.pumpWidget(_host(row));

    // Amber pill with the picker-reused copy, keyed per device id.
    expect(find.byKey(const Key('calibration-row-session-active-5')),
        findsOneWidget);
    expect(find.text('会话进行中'), findsOneWidget);
    // Copy lives in the zh arb — the single wording source (ruling
    // 2026-11-30): no hardcoded string drift.
    expect(find.byKey(const Key('calibration-badge-missing')), findsOneWidget);
  });

  testWidgets('TODO #28: session-less rows render no session-active badge',
      (tester) async {
    final row = DeviceCalibrationRow(
      device: _tracker('6', calibrationStatus: 'VALID'),
    );
    await tester.pumpWidget(_host(row));

    expect(find.byKey(const Key('calibration-row-session-active-6')),
        findsNothing);
    expect(find.text('会话进行中'), findsNothing);
  });

  test('isExpiringSoon boundaries track the 7-day lead window', () {
    final now = DateTime.now();
    DeviceCalibrationRow rowWith(String status, int daysLeft) =>
        DeviceCalibrationRow(
          device: _tracker(
            '9',
            calibrationStatus: status,
            lastSessionAt: now
                .toUtc()
                .subtract(Duration(days: 30 - daysLeft))
                .toIso8601String(),
          ),
        );

    // Only VALID warns, and only strictly inside the 7-day lead window.
    expect(rowWith('VALID', 8).isExpiringSoon(now: now), isFalse);
    expect(rowWith('VALID', 7).isExpiringSoon(now: now), isFalse);
    expect(rowWith('VALID', 6).isExpiringSoon(now: now), isTrue);
    expect(rowWith('VALID', 1).isExpiringSoon(now: now), isTrue);
    expect(rowWith('EXPIRED', 1).isExpiringSoon(now: now), isFalse);
    expect(rowWith('INVALIDATED', 6).isExpiringSoon(now: now), isFalse);
    // Session-less VALID rows cannot warn (nothing to count down).
    expect(
      DeviceCalibrationRow(
        device: _tracker('10', calibrationStatus: 'VALID'),
      ).isExpiringSoon(now: now),
      isFalse,
    );
  });

  test('expiresAt adds the 30-day backend validity window to the session end',
      () {
    final iso =
        DateTime.now().toUtc().subtract(const Duration(days: 1)).toIso8601String();
    final row = DeviceCalibrationRow(
      device: _tracker('11', calibrationStatus: 'VALID', lastSessionAt: iso),
    );
    // Compare against the same parseApiTime shift the model uses, so the
    // assertion is independent of the test-run timezone offset.
    final parsed = parseApiTime(iso)!;
    expect(
      row.expiresAt!.difference(parsed),
      const Duration(days: kCalibrationValidityDays),
    );
  });
}
