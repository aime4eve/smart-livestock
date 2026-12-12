// Three-step wizard for creating a fence-validation session.
//
// Step 1 picks a real fence (or sends the user to the existing fence form),
// step 2 edits the pilot parameters and participants, step 3 runs the backend
// readiness check. Hard-gate failures block start; soft-gate failures only warn
// and start becomes a forced start (backend derives `forced` from readiness).
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/core/map/map_config.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/bottom_dock.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/validation_status_chip.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:latlong2/latlong.dart';

class ValidationWizardPage extends ConsumerStatefulWidget {
  const ValidationWizardPage({super.key});

  @override
  ConsumerState<ValidationWizardPage> createState() =>
      _ValidationWizardPageState();
}

class _ValidationWizardPageState extends ConsumerState<ValidationWizardPage> {
  late final Map<String, TextEditingController> _paramControllers;

  @override
  void initState() {
    super.initState();
    // A previous visit may have left a session/step in the notifier. The
    // wizard always starts from a clean form.
    ref.invalidate(fenceValidationWizardControllerProvider);
    const defaults = ValidationParams();
    _paramControllers = {
      'alertTimeoutSeconds': TextEditingController(
        text: defaults.alertTimeoutSeconds.toString(),
      ),
      'minDetectRate': TextEditingController(
        text: _trimDouble(defaults.minDetectRate),
      ),
      'maxFalseAlarmRate': TextEditingController(
        text: _trimDouble(defaults.maxFalseAlarmRate),
      ),
      'maxFalseAlarmsPerDay': TextEditingController(
        text: _trimDouble(defaults.maxFalseAlarmsPerDay),
      ),
      'minControlledEvents': TextEditingController(
        text: defaults.minControlledEvents.toString(),
      ),
      'observationHours': TextEditingController(
        text: defaults.observationHours.toString(),
      ),
      'maxLatencySeconds': TextEditingController(
        text: defaults.maxLatencySeconds.toString(),
      ),
    };
  }

  @override
  void dispose() {
    for (final controller in _paramControllers.values) {
      controller.dispose();
    }
    super.dispose();
  }

