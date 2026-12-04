import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// Friendly 404 view for farm-scoped resource pages (GitLab #60 companion).
///
/// The back end now 404s resource ids that do not belong to the active
/// farm; deep links and stale pages show this instead of a raw load error.
/// Visual style mirrors the project's existing error/empty states (centered
/// icon + copy + one action, AppColors.textSecondary only).
class ResourceNotFoundView extends StatelessWidget {
  const ResourceNotFoundView({super.key});

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Center(
      key: const Key('resource-not-found-view'),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(
              Icons.search_off,
              size: 36,
              color: AppColors.textSecondary,
            ),
            const SizedBox(height: AppSpacing.sm),
            Text(
              l10n.resourceNotFoundTitle,
              textAlign: TextAlign.center,
              style: const TextStyle(
                fontSize: 14,
                fontWeight: FontWeight.w600,
                color: AppColors.textPrimary,
              ),
            ),
            const SizedBox(height: AppSpacing.sm),
            Text(
              l10n.resourceNotFoundDescription,
              textAlign: TextAlign.center,
              style: const TextStyle(
                fontSize: 12,
                color: AppColors.textSecondary,
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            OutlinedButton(
              key: const Key('resource-not-found-back'),
              onPressed: () => context.go(AppRoute.ranch.path),
              child: Text(l10n.resourceNotFoundBack),
            ),
          ],
        ),
      ),
    );
  }
}
