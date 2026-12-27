import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/l10n/locale_controller.dart';
import 'package:hkt_livestock_agentic/core/timezone/time_zone_controller.dart';
import 'package:hkt_livestock_agentic/core/utils/timezone_options.dart';
import 'package:hkt_livestock_agentic/features/farm_switcher/farm_switcher_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/theme/app_colors.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';
import 'package:hkt_livestock_agentic/core/theme/app_shadows.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/core/widgets/phone_field.dart';
import 'package:hkt_livestock_agentic/features/auth/presentation/acting_as_banner.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/widgets/calibration_entry_tile.dart';
import 'package:hkt_livestock_agentic/features/highfi/widgets/highfi_card.dart';
import 'package:hkt_livestock_agentic/features/highfi/widgets/highfi_status_chip.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/widgets/validation_status_chip.dart';
import 'package:hkt_livestock_agentic/features/mine/presentation/mine_controller.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/widgets/subscription_status_card.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';
import 'package:hkt_livestock_agentic/core/l10n/l10n.dart';

class MinePage extends ConsumerWidget {
  const MinePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final asyncProfile = ref.watch(mineControllerProvider);
    final role = ref.watch(sessionControllerProvider).role;
    // A non-terminal session is enough for the entry badge; the list page owns
    // the full state and its own error surface.
    final hasActiveValidation = ref
            .watch(fenceValidationListControllerProvider)
            .value
            ?.active !=
        null;
    