  static String _trimDouble(double value) {
    final text = value.toStringAsFixed(2);
    return text.endsWith('.00') ? text.substring(0, text.length - 3) : text;
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(fenceValidationWizardControllerProvider);
    final l10n = AppLocalizations.of(context)!;
    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, result) {
        if (!didPop) _close();
      },
      child: Scaffold(
        key: const Key('page-fence-validation-new'),
        backgroundColor: AppColors.surface,
        appBar: AppBar(
          backgroundColor: AppColors.surfaceAlt,
          surfaceTintColor: Colors.transparent,
          elevation: 0,
          leading: IconButton(
            key: const Key('wizard-close'),
            icon: const Icon(Icons.close),
            color: AppColors.textPrimary,
            onPressed: _close,
          ),
          title: Text(
            l10n.fenceValidationNewTitle,
            style: const TextStyle(
              fontSize: 15,
              fontWeight: FontWeight.w800,
              color: AppColors.textPrimary,
            ),
          ),
        ),
        body: Column(
          children: [
            _Steps(current: state.step.index),
            Expanded(
              child: SingleChildScrollView(
                padding: const EdgeInsets.fromLTRB(
                  AppSpacing.lg,
                  0,
                  AppSpacing.lg,
                  AppSpacing.xl,
                ),
                child: switch (state.step) {
                  ValidationWizardStep.site => _buildSiteStep(state, l10n),
                  ValidationWizardStep.params => _buildParamsStep(state, l10n),
                  ValidationWizardStep.readiness => _buildReadinessStep(
                    state,
                    l10n,
                  ),
                },
              ),
            ),
          ],
        ),
        bottomNavigationBar: BottomDock(child: _footer(state, l10n)),
      ),
    );
  }

  // ── Navigation ───────────────────────────────────────────────────────────

  Future<void> _close() async {
    final controller = ref.read(
      fenceValidationWizardControllerProvider.notifier,
    );
    await controller.abandonDraft();
    if (!mounted) return;
    context.go(AppRoute.fenceValidation.path);
  }

  Future<void> _next() async {
    final controller = ref.read(
      fenceValidationWizardControllerProvider.notifier,
    );
    final state = ref.read(fenceValidationWizardControllerProvider);
    if (state.step == ValidationWizardStep.params) {
      final params = _paramsFromControllers();
      if (params == null) {
        _snack(AppLocalizations.of(context)!.fenceValidationParamInvalid);
        return;
      }
      controller.applyParams(params);
    }
    final error = await controller.goNext();
    if (error != null) _snack(error);
  }

  Future<void> _recheck() async {
    final error = await ref
        .read(fenceValidationWizardControllerProvider.notifier)
        .recheck();
    if (error != null) _snack(error);
  }

  Future<void> _start() async {
    final l10n = AppLocalizations.of(context)!;
    final error = await ref
        .read(fenceValidationWizardControllerProvider.notifier)
        .start();
    if (!mounted) return;
    if (error != null) {
      _snack(l10n.fenceValidationStartSessionFailed(error));
      return;
    }
    ref.invalidate(fenceValidationListControllerProvider);
    context.go(AppRoute.fenceValidation.path);
    _snack(l10n.fenceValidationStarted);
  }

  Future<void> _openFenceForm() async {
    final l10n = AppLocalizations.of(context)!;
    await context.push(AppRoute.fenceSites.path);
    if (!mounted) return;
    await ref
        .read(fenceValidationWizardControllerProvider.notifier)
        .loadOptions();
    if (!mounted) return;
    _snack(l10n.fenceValidationBackfillNotice);
  }

  void _snack(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(message)));
  }

  // ── Step 1: site ─────────────────────────────────────────────────────────

  Widget _buildSiteStep(ValidationWizardState state, AppLocalizations l10n) {
    final selected = state.selectedFence;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _Heading(
          title: l10n.fenceValidationSelectSiteTitle,
          hint: l10n.fenceValidationSelectSiteHint,
        ),
        _OptionCard(
          key: const Key('wizard-fence-option-existing'),
          selected: state.selectedFenceId != null,
          icon: Icons.crop_square,
          title: l10n.fenceValidationExistingFence,
          badge: l10n.fenceValidationFenceListTitle,
          description: l10n.fenceValidationExistingFenceDesc,
          onTap: state.fences.isEmpty
              ? null
              : () {
                  if (state.selectedFenceId == null) {
                    ref
                        .read(fenceValidationWizardControllerProvider.notifier)
                        .selectFence(int.parse(state.fences.first.id));
                  }
                },
        ),
        const SizedBox(height: AppSpacing.sm),
        if (state.fencesLoading)
          const Padding(
            padding: EdgeInsets.symmetric(vertical: AppSpacing.md),
            child: Center(
              child: SizedBox(
                width: 18,
                height: 18,
                child: CircularProgressIndicator(strokeWidth: 2),
              ),
            ),
          )
        else if (state.fences.isEmpty)
          _FenceEmpty(l10n: l10n, onReload: _reloadOptions)
        else
          for (final fence in state.fences)
            _FenceTile(
              fence: fence,
              selected: fence.id == state.selectedFenceId?.toString(),
              onTap: () => ref
                  .read(fenceValidationWizardControllerProvider.notifier)
                  .selectFence(int.parse(fence.id)),
            ),
        const SizedBox(height: AppSpacing.xs),
        _OptionCard(
          key: const Key('wizard-new-fence-option'),
          selected: false,
          icon: Icons.add_location_alt_outlined,
          title: l10n.fenceValidationNewFence,
          description: l10n.fenceValidationNewFenceDesc,
          onTap: _openFenceForm,
        ),
        if (state.optionsError != null) ...[
          const SizedBox(height: AppSpacing.sm),
          _OptionsError(error: state.optionsError!, onReload: _reloadOptions),
        ],
        if (selected != null) ...[
          const SizedBox(height: AppSpacing.md),
          _FencePreview(fence: selected),
          const SizedBox(height: AppSpacing.sm),
          _FenceMeta(fence: selected, l10n: l10n),
        ],
        const SizedBox(height: AppSpacing.md),
        _InfoTip(text: l10n.fenceValidationIndependenceTip),
      ],
    );
  }

  Future<void> _reloadOptions() =>
      ref.read(fenceValidationWizardControllerProvider.notifier).loadOptions();

  // ── Step 2: params + participants ────────────────────────────────────────

  Widget _buildParamsStep(ValidationWizardState state, AppLocalizations l10n) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _Heading(
          title: l10n.fenceValidationParamsTitle,
          hint: l10n.fenceValidationParamsHint,
        ),
        LayoutBuilder(
          builder: (context, constraints) {
            final width = (constraints.maxWidth - AppSpacing.sm * 2) / 3;
            return Wrap(
              spacing: AppSpacing.sm,
              runSpacing: AppSpacing.sm,
              children: [
                _ParamField(
                  fieldKey: 'wizard-param-alertTimeoutSeconds',
                  label: l10n.fenceValidationAlertTimeout,
                  suffix: 's',
                  controller: _paramControllers['alertTimeoutSeconds']!,
                  width: width,
                ),
                _ParamField(
                  fieldKey: 'wizard-param-minDetectRate',
                  label: l10n.fenceValidationMinDetectRate,
                  suffix: '%',
                  controller: _paramControllers['minDetectRate']!,
                  decimal: true,
                  width: width,
                ),
                _ParamField(
                  fieldKey: 'wizard-param-maxFalseAlarmRate',
                  label: l10n.fenceValidationMaxFalseAlarmRate,
                  suffix: '%',
                  controller: _paramControllers['maxFalseAlarmRate']!,
                  decimal: true,
                  width: width,
                ),
                _ParamField(
                  fieldKey: 'wizard-param-maxFalseAlarmsPerDay',
                  label: l10n.fenceValidationMaxFalseAlarmsPerDay,
                  suffix: l10n.fenceValidationEventUnit,
                  controller: _paramControllers['maxFalseAlarmsPerDay']!,
                  decimal: true,
                  width: width,
                ),
                _ParamField(
                  fieldKey: 'wizard-param-minControlledEvents',
                  label: l10n.fenceValidationMinControlledEvents,
                  suffix: l10n.fenceValidationEventUnit,
                  controller: _paramControllers['minControlledEvents']!,
                  width: width,
                ),
                _ParamField(
                  fieldKey: 'wizard-param-observationHours',
                  label: l10n.fenceValidationObservationHours,
                  suffix: 'h',
                  controller: _paramControllers['observationHours']!,
                  width: width,
                ),
                _ParamField(
                  fieldKey: 'wizard-param-maxLatencySeconds',
                  label: l10n.fenceValidationMaxLatency,
                  suffix: 's',
                  controller: _paramControllers['maxLatencySeconds']!,
                  width: width,
                ),
              ],
            );
          },
        ),
        const SizedBox(height: AppSpacing.lg),
        Row(
          children: [
            Expanded(
              child: Text(
                l10n.fenceValidationParticipantsTitle,
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w800,
                  color: AppColors.textPrimary,
                ),
              ),
            ),
            Text(
              '${state.participantIds.length}',
              style: const TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w700,
                color: AppColors.primaryDark,
              ),
            ),
          ],
        ),
        const SizedBox(height: AppSpacing.xs),
        Text(
          l10n.fenceValidationParticipantsHint,
          style: const TextStyle(
            fontSize: 10,
            color: AppColors.textSecondary,
            height: 1.45,
          ),
        ),
        const SizedBox(height: AppSpacing.sm),
        if (state.livestockLoading)
          const Padding(
            padding: EdgeInsets.symmetric(vertical: AppSpacing.md),
            child: Center(
              child: SizedBox(
                width: 18,
                height: 18,
                child: CircularProgressIndicator(strokeWidth: 2),
              ),
            ),
          )
        else if (state.livestock.isEmpty)
          Text(
            l10n.fenceValidationParticipantsEmpty,
            style: const TextStyle(
              fontSize: 10.5,
              color: AppColors.textSecondary,
            ),
          )
        else
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final livestock in state.livestock)
                _ParticipantChip(
                  livestock: livestock,
                  selected: state.participantIds.contains(livestock.id),
                  onTap: () => ref
                      .read(fenceValidationWizardControllerProvider.notifier)
                      .toggleParticipant(livestock.id),
                ),
            ],
          ),
        if (state.optionsError != null) ...[
          const SizedBox(height: AppSpacing.sm),
          _OptionsError(error: state.optionsError!, onReload: _reloadOptions),
        ],
      ],
    );
  }

  ValidationParams? _paramsFromControllers() {
    final alertTimeout = int.tryParse(
      _paramControllers['alertTimeoutSeconds']!.text.trim(),
    );
    final minDetect = double.tryParse(
      _paramControllers['minDetectRate']!.text.trim(),
    );
    final maxFalseAlarm = double.tryParse(
      _paramControllers['maxFalseAlarmRate']!.text.trim(),
    );
    final maxPerDay = double.tryParse(
      _paramControllers['maxFalseAlarmsPerDay']!.text.trim(),
    );
    final minEvents = int.tryParse(
      _paramControllers['minControlledEvents']!.text.trim(),
    );
    final observation = int.tryParse(
      _paramControllers['observationHours']!.text.trim(),
    );
    final maxLatency = int.tryParse(
      _paramControllers['maxLatencySeconds']!.text.trim(),
    );
    if (alertTimeout == null ||
        minDetect == null ||
        maxFalseAlarm == null ||
        maxPerDay == null ||
        minEvents == null ||
        observation == null ||
        maxLatency == null) {
      return null;
    }
    if (alertTimeout < 10 ||
        alertTimeout > 600 ||
        minDetect < 0 ||
        minDetect > 100 ||
        maxFalseAlarm < 0 ||
        maxFalseAlarm > 100 ||
        maxPerDay < 0 ||
        maxPerDay > 100 ||
        minEvents < 1 ||
        minEvents > 1000 ||
        observation < 1 ||
        observation > 720 ||
        maxLatency < 1 ||
        maxLatency > 3600) {
      return null;
    }
    return ValidationParams(
      alertTimeoutSeconds: alertTimeout,
      minDetectRate: minDetect,
      maxFalseAlarmRate: maxFalseAlarm,
      maxFalseAlarmsPerDay: maxPerDay,
      minControlledEvents: minEvents,
      observationHours: observation,
      maxLatencySeconds: maxLatency,
    );
  }

  // ── Step 3: readiness ────────────────────────────────────────────────────

  Widget _buildReadinessStep(
    ValidationWizardState state,
    AppLocalizations l10n,
  ) {
    final check = state.readiness;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _Heading(
          title: l10n.fenceValidationReadinessTitle,
          hint: l10n.fenceValidationReadinessHint,
        ),
        if (check == null)
          const Padding(
            padding: EdgeInsets.symmetric(vertical: AppSpacing.xl),
            child: Center(child: CircularProgressIndicator(strokeWidth: 2)),
          )
        else ...[
          for (final item in check.items) _CheckRow(item: item, l10n: l10n),
          _VerdictBanner(check: check, l10n: l10n),
        ],
        if (state.error != null)
          Padding(
            padding: const EdgeInsets.only(top: AppSpacing.sm),
            child: Text(
              l10n.fenceValidationCheckFailed(state.error!),
              style: const TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w700,
                color: AppColors.dangerStrong,
              ),
            ),
          ),
      ],
    );
  }

  // ── Footer ───────────────────────────────────────────────────────────────

  Widget _footer(ValidationWizardState state, AppLocalizations l10n) {
    switch (state.step) {
      case ValidationWizardStep.site:
        return _PrimaryButton(
          buttonKey: 'wizard-next',
          label: l10n.fenceValidationNext,
          onPressed: state.selectedFenceId == null ? null : _next,
        );
      case ValidationWizardStep.params:
        return Row(
          children: [
            Expanded(
              child: _GhostButton(
                buttonKey: 'wizard-prev',
                label: l10n.fenceValidationPrev,
                onPressed: state.busy
                    ? null
                    : () => ref
                          .read(
                            fenceValidationWizardControllerProvider.notifier,
                          )
                          .back(),
              ),
            ),
            const SizedBox(width: 9),
            Expanded(
              child: _PrimaryButton(
                buttonKey: 'wizard-next',
                label: l10n.fenceValidationNext,
                busy: state.busy,
                onPressed: state.busy || state.participantIds.isEmpty
                    ? null
                    : _next,
              ),
            ),
          ],
        );
      case ValidationWizardStep.readiness:
        return Row(
          children: [
            Expanded(
              child: _GhostButton(
                buttonKey: 'wizard-recheck',
                label: l10n.fenceValidationRecheck,
                onPressed: state.busy ? null : _recheck,
              ),
            ),
            const SizedBox(width: 9),
            Expanded(
              child: _PrimaryButton(
                buttonKey: 'wizard-start',
                label: state.willForce
                    ? l10n.fenceValidationForceStart
                    : l10n.fenceValidationStart,
                busy: state.busy,
                onPressed: state.canStart ? _start : null,
              ),
            ),
          ],
        );
    }
  }
}

