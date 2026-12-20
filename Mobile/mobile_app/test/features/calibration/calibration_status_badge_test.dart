import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_status_badge.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Expected zh copy from lib/l10n/app_zh.arb (single source of truth for UI
// wording): calibrationStatusValid/Expired/Invalidated/Missing.
const _validText = '标定有效';
const _expiredText = '标定已过期';
const _invalidatedText = '标定已失效';
const _missingText = '未标定';

Widget _buildApp(String status) => MaterialApp(
  locale: const Locale('zh'),
  localizationsDelegates: AppLocalizations.localizationsDelegates,
  supportedLocales: AppLocalizations.supportedLocales,
  home: Scaffold(
    body: Center(child: CalibrationStatusBadge(status: status)),
  ),
);

void main() {
  testWidgets('VALID renders the green badge', (tester) async {
    await tester.pumpWidget(_buildApp('VALID'));
    expect(find.byKey(const Key('calibration-badge-valid')), findsOneWidget);
    expect(find.text(_validText), findsOneWidget);
  });

  testWidgets('EXPIRED renders the amber badge', (tester) async {
    await tester.pumpWidget(_buildApp('EXPIRED'));
    expect(find.byKey(const Key('calibration-badge-expired')), findsOneWidget);
    expect(find.text(_expiredText), findsOneWidget);
  });

  testWidgets('INVALIDATED renders the red badge', (tester) async {
    await tester.pumpWidget(_buildApp('INVALIDATED'));
    expect(
      find.byKey(const Key('calibration-badge-invalidated')),
      findsOneWidget,
    );
    expect(find.text(_invalidatedText), findsOneWidget);
  });

  testWidgets('MISSING renders the gray badge', (tester) async {
    await tester.pumpWidget(_buildApp('MISSING'));
    expect(find.byKey(const Key('calibration-badge-missing')), findsOneWidget);
    expect(find.text(_missingText), findsOneWidget);
  });

  testWidgets('a lowercase enum name parses leniently', (tester) async {
    await tester.pumpWidget(_buildApp('valid'));
    expect(find.byKey(const Key('calibration-badge-valid')), findsOneWidget);
  });

  testWidgets('an unknown enum name renders nothing', (tester) async {
    await tester.pumpWidget(_buildApp('FUTURE_STATE'));
    expect(
      find.byWidgetPredicate((w) => w.key != null && w.key.toString().contains('calibration-badge')),
      findsNothing,
    );
    expect(find.text(_validText), findsNothing);
  });

  test('parser maps every backend enum value', () {
    expect(deviceCalibrationStatusFromApi('VALID'),
        DeviceCalibrationStatus.valid);
    expect(deviceCalibrationStatusFromApi('EXPIRED'),
        DeviceCalibrationStatus.expired);
    expect(deviceCalibrationStatusFromApi('INVALIDATED'),
        DeviceCalibrationStatus.invalidated);
    expect(deviceCalibrationStatusFromApi('MISSING'),
        DeviceCalibrationStatus.missing);
    expect(deviceCalibrationStatusFromApi(null), isNull);
    expect(deviceCalibrationStatusFromApi(''), isNull);
    expect(deviceCalibrationStatusFromApi('NOPE'), isNull);
  });
}
