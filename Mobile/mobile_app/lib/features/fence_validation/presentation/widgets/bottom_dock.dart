// TODO(i18n): replace with AppLocalizations in T7
import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';

/// Sticky bottom action bar for the fence-validation flow: top border,
/// upward shadow and safe-area padding; content (usually two buttons) is
/// supplied by the caller.
class BottomDock extends StatelessWidget {
  const BottomDock({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        border: const Border(top: BorderSide(color: AppColors.border)),
        boxShadow: AppShadows.dock,
      ),
      child: SafeArea(
        top: false,
        minimum: const EdgeInsets.symmetric(
          horizontal: AppSpacing.lg,
          vertical: AppSpacing.md,
        ),
        child: child,
      ),
    );
  }
}