// ── Shared step chrome ─────────────────────────────────────────────────────

class _Heading extends StatelessWidget {
  const _Heading({required this.title, required this.hint});

  final String title;
  final String hint;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          title,
          style: const TextStyle(
            fontSize: 15,
            fontWeight: FontWeight.w800,
            color: AppColors.textPrimary,
          ),
        ),
        const SizedBox(height: 5),
        Text(
          hint,
          style: const TextStyle(
            fontSize: 10.5,
            color: AppColors.textSecondary,
            height: 1.5,
          ),
        ),
        const SizedBox(height: AppSpacing.md),
      ],
    );
  }
}

class _Steps extends StatelessWidget {
  const _Steps({required this.current});

  final int current;

  static const _labels = <String>[
    'fenceValidationStepSite',
    'fenceValidationStepParams',
    'fenceValidationStepReadiness',
  ];

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final labels = [
      l10n.fenceValidationStepSite,
      l10n.fenceValidationStepParams,
      l10n.fenceValidationStepReadiness,
    ];
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 6, 14, 14),
      child: Row(
        children: [
          for (var index = 0; index < labels.length; index++) ...[
            _StepBadge(
              index: index,
              current: current,
              label: labels[index],
              semanticsLabel: _labels[index],
            ),
            if (index < labels.length - 1)
              Expanded(
                child: Container(
                  height: 1.5,
                  margin: const EdgeInsets.symmetric(horizontal: 7),
                  color: index < current ? AppColors.success : AppColors.border,
                ),
              ),
          ],
        ],
      ),
    );
  }
}

