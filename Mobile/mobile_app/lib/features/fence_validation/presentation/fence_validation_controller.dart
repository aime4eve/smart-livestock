// Riverpod controllers for the fence-validation entry/list/wizard.
//
// Both controllers are farm-scoped: `build()` starts with `watchActiveFarmId()`
// so switching farms rebuilds and reloads (AGENTS.md §5).
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/api/farm_scoped_controller.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/data/fence_validation_api_repository.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_models.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/domain/fence_validation_repository.dart';

final fenceValidationRepositoryProvider = Provider<FenceValidationRepository>((
  ref,
) {
  return const FenceValidationApiRepository();
});

class FenceValidationListState {
  const FenceValidationListState({
    required this.active,
    required this.history,
    required this.total,
    this.activeReport,
  });

  final ValidationSession? active;
  final List<ValidationSession> history;
  final ValidationReport? activeReport;
  final int total;

  bool get isEmpty => active == null && history.isEmpty;
}

/// Loads `/active` and the history page in parallel with the live report needed
/// by the in-progress card (detect rate / P95 / unalerted count).
class FenceValidationListController
    extends FarmScopedAsyncNotifier<FenceValidationListState> {
  @override
  Future<FenceValidationListState> build() async {
    final farmId = watchActiveFarmId();
    if (farmId == null) {
      // Platform/B2B shells have no active farm; nothing to load.
      return const FenceValidationListState(
        active: null,
        history: [],
        total: 0,
      );
    }
    return _load();
  }

  Future<FenceValidationListState> _load() async {
    final repository = ref.read(fenceValidationRepositoryProvider);
    final active = await repository.active();
    final page = await repository.listSessions();

    ValidationReport? report;
    if (active != null) {
      try {
        report = await repository.report(active.id);
      } catch (_) {
        // The live card degrades to 0 metrics; a report failure must not hide
        // the active session itself.
        report = null;
      }
    }

    final history = page.items.where((session) => session.isHistory).toList();
    history.sort((a, b) {
      final left = a.displayStart ?? DateTime.fromMillisecondsSinceEpoch(0);
      final right = b.displayStart ?? DateTime.fromMillisecondsSinceEpoch(0);
      return right.compareTo(left);
    });

    return FenceValidationListState(
      active: active,
      history: history,
      activeReport: report,
      total: page.total,
    );
  }

  Future<void> refresh() async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(_load);
  }
}

final fenceValidationListControllerProvider =
    AsyncNotifierProvider<
      FenceValidationListController,
      FenceValidationListState
    >(FenceValidationListController.new);

enum ValidationWizardStep { site, params, readiness }

class ValidationWizardState {
  const ValidationWizardState({
    this.step = ValidationWizardStep.site,
    this.fences = const [],
    this.livestock = const [],
    this.fencesLoading = true,
    this.livestockLoading = true,
    this.selectedFenceId,
    this.params = const ValidationParams(),
    this.participantIds = const {},
    this.session,
    this.readiness,
    this.busy = false,
    this.optionsError,
    this.error,
  });

  final ValidationWizardStep step;
  final List<FenceItem> fences;
  final List<LivestockOption> livestock;
  final bool fencesLoading;
  final bool livestockLoading;
  final int? selectedFenceId;
  final ValidationParams params;
  final Set<int> participantIds;
  final ValidationSession? session;
  final ReadinessCheck? readiness;
  final bool busy;
  final String? optionsError;
  final String? error;

  FenceItem? get selectedFence {
    final id = selectedFenceId;
    if (id == null) return null;
    for (final fence in fences) {
      if (fence.id == id.toString()) return fence;
    }
    return null;
  }

  bool get canStart {
    final check = readiness;
    return !busy && session != null && check != null && !check.blocked;
  }

  bool get willForce => readiness?.forced ?? false;

  ValidationWizardState copyWith({
    ValidationWizardStep? step,
    List<FenceItem>? fences,
    List<LivestockOption>? livestock,
    bool? fencesLoading,
    bool? livestockLoading,
    Object? selectedFenceId = _unset,
    ValidationParams? params,
    Set<int>? participantIds,
    Object? session = _unset,
    Object? readiness = _unset,
    bool? busy,
    Object? optionsError = _unset,
    Object? error = _unset,
  }) => ValidationWizardState(
    step: step ?? this.step,
    fences: fences ?? this.fences,
    livestock: livestock ?? this.livestock,
    fencesLoading: fencesLoading ?? this.fencesLoading,
    livestockLoading: livestockLoading ?? this.livestockLoading,
    selectedFenceId: identical(selectedFenceId, _unset)
        ? this.selectedFenceId
        : selectedFenceId as int?,
    params: params ?? this.params,
    participantIds: participantIds ?? this.participantIds,
    session: identical(session, _unset)
        ? this.session
        : session as ValidationSession?,
    readiness: identical(readiness, _unset)
        ? this.readiness
        : readiness as ReadinessCheck?,
    busy: busy ?? this.busy,
    optionsError: identical(optionsError, _unset)
        ? this.optionsError
        : optionsError as String?,
    error: identical(error, _unset) ? this.error : error as String?,
  );
}

const Object _unset = Object();

