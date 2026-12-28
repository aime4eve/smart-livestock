// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Chinese (`zh`).
class AppLocalizationsZh extends AppLocalizations {
  AppLocalizationsZh([String locale = 'zh']) : super(locale);

  @override
  String get commonConfirm => '确认';

  @override
  String get commonCancel => '取消';

  @override
  String get commonSave => '保存';

  @override
  String get commonDelete => '删除';

  @override
  String get commonEdit => '编辑';

  @override
  String get commonBack => '返回';

  @override
  String get commonLoading => '加载中...';

  @override
  String get commonRetry => '重试';

  @override
  String get commonError => '出错了';

  @override
  String get commonSuccess => '成功';

  @override
  String get commonSearch => '搜索';

  @override
  String get commonLogout => '退出登录';

  @override
  String get commonSubmit => '提交';

  @override
  String get commonClose => '关闭';

  @override
  String get commonAll => '全部';

  @override
  String get commonNone => '无';

  @override
  String get commonUnknown => '未知';

  @override
  String get settingsLanguage => '语言';

  @override
  String get settingsLanguageZh => '中文';

  @override
  String get settingsLanguageEn => 'English';

  @override
  String get settingsLanguageSystem => '跟随系统';

  @override
  String get settingsTimeZone => '时区';

  @override
  String get settingsTimeZoneDesc => '中国时区使用高德地图，其他时区使用 OpenStreetMap';

  @override
  String get settingsTimeZoneSystem => '自动（跟随牧场）';

  @override
  String get settingsTimeZoneChina => '中国标准时间（北京时间）';

  @override
  String get settingsTimeZoneHongKong => '香港时间';

  @override
  String get settingsTimeZoneUtc => '协调世界时（UTC）';

  @override
  String get settingsTimeZoneUk => '英国时间';

  @override
  String get settingsTimeZoneUsEastern => '美国东部时间';

  @override
  String get settingsTimeZoneAustraliaEast => '澳大利亚东部时间';

  @override
  String get settingsTitle => '设置';

  @override
  String get errorAuthFailed => '认证失败';

  @override
  String get errorServer => '服务器异常';

  @override
  String get errorTenantDisabled => '租户已禁用';

  @override
  String get errorLoginFailed => '登录失败';

  @override
  String get errorLoginCheckInput => '登录失败，请检查手机号和密码';

  @override
  String get errorLoginCheckPhone => '登录失败，请检查手机号和密码';

  @override
  String get errorLoginCheckEmail => '登录失败，请检查邮箱和密码';

  @override
  String get errorLoginCheckAccount => '登录失败，请检查账号和密码';

  @override
  String get adminApiAuthDisable => '禁用';

  @override
  String get adminApiAuthEnable => '启用';

  @override
  String get adminApiAuthStatusDisabled => '已禁用';

  @override
  String get adminApiAuthStatusRevoked => '已吊销';

  @override
  String get adminApiAuthRevokedHint => '已吊销的 Key 不可恢复，请重新生成';

  @override
  String get adminApiAuthStatusUpdated => '已更新 Key 状态';

  @override
  String get adminApiAuthKeyDeleted => '已删除 Key';

  @override
  String get adminApiAuthDisableConfirmTitle => '禁用这个 API Key？';

  @override
  String adminApiAuthDisableConfirmBody(Object name) {
    return '禁用后，使用该 Key 的调用会立即失败。Key：$name';
  }

  @override
  String get adminApiAuthRevokeConfirmTitle => '删除这个 API Key？';

  @override
  String adminApiAuthRevokeConfirmBody(Object name) {
    return '删除后无法恢复，使用该 Key 的调用会立即失败。Key：$name';
  }

  @override
  String get navLogin => '登录';

  @override
  String get navRanch => '牧场';

  @override
  String get navTwin => '数智孪生';

  @override
  String get navAlerts => '告警';

  @override
  String get navMine => '我的';

  @override
  String get navFence => '围栏';

  @override
  String get navAdmin => '后台';

  @override
  String get navPlatformAdmin => '平台后台';

  @override
  String get navSubscriptionPlan => '套餐选择';

  @override
  String get navSubscriptionHealth => '订阅健康度';

  @override
  String get navFenceValidationGuide => '验证指南';

  @override
  String get navOverview => '概览';

  @override
  String get navFarmManagement => '牧场管理';

  @override
  String get navContractInfo => '合同信息';

  @override
  String get navRevenue => '对账';

  @override
  String get platformAdminTitle => '平台管理';

  @override
  String get farmEmptyGuidance => '暂无关联牧场，请联系管理员为您分配牧场。';

  @override
  String get authAppTitle => 'BoviScout';

  @override
  String get authSubtitle => '智能畜牧管理平台';

  @override
  String get authPhoneLabel => '手机号 / 邮箱 / 用户账号';

  @override
  String get authPhoneHint => '请输入手机号、邮箱或用户账号';

  @override
  String get authPasswordLabel => '密码';

  @override
  String get authPasswordHint => '请输入密码';

  @override
  String get authLoginButton => '登录';

  @override
  String authLoginFailed(String error) {
    return '登录失败: $error';
  }

  @override
  String commonLoadFailedWith(Object message) {
    return '加载失败: $message';
  }

  @override
  String commonUpdateFailedWith(Object message) {
    return '更新失败: $message';
  }

  @override
  String commonOperationFailedWith(Object message) {
    return '操作失败: $message';
  }

  @override
  String commonRemoveFailedWith(Object message) {
    return '移除失败: $message';
  }

  @override
  String commonCreateFailedWith(Object message) {
    return '创建失败: $message';
  }

  @override
  String commonSaveFailedWith(Object message) {
    return '保存失败: $message';
  }

  @override
  String get highfiStateNormal => '正常';

  @override
  String get highfiStateLoading => '加载中';

  @override
  String get highfiStateEmpty => '空状态';

  @override
  String get highfiStateError => '错误';

  @override
  String get highfiStateForbidden => '无权限';

  @override
  String get highfiStateOffline => '离线';

  @override
  String get secHealthAllTapHint => '查看全部健康告警';

  @override
  String get deviceStatusOnline => '在线';

  @override
  String get deviceStatusOffline => '离线';

  @override
  String get deviceStatusLowBattery => '低电';

  @override
  String get livestockHealthHealthy => '健康';

  @override
  String get livestockHealthWatch => '关注';

  @override
  String get livestockHealthAbnormal => '异常';

  @override
  String get authLoginFormTitle => '账号登录';

  @override
  String get authOnlineMode => '在线模式';

  @override
  String get authPhoneInvalid => '请输入正确的11位手机号';

  @override
  String get authLoginDescription => '登录您的牧场账户，管理牲畜、围栏与告警。';

  @override
  String get deviceTypeGps => 'GPS定位器';

  @override
  String get deviceDetailTitle => '设备详情';

  @override
  String get deviceDetailBasic => '基础信息';

  @override
  String get deviceDetailSignal => '信号与通讯';

  @override
  String get deviceDetailBinding => '绑定信息';

  @override
  String get deviceDetailRuntime => '运行状态';

  @override
  String get deviceDetailLifecycle => '生命周期';

  @override
  String get deviceDetailLastReport => '最近上报';

  @override
  String get deviceDetailGateway => '最近网关';

  @override
  String get deviceDetailSerial => '序列号';

  @override
  String get deviceDetailPlatform => '平台设备ID';

  @override
  String get deviceDetailEui => 'DevEUI';

  @override
  String get deviceDetailAntiTamper => '防拆卸';

  @override
  String get deviceDetailNormal => '正常';

  @override
  String get deviceDetailTriggered => '已触发';

  @override
  String get deviceDetailNone => '未绑定';

  @override
  String get deviceTypeRumenCapsule => '瘤胃胶囊';

  @override
  String get deviceTypeEarTag => '耳标';

  @override
  String get subscriptionTierBasic => '基础版';

  @override
  String get subscriptionTierStandard => '标准版';

  @override
  String get subscriptionTierStandardPlus => '标准版+';

  @override
  String get subscriptionTierPremium => '高级版';

  @override
  String get subscriptionTierEnterprise => '企业版';

  @override
  String get commonLoadFailed => '加载失败';

  @override
  String get networkErrorTimeout => '连接服务器超时，请检查网络，或关闭 VPN、代理后重试';

  @override
  String get networkErrorOffline => '网络连接不可用，请检查网络设置';

  @override
  String get networkErrorRefused => '无法连接到服务器，请确认服务地址后重试';

  @override
  String get networkErrorTls => '安全连接校验失败，请检查网络环境或联系管理员';

  @override
  String get networkErrorGeneric => '连接服务器失败，请检查网络后重试';

  @override
  String get commonOperationFailed => '操作失败，请稍后重试或联系管理员。';

  @override
  String get resourceNotFoundTitle => '该记录不在当前牧场或已被删除';

  @override
  String get resourceNotFoundDescription => '可切换到该记录所在的牧场后再试';

  @override
  String get resourceNotFoundBack => '返回牧场';

  @override
  String commonDeleteFailed(String error) {
    return '删除失败: $error';
  }

  @override
  String get commonConfirmDelete => '确认删除';

  @override
  String get commonConfirmLogout => '确认退出';

  @override
  String get commonConfirmLogoutMessage => '确定要退出登录吗？';

  @override
  String get ranchFenceList => '围栏列表';

  @override
  String get ranchNewFence => '新建围栏';

  @override
  String get ranchNoFence => '暂无围栏';

  @override
  String get ranchCollapseFenceList => '收起围栏列表';

  @override
  String get ranchEditBoundary => '编辑边界';

  @override
  String ranchFenceDeleted(String name) {
    return '已删除「$name」';
  }

  @override
  String get fenceDeleteAlertsPrompt => '该围栏的历史告警如何处理？';

  @override
  String get fenceDeleteKeepAlerts => '保留告警记录（仅解除关联）';

  @override
  String get fenceDeleteWithAlerts => '连同历史告警一起删除';

  @override
  String ranchFenceDeletedWithAlerts(String name, int count) {
    return '已删除围栏「$name」及 $count 条历史告警';
  }

  @override
  String get fenceDeleteValidationWarning => '该围栏关联的进行中验证会话将被自动中止，历史记录保留。';

  @override
  String ranchFenceDeletedWithSessions(String name, int count) {
    return '已删除围栏「$name」，并中止 $count 个验证会话（历史已保留）';
  }

  @override
  String ranchConfirmDeleteFence(String name) {
    return '确认删除「$name」？删除后无法恢复。';
  }

  @override
  String get ranchFenceActive => '启用';

  @override
  String get ranchFenceInactive => '已停用';

  @override
  String ranchLivestockCountHead(String count) {
    return '$count头';
  }

  @override
  String get commonNotApplicable => '暂无';

  @override
  String ranchPeekInFence(String percent) {
    return '归栏 $percent%';
  }

  @override
  String ranchPeekHealth(String percent) {
    return '健康 $percent%';
  }

  @override
  String ranchPeekAlertCount(String count) {
    return '$count条告警';
  }

  @override
  String get ranchSectionFenceAlerts => '围栏告警';

  @override
  String get ranchSectionFenceNormal => '围栏正常';

  @override
  String get ranchSectionHealthAlerts => '健康告警';

  @override
  String get ranchSectionLivestockHealthy => '牲畜健康';

  @override
  String get ranchSectionFenceAlertDetail => '围栏告警详情';

  @override
  String get ranchSectionHealthAlertDetail => '健康告警详情';

  @override
  String get ranchCapabilityFenceNote => '系统能检测围栏越界，定位精度取决于GPS信号';

  @override
  String get ranchCapabilityHealthNote => '系统能通知你健康异常，需线下排查确认';

  @override
  String get ranchAlertTypeFenceBreach => '越界';

  @override
  String get ranchAlertTypeFenceApproach => '接近围栏';

  @override
  String get ranchAlertTypeZoneApproach => '接近区域';

  @override
  String get ranchAlertTypeFever => '发热';

  @override
  String get ranchAlertTypeDigestive => '消化异常';

  @override
  String get ranchAlertTypeEstrus => '发情';

  @override
  String get ranchAlertTypeEpidemic => '疫病';

  @override
  String get ranchAlertTypeCalving => '临产';

  @override
  String get ranchAlertTypeShortApproach => '接近';

  @override
  String get ranchAlertTypeShortZone => '区域';

  @override
  String get ranchAlertTypeShortDigestive => '消化';

  @override
  String get ranchAlertTypeEstrusHighScore => '发情高分';

  @override
  String get ranchAlertTypeEpidemicRisk => '疫病风险';

  @override
  String get ranchHealthStatusCritical => '严重';

  @override
  String get ranchHealthStatusWarning => '预警';

  @override
  String get ranchHealthStatusNormal => '正常';

  @override
  String get ranchAlertStatusActive => '活跃';

  @override
  String get ranchAlertStatusDismissed => '已忽略';

  @override
  String get ranchAlertStatusAutoResolved => '已自动解除';

  @override
  String get ranchAlertStatusHandled => '已处理';

  @override
  String get ranchAlertStatusArchived => '已归档';

  @override
  String ranchTimeMinutesAgo(int minutes) {
    return '$minutes分钟前';
  }

  @override
  String ranchTimeHoursAgo(int hours) {
    return '$hours小时前';
  }

  @override
  String ranchTimeDaysAgo(int days) {
    return '$days天前';
  }

  @override
  String get ranchTimeUnknown => '未知';

  @override
  String get ranchFieldStatus => '状态';

  @override
  String get ranchFieldPrimaryAlert => '主要异常';

  @override
  String get ranchFieldLocation => '位置';

  @override
  String get ranchFieldType => '类型';

  @override
  String get ranchFieldDistanceToFence => '距围栏';

  @override
  String get ranchFieldDirection => '方向';

  @override
  String get ranchFieldOccurredTime => '发生时间';

  @override
  String get ranchFieldTime => '时间';

  @override
  String get ranchFieldAbnormalType => '异常类型';

  @override
  String get ranchActionDismiss => '忽略';

  @override
  String ranchFenceBreachCount(String count) {
    return '越界 $count 头';
  }

  @override
  String ranchFenceApproachCount(String count) {
    return '接近 $count 头';
  }

  @override
  String ranchAutoResolvedCount(String count) {
    return '已自动解除 ($count)';
  }

  @override
  String get dashboardNoData => '暂无看板数据';

  @override
  String get dashboardTodayOverview => '今日牧场概览';

  @override
  String get dashboardFarmOverview => '牧场概览';

  @override
  String get dashboardNoFarm => '您还没有牧场';

  @override
  String get dashboardCreateFirstFarmDesc => '创建您的第一个牧场，开始管理牲畜';

  @override
  String get dashboardCreateFirstFarm => '创建第一个牧场';

  @override
  String get dashboardMetricLivestockTotal => '牲畜总数';

  @override
  String get dashboardMetricOnlineDevices => '在线设备';

  @override
  String get dashboardMetricActiveAlerts => '活跃告警';

  @override
  String get dashboardMetricFenceCount => '围栏数';

  @override
  String get dashboardMetricHealthy => '健康';

  @override
  String get dashboardMetricWatch => '关注';

  @override
  String get dashboardMetricCritical => '异常';

  @override
  String get twinRealtimeOverview => '牧场实时概览';

  @override
  String get twinHealthScenarios => '健康场景';

  @override
  String get twinPendingTasks => '待处理任务';

  @override
  String get mineAccountNormal => '账户正常';

  @override
  String get mineAccountDisabled => '账户已停用';

  @override
  String get mineEditProfile => '编辑资料';

  @override
  String mineProfileName(String name) {
    return '姓名：$name';
  }

  @override
  String mineProfilePhone(String phone) {
    return '手机号：$phone';
  }

  @override
  String mineProfileRole(String role) {
    return '角色：$role';
  }

  @override
  String mineProfileAccount(String account) {
    return '账号：$account';
  }

  @override
  String mineProfileEmail(String email) {
    return '邮箱：$email';
  }

  @override
  String get mineEditFieldName => '用户名';

  @override
  String get mineEditFieldAccount => '用户账号';

  @override
  String get mineEditHintAccount => '登录用；修改需验证密码';

  @override
  String get mineEditFieldPhone => '手机号';

  @override
  String get mineEditHintPhone => '修改需验证密码';

  @override
  String get mineEditFieldEmail => '邮箱';

  @override
  String get mineEditHintEmail => '修改需验证密码';

  @override
  String get mineEditFieldCurrentPassword => '当前密码';

  @override
  String get mineEditHintCurrentPassword => '修改登录方式时必填';

  @override
  String get mineProfileUpdated => '资料已更新';

  @override
  String get minePersonalDevices => '个人设备与工具';

  @override
  String get mineDeviceManagementDesc => '查看和管理绑定的 IoT 设备';

  @override
  String get mineOfflineMapDesc => '下载和管理离线瓦片数据';

  @override
  String get mineHelpSupportDesc => '查看设备绑定、帮助文档与联系客服入口';

  @override
  String get mineHelpSupportComingSoon => '帮助与支持页面开发中...';

  @override
  String get helpSupportGuideTitle => '操作说明';

  @override
  String get helpSupportGuideBindTitle => '绑定设备';

  @override
  String get helpSupportGuideBindSteps =>
      '打开“我的 → 设备管理”，点右上角“+”添加设备\n扫描设备二维码自动读取 EUI，或手动输入\n在牲畜详情页选择牲畜完成绑定\n设备上线后，定位与传感数据自动上报';

  @override
  String get helpSupportGuideOfflineTitle => '下载离线地图';

  @override
  String get helpSupportGuideOfflineSteps =>
      '打开“我的 → 离线地图管理”\n在可用区域列表点“下载”\n等待进度完成，区域进入“已下载”\n弱网或无网络时，地图自动使用本地瓦片';

  @override
  String get helpSupportGuideAlertTitle => '查看告警';

  @override
  String get helpSupportGuideAlertSteps =>
      '在牧场页点击“告警”进入告警中心\n用顶部筛选按类型查看（低电量/设备拆卸等）\n点告警卡片查看详情\n处理完成后标记已读';

  @override
  String get helpSupportGuideHealthTitle => '查看牲畜健康';

  @override
  String get helpSupportGuideHealthSteps =>
      '牧场地图上牲畜标记颜色即健康状态\n点标记查看牲畜概览\n进详情查看体温、瘤胃与活动曲线\n指标异常会自动生成健康告警';

  @override
  String get helpSupportFaqTitle => '常见问题';

  @override
  String get helpSupportFaqBindQ => '如何绑定设备？';

  @override
  String get helpSupportFaqBindA =>
      '在“设备管理”中添加设备并扫码读取 EUI，或在牲畜详情页为牲畜绑定已登记的设备。绑定后设备数据会自动关联到该牲畜。';

  @override
  String get helpSupportFaqOfflineQ => '离线地图如何使用？';

  @override
  String get helpSupportFaqOfflineA =>
      '在“离线地图管理”中下载牧场所在区域的地图包；弱网或无网络时，地图会自动使用已下载的本地瓦片。';

  @override
  String get helpSupportFaqAlertQ => '告警在哪里查看？';

  @override
  String get helpSupportFaqAlertA =>
      '在牧场页点击“告警”进入告警中心，包含围栏越界、设备与健康告警，列表每 30 秒自动刷新。';

  @override
  String get helpSupportFaqDataQ => '数据多久更新一次？';

  @override
  String get helpSupportFaqDataA => '定位与传感器数据按设备上报周期入库，各页面数据会定时自动刷新。';

  @override
  String get helpSupportFaqHealthQ => '牲畜健康状态怎么看？';

  @override
  String get helpSupportFaqHealthA =>
      '健康状态基于体温、瘤胃运动与活动量等指标综合评估，异常会生成健康告警并在地图上标色。';

  @override
  String get helpSupportContactTitle => '联系我们';

  @override
  String get helpSupportContactDesc =>
      '企业客户请联系您的客户经理或部署运维团队获取支持；反馈问题时请附上账号手机号与所在牧场名称。';

  @override
  String get mineBusinessManagement => '业务管理';

  @override
  String get mineSubscriptionManagementDesc => '查看和升级订阅套餐';

  @override
  String get mineRevenueBoardDesc => '查看各周期分润对账数据';

  @override
  String get mineSubscriptionServiceDesc => '管理订阅套餐和业务服务';

  @override
  String get mineAdvancedManagement => '高级管理';

  @override
  String get mineWorkerManagementDesc => '查看和移除当前牧场牧工';

  @override
  String get mineApiAuthManagementDesc => '管理 API Key 和第三方访问授权';

  @override
  String get mineDevicesTitle => '设备管理';

  @override
  String get mineOfflineMapTitle => '离线地图管理';

  @override
  String get mineHelpSupportTitle => '帮助与支持';

  @override
  String get mineSubscriptionTitle => '订阅管理';

  @override
  String get mineRevenueBoardTitle => '对账看板';

  @override
  String get mineSubscriptionServiceTitle => '订阅服务管理';

  @override
  String get mineWorkerTitle => '牧工管理';

  @override
  String get mineApiAuthTitle => 'API授权管理';

  @override
  String get commonLogoutButton => '退出';

  @override
  String get statsAnalysis => '统计分析';

  @override
  String get statsTemperatureTrend => '体温趋势 (7日)';

  @override
  String get statsHealthRateTrend => '健康率趋势 (7日)';

  @override
  String get statsAlertTrend => '告警趋势 (7日)';

  @override
  String get statsLivestock => '牲畜';

  @override
  String get statsHealthRate => '健康率';

  @override
  String get statsAlerts => '告警';

  @override
  String get statsCritical => '严重';

  @override
  String get statsAvgTemp => '均温';

  @override
  String get statsMotility => '蠕动';

  @override
  String get statsHealthDistribution => '健康分布';

  @override
  String get fencePleaseSelectFarm => '请先选择一个牧场';

  @override
  String get alertsNoAlerts => '暂无告警';

  @override
  String get alertsNoAlertsDesc => '当前没有触发中的 P0 告警。';

  @override
  String get alertsConfirm => '确认';

  @override
  String get alertsHandle => '处理';

  @override
  String get alertsArchive => '归档';

  @override
  String get alertsBatchHandle => '批量处理';

  @override
  String get alertsBatchDemo => '演示：批量处理待接入';

  @override
  String get livestockDetailTitle => '牲畜详情';

  @override
  String get livestockBindDevices => '绑定设备';

  @override
  String get livestockHealthData => '健康数据';

  @override
  String dataUpdatedAt(String time) {
    return '数据更新于 $time';
  }

  @override
  String dataRefreshedAt(String time) {
    return '刷新于 $time';
  }

  @override
  String latestDataAt(String time) {
    return '最新数据 $time';
  }

  @override
  String get livestockLocation => '位置信息';

  @override
  String get livestockViewTrajectory => '查看完整轨迹';

  @override
  String get feverWarningTitle => '发热预警';

  @override
  String get feverNoData => '暂无体温异常数据';

  @override
  String get digestiveTitle => '消化管理';

  @override
  String get digestiveNoData => '暂无消化异常数据';

  @override
  String digestiveItemSubtitle(
    String breed,
    String frequency,
    String dropPercent,
  ) {
    return '$breed  蠕动 $frequency次/分  ↓$dropPercent%';
  }

  @override
  String get estrusTitle => '发情识别';

  @override
  String get estrusNoData => '暂无发情数据';

  @override
  String estrusItemSubtitle(String breed, String genderIcon, String stepInfo) {
    return '$breed $genderIcon $stepInfo';
  }

  @override
  String get epidemicTitle => '疫病防控';

  @override
  String get epidemicHerdHealth => '群体健康指标';

  @override
  String get epidemicContactTracing => '接触追踪';

  @override
  String epidemicRiskLevel(String level) {
    return '风险等级: $level';
  }

  @override
  String get epidemicAvgTemperature => '平均体温';

  @override
  String get epidemicAbnormalRate => '异常率';

  @override
  String get epidemicAbnormalCount => '异常数';

  @override
  String get feverDetailTitle => '体温详情';

  @override
  String get feverDetailChartTitle => '72小时温度曲线';

  @override
  String get digestiveDetailTitle => '消化详情';

  @override
  String get digestiveDetailChartTitle => '24小时蠕动曲线';

  @override
  String get digestiveCurrentFreq => '当前频率';

  @override
  String get digestiveBaselineFreq => '基线频率';

  @override
  String get digestiveStatus => '状态';

  @override
  String get digestiveFreqUnit => '次/分';

  @override
  String get digestiveLoadFailed => '蠕动数据加载失败';

  @override
  String get digestiveNoRecords => '暂无蠕动记录';

  @override
  String get digestiveLegendActual => '实测蠕动';

  @override
  String get digestiveLegendBaseline => '基线参考';

  @override
  String get digestiveCapabilityNote => '系统能通知你消化异常，需线下排查确认原因';

  @override
  String get estrusDetailTitle => '发情详情';

  @override
  String get estrusDetailChartTitle => '7天评分趋势';

  @override
  String get devicesManagement => '设备管理';

  @override
  String get deviceSearchHint => '搜索设备编号或 EUI';

  @override
  String deviceSearchResult(Object total) {
    return '搜索结果：$total 条';
  }

  @override
  String get deviceShowAll => '查看全部';

  @override
  String devicePaginationInfo(
    Object currentPage,
    Object totalPages,
    Object total,
  ) {
    return '第 $currentPage / $totalPages 页，共 $total 条';
  }

  @override
  String get devicesAddDemo => '演示：添加新设备待接入';

  @override
  String get devicesNoDevices => '暂无设备';

  @override
  String devicesUnbindDemo(String name) {
    return '演示：解绑 $name';
  }

  @override
  String deviceUnbindConfirm(String name) {
    return '确定要解绑设备 $name 吗？解绑后该设备将不再关联牲畜。';
  }

  @override
  String deviceUnbindSuccess(String name) {
    return '解绑成功：$name';
  }

  @override
  String deviceUnbindFailed(String error) {
    return '解绑失败: $error';
  }

  @override
  String devicesViewLocationDemo(String name) {
    return '演示：查看 $name 位置';
  }

  @override
  String devicesInstallSuccess(String name) {
    return '安装成功：$name';
  }

  @override
  String devicesInstallFailed(String error) {
    return '安装失败: $error';
  }

  @override
  String devicesInstallTo(String name) {
    return '安装到牲畜 — $name';
  }

  @override
  String get devicesNoMatchingLivestock => '无匹配牲畜';

  @override
  String get devicesOverview => '设备概览';

  @override
  String get devicesStatTotal => '总数';

  @override
  String get devicesSearchHint => '搜索设备编号或 EUI';

  @override
  String get devicesNoMatching => '未找到匹配的设备';

  @override
  String get adminAnalytics => '用量分析';

  @override
  String get adminAnalyticsDesc => 'API 调用量统计与趋势分析';

  @override
  String get adminFeatureGates => '功能门控';

  @override
  String get adminFeatureGatesDesc => '管理各等级功能配额';

  @override
  String get adminAuditLog => '审计日志';

  @override
  String get adminAuditLogDesc => '查看系统操作记录';

  @override
  String get adminTileManagement => '瓦片管理';

  @override
  String get adminTileManagementDesc => '管理离线瓦片区域和任务';

  @override
  String get adminTitle => '后台管理';

  @override
  String get adminSubtitle => '管理控制台 - 业务数据与订阅概览';

  @override
  String get fenceFormManualEntry => '手动录入坐标';

  @override
  String get fenceTrackMode => '轨迹采集';

  @override
  String get fenceTrackModeDesc => '沿场地边缘走一圈，自动圈出围栏范围';

  @override
  String get fenceTrackGuide => '沿场地边缘走一圈，拐角和边线附近务必走到；中途走进场地内部无妨';

  @override
  String get fenceTrackStart => '开始采集';

  @override
  String get fenceTrackPause => '暂停';

  @override
  String get fenceTrackResume => '继续';

  @override
  String get fenceTrackFinish => '完成采集';

  @override
  String get fenceTrackDiscard => '放弃轨迹';

  @override
  String fenceTrackPointCount(int count) {
    return '已采 $count 点';
  }

  @override
  String fenceTrackAccuracy(int meters) {
    return '精度 ±${meters}m';
  }

  @override
  String get fenceTrackPermissionDenied => '需要定位权限才能采集轨迹';

  @override
  String get fenceTrackServiceDisabled => '请先开启系统定位服务';

  @override
  String get fenceTrackOpenSettings => '打开系统设置';

  @override
  String get fenceTrackKeepScreenOn => '采集中请保持屏幕常亮';

  @override
  String get fenceTrackTooFewPoints => '有效定位点不足，无法生成围栏';

  @override
  String get fenceTrackDegenerate => '定位点几乎在一条直线上，无法生成围栏范围';

  @override
  String get fenceTrackMultiArea => '检测到多片区域，已取最大一片';

  @override
  String get fenceTrackConvexFallback => '边缘点位较稀疏，已按最简外沿生成，建议修正顶点';

  @override
  String fenceTrackOutliersRemoved(int count) {
    return '已剔除 $count 个漂移点';
  }

  @override
  String fenceTrackVertices(int count) {
    return '围栏顶点：$count 个';
  }

  @override
  String get fenceImportGpxTitle => '导入 GPX 轨迹';

  @override
  String get fenceImportGpxButton => '导入 GPX';

  @override
  String get fenceImportStepUpload => '上传';

  @override
  String get fenceImportStepPreview => '预览';

  @override
  String get fenceImportStepResult => '生成';

  @override
  String get fenceImportPickFile => '选择轨迹文件（GPX / XLSX）';

  @override
  String get fenceImportFormatHint =>
      '支持 RTK 手簿轨迹检验线路 XLSX（A 列名称、H 列坐标）与外部工具导出的 GPX 轨迹（trkpt/rtept），坐标为 WGS-84';

  @override
  String fenceImportGpxFailed(String error) {
    return 'GPX 导入失败: $error';
  }

  @override
  String get fenceImportRawPoints => '原始点数';

  @override
  String get fenceImportCleanPoints => '清洗后点数';

  @override
  String get fenceImportRemovedDuplicates => '合并重复点';

  @override
  String get fenceImportLength => '轨迹全长';

  @override
  String get fenceImportGenerate => '生成围栏范围';

  @override
  String get fenceImportApply => '载入围栏';

  @override
  String get fenceImportMethodConcave => '外包络（贴合边线）';

  @override
  String get fenceImportMethodConvex => '最简外沿（建议修正顶点）';

  @override
  String fenceImportMeters(String length) {
    return '$length m';
  }

  @override
  String get fenceFormApply => '应用';

  @override
  String get fenceFormVersionConflict => '版本冲突';

  @override
  String get fenceFormVersionConflictDesc => '该围栏已被其他操作修改，是否强制覆盖？';

  @override
  String get fenceFormForceUpdate => '强制更新';

  @override
  String fenceFormForceUpdateFailed(String error) {
    return '强制更新失败: $error';
  }

  @override
  String fenceFormSaveFailed(String error) {
    return '保存失败: $error';
  }

  @override
  String get fenceFormRectangle => '矩形';

  @override
  String get fenceFormCircle => '圆形';

  @override
  String get fenceFormPolygon => '多边形';

  @override
  String get fenceFormReset => '重置';

  @override
  String get fenceFormManualInput => '手动录入';

  @override
  String get fenceFormEnableAlarm => '启用告警';

  @override
  String get fenceFormEnableStatus => '启用状态';

  @override
  String get fenceFormSaveFence => '保存围栏';

  @override
  String get b2bRevenueTitle => '对账';

  @override
  String get b2bRevenueNoData => '暂无对账数据，系统将在每月1日自动生成结算周期';

  @override
  String get b2bContractTitle => '合同信息';

  @override
  String get b2bContractTerms => '合同条款';

  @override
  String get b2bContractServiceStatus => '订阅服务状态';

  @override
  String get b2bContractRenew => '联系续签';

  @override
  String get b2bDashboardTitle => '运营概览';

  @override
  String get b2bDashboardMonthlyRevenue => '本月营收';

  @override
  String get b2bDashboardPendingAlerts => '待处理告警';

  @override
  String get b2bDashboardNoPendingAlerts => '暂无待处理告警';

  @override
  String get b2bRevenueDetailConfirmOk => '对账确认成功';

  @override
  String get b2bRevenueDetailConfirmFailed => '确认失败，请重试';

  @override
  String get b2bRevenueDetailTitle => '对账明细';

  @override
  String get b2bRevenueDetailDeviceFee => '设备费用合计';

  @override
  String get b2bRevenueDetailConfirmStatus => '确认状态';

  @override
  String get b2bRevenueDetailConfirmButton => '确认对账';

  @override
  String get b2bFarmCreationEnterName => '请输入牧场名称';

  @override
  String get b2bFarmCreationSelectPoint => '请在地图上选点或输入经纬度';

  @override
  String b2bFarmCreationSuccess(String name) {
    return '牧场「$name」创建成功';
  }

  @override
  String get b2bFarmCreationFailed => '创建失败，请重试';

  @override
  String get b2bFarmCreationTitle => '新建牧场';

  @override
  String get b2bFarmCreationButton => '创建牧场';

  @override
  String get b2bFarmCreationNotSpecified => '— 暂不指定 —';

  @override
  String get b2bFarmCreationUserLoadFailed => '加载用户列表失败';

  @override
  String get b2bFarmCreationSelectTile => '请先选择瓦片区域';

  @override
  String get wizardExitConfirm => '牧场已创建。退出后将进入主页面，您可以稍后设置围栏。';

  @override
  String get wizardContinueSetup => '继续设置';

  @override
  String get wizardNextStep => '下一步';

  @override
  String get wizardEnterRanch => '进入牧场';

  @override
  String get wizardCreateFailedNoId => '创建牧场失败：未获取到牧场ID';

  @override
  String get wizardCreateFailed => '创建牧场失败，请重试';

  @override
  String get wizardFenceMinVertices => '围栏至少需要 3 个顶点';

  @override
  String get wizardSetupLater => '稍后设置';

  @override
  String get subscriptionUpgradeTier => '升级套餐';

  @override
  String get subscriptionRenew => '续费';

  @override
  String get subscriptionConfirmCancel => '确认取消';

  @override
  String get subscriptionCancelWarning => '取消订阅后，当前周期结束后将无法使用付费功能。确定要取消吗？';

  @override
  String get subscriptionKeepSubscription => '暂不取消';

  @override
  String get subscriptionCancelled => '订阅已取消';

  @override
  String get subscriptionCurrentTier => '当前套餐';

  @override
  String get subscriptionSelectTier => '选择此套餐';

  @override
  String get subscriptionRenewNow => '立即续费';

  @override
  String subscriptionUpgradeTo(String tier) {
    return '升级到$tier';
  }

  @override
  String get subFeatureGpsLocation => 'GPS定位';

  @override
  String subFeatureFenceCount(String count) {
    return '电子围栏($count个)';
  }

  @override
  String get subFeatureFenceUnlimited => '电子围栏(不限)';

  @override
  String subFeatureAlertHistoryDays(String count) {
    return '告警历史($count天)';
  }