class _StepBadge extends StatelessWidget {
  const _StepBadge({
    required this.index,
    required this.current,
    required this.label,
    required this.semanticsLabel,
  });

  final int index;
  final int current;
  final String label;
  final String semanticsLabel;

  @override
  Widget build(BuildContext context) {
    final done = index < current;
    final now = index == current;
    final circleColor = done
        ? AppColors.successSoft
        : now
        ? AppColors.primary
        : AppColors.surfaceMuted;
    final foreground = done
        ? AppColors.successStrong
        : now
        ? Colors.white
        : AppColors.textSecondary;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          key: Key('wizard-step-$semanticsLabel'),
          width: 17,
          height: 17,
          alignment: Alignment.center,
          decoration: BoxDecoration(color: circleColor, shape: BoxShape.circle),
          child: done
              ? Icon(Icons.check, size: 10, color: foreground)
              : Text(
                  '${index + 1}',
                  style: TextStyle(
                    fontSize: 9,
                    fontWeight: FontWeight.w800,
                    color: foreground,
                  ),
                ),
        ),
        const SizedBox(width: 5),
        Text(
          label,
          style: TextStyle(
            fontSize: 10,
            fontWeight: FontWeight.w700,
            color: now ? AppColors.primaryDark : AppColors.textSecondary,
          ),
        ),
      ],
    );
  }
}

