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

  /// Aborts a DRAFT/READY session left behind when the wizard is closed
  /// before start (the backend blocks new sessions while one is non-terminal).
  Future<void> abortSession(int sessionId);

  Future<ValidationReport> report(int sessionId);

  Future<List<FenceItem>> listFences();

  Future<List<LivestockOption>> listLivestock();
}