  @override
  String get subFeatureAlertHistory1Year => '告警历史(1年)';

  @override
  String subFeatureDataRetentionDays(String count) {
    return '数据保留($count天)';
  }

  @override
  String get subFeatureDataRetention365 => '数据保留(365天)';

  @override
  String get subFeatureDataRetention3Year => '数据保留(3年)';

  @override
  String get subFeatureDashboardBasic => '基础看板';

  @override
  String get subFeatureDashboardAdvanced => '高级看板';

  @override
  String get subFeatureTrajectory => '历史轨迹';

  @override
  String get subFeatureDeviceManagement => '设备管理';

  @override
  String get subFeatureHealthScore => '健康评分';

  @override
  String get subFeatureEstrusDetect => '发情检测';

  @override
  String get subFeatureEpidemicAlert => '疫病预警';

  @override
  String get subFeatureDedicatedSupport => '专属客服';

  @override
  String get subFeatureGaitAnalysis => '步态分析';

  @override
  String get subFeatureBehaviorStats => '行为统计';

  @override
  String get subFeatureApiAccess => 'API访问';

  @override
  String get subCurrentTier => '当前套餐';

  @override
  String get subCustomPricing => '按需定价';

  @override
  String subPerHeadMonth(String price) {
    return '$price /头/月';
  }

  @override
  String get subFreeTier => '免费';

  @override
  String subHeadCapBounded(String count) {
    return '≤$count 头';
  }

  @override
  String subHerdBandEntry(String range, String price) {
    return '$range 头 $price';
  }

  @override
  String get subUnitPriceLabel => '档位单价';

  @override
  String subMonthlyFeeRow(String count, String price) {
    return '订阅月费（$count 头 × $price/头/月）';
  }

  @override
  String get subLivestockUnlimited => '不限牲畜数量';

  @override
  String subFeatureCountSuffix(String count) {
    return '等$count项功能';
  }

  @override
  String get subSelectedPlan => '已选择套餐';

  @override
  String get subLivestockCountLabel => '牲畜数量';

  @override
  String get subFeeBreakdown => '费用明细';

  @override
  String subTrialEndsAt(String date, Object days) {
    return '试用期至 $date（剩余$days天）';
  }

  @override
  String subValidUntil(String date) {
    return '有效期至 $date';
  }

  @override
  String subExpiresOn(String date) {
    return '订阅将于 $date 到期';
  }

  @override
  String get subSubscriptionCancelled => '订阅已取消';

  @override
  String get subRenewalUrgent => '您的订阅即将到期';

  @override
  String subTrialRenewHint(String days) {
    return '试用期还有$days天到期，立即续费保留所有数据';
  }

  @override
  String subRenewHint(String days) {
    return '订阅还有$days天到期';
  }

  @override
  String get subSelectPlanHint => '选择适合您牧场的套餐方案';

  @override
  String get subLockedNeedDevice => '该功能需要安装相应设备';

  @override
  String subLockedUpgradeTier(String tier) {
    return '该功能需要升级到$tier';
  }

  @override
  String get subServiceManagement => '订阅服务管理';

  @override
  String get subServiceManagementDesc => '管理所有租户的订阅服务';

  @override
  String get subUnknownService => '未知服务';

  @override
  String subServicePeriod(String start, String end) {
    return '期限: $start ~ $end';
  }

  @override
  String get subTotal => '合计';

  @override
  String subConfirmPay(String amount) {
    return '确认支付 $amount';
  }

  @override
  String subSubscribeSuccess(String tier) {
    return '已成功订阅$tier';
  }

  @override
  String get subSubscribeFailed => '订阅失败，请稍后重试';

  @override
  String get subCancelSubscription => '取消订阅';

  @override
  String get b2bContractNumber => '编号';

  @override
  String get b2bContractSigner => '签约人';

  @override
  String get b2bContractBillingMode => '计费模式';

  @override
  String get b2bContractTierLevel => '套餐等级';

  @override
  String get b2bContractRevenueShare => '分润比例';

  @override
  String get b2bContractEffectiveDate => '生效日期';

  @override
  String get b2bContractExpiryDate => '到期日期';

  @override
  String get b2bContractDeployMode => '部署方式';

  @override
  String get b2bContractDeviceQuota => '设备配额';

  @override
  String get b2bContractHeartbeat => '心跳';

  @override
  String get b2bContractExpiryTime => '到期时间';

  @override
  String get b2bContractContactPlatform => '联系平台';

  @override
  String get b2bContractContactPlatformDesc => '咨询续签或变更';

  @override
  String get b2bContractDownload => '下载合同';

  @override
  String get b2bContractDownloadDesc => '导出 PDF（占位）';

  @override
  String get b2bContractComingSoon => '功能开发中';

  @override
  String get b2bContractChatComingSoon => '在线客服功能即将上线';

  @override
  String get b2bContractPdfComingSoon => '合同 PDF 下载功能即将上线';

  @override
  String get b2bContractGotIt => '知道了';

  @override
  String get b2bContractClose => '关闭';

  @override
  String get b2bContractStatusActive => '生效中';

  @override
  String get b2bContractStatusSuspended => '已暂停';

  @override
  String get b2bContractStatusExpired => '已过期';

  @override
  String get b2bContractModeRevenueShare => '分润模式';

  @override
  String get b2bContractModeLicensed => '授权模式';

  @override
  String get b2bContractDeployCloud => '云端';

  @override
  String get b2bContractDeployOnPremise => '本地部署';

  @override
  String get b2bContractHealthRunning => '正常运行';

  @override
  String get b2bContractHealthDegraded => '性能降级';

  @override
  String get b2bContractHealthDown => '服务中断';

  @override
  String get b2bContractUnknown => '未知';

  @override
  String get b2bContractExpiryLabel => '合同到期日';

  @override
  String b2bContractDaysLeft(String date, Object days) {
    return '$date  ·  剩余 $days 天';
  }

  @override
  String b2bContractExpiredOn(String date) {
    return '$date  ·  已过期';
  }

  @override
  String get subscriptionFeature => '功能';

  @override
  String get subscriptionStatusTrial => '试用中';

  @override
  String get subscriptionStatusActive => '已订阅';

  @override
  String get subscriptionStatusCancelled => '已取消';

  @override
  String get subscriptionStatusExpired => '已过期';

  @override
  String get subscriptionStatusFree => '免费版';

  @override
  String get subscriptionStatusSuspended => '已暂停';

  @override
  String get subscriptionStatusRenewalFailed => '续费失败';

  @override
  String get adminSubscriptionsNoData => '暂无订阅服务';

  @override
  String get adminSubscriptionsRevoke => '撤销';

  @override
  String get adminSubscriptionsRenew => '续期';

  @override
  String get adminApiAuthCreateKey => '创建 Key';

  @override
  String get apiAuthRefresh => '刷新';

  @override
  String get adminApiAuthTenant => '租户';

  @override
  String get adminApiAuthTenantRequired => '请选择该 Key 归属的租户';

  @override
  String get adminApiAuthNoKeys => '暂无 API Key';

  @override
  String get adminApiAuthDescription => '管理 API Key 的创建、启用和撤销';

  @override
  String get adminApiAuthName => '名称';

  @override
  String get adminApiAuthDescriptionOptional => '描述（可选）';

  @override
  String get adminApiAuthScopes => '权限范围:';

  @override
  String get adminApiAuthCreate => '创建';

  @override
  String get adminApiAuthKeyCreated => 'Key 已创建';

  @override
  String get adminApiAuthKeyWarning => '请立即保存此 Key，关闭后将无法再次查看。';

  @override
  String get adminApiAuthSaved => '已保存';

  @override
  String get adminRevenueNoData => '暂无对账周期';

  @override
  String get adminContractActive => '生效中';

  @override
  String get adminContractDraft => '待签署';

  @override
  String get adminContractTerminated => '已终止';

  @override
  String get adminContractTerminate => '终止合同';

  @override
  String get adminContractNoData => '暂无合同';

  @override
  String get adminSubscriptionsTierLabel => '套餐';

  @override
  String get adminSubscriptionsQuotaLabel => '设备配额';

  @override
  String get adminApiAuthPrefixLabel => '前缀';

  @override
  String get fenceUnsavedTitle => '有未保存修改';

  @override
  String get fenceUnsavedMessage => '你有未保存的边界修改。请选择下一步。';

  @override
  String get fenceUnsavedContinue => '继续编辑';

  @override
  String get fenceUnsavedDiscard => '放弃更改';

  @override
  String get fenceUnsavedSaveExit => '保存并退出';

  @override
  String get tenantAdjustLicenseTitle => '调整 License 配额';

  @override
  String tenantAdjustLicenseUsed(String used) {
    return '当前已使用：$used';
  }

  @override
  String get tenantAdjustLicenseNew => '新 License 配额';

  @override
  String get tenantAdjustLicenseConfirm => '确认调整';

  @override
  String get tenantDeleteTitle => '删除租户';

  @override
  String tenantDeleteMessage(String name) {
    return '即将删除租户「$name」。该操作不可撤销。';
  }

  @override
  String get tenantDeleteReason => '删除原因';

  @override
  String get ranchHealthLatestAlerts => '最新告警';

  @override
  String ranchHealthAllRead(String count) {
    return '全部已读 ($count)';
  }

  @override
  String ranchHealthDismissed(String count) {
    return '已忽略 ($count)';
  }

  @override
  String get ranchHealthIgnoreAlert => '忽略此告警';

  @override
  String get ranchHealthFenceInfo => '围栏信息';

  @override
  String get ranchHealthDetail => '健康详情';

  @override
  String ranchHealthDetailLink(String type) {
    return '$type详情';
  }

  @override
  String get ranchLivestockDetailBtn => '详情';

  @override
  String get ranchLivestockRelatedAlerts => '相关告警';

  @override
  String get tenantLicenseInvalidInteger => '请输入非负整数';

  @override
  String tenantLicenseBelowUsed(String used) {
    return '新配额不能小于当前已使用量（$used）';
  }

  @override
  String get tenantDeleteReasonRequired => '请输入删除原因';

  @override
  String get deviceInstallTo => '安装到牲畜';

  @override
  String get deviceActivate => '激活';

  @override
  String deviceActivateSuccess(String name) {
    return '激活成功：$name';
  }

  @override
  String deviceActivateFailed(String error) {
    return '激活失败: $error';
  }

  @override
  String get deviceUnbind => '解绑';

  @override
  String get deviceDeleteConfirmTitle => '删除设备';

  @override
  String get deviceDeleteConfirmContent =>
      '确定要删除该设备吗？删除后设备将从列表移除，历史数据保留；重新添加同 EUI 的设备时会自动恢复原记录。';

  @override
  String get deviceDeleteSuccess => '设备已删除';

  @override
  String deviceDeleteFailed(String error) {
    return '删除设备失败: $error';
  }

  @override
  String get deviceViewLocation => '查看位置';

  @override
  String get deviceViewHealth => '查看设备数据';

  @override
  String get deviceViewTrajectory => '查看轨迹';

  @override
  String get offlineTileNoRegions => '暂无可用离线地图';

  @override
  String get offlineTileGenerate => '生成离线地图';

  @override
  String get offlineTileGeneratingHint => '已请求生成，预计数分钟后完成，请稍后重新进入本页查看';

  @override
  String get offlineTileRecheck => '重新检测';

  @override
  String offlineTileRegionsAvailable(String count) {
    return '可用区域（$count）';
  }

  @override
  String get workerNewWorker => '新建牧工';

  @override
  String get workerName => '姓名';

  @override
  String get workerInitPassword => '初始密码';

  @override
  String get workerCreateSuccess => '牧工创建成功';

  @override
  String workerCreateFailed(String error) {
    return '创建失败: $error';
  }

  @override
  String fenceConflictTitle(String name) {
    return '围栏冲突: $name';
  }

  @override
  String get fenceConflictDiscardMine => '放弃我的修改';

  @override
  String get fenceConflictOverwrite => '覆盖服务端版本';

  @override
  String fenceConflictServerVersion(String version) {
    return '服务端版本 (v$version)';
  }

  @override
  String get fenceConflictLocalVersion => '您的修改 (离线编辑)';

  @override
  String get offlineTileTitle => '离线地图管理';

  @override
  String get offlineTileDownload => '下载';

  @override
  String offlineTileDownloading(String region) {
    return '正在下载 $region...';
  }

  @override
  String offlineTileDownloadFailed(String error) {
    return '下载失败：$error';
  }

  @override
  String get offlineTileDownloadSuccess => '下载完成';

  @override
  String offlineTileDownloadedNamed(String region) {
    return '已下载 $region';
  }

  @override
  String get offlineTileWebHint => '网页版地图始终在线可用；离线包下载请使用移动端 App';

  @override
  String get offlineTileDelete => '删除';

  @override
  String get offlineTileDeleteConfirm => '确定删除此离线地图？删除后需要重新下载才能离线使用。';

  @override
  String offlineTileStorageUsed(String used) {
    return '已用空间：$used';
  }

  @override
  String offlineTileDownloadedRegions(String count) {
    return '已下载（$count）';
  }

  @override
  String get offlineTileCancel => '取消';

  @override
  String get offlineTileRedownload => '更新';

  @override
  String get offlineTileNoDownloaded => '尚未下载任何离线地图';

  @override
  String get workerAddWorker => '添加牧工';

  @override
  String get workerNoFarm => '暂无可管理牧场';

  @override
  String get workerNoFarmDesc => '当前账号尚未选择牧场。';

  @override
  String get workerNoWorkers => '暂无牧工';

  @override
  String get workerNoWorkersDesc => '点击右上角添加牧工';

  @override
  String get workerLoadFailed => '牧工加载失败';

  @override
  String get workerNameRequired => '姓名不能为空';

  @override
  String get workerPhoneRequired => '手机号不能为空';

  @override
  String get workerPasswordMinLength => '密码至少3位';

  @override
  String get auditLogTitle => '审计日志';

  @override
  String get auditLogOperationType => '操作类型';

  @override
  String get auditLogQuery => '查询';

  @override
  String get auditLogClearRange => '清除时间范围';

  @override
  String get auditLogNoData => '暂无审计日志';

  @override
  String auditLogTotalCount(String count) {
    return '共 $count 条';
  }

  @override
  String get auditLogDetailEventId => '事件ID';

  @override
  String get auditLogDetailEventType => '事件类型';

  @override
  String get auditLogDetailDetails => '详情';

  @override
  String get tileAdminTitle => '瓦片管理';

  @override
  String get tileAdminNoRegions => '暂无瓦片区域';

  @override
  String get tileAdminNoTasks => '暂无瓦片任务';

  @override
  String get tileAdminNoFarmTiles => '暂无牧场瓦片分配';

  @override
  String tileAdminStatusInfo(String status, String tiles, String size) {
    return '状态: $status | 瓦片: $tiles | ${size}MB';
  }

  @override
  String tileAdminRegionInfo(String region, String status) {
    return '区域: $region | 状态: $status';
  }

  @override
  String get featureGateTitle => '功能门控管理';

  @override
  String get featureGateNoData => '该等级暂无功能门控';

  @override
  String get featureGateLimit => '限额';

  @override
  String get featureGateRetentionDays => '保留天数';

  @override
  String featureGateUpdated(String key) {
    return '$key 已更新';
  }

  @override
  String get featureGateTierBasic => '基础版';

  @override
  String get featureGateTierStandard => '标准版';

  @override
  String get featureGateTierPremium => '高级版';

  @override
  String get featureGateTierEnterprise => '企业版';

  @override
  String get featureGateCatPlatform => '平台功能';

  @override
  String get featureGateCatHealth => '健康模块';

  @override
  String get featureGateUnitHead => '头';

  @override
  String get featureGateUnitCount => '个';

  @override
  String get featureGateUnitPerson => '人';

  @override
  String get featureGateUnitDay => '天';

  @override
  String get platformLockedTilePolicy => '锁定瓷片显示策略';

  @override
  String get platformLockedTilePolicyShow => '显示锁定瓷片';

  @override
  String get platformLockedTilePolicyHide => '隐藏锁定瓷片';

  @override
  String get platformLockedTilePolicySaved => '锁定瓷片显示策略已更新';

  @override
  String get platformLockedTilePolicySaveFailed => '保存失败';

  @override
  String get gateTypeNone => '无限制';

  @override
  String get gateTypeLimit => '配额';

  @override
  String get gateTypeLock => '锁定';

  @override
  String get gateTypeLockOpen => '已解锁';

  @override
  String get gateTypeFilter => '范围';

  @override
  String get featLivestockManagement => '牲畜管理';

  @override
  String get featFenceManagement => '围栏管理';

  @override
  String get featAlertManagement => '告警管理';

  @override
  String get featWorkerManagement => '牧工管理';

  @override
  String get featAdvancedAnalytics => '高级分析';

  @override
  String get featApiAccess => 'API 访问';

  @override
  String get featHealthMonitoring => '健康监控';

  @override
  String get featTemperatureMonitor => '温度监控';

  @override
  String get featPeristalticMonitor => '蠕动监控';

  @override
  String get featHealthScore => '健康评分';

  @override
  String get featEstrusDetect => '发情检测';

  @override
  String get featEpidemicAlert => '疫情预警';

  @override
  String get featCalvingWarning => '分娩预警';

  @override
  String get analyticsTitle => '用量分析';

  @override
  String get analyticsSelectRange => '选择范围';

  @override
  String get checkoutTitle => '确认支付';

  @override
  String get checkoutLivestockCount => '请输入牲畜数量';

  @override
  String get checkoutHeadUnit => '头';

  @override
  String get planTitle => '选择套餐';

  @override
  String get farmCreationLatLabel => '纬度 (WGS-84)';

  @override
  String get farmCreationLatHint => '选区域后自动填充';

  @override
  String get farmCreationLngLabel => '经度 (WGS-84)';

  @override
  String get farmCreationLngHint => '选区域后自动填充';

  @override
  String get farmCreationNameLabel => '牧场名称 *';

  @override
  String get farmCreationNameHint => '请输入牧场名称';

  @override
  String get farmCreationOwnerLabel => '负责人';

  @override
  String get farmCreationOwnerHint => '选择 owner（可选）';

  @override
  String get farmCreationAreaLabel => '面积（公顷）';

  @override
  String get farmCreationAreaHint => '选填';

  @override
  String get farmCreationTileLabel => '瓦片区域';

  @override
  String get farmCreationTileHint => '选择离线瓦片区域';

  @override
  String get alertSummaryTitle => '告警摘要';

  @override
  String alertSummaryCount(String count) {
    return '共 $count 条';
  }

  @override
  String get commonNoData => '暂无数据';

  @override
  String get tileAdminRegionsTab => '区域管理';

  @override
  String get tileAdminTasksTab => '任务管理';

  @override
  String get tileAdminFarmTab => '牧场分配';

  @override
  String get tileAdminCreateTask => '新建瓦片任务';

  @override
  String get tileAdminReload => '重新加载';

  @override
  String get tileAdminRegionNameLabel => '区域名称';

  @override
  String get tileAdminBoundsHint => '范围：最小经度, 最小纬度, 最大经度, 最大纬度';

  @override
  String get tileAdminMinZoomLabel => '最小层级';

  @override
  String get tileAdminMaxZoomLabel => '最大层级';

  @override
  String get tileAdminCreateSuccess => '任务已创建，后台 worker 将自动生成瓦片';

  @override
  String get tileAdminCreateFailed => '创建失败';

  @override
  String get tileAdminTaskPending => '等待 worker 处理';

  @override
  String get tileAdminTilesUnit => '瓦片';

  @override
  String get tileAdminErrorPrefix => '错误：';

  @override
  String tileAdminRunningFor(String duration) {
    return '已运行 $duration';
  }

  @override
  String tileAdminDuration(String duration) {
    return '用时 $duration';
  }

  @override
  String get b2bFarmListTitle => '旗下牧场';

  @override
  String get b2bFarmListOptional => '以下选填';

  @override
  String get b2bFarmEditName => '编辑牧场名称';

  @override
  String get b2bFarmNotAssigned => '未指定';

  @override
  String b2bFarmCurrentOwner(String name) {
    return '当前负责人: $name';
  }

  @override
  String get b2bFarmNewOwner => '新负责人';

  @override
  String get b2bFarmConfirmChange => '确认变更';

  @override
  String b2bFarmChangeSuccess(String farm, String owner) {
    return '「$farm」负责人已变更为 $owner';
  }

  @override
  String b2bFarmRenameDemo(String name) {
    return '「$name」重命名功能开发中';
  }

  @override
  String get b2bFarmStatDevice => '设备';

  @override
  String get b2bFarmStatRanch => '牧场';

  @override
  String get b2bWorkerEditFarmInfo => '编辑牧场信息';

  @override
  String get b2bWorkerFarmUpdated => '牧场信息已更新';

  @override
  String get b2bWorkerAssign => '分配';

  @override
  String get b2bWorkerAssignTitle => '分配牧工';

  @override
  String get b2bWorkerAssignNone => '没有可分配的牧工，请先点击「添加牧工」创建';

  @override
  String b2bWorkerAssignConfirm(String count) {
    return '确认分配 ($count)';
  }

  @override
  String get b2bWorkerRemoveTitle => '移除牧工';

  @override
  String b2bWorkerRemoveConfirm(String name, String farm) {
    return '确定将「$name」从「$farm」移除？';
  }

  @override
  String get b2bWorkerConfirm => '确认';

  @override
  String b2bWorkerCreated(String name) {
    return '牧工「$name」已创建并分配';
  }

  @override
  String get b2bWorkerUpdated => '牧工信息已更新';

  @override
  String get b2bWorkerResetPwd => '重置密码';

  @override
  String b2bWorkerResetPwdTitle(String name) {
    return '重置「$name」密码';
  }

  @override
  String get b2bWorkerNewPassword => '新密码';

  @override
  String get b2bWorkerConfirmReset => '确认重置';

  @override
  String get b2bWorkerPwdReset => '密码已重置';

  @override
  String get subComparisonTitle => '功能对比';

  @override
  String get cmpFeatureFence => '电子围栏';

  @override
  String get cmpFeatureTempMonitor => '瘤胃温度监测';

  @override
  String get cmpFeaturePeristalticMonitor => '瘤胃蠕动监测';

  @override
  String get cmpFeatureStats => '数据统计';

  @override
  String get cmpFeatureDashboard => '看板概览';

  @override
  String get cmpFeatureDataRetention => '数据保留';

  @override
  String get cmpFeatureAlertHistory => '告警历史';

  @override
  String get cmpFeatureLivestockDetail => '牲畜详情';

  @override
  String get cmpFeatureProfile => '个人中心';

  @override
  String get cmpFeatureTenantAdmin => '租户管理';

  @override
  String cmpCellYears(String count) {
    return '$count年';
  }

  @override
  String cmpCellDays(String count) {
    return '$count天';
  }

  @override
  String get cmpCellLifetime => '永久';

  @override
  String cmpCellItems(String count) {
    return '$count项';
  }

  @override
  String get fenceEditExit => '退出编辑';

  @override
  String get fenceEditToolMoveVertex => '拖点';

  @override
  String get fenceEditToolInsertVertex => '插点';

  @override
  String get fenceEditToolDeleteVertex => '删点';

  @override
  String get fenceEditToolTranslate => '平移';

  @override
  String fenceEditTitle(String name) {
    return '编辑围栏：$name';
  }

  @override
  String get fenceEditUndo => '撤销';

  @override
  String get fenceEditRedo => '重做';

  @override
  String get fenceFormEditTitle => '编辑围栏';

  @override
  String get fenceFormNewTitle => '新建围栏';

  @override
  String get fenceFormName => '围栏名称';

  @override
  String get fenceFormNameRequired => '请输入围栏名称';

  @override
  String get fenceFormType => '围栏类型';

  @override
  String fenceFormArea(String area) {
    return '面积：$area 公顷';
  }

  @override
  String fenceFormFinishDraw(String count) {
    return '完成绘制（$count个顶点）';
  }

  @override
  String get fenceFormDrawEnd => '结束';

  @override
  String get fenceFormDrawStart => '开始绘制';

  @override
  String get fenceFormBannerDragHint => '松开鼠标或手指完成绘制';

  @override
  String get fenceFormBannerStartHint => '在地图上拖拽以画出范围';

  @override
  String get fenceFormBannerPolyContinue => '可继续点击添加顶点，或点下方「完成绘制」结束';

  @override
  String get fenceFormBannerPolyStart => '点击地图添加顶点（至少3个）';

  @override
  String get fenceFormLocate => '定位到当前位置';

  @override
  String get fenceFormLocateFailed => '定位失败，请检查设备定位是否可用';

  @override
  String get fenceFormLocatePermissionDenied => '未获得定位权限，请在系统设置中开启';

  @override
  String get fenceFormFooterHint => '点击地图右上角「开始绘制」后在地图上设置范围，或用手动录入';

  @override
  String get fenceFormFooterDrag => '绘制模式：地图不可拖动；拖拽画出范围后松手完成';

  @override
  String get fenceFormFooterPoly => '绘制模式：点击添加顶点；移动指针可预览连线（多边形）';

  @override
  String get fenceFormManualRectHint => '请输入2个对角顶点（纬度,经度）';

  @override
  String get fenceFormManualCircleHint => '请输入圆心和边界点（纬度,经度），共2行';

  @override
  String get fenceFormManualPolyHint => '请输入各顶点坐标（至少3个），每行一个';

  @override
  String fenceFormManualMinPoints(String count) {
    return '至少需要 $count 个有效坐标点';
  }

  @override
  String get fenceSelectFence => '选择围栏';

  @override
  String fenceHeadCount(String count) {
    return '$count头';
  }

  @override
  String get fenceTemplateTitle => '围栏模板';

  @override
  String get fenceTemplateDesc => '快速生成常用围栏形状，可继续手动调整';

  @override
  String get fenceTemplateRectangle => '矩形区域';

  @override
  String get fenceTemplateCircle => '圆形区域';

  @override
  String get fenceLoadFailed => '围栏加载失败';

  @override
  String get fenceBoundaryMinPoints => '边界至少需要 3 个点';

  @override
  String get fenceBoundaryNoDuplicates => '边界不能有连续重复点';

  @override
  String get fenceBoundaryAreaPositive => '边界面积必须大于 0';

  @override
  String get fenceBoundaryNoSelfIntersect => '边界不能自交';

  @override
  String get fenceUnnamed => '未命名';

  @override
  String get alertCenterTitle => '告警中心';

  @override
  String get alertCenterDesc => '聚焦围栏越界、设备低电、信号丢失三类 P0 告警。';

  @override
  String get alertChipFenceBreach => '越界告警';

  @override
  String get alertChipBatteryLow => '电池低电';

  @override
  String get alertChipSignalLost => '信号丢失';

  @override
  String get alertStageActive => '活跃';

  @override
  String get alertStageDismissed => '已忽略';

  @override
  String get alertStageAutoResolved => '已自动解除';

  @override
  String get alertP0FenceBreachDetail => '耳标-001 · 北区围栏 · 距边界 24m';

  @override
  String get alertP0BatteryLowDetail => '设备-045 · 电量 12% · 建议今日更换';

  @override
  String get alertP0SignalLostDetail => '耳标-023 · 失联 18 分钟 · 最后位置东坡';

  @override
  String get b2bTabKpi => 'KPI 看板';

  @override
  String get b2bTabAlertActivity => '告警动态';

  @override
  String get b2bStatSubFarms => '旗下牧场';

  @override
  String get b2bStatLivestockTotal => '牲畜总数';

  @override
  String get b2bStatWorkers => '总牧工';

  @override
  String get b2bStatDeviceOnlineRate => '设备在线率';

  @override
  String get b2bStatDeviceTotal => '设备总数';

  @override
  String get b2bNavLinkDevices => '设备';

  @override
  String get b2bNavLinkContracts => '合同';

  @override
  String get b2bNavLinkRevenue => '对账';

  @override
  String get b2bContractActive => '合同有效';

  @override
  String get b2bContractPendingRenew => '合同待续';

  @override
  String get b2bUnknownFarm => '未知牧场';

  @override
  String get b2bAlertTypeDefault => '告警';

  @override
  String get b2bAlertTypeFenceBreach => '围栏越界';

  @override
  String get b2bAlertTypeHealth => '健康异常';

  @override
  String get b2bAlertTypeDeviceOffline => '设备离线';

  @override
  String b2bLivestockLabel(String id) {
    return '牲畜 #$id';
  }

  @override
  String get alertFilterPending => '未处理';

  @override
  String get alertFilterHandled => '已处理';

  @override
  String get feverCurrentTemp => '当前温度';

  @override
  String get feverBaselineTemp => '基线温度';

  @override
  String get feverStatus => '状态';

  @override
  String get feverCapabilityNote => '系统能通知你体温异常，需线下排查确认原因';

  @override
  String get feverDurationChartTitle => '发热持续时长分析';

  @override
  String get feverDurationChartSubtitle => '每日超阈值(>39.5°C)持续小时数';

  @override
  String get digestiveHeatmapTitle => '24h 蠕动强度热力图';

  @override
  String get digestiveHeatmapSubtitle => '颜色越深 = 强度越低（异常区域高亮红色）';

  @override
  String get estrusLockedTitle => '发情检测详情';

  @override
  String get estrusCapabilityNote => '系统能检测发情高分牲畜，建议人工确认';

  @override
  String get metricScore => '评分';

  @override
  String get metricStepIncrease => '步数增幅';

  @override
  String get metricTempDelta => '温差';

  @override
  String get epidemicContactTitle => '疫情接触追踪';

  @override
  String get epidemicContactLockedMsg => '疫情接触追踪需要 Premium 及以上订阅';

  @override
  String get epidemicContactUpgrade => '升级到 Premium';

  @override
  String get epidemicNoContacts => '暂无接触记录';

  @override
  String get epidemicSourceInfected => '已确认染病';

  @override
  String get epidemicNotMarked => '未标记';

  @override
  String get epidemicMarkedAt => '标记时间';

  @override
  String get epidemicUnknown => '未知';

  @override
  String get epidemicRiskFormula =>
      '风险评分 = 时间衰减(40%) + 接触距离(35%) + 持续时长(25%)。≥70高风险，40-69中风险，<40低风险。';

  @override
  String get epidemicNetworkGraph => '接触链拓扑图';

  @override
  String get riskHigh => '高风险';

  @override
  String get riskMedium => '中风险';

  @override
  String get riskLow => '低风险';

  @override
  String get contactWindow24h => '24小时内接触';

  @override
  String get contactWindow48h => '48小时内接触';

  @override
  String get contactWindow72h => '72小时内接触';

  @override
  String get contactCountSuffix => '头';

  @override
  String get contactScoreLabel => '评分';

  @override
  String get contactDistance => '距离';

  @override
  String get contactDuration => '持续';

  @override
  String get contactFactorTime => '时间';

  @override
  String get contactFactorDistance => '距离';

  @override
  String get contactFactorDuration => '时长';

  @override
  String get epidemicContactNote =>
      '基于GPS轨迹时空交叉分析，自动识别72小时内与染病牲畜密切接触的个体并评估感染风险。';

  @override
  String get viewContactTracing => '查看接触追踪详情';

  @override
  String epidemicWorkbenchSynced(int hours, String time) {
    return '风险模型 ${hours}h · 同步 $time';
  }

  @override
  String get epidemicTabDisposition => '处置';

  @override
  String get epidemicTabRecords => '记录';

  @override
  String get epidemicTabNetwork => '链路';

  @override
  String get epidemicSuspectedSource => '疑似源头';

  @override
  String get epidemicContactLivestockCount => '接触牛只';

  @override
  String get epidemicCriticalDispositionCount => '一级处置';

  @override
  String get epidemicMostRecentContact => '最近接触';

  @override
  String get epidemicMinutesShort => 'min';

  @override
  String get epidemicDispositionQueueTitle => '处置分级队列';

  @override
  String get epidemicTierSortHint => '先按处置等级，再按风险和时间';

  @override
  String get epidemicTierCritical => '一级 · 立即隔离';

  @override
  String get epidemicTierObservation => '二级 · 重点观察';

  @override
  String get epidemicTierTracking => '三级 · 常规追踪';

  @override
  String get epidemicTierArchive => '四级 · 归档备查';

  @override
  String get epidemicTierCriticalAction => '2 小时内隔离并通知兽医';

  @override
  String get epidemicTierObservationAction => '24 小时内完成健康复核';

  @override
  String get epidemicTierTrackingAction => '72 小时内持续核对接触';

  @override
  String get epidemicTierArchiveAction => '暂无即时动作，保留证据';

  @override
  String get epidemicHeadSuffix => '头';

  @override
  String get epidemicLivestockLabel => '牛只';

  @override
  String get epidemicContactCattle => '接触牛';

  @override
  String get epidemicMaxRisk => '最高风险';

  @override
  String get epidemicTemperature => '体温';

  @override
  String epidemicShowEvidence(int count) {
    return '接触证据 · $count 条';
  }

  @override
  String get epidemicHideEvidence => '收起接触证据';

  @override
  String epidemicLastSeenMinutes(int minutes) {
    return '最近接触 $minutes 分钟前';
  }

  @override
  String get epidemicContactNetworkAction => '传播链';

  @override
  String get epidemicActionIsolateVet => '隔离并通知兽医';

  @override
  String get epidemicActionImmediateCheck => '立即检查';

  @override
  String get epidemicActionMarkObservation => '标记观察';

  @override
  String get epidemicActionContinueTracing => '继续追踪';

  @override
  String get epidemicActionArchive => '归档备查';

  @override
  String get epidemicRecordTriageTitle => '接触记录分诊';

  @override
  String get epidemicRiskSortHint => '按风险分数排序';

  @override
  String epidemicWindowHours(int hours) {
    return '${hours}h';
  }

  @override
  String get epidemicWindowAll => '全部';

  @override
  String get epidemicDistance => '距离';

  @override
  String get epidemicDuration => '持续';

  @override
  String get epidemicDispositionByLivestock => '按牛只处置';

  @override
  String get epidemicFirstLayer => '第一层接触';

  @override
  String get epidemicTapNodeHint => '点击节点查看详情';

  @override
  String get epidemicHighRiskPaths => '高风险路径';

  @override
  String get epidemicSpreadHint => '用于判断扩散方向';

  @override
  String get epidemicCumulativeRisk => '累计风险';

  @override
  String get epidemicFactorFresh => '24小时内';

  @override
  String get epidemicFactorRecent => '48小时内';

  @override
  String get epidemicFactorNear => '近距离';

  @override
  String get epidemicFactorModerateDistance => '中等距离';

  @override
  String get epidemicFactorLongDuration => '接触久';

  @override
  String get epidemicFactorMediumDuration => '中等时长';

  @override
  String get epidemicReasonDirectSource => '直接接触源头';

  @override
  String get epidemicReasonPathExposure => '存在路径暴露';

  @override
  String get epidemicReasonHealthAbnormal => '健康异常';

  @override
  String get epidemicFilter => '筛选';

  @override
  String get epidemicEmergencyReport => '生成应急报告';

