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
import 'package:hkt_livestock_agentic/features/livestock/data/map_api_repository.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';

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
    this.pending = const [],
  });

  final ValidationSession? active;
  final List<ValidationSession> history;

  /// Started-but-not-yet-RUNNING sessions (DRAFT/READY). The wizard creates
  /// them as soon as the site step completes, so a user who closes the wizard
  /// at the readiness step leaves one behind; without surfacing them here the
  /// session stays invisible while `/active` still refuses to start another.
  final List<ValidationSession> pending;

  final ValidationReport? activeReport;
  final int total;

  bool get isEmpty => active == null && history.isEmpty && pending.isEmpty;

  /// One validation session per farm at a time: the create button stays hidden
  /// while a live or pending session exists, instead of failing with 409.
  bool get canCreateAnother => active == null && pending.isEmpty;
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
        pending: [],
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
    final pending = page.items
        .where((session) => !session.isHistory && !session.status.isActive)
        .toList();
    history.sort((a, b) {
      final left = a.displayStart ?? DateTime.fromMillisecondsSinceEpoch(0);
      final right = b.displayStart ?? DateTime.fromMillisecondsSinceEpoch(0);
      return right.compareTo(left);
    });

    return FenceValidationListState(
      active: active,
      history: history,
      pending: pending,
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
      state = state.copyWith(
          busy: false, error: userFacingErrorMessage(e, L10n.instance));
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
      state = state.copyWith(
          busy: false, error: userFacingErrorMessage(e, L10n.instance));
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
      state = state.copyWith(
          busy: false, error: userFacingErrorMessage(e, L10n.instance));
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

/// Data needed by the detail page (process + report tabs).
class FenceValidationDetailState {
  const FenceValidationDetailState({
    this.session,
    this.report,
    this.fence,
    this.trajectory = const [],
    this.alerts = const [],
    this.reviewVerdicts = const {},
    this.busy = false,
  });

  final ValidationSession? session;
  final ValidationReport? report;
  final FenceItem? fence;
  final List<GpsPoint> trajectory;
  final List<ValidationAlertCandidate> alerts;
  final Map<int, String> reviewVerdicts;
  final bool busy;

  ValidationSession? get currentSession => session ?? report?.session;

  bool get isActive => currentSession?.isActive ?? false;

  List<ValidationParticipant> get participants {
    final rows = report?.participants ?? const <ValidationParticipant>[];
    if (rows.isNotEmpty) return rows;
    // Fallback for sessions whose report is not available yet.
    return (currentSession?.participantLivestockIds ?? const <int>[])
        .map((id) => ValidationParticipant(livestockId: id, livestockCode: ''))
        .toList(growable: false);
  }

  FenceValidationDetailState copyWith({
    ValidationSession? session,
    ValidationReport? report,
    FenceItem? fence,
    List<GpsPoint>? trajectory,
    List<ValidationAlertCandidate>? alerts,
    Map<int, String>? reviewVerdicts,
    bool? busy,
  }) {
    return FenceValidationDetailState(
      session: session ?? this.session,
      report: report ?? this.report,
      fence: fence ?? this.fence,
      trajectory: trajectory ?? this.trajectory,
      alerts: alerts ?? this.alerts,
      reviewVerdicts: reviewVerdicts ?? this.reviewVerdicts,
      busy: busy ?? this.busy,
    );
  }
}

/// Map/GPS access for the detail map card. Tests override this provider.
final fenceValidationMapRepositoryProvider = Provider<MapApiRepository>(
  (ref) => const MapApiRepository(),
);

class FenceValidationDetailController
    extends FarmScopedAsyncNotifier<FenceValidationDetailState> {
  FenceValidationDetailController(this.sessionId);

  final int sessionId;

  @override
  Future<FenceValidationDetailState> build() async {
    final farmId = watchActiveFarmId();
    if (farmId == null) return const FenceValidationDetailState();
    return _load();
  }

  Future<FenceValidationDetailState> _load() async {
    final repository = ref.read(fenceValidationRepositoryProvider);
    final session = await repository.sessionDetail(sessionId);
    ValidationReport? report;
    try {
      report = await repository.report(sessionId);
    } catch (_) {
      // A missing/500 report must not hide the process tab.
      report = null;
    }
    FenceItem? fence;
    try {
      final fences = await repository.listFences();
      for (final row in fences) {
        if (row.id == session.siteFenceId?.toString()) {
          fence = row;
          break;
        }
      }
    } catch (_) {
      fence = null;
    }
    var trajectory = const <GpsPoint>[];
    final latestExit = _latestExit(report?.events ?? const []);
    if (latestExit?.livestockId != null) {
      try {
        final points = await ref
            .read(fenceValidationMapRepositoryProvider)
            .loadTrajectory(latestExit!.livestockId.toString());
        trajectory = points.length > 80
            ? points.sublist(points.length - 80)
            : points;
      } catch (_) {
        trajectory = const [];
      }
    }
    var alerts = const <ValidationAlertCandidate>[];
    if (session.status == ValidationSessionStatus.natural ||
        session.status == ValidationSessionStatus.completed) {
      try {
        alerts = await repository.sessionAlerts(sessionId);
      } catch (_) {
        alerts = const [];
      }
    }
    final verdicts = <int, String>{};
    for (final event in report?.events ?? const <ValidationEvent>[]) {
      final alertId = event.matchedAlertId;
      final verdict = event.reviewVerdict;
      if (alertId != null && verdict != null) verdicts[alertId] = verdict;
    }
    // The session-scoped alert list already carries the saved verdicts, so
    // reviews survive a refresh even when no matching report event exists.
    for (final alert in alerts) {
      final verdict = alert.reviewVerdict;
      if (verdict != null) verdicts[alert.alertId] = verdict;
    }
    return FenceValidationDetailState(
      session: session,
      report: report,
      fence: fence,
      trajectory: trajectory,
      alerts: alerts,
      reviewVerdicts: verdicts,
    );
  }

  ValidationEvent? _latestExit(List<ValidationEvent> events) {
    for (final event in events) {
      if (event.isExit && event.livestockId != null) return event;
    }
    return null;
  }

  Future<void> refresh() async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(_load);
  }

  Future<void> _reload() async {
    final next = await _load();
    ref.invalidate(fenceValidationListControllerProvider);
    state = AsyncData(next);
  }

  Future<String?> registerEvent({
    required String kind,
    required int livestockId,
  }) async {
    final current = state.value;
    if (current == null) return null;
    state = AsyncData(current.copyWith(busy: true));
    try {
      await ref
          .read(fenceValidationRepositoryProvider)
          .registerEvent(
            sessionId: sessionId,
            kind: kind,
            livestockId: livestockId,
          );
      await _reload();
      return null;
    } catch (error) {
      state = AsyncData(current.copyWith(busy: false));
      return error.toString();
    }
  }

  Future<String?> reviewL3({
    required int eventId,
    required String l3Verdict,
  }) async {
    final current = state.value;
    if (current == null) return null;
    state = AsyncData(current.copyWith(busy: true));
    try {
      await ref
          .read(fenceValidationRepositoryProvider)
          .l3Review(
            sessionId: sessionId,
            eventId: eventId,
            l3Verdict: l3Verdict,
          );
      await _reload();
      return null;
    } catch (error) {
      state = AsyncData(current.copyWith(busy: false));
      return error.toString();
    }
  }

  Future<String?> reviewAlert({
    required int alertId,
    required String verdict,
  }) async {
    final current = state.value;
    if (current == null) return null;
    state = AsyncData(current.copyWith(busy: true));
    try {
      await ref
          .read(fenceValidationRepositoryProvider)
          .alertReview(
            sessionId: sessionId,
            alertId: alertId,
            verdict: verdict,
          );
      state = AsyncData(
        current.copyWith(
          busy: false,
          reviewVerdicts: {...current.reviewVerdicts, alertId: verdict},
          alerts: [
            for (final alert in current.alerts)
              alert.alertId == alertId ? alert.copyWithReview(verdict) : alert,
          ],
        ),
      );
      return null;
    } catch (error) {
      state = AsyncData(current.copyWith(busy: false));
      return error.toString();
    }
  }

  /// Starts a READY session reached from the pending list (the wizard usually
  /// starts it right after the readiness check; this covers the case where the
  /// user left the wizard at that step).
  Future<String?> start() async {
    return _lifecycle(
      (repository) => repository.startSession(sessionId),
    );
  }

  Future<String?> enterNatural() async {
    return _lifecycle(
      (repository) => repository.enterNatural(sessionId),
    );
  }

  Future<String?> complete() async {
    return _lifecycle(
      (repository) => repository.completeSession(sessionId),
    );
  }

  Future<String?> abort() async {
    final current = state.value;
    if (current == null) return null;
    state = AsyncData(current.copyWith(busy: true));
    try {
      await ref.read(fenceValidationRepositoryProvider).abortSession(sessionId);
      await _reload();
      return null;
    } catch (error) {
      state = AsyncData(current.copyWith(busy: false));
      return error.toString();
    }
  }

  Future<String?> _lifecycle(
    Future<ValidationSession> Function(FenceValidationRepository repository)
    action,
  ) async {
    final current = state.value;
    if (current == null) return null;
    state = AsyncData(current.copyWith(busy: true));
    try {
      await action(ref.read(fenceValidationRepositoryProvider));
      await _reload();
      return null;
    } catch (error) {
      state = AsyncData(current.copyWith(busy: false));
      return error.toString();
    }
  }

  Future<({String? path, String? error})> exportCsv() async {
    try {
      final path = await ref
          .read(fenceValidationRepositoryProvider)
          .reportCsv(sessionId);
      return (path: path, error: null);
    } catch (error) {
      return (path: null, error: userFacingErrorMessage(error, L10n.instance));
    }
  }
}

