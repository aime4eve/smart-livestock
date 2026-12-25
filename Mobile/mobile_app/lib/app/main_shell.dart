import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/auth/data/deployment_info.dart';
import 'package:hkt_livestock_agentic/features/auth/presentation/acting_as_banner.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/features/alerts/presentation/alerts_controller.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_widget.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/l10n/app_route_l10n.dart';

class MainShell extends ConsumerWidget {
  const MainShell({
    super.key,
    required this.child,
    required this.location,
  });

  final Widget child;
  final String location;

  @override
 Widget build(BuildContext context, WidgetRef ref) {
   final session = ref.watch(sessionControllerProvider);
   final role = session.role;
   if (role == UserRole.platformAdmin) {
      return _PlatformAdminShell(child: child);
    }

    if (role == null) {
      return Scaffold(body: child);
    }

    if (role == UserRole.b2bAdmin) {
      return _B2bAdminShell(child: child);
    }

    final showFarmContext =
        role == UserRole.owner || role == UserRole.worker;
    final farmState =
        showFarmContext ? ref.watch(farmSwitcherControllerProvider) : null;
    // Trigger farm loading when owner/worker logs in and farms haven't been
    // loaded yet. loadFailed 是终态：失败后不再自动重试（否则每次 build 都会
    // 重新发起请求，形成 ~30 req/s 的风暴）；改密锁解除后由
    // SessionController.markPasswordChanged 统一补一次加载。
    // loadedEmpty 同为终态（#108）：已确认无关联牧场，不再重试。
    if (showFarmContext &&
        farmState != null &&
        !farmState.hasFarms &&
        !farmState.isLoading &&
        !farmState.loadFailed &&
        !farmState.loadedEmpty) {
      Future.microtask(() {
        ref.read(farmSwitcherControllerProvider.notifier).loadFarms();
      });
    }
    // Only render child (e.g. RanchPage) once farms are loaded and activeFarmId is set.
    // Rendering too early causes farmGet() to throw StateError('No active farm').
    // If farmState is null (not farm-scoped role) or farms loaded → show child.
    // If still loading → show spinner. If load finished with no farms → show guidance.
    final Widget body;
    if (farmState == null || farmState.hasFarms) {
      body = child;
    } else if (farmState.isLoading) {
      body = const Center(child: CircularProgressIndicator());
    } else {
      body = const _FarmEmptyGuidance();
    }
    final showShellAppBar =
        showFarmContext && location != AppRoute.ranch.path;
    final navItems = _buildBusinessNavItems(role, context);
    final currentIndex = navItems.indexWhere((item) {
      if (item.route == AppRoute.ranch) {
        return location == AppRoute.ranch.path ||
            location.startsWith('${AppRoute.ranch.path}/') ||
            location == AppRoute.twin.path ||
            location.startsWith('${AppRoute.twin.path}/') ||
            location == AppRoute.fenceSites.path ||
            location.startsWith('${AppRoute.fenceSites.path}/') ||
            location == AppRoute.alerts.path;
      }
      return location == item.route.path;
    });
    final selectedIndex = currentIndex >= 0 ? currentIndex : 0;

    return Scaffold(
      appBar: showShellAppBar
          ? AppBar(
              actions: const [
                FarmSwitcher(),
                SizedBox(width: AppSpacing.sm),
              ],
            )
          : null,
      body: SuperContextBannerScope(dense: false, child: body),
      bottomNavigationBar: Container(
        height: 72,
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
        decoration: BoxDecoration(
          border: Border(
            top: BorderSide(color: Theme.of(context).dividerColor),
          ),
          color: Theme.of(context).colorScheme.surface,
        ),
        child: SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: [
              for (var i = 0; i < navItems.length; i++)
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 4),
                  child: _NavButton(
                    item: navItems[i],
                    selected: selectedIndex == i,
                    // NIX-246 F19: ranch button carries a badge fed by the
                    // alert summary — now the current-alert scope
                    // (ACTIVE + NEEDS_ON_SITE), not the unread count.
                    badge: navItems[i].route == AppRoute.ranch
                        ? _ranchCurrentAlerts(ref)
                        : 0,
                    onTap: () => context.go(navItems[i].route.path),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }


  /// NIX-246 F19 / alert-count unification: the ranch navigation badge
  /// shows the current-alert total (ACTIVE + NEEDS_ON_SITE, same source as
  /// the ranch-page alert tab); hidden while the summary is unavailable.
  int _ranchCurrentAlerts(WidgetRef ref) {
    final v = ref.watch(alertSummaryControllerProvider).value;
    return v?.currentTotal ?? 0;
  }

  List<_NavItem> _buildBusinessNavItems(UserRole role, BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final items = <_NavItem>[
      _NavItem(
        key: const Key('nav-ranch'),
        icon: Icons.map,
        label: l10n.navRanch,
        route: AppRoute.ranch,
      ),
      _NavItem(
        key: const Key('nav-mine'),
        icon: Icons.person,
        label: l10n.navMine,
        route: AppRoute.mine,
      ),
    ];
    return items;
  }
}

/// #108：空牧场引导页。除文案外提供「退出登录」入口，否则无牧场账号
/// 停在此页无任何出口，只能杀进程。
class _FarmEmptyGuidance extends ConsumerWidget {
  const _FarmEmptyGuidance();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    return Center(
      key: const Key('farm-empty-guidance'),
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(
              l10n.farmEmptyGuidance,
              style: Theme.of(context).textTheme.titleMedium,
              textAlign: TextAlign.center,
            ),
            const SizedBox(height: AppSpacing.lg),
            OutlinedButton.icon(
              key: const Key('farm-empty-logout'),
              icon: const Icon(Icons.logout),
              label: Text(l10n.commonLogout),
              onPressed: () async {
                final confirmed = await showDialog<bool>(
                  context: context,
                  builder: (dialogContext) => AlertDialog(
                    title: Text(
                        AppLocalizations.of(dialogContext)!.commonConfirmLogout),
                    content: Text(AppLocalizations.of(dialogContext)!
                        .commonConfirmLogoutMessage),
                    actions: [
                      TextButton(
                        onPressed: () => Navigator.of(dialogContext).pop(false),
                        child: Text(
                            AppLocalizations.of(dialogContext)!.commonCancel),
                      ),
                      FilledButton(
                        onPressed: () => Navigator.of(dialogContext).pop(true),
                        child: Text(
                            AppLocalizations.of(dialogContext)!.commonConfirm),
                      ),
                    ],
                  ),
                );
                if (confirmed == true) {
                  await ref.read(sessionControllerProvider.notifier).logout();
                }
              },
            ),
          ],
        ),
      ),
    );
  }
}