  @override
  String get epidemicInvestigationReport => '生成调查报告';

  @override
  String get livestockBreed => '品种';

  @override
  String get livestockAgeMonthsLabel => '月龄';

  @override
  String livestockAgeMonthsValue(int count) {
    return '$count 个月';
  }

  @override
  String get livestockWeight => '体重';

  @override
  String deviceBatteryValue(int percent) {
    return '电量 $percent%';
  }

  @override
  String deviceSignalValue(String value) {
    return '信号 $value';
  }

  @override
  String get livestockBodyTemp => '体温';

  @override
  String get livestockActivity => '活动量';

  @override
  String get activityStatusNormal => '正常';

  @override
  String get activityStatusElevated => '偏高';

  @override
  String get activityStatusLow => '偏低';

  @override
  String get activityStatusAbnormal => '异常';

  @override
  String get tempStatusNormal => '正常';

  @override
  String get tempStatusElevated => '偏高';

  @override
  String get tempStatusFever => '发热';

  @override
  String get tempStatusCritical => '危重';

  @override
  String get motilityStatusNormal => '正常';

  @override
  String get motilityStatusLow => '偏低';

  @override
  String get motilityStatusAbnormal => '异常';

  @override
  String get livestockRumination => '反刍频率';

  @override
  String livestockRuminationValue(String value) {
    return '$value 次/分';
  }

  @override
  String get feverLoadFailed => '体温数据加载失败';

  @override
  String get feverNoRecords => '暂无体温记录';

  @override
  String get feverLegendActual => '实测体温';

  @override
  String get feverLegendBaseline => '基线参考';

  @override
  String get estrusLoadFailed => '发情数据加载失败';

  @override
  String get estrusNoScores => '暂无发情评分';

  @override
  String get estrusLegendScore => '发情评分';

  @override
  String get estrusLegendThreshold => '配种阈值';

  @override
  String livestockLastLocation(String location) {
    return '最近位置：$location';
  }

  @override
  String get aiAnomalyTitle => 'AI 异常检测';

  @override
  String get aiAnomalyScoreLabel => '异常指数';

  @override
  String get aiAnomalyTypeNormal => '正常';

  @override
  String get aiAnomalyTypeCircadian => '节律紊乱';

  @override
  String get aiAnomalyTypeAbrupt => '突变';

  @override
  String get aiAnomalyTypeMultivariate => '多维联合异常';

  @override
  String get aiAnomalyNoData => '暂无异常数据';

  @override
  String get aiAnomalyEffSamples => '有效样本';

  @override
  String get aiAnomalyAssessedAt => '评估方式';

  @override
  String get aiAnomalyViewHistory => '异常指数趋势';

  @override
  String get aiAnomalyAlertThreshold => '告警阈值';

  @override
  String get aiAnomalyRuleAlerts => '规则告警';

  @override
  String get aiAnomalyAiAlerts => 'AI 异常';

  @override
  String get aiAnomalyOverview => 'AI 异常概览';

  @override
  String get aiAnomalyAvgScore => '平均指数';

  @override
  String get aiAnomalyAnomalyCount => '异常数量';

  @override
  String get livestockListTitle => '牲畜管理';

  @override
  String livestockSearchResult(Object total) {
    return '搜索结果：$total 条';
  }

  @override
  String get livestockShowAll => '查看全部';

  @override
  String get livestockSearchHint => '搜索编号或品种';

  @override
  String get livestockEmpty => '暂无牲畜';

  @override
  String get livestockSearchEmpty => '未找到匹配的牲畜';

  @override
  String livestockPaginationInfo(
    Object currentPage,
    Object totalPages,
    Object total,
  ) {
    return '第 $currentPage / $totalPages 页，共 $total 条';
  }

  @override
  String get livestockAddNew => '新增牲畜';

  @override
  String get livestockEdit => '编辑牲畜';

  @override
  String get livestockFormFieldCode => '编号';

  @override
  String get livestockFormFieldBreed => '品种';

  @override
  String get livestockFormFieldGender => '性别';

  @override
  String get livestockFormFieldBirthDate => '出生日期';

  @override
  String get livestockFormFieldWeight => '体重';

  @override
  String get livestockCreateSuccess => '牲畜创建成功';

  @override
  String get livestockUpdateSuccess => '牲畜更新成功';

  @override
  String get livestockBreedAngus => '安格斯';

  @override
  String get livestockBreedWagyu => '和牛';

  @override
  String get livestockBreedSimmental => '西门塔尔';

  @override
  String get livestockBreedLimousin => '利木赞';

  @override
  String get livestockBreedOther => '其他';

  @override
  String get livestockGenderMale => '公';

  @override
  String get livestockGenderFemale => '母';

  @override
  String get deviceRegisterTitle => '注册设备';

  @override
  String get deviceEditTitle => '编辑设备';

  @override
  String get deviceFormFieldCode => '设备编号';

  @override
  String get deviceFormFieldDevEui => 'LoRa EUI（选填）';

  @override
  String get deviceRegisterSuccess => '设备注册成功';

  @override
  String get deviceUpdateSuccess => '设备更新成功';

  @override
  String get installBindDevice => '绑定设备';

  @override
  String get installSelectDevice => '选择设备';

  @override
  String get installNoAvailableDevices => '没有可用设备';

  @override
  String get installSuccess => '安装成功';

  @override
  String get installSearchHint => '搜索设备名称 / 设备号 / EUI';

  @override
  String get installNoSearchMatch => '无匹配设备';

  @override
  String get installUnbind => '解绑';

  @override
  String get installUnbindConfirmTitle => '确认解绑？';

  @override
  String installUnbindConfirmMsg(String deviceName) {
    return '确定要将设备 $deviceName 与该牲畜解绑吗？解绑后设备可重新绑定到其他牲畜。';
  }

  @override
  String get installUnbindSuccess => '解绑成功';

  @override
  String get livestockNoDeviceBound => '未绑定设备';

  @override
  String get livestockDeleteConfirmTitle => '确认删除？';

  @override
  String get livestockDeleteConfirmMsg => '删除后将无法恢复。';

  @override
  String livestockDeleteDeviceUnbind(String deviceName) {
    return '设备 $deviceName 将自动解绑';
  }

  @override
  String get livestockDeleteArchiveNote => '历史健康数据和轨迹将归档保留';

  @override
  String get livestockDeleted => '已删除，设备已自动解绑';

  @override
  String get livestockSiteInfoLabel => '所属预警区域';

  @override
  String get livestockSiteUnassignedValue => '未分配';

  @override
  String get livestockSiteAssignAction => '分配区域';

  @override
  String get livestockSiteChangeAction => '更换区域';

  @override
  String get livestockSiteRemoveAction => '移出区域';

  @override
  String get livestockSiteSelectTitle => '选择预警区域';

  @override
  String get livestockSiteSelectNote => '仅显示启用中的预警区域';

  @override
  String get livestockSiteSelectEmpty => '暂无可用预警区域';

  @override
  String get livestockSiteCurrentTag => '当前';

  @override
  String get livestockSiteRemoveConfirmTitle => '移出预警区域？';

  @override
  String get livestockSiteRemoveConfirmMsg =>
      '确定要将该牲畜移出当前预警区域吗？移出后其进行中的围栏告警会立即收口。';

  @override
  String get livestockSiteAssignSuccess => '已分配到预警区域';

  @override
  String get livestockSiteRemoveSuccess => '已移出预警区域';

  @override
  String get livestockSiteAddLivestock => '添加牲畜到本区域';

  @override
  String get livestockSitePickTitle => '选择要添加的牲畜';

  @override
  String get livestockSitePickSearchHint => '搜索耳标号';

  @override
  String get livestockSitePickNoMatch => '无匹配牲畜';

  @override
  String get livestockSitePickEmpty => '本牧场暂无其他牲畜';

  @override
  String livestockSitePickCurrentSite(String siteName) {
    return '当前：$siteName';
  }

  @override
  String livestockSiteAddSelected(int count) {
    return '添加所选 $count 头';
  }

  @override
  String livestockSiteAddSuccess(int count) {
    return '已添加 $count 头牲畜到本区域';
  }

  @override
  String get livestockTrajectoryTitle => '移动轨迹';

  @override
  String get livestockTrajectoryPoints => '轨迹点数';

  @override
  String get livestockTrajectoryDistance => '移动距离';

  @override
  String get livestockTrajectoryRange => '活动范围';

  @override
  String get livestockTrajectoryEmpty => '暂无轨迹数据';

  @override
  String get livestockTrajectoryNoGps => '请先绑定 GPS 设备';

  @override
  String get livestockTrajectoryCurrentTime => '当前';

  @override
  String get livestockTrajectoryRange24h => '最近24小时';

  @override
  String get livestockTrajectoryRange7d => '最近7天';

  @override
  String get livestockTrajectoryRange30d => '最近30天';

  @override
  String get livestockTrajectoryRangeCustom => '自定义日期';

  @override
  String livestockTrajectoryRangeCustomDates(Object start, Object end) {
    return '$start ~ $end';
  }

  @override
  String get livestockTrajectoryFollow => '跟随';

  @override
  String get livestockTrajectoryFitAll => '全览';

  @override
  String get livestockTrajectoryPointUnit => '点';

  @override
  String get livestockTrajectoryAccuracy => '精度';

  @override
  String get livestockTrajectoryLoading => '加载轨迹数据…';

  @override
  String get livestockTrajectoryPlay => '播放';

  @override
  String get livestockTrajectoryPause => '暂停';

  @override
  String get trajectoryTrustedToggle => '可信轨迹';

  @override
  String get trajectoryRawToggle => '原始轨迹';

  @override
  String get livestockFormFieldCodeRequired => '编号不能为空';

  @override
  String get livestockEditSyncNote => '编号修改后，该牲畜在告警、轨迹、健康报告中的显示将同步更新';

  @override
  String get livestockGenderValueMale => '雄';

  @override
  String get livestockGenderValueFemale => '雌';

  @override
  String get gpsQualityTitle => 'GPS 质量检查';

  @override
  String get gpsQualityTabRtkCalibration => 'RTK 标定管理';

  @override
  String get gpsQualityTabQualityReport => '质量报告';

  @override
  String get gpsQualityRtkPointList => 'RTK 真值点';

  @override
  String get gpsQualityRtkSearchHint => '搜索位置、点位或坐标';

  @override
  String get gpsQualityRtkAllLocations => '全部位置';

  @override
  String get gpsQualityRtkNoMatches => '没有匹配的 RTK 真值点';

  @override
  String get gpsQualitySessionList => '检验会话';

  @override
  String get gpsQualityAddRtkPoint => '新增点位';

  @override
  String get gpsQualityAddSession => '创建标定会话';

  @override
  String get gpsQualityLocationName => '位置';

  @override
  String get gpsQualityPointLabel => '点位编号';

  @override
  String get gpsQualityLatitude => '纬度';

  @override
  String get gpsQualityLongitude => '经度';

  @override
  String get gpsQualityDevice => '设备';

  @override
  String get gpsQualityStartTime => '开始时间';

  @override
  String get gpsQualityEndTime => '结束时间';

  @override
  String get gpsQualityStartedAtFutureError => '开始时间不能在未来';

  @override
  String get gpsQualityEndedAtFutureError => '结束时间不能在未来；如需创建进行中的实时测试，请留空结束时间';

  @override
  String get gpsQualityEndTimeHint =>
      '留空＝正在进行的实时测试（稍后点「结束」收尾）；填写过去时间＝补录历史会话，创建即出报告';

  @override
  String gpsQualityTimezoneHint(String offset) {
    return '时区：$offset（本机时间）';
  }

  @override
  String get gpsQualityBatchCreate => '批量创建标定会话';

  @override
  String get gpsQualityImportExcel => '导入Excel';

  @override
  String get gpsQualityDownloadTemplate => '下载模板';

  @override
  String get gpsQualityAddRow => '添加行';

  @override
  String get gpsQualityDeleteRow => '删除';

  @override
  String gpsQualityBatchCreateN(Object n) {
    return '批量创建($n)';
  }

  @override
  String gpsQualityBatchResult(Object m, Object n) {
    return '成功 $n 条 / 失败 $m 条';
  }

  @override
  String gpsQualityDeviceNotFound(Object code) {
    return '设备不存在: $code';
  }

  @override
  String gpsQualityPointNotFound(Object label) {
    return '点位不存在: $label';
  }

  @override
  String gpsQualityImportRows(Object n) {
    return '已导入 $n 行';
  }

  @override
  String get gpsQualitySelectRtkPointShort => '点位';

  @override
  String get gpsQualitySelectDeviceShort => '设备';

  @override
  String gpsQualityBatchProgress(Object done, Object total) {
    return '正在创建 $done/$total...';
  }

  @override
  String get gpsQualityTemplateColumns =>
      '设备编码,RTK点位编号,开始时间(可选),结束时间(可选,留空=实时测试)';

  @override
  String get gpsQualityBatchEmpty => '请至少添加一行数据';

  @override
  String get gpsQualityStatus => '状态';

  @override
  String get gpsQualityStatusInProgress => '进行中';

  @override
  String get gpsQualityStatusCompleted => '已完成';

  @override
  String get gpsQualityStatusCanceled => '已取消';

  @override
  String get gpsQualityEndSession => '结束';

  @override
  String get gpsQualityCancelSession => '取消';

  @override
  String get gpsQualityEndSessionConfirm => '确认结束会话？结束后将自动计算统计结果。';

  @override
  String get gpsQualitySelectRtkPoint => '选择 RTK 点位';

  @override
  String get gpsQualitySelectDevice => '选择设备';

  @override
  String get gpsQualityReportTitle => '质量报告';

  @override
  String get gpsQualityComparisonTitle => '多设备对比';

  @override
  String get gpsQualityExcludeSuspect => '排除疑似移动点';

  @override
  String get gpsQualityTotalPoints => '总点数';

  @override
  String get gpsQualityEffectivePoints => '有效点数';

  @override
  String get gpsQualitySuspectPoints => '疑似移动';

  @override
  String get gpsQualityMeanError => '平均偏差';

  @override
  String get gpsQualityP50 => 'P50 中位偏差';

  @override
  String get gpsQualityP95 => 'P95 抖动半径';

  @override
  String get gpsQualityP99 => 'P99';

  @override
  String get gpsQualityMaxError => '最大偏差';

  @override
  String get gpsQualityJitterDiameter => '抖动直径';

  @override
  String get gpsQualityOutlierCount => '野点数';

  @override
  String get gpsQualityGradeExcellent => '优秀';

  @override
  String get gpsQualityGradeUsable => '可用';

  @override
  String get gpsQualityGradeMarginal => '勉强可用';

  @override
  String get gpsQualityGradeUnavailable => '不可用';

  @override
  String get gpsQualityGradeStandard => '等级标准';

  @override
  String get gpsQualityGradeExcellentDesc => 'P95 ≤ 15m 且有效点 ≥ 20';

  @override
  String get gpsQualityGradeUsableDesc => 'P95 ≤ 25m 且有效点 ≥ 20';

  @override
  String get gpsQualityGradeMarginalDesc => '25m < P95 ≤ 40m 且有效点 ≥ 10';

  @override
  String get gpsQualityGradeUnavailableDesc => 'P95 > 40m 或有效点 < 10';

  @override
  String get gpsQualityNoData => '暂无数据';

  @override
  String get gpsQualityNoGpsData => '该设备在检测时段内未采集到有效 GPS 数据';

  @override
  String get gpsQualityNoGpsDataHint =>
      '设备遥测数据正常，但 GPS 坐标为 (0,0)，说明 GPS 模块可能未定位成功。请检查设备是否在室外、天线连接是否正常。';

  @override
  String get gpsQualityViewTrajectory => '查看轨迹';

  @override
  String get gpsQualityScatterChart => '静止 GPS 散点图';

  @override
  String get gpsQualityErrorHistogram => '偏差分布';

  @override
  String get gpsQualityDistanceRange0to15 => '0-15m';

  @override
  String get gpsQualityDistanceRange15to25 => '15-25m';

  @override
  String get gpsQualityDistanceRange25to40 => '25-40m';

  @override
  String get gpsQualityDistanceRangeOver40 => '>40m';

  @override
  String get gpsQualityCumulativeWithin25m => '≤25m 累计';

  @override
  String get gpsQualityCumulativeWithin40m => '≤40m 累计';

  @override
  String get gpsQualityCalibrationLocations => '标定位置';

  @override
  String get gpsQualityRtkCoordinate => 'RTK 坐标';

  @override
  String get gpsQualityTestTime => '测试时间';

  @override
  String get gpsQualityActions => '操作';

  @override
  String get gpsQualityPointsUnit => '个点位';

  @override
  String get gpsQualityCalibrated => '标定';

  @override
  String get gpsQualityPointUnitShort => '点';

  @override
  String get gpsQualitySessionUnitShort => '会话';

  @override
  String get gpsQualityUncalibratedPointsUnit => '个未标定点位';

  @override
  String get gpsQualityUncalibrated => '未标定';

  @override
  String get gpsQualityCalibrate => '标定';

  @override
  String get gpsQualityNoSessionHint => '暂无标定会话，点击「+ 创建标定会话」开始';

  @override
  String get gpsQualityDelete => '删除';

  @override
  String get gpsQualityTipP50 => '偏差排序后第50百分位\n= 中位数，反映典型精度';

  @override
  String get gpsQualityTipP95 => '偏差排序后第95百分位\n围栏 STANDARD 档基准';

  @override
  String get gpsQualityTipMeanError => '所有点到真值距离的\n算术平均';

  @override
  String get gpsQualityTipMaxError => '离 RTK 真值最远的点';

  @override
  String get gpsQualityTipJitterDiameter => '所有点两两 haversine 距离\n的最大值';

  @override
  String get gpsQualityTipOutlier => '偏差超过 max(P99, 3×P95, 30m) 的点';

  @override
  String get gpsQualityTipTotalPoints => '会话时间窗口内有效 GPS 点总数';

  @override
  String get gpsQualityTipEffectivePoints => '排除疑似移动点后的有效点数';

  @override
  String get gpsQualityTipSuspectPoints => 'step_number > 0 的点数';

  @override
  String get tenantListTitle => '租户管理';

  @override
  String get authModeHosted => '云端托管版';

  @override
  String get authModeOnprem => '地端独立部署';

  @override
  String get authModeOnpremValidSub => '离线授权生效中';

  @override
  String get authModePendingBanner =>
      '系统未激活：请先导入部署授权（.sllicense）。尚未开通？点击下方按钮复制登记信息并发给厂商。';

  @override
  String get authModeExpiredBanner => '授权已到期：系统已降级为基础版，数据完整保留。请联系厂商签发续费授权。';

  @override
  String get authModeSuspendedBanner =>
      '授权已挂起：检测到授权异常（如时间回拨）。时间恢复正常并导入有效授权后自动解除。';

  @override
  String get tenantListCreate => '新建租户';

  @override
  String get tenantDetailTitle => '租户详情';

  @override
  String get gpsQualityTabDynamicReport => '动态检验';

  @override
  String get gpsQualityTestTypeStatic => '静态';

  @override
  String get gpsQualityTestTypeDynamic => '动态';

  @override
  String get gpsQualityTestType => '检验类型';

  @override
  String get gpsQualityRouteList => '检验路线';

  @override
  String get gpsQualityAddRoute => '新增路线';

  @override
  String get gpsQualityRouteName => '路线名称';

  @override
  String get gpsQualityRouteDescription => '路线描述';

  @override
  String get gpsQualityRoutePoints => '路线点位';

  @override
  String get gpsQualitySelectRoute => '选择路线';

  @override
  String get gpsQualitySelectRouteShort => '路线';

  @override
  String get gpsQualityCreateDynamicTest => '创建动态检验';

  @override
  String get gpsQualityAddRoutePoint => '添加点位';

  @override
  String get gpsQualityDynamicCoverage => '覆盖率';

  @override
  String get gpsQualityDynamicMatched => '已匹配';

  @override
  String get gpsQualityDynamicMissed => '未到达';

  @override
  String get gpsQualityDynamicAmbiguous => '歧义点';

  @override
  String get gpsQualityDynamicInOrder => '时序合规';

  @override
  String get gpsQualityDynamicThreshold => '匹配阈值（米）';

  @override
  String get gpsQualityDynamicSequenceNo => '序号';

  @override
  String get gpsQualityDynamicError => '误差（米）';

  @override
  String get gpsQualityDynamicPassed => '通过';

  @override
  String get gpsQualityDynamicMissedPoint => '未到达';

  @override
  String get gpsQualityDynamicNoRoute => '请先创建检验路线';

  @override
  String get gpsQualityDynamicNoTest => '暂无动态检验记录';

  @override
  String get gpsQualityStaticComparison => '静态对比';

  @override
  String get gpsQualityDynamicDeltaP95 => 'P95 差值';

  @override
  String get gpsQualityRouteNoPoints => '该路线暂无点位，请添加 RTK 真值点';

  @override
  String get gpsQualityDeleteRoute => '删除路线';

  @override
  String get gpsQualityTimeOverlapTitle => '时间冲突';

  @override
  String gpsQualityTimeOverlapMsg(
    Object device,
    Object existRange,
    Object sessionId,
  ) {
    return '所选时间段与设备 $device 已有会话 #$sessionId 重叠（$existRange），请选择不重叠的时间段。';
  }

  @override
  String get gpsQualitySessionInProgress => '进行中';

  @override
  String get gpsQualityCreateSession => '创建会话';

  @override
  String get gpsQualityTestList => '检验列表';

  @override
  String get gpsQualityCreateTest => '创建检验';

  @override
  String get gpsQualityTabTruthRef => '真值参照';

  @override
  String get gpsQualityTabComparison => '质量对比';

  @override
  String get gpsQualityDateFormatError => '格式错误，请使用 yyyy-MM-dd HH:mm';

  @override
  String get gpsQualityRequiredField => '此字段为必填项';

  @override
  String get gpsQualityTabChecks => '质量检验';

  @override
  String get gpsQualityCreateCheck => '创建检验';

  @override
  String get gpsQualityBatchImport => '批量导入';

  @override
  String get gpsQualityDeviceEui => '设备 EUI';

  @override
  String get gpsQualityEuiCopied => '已复制 EUI';

  @override
  String get gpsQualityDeviceGroup => '设备分组';

  @override
  String get gpsQualityTimeline => '时间轴';

  @override
  String gpsQualityChecksCount(Object n) {
    return '$n 次检验';
  }

  @override
  String get gpsQualityDevicePending => '待注册';

  @override
  String get gpsQualityImportFailed => '导入失败';

  @override
  String get gpsQualityUploadExcel => '上传 Excel 文件';

  @override
  String get gpsQualityManualRegister => '手工注册';

  @override
  String get gpsQualityImportStepUpload => '上传';

  @override
  String get gpsQualityImportStepPreview => '预览';

  @override
  String get gpsQualityImportResult => '导入结果';

  @override
  String get gpsQualityDeleteCheck => '删除检验';

  @override
  String get gpsQualityDeleteCheckConfirm => '将删除该条质量检验记录，此操作不可恢复。';

  @override
  String get gpsQualityDeleteCheckSuccess => '检验记录已删除';

  @override
  String gpsQualityDeleteCheckTip(Object end, Object start, Object type) {
    return '删除$type，$start → $end';
  }

  @override
  String get gpsQualityBatchConfirmDelete => '确认删除该批次？';

  @override
  String get gpsQualityRetrying => '重试中...';

  @override
  String get gpsQualityEditRetry => '编辑重试';

  @override
  String get gpsQualityEuiHint => '如：ABC123456789';

  @override
  String get gpsQualityBatchRegister => '批量注册';

  @override
  String get gpsQualityEditAndRetry => '编辑并重试';

  @override
  String get gpsQualityCheckStatusReady => '就绪';

  @override
  String get gpsQualityCheckStatusPending => '待注册';

  @override
  String get gpsQualityCheckStatusFailed => '失败';

  @override
  String get gpsQualityDeviceDetail => '设备详情';

  @override
  String get gpsQualityStaticChecks => '静态检验';

  @override
  String get gpsQualityDynamicChecks => '动态检验';

  @override
  String get gpsQualityRegisterSuccess => '注册成功';

  @override
  String get gpsQualityNoChecks => '暂无检验';

  @override
  String get commonOptional => '选填';

  @override
  String get commonMessage => '消息';

  @override
  String get commonAction => '操作';

  @override
  String get gpsQualityImportStepResult => '结果';

  @override
  String get gpsQualityRowIndex => '行号';

  @override
  String get gpsQualityRegisterAll => '全部注册';

  @override
  String get gpsQualitySearchDeviceHint => '搜索 EUI 或设备编号…';

  @override
  String get gpsQualityFilterAllStatus => '全部状态';

  @override
  String get gpsQualityNoMatchDevice => '无匹配设备';

  @override
  String get gpsQualityLoadMore => '加载更多';

  @override
  String get gpsQualityDeleteDevice => '删除设备';

  @override
  String gpsQualityDeleteDeviceConfirm(Object n) {
    return '将删除该设备名下的全部 $n 条质量检验记录（设备本身保留），此操作不可恢复。';
  }

  @override
  String gpsQualityDeleteDeviceSuccess(Object n) {
    return '已删除 $n 条检验记录';
  }

  @override
  String get gpsQualityImportTotalRows => '总行数';

  @override
  String get gpsQualityImportOkRows => '可出报告';

  @override
  String get gpsQualityDeleteRowsHint => '可删除部分行后提交';

  @override
  String get gpsQualityRowExcluded => '已排除';

  @override
  String get gpsQualityDeviceCode => '设备编号';

  @override
  String get gpsQualityTruthRef => '真值点/路径';

  @override
  String get gpsQualityTimeRange => '时段';

  @override
  String get gpsQualityDynamicOrderOk => '顺序正确';

  @override
  String get gpsQualityRouteMatchChart => '路线匹配图';

  @override
  String get gpsQualitySelectRoutePrompt => '请选择一条路线查看动态对比';

  @override
  String gpsQualityDeviceCount(Object n) {
    return '$n 台设备';
  }

  @override
  String get commonNext => '下一步';

  @override
  String get commonDone => '完成';

  @override
  String get gpsQualityTrajectoryImport => '导入 RTK 轨迹数据';

  @override
  String get gpsQualityTrajectoryChecks => '轨迹';

  @override
  String get gpsQualityTrajectoryReport => '轨迹动态检验报告';

  @override
  String get gpsQualityTrajectoryUploadTitle => '上传 RTK 轨迹文件';

  @override
  String get gpsQualityTrajectoryUploadHint => '支持 .csv / .xlsx，单次最多 5000 行';

  @override
  String get gpsQualityTrajectoryClockNote =>
      '时钟基准：采集时间须与设备上报时间戳使用同一基准（服务器落库时间，UTC+8）。配对窗口默认 ±60 秒，可在下一步调整。';

  @override
  String get gpsQualityTrajectoryFormatTitle => '文件格式（列顺序固定，表头可省略）';

  @override
  String get gpsQualityTrajectoryRequired => '必填';

  @override
  String get gpsQualityTrajectoryOptional => '可选';

  @override
  String get gpsQualityTrajectoryColEui => '设备 EUI';

  @override
  String get gpsQualityTrajectoryColTime => '采集时间';

  @override
  String get gpsQualityTrajectoryColRtkLat => 'RTK 纬度';

  @override
  String get gpsQualityTrajectoryColRtkLng => 'RTK 经度';

  @override
  String get gpsQualityTrajectoryColDevLat => '设备纬度';

  @override
  String get gpsQualityTrajectoryColDevLng => '设备经度';

  @override
  String get gpsQualityTrajectoryColEuiNote => '被检验追踪器设备 EUI，须已注册';

  @override
  String get gpsQualityTrajectoryColTimeNote => '设备上报时刻，与设备上报时间戳同一时钟基准';

  @override
  String get gpsQualityTrajectoryColDevNote => '留空则系统按 EUI+时间从 gps_logs 自动配对';

  @override
  String get gpsQualityTrajectoryStatRows => '总行数';

  @override
  String get gpsQualityTrajectoryStatValid => '校验通过';

  @override
  String get gpsQualityTrajectoryStatInvalid => '校验失败';

  @override
  String get gpsQualityTrajectoryStatDevices => '涉及设备';

  @override
  String get gpsQualityTrajectoryAutoRegistered => '自动注册';

  @override
  String get gpsQualityTrajectoryManualRegister => '手工注册';

  @override
  String get gpsQualityFilePaired => '文件配对';

  @override
  String get gpsQualityLogPaired => '库内配对';

  @override
  String get gpsQualityUnpaired => '未配对';

  @override
  String get gpsQualityPairTolerance => '配对设置';

  @override
  String get gpsQualityPairToleranceSec => '秒';

  @override
  String get gpsQualityPairToleranceNote =>
      '取该 EUI 在 gps_logs 中距采集时间最近的一条上报，超出容差记为「未配对」';

  @override
  String get gpsQualityTrajectoryMatchMode => '配对方式';

  @override
  String get gpsQualityTrajectoryCheck => '校验';

  @override
  String get gpsQualityTrajectoryMatchFile => '文件';

  @override
  String get gpsQualityTrajectoryMatchLog => '库内';

  @override
  String get gpsQualityTrajectoryMatchUnpaired => '未配对';

  @override
  String gpsQualityTrajectoryImportDone(int created, int skipped) {
    return '导入完成：新建 $created 条轨迹检验会话，跳过 $skipped 条（重复）';
  }

  @override
  String gpsQualityTrajectoryDevicePoints(int n) {
    return '$n 点';
  }

  @override
  String get gpsQualityTrajectoryCreated => '会话已创建';

  @override
  String get gpsQualityTrajectorySkippedDuplicate => '已存在，跳过';

  @override
  String get gpsQualityTrajectoryUnpairedNote =>
      '未配对样本（时间窗内 gps_logs 无上报）保留在会话中并在报告内单独列出，不参与误差统计。';

  @override
  String get gpsQualityTrajectoryImportAction => '导入';

  @override
  String get gpsQualityTrajectoryPoints => '轨迹样本点';

  @override
  String get gpsQualityPairRate => '配对率';

  @override
  String get gpsQualityTrajectoryMeanError => '平均误差';

  @override
  String get gpsQualityTrajectoryMaxError => '最大误差';

  @override
  String get gpsQualityTrajectoryLegendRtk => 'RTK 真值轨迹';

  @override
  String get gpsQualityTrajectoryLegendDevice => '设备上报轨迹';

  @override
  String get gpsQualityTrajectoryLegendLink => '配对连线（误差）';

  @override
  String get gpsQualityTrajectoryLegendUnpaired => '未配对点';

  @override
  String get gpsQualityTrajectoryErrorDist => '误差分布';

  @override
  String get gpsQualityTrajectoryError => '误差';

  @override
  String get gpsQualityTrajectorySource => '数据来源';

  @override
  String gpsQualityTrajectoryUnpairedDetail(int n, int tolerance) {
    return '$n 条未配对样本：采集时间 ±${tolerance}s 内在 gps_logs 中找不到该设备上报（可能漏报/延迟入库），不参与误差统计。';
  }

  @override
  String get gpsQualityTrajectoryNoStatic => '该设备暂无静态检验数据，无法进行静动态对比。';

  @override
  String get gpsQualityTrajectoryToleranceLabel => '配对容差';

  @override
  String get gpsQualityTrajectoryRePair => '重新配对';

  @override
  String gpsQualityTrajectoryNearestLabel(String duration) {
    return '(最近 $duration)';
  }

  @override
  String gpsQualityTrajectoryStaticDelta(
    String staticP95,
    String dynamicP95,
    String delta,
    String direction,
  ) {
    return '静态 vs 动态：静态 P95 = ${staticP95}m，本次轨迹动态 P95 = ${dynamicP95}m，动态偏差$direction ${delta}m';
  }

  @override
  String get gpsQualityTrajectorySmaller => '小';

  @override
  String get gpsQualityTrajectoryLarger => '大';

  @override
  String get gpsQualityTrajectoryComparison => '轨迹动态对比';

  @override
  String get gpsQualityTrajectoryEmpty => '暂无轨迹检验数据，请先在检验列表导入 RTK 轨迹';

  @override
  String get gpsQualityPaired => '已配对';

  @override
  String get alertSeverityCritical => '严重';

  @override
  String get alertSeverityWarning => '警告';

  @override
  String get alertSeverityInfo => '提示';

  @override
  String get alertSummaryCritical => '严重';

  @override
  String get alertSummaryWarning => '警告';

  @override
  String get alertSummaryPending => '待处理';

  @override
  String get alertSumInfo => '提示';

  @override
  String alertSumReconcile(int critical, int warning, int info, int total) {
    return '$critical + $warning + $info ＝ $total 活跃';
  }

  @override
  String get alertRefreshHint => '每 30 秒自动更新';

  @override
  String get alertRefreshPaused => '已暂停（操作中）';

  @override
  String get alertRefreshedJustNow => '刚刚已刷新';

  @override
  String get alertLoadMore => '加载更早的告警';

  @override
  String alertShownOf(int shown, int total) {
    return '已显示 $shown/$total 条';
  }

  @override
  String get alertFenceStatusTitle => '围栏状态';

  @override
  String alertFenceAggSub(int far, int near, int justLeft) {
    return '当前 $far 头已远离 · $near 头接近 · $justLeft 头刚离开（按牲畜去重）';
  }

  @override
  String alertFenceViewAll(int count) {
    return '查看全部 $count 条围栏告警';
  }

  @override
  String get alertFenceStateOut => '在栏外';

  @override
  String get alertFenceStateNear => '接近缓冲带';

  @override
  String alertEmptyCta(int count) {
    return '查看 $count 条已处理记录';
  }

  @override
  String get alertBackToActive => '返回活跃告警';

  @override
  String get alertFilterAll => '全部';

  @override
  String get alertFilterActive => '活跃';

  @override
  String get alertFilterResolved => '已处理';

  @override
  String get alertFilterAllTypes => '全部类型';

  @override
  String get alertDetailTitle => '告警详情';

  @override
  String get alertDetailOccurredAt => '发生时间';

  @override
  String get alertDetailLivestockCode => '牲畜编号';

  @override
  String get alertDetailDevice => '设备';

  @override
  String get alertDetailLivestockType => '牲畜类型';

  @override
  String get alertDetailFence => '所在围栏';

  @override
  String get alertDetailSeverity => '严重程度';

  @override
  String get alertDetailSource => '告警来源';

  @override
  String get alertDetailStatus => '状态';

  @override
  String get alertDetailDistance => '偏离距离';

  @override
  String get alertDetailTimeline => '处置时间线';

  @override
  String get alertDetailTimelineTriggered => '规则引擎触发告警';

  @override
  String get alertDetailTimelineAcknowledged => '已确认';

  @override
  String get alertDetailTimelineHandled => '已处理';

  @override
  String get alertDetailTimelineResolved => '自动恢复';

  @override
  String get alertDetailTimelineDismissed => '手动忽略';

  @override
  String get alertDetailTimelineWaiting => '等待处理';

  @override
  String get alertActionMarkRead => '标记已读';

