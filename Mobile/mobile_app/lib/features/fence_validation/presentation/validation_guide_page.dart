// Screen G1 of the fence-validation pilot (docs/prototypes/
// fence-validation-guide-prototype.html): a read-only static guide that
// explains the four validation stages, the eight report metrics and FAQs.
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_format.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/bottom_dock.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/section_header.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

/// The eight metric keys rendered on the guide page, in prototype order.
const _guideMetricKeys = [
  'detectRate',
  'missRate',
  'falseAlarmRate',
  'falseAlarmsPerDay',
  'p95Latency',
  'recoveryRate',
  'typeAccuracy',
  'duplicateRate',
];

class ValidationGuidePage extends StatelessWidget {
  const ValidationGuidePage({super.key});

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Scaffold(
      key: const Key('page-fence-validation-guide'),
      backgroundColor: AppColors.surface,
      appBar: AppBar(
        backgroundColor: AppColors.surfaceAlt,
        surfaceTintColor: Colors.transparent,
        title: Text(l10n.fenceValidationGuideTitle),
        leading: BackButton(
          key: const Key('fence-validation-guide-back'),
          onPressed: () => context.go(AppRoute.fenceValidation.path),
        ),
      ),
      bottomNavigationBar: BottomDock(
        child: FilledButton(
          key: const Key('fence-validation-guide-dock'),
          style: FilledButton.styleFrom(
            backgroundColor: AppColors.primary,
            foregroundColor: Colors.white,
            minimumSize: const Size.fromHeight(46),
            textStyle: const TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w800,
            ),
          ),
          onPressed: () => context.go(AppRoute.fenceValidation.path),
          child: Text(l10n.fenceValidationGuideDockButton),
        ),
      ),
      body: ListView(
        key: const Key('fence-validation-guide-scroll'),
        padding: const EdgeInsets.fromLTRB(
          AppSpacing.lg,
          AppSpacing.sm,
          AppSpacing.lg,
          AppSpacing.xl,
        ),
        children: [
          _HeroCard(l10n: l10n),
          SectionHeader(
            title: l10n.fenceValidationGuideFlowSection,
            padding: const EdgeInsets.only(top: AppSpacing.lg, bottom: AppSpacing.sm),
          ),
          const _FlowBar(),
          const SizedBox(height: AppSpacing.xs),
          Text(
            l10n.fenceValidationGuideFlowCaption,
            textAlign: TextAlign.center,
            style: const TextStyle(
              fontSize: 10,
              fontWeight: FontWeight.w600,
              color: AppColors.textSecondary,
            ),
          ),
          SectionHeader(
            title: l10n.fenceValidationGuideStageSection,
            padding: const EdgeInsets.only(top: AppSpacing.lg, bottom: AppSpacing.sm),
          ),
          _GuideStage(
            badge: l10n.fenceValidationGuideStage1Badge,
            title: l10n.fenceValidationGuideStage1Title,
            rows: [
              _GuideRow(
                label: l10n.fenceValidationGuideLabelYou,
                color: AppColors.primary,
                text: l10n.fenceValidationGuideStage1You,
              ),
              _GuideRow(
                label: l10n.fenceValidationGuideLabelSysCheck,
                color: AppColors.infoStrong,
                text: l10n.fenceValidationGuideStage1Sys,
              ),
            ],
          ),
          _GuideStage(
            badge: l10n.fenceValidationGuideStage2Badge,
            title: l10n.fenceValidationGuideStage2Title,
            rows: [
              _GuideRow(
                label: l10n.fenceValidationGuideLabelYou,
                color: AppColors.primary,
                text: l10n.fenceValidationGuideStage2You,
              ),
              _GuideRow(
                label: l10n.fenceValidationGuideLabelSysDo,
                color: AppColors.infoStrong,
                text: l10n.fenceValidationGuideStage2Sys,
              ),
              _GuideRow(
                label: l10n.fenceValidationGuideLabelNotice,
                color: AppColors.warningStrong,
                text: l10n.fenceValidationGuideStage2Notice,
              ),
            ],
          ),
          _GuideStage(
            badge: l10n.fenceValidationGuideStage3Badge,
            title: l10n.fenceValidationGuideStage3Title,
            rows: [
              _GuideRow(
                label: l10n.fenceValidationGuideLabelYou,
                color: AppColors.primary,
                text: l10n.fenceValidationGuideStage3You,
              ),
              _GuideRow(
                label: l10n.fenceValidationGuideLabelSysDo,
                color: AppColors.infoStrong,
                text: l10n.fenceValidationGuideStage3Sys,
              ),
            ],
          ),
          _GuideStage(
            badge: l10n.fenceValidationGuideStage4Badge,
            title: l10n.fenceValidationGuideStage4Title,
            rows: [
              _GuideRow(
                label: l10n.fenceValidationGuideLabelSysGive,
                color: AppColors.infoStrong,
                text: l10n.fenceValidationGuideStage4Sys,
              ),
            ],
          ),
          SectionHeader(
            title: l10n.fenceValidationGuideMetricSection,
            actionLabel: l10n.fenceValidationGuideMetricCaption,
            padding: const EdgeInsets.only(top: AppSpacing.lg, bottom: AppSpacing.sm),
          ),
          GridView.count(
            key: const Key('fence-validation-guide-metric-grid'),
            crossAxisCount: 2,
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            mainAxisSpacing: AppSpacing.sm,
            crossAxisSpacing: AppSpacing.sm,
            childAspectRatio: 1.9,
            children: [
              for (final key in _guideMetricKeys)
                _MetricCell(
                  metricKey: key,
                  name: validationMetricLabel(l10n, key),
                  threshold: _metricThreshold(l10n, key),
                  explanation: _metricExplanation(l10n, key),
                ),
            ],
          ),
          SectionHeader(
            title: l10n.fenceValidationGuideFaqSection,
            padding: const EdgeInsets.only(top: AppSpacing.lg, bottom: AppSpacing.sm),
          ),
          const _FaqSection(),
        ],
      ),
    );
  }

  String _metricThreshold(AppLocalizations l10n, String key) => switch (key) {
    'detectRate' => l10n.fenceValidationGuideMetricDetectRateTh,
    'missRate' => l10n.fenceValidationGuideMetricMissRateTh,
    'falseAlarmRate' => l10n.fenceValidationGuideMetricFalseAlarmRateTh,
    'falseAlarmsPerDay' => l10n.fenceValidationGuideMetricFalseAlarmsPerDayTh,
    'p95Latency' => l10n.fenceValidationGuideMetricP95Th,
    'recoveryRate' => l10n.fenceValidationGuideMetricRecoveryRateTh,
    'typeAccuracy' => l10n.fenceValidationGuideMetricTypeAccuracyTh,
    _ => l10n.fenceValidationGuideMetricDuplicateRateTh,
  };

  String _metricExplanation(AppLocalizations l10n, String key) => switch (key) {
    'detectRate' => l10n.fenceValidationGuideMetricDetectRateEx,
    'missRate' => l10n.fenceValidationGuideMetricMissRateEx,
    'falseAlarmRate' => l10n.fenceValidationGuideMetricFalseAlarmRateEx,
    'falseAlarmsPerDay' => l10n.fenceValidationGuideMetricFalseAlarmsPerDayEx,
    'p95Latency' => l10n.fenceValidationGuideMetricP95Ex,
    'recoveryRate' => l10n.fenceValidationGuideMetricRecoveryRateEx,
    'typeAccuracy' => l10n.fenceValidationGuideMetricTypeAccuracyEx,
    _ => l10n.fenceValidationGuideMetricDuplicateRateEx,
  };
}