class _NavItem {
  const _NavItem({
    required this.key,
    required this.icon,
    required this.label,
    required this.route,
  });

  final Key key;
  final IconData icon;
  final String label;
  final AppRoute route;
}

class _PlatformAdminShell extends ConsumerWidget {
  const _PlatformAdminShell({required this.child});
  final Widget child;

  static const _sidebarWidth = 56.0;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final theme = Theme.of(context);
    final location = GoRouterState.of(context).uri.toString();
    // NIX-191: contracts live in the cloud (commercial system of record).
    // Hide the entry on ONPREM deployments, where the page would be a shell.
    // REQ-LVS-001.4: an unknown mode (fetch failed / still loading) must also
    // hide it — only a positively known cloud (HOSTED) deployment shows it.
    final deploymentInfo = ref.watch(deploymentInfoProvider);
    final showContractsEntry = deploymentInfo.value?.isOnprem == false;

    return Scaffold(
      body: Row(
        children: [
          // ── Grouped sidebar ──
          Container(
            width: _sidebarWidth,
            decoration: BoxDecoration(
              color: const Color(0xFFF8F9FA),
              border: Border(
                right: BorderSide(color: theme.dividerColor, width: 1),
              ),
            ),
            child: Column(children: [
              // Scrollable top group: stays usable on short viewports now
              // that the icon list has grown (deployment license entry).
              Expanded(
                child: SingleChildScrollView(
                  child: Column(children: [
                    const SizedBox(height: 8),
                    _IconSidebarItem(
                      icon: Icons.domain_outlined,
                      tooltip: AppRoute.platformAdmin.localizedLabel(l10n),
                      selected: location.startsWith(AppRoute.platformAdmin.path),
                      onTap: () => context.go(AppRoute.platformAdmin.path),
                    ),
                    const Divider(height: 1, indent: 8, endIndent: 8),
                    _IconSidebarItem(
                      icon: Icons.settings_input_antenna_outlined,
                      tooltip: AppRoute.platformDeviceProfiles.localizedLabel(l10n),
                      selected: location
                          .startsWith(AppRoute.platformDeviceProfiles.path),
                      onTap: () =>
                          context.go(AppRoute.platformDeviceProfiles.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.archive_outlined,
                      tooltip: AppRoute.platformDeviceAlerts.localizedLabel(l10n),
                      selected: location
                          .startsWith(AppRoute.platformDeviceAlerts.path),
                      onTap: () =>
                          context.go(AppRoute.platformDeviceAlerts.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.gps_fixed,
                      tooltip: AppRoute.platformGpsQuality.localizedLabel(l10n),
                      selected:
                          location.startsWith(AppRoute.platformGpsQuality.path),
                      onTap: () => context.go(AppRoute.platformGpsQuality.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.upload_file_outlined,
                      tooltip: AppRoute.platformTelemetryImport.localizedLabel(l10n),
                      selected: location
                          .startsWith(AppRoute.platformTelemetryImport.path),
                      onTap: () =>
                          context.go(AppRoute.platformTelemetryImport.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.model_training_outlined,
                      tooltip: AppRoute.platformDatagen.localizedLabel(l10n),
                      selected:
                          location.startsWith(AppRoute.platformDatagen.path),
                      onTap: () => context.go(AppRoute.platformDatagen.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.account_balance_wallet_outlined,
                      tooltip: AppRoute.platformRevenue.localizedLabel(l10n),
                      selected: location.startsWith(AppRoute.platformRevenue.path),
                      onTap: () => context.go(AppRoute.platformRevenue.path),
                    ),
                    if (showContractsEntry)
                      _IconSidebarItem(
                        icon: Icons.description_outlined,
                        tooltip: AppRoute.platformContracts.localizedLabel(l10n),
                        selected:
                            location.startsWith(AppRoute.platformContracts.path),
                        onTap: () => context.go(AppRoute.platformContracts.path),
                      ),
                    _IconSidebarItem(
                      icon: Icons.workspace_premium_outlined,
                      tooltip: AppRoute.platformSubscriptions.localizedLabel(l10n),
                      selected: location
                          .startsWith(AppRoute.platformSubscriptions.path),
                      onTap: () => context.go(AppRoute.platformSubscriptions.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.monitor_heart_outlined,
                      tooltip: AppRoute.platformSubscriptionHealth.localizedLabel(l10n),
                      selected: location
                          .startsWith(AppRoute.platformSubscriptionHealth.path),
                      onTap: () =>
                          context.go(AppRoute.platformSubscriptionHealth.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.key_outlined,
                      tooltip: AppRoute.platformDeploymentLicense.localizedLabel(l10n),
                      selected: location
                          .startsWith(AppRoute.platformDeploymentLicense.path),
                      onTap: () => context.go(AppRoute.platformDeploymentLicense.path),
                    ),
                    const Divider(height: 1, indent: 8, endIndent: 8),
                    _IconSidebarItem(
                      icon: Icons.api_outlined,
                      tooltip: AppRoute.platformApiAuth.localizedLabel(l10n),
                      selected: location.startsWith(AppRoute.platformApiAuth.path),
                      onTap: () => context.go(AppRoute.platformApiAuth.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.analytics_outlined,
                      tooltip: AppRoute.platformAnalytics.localizedLabel(l10n),
                      selected:
                          location.startsWith(AppRoute.platformAnalytics.path),
                      onTap: () => context.go(AppRoute.platformAnalytics.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.history,
                      tooltip: AppRoute.platformAuditLog.localizedLabel(l10n),
                      selected:
                          location.startsWith(AppRoute.platformAuditLog.path),
                      onTap: () => context.go(AppRoute.platformAuditLog.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.tune,
                      tooltip: AppRoute.platformFeatureGates.localizedLabel(l10n),
                      selected: location
                          .startsWith(AppRoute.platformFeatureGates.path),
                      onTap: () => context.go(AppRoute.platformFeatureGates.path),
                    ),
                    _IconSidebarItem(
                      icon: Icons.map_outlined,
                      tooltip: AppRoute.platformTileAdmin.localizedLabel(l10n),
                      selected:
                          location.startsWith(AppRoute.platformTileAdmin.path),
                      onTap: () => context.go(AppRoute.platformTileAdmin.path),
                    ),
                  ]),
                ),
              ),
              const Divider(height: 1, indent: 8, endIndent: 8),
              _IconSidebarItem(
                icon: Icons.logout,
                tooltip: l10n.commonLogout,
                selected: false,
                color: const Color(0xFFC2564B),
                onTap: () =>
                    ref.read(sessionControllerProvider.notifier).logout(),
              ),
              const SizedBox(height: 8),
            ]),
          ),
          // ── Content ──
          Expanded(
            child: SuperContextBannerScope(child: child),
          ),
        ],
      ),
    );
  }
}

class _B2bAdminShell extends ConsumerWidget {
  const _B2bAdminShell({required this.child});
  final Widget child;

  static const _sidebarWidth = 56.0;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final l10n = AppLocalizations.of(context)!;
    // #48: 设备管理页（/devices）是 farm-scoped（farmGet 依赖 activeFarmId），
    // B2B shell 不会走 owner/worker 分支的 loadFarms，这里补一次触发，
    // 否则从运营概览「设备」快捷入口进入时页面空数据（No active farm）。
    final farmState = ref.watch(farmSwitcherControllerProvider);
    if (!farmState.hasFarms &&
        !farmState.isLoading &&
        !farmState.loadFailed &&
        !farmState.loadedEmpty) {
      Future.microtask(() {
        ref.read(farmSwitcherControllerProvider.notifier).loadFarms();
      });
    }

    return Scaffold(
      body: Row(
        children: [
          // ── Grouped sidebar ──
          Container(
            width: _sidebarWidth,
            decoration: BoxDecoration(
              color: const Color(0xFFF8F9FA),
              border: Border(
                right: BorderSide(color: theme.dividerColor, width: 1),
              ),
            ),
            child: Column(children: [
                const SizedBox(height: 8),
                _IconSidebarItem(
                  icon: Icons.dashboard_outlined,
                  tooltip: AppRoute.b2bAdmin.localizedLabel(l10n),
                  selected: _isSelected(context, 0),
                  onTap: () => context.go(AppRoute.b2bAdmin.path),
                ),
                _IconSidebarItem(
                  icon: Icons.agriculture_outlined,
                  tooltip: AppRoute.b2bAdminFarms.localizedLabel(l10n),
                  selected: _isSelected(context, 1),
                  onTap: () => context.go(AppRoute.b2bAdminFarms.path),
                ),
                _IconSidebarItem(
                  icon: Icons.description_outlined,
                  tooltip: AppRoute.b2bAdminContract.localizedLabel(l10n),
                  selected: _isSelected(context, 2),
                  onTap: () => context.go(AppRoute.b2bAdminContract.path),
                ),
                _IconSidebarItem(
                  icon: Icons.account_balance_wallet_outlined,
                  tooltip: AppRoute.b2bAdminRevenue.localizedLabel(l10n),
                  selected: _isSelected(context, 3),
                onTap: () => context.go(AppRoute.b2bAdminRevenue.path),
              ),
              _IconSidebarItem(
                icon: Icons.model_training_outlined,
                tooltip: AppRoute.platformDatagen.localizedLabel(l10n),
                selected: _isSelected(context, 5),
                onTap: () => context.go(AppRoute.platformDatagen.path),
              ),
              _IconSidebarItem(
                icon: Icons.map_outlined,
                tooltip: AppRoute.platformTileAdmin.localizedLabel(l10n),
                selected: _isSelected(context, 6),
                  onTap: () => context.go(AppRoute.platformTileAdmin.path),
                ),
              _IconSidebarItem(
                icon: Icons.settings_input_antenna_outlined,
                tooltip: AppRoute.platformDeviceProfiles.localizedLabel(l10n),
                selected: GoRouterState.of(context).uri.toString()
                    .startsWith(AppRoute.platformDeviceProfiles.path),
                onTap: () => context.go(AppRoute.platformDeviceProfiles.path),
              ),

                const Spacer(),

                const Divider(height: 1, indent: 8, endIndent: 8),
                _IconSidebarItem(
                  icon: Icons.logout,
                  tooltip: l10n.commonLogout,
                  selected: false,
                  color: const Color(0xFFC2564B),
                  onTap: () =>
                      ref.read(sessionControllerProvider.notifier).logout(),
                ),
                const SizedBox(height: 8),
              ],
            ),
          ),
          // ── Content ──
          Expanded(
            child: SuperContextBannerScope(child: child),
          ),
        ],
      ),
    );
  }

  bool _isSelected(BuildContext context, int index) {
    final uri = GoRouterState.of(context).uri;
    final location = uri.toString();
    return switch (index) {
      // Overview: selected when on /b2b/admin without sub-route
      0 => location.startsWith('/b2b/admin') &&
          !location.startsWith('/b2b/admin/farms') &&
          !location.startsWith('/b2b/admin/contract') &&
          !location.startsWith('/b2b/admin/revenue'),
      // Farm management: selected when on /b2b/admin/farms/*
      1 => location.startsWith('/b2b/admin/farms'),
      2 => location.startsWith('/b2b/admin/contract'),
      3 => location.startsWith('/b2b/admin/revenue'),
      5 => location.startsWith('/admin/datagen'),
      6 => location.startsWith('/admin/tiles'),
      _ => false,
    };
  }
}

class _IconSidebarItem extends StatelessWidget {
  const _IconSidebarItem({
    required this.icon,
    required this.tooltip,
    required this.selected,
    required this.onTap,
    this.color,
  });

  final IconData icon;
  final String tooltip;
  final bool selected;
  final VoidCallback onTap;
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final effectiveColor = color ??
        (selected ? const Color(0xFF1565C0) : const Color(0xFF616161));
    final bgColor = selected ? const Color(0xFFE3F2FD) : Colors.transparent;

    return Tooltip(
      message: tooltip,
      preferBelow: false,
      child: Material(
        color: bgColor,
        borderRadius: BorderRadius.circular(8),
        child: InkWell(
          borderRadius: BorderRadius.circular(8),
          onTap: onTap,
          child: Container(
            width: 40,
            height: 40,
            margin: const EdgeInsets.symmetric(vertical: 2),
            child: Icon(icon, size: 20, color: effectiveColor),
          ),
        ),
      ),
    );
  }
}

/// 底部导航按钮（含未读红点角标，方案 D/F19）。
class _NavButton extends StatelessWidget {
  const _NavButton({
    required this.item,
    required this.selected,
    required this.badge,
    required this.onTap,
  });

  final _NavItem item;
  final bool selected;
  final int badge;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final child = FilledButton.tonal(
      key: item.key,
      onPressed: onTap,
      style: FilledButton.styleFrom(
        backgroundColor:
            selected ? Theme.of(context).colorScheme.primaryContainer : null,
      ),
      child: Row(
        children: [
          Icon(item.icon, size: 18),
          const SizedBox(width: 6),
          Text(item.label),
        ],
      ),
    );
    if (badge <= 0) return child;
    return Stack(
      clipBehavior: Clip.none,
      children: [
        child,
        Positioned(
          top: -4,
          right: -6,
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 1),
            constraints: const BoxConstraints(minWidth: 16),
            decoration: BoxDecoration(
              color: Theme.of(context).colorScheme.error,
              borderRadius: BorderRadius.circular(8),
            ),
            alignment: Alignment.center,
            child: Text(
              badge > 99 ? '99+' : '$badge',
              style: const TextStyle(
                color: Colors.white,
                fontSize: 9,
                fontWeight: FontWeight.w700,
              ),
            ),
          ),
        ),
      ],
    );
  }
}
