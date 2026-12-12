import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_edit_session.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

class FenceEditToolbar extends StatelessWidget {
  const FenceEditToolbar({
    super.key,
    required this.activeTool,
    required this.onSave,
    required this.onExit,
    required this.onSelectTool,
    this.canSave = true,
    this.canExit = true,
    this.canSelectTool = true,
  });

  final FenceEditTool activeTool;
  final VoidCallback onSave;
  final VoidCallback onExit;
  final ValueChanged<FenceEditTool> onSelectTool;
  final bool canSave;
  final bool canExit;
  final bool canSelectTool;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Container(
      key: const Key('fence-edit-toolbar'),
      padding: const EdgeInsets.all(AppSpacing.lg),
      color: AppColors.surfaceAlt,
      child: SafeArea(
        top: false,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Row(
              children: [
                IconButton(
                  key: const Key('fence-edit-exit'),
                  onPressed: canExit ? onExit : null,
                  icon: const Icon(Icons.close),
                  tooltip: l10n.fenceEditExit,
                ),
                Expanded(
                  child: SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      children: [
                        _ToolButton(
                          widgetKey: 'fence-edit-tool-move',
                          icon: Icons.open_with,
                          label: l10n.fenceEditToolMoveVertex,
                          active: activeTool == FenceEditTool.moveVertex,
                          onPressed: canSelectTool
                              ? () => onSelectTool(FenceEditTool.moveVertex)
                              : null,
                        ),
                        _ToolButton(
                          widgetKey: 'fence-edit-tool-insert',
                          icon: Icons.add_circle_outline,
                          label: l10n.fenceEditToolInsertVertex,
                          active: activeTool == FenceEditTool.insertVertex,
                          onPressed: canSelectTool
                              ? () => onSelectTool(FenceEditTool.insertVertex)
                              : null,
                        ),
                        _ToolButton(
                          widgetKey: 'fence-edit-tool-delete',
                          icon: Icons.remove_circle_outline,
                          label: l10n.fenceEditToolDeleteVertex,
                          active: activeTool == FenceEditTool.deleteVertex,
                          onPressed: canSelectTool
                              ? () => onSelectTool(FenceEditTool.deleteVertex)
                              : null,
                        ),
                        _ToolButton(
                          widgetKey: 'fence-edit-tool-translate',
                          icon: Icons.pan_tool_alt_outlined,
                          label: l10n.fenceEditToolTranslate,
                          active: activeTool == FenceEditTool.translate,
                          onPressed: canSelectTool
                              ? () => onSelectTool(FenceEditTool.translate)
                              : null,
                        ),
                      ],
                    ),
                  ),
                ),
              ],
            ),
            // Save button gets its own row so it is never squeezed by the
            // tool buttons on narrow screens (#95).
            const SizedBox(height: AppSpacing.sm),
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                FilledButton(
                  key: const Key('fence-edit-save'),
                  onPressed: canSave ? onSave : null,
                  child: Text(l10n.commonSave),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

class _ToolButton extends StatelessWidget {
  const _ToolButton({
    required this.widgetKey,
    required this.icon,
    required this.label,
    required this.active,
    required this.onPressed,
  });

  final String widgetKey;
  final IconData icon;
  final String label;
  final bool active;
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) {
    final child = active
        ? FilledButton.tonalIcon(
            key: Key(widgetKey),
            onPressed: onPressed,
            icon: Icon(icon),
            label: Text(label),
          )
        : OutlinedButton.icon(
            key: Key(widgetKey),
            onPressed: onPressed,
            icon: Icon(icon),
            label: Text(label),
          );
    return Padding(
      padding: const EdgeInsets.only(right: AppSpacing.sm),
      child: child,
    );
  }
}