class _OptionCard extends StatelessWidget {
  const _OptionCard({
    super.key,
    required this.selected,
    required this.icon,
    required this.title,
    required this.description,
    this.badge,
    this.onTap,
  });

  final bool selected;
  final IconData icon;
  final String title;
  final String description;
  final String? badge;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      behavior: HitTestBehavior.opaque,
      child: Container(
        padding: const EdgeInsets.all(AppSpacing.md),
        decoration: BoxDecoration(
          color: selected
              ? AppColors.primarySoft.withValues(alpha: 0.55)
              : AppColors.surfaceAlt,
          border: Border.all(
            color: selected ? AppColors.primary : AppColors.border,
            width: 1.5,
          ),
          borderRadius: AppRadius.mdAll,
          boxShadow: AppShadows.card,
        ),
        child: Row(
          children: [
            Container(
              width: 34,
              height: 34,
              decoration: const BoxDecoration(
                color: AppColors.primarySoft,
                borderRadius: AppRadius.smAll,
              ),
              child: Icon(icon, size: 16, color: AppColors.primaryDark),
            ),
            const SizedBox(width: 11),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Flexible(
                        child: Text(
                          title,
                          style: const TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w800,
                            color: AppColors.textPrimary,
                          ),
                        ),
                      ),
                      if (badge != null) ...[
                        const SizedBox(width: 6),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 5,
                            vertical: 1.5,
                          ),
                          decoration: BoxDecoration(
                            color: AppColors.successSoft,
                            borderRadius: BorderRadius.circular(4),
                          ),
                          child: Text(
                            badge!,
                            style: const TextStyle(
                              fontSize: 8.5,
                              fontWeight: FontWeight.w800,
                              color: AppColors.successStrong,
                            ),
                          ),
                        ),
                      ],
                    ],
                  ),
                  const SizedBox(height: 3),
                  Text(
                    description,
                    style: const TextStyle(
                      fontSize: 10,
                      color: AppColors.textSecondary,
                      height: 1.45,
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(width: AppSpacing.sm),
            Container(
              width: 17,
              height: 17,
              alignment: Alignment.center,
              decoration: BoxDecoration(
                color: selected ? AppColors.primary : Colors.transparent,
                shape: BoxShape.circle,
                border: Border.all(
                  color: selected ? AppColors.primary : AppColors.border,
                  width: 1.5,
                ),
              ),
              child: selected
                  ? const Icon(Icons.check, size: 11, color: Colors.white)
                  : null,
            ),
          ],
        ),
      ),
    );
  }
}

class _FenceTile extends StatelessWidget {
  const _FenceTile({
    required this.fence,
    required this.selected,
    required this.onTap,
  });