    return SingleChildScrollView(
      key: const Key('page-mine'),
      padding: const EdgeInsets.all(AppSpacing.lg),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          asyncProfile.when(
            data: (profile) => _buildProfileSection(profile, context, ref),
            loading: () => const Center(child: CircularProgressIndicator()),
            error: (e, _) => Center(child: Text(userFacingErrorMessage(e, L10n.instance))),
          ),

          // 业务管理功能（owner 亦需订阅入口——NIX-219 误收回后恢复，NIX-324 验收回归项）
          // 围栏验证入口对 WORKER 开放（spec §8.3 屏 1），订阅卡仍只对
          // owner/platformAdmin/b2bAdmin 展示。
          if (role == UserRole.owner ||
              role == UserRole.platformAdmin ||
              role == UserRole.b2bAdmin ||
              role == UserRole.worker) ...[
            Text(
              l10n.mineBusinessManagement,
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: AppSpacing.md),
            if (role != UserRole.worker) ...[
              const SubscriptionStatusCard(),
              const SizedBox(height: AppSpacing.md),
            ],
            _FenceValidationEntry(
              hasActiveSession: hasActiveValidation,
              onTap: () => context.push(AppRoute.fenceValidation.path),
            ),
            const SizedBox(height: AppSpacing.xl),
          ],
          _buildPersonalDevicesSection(context, role),
          
          if (role == UserRole.platformAdmin || role == UserRole.b2bAdmin) ...[
            const SizedBox(height: AppSpacing.lg),
            HighfiCard(
              child: ListTile(
                key: const Key('mine-gateway-reconciliation'),
                contentPadding: EdgeInsets.zero,
                leading: const Icon(Icons.fact_check_outlined),
                title: Text(l10n.gatewayAdminTitle),
                subtitle: Text(l10n.gatewayMineEntryDesc),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => context.push(AppRoute.platformGatewayOverview.path),
              ),
            ),
          ],

          if (role == UserRole.platformAdmin || role == UserRole.b2bAdmin) ...[
            // 高级管理功能
            _buildAdvancedManagement(context, ref),
          ],
          
          const SizedBox(height: AppSpacing.xl),
          
          // 设置
          _buildSettingsSection(context, ref),
          const SizedBox(height: AppSpacing.xl),
          
          // 退出登录
          _buildLogoutSection(context, ref),
        ],
      ),
    );
  }

  void _showEditProfileDialog(
      BuildContext context, WidgetRef ref, dynamic profile) {
    final l10n = AppLocalizations.of(context)!;
    final nameCtrl = TextEditingController(text: profile.name ?? '');
    final accountCtrl = TextEditingController(text: profile.account ?? '');
    final phoneCtrl = TextEditingController(text: profile.phone ?? '');
    String profileDial = dialCodeMemoryCache ??
        (profile.phone != null && profile.phone!.startsWith('+')
            ? (dialFromE164(profile.phone!) ?? guessDialCode())
            : guessDialCode());
    final emailCtrl = TextEditingController(text: profile.email ?? '');
    final pwdCtrl = TextEditingController();
    bool saving = false;

    showDialog(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setDialogState) => AlertDialog(
          key: const Key('edit-profile-dialog'),
          title: Text(l10n.mineEditProfile),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [

                const SizedBox(height: 12),
                TextFormField(
                    key: const Key('edit-profile-name'),
                    controller: nameCtrl,
                    decoration:
                        InputDecoration(labelText: l10n.mineEditFieldName)),
                const SizedBox(height: 12),
                TextFormField(
                    key: const Key('edit-profile-account'),
                    controller: accountCtrl,
                    decoration: InputDecoration(
                        labelText: l10n.mineEditFieldAccount,
                        helperText: l10n.mineEditHintAccount,
                        helperMaxLines: 2)),
                const SizedBox(height: 12),
                PhoneField(
                    controller: phoneCtrl,
                    dialCode: profileDial,
                    onDialChanged: (d) =>
                        setDialogState(() => profileDial = d),
                    labelText: l10n.mineEditFieldPhone,
                    helperText: l10n.mineEditHintPhone),
                const SizedBox(height: 12),
                TextFormField(
                    key: const Key('edit-profile-email'),
                    controller: emailCtrl,
                    keyboardType: TextInputType.emailAddress,
                    decoration: InputDecoration(
                        labelText: l10n.mineEditFieldEmail,
                        helperText: l10n.mineEditHintEmail,
                        helperMaxLines: 2)),
                const SizedBox(height: 12),
                TextFormField(
                    key: const Key('edit-profile-password'),
                    controller: pwdCtrl,
                    obscureText: true,
                    decoration: InputDecoration(
                        labelText: l10n.mineEditFieldCurrentPassword,
                        helperText: l10n.mineEditHintCurrentPassword,
                        helperMaxLines: 2)),
              ],
            ),
          ),
          actions: [
            TextButton(
                onPressed: saving ? null : () => Navigator.pop(ctx),
                child: Text(l10n.commonCancel)),
            FilledButton(
              key: const Key('edit-profile-confirm'),
              onPressed: saving
                  ? null
                  : () async {
                      setDialogState(() => saving = true);
                      final messenger = ScaffoldMessenger.of(context);
                      try {
                        final phoneRaw = phoneCtrl.text.trim();
                        final phoneE164 = phoneRaw.startsWith('+')
                            ? phoneRaw
                            : (phoneRaw.isEmpty
                                ? ''
                                : mergeE164(profileDial, phoneRaw));
                        await ref.read(mineRepositoryProvider).updateProfile({
                          'name': nameCtrl.text.trim(),
                          'account': accountCtrl.text.trim(),
                          'phone': phoneE164,
                          'email': emailCtrl.text.trim(),
                          if (pwdCtrl.text.isNotEmpty)
                            'currentPassword': pwdCtrl.text,
                        });
                        if (!context.mounted) return;
                        Navigator.pop(ctx);
                        messenger.showSnackBar(SnackBar(
                          content: Text(l10n.mineProfileUpdated),
                          backgroundColor: const Color(0xFF2E7D32),
                        ));
                        ref.invalidate(mineControllerProvider);
                      } catch (e) {
                        if (!context.mounted) return;
                        messenger.showSnackBar(SnackBar(
                          content: Text(L10n.instance.commonUpdateFailedWith(userFacingErrorMessage(e, L10n.instance))),
                          backgroundColor: const Color(0xFFD32F2F),
                        ));
                      }
                    },
              child: saving
                  ? const SizedBox(
                      width: 16,
                      height: 16,
                      child: CircularProgressIndicator(
                          strokeWidth: 2, color: Colors.white))
                  : Text(l10n.commonSave),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildProfileSection(profile, BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        HighfiCard(
          key: const Key('mine-profile-card'),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Text(l10n.navMine,
                      style: Theme.of(context).textTheme.titleLarge),
                  const Spacer(),
                  HighfiStatusChip(
                    label: profile.active == true ? l10n.mineAccountNormal : l10n.mineAccountDisabled,
                    color: profile.active == true ? AppColors.success : AppColors.danger,
                    icon: Icons.verified_user_outlined,
                  ),
                  const SizedBox(width: AppSpacing.sm),
                  IconButton(
                    key: const Key('mine-edit-profile'),
                    icon: const Icon(Icons.edit_outlined, size: 20),
                    tooltip: l10n.mineEditProfile,
                    onPressed: () => _showEditProfileDialog(context, ref, profile),
                  ),
                ],
              ),
              const SizedBox(height: AppSpacing.md),
              if (profile.displayName != null)
                Text(l10n.mineProfileName(profile.displayName!),
                    style: Theme.of(context).textTheme.bodyMedium),
              if (profile.phone != null) ...[
                const SizedBox(height: AppSpacing.xs),
                Text(l10n.mineProfilePhone(profile.phone!),
                    style: Theme.of(context).textTheme.bodyMedium),
              ],
              if (profile.account != null && profile.account!.isNotEmpty) ...[
                const SizedBox(height: AppSpacing.xs),
                Text(l10n.mineProfileAccount(profile.account!),
                    style: Theme.of(context).textTheme.bodyMedium),
              ],
              if (profile.email != null && profile.email!.isNotEmpty) ...[
                const SizedBox(height: AppSpacing.xs),
                Text(l10n.mineProfileEmail(profile.email!),
                    style: Theme.of(context).textTheme.bodyMedium),
              ],
              if (profile.role != null) ...[
                const SizedBox(height: AppSpacing.xs),
                Text(l10n.mineProfileRole(profile.role!),
                    style: Theme.of(context).textTheme.bodyMedium),
              ],
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildAdvancedManagement(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(
          l10n.mineAdvancedManagement,
          style: Theme.of(context).textTheme.titleMedium,
        ),
        const SizedBox(height: AppSpacing.md),

        // Worker Management
        HighfiCard(
          child: ListTile(
            key: const Key('mine-worker-management'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.groups_2_outlined),
            title: Text(l10n.mineWorkerTitle),
            subtitle: Text(l10n.mineWorkerManagementDesc),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.go(AppRoute.workerManagement.path),
          ),
        ),
        const SizedBox(height: AppSpacing.md),

        // API Authorization. Platform admins manage every tenant's keys, so send
        // them to the management page instead of the read-only tenant view —
        // two identically named entries made the create action unfindable
        // (GitLab #45).
        HighfiCard(
          child: ListTile(
            key: const Key('mine-api-auth'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.api),
            title: Text(l10n.mineApiAuthTitle),
            subtitle: Text(l10n.mineApiAuthManagementDesc),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.push(
              ref.read(sessionControllerProvider).role?.isPlatformAdmin == true
                  ? AppRoute.platformApiAuth.path
                  : AppRoute.mineApiAuth.path,
            ),
          ),
        ),
      ],
    );
  }


  /// Personal devices & tools. Rendered outside the profile card so the
  /// business section (with the fence-validation entry) stays on the first
  /// screen instead of being pushed below a long device list.
  Widget _buildPersonalDevicesSection(BuildContext context, UserRole? role) {
    final l10n = AppLocalizations.of(context)!;
    // /livestock and /devices are farm-scoped pages the route guard bounces
    // platformAdmin/b2bAdmin away from (GitLab issue #4) — rendering the
    // rows for those roles produced taps that silently snapped back to the
    // admin console. Only the farm-data roles get the entries.
    final showFarmToolRows =
        role == UserRole.owner || role == UserRole.worker;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Personal devices & tools
        Text(
          l10n.minePersonalDevices,
          style: Theme.of(context).textTheme.titleMedium,
        ),
        const SizedBox(height: AppSpacing.md),

        if (showFarmToolRows) ...[
          HighfiCard(
            child: ListTile(
              key: const Key('mine-livestock-mgmt'),
              contentPadding: EdgeInsets.zero,
              leading: const Icon(Icons.pets),
              title: Text(l10n.livestockListTitle),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => context.push(AppRoute.livestockList.path),
            ),
          ),
          const SizedBox(height: AppSpacing.md),
        ],

        if (showFarmToolRows) ...[
          HighfiCard(
            child: ListTile(
              key: const Key('mine-device-mgmt'),
              contentPadding: EdgeInsets.zero,
              leading: const Icon(Icons.devices),
              title: Text(l10n.mineDevicesTitle),
              subtitle: Text(l10n.mineDeviceManagementDesc),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => context.push(AppRoute.devices.path),
            ),
          ),
          const SizedBox(height: AppSpacing.md),

          // Issue #141 M0 entry: device location calibration (owner/worker,
          // same farm-data guard as the rows above).
          const CalibrationEntryTile(),
          const SizedBox(height: AppSpacing.md),
        ],

        HighfiCard(
          child: ListTile(
            key: const Key('mine-gateway-positions'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.wifi_tethering),
            title: Text(l10n.gatewayListTitle),
            subtitle: Text(l10n.gatewayMineEntryDesc),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.push(AppRoute.gatewayPositions.path),
          ),
        ),
        const SizedBox(height: AppSpacing.md),

        HighfiCard(
          child: ListTile(
            key: const Key('mine-coverage-diagnostics'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.signal_cellular_alt),
            title: Text(l10n.coverageTitle),
            subtitle: Text(l10n.coverageMineEntryDesc),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.push(AppRoute.coverageDiagnostics.path),
          ),
        ),
        const SizedBox(height: AppSpacing.md),

        HighfiCard(
          child: ListTile(
            key: const Key('mine-offline-maps'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.map_outlined),
            title: Text(l10n.mineOfflineMapTitle),
            subtitle: Text(l10n.mineOfflineMapDesc),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.push(AppRoute.offlineTileManagement.path),
          ),
        ),
        const SizedBox(height: AppSpacing.md),

        HighfiCard(
          child: ListTile(
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.headset_mic_outlined),
            title: Text(l10n.mineHelpSupportTitle),
            subtitle: Text(l10n.mineHelpSupportDesc),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.push(AppRoute.helpSupport.path),
          ),
        ),
      ],
    );
  }

  Widget _buildSettingsSection(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final locale = ref.watch(localeControllerProvider);
    String currentLabel;
    if (locale == null) {
      currentLabel = l10n.settingsLanguageSystem;
    } else if (locale.languageCode == 'zh') {
      currentLabel = l10n.settingsLanguageZh;
    } else {
      currentLabel = l10n.settingsLanguageEn;
    }
    final timeZoneId = ref.watch(timeZoneControllerProvider);
    // 跟随系统时,时间呈现实际由 活跃牧场(→租户)链 决定 —— 展示真实生效来源
    // GitLab #103: single watch over the farm-switcher state keeps this
    // section reactive to activeFarmId changes — switching ranches must
    // refresh the timezone label immediately.
    final farmState = ref.watch(farmSwitcherControllerProvider);
    final activeFarm = farmState.farms
        .where((f) => f.id == farmState.activeFarmId)
        .toList();
    final activeTz = activeFarm.isEmpty ? null : activeFarm.first.timezone;
    final timeZoneLabel = timeZoneId == null
        ? (activeTz == null
            ? l10n.settingsTimeZoneSystem
            : '${l10n.settingsTimeZoneSystem} · $activeTz')
        : _timeZoneLabel(l10n, timeZoneId);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(
          l10n.settingsTitle,
          style: Theme.of(context).textTheme.titleMedium,
        ),
        const SizedBox(height: AppSpacing.md),
        HighfiCard(
          child: ListTile(
            key: const Key('mine-language-setting'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.language),
            title: Text(l10n.settingsLanguage),
            trailing: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(currentLabel),
                const SizedBox(width: AppSpacing.xs),
                const Icon(Icons.chevron_right),
              ],
            ),
            onTap: () => _showLanguagePicker(context, ref, locale),
          ),
        ),
        const SizedBox(height: AppSpacing.md),
        HighfiCard(
          child: ListTile(
            key: const Key('mine-timezone-setting'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.schedule_outlined),
            title: Text(l10n.settingsTimeZone),
            subtitle: Text(l10n.settingsTimeZoneDesc),
            isThreeLine: false,
            trailing: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(timeZoneLabel),
                const SizedBox(width: AppSpacing.xs),
                const Icon(Icons.chevron_right),
              ],
            ),
            onTap: () => _showTimeZonePicker(context, ref, timeZoneId),
          ),
        ),
      ],
    );
  }

  String _timeZoneLabel(AppLocalizations l10n, String? id) {
    switch (id) {
      case null:
        return l10n.settingsTimeZoneSystem;
      case 'Asia/Shanghai':
        return l10n.settingsTimeZoneChina;
      case 'Asia/Hong_Kong':
        return l10n.settingsTimeZoneHongKong;
      case 'UTC':
        return l10n.settingsTimeZoneUtc;
      case 'Europe/London':
        return l10n.settingsTimeZoneUk;
      case 'America/New_York':
        return l10n.settingsTimeZoneUsEastern;
      case 'Australia/Sydney':
        return l10n.settingsTimeZoneAustraliaEast;
    }
    return id;
  }

  void _showTimeZonePicker(BuildContext context, WidgetRef ref, String? current) {
    final l10n = AppLocalizations.of(context)!;
    showDialog(
      context: context,
      builder: (ctx) => SimpleDialog(
        title: Text(l10n.settingsTimeZone),
       children: [
         RadioGroup<String?>(
           groupValue: current,
           onChanged: (v) {
             Navigator.pop(ctx);
             ref.read(timeZoneControllerProvider.notifier).setTimeZone(v);
           },
           child: Column(
             children: [
               // 统一时区清单(ruling 2026-10-12):与牧场时区下拉同一份
               // kTimezoneOptions;首项"自动（跟随牧场）"= 交还牧场链。
               RadioListTile<String?>(
                 value: null,
                 title: Text(l10n.settingsTimeZoneSystem),
               ),
               for (final option in kTimezoneOptions)
                 RadioListTile<String?>(
                   value: option.name,
                   title: Text(option.label),
                 ),
             ],
           ),
         ),
       ],
      ),
    );
  }

  void _showLanguagePicker(BuildContext context, WidgetRef ref, Locale? current) {
    final l10n = AppLocalizations.of(context)!;
    showDialog(
      context: context,
      builder: (ctx) => SimpleDialog(
        title: Text(l10n.settingsLanguage),
       children: [
         RadioGroup<Locale?>(
           groupValue: current,
           onChanged: (v) => _applyLocale(ctx, ref, v),
           child: Column(
             children: [
               RadioListTile<Locale?>(
                 value: const Locale('zh'),
                 title: Text(l10n.settingsLanguageZh),
               ),
               RadioListTile<Locale?>(
                 value: const Locale('en'),
                 title: Text(l10n.settingsLanguageEn),
               ),
               RadioListTile<Locale?>(
                 value: null,
                 title: Text(l10n.settingsLanguageSystem),
               ),
             ],
           ),
         ),
       ],
      ),
    );
  }

  void _applyLocale(BuildContext context, WidgetRef ref, Locale? locale) {
    Navigator.pop(context);
    ref.read(localeControllerProvider.notifier).setLocale(locale);
  }

  Widget _buildLogoutSection(BuildContext context, WidgetRef ref) {
    final l10n = AppLocalizations.of(context)!;
    final session = ref.watch(sessionControllerProvider);
    final logoutCard = HighfiCard(
      child: ListTile(
        key: const Key('mine-logout'),
        contentPadding: EdgeInsets.zero,
        leading: const Icon(Icons.logout, color: AppColors.danger),
        title: Text(l10n.commonLogout,
            style: const TextStyle(color: AppColors.danger)),
        onTap: () {
          showDialog(
            context: context,
            builder: (ctx) => AlertDialog(
              title: Text(l10n.commonConfirmLogout),
              content: Text(l10n.commonConfirmLogoutMessage),
              actions: [
                TextButton(
                  onPressed: () => Navigator.pop(ctx),
                  child: Text(l10n.commonCancel),
                ),
                TextButton(
                  onPressed: () {
                    Navigator.pop(ctx);
                    ref.read(sessionControllerProvider.notifier).logout();
                  },
                  child: Text(l10n.commonLogoutButton,
                      style: const TextStyle(color: AppColors.danger)),
                ),
              ],
            ),
          );
        },
      ),
    );
    // Super-admin context sessions get a switch-identity entry above logout
    // (UI spec §3 mount point 5; same behavior as the banner's switch).
    if (!session.impersonated) {
      return logoutCard;
    }
    return Column(
      children: [
        HighfiCard(
          child: ListTile(
            key: const Key('mine-switch-identity'),
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.swap_horiz, color: AppColors.warning),
            title: Text(l10n.superMineSwitchIdentity,
                style: const TextStyle(
                    fontWeight: FontWeight.w600, color: AppColors.textPrimary)),
            onTap: () => showQuickSwitchSheet(context),
          ),
        ),
        const SizedBox(height: 8),
        logoutCard,
      ],
    );
  }
}


