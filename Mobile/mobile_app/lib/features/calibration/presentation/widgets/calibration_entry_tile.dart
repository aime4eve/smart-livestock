import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/highfi/widgets/highfi_card.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// M0 entry row on the "我的" page (prototype: card row with 📍 icon + amber
/// "{count} 台待标定" badge). The pending count derives from the shared M1
/// overview controller: it renders as a plain chevron row until the list
/// data lands, then shows the badge (initial static 0 per the plan).
class CalibrationEntryTile extends ConsumerWidget {
  const CalibrationEntryTile({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    // Watching the autoDispose controller here starts the M1 fetch as soon
    // as the mine page opens; the badge refreshes when data arrives.
    final asyncOverview = ref.watch(calibrationOverviewControllerProvider);
    final pendingCount = asyncOverview.value?.pendingCount ?? 0;

    return HighfiCard(
      child: ListTile(
        key: const Key('mine-calibration-entry'),
        contentPadding: EdgeInsets.zero,
        leading: const Icon(Icons.gps_fixed),
        title: Text(l10n.calibrationEntryTileTitle),
        trailing: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (asyncOverview.hasValue && pendingCount > 0) ...[
              Container(
                key: const Key('mine-calibration-pending-badge'),
                clipBehavior: Clip.antiAlias,
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                decoration: BoxDecoration(
                  color: AppColors.calibrationAmberWeak,
                  borderRadius: BorderRadius.circular(999),
                ),
                child: Text(
                  l10n.calibrationEntryPendingBadge(pendingCount),
                  style: const TextStyle(
                    fontSize: 11,
                    fontWeight: FontWeight.w600,
                    height: 1.4,
                    color: AppColors.calibrationAmber,
                  ),
                ),
              ),
              const SizedBox(width: 4),
            ],
            const Icon(Icons.chevron_right),
          ],
        ),
        onTap: () => context.push(AppRoute.calibration.path),
      ),
    );
  }
}
