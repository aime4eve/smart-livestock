// Repository contract for fence-validation. Kept abstract so widget tests can
// inject a fake through `fenceValidationRepositoryProvider` without HTTP.
import '../../fence/domain/fence_item.dart';
import 'fence_validation_models.dart';

abstract class FenceValidationRepository {
  Future<ValidationSessionPage> listSessions({int page = 1, int pageSize = 20});

  /// `null` means the farm has no RUNNING/NATURAL session (HTTP 200 with an
  /// omitted data field), not an error.
  Future<ValidationSession?> active();

  Future<ValidationSession> createSession({
    required int siteFenceId,
    required List<int> participantLivestockIds,
    required ValidationParams params,
  });

  Future<ValidationSession> patchSession({
    required int sessionId,
    int? siteFenceId,
    List<int>? participantLivestockIds,
    ValidationParams? params,
  });

  Future<ReadinessCheck> readinessCheck(int sessionId);

  Future<ValidationSession> startSession(int sessionId);

  /// Full session row including readiness (needed by the detail process tab).
  Future<ValidationSession> sessionDetail(int sessionId);

  /// Registers an operator-observed truth event (`EXIT` / `RETURN`).
  Future<ValidationEvent> registerEvent({
    required int sessionId,
    required String kind,
    required int livestockId,
    DateTime? occurredAt,
    String? note,
  });

  /// Voids a mis-registered event (privileged roles only server-side).
  Future<void> voidEvent({
    required int sessionId,
    required int eventId,
    String? reason,
  });

  /// Manual L3 trajectory review for a MISS event.
  Future<void> l3Review({
    required int sessionId,
    required int eventId,
    required String l3Verdict,
    String? l3Note,
  });

  /// L2 human review of a natural-period alert.
  Future<void> alertReview({
    required int sessionId,
    required int alertId,
    required String verdict,
    String? note,
  });

  Future<ValidationSession> enterNatural(int sessionId);

  Future<ValidationSession> completeSession(int sessionId);

  /// Downloads `report.csv` and returns the local path (web: browser download).
  Future<String> reportCsv(int sessionId);

  Future<ValidationCompareResult> compare({
    required int a,
    required int b,
  });

  /// Natural-period alerts attributed to this session (L2 review queue),
  /// each carrying its saved review verdict when one exists.
  Future<List<ValidationAlertCandidate>> sessionAlerts(int sessionId);

  /// Aborts a DRAFT/READY session left behind when the wizard is closed
  /// before start (the backend blocks new sessions while one is non-terminal).
  Future<void> abortSession(int sessionId);

  Future<ValidationReport> report(int sessionId);

  Future<List<FenceItem>> listFences();

  Future<List<LivestockOption>> listLivestock();
}