  @override
  String get alertActionDismiss => '忽略';

  @override
  String get alertFeedbackTrue => '准确';

  @override
  String get alertFeedbackFalse => '误报';

  @override
  String get alertFeedbackUnsure => '不确定';

  @override
  String get alertFeedbackSubmitted => '告警复核已提交';

  @override
  String get alertActionLocate => '地图定位';

  @override
  String get alertActionTrajectory => '查看轨迹';

  @override
  String get alertActionMarkAllRead => '全部已读';

  @override
  String get alertBatchTitle => '批量管理';

  @override
  String alertBatchSelected(int count) {
    return '已选 $count 条';
  }

  @override
  String get alertBatchSelectAll => '全选';

  @override
  String get alertBatchCancel => '取消';

  @override
  String get alertBatchRead => '批量已读';

  @override
  String get alertBatchDismiss => '批量忽略';

  @override
  String get alertEmptyTitle => '暂无告警';

  @override
  String get alertEmptyDesc => '所有牲畜状态正常，围栏和设备运行良好';

  @override
  String get alertTypeFenceBreach => '围栏越界';

  @override
  String get alertTypeFenceApproach => '接近围栏';

  @override
  String get alertTypeZoneApproach => '区域接近';

  @override
  String get alertTypeTemperatureAbnormal => '体温异常';

  @override
  String get alertTypeDigestiveAbnormal => '消化异常';

  @override
  String get alertTypeEstrus => '发情检测';

  @override
  String get alertTypeEpidemic => '疫病预警';

  @override
  String get alertTypeAiAnomaly => 'AI异常';

  @override
  String get alertTypeCalvingWarning => '分娩预警';

  @override
  String get alertTypeDeviceTamper => '设备拆卸';

  @override
  String get alertTypeDeviceClockAbnormal => '设备时钟异常';

  @override
  String get alertTypeDeviceLowBattery => '低电量';

  @override
  String get alertSourceRule => '规则触发';

  @override
  String get alertSourceAi => 'AI检测';

  @override
  String get alertStatusActive => '活跃';

  @override
  String get alertStatusDismissed => '已忽略';

  @override
  String get alertStatusAutoResolved => '自动恢复';

  @override
  String get alertResolvedTypeAuto => '自动';

  @override
  String get alertResolvedTypeManualDismiss => '手动忽略';

  @override
  String alertRanchBannerActive(int count) {
    return '$count 条活跃告警';
  }

  @override
  String get alertFenceListTitle => '围栏列表';

  @override
  String alertFenceArea(String area) {
    return '$area 公顷';
  }

  @override
  String alertFenceLivestockCount(int count) {
    return '$count 头';
  }

  @override
  String alertFenceAlertCount(int count) {
    return '$count 条告警';
  }

  @override
  String get alertFenceAddBtn => '新增围栏';

  @override
  String get alertFenceEditBoundary => '编辑边界';

  @override
  String alertFenceDeleteConfirm(String name) {
    return '确认删除围栏「$name」？';
  }

  @override
  String get alertFenceDeleteBtn => '删除';

  @override
  String get alertJustNow => '刚刚';

  @override
  String alertMinutesAgo(int count) {
    return '$count分钟前';
  }

  @override
  String alertYesterdayTime(String time) {
    return '昨天 $time';
  }

  @override
  String get alertMonthUnit => '月';

  @override
  String get alertDayUnit => '日';

  @override
  String get alertDateToday => '今天';

  @override
  String get alertDateYesterday => '昨天';

  @override
  String get alertDateEarlier => '更早';

  @override
  String alertDateCount(int count) {
    return '$count 条';
  }

  @override
  String get alertBatchSelectedCount => '条';

  @override
  String get alertFenceAreaLabel => '面积';

  @override
  String get alertFenceTypeLabel => '围栏类型';

  @override
  String get alertFenceLivestockLabel => '围栏内牲畜';

  @override
  String get alertFenceAlertLabel => '活跃告警';

  @override
  String get commonCollapse => '收起';

  @override
  String get ranchTabOverview => '概览';

  @override
  String get ranchTabFence => '围栏';

  @override
  String get ranchTabAlerts => '告警';

  @override
  String get ranchSectionDeviceAlerts => '设备告警';

  @override
  String get ranchLivestockTotal => '牲畜总数';

  @override
  String ranchFenceInFenceCount(int count) {
    return '栏内 $count 头';
  }

  @override
  String get ranchFenceInFenceCountInactive => '未启用 · 不统计';

  @override
  String ranchFenceLocationGap(int noGps, int outside) {
    return '未定位 $noGps 头 · 栏外 $outside 头';
  }

  @override
  String fenceTileActiveSub(int n) {
    return '$n 个启用';
  }

  @override
  String get fenceTileLivestock => '在养';

  @override
  String get fenceTypeUnknown => '未知类型';

  @override
  String fenceStatusSummary(int fences, int livestock) {
    return '$fences 个围栏 · $livestock 头在养';
  }

  @override
  String fenceTileLivestockSubGps(int n) {
    return '含 $n 头无GPS';
  }

  @override
  String get fenceTileLivestockSubOk => '全部已定位';

  @override
  String get fenceTileLivestockSubNoSignal => '定位数据未就绪';

  @override
  String get fenceListHint => '点击展开仪表盘';

  @override
  String fenceNearBoundary(int n) {
    return '$n 头临近边界';
  }

  @override
  String get livestockSheetLastLoc => '最后定位';

  @override
  String get livestockSheetCurrentPos => '实时位置';

  @override
  String get livestockSheetHealthStatus => '健康状态';

  @override
  String get livestockSheetNormal => '正常';

  @override
  String get livestockSheetRelatedAlerts => '关联告警';

  @override
  String get fenceTypePolygon => '多边形';

  @override
  String get fenceTypeRectangle => '矩形';

  @override
  String get fenceTypeCircle => '圆形';

  @override
  String get gpsQualityLineCheck => '线路';

  @override
  String get gpsQualityLineCreate => '新建线路检验';

  @override
  String get gpsQualityLineReport => '线路检验报告';

  @override
  String get gpsQualityLineImport => '导入标准轨迹';

  @override
  String get gpsQualityTrackLines => '标准轨迹';

  @override
  String get gpsQualityTrackLineName => '名称';

  @override
  String get gpsQualityTrackLinePoints => '点数';

  @override
  String get gpsQualityTrackLineLength => '全长';

  @override
  String get gpsQualityTrackLineImportTime => '导入时间';

  @override
  String get gpsQualityTrackLineActions => '操作';

  @override
  String get gpsQualityTrackLineCandidate => '候选';

  @override
  String get gpsQualityTrackLineSelected => '★ 已选定';

  @override
  String get gpsQualityTrackLinePreview => '预览';

  @override
  String get gpsQualityTrackLineSelect => '选定';

  @override
  String get gpsQualityTrackLineUnselect => '取消选定';

  @override
  String get gpsQualityTrackLineStartPoint => '起点';

  @override
  String get gpsQualityTrackLineEmpty => '暂无标准轨迹候选，点击「导入轨迹」开始';

  @override
  String get gpsQualityTrackLineImportBtn => '导入轨迹';

  @override
  String get gpsQualityTrackLineRules =>
      '管理规则（追加式导入，不归并）：一次导入 = 一条独立候选，系统不自动归并；同一文件重复导入会新增记录而不覆盖；检验发起时对标准轨迹点列做快照，删除候选不影响历史报告；勾选 ≥2 条可「合成」（二期实现）。';

  @override
  String gpsQualityTrackLineDeleteConfirm(Object name) {
    return '删除候选轨迹「$name」？历史检验报告不受影响（点列已快照）。';
  }

  @override
  String gpsQualityTrackLinePointLength(int points, Object length) {
    return '$points 点 · $length m';
  }

  @override
  String get gpsQualityLineMerge => '合成';

  @override
  String gpsQualityLineMergeSelectedCount(int n) {
    return '已选 $n 条';
  }

  @override
  String gpsQualityLineMergePhase2(int n) {
    return '已勾选 $n 条原始轨迹。合成算法将在二期实现：本期仅保留入口与勾选交互，算法落地前不会改动源记录。';
  }

  @override
  String get gpsQualityLineUploadTitle => '上传 RTK 手簿导出文件';

  @override
  String get gpsQualityLineUploadHint =>
      '支持 .xlsx（RTK 手簿「线路追踪」导出），单条线路一个文件，一次导入生成一条候选';

  @override
  String get gpsQualityLinePickFile => '选择文件';

  @override
  String get gpsQualityLineFormatTitle =>
      '文件版式（RTK 手簿导出：单 sheet「线路追踪」，8 列，整条线路一行数据）';

  @override
  String get gpsQualityLineCleanRules =>
      '清洗规则：去连续重复点（手簿静止时会产生大量重复坐标）、忽略高程、元数据脏值容忍（开始/结束时间、长度字段异常不影响导入，一律以坐标实算为准）。清洗后整体成为一条候选标准轨迹线路，不再拆分设备。';

  @override
  String get gpsQualityLineColUsed => '使用';

  @override
  String get gpsQualityLineColIgnored => '忽略';

  @override
  String get gpsQualityLineColUntrusted => '不采信';

  @override
  String get gpsQualityLineColName => '名称';

  @override
  String get gpsQualityLineColCategory => '类别';

  @override
  String get gpsQualityLineColStartTime => '开始时间';

  @override
  String get gpsQualityLineColEndTime => '结束时间';

  @override
  String get gpsQualityLineColLength => '长度(单位:米)';

  @override
  String get gpsQualityLineColRemark => '备注';

  @override
  String get gpsQualityLineColLineType => '线路类型';

  @override
  String get gpsQualityLineColCoords => '坐标';

  @override
  String get gpsQualityLineColNameNote => '作为候选线路默认名称（可改）';

  @override
  String get gpsQualityLineColTimeNote => '元数据不可信，仅展示不入库';

  @override
  String get gpsQualityLineColLengthNote => '元数据不可信，全长由坐标实算';

  @override
  String get gpsQualityLineColCoordsNote =>
      '单元格内换行分隔的 经度,纬度,高程 三元组（WGS-84）；高程忽略';

  @override
  String get gpsQualityLineStatRaw => '原始点数';

  @override
  String get gpsQualityLineStatDedup => '去重后点数';

  @override
  String get gpsQualityLineStatRemoved => '去除连续重复';

  @override
  String get gpsQualityLineStatLength => '实算全长';

  @override
  String get gpsQualityLineStatStart => '起点坐标';

  @override
  String get gpsQualityLineStatEnd => '终点坐标';

  @override
  String gpsQualityLineInvalidPoints(int n) {
    return '$n 行无效坐标已跳过';
  }

  @override
  String get gpsQualityLinePreviewPoints => '前 8 个坐标点（去重后）';

  @override
  String get gpsQualityLineColSeq => '序号';

  @override
  String get gpsQualityLineNameLabel => '命名';

  @override
  String get gpsQualityLineNameHint =>
      '默认取文件「名称」列，可改。一次导入 = 一条独立候选；同一文件重复导入会新增记录而不覆盖。';

  @override
  String get gpsQualityLineImportAction => '导入';

  @override
  String gpsQualityLineImportDone(int points, Object length) {
    return '导入完成：生成 1 条候选标准轨迹线路（$points 点 · 实算全长 $length m），已加入标准轨迹列表。';
  }

  @override
  String get gpsQualityLineAppendNote =>
      '追加式管理：本次导入为独立候选，不与既有记录归并；同一文件再次导入会新增一条而不覆盖。';

  @override
  String get gpsQualityLinePreviewTitle => '标准轨迹地图预览';

  @override
  String get gpsQualityLinePreviewHint => '叠加同一物理线路的全部候选线，辅助选定 / 合成决策';

  @override
  String get gpsQualityLineCurrentLine => '当前选中线路';

  @override
  String get gpsQualityLineSelectThis => '★ 选定此线为标准轨迹';

  @override
  String get gpsQualityLineQueryDevices => '查询设备';

  @override
  String get gpsQualityLineQueryHint => '从 gps_logs 查出所有有上报数据的设备（空间匹配，不限时间范围）';

  @override
  String get gpsQualityLineSelectDevices => '勾选设备';

  @override
  String gpsQualityLineDevicesFound(int n) {
    return '$n 台设备有数据';
  }

  @override
  String gpsQualityLinePointTotal(int n) {
    return '共 $n 点';
  }

  @override
  String gpsQualityLineFirstLast(Object first, Object last) {
    return '首 $first ｜ 末 $last';
  }

  @override
  String get gpsQualityLineSelectTrack => '标准轨迹';

  @override
  String get gpsQualityLineStarHint => '★ = 已选定线路（下拉置顶）';

  @override
  String get gpsQualityLineNoTrackLine => '暂无标准轨迹候选，请先在真值管理中导入';

  @override
  String get gpsQualityLineCalcNote =>
      '计算口径：对每台设备取其全部 gps_logs，提取连续接近线路的轨迹段（走廊 100m 内、间隔 5 分钟内、单趟 ≥4 点）作为有效样本，逐点计算到标准轨迹折线的最短距离（点到线，不做时间对齐），汇总 mean / p50 / p95 / max 与 15 / 25 / 40m 内占比，按 QualityGrade 分级。';

  @override
  String get gpsQualityLineCalcNoteShort =>
      '有效样本 = 连续接近线路的轨迹段（走廊 100m 内、间隔 5 分钟内、单趟 ≥4 点）';

  @override
  String gpsQualityLineLaunch(int n) {
    return '发起检验（$n 台设备）';
  }

  @override
  String gpsQualityLineLaunchDone(int n) {
    return '已发起 $n 台设备的线路检验';
  }

  @override
  String get gpsQualityCheckSummary => '检验结果汇总';

  @override
  String get gpsQualityCheckSummaryHint => '点击「查看报告」打开对应类型报告';

  @override
  String get gpsQualitySummaryLatest => '最近一次检验';

  @override
  String get gpsQualitySummaryGrade => '分级';

  @override
  String get gpsQualitySummaryKeyMetric => '关键指标';

  @override
  String get gpsQualitySummaryNoData => '本设备暂无';

  @override
  String get gpsQualityViewReport => '查看报告';

  @override
  String get gpsQualityLineSamples => '样本数';

  @override
  String get gpsQualityLineTripCount => '趟数';

  @override
  String get gpsQualityLineMeanDeviation => '平均偏差';

  @override
  String get gpsQualityLineMaxDeviation => '最大偏差';

  @override
  String get gpsQualityLineWithin15m => '≤15m 占比';

  @override
  String get gpsQualityLineWithin25m => '≤25m 占比';

  @override
  String get gpsQualityLineWithin40m => '≤40m 占比';

  @override
  String get gpsQualityLineMapStandard => '标准轨迹';

  @override
  String get gpsQualityLineMapDevice => '设备上报轨迹';

  @override
  String get gpsQualityLineMapMax => '最大偏差点';

  @override
  String get gpsQualityLineDeviationTable => '逐点偏差明细';

  @override
  String get gpsQualityLineColTime => '上报时间';

  @override
  String get gpsQualityLineColSegment => '最近点所在线段';

  @override
  String get gpsQualityLineColDeviation => '最短距离（偏差）';

  @override
  String get gpsQualityLineGotoComparison => '多设备横向对比请前往「质量对比」Tab。';

  @override
  String get gpsQualityLineComparison => '线路检验对比';

  @override
  String get gpsQualityLineExportCsv => '导出 CSV';

  @override
  String get gpsQualityLineSelectTrackPrompt => '请选择标准轨迹查看对比';

  @override
  String get gpsQualityLineComparisonEmpty => '该条件下暂无线路检验数据';

  @override
  String get gpsQualityLineComparisonEmptyHint => '该标准轨迹尚未创建线路检验，请先发起检验后再查看对比。';

  @override
  String get gpsQualityLineRefresh => '刷新';

  @override
  String gpsQualityLineRefreshDone(int n) {
    return '已刷新：重新检验 $n 台设备';
  }

  @override
  String get telemetryImportTitle => '遥测数据导入';

  @override
  String get telemetryImportStepUpload => '上传文件';

  @override
  String get telemetryImportStepPreview => '解析预览';

  @override
  String get telemetryImportStepResult => '导入结果';

  @override
  String get telemetryImportUploadTitle => '选择 blade 平台导出的设备历史数据文件';

  @override
  String get telemetryImportUploadHint =>
      '支持 .xlsx，单文件不超过 5000 行；文件名须以设备 DevEUI 开头，如 0095690600028577-历史数据.xlsx';

  @override
  String get telemetryImportPickFile => '选择文件';

  @override
  String get telemetryImportRePickFile => '重新选择';

  @override
  String get telemetryImportFormatTitle => '文件格式要求（blade 平台「设备数据」导出，共 6 列）';

  @override
  String get telemetryImportRequired => '必填';

  @override
  String get telemetryImportOptional => '可选';

  @override
  String get telemetryImportColDataType => '数据类型';

  @override
  String get telemetryImportColDataTypeNote => '仅导入「上行」行，「下行」行自动跳过';

  @override
  String get telemetryImportColFrameCounter => '帧计数器';

  @override
  String get telemetryImportColFrameCounterNote => '设备帧序号，用于辅助排序与排错';

  @override
  String get telemetryImportColData => '数据';

  @override
  String get telemetryImportColDataNote =>
      '原始报文 hex（空格分隔），如 68 6B 74 00 BC 01 04 …';

  @override
  String get telemetryImportColRssi => 'RSSI';

  @override
  String get telemetryImportColRssiNote => '信号强度，入库到遥测记录';

  @override
  String get telemetryImportColSnr => 'SNR';

  @override
  String get telemetryImportColSnrNote => '信噪比，入库到遥测记录';

  @override
  String get telemetryImportColCreateTime => '创建时间';

  @override
  String get telemetryImportColCreateTimeNote => '平台接收时间，按 UTC 原值入库，不做时区换算';

  @override
  String get telemetryImportDecodeNote =>
      '解码能力：当前支持牛羊追踪器（HKT 68 6B 74 帧头，按固件组包协议解码：电量 / 经纬度 / 周期步数 / 三轴加速度 / 防拆）。注册帧、ACK 帧等非遥测帧自动跳过并计数；暂不支持其他设备型号（后续按协议文档扩展解码器）。';

  @override
  String get telemetryImportRulesNote =>
      '导入规则：设备按文件名 DevEUI 匹配，未注册设备整文件报错，不产生孤儿数据；同一设备同一时间点的记录已存在时自动跳过（幂等，可重复导入）；导入的历史数据不触发告警、不影响设备实时同步游标，来源标记为「手工导入」。';

  @override
  String get telemetryImportNextParse => '下一步：解析';

  @override
  String get telemetryImportStatTotal => '总行数';

  @override
  String get telemetryImportStatUplink => '上行帧';

  @override
  String get telemetryImportStatDecodable => '可解码';

  @override
  String get telemetryImportStatImportable => '将导入';

  @override
  String get telemetryImportStatDuplicate => '重复跳过';

  @override
  String get telemetryImportStatSkipped => '非遥测跳过';

  @override
  String get telemetryImportDeviceMatched => '✓ 设备已匹配';

  @override
  String get telemetryImportDeviceNotMatched => '✗ 设备未匹配';

  @override
  String get telemetryImportMetaCode => '设备编号';

  @override
  String get telemetryImportMetaType => '类型';

  @override
  String get telemetryImportMetaLivestock => '绑定牲畜';

  @override
  String get telemetryImportMetaFarm => '牧场';

  @override
  String get telemetryImportFileBlocked => '整文件不可导入';

  @override
  String get telemetryImportPreviewTitle => '逐行预览（前 8 行示例）';

  @override
  String telemetryImportPreviewNote(int total) {
    return '仅展示前 8 行；完整 $total 行已全部解析。解码字段：电量 / 经纬度（写入 GPS 轨迹）/ 周期步数与三轴加速度（写入遥测记录，供健康分析）。';
  }

  @override
  String get telemetryImportColTime => '时间 (UTC)';

  @override
  String get telemetryImportColBattery => '电量';

  @override
  String get telemetryImportColLatitude => '纬度';

  @override
  String get telemetryImportColLongitude => '经度';

  @override
  String get telemetryImportColSteps => '步数';

  @override
  String get telemetryImportColStatus => '状态';

  @override
  String get telemetryImportRowWillImport => '将导入';

  @override
  String get telemetryImportRowDuplicate => '重复 · 已存在';

  @override
  String get telemetryImportRowSkipDownlink => '跳过 · 下行帧';

  @override
  String get telemetryImportRowSkipUnsupported => '跳过 · 非遥测帧';

  @override
  String get telemetryImportRowInvalid => '错误';

  @override
  String telemetryImportConfirmAction(int count) {
    return '确认导入 $count 条';
  }

  @override
  String get telemetryImportConfirmDisabled => '设备未匹配，不可导入';

  @override
  String telemetryImportDone(int telemetry, int gps) {
    return '导入完成。成功写入遥测记录 $telemetry 条，其中 GPS 轨迹点 $gps 个；重复与不可导入的行已自动跳过。数据来源已标记为「手工导入」，未触发告警，不影响设备实时同步游标。';
  }

  @override
  String get telemetryImportResultDetailTitle => '设备导入明细';

  @override
  String get telemetryImportResultTelemetry => '遥测记录';

  @override
  String get telemetryImportResultGps => 'GPS 点';

  @override
  String get telemetryImportResultSuccess => '成功';

  @override
  String get telemetryImportResultHint =>
      '导入后可在「地图 · 历史轨迹」按时间回放该设备轨迹；步数与加速度已进入健康分析数据池，参与活动量统计。';

  @override
  String get telemetryImportImportAnother => '继续导入其他文件';

  @override
  String telemetryImportErrorDeviceNotRegistered(Object devEui) {
    return '设备未注册：$devEui';
  }

  @override
  String telemetryImportErrorDeviceNotActive(Object devEui) {
    return '设备未激活：$devEui';
  }

  @override
  String telemetryImportErrorUnsupportedDeviceType(Object deviceType) {
    return '暂不支持的设备类型：$deviceType';
  }

  @override
  String get telemetryImportErrorInvalidTime => '时间格式错误';

  @override
  String get telemetryImportErrorInvalidHex => '报文 hex 解析失败';

  @override
  String get datagenConsoleTitle => '仿真控制';

  @override
  String get datagenConsoleSubtitle => 'test · NORMAL 基线场景';

  @override
  String get datagenConsoleRunning => '运行中';

  @override
  String get datagenConsoleStopped => '已停止';

  @override
  String get datagenConsoleTabStatus => '运行状态';

  @override
  String get datagenConsoleTabDevices => '设备范围';

  @override
  String get datagenConsoleTabClear => '数据清理';

  @override
  String get datagenConsoleTabOperations => '操作记录';

  @override
  String get datagenConsoleStatSelectedDevices => '已指定设备';

  @override
  String get datagenConsoleStatNextBatch => '下一批数据';

  @override
  String get datagenConsoleStatTodayRows => '今日仿真数据';

  @override
  String get datagenConsoleStatLastGenerated => '最近写入';

  @override
  String get datagenConsoleConfigTitle => '当前规则';

  @override
  String get datagenConsoleConfigTracker => '追踪器频率';

  @override
  String get datagenConsoleConfigCapsule => '胶囊频率';

  @override
  String get datagenConsoleConfigFence => '围栏外出事件';

  @override
  String get datagenConsoleConfigHealth => '健康异常事件';

  @override
  String get datagenConsoleConfigTrackerValue => '5 分钟';

  @override
  String get datagenConsoleConfigCapsuleValue => '15 分钟';

  @override
  String get datagenConsoleConfigFenceValue => '2% · 10-30 分钟';

  @override
  String get datagenConsoleConfigHealthValue =>
      '0.5% · 发热 4-8 小时 · 消化动力下降 8-12 小时';

  @override
  String get datagenConsoleConfigEffective => '生效';

  @override
  String get datagenConsoleRulesFenceProbability => '围栏外出触发概率';

  @override
  String get datagenConsoleRulesFenceDuration => '围栏外出持续范围';

  @override
  String get datagenConsoleRulesHealthProbability => '健康异常触发概率';

  @override
  String get datagenConsoleRulesFever => '发热持续范围';

  @override
  String get datagenConsoleRulesMotility => '消化动力下降持续范围';

  @override
  String get datagenConsoleRulesUnitMinutes => '分钟';

  @override
  String get datagenConsoleRulesUnitHours => '小时';

  @override
  String get datagenConsoleRulesUnitPercent => '%';

  @override
  String get datagenConsoleRulesSave => '保存规则';

  @override
  String get datagenConsoleRulesReset => '恢复默认';

  @override
  String get datagenConsoleRulesNote =>
      '规则按牧场保存，运行中修改后下一批数据生效；健康异常触发后按 50/50 随机选择发热或消化动力下降。';

  @override
  String get datagenConsoleInvalidRules => '规则配置无效，请检查范围';

  @override
  String get datagenConsoleRuntimeOnline => '在线';

  @override
  String get datagenConsoleRuntimeOffline => '离线';

  @override
  String get datagenConsoleRolePlatform => '平台管理员';

  @override
  String get datagenConsoleRoleB2b => 'B2B 管理员';

  @override
  String get datagenConsoleSelectFarm => '牧场';

  @override
  String get datagenConsoleTenant => '租户';

  @override
  String get datagenConsoleDeviceType => '设备类型';

  @override
  String get datagenConsoleAll => '全部';

  @override
  String get datagenConsoleTracker => '追踪器';

  @override
  String get datagenConsoleCapsule => '胶囊';

  @override
  String get datagenConsoleSearchHint => '搜索设备 / EUI / 牲畜';

  @override
  String get datagenConsoleColDevice => '设备';

  @override
  String get datagenConsoleColType => '类型';

  @override
  String get datagenConsoleColLivestock => '绑定牲畜';

  @override
  String get datagenConsoleColRuntime => '运行状态';

  @override
  String get datagenConsoleColFrequency => '仿真频率';

  @override
  String get datagenConsoleColLastGenerated => '最近生成';

  @override
  String get datagenConsoleSaveRange => '保存范围';

  @override
  String get datagenConsoleSelectFiltered => '选择筛选结果';

  @override
  String get datagenConsoleClearSelection => '清空选择';

  @override
  String datagenConsoleSelectedCount(int count) {
    return '已选择 $count 台';
  }

  @override
  String get datagenConsoleClearData => '清空仿真数据';

  @override
  String get datagenConsoleRange24h => '最近 24 小时';

  @override
  String get datagenConsoleRange7d => '最近 7 天';

  @override
  String get datagenConsoleRangeAll => '全部';

  @override
  String get datagenConsoleRangeCustom => '自定义';

  @override
  String get datagenConsoleFrom => '开始时间';

  @override
  String get datagenConsoleTo => '结束时间';

  @override
  String get datagenConsolePreview => '预览删除量';

  @override
  String get datagenConsoleDeletedTotal => '删除记录';

  @override
  String get datagenConsoleUnattributableRows => '无法归属并保留的记录';

  @override
  String get datagenConsoleCrossFarmLimit =>
      '清理按设备历史归属执行。设备迁移过牧场时，其仿真数据可能随任一归属牧场一起清理。';

  @override
  String get datagenConsoleRunningCannotClear => '请先停止仿真，再清理数据。';

  @override
  String get datagenConsoleConfirmClearTitle => '清空仿真数据';

  @override
  String get datagenConsoleConfirmClearWordHint => '输入“清空”确认';

  @override
  String get datagenConsoleConfirmClearAction => '确认清空';

  @override
  String get datagenConsoleOperationStart => '启动仿真';

  @override
  String get datagenConsoleOperationStop => '停止仿真';

  @override
  String get datagenConsoleOperationUpdateDevices => '调整设备范围';

  @override
  String get datagenConsoleOperationUpdateRules => '调整仿真规则';

  @override
  String get datagenConsoleOperationClear => '清理仿真数据';

  @override
  String get datagenConsoleColTime => '时间';

  @override
  String get datagenConsoleColOperator => '操作者';

  @override
  String get datagenConsoleNoOperations => '暂无操作记录';

  @override
  String get datagenConsoleRefresh => '刷新';

  @override
  String get datagenConsoleNever => '从未生成';

  @override
  String get datagenConsoleDevicesRequired => '启动仿真前请至少选择一台设备。';

  @override
  String datagenConsoleClearDone(int count) {
    return '清理完成，已删除 $count 条记录。';
  }

  @override
  String get tbWizardTitle => '开通设备';

  @override
  String get tbWizardStepPreflight => '预检';

  @override
  String get tbWizardStepConfirm => '确认';

  @override
  String get tbWizardStepResult => '结果';

  @override
  String get tbWizardEuiLabel => 'LoRa EUI';

  @override
  String get tbWizardPreflightAction => '预检设备';

  @override
  String get tbWizardAmbiguousWarning => '存在多个同名大小写变体的 TB 设备，请先人工确认 deviceId。';

  @override
  String get tbWizardLivestockLabel => '安装到牲畜';

  @override
  String get tbWizardNoLivestock => '暂不安装';

  @override
  String get tbWizardNoLivestockNote => '暂不安装仍可采集遥测，但围栏预警和牲畜健康计算不会生效。';

  @override
  String get tbWizardRecheck => '重新预检';

  @override
  String get tbWizardProvisionAction => '确认开通';

  @override
  String get tbWizardNsProject => 'NS 项目';

  @override
  String get tbWizardTbDevice => 'TB 设备';

  @override
  String get tbWizardProfile => 'Device Profile';

  @override
  String get tbWizardLatestTelemetry => '最近遥测';

  @override
  String get tbWizardMissing => '缺失';

  @override
  String get tbWizardNoTelemetry => '暂无遥测';

  @override
  String get tbWizardStatus => '开通状态';

  @override
  String get tbWizardStatusPendingNs => '等待 NS 配置';

  @override
  String get tbWizardStatusPendingTbDevice => '等待 TB 设备';

  @override
  String get tbWizardStatusPendingTelemetry => '等待真实遥测';

  @override
  String get tbWizardStatusReady => '可开通采集';

  @override
  String get tbWizardStatusPendingInstallation => '可采集，待安装';

  @override
  String get tbWizardStatusActive => '已启用';

  @override
  String tbWizardStatusUnknown(String status) {
    return '未知状态：$status';
  }

  @override
  String get tbWizardResultDevice => '设备创建';

  @override
  String get tbWizardResultBinding => 'TB 绑定';

  @override
  String get tbWizardResultActivation => '设备激活';

  @override
  String get tbWizardResultInstallation => '安装到牲畜';

  @override
  String get tbWizardResultFence => '围栏计算';

  @override
  String get tbWizardResultHealth => '健康计算';

  @override
  String get tbWizardInstalled => '已安装';

  @override
  String get tbWizardSkipped => '未安装';

  @override
  String get tbWizardEnabled => '已启用';

  @override
  String get tbWizardDisabled => '未启用';

  @override
  String get tbWizardTriggerDone => '已立即触发一次 TB 拉取。';

  @override
  String get tbWizardTriggerDisabled => 'TB 通道未启用，本次未触发拉取。';

  @override
  String get tbWizardTriggerBindingMissing => '未找到 RESOLVED 绑定，本次未触发拉取。';

  @override
  String get tbWizardTriggerFailed => 'TB 拉取触发失败，将等待下轮调度。';

  @override
  String tbWizardProvisionSuccess(String deviceCode) {
    return '设备 $deviceCode 添加成功';
  }

  @override
  String get tbWizardDeviceExists => '该设备已存在，重复提交只会更新绑定，不会重复创建设备。';

  @override
  String get tbWizardResultPending => '待确认';

  @override
  String get tbWizardErrorGeneric => '操作失败，请稍后重试或联系管理员。';

  @override
  String get tbWizardLivestockSearchHint => '搜索编号或设备';

  @override
  String get tbWizardFilterAll => '全部';

  @override
  String get tbWizardFilterHealth => '健康';

  @override
  String get tbWizardFilterConditions => '条件';

  @override
  String get tbWizardFilterAllDevices => '全部设备';

  @override
  String get tbWizardFilterWithoutDevice => '无设备';

  @override
  String get tbWizardFilterWithDevice => '有设备';

  @override
  String get tbWizardFilterHasLocation => '有位置';

  @override
  String get tbWizardFilterNoLocation => '无位置';

  @override
  String tbWizardLivestockCount(int shown, int total) {
    return '显示 $shown / 共 $total 头';
  }

  @override
  String get tbWizardLivestockNoMatch => '没有匹配的牲畜，请调整搜索或筛选条件。';

  @override
  String get tbWizardLocate => '定位';

  @override
  String tbWizardLocationTitle(String name) {
    return '定位：$name';
  }

  @override
  String get tbWizardErrorDuplicate => '设备已存在，请勿重复添加。';

  @override
  String get tbWizardErrorStateConflict => '设备状态冲突：若该设备曾被删除，请稍后重试或联系管理员。';

  @override
  String get tbWizardSortCode => '编号';

  @override
  String get tbWizardSortHealth => '健康';

  @override
  String get tbWizardSortLocation => '位置';

  @override
  String get tbWizardGenderUnknown => '未知';

  @override
  String get tbWizardLocationUnknown => '位置未知';

  @override
  String tbWizardLivestockSubtitle(
    String breed,
    String health,
    String gender,
    int deviceCount,
    String location,
  ) {
    return '$breed · $health · $gender · $deviceCount 台设备 · $location';
  }

  @override
  String tbWizardInstalledLivestockWarning(String livestockCode) {
    return '该设备已安装在牲畜 $livestockCode；更换目标前请先解绑。';
  }

  @override
  String healthTipAssigned(int value) {
    return '赋值：$value / 100';
  }

  @override
  String healthTipBasis(String detail) {
    return '取值：$detail';
  }

  @override
  String healthBasisBattery(int percent) {
    return '设备电量 $percent%';
  }

  @override
  String healthBasisSignal(int rssi, String snr) {
    return 'RSSI $rssi dBm，SNR $snr';
  }

  @override
  String healthBasisSignalNoSnr(int rssi) {
    return 'RSSI $rssi dBm';
  }

  @override
  String healthBasisOnlineHoursAgo(int hours) {
    return '最后上线于 $hours 小时前';
  }

  @override
  String get healthBasisOnlineWithinHour => '最后上线于 1 小时内';

  @override
  String get healthBasisTamperOk => '防拆卸未触发';

  @override
  String get healthBasisTamperTriggered => '防拆卸已触发';

  @override
  String get healthBasisReportingFresh => '最近 2 小时内有遥测上报';

  @override
  String get healthBasisReportingStale => '超过 2 小时无遥测上报';

  @override
  String get healthBasisMissing => '无原始读数';

  @override
  String get deploymentLicenseTitle => '部署授权';

  @override
  String get deploymentLicenseTenantLabel => '租户';

  @override
  String get deploymentLicenseNoTenants => '暂无租户';

  @override
  String get deploymentLicenseEnrollmentTitle => '授权登记信息';

  @override
  String get deploymentLicenseEnrollmentDesc => '以下信息用于向厂商申请授权文件，请连同租户信息一并提供。';

