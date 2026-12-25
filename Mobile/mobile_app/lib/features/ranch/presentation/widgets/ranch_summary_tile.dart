import 'package:flutter/material.dart';

import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';

/// One mini row of the breakdown list inside a summary tile (plan T9):
/// label on the left, value on the right, single line, never wrapping.
class RanchTileMiniRow {
  const RanchTileMiniRow(this.label, this.value);

  final String label;
  final String value;
}

/// One summary tile of the "morning dashboard" tile row (Plan D). Shared by
/// the ranch overview and the fence tab so both pages stay 1:1 identical.
///
/// Two sub layouts (plan T9 / token mapping doc §1.3 A):
///  - [miniRows]: the breakdown list — label left / number right per row,
///    plus an optional amber separator row ([amberRow]) appended at the end.
///  - [sub]: the legacy single-line subtitle, kept for callers that do not
///    need a breakdown (fence-tab sites/livestock tiles).
class RanchSummaryTile extends StatelessWidget {
  const RanchSummaryTile({
    super.key,
    required this.colored,
    required Color c1,
    required Color c2,
    required this.label,
    required this.big,
    this.sub,
    this.subColor,
    this.miniRows = const <RanchTileMiniRow>[],
    this.amberRow,
    this.badge,
    this.onTap,
  })  : _c1 = c1,
        _c2 = c2;

  final bool colored;
  final Color _c1;
  final Color _c2;
  final String label;
  final String big;

  /// Legacy single-line subtitle (mutually exclusive with [miniRows] in
  /// practice; when both are given the mini rows win).
  final String? sub;

  /// Text colour of the legacy [sub] when the tile is not colored.
  final Color? subColor;

  /// Breakdown mini rows rendered under the head line (label left, number
  /// right). Fence always shows three stage rows; health/device show the
  /// non-zero top-three plus an optional "+N more" row.
  final List<RanchTileMiniRow> miniRows;

  /// Amber separator row appended after [miniRows] (device tile only:
  /// "needs on-site {n}"). Drawn with a 1px top border.
  final RanchTileMiniRow? amberRow;

  final int? badge;
  final VoidCallback? onTap;

  TextStyle _labelStyle() {
    return TextStyle(
      fontSize: 12,
      fontWeight: FontWeight.w700,
      letterSpacing: 0.3,
      height: 1.2,
      color: colored ? Colors.white.withValues(alpha: 0.9) : AppColors.textSecondary,
    );
  }

  TextStyle _bigStyle() {
    return TextStyle(
      fontSize: 18,
      fontWeight: FontWeight.w800,
      height: 1,
      color: colored ? Colors.white : AppColors.textPrimary,
    );
  }

  TextStyle _miniLabelStyle() {
    return TextStyle(
      fontSize: 8,
      height: 1.4,
      color: colored
          ? Colors.white.withValues(alpha: 0.85)
          : AppColors.textSecondary,
    );
  }

  TextStyle _miniValueStyle() {
    return TextStyle(
      fontSize: 8,
      height: 1.4,
      fontWeight: FontWeight.w800,
      color: colored ? Colors.white : AppColors.textSecondary,
    );
  }

  Widget _miniRow(RanchTileMiniRow row) {
    return Row(
      children: [
        Expanded(
          child: Text(
            row.label,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: _miniLabelStyle(),
          ),
        ),
        // Empty value = numberless row (zero state, "+N more"): the prototype
        // renders no `<span class="tsub-n">` at all.
        if (row.value.isNotEmpty) ...[
          const SizedBox(width: 6),
          Text(row.value, maxLines: 1, style: _miniValueStyle()),
        ],
      ],
    );
  }