/// Owns the 3-step wizard form state. Side effects return a user-facing error
/// string (already localized) so the page can show it in a SnackBar while the
/// inline error banner stays in state.
class FenceValidationWizardController
    extends FarmScopedNotifier<ValidationWizardState> {
  @override
  ValidationWizardState build() {
    final farmId = watchActiveFarmId();
    if (farmId == null) {
      return const ValidationWizardState(
        fencesLoading: false,
        livestockLoading: false,
      );
    }
    Future.microtask(loadOptions);
    return const ValidationWizardState();
  }

  Future<void> loadOptions() async {
    state = state.copyWith(
      fencesLoading: true,
      livestockLoading: true,
      optionsError: null,
    );
    final repository = ref.read(fenceValidationRepositoryProvider);
    try {
      final results = await Future.wait([
        repository.listFences(),
        repository.listLivestock(),
      ]);
      final fences = results[0] as List<FenceItem>;
      final livestock = results[1] as List<LivestockOption>;
      state = state.copyWith(
        fences: fences,
        livestock: livestock,
        fencesLoading: false,
        livestockLoading: false,
        optionsError: null,
        selectedFenceId: _stillExists(state.selectedFenceId, fences)
            ? state.selectedFenceId
            : null,
      );
    } catch (e) {
      state = state.copyWith(
        fencesLoading: false,
        livestockLoading: false,
        optionsError: e.toString(),
      );
    }
  }

  void selectFence(int fenceId) {
    state = state.copyWith(selectedFenceId: fenceId, error: null);
  }

  void applyParams(ValidationParams params) {
    state = state.copyWith(params: params, error: null);
  }

  void toggleParticipant(int livestockId) {
    final next = Set<int>.from(state.participantIds);
    if (!next.add(livestockId)) next.remove(livestockId);
    state = state.copyWith(participantIds: next, error: null);
  }

  Future<String?> goNext() async {
    if (state.busy) return null;
    switch (state.step) {
      case ValidationWizardStep.site:
        if (state.selectedFenceId == null) return _siteRequired;
        state = state.copyWith(step: ValidationWizardStep.params, error: null);
        return null;
      case ValidationWizardStep.params:
        return _submitForm();
      case ValidationWizardStep.readiness:
        return null;
    }
  }

  void back() {
    switch (state.step) {
      case ValidationWizardStep.site:
        return;
      case ValidationWizardStep.params:
        state = state.copyWith(step: ValidationWizardStep.site, error: null);
        return;
      case ValidationWizardStep.readiness:
        // Going back invalidates nothing by itself; the next "下一步" patches
        // the session and re-runs readiness, so a stale verdict can never leak
        // into start().
        state = state.copyWith(step: ValidationWizardStep.params, error: null);
        return;
    }
  }

  Future<String?> _submitForm() async {
    final fenceId = state.selectedFenceId;
    if (fenceId == null) return _siteRequired;
    if (state.participantIds.isEmpty) return _participantsRequired;

    state = state.copyWith(busy: true, error: null);
    final repository = ref.read(fenceValidationRepositoryProvider);
    try {
      var session = state.session;
      if (session == null) {
        session = await repository.createSession(
          siteFenceId: fenceId,
          participantLivestockIds: state.participantIds.toList(growable: false),
          params: state.params,
        );
      } else {
        session = await repository.patchSession(
          sessionId: session.id,
          siteFenceId: fenceId,
          participantLivestockIds: state.participantIds.toList(growable: false),
          params: state.params,
        );
      }
      final readiness = await repository.readinessCheck(session.id);
      state = state.copyWith(
        session: session,
        readiness: readiness,
        step: ValidationWizardStep.readiness,
        busy: false,
        error: null,
      );
      return null;
    } catch (e) {
      state = state.copyWith(busy: false, error: e.toString());
      return e.toString();
    }
  }

  Future<String?> recheck() async {
    final session = state.session;
    if (session == null) return _siteRequired;
    state = state.copyWith(busy: true, error: null);
    try {
      final readiness = await ref
          .read(fenceValidationRepositoryProvider)
          .readinessCheck(session.id);
      state = state.copyWith(readiness: readiness, busy: false, error: null);
      return null;
    } catch (e) {
      state = state.copyWith(busy: false, error: e.toString());
      return e.toString();
    }
  }

  /// Called when the user closes the wizard after a session was created but
  /// before start; leaves no DRAFT behind to block the next creation.
  Future<void> abandonDraft() async {
    final session = state.session;
    if (session == null ||
        session.status.isActive ||
        session.status.isHistory) {
      return;
    }
    try {
      await ref
          .read(fenceValidationRepositoryProvider)
          .abortSession(session.id);
      state = state.copyWith(session: null, readiness: null);
    } catch (_) {
      // Best effort: navigation must not be blocked by cleanup failure.
    }
  }

  Future<String?> start() async {
    final session = state.session;
    final readiness = state.readiness;
    if (session == null || readiness == null) return _readinessRequired;
    if (readiness.blocked) return _readinessBlocked;
    state = state.copyWith(busy: true, error: null);
    try {
      final started = await ref
          .read(fenceValidationRepositoryProvider)
          .startSession(session.id);
      state = state.copyWith(session: started, busy: false, error: null);
      return null;
    } catch (e) {
      state = state.copyWith(busy: false, error: e.toString());
      return e.toString();
    }
  }
}

bool _stillExists(int? id, List<FenceItem> fences) {
  if (id == null) return false;
  return fences.any((fence) => fence.id == id.toString());
}

// The controller cannot use `AppLocalizations.of(context)`, so validation
// messages come from the app-wide `L10n.instance` (same locale as the UI).
String get _siteRequired => L10n.instance.fenceValidationSiteRequired;
String get _participantsRequired =>
    L10n.instance.fenceValidationParticipantsRequired;
String get _readinessRequired => L10n.instance.fenceValidationReadinessRequired;
String get _readinessBlocked => L10n.instance.fenceValidationReadinessBlocked;

final fenceValidationWizardControllerProvider =
    NotifierProvider<FenceValidationWizardController, ValidationWizardState>(
      FenceValidationWizardController.new,
    );