  @override
  String get deploymentLicenseInstallationId => '安装 ID';

  @override
  String get deploymentLicenseFingerprintHash => '指纹哈希';

  @override
  String get deploymentLicensePublicKeyId => '公钥 ID';

  @override
  String get deploymentLicenseGeneratedAt => '登记生成时间';

  @override
  String get deploymentLicenseCopied => '已复制到剪贴板';

  @override
  String get deploymentLicenseStatusTitle => '当前授权状态';

  @override
  String get deploymentLicenseStatusValid => '有效';

  @override
  String get deploymentLicenseStatusPendingActivation => '待激活';

  @override
  String get deploymentLicenseStatusExpired => '已过期';

  @override
  String get deploymentLicenseStatusSuspended => '已暂停';

  @override
  String get deploymentLicenseStatusUnknown => '未知';

  @override
  String get deploymentLicenseExpiresAt => '到期时间';

  @override
  String deploymentLicenseDaysRemaining(int days) {
    return '剩余 $days 天';
  }

  @override
  String deploymentLicenseDaysOverdue(int days) {
    return '已超期 $days 天';
  }

  @override
  String get deploymentLicenseIssuedAt => '签发时间';

  @override
  String get deploymentLicenseAcceptedAt => '激活时间';

  @override
  String get deploymentLicenseLastValidatedAt => '最近校验时间';

  @override
  String get deploymentLicenseLastResult => '最近校验结果';

  @override
  String get deploymentLicenseLastErrorCode => '最近错误码';

  @override
  String get deploymentLicenseMaxObservedAt => '最大观测时间';

  @override
  String get deploymentLicenseProtectionReason => '保护原因';

  @override
  String get deploymentLicenseLicenseId => '授权 ID';

  @override
  String get deploymentLicenseLicenseType => '授权类型';

  @override
  String get deploymentLicenseEffectiveTier => '生效档位';

  @override
  String get deploymentLicenseSubscriptionMapping => '订阅映射';

  @override
  String get deploymentLicenseSubscriptionStatus => '订阅状态';

  @override
  String get deploymentLicenseSubscriptionTrialEnds => '试用到期时间';

  @override
  String get deploymentLicenseRenewalGuidance =>
      '授权已过期或已暂停，系统功能受限。请联系厂商重新签发并导入新的授权文件以恢复服务。';

  @override
  String get deploymentLicenseUploadTitle => '导入授权文件';

  @override
  String get deploymentLicenseUploadDesc =>
      '请选择厂商签发的 .sllicense 授权文本文件。导入操作会直接驱动该租户的订阅状态，请谨慎操作。';

  @override
  String get deploymentLicensePickFile => '选择授权文件';

  @override
  String get deploymentLicenseUploadConfirmTitle => '确认导入授权';

  @override
  String deploymentLicenseUploadConfirmMessage(String fileName) {
    return '即将为该租户导入授权文件 $fileName，该操作会影响订阅状态，确认继续？';
  }

  @override
  String get deploymentLicenseUploadSuccess => '授权导入成功';

  @override
  String get deploymentLicenseUploadFailed => '授权导入失败';

  @override
  String get deploymentLicenseHostedTitle => '云端托管模式';

  @override
  String get deploymentLicenseHostedNotice =>
      '当前环境为云端托管模式，授权与订阅由平台统一管理，无需导入离线授权文件。';

  @override
  String get pilotLicenseGrantButton => '开通 365 天试点授权';

  @override
  String get pilotLicenseConfirmTitle => '确认开通试点授权';

  @override
  String get pilotLicenseConfirmMessage =>
      '将为该租户开通 365 天试点授权（试用为 PREMIUM 档），到期前可随时升级为正式订阅。确认继续？';

  @override
  String pilotLicenseGrantSuccess(String trialEndsAt) {
    return '试点授权已开通，试用到期：$trialEndsAt';
  }

  @override
  String get pilotLicenseGrantFailed => '试点授权开通失败';

  @override
  String get pilotLicenseStateConflict => '当前订阅状态不支持开通试点授权';

  @override
  String get forcedChangeTitle => '设置您的新密码';

  @override
  String get forcedChangeHint => '检测到您仍在使用初始密码。为保障安全，请先设置您自己的新密码，之后才能使用系统其他功能。';

  @override
  String get forcedChangeCurrent => '当前密码（初始密码）';

  @override
  String get forcedChangeNew => '新密码';

  @override
  String get forcedChangeConfirm => '确认新密码';

  @override
  String get forcedChangeRequired => '请输入密码';

  @override
  String get forcedChangeSubmit => '保存并继续';

  @override
  String get forcedChangeSuccess => '密码修改成功，请使用新密码重新登录';

  @override
  String get forcedChangeMismatch => '两次输入的新密码不一致';

  @override
  String get errorPasswordWeak => '新密码至少 8 位，且须包含大写字母、小写字母、数字和特殊符号';

  @override
  String get errorSiteQuotaExceeded => '围栏配额不足，无法创建';

  @override
  String get errorFenceInvalidField => '请求包含不允许的字段';

  @override
  String get errorBoundaryZonesOutside => '安全边界缩小后仍有区域越界，保存已拒绝';

  @override
  String get errorFenceDeleteAlertsNotAllowed => '三级农场不允许物理删除告警历史';

  @override
  String get loginCopyEnrollmentInfo => '复制登记信息（发给厂商）';

  @override
  String get loginEnrollmentCopied => '登记信息已复制，请发送给厂商获取授权文件';

  @override
  String get loginEnrollmentFailed => '获取登记信息失败，请稍后重试或联系厂商';

  @override
  String get loginDownloadAppLabel => '手机 App：';

  @override
  String get loginDownloadAndroid => 'Android APK';

  @override
  String get loginDownloadIos => 'iOS IPA';

  @override
  String get qrScanTitle => '扫描设备二维码';

  @override
  String get qrScanHint => '将设备二维码或条形码对准取景框';

  @override
  String get qrScanNotEui => '该条码不含有效的 LoRa EUI';

  @override
  String get qrScanPermissionDenied => '相机权限被拒绝，请在系统设置中开启后重试，或手动输入 EUI。';

  @override
  String get qrScanGenericError => '相机启动失败，请重试或手动输入 EUI。';

  @override
  String get qrScanManualEntry => '手动输入';

  @override
  String get qrScanRetry => '重试';

  @override
  String get qrScanTorch => '手电筒';

  @override
  String get tbWizardScanEui => '扫码填写';

  @override
  String get tbWizardBack => '上一步';

  @override
  String get tbWizardAnother => '再开通一台';

  @override
  String get deviceProfileRuleTitle => '设备配置管理';

  @override
  String get deviceProfileRuleHint =>
      '此列表决定设备开通向导认可哪些 TB 设备配置：配置名不在列表（或已停用）的设备，开通校验将显示“等待 TB 设备”。新增接入链路时在此添加映射，无需发版。';

  @override
  String deviceProfileRuleStat(int total, int enabled, int disabled) {
    return '共 $total 条规则 · 启用 $enabled · 停用 $disabled';
  }

  @override
  String get deviceProfileRuleReload => '刷新';

  @override
  String get deviceProfileRuleAdd => '新增规则';

  @override
  String get deviceProfileRuleEmpty => '暂无规则，点击“新增规则”创建';

  @override
  String get deviceProfileRuleColName => '设备配置（TB Profile）';

  @override
  String get deviceProfileRuleColType => '设备类型';

  @override
  String get deviceProfileRuleColStatus => '状态';

  @override
  String get deviceProfileRuleColRemark => '备注';

  @override
  String get deviceProfileRuleColUpdatedAt => '更新时间';

  @override
  String get deviceProfileRuleColActions => '操作';

  @override
  String get deviceProfileRuleSourceTb => 'TB';

  @override
  String get deviceProfileRuleSourceManual => '手动';

  @override
  String get deviceProfileRuleDisabledBadge => '已停用';

  @override
  String get deviceProfileRuleTypeEarTag => '耳标';

  @override
  String get deviceProfileRuleTypeTracker => '牛羊追踪器';

  @override
  String get deviceProfileRuleTypeCapsule => '瘤胃胶囊';

  @override
  String get deviceProfileRuleEnabled => '启用';

  @override
  String get deviceProfileRuleDisabled => '停用';

  @override
  String get deviceProfileRuleToggleFailed => '切换失败';

  @override
  String get deviceProfileRuleDeleted => '已删除';

  @override
  String get deviceProfileRuleDeleteTitle => '删除设备配置规则';

  @override
  String get deviceProfileRuleDeleteBody => '确认删除 ';

  @override
  String deviceProfileRuleDeleteWarn(String name) {
    return '删除后，挂在此配置「$name」下的设备开通校验将显示“等待 TB 设备”，无法完成开通。不影响 TB 平台上的设备与遥测数据。';
  }

  @override
  String get deviceProfileRuleAddTitle => '新增设备配置规则';

  @override
  String get deviceProfileRuleEditTitle => '编辑设备配置规则';

  @override
  String get deviceProfileRuleFieldName => 'TB 设备配置';

  @override
  String get deviceProfileRulePickTb => '选择 TB 设备配置';

  @override
  String get deviceProfileRuleManualInput => '或 手动输入配置名 →';

  @override
  String get deviceProfileRuleManualHint => '输入 TB 设备配置名';

  @override
  String get deviceProfileRuleUseTbList => '← 从 TB 列表选择';

  @override
  String get deviceProfileRuleTbUnavailable => 'TB 暂不可达，请手动输入配置名';

  @override
  String get deviceProfileRuleTagTaken => '已添加';

  @override
  String get deviceProfileRuleFieldDeviceType => '设备类型';

  @override
  String get deviceProfileRuleTypeHelp => '决定开通后设备的能力口径（GPS / 活动量 / 健康监测）。';

  @override
  String get deviceProfileRuleEnabledHelp =>
      '停用后该配置下的设备开通校验不通过（显示“等待 TB 设备”），可随时重新启用。';

  @override
  String get deviceProfileRuleFieldRemark => '备注';

  @override
  String get deviceProfileRuleRemarkHint => '选填，如：旧链路配置，仅兼容存量设备';

  @override
  String get deviceProfileRuleNameRequired => '配置名不能为空';

  @override
  String get deviceProfileRuleDuplicateLocal => '已存在同名规则';

  @override
  String get gatewayListTitle => '网关位置';

  @override
  String get gatewayLoadFailed => '网关列表加载失败';

  @override
  String get gatewayEmptyHint => '本牧场暂无通联网关记录。设备上报数据后，其使用的网关会自动出现在这里。';

  @override
  String get gatewayHintCard => '网关是通讯距离计算的基准点。请把手机带到网关安装点旁（10 米内）再标记。';

  @override
  String gatewaySectionUnmarked(int n) {
    return '未标记网关（$n）';
  }

  @override
  String gatewaySectionRegistered(int n) {
    return '已登记网关（$n）';
  }

  @override
  String get gatewayListFootnote =>
      '列表来自本牧场设备实际通联记录（近 90 天），不做手工输入 ID。信号分档基于 30 天滑窗 RSSI 均值。';

  @override
  String get gatewayLastSeenUnknown => '最后通信未知';

  @override
  String get gatewayLastSeenNow => '最后通信 1 分钟内';

  @override
  String gatewayLastSeenMinutes(int n) {
    return '最后通信 $n 分钟前';
  }

  @override
  String gatewayLastSeenHours(int n) {
    return '最后通信 $n 小时前';
  }

  @override
  String gatewayLastSeenDate(String d) {
    return '最后通信 $d';
  }

  @override
  String gatewayFrames30d(int n) {
    return '近 30 天 $n 帧';
  }

  @override
  String gatewayMarkedBy(String t) {
    return '已登记 · $t 标记';
  }

  @override
  String get linkTierStable => '信号稳定';

  @override
  String get linkTierWeak => '信号偏弱';

  @override
  String get linkTierEdge => '信号边缘';

  @override
  String get linkTierUnknown => '信号未知';

  @override
  String get gatewayRemarkAction => '重新标记';

  @override
  String get gatewayMarkAction => '去标记';

  @override
  String gatewayMarkTitle(String id) {
    return '标记网关 $id';
  }

  @override
  String get gatewayLocPermDenied => '未获得定位权限，请在系统设置中开启';

  @override
  String get gatewayAccuracyTooLow => '定位精度过低，请到开阔处重试';

  @override
  String get gatewayOverwriteTitle => '该网关已有坐标';

  @override
  String gatewayOverwriteBody(String t) {
    return '原标记时间 $t。网关坐标全局唯一，覆盖后所有牧场均按新坐标计算通讯距离。';
  }

  @override
  String get gatewayOverwriteConfirm => '覆盖标记';

  @override
  String get gatewayMarkOverwrittenDone => '已覆盖原坐标';

  @override
  String get gatewayMarkDone => '网关位置已登记';

  @override
  String gatewayAccuracyReady(String m) {
    return 'GPS 已就绪 · 精度约 ±$m 米';
  }

  @override
  String get gatewayLocating => '正在获取定位…';

  @override
  String get gatewayLat => '纬度';

  @override
  String get gatewayLng => '经度';

  @override
  String get gatewayMarkSubmit => '确认标记此位置';

  @override
  String get gatewayOverwriteSubmit => '覆盖并标记此位置';

  @override
  String get gatewayMarkFootnote => '默认使用当前定位，可在地图上拖动微调；精度大于 ±50m 时建议到开阔处重试。';

  @override
  String get gatewayMineEntryDesc => '登记网关坐标，计算通讯距离';

  @override
  String get gatewayDistanceTitle => '通讯距离';

  @override
  String get gatewayDistanceUnknown => '未知（无定位）';

  @override
  String get gatewayDistanceUnknownHint => '设备未获得 GPS 定位，距离以信号强度档位参考。';

  @override
  String get gatewayNearestTag => '最近';

  @override
  String gatewayMeters(int n) {
    return '$n 米';
  }

  @override
  String gatewayMedianSub(int n) {
    return '30 天中位 $n 米';
  }

  @override
  String get gatewayInferredTag => '推断';

  @override
  String gatewayInferredRange(int a, int b) {
    return '约 $a–$b 米';
  }

  @override
  String get gatewayAdminTitle => '网关登记对账';

  @override
  String get gatewayAdminRegistered => '已登记';

  @override
  String get gatewayAdminUnmarked => '未标记';

  @override
  String get gatewayAdminMarkRate => '标记率';

  @override
  String gatewayAdminUnmarkedList(int n) {
    return '未标记网关（$n）';
  }

  @override
  String gatewayAdminRegisteredList(int n) {
    return '已登记网关（$n）';
  }

  @override
  String gatewayAdminMarkedBy(String u, String s) {
    return '标记人 $u · 来源 $s';
  }

  @override
  String get gatewayAdminFootnote =>
      '对账口径：近 90 天遥测中出现过的非空 gateway_id（剔除仿真网关）与登记表求差。只读视图。';

  @override
  String get commonSubmitting => '提交中…';

  @override
  String get gatewayLocUnavailable => '浏览器定位不可用，可直接在地图上拖动选点';

  @override
  String get coverageTitle => '信号覆盖诊断';

  @override
  String get coverageMineEntryDesc => '热力图与网关位置调整建议';

  @override
  String coverageAccumulating(int n) {
    return '数据积累中：近 30 天窗口已积累 $n 天。真实设备持续打数满 30 天后，覆盖诊断与调整建议将可用。';
  }

  @override
  String coverageWindowFrames(int n) {
    return '近 30 天 · $n 帧';
  }

  @override
  String get coverageStatStable => '稳定';

  @override
  String get coverageStatWeak => '偏弱';

  @override
  String get coverageStatEdge => '边缘';

  @override
  String get coverageLegendGood => '信号好';

  @override
  String get coverageLegendPoor => '信号差';

  @override
  String get coverageLegendNoData => '无数据';

  @override
  String get coverageAdviceTitle => '调整建议（方向性 · 百米级）';

  @override
  String get coverageAdviceNone => '覆盖良好，无需调整网关位置';

  @override
  String get coverageAdviceAddGateway => '建议增补网关';

  @override
  String coverageAdviceMoveAntenna(String dir) {
    return '弱区集中$dir向：建议天线抬高或向该方向迁移';
  }

  @override
  String get coverageAdviceAtCluster => '弱覆盖活动区';

  @override
  String get coverageAdviceWeakDirection => '方向集中';

  @override
  String coverageAdviceCoord(String lat, String lng) {
    return '建议点位：$lat, $lng';
  }

  @override
  String coverageAdviceExpected(int before, int after) {
    return '预期边缘帧占比 $before% → $after%';
  }

  @override
  String coverageAdviceCaliber(String gain) {
    return '路损模型预测（RSSI 增益约 ${gain}dB）· 方向性参考，精度为百米级';
  }

  @override
  String get coverageFootnote =>
      '热力图基于近 30 天真实上报帧按 100m 网格聚合。动物体位遮挡导致 RSSI 波动约 ±10dB，建议仅作方向性决策参考。';

  @override
  String gatewayFollowLive(Object m) {
    return '自动跟随手机定位 · 精度约 ±$m 米（拖动地图可微调）';
  }

  @override
  String get gatewayFollowManual => '手动模式';

  @override
  String get overviewSectionStatus => '牧场状态';

  @override
  String get overviewSectionAlerts => '告警';

  @override
  String get overviewSectionHealth => '健康管理';

  @override
  String get ranchSceneFeverMgmt => '发热管理';

  @override
  String get ranchSceneDigestiveMgmt => '消化管理';

  @override
  String get ranchSceneEstrusMgmt => '发情管理';

  @override
  String get ranchSceneEpidemic => '疫病防控';

  @override
  String get aiObserveTitle => '智能健康观察';

  @override
  String get aiBandCalm => '平稳';

  @override
  String get aiBandWatch => '留意';

  @override
  String get aiBandAlarm => '警惕';

  @override
  String get reconcileSceneAbnormal => '场景异常';

  @override
  String get reconcileHeadUnit => '只';

  @override
  String get reconcileActiveTickets => '活跃健康单';

  @override
  String get reconcileTicketUnit => '张';

  @override
  String get reconcileOffBy => '差';

  @override
  String get heroTitleCalm => '牧场一切平稳';

  @override
  String get heroTitleNeedsAttention => '牧场需要关注';

  @override
  String heroDatePattern(int m, int d, String w) {
    return '$m月$d日 星期$w';
  }

  @override
  String get weekday0 => '日';

  @override
  String get weekday1 => '一';

  @override
  String get weekday2 => '二';

  @override
  String get weekday3 => '三';

  @override
  String get weekday4 => '四';

  @override
  String get weekday5 => '五';

  @override
  String get weekday6 => '六';

  @override
  String heroSub(int healthy, int total) {
    return '$healthy/$total 只健康';
  }

  @override
  String heroAttentionHealth(int count) {
    return '$count 只健康严重';
  }

  @override
  String heroAttentionOutside(int count) {
    return '$count 头越栏';
  }

  @override
  String heroAttentionAlerts(int count) {
    return '$count 条严重告警';
  }

  @override
  String get ranchOutsideFenceTitle => '越栏牲畜';

  @override
  String get ranchOutsideFenceHint => '点击查看个体详情';

  @override
  String get ranchOutsideFenceStatus => '越出所有活动围栏';

  @override
  String get ranchOutsideFenceView => '查看围栏状态';

  @override
  String get ranchSevereAlertTitle => '严重告警';

  @override
  String get ranchSevereAlertHint => '点击查看告警详情';

  @override
  String get ranchSevereAlertCenter => '查看告警中心';

  @override
  String get ranchCriticalLivestockTitle => '健康严重牲畜';

  @override
  String get ranchCriticalLivestockHint => '点击查看个体详情';

  @override
  String get ranchCriticalLivestockEmpty => '暂无明细';

  @override
  String get ranchCriticalAlertHistory => '查看健康告警记录';

  @override
  String get heroRingLabel => '健康率';

  @override
  String get heroChipHead => '头在养';

  @override
  String get heroChipDevice => '设备在线';

  @override
  String get secNeedsAttention => '当前告警';

  @override
  String secNeedsAttentionTotal(int n) {
    return '共 $n 起 · 点击进入';
  }

  @override
  String get tileFence => '围栏';

  @override
  String get tileHealth => '健康';

  @override
  String get tileDevice => '设备';

  @override
  String get tileFenceSubClear => '无越界';

  @override
  String get tileHealthSubNone => '暂无异常';

  @override
  String get tileDeviceNormal => '正常';

  @override
  String get secHealthMgmt => '健康管理';

  @override
  String get secHealthAll => '全部 ›';

  @override
  String get pillSteady => '平稳';

  @override
  String pillAbnormal(int n) {
    return '$n 只异常';
  }

  @override
  String pillHigh(int n) {
    return '$n 只高分';
  }

  @override
  String pillRate(String rate) {
    return '$rate%';
  }

  @override
  String sceneFeverFoot(int fever, int low) {
    return '$fever 只发烧 · $low 只低热';
  }

  @override
  String sceneFeverFootOver(int n) {
    return '，$n 只持续超 6 小时';
  }

  @override
  String get sceneFeverCalm => '体温均在正常区间';

  @override
  String sceneDigestiveFoot(int n) {
    return '$n 只反刍偏低';
  }

  @override
  String get sceneDigestiveCalm => '反刍频率均在正常区间';

  @override
  String sceneEstrusFoot(int n) {
    return '$n 只进入配种窗口';
  }

  @override
  String get sceneEstrusCalm => '暂无高分个体，适合巡查';

  @override
  String sceneEpidemicFootBelow(String rate) {
    return '7 日异常率 $rate%，低于警戒线';
  }

  @override
  String sceneEpidemicFootAbove(String rate) {
    return '7 日异常率 $rate%，已超警戒线';
  }

  @override
  String sceneEpidemicFootNoSource(String rate) {
    return '7 日异常率 $rate% · ';
  }

  @override
  String get sceneEpidemicFootNoSourceTag => '未标记源头';

  @override
  String aiSummaryWatching(int n) {
    return '$n 只持续观察';
  }

  @override
  String get aiNotReady => 'AI 观察暂未开启，恢复后自动展示';

  @override
  String get recHint => '（可能有单未开出，建议巡检）';

  @override
  String get workbenchImmediate => '立即处置';

  @override
  String get workbenchImmediateSub => '越界 · 疫病 · 拆卸';

  @override
  String get workbenchImmediateTileSub => '越界 · 疫病 · 拆卸';

  @override
  String get workbenchField => '现场巡检';

  @override
  String get workbenchFieldSub => '接近 · 低电 · 离线';

  @override
  String get workbenchFieldTileSub => '接近 · 低电 · 离线';

  @override
  String get workbenchObserve => '持续观察';

  @override
  String get workbenchObserveSub => 'AI 留意 · 未开单';

  @override
  String get workbenchObserveTileSub => 'AI 留意 · 未开单';

  @override
  String get workbenchResolved => '今日已处理';

  @override
  String get workbenchResolvedSub => '今日关单';

  @override
  String get workbenchAllBuckets => '全部';

  @override
  String get workbenchAllAssets => '全部资产';

  @override
  String get workbenchLivestock => '牲畜';

  @override
  String get workbenchHerd => '牛群';

  @override
  String get workbenchFence => '围栏';

  @override
  String get workbenchDevice => '设备';

  @override
  String get workbenchContextOverview => '概览：牧场现状';

  @override
  String get workbenchContextFence => '围栏：空间资产';

  @override
  String get workbenchContextAlert => '告警：统一处置';

  @override
  String workbenchViewAll(int count) {
    return '查看全部 $count 条';
  }

  @override
  String get workbenchLoadMore => '加载更多';

  @override
  String workbenchShownOf(int shown, int total) {
    return '已显示 $shown / $total';
  }

  @override
  String get workbenchNextStep => '下一步建议';

  @override
  String get workbenchNow => '现在';

  @override
  String get workbenchKeyMetrics => '关键指标';

  @override
  String get workbenchEvidence => '证据';

  @override
  String get workbenchLifecycle => '生命周期';

  @override
  String get workbenchAffected => '影响数量';

  @override
  String get workbenchSeverity => '级别';

  @override
  String get workbenchFirstReport => '最早上报';

  @override
  String get workbenchAiBand => 'AI 结论';

  @override
  String get workbenchAiScore => '技术评分';

  @override
  String get workbenchEvidenceCount => '证据数量';

  @override
  String get workbenchUnread => '未读';

  @override
  String get workbenchRecommendFence => '先定位围栏与受影响牲畜';

  @override
  String get workbenchRecommendLivestock => '先查看病程与关键指标';

  @override
  String get workbenchRecommendDevice => '先检查设备佩戴与信号';

  @override
  String get workbenchRecommendHerd => '先确认牛群异常分布';

  @override
  String get workbenchRecommendResolved => '确认处理结果与后续观察';

  @override
  String get workbenchActionMap => '联动地图';

  @override
  String get workbenchActionTrajectory => '轨迹';

  @override
  String get workbenchActionMarkRead => '标记已读';

  @override
  String get workbenchActionProcess => '处理';

  @override
  String get workbenchActionLivestock => '牛详情';

  @override
  String get workbenchActionFence => '围栏';

  @override
  String get workbenchActionDevice => '设备';

  @override
  String get workbenchActionAi => 'AI 证据';

  @override
  String get workbenchTechnicalEvidence => '技术证据已折叠';

  @override
  String get workbenchResolvedAt => '处理时间';

  @override
  String get workbenchProcessedToast => '告警已处理';

  @override
  String get workbenchReadToast => '已标记为已读';

  @override
  String get workbenchEmpty => '当前筛选无告警';

  @override
  String get workbenchEmptyHint => '试试切换风险桶或资产范围';

  @override
  String get workbenchAiRanking => '谁最需要关注';

  @override
  String get workbenchClose => '关闭';

  @override
  String get livestockSignalHealthNormal => '健康';

  @override
  String get livestockSignalHealthWatch => '关注';

  @override
  String get livestockSignalHealthCritical => '异常';

  @override
  String get livestockSignalAiObserve => 'AI 观察';

  @override
  String get livestockSignalAiAlert => 'AI 异常';

  @override
  String get livestockSignalFenceApproach => '接近围栏';

  @override
  String get livestockSignalFenceBreach => '越出围栏';

  @override
  String get livestockSignalPresenceReturnHome => '待归栏';

  @override
  String get livestockSignalDeviceOffline => '设备离线';

  @override
  String get livestockSignalDeviceFault => '设备故障';

  @override
  String livestockSignalMoreCount(int count) {
    return '+$count';
  }

  @override
  String get livestockMetricRumenTemperature => '瘤胃温度';

  @override
  String livestockMetricTemperatureValue(double value) {
    final intl.NumberFormat valueNumberFormat =
        intl.NumberFormat.decimalPattern(localeName);
    final String valueString = valueNumberFormat.format(value);

    return '$valueString°C';
  }

  @override
  String get livestockMetricRumenMotility => '蠕动次数';

  @override
  String livestockMetricMotilityValue(double value) {
    final intl.NumberFormat valueNumberFormat =
        intl.NumberFormat.decimalPattern(localeName);
    final String valueString = valueNumberFormat.format(value);

    return '$valueString 次/分';
  }

  @override
  String get livestockMetricNoData => '暂无数据';

  @override
  String get livestockMetricDelayed => '数据延迟';

  @override
  String get livestockMetricStale => '数据过期';

  @override
  String get mapSignalNoPosition => '无定位';

  @override
  String mapSignalNoPositionLivestock(String codes) {
    return '无定位：$codes';
  }

  @override
  String get mapSignalDelayedPosition => '定位延迟';

  @override
  String get mapSignalStalePosition => '定位过期';

  @override
  String get signalSyncStale => '实时信号同步中断，正在自动恢复';

  @override
  String get signalSyncRetry => '立即重试';

  @override
  String get signalSyncForbidden => '当前账号无权获取该牧场的实时信号，实时位置与状态不可用';

  @override
  String get signalSyncConnecting => '正在连接实时信号…';

  @override
  String get epidemicNoSourceTitle => '暂无标记的疑似源头';

  @override
  String get epidemicNoSourceBodyV2 =>
      '当前牧场还没有确认染病的牲畜。从围栏页选择牛只，在详情页即可标记疑似患病，系统将自动生成接触追踪与处置建议。';

  @override
  String get epidemicGoPickLivestock => '去选择病牛';

  @override
  String get markDiseasedFromAlarm => '来自告警';

  @override
  String get alertsMarkAsSource => '标记为源头';

  @override
  String get markDiseasedTitle => '标记疑似患病源头';

  @override
  String get markDiseasedDiseaseLabel => '病种（单选）';

  @override
  String get markDiseasedFootMouth => '口蹄疫疑似';

  @override
  String get markDiseasedTuberculosis => '牛结核疑似';

  @override
  String get markDiseasedBrucellosis => '布病疑似';

  @override
  String get markDiseasedDiarrhea => '腹泻类疾病';

  @override
  String get markDiseasedOther => '其他';

  @override
  String get markDiseasedOtherHint => '请输入病种名称（必填）';

  @override
  String get markDiseasedHint => '标记后将立即分析该牛近 72 小时的接触轨迹，生成接触追踪与处置建议。';

  @override
  String get markDiseasedConfirm => '确认标记';

  @override
  String markDiseasedDone(int contacts) {
    return '已标记，接触分析完成（$contacts 次接触）';
  }

  @override
  String get markDiseasedNoGps => '已标记，但近 72 小时无定位轨迹，接触网络为空';

  @override
  String get markDiseasedFailedTryAgain => '标记失败，请重试';

  @override
  String get markDiseasedEntryButton => '🦠 标记疑似患病';

  @override
  String get unmarkDiseasedButton => '取消染病标记';

  @override
  String get viewWorkbenchButton => '查看疫病防控';

  @override
  String markedSourceDuration(String duration) {
    return '已标记 $duration';
  }

  @override
  String markedSourceContacts(int count) {
    return '接触 $count 头 · 见「疫病防控」工作台';
  }

  @override
  String get unmarkConfirmTitle => '取消染病标记？';

  @override
  String unmarkConfirmBody(String livestockCode) {
    return '将同时取消 $livestockCode 作为源头的全部未完成处置单。';
  }

  @override
  String get unmarkKeep => '保留标记';

  @override
  String get unmarkConfirm => '确认取消';

  @override
  String get unmarkDone => '已取消染病标记';

  @override
  String get upsellTitle => '疫病防控需要 Premium';

  @override
  String get upsellBody => '标记疑似患病、接触追踪与四级处置属于 Premium 功能（epidemic_alert）。';

  @override
  String get upsellLater => '暂不升级';

  @override
  String get upsellLearnMore => '了解 Premium';

  @override
  String durationMinutesShort(int minutes) {
    return '$minutes 分钟';
  }

  @override
  String durationHoursShort(int hours) {
    return '$hours 小时';
  }

  @override
  String durationDaysShort(int days) {
    return '$days 天';
  }

  @override
  String get fenceEditTargetMissing => '该围栏已被删除，编辑已取消';

  @override
  String get epidemicPathRiskHint => '按接触事件风险分累加（0-100），仅显示 ≥70 的高风险路径';

  @override
  String get epidemicPathSourceTag => '源头';

  @override
  String epidemicDispositionRegistered(
    String livestock,
    String action,
    String due,
  ) {
    return '已为 $livestock 登记「$action」任务$due';
  }

  @override
  String epidemicDispositionExisting(Object action, Object livestock) {
    return '$livestock 已有进行中的「$action」任务';
  }

  @override
  String epidemicDispositionDone(Object action, Object livestock) {
    return '$livestock 的「$action」任务已完成';
  }

  @override
  String epidemicDispositionCancelled(Object action, Object livestock) {
    return '$livestock 的「$action」任务已取消';
  }

  @override
  String get epidemicDispositionRegisterFailed => '登记失败，请重试';

  @override
  String get epidemicCompleteAction => '完成';

  @override
  String get epidemicCancelAction => '取消';

  @override
  String epidemicCompleteConfirm(Object action, Object livestock) {
    return '确认将 $livestock 的「$action」任务标记为已完成？';
  }

  @override
  String epidemicCancelConfirm(Object action, Object livestock) {
    return '确认取消 $livestock 的「$action」任务？取消后可重新登记。';
  }

  @override
  String get epidemicDispRegisteredTag => '已登记';

  @override
  String epidemicDispositionDueBy(Object due) {
    return '，请在 $due 前完成';
  }

  @override
  String get epidemicDispCompletedTag => '已完成';

  @override
  String get epidemicDispCancelledTag => '已取消';

  @override
  String get healthPhysiologyTitle => '生理记录';

  @override
  String healthPhysiologyStageLactating(int n) {
    return '泌乳期 · 第 $n 天';
  }

  @override
  String get healthPhysiologyStageDry => '干奶期';

  @override
  String get healthPhysiologyEventCalving => '产犊';

  @override
  String get healthPhysiologyEventBreeding => '配种';

  @override
  String get healthPhysiologyEventPregnancyCheck => '妊娠检查';

  @override
  String get healthPhysiologyEventDryOff => '干奶';

  @override
  String get healthPhysiologyEventIllness => '发病';

  @override
  String get healthPhysiologyEventRecovery => '康复';

  @override
  String get healthPhysiologyAddRecord => '＋ 记录';

  @override
  String get healthPhysiologyEmptyTitle => '尚无生理记录';

  @override
  String get healthPhysiologyEmptyHint => '点“＋ 记录”开始建档';

  @override
  String get healthPhysiologyWindowActive => '窗口中';

  @override
  String get healthPhysiologySourceManual => '手工录入';

  @override
  String healthPhysiologySourceDisposition(int refId) {
    return '来源：疫病处置单 #$refId · 处置中';
  }

  @override
  String get healthPhysiologySourceAlertConfirm => '告警确认';

  @override
  String get healthPhysiologyErrorTitle => '⚠️ 生理记录暂时不可用';

  @override
  String get healthPhysiologyErrorDesc => '数据没有丢失——服务恢复后自动重试。';

  @override
  String get healthPhysiologyRetry => '重新加载';

  @override
  String get healthPhysiologySheetTitle => '新增生理记录';

  @override
  String get healthPhysiologyOccurredDate => '发生日期';

  @override
  String get healthPhysiologyNoteHint => '备注（选填，≤500 字）…';

  @override
  String get healthPhysiologyIllnessNote => '录“发病”无结束日期字段——康复日后录“康复”事件即闭合窗口。';

  @override
  String get healthPhysiologySaveFailed => '保存失败，请稍后重试';

  @override
  String get healthPhysiologyEditSheetTitle => '编辑生理记录';

  @override
  String get healthPhysiologyDeleteTitle => '删除生理记录';

  @override
  String get healthPhysiologyDeleteConfirm => '删除后不可恢复，确定删除这条记录吗？';

  @override
  String get healthPhysiologyDelete => '删除';

  @override
  String get healthDrinkingTitle => '饮水行为';

  @override
  String healthDrinkingTodayCount(int n) {
    return '$n 次 / 今日';
  }