  /// Amber separator row: 1px top border (white 35% on colored tiles,
  /// border colour otherwise) + amber text (#FFE0A3 on colored tiles,
  /// warningStrong otherwise) — prototype `.tsub-row-needs`. Like the
  /// regular mini rows, the label is regular weight at 85% opacity and only
  /// the number is w800.
  Widget _amberSeparatorRow(RanchTileMiniRow row) {
    const amber = Color(0xFFFFE0A3);
    final labelStyle = TextStyle(
      fontSize: 8,
      height: 1.4,
      fontWeight: FontWeight.w400,
      color: colored ? amber.withValues(alpha: 0.85) : AppColors.warningStrong,
    );
    final valueStyle = TextStyle(
      fontSize: 8,
      height: 1.4,
      fontWeight: FontWeight.w800,
      color: colored ? amber : AppColors.warningStrong,
    );
    return Container(
      margin: const EdgeInsets.only(top: 1),
      padding: const EdgeInsets.only(top: 1),
      decoration: BoxDecoration(
        border: Border(
          top: BorderSide(
            color: colored
                ? Colors.white.withValues(alpha: 0.35)
                : AppColors.border,
          ),
        ),
      ),
      child: Row(
        children: [
          Expanded(
            child: Text(
              row.label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: labelStyle,
            ),
          ),
          const SizedBox(width: 6),
          Text(row.value, maxLines: 1, style: valueStyle),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final coloredStyle = BoxDecoration(
      gradient: LinearGradient(
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
        colors: [_c1, _c2],
      ),
      borderRadius: BorderRadius.circular(12),
      boxShadow: [
        BoxShadow(
            color: Colors.black.withValues(alpha: 0.10),
            blurRadius: 10,
            offset: const Offset(0, 3)),
      ],
    );
    // Zero-value tiles sit on the muted surface (token mapping doc A-8).
    final plainStyle = BoxDecoration(
      color: AppColors.surfaceMuted,
      border: Border.all(color: AppColors.border),
      borderRadius: BorderRadius.circular(12),
    );
    final hasMiniRows = miniRows.isNotEmpty || amberRow != null;
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(12),
      // StackFit.expand forces the decorated container to fill the tile:
      // with the default loose fit it shrinks to the text column width and
      // the gradient/border only paints over the left half of the tile.
      child: Stack(
        fit: StackFit.expand,
        children: [
          Container(
            constraints: const BoxConstraints(minHeight: 76),
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
            decoration: colored ? coloredStyle : plainStyle,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                // Head line: label left + big number right (prototype
                // `.tile-head`, space-between with a 4px gap).
                Row(
                  children: [
                    Expanded(
                      child: Text(label, maxLines: 1, style: _labelStyle()),
                    ),
                    const SizedBox(width: 4),
                    Text(big, style: _bigStyle()),
                  ],
                ),
                if (hasMiniRows) ...[
                  const SizedBox(height: 2),
                  for (final (i, row) in miniRows.indexed)
                    Padding(
                      // Prototype `.tile-sub` gap: 1px between rows, 2px
                      // between the head line and the first row.
                      padding:
                          EdgeInsets.only(top: i == 0 ? 0 : 1),
                      child: _miniRow(row),
                    ),
                  if (amberRow != null) _amberSeparatorRow(amberRow!),
                ] else if (sub != null) ...[
                  const SizedBox(height: 2),
                  Text(
                    sub!,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      fontSize: 8,
                      height: 1.3,
                      fontWeight: !colored &&
                              subColor == AppColors.success
                          ? FontWeight.w700
                          : FontWeight.w400,
                      color: colored
                          ? Colors.white.withValues(alpha: 0.85)
                          : subColor ?? AppColors.textSecondary,
                    ),
                  ),
                ],
              ],
            ),
          ),
          // The unread badge overlays the corner instead of taking a layout
          // slot, so tiles with and without a badge keep identical text rows.
          if (badge != null && badge! > 0)
            Positioned(
              top: 5,
              right: 6,
              child: Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 4, vertical: 1),
                decoration: BoxDecoration(
                    color: Colors.white,
                    borderRadius: BorderRadius.circular(7)),
                child: Text('$badge',
                    style: const TextStyle(
                        fontSize: 8,
                        fontWeight: FontWeight.w800,
                        color: AppColors.danger)),
              ),
            ),
        ],
      ),
    );
  }
}
