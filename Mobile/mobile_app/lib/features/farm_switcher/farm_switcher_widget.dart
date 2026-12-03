import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/app/resource_detail_route.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';

class FarmSwitcher extends ConsumerWidget {
  const FarmSwitcher({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final farmState = ref.watch(farmSwitcherControllerProvider);
    if (!farmState.hasMultipleFarms) return const SizedBox.shrink();

    final activeFarmId = farmState.farms
            .any((farm) => farm.id == farmState.activeFarmId)
        ? farmState.activeFarmId
        : farmState.farms.first.id;
    // GitLab #60 companion: ids from the previous farm will 404 on the new
    // one, so farm-scoped resource pages must be left behind on a switch.
    final currentLocation = GoRouterState.of(context).uri.toString();

    return Padding(
      padding: const EdgeInsetsDirectional.only(end: AppSpacing.sm),
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: AppColors.surfaceAlt,
          border: Border.all(color: AppColors.border),
          borderRadius: BorderRadius.circular(AppSpacing.md),
        ),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: AppSpacing.md),
          child: DropdownButtonHideUnderline(
            child: DropdownButton<String>(
              key: const Key('farm-switcher'),
              value: activeFarmId,
              isDense: true,
              icon: const Icon(Icons.expand_more),
              items: [
                for (final farm in farmState.farms)
                  DropdownMenuItem(
                    value: farm.id,
                    child: Text(
                      farm.name,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
              ],
              onChanged: (farmId) {
                // Guard on the PERSISTED activeFarmId, not the display
                // fallback: when the persisted farm is gone from the list,
                // picking the shown (fallback) farm must still switch, or
                // every request keeps hitting the stale farm (#60).
                if (farmId == null || farmId == farmState.activeFarmId) return;
                ref
                    .read(farmSwitcherControllerProvider.notifier)
                    .switchFarm(farmId);
                if (isResourceDetailRoute(currentLocation)) {
                  context.go(AppRoute.ranch.path);
                }
              },
            ),
          ),
        ),
      ),
    );
  }
}
