import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/features/admin/presentation/gateway_overview_page.dart';
import 'package:hkt_livestock_agentic/features/gateways/domain/gateway_models.dart';
import 'package:hkt_livestock_agentic/features/gateways/presentation/coverage_diagnostics_page.dart';
import 'package:hkt_livestock_agentic/features/gateways/presentation/gateway_list_page.dart';
import 'package:hkt_livestock_agentic/features/gateways/presentation/gateway_mark_page.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/app_route.dart';
import 'package:hkt_livestock_agentic/app/main_shell.dart';
import 'package:hkt_livestock_agentic/app/expiry_popup_handler.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/core/permissions/role_permission.dart';
import 'package:hkt_livestock_agentic/core/models/subscription_tier.dart';
import 'package:hkt_livestock_agentic/features/auth/login_page.dart';
import 'package:hkt_livestock_agentic/features/auth/presentation/context_picker_page.dart';
import 'package:hkt_livestock_agentic/features/auth/presentation/forced_password_change_page.dart'
    as features_auth;
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_contract_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_dashboard_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_farm_list_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_farm_creation_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_revenue_detail_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_worker_detail_page.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_overview_page.dart';
import 'package:hkt_livestock_agentic/features/pages/alerts_page.dart';
import 'package:hkt_livestock_agentic/features/pages/dashboard_page.dart';
import 'package:hkt_livestock_agentic/features/pages/devices_page.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/device_detail_page.dart';
import 'package:hkt_livestock_agentic/features/pages/digestive_detail_page.dart';
import 'package:hkt_livestock_agentic/features/pages/digestive_page.dart';
import 'package:hkt_livestock_agentic/features/pages/epidemic_workbench_page.dart';
import 'package:hkt_livestock_agentic/features/pages/estrus_detail_page.dart';
import 'package:hkt_livestock_agentic/features/pages/estrus_page.dart';
import 'package:hkt_livestock_agentic/features/pages/calving_page.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/scene_locked_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/adjacency_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_detail_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/wizard/site_wizard_page.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_list_page.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_compare_page.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_detail_page.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_guide_page.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_list_page.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/validation_wizard_page.dart';
import 'package:hkt_livestock_agentic/features/pages/fever_detail_page.dart';
import 'package:hkt_livestock_agentic/features/pages/fever_warning_page.dart';
import 'package:hkt_livestock_agentic/features/pages/livestock_detail_page.dart';
import 'package:hkt_livestock_agentic/features/pages/livestock_list_page.dart';
import 'package:hkt_livestock_agentic/features/pages/mine_page.dart';
import 'package:hkt_livestock_agentic/features/pages/stats_page.dart';
import 'package:hkt_livestock_agentic/features/admin/gps_quality/presentation/gps_quality_page.dart';
import 'package:hkt_livestock_agentic/features/admin/telemetry_import/presentation/telemetry_import_page.dart';
import 'package:hkt_livestock_agentic/features/admin/datagen/presentation/datagen_console_page.dart';
import 'package:hkt_livestock_agentic/features/pages/twin_overview_page.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/subscription_checkout_page.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/subscription_plan_page.dart';
import 'package:hkt_livestock_agentic/features/tenant/presentation/pages/tenant_create_page.dart';
import 'package:hkt_livestock_agentic/features/tenant/presentation/pages/tenant_detail_page.dart';
import 'package:hkt_livestock_agentic/features/tenant/presentation/pages/tenant_edit_page.dart';
import 'package:hkt_livestock_agentic/features/tenant/presentation/pages/tenant_list_page.dart';
import 'package:hkt_livestock_agentic/features/worker_management/presentation/worker_list_page.dart';
import 'package:hkt_livestock_agentic/features/admin/presentation/contracts_page.dart';
import 'package:hkt_livestock_agentic/features/admin/presentation/revenue_page.dart';
import 'package:hkt_livestock_agentic/features/admin/presentation/subscription_health_page.dart';
import 'package:hkt_livestock_agentic/features/admin/presentation/subscriptions_page.dart';
import 'package:hkt_livestock_agentic/features/admin/presentation/api_auth_page.dart';
import 'package:hkt_livestock_agentic/features/mine/presentation/help_support_page.dart';
import 'package:hkt_livestock_agentic/features/admin/audit_log/presentation/audit_log_page.dart';
import 'package:hkt_livestock_agentic/features/admin/feature_gate/presentation/feature_gate_page.dart';
import 'package:hkt_livestock_agentic/features/admin/license/presentation/deployment_license_page.dart';
import 'package:hkt_livestock_agentic/features/admin/analytics/presentation/analytics_page.dart';
import 'package:hkt_livestock_agentic/features/admin/tile_admin/presentation/tile_admin_page.dart';
import 'package:hkt_livestock_agentic/features/admin/device_profile_rules/presentation/device_profile_rules_page.dart';
import 'package:hkt_livestock_agentic/features/admin/device_alerts/presentation/device_alerts_page.dart';
import 'package:hkt_livestock_agentic/features/b2b_admin/presentation/b2b_revenue_page.dart';
import 'package:hkt_livestock_agentic/features/mine/presentation/api_auth_page.dart';
import 'package:hkt_livestock_agentic/features/farm_creation/presentation/farm_creation_wizard_page.dart';
import 'package:hkt_livestock_agentic/features/offline_tiles/presentation/offline_tile_management_page.dart';
import 'package:hkt_livestock_agentic/features/offline_fences/presentation/fence_conflict_page.dart';
import 'package:hkt_livestock_agentic/features/offline_fences/domain/cached_fence.dart';

