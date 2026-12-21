import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/livestock_map_marker.dart';

void main() {
  group('livestockHealthColor', () {
    test('NORMAL returns success green', () {
      expect(livestockHealthColor('NORMAL', ''), AppColors.success);
    });

    test('WARNING + FEVER returns danger red', () {
      expect(livestockHealthColor('WARNING', 'FEVER'), AppColors.danger);
    });

    test('CRITICAL + FEVER returns danger red', () {
      expect(livestockHealthColor('CRITICAL', 'FEVER'), AppColors.danger);
    });

    test('WARNING + DIGESTIVE returns warning orange', () {
      expect(livestockHealthColor('WARNING', 'DIGESTIVE'), AppColors.warning);
    });

    test('CRITICAL + DIGESTIVE returns warning orange', () {
      expect(livestockHealthColor('CRITICAL', 'DIGESTIVE'), AppColors.warning);
    });

    test('WARNING + ESTRUS returns estrus pink', () {
      expect(livestockHealthColor('WARNING', 'ESTRUS'), AppColors.estrus);
    });

    test('WATCH + CALVING_WARNING returns warning orange, not danger', () {
      // Signal sync emits WATCH + raw alert type for WARNING-level tickets.
      expect(
        livestockHealthColor('WATCH', 'CALVING_WARNING'),
        AppColors.warning,
      );
    });

    test('WARNING + EPIDEMIC returns info blue', () {
      expect(livestockHealthColor('WARNING', 'EPIDEMIC'), AppColors.info);
    });

    test('abnormal with unknown alert type returns danger', () {
      expect(
        livestockHealthColor('WARNING', 'SOMETHING_ELSE'),
        AppColors.danger,
      );
    });

    test('abnormal with empty alert returns danger', () {
      expect(livestockHealthColor('CRITICAL', ''), AppColors.danger);
    });

    test('return home does not turn a normal marker red', () {
      expect(livestockHealthColor('NORMAL', 'RETURN_HOME'), AppColors.success);
    });

    test('normal wins over unknown alert type', () {
      // Device/fence alerts left the health channel upstream; a NORMAL
      // status must stay green no matter what raw type leaks in.
      expect(
        livestockHealthColor('NORMAL', 'SOMETHING_ELSE'),
        AppColors.success,
      );
    });

    test('WATCH without a clinical alert returns warning orange', () {
      // Bare WATCH (metric-level watch or empty alert list) must not fall
      // through to the danger default.
      expect(livestockHealthColor('WATCH', ''), AppColors.warning);
    });

    test('WATCH with device-only alert type returns warning orange', () {
      // Regression guard: device alerts must never render the marker red.
      expect(
        livestockHealthColor('WATCH', 'DEVICE_OFFLINE'),
        AppColors.warning,
      );
      expect(
        livestockHealthColor('WATCH', 'LINK_QUALITY'),
        AppColors.warning,
      );
    });
  });

  group('LivestockMapMarker widget', () {
    test('position freshness controls marker opacity', () {
      expect(livestockPositionOpacity('FRESH'), 1.0);
      expect(livestockPositionOpacity('DELAYED'), 0.75);
      expect(livestockPositionOpacity('STALE'), 0.45);
      expect(livestockPositionOpacity('MISSING'), 1.0);
    });

    testWidgets('renders livestock code label', (tester) async {
      await tester.pumpWidget(
        const MaterialApp(
          home: Scaffold(
            body: LivestockMapMarker(
              livestockCode: 'SL-2024-001',
              healthStatus: 'NORMAL',
              primaryAlert: '',
              fenceStatus: 'SAFE',
              aiStatus: 'NONE',
              presenceStatus: 'NORMAL',
            ),
          ),
        ),
      );
      expect(find.text('001'), findsOneWidget);
    });

    testWidgets('handles empty code gracefully', (tester) async {
      await tester.pumpWidget(
        const MaterialApp(
          home: Scaffold(
            body: LivestockMapMarker(
              livestockCode: '',
              healthStatus: 'NORMAL',
              primaryAlert: '',
              fenceStatus: 'SAFE',
              aiStatus: 'OBSERVE',
              presenceStatus: 'RETURN_HOME',
            ),
          ),
        ),
      );
      expect(find.text('?'), findsOneWidget);
    });
  });
}
