import '../../app/app_route.dart';
import '../../l10n/gen/app_localizations.dart';

/// Localized display labels for [AppRoute] values.
///
/// Localized labels for every [AppRoute]; `AppRoute.label` (Chinese) stays
/// only as enum metadata / test fallback — production UI never reads it.
extension AppRouteL10n on AppRoute {
  String localizedLabel(AppLocalizations l10n) {
    switch (this) {
      case AppRoute.login:
        return l10n.navLogin;
      case AppRoute.selectContext:
        return l10n.superPickerTitle;
      case AppRoute.ranch:
        return l10n.navRanch;
      case AppRoute.twin:
      case AppRoute.twinFever:
      case AppRoute.twinDigestive:
      case AppRoute.twinEstrus:
      case AppRoute.twinEpidemic:
      case AppRoute.twinEpidemicContact:
      case AppRoute.twinFeverDetail:
      case AppRoute.twinDigestiveDetail:
      case AppRoute.twinEstrusDetail:
      case AppRoute.calvingPredictions:
      case AppRoute.sceneLocked:
        return l10n.navTwin;
      case AppRoute.alerts:
        return l10n.navAlerts;
      case AppRoute.mine:
      case AppRoute.mineApiAuth:
      case AppRoute.helpSupport:
      case AppRoute.workerManagement:
      case AppRoute.gatewayPositions:
      case AppRoute.gatewayMark:
      case AppRoute.coverageDiagnostics:
        return l10n.navMine;
      case AppRoute.fence:
      case AppRoute.fenceForm:
      case AppRoute.fenceSites:
      case AppRoute.fenceConflict:
        return l10n.navFence;
      case AppRoute.fenceValidation:
        return l10n.fenceValidationTitle;
      case AppRoute.fenceValidationNew:
        return l10n.fenceValidationNew;
      case AppRoute.fenceValidationDetail:
        return l10n.fenceValidationDetailTitle;
      case AppRoute.fenceValidationCompare:
        return l10n.fenceValidationCompareTitle;
      case AppRoute.fenceValidationGuide:
        return l10n.navFenceValidationGuide;
      case AppRoute.b2bAdmin:
        return l10n.navOverview;
      case AppRoute.b2bAdminFarms:
      case AppRoute.b2bFarmCreation:
      case AppRoute.b2bWorkerDetail:
      case AppRoute.farmCreation:
        return l10n.navFarmManagement;
      case AppRoute.b2bAdminContract:
      case AppRoute.platformContracts:
        return l10n.navContractInfo;
      case AppRoute.b2bAdminRevenue:
      case AppRoute.b2bAdminRevenueDetail:
      case AppRoute.platformRevenue:
        return l10n.navRevenue;
      case AppRoute.devices:
        return l10n.devicesManagement;
      case AppRoute.deviceDetail:
        return l10n.deviceDetailTitle;
      case AppRoute.livestockList:
        return l10n.livestockListTitle;
      case AppRoute.livestockDetail:
        return l10n.livestockDetailTitle;
      case AppRoute.stats:
        return l10n.cmpFeatureStats;
      case AppRoute.subscription:
        return l10n.mineSubscriptionTitle;
      case AppRoute.checkout:
        return l10n.checkoutTitle;
      case AppRoute.subscriptionPlan:
        return l10n.navSubscriptionPlan;
      case AppRoute.admin:
        return l10n.navAdmin;
      case AppRoute.platformAdmin:
        return l10n.navPlatformAdmin;
      case AppRoute.platformSubscriptions:
        return l10n.subServiceManagement;
      case AppRoute.platformSubscriptionHealth:
        return l10n.navSubscriptionHealth;
      case AppRoute.platformDeploymentLicense:
        return l10n.deploymentLicenseTitle;
      case AppRoute.platformApiAuth:
        return l10n.mineApiAuthTitle;
      case AppRoute.platformAuditLog:
        return l10n.adminAuditLog;
      case AppRoute.platformFeatureGates:
        return l10n.adminFeatureGates;
      case AppRoute.platformAnalytics:
        return l10n.adminAnalytics;
      case AppRoute.platformTileAdmin:
        return l10n.adminTileManagement;
      case AppRoute.platformDeviceProfiles:
        return l10n.deviceProfileRuleTitle;
      case AppRoute.platformGpsQuality:
        return l10n.gpsQualityTitle;
      case AppRoute.platformTelemetryImport:
        return l10n.telemetryImportTitle;
      case AppRoute.platformDatagen:
        return l10n.datagenConsoleTitle;
      case AppRoute.platformGatewayOverview:
        return l10n.gatewayAdminTitle;
      case AppRoute.offlineTileManagement:
        return l10n.offlineTileTitle;
    }
  }
}