/// Green gradient intro card at the top of the guide.
class _HeroCard extends StatelessWidget {
  const _HeroCard({required this.l10n});

  final AppLocalizations l10n;

  @override
  Widget build(BuildContext context) {
    return Container(
      key: const Key('fence-validation-guide-hero'),
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [AppColors.heroG1, AppColors.heroG2, AppColors.heroG3],
          stops: [0, 0.65, 1],
        ),
        borderRadius: AppRadius.lgAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            l10n.fenceValidationGuideHeroQuestion,
            style: const TextStyle(
              color: Colors.white,
              fontSize: 14,
              fontWeight: FontWeight.w800,
            ),
          ),
          const SizedBox(height: 6),
          Text(
            l10n.fenceValidationGuideHeroIntro,
            style: const TextStyle(
              color: Colors.white,
              fontSize: 11,
              height: 1.7,
            ).copyWith(color: Colors.white.withValues(alpha: 0.92)),
          ),
        ],
      ),
    );
  }
}

/// The four-stage flow bar: primary-filled numbered dots connected by lines.
class _FlowBar extends StatelessWidget {
  const _FlowBar();

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final labels = [
      l10n.fenceValidationGuideStage1Name,
      l10n.fenceValidationGuideStage2Name,
      l10n.fenceValidationGuideStage3Name,
      l10n.fenceValidationGuideStage4Name,
    ];
    return Row(
      key: const Key('fence-validation-guide-flow'),
      children: [
        for (var index = 0; index < labels.length; index++) ...[
          _FlowNode(label: labels[index], index: index),
          if (index < labels.length - 1)
            Expanded(
              child: Container(
                height: 1.5,
                margin: const EdgeInsets.only(bottom: 14),
                color: AppColors.border,
              ),
            ),
        ],
      ],
    );
  }
}

