import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/devices/data/devices_api_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// P5-T5: backend-generated stationary candidate windows for one device.
class StationaryCandidatesPage extends StatefulWidget {
  const StationaryCandidatesPage({super.key, required this.deviceId});

  final String deviceId;

  @override
  State<StationaryCandidatesPage> createState() =>
      _StationaryCandidatesPageState();
}

class _StationaryCandidatesPageState extends State<StationaryCandidatesPage> {
  final _repository = const DevicesApiRepository();
  late Future<List<StationaryCandidate>> _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<List<StationaryCandidate>> _load() async {
    final rows = await _repository.loadStationaryCandidates();
    return rows.where((row) => row.deviceId == widget.deviceId).toList();
  }

  Future<void> _submit(StationaryCandidate candidate, String verdict) async {
    final l10n = AppLocalizations.of(context)!;
    try {
      await _repository.submitStationaryFeedback(
        deviceId: candidate.deviceId,
        windowStart: candidate.windowStart,
        windowEnd: candidate.windowEnd,
        verdict: verdict,
      );
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(l10n.stationaryFeedbackSubmitted)),
      );
      setState(() => _future = _load());
    } catch (error) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(userFacingErrorMessage(error, l10n))),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: AppBar(title: Text(l10n.stationaryCandidatesTitle)),
      body: FutureBuilder<List<StationaryCandidate>>(
        future: _future,
        builder: (context, snapshot) {
          if (snapshot.connectionState != ConnectionState.done) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.hasError) {
            return Center(
              child: Text(userFacingErrorMessage(snapshot.error, l10n)),
            );
          }
          final rows = snapshot.data ?? const [];
          if (rows.isEmpty) {
            return Center(child: Text(l10n.stationaryCandidatesEmpty));
          }
          return ListView(
            padding: const EdgeInsets.all(AppSpacing.lg),
            children: [
              for (final row in rows)
                Container(
                  key: ValueKey('stationary-${row.windowStart}'),
                  margin: const EdgeInsets.only(bottom: AppSpacing.sm),
                  padding: const EdgeInsets.all(AppSpacing.md),
                  decoration: BoxDecoration(
                    color: AppColors.surfaceAlt,
                    borderRadius: AppRadius.mdAll,
                    border: Border.all(color: AppColors.border),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        row.deviceCode ?? row.deviceId,
                        style: Theme.of(context).textTheme.titleSmall,
                      ),
                      const SizedBox(height: 4),
                      Text(
                        l10n.stationaryCandidateWindow(
                          row.windowStart,
                          row.windowEnd,
                          '${row.frameCount}',
                          row.spreadP95M.toStringAsFixed(1),
                        ),
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                      const SizedBox(height: AppSpacing.sm),
                      Row(
                        children: [
                          Expanded(
                            child: FilledButton(
                              key: ValueKey('stationary-yes-${row.windowStart}'),
                              onPressed: () => _submit(row, 'YES'),
                              child: Text(l10n.stationaryFeedbackYes),
                            ),
                          ),
                          const SizedBox(width: 6),
                          Expanded(
                            child: OutlinedButton(
                              key: ValueKey('stationary-no-${row.windowStart}'),
                              onPressed: () => _submit(row, 'NO'),
                              child: Text(l10n.stationaryFeedbackNo),
                            ),
                          ),
                          const SizedBox(width: 6),
                          Expanded(
                            child: TextButton(
                              key: ValueKey('stationary-unsure-${row.windowStart}'),
                              onPressed: () => _submit(row, 'UNSURE'),
                              child: Text(l10n.stationaryFeedbackUnsure),
                            ),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}
