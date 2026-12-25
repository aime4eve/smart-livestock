import 'alert_workbench.dart';

abstract class AlertWorkbenchRepository {
  Future<AlertWorkbenchData> load({
    String bucket = 'all',
    Set<String> asset = const {'all'},
    String? fenceId,

    /// Optional comma-separated backend alert type names (case-insensitive
    /// on the server). Null/empty = no type filter. Unknown names → HTTP 400
    /// (plan T6 contract).
    String? types,
    int page = 1,
    int pageSize = 50,
  });
}