final fenceValidationDetailControllerProvider =
    AsyncNotifierProvider.family<
      FenceValidationDetailController,
      FenceValidationDetailState,
      int
    >(FenceValidationDetailController.new);

/// State of the two-session report comparison page.
class FenceValidationCompareState {
  const FenceValidationCompareState({
    this.sessions = const [],
    this.sessionA,
    this.sessionB,
    this.result,
    this.busy = false,
  });

  final List<ValidationSession> sessions;
  final ValidationSession? sessionA;
  final ValidationSession? sessionB;
  final ValidationCompareResult? result;
  final bool busy;

  FenceValidationCompareState copyWith({
    List<ValidationSession>? sessions,
    ValidationSession? sessionA,
    ValidationSession? sessionB,
    ValidationCompareResult? result,
    bool? busy,
  }) {
    return FenceValidationCompareState(
      sessions: sessions ?? this.sessions,
      sessionA: sessionA ?? this.sessionA,
      sessionB: sessionB ?? this.sessionB,
      result: result ?? this.result,
      busy: busy ?? this.busy,
    );
  }

  bool get canCompare => sessionA != null && sessionB != null;
}

class FenceValidationCompareController
    extends FarmScopedAsyncNotifier<FenceValidationCompareState> {
  @override
  Future<FenceValidationCompareState> build() async {
    final farmId = watchActiveFarmId();
    if (farmId == null) return const FenceValidationCompareState();
    final repository = ref.read(fenceValidationRepositoryProvider);
    final page = await repository.listSessions(pageSize: 50);
    final rows = [...page.items]
      ..sort((a, b) {
        final left = a.displayStart;
        final right = b.displayStart;
        if (left == null && right == null) return 0;
        if (left == null) return 1;
        if (right == null) return -1;
        return right.compareTo(left);
      });
    final active = rows.where((row) => row.isActive).firstOrNull;
    final history = rows.where((row) => row.isHistory).toList(growable: false);
    final current = active ?? history.firstOrNull;
    ValidationSession? previous;
    if (current != null) {
      for (final row in history) {
        if (row.id != current.id) {
          previous = row;
          break;
        }
      }
    }
    ValidationCompareResult? result;
    if (current != null && previous != null) {
      try {
        result = await repository.compare(a: previous.id, b: current.id);
      } catch (_) {
        result = null;
      }
    }
    return FenceValidationCompareState(
      sessions: rows,
      sessionA: previous,
      sessionB: current,
      result: result,
    );
  }

  Future<String?> selectA(int sessionId) =>
      _select(sessionAId: sessionId, sessionBId: state.value?.sessionB?.id);

  Future<String?> selectB(int sessionId) =>
      _select(sessionAId: state.value?.sessionA?.id, sessionBId: sessionId);

  Future<String?> _select({
    required int? sessionAId,
    required int? sessionBId,
  }) async {
    final current = state.value;
    if (current == null) return null;
    final rows = current.sessions;
    ValidationSession? find(int? id) {
      if (id == null) return null;
      for (final row in rows) {
        if (row.id == id) return row;
      }
      return null;
    }

    final a = find(sessionAId);
    final b = find(sessionBId);
    if (a == null || b == null || a.id == b.id) {
      return null;
    }
    state = AsyncData(
      current.copyWith(sessionA: a, sessionB: b, busy: true),
    );
    try {
      final result = await ref
          .read(fenceValidationRepositoryProvider)
          .compare(a: a.id, b: b.id);
      state = AsyncData(
        current.copyWith(
          sessionA: a,
          sessionB: b,
          result: result,
          busy: false,
        ),
      );
      return null;
    } catch (error) {
      state = AsyncData(current.copyWith(busy: false));
      return error.toString();
    }
  }

  Future<String?> refreshComparison() => _select(
    sessionAId: state.value?.sessionA?.id,
    sessionBId: state.value?.sessionB?.id,
  );
}

final fenceValidationCompareControllerProvider =
    AsyncNotifierProvider<
      FenceValidationCompareController,
      FenceValidationCompareState
    >(FenceValidationCompareController.new);