  @override
  String get healthDrinkingTodayUnit => '次 / 今日';

  @override
  String get healthDrinkingLastDrink => '上次饮水';

  @override
  String healthDrinkingMinutesAgo(int n) {
    return '$n 分钟前';
  }

  @override
  String healthDrinkingYesterdayAt(String time) {
    return '昨天 $time';
  }

  @override
  String healthDrinkingPeerBaseline(String group, String n) {
    return '同类$group均值 $n 次/日';
  }

  @override
  String healthDrinkingOwnBaseline(String m) {
    return '本牛基线 $m 次/日';
  }

  @override
  String healthDrinkingPeerInsufficient(int minDays) {
    return '同类样本暂不足（需 ≥$minDays 个达标样本日）';
  }

  @override
  String get healthDrinkingPeerGroupLactating => '成母牛';

  @override
  String get healthDrinkingPeerGroupDry => '干奶';

  @override
  String healthDrinkingFeverContext(String date, int n, int percent) {
    return '$date $n 次：当日发热覆盖约 $percent%，发热期间饮水减少属常见现象；发热期数据不参与异常判定与基线计算';
  }

  @override
  String get healthDrinkingDayMon => '一';

  @override
  String get healthDrinkingDayTue => '二';

  @override
  String get healthDrinkingDayWed => '三';

  @override
  String get healthDrinkingDayThu => '四';

  @override
  String get healthDrinkingDayFri => '五';

  @override
  String get healthDrinkingDaySat => '六';

  @override
  String get healthDrinkingDaySun => '日';

  @override
  String get healthDrinkingDayToday => '今';

  @override
  String get healthDrinkingWeekdayPrefix => '周';

  @override
  String get healthDrinkingStateNoData => '暂无饮水数据';

  @override
  String get healthDrinkingNoDataDesc => '该牲畜尚未绑定瘤胃胶囊，绑定后约 24 小时内建立基线并开始统计';

  @override
  String get healthDrinkingNoDataChip => '未绑定 RBC 胶囊';

  @override
  String get healthDrinkingStateBuilding => '基线建立中';

  @override
  String healthDrinkingBuildingDesc(int n, int min) {
    return '已积累 $n 天数据，检测算法需 ≥$min 天有效数据才能可靠区分饮水谷与体温波动';
  }

  @override
  String healthDrinkingBuildingChip(int n, int min) {
    return '$n / $min 天';
  }

  @override
  String get healthDrinkingStateBackfill => '数据补传中';

  @override
  String get healthDrinkingStateError => '饮水数据暂时不可用';

  @override
  String get healthDrinkingErrorDesc =>
      '检测服务暂时无法访问，你的数据没有丢失——恢复后（通常几分钟内）将自动补算今日统计。';

  @override
  String get healthDrinkingRetry => '重新加载';

  @override
  String get healthDrinkingDetailTitle => '饮水行为详情';

  @override
  String get healthDrinkingTimeDistribution => '今日饮水时刻分布';

  @override
  String healthDrinkingTotalToday(int n) {
    return '共 $n 次';
  }

  @override
  String healthDrinkingConcentration(int percent) {
    return '$percent% 饮水集中在饲喂/挤奶后，与本牛日常习惯一致';
  }

  @override
  String get healthDrinkingTempOverlay => '48h 温度×饮水';

  @override
  String get healthDrinkingSegSelf => '本牛';

  @override
  String get healthDrinkingSegPeer => '同类';

  @override
  String get healthDrinkingHonestyNote =>
      '数据为瘤胃温度自动检测，更新延迟约 30 分钟；夏季水温接近体温时部分饮水可能未被识别（检出的均可靠）。发热期数据不参与异常判定与基线计算。';

  @override
  String get healthDrinkingTempUnavailable => '暂无温度数据';

  @override
  String get healthDrinkingLegendTemp => '瘤胃温度';

  @override
  String get healthDrinkingLegendValley => '饮水谷（点=谷底）';

  @override
  String get healthDrinkingLegendBaseline => '基线';

  @override
  String get healthDrinkingLegendFever => '发热期+6h 缓冲';

  @override
  String get healthDrinkingLegendEvent => '饮水事件（谷底≈饮水结束）';

  @override
  String get healthDrinkingLegendZone => '饲喂/挤奶时段';

  @override
  String get healthDrinkingZoneFeed => '饲喂后';

  @override
  String get healthDrinkingZoneMilking => '挤奶后';

  @override
  String get healthDrinkingZoneEvening => '傍晚高峰';

  @override
  String healthDrinkingAxisHour(int h) {
    return '$h时';
  }

  @override
  String get healthDrinkingPeerCompareTitle => '同类成母牛均值对比';

  @override
  String get healthDrinkingPeerCompareSelf => '本牛近 7 日';

  @override
  String get healthDrinkingPeerComparePeer => '同类均值';

  @override
  String healthDrinkingPerDay(String v) {
    return '$v 次/日';
  }

  @override
  String healthDrinkingPendingGroupTitle(int n) {
    return '待标记（$n）';
  }

  @override
  String healthDrinkingEventListTitle(int n) {
    return '今日饮水事件（$n）';
  }

  @override
  String get healthDrinkingConfirm => '确认';

  @override
  String get healthDrinkingReject => '误报';

  @override
  String get healthDrinkingLabelConfirmed => '已确认';

  @override
  String get healthDrinkingLabelRejected => '误报';

  @override
  String get healthDrinkingLabelUnlabeled => '未标记';

  @override
  String get healthDrinkingNeedsVerification => '待核实';

  @override
  String get healthDrinkingSourceManual => '补录';

  @override
  String get healthDrinkingAddManual => '＋ 漏报补录';

  @override
  String get healthDrinkingNoEventsToday => '今日未检出饮水事件';

  @override
  String get healthDrinkingSaveFailed => '保存失败，请稍后重试';

  @override
  String get healthDrinkingManualSheetTitle => '补录饮水事件';

  @override
  String get healthDrinkingManualTimeLabel => '时刻';

  @override
  String get healthDrinkingManualTimeHint => 'yyyy-MM-dd HH:mm（本地时间）';

  @override
  String get healthDrinkingManualTimeInvalid => '时刻格式不正确，应为 yyyy-MM-dd HH:mm';

  @override
  String get healthDrinkingManualTimeFuture => '时刻不能晚于现在';

  @override
  String get healthDrinkingManualNoteHint => '备注（选填，≤500 字）…';

  @override
  String get healthDrinkingTierBadge => 'Premium+';

  @override
  String get healthDrinkingLockedMessage => '同类对比（按品种/月龄段分组）为 Premium 权益';

  @override
  String get healthDrinkingUpgrade => '升级解锁';

  @override
  String get healthDrinkingLayerFever => '发热标记 ✓';

  @override
  String get healthDrinkingLayerDrinking => '饮水事件 ✓';

  @override
  String get healthDrinkingLayerBaseline => '基线 ✓';

  @override
  String get tenantCreateTitle => '创建租户';

  @override
  String get tenantCreateNameLabel => '名称 *';

  @override
  String get tenantCreateNameHint => '请输入租户名称';

  @override
  String get tenantCreateNameRequired => '名称不能为空';

  @override
  String get tenantCreateContactNameLabel => '联系人';

  @override
  String get tenantCreateContactPhoneLabel => '联系电话';

  @override
  String get tenantCreateSubmit => '创建';

  @override
  String get tenantCreateSuccess => '租户创建成功';

  @override
  String get tenantCreateFailed => '创建失败:';

  @override
  String get tenantPilotCardTitle => '云端试点授权';

  @override
  String get tenantPilotCardDesc =>
      '将本租户订阅置为试用(TRIAL,全功能)。默认截止日为平台统一推广期;可按租户指定截止日。';

  @override
  String get tenantPilotGrantButton => '授予试点授权';

  @override
  String get tenantPilotDialogTitle => '授予云端试点授权';

  @override
  String get tenantPilotDialogDesc =>
      '截止日留空则使用平台默认(当前推广期统一截止 2027-10-01 肯尼亚时间);填写则本租户按指定日期到期。';

  @override
  String get tenantPilotDeadlineLabel => '截止时刻(可选,UTC)';

  @override
  String get tenantPilotDeadlineHint => '如 2027-09-30T21:00:00Z';

  @override
  String get tenantPilotDeadlineHelper =>
      '肯尼亚 2027-10-01 00:00 = 2027-09-30T21:00:00Z(UTC+3)';

  @override
  String get tenantPilotDeadlineInvalid => '格式无效,请输入 ISO-8601 UTC 时刻';

  @override
  String get tenantPilotGrantSuccessPrefix => '试点授权成功,到期:';

  @override
  String get tenantPilotGrantFailedPrefix => '授权失败:';

  @override
  String get tenantTimezoneLabel => '所在时区';

  @override
  String get tenantTimezoneHelper => '该租户所有时间显示与按日统计的基准；留空跟随平台默认';

  @override
  String get tenantPilotDeadlineNone => '试点截止日：平台统一推广期(点击选择)';

  @override
  String tenantPilotDeadlineChosen(String date, String tz) {
    return '试点截止日：$date（$tz 当地 00:00）';
  }

  @override
  String get authEmailInvalid => '\"邮箱格式不正确\"';

  @override
  String get deviceTransferCardTitle => '设备移交';

  @override
  String get deviceTransferCardHint => '将其他租户名下的设备 EUI 移交到本租户（平台管理员操作，写入审计）';

  @override
  String get deviceTransferAction => '移交设备';

  @override
  String get deviceTransferTitle => '移交设备到本租户';

  @override
  String get deviceTransferEuiLabel => 'LoRa EUI';

  @override
  String get deviceTransferLookup => '查询设备';

  @override
  String get deviceTransferCurrentOwner => '当前租户';

  @override
  String get deviceTransferActiveInstallationWarn => '该设备仍有未拆除的安装绑定，请先解绑再移交';

  @override
  String get deviceTransferAlreadyHere => '该设备已归属本租户，无需移交';

  @override
  String get deviceTransferNotFound => '未找到该 EUI 的设备档案';

  @override
  String get deviceTransferConfirm => '确认移交';

  @override
  String deviceTransferSuccess(String eui) {
    return '设备 $eui 已移交到本租户';
  }

  @override
  String get userCreatePasswordPolicyHint => '≥8 位，须含大写/小写/数字/符号';

  @override
  String get userCreatePasswordInvalid => '密码至少 8 位，且须同时包含大写字母、小写字母、数字和特殊符号';

  @override
  String get userCreateConfirmLabel => '确认密码';

  @override
  String get userCreateConfirmMismatch => '两次输入的密码不一致';

  @override
  String get superPickerTitle => '选择进入身份';

  @override
  String get superPickerSubtitle => '登录成功，请选择本次会话的进入身份';

  @override
  String get superPickerAuditNote => '进入后的页面与数据范围，与所选角色的真实用户完全一致；全程记录审计日志。';

  @override
  String get superPickerRolePlatformAdmin => '平台管理员';

  @override
  String get superPickerRoleB2bAdmin => '租户管理员';

  @override
  String get superPickerRoleOwner => '牧场主';

  @override
  String get superPickerRoleWorker => '牧工';

  @override
  String get superPickerDescPlatformAdmin => '平台运维 · 租户与用户管理 · 审计查询';

  @override
  String get superPickerDescB2bAdmin => 'B2B 控制台 · 设备 · 成员 · 订阅';

  @override
  String get superPickerDescOwner => '牧场完整功能 · 畜群 · 围栏 · 告警';

  @override
  String get superPickerDescWorker => '日常作业视角 · 以查看为主';

  @override
  String get superPickerScopePlatform => '平台级 · 免选租户';

  @override
  String get superPickerScopeTenant => '需选租户';

  @override
  String get superPickerLogout => '退出登录';

  @override
  String get superPickerBadge => '超级管理员';

  @override
  String get superTenantTitle => '选择租户';

  @override
  String get superTenantSearchHint => '搜索租户名称';

  @override
  String superTenantCount(int count) {
    return '共 $count 个租户（已删除的不显示）';
  }

  @override
  String get superTenantDisabledHint => '排障可进入';

  @override
  String get superTenantTrialExpired => '试点已到期';

  @override
  String get superTenantNotEnterable => '不可进入';

  @override
  String get superTenantPhaseTrial => '试点';

  @override
  String get superTenantPhaseBatch => '批量';

  @override
  String superTenantFarms(int count) {
    return '$count 个牧场';
  }

  @override
  String get superConfirmTitle => '确认进入身份';

  @override
  String superConfirmBody(String tenant, String role) {
    return '将以「$tenant · $role」身份进入系统，进入后可随时在顶部横幅切换或退出该身份。';
  }

  @override
  String get superConfirmAuditNote => '本次会话内的操作将以该身份记录审计日志（含超管代登标记）。';

  @override
  String get superConfirmDisabledWarning => '该租户已停用：数据可能不是最新状态，仅建议用于售后排障查看。';

  @override
  String get superConfirmEnter => '进入';

  @override
  String get superConfirmEnterAnyway => '仍要进入';

  @override
  String get superActionCancel => '取消';

  @override
  String get superTenantStatusActive => '正常';

  @override
  String get superTenantStatusDisabled => '已停用';

  @override
  String get superBannerTag => '超管代登';

  @override
  String superBannerActingAs(String tenant, String role) {
    return '以【$tenant · $role】身份操作';
  }

  @override
  String superBannerActingAsPlatform(String role) {
    return '以【$role】身份操作';
  }

  @override
  String get superBannerAuditSubtext => '本次会话操作将记录审计日志';

  @override
  String get superBannerSwitch => '切换';

  @override
  String get superBannerExit => '退出';

  @override
  String get superBannerSwitchExpired => '免密切换已过期，请退出后重新登录';

  @override
  String get superSwitchTitle => '切换身份';

  @override
  String superSwitchCurrent(String value) {
    return '当前：$value';
  }

  @override
  String get superSwitchRecent => '最近使用';

  @override
  String get superSwitchMore => '选择其他身份…';

  @override
  String get superSwitchMoreSub => '返回完整选择器';

  @override
  String get superSwitchLogoutAll => '退出全部身份并登出';

  @override
  String get superSwitchExpiryHint => '免密切换在登录后 60 分钟内可用，超时需重新登录';

  @override
  String get superMineSwitchIdentity => '切换身份';

  @override
  String get subscriptionHealthTrialTitle => '云端试点授权生效中';

  @override
  String subscriptionHealthTrialBody(num days) {
    String _temp0 = intl.Intl.pluralLogic(
      days,
      locale: localeName,
      other: '试点将于 $days 天后到期',
      one: '试点将于 1 天后到期',
    );
    return '$_temp0，到期后自动切换基础档，不会停止数据访问。';
  }

  @override
  String get subscriptionHealthRenewalFailedTitle => '续费扣款失败 · 请补缴恢复';

  @override
  String get subscriptionHealthRenewalFailedBody =>
      '上次自动扣款未成功。完成补缴后立即恢复全部权益，无需等待。';

  @override
  String get subscriptionHealthSuspendedTitle => '订阅已暂停';

  @override
  String get subscriptionHealthSuspendedBody => '订阅被平台暂停，请联系支持团队恢复。';

  @override
  String get subscriptionHealthCancelledTitle => '订阅已取消';

  @override
  String get subscriptionHealthCancelledBody =>
      '订阅已取消。可随时重新订阅恢复服务；到期后 30 天内仍可导出全部数据。';

  @override
  String get subscriptionHealthExpiredTitle => '订阅已到期 · 已切换基础档';

  @override
  String get subscriptionHealthExpiredBody =>
      '平台不会停止您的数据访问：数据窗口已回落为 7 天，遥测导出预算降为 1000 次/天。续费后立即恢复。';

  @override
  String subscriptionHealthExpiringTitle(num days) {
    String _temp0 = intl.Intl.pluralLogic(
      days,
      locale: localeName,
      other: '订阅将于 $days 天后到期',
      one: '订阅将于 1 天后到期',
    );
    return '$_temp0';
  }

  @override
  String get subscriptionHealthExpiringBody => '到期后数据窗口将回落，建议提前续费保留完整回溯能力。';

  @override
  String get subscriptionHealthCtaRenew => '立即续费';

  @override
  String get subscriptionHealthCtaRepay => '前往补缴';

  @override
  String get subscriptionHealthCtaConvert => '转正式订阅';

  @override
  String get subscriptionHealthCtaExport => '导出我的数据';

  @override
  String get subscriptionExportTitle => '到期数据导出权';

  @override
  String subscriptionExportBody(Object days) {
    return '您可以在到期后 30 天内一次性导出牧场全部历史数据（机器可读格式）。窗口剩余 $days 天。';
  }

  @override
  String get subscriptionExportRequest => '发起全量导出';

  @override
  String get subscriptionExportPending => '正在生成导出包…';

  @override
  String get subscriptionExportDownload => '下载导出包';

  @override
  String get subscriptionExportRetry => '重新生成';

  @override
  String get subscriptionHealthAdminTitle => '租户订阅健康度';

  @override
  String get subscriptionHealthFilterAll => '全部';

  @override
  String get subscriptionHealthFilterExpiring => '临期';

  @override
  String get subscriptionHealthFilterExpired => '已到期';

  @override
  String get subscriptionHealthFilterRepayment => '待补缴';

  @override
  String get subscriptionHealthFilterCancelled => '已取消';

  @override
  String get subscriptionHealthFilterTrial => '试点中';

  @override
  String get subscriptionHealthFilterSuspended => '已暂停';

  @override
  String get subscriptionHealthFilterHealthy => '健康';

  @override
  String get subscriptionHealthSearchHint => '搜索租户名';

  @override
  String get subscriptionHealthLegendHealthy => '健康（>14 天）';

  @override
  String get subscriptionHealthLegendExpiring => '临期（14/7/3 分级）';

  @override
  String get subscriptionHealthLegendExpired => '已到期降档';

  @override
  String get subscriptionHealthLegendRevivable => '待补缴可复活 / 试点';

  @override
  String subscriptionHealthSortNote(int total) {
    return '共 $total 个租户 · 按紧迫度排序（临期天数升序 → 到期 → 待补缴）';
  }

  @override
  String get subscriptionHealthSnooze => '稍后提醒';

  @override
  String get subscriptionHealthActionsHeader => '运营动作';

  @override
  String get subscriptionHealthActionConvertGuide => '转正式引导';

  @override
  String get subscriptionHealthActionSendReminder => '发送续费提醒';

  @override
  String get subscriptionHealthActionReminderDisabled => '外呼渠道未接入';

  @override
  String get subscriptionHealthActionFollowRenewal => '跟进续费';

  @override
  String get subscriptionHealthActionAssistRepay => '协助补缴';

  @override
  String get subscriptionHealthActionRestore => '恢复服务';

  @override
  String get subscriptionHealthConfirmRepayTitle => '确认协助补缴？';

  @override
  String get subscriptionHealthConfirmRepayBody =>
      '标记已收到补缴：订阅恢复生效，到期日从当前/原到期起顺延一个计费周期。';

  @override
  String get subscriptionHealthConfirmRestoreTitle => '确认恢复服务？';

  @override
  String get subscriptionHealthConfirmRestoreBody => '该租户订阅将恢复为生效状态。';

  @override
  String get subscriptionHealthActionDone => '操作成功';

  @override
  String get subscriptionHealthActionFailed => '操作失败';

  @override
  String get subscriptionHealthSettingsTitle => '临期阈值设置';

  @override
  String get subscriptionHealthSettingsWarnLabel => '临期预警档（天）';

  @override
  String get subscriptionHealthSettingsCautionLabel => '中档（天）';

  @override
  String get subscriptionHealthSettingsDangerLabel => '最后档（天）';

  @override
  String get subscriptionHealthSettingsSave => '保存';

  @override
  String get subscriptionHealthSettingsSaved => '阈值已更新，判定即时生效';

  @override
  String get subscriptionHealthSettingsSaveFailed => '保存失败';

  @override
  String get subscriptionHealthSettingsInvalidOrder =>
      '三档必须为正数且依次递减（预警 > 中档 > 最后档）';

  @override
  String get subscriptionHealthSettingsLoadFailed => '阈值加载失败';

  @override
  String get ranchSceneCalvingMgmt => '分娩预警';

  @override
  String pillCalvingHigh(int n) {
    return '$n 只临产';
  }

  @override
  String get sceneCalvingCalm => '暂无临产风险个体';

  @override
  String sceneCalvingFoot(int n) {
    return '$n 只临产风险，留意助产准备';
  }

  @override
  String get sceneTileLocked => '锁定';

  @override
  String get sceneTileLockedFoot => '升级订阅后解锁';

  @override
  String get sceneLockedTitle => '功能解锁';

  @override
  String get calvingPredictionTitle => '分娩预测';

  @override
  String get calvingNoData => '暂无临产预测数据';

  @override
  String get calvingRiskScore => '风险分';

  @override
  String get calvingWindow => '预计分娩窗口';

  @override
  String get calvingPredictedAt => '评估时间';

  @override
  String get estrusExplanationSectionTitle => '评分构成';

  @override
  String get estrusExplanationScaleTitle => '评分分档';

  @override
  String get estrusExplanationChannelActivity => '活动';

  @override
  String get estrusExplanationChannelTemperature => '体温';

  @override
  String get estrusExplanationChannelDistance => '距离';

  @override
  String get estrusExplanationNotParticipated => '未参与';

  @override
  String estrusExplanationActivityRatioSentence(String ratio) {
    return '过去 6 小时活动约为自身平常水平的 $ratio 倍';
  }

  @override
  String estrusExplanationBaselineLearned(String value, String date) {
    return '个体学习基线 $value℃（$date 计算）';
  }

  @override
  String estrusExplanationBaselineLearnedNoDate(String value) {
    return '个体学习基线 $value℃';
  }

  @override
  String estrusExplanationBaselineDefault(String value) {
    return '默认基线 $value℃';
  }

  @override
  String get estrusExplanationBandNone => '无发情迹象';

  @override
  String get estrusExplanationBandWatch => '继续观察';

  @override
  String get estrusExplanationBandAct => '建议 12 小时内配种';

  @override
  String estrusExplanationLastAssessed(String time) {
    return '最后评估：$time';
  }

  @override
  String get estrusExplanationHelpTitle => '如何解读';

  @override
  String get estrusExplanationHelpFactors =>
      '总分由三个因子加权合成：活动看运动量相对平常的增幅，体温看相对基线的升温幅度，距离看游走距离的变化。';

  @override
  String get estrusExplanationHelpBaseline => '对比基准是这头牛自身前 3 天同时段的水平，不是牛群平均。';

  @override
  String get estrusExplanationHelpBands =>
      '0-50 无发情迹象，50-70 继续观察，70 以上建议 12 小时内配种。低分表示当前无发情迹象，属正常阴性判断；分数随每帧遥测滚动更新。';

  @override
  String get estrusExplanationCalibration => '评分参数：仿真默认';

  @override
  String get alertEstrusFeedbackConfirmAction => '确认发情';

  @override
  String get alertEstrusFeedbackRejectAction => '不是发情';

  @override
  String get alertEstrusFeedbackConfirmTitle => '确认发情？';

  @override
  String get alertEstrusFeedbackConfirmBody => '将记录这头牲畜本次发情，用于繁殖管理和发情识别校准。';

  @override
  String get alertEstrusFeedbackRejectTitle => '不是发情？';

  @override
  String get alertEstrusFeedbackRejectBody => '将把该告警标记为误报，帮助校准发情识别准确度。';

  @override
  String get alertEstrusFeedbackDoneConfirmed => '已确认发情';

  @override
  String get alertEstrusFeedbackDoneRejected => '已标记为不是发情';

  @override
  String get alertEstrusFeedbackDoneDuplicate => '已提交过相同结论';

  @override
  String get alertEstrusFeedbackFailed => '反馈提交失败，请稍后重试';

  @override
  String get fenceTrackDraftWizardTitle => '从设备轨迹生成';

  @override
  String get fenceTrackDraftStepDevice => '选设备';

  @override
  String get fenceTrackDraftStepRange => '选时间';

  @override
  String get fenceTrackDraftStepPreview => '预览';

  @override
  String get fenceTrackDraftNextRange => '下一步：选时间';

  @override
  String get fenceTrackDraftPrevStep => '上一步';

  @override
  String fenceTrackDraftSelectedSummary(int n, String m) {
    return '已选 $n 台 · 预估合并 $m 点';
  }

  @override
  String fenceTrackDraftStaleFix(int n) {
    return '⚠ $n 天前定位';
  }

  @override
  String fenceTrackDraftFixMinutesAgo(int n) {
    return '$n 分钟前定位';
  }

  @override
  String fenceTrackDraftFixHoursAgo(int n) {
    return '$n 小时前定位';
  }

  @override
  String fenceTrackDraftFixDaysAgo(int n) {
    return '$n 天前定位';
  }

  @override
  String get fenceTrackDraftNeverLocated => '暂无定位记录';

  @override
  String get fenceTrackDraftEarTag => '耳标';

  @override
  String get fenceTrackDraftPoints30d => '30 天点数';

  @override
  String get fenceTrackDraftNoDevices => '本牧场暂无在用的追踪器设备';

  @override
  String get fenceTrackDraftSameLotHint => '建议选同一放牧场次的设备；跨场次合并会把两个区域包进同一个围栏。';

  @override
  String get fenceTrackDraftQuotaExceeded => '围栏数量已达套餐上限，请升级套餐或删除闲置围栏';

  @override
  String fenceTrackDraftRangeChipDays(int n) {
    return '近 $n 天';
  }

  @override
  String get fenceTrackDraftRangeStart => '开始';

  @override
  String get fenceTrackDraftRangeEnd => '结束';

  @override
  String get fenceTrackDraftRangeHint =>
      '时间范围最长 30 天。时间越长活动范围越发散，建议用最近一次完整放牧周期。';

  @override
  String get fenceTrackDraftRangeTooLong => '范围超限，请缩短至 30 天内';

  @override
  String fenceTrackDraftSelectedDevicesTitle(int n) {
    return '已选设备（$n）';
  }

  @override
  String get fenceTrackDraftMetaDevices => '设备';

  @override
  String get fenceTrackDraftMetaEstimate => '预估';

  @override
  String get fenceTrackDraftMetaTimeRange => '时间段';

  @override
  String fenceTrackDraftEstimateDesc(int days, String points) {
    return '$days 天约 $points 点，服务端抽稀到 ≤5,000 点传输';
  }

  @override
  String get fenceTrackDraftGenerate => '生成预览';

  @override
  String get fenceTrackDraftGenerating => '正在生成预览…';

  @override
  String get fenceTrackDraftConfirm => '载入围栏表单';

  @override
  String get fenceTrackDraftAdjust => '调整条件';

  @override
  String get fenceTrackDraftBackToAdjust => '返回调整条件';

  @override
  String get fenceTrackDraftStaleNotice => '条件已变更，请重新生成';

  @override
  String get fenceTrackDraftStatValid => '有效点';

  @override
  String get fenceTrackDraftStatTrimmed => '剔除漫游';

  @override
  String get fenceTrackDraftStatVertices => '包络顶点';

  @override
  String get fenceTrackDraftStatArea => '面积(亩)';

  @override
  String get fenceTrackDraftStatHull => '生成方式';

  @override
  String get fenceTrackDraftStatRaw => '原始点';

  @override
  String get fenceTrackDraftStatAccuracyDropped => '精度超限剔除';

  @override
  String get fenceTrackDraftStatRoaming => '漫游剔除';

  @override
  String get fenceTrackDraftStatRemaining => '剩余有效';

  @override
  String get fenceTrackDraftHullConcave => '凹包';

  @override
  String get fenceTrackDraftHullConvex => '凸包';

  @override
  String get fenceTrackHullConcaveSimplified => '凹包·简化';

  @override
  String get fenceTrackHullConcave => '凹包·精细';

  @override
  String get fenceTrackHullConvex => '凸包';

  @override
  String fenceTrackDraftAreaSqmFallback(int n) {
    return '约 $n ㎡';
  }

  @override
  String get fenceTrackDraftLegendEnvelope => '包络草图（未确认）';

  @override
  String get fenceTrackDraftLegendTrackDots => '有效轨迹点';

  @override
  String fenceTrackDraftLegendTrimmed(int n) {
    return '已剔除漫游点 ×$n';
  }

  @override
  String get fenceTrackDraftPreviewSourceTitle => '生成来源（将随围栏保存）';

  @override
  String fenceTrackDraftSelectedOfTotal(int n, int total) {
    return '已选 $n/$total';
  }

  @override
  String get fenceTrackDraftFailNoData => '该时间段无轨迹数据';

  @override
  String get fenceTrackDraftFailNoDataDesc =>
      '已选设备在该时间段内未上报轨迹点，可延长时间范围或增选设备后重试。';

  @override
  String get fenceTrackDraftFailTooFew => '有效轨迹点不足（需 ≥3 个且面积 ≥25㎡）';

  @override
  String get fenceTrackDraftFailTooFewDesc => '清洗后剩余有效点不足以围合出有效区域，无法生成围栏草图。';

  @override
  String get fenceTrackDraftFailDegenerate => '活动范围近似一条线，无法围合成围栏';

  @override
  String get fenceTrackDraftFailDegenerateDesc => '轨迹近似一条直线，围合面积过小，无法生成围栏草图。';

  @override
  String get fenceTrackDraftFailSuggests =>
      '建议：① 延长时间范围 ② 增选同场次追踪器 ③ 检查设备是否长期离线';

  @override
  String get fenceTrackDraftEntryTitle => '从设备轨迹生成';

  @override
  String get fenceTrackDraftEntryDesc => '选追踪器 + 时间段，按动物实际活动范围自动画草图';

  @override
  String get fenceTrackDraftNewTag => 'NEW';

  @override
  String get fenceTrackDraftOffline => '当前离线，生成围栏草图需要网络连接';

  @override
  String fenceTrackDraftSuggestedName(String date) {
    return '轨迹围栏 $date';
  }

  @override
  String get fenceTrackDraftSourceCardTitle => '生成来源';

  @override
  String get fenceTrackDraftSourceMethod => '方式';

  @override
  String get fenceTrackDraftMethodDeviceTrack => '从设备轨迹生成';

  @override
  String fenceTrackDraftSourceDeviceCount(int n) {
    return '$n 台设备';
  }

  @override
  String get fenceTrackDraftSourceTimeRange => '时间范围';

  @override
  String get fenceTrackDraftSourceGeneratedAt => '生成时间';

  @override
  String get fenceTrackAdvancedTitle => '高级参数（一般无需调整）';

  @override
  String get fenceTrackAdvRoaming => '剔除最远点';

  @override
  String get fenceTrackAdvCluster => '点群合并';

  @override
  String get fenceTrackAdvArea => '轮廓简化';

  @override
  String get fenceTrackAdvRestore => '恢复默认';

  @override
  String get fenceTrackAdvNote => '以上参数作用于凹包类候选；凸包不受影响';

  @override
  String get mineFenceValidation => '围栏验证';

  @override
  String get mineFenceValidationDesc => '试商用场地指定、受控验证与验证报告';

  @override
  String get mineFenceValidationInProgress => '进行中';

  @override
  String get fenceValidationTitle => '围栏验证';

  @override
  String get fenceValidationNew => '新建验证';

  @override
  String get fenceValidationContinue => '继续验证';

  @override
  String get fenceValidationEmptyTitle => '还没有验证会话';

  @override
  String get fenceValidationEmptyDesc => '指定一块真实围栏，开始第一次试商用验证。';

  @override
  String get fenceValidationLoadFailed => '加载围栏验证失败';

  @override
  String get fenceValidationRetry => '重试';

  @override
  String get fenceValidationDetectRate => '检出率';

  @override
  String get fenceValidationP95Latency => 'P95 延迟';

  @override
  String get fenceValidationUnalerted => '未告警';

  @override
  String get fenceValidationTimes => '次';

  @override
  String get fenceValidationControlledRounds => '受控验证轮次';

  @override
  String get fenceValidationValidEvents => '有效事件';

  @override
  String get fenceValidationStageReady => '就绪';

  @override
  String get fenceValidationStageControlled => '受控';

  @override
  String get fenceValidationStageNatural => '自然';

  @override
  String get fenceValidationStageReport => '报告';

  @override
  String get fenceValidationHowTitle => '进行中会话 · 接下来';

  @override
  String get fenceValidationHow1Title => '完成受控验证';

  @override
  String fenceValidationHow1Desc(int remaining, int total) {
    return '在围栏内牵出 $remaining 次，凑满 $total 次有效事件。';
  }

  @override
  String get fenceValidationHow2Title => '进入自然观察';

  @override
  String get fenceValidationHow2Desc => '受控验证达标后，保持围栏与设备在线，进入 72 小时自然观察。';

  @override
  String get fenceValidationHow3Title => '生成验证报告';

  @override
  String get fenceValidationHow3Desc => '自然观察结束后即可查看 8 项指标与最终结论。';

  @override
  String fenceValidationHistoryEvents(int valid, int min) {
    return '有效事件 $valid/$min';
  }

  @override
  String get fenceValidationAborted => '已中止';

  @override
  String get fenceValidationInsufficient => '样本不足';

  @override
  String get fenceValidationPassed => '通过';

  @override
  String get fenceValidationFailed => '未通过';

  @override
  String get fenceValidationCompleted => '已完成';

  @override
  String get fenceValidationStarted => '验证已开始，可继续跟踪受控轮次';

  @override
  String fenceValidationStartSessionFailed(String error) {
    return '开始验证失败：$error';
  }

  @override
  String get fenceValidationNewTitle => '新建验证';

  @override
  String get fenceValidationStepSite => '选场地';

  @override
  String get fenceValidationStepParams => '参数';

  @override
  String get fenceValidationStepReadiness => '就绪';

  @override
  String get fenceValidationSelectSiteTitle => '选择验证场地';

  @override
  String get fenceValidationSelectSiteHint =>
      '验证场地必须是一块真实围栏，全牧场同时只能有 1 个进行中的验证会话。';

  @override
  String get fenceValidationExistingFence => '选择已有围栏';

  @override
  String get fenceValidationExistingFenceDesc => '从本牧场围栏中指定一个作为验证场地';

  @override
  String get fenceValidationNewFence => '新建围栏';

  @override
  String get fenceValidationNewFenceDesc => '先创建围栏，返回后在这里选择它';

  @override
  String get fenceValidationFenceListTitle => '本牧场围栏';

  @override
  String get fenceValidationNoFence => '本牧场暂无可用围栏，请先新建围栏';

  @override
  String get fenceValidationReloadFences => '刷新';

  @override
  String get fenceValidationFenceLabel => '围栏';

  @override
  String get fenceValidationAreaLabel => '面积';

  @override
  String get fenceValidationPerimeterLabel => '周长';

  @override
  String get fenceValidationBufferLabel => '缓冲区';

  @override
  String get fenceValidationModeLabel => '判定模式';

  @override
  String get fenceValidationModeStandard => '标准';

  @override
  String get fenceValidationSourceLabel => '场地来源';

