import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/api_authorization/domain/api_authorization_repository.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/features/admin/domain/admin_repository.dart'
    show TenantSummary;
import 'package:hkt_livestock_agentic/features/admin/presentation/admin_controller.dart';
import 'package:hkt_livestock_agentic/features/api_authorization/presentation/api_authorization_controller.dart';
import 'package:hkt_livestock_agentic/features/highfi/widgets/highfi_card.dart';
import 'package:hkt_livestock_agentic/features/highfi/widgets/highfi_status_chip.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/l10n/app_route_l10n.dart';

class ApiAuthPage extends ConsumerStatefulWidget {
  const ApiAuthPage({super.key});

  @override
  ConsumerState<ApiAuthPage> createState() => _ApiAuthPageState();
}

class _ApiAuthPageState extends ConsumerState<ApiAuthPage> {
  UsageOverview? _dashboard;

  /// A confirmation is on screen. Guards against a second tap (or a double
  /// click on web) opening another dialog and applying the action twice
  /// (GitLab #46 follow-up: "cancel appeared to take effect").
  bool _confirming = false;

  /// A status request is in flight. Buttons lock while it runs so the tap has
  /// a visible effect (testers reported "启用/禁用 点了没反应" — GitLab #45/#46).
  bool _updating = false;

  @override
  void initState() {
    super.initState();
    _loadDashboard();
  }

  Future<void> _loadDashboard() async {
    try {
      final now = DateTime.now();
      final from = now.subtract(const Duration(days: 30));
      final overview = await ref
          .read(apiAuthorizationControllerProvider.notifier)
          .loadDashboard(_fmt(from), _fmt(now));
      if (mounted) setState(() => _dashboard = overview);
    } catch (_) {}
  }

  String _fmt(DateTime d) => '${d.year}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final asyncData = ref.watch(apiAuthorizationControllerProvider);
    final controller = ref.read(apiAuthorizationControllerProvider.notifier);

