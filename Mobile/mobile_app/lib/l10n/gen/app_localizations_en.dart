// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class AppLocalizationsEn extends AppLocalizations {
  AppLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get commonConfirm => 'Confirm';

  @override
  String get commonCancel => 'Cancel';

  @override
  String get commonSave => 'Save';

  @override
  String get commonDelete => 'Delete';

  @override
  String get commonEdit => 'Edit';

  @override
  String get commonBack => 'Back';

  @override
  String get commonLoading => 'Loading...';

  @override
  String get commonRetry => 'Retry';

  @override
  String get commonError => 'Error';

  @override
  String get commonSuccess => 'Success';

  @override
  String get commonSearch => 'Search';

  @override
  String get commonLogout => 'Log Out';

  @override
  String get commonSubmit => 'Submit';

  @override
  String get commonClose => 'Close';

  @override
  String get commonAll => 'All';

  @override
  String get commonNone => 'None';

  @override
  String get commonUnknown => 'Unknown';

  @override
  String get settingsLanguage => 'Language';

  @override
  String get settingsLanguageZh => '中文';

  @override
  String get settingsLanguageEn => 'English';

  @override
  String get settingsLanguageSystem => 'System';

  @override
  String get settingsTimeZone => 'Time Zone';

  @override
  String get settingsTimeZoneDesc =>
      'China time zones use AMap tiles; others use OpenStreetMap';

  @override
  String get settingsTimeZoneSystem => 'Automatic (follow farm)';

  @override
  String get settingsTimeZoneChina => 'China Standard Time (Beijing)';

  @override
  String get settingsTimeZoneHongKong => 'Hong Kong Time';

  @override
  String get settingsTimeZoneUtc => 'Coordinated Universal Time (UTC)';

  @override
  String get settingsTimeZoneUk => 'United Kingdom';

  @override
  String get settingsTimeZoneUsEastern => 'US Eastern Time';

  @override
  String get settingsTimeZoneAustraliaEast => 'Australian Eastern Time';

  @override
  String get settingsTitle => 'Settings';

  @override
  String get errorAuthFailed => 'Authentication failed';

  @override
  String get errorServer => 'Server error';

  @override
  String get errorTenantDisabled => 'Tenant disabled';

  @override
  String get errorLoginFailed => 'Login failed';

  @override
  String get errorLoginCheckInput =>
      'Login failed, please check your phone and password';

  @override
  String get errorLoginCheckPhone =>
      'Login failed — check the phone number and password';

  @override
  String get errorLoginCheckEmail =>
      'Login failed — check the email and password';

  @override
  String get errorLoginCheckAccount =>
      'Login failed — check the account and password';

  @override
  String get adminApiAuthDisable => 'Disable';

  @override
  String get adminApiAuthEnable => 'Enable';

  @override
  String get adminApiAuthStatusDisabled => 'Disabled';

  @override
  String get adminApiAuthStatusRevoked => 'Revoked';

  @override
  String get adminApiAuthRevokedHint =>
      'A revoked key cannot be restored — issue a new one';

  @override
  String get adminApiAuthStatusUpdated => 'Key status updated';

  @override
  String get adminApiAuthKeyDeleted => 'Key deleted';

  @override
  String get adminApiAuthDisableConfirmTitle => 'Disable this API key?';

  @override
  String adminApiAuthDisableConfirmBody(Object name) {
    return 'Calls using this key fail immediately after it is disabled. Key: $name';
  }

  @override
  String get adminApiAuthRevokeConfirmTitle => 'Delete this API key?';

  @override
  String adminApiAuthRevokeConfirmBody(Object name) {
    return 'Deleting is permanent and calls using this key fail immediately. Key: $name';
  }

  @override
  String get navLogin => 'Login';

  @override
  String get navRanch => 'Ranch';

  @override
  String get navTwin => 'Digital Twin';

  @override
  String get navAlerts => 'Alerts';

  @override
  String get navMine => 'Profile';

  @override
  String get navFence => 'Geofence';

  @override
  String get navAdmin => 'Admin';

  @override
  String get navPlatformAdmin => 'Platform Console';

  @override
  String get navSubscriptionPlan => 'Subscription Plans';

  @override
  String get navSubscriptionHealth => 'Subscription Health';

  @override
  String get navFenceValidationGuide => 'Validation Guide';

  @override
  String get navOverview => 'Overview';

  @override
  String get navFarmManagement => 'Farms';

  @override
  String get navContractInfo => 'Contracts';

  @override
  String get navRevenue => 'Revenue';

  @override
  String get platformAdminTitle => 'Platform Admin';

  @override
  String get farmEmptyGuidance =>
      'No farm assigned yet. Please contact your administrator.';

  @override
  String get authAppTitle => 'BoviScout';

  @override
  String get authSubtitle => 'Intelligent Livestock Management';

  @override
  String get authPhoneLabel => 'Phone / Email / Account';

  @override
  String get authPhoneHint => 'Enter phone, email or account';

  @override
  String get authPasswordLabel => 'Password';

  @override
  String get authPasswordHint => 'Enter password';

  @override
  String get authLoginButton => 'Log In';

  @override
  String authLoginFailed(String error) {
    return 'Login failed: $error';
  }

  @override
  String commonLoadFailedWith(Object message) {
    return 'Load failed: $message';
  }

  @override
  String commonUpdateFailedWith(Object message) {
    return 'Update failed: $message';
  }

  @override
  String commonOperationFailedWith(Object message) {
    return 'Operation failed: $message';
  }

  @override
  String commonRemoveFailedWith(Object message) {
    return 'Remove failed: $message';
  }

  @override
  String commonCreateFailedWith(Object message) {
    return 'Create failed: $message';
  }

  @override
  String commonSaveFailedWith(Object message) {
    return 'Save failed: $message';
  }

  @override
  String get highfiStateNormal => 'Normal';

  @override
  String get highfiStateLoading => 'Loading';

  @override
  String get highfiStateEmpty => 'Empty';

  @override
  String get highfiStateError => 'Error';

  @override
  String get highfiStateForbidden => 'No permission';

  @override
  String get highfiStateOffline => 'Offline';

  @override
  String get secHealthAllTapHint => 'View all health alerts';

  @override
  String get deviceStatusOnline => 'Online';

  @override
  String get deviceStatusOffline => 'Offline';

  @override
  String get deviceStatusLowBattery => 'Low Battery';

  @override
  String get livestockHealthHealthy => 'Healthy';

  @override
  String get livestockHealthWatch => 'Watch';

  @override
  String get livestockHealthAbnormal => 'Abnormal';

  @override
  String get authLoginFormTitle => 'Account Login';

  @override
  String get authOnlineMode => 'Online Mode';

  @override
  String get authPhoneInvalid => 'Enter a valid 11-digit phone number';

  @override
  String get authLoginDescription =>
      'Sign in to manage your livestock, fences, and alerts.';

  @override
  String get deviceTypeGps => 'GPS Tracker';

  @override
  String get deviceDetailTitle => 'Device detail';

  @override
  String get deviceDetailBasic => 'Basic info';

  @override
  String get deviceDetailSignal => 'Signal & communication';

  @override
  String get deviceDetailBinding => 'Binding';

  @override
  String get deviceDetailRuntime => 'Runtime';

  @override
  String get deviceDetailLifecycle => 'Lifecycle';

  @override
  String get deviceDetailLastReport => 'Last report';

  @override
  String get deviceDetailGateway => 'Last gateway';

  @override
  String get deviceDetailSerial => 'Serial no.';

  @override
  String get deviceDetailPlatform => 'Platform device ID';

  @override
  String get deviceDetailEui => 'DevEUI';

  @override
  String get deviceDetailAntiTamper => 'Anti-tamper';

  @override
  String get deviceDetailNormal => 'Normal';

  @override
  String get deviceDetailTriggered => 'Triggered';

  @override
  String get deviceDetailNone => 'Not bound';

  @override
  String get deviceTypeRumenCapsule => 'Rumen Capsule';

  @override
  String get deviceTypeEarTag => 'Ear Tag';

  @override
  String get subscriptionTierBasic => 'Basic';

  @override
  String get subscriptionTierStandard => 'Standard';

  @override
  String get subscriptionTierStandardPlus => 'Standard+';

  @override
  String get subscriptionTierPremium => 'Premium';

  @override
  String get subscriptionTierEnterprise => 'Enterprise';

  @override
  String get commonLoadFailed => 'Loading Failed';

  @override
  String get networkErrorTimeout =>
      'Connection timed out. Check your network, or turn off any VPN or proxy and try again.';

  @override
  String get networkErrorOffline =>
      'Network unavailable. Check your network settings.';

  @override
  String get networkErrorRefused =>
      'Could not reach the server. Verify the server address and try again.';

  @override
  String get networkErrorTls =>
      'Secure connection check failed. Check your network environment or contact the administrator.';

  @override
  String get networkErrorGeneric =>
      'Could not connect to the server. Check your network and try again.';

  @override
  String get commonOperationFailed =>
      'Operation failed, please try again later or contact the administrator.';

  @override
  String get resourceNotFoundTitle =>
      'This record is not in the current farm, or it has been deleted';

  @override
  String get resourceNotFoundDescription =>
      'Switch to the farm that owns this record and try again';

  @override
  String get resourceNotFoundBack => 'Back to ranch';

  @override
  String commonDeleteFailed(String error) {
    return 'Delete failed: $error';
  }

  @override
  String get commonConfirmDelete => 'Confirm Delete';

  @override
  String get commonConfirmLogout => 'Confirm Logout';

  @override
  String get commonConfirmLogoutMessage => 'Are you sure you want to log out?';

  @override
  String get ranchFenceList => 'Fence List';

  @override
  String get ranchNewFence => 'New Fence';

  @override
  String get ranchNoFence => 'No Fences';

  @override
  String get ranchCollapseFenceList => 'Collapse Fence List';

  @override
  String get ranchEditBoundary => 'Edit Boundary';

  @override
  String ranchFenceDeleted(String name) {
    return 'Deleted fence $name';
  }

  @override
  String get fenceDeleteAlertsPrompt =>
      'How should this fence\'s alert history be handled?';

  @override
  String get fenceDeleteKeepAlerts => 'Keep alert records (unlink only)';

  @override
  String get fenceDeleteWithAlerts => 'Delete along with alert history';

  @override
  String ranchFenceDeletedWithAlerts(String name, int count) {
    return 'Deleted fence $name and $count alerts';
  }

  @override
  String get fenceDeleteValidationWarning =>
      'A validation session linked to this fence will be aborted automatically; its history is kept.';

  @override
  String ranchFenceDeletedWithSessions(String name, int count) {
    return 'Deleted fence $name; aborted $count validation session(s) (history kept)';
  }

  @override
  String ranchConfirmDeleteFence(String name) {
    return 'Confirm delete $name? This cannot be undone.';
  }

  @override
  String get ranchFenceActive => 'Active';

  @override
  String get ranchFenceInactive => 'Inactive';

  @override
  String ranchLivestockCountHead(String count) {
    return '$count head';
  }

  @override
  String get commonNotApplicable => 'N/A';

  @override
  String ranchPeekInFence(String percent) {
    return 'In Fence $percent%';
  }

  @override
  String ranchPeekHealth(String percent) {
    return 'Health $percent%';
  }

  @override
  String ranchPeekAlertCount(String count) {
    return '$count Alerts';
  }

  @override
  String get ranchSectionFenceAlerts => 'Fence Alerts';

  @override
  String get ranchSectionFenceNormal => 'Fence Normal';

  @override
  String get ranchSectionHealthAlerts => 'Health Alerts';

  @override
  String get ranchSectionLivestockHealthy => 'Livestock Healthy';

  @override
  String get ranchSectionFenceAlertDetail => 'Fence Alert Details';

  @override
  String get ranchSectionHealthAlertDetail => 'Health Alert Details';

  @override
  String get ranchCapabilityFenceNote =>
      'The system can detect fence breaches; positioning accuracy depends on GPS signal.';

  @override
  String get ranchCapabilityHealthNote =>
      'The system notifies you of health anomalies; onsite verification is required.';

  @override
  String get ranchAlertTypeFenceBreach => 'Breach';

  @override
  String get ranchAlertTypeFenceApproach => 'Approaching Fence';

  @override
  String get ranchAlertTypeZoneApproach => 'Approaching Zone';

  @override
  String get ranchAlertTypeFever => 'Fever';

  @override
  String get ranchAlertTypeDigestive => 'Digestive Issue';

  @override
  String get ranchAlertTypeEstrus => 'Estrus';

  @override
  String get ranchAlertTypeEpidemic => 'Epidemic';

  @override
  String get ranchAlertTypeCalving => 'Calving';

  @override
  String get ranchAlertTypeShortApproach => 'Approach';

  @override
  String get ranchAlertTypeShortZone => 'Zone';

  @override
  String get ranchAlertTypeShortDigestive => 'Digestive';

  @override
  String get ranchAlertTypeEstrusHighScore => 'High Estrus Score';

  @override
  String get ranchAlertTypeEpidemicRisk => 'Epidemic Risk';

  @override
  String get ranchHealthStatusCritical => 'Critical';

  @override
  String get ranchHealthStatusWarning => 'Warning';

  @override
  String get ranchHealthStatusNormal => 'Normal';

  @override
  String get ranchAlertStatusActive => 'Active';

  @override
  String get ranchAlertStatusDismissed => 'Dismissed';

  @override
  String get ranchAlertStatusAutoResolved => 'Auto Resolved';

  @override
  String get ranchAlertStatusHandled => 'Handled';

  @override
  String get ranchAlertStatusArchived => 'Archived';

  @override
  String ranchTimeMinutesAgo(int minutes) {
    return '$minutes min ago';
  }

  @override
  String ranchTimeHoursAgo(int hours) {
    return '$hours hr ago';
  }

  @override
  String ranchTimeDaysAgo(int days) {
    return '$days d ago';
  }

  @override
  String get ranchTimeUnknown => 'Unknown';

  @override
  String get ranchFieldStatus => 'Status';

  @override
  String get ranchFieldPrimaryAlert => 'Primary Alert';

  @override
  String get ranchFieldLocation => 'Location';

  @override
  String get ranchFieldType => 'Type';

  @override
  String get ranchFieldDistanceToFence => 'Distance to Fence';

  @override
  String get ranchFieldDirection => 'Direction';

  @override
  String get ranchFieldOccurredTime => 'Occurred At';

  @override
  String get ranchFieldTime => 'Time';

  @override
  String get ranchFieldAbnormalType => 'Abnormal Type';

  @override
  String get ranchActionDismiss => 'Dismiss';

  @override
  String ranchFenceBreachCount(String count) {
    return 'Breach $count head';
  }

  @override
  String ranchFenceApproachCount(String count) {
    return 'Approach $count head';
  }

  @override
  String ranchAutoResolvedCount(String count) {
    return 'Auto Resolved ($count)';
  }

  @override
  String get dashboardNoData => 'No Dashboard Data';

  @override
  String get dashboardTodayOverview => 'Today\'s Ranch Overview';

  @override
  String get dashboardFarmOverview => 'Ranch Overview';

  @override
  String get dashboardNoFarm => 'No Ranch Yet';

  @override
  String get dashboardCreateFirstFarmDesc =>
      'Create your first ranch to start managing livestock';

  @override
  String get dashboardCreateFirstFarm => 'Create First Ranch';

  @override
  String get dashboardMetricLivestockTotal => 'Livestock';

  @override
  String get dashboardMetricOnlineDevices => 'Online Devices';

  @override
  String get dashboardMetricActiveAlerts => 'Active Alerts';

  @override
  String get dashboardMetricFenceCount => 'Fences';

  @override
  String get dashboardMetricHealthy => 'Healthy';

  @override
  String get dashboardMetricWatch => 'Watch';

  @override
  String get dashboardMetricCritical => 'Abnormal';

  @override
  String get twinRealtimeOverview => 'Real-time Ranch Overview';

  @override
  String get twinHealthScenarios => 'Health Scenarios';

  @override
  String get twinPendingTasks => 'Pending Tasks';

  @override
  String get mineAccountNormal => 'Account Normal';

  @override
  String get mineAccountDisabled => 'Account Disabled';

  @override
  String get mineEditProfile => 'Edit profile';

  @override
  String mineProfileName(String name) {
    return 'Name: $name';
  }

  @override
  String mineProfilePhone(String phone) {
    return 'Phone: $phone';
  }

  @override
  String mineProfileRole(String role) {
    return 'Role: $role';
  }

  @override
  String mineProfileAccount(String account) {
    return 'Account: $account';
  }

  @override
  String mineProfileEmail(String email) {
    return 'Email: $email';
  }

  @override
  String get mineEditFieldName => 'Name';

  @override
  String get mineEditFieldAccount => 'Account';

  @override
  String get mineEditHintAccount =>
      'Used to sign in. Changes need your password';

  @override
  String get mineEditFieldPhone => 'Phone';

  @override
  String get mineEditHintPhone => 'Changes need your password';

  @override
  String get mineEditFieldEmail => 'Email';

  @override
  String get mineEditHintEmail => 'Changes need your password';

  @override
  String get mineEditFieldCurrentPassword => 'Current password';

  @override
  String get mineEditHintCurrentPassword =>
      'Required to change sign-in details';

  @override
  String get mineProfileUpdated => 'Profile updated';

  @override
  String get minePersonalDevices => 'Personal Devices & Tools';

  @override
  String get mineDeviceManagementDesc => 'View and manage bound IoT devices';

  @override
  String get mineOfflineMapDesc => 'Download and manage offline tile data';

  @override
  String get mineHelpSupportDesc =>
      'Device binding guide, help docs, and customer support';

  @override
  String get mineHelpSupportComingSoon => 'Help & Support page coming soon...';

  @override
  String get helpSupportGuideTitle => 'How-to Guides';

  @override
  String get helpSupportGuideBindTitle => 'Bind a device';

  @override
  String get helpSupportGuideBindSteps =>
      'Open Mine → Device Management and tap + to add a device\nScan the device QR code to read its EUI, or enter it manually\nPick the livestock on its detail page to finish binding\nLocation and sensor data start reporting once the device is online';

  @override
  String get helpSupportGuideOfflineTitle => 'Download offline maps';

  @override
  String get helpSupportGuideOfflineSteps =>
      'Open Mine → Offline Map Management\nTap Download on an available area\nWait for the progress to finish; the area moves to Downloaded\nThe map falls back to local tiles when the network is weak or unavailable';

  @override
  String get helpSupportGuideAlertTitle => 'View alerts';

  @override
  String get helpSupportGuideAlertSteps =>
      'Tap Alerts on the ranch page to open the Alert Center\nFilter by type with the chips (low battery, device removal, ...)\nTap an alert card for details\nMark it as read once handled';

  @override
  String get helpSupportGuideHealthTitle => 'Check livestock health';

  @override
  String get helpSupportGuideHealthSteps =>
      'Marker colors on the ranch map reflect health status\nTap a marker for the livestock overview\nOpen the detail page for temperature, rumen and activity curves\nAbnormal metrics raise health alerts automatically';

  @override
  String get helpSupportFaqTitle => 'FAQ';

  @override
  String get helpSupportFaqBindQ => 'How do I bind a device?';

  @override
  String get helpSupportFaqBindA =>
      'Add a device in Device Management and scan its EUI code, or bind a registered device from the livestock detail page. Device data is linked to the animal automatically after binding.';

  @override
  String get helpSupportFaqOfflineQ => 'How does the offline map work?';

  @override
  String get helpSupportFaqOfflineA =>
      'Download your ranch area in Offline Map Management; the map automatically falls back to downloaded local tiles when the network is weak or unavailable.';

  @override
  String get helpSupportFaqAlertQ => 'Where can I see alerts?';

  @override
  String get helpSupportFaqAlertA =>
      'Tap Alerts on the ranch page to open the Alert Center, covering fence breaches, device and health alerts. The list refreshes every 30 seconds.';

  @override
  String get helpSupportFaqDataQ => 'How often is data updated?';

  @override
  String get helpSupportFaqDataA =>
      'Location and sensor data arrive on each device\'s reporting cycle, and pages refresh automatically on a schedule.';

  @override
  String get helpSupportFaqHealthQ => 'How is livestock health shown?';

  @override
  String get helpSupportFaqHealthA =>
      'Health is evaluated from body temperature, rumen motion and activity metrics; anomalies raise health alerts and color the map marker.';

  @override
  String get helpSupportContactTitle => 'Contact Us';

  @override
  String get helpSupportContactDesc =>
      'Enterprise customers can reach their account manager or deployment team for support. Include your account phone number and ranch name when reporting issues.';

  @override
  String get mineBusinessManagement => 'Business Management';

  @override
  String get mineSubscriptionManagementDesc =>
      'View and upgrade subscription plans';

  @override
  String get mineRevenueBoardDesc =>
      'View revenue sharing statements by period';

  @override
  String get mineSubscriptionServiceDesc =>
      'Manage subscription plans and business services';

  @override
  String get mineAdvancedManagement => 'Advanced Management';

  @override
  String get mineWorkerManagementDesc =>
      'View and remove ranchers in current ranch';

  @override
  String get mineApiAuthManagementDesc =>
      'Manage API Keys and third-party access authorization';

  @override
  String get mineDevicesTitle => 'Devices';

  @override
  String get mineOfflineMapTitle => 'Offline Map Management';

  @override
  String get mineHelpSupportTitle => 'Help & Support';

  @override
  String get mineSubscriptionTitle => 'Subscription Management';

  @override
  String get mineRevenueBoardTitle => 'Revenue Board';

  @override
  String get mineSubscriptionServiceTitle => 'Subscription Service Management';

  @override
  String get mineWorkerTitle => 'Worker Management';

  @override
  String get mineApiAuthTitle => 'API Authorization';

  @override
  String get commonLogoutButton => 'Exit';

  @override
  String get statsAnalysis => 'Statistics';

  @override
  String get statsTemperatureTrend => 'Temperature Trend (7d)';

  @override
  String get statsHealthRateTrend => 'Health Rate Trend (7d)';

  @override
  String get statsAlertTrend => 'Alert Trend (7d)';

  @override
  String get statsLivestock => 'Livestock';

  @override
  String get statsHealthRate => 'Health Rate';

  @override
  String get statsAlerts => 'Alerts';

  @override
  String get statsCritical => 'Critical';

  @override
  String get statsAvgTemp => 'Avg Temp';

  @override
  String get statsMotility => 'Motility';

  @override
  String get statsHealthDistribution => 'Health Distribution';

  @override
  String get fencePleaseSelectFarm => 'Please select a farm first';

  @override
  String get alertsNoAlerts => 'No Alerts';

  @override
  String get alertsNoAlertsDesc => 'No active P0 alerts.';

  @override
  String get alertsConfirm => 'Acknowledge';

  @override
  String get alertsHandle => 'Handle';

  @override
  String get alertsArchive => 'Archive';

  @override
  String get alertsBatchHandle => 'Batch Handle';

  @override
  String get alertsBatchDemo => 'Demo: Batch processing coming soon';

  @override
  String get livestockDetailTitle => 'Livestock Details';

  @override
  String get livestockBindDevices => 'Bound Devices';

  @override
  String get livestockHealthData => 'Health Data';

  @override
  String dataUpdatedAt(String time) {
    return 'Updated at $time';
  }

  @override
  String dataRefreshedAt(String time) {
    return 'Refreshed at $time';
  }

  @override
  String latestDataAt(String time) {
    return 'Latest data $time';
  }

  @override
  String get livestockLocation => 'Location';

  @override
  String get livestockViewTrajectory => 'View Full Trajectory';

  @override
  String get feverWarningTitle => 'Fever Warning';

  @override
  String get feverNoData => 'No abnormal temperature data';

  @override
  String get digestiveTitle => 'Digestive Management';

  @override
  String get digestiveNoData => 'No abnormal digestive data';

  @override
  String digestiveItemSubtitle(
    String breed,
    String frequency,
    String dropPercent,
  ) {
    return '$breed  Motility $frequency/min  ↓$dropPercent%';
  }

  @override
  String get estrusTitle => 'Estrus Detection';

  @override
  String get estrusNoData => 'No estrus data';

  @override
  String estrusItemSubtitle(String breed, String genderIcon, String stepInfo) {
    return '$breed $genderIcon $stepInfo';
  }

  @override
  String get epidemicTitle => 'Epidemic Prevention';

  @override
  String get epidemicHerdHealth => 'Herd Health Metrics';

  @override
  String get epidemicContactTracing => 'Contact Tracing';

  @override
  String epidemicRiskLevel(String level) {
    return 'Risk Level: $level';
  }

  @override
  String get epidemicAvgTemperature => 'Avg Temperature';

  @override
  String get epidemicAbnormalRate => 'Abnormal Rate';

  @override
  String get epidemicAbnormalCount => 'Abnormal Count';

  @override
  String get feverDetailTitle => 'Temperature Details';

  @override
  String get feverDetailChartTitle => '72-Hour Temperature Trend';

  @override
  String get digestiveDetailTitle => 'Digestive Details';

  @override
  String get digestiveDetailChartTitle => '24-Hour Motility Trend';

  @override
  String get digestiveCurrentFreq => 'Current Freq';

  @override
  String get digestiveBaselineFreq => 'Baseline Freq';

  @override
  String get digestiveStatus => 'Status';

  @override
  String get digestiveFreqUnit => 'times/min';

  @override
  String get digestiveLoadFailed => 'Failed to load motility data';

  @override
  String get digestiveNoRecords => 'No motility records';

  @override
  String get digestiveLegendActual => 'Actual motility';

  @override
  String get digestiveLegendBaseline => 'Baseline';

  @override
  String get digestiveCapabilityNote =>
      'The system can notify you of digestive abnormalities; cause must be investigated offline.';

  @override
  String get estrusDetailTitle => 'Estrus Details';

  @override
  String get estrusDetailChartTitle => '7-Day Score Trend';

  @override
  String get devicesManagement => 'Device Management';

  @override
  String get deviceSearchHint => 'Search device code or EUI';

  @override
  String deviceSearchResult(Object total) {
    return '$total results found';
  }

  @override
  String get deviceShowAll => 'Show all';

  @override
  String devicePaginationInfo(
    Object currentPage,
    Object totalPages,
    Object total,
  ) {
    return 'Page $currentPage / $totalPages, $total items';
  }

  @override
  String get devicesAddDemo => 'Demo: Add new device coming soon';

  @override
  String get devicesNoDevices => 'No Devices';

  @override
  String devicesUnbindDemo(String name) {
    return 'Demo: Unbind $name';
  }

  @override
  String deviceUnbindConfirm(String name) {
    return 'Are you sure you want to unbind device $name? The device will no longer be associated with any livestock.';
  }

  @override
  String deviceUnbindSuccess(String name) {
    return 'Unbound successfully: $name';
  }

  @override
  String deviceUnbindFailed(String error) {
    return 'Unbind failed: $error';
  }

  @override
  String devicesViewLocationDemo(String name) {
    return 'Demo: View $name location';
  }

  @override
  String devicesInstallSuccess(String name) {
    return 'Installation successful: $name';
  }

  @override
  String devicesInstallFailed(String error) {
    return 'Installation failed: $error';
  }

  @override
  String devicesInstallTo(String name) {
    return 'Install to — $name';
  }

  @override
  String get devicesNoMatchingLivestock => 'No matching livestock';

  @override
  String get devicesOverview => 'Device Overview';

  @override
  String get devicesStatTotal => 'Total';

  @override
  String get devicesSearchHint => 'Search device code or EUI';

  @override
  String get devicesNoMatching => 'No matching devices';

  @override
  String get adminAnalytics => 'Analytics';

  @override
  String get adminAnalyticsDesc => 'API call statistics and trend analysis';

  @override
  String get adminFeatureGates => 'Feature Gates';

  @override
  String get adminFeatureGatesDesc => 'Manage tier quotas';

  @override
  String get adminAuditLog => 'Audit Log';

  @override
  String get adminAuditLogDesc => 'View system operation records';

  @override
  String get adminTileManagement => 'Tile Management';

  @override
  String get adminTileManagementDesc => 'Manage offline tile regions and tasks';

  @override
  String get adminTitle => 'Admin Console';

  @override
  String get adminSubtitle =>
      'Management Console — Business Data & Subscription Overview';

  @override
  String get fenceFormManualEntry => 'Manual Coordinate Entry';

  @override
  String get fenceTrackMode => 'Walk Recording';

  @override
  String get fenceTrackModeDesc =>
      'Walk the boundary once and the fence draws itself';

  @override
  String get fenceTrackGuide =>
      'Walk along the boundary and be sure to pass every corner and edge line. Cutting through the inside is fine.';

  @override
  String get fenceTrackStart => 'Start Recording';

  @override
  String get fenceTrackPause => 'Pause';

  @override
  String get fenceTrackResume => 'Resume';

  @override
  String get fenceTrackFinish => 'Finish';

  @override
  String get fenceTrackDiscard => 'Discard Track';

  @override
  String fenceTrackPointCount(int count) {
    return '$count points recorded';
  }

  @override
  String fenceTrackAccuracy(int meters) {
    return 'Accuracy ±$meters m';
  }

  @override
  String get fenceTrackPermissionDenied =>
      'Location permission is required to record a track';

  @override
  String get fenceTrackServiceDisabled =>
      'Please enable location services first';

  @override
  String get fenceTrackOpenSettings => 'Open Settings';

  @override
  String get fenceTrackKeepScreenOn => 'Keep the screen on while recording';

  @override
  String get fenceTrackTooFewPoints =>
      'Not enough valid points to build a fence';

  @override
  String get fenceTrackDegenerate =>
      'Points are nearly collinear; cannot build a fence area';

  @override
  String get fenceTrackMultiArea =>
      'Multiple areas detected; the largest one was kept';

  @override
  String get fenceTrackConvexFallback =>
      'Sparse boundary points; a simplified outline was created. Please adjust the vertices.';

  @override
  String fenceTrackOutliersRemoved(int count) {
    return 'Removed $count drifting point(s)';
  }

  @override
  String fenceTrackVertices(int count) {
    return 'Fence vertices: $count';
  }

  @override
  String get fenceImportGpxTitle => 'Import GPX Track';

  @override
  String get fenceImportGpxButton => 'Import GPX';

  @override
  String get fenceImportStepUpload => 'Upload';

  @override
  String get fenceImportStepPreview => 'Preview';

  @override
  String get fenceImportStepResult => 'Result';

  @override
  String get fenceImportPickFile => 'Choose track file (GPX / XLSX)';

  @override
  String get fenceImportFormatHint =>
      'Supports RTK-controller track XLSX workbooks (column A name, column H coordinates) and GPX tracks (trkpt/rtept) from other tools, in WGS-84';

  @override
  String fenceImportGpxFailed(String error) {
    return 'GPX import failed: $error';
  }

  @override
  String get fenceImportRawPoints => 'Raw points';

  @override
  String get fenceImportCleanPoints => 'Cleaned points';

  @override
  String get fenceImportRemovedDuplicates => 'Duplicates merged';

  @override
  String get fenceImportLength => 'Track length';

  @override
  String get fenceImportGenerate => 'Build Fence Range';

  @override
  String get fenceImportApply => 'Use for Fence';

  @override
  String get fenceImportMethodConcave => 'Envelope (boundary-fitted)';

  @override
  String get fenceImportMethodConvex => 'Simplified outline (adjust vertices)';

  @override
  String fenceImportMeters(String length) {
    return '$length m';
  }

  @override
  String get fenceFormApply => 'Apply';

  @override
  String get fenceFormVersionConflict => 'Version Conflict';

  @override
  String get fenceFormVersionConflictDesc =>
      'This fence has been modified elsewhere. Force overwrite?';

  @override
  String get fenceFormForceUpdate => 'Force Update';

  @override
  String fenceFormForceUpdateFailed(String error) {
    return 'Force update failed: $error';
  }

  @override
  String fenceFormSaveFailed(String error) {
    return 'Save failed: $error';
  }

  @override
  String get fenceFormRectangle => 'Rectangle';

  @override
  String get fenceFormCircle => 'Circle';

  @override
  String get fenceFormPolygon => 'Polygon';

  @override
  String get fenceFormReset => 'Reset';

  @override
  String get fenceFormManualInput => 'Manual Entry';

  @override
  String get fenceFormEnableAlarm => 'Enable Alarm';

  @override
  String get fenceFormEnableStatus => 'Enable Status';

  @override
  String get fenceFormSaveFence => 'Save Fence';

  @override
  String get b2bRevenueTitle => 'Revenue';

  @override
  String get b2bRevenueNoData =>
      'No revenue data available. Statements are generated on the 1st of each month.';

  @override
  String get b2bContractTitle => 'Contract Info';

  @override
  String get b2bContractTerms => 'Contract Terms';

  @override
  String get b2bContractServiceStatus => 'Subscription Service Status';

  @override
  String get b2bContractRenew => 'Contact to Renew';

  @override
  String get b2bDashboardTitle => 'Operations Overview';

  @override
  String get b2bDashboardMonthlyRevenue => 'Monthly Revenue';

  @override
  String get b2bDashboardPendingAlerts => 'Pending Alerts';

  @override
  String get b2bDashboardNoPendingAlerts => 'No pending alerts';

  @override
  String get b2bRevenueDetailConfirmOk => 'Revenue confirmed successfully';

  @override
  String get b2bRevenueDetailConfirmFailed =>
      'Confirmation failed, please retry';

  @override
  String get b2bRevenueDetailTitle => 'Revenue Details';

  @override
  String get b2bRevenueDetailDeviceFee => 'Device Fee Total';

  @override
  String get b2bRevenueDetailConfirmStatus => 'Confirmation Status';

  @override
  String get b2bRevenueDetailConfirmButton => 'Confirm Revenue';

  @override
  String get b2bFarmCreationEnterName => 'Enter ranch name';

  @override
  String get b2bFarmCreationSelectPoint =>
      'Select a point on the map or enter coordinates';

  @override
  String b2bFarmCreationSuccess(String name) {
    return 'Ranch $name created successfully';
  }

  @override
  String get b2bFarmCreationFailed => 'Creation failed, please retry';

  @override
  String get b2bFarmCreationTitle => 'New Ranch';

  @override
  String get b2bFarmCreationButton => 'Create Ranch';

  @override
  String get b2bFarmCreationNotSpecified => '— Not specified —';

  @override
  String get b2bFarmCreationUserLoadFailed => 'Failed to load user list';

  @override
  String get b2bFarmCreationSelectTile => 'Please select a tile region first';

  @override
  String get wizardExitConfirm =>
      'Ranch created. You will return to the main page. You can set up fences later.';

  @override
  String get wizardContinueSetup => 'Continue Setup';

  @override
  String get wizardNextStep => 'Next';

  @override
  String get wizardEnterRanch => 'Enter Ranch';

  @override
  String get wizardCreateFailedNoId =>
      'Failed to create ranch: no ranch ID returned';

  @override
  String get wizardCreateFailed => 'Failed to create ranch, please retry';

  @override
  String get wizardFenceMinVertices => 'Fence requires at least 3 vertices';

  @override
  String get wizardSetupLater => 'Set Up Later';

  @override
  String get subscriptionUpgradeTier => 'Upgrade Plan';

  @override
  String get subscriptionRenew => 'Renew';

  @override
  String get subscriptionConfirmCancel => 'Confirm Cancel';

  @override
  String get subscriptionCancelWarning =>
      'After cancellation, paid features will be unavailable at the end of the current period. Are you sure?';

  @override
  String get subscriptionKeepSubscription => 'Keep Subscription';

  @override
  String get subscriptionCancelled => 'Subscription Cancelled';

  @override
  String get subscriptionCurrentTier => 'Current Plan';

  @override
  String get subscriptionSelectTier => 'Select This Plan';

  @override
  String get subscriptionRenewNow => 'Renew Now';

  @override
  String subscriptionUpgradeTo(String tier) {
    return 'Upgrade to $tier';
  }

  @override
  String get subFeatureGpsLocation => 'GPS Tracking';

  @override
  String subFeatureFenceCount(String count) {
    return 'Geofence ($count)';
  }

  @override
  String get subFeatureFenceUnlimited => 'Geofence (Unlimited)';

  @override
  String subFeatureAlertHistoryDays(String count) {
    return 'Alert History ($count days)';
  }

  @override
  String get subFeatureAlertHistory1Year => 'Alert History (1 year)';

  @override
  String subFeatureDataRetentionDays(String count) {
    return 'Data Retention ($count days)';
  }

  @override
  String get subFeatureDataRetention365 => 'Data Retention (365 days)';

  @override
  String get subFeatureDataRetention3Year => 'Data Retention (3 years)';

  @override
  String get subFeatureDashboardBasic => 'Basic Dashboard';

  @override
  String get subFeatureDashboardAdvanced => 'Advanced Dashboard';

  @override
  String get subFeatureTrajectory => 'Historical Trajectory';

  @override
  String get subFeatureDeviceManagement => 'Device Management';

  @override
  String get subFeatureHealthScore => 'Health Score';

  @override
  String get subFeatureEstrusDetect => 'Estrus Detection';

  @override
  String get subFeatureEpidemicAlert => 'Epidemic Alert';

  @override
  String get subFeatureDedicatedSupport => 'Dedicated Support';

  @override
  String get subFeatureGaitAnalysis => 'Gait Analysis';

  @override
  String get subFeatureBehaviorStats => 'Behavior Statistics';

  @override
  String get subFeatureApiAccess => 'API Access';

  @override
  String get subCurrentTier => 'Current Plan';

  @override
  String get subCustomPricing => 'Custom Pricing';

  @override
  String subPerHeadMonth(String price) {
    return '$price /head/mo';
  }

  @override
  String get subFreeTier => 'Free';

  @override
  String subHeadCapBounded(String count) {
    return 'Up to $count head';
  }

  @override
  String subHerdBandEntry(String range, String price) {
    return '$range head $price';
  }

  @override
  String get subUnitPriceLabel => 'Unit price';

  @override
  String subMonthlyFeeRow(String count, String price) {
    return 'Monthly fee ($count head × $price/head/mo)';
  }

  @override
  String get subLivestockUnlimited => 'Unlimited livestock';

  @override
  String subFeatureCountSuffix(String count) {
    return '+$count more features';
  }

  @override
  String get subSelectedPlan => 'Selected Plan';

  @override
  String get subLivestockCountLabel => 'Livestock Count';

  @override
  String get subFeeBreakdown => 'Fee Breakdown';

  @override
  String subTrialEndsAt(String date, Object days) {
    return 'Trial ends $date ($days days left)';
  }

  @override
  String subValidUntil(String date) {
    return 'Valid until $date';
  }

  @override
  String subExpiresOn(String date) {
    return 'Subscription expires on $date';
  }

  @override
  String get subSubscriptionCancelled => 'Subscription cancelled';

  @override
  String get subRenewalUrgent => 'Your subscription is expiring soon';

  @override
  String subTrialRenewHint(String days) {
    return 'Trial expires in $days days. Renew now to keep all data';
  }

  @override
  String subRenewHint(String days) {
    return 'Subscription expires in $days days';
  }

  @override
  String get subSelectPlanHint => 'Choose a plan that fits your ranch';

  @override
  String get subLockedNeedDevice =>
      'This feature requires the corresponding device';

  @override
  String subLockedUpgradeTier(String tier) {
    return 'This feature requires upgrading to $tier';
  }

  @override
  String get subServiceManagement => 'Subscription Service Management';

  @override
  String get subServiceManagementDesc =>
      'Manage subscription services for all tenants';

  @override
  String get subUnknownService => 'Unknown Service';

  @override
  String subServicePeriod(String start, String end) {
    return 'Period: $start ~ $end';
  }

  @override
  String get subTotal => 'Total';

  @override
  String subConfirmPay(String amount) {
    return 'Confirm Payment ¥$amount';
  }

  @override
  String subSubscribeSuccess(String tier) {
    return 'Successfully subscribed to $tier';
  }

  @override
  String get subSubscribeFailed =>
      'Subscription failed, please try again later';

  @override
  String get subCancelSubscription => 'Cancel Subscription';

  @override
  String get b2bContractNumber => 'Contract No.';

  @override
  String get b2bContractSigner => 'Signer';

  @override
  String get b2bContractBillingMode => 'Billing Mode';

  @override
  String get b2bContractTierLevel => 'Tier Level';

  @override
  String get b2bContractRevenueShare => 'Revenue Share';

  @override
  String get b2bContractEffectiveDate => 'Effective Date';

  @override
  String get b2bContractExpiryDate => 'Expiry Date';

  @override
  String get b2bContractDeployMode => 'Deployment';

  @override
  String get b2bContractDeviceQuota => 'Device Quota';

  @override
  String get b2bContractHeartbeat => 'Heartbeat';

  @override
  String get b2bContractExpiryTime => 'Expiry Time';

  @override
  String get b2bContractContactPlatform => 'Contact Platform';

  @override
  String get b2bContractContactPlatformDesc => 'Consult renewal or changes';

  @override
  String get b2bContractDownload => 'Download Contract';

  @override
  String get b2bContractDownloadDesc => 'Export PDF (placeholder)';

  @override
  String get b2bContractComingSoon => 'Coming Soon';

  @override
  String get b2bContractChatComingSoon => 'Live chat coming soon';

  @override
  String get b2bContractPdfComingSoon => 'Contract PDF download coming soon';

  @override
  String get b2bContractGotIt => 'Got it';

  @override
  String get b2bContractClose => 'Close';

  @override
  String get b2bContractStatusActive => 'Active';

  @override
  String get b2bContractStatusSuspended => 'Suspended';

  @override
  String get b2bContractStatusExpired => 'Expired';

  @override
  String get b2bContractModeRevenueShare => 'Revenue Share';

  @override
  String get b2bContractModeLicensed => 'Licensed';

  @override
  String get b2bContractDeployCloud => 'Cloud';

  @override
  String get b2bContractDeployOnPremise => 'On-Premise';

  @override
  String get b2bContractHealthRunning => 'Running';

  @override
  String get b2bContractHealthDegraded => 'Degraded';

  @override
  String get b2bContractHealthDown => 'Down';

  @override
  String get b2bContractUnknown => 'Unknown';

  @override
  String get b2bContractExpiryLabel => 'Contract Expiry';

  @override
  String b2bContractDaysLeft(String date, Object days) {
    return '$date  ·  $days days left';
  }

  @override
  String b2bContractExpiredOn(String date) {
    return '$date  ·  Expired';
  }

  @override
  String get subscriptionFeature => 'Feature';

  @override
  String get subscriptionStatusTrial => 'Trial';

  @override
  String get subscriptionStatusActive => 'Active';

  @override
  String get subscriptionStatusCancelled => 'Cancelled';

  @override
  String get subscriptionStatusExpired => 'Expired';

  @override
  String get subscriptionStatusFree => 'Free';

  @override
  String get subscriptionStatusSuspended => 'Suspended';

  @override
  String get subscriptionStatusRenewalFailed => 'Renewal failed';

  @override
  String get adminSubscriptionsNoData => 'No subscription services';

  @override
  String get adminSubscriptionsRevoke => 'Revoke';

  @override
  String get adminSubscriptionsRenew => 'Renew';

  @override
  String get adminApiAuthCreateKey => 'Create Key';

  @override
  String get apiAuthRefresh => 'Refresh';

  @override
  String get adminApiAuthTenant => 'Tenant';

  @override
  String get adminApiAuthTenantRequired =>
      'Choose the tenant this key belongs to';

  @override
  String get adminApiAuthNoKeys => 'No API Keys';

  @override
  String get adminApiAuthDescription =>
      'Manage API Key creation, activation, and revocation';

  @override
  String get adminApiAuthName => 'Name';

  @override
  String get adminApiAuthDescriptionOptional => 'Description (optional)';

  @override
  String get adminApiAuthScopes => 'Scopes:';

  @override
  String get adminApiAuthCreate => 'Create';

  @override
  String get adminApiAuthKeyCreated => 'Key Created';

  @override
  String get adminApiAuthKeyWarning =>
      'Save this key immediately. It will not be shown again once this dialog is closed.';

  @override
  String get adminApiAuthSaved => 'Saved';

  @override
  String get adminRevenueNoData => 'No revenue periods';

  @override
  String get adminContractActive => 'Active';

  @override
  String get adminContractDraft => 'Pending';

  @override
  String get adminContractTerminated => 'Terminated';

  @override
  String get adminContractTerminate => 'Terminate Contract';

  @override
  String get adminContractNoData => 'No contracts';

  @override
  String get adminSubscriptionsTierLabel => 'Plan';

  @override
  String get adminSubscriptionsQuotaLabel => 'Device Quota';

  @override
  String get adminApiAuthPrefixLabel => 'Prefix';

  @override
  String get fenceUnsavedTitle => 'Unsaved Changes';

  @override
  String get fenceUnsavedMessage =>
      'You have unsaved boundary changes. Please choose an option.';

  @override
  String get fenceUnsavedContinue => 'Continue Editing';

  @override
  String get fenceUnsavedDiscard => 'Discard Changes';

  @override
  String get fenceUnsavedSaveExit => 'Save and Exit';

  @override
  String get tenantAdjustLicenseTitle => 'Adjust License Quota';

  @override
  String tenantAdjustLicenseUsed(String used) {
    return 'Currently used: $used';
  }

  @override
  String get tenantAdjustLicenseNew => 'New License Quota';

  @override
  String get tenantAdjustLicenseConfirm => 'Confirm Adjustment';

  @override
  String get tenantDeleteTitle => 'Delete Tenant';

  @override
  String tenantDeleteMessage(String name) {
    return 'About to delete tenant $name. This action cannot be undone.';
  }

  @override
  String get tenantDeleteReason => 'Deletion Reason';

  @override
  String get ranchHealthLatestAlerts => 'Latest Alerts';

  @override
  String ranchHealthAllRead(String count) {
    return 'Mark All Read ($count)';
  }

  @override
  String ranchHealthDismissed(String count) {
    return 'Dismissed ($count)';
  }

  @override
  String get ranchHealthIgnoreAlert => 'Ignore This Alert';

  @override
  String get ranchHealthFenceInfo => 'Fence Info';

  @override
  String get ranchHealthDetail => 'Health Details';

  @override
  String ranchHealthDetailLink(String type) {
    return '$type Details';
  }

  @override
  String get ranchLivestockDetailBtn => 'Details';

  @override
  String get ranchLivestockRelatedAlerts => 'Related Alerts';

  @override
  String get tenantLicenseInvalidInteger =>
      'Please enter a non-negative integer';

  @override
  String tenantLicenseBelowUsed(String used) {
    return 'New quota cannot be less than currently used ($used)';
  }

  @override
  String get tenantDeleteReasonRequired => 'Please enter a deletion reason';

  @override
  String get deviceInstallTo => 'Install to Livestock';

  @override
  String get deviceActivate => 'Activate';

  @override
  String deviceActivateSuccess(String name) {
    return 'Activated successfully: $name';
  }

  @override
  String deviceActivateFailed(String error) {
    return 'Activation failed: $error';
  }

  @override
  String get deviceUnbind => 'Unbind';

  @override
  String get deviceDeleteConfirmTitle => 'Delete Device';

  @override
  String get deviceDeleteConfirmContent =>
      'Delete this device? It will be removed from the list and its history is preserved. Re-adding a device with the same EUI will restore the original record.';

  @override
  String get deviceDeleteSuccess => 'Device deleted';

  @override
  String deviceDeleteFailed(String error) {
    return 'Failed to delete device: $error';
  }

  @override
  String get deviceViewLocation => 'View Location';

  @override
  String get deviceViewHealth => 'View Device Data';

  @override
  String get deviceViewTrajectory => 'View Trajectory';

  @override
  String get offlineTileNoRegions => 'No offline maps available';

  @override
  String get offlineTileGenerate => 'Generate offline map';

  @override
  String get offlineTileGeneratingHint =>
      'Generation requested. It takes a few minutes; please re-enter this page later.';

  @override
  String get offlineTileRecheck => 'Re-check';

  @override
  String offlineTileRegionsAvailable(String count) {
    return 'Available Regions ($count)';
  }

  @override
  String get workerNewWorker => 'New Worker';

  @override
  String get workerName => 'Name';

  @override
  String get workerInitPassword => 'Initial Password';

  @override
  String get workerCreateSuccess => 'Worker created successfully';

  @override
  String workerCreateFailed(String error) {
    return 'Creation failed: $error';
  }

  @override
  String fenceConflictTitle(String name) {
    return 'Fence Conflict: $name';
  }

  @override
  String get fenceConflictDiscardMine => 'Discard My Changes';

  @override
  String get fenceConflictOverwrite => 'Overwrite Server Version';

  @override
  String fenceConflictServerVersion(String version) {
    return 'Server Version (v$version)';
  }

  @override
  String get fenceConflictLocalVersion => 'Your Changes (Offline Edit)';

  @override
  String get offlineTileTitle => 'Offline Map Management';

  @override
  String get offlineTileDownload => 'Download';

  @override
  String offlineTileDownloading(String region) {
    return 'Downloading $region...';
  }

  @override
  String offlineTileDownloadFailed(String error) {
    return 'Download failed: $error';
  }

  @override
  String get offlineTileDownloadSuccess => 'Download complete';

  @override
  String offlineTileDownloadedNamed(String region) {
    return 'Downloaded $region';
  }

  @override
  String get offlineTileWebHint =>
      'The web map is always online. Use the mobile app to download offline maps.';

  @override
  String get offlineTileDelete => 'Delete';

  @override
  String get offlineTileDeleteConfirm =>
      'Delete this offline map? You will need to re-download it to use offline.';

  @override
  String offlineTileStorageUsed(String used) {
    return 'Storage: $used';
  }

  @override
  String offlineTileDownloadedRegions(String count) {
    return 'Downloaded ($count)';
  }

  @override
  String get offlineTileCancel => 'Cancel';

  @override
  String get offlineTileRedownload => 'Update';

  @override
  String get offlineTileNoDownloaded => 'No offline maps downloaded yet';

  @override
  String get workerAddWorker => 'Add Worker';

  @override
  String get workerNoFarm => 'No ranch to manage';

  @override
  String get workerNoFarmDesc => 'No ranch selected for current account.';

  @override
  String get workerNoWorkers => 'No Workers';

  @override
  String get workerNoWorkersDesc => 'Tap the add button to add a worker';

  @override
  String get workerLoadFailed => 'Failed to load workers';

  @override
  String get workerNameRequired => 'Name is required';

  @override
  String get workerPhoneRequired => 'Phone number is required';

  @override
  String get workerPasswordMinLength =>
      'Password must be at least 3 characters';

  @override
  String get auditLogTitle => 'Audit Log';

  @override
  String get auditLogOperationType => 'Operation Type';

  @override
  String get auditLogQuery => 'Query';

  @override
  String get auditLogClearRange => 'Clear date range';

  @override
  String get auditLogNoData => 'No audit logs';

  @override
  String auditLogTotalCount(String count) {
    return '$count total';
  }

  @override
  String get auditLogDetailEventId => 'Event ID';

  @override
  String get auditLogDetailEventType => 'Event Type';

  @override
  String get auditLogDetailDetails => 'Details';

  @override
  String get tileAdminTitle => 'Tile Management';

  @override
  String get tileAdminNoRegions => 'No tile regions';

  @override
  String get tileAdminNoTasks => 'No tile tasks';

  @override
  String get tileAdminNoFarmTiles => 'No farm tiles assigned';

  @override
  String tileAdminStatusInfo(String status, String tiles, String size) {
    return 'Status: $status | Tiles: $tiles | ${size}MB';
  }

  @override
  String tileAdminRegionInfo(String region, String status) {
    return 'Region: $region | Status: $status';
  }

  @override
  String get featureGateTitle => 'Feature Gate Management';

  @override
  String get featureGateNoData => 'No feature gates for this tier';

  @override
  String get featureGateLimit => 'Limit';

  @override
  String get featureGateRetentionDays => 'Retention Days';

  @override
  String featureGateUpdated(String key) {
    return '$key updated';
  }

  @override
  String get featureGateTierBasic => 'Basic';

  @override
  String get featureGateTierStandard => 'Standard';

  @override
  String get featureGateTierPremium => 'Premium';

  @override
  String get featureGateTierEnterprise => 'Enterprise';

  @override
  String get featureGateCatPlatform => 'Platform Features';

  @override
  String get featureGateCatHealth => 'Health Modules';

  @override
  String get featureGateUnitHead => 'head(s)';

  @override
  String get featureGateUnitCount => 'fence(s)';

  @override
  String get featureGateUnitPerson => 'worker(s)';

  @override
  String get featureGateUnitDay => 'day(s)';

  @override
  String get platformLockedTilePolicy => 'Locked tile policy';

  @override
  String get platformLockedTilePolicyShow => 'Show locked tiles';

  @override
  String get platformLockedTilePolicyHide => 'Hide locked tiles';

  @override
  String get platformLockedTilePolicySaved => 'Locked tile policy updated';

  @override
  String get platformLockedTilePolicySaveFailed => 'Save failed';

  @override
  String get gateTypeNone => 'Unlimited';

  @override
  String get gateTypeLimit => 'Quota';

  @override
  String get gateTypeLock => 'Locked';

  @override
  String get gateTypeLockOpen => 'Unlocked';

  @override
  String get gateTypeFilter => 'Range';

  @override
  String get featLivestockManagement => 'Livestock Management';

  @override
  String get featFenceManagement => 'Fence Management';

  @override
  String get featAlertManagement => 'Alert Management';

  @override
  String get featWorkerManagement => 'Worker Management';

  @override
  String get featAdvancedAnalytics => 'Advanced Analytics';

  @override
  String get featApiAccess => 'API Access';

  @override
  String get featHealthMonitoring => 'Health Monitoring';

  @override
  String get featTemperatureMonitor => 'Temperature Monitor';

  @override
  String get featPeristalticMonitor => 'Peristaltic Monitor';

  @override
  String get featHealthScore => 'Health Score';

  @override
  String get featEstrusDetect => 'Estrus Detection';

  @override
  String get featEpidemicAlert => 'Epidemic Alert';

  @override
  String get featCalvingWarning => 'Calving Warning';

  @override
  String get analyticsTitle => 'Analytics';

  @override
  String get analyticsSelectRange => 'Select Range';

  @override
  String get checkoutTitle => 'Confirm Payment';

  @override
  String get checkoutLivestockCount => 'Enter livestock count';

  @override
  String get checkoutHeadUnit => 'head';

  @override
  String get planTitle => 'Select Plan';

  @override
  String get farmCreationLatLabel => 'Latitude (WGS-84)';

  @override
  String get farmCreationLatHint => 'Auto-filled after region selection';

  @override
  String get farmCreationLngLabel => 'Longitude (WGS-84)';

  @override
  String get farmCreationLngHint => 'Auto-filled after region selection';

  @override
  String get farmCreationNameLabel => 'Ranch Name *';

  @override
  String get farmCreationNameHint => 'Enter ranch name';

  @override
  String get farmCreationOwnerLabel => 'Owner';

  @override
  String get farmCreationOwnerHint => 'Select owner (optional)';

  @override
  String get farmCreationAreaLabel => 'Area (hectares)';

  @override
  String get farmCreationAreaHint => 'Optional';

  @override
  String get farmCreationTileLabel => 'Tile Region';

  @override
  String get farmCreationTileHint => 'Select offline tile region';

  @override
  String get alertSummaryTitle => 'Alert Summary';

  @override
  String alertSummaryCount(String count) {
    return '$count total';
  }

  @override
  String get commonNoData => 'No Data';

  @override
  String get tileAdminRegionsTab => 'Regions';

  @override
  String get tileAdminTasksTab => 'Tasks';

  @override
  String get tileAdminFarmTab => 'Farm Assignments';

  @override
  String get tileAdminCreateTask => 'New Tile Task';

  @override
  String get tileAdminReload => 'Reload';

  @override
  String get tileAdminRegionNameLabel => 'Region Name';

  @override
  String get tileAdminBoundsHint => 'Bounds: minLon, minLat, maxLon, maxLat';

  @override
  String get tileAdminMinZoomLabel => 'Min Zoom';

  @override
  String get tileAdminMaxZoomLabel => 'Max Zoom';

  @override
  String get tileAdminCreateSuccess =>
      'Task created. Background worker will generate tiles.';

  @override
  String get tileAdminCreateFailed => 'Failed to create task';

  @override
  String get tileAdminTaskPending => 'Queued for worker';

  @override
  String get tileAdminTilesUnit => 'tiles';

  @override
  String get tileAdminErrorPrefix => 'Error: ';

  @override
  String tileAdminRunningFor(String duration) {
    return 'Running $duration';
  }

  @override
  String tileAdminDuration(String duration) {
    return 'Duration $duration';
  }

  @override
  String get b2bFarmListTitle => 'Managed Farms';

  @override
  String get b2bFarmListOptional => 'Optional';

  @override
  String get b2bFarmEditName => 'Edit Farm Name';

  @override
  String get b2bFarmNotAssigned => 'Not Assigned';

  @override
  String b2bFarmCurrentOwner(String name) {
    return 'Current Owner: $name';
  }

  @override
  String get b2bFarmNewOwner => 'New Owner';

  @override
  String get b2bFarmConfirmChange => 'Confirm Change';

  @override
  String b2bFarmChangeSuccess(String farm, String owner) {
    return '$farm owner changed to $owner';
  }

  @override
  String b2bFarmRenameDemo(String name) {
    return '$name rename feature coming soon';
  }

  @override
  String get b2bFarmStatDevice => 'Devices';

  @override
  String get b2bFarmStatRanch => 'Ranches';

  @override
  String get b2bWorkerEditFarmInfo => 'Edit Farm Info';

  @override
  String get b2bWorkerFarmUpdated => 'Farm info updated';

  @override
  String get b2bWorkerAssign => 'Assign';

  @override
  String get b2bWorkerAssignTitle => 'Assign Workers';

  @override
  String get b2bWorkerAssignNone =>
      'No workers available. Create one with Add Worker first.';

  @override
  String b2bWorkerAssignConfirm(String count) {
    return 'Confirm Assign ($count)';
  }

  @override
  String get b2bWorkerRemoveTitle => 'Remove Worker';

  @override
  String b2bWorkerRemoveConfirm(String name, String farm) {
    return 'Remove $name from $farm?';
  }

  @override
  String get b2bWorkerConfirm => 'Confirm';

  @override
  String b2bWorkerCreated(String name) {
    return 'Worker $name created and assigned';
  }

  @override
  String get b2bWorkerUpdated => 'Worker info updated';

  @override
  String get b2bWorkerResetPwd => 'Reset Password';

  @override
  String b2bWorkerResetPwdTitle(String name) {
    return 'Reset $name Password';
  }

  @override
  String get b2bWorkerNewPassword => 'New Password';

  @override
  String get b2bWorkerConfirmReset => 'Confirm Reset';

  @override
  String get b2bWorkerPwdReset => 'Password Reset';

  @override
  String get subComparisonTitle => 'Feature Comparison';

  @override
  String get cmpFeatureFence => 'Geofence';

  @override
  String get cmpFeatureTempMonitor => 'Rumen Temperature Monitor';

  @override
  String get cmpFeaturePeristalticMonitor => 'Rumen Peristalsis Monitor';

  @override
  String get cmpFeatureStats => 'Statistics';

  @override
  String get cmpFeatureDashboard => 'Dashboard Overview';

  @override
  String get cmpFeatureDataRetention => 'Data Retention';

  @override
  String get cmpFeatureAlertHistory => 'Alert History';

  @override
  String get cmpFeatureLivestockDetail => 'Livestock Details';

  @override
  String get cmpFeatureProfile => 'Profile';

  @override
  String get cmpFeatureTenantAdmin => 'Tenant Management';

  @override
  String cmpCellYears(String count) {
    return '$count years';
  }

  @override
  String cmpCellDays(String count) {
    return '$count days';
  }

  @override
  String get cmpCellLifetime => 'Lifetime';

  @override
  String cmpCellItems(String count) {
    return '$count items';
  }

  @override
  String get fenceEditExit => 'Exit Edit';

  @override
  String get fenceEditToolMoveVertex => 'Drag Vertex';

  @override
  String get fenceEditToolInsertVertex => 'Insert Vertex';

  @override
  String get fenceEditToolDeleteVertex => 'Delete Vertex';

  @override
  String get fenceEditToolTranslate => 'Pan';

  @override
  String fenceEditTitle(String name) {
    return 'Edit Fence: $name';
  }

  @override
  String get fenceEditUndo => 'Undo';

  @override
  String get fenceEditRedo => 'Redo';

  @override
  String get fenceFormEditTitle => 'Edit Fence';

  @override
  String get fenceFormNewTitle => 'New Fence';

  @override
  String get fenceFormName => 'Fence Name';

  @override
  String get fenceFormNameRequired => 'Please enter a fence name';

  @override
  String get fenceFormType => 'Fence Type';

  @override
  String fenceFormArea(String area) {
    return 'Area: $area ha';
  }

  @override
  String fenceFormFinishDraw(String count) {
    return 'Finish Drawing ($count vertices)';
  }

  @override
  String get fenceFormDrawEnd => 'Finish';

  @override
  String get fenceFormDrawStart => 'Start Drawing';

  @override
  String get fenceFormBannerDragHint => 'Release to finish drawing';

  @override
  String get fenceFormBannerStartHint => 'Drag on the map to draw the area';

  @override
  String get fenceFormBannerPolyContinue =>
      'Tap to add more vertices, or use Finish Drawing below';

  @override
  String get fenceFormBannerPolyStart =>
      'Tap the map to add vertices (at least 3)';

  @override
  String get fenceFormLocate => 'Locate my position';

  @override
  String get fenceFormLocateFailed =>
      'Location failed. Check that device location is available';

  @override
  String get fenceFormLocatePermissionDenied =>
      'Location permission denied. Enable it in system settings';

  @override
  String get fenceFormFooterHint =>
      'Tap Start Drawing in the top-right to set the area, or use Manual Entry';

  @override
  String get fenceFormFooterDrag =>
      'Draw mode: map locked; drag to draw and release to finish';

  @override
  String get fenceFormFooterPoly =>
      'Draw mode: tap to add vertices; move cursor to preview lines';

  @override
  String get fenceFormManualRectHint => 'Enter 2 diagonal vertices (lat,lng)';

  @override
  String get fenceFormManualCircleHint =>
      'Enter center and boundary point (lat,lng), 2 lines';

  @override
  String get fenceFormManualPolyHint =>
      'Enter vertices (at least 3), one per line';

  @override
  String fenceFormManualMinPoints(String count) {
    return 'At least $count valid coordinate points required';
  }

  @override
  String get fenceSelectFence => 'Select Fence';

  @override
  String fenceHeadCount(String count) {
    return '$count heads';
  }

  @override
  String get fenceTemplateTitle => 'Fence Templates';

  @override
  String get fenceTemplateDesc =>
      'Quickly generate common fence shapes, then fine-tune manually';

  @override
  String get fenceTemplateRectangle => 'Rectangle Area';

  @override
  String get fenceTemplateCircle => 'Circle Area';

  @override
  String get fenceLoadFailed => 'Failed to load fences';

  @override
  String get fenceBoundaryMinPoints => 'Boundary requires at least 3 points';

  @override
  String get fenceBoundaryNoDuplicates =>
      'Boundary cannot have consecutive duplicate points';

  @override
  String get fenceBoundaryAreaPositive =>
      'Boundary area must be greater than 0';

  @override
  String get fenceBoundaryNoSelfIntersect => 'Boundary cannot self-intersect';

  @override
  String get fenceUnnamed => 'Unnamed';

  @override
  String get alertCenterTitle => 'Alert Center';

  @override
  String get alertCenterDesc =>
      'Focus on P0 alerts: fence breach, low battery, signal loss.';

  @override
  String get alertChipFenceBreach => 'Fence Breach';

  @override
  String get alertChipBatteryLow => 'Low Battery';

  @override
  String get alertChipSignalLost => 'Signal Lost';

  @override
  String get alertStageActive => 'Active';

  @override
  String get alertStageDismissed => 'Dismissed';

  @override
  String get alertStageAutoResolved => 'Auto Resolved';

  @override
  String get alertP0FenceBreachDetail =>
      'Tag-001 · North Zone · 24m from boundary';

  @override
  String get alertP0BatteryLowDetail =>
      'Device-045 · Battery 12% · Replace today';

  @override
  String get alertP0SignalLostDetail =>
      'Tag-023 · Offline 18 min · Last seen East Slope';

  @override
  String get b2bTabKpi => 'KPI Dashboard';

  @override
  String get b2bTabAlertActivity => 'Alert Activity';

  @override
  String get b2bStatSubFarms => 'Sub Farms';

  @override
  String get b2bStatLivestockTotal => 'Livestock Total';

  @override
  String get b2bStatWorkers => 'Workers';

  @override
  String get b2bStatDeviceOnlineRate => 'Device Online Rate';

  @override
  String get b2bStatDeviceTotal => 'Devices';

  @override
  String get b2bNavLinkDevices => 'Devices';

  @override
  String get b2bNavLinkContracts => 'Contracts';

  @override
  String get b2bNavLinkRevenue => 'Revenue';

  @override
  String get b2bContractActive => 'Contract Active';

  @override
  String get b2bContractPendingRenew => 'Contract Pending Renewal';

  @override
  String get b2bUnknownFarm => 'Unknown Farm';

  @override
  String get b2bAlertTypeDefault => 'Alert';

  @override
  String get b2bAlertTypeFenceBreach => 'Fence Breach';

  @override
  String get b2bAlertTypeHealth => 'Health Abnormal';

  @override
  String get b2bAlertTypeDeviceOffline => 'Device Offline';

  @override
  String b2bLivestockLabel(String id) {
    return 'Livestock #$id';
  }

  @override
  String get alertFilterPending => 'Pending';

  @override
  String get alertFilterHandled => 'Handled';

  @override
  String get feverCurrentTemp => 'Current Temp';

  @override
  String get feverBaselineTemp => 'Baseline Temp';

  @override
  String get feverStatus => 'Status';

  @override
  String get feverCapabilityNote =>
      'The system can notify you of temperature abnormalities; cause must be investigated offline.';

  @override
  String get feverDurationChartTitle => 'Fever Duration Analysis';

  @override
  String get feverDurationChartSubtitle =>
      'Daily hours above threshold (>39.5°C)';

  @override
  String get digestiveHeatmapTitle => '24h Motility Intensity Heatmap';

  @override
  String get digestiveHeatmapSubtitle =>
      'Darker = lower intensity (abnormal zones highlighted red)';

  @override
  String get estrusLockedTitle => 'Estrus Detection Detail';

  @override
  String get estrusCapabilityNote =>
      'The system can detect high-score estrus livestock; manual confirmation recommended.';

  @override
  String get metricScore => 'Score';

  @override
  String get metricStepIncrease => 'Step Increase';

  @override
  String get metricTempDelta => 'Temp Delta';

  @override
  String get epidemicContactTitle => 'Epidemic Contact Tracing';

  @override
  String get epidemicContactLockedMsg =>
      'Epidemic contact tracing requires Premium or above';

  @override
  String get epidemicContactUpgrade => 'Upgrade to Premium';

  @override
  String get epidemicNoContacts => 'No contact records';

  @override
  String get epidemicSourceInfected => 'Confirmed Infected';

  @override
  String get epidemicNotMarked => 'Not marked';

  @override
  String get epidemicMarkedAt => 'Marked at';

  @override
  String get epidemicUnknown => 'Unknown';

  @override
  String get epidemicRiskFormula =>
      'Risk Score = Time decay (40%) + Distance (35%) + Duration (25%). ≥70 High, 40-69 Medium, <40 Low.';

  @override
  String get epidemicNetworkGraph => 'Contact Network Graph';

  @override
  String get riskHigh => 'High';

  @override
  String get riskMedium => 'Medium';

  @override
  String get riskLow => 'Low';

  @override
  String get contactWindow24h => 'Within 24h';

  @override
  String get contactWindow48h => 'Within 48h';

  @override
  String get contactWindow72h => 'Within 72h';

  @override
  String get contactCountSuffix => 'head';

  @override
  String get contactScoreLabel => 'Score';

  @override
  String get contactDistance => 'Distance';

  @override
  String get contactDuration => 'Duration';

  @override
  String get contactFactorTime => 'Time';

  @override
  String get contactFactorDistance => 'Distance';

  @override
  String get contactFactorDuration => 'Duration';

  @override
  String get epidemicContactNote =>
      'Based on GPS trajectory spatiotemporal cross-analysis, automatically identifies livestock in close contact with the infected animal within 72h and assesses infection risk.';

  @override
  String get viewContactTracing => 'View Contact Tracing';

  @override
  String epidemicWorkbenchSynced(int hours, String time) {
    return 'Risk model ${hours}h · Sync $time';
  }

  @override
  String get epidemicTabDisposition => 'Disposition';

  @override
  String get epidemicTabRecords => 'Records';

  @override
  String get epidemicTabNetwork => 'Network';

  @override
  String get epidemicSuspectedSource => 'Suspected source';

  @override
  String get epidemicContactLivestockCount => 'Contact cattle';

  @override
  String get epidemicCriticalDispositionCount => 'Level 1';

  @override
  String get epidemicMostRecentContact => 'Latest contact';

  @override
  String get epidemicMinutesShort => 'min';

  @override
  String get epidemicDispositionQueueTitle => 'Disposition queue';

  @override
  String get epidemicTierSortHint => 'By tier, then risk and time';

  @override
  String get epidemicTierCritical => 'Level 1 · Isolate';

  @override
  String get epidemicTierObservation => 'Level 2 · Observe';

  @override
  String get epidemicTierTracking => 'Level 3 · Track';

  @override
  String get epidemicTierArchive => 'Level 4 · Archive';

  @override
  String get epidemicTierCriticalAction => 'Isolate and notify vet in 2 hours';

  @override
  String get epidemicTierObservationAction => 'Recheck health in 24 hours';

  @override
  String get epidemicTierTrackingAction =>
      'Continue contact checks in 72 hours';

  @override
  String get epidemicTierArchiveAction =>
      'No immediate action; retain evidence';

  @override
  String get epidemicHeadSuffix => ' head';

  @override
  String get epidemicLivestockLabel => 'Livestock';

  @override
  String get epidemicContactCattle => 'Contacts';

  @override
  String get epidemicMaxRisk => 'Max risk';

  @override
  String get epidemicTemperature => 'Temp';

  @override
  String epidemicShowEvidence(int count) {
    return 'Evidence · $count';
  }

  @override
  String get epidemicHideEvidence => 'Hide evidence';

  @override
  String epidemicLastSeenMinutes(int minutes) {
    return 'Contacted $minutes min ago';
  }

  @override
  String get epidemicContactNetworkAction => 'Network';

  @override
  String get epidemicActionIsolateVet => 'Isolate and notify vet';

  @override
  String get epidemicActionImmediateCheck => 'Check now';

  @override
  String get epidemicActionMarkObservation => 'Mark observation';

  @override
  String get epidemicActionContinueTracing => 'Continue tracing';

  @override
  String get epidemicActionArchive => 'Archive';

  @override
  String get epidemicRecordTriageTitle => 'Contact record triage';

  @override
  String get epidemicRiskSortHint => 'Sorted by risk score';

  @override
  String epidemicWindowHours(int hours) {
    return '${hours}h';
  }

  @override
  String get epidemicWindowAll => 'All';

  @override
  String get epidemicDistance => 'Distance';

  @override
  String get epidemicDuration => 'Duration';

  @override
  String get epidemicDispositionByLivestock => 'Disposition by animal';

  @override
  String get epidemicFirstLayer => 'First-layer contacts';

  @override
  String get epidemicTapNodeHint => 'Tap a node for details';

  @override
  String get epidemicHighRiskPaths => 'High-risk paths';

  @override
  String get epidemicSpreadHint => 'Judge spread direction';

  @override
  String get epidemicCumulativeRisk => 'Cumulative risk';

  @override
  String get epidemicFactorFresh => 'Within 24h';

  @override
  String get epidemicFactorRecent => 'Within 48h';

  @override
  String get epidemicFactorNear => 'Near contact';

  @override
  String get epidemicFactorModerateDistance => 'Moderate distance';

  @override
  String get epidemicFactorLongDuration => 'Long duration';

  @override
  String get epidemicFactorMediumDuration => 'Medium duration';

  @override
  String get epidemicReasonDirectSource => 'Direct source contact';

  @override
  String get epidemicReasonPathExposure => 'Path exposure';

  @override
  String get epidemicReasonHealthAbnormal => 'Health abnormality';

  @override
  String get epidemicFilter => 'Filter';

  @override
  String get epidemicEmergencyReport => 'Emergency report';

  @override
  String get epidemicInvestigationReport => 'Investigation report';

  @override
  String get livestockBreed => 'Breed';

  @override
  String get livestockAgeMonthsLabel => 'Age';

  @override
  String livestockAgeMonthsValue(int count) {
    return '$count months';
  }

  @override
  String get livestockWeight => 'Weight';

  @override
  String deviceBatteryValue(int percent) {
    return 'Battery $percent%';
  }

  @override
  String deviceSignalValue(String value) {
    return 'Signal $value';
  }

  @override
  String get livestockBodyTemp => 'Body Temp';

  @override
  String get livestockActivity => 'Activity';

  @override
  String get activityStatusNormal => 'Normal';

  @override
  String get activityStatusElevated => 'Elevated';

  @override
  String get activityStatusLow => 'Low';

  @override
  String get activityStatusAbnormal => 'Abnormal';

  @override
  String get tempStatusNormal => 'Normal';

  @override
  String get tempStatusElevated => 'Elevated';

  @override
  String get tempStatusFever => 'Fever';

  @override
  String get tempStatusCritical => 'Critical';

  @override
  String get motilityStatusNormal => 'Normal';

  @override
  String get motilityStatusLow => 'Low';

  @override
  String get motilityStatusAbnormal => 'Abnormal';

  @override
  String get livestockRumination => 'Rumination';

  @override
  String livestockRuminationValue(String value) {
    return '$value times/min';
  }

  @override
  String get feverLoadFailed => 'Failed to load temperature data';

  @override
  String get feverNoRecords => 'No temperature records';

  @override
  String get feverLegendActual => 'Actual Temp';

  @override
  String get feverLegendBaseline => 'Baseline';

  @override
  String get estrusLoadFailed => 'Failed to load estrus data';

  @override
  String get estrusNoScores => 'No estrus scores';

  @override
  String get estrusLegendScore => 'Estrus Score';

  @override
  String get estrusLegendThreshold => 'Breeding Threshold';

  @override
  String livestockLastLocation(String location) {
    return 'Last location: $location';
  }

  @override
  String get aiAnomalyTitle => 'AI Anomaly Detection';

  @override
  String get aiAnomalyScoreLabel => 'Anomaly Score';

  @override
  String get aiAnomalyTypeNormal => 'Normal';

  @override
  String get aiAnomalyTypeCircadian => 'Circadian Disruption';

  @override
  String get aiAnomalyTypeAbrupt => 'Abrupt Change';

  @override
  String get aiAnomalyTypeMultivariate => 'Multivariate Anomaly';

  @override
  String get aiAnomalyNoData => 'No anomaly data yet';

  @override
  String get aiAnomalyEffSamples => 'Effective samples';

  @override
  String get aiAnomalyAssessedAt => 'Assessed';

  @override
  String get aiAnomalyViewHistory => 'Anomaly Score Trend';

  @override
  String get aiAnomalyAlertThreshold => 'Alert threshold';

  @override
  String get aiAnomalyRuleAlerts => 'Rule Alerts';

  @override
  String get aiAnomalyAiAlerts => 'AI Anomalies';

  @override
  String get aiAnomalyOverview => 'AI Anomaly Overview';

  @override
  String get aiAnomalyAvgScore => 'Average Score';

  @override
  String get aiAnomalyAnomalyCount => 'Anomaly Count';

  @override
  String get livestockListTitle => 'Livestock Management';

  @override
  String livestockSearchResult(Object total) {
    return '$total results found';
  }

  @override
  String get livestockShowAll => 'Show all';

  @override
  String get livestockSearchHint => 'Search by code or breed';

  @override
  String get livestockEmpty => 'No livestock yet';

  @override
  String get livestockSearchEmpty => 'No matching livestock';

  @override
  String livestockPaginationInfo(
    Object currentPage,
    Object totalPages,
    Object total,
  ) {
    return 'Page $currentPage / $totalPages, $total items';
  }

  @override
  String get livestockAddNew => 'Add Livestock';

  @override
  String get livestockEdit => 'Edit Livestock';

  @override
  String get livestockFormFieldCode => 'Code';

  @override
  String get livestockFormFieldBreed => 'Breed';

  @override
  String get livestockFormFieldGender => 'Gender';

  @override
  String get livestockFormFieldBirthDate => 'Birth Date';

  @override
  String get livestockFormFieldWeight => 'Weight';

  @override
  String get livestockCreateSuccess => 'Livestock created successfully';

  @override
  String get livestockUpdateSuccess => 'Livestock updated successfully';

  @override
  String get livestockBreedAngus => 'Angus';

  @override
  String get livestockBreedWagyu => 'Wagyu';

  @override
  String get livestockBreedSimmental => 'Simmental';

  @override
  String get livestockBreedLimousin => 'Limousin';

  @override
  String get livestockBreedOther => 'Other';

  @override
  String get livestockGenderMale => 'Male';

  @override
  String get livestockGenderFemale => 'Female';

  @override
  String get deviceRegisterTitle => 'Register Device';

  @override
  String get deviceEditTitle => 'Edit Device';

  @override
  String get deviceFormFieldCode => 'Device Code';

  @override
  String get deviceFormFieldDevEui => 'LoRa EUI (optional)';

  @override
  String get deviceRegisterSuccess => 'Device registered successfully';

  @override
  String get deviceUpdateSuccess => 'Device updated successfully';

  @override
  String get installBindDevice => 'Bind Device';

  @override
  String get installSelectDevice => 'Select Device';

  @override
  String get installNoAvailableDevices => 'No available devices';

  @override
  String get installSuccess => 'Installed successfully';

  @override
  String get installSearchHint => 'Search by name, serial no. or EUI';

  @override
  String get installNoSearchMatch => 'No matching devices';

  @override
  String get installUnbind => 'Unbind';

  @override
  String get installUnbindConfirmTitle => 'Unbind Device?';

  @override
  String installUnbindConfirmMsg(String deviceName) {
    return 'Unbind device $deviceName from this livestock? The device can be bound to another livestock afterwards.';
  }

  @override
  String get installUnbindSuccess => 'Unbound successfully';

  @override
  String get livestockNoDeviceBound => 'No device bound';

  @override
  String get livestockDeleteConfirmTitle => 'Confirm Delete?';

  @override
  String get livestockDeleteConfirmMsg => 'This action cannot be undone.';

  @override
  String livestockDeleteDeviceUnbind(String deviceName) {
    return 'Device $deviceName will be unbound';
  }

  @override
  String get livestockDeleteArchiveNote =>
      'Health history and trajectory data will be archived';

  @override
  String get livestockDeleted => 'Deleted, devices unbound';

  @override
  String get livestockSiteInfoLabel => 'Alert Site';

  @override
  String get livestockSiteUnassignedValue => 'Unassigned';

  @override
  String get livestockSiteAssignAction => 'Assign Site';

  @override
  String get livestockSiteChangeAction => 'Change Site';

  @override
  String get livestockSiteRemoveAction => 'Remove from Site';

  @override
  String get livestockSiteSelectTitle => 'Select Alert Site';

  @override
  String get livestockSiteSelectNote => 'Only active sites are listed';

  @override
  String get livestockSiteSelectEmpty => 'No active site available';

  @override
  String get livestockSiteCurrentTag => 'Current';

  @override
  String get livestockSiteRemoveConfirmTitle => 'Remove from site?';

  @override
  String get livestockSiteRemoveConfirmMsg =>
      'Remove this animal from its current alert site? Active fence alerts will be closed immediately.';

  @override
  String get livestockSiteAssignSuccess => 'Assigned to alert site';

  @override
  String get livestockSiteRemoveSuccess => 'Removed from alert site';

  @override
  String get livestockSiteAddLivestock => 'Add livestock to this site';

  @override
  String get livestockSitePickTitle => 'Select livestock to add';

  @override
  String get livestockSitePickSearchHint => 'Search livestock code';

  @override
  String get livestockSitePickNoMatch => 'No matching livestock';

  @override
  String get livestockSitePickEmpty => 'No other livestock in this farm';

  @override
  String livestockSitePickCurrentSite(String siteName) {
    return 'Current: $siteName';
  }

  @override
  String livestockSiteAddSelected(int count) {
    return 'Add $count selected';
  }

  @override
  String livestockSiteAddSuccess(int count) {
    return 'Added $count livestock to this site';
  }

  @override
  String get livestockTrajectoryTitle => 'Movement Trajectory';

  @override
  String get livestockTrajectoryPoints => 'Points';

  @override
  String get livestockTrajectoryDistance => 'Distance';

  @override
  String get livestockTrajectoryRange => 'Range';

  @override
  String get livestockTrajectoryEmpty => 'No trajectory data';

  @override
  String get livestockTrajectoryNoGps => 'Please bind a GPS device first';

  @override
  String get livestockTrajectoryCurrentTime => 'Current';

  @override
  String get livestockTrajectoryRange24h => 'Last 24h';

  @override
  String get livestockTrajectoryRange7d => 'Last 7d';

  @override
  String get livestockTrajectoryRange30d => 'Last 30d';

  @override
  String get livestockTrajectoryRangeCustom => 'Custom Date';

  @override
  String livestockTrajectoryRangeCustomDates(Object start, Object end) {
    return '$start ~ $end';
  }

  @override
  String get livestockTrajectoryFollow => 'Follow';

  @override
  String get livestockTrajectoryFitAll => 'Fit All';

  @override
  String get livestockTrajectoryPointUnit => 'pts';

  @override
  String get livestockTrajectoryAccuracy => 'Accuracy';

  @override
  String get livestockTrajectoryLoading => 'Loading trajectory…';

  @override
  String get livestockTrajectoryPlay => 'Play';

  @override
  String get livestockTrajectoryPause => 'Pause';

  @override
  String get trajectoryTrustedToggle => 'Trusted Trajectory';

  @override
  String get trajectoryRawToggle => 'Raw Trajectory';

  @override
  String get livestockFormFieldCodeRequired => 'Code is required';

  @override
  String get livestockEditSyncNote =>
      'After changing the code, it will be synced across alerts, trajectory, and health reports';

  @override
  String get livestockGenderValueMale => 'Male';

  @override
  String get livestockGenderValueFemale => 'Female';

  @override
  String get gpsQualityTitle => 'GPS Quality Check';

  @override
  String get gpsQualityTabRtkCalibration => 'RTK Calibration';

  @override
  String get gpsQualityTabQualityReport => 'Quality Report';

  @override
  String get gpsQualityRtkPointList => 'RTK Reference Points';

  @override
  String get gpsQualityRtkSearchHint =>
      'Search location, point, or coordinates';

  @override
  String get gpsQualityRtkAllLocations => 'All locations';

  @override
  String get gpsQualityRtkNoMatches => 'No matching RTK points';

  @override
  String get gpsQualitySessionList => 'Sessions';

  @override
  String get gpsQualityAddRtkPoint => 'Add Point';

  @override
  String get gpsQualityAddSession => 'Create Session';

  @override
  String get gpsQualityLocationName => 'Location';

  @override
  String get gpsQualityPointLabel => 'Point Label';

  @override
  String get gpsQualityLatitude => 'Latitude';

  @override
  String get gpsQualityLongitude => 'Longitude';

  @override
  String get gpsQualityDevice => 'Device';

  @override
  String get gpsQualityStartTime => 'Start Time';

  @override
  String get gpsQualityEndTime => 'End Time';

  @override
  String get gpsQualityStartedAtFutureError =>
      'Start time cannot be in the future';

  @override
  String get gpsQualityEndedAtFutureError =>
      'End time cannot be in the future; leave it empty to create an in-progress live session';

  @override
  String get gpsQualityEndTimeHint =>
      'Leave empty = in-progress live test (click End later); fill a past time = backfill a historical session that produces a report on creation';

  @override
  String gpsQualityTimezoneHint(String offset) {
    return 'Timezone: $offset (device local)';
  }

  @override
  String get gpsQualityBatchCreate => 'Batch Create Sessions';

  @override
  String get gpsQualityImportExcel => 'Import Excel';

  @override
  String get gpsQualityDownloadTemplate => 'Download Template';

  @override
  String get gpsQualityAddRow => 'Add Row';

  @override
  String get gpsQualityDeleteRow => 'Delete';

  @override
  String gpsQualityBatchCreateN(Object n) {
    return 'Batch Create ($n)';
  }

  @override
  String gpsQualityBatchResult(Object m, Object n) {
    return 'Success: $n / Failed: $m';
  }

  @override
  String gpsQualityDeviceNotFound(Object code) {
    return 'Device not found: $code';
  }

  @override
  String gpsQualityPointNotFound(Object label) {
    return 'Point not found: $label';
  }

  @override
  String gpsQualityImportRows(Object n) {
    return 'Imported $n rows';
  }

  @override
  String get gpsQualitySelectRtkPointShort => 'Point';

  @override
  String get gpsQualitySelectDeviceShort => 'Device';

  @override
  String gpsQualityBatchProgress(Object done, Object total) {
    return 'Creating $done/$total...';
  }

  @override
  String get gpsQualityTemplateColumns =>
      'Device Code,RTK Point Label,Start Time (optional),End Time (optional, empty=live test)';

  @override
  String get gpsQualityBatchEmpty => 'Please add at least one row';

  @override
  String get gpsQualityStatus => 'Status';

  @override
  String get gpsQualityStatusInProgress => 'In Progress';

  @override
  String get gpsQualityStatusCompleted => 'Completed';

  @override
  String get gpsQualityStatusCanceled => 'Canceled';

  @override
  String get gpsQualityEndSession => 'End';

  @override
  String get gpsQualityCancelSession => 'Cancel';

  @override
  String get gpsQualityEndSessionConfirm =>
      'Confirm end session? Statistics will be calculated automatically.';

  @override
  String get gpsQualitySelectRtkPoint => 'Select RTK Point';

  @override
  String get gpsQualitySelectDevice => 'Select Device';

  @override
  String get gpsQualityReportTitle => 'Quality Report';

  @override
  String get gpsQualityComparisonTitle => 'Device Comparison';

  @override
  String get gpsQualityExcludeSuspect => 'Exclude suspected motion';

  @override
  String get gpsQualityTotalPoints => 'Total Points';

  @override
  String get gpsQualityEffectivePoints => 'Effective Points';

  @override
  String get gpsQualitySuspectPoints => 'Suspected Motion';

  @override
  String get gpsQualityMeanError => 'Mean Error';

  @override
  String get gpsQualityP50 => 'P50 Median';

  @override
  String get gpsQualityP95 => 'P95 Jitter Radius';

  @override
  String get gpsQualityP99 => 'P99';

  @override
  String get gpsQualityMaxError => 'Max Error';

  @override
  String get gpsQualityJitterDiameter => 'Jitter Diameter';

  @override
  String get gpsQualityOutlierCount => 'Outliers';

  @override
  String get gpsQualityGradeExcellent => 'Excellent';

  @override
  String get gpsQualityGradeUsable => 'Usable';

  @override
  String get gpsQualityGradeMarginal => 'Marginal';

  @override
  String get gpsQualityGradeUnavailable => 'Unavailable';

  @override
  String get gpsQualityGradeStandard => 'Grade Standard';

  @override
  String get gpsQualityGradeExcellentDesc => 'P95 ≤ 15m and effective ≥ 20';

  @override
  String get gpsQualityGradeUsableDesc => 'P95 ≤ 25m and effective ≥ 20';

  @override
  String get gpsQualityGradeMarginalDesc =>
      '25m < P95 ≤ 40m and effective ≥ 10';

  @override
  String get gpsQualityGradeUnavailableDesc => 'P95 > 40m or effective < 10';

  @override
  String get gpsQualityNoData => 'No data';

  @override
  String get gpsQualityNoGpsData =>
      'No valid GPS data collected during the test period';

  @override
  String get gpsQualityNoGpsDataHint =>
      'Telemetry data is normal, but GPS coordinates are (0,0), indicating the GPS module may not have achieved a fix. Please verify the device is outdoors and the antenna connection is secure.';

  @override
  String get gpsQualityViewTrajectory => 'View Trajectory';

  @override
  String get gpsQualityScatterChart => 'GPS Scatter Plot';

  @override
  String get gpsQualityErrorHistogram => 'Error Distribution';

  @override
  String get gpsQualityDistanceRange0to15 => '0-15m';

  @override
  String get gpsQualityDistanceRange15to25 => '15-25m';

  @override
  String get gpsQualityDistanceRange25to40 => '25-40m';

  @override
  String get gpsQualityDistanceRangeOver40 => '>40m';

  @override
  String get gpsQualityCumulativeWithin25m => '≤25m cumulative';

  @override
  String get gpsQualityCumulativeWithin40m => '≤40m cumulative';

  @override
  String get gpsQualityCalibrationLocations => 'Calibration Locations';

  @override
  String get gpsQualityRtkCoordinate => 'RTK Coordinates';

  @override
  String get gpsQualityTestTime => 'Test Time';

  @override
  String get gpsQualityActions => 'Actions';

  @override
  String get gpsQualityPointsUnit => 'points';

  @override
  String get gpsQualityCalibrated => 'Calibrated';

  @override
  String get gpsQualityPointUnitShort => 'pts';

  @override
  String get gpsQualitySessionUnitShort => 'sessions';

  @override
  String get gpsQualityUncalibratedPointsUnit => 'uncalibrated points';

  @override
  String get gpsQualityUncalibrated => 'Uncalibrated';

  @override
  String get gpsQualityCalibrate => 'Calibrate';

  @override
  String get gpsQualityNoSessionHint =>
      'No calibration sessions yet. Click + Create Calibration Session to start.';

  @override
  String get gpsQualityDelete => 'Delete';

  @override
  String get gpsQualityTipP50 =>
      '50th percentile of errors\n= median, typical accuracy';

  @override
  String get gpsQualityTipP95 =>
      '95th percentile of errors\nFence STANDARD threshold basis';

  @override
  String get gpsQualityTipMeanError =>
      'Arithmetic mean of\npoint-to-truth distances';

  @override
  String get gpsQualityTipMaxError => 'Farthest point from RTK truth';

  @override
  String get gpsQualityTipJitterDiameter =>
      'Max pairwise haversine\ndistance between points';

  @override
  String get gpsQualityTipOutlier => 'Points exceeding max(P99, 3×P95, 30m)';

  @override
  String get gpsQualityTipTotalPoints =>
      'Total valid GPS points in session window';

  @override
  String get gpsQualityTipEffectivePoints =>
      'Points after excluding suspected motion';

  @override
  String get gpsQualityTipSuspectPoints => 'Points with step_number > 0';

  @override
  String get tenantListTitle => 'Tenant Management';

  @override
  String get authModeHosted => 'Cloud Hosted';

  @override
  String get authModeOnprem => 'On-Premise Deployment';

  @override
  String get authModeOnpremValidSub => 'Offline license active';

  @override
  String get authModePendingBanner =>
      'System not activated: import the deployment license (.sllicense) first. First time here? Tap the button below to copy the registration info and send it to the vendor.';

  @override
  String get authModeExpiredBanner =>
      'License expired: the system is downgraded to the free tier with all data retained. Contact the vendor to issue a renewal license.';

  @override
  String get authModeSuspendedBanner =>
      'License suspended: an anomaly was detected (e.g. clock rollback). It is released automatically once time is restored and a valid license is imported.';

  @override
  String get tenantListCreate => 'New Tenant';

  @override
  String get tenantDetailTitle => 'Tenant Detail';

  @override
  String get gpsQualityTabDynamicReport => 'Dynamic Test';

  @override
  String get gpsQualityTestTypeStatic => 'Static';

  @override
  String get gpsQualityTestTypeDynamic => 'Dynamic';

  @override
  String get gpsQualityTestType => 'Test Type';

  @override
  String get gpsQualityRouteList => 'Test Routes';

  @override
  String get gpsQualityAddRoute => 'Add Route';

  @override
  String get gpsQualityRouteName => 'Route Name';

  @override
  String get gpsQualityRouteDescription => 'Description';

  @override
  String get gpsQualityRoutePoints => 'Route Points';

  @override
  String get gpsQualitySelectRoute => 'Select Route';

  @override
  String get gpsQualitySelectRouteShort => 'Route';

  @override
  String get gpsQualityCreateDynamicTest => 'Create Dynamic Test';

  @override
  String get gpsQualityAddRoutePoint => 'Add Point';

  @override
  String get gpsQualityDynamicCoverage => 'Coverage';

  @override
  String get gpsQualityDynamicMatched => 'Matched';

  @override
  String get gpsQualityDynamicMissed => 'Missed';

  @override
  String get gpsQualityDynamicAmbiguous => 'Ambiguous';

  @override
  String get gpsQualityDynamicInOrder => 'In Order';

  @override
  String get gpsQualityDynamicThreshold => 'Threshold (m)';

  @override
  String get gpsQualityDynamicSequenceNo => 'Seq';

  @override
  String get gpsQualityDynamicError => 'Error (m)';

  @override
  String get gpsQualityDynamicPassed => 'Passed';

  @override
  String get gpsQualityDynamicMissedPoint => 'Missed';

  @override
  String get gpsQualityDynamicNoRoute => 'Please create a test route first';

  @override
  String get gpsQualityDynamicNoTest => 'No dynamic test records';

  @override
  String get gpsQualityStaticComparison => 'Static Comparison';

  @override
  String get gpsQualityDynamicDeltaP95 => 'P95 Delta';

  @override
  String get gpsQualityRouteNoPoints =>
      'No points in this route. Please add RTK reference points.';

  @override
  String get gpsQualityDeleteRoute => 'Delete Route';

  @override
  String get gpsQualityTimeOverlapTitle => 'Time Conflict';

  @override
  String gpsQualityTimeOverlapMsg(
    Object device,
    Object existRange,
    Object sessionId,
  ) {
    return 'The selected time overlaps with session #$sessionId of device $device ($existRange). Please choose a non-overlapping time.';
  }

  @override
  String get gpsQualitySessionInProgress => 'In Progress';

  @override
  String get gpsQualityCreateSession => 'Create Session';

  @override
  String get gpsQualityTestList => 'Tests';

  @override
  String get gpsQualityCreateTest => 'Create Test';

  @override
  String get gpsQualityTabTruthRef => 'Reference';

  @override
  String get gpsQualityTabComparison => 'Comparison';

  @override
  String get gpsQualityDateFormatError =>
      'Invalid format, use yyyy-MM-dd HH:mm';

  @override
  String get gpsQualityRequiredField => 'This field is required';

  @override
  String get gpsQualityTabChecks => 'Quality Checks';

  @override
  String get gpsQualityCreateCheck => 'Create Check';

  @override
  String get gpsQualityBatchImport => 'Batch Import';

  @override
  String get gpsQualityDeviceEui => 'Device EUI';

  @override
  String get gpsQualityEuiCopied => 'EUI copied';

  @override
  String get gpsQualityDeviceGroup => 'Device Group';

  @override
  String get gpsQualityTimeline => 'Timeline';

  @override
  String gpsQualityChecksCount(Object n) {
    return '$n checks';
  }

  @override
  String get gpsQualityDevicePending => 'Pending';

  @override
  String get gpsQualityImportFailed => 'Import Failed';

  @override
  String get gpsQualityUploadExcel => 'Upload Excel File';

  @override
  String get gpsQualityManualRegister => 'Manual Register';

  @override
  String get gpsQualityImportStepUpload => 'Upload';

  @override
  String get gpsQualityImportStepPreview => 'Preview';

  @override
  String get gpsQualityImportResult => 'Import Result';

  @override
  String get gpsQualityDeleteCheck => 'Delete Check';

  @override
  String get gpsQualityDeleteCheckConfirm =>
      'This will delete this quality check record. This action cannot be undone.';

  @override
  String get gpsQualityDeleteCheckSuccess => 'Check record deleted';

  @override
  String gpsQualityDeleteCheckTip(Object end, Object start, Object type) {
    return 'Delete $type, $start → $end';
  }

  @override
  String get gpsQualityBatchConfirmDelete => 'Confirm delete this batch?';

  @override
  String get gpsQualityRetrying => 'Retrying...';

  @override
  String get gpsQualityEditRetry => 'Edit & Retry';

  @override
  String get gpsQualityEuiHint => 'e.g. ABC123456789';

  @override
  String get gpsQualityBatchRegister => 'Batch Register';

  @override
  String get gpsQualityEditAndRetry => 'Edit & Retry';

  @override
  String get gpsQualityCheckStatusReady => 'Ready';

  @override
  String get gpsQualityCheckStatusPending => 'Pending';

  @override
  String get gpsQualityCheckStatusFailed => 'Failed';

  @override
  String get gpsQualityDeviceDetail => 'Device Details';

  @override
  String get gpsQualityStaticChecks => 'Static checks';

  @override
  String get gpsQualityDynamicChecks => 'Dynamic checks';

  @override
  String get gpsQualityRegisterSuccess => 'Registration succeeded';

  @override
  String get gpsQualityNoChecks => 'No checks';

  @override
  String get commonOptional => 'Optional';

  @override
  String get commonMessage => 'Message';

  @override
  String get commonAction => 'Action';

  @override
  String get gpsQualityImportStepResult => 'Result';

  @override
  String get gpsQualityRowIndex => 'Row';

  @override
  String get gpsQualityRegisterAll => 'Register all';

  @override
  String get gpsQualitySearchDeviceHint => 'Search EUI or device code…';

  @override
  String get gpsQualityFilterAllStatus => 'All statuses';

  @override
  String get gpsQualityNoMatchDevice => 'No matching devices';

  @override
  String get gpsQualityLoadMore => 'Load more';

  @override
  String get gpsQualityDeleteDevice => 'Delete device';

  @override
  String gpsQualityDeleteDeviceConfirm(Object n) {
    return 'This will delete all $n quality check records under this device (the device itself is kept). This action cannot be undone.';
  }

  @override
  String gpsQualityDeleteDeviceSuccess(Object n) {
    return 'Deleted $n check records';
  }

  @override
  String get gpsQualityImportTotalRows => 'Total rows';

  @override
  String get gpsQualityImportOkRows => 'Report ready';

  @override
  String get gpsQualityDeleteRowsHint =>
      'You can delete rows before submitting';

  @override
  String get gpsQualityRowExcluded => 'Excluded';

  @override
  String get gpsQualityDeviceCode => 'Device code';

  @override
  String get gpsQualityTruthRef => 'Truth point/route';

  @override
  String get gpsQualityTimeRange => 'Time range';

  @override
  String get gpsQualityDynamicOrderOk => 'In order';

  @override
  String get gpsQualityRouteMatchChart => 'Route match chart';

  @override
  String get gpsQualitySelectRoutePrompt =>
      'Select a route to view the dynamic comparison';

  @override
  String gpsQualityDeviceCount(Object n) {
    return '$n devices';
  }

  @override
  String get commonNext => 'Next';

  @override
  String get commonDone => 'Done';

  @override
  String get gpsQualityTrajectoryImport => 'Import RTK Track Data';

  @override
  String get gpsQualityTrajectoryChecks => 'Track';

  @override
  String get gpsQualityTrajectoryReport => 'Trajectory Check Report';

  @override
  String get gpsQualityTrajectoryUploadTitle => 'Upload RTK track file';

  @override
  String get gpsQualityTrajectoryUploadHint => '.csv / .xlsx, up to 5000 rows';

  @override
  String get gpsQualityTrajectoryClockNote =>
      'Clock baseline: collection times must share the same baseline as device report timestamps (server ingestion time, UTC+8). Default pairing window ±60s, adjustable in the next step.';

  @override
  String get gpsQualityTrajectoryFormatTitle =>
      'File format (fixed column order, header optional)';

  @override
  String get gpsQualityTrajectoryRequired => 'Required';

  @override
  String get gpsQualityTrajectoryOptional => 'Optional';

  @override
  String get gpsQualityTrajectoryColEui => 'Device EUI';

  @override
  String get gpsQualityTrajectoryColTime => 'Collected At';

  @override
  String get gpsQualityTrajectoryColRtkLat => 'RTK Lat';

  @override
  String get gpsQualityTrajectoryColRtkLng => 'RTK Lng';

  @override
  String get gpsQualityTrajectoryColDevLat => 'Device Lat';

  @override
  String get gpsQualityTrajectoryColDevLng => 'Device Lng';

  @override
  String get gpsQualityTrajectoryColEuiNote =>
      'EUI of the tracker under test; must be registered';

  @override
  String get gpsQualityTrajectoryColTimeNote =>
      'Device report time, same clock baseline as report timestamps';

  @override
  String get gpsQualityTrajectoryColDevNote =>
      'Leave empty to pair from gps_logs by EUI + time';

  @override
  String get gpsQualityTrajectoryStatRows => 'Total rows';

  @override
  String get gpsQualityTrajectoryStatValid => 'Valid';

  @override
  String get gpsQualityTrajectoryStatInvalid => 'Invalid';

  @override
  String get gpsQualityTrajectoryStatDevices => 'Devices';

  @override
  String get gpsQualityTrajectoryAutoRegistered => 'Auto-registered';

  @override
  String get gpsQualityTrajectoryManualRegister => 'Manual register';

  @override
  String get gpsQualityFilePaired => 'From file';

  @override
  String get gpsQualityLogPaired => 'From gps_logs';

  @override
  String get gpsQualityUnpaired => 'Unpaired';

  @override
  String get gpsQualityPairTolerance => 'Pairing';

  @override
  String get gpsQualityPairToleranceSec => 's';

  @override
  String get gpsQualityPairToleranceNote =>
      'Takes the gps_logs report nearest to the collection time for the EUI; beyond the tolerance it counts as unpaired';

  @override
  String get gpsQualityTrajectoryMatchMode => 'Pairing';

  @override
  String get gpsQualityTrajectoryCheck => 'Check';

  @override
  String get gpsQualityTrajectoryMatchFile => 'File';

  @override
  String get gpsQualityTrajectoryMatchLog => 'DB';

  @override
  String get gpsQualityTrajectoryMatchUnpaired => 'Unpaired';

  @override
  String gpsQualityTrajectoryImportDone(int created, int skipped) {
    return 'Import finished: $created trajectory checks created, $skipped skipped (duplicates)';
  }

  @override
  String gpsQualityTrajectoryDevicePoints(int n) {
    return '$n pts';
  }

  @override
  String get gpsQualityTrajectoryCreated => 'Check created';

  @override
  String get gpsQualityTrajectorySkippedDuplicate => 'Exists, skipped';

  @override
  String get gpsQualityTrajectoryUnpairedNote =>
      'Unpaired samples (no gps_logs report within the window) stay in the check and are listed separately in the report; they do not join error statistics.';

  @override
  String get gpsQualityTrajectoryImportAction => 'Import';

  @override
  String get gpsQualityTrajectoryPoints => 'Track points';

  @override
  String get gpsQualityPairRate => 'Pair rate';

  @override
  String get gpsQualityTrajectoryMeanError => 'Mean error';

  @override
  String get gpsQualityTrajectoryMaxError => 'Max error';

  @override
  String get gpsQualityTrajectoryLegendRtk => 'RTK truth track';

  @override
  String get gpsQualityTrajectoryLegendDevice => 'Device track';

  @override
  String get gpsQualityTrajectoryLegendLink => 'Pair link (error)';

  @override
  String get gpsQualityTrajectoryLegendUnpaired => 'Unpaired point';

  @override
  String get gpsQualityTrajectoryErrorDist => 'Error distribution';

  @override
  String get gpsQualityTrajectoryError => 'Error';

  @override
  String get gpsQualityTrajectorySource => 'Source';

  @override
  String gpsQualityTrajectoryUnpairedDetail(int n, int tolerance) {
    return '$n unpaired samples: no gps_logs report for this device within ±${tolerance}s of the collection time (possible missing/delayed reports); excluded from error statistics.';
  }

  @override
  String get gpsQualityTrajectoryNoStatic =>
      'No static check data for this device; static-vs-dynamic comparison unavailable.';

  @override
  String get gpsQualityTrajectoryToleranceLabel => 'Pairing tolerance';

  @override
  String get gpsQualityTrajectoryRePair => 'Re-pair';

  @override
  String gpsQualityTrajectoryNearestLabel(String duration) {
    return '(nearest $duration)';
  }

  @override
  String gpsQualityTrajectoryStaticDelta(
    String staticP95,
    String dynamicP95,
    String delta,
    String direction,
  ) {
    return 'Static vs dynamic: static P95 = ${staticP95}m, this trajectory P95 = ${dynamicP95}m, dynamic error $direction by ${delta}m';
  }

  @override
  String get gpsQualityTrajectorySmaller => 'smaller';

  @override
  String get gpsQualityTrajectoryLarger => 'larger';

  @override
  String get gpsQualityTrajectoryComparison => 'Trajectory Comparison';

  @override
  String get gpsQualityTrajectoryEmpty =>
      'No trajectory checks yet — import an RTK track from the check list first';

  @override
  String get gpsQualityPaired => 'Paired';

  @override
  String get alertSeverityCritical => 'Critical';

  @override
  String get alertSeverityWarning => 'Warning';

  @override
  String get alertSeverityInfo => 'Info';

  @override
  String get alertSummaryCritical => 'Critical';

  @override
  String get alertSummaryWarning => 'Warning';

  @override
  String get alertSummaryPending => 'Pending';

  @override
  String get alertSumInfo => 'Info';

  @override
  String alertSumReconcile(int critical, int warning, int info, int total) {
    return '$critical + $warning + $info = $total active';
  }

  @override
  String get alertRefreshHint => 'Auto-refreshes every 30s';

  @override
  String get alertRefreshPaused => 'Paused (working)';

  @override
  String get alertRefreshedJustNow => 'just refreshed';

  @override
  String get alertLoadMore => 'Load earlier alerts';

  @override
  String alertShownOf(int shown, int total) {
    return 'Showing $shown/$total';
  }

  @override
  String get alertFenceStatusTitle => 'Fence status';

  @override
  String alertFenceAggSub(int far, int near, int justLeft) {
    return '$far far · $near approaching · $justLeft just left (per animal)';
  }

  @override
  String alertFenceViewAll(int count) {
    return 'View all $count fence alerts';
  }

  @override
  String get alertFenceStateOut => 'Outside';

  @override
  String get alertFenceStateNear => 'Approaching buffer';

  @override
  String alertEmptyCta(int count) {
    return 'View $count resolved records';
  }

  @override
  String get alertBackToActive => 'Back to active alerts';

  @override
  String get alertFilterAll => 'All';

  @override
  String get alertFilterActive => 'Active';

  @override
  String get alertFilterResolved => 'Resolved';

  @override
  String get alertFilterAllTypes => 'All Types';

  @override
  String get alertDetailTitle => 'Alert Detail';

  @override
  String get alertDetailOccurredAt => 'Occurred At';

  @override
  String get alertDetailLivestockCode => 'Livestock ID';

  @override
  String get alertDetailDevice => 'Device';

  @override
  String get alertDetailLivestockType => 'Livestock Type';

  @override
  String get alertDetailFence => 'Fence';

  @override
  String get alertDetailSeverity => 'Severity';

  @override
  String get alertDetailSource => 'Source';

  @override
  String get alertDetailStatus => 'Status';

  @override
  String get alertDetailDistance => 'Distance';

  @override
  String get alertDetailTimeline => 'Timeline';

  @override
  String get alertDetailTimelineTriggered => 'Alert triggered by rule engine';

  @override
  String get alertDetailTimelineAcknowledged => 'Acknowledged';

  @override
  String get alertDetailTimelineHandled => 'Handled';

  @override
  String get alertDetailTimelineResolved => 'Auto-resolved';

  @override
  String get alertDetailTimelineDismissed => 'Dismissed';

  @override
  String get alertDetailTimelineWaiting => 'Waiting for action';

  @override
  String get alertActionMarkRead => 'Mark Read';

  @override
  String get alertActionDismiss => 'Dismiss';

  @override
  String get alertFeedbackTrue => 'Accurate';

  @override
  String get alertFeedbackFalse => 'False alarm';

  @override
  String get alertFeedbackUnsure => 'Unsure';

  @override
  String get alertFeedbackSubmitted => 'Alert feedback submitted';

  @override
  String get alertActionLocate => 'Locate';

  @override
  String get alertActionTrajectory => 'Trajectory';

  @override
  String get alertActionMarkAllRead => 'Mark All Read';

  @override
  String get alertBatchTitle => 'Batch Actions';

  @override
  String alertBatchSelected(int count) {
    return '$count selected';
  }

  @override
  String get alertBatchSelectAll => 'Select All';

  @override
  String get alertBatchCancel => 'Cancel';

  @override
  String get alertBatchRead => 'Batch Read';

  @override
  String get alertBatchDismiss => 'Batch Dismiss';

  @override
  String get alertEmptyTitle => 'No Alerts';

  @override
  String get alertEmptyDesc =>
      'All livestock are normal. Fences and devices are running well.';

  @override
  String get alertTypeFenceBreach => 'Fence Breach';

  @override
  String get alertTypeFenceApproach => 'Fence Approach';

  @override
  String get alertTypeZoneApproach => 'Zone Approach';

  @override
  String get alertTypeTemperatureAbnormal => 'Temperature Abnormal';

  @override
  String get alertTypeDigestiveAbnormal => 'Digestive Abnormal';

  @override
  String get alertTypeEstrus => 'Estrus';

  @override
  String get alertTypeEpidemic => 'Epidemic';

  @override
  String get alertTypeAiAnomaly => 'AI Anomaly';

  @override
  String get alertTypeCalvingWarning => 'Calving Warning';

  @override
  String get alertTypeDeviceTamper => 'Device Tamper';

  @override
  String get alertTypeDeviceClockAbnormal => 'Device Clock Abnormal';

  @override
  String get alertTypeDeviceLowBattery => 'Low Battery';

  @override
  String get alertSourceRule => 'Rule';

  @override
  String get alertSourceAi => 'AI';

  @override
  String get alertStatusActive => 'Active';

  @override
  String get alertStatusDismissed => 'Dismissed';

  @override
  String get alertStatusAutoResolved => 'Auto-resolved';

  @override
  String get alertResolvedTypeAuto => 'Auto';

  @override
  String get alertResolvedTypeManualDismiss => 'Manual';

  @override
  String alertRanchBannerActive(int count) {
    return '$count active alerts';
  }

  @override
  String get alertFenceListTitle => 'Fence List';

  @override
  String alertFenceArea(String area) {
    return '$area ha';
  }

  @override
  String alertFenceLivestockCount(int count) {
    return '$count';
  }

  @override
  String alertFenceAlertCount(int count) {
    return '$count alerts';
  }

  @override
  String get alertFenceAddBtn => 'Add Fence';

  @override
  String get alertFenceEditBoundary => 'Edit Boundary';

  @override
  String alertFenceDeleteConfirm(String name) {
    return 'Delete fence $name?';
  }

  @override
  String get alertFenceDeleteBtn => 'Delete';

  @override
  String get alertJustNow => 'just now';

  @override
  String alertMinutesAgo(int count) {
    return '$count min ago';
  }

  @override
  String alertYesterdayTime(String time) {
    return 'yesterday $time';
  }

  @override
  String get alertMonthUnit => '/';

  @override
  String get alertDayUnit => '';

  @override
  String get alertDateToday => 'Today';

  @override
  String get alertDateYesterday => 'Yesterday';

  @override
  String get alertDateEarlier => 'Earlier';

  @override
  String alertDateCount(int count) {
    return '$count items';
  }

  @override
  String get alertBatchSelectedCount => 'items';

  @override
  String get alertFenceAreaLabel => 'Area';

  @override
  String get alertFenceTypeLabel => 'Fence Type';

  @override
  String get alertFenceLivestockLabel => 'In Fence';

  @override
  String get alertFenceAlertLabel => 'Active Alerts';

  @override
  String get commonCollapse => 'Collapse';

  @override
  String get ranchTabOverview => 'Overview';

  @override
  String get ranchTabFence => 'Fence';

  @override
  String get ranchTabAlerts => 'Alerts';

  @override
  String get ranchSectionDeviceAlerts => 'Device Alerts';

  @override
  String get ranchLivestockTotal => 'Livestock';

  @override
  String ranchFenceInFenceCount(int count) {
    return '$count in fence';
  }

  @override
  String get ranchFenceInFenceCountInactive => 'Disabled · not counted';

  @override
  String ranchFenceLocationGap(int noGps, int outside) {
    return '$noGps unlocated · $outside outside fences';
  }

  @override
  String fenceTileActiveSub(int n) {
    return '$n active';
  }

  @override
  String get fenceTileLivestock => 'Livestock';

  @override
  String get fenceTypeUnknown => 'Unknown';

  @override
  String fenceStatusSummary(int fences, int livestock) {
    return '$fences fences · $livestock livestock';
  }

  @override
  String fenceTileLivestockSubGps(int n) {
    return '$n without GPS';
  }

  @override
  String get fenceTileLivestockSubOk => 'All located';

  @override
  String get fenceTileLivestockSubNoSignal => 'Position data not ready';

  @override
  String get fenceListHint => 'Tap for dashboard';

  @override
  String fenceNearBoundary(int n) {
    return '$n near boundary';
  }

  @override
  String get livestockSheetLastLoc => 'Last Position';

  @override
  String get livestockSheetCurrentPos => 'Live Position';

  @override
  String get livestockSheetHealthStatus => 'Health';

  @override
  String get livestockSheetNormal => 'Normal';

  @override
  String get livestockSheetRelatedAlerts => 'Related Alerts';

  @override
  String get fenceTypePolygon => 'Polygon';

  @override
  String get fenceTypeRectangle => 'Rectangle';

  @override
  String get fenceTypeCircle => 'Circle';

  @override
  String get gpsQualityLineCheck => 'Line';

  @override
  String get gpsQualityLineCreate => 'New Line Check';

  @override
  String get gpsQualityLineReport => 'Line Check Report';

  @override
  String get gpsQualityLineImport => 'Import Standard Track';

  @override
  String get gpsQualityTrackLines => 'Standard Tracks';

  @override
  String get gpsQualityTrackLineName => 'Name';

  @override
  String get gpsQualityTrackLinePoints => 'Points';

  @override
  String get gpsQualityTrackLineLength => 'Length';

  @override
  String get gpsQualityTrackLineImportTime => 'Imported At';

  @override
  String get gpsQualityTrackLineActions => 'Actions';

  @override
  String get gpsQualityTrackLineCandidate => 'Candidate';

  @override
  String get gpsQualityTrackLineSelected => '★ Selected';

  @override
  String get gpsQualityTrackLinePreview => 'Preview';

  @override
  String get gpsQualityTrackLineSelect => 'Select';

  @override
  String get gpsQualityTrackLineUnselect => 'Unselect';

  @override
  String get gpsQualityTrackLineStartPoint => 'Start';

  @override
  String get gpsQualityTrackLineEmpty =>
      'No standard track candidates yet. Click Import Track to start.';

  @override
  String get gpsQualityTrackLineImportBtn => 'Import Track';

  @override
  String get gpsQualityTrackLineRules =>
      'Management rules (append-only, no merging): one import = one independent candidate, never auto-merged; re-importing the same file adds a new record instead of overwriting; the point list is snapshotted when a check is launched, so deleting a candidate does not affect historical reports; select ≥2 to Merge (phase 2).';

  @override
  String gpsQualityTrackLineDeleteConfirm(Object name) {
    return 'Delete candidate track $name? Historical check reports are not affected (point list is snapshotted).';
  }

  @override
  String gpsQualityTrackLinePointLength(int points, Object length) {
    return '$points pts · $length m';
  }

  @override
  String get gpsQualityLineMerge => 'Merge';

  @override
  String gpsQualityLineMergeSelectedCount(int n) {
    return '$n selected';
  }

  @override
  String gpsQualityLineMergePhase2(int n) {
    return '$n source tracks selected. The merge algorithm ships in phase 2: this release only keeps the entry and selection interaction; source records stay untouched until the algorithm lands.';
  }

  @override
  String get gpsQualityLineUploadTitle => 'Upload RTK Handset Export';

  @override
  String get gpsQualityLineUploadHint =>
      'Supports .xlsx (RTK handset line tracking export). One line per file; each import creates one candidate.';

  @override
  String get gpsQualityLinePickFile => 'Choose File';

  @override
  String get gpsQualityLineFormatTitle =>
      'File layout (RTK handset export: single sheet line tracking, 8 columns, one row per line)';

  @override
  String get gpsQualityLineCleanRules =>
      'Cleaning rules: remove consecutive duplicate points (handsets produce many duplicates while stationary), ignore elevation, tolerate dirty metadata (bad start/end times or length never block the import; everything is recomputed from coordinates). The cleaned track becomes one candidate standard track line as a whole — it is not split by device.';

  @override
  String get gpsQualityLineColUsed => 'Used';

  @override
  String get gpsQualityLineColIgnored => 'Ignored';

  @override
  String get gpsQualityLineColUntrusted => 'Untrusted';

  @override
  String get gpsQualityLineColName => 'Name';

  @override
  String get gpsQualityLineColCategory => 'Category';

  @override
  String get gpsQualityLineColStartTime => 'Start Time';

  @override
  String get gpsQualityLineColEndTime => 'End Time';

  @override
  String get gpsQualityLineColLength => 'Length (m)';

  @override
  String get gpsQualityLineColRemark => 'Remark';

  @override
  String get gpsQualityLineColLineType => 'Line Type';

  @override
  String get gpsQualityLineColCoords => 'Coordinates';

  @override
  String get gpsQualityLineColNameNote =>
      'Default name of the candidate line (editable)';

  @override
  String get gpsQualityLineColTimeNote =>
      'Metadata is untrusted; display only, never stored';

  @override
  String get gpsQualityLineColLengthNote =>
      'Metadata is untrusted; length is computed from coordinates';

  @override
  String get gpsQualityLineColCoordsNote =>
      'Newline-separated lng,lat,elevation triples (WGS-84) inside the cell; elevation ignored';

  @override
  String get gpsQualityLineStatRaw => 'Raw Points';

  @override
  String get gpsQualityLineStatDedup => 'After Dedup';

  @override
  String get gpsQualityLineStatRemoved => 'Duplicates Removed';

  @override
  String get gpsQualityLineStatLength => 'Computed Length';

  @override
  String get gpsQualityLineStatStart => 'Start Coordinate';

  @override
  String get gpsQualityLineStatEnd => 'End Coordinate';

  @override
  String gpsQualityLineInvalidPoints(int n) {
    return '$n invalid coordinate rows skipped';
  }

  @override
  String get gpsQualityLinePreviewPoints =>
      'First 8 coordinate points (after dedup)';

  @override
  String get gpsQualityLineColSeq => 'No.';

  @override
  String get gpsQualityLineNameLabel => 'Name';

  @override
  String get gpsQualityLineNameHint =>
      'Defaults to the file\'s name column, editable. One import = one independent candidate; re-importing the same file adds a record instead of overwriting.';

  @override
  String get gpsQualityLineImportAction => 'Import';

  @override
  String gpsQualityLineImportDone(int points, Object length) {
    return 'Import complete: created 1 candidate standard track line ($points pts · computed length $length m), added to the standard track list.';
  }

  @override
  String get gpsQualityLineAppendNote =>
      'Append-only management: this import is an independent candidate and is never merged into existing records; importing the same file again adds a new record instead of overwriting.';

  @override
  String get gpsQualityLinePreviewTitle => 'Standard Track Map Preview';

  @override
  String get gpsQualityLinePreviewHint =>
      'Overlay all candidate lines of the same physical route to aid select / merge decisions';

  @override
  String get gpsQualityLineCurrentLine => 'Current Line';

  @override
  String get gpsQualityLineSelectThis => '★ Select as Standard Track';

  @override
  String get gpsQualityLineQueryDevices => 'Query Devices';

  @override
  String get gpsQualityLineQueryHint =>
      'List all devices with gps_logs reports (spatial matching, no time window)';

  @override
  String get gpsQualityLineSelectDevices => 'Select Devices';

  @override
  String gpsQualityLineDevicesFound(int n) {
    return '$n devices with data';
  }

  @override
  String gpsQualityLinePointTotal(int n) {
    return '$n pts total';
  }

  @override
  String gpsQualityLineFirstLast(Object first, Object last) {
    return 'first $first ｜ last $last';
  }

  @override
  String get gpsQualityLineSelectTrack => 'Standard Track';

  @override
  String get gpsQualityLineStarHint => '★ = selected line (pinned to top)';

  @override
  String get gpsQualityLineNoTrackLine =>
      'No standard track candidates yet. Import one in Truth Reference first.';

  @override
  String get gpsQualityLineCalcNote =>
      'Method: for each device, take all gps_logs, extract consecutive track segments near the line as effective samples (within a 100m corridor, gaps under 5 minutes, at least 4 points per trip), compute the shortest distance from each point to the standard polyline (point-to-line, no time alignment), aggregate mean / p50 / p95 / max and within-15/25/40m ratios, then grade with QualityGrade.';

  @override
  String get gpsQualityLineCalcNoteShort =>
      'Effective samples = consecutive track segments near the line (100m corridor, gaps under 5 min, at least 4 points per trip)';

  @override
  String gpsQualityLineLaunch(int n) {
    return 'Launch Check ($n devices)';
  }

  @override
  String gpsQualityLineLaunchDone(int n) {
    return 'Line check launched for $n devices';
  }

  @override
  String get gpsQualityCheckSummary => 'Check Summary';

  @override
  String get gpsQualityCheckSummaryHint =>
      'Click View Report to open the report of that type';

  @override
  String get gpsQualitySummaryLatest => 'Latest Check';

  @override
  String get gpsQualitySummaryGrade => 'Grade';

  @override
  String get gpsQualitySummaryKeyMetric => 'Key Metric';

  @override
  String get gpsQualitySummaryNoData => 'None for this device';

  @override
  String get gpsQualityViewReport => 'View Report';

  @override
  String get gpsQualityLineSamples => 'Samples';

  @override
  String get gpsQualityLineTripCount => 'Trips';

  @override
  String get gpsQualityLineMeanDeviation => 'Mean Deviation';

  @override
  String get gpsQualityLineMaxDeviation => 'Max Deviation';

  @override
  String get gpsQualityLineWithin15m => '≤15m Ratio';

  @override
  String get gpsQualityLineWithin25m => '≤25m Ratio';

  @override
  String get gpsQualityLineWithin40m => '≤40m Ratio';

  @override
  String get gpsQualityLineMapStandard => 'Standard Track';

  @override
  String get gpsQualityLineMapDevice => 'Device Track';

  @override
  String get gpsQualityLineMapMax => 'Max Deviation Point';

  @override
  String get gpsQualityLineDeviationTable => 'Per-point Deviations';

  @override
  String get gpsQualityLineColTime => 'Reported At';

  @override
  String get gpsQualityLineColSegment => 'Nearest Segment';

  @override
  String get gpsQualityLineColDeviation => 'Shortest Distance';

  @override
  String get gpsQualityLineGotoComparison =>
      'For cross-device comparison, go to the Quality Comparison tab.';

  @override
  String get gpsQualityLineComparison => 'Line Check Comparison';

  @override
  String get gpsQualityLineExportCsv => 'Export CSV';

  @override
  String get gpsQualityLineSelectTrackPrompt =>
      'Select a standard track to compare';

  @override
  String get gpsQualityLineComparisonEmpty =>
      'No line check data under these conditions';

  @override
  String get gpsQualityLineComparisonEmptyHint =>
      'No line checks have been created for this track yet. Create one to see device comparison.';

  @override
  String get gpsQualityLineRefresh => 'Refresh';

  @override
  String gpsQualityLineRefreshDone(int n) {
    return 'Refreshed: $n devices re-checked';
  }

  @override
  String get telemetryImportTitle => 'Telemetry Import';

  @override
  String get telemetryImportStepUpload => 'Upload File';

  @override
  String get telemetryImportStepPreview => 'Parse Preview';

  @override
  String get telemetryImportStepResult => 'Import Result';

  @override
  String get telemetryImportUploadTitle =>
      'Select a device history data file exported from the blade platform';

  @override
  String get telemetryImportUploadHint =>
      'Supports .xlsx, up to 5000 rows per file; the file name must start with the device DevEUI, e.g. 0095690600028577-history.xlsx';

  @override
  String get telemetryImportPickFile => 'Choose File';

  @override
  String get telemetryImportRePickFile => 'Choose Another';

  @override
  String get telemetryImportFormatTitle =>
      'File format requirements (blade platform Device Data export, 6 columns)';

  @override
  String get telemetryImportRequired => 'Required';

  @override
  String get telemetryImportOptional => 'Optional';

  @override
  String get telemetryImportColDataType => 'Data Type';

  @override
  String get telemetryImportColDataTypeNote =>
      'Only uplink rows are imported; downlink rows are skipped automatically';

  @override
  String get telemetryImportColFrameCounter => 'Frame Counter';

  @override
  String get telemetryImportColFrameCounterNote =>
      'Device frame sequence number, aids ordering and troubleshooting';

  @override
  String get telemetryImportColData => 'Payload';

  @override
  String get telemetryImportColDataNote =>
      'Raw frame hex (space-separated), e.g. 68 6B 74 00 BC 01 04 …';

  @override
  String get telemetryImportColRssi => 'RSSI';

  @override
  String get telemetryImportColRssiNote =>
      'Signal strength, stored in telemetry records';

  @override
  String get telemetryImportColSnr => 'SNR';

  @override
  String get telemetryImportColSnrNote =>
      'Signal-to-noise ratio, stored in telemetry records';

  @override
  String get telemetryImportColCreateTime => 'Created At';

  @override
  String get telemetryImportColCreateTimeNote =>
      'Platform receive time, stored as the raw UTC value without timezone conversion';

  @override
  String get telemetryImportDecodeNote =>
      'Decoding: HKT cattle/sheep trackers are supported (68 6B 74 header, firmware TLV protocol: battery / coordinates / period steps / 3-axis acceleration / anti-tamper). Registration, ACK and other non-telemetry frames are skipped and counted; other device models are not supported yet (decoders will be extended per protocol docs).';

  @override
  String get telemetryImportRulesNote =>
      'Import rules: the device is matched by the DevEUI in the file name; unregistered devices fail the whole file so no orphan data is produced; records already existing at the same device timestamp are skipped (idempotent, safe to re-import); imported history triggers no alerts, does not move the live sync cursor, and is marked as manual import.';

  @override
  String get telemetryImportNextParse => 'Next: Parse';

  @override
  String get telemetryImportStatTotal => 'Total Rows';

  @override
  String get telemetryImportStatUplink => 'Uplink';

  @override
  String get telemetryImportStatDecodable => 'Decodable';

  @override
  String get telemetryImportStatImportable => 'To Import';

  @override
  String get telemetryImportStatDuplicate => 'Duplicates';

  @override
  String get telemetryImportStatSkipped => 'Skipped';

  @override
  String get telemetryImportDeviceMatched => '✓ Device matched';

  @override
  String get telemetryImportDeviceNotMatched => '✗ Device not matched';

  @override
  String get telemetryImportMetaCode => 'Device Code';

  @override
  String get telemetryImportMetaType => 'Type';

  @override
  String get telemetryImportMetaLivestock => 'Livestock';

  @override
  String get telemetryImportMetaFarm => 'Farm';

  @override
  String get telemetryImportFileBlocked => 'the whole file cannot be imported';

  @override
  String get telemetryImportPreviewTitle => 'Row Preview (first 8 rows)';

  @override
  String telemetryImportPreviewNote(int total) {
    return 'Showing the first 8 rows only; all $total rows have been parsed. Decoded fields: battery / coordinates (written to the GPS track) / period steps & 3-axis acceleration (written to telemetry records for health analytics).';
  }

  @override
  String get telemetryImportColTime => 'Time (UTC)';

  @override
  String get telemetryImportColBattery => 'Battery';

  @override
  String get telemetryImportColLatitude => 'Latitude';

  @override
  String get telemetryImportColLongitude => 'Longitude';

  @override
  String get telemetryImportColSteps => 'Steps';

  @override
  String get telemetryImportColStatus => 'Status';

  @override
  String get telemetryImportRowWillImport => 'To Import';

  @override
  String get telemetryImportRowDuplicate => 'Duplicate · Exists';

  @override
  String get telemetryImportRowSkipDownlink => 'Skipped · Downlink';

  @override
  String get telemetryImportRowSkipUnsupported => 'Skipped · Non-telemetry';

  @override
  String get telemetryImportRowInvalid => 'Error';

  @override
  String telemetryImportConfirmAction(int count) {
    return 'Import $count Rows';
  }

  @override
  String get telemetryImportConfirmDisabled =>
      'Device not matched; import unavailable';

  @override
  String telemetryImportDone(int telemetry, int gps) {
    return 'Import complete. $telemetry telemetry records written, including $gps GPS track points; duplicate and non-importable rows were skipped automatically. The source is marked as manual import — no alerts were triggered and the live sync cursor is untouched.';
  }

  @override
  String get telemetryImportResultDetailTitle => 'Device Import Details';

  @override
  String get telemetryImportResultTelemetry => 'Telemetry Records';

  @override
  String get telemetryImportResultGps => 'GPS Points';

  @override
  String get telemetryImportResultSuccess => 'Success';

  @override
  String get telemetryImportResultHint =>
      'You can replay this device\'s track by time in Map · Track History; steps and acceleration have joined the health analytics data pool and count toward activity statistics.';

  @override
  String get telemetryImportImportAnother => 'Import Another File';

  @override
  String telemetryImportErrorDeviceNotRegistered(Object devEui) {
    return 'Device not registered: $devEui';
  }

  @override
  String telemetryImportErrorDeviceNotActive(Object devEui) {
    return 'Device not active: $devEui';
  }

  @override
  String telemetryImportErrorUnsupportedDeviceType(Object deviceType) {
    return 'Unsupported device type: $deviceType';
  }

  @override
  String get telemetryImportErrorInvalidTime => 'Invalid time format';

  @override
  String get telemetryImportErrorInvalidHex => 'Failed to parse payload hex';

  @override
  String get datagenConsoleTitle => 'Simulation Control';

  @override
  String get datagenConsoleSubtitle => 'test · NORMAL baseline scenario';

  @override
  String get datagenConsoleRunning => 'Running';

  @override
  String get datagenConsoleStopped => 'Stopped';

  @override
  String get datagenConsoleTabStatus => 'Status';

  @override
  String get datagenConsoleTabDevices => 'Devices';

  @override
  String get datagenConsoleTabClear => 'Data Clearing';

  @override
  String get datagenConsoleTabOperations => 'Operations';

  @override
  String get datagenConsoleStatSelectedDevices => 'Selected Devices';

  @override
  String get datagenConsoleStatNextBatch => 'Next Batch';

  @override
  String get datagenConsoleStatTodayRows => 'Today\'s Data';

  @override
  String get datagenConsoleStatLastGenerated => 'Last Write';

  @override
  String get datagenConsoleConfigTitle => 'Current Rules';

  @override
  String get datagenConsoleConfigTracker => 'Tracker cadence';

  @override
  String get datagenConsoleConfigCapsule => 'Capsule cadence';

  @override
  String get datagenConsoleConfigFence => 'Fence excursion events';

  @override
  String get datagenConsoleConfigHealth => 'Health events';

  @override
  String get datagenConsoleConfigTrackerValue => '5 min';

  @override
  String get datagenConsoleConfigCapsuleValue => '15 min';

  @override
  String get datagenConsoleConfigFenceValue => '2% · 10-30 min';

  @override
  String get datagenConsoleConfigHealthValue =>
      '0.5% · fever 4-8 h · motility drop 8-12 h';

  @override
  String get datagenConsoleConfigEffective => 'Effective';

  @override
  String get datagenConsoleRulesFenceProbability =>
      'Fence excursion probability';

  @override
  String get datagenConsoleRulesFenceDuration => 'Fence excursion duration';

  @override
  String get datagenConsoleRulesHealthProbability => 'Health event probability';

  @override
  String get datagenConsoleRulesFever => 'Fever duration';

  @override
  String get datagenConsoleRulesMotility => 'Motility drop duration';

  @override
  String get datagenConsoleRulesUnitMinutes => 'min';

  @override
  String get datagenConsoleRulesUnitHours => 'h';

  @override
  String get datagenConsoleRulesUnitPercent => '%';

  @override
  String get datagenConsoleRulesSave => 'Save rules';

  @override
  String get datagenConsoleRulesReset => 'Reset defaults';

  @override
  String get datagenConsoleRulesNote =>
      'Rules are saved per farm and take effect on the next batch. A health event has a 50/50 chance of fever or motility drop.';

  @override
  String get datagenConsoleInvalidRules =>
      'Invalid rules. Check the allowed ranges.';

  @override
  String get datagenConsoleRuntimeOnline => 'Online';

  @override
  String get datagenConsoleRuntimeOffline => 'Offline';

  @override
  String get datagenConsoleRolePlatform => 'Platform Admin';

  @override
  String get datagenConsoleRoleB2b => 'B2B Admin';

  @override
  String get datagenConsoleSelectFarm => 'Farm';

  @override
  String get datagenConsoleTenant => 'Tenant';

  @override
  String get datagenConsoleDeviceType => 'Device Type';

  @override
  String get datagenConsoleAll => 'All';

  @override
  String get datagenConsoleTracker => 'Tracker';

  @override
  String get datagenConsoleCapsule => 'Capsule';

  @override
  String get datagenConsoleSearchHint => 'Search device / EUI / livestock';

  @override
  String get datagenConsoleColDevice => 'Device';

  @override
  String get datagenConsoleColType => 'Type';

  @override
  String get datagenConsoleColLivestock => 'Livestock';

  @override
  String get datagenConsoleColRuntime => 'Runtime';

  @override
  String get datagenConsoleColFrequency => 'Cadence';

  @override
  String get datagenConsoleColLastGenerated => 'Last Generated';

  @override
  String get datagenConsoleSaveRange => 'Save Range';

  @override
  String get datagenConsoleSelectFiltered => 'Select Filtered';

  @override
  String get datagenConsoleClearSelection => 'Clear Selection';

  @override
  String datagenConsoleSelectedCount(int count) {
    return '$count selected';
  }

  @override
  String get datagenConsoleClearData => 'Clear Simulation Data';

  @override
  String get datagenConsoleRange24h => 'Last 24 Hours';

  @override
  String get datagenConsoleRange7d => 'Last 7 Days';

  @override
  String get datagenConsoleRangeAll => 'All';

  @override
  String get datagenConsoleRangeCustom => 'Custom';

  @override
  String get datagenConsoleFrom => 'From';

  @override
  String get datagenConsoleTo => 'To';

  @override
  String get datagenConsolePreview => 'Preview';

  @override
  String get datagenConsoleDeletedTotal => 'Deleted rows';

  @override
  String get datagenConsoleUnattributableRows =>
      'Rows retained without source attribution';

  @override
  String get datagenConsoleCrossFarmLimit =>
      'Cleanup follows device history. If a device moved between farms, its simulated rows may be cleared from either historically assigned farm.';

  @override
  String get datagenConsoleRunningCannotClear =>
      'Stop simulation before clearing data.';

  @override
  String get datagenConsoleConfirmClearTitle => 'Clear Simulation Data';

  @override
  String get datagenConsoleConfirmClearWordHint => 'Type CLEAR to confirm';

  @override
  String get datagenConsoleConfirmClearAction => 'Clear Now';

  @override
  String get datagenConsoleOperationStart => 'Start simulation';

  @override
  String get datagenConsoleOperationStop => 'Stop simulation';

  @override
  String get datagenConsoleOperationUpdateDevices => 'Update device range';

  @override
  String get datagenConsoleOperationUpdateRules => 'Update simulation rules';

  @override
  String get datagenConsoleOperationClear => 'Clear simulation data';

  @override
  String get datagenConsoleColTime => 'Time';

  @override
  String get datagenConsoleColOperator => 'Operator';

  @override
  String get datagenConsoleNoOperations => 'No operations yet';

  @override
  String get datagenConsoleRefresh => 'Refresh';

  @override
  String get datagenConsoleNever => 'Never';

  @override
  String get datagenConsoleDevicesRequired =>
      'Select at least one device before starting.';

  @override
  String datagenConsoleClearDone(int count) {
    return 'Clearing complete. $count rows deleted.';
  }

  @override
  String get tbWizardTitle => 'Provision Device';

  @override
  String get tbWizardStepPreflight => 'Preflight';

  @override
  String get tbWizardStepConfirm => 'Confirm';

  @override
  String get tbWizardStepResult => 'Result';

  @override
  String get tbWizardEuiLabel => 'LoRa EUI';

  @override
  String get tbWizardPreflightAction => 'Check Device';

  @override
  String get tbWizardAmbiguousWarning =>
      'Multiple TB devices match case variants. Confirm the deviceId manually first.';

  @override
  String get tbWizardLivestockLabel => 'Install to livestock';

  @override
  String get tbWizardNoLivestock => 'Skip installation';

  @override
  String get tbWizardNoLivestockNote =>
      'Telemetry can be collected, but fence alerts and livestock health calculations will stay disabled.';

  @override
  String get tbWizardRecheck => 'Check again';

  @override
  String get tbWizardProvisionAction => 'Provision now';

  @override
  String get tbWizardNsProject => 'NS project';

  @override
  String get tbWizardTbDevice => 'TB device';

  @override
  String get tbWizardProfile => 'Device Profile';

  @override
  String get tbWizardLatestTelemetry => 'Latest telemetry';

  @override
  String get tbWizardMissing => 'Missing';

  @override
  String get tbWizardNoTelemetry => 'No telemetry';

  @override
  String get tbWizardStatus => 'Provisioning status';

  @override
  String get tbWizardStatusPendingNs => 'Waiting for NS';

  @override
  String get tbWizardStatusPendingTbDevice => 'Waiting for TB device';

  @override
  String get tbWizardStatusPendingTelemetry => 'Waiting for telemetry';

  @override
  String get tbWizardStatusReady => 'Ready to ingest';

  @override
  String get tbWizardStatusPendingInstallation =>
      'Ingest ready, installation pending';

  @override
  String get tbWizardStatusActive => 'Active';

  @override
  String tbWizardStatusUnknown(String status) {
    return 'Unknown status: $status';
  }

  @override
  String get tbWizardResultDevice => 'Device created';

  @override
  String get tbWizardResultBinding => 'TB binding';

  @override
  String get tbWizardResultActivation => 'Device activated';

  @override
  String get tbWizardResultInstallation => 'Installed to livestock';

  @override
  String get tbWizardResultFence => 'Fence calculation';

  @override
  String get tbWizardResultHealth => 'Health calculation';

  @override
  String get tbWizardInstalled => 'Installed';

  @override
  String get tbWizardSkipped => 'Not installed';

  @override
  String get tbWizardEnabled => 'Enabled';

  @override
  String get tbWizardDisabled => 'Disabled';

  @override
  String get tbWizardTriggerDone => 'An immediate TB pull was triggered.';

  @override
  String get tbWizardTriggerDisabled =>
      'The TB channel is disabled; no pull was triggered.';

  @override
  String get tbWizardTriggerBindingMissing =>
      'No RESOLVED binding was found; no pull was triggered.';

  @override
  String get tbWizardTriggerFailed =>
      'The immediate TB pull failed and will retry on schedule.';

  @override
  String tbWizardProvisionSuccess(String deviceCode) {
    return 'Device $deviceCode added successfully';
  }

  @override
  String get tbWizardDeviceExists =>
      'This device already exists. Resubmitting only refreshes the binding; no duplicate device is created.';

  @override
  String get tbWizardResultPending => 'Pending';

  @override
  String get tbWizardErrorGeneric =>
      'Operation failed. Try again later or contact an administrator.';

  @override
  String get tbWizardLivestockSearchHint => 'Search code or device';

  @override
  String get tbWizardFilterAll => 'All';

  @override
  String get tbWizardFilterHealth => 'Health';

  @override
  String get tbWizardFilterConditions => 'Filters';

  @override
  String get tbWizardFilterAllDevices => 'All devices';

  @override
  String get tbWizardFilterWithoutDevice => 'No device';

  @override
  String get tbWizardFilterWithDevice => 'Has device';

  @override
  String get tbWizardFilterHasLocation => 'Has location';

  @override
  String get tbWizardFilterNoLocation => 'No location';

  @override
  String tbWizardLivestockCount(int shown, int total) {
    return 'Showing $shown of $total';
  }

  @override
  String get tbWizardLivestockNoMatch =>
      'No livestock matches the search or filters.';

  @override
  String get tbWizardLocate => 'Locate';

  @override
  String tbWizardLocationTitle(String name) {
    return 'Locate: $name';
  }

  @override
  String get tbWizardErrorDuplicate =>
      'Device already exists. Do not add it again.';

  @override
  String get tbWizardErrorStateConflict =>
      'Device state conflict: if this device was deleted before, try again later or contact an administrator.';

  @override
  String get tbWizardSortCode => 'Code';

  @override
  String get tbWizardSortHealth => 'Health';

  @override
  String get tbWizardSortLocation => 'Location';

  @override
  String get tbWizardGenderUnknown => 'Unknown';

  @override
  String get tbWizardLocationUnknown => 'Unknown location';

  @override
  String tbWizardLivestockSubtitle(
    String breed,
    String health,
    String gender,
    int deviceCount,
    String location,
  ) {
    return '$breed · $health · $gender · $deviceCount devices · $location';
  }

  @override
  String tbWizardInstalledLivestockWarning(String livestockCode) {
    return 'This device is installed on livestock $livestockCode; uninstall it before selecting another target.';
  }

  @override
  String healthTipAssigned(int value) {
    return 'Score: $value / 100';
  }

  @override
  String healthTipBasis(String detail) {
    return 'Basis: $detail';
  }

  @override
  String healthBasisBattery(int percent) {
    return 'Battery at $percent%';
  }

  @override
  String healthBasisSignal(int rssi, String snr) {
    return 'RSSI $rssi dBm, SNR $snr';
  }

  @override
  String healthBasisSignalNoSnr(int rssi) {
    return 'RSSI $rssi dBm';
  }

  @override
  String healthBasisOnlineHoursAgo(int hours) {
    return 'Last online $hours h ago';
  }

  @override
  String get healthBasisOnlineWithinHour => 'Last online within 1 h';

  @override
  String get healthBasisTamperOk => 'Anti-disassembly not triggered';

  @override
  String get healthBasisTamperTriggered => 'Anti-disassembly triggered';

  @override
  String get healthBasisReportingFresh => 'Telemetry reported within 2 h';

  @override
  String get healthBasisReportingStale => 'No telemetry for over 2 h';

  @override
  String get healthBasisMissing => 'No raw reading';

  @override
  String get deploymentLicenseTitle => 'Deployment License';

  @override
  String get deploymentLicenseTenantLabel => 'Tenant';

  @override
  String get deploymentLicenseNoTenants => 'No tenants';

  @override
  String get deploymentLicenseEnrollmentTitle => 'Enrollment Information';

  @override
  String get deploymentLicenseEnrollmentDesc =>
      'Provide the information below together with the tenant details when requesting a license file from the vendor.';

  @override
  String get deploymentLicenseInstallationId => 'Installation ID';

  @override
  String get deploymentLicenseFingerprintHash => 'Fingerprint Hash';

  @override
  String get deploymentLicensePublicKeyId => 'Public Key ID';

  @override
  String get deploymentLicenseGeneratedAt => 'Enrolled At';

  @override
  String get deploymentLicenseCopied => 'Copied to clipboard';

  @override
  String get deploymentLicenseStatusTitle => 'Current License Status';

  @override
  String get deploymentLicenseStatusValid => 'Valid';

  @override
  String get deploymentLicenseStatusPendingActivation => 'Pending Activation';

  @override
  String get deploymentLicenseStatusExpired => 'Expired';

  @override
  String get deploymentLicenseStatusSuspended => 'Suspended';

  @override
  String get deploymentLicenseStatusUnknown => 'Unknown';

  @override
  String get deploymentLicenseExpiresAt => 'Expires At';

  @override
  String deploymentLicenseDaysRemaining(int days) {
    return '$days days remaining';
  }

  @override
  String deploymentLicenseDaysOverdue(int days) {
    return '$days days overdue';
  }

  @override
  String get deploymentLicenseIssuedAt => 'Issued At';

  @override
  String get deploymentLicenseAcceptedAt => 'Accepted At';

  @override
  String get deploymentLicenseLastValidatedAt => 'Last Validated At';

  @override
  String get deploymentLicenseLastResult => 'Last Validation Result';

  @override
  String get deploymentLicenseLastErrorCode => 'Last Error Code';

  @override
  String get deploymentLicenseMaxObservedAt => 'Max Observed At';

  @override
  String get deploymentLicenseProtectionReason => 'Protection Reason';

  @override
  String get deploymentLicenseLicenseId => 'License ID';

  @override
  String get deploymentLicenseLicenseType => 'License Type';

  @override
  String get deploymentLicenseEffectiveTier => 'Effective Tier';

  @override
  String get deploymentLicenseSubscriptionMapping => 'Subscription Mapping';

  @override
  String get deploymentLicenseSubscriptionStatus => 'Subscription Status';

  @override
  String get deploymentLicenseSubscriptionTrialEnds => 'Trial Ends At';

  @override
  String get deploymentLicenseRenewalGuidance =>
      'The license has expired or been suspended and system features are restricted. Contact the vendor to issue and import a new license file to restore service.';

  @override
  String get deploymentLicenseUploadTitle => 'Import License File';

  @override
  String get deploymentLicenseUploadDesc =>
      'Select the .sllicense text file issued by the vendor. Importing directly drives the tenant subscription — proceed with care.';

  @override
  String get deploymentLicensePickFile => 'Choose License File';

  @override
  String get deploymentLicenseUploadConfirmTitle => 'Confirm License Import';

  @override
  String deploymentLicenseUploadConfirmMessage(String fileName) {
    return 'About to import license file $fileName for this tenant. This operation affects the subscription state. Continue?';
  }

  @override
  String get deploymentLicenseUploadSuccess => 'License imported successfully';

  @override
  String get deploymentLicenseUploadFailed => 'License import failed';

  @override
  String get deploymentLicenseHostedTitle => 'Hosted Deployment';

  @override
  String get deploymentLicenseHostedNotice =>
      'This environment runs in hosted mode. Licenses and subscriptions are managed by the platform — no offline license file import is needed.';

  @override
  String get pilotLicenseGrantButton => 'Grant 365-Day Pilot License';

  @override
  String get pilotLicenseConfirmTitle => 'Confirm Pilot License';

  @override
  String get pilotLicenseConfirmMessage =>
      'This will grant a 365-day pilot license (PREMIUM trial) to the tenant. It can be upgraded to a paid subscription at any time before expiry. Continue?';

  @override
  String pilotLicenseGrantSuccess(String trialEndsAt) {
    return 'Pilot license granted. Trial ends at $trialEndsAt';
  }

  @override
  String get pilotLicenseGrantFailed => 'Failed to grant pilot license';

  @override
  String get pilotLicenseStateConflict =>
      'The current subscription state does not allow granting a pilot license';

  @override
  String get forcedChangeTitle => 'Set your new password';

  @override
  String get forcedChangeHint =>
      'You are still using the initial password. For your security, set your own password before using the rest of the system.';

  @override
  String get forcedChangeCurrent => 'Current password (initial password)';

  @override
  String get forcedChangeNew => 'New password';

  @override
  String get forcedChangeConfirm => 'Confirm new password';

  @override
  String get forcedChangeRequired => 'Please enter a password';

  @override
  String get forcedChangeSubmit => 'Save and continue';

  @override
  String get forcedChangeSuccess =>
      'Password changed. Please sign in with your new password';

  @override
  String get forcedChangeMismatch => 'The two new passwords do not match';

  @override
  String get errorPasswordWeak =>
      'New password must be at least 8 characters and include upper-case, lower-case, digits and special characters';

  @override
  String get errorSiteQuotaExceeded => 'Fence quota exceeded; cannot create';

  @override
  String get errorFenceInvalidField =>
      'Request contains a field that is not allowed';

  @override
  String get errorBoundaryZonesOutside =>
      'Shrinking the boundary would leave zones outside; rejected';

  @override
  String get errorFenceDeleteAlertsNotAllowed =>
      'Physical alert deletion is not allowed on three-level farms';

  @override
  String get loginCopyEnrollmentInfo =>
      'Copy registration info (send to vendor)';

  @override
  String get loginEnrollmentCopied =>
      'Registration info copied — send it to the vendor to obtain the license file';

  @override
  String get loginEnrollmentFailed =>
      'Could not fetch the registration info — try again later or contact the vendor';

  @override
  String get loginDownloadAppLabel => 'Mobile app:';

  @override
  String get loginDownloadAndroid => 'Android APK';

  @override
  String get loginDownloadIos => 'iOS IPA';

  @override
  String get qrScanTitle => 'Scan Device QR Code';

  @override
  String get qrScanHint =>
      'Align the device QR code or barcode within the frame';

  @override
  String get qrScanNotEui => 'This code does not contain a valid LoRa EUI';

  @override
  String get qrScanPermissionDenied =>
      'Camera permission was denied. Enable it in system settings and retry, or enter the EUI manually.';

  @override
  String get qrScanGenericError =>
      'Failed to start the camera. Retry, or enter the EUI manually.';

  @override
  String get qrScanManualEntry => 'Enter Manually';

  @override
  String get qrScanRetry => 'Retry';

  @override
  String get qrScanTorch => 'Flashlight';

  @override
  String get tbWizardScanEui => 'Scan to Fill';

  @override
  String get tbWizardBack => 'Back';

  @override
  String get tbWizardAnother => 'Provision Another';

  @override
  String get deviceProfileRuleTitle => 'Device Profile Rules';

  @override
  String get deviceProfileRuleHint =>
      'This list decides which TB device profiles the provisioning wizard accepts: devices whose profile is missing (or disabled) will show Waiting for TB device. Add mappings here when onboarding a new link — no release needed.';

  @override
  String deviceProfileRuleStat(int total, int enabled, int disabled) {
    return '$total rules · $enabled enabled · $disabled disabled';
  }

  @override
  String get deviceProfileRuleReload => 'Reload';

  @override
  String get deviceProfileRuleAdd => 'Add Rule';

  @override
  String get deviceProfileRuleEmpty =>
      'No rules yet — tap Add Rule to create one';

  @override
  String get deviceProfileRuleColName => 'Profile (TB)';

  @override
  String get deviceProfileRuleColType => 'Type';

  @override
  String get deviceProfileRuleColStatus => 'Status';

  @override
  String get deviceProfileRuleColRemark => 'Remark';

  @override
  String get deviceProfileRuleColUpdatedAt => 'Updated';

  @override
  String get deviceProfileRuleColActions => 'Actions';

  @override
  String get deviceProfileRuleSourceTb => 'TB';

  @override
  String get deviceProfileRuleSourceManual => 'Manual';

  @override
  String get deviceProfileRuleDisabledBadge => 'Disabled';

  @override
  String get deviceProfileRuleTypeEarTag => 'Ear Tag';

  @override
  String get deviceProfileRuleTypeTracker => 'Tracker';

  @override
  String get deviceProfileRuleTypeCapsule => 'Capsule';

  @override
  String get deviceProfileRuleEnabled => 'Enabled';

  @override
  String get deviceProfileRuleDisabled => 'Disabled';

  @override
  String get deviceProfileRuleToggleFailed => 'Toggle failed';

  @override
  String get deviceProfileRuleDeleted => 'Deleted';

  @override
  String get deviceProfileRuleDeleteTitle => 'Delete Device Profile Rule';

  @override
  String get deviceProfileRuleDeleteBody => 'Confirm deletion of ';

  @override
  String deviceProfileRuleDeleteWarn(String name) {
    return 'After deletion, devices on profile $name will fail provisioning with Waiting for TB device. Devices and telemetry on the ThingsBoard platform are not affected.';
  }

  @override
  String get deviceProfileRuleAddTitle => 'Add Device Profile Rule';

  @override
  String get deviceProfileRuleEditTitle => 'Edit Device Profile Rule';

  @override
  String get deviceProfileRuleFieldName => 'TB Device Profile';

  @override
  String get deviceProfileRulePickTb => 'Select a TB device profile';

  @override
  String get deviceProfileRuleManualInput => 'Or enter manually →';

  @override
  String get deviceProfileRuleManualHint => 'Enter the TB profile name';

  @override
  String get deviceProfileRuleUseTbList => '← Pick from TB list';

  @override
  String get deviceProfileRuleTbUnavailable =>
      'TB is unreachable; enter the profile name manually';

  @override
  String get deviceProfileRuleTagTaken => 'Added';

  @override
  String get deviceProfileRuleFieldDeviceType => 'Device Type';

  @override
  String get deviceProfileRuleTypeHelp =>
      'Determines device capabilities after provisioning (GPS / activity / health monitoring).';

  @override
  String get deviceProfileRuleEnabledHelp =>
      'Disabled rules fail provisioning (Waiting for TB device); re-enable any time.';

  @override
  String get deviceProfileRuleFieldRemark => 'Remark';

  @override
  String get deviceProfileRuleRemarkHint =>
      'Optional, e.g. legacy chain, kept for existing devices';

  @override
  String get deviceProfileRuleNameRequired => 'Profile name is required';

  @override
  String get deviceProfileRuleDuplicateLocal =>
      'A rule with this name already exists';

  @override
  String get gatewayListTitle => 'Gateway positions';

  @override
  String get gatewayLoadFailed => 'Failed to load gateways';

  @override
  String get gatewayEmptyHint =>
      'No gateway records for this farm yet. Gateways used by your devices will appear here once data is reported.';

  @override
  String get gatewayHintCard =>
      'Gateways are the reference points for communication distance. Bring your phone within 10 m of the gateway before marking.';

  @override
  String gatewaySectionUnmarked(int n) {
    return 'Unmarked gateways ($n)';
  }

  @override
  String gatewaySectionRegistered(int n) {
    return 'Registered gateways ($n)';
  }

  @override
  String get gatewayListFootnote =>
      'Listed from the farm devices\' actual links (last 90 days); no manual ID entry. Signal tiers use the 30-day average RSSI.';

  @override
  String get gatewayLastSeenUnknown => 'Last seen unknown';

  @override
  String get gatewayLastSeenNow => 'Last seen within a minute';

  @override
  String gatewayLastSeenMinutes(int n) {
    return 'Last seen $n min ago';
  }

  @override
  String gatewayLastSeenHours(int n) {
    return 'Last seen $n h ago';
  }

  @override
  String gatewayLastSeenDate(String d) {
    return 'Last seen $d';
  }

  @override
  String gatewayFrames30d(int n) {
    return '$n frames in 30 days';
  }

  @override
  String gatewayMarkedBy(String t) {
    return 'Registered · marked $t';
  }

  @override
  String get linkTierStable => 'Stable';

  @override
  String get linkTierWeak => 'Weak';

  @override
  String get linkTierEdge => 'Edge';

  @override
  String get linkTierUnknown => 'Unknown';

  @override
  String get gatewayRemarkAction => 'Re-mark';

  @override
  String get gatewayMarkAction => 'Mark';

  @override
  String gatewayMarkTitle(String id) {
    return 'Mark gateway $id';
  }

  @override
  String get gatewayLocPermDenied =>
      'Location permission denied. Enable it in system settings.';

  @override
  String get gatewayAccuracyTooLow =>
      'Accuracy too low. Move to an open area and retry.';

  @override
  String get gatewayOverwriteTitle => 'Gateway already has a position';

  @override
  String gatewayOverwriteBody(String t) {
    return 'Previously marked $t. Positions are globally unique — overwriting changes distance calculations for all farms.';
  }

  @override
  String get gatewayOverwriteConfirm => 'Overwrite';

  @override
  String get gatewayMarkOverwrittenDone => 'Position overwritten';

  @override
  String get gatewayMarkDone => 'Gateway position registered';

  @override
  String gatewayAccuracyReady(String m) {
    return 'GPS ready · accuracy ±$m m';
  }

  @override
  String get gatewayLocating => 'Locating…';

  @override
  String get gatewayLat => 'Latitude';

  @override
  String get gatewayLng => 'Longitude';

  @override
  String get gatewayMarkSubmit => 'Mark this position';

  @override
  String get gatewayOverwriteSubmit => 'Overwrite and mark';

  @override
  String get gatewayMarkFootnote =>
      'Uses your current fix; drag the pin to fine-tune. Retry in an open area if accuracy exceeds ±50 m.';

  @override
  String get gatewayMineEntryDesc => 'Register gateway positions for distance';

  @override
  String get gatewayDistanceTitle => 'Communication distance';

  @override
  String get gatewayDistanceUnknown => 'Unknown (no fix)';

  @override
  String get gatewayDistanceUnknownHint =>
      'No GPS fix on this device. Signal tier is shown as a reference.';

  @override
  String get gatewayNearestTag => 'Nearest';

  @override
  String gatewayMeters(int n) {
    return '$n m';
  }

  @override
  String gatewayMedianSub(int n) {
    return '30-day median $n m';
  }

  @override
  String get gatewayInferredTag => 'Inferred';

  @override
  String gatewayInferredRange(int a, int b) {
    return '~$a–$b m';
  }

  @override
  String get gatewayAdminTitle => 'Gateway reconciliation';

  @override
  String get gatewayAdminRegistered => 'Registered';

  @override
  String get gatewayAdminUnmarked => 'Unmarked';

  @override
  String get gatewayAdminMarkRate => 'Mark rate';

  @override
  String gatewayAdminUnmarkedList(int n) {
    return 'Unmarked gateways ($n)';
  }

  @override
  String gatewayAdminRegisteredList(int n) {
    return 'Registered gateways ($n)';
  }

  @override
  String gatewayAdminMarkedBy(String u, String s) {
    return 'Marked by $u · via $s';
  }

  @override
  String get gatewayAdminFootnote =>
      'Scope: non-blank gateway_ids seen in telemetry over the last 90 days (simulator excluded), diffed against the registry. Read-only.';

  @override
  String get commonSubmitting => 'Submitting…';

  @override
  String get gatewayLocUnavailable =>
      'Browser location unavailable — drag the pin on the map to pick a position';

  @override
  String get coverageTitle => 'Coverage diagnostics';

  @override
  String get coverageMineEntryDesc => 'Heat map & gateway relocation advice';

  @override
  String coverageAccumulating(int n) {
    return 'Accumulating data: $n of the 30-day window collected. Diagnostics and advice unlock after 30 days of real device traffic.';
  }

  @override
  String coverageWindowFrames(int n) {
    return 'Last 30 days · $n frames';
  }

  @override
  String get coverageStatStable => 'Stable';

  @override
  String get coverageStatWeak => 'Weak';

  @override
  String get coverageStatEdge => 'Edge';

  @override
  String get coverageLegendGood => 'Good signal';

  @override
  String get coverageLegendPoor => 'Poor signal';

  @override
  String get coverageLegendNoData => 'No data';

  @override
  String get coverageAdviceTitle => 'Advice (directional · 100 m level)';

  @override
  String get coverageAdviceNone =>
      'Coverage is good — no gateway change needed';

  @override
  String get coverageAdviceAddGateway => 'Consider adding a gateway';

  @override
  String coverageAdviceMoveAntenna(String dir) {
    return 'Weak area concentrated $dir: raise antenna or relocate toward it';
  }

  @override
  String get coverageAdviceAtCluster => 'Weak-coverage activity area';

  @override
  String get coverageAdviceWeakDirection => 'Direction concentrated';

  @override
  String coverageAdviceCoord(String lat, String lng) {
    return 'Suggested spot: $lat, $lng';
  }

  @override
  String coverageAdviceExpected(int before, int after) {
    return 'Expected edge-frame share $before% → $after%';
  }

  @override
  String coverageAdviceCaliber(String gain) {
    return 'Path-loss model (RSSI gain ~$gain dB) · directional reference only, 100 m level';
  }

  @override
  String get coverageFootnote =>
      'Heat map aggregates real reported frames over the last 30 days on a 100 m grid. Animal-body RSSI fluctuates ±10 dB — treat advice as directional guidance only.';

  @override
  String gatewayFollowLive(Object m) {
    return 'Following phone GPS · accuracy ±$m m (drag map to fine-tune)';
  }

  @override
  String get gatewayFollowManual => 'Manual mode';

  @override
  String get overviewSectionStatus => 'Ranch Status';

  @override
  String get overviewSectionAlerts => 'Alerts';

  @override
  String get overviewSectionHealth => 'Health';

  @override
  String get ranchSceneFeverMgmt => 'Fever';

  @override
  String get ranchSceneDigestiveMgmt => 'Digestive';

  @override
  String get ranchSceneEstrusMgmt => 'Estrus';

  @override
  String get ranchSceneEpidemic => 'Epidemic';

  @override
  String get aiObserveTitle => 'AI Health Watch';

  @override
  String get aiBandCalm => 'Calm';

  @override
  String get aiBandWatch => 'Watch';

  @override
  String get aiBandAlarm => 'Alarm';

  @override
  String get reconcileSceneAbnormal => 'Scene abnormal';

  @override
  String get reconcileHeadUnit => '';

  @override
  String get reconcileActiveTickets => 'open tickets';

  @override
  String get reconcileTicketUnit => '';

  @override
  String get reconcileOffBy => 'off by ';

  @override
  String get heroTitleCalm => 'All calm on the ranch';

  @override
  String get heroTitleNeedsAttention => 'Ranch needs attention';

  @override
  String heroDatePattern(int m, int d, String w) {
    return '$w, $m/$d';
  }

  @override
  String get weekday0 => 'Sun';

  @override
  String get weekday1 => 'Mon';

  @override
  String get weekday2 => 'Tue';

  @override
  String get weekday3 => 'Wed';

  @override
  String get weekday4 => 'Thu';

  @override
  String get weekday5 => 'Fri';

  @override
  String get weekday6 => 'Sat';

  @override
  String heroSub(int healthy, int total) {
    return '$healthy/$total healthy';
  }

  @override
  String heroAttentionHealth(int count) {
    return '$count critical livestock';
  }

  @override
  String heroAttentionOutside(int count) {
    return '$count outside fence';
  }

  @override
  String heroAttentionAlerts(int count) {
    return '$count severe alerts';
  }

  @override
  String get ranchOutsideFenceTitle => 'Livestock outside fences';

  @override
  String get ranchOutsideFenceHint => 'Tap an animal for details';

  @override
  String get ranchOutsideFenceStatus => 'Outside all active fences';

  @override
  String get ranchOutsideFenceView => 'View fence status';

  @override
  String get ranchSevereAlertTitle => 'Severe alerts';

  @override
  String get ranchSevereAlertHint => 'Tap an alert for details';

  @override
  String get ranchSevereAlertCenter => 'View alert center';

  @override
  String get ranchCriticalLivestockTitle => 'Critical livestock';

  @override
  String get ranchCriticalLivestockHint => 'Tap an animal for details';

  @override
  String get ranchCriticalLivestockEmpty => 'No details available';

  @override
  String get ranchCriticalAlertHistory => 'View health alert history';

  @override
  String get heroRingLabel => 'healthy';

  @override
  String get heroChipHead => 'head';

  @override
  String get heroChipDevice => 'devices online';

  @override
  String get secNeedsAttention => 'Current alerts';

  @override
  String secNeedsAttentionTotal(int n) {
    return '$n in total · tap to view';
  }

  @override
  String get tileFence => 'Fence';

  @override
  String get tileHealth => 'Health';

  @override
  String get tileDevice => 'Devices';

  @override
  String get tileFenceSubClear => 'No breaches';

  @override
  String get tileHealthSubNone => 'No anomalies';

  @override
  String get tileDeviceNormal => 'normal';

  @override
  String get secHealthMgmt => 'Health Management';

  @override
  String get secHealthAll => 'All ›';

  @override
  String get pillSteady => 'Steady';

  @override
  String pillAbnormal(int n) {
    return '$n abnormal';
  }

  @override
  String pillHigh(int n) {
    return '$n high score';
  }

  @override
  String pillRate(String rate) {
    return '$rate%';
  }

  @override
  String sceneFeverFoot(int fever, int low) {
    return '$fever feverish · $low low-grade';
  }

  @override
  String sceneFeverFootOver(int n) {
    return ', $n over 6 hours';
  }

  @override
  String get sceneFeverCalm => 'All temperatures normal';

  @override
  String sceneDigestiveFoot(int n) {
    return '$n low rumination';
  }

  @override
  String get sceneDigestiveCalm => 'Rumination all in normal range';

  @override
  String sceneEstrusFoot(int n) {
    return '$n in breeding window';
  }

  @override
  String get sceneEstrusCalm => 'No high scores, good for patrol';

  @override
  String sceneEpidemicFootBelow(String rate) {
    return '7-day rate $rate%, below warning line';
  }

  @override
  String sceneEpidemicFootAbove(String rate) {
    return '7-day rate $rate%, above warning line';
  }

  @override
  String sceneEpidemicFootNoSource(String rate) {
    return '7-day rate $rate% · ';
  }

  @override
  String get sceneEpidemicFootNoSourceTag => 'no source marked';

  @override
  String aiSummaryWatching(int n) {
    return '$n under watch';
  }

  @override
  String get aiNotReady =>
      'AI watch not started yet; shows up automatically once ready';

  @override
  String get recHint => ' (tickets may be missing — patrol advised)';

  @override
  String get workbenchImmediate => 'Immediate';

  @override
  String get workbenchImmediateSub => 'Breach · epidemic · tamper';

  @override
  String get workbenchImmediateTileSub => 'Breach · tamper';

  @override
  String get workbenchField => 'Field check';

  @override
  String get workbenchFieldSub => 'Approach · battery · offline';

  @override
  String get workbenchFieldTileSub => 'Near · offline';

  @override
  String get workbenchObserve => 'Observe';

  @override
  String get workbenchObserveSub => 'AI watch · no ticket';

  @override
  String get workbenchObserveTileSub => 'AI · no ticket';

  @override
  String get workbenchResolved => 'Handled today';

  @override
  String get workbenchResolvedSub => 'Closed today';

  @override
  String get workbenchAllBuckets => 'All';

  @override
  String get workbenchAllAssets => 'All assets';

  @override
  String get workbenchLivestock => 'Livestock';

  @override
  String get workbenchHerd => 'Herd';

  @override
  String get workbenchFence => 'Fence';

  @override
  String get workbenchDevice => 'Device';

  @override
  String get workbenchContextOverview => 'Overview: ranch state';

  @override
  String get workbenchContextFence => 'Fence: spatial assets';

  @override
  String get workbenchContextAlert => 'Alerts: unified action';

  @override
  String workbenchViewAll(int count) {
    return 'View all $count';
  }

  @override
  String get workbenchLoadMore => 'Load more';

  @override
  String workbenchShownOf(int shown, int total) {
    return 'Showing $shown / $total';
  }

  @override
  String get workbenchNextStep => 'Next step';

  @override
  String get workbenchNow => 'Now';

  @override
  String get workbenchKeyMetrics => 'Key metrics';

  @override
  String get workbenchEvidence => 'Evidence';

  @override
  String get workbenchLifecycle => 'Lifecycle';

  @override
  String get workbenchAffected => 'Affected';

  @override
  String get workbenchSeverity => 'Severity';

  @override
  String get workbenchFirstReport => 'First report';

  @override
  String get workbenchAiBand => 'AI verdict';

  @override
  String get workbenchAiScore => 'Technical score';

  @override
  String get workbenchEvidenceCount => 'Evidence';

  @override
  String get workbenchUnread => 'Unread';

  @override
  String get workbenchRecommendFence =>
      'Locate the fence and affected livestock first';

  @override
  String get workbenchRecommendLivestock =>
      'Review the episode and key metrics first';

  @override
  String get workbenchRecommendDevice => 'Check fitment and signal first';

  @override
  String get workbenchRecommendHerd =>
      'Confirm the herd abnormal distribution first';

  @override
  String get workbenchRecommendResolved =>
      'Confirm the result and follow-up observation';

  @override
  String get workbenchActionMap => 'Map';

  @override
  String get workbenchActionTrajectory => 'Track';

  @override
  String get workbenchActionMarkRead => 'Mark read';

  @override
  String get workbenchActionProcess => 'Handle';

  @override
  String get workbenchActionLivestock => 'Cattle';

  @override
  String get workbenchActionFence => 'Fence';

  @override
  String get workbenchActionDevice => 'Device';

  @override
  String get workbenchActionAi => 'AI evidence';

  @override
  String get workbenchTechnicalEvidence => 'Technical evidence folded';

  @override
  String get workbenchResolvedAt => 'Resolved at';

  @override
  String get workbenchProcessedToast => 'Alert handled';

  @override
  String get workbenchReadToast => 'Marked as read';

  @override
  String get workbenchEmpty => 'No alerts for this filter';

  @override
  String get workbenchEmptyHint => 'Try another bucket or asset range';

  @override
  String get workbenchAiRanking => 'Who needs attention';

  @override
  String get workbenchClose => 'Close';

  @override
  String get livestockSignalHealthNormal => 'Healthy';

  @override
  String get livestockSignalHealthWatch => 'Watch';

  @override
  String get livestockSignalHealthCritical => 'Critical';

  @override
  String get livestockSignalAiObserve => 'AI observe';

  @override
  String get livestockSignalAiAlert => 'AI alert';

  @override
  String get livestockSignalFenceApproach => 'Near fence';

  @override
  String get livestockSignalFenceBreach => 'Out of fence';

  @override
  String get livestockSignalPresenceReturnHome => 'Return home';

  @override
  String get livestockSignalDeviceOffline => 'Device offline';

  @override
  String get livestockSignalDeviceFault => 'Device fault';

  @override
  String livestockSignalMoreCount(int count) {
    return '+$count';
  }

  @override
  String get livestockMetricRumenTemperature => 'Rumen temp';

  @override
  String livestockMetricTemperatureValue(double value) {
    final intl.NumberFormat valueNumberFormat =
        intl.NumberFormat.decimalPattern(localeName);
    final String valueString = valueNumberFormat.format(value);

    return '$valueString°C';
  }

  @override
  String get livestockMetricRumenMotility => 'Motility';

  @override
  String livestockMetricMotilityValue(double value) {
    final intl.NumberFormat valueNumberFormat =
        intl.NumberFormat.decimalPattern(localeName);
    final String valueString = valueNumberFormat.format(value);

    return '$valueString contractions/min';
  }

  @override
  String get livestockMetricNoData => 'No data';

  @override
  String get livestockMetricDelayed => 'Delayed data';

  @override
  String get livestockMetricStale => 'Stale data';

  @override
  String get mapSignalNoPosition => 'No position';

  @override
  String mapSignalNoPositionLivestock(String codes) {
    return 'No position: $codes';
  }

  @override
  String get mapSignalDelayedPosition => 'Delayed position';

  @override
  String get mapSignalStalePosition => 'Stale position';

  @override
  String get signalSyncStale =>
      'Live signal sync is interrupted; recovering automatically';

  @override
  String get signalSyncRetry => 'Retry now';

  @override
  String get signalSyncForbidden =>
      'This account cannot access live signals for this farm; live positions and status are unavailable';

  @override
  String get signalSyncConnecting => 'Connecting to live signals…';

  @override
  String get epidemicNoSourceTitle => 'No suspected source marked';

  @override
  String get epidemicNoSourceBodyV2 =>
      'None confirmed diseased yet. Pick an animal from the fence tab and mark it suspected on its detail page; tracing and dispositions generate automatically.';

  @override
  String get epidemicGoPickLivestock => 'Pick a diseased animal';

  @override
  String get markDiseasedFromAlarm => 'from alert';

  @override
  String get alertsMarkAsSource => 'Mark as source';

  @override
  String get markDiseasedTitle => 'Mark suspected source';

  @override
  String get markDiseasedDiseaseLabel => 'Disease (single choice)';

  @override
  String get markDiseasedFootMouth => 'Suspected FMD';

  @override
  String get markDiseasedTuberculosis => 'Suspected bovine tuberculosis';

  @override
  String get markDiseasedBrucellosis => 'Suspected brucellosis';

  @override
  String get markDiseasedDiarrhea => 'Diarrheal disease';

  @override
  String get markDiseasedOther => 'Other';

  @override
  String get markDiseasedOtherHint => 'Enter disease name (required)';

  @override
  String get markDiseasedHint =>
      'Marking will immediately analyze this animal\'s contacts over the last 72 hours and generate tracing and disposition advice.';

  @override
  String get markDiseasedConfirm => 'Confirm mark';

  @override
  String markDiseasedDone(int contacts) {
    return 'Marked. Contact analysis finished ($contacts contacts)';
  }

  @override
  String get markDiseasedNoGps =>
      'Marked, but no GPS fixes in the last 72 hours; contact network is empty';

  @override
  String get markDiseasedFailedTryAgain => 'Marking failed, please retry';

  @override
  String get markDiseasedEntryButton => '🦠 Mark suspected diseased';

  @override
  String get unmarkDiseasedButton => 'Remove disease mark';

  @override
  String get viewWorkbenchButton => 'Open Epidemic Prevention';

  @override
  String markedSourceDuration(String duration) {
    return 'Marked $duration ago';
  }

  @override
  String markedSourceContacts(int count) {
    return '$count contacts · see the Epidemic Prevention workbench';
  }

  @override
  String get unmarkConfirmTitle => 'Remove disease mark?';

  @override
  String unmarkConfirmBody(String livestockCode) {
    return 'All unfinished dispositions with $livestockCode as their source will be cancelled too.';
  }

  @override
  String get unmarkKeep => 'Keep mark';

  @override
  String get unmarkConfirm => 'Confirm removal';

  @override
  String get unmarkDone => 'Disease mark removed';

  @override
  String get upsellTitle => 'Epidemic Prevention requires Premium';

  @override
  String get upsellBody =>
      'Marking suspected disease, contact tracing and four-tier disposition are Premium features (epidemic_alert).';

  @override
  String get upsellLater => 'Not now';

  @override
  String get upsellLearnMore => 'Learn about Premium';

  @override
  String durationMinutesShort(int minutes) {
    return '$minutes min';
  }

  @override
  String durationHoursShort(int hours) {
    return '$hours h';
  }

  @override
  String durationDaysShort(int days) {
    return '$days d';
  }

  @override
  String get fenceEditTargetMissing =>
      'This fence was deleted; the edit was discarded';

  @override
  String get epidemicPathRiskHint =>
      'Cumulative contact-event risk (0-100); only paths scoring 70+ are shown';

  @override
  String get epidemicPathSourceTag => 'source';

  @override
  String epidemicDispositionRegistered(
    String livestock,
    String action,
    String due,
  ) {
    return 'Registered \'$action\' for $livestock$due';
  }

  @override
  String epidemicDispositionExisting(Object action, Object livestock) {
    return '$livestock already has an active \'$action\' task';
  }

  @override
  String epidemicDispositionDone(Object action, Object livestock) {
    return '\'$action\' for $livestock is complete';
  }

  @override
  String epidemicDispositionCancelled(Object action, Object livestock) {
    return '\'$action\' for $livestock was cancelled';
  }

  @override
  String get epidemicDispositionRegisterFailed =>
      'Registration failed, please retry';

  @override
  String get epidemicCompleteAction => 'Done';

  @override
  String get epidemicCancelAction => 'Cancel';

  @override
  String epidemicCompleteConfirm(Object action, Object livestock) {
    return 'Mark the \'$action\' task for $livestock as completed?';
  }

  @override
  String epidemicCancelConfirm(Object action, Object livestock) {
    return 'Cancel the \'$action\' task for $livestock? You can register it again later.';
  }

  @override
  String get epidemicDispRegisteredTag => 'Registered';

  @override
  String epidemicDispositionDueBy(Object due) {
    return ', complete by $due';
  }

  @override
  String get epidemicDispCompletedTag => 'completed';

  @override
  String get epidemicDispCancelledTag => 'cancelled';

  @override
  String get healthPhysiologyTitle => 'Physiology Records';

  @override
  String healthPhysiologyStageLactating(int n) {
    return 'Lactating · day $n';
  }

  @override
  String get healthPhysiologyStageDry => 'Dry off';

  @override
  String get healthPhysiologyEventCalving => 'Calving';

  @override
  String get healthPhysiologyEventBreeding => 'Breeding';

  @override
  String get healthPhysiologyEventPregnancyCheck => 'Pregnancy check';

  @override
  String get healthPhysiologyEventDryOff => 'Dry-off';

  @override
  String get healthPhysiologyEventIllness => 'Illness onset';

  @override
  String get healthPhysiologyEventRecovery => 'Recovery';

  @override
  String get healthPhysiologyAddRecord => '+ Add record';

  @override
  String get healthPhysiologyEmptyTitle => 'No records yet';

  @override
  String get healthPhysiologyEmptyHint => 'Tap \"+ Add record\" to start';

  @override
  String get healthPhysiologyWindowActive => 'In window';

  @override
  String get healthPhysiologySourceManual => 'Manual entry';

  @override
  String healthPhysiologySourceDisposition(int refId) {
    return 'From epidemic disposition #$refId · in progress';
  }

  @override
  String get healthPhysiologySourceAlertConfirm => 'Alert confirmed';

  @override
  String get healthPhysiologyErrorTitle => '⚠️ Physiology records unavailable';

  @override
  String get healthPhysiologyErrorDesc =>
      'No data is lost — it will retry automatically once the service recovers.';

  @override
  String get healthPhysiologyRetry => 'Reload';

  @override
  String get healthPhysiologySheetTitle => 'New physiology record';

  @override
  String get healthPhysiologyOccurredDate => 'Date occurred';

  @override
  String get healthPhysiologyNoteHint => 'Note (optional, ≤500 chars)…';

  @override
  String get healthPhysiologyIllnessNote =>
      'Recording “Illness onset” has no end-date field — add a “Recovery” event later to close the window.';

  @override
  String get healthPhysiologySaveFailed =>
      'Save failed, please try again later';

  @override
  String get healthPhysiologyEditSheetTitle => 'Edit physiology record';

  @override
  String get healthPhysiologyDeleteTitle => 'Delete physiology record';

  @override
  String get healthPhysiologyDeleteConfirm =>
      'This cannot be undone. Delete this record?';

  @override
  String get healthPhysiologyDelete => 'Delete';

  @override
  String get healthDrinkingTitle => 'Drinking Behavior';

  @override
  String healthDrinkingTodayCount(int n) {
    return '$n today';
  }

  @override
  String get healthDrinkingTodayUnit => 'visits / today';

  @override
  String get healthDrinkingLastDrink => 'Last drink';

  @override
  String healthDrinkingMinutesAgo(int n) {
    return '$n min ago';
  }

  @override
  String healthDrinkingYesterdayAt(String time) {
    return 'yesterday $time';
  }

  @override
  String healthDrinkingPeerBaseline(String group, String n) {
    return '$group peer avg $n/day';
  }

  @override
  String healthDrinkingOwnBaseline(String m) {
    return 'own baseline $m/day';
  }

  @override
  String healthDrinkingPeerInsufficient(int minDays) {
    return 'Peer sample insufficient (needs ≥$minDays qualifying sample days)';
  }

  @override
  String get healthDrinkingPeerGroupLactating => 'cow';

  @override
  String get healthDrinkingPeerGroupDry => 'dry';

  @override
  String healthDrinkingFeverContext(String date, int n, int percent) {
    return '$date: $n visits with ~$percent% fever coverage — reduced drinking is expected during fever; fever data is excluded from anomaly detection and baselines';
  }

  @override
  String get healthDrinkingDayMon => 'Mon';

  @override
  String get healthDrinkingDayTue => 'Tue';

  @override
  String get healthDrinkingDayWed => 'Wed';

  @override
  String get healthDrinkingDayThu => 'Thu';

  @override
  String get healthDrinkingDayFri => 'Fri';

  @override
  String get healthDrinkingDaySat => 'Sat';

  @override
  String get healthDrinkingDaySun => 'Sun';

  @override
  String get healthDrinkingDayToday => 'Today';

  @override
  String get healthDrinkingWeekdayPrefix => '';

  @override
  String get healthDrinkingStateNoData => 'No drinking data yet';

  @override
  String get healthDrinkingNoDataDesc =>
      'This livestock has no rumen capsule bound; binding one establishes a baseline and starts statistics within ~24 hours';

  @override
  String get healthDrinkingNoDataChip => 'No RBC capsule bound';

  @override
  String get healthDrinkingStateBuilding => 'Building baseline';

  @override
  String healthDrinkingBuildingDesc(int n, int min) {
    return '$n day(s) collected so far — the detector needs ≥$min valid days to reliably separate drinking valleys from temperature noise';
  }

  @override
  String healthDrinkingBuildingChip(int n, int min) {
    return '$n / $min days';
  }

  @override
  String get healthDrinkingStateBackfill => 'Backfilling';

  @override
  String get healthDrinkingStateError =>
      'Drinking data temporarily unavailable';

  @override
  String get healthDrinkingErrorDesc =>
      'The detection service is unreachable — your data is not lost; today\'s statistics will be recalculated automatically once it recovers (usually within minutes).';

  @override
  String get healthDrinkingRetry => 'Retry';

  @override
  String get healthDrinkingDetailTitle => 'Drinking Behavior Detail';

  @override
  String get healthDrinkingTimeDistribution => 'Today\'s drinking timeline';

  @override
  String healthDrinkingTotalToday(int n) {
    return '$n total';
  }

  @override
  String healthDrinkingConcentration(int percent) {
    return '$percent% of drinks cluster after feeding/milking, consistent with this cow\'s routine';
  }

  @override
  String get healthDrinkingTempOverlay => '48h temp × drinking';

  @override
  String get healthDrinkingSegSelf => 'Self';

  @override
  String get healthDrinkingSegPeer => 'Peers';

  @override
  String get healthDrinkingHonestyNote =>
      'Auto-detected from rumen temperature with ~30 min delay. Some drinks may be missed in summer when water is near body temperature (detected events are reliable). Fever data is excluded from anomaly detection and baselines.';

  @override
  String get healthDrinkingTempUnavailable => 'No temperature data';

  @override
  String get healthDrinkingLegendTemp => 'Rumen temperature';

  @override
  String get healthDrinkingLegendValley => 'Drinking valley (dot = trough)';

  @override
  String get healthDrinkingLegendBaseline => 'Baseline';

  @override
  String get healthDrinkingLegendFever => 'Fever period +6h buffer';

  @override
  String get healthDrinkingLegendEvent => 'Drinking event (trough ≈ drink end)';

  @override
  String get healthDrinkingLegendZone => 'Feeding / milking window';

  @override
  String get healthDrinkingZoneFeed => 'After feeding';

  @override
  String get healthDrinkingZoneMilking => 'After milking';

  @override
  String get healthDrinkingZoneEvening => 'Evening peak';

  @override
  String healthDrinkingAxisHour(int h) {
    return '${h}h';
  }

  @override
  String get healthDrinkingPeerCompareTitle => 'Peer cow average comparison';

  @override
  String get healthDrinkingPeerCompareSelf => 'Own last 7 days';

  @override
  String get healthDrinkingPeerComparePeer => 'Peer average';

  @override
  String healthDrinkingPerDay(String v) {
    return '$v/day';
  }

  @override
  String healthDrinkingPendingGroupTitle(int n) {
    return 'To be marked ($n)';
  }

  @override
  String healthDrinkingEventListTitle(int n) {
    return 'Today\'s events ($n)';
  }

  @override
  String get healthDrinkingConfirm => 'Confirm';

  @override
  String get healthDrinkingReject => 'False';

  @override
  String get healthDrinkingLabelConfirmed => 'Confirmed';

  @override
  String get healthDrinkingLabelRejected => 'Rejected';

  @override
  String get healthDrinkingLabelUnlabeled => 'Unlabeled';

  @override
  String get healthDrinkingNeedsVerification => 'Verify';

  @override
  String get healthDrinkingSourceManual => 'Back-filled';

  @override
  String get healthDrinkingAddManual => '+ Back-fill missed';

  @override
  String get healthDrinkingNoEventsToday => 'No drinking events detected today';

  @override
  String get healthDrinkingSaveFailed => 'Save failed, please try again later';

  @override
  String get healthDrinkingManualSheetTitle => 'Back-fill drinking event';

  @override
  String get healthDrinkingManualTimeLabel => 'Time';

  @override
  String get healthDrinkingManualTimeHint => 'yyyy-MM-dd HH:mm (local time)';

  @override
  String get healthDrinkingManualTimeInvalid =>
      'Invalid time format, expected yyyy-MM-dd HH:mm';

  @override
  String get healthDrinkingManualTimeFuture => 'Time cannot be in the future';

  @override
  String get healthDrinkingManualNoteHint => 'Note (optional, ≤500 chars)…';

  @override
  String get healthDrinkingTierBadge => 'Premium+';

  @override
  String get healthDrinkingLockedMessage =>
      'Peer comparison (grouped by breed / stage) is a Premium feature';

  @override
  String get healthDrinkingUpgrade => 'Upgrade';

  @override
  String get healthDrinkingLayerFever => 'Fever marks ✓';

  @override
  String get healthDrinkingLayerDrinking => 'Drinking events ✓';

  @override
  String get healthDrinkingLayerBaseline => 'Baseline ✓';

  @override
  String get tenantCreateTitle => 'Create Tenant';

  @override
  String get tenantCreateNameLabel => 'Name *';

  @override
  String get tenantCreateNameHint => 'Enter tenant name';

  @override
  String get tenantCreateNameRequired => 'Name is required';

  @override
  String get tenantCreateContactNameLabel => 'Contact name';

  @override
  String get tenantCreateContactPhoneLabel => 'Contact phone';

  @override
  String get tenantCreateSubmit => 'Create';

  @override
  String get tenantCreateSuccess => 'Tenant created';

  @override
  String get tenantCreateFailed => 'Create failed:';

  @override
  String get tenantPilotCardTitle => 'Cloud Pilot License';

  @override
  String get tenantPilotCardDesc =>
      'Sets this tenant\'s subscription to TRIAL (full capability). Leaves at the platform campaign deadline by default; a per-tenant deadline can be specified.';

  @override
  String get tenantPilotGrantButton => 'Grant Pilot License';

  @override
  String get tenantPilotDialogTitle => 'Grant Cloud Pilot License';

  @override
  String get tenantPilotDialogDesc =>
      'Leave the deadline blank to use the platform default (campaign ends 2027-10-01 Kenya time); fill it in to end this tenant\'s trial at a specific instant.';

  @override
  String get tenantPilotDeadlineLabel => 'Deadline (optional, UTC)';

  @override
  String get tenantPilotDeadlineHint => 'e.g. 2027-09-30T21:00:00Z';

  @override
  String get tenantPilotDeadlineHelper =>
      'Kenya 2027-10-01 00:00 = 2027-09-30T21:00:00Z (UTC+3)';

  @override
  String get tenantPilotDeadlineInvalid =>
      'Invalid format, expect an ISO-8601 UTC instant';

  @override
  String get tenantPilotGrantSuccessPrefix => 'Pilot granted, expires at:';

  @override
  String get tenantPilotGrantFailedPrefix => 'Grant failed:';

  @override
  String get tenantTimezoneLabel => 'Timezone';

  @override
  String get tenantTimezoneHelper =>
      'Anchors time display and daily statistics for this tenant; blank = platform default';

  @override
  String get tenantPilotDeadlineNone =>
      'Pilot end: platform campaign date (tap to pick)';

  @override
  String tenantPilotDeadlineChosen(String date, String tz) {
    return 'Pilot end: $date ($tz local midnight)';
  }

  @override
  String get authEmailInvalid => '\"Invalid email format\"';

  @override
  String get deviceTransferCardTitle => 'Device handover';

  @override
  String get deviceTransferCardHint =>
      'Move a device EUI from another tenant into this one (platform-admin action, audited)';

  @override
  String get deviceTransferAction => 'Hand over device';

  @override
  String get deviceTransferTitle => 'Hand device over to this tenant';

  @override
  String get deviceTransferEuiLabel => 'LoRa EUI';

  @override
  String get deviceTransferLookup => 'Look up';

  @override
  String get deviceTransferCurrentOwner => 'Current tenant';

  @override
  String get deviceTransferActiveInstallationWarn =>
      'Device still has an active installation; unbind it before handover';

  @override
  String get deviceTransferAlreadyHere =>
      'Device already belongs to this tenant';

  @override
  String get deviceTransferNotFound => 'No device found for this EUI';

  @override
  String get deviceTransferConfirm => 'Confirm handover';

  @override
  String deviceTransferSuccess(String eui) {
    return 'Device $eui handed over to this tenant';
  }

  @override
  String get userCreatePasswordPolicyHint =>
      '8+ chars with upper/lower case, digit and symbol';

  @override
  String get userCreatePasswordInvalid =>
      'Password must be 8+ chars with upper case, lower case, digit and symbol';

  @override
  String get userCreateConfirmLabel => 'Confirm password';

  @override
  String get userCreateConfirmMismatch => 'Passwords do not match';

  @override
  String get superPickerTitle => 'Choose an identity to enter';

  @override
  String get superPickerSubtitle =>
      'Logged in. Choose the identity for this session';

  @override
  String get superPickerAuditNote =>
      'Pages and data scope match a real user of the chosen role; every action is audited.';

  @override
  String get superPickerRolePlatformAdmin => 'Platform admin';

  @override
  String get superPickerRoleB2bAdmin => 'Tenant admin';

  @override
  String get superPickerRoleOwner => 'Farm owner';

  @override
  String get superPickerRoleWorker => 'Worker';

  @override
  String get superPickerDescPlatformAdmin =>
      'Platform ops · tenant & user management · audit';

  @override
  String get superPickerDescB2bAdmin =>
      'B2B console · devices · members · subscriptions';

  @override
  String get superPickerDescOwner =>
      'Full farm features · herd · fences · alerts';

  @override
  String get superPickerDescWorker =>
      'Daily operations view · mostly read-only';

  @override
  String get superPickerScopePlatform => 'Platform-wide · no tenant';

  @override
  String get superPickerScopeTenant => 'Tenant required';

  @override
  String get superPickerLogout => 'Log out';

  @override
  String get superPickerBadge => 'Super admin';

  @override
  String get superTenantTitle => 'Select tenant';

  @override
  String get superTenantSearchHint => 'Search tenant name';

  @override
  String superTenantCount(int count) {
    return '$count tenants (deleted hidden)';
  }

  @override
  String get superTenantDisabledHint => 'Enterable for triage';

  @override
  String get superTenantTrialExpired => 'Trial expired';

  @override
  String get superTenantNotEnterable => 'Not enterable';

  @override
  String get superTenantPhaseTrial => 'Trial';

  @override
  String get superTenantPhaseBatch => 'Batch';

  @override
  String superTenantFarms(int count) {
    return '$count farms';
  }

  @override
  String get superConfirmTitle => 'Confirm entry identity';

  @override
  String superConfirmBody(String tenant, String role) {
    return 'You will enter as \"$tenant · $role\"; switch or exit anytime from the top banner.';
  }

  @override
  String get superConfirmAuditNote =>
      'Actions in this session are audited under that identity (with the super-admin marker).';

  @override
  String get superConfirmDisabledWarning =>
      'This tenant is disabled: data may be stale; recommended for support triage only.';

  @override
  String get superConfirmEnter => 'Enter';

  @override
  String get superConfirmEnterAnyway => 'Enter anyway';

  @override
  String get superActionCancel => 'Cancel';

  @override
  String get superTenantStatusActive => 'Active';

  @override
  String get superTenantStatusDisabled => 'Disabled';

  @override
  String get superBannerTag => 'Super-admin session';

  @override
  String superBannerActingAs(String tenant, String role) {
    return 'acting as $tenant · $role';
  }

  @override
  String superBannerActingAsPlatform(String role) {
    return 'acting as $role';
  }

  @override
  String get superBannerAuditSubtext => 'Actions in this session are audited';

  @override
  String get superBannerSwitch => 'Switch';

  @override
  String get superBannerExit => 'Exit';

  @override
  String get superBannerSwitchExpired =>
      'Passwordless switch expired — log in again after exiting';

  @override
  String get superSwitchTitle => 'Switch identity';

  @override
  String superSwitchCurrent(String value) {
    return 'Current: $value';
  }

  @override
  String get superSwitchRecent => 'Recently used';

  @override
  String get superSwitchMore => 'Choose another identity…';

  @override
  String get superSwitchMoreSub => 'Back to the full picker';

  @override
  String get superSwitchLogoutAll => 'Exit all identities and log out';

  @override
  String get superSwitchExpiryHint =>
      'Passwordless switching works within 60 minutes of login';

  @override
  String get superMineSwitchIdentity => 'Switch identity';

  @override
  String get subscriptionHealthTrialTitle => 'Cloud pilot licence active';

  @override
  String subscriptionHealthTrialBody(num days) {
    String _temp0 = intl.Intl.pluralLogic(
      days,
      locale: localeName,
      other: 'Pilot ends in $days days',
      one: 'Pilot ends in 1 day',
    );
    return '$_temp0; it then falls back to Basic — data access never stops.';
  }

  @override
  String get subscriptionHealthRenewalFailedTitle =>
      'Renewal charge failed · repay to restore';

  @override
  String get subscriptionHealthRenewalFailedBody =>
      'The last automatic charge failed. Repay to restore all benefits immediately.';

  @override
  String get subscriptionHealthSuspendedTitle => 'Subscription suspended';

  @override
  String get subscriptionHealthSuspendedBody =>
      'The subscription is suspended by the platform. Contact support to restore it.';

  @override
  String get subscriptionHealthCancelledTitle => 'Subscription cancelled';

  @override
  String get subscriptionHealthCancelledBody =>
      'The subscription is cancelled. Resubscribe anytime; you can still export all data within 30 days after expiry.';

  @override
  String get subscriptionHealthExpiredTitle =>
      'Subscription expired · Basic tier active';

  @override
  String get subscriptionHealthExpiredBody =>
      'Data access never stops: the query window fell back to 7 days and the export budget to 1000 calls/day. Renew to restore instantly.';

  @override
  String subscriptionHealthExpiringTitle(num days) {
    String _temp0 = intl.Intl.pluralLogic(
      days,
      locale: localeName,
      other: 'Subscription ends in $days days',
      one: 'Subscription ends in 1 day',
    );
    return '$_temp0';
  }

  @override
  String get subscriptionHealthExpiringBody =>
      'The data window will fall back after expiry — renew early to keep full history.';

  @override
  String get subscriptionHealthCtaRenew => 'Renew now';

  @override
  String get subscriptionHealthCtaRepay => 'Repay';

  @override
  String get subscriptionHealthCtaConvert => 'Switch to paid plan';

  @override
  String get subscriptionHealthCtaExport => 'Export my data';

  @override
  String get subscriptionExportTitle => 'Expiry data export right';

  @override
  String subscriptionExportBody(Object days) {
    return 'You may export the farm\'s full history once within 30 days after expiry (machine-readable). $days days left.';
  }

  @override
  String get subscriptionExportRequest => 'Request full export';

  @override
  String get subscriptionExportPending => 'Generating export package…';

  @override
  String get subscriptionExportDownload => 'Download package';

  @override
  String get subscriptionExportRetry => 'Regenerate';

  @override
  String get subscriptionHealthAdminTitle => 'Tenant subscription health';

  @override
  String get subscriptionHealthFilterAll => 'All';

  @override
  String get subscriptionHealthFilterExpiring => 'Expiring';

  @override
  String get subscriptionHealthFilterExpired => 'Expired';

  @override
  String get subscriptionHealthFilterRepayment => 'Repayment';

  @override
  String get subscriptionHealthFilterCancelled => 'Cancelled';

  @override
  String get subscriptionHealthFilterTrial => 'Trial';

  @override
  String get subscriptionHealthFilterSuspended => 'Suspended';

  @override
  String get subscriptionHealthFilterHealthy => 'Healthy';

  @override
  String get subscriptionHealthSearchHint => 'Search tenant name';

  @override
  String get subscriptionHealthLegendHealthy => 'Healthy (>14d)';

  @override
  String get subscriptionHealthLegendExpiring => 'Expiring (14/7/3)';

  @override
  String get subscriptionHealthLegendExpired => 'Expired · degraded';

  @override
  String get subscriptionHealthLegendRevivable => 'Revivable / trial';

  @override
  String subscriptionHealthSortNote(int total) {
    return '$total tenants · sorted by urgency (days-to-expiry asc → expired → repayment)';
  }

  @override
  String get subscriptionHealthSnooze => 'Remind me later';

  @override
  String get subscriptionHealthActionsHeader => 'Actions';

  @override
  String get subscriptionHealthActionConvertGuide => 'Guide conversion';

  @override
  String get subscriptionHealthActionSendReminder => 'Send renewal reminder';

  @override
  String get subscriptionHealthActionReminderDisabled =>
      'Outreach channel not connected';

  @override
  String get subscriptionHealthActionFollowRenewal => 'Follow up renewal';

  @override
  String get subscriptionHealthActionAssistRepay => 'Assist repayment';

  @override
  String get subscriptionHealthActionRestore => 'Restore service';

  @override
  String get subscriptionHealthConfirmRepayTitle => 'Confirm repayment?';

  @override
  String get subscriptionHealthConfirmRepayBody =>
      'Marks the repayment as received: the subscription reactivates and its period extends by one billing cycle.';

  @override
  String get subscriptionHealthConfirmRestoreTitle => 'Restore service?';

  @override
  String get subscriptionHealthConfirmRestoreBody =>
      'The tenant\'s subscription will be reactivated.';

  @override
  String get subscriptionHealthActionDone => 'Done';

  @override
  String get subscriptionHealthActionFailed => 'Action failed';

  @override
  String get subscriptionHealthSettingsTitle => 'Expiry threshold settings';

  @override
  String get subscriptionHealthSettingsWarnLabel => 'Expiry warn tier (days)';

  @override
  String get subscriptionHealthSettingsCautionLabel => 'Caution tier (days)';

  @override
  String get subscriptionHealthSettingsDangerLabel => 'Final tier (days)';

  @override
  String get subscriptionHealthSettingsSave => 'Save';

  @override
  String get subscriptionHealthSettingsSaved =>
      'Thresholds updated — verdicts take effect immediately';

  @override
  String get subscriptionHealthSettingsSaveFailed => 'Save failed';

  @override
  String get subscriptionHealthSettingsInvalidOrder =>
      'All three tiers must be positive and strictly decreasing (warn > caution > final)';

  @override
  String get subscriptionHealthSettingsLoadFailed =>
      'Failed to load thresholds';

  @override
  String get ranchSceneCalvingMgmt => 'Calving Alerts';

  @override
  String pillCalvingHigh(int n) {
    return '$n calving risk';
  }

  @override
  String get sceneCalvingCalm => 'No calving-risk animals';

  @override
  String sceneCalvingFoot(int n) {
    return '$n calving-risk animals, prep for assistance';
  }

  @override
  String get sceneTileLocked => 'Locked';

  @override
  String get sceneTileLockedFoot => 'Upgrade to unlock';

  @override
  String get sceneLockedTitle => 'Unlock Feature';

  @override
  String get calvingPredictionTitle => 'Calving Predictions';

  @override
  String get calvingNoData => 'No calving predictions yet';

  @override
  String get calvingRiskScore => 'Risk score';

  @override
  String get calvingWindow => 'Calving window';

  @override
  String get calvingPredictedAt => 'Assessed';

  @override
  String get estrusExplanationSectionTitle => 'Score Breakdown';

  @override
  String get estrusExplanationScaleTitle => 'Score Bands';

  @override
  String get estrusExplanationChannelActivity => 'Activity';

  @override
  String get estrusExplanationChannelTemperature => 'Temperature';

  @override
  String get estrusExplanationChannelDistance => 'Distance';

  @override
  String get estrusExplanationNotParticipated => 'Not participating';

  @override
  String estrusExplanationActivityRatioSentence(String ratio) {
    return 'Activity over the past 6 hours was about $ratio× this animal\'s own normal level';
  }

  @override
  String estrusExplanationBaselineLearned(String value, String date) {
    return 'Individual learned baseline $value℃ (computed $date)';
  }

  @override
  String estrusExplanationBaselineLearnedNoDate(String value) {
    return 'Individual learned baseline $value℃';
  }

  @override
  String estrusExplanationBaselineDefault(String value) {
    return 'Default baseline $value℃';
  }

  @override
  String get estrusExplanationBandNone => 'No estrus signs';

  @override
  String get estrusExplanationBandWatch => 'Keep watching';

  @override
  String get estrusExplanationBandAct => 'Breed within 12 hours';

  @override
  String estrusExplanationLastAssessed(String time) {
    return 'Last assessed: $time';
  }

  @override
  String get estrusExplanationHelpTitle => 'How to Read This Score';

  @override
  String get estrusExplanationHelpFactors =>
      'The total score is a weighted blend of three factors: activity tracks the rise in movement over normal, temperature the rise over its baseline, and distance the change in traveled distance.';

  @override
  String get estrusExplanationHelpBaseline =>
      'The comparison baseline is this animal\'s own level over the previous 3 days at the same time of day — not the herd average.';

  @override
  String get estrusExplanationHelpBands =>
      '0-50 no estrus signs, 50-70 keep watching, 70+ breed within 12 hours. A low score simply means no estrus signs right now — a normal negative result; the score updates as each telemetry frame arrives.';

  @override
  String get estrusExplanationCalibration =>
      'Scoring parameters: simulation defaults';

  @override
  String get alertEstrusFeedbackConfirmAction => 'Confirm estrus';

  @override
  String get alertEstrusFeedbackRejectAction => 'Not estrus';

  @override
  String get alertEstrusFeedbackConfirmTitle => 'Confirm estrus?';

  @override
  String get alertEstrusFeedbackConfirmBody =>
      'This records estrus for this animal and supports breeding management and estrus-detection calibration.';

  @override
  String get alertEstrusFeedbackRejectTitle => 'Not estrus?';

  @override
  String get alertEstrusFeedbackRejectBody =>
      'This marks the alert as a false positive and helps calibrate estrus-detection accuracy.';

  @override
  String get alertEstrusFeedbackDoneConfirmed => 'Estrus confirmed';

  @override
  String get alertEstrusFeedbackDoneRejected => 'Marked as not estrus';

  @override
  String get alertEstrusFeedbackDoneDuplicate =>
      'An identical verdict was already submitted';

  @override
  String get alertEstrusFeedbackFailed =>
      'Failed to submit feedback. Please try again later.';

  @override
  String get fenceTrackDraftWizardTitle => 'Generate from Device Track';

  @override
  String get fenceTrackDraftStepDevice => 'Select devices';

  @override
  String get fenceTrackDraftStepRange => 'Time Range';

  @override
  String get fenceTrackDraftStepPreview => 'Preview';

  @override
  String get fenceTrackDraftNextRange => 'Next: Time Range';

  @override
  String get fenceTrackDraftPrevStep => 'Back';

  @override
  String fenceTrackDraftSelectedSummary(int n, String m) {
    return '$n selected · est. $m merged points';
  }

  @override
  String fenceTrackDraftStaleFix(int n) {
    return '⚠ Last fix ${n}d ago';
  }

  @override
  String fenceTrackDraftFixMinutesAgo(int n) {
    return 'fix $n min ago';
  }

  @override
  String fenceTrackDraftFixHoursAgo(int n) {
    return 'fix $n h ago';
  }

  @override
  String fenceTrackDraftFixDaysAgo(int n) {
    return 'fix $n d ago';
  }

  @override
  String get fenceTrackDraftNeverLocated => 'no fix recorded';

  @override
  String get fenceTrackDraftEarTag => 'Ear tag';

  @override
  String get fenceTrackDraftPoints30d => '30-day points';

  @override
  String get fenceTrackDraftNoDevices =>
      'No active tracker devices in this farm';

  @override
  String get fenceTrackDraftSameLotHint =>
      'Pick trackers from the same grazing session; merging sessions may wrap two separate areas into one fence.';

  @override
  String get fenceTrackDraftQuotaExceeded =>
      'Fence quota reached. Upgrade the plan or remove idle fences.';

  @override
  String fenceTrackDraftRangeChipDays(int n) {
    return 'Last $n days';
  }

  @override
  String get fenceTrackDraftRangeStart => 'Start';

  @override
  String get fenceTrackDraftRangeEnd => 'End';

  @override
  String get fenceTrackDraftRangeHint =>
      'Range is capped at 30 days. Longer ranges scatter the activity area — prefer the latest full grazing cycle.';

  @override
  String get fenceTrackDraftRangeTooLong =>
      'Range too long — shorten it to within 30 days';

  @override
  String fenceTrackDraftSelectedDevicesTitle(int n) {
    return 'Selected devices ($n)';
  }

  @override
  String get fenceTrackDraftMetaDevices => 'Devices';

  @override
  String get fenceTrackDraftMetaEstimate => 'Estimate';

  @override
  String get fenceTrackDraftMetaTimeRange => 'Period';

  @override
  String fenceTrackDraftEstimateDesc(int days, String points) {
    return '~$points points in $days days; server samples down to ≤5,000 for transfer';
  }

  @override
  String get fenceTrackDraftGenerate => 'Generate Preview';

  @override
  String get fenceTrackDraftGenerating => 'Generating preview…';

  @override
  String get fenceTrackDraftConfirm => 'Load into Fence Form';

  @override
  String get fenceTrackDraftAdjust => 'Adjust conditions';

  @override
  String get fenceTrackDraftBackToAdjust => 'Back to Criteria';

  @override
  String get fenceTrackDraftStaleNotice =>
      'Conditions changed — please regenerate';

  @override
  String get fenceTrackDraftStatValid => 'Valid points';

  @override
  String get fenceTrackDraftStatTrimmed => 'Roaming trimmed';

  @override
  String get fenceTrackDraftStatVertices => 'Vertices';

  @override
  String get fenceTrackDraftStatArea => 'Area (ha)';

  @override
  String get fenceTrackDraftStatHull => 'Hull method';

  @override
  String get fenceTrackDraftStatRaw => 'Raw points';

  @override
  String get fenceTrackDraftStatAccuracyDropped => 'Accuracy filtered';

  @override
  String get fenceTrackDraftStatRoaming => 'Roaming trimmed';

  @override
  String get fenceTrackDraftStatRemaining => 'Remaining valid';

  @override
  String get fenceTrackDraftHullConcave => 'Concave';

  @override
  String get fenceTrackDraftHullConvex => 'Convex';

  @override
  String get fenceTrackHullConcaveSimplified => 'Concise hull';

  @override
  String get fenceTrackHullConcave => 'Detailed hull';

  @override
  String get fenceTrackHullConvex => 'Convex hull';

  @override
  String fenceTrackDraftAreaSqmFallback(int n) {
    return '~$n ㎡';
  }

  @override
  String get fenceTrackDraftLegendEnvelope => 'Draft envelope (unconfirmed)';

  @override
  String get fenceTrackDraftLegendTrackDots => 'Valid track points';

  @override
  String fenceTrackDraftLegendTrimmed(int n) {
    return 'Trimmed roaming points ×$n';
  }

  @override
  String get fenceTrackDraftPreviewSourceTitle =>
      'Source (saved with the fence)';

  @override
  String fenceTrackDraftSelectedOfTotal(int n, int total) {
    return '$n/$total selected';
  }

  @override
  String get fenceTrackDraftFailNoData => 'No track data in this period';

  @override
  String get fenceTrackDraftFailNoDataDesc =>
      'The selected devices reported no track points in this period. Extend the range or add devices and retry.';

  @override
  String get fenceTrackDraftFailTooFew =>
      'Too few valid track points (need ≥3 points and an area ≥25 ㎡)';

  @override
  String get fenceTrackDraftFailTooFewDesc =>
      'Too few valid points remain after cleaning to enclose an area.';

  @override
  String get fenceTrackDraftFailDegenerate =>
      'Activity area is nearly a line and cannot form a fence';

  @override
  String get fenceTrackDraftFailDegenerateDesc =>
      'The track is nearly collinear and the enclosed area is too small.';

  @override
  String get fenceTrackDraftFailSuggests =>
      'Suggestions: ① extend the time range ② add trackers from the same session ③ check for long-offline devices';

  @override
  String get fenceTrackDraftEntryTitle => 'From device tracks';

  @override
  String get fenceTrackDraftEntryDesc =>
      'Pick trackers and a time range; the draft is drawn from the animals\' actual grazing range';

  @override
  String get fenceTrackDraftNewTag => 'NEW';

  @override
  String get fenceTrackDraftOffline =>
      'You are offline. Generating a fence draft requires a network connection.';

  @override
  String fenceTrackDraftSuggestedName(String date) {
    return 'Track fence $date';
  }

  @override
  String get fenceTrackDraftSourceCardTitle => 'Generation source';

  @override
  String get fenceTrackDraftSourceMethod => 'Method';

  @override
  String get fenceTrackDraftMethodDeviceTrack => 'Generated from device tracks';

  @override
  String fenceTrackDraftSourceDeviceCount(int n) {
    return '$n devices';
  }

  @override
  String get fenceTrackDraftSourceTimeRange => 'Time range';

  @override
  String get fenceTrackDraftSourceGeneratedAt => 'Generated at';

  @override
  String get fenceTrackAdvancedTitle =>
      'Advanced parameters (usually no adjustment needed)';

  @override
  String get fenceTrackAdvRoaming => 'Trim farthest points';

  @override
  String get fenceTrackAdvCluster => 'Point cluster merge';

  @override
  String get fenceTrackAdvArea => 'Outline simplification';

  @override
  String get fenceTrackAdvRestore => 'Restore defaults';

  @override
  String get fenceTrackAdvNote =>
      'These apply to concave candidates only; convex hull is unaffected';

  @override
  String get mineFenceValidation => 'Fence validation';

  @override
  String get mineFenceValidationDesc =>
      'Pilot site setup, controlled validation and reports';

  @override
  String get mineFenceValidationInProgress => 'In progress';

  @override
  String get fenceValidationTitle => 'Fence validation';

  @override
  String get fenceValidationNew => 'New validation';

  @override
  String get fenceValidationContinue => 'Continue validation';

  @override
  String get fenceValidationEmptyTitle => 'No validation sessions yet';

  @override
  String get fenceValidationEmptyDesc =>
      'Pick a real fence to start your first pilot validation.';

  @override
  String get fenceValidationLoadFailed => 'Failed to load fence validation';

  @override
  String get fenceValidationRetry => 'Retry';

  @override
  String get fenceValidationDetectRate => 'Detection rate';

  @override
  String get fenceValidationP95Latency => 'P95 latency';

  @override
  String get fenceValidationUnalerted => 'Missed alerts';

  @override
  String get fenceValidationTimes => 'times';

  @override
  String get fenceValidationControlledRounds => 'Controlled rounds';

  @override
  String get fenceValidationValidEvents => 'valid events';

  @override
  String get fenceValidationStageReady => 'Ready';

  @override
  String get fenceValidationStageControlled => 'Controlled';

  @override
  String get fenceValidationStageNatural => 'Natural';

  @override
  String get fenceValidationStageReport => 'Report';

  @override
  String get fenceValidationHowTitle => 'Live session · what is next';

  @override
  String get fenceValidationHow1Title => 'Finish controlled validation';

  @override
  String fenceValidationHow1Desc(int remaining, int total) {
    return 'Complete $remaining more controlled exits to reach $total valid events.';
  }

  @override
  String get fenceValidationHow2Title => 'Enter natural observation';

  @override
  String get fenceValidationHow2Desc =>
      'After controlled validation passes, keep the fence and devices online for 72 hours of natural observation.';

  @override
  String get fenceValidationHow3Title => 'Generate the report';

  @override
  String get fenceValidationHow3Desc =>
      'After natural observation, review the 8 metrics and final conclusion.';

  @override
  String fenceValidationHistoryEvents(int valid, int min) {
    return 'Valid events $valid/$min';
  }

  @override
  String get fenceValidationAborted => 'Aborted';

  @override
  String get fenceValidationInsufficient => 'Insufficient sample';

  @override
  String get fenceValidationPassed => 'Passed';

  @override
  String get fenceValidationFailed => 'Failed';

  @override
  String get fenceValidationCompleted => 'Completed';

  @override
  String get fenceValidationStarted =>
      'Validation started — continue tracking controlled rounds';

  @override
  String fenceValidationStartSessionFailed(String error) {
    return 'Failed to start validation: $error';
  }

  @override
  String get fenceValidationNewTitle => 'New validation';

  @override
  String get fenceValidationStepSite => 'Site';

  @override
  String get fenceValidationStepParams => 'Params';

  @override
  String get fenceValidationStepReadiness => 'Readiness';

  @override
  String get fenceValidationSelectSiteTitle => 'Choose the validation site';

  @override
  String get fenceValidationSelectSiteHint =>
      'The site must be a real fence; a farm can have only one active validation session at a time.';

  @override
  String get fenceValidationExistingFence => 'Use an existing fence';

  @override
  String get fenceValidationExistingFenceDesc =>
      'Pick one of this farm\'s fences as the validation site';

  @override
  String get fenceValidationNewFence => 'Create a new fence';

  @override
  String get fenceValidationNewFenceDesc =>
      'Create the fence first, then come back and select it here';

  @override
  String get fenceValidationFenceListTitle => 'Farm fences';

  @override
  String get fenceValidationNoFence =>
      'No fence available yet. Create one first.';

  @override
  String get fenceValidationReloadFences => 'Refresh';

  @override
  String get fenceValidationFenceLabel => 'Fence';

  @override
  String get fenceValidationAreaLabel => 'Area';

  @override
  String get fenceValidationPerimeterLabel => 'Perimeter';

  @override
  String get fenceValidationBufferLabel => 'Buffer';

  @override
  String get fenceValidationModeLabel => 'Mode';

  @override
  String get fenceValidationModeStandard => 'Standard';

  @override
  String get fenceValidationSourceLabel => 'Site source';

  @override
  String get fenceValidationSourceExisting => 'Existing fence';

  @override
  String get fenceValidationIndependenceTip =>
      'The site must stay at least 50 m away from neighbouring fences to avoid structural misses skewing the conclusion.';

  @override
  String get fenceValidationParamsTitle => 'Thresholds';

  @override
  String get fenceValidationParamsHint =>
      'Pilot defaults; edits trigger a fresh readiness check.';

  @override
  String get fenceValidationAlertTimeout => 'Alert timeout';

  @override
  String get fenceValidationMinDetectRate => 'Detection target';

  @override
  String get fenceValidationMaxFalseAlarmRate => 'False-alarm cap';

  @override
  String get fenceValidationMaxFalseAlarmsPerDay => 'False alarms per day';

  @override
  String get fenceValidationMinControlledEvents => 'Min valid events';

  @override
  String get fenceValidationObservationHours => 'Natural observation';

  @override
  String get fenceValidationMaxLatency => 'Latency cap';

  @override
  String get fenceValidationEventUnit => 'events';

  @override
  String get fenceValidationParticipantsTitle => 'Participants';

  @override
  String get fenceValidationParticipantsHint =>
      'Select the animals participating in this validation (multi-select)';

  @override
  String get fenceValidationParticipantsEmpty =>
      'No livestock available for validation';

  @override
  String get fenceValidationNext => 'Next';

  @override
  String get fenceValidationPrev => 'Back';

  @override
  String get fenceValidationReadinessTitle => 'Pre-flight checks';

  @override
  String get fenceValidationReadinessHint =>
      'All 3 hard gates must pass; soft-gate failures may be force-started and are flagged in the report.';

  @override
  String get fenceValidationRecheck => 'Re-check';

  @override
  String get fenceValidationStart => 'Start validation';

  @override
  String get fenceValidationForceStart => 'Force start';

  @override
  String get fenceValidationHardGate => 'Hard gate';

  @override
  String get fenceValidationSoftGate => 'Soft gate';

  @override
  String get fenceValidationNotPassed => 'Not passed';

  @override
  String get fenceValidationGpsInsufficient => 'Insufficient samples';

  @override
  String get fenceValidationAllPassedBanner =>
      'All checks passed — ready to start';

  @override
  String fenceValidationHardBlockedBanner(int count) {
    return '$count hard gate(s) failed — cannot start yet';
  }

  @override
  String fenceValidationSoftForcedBanner(int count) {
    return '$count soft gate(s) failed — you may force start; the report will flag it';
  }

  @override
  String fenceValidationCheckFailed(String error) {
    return 'Check failed: $error';
  }

  @override
  String get fenceValidationBackfillNotice =>
      'Fence created? Re-select it after returning';

  @override
  String fenceValidationHistoryCount(int count) {
    return 'Past sessions ($count)';
  }

  @override
  String fenceValidationHistoryDetect(String value) {
    return 'Detect $value%';
  }

  @override
  String fenceValidationHistoryP95(String value) {
    return 'P95 ${value}s';
  }

  @override
  String fenceValidationHistoryFalseAlarm(String value) {
    return 'False $value%';
  }

  @override
  String get fenceValidationDetailTitle => 'Validation detail';

  @override
  String get fenceValidationProcessTab => 'Process';

  @override
  String get fenceValidationReportTab => 'Report';

  @override
  String fenceValidationRoundN(int round) {
    return 'Round $round';
  }

  @override
  String fenceValidationValidProgress(int valid, int min) {
    return 'Valid events $valid / $min';
  }

  @override
  String get fenceValidationEventStream => 'Event stream';

  @override
  String get fenceValidationToday => 'Today';

  @override
  String get fenceValidationExitTruth => 'Drove out';

  @override
  String get fenceValidationReturnTruth => 'Brought back';

  @override
  String get fenceValidationOutcomeHit => 'Detected';

  @override
  String get fenceValidationOutcomeMiss => 'No alert in time';

  @override
  String get fenceValidationOutcomeRecovered => 'Recovered';

  @override
  String get fenceValidationOutcomePending => 'Pairing';

  @override
  String get fenceValidationOutcomeVoid => 'Voided';

  @override
  String fenceValidationAlertTriggered(String time, String type) {
    return '$time fence breach alert → $type';
  }

  @override
  String fenceValidationNoAlertInWindow(int timeout) {
    return 'No alert within $timeout s → auto-marked as miss';
  }

  @override
  String fenceValidationRecoveredIn(int seconds) {
    return 'Alert auto-resolved → recovery $seconds s';
  }

  @override
  String fenceValidationLatency(int seconds) {
    return 'Latency $seconds s';
  }

  @override
  String get fenceValidationReviewTrajectory => 'Review trajectory ›';

  @override
  String get fenceValidationL3Title => 'Trajectory review';

  @override
  String get fenceValidationL3Desc =>
      'Classify this miss to separate telemetry gaps from algorithm misses.';

  @override
  String get fenceValidationL3DataGap => 'Data gap (DATA_GAP)';

  @override
  String get fenceValidationL3Algorithm => 'Algorithm miss (ALGORITHM)';

  @override
  String fenceValidationL3Saved(String verdict) {
    return 'Reviewed: $verdict';
  }

  @override
  String get fenceValidationCancel => 'Cancel';

  @override
  String get fenceValidationConfirm => 'Confirm';

  @override
  String get fenceValidationMapTitle => 'Trajectory';

  @override
  String get fenceValidationMapEmpty => 'No GPS trajectory for this round';

  @override
  String get fenceValidationMapInside => 'Inside';

  @override
  String get fenceValidationMapOutside => 'Outside';

  @override
  String get fenceValidationMapBuffer => '50 m buffer';

  @override
  String get fenceValidationDockExit => 'Drove out';

  @override
  String get fenceValidationDockExitHint => 'Record exit truth';

  @override
  String get fenceValidationDockReturn => 'Brought back';

  @override
  String get fenceValidationDockReturnHint => 'Record return truth';

  @override
  String get fenceValidationPickLivestock => 'Select animal';

  @override
  String get fenceValidationPickLivestockHint =>
      'Which animal does this event belong to?';

  @override
  String get fenceValidationEventRegistered => 'Event recorded';

  @override
  String fenceValidationEventFailed(String error) {
    return 'Failed to record: $error';
  }

  @override
  String get fenceValidationNoEvents => 'No events yet';

  @override
  String get fenceValidationNoEventsHint =>
      'Use the bottom buttons to record the first exit/return truth.';

  @override
  String get fenceValidationEnterNatural => 'Enter natural observation';

  @override
  String get fenceValidationEnterNaturalConfirm =>
      'Finish controlled validation and start 72 h natural observation?';

  @override
  String fenceValidationNaturalRoundHint(int valid, int min) {
    return 'Valid controlled exits: $valid of required $min.';
  }

  @override
  String get fenceValidationComplete => 'Complete validation';

  @override
  String get fenceValidationCompleteConfirm =>
      'Finish natural observation and generate the final report?';

  @override
  String get fenceValidationAbort => 'Abort session';

  @override
  String get fenceValidationAbortConfirm =>
      'Aborting removes this session from reports. Continue?';

  @override
  String fenceValidationActionFailed(String error) {
    return 'Action failed: $error';
  }

  @override
  String get fenceValidationConclusionTitle => 'Verdict';

  @override
  String fenceValidationFailedCount(int count) {
    return '$count failed metrics';
  }

  @override
  String get fenceValidationForcedBadge => 'Forced start';

  @override
  String fenceValidationControlledRoundsCount(int rounds) {
    return '$rounds controlled rounds';
  }

  @override
  String fenceValidationNaturalObserved(String hours) {
    return '$hours h natural observation';
  }

  @override
  String get fenceValidationInsufficientReasons =>
      'Insufficient sample reasons';

  @override
  String fenceValidationGapBelow(
    String label,
    String actual,
    String threshold,
    String diff,
  ) {
    return '$label $actual < $threshold (short by $diff)';
  }

  @override
  String fenceValidationGapAbove(
    String label,
    String actual,
    String threshold,
    String diff,
  ) {
    return '$label $actual > $threshold (over by $diff)';
  }

  @override
  String fenceValidationDeltaPoints(String value) {
    return '$value pts';
  }

  @override
  String get fenceValidationMetricMissRate => 'Miss rate';

  @override
  String get fenceValidationMetricFalseAlarmRate =>
      'Controlled false-alarm rate';

  @override
  String get fenceValidationMetricFalseAlarmsPerDay =>
      'Natural false alarms/day';

  @override
  String get fenceValidationMetricRecoveryRate => 'Recovery confirmation rate';

  @override
  String get fenceValidationMetricTypeAccuracy => 'Alert type accuracy';

  @override
  String get fenceValidationMetricDuplicateRate => 'Duplicate alert rate';

  @override
  String get fenceValidationUnitSeconds => 's';

  @override
  String get fenceValidationUnitPerDay => 'times/day';

  @override
  String fenceValidationThresholdGte(String value) {
    return 'Threshold ≥ $value';
  }

  @override
  String fenceValidationThresholdLte(String value) {
    return 'Threshold ≤ $value';
  }

  @override
  String get fenceValidationPairingTitle => 'Event pairing detail';

  @override
  String fenceValidationPairingRounds(int count) {
    return '$count rounds';
  }

  @override
  String get fenceValidationColTime => 'Time';

  @override
  String get fenceValidationColTruth => 'Truth';

  @override
  String get fenceValidationColResult => 'Result';

  @override
  String get fenceValidationColLatency => 'Latency';

  @override
  String get fenceValidationViewAll => 'View all';

  @override
  String get fenceValidationPairingEmpty => 'No paired events yet';

  @override
  String get fenceValidationL2Title => 'L2 review · natural-period alerts';

  @override
  String get fenceValidationL2Hint =>
      'Judge whether natural-period alerts are real to calibrate false alarms.';

  @override
  String get fenceValidationL2Empty => 'No natural-period alerts to review';

  @override
  String get fenceValidationVerdictTrue => 'True';

  @override
  String get fenceValidationVerdictFalse => 'False';

  @override
  String get fenceValidationVerdictUnsure => 'Unsure';

  @override
  String get fenceValidationReviewSaved => 'Review saved';

  @override
  String get fenceValidationExportCsv => 'Export CSV';

  @override
  String fenceValidationExportDone(String path) {
    return 'Exported to $path';
  }

  @override
  String fenceValidationExportFailed(String error) {
    return 'Export failed: $error';
  }

  @override
  String get fenceValidationCopySummary => 'Copy verdict summary';

  @override
  String get fenceValidationCopied => 'Verdict summary copied to clipboard';

  @override
  String get fenceValidationNoPrintHint =>
      'Printing is not available; copied the verdict text instead';

  @override
  String get fenceValidationReportEmpty => 'Report not ready';

  @override
  String get fenceValidationReportEmptyHint =>
      'The eight metrics and verdict appear after controlled validation and natural observation.';

  @override
  String fenceValidationDatagenExcluded(int count) {
    return 'Excluded $count simulated records';
  }

  @override
  String get fenceValidationFromSnapshot => 'From conclusion snapshot';

  @override
  String get fenceValidationNoReportFallback =>
      'Report failed to load; event recording is still available';

  @override
  String get fenceValidationDetailLoadFailed =>
      'Failed to load validation detail';

  @override
  String get fenceValidationCompareTitle => 'Report comparison';

  @override
  String get fenceValidationCompareA => 'Previous · A';

  @override
  String get fenceValidationCompareB => 'Current · B';

  @override
  String get fenceValidationCompareEmpty => 'At least two sessions are needed';

  @override
  String get fenceValidationCompareEmptyHint =>
      'After a second validation, compare verdicts and the eight metrics here.';

  @override
  String get fenceValidationCompareTableTitle => 'Metric changes';

  @override
  String get fenceValidationColMetric => 'Metric';

  @override
  String get fenceValidationColA => 'A previous';

  @override
  String get fenceValidationColB => 'B current';

  @override
  String get fenceValidationColDelta => 'Change';

  @override
  String fenceValidationCompareImproved(String delta, String gap) {
    return 'Detection $delta, $gap';
  }

  @override
  String fenceValidationCompareStillShort(String value) {
    return 'still ${value}pt short';
  }

  @override
  String get fenceValidationCompareReached => 'target reached';

  @override
  String fenceValidationCompareChanged(String from, String to) {
    return 'Verdict changed from $from to $to';
  }

  @override
  String get fenceValidationCompareCrossSite =>
      'The sessions are on different sites; comparison is indicative only';

  @override
  String get fenceValidationCompareContainsForced =>
      'One session was force-started';

  @override
  String get fenceValidationPickSession => 'Select session';

  @override
  String get fenceValidationCompareExportDone =>
      'Comparison copied to clipboard';

  @override
  String get fenceValidationCompareCurrent => 'Current only';

  @override
  String fenceValidationBadge(int round, int min) {
    return 'Validating · $round/$min';
  }

  @override
  String get fenceValidationGpsGood => 'GPS accuracy good';

  @override
  String get fenceValidationGpsFair => 'GPS accuracy fair';

  @override
  String get fenceValidationGpsUnknown => 'GPS accuracy to confirm';

  @override
  String get fenceValidationFenceHint =>
      'Controlled validation in progress · see Mine › Fence validation';

  @override
  String get fenceValidationInsufficientExits =>
      'Not enough valid controlled exits';

  @override
  String get fenceValidationInsufficientReturns => 'Not enough return events';

  @override
  String get fenceValidationInsufficientReview =>
      'Natural-period alert review coverage too low';

  @override
  String get fenceValidationInsufficientHits => 'Not enough detected events';

  @override
  String get fenceValidationCompareExport => 'Export comparison';

  @override
  String get fenceValidationSiteRequired => 'Select a validation site';

  @override
  String get fenceValidationParticipantsRequired =>
      'Select at least one animal';

  @override
  String get fenceValidationReadinessRequired =>
      'Run the readiness check first';

  @override
  String get fenceValidationReadinessBlocked =>
      'Hard gates failed — cannot start validation';

  @override
  String get fenceValidationParamInvalid =>
      'A parameter is out of the allowed range';

  @override
  String fenceValidationPendingSection(Object count) {
    return 'Not started ($count)';
  }

  @override
  String get fenceValidationPendingSubtitle =>
      'Readiness passed; controlled validation has not started';

  @override
  String get fenceValidationGuideTitle => 'Fence Validation · Guide';

  @override
  String get fenceValidationGuideHeroQuestion =>
      'This feature answers one question';

  @override
  String get fenceValidationGuideHeroIntro =>
      '“Are this fence\'s alerts accurate and fast enough?” Walk your cattle in and out of the fence a few times, and the system automatically compares what you did with what it reported — ending with a signable validation report.';

  @override
  String get fenceValidationGuideFlowSection => 'Four-stage flow';

  @override
  String get fenceValidationGuideFlowCaption => 'About 3–5 days in total';

  @override
  String get fenceValidationGuideStage1Name => 'Readiness';

  @override
  String get fenceValidationGuideStage2Name => 'Controlled';

  @override
  String get fenceValidationGuideStage3Name => 'Observation';

  @override
  String get fenceValidationGuideStage4Name => 'Report';

  @override
  String get fenceValidationGuideStageSection => 'What happens at each stage';

  @override
  String get fenceValidationGuideStage1Badge => 'Stage 1 · Setup';

  @override
  String get fenceValidationGuideStage1Title =>
      'Pick a fence + readiness check';

  @override
  String get fenceValidationGuideStage1You =>
      'Pick a real fence as the validation site (at least 50 m from other fences), tick the cattle taking part, and tap “Start check”.';

  @override
  String get fenceValidationGuideStage1Sys =>
      'Fence shape/area/isolation (hard gate — cannot start if failed); device online and GPS accuracy (soft hints — can force-start but the report will be flagged).';

  @override
  String get fenceValidationGuideStage2Badge =>
      'Stage 2 · Controlled validation';

  @override
  String get fenceValidationGuideStage2Title =>
      'Walk cattle in/out, register ground truth (core)';

  @override
  String get fenceValidationGuideStage2You =>
      'Three steps per round: ① drive the cattle out → tap “Drove out” → ② observe outside for ≥ 2 minutes (wait for the alert) → ③ drive them back and tap “Brought back”. At least 10 valid rounds are required.';

  @override
  String get fenceValidationGuideStage2Sys =>
      'Each “Drove out” opens a 90-second alert window: an escape alert inside the window = detected (green); none = auto-marked as missed (red, review via “View trajectory”); long-press to void a mistaken registration.';

  @override
  String get fenceValidationGuideStage2Notice =>
      'Do not start the next round while the previous alert is still active, or it will be misjudged as a miss.';

  @override
  String get fenceValidationGuideStage3Badge => 'Stage 3 · Natural observation';

  @override
  String get fenceValidationGuideStage3Title =>
      'Run 72 hours without interference';

  @override
  String get fenceValidationGuideStage3You =>
      'After 10 controlled rounds, tap ⋯ menu → “Enter natural observation” → then just graze normally; occasionally open the app to mark whether each natural alert is real or false (review).';

  @override
  String get fenceValidationGuideStage3Sys =>
      'Automatically records natural alerts over 72 hours and computes false alerts per day. When time is up, tap “Complete validation” for the report.';

  @override
  String get fenceValidationGuideStage4Badge => 'Stage 4 · Conclusion';

  @override
  String get fenceValidationGuideStage4Title =>
      'Read the report, sign and archive';

  @override
  String get fenceValidationGuideStage4Sys =>
      'Three conclusions (Pass / Fail / Insufficient sample) plus 8 metrics; export as CSV or compare with the last validation.';

  @override
  String get fenceValidationGuideLabelYou => 'You do';

  @override
  String get fenceValidationGuideLabelSysCheck => 'System checks';

  @override
  String get fenceValidationGuideLabelSysDo => 'System does';

  @override
  String get fenceValidationGuideLabelSysGive => 'System gives';

  @override
  String get fenceValidationGuideLabelNotice => 'Notice';

  @override
  String get fenceValidationGuideMetricSection => 'How to read the 8 metrics';

  @override
  String get fenceValidationGuideMetricCaption => 'Green = on target';

  @override
  String get fenceValidationGuideMetricDetectRateTh => '≥ 95%';

  @override
  String get fenceValidationGuideMetricDetectRateEx =>
      'Of every drive-out you registered, how many triggered an alert. The most important metric.';

  @override
  String get fenceValidationGuideMetricMissRateTh => '—';

  @override
  String get fenceValidationGuideMetricMissRateEx =>
      '100% − detection rate. Review each miss on the event (no signal or algorithm issue).';

  @override
  String get fenceValidationGuideMetricFalseAlarmRateTh => '≤ 5%';

  @override
  String get fenceValidationGuideMetricFalseAlarmRateEx =>
      'Share of alerts raised during controlled rounds when the cattle was outside without registration.';

  @override
  String get fenceValidationGuideMetricFalseAlarmsPerDayTh => '≤ 2/day';

  @override
  String get fenceValidationGuideMetricFalseAlarmsPerDayEx =>
      'Average number of false alerts per day during natural observation.';

  @override
  String get fenceValidationGuideMetricP95Th => '≤ 90s';

  @override
  String get fenceValidationGuideMetricP95Ex =>
      'From exit to alert, 95% of detections arrive within this time.';

  @override
  String get fenceValidationGuideMetricRecoveryRateTh => '≥ 90%';

  @override
  String get fenceValidationGuideMetricRecoveryRateEx =>
      'Whether alerts clear automatically after the cattle returns.';

  @override
  String get fenceValidationGuideMetricTypeAccuracyTh => '100%';

  @override
  String get fenceValidationGuideMetricTypeAccuracyEx =>
      'Whether the alert type is right (escape reports escape, approach reports approach).';

  @override
  String get fenceValidationGuideMetricDuplicateRateTh => '≤ 10%';

  @override
  String get fenceValidationGuideMetricDuplicateRateEx =>
      'Whether the same event spams repeated alerts.';

  @override
  String get fenceValidationGuideFaqSection => 'FAQ';

  @override
  String get fenceValidationGuideFaq1Q =>
      'Why was my round marked as a “miss”?';

  @override
  String get fenceValidationGuideFaq1A =>
      'Most common causes: starting the next round while the previous alert was still active, or observing outside for too short a time (<2 minutes). Tap “View trajectory” on the event to confirm where the cattle was.';

  @override
  String get fenceValidationGuideFaq2Q =>
      'I tapped “Drove out” by mistake — now what?';

  @override
  String get fenceValidationGuideFaq2A =>
      'Long-press the event in the stream → Void. Voided events are excluded from all metrics; register again.';

  @override
  String get fenceValidationGuideFaq3Q =>
      'Why is “Enter natural observation” greyed out?';

  @override
  String get fenceValidationGuideFaq3A =>
      'You still have fewer than 10 valid rounds. Keep doing controlled validation; it turns green once you have enough.';

  @override
  String get fenceValidationGuideFaq4Q => 'Can I give up halfway?';

  @override
  String get fenceValidationGuideFaq4A =>
      '⋯ menu → “Abort validation”. Aborted sessions go to the history list and don\'t affect future validations.';

  @override
  String get fenceValidationGuideDockButton => 'Back to list, start validation';

  @override
  String get fenceValidationGuideEmptyEntry => 'View guide';

  @override
  String get fenceValidationDockExitTip =>
      'Confirm the cattle has left the site — starts the 90-second alert window';

  @override
  String get fenceValidationDockReturnTip =>
      'Confirm the cattle is back on the site — used to verify alert clearance';

  @override
  String get livestockMovementTitle => 'Movement';

  @override
  String get livestockMovementSpeed => 'Current speed';

  @override
  String get livestockMovementTodayDistance => 'Today\'s distance';

  @override
  String get livestockMovementTodaySteps => 'Today\'s activity (steps)';

  @override
  String get livestockMovementStepsNote =>
      'Estimated by the device accelerometer; trend reference only';

  @override
  String livestockMovementAboveBaseline(int percent) {
    return '$percent% above its own 7-day average';
  }

  @override
  String livestockMovementBelowBaseline(int percent) {
    return '$percent% below its own 7-day average';
  }

  @override
  String get livestockMovementOnBaseline =>
      'In line with its own 7-day average';

  @override
  String get livestockMovementNoBaseline => 'No baseline yet';

  @override
  String get livestockMovementStateSuspended =>
      'Position under verification; fence alerts paused';

  @override
  String livestockMovementSpeedValue(String value) {
    return '$value km/h';
  }

  @override
  String livestockMovementKm(String value) {
    return '$value km';
  }

  @override
  String livestockMovementMeters(String value) {
    return '$value m';
  }

  @override
  String get livestockMovementNoData => 'No position records yet';

  @override
  String livestockMovementProfileLearned(int days) {
    return 'Judged against its own tracks ($days days learned)';
  }

  @override
  String livestockMovementProfileDefault(int days, int required) {
    return 'Species default threshold ($days/$required qualified days; own profile after $required)';
  }

  @override
  String livestockMovementThreshold(String value) {
    return 'Threshold $value m/s';
  }

  @override
  String get fencePhaseApproaching => 'Approaching';

  @override
  String get fencePhaseJustLeft => 'Just left';

  @override
  String get fencePhaseFar => 'Far away';

  @override
  String get fenceConfidenceOk => 'Confidence OK';

  @override
  String get fenceConfidenceMarginal => 'Marginal';

  @override
  String get fenceConfidenceLow => 'Low confidence';

  @override
  String get fenceQualityReported => 'Reported';

  @override
  String get fenceQualityHistorical => 'Historical';

  @override
  String get fenceQualityDefault => 'Uncalibrated';

  @override
  String alertFenceDistanceInside(String meters) {
    return '$meters m inside the boundary';
  }

  @override
  String alertFenceDistanceOutside(String meters) {
    return '$meters m outside';
  }

  @override
  String get alertFenceRebasedTag => 'Rebaselined';

  @override
  String get fenceSmallFenceApproachUnavailable =>
      'This fence is small (buffer D ≥ equivalent radius R): the approaching warning cannot be computed; just-left and far-away alerts are kept.';

  @override
  String get alertDetailConfidenceBasis => 'Confidence basis';

  @override
  String alertFencePhaseTitle(String phase, String fence) {
    return '$phase · $fence';
  }

  @override
  String get deviceQualityTitle => 'Positioning quality';

  @override
  String get deviceQualityE => 'Position error E (p95)';

  @override
  String get deviceQualityEP50 => 'Position error E (p50)';

  @override
  String get deviceQualityEStatic => 'Static error';

  @override
  String get deviceQualityConfidence => 'Device confidence';

  @override
  String get deviceQualitySource => 'Source';

  @override
  String get deviceQualitySamples => 'Rest samples';

  @override
  String get stationaryCandidatesTitle => 'Stationary confirmation';

  @override
  String get stationaryCandidatesEmpty => 'No stationary candidate windows';

  @override
  String get stationaryFeedbackSubmit => 'Submit confirmation';

  @override
  String get stationaryFeedbackYes => 'Yes';

  @override
  String get stationaryFeedbackNo => 'No';

  @override
  String get stationaryFeedbackUnsure => 'Unsure';

  @override
  String get stationaryFeedbackSubmitted => 'Stationary confirmation submitted';

  @override
  String stationaryCandidateWindow(
    String start,
    String end,
    String n,
    String spread,
  ) {
    return 'Window $start – $end · $n frames · spread $spread m';
  }

  @override
  String get deviceQualityUpdated => 'Last recompute';

  @override
  String get deviceQualityMissing =>
      'No positioning quality yet; it is generated by the daily roll';

  @override
  String get deviceQualityHigh => 'High';

  @override
  String get deviceQualityMedium => 'Medium';

  @override
  String get deviceQualityLow => 'Low';

  @override
  String get deviceQualityUncalibrated => 'Uncalibrated';

  @override
  String deviceQualityMeters(String value) {
    return '$value m';
  }

  @override
  String get sites => 'ACTIVE 名称唯一；停用可同名新建';

  @override
  String get fences =>
      'Boundary/Zone 共用；`status` 对应领域 `Fence.active`（ACTIVE=参与评估），`alert_on_exit`=是否发区域告警；唯一索引条件是 `fence_type=\'boundary\' AND status=\'ACTIVE\'`';

  @override
  String get livestock => '删除/停用约束使用';

  @override
  String get fenceSiteTitle => 'Fence alert areas';

  @override
  String get fenceSiteManage => 'Manage ›';

  @override
  String get fenceSiteAdd => '+ New';

  @override
  String get fenceSiteIntro =>
      'Each area = one safety boundary + 0..N zones. Create the area first, then its boundary and zones.';

  @override
  String get fenceSiteReadOnly => 'Read-only monitoring';

  @override
  String get fenceSiteEmptyTitle => 'No fence alert areas yet';

  @override
  String get fenceSiteEmptyBody => 'Tap \"+ New\" in the top right to start';

  @override
  String get fenceSiteEmptyForbidden =>
      'No fence alert areas yet. Contact the farm owner.';

  @override
  String get fenceSiteDeleteRule =>
      'Delete rule: an area needs zero zones and zero livestock. A boundary with zones cannot be deleted; remove it to downgrade to a boundary-less area.';

  @override
  String get fenceSiteRename => 'Rename';

  @override
  String get fenceSiteName => 'Name';

  @override
  String get fenceSiteNameHint => 'e.g. Main pasture';

  @override
  String get fenceSiteNotes => 'Notes (optional)';

  @override
  String get fenceSiteNotesHint => 'e.g. North pasture, includes water zone';

  @override
  String get fenceSiteActive => 'Active';

  @override
  String get fenceSiteStatusDisabled => 'Disabled';

  @override
  String get fenceSiteBoundary => 'Safety boundary';

  @override
  String get fenceSiteBoundaryScope => 'Safety boundary · site extent';

  @override
  String get fenceSiteNoBoundary => 'No safety boundary';

  @override
  String fenceSiteZoneCount(String n) {
    return 'Zones ($n)';
  }

  @override
  String fenceSiteZoneSummary(String n, String m) {
    return '$n zones · $m alerting';
  }

  @override
  String fenceSiteUnassigned(String n, String m) {
    return 'Unassigned fences: $n · Unassigned livestock: $m';
  }

  @override
  String get fenceSiteNoZones => 'No zones';

  @override
  String get fenceSiteNoZonesSub => 'Boundary aggregation only';

  @override
  String get fenceSiteBoundaryParticipation => 'Participation';

  @override
  String get fenceSiteBoundaryParticipationValue => 'Follows the area status';

  @override
  String get fenceSiteDisableSub =>
      'Disabling removes all fences from evaluation and clears livestock assignment';

  @override
  String get fenceSiteEnableSub => 'Enabling restores fence evaluation';

  @override
  String get fenceSiteAdjacencySub =>
      'Adjacency configured; entries are SITE_TRANSFER';

  @override
  String get fenceSiteAdjacencySubNone =>
      'No adjacency; entries are cross-site anomalies';

  @override
  String get fenceSiteBoundaryOverlap => 'Boundary overlap';

  @override
  String get fenceSiteBoundaryOverlapNone => 'None';

  @override
  String fenceSiteDeleteBlocked(String zones, String livestock) {
    return 'Has $zones zones and $livestock livestock; migrate or delete first';
  }

  @override
  String get fenceSiteDeleteAvailable =>
      'No zones or livestock; safe to delete';

  @override
  String get fenceSiteZoneEmpty =>
      'No zones yet. Zones are optional; you can add a boundary first.';

  @override
  String get fenceSiteParticipationNote =>
      'Zone participation: Alerting = state + zone alerts; Status only = state only; Off = removed from evaluation with geometry kept. Tap the badge to change.';

  @override
  String get fenceSiteDeleteNote =>
      'Strict delete: the area needs zero zones and zero livestock; a boundary with zones can only be downgraded.';

  @override
  String get fenceSiteDeviceQuality => 'Device positioning quality';

  @override
  String fenceSiteDeviceQualitySummary(String n, String low) {
    return 'Device quality: $n · $low low confidence';
  }

  @override
  String get fenceSiteDeviceQualityNone => 'No device quality data yet';

  @override
  String get fenceWizardTitle => 'New fence alert area';

  @override
  String get fenceWizardStepBasic => 'Basics';

  @override
  String get fenceWizardStepBoundary => 'Safety boundary';

  @override
  String get fenceWizardStepZones => 'Zones';

  @override
  String get fenceWizardBasicNote =>
      'An area has one safety boundary. Configure it next, or skip and add it later.';

  @override
  String get fenceWizardBoundaryNote =>
      'Boundary preview (dashed = area extent)';

  @override
  String fenceWizardBoundaryGenerated(String n) {
    return 'Boundary preview generated (polygon, $n vertices). You can edit it later in the area detail.';
  }

  @override
  String get fenceWizardBoundaryMissing =>
      'No safety boundary yet: only zone-level evaluation runs; you can add it later.';

  @override
  String get fenceWizardGeometryInvalid =>
      'Self-intersecting geometry: remove or drag apart the crossing vertices before continuing.';

  @override
  String fenceWizardOverlap(String site, String percent) {
    return 'Overlaps the \"$site\" boundary by about $percent%. Saving is allowed, but overlapping ownership may be ambiguous.';
  }

  @override
  String get fenceWizardSkip => 'Skip';

  @override
  String get fenceWizardZonesNote =>
      'Zones are optional; add them later in the area detail. A zone must be fully inside the safety boundary.';

  @override
  String get fenceWizardZoneEmpty =>
      'No zones yet. Skip, or add them after creation.';

  @override
  String get fenceWizardNoBoundaryWarning =>
      'No safety boundary: zone containment is not checked; confirm before saving.';

  @override
  String get fenceWizardAddZone => '+ Add zone';

  @override
  String get fenceWizardFinish => 'Create';

  @override
  String fenceWizardCreated(String name) {
    return 'Created \"$name\"';
  }

  @override
  String get fenceWizardDiscardTitle => 'Discard the new area?';

  @override
  String get fenceWizardDiscardBody =>
      'Entered data and added zones will not be saved.';

  @override
  String get fenceWizardDiscardConfirm => 'Discard';

  @override
  String get fenceWizardSourceNote => 'Geometry source';

  @override
  String get fenceZoneAddTitle => 'New zone';

  @override
  String get fenceZoneEditTitle => 'Edit zone';

  @override
  String get fenceZoneStepBasic => 'Basics';

  @override
  String get fenceZoneStepGeometry => 'Geometry & checks';

  @override
  String get fenceZoneSite => 'Parent area';

  @override
  String get fenceZoneSiteFromEntry => 'Set by entry point';

  @override
  String get fenceZoneSiteNote =>
      'From the wizard the zone is submitted with the area; from the detail it belongs to the current area.';

  @override
  String fenceZoneSiteCreating(String site) {
    return '$site (creating)';
  }

  @override
  String get fenceZoneChangeSite => 'Change ›';

  @override
  String get fenceZoneName => 'Name';

  @override
  String get fenceZoneNameHint => 'e.g. Pasture 3';

  @override
  String get fenceZoneParticipation => 'Alert participation';

  @override
  String get fenceZoneModeAlert => 'Alerting';

  @override
  String get fenceZoneModeStatus => 'Status only (default)';

  @override
  String get fenceZoneModeOff => 'Off';

  @override
  String get fenceZoneModeAlertDesc =>
      'Advances approach/leave state and creates zone alerts';

  @override
  String get fenceZoneModeStatusDesc => 'Advances state without zone alerts';

  @override
  String get fenceZoneModeOffDesc =>
      'Removed from evaluation; geometry kept and can be re-enabled';

  @override
  String get fenceZoneModeNote =>
      'Defaults to Status only. Choose Alerting to receive zone alerts; the boundary follows the area status and has no separate setting.';

  @override
  String get fenceZoneGeometryNote =>
      'Next choose a geometry source and run containment: the zone must be fully inside the boundary and must not equal it.';

  @override
  String get fenceZoneBoundaryPreview =>
      'Boundary preview (dashed = parent boundary; must not exceed)';

  @override
  String get fenceZoneNeedVertices =>
      'At least 3 vertices. Use a track and tap \"Use track\", or tap the map in manual mode.';

  @override
  String fenceZoneInside(String site, String area) {
    return 'Containment passed: fully inside the \"$site\" boundary · $area ha.';
  }

  @override
  String fenceZoneOutside(String n, String site) {
    return 'Containment failed: $n vertices are outside the \"$site\" boundary; saving is disabled.';
  }

  @override
  String get fenceZoneEqual =>
      'The zone exactly matches the boundary; saving is disabled because zone alerts would duplicate site aggregation. Adjust vertices or shrink the zone.';

  @override
  String get fenceZoneNoBoundary =>
      'The parent area has no safety boundary; containment is not checked this time.';

  @override
  String get fenceZoneAckNoBoundary => 'I understand and want to continue';

  @override
  String get fenceZoneClipPreview => 'Clip preview';

  @override
  String get fenceZoneApplyClip => 'Apply clip';

  @override
  String get fenceZoneCancelClip => 'Cancel';

  @override
  String fenceZoneClipResult(String site, String area) {
    return 'Clip preview: the clipped zone is fully inside the \"$site\" boundary · $area ha.';
  }

  @override
  String get fenceZoneAdjustVertices => 'Adjust vertices';

  @override
  String get fenceZoneChangeSiteButton => 'Change area';

  @override
  String get fenceZoneSave => 'Save zone';

  @override
  String get fenceZoneSaved => 'Zone saved';

  @override
  String get fenceZoneAdded => 'Zone added';

  @override
  String get fenceZoneStaged => 'Zone added (submitted with the area)';

  @override
  String get fenceZoneDeleted =>
      'Zone deleted; related alerts were auto-resolved';

  @override
  String get fenceZoneDeleteTitle => 'Delete zone';

  @override
  String fenceZoneDeleteBody(String name) {
    return 'Deleting \"$name\" auto-resolves its unresolved alerts. This cannot be undone.';
  }

  @override
  String get fenceZoneUseTrack => 'Use track to generate zone';

  @override
  String get fenceZoneRegenerateTrack => 'Regenerate zone';

  @override
  String get fenceZoneDeviceTrack => 'Device 154 · last 24h';

  @override
  String get fenceZoneDeviceTrackSub => '128 fixes · simplified';

  @override
  String get fenceZonePhoneTrack => 'Phone track · last 7 days';

  @override
  String get fenceZonePhoneTrackSub => '86 fixes · simplified';

  @override
  String get fenceZoneManualTrack => 'Manual drawing';

  @override
  String get fenceZoneManualSub =>
      'Tap the map to add at least 3 vertices; drag to adjust';

  @override
  String get fenceZoneUndoPoint => 'Undo last point';

  @override
  String get fenceZoneClearPoints => 'Clear';

  @override
  String get fenceZoneGpxTitle => 'Import GPX / XLSX';

  @override
  String get fenceZoneGpxSub => 'Supports RTK handheld XLSX and GPX';

  @override
  String get fenceZoneGpxChoose => 'Choose track file';

  @override
  String get fenceZoneGpxImported => 'Sample track imported';

  @override
  String get fenceZoneGpxTitleDialog => 'Import GPX track';

  @override
  String get fenceZoneGpxNote =>
      'Supports RTK XLSX (name in column A, coordinates in H) and GPX trkpt/rtept in WGS-84.';

  @override
  String get fenceZoneGpxFile => 'demo-pasture.gpx';

  @override
  String get fenceZoneGpxFileSub => '24 points · sample file';

  @override
  String get fenceZoneGpxSelected => 'Selected';

  @override
  String get fenceZoneGpxImport => 'Import';

  @override
  String get fenceZoneChangeSiteTitle => 'Change parent area';

  @override
  String get fenceZoneChangeSiteNote =>
      'After moving, containment is re-checked against the new boundary.';

  @override
  String get fenceZoneChangedSite =>
      'Parent area changed; re-check containment';

  @override
  String fenceZoneSmallFence(String r) {
    return 'This fence is small (D ≥ R, R≈${r}m), so approach alerts are unavailable; only just-left and far remain.';
  }

  @override
  String get fenceZoneParticipationTitle => 'Zone alert participation';

  @override
  String fenceZoneParticipationCurrent(String name, String mode) {
    return '\"$name\" is currently: $mode.';
  }

  @override
  String fenceZoneModeSwitchTitle(String mode) {
    return 'Switch to $mode?';
  }

  @override
  String get fenceZoneModeDowngradeStatus =>
      'Turning off zone alerts auto-resolves unresolved ones; state still advances.';

  @override
  String get fenceZoneModeDowngradeOff =>
      'Disabling removes the zone from evaluation and auto-resolves unresolved alerts; geometry and history are kept.';

  @override
  String get fenceZoneModeDowngradeStatusTitle => 'Switch to status-only?';

  @override
  String get fenceZoneModeDowngradeOffTitle => 'Switch to not participating?';

  @override
  String fenceZoneModeSwitched(String mode) {
    return 'Switched to $mode';
  }

  @override
  String get fenceZoneModeSwitch => 'Switch';

  @override
  String get fenceBoundaryEditTitle => 'Edit safety boundary';

  @override
  String get fenceBoundaryConfigTitle => 'Configure safety boundary';

  @override
  String fenceBoundaryNote(String site) {
    return 'This boundary defines \"$site\". An area has exactly one boundary. Drag any polygon vertex; saving re-checks every zone.';
  }

  @override
  String get fenceBoundaryMapHint => 'Safety boundary · drag vertices';

  @override
  String get fenceBoundaryAddVertex => '+ Add vertex';

  @override
  String get fenceBoundaryDeleteVertex => '− Delete vertex';

  @override
  String get fenceBoundaryReset => 'Reset to default';

  @override
  String get fenceBoundaryResetToast => 'Reset to the default polygon';

  @override
  String fenceBoundaryVertexCount(String n) {
    return '$n vertices. Adding inserts the midpoint of the longest edge; keep at least 3.';
  }

  @override
  String get fenceBoundaryMinVertices => 'Keep at least 3 vertices';

  @override
  String get fenceBoundaryMaxVertices => 'At most 12 vertices';

  @override
  String get fenceBoundaryAffected => 'Affected zones';

  @override
  String get fenceBoundaryInRange => 'Inside';

  @override
  String get fenceBoundaryWillCross => 'Will be outside';

  @override
  String get fenceBoundaryEqual => 'Matches boundary';

  @override
  String fenceBoundaryRevalidateOk(String n) {
    return 'All $n zones remain fully inside; ready to save.';
  }

  @override
  String fenceBoundaryRevalidateBad(
    String inside,
    String outside,
    String names,
  ) {
    return 'After saving: $inside zones stay inside, $outside will be outside or match the boundary ($names). Saving is blocked; adjust the boundary or zones first.';
  }

  @override
  String get fenceBoundaryNoZones =>
      'No zones; adjust freely. The new extent applies immediately after saving.';

  @override
  String get fenceBoundarySave => 'Save & re-check';

  @override
  String get fenceBoundarySaved => 'Safety boundary saved and re-checked';

  @override
  String get fenceBoundaryRemove => 'Remove boundary & downgrade';

  @override
  String get fenceBoundaryDelete => 'Delete boundary';

  @override
  String get fenceBoundaryRemoveTitle =>
      'Remove the safety boundary and downgrade?';

  @override
  String fenceBoundaryRemoveBody(String site, String n) {
    return '\"$site\" becomes a boundary-less area; its $n zones remain and only zone-level evaluation runs.';
  }

  @override
  String get fenceBoundaryDeleteTitle => 'Delete the safety boundary?';

  @override
  String get fenceBoundaryDeleteBody =>
      'The area will run zone-level evaluation only; you can configure a boundary later.';

  @override
  String get fenceBoundaryRemoved =>
      'Boundary removed; downgraded to a boundary-less area';

  @override
  String get fenceBoundaryDeleted => 'Safety boundary deleted';

  @override
  String fenceBoundaryOverlap(String site, String percent) {
    return 'Overlaps the \"$site\" boundary by about $percent%. Saving is allowed, but ownership may be ambiguous.';
  }

  @override
  String fenceBoundaryStatus(String area) {
    return 'OK · $area ha';
  }

  @override
  String get fenceBoundaryNoBoundaryStatus => 'No boundary · zone-level only';

  @override
  String get fenceBoundaryD => 'Alert band D';

  @override
  String get fenceBoundaryDValue => '50 m';

  @override
  String get fenceBoundaryZones => 'Zones';

  @override
  String get fenceAdjacencyTitle => 'Area adjacency';

  @override
  String get fenceAdjacencyNote =>
      'Adjacent = entering from outside home is SITE_TRANSFER (WARNING); without adjacency it is CROSS_SITE_ANOMALY (CRITICAL).';

  @override
  String get fenceAdjacencyAdd => '+ Add adjacency';

  @override
  String get fenceAdjacencyA => 'Area A';

  @override
  String get fenceAdjacencyB => 'Area B';

  @override
  String get fenceAdjacencySave => 'Save adjacency';

  @override
  String get fenceAdjacencyRemove => 'Remove';

  @override
  String get fenceAdjacencyEmpty =>
      'No adjacency yet. Without it, cross-area entries are CRITICAL anomalies.';

  @override
  String get fenceAdjacencySaved => 'Adjacency saved';

  @override
  String get fenceAdjacencyRemoved => 'Adjacency removed';

  @override
  String get fenceAdjacencyDuplicate => 'This adjacency already exists';

  @override
  String get fenceAdjacencySelf => 'Cannot select the same area twice';

  @override
  String get fenceAdjacencyNeedTwo => 'At least two areas are required';

  @override
  String get fenceAdjacencyDeleted => 'Deleted';

  @override
  String get fenceSiteDisableTitle => 'Disable the area?';

  @override
  String get fenceSiteDisableBody =>
      'Disabling removes every fence in the area from evaluation and clears livestock assignment; it can be re-enabled.';

  @override
  String get fenceSiteEnableTitle => 'Enable the area?';

  @override
  String get fenceSiteEnableBody =>
      'Enabling restores evaluation from the next position fix.';

  @override
  String get fenceSiteDeleteTitle => 'Delete the area?';

  @override
  String fenceSiteDeleteBody(String name) {
    return '\"$name\" has no zones or livestock. Deletion cannot be undone.';
  }

  @override
  String get fenceSiteDeleteBlockedTitle => 'Cannot delete yet';

  @override
  String fenceSiteDeleteBlockedBody(
    String name,
    String zones,
    String livestock,
  ) {
    return '\"$name\" has $zones zones and $livestock livestock. Migrate or delete zones, move livestock, or disable the area instead.';
  }

  @override
  String get fenceSiteDeleted => 'Area deleted';

  @override
  String get fenceSiteDisabledToast => 'Area disabled';

  @override
  String get fenceSiteEnabledToast => 'Area enabled';

  @override
  String get fenceSiteRenameTitle => 'Edit fence alert area';

  @override
  String get fenceSiteRenameNote =>
      'Renaming does not affect the boundary, zones, or alert history.';

  @override
  String get fenceSiteRenamed => 'Name saved';

  @override
  String get fenceSiteNameEmpty => 'Name cannot be empty';

  @override
  String get fenceSiteCreateForbidden => 'Create from Fence alert areas';

  @override
  String get commonPrevious => 'Back';

  @override
  String get commonSwitch => 'Switch';

  @override
  String get commonDiscard => 'Discard';

  @override
  String get commonGotIt => 'Got it';

  @override
  String get fenceSiteTileSites => 'Alert areas';

  @override
  String fenceSiteTileSitesSub(String n) {
    return '$n zones';
  }

  @override
  String get fenceSiteTileLivestock => 'Livestock';

  @override
  String fenceSiteTileLivestockSubGps(String n) {
    return '$n without GPS';
  }

  @override
  String get fenceSiteTileAlerts => 'Alerts';

  @override
  String get fenceSiteTileAlertsPending => 'Pending';

  @override
  String get fenceSiteTileAlertsClear => 'No alerts';

  @override
  String get commonRename => 'Rename';

  @override
  String get commonAdd => 'Add';

  @override
  String fenceSiteQuotaUsage(String used, String limit) {
    return 'Used $used/$limit';
  }

  @override
  String get fenceWizardNameRequired => 'Enter an alert area name';

  @override
  String get fenceZoneNameRequired => 'Zone name is required';

  @override
  String get fenceZoneModeHintAlert => 'Zone alerts on';

  @override
  String get fenceZoneModeHintStatus => 'Status only';

  @override
  String get fenceZoneModeHintOff => 'Removed from evaluation';

  @override
  String fenceSiteLivestockCount(String n) {
    return '$n livestock';
  }

  @override
  String fenceSiteBoundaryLine(String area) {
    return '$area ha · D=50m · OK';
  }

  @override
  String get fenceSiteNoBoundaryLineTitle => 'No safety boundary';

  @override
  String get fenceSiteNoBoundaryLineSub => 'Zone-level only';

  @override
  String get fenceSiteEmptyMonitor =>
      'No alert areas yet. Tap \"Manage ›\" to configure.';

  @override
  String get fenceSiteBoundaryNormalPill => 'Boundary OK';

  @override
  String get fenceSiteBoundaryMissingPill => 'No boundary';

  @override
  String get fenceSiteBoundaryScopeNote => '(one per area; defines the extent)';

  @override
  String get fenceBoundaryLegendEditing => 'Editing boundary';

  @override
  String get fenceZoneNoOtherSite => 'No other area to move to';

  @override
  String get fenceZoneClipEmpty =>
      'Clipping left no valid area; adjust vertices';

  @override
  String get fenceAdjacencyModalNote =>
      'Adjacency only changes cross-area severity: adjacent = WARNING, otherwise CRITICAL.';

  @override
  String get fenceZoneStagedDeleteTitle => 'Delete zone';

  @override
  String fenceZoneStagedDeleteBody(String name) {
    return 'Deleting \"$name\" removes it from this draft; saved data is unaffected.';
  }

  @override
  String get fenceZoneStagedDeleted => 'Zone removed from the draft';

  @override
  String get fenceAdjacencySelectTwo => 'Choose two alert areas';

  @override
  String get fenceZoneClipNoBoundary =>
      'No safety boundary; no clipping needed';

  @override
  String get fenceZoneClipApplied => 'Clip applied';

  @override
  String get fenceZoneAdjustHint =>
      'Drag the red vertices back inside the boundary';

  @override
  String get fenceBoundaryGpxImported => 'Boundary track imported';

  @override
  String get fenceBoundaryNoZonesShort => 'No zones currently';

  @override
  String fenceSitePillZones(String n) {
    return 'Zones $n';
  }

  @override
  String fenceSitePillZonesParticipating(String n, String m) {
    return 'Zones $n · $m alerting';
  }

  @override
  String fenceSitePillLivestock(String n) {
    return 'Livestock $n';
  }

  @override
  String fenceSitePillAlerts(String n) {
    return 'Alerts $n';
  }

  @override
  String get fenceSitePillAdjacency => 'Adjacent';

  @override
  String get fenceSitePillAdjacencyNone => 'No adjacency';

  @override
  String fenceSiteSubtitleBoundary(String area) {
    return 'Safety boundary · $area ha';
  }

  @override
  String get fenceZoneModeBadgeStatus => 'Status only';

  @override
  String get fenceZoneSourceSelected => 'Selected';

  @override
  String get fenceZoneSourceGenerated => 'Generated';

  @override
  String get fenceZoneSourceImported => 'Imported';

  @override
  String get fenceZoneSourceUnselected => 'Not selected';

  @override
  String fenceZoneVertexCountShort(String n) {
    return '$n vertices';
  }

  @override
  String get fenceBoundaryLegendOutside => 'Outside vertices';

  @override
  String get fenceSiteSettingDisable => 'Disable area';

  @override
  String get fenceSiteSettingEnable => 'Enable area';

  @override
  String get fenceSiteSettingDelete => 'Delete area';

  @override
  String fenceSiteBoundaryOverlapValue(String percent) {
    return 'Overlaps another boundary by about $percent%';
  }

  @override
  String fenceSiteZoneCountShort(String n) {
    return '$n';
  }

  @override
  String get fenceBoundaryRemoveConfirm => 'Remove & downgrade';

  @override
  String get fenceAdjacencyAddTitle => 'Add adjacency';

  @override
  String get fenceZoneChangeBasic => 'Change ›';

  @override
  String fenceZoneCrossing(String Site) {
    return 'Zone edges cross the \"$Site\" boundary (concave notch); saving is disabled.';
  }

  @override
  String fenceSiteQuotaExceeded(String used, String limit) {
    return 'Quota exceeded; cannot create ($used/$limit used)';
  }

  @override
  String get fenceZoneClipConcaveUnsupported =>
      'Concave boundaries do not support clip preview in this prototype; adjust vertices or change the area.';

  @override
  String fenceZoneMigrationSaved(String site) {
    return 'Zone moved to \"$site\"';
  }

  @override
  String get fenceSourceDevice => 'Device track';

  @override
  String get fenceSourcePhone => 'Phone track';

  @override
  String get fenceSourceManual => 'Manual drawing';

  @override
  String get fenceSourceGpx => 'Import GPX';

  @override
  String get adminDeviceAlertsTitle => 'Device Alert Archive';

  @override
  String get adminDeviceAlertsFilterActive => 'Active';

  @override
  String get adminDeviceAlertsFilterNeedsOnSite => 'Needs on-site';

  @override
  String get adminDeviceAlertsFilterArchived => 'Archived';

  @override
  String get adminDeviceAlertsFilterAll => 'All';

  @override
  String get adminDeviceAlertsColDevice => 'Device';

  @override
  String get adminDeviceAlertsColType => 'Type';

  @override
  String get adminDeviceAlertsColStatus => 'Status';

  @override
  String get adminDeviceAlertsColArchiveReason => 'Archive reason';

  @override
  String get adminDeviceAlertsColArchivedAt => 'Archived at';

  @override
  String get adminDeviceAlertsColLastOnline => 'Last online';

  @override
  String get adminDeviceAlertsColFarm => 'Farm';

  @override
  String get adminDeviceAlertsTenantAll => 'All tenants';

  @override
  String get adminDeviceAlertsFarmAll => 'All farms';

  @override
  String get adminDeviceAlertsDeviceHint => 'Device ID';

  @override
  String get adminDeviceAlertsEmpty => 'No device alerts';

  @override
  String adminDeviceAlertsTotalCount(int count) {
    return '$count in total';
  }

  @override
  String get adminDeviceAlertsPrev => 'Previous';

  @override
  String get adminDeviceAlertsNext => 'Next';

  @override
  String adminDeviceAlertsPageOf(int page, int totalPages) {
    return 'Page $page / $totalPages';
  }

  @override
  String adminDeviceAlertsHistoryTitle(String device) {
    return 'Alert history: $device';
  }

  @override
  String get deviceAlertStatusActive => 'Active';

  @override
  String get deviceAlertStatusNeedsOnSite => 'Needs on-site';

  @override
  String get deviceAlertStatusArchived => 'Archived';

  @override
  String get deviceAlertStatusDismissed => 'Dismissed';

  @override
  String get deviceAlertStatusAutoResolved => 'Auto-resolved';

  @override
  String get deviceAlertReasonOfflineAging => 'Offline aging';

  @override
  String get deviceAlertReasonDeviceUnbound => 'Device unbound';

  @override
  String get deviceAlertReasonDeviceDeleted => 'Device deleted';

  @override
  String get deviceAlertReasonManualDismiss => 'Manually dismissed';

  @override
  String get deviceAlertReasonAuto => 'Auto-resolved';

  @override
  String get deviceAlertTypeDeviceOffline => 'Device offline';

  @override
  String get deviceAlertTypeLinkQuality => 'Link quality';

  @override
  String get deviceAlertTypeDeviceLowBattery => 'Device low battery';

  @override
  String get deviceAlertTypeDeviceTamper => 'Device tamper';

  @override
  String get deviceAlertTypeDeviceClockAbnormal => 'Device clock abnormal';

  @override
  String deviceAlertEuiSuffix(String suffix) {
    return 'EUI …$suffix';
  }

  @override
  String get adminDeviceAlertsHistoryLimit => 'Showing the latest 20 only';

  @override
  String get calibrationEntryTileTitle => 'Device Location Calibration';

  @override
  String calibrationEntryPendingBadge(int count) {
    return '$count to calibrate';
  }

  @override
  String get calibrationTitle => 'Device Calibration';

  @override
  String get calibrationBaselineCardTitle => 'Model Static-Error Baseline';

  @override
  String calibrationBaselineSourceRtk(String date) {
    return 'Factory RTK calibration · $date';
  }

  @override
  String get calibrationBadgeModel => 'Model baseline';

  @override
  String get calibrationBadgePoint => 'Calibration point';

  @override
  String get calibrationBadgeReported => 'P6';

  @override
  String get calibrationBadgeSession => 'Session calibrated';

  @override
  String get calibrationBaselineHint =>
      'Per-device calibration overrides this baseline. A calibration result stays valid for 30 days; once it expires the error value falls back to automatic estimation (slightly lower accuracy). Park the device at the calibration point monthly to refresh it.';

  @override
  String get calibrationEmptyDevices => 'No tracking devices in this farm yet';

  @override
  String calibrationMyDevicesTitle(int count) {
    return 'My devices ($count)';
  }

  @override
  String get calibrationSortPendingFirst => 'Pending calibration first';

  @override
  String calibrationDeviceLastCalibrated(String summary) {
    return 'Last calibration: $summary';
  }

  @override
  String get calibrationNeverCalibrated =>
      'Never calibrated · using model baseline';

  @override
  String get calibrationStartSessionBtn => 'Start new calibration session';

  @override
  String get calibrationStartSessionHint =>
      'Park the device at a fixed spot, stand nearby, and start with your phone\'s location.';

  @override
  String calibrationSessionTitle(String name, String eui) {
    return 'Calibrating · $name ($eui)';
  }

  @override
  String get calibrationBadgeInProgress => 'In progress';

  @override
  String get calibrationLegendAnchor => 'Anchor (phone location)';

  @override
  String get calibrationLegendFrame => 'Device frames (live)';

  @override
  String get calibrationLegendCenter =>
      'Frame-group center (measurement basis)';

  @override
  String get calibrationLegendGuardCircle => 'Anchor 50 m guard circle';

  @override
  String get calibrationStatusGood => 'Good collection · keep the device still';

  @override
  String calibrationFramesCollected(int count, int min) {
    return '$count frames collected · at least $min recommended';
  }

  @override
  String calibrationSessionElapsed(String elapsed, String remaining) {
    return 'Elapsed $elapsed · about $remaining left';
  }

  @override
  String calibrationCenterInRange(String distance) {
    return 'Frame-group center is $distance from the anchor — normal (inside guard circle)';
  }

  @override
  String get calibrationAbortWarning =>
      '⚠ If the device leaves the guard circle, the session is voided automatically';

  @override
  String calibrationLastCheckOk(String time) {
    return 'Last check: $time · position OK';
  }

  @override
  String get calibrationAbortBtn => 'Abandon this calibration';

  @override
  String get calibrationFinishBtn => 'Finish calibration';

  @override
  String calibrationResultTitle(String name, String eui) {
    return 'Calibration complete · $name ($eui)';
  }

  @override
  String get calibrationResultMeasuredLabel =>
      'Static error measured this session (P90)';

  @override
  String calibrationResultMetaBadge(int frames, String duration) {
    return 'Session calibrated · $frames frames · $duration';
  }

  @override
  String get calibrationCompareTitle => 'Compared with previous value';

  @override
  String get calibrationCompareOldLabel => 'Old E (historical estimate)';

  @override
  String get calibrationCompareOldModelLabel => 'Old E (model baseline)';

  @override
  String get calibrationCompareNewLabel => 'New E (this calibration)';

  @override
  String get calibrationCompareReason =>
      'Why it changed: the old value counted the animal\'s in-pen movement as error; the new value reflects only the device\'s own positioning error.';

  @override
  String get calibrationAlertImpactTitle => 'Impact on exit alerts';

  @override
  String get calibrationRulerFenceEdge => 'Fence edge';

  @override
  String get calibrationRulerBufferOutside => 'Beyond 50 m buffer';

  @override
  String get calibrationRulerHoldLabel =>
      'No alert yet · possible location drift';

  @override
  String get calibrationRulerOpenLabel => 'Exit confirmed · alert raised';

  @override
  String calibrationAlertImpactExplain(String e, String old) {
    return 'The device\'s own positioning has an inherent error of about ±$e m. If an animal seems to cross the fence by no more than $e m, we hold the alert and wait for the next position to confirm; only beyond $e m is it judged an exit and alerted. Compared with the previous $old m threshold, a real exit can be detected about 8x sooner.';
  }

  @override
  String get calibrationAlertImpactExplainToggle => 'How to read this';

  @override
  String get calibrationApplyBtn => 'Apply this calibration';

  @override
  String get calibrationSaveOnlyBtn => 'Save only (not applied)';

  @override
  String calibrationResultInsufficientAppbarTitle(String name, String eui) {
    return 'Calibration not completed · $name ($eui)';
  }

  @override
  String get calibrationResultInsufficientTitle =>
      'Not enough frames to finish calibration';

  @override
  String calibrationResultInsufficientBody(int count, int min) {
    return 'Only $count frames were collected this session (at least $min suggested) — not enough to measure the device\'s own positioning error. Keep the device parked for longer, then start a new calibration.';
  }

  @override
  String get calibrationResultInsufficientRetryBtn => 'Calibrate again';

  @override
  String thresholdOverrideTitle(String name) {
    return 'Alert Error Tuning · $name';
  }

  @override
  String get thresholdOverrideCurrentLabel => 'Currently effective threshold';

  @override
  String get thresholdOverrideBadgeSessionBased =>
      'Based on session calibration';

  @override
  String thresholdOverrideRangeHint(String min, String max) {
    return 'Adjustable range: $min – $max m (calibrated value × 0.5 – × 2.0)';
  }

  @override
  String get thresholdOverrideThresholdLabel => 'Exit alert threshold';

  @override
  String thresholdOverrideLowLabel(String min) {
    return '$min m (more sensitive)';
  }

  @override
  String thresholdOverrideHighLabel(String max) {
    return '$max m (quieter)';
  }

  @override
  String thresholdOverrideHint(String defaultValue) {
    return 'Default is $defaultValue m. Higher means fewer false alerts but later detection; lower detects sooner but may over-alert. Revert any time within 30 days.';
  }

  @override
  String thresholdOverrideEffectiveHint(String value) {
    return 'Currently effective: $value m. Higher means fewer false alerts but later detection; lower detects sooner but may over-alert. Revert any time within 30 days.';
  }

  @override
  String get thresholdOverridePreviewTitle => 'Sensitivity preview';

  @override
  String get thresholdOverrideRulerHold => 'No alert yet';

  @override
  String get thresholdOverrideRulerOpen => 'Exit alert';

  @override
  String get thresholdOverrideSaveBtn => 'Save tuning';

  @override
  String get thresholdOverrideInvalidMessage =>
      'This adjustment is no longer valid (the device error was updated). Please set it again.';

  @override
  String get thresholdOverrideClearInvalidBtn => 'Clear stale adjustment';

  @override
  String get thresholdOverrideClearBtn => 'Clear tuning';

  @override
  String get thresholdOverrideSaved => 'Adjustment saved';

  @override
  String get thresholdOverrideCleared => 'Adjustment cleared';

  @override
  String get thresholdOverrideNoQuality =>
      'No positioning quality data yet — tuning unlocks after the device recomputes';

  @override
  String get navDeviceCalibration => 'Device Calibration';

  @override
  String get calibrationOverviewCalibratedCard => 'Devices session-calibrated';

  @override
  String calibrationOverviewCalibratedSub(String names, String place) {
    return '$names · $place';
  }

  @override
  String get calibrationOverviewModelCountCard => 'Using model baseline';

  @override
  String calibrationOverviewModelSub(String name, String eui) {
    return '$name ($eui) · parking calibration recommended';
  }

  @override
  String get calibrationOverviewPointsCard => 'Calibration points';

  @override
  String calibrationOverviewPointsValue(int count) {
    return '$count site(s)';
  }

  @override
  String calibrationOverviewPointsSub(String place, int count) {
    return '$place · $count sessions in total';
  }

  @override
  String get calibrationColDevice => 'Device';

  @override
  String get calibrationColEffectiveE => 'Static E (effective)';

  @override
  String get calibrationColSource => 'Source';

  @override
  String get calibrationColEnvelopeE => 'Envelope E (diagnostic)';

  @override
  String get calibrationColLastCalibration => 'Last calibration';

  @override
  String get calibrationColHealth => 'Health';

  @override
  String get qualityLayersEnvelopeSuffix => '(incl. in-pen movement)';

  @override
  String get qualityLayersEnvelopeInsufficient =>
      '— (insufficient rest windows)';

  @override
  String get calibrationNever => 'Never';

  @override
  String get calibrationBadgeHealthy => 'Normal';

  @override
  String get calibrationBadgeRecommend => 'Calibration suggested';

  @override
  String get calibrationDetailLink => 'Details ›';

  @override
  String get calibrationStartLink => 'Start calibration ›';

  @override
  String get calibrationBadgeSessionActive => 'Session calibration active';

  @override
  String get qualityLayersStaticELabel => 'Static E (engine-effective)';

  @override
  String qualityLayersStaticEFootnote(String min, String max) {
    return 'Guardrail range $min – $max m · currently default';
  }

  @override
  String get qualityLayersEnvelopeLabel =>
      'Envelope E (diagnostic · median-window P90)';

  @override
  String get qualityLayersEnvelopeFootnote =>
      'Real in-pen movement included · not fed to the engine';

  @override
  String get qualityLayersBaselineLabel => 'Model baseline';

  @override
  String get qualityLayersBaselineFootnote =>
      'Factory RTK calibration · fallback';

  @override
  String get qualityLayersDistTitle =>
      '30-day rest-window spread (P90 per window)';

  @override
  String qualityLayersDistSummary(int count, String median, String min) {
    return '$count windows · median $median m · parking windows ($min m) in green';
  }

  @override
  String qualityLayersDistExplain(String date) {
    return 'Green bars ($date parking window) ≈ pure sensor error — session calibration uses this window type. Orange bars are worn-time windows (incl. movement), for diagnosis only.';
  }

  @override
  String get calibrationHistoryTitle => 'Calibration session history';

  @override
  String get calibrationHistoryColTime => 'Time';

  @override
  String get calibrationHistoryColPoint => 'Calibration point';

  @override
  String get calibrationHistoryColFrames => 'Frames';

  @override
  String get calibrationHistoryColDuration => 'Duration';

  @override
  String get calibrationHistoryColP90 => 'Result P90';

  @override
  String get calibrationHistoryColStatus => 'Status';

  @override
  String get calibrationBadgeApplied => 'Applied';

  @override
  String get calibrationBadgeVoidedInsufficient => 'Voided · too few frames';

  @override
  String calibrationHistoryInsufficientFrames(int min) {
    return 'Under $min frames';
  }

  @override
  String get calibrationAnchorTitle => 'Confirm calibration anchor';

  @override
  String get calibrationLat => 'Latitude';

  @override
  String get calibrationLng => 'Longitude';

  @override
  String get calibrationAnchorLocating => 'Getting your phone\'s location…';

  @override
  String calibrationAnchorAccuracy(String accuracy) {
    return 'Location ready · accuracy ≈ $accuracy m';
  }

  @override
  String get calibrationAnchorPermDenied =>
      'Location permission denied. Enable location in system settings and retry.';

  @override
  String get calibrationAnchorUnavailable =>
      'Could not get a location fix. Try in an open area or turn on location services.';

  @override
  String get calibrationAnchorHint =>
      'Park the device at its fixed spot, stand next to it, then confirm the anchor.';

  @override
  String get calibrationAnchorConfirmBtn =>
      'Start calibrating from this position';

  @override
  String get calibrationPickDeviceTitle => 'Choose a device to calibrate';

  @override
  String get calibrationPickDeviceSearchHint =>
      'Search by name or last 6 chars of EUI';

  @override
  String get calibrationPickDeviceNoMatch => 'No matching devices';

  @override
  String get calibrationPickDeviceSessionActive => 'Session in progress';

  @override
  String calibrationSessionElapsedOnly(String elapsed) {
    return 'Elapsed $elapsed';
  }

  @override
  String calibrationCenterOutOfRange(String distance) {
    return 'Frame cluster center is $distance from the anchor — outside the guard circle';
  }

  @override
  String calibrationDurationHm(int hours, int minutes) {
    return '$hours h $minutes min';
  }

  @override
  String calibrationDurationH(int hours) {
    return '$hours h';
  }

  @override
  String calibrationDurationM(int minutes) {
    return '$minutes min';
  }

  @override
  String get calibrationAbandonedTitle => 'Session voided';

  @override
  String get calibrationAbandonedLeftCircle =>
      'The device left the 50 m guard circle around the anchor, so the session was voided automatically.';

  @override
  String get calibrationAbandonedTimeout =>
      'The session exceeded 24 hours and was voided automatically.';

  @override
  String get calibrationAbandonedManual =>
      'The session was abandoned manually.';

  @override
  String get calibrationAbandonedGeneric => 'The session was voided.';

  @override
  String get calibrationAbandonedBackBtn => 'Back to devices';

  @override
  String get calibrationAbortConfirmTitle => 'Abandon this calibration?';

  @override
  String calibrationAbortConfirmBody(int count) {
    return 'The $count frames collected so far will be voided. Existing calibration results are not affected.';
  }

  @override
  String get calibrationAbortConfirmBtn => 'Abandon calibration';

  @override
  String get errorCalibrationSessionNotFinishable =>
      'This calibration session cannot be finished: it is not in progress, or the device has left the guard circle.';

  @override
  String errorThresholdOutOfGuardrail(String meters, String min, String max) {
    return 'Threshold $meters m is outside the guardrail range ($min – $max m).';
  }

  @override
  String get calibrationStatusValid => 'Calibrated';

  @override
  String get calibrationStatusExpired => 'Calibration expired';

  @override
  String get calibrationStatusInvalidated => 'Calibration invalidated';

  @override
  String get calibrationStatusMissing => 'Not calibrated';

  @override
  String get calibrationGuideStatusLabel => 'Calibration status';

  @override
  String calibrationGuideNotIngested(String option) {
    return 'This device is not ingested yet and cannot be bound to a livestock directly. Pick \"$option\" to ingest it first, complete a calibration, then run preflight again to bind.';
  }

  @override
  String get calibrationGuideCalibrateFirst =>
      'This device has no valid calibration record yet. Complete a calibration before binding it to a livestock.';

  @override
  String get calibrationGuideGoCalibrate => 'Go to calibration';

  @override
  String get calibrationQualityInvalidatedNotice =>
      'This device\'s calibration has been invalidated (registered after a hardware swap or firmware upgrade). Past calibration no longer feeds the positioning error estimate — recalibrate as soon as possible.';

  @override
  String get calibrationQualityExpiredNotice =>
      'This device\'s calibration has expired and no longer feeds the positioning error estimate. Recalibration is recommended.';

  @override
  String get calibrationRecalibrateHint => 'Recalibration recommended';

  @override
  String calibrationExpiryHint(String date) {
    return 'The last calibration expires on $date; after that the error value falls back to estimation mode. Recalibrate before then.';
  }

  @override
  String get calibrationExpiredHint =>
      'The calibration has expired — the error value now comes from automatic estimation and may be less accurate than a calibrated value. Recalibrate to restore accuracy.';

  @override
  String get tileDeviceSubView => 'View alerts';

  @override
  String get tileFencePhaseApproach => 'Near';

  @override
  String get tileFencePhaseJustLeft => 'Just left';

  @override
  String get tileFencePhaseFar => 'Far';

  @override
  String get tileHealthTypeFever => 'Fever';

  @override
  String get tileHealthTypeDigestive => 'Digest';

  @override
  String get tileHealthTypeEstrus => 'Estrus';

  @override
  String get tileHealthTypeEpidemic => 'Epidemic';

  @override
  String get tileHealthTypeAi => 'AI';

  @override
  String get tileHealthTypeCalving => 'Calving';

  @override
  String get tileDeviceTypeOffline => 'Offline';

  @override
  String get tileDeviceTypeLowBattery => 'Battery';

  @override
  String get tileDeviceTypeTamper => 'Tamper';

  @override
  String get tileDeviceTypeClock => 'Clock';

  @override
  String get tileDeviceTypeLink => 'Link';

  @override
  String tileBreakdownMore(int n) {
    return '+$n more';
  }

  @override
  String get tilePresenceLabel => 'Presence';

  @override
  String get tilePresenceSub => 'Outliers / return pending · tap to view';

  @override
  String get workbenchNeedsOnSite => 'On-site';

  @override
  String workbenchCurrentUnread(Object current, Object unread) {
    return '$current current alerts · $unread unread';
  }

  @override
  String get alertTypeDeviceOffline => 'Device offline';

  @override
  String get alertTypeLinkQuality => 'Link quality';

  @override
  String get alertTypeOutlier => 'Outlier';

  @override
  String get alertTypeReturnHome => 'Return home';
}
