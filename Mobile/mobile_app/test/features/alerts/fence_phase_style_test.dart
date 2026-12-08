import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/widgets/fence_phase_style.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations_en.dart';

void main() {
  group('FencePhaseStyle.color', () {
    test('a WARNING far alert is amber, not the critical red', () {
      expect(FencePhaseStyle.color('FAR', 'WARNING'), AppColors.warningStrong);
    });

    test('a CRITICAL far alert is red', () {
      expect(FencePhaseStyle.color('FAR', 'CRITICAL'), AppColors.danger);
    });

    test('approaching is amber and just-left is dark amber', () {
      expect(FencePhaseStyle.color('APPROACHING', 'WARNING'), AppColors.warning);
      expect(FencePhaseStyle.color('JUST_LEFT', 'WARNING'), AppColors.warningStrong);
    });
  });

  group('FencePhaseStyle.distanceLabel', () {
    final l10n = AppLocalizationsEn();

    test('negative s is inside the boundary', () {
      expect(FencePhaseStyle.distanceLabel(l10n, -18.0),
          '18 m inside the boundary');
    });

    test('positive s is outside', () {
      expect(FencePhaseStyle.distanceLabel(l10n, 12.0), '12 m outside');
    });

    test('null snapshot has no label', () {
      expect(FencePhaseStyle.distanceLabel(l10n, null), isNull);
    });
  });
}