    return Scaffold(
      appBar: AppBar(
        title: Text(AppRoute.platformApiAuth.localizedLabel(l10n)),
        // The in-body row never rendered reliably (GitLab #45 follow-ups):
        // an AppBar action is always laid out, so the entry cannot vanish.
        actions: [
          // Refresh lives next to create so both sit on the same line: the
          // header used to own it, which stacked the two controls vertically
          // (GitLab #45).
          IconButton(
            key: const Key('apikey-refresh'),
            tooltip: l10n.apiAuthRefresh,
            onPressed: () {
              controller.refresh();
              _loadDashboard();
            },
            icon: const Icon(Icons.refresh),
          ),
          // Solid primary pill on the light AppBar: the first attempt used
          // white-on-transparent, which rendered as a washed-out ghost and read
          // as "no button" (GitLab #45).
          FilledButton.icon(
            key: const Key('apikey-create'),
            onPressed: () => _showCreateDialog(context, controller),
            icon: const Icon(Icons.add, size: 18),
            label: Text(l10n.adminApiAuthCreateKey),
            style: FilledButton.styleFrom(
              backgroundColor: AppColors.primary,
              foregroundColor: Colors.white,
              minimumSize: const Size(0, 40),
              padding: const EdgeInsets.symmetric(horizontal: 16),
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(20),
              ),
            ),
          ),
          const SizedBox(width: 8),
        ],
      ),
      body: asyncData.when(
      data: (data) => SingleChildScrollView(
        key: const Key('page-api-auth'),
        padding: const EdgeInsets.all(AppSpacing.lg),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            _buildHeader(context, controller),
            const SizedBox(height: AppSpacing.md),
            if (_dashboard != null) _buildDashboard(context),
            const SizedBox(height: AppSpacing.md),
            if (data.isEmpty)
              SizedBox(height: 200, child: Center(child: Text(l10n.adminApiAuthNoKeys)))
            else
              ...data.items.map((key) => _ApiKeyCard(
                    keyItem: key,
                    busy: _updating,
                    onStatusChange: (id, status) async {
                      if (_confirming || _updating) return;
                      final l10n = AppLocalizations.of(context)!;
                      if (status == 'disabled') {
                        _confirming = true;
                        final ok = await _confirmDestructive(
                          context,
                          title: l10n.adminApiAuthDisableConfirmTitle,
                          body: l10n.adminApiAuthDisableConfirmBody(
                              key.name ?? key.id),
                          confirmLabel: l10n.adminApiAuthDisable,
                        );
                        _confirming = false;
                        if (!ok || !mounted) return;
                      }
                      await _runStatusAction(
                        () => controller.updateStatus(id, status),
                        successCopy: l10n.adminApiAuthStatusUpdated,
                      );
                    },
                    onRevoke: (id) async {
                      if (_confirming || _updating) return;
                      final l10n = AppLocalizations.of(context)!;
                      _confirming = true;
                      final ok = await _confirmDestructive(
                        context,
                        title: l10n.adminApiAuthRevokeConfirmTitle,
                        body: l10n.adminApiAuthRevokeConfirmBody(
                            key.name ?? key.id),
                        confirmLabel: l10n.commonDelete,
                      );
                      _confirming = false;
                      if (!ok || !mounted) return;
                      await _runStatusAction(
                        () => controller.revoke(id),
                        successCopy: l10n.adminApiAuthKeyDeleted,
                      );
                    },
                  )),
          ],
        ),
      ),
      loading: () => const Center(child: CircularProgressIndicator()),
      error: (e, _) => Center(child: Text(userFacingErrorMessage(e, l10n))),
    ),
    );
  }

  /// Runs a status mutation with visible feedback: buttons lock, success and
  /// failure both surface a message. A silently swallowed failure looked like
  /// "the button does nothing" (GitLab #45/#46).
  Future<void> _runStatusAction(
    Future<void> Function() action, {
    required String successCopy,
  }) async {
    if (!mounted) return;
    final l10n = AppLocalizations.of(context)!;
    setState(() => _updating = true);
    try {
      await action();
      await _loadDashboard();
      _toast(successCopy);
    } catch (error) {
      _toast(userFacingErrorMessage(error, l10n));
    } finally {
      if (mounted) setState(() => _updating = false);
    }
  }

  /// Positive feedback after a destructive action actually applied, so the
  /// operator can tell "it took effect" from "the dialog was dismissed".
  void _toast(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(message)));
  }

  /// Confirmation for the destructive API-key actions (GitLab #46): disabling
  /// breaks every caller of that key immediately, and revoking is permanent.
  Future<bool> _confirmDestructive(
    BuildContext context, {
    required String title,
    required String body,
    required String confirmLabel,
  }) async {
    final l10n = AppLocalizations.of(context)!;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text(title),
        content: Text(body),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: Text(l10n.commonCancel),
          ),
          TextButton(
            key: const Key('apikey-confirm-destructive'),
            onPressed: () => Navigator.of(dialogContext).pop(true),
            style: TextButton.styleFrom(foregroundColor: AppColors.danger),
            child: Text(confirmLabel),
          ),
        ],
      ),
    );
    return confirmed == true;
  }

  Widget _buildHeader(BuildContext context, ApiAuthorizationController controller) {
    final l10n = AppLocalizations.of(context)!;
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(l10n.mineApiAuthTitle, style: Theme.of(context).textTheme.titleLarge),
              const SizedBox(height: AppSpacing.xs),
              Text(l10n.adminApiAuthDescription, style: Theme.of(context).textTheme.bodySmall),
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildDashboard(BuildContext context) {
    final d = _dashboard!;
    return HighfiCard(
      key: const Key('usage-dashboard'),
      child: Row(
        children: [
          _statBox(context, '总调用', '${d.totalCalls}', Icons.api),
          _statBox(context, '成功', '${d.successCalls}', Icons.check_circle, AppColors.success),
          _statBox(context, '失败', '${d.errorCalls}', Icons.error, AppColors.danger),
          _statBox(context, '平均响应', '${d.avgResponseMs.toStringAsFixed(0)}ms', Icons.speed),
        ],
      ),
    );
  }

  Widget _statBox(BuildContext context, String label, String value, IconData icon, [Color? color]) {
    return Expanded(
      child: Column(
        children: [
          Icon(icon, size: 20, color: color ?? Theme.of(context).colorScheme.primary),
          const SizedBox(height: 4),
          Text(value, style: Theme.of(context).textTheme.titleMedium?.copyWith(
                fontWeight: FontWeight.bold, color: color)),
          Text(label, style: Theme.of(context).textTheme.bodySmall),
        ],
      ),
    );
  }

  Future<void> _showCreateDialog(
      BuildContext context, ApiAuthorizationController controller) async {
    final l10n = AppLocalizations.of(context)!;
    final nameCtl = TextEditingController();
    final descCtl = TextEditingController();
    final selectedScopes = <String>{
      'livestock:read', 'fence:read', 'alert:read', 'device:read', 'gps:read'
    };

    // GitLab #45: a platform admin carries no tenant claim, so the tenant has to
    // be chosen explicitly; tenant-scoped admins keep the implicit tenant.
    final isPlatformAdmin =
        ref.read(sessionControllerProvider).role?.isPlatformAdmin ?? false;
    var tenants = const <TenantSummary>[];
    String? selectedTenantId;
    if (isPlatformAdmin) {
      try {
        final result =
            await ref.read(adminRepositoryProvider).loadTenants(pageSize: 100);
        tenants = result.items;
      } catch (_) {
        tenants = const <TenantSummary>[];
      }
      if (!context.mounted) return;
    }

    showDialog(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setDialogState) => AlertDialog(
          // The scope list makes the body taller than a short viewport. Without
          // scrollable the action row is laid out below the screen edge and the
          // tester could not see the create button at all (GitLab #45).
          scrollable: true,
          title: Text(l10n.adminApiAuthCreateKey),
          content: SizedBox(
            width: 380,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (isPlatformAdmin) ...[
                  DropdownButtonFormField<String>(
                    key: const Key('apikey-create-tenant'),
                    initialValue: selectedTenantId,
                    isExpanded: true,
                    decoration:
                        InputDecoration(labelText: l10n.adminApiAuthTenant),
                    items: [
                      for (final tenant in tenants)
                        DropdownMenuItem(
                          value: tenant.id,
                          child: Text(
                            '${tenant.name} (#${tenant.id})',
                            overflow: TextOverflow.ellipsis,
                          ),
                        ),
                    ],
                    onChanged: (value) =>
                        setDialogState(() => selectedTenantId = value),
                  ),
                  const SizedBox(height: 8),
                ],
                TextField(controller: nameCtl, decoration: InputDecoration(labelText: l10n.adminApiAuthName)),
                const SizedBox(height: 8),
                TextField(controller: descCtl, decoration: InputDecoration(labelText: l10n.adminApiAuthDescriptionOptional)),
                const SizedBox(height: 12),
                Text(l10n.adminApiAuthScopes, style: Theme.of(ctx).textTheme.titleSmall),
                const SizedBox(height: 4),
                ..._allScopes.map((s) => CheckboxListTile(
                      dense: true,
                      value: selectedScopes.contains(s),
                      title: Text(s, style: const TextStyle(fontSize: 13)),
                      onChanged: (v) => setDialogState(() {
                        if (v == true) {
                          selectedScopes.add(s);
                        } else {
                          selectedScopes.remove(s);
                        }
                      }),
                    )),
              ],
            ),
          ),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx), child: Text(l10n.commonCancel)),
            ElevatedButton(
              key: const Key('apikey-create-submit'),
              onPressed: () async {
                if (nameCtl.text.trim().isEmpty) return;
                if (isPlatformAdmin && selectedTenantId == null) {
                  ScaffoldMessenger.of(ctx)
                    ..hideCurrentSnackBar()
                    ..showSnackBar(
                      SnackBar(content: Text(l10n.adminApiAuthTenantRequired)),
                    );
                  return;
                }
                final result = await controller.createApiKey({
                  'name': nameCtl.text.trim(),
                  'description': descCtl.text.trim(),
                  'scopes': selectedScopes.join(','),
                  if (selectedTenantId != null)
                    'tenantId': int.tryParse(selectedTenantId!),
                });
                if (ctx.mounted) {
                  Navigator.pop(ctx);
                  if (result != null) _showRawKeyDialog(context, result);
                }
              },
              child: Text(l10n.adminApiAuthCreate),
            ),
          ],
        ),
      ),
    );
  }

  void _showRawKeyDialog(BuildContext context, ApiKeyCreateResult result) {
    final l10n = AppLocalizations.of(context)!;
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(l10n.adminApiAuthKeyCreated),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(l10n.adminApiAuthKeyWarning, style: const TextStyle(color: AppColors.danger)),
            const SizedBox(height: 12),
            SelectableText(result.fullKey, style: const TextStyle(fontFamily: 'monospace', fontSize: 12)),
            const SizedBox(height: 8),
            Text('${l10n.adminApiAuthPrefixLabel}: ${result.info.prefix}'),
          ],
        ),
        actions: [
          ElevatedButton(onPressed: () => Navigator.pop(ctx), child: Text(l10n.adminApiAuthSaved)),
        ],
      ),
    );
  }

  static const _allScopes = [
    'livestock:read', 'fence:read', 'alert:read', 'device:read',
    'device:register', 'gps:read', 'health:read',
  ];
}