class _FlowNode extends StatelessWidget {
  const _FlowNode({required this.label, required this.index});

  final String label;
  final int index;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 64,
      child: Column(
        children: [
          Container(
            width: 24,
            height: 24,
            alignment: Alignment.center,
            decoration: const BoxDecoration(
              color: AppColors.primary,
              shape: BoxShape.circle,
            ),
            child: Text(
              '${index + 1}',
              style: const TextStyle(
                color: Colors.white,
                fontSize: 11,
                fontWeight: FontWeight.w800,
              ),
            ),
          ),
          const SizedBox(height: 4),
          Text(
            label,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 9.5,
              fontWeight: FontWeight.w700,
              color: AppColors.textPrimary,
            ),
          ),
        ],
      ),
    );
  }
}

/// A row inside a stage card: colored role label + plain-language text.
class _GuideRow {
  const _GuideRow({
    required this.label,
    required this.color,
    required this.text,
  });

  final String label;
  final Color color;
  final String text;
}

class _GuideStage extends StatelessWidget {
  const _GuideStage({
    required this.badge,
    required this.title,
    required this.rows,
  });

  final String badge;
  final String title;
  final List<_GuideRow> rows;

  @override
  Widget build(BuildContext context) {
    return Container(
      key: Key('fence-validation-guide-stage-$badge'),
      margin: const EdgeInsets.only(bottom: AppSpacing.sm),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                decoration: const BoxDecoration(
                  color: AppColors.primarySoft,
                  borderRadius: AppRadius.pillAll,
                ),
                child: Text(
                  badge,
                  style: const TextStyle(
                    color: AppColors.primary,
                    fontSize: 9,
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  title,
                  style: const TextStyle(
                    color: AppColors.textPrimary,
                    fontSize: 12.5,
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ),
            ],
          ),
          for (final row in rows) ...[
            const SizedBox(height: 6),
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                SizedBox(
                  width: 52,
                  child: Text(
                    row.label,
                    style: TextStyle(
                      color: row.color,
                      fontSize: 10,
                      fontWeight: FontWeight.w800,
                      height: 1.4,
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    row.text,
                    style: const TextStyle(
                      color: AppColors.textSecondary,
                      fontSize: 10.5,
                      height: 1.6,
                    ),
                  ),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}

/// One 2-column metric card: name, pass threshold and a plain explanation.
class _MetricCell extends StatelessWidget {
  const _MetricCell({
    required this.metricKey,
    required this.name,
    required this.threshold,
    required this.explanation,
  });

  final String metricKey;
  final String name;
  final String threshold;
  final String explanation;

  @override
  Widget build(BuildContext context) {
    return Container(
      key: Key('fence-validation-guide-metric-$metricKey'),
      padding: const EdgeInsets.fromLTRB(10, 10, 10, 9),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        borderRadius: AppRadius.mdAll,
        border: Border.all(color: AppColors.border),
        boxShadow: AppShadows.card,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            name,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              color: AppColors.textPrimary,
              fontSize: 11,
              fontWeight: FontWeight.w800,
            ),
          ),
          Text(
            threshold,
            style: const TextStyle(
              color: AppColors.successStrong,
              fontSize: 9,
              fontWeight: FontWeight.w700,
            ),
          ),
          const SizedBox(height: 4),
          Expanded(
            child: Text(
              explanation,
              maxLines: 4,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                color: AppColors.textSecondary,
                fontSize: 9.5,
                height: 1.45,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// FAQ accordion; the first question starts expanded, matching the prototype.
class _FaqSection extends StatefulWidget {
  const _FaqSection();

  @override
  State<_FaqSection> createState() => _FaqSectionState();
}

class _FaqSectionState extends State<_FaqSection> {
  int _expanded = 0;

  void _toggle(int index) {
    setState(() {
      _expanded = _expanded == index ? -1 : index;
    });
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final questions = [
      l10n.fenceValidationGuideFaq1Q,
      l10n.fenceValidationGuideFaq2Q,
      l10n.fenceValidationGuideFaq3Q,
      l10n.fenceValidationGuideFaq4Q,
    ];
    final answers = [
      l10n.fenceValidationGuideFaq1A,
      l10n.fenceValidationGuideFaq2A,
      l10n.fenceValidationGuideFaq3A,
      l10n.fenceValidationGuideFaq4A,
    ];
    return Column(
      children: [
        for (var index = 0; index < questions.length; index++)
          Container(
            key: Key('fence-validation-guide-faq-$index'),
            margin: const EdgeInsets.only(bottom: AppSpacing.sm),
            decoration: BoxDecoration(
              color: AppColors.surfaceAlt,
              borderRadius: AppRadius.mdAll,
              border: Border.all(color: AppColors.border),
              boxShadow: AppShadows.card,
            ),
            child: Material(
              color: Colors.transparent,
              child: Column(
                children: [
                  InkWell(
                    key: Key('fence-validation-guide-faq-q-$index'),
                    borderRadius: AppRadius.mdAll,
                    onTap: () => _toggle(index),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 12,
                        vertical: 11,
                      ),
                      child: Row(
                        children: [
                          const Text(
                            '❓',
                            style: TextStyle(fontSize: 12),
                          ),
                          const SizedBox(width: 8),
                          Expanded(
                            child: Text(
                              questions[index],
                              style: const TextStyle(
                                color: AppColors.textPrimary,
                                fontSize: 11.5,
                                fontWeight: FontWeight.w700,
                              ),
                            ),
                          ),
                          Icon(
                            _expanded == index
                                ? Icons.keyboard_arrow_down
                                : Icons.chevron_right,
                            size: 15,
                            color: AppColors.textSecondary,
                          ),
                        ],
                      ),
                    ),
                  ),
                  if (_expanded == index)
                    Container(
                      width: double.infinity,
                      padding: const EdgeInsets.fromLTRB(34, 9, 12, 11),
                      decoration: const BoxDecoration(
                        border: Border(
                          top: BorderSide(color: AppColors.border),
                        ),
                      ),
                      child: Text(
                        answers[index],
                        style: const TextStyle(
                          color: AppColors.textSecondary,
                          fontSize: 10.5,
                          height: 1.65,
                        ),
                      ),
                    ),
                ],
              ),
            ),
          ),
      ],
    );
  }
}