final appRouterProvider = Provider<GoRouter>((ref) {
  final refreshListenable = ValueNotifier<int>(0);
  ref
    ..onDispose(refreshListenable.dispose)
    ..listen(sessionControllerProvider, (_, __) {
      refreshListenable.value++;
    });

  return GoRouter(
    initialLocation: AppRoute.login.path,
    refreshListenable: refreshListenable,
    debugLogDiagnostics: kDebugMode,
    redirect: (context, state) {
      final session = ref.read(sessionControllerProvider);
      final location = state.uri.path;

      if (!session.isLoggedIn) {
        return location == AppRoute.login.path ? null : AppRoute.login.path;
      }

      // NIX-191: accounts still on their initial password are locked to the
      // forced password-change page until the password has been replaced.
      if (session.mustChangePassword) {
        const forcedPath = '/me/password-change';
        return location == forcedPath ? null : forcedPath;
      }

      final role = session.role!;

      // Super-admin root session (design 2026-10-19 §4.7): the picker is the
      // only destination until an entry context is chosen. Switched context
      // sessions (impersonated) fall through to the normal role branches —
      // the context token carries the target role.
      if (role == UserRole.superAdmin && !session.impersonated) {
        const pickerPath = '/select-context';
        return location == pickerPath ? null : pickerPath;
      }

      if (role == UserRole.platformAdmin) {
        return location.startsWith(AppRoute.platformAdmin.path) ||
                location.startsWith('/admin/')
            ? null
            : AppRoute.platformAdmin.path;
      }

      if (role == UserRole.b2bAdmin) {
        // b2b_admin 可访问 /b2b/admin/*、瓦片管理页（/admin/tiles）、设备配置
        // 管理页（/admin/device-profile-rules，后端 @PreAuthorize 均允许 B2B_ADMIN）
        // 以及订阅页（NIX-324：b2b_admin 归订阅端提示，与 owner 同源横幅）
        // 另放行设备管理页（#48：运营概览「设备」快捷入口；后端设备/安装
        // 接口对本租户 B2B_ADMIN 放行，页面为 farm-scoped）。
        if (location.startsWith(AppRoute.b2bAdmin.path) ||
            location == AppRoute.devices.path ||
            location.startsWith('${AppRoute.devices.path}/') ||
            location.startsWith(AppRoute.platformDatagen.path) ||
            location.startsWith(AppRoute.platformTileAdmin.path) ||
            location.startsWith(AppRoute.platformDeviceProfiles.path) ||
            location.startsWith(AppRoute.subscription.path) ||
            location.startsWith(AppRoute.subscriptionPlan.path)) {
          return null;
        }
        return AppRoute.b2bAdmin.path;
      }

      if (location == AppRoute.login.path ||
          location.startsWith(AppRoute.platformAdmin.path)) {
        return AppRoute.ranch.path;
      }

      // /admin/** 管理页仅平台管理员可入（platformAdmin 已在前序分支放行，
      // b2b_admin 的 /admin/datagen、/admin/tiles 亦在前序分支放行）。
      if (location == AppRoute.admin.path ||
          location.startsWith('${AppRoute.admin.path}/')) {
        return AppRoute.ranch.path;
      }

      if (location == AppRoute.workerManagement.path &&
          role != UserRole.owner) {
        return AppRoute.ranch.path;
      }

      // P4 site management is OWNER/B2B_ADMIN only (backend @PreAuthorize).
      // A worker deep link must not render the management shell.
      if ((location == AppRoute.fenceSites.path ||
              location.startsWith('${AppRoute.fenceSites.path}/')) &&
          !RolePermission.canManageSites(role)) {
        return AppRoute.ranch.path;
      }

      // Switched context sessions (impersonated OWNER/WORKER) land back on
      // the picker right after the confirm sheet — the picker is root-only,
      // so route them to their role home. Platform/B2B contexts are already
      // redirected by their own branches above (2026-10-20 fix: without
      // this the ranch page never appeared after tapping "进入").
      if (location == AppRoute.selectContext.path) {
        return AppRoute.ranch.path;
      }

      return null;
    },
    routes: [
      GoRoute(
        path: AppRoute.login.path,
        name: AppRoute.login.routeName,
        builder: (context, state) => const LoginPage(),
      ),
      // Super-admin entry-context picker (design 2026-10-19): top-level,
      // outside shells — the redirect above sends every root SUPER_ADMIN
      // session here until a context is chosen.
      GoRoute(
        path: AppRoute.selectContext.path,
        name: AppRoute.selectContext.routeName,
        builder: (context, state) => const ContextPickerPage(),
      ),
      // NIX-191: forced initial-password change (top-level, outside shells —
      // the redirect lock above routes every other location here until done).
      GoRoute(
        path: '/me/password-change',
        builder: (context, state) =>
            const features_auth.ForcedPasswordChangePage(),
      ),
      ShellRoute(
        builder: (context, state, child) {
          return ExpiryPopupHandler(
            child: MainShell(
              location: state.uri.path,
              child: child,
            ),
          );
        },
        routes: [
          GoRoute(
            path: AppRoute.ranch.path,
            name: AppRoute.ranch.routeName,
            // Tab switches swap the whole shell child, so the default
            // Cupertino transition would keep the outgoing (map-heavy) page
            // compositing on screen for the whole 500ms animation — the
            // "ghost map" on iOS. Tabs are hard switches (issue #25).
            pageBuilder: (context, state) => NoTransitionPage(
              key: state.pageKey,
              child: const RanchPage(),
            ),
          ),
          GoRoute(
            path: AppRoute.twin.path,
            name: AppRoute.twin.routeName,
            // NIX-245: twin overview merged into the ranch overview tab
            redirect: (context, state) => state.uri.path == AppRoute.twin.path
              ? AppRoute.ranch.path
              : null,
            builder: (context, state) => const TwinOverviewPage(),
            routes: [
              GoRoute(
                path: 'fever',
                name: AppRoute.twinFever.routeName,
                builder: (context, state) => const FeverWarningPage(),
                routes: [
                  GoRoute(
                    path: ':livestockId',
                    name: AppRoute.twinFeverDetail.routeName,
                    builder: (context, state) {
                      final id = state.pathParameters['livestockId']!;
                      return FeverDetailPage(livestockId: id);
                    },
                  ),
                ],
              ),
              GoRoute(
                path: 'digestive',
                name: AppRoute.twinDigestive.routeName,
                builder: (context, state) => const DigestivePage(),
                routes: [
                  GoRoute(
                    path: ':livestockId',
                    name: AppRoute.twinDigestiveDetail.routeName,
                    builder: (context, state) {
                      final id = state.pathParameters['livestockId']!;
                      return DigestiveDetailPage(livestockId: id);
                    },
                  ),
                ],
              ),
              GoRoute(
                path: 'estrus',
                name: AppRoute.twinEstrus.routeName,
                builder: (context, state) => const EstrusPage(),
                routes: [
                  GoRoute(
                    path: ':livestockId',
                    name: AppRoute.twinEstrusDetail.routeName,
                    builder: (context, state) {
                      final id = state.pathParameters['livestockId']!;
                      return EstrusDetailPage(livestockId: id);
                    },
                  ),
                ],
              ),
              GoRoute(
                path: 'epidemic',
                name: AppRoute.twinEpidemic.routeName,
                builder: (context, state) {
                  final source = state.uri.queryParameters['sourceLivestockId'];
                  final viewName = state.uri.queryParameters['view'] ?? 'disposition';
                  final view = switch (viewName) {
                    'records' => EpidemicWorkbenchView.records,
                    'network' => EpidemicWorkbenchView.network,
                    _ => EpidemicWorkbenchView.disposition,
                  };
                  return EpidemicWorkbenchPage(
                    sourceLivestockId: source,
                    initialView: view,
                  );
                },
                routes: [
                  GoRoute(
                    path: 'contacts/:livestockId',
                    name: AppRoute.twinEpidemicContact.routeName,
                    redirect: (context, state) {
                      final id = state.pathParameters['livestockId']!;
                      return '/twin/epidemic?view=network&sourceLivestockId=$id';
                    },
                  ),
                ],
              ),
              GoRoute(
                path: 'calving-predictions',
                name: AppRoute.calvingPredictions.routeName,
                builder: (context, state) => const CalvingPage(),
              ),
              GoRoute(
                path: 'scene-locked',
                name: AppRoute.sceneLocked.routeName,
                builder: (context, state) {
                  final scene = state.uri.queryParameters['scene'] ?? '';
                  return SceneLockedPage(scene: scene);
                },
              ),
            ],
          ),
          GoRoute(
            path: AppRoute.alerts.path,
            name: AppRoute.alerts.routeName,
           pageBuilder: (context, state) => NoTransitionPage(
             key: state.pageKey,
             child: Consumer(
               builder: (context, ref, child) {
                 final role = ref.watch(sessionControllerProvider).role!;
                final category = state.uri.queryParameters['category'];
                final fenceId = state.uri.queryParameters['fenceId'];
                 return AlertsPage(
                   role: role,
                   bucket: state.uri.queryParameters['bucket'],
                   asset: state.uri.queryParameters['asset'],
                   category: category,
                   fenceId: fenceId,
                   source: state.uri.queryParameters['source'],
                   // Comma-separated alert type filter (plan T10, e.g. the
                   // presence entry link ?types=RETURN_HOME,OUTLIER).
                   types: state.uri.queryParameters['types'],
                 );
                },
              ),
            ),
          ),
          GoRoute(
            path: AppRoute.mine.path,
            name: AppRoute.mine.routeName,
            pageBuilder: (context, state) => NoTransitionPage(
              key: state.pageKey,
              child: const MinePage(),
            ),
          ),
          GoRoute(
            path: AppRoute.workerManagement.path,
            name: AppRoute.workerManagement.routeName,
            builder: (context, state) => const WorkerListPage(),
          ),
          GoRoute(
            path: AppRoute.fenceSites.path,
            name: AppRoute.fenceSites.routeName,
            // Bottom-nav tab swaps must be instant (issue #25): the default
            // Cupertino transition keeps the outgoing map-heavy page
            // compositing for ~500ms — the iOS "ghost map".
            pageBuilder: (context, state) => NoTransitionPage(
              key: state.pageKey,
              child: SiteManagementListPage(
                onOpenSite: (site) =>
                    context.push('/fence/sites/${site.id}'),
                onCreate: () async {
                  final createdId = await context.push<String>(
                    AppRoute.fenceSiteWizard.path,
                  );
                  if (createdId != null && context.mounted) {
                    context.push('/fence/sites/$createdId');
                  }
                },
              ),
            ),
          ),
          GoRoute(
            path: AppRoute.fenceSiteWizard.path,
            name: AppRoute.fenceSiteWizard.routeName,
            builder: (context, state) => const SiteWizardPage(),
          ),
          GoRoute(
            path: AppRoute.fenceSiteDetail.path,
            name: AppRoute.fenceSiteDetail.routeName,
            builder: (context, state) {
              final siteId = state.pathParameters['siteId']!;
              return SiteDetailPage(
                siteId: siteId,
                onAdjacency: () =>
                    context.push('/fence/sites/$siteId/adjacency'),
              );
            },
          ),
          GoRoute(
            path: AppRoute.fenceSiteAdjacency.path,
            name: AppRoute.fenceSiteAdjacency.routeName,
            builder: (context, state) => AdjacencyPage(
              siteId: state.pathParameters['siteId']!,
            ),
          ),
          // Static fence-validation paths must be registered before the
          // dynamic `/fence-validation/:sessionId` detail route.
          GoRoute(
            path: AppRoute.fenceValidationNew.path,
            name: AppRoute.fenceValidationNew.routeName,
            builder: (context, state) => const ValidationWizardPage(),
          ),
          GoRoute(
            path: AppRoute.fenceValidationCompare.path,
            name: AppRoute.fenceValidationCompare.routeName,
            builder: (context, state) => const ValidationComparePage(),
          ),
          GoRoute(
            path: AppRoute.fenceValidationGuide.path,
            name: AppRoute.fenceValidationGuide.routeName,
            builder: (context, state) => const ValidationGuidePage(),
          ),
          GoRoute(
            path: AppRoute.fenceValidationDetail.path,
            name: AppRoute.fenceValidationDetail.routeName,
            redirect: (context, state) {
              final sessionId = int.tryParse(
                state.pathParameters['sessionId'] ?? '',
              );
              return sessionId == null
                  ? AppRoute.fenceValidation.path
                  : null;
            },
            builder: (context, state) => ValidationDetailPage(
              sessionId: int.parse(state.pathParameters['sessionId']!),
            ),
          ),
          GoRoute(
            path: AppRoute.fenceValidation.path,
            name: AppRoute.fenceValidation.routeName,
            builder: (context, state) => const ValidationListPage(),
          ),
          GoRoute(
            path: AppRoute.platformAdmin.path,
            name: AppRoute.platformAdmin.routeName,
            builder: (context, state) => const TenantListPage(),
            routes: [
              GoRoute(
                path: 'create',
                name: 'ops-tenant-create',
                builder: (context, state) => const TenantCreatePage(),
              ),
              GoRoute(
                path: ':id',
                name: 'ops-tenant-detail',
                builder: (context, state) {
                  final id = state.pathParameters['id']!;
                  return TenantDetailPage(id: id);
                },
                routes: [
                  GoRoute(
                    path: 'edit',
                    name: 'ops-tenant-edit',
                    builder: (context, state) {
                      final id = state.pathParameters['id']!;
                      return TenantEditPage(id: id);
                    },
                  ),
                ],
              ),
            ],
          ),
          GoRoute(
            path: AppRoute.livestockDetail.path,
            name: AppRoute.livestockDetail.routeName,
            builder: (context, state) {
              final livestockId = state.uri.pathSegments.last;
              return LivestockDetailPage(livestockId: livestockId);
            },
          ),
         GoRoute(
           path: AppRoute.devices.path,
           name: AppRoute.devices.routeName,
           builder: (context, state) => const DevicesPage(),
         ),
          GoRoute(
            path: AppRoute.deviceDetail.path,
            name: AppRoute.deviceDetail.routeName,
            builder: (context, state) {
              final deviceId = state.pathParameters['deviceId']!;
              return DeviceDetailPage(deviceId: deviceId);
            },
          ),
          GoRoute(
            path: AppRoute.livestockList.path,
            name: AppRoute.livestockList.routeName,
            builder: (context, state) => const LivestockListPage(),
          ),
         GoRoute(
            path: AppRoute.stats.path,
            name: AppRoute.stats.routeName,
            builder: (context, state) => const StatsPage(),
          ),
          GoRoute(
            path: '/dashboard',
            name: 'legacy-dashboard',
            builder: (context, state) => const DashboardPage(),
          ),
          GoRoute(
            path: AppRoute.b2bAdmin.path,
            name: AppRoute.b2bAdmin.routeName,
            builder: (context, state) => const B2bDashboardPage(),
            routes: [
              GoRoute(
                path: 'farms',
                name: AppRoute.b2bAdminFarms.routeName,
                builder: (context, state) => const B2bFarmListPage(),
                routes: [
                  GoRoute(
                    path: 'create',
                    name: AppRoute.b2bFarmCreation.routeName,
                    builder: (context, state) => const B2bFarmCreationPage(),
                  ),
                  GoRoute(
                    path: ':farmId',
                    name: AppRoute.b2bWorkerDetail.routeName,
                    builder: (context, state) {
                      final farmId = state.pathParameters['farmId']!;
                      return B2bWorkerDetailPage(farmId: farmId);
                    },
                  ),
                ],
              ),
              GoRoute(
                path: 'contract',
                name: AppRoute.b2bAdminContract.routeName,
                builder: (context, state) => const B2bContractPage(),
              ),
              GoRoute(
                path: 'revenue',
                name: AppRoute.b2bAdminRevenue.routeName,
                builder: (context, state) => const B2bRevenuePage(),
                routes: [
                  GoRoute(
                    path: ':id',
                    name: AppRoute.b2bAdminRevenueDetail.routeName,
                    builder: (context, state) {
                      final id = state.pathParameters['id']!;
                      return B2bRevenueDetailPage(periodId: id);
                    },
                  ),
                ],
              ),
            ],
          ),
          GoRoute(
            path: AppRoute.platformContracts.path,
            name: AppRoute.platformContracts.routeName,
            builder: (context, state) => const ContractsPage(),
          ),
          GoRoute(
            path: AppRoute.platformRevenue.path,
            name: AppRoute.platformRevenue.routeName,
            builder: (context, state) => const RevenuePage(),
          ),
          GoRoute(
            path: AppRoute.platformSubscriptions.path,
            name: AppRoute.platformSubscriptions.routeName,
            builder: (context, state) => const SubscriptionsPage(),
          ),
          GoRoute(
            path: AppRoute.platformDeploymentLicense.path,
            name: AppRoute.platformDeploymentLicense.routeName,
            builder: (context, state) => const DeploymentLicensePage(),
          ),
          GoRoute(
            path: AppRoute.platformApiAuth.path,
            name: AppRoute.platformApiAuth.routeName,
            builder: (context, state) => const ApiAuthPage(),
          ),
          GoRoute(
            path: AppRoute.mineApiAuth.path,
            name: AppRoute.mineApiAuth.routeName,
            builder: (context, state) => const MineApiAuthPage(),
          ),
          GoRoute(
            path: AppRoute.helpSupport.path,
            name: AppRoute.helpSupport.routeName,
            builder: (context, state) => const HelpSupportPage(),
          ),
          // Issue #141 M1 calibration overview (M0 mine tile + device-detail
          // entry). Farm-scoped: the redirect above bounces platformAdmin /
          // b2bAdmin to their consoles, owner/worker pass through.
          GoRoute(
            path: AppRoute.calibration.path,
            name: AppRoute.calibration.routeName,
            builder: (context, state) => const CalibrationOverviewPage(),
          ),
          GoRoute(
            path: AppRoute.platformSubscriptionHealth.path,
            name: AppRoute.platformSubscriptionHealth.routeName,
            builder: (context, state) => const SubscriptionHealthPage(),
          ),
          GoRoute(
            path: AppRoute.platformAuditLog.path,
            name: AppRoute.platformAuditLog.routeName,
            builder: (context, state) => const AuditLogPage(),
          ),
          GoRoute(
            path: AppRoute.platformFeatureGates.path,
            name: AppRoute.platformFeatureGates.routeName,
            builder: (context, state) => const FeatureGatePage(),
          ),
          GoRoute(
            path: AppRoute.platformAnalytics.path,
            name: AppRoute.platformAnalytics.routeName,
            builder: (context, state) => const AnalyticsPage(),
          ),
          GoRoute(
            path: AppRoute.platformTileAdmin.path,
            name: AppRoute.platformTileAdmin.routeName,
            builder: (context, state) => const TileAdminPage(),
          ),
          GoRoute(
            path: AppRoute.platformDeviceProfiles.path,
            name: AppRoute.platformDeviceProfiles.routeName,
            builder: (context, state) => const DeviceProfileRulesPage(),
          ),
          GoRoute(
            path: AppRoute.platformDeviceAlerts.path,
            name: AppRoute.platformDeviceAlerts.routeName,
            builder: (context, state) => const DeviceAlertsPage(),
          ),
          GoRoute(
            path: AppRoute.coverageDiagnostics.path,
            name: AppRoute.coverageDiagnostics.routeName,
            builder: (context, state) => const CoverageDiagnosticsPage(),
          ),
          GoRoute(
            path: AppRoute.gatewayPositions.path,
            name: AppRoute.gatewayPositions.routeName,
            builder: (context, state) => const GatewayListPage(),
          ),
          GoRoute(
            path: AppRoute.gatewayMark.path,
            name: AppRoute.gatewayMark.routeName,
            builder: (context, state) {
              final id = state.pathParameters['gatewayId'] ?? '';
              final extra = state.extra;
              final item = extra is GatewayDiscoveryItem
                  ? extra
                  : GatewayDiscoveryItem(
                      gatewayId: Uri.decodeComponent(id),
                      lastSeen: null,
                      frames: 0,
                      avgRssi: null,
                      registered: false,
                    );
              return GatewayMarkPage(item: item);
            },
          ),
          GoRoute(
            path: AppRoute.platformGatewayOverview.path,
            name: AppRoute.platformGatewayOverview.routeName,
            builder: (context, state) => const GatewayOverviewPage(),
          ),
          GoRoute(
            path: AppRoute.platformGpsQuality.path,
            name: AppRoute.platformGpsQuality.routeName,
            builder: (context, state) => const GpsQualityPage(),
          ),
          GoRoute(
            path: AppRoute.platformTelemetryImport.path,
            name: AppRoute.platformTelemetryImport.routeName,
            builder: (context, state) => const TelemetryImportPage(),
          ),
          GoRoute(
            path: AppRoute.platformDatagen.path,
            name: AppRoute.platformDatagen.routeName,
            builder: (context, state) => const DatagenConsolePage(),
          ),
        ],
      ),
      GoRoute(
        path: AppRoute.subscriptionPlan.path,
        name: AppRoute.subscriptionPlan.routeName,
        builder: (context, state) => const SubscriptionPlanPage(),
      ),
      GoRoute(
        path: AppRoute.subscription.path,
        name: AppRoute.subscription.routeName,
        builder: (context, state) => const SubscriptionPlanPage(),
      ),
      GoRoute(
        path: AppRoute.checkout.path,
        name: AppRoute.checkout.routeName,
        builder: (context, state) {
          final extra = state.extra as Map<String, dynamic>?;
          if (extra == null) return const SubscriptionPlanPage();
          return SubscriptionCheckoutPage(
            tier: extra['tier'] as SubscriptionTier,
            livestockCount: extra['livestockCount'] as int,
          );
        },
      ),
      GoRoute(
        path: AppRoute.farmCreation.path,
        name: AppRoute.farmCreation.routeName,
        builder: (context, state) => const FarmCreationWizardPage(),
      ),
      GoRoute(
        path: AppRoute.offlineTileManagement.path,
        name: AppRoute.offlineTileManagement.routeName,
        builder: (context, state) => const OfflineTileManagementPage(),
      ),
      GoRoute(
        path: AppRoute.fenceConflict.path,
        name: AppRoute.fenceConflict.routeName,
        builder: (context, state) {
          final extra = state.extra as Map<String, dynamic>?;
          if (extra == null) {
            return const Scaffold(body: Center(child: Text('缺少冲突数据')));
          }
          return FenceConflictPage(
            conflict: extra['conflict'] as FenceConflict,
            onKeepLocal: extra['onKeepLocal'] as VoidCallback,
            onKeepServer: extra['onKeepServer'] as VoidCallback,
          );
        },
      ),
    ],
  );
});