  @override
  String get fenceValidationSourceExisting => '已有围栏';

  @override
  String get fenceValidationIndependenceTip =>
      '验证要求围栏与相邻围栏保持 ≥ 50 m 间距，避免结构性漏告警影响结论。';

  @override
  String get fenceValidationParamsTitle => '判定参数';

  @override
  String get fenceValidationParamsHint => '试商用默认值，可按场地调整；返回修改后会重新做就绪检查。';

  @override
  String get fenceValidationAlertTimeout => '告警超时';

  @override
  String get fenceValidationMinDetectRate => '检出率门槛';

  @override
  String get fenceValidationMaxFalseAlarmRate => '误报率门槛';

  @override
  String get fenceValidationMaxFalseAlarmsPerDay => '每日误报上限';

  @override
  String get fenceValidationMinControlledEvents => '最少有效轮次';

  @override
  String get fenceValidationObservationHours => '自然观察时长';

  @override
  String get fenceValidationMaxLatency => '延迟门槛';

  @override
  String get fenceValidationEventUnit => '次';

  @override
  String get fenceValidationParticipantsTitle => '参与牲畜';

  @override
  String get fenceValidationParticipantsHint => '手动选择参与本次验证的牲畜（可多选）';

  @override
  String get fenceValidationParticipantsEmpty => '本牧场还没有牲畜可参与验证';

  @override
  String get fenceValidationNext => '下一步';

  @override
  String get fenceValidationPrev => '上一步';

  @override
  String get fenceValidationReadinessTitle => '开验前检查';

  @override
  String get fenceValidationReadinessHint => '硬门禁 3 项必须通过；软门禁失败可强制开验，并在报告中标注。';

  @override
  String get fenceValidationRecheck => '重新检查';

  @override
  String get fenceValidationStart => '开始验证';

  @override
  String get fenceValidationForceStart => '强制开验';

  @override
  String get fenceValidationHardGate => '硬门禁';

  @override
  String get fenceValidationSoftGate => '软门禁';

  @override
  String get fenceValidationNotPassed => '未通过';

  @override
  String get fenceValidationGpsInsufficient => '样本不足';

  @override
  String get fenceValidationAllPassedBanner => '全部检查通过，可以开始验证';

  @override
  String fenceValidationHardBlockedBanner(int count) {
    return '$count 项硬门禁未通过，暂不能开始验证';
  }

  @override
  String fenceValidationSoftForcedBanner(int count) {
    return '$count 项软门禁未通过，可强制开验并在报告中标注';
  }

  @override
  String fenceValidationCheckFailed(String error) {
    return '检查失败：$error';
  }

  @override
  String get fenceValidationBackfillNotice => '围栏已创建？返回后请重新选择围栏';

  @override
  String fenceValidationHistoryCount(int count) {
    return '历史会话 ($count)';
  }

  @override
  String fenceValidationHistoryDetect(String value) {
    return '检出 $value%';
  }

  @override
  String fenceValidationHistoryP95(String value) {
    return 'P95 ${value}s';
  }

  @override
  String fenceValidationHistoryFalseAlarm(String value) {
    return '误报 $value%';
  }

  @override
  String get fenceValidationDetailTitle => '验证详情';

  @override
  String get fenceValidationProcessTab => '过程';

  @override
  String get fenceValidationReportTab => '报告';

  @override
  String fenceValidationRoundN(int round) {
    return '第 $round 轮';
  }

  @override
  String fenceValidationValidProgress(int valid, int min) {
    return '有效事件 $valid / $min';
  }

  @override
  String get fenceValidationEventStream => '事件流';

  @override
  String get fenceValidationToday => '今天';

  @override
  String get fenceValidationExitTruth => '已赶出';

  @override
  String get fenceValidationReturnTruth => '已带回';

  @override
  String get fenceValidationOutcomeHit => '检出';

  @override
  String get fenceValidationOutcomeMiss => '超时未告警';

  @override
  String get fenceValidationOutcomeRecovered => '已解除';

  @override
  String get fenceValidationOutcomePending => '待配对';

  @override
  String get fenceValidationOutcomeVoid => '已作废';

  @override
  String fenceValidationAlertTriggered(String time, String type) {
    return '$time 触发越栏告警 → $type';
  }

  @override
  String fenceValidationNoAlertInWindow(int timeout) {
    return '$timeout s 内未收到告警 → 已自动判漏报';
  }

  @override
  String fenceValidationRecoveredIn(int seconds) {
    return '告警自动解除 → 恢复用时 $seconds s';
  }

  @override
  String fenceValidationLatency(int seconds) {
    return '延迟 $seconds s';
  }

  @override
  String get fenceValidationReviewTrajectory => '查看轨迹复核 ›';

  @override
  String get fenceValidationL3Title => '轨迹复核';

  @override
  String get fenceValidationL3Desc => '选择这次漏报的原因，帮助区分数据缺失与算法问题。';

  @override
  String get fenceValidationL3DataGap => '数据缺失（DATA_GAP）';

  @override
  String get fenceValidationL3Algorithm => '算法漏报（ALGORITHM）';

  @override
  String fenceValidationL3Saved(String verdict) {
    return '已复核：$verdict';
  }

  @override
  String get fenceValidationCancel => '取消';

  @override
  String get fenceValidationConfirm => '确定';

  @override
  String get fenceValidationMapTitle => '轨迹回放';

  @override
  String get fenceValidationMapEmpty => '暂无本轮 GPS 轨迹';

  @override
  String get fenceValidationMapInside => '栏内';

  @override
  String get fenceValidationMapOutside => '越界中';

  @override
  String get fenceValidationMapBuffer => '50 m 缓冲';

  @override
  String get fenceValidationDockExit => '已赶出围栏';

  @override
  String get fenceValidationDockExitHint => '记录越栏真值';

  @override
  String get fenceValidationDockReturn => '已带回围栏';

  @override
  String get fenceValidationDockReturnHint => '记录归栏真值';

  @override
  String get fenceValidationPickLivestock => '选择牛只';

  @override
  String get fenceValidationPickLivestockHint => '本次事件对应哪一头牛？';

  @override
  String get fenceValidationEventRegistered => '事件已记录';

  @override
  String fenceValidationEventFailed(String error) {
    return '记录失败：$error';
  }

  @override
  String get fenceValidationNoEvents => '还没有事件记录';

  @override
  String get fenceValidationNoEventsHint => '用底部按钮记录第一次越栏/归栏真值。';

  @override
  String get fenceValidationEnterNatural => '进入自然观察';

  @override
  String get fenceValidationEnterNaturalConfirm => '确认结束受控验证并进入 72 小时自然观察？';

  @override
  String fenceValidationNaturalRoundHint(int valid, int min) {
    return '当前有效赶出 $valid 轮，最低要求 $min 轮。';
  }

  @override
  String get fenceValidationComplete => '完成验证';

  @override
  String get fenceValidationCompleteConfirm => '确认结束自然观察并生成最终报告？';

  @override
  String get fenceValidationAbort => '中止会话';

  @override
  String get fenceValidationAbortConfirm => '中止后该会话不再计入报告，确定中止？';

  @override
  String fenceValidationActionFailed(String error) {
    return '操作失败：$error';
  }

  @override
  String get fenceValidationConclusionTitle => '验证结论';

  @override
  String fenceValidationFailedCount(int count) {
    return '$count 项未达标';
  }

  @override
  String get fenceValidationForcedBadge => '强制开验';

  @override
  String fenceValidationControlledRoundsCount(int rounds) {
    return '受控 $rounds 轮';
  }

  @override
  String fenceValidationNaturalObserved(String hours) {
    return '自然观察 $hours h';
  }

  @override
  String get fenceValidationInsufficientReasons => '样本不足原因';

  @override
  String fenceValidationGapBelow(
    String label,
    String actual,
    String threshold,
    String diff,
  ) {
    return '$label $actual < $threshold（差 $diff）';
  }

  @override
  String fenceValidationGapAbove(
    String label,
    String actual,
    String threshold,
    String diff,
  ) {
    return '$label $actual > $threshold（超 $diff）';
  }

  @override
  String fenceValidationDeltaPoints(String value) {
    return '$value 个百分点';
  }

  @override
  String get fenceValidationMetricMissRate => '漏报率';

  @override
  String get fenceValidationMetricFalseAlarmRate => '受控误报率';

  @override
  String get fenceValidationMetricFalseAlarmsPerDay => '自然日均误报';

  @override
  String get fenceValidationMetricRecoveryRate => '恢复确认率';

  @override
  String get fenceValidationMetricTypeAccuracy => '类型正确率';

  @override
  String get fenceValidationMetricDuplicateRate => '重复告警率';

  @override
  String get fenceValidationUnitSeconds => 's';

  @override
  String get fenceValidationUnitPerDay => '次/天';

  @override
  String fenceValidationThresholdGte(String value) {
    return '门槛 ≥ $value';
  }

  @override
  String fenceValidationThresholdLte(String value) {
    return '门槛 ≤ $value';
  }

  @override
  String get fenceValidationPairingTitle => '事件配对明细';

  @override
  String fenceValidationPairingRounds(int count) {
    return '共 $count 轮';
  }

  @override
  String get fenceValidationColTime => '时间';

  @override
  String get fenceValidationColTruth => '真值';

  @override
  String get fenceValidationColResult => '结果';

  @override
  String get fenceValidationColLatency => '延迟';

  @override
  String get fenceValidationViewAll => '查看全部';

  @override
  String get fenceValidationPairingEmpty => '还没有可配对的事件';

  @override
  String get fenceValidationL2Title => 'L2 复核 · 自然期告警';

  @override
  String get fenceValidationL2Hint => '人工判断自然期告警是否真实，帮助校准误报指标。';

  @override
  String get fenceValidationL2Empty => '自然期暂无可复核告警';

  @override
  String get fenceValidationVerdictTrue => '真实';

  @override
  String get fenceValidationVerdictFalse => '误报';

  @override
  String get fenceValidationVerdictUnsure => '不确定';

  @override
  String get fenceValidationReviewSaved => '复核已保存';

  @override
  String get fenceValidationExportCsv => '导出 CSV';

  @override
  String fenceValidationExportDone(String path) {
    return '已导出到 $path';
  }

  @override
  String fenceValidationExportFailed(String error) {
    return '导出失败：$error';
  }

  @override
  String get fenceValidationCopySummary => '复制结论摘要';

  @override
  String get fenceValidationCopied => '结论摘要已复制到剪贴板';

  @override
  String get fenceValidationNoPrintHint => '当前版本未集成打印能力，已改为复制结论文本';

  @override
  String get fenceValidationReportEmpty => '报告尚未生成';

  @override
  String get fenceValidationReportEmptyHint =>
      '完成受控验证并进入自然观察后，这里会显示 8 项指标与最终结论。';

  @override
  String fenceValidationDatagenExcluded(int count) {
    return '已排除 $count 条仿真数据';
  }

  @override
  String get fenceValidationFromSnapshot => '来自结论快照';

  @override
  String get fenceValidationNoReportFallback => '报告加载失败，仍可继续记录事件';

  @override
  String get fenceValidationDetailLoadFailed => '加载验证详情失败';

  @override
  String get fenceValidationCompareTitle => '报告对比';

  @override
  String get fenceValidationCompareA => '上一次 · A';

  @override
  String get fenceValidationCompareB => '本次 · B';

  @override
  String get fenceValidationCompareEmpty => '至少需要两次会话才能对比';

  @override
  String get fenceValidationCompareEmptyHint => '完成第二次验证后，可在这里对比两次结论与 8 项指标变化。';

  @override
  String get fenceValidationCompareTableTitle => '指标变化';

  @override
  String get fenceValidationColMetric => '指标';

  @override
  String get fenceValidationColA => 'A 上次';

  @override
  String get fenceValidationColB => 'B 本次';

  @override
  String get fenceValidationColDelta => '变化';

  @override
  String fenceValidationCompareImproved(String delta, String gap) {
    return '检出率 $delta，$gap';
  }

  @override
  String fenceValidationCompareStillShort(String value) {
    return '仍差 ${value}pt';
  }

  @override
  String get fenceValidationCompareReached => '已达标';

  @override
  String fenceValidationCompareChanged(String from, String to) {
    return '结论由 $from 变为 $to';
  }

  @override
  String get fenceValidationCompareCrossSite => '两次会话不在同一场地，对比仅供参考';

  @override
  String get fenceValidationCompareContainsForced => '其中包含强制开验会话';

  @override
  String get fenceValidationPickSession => '选择对比会话';

  @override
  String get fenceValidationCompareExportDone => '对比结果已复制到剪贴板';

  @override
  String get fenceValidationCompareCurrent => '仅看本次';

  @override
  String fenceValidationBadge(int round, int min) {
    return '验证中 · $round/$min';
  }

  @override
  String get fenceValidationGpsGood => '定位精度 良好';

  @override
  String get fenceValidationGpsFair => '定位精度 一般';

  @override
  String get fenceValidationGpsUnknown => '定位精度 待确认';

  @override
  String get fenceValidationFenceHint => '受控验证进行中 · 见「我的 › 围栏验证」';

  @override
  String get fenceValidationInsufficientExits => '有效受控越栏样本不足';

  @override
  String get fenceValidationInsufficientReturns => '归栏事件不足';

  @override
  String get fenceValidationInsufficientReview => '自然期告警复核覆盖不足';

  @override
  String get fenceValidationInsufficientHits => '检出样本不足';

  @override
  String get fenceValidationCompareExport => '导出对比';

  @override
  String get fenceValidationSiteRequired => '请选择验证场地';

  @override
  String get fenceValidationParticipantsRequired => '请至少选择 1 头牲畜';

  @override
  String get fenceValidationReadinessRequired => '请先完成就绪检查';

  @override
  String get fenceValidationReadinessBlocked => '硬门禁未通过，不能开始验证';

  @override
  String get fenceValidationParamInvalid => '参数超出允许范围';

  @override
  String fenceValidationPendingSection(Object count) {
    return '$count 项待开始';
  }

  @override
  String get fenceValidationPendingSubtitle => '就绪检查已通过，尚未开始受控验证';

  @override
  String get fenceValidationGuideTitle => '围栏验证 · 使用指南';

  @override
  String get fenceValidationGuideHeroQuestion => '这个功能帮你回答一个问题';

  @override
  String get fenceValidationGuideHeroIntro =>
      '「这块围栏的告警，到底准不准、快不快？」你带着牛真实地进出围栏几次，系统自动比对每一次「你做了什么」和「它报了什么」，最后给一份可签字的验证报告。';

  @override
  String get fenceValidationGuideFlowSection => '四阶段流程';

  @override
  String get fenceValidationGuideFlowCaption => '全程约 3～5 天';

  @override
  String get fenceValidationGuideStage1Name => '就绪检查';

  @override
  String get fenceValidationGuideStage2Name => '受控验证';

  @override
  String get fenceValidationGuideStage3Name => '自然观察';

  @override
  String get fenceValidationGuideStage4Name => '验证报告';

  @override
  String get fenceValidationGuideStageSection => '每个阶段做什么';

  @override
  String get fenceValidationGuideStage1Badge => '阶段 1 · 准备';

  @override
  String get fenceValidationGuideStage1Title => '选场地 + 就绪检查';

  @override
  String get fenceValidationGuideStage1You =>
      '从牧场围栏里选一块真实围栏作为验证场地（离其它围栏 ≥ 50 m），勾选参与验证的牛，点「开始检查」。';

  @override
  String get fenceValidationGuideStage1Sys =>
      '围栏形状/面积/独立性（硬门禁，不过不能开始）；设备在线、GPS 精度（软提示，可强制开始但报告会标注）。';

  @override
  String get fenceValidationGuideStage2Badge => '阶段 2 · 受控验证';

  @override
  String get fenceValidationGuideStage2Title => '带牛进出，登记真值（核心）';

  @override
  String get fenceValidationGuideStage2You =>
      '每轮三步：① 把牛赶出围栏 → 在 App 点「赶出」→ ② 在栏外观察 ≥ 2 分钟（等告警）→ ③ 把牛赶回，点「赶回」。系统要求至少 10 个有效轮次。';

  @override
  String get fenceValidationGuideStage2Sys =>
      '每次「赶出」后开一个 90 秒告警窗口：窗口内收到越界告警 = 检出（绿色）；没收到 = 自动判漏报（红色，可点「查看轨迹」复核）；登记错了可长按作废。';

  @override
  String get fenceValidationGuideStage2Notice => '上一条告警还没消失时不要开始下一轮，否则会误判漏报。';

  @override
  String get fenceValidationGuideStage3Badge => '阶段 3 · 自然观察';

  @override
  String get fenceValidationGuideStage3Title => '无人为干预跑 72 小时';

  @override
  String get fenceValidationGuideStage3You =>
      '受控轮次够 10 个后，点 ⋯ 菜单「进入自然观察」→ 之后正常放牧，什么都不用做，期间手机偶尔打开 App 标一下自然告警是真是假（复核）。';

  @override
  String get fenceValidationGuideStage3Sys =>
      '自动记录 72 小时内的自然告警，计算每天误报次数。到时间后点「完成验证」出报告。';

  @override
  String get fenceValidationGuideStage4Badge => '阶段 4 · 结论';

  @override
  String get fenceValidationGuideStage4Title => '看报告，签字归档';

  @override
  String get fenceValidationGuideStage4Sys =>
      '通过 / 未通过 / 样本不足 三种结论 + 8 项指标，可导出 CSV 或对比上次验证。';

  @override
  String get fenceValidationGuideLabelYou => '你做';

  @override
  String get fenceValidationGuideLabelSysCheck => '系统查';

  @override
  String get fenceValidationGuideLabelSysDo => '系统做';

  @override
  String get fenceValidationGuideLabelSysGive => '系统给';

  @override
  String get fenceValidationGuideLabelNotice => '注意';

  @override
  String get fenceValidationGuideMetricSection => '8 项指标怎么看';

  @override
  String get fenceValidationGuideMetricCaption => '达标 = 绿色';

  @override
  String get fenceValidationGuideMetricDetectRateTh => '≥ 95%';

  @override
  String get fenceValidationGuideMetricDetectRateEx =>
      '我们登记的每次赶牛，系统告警了多少次。最重要的指标。';

  @override
  String get fenceValidationGuideMetricMissRateTh => '—';

  @override
  String get fenceValidationGuideMetricMissRateEx =>
      '100% − 检出率。漏报可在事件上复核原因（没信号 or 算法问题）。';

  @override
  String get fenceValidationGuideMetricFalseAlarmRateTh => '≤ 5%';

  @override
  String get fenceValidationGuideMetricFalseAlarmRateEx =>
      '受控期间牛明明在栏外却没登记就报警的比例。';

  @override
  String get fenceValidationGuideMetricFalseAlarmsPerDayTh => '≤ 2 次/天';

  @override
  String get fenceValidationGuideMetricFalseAlarmsPerDayEx =>
      '自然观察期每天平均多少条假告警。';

  @override
  String get fenceValidationGuideMetricP95Th => '≤ 90s';

  @override
  String get fenceValidationGuideMetricP95Ex => '从牛出栏到收到告警，95% 的次数不超过这个时间。';

  @override
  String get fenceValidationGuideMetricRecoveryRateTh => '≥ 90%';

  @override
  String get fenceValidationGuideMetricRecoveryRateEx => '牛回栏后，告警是否自动解除。';

  @override
  String get fenceValidationGuideMetricTypeAccuracyTh => '100%';

  @override
  String get fenceValidationGuideMetricTypeAccuracyEx =>
      '告警类型对不对（越界报越界、接近报接近）。';

  @override
  String get fenceValidationGuideMetricDuplicateRateTh => '≤ 10%';

  @override
  String get fenceValidationGuideMetricDuplicateRateEx => '同一件事有没有反复轰炸告警。';

  @override
  String get fenceValidationGuideFaqSection => '常见问题';

  @override
  String get fenceValidationGuideFaq1Q => '为什么我的轮次被判成「漏报」？';

  @override
  String get fenceValidationGuideFaq1A =>
      '最常见原因：上一轮告警还是进行中就开始了下一轮，或栏外观察时间太短（<2 分钟）。点事件上的「查看轨迹」可确认牛当时的位置。';

  @override
  String get fenceValidationGuideFaq2Q => '点错了「赶出」怎么办？';

  @override
  String get fenceValidationGuideFaq2A => '在事件流里长按该事件 → 作废。作废的事件不进任何指标，重新登记即可。';

  @override
  String get fenceValidationGuideFaq3Q => '「进入自然观察」是灰的？';

  @override
  String get fenceValidationGuideFaq3A => '有效轮次还不够 10 个。继续做受控验证，够数后自动变绿。';

  @override
  String get fenceValidationGuideFaq4Q => '中途想放弃怎么办？';

  @override
  String get fenceValidationGuideFaq4A => '⋯ 菜单 →「中止验证」。中止的会话进历史列表，不影响以后重新发起。';

  @override
  String get fenceValidationGuideDockButton => '返回列表，开始验证';

  @override
  String get fenceValidationGuideEmptyEntry => '查看指南';

  @override
  String get fenceValidationDockExitTip => '确认牛已离开场地，开始 90 秒告警窗口';

  @override
  String get fenceValidationDockReturnTip => '确认牛已回到场地，用于核对告警解除';

  @override
  String get livestockMovementTitle => '运动信息';

  @override
  String get livestockMovementSpeed => '当前速度';

  @override
  String get livestockMovementTodayDistance => '今日行程';

  @override
  String get livestockMovementTodaySteps => '今日活动量（步）';

  @override
  String get livestockMovementStepsNote => '设备加速度计估算，仅供趋势参考';

  @override
  String livestockMovementAboveBaseline(int percent) {
    return '高于自身近 7 日均值 $percent%';
  }

  @override
  String livestockMovementBelowBaseline(int percent) {
    return '低于自身近 7 日均值 $percent%';
  }

  @override
  String get livestockMovementOnBaseline => '与自身近 7 日均值持平';

  @override
  String get livestockMovementNoBaseline => '暂无自身基线';

  @override
  String get livestockMovementStateSuspended => '定位核实中，围栏预警暂缓';

  @override
  String livestockMovementSpeedValue(String value) {
    return '$value 公里/小时';
  }

  @override
  String livestockMovementKm(String value) {
    return '$value 公里';
  }

  @override
  String livestockMovementMeters(String value) {
    return '$value 米';
  }

  @override
  String get livestockMovementNoData => '暂无定位记录';

  @override
  String livestockMovementProfileLearned(int days) {
    return '按自身轨迹判定（已学习 $days 天）';
  }

  @override
  String livestockMovementProfileDefault(int days, int required) {
    return '按物种默认阈值（合格日 $days/$required，满 $required 天转个人画像）';
  }

  @override
  String livestockMovementThreshold(String value) {
    return '判定阈值 $value 米/秒';
  }

  @override
  String get fencePhaseApproaching => '接近围栏';

  @override
  String get fencePhaseJustLeft => '刚离开围栏';

  @override
  String get fencePhaseFar => '已经远离围栏';

  @override
  String get fenceConfidenceOk => '置信正常';

  @override
  String get fenceConfidenceMarginal => '置信边缘';

  @override
  String get fenceConfidenceLow => '低置信';

  @override
  String get fenceQualityReported => '设备上报';

  @override
  String get fenceQualityHistorical => '历史估计';

  @override
  String get fenceQualityDefault => '未标定默认';

  @override
  String alertFenceDistanceInside(String meters) {
    return '距边界 $meters 米';
  }

  @override
  String alertFenceDistanceOutside(String meters) {
    return '已出界 $meters 米';
  }

  @override
  String get alertFenceRebasedTag => '重基线';

  @override
  String get fenceSmallFenceApproachUnavailable =>
      '该围栏较小（缓冲区 D ≥ 等效半径 R），无法计算「接近围栏」预警，仅保留「刚离开围栏」与「已经远离围栏」。';

  @override
  String get alertDetailConfidenceBasis => '置信依据';

  @override
  String alertFencePhaseTitle(String phase, String fence) {
    return '$phase · $fence';
  }

  @override
  String get deviceQualityTitle => '定位质量';

  @override
  String get deviceQualityE => '定位误差 E（p95）';

  @override
  String get deviceQualityEP50 => '定位误差 E（p50）';

  @override
  String get deviceQualityEStatic => '静态误差';

  @override
  String get deviceQualityConfidence => '设备置信';

  @override
  String get deviceQualitySource => '数据来源';

  @override
  String get deviceQualitySamples => '静止样本';

  @override
  String get stationaryCandidatesTitle => '静止确认';

  @override
  String get stationaryCandidatesEmpty => '暂无静止候选窗口';

  @override
  String get stationaryFeedbackSubmit => '提交确认';

  @override
  String get stationaryFeedbackYes => '是';

  @override
  String get stationaryFeedbackNo => '否';

  @override
  String get stationaryFeedbackUnsure => '不确定';

  @override
  String get stationaryFeedbackSubmitted => '静止确认已提交';

  @override
  String stationaryCandidateWindow(
    String start,
    String end,
    String n,
    String spread,
  ) {
    return '窗口 $start – $end · $n 帧 · 散布 $spread 米';
  }

  @override
  String get deviceQualityUpdated => '最近重算';

  @override
  String get deviceQualityMissing => '暂无定位质量数据，将在每日重算后生成';

  @override
  String get deviceQualityHigh => '高';

  @override
  String get deviceQualityMedium => '中';

  @override
  String get deviceQualityLow => '低';

  @override
  String get deviceQualityUncalibrated => '未标定';

  @override
  String deviceQualityMeters(String value) {
    return '$value 米';
  }

  @override
  String get sites =>
      '`id, farm_id, name, status(ACTIVE/DISABLED), created_at, updated_at`';

  @override
  String get fences =>
      '`id, farm_id, site_id, name, vertices(jsonb), fence_type(sub/boundary), shape, status(ACTIVE/DISABLED), alert_on_exit, buffer_distance, version`';

  @override
  String get livestock => '`site_id` nullable';

  @override
  String get fenceSiteTitle => '围栏预警区域';

  @override
  String get fenceSiteManage => '管理 ›';

  @override
  String get fenceSiteAdd => '＋ 新建';

  @override
  String get fenceSiteIntro =>
      '每个预警区域 = 1 条安全边界（预警区域范围）+ 0..N 个区域。先建预警区域，再配置安全边界和区域。';

  @override
  String get fenceSiteReadOnly => '只读监控';

  @override
  String get fenceSiteEmptyTitle => '还没有围栏预警区域';

  @override
  String get fenceSiteEmptyBody => '点右上「＋ 新建」开始';

  @override
  String get fenceSiteEmptyForbidden => '还没有围栏预警区域，请联系牧场主配置';

  @override
  String get fenceSiteDeleteRule =>
      '删除约束：预警区域需无区域、无牲畜归属才可删除；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。';

  @override
  String get fenceSiteRename => '重命名';

  @override
  String get fenceSiteName => '名称';

  @override
  String get fenceSiteNameHint => '例如：主放牧区';

  @override
  String get fenceSiteNotes => '备注（可选）';

  @override
  String get fenceSiteNotesHint => '例如：北侧草场，含饮水区';

  @override
  String get fenceSiteActive => '启用';

  @override
  String get fenceSiteStatusDisabled => '停用';

  @override
  String get fenceSiteBoundary => '安全边界';

  @override
  String get fenceSiteBoundaryScope => '安全边界 · 预警区域范围';

  @override
  String get fenceSiteNoBoundary => '未配置安全边界';

  @override
  String fenceSiteZoneCount(String n) {
    return '区域（$n 个）';
  }

  @override
  String fenceSiteZoneSummary(String n, String m) {
    return '$n 个 · 参与 $m';
  }

  @override
  String fenceSiteUnassigned(String n, String m) {
    return '未归属围栏：$n 个 · 未分配预警区域牲畜：$m 头';
  }

  @override
  String get fenceSiteNoZones => '暂无区域';

  @override
  String get fenceSiteNoZonesSub => '仅安全边界聚合';

  @override
  String get fenceSiteBoundaryParticipation => '参与方式';

  @override
  String get fenceSiteBoundaryParticipationValue => '随预警区域启用';

  @override
  String get fenceSiteDisableSub => '停用后全部围栏退出评估，牲畜归属置空';

  @override
  String get fenceSiteEnableSub => '启用后恢复围栏评估';

  @override
  String get fenceSiteAdjacencySub => '已配置相邻关系，跨入按预警区域转移';

  @override
  String get fenceSiteAdjacencySubNone => '未配置相邻，跨入按异常';

  @override
  String get fenceSiteBoundaryOverlap => '边界重叠';

  @override
  String get fenceSiteBoundaryOverlapNone => '无';

  @override
  String fenceSiteDeleteBlocked(String zones, String livestock) {
    return '有 $zones 个区域、$livestock 头牲畜，需先迁移或删除';
  }

  @override
  String get fenceSiteDeleteAvailable => '无区域、无牲畜归属，可删除';

  @override
  String get fenceSiteZoneEmpty => '还没有区域。区域可选，先加安全边界也可以。';

  @override
  String get fenceSiteParticipationNote =>
      '区域参与方式：参与预警 = 状态 + 区域告警；仅状态 = 只推进状态；不参与 = 退出评估，几何保留。点区域右侧徽标可快速调整。';

  @override
  String get fenceSiteDeleteNote =>
      '严格删除：无区域、无牲畜归属才能删预警区域；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。';

  @override
  String get fenceSiteDeviceQuality => '设备定位质量';

  @override
  String fenceSiteDeviceQualitySummary(String n, String low) {
    return '设备质量：$n 台 · $low 台低置信';
  }

  @override
  String get fenceSiteDeviceQualityNone => '暂无设备质量数据';

  @override
  String get fenceWizardTitle => '新建预警区域';

  @override
  String get fenceWizardStepBasic => '基本信息';

  @override
  String get fenceWizardStepBoundary => '安全边界';

  @override
  String get fenceWizardStepZones => '区域';

  @override
  String get fenceWizardBasicNote => '一个预警区域只有一条安全边界。下一步可配置边界，也可以先跳过、稍后配置。';

  @override
  String get fenceWizardBoundaryNote => '边界预览（虚线 = 预警区域范围）';

  @override
  String fenceWizardBoundaryGenerated(String n) {
    return '已生成安全边界预览（多边形，$n 个顶点）。保存后仍可在管理详情里编辑。';
  }

  @override
  String get fenceWizardBoundaryMissing => '尚未配置安全边界：创建后只运行区域三级，可稍后补配。';

  @override
  String get fenceWizardGeometryInvalid => '几何自交：请删除或拖正造成交叉的顶点后再继续。';

  @override
  String fenceWizardOverlap(String site, String percent) {
    return '检测到与「$site」安全边界重叠约 $percent%。保存不阻断，但重叠区域归属可能产生歧义。';
  }

  @override
  String get fenceWizardSkip => '跳过';

  @override
  String get fenceWizardZonesNote => '区域可跳过，稍后在管理详情里新增。新增区域时必须完全位于安全边界内。';

  @override
  String get fenceWizardZoneEmpty => '还没有区域，可跳过，创建后在管理详情里添加';

  @override
  String get fenceWizardNoBoundaryWarning => '当前未配置安全边界，新增区域时不做包含校验，需要勾选确认。';

  @override
  String get fenceWizardAddZone => '＋ 添加区域';

  @override
  String get fenceWizardFinish => '完成创建';

  @override
  String fenceWizardCreated(String name) {
    return '已创建「$name」';
  }

  @override
  String get fenceWizardDiscardTitle => '放弃新建预警区域？';

  @override
  String get fenceWizardDiscardBody => '已填写的内容和已添加的区域将不会保存。';

  @override
  String get fenceWizardDiscardConfirm => '放弃';

  @override
  String get fenceWizardSourceNote => '几何来源';

  @override
  String get fenceZoneAddTitle => '新增区域';

  @override
  String get fenceZoneEditTitle => '编辑区域';

  @override
  String get fenceZoneStepBasic => '基本信息';

  @override
  String get fenceZoneStepGeometry => '几何与校验';

  @override
  String get fenceZoneSite => '所属预警区域';

  @override
  String get fenceZoneSiteFromEntry => '入口已确定';

  @override
  String get fenceZoneSiteNote => '从向导第 3 步进入时区域随预警区域一起提交；管理详情进入时直接归属当前预警区域。';

  @override
  String fenceZoneSiteCreating(String site) {
    return '$site（新建中）';
  }

  @override
  String get fenceZoneChangeSite => '更改 ›';

  @override
  String get fenceZoneName => '名称';

  @override
  String get fenceZoneNameHint => '例如：3号放牧区';

  @override
  String get fenceZoneParticipation => '预警参与方式';

  @override
  String get fenceZoneModeAlert => '参与预警';

  @override
  String get fenceZoneModeStatus => '仅状态（默认）';

  @override
  String get fenceZoneModeOff => '不参与';

  @override
  String get fenceZoneModeAlertDesc => '推进接近/离开状态，并生成区域告警';

  @override
  String get fenceZoneModeStatusDesc => '只推进状态，不生成区域告警';

  @override
  String get fenceZoneModeOffDesc => '退出告警评估，几何保留，可随时重新启用';

  @override
  String get fenceZoneModeNote =>
      '默认「仅状态」。要接收区域告警请选「参与预警」；安全边界随预警区域启用/停用，不单独设置参与方式。';

  @override
  String get fenceZoneGeometryNote =>
      '下一步选择几何来源并做包含校验：区域必须完全位于所属安全边界内，且不能与安全边界完全重合。';

  @override
  String get fenceZoneBoundaryPreview => '边界预览（虚线 = 所属安全边界，不可超出）';

  @override
  String get fenceZoneNeedVertices =>
      '至少需要 3 个顶点。选择轨迹来源后点「使用轨迹生成区域」，或用手动绘制点击地图。';

  @override
  String fenceZoneInside(String site, String area) {
    return '包含关系校验通过：区域完全位于「$site」安全边界内 · $area ha。';
  }

  @override
  String fenceZoneOutside(String n, String site) {
    return '包含关系校验：$n 个顶点超出「$site」安全边界，保存已禁用。';
  }

  @override
  String get fenceZoneEqual =>
      '区域与安全边界完全重合，保存已禁用：区域离开预警会与预警区域聚合告警重复。请调整顶点或缩小区域。';

  @override
  String get fenceZoneNoBoundary => '所属预警区域未配置安全边界，本次不做包含校验。';

  @override
  String get fenceZoneAckNoBoundary => '我已知晓并继续';

  @override
  String get fenceZoneClipPreview => '裁剪预览';

  @override
  String get fenceZoneApplyClip => '应用裁剪';

  @override
  String get fenceZoneCancelClip => '取消';

  @override
  String fenceZoneClipResult(String site, String area) {
    return '裁剪预览：裁剪后区域完全位于「$site」安全边界内 · $area ha。';
  }

  @override
  String get fenceZoneAdjustVertices => '调整顶点';

  @override
  String get fenceZoneChangeSiteButton => '更改区域';

  @override
  String get fenceZoneSave => '保存区域';