class _ApiKeyCard extends ConsumerWidget {
  const _ApiKeyCard({
    required this.keyItem,
    required this.onStatusChange,
    required this.onRevoke,
    this.busy = false,
  });

  final ApiKeyItem keyItem;
  final Future<void> Function(String id, String status) onStatusChange;
  final Future<void> Function(String id) onRevoke;

  /// Status request in flight — buttons are disabled so the tap registers.
  final bool busy;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    // GitLab #45/#46: DISABLED is reversible, REVOKED is terminal. Rendering
    // both as "not active" put an 启用 button on revoked keys, which the backend
    // then refused (or silently ignored).
    final status = (keyItem.status ?? '').toUpperCase();
    final isActive = status == 'ACTIVE';
    final isDisabled = status == 'DISABLED';
    final isRevoked = status == 'REVOKED';
    final statusColor = isActive
        ? AppColors.success
        : (isDisabled ? AppColors.warning : AppColors.danger);
    final statusLabel = isActive
        ? l10n.adminContractActive
        : (isDisabled
            ? l10n.adminApiAuthStatusDisabled
            : l10n.adminApiAuthStatusRevoked);

    return Padding(
      padding: const EdgeInsets.only(bottom: AppSpacing.sm),
      child: HighfiCard(
        key: Key('apikey-${keyItem.id}'),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Expanded(
                  child: Text(
                    keyItem.name ?? keyItem.prefix ?? 'API Key',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                ),
                HighfiStatusChip(
                  label: statusLabel,
                  color: statusColor,
                  icon: isActive ? Icons.check_circle_outline : Icons.cancel_outlined,
                ),
              ],
            ),
            const SizedBox(height: AppSpacing.xs),
            if (keyItem.prefix != null) Text('前缀: ${keyItem.prefix}'),
            if (keyItem.description != null && keyItem.description!.isNotEmpty)
              Text('描述: ${keyItem.description}'),
            if (keyItem.scopeList.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Wrap(
                  spacing: 4,
                  children: keyItem.scopeList.map((s) => Chip(
                    label: Text(s, style: const TextStyle(fontSize: 11)),
                    visualDensity: VisualDensity.compact,
                    materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  )).toList(),
                ),
              ),
            const SizedBox(height: 4),
            Row(
              children: [
                if (keyItem.requestsPerMinute != null)
                  Text('RPM: ${keyItem.requestsPerMinute}', style: const TextStyle(fontSize: 12)),
                const SizedBox(width: 12),
                if (keyItem.dailyQuota != null)
                  Text('日配额: ${keyItem.dailyQuota}', style: const TextStyle(fontSize: 12)),
              ],
            ),
            if (keyItem.createdAt != null)
              Text('创建: ${keyItem.createdAt}', style: const TextStyle(fontSize: 12, color: Colors.grey)),
            const SizedBox(height: AppSpacing.xs),
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                if (isActive) ...[
                  TextButton.icon(
                    key: Key('disable-${keyItem.id}'),
                    onPressed: busy
                        ? null
                        : () => onStatusChange(keyItem.id, 'disabled'),
                    icon: const Icon(Icons.block, size: 16),
                    label: Text(l10n.adminApiAuthDisable),
                  ),
                  const SizedBox(width: AppSpacing.sm),
                  TextButton.icon(
                    key: Key('revoke-${keyItem.id}'),
                    onPressed: busy ? null : () => onRevoke(keyItem.id),
                    icon: const Icon(Icons.delete_outline, size: 16),
                    label: Text(l10n.commonDelete),
                    style: TextButton.styleFrom(foregroundColor: AppColors.danger),
                  ),
                ],
                if (isDisabled) ...[
                  TextButton.icon(
                    key: Key('enable-${keyItem.id}'),
                    onPressed: busy
                        ? null
                        : () => onStatusChange(keyItem.id, 'active'),
                    icon: const Icon(Icons.refresh, size: 16),
                    label: Text(l10n.adminApiAuthEnable),
                  ),
                  const SizedBox(width: AppSpacing.sm),
                  TextButton.icon(
                    key: Key('revoke-${keyItem.id}'),
                    onPressed: busy ? null : () => onRevoke(keyItem.id),
                    icon: const Icon(Icons.delete_outline, size: 16),
                    label: Text(l10n.commonDelete),
                    style: TextButton.styleFrom(foregroundColor: AppColors.danger),
                  ),
                ],
                if (isRevoked)
                  Expanded(
                    child: Text(
                      l10n.adminApiAuthRevokedHint,
                      key: Key('revoked-hint-${keyItem.id}'),
                      style: Theme.of(context)
                          .textTheme
                          .bodySmall
                          ?.copyWith(color: AppColors.textSecondary),
                    ),
                  ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