/// Menu entry for the fence-validation pilot (prototype screen 1): soft green
/// row with a 3px primary bar, a 28x28 white icon tile and an in-progress badge.
class _FenceValidationEntry extends StatelessWidget {
  const _FenceValidationEntry({
    required this.hasActiveSession,
    required this.onTap,
  });

  final bool hasActiveSession;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return GestureDetector(
      key: const Key('mine-fence-validation'),
      onTap: onTap,
      behavior: HitTestBehavior.opaque,
      child: Container(
        clipBehavior: Clip.antiAlias,
        decoration: BoxDecoration(
          color: AppColors.primarySoft,
          borderRadius: AppRadius.mdAll,
          boxShadow: AppShadows.card,
        ),
        child: Row(
          children: [
            Container(width: 3, height: 56, color: AppColors.primary),
            Expanded(
              child: Padding(
                padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.md,
                  vertical: AppSpacing.sm,
                ),
                child: Row(
                  children: [
                    Container(
                      width: 28,
                      height: 28,
                      decoration: const BoxDecoration(
                        color: AppColors.surfaceAlt,
                        borderRadius: AppRadius.smAll,
                      ),
                      child: const Icon(
                        Icons.track_changes,
                        size: 16,
                        color: AppColors.primaryDark,
                      ),
                    ),
                    const SizedBox(width: AppSpacing.sm),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Text(
                            l10n.mineFenceValidation,
                            style: const TextStyle(
                              fontSize: 12.5,
                              fontWeight: FontWeight.w700,
                              color: AppColors.textPrimary,
                            ),
                          ),
                          const SizedBox(height: 1),
                          Text(
                            l10n.mineFenceValidationDesc,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 10,
                              color: AppColors.textSecondary,
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(width: AppSpacing.sm),
                    if (hasActiveSession)
                      ValidationStatusChip(
                        status: ValidationChipStatus.validating,
                        label: l10n.mineFenceValidationInProgress,
                      )
                    else
                      const Icon(
                        Icons.chevron_right,
                        size: 18,
                        color: AppColors.border,
                      ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
