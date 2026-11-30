import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// 运动信息卡片（issue #23，口径确认 2026-11-30）。
/// 当前速度 / 今日行程取自可信定位点之间的运动记录（跳变、运输不计入）；
/// 今日活动量为设备加速度计估算的步数，只与该牲畜自身近 7 日均值比较，
/// 不设全群统一范围；设备不上报步数时显示“—”，与真实的 0 区分。
class LivestockMovementCard extends StatefulWidget {
  const LivestockMovementCard({super.key, required this.livestockId});

  final String livestockId;

  @override
  State<LivestockMovementCard> createState() => _LivestockMovementCardState();
}

class _LivestockMovementCardState extends State<LivestockMovementCard> {
  Future<Map<String, dynamic>?>? _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<Map<String, dynamic>?> _load() =>
      ApiClient.instance.farmGet('/livestock/${widget.livestockId}/movement-summary');

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Card(
      color: AppColors.surfaceAlt,
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(AppSpacing.sm),
        side: const BorderSide(color: AppColors.border),
      ),
      margin: const EdgeInsets.symmetric(horizontal: AppSpacing.lg, vertical: AppSpacing.sm),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.md),
        child: FutureBuilder<Map<String, dynamic>?>(
          future: _future,
          builder: (context, snap) {
            if (snap.connectionState != ConnectionState.done) {
              return const Padding(
                padding: EdgeInsets.all(AppSpacing.lg),
                child: Center(
                    child: SizedBox(
                        width: 20,
                        height: 20,
                        child: CircularProgressIndicator(strokeWidth: 2))),
              );
            }
            final view = snap.data;
            if (view == null) {
              return _header(l10n, suspended: false,
                  trailing: Text(l10n.livestockMovementNoData,
                      style: const TextStyle(color: AppColors.textSecondary, fontSize: 13)));
            }
            final speed = (view['currentSpeedMps'] as num?)?.toDouble();
            final distanceM = (view['todayDistanceM'] as num?)?.toDouble();
            final todaySteps = (view['todaySteps'] as num?)?.toInt();
            final baseline = (view['baselineDailyAvgSteps'] as num?)?.toDouble();
            final stepsReported = view['stepsReported'] == true;
            final suspended = view['movementState'] != 'NORMAL';

            return Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                _header(l10n, suspended: suspended, trailing: null),
                if (suspended)
                  Padding(
                    padding: const EdgeInsets.only(bottom: AppSpacing.xs),
                    child: Text(l10n.livestockMovementStateSuspended,
                        style: const TextStyle(fontSize: 12, color: AppColors.info)),
                  ),
                const SizedBox(height: AppSpacing.sm),
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(
                      child: _Stat(
                        label: l10n.livestockMovementSpeed,
                        value: speed == null
                            ? '—'
                            : l10n.livestockMovementSpeedValue(
                                (speed * 3.6).toStringAsFixed(1)),
                      ),
                    ),
                    Expanded(
                      child: _Stat(
                        label: l10n.livestockMovementTodayDistance,
                        value: _distanceText(l10n, distanceM),
                      ),
                    ),
                    Expanded(
                      child: _Stat(
                        label: l10n.livestockMovementTodaySteps,
                        value: (stepsReported && todaySteps != null)
                            ? todaySteps.toString()
                            : '—',
                        sub: _baselineText(l10n, todaySteps, baseline, stepsReported),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: AppSpacing.xs),
                _profileLine(l10n, view),
                Text(l10n.livestockMovementStepsNote,
                    style: const TextStyle(
                        fontSize: 11, color: AppColors.textSecondary, height: 1.4)),
              ],
            );
          },
        ),
      ),
    );
  }

  Widget _header(AppLocalizations l10n, {required bool suspended, required Widget? trailing}) => Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(l10n.livestockMovementTitle,
              style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700)),
          if (trailing != null) Flexible(child: trailing),
        ],
      );

  /// 这头动物用哪把尺子判定位点：已学到个人画像（自身轨迹），或仍在物种默认阈值。
  Widget _profileLine(AppLocalizations l10n, Map<String, dynamic> view) {
    final learned = view['profileSource'] == 'LEARNED';
    final days = (view['profileQualifiedDays'] as num?)?.toInt() ?? 0;
    final required = (view['profileRequiredDays'] as num?)?.toInt() ?? 0;
    final threshold = (view['thresholdMps'] as num?)?.toDouble();
    final text = learned
        ? l10n.livestockMovementProfileLearned(days)
        : l10n.livestockMovementProfileDefault(days, required);
    final thresholdText = threshold == null
        ? ''
        : ' · ${l10n.livestockMovementThreshold(threshold.toStringAsFixed(1))}';
    return Padding(
      padding: const EdgeInsets.only(bottom: AppSpacing.xs),
      child: Text('$text$thresholdText',
          style: const TextStyle(fontSize: 11, color: AppColors.textSecondary, height: 1.4)),
    );
  }

  String _distanceText(AppLocalizations l10n, double? meters) {
    if (meters == null) return '—';
    if (meters < 1000) return l10n.livestockMovementMeters(meters.round().toString());
    return l10n.livestockMovementKm((meters / 1000).toStringAsFixed(1));
  }

  /// 今天与自身近 7 日均值比较；差异不足 5% 视为持平。
  String? _baselineText(AppLocalizations l10n, int? today, double? baseline, bool reported) {
    // 今天没有步数就没有可比的：不显示基线行（设备今天离线时全天如此，
    // 历史基线仍在，不应写成"暂无自身基线"）。
    if (today == null) {
      return null;
    }
    if (baseline == null || baseline <= 0) return l10n.livestockMovementNoBaseline;
    final percent = ((today - baseline) / baseline * 100).round();
    if (percent.abs() < 5) return l10n.livestockMovementOnBaseline;
    final magnitude = percent.abs();
    return percent > 0
        ? l10n.livestockMovementAboveBaseline(magnitude)
        : l10n.livestockMovementBelowBaseline(magnitude);
  }
}

class _Stat extends StatelessWidget {
  const _Stat({required this.label, required this.value, this.sub});

  final String label;
  final String value;
  final String? sub;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(label,
            style: const TextStyle(fontSize: 12, color: AppColors.textSecondary)),
        const SizedBox(height: 2),
        Text(value,
            style: const TextStyle(
                fontSize: 16, fontWeight: FontWeight.w700, color: AppColors.textPrimary)),
        if (sub != null)
          Padding(
            padding: const EdgeInsets.only(top: 2),
            child: Text(sub!,
                style: const TextStyle(fontSize: 11, color: AppColors.textSecondary, height: 1.3)),
          ),
      ],
    );
  }
}