  @override
  String get fenceZoneSaved => '区域已保存';

  @override
  String get fenceZoneAdded => '区域已添加';

  @override
  String get fenceZoneStaged => '区域已添加（随预警区域提交）';

  @override
  String get fenceZoneDeleted => '区域已删除，相关告警已自动恢复';

  @override
  String get fenceZoneDeleteTitle => '删除区域';

  @override
  String fenceZoneDeleteBody(String name) {
    return '删除「$name」后，该区域未恢复的告警将自动恢复；此操作不可撤销。';
  }

  @override
  String get fenceZoneUseTrack => '使用轨迹生成区域';

  @override
  String get fenceZoneRegenerateTrack => '重新生成区域';

  @override
  String get fenceZoneDeviceTrack => '设备 154 · 近 24h';

  @override
  String get fenceZoneDeviceTrackSub => '128 个定位点 · 已抽稀';

  @override
  String get fenceZonePhoneTrack => '手机轨迹 · 近 7 天';

  @override
  String get fenceZonePhoneTrackSub => '86 个定位点 · 已抽稀';

  @override
  String get fenceZoneManualTrack => '手动绘制';

  @override
  String get fenceZoneManualSub => '点击地图加点，至少 3 个；可拖顶点微调';

  @override
  String get fenceZoneUndoPoint => '撤销上一个点';

  @override
  String get fenceZoneClearPoints => '清空';

  @override
  String get fenceZoneGpxTitle => '导入 GPX / XLSX';

  @override
  String get fenceZoneGpxSub => '支持 RTK 手簿 XLSX 与 GPX';

  @override
  String get fenceZoneGpxChoose => '选择轨迹文件';

  @override
  String get fenceZoneGpxImported => '已导入示例轨迹';

  @override
  String get fenceZoneGpxTitleDialog => '导入 GPX 轨迹';

  @override
  String get fenceZoneGpxNote =>
      '支持 RTK 手簿轨迹检验线路 XLSX（A 列名称、H 列坐标）与外部工具导出的 GPX 轨迹（trkpt/rtept），坐标为 WGS-84。';

  @override
  String get fenceZoneGpxFile => 'demo-pasture.gpx';

  @override
  String get fenceZoneGpxFileSub => '24 个轨迹点 · 示例文件';

  @override
  String get fenceZoneGpxSelected => '已选择';

  @override
  String get fenceZoneGpxImport => '导入';

  @override
  String get fenceZoneChangeSiteTitle => '更改所属预警区域';

  @override
  String get fenceZoneChangeSiteNote => '迁移后会按新预警区域的安全边界重新做包含校验。';

  @override
  String get fenceZoneChangedSite => '所属预警区域已更改，请重新校验';

  @override
  String fenceZoneSmallFence(String r) {
    return '该围栏较小（D ≥ R，R≈${r}m），无法计算「接近围栏」预警，仅保留「刚离开围栏」与「已经远离围栏」。';
  }

  @override
  String get fenceZoneParticipationTitle => '区域预警参与方式';

  @override
  String fenceZoneParticipationCurrent(String name, String mode) {
    return '「$name」当前：$mode。';
  }

  @override
  String fenceZoneModeSwitchTitle(String mode) {
    return '切换为$mode？';
  }

  @override
  String get fenceZoneModeDowngradeStatus => '关闭区域告警后，未恢复的区域告警将自动恢复；状态仍会继续推进。';

  @override
  String get fenceZoneModeDowngradeOff =>
      '停用后该区域退出评估，未恢复的区域告警将自动恢复；几何与历史保留，可随时重新启用。';

  @override
  String get fenceZoneModeDowngradeStatusTitle => '切换为仅状态？';

  @override
  String get fenceZoneModeDowngradeOffTitle => '切换为不参与？';

  @override
  String fenceZoneModeSwitched(String mode) {
    return '已切换为$mode';
  }

  @override
  String get fenceZoneModeSwitch => '切换';

  @override
  String get fenceBoundaryEditTitle => '编辑安全边界';

  @override
  String get fenceBoundaryConfigTitle => '配置安全边界';

  @override
  String fenceBoundaryNote(String site) {
    return '本边界定义「$site」的范围，一个预警区域仅一条安全边界。多边形边界可拖动任意顶点；保存后所有区域重新校验包含关系。';
  }

  @override
  String get fenceBoundaryMapHint => '安全边界 · 拖顶点调整';

  @override
  String get fenceBoundaryAddVertex => '＋ 添加顶点';

  @override
  String get fenceBoundaryDeleteVertex => '－ 删除顶点';

  @override
  String get fenceBoundaryReset => '重置为默认';

  @override
  String get fenceBoundaryResetToast => '已重置为默认多边形';

  @override
  String fenceBoundaryVertexCount(String n) {
    return '当前 $n 个顶点。添加会在最长边插入中点；至少保留 3 个顶点。';
  }

  @override
  String get fenceBoundaryMinVertices => '至少保留 3 个顶点';

  @override
  String get fenceBoundaryMaxVertices => '最多 12 个顶点';

  @override
  String get fenceBoundaryAffected => '受影响区域';

  @override
  String get fenceBoundaryInRange => '范围内';

  @override
  String get fenceBoundaryWillCross => '将越界';

  @override
  String get fenceBoundaryEqual => '与边界重合';

  @override
  String fenceBoundaryRevalidateOk(String n) {
    return '全部 $n 个区域仍完全位于安全边界内，可保存。';
  }

  @override
  String fenceBoundaryRevalidateBad(
    String inside,
    String outside,
    String names,
  ) {
    return '保存后：$inside 个区域仍在范围内，$outside 个区域将越界或与边界完全重合（$names）。不允许保存，请先调整边界或区域。';
  }

  @override
  String get fenceBoundaryNoZones => '当前没有区域，可自由调整安全边界；保存后范围立即生效。';

  @override
  String get fenceBoundarySave => '保存并重校验';

  @override
  String get fenceBoundarySaved => '安全边界已保存并完成重校验';

  @override
  String get fenceBoundaryRemove => '移除边界并降级';

  @override
  String get fenceBoundaryDelete => '删除边界';

  @override
  String get fenceBoundaryRemoveTitle => '移除安全边界并降级？';

  @override
  String fenceBoundaryRemoveBody(String site, String n) {
    return '移除后「$site」降级为无边界预警区域，$n 个区域保留，只运行区域三级。';
  }

  @override
  String get fenceBoundaryDeleteTitle => '删除安全边界？';

  @override
  String get fenceBoundaryDeleteBody => '删除后该预警区域只运行区域三级，可稍后重新配置。';

  @override
  String get fenceBoundaryRemoved => '已移除边界，降级为无边界预警区域';

  @override
  String get fenceBoundaryDeleted => '安全边界已删除';

  @override
  String fenceBoundaryOverlap(String site, String percent) {
    return '检测到与「$site」安全边界重叠约 $percent%。保存不阻断，但重叠区域归属可能产生歧义。';
  }

  @override
  String fenceBoundaryStatus(String area) {
    return '正常 · $area ha';
  }

  @override
  String get fenceBoundaryNoBoundaryStatus => '未配置安全边界 · 只跑区域三级';

  @override
  String get fenceBoundaryD => '预警带宽 D';

  @override
  String get fenceBoundaryDValue => '50 米';

  @override
  String get fenceBoundaryZones => '区域';

  @override
  String get fenceAdjacencyTitle => '预警区域相邻关系';

  @override
  String get fenceAdjacencyNote =>
      '相邻 = 牲畜在 home 预警区域外进入该预警区域时记为「预警区域转移」（WARNING）；未配置相邻按「跨预警区域异常」（CRITICAL）。';

  @override
  String get fenceAdjacencyAdd => '＋ 新增相邻关系';

  @override
  String get fenceAdjacencyA => '预警区域 A';

  @override
  String get fenceAdjacencyB => '预警区域 B';

  @override
  String get fenceAdjacencySave => '保存相邻关系';

  @override
  String get fenceAdjacencyRemove => '解除';

  @override
  String get fenceAdjacencyEmpty => '还没有相邻关系。未配置相邻时，跨预警区域进入按 CRITICAL 异常处理。';

  @override
  String get fenceAdjacencySaved => '相邻关系已保存';

  @override
  String get fenceAdjacencyRemoved => '相邻关系已解除';

  @override
  String get fenceAdjacencyDuplicate => '该相邻关系已存在';

  @override
  String get fenceAdjacencySelf => '不能选择同一个预警区域';

  @override
  String get fenceAdjacencyNeedTwo => '至少需要两个预警区域';

  @override
  String get fenceAdjacencyDeleted => '已删除';

  @override
  String get fenceSiteDisableTitle => '停用预警区域？';

  @override
  String get fenceSiteDisableBody => '停用后该预警区域下全部围栏退出评估，牲畜归属置空；可随时重新启用。';

  @override
  String get fenceSiteEnableTitle => '启用预警区域？';

  @override
  String get fenceSiteEnableBody => '启用后恢复围栏评估，从下一帧定位开始计算。';

  @override
  String get fenceSiteDeleteTitle => '删除预警区域？';

  @override
  String fenceSiteDeleteBody(String name) {
    return '「$name」无区域、无牲畜归属，删除后不可恢复。';
  }

  @override
  String get fenceSiteDeleteBlockedTitle => '暂不能删除';

  @override
  String fenceSiteDeleteBlockedBody(
    String name,
    String zones,
    String livestock,
  ) {
    return '「$name」有 $zones 个区域、$livestock 头牲畜归属。请先迁移或删除区域、转移牲畜；只想停用可返回详情操作。';
  }

  @override
  String get fenceSiteDeleted => '预警区域已删除';

  @override
  String get fenceSiteDisabledToast => '预警区域已停用';

  @override
  String get fenceSiteEnabledToast => '预警区域已启用';

  @override
  String get fenceSiteRenameTitle => '编辑预警区域';

  @override
  String get fenceSiteRenameNote => '修改名称不影响安全边界、区域与告警历史。';

  @override
  String get fenceSiteRenamed => '名称已保存';

  @override
  String get fenceSiteNameEmpty => '名称不能为空';

  @override
  String get fenceSiteCreateForbidden => '请从围栏预警区域管理创建';

  @override
  String get commonPrevious => '上一步';

  @override
  String get commonSwitch => '切换';

  @override
  String get commonDiscard => '放弃';

  @override
  String get commonGotIt => '知道了';

  @override
  String get fenceSiteTileSites => '预警区域';

  @override
  String fenceSiteTileSitesSub(String n) {
    return '含 $n 个区域';
  }

  @override
  String get fenceSiteTileLivestock => '牲畜';

  @override
  String fenceSiteTileLivestockSubGps(String n) {
    return '$n 无定位';
  }

  @override
  String get fenceSiteTileAlerts => '告警';

  @override
  String get fenceSiteTileAlertsPending => '待处理';

  @override
  String get fenceSiteTileAlertsClear => '无告警';

  @override
  String get commonRename => '重命名';

  @override
  String get commonAdd => '新增';

  @override
  String fenceSiteQuotaUsage(String used, String limit) {
    return '已用 $used/$limit';
  }

  @override
  String get fenceWizardNameRequired => '请输入预警区域名称';

  @override
  String get fenceZoneNameRequired => '请输入区域名称';

  @override
  String get fenceZoneModeHintAlert => '区域告警开';

  @override
  String get fenceZoneModeHintStatus => '只推进状态';

  @override
  String get fenceZoneModeHintOff => '退出评估';

  @override
  String fenceSiteLivestockCount(String n) {
    return '牲畜 $n 头';
  }

  @override
  String fenceSiteBoundaryLine(String area) {
    return '$area ha · D=50m · 正常';
  }

  @override
  String get fenceSiteNoBoundaryLineTitle => '未配置安全边界';

  @override
  String get fenceSiteNoBoundaryLineSub => '只运行区域三级';

  @override
  String get fenceSiteEmptyMonitor => '还没有围栏预警区域。点「管理 ›」进入配置。';

  @override
  String get fenceSiteBoundaryNormalPill => '边界正常';

  @override
  String get fenceSiteBoundaryMissingPill => '未配置边界';

  @override
  String get fenceSiteBoundaryScopeNote => '（本预警区域唯一，定义范围）';

  @override
  String get fenceBoundaryLegendEditing => '正在编辑的边界';

  @override
  String get fenceZoneNoOtherSite => '没有其他预警区域可迁移';

  @override
  String get fenceZoneClipEmpty => '裁剪后没有有效区域，请调整顶点';

  @override
  String get fenceAdjacencyModalNote =>
      '相邻只影响跨预警区域告警的严重度：相邻记 WARNING，未配置按 CRITICAL。';

  @override
  String get fenceZoneStagedDeleteTitle => '删除区域';

  @override
  String fenceZoneStagedDeleteBody(String name) {
    return '删除「$name」后将从本次新建中移除，不影响已保存数据。';
  }

  @override
  String get fenceZoneStagedDeleted => '区域已从草稿移除';

  @override
  String get fenceAdjacencySelectTwo => '请选择两个预警区域';

  @override
  String get fenceZoneClipNoBoundary => '未配置安全边界，无需裁剪';

  @override
  String get fenceZoneClipApplied => '已应用裁剪';

  @override
  String get fenceZoneAdjustHint => '拖动红色顶点回到安全边界内';

  @override
  String get fenceBoundaryGpxImported => '已导入边界轨迹';

  @override
  String get fenceBoundaryNoZonesShort => '当前没有区域';

  @override
  String fenceSitePillZones(String n) {
    return '区域 $n';
  }

  @override
  String fenceSitePillZonesParticipating(String n, String m) {
    return '区域 $n · 参与 $m';
  }

  @override
  String fenceSitePillLivestock(String n) {
    return '牲畜 $n';
  }

  @override
  String fenceSitePillAlerts(String n) {
    return '告警 $n';
  }

  @override
  String get fenceSitePillAdjacency => '有相邻关系';

  @override
  String get fenceSitePillAdjacencyNone => '未配置相邻';

  @override
  String fenceSiteSubtitleBoundary(String area) {
    return '安全边界 · $area ha';
  }

  @override
  String get fenceZoneModeBadgeStatus => '仅状态';

  @override
  String get fenceZoneSourceSelected => '已选';

  @override
  String get fenceZoneSourceGenerated => '已生成';

  @override
  String get fenceZoneSourceImported => '已导入';

  @override
  String get fenceZoneSourceUnselected => '未选择';

  @override
  String fenceZoneVertexCountShort(String n) {
    return '$n 个顶点';
  }

  @override
  String get fenceBoundaryLegendOutside => '越界顶点';

  @override
  String get fenceSiteSettingDisable => '停用预警区域';

  @override
  String get fenceSiteSettingEnable => '启用预警区域';

  @override
  String get fenceSiteSettingDelete => '删除预警区域';

  @override
  String fenceSiteBoundaryOverlapValue(String percent) {
    return '与其他安全边界重叠约 $percent%';
  }

  @override
  String fenceSiteZoneCountShort(String n) {
    return '$n 个';
  }

  @override
  String get fenceBoundaryRemoveConfirm => '移除并降级';

  @override
  String get fenceAdjacencyAddTitle => '新增相邻关系';

  @override
  String get fenceZoneChangeBasic => '更改 ›';

  @override
  String fenceZoneCrossing(String Site) {
    return '区域边线穿过「$Site」安全边界（凹口），保存已禁用。';
  }

  @override
  String fenceSiteQuotaExceeded(String used, String limit) {
    return '配额不足，无法创建（已用 $used/$limit）';
  }

  @override
  String get fenceZoneClipConcaveUnsupported =>
      '当前安全边界为凹多边形，原型暂不支持裁剪预览；请调整顶点或更改预警区域。';

  @override
  String fenceZoneMigrationSaved(String site) {
    return '区域已迁移到「$site」';
  }

  @override
  String get fenceSourceDevice => '设备轨迹';

  @override
  String get fenceSourcePhone => '手机轨迹';

  @override
  String get fenceSourceManual => '手动绘制';

  @override
  String get fenceSourceGpx => '导入 GPX';

  @override
  String get adminDeviceAlertsTitle => '设备告警归档';

  @override
  String get adminDeviceAlertsFilterActive => '进行中';

  @override
  String get adminDeviceAlertsFilterNeedsOnSite => '需现场处理';

  @override
  String get adminDeviceAlertsFilterArchived => '已归档';

  @override
  String get adminDeviceAlertsFilterAll => '全部';

  @override
  String get adminDeviceAlertsColDevice => '设备';

  @override
  String get adminDeviceAlertsColType => '类型';

  @override
  String get adminDeviceAlertsColStatus => '状态';

  @override
  String get adminDeviceAlertsColArchiveReason => '归档原因';

  @override
  String get adminDeviceAlertsColArchivedAt => '归档时间';

  @override
  String get adminDeviceAlertsColLastOnline => '最后在线';

  @override
  String get adminDeviceAlertsColFarm => '牧场';

  @override
  String get adminDeviceAlertsTenantAll => '全部租户';

  @override
  String get adminDeviceAlertsFarmAll => '全部牧场';

  @override
  String get adminDeviceAlertsDeviceHint => '设备 ID';

  @override
  String get adminDeviceAlertsEmpty => '暂无设备告警';

  @override
  String adminDeviceAlertsTotalCount(int count) {
    return '共 $count 条';
  }

  @override
  String get adminDeviceAlertsPrev => '上一页';

  @override
  String get adminDeviceAlertsNext => '下一页';

  @override
  String adminDeviceAlertsPageOf(int page, int totalPages) {
    return '第 $page / $totalPages 页';
  }

  @override
  String adminDeviceAlertsHistoryTitle(String device) {
    return '设备告警历史：$device';
  }

  @override
  String get deviceAlertStatusActive => '进行中';

  @override
  String get deviceAlertStatusNeedsOnSite => '需现场处理';

  @override
  String get deviceAlertStatusArchived => '已归档';

  @override
  String get deviceAlertStatusDismissed => '已关闭';

  @override
  String get deviceAlertStatusAutoResolved => '已自动解除';

  @override
  String get deviceAlertReasonOfflineAging => '离线超时';

  @override
  String get deviceAlertReasonDeviceUnbound => '设备已解绑';

  @override
  String get deviceAlertReasonDeviceDeleted => '设备已删除';

  @override
  String get deviceAlertReasonManualDismiss => '手动关闭';

  @override
  String get deviceAlertReasonAuto => '自动解除';

  @override
  String get deviceAlertTypeDeviceOffline => '设备离线';

  @override
  String get deviceAlertTypeLinkQuality => '链路质量';

  @override
  String get deviceAlertTypeDeviceLowBattery => '设备低电量';

  @override
  String get deviceAlertTypeDeviceTamper => '设备防拆报警';

  @override
  String get deviceAlertTypeDeviceClockAbnormal => '设备时钟异常';

  @override
  String deviceAlertEuiSuffix(String suffix) {
    return 'EUI 尾号 $suffix';
  }

  @override
  String get adminDeviceAlertsHistoryLimit => '仅显示最近 20 条';

  @override
  String get calibrationEntryTileTitle => '设备定位校准';

  @override
  String calibrationEntryPendingBadge(int count) {
    return '$count 台待标定';
  }

  @override
  String get calibrationTitle => '设备校准';

  @override
  String get calibrationBaselineCardTitle => '型号静态误差基准';

  @override
  String calibrationBaselineSourceRtk(String date) {
    return '厂商 RTK 标定 · $date';
  }

  @override
  String get calibrationBadgeModel => '型号基准';

  @override
  String get calibrationBadgePoint => '标定点';

  @override
  String get calibrationBadgeReported => 'P6';

  @override
  String get calibrationBadgeSession => '会话标定';

  @override
  String get calibrationBaselineHint =>
      '每台设备独立标定后覆盖此基准。标定结果有效期 30 天，到期后误差值将回落到自动估算（精度略降）。建议每月将设备放回标定点刷新一次。';

  @override
  String get calibrationEmptyDevices => '当前牧场暂无定位设备';

  @override
  String calibrationMyDevicesTitle(int count) {
    return '我的设备（$count）';
  }

  @override
  String get calibrationSortPendingFirst => '待标定在前';

  @override
  String calibrationDeviceLastCalibrated(String summary) {
    return '上次标定：$summary';
  }

  @override
  String get calibrationNeverCalibrated => '从未标定 · 使用型号基准';

  @override
  String get calibrationStartSessionBtn => '开始新标定会话';

  @override
  String get calibrationStartSessionHint => '把设备停到固定点，站在旁边，用手机定位即可开始';

  @override
  String calibrationSessionTitle(String name, String eui) {
    return '正在标定 · $name（$eui）';
  }

  @override
  String get calibrationBadgeInProgress => '进行中';

  @override
  String get calibrationLegendAnchor => '锚点（手机定位）';

  @override
  String get calibrationLegendFrame => '设备帧（实时）';

  @override
  String get calibrationLegendCenter => '帧群中心（测量基准）';

  @override
  String get calibrationLegendGuardCircle => '锚点 50 m 看护圈';

  @override
  String get calibrationStatusGood => '采集良好 · 请保持设备不动';

  @override
  String calibrationFramesCollected(int count, int min) {
    return '已收集 $count 帧 · 建议至少 $min 帧';
  }

  @override
  String calibrationSessionElapsed(String elapsed, String remaining) {
    return '进行 $elapsed · 剩余约 $remaining';
  }

  @override
  String calibrationCenterInRange(String distance) {
    return '帧群中心距锚点 $distance — 正常（看护圈内）';
  }

  @override
  String get calibrationAbortWarning => '⚠ 若设备离开看护圈，会话自动作废';

  @override
  String calibrationLastCheckOk(String time) {
    return '上次检测：$time · 位置正常';
  }

  @override
  String get calibrationAbortBtn => '放弃本次标定';

  @override
  String get calibrationFinishBtn => '完成标定';

  @override
  String calibrationResultTitle(String name, String eui) {
    return '标定完成 · $name（$eui）';
  }

  @override
  String get calibrationResultMeasuredLabel => '本次会话测得静态误差（P90）';

  @override
  String calibrationResultMetaBadge(int frames, String duration) {
    return '会话标定 · $frames 帧 · $duration';
  }

  @override
  String get calibrationCompareTitle => '与前值对比';

  @override
  String get calibrationCompareOldLabel => '原 E（历史估算）';

  @override
  String get calibrationCompareOldModelLabel => '原 E（型号基准）';

  @override
  String get calibrationCompareNewLabel => '新 E（本次标定）';

  @override
  String get calibrationCompareReason => '变化原因：原值把牛在栏内的走动算进了误差；新值只反映设备本身的定位误差。';

  @override
  String get calibrationAlertImpactTitle => '对出栏告警的影响';

  @override
  String get calibrationRulerFenceEdge => '围栏边';

  @override
  String get calibrationRulerBufferOutside => '50 m 缓冲带外';

  @override
  String get calibrationRulerHoldLabel => '暂不告警 · 可能是定位波动';

  @override
  String get calibrationRulerOpenLabel => '确认出栏 · 发出告警';

  @override
  String calibrationAlertImpactExplain(String e, String old) {
    return '设备定位本身有 ±$e m 的固有误差。牛的位置看似越界不超过 $e m 时，先不惊动您，等下一帧位置再确认；超过 $e m 才判定为出栏并告警。相比原来 $old m 的门槛，真实出栏能提前约 8 倍距离被发现。';
  }

  @override
  String get calibrationAlertImpactExplainToggle => '查看说明';

  @override
  String get calibrationApplyBtn => '应用本次标定';

  @override
  String get calibrationSaveOnlyBtn => '仅保存不生效';

  @override
  String calibrationResultInsufficientAppbarTitle(String name, String eui) {
    return '标定未完成 · $name（$eui）';
  }

  @override
  String get calibrationResultInsufficientTitle => '帧数不足，未能完成标定';

  @override
  String calibrationResultInsufficientBody(int count, int min) {
    return '本次会话仅收集 $count 帧（建议至少 $min 帧），还不足以测出设备本身的定位误差。请把设备原地停放更久后，重新发起标定。';
  }

  @override
  String get calibrationResultInsufficientRetryBtn => '重新标定';

  @override
  String thresholdOverrideTitle(String name) {
    return '预警误差调节 · $name';
  }

  @override
  String get thresholdOverrideCurrentLabel => '当前生效阈值';

  @override
  String get thresholdOverrideBadgeSessionBased => '基于会话标定';

  @override
  String thresholdOverrideRangeHint(String min, String max) {
    return '调节范围：$min – $max m（标定值 × 0.5 – × 2.0）';
  }

  @override
  String get thresholdOverrideThresholdLabel => '越界告警门槛';

  @override
  String thresholdOverrideLowLabel(String min) {
    return '$min m（更灵敏）';
  }

  @override
  String thresholdOverrideHighLabel(String max) {
    return '$max m（更安静）';
  }

  @override
  String thresholdOverrideHint(String defaultValue) {
    return '默认 $defaultValue m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。';
  }

  @override
  String thresholdOverrideEffectiveHint(String value) {
    return '当前生效 $value m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。';
  }

  @override
  String get thresholdOverridePreviewTitle => '灵敏度预览';

  @override
  String get thresholdOverrideRulerHold => '暂不告警';

  @override
  String get thresholdOverrideRulerOpen => '出栏告警';

  @override
  String get thresholdOverrideSaveBtn => '保存调节';

  @override
  String get thresholdOverrideInvalidMessage => '调节已失效（设备误差已更新），请重新设置';

  @override
  String get thresholdOverrideClearInvalidBtn => '清除失效调节';

  @override
  String get thresholdOverrideClearBtn => '清除调节';

  @override
  String get thresholdOverrideSaved => '调节已保存';

  @override
  String get thresholdOverrideCleared => '调节已清除';

  @override
  String get thresholdOverrideNoQuality => '暂无定位质量数据，设备重算后即可调节';

  @override
  String get navDeviceCalibration => '设备校准';

  @override
  String get calibrationOverviewCalibratedCard => '已会话标定设备';

  @override
  String calibrationOverviewCalibratedSub(String names, String place) {
    return '$names · $place';
  }

  @override
  String get calibrationOverviewModelCountCard => '使用型号基准';

  @override
  String calibrationOverviewModelSub(String name, String eui) {
    return '$name（$eui）· 建议停放标定';
  }

  @override
  String get calibrationOverviewPointsCard => '标定点';

  @override
  String calibrationOverviewPointsValue(int count) {
    return '$count 处';
  }

  @override
  String calibrationOverviewPointsSub(String place, int count) {
    return '$place · 累计 $count 次会话';
  }

  @override
  String get calibrationColDevice => '设备';

  @override
  String get calibrationColEffectiveE => '静态 E（生效）';

  @override
  String get calibrationColSource => '来源';

  @override
  String get calibrationColEnvelopeE => '包络 E（诊断）';

  @override
  String get calibrationColLastCalibration => '上次标定';

  @override
  String get calibrationColHealth => '健康度';

  @override
  String get qualityLayersEnvelopeSuffix => '（含栏内走动）';

  @override
  String get qualityLayersEnvelopeInsufficient => '—（休息窗不足）';

  @override
  String get calibrationNever => '从未';

  @override
  String get calibrationBadgeHealthy => '正常';

  @override
  String get calibrationBadgeRecommend => '建议标定';

  @override
  String get calibrationDetailLink => '详情 ›';

  @override
  String get calibrationStartLink => '发起标定 ›';

  @override
  String get calibrationBadgeSessionActive => '会话标定生效中';

  @override
  String get qualityLayersStaticELabel => '静态 E（引擎生效）';

  @override
  String qualityLayersStaticEFootnote(String min, String max) {
    return '护栏可调 $min – $max m · 当前默认';
  }

  @override
  String get qualityLayersEnvelopeLabel => '包络 E（诊断 · median 窗 P90）';

  @override
  String get qualityLayersEnvelopeFootnote => '含栏内真实走动 · 不进引擎';

  @override
  String get qualityLayersBaselineLabel => '型号基准';

  @override
  String get qualityLayersBaselineFootnote => '厂商 RTK 标定 · 兜底值';

  @override
  String get qualityLayersDistTitle => '30 天休息窗散布分布（每窗 P90）';

  @override
  String qualityLayersDistSummary(int count, String median, String min) {
    return '$count 窗 · 中位 $median m · 停放窗 $min m 以绿显示';
  }

  @override
  String qualityLayersDistExplain(String date) {
    return '绿条（$date 停放窗）≈ 纯传感器误差 — 会话标定即取此类窗口。橙条为佩戴时窗口（含走动），仅供诊断。';
  }

  @override
  String get calibrationHistoryTitle => '标定会话历史';

  @override
  String get calibrationHistoryColTime => '时间';

  @override
  String get calibrationHistoryColPoint => '标定点';

  @override
  String get calibrationHistoryColFrames => '帧数';

  @override
  String get calibrationHistoryColDuration => '时长';

  @override
  String get calibrationHistoryColP90 => '结果 P90';

  @override
  String get calibrationHistoryColStatus => '状态';

  @override
  String get calibrationBadgeApplied => '已应用';

  @override
  String get calibrationBadgeVoidedInsufficient => '帧数不足作废';

  @override
  String calibrationHistoryInsufficientFrames(int min) {
    return '不足 $min 帧';
  }

  @override
  String get calibrationAnchorTitle => '确认标定锚点';

  @override
  String get calibrationLat => '纬度';

  @override
  String get calibrationLng => '经度';

  @override
  String get calibrationAnchorLocating => '正在获取手机定位…';

  @override
  String calibrationAnchorAccuracy(String accuracy) {
    return '定位成功 · 精度约 $accuracy m';
  }

  @override
  String get calibrationAnchorPermDenied => '未获得定位权限，请在系统设置中开启定位后重试';

  @override
  String get calibrationAnchorUnavailable => '暂时无法获取定位，请到空旷处或开启定位服务后重试';

  @override
  String get calibrationAnchorHint => '请把设备停在固定点，站在设备旁，确认锚点后开始';

  @override
  String get calibrationAnchorConfirmBtn => '以当前位置开始标定';

  @override
  String get calibrationPickDeviceTitle => '选择要标定的设备';

  @override
  String get calibrationPickDeviceSearchHint => '搜索设备名称或 EUI 后 6 位';

  @override
  String get calibrationPickDeviceNoMatch => '未找到匹配的设备';

  @override
  String get calibrationPickDeviceSessionActive => '会话进行中';

  @override
  String calibrationSessionElapsedOnly(String elapsed) {
    return '进行 $elapsed';
  }

  @override
  String calibrationCenterOutOfRange(String distance) {
    return '帧群中心距锚点 $distance — 已超出看护圈';
  }

  @override
  String calibrationDurationHm(int hours, int minutes) {
    return '$hours 小时 $minutes 分';
  }

  @override
  String calibrationDurationH(int hours) {
    return '$hours 小时';
  }

  @override
  String calibrationDurationM(int minutes) {
    return '$minutes 分钟';
  }

  @override
  String get calibrationAbandonedTitle => '会话已作废';

  @override
  String get calibrationAbandonedLeftCircle => '设备离开了锚点 50 m 看护圈，会话自动作废';

  @override
  String get calibrationAbandonedTimeout => '会话超过 24 小时未完成，已自动作废';

  @override
  String get calibrationAbandonedManual => '会话已手动放弃';

  @override
  String get calibrationAbandonedGeneric => '会话已作废';

  @override
  String get calibrationAbandonedBackBtn => '返回设备列表';

  @override
  String get calibrationAbortConfirmTitle => '放弃本次标定？';

  @override
  String calibrationAbortConfirmBody(int count) {
    return '已收集的 $count 帧将作废，不影响已有标定结果。';
  }

  @override
  String get calibrationAbortConfirmBtn => '放弃标定';

  @override
  String get errorCalibrationSessionNotFinishable =>
      '本次标定会话无法完成：会话不在进行中，或设备已离开看护圈';

  @override
  String errorThresholdOutOfGuardrail(String meters, String min, String max) {
    return '告警门槛 $meters m 超出护栏范围（$min – $max m）';
  }

  @override
  String get calibrationStatusValid => '标定有效';

  @override
  String get calibrationStatusExpired => '标定已过期';

  @override
  String get calibrationStatusInvalidated => '标定已失效';

  @override
  String get calibrationStatusMissing => '未标定';

  @override
  String get calibrationGuideStatusLabel => '标定状态';

  @override
  String calibrationGuideNotIngested(String option) {
    return '该设备尚未入库，无法直接绑定牲畜。请先选择「$option」完成入库，完成标定后再重新预检并绑定。';
  }

  @override
  String get calibrationGuideCalibrateFirst => '该设备暂无有效标定记录。建议先完成设备校准，再绑定到牲畜。';

  @override
  String get calibrationGuideGoCalibrate => '去标定';

  @override
  String get calibrationQualityInvalidatedNotice =>
      '该设备标定已失效（更换硬件或固件升级后登记），历史标定不再参与定位误差估算，建议尽快重新标定。';

  @override
  String get calibrationQualityExpiredNotice =>
      '该设备标定已过有效期，历史标定不再参与定位误差估算，建议重新标定。';

  @override
  String get calibrationRecalibrateHint => '建议重新标定';

  @override
  String calibrationExpiryHint(String date) {
    return '上次标定将于 $date 过期，届时误差值将回落到估算模式。建议在此之前重新标定。';
  }

  @override
  String get calibrationExpiredHint =>
      '标定已过期，当前使用自动估算的误差值（精度可能低于标定值）。建议重新标定以恢复精度。';

  @override
  String get tileDeviceSubView => '查看告警';

  @override
  String get tileFencePhaseApproach => '接近';

  @override
  String get tileFencePhaseJustLeft => '刚离开';

  @override
  String get tileFencePhaseFar => '远离';

  @override
  String get tileHealthTypeFever => '发热';

  @override
  String get tileHealthTypeDigestive => '消化';

  @override
  String get tileHealthTypeEstrus => '发情';

  @override
  String get tileHealthTypeEpidemic => '疫病';

  @override
  String get tileHealthTypeAi => 'AI';

  @override
  String get tileHealthTypeCalving => '分娩';

  @override
  String get tileDeviceTypeOffline => '离线';

  @override
  String get tileDeviceTypeLowBattery => '低电';

  @override
  String get tileDeviceTypeTamper => '防拆';

  @override
  String get tileDeviceTypeClock => '时钟';

  @override
  String get tileDeviceTypeLink => '链路';

  @override
  String tileBreakdownMore(int n) {
    return '+$n 类';
  }

  @override
  String get tilePresenceLabel => '出场';

  @override
  String get tilePresenceSub => '离群 / 待归栏 · 点进告警中心';

  @override
  String get workbenchNeedsOnSite => '待现场处理';

  @override
  String workbenchCurrentUnread(Object current, Object unread) {
    return '$current 当前告警 · $unread 未读';
  }

  @override
  String get alertTypeDeviceOffline => '设备离线';

  @override
  String get alertTypeLinkQuality => '链路质量';

  @override
  String get alertTypeOutlier => '离群';

  @override
  String get alertTypeReturnHome => '待归栏';
}
