import 'package:hkt_livestock_agentic/core/models/health_models.dart';

/// Outcome of registering a disposition task: [created] distinguishes a fresh
/// registration from the idempotent "already has an active task" response, so
/// the UI can phrase the toast correctly.
class DispositionRegistration {
  const DispositionRegistration({required this.created, required this.id});
  final bool created;
  final int id;
}

abstract class EpidemicRepository {
  Future<EpidemicData> fetchEpidemicOverview();
  Future<ContactNetworkResponse> fetchContactNetwork(String livestockId);
  Future<EpidemicWorkbenchData> fetchWorkbench({
    String? sourceLivestockId,
    required int windowHours,
    int maxDepth,
  });
  /// [windowHours] / [maxDepth] must mirror the workbench view the user is
  /// looking at: the server re-derives the item's tier from that window, so a
  /// mismatch makes an on-screen item unregisterable (GitLab #94).
  Future<DispositionRegistration> createDisposition({
    required String livestockId,
    required String sourceLivestockId,
    required String actionCode,
    int? eventId,
    int? windowHours,
    int? maxDepth,
  });
  Future<void> completeDisposition(int dispositionId);
  Future<void> cancelDisposition(int dispositionId, {String? reason});
  Future<MarkDiseasedResult> markDiseased(
    String livestockId,
    String diseaseType, {
    int? windowHours,
  });
  Future<void> unmarkDiseased(String livestockId);
}