  final FenceItem fence;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      key: Key('wizard-fence-${fence.id}'),
      onTap: onTap,
      behavior: HitTestBehavior.opaque,
      child: Container(
        margin: const EdgeInsets.only(bottom: 7),
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
        decoration: BoxDecoration(
          color: selected
              ? AppColors.primarySoft.withValues(alpha: 0.55)
              : AppColors.surfaceAlt,
          border: Border.all(
            color: selected ? AppColors.primary : AppColors.border,
          ),
          borderRadius: AppRadius.smAll,
          boxShadow: AppShadows.card,
        ),
        child: Row(
          children: [
            Icon(
              Icons.crop_square,
              size: 15,
              color: selected ? AppColors.primaryDark : AppColors.textSecondary,
            ),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                fence.name,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w700,
                  color: AppColors.textPrimary,
                ),
              ),
            ),
            Text(
              '${fence.areaHectares.toStringAsFixed(1)} ha',
              style: const TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w600,
                color: AppColors.textSecondary,
              ),
            ),
            if (selected) ...[
              const SizedBox(width: 6),
              const Icon(
                Icons.check_circle,
                size: 14,
                color: AppColors.primary,
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _FenceEmpty extends StatelessWidget {
  const _FenceEmpty({required this.l10n, required this.onReload});

  final AppLocalizations l10n;
  final VoidCallback onReload;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(AppSpacing.md),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        border: Border.all(color: AppColors.border),
        borderRadius: AppRadius.mdAll,
      ),
      child: Row(
        children: [
          Expanded(
            child: Text(
              l10n.fenceValidationNoFence,
              style: const TextStyle(
                fontSize: 10.5,
                color: AppColors.textSecondary,
              ),
            ),
          ),
          TextButton(
            key: const Key('wizard-reload-fences'),
            onPressed: onReload,
            child: Text(
              l10n.fenceValidationReloadFences,
              style: const TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w700,
                color: AppColors.primary,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _FencePreview extends StatelessWidget {
  const _FencePreview({required this.fence});

  final FenceItem fence;

  @override
  Widget build(BuildContext context) {
    final valid = fence.points.length >= 3;
    return ClipRRect(
      borderRadius: AppRadius.mdAll,
      child: SizedBox(
        // Taller preview so the fence silhouette is readable at a glance.
        height: 220,
        child: valid
            ? FlutterMap(
                options: MapOptions(
                  initialCameraFit: CameraFit.bounds(
                    bounds: LatLngBounds.fromPoints(fence.points),
                    padding: const EdgeInsets.all(24),
                  ),
                  interactionOptions: const InteractionOptions(
                    flags: InteractiveFlag.none,
                  ),
                ),
                children: [
                  TileLayer(
                    urlTemplate: MapConfig.tileUrlTemplate,
                    userAgentPackageName: 'com.smartlivestock.demo',
                  ),
                  PolygonLayer(
                    polygons: [
                      Polygon(
                        points: fence.points,
                        color: AppColors.primary.withValues(alpha: 0.15),
                        borderColor: AppColors.primary,
                        borderStrokeWidth: 2,
                      ),
                    ],
                  ),
                ],
              )
            : Container(
                color: AppColors.mapGreen,
                alignment: Alignment.center,
                child: const Icon(
                  Icons.map_outlined,
                  size: 26,
                  color: AppColors.primaryDark,
                ),
              ),
      ),
    );
  }
}

class _FenceMeta extends StatelessWidget {
  const _FenceMeta({required this.fence, required this.l10n});

  final FenceItem fence;
  final AppLocalizations l10n;

  @override
  Widget build(BuildContext context) {
    final rows = <List<(String, String)>>[
      [
        (l10n.fenceValidationFenceLabel, fence.name),
        (
          l10n.fenceValidationAreaLabel,
          '${fence.areaHectares.toStringAsFixed(1)} ha',
        ),
      ],
      [
        (l10n.fenceValidationPerimeterLabel, _perimeter(fence.points)),
        (l10n.fenceValidationBufferLabel, '50 m'),
      ],
      [
        (l10n.fenceValidationModeLabel, l10n.fenceValidationModeStandard),
        (l10n.fenceValidationSourceLabel, l10n.fenceValidationSourceExisting),
      ],
    ];
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 9),
      decoration: BoxDecoration(
        color: AppColors.surfaceAlt,
        border: Border.all(color: AppColors.border),
        borderRadius: AppRadius.mdAll,
        boxShadow: AppShadows.card,
      ),
      child: Column(
        children: [
          for (final row in rows)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 2.5),
              child: Row(
                children: [
                  for (final cell in row)
                    Expanded(
                      child: Text.rich(
                        TextSpan(
                          text: '${cell.$1} ',
                          style: const TextStyle(
                            fontSize: 10,
                            color: AppColors.textSecondary,
                          ),
                          children: [
                            TextSpan(
                              text: cell.$2,
                              style: const TextStyle(
                                fontSize: 10.5,
                                fontWeight: FontWeight.w700,
                                color: AppColors.textPrimary,
                              ),
                            ),
                          ],
                        ),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                ],
              ),
            ),
        ],
      ),
    );
  }

  static String _perimeter(List<LatLng> points) {
    if (points.length < 2) return '—';
    const distance = Distance();
    var meters = 0.0;
    for (var index = 0; index < points.length; index++) {
      meters += distance.as(
        LengthUnit.Meter,
        points[index],
        points[(index + 1) % points.length],
      );
    }
    if (meters >= 1000) return '${(meters / 1000).toStringAsFixed(1)} km';
    return '${meters.round()} m';
  }
}

class _InfoTip extends StatelessWidget {
  const _InfoTip({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 9),
      decoration: const BoxDecoration(
        color: AppColors.infoSoft,
        borderRadius: AppRadius.smAll,
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Icon(Icons.info_outline, size: 13, color: AppColors.infoStrong),
          const SizedBox(width: 6),
          Expanded(
            child: Text(
              text,
              style: const TextStyle(
                fontSize: 10,
                color: AppColors.infoStrong,
                height: 1.45,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _OptionsError extends StatelessWidget {
  const _OptionsError({required this.error, required this.onReload});

  final String error;
  final VoidCallback onReload;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Row(
      children: [
        Expanded(
          child: Text(
            l10n.fenceValidationCheckFailed(error),
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(fontSize: 10, color: AppColors.dangerStrong),
          ),
        ),
        TextButton(
          key: const Key('wizard-reload-options'),
          onPressed: onReload,
          child: Text(
            l10n.fenceValidationRetry,
            style: const TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w700,
              color: AppColors.primary,
            ),
          ),
        ),
      ],
    );
  }
}

class _ParamField extends StatelessWidget {
  const _ParamField({
    required this.fieldKey,
    required this.label,
    required this.controller,
    required this.suffix,
    this.decimal = false,
    this.width,
  });

  final String fieldKey;
  final String label;
  final TextEditingController controller;
  final String suffix;
  final bool decimal;
  final double? width;

  @override
  Widget build(BuildContext context) {
    final field = SizedBox(
      height: 56,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
        decoration: BoxDecoration(
          color: AppColors.surfaceAlt,
          border: Border.all(color: AppColors.border),
          borderRadius: AppRadius.smAll,
          boxShadow: AppShadows.card,
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                fontSize: 8.5,
                fontWeight: FontWeight.w600,
                color: AppColors.textSecondary,
              ),
            ),
            Expanded(
              child: TextField(
                key: Key(fieldKey),
                controller: controller,
                keyboardType: TextInputType.numberWithOptions(decimal: decimal),
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w800,
                  color: AppColors.primaryDark,
                ),
                decoration: InputDecoration(
                  isDense: true,
                  border: InputBorder.none,
                  contentPadding: EdgeInsets.zero,
                  suffixText: suffix,
                  suffixStyle: const TextStyle(
                    fontSize: 9,
                    fontWeight: FontWeight.w600,
                    color: AppColors.textSecondary,
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
    if (width == null) return field;
    return SizedBox(width: width, child: field);
  }
}

class _ParticipantChip extends StatelessWidget {
  const _ParticipantChip({
    required this.livestock,
    required this.selected,
    required this.onTap,
  });

  final LivestockOption livestock;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      key: Key('wizard-participant-${livestock.id}'),
      onTap: onTap,
      behavior: HitTestBehavior.opaque,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
        decoration: BoxDecoration(
          color: selected ? AppColors.primarySoft : AppColors.surfaceAlt,
          border: Border.all(
            color: selected ? AppColors.primary : AppColors.border,
          ),
          borderRadius: AppRadius.smAll,
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (selected) ...[
              const Icon(Icons.check, size: 12, color: AppColors.primaryDark),
              const SizedBox(width: 4),
            ],
            Text(
              livestock.code,
              style: const TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w700,
                color: AppColors.textPrimary,
              ),
            ),
            if (livestock.breed != null && livestock.breed!.isNotEmpty)
              Text(
                ' · ${livestock.breed}',
                style: const TextStyle(
                  fontSize: 9,
                  color: AppColors.textSecondary,
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _CheckRow extends StatelessWidget {
  const _CheckRow({required this.item, required this.l10n});

  final ReadinessItem item;
  final AppLocalizations l10n;

  @override
  Widget build(BuildContext context) {
    final failed = !item.passed;
    return Container(
      margin: const EdgeInsets.only(bottom: AppSpacing.sm),
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
      decoration: BoxDecoration(
        color: failed
            ? AppColors.dangerSoft.withValues(alpha: 0.5)
            : AppColors.surfaceAlt,
        border: Border.all(
          color: failed
              ? AppColors.danger.withValues(alpha: 0.45)
              : AppColors.border,
        ),
        borderRadius: AppRadius.mdAll,
        boxShadow: AppShadows.card,
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 22,
            height: 22,
            decoration: BoxDecoration(
              color: failed ? AppColors.dangerSoft : AppColors.successSoft,
              shape: BoxShape.circle,
            ),
            child: Icon(
              failed ? Icons.close : Icons.check,
              size: 13,
              color: failed ? AppColors.dangerStrong : AppColors.successStrong,
            ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Flexible(
                      child: Text(
                        item.name,
                        style: const TextStyle(
                          fontSize: 12.5,
                          fontWeight: FontWeight.w800,
                          color: AppColors.textPrimary,
                        ),
                      ),
                    ),
                    const SizedBox(width: 6),
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 5,
                        vertical: 1,
                      ),
                      decoration: BoxDecoration(
                        color: item.isHardGate
                            ? AppColors.primarySoft
                            : AppColors.infoSoft,
                        borderRadius: BorderRadius.circular(4),
                      ),
                      child: Text(
                        item.isHardGate
                            ? l10n.fenceValidationHardGate
                            : l10n.fenceValidationSoftGate,
                        style: TextStyle(
                          fontSize: 8.5,
                          fontWeight: FontWeight.w700,
                          color: item.isHardGate
                              ? AppColors.primaryDark
                              : AppColors.infoStrong,
                        ),
                      ),
                    ),
                    const Spacer(),
                    Text(
                      _value(l10n),
                      style: TextStyle(
                        fontSize: 9.5,
                        fontWeight: FontWeight.w700,
                        color: failed
                            ? AppColors.dangerStrong
                            : AppColors.successStrong,
                      ),
                    ),
                  ],
                ),
                if (item.detail != null && item.detail!.isNotEmpty) ...[
                  const SizedBox(height: 3),
                  Text(
                    item.detail!,
                    style: TextStyle(
                      fontSize: 10,
                      height: 1.45,
                      color: failed
                          ? AppColors.dangerStrong
                          : AppColors.textSecondary,
                    ),
                  ),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }

  String _value(AppLocalizations l10n) {
    switch (item.key) {
      case 'GEOMETRY':
      case 'AREA':
      case 'FENCE_INDEPENDENCE':
        return item.passed
            ? l10n.fenceValidationPassed
            : l10n.fenceValidationNotPassed;
      case 'DEVICE_ONLINE':
        final match = RegExp(
          r'online=(\d+)\s*/\s*(\d+)',
        ).firstMatch(item.value ?? '');
        if (match != null) return '${match.group(1)} / ${match.group(2)}';
        return item.passed
            ? l10n.fenceValidationPassed
            : l10n.fenceValidationNotPassed;
      case 'GPS_ACCURACY':
        final match = RegExp(r'median=([\d.]+)m').firstMatch(item.value ?? '');
        if (match != null) return '${match.group(1)} m';
        return l10n.fenceValidationGpsInsufficient;
      default:
        return item.passed
            ? l10n.fenceValidationPassed
            : l10n.fenceValidationNotPassed;
    }
  }
}

class _VerdictBanner extends StatelessWidget {
  const _VerdictBanner({required this.check, required this.l10n});

  final ReadinessCheck check;
  final AppLocalizations l10n;

  @override
  Widget build(BuildContext context) {
    final Color background;
    final Color foreground;
    final IconData icon;
    final String title;
    final String description;
    if (check.blocked) {
      background = AppColors.dangerSoft;
      foreground = AppColors.dangerStrong;
      icon = Icons.error_outline;
      title = l10n.fenceValidationHardBlockedBanner(check.hardFailures.length);
      description = l10n.fenceValidationReadinessHint;
    } else if (check.forced) {
      background = AppColors.warningSoft;
      foreground = AppColors.warningStrong;
      icon = Icons.warning_amber_outlined;
      title = l10n.fenceValidationSoftForcedBanner(check.softFailures.length);
      description = l10n.fenceValidationReadinessHint;
    } else {
      background = AppColors.successSoft;
      foreground = AppColors.successStrong;
      icon = Icons.verified_outlined;
      title = l10n.fenceValidationAllPassedBanner;
      description = l10n.fenceValidationReadinessHint;
    }
    return Container(
      key: const Key('wizard-verdict'),
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
      decoration: BoxDecoration(
        color: background,
        borderRadius: AppRadius.mdAll,
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icon, size: 16, color: foreground),
          const SizedBox(width: 9),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        title,
                        style: TextStyle(
                          fontSize: 12.5,
                          fontWeight: FontWeight.w800,
                          color: foreground,
                        ),
                      ),
                    ),
                    if (check.forced) ...[
                      const SizedBox(width: 6),
                      const ValidationStatusChip(
                        key: Key('wizard-forced-badge'),
                        status: ValidationChipStatus.forced,
                      ),
                    ],
                  ],
                ),
                const SizedBox(height: 2),
                Text(
                  description,
                  style: TextStyle(
                    fontSize: 10,
                    height: 1.45,
                    color: foreground.withValues(alpha: 0.85),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _PrimaryButton extends StatelessWidget {
  const _PrimaryButton({
    required this.buttonKey,
    required this.label,
    required this.onPressed,
    this.busy = false,
  });

  final String buttonKey;
  final String label;
  final VoidCallback? onPressed;
  final bool busy;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 44,
      child: ElevatedButton(
        key: Key(buttonKey),
        onPressed: onPressed,
        style: ElevatedButton.styleFrom(
          elevation: 0,
          backgroundColor: AppColors.primary,
          foregroundColor: Colors.white,
          disabledBackgroundColor: AppColors.surfaceMuted,
          disabledForegroundColor: const Color(0xFFA9AFA9),
          shape: const RoundedRectangleBorder(borderRadius: AppRadius.smAll),
          textStyle: const TextStyle(fontSize: 13, fontWeight: FontWeight.w800),
        ),
        child: busy
            ? const SizedBox(
                width: 16,
                height: 16,
                child: CircularProgressIndicator(
                  strokeWidth: 2,
                  color: Colors.white,
                ),
              )
            : Text(label),
      ),
    );
  }
}

class _GhostButton extends StatelessWidget {
  const _GhostButton({
    required this.buttonKey,
    required this.label,
    required this.onPressed,
  });

  final String buttonKey;
  final String label;
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 44,
      child: OutlinedButton(
        key: Key(buttonKey),
        onPressed: onPressed,
        style: OutlinedButton.styleFrom(
          foregroundColor: AppColors.textSecondary,
          backgroundColor: AppColors.surface,
          side: const BorderSide(color: AppColors.border),
          shape: const RoundedRectangleBorder(borderRadius: AppRadius.smAll),
          textStyle: const TextStyle(fontSize: 13, fontWeight: FontWeight.w800),
        ),
        child: Text(label),
      ),
    );
  }
}
