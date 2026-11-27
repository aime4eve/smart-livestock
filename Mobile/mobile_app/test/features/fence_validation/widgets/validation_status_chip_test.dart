import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/validation_status_chip.dart';

Widget _host(Widget child) => MaterialApp(
  home: Scaffold(body: Center(child: child)),
);

/// Reads the chip's label Text via descendant lookup (no Key required, so
/// several chips with the same status can coexist on one screen).
Text _chipText(WidgetTester tester) {
  final finder = find.descendant(
    of: find.byType(ValidationStatusChip),
    matching: find.byType(Text),
  );
  return tester.widget<Text>(finder);
}

BoxDecoration _chipDecoration(WidgetTester tester) {
  final finder = find.descendant(
    of: find.byType(ValidationStatusChip),
    matching: find.byType(Container),
  );
  return tester.widget<Container>(finder).decoration! as BoxDecoration;
}

void main() {
  group('ValidationChipStatus semantic palette', () {
    const expected = <ValidationChipStatus, Color>{
      ValidationChipStatus.validating: AppColors.primary,
      ValidationChipStatus.passed: AppColors.success,
      ValidationChipStatus.failed: AppColors.danger,
      ValidationChipStatus.insufficient: AppColors.warning,
      ValidationChipStatus.forced: AppColors.info,
    };

    for (final status in ValidationChipStatus.values) {
      test('${status.name} maps to its semantic AppColors hue', () {
        expect(status.color, expected[status]);
      });
    }
  });

  group('ValidationStatusChip', () {
    // (status, Chinese placeholder label, foreground, background)
    const cases = <(ValidationChipStatus, String, Color, Color)>[
      (
        ValidationChipStatus.validating,
        '验证中',
        AppColors.primaryDark,
        AppColors.primarySoft,
      ),
      (
        ValidationChipStatus.passed,
        '通过',
        AppColors.successStrong,
        AppColors.successSoft,
      ),
      (
        ValidationChipStatus.failed,
        '未通过',
        AppColors.dangerStrong,
        AppColors.dangerSoft,
      ),
      (
        ValidationChipStatus.insufficient,
        '样本不足',
        AppColors.warningStrong,
        AppColors.warningSoft,
      ),
      (
        ValidationChipStatus.forced,
        '强制开验',
        AppColors.infoStrong,
        AppColors.infoSoft,
      ),
    ];

    for (final (status, label, foreground, background) in cases) {
      testWidgets('renders ${status.name} with label and palette', (
        tester,
      ) async {
        await tester.pumpWidget(_host(ValidationStatusChip(status: status)));

        final text = _chipText(tester);
        expect(text.data, label);
        expect(text.style?.color, foreground);
        expect(_chipDecoration(tester).color, background);
      });
    }

    testWidgets('supports a caller-supplied label', (tester) async {
      await tester.pumpWidget(
        _host(
          const ValidationStatusChip(
            status: ValidationChipStatus.validating,
            label: '验证中 · 7/10',
          ),
        ),
      );

      expect(_chipText(tester).data, '验证中 · 7/10');
    });

    testWidgets('multiple same-status chips do not clash', (tester) async {
      await tester.pumpWidget(
        _host(
          const Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              ValidationStatusChip(status: ValidationChipStatus.failed),
              SizedBox(height: 4),
              ValidationStatusChip(status: ValidationChipStatus.failed),
            ],
          ),
        ),
      );

      expect(find.byType(ValidationStatusChip), findsNWidgets(2));
      expect(find.text('未通过'), findsNWidgets(2));
    });
  });
}
