import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/intl.dart' as intl;

import 'app_localizations_en.dart';
import 'app_localizations_zh.dart';

// ignore_for_file: type=lint

/// Callers can lookup localized strings with an instance of AppLocalizations
/// returned by `AppLocalizations.of(context)`.
///
/// Applications need to include `AppLocalizations.delegate()` in their app's
/// `localizationDelegates` list, and the locales they support in the app's
/// `supportedLocales` list. For example:
///
/// ```dart
/// import 'gen/app_localizations.dart';
///
/// return MaterialApp(
///   localizationsDelegates: AppLocalizations.localizationsDelegates,
///   supportedLocales: AppLocalizations.supportedLocales,
///   home: MyApplicationHome(),
/// );
/// ```
///
/// ## Update pubspec.yaml
///
/// Please make sure to update your pubspec.yaml to include the following
/// packages:
///
/// ```yaml
/// dependencies:
///   # Internationalization support.
///   flutter_localizations:
///     sdk: flutter
///   intl: any # Use the pinned version from flutter_localizations
///
///   # Rest of dependencies
/// ```
///
/// ## iOS Applications
///
/// iOS applications define key application metadata, including supported
/// locales, in an Info.plist file that is built into the application bundle.
/// To configure the locales supported by your app, you’ll need to edit this
/// file.
///
/// First, open your project’s ios/Runner.xcworkspace Xcode workspace file.
/// Then, in the Project Navigator, open the Info.plist file under the Runner
/// project’s Runner folder.
///
/// Next, select the Information Property List item, select Add Item from the
/// Editor menu, then select Localizations from the pop-up menu.
///
/// Select and expand the newly-created Localizations item then, for each
/// locale your application supports, add a new item and select the locale
/// you wish to add from the pop-up menu in the Value field. This list should
/// be consistent with the languages listed in the AppLocalizations.supportedLocales
/// property.
abstract class AppLocalizations {
  AppLocalizations(String locale)
    : localeName = intl.Intl.canonicalizedLocale(locale.toString());

  final String localeName;

  static AppLocalizations? of(BuildContext context) {
    return Localizations.of<AppLocalizations>(context, AppLocalizations);
  }

  static const LocalizationsDelegate<AppLocalizations> delegate =
      _AppLocalizationsDelegate();

  /// A list of this localizations delegate along with the default localizations
  /// delegates.
  ///
  /// Returns a list of localizations delegates containing this delegate along with
  /// GlobalMaterialLocalizations.delegate, GlobalCupertinoLocalizations.delegate,
  /// and GlobalWidgetsLocalizations.delegate.
  ///
  /// Additional delegates can be added by appending to this list in
  /// MaterialApp. This list does not have to be used at all if a custom list
  /// of delegates is preferred or required.
  static const List<LocalizationsDelegate<dynamic>> localizationsDelegates =
      <LocalizationsDelegate<dynamic>>[
        delegate,
        GlobalMaterialLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
      ];

  /// A list of this localizations delegate's supported locales.
  static const List<Locale> supportedLocales = <Locale>[
    Locale('en'),
    Locale('zh'),
  ];

  /// No description provided for @commonConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认'**
  String get commonConfirm;

  /// No description provided for @commonCancel.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get commonCancel;

  /// No description provided for @commonSave.
  ///
  /// In zh, this message translates to:
  /// **'保存'**
  String get commonSave;

  /// No description provided for @commonDelete.
  ///
  /// In zh, this message translates to:
  /// **'删除'**
  String get commonDelete;

  /// No description provided for @commonEdit.
  ///
  /// In zh, this message translates to:
  /// **'编辑'**
  String get commonEdit;

  /// No description provided for @commonBack.
  ///
  /// In zh, this message translates to:
  /// **'返回'**
  String get commonBack;

  /// No description provided for @commonLoading.
  ///
  /// In zh, this message translates to:
  /// **'加载中...'**
  String get commonLoading;

  /// No description provided for @commonRetry.
  ///
  /// In zh, this message translates to:
  /// **'重试'**
  String get commonRetry;

  /// No description provided for @commonError.
  ///
  /// In zh, this message translates to:
  /// **'出错了'**
  String get commonError;

  /// No description provided for @commonSuccess.
  ///
  /// In zh, this message translates to:
  /// **'成功'**
  String get commonSuccess;

  /// No description provided for @commonSearch.
  ///
  /// In zh, this message translates to:
  /// **'搜索'**
  String get commonSearch;

  /// No description provided for @commonLogout.
  ///
  /// In zh, this message translates to:
  /// **'退出登录'**
  String get commonLogout;

  /// No description provided for @commonSubmit.
  ///
  /// In zh, this message translates to:
  /// **'提交'**
  String get commonSubmit;

  /// No description provided for @commonClose.
  ///
  /// In zh, this message translates to:
  /// **'关闭'**
  String get commonClose;

  /// No description provided for @commonAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get commonAll;

  /// No description provided for @commonNone.
  ///
  /// In zh, this message translates to:
  /// **'无'**
  String get commonNone;

  /// No description provided for @commonUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知'**
  String get commonUnknown;

  /// No description provided for @settingsLanguage.
  ///
  /// In zh, this message translates to:
  /// **'语言'**
  String get settingsLanguage;

  /// No description provided for @settingsLanguageZh.
  ///
  /// In zh, this message translates to:
  /// **'中文'**
  String get settingsLanguageZh;

  /// No description provided for @settingsLanguageEn.
  ///
  /// In zh, this message translates to:
  /// **'English'**
  String get settingsLanguageEn;

  /// No description provided for @settingsLanguageSystem.
  ///
  /// In zh, this message translates to:
  /// **'跟随系统'**
  String get settingsLanguageSystem;

  /// No description provided for @settingsTimeZone.
  ///
  /// In zh, this message translates to:
  /// **'时区'**
  String get settingsTimeZone;

  /// No description provided for @settingsTimeZoneDesc.
  ///
  /// In zh, this message translates to:
  /// **'中国时区使用高德地图，其他时区使用 OpenStreetMap'**
  String get settingsTimeZoneDesc;

  /// No description provided for @settingsTimeZoneSystem.
  ///
  /// In zh, this message translates to:
  /// **'自动（跟随牧场）'**
  String get settingsTimeZoneSystem;

  /// No description provided for @settingsTimeZoneChina.
  ///
  /// In zh, this message translates to:
  /// **'中国标准时间（北京时间）'**
  String get settingsTimeZoneChina;

  /// No description provided for @settingsTimeZoneHongKong.
  ///
  /// In zh, this message translates to:
  /// **'香港时间'**
  String get settingsTimeZoneHongKong;

  /// No description provided for @settingsTimeZoneUtc.
  ///
  /// In zh, this message translates to:
  /// **'协调世界时（UTC）'**
  String get settingsTimeZoneUtc;

  /// No description provided for @settingsTimeZoneUk.
  ///
  /// In zh, this message translates to:
  /// **'英国时间'**
  String get settingsTimeZoneUk;

  /// No description provided for @settingsTimeZoneUsEastern.
  ///
  /// In zh, this message translates to:
  /// **'美国东部时间'**
  String get settingsTimeZoneUsEastern;

  /// No description provided for @settingsTimeZoneAustraliaEast.
  ///
  /// In zh, this message translates to:
  /// **'澳大利亚东部时间'**
  String get settingsTimeZoneAustraliaEast;

  /// No description provided for @settingsTitle.
  ///
  /// In zh, this message translates to:
  /// **'设置'**
  String get settingsTitle;

  /// No description provided for @errorAuthFailed.
  ///
  /// In zh, this message translates to:
  /// **'认证失败'**
  String get errorAuthFailed;

  /// No description provided for @errorServer.
  ///
  /// In zh, this message translates to:
  /// **'服务器异常'**
  String get errorServer;

  /// No description provided for @errorTenantDisabled.
  ///
  /// In zh, this message translates to:
  /// **'租户已禁用'**
  String get errorTenantDisabled;

  /// No description provided for @errorLoginFailed.
  ///
  /// In zh, this message translates to:
  /// **'登录失败'**
  String get errorLoginFailed;

  /// No description provided for @errorLoginCheckInput.
  ///
  /// In zh, this message translates to:
  /// **'登录失败，请检查手机号和密码'**
  String get errorLoginCheckInput;

  /// No description provided for @errorLoginCheckPhone.
  ///
  /// In zh, this message translates to:
  /// **'登录失败，请检查手机号和密码'**
  String get errorLoginCheckPhone;

  /// No description provided for @errorLoginCheckEmail.
  ///
  /// In zh, this message translates to:
  /// **'登录失败，请检查邮箱和密码'**
  String get errorLoginCheckEmail;

  /// No description provided for @errorLoginCheckAccount.
  ///
  /// In zh, this message translates to:
  /// **'登录失败，请检查账号和密码'**
  String get errorLoginCheckAccount;

  /// No description provided for @adminApiAuthDisable.
  ///
  /// In zh, this message translates to:
  /// **'禁用'**
  String get adminApiAuthDisable;

  /// No description provided for @adminApiAuthEnable.
  ///
  /// In zh, this message translates to:
  /// **'启用'**
  String get adminApiAuthEnable;

  /// No description provided for @adminApiAuthStatusDisabled.
  ///
  /// In zh, this message translates to:
  /// **'已禁用'**
  String get adminApiAuthStatusDisabled;

  /// No description provided for @adminApiAuthStatusRevoked.
  ///
  /// In zh, this message translates to:
  /// **'已吊销'**
  String get adminApiAuthStatusRevoked;

  /// No description provided for @adminApiAuthRevokedHint.
  ///
  /// In zh, this message translates to:
  /// **'已吊销的 Key 不可恢复，请重新生成'**
  String get adminApiAuthRevokedHint;

  /// No description provided for @adminApiAuthStatusUpdated.
  ///
  /// In zh, this message translates to:
  /// **'已更新 Key 状态'**
  String get adminApiAuthStatusUpdated;

  /// No description provided for @adminApiAuthKeyDeleted.
  ///
  /// In zh, this message translates to:
  /// **'已删除 Key'**
  String get adminApiAuthKeyDeleted;

  /// No description provided for @adminApiAuthDisableConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'禁用这个 API Key？'**
  String get adminApiAuthDisableConfirmTitle;

  /// No description provided for @adminApiAuthDisableConfirmBody.
  ///
  /// In zh, this message translates to:
  /// **'禁用后，使用该 Key 的调用会立即失败。Key：{name}'**
  String adminApiAuthDisableConfirmBody(Object name);

  /// No description provided for @adminApiAuthRevokeConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除这个 API Key？'**
  String get adminApiAuthRevokeConfirmTitle;

  /// No description provided for @adminApiAuthRevokeConfirmBody.
  ///
  /// In zh, this message translates to:
  /// **'删除后无法恢复，使用该 Key 的调用会立即失败。Key：{name}'**
  String adminApiAuthRevokeConfirmBody(Object name);

  /// No description provided for @navLogin.
  ///
  /// In zh, this message translates to:
  /// **'登录'**
  String get navLogin;

  /// No description provided for @navRanch.
  ///
  /// In zh, this message translates to:
  /// **'牧场'**
  String get navRanch;

  /// No description provided for @navTwin.
  ///
  /// In zh, this message translates to:
  /// **'数智孪生'**
  String get navTwin;

  /// No description provided for @navAlerts.
  ///
  /// In zh, this message translates to:
  /// **'告警'**
  String get navAlerts;

  /// No description provided for @navMine.
  ///
  /// In zh, this message translates to:
  /// **'我的'**
  String get navMine;

  /// No description provided for @navFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏'**
  String get navFence;

  /// No description provided for @navAdmin.
  ///
  /// In zh, this message translates to:
  /// **'后台'**
  String get navAdmin;

  /// No description provided for @navPlatformAdmin.
  ///
  /// In zh, this message translates to:
  /// **'平台后台'**
  String get navPlatformAdmin;

  /// No description provided for @navSubscriptionPlan.
  ///
  /// In zh, this message translates to:
  /// **'套餐选择'**
  String get navSubscriptionPlan;

  /// No description provided for @navSubscriptionHealth.
  ///
  /// In zh, this message translates to:
  /// **'订阅健康度'**
  String get navSubscriptionHealth;

  /// No description provided for @navFenceValidationGuide.
  ///
  /// In zh, this message translates to:
  /// **'验证指南'**
  String get navFenceValidationGuide;

  /// No description provided for @navOverview.
  ///
  /// In zh, this message translates to:
  /// **'概览'**
  String get navOverview;

  /// No description provided for @navFarmManagement.
  ///
  /// In zh, this message translates to:
  /// **'牧场管理'**
  String get navFarmManagement;

  /// No description provided for @navContractInfo.
  ///
  /// In zh, this message translates to:
  /// **'合同信息'**
  String get navContractInfo;

  /// No description provided for @navRevenue.
  ///
  /// In zh, this message translates to:
  /// **'对账'**
  String get navRevenue;

  /// No description provided for @platformAdminTitle.
  ///
  /// In zh, this message translates to:
  /// **'平台管理'**
  String get platformAdminTitle;

  /// No description provided for @farmEmptyGuidance.
  ///
  /// In zh, this message translates to:
  /// **'暂无关联牧场，请联系管理员为您分配牧场。'**
  String get farmEmptyGuidance;

  /// No description provided for @authAppTitle.
  ///
  /// In zh, this message translates to:
  /// **'BoviScout'**
  String get authAppTitle;

  /// No description provided for @authSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'智能畜牧管理平台'**
  String get authSubtitle;

  /// No description provided for @authPhoneLabel.
  ///
  /// In zh, this message translates to:
  /// **'手机号 / 邮箱 / 用户账号'**
  String get authPhoneLabel;

  /// No description provided for @authPhoneHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入手机号、邮箱或用户账号'**
  String get authPhoneHint;

  /// No description provided for @authPasswordLabel.
  ///
  /// In zh, this message translates to:
  /// **'密码'**
  String get authPasswordLabel;

  /// No description provided for @authPasswordHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入密码'**
  String get authPasswordHint;

  /// No description provided for @authLoginButton.
  ///
  /// In zh, this message translates to:
  /// **'登录'**
  String get authLoginButton;

  /// No description provided for @authLoginFailed.
  ///
  /// In zh, this message translates to:
  /// **'登录失败: {error}'**
  String authLoginFailed(String error);

  /// No description provided for @commonLoadFailedWith.
  ///
  /// In zh, this message translates to:
  /// **'加载失败: {message}'**
  String commonLoadFailedWith(Object message);

  /// No description provided for @commonUpdateFailedWith.
  ///
  /// In zh, this message translates to:
  /// **'更新失败: {message}'**
  String commonUpdateFailedWith(Object message);

  /// No description provided for @commonOperationFailedWith.
  ///
  /// In zh, this message translates to:
  /// **'操作失败: {message}'**
  String commonOperationFailedWith(Object message);

  /// No description provided for @commonRemoveFailedWith.
  ///
  /// In zh, this message translates to:
  /// **'移除失败: {message}'**
  String commonRemoveFailedWith(Object message);

  /// No description provided for @commonCreateFailedWith.
  ///
  /// In zh, this message translates to:
  /// **'创建失败: {message}'**
  String commonCreateFailedWith(Object message);

  /// No description provided for @commonSaveFailedWith.
  ///
  /// In zh, this message translates to:
  /// **'保存失败: {message}'**
  String commonSaveFailedWith(Object message);

  /// No description provided for @highfiStateNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get highfiStateNormal;

  /// No description provided for @highfiStateLoading.
  ///
  /// In zh, this message translates to:
  /// **'加载中'**
  String get highfiStateLoading;

  /// No description provided for @highfiStateEmpty.
  ///
  /// In zh, this message translates to:
  /// **'空状态'**
  String get highfiStateEmpty;

  /// No description provided for @highfiStateError.
  ///
  /// In zh, this message translates to:
  /// **'错误'**
  String get highfiStateError;

  /// No description provided for @highfiStateForbidden.
  ///
  /// In zh, this message translates to:
  /// **'无权限'**
  String get highfiStateForbidden;

  /// No description provided for @highfiStateOffline.
  ///
  /// In zh, this message translates to:
  /// **'离线'**
  String get highfiStateOffline;

  /// No description provided for @secHealthAllTapHint.
  ///
  /// In zh, this message translates to:
  /// **'查看全部健康告警'**
  String get secHealthAllTapHint;

  /// No description provided for @deviceStatusOnline.
  ///
  /// In zh, this message translates to:
  /// **'在线'**
  String get deviceStatusOnline;

  /// No description provided for @deviceStatusOffline.
  ///
  /// In zh, this message translates to:
  /// **'离线'**
  String get deviceStatusOffline;

  /// No description provided for @deviceStatusLowBattery.
  ///
  /// In zh, this message translates to:
  /// **'低电'**
  String get deviceStatusLowBattery;

  /// No description provided for @livestockHealthHealthy.
  ///
  /// In zh, this message translates to:
  /// **'健康'**
  String get livestockHealthHealthy;

  /// No description provided for @livestockHealthWatch.
  ///
  /// In zh, this message translates to:
  /// **'关注'**
  String get livestockHealthWatch;

  /// No description provided for @livestockHealthAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'异常'**
  String get livestockHealthAbnormal;

  /// No description provided for @authLoginFormTitle.
  ///
  /// In zh, this message translates to:
  /// **'账号登录'**
  String get authLoginFormTitle;

  /// No description provided for @authOnlineMode.
  ///
  /// In zh, this message translates to:
  /// **'在线模式'**
  String get authOnlineMode;

  /// No description provided for @authPhoneInvalid.
  ///
  /// In zh, this message translates to:
  /// **'请输入正确的11位手机号'**
  String get authPhoneInvalid;

  /// No description provided for @authLoginDescription.
  ///
  /// In zh, this message translates to:
  /// **'登录您的牧场账户，管理牲畜、围栏与告警。'**
  String get authLoginDescription;

  /// No description provided for @deviceTypeGps.
  ///
  /// In zh, this message translates to:
  /// **'GPS定位器'**
  String get deviceTypeGps;

  /// No description provided for @deviceDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备详情'**
  String get deviceDetailTitle;

  /// No description provided for @deviceDetailBasic.
  ///
  /// In zh, this message translates to:
  /// **'基础信息'**
  String get deviceDetailBasic;

  /// No description provided for @deviceDetailSignal.
  ///
  /// In zh, this message translates to:
  /// **'信号与通讯'**
  String get deviceDetailSignal;

  /// No description provided for @deviceDetailBinding.
  ///
  /// In zh, this message translates to:
  /// **'绑定信息'**
  String get deviceDetailBinding;

  /// No description provided for @deviceDetailRuntime.
  ///
  /// In zh, this message translates to:
  /// **'运行状态'**
  String get deviceDetailRuntime;

  /// No description provided for @deviceDetailLifecycle.
  ///
  /// In zh, this message translates to:
  /// **'生命周期'**
  String get deviceDetailLifecycle;

  /// No description provided for @deviceDetailLastReport.
  ///
  /// In zh, this message translates to:
  /// **'最近上报'**
  String get deviceDetailLastReport;

  /// No description provided for @deviceDetailGateway.
  ///
  /// In zh, this message translates to:
  /// **'最近网关'**
  String get deviceDetailGateway;

  /// No description provided for @deviceDetailSerial.
  ///
  /// In zh, this message translates to:
  /// **'序列号'**
  String get deviceDetailSerial;

  /// No description provided for @deviceDetailPlatform.
  ///
  /// In zh, this message translates to:
  /// **'平台设备ID'**
  String get deviceDetailPlatform;

  /// No description provided for @deviceDetailEui.
  ///
  /// In zh, this message translates to:
  /// **'DevEUI'**
  String get deviceDetailEui;

  /// No description provided for @deviceDetailAntiTamper.
  ///
  /// In zh, this message translates to:
  /// **'防拆卸'**
  String get deviceDetailAntiTamper;

  /// No description provided for @deviceDetailNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get deviceDetailNormal;

  /// No description provided for @deviceDetailTriggered.
  ///
  /// In zh, this message translates to:
  /// **'已触发'**
  String get deviceDetailTriggered;

  /// No description provided for @deviceDetailNone.
  ///
  /// In zh, this message translates to:
  /// **'未绑定'**
  String get deviceDetailNone;

  /// No description provided for @deviceTypeRumenCapsule.
  ///
  /// In zh, this message translates to:
  /// **'瘤胃胶囊'**
  String get deviceTypeRumenCapsule;

  /// No description provided for @deviceTypeEarTag.
  ///
  /// In zh, this message translates to:
  /// **'耳标'**
  String get deviceTypeEarTag;

  /// No description provided for @subscriptionTierBasic.
  ///
  /// In zh, this message translates to:
  /// **'基础版'**
  String get subscriptionTierBasic;

  /// No description provided for @subscriptionTierStandard.
  ///
  /// In zh, this message translates to:
  /// **'标准版'**
  String get subscriptionTierStandard;

  /// No description provided for @subscriptionTierStandardPlus.
  ///
  /// In zh, this message translates to:
  /// **'标准版+'**
  String get subscriptionTierStandardPlus;

  /// No description provided for @subscriptionTierPremium.
  ///
  /// In zh, this message translates to:
  /// **'高级版'**
  String get subscriptionTierPremium;

  /// No description provided for @subscriptionTierEnterprise.
  ///
  /// In zh, this message translates to:
  /// **'企业版'**
  String get subscriptionTierEnterprise;

  /// No description provided for @commonLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'加载失败'**
  String get commonLoadFailed;

  /// No description provided for @networkErrorTimeout.
  ///
  /// In zh, this message translates to:
  /// **'连接服务器超时，请检查网络，或关闭 VPN、代理后重试'**
  String get networkErrorTimeout;

  /// No description provided for @networkErrorOffline.
  ///
  /// In zh, this message translates to:
  /// **'网络连接不可用，请检查网络设置'**
  String get networkErrorOffline;

  /// No description provided for @networkErrorRefused.
  ///
  /// In zh, this message translates to:
  /// **'无法连接到服务器，请确认服务地址后重试'**
  String get networkErrorRefused;

  /// No description provided for @networkErrorTls.
  ///
  /// In zh, this message translates to:
  /// **'安全连接校验失败，请检查网络环境或联系管理员'**
  String get networkErrorTls;

  /// No description provided for @networkErrorGeneric.
  ///
  /// In zh, this message translates to:
  /// **'连接服务器失败，请检查网络后重试'**
  String get networkErrorGeneric;

  /// No description provided for @commonOperationFailed.
  ///
  /// In zh, this message translates to:
  /// **'操作失败，请稍后重试或联系管理员。'**
  String get commonOperationFailed;

  /// No description provided for @resourceNotFoundTitle.
  ///
  /// In zh, this message translates to:
  /// **'该记录不在当前牧场或已被删除'**
  String get resourceNotFoundTitle;

  /// No description provided for @resourceNotFoundDescription.
  ///
  /// In zh, this message translates to:
  /// **'可切换到该记录所在的牧场后再试'**
  String get resourceNotFoundDescription;

  /// No description provided for @resourceNotFoundBack.
  ///
  /// In zh, this message translates to:
  /// **'返回牧场'**
  String get resourceNotFoundBack;

  /// No description provided for @commonDeleteFailed.
  ///
  /// In zh, this message translates to:
  /// **'删除失败: {error}'**
  String commonDeleteFailed(String error);

  /// No description provided for @commonConfirmDelete.
  ///
  /// In zh, this message translates to:
  /// **'确认删除'**
  String get commonConfirmDelete;

  /// No description provided for @commonConfirmLogout.
  ///
  /// In zh, this message translates to:
  /// **'确认退出'**
  String get commonConfirmLogout;

  /// No description provided for @commonConfirmLogoutMessage.
  ///
  /// In zh, this message translates to:
  /// **'确定要退出登录吗？'**
  String get commonConfirmLogoutMessage;

  /// No description provided for @ranchFenceList.
  ///
  /// In zh, this message translates to:
  /// **'围栏列表'**
  String get ranchFenceList;

  /// No description provided for @ranchNewFence.
  ///
  /// In zh, this message translates to:
  /// **'新建围栏'**
  String get ranchNewFence;

  /// No description provided for @ranchNoFence.
  ///
  /// In zh, this message translates to:
  /// **'暂无围栏'**
  String get ranchNoFence;

  /// No description provided for @ranchCollapseFenceList.
  ///
  /// In zh, this message translates to:
  /// **'收起围栏列表'**
  String get ranchCollapseFenceList;

  /// No description provided for @ranchEditBoundary.
  ///
  /// In zh, this message translates to:
  /// **'编辑边界'**
  String get ranchEditBoundary;

  /// No description provided for @ranchFenceDeleted.
  ///
  /// In zh, this message translates to:
  /// **'已删除「{name}」'**
  String ranchFenceDeleted(String name);

  /// No description provided for @fenceDeleteAlertsPrompt.
  ///
  /// In zh, this message translates to:
  /// **'该围栏的历史告警如何处理？'**
  String get fenceDeleteAlertsPrompt;

  /// No description provided for @fenceDeleteKeepAlerts.
  ///
  /// In zh, this message translates to:
  /// **'保留告警记录（仅解除关联）'**
  String get fenceDeleteKeepAlerts;

  /// No description provided for @fenceDeleteWithAlerts.
  ///
  /// In zh, this message translates to:
  /// **'连同历史告警一起删除'**
  String get fenceDeleteWithAlerts;

  /// No description provided for @ranchFenceDeletedWithAlerts.
  ///
  /// In zh, this message translates to:
  /// **'已删除围栏「{name}」及 {count} 条历史告警'**
  String ranchFenceDeletedWithAlerts(String name, int count);

  /// No description provided for @fenceDeleteValidationWarning.
  ///
  /// In zh, this message translates to:
  /// **'该围栏关联的进行中验证会话将被自动中止，历史记录保留。'**
  String get fenceDeleteValidationWarning;

  /// No description provided for @ranchFenceDeletedWithSessions.
  ///
  /// In zh, this message translates to:
  /// **'已删除围栏「{name}」，并中止 {count} 个验证会话（历史已保留）'**
  String ranchFenceDeletedWithSessions(String name, int count);

  /// No description provided for @ranchConfirmDeleteFence.
  ///
  /// In zh, this message translates to:
  /// **'确认删除「{name}」？删除后无法恢复。'**
  String ranchConfirmDeleteFence(String name);

  /// No description provided for @ranchFenceActive.
  ///
  /// In zh, this message translates to:
  /// **'启用'**
  String get ranchFenceActive;

  /// No description provided for @ranchFenceInactive.
  ///
  /// In zh, this message translates to:
  /// **'已停用'**
  String get ranchFenceInactive;

  /// No description provided for @ranchLivestockCountHead.
  ///
  /// In zh, this message translates to:
  /// **'{count}头'**
  String ranchLivestockCountHead(String count);

  /// No description provided for @commonNotApplicable.
  ///
  /// In zh, this message translates to:
  /// **'暂无'**
  String get commonNotApplicable;

  /// No description provided for @ranchPeekInFence.
  ///
  /// In zh, this message translates to:
  /// **'归栏 {percent}%'**
  String ranchPeekInFence(String percent);

  /// No description provided for @ranchPeekHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康 {percent}%'**
  String ranchPeekHealth(String percent);

  /// No description provided for @ranchPeekAlertCount.
  ///
  /// In zh, this message translates to:
  /// **'{count}条告警'**
  String ranchPeekAlertCount(String count);

  /// No description provided for @ranchSectionFenceAlerts.
  ///
  /// In zh, this message translates to:
  /// **'围栏告警'**
  String get ranchSectionFenceAlerts;

  /// No description provided for @ranchSectionFenceNormal.
  ///
  /// In zh, this message translates to:
  /// **'围栏正常'**
  String get ranchSectionFenceNormal;

  /// No description provided for @ranchSectionHealthAlerts.
  ///
  /// In zh, this message translates to:
  /// **'健康告警'**
  String get ranchSectionHealthAlerts;

  /// No description provided for @ranchSectionLivestockHealthy.
  ///
  /// In zh, this message translates to:
  /// **'牲畜健康'**
  String get ranchSectionLivestockHealthy;

  /// No description provided for @ranchSectionFenceAlertDetail.
  ///
  /// In zh, this message translates to:
  /// **'围栏告警详情'**
  String get ranchSectionFenceAlertDetail;

  /// No description provided for @ranchSectionHealthAlertDetail.
  ///
  /// In zh, this message translates to:
  /// **'健康告警详情'**
  String get ranchSectionHealthAlertDetail;

  /// No description provided for @ranchCapabilityFenceNote.
  ///
  /// In zh, this message translates to:
  /// **'系统能检测围栏越界，定位精度取决于GPS信号'**
  String get ranchCapabilityFenceNote;

  /// No description provided for @ranchCapabilityHealthNote.
  ///
  /// In zh, this message translates to:
  /// **'系统能通知你健康异常，需线下排查确认'**
  String get ranchCapabilityHealthNote;

  /// No description provided for @ranchAlertTypeFenceBreach.
  ///
  /// In zh, this message translates to:
  /// **'越界'**
  String get ranchAlertTypeFenceBreach;

  /// No description provided for @ranchAlertTypeFenceApproach.
  ///
  /// In zh, this message translates to:
  /// **'接近围栏'**
  String get ranchAlertTypeFenceApproach;

  /// No description provided for @ranchAlertTypeZoneApproach.
  ///
  /// In zh, this message translates to:
  /// **'接近区域'**
  String get ranchAlertTypeZoneApproach;

  /// No description provided for @ranchAlertTypeFever.
  ///
  /// In zh, this message translates to:
  /// **'发热'**
  String get ranchAlertTypeFever;

  /// No description provided for @ranchAlertTypeDigestive.
  ///
  /// In zh, this message translates to:
  /// **'消化异常'**
  String get ranchAlertTypeDigestive;

  /// No description provided for @ranchAlertTypeEstrus.
  ///
  /// In zh, this message translates to:
  /// **'发情'**
  String get ranchAlertTypeEstrus;

  /// No description provided for @ranchAlertTypeEpidemic.
  ///
  /// In zh, this message translates to:
  /// **'疫病'**
  String get ranchAlertTypeEpidemic;

  /// No description provided for @ranchAlertTypeCalving.
  ///
  /// In zh, this message translates to:
  /// **'临产'**
  String get ranchAlertTypeCalving;

  /// No description provided for @ranchAlertTypeShortApproach.
  ///
  /// In zh, this message translates to:
  /// **'接近'**
  String get ranchAlertTypeShortApproach;

  /// No description provided for @ranchAlertTypeShortZone.
  ///
  /// In zh, this message translates to:
  /// **'区域'**
  String get ranchAlertTypeShortZone;

  /// No description provided for @ranchAlertTypeShortDigestive.
  ///
  /// In zh, this message translates to:
  /// **'消化'**
  String get ranchAlertTypeShortDigestive;

  /// No description provided for @ranchAlertTypeEstrusHighScore.
  ///
  /// In zh, this message translates to:
  /// **'发情高分'**
  String get ranchAlertTypeEstrusHighScore;

  /// No description provided for @ranchAlertTypeEpidemicRisk.
  ///
  /// In zh, this message translates to:
  /// **'疫病风险'**
  String get ranchAlertTypeEpidemicRisk;

  /// No description provided for @ranchHealthStatusCritical.
  ///
  /// In zh, this message translates to:
  /// **'严重'**
  String get ranchHealthStatusCritical;

  /// No description provided for @ranchHealthStatusWarning.
  ///
  /// In zh, this message translates to:
  /// **'预警'**
  String get ranchHealthStatusWarning;

  /// No description provided for @ranchHealthStatusNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get ranchHealthStatusNormal;

  /// No description provided for @ranchAlertStatusActive.
  ///
  /// In zh, this message translates to:
  /// **'活跃'**
  String get ranchAlertStatusActive;

  /// No description provided for @ranchAlertStatusDismissed.
  ///
  /// In zh, this message translates to:
  /// **'已忽略'**
  String get ranchAlertStatusDismissed;

  /// No description provided for @ranchAlertStatusAutoResolved.
  ///
  /// In zh, this message translates to:
  /// **'已自动解除'**
  String get ranchAlertStatusAutoResolved;

  /// No description provided for @ranchAlertStatusHandled.
  ///
  /// In zh, this message translates to:
  /// **'已处理'**
  String get ranchAlertStatusHandled;

  /// No description provided for @ranchAlertStatusArchived.
  ///
  /// In zh, this message translates to:
  /// **'已归档'**
  String get ranchAlertStatusArchived;

  /// No description provided for @ranchTimeMinutesAgo.
  ///
  /// In zh, this message translates to:
  /// **'{minutes}分钟前'**
  String ranchTimeMinutesAgo(int minutes);

  /// No description provided for @ranchTimeHoursAgo.
  ///
  /// In zh, this message translates to:
  /// **'{hours}小时前'**
  String ranchTimeHoursAgo(int hours);

  /// No description provided for @ranchTimeDaysAgo.
  ///
  /// In zh, this message translates to:
  /// **'{days}天前'**
  String ranchTimeDaysAgo(int days);

  /// No description provided for @ranchTimeUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知'**
  String get ranchTimeUnknown;

  /// No description provided for @ranchFieldStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get ranchFieldStatus;

  /// No description provided for @ranchFieldPrimaryAlert.
  ///
  /// In zh, this message translates to:
  /// **'主要异常'**
  String get ranchFieldPrimaryAlert;

  /// No description provided for @ranchFieldLocation.
  ///
  /// In zh, this message translates to:
  /// **'位置'**
  String get ranchFieldLocation;

  /// No description provided for @ranchFieldType.
  ///
  /// In zh, this message translates to:
  /// **'类型'**
  String get ranchFieldType;

  /// No description provided for @ranchFieldDistanceToFence.
  ///
  /// In zh, this message translates to:
  /// **'距围栏'**
  String get ranchFieldDistanceToFence;

  /// No description provided for @ranchFieldDirection.
  ///
  /// In zh, this message translates to:
  /// **'方向'**
  String get ranchFieldDirection;

  /// No description provided for @ranchFieldOccurredTime.
  ///
  /// In zh, this message translates to:
  /// **'发生时间'**
  String get ranchFieldOccurredTime;

  /// No description provided for @ranchFieldTime.
  ///
  /// In zh, this message translates to:
  /// **'时间'**
  String get ranchFieldTime;

  /// No description provided for @ranchFieldAbnormalType.
  ///
  /// In zh, this message translates to:
  /// **'异常类型'**
  String get ranchFieldAbnormalType;

  /// No description provided for @ranchActionDismiss.
  ///
  /// In zh, this message translates to:
  /// **'忽略'**
  String get ranchActionDismiss;

  /// No description provided for @ranchFenceBreachCount.
  ///
  /// In zh, this message translates to:
  /// **'越界 {count} 头'**
  String ranchFenceBreachCount(String count);

  /// No description provided for @ranchFenceApproachCount.
  ///
  /// In zh, this message translates to:
  /// **'接近 {count} 头'**
  String ranchFenceApproachCount(String count);

  /// No description provided for @ranchAutoResolvedCount.
  ///
  /// In zh, this message translates to:
  /// **'已自动解除 ({count})'**
  String ranchAutoResolvedCount(String count);

  /// No description provided for @dashboardNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无看板数据'**
  String get dashboardNoData;

  /// No description provided for @dashboardTodayOverview.
  ///
  /// In zh, this message translates to:
  /// **'今日牧场概览'**
  String get dashboardTodayOverview;

  /// No description provided for @dashboardFarmOverview.
  ///
  /// In zh, this message translates to:
  /// **'牧场概览'**
  String get dashboardFarmOverview;

  /// No description provided for @dashboardNoFarm.
  ///
  /// In zh, this message translates to:
  /// **'您还没有牧场'**
  String get dashboardNoFarm;

  /// No description provided for @dashboardCreateFirstFarmDesc.
  ///
  /// In zh, this message translates to:
  /// **'创建您的第一个牧场，开始管理牲畜'**
  String get dashboardCreateFirstFarmDesc;

  /// No description provided for @dashboardCreateFirstFarm.
  ///
  /// In zh, this message translates to:
  /// **'创建第一个牧场'**
  String get dashboardCreateFirstFarm;

  /// No description provided for @dashboardMetricLivestockTotal.
  ///
  /// In zh, this message translates to:
  /// **'牲畜总数'**
  String get dashboardMetricLivestockTotal;

  /// No description provided for @dashboardMetricOnlineDevices.
  ///
  /// In zh, this message translates to:
  /// **'在线设备'**
  String get dashboardMetricOnlineDevices;

  /// No description provided for @dashboardMetricActiveAlerts.
  ///
  /// In zh, this message translates to:
  /// **'活跃告警'**
  String get dashboardMetricActiveAlerts;

  /// No description provided for @dashboardMetricFenceCount.
  ///
  /// In zh, this message translates to:
  /// **'围栏数'**
  String get dashboardMetricFenceCount;

  /// No description provided for @dashboardMetricHealthy.
  ///
  /// In zh, this message translates to:
  /// **'健康'**
  String get dashboardMetricHealthy;

  /// No description provided for @dashboardMetricWatch.
  ///
  /// In zh, this message translates to:
  /// **'关注'**
  String get dashboardMetricWatch;

  /// No description provided for @dashboardMetricCritical.
  ///
  /// In zh, this message translates to:
  /// **'异常'**
  String get dashboardMetricCritical;

  /// No description provided for @twinRealtimeOverview.
  ///
  /// In zh, this message translates to:
  /// **'牧场实时概览'**
  String get twinRealtimeOverview;

  /// No description provided for @twinHealthScenarios.
  ///
  /// In zh, this message translates to:
  /// **'健康场景'**
  String get twinHealthScenarios;

  /// No description provided for @twinPendingTasks.
  ///
  /// In zh, this message translates to:
  /// **'待处理任务'**
  String get twinPendingTasks;

  /// No description provided for @mineAccountNormal.
  ///
  /// In zh, this message translates to:
  /// **'账户正常'**
  String get mineAccountNormal;

  /// No description provided for @mineAccountDisabled.
  ///
  /// In zh, this message translates to:
  /// **'账户已停用'**
  String get mineAccountDisabled;

  /// No description provided for @mineEditProfile.
  ///
  /// In zh, this message translates to:
  /// **'编辑资料'**
  String get mineEditProfile;

  /// No description provided for @mineProfileName.
  ///
  /// In zh, this message translates to:
  /// **'姓名：{name}'**
  String mineProfileName(String name);

  /// No description provided for @mineProfilePhone.
  ///
  /// In zh, this message translates to:
  /// **'手机号：{phone}'**
  String mineProfilePhone(String phone);

  /// No description provided for @mineProfileRole.
  ///
  /// In zh, this message translates to:
  /// **'角色：{role}'**
  String mineProfileRole(String role);

  /// No description provided for @mineProfileAccount.
  ///
  /// In zh, this message translates to:
  /// **'账号：{account}'**
  String mineProfileAccount(String account);

  /// No description provided for @mineProfileEmail.
  ///
  /// In zh, this message translates to:
  /// **'邮箱：{email}'**
  String mineProfileEmail(String email);

  /// No description provided for @mineEditFieldName.
  ///
  /// In zh, this message translates to:
  /// **'用户名'**
  String get mineEditFieldName;

  /// No description provided for @mineEditFieldAccount.
  ///
  /// In zh, this message translates to:
  /// **'用户账号'**
  String get mineEditFieldAccount;

  /// No description provided for @mineEditHintAccount.
  ///
  /// In zh, this message translates to:
  /// **'登录用；修改需验证密码'**
  String get mineEditHintAccount;

  /// No description provided for @mineEditFieldPhone.
  ///
  /// In zh, this message translates to:
  /// **'手机号'**
  String get mineEditFieldPhone;

  /// No description provided for @mineEditHintPhone.
  ///
  /// In zh, this message translates to:
  /// **'修改需验证密码'**
  String get mineEditHintPhone;

  /// No description provided for @mineEditFieldEmail.
  ///
  /// In zh, this message translates to:
  /// **'邮箱'**
  String get mineEditFieldEmail;

  /// No description provided for @mineEditHintEmail.
  ///
  /// In zh, this message translates to:
  /// **'修改需验证密码'**
  String get mineEditHintEmail;

  /// No description provided for @mineEditFieldCurrentPassword.
  ///
  /// In zh, this message translates to:
  /// **'当前密码'**
  String get mineEditFieldCurrentPassword;

  /// No description provided for @mineEditHintCurrentPassword.
  ///
  /// In zh, this message translates to:
  /// **'修改登录方式时必填'**
  String get mineEditHintCurrentPassword;

  /// No description provided for @mineProfileUpdated.
  ///
  /// In zh, this message translates to:
  /// **'资料已更新'**
  String get mineProfileUpdated;

  /// No description provided for @minePersonalDevices.
  ///
  /// In zh, this message translates to:
  /// **'个人设备与工具'**
  String get minePersonalDevices;

  /// No description provided for @mineDeviceManagementDesc.
  ///
  /// In zh, this message translates to:
  /// **'查看和管理绑定的 IoT 设备'**
  String get mineDeviceManagementDesc;

  /// No description provided for @mineOfflineMapDesc.
  ///
  /// In zh, this message translates to:
  /// **'下载和管理离线瓦片数据'**
  String get mineOfflineMapDesc;

  /// No description provided for @mineHelpSupportDesc.
  ///
  /// In zh, this message translates to:
  /// **'查看设备绑定、帮助文档与联系客服入口'**
  String get mineHelpSupportDesc;

  /// No description provided for @mineHelpSupportComingSoon.
  ///
  /// In zh, this message translates to:
  /// **'帮助与支持页面开发中...'**
  String get mineHelpSupportComingSoon;

  /// No description provided for @helpSupportGuideTitle.
  ///
  /// In zh, this message translates to:
  /// **'操作说明'**
  String get helpSupportGuideTitle;

  /// No description provided for @helpSupportGuideBindTitle.
  ///
  /// In zh, this message translates to:
  /// **'绑定设备'**
  String get helpSupportGuideBindTitle;

  /// No description provided for @helpSupportGuideBindSteps.
  ///
  /// In zh, this message translates to:
  /// **'打开“我的 → 设备管理”，点右上角“+”添加设备\n扫描设备二维码自动读取 EUI，或手动输入\n在牲畜详情页选择牲畜完成绑定\n设备上线后，定位与传感数据自动上报'**
  String get helpSupportGuideBindSteps;

  /// No description provided for @helpSupportGuideOfflineTitle.
  ///
  /// In zh, this message translates to:
  /// **'下载离线地图'**
  String get helpSupportGuideOfflineTitle;

  /// No description provided for @helpSupportGuideOfflineSteps.
  ///
  /// In zh, this message translates to:
  /// **'打开“我的 → 离线地图管理”\n在可用区域列表点“下载”\n等待进度完成，区域进入“已下载”\n弱网或无网络时，地图自动使用本地瓦片'**
  String get helpSupportGuideOfflineSteps;

  /// No description provided for @helpSupportGuideAlertTitle.
  ///
  /// In zh, this message translates to:
  /// **'查看告警'**
  String get helpSupportGuideAlertTitle;

  /// No description provided for @helpSupportGuideAlertSteps.
  ///
  /// In zh, this message translates to:
  /// **'在牧场页点击“告警”进入告警中心\n用顶部筛选按类型查看（低电量/设备拆卸等）\n点告警卡片查看详情\n处理完成后标记已读'**
  String get helpSupportGuideAlertSteps;

  /// No description provided for @helpSupportGuideHealthTitle.
  ///
  /// In zh, this message translates to:
  /// **'查看牲畜健康'**
  String get helpSupportGuideHealthTitle;

  /// No description provided for @helpSupportGuideHealthSteps.
  ///
  /// In zh, this message translates to:
  /// **'牧场地图上牲畜标记颜色即健康状态\n点标记查看牲畜概览\n进详情查看体温、瘤胃与活动曲线\n指标异常会自动生成健康告警'**
  String get helpSupportGuideHealthSteps;

  /// No description provided for @helpSupportFaqTitle.
  ///
  /// In zh, this message translates to:
  /// **'常见问题'**
  String get helpSupportFaqTitle;

  /// No description provided for @helpSupportFaqBindQ.
  ///
  /// In zh, this message translates to:
  /// **'如何绑定设备？'**
  String get helpSupportFaqBindQ;

  /// No description provided for @helpSupportFaqBindA.
  ///
  /// In zh, this message translates to:
  /// **'在“设备管理”中添加设备并扫码读取 EUI，或在牲畜详情页为牲畜绑定已登记的设备。绑定后设备数据会自动关联到该牲畜。'**
  String get helpSupportFaqBindA;

  /// No description provided for @helpSupportFaqOfflineQ.
  ///
  /// In zh, this message translates to:
  /// **'离线地图如何使用？'**
  String get helpSupportFaqOfflineQ;

  /// No description provided for @helpSupportFaqOfflineA.
  ///
  /// In zh, this message translates to:
  /// **'在“离线地图管理”中下载牧场所在区域的地图包；弱网或无网络时，地图会自动使用已下载的本地瓦片。'**
  String get helpSupportFaqOfflineA;

  /// No description provided for @helpSupportFaqAlertQ.
  ///
  /// In zh, this message translates to:
  /// **'告警在哪里查看？'**
  String get helpSupportFaqAlertQ;

  /// No description provided for @helpSupportFaqAlertA.
  ///
  /// In zh, this message translates to:
  /// **'在牧场页点击“告警”进入告警中心，包含围栏越界、设备与健康告警，列表每 30 秒自动刷新。'**
  String get helpSupportFaqAlertA;

  /// No description provided for @helpSupportFaqDataQ.
  ///
  /// In zh, this message translates to:
  /// **'数据多久更新一次？'**
  String get helpSupportFaqDataQ;

  /// No description provided for @helpSupportFaqDataA.
  ///
  /// In zh, this message translates to:
  /// **'定位与传感器数据按设备上报周期入库，各页面数据会定时自动刷新。'**
  String get helpSupportFaqDataA;

  /// No description provided for @helpSupportFaqHealthQ.
  ///
  /// In zh, this message translates to:
  /// **'牲畜健康状态怎么看？'**
  String get helpSupportFaqHealthQ;

  /// No description provided for @helpSupportFaqHealthA.
  ///
  /// In zh, this message translates to:
  /// **'健康状态基于体温、瘤胃运动与活动量等指标综合评估，异常会生成健康告警并在地图上标色。'**
  String get helpSupportFaqHealthA;

  /// No description provided for @helpSupportContactTitle.
  ///
  /// In zh, this message translates to:
  /// **'联系我们'**
  String get helpSupportContactTitle;

  /// No description provided for @helpSupportContactDesc.
  ///
  /// In zh, this message translates to:
  /// **'企业客户请联系您的客户经理或部署运维团队获取支持；反馈问题时请附上账号手机号与所在牧场名称。'**
  String get helpSupportContactDesc;

  /// No description provided for @mineBusinessManagement.
  ///
  /// In zh, this message translates to:
  /// **'业务管理'**
  String get mineBusinessManagement;

  /// No description provided for @mineSubscriptionManagementDesc.
  ///
  /// In zh, this message translates to:
  /// **'查看和升级订阅套餐'**
  String get mineSubscriptionManagementDesc;

  /// No description provided for @mineRevenueBoardDesc.
  ///
  /// In zh, this message translates to:
  /// **'查看各周期分润对账数据'**
  String get mineRevenueBoardDesc;

  /// No description provided for @mineSubscriptionServiceDesc.
  ///
  /// In zh, this message translates to:
  /// **'管理订阅套餐和业务服务'**
  String get mineSubscriptionServiceDesc;

  /// No description provided for @mineAdvancedManagement.
  ///
  /// In zh, this message translates to:
  /// **'高级管理'**
  String get mineAdvancedManagement;

  /// No description provided for @mineWorkerManagementDesc.
  ///
  /// In zh, this message translates to:
  /// **'查看和移除当前牧场牧工'**
  String get mineWorkerManagementDesc;

  /// No description provided for @mineApiAuthManagementDesc.
  ///
  /// In zh, this message translates to:
  /// **'管理 API Key 和第三方访问授权'**
  String get mineApiAuthManagementDesc;

  /// No description provided for @mineDevicesTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备管理'**
  String get mineDevicesTitle;

  /// No description provided for @mineOfflineMapTitle.
  ///
  /// In zh, this message translates to:
  /// **'离线地图管理'**
  String get mineOfflineMapTitle;

  /// No description provided for @mineHelpSupportTitle.
  ///
  /// In zh, this message translates to:
  /// **'帮助与支持'**
  String get mineHelpSupportTitle;

  /// No description provided for @mineSubscriptionTitle.
  ///
  /// In zh, this message translates to:
  /// **'订阅管理'**
  String get mineSubscriptionTitle;

  /// No description provided for @mineRevenueBoardTitle.
  ///
  /// In zh, this message translates to:
  /// **'对账看板'**
  String get mineRevenueBoardTitle;

  /// No description provided for @mineSubscriptionServiceTitle.
  ///
  /// In zh, this message translates to:
  /// **'订阅服务管理'**
  String get mineSubscriptionServiceTitle;

  /// No description provided for @mineWorkerTitle.
  ///
  /// In zh, this message translates to:
  /// **'牧工管理'**
  String get mineWorkerTitle;

  /// No description provided for @mineApiAuthTitle.
  ///
  /// In zh, this message translates to:
  /// **'API授权管理'**
  String get mineApiAuthTitle;

  /// No description provided for @commonLogoutButton.
  ///
  /// In zh, this message translates to:
  /// **'退出'**
  String get commonLogoutButton;

  /// No description provided for @statsAnalysis.
  ///
  /// In zh, this message translates to:
  /// **'统计分析'**
  String get statsAnalysis;

  /// No description provided for @statsTemperatureTrend.
  ///
  /// In zh, this message translates to:
  /// **'体温趋势 (7日)'**
  String get statsTemperatureTrend;

  /// No description provided for @statsHealthRateTrend.
  ///
  /// In zh, this message translates to:
  /// **'健康率趋势 (7日)'**
  String get statsHealthRateTrend;

  /// No description provided for @statsAlertTrend.
  ///
  /// In zh, this message translates to:
  /// **'告警趋势 (7日)'**
  String get statsAlertTrend;

  /// No description provided for @statsLivestock.
  ///
  /// In zh, this message translates to:
  /// **'牲畜'**
  String get statsLivestock;

  /// No description provided for @statsHealthRate.
  ///
  /// In zh, this message translates to:
  /// **'健康率'**
  String get statsHealthRate;

  /// No description provided for @statsAlerts.
  ///
  /// In zh, this message translates to:
  /// **'告警'**
  String get statsAlerts;

  /// No description provided for @statsCritical.
  ///
  /// In zh, this message translates to:
  /// **'严重'**
  String get statsCritical;

  /// No description provided for @statsAvgTemp.
  ///
  /// In zh, this message translates to:
  /// **'均温'**
  String get statsAvgTemp;

  /// No description provided for @statsMotility.
  ///
  /// In zh, this message translates to:
  /// **'蠕动'**
  String get statsMotility;

  /// No description provided for @statsHealthDistribution.
  ///
  /// In zh, this message translates to:
  /// **'健康分布'**
  String get statsHealthDistribution;

  /// No description provided for @fencePleaseSelectFarm.
  ///
  /// In zh, this message translates to:
  /// **'请先选择一个牧场'**
  String get fencePleaseSelectFarm;

  /// No description provided for @alertsNoAlerts.
  ///
  /// In zh, this message translates to:
  /// **'暂无告警'**
  String get alertsNoAlerts;

  /// No description provided for @alertsNoAlertsDesc.
  ///
  /// In zh, this message translates to:
  /// **'当前没有触发中的 P0 告警。'**
  String get alertsNoAlertsDesc;

  /// No description provided for @alertsConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认'**
  String get alertsConfirm;

  /// No description provided for @alertsHandle.
  ///
  /// In zh, this message translates to:
  /// **'处理'**
  String get alertsHandle;

  /// No description provided for @alertsArchive.
  ///
  /// In zh, this message translates to:
  /// **'归档'**
  String get alertsArchive;

  /// No description provided for @alertsBatchHandle.
  ///
  /// In zh, this message translates to:
  /// **'批量处理'**
  String get alertsBatchHandle;

  /// No description provided for @alertsBatchDemo.
  ///
  /// In zh, this message translates to:
  /// **'演示：批量处理待接入'**
  String get alertsBatchDemo;

  /// No description provided for @livestockDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'牲畜详情'**
  String get livestockDetailTitle;

  /// No description provided for @livestockBindDevices.
  ///
  /// In zh, this message translates to:
  /// **'绑定设备'**
  String get livestockBindDevices;

  /// No description provided for @livestockHealthData.
  ///
  /// In zh, this message translates to:
  /// **'健康数据'**
  String get livestockHealthData;

  /// No description provided for @dataUpdatedAt.
  ///
  /// In zh, this message translates to:
  /// **'数据更新于 {time}'**
  String dataUpdatedAt(String time);

  /// No description provided for @dataRefreshedAt.
  ///
  /// In zh, this message translates to:
  /// **'刷新于 {time}'**
  String dataRefreshedAt(String time);

  /// No description provided for @latestDataAt.
  ///
  /// In zh, this message translates to:
  /// **'最新数据 {time}'**
  String latestDataAt(String time);

  /// No description provided for @livestockLocation.
  ///
  /// In zh, this message translates to:
  /// **'位置信息'**
  String get livestockLocation;

  /// No description provided for @livestockViewTrajectory.
  ///
  /// In zh, this message translates to:
  /// **'查看完整轨迹'**
  String get livestockViewTrajectory;

  /// No description provided for @feverWarningTitle.
  ///
  /// In zh, this message translates to:
  /// **'发热预警'**
  String get feverWarningTitle;

  /// No description provided for @feverNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无体温异常数据'**
  String get feverNoData;

  /// No description provided for @digestiveTitle.
  ///
  /// In zh, this message translates to:
  /// **'消化管理'**
  String get digestiveTitle;

  /// No description provided for @digestiveNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无消化异常数据'**
  String get digestiveNoData;

  /// No description provided for @digestiveItemSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'{breed}  蠕动 {frequency}次/分  ↓{dropPercent}%'**
  String digestiveItemSubtitle(
    String breed,
    String frequency,
    String dropPercent,
  );

  /// No description provided for @estrusTitle.
  ///
  /// In zh, this message translates to:
  /// **'发情识别'**
  String get estrusTitle;

  /// No description provided for @estrusNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无发情数据'**
  String get estrusNoData;

  /// No description provided for @estrusItemSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'{breed} {genderIcon} {stepInfo}'**
  String estrusItemSubtitle(String breed, String genderIcon, String stepInfo);

  /// No description provided for @epidemicTitle.
  ///
  /// In zh, this message translates to:
  /// **'疫病防控'**
  String get epidemicTitle;

  /// No description provided for @epidemicHerdHealth.
  ///
  /// In zh, this message translates to:
  /// **'群体健康指标'**
  String get epidemicHerdHealth;

  /// No description provided for @epidemicContactTracing.
  ///
  /// In zh, this message translates to:
  /// **'接触追踪'**
  String get epidemicContactTracing;

  /// No description provided for @epidemicRiskLevel.
  ///
  /// In zh, this message translates to:
  /// **'风险等级: {level}'**
  String epidemicRiskLevel(String level);

  /// No description provided for @epidemicAvgTemperature.
  ///
  /// In zh, this message translates to:
  /// **'平均体温'**
  String get epidemicAvgTemperature;

  /// No description provided for @epidemicAbnormalRate.
  ///
  /// In zh, this message translates to:
  /// **'异常率'**
  String get epidemicAbnormalRate;

  /// No description provided for @epidemicAbnormalCount.
  ///
  /// In zh, this message translates to:
  /// **'异常数'**
  String get epidemicAbnormalCount;

  /// No description provided for @feverDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'体温详情'**
  String get feverDetailTitle;

  /// No description provided for @feverDetailChartTitle.
  ///
  /// In zh, this message translates to:
  /// **'72小时温度曲线'**
  String get feverDetailChartTitle;

  /// No description provided for @digestiveDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'消化详情'**
  String get digestiveDetailTitle;

  /// No description provided for @digestiveDetailChartTitle.
  ///
  /// In zh, this message translates to:
  /// **'24小时蠕动曲线'**
  String get digestiveDetailChartTitle;

  /// No description provided for @digestiveCurrentFreq.
  ///
  /// In zh, this message translates to:
  /// **'当前频率'**
  String get digestiveCurrentFreq;

  /// No description provided for @digestiveBaselineFreq.
  ///
  /// In zh, this message translates to:
  /// **'基线频率'**
  String get digestiveBaselineFreq;

  /// No description provided for @digestiveStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get digestiveStatus;

  /// No description provided for @digestiveFreqUnit.
  ///
  /// In zh, this message translates to:
  /// **'次/分'**
  String get digestiveFreqUnit;

  /// No description provided for @digestiveLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'蠕动数据加载失败'**
  String get digestiveLoadFailed;

  /// No description provided for @digestiveNoRecords.
  ///
  /// In zh, this message translates to:
  /// **'暂无蠕动记录'**
  String get digestiveNoRecords;

  /// No description provided for @digestiveLegendActual.
  ///
  /// In zh, this message translates to:
  /// **'实测蠕动'**
  String get digestiveLegendActual;

  /// No description provided for @digestiveLegendBaseline.
  ///
  /// In zh, this message translates to:
  /// **'基线参考'**
  String get digestiveLegendBaseline;

  /// No description provided for @digestiveCapabilityNote.
  ///
  /// In zh, this message translates to:
  /// **'系统能通知你消化异常，需线下排查确认原因'**
  String get digestiveCapabilityNote;

  /// No description provided for @estrusDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'发情详情'**
  String get estrusDetailTitle;

  /// No description provided for @estrusDetailChartTitle.
  ///
  /// In zh, this message translates to:
  /// **'7天评分趋势'**
  String get estrusDetailChartTitle;

  /// No description provided for @devicesManagement.
  ///
  /// In zh, this message translates to:
  /// **'设备管理'**
  String get devicesManagement;

  /// No description provided for @deviceSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索设备编号或 EUI'**
  String get deviceSearchHint;

  /// No description provided for @deviceSearchResult.
  ///
  /// In zh, this message translates to:
  /// **'搜索结果：{total} 条'**
  String deviceSearchResult(Object total);

  /// No description provided for @deviceShowAll.
  ///
  /// In zh, this message translates to:
  /// **'查看全部'**
  String get deviceShowAll;

  /// No description provided for @devicePaginationInfo.
  ///
  /// In zh, this message translates to:
  /// **'第 {currentPage} / {totalPages} 页，共 {total} 条'**
  String devicePaginationInfo(
    Object currentPage,
    Object totalPages,
    Object total,
  );

  /// No description provided for @devicesAddDemo.
  ///
  /// In zh, this message translates to:
  /// **'演示：添加新设备待接入'**
  String get devicesAddDemo;

  /// No description provided for @devicesNoDevices.
  ///
  /// In zh, this message translates to:
  /// **'暂无设备'**
  String get devicesNoDevices;

  /// No description provided for @devicesUnbindDemo.
  ///
  /// In zh, this message translates to:
  /// **'演示：解绑 {name}'**
  String devicesUnbindDemo(String name);

  /// No description provided for @deviceUnbindConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确定要解绑设备 {name} 吗？解绑后该设备将不再关联牲畜。'**
  String deviceUnbindConfirm(String name);

  /// No description provided for @deviceUnbindSuccess.
  ///
  /// In zh, this message translates to:
  /// **'解绑成功：{name}'**
  String deviceUnbindSuccess(String name);

  /// No description provided for @deviceUnbindFailed.
  ///
  /// In zh, this message translates to:
  /// **'解绑失败: {error}'**
  String deviceUnbindFailed(String error);

  /// No description provided for @devicesViewLocationDemo.
  ///
  /// In zh, this message translates to:
  /// **'演示：查看 {name} 位置'**
  String devicesViewLocationDemo(String name);

  /// No description provided for @devicesInstallSuccess.
  ///
  /// In zh, this message translates to:
  /// **'安装成功：{name}'**
  String devicesInstallSuccess(String name);

  /// No description provided for @devicesInstallFailed.
  ///
  /// In zh, this message translates to:
  /// **'安装失败: {error}'**
  String devicesInstallFailed(String error);

  /// No description provided for @devicesInstallTo.
  ///
  /// In zh, this message translates to:
  /// **'安装到牲畜 — {name}'**
  String devicesInstallTo(String name);

  /// No description provided for @devicesNoMatchingLivestock.
  ///
  /// In zh, this message translates to:
  /// **'无匹配牲畜'**
  String get devicesNoMatchingLivestock;

  /// No description provided for @devicesOverview.
  ///
  /// In zh, this message translates to:
  /// **'设备概览'**
  String get devicesOverview;

  /// No description provided for @devicesStatTotal.
  ///
  /// In zh, this message translates to:
  /// **'总数'**
  String get devicesStatTotal;

  /// No description provided for @devicesSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索设备编号或 EUI'**
  String get devicesSearchHint;

  /// No description provided for @devicesNoMatching.
  ///
  /// In zh, this message translates to:
  /// **'未找到匹配的设备'**
  String get devicesNoMatching;

  /// No description provided for @adminAnalytics.
  ///
  /// In zh, this message translates to:
  /// **'用量分析'**
  String get adminAnalytics;

  /// No description provided for @adminAnalyticsDesc.
  ///
  /// In zh, this message translates to:
  /// **'API 调用量统计与趋势分析'**
  String get adminAnalyticsDesc;

  /// No description provided for @adminFeatureGates.
  ///
  /// In zh, this message translates to:
  /// **'功能门控'**
  String get adminFeatureGates;

  /// No description provided for @adminFeatureGatesDesc.
  ///
  /// In zh, this message translates to:
  /// **'管理各等级功能配额'**
  String get adminFeatureGatesDesc;

  /// No description provided for @adminAuditLog.
  ///
  /// In zh, this message translates to:
  /// **'审计日志'**
  String get adminAuditLog;

  /// No description provided for @adminAuditLogDesc.
  ///
  /// In zh, this message translates to:
  /// **'查看系统操作记录'**
  String get adminAuditLogDesc;

  /// No description provided for @adminTileManagement.
  ///
  /// In zh, this message translates to:
  /// **'瓦片管理'**
  String get adminTileManagement;

  /// No description provided for @adminTileManagementDesc.
  ///
  /// In zh, this message translates to:
  /// **'管理离线瓦片区域和任务'**
  String get adminTileManagementDesc;

  /// No description provided for @adminTitle.
  ///
  /// In zh, this message translates to:
  /// **'后台管理'**
  String get adminTitle;

  /// No description provided for @adminSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'管理控制台 - 业务数据与订阅概览'**
  String get adminSubtitle;

  /// No description provided for @fenceFormManualEntry.
  ///
  /// In zh, this message translates to:
  /// **'手动录入坐标'**
  String get fenceFormManualEntry;

  /// No description provided for @fenceTrackMode.
  ///
  /// In zh, this message translates to:
  /// **'轨迹采集'**
  String get fenceTrackMode;

  /// No description provided for @fenceTrackModeDesc.
  ///
  /// In zh, this message translates to:
  /// **'沿场地边缘走一圈，自动圈出围栏范围'**
  String get fenceTrackModeDesc;

  /// No description provided for @fenceTrackGuide.
  ///
  /// In zh, this message translates to:
  /// **'沿场地边缘走一圈，拐角和边线附近务必走到；中途走进场地内部无妨'**
  String get fenceTrackGuide;

  /// No description provided for @fenceTrackStart.
  ///
  /// In zh, this message translates to:
  /// **'开始采集'**
  String get fenceTrackStart;

  /// No description provided for @fenceTrackPause.
  ///
  /// In zh, this message translates to:
  /// **'暂停'**
  String get fenceTrackPause;

  /// No description provided for @fenceTrackResume.
  ///
  /// In zh, this message translates to:
  /// **'继续'**
  String get fenceTrackResume;

  /// No description provided for @fenceTrackFinish.
  ///
  /// In zh, this message translates to:
  /// **'完成采集'**
  String get fenceTrackFinish;

  /// No description provided for @fenceTrackDiscard.
  ///
  /// In zh, this message translates to:
  /// **'放弃轨迹'**
  String get fenceTrackDiscard;

  /// No description provided for @fenceTrackPointCount.
  ///
  /// In zh, this message translates to:
  /// **'已采 {count} 点'**
  String fenceTrackPointCount(int count);

  /// No description provided for @fenceTrackAccuracy.
  ///
  /// In zh, this message translates to:
  /// **'精度 ±{meters}m'**
  String fenceTrackAccuracy(int meters);

  /// No description provided for @fenceTrackPermissionDenied.
  ///
  /// In zh, this message translates to:
  /// **'需要定位权限才能采集轨迹'**
  String get fenceTrackPermissionDenied;

  /// No description provided for @fenceTrackServiceDisabled.
  ///
  /// In zh, this message translates to:
  /// **'请先开启系统定位服务'**
  String get fenceTrackServiceDisabled;

  /// No description provided for @fenceTrackOpenSettings.
  ///
  /// In zh, this message translates to:
  /// **'打开系统设置'**
  String get fenceTrackOpenSettings;

  /// No description provided for @fenceTrackKeepScreenOn.
  ///
  /// In zh, this message translates to:
  /// **'采集中请保持屏幕常亮'**
  String get fenceTrackKeepScreenOn;

  /// No description provided for @fenceTrackTooFewPoints.
  ///
  /// In zh, this message translates to:
  /// **'有效定位点不足，无法生成围栏'**
  String get fenceTrackTooFewPoints;

  /// No description provided for @fenceTrackDegenerate.
  ///
  /// In zh, this message translates to:
  /// **'定位点几乎在一条直线上，无法生成围栏范围'**
  String get fenceTrackDegenerate;

  /// No description provided for @fenceTrackMultiArea.
  ///
  /// In zh, this message translates to:
  /// **'检测到多片区域，已取最大一片'**
  String get fenceTrackMultiArea;

  /// No description provided for @fenceTrackConvexFallback.
  ///
  /// In zh, this message translates to:
  /// **'边缘点位较稀疏，已按最简外沿生成，建议修正顶点'**
  String get fenceTrackConvexFallback;

  /// No description provided for @fenceTrackOutliersRemoved.
  ///
  /// In zh, this message translates to:
  /// **'已剔除 {count} 个漂移点'**
  String fenceTrackOutliersRemoved(int count);

  /// No description provided for @fenceTrackVertices.
  ///
  /// In zh, this message translates to:
  /// **'围栏顶点：{count} 个'**
  String fenceTrackVertices(int count);

  /// No description provided for @fenceImportGpxTitle.
  ///
  /// In zh, this message translates to:
  /// **'导入 GPX 轨迹'**
  String get fenceImportGpxTitle;

  /// No description provided for @fenceImportGpxButton.
  ///
  /// In zh, this message translates to:
  /// **'导入 GPX'**
  String get fenceImportGpxButton;

  /// No description provided for @fenceImportStepUpload.
  ///
  /// In zh, this message translates to:
  /// **'上传'**
  String get fenceImportStepUpload;

  /// No description provided for @fenceImportStepPreview.
  ///
  /// In zh, this message translates to:
  /// **'预览'**
  String get fenceImportStepPreview;

  /// No description provided for @fenceImportStepResult.
  ///
  /// In zh, this message translates to:
  /// **'生成'**
  String get fenceImportStepResult;

  /// No description provided for @fenceImportPickFile.
  ///
  /// In zh, this message translates to:
  /// **'选择轨迹文件（GPX / XLSX）'**
  String get fenceImportPickFile;

  /// No description provided for @fenceImportFormatHint.
  ///
  /// In zh, this message translates to:
  /// **'支持 RTK 手簿轨迹检验线路 XLSX（A 列名称、H 列坐标）与外部工具导出的 GPX 轨迹（trkpt/rtept），坐标为 WGS-84'**
  String get fenceImportFormatHint;

  /// No description provided for @fenceImportGpxFailed.
  ///
  /// In zh, this message translates to:
  /// **'GPX 导入失败: {error}'**
  String fenceImportGpxFailed(String error);

  /// No description provided for @fenceImportRawPoints.
  ///
  /// In zh, this message translates to:
  /// **'原始点数'**
  String get fenceImportRawPoints;

  /// No description provided for @fenceImportCleanPoints.
  ///
  /// In zh, this message translates to:
  /// **'清洗后点数'**
  String get fenceImportCleanPoints;

  /// No description provided for @fenceImportRemovedDuplicates.
  ///
  /// In zh, this message translates to:
  /// **'合并重复点'**
  String get fenceImportRemovedDuplicates;

  /// No description provided for @fenceImportLength.
  ///
  /// In zh, this message translates to:
  /// **'轨迹全长'**
  String get fenceImportLength;

  /// No description provided for @fenceImportGenerate.
  ///
  /// In zh, this message translates to:
  /// **'生成围栏范围'**
  String get fenceImportGenerate;

  /// No description provided for @fenceImportApply.
  ///
  /// In zh, this message translates to:
  /// **'载入围栏'**
  String get fenceImportApply;

  /// No description provided for @fenceImportMethodConcave.
  ///
  /// In zh, this message translates to:
  /// **'外包络（贴合边线）'**
  String get fenceImportMethodConcave;

  /// No description provided for @fenceImportMethodConvex.
  ///
  /// In zh, this message translates to:
  /// **'最简外沿（建议修正顶点）'**
  String get fenceImportMethodConvex;

  /// No description provided for @fenceImportMeters.
  ///
  /// In zh, this message translates to:
  /// **'{length} m'**
  String fenceImportMeters(String length);

  /// No description provided for @fenceFormApply.
  ///
  /// In zh, this message translates to:
  /// **'应用'**
  String get fenceFormApply;

  /// No description provided for @fenceFormVersionConflict.
  ///
  /// In zh, this message translates to:
  /// **'版本冲突'**
  String get fenceFormVersionConflict;

  /// No description provided for @fenceFormVersionConflictDesc.
  ///
  /// In zh, this message translates to:
  /// **'该围栏已被其他操作修改，是否强制覆盖？'**
  String get fenceFormVersionConflictDesc;

  /// No description provided for @fenceFormForceUpdate.
  ///
  /// In zh, this message translates to:
  /// **'强制更新'**
  String get fenceFormForceUpdate;

  /// No description provided for @fenceFormForceUpdateFailed.
  ///
  /// In zh, this message translates to:
  /// **'强制更新失败: {error}'**
  String fenceFormForceUpdateFailed(String error);

  /// No description provided for @fenceFormSaveFailed.
  ///
  /// In zh, this message translates to:
  /// **'保存失败: {error}'**
  String fenceFormSaveFailed(String error);

  /// No description provided for @fenceFormRectangle.
  ///
  /// In zh, this message translates to:
  /// **'矩形'**
  String get fenceFormRectangle;

  /// No description provided for @fenceFormCircle.
  ///
  /// In zh, this message translates to:
  /// **'圆形'**
  String get fenceFormCircle;

  /// No description provided for @fenceFormPolygon.
  ///
  /// In zh, this message translates to:
  /// **'多边形'**
  String get fenceFormPolygon;

  /// No description provided for @fenceFormReset.
  ///
  /// In zh, this message translates to:
  /// **'重置'**
  String get fenceFormReset;

  /// No description provided for @fenceFormManualInput.
  ///
  /// In zh, this message translates to:
  /// **'手动录入'**
  String get fenceFormManualInput;

  /// No description provided for @fenceFormEnableAlarm.
  ///
  /// In zh, this message translates to:
  /// **'启用告警'**
  String get fenceFormEnableAlarm;

  /// No description provided for @fenceFormEnableStatus.
  ///
  /// In zh, this message translates to:
  /// **'启用状态'**
  String get fenceFormEnableStatus;

  /// No description provided for @fenceFormSaveFence.
  ///
  /// In zh, this message translates to:
  /// **'保存围栏'**
  String get fenceFormSaveFence;

  /// No description provided for @b2bRevenueTitle.
  ///
  /// In zh, this message translates to:
  /// **'对账'**
  String get b2bRevenueTitle;

  /// No description provided for @b2bRevenueNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无对账数据，系统将在每月1日自动生成结算周期'**
  String get b2bRevenueNoData;

  /// No description provided for @b2bContractTitle.
  ///
  /// In zh, this message translates to:
  /// **'合同信息'**
  String get b2bContractTitle;

  /// No description provided for @b2bContractTerms.
  ///
  /// In zh, this message translates to:
  /// **'合同条款'**
  String get b2bContractTerms;

  /// No description provided for @b2bContractServiceStatus.
  ///
  /// In zh, this message translates to:
  /// **'订阅服务状态'**
  String get b2bContractServiceStatus;

  /// No description provided for @b2bContractRenew.
  ///
  /// In zh, this message translates to:
  /// **'联系续签'**
  String get b2bContractRenew;

  /// No description provided for @b2bDashboardTitle.
  ///
  /// In zh, this message translates to:
  /// **'运营概览'**
  String get b2bDashboardTitle;

  /// No description provided for @b2bDashboardMonthlyRevenue.
  ///
  /// In zh, this message translates to:
  /// **'本月营收'**
  String get b2bDashboardMonthlyRevenue;

  /// No description provided for @b2bDashboardPendingAlerts.
  ///
  /// In zh, this message translates to:
  /// **'待处理告警'**
  String get b2bDashboardPendingAlerts;

  /// No description provided for @b2bDashboardNoPendingAlerts.
  ///
  /// In zh, this message translates to:
  /// **'暂无待处理告警'**
  String get b2bDashboardNoPendingAlerts;

  /// No description provided for @b2bRevenueDetailConfirmOk.
  ///
  /// In zh, this message translates to:
  /// **'对账确认成功'**
  String get b2bRevenueDetailConfirmOk;

  /// No description provided for @b2bRevenueDetailConfirmFailed.
  ///
  /// In zh, this message translates to:
  /// **'确认失败，请重试'**
  String get b2bRevenueDetailConfirmFailed;

  /// No description provided for @b2bRevenueDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'对账明细'**
  String get b2bRevenueDetailTitle;

  /// No description provided for @b2bRevenueDetailDeviceFee.
  ///
  /// In zh, this message translates to:
  /// **'设备费用合计'**
  String get b2bRevenueDetailDeviceFee;

  /// No description provided for @b2bRevenueDetailConfirmStatus.
  ///
  /// In zh, this message translates to:
  /// **'确认状态'**
  String get b2bRevenueDetailConfirmStatus;

  /// No description provided for @b2bRevenueDetailConfirmButton.
  ///
  /// In zh, this message translates to:
  /// **'确认对账'**
  String get b2bRevenueDetailConfirmButton;

  /// No description provided for @b2bFarmCreationEnterName.
  ///
  /// In zh, this message translates to:
  /// **'请输入牧场名称'**
  String get b2bFarmCreationEnterName;

  /// No description provided for @b2bFarmCreationSelectPoint.
  ///
  /// In zh, this message translates to:
  /// **'请在地图上选点或输入经纬度'**
  String get b2bFarmCreationSelectPoint;

  /// No description provided for @b2bFarmCreationSuccess.
  ///
  /// In zh, this message translates to:
  /// **'牧场「{name}」创建成功'**
  String b2bFarmCreationSuccess(String name);

  /// No description provided for @b2bFarmCreationFailed.
  ///
  /// In zh, this message translates to:
  /// **'创建失败，请重试'**
  String get b2bFarmCreationFailed;

  /// No description provided for @b2bFarmCreationTitle.
  ///
  /// In zh, this message translates to:
  /// **'新建牧场'**
  String get b2bFarmCreationTitle;

  /// No description provided for @b2bFarmCreationButton.
  ///
  /// In zh, this message translates to:
  /// **'创建牧场'**
  String get b2bFarmCreationButton;

  /// No description provided for @b2bFarmCreationNotSpecified.
  ///
  /// In zh, this message translates to:
  /// **'— 暂不指定 —'**
  String get b2bFarmCreationNotSpecified;

  /// No description provided for @b2bFarmCreationUserLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'加载用户列表失败'**
  String get b2bFarmCreationUserLoadFailed;

  /// No description provided for @b2bFarmCreationSelectTile.
  ///
  /// In zh, this message translates to:
  /// **'请先选择瓦片区域'**
  String get b2bFarmCreationSelectTile;

  /// No description provided for @wizardExitConfirm.
  ///
  /// In zh, this message translates to:
  /// **'牧场已创建。退出后将进入主页面，您可以稍后设置围栏。'**
  String get wizardExitConfirm;

  /// No description provided for @wizardContinueSetup.
  ///
  /// In zh, this message translates to:
  /// **'继续设置'**
  String get wizardContinueSetup;

  /// No description provided for @wizardNextStep.
  ///
  /// In zh, this message translates to:
  /// **'下一步'**
  String get wizardNextStep;

  /// No description provided for @wizardEnterRanch.
  ///
  /// In zh, this message translates to:
  /// **'进入牧场'**
  String get wizardEnterRanch;

  /// No description provided for @wizardCreateFailedNoId.
  ///
  /// In zh, this message translates to:
  /// **'创建牧场失败：未获取到牧场ID'**
  String get wizardCreateFailedNoId;

  /// No description provided for @wizardCreateFailed.
  ///
  /// In zh, this message translates to:
  /// **'创建牧场失败，请重试'**
  String get wizardCreateFailed;

  /// No description provided for @wizardFenceMinVertices.
  ///
  /// In zh, this message translates to:
  /// **'围栏至少需要 3 个顶点'**
  String get wizardFenceMinVertices;

  /// No description provided for @wizardSetupLater.
  ///
  /// In zh, this message translates to:
  /// **'稍后设置'**
  String get wizardSetupLater;

  /// No description provided for @subscriptionUpgradeTier.
  ///
  /// In zh, this message translates to:
  /// **'升级套餐'**
  String get subscriptionUpgradeTier;

  /// No description provided for @subscriptionRenew.
  ///
  /// In zh, this message translates to:
  /// **'续费'**
  String get subscriptionRenew;

  /// No description provided for @subscriptionConfirmCancel.
  ///
  /// In zh, this message translates to:
  /// **'确认取消'**
  String get subscriptionConfirmCancel;

  /// No description provided for @subscriptionCancelWarning.
  ///
  /// In zh, this message translates to:
  /// **'取消订阅后，当前周期结束后将无法使用付费功能。确定要取消吗？'**
  String get subscriptionCancelWarning;

  /// No description provided for @subscriptionKeepSubscription.
  ///
  /// In zh, this message translates to:
  /// **'暂不取消'**
  String get subscriptionKeepSubscription;

  /// No description provided for @subscriptionCancelled.
  ///
  /// In zh, this message translates to:
  /// **'订阅已取消'**
  String get subscriptionCancelled;

  /// No description provided for @subscriptionCurrentTier.
  ///
  /// In zh, this message translates to:
  /// **'当前套餐'**
  String get subscriptionCurrentTier;

  /// No description provided for @subscriptionSelectTier.
  ///
  /// In zh, this message translates to:
  /// **'选择此套餐'**
  String get subscriptionSelectTier;

  /// No description provided for @subscriptionRenewNow.
  ///
  /// In zh, this message translates to:
  /// **'立即续费'**
  String get subscriptionRenewNow;

  /// No description provided for @subscriptionUpgradeTo.
  ///
  /// In zh, this message translates to:
  /// **'升级到{tier}'**
  String subscriptionUpgradeTo(String tier);

  /// No description provided for @subFeatureGpsLocation.
  ///
  /// In zh, this message translates to:
  /// **'GPS定位'**
  String get subFeatureGpsLocation;

  /// No description provided for @subFeatureFenceCount.
  ///
  /// In zh, this message translates to:
  /// **'电子围栏({count}个)'**
  String subFeatureFenceCount(String count);

  /// No description provided for @subFeatureFenceUnlimited.
  ///
  /// In zh, this message translates to:
  /// **'电子围栏(不限)'**
  String get subFeatureFenceUnlimited;

  /// No description provided for @subFeatureAlertHistoryDays.
  ///
  /// In zh, this message translates to:
  /// **'告警历史({count}天)'**
  String subFeatureAlertHistoryDays(String count);

  /// No description provided for @subFeatureAlertHistory1Year.
  ///
  /// In zh, this message translates to:
  /// **'告警历史(1年)'**
  String get subFeatureAlertHistory1Year;

  /// No description provided for @subFeatureDataRetentionDays.
  ///
  /// In zh, this message translates to:
  /// **'数据保留({count}天)'**
  String subFeatureDataRetentionDays(String count);

  /// No description provided for @subFeatureDataRetention365.
  ///
  /// In zh, this message translates to:
  /// **'数据保留(365天)'**
  String get subFeatureDataRetention365;

  /// No description provided for @subFeatureDataRetention3Year.
  ///
  /// In zh, this message translates to:
  /// **'数据保留(3年)'**
  String get subFeatureDataRetention3Year;

  /// No description provided for @subFeatureDashboardBasic.
  ///
  /// In zh, this message translates to:
  /// **'基础看板'**
  String get subFeatureDashboardBasic;

  /// No description provided for @subFeatureDashboardAdvanced.
  ///
  /// In zh, this message translates to:
  /// **'高级看板'**
  String get subFeatureDashboardAdvanced;

  /// No description provided for @subFeatureTrajectory.
  ///
  /// In zh, this message translates to:
  /// **'历史轨迹'**
  String get subFeatureTrajectory;

  /// No description provided for @subFeatureDeviceManagement.
  ///
  /// In zh, this message translates to:
  /// **'设备管理'**
  String get subFeatureDeviceManagement;

  /// No description provided for @subFeatureHealthScore.
  ///
  /// In zh, this message translates to:
  /// **'健康评分'**
  String get subFeatureHealthScore;

  /// No description provided for @subFeatureEstrusDetect.
  ///
  /// In zh, this message translates to:
  /// **'发情检测'**
  String get subFeatureEstrusDetect;

  /// No description provided for @subFeatureEpidemicAlert.
  ///
  /// In zh, this message translates to:
  /// **'疫病预警'**
  String get subFeatureEpidemicAlert;

  /// No description provided for @subFeatureDedicatedSupport.
  ///
  /// In zh, this message translates to:
  /// **'专属客服'**
  String get subFeatureDedicatedSupport;

  /// No description provided for @subFeatureGaitAnalysis.
  ///
  /// In zh, this message translates to:
  /// **'步态分析'**
  String get subFeatureGaitAnalysis;

  /// No description provided for @subFeatureBehaviorStats.
  ///
  /// In zh, this message translates to:
  /// **'行为统计'**
  String get subFeatureBehaviorStats;

  /// No description provided for @subFeatureApiAccess.
  ///
  /// In zh, this message translates to:
  /// **'API访问'**
  String get subFeatureApiAccess;

  /// No description provided for @subCurrentTier.
  ///
  /// In zh, this message translates to:
  /// **'当前套餐'**
  String get subCurrentTier;

  /// No description provided for @subCustomPricing.
  ///
  /// In zh, this message translates to:
  /// **'按需定价'**
  String get subCustomPricing;

  /// No description provided for @subPerHeadMonth.
  ///
  /// In zh, this message translates to:
  /// **'{price} /头/月'**
  String subPerHeadMonth(String price);

  /// No description provided for @subFreeTier.
  ///
  /// In zh, this message translates to:
  /// **'免费'**
  String get subFreeTier;

  /// No description provided for @subHeadCapBounded.
  ///
  /// In zh, this message translates to:
  /// **'≤{count} 头'**
  String subHeadCapBounded(String count);

  /// No description provided for @subHerdBandEntry.
  ///
  /// In zh, this message translates to:
  /// **'{range} 头 {price}'**
  String subHerdBandEntry(String range, String price);

  /// No description provided for @subUnitPriceLabel.
  ///
  /// In zh, this message translates to:
  /// **'档位单价'**
  String get subUnitPriceLabel;

  /// No description provided for @subMonthlyFeeRow.
  ///
  /// In zh, this message translates to:
  /// **'订阅月费（{count} 头 × {price}/头/月）'**
  String subMonthlyFeeRow(String count, String price);

  /// No description provided for @subLivestockUnlimited.
  ///
  /// In zh, this message translates to:
  /// **'不限牲畜数量'**
  String get subLivestockUnlimited;

  /// No description provided for @subFeatureCountSuffix.
  ///
  /// In zh, this message translates to:
  /// **'等{count}项功能'**
  String subFeatureCountSuffix(String count);

  /// No description provided for @subSelectedPlan.
  ///
  /// In zh, this message translates to:
  /// **'已选择套餐'**
  String get subSelectedPlan;

  /// No description provided for @subLivestockCountLabel.
  ///
  /// In zh, this message translates to:
  /// **'牲畜数量'**
  String get subLivestockCountLabel;

  /// No description provided for @subFeeBreakdown.
  ///
  /// In zh, this message translates to:
  /// **'费用明细'**
  String get subFeeBreakdown;

  /// No description provided for @subTrialEndsAt.
  ///
  /// In zh, this message translates to:
  /// **'试用期至 {date}（剩余{days}天）'**
  String subTrialEndsAt(String date, Object days);

  /// No description provided for @subValidUntil.
  ///
  /// In zh, this message translates to:
  /// **'有效期至 {date}'**
  String subValidUntil(String date);

  /// No description provided for @subExpiresOn.
  ///
  /// In zh, this message translates to:
  /// **'订阅将于 {date} 到期'**
  String subExpiresOn(String date);

  /// No description provided for @subSubscriptionCancelled.
  ///
  /// In zh, this message translates to:
  /// **'订阅已取消'**
  String get subSubscriptionCancelled;

  /// No description provided for @subRenewalUrgent.
  ///
  /// In zh, this message translates to:
  /// **'您的订阅即将到期'**
  String get subRenewalUrgent;

  /// No description provided for @subTrialRenewHint.
  ///
  /// In zh, this message translates to:
  /// **'试用期还有{days}天到期，立即续费保留所有数据'**
  String subTrialRenewHint(String days);

  /// No description provided for @subRenewHint.
  ///
  /// In zh, this message translates to:
  /// **'订阅还有{days}天到期'**
  String subRenewHint(String days);

  /// No description provided for @subSelectPlanHint.
  ///
  /// In zh, this message translates to:
  /// **'选择适合您牧场的套餐方案'**
  String get subSelectPlanHint;

  /// No description provided for @subLockedNeedDevice.
  ///
  /// In zh, this message translates to:
  /// **'该功能需要安装相应设备'**
  String get subLockedNeedDevice;

  /// No description provided for @subLockedUpgradeTier.
  ///
  /// In zh, this message translates to:
  /// **'该功能需要升级到{tier}'**
  String subLockedUpgradeTier(String tier);

  /// No description provided for @subServiceManagement.
  ///
  /// In zh, this message translates to:
  /// **'订阅服务管理'**
  String get subServiceManagement;

  /// No description provided for @subServiceManagementDesc.
  ///
  /// In zh, this message translates to:
  /// **'管理所有租户的订阅服务'**
  String get subServiceManagementDesc;

  /// No description provided for @subUnknownService.
  ///
  /// In zh, this message translates to:
  /// **'未知服务'**
  String get subUnknownService;

  /// No description provided for @subServicePeriod.
  ///
  /// In zh, this message translates to:
  /// **'期限: {start} ~ {end}'**
  String subServicePeriod(String start, String end);

  /// No description provided for @subTotal.
  ///
  /// In zh, this message translates to:
  /// **'合计'**
  String get subTotal;

  /// No description provided for @subConfirmPay.
  ///
  /// In zh, this message translates to:
  /// **'确认支付 {amount}'**
  String subConfirmPay(String amount);

  /// No description provided for @subSubscribeSuccess.
  ///
  /// In zh, this message translates to:
  /// **'已成功订阅{tier}'**
  String subSubscribeSuccess(String tier);

  /// No description provided for @subSubscribeFailed.
  ///
  /// In zh, this message translates to:
  /// **'订阅失败，请稍后重试'**
  String get subSubscribeFailed;

  /// No description provided for @subCancelSubscription.
  ///
  /// In zh, this message translates to:
  /// **'取消订阅'**
  String get subCancelSubscription;

  /// No description provided for @b2bContractNumber.
  ///
  /// In zh, this message translates to:
  /// **'编号'**
  String get b2bContractNumber;

  /// No description provided for @b2bContractSigner.
  ///
  /// In zh, this message translates to:
  /// **'签约人'**
  String get b2bContractSigner;

  /// No description provided for @b2bContractBillingMode.
  ///
  /// In zh, this message translates to:
  /// **'计费模式'**
  String get b2bContractBillingMode;

  /// No description provided for @b2bContractTierLevel.
  ///
  /// In zh, this message translates to:
  /// **'套餐等级'**
  String get b2bContractTierLevel;

  /// No description provided for @b2bContractRevenueShare.
  ///
  /// In zh, this message translates to:
  /// **'分润比例'**
  String get b2bContractRevenueShare;

  /// No description provided for @b2bContractEffectiveDate.
  ///
  /// In zh, this message translates to:
  /// **'生效日期'**
  String get b2bContractEffectiveDate;

  /// No description provided for @b2bContractExpiryDate.
  ///
  /// In zh, this message translates to:
  /// **'到期日期'**
  String get b2bContractExpiryDate;

  /// No description provided for @b2bContractDeployMode.
  ///
  /// In zh, this message translates to:
  /// **'部署方式'**
  String get b2bContractDeployMode;

  /// No description provided for @b2bContractDeviceQuota.
  ///
  /// In zh, this message translates to:
  /// **'设备配额'**
  String get b2bContractDeviceQuota;

  /// No description provided for @b2bContractHeartbeat.
  ///
  /// In zh, this message translates to:
  /// **'心跳'**
  String get b2bContractHeartbeat;

  /// No description provided for @b2bContractExpiryTime.
  ///
  /// In zh, this message translates to:
  /// **'到期时间'**
  String get b2bContractExpiryTime;

  /// No description provided for @b2bContractContactPlatform.
  ///
  /// In zh, this message translates to:
  /// **'联系平台'**
  String get b2bContractContactPlatform;

  /// No description provided for @b2bContractContactPlatformDesc.
  ///
  /// In zh, this message translates to:
  /// **'咨询续签或变更'**
  String get b2bContractContactPlatformDesc;

  /// No description provided for @b2bContractDownload.
  ///
  /// In zh, this message translates to:
  /// **'下载合同'**
  String get b2bContractDownload;

  /// No description provided for @b2bContractDownloadDesc.
  ///
  /// In zh, this message translates to:
  /// **'导出 PDF（占位）'**
  String get b2bContractDownloadDesc;

  /// No description provided for @b2bContractComingSoon.
  ///
  /// In zh, this message translates to:
  /// **'功能开发中'**
  String get b2bContractComingSoon;

  /// No description provided for @b2bContractChatComingSoon.
  ///
  /// In zh, this message translates to:
  /// **'在线客服功能即将上线'**
  String get b2bContractChatComingSoon;

  /// No description provided for @b2bContractPdfComingSoon.
  ///
  /// In zh, this message translates to:
  /// **'合同 PDF 下载功能即将上线'**
  String get b2bContractPdfComingSoon;

  /// No description provided for @b2bContractGotIt.
  ///
  /// In zh, this message translates to:
  /// **'知道了'**
  String get b2bContractGotIt;

  /// No description provided for @b2bContractClose.
  ///
  /// In zh, this message translates to:
  /// **'关闭'**
  String get b2bContractClose;

  /// No description provided for @b2bContractStatusActive.
  ///
  /// In zh, this message translates to:
  /// **'生效中'**
  String get b2bContractStatusActive;

  /// No description provided for @b2bContractStatusSuspended.
  ///
  /// In zh, this message translates to:
  /// **'已暂停'**
  String get b2bContractStatusSuspended;

  /// No description provided for @b2bContractStatusExpired.
  ///
  /// In zh, this message translates to:
  /// **'已过期'**
  String get b2bContractStatusExpired;

  /// No description provided for @b2bContractModeRevenueShare.
  ///
  /// In zh, this message translates to:
  /// **'分润模式'**
  String get b2bContractModeRevenueShare;

  /// No description provided for @b2bContractModeLicensed.
  ///
  /// In zh, this message translates to:
  /// **'授权模式'**
  String get b2bContractModeLicensed;

  /// No description provided for @b2bContractDeployCloud.
  ///
  /// In zh, this message translates to:
  /// **'云端'**
  String get b2bContractDeployCloud;

  /// No description provided for @b2bContractDeployOnPremise.
  ///
  /// In zh, this message translates to:
  /// **'本地部署'**
  String get b2bContractDeployOnPremise;

  /// No description provided for @b2bContractHealthRunning.
  ///
  /// In zh, this message translates to:
  /// **'正常运行'**
  String get b2bContractHealthRunning;

  /// No description provided for @b2bContractHealthDegraded.
  ///
  /// In zh, this message translates to:
  /// **'性能降级'**
  String get b2bContractHealthDegraded;

  /// No description provided for @b2bContractHealthDown.
  ///
  /// In zh, this message translates to:
  /// **'服务中断'**
  String get b2bContractHealthDown;

  /// No description provided for @b2bContractUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知'**
  String get b2bContractUnknown;

  /// No description provided for @b2bContractExpiryLabel.
  ///
  /// In zh, this message translates to:
  /// **'合同到期日'**
  String get b2bContractExpiryLabel;

  /// No description provided for @b2bContractDaysLeft.
  ///
  /// In zh, this message translates to:
  /// **'{date}  ·  剩余 {days} 天'**
  String b2bContractDaysLeft(String date, Object days);

  /// No description provided for @b2bContractExpiredOn.
  ///
  /// In zh, this message translates to:
  /// **'{date}  ·  已过期'**
  String b2bContractExpiredOn(String date);

  /// No description provided for @subscriptionFeature.
  ///
  /// In zh, this message translates to:
  /// **'功能'**
  String get subscriptionFeature;

  /// No description provided for @subscriptionStatusTrial.
  ///
  /// In zh, this message translates to:
  /// **'试用中'**
  String get subscriptionStatusTrial;

  /// No description provided for @subscriptionStatusActive.
  ///
  /// In zh, this message translates to:
  /// **'已订阅'**
  String get subscriptionStatusActive;

  /// No description provided for @subscriptionStatusCancelled.
  ///
  /// In zh, this message translates to:
  /// **'已取消'**
  String get subscriptionStatusCancelled;

  /// No description provided for @subscriptionStatusExpired.
  ///
  /// In zh, this message translates to:
  /// **'已过期'**
  String get subscriptionStatusExpired;

  /// No description provided for @subscriptionStatusFree.
  ///
  /// In zh, this message translates to:
  /// **'免费版'**
  String get subscriptionStatusFree;

  /// No description provided for @subscriptionStatusSuspended.
  ///
  /// In zh, this message translates to:
  /// **'已暂停'**
  String get subscriptionStatusSuspended;

  /// No description provided for @subscriptionStatusRenewalFailed.
  ///
  /// In zh, this message translates to:
  /// **'续费失败'**
  String get subscriptionStatusRenewalFailed;

  /// No description provided for @adminSubscriptionsNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无订阅服务'**
  String get adminSubscriptionsNoData;

  /// No description provided for @adminSubscriptionsRevoke.
  ///
  /// In zh, this message translates to:
  /// **'撤销'**
  String get adminSubscriptionsRevoke;

  /// No description provided for @adminSubscriptionsRenew.
  ///
  /// In zh, this message translates to:
  /// **'续期'**
  String get adminSubscriptionsRenew;

  /// No description provided for @adminApiAuthCreateKey.
  ///
  /// In zh, this message translates to:
  /// **'创建 Key'**
  String get adminApiAuthCreateKey;

  /// No description provided for @apiAuthRefresh.
  ///
  /// In zh, this message translates to:
  /// **'刷新'**
  String get apiAuthRefresh;

  /// No description provided for @adminApiAuthTenant.
  ///
  /// In zh, this message translates to:
  /// **'租户'**
  String get adminApiAuthTenant;

  /// No description provided for @adminApiAuthTenantRequired.
  ///
  /// In zh, this message translates to:
  /// **'请选择该 Key 归属的租户'**
  String get adminApiAuthTenantRequired;

  /// No description provided for @adminApiAuthNoKeys.
  ///
  /// In zh, this message translates to:
  /// **'暂无 API Key'**
  String get adminApiAuthNoKeys;

  /// No description provided for @adminApiAuthDescription.
  ///
  /// In zh, this message translates to:
  /// **'管理 API Key 的创建、启用和撤销'**
  String get adminApiAuthDescription;

  /// No description provided for @adminApiAuthName.
  ///
  /// In zh, this message translates to:
  /// **'名称'**
  String get adminApiAuthName;

  /// No description provided for @adminApiAuthDescriptionOptional.
  ///
  /// In zh, this message translates to:
  /// **'描述（可选）'**
  String get adminApiAuthDescriptionOptional;

  /// No description provided for @adminApiAuthScopes.
  ///
  /// In zh, this message translates to:
  /// **'权限范围:'**
  String get adminApiAuthScopes;

  /// No description provided for @adminApiAuthCreate.
  ///
  /// In zh, this message translates to:
  /// **'创建'**
  String get adminApiAuthCreate;

  /// No description provided for @adminApiAuthKeyCreated.
  ///
  /// In zh, this message translates to:
  /// **'Key 已创建'**
  String get adminApiAuthKeyCreated;

  /// No description provided for @adminApiAuthKeyWarning.
  ///
  /// In zh, this message translates to:
  /// **'请立即保存此 Key，关闭后将无法再次查看。'**
  String get adminApiAuthKeyWarning;

  /// No description provided for @adminApiAuthSaved.
  ///
  /// In zh, this message translates to:
  /// **'已保存'**
  String get adminApiAuthSaved;

  /// No description provided for @adminRevenueNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无对账周期'**
  String get adminRevenueNoData;

  /// No description provided for @adminContractActive.
  ///
  /// In zh, this message translates to:
  /// **'生效中'**
  String get adminContractActive;

  /// No description provided for @adminContractDraft.
  ///
  /// In zh, this message translates to:
  /// **'待签署'**
  String get adminContractDraft;

  /// No description provided for @adminContractTerminated.
  ///
  /// In zh, this message translates to:
  /// **'已终止'**
  String get adminContractTerminated;

  /// No description provided for @adminContractTerminate.
  ///
  /// In zh, this message translates to:
  /// **'终止合同'**
  String get adminContractTerminate;

  /// No description provided for @adminContractNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无合同'**
  String get adminContractNoData;

  /// No description provided for @adminSubscriptionsTierLabel.
  ///
  /// In zh, this message translates to:
  /// **'套餐'**
  String get adminSubscriptionsTierLabel;

  /// No description provided for @adminSubscriptionsQuotaLabel.
  ///
  /// In zh, this message translates to:
  /// **'设备配额'**
  String get adminSubscriptionsQuotaLabel;

  /// No description provided for @adminApiAuthPrefixLabel.
  ///
  /// In zh, this message translates to:
  /// **'前缀'**
  String get adminApiAuthPrefixLabel;

  /// No description provided for @fenceUnsavedTitle.
  ///
  /// In zh, this message translates to:
  /// **'有未保存修改'**
  String get fenceUnsavedTitle;

  /// No description provided for @fenceUnsavedMessage.
  ///
  /// In zh, this message translates to:
  /// **'你有未保存的边界修改。请选择下一步。'**
  String get fenceUnsavedMessage;

  /// No description provided for @fenceUnsavedContinue.
  ///
  /// In zh, this message translates to:
  /// **'继续编辑'**
  String get fenceUnsavedContinue;

  /// No description provided for @fenceUnsavedDiscard.
  ///
  /// In zh, this message translates to:
  /// **'放弃更改'**
  String get fenceUnsavedDiscard;

  /// No description provided for @fenceUnsavedSaveExit.
  ///
  /// In zh, this message translates to:
  /// **'保存并退出'**
  String get fenceUnsavedSaveExit;

  /// No description provided for @tenantAdjustLicenseTitle.
  ///
  /// In zh, this message translates to:
  /// **'调整 License 配额'**
  String get tenantAdjustLicenseTitle;

  /// No description provided for @tenantAdjustLicenseUsed.
  ///
  /// In zh, this message translates to:
  /// **'当前已使用：{used}'**
  String tenantAdjustLicenseUsed(String used);

  /// No description provided for @tenantAdjustLicenseNew.
  ///
  /// In zh, this message translates to:
  /// **'新 License 配额'**
  String get tenantAdjustLicenseNew;

  /// No description provided for @tenantAdjustLicenseConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认调整'**
  String get tenantAdjustLicenseConfirm;

  /// No description provided for @tenantDeleteTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除租户'**
  String get tenantDeleteTitle;

  /// No description provided for @tenantDeleteMessage.
  ///
  /// In zh, this message translates to:
  /// **'即将删除租户「{name}」。该操作不可撤销。'**
  String tenantDeleteMessage(String name);

  /// No description provided for @tenantDeleteReason.
  ///
  /// In zh, this message translates to:
  /// **'删除原因'**
  String get tenantDeleteReason;

  /// No description provided for @ranchHealthLatestAlerts.
  ///
  /// In zh, this message translates to:
  /// **'最新告警'**
  String get ranchHealthLatestAlerts;

  /// No description provided for @ranchHealthAllRead.
  ///
  /// In zh, this message translates to:
  /// **'全部已读 ({count})'**
  String ranchHealthAllRead(String count);

  /// No description provided for @ranchHealthDismissed.
  ///
  /// In zh, this message translates to:
  /// **'已忽略 ({count})'**
  String ranchHealthDismissed(String count);

  /// No description provided for @ranchHealthIgnoreAlert.
  ///
  /// In zh, this message translates to:
  /// **'忽略此告警'**
  String get ranchHealthIgnoreAlert;

  /// No description provided for @ranchHealthFenceInfo.
  ///
  /// In zh, this message translates to:
  /// **'围栏信息'**
  String get ranchHealthFenceInfo;

  /// No description provided for @ranchHealthDetail.
  ///
  /// In zh, this message translates to:
  /// **'健康详情'**
  String get ranchHealthDetail;

  /// No description provided for @ranchHealthDetailLink.
  ///
  /// In zh, this message translates to:
  /// **'{type}详情'**
  String ranchHealthDetailLink(String type);

  /// No description provided for @ranchLivestockDetailBtn.
  ///
  /// In zh, this message translates to:
  /// **'详情'**
  String get ranchLivestockDetailBtn;

  /// No description provided for @ranchLivestockRelatedAlerts.
  ///
  /// In zh, this message translates to:
  /// **'相关告警'**
  String get ranchLivestockRelatedAlerts;

  /// No description provided for @tenantLicenseInvalidInteger.
  ///
  /// In zh, this message translates to:
  /// **'请输入非负整数'**
  String get tenantLicenseInvalidInteger;

  /// No description provided for @tenantLicenseBelowUsed.
  ///
  /// In zh, this message translates to:
  /// **'新配额不能小于当前已使用量（{used}）'**
  String tenantLicenseBelowUsed(String used);

  /// No description provided for @tenantDeleteReasonRequired.
  ///
  /// In zh, this message translates to:
  /// **'请输入删除原因'**
  String get tenantDeleteReasonRequired;

  /// No description provided for @deviceInstallTo.
  ///
  /// In zh, this message translates to:
  /// **'安装到牲畜'**
  String get deviceInstallTo;

  /// No description provided for @deviceActivate.
  ///
  /// In zh, this message translates to:
  /// **'激活'**
  String get deviceActivate;

  /// No description provided for @deviceActivateSuccess.
  ///
  /// In zh, this message translates to:
  /// **'激活成功：{name}'**
  String deviceActivateSuccess(String name);

  /// No description provided for @deviceActivateFailed.
  ///
  /// In zh, this message translates to:
  /// **'激活失败: {error}'**
  String deviceActivateFailed(String error);

  /// No description provided for @deviceUnbind.
  ///
  /// In zh, this message translates to:
  /// **'解绑'**
  String get deviceUnbind;

  /// No description provided for @deviceDeleteConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除设备'**
  String get deviceDeleteConfirmTitle;

  /// No description provided for @deviceDeleteConfirmContent.
  ///
  /// In zh, this message translates to:
  /// **'确定要删除该设备吗？删除后设备将从列表移除，历史数据保留；重新添加同 EUI 的设备时会自动恢复原记录。'**
  String get deviceDeleteConfirmContent;

  /// No description provided for @deviceDeleteSuccess.
  ///
  /// In zh, this message translates to:
  /// **'设备已删除'**
  String get deviceDeleteSuccess;

  /// No description provided for @deviceDeleteFailed.
  ///
  /// In zh, this message translates to:
  /// **'删除设备失败: {error}'**
  String deviceDeleteFailed(String error);

  /// No description provided for @deviceViewLocation.
  ///
  /// In zh, this message translates to:
  /// **'查看位置'**
  String get deviceViewLocation;

  /// No description provided for @deviceViewHealth.
  ///
  /// In zh, this message translates to:
  /// **'查看设备数据'**
  String get deviceViewHealth;

  /// No description provided for @deviceViewTrajectory.
  ///
  /// In zh, this message translates to:
  /// **'查看轨迹'**
  String get deviceViewTrajectory;

  /// No description provided for @offlineTileNoRegions.
  ///
  /// In zh, this message translates to:
  /// **'暂无可用离线地图'**
  String get offlineTileNoRegions;

  /// No description provided for @offlineTileGenerate.
  ///
  /// In zh, this message translates to:
  /// **'生成离线地图'**
  String get offlineTileGenerate;

  /// No description provided for @offlineTileGeneratingHint.
  ///
  /// In zh, this message translates to:
  /// **'已请求生成，预计数分钟后完成，请稍后重新进入本页查看'**
  String get offlineTileGeneratingHint;

  /// No description provided for @offlineTileRecheck.
  ///
  /// In zh, this message translates to:
  /// **'重新检测'**
  String get offlineTileRecheck;

  /// No description provided for @offlineTileRegionsAvailable.
  ///
  /// In zh, this message translates to:
  /// **'可用区域（{count}）'**
  String offlineTileRegionsAvailable(String count);

  /// No description provided for @workerNewWorker.
  ///
  /// In zh, this message translates to:
  /// **'新建牧工'**
  String get workerNewWorker;

  /// No description provided for @workerName.
  ///
  /// In zh, this message translates to:
  /// **'姓名'**
  String get workerName;

  /// No description provided for @workerInitPassword.
  ///
  /// In zh, this message translates to:
  /// **'初始密码'**
  String get workerInitPassword;

  /// No description provided for @workerCreateSuccess.
  ///
  /// In zh, this message translates to:
  /// **'牧工创建成功'**
  String get workerCreateSuccess;

  /// No description provided for @workerCreateFailed.
  ///
  /// In zh, this message translates to:
  /// **'创建失败: {error}'**
  String workerCreateFailed(String error);

  /// No description provided for @fenceConflictTitle.
  ///
  /// In zh, this message translates to:
  /// **'围栏冲突: {name}'**
  String fenceConflictTitle(String name);

  /// No description provided for @fenceConflictDiscardMine.
  ///
  /// In zh, this message translates to:
  /// **'放弃我的修改'**
  String get fenceConflictDiscardMine;

  /// No description provided for @fenceConflictOverwrite.
  ///
  /// In zh, this message translates to:
  /// **'覆盖服务端版本'**
  String get fenceConflictOverwrite;

  /// No description provided for @fenceConflictServerVersion.
  ///
  /// In zh, this message translates to:
  /// **'服务端版本 (v{version})'**
  String fenceConflictServerVersion(String version);

  /// No description provided for @fenceConflictLocalVersion.
  ///
  /// In zh, this message translates to:
  /// **'您的修改 (离线编辑)'**
  String get fenceConflictLocalVersion;

  /// No description provided for @offlineTileTitle.
  ///
  /// In zh, this message translates to:
  /// **'离线地图管理'**
  String get offlineTileTitle;

  /// No description provided for @offlineTileDownload.
  ///
  /// In zh, this message translates to:
  /// **'下载'**
  String get offlineTileDownload;

  /// No description provided for @offlineTileDownloading.
  ///
  /// In zh, this message translates to:
  /// **'正在下载 {region}...'**
  String offlineTileDownloading(String region);

  /// No description provided for @offlineTileDownloadFailed.
  ///
  /// In zh, this message translates to:
  /// **'下载失败：{error}'**
  String offlineTileDownloadFailed(String error);

  /// No description provided for @offlineTileDownloadSuccess.
  ///
  /// In zh, this message translates to:
  /// **'下载完成'**
  String get offlineTileDownloadSuccess;

  /// No description provided for @offlineTileDownloadedNamed.
  ///
  /// In zh, this message translates to:
  /// **'已下载 {region}'**
  String offlineTileDownloadedNamed(String region);

  /// No description provided for @offlineTileWebHint.
  ///
  /// In zh, this message translates to:
  /// **'网页版地图始终在线可用；离线包下载请使用移动端 App'**
  String get offlineTileWebHint;

  /// No description provided for @offlineTileDelete.
  ///
  /// In zh, this message translates to:
  /// **'删除'**
  String get offlineTileDelete;

  /// No description provided for @offlineTileDeleteConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确定删除此离线地图？删除后需要重新下载才能离线使用。'**
  String get offlineTileDeleteConfirm;

  /// No description provided for @offlineTileStorageUsed.
  ///
  /// In zh, this message translates to:
  /// **'已用空间：{used}'**
  String offlineTileStorageUsed(String used);

  /// No description provided for @offlineTileDownloadedRegions.
  ///
  /// In zh, this message translates to:
  /// **'已下载（{count}）'**
  String offlineTileDownloadedRegions(String count);

  /// No description provided for @offlineTileCancel.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get offlineTileCancel;

  /// No description provided for @offlineTileRedownload.
  ///
  /// In zh, this message translates to:
  /// **'更新'**
  String get offlineTileRedownload;

  /// No description provided for @offlineTileNoDownloaded.
  ///
  /// In zh, this message translates to:
  /// **'尚未下载任何离线地图'**
  String get offlineTileNoDownloaded;

  /// No description provided for @workerAddWorker.
  ///
  /// In zh, this message translates to:
  /// **'添加牧工'**
  String get workerAddWorker;

  /// No description provided for @workerNoFarm.
  ///
  /// In zh, this message translates to:
  /// **'暂无可管理牧场'**
  String get workerNoFarm;

  /// No description provided for @workerNoFarmDesc.
  ///
  /// In zh, this message translates to:
  /// **'当前账号尚未选择牧场。'**
  String get workerNoFarmDesc;

  /// No description provided for @workerNoWorkers.
  ///
  /// In zh, this message translates to:
  /// **'暂无牧工'**
  String get workerNoWorkers;

  /// No description provided for @workerNoWorkersDesc.
  ///
  /// In zh, this message translates to:
  /// **'点击右上角添加牧工'**
  String get workerNoWorkersDesc;

  /// No description provided for @workerLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'牧工加载失败'**
  String get workerLoadFailed;

  /// No description provided for @workerNameRequired.
  ///
  /// In zh, this message translates to:
  /// **'姓名不能为空'**
  String get workerNameRequired;

  /// No description provided for @workerPhoneRequired.
  ///
  /// In zh, this message translates to:
  /// **'手机号不能为空'**
  String get workerPhoneRequired;

  /// No description provided for @workerPasswordMinLength.
  ///
  /// In zh, this message translates to:
  /// **'密码至少3位'**
  String get workerPasswordMinLength;

  /// No description provided for @auditLogTitle.
  ///
  /// In zh, this message translates to:
  /// **'审计日志'**
  String get auditLogTitle;

  /// No description provided for @auditLogOperationType.
  ///
  /// In zh, this message translates to:
  /// **'操作类型'**
  String get auditLogOperationType;

  /// No description provided for @auditLogQuery.
  ///
  /// In zh, this message translates to:
  /// **'查询'**
  String get auditLogQuery;

  /// No description provided for @auditLogClearRange.
  ///
  /// In zh, this message translates to:
  /// **'清除时间范围'**
  String get auditLogClearRange;

  /// No description provided for @auditLogNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无审计日志'**
  String get auditLogNoData;

  /// No description provided for @auditLogTotalCount.
  ///
  /// In zh, this message translates to:
  /// **'共 {count} 条'**
  String auditLogTotalCount(String count);

  /// No description provided for @auditLogDetailEventId.
  ///
  /// In zh, this message translates to:
  /// **'事件ID'**
  String get auditLogDetailEventId;

  /// No description provided for @auditLogDetailEventType.
  ///
  /// In zh, this message translates to:
  /// **'事件类型'**
  String get auditLogDetailEventType;

  /// No description provided for @auditLogDetailDetails.
  ///
  /// In zh, this message translates to:
  /// **'详情'**
  String get auditLogDetailDetails;

  /// No description provided for @tileAdminTitle.
  ///
  /// In zh, this message translates to:
  /// **'瓦片管理'**
  String get tileAdminTitle;

  /// No description provided for @tileAdminNoRegions.
  ///
  /// In zh, this message translates to:
  /// **'暂无瓦片区域'**
  String get tileAdminNoRegions;

  /// No description provided for @tileAdminNoTasks.
  ///
  /// In zh, this message translates to:
  /// **'暂无瓦片任务'**
  String get tileAdminNoTasks;

  /// No description provided for @tileAdminNoFarmTiles.
  ///
  /// In zh, this message translates to:
  /// **'暂无牧场瓦片分配'**
  String get tileAdminNoFarmTiles;

  /// No description provided for @tileAdminStatusInfo.
  ///
  /// In zh, this message translates to:
  /// **'状态: {status} | 瓦片: {tiles} | {size}MB'**
  String tileAdminStatusInfo(String status, String tiles, String size);

  /// No description provided for @tileAdminRegionInfo.
  ///
  /// In zh, this message translates to:
  /// **'区域: {region} | 状态: {status}'**
  String tileAdminRegionInfo(String region, String status);

  /// No description provided for @featureGateTitle.
  ///
  /// In zh, this message translates to:
  /// **'功能门控管理'**
  String get featureGateTitle;

  /// No description provided for @featureGateNoData.
  ///
  /// In zh, this message translates to:
  /// **'该等级暂无功能门控'**
  String get featureGateNoData;

  /// No description provided for @featureGateLimit.
  ///
  /// In zh, this message translates to:
  /// **'限额'**
  String get featureGateLimit;

  /// No description provided for @featureGateRetentionDays.
  ///
  /// In zh, this message translates to:
  /// **'保留天数'**
  String get featureGateRetentionDays;

  /// No description provided for @featureGateUpdated.
  ///
  /// In zh, this message translates to:
  /// **'{key} 已更新'**
  String featureGateUpdated(String key);

  /// No description provided for @featureGateTierBasic.
  ///
  /// In zh, this message translates to:
  /// **'基础版'**
  String get featureGateTierBasic;

  /// No description provided for @featureGateTierStandard.
  ///
  /// In zh, this message translates to:
  /// **'标准版'**
  String get featureGateTierStandard;

  /// No description provided for @featureGateTierPremium.
  ///
  /// In zh, this message translates to:
  /// **'高级版'**
  String get featureGateTierPremium;

  /// No description provided for @featureGateTierEnterprise.
  ///
  /// In zh, this message translates to:
  /// **'企业版'**
  String get featureGateTierEnterprise;

  /// No description provided for @featureGateCatPlatform.
  ///
  /// In zh, this message translates to:
  /// **'平台功能'**
  String get featureGateCatPlatform;

  /// No description provided for @featureGateCatHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康模块'**
  String get featureGateCatHealth;

  /// No description provided for @featureGateUnitHead.
  ///
  /// In zh, this message translates to:
  /// **'头'**
  String get featureGateUnitHead;

  /// No description provided for @featureGateUnitCount.
  ///
  /// In zh, this message translates to:
  /// **'个'**
  String get featureGateUnitCount;

  /// No description provided for @featureGateUnitPerson.
  ///
  /// In zh, this message translates to:
  /// **'人'**
  String get featureGateUnitPerson;

  /// No description provided for @featureGateUnitDay.
  ///
  /// In zh, this message translates to:
  /// **'天'**
  String get featureGateUnitDay;

  /// No description provided for @platformLockedTilePolicy.
  ///
  /// In zh, this message translates to:
  /// **'锁定瓷片显示策略'**
  String get platformLockedTilePolicy;

  /// No description provided for @platformLockedTilePolicyShow.
  ///
  /// In zh, this message translates to:
  /// **'显示锁定瓷片'**
  String get platformLockedTilePolicyShow;

  /// No description provided for @platformLockedTilePolicyHide.
  ///
  /// In zh, this message translates to:
  /// **'隐藏锁定瓷片'**
  String get platformLockedTilePolicyHide;

  /// No description provided for @platformLockedTilePolicySaved.
  ///
  /// In zh, this message translates to:
  /// **'锁定瓷片显示策略已更新'**
  String get platformLockedTilePolicySaved;

  /// No description provided for @platformLockedTilePolicySaveFailed.
  ///
  /// In zh, this message translates to:
  /// **'保存失败'**
  String get platformLockedTilePolicySaveFailed;

  /// No description provided for @gateTypeNone.
  ///
  /// In zh, this message translates to:
  /// **'无限制'**
  String get gateTypeNone;

  /// No description provided for @gateTypeLimit.
  ///
  /// In zh, this message translates to:
  /// **'配额'**
  String get gateTypeLimit;

  /// No description provided for @gateTypeLock.
  ///
  /// In zh, this message translates to:
  /// **'锁定'**
  String get gateTypeLock;

  /// No description provided for @gateTypeLockOpen.
  ///
  /// In zh, this message translates to:
  /// **'已解锁'**
  String get gateTypeLockOpen;

  /// No description provided for @gateTypeFilter.
  ///
  /// In zh, this message translates to:
  /// **'范围'**
  String get gateTypeFilter;

  /// No description provided for @featLivestockManagement.
  ///
  /// In zh, this message translates to:
  /// **'牲畜管理'**
  String get featLivestockManagement;

  /// No description provided for @featFenceManagement.
  ///
  /// In zh, this message translates to:
  /// **'围栏管理'**
  String get featFenceManagement;

  /// No description provided for @featAlertManagement.
  ///
  /// In zh, this message translates to:
  /// **'告警管理'**
  String get featAlertManagement;

  /// No description provided for @featWorkerManagement.
  ///
  /// In zh, this message translates to:
  /// **'牧工管理'**
  String get featWorkerManagement;

  /// No description provided for @featAdvancedAnalytics.
  ///
  /// In zh, this message translates to:
  /// **'高级分析'**
  String get featAdvancedAnalytics;

  /// No description provided for @featApiAccess.
  ///
  /// In zh, this message translates to:
  /// **'API 访问'**
  String get featApiAccess;

  /// No description provided for @featHealthMonitoring.
  ///
  /// In zh, this message translates to:
  /// **'健康监控'**
  String get featHealthMonitoring;

  /// No description provided for @featTemperatureMonitor.
  ///
  /// In zh, this message translates to:
  /// **'温度监控'**
  String get featTemperatureMonitor;

  /// No description provided for @featPeristalticMonitor.
  ///
  /// In zh, this message translates to:
  /// **'蠕动监控'**
  String get featPeristalticMonitor;

  /// No description provided for @featHealthScore.
  ///
  /// In zh, this message translates to:
  /// **'健康评分'**
  String get featHealthScore;

  /// No description provided for @featEstrusDetect.
  ///
  /// In zh, this message translates to:
  /// **'发情检测'**
  String get featEstrusDetect;

  /// No description provided for @featEpidemicAlert.
  ///
  /// In zh, this message translates to:
  /// **'疫情预警'**
  String get featEpidemicAlert;

  /// No description provided for @featCalvingWarning.
  ///
  /// In zh, this message translates to:
  /// **'分娩预警'**
  String get featCalvingWarning;

  /// No description provided for @analyticsTitle.
  ///
  /// In zh, this message translates to:
  /// **'用量分析'**
  String get analyticsTitle;

  /// No description provided for @analyticsSelectRange.
  ///
  /// In zh, this message translates to:
  /// **'选择范围'**
  String get analyticsSelectRange;

  /// No description provided for @checkoutTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认支付'**
  String get checkoutTitle;

  /// No description provided for @checkoutLivestockCount.
  ///
  /// In zh, this message translates to:
  /// **'请输入牲畜数量'**
  String get checkoutLivestockCount;

  /// No description provided for @checkoutHeadUnit.
  ///
  /// In zh, this message translates to:
  /// **'头'**
  String get checkoutHeadUnit;

  /// No description provided for @planTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择套餐'**
  String get planTitle;

  /// No description provided for @farmCreationLatLabel.
  ///
  /// In zh, this message translates to:
  /// **'纬度 (WGS-84)'**
  String get farmCreationLatLabel;

  /// No description provided for @farmCreationLatHint.
  ///
  /// In zh, this message translates to:
  /// **'选区域后自动填充'**
  String get farmCreationLatHint;

  /// No description provided for @farmCreationLngLabel.
  ///
  /// In zh, this message translates to:
  /// **'经度 (WGS-84)'**
  String get farmCreationLngLabel;

  /// No description provided for @farmCreationLngHint.
  ///
  /// In zh, this message translates to:
  /// **'选区域后自动填充'**
  String get farmCreationLngHint;

  /// No description provided for @farmCreationNameLabel.
  ///
  /// In zh, this message translates to:
  /// **'牧场名称 *'**
  String get farmCreationNameLabel;

  /// No description provided for @farmCreationNameHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入牧场名称'**
  String get farmCreationNameHint;

  /// No description provided for @farmCreationOwnerLabel.
  ///
  /// In zh, this message translates to:
  /// **'负责人'**
  String get farmCreationOwnerLabel;

  /// No description provided for @farmCreationOwnerHint.
  ///
  /// In zh, this message translates to:
  /// **'选择 owner（可选）'**
  String get farmCreationOwnerHint;

  /// No description provided for @farmCreationAreaLabel.
  ///
  /// In zh, this message translates to:
  /// **'面积（公顷）'**
  String get farmCreationAreaLabel;

  /// No description provided for @farmCreationAreaHint.
  ///
  /// In zh, this message translates to:
  /// **'选填'**
  String get farmCreationAreaHint;

  /// No description provided for @farmCreationTileLabel.
  ///
  /// In zh, this message translates to:
  /// **'瓦片区域'**
  String get farmCreationTileLabel;

  /// No description provided for @farmCreationTileHint.
  ///
  /// In zh, this message translates to:
  /// **'选择离线瓦片区域'**
  String get farmCreationTileHint;

  /// No description provided for @alertSummaryTitle.
  ///
  /// In zh, this message translates to:
  /// **'告警摘要'**
  String get alertSummaryTitle;

  /// No description provided for @alertSummaryCount.
  ///
  /// In zh, this message translates to:
  /// **'共 {count} 条'**
  String alertSummaryCount(String count);

  /// No description provided for @commonNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无数据'**
  String get commonNoData;

  /// No description provided for @tileAdminRegionsTab.
  ///
  /// In zh, this message translates to:
  /// **'区域管理'**
  String get tileAdminRegionsTab;

  /// No description provided for @tileAdminTasksTab.
  ///
  /// In zh, this message translates to:
  /// **'任务管理'**
  String get tileAdminTasksTab;

  /// No description provided for @tileAdminFarmTab.
  ///
  /// In zh, this message translates to:
  /// **'牧场分配'**
  String get tileAdminFarmTab;

  /// No description provided for @tileAdminCreateTask.
  ///
  /// In zh, this message translates to:
  /// **'新建瓦片任务'**
  String get tileAdminCreateTask;

  /// No description provided for @tileAdminReload.
  ///
  /// In zh, this message translates to:
  /// **'重新加载'**
  String get tileAdminReload;

  /// No description provided for @tileAdminRegionNameLabel.
  ///
  /// In zh, this message translates to:
  /// **'区域名称'**
  String get tileAdminRegionNameLabel;

  /// No description provided for @tileAdminBoundsHint.
  ///
  /// In zh, this message translates to:
  /// **'范围：最小经度, 最小纬度, 最大经度, 最大纬度'**
  String get tileAdminBoundsHint;

  /// No description provided for @tileAdminMinZoomLabel.
  ///
  /// In zh, this message translates to:
  /// **'最小层级'**
  String get tileAdminMinZoomLabel;

  /// No description provided for @tileAdminMaxZoomLabel.
  ///
  /// In zh, this message translates to:
  /// **'最大层级'**
  String get tileAdminMaxZoomLabel;

  /// No description provided for @tileAdminCreateSuccess.
  ///
  /// In zh, this message translates to:
  /// **'任务已创建，后台 worker 将自动生成瓦片'**
  String get tileAdminCreateSuccess;

  /// No description provided for @tileAdminCreateFailed.
  ///
  /// In zh, this message translates to:
  /// **'创建失败'**
  String get tileAdminCreateFailed;

  /// No description provided for @tileAdminTaskPending.
  ///
  /// In zh, this message translates to:
  /// **'等待 worker 处理'**
  String get tileAdminTaskPending;

  /// No description provided for @tileAdminTilesUnit.
  ///
  /// In zh, this message translates to:
  /// **'瓦片'**
  String get tileAdminTilesUnit;

  /// No description provided for @tileAdminErrorPrefix.
  ///
  /// In zh, this message translates to:
  /// **'错误：'**
  String get tileAdminErrorPrefix;

  /// No description provided for @tileAdminRunningFor.
  ///
  /// In zh, this message translates to:
  /// **'已运行 {duration}'**
  String tileAdminRunningFor(String duration);

  /// No description provided for @tileAdminDuration.
  ///
  /// In zh, this message translates to:
  /// **'用时 {duration}'**
  String tileAdminDuration(String duration);

  /// No description provided for @b2bFarmListTitle.
  ///
  /// In zh, this message translates to:
  /// **'旗下牧场'**
  String get b2bFarmListTitle;

  /// No description provided for @b2bFarmListOptional.
  ///
  /// In zh, this message translates to:
  /// **'以下选填'**
  String get b2bFarmListOptional;

  /// No description provided for @b2bFarmEditName.
  ///
  /// In zh, this message translates to:
  /// **'编辑牧场名称'**
  String get b2bFarmEditName;

  /// No description provided for @b2bFarmNotAssigned.
  ///
  /// In zh, this message translates to:
  /// **'未指定'**
  String get b2bFarmNotAssigned;

  /// No description provided for @b2bFarmCurrentOwner.
  ///
  /// In zh, this message translates to:
  /// **'当前负责人: {name}'**
  String b2bFarmCurrentOwner(String name);

  /// No description provided for @b2bFarmNewOwner.
  ///
  /// In zh, this message translates to:
  /// **'新负责人'**
  String get b2bFarmNewOwner;

  /// No description provided for @b2bFarmConfirmChange.
  ///
  /// In zh, this message translates to:
  /// **'确认变更'**
  String get b2bFarmConfirmChange;

  /// No description provided for @b2bFarmChangeSuccess.
  ///
  /// In zh, this message translates to:
  /// **'「{farm}」负责人已变更为 {owner}'**
  String b2bFarmChangeSuccess(String farm, String owner);

  /// No description provided for @b2bFarmRenameDemo.
  ///
  /// In zh, this message translates to:
  /// **'「{name}」重命名功能开发中'**
  String b2bFarmRenameDemo(String name);

  /// No description provided for @b2bFarmStatDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get b2bFarmStatDevice;

  /// No description provided for @b2bFarmStatRanch.
  ///
  /// In zh, this message translates to:
  /// **'牧场'**
  String get b2bFarmStatRanch;

  /// No description provided for @b2bWorkerEditFarmInfo.
  ///
  /// In zh, this message translates to:
  /// **'编辑牧场信息'**
  String get b2bWorkerEditFarmInfo;

  /// No description provided for @b2bWorkerFarmUpdated.
  ///
  /// In zh, this message translates to:
  /// **'牧场信息已更新'**
  String get b2bWorkerFarmUpdated;

  /// No description provided for @b2bWorkerAssign.
  ///
  /// In zh, this message translates to:
  /// **'分配'**
  String get b2bWorkerAssign;

  /// No description provided for @b2bWorkerAssignTitle.
  ///
  /// In zh, this message translates to:
  /// **'分配牧工'**
  String get b2bWorkerAssignTitle;

  /// No description provided for @b2bWorkerAssignNone.
  ///
  /// In zh, this message translates to:
  /// **'没有可分配的牧工，请先点击「添加牧工」创建'**
  String get b2bWorkerAssignNone;

  /// No description provided for @b2bWorkerAssignConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认分配 ({count})'**
  String b2bWorkerAssignConfirm(String count);

  /// No description provided for @b2bWorkerRemoveTitle.
  ///
  /// In zh, this message translates to:
  /// **'移除牧工'**
  String get b2bWorkerRemoveTitle;

  /// No description provided for @b2bWorkerRemoveConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确定将「{name}」从「{farm}」移除？'**
  String b2bWorkerRemoveConfirm(String name, String farm);

  /// No description provided for @b2bWorkerConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认'**
  String get b2bWorkerConfirm;

  /// No description provided for @b2bWorkerCreated.
  ///
  /// In zh, this message translates to:
  /// **'牧工「{name}」已创建并分配'**
  String b2bWorkerCreated(String name);

  /// No description provided for @b2bWorkerUpdated.
  ///
  /// In zh, this message translates to:
  /// **'牧工信息已更新'**
  String get b2bWorkerUpdated;

  /// No description provided for @b2bWorkerResetPwd.
  ///
  /// In zh, this message translates to:
  /// **'重置密码'**
  String get b2bWorkerResetPwd;

  /// No description provided for @b2bWorkerResetPwdTitle.
  ///
  /// In zh, this message translates to:
  /// **'重置「{name}」密码'**
  String b2bWorkerResetPwdTitle(String name);

  /// No description provided for @b2bWorkerNewPassword.
  ///
  /// In zh, this message translates to:
  /// **'新密码'**
  String get b2bWorkerNewPassword;

  /// No description provided for @b2bWorkerConfirmReset.
  ///
  /// In zh, this message translates to:
  /// **'确认重置'**
  String get b2bWorkerConfirmReset;

  /// No description provided for @b2bWorkerPwdReset.
  ///
  /// In zh, this message translates to:
  /// **'密码已重置'**
  String get b2bWorkerPwdReset;

  /// No description provided for @subComparisonTitle.
  ///
  /// In zh, this message translates to:
  /// **'功能对比'**
  String get subComparisonTitle;

  /// No description provided for @cmpFeatureFence.
  ///
  /// In zh, this message translates to:
  /// **'电子围栏'**
  String get cmpFeatureFence;

  /// No description provided for @cmpFeatureTempMonitor.
  ///
  /// In zh, this message translates to:
  /// **'瘤胃温度监测'**
  String get cmpFeatureTempMonitor;

  /// No description provided for @cmpFeaturePeristalticMonitor.
  ///
  /// In zh, this message translates to:
  /// **'瘤胃蠕动监测'**
  String get cmpFeaturePeristalticMonitor;

  /// No description provided for @cmpFeatureStats.
  ///
  /// In zh, this message translates to:
  /// **'数据统计'**
  String get cmpFeatureStats;

  /// No description provided for @cmpFeatureDashboard.
  ///
  /// In zh, this message translates to:
  /// **'看板概览'**
  String get cmpFeatureDashboard;

  /// No description provided for @cmpFeatureDataRetention.
  ///
  /// In zh, this message translates to:
  /// **'数据保留'**
  String get cmpFeatureDataRetention;

  /// No description provided for @cmpFeatureAlertHistory.
  ///
  /// In zh, this message translates to:
  /// **'告警历史'**
  String get cmpFeatureAlertHistory;

  /// No description provided for @cmpFeatureLivestockDetail.
  ///
  /// In zh, this message translates to:
  /// **'牲畜详情'**
  String get cmpFeatureLivestockDetail;

  /// No description provided for @cmpFeatureProfile.
  ///
  /// In zh, this message translates to:
  /// **'个人中心'**
  String get cmpFeatureProfile;

  /// No description provided for @cmpFeatureTenantAdmin.
  ///
  /// In zh, this message translates to:
  /// **'租户管理'**
  String get cmpFeatureTenantAdmin;

  /// No description provided for @cmpCellYears.
  ///
  /// In zh, this message translates to:
  /// **'{count}年'**
  String cmpCellYears(String count);

  /// No description provided for @cmpCellDays.
  ///
  /// In zh, this message translates to:
  /// **'{count}天'**
  String cmpCellDays(String count);

  /// No description provided for @cmpCellLifetime.
  ///
  /// In zh, this message translates to:
  /// **'永久'**
  String get cmpCellLifetime;

  /// No description provided for @cmpCellItems.
  ///
  /// In zh, this message translates to:
  /// **'{count}项'**
  String cmpCellItems(String count);

  /// No description provided for @fenceEditExit.
  ///
  /// In zh, this message translates to:
  /// **'退出编辑'**
  String get fenceEditExit;

  /// No description provided for @fenceEditToolMoveVertex.
  ///
  /// In zh, this message translates to:
  /// **'拖点'**
  String get fenceEditToolMoveVertex;

  /// No description provided for @fenceEditToolInsertVertex.
  ///
  /// In zh, this message translates to:
  /// **'插点'**
  String get fenceEditToolInsertVertex;

  /// No description provided for @fenceEditToolDeleteVertex.
  ///
  /// In zh, this message translates to:
  /// **'删点'**
  String get fenceEditToolDeleteVertex;

  /// No description provided for @fenceEditToolTranslate.
  ///
  /// In zh, this message translates to:
  /// **'平移'**
  String get fenceEditToolTranslate;

  /// No description provided for @fenceEditTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑围栏：{name}'**
  String fenceEditTitle(String name);

  /// No description provided for @fenceEditUndo.
  ///
  /// In zh, this message translates to:
  /// **'撤销'**
  String get fenceEditUndo;

  /// No description provided for @fenceEditRedo.
  ///
  /// In zh, this message translates to:
  /// **'重做'**
  String get fenceEditRedo;

  /// No description provided for @fenceFormEditTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑围栏'**
  String get fenceFormEditTitle;

  /// No description provided for @fenceFormNewTitle.
  ///
  /// In zh, this message translates to:
  /// **'新建围栏'**
  String get fenceFormNewTitle;

  /// No description provided for @fenceFormName.
  ///
  /// In zh, this message translates to:
  /// **'围栏名称'**
  String get fenceFormName;

  /// No description provided for @fenceFormNameRequired.
  ///
  /// In zh, this message translates to:
  /// **'请输入围栏名称'**
  String get fenceFormNameRequired;

  /// No description provided for @fenceFormType.
  ///
  /// In zh, this message translates to:
  /// **'围栏类型'**
  String get fenceFormType;

  /// No description provided for @fenceFormArea.
  ///
  /// In zh, this message translates to:
  /// **'面积：{area} 公顷'**
  String fenceFormArea(String area);

  /// No description provided for @fenceFormFinishDraw.
  ///
  /// In zh, this message translates to:
  /// **'完成绘制（{count}个顶点）'**
  String fenceFormFinishDraw(String count);

  /// No description provided for @fenceFormDrawEnd.
  ///
  /// In zh, this message translates to:
  /// **'结束'**
  String get fenceFormDrawEnd;

  /// No description provided for @fenceFormDrawStart.
  ///
  /// In zh, this message translates to:
  /// **'开始绘制'**
  String get fenceFormDrawStart;

  /// No description provided for @fenceFormBannerDragHint.
  ///
  /// In zh, this message translates to:
  /// **'松开鼠标或手指完成绘制'**
  String get fenceFormBannerDragHint;

  /// No description provided for @fenceFormBannerStartHint.
  ///
  /// In zh, this message translates to:
  /// **'在地图上拖拽以画出范围'**
  String get fenceFormBannerStartHint;

  /// No description provided for @fenceFormBannerPolyContinue.
  ///
  /// In zh, this message translates to:
  /// **'可继续点击添加顶点，或点下方「完成绘制」结束'**
  String get fenceFormBannerPolyContinue;

  /// No description provided for @fenceFormBannerPolyStart.
  ///
  /// In zh, this message translates to:
  /// **'点击地图添加顶点（至少3个）'**
  String get fenceFormBannerPolyStart;

  /// No description provided for @fenceFormLocate.
  ///
  /// In zh, this message translates to:
  /// **'定位到当前位置'**
  String get fenceFormLocate;

  /// No description provided for @fenceFormLocateFailed.
  ///
  /// In zh, this message translates to:
  /// **'定位失败，请检查设备定位是否可用'**
  String get fenceFormLocateFailed;

  /// No description provided for @fenceFormLocatePermissionDenied.
  ///
  /// In zh, this message translates to:
  /// **'未获得定位权限，请在系统设置中开启'**
  String get fenceFormLocatePermissionDenied;

  /// No description provided for @fenceFormFooterHint.
  ///
  /// In zh, this message translates to:
  /// **'点击地图右上角「开始绘制」后在地图上设置范围，或用手动录入'**
  String get fenceFormFooterHint;

  /// No description provided for @fenceFormFooterDrag.
  ///
  /// In zh, this message translates to:
  /// **'绘制模式：地图不可拖动；拖拽画出范围后松手完成'**
  String get fenceFormFooterDrag;

  /// No description provided for @fenceFormFooterPoly.
  ///
  /// In zh, this message translates to:
  /// **'绘制模式：点击添加顶点；移动指针可预览连线（多边形）'**
  String get fenceFormFooterPoly;

  /// No description provided for @fenceFormManualRectHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入2个对角顶点（纬度,经度）'**
  String get fenceFormManualRectHint;

  /// No description provided for @fenceFormManualCircleHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入圆心和边界点（纬度,经度），共2行'**
  String get fenceFormManualCircleHint;

  /// No description provided for @fenceFormManualPolyHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入各顶点坐标（至少3个），每行一个'**
  String get fenceFormManualPolyHint;

  /// No description provided for @fenceFormManualMinPoints.
  ///
  /// In zh, this message translates to:
  /// **'至少需要 {count} 个有效坐标点'**
  String fenceFormManualMinPoints(String count);

  /// No description provided for @fenceSelectFence.
  ///
  /// In zh, this message translates to:
  /// **'选择围栏'**
  String get fenceSelectFence;

  /// No description provided for @fenceHeadCount.
  ///
  /// In zh, this message translates to:
  /// **'{count}头'**
  String fenceHeadCount(String count);

  /// No description provided for @fenceTemplateTitle.
  ///
  /// In zh, this message translates to:
  /// **'围栏模板'**
  String get fenceTemplateTitle;

  /// No description provided for @fenceTemplateDesc.
  ///
  /// In zh, this message translates to:
  /// **'快速生成常用围栏形状，可继续手动调整'**
  String get fenceTemplateDesc;

  /// No description provided for @fenceTemplateRectangle.
  ///
  /// In zh, this message translates to:
  /// **'矩形区域'**
  String get fenceTemplateRectangle;

  /// No description provided for @fenceTemplateCircle.
  ///
  /// In zh, this message translates to:
  /// **'圆形区域'**
  String get fenceTemplateCircle;

  /// No description provided for @fenceLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'围栏加载失败'**
  String get fenceLoadFailed;

  /// No description provided for @fenceBoundaryMinPoints.
  ///
  /// In zh, this message translates to:
  /// **'边界至少需要 3 个点'**
  String get fenceBoundaryMinPoints;

  /// No description provided for @fenceBoundaryNoDuplicates.
  ///
  /// In zh, this message translates to:
  /// **'边界不能有连续重复点'**
  String get fenceBoundaryNoDuplicates;

  /// No description provided for @fenceBoundaryAreaPositive.
  ///
  /// In zh, this message translates to:
  /// **'边界面积必须大于 0'**
  String get fenceBoundaryAreaPositive;

  /// No description provided for @fenceBoundaryNoSelfIntersect.
  ///
  /// In zh, this message translates to:
  /// **'边界不能自交'**
  String get fenceBoundaryNoSelfIntersect;

  /// No description provided for @fenceUnnamed.
  ///
  /// In zh, this message translates to:
  /// **'未命名'**
  String get fenceUnnamed;

  /// No description provided for @alertCenterTitle.
  ///
  /// In zh, this message translates to:
  /// **'告警中心'**
  String get alertCenterTitle;

  /// No description provided for @alertCenterDesc.
  ///
  /// In zh, this message translates to:
  /// **'聚焦围栏越界、设备低电、信号丢失三类 P0 告警。'**
  String get alertCenterDesc;

  /// No description provided for @alertChipFenceBreach.
  ///
  /// In zh, this message translates to:
  /// **'越界告警'**
  String get alertChipFenceBreach;

  /// No description provided for @alertChipBatteryLow.
  ///
  /// In zh, this message translates to:
  /// **'电池低电'**
  String get alertChipBatteryLow;

  /// No description provided for @alertChipSignalLost.
  ///
  /// In zh, this message translates to:
  /// **'信号丢失'**
  String get alertChipSignalLost;

  /// No description provided for @alertStageActive.
  ///
  /// In zh, this message translates to:
  /// **'活跃'**
  String get alertStageActive;

  /// No description provided for @alertStageDismissed.
  ///
  /// In zh, this message translates to:
  /// **'已忽略'**
  String get alertStageDismissed;

  /// No description provided for @alertStageAutoResolved.
  ///
  /// In zh, this message translates to:
  /// **'已自动解除'**
  String get alertStageAutoResolved;

  /// No description provided for @alertP0FenceBreachDetail.
  ///
  /// In zh, this message translates to:
  /// **'耳标-001 · 北区围栏 · 距边界 24m'**
  String get alertP0FenceBreachDetail;

  /// No description provided for @alertP0BatteryLowDetail.
  ///
  /// In zh, this message translates to:
  /// **'设备-045 · 电量 12% · 建议今日更换'**
  String get alertP0BatteryLowDetail;

  /// No description provided for @alertP0SignalLostDetail.
  ///
  /// In zh, this message translates to:
  /// **'耳标-023 · 失联 18 分钟 · 最后位置东坡'**
  String get alertP0SignalLostDetail;

  /// No description provided for @b2bTabKpi.
  ///
  /// In zh, this message translates to:
  /// **'KPI 看板'**
  String get b2bTabKpi;

  /// No description provided for @b2bTabAlertActivity.
  ///
  /// In zh, this message translates to:
  /// **'告警动态'**
  String get b2bTabAlertActivity;

  /// No description provided for @b2bStatSubFarms.
  ///
  /// In zh, this message translates to:
  /// **'旗下牧场'**
  String get b2bStatSubFarms;

  /// No description provided for @b2bStatLivestockTotal.
  ///
  /// In zh, this message translates to:
  /// **'牲畜总数'**
  String get b2bStatLivestockTotal;

  /// No description provided for @b2bStatWorkers.
  ///
  /// In zh, this message translates to:
  /// **'总牧工'**
  String get b2bStatWorkers;

  /// No description provided for @b2bStatDeviceOnlineRate.
  ///
  /// In zh, this message translates to:
  /// **'设备在线率'**
  String get b2bStatDeviceOnlineRate;

  /// No description provided for @b2bStatDeviceTotal.
  ///
  /// In zh, this message translates to:
  /// **'设备总数'**
  String get b2bStatDeviceTotal;

  /// No description provided for @b2bNavLinkDevices.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get b2bNavLinkDevices;

  /// No description provided for @b2bNavLinkContracts.
  ///
  /// In zh, this message translates to:
  /// **'合同'**
  String get b2bNavLinkContracts;

  /// No description provided for @b2bNavLinkRevenue.
  ///
  /// In zh, this message translates to:
  /// **'对账'**
  String get b2bNavLinkRevenue;

  /// No description provided for @b2bContractActive.
  ///
  /// In zh, this message translates to:
  /// **'合同有效'**
  String get b2bContractActive;

  /// No description provided for @b2bContractPendingRenew.
  ///
  /// In zh, this message translates to:
  /// **'合同待续'**
  String get b2bContractPendingRenew;

  /// No description provided for @b2bUnknownFarm.
  ///
  /// In zh, this message translates to:
  /// **'未知牧场'**
  String get b2bUnknownFarm;

  /// No description provided for @b2bAlertTypeDefault.
  ///
  /// In zh, this message translates to:
  /// **'告警'**
  String get b2bAlertTypeDefault;

  /// No description provided for @b2bAlertTypeFenceBreach.
  ///
  /// In zh, this message translates to:
  /// **'围栏越界'**
  String get b2bAlertTypeFenceBreach;

  /// No description provided for @b2bAlertTypeHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康异常'**
  String get b2bAlertTypeHealth;

  /// No description provided for @b2bAlertTypeDeviceOffline.
  ///
  /// In zh, this message translates to:
  /// **'设备离线'**
  String get b2bAlertTypeDeviceOffline;

  /// No description provided for @b2bLivestockLabel.
  ///
  /// In zh, this message translates to:
  /// **'牲畜 #{id}'**
  String b2bLivestockLabel(String id);

  /// No description provided for @alertFilterPending.
  ///
  /// In zh, this message translates to:
  /// **'未处理'**
  String get alertFilterPending;

  /// No description provided for @alertFilterHandled.
  ///
  /// In zh, this message translates to:
  /// **'已处理'**
  String get alertFilterHandled;

  /// No description provided for @feverCurrentTemp.
  ///
  /// In zh, this message translates to:
  /// **'当前温度'**
  String get feverCurrentTemp;

  /// No description provided for @feverBaselineTemp.
  ///
  /// In zh, this message translates to:
  /// **'基线温度'**
  String get feverBaselineTemp;

  /// No description provided for @feverStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get feverStatus;

  /// No description provided for @feverCapabilityNote.
  ///
  /// In zh, this message translates to:
  /// **'系统能通知你体温异常，需线下排查确认原因'**
  String get feverCapabilityNote;

  /// No description provided for @feverDurationChartTitle.
  ///
  /// In zh, this message translates to:
  /// **'发热持续时长分析'**
  String get feverDurationChartTitle;

  /// No description provided for @feverDurationChartSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'每日超阈值(>39.5°C)持续小时数'**
  String get feverDurationChartSubtitle;

  /// No description provided for @digestiveHeatmapTitle.
  ///
  /// In zh, this message translates to:
  /// **'24h 蠕动强度热力图'**
  String get digestiveHeatmapTitle;

  /// No description provided for @digestiveHeatmapSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'颜色越深 = 强度越低（异常区域高亮红色）'**
  String get digestiveHeatmapSubtitle;

  /// No description provided for @estrusLockedTitle.
  ///
  /// In zh, this message translates to:
  /// **'发情检测详情'**
  String get estrusLockedTitle;

  /// No description provided for @estrusCapabilityNote.
  ///
  /// In zh, this message translates to:
  /// **'系统能检测发情高分牲畜，建议人工确认'**
  String get estrusCapabilityNote;

  /// No description provided for @metricScore.
  ///
  /// In zh, this message translates to:
  /// **'评分'**
  String get metricScore;

  /// No description provided for @metricStepIncrease.
  ///
  /// In zh, this message translates to:
  /// **'步数增幅'**
  String get metricStepIncrease;

  /// No description provided for @metricTempDelta.
  ///
  /// In zh, this message translates to:
  /// **'温差'**
  String get metricTempDelta;

  /// No description provided for @epidemicContactTitle.
  ///
  /// In zh, this message translates to:
  /// **'疫情接触追踪'**
  String get epidemicContactTitle;

  /// No description provided for @epidemicContactLockedMsg.
  ///
  /// In zh, this message translates to:
  /// **'疫情接触追踪需要 Premium 及以上订阅'**
  String get epidemicContactLockedMsg;

  /// No description provided for @epidemicContactUpgrade.
  ///
  /// In zh, this message translates to:
  /// **'升级到 Premium'**
  String get epidemicContactUpgrade;

  /// No description provided for @epidemicNoContacts.
  ///
  /// In zh, this message translates to:
  /// **'暂无接触记录'**
  String get epidemicNoContacts;

  /// No description provided for @epidemicSourceInfected.
  ///
  /// In zh, this message translates to:
  /// **'已确认染病'**
  String get epidemicSourceInfected;

  /// No description provided for @epidemicNotMarked.
  ///
  /// In zh, this message translates to:
  /// **'未标记'**
  String get epidemicNotMarked;

  /// No description provided for @epidemicMarkedAt.
  ///
  /// In zh, this message translates to:
  /// **'标记时间'**
  String get epidemicMarkedAt;

  /// No description provided for @epidemicUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知'**
  String get epidemicUnknown;

  /// No description provided for @epidemicRiskFormula.
  ///
  /// In zh, this message translates to:
  /// **'风险评分 = 时间衰减(40%) + 接触距离(35%) + 持续时长(25%)。≥70高风险，40-69中风险，<40低风险。'**
  String get epidemicRiskFormula;

  /// No description provided for @epidemicNetworkGraph.
  ///
  /// In zh, this message translates to:
  /// **'接触链拓扑图'**
  String get epidemicNetworkGraph;

  /// No description provided for @riskHigh.
  ///
  /// In zh, this message translates to:
  /// **'高风险'**
  String get riskHigh;

  /// No description provided for @riskMedium.
  ///
  /// In zh, this message translates to:
  /// **'中风险'**
  String get riskMedium;

  /// No description provided for @riskLow.
  ///
  /// In zh, this message translates to:
  /// **'低风险'**
  String get riskLow;

  /// No description provided for @contactWindow24h.
  ///
  /// In zh, this message translates to:
  /// **'24小时内接触'**
  String get contactWindow24h;

  /// No description provided for @contactWindow48h.
  ///
  /// In zh, this message translates to:
  /// **'48小时内接触'**
  String get contactWindow48h;

  /// No description provided for @contactWindow72h.
  ///
  /// In zh, this message translates to:
  /// **'72小时内接触'**
  String get contactWindow72h;

  /// No description provided for @contactCountSuffix.
  ///
  /// In zh, this message translates to:
  /// **'头'**
  String get contactCountSuffix;

  /// No description provided for @contactScoreLabel.
  ///
  /// In zh, this message translates to:
  /// **'评分'**
  String get contactScoreLabel;

  /// No description provided for @contactDistance.
  ///
  /// In zh, this message translates to:
  /// **'距离'**
  String get contactDistance;

  /// No description provided for @contactDuration.
  ///
  /// In zh, this message translates to:
  /// **'持续'**
  String get contactDuration;

  /// No description provided for @contactFactorTime.
  ///
  /// In zh, this message translates to:
  /// **'时间'**
  String get contactFactorTime;

  /// No description provided for @contactFactorDistance.
  ///
  /// In zh, this message translates to:
  /// **'距离'**
  String get contactFactorDistance;

  /// No description provided for @contactFactorDuration.
  ///
  /// In zh, this message translates to:
  /// **'时长'**
  String get contactFactorDuration;

  /// No description provided for @epidemicContactNote.
  ///
  /// In zh, this message translates to:
  /// **'基于GPS轨迹时空交叉分析，自动识别72小时内与染病牲畜密切接触的个体并评估感染风险。'**
  String get epidemicContactNote;

  /// No description provided for @viewContactTracing.
  ///
  /// In zh, this message translates to:
  /// **'查看接触追踪详情'**
  String get viewContactTracing;

  /// No description provided for @epidemicWorkbenchSynced.
  ///
  /// In zh, this message translates to:
  /// **'风险模型 {hours}h · 同步 {time}'**
  String epidemicWorkbenchSynced(int hours, String time);

  /// No description provided for @epidemicTabDisposition.
  ///
  /// In zh, this message translates to:
  /// **'处置'**
  String get epidemicTabDisposition;

  /// No description provided for @epidemicTabRecords.
  ///
  /// In zh, this message translates to:
  /// **'记录'**
  String get epidemicTabRecords;

  /// No description provided for @epidemicTabNetwork.
  ///
  /// In zh, this message translates to:
  /// **'链路'**
  String get epidemicTabNetwork;

  /// No description provided for @epidemicSuspectedSource.
  ///
  /// In zh, this message translates to:
  /// **'疑似源头'**
  String get epidemicSuspectedSource;

  /// No description provided for @epidemicContactLivestockCount.
  ///
  /// In zh, this message translates to:
  /// **'接触牛只'**
  String get epidemicContactLivestockCount;

  /// No description provided for @epidemicCriticalDispositionCount.
  ///
  /// In zh, this message translates to:
  /// **'一级处置'**
  String get epidemicCriticalDispositionCount;

  /// No description provided for @epidemicMostRecentContact.
  ///
  /// In zh, this message translates to:
  /// **'最近接触'**
  String get epidemicMostRecentContact;

  /// No description provided for @epidemicMinutesShort.
  ///
  /// In zh, this message translates to:
  /// **'min'**
  String get epidemicMinutesShort;

  /// No description provided for @epidemicDispositionQueueTitle.
  ///
  /// In zh, this message translates to:
  /// **'处置分级队列'**
  String get epidemicDispositionQueueTitle;

  /// No description provided for @epidemicTierSortHint.
  ///
  /// In zh, this message translates to:
  /// **'先按处置等级，再按风险和时间'**
  String get epidemicTierSortHint;

  /// No description provided for @epidemicTierCritical.
  ///
  /// In zh, this message translates to:
  /// **'一级 · 立即隔离'**
  String get epidemicTierCritical;

  /// No description provided for @epidemicTierObservation.
  ///
  /// In zh, this message translates to:
  /// **'二级 · 重点观察'**
  String get epidemicTierObservation;

  /// No description provided for @epidemicTierTracking.
  ///
  /// In zh, this message translates to:
  /// **'三级 · 常规追踪'**
  String get epidemicTierTracking;

  /// No description provided for @epidemicTierArchive.
  ///
  /// In zh, this message translates to:
  /// **'四级 · 归档备查'**
  String get epidemicTierArchive;

  /// No description provided for @epidemicTierCriticalAction.
  ///
  /// In zh, this message translates to:
  /// **'2 小时内隔离并通知兽医'**
  String get epidemicTierCriticalAction;

  /// No description provided for @epidemicTierObservationAction.
  ///
  /// In zh, this message translates to:
  /// **'24 小时内完成健康复核'**
  String get epidemicTierObservationAction;

  /// No description provided for @epidemicTierTrackingAction.
  ///
  /// In zh, this message translates to:
  /// **'72 小时内持续核对接触'**
  String get epidemicTierTrackingAction;

  /// No description provided for @epidemicTierArchiveAction.
  ///
  /// In zh, this message translates to:
  /// **'暂无即时动作，保留证据'**
  String get epidemicTierArchiveAction;

  /// No description provided for @epidemicHeadSuffix.
  ///
  /// In zh, this message translates to:
  /// **'头'**
  String get epidemicHeadSuffix;

  /// No description provided for @epidemicLivestockLabel.
  ///
  /// In zh, this message translates to:
  /// **'牛只'**
  String get epidemicLivestockLabel;

  /// No description provided for @epidemicContactCattle.
  ///
  /// In zh, this message translates to:
  /// **'接触牛'**
  String get epidemicContactCattle;

  /// No description provided for @epidemicMaxRisk.
  ///
  /// In zh, this message translates to:
  /// **'最高风险'**
  String get epidemicMaxRisk;

  /// No description provided for @epidemicTemperature.
  ///
  /// In zh, this message translates to:
  /// **'体温'**
  String get epidemicTemperature;

  /// No description provided for @epidemicShowEvidence.
  ///
  /// In zh, this message translates to:
  /// **'接触证据 · {count} 条'**
  String epidemicShowEvidence(int count);

  /// No description provided for @epidemicHideEvidence.
  ///
  /// In zh, this message translates to:
  /// **'收起接触证据'**
  String get epidemicHideEvidence;

  /// No description provided for @epidemicLastSeenMinutes.
  ///
  /// In zh, this message translates to:
  /// **'最近接触 {minutes} 分钟前'**
  String epidemicLastSeenMinutes(int minutes);

  /// No description provided for @epidemicContactNetworkAction.
  ///
  /// In zh, this message translates to:
  /// **'传播链'**
  String get epidemicContactNetworkAction;

  /// No description provided for @epidemicActionIsolateVet.
  ///
  /// In zh, this message translates to:
  /// **'隔离并通知兽医'**
  String get epidemicActionIsolateVet;

  /// No description provided for @epidemicActionImmediateCheck.
  ///
  /// In zh, this message translates to:
  /// **'立即检查'**
  String get epidemicActionImmediateCheck;

  /// No description provided for @epidemicActionMarkObservation.
  ///
  /// In zh, this message translates to:
  /// **'标记观察'**
  String get epidemicActionMarkObservation;

  /// No description provided for @epidemicActionContinueTracing.
  ///
  /// In zh, this message translates to:
  /// **'继续追踪'**
  String get epidemicActionContinueTracing;

  /// No description provided for @epidemicActionArchive.
  ///
  /// In zh, this message translates to:
  /// **'归档备查'**
  String get epidemicActionArchive;

  /// No description provided for @epidemicRecordTriageTitle.
  ///
  /// In zh, this message translates to:
  /// **'接触记录分诊'**
  String get epidemicRecordTriageTitle;

  /// No description provided for @epidemicRiskSortHint.
  ///
  /// In zh, this message translates to:
  /// **'按风险分数排序'**
  String get epidemicRiskSortHint;

  /// No description provided for @epidemicWindowHours.
  ///
  /// In zh, this message translates to:
  /// **'{hours}h'**
  String epidemicWindowHours(int hours);

  /// No description provided for @epidemicWindowAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get epidemicWindowAll;

  /// No description provided for @epidemicDistance.
  ///
  /// In zh, this message translates to:
  /// **'距离'**
  String get epidemicDistance;

  /// No description provided for @epidemicDuration.
  ///
  /// In zh, this message translates to:
  /// **'持续'**
  String get epidemicDuration;

  /// No description provided for @epidemicDispositionByLivestock.
  ///
  /// In zh, this message translates to:
  /// **'按牛只处置'**
  String get epidemicDispositionByLivestock;

  /// No description provided for @epidemicFirstLayer.
  ///
  /// In zh, this message translates to:
  /// **'第一层接触'**
  String get epidemicFirstLayer;

  /// No description provided for @epidemicTapNodeHint.
  ///
  /// In zh, this message translates to:
  /// **'点击节点查看详情'**
  String get epidemicTapNodeHint;

  /// No description provided for @epidemicHighRiskPaths.
  ///
  /// In zh, this message translates to:
  /// **'高风险路径'**
  String get epidemicHighRiskPaths;

  /// No description provided for @epidemicSpreadHint.
  ///
  /// In zh, this message translates to:
  /// **'用于判断扩散方向'**
  String get epidemicSpreadHint;

  /// No description provided for @epidemicCumulativeRisk.
  ///
  /// In zh, this message translates to:
  /// **'累计风险'**
  String get epidemicCumulativeRisk;

  /// No description provided for @epidemicFactorFresh.
  ///
  /// In zh, this message translates to:
  /// **'24小时内'**
  String get epidemicFactorFresh;

  /// No description provided for @epidemicFactorRecent.
  ///
  /// In zh, this message translates to:
  /// **'48小时内'**
  String get epidemicFactorRecent;

  /// No description provided for @epidemicFactorNear.
  ///
  /// In zh, this message translates to:
  /// **'近距离'**
  String get epidemicFactorNear;

  /// No description provided for @epidemicFactorModerateDistance.
  ///
  /// In zh, this message translates to:
  /// **'中等距离'**
  String get epidemicFactorModerateDistance;

  /// No description provided for @epidemicFactorLongDuration.
  ///
  /// In zh, this message translates to:
  /// **'接触久'**
  String get epidemicFactorLongDuration;

  /// No description provided for @epidemicFactorMediumDuration.
  ///
  /// In zh, this message translates to:
  /// **'中等时长'**
  String get epidemicFactorMediumDuration;

  /// No description provided for @epidemicReasonDirectSource.
  ///
  /// In zh, this message translates to:
  /// **'直接接触源头'**
  String get epidemicReasonDirectSource;

  /// No description provided for @epidemicReasonPathExposure.
  ///
  /// In zh, this message translates to:
  /// **'存在路径暴露'**
  String get epidemicReasonPathExposure;

  /// No description provided for @epidemicReasonHealthAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'健康异常'**
  String get epidemicReasonHealthAbnormal;

  /// No description provided for @epidemicFilter.
  ///
  /// In zh, this message translates to:
  /// **'筛选'**
  String get epidemicFilter;

  /// No description provided for @epidemicEmergencyReport.
  ///
  /// In zh, this message translates to:
  /// **'生成应急报告'**
  String get epidemicEmergencyReport;

  /// No description provided for @epidemicInvestigationReport.
  ///
  /// In zh, this message translates to:
  /// **'生成调查报告'**
  String get epidemicInvestigationReport;

  /// No description provided for @livestockBreed.
  ///
  /// In zh, this message translates to:
  /// **'品种'**
  String get livestockBreed;

  /// No description provided for @livestockAgeMonthsLabel.
  ///
  /// In zh, this message translates to:
  /// **'月龄'**
  String get livestockAgeMonthsLabel;

  /// No description provided for @livestockAgeMonthsValue.
  ///
  /// In zh, this message translates to:
  /// **'{count} 个月'**
  String livestockAgeMonthsValue(int count);

  /// No description provided for @livestockWeight.
  ///
  /// In zh, this message translates to:
  /// **'体重'**
  String get livestockWeight;

  /// No description provided for @deviceBatteryValue.
  ///
  /// In zh, this message translates to:
  /// **'电量 {percent}%'**
  String deviceBatteryValue(int percent);

  /// No description provided for @deviceSignalValue.
  ///
  /// In zh, this message translates to:
  /// **'信号 {value}'**
  String deviceSignalValue(String value);

  /// No description provided for @livestockBodyTemp.
  ///
  /// In zh, this message translates to:
  /// **'体温'**
  String get livestockBodyTemp;

  /// No description provided for @livestockActivity.
  ///
  /// In zh, this message translates to:
  /// **'活动量'**
  String get livestockActivity;

  /// No description provided for @activityStatusNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get activityStatusNormal;

  /// No description provided for @activityStatusElevated.
  ///
  /// In zh, this message translates to:
  /// **'偏高'**
  String get activityStatusElevated;

  /// No description provided for @activityStatusLow.
  ///
  /// In zh, this message translates to:
  /// **'偏低'**
  String get activityStatusLow;

  /// No description provided for @activityStatusAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'异常'**
  String get activityStatusAbnormal;

  /// No description provided for @tempStatusNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get tempStatusNormal;

  /// No description provided for @tempStatusElevated.
  ///
  /// In zh, this message translates to:
  /// **'偏高'**
  String get tempStatusElevated;

  /// No description provided for @tempStatusFever.
  ///
  /// In zh, this message translates to:
  /// **'发热'**
  String get tempStatusFever;

  /// No description provided for @tempStatusCritical.
  ///
  /// In zh, this message translates to:
  /// **'危重'**
  String get tempStatusCritical;

  /// No description provided for @motilityStatusNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get motilityStatusNormal;

  /// No description provided for @motilityStatusLow.
  ///
  /// In zh, this message translates to:
  /// **'偏低'**
  String get motilityStatusLow;

  /// No description provided for @motilityStatusAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'异常'**
  String get motilityStatusAbnormal;

  /// No description provided for @livestockRumination.
  ///
  /// In zh, this message translates to:
  /// **'反刍频率'**
  String get livestockRumination;

  /// No description provided for @livestockRuminationValue.
  ///
  /// In zh, this message translates to:
  /// **'{value} 次/分'**
  String livestockRuminationValue(String value);

  /// No description provided for @feverLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'体温数据加载失败'**
  String get feverLoadFailed;

  /// No description provided for @feverNoRecords.
  ///
  /// In zh, this message translates to:
  /// **'暂无体温记录'**
  String get feverNoRecords;

  /// No description provided for @feverLegendActual.
  ///
  /// In zh, this message translates to:
  /// **'实测体温'**
  String get feverLegendActual;

  /// No description provided for @feverLegendBaseline.
  ///
  /// In zh, this message translates to:
  /// **'基线参考'**
  String get feverLegendBaseline;

  /// No description provided for @estrusLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'发情数据加载失败'**
  String get estrusLoadFailed;

  /// No description provided for @estrusNoScores.
  ///
  /// In zh, this message translates to:
  /// **'暂无发情评分'**
  String get estrusNoScores;

  /// No description provided for @estrusLegendScore.
  ///
  /// In zh, this message translates to:
  /// **'发情评分'**
  String get estrusLegendScore;

  /// No description provided for @estrusLegendThreshold.
  ///
  /// In zh, this message translates to:
  /// **'配种阈值'**
  String get estrusLegendThreshold;

  /// No description provided for @livestockLastLocation.
  ///
  /// In zh, this message translates to:
  /// **'最近位置：{location}'**
  String livestockLastLocation(String location);

  /// No description provided for @aiAnomalyTitle.
  ///
  /// In zh, this message translates to:
  /// **'AI 异常检测'**
  String get aiAnomalyTitle;

  /// No description provided for @aiAnomalyScoreLabel.
  ///
  /// In zh, this message translates to:
  /// **'异常指数'**
  String get aiAnomalyScoreLabel;

  /// No description provided for @aiAnomalyTypeNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get aiAnomalyTypeNormal;

  /// No description provided for @aiAnomalyTypeCircadian.
  ///
  /// In zh, this message translates to:
  /// **'节律紊乱'**
  String get aiAnomalyTypeCircadian;

  /// No description provided for @aiAnomalyTypeAbrupt.
  ///
  /// In zh, this message translates to:
  /// **'突变'**
  String get aiAnomalyTypeAbrupt;

  /// No description provided for @aiAnomalyTypeMultivariate.
  ///
  /// In zh, this message translates to:
  /// **'多维联合异常'**
  String get aiAnomalyTypeMultivariate;

  /// No description provided for @aiAnomalyNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无异常数据'**
  String get aiAnomalyNoData;

  /// No description provided for @aiAnomalyEffSamples.
  ///
  /// In zh, this message translates to:
  /// **'有效样本'**
  String get aiAnomalyEffSamples;

  /// No description provided for @aiAnomalyAssessedAt.
  ///
  /// In zh, this message translates to:
  /// **'评估方式'**
  String get aiAnomalyAssessedAt;

  /// No description provided for @aiAnomalyViewHistory.
  ///
  /// In zh, this message translates to:
  /// **'异常指数趋势'**
  String get aiAnomalyViewHistory;

  /// No description provided for @aiAnomalyAlertThreshold.
  ///
  /// In zh, this message translates to:
  /// **'告警阈值'**
  String get aiAnomalyAlertThreshold;

  /// No description provided for @aiAnomalyRuleAlerts.
  ///
  /// In zh, this message translates to:
  /// **'规则告警'**
  String get aiAnomalyRuleAlerts;

  /// No description provided for @aiAnomalyAiAlerts.
  ///
  /// In zh, this message translates to:
  /// **'AI 异常'**
  String get aiAnomalyAiAlerts;

  /// No description provided for @aiAnomalyOverview.
  ///
  /// In zh, this message translates to:
  /// **'AI 异常概览'**
  String get aiAnomalyOverview;

  /// No description provided for @aiAnomalyAvgScore.
  ///
  /// In zh, this message translates to:
  /// **'平均指数'**
  String get aiAnomalyAvgScore;

  /// No description provided for @aiAnomalyAnomalyCount.
  ///
  /// In zh, this message translates to:
  /// **'异常数量'**
  String get aiAnomalyAnomalyCount;

  /// No description provided for @livestockListTitle.
  ///
  /// In zh, this message translates to:
  /// **'牲畜管理'**
  String get livestockListTitle;

  /// No description provided for @livestockSearchResult.
  ///
  /// In zh, this message translates to:
  /// **'搜索结果：{total} 条'**
  String livestockSearchResult(Object total);

  /// No description provided for @livestockShowAll.
  ///
  /// In zh, this message translates to:
  /// **'查看全部'**
  String get livestockShowAll;

  /// No description provided for @livestockSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索编号或品种'**
  String get livestockSearchHint;

  /// No description provided for @livestockEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无牲畜'**
  String get livestockEmpty;

  /// No description provided for @livestockSearchEmpty.
  ///
  /// In zh, this message translates to:
  /// **'未找到匹配的牲畜'**
  String get livestockSearchEmpty;

  /// No description provided for @livestockPaginationInfo.
  ///
  /// In zh, this message translates to:
  /// **'第 {currentPage} / {totalPages} 页，共 {total} 条'**
  String livestockPaginationInfo(
    Object currentPage,
    Object totalPages,
    Object total,
  );

  /// No description provided for @livestockAddNew.
  ///
  /// In zh, this message translates to:
  /// **'新增牲畜'**
  String get livestockAddNew;

  /// No description provided for @livestockEdit.
  ///
  /// In zh, this message translates to:
  /// **'编辑牲畜'**
  String get livestockEdit;

  /// No description provided for @livestockFormFieldCode.
  ///
  /// In zh, this message translates to:
  /// **'编号'**
  String get livestockFormFieldCode;

  /// No description provided for @livestockFormFieldBreed.
  ///
  /// In zh, this message translates to:
  /// **'品种'**
  String get livestockFormFieldBreed;

  /// No description provided for @livestockFormFieldGender.
  ///
  /// In zh, this message translates to:
  /// **'性别'**
  String get livestockFormFieldGender;

  /// No description provided for @livestockFormFieldBirthDate.
  ///
  /// In zh, this message translates to:
  /// **'出生日期'**
  String get livestockFormFieldBirthDate;

  /// No description provided for @livestockFormFieldWeight.
  ///
  /// In zh, this message translates to:
  /// **'体重'**
  String get livestockFormFieldWeight;

  /// No description provided for @livestockCreateSuccess.
  ///
  /// In zh, this message translates to:
  /// **'牲畜创建成功'**
  String get livestockCreateSuccess;

  /// No description provided for @livestockUpdateSuccess.
  ///
  /// In zh, this message translates to:
  /// **'牲畜更新成功'**
  String get livestockUpdateSuccess;

  /// No description provided for @livestockBreedAngus.
  ///
  /// In zh, this message translates to:
  /// **'安格斯'**
  String get livestockBreedAngus;

  /// No description provided for @livestockBreedWagyu.
  ///
  /// In zh, this message translates to:
  /// **'和牛'**
  String get livestockBreedWagyu;

  /// No description provided for @livestockBreedSimmental.
  ///
  /// In zh, this message translates to:
  /// **'西门塔尔'**
  String get livestockBreedSimmental;

  /// No description provided for @livestockBreedLimousin.
  ///
  /// In zh, this message translates to:
  /// **'利木赞'**
  String get livestockBreedLimousin;

  /// No description provided for @livestockBreedOther.
  ///
  /// In zh, this message translates to:
  /// **'其他'**
  String get livestockBreedOther;

  /// No description provided for @livestockGenderMale.
  ///
  /// In zh, this message translates to:
  /// **'公'**
  String get livestockGenderMale;

  /// No description provided for @livestockGenderFemale.
  ///
  /// In zh, this message translates to:
  /// **'母'**
  String get livestockGenderFemale;

  /// No description provided for @deviceRegisterTitle.
  ///
  /// In zh, this message translates to:
  /// **'注册设备'**
  String get deviceRegisterTitle;

  /// No description provided for @deviceEditTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑设备'**
  String get deviceEditTitle;

  /// No description provided for @deviceFormFieldCode.
  ///
  /// In zh, this message translates to:
  /// **'设备编号'**
  String get deviceFormFieldCode;

  /// No description provided for @deviceFormFieldDevEui.
  ///
  /// In zh, this message translates to:
  /// **'LoRa EUI（选填）'**
  String get deviceFormFieldDevEui;

  /// No description provided for @deviceRegisterSuccess.
  ///
  /// In zh, this message translates to:
  /// **'设备注册成功'**
  String get deviceRegisterSuccess;

  /// No description provided for @deviceUpdateSuccess.
  ///
  /// In zh, this message translates to:
  /// **'设备更新成功'**
  String get deviceUpdateSuccess;

  /// No description provided for @installBindDevice.
  ///
  /// In zh, this message translates to:
  /// **'绑定设备'**
  String get installBindDevice;

  /// No description provided for @installSelectDevice.
  ///
  /// In zh, this message translates to:
  /// **'选择设备'**
  String get installSelectDevice;

  /// No description provided for @installNoAvailableDevices.
  ///
  /// In zh, this message translates to:
  /// **'没有可用设备'**
  String get installNoAvailableDevices;

  /// No description provided for @installSuccess.
  ///
  /// In zh, this message translates to:
  /// **'安装成功'**
  String get installSuccess;

  /// No description provided for @installSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索设备名称 / 设备号 / EUI'**
  String get installSearchHint;

  /// No description provided for @installNoSearchMatch.
  ///
  /// In zh, this message translates to:
  /// **'无匹配设备'**
  String get installNoSearchMatch;

  /// No description provided for @installUnbind.
  ///
  /// In zh, this message translates to:
  /// **'解绑'**
  String get installUnbind;

  /// No description provided for @installUnbindConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认解绑？'**
  String get installUnbindConfirmTitle;

  /// No description provided for @installUnbindConfirmMsg.
  ///
  /// In zh, this message translates to:
  /// **'确定要将设备 {deviceName} 与该牲畜解绑吗？解绑后设备可重新绑定到其他牲畜。'**
  String installUnbindConfirmMsg(String deviceName);

  /// No description provided for @installUnbindSuccess.
  ///
  /// In zh, this message translates to:
  /// **'解绑成功'**
  String get installUnbindSuccess;

  /// No description provided for @livestockNoDeviceBound.
  ///
  /// In zh, this message translates to:
  /// **'未绑定设备'**
  String get livestockNoDeviceBound;

  /// No description provided for @livestockDeleteConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认删除？'**
  String get livestockDeleteConfirmTitle;

  /// No description provided for @livestockDeleteConfirmMsg.
  ///
  /// In zh, this message translates to:
  /// **'删除后将无法恢复。'**
  String get livestockDeleteConfirmMsg;

  /// No description provided for @livestockDeleteDeviceUnbind.
  ///
  /// In zh, this message translates to:
  /// **'设备 {deviceName} 将自动解绑'**
  String livestockDeleteDeviceUnbind(String deviceName);

  /// No description provided for @livestockDeleteArchiveNote.
  ///
  /// In zh, this message translates to:
  /// **'历史健康数据和轨迹将归档保留'**
  String get livestockDeleteArchiveNote;

  /// No description provided for @livestockDeleted.
  ///
  /// In zh, this message translates to:
  /// **'已删除，设备已自动解绑'**
  String get livestockDeleted;

  /// No description provided for @livestockSiteInfoLabel.
  ///
  /// In zh, this message translates to:
  /// **'所属预警区域'**
  String get livestockSiteInfoLabel;

  /// No description provided for @livestockSiteUnassignedValue.
  ///
  /// In zh, this message translates to:
  /// **'未分配'**
  String get livestockSiteUnassignedValue;

  /// No description provided for @livestockSiteAssignAction.
  ///
  /// In zh, this message translates to:
  /// **'分配区域'**
  String get livestockSiteAssignAction;

  /// No description provided for @livestockSiteChangeAction.
  ///
  /// In zh, this message translates to:
  /// **'更换区域'**
  String get livestockSiteChangeAction;

  /// No description provided for @livestockSiteRemoveAction.
  ///
  /// In zh, this message translates to:
  /// **'移出区域'**
  String get livestockSiteRemoveAction;

  /// No description provided for @livestockSiteSelectTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择预警区域'**
  String get livestockSiteSelectTitle;

  /// No description provided for @livestockSiteSelectNote.
  ///
  /// In zh, this message translates to:
  /// **'仅显示启用中的预警区域'**
  String get livestockSiteSelectNote;

  /// No description provided for @livestockSiteSelectEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无可用预警区域'**
  String get livestockSiteSelectEmpty;

  /// No description provided for @livestockSiteCurrentTag.
  ///
  /// In zh, this message translates to:
  /// **'当前'**
  String get livestockSiteCurrentTag;

  /// No description provided for @livestockSiteRemoveConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'移出预警区域？'**
  String get livestockSiteRemoveConfirmTitle;

  /// No description provided for @livestockSiteRemoveConfirmMsg.
  ///
  /// In zh, this message translates to:
  /// **'确定要将该牲畜移出当前预警区域吗？移出后其进行中的围栏告警会立即收口。'**
  String get livestockSiteRemoveConfirmMsg;

  /// No description provided for @livestockSiteAssignSuccess.
  ///
  /// In zh, this message translates to:
  /// **'已分配到预警区域'**
  String get livestockSiteAssignSuccess;

  /// No description provided for @livestockSiteRemoveSuccess.
  ///
  /// In zh, this message translates to:
  /// **'已移出预警区域'**
  String get livestockSiteRemoveSuccess;

  /// No description provided for @livestockSiteAddLivestock.
  ///
  /// In zh, this message translates to:
  /// **'添加牲畜到本区域'**
  String get livestockSiteAddLivestock;

  /// No description provided for @livestockSitePickTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择要添加的牲畜'**
  String get livestockSitePickTitle;

  /// No description provided for @livestockSitePickSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索耳标号'**
  String get livestockSitePickSearchHint;

  /// No description provided for @livestockSitePickNoMatch.
  ///
  /// In zh, this message translates to:
  /// **'无匹配牲畜'**
  String get livestockSitePickNoMatch;

  /// No description provided for @livestockSitePickEmpty.
  ///
  /// In zh, this message translates to:
  /// **'本牧场暂无其他牲畜'**
  String get livestockSitePickEmpty;

  /// No description provided for @livestockSitePickCurrentSite.
  ///
  /// In zh, this message translates to:
  /// **'当前：{siteName}'**
  String livestockSitePickCurrentSite(String siteName);

  /// No description provided for @livestockSiteAddSelected.
  ///
  /// In zh, this message translates to:
  /// **'添加所选 {count} 头'**
  String livestockSiteAddSelected(int count);

  /// No description provided for @livestockSiteAddSuccess.
  ///
  /// In zh, this message translates to:
  /// **'已添加 {count} 头牲畜到本区域'**
  String livestockSiteAddSuccess(int count);

  /// No description provided for @livestockTrajectoryTitle.
  ///
  /// In zh, this message translates to:
  /// **'移动轨迹'**
  String get livestockTrajectoryTitle;

  /// No description provided for @livestockTrajectoryPoints.
  ///
  /// In zh, this message translates to:
  /// **'轨迹点数'**
  String get livestockTrajectoryPoints;

  /// No description provided for @livestockTrajectoryDistance.
  ///
  /// In zh, this message translates to:
  /// **'移动距离'**
  String get livestockTrajectoryDistance;

  /// No description provided for @livestockTrajectoryRange.
  ///
  /// In zh, this message translates to:
  /// **'活动范围'**
  String get livestockTrajectoryRange;

  /// No description provided for @livestockTrajectoryEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无轨迹数据'**
  String get livestockTrajectoryEmpty;

  /// No description provided for @livestockTrajectoryNoGps.
  ///
  /// In zh, this message translates to:
  /// **'请先绑定 GPS 设备'**
  String get livestockTrajectoryNoGps;

  /// No description provided for @livestockTrajectoryCurrentTime.
  ///
  /// In zh, this message translates to:
  /// **'当前'**
  String get livestockTrajectoryCurrentTime;

  /// No description provided for @livestockTrajectoryRange24h.
  ///
  /// In zh, this message translates to:
  /// **'最近24小时'**
  String get livestockTrajectoryRange24h;

  /// No description provided for @livestockTrajectoryRange7d.
  ///
  /// In zh, this message translates to:
  /// **'最近7天'**
  String get livestockTrajectoryRange7d;

  /// No description provided for @livestockTrajectoryRange30d.
  ///
  /// In zh, this message translates to:
  /// **'最近30天'**
  String get livestockTrajectoryRange30d;

  /// No description provided for @livestockTrajectoryRangeCustom.
  ///
  /// In zh, this message translates to:
  /// **'自定义日期'**
  String get livestockTrajectoryRangeCustom;

  /// No description provided for @livestockTrajectoryRangeCustomDates.
  ///
  /// In zh, this message translates to:
  /// **'{start} ~ {end}'**
  String livestockTrajectoryRangeCustomDates(Object start, Object end);

  /// No description provided for @livestockTrajectoryFollow.
  ///
  /// In zh, this message translates to:
  /// **'跟随'**
  String get livestockTrajectoryFollow;

  /// No description provided for @livestockTrajectoryFitAll.
  ///
  /// In zh, this message translates to:
  /// **'全览'**
  String get livestockTrajectoryFitAll;

  /// No description provided for @livestockTrajectoryPointUnit.
  ///
  /// In zh, this message translates to:
  /// **'点'**
  String get livestockTrajectoryPointUnit;

  /// No description provided for @livestockTrajectoryAccuracy.
  ///
  /// In zh, this message translates to:
  /// **'精度'**
  String get livestockTrajectoryAccuracy;

  /// No description provided for @livestockTrajectoryLoading.
  ///
  /// In zh, this message translates to:
  /// **'加载轨迹数据…'**
  String get livestockTrajectoryLoading;

  /// No description provided for @livestockTrajectoryPlay.
  ///
  /// In zh, this message translates to:
  /// **'播放'**
  String get livestockTrajectoryPlay;

  /// No description provided for @livestockTrajectoryPause.
  ///
  /// In zh, this message translates to:
  /// **'暂停'**
  String get livestockTrajectoryPause;

  /// No description provided for @trajectoryTrustedToggle.
  ///
  /// In zh, this message translates to:
  /// **'可信轨迹'**
  String get trajectoryTrustedToggle;

  /// No description provided for @trajectoryRawToggle.
  ///
  /// In zh, this message translates to:
  /// **'原始轨迹'**
  String get trajectoryRawToggle;

  /// No description provided for @livestockFormFieldCodeRequired.
  ///
  /// In zh, this message translates to:
  /// **'编号不能为空'**
  String get livestockFormFieldCodeRequired;

  /// No description provided for @livestockEditSyncNote.
  ///
  /// In zh, this message translates to:
  /// **'编号修改后，该牲畜在告警、轨迹、健康报告中的显示将同步更新'**
  String get livestockEditSyncNote;

  /// No description provided for @livestockGenderValueMale.
  ///
  /// In zh, this message translates to:
  /// **'雄'**
  String get livestockGenderValueMale;

  /// No description provided for @livestockGenderValueFemale.
  ///
  /// In zh, this message translates to:
  /// **'雌'**
  String get livestockGenderValueFemale;

  /// No description provided for @gpsQualityTitle.
  ///
  /// In zh, this message translates to:
  /// **'GPS 质量检查'**
  String get gpsQualityTitle;

  /// No description provided for @gpsQualityTabRtkCalibration.
  ///
  /// In zh, this message translates to:
  /// **'RTK 标定管理'**
  String get gpsQualityTabRtkCalibration;

  /// No description provided for @gpsQualityTabQualityReport.
  ///
  /// In zh, this message translates to:
  /// **'质量报告'**
  String get gpsQualityTabQualityReport;

  /// No description provided for @gpsQualityRtkPointList.
  ///
  /// In zh, this message translates to:
  /// **'RTK 真值点'**
  String get gpsQualityRtkPointList;

  /// No description provided for @gpsQualityRtkSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索位置、点位或坐标'**
  String get gpsQualityRtkSearchHint;

  /// No description provided for @gpsQualityRtkAllLocations.
  ///
  /// In zh, this message translates to:
  /// **'全部位置'**
  String get gpsQualityRtkAllLocations;

  /// No description provided for @gpsQualityRtkNoMatches.
  ///
  /// In zh, this message translates to:
  /// **'没有匹配的 RTK 真值点'**
  String get gpsQualityRtkNoMatches;

  /// No description provided for @gpsQualitySessionList.
  ///
  /// In zh, this message translates to:
  /// **'检验会话'**
  String get gpsQualitySessionList;

  /// No description provided for @gpsQualityAddRtkPoint.
  ///
  /// In zh, this message translates to:
  /// **'新增点位'**
  String get gpsQualityAddRtkPoint;

  /// No description provided for @gpsQualityAddSession.
  ///
  /// In zh, this message translates to:
  /// **'创建标定会话'**
  String get gpsQualityAddSession;

  /// No description provided for @gpsQualityLocationName.
  ///
  /// In zh, this message translates to:
  /// **'位置'**
  String get gpsQualityLocationName;

  /// No description provided for @gpsQualityPointLabel.
  ///
  /// In zh, this message translates to:
  /// **'点位编号'**
  String get gpsQualityPointLabel;

  /// No description provided for @gpsQualityLatitude.
  ///
  /// In zh, this message translates to:
  /// **'纬度'**
  String get gpsQualityLatitude;

  /// No description provided for @gpsQualityLongitude.
  ///
  /// In zh, this message translates to:
  /// **'经度'**
  String get gpsQualityLongitude;

  /// No description provided for @gpsQualityDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get gpsQualityDevice;

  /// No description provided for @gpsQualityStartTime.
  ///
  /// In zh, this message translates to:
  /// **'开始时间'**
  String get gpsQualityStartTime;

  /// No description provided for @gpsQualityEndTime.
  ///
  /// In zh, this message translates to:
  /// **'结束时间'**
  String get gpsQualityEndTime;

  /// No description provided for @gpsQualityStartedAtFutureError.
  ///
  /// In zh, this message translates to:
  /// **'开始时间不能在未来'**
  String get gpsQualityStartedAtFutureError;

  /// No description provided for @gpsQualityEndedAtFutureError.
  ///
  /// In zh, this message translates to:
  /// **'结束时间不能在未来；如需创建进行中的实时测试，请留空结束时间'**
  String get gpsQualityEndedAtFutureError;

  /// No description provided for @gpsQualityEndTimeHint.
  ///
  /// In zh, this message translates to:
  /// **'留空＝正在进行的实时测试（稍后点「结束」收尾）；填写过去时间＝补录历史会话，创建即出报告'**
  String get gpsQualityEndTimeHint;

  /// No description provided for @gpsQualityTimezoneHint.
  ///
  /// In zh, this message translates to:
  /// **'时区：{offset}（本机时间）'**
  String gpsQualityTimezoneHint(String offset);

  /// No description provided for @gpsQualityBatchCreate.
  ///
  /// In zh, this message translates to:
  /// **'批量创建标定会话'**
  String get gpsQualityBatchCreate;

  /// No description provided for @gpsQualityImportExcel.
  ///
  /// In zh, this message translates to:
  /// **'导入Excel'**
  String get gpsQualityImportExcel;

  /// No description provided for @gpsQualityDownloadTemplate.
  ///
  /// In zh, this message translates to:
  /// **'下载模板'**
  String get gpsQualityDownloadTemplate;

  /// No description provided for @gpsQualityAddRow.
  ///
  /// In zh, this message translates to:
  /// **'添加行'**
  String get gpsQualityAddRow;

  /// No description provided for @gpsQualityDeleteRow.
  ///
  /// In zh, this message translates to:
  /// **'删除'**
  String get gpsQualityDeleteRow;

  /// No description provided for @gpsQualityBatchCreateN.
  ///
  /// In zh, this message translates to:
  /// **'批量创建({n})'**
  String gpsQualityBatchCreateN(Object n);

  /// No description provided for @gpsQualityBatchResult.
  ///
  /// In zh, this message translates to:
  /// **'成功 {n} 条 / 失败 {m} 条'**
  String gpsQualityBatchResult(Object m, Object n);

  /// No description provided for @gpsQualityDeviceNotFound.
  ///
  /// In zh, this message translates to:
  /// **'设备不存在: {code}'**
  String gpsQualityDeviceNotFound(Object code);

  /// No description provided for @gpsQualityPointNotFound.
  ///
  /// In zh, this message translates to:
  /// **'点位不存在: {label}'**
  String gpsQualityPointNotFound(Object label);

  /// No description provided for @gpsQualityImportRows.
  ///
  /// In zh, this message translates to:
  /// **'已导入 {n} 行'**
  String gpsQualityImportRows(Object n);

  /// No description provided for @gpsQualitySelectRtkPointShort.
  ///
  /// In zh, this message translates to:
  /// **'点位'**
  String get gpsQualitySelectRtkPointShort;

  /// No description provided for @gpsQualitySelectDeviceShort.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get gpsQualitySelectDeviceShort;

  /// No description provided for @gpsQualityBatchProgress.
  ///
  /// In zh, this message translates to:
  /// **'正在创建 {done}/{total}...'**
  String gpsQualityBatchProgress(Object done, Object total);

  /// No description provided for @gpsQualityTemplateColumns.
  ///
  /// In zh, this message translates to:
  /// **'设备编码,RTK点位编号,开始时间(可选),结束时间(可选,留空=实时测试)'**
  String get gpsQualityTemplateColumns;

  /// No description provided for @gpsQualityBatchEmpty.
  ///
  /// In zh, this message translates to:
  /// **'请至少添加一行数据'**
  String get gpsQualityBatchEmpty;

  /// No description provided for @gpsQualityStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get gpsQualityStatus;

  /// No description provided for @gpsQualityStatusInProgress.
  ///
  /// In zh, this message translates to:
  /// **'进行中'**
  String get gpsQualityStatusInProgress;

  /// No description provided for @gpsQualityStatusCompleted.
  ///
  /// In zh, this message translates to:
  /// **'已完成'**
  String get gpsQualityStatusCompleted;

  /// No description provided for @gpsQualityStatusCanceled.
  ///
  /// In zh, this message translates to:
  /// **'已取消'**
  String get gpsQualityStatusCanceled;

  /// No description provided for @gpsQualityEndSession.
  ///
  /// In zh, this message translates to:
  /// **'结束'**
  String get gpsQualityEndSession;

  /// No description provided for @gpsQualityCancelSession.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get gpsQualityCancelSession;

  /// No description provided for @gpsQualityEndSessionConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认结束会话？结束后将自动计算统计结果。'**
  String get gpsQualityEndSessionConfirm;

  /// No description provided for @gpsQualitySelectRtkPoint.
  ///
  /// In zh, this message translates to:
  /// **'选择 RTK 点位'**
  String get gpsQualitySelectRtkPoint;

  /// No description provided for @gpsQualitySelectDevice.
  ///
  /// In zh, this message translates to:
  /// **'选择设备'**
  String get gpsQualitySelectDevice;

  /// No description provided for @gpsQualityReportTitle.
  ///
  /// In zh, this message translates to:
  /// **'质量报告'**
  String get gpsQualityReportTitle;

  /// No description provided for @gpsQualityComparisonTitle.
  ///
  /// In zh, this message translates to:
  /// **'多设备对比'**
  String get gpsQualityComparisonTitle;

  /// No description provided for @gpsQualityExcludeSuspect.
  ///
  /// In zh, this message translates to:
  /// **'排除疑似移动点'**
  String get gpsQualityExcludeSuspect;

  /// No description provided for @gpsQualityTotalPoints.
  ///
  /// In zh, this message translates to:
  /// **'总点数'**
  String get gpsQualityTotalPoints;

  /// No description provided for @gpsQualityEffectivePoints.
  ///
  /// In zh, this message translates to:
  /// **'有效点数'**
  String get gpsQualityEffectivePoints;

  /// No description provided for @gpsQualitySuspectPoints.
  ///
  /// In zh, this message translates to:
  /// **'疑似移动'**
  String get gpsQualitySuspectPoints;

  /// No description provided for @gpsQualityMeanError.
  ///
  /// In zh, this message translates to:
  /// **'平均偏差'**
  String get gpsQualityMeanError;

  /// No description provided for @gpsQualityP50.
  ///
  /// In zh, this message translates to:
  /// **'P50 中位偏差'**
  String get gpsQualityP50;

  /// No description provided for @gpsQualityP95.
  ///
  /// In zh, this message translates to:
  /// **'P95 抖动半径'**
  String get gpsQualityP95;

  /// No description provided for @gpsQualityP99.
  ///
  /// In zh, this message translates to:
  /// **'P99'**
  String get gpsQualityP99;

  /// No description provided for @gpsQualityMaxError.
  ///
  /// In zh, this message translates to:
  /// **'最大偏差'**
  String get gpsQualityMaxError;

  /// No description provided for @gpsQualityJitterDiameter.
  ///
  /// In zh, this message translates to:
  /// **'抖动直径'**
  String get gpsQualityJitterDiameter;

  /// No description provided for @gpsQualityOutlierCount.
  ///
  /// In zh, this message translates to:
  /// **'野点数'**
  String get gpsQualityOutlierCount;

  /// No description provided for @gpsQualityGradeExcellent.
  ///
  /// In zh, this message translates to:
  /// **'优秀'**
  String get gpsQualityGradeExcellent;

  /// No description provided for @gpsQualityGradeUsable.
  ///
  /// In zh, this message translates to:
  /// **'可用'**
  String get gpsQualityGradeUsable;

  /// No description provided for @gpsQualityGradeMarginal.
  ///
  /// In zh, this message translates to:
  /// **'勉强可用'**
  String get gpsQualityGradeMarginal;

  /// No description provided for @gpsQualityGradeUnavailable.
  ///
  /// In zh, this message translates to:
  /// **'不可用'**
  String get gpsQualityGradeUnavailable;

  /// No description provided for @gpsQualityGradeStandard.
  ///
  /// In zh, this message translates to:
  /// **'等级标准'**
  String get gpsQualityGradeStandard;

  /// No description provided for @gpsQualityGradeExcellentDesc.
  ///
  /// In zh, this message translates to:
  /// **'P95 ≤ 15m 且有效点 ≥ 20'**
  String get gpsQualityGradeExcellentDesc;

  /// No description provided for @gpsQualityGradeUsableDesc.
  ///
  /// In zh, this message translates to:
  /// **'P95 ≤ 25m 且有效点 ≥ 20'**
  String get gpsQualityGradeUsableDesc;

  /// No description provided for @gpsQualityGradeMarginalDesc.
  ///
  /// In zh, this message translates to:
  /// **'25m < P95 ≤ 40m 且有效点 ≥ 10'**
  String get gpsQualityGradeMarginalDesc;

  /// No description provided for @gpsQualityGradeUnavailableDesc.
  ///
  /// In zh, this message translates to:
  /// **'P95 > 40m 或有效点 < 10'**
  String get gpsQualityGradeUnavailableDesc;

  /// No description provided for @gpsQualityNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无数据'**
  String get gpsQualityNoData;

  /// No description provided for @gpsQualityNoGpsData.
  ///
  /// In zh, this message translates to:
  /// **'该设备在检测时段内未采集到有效 GPS 数据'**
  String get gpsQualityNoGpsData;

  /// No description provided for @gpsQualityNoGpsDataHint.
  ///
  /// In zh, this message translates to:
  /// **'设备遥测数据正常，但 GPS 坐标为 (0,0)，说明 GPS 模块可能未定位成功。请检查设备是否在室外、天线连接是否正常。'**
  String get gpsQualityNoGpsDataHint;

  /// No description provided for @gpsQualityViewTrajectory.
  ///
  /// In zh, this message translates to:
  /// **'查看轨迹'**
  String get gpsQualityViewTrajectory;

  /// No description provided for @gpsQualityScatterChart.
  ///
  /// In zh, this message translates to:
  /// **'静止 GPS 散点图'**
  String get gpsQualityScatterChart;

  /// No description provided for @gpsQualityErrorHistogram.
  ///
  /// In zh, this message translates to:
  /// **'偏差分布'**
  String get gpsQualityErrorHistogram;

  /// No description provided for @gpsQualityDistanceRange0to15.
  ///
  /// In zh, this message translates to:
  /// **'0-15m'**
  String get gpsQualityDistanceRange0to15;

  /// No description provided for @gpsQualityDistanceRange15to25.
  ///
  /// In zh, this message translates to:
  /// **'15-25m'**
  String get gpsQualityDistanceRange15to25;

  /// No description provided for @gpsQualityDistanceRange25to40.
  ///
  /// In zh, this message translates to:
  /// **'25-40m'**
  String get gpsQualityDistanceRange25to40;

  /// No description provided for @gpsQualityDistanceRangeOver40.
  ///
  /// In zh, this message translates to:
  /// **'>40m'**
  String get gpsQualityDistanceRangeOver40;

  /// No description provided for @gpsQualityCumulativeWithin25m.
  ///
  /// In zh, this message translates to:
  /// **'≤25m 累计'**
  String get gpsQualityCumulativeWithin25m;

  /// No description provided for @gpsQualityCumulativeWithin40m.
  ///
  /// In zh, this message translates to:
  /// **'≤40m 累计'**
  String get gpsQualityCumulativeWithin40m;

  /// No description provided for @gpsQualityCalibrationLocations.
  ///
  /// In zh, this message translates to:
  /// **'标定位置'**
  String get gpsQualityCalibrationLocations;

  /// No description provided for @gpsQualityRtkCoordinate.
  ///
  /// In zh, this message translates to:
  /// **'RTK 坐标'**
  String get gpsQualityRtkCoordinate;

  /// No description provided for @gpsQualityTestTime.
  ///
  /// In zh, this message translates to:
  /// **'测试时间'**
  String get gpsQualityTestTime;

  /// No description provided for @gpsQualityActions.
  ///
  /// In zh, this message translates to:
  /// **'操作'**
  String get gpsQualityActions;

  /// No description provided for @gpsQualityPointsUnit.
  ///
  /// In zh, this message translates to:
  /// **'个点位'**
  String get gpsQualityPointsUnit;

  /// No description provided for @gpsQualityCalibrated.
  ///
  /// In zh, this message translates to:
  /// **'标定'**
  String get gpsQualityCalibrated;

  /// No description provided for @gpsQualityPointUnitShort.
  ///
  /// In zh, this message translates to:
  /// **'点'**
  String get gpsQualityPointUnitShort;

  /// No description provided for @gpsQualitySessionUnitShort.
  ///
  /// In zh, this message translates to:
  /// **'会话'**
  String get gpsQualitySessionUnitShort;

  /// No description provided for @gpsQualityUncalibratedPointsUnit.
  ///
  /// In zh, this message translates to:
  /// **'个未标定点位'**
  String get gpsQualityUncalibratedPointsUnit;

  /// No description provided for @gpsQualityUncalibrated.
  ///
  /// In zh, this message translates to:
  /// **'未标定'**
  String get gpsQualityUncalibrated;

  /// No description provided for @gpsQualityCalibrate.
  ///
  /// In zh, this message translates to:
  /// **'标定'**
  String get gpsQualityCalibrate;

  /// No description provided for @gpsQualityNoSessionHint.
  ///
  /// In zh, this message translates to:
  /// **'暂无标定会话，点击「+ 创建标定会话」开始'**
  String get gpsQualityNoSessionHint;

  /// No description provided for @gpsQualityDelete.
  ///
  /// In zh, this message translates to:
  /// **'删除'**
  String get gpsQualityDelete;

  /// No description provided for @gpsQualityTipP50.
  ///
  /// In zh, this message translates to:
  /// **'偏差排序后第50百分位\n= 中位数，反映典型精度'**
  String get gpsQualityTipP50;

  /// No description provided for @gpsQualityTipP95.
  ///
  /// In zh, this message translates to:
  /// **'偏差排序后第95百分位\n围栏 STANDARD 档基准'**
  String get gpsQualityTipP95;

  /// No description provided for @gpsQualityTipMeanError.
  ///
  /// In zh, this message translates to:
  /// **'所有点到真值距离的\n算术平均'**
  String get gpsQualityTipMeanError;

  /// No description provided for @gpsQualityTipMaxError.
  ///
  /// In zh, this message translates to:
  /// **'离 RTK 真值最远的点'**
  String get gpsQualityTipMaxError;

  /// No description provided for @gpsQualityTipJitterDiameter.
  ///
  /// In zh, this message translates to:
  /// **'所有点两两 haversine 距离\n的最大值'**
  String get gpsQualityTipJitterDiameter;

  /// No description provided for @gpsQualityTipOutlier.
  ///
  /// In zh, this message translates to:
  /// **'偏差超过 max(P99, 3×P95, 30m) 的点'**
  String get gpsQualityTipOutlier;

  /// No description provided for @gpsQualityTipTotalPoints.
  ///
  /// In zh, this message translates to:
  /// **'会话时间窗口内有效 GPS 点总数'**
  String get gpsQualityTipTotalPoints;

  /// No description provided for @gpsQualityTipEffectivePoints.
  ///
  /// In zh, this message translates to:
  /// **'排除疑似移动点后的有效点数'**
  String get gpsQualityTipEffectivePoints;

  /// No description provided for @gpsQualityTipSuspectPoints.
  ///
  /// In zh, this message translates to:
  /// **'step_number > 0 的点数'**
  String get gpsQualityTipSuspectPoints;

  /// No description provided for @tenantListTitle.
  ///
  /// In zh, this message translates to:
  /// **'租户管理'**
  String get tenantListTitle;

  /// No description provided for @authModeHosted.
  ///
  /// In zh, this message translates to:
  /// **'云端托管版'**
  String get authModeHosted;

  /// No description provided for @authModeOnprem.
  ///
  /// In zh, this message translates to:
  /// **'地端独立部署'**
  String get authModeOnprem;

  /// No description provided for @authModeOnpremValidSub.
  ///
  /// In zh, this message translates to:
  /// **'离线授权生效中'**
  String get authModeOnpremValidSub;

  /// No description provided for @authModePendingBanner.
  ///
  /// In zh, this message translates to:
  /// **'系统未激活：请先导入部署授权（.sllicense）。尚未开通？点击下方按钮复制登记信息并发给厂商。'**
  String get authModePendingBanner;

  /// No description provided for @authModeExpiredBanner.
  ///
  /// In zh, this message translates to:
  /// **'授权已到期：系统已降级为基础版，数据完整保留。请联系厂商签发续费授权。'**
  String get authModeExpiredBanner;

  /// No description provided for @authModeSuspendedBanner.
  ///
  /// In zh, this message translates to:
  /// **'授权已挂起：检测到授权异常（如时间回拨）。时间恢复正常并导入有效授权后自动解除。'**
  String get authModeSuspendedBanner;

  /// No description provided for @tenantListCreate.
  ///
  /// In zh, this message translates to:
  /// **'新建租户'**
  String get tenantListCreate;

  /// No description provided for @tenantDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'租户详情'**
  String get tenantDetailTitle;

  /// No description provided for @gpsQualityTabDynamicReport.
  ///
  /// In zh, this message translates to:
  /// **'动态检验'**
  String get gpsQualityTabDynamicReport;

  /// No description provided for @gpsQualityTestTypeStatic.
  ///
  /// In zh, this message translates to:
  /// **'静态'**
  String get gpsQualityTestTypeStatic;

  /// No description provided for @gpsQualityTestTypeDynamic.
  ///
  /// In zh, this message translates to:
  /// **'动态'**
  String get gpsQualityTestTypeDynamic;

  /// No description provided for @gpsQualityTestType.
  ///
  /// In zh, this message translates to:
  /// **'检验类型'**
  String get gpsQualityTestType;

  /// No description provided for @gpsQualityRouteList.
  ///
  /// In zh, this message translates to:
  /// **'检验路线'**
  String get gpsQualityRouteList;

  /// No description provided for @gpsQualityAddRoute.
  ///
  /// In zh, this message translates to:
  /// **'新增路线'**
  String get gpsQualityAddRoute;

  /// No description provided for @gpsQualityRouteName.
  ///
  /// In zh, this message translates to:
  /// **'路线名称'**
  String get gpsQualityRouteName;

  /// No description provided for @gpsQualityRouteDescription.
  ///
  /// In zh, this message translates to:
  /// **'路线描述'**
  String get gpsQualityRouteDescription;

  /// No description provided for @gpsQualityRoutePoints.
  ///
  /// In zh, this message translates to:
  /// **'路线点位'**
  String get gpsQualityRoutePoints;

  /// No description provided for @gpsQualitySelectRoute.
  ///
  /// In zh, this message translates to:
  /// **'选择路线'**
  String get gpsQualitySelectRoute;

  /// No description provided for @gpsQualitySelectRouteShort.
  ///
  /// In zh, this message translates to:
  /// **'路线'**
  String get gpsQualitySelectRouteShort;

  /// No description provided for @gpsQualityCreateDynamicTest.
  ///
  /// In zh, this message translates to:
  /// **'创建动态检验'**
  String get gpsQualityCreateDynamicTest;

  /// No description provided for @gpsQualityAddRoutePoint.
  ///
  /// In zh, this message translates to:
  /// **'添加点位'**
  String get gpsQualityAddRoutePoint;

  /// No description provided for @gpsQualityDynamicCoverage.
  ///
  /// In zh, this message translates to:
  /// **'覆盖率'**
  String get gpsQualityDynamicCoverage;

  /// No description provided for @gpsQualityDynamicMatched.
  ///
  /// In zh, this message translates to:
  /// **'已匹配'**
  String get gpsQualityDynamicMatched;

  /// No description provided for @gpsQualityDynamicMissed.
  ///
  /// In zh, this message translates to:
  /// **'未到达'**
  String get gpsQualityDynamicMissed;

  /// No description provided for @gpsQualityDynamicAmbiguous.
  ///
  /// In zh, this message translates to:
  /// **'歧义点'**
  String get gpsQualityDynamicAmbiguous;

  /// No description provided for @gpsQualityDynamicInOrder.
  ///
  /// In zh, this message translates to:
  /// **'时序合规'**
  String get gpsQualityDynamicInOrder;

  /// No description provided for @gpsQualityDynamicThreshold.
  ///
  /// In zh, this message translates to:
  /// **'匹配阈值（米）'**
  String get gpsQualityDynamicThreshold;

  /// No description provided for @gpsQualityDynamicSequenceNo.
  ///
  /// In zh, this message translates to:
  /// **'序号'**
  String get gpsQualityDynamicSequenceNo;

  /// No description provided for @gpsQualityDynamicError.
  ///
  /// In zh, this message translates to:
  /// **'误差（米）'**
  String get gpsQualityDynamicError;

  /// No description provided for @gpsQualityDynamicPassed.
  ///
  /// In zh, this message translates to:
  /// **'通过'**
  String get gpsQualityDynamicPassed;

  /// No description provided for @gpsQualityDynamicMissedPoint.
  ///
  /// In zh, this message translates to:
  /// **'未到达'**
  String get gpsQualityDynamicMissedPoint;

  /// No description provided for @gpsQualityDynamicNoRoute.
  ///
  /// In zh, this message translates to:
  /// **'请先创建检验路线'**
  String get gpsQualityDynamicNoRoute;

  /// No description provided for @gpsQualityDynamicNoTest.
  ///
  /// In zh, this message translates to:
  /// **'暂无动态检验记录'**
  String get gpsQualityDynamicNoTest;

  /// No description provided for @gpsQualityStaticComparison.
  ///
  /// In zh, this message translates to:
  /// **'静态对比'**
  String get gpsQualityStaticComparison;

  /// No description provided for @gpsQualityDynamicDeltaP95.
  ///
  /// In zh, this message translates to:
  /// **'P95 差值'**
  String get gpsQualityDynamicDeltaP95;

  /// No description provided for @gpsQualityRouteNoPoints.
  ///
  /// In zh, this message translates to:
  /// **'该路线暂无点位，请添加 RTK 真值点'**
  String get gpsQualityRouteNoPoints;

  /// No description provided for @gpsQualityDeleteRoute.
  ///
  /// In zh, this message translates to:
  /// **'删除路线'**
  String get gpsQualityDeleteRoute;

  /// No description provided for @gpsQualityTimeOverlapTitle.
  ///
  /// In zh, this message translates to:
  /// **'时间冲突'**
  String get gpsQualityTimeOverlapTitle;

  /// No description provided for @gpsQualityTimeOverlapMsg.
  ///
  /// In zh, this message translates to:
  /// **'所选时间段与设备 {device} 已有会话 #{sessionId} 重叠（{existRange}），请选择不重叠的时间段。'**
  String gpsQualityTimeOverlapMsg(
    Object device,
    Object existRange,
    Object sessionId,
  );

  /// No description provided for @gpsQualitySessionInProgress.
  ///
  /// In zh, this message translates to:
  /// **'进行中'**
  String get gpsQualitySessionInProgress;

  /// No description provided for @gpsQualityCreateSession.
  ///
  /// In zh, this message translates to:
  /// **'创建会话'**
  String get gpsQualityCreateSession;

  /// No description provided for @gpsQualityTestList.
  ///
  /// In zh, this message translates to:
  /// **'检验列表'**
  String get gpsQualityTestList;

  /// No description provided for @gpsQualityCreateTest.
  ///
  /// In zh, this message translates to:
  /// **'创建检验'**
  String get gpsQualityCreateTest;

  /// No description provided for @gpsQualityTabTruthRef.
  ///
  /// In zh, this message translates to:
  /// **'真值参照'**
  String get gpsQualityTabTruthRef;

  /// No description provided for @gpsQualityTabComparison.
  ///
  /// In zh, this message translates to:
  /// **'质量对比'**
  String get gpsQualityTabComparison;

  /// No description provided for @gpsQualityDateFormatError.
  ///
  /// In zh, this message translates to:
  /// **'格式错误，请使用 yyyy-MM-dd HH:mm'**
  String get gpsQualityDateFormatError;

  /// No description provided for @gpsQualityRequiredField.
  ///
  /// In zh, this message translates to:
  /// **'此字段为必填项'**
  String get gpsQualityRequiredField;

  /// No description provided for @gpsQualityTabChecks.
  ///
  /// In zh, this message translates to:
  /// **'质量检验'**
  String get gpsQualityTabChecks;

  /// No description provided for @gpsQualityCreateCheck.
  ///
  /// In zh, this message translates to:
  /// **'创建检验'**
  String get gpsQualityCreateCheck;

  /// No description provided for @gpsQualityBatchImport.
  ///
  /// In zh, this message translates to:
  /// **'批量导入'**
  String get gpsQualityBatchImport;

  /// No description provided for @gpsQualityDeviceEui.
  ///
  /// In zh, this message translates to:
  /// **'设备 EUI'**
  String get gpsQualityDeviceEui;

  /// No description provided for @gpsQualityEuiCopied.
  ///
  /// In zh, this message translates to:
  /// **'已复制 EUI'**
  String get gpsQualityEuiCopied;

  /// No description provided for @gpsQualityDeviceGroup.
  ///
  /// In zh, this message translates to:
  /// **'设备分组'**
  String get gpsQualityDeviceGroup;

  /// No description provided for @gpsQualityTimeline.
  ///
  /// In zh, this message translates to:
  /// **'时间轴'**
  String get gpsQualityTimeline;

  /// No description provided for @gpsQualityChecksCount.
  ///
  /// In zh, this message translates to:
  /// **'{n} 次检验'**
  String gpsQualityChecksCount(Object n);

  /// No description provided for @gpsQualityDevicePending.
  ///
  /// In zh, this message translates to:
  /// **'待注册'**
  String get gpsQualityDevicePending;

  /// No description provided for @gpsQualityImportFailed.
  ///
  /// In zh, this message translates to:
  /// **'导入失败'**
  String get gpsQualityImportFailed;

  /// No description provided for @gpsQualityUploadExcel.
  ///
  /// In zh, this message translates to:
  /// **'上传 Excel 文件'**
  String get gpsQualityUploadExcel;

  /// No description provided for @gpsQualityManualRegister.
  ///
  /// In zh, this message translates to:
  /// **'手工注册'**
  String get gpsQualityManualRegister;

  /// No description provided for @gpsQualityImportStepUpload.
  ///
  /// In zh, this message translates to:
  /// **'上传'**
  String get gpsQualityImportStepUpload;

  /// No description provided for @gpsQualityImportStepPreview.
  ///
  /// In zh, this message translates to:
  /// **'预览'**
  String get gpsQualityImportStepPreview;

  /// No description provided for @gpsQualityImportResult.
  ///
  /// In zh, this message translates to:
  /// **'导入结果'**
  String get gpsQualityImportResult;

  /// No description provided for @gpsQualityDeleteCheck.
  ///
  /// In zh, this message translates to:
  /// **'删除检验'**
  String get gpsQualityDeleteCheck;

  /// No description provided for @gpsQualityDeleteCheckConfirm.
  ///
  /// In zh, this message translates to:
  /// **'将删除该条质量检验记录，此操作不可恢复。'**
  String get gpsQualityDeleteCheckConfirm;

  /// No description provided for @gpsQualityDeleteCheckSuccess.
  ///
  /// In zh, this message translates to:
  /// **'检验记录已删除'**
  String get gpsQualityDeleteCheckSuccess;

  /// No description provided for @gpsQualityDeleteCheckTip.
  ///
  /// In zh, this message translates to:
  /// **'删除{type}，{start} → {end}'**
  String gpsQualityDeleteCheckTip(Object end, Object start, Object type);

  /// No description provided for @gpsQualityBatchConfirmDelete.
  ///
  /// In zh, this message translates to:
  /// **'确认删除该批次？'**
  String get gpsQualityBatchConfirmDelete;

  /// No description provided for @gpsQualityRetrying.
  ///
  /// In zh, this message translates to:
  /// **'重试中...'**
  String get gpsQualityRetrying;

  /// No description provided for @gpsQualityEditRetry.
  ///
  /// In zh, this message translates to:
  /// **'编辑重试'**
  String get gpsQualityEditRetry;

  /// No description provided for @gpsQualityEuiHint.
  ///
  /// In zh, this message translates to:
  /// **'如：ABC123456789'**
  String get gpsQualityEuiHint;

  /// No description provided for @gpsQualityBatchRegister.
  ///
  /// In zh, this message translates to:
  /// **'批量注册'**
  String get gpsQualityBatchRegister;

  /// No description provided for @gpsQualityEditAndRetry.
  ///
  /// In zh, this message translates to:
  /// **'编辑并重试'**
  String get gpsQualityEditAndRetry;

  /// No description provided for @gpsQualityCheckStatusReady.
  ///
  /// In zh, this message translates to:
  /// **'就绪'**
  String get gpsQualityCheckStatusReady;

  /// No description provided for @gpsQualityCheckStatusPending.
  ///
  /// In zh, this message translates to:
  /// **'待注册'**
  String get gpsQualityCheckStatusPending;

  /// No description provided for @gpsQualityCheckStatusFailed.
  ///
  /// In zh, this message translates to:
  /// **'失败'**
  String get gpsQualityCheckStatusFailed;

  /// No description provided for @gpsQualityDeviceDetail.
  ///
  /// In zh, this message translates to:
  /// **'设备详情'**
  String get gpsQualityDeviceDetail;

  /// No description provided for @gpsQualityStaticChecks.
  ///
  /// In zh, this message translates to:
  /// **'静态检验'**
  String get gpsQualityStaticChecks;

  /// No description provided for @gpsQualityDynamicChecks.
  ///
  /// In zh, this message translates to:
  /// **'动态检验'**
  String get gpsQualityDynamicChecks;

  /// No description provided for @gpsQualityRegisterSuccess.
  ///
  /// In zh, this message translates to:
  /// **'注册成功'**
  String get gpsQualityRegisterSuccess;

  /// No description provided for @gpsQualityNoChecks.
  ///
  /// In zh, this message translates to:
  /// **'暂无检验'**
  String get gpsQualityNoChecks;

  /// No description provided for @commonOptional.
  ///
  /// In zh, this message translates to:
  /// **'选填'**
  String get commonOptional;

  /// No description provided for @commonMessage.
  ///
  /// In zh, this message translates to:
  /// **'消息'**
  String get commonMessage;

  /// No description provided for @commonAction.
  ///
  /// In zh, this message translates to:
  /// **'操作'**
  String get commonAction;

  /// No description provided for @gpsQualityImportStepResult.
  ///
  /// In zh, this message translates to:
  /// **'结果'**
  String get gpsQualityImportStepResult;

  /// No description provided for @gpsQualityRowIndex.
  ///
  /// In zh, this message translates to:
  /// **'行号'**
  String get gpsQualityRowIndex;

  /// No description provided for @gpsQualityRegisterAll.
  ///
  /// In zh, this message translates to:
  /// **'全部注册'**
  String get gpsQualityRegisterAll;

  /// No description provided for @gpsQualitySearchDeviceHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索 EUI 或设备编号…'**
  String get gpsQualitySearchDeviceHint;

  /// No description provided for @gpsQualityFilterAllStatus.
  ///
  /// In zh, this message translates to:
  /// **'全部状态'**
  String get gpsQualityFilterAllStatus;

  /// No description provided for @gpsQualityNoMatchDevice.
  ///
  /// In zh, this message translates to:
  /// **'无匹配设备'**
  String get gpsQualityNoMatchDevice;

  /// No description provided for @gpsQualityLoadMore.
  ///
  /// In zh, this message translates to:
  /// **'加载更多'**
  String get gpsQualityLoadMore;

  /// No description provided for @gpsQualityDeleteDevice.
  ///
  /// In zh, this message translates to:
  /// **'删除设备'**
  String get gpsQualityDeleteDevice;

  /// No description provided for @gpsQualityDeleteDeviceConfirm.
  ///
  /// In zh, this message translates to:
  /// **'将删除该设备名下的全部 {n} 条质量检验记录（设备本身保留），此操作不可恢复。'**
  String gpsQualityDeleteDeviceConfirm(Object n);

  /// No description provided for @gpsQualityDeleteDeviceSuccess.
  ///
  /// In zh, this message translates to:
  /// **'已删除 {n} 条检验记录'**
  String gpsQualityDeleteDeviceSuccess(Object n);

  /// No description provided for @gpsQualityImportTotalRows.
  ///
  /// In zh, this message translates to:
  /// **'总行数'**
  String get gpsQualityImportTotalRows;

  /// No description provided for @gpsQualityImportOkRows.
  ///
  /// In zh, this message translates to:
  /// **'可出报告'**
  String get gpsQualityImportOkRows;

  /// No description provided for @gpsQualityDeleteRowsHint.
  ///
  /// In zh, this message translates to:
  /// **'可删除部分行后提交'**
  String get gpsQualityDeleteRowsHint;

  /// No description provided for @gpsQualityRowExcluded.
  ///
  /// In zh, this message translates to:
  /// **'已排除'**
  String get gpsQualityRowExcluded;

  /// No description provided for @gpsQualityDeviceCode.
  ///
  /// In zh, this message translates to:
  /// **'设备编号'**
  String get gpsQualityDeviceCode;

  /// No description provided for @gpsQualityTruthRef.
  ///
  /// In zh, this message translates to:
  /// **'真值点/路径'**
  String get gpsQualityTruthRef;

  /// No description provided for @gpsQualityTimeRange.
  ///
  /// In zh, this message translates to:
  /// **'时段'**
  String get gpsQualityTimeRange;

  /// No description provided for @gpsQualityDynamicOrderOk.
  ///
  /// In zh, this message translates to:
  /// **'顺序正确'**
  String get gpsQualityDynamicOrderOk;

  /// No description provided for @gpsQualityRouteMatchChart.
  ///
  /// In zh, this message translates to:
  /// **'路线匹配图'**
  String get gpsQualityRouteMatchChart;

  /// No description provided for @gpsQualitySelectRoutePrompt.
  ///
  /// In zh, this message translates to:
  /// **'请选择一条路线查看动态对比'**
  String get gpsQualitySelectRoutePrompt;

  /// No description provided for @gpsQualityDeviceCount.
  ///
  /// In zh, this message translates to:
  /// **'{n} 台设备'**
  String gpsQualityDeviceCount(Object n);

  /// No description provided for @commonNext.
  ///
  /// In zh, this message translates to:
  /// **'下一步'**
  String get commonNext;

  /// No description provided for @commonDone.
  ///
  /// In zh, this message translates to:
  /// **'完成'**
  String get commonDone;

  /// No description provided for @gpsQualityTrajectoryImport.
  ///
  /// In zh, this message translates to:
  /// **'导入 RTK 轨迹数据'**
  String get gpsQualityTrajectoryImport;

  /// No description provided for @gpsQualityTrajectoryChecks.
  ///
  /// In zh, this message translates to:
  /// **'轨迹'**
  String get gpsQualityTrajectoryChecks;

  /// No description provided for @gpsQualityTrajectoryReport.
  ///
  /// In zh, this message translates to:
  /// **'轨迹动态检验报告'**
  String get gpsQualityTrajectoryReport;

  /// No description provided for @gpsQualityTrajectoryUploadTitle.
  ///
  /// In zh, this message translates to:
  /// **'上传 RTK 轨迹文件'**
  String get gpsQualityTrajectoryUploadTitle;

  /// No description provided for @gpsQualityTrajectoryUploadHint.
  ///
  /// In zh, this message translates to:
  /// **'支持 .csv / .xlsx，单次最多 5000 行'**
  String get gpsQualityTrajectoryUploadHint;

  /// No description provided for @gpsQualityTrajectoryClockNote.
  ///
  /// In zh, this message translates to:
  /// **'时钟基准：采集时间须与设备上报时间戳使用同一基准（服务器落库时间，UTC+8）。配对窗口默认 ±60 秒，可在下一步调整。'**
  String get gpsQualityTrajectoryClockNote;

  /// No description provided for @gpsQualityTrajectoryFormatTitle.
  ///
  /// In zh, this message translates to:
  /// **'文件格式（列顺序固定，表头可省略）'**
  String get gpsQualityTrajectoryFormatTitle;

  /// No description provided for @gpsQualityTrajectoryRequired.
  ///
  /// In zh, this message translates to:
  /// **'必填'**
  String get gpsQualityTrajectoryRequired;

  /// No description provided for @gpsQualityTrajectoryOptional.
  ///
  /// In zh, this message translates to:
  /// **'可选'**
  String get gpsQualityTrajectoryOptional;

  /// No description provided for @gpsQualityTrajectoryColEui.
  ///
  /// In zh, this message translates to:
  /// **'设备 EUI'**
  String get gpsQualityTrajectoryColEui;

  /// No description provided for @gpsQualityTrajectoryColTime.
  ///
  /// In zh, this message translates to:
  /// **'采集时间'**
  String get gpsQualityTrajectoryColTime;

  /// No description provided for @gpsQualityTrajectoryColRtkLat.
  ///
  /// In zh, this message translates to:
  /// **'RTK 纬度'**
  String get gpsQualityTrajectoryColRtkLat;

  /// No description provided for @gpsQualityTrajectoryColRtkLng.
  ///
  /// In zh, this message translates to:
  /// **'RTK 经度'**
  String get gpsQualityTrajectoryColRtkLng;

  /// No description provided for @gpsQualityTrajectoryColDevLat.
  ///
  /// In zh, this message translates to:
  /// **'设备纬度'**
  String get gpsQualityTrajectoryColDevLat;

  /// No description provided for @gpsQualityTrajectoryColDevLng.
  ///
  /// In zh, this message translates to:
  /// **'设备经度'**
  String get gpsQualityTrajectoryColDevLng;

  /// No description provided for @gpsQualityTrajectoryColEuiNote.
  ///
  /// In zh, this message translates to:
  /// **'被检验追踪器设备 EUI，须已注册'**
  String get gpsQualityTrajectoryColEuiNote;

  /// No description provided for @gpsQualityTrajectoryColTimeNote.
  ///
  /// In zh, this message translates to:
  /// **'设备上报时刻，与设备上报时间戳同一时钟基准'**
  String get gpsQualityTrajectoryColTimeNote;

  /// No description provided for @gpsQualityTrajectoryColDevNote.
  ///
  /// In zh, this message translates to:
  /// **'留空则系统按 EUI+时间从 gps_logs 自动配对'**
  String get gpsQualityTrajectoryColDevNote;

  /// No description provided for @gpsQualityTrajectoryStatRows.
  ///
  /// In zh, this message translates to:
  /// **'总行数'**
  String get gpsQualityTrajectoryStatRows;

  /// No description provided for @gpsQualityTrajectoryStatValid.
  ///
  /// In zh, this message translates to:
  /// **'校验通过'**
  String get gpsQualityTrajectoryStatValid;

  /// No description provided for @gpsQualityTrajectoryStatInvalid.
  ///
  /// In zh, this message translates to:
  /// **'校验失败'**
  String get gpsQualityTrajectoryStatInvalid;

  /// No description provided for @gpsQualityTrajectoryStatDevices.
  ///
  /// In zh, this message translates to:
  /// **'涉及设备'**
  String get gpsQualityTrajectoryStatDevices;

  /// No description provided for @gpsQualityTrajectoryAutoRegistered.
  ///
  /// In zh, this message translates to:
  /// **'自动注册'**
  String get gpsQualityTrajectoryAutoRegistered;

  /// No description provided for @gpsQualityTrajectoryManualRegister.
  ///
  /// In zh, this message translates to:
  /// **'手工注册'**
  String get gpsQualityTrajectoryManualRegister;

  /// No description provided for @gpsQualityFilePaired.
  ///
  /// In zh, this message translates to:
  /// **'文件配对'**
  String get gpsQualityFilePaired;

  /// No description provided for @gpsQualityLogPaired.
  ///
  /// In zh, this message translates to:
  /// **'库内配对'**
  String get gpsQualityLogPaired;

  /// No description provided for @gpsQualityUnpaired.
  ///
  /// In zh, this message translates to:
  /// **'未配对'**
  String get gpsQualityUnpaired;

  /// No description provided for @gpsQualityPairTolerance.
  ///
  /// In zh, this message translates to:
  /// **'配对设置'**
  String get gpsQualityPairTolerance;

  /// No description provided for @gpsQualityPairToleranceSec.
  ///
  /// In zh, this message translates to:
  /// **'秒'**
  String get gpsQualityPairToleranceSec;

  /// No description provided for @gpsQualityPairToleranceNote.
  ///
  /// In zh, this message translates to:
  /// **'取该 EUI 在 gps_logs 中距采集时间最近的一条上报，超出容差记为「未配对」'**
  String get gpsQualityPairToleranceNote;

  /// No description provided for @gpsQualityTrajectoryMatchMode.
  ///
  /// In zh, this message translates to:
  /// **'配对方式'**
  String get gpsQualityTrajectoryMatchMode;

  /// No description provided for @gpsQualityTrajectoryCheck.
  ///
  /// In zh, this message translates to:
  /// **'校验'**
  String get gpsQualityTrajectoryCheck;

  /// No description provided for @gpsQualityTrajectoryMatchFile.
  ///
  /// In zh, this message translates to:
  /// **'文件'**
  String get gpsQualityTrajectoryMatchFile;

  /// No description provided for @gpsQualityTrajectoryMatchLog.
  ///
  /// In zh, this message translates to:
  /// **'库内'**
  String get gpsQualityTrajectoryMatchLog;

  /// No description provided for @gpsQualityTrajectoryMatchUnpaired.
  ///
  /// In zh, this message translates to:
  /// **'未配对'**
  String get gpsQualityTrajectoryMatchUnpaired;

  /// No description provided for @gpsQualityTrajectoryImportDone.
  ///
  /// In zh, this message translates to:
  /// **'导入完成：新建 {created} 条轨迹检验会话，跳过 {skipped} 条（重复）'**
  String gpsQualityTrajectoryImportDone(int created, int skipped);

  /// No description provided for @gpsQualityTrajectoryDevicePoints.
  ///
  /// In zh, this message translates to:
  /// **'{n} 点'**
  String gpsQualityTrajectoryDevicePoints(int n);

  /// No description provided for @gpsQualityTrajectoryCreated.
  ///
  /// In zh, this message translates to:
  /// **'会话已创建'**
  String get gpsQualityTrajectoryCreated;

  /// No description provided for @gpsQualityTrajectorySkippedDuplicate.
  ///
  /// In zh, this message translates to:
  /// **'已存在，跳过'**
  String get gpsQualityTrajectorySkippedDuplicate;

  /// No description provided for @gpsQualityTrajectoryUnpairedNote.
  ///
  /// In zh, this message translates to:
  /// **'未配对样本（时间窗内 gps_logs 无上报）保留在会话中并在报告内单独列出，不参与误差统计。'**
  String get gpsQualityTrajectoryUnpairedNote;

  /// No description provided for @gpsQualityTrajectoryImportAction.
  ///
  /// In zh, this message translates to:
  /// **'导入'**
  String get gpsQualityTrajectoryImportAction;

  /// No description provided for @gpsQualityTrajectoryPoints.
  ///
  /// In zh, this message translates to:
  /// **'轨迹样本点'**
  String get gpsQualityTrajectoryPoints;

  /// No description provided for @gpsQualityPairRate.
  ///
  /// In zh, this message translates to:
  /// **'配对率'**
  String get gpsQualityPairRate;

  /// No description provided for @gpsQualityTrajectoryMeanError.
  ///
  /// In zh, this message translates to:
  /// **'平均误差'**
  String get gpsQualityTrajectoryMeanError;

  /// No description provided for @gpsQualityTrajectoryMaxError.
  ///
  /// In zh, this message translates to:
  /// **'最大误差'**
  String get gpsQualityTrajectoryMaxError;

  /// No description provided for @gpsQualityTrajectoryLegendRtk.
  ///
  /// In zh, this message translates to:
  /// **'RTK 真值轨迹'**
  String get gpsQualityTrajectoryLegendRtk;

  /// No description provided for @gpsQualityTrajectoryLegendDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备上报轨迹'**
  String get gpsQualityTrajectoryLegendDevice;

  /// No description provided for @gpsQualityTrajectoryLegendLink.
  ///
  /// In zh, this message translates to:
  /// **'配对连线（误差）'**
  String get gpsQualityTrajectoryLegendLink;

  /// No description provided for @gpsQualityTrajectoryLegendUnpaired.
  ///
  /// In zh, this message translates to:
  /// **'未配对点'**
  String get gpsQualityTrajectoryLegendUnpaired;

  /// No description provided for @gpsQualityTrajectoryErrorDist.
  ///
  /// In zh, this message translates to:
  /// **'误差分布'**
  String get gpsQualityTrajectoryErrorDist;

  /// No description provided for @gpsQualityTrajectoryError.
  ///
  /// In zh, this message translates to:
  /// **'误差'**
  String get gpsQualityTrajectoryError;

  /// No description provided for @gpsQualityTrajectorySource.
  ///
  /// In zh, this message translates to:
  /// **'数据来源'**
  String get gpsQualityTrajectorySource;

  /// No description provided for @gpsQualityTrajectoryUnpairedDetail.
  ///
  /// In zh, this message translates to:
  /// **'{n} 条未配对样本：采集时间 ±{tolerance}s 内在 gps_logs 中找不到该设备上报（可能漏报/延迟入库），不参与误差统计。'**
  String gpsQualityTrajectoryUnpairedDetail(int n, int tolerance);

  /// No description provided for @gpsQualityTrajectoryNoStatic.
  ///
  /// In zh, this message translates to:
  /// **'该设备暂无静态检验数据，无法进行静动态对比。'**
  String get gpsQualityTrajectoryNoStatic;

  /// No description provided for @gpsQualityTrajectoryToleranceLabel.
  ///
  /// In zh, this message translates to:
  /// **'配对容差'**
  String get gpsQualityTrajectoryToleranceLabel;

  /// No description provided for @gpsQualityTrajectoryRePair.
  ///
  /// In zh, this message translates to:
  /// **'重新配对'**
  String get gpsQualityTrajectoryRePair;

  /// No description provided for @gpsQualityTrajectoryNearestLabel.
  ///
  /// In zh, this message translates to:
  /// **'(最近 {duration})'**
  String gpsQualityTrajectoryNearestLabel(String duration);

  /// No description provided for @gpsQualityTrajectoryStaticDelta.
  ///
  /// In zh, this message translates to:
  /// **'静态 vs 动态：静态 P95 = {staticP95}m，本次轨迹动态 P95 = {dynamicP95}m，动态偏差{direction} {delta}m'**
  String gpsQualityTrajectoryStaticDelta(
    String staticP95,
    String dynamicP95,
    String delta,
    String direction,
  );

  /// No description provided for @gpsQualityTrajectorySmaller.
  ///
  /// In zh, this message translates to:
  /// **'小'**
  String get gpsQualityTrajectorySmaller;

  /// No description provided for @gpsQualityTrajectoryLarger.
  ///
  /// In zh, this message translates to:
  /// **'大'**
  String get gpsQualityTrajectoryLarger;

  /// No description provided for @gpsQualityTrajectoryComparison.
  ///
  /// In zh, this message translates to:
  /// **'轨迹动态对比'**
  String get gpsQualityTrajectoryComparison;

  /// No description provided for @gpsQualityTrajectoryEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无轨迹检验数据，请先在检验列表导入 RTK 轨迹'**
  String get gpsQualityTrajectoryEmpty;

  /// No description provided for @gpsQualityPaired.
  ///
  /// In zh, this message translates to:
  /// **'已配对'**
  String get gpsQualityPaired;

  /// No description provided for @alertSeverityCritical.
  ///
  /// In zh, this message translates to:
  /// **'严重'**
  String get alertSeverityCritical;

  /// No description provided for @alertSeverityWarning.
  ///
  /// In zh, this message translates to:
  /// **'警告'**
  String get alertSeverityWarning;

  /// No description provided for @alertSeverityInfo.
  ///
  /// In zh, this message translates to:
  /// **'提示'**
  String get alertSeverityInfo;

  /// No description provided for @alertSummaryCritical.
  ///
  /// In zh, this message translates to:
  /// **'严重'**
  String get alertSummaryCritical;

  /// No description provided for @alertSummaryWarning.
  ///
  /// In zh, this message translates to:
  /// **'警告'**
  String get alertSummaryWarning;

  /// No description provided for @alertSummaryPending.
  ///
  /// In zh, this message translates to:
  /// **'待处理'**
  String get alertSummaryPending;

  /// No description provided for @alertSumInfo.
  ///
  /// In zh, this message translates to:
  /// **'提示'**
  String get alertSumInfo;

  /// No description provided for @alertSumReconcile.
  ///
  /// In zh, this message translates to:
  /// **'{critical} + {warning} + {info} ＝ {total} 活跃'**
  String alertSumReconcile(int critical, int warning, int info, int total);

  /// No description provided for @alertRefreshHint.
  ///
  /// In zh, this message translates to:
  /// **'每 30 秒自动更新'**
  String get alertRefreshHint;

  /// No description provided for @alertRefreshPaused.
  ///
  /// In zh, this message translates to:
  /// **'已暂停（操作中）'**
  String get alertRefreshPaused;

  /// No description provided for @alertRefreshedJustNow.
  ///
  /// In zh, this message translates to:
  /// **'刚刚已刷新'**
  String get alertRefreshedJustNow;

  /// No description provided for @alertLoadMore.
  ///
  /// In zh, this message translates to:
  /// **'加载更早的告警'**
  String get alertLoadMore;

  /// No description provided for @alertShownOf.
  ///
  /// In zh, this message translates to:
  /// **'已显示 {shown}/{total} 条'**
  String alertShownOf(int shown, int total);

  /// No description provided for @alertFenceStatusTitle.
  ///
  /// In zh, this message translates to:
  /// **'围栏状态'**
  String get alertFenceStatusTitle;

  /// No description provided for @alertFenceAggSub.
  ///
  /// In zh, this message translates to:
  /// **'当前 {far} 头已远离 · {near} 头接近 · {justLeft} 头刚离开（按牲畜去重）'**
  String alertFenceAggSub(int far, int near, int justLeft);

  /// No description provided for @alertFenceViewAll.
  ///
  /// In zh, this message translates to:
  /// **'查看全部 {count} 条围栏告警'**
  String alertFenceViewAll(int count);

  /// No description provided for @alertFenceStateOut.
  ///
  /// In zh, this message translates to:
  /// **'在栏外'**
  String get alertFenceStateOut;

  /// No description provided for @alertFenceStateNear.
  ///
  /// In zh, this message translates to:
  /// **'接近缓冲带'**
  String get alertFenceStateNear;

  /// No description provided for @alertEmptyCta.
  ///
  /// In zh, this message translates to:
  /// **'查看 {count} 条已处理记录'**
  String alertEmptyCta(int count);

  /// No description provided for @alertBackToActive.
  ///
  /// In zh, this message translates to:
  /// **'返回活跃告警'**
  String get alertBackToActive;

  /// No description provided for @alertFilterAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get alertFilterAll;

  /// No description provided for @alertFilterActive.
  ///
  /// In zh, this message translates to:
  /// **'活跃'**
  String get alertFilterActive;

  /// No description provided for @alertFilterResolved.
  ///
  /// In zh, this message translates to:
  /// **'已处理'**
  String get alertFilterResolved;

  /// No description provided for @alertFilterAllTypes.
  ///
  /// In zh, this message translates to:
  /// **'全部类型'**
  String get alertFilterAllTypes;

  /// No description provided for @alertDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'告警详情'**
  String get alertDetailTitle;

  /// No description provided for @alertDetailOccurredAt.
  ///
  /// In zh, this message translates to:
  /// **'发生时间'**
  String get alertDetailOccurredAt;

  /// No description provided for @alertDetailLivestockCode.
  ///
  /// In zh, this message translates to:
  /// **'牲畜编号'**
  String get alertDetailLivestockCode;

  /// No description provided for @alertDetailDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get alertDetailDevice;

  /// No description provided for @alertDetailLivestockType.
  ///
  /// In zh, this message translates to:
  /// **'牲畜类型'**
  String get alertDetailLivestockType;

  /// No description provided for @alertDetailFence.
  ///
  /// In zh, this message translates to:
  /// **'所在围栏'**
  String get alertDetailFence;

  /// No description provided for @alertDetailSeverity.
  ///
  /// In zh, this message translates to:
  /// **'严重程度'**
  String get alertDetailSeverity;

  /// No description provided for @alertDetailSource.
  ///
  /// In zh, this message translates to:
  /// **'告警来源'**
  String get alertDetailSource;

  /// No description provided for @alertDetailStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get alertDetailStatus;

  /// No description provided for @alertDetailDistance.
  ///
  /// In zh, this message translates to:
  /// **'偏离距离'**
  String get alertDetailDistance;

  /// No description provided for @alertDetailTimeline.
  ///
  /// In zh, this message translates to:
  /// **'处置时间线'**
  String get alertDetailTimeline;

  /// No description provided for @alertDetailTimelineTriggered.
  ///
  /// In zh, this message translates to:
  /// **'规则引擎触发告警'**
  String get alertDetailTimelineTriggered;

  /// No description provided for @alertDetailTimelineAcknowledged.
  ///
  /// In zh, this message translates to:
  /// **'已确认'**
  String get alertDetailTimelineAcknowledged;

  /// No description provided for @alertDetailTimelineHandled.
  ///
  /// In zh, this message translates to:
  /// **'已处理'**
  String get alertDetailTimelineHandled;

  /// No description provided for @alertDetailTimelineResolved.
  ///
  /// In zh, this message translates to:
  /// **'自动恢复'**
  String get alertDetailTimelineResolved;

  /// No description provided for @alertDetailTimelineDismissed.
  ///
  /// In zh, this message translates to:
  /// **'手动忽略'**
  String get alertDetailTimelineDismissed;

  /// No description provided for @alertDetailTimelineWaiting.
  ///
  /// In zh, this message translates to:
  /// **'等待处理'**
  String get alertDetailTimelineWaiting;

  /// No description provided for @alertActionMarkRead.
  ///
  /// In zh, this message translates to:
  /// **'标记已读'**
  String get alertActionMarkRead;

  /// No description provided for @alertActionDismiss.
  ///
  /// In zh, this message translates to:
  /// **'忽略'**
  String get alertActionDismiss;

  /// No description provided for @alertFeedbackTrue.
  ///
  /// In zh, this message translates to:
  /// **'准确'**
  String get alertFeedbackTrue;

  /// No description provided for @alertFeedbackFalse.
  ///
  /// In zh, this message translates to:
  /// **'误报'**
  String get alertFeedbackFalse;

  /// No description provided for @alertFeedbackUnsure.
  ///
  /// In zh, this message translates to:
  /// **'不确定'**
  String get alertFeedbackUnsure;

  /// No description provided for @alertFeedbackSubmitted.
  ///
  /// In zh, this message translates to:
  /// **'告警复核已提交'**
  String get alertFeedbackSubmitted;

  /// No description provided for @alertActionLocate.
  ///
  /// In zh, this message translates to:
  /// **'地图定位'**
  String get alertActionLocate;

  /// No description provided for @alertActionTrajectory.
  ///
  /// In zh, this message translates to:
  /// **'查看轨迹'**
  String get alertActionTrajectory;

  /// No description provided for @alertActionMarkAllRead.
  ///
  /// In zh, this message translates to:
  /// **'全部已读'**
  String get alertActionMarkAllRead;

  /// No description provided for @alertBatchTitle.
  ///
  /// In zh, this message translates to:
  /// **'批量管理'**
  String get alertBatchTitle;

  /// No description provided for @alertBatchSelected.
  ///
  /// In zh, this message translates to:
  /// **'已选 {count} 条'**
  String alertBatchSelected(int count);

  /// No description provided for @alertBatchSelectAll.
  ///
  /// In zh, this message translates to:
  /// **'全选'**
  String get alertBatchSelectAll;

  /// No description provided for @alertBatchCancel.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get alertBatchCancel;

  /// No description provided for @alertBatchRead.
  ///
  /// In zh, this message translates to:
  /// **'批量已读'**
  String get alertBatchRead;

  /// No description provided for @alertBatchDismiss.
  ///
  /// In zh, this message translates to:
  /// **'批量忽略'**
  String get alertBatchDismiss;

  /// No description provided for @alertEmptyTitle.
  ///
  /// In zh, this message translates to:
  /// **'暂无告警'**
  String get alertEmptyTitle;

  /// No description provided for @alertEmptyDesc.
  ///
  /// In zh, this message translates to:
  /// **'所有牲畜状态正常，围栏和设备运行良好'**
  String get alertEmptyDesc;

  /// No description provided for @alertTypeFenceBreach.
  ///
  /// In zh, this message translates to:
  /// **'围栏越界'**
  String get alertTypeFenceBreach;

  /// No description provided for @alertTypeFenceApproach.
  ///
  /// In zh, this message translates to:
  /// **'接近围栏'**
  String get alertTypeFenceApproach;

  /// No description provided for @alertTypeZoneApproach.
  ///
  /// In zh, this message translates to:
  /// **'区域接近'**
  String get alertTypeZoneApproach;

  /// No description provided for @alertTypeTemperatureAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'体温异常'**
  String get alertTypeTemperatureAbnormal;

  /// No description provided for @alertTypeDigestiveAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'消化异常'**
  String get alertTypeDigestiveAbnormal;

  /// No description provided for @alertTypeEstrus.
  ///
  /// In zh, this message translates to:
  /// **'发情检测'**
  String get alertTypeEstrus;

  /// No description provided for @alertTypeEpidemic.
  ///
  /// In zh, this message translates to:
  /// **'疫病预警'**
  String get alertTypeEpidemic;

  /// No description provided for @alertTypeAiAnomaly.
  ///
  /// In zh, this message translates to:
  /// **'AI异常'**
  String get alertTypeAiAnomaly;

  /// No description provided for @alertTypeCalvingWarning.
  ///
  /// In zh, this message translates to:
  /// **'分娩预警'**
  String get alertTypeCalvingWarning;

  /// No description provided for @alertTypeDeviceTamper.
  ///
  /// In zh, this message translates to:
  /// **'设备拆卸'**
  String get alertTypeDeviceTamper;

  /// No description provided for @alertTypeDeviceClockAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'设备时钟异常'**
  String get alertTypeDeviceClockAbnormal;

  /// No description provided for @alertTypeDeviceLowBattery.
  ///
  /// In zh, this message translates to:
  /// **'低电量'**
  String get alertTypeDeviceLowBattery;

  /// No description provided for @alertSourceRule.
  ///
  /// In zh, this message translates to:
  /// **'规则触发'**
  String get alertSourceRule;

  /// No description provided for @alertSourceAi.
  ///
  /// In zh, this message translates to:
  /// **'AI检测'**
  String get alertSourceAi;

  /// No description provided for @alertStatusActive.
  ///
  /// In zh, this message translates to:
  /// **'活跃'**
  String get alertStatusActive;

  /// No description provided for @alertStatusDismissed.
  ///
  /// In zh, this message translates to:
  /// **'已忽略'**
  String get alertStatusDismissed;

  /// No description provided for @alertStatusAutoResolved.
  ///
  /// In zh, this message translates to:
  /// **'自动恢复'**
  String get alertStatusAutoResolved;

  /// No description provided for @alertResolvedTypeAuto.
  ///
  /// In zh, this message translates to:
  /// **'自动'**
  String get alertResolvedTypeAuto;

  /// No description provided for @alertResolvedTypeManualDismiss.
  ///
  /// In zh, this message translates to:
  /// **'手动忽略'**
  String get alertResolvedTypeManualDismiss;

  /// No description provided for @alertRanchBannerActive.
  ///
  /// In zh, this message translates to:
  /// **'{count} 条活跃告警'**
  String alertRanchBannerActive(int count);

  /// No description provided for @alertFenceListTitle.
  ///
  /// In zh, this message translates to:
  /// **'围栏列表'**
  String get alertFenceListTitle;

  /// No description provided for @alertFenceArea.
  ///
  /// In zh, this message translates to:
  /// **'{area} 公顷'**
  String alertFenceArea(String area);

  /// No description provided for @alertFenceLivestockCount.
  ///
  /// In zh, this message translates to:
  /// **'{count} 头'**
  String alertFenceLivestockCount(int count);

  /// No description provided for @alertFenceAlertCount.
  ///
  /// In zh, this message translates to:
  /// **'{count} 条告警'**
  String alertFenceAlertCount(int count);

  /// No description provided for @alertFenceAddBtn.
  ///
  /// In zh, this message translates to:
  /// **'新增围栏'**
  String get alertFenceAddBtn;

  /// No description provided for @alertFenceEditBoundary.
  ///
  /// In zh, this message translates to:
  /// **'编辑边界'**
  String get alertFenceEditBoundary;

  /// No description provided for @alertFenceDeleteConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认删除围栏「{name}」？'**
  String alertFenceDeleteConfirm(String name);

  /// No description provided for @alertFenceDeleteBtn.
  ///
  /// In zh, this message translates to:
  /// **'删除'**
  String get alertFenceDeleteBtn;

  /// No description provided for @alertJustNow.
  ///
  /// In zh, this message translates to:
  /// **'刚刚'**
  String get alertJustNow;

  /// No description provided for @alertMinutesAgo.
  ///
  /// In zh, this message translates to:
  /// **'{count}分钟前'**
  String alertMinutesAgo(int count);

  /// No description provided for @alertYesterdayTime.
  ///
  /// In zh, this message translates to:
  /// **'昨天 {time}'**
  String alertYesterdayTime(String time);

  /// No description provided for @alertMonthUnit.
  ///
  /// In zh, this message translates to:
  /// **'月'**
  String get alertMonthUnit;

  /// No description provided for @alertDayUnit.
  ///
  /// In zh, this message translates to:
  /// **'日'**
  String get alertDayUnit;

  /// No description provided for @alertDateToday.
  ///
  /// In zh, this message translates to:
  /// **'今天'**
  String get alertDateToday;

  /// No description provided for @alertDateYesterday.
  ///
  /// In zh, this message translates to:
  /// **'昨天'**
  String get alertDateYesterday;

  /// No description provided for @alertDateEarlier.
  ///
  /// In zh, this message translates to:
  /// **'更早'**
  String get alertDateEarlier;

  /// No description provided for @alertDateCount.
  ///
  /// In zh, this message translates to:
  /// **'{count} 条'**
  String alertDateCount(int count);

  /// No description provided for @alertBatchSelectedCount.
  ///
  /// In zh, this message translates to:
  /// **'条'**
  String get alertBatchSelectedCount;

  /// No description provided for @alertFenceAreaLabel.
  ///
  /// In zh, this message translates to:
  /// **'面积'**
  String get alertFenceAreaLabel;

  /// No description provided for @alertFenceTypeLabel.
  ///
  /// In zh, this message translates to:
  /// **'围栏类型'**
  String get alertFenceTypeLabel;

  /// No description provided for @alertFenceLivestockLabel.
  ///
  /// In zh, this message translates to:
  /// **'围栏内牲畜'**
  String get alertFenceLivestockLabel;

  /// No description provided for @alertFenceAlertLabel.
  ///
  /// In zh, this message translates to:
  /// **'活跃告警'**
  String get alertFenceAlertLabel;

  /// No description provided for @commonCollapse.
  ///
  /// In zh, this message translates to:
  /// **'收起'**
  String get commonCollapse;

  /// No description provided for @ranchTabOverview.
  ///
  /// In zh, this message translates to:
  /// **'概览'**
  String get ranchTabOverview;

  /// No description provided for @ranchTabFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏'**
  String get ranchTabFence;

  /// No description provided for @ranchTabAlerts.
  ///
  /// In zh, this message translates to:
  /// **'告警'**
  String get ranchTabAlerts;

  /// No description provided for @ranchSectionDeviceAlerts.
  ///
  /// In zh, this message translates to:
  /// **'设备告警'**
  String get ranchSectionDeviceAlerts;

  /// No description provided for @ranchLivestockTotal.
  ///
  /// In zh, this message translates to:
  /// **'牲畜总数'**
  String get ranchLivestockTotal;

  /// No description provided for @ranchFenceInFenceCount.
  ///
  /// In zh, this message translates to:
  /// **'栏内 {count} 头'**
  String ranchFenceInFenceCount(int count);

  /// No description provided for @ranchFenceInFenceCountInactive.
  ///
  /// In zh, this message translates to:
  /// **'未启用 · 不统计'**
  String get ranchFenceInFenceCountInactive;

  /// No description provided for @ranchFenceLocationGap.
  ///
  /// In zh, this message translates to:
  /// **'未定位 {noGps} 头 · 栏外 {outside} 头'**
  String ranchFenceLocationGap(int noGps, int outside);

  /// No description provided for @fenceTileActiveSub.
  ///
  /// In zh, this message translates to:
  /// **'{n} 个启用'**
  String fenceTileActiveSub(int n);

  /// No description provided for @fenceTileLivestock.
  ///
  /// In zh, this message translates to:
  /// **'在养'**
  String get fenceTileLivestock;

  /// No description provided for @fenceTypeUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知类型'**
  String get fenceTypeUnknown;

  /// No description provided for @fenceStatusSummary.
  ///
  /// In zh, this message translates to:
  /// **'{fences} 个围栏 · {livestock} 头在养'**
  String fenceStatusSummary(int fences, int livestock);

  /// No description provided for @fenceTileLivestockSubGps.
  ///
  /// In zh, this message translates to:
  /// **'含 {n} 头无GPS'**
  String fenceTileLivestockSubGps(int n);

  /// No description provided for @fenceTileLivestockSubOk.
  ///
  /// In zh, this message translates to:
  /// **'全部已定位'**
  String get fenceTileLivestockSubOk;

  /// No description provided for @fenceTileLivestockSubNoSignal.
  ///
  /// In zh, this message translates to:
  /// **'定位数据未就绪'**
  String get fenceTileLivestockSubNoSignal;

  /// No description provided for @fenceListHint.
  ///
  /// In zh, this message translates to:
  /// **'点击展开仪表盘'**
  String get fenceListHint;

  /// No description provided for @fenceNearBoundary.
  ///
  /// In zh, this message translates to:
  /// **'{n} 头临近边界'**
  String fenceNearBoundary(int n);

  /// No description provided for @livestockSheetLastLoc.
  ///
  /// In zh, this message translates to:
  /// **'最后定位'**
  String get livestockSheetLastLoc;

  /// No description provided for @livestockSheetCurrentPos.
  ///
  /// In zh, this message translates to:
  /// **'实时位置'**
  String get livestockSheetCurrentPos;

  /// No description provided for @livestockSheetHealthStatus.
  ///
  /// In zh, this message translates to:
  /// **'健康状态'**
  String get livestockSheetHealthStatus;

  /// No description provided for @livestockSheetNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get livestockSheetNormal;

  /// No description provided for @livestockSheetRelatedAlerts.
  ///
  /// In zh, this message translates to:
  /// **'关联告警'**
  String get livestockSheetRelatedAlerts;

  /// No description provided for @fenceTypePolygon.
  ///
  /// In zh, this message translates to:
  /// **'多边形'**
  String get fenceTypePolygon;

  /// No description provided for @fenceTypeRectangle.
  ///
  /// In zh, this message translates to:
  /// **'矩形'**
  String get fenceTypeRectangle;

  /// No description provided for @fenceTypeCircle.
  ///
  /// In zh, this message translates to:
  /// **'圆形'**
  String get fenceTypeCircle;

  /// No description provided for @gpsQualityLineCheck.
  ///
  /// In zh, this message translates to:
  /// **'线路'**
  String get gpsQualityLineCheck;

  /// No description provided for @gpsQualityLineCreate.
  ///
  /// In zh, this message translates to:
  /// **'新建线路检验'**
  String get gpsQualityLineCreate;

  /// No description provided for @gpsQualityLineReport.
  ///
  /// In zh, this message translates to:
  /// **'线路检验报告'**
  String get gpsQualityLineReport;

  /// No description provided for @gpsQualityLineImport.
  ///
  /// In zh, this message translates to:
  /// **'导入标准轨迹'**
  String get gpsQualityLineImport;

  /// No description provided for @gpsQualityTrackLines.
  ///
  /// In zh, this message translates to:
  /// **'标准轨迹'**
  String get gpsQualityTrackLines;

  /// No description provided for @gpsQualityTrackLineName.
  ///
  /// In zh, this message translates to:
  /// **'名称'**
  String get gpsQualityTrackLineName;

  /// No description provided for @gpsQualityTrackLinePoints.
  ///
  /// In zh, this message translates to:
  /// **'点数'**
  String get gpsQualityTrackLinePoints;

  /// No description provided for @gpsQualityTrackLineLength.
  ///
  /// In zh, this message translates to:
  /// **'全长'**
  String get gpsQualityTrackLineLength;

  /// No description provided for @gpsQualityTrackLineImportTime.
  ///
  /// In zh, this message translates to:
  /// **'导入时间'**
  String get gpsQualityTrackLineImportTime;

  /// No description provided for @gpsQualityTrackLineActions.
  ///
  /// In zh, this message translates to:
  /// **'操作'**
  String get gpsQualityTrackLineActions;

  /// No description provided for @gpsQualityTrackLineCandidate.
  ///
  /// In zh, this message translates to:
  /// **'候选'**
  String get gpsQualityTrackLineCandidate;

  /// No description provided for @gpsQualityTrackLineSelected.
  ///
  /// In zh, this message translates to:
  /// **'★ 已选定'**
  String get gpsQualityTrackLineSelected;

  /// No description provided for @gpsQualityTrackLinePreview.
  ///
  /// In zh, this message translates to:
  /// **'预览'**
  String get gpsQualityTrackLinePreview;

  /// No description provided for @gpsQualityTrackLineSelect.
  ///
  /// In zh, this message translates to:
  /// **'选定'**
  String get gpsQualityTrackLineSelect;

  /// No description provided for @gpsQualityTrackLineUnselect.
  ///
  /// In zh, this message translates to:
  /// **'取消选定'**
  String get gpsQualityTrackLineUnselect;

  /// No description provided for @gpsQualityTrackLineStartPoint.
  ///
  /// In zh, this message translates to:
  /// **'起点'**
  String get gpsQualityTrackLineStartPoint;

  /// No description provided for @gpsQualityTrackLineEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无标准轨迹候选，点击「导入轨迹」开始'**
  String get gpsQualityTrackLineEmpty;

  /// No description provided for @gpsQualityTrackLineImportBtn.
  ///
  /// In zh, this message translates to:
  /// **'导入轨迹'**
  String get gpsQualityTrackLineImportBtn;

  /// No description provided for @gpsQualityTrackLineRules.
  ///
  /// In zh, this message translates to:
  /// **'管理规则（追加式导入，不归并）：一次导入 = 一条独立候选，系统不自动归并；同一文件重复导入会新增记录而不覆盖；检验发起时对标准轨迹点列做快照，删除候选不影响历史报告；勾选 ≥2 条可「合成」（二期实现）。'**
  String get gpsQualityTrackLineRules;

  /// No description provided for @gpsQualityTrackLineDeleteConfirm.
  ///
  /// In zh, this message translates to:
  /// **'删除候选轨迹「{name}」？历史检验报告不受影响（点列已快照）。'**
  String gpsQualityTrackLineDeleteConfirm(Object name);

  /// No description provided for @gpsQualityTrackLinePointLength.
  ///
  /// In zh, this message translates to:
  /// **'{points} 点 · {length} m'**
  String gpsQualityTrackLinePointLength(int points, Object length);

  /// No description provided for @gpsQualityLineMerge.
  ///
  /// In zh, this message translates to:
  /// **'合成'**
  String get gpsQualityLineMerge;

  /// No description provided for @gpsQualityLineMergeSelectedCount.
  ///
  /// In zh, this message translates to:
  /// **'已选 {n} 条'**
  String gpsQualityLineMergeSelectedCount(int n);

  /// No description provided for @gpsQualityLineMergePhase2.
  ///
  /// In zh, this message translates to:
  /// **'已勾选 {n} 条原始轨迹。合成算法将在二期实现：本期仅保留入口与勾选交互，算法落地前不会改动源记录。'**
  String gpsQualityLineMergePhase2(int n);

  /// No description provided for @gpsQualityLineUploadTitle.
  ///
  /// In zh, this message translates to:
  /// **'上传 RTK 手簿导出文件'**
  String get gpsQualityLineUploadTitle;

  /// No description provided for @gpsQualityLineUploadHint.
  ///
  /// In zh, this message translates to:
  /// **'支持 .xlsx（RTK 手簿「线路追踪」导出），单条线路一个文件，一次导入生成一条候选'**
  String get gpsQualityLineUploadHint;

  /// No description provided for @gpsQualityLinePickFile.
  ///
  /// In zh, this message translates to:
  /// **'选择文件'**
  String get gpsQualityLinePickFile;

  /// No description provided for @gpsQualityLineFormatTitle.
  ///
  /// In zh, this message translates to:
  /// **'文件版式（RTK 手簿导出：单 sheet「线路追踪」，8 列，整条线路一行数据）'**
  String get gpsQualityLineFormatTitle;

  /// No description provided for @gpsQualityLineCleanRules.
  ///
  /// In zh, this message translates to:
  /// **'清洗规则：去连续重复点（手簿静止时会产生大量重复坐标）、忽略高程、元数据脏值容忍（开始/结束时间、长度字段异常不影响导入，一律以坐标实算为准）。清洗后整体成为一条候选标准轨迹线路，不再拆分设备。'**
  String get gpsQualityLineCleanRules;

  /// No description provided for @gpsQualityLineColUsed.
  ///
  /// In zh, this message translates to:
  /// **'使用'**
  String get gpsQualityLineColUsed;

  /// No description provided for @gpsQualityLineColIgnored.
  ///
  /// In zh, this message translates to:
  /// **'忽略'**
  String get gpsQualityLineColIgnored;

  /// No description provided for @gpsQualityLineColUntrusted.
  ///
  /// In zh, this message translates to:
  /// **'不采信'**
  String get gpsQualityLineColUntrusted;

  /// No description provided for @gpsQualityLineColName.
  ///
  /// In zh, this message translates to:
  /// **'名称'**
  String get gpsQualityLineColName;

  /// No description provided for @gpsQualityLineColCategory.
  ///
  /// In zh, this message translates to:
  /// **'类别'**
  String get gpsQualityLineColCategory;

  /// No description provided for @gpsQualityLineColStartTime.
  ///
  /// In zh, this message translates to:
  /// **'开始时间'**
  String get gpsQualityLineColStartTime;

  /// No description provided for @gpsQualityLineColEndTime.
  ///
  /// In zh, this message translates to:
  /// **'结束时间'**
  String get gpsQualityLineColEndTime;

  /// No description provided for @gpsQualityLineColLength.
  ///
  /// In zh, this message translates to:
  /// **'长度(单位:米)'**
  String get gpsQualityLineColLength;

  /// No description provided for @gpsQualityLineColRemark.
  ///
  /// In zh, this message translates to:
  /// **'备注'**
  String get gpsQualityLineColRemark;

  /// No description provided for @gpsQualityLineColLineType.
  ///
  /// In zh, this message translates to:
  /// **'线路类型'**
  String get gpsQualityLineColLineType;

  /// No description provided for @gpsQualityLineColCoords.
  ///
  /// In zh, this message translates to:
  /// **'坐标'**
  String get gpsQualityLineColCoords;

  /// No description provided for @gpsQualityLineColNameNote.
  ///
  /// In zh, this message translates to:
  /// **'作为候选线路默认名称（可改）'**
  String get gpsQualityLineColNameNote;

  /// No description provided for @gpsQualityLineColTimeNote.
  ///
  /// In zh, this message translates to:
  /// **'元数据不可信，仅展示不入库'**
  String get gpsQualityLineColTimeNote;

  /// No description provided for @gpsQualityLineColLengthNote.
  ///
  /// In zh, this message translates to:
  /// **'元数据不可信，全长由坐标实算'**
  String get gpsQualityLineColLengthNote;

  /// No description provided for @gpsQualityLineColCoordsNote.
  ///
  /// In zh, this message translates to:
  /// **'单元格内换行分隔的 经度,纬度,高程 三元组（WGS-84）；高程忽略'**
  String get gpsQualityLineColCoordsNote;

  /// No description provided for @gpsQualityLineStatRaw.
  ///
  /// In zh, this message translates to:
  /// **'原始点数'**
  String get gpsQualityLineStatRaw;

  /// No description provided for @gpsQualityLineStatDedup.
  ///
  /// In zh, this message translates to:
  /// **'去重后点数'**
  String get gpsQualityLineStatDedup;

  /// No description provided for @gpsQualityLineStatRemoved.
  ///
  /// In zh, this message translates to:
  /// **'去除连续重复'**
  String get gpsQualityLineStatRemoved;

  /// No description provided for @gpsQualityLineStatLength.
  ///
  /// In zh, this message translates to:
  /// **'实算全长'**
  String get gpsQualityLineStatLength;

  /// No description provided for @gpsQualityLineStatStart.
  ///
  /// In zh, this message translates to:
  /// **'起点坐标'**
  String get gpsQualityLineStatStart;

  /// No description provided for @gpsQualityLineStatEnd.
  ///
  /// In zh, this message translates to:
  /// **'终点坐标'**
  String get gpsQualityLineStatEnd;

  /// No description provided for @gpsQualityLineInvalidPoints.
  ///
  /// In zh, this message translates to:
  /// **'{n} 行无效坐标已跳过'**
  String gpsQualityLineInvalidPoints(int n);

  /// No description provided for @gpsQualityLinePreviewPoints.
  ///
  /// In zh, this message translates to:
  /// **'前 8 个坐标点（去重后）'**
  String get gpsQualityLinePreviewPoints;

  /// No description provided for @gpsQualityLineColSeq.
  ///
  /// In zh, this message translates to:
  /// **'序号'**
  String get gpsQualityLineColSeq;

  /// No description provided for @gpsQualityLineNameLabel.
  ///
  /// In zh, this message translates to:
  /// **'命名'**
  String get gpsQualityLineNameLabel;

  /// No description provided for @gpsQualityLineNameHint.
  ///
  /// In zh, this message translates to:
  /// **'默认取文件「名称」列，可改。一次导入 = 一条独立候选；同一文件重复导入会新增记录而不覆盖。'**
  String get gpsQualityLineNameHint;

  /// No description provided for @gpsQualityLineImportAction.
  ///
  /// In zh, this message translates to:
  /// **'导入'**
  String get gpsQualityLineImportAction;

  /// No description provided for @gpsQualityLineImportDone.
  ///
  /// In zh, this message translates to:
  /// **'导入完成：生成 1 条候选标准轨迹线路（{points} 点 · 实算全长 {length} m），已加入标准轨迹列表。'**
  String gpsQualityLineImportDone(int points, Object length);

  /// No description provided for @gpsQualityLineAppendNote.
  ///
  /// In zh, this message translates to:
  /// **'追加式管理：本次导入为独立候选，不与既有记录归并；同一文件再次导入会新增一条而不覆盖。'**
  String get gpsQualityLineAppendNote;

  /// No description provided for @gpsQualityLinePreviewTitle.
  ///
  /// In zh, this message translates to:
  /// **'标准轨迹地图预览'**
  String get gpsQualityLinePreviewTitle;

  /// No description provided for @gpsQualityLinePreviewHint.
  ///
  /// In zh, this message translates to:
  /// **'叠加同一物理线路的全部候选线，辅助选定 / 合成决策'**
  String get gpsQualityLinePreviewHint;

  /// No description provided for @gpsQualityLineCurrentLine.
  ///
  /// In zh, this message translates to:
  /// **'当前选中线路'**
  String get gpsQualityLineCurrentLine;

  /// No description provided for @gpsQualityLineSelectThis.
  ///
  /// In zh, this message translates to:
  /// **'★ 选定此线为标准轨迹'**
  String get gpsQualityLineSelectThis;

  /// No description provided for @gpsQualityLineQueryDevices.
  ///
  /// In zh, this message translates to:
  /// **'查询设备'**
  String get gpsQualityLineQueryDevices;

  /// No description provided for @gpsQualityLineQueryHint.
  ///
  /// In zh, this message translates to:
  /// **'从 gps_logs 查出所有有上报数据的设备（空间匹配，不限时间范围）'**
  String get gpsQualityLineQueryHint;

  /// No description provided for @gpsQualityLineSelectDevices.
  ///
  /// In zh, this message translates to:
  /// **'勾选设备'**
  String get gpsQualityLineSelectDevices;

  /// No description provided for @gpsQualityLineDevicesFound.
  ///
  /// In zh, this message translates to:
  /// **'{n} 台设备有数据'**
  String gpsQualityLineDevicesFound(int n);

  /// No description provided for @gpsQualityLinePointTotal.
  ///
  /// In zh, this message translates to:
  /// **'共 {n} 点'**
  String gpsQualityLinePointTotal(int n);

  /// No description provided for @gpsQualityLineFirstLast.
  ///
  /// In zh, this message translates to:
  /// **'首 {first} ｜ 末 {last}'**
  String gpsQualityLineFirstLast(Object first, Object last);

  /// No description provided for @gpsQualityLineSelectTrack.
  ///
  /// In zh, this message translates to:
  /// **'标准轨迹'**
  String get gpsQualityLineSelectTrack;

  /// No description provided for @gpsQualityLineStarHint.
  ///
  /// In zh, this message translates to:
  /// **'★ = 已选定线路（下拉置顶）'**
  String get gpsQualityLineStarHint;

  /// No description provided for @gpsQualityLineNoTrackLine.
  ///
  /// In zh, this message translates to:
  /// **'暂无标准轨迹候选，请先在真值管理中导入'**
  String get gpsQualityLineNoTrackLine;

  /// No description provided for @gpsQualityLineCalcNote.
  ///
  /// In zh, this message translates to:
  /// **'计算口径：对每台设备取其全部 gps_logs，提取连续接近线路的轨迹段（走廊 100m 内、间隔 5 分钟内、单趟 ≥4 点）作为有效样本，逐点计算到标准轨迹折线的最短距离（点到线，不做时间对齐），汇总 mean / p50 / p95 / max 与 15 / 25 / 40m 内占比，按 QualityGrade 分级。'**
  String get gpsQualityLineCalcNote;

  /// No description provided for @gpsQualityLineCalcNoteShort.
  ///
  /// In zh, this message translates to:
  /// **'有效样本 = 连续接近线路的轨迹段（走廊 100m 内、间隔 5 分钟内、单趟 ≥4 点）'**
  String get gpsQualityLineCalcNoteShort;

  /// No description provided for @gpsQualityLineLaunch.
  ///
  /// In zh, this message translates to:
  /// **'发起检验（{n} 台设备）'**
  String gpsQualityLineLaunch(int n);

  /// No description provided for @gpsQualityLineLaunchDone.
  ///
  /// In zh, this message translates to:
  /// **'已发起 {n} 台设备的线路检验'**
  String gpsQualityLineLaunchDone(int n);

  /// No description provided for @gpsQualityCheckSummary.
  ///
  /// In zh, this message translates to:
  /// **'检验结果汇总'**
  String get gpsQualityCheckSummary;

  /// No description provided for @gpsQualityCheckSummaryHint.
  ///
  /// In zh, this message translates to:
  /// **'点击「查看报告」打开对应类型报告'**
  String get gpsQualityCheckSummaryHint;

  /// No description provided for @gpsQualitySummaryLatest.
  ///
  /// In zh, this message translates to:
  /// **'最近一次检验'**
  String get gpsQualitySummaryLatest;

  /// No description provided for @gpsQualitySummaryGrade.
  ///
  /// In zh, this message translates to:
  /// **'分级'**
  String get gpsQualitySummaryGrade;

  /// No description provided for @gpsQualitySummaryKeyMetric.
  ///
  /// In zh, this message translates to:
  /// **'关键指标'**
  String get gpsQualitySummaryKeyMetric;

  /// No description provided for @gpsQualitySummaryNoData.
  ///
  /// In zh, this message translates to:
  /// **'本设备暂无'**
  String get gpsQualitySummaryNoData;

  /// No description provided for @gpsQualityViewReport.
  ///
  /// In zh, this message translates to:
  /// **'查看报告'**
  String get gpsQualityViewReport;

  /// No description provided for @gpsQualityLineSamples.
  ///
  /// In zh, this message translates to:
  /// **'样本数'**
  String get gpsQualityLineSamples;

  /// No description provided for @gpsQualityLineTripCount.
  ///
  /// In zh, this message translates to:
  /// **'趟数'**
  String get gpsQualityLineTripCount;

  /// No description provided for @gpsQualityLineMeanDeviation.
  ///
  /// In zh, this message translates to:
  /// **'平均偏差'**
  String get gpsQualityLineMeanDeviation;

  /// No description provided for @gpsQualityLineMaxDeviation.
  ///
  /// In zh, this message translates to:
  /// **'最大偏差'**
  String get gpsQualityLineMaxDeviation;

  /// No description provided for @gpsQualityLineWithin15m.
  ///
  /// In zh, this message translates to:
  /// **'≤15m 占比'**
  String get gpsQualityLineWithin15m;

  /// No description provided for @gpsQualityLineWithin25m.
  ///
  /// In zh, this message translates to:
  /// **'≤25m 占比'**
  String get gpsQualityLineWithin25m;

  /// No description provided for @gpsQualityLineWithin40m.
  ///
  /// In zh, this message translates to:
  /// **'≤40m 占比'**
  String get gpsQualityLineWithin40m;

  /// No description provided for @gpsQualityLineMapStandard.
  ///
  /// In zh, this message translates to:
  /// **'标准轨迹'**
  String get gpsQualityLineMapStandard;

  /// No description provided for @gpsQualityLineMapDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备上报轨迹'**
  String get gpsQualityLineMapDevice;

  /// No description provided for @gpsQualityLineMapMax.
  ///
  /// In zh, this message translates to:
  /// **'最大偏差点'**
  String get gpsQualityLineMapMax;

  /// No description provided for @gpsQualityLineDeviationTable.
  ///
  /// In zh, this message translates to:
  /// **'逐点偏差明细'**
  String get gpsQualityLineDeviationTable;

  /// No description provided for @gpsQualityLineColTime.
  ///
  /// In zh, this message translates to:
  /// **'上报时间'**
  String get gpsQualityLineColTime;

  /// No description provided for @gpsQualityLineColSegment.
  ///
  /// In zh, this message translates to:
  /// **'最近点所在线段'**
  String get gpsQualityLineColSegment;

  /// No description provided for @gpsQualityLineColDeviation.
  ///
  /// In zh, this message translates to:
  /// **'最短距离（偏差）'**
  String get gpsQualityLineColDeviation;

  /// No description provided for @gpsQualityLineGotoComparison.
  ///
  /// In zh, this message translates to:
  /// **'多设备横向对比请前往「质量对比」Tab。'**
  String get gpsQualityLineGotoComparison;

  /// No description provided for @gpsQualityLineComparison.
  ///
  /// In zh, this message translates to:
  /// **'线路检验对比'**
  String get gpsQualityLineComparison;

  /// No description provided for @gpsQualityLineExportCsv.
  ///
  /// In zh, this message translates to:
  /// **'导出 CSV'**
  String get gpsQualityLineExportCsv;

  /// No description provided for @gpsQualityLineSelectTrackPrompt.
  ///
  /// In zh, this message translates to:
  /// **'请选择标准轨迹查看对比'**
  String get gpsQualityLineSelectTrackPrompt;

  /// No description provided for @gpsQualityLineComparisonEmpty.
  ///
  /// In zh, this message translates to:
  /// **'该条件下暂无线路检验数据'**
  String get gpsQualityLineComparisonEmpty;

  /// No description provided for @gpsQualityLineComparisonEmptyHint.
  ///
  /// In zh, this message translates to:
  /// **'该标准轨迹尚未创建线路检验，请先发起检验后再查看对比。'**
  String get gpsQualityLineComparisonEmptyHint;

  /// No description provided for @gpsQualityLineRefresh.
  ///
  /// In zh, this message translates to:
  /// **'刷新'**
  String get gpsQualityLineRefresh;

  /// No description provided for @gpsQualityLineRefreshDone.
  ///
  /// In zh, this message translates to:
  /// **'已刷新：重新检验 {n} 台设备'**
  String gpsQualityLineRefreshDone(int n);

  /// No description provided for @telemetryImportTitle.
  ///
  /// In zh, this message translates to:
  /// **'遥测数据导入'**
  String get telemetryImportTitle;

  /// No description provided for @telemetryImportStepUpload.
  ///
  /// In zh, this message translates to:
  /// **'上传文件'**
  String get telemetryImportStepUpload;

  /// No description provided for @telemetryImportStepPreview.
  ///
  /// In zh, this message translates to:
  /// **'解析预览'**
  String get telemetryImportStepPreview;

  /// No description provided for @telemetryImportStepResult.
  ///
  /// In zh, this message translates to:
  /// **'导入结果'**
  String get telemetryImportStepResult;

  /// No description provided for @telemetryImportUploadTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择 blade 平台导出的设备历史数据文件'**
  String get telemetryImportUploadTitle;

  /// No description provided for @telemetryImportUploadHint.
  ///
  /// In zh, this message translates to:
  /// **'支持 .xlsx，单文件不超过 5000 行；文件名须以设备 DevEUI 开头，如 0095690600028577-历史数据.xlsx'**
  String get telemetryImportUploadHint;

  /// No description provided for @telemetryImportPickFile.
  ///
  /// In zh, this message translates to:
  /// **'选择文件'**
  String get telemetryImportPickFile;

  /// No description provided for @telemetryImportRePickFile.
  ///
  /// In zh, this message translates to:
  /// **'重新选择'**
  String get telemetryImportRePickFile;

  /// No description provided for @telemetryImportFormatTitle.
  ///
  /// In zh, this message translates to:
  /// **'文件格式要求（blade 平台「设备数据」导出，共 6 列）'**
  String get telemetryImportFormatTitle;

  /// No description provided for @telemetryImportRequired.
  ///
  /// In zh, this message translates to:
  /// **'必填'**
  String get telemetryImportRequired;

  /// No description provided for @telemetryImportOptional.
  ///
  /// In zh, this message translates to:
  /// **'可选'**
  String get telemetryImportOptional;

  /// No description provided for @telemetryImportColDataType.
  ///
  /// In zh, this message translates to:
  /// **'数据类型'**
  String get telemetryImportColDataType;

  /// No description provided for @telemetryImportColDataTypeNote.
  ///
  /// In zh, this message translates to:
  /// **'仅导入「上行」行，「下行」行自动跳过'**
  String get telemetryImportColDataTypeNote;

  /// No description provided for @telemetryImportColFrameCounter.
  ///
  /// In zh, this message translates to:
  /// **'帧计数器'**
  String get telemetryImportColFrameCounter;

  /// No description provided for @telemetryImportColFrameCounterNote.
  ///
  /// In zh, this message translates to:
  /// **'设备帧序号，用于辅助排序与排错'**
  String get telemetryImportColFrameCounterNote;

  /// No description provided for @telemetryImportColData.
  ///
  /// In zh, this message translates to:
  /// **'数据'**
  String get telemetryImportColData;

  /// No description provided for @telemetryImportColDataNote.
  ///
  /// In zh, this message translates to:
  /// **'原始报文 hex（空格分隔），如 68 6B 74 00 BC 01 04 …'**
  String get telemetryImportColDataNote;

  /// No description provided for @telemetryImportColRssi.
  ///
  /// In zh, this message translates to:
  /// **'RSSI'**
  String get telemetryImportColRssi;

  /// No description provided for @telemetryImportColRssiNote.
  ///
  /// In zh, this message translates to:
  /// **'信号强度，入库到遥测记录'**
  String get telemetryImportColRssiNote;

  /// No description provided for @telemetryImportColSnr.
  ///
  /// In zh, this message translates to:
  /// **'SNR'**
  String get telemetryImportColSnr;

  /// No description provided for @telemetryImportColSnrNote.
  ///
  /// In zh, this message translates to:
  /// **'信噪比，入库到遥测记录'**
  String get telemetryImportColSnrNote;

  /// No description provided for @telemetryImportColCreateTime.
  ///
  /// In zh, this message translates to:
  /// **'创建时间'**
  String get telemetryImportColCreateTime;

  /// No description provided for @telemetryImportColCreateTimeNote.
  ///
  /// In zh, this message translates to:
  /// **'平台接收时间，按 UTC 原值入库，不做时区换算'**
  String get telemetryImportColCreateTimeNote;

  /// No description provided for @telemetryImportDecodeNote.
  ///
  /// In zh, this message translates to:
  /// **'解码能力：当前支持牛羊追踪器（HKT 68 6B 74 帧头，按固件组包协议解码：电量 / 经纬度 / 周期步数 / 三轴加速度 / 防拆）。注册帧、ACK 帧等非遥测帧自动跳过并计数；暂不支持其他设备型号（后续按协议文档扩展解码器）。'**
  String get telemetryImportDecodeNote;

  /// No description provided for @telemetryImportRulesNote.
  ///
  /// In zh, this message translates to:
  /// **'导入规则：设备按文件名 DevEUI 匹配，未注册设备整文件报错，不产生孤儿数据；同一设备同一时间点的记录已存在时自动跳过（幂等，可重复导入）；导入的历史数据不触发告警、不影响设备实时同步游标，来源标记为「手工导入」。'**
  String get telemetryImportRulesNote;

  /// No description provided for @telemetryImportNextParse.
  ///
  /// In zh, this message translates to:
  /// **'下一步：解析'**
  String get telemetryImportNextParse;

  /// No description provided for @telemetryImportStatTotal.
  ///
  /// In zh, this message translates to:
  /// **'总行数'**
  String get telemetryImportStatTotal;

  /// No description provided for @telemetryImportStatUplink.
  ///
  /// In zh, this message translates to:
  /// **'上行帧'**
  String get telemetryImportStatUplink;

  /// No description provided for @telemetryImportStatDecodable.
  ///
  /// In zh, this message translates to:
  /// **'可解码'**
  String get telemetryImportStatDecodable;

  /// No description provided for @telemetryImportStatImportable.
  ///
  /// In zh, this message translates to:
  /// **'将导入'**
  String get telemetryImportStatImportable;

  /// No description provided for @telemetryImportStatDuplicate.
  ///
  /// In zh, this message translates to:
  /// **'重复跳过'**
  String get telemetryImportStatDuplicate;

  /// No description provided for @telemetryImportStatSkipped.
  ///
  /// In zh, this message translates to:
  /// **'非遥测跳过'**
  String get telemetryImportStatSkipped;

  /// No description provided for @telemetryImportDeviceMatched.
  ///
  /// In zh, this message translates to:
  /// **'✓ 设备已匹配'**
  String get telemetryImportDeviceMatched;

  /// No description provided for @telemetryImportDeviceNotMatched.
  ///
  /// In zh, this message translates to:
  /// **'✗ 设备未匹配'**
  String get telemetryImportDeviceNotMatched;

  /// No description provided for @telemetryImportMetaCode.
  ///
  /// In zh, this message translates to:
  /// **'设备编号'**
  String get telemetryImportMetaCode;

  /// No description provided for @telemetryImportMetaType.
  ///
  /// In zh, this message translates to:
  /// **'类型'**
  String get telemetryImportMetaType;

  /// No description provided for @telemetryImportMetaLivestock.
  ///
  /// In zh, this message translates to:
  /// **'绑定牲畜'**
  String get telemetryImportMetaLivestock;

  /// No description provided for @telemetryImportMetaFarm.
  ///
  /// In zh, this message translates to:
  /// **'牧场'**
  String get telemetryImportMetaFarm;

  /// No description provided for @telemetryImportFileBlocked.
  ///
  /// In zh, this message translates to:
  /// **'整文件不可导入'**
  String get telemetryImportFileBlocked;

  /// No description provided for @telemetryImportPreviewTitle.
  ///
  /// In zh, this message translates to:
  /// **'逐行预览（前 8 行示例）'**
  String get telemetryImportPreviewTitle;

  /// No description provided for @telemetryImportPreviewNote.
  ///
  /// In zh, this message translates to:
  /// **'仅展示前 8 行；完整 {total} 行已全部解析。解码字段：电量 / 经纬度（写入 GPS 轨迹）/ 周期步数与三轴加速度（写入遥测记录，供健康分析）。'**
  String telemetryImportPreviewNote(int total);

  /// No description provided for @telemetryImportColTime.
  ///
  /// In zh, this message translates to:
  /// **'时间 (UTC)'**
  String get telemetryImportColTime;

  /// No description provided for @telemetryImportColBattery.
  ///
  /// In zh, this message translates to:
  /// **'电量'**
  String get telemetryImportColBattery;

  /// No description provided for @telemetryImportColLatitude.
  ///
  /// In zh, this message translates to:
  /// **'纬度'**
  String get telemetryImportColLatitude;

  /// No description provided for @telemetryImportColLongitude.
  ///
  /// In zh, this message translates to:
  /// **'经度'**
  String get telemetryImportColLongitude;

  /// No description provided for @telemetryImportColSteps.
  ///
  /// In zh, this message translates to:
  /// **'步数'**
  String get telemetryImportColSteps;

  /// No description provided for @telemetryImportColStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get telemetryImportColStatus;

  /// No description provided for @telemetryImportRowWillImport.
  ///
  /// In zh, this message translates to:
  /// **'将导入'**
  String get telemetryImportRowWillImport;

  /// No description provided for @telemetryImportRowDuplicate.
  ///
  /// In zh, this message translates to:
  /// **'重复 · 已存在'**
  String get telemetryImportRowDuplicate;

  /// No description provided for @telemetryImportRowSkipDownlink.
  ///
  /// In zh, this message translates to:
  /// **'跳过 · 下行帧'**
  String get telemetryImportRowSkipDownlink;

  /// No description provided for @telemetryImportRowSkipUnsupported.
  ///
  /// In zh, this message translates to:
  /// **'跳过 · 非遥测帧'**
  String get telemetryImportRowSkipUnsupported;

  /// No description provided for @telemetryImportRowInvalid.
  ///
  /// In zh, this message translates to:
  /// **'错误'**
  String get telemetryImportRowInvalid;

  /// No description provided for @telemetryImportConfirmAction.
  ///
  /// In zh, this message translates to:
  /// **'确认导入 {count} 条'**
  String telemetryImportConfirmAction(int count);

  /// No description provided for @telemetryImportConfirmDisabled.
  ///
  /// In zh, this message translates to:
  /// **'设备未匹配，不可导入'**
  String get telemetryImportConfirmDisabled;

  /// No description provided for @telemetryImportDone.
  ///
  /// In zh, this message translates to:
  /// **'导入完成。成功写入遥测记录 {telemetry} 条，其中 GPS 轨迹点 {gps} 个；重复与不可导入的行已自动跳过。数据来源已标记为「手工导入」，未触发告警，不影响设备实时同步游标。'**
  String telemetryImportDone(int telemetry, int gps);

  /// No description provided for @telemetryImportResultDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备导入明细'**
  String get telemetryImportResultDetailTitle;

  /// No description provided for @telemetryImportResultTelemetry.
  ///
  /// In zh, this message translates to:
  /// **'遥测记录'**
  String get telemetryImportResultTelemetry;

  /// No description provided for @telemetryImportResultGps.
  ///
  /// In zh, this message translates to:
  /// **'GPS 点'**
  String get telemetryImportResultGps;

  /// No description provided for @telemetryImportResultSuccess.
  ///
  /// In zh, this message translates to:
  /// **'成功'**
  String get telemetryImportResultSuccess;

  /// No description provided for @telemetryImportResultHint.
  ///
  /// In zh, this message translates to:
  /// **'导入后可在「地图 · 历史轨迹」按时间回放该设备轨迹；步数与加速度已进入健康分析数据池，参与活动量统计。'**
  String get telemetryImportResultHint;

  /// No description provided for @telemetryImportImportAnother.
  ///
  /// In zh, this message translates to:
  /// **'继续导入其他文件'**
  String get telemetryImportImportAnother;

  /// No description provided for @telemetryImportErrorDeviceNotRegistered.
  ///
  /// In zh, this message translates to:
  /// **'设备未注册：{devEui}'**
  String telemetryImportErrorDeviceNotRegistered(Object devEui);

  /// No description provided for @telemetryImportErrorDeviceNotActive.
  ///
  /// In zh, this message translates to:
  /// **'设备未激活：{devEui}'**
  String telemetryImportErrorDeviceNotActive(Object devEui);

  /// No description provided for @telemetryImportErrorUnsupportedDeviceType.
  ///
  /// In zh, this message translates to:
  /// **'暂不支持的设备类型：{deviceType}'**
  String telemetryImportErrorUnsupportedDeviceType(Object deviceType);

  /// No description provided for @telemetryImportErrorInvalidTime.
  ///
  /// In zh, this message translates to:
  /// **'时间格式错误'**
  String get telemetryImportErrorInvalidTime;

  /// No description provided for @telemetryImportErrorInvalidHex.
  ///
  /// In zh, this message translates to:
  /// **'报文 hex 解析失败'**
  String get telemetryImportErrorInvalidHex;

  /// No description provided for @datagenConsoleTitle.
  ///
  /// In zh, this message translates to:
  /// **'仿真控制'**
  String get datagenConsoleTitle;

  /// No description provided for @datagenConsoleSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'test · NORMAL 基线场景'**
  String get datagenConsoleSubtitle;

  /// No description provided for @datagenConsoleRunning.
  ///
  /// In zh, this message translates to:
  /// **'运行中'**
  String get datagenConsoleRunning;

  /// No description provided for @datagenConsoleStopped.
  ///
  /// In zh, this message translates to:
  /// **'已停止'**
  String get datagenConsoleStopped;

  /// No description provided for @datagenConsoleTabStatus.
  ///
  /// In zh, this message translates to:
  /// **'运行状态'**
  String get datagenConsoleTabStatus;

  /// No description provided for @datagenConsoleTabDevices.
  ///
  /// In zh, this message translates to:
  /// **'设备范围'**
  String get datagenConsoleTabDevices;

  /// No description provided for @datagenConsoleTabClear.
  ///
  /// In zh, this message translates to:
  /// **'数据清理'**
  String get datagenConsoleTabClear;

  /// No description provided for @datagenConsoleTabOperations.
  ///
  /// In zh, this message translates to:
  /// **'操作记录'**
  String get datagenConsoleTabOperations;

  /// No description provided for @datagenConsoleStatSelectedDevices.
  ///
  /// In zh, this message translates to:
  /// **'已指定设备'**
  String get datagenConsoleStatSelectedDevices;

  /// No description provided for @datagenConsoleStatNextBatch.
  ///
  /// In zh, this message translates to:
  /// **'下一批数据'**
  String get datagenConsoleStatNextBatch;

  /// No description provided for @datagenConsoleStatTodayRows.
  ///
  /// In zh, this message translates to:
  /// **'今日仿真数据'**
  String get datagenConsoleStatTodayRows;

  /// No description provided for @datagenConsoleStatLastGenerated.
  ///
  /// In zh, this message translates to:
  /// **'最近写入'**
  String get datagenConsoleStatLastGenerated;

  /// No description provided for @datagenConsoleConfigTitle.
  ///
  /// In zh, this message translates to:
  /// **'当前规则'**
  String get datagenConsoleConfigTitle;

  /// No description provided for @datagenConsoleConfigTracker.
  ///
  /// In zh, this message translates to:
  /// **'追踪器频率'**
  String get datagenConsoleConfigTracker;

  /// No description provided for @datagenConsoleConfigCapsule.
  ///
  /// In zh, this message translates to:
  /// **'胶囊频率'**
  String get datagenConsoleConfigCapsule;

  /// No description provided for @datagenConsoleConfigFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏外出事件'**
  String get datagenConsoleConfigFence;

  /// No description provided for @datagenConsoleConfigHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康异常事件'**
  String get datagenConsoleConfigHealth;

  /// No description provided for @datagenConsoleConfigTrackerValue.
  ///
  /// In zh, this message translates to:
  /// **'5 分钟'**
  String get datagenConsoleConfigTrackerValue;

  /// No description provided for @datagenConsoleConfigCapsuleValue.
  ///
  /// In zh, this message translates to:
  /// **'15 分钟'**
  String get datagenConsoleConfigCapsuleValue;

  /// No description provided for @datagenConsoleConfigFenceValue.
  ///
  /// In zh, this message translates to:
  /// **'2% · 10-30 分钟'**
  String get datagenConsoleConfigFenceValue;

  /// No description provided for @datagenConsoleConfigHealthValue.
  ///
  /// In zh, this message translates to:
  /// **'0.5% · 发热 4-8 小时 · 消化动力下降 8-12 小时'**
  String get datagenConsoleConfigHealthValue;

  /// No description provided for @datagenConsoleConfigEffective.
  ///
  /// In zh, this message translates to:
  /// **'生效'**
  String get datagenConsoleConfigEffective;

  /// No description provided for @datagenConsoleRulesFenceProbability.
  ///
  /// In zh, this message translates to:
  /// **'围栏外出触发概率'**
  String get datagenConsoleRulesFenceProbability;

  /// No description provided for @datagenConsoleRulesFenceDuration.
  ///
  /// In zh, this message translates to:
  /// **'围栏外出持续范围'**
  String get datagenConsoleRulesFenceDuration;

  /// No description provided for @datagenConsoleRulesHealthProbability.
  ///
  /// In zh, this message translates to:
  /// **'健康异常触发概率'**
  String get datagenConsoleRulesHealthProbability;

  /// No description provided for @datagenConsoleRulesFever.
  ///
  /// In zh, this message translates to:
  /// **'发热持续范围'**
  String get datagenConsoleRulesFever;

  /// No description provided for @datagenConsoleRulesMotility.
  ///
  /// In zh, this message translates to:
  /// **'消化动力下降持续范围'**
  String get datagenConsoleRulesMotility;

  /// No description provided for @datagenConsoleRulesUnitMinutes.
  ///
  /// In zh, this message translates to:
  /// **'分钟'**
  String get datagenConsoleRulesUnitMinutes;

  /// No description provided for @datagenConsoleRulesUnitHours.
  ///
  /// In zh, this message translates to:
  /// **'小时'**
  String get datagenConsoleRulesUnitHours;

  /// No description provided for @datagenConsoleRulesUnitPercent.
  ///
  /// In zh, this message translates to:
  /// **'%'**
  String get datagenConsoleRulesUnitPercent;

  /// No description provided for @datagenConsoleRulesSave.
  ///
  /// In zh, this message translates to:
  /// **'保存规则'**
  String get datagenConsoleRulesSave;

  /// No description provided for @datagenConsoleRulesReset.
  ///
  /// In zh, this message translates to:
  /// **'恢复默认'**
  String get datagenConsoleRulesReset;

  /// No description provided for @datagenConsoleRulesNote.
  ///
  /// In zh, this message translates to:
  /// **'规则按牧场保存，运行中修改后下一批数据生效；健康异常触发后按 50/50 随机选择发热或消化动力下降。'**
  String get datagenConsoleRulesNote;

  /// No description provided for @datagenConsoleInvalidRules.
  ///
  /// In zh, this message translates to:
  /// **'规则配置无效，请检查范围'**
  String get datagenConsoleInvalidRules;

  /// No description provided for @datagenConsoleRuntimeOnline.
  ///
  /// In zh, this message translates to:
  /// **'在线'**
  String get datagenConsoleRuntimeOnline;

  /// No description provided for @datagenConsoleRuntimeOffline.
  ///
  /// In zh, this message translates to:
  /// **'离线'**
  String get datagenConsoleRuntimeOffline;

  /// No description provided for @datagenConsoleRolePlatform.
  ///
  /// In zh, this message translates to:
  /// **'平台管理员'**
  String get datagenConsoleRolePlatform;

  /// No description provided for @datagenConsoleRoleB2b.
  ///
  /// In zh, this message translates to:
  /// **'B2B 管理员'**
  String get datagenConsoleRoleB2b;

  /// No description provided for @datagenConsoleSelectFarm.
  ///
  /// In zh, this message translates to:
  /// **'牧场'**
  String get datagenConsoleSelectFarm;

  /// No description provided for @datagenConsoleTenant.
  ///
  /// In zh, this message translates to:
  /// **'租户'**
  String get datagenConsoleTenant;

  /// No description provided for @datagenConsoleDeviceType.
  ///
  /// In zh, this message translates to:
  /// **'设备类型'**
  String get datagenConsoleDeviceType;

  /// No description provided for @datagenConsoleAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get datagenConsoleAll;

  /// No description provided for @datagenConsoleTracker.
  ///
  /// In zh, this message translates to:
  /// **'追踪器'**
  String get datagenConsoleTracker;

  /// No description provided for @datagenConsoleCapsule.
  ///
  /// In zh, this message translates to:
  /// **'胶囊'**
  String get datagenConsoleCapsule;

  /// No description provided for @datagenConsoleSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索设备 / EUI / 牲畜'**
  String get datagenConsoleSearchHint;

  /// No description provided for @datagenConsoleColDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get datagenConsoleColDevice;

  /// No description provided for @datagenConsoleColType.
  ///
  /// In zh, this message translates to:
  /// **'类型'**
  String get datagenConsoleColType;

  /// No description provided for @datagenConsoleColLivestock.
  ///
  /// In zh, this message translates to:
  /// **'绑定牲畜'**
  String get datagenConsoleColLivestock;

  /// No description provided for @datagenConsoleColRuntime.
  ///
  /// In zh, this message translates to:
  /// **'运行状态'**
  String get datagenConsoleColRuntime;

  /// No description provided for @datagenConsoleColFrequency.
  ///
  /// In zh, this message translates to:
  /// **'仿真频率'**
  String get datagenConsoleColFrequency;

  /// No description provided for @datagenConsoleColLastGenerated.
  ///
  /// In zh, this message translates to:
  /// **'最近生成'**
  String get datagenConsoleColLastGenerated;

  /// No description provided for @datagenConsoleSaveRange.
  ///
  /// In zh, this message translates to:
  /// **'保存范围'**
  String get datagenConsoleSaveRange;

  /// No description provided for @datagenConsoleSelectFiltered.
  ///
  /// In zh, this message translates to:
  /// **'选择筛选结果'**
  String get datagenConsoleSelectFiltered;

  /// No description provided for @datagenConsoleClearSelection.
  ///
  /// In zh, this message translates to:
  /// **'清空选择'**
  String get datagenConsoleClearSelection;

  /// No description provided for @datagenConsoleSelectedCount.
  ///
  /// In zh, this message translates to:
  /// **'已选择 {count} 台'**
  String datagenConsoleSelectedCount(int count);

  /// No description provided for @datagenConsoleClearData.
  ///
  /// In zh, this message translates to:
  /// **'清空仿真数据'**
  String get datagenConsoleClearData;

  /// No description provided for @datagenConsoleRange24h.
  ///
  /// In zh, this message translates to:
  /// **'最近 24 小时'**
  String get datagenConsoleRange24h;

  /// No description provided for @datagenConsoleRange7d.
  ///
  /// In zh, this message translates to:
  /// **'最近 7 天'**
  String get datagenConsoleRange7d;

  /// No description provided for @datagenConsoleRangeAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get datagenConsoleRangeAll;

  /// No description provided for @datagenConsoleRangeCustom.
  ///
  /// In zh, this message translates to:
  /// **'自定义'**
  String get datagenConsoleRangeCustom;

  /// No description provided for @datagenConsoleFrom.
  ///
  /// In zh, this message translates to:
  /// **'开始时间'**
  String get datagenConsoleFrom;

  /// No description provided for @datagenConsoleTo.
  ///
  /// In zh, this message translates to:
  /// **'结束时间'**
  String get datagenConsoleTo;

  /// No description provided for @datagenConsolePreview.
  ///
  /// In zh, this message translates to:
  /// **'预览删除量'**
  String get datagenConsolePreview;

  /// No description provided for @datagenConsoleDeletedTotal.
  ///
  /// In zh, this message translates to:
  /// **'删除记录'**
  String get datagenConsoleDeletedTotal;

  /// No description provided for @datagenConsoleUnattributableRows.
  ///
  /// In zh, this message translates to:
  /// **'无法归属并保留的记录'**
  String get datagenConsoleUnattributableRows;

  /// No description provided for @datagenConsoleCrossFarmLimit.
  ///
  /// In zh, this message translates to:
  /// **'清理按设备历史归属执行。设备迁移过牧场时，其仿真数据可能随任一归属牧场一起清理。'**
  String get datagenConsoleCrossFarmLimit;

  /// No description provided for @datagenConsoleRunningCannotClear.
  ///
  /// In zh, this message translates to:
  /// **'请先停止仿真，再清理数据。'**
  String get datagenConsoleRunningCannotClear;

  /// No description provided for @datagenConsoleConfirmClearTitle.
  ///
  /// In zh, this message translates to:
  /// **'清空仿真数据'**
  String get datagenConsoleConfirmClearTitle;

  /// No description provided for @datagenConsoleConfirmClearWordHint.
  ///
  /// In zh, this message translates to:
  /// **'输入“清空”确认'**
  String get datagenConsoleConfirmClearWordHint;

  /// No description provided for @datagenConsoleConfirmClearAction.
  ///
  /// In zh, this message translates to:
  /// **'确认清空'**
  String get datagenConsoleConfirmClearAction;

  /// No description provided for @datagenConsoleOperationStart.
  ///
  /// In zh, this message translates to:
  /// **'启动仿真'**
  String get datagenConsoleOperationStart;

  /// No description provided for @datagenConsoleOperationStop.
  ///
  /// In zh, this message translates to:
  /// **'停止仿真'**
  String get datagenConsoleOperationStop;

  /// No description provided for @datagenConsoleOperationUpdateDevices.
  ///
  /// In zh, this message translates to:
  /// **'调整设备范围'**
  String get datagenConsoleOperationUpdateDevices;

  /// No description provided for @datagenConsoleOperationUpdateRules.
  ///
  /// In zh, this message translates to:
  /// **'调整仿真规则'**
  String get datagenConsoleOperationUpdateRules;

  /// No description provided for @datagenConsoleOperationClear.
  ///
  /// In zh, this message translates to:
  /// **'清理仿真数据'**
  String get datagenConsoleOperationClear;

  /// No description provided for @datagenConsoleColTime.
  ///
  /// In zh, this message translates to:
  /// **'时间'**
  String get datagenConsoleColTime;

  /// No description provided for @datagenConsoleColOperator.
  ///
  /// In zh, this message translates to:
  /// **'操作者'**
  String get datagenConsoleColOperator;

  /// No description provided for @datagenConsoleNoOperations.
  ///
  /// In zh, this message translates to:
  /// **'暂无操作记录'**
  String get datagenConsoleNoOperations;

  /// No description provided for @datagenConsoleRefresh.
  ///
  /// In zh, this message translates to:
  /// **'刷新'**
  String get datagenConsoleRefresh;

  /// No description provided for @datagenConsoleNever.
  ///
  /// In zh, this message translates to:
  /// **'从未生成'**
  String get datagenConsoleNever;

  /// No description provided for @datagenConsoleDevicesRequired.
  ///
  /// In zh, this message translates to:
  /// **'启动仿真前请至少选择一台设备。'**
  String get datagenConsoleDevicesRequired;

  /// No description provided for @datagenConsoleClearDone.
  ///
  /// In zh, this message translates to:
  /// **'清理完成，已删除 {count} 条记录。'**
  String datagenConsoleClearDone(int count);

  /// No description provided for @tbWizardTitle.
  ///
  /// In zh, this message translates to:
  /// **'开通设备'**
  String get tbWizardTitle;

  /// No description provided for @tbWizardStepPreflight.
  ///
  /// In zh, this message translates to:
  /// **'预检'**
  String get tbWizardStepPreflight;

  /// No description provided for @tbWizardStepConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认'**
  String get tbWizardStepConfirm;

  /// No description provided for @tbWizardStepResult.
  ///
  /// In zh, this message translates to:
  /// **'结果'**
  String get tbWizardStepResult;

  /// No description provided for @tbWizardEuiLabel.
  ///
  /// In zh, this message translates to:
  /// **'LoRa EUI'**
  String get tbWizardEuiLabel;

  /// No description provided for @tbWizardPreflightAction.
  ///
  /// In zh, this message translates to:
  /// **'预检设备'**
  String get tbWizardPreflightAction;

  /// No description provided for @tbWizardAmbiguousWarning.
  ///
  /// In zh, this message translates to:
  /// **'存在多个同名大小写变体的 TB 设备，请先人工确认 deviceId。'**
  String get tbWizardAmbiguousWarning;

  /// No description provided for @tbWizardLivestockLabel.
  ///
  /// In zh, this message translates to:
  /// **'安装到牲畜'**
  String get tbWizardLivestockLabel;

  /// No description provided for @tbWizardNoLivestock.
  ///
  /// In zh, this message translates to:
  /// **'暂不安装'**
  String get tbWizardNoLivestock;

  /// No description provided for @tbWizardNoLivestockNote.
  ///
  /// In zh, this message translates to:
  /// **'暂不安装仍可采集遥测，但围栏预警和牲畜健康计算不会生效。'**
  String get tbWizardNoLivestockNote;

  /// No description provided for @tbWizardRecheck.
  ///
  /// In zh, this message translates to:
  /// **'重新预检'**
  String get tbWizardRecheck;

  /// No description provided for @tbWizardProvisionAction.
  ///
  /// In zh, this message translates to:
  /// **'确认开通'**
  String get tbWizardProvisionAction;

  /// No description provided for @tbWizardNsProject.
  ///
  /// In zh, this message translates to:
  /// **'NS 项目'**
  String get tbWizardNsProject;

  /// No description provided for @tbWizardTbDevice.
  ///
  /// In zh, this message translates to:
  /// **'TB 设备'**
  String get tbWizardTbDevice;

  /// No description provided for @tbWizardProfile.
  ///
  /// In zh, this message translates to:
  /// **'Device Profile'**
  String get tbWizardProfile;

  /// No description provided for @tbWizardLatestTelemetry.
  ///
  /// In zh, this message translates to:
  /// **'最近遥测'**
  String get tbWizardLatestTelemetry;

  /// No description provided for @tbWizardMissing.
  ///
  /// In zh, this message translates to:
  /// **'缺失'**
  String get tbWizardMissing;

  /// No description provided for @tbWizardNoTelemetry.
  ///
  /// In zh, this message translates to:
  /// **'暂无遥测'**
  String get tbWizardNoTelemetry;

  /// No description provided for @tbWizardStatus.
  ///
  /// In zh, this message translates to:
  /// **'开通状态'**
  String get tbWizardStatus;

  /// No description provided for @tbWizardStatusPendingNs.
  ///
  /// In zh, this message translates to:
  /// **'等待 NS 配置'**
  String get tbWizardStatusPendingNs;

  /// No description provided for @tbWizardStatusPendingTbDevice.
  ///
  /// In zh, this message translates to:
  /// **'等待 TB 设备'**
  String get tbWizardStatusPendingTbDevice;

  /// No description provided for @tbWizardStatusPendingTelemetry.
  ///
  /// In zh, this message translates to:
  /// **'等待真实遥测'**
  String get tbWizardStatusPendingTelemetry;

  /// No description provided for @tbWizardStatusReady.
  ///
  /// In zh, this message translates to:
  /// **'可开通采集'**
  String get tbWizardStatusReady;

  /// No description provided for @tbWizardStatusPendingInstallation.
  ///
  /// In zh, this message translates to:
  /// **'可采集，待安装'**
  String get tbWizardStatusPendingInstallation;

  /// No description provided for @tbWizardStatusActive.
  ///
  /// In zh, this message translates to:
  /// **'已启用'**
  String get tbWizardStatusActive;

  /// No description provided for @tbWizardStatusUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知状态：{status}'**
  String tbWizardStatusUnknown(String status);

  /// No description provided for @tbWizardResultDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备创建'**
  String get tbWizardResultDevice;

  /// No description provided for @tbWizardResultBinding.
  ///
  /// In zh, this message translates to:
  /// **'TB 绑定'**
  String get tbWizardResultBinding;

  /// No description provided for @tbWizardResultActivation.
  ///
  /// In zh, this message translates to:
  /// **'设备激活'**
  String get tbWizardResultActivation;

  /// No description provided for @tbWizardResultInstallation.
  ///
  /// In zh, this message translates to:
  /// **'安装到牲畜'**
  String get tbWizardResultInstallation;

  /// No description provided for @tbWizardResultFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏计算'**
  String get tbWizardResultFence;

  /// No description provided for @tbWizardResultHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康计算'**
  String get tbWizardResultHealth;

  /// No description provided for @tbWizardInstalled.
  ///
  /// In zh, this message translates to:
  /// **'已安装'**
  String get tbWizardInstalled;

  /// No description provided for @tbWizardSkipped.
  ///
  /// In zh, this message translates to:
  /// **'未安装'**
  String get tbWizardSkipped;

  /// No description provided for @tbWizardEnabled.
  ///
  /// In zh, this message translates to:
  /// **'已启用'**
  String get tbWizardEnabled;

  /// No description provided for @tbWizardDisabled.
  ///
  /// In zh, this message translates to:
  /// **'未启用'**
  String get tbWizardDisabled;

  /// No description provided for @tbWizardTriggerDone.
  ///
  /// In zh, this message translates to:
  /// **'已立即触发一次 TB 拉取。'**
  String get tbWizardTriggerDone;

  /// No description provided for @tbWizardTriggerDisabled.
  ///
  /// In zh, this message translates to:
  /// **'TB 通道未启用，本次未触发拉取。'**
  String get tbWizardTriggerDisabled;

  /// No description provided for @tbWizardTriggerBindingMissing.
  ///
  /// In zh, this message translates to:
  /// **'未找到 RESOLVED 绑定，本次未触发拉取。'**
  String get tbWizardTriggerBindingMissing;

  /// No description provided for @tbWizardTriggerFailed.
  ///
  /// In zh, this message translates to:
  /// **'TB 拉取触发失败，将等待下轮调度。'**
  String get tbWizardTriggerFailed;

  /// No description provided for @tbWizardProvisionSuccess.
  ///
  /// In zh, this message translates to:
  /// **'设备 {deviceCode} 添加成功'**
  String tbWizardProvisionSuccess(String deviceCode);

  /// No description provided for @tbWizardDeviceExists.
  ///
  /// In zh, this message translates to:
  /// **'该设备已存在，重复提交只会更新绑定，不会重复创建设备。'**
  String get tbWizardDeviceExists;

  /// No description provided for @tbWizardResultPending.
  ///
  /// In zh, this message translates to:
  /// **'待确认'**
  String get tbWizardResultPending;

  /// No description provided for @tbWizardErrorGeneric.
  ///
  /// In zh, this message translates to:
  /// **'操作失败，请稍后重试或联系管理员。'**
  String get tbWizardErrorGeneric;

  /// No description provided for @tbWizardLivestockSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索编号或设备'**
  String get tbWizardLivestockSearchHint;

  /// No description provided for @tbWizardFilterAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get tbWizardFilterAll;

  /// No description provided for @tbWizardFilterHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康'**
  String get tbWizardFilterHealth;

  /// No description provided for @tbWizardFilterConditions.
  ///
  /// In zh, this message translates to:
  /// **'条件'**
  String get tbWizardFilterConditions;

  /// No description provided for @tbWizardFilterAllDevices.
  ///
  /// In zh, this message translates to:
  /// **'全部设备'**
  String get tbWizardFilterAllDevices;

  /// No description provided for @tbWizardFilterWithoutDevice.
  ///
  /// In zh, this message translates to:
  /// **'无设备'**
  String get tbWizardFilterWithoutDevice;

  /// No description provided for @tbWizardFilterWithDevice.
  ///
  /// In zh, this message translates to:
  /// **'有设备'**
  String get tbWizardFilterWithDevice;

  /// No description provided for @tbWizardFilterHasLocation.
  ///
  /// In zh, this message translates to:
  /// **'有位置'**
  String get tbWizardFilterHasLocation;

  /// No description provided for @tbWizardFilterNoLocation.
  ///
  /// In zh, this message translates to:
  /// **'无位置'**
  String get tbWizardFilterNoLocation;

  /// No description provided for @tbWizardLivestockCount.
  ///
  /// In zh, this message translates to:
  /// **'显示 {shown} / 共 {total} 头'**
  String tbWizardLivestockCount(int shown, int total);

  /// No description provided for @tbWizardLivestockNoMatch.
  ///
  /// In zh, this message translates to:
  /// **'没有匹配的牲畜，请调整搜索或筛选条件。'**
  String get tbWizardLivestockNoMatch;

  /// No description provided for @tbWizardLocate.
  ///
  /// In zh, this message translates to:
  /// **'定位'**
  String get tbWizardLocate;

  /// No description provided for @tbWizardLocationTitle.
  ///
  /// In zh, this message translates to:
  /// **'定位：{name}'**
  String tbWizardLocationTitle(String name);

  /// No description provided for @tbWizardErrorDuplicate.
  ///
  /// In zh, this message translates to:
  /// **'设备已存在，请勿重复添加。'**
  String get tbWizardErrorDuplicate;

  /// No description provided for @tbWizardErrorStateConflict.
  ///
  /// In zh, this message translates to:
  /// **'设备状态冲突：若该设备曾被删除，请稍后重试或联系管理员。'**
  String get tbWizardErrorStateConflict;

  /// No description provided for @tbWizardSortCode.
  ///
  /// In zh, this message translates to:
  /// **'编号'**
  String get tbWizardSortCode;

  /// No description provided for @tbWizardSortHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康'**
  String get tbWizardSortHealth;

  /// No description provided for @tbWizardSortLocation.
  ///
  /// In zh, this message translates to:
  /// **'位置'**
  String get tbWizardSortLocation;

  /// No description provided for @tbWizardGenderUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知'**
  String get tbWizardGenderUnknown;

  /// No description provided for @tbWizardLocationUnknown.
  ///
  /// In zh, this message translates to:
  /// **'位置未知'**
  String get tbWizardLocationUnknown;

  /// No description provided for @tbWizardLivestockSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'{breed} · {health} · {gender} · {deviceCount} 台设备 · {location}'**
  String tbWizardLivestockSubtitle(
    String breed,
    String health,
    String gender,
    int deviceCount,
    String location,
  );

  /// No description provided for @tbWizardInstalledLivestockWarning.
  ///
  /// In zh, this message translates to:
  /// **'该设备已安装在牲畜 {livestockCode}；更换目标前请先解绑。'**
  String tbWizardInstalledLivestockWarning(String livestockCode);

  /// No description provided for @healthTipAssigned.
  ///
  /// In zh, this message translates to:
  /// **'赋值：{value} / 100'**
  String healthTipAssigned(int value);

  /// No description provided for @healthTipBasis.
  ///
  /// In zh, this message translates to:
  /// **'取值：{detail}'**
  String healthTipBasis(String detail);

  /// No description provided for @healthBasisBattery.
  ///
  /// In zh, this message translates to:
  /// **'设备电量 {percent}%'**
  String healthBasisBattery(int percent);

  /// No description provided for @healthBasisSignal.
  ///
  /// In zh, this message translates to:
  /// **'RSSI {rssi} dBm，SNR {snr}'**
  String healthBasisSignal(int rssi, String snr);

  /// No description provided for @healthBasisSignalNoSnr.
  ///
  /// In zh, this message translates to:
  /// **'RSSI {rssi} dBm'**
  String healthBasisSignalNoSnr(int rssi);

  /// No description provided for @healthBasisOnlineHoursAgo.
  ///
  /// In zh, this message translates to:
  /// **'最后上线于 {hours} 小时前'**
  String healthBasisOnlineHoursAgo(int hours);

  /// No description provided for @healthBasisOnlineWithinHour.
  ///
  /// In zh, this message translates to:
  /// **'最后上线于 1 小时内'**
  String get healthBasisOnlineWithinHour;

  /// No description provided for @healthBasisTamperOk.
  ///
  /// In zh, this message translates to:
  /// **'防拆卸未触发'**
  String get healthBasisTamperOk;

  /// No description provided for @healthBasisTamperTriggered.
  ///
  /// In zh, this message translates to:
  /// **'防拆卸已触发'**
  String get healthBasisTamperTriggered;

  /// No description provided for @healthBasisReportingFresh.
  ///
  /// In zh, this message translates to:
  /// **'最近 2 小时内有遥测上报'**
  String get healthBasisReportingFresh;

  /// No description provided for @healthBasisReportingStale.
  ///
  /// In zh, this message translates to:
  /// **'超过 2 小时无遥测上报'**
  String get healthBasisReportingStale;

  /// No description provided for @healthBasisMissing.
  ///
  /// In zh, this message translates to:
  /// **'无原始读数'**
  String get healthBasisMissing;

  /// No description provided for @deploymentLicenseTitle.
  ///
  /// In zh, this message translates to:
  /// **'部署授权'**
  String get deploymentLicenseTitle;

  /// No description provided for @deploymentLicenseTenantLabel.
  ///
  /// In zh, this message translates to:
  /// **'租户'**
  String get deploymentLicenseTenantLabel;

  /// No description provided for @deploymentLicenseNoTenants.
  ///
  /// In zh, this message translates to:
  /// **'暂无租户'**
  String get deploymentLicenseNoTenants;

  /// No description provided for @deploymentLicenseEnrollmentTitle.
  ///
  /// In zh, this message translates to:
  /// **'授权登记信息'**
  String get deploymentLicenseEnrollmentTitle;

  /// No description provided for @deploymentLicenseEnrollmentDesc.
  ///
  /// In zh, this message translates to:
  /// **'以下信息用于向厂商申请授权文件，请连同租户信息一并提供。'**
  String get deploymentLicenseEnrollmentDesc;

  /// No description provided for @deploymentLicenseInstallationId.
  ///
  /// In zh, this message translates to:
  /// **'安装 ID'**
  String get deploymentLicenseInstallationId;

  /// No description provided for @deploymentLicenseFingerprintHash.
  ///
  /// In zh, this message translates to:
  /// **'指纹哈希'**
  String get deploymentLicenseFingerprintHash;

  /// No description provided for @deploymentLicensePublicKeyId.
  ///
  /// In zh, this message translates to:
  /// **'公钥 ID'**
  String get deploymentLicensePublicKeyId;

  /// No description provided for @deploymentLicenseGeneratedAt.
  ///
  /// In zh, this message translates to:
  /// **'登记生成时间'**
  String get deploymentLicenseGeneratedAt;

  /// No description provided for @deploymentLicenseCopied.
  ///
  /// In zh, this message translates to:
  /// **'已复制到剪贴板'**
  String get deploymentLicenseCopied;

  /// No description provided for @deploymentLicenseStatusTitle.
  ///
  /// In zh, this message translates to:
  /// **'当前授权状态'**
  String get deploymentLicenseStatusTitle;

  /// No description provided for @deploymentLicenseStatusValid.
  ///
  /// In zh, this message translates to:
  /// **'有效'**
  String get deploymentLicenseStatusValid;

  /// No description provided for @deploymentLicenseStatusPendingActivation.
  ///
  /// In zh, this message translates to:
  /// **'待激活'**
  String get deploymentLicenseStatusPendingActivation;

  /// No description provided for @deploymentLicenseStatusExpired.
  ///
  /// In zh, this message translates to:
  /// **'已过期'**
  String get deploymentLicenseStatusExpired;

  /// No description provided for @deploymentLicenseStatusSuspended.
  ///
  /// In zh, this message translates to:
  /// **'已暂停'**
  String get deploymentLicenseStatusSuspended;

  /// No description provided for @deploymentLicenseStatusUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知'**
  String get deploymentLicenseStatusUnknown;

  /// No description provided for @deploymentLicenseExpiresAt.
  ///
  /// In zh, this message translates to:
  /// **'到期时间'**
  String get deploymentLicenseExpiresAt;

  /// No description provided for @deploymentLicenseDaysRemaining.
  ///
  /// In zh, this message translates to:
  /// **'剩余 {days} 天'**
  String deploymentLicenseDaysRemaining(int days);

  /// No description provided for @deploymentLicenseDaysOverdue.
  ///
  /// In zh, this message translates to:
  /// **'已超期 {days} 天'**
  String deploymentLicenseDaysOverdue(int days);

  /// No description provided for @deploymentLicenseIssuedAt.
  ///
  /// In zh, this message translates to:
  /// **'签发时间'**
  String get deploymentLicenseIssuedAt;

  /// No description provided for @deploymentLicenseAcceptedAt.
  ///
  /// In zh, this message translates to:
  /// **'激活时间'**
  String get deploymentLicenseAcceptedAt;

  /// No description provided for @deploymentLicenseLastValidatedAt.
  ///
  /// In zh, this message translates to:
  /// **'最近校验时间'**
  String get deploymentLicenseLastValidatedAt;

  /// No description provided for @deploymentLicenseLastResult.
  ///
  /// In zh, this message translates to:
  /// **'最近校验结果'**
  String get deploymentLicenseLastResult;

  /// No description provided for @deploymentLicenseLastErrorCode.
  ///
  /// In zh, this message translates to:
  /// **'最近错误码'**
  String get deploymentLicenseLastErrorCode;

  /// No description provided for @deploymentLicenseMaxObservedAt.
  ///
  /// In zh, this message translates to:
  /// **'最大观测时间'**
  String get deploymentLicenseMaxObservedAt;

  /// No description provided for @deploymentLicenseProtectionReason.
  ///
  /// In zh, this message translates to:
  /// **'保护原因'**
  String get deploymentLicenseProtectionReason;

  /// No description provided for @deploymentLicenseLicenseId.
  ///
  /// In zh, this message translates to:
  /// **'授权 ID'**
  String get deploymentLicenseLicenseId;

  /// No description provided for @deploymentLicenseLicenseType.
  ///
  /// In zh, this message translates to:
  /// **'授权类型'**
  String get deploymentLicenseLicenseType;

  /// No description provided for @deploymentLicenseEffectiveTier.
  ///
  /// In zh, this message translates to:
  /// **'生效档位'**
  String get deploymentLicenseEffectiveTier;

  /// No description provided for @deploymentLicenseSubscriptionMapping.
  ///
  /// In zh, this message translates to:
  /// **'订阅映射'**
  String get deploymentLicenseSubscriptionMapping;

  /// No description provided for @deploymentLicenseSubscriptionStatus.
  ///
  /// In zh, this message translates to:
  /// **'订阅状态'**
  String get deploymentLicenseSubscriptionStatus;

  /// No description provided for @deploymentLicenseSubscriptionTrialEnds.
  ///
  /// In zh, this message translates to:
  /// **'试用到期时间'**
  String get deploymentLicenseSubscriptionTrialEnds;

  /// No description provided for @deploymentLicenseRenewalGuidance.
  ///
  /// In zh, this message translates to:
  /// **'授权已过期或已暂停，系统功能受限。请联系厂商重新签发并导入新的授权文件以恢复服务。'**
  String get deploymentLicenseRenewalGuidance;

  /// No description provided for @deploymentLicenseUploadTitle.
  ///
  /// In zh, this message translates to:
  /// **'导入授权文件'**
  String get deploymentLicenseUploadTitle;

  /// No description provided for @deploymentLicenseUploadDesc.
  ///
  /// In zh, this message translates to:
  /// **'请选择厂商签发的 .sllicense 授权文本文件。导入操作会直接驱动该租户的订阅状态，请谨慎操作。'**
  String get deploymentLicenseUploadDesc;

  /// No description provided for @deploymentLicensePickFile.
  ///
  /// In zh, this message translates to:
  /// **'选择授权文件'**
  String get deploymentLicensePickFile;

  /// No description provided for @deploymentLicenseUploadConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认导入授权'**
  String get deploymentLicenseUploadConfirmTitle;

  /// No description provided for @deploymentLicenseUploadConfirmMessage.
  ///
  /// In zh, this message translates to:
  /// **'即将为该租户导入授权文件 {fileName}，该操作会影响订阅状态，确认继续？'**
  String deploymentLicenseUploadConfirmMessage(String fileName);

  /// No description provided for @deploymentLicenseUploadSuccess.
  ///
  /// In zh, this message translates to:
  /// **'授权导入成功'**
  String get deploymentLicenseUploadSuccess;

  /// No description provided for @deploymentLicenseUploadFailed.
  ///
  /// In zh, this message translates to:
  /// **'授权导入失败'**
  String get deploymentLicenseUploadFailed;

  /// No description provided for @deploymentLicenseHostedTitle.
  ///
  /// In zh, this message translates to:
  /// **'云端托管模式'**
  String get deploymentLicenseHostedTitle;

  /// No description provided for @deploymentLicenseHostedNotice.
  ///
  /// In zh, this message translates to:
  /// **'当前环境为云端托管模式，授权与订阅由平台统一管理，无需导入离线授权文件。'**
  String get deploymentLicenseHostedNotice;

  /// No description provided for @pilotLicenseGrantButton.
  ///
  /// In zh, this message translates to:
  /// **'开通 365 天试点授权'**
  String get pilotLicenseGrantButton;

  /// No description provided for @pilotLicenseConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认开通试点授权'**
  String get pilotLicenseConfirmTitle;

  /// No description provided for @pilotLicenseConfirmMessage.
  ///
  /// In zh, this message translates to:
  /// **'将为该租户开通 365 天试点授权（试用为 PREMIUM 档），到期前可随时升级为正式订阅。确认继续？'**
  String get pilotLicenseConfirmMessage;

  /// No description provided for @pilotLicenseGrantSuccess.
  ///
  /// In zh, this message translates to:
  /// **'试点授权已开通，试用到期：{trialEndsAt}'**
  String pilotLicenseGrantSuccess(String trialEndsAt);

  /// No description provided for @pilotLicenseGrantFailed.
  ///
  /// In zh, this message translates to:
  /// **'试点授权开通失败'**
  String get pilotLicenseGrantFailed;

  /// No description provided for @pilotLicenseStateConflict.
  ///
  /// In zh, this message translates to:
  /// **'当前订阅状态不支持开通试点授权'**
  String get pilotLicenseStateConflict;

  /// No description provided for @forcedChangeTitle.
  ///
  /// In zh, this message translates to:
  /// **'设置您的新密码'**
  String get forcedChangeTitle;

  /// No description provided for @forcedChangeHint.
  ///
  /// In zh, this message translates to:
  /// **'检测到您仍在使用初始密码。为保障安全，请先设置您自己的新密码，之后才能使用系统其他功能。'**
  String get forcedChangeHint;

  /// No description provided for @forcedChangeCurrent.
  ///
  /// In zh, this message translates to:
  /// **'当前密码（初始密码）'**
  String get forcedChangeCurrent;

  /// No description provided for @forcedChangeNew.
  ///
  /// In zh, this message translates to:
  /// **'新密码'**
  String get forcedChangeNew;

  /// No description provided for @forcedChangeConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认新密码'**
  String get forcedChangeConfirm;

  /// No description provided for @forcedChangeRequired.
  ///
  /// In zh, this message translates to:
  /// **'请输入密码'**
  String get forcedChangeRequired;

  /// No description provided for @forcedChangeSubmit.
  ///
  /// In zh, this message translates to:
  /// **'保存并继续'**
  String get forcedChangeSubmit;

  /// No description provided for @forcedChangeSuccess.
  ///
  /// In zh, this message translates to:
  /// **'密码修改成功，请使用新密码重新登录'**
  String get forcedChangeSuccess;

  /// No description provided for @forcedChangeMismatch.
  ///
  /// In zh, this message translates to:
  /// **'两次输入的新密码不一致'**
  String get forcedChangeMismatch;

  /// No description provided for @errorPasswordWeak.
  ///
  /// In zh, this message translates to:
  /// **'新密码至少 8 位，且须包含大写字母、小写字母、数字和特殊符号'**
  String get errorPasswordWeak;

  /// No description provided for @errorSiteQuotaExceeded.
  ///
  /// In zh, this message translates to:
  /// **'围栏配额不足，无法创建'**
  String get errorSiteQuotaExceeded;

  /// No description provided for @errorFenceInvalidField.
  ///
  /// In zh, this message translates to:
  /// **'请求包含不允许的字段'**
  String get errorFenceInvalidField;

  /// No description provided for @errorBoundaryZonesOutside.
  ///
  /// In zh, this message translates to:
  /// **'安全边界缩小后仍有区域越界，保存已拒绝'**
  String get errorBoundaryZonesOutside;

  /// No description provided for @errorFenceDeleteAlertsNotAllowed.
  ///
  /// In zh, this message translates to:
  /// **'三级农场不允许物理删除告警历史'**
  String get errorFenceDeleteAlertsNotAllowed;

  /// No description provided for @loginCopyEnrollmentInfo.
  ///
  /// In zh, this message translates to:
  /// **'复制登记信息（发给厂商）'**
  String get loginCopyEnrollmentInfo;

  /// No description provided for @loginEnrollmentCopied.
  ///
  /// In zh, this message translates to:
  /// **'登记信息已复制，请发送给厂商获取授权文件'**
  String get loginEnrollmentCopied;

  /// No description provided for @loginEnrollmentFailed.
  ///
  /// In zh, this message translates to:
  /// **'获取登记信息失败，请稍后重试或联系厂商'**
  String get loginEnrollmentFailed;

  /// No description provided for @loginDownloadAppLabel.
  ///
  /// In zh, this message translates to:
  /// **'手机 App：'**
  String get loginDownloadAppLabel;

  /// No description provided for @loginDownloadAndroid.
  ///
  /// In zh, this message translates to:
  /// **'Android APK'**
  String get loginDownloadAndroid;

  /// No description provided for @loginDownloadIos.
  ///
  /// In zh, this message translates to:
  /// **'iOS IPA'**
  String get loginDownloadIos;

  /// No description provided for @qrScanTitle.
  ///
  /// In zh, this message translates to:
  /// **'扫描设备二维码'**
  String get qrScanTitle;

  /// No description provided for @qrScanHint.
  ///
  /// In zh, this message translates to:
  /// **'将设备二维码或条形码对准取景框'**
  String get qrScanHint;

  /// No description provided for @qrScanNotEui.
  ///
  /// In zh, this message translates to:
  /// **'该条码不含有效的 LoRa EUI'**
  String get qrScanNotEui;

  /// No description provided for @qrScanPermissionDenied.
  ///
  /// In zh, this message translates to:
  /// **'相机权限被拒绝，请在系统设置中开启后重试，或手动输入 EUI。'**
  String get qrScanPermissionDenied;

  /// No description provided for @qrScanGenericError.
  ///
  /// In zh, this message translates to:
  /// **'相机启动失败，请重试或手动输入 EUI。'**
  String get qrScanGenericError;

  /// No description provided for @qrScanManualEntry.
  ///
  /// In zh, this message translates to:
  /// **'手动输入'**
  String get qrScanManualEntry;

  /// No description provided for @qrScanRetry.
  ///
  /// In zh, this message translates to:
  /// **'重试'**
  String get qrScanRetry;

  /// No description provided for @qrScanTorch.
  ///
  /// In zh, this message translates to:
  /// **'手电筒'**
  String get qrScanTorch;

  /// No description provided for @tbWizardScanEui.
  ///
  /// In zh, this message translates to:
  /// **'扫码填写'**
  String get tbWizardScanEui;

  /// No description provided for @tbWizardBack.
  ///
  /// In zh, this message translates to:
  /// **'上一步'**
  String get tbWizardBack;

  /// No description provided for @tbWizardAnother.
  ///
  /// In zh, this message translates to:
  /// **'再开通一台'**
  String get tbWizardAnother;

  /// No description provided for @deviceProfileRuleTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备配置管理'**
  String get deviceProfileRuleTitle;

  /// No description provided for @deviceProfileRuleHint.
  ///
  /// In zh, this message translates to:
  /// **'此列表决定设备开通向导认可哪些 TB 设备配置：配置名不在列表（或已停用）的设备，开通校验将显示“等待 TB 设备”。新增接入链路时在此添加映射，无需发版。'**
  String get deviceProfileRuleHint;

  /// No description provided for @deviceProfileRuleStat.
  ///
  /// In zh, this message translates to:
  /// **'共 {total} 条规则 · 启用 {enabled} · 停用 {disabled}'**
  String deviceProfileRuleStat(int total, int enabled, int disabled);

  /// No description provided for @deviceProfileRuleReload.
  ///
  /// In zh, this message translates to:
  /// **'刷新'**
  String get deviceProfileRuleReload;

  /// No description provided for @deviceProfileRuleAdd.
  ///
  /// In zh, this message translates to:
  /// **'新增规则'**
  String get deviceProfileRuleAdd;

  /// No description provided for @deviceProfileRuleEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无规则，点击“新增规则”创建'**
  String get deviceProfileRuleEmpty;

  /// No description provided for @deviceProfileRuleColName.
  ///
  /// In zh, this message translates to:
  /// **'设备配置（TB Profile）'**
  String get deviceProfileRuleColName;

  /// No description provided for @deviceProfileRuleColType.
  ///
  /// In zh, this message translates to:
  /// **'设备类型'**
  String get deviceProfileRuleColType;

  /// No description provided for @deviceProfileRuleColStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get deviceProfileRuleColStatus;

  /// No description provided for @deviceProfileRuleColRemark.
  ///
  /// In zh, this message translates to:
  /// **'备注'**
  String get deviceProfileRuleColRemark;

  /// No description provided for @deviceProfileRuleColUpdatedAt.
  ///
  /// In zh, this message translates to:
  /// **'更新时间'**
  String get deviceProfileRuleColUpdatedAt;

  /// No description provided for @deviceProfileRuleColActions.
  ///
  /// In zh, this message translates to:
  /// **'操作'**
  String get deviceProfileRuleColActions;

  /// No description provided for @deviceProfileRuleSourceTb.
  ///
  /// In zh, this message translates to:
  /// **'TB'**
  String get deviceProfileRuleSourceTb;

  /// No description provided for @deviceProfileRuleSourceManual.
  ///
  /// In zh, this message translates to:
  /// **'手动'**
  String get deviceProfileRuleSourceManual;

  /// No description provided for @deviceProfileRuleDisabledBadge.
  ///
  /// In zh, this message translates to:
  /// **'已停用'**
  String get deviceProfileRuleDisabledBadge;

  /// No description provided for @deviceProfileRuleTypeEarTag.
  ///
  /// In zh, this message translates to:
  /// **'耳标'**
  String get deviceProfileRuleTypeEarTag;

  /// No description provided for @deviceProfileRuleTypeTracker.
  ///
  /// In zh, this message translates to:
  /// **'牛羊追踪器'**
  String get deviceProfileRuleTypeTracker;

  /// No description provided for @deviceProfileRuleTypeCapsule.
  ///
  /// In zh, this message translates to:
  /// **'瘤胃胶囊'**
  String get deviceProfileRuleTypeCapsule;

  /// No description provided for @deviceProfileRuleEnabled.
  ///
  /// In zh, this message translates to:
  /// **'启用'**
  String get deviceProfileRuleEnabled;

  /// No description provided for @deviceProfileRuleDisabled.
  ///
  /// In zh, this message translates to:
  /// **'停用'**
  String get deviceProfileRuleDisabled;

  /// No description provided for @deviceProfileRuleToggleFailed.
  ///
  /// In zh, this message translates to:
  /// **'切换失败'**
  String get deviceProfileRuleToggleFailed;

  /// No description provided for @deviceProfileRuleDeleted.
  ///
  /// In zh, this message translates to:
  /// **'已删除'**
  String get deviceProfileRuleDeleted;

  /// No description provided for @deviceProfileRuleDeleteTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除设备配置规则'**
  String get deviceProfileRuleDeleteTitle;

  /// No description provided for @deviceProfileRuleDeleteBody.
  ///
  /// In zh, this message translates to:
  /// **'确认删除 '**
  String get deviceProfileRuleDeleteBody;

  /// No description provided for @deviceProfileRuleDeleteWarn.
  ///
  /// In zh, this message translates to:
  /// **'删除后，挂在此配置「{name}」下的设备开通校验将显示“等待 TB 设备”，无法完成开通。不影响 TB 平台上的设备与遥测数据。'**
  String deviceProfileRuleDeleteWarn(String name);

  /// No description provided for @deviceProfileRuleAddTitle.
  ///
  /// In zh, this message translates to:
  /// **'新增设备配置规则'**
  String get deviceProfileRuleAddTitle;

  /// No description provided for @deviceProfileRuleEditTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑设备配置规则'**
  String get deviceProfileRuleEditTitle;

  /// No description provided for @deviceProfileRuleFieldName.
  ///
  /// In zh, this message translates to:
  /// **'TB 设备配置'**
  String get deviceProfileRuleFieldName;

  /// No description provided for @deviceProfileRulePickTb.
  ///
  /// In zh, this message translates to:
  /// **'选择 TB 设备配置'**
  String get deviceProfileRulePickTb;

  /// No description provided for @deviceProfileRuleManualInput.
  ///
  /// In zh, this message translates to:
  /// **'或 手动输入配置名 →'**
  String get deviceProfileRuleManualInput;

  /// No description provided for @deviceProfileRuleManualHint.
  ///
  /// In zh, this message translates to:
  /// **'输入 TB 设备配置名'**
  String get deviceProfileRuleManualHint;

  /// No description provided for @deviceProfileRuleUseTbList.
  ///
  /// In zh, this message translates to:
  /// **'← 从 TB 列表选择'**
  String get deviceProfileRuleUseTbList;

  /// No description provided for @deviceProfileRuleTbUnavailable.
  ///
  /// In zh, this message translates to:
  /// **'TB 暂不可达，请手动输入配置名'**
  String get deviceProfileRuleTbUnavailable;

  /// No description provided for @deviceProfileRuleTagTaken.
  ///
  /// In zh, this message translates to:
  /// **'已添加'**
  String get deviceProfileRuleTagTaken;

  /// No description provided for @deviceProfileRuleFieldDeviceType.
  ///
  /// In zh, this message translates to:
  /// **'设备类型'**
  String get deviceProfileRuleFieldDeviceType;

  /// No description provided for @deviceProfileRuleTypeHelp.
  ///
  /// In zh, this message translates to:
  /// **'决定开通后设备的能力口径（GPS / 活动量 / 健康监测）。'**
  String get deviceProfileRuleTypeHelp;

  /// No description provided for @deviceProfileRuleEnabledHelp.
  ///
  /// In zh, this message translates to:
  /// **'停用后该配置下的设备开通校验不通过（显示“等待 TB 设备”），可随时重新启用。'**
  String get deviceProfileRuleEnabledHelp;

  /// No description provided for @deviceProfileRuleFieldRemark.
  ///
  /// In zh, this message translates to:
  /// **'备注'**
  String get deviceProfileRuleFieldRemark;

  /// No description provided for @deviceProfileRuleRemarkHint.
  ///
  /// In zh, this message translates to:
  /// **'选填，如：旧链路配置，仅兼容存量设备'**
  String get deviceProfileRuleRemarkHint;

  /// No description provided for @deviceProfileRuleNameRequired.
  ///
  /// In zh, this message translates to:
  /// **'配置名不能为空'**
  String get deviceProfileRuleNameRequired;

  /// No description provided for @deviceProfileRuleDuplicateLocal.
  ///
  /// In zh, this message translates to:
  /// **'已存在同名规则'**
  String get deviceProfileRuleDuplicateLocal;

  /// No description provided for @gatewayListTitle.
  ///
  /// In zh, this message translates to:
  /// **'网关位置'**
  String get gatewayListTitle;

  /// No description provided for @gatewayLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'网关列表加载失败'**
  String get gatewayLoadFailed;

  /// No description provided for @gatewayEmptyHint.
  ///
  /// In zh, this message translates to:
  /// **'本牧场暂无通联网关记录。设备上报数据后，其使用的网关会自动出现在这里。'**
  String get gatewayEmptyHint;

  /// No description provided for @gatewayHintCard.
  ///
  /// In zh, this message translates to:
  /// **'网关是通讯距离计算的基准点。请把手机带到网关安装点旁（10 米内）再标记。'**
  String get gatewayHintCard;

  /// No description provided for @gatewaySectionUnmarked.
  ///
  /// In zh, this message translates to:
  /// **'未标记网关（{n}）'**
  String gatewaySectionUnmarked(int n);

  /// No description provided for @gatewaySectionRegistered.
  ///
  /// In zh, this message translates to:
  /// **'已登记网关（{n}）'**
  String gatewaySectionRegistered(int n);

  /// No description provided for @gatewayListFootnote.
  ///
  /// In zh, this message translates to:
  /// **'列表来自本牧场设备实际通联记录（近 90 天），不做手工输入 ID。信号分档基于 30 天滑窗 RSSI 均值。'**
  String get gatewayListFootnote;

  /// No description provided for @gatewayLastSeenUnknown.
  ///
  /// In zh, this message translates to:
  /// **'最后通信未知'**
  String get gatewayLastSeenUnknown;

  /// No description provided for @gatewayLastSeenNow.
  ///
  /// In zh, this message translates to:
  /// **'最后通信 1 分钟内'**
  String get gatewayLastSeenNow;

  /// No description provided for @gatewayLastSeenMinutes.
  ///
  /// In zh, this message translates to:
  /// **'最后通信 {n} 分钟前'**
  String gatewayLastSeenMinutes(int n);

  /// No description provided for @gatewayLastSeenHours.
  ///
  /// In zh, this message translates to:
  /// **'最后通信 {n} 小时前'**
  String gatewayLastSeenHours(int n);

  /// No description provided for @gatewayLastSeenDate.
  ///
  /// In zh, this message translates to:
  /// **'最后通信 {d}'**
  String gatewayLastSeenDate(String d);

  /// No description provided for @gatewayFrames30d.
  ///
  /// In zh, this message translates to:
  /// **'近 30 天 {n} 帧'**
  String gatewayFrames30d(int n);

  /// No description provided for @gatewayMarkedBy.
  ///
  /// In zh, this message translates to:
  /// **'已登记 · {t} 标记'**
  String gatewayMarkedBy(String t);

  /// No description provided for @linkTierStable.
  ///
  /// In zh, this message translates to:
  /// **'信号稳定'**
  String get linkTierStable;

  /// No description provided for @linkTierWeak.
  ///
  /// In zh, this message translates to:
  /// **'信号偏弱'**
  String get linkTierWeak;

  /// No description provided for @linkTierEdge.
  ///
  /// In zh, this message translates to:
  /// **'信号边缘'**
  String get linkTierEdge;

  /// No description provided for @linkTierUnknown.
  ///
  /// In zh, this message translates to:
  /// **'信号未知'**
  String get linkTierUnknown;

  /// No description provided for @gatewayRemarkAction.
  ///
  /// In zh, this message translates to:
  /// **'重新标记'**
  String get gatewayRemarkAction;

  /// No description provided for @gatewayMarkAction.
  ///
  /// In zh, this message translates to:
  /// **'去标记'**
  String get gatewayMarkAction;

  /// No description provided for @gatewayMarkTitle.
  ///
  /// In zh, this message translates to:
  /// **'标记网关 {id}'**
  String gatewayMarkTitle(String id);

  /// No description provided for @gatewayLocPermDenied.
  ///
  /// In zh, this message translates to:
  /// **'未获得定位权限，请在系统设置中开启'**
  String get gatewayLocPermDenied;

  /// No description provided for @gatewayAccuracyTooLow.
  ///
  /// In zh, this message translates to:
  /// **'定位精度过低，请到开阔处重试'**
  String get gatewayAccuracyTooLow;

  /// No description provided for @gatewayOverwriteTitle.
  ///
  /// In zh, this message translates to:
  /// **'该网关已有坐标'**
  String get gatewayOverwriteTitle;

  /// No description provided for @gatewayOverwriteBody.
  ///
  /// In zh, this message translates to:
  /// **'原标记时间 {t}。网关坐标全局唯一，覆盖后所有牧场均按新坐标计算通讯距离。'**
  String gatewayOverwriteBody(String t);

  /// No description provided for @gatewayOverwriteConfirm.
  ///
  /// In zh, this message translates to:
  /// **'覆盖标记'**
  String get gatewayOverwriteConfirm;

  /// No description provided for @gatewayMarkOverwrittenDone.
  ///
  /// In zh, this message translates to:
  /// **'已覆盖原坐标'**
  String get gatewayMarkOverwrittenDone;

  /// No description provided for @gatewayMarkDone.
  ///
  /// In zh, this message translates to:
  /// **'网关位置已登记'**
  String get gatewayMarkDone;

  /// No description provided for @gatewayAccuracyReady.
  ///
  /// In zh, this message translates to:
  /// **'GPS 已就绪 · 精度约 ±{m} 米'**
  String gatewayAccuracyReady(String m);

  /// No description provided for @gatewayLocating.
  ///
  /// In zh, this message translates to:
  /// **'正在获取定位…'**
  String get gatewayLocating;

  /// No description provided for @gatewayLat.
  ///
  /// In zh, this message translates to:
  /// **'纬度'**
  String get gatewayLat;

  /// No description provided for @gatewayLng.
  ///
  /// In zh, this message translates to:
  /// **'经度'**
  String get gatewayLng;

  /// No description provided for @gatewayMarkSubmit.
  ///
  /// In zh, this message translates to:
  /// **'确认标记此位置'**
  String get gatewayMarkSubmit;

  /// No description provided for @gatewayOverwriteSubmit.
  ///
  /// In zh, this message translates to:
  /// **'覆盖并标记此位置'**
  String get gatewayOverwriteSubmit;

  /// No description provided for @gatewayMarkFootnote.
  ///
  /// In zh, this message translates to:
  /// **'默认使用当前定位，可在地图上拖动微调；精度大于 ±50m 时建议到开阔处重试。'**
  String get gatewayMarkFootnote;

  /// No description provided for @gatewayMineEntryDesc.
  ///
  /// In zh, this message translates to:
  /// **'登记网关坐标，计算通讯距离'**
  String get gatewayMineEntryDesc;

  /// No description provided for @gatewayDistanceTitle.
  ///
  /// In zh, this message translates to:
  /// **'通讯距离'**
  String get gatewayDistanceTitle;

  /// No description provided for @gatewayDistanceUnknown.
  ///
  /// In zh, this message translates to:
  /// **'未知（无定位）'**
  String get gatewayDistanceUnknown;

  /// No description provided for @gatewayDistanceUnknownHint.
  ///
  /// In zh, this message translates to:
  /// **'设备未获得 GPS 定位，距离以信号强度档位参考。'**
  String get gatewayDistanceUnknownHint;

  /// No description provided for @gatewayNearestTag.
  ///
  /// In zh, this message translates to:
  /// **'最近'**
  String get gatewayNearestTag;

  /// No description provided for @gatewayMeters.
  ///
  /// In zh, this message translates to:
  /// **'{n} 米'**
  String gatewayMeters(int n);

  /// No description provided for @gatewayMedianSub.
  ///
  /// In zh, this message translates to:
  /// **'30 天中位 {n} 米'**
  String gatewayMedianSub(int n);

  /// No description provided for @gatewayInferredTag.
  ///
  /// In zh, this message translates to:
  /// **'推断'**
  String get gatewayInferredTag;

  /// No description provided for @gatewayInferredRange.
  ///
  /// In zh, this message translates to:
  /// **'约 {a}–{b} 米'**
  String gatewayInferredRange(int a, int b);

  /// No description provided for @gatewayAdminTitle.
  ///
  /// In zh, this message translates to:
  /// **'网关登记对账'**
  String get gatewayAdminTitle;

  /// No description provided for @gatewayAdminRegistered.
  ///
  /// In zh, this message translates to:
  /// **'已登记'**
  String get gatewayAdminRegistered;

  /// No description provided for @gatewayAdminUnmarked.
  ///
  /// In zh, this message translates to:
  /// **'未标记'**
  String get gatewayAdminUnmarked;

  /// No description provided for @gatewayAdminMarkRate.
  ///
  /// In zh, this message translates to:
  /// **'标记率'**
  String get gatewayAdminMarkRate;

  /// No description provided for @gatewayAdminUnmarkedList.
  ///
  /// In zh, this message translates to:
  /// **'未标记网关（{n}）'**
  String gatewayAdminUnmarkedList(int n);

  /// No description provided for @gatewayAdminRegisteredList.
  ///
  /// In zh, this message translates to:
  /// **'已登记网关（{n}）'**
  String gatewayAdminRegisteredList(int n);

  /// No description provided for @gatewayAdminMarkedBy.
  ///
  /// In zh, this message translates to:
  /// **'标记人 {u} · 来源 {s}'**
  String gatewayAdminMarkedBy(String u, String s);

  /// No description provided for @gatewayAdminFootnote.
  ///
  /// In zh, this message translates to:
  /// **'对账口径：近 90 天遥测中出现过的非空 gateway_id（剔除仿真网关）与登记表求差。只读视图。'**
  String get gatewayAdminFootnote;

  /// No description provided for @commonSubmitting.
  ///
  /// In zh, this message translates to:
  /// **'提交中…'**
  String get commonSubmitting;

  /// No description provided for @gatewayLocUnavailable.
  ///
  /// In zh, this message translates to:
  /// **'浏览器定位不可用，可直接在地图上拖动选点'**
  String get gatewayLocUnavailable;

  /// No description provided for @coverageTitle.
  ///
  /// In zh, this message translates to:
  /// **'信号覆盖诊断'**
  String get coverageTitle;

  /// No description provided for @coverageMineEntryDesc.
  ///
  /// In zh, this message translates to:
  /// **'热力图与网关位置调整建议'**
  String get coverageMineEntryDesc;

  /// No description provided for @coverageAccumulating.
  ///
  /// In zh, this message translates to:
  /// **'数据积累中：近 30 天窗口已积累 {n} 天。真实设备持续打数满 30 天后，覆盖诊断与调整建议将可用。'**
  String coverageAccumulating(int n);

  /// No description provided for @coverageWindowFrames.
  ///
  /// In zh, this message translates to:
  /// **'近 30 天 · {n} 帧'**
  String coverageWindowFrames(int n);

  /// No description provided for @coverageStatStable.
  ///
  /// In zh, this message translates to:
  /// **'稳定'**
  String get coverageStatStable;

  /// No description provided for @coverageStatWeak.
  ///
  /// In zh, this message translates to:
  /// **'偏弱'**
  String get coverageStatWeak;

  /// No description provided for @coverageStatEdge.
  ///
  /// In zh, this message translates to:
  /// **'边缘'**
  String get coverageStatEdge;

  /// No description provided for @coverageLegendGood.
  ///
  /// In zh, this message translates to:
  /// **'信号好'**
  String get coverageLegendGood;

  /// No description provided for @coverageLegendPoor.
  ///
  /// In zh, this message translates to:
  /// **'信号差'**
  String get coverageLegendPoor;

  /// No description provided for @coverageLegendNoData.
  ///
  /// In zh, this message translates to:
  /// **'无数据'**
  String get coverageLegendNoData;

  /// No description provided for @coverageAdviceTitle.
  ///
  /// In zh, this message translates to:
  /// **'调整建议（方向性 · 百米级）'**
  String get coverageAdviceTitle;

  /// No description provided for @coverageAdviceNone.
  ///
  /// In zh, this message translates to:
  /// **'覆盖良好，无需调整网关位置'**
  String get coverageAdviceNone;

  /// No description provided for @coverageAdviceAddGateway.
  ///
  /// In zh, this message translates to:
  /// **'建议增补网关'**
  String get coverageAdviceAddGateway;

  /// No description provided for @coverageAdviceMoveAntenna.
  ///
  /// In zh, this message translates to:
  /// **'弱区集中{dir}向：建议天线抬高或向该方向迁移'**
  String coverageAdviceMoveAntenna(String dir);

  /// No description provided for @coverageAdviceAtCluster.
  ///
  /// In zh, this message translates to:
  /// **'弱覆盖活动区'**
  String get coverageAdviceAtCluster;

  /// No description provided for @coverageAdviceWeakDirection.
  ///
  /// In zh, this message translates to:
  /// **'方向集中'**
  String get coverageAdviceWeakDirection;

  /// No description provided for @coverageAdviceCoord.
  ///
  /// In zh, this message translates to:
  /// **'建议点位：{lat}, {lng}'**
  String coverageAdviceCoord(String lat, String lng);

  /// No description provided for @coverageAdviceExpected.
  ///
  /// In zh, this message translates to:
  /// **'预期边缘帧占比 {before}% → {after}%'**
  String coverageAdviceExpected(int before, int after);

  /// No description provided for @coverageAdviceCaliber.
  ///
  /// In zh, this message translates to:
  /// **'路损模型预测（RSSI 增益约 {gain}dB）· 方向性参考，精度为百米级'**
  String coverageAdviceCaliber(String gain);

  /// No description provided for @coverageFootnote.
  ///
  /// In zh, this message translates to:
  /// **'热力图基于近 30 天真实上报帧按 100m 网格聚合。动物体位遮挡导致 RSSI 波动约 ±10dB，建议仅作方向性决策参考。'**
  String get coverageFootnote;

  /// No description provided for @gatewayFollowLive.
  ///
  /// In zh, this message translates to:
  /// **'自动跟随手机定位 · 精度约 ±{m} 米（拖动地图可微调）'**
  String gatewayFollowLive(Object m);

  /// No description provided for @gatewayFollowManual.
  ///
  /// In zh, this message translates to:
  /// **'手动模式'**
  String get gatewayFollowManual;

  /// No description provided for @overviewSectionStatus.
  ///
  /// In zh, this message translates to:
  /// **'牧场状态'**
  String get overviewSectionStatus;

  /// No description provided for @overviewSectionAlerts.
  ///
  /// In zh, this message translates to:
  /// **'告警'**
  String get overviewSectionAlerts;

  /// No description provided for @overviewSectionHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康管理'**
  String get overviewSectionHealth;

  /// No description provided for @ranchSceneFeverMgmt.
  ///
  /// In zh, this message translates to:
  /// **'发热管理'**
  String get ranchSceneFeverMgmt;

  /// No description provided for @ranchSceneDigestiveMgmt.
  ///
  /// In zh, this message translates to:
  /// **'消化管理'**
  String get ranchSceneDigestiveMgmt;

  /// No description provided for @ranchSceneEstrusMgmt.
  ///
  /// In zh, this message translates to:
  /// **'发情管理'**
  String get ranchSceneEstrusMgmt;

  /// No description provided for @ranchSceneEpidemic.
  ///
  /// In zh, this message translates to:
  /// **'疫病防控'**
  String get ranchSceneEpidemic;

  /// No description provided for @aiObserveTitle.
  ///
  /// In zh, this message translates to:
  /// **'智能健康观察'**
  String get aiObserveTitle;

  /// No description provided for @aiBandCalm.
  ///
  /// In zh, this message translates to:
  /// **'平稳'**
  String get aiBandCalm;

  /// No description provided for @aiBandWatch.
  ///
  /// In zh, this message translates to:
  /// **'留意'**
  String get aiBandWatch;

  /// No description provided for @aiBandAlarm.
  ///
  /// In zh, this message translates to:
  /// **'警惕'**
  String get aiBandAlarm;

  /// No description provided for @reconcileSceneAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'场景异常'**
  String get reconcileSceneAbnormal;

  /// No description provided for @reconcileHeadUnit.
  ///
  /// In zh, this message translates to:
  /// **'只'**
  String get reconcileHeadUnit;

  /// No description provided for @reconcileActiveTickets.
  ///
  /// In zh, this message translates to:
  /// **'活跃健康单'**
  String get reconcileActiveTickets;

  /// No description provided for @reconcileTicketUnit.
  ///
  /// In zh, this message translates to:
  /// **'张'**
  String get reconcileTicketUnit;

  /// No description provided for @reconcileOffBy.
  ///
  /// In zh, this message translates to:
  /// **'差'**
  String get reconcileOffBy;

  /// No description provided for @heroTitleCalm.
  ///
  /// In zh, this message translates to:
  /// **'牧场一切平稳'**
  String get heroTitleCalm;

  /// No description provided for @heroTitleNeedsAttention.
  ///
  /// In zh, this message translates to:
  /// **'牧场需要关注'**
  String get heroTitleNeedsAttention;

  /// No description provided for @heroDatePattern.
  ///
  /// In zh, this message translates to:
  /// **'{m}月{d}日 星期{w}'**
  String heroDatePattern(int m, int d, String w);

  /// No description provided for @weekday0.
  ///
  /// In zh, this message translates to:
  /// **'日'**
  String get weekday0;

  /// No description provided for @weekday1.
  ///
  /// In zh, this message translates to:
  /// **'一'**
  String get weekday1;

  /// No description provided for @weekday2.
  ///
  /// In zh, this message translates to:
  /// **'二'**
  String get weekday2;

  /// No description provided for @weekday3.
  ///
  /// In zh, this message translates to:
  /// **'三'**
  String get weekday3;

  /// No description provided for @weekday4.
  ///
  /// In zh, this message translates to:
  /// **'四'**
  String get weekday4;

  /// No description provided for @weekday5.
  ///
  /// In zh, this message translates to:
  /// **'五'**
  String get weekday5;

  /// No description provided for @weekday6.
  ///
  /// In zh, this message translates to:
  /// **'六'**
  String get weekday6;

  /// No description provided for @heroSub.
  ///
  /// In zh, this message translates to:
  /// **'{healthy}/{total} 只健康'**
  String heroSub(int healthy, int total);

  /// No description provided for @heroAttentionHealth.
  ///
  /// In zh, this message translates to:
  /// **'{count} 只健康严重'**
  String heroAttentionHealth(int count);

  /// No description provided for @heroAttentionOutside.
  ///
  /// In zh, this message translates to:
  /// **'{count} 头越栏'**
  String heroAttentionOutside(int count);

  /// No description provided for @heroAttentionAlerts.
  ///
  /// In zh, this message translates to:
  /// **'{count} 条严重告警'**
  String heroAttentionAlerts(int count);

  /// No description provided for @ranchOutsideFenceTitle.
  ///
  /// In zh, this message translates to:
  /// **'越栏牲畜'**
  String get ranchOutsideFenceTitle;

  /// No description provided for @ranchOutsideFenceHint.
  ///
  /// In zh, this message translates to:
  /// **'点击查看个体详情'**
  String get ranchOutsideFenceHint;

  /// No description provided for @ranchOutsideFenceStatus.
  ///
  /// In zh, this message translates to:
  /// **'越出所有活动围栏'**
  String get ranchOutsideFenceStatus;

  /// No description provided for @ranchOutsideFenceView.
  ///
  /// In zh, this message translates to:
  /// **'查看围栏状态'**
  String get ranchOutsideFenceView;

  /// No description provided for @ranchSevereAlertTitle.
  ///
  /// In zh, this message translates to:
  /// **'严重告警'**
  String get ranchSevereAlertTitle;

  /// No description provided for @ranchSevereAlertHint.
  ///
  /// In zh, this message translates to:
  /// **'点击查看告警详情'**
  String get ranchSevereAlertHint;

  /// No description provided for @ranchSevereAlertCenter.
  ///
  /// In zh, this message translates to:
  /// **'查看告警中心'**
  String get ranchSevereAlertCenter;

  /// No description provided for @ranchCriticalLivestockTitle.
  ///
  /// In zh, this message translates to:
  /// **'健康严重牲畜'**
  String get ranchCriticalLivestockTitle;

  /// No description provided for @ranchCriticalLivestockHint.
  ///
  /// In zh, this message translates to:
  /// **'点击查看个体详情'**
  String get ranchCriticalLivestockHint;

  /// No description provided for @ranchCriticalLivestockEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无明细'**
  String get ranchCriticalLivestockEmpty;

  /// No description provided for @ranchCriticalAlertHistory.
  ///
  /// In zh, this message translates to:
  /// **'查看健康告警记录'**
  String get ranchCriticalAlertHistory;

  /// No description provided for @heroRingLabel.
  ///
  /// In zh, this message translates to:
  /// **'健康率'**
  String get heroRingLabel;

  /// No description provided for @heroChipHead.
  ///
  /// In zh, this message translates to:
  /// **'头在养'**
  String get heroChipHead;

  /// No description provided for @heroChipDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备在线'**
  String get heroChipDevice;

  /// No description provided for @secNeedsAttention.
  ///
  /// In zh, this message translates to:
  /// **'当前告警'**
  String get secNeedsAttention;

  /// No description provided for @secNeedsAttentionTotal.
  ///
  /// In zh, this message translates to:
  /// **'共 {n} 起 · 点击进入'**
  String secNeedsAttentionTotal(int n);

  /// No description provided for @tileFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏'**
  String get tileFence;

  /// No description provided for @tileHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康'**
  String get tileHealth;

  /// No description provided for @tileDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get tileDevice;

  /// No description provided for @tileFenceSubClear.
  ///
  /// In zh, this message translates to:
  /// **'无越界'**
  String get tileFenceSubClear;

  /// No description provided for @tileHealthSubNone.
  ///
  /// In zh, this message translates to:
  /// **'暂无异常'**
  String get tileHealthSubNone;

  /// No description provided for @tileDeviceNormal.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get tileDeviceNormal;

  /// No description provided for @secHealthMgmt.
  ///
  /// In zh, this message translates to:
  /// **'健康管理'**
  String get secHealthMgmt;

  /// No description provided for @secHealthAll.
  ///
  /// In zh, this message translates to:
  /// **'全部 ›'**
  String get secHealthAll;

  /// No description provided for @pillSteady.
  ///
  /// In zh, this message translates to:
  /// **'平稳'**
  String get pillSteady;

  /// No description provided for @pillAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'{n} 只异常'**
  String pillAbnormal(int n);

  /// No description provided for @pillHigh.
  ///
  /// In zh, this message translates to:
  /// **'{n} 只高分'**
  String pillHigh(int n);

  /// No description provided for @pillRate.
  ///
  /// In zh, this message translates to:
  /// **'{rate}%'**
  String pillRate(String rate);

  /// No description provided for @sceneFeverFoot.
  ///
  /// In zh, this message translates to:
  /// **'{fever} 只发烧 · {low} 只低热'**
  String sceneFeverFoot(int fever, int low);

  /// No description provided for @sceneFeverFootOver.
  ///
  /// In zh, this message translates to:
  /// **'，{n} 只持续超 6 小时'**
  String sceneFeverFootOver(int n);

  /// No description provided for @sceneFeverCalm.
  ///
  /// In zh, this message translates to:
  /// **'体温均在正常区间'**
  String get sceneFeverCalm;

  /// No description provided for @sceneDigestiveFoot.
  ///
  /// In zh, this message translates to:
  /// **'{n} 只反刍偏低'**
  String sceneDigestiveFoot(int n);

  /// No description provided for @sceneDigestiveCalm.
  ///
  /// In zh, this message translates to:
  /// **'反刍频率均在正常区间'**
  String get sceneDigestiveCalm;

  /// No description provided for @sceneEstrusFoot.
  ///
  /// In zh, this message translates to:
  /// **'{n} 只进入配种窗口'**
  String sceneEstrusFoot(int n);

  /// No description provided for @sceneEstrusCalm.
  ///
  /// In zh, this message translates to:
  /// **'暂无高分个体，适合巡查'**
  String get sceneEstrusCalm;

  /// No description provided for @sceneEpidemicFootBelow.
  ///
  /// In zh, this message translates to:
  /// **'7 日异常率 {rate}%，低于警戒线'**
  String sceneEpidemicFootBelow(String rate);

  /// No description provided for @sceneEpidemicFootAbove.
  ///
  /// In zh, this message translates to:
  /// **'7 日异常率 {rate}%，已超警戒线'**
  String sceneEpidemicFootAbove(String rate);

  /// No description provided for @sceneEpidemicFootNoSource.
  ///
  /// In zh, this message translates to:
  /// **'7 日异常率 {rate}% · '**
  String sceneEpidemicFootNoSource(String rate);

  /// No description provided for @sceneEpidemicFootNoSourceTag.
  ///
  /// In zh, this message translates to:
  /// **'未标记源头'**
  String get sceneEpidemicFootNoSourceTag;

  /// No description provided for @aiSummaryWatching.
  ///
  /// In zh, this message translates to:
  /// **'{n} 只持续观察'**
  String aiSummaryWatching(int n);

  /// No description provided for @aiNotReady.
  ///
  /// In zh, this message translates to:
  /// **'AI 观察暂未开启，恢复后自动展示'**
  String get aiNotReady;

  /// No description provided for @recHint.
  ///
  /// In zh, this message translates to:
  /// **'（可能有单未开出，建议巡检）'**
  String get recHint;

  /// No description provided for @workbenchImmediate.
  ///
  /// In zh, this message translates to:
  /// **'立即处置'**
  String get workbenchImmediate;

  /// No description provided for @workbenchImmediateSub.
  ///
  /// In zh, this message translates to:
  /// **'越界 · 疫病 · 拆卸'**
  String get workbenchImmediateSub;

  /// No description provided for @workbenchImmediateTileSub.
  ///
  /// In zh, this message translates to:
  /// **'越界 · 疫病 · 拆卸'**
  String get workbenchImmediateTileSub;

  /// No description provided for @workbenchField.
  ///
  /// In zh, this message translates to:
  /// **'现场巡检'**
  String get workbenchField;

  /// No description provided for @workbenchFieldSub.
  ///
  /// In zh, this message translates to:
  /// **'接近 · 低电 · 离线'**
  String get workbenchFieldSub;

  /// No description provided for @workbenchFieldTileSub.
  ///
  /// In zh, this message translates to:
  /// **'接近 · 低电 · 离线'**
  String get workbenchFieldTileSub;

  /// No description provided for @workbenchObserve.
  ///
  /// In zh, this message translates to:
  /// **'持续观察'**
  String get workbenchObserve;

  /// No description provided for @workbenchObserveSub.
  ///
  /// In zh, this message translates to:
  /// **'AI 留意 · 未开单'**
  String get workbenchObserveSub;

  /// No description provided for @workbenchObserveTileSub.
  ///
  /// In zh, this message translates to:
  /// **'AI 留意 · 未开单'**
  String get workbenchObserveTileSub;

  /// No description provided for @workbenchResolved.
  ///
  /// In zh, this message translates to:
  /// **'今日已处理'**
  String get workbenchResolved;

  /// No description provided for @workbenchResolvedSub.
  ///
  /// In zh, this message translates to:
  /// **'今日关单'**
  String get workbenchResolvedSub;

  /// No description provided for @workbenchAllBuckets.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get workbenchAllBuckets;

  /// No description provided for @workbenchAllAssets.
  ///
  /// In zh, this message translates to:
  /// **'全部资产'**
  String get workbenchAllAssets;

  /// No description provided for @workbenchLivestock.
  ///
  /// In zh, this message translates to:
  /// **'牲畜'**
  String get workbenchLivestock;

  /// No description provided for @workbenchHerd.
  ///
  /// In zh, this message translates to:
  /// **'牛群'**
  String get workbenchHerd;

  /// No description provided for @workbenchFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏'**
  String get workbenchFence;

  /// No description provided for @workbenchDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get workbenchDevice;

  /// No description provided for @workbenchContextOverview.
  ///
  /// In zh, this message translates to:
  /// **'概览：牧场现状'**
  String get workbenchContextOverview;

  /// No description provided for @workbenchContextFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏：空间资产'**
  String get workbenchContextFence;

  /// No description provided for @workbenchContextAlert.
  ///
  /// In zh, this message translates to:
  /// **'告警：统一处置'**
  String get workbenchContextAlert;

  /// No description provided for @workbenchViewAll.
  ///
  /// In zh, this message translates to:
  /// **'查看全部 {count} 条'**
  String workbenchViewAll(int count);

  /// No description provided for @workbenchLoadMore.
  ///
  /// In zh, this message translates to:
  /// **'加载更多'**
  String get workbenchLoadMore;

  /// No description provided for @workbenchShownOf.
  ///
  /// In zh, this message translates to:
  /// **'已显示 {shown} / {total}'**
  String workbenchShownOf(int shown, int total);

  /// No description provided for @workbenchNextStep.
  ///
  /// In zh, this message translates to:
  /// **'下一步建议'**
  String get workbenchNextStep;

  /// No description provided for @workbenchNow.
  ///
  /// In zh, this message translates to:
  /// **'现在'**
  String get workbenchNow;

  /// No description provided for @workbenchKeyMetrics.
  ///
  /// In zh, this message translates to:
  /// **'关键指标'**
  String get workbenchKeyMetrics;

  /// No description provided for @workbenchEvidence.
  ///
  /// In zh, this message translates to:
  /// **'证据'**
  String get workbenchEvidence;

  /// No description provided for @workbenchLifecycle.
  ///
  /// In zh, this message translates to:
  /// **'生命周期'**
  String get workbenchLifecycle;

  /// No description provided for @workbenchAffected.
  ///
  /// In zh, this message translates to:
  /// **'影响数量'**
  String get workbenchAffected;

  /// No description provided for @workbenchSeverity.
  ///
  /// In zh, this message translates to:
  /// **'级别'**
  String get workbenchSeverity;

  /// No description provided for @workbenchFirstReport.
  ///
  /// In zh, this message translates to:
  /// **'最早上报'**
  String get workbenchFirstReport;

  /// No description provided for @workbenchAiBand.
  ///
  /// In zh, this message translates to:
  /// **'AI 结论'**
  String get workbenchAiBand;

  /// No description provided for @workbenchAiScore.
  ///
  /// In zh, this message translates to:
  /// **'技术评分'**
  String get workbenchAiScore;

  /// No description provided for @workbenchEvidenceCount.
  ///
  /// In zh, this message translates to:
  /// **'证据数量'**
  String get workbenchEvidenceCount;

  /// No description provided for @workbenchUnread.
  ///
  /// In zh, this message translates to:
  /// **'未读'**
  String get workbenchUnread;

  /// No description provided for @workbenchRecommendFence.
  ///
  /// In zh, this message translates to:
  /// **'先定位围栏与受影响牲畜'**
  String get workbenchRecommendFence;

  /// No description provided for @workbenchRecommendLivestock.
  ///
  /// In zh, this message translates to:
  /// **'先查看病程与关键指标'**
  String get workbenchRecommendLivestock;

  /// No description provided for @workbenchRecommendDevice.
  ///
  /// In zh, this message translates to:
  /// **'先检查设备佩戴与信号'**
  String get workbenchRecommendDevice;

  /// No description provided for @workbenchRecommendHerd.
  ///
  /// In zh, this message translates to:
  /// **'先确认牛群异常分布'**
  String get workbenchRecommendHerd;

  /// No description provided for @workbenchRecommendResolved.
  ///
  /// In zh, this message translates to:
  /// **'确认处理结果与后续观察'**
  String get workbenchRecommendResolved;

  /// No description provided for @workbenchActionMap.
  ///
  /// In zh, this message translates to:
  /// **'联动地图'**
  String get workbenchActionMap;

  /// No description provided for @workbenchActionTrajectory.
  ///
  /// In zh, this message translates to:
  /// **'轨迹'**
  String get workbenchActionTrajectory;

  /// No description provided for @workbenchActionMarkRead.
  ///
  /// In zh, this message translates to:
  /// **'标记已读'**
  String get workbenchActionMarkRead;

  /// No description provided for @workbenchActionProcess.
  ///
  /// In zh, this message translates to:
  /// **'处理'**
  String get workbenchActionProcess;

  /// No description provided for @workbenchActionLivestock.
  ///
  /// In zh, this message translates to:
  /// **'牛详情'**
  String get workbenchActionLivestock;

  /// No description provided for @workbenchActionFence.
  ///
  /// In zh, this message translates to:
  /// **'围栏'**
  String get workbenchActionFence;

  /// No description provided for @workbenchActionDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get workbenchActionDevice;

  /// No description provided for @workbenchActionAi.
  ///
  /// In zh, this message translates to:
  /// **'AI 证据'**
  String get workbenchActionAi;

  /// No description provided for @workbenchTechnicalEvidence.
  ///
  /// In zh, this message translates to:
  /// **'技术证据已折叠'**
  String get workbenchTechnicalEvidence;

  /// No description provided for @workbenchResolvedAt.
  ///
  /// In zh, this message translates to:
  /// **'处理时间'**
  String get workbenchResolvedAt;

  /// No description provided for @workbenchProcessedToast.
  ///
  /// In zh, this message translates to:
  /// **'告警已处理'**
  String get workbenchProcessedToast;

  /// No description provided for @workbenchReadToast.
  ///
  /// In zh, this message translates to:
  /// **'已标记为已读'**
  String get workbenchReadToast;

  /// No description provided for @workbenchEmpty.
  ///
  /// In zh, this message translates to:
  /// **'当前筛选无告警'**
  String get workbenchEmpty;

  /// No description provided for @workbenchEmptyHint.
  ///
  /// In zh, this message translates to:
  /// **'试试切换风险桶或资产范围'**
  String get workbenchEmptyHint;

  /// No description provided for @workbenchAiRanking.
  ///
  /// In zh, this message translates to:
  /// **'谁最需要关注'**
  String get workbenchAiRanking;

  /// No description provided for @workbenchClose.
  ///
  /// In zh, this message translates to:
  /// **'关闭'**
  String get workbenchClose;

  /// No description provided for @livestockSignalHealthNormal.
  ///
  /// In zh, this message translates to:
  /// **'健康'**
  String get livestockSignalHealthNormal;

  /// No description provided for @livestockSignalHealthWatch.
  ///
  /// In zh, this message translates to:
  /// **'关注'**
  String get livestockSignalHealthWatch;

  /// No description provided for @livestockSignalHealthCritical.
  ///
  /// In zh, this message translates to:
  /// **'异常'**
  String get livestockSignalHealthCritical;

  /// No description provided for @livestockSignalAiObserve.
  ///
  /// In zh, this message translates to:
  /// **'AI 观察'**
  String get livestockSignalAiObserve;

  /// No description provided for @livestockSignalAiAlert.
  ///
  /// In zh, this message translates to:
  /// **'AI 异常'**
  String get livestockSignalAiAlert;

  /// No description provided for @livestockSignalFenceApproach.
  ///
  /// In zh, this message translates to:
  /// **'接近围栏'**
  String get livestockSignalFenceApproach;

  /// No description provided for @livestockSignalFenceBreach.
  ///
  /// In zh, this message translates to:
  /// **'越出围栏'**
  String get livestockSignalFenceBreach;

  /// No description provided for @livestockSignalPresenceReturnHome.
  ///
  /// In zh, this message translates to:
  /// **'待归栏'**
  String get livestockSignalPresenceReturnHome;

  /// No description provided for @livestockSignalDeviceOffline.
  ///
  /// In zh, this message translates to:
  /// **'设备离线'**
  String get livestockSignalDeviceOffline;

  /// No description provided for @livestockSignalDeviceFault.
  ///
  /// In zh, this message translates to:
  /// **'设备故障'**
  String get livestockSignalDeviceFault;

  /// No description provided for @livestockSignalMoreCount.
  ///
  /// In zh, this message translates to:
  /// **'+{count}'**
  String livestockSignalMoreCount(int count);

  /// No description provided for @livestockMetricRumenTemperature.
  ///
  /// In zh, this message translates to:
  /// **'瘤胃温度'**
  String get livestockMetricRumenTemperature;

  /// No description provided for @livestockMetricTemperatureValue.
  ///
  /// In zh, this message translates to:
  /// **'{value}°C'**
  String livestockMetricTemperatureValue(double value);

  /// No description provided for @livestockMetricRumenMotility.
  ///
  /// In zh, this message translates to:
  /// **'蠕动次数'**
  String get livestockMetricRumenMotility;

  /// No description provided for @livestockMetricMotilityValue.
  ///
  /// In zh, this message translates to:
  /// **'{value} 次/分'**
  String livestockMetricMotilityValue(double value);

  /// No description provided for @livestockMetricNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无数据'**
  String get livestockMetricNoData;

  /// No description provided for @livestockMetricDelayed.
  ///
  /// In zh, this message translates to:
  /// **'数据延迟'**
  String get livestockMetricDelayed;

  /// No description provided for @livestockMetricStale.
  ///
  /// In zh, this message translates to:
  /// **'数据过期'**
  String get livestockMetricStale;

  /// No description provided for @mapSignalNoPosition.
  ///
  /// In zh, this message translates to:
  /// **'无定位'**
  String get mapSignalNoPosition;

  /// No description provided for @mapSignalNoPositionLivestock.
  ///
  /// In zh, this message translates to:
  /// **'无定位：{codes}'**
  String mapSignalNoPositionLivestock(String codes);

  /// No description provided for @mapSignalDelayedPosition.
  ///
  /// In zh, this message translates to:
  /// **'定位延迟'**
  String get mapSignalDelayedPosition;

  /// No description provided for @mapSignalStalePosition.
  ///
  /// In zh, this message translates to:
  /// **'定位过期'**
  String get mapSignalStalePosition;

  /// No description provided for @signalSyncStale.
  ///
  /// In zh, this message translates to:
  /// **'实时信号同步中断，正在自动恢复'**
  String get signalSyncStale;

  /// No description provided for @signalSyncRetry.
  ///
  /// In zh, this message translates to:
  /// **'立即重试'**
  String get signalSyncRetry;

  /// No description provided for @signalSyncForbidden.
  ///
  /// In zh, this message translates to:
  /// **'当前账号无权获取该牧场的实时信号，实时位置与状态不可用'**
  String get signalSyncForbidden;

  /// No description provided for @signalSyncConnecting.
  ///
  /// In zh, this message translates to:
  /// **'正在连接实时信号…'**
  String get signalSyncConnecting;

  /// No description provided for @epidemicNoSourceTitle.
  ///
  /// In zh, this message translates to:
  /// **'暂无标记的疑似源头'**
  String get epidemicNoSourceTitle;

  /// No description provided for @epidemicNoSourceBodyV2.
  ///
  /// In zh, this message translates to:
  /// **'当前牧场还没有确认染病的牲畜。从围栏页选择牛只，在详情页即可标记疑似患病，系统将自动生成接触追踪与处置建议。'**
  String get epidemicNoSourceBodyV2;

  /// No description provided for @epidemicGoPickLivestock.
  ///
  /// In zh, this message translates to:
  /// **'去选择病牛'**
  String get epidemicGoPickLivestock;

  /// No description provided for @markDiseasedFromAlarm.
  ///
  /// In zh, this message translates to:
  /// **'来自告警'**
  String get markDiseasedFromAlarm;

  /// No description provided for @alertsMarkAsSource.
  ///
  /// In zh, this message translates to:
  /// **'标记为源头'**
  String get alertsMarkAsSource;

  /// No description provided for @markDiseasedTitle.
  ///
  /// In zh, this message translates to:
  /// **'标记疑似患病源头'**
  String get markDiseasedTitle;

  /// No description provided for @markDiseasedDiseaseLabel.
  ///
  /// In zh, this message translates to:
  /// **'病种（单选）'**
  String get markDiseasedDiseaseLabel;

  /// No description provided for @markDiseasedFootMouth.
  ///
  /// In zh, this message translates to:
  /// **'口蹄疫疑似'**
  String get markDiseasedFootMouth;

  /// No description provided for @markDiseasedTuberculosis.
  ///
  /// In zh, this message translates to:
  /// **'牛结核疑似'**
  String get markDiseasedTuberculosis;

  /// No description provided for @markDiseasedBrucellosis.
  ///
  /// In zh, this message translates to:
  /// **'布病疑似'**
  String get markDiseasedBrucellosis;

  /// No description provided for @markDiseasedDiarrhea.
  ///
  /// In zh, this message translates to:
  /// **'腹泻类疾病'**
  String get markDiseasedDiarrhea;

  /// No description provided for @markDiseasedOther.
  ///
  /// In zh, this message translates to:
  /// **'其他'**
  String get markDiseasedOther;

  /// No description provided for @markDiseasedOtherHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入病种名称（必填）'**
  String get markDiseasedOtherHint;

  /// No description provided for @markDiseasedHint.
  ///
  /// In zh, this message translates to:
  /// **'标记后将立即分析该牛近 72 小时的接触轨迹，生成接触追踪与处置建议。'**
  String get markDiseasedHint;

  /// No description provided for @markDiseasedConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认标记'**
  String get markDiseasedConfirm;

  /// No description provided for @markDiseasedDone.
  ///
  /// In zh, this message translates to:
  /// **'已标记，接触分析完成（{contacts} 次接触）'**
  String markDiseasedDone(int contacts);

  /// No description provided for @markDiseasedNoGps.
  ///
  /// In zh, this message translates to:
  /// **'已标记，但近 72 小时无定位轨迹，接触网络为空'**
  String get markDiseasedNoGps;

  /// No description provided for @markDiseasedFailedTryAgain.
  ///
  /// In zh, this message translates to:
  /// **'标记失败，请重试'**
  String get markDiseasedFailedTryAgain;

  /// No description provided for @markDiseasedEntryButton.
  ///
  /// In zh, this message translates to:
  /// **'🦠 标记疑似患病'**
  String get markDiseasedEntryButton;

  /// No description provided for @unmarkDiseasedButton.
  ///
  /// In zh, this message translates to:
  /// **'取消染病标记'**
  String get unmarkDiseasedButton;

  /// No description provided for @viewWorkbenchButton.
  ///
  /// In zh, this message translates to:
  /// **'查看疫病防控'**
  String get viewWorkbenchButton;

  /// No description provided for @markedSourceDuration.
  ///
  /// In zh, this message translates to:
  /// **'已标记 {duration}'**
  String markedSourceDuration(String duration);

  /// No description provided for @markedSourceContacts.
  ///
  /// In zh, this message translates to:
  /// **'接触 {count} 头 · 见「疫病防控」工作台'**
  String markedSourceContacts(int count);

  /// No description provided for @unmarkConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'取消染病标记？'**
  String get unmarkConfirmTitle;

  /// No description provided for @unmarkConfirmBody.
  ///
  /// In zh, this message translates to:
  /// **'将同时取消 {livestockCode} 作为源头的全部未完成处置单。'**
  String unmarkConfirmBody(String livestockCode);

  /// No description provided for @unmarkKeep.
  ///
  /// In zh, this message translates to:
  /// **'保留标记'**
  String get unmarkKeep;

  /// No description provided for @unmarkConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认取消'**
  String get unmarkConfirm;

  /// No description provided for @unmarkDone.
  ///
  /// In zh, this message translates to:
  /// **'已取消染病标记'**
  String get unmarkDone;

  /// No description provided for @upsellTitle.
  ///
  /// In zh, this message translates to:
  /// **'疫病防控需要 Premium'**
  String get upsellTitle;

  /// No description provided for @upsellBody.
  ///
  /// In zh, this message translates to:
  /// **'标记疑似患病、接触追踪与四级处置属于 Premium 功能（epidemic_alert）。'**
  String get upsellBody;

  /// No description provided for @upsellLater.
  ///
  /// In zh, this message translates to:
  /// **'暂不升级'**
  String get upsellLater;

  /// No description provided for @upsellLearnMore.
  ///
  /// In zh, this message translates to:
  /// **'了解 Premium'**
  String get upsellLearnMore;

  /// No description provided for @durationMinutesShort.
  ///
  /// In zh, this message translates to:
  /// **'{minutes} 分钟'**
  String durationMinutesShort(int minutes);

  /// No description provided for @durationHoursShort.
  ///
  /// In zh, this message translates to:
  /// **'{hours} 小时'**
  String durationHoursShort(int hours);

  /// No description provided for @durationDaysShort.
  ///
  /// In zh, this message translates to:
  /// **'{days} 天'**
  String durationDaysShort(int days);

  /// No description provided for @fenceEditTargetMissing.
  ///
  /// In zh, this message translates to:
  /// **'该围栏已被删除，编辑已取消'**
  String get fenceEditTargetMissing;

  /// No description provided for @epidemicPathRiskHint.
  ///
  /// In zh, this message translates to:
  /// **'按接触事件风险分累加（0-100），仅显示 ≥70 的高风险路径'**
  String get epidemicPathRiskHint;

  /// No description provided for @epidemicPathSourceTag.
  ///
  /// In zh, this message translates to:
  /// **'源头'**
  String get epidemicPathSourceTag;

  /// No description provided for @epidemicDispositionRegistered.
  ///
  /// In zh, this message translates to:
  /// **'已为 {livestock} 登记「{action}」任务{due}'**
  String epidemicDispositionRegistered(
    String livestock,
    String action,
    String due,
  );

  /// No description provided for @epidemicDispositionExisting.
  ///
  /// In zh, this message translates to:
  /// **'{livestock} 已有进行中的「{action}」任务'**
  String epidemicDispositionExisting(Object action, Object livestock);

  /// No description provided for @epidemicDispositionDone.
  ///
  /// In zh, this message translates to:
  /// **'{livestock} 的「{action}」任务已完成'**
  String epidemicDispositionDone(Object action, Object livestock);

  /// No description provided for @epidemicDispositionCancelled.
  ///
  /// In zh, this message translates to:
  /// **'{livestock} 的「{action}」任务已取消'**
  String epidemicDispositionCancelled(Object action, Object livestock);

  /// No description provided for @epidemicDispositionRegisterFailed.
  ///
  /// In zh, this message translates to:
  /// **'登记失败，请重试'**
  String get epidemicDispositionRegisterFailed;

  /// No description provided for @epidemicCompleteAction.
  ///
  /// In zh, this message translates to:
  /// **'完成'**
  String get epidemicCompleteAction;

  /// No description provided for @epidemicCancelAction.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get epidemicCancelAction;

  /// No description provided for @epidemicCompleteConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认将 {livestock} 的「{action}」任务标记为已完成？'**
  String epidemicCompleteConfirm(Object action, Object livestock);

  /// No description provided for @epidemicCancelConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认取消 {livestock} 的「{action}」任务？取消后可重新登记。'**
  String epidemicCancelConfirm(Object action, Object livestock);

  /// No description provided for @epidemicDispRegisteredTag.
  ///
  /// In zh, this message translates to:
  /// **'已登记'**
  String get epidemicDispRegisteredTag;

  /// No description provided for @epidemicDispositionDueBy.
  ///
  /// In zh, this message translates to:
  /// **'，请在 {due} 前完成'**
  String epidemicDispositionDueBy(Object due);

  /// No description provided for @epidemicDispCompletedTag.
  ///
  /// In zh, this message translates to:
  /// **'已完成'**
  String get epidemicDispCompletedTag;

  /// No description provided for @epidemicDispCancelledTag.
  ///
  /// In zh, this message translates to:
  /// **'已取消'**
  String get epidemicDispCancelledTag;

  /// No description provided for @healthPhysiologyTitle.
  ///
  /// In zh, this message translates to:
  /// **'生理记录'**
  String get healthPhysiologyTitle;

  /// No description provided for @healthPhysiologyStageLactating.
  ///
  /// In zh, this message translates to:
  /// **'泌乳期 · 第 {n} 天'**
  String healthPhysiologyStageLactating(int n);

  /// No description provided for @healthPhysiologyStageDry.
  ///
  /// In zh, this message translates to:
  /// **'干奶期'**
  String get healthPhysiologyStageDry;

  /// No description provided for @healthPhysiologyEventCalving.
  ///
  /// In zh, this message translates to:
  /// **'产犊'**
  String get healthPhysiologyEventCalving;

  /// No description provided for @healthPhysiologyEventBreeding.
  ///
  /// In zh, this message translates to:
  /// **'配种'**
  String get healthPhysiologyEventBreeding;

  /// No description provided for @healthPhysiologyEventPregnancyCheck.
  ///
  /// In zh, this message translates to:
  /// **'妊娠检查'**
  String get healthPhysiologyEventPregnancyCheck;

  /// No description provided for @healthPhysiologyEventDryOff.
  ///
  /// In zh, this message translates to:
  /// **'干奶'**
  String get healthPhysiologyEventDryOff;

  /// No description provided for @healthPhysiologyEventIllness.
  ///
  /// In zh, this message translates to:
  /// **'发病'**
  String get healthPhysiologyEventIllness;

  /// No description provided for @healthPhysiologyEventRecovery.
  ///
  /// In zh, this message translates to:
  /// **'康复'**
  String get healthPhysiologyEventRecovery;

  /// No description provided for @healthPhysiologyAddRecord.
  ///
  /// In zh, this message translates to:
  /// **'＋ 记录'**
  String get healthPhysiologyAddRecord;

  /// No description provided for @healthPhysiologyEmptyTitle.
  ///
  /// In zh, this message translates to:
  /// **'尚无生理记录'**
  String get healthPhysiologyEmptyTitle;

  /// No description provided for @healthPhysiologyEmptyHint.
  ///
  /// In zh, this message translates to:
  /// **'点“＋ 记录”开始建档'**
  String get healthPhysiologyEmptyHint;

  /// No description provided for @healthPhysiologyWindowActive.
  ///
  /// In zh, this message translates to:
  /// **'窗口中'**
  String get healthPhysiologyWindowActive;

  /// No description provided for @healthPhysiologySourceManual.
  ///
  /// In zh, this message translates to:
  /// **'手工录入'**
  String get healthPhysiologySourceManual;

  /// No description provided for @healthPhysiologySourceDisposition.
  ///
  /// In zh, this message translates to:
  /// **'来源：疫病处置单 #{refId} · 处置中'**
  String healthPhysiologySourceDisposition(int refId);

  /// No description provided for @healthPhysiologySourceAlertConfirm.
  ///
  /// In zh, this message translates to:
  /// **'告警确认'**
  String get healthPhysiologySourceAlertConfirm;

  /// No description provided for @healthPhysiologyErrorTitle.
  ///
  /// In zh, this message translates to:
  /// **'⚠️ 生理记录暂时不可用'**
  String get healthPhysiologyErrorTitle;

  /// No description provided for @healthPhysiologyErrorDesc.
  ///
  /// In zh, this message translates to:
  /// **'数据没有丢失——服务恢复后自动重试。'**
  String get healthPhysiologyErrorDesc;

  /// No description provided for @healthPhysiologyRetry.
  ///
  /// In zh, this message translates to:
  /// **'重新加载'**
  String get healthPhysiologyRetry;

  /// No description provided for @healthPhysiologySheetTitle.
  ///
  /// In zh, this message translates to:
  /// **'新增生理记录'**
  String get healthPhysiologySheetTitle;

  /// No description provided for @healthPhysiologyOccurredDate.
  ///
  /// In zh, this message translates to:
  /// **'发生日期'**
  String get healthPhysiologyOccurredDate;

  /// No description provided for @healthPhysiologyNoteHint.
  ///
  /// In zh, this message translates to:
  /// **'备注（选填，≤500 字）…'**
  String get healthPhysiologyNoteHint;

  /// No description provided for @healthPhysiologyIllnessNote.
  ///
  /// In zh, this message translates to:
  /// **'录“发病”无结束日期字段——康复日后录“康复”事件即闭合窗口。'**
  String get healthPhysiologyIllnessNote;

  /// No description provided for @healthPhysiologySaveFailed.
  ///
  /// In zh, this message translates to:
  /// **'保存失败，请稍后重试'**
  String get healthPhysiologySaveFailed;

  /// No description provided for @healthPhysiologyEditSheetTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑生理记录'**
  String get healthPhysiologyEditSheetTitle;

  /// No description provided for @healthPhysiologyDeleteTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除生理记录'**
  String get healthPhysiologyDeleteTitle;

  /// No description provided for @healthPhysiologyDeleteConfirm.
  ///
  /// In zh, this message translates to:
  /// **'删除后不可恢复，确定删除这条记录吗？'**
  String get healthPhysiologyDeleteConfirm;

  /// No description provided for @healthPhysiologyDelete.
  ///
  /// In zh, this message translates to:
  /// **'删除'**
  String get healthPhysiologyDelete;

  /// No description provided for @healthDrinkingTitle.
  ///
  /// In zh, this message translates to:
  /// **'饮水行为'**
  String get healthDrinkingTitle;

  /// No description provided for @healthDrinkingTodayCount.
  ///
  /// In zh, this message translates to:
  /// **'{n} 次 / 今日'**
  String healthDrinkingTodayCount(int n);

  /// No description provided for @healthDrinkingTodayUnit.
  ///
  /// In zh, this message translates to:
  /// **'次 / 今日'**
  String get healthDrinkingTodayUnit;

  /// No description provided for @healthDrinkingLastDrink.
  ///
  /// In zh, this message translates to:
  /// **'上次饮水'**
  String get healthDrinkingLastDrink;

  /// No description provided for @healthDrinkingMinutesAgo.
  ///
  /// In zh, this message translates to:
  /// **'{n} 分钟前'**
  String healthDrinkingMinutesAgo(int n);

  /// No description provided for @healthDrinkingYesterdayAt.
  ///
  /// In zh, this message translates to:
  /// **'昨天 {time}'**
  String healthDrinkingYesterdayAt(String time);

  /// No description provided for @healthDrinkingPeerBaseline.
  ///
  /// In zh, this message translates to:
  /// **'同类{group}均值 {n} 次/日'**
  String healthDrinkingPeerBaseline(String group, String n);

  /// No description provided for @healthDrinkingOwnBaseline.
  ///
  /// In zh, this message translates to:
  /// **'本牛基线 {m} 次/日'**
  String healthDrinkingOwnBaseline(String m);

  /// No description provided for @healthDrinkingPeerInsufficient.
  ///
  /// In zh, this message translates to:
  /// **'同类样本暂不足（需 ≥{minDays} 个达标样本日）'**
  String healthDrinkingPeerInsufficient(int minDays);

  /// No description provided for @healthDrinkingPeerGroupLactating.
  ///
  /// In zh, this message translates to:
  /// **'成母牛'**
  String get healthDrinkingPeerGroupLactating;

  /// No description provided for @healthDrinkingPeerGroupDry.
  ///
  /// In zh, this message translates to:
  /// **'干奶'**
  String get healthDrinkingPeerGroupDry;

  /// No description provided for @healthDrinkingFeverContext.
  ///
  /// In zh, this message translates to:
  /// **'{date} {n} 次：当日发热覆盖约 {percent}%，发热期间饮水减少属常见现象；发热期数据不参与异常判定与基线计算'**
  String healthDrinkingFeverContext(String date, int n, int percent);

  /// No description provided for @healthDrinkingDayMon.
  ///
  /// In zh, this message translates to:
  /// **'一'**
  String get healthDrinkingDayMon;

  /// No description provided for @healthDrinkingDayTue.
  ///
  /// In zh, this message translates to:
  /// **'二'**
  String get healthDrinkingDayTue;

  /// No description provided for @healthDrinkingDayWed.
  ///
  /// In zh, this message translates to:
  /// **'三'**
  String get healthDrinkingDayWed;

  /// No description provided for @healthDrinkingDayThu.
  ///
  /// In zh, this message translates to:
  /// **'四'**
  String get healthDrinkingDayThu;

  /// No description provided for @healthDrinkingDayFri.
  ///
  /// In zh, this message translates to:
  /// **'五'**
  String get healthDrinkingDayFri;

  /// No description provided for @healthDrinkingDaySat.
  ///
  /// In zh, this message translates to:
  /// **'六'**
  String get healthDrinkingDaySat;

  /// No description provided for @healthDrinkingDaySun.
  ///
  /// In zh, this message translates to:
  /// **'日'**
  String get healthDrinkingDaySun;

  /// No description provided for @healthDrinkingDayToday.
  ///
  /// In zh, this message translates to:
  /// **'今'**
  String get healthDrinkingDayToday;

  /// No description provided for @healthDrinkingWeekdayPrefix.
  ///
  /// In zh, this message translates to:
  /// **'周'**
  String get healthDrinkingWeekdayPrefix;

  /// No description provided for @healthDrinkingStateNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无饮水数据'**
  String get healthDrinkingStateNoData;

  /// No description provided for @healthDrinkingNoDataDesc.
  ///
  /// In zh, this message translates to:
  /// **'该牲畜尚未绑定瘤胃胶囊，绑定后约 24 小时内建立基线并开始统计'**
  String get healthDrinkingNoDataDesc;

  /// No description provided for @healthDrinkingNoDataChip.
  ///
  /// In zh, this message translates to:
  /// **'未绑定 RBC 胶囊'**
  String get healthDrinkingNoDataChip;

  /// No description provided for @healthDrinkingStateBuilding.
  ///
  /// In zh, this message translates to:
  /// **'基线建立中'**
  String get healthDrinkingStateBuilding;

  /// No description provided for @healthDrinkingBuildingDesc.
  ///
  /// In zh, this message translates to:
  /// **'已积累 {n} 天数据，检测算法需 ≥{min} 天有效数据才能可靠区分饮水谷与体温波动'**
  String healthDrinkingBuildingDesc(int n, int min);

  /// No description provided for @healthDrinkingBuildingChip.
  ///
  /// In zh, this message translates to:
  /// **'{n} / {min} 天'**
  String healthDrinkingBuildingChip(int n, int min);

  /// No description provided for @healthDrinkingStateBackfill.
  ///
  /// In zh, this message translates to:
  /// **'数据补传中'**
  String get healthDrinkingStateBackfill;

  /// No description provided for @healthDrinkingStateError.
  ///
  /// In zh, this message translates to:
  /// **'饮水数据暂时不可用'**
  String get healthDrinkingStateError;

  /// No description provided for @healthDrinkingErrorDesc.
  ///
  /// In zh, this message translates to:
  /// **'检测服务暂时无法访问，你的数据没有丢失——恢复后（通常几分钟内）将自动补算今日统计。'**
  String get healthDrinkingErrorDesc;

  /// No description provided for @healthDrinkingRetry.
  ///
  /// In zh, this message translates to:
  /// **'重新加载'**
  String get healthDrinkingRetry;

  /// No description provided for @healthDrinkingDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'饮水行为详情'**
  String get healthDrinkingDetailTitle;

  /// No description provided for @healthDrinkingTimeDistribution.
  ///
  /// In zh, this message translates to:
  /// **'今日饮水时刻分布'**
  String get healthDrinkingTimeDistribution;

  /// No description provided for @healthDrinkingTotalToday.
  ///
  /// In zh, this message translates to:
  /// **'共 {n} 次'**
  String healthDrinkingTotalToday(int n);

  /// No description provided for @healthDrinkingConcentration.
  ///
  /// In zh, this message translates to:
  /// **'{percent}% 饮水集中在饲喂/挤奶后，与本牛日常习惯一致'**
  String healthDrinkingConcentration(int percent);

  /// No description provided for @healthDrinkingTempOverlay.
  ///
  /// In zh, this message translates to:
  /// **'48h 温度×饮水'**
  String get healthDrinkingTempOverlay;

  /// No description provided for @healthDrinkingSegSelf.
  ///
  /// In zh, this message translates to:
  /// **'本牛'**
  String get healthDrinkingSegSelf;

  /// No description provided for @healthDrinkingSegPeer.
  ///
  /// In zh, this message translates to:
  /// **'同类'**
  String get healthDrinkingSegPeer;

  /// No description provided for @healthDrinkingHonestyNote.
  ///
  /// In zh, this message translates to:
  /// **'数据为瘤胃温度自动检测，更新延迟约 30 分钟；夏季水温接近体温时部分饮水可能未被识别（检出的均可靠）。发热期数据不参与异常判定与基线计算。'**
  String get healthDrinkingHonestyNote;

  /// No description provided for @healthDrinkingTempUnavailable.
  ///
  /// In zh, this message translates to:
  /// **'暂无温度数据'**
  String get healthDrinkingTempUnavailable;

  /// No description provided for @healthDrinkingLegendTemp.
  ///
  /// In zh, this message translates to:
  /// **'瘤胃温度'**
  String get healthDrinkingLegendTemp;

  /// No description provided for @healthDrinkingLegendValley.
  ///
  /// In zh, this message translates to:
  /// **'饮水谷（点=谷底）'**
  String get healthDrinkingLegendValley;

  /// No description provided for @healthDrinkingLegendBaseline.
  ///
  /// In zh, this message translates to:
  /// **'基线'**
  String get healthDrinkingLegendBaseline;

  /// No description provided for @healthDrinkingLegendFever.
  ///
  /// In zh, this message translates to:
  /// **'发热期+6h 缓冲'**
  String get healthDrinkingLegendFever;

  /// No description provided for @healthDrinkingLegendEvent.
  ///
  /// In zh, this message translates to:
  /// **'饮水事件（谷底≈饮水结束）'**
  String get healthDrinkingLegendEvent;

  /// No description provided for @healthDrinkingLegendZone.
  ///
  /// In zh, this message translates to:
  /// **'饲喂/挤奶时段'**
  String get healthDrinkingLegendZone;

  /// No description provided for @healthDrinkingZoneFeed.
  ///
  /// In zh, this message translates to:
  /// **'饲喂后'**
  String get healthDrinkingZoneFeed;

  /// No description provided for @healthDrinkingZoneMilking.
  ///
  /// In zh, this message translates to:
  /// **'挤奶后'**
  String get healthDrinkingZoneMilking;

  /// No description provided for @healthDrinkingZoneEvening.
  ///
  /// In zh, this message translates to:
  /// **'傍晚高峰'**
  String get healthDrinkingZoneEvening;

  /// No description provided for @healthDrinkingAxisHour.
  ///
  /// In zh, this message translates to:
  /// **'{h}时'**
  String healthDrinkingAxisHour(int h);

  /// No description provided for @healthDrinkingPeerCompareTitle.
  ///
  /// In zh, this message translates to:
  /// **'同类成母牛均值对比'**
  String get healthDrinkingPeerCompareTitle;

  /// No description provided for @healthDrinkingPeerCompareSelf.
  ///
  /// In zh, this message translates to:
  /// **'本牛近 7 日'**
  String get healthDrinkingPeerCompareSelf;

  /// No description provided for @healthDrinkingPeerComparePeer.
  ///
  /// In zh, this message translates to:
  /// **'同类均值'**
  String get healthDrinkingPeerComparePeer;

  /// No description provided for @healthDrinkingPerDay.
  ///
  /// In zh, this message translates to:
  /// **'{v} 次/日'**
  String healthDrinkingPerDay(String v);

  /// No description provided for @healthDrinkingPendingGroupTitle.
  ///
  /// In zh, this message translates to:
  /// **'待标记（{n}）'**
  String healthDrinkingPendingGroupTitle(int n);

  /// No description provided for @healthDrinkingEventListTitle.
  ///
  /// In zh, this message translates to:
  /// **'今日饮水事件（{n}）'**
  String healthDrinkingEventListTitle(int n);

  /// No description provided for @healthDrinkingConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认'**
  String get healthDrinkingConfirm;

  /// No description provided for @healthDrinkingReject.
  ///
  /// In zh, this message translates to:
  /// **'误报'**
  String get healthDrinkingReject;

  /// No description provided for @healthDrinkingLabelConfirmed.
  ///
  /// In zh, this message translates to:
  /// **'已确认'**
  String get healthDrinkingLabelConfirmed;

  /// No description provided for @healthDrinkingLabelRejected.
  ///
  /// In zh, this message translates to:
  /// **'误报'**
  String get healthDrinkingLabelRejected;

  /// No description provided for @healthDrinkingLabelUnlabeled.
  ///
  /// In zh, this message translates to:
  /// **'未标记'**
  String get healthDrinkingLabelUnlabeled;

  /// No description provided for @healthDrinkingNeedsVerification.
  ///
  /// In zh, this message translates to:
  /// **'待核实'**
  String get healthDrinkingNeedsVerification;

  /// No description provided for @healthDrinkingSourceManual.
  ///
  /// In zh, this message translates to:
  /// **'补录'**
  String get healthDrinkingSourceManual;

  /// No description provided for @healthDrinkingAddManual.
  ///
  /// In zh, this message translates to:
  /// **'＋ 漏报补录'**
  String get healthDrinkingAddManual;

  /// No description provided for @healthDrinkingNoEventsToday.
  ///
  /// In zh, this message translates to:
  /// **'今日未检出饮水事件'**
  String get healthDrinkingNoEventsToday;

  /// No description provided for @healthDrinkingSaveFailed.
  ///
  /// In zh, this message translates to:
  /// **'保存失败，请稍后重试'**
  String get healthDrinkingSaveFailed;

  /// No description provided for @healthDrinkingManualSheetTitle.
  ///
  /// In zh, this message translates to:
  /// **'补录饮水事件'**
  String get healthDrinkingManualSheetTitle;

  /// No description provided for @healthDrinkingManualTimeLabel.
  ///
  /// In zh, this message translates to:
  /// **'时刻'**
  String get healthDrinkingManualTimeLabel;

  /// No description provided for @healthDrinkingManualTimeHint.
  ///
  /// In zh, this message translates to:
  /// **'yyyy-MM-dd HH:mm（本地时间）'**
  String get healthDrinkingManualTimeHint;

  /// No description provided for @healthDrinkingManualTimeInvalid.
  ///
  /// In zh, this message translates to:
  /// **'时刻格式不正确，应为 yyyy-MM-dd HH:mm'**
  String get healthDrinkingManualTimeInvalid;

  /// No description provided for @healthDrinkingManualTimeFuture.
  ///
  /// In zh, this message translates to:
  /// **'时刻不能晚于现在'**
  String get healthDrinkingManualTimeFuture;

  /// No description provided for @healthDrinkingManualNoteHint.
  ///
  /// In zh, this message translates to:
  /// **'备注（选填，≤500 字）…'**
  String get healthDrinkingManualNoteHint;

  /// No description provided for @healthDrinkingTierBadge.
  ///
  /// In zh, this message translates to:
  /// **'Premium+'**
  String get healthDrinkingTierBadge;

  /// No description provided for @healthDrinkingLockedMessage.
  ///
  /// In zh, this message translates to:
  /// **'同类对比（按品种/月龄段分组）为 Premium 权益'**
  String get healthDrinkingLockedMessage;

  /// No description provided for @healthDrinkingUpgrade.
  ///
  /// In zh, this message translates to:
  /// **'升级解锁'**
  String get healthDrinkingUpgrade;

  /// No description provided for @healthDrinkingLayerFever.
  ///
  /// In zh, this message translates to:
  /// **'发热标记 ✓'**
  String get healthDrinkingLayerFever;

  /// No description provided for @healthDrinkingLayerDrinking.
  ///
  /// In zh, this message translates to:
  /// **'饮水事件 ✓'**
  String get healthDrinkingLayerDrinking;

  /// No description provided for @healthDrinkingLayerBaseline.
  ///
  /// In zh, this message translates to:
  /// **'基线 ✓'**
  String get healthDrinkingLayerBaseline;

  /// No description provided for @tenantCreateTitle.
  ///
  /// In zh, this message translates to:
  /// **'创建租户'**
  String get tenantCreateTitle;

  /// No description provided for @tenantCreateNameLabel.
  ///
  /// In zh, this message translates to:
  /// **'名称 *'**
  String get tenantCreateNameLabel;

  /// No description provided for @tenantCreateNameHint.
  ///
  /// In zh, this message translates to:
  /// **'请输入租户名称'**
  String get tenantCreateNameHint;

  /// No description provided for @tenantCreateNameRequired.
  ///
  /// In zh, this message translates to:
  /// **'名称不能为空'**
  String get tenantCreateNameRequired;

  /// No description provided for @tenantCreateContactNameLabel.
  ///
  /// In zh, this message translates to:
  /// **'联系人'**
  String get tenantCreateContactNameLabel;

  /// No description provided for @tenantCreateContactPhoneLabel.
  ///
  /// In zh, this message translates to:
  /// **'联系电话'**
  String get tenantCreateContactPhoneLabel;

  /// No description provided for @tenantCreateSubmit.
  ///
  /// In zh, this message translates to:
  /// **'创建'**
  String get tenantCreateSubmit;

  /// No description provided for @tenantCreateSuccess.
  ///
  /// In zh, this message translates to:
  /// **'租户创建成功'**
  String get tenantCreateSuccess;

  /// No description provided for @tenantCreateFailed.
  ///
  /// In zh, this message translates to:
  /// **'创建失败:'**
  String get tenantCreateFailed;

  /// No description provided for @tenantPilotCardTitle.
  ///
  /// In zh, this message translates to:
  /// **'云端试点授权'**
  String get tenantPilotCardTitle;

  /// No description provided for @tenantPilotCardDesc.
  ///
  /// In zh, this message translates to:
  /// **'将本租户订阅置为试用(TRIAL,全功能)。默认截止日为平台统一推广期;可按租户指定截止日。'**
  String get tenantPilotCardDesc;

  /// No description provided for @tenantPilotGrantButton.
  ///
  /// In zh, this message translates to:
  /// **'授予试点授权'**
  String get tenantPilotGrantButton;

  /// No description provided for @tenantPilotDialogTitle.
  ///
  /// In zh, this message translates to:
  /// **'授予云端试点授权'**
  String get tenantPilotDialogTitle;

  /// No description provided for @tenantPilotDialogDesc.
  ///
  /// In zh, this message translates to:
  /// **'截止日留空则使用平台默认(当前推广期统一截止 2027-10-01 肯尼亚时间);填写则本租户按指定日期到期。'**
  String get tenantPilotDialogDesc;

  /// No description provided for @tenantPilotDeadlineLabel.
  ///
  /// In zh, this message translates to:
  /// **'截止时刻(可选,UTC)'**
  String get tenantPilotDeadlineLabel;

  /// No description provided for @tenantPilotDeadlineHint.
  ///
  /// In zh, this message translates to:
  /// **'如 2027-09-30T21:00:00Z'**
  String get tenantPilotDeadlineHint;

  /// No description provided for @tenantPilotDeadlineHelper.
  ///
  /// In zh, this message translates to:
  /// **'肯尼亚 2027-10-01 00:00 = 2027-09-30T21:00:00Z(UTC+3)'**
  String get tenantPilotDeadlineHelper;

  /// No description provided for @tenantPilotDeadlineInvalid.
  ///
  /// In zh, this message translates to:
  /// **'格式无效,请输入 ISO-8601 UTC 时刻'**
  String get tenantPilotDeadlineInvalid;

  /// No description provided for @tenantPilotGrantSuccessPrefix.
  ///
  /// In zh, this message translates to:
  /// **'试点授权成功,到期:'**
  String get tenantPilotGrantSuccessPrefix;

  /// No description provided for @tenantPilotGrantFailedPrefix.
  ///
  /// In zh, this message translates to:
  /// **'授权失败:'**
  String get tenantPilotGrantFailedPrefix;

  /// No description provided for @tenantTimezoneLabel.
  ///
  /// In zh, this message translates to:
  /// **'所在时区'**
  String get tenantTimezoneLabel;

  /// No description provided for @tenantTimezoneHelper.
  ///
  /// In zh, this message translates to:
  /// **'该租户所有时间显示与按日统计的基准；留空跟随平台默认'**
  String get tenantTimezoneHelper;

  /// No description provided for @tenantPilotDeadlineNone.
  ///
  /// In zh, this message translates to:
  /// **'试点截止日：平台统一推广期(点击选择)'**
  String get tenantPilotDeadlineNone;

  /// No description provided for @tenantPilotDeadlineChosen.
  ///
  /// In zh, this message translates to:
  /// **'试点截止日：{date}（{tz} 当地 00:00）'**
  String tenantPilotDeadlineChosen(String date, String tz);

  /// No description provided for @authEmailInvalid.
  ///
  /// In zh, this message translates to:
  /// **'\"邮箱格式不正确\"'**
  String get authEmailInvalid;

  /// No description provided for @deviceTransferCardTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备移交'**
  String get deviceTransferCardTitle;

  /// No description provided for @deviceTransferCardHint.
  ///
  /// In zh, this message translates to:
  /// **'将其他租户名下的设备 EUI 移交到本租户（平台管理员操作，写入审计）'**
  String get deviceTransferCardHint;

  /// No description provided for @deviceTransferAction.
  ///
  /// In zh, this message translates to:
  /// **'移交设备'**
  String get deviceTransferAction;

  /// No description provided for @deviceTransferTitle.
  ///
  /// In zh, this message translates to:
  /// **'移交设备到本租户'**
  String get deviceTransferTitle;

  /// No description provided for @deviceTransferEuiLabel.
  ///
  /// In zh, this message translates to:
  /// **'LoRa EUI'**
  String get deviceTransferEuiLabel;

  /// No description provided for @deviceTransferLookup.
  ///
  /// In zh, this message translates to:
  /// **'查询设备'**
  String get deviceTransferLookup;

  /// No description provided for @deviceTransferCurrentOwner.
  ///
  /// In zh, this message translates to:
  /// **'当前租户'**
  String get deviceTransferCurrentOwner;

  /// No description provided for @deviceTransferActiveInstallationWarn.
  ///
  /// In zh, this message translates to:
  /// **'该设备仍有未拆除的安装绑定，请先解绑再移交'**
  String get deviceTransferActiveInstallationWarn;

  /// No description provided for @deviceTransferAlreadyHere.
  ///
  /// In zh, this message translates to:
  /// **'该设备已归属本租户，无需移交'**
  String get deviceTransferAlreadyHere;

  /// No description provided for @deviceTransferNotFound.
  ///
  /// In zh, this message translates to:
  /// **'未找到该 EUI 的设备档案'**
  String get deviceTransferNotFound;

  /// No description provided for @deviceTransferConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认移交'**
  String get deviceTransferConfirm;

  /// No description provided for @deviceTransferSuccess.
  ///
  /// In zh, this message translates to:
  /// **'设备 {eui} 已移交到本租户'**
  String deviceTransferSuccess(String eui);

  /// No description provided for @userCreatePasswordPolicyHint.
  ///
  /// In zh, this message translates to:
  /// **'≥8 位，须含大写/小写/数字/符号'**
  String get userCreatePasswordPolicyHint;

  /// No description provided for @userCreatePasswordInvalid.
  ///
  /// In zh, this message translates to:
  /// **'密码至少 8 位，且须同时包含大写字母、小写字母、数字和特殊符号'**
  String get userCreatePasswordInvalid;

  /// No description provided for @userCreateConfirmLabel.
  ///
  /// In zh, this message translates to:
  /// **'确认密码'**
  String get userCreateConfirmLabel;

  /// No description provided for @userCreateConfirmMismatch.
  ///
  /// In zh, this message translates to:
  /// **'两次输入的密码不一致'**
  String get userCreateConfirmMismatch;

  /// No description provided for @superPickerTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择进入身份'**
  String get superPickerTitle;

  /// No description provided for @superPickerSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'登录成功，请选择本次会话的进入身份'**
  String get superPickerSubtitle;

  /// No description provided for @superPickerAuditNote.
  ///
  /// In zh, this message translates to:
  /// **'进入后的页面与数据范围，与所选角色的真实用户完全一致；全程记录审计日志。'**
  String get superPickerAuditNote;

  /// No description provided for @superPickerRolePlatformAdmin.
  ///
  /// In zh, this message translates to:
  /// **'平台管理员'**
  String get superPickerRolePlatformAdmin;

  /// No description provided for @superPickerRoleB2bAdmin.
  ///
  /// In zh, this message translates to:
  /// **'租户管理员'**
  String get superPickerRoleB2bAdmin;

  /// No description provided for @superPickerRoleOwner.
  ///
  /// In zh, this message translates to:
  /// **'牧场主'**
  String get superPickerRoleOwner;

  /// No description provided for @superPickerRoleWorker.
  ///
  /// In zh, this message translates to:
  /// **'牧工'**
  String get superPickerRoleWorker;

  /// No description provided for @superPickerDescPlatformAdmin.
  ///
  /// In zh, this message translates to:
  /// **'平台运维 · 租户与用户管理 · 审计查询'**
  String get superPickerDescPlatformAdmin;

  /// No description provided for @superPickerDescB2bAdmin.
  ///
  /// In zh, this message translates to:
  /// **'B2B 控制台 · 设备 · 成员 · 订阅'**
  String get superPickerDescB2bAdmin;

  /// No description provided for @superPickerDescOwner.
  ///
  /// In zh, this message translates to:
  /// **'牧场完整功能 · 畜群 · 围栏 · 告警'**
  String get superPickerDescOwner;

  /// No description provided for @superPickerDescWorker.
  ///
  /// In zh, this message translates to:
  /// **'日常作业视角 · 以查看为主'**
  String get superPickerDescWorker;

  /// No description provided for @superPickerScopePlatform.
  ///
  /// In zh, this message translates to:
  /// **'平台级 · 免选租户'**
  String get superPickerScopePlatform;

  /// No description provided for @superPickerScopeTenant.
  ///
  /// In zh, this message translates to:
  /// **'需选租户'**
  String get superPickerScopeTenant;

  /// No description provided for @superPickerLogout.
  ///
  /// In zh, this message translates to:
  /// **'退出登录'**
  String get superPickerLogout;

  /// No description provided for @superPickerBadge.
  ///
  /// In zh, this message translates to:
  /// **'超级管理员'**
  String get superPickerBadge;

  /// No description provided for @superTenantTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择租户'**
  String get superTenantTitle;

  /// No description provided for @superTenantSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索租户名称'**
  String get superTenantSearchHint;

  /// No description provided for @superTenantCount.
  ///
  /// In zh, this message translates to:
  /// **'共 {count} 个租户（已删除的不显示）'**
  String superTenantCount(int count);

  /// No description provided for @superTenantDisabledHint.
  ///
  /// In zh, this message translates to:
  /// **'排障可进入'**
  String get superTenantDisabledHint;

  /// No description provided for @superTenantTrialExpired.
  ///
  /// In zh, this message translates to:
  /// **'试点已到期'**
  String get superTenantTrialExpired;

  /// No description provided for @superTenantNotEnterable.
  ///
  /// In zh, this message translates to:
  /// **'不可进入'**
  String get superTenantNotEnterable;

  /// No description provided for @superTenantPhaseTrial.
  ///
  /// In zh, this message translates to:
  /// **'试点'**
  String get superTenantPhaseTrial;

  /// No description provided for @superTenantPhaseBatch.
  ///
  /// In zh, this message translates to:
  /// **'批量'**
  String get superTenantPhaseBatch;

  /// No description provided for @superTenantFarms.
  ///
  /// In zh, this message translates to:
  /// **'{count} 个牧场'**
  String superTenantFarms(int count);

  /// No description provided for @superConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认进入身份'**
  String get superConfirmTitle;

  /// No description provided for @superConfirmBody.
  ///
  /// In zh, this message translates to:
  /// **'将以「{tenant} · {role}」身份进入系统，进入后可随时在顶部横幅切换或退出该身份。'**
  String superConfirmBody(String tenant, String role);

  /// No description provided for @superConfirmAuditNote.
  ///
  /// In zh, this message translates to:
  /// **'本次会话内的操作将以该身份记录审计日志（含超管代登标记）。'**
  String get superConfirmAuditNote;

  /// No description provided for @superConfirmDisabledWarning.
  ///
  /// In zh, this message translates to:
  /// **'该租户已停用：数据可能不是最新状态，仅建议用于售后排障查看。'**
  String get superConfirmDisabledWarning;

  /// No description provided for @superConfirmEnter.
  ///
  /// In zh, this message translates to:
  /// **'进入'**
  String get superConfirmEnter;

  /// No description provided for @superConfirmEnterAnyway.
  ///
  /// In zh, this message translates to:
  /// **'仍要进入'**
  String get superConfirmEnterAnyway;

  /// No description provided for @superActionCancel.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get superActionCancel;

  /// No description provided for @superTenantStatusActive.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get superTenantStatusActive;

  /// No description provided for @superTenantStatusDisabled.
  ///
  /// In zh, this message translates to:
  /// **'已停用'**
  String get superTenantStatusDisabled;

  /// No description provided for @superBannerTag.
  ///
  /// In zh, this message translates to:
  /// **'超管代登'**
  String get superBannerTag;

  /// No description provided for @superBannerActingAs.
  ///
  /// In zh, this message translates to:
  /// **'以【{tenant} · {role}】身份操作'**
  String superBannerActingAs(String tenant, String role);

  /// No description provided for @superBannerActingAsPlatform.
  ///
  /// In zh, this message translates to:
  /// **'以【{role}】身份操作'**
  String superBannerActingAsPlatform(String role);

  /// No description provided for @superBannerAuditSubtext.
  ///
  /// In zh, this message translates to:
  /// **'本次会话操作将记录审计日志'**
  String get superBannerAuditSubtext;

  /// No description provided for @superBannerSwitch.
  ///
  /// In zh, this message translates to:
  /// **'切换'**
  String get superBannerSwitch;

  /// No description provided for @superBannerExit.
  ///
  /// In zh, this message translates to:
  /// **'退出'**
  String get superBannerExit;

  /// No description provided for @superBannerSwitchExpired.
  ///
  /// In zh, this message translates to:
  /// **'免密切换已过期，请退出后重新登录'**
  String get superBannerSwitchExpired;

  /// No description provided for @superSwitchTitle.
  ///
  /// In zh, this message translates to:
  /// **'切换身份'**
  String get superSwitchTitle;

  /// No description provided for @superSwitchCurrent.
  ///
  /// In zh, this message translates to:
  /// **'当前：{value}'**
  String superSwitchCurrent(String value);

  /// No description provided for @superSwitchRecent.
  ///
  /// In zh, this message translates to:
  /// **'最近使用'**
  String get superSwitchRecent;

  /// No description provided for @superSwitchMore.
  ///
  /// In zh, this message translates to:
  /// **'选择其他身份…'**
  String get superSwitchMore;

  /// No description provided for @superSwitchMoreSub.
  ///
  /// In zh, this message translates to:
  /// **'返回完整选择器'**
  String get superSwitchMoreSub;

  /// No description provided for @superSwitchLogoutAll.
  ///
  /// In zh, this message translates to:
  /// **'退出全部身份并登出'**
  String get superSwitchLogoutAll;

  /// No description provided for @superSwitchExpiryHint.
  ///
  /// In zh, this message translates to:
  /// **'免密切换在登录后 60 分钟内可用，超时需重新登录'**
  String get superSwitchExpiryHint;

  /// No description provided for @superMineSwitchIdentity.
  ///
  /// In zh, this message translates to:
  /// **'切换身份'**
  String get superMineSwitchIdentity;

  /// No description provided for @subscriptionHealthTrialTitle.
  ///
  /// In zh, this message translates to:
  /// **'云端试点授权生效中'**
  String get subscriptionHealthTrialTitle;

  /// No description provided for @subscriptionHealthTrialBody.
  ///
  /// In zh, this message translates to:
  /// **'{days, plural, =1{试点将于 1 天后到期} other{试点将于 {days} 天后到期}}，到期后自动切换基础档，不会停止数据访问。'**
  String subscriptionHealthTrialBody(num days);

  /// No description provided for @subscriptionHealthRenewalFailedTitle.
  ///
  /// In zh, this message translates to:
  /// **'续费扣款失败 · 请补缴恢复'**
  String get subscriptionHealthRenewalFailedTitle;

  /// No description provided for @subscriptionHealthRenewalFailedBody.
  ///
  /// In zh, this message translates to:
  /// **'上次自动扣款未成功。完成补缴后立即恢复全部权益，无需等待。'**
  String get subscriptionHealthRenewalFailedBody;

  /// No description provided for @subscriptionHealthSuspendedTitle.
  ///
  /// In zh, this message translates to:
  /// **'订阅已暂停'**
  String get subscriptionHealthSuspendedTitle;

  /// No description provided for @subscriptionHealthSuspendedBody.
  ///
  /// In zh, this message translates to:
  /// **'订阅被平台暂停，请联系支持团队恢复。'**
  String get subscriptionHealthSuspendedBody;

  /// No description provided for @subscriptionHealthCancelledTitle.
  ///
  /// In zh, this message translates to:
  /// **'订阅已取消'**
  String get subscriptionHealthCancelledTitle;

  /// No description provided for @subscriptionHealthCancelledBody.
  ///
  /// In zh, this message translates to:
  /// **'订阅已取消。可随时重新订阅恢复服务；到期后 30 天内仍可导出全部数据。'**
  String get subscriptionHealthCancelledBody;

  /// No description provided for @subscriptionHealthExpiredTitle.
  ///
  /// In zh, this message translates to:
  /// **'订阅已到期 · 已切换基础档'**
  String get subscriptionHealthExpiredTitle;

  /// No description provided for @subscriptionHealthExpiredBody.
  ///
  /// In zh, this message translates to:
  /// **'平台不会停止您的数据访问：数据窗口已回落为 7 天，遥测导出预算降为 1000 次/天。续费后立即恢复。'**
  String get subscriptionHealthExpiredBody;

  /// No description provided for @subscriptionHealthExpiringTitle.
  ///
  /// In zh, this message translates to:
  /// **'{days, plural, =1{订阅将于 1 天后到期} other{订阅将于 {days} 天后到期}}'**
  String subscriptionHealthExpiringTitle(num days);

  /// No description provided for @subscriptionHealthExpiringBody.
  ///
  /// In zh, this message translates to:
  /// **'到期后数据窗口将回落，建议提前续费保留完整回溯能力。'**
  String get subscriptionHealthExpiringBody;

  /// No description provided for @subscriptionHealthCtaRenew.
  ///
  /// In zh, this message translates to:
  /// **'立即续费'**
  String get subscriptionHealthCtaRenew;

  /// No description provided for @subscriptionHealthCtaRepay.
  ///
  /// In zh, this message translates to:
  /// **'前往补缴'**
  String get subscriptionHealthCtaRepay;

  /// No description provided for @subscriptionHealthCtaConvert.
  ///
  /// In zh, this message translates to:
  /// **'转正式订阅'**
  String get subscriptionHealthCtaConvert;

  /// No description provided for @subscriptionHealthCtaExport.
  ///
  /// In zh, this message translates to:
  /// **'导出我的数据'**
  String get subscriptionHealthCtaExport;

  /// No description provided for @subscriptionExportTitle.
  ///
  /// In zh, this message translates to:
  /// **'到期数据导出权'**
  String get subscriptionExportTitle;

  /// No description provided for @subscriptionExportBody.
  ///
  /// In zh, this message translates to:
  /// **'您可以在到期后 30 天内一次性导出牧场全部历史数据（机器可读格式）。窗口剩余 {days} 天。'**
  String subscriptionExportBody(Object days);

  /// No description provided for @subscriptionExportRequest.
  ///
  /// In zh, this message translates to:
  /// **'发起全量导出'**
  String get subscriptionExportRequest;

  /// No description provided for @subscriptionExportPending.
  ///
  /// In zh, this message translates to:
  /// **'正在生成导出包…'**
  String get subscriptionExportPending;

  /// No description provided for @subscriptionExportDownload.
  ///
  /// In zh, this message translates to:
  /// **'下载导出包'**
  String get subscriptionExportDownload;

  /// No description provided for @subscriptionExportRetry.
  ///
  /// In zh, this message translates to:
  /// **'重新生成'**
  String get subscriptionExportRetry;

  /// No description provided for @subscriptionHealthAdminTitle.
  ///
  /// In zh, this message translates to:
  /// **'租户订阅健康度'**
  String get subscriptionHealthAdminTitle;

  /// No description provided for @subscriptionHealthFilterAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get subscriptionHealthFilterAll;

  /// No description provided for @subscriptionHealthFilterExpiring.
  ///
  /// In zh, this message translates to:
  /// **'临期'**
  String get subscriptionHealthFilterExpiring;

  /// No description provided for @subscriptionHealthFilterExpired.
  ///
  /// In zh, this message translates to:
  /// **'已到期'**
  String get subscriptionHealthFilterExpired;

  /// No description provided for @subscriptionHealthFilterRepayment.
  ///
  /// In zh, this message translates to:
  /// **'待补缴'**
  String get subscriptionHealthFilterRepayment;

  /// No description provided for @subscriptionHealthFilterCancelled.
  ///
  /// In zh, this message translates to:
  /// **'已取消'**
  String get subscriptionHealthFilterCancelled;

  /// No description provided for @subscriptionHealthFilterTrial.
  ///
  /// In zh, this message translates to:
  /// **'试点中'**
  String get subscriptionHealthFilterTrial;

  /// No description provided for @subscriptionHealthFilterSuspended.
  ///
  /// In zh, this message translates to:
  /// **'已暂停'**
  String get subscriptionHealthFilterSuspended;

  /// No description provided for @subscriptionHealthFilterHealthy.
  ///
  /// In zh, this message translates to:
  /// **'健康'**
  String get subscriptionHealthFilterHealthy;

  /// No description provided for @subscriptionHealthSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索租户名'**
  String get subscriptionHealthSearchHint;

  /// No description provided for @subscriptionHealthLegendHealthy.
  ///
  /// In zh, this message translates to:
  /// **'健康（>14 天）'**
  String get subscriptionHealthLegendHealthy;

  /// No description provided for @subscriptionHealthLegendExpiring.
  ///
  /// In zh, this message translates to:
  /// **'临期（14/7/3 分级）'**
  String get subscriptionHealthLegendExpiring;

  /// No description provided for @subscriptionHealthLegendExpired.
  ///
  /// In zh, this message translates to:
  /// **'已到期降档'**
  String get subscriptionHealthLegendExpired;

  /// No description provided for @subscriptionHealthLegendRevivable.
  ///
  /// In zh, this message translates to:
  /// **'待补缴可复活 / 试点'**
  String get subscriptionHealthLegendRevivable;

  /// No description provided for @subscriptionHealthSortNote.
  ///
  /// In zh, this message translates to:
  /// **'共 {total} 个租户 · 按紧迫度排序（临期天数升序 → 到期 → 待补缴）'**
  String subscriptionHealthSortNote(int total);

  /// No description provided for @subscriptionHealthSnooze.
  ///
  /// In zh, this message translates to:
  /// **'稍后提醒'**
  String get subscriptionHealthSnooze;

  /// No description provided for @subscriptionHealthActionsHeader.
  ///
  /// In zh, this message translates to:
  /// **'运营动作'**
  String get subscriptionHealthActionsHeader;

  /// No description provided for @subscriptionHealthActionConvertGuide.
  ///
  /// In zh, this message translates to:
  /// **'转正式引导'**
  String get subscriptionHealthActionConvertGuide;

  /// No description provided for @subscriptionHealthActionSendReminder.
  ///
  /// In zh, this message translates to:
  /// **'发送续费提醒'**
  String get subscriptionHealthActionSendReminder;

  /// No description provided for @subscriptionHealthActionReminderDisabled.
  ///
  /// In zh, this message translates to:
  /// **'外呼渠道未接入'**
  String get subscriptionHealthActionReminderDisabled;

  /// No description provided for @subscriptionHealthActionFollowRenewal.
  ///
  /// In zh, this message translates to:
  /// **'跟进续费'**
  String get subscriptionHealthActionFollowRenewal;

  /// No description provided for @subscriptionHealthActionAssistRepay.
  ///
  /// In zh, this message translates to:
  /// **'协助补缴'**
  String get subscriptionHealthActionAssistRepay;

  /// No description provided for @subscriptionHealthActionRestore.
  ///
  /// In zh, this message translates to:
  /// **'恢复服务'**
  String get subscriptionHealthActionRestore;

  /// No description provided for @subscriptionHealthConfirmRepayTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认协助补缴？'**
  String get subscriptionHealthConfirmRepayTitle;

  /// No description provided for @subscriptionHealthConfirmRepayBody.
  ///
  /// In zh, this message translates to:
  /// **'标记已收到补缴：订阅恢复生效，到期日从当前/原到期起顺延一个计费周期。'**
  String get subscriptionHealthConfirmRepayBody;

  /// No description provided for @subscriptionHealthConfirmRestoreTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认恢复服务？'**
  String get subscriptionHealthConfirmRestoreTitle;

  /// No description provided for @subscriptionHealthConfirmRestoreBody.
  ///
  /// In zh, this message translates to:
  /// **'该租户订阅将恢复为生效状态。'**
  String get subscriptionHealthConfirmRestoreBody;

  /// No description provided for @subscriptionHealthActionDone.
  ///
  /// In zh, this message translates to:
  /// **'操作成功'**
  String get subscriptionHealthActionDone;

  /// No description provided for @subscriptionHealthActionFailed.
  ///
  /// In zh, this message translates to:
  /// **'操作失败'**
  String get subscriptionHealthActionFailed;

  /// No description provided for @subscriptionHealthSettingsTitle.
  ///
  /// In zh, this message translates to:
  /// **'临期阈值设置'**
  String get subscriptionHealthSettingsTitle;

  /// No description provided for @subscriptionHealthSettingsWarnLabel.
  ///
  /// In zh, this message translates to:
  /// **'临期预警档（天）'**
  String get subscriptionHealthSettingsWarnLabel;

  /// No description provided for @subscriptionHealthSettingsCautionLabel.
  ///
  /// In zh, this message translates to:
  /// **'中档（天）'**
  String get subscriptionHealthSettingsCautionLabel;

  /// No description provided for @subscriptionHealthSettingsDangerLabel.
  ///
  /// In zh, this message translates to:
  /// **'最后档（天）'**
  String get subscriptionHealthSettingsDangerLabel;

  /// No description provided for @subscriptionHealthSettingsSave.
  ///
  /// In zh, this message translates to:
  /// **'保存'**
  String get subscriptionHealthSettingsSave;

  /// No description provided for @subscriptionHealthSettingsSaved.
  ///
  /// In zh, this message translates to:
  /// **'阈值已更新，判定即时生效'**
  String get subscriptionHealthSettingsSaved;

  /// No description provided for @subscriptionHealthSettingsSaveFailed.
  ///
  /// In zh, this message translates to:
  /// **'保存失败'**
  String get subscriptionHealthSettingsSaveFailed;

  /// No description provided for @subscriptionHealthSettingsInvalidOrder.
  ///
  /// In zh, this message translates to:
  /// **'三档必须为正数且依次递减（预警 > 中档 > 最后档）'**
  String get subscriptionHealthSettingsInvalidOrder;

  /// No description provided for @subscriptionHealthSettingsLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'阈值加载失败'**
  String get subscriptionHealthSettingsLoadFailed;

  /// No description provided for @ranchSceneCalvingMgmt.
  ///
  /// In zh, this message translates to:
  /// **'分娩预警'**
  String get ranchSceneCalvingMgmt;

  /// No description provided for @pillCalvingHigh.
  ///
  /// In zh, this message translates to:
  /// **'{n} 只临产'**
  String pillCalvingHigh(int n);

  /// No description provided for @sceneCalvingCalm.
  ///
  /// In zh, this message translates to:
  /// **'暂无临产风险个体'**
  String get sceneCalvingCalm;

  /// No description provided for @sceneCalvingFoot.
  ///
  /// In zh, this message translates to:
  /// **'{n} 只临产风险，留意助产准备'**
  String sceneCalvingFoot(int n);

  /// No description provided for @sceneTileLocked.
  ///
  /// In zh, this message translates to:
  /// **'锁定'**
  String get sceneTileLocked;

  /// No description provided for @sceneTileLockedFoot.
  ///
  /// In zh, this message translates to:
  /// **'升级订阅后解锁'**
  String get sceneTileLockedFoot;

  /// No description provided for @sceneLockedTitle.
  ///
  /// In zh, this message translates to:
  /// **'功能解锁'**
  String get sceneLockedTitle;

  /// No description provided for @calvingPredictionTitle.
  ///
  /// In zh, this message translates to:
  /// **'分娩预测'**
  String get calvingPredictionTitle;

  /// No description provided for @calvingNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无临产预测数据'**
  String get calvingNoData;

  /// No description provided for @calvingRiskScore.
  ///
  /// In zh, this message translates to:
  /// **'风险分'**
  String get calvingRiskScore;

  /// No description provided for @calvingWindow.
  ///
  /// In zh, this message translates to:
  /// **'预计分娩窗口'**
  String get calvingWindow;

  /// No description provided for @calvingPredictedAt.
  ///
  /// In zh, this message translates to:
  /// **'评估时间'**
  String get calvingPredictedAt;

  /// No description provided for @estrusExplanationSectionTitle.
  ///
  /// In zh, this message translates to:
  /// **'评分构成'**
  String get estrusExplanationSectionTitle;

  /// No description provided for @estrusExplanationScaleTitle.
  ///
  /// In zh, this message translates to:
  /// **'评分分档'**
  String get estrusExplanationScaleTitle;

  /// No description provided for @estrusExplanationChannelActivity.
  ///
  /// In zh, this message translates to:
  /// **'活动'**
  String get estrusExplanationChannelActivity;

  /// No description provided for @estrusExplanationChannelTemperature.
  ///
  /// In zh, this message translates to:
  /// **'体温'**
  String get estrusExplanationChannelTemperature;

  /// No description provided for @estrusExplanationChannelDistance.
  ///
  /// In zh, this message translates to:
  /// **'距离'**
  String get estrusExplanationChannelDistance;

  /// No description provided for @estrusExplanationNotParticipated.
  ///
  /// In zh, this message translates to:
  /// **'未参与'**
  String get estrusExplanationNotParticipated;

  /// No description provided for @estrusExplanationActivityRatioSentence.
  ///
  /// In zh, this message translates to:
  /// **'过去 6 小时活动约为自身平常水平的 {ratio} 倍'**
  String estrusExplanationActivityRatioSentence(String ratio);

  /// No description provided for @estrusExplanationBaselineLearned.
  ///
  /// In zh, this message translates to:
  /// **'个体学习基线 {value}℃（{date} 计算）'**
  String estrusExplanationBaselineLearned(String value, String date);

  /// No description provided for @estrusExplanationBaselineLearnedNoDate.
  ///
  /// In zh, this message translates to:
  /// **'个体学习基线 {value}℃'**
  String estrusExplanationBaselineLearnedNoDate(String value);

  /// No description provided for @estrusExplanationBaselineDefault.
  ///
  /// In zh, this message translates to:
  /// **'默认基线 {value}℃'**
  String estrusExplanationBaselineDefault(String value);

  /// No description provided for @estrusExplanationBandNone.
  ///
  /// In zh, this message translates to:
  /// **'无发情迹象'**
  String get estrusExplanationBandNone;

  /// No description provided for @estrusExplanationBandWatch.
  ///
  /// In zh, this message translates to:
  /// **'继续观察'**
  String get estrusExplanationBandWatch;

  /// No description provided for @estrusExplanationBandAct.
  ///
  /// In zh, this message translates to:
  /// **'建议 12 小时内配种'**
  String get estrusExplanationBandAct;

  /// No description provided for @estrusExplanationLastAssessed.
  ///
  /// In zh, this message translates to:
  /// **'最后评估：{time}'**
  String estrusExplanationLastAssessed(String time);

  /// No description provided for @estrusExplanationHelpTitle.
  ///
  /// In zh, this message translates to:
  /// **'如何解读'**
  String get estrusExplanationHelpTitle;

  /// No description provided for @estrusExplanationHelpFactors.
  ///
  /// In zh, this message translates to:
  /// **'总分由三个因子加权合成：活动看运动量相对平常的增幅，体温看相对基线的升温幅度，距离看游走距离的变化。'**
  String get estrusExplanationHelpFactors;

  /// No description provided for @estrusExplanationHelpBaseline.
  ///
  /// In zh, this message translates to:
  /// **'对比基准是这头牛自身前 3 天同时段的水平，不是牛群平均。'**
  String get estrusExplanationHelpBaseline;

  /// No description provided for @estrusExplanationHelpBands.
  ///
  /// In zh, this message translates to:
  /// **'0-50 无发情迹象，50-70 继续观察，70 以上建议 12 小时内配种。低分表示当前无发情迹象，属正常阴性判断；分数随每帧遥测滚动更新。'**
  String get estrusExplanationHelpBands;

  /// No description provided for @estrusExplanationCalibration.
  ///
  /// In zh, this message translates to:
  /// **'评分参数：仿真默认'**
  String get estrusExplanationCalibration;

  /// No description provided for @alertEstrusFeedbackConfirmAction.
  ///
  /// In zh, this message translates to:
  /// **'确认发情'**
  String get alertEstrusFeedbackConfirmAction;

  /// No description provided for @alertEstrusFeedbackRejectAction.
  ///
  /// In zh, this message translates to:
  /// **'不是发情'**
  String get alertEstrusFeedbackRejectAction;

  /// No description provided for @alertEstrusFeedbackConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认发情？'**
  String get alertEstrusFeedbackConfirmTitle;

  /// No description provided for @alertEstrusFeedbackConfirmBody.
  ///
  /// In zh, this message translates to:
  /// **'将记录这头牲畜本次发情，用于繁殖管理和发情识别校准。'**
  String get alertEstrusFeedbackConfirmBody;

  /// No description provided for @alertEstrusFeedbackRejectTitle.
  ///
  /// In zh, this message translates to:
  /// **'不是发情？'**
  String get alertEstrusFeedbackRejectTitle;

  /// No description provided for @alertEstrusFeedbackRejectBody.
  ///
  /// In zh, this message translates to:
  /// **'将把该告警标记为误报，帮助校准发情识别准确度。'**
  String get alertEstrusFeedbackRejectBody;

  /// No description provided for @alertEstrusFeedbackDoneConfirmed.
  ///
  /// In zh, this message translates to:
  /// **'已确认发情'**
  String get alertEstrusFeedbackDoneConfirmed;

  /// No description provided for @alertEstrusFeedbackDoneRejected.
  ///
  /// In zh, this message translates to:
  /// **'已标记为不是发情'**
  String get alertEstrusFeedbackDoneRejected;

  /// No description provided for @alertEstrusFeedbackDoneDuplicate.
  ///
  /// In zh, this message translates to:
  /// **'已提交过相同结论'**
  String get alertEstrusFeedbackDoneDuplicate;

  /// No description provided for @alertEstrusFeedbackFailed.
  ///
  /// In zh, this message translates to:
  /// **'反馈提交失败，请稍后重试'**
  String get alertEstrusFeedbackFailed;

  /// No description provided for @fenceTrackDraftWizardTitle.
  ///
  /// In zh, this message translates to:
  /// **'从设备轨迹生成'**
  String get fenceTrackDraftWizardTitle;

  /// No description provided for @fenceTrackDraftStepDevice.
  ///
  /// In zh, this message translates to:
  /// **'选设备'**
  String get fenceTrackDraftStepDevice;

  /// No description provided for @fenceTrackDraftStepRange.
  ///
  /// In zh, this message translates to:
  /// **'选时间'**
  String get fenceTrackDraftStepRange;

  /// No description provided for @fenceTrackDraftStepPreview.
  ///
  /// In zh, this message translates to:
  /// **'预览'**
  String get fenceTrackDraftStepPreview;

  /// No description provided for @fenceTrackDraftNextRange.
  ///
  /// In zh, this message translates to:
  /// **'下一步：选时间'**
  String get fenceTrackDraftNextRange;

  /// No description provided for @fenceTrackDraftPrevStep.
  ///
  /// In zh, this message translates to:
  /// **'上一步'**
  String get fenceTrackDraftPrevStep;

  /// No description provided for @fenceTrackDraftSelectedSummary.
  ///
  /// In zh, this message translates to:
  /// **'已选 {n} 台 · 预估合并 {m} 点'**
  String fenceTrackDraftSelectedSummary(int n, String m);

  /// No description provided for @fenceTrackDraftStaleFix.
  ///
  /// In zh, this message translates to:
  /// **'⚠ {n} 天前定位'**
  String fenceTrackDraftStaleFix(int n);

  /// No description provided for @fenceTrackDraftFixMinutesAgo.
  ///
  /// In zh, this message translates to:
  /// **'{n} 分钟前定位'**
  String fenceTrackDraftFixMinutesAgo(int n);

  /// No description provided for @fenceTrackDraftFixHoursAgo.
  ///
  /// In zh, this message translates to:
  /// **'{n} 小时前定位'**
  String fenceTrackDraftFixHoursAgo(int n);

  /// No description provided for @fenceTrackDraftFixDaysAgo.
  ///
  /// In zh, this message translates to:
  /// **'{n} 天前定位'**
  String fenceTrackDraftFixDaysAgo(int n);

  /// No description provided for @fenceTrackDraftNeverLocated.
  ///
  /// In zh, this message translates to:
  /// **'暂无定位记录'**
  String get fenceTrackDraftNeverLocated;

  /// No description provided for @fenceTrackDraftEarTag.
  ///
  /// In zh, this message translates to:
  /// **'耳标'**
  String get fenceTrackDraftEarTag;

  /// No description provided for @fenceTrackDraftPoints30d.
  ///
  /// In zh, this message translates to:
  /// **'30 天点数'**
  String get fenceTrackDraftPoints30d;

  /// No description provided for @fenceTrackDraftNoDevices.
  ///
  /// In zh, this message translates to:
  /// **'本牧场暂无在用的追踪器设备'**
  String get fenceTrackDraftNoDevices;

  /// No description provided for @fenceTrackDraftSameLotHint.
  ///
  /// In zh, this message translates to:
  /// **'建议选同一放牧场次的设备；跨场次合并会把两个区域包进同一个围栏。'**
  String get fenceTrackDraftSameLotHint;

  /// No description provided for @fenceTrackDraftQuotaExceeded.
  ///
  /// In zh, this message translates to:
  /// **'围栏数量已达套餐上限，请升级套餐或删除闲置围栏'**
  String get fenceTrackDraftQuotaExceeded;

  /// No description provided for @fenceTrackDraftRangeChipDays.
  ///
  /// In zh, this message translates to:
  /// **'近 {n} 天'**
  String fenceTrackDraftRangeChipDays(int n);

  /// No description provided for @fenceTrackDraftRangeStart.
  ///
  /// In zh, this message translates to:
  /// **'开始'**
  String get fenceTrackDraftRangeStart;

  /// No description provided for @fenceTrackDraftRangeEnd.
  ///
  /// In zh, this message translates to:
  /// **'结束'**
  String get fenceTrackDraftRangeEnd;

  /// No description provided for @fenceTrackDraftRangeHint.
  ///
  /// In zh, this message translates to:
  /// **'时间范围最长 30 天。时间越长活动范围越发散，建议用最近一次完整放牧周期。'**
  String get fenceTrackDraftRangeHint;

  /// No description provided for @fenceTrackDraftRangeTooLong.
  ///
  /// In zh, this message translates to:
  /// **'范围超限，请缩短至 30 天内'**
  String get fenceTrackDraftRangeTooLong;

  /// No description provided for @fenceTrackDraftSelectedDevicesTitle.
  ///
  /// In zh, this message translates to:
  /// **'已选设备（{n}）'**
  String fenceTrackDraftSelectedDevicesTitle(int n);

  /// No description provided for @fenceTrackDraftMetaDevices.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get fenceTrackDraftMetaDevices;

  /// No description provided for @fenceTrackDraftMetaEstimate.
  ///
  /// In zh, this message translates to:
  /// **'预估'**
  String get fenceTrackDraftMetaEstimate;

  /// No description provided for @fenceTrackDraftMetaTimeRange.
  ///
  /// In zh, this message translates to:
  /// **'时间段'**
  String get fenceTrackDraftMetaTimeRange;

  /// No description provided for @fenceTrackDraftEstimateDesc.
  ///
  /// In zh, this message translates to:
  /// **'{days} 天约 {points} 点，服务端抽稀到 ≤5,000 点传输'**
  String fenceTrackDraftEstimateDesc(int days, String points);

  /// No description provided for @fenceTrackDraftGenerate.
  ///
  /// In zh, this message translates to:
  /// **'生成预览'**
  String get fenceTrackDraftGenerate;

  /// No description provided for @fenceTrackDraftGenerating.
  ///
  /// In zh, this message translates to:
  /// **'正在生成预览…'**
  String get fenceTrackDraftGenerating;

  /// No description provided for @fenceTrackDraftConfirm.
  ///
  /// In zh, this message translates to:
  /// **'载入围栏表单'**
  String get fenceTrackDraftConfirm;

  /// No description provided for @fenceTrackDraftAdjust.
  ///
  /// In zh, this message translates to:
  /// **'调整条件'**
  String get fenceTrackDraftAdjust;

  /// No description provided for @fenceTrackDraftBackToAdjust.
  ///
  /// In zh, this message translates to:
  /// **'返回调整条件'**
  String get fenceTrackDraftBackToAdjust;

  /// No description provided for @fenceTrackDraftStaleNotice.
  ///
  /// In zh, this message translates to:
  /// **'条件已变更，请重新生成'**
  String get fenceTrackDraftStaleNotice;

  /// No description provided for @fenceTrackDraftStatValid.
  ///
  /// In zh, this message translates to:
  /// **'有效点'**
  String get fenceTrackDraftStatValid;

  /// No description provided for @fenceTrackDraftStatTrimmed.
  ///
  /// In zh, this message translates to:
  /// **'剔除漫游'**
  String get fenceTrackDraftStatTrimmed;

  /// No description provided for @fenceTrackDraftStatVertices.
  ///
  /// In zh, this message translates to:
  /// **'包络顶点'**
  String get fenceTrackDraftStatVertices;

  /// No description provided for @fenceTrackDraftStatArea.
  ///
  /// In zh, this message translates to:
  /// **'面积(亩)'**
  String get fenceTrackDraftStatArea;

  /// No description provided for @fenceTrackDraftStatHull.
  ///
  /// In zh, this message translates to:
  /// **'生成方式'**
  String get fenceTrackDraftStatHull;

  /// No description provided for @fenceTrackDraftStatRaw.
  ///
  /// In zh, this message translates to:
  /// **'原始点'**
  String get fenceTrackDraftStatRaw;

  /// No description provided for @fenceTrackDraftStatAccuracyDropped.
  ///
  /// In zh, this message translates to:
  /// **'精度超限剔除'**
  String get fenceTrackDraftStatAccuracyDropped;

  /// No description provided for @fenceTrackDraftStatRoaming.
  ///
  /// In zh, this message translates to:
  /// **'漫游剔除'**
  String get fenceTrackDraftStatRoaming;

  /// No description provided for @fenceTrackDraftStatRemaining.
  ///
  /// In zh, this message translates to:
  /// **'剩余有效'**
  String get fenceTrackDraftStatRemaining;

  /// No description provided for @fenceTrackDraftHullConcave.
  ///
  /// In zh, this message translates to:
  /// **'凹包'**
  String get fenceTrackDraftHullConcave;

  /// No description provided for @fenceTrackDraftHullConvex.
  ///
  /// In zh, this message translates to:
  /// **'凸包'**
  String get fenceTrackDraftHullConvex;

  /// No description provided for @fenceTrackHullConcaveSimplified.
  ///
  /// In zh, this message translates to:
  /// **'凹包·简化'**
  String get fenceTrackHullConcaveSimplified;

  /// No description provided for @fenceTrackHullConcave.
  ///
  /// In zh, this message translates to:
  /// **'凹包·精细'**
  String get fenceTrackHullConcave;

  /// No description provided for @fenceTrackHullConvex.
  ///
  /// In zh, this message translates to:
  /// **'凸包'**
  String get fenceTrackHullConvex;

  /// No description provided for @fenceTrackDraftAreaSqmFallback.
  ///
  /// In zh, this message translates to:
  /// **'约 {n} ㎡'**
  String fenceTrackDraftAreaSqmFallback(int n);

  /// No description provided for @fenceTrackDraftLegendEnvelope.
  ///
  /// In zh, this message translates to:
  /// **'包络草图（未确认）'**
  String get fenceTrackDraftLegendEnvelope;

  /// No description provided for @fenceTrackDraftLegendTrackDots.
  ///
  /// In zh, this message translates to:
  /// **'有效轨迹点'**
  String get fenceTrackDraftLegendTrackDots;

  /// No description provided for @fenceTrackDraftLegendTrimmed.
  ///
  /// In zh, this message translates to:
  /// **'已剔除漫游点 ×{n}'**
  String fenceTrackDraftLegendTrimmed(int n);

  /// No description provided for @fenceTrackDraftPreviewSourceTitle.
  ///
  /// In zh, this message translates to:
  /// **'生成来源（将随围栏保存）'**
  String get fenceTrackDraftPreviewSourceTitle;

  /// No description provided for @fenceTrackDraftSelectedOfTotal.
  ///
  /// In zh, this message translates to:
  /// **'已选 {n}/{total}'**
  String fenceTrackDraftSelectedOfTotal(int n, int total);

  /// No description provided for @fenceTrackDraftFailNoData.
  ///
  /// In zh, this message translates to:
  /// **'该时间段无轨迹数据'**
  String get fenceTrackDraftFailNoData;

  /// No description provided for @fenceTrackDraftFailNoDataDesc.
  ///
  /// In zh, this message translates to:
  /// **'已选设备在该时间段内未上报轨迹点，可延长时间范围或增选设备后重试。'**
  String get fenceTrackDraftFailNoDataDesc;

  /// No description provided for @fenceTrackDraftFailTooFew.
  ///
  /// In zh, this message translates to:
  /// **'有效轨迹点不足（需 ≥3 个且面积 ≥25㎡）'**
  String get fenceTrackDraftFailTooFew;

  /// No description provided for @fenceTrackDraftFailTooFewDesc.
  ///
  /// In zh, this message translates to:
  /// **'清洗后剩余有效点不足以围合出有效区域，无法生成围栏草图。'**
  String get fenceTrackDraftFailTooFewDesc;

  /// No description provided for @fenceTrackDraftFailDegenerate.
  ///
  /// In zh, this message translates to:
  /// **'活动范围近似一条线，无法围合成围栏'**
  String get fenceTrackDraftFailDegenerate;

  /// No description provided for @fenceTrackDraftFailDegenerateDesc.
  ///
  /// In zh, this message translates to:
  /// **'轨迹近似一条直线，围合面积过小，无法生成围栏草图。'**
  String get fenceTrackDraftFailDegenerateDesc;

  /// No description provided for @fenceTrackDraftFailSuggests.
  ///
  /// In zh, this message translates to:
  /// **'建议：① 延长时间范围 ② 增选同场次追踪器 ③ 检查设备是否长期离线'**
  String get fenceTrackDraftFailSuggests;

  /// No description provided for @fenceTrackDraftEntryTitle.
  ///
  /// In zh, this message translates to:
  /// **'从设备轨迹生成'**
  String get fenceTrackDraftEntryTitle;

  /// No description provided for @fenceTrackDraftEntryDesc.
  ///
  /// In zh, this message translates to:
  /// **'选追踪器 + 时间段，按动物实际活动范围自动画草图'**
  String get fenceTrackDraftEntryDesc;

  /// No description provided for @fenceTrackDraftNewTag.
  ///
  /// In zh, this message translates to:
  /// **'NEW'**
  String get fenceTrackDraftNewTag;

  /// No description provided for @fenceTrackDraftOffline.
  ///
  /// In zh, this message translates to:
  /// **'当前离线，生成围栏草图需要网络连接'**
  String get fenceTrackDraftOffline;

  /// No description provided for @fenceTrackDraftSuggestedName.
  ///
  /// In zh, this message translates to:
  /// **'轨迹围栏 {date}'**
  String fenceTrackDraftSuggestedName(String date);

  /// No description provided for @fenceTrackDraftSourceCardTitle.
  ///
  /// In zh, this message translates to:
  /// **'生成来源'**
  String get fenceTrackDraftSourceCardTitle;

  /// No description provided for @fenceTrackDraftSourceMethod.
  ///
  /// In zh, this message translates to:
  /// **'方式'**
  String get fenceTrackDraftSourceMethod;

  /// No description provided for @fenceTrackDraftMethodDeviceTrack.
  ///
  /// In zh, this message translates to:
  /// **'从设备轨迹生成'**
  String get fenceTrackDraftMethodDeviceTrack;

  /// No description provided for @fenceTrackDraftSourceDeviceCount.
  ///
  /// In zh, this message translates to:
  /// **'{n} 台设备'**
  String fenceTrackDraftSourceDeviceCount(int n);

  /// No description provided for @fenceTrackDraftSourceTimeRange.
  ///
  /// In zh, this message translates to:
  /// **'时间范围'**
  String get fenceTrackDraftSourceTimeRange;

  /// No description provided for @fenceTrackDraftSourceGeneratedAt.
  ///
  /// In zh, this message translates to:
  /// **'生成时间'**
  String get fenceTrackDraftSourceGeneratedAt;

  /// No description provided for @fenceTrackAdvancedTitle.
  ///
  /// In zh, this message translates to:
  /// **'高级参数（一般无需调整）'**
  String get fenceTrackAdvancedTitle;

  /// No description provided for @fenceTrackAdvRoaming.
  ///
  /// In zh, this message translates to:
  /// **'剔除最远点'**
  String get fenceTrackAdvRoaming;

  /// No description provided for @fenceTrackAdvCluster.
  ///
  /// In zh, this message translates to:
  /// **'点群合并'**
  String get fenceTrackAdvCluster;

  /// No description provided for @fenceTrackAdvArea.
  ///
  /// In zh, this message translates to:
  /// **'轮廓简化'**
  String get fenceTrackAdvArea;

  /// No description provided for @fenceTrackAdvRestore.
  ///
  /// In zh, this message translates to:
  /// **'恢复默认'**
  String get fenceTrackAdvRestore;

  /// No description provided for @fenceTrackAdvNote.
  ///
  /// In zh, this message translates to:
  /// **'以上参数作用于凹包类候选；凸包不受影响'**
  String get fenceTrackAdvNote;

  /// No description provided for @mineFenceValidation.
  ///
  /// In zh, this message translates to:
  /// **'围栏验证'**
  String get mineFenceValidation;

  /// No description provided for @mineFenceValidationDesc.
  ///
  /// In zh, this message translates to:
  /// **'试商用场地指定、受控验证与验证报告'**
  String get mineFenceValidationDesc;

  /// No description provided for @mineFenceValidationInProgress.
  ///
  /// In zh, this message translates to:
  /// **'进行中'**
  String get mineFenceValidationInProgress;

  /// No description provided for @fenceValidationTitle.
  ///
  /// In zh, this message translates to:
  /// **'围栏验证'**
  String get fenceValidationTitle;

  /// No description provided for @fenceValidationNew.
  ///
  /// In zh, this message translates to:
  /// **'新建验证'**
  String get fenceValidationNew;

  /// No description provided for @fenceValidationContinue.
  ///
  /// In zh, this message translates to:
  /// **'继续验证'**
  String get fenceValidationContinue;

  /// No description provided for @fenceValidationEmptyTitle.
  ///
  /// In zh, this message translates to:
  /// **'还没有验证会话'**
  String get fenceValidationEmptyTitle;

  /// No description provided for @fenceValidationEmptyDesc.
  ///
  /// In zh, this message translates to:
  /// **'指定一块真实围栏，开始第一次试商用验证。'**
  String get fenceValidationEmptyDesc;

  /// No description provided for @fenceValidationLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'加载围栏验证失败'**
  String get fenceValidationLoadFailed;

  /// No description provided for @fenceValidationRetry.
  ///
  /// In zh, this message translates to:
  /// **'重试'**
  String get fenceValidationRetry;

  /// No description provided for @fenceValidationDetectRate.
  ///
  /// In zh, this message translates to:
  /// **'检出率'**
  String get fenceValidationDetectRate;

  /// No description provided for @fenceValidationP95Latency.
  ///
  /// In zh, this message translates to:
  /// **'P95 延迟'**
  String get fenceValidationP95Latency;

  /// No description provided for @fenceValidationUnalerted.
  ///
  /// In zh, this message translates to:
  /// **'未告警'**
  String get fenceValidationUnalerted;

  /// No description provided for @fenceValidationTimes.
  ///
  /// In zh, this message translates to:
  /// **'次'**
  String get fenceValidationTimes;

  /// No description provided for @fenceValidationControlledRounds.
  ///
  /// In zh, this message translates to:
  /// **'受控验证轮次'**
  String get fenceValidationControlledRounds;

  /// No description provided for @fenceValidationValidEvents.
  ///
  /// In zh, this message translates to:
  /// **'有效事件'**
  String get fenceValidationValidEvents;

  /// No description provided for @fenceValidationStageReady.
  ///
  /// In zh, this message translates to:
  /// **'就绪'**
  String get fenceValidationStageReady;

  /// No description provided for @fenceValidationStageControlled.
  ///
  /// In zh, this message translates to:
  /// **'受控'**
  String get fenceValidationStageControlled;

  /// No description provided for @fenceValidationStageNatural.
  ///
  /// In zh, this message translates to:
  /// **'自然'**
  String get fenceValidationStageNatural;

  /// No description provided for @fenceValidationStageReport.
  ///
  /// In zh, this message translates to:
  /// **'报告'**
  String get fenceValidationStageReport;

  /// No description provided for @fenceValidationHowTitle.
  ///
  /// In zh, this message translates to:
  /// **'进行中会话 · 接下来'**
  String get fenceValidationHowTitle;

  /// No description provided for @fenceValidationHow1Title.
  ///
  /// In zh, this message translates to:
  /// **'完成受控验证'**
  String get fenceValidationHow1Title;

  /// No description provided for @fenceValidationHow1Desc.
  ///
  /// In zh, this message translates to:
  /// **'在围栏内牵出 {remaining} 次，凑满 {total} 次有效事件。'**
  String fenceValidationHow1Desc(int remaining, int total);

  /// No description provided for @fenceValidationHow2Title.
  ///
  /// In zh, this message translates to:
  /// **'进入自然观察'**
  String get fenceValidationHow2Title;

  /// No description provided for @fenceValidationHow2Desc.
  ///
  /// In zh, this message translates to:
  /// **'受控验证达标后，保持围栏与设备在线，进入 72 小时自然观察。'**
  String get fenceValidationHow2Desc;

  /// No description provided for @fenceValidationHow3Title.
  ///
  /// In zh, this message translates to:
  /// **'生成验证报告'**
  String get fenceValidationHow3Title;

  /// No description provided for @fenceValidationHow3Desc.
  ///
  /// In zh, this message translates to:
  /// **'自然观察结束后即可查看 8 项指标与最终结论。'**
  String get fenceValidationHow3Desc;

  /// No description provided for @fenceValidationHistoryEvents.
  ///
  /// In zh, this message translates to:
  /// **'有效事件 {valid}/{min}'**
  String fenceValidationHistoryEvents(int valid, int min);

  /// No description provided for @fenceValidationAborted.
  ///
  /// In zh, this message translates to:
  /// **'已中止'**
  String get fenceValidationAborted;

  /// No description provided for @fenceValidationInsufficient.
  ///
  /// In zh, this message translates to:
  /// **'样本不足'**
  String get fenceValidationInsufficient;

  /// No description provided for @fenceValidationPassed.
  ///
  /// In zh, this message translates to:
  /// **'通过'**
  String get fenceValidationPassed;

  /// No description provided for @fenceValidationFailed.
  ///
  /// In zh, this message translates to:
  /// **'未通过'**
  String get fenceValidationFailed;

  /// No description provided for @fenceValidationCompleted.
  ///
  /// In zh, this message translates to:
  /// **'已完成'**
  String get fenceValidationCompleted;

  /// No description provided for @fenceValidationStarted.
  ///
  /// In zh, this message translates to:
  /// **'验证已开始，可继续跟踪受控轮次'**
  String get fenceValidationStarted;

  /// No description provided for @fenceValidationStartSessionFailed.
  ///
  /// In zh, this message translates to:
  /// **'开始验证失败：{error}'**
  String fenceValidationStartSessionFailed(String error);

  /// No description provided for @fenceValidationNewTitle.
  ///
  /// In zh, this message translates to:
  /// **'新建验证'**
  String get fenceValidationNewTitle;

  /// No description provided for @fenceValidationStepSite.
  ///
  /// In zh, this message translates to:
  /// **'选场地'**
  String get fenceValidationStepSite;

  /// No description provided for @fenceValidationStepParams.
  ///
  /// In zh, this message translates to:
  /// **'参数'**
  String get fenceValidationStepParams;

  /// No description provided for @fenceValidationStepReadiness.
  ///
  /// In zh, this message translates to:
  /// **'就绪'**
  String get fenceValidationStepReadiness;

  /// No description provided for @fenceValidationSelectSiteTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择验证场地'**
  String get fenceValidationSelectSiteTitle;

  /// No description provided for @fenceValidationSelectSiteHint.
  ///
  /// In zh, this message translates to:
  /// **'验证场地必须是一块真实围栏，全牧场同时只能有 1 个进行中的验证会话。'**
  String get fenceValidationSelectSiteHint;

  /// No description provided for @fenceValidationExistingFence.
  ///
  /// In zh, this message translates to:
  /// **'选择已有围栏'**
  String get fenceValidationExistingFence;

  /// No description provided for @fenceValidationExistingFenceDesc.
  ///
  /// In zh, this message translates to:
  /// **'从本牧场围栏中指定一个作为验证场地'**
  String get fenceValidationExistingFenceDesc;

  /// No description provided for @fenceValidationNewFence.
  ///
  /// In zh, this message translates to:
  /// **'新建围栏'**
  String get fenceValidationNewFence;

  /// No description provided for @fenceValidationNewFenceDesc.
  ///
  /// In zh, this message translates to:
  /// **'先创建围栏，返回后在这里选择它'**
  String get fenceValidationNewFenceDesc;

  /// No description provided for @fenceValidationFenceListTitle.
  ///
  /// In zh, this message translates to:
  /// **'本牧场围栏'**
  String get fenceValidationFenceListTitle;

  /// No description provided for @fenceValidationNoFence.
  ///
  /// In zh, this message translates to:
  /// **'本牧场暂无可用围栏，请先新建围栏'**
  String get fenceValidationNoFence;

  /// No description provided for @fenceValidationReloadFences.
  ///
  /// In zh, this message translates to:
  /// **'刷新'**
  String get fenceValidationReloadFences;

  /// No description provided for @fenceValidationFenceLabel.
  ///
  /// In zh, this message translates to:
  /// **'围栏'**
  String get fenceValidationFenceLabel;

  /// No description provided for @fenceValidationAreaLabel.
  ///
  /// In zh, this message translates to:
  /// **'面积'**
  String get fenceValidationAreaLabel;

  /// No description provided for @fenceValidationPerimeterLabel.
  ///
  /// In zh, this message translates to:
  /// **'周长'**
  String get fenceValidationPerimeterLabel;

  /// No description provided for @fenceValidationBufferLabel.
  ///
  /// In zh, this message translates to:
  /// **'缓冲区'**
  String get fenceValidationBufferLabel;

  /// No description provided for @fenceValidationModeLabel.
  ///
  /// In zh, this message translates to:
  /// **'判定模式'**
  String get fenceValidationModeLabel;

  /// No description provided for @fenceValidationModeStandard.
  ///
  /// In zh, this message translates to:
  /// **'标准'**
  String get fenceValidationModeStandard;

  /// No description provided for @fenceValidationSourceLabel.
  ///
  /// In zh, this message translates to:
  /// **'场地来源'**
  String get fenceValidationSourceLabel;

  /// No description provided for @fenceValidationSourceExisting.
  ///
  /// In zh, this message translates to:
  /// **'已有围栏'**
  String get fenceValidationSourceExisting;

  /// No description provided for @fenceValidationIndependenceTip.
  ///
  /// In zh, this message translates to:
  /// **'验证要求围栏与相邻围栏保持 ≥ 50 m 间距，避免结构性漏告警影响结论。'**
  String get fenceValidationIndependenceTip;

  /// No description provided for @fenceValidationParamsTitle.
  ///
  /// In zh, this message translates to:
  /// **'判定参数'**
  String get fenceValidationParamsTitle;

  /// No description provided for @fenceValidationParamsHint.
  ///
  /// In zh, this message translates to:
  /// **'试商用默认值，可按场地调整；返回修改后会重新做就绪检查。'**
  String get fenceValidationParamsHint;

  /// No description provided for @fenceValidationAlertTimeout.
  ///
  /// In zh, this message translates to:
  /// **'告警超时'**
  String get fenceValidationAlertTimeout;

  /// No description provided for @fenceValidationMinDetectRate.
  ///
  /// In zh, this message translates to:
  /// **'检出率门槛'**
  String get fenceValidationMinDetectRate;

  /// No description provided for @fenceValidationMaxFalseAlarmRate.
  ///
  /// In zh, this message translates to:
  /// **'误报率门槛'**
  String get fenceValidationMaxFalseAlarmRate;

  /// No description provided for @fenceValidationMaxFalseAlarmsPerDay.
  ///
  /// In zh, this message translates to:
  /// **'每日误报上限'**
  String get fenceValidationMaxFalseAlarmsPerDay;

  /// No description provided for @fenceValidationMinControlledEvents.
  ///
  /// In zh, this message translates to:
  /// **'最少有效轮次'**
  String get fenceValidationMinControlledEvents;

  /// No description provided for @fenceValidationObservationHours.
  ///
  /// In zh, this message translates to:
  /// **'自然观察时长'**
  String get fenceValidationObservationHours;

  /// No description provided for @fenceValidationMaxLatency.
  ///
  /// In zh, this message translates to:
  /// **'延迟门槛'**
  String get fenceValidationMaxLatency;

  /// No description provided for @fenceValidationEventUnit.
  ///
  /// In zh, this message translates to:
  /// **'次'**
  String get fenceValidationEventUnit;

  /// No description provided for @fenceValidationParticipantsTitle.
  ///
  /// In zh, this message translates to:
  /// **'参与牲畜'**
  String get fenceValidationParticipantsTitle;

  /// No description provided for @fenceValidationParticipantsHint.
  ///
  /// In zh, this message translates to:
  /// **'手动选择参与本次验证的牲畜（可多选）'**
  String get fenceValidationParticipantsHint;

  /// No description provided for @fenceValidationParticipantsEmpty.
  ///
  /// In zh, this message translates to:
  /// **'本牧场还没有牲畜可参与验证'**
  String get fenceValidationParticipantsEmpty;

  /// No description provided for @fenceValidationNext.
  ///
  /// In zh, this message translates to:
  /// **'下一步'**
  String get fenceValidationNext;

  /// No description provided for @fenceValidationPrev.
  ///
  /// In zh, this message translates to:
  /// **'上一步'**
  String get fenceValidationPrev;

  /// No description provided for @fenceValidationReadinessTitle.
  ///
  /// In zh, this message translates to:
  /// **'开验前检查'**
  String get fenceValidationReadinessTitle;

  /// No description provided for @fenceValidationReadinessHint.
  ///
  /// In zh, this message translates to:
  /// **'硬门禁 3 项必须通过；软门禁失败可强制开验，并在报告中标注。'**
  String get fenceValidationReadinessHint;

  /// No description provided for @fenceValidationRecheck.
  ///
  /// In zh, this message translates to:
  /// **'重新检查'**
  String get fenceValidationRecheck;

  /// No description provided for @fenceValidationStart.
  ///
  /// In zh, this message translates to:
  /// **'开始验证'**
  String get fenceValidationStart;

  /// No description provided for @fenceValidationForceStart.
  ///
  /// In zh, this message translates to:
  /// **'强制开验'**
  String get fenceValidationForceStart;

  /// No description provided for @fenceValidationHardGate.
  ///
  /// In zh, this message translates to:
  /// **'硬门禁'**
  String get fenceValidationHardGate;

  /// No description provided for @fenceValidationSoftGate.
  ///
  /// In zh, this message translates to:
  /// **'软门禁'**
  String get fenceValidationSoftGate;

  /// No description provided for @fenceValidationNotPassed.
  ///
  /// In zh, this message translates to:
  /// **'未通过'**
  String get fenceValidationNotPassed;

  /// No description provided for @fenceValidationGpsInsufficient.
  ///
  /// In zh, this message translates to:
  /// **'样本不足'**
  String get fenceValidationGpsInsufficient;

  /// No description provided for @fenceValidationAllPassedBanner.
  ///
  /// In zh, this message translates to:
  /// **'全部检查通过，可以开始验证'**
  String get fenceValidationAllPassedBanner;

  /// No description provided for @fenceValidationHardBlockedBanner.
  ///
  /// In zh, this message translates to:
  /// **'{count} 项硬门禁未通过，暂不能开始验证'**
  String fenceValidationHardBlockedBanner(int count);

  /// No description provided for @fenceValidationSoftForcedBanner.
  ///
  /// In zh, this message translates to:
  /// **'{count} 项软门禁未通过，可强制开验并在报告中标注'**
  String fenceValidationSoftForcedBanner(int count);

  /// No description provided for @fenceValidationCheckFailed.
  ///
  /// In zh, this message translates to:
  /// **'检查失败：{error}'**
  String fenceValidationCheckFailed(String error);

  /// No description provided for @fenceValidationBackfillNotice.
  ///
  /// In zh, this message translates to:
  /// **'围栏已创建？返回后请重新选择围栏'**
  String get fenceValidationBackfillNotice;

  /// No description provided for @fenceValidationHistoryCount.
  ///
  /// In zh, this message translates to:
  /// **'历史会话 ({count})'**
  String fenceValidationHistoryCount(int count);

  /// No description provided for @fenceValidationHistoryDetect.
  ///
  /// In zh, this message translates to:
  /// **'检出 {value}%'**
  String fenceValidationHistoryDetect(String value);

  /// No description provided for @fenceValidationHistoryP95.
  ///
  /// In zh, this message translates to:
  /// **'P95 {value}s'**
  String fenceValidationHistoryP95(String value);

  /// No description provided for @fenceValidationHistoryFalseAlarm.
  ///
  /// In zh, this message translates to:
  /// **'误报 {value}%'**
  String fenceValidationHistoryFalseAlarm(String value);

  /// No description provided for @fenceValidationDetailTitle.
  ///
  /// In zh, this message translates to:
  /// **'验证详情'**
  String get fenceValidationDetailTitle;

  /// No description provided for @fenceValidationProcessTab.
  ///
  /// In zh, this message translates to:
  /// **'过程'**
  String get fenceValidationProcessTab;

  /// No description provided for @fenceValidationReportTab.
  ///
  /// In zh, this message translates to:
  /// **'报告'**
  String get fenceValidationReportTab;

  /// No description provided for @fenceValidationRoundN.
  ///
  /// In zh, this message translates to:
  /// **'第 {round} 轮'**
  String fenceValidationRoundN(int round);

  /// No description provided for @fenceValidationValidProgress.
  ///
  /// In zh, this message translates to:
  /// **'有效事件 {valid} / {min}'**
  String fenceValidationValidProgress(int valid, int min);

  /// No description provided for @fenceValidationEventStream.
  ///
  /// In zh, this message translates to:
  /// **'事件流'**
  String get fenceValidationEventStream;

  /// No description provided for @fenceValidationToday.
  ///
  /// In zh, this message translates to:
  /// **'今天'**
  String get fenceValidationToday;

  /// No description provided for @fenceValidationExitTruth.
  ///
  /// In zh, this message translates to:
  /// **'已赶出'**
  String get fenceValidationExitTruth;

  /// No description provided for @fenceValidationReturnTruth.
  ///
  /// In zh, this message translates to:
  /// **'已带回'**
  String get fenceValidationReturnTruth;

  /// No description provided for @fenceValidationOutcomeHit.
  ///
  /// In zh, this message translates to:
  /// **'检出'**
  String get fenceValidationOutcomeHit;

  /// No description provided for @fenceValidationOutcomeMiss.
  ///
  /// In zh, this message translates to:
  /// **'超时未告警'**
  String get fenceValidationOutcomeMiss;

  /// No description provided for @fenceValidationOutcomeRecovered.
  ///
  /// In zh, this message translates to:
  /// **'已解除'**
  String get fenceValidationOutcomeRecovered;

  /// No description provided for @fenceValidationOutcomePending.
  ///
  /// In zh, this message translates to:
  /// **'待配对'**
  String get fenceValidationOutcomePending;

  /// No description provided for @fenceValidationOutcomeVoid.
  ///
  /// In zh, this message translates to:
  /// **'已作废'**
  String get fenceValidationOutcomeVoid;

  /// No description provided for @fenceValidationAlertTriggered.
  ///
  /// In zh, this message translates to:
  /// **'{time} 触发越栏告警 → {type}'**
  String fenceValidationAlertTriggered(String time, String type);

  /// No description provided for @fenceValidationNoAlertInWindow.
  ///
  /// In zh, this message translates to:
  /// **'{timeout} s 内未收到告警 → 已自动判漏报'**
  String fenceValidationNoAlertInWindow(int timeout);

  /// No description provided for @fenceValidationRecoveredIn.
  ///
  /// In zh, this message translates to:
  /// **'告警自动解除 → 恢复用时 {seconds} s'**
  String fenceValidationRecoveredIn(int seconds);

  /// No description provided for @fenceValidationLatency.
  ///
  /// In zh, this message translates to:
  /// **'延迟 {seconds} s'**
  String fenceValidationLatency(int seconds);

  /// No description provided for @fenceValidationReviewTrajectory.
  ///
  /// In zh, this message translates to:
  /// **'查看轨迹复核 ›'**
  String get fenceValidationReviewTrajectory;

  /// No description provided for @fenceValidationL3Title.
  ///
  /// In zh, this message translates to:
  /// **'轨迹复核'**
  String get fenceValidationL3Title;

  /// No description provided for @fenceValidationL3Desc.
  ///
  /// In zh, this message translates to:
  /// **'选择这次漏报的原因，帮助区分数据缺失与算法问题。'**
  String get fenceValidationL3Desc;

  /// No description provided for @fenceValidationL3DataGap.
  ///
  /// In zh, this message translates to:
  /// **'数据缺失（DATA_GAP）'**
  String get fenceValidationL3DataGap;

  /// No description provided for @fenceValidationL3Algorithm.
  ///
  /// In zh, this message translates to:
  /// **'算法漏报（ALGORITHM）'**
  String get fenceValidationL3Algorithm;

  /// No description provided for @fenceValidationL3Saved.
  ///
  /// In zh, this message translates to:
  /// **'已复核：{verdict}'**
  String fenceValidationL3Saved(String verdict);

  /// No description provided for @fenceValidationCancel.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get fenceValidationCancel;

  /// No description provided for @fenceValidationConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确定'**
  String get fenceValidationConfirm;

  /// No description provided for @fenceValidationMapTitle.
  ///
  /// In zh, this message translates to:
  /// **'轨迹回放'**
  String get fenceValidationMapTitle;

  /// No description provided for @fenceValidationMapEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无本轮 GPS 轨迹'**
  String get fenceValidationMapEmpty;

  /// No description provided for @fenceValidationMapInside.
  ///
  /// In zh, this message translates to:
  /// **'栏内'**
  String get fenceValidationMapInside;

  /// No description provided for @fenceValidationMapOutside.
  ///
  /// In zh, this message translates to:
  /// **'越界中'**
  String get fenceValidationMapOutside;

  /// No description provided for @fenceValidationMapBuffer.
  ///
  /// In zh, this message translates to:
  /// **'50 m 缓冲'**
  String get fenceValidationMapBuffer;

  /// No description provided for @fenceValidationDockExit.
  ///
  /// In zh, this message translates to:
  /// **'已赶出围栏'**
  String get fenceValidationDockExit;

  /// No description provided for @fenceValidationDockExitHint.
  ///
  /// In zh, this message translates to:
  /// **'记录越栏真值'**
  String get fenceValidationDockExitHint;

  /// No description provided for @fenceValidationDockReturn.
  ///
  /// In zh, this message translates to:
  /// **'已带回围栏'**
  String get fenceValidationDockReturn;

  /// No description provided for @fenceValidationDockReturnHint.
  ///
  /// In zh, this message translates to:
  /// **'记录归栏真值'**
  String get fenceValidationDockReturnHint;

  /// No description provided for @fenceValidationPickLivestock.
  ///
  /// In zh, this message translates to:
  /// **'选择牛只'**
  String get fenceValidationPickLivestock;

  /// No description provided for @fenceValidationPickLivestockHint.
  ///
  /// In zh, this message translates to:
  /// **'本次事件对应哪一头牛？'**
  String get fenceValidationPickLivestockHint;

  /// No description provided for @fenceValidationEventRegistered.
  ///
  /// In zh, this message translates to:
  /// **'事件已记录'**
  String get fenceValidationEventRegistered;

  /// No description provided for @fenceValidationEventFailed.
  ///
  /// In zh, this message translates to:
  /// **'记录失败：{error}'**
  String fenceValidationEventFailed(String error);

  /// No description provided for @fenceValidationNoEvents.
  ///
  /// In zh, this message translates to:
  /// **'还没有事件记录'**
  String get fenceValidationNoEvents;

  /// No description provided for @fenceValidationNoEventsHint.
  ///
  /// In zh, this message translates to:
  /// **'用底部按钮记录第一次越栏/归栏真值。'**
  String get fenceValidationNoEventsHint;

  /// No description provided for @fenceValidationEnterNatural.
  ///
  /// In zh, this message translates to:
  /// **'进入自然观察'**
  String get fenceValidationEnterNatural;

  /// No description provided for @fenceValidationEnterNaturalConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认结束受控验证并进入 72 小时自然观察？'**
  String get fenceValidationEnterNaturalConfirm;

  /// No description provided for @fenceValidationNaturalRoundHint.
  ///
  /// In zh, this message translates to:
  /// **'当前有效赶出 {valid} 轮，最低要求 {min} 轮。'**
  String fenceValidationNaturalRoundHint(int valid, int min);

  /// No description provided for @fenceValidationComplete.
  ///
  /// In zh, this message translates to:
  /// **'完成验证'**
  String get fenceValidationComplete;

  /// No description provided for @fenceValidationCompleteConfirm.
  ///
  /// In zh, this message translates to:
  /// **'确认结束自然观察并生成最终报告？'**
  String get fenceValidationCompleteConfirm;

  /// No description provided for @fenceValidationAbort.
  ///
  /// In zh, this message translates to:
  /// **'中止会话'**
  String get fenceValidationAbort;

  /// No description provided for @fenceValidationAbortConfirm.
  ///
  /// In zh, this message translates to:
  /// **'中止后该会话不再计入报告，确定中止？'**
  String get fenceValidationAbortConfirm;

  /// No description provided for @fenceValidationActionFailed.
  ///
  /// In zh, this message translates to:
  /// **'操作失败：{error}'**
  String fenceValidationActionFailed(String error);

  /// No description provided for @fenceValidationConclusionTitle.
  ///
  /// In zh, this message translates to:
  /// **'验证结论'**
  String get fenceValidationConclusionTitle;

  /// No description provided for @fenceValidationFailedCount.
  ///
  /// In zh, this message translates to:
  /// **'{count} 项未达标'**
  String fenceValidationFailedCount(int count);

  /// No description provided for @fenceValidationForcedBadge.
  ///
  /// In zh, this message translates to:
  /// **'强制开验'**
  String get fenceValidationForcedBadge;

  /// No description provided for @fenceValidationControlledRoundsCount.
  ///
  /// In zh, this message translates to:
  /// **'受控 {rounds} 轮'**
  String fenceValidationControlledRoundsCount(int rounds);

  /// No description provided for @fenceValidationNaturalObserved.
  ///
  /// In zh, this message translates to:
  /// **'自然观察 {hours} h'**
  String fenceValidationNaturalObserved(String hours);

  /// No description provided for @fenceValidationInsufficientReasons.
  ///
  /// In zh, this message translates to:
  /// **'样本不足原因'**
  String get fenceValidationInsufficientReasons;

  /// No description provided for @fenceValidationGapBelow.
  ///
  /// In zh, this message translates to:
  /// **'{label} {actual} < {threshold}（差 {diff}）'**
  String fenceValidationGapBelow(
    String label,
    String actual,
    String threshold,
    String diff,
  );

  /// No description provided for @fenceValidationGapAbove.
  ///
  /// In zh, this message translates to:
  /// **'{label} {actual} > {threshold}（超 {diff}）'**
  String fenceValidationGapAbove(
    String label,
    String actual,
    String threshold,
    String diff,
  );

  /// No description provided for @fenceValidationDeltaPoints.
  ///
  /// In zh, this message translates to:
  /// **'{value} 个百分点'**
  String fenceValidationDeltaPoints(String value);

  /// No description provided for @fenceValidationMetricMissRate.
  ///
  /// In zh, this message translates to:
  /// **'漏报率'**
  String get fenceValidationMetricMissRate;

  /// No description provided for @fenceValidationMetricFalseAlarmRate.
  ///
  /// In zh, this message translates to:
  /// **'受控误报率'**
  String get fenceValidationMetricFalseAlarmRate;

  /// No description provided for @fenceValidationMetricFalseAlarmsPerDay.
  ///
  /// In zh, this message translates to:
  /// **'自然日均误报'**
  String get fenceValidationMetricFalseAlarmsPerDay;

  /// No description provided for @fenceValidationMetricRecoveryRate.
  ///
  /// In zh, this message translates to:
  /// **'恢复确认率'**
  String get fenceValidationMetricRecoveryRate;

  /// No description provided for @fenceValidationMetricTypeAccuracy.
  ///
  /// In zh, this message translates to:
  /// **'类型正确率'**
  String get fenceValidationMetricTypeAccuracy;

  /// No description provided for @fenceValidationMetricDuplicateRate.
  ///
  /// In zh, this message translates to:
  /// **'重复告警率'**
  String get fenceValidationMetricDuplicateRate;

  /// No description provided for @fenceValidationUnitSeconds.
  ///
  /// In zh, this message translates to:
  /// **'s'**
  String get fenceValidationUnitSeconds;

  /// No description provided for @fenceValidationUnitPerDay.
  ///
  /// In zh, this message translates to:
  /// **'次/天'**
  String get fenceValidationUnitPerDay;

  /// No description provided for @fenceValidationThresholdGte.
  ///
  /// In zh, this message translates to:
  /// **'门槛 ≥ {value}'**
  String fenceValidationThresholdGte(String value);

  /// No description provided for @fenceValidationThresholdLte.
  ///
  /// In zh, this message translates to:
  /// **'门槛 ≤ {value}'**
  String fenceValidationThresholdLte(String value);

  /// No description provided for @fenceValidationPairingTitle.
  ///
  /// In zh, this message translates to:
  /// **'事件配对明细'**
  String get fenceValidationPairingTitle;

  /// No description provided for @fenceValidationPairingRounds.
  ///
  /// In zh, this message translates to:
  /// **'共 {count} 轮'**
  String fenceValidationPairingRounds(int count);

  /// No description provided for @fenceValidationColTime.
  ///
  /// In zh, this message translates to:
  /// **'时间'**
  String get fenceValidationColTime;

  /// No description provided for @fenceValidationColTruth.
  ///
  /// In zh, this message translates to:
  /// **'真值'**
  String get fenceValidationColTruth;

  /// No description provided for @fenceValidationColResult.
  ///
  /// In zh, this message translates to:
  /// **'结果'**
  String get fenceValidationColResult;

  /// No description provided for @fenceValidationColLatency.
  ///
  /// In zh, this message translates to:
  /// **'延迟'**
  String get fenceValidationColLatency;

  /// No description provided for @fenceValidationViewAll.
  ///
  /// In zh, this message translates to:
  /// **'查看全部'**
  String get fenceValidationViewAll;

  /// No description provided for @fenceValidationPairingEmpty.
  ///
  /// In zh, this message translates to:
  /// **'还没有可配对的事件'**
  String get fenceValidationPairingEmpty;

  /// No description provided for @fenceValidationL2Title.
  ///
  /// In zh, this message translates to:
  /// **'L2 复核 · 自然期告警'**
  String get fenceValidationL2Title;

  /// No description provided for @fenceValidationL2Hint.
  ///
  /// In zh, this message translates to:
  /// **'人工判断自然期告警是否真实，帮助校准误报指标。'**
  String get fenceValidationL2Hint;

  /// No description provided for @fenceValidationL2Empty.
  ///
  /// In zh, this message translates to:
  /// **'自然期暂无可复核告警'**
  String get fenceValidationL2Empty;

  /// No description provided for @fenceValidationVerdictTrue.
  ///
  /// In zh, this message translates to:
  /// **'真实'**
  String get fenceValidationVerdictTrue;

  /// No description provided for @fenceValidationVerdictFalse.
  ///
  /// In zh, this message translates to:
  /// **'误报'**
  String get fenceValidationVerdictFalse;

  /// No description provided for @fenceValidationVerdictUnsure.
  ///
  /// In zh, this message translates to:
  /// **'不确定'**
  String get fenceValidationVerdictUnsure;

  /// No description provided for @fenceValidationReviewSaved.
  ///
  /// In zh, this message translates to:
  /// **'复核已保存'**
  String get fenceValidationReviewSaved;

  /// No description provided for @fenceValidationExportCsv.
  ///
  /// In zh, this message translates to:
  /// **'导出 CSV'**
  String get fenceValidationExportCsv;

  /// No description provided for @fenceValidationExportDone.
  ///
  /// In zh, this message translates to:
  /// **'已导出到 {path}'**
  String fenceValidationExportDone(String path);

  /// No description provided for @fenceValidationExportFailed.
  ///
  /// In zh, this message translates to:
  /// **'导出失败：{error}'**
  String fenceValidationExportFailed(String error);

  /// No description provided for @fenceValidationCopySummary.
  ///
  /// In zh, this message translates to:
  /// **'复制结论摘要'**
  String get fenceValidationCopySummary;

  /// No description provided for @fenceValidationCopied.
  ///
  /// In zh, this message translates to:
  /// **'结论摘要已复制到剪贴板'**
  String get fenceValidationCopied;

  /// No description provided for @fenceValidationNoPrintHint.
  ///
  /// In zh, this message translates to:
  /// **'当前版本未集成打印能力，已改为复制结论文本'**
  String get fenceValidationNoPrintHint;

  /// No description provided for @fenceValidationReportEmpty.
  ///
  /// In zh, this message translates to:
  /// **'报告尚未生成'**
  String get fenceValidationReportEmpty;

  /// No description provided for @fenceValidationReportEmptyHint.
  ///
  /// In zh, this message translates to:
  /// **'完成受控验证并进入自然观察后，这里会显示 8 项指标与最终结论。'**
  String get fenceValidationReportEmptyHint;

  /// No description provided for @fenceValidationDatagenExcluded.
  ///
  /// In zh, this message translates to:
  /// **'已排除 {count} 条仿真数据'**
  String fenceValidationDatagenExcluded(int count);

  /// No description provided for @fenceValidationFromSnapshot.
  ///
  /// In zh, this message translates to:
  /// **'来自结论快照'**
  String get fenceValidationFromSnapshot;

  /// No description provided for @fenceValidationNoReportFallback.
  ///
  /// In zh, this message translates to:
  /// **'报告加载失败，仍可继续记录事件'**
  String get fenceValidationNoReportFallback;

  /// No description provided for @fenceValidationDetailLoadFailed.
  ///
  /// In zh, this message translates to:
  /// **'加载验证详情失败'**
  String get fenceValidationDetailLoadFailed;

  /// No description provided for @fenceValidationCompareTitle.
  ///
  /// In zh, this message translates to:
  /// **'报告对比'**
  String get fenceValidationCompareTitle;

  /// No description provided for @fenceValidationCompareA.
  ///
  /// In zh, this message translates to:
  /// **'上一次 · A'**
  String get fenceValidationCompareA;

  /// No description provided for @fenceValidationCompareB.
  ///
  /// In zh, this message translates to:
  /// **'本次 · B'**
  String get fenceValidationCompareB;

  /// No description provided for @fenceValidationCompareEmpty.
  ///
  /// In zh, this message translates to:
  /// **'至少需要两次会话才能对比'**
  String get fenceValidationCompareEmpty;

  /// No description provided for @fenceValidationCompareEmptyHint.
  ///
  /// In zh, this message translates to:
  /// **'完成第二次验证后，可在这里对比两次结论与 8 项指标变化。'**
  String get fenceValidationCompareEmptyHint;

  /// No description provided for @fenceValidationCompareTableTitle.
  ///
  /// In zh, this message translates to:
  /// **'指标变化'**
  String get fenceValidationCompareTableTitle;

  /// No description provided for @fenceValidationColMetric.
  ///
  /// In zh, this message translates to:
  /// **'指标'**
  String get fenceValidationColMetric;

  /// No description provided for @fenceValidationColA.
  ///
  /// In zh, this message translates to:
  /// **'A 上次'**
  String get fenceValidationColA;

  /// No description provided for @fenceValidationColB.
  ///
  /// In zh, this message translates to:
  /// **'B 本次'**
  String get fenceValidationColB;

  /// No description provided for @fenceValidationColDelta.
  ///
  /// In zh, this message translates to:
  /// **'变化'**
  String get fenceValidationColDelta;

  /// No description provided for @fenceValidationCompareImproved.
  ///
  /// In zh, this message translates to:
  /// **'检出率 {delta}，{gap}'**
  String fenceValidationCompareImproved(String delta, String gap);

  /// No description provided for @fenceValidationCompareStillShort.
  ///
  /// In zh, this message translates to:
  /// **'仍差 {value}pt'**
  String fenceValidationCompareStillShort(String value);

  /// No description provided for @fenceValidationCompareReached.
  ///
  /// In zh, this message translates to:
  /// **'已达标'**
  String get fenceValidationCompareReached;

  /// No description provided for @fenceValidationCompareChanged.
  ///
  /// In zh, this message translates to:
  /// **'结论由 {from} 变为 {to}'**
  String fenceValidationCompareChanged(String from, String to);

  /// No description provided for @fenceValidationCompareCrossSite.
  ///
  /// In zh, this message translates to:
  /// **'两次会话不在同一场地，对比仅供参考'**
  String get fenceValidationCompareCrossSite;

  /// No description provided for @fenceValidationCompareContainsForced.
  ///
  /// In zh, this message translates to:
  /// **'其中包含强制开验会话'**
  String get fenceValidationCompareContainsForced;

  /// No description provided for @fenceValidationPickSession.
  ///
  /// In zh, this message translates to:
  /// **'选择对比会话'**
  String get fenceValidationPickSession;

  /// No description provided for @fenceValidationCompareExportDone.
  ///
  /// In zh, this message translates to:
  /// **'对比结果已复制到剪贴板'**
  String get fenceValidationCompareExportDone;

  /// No description provided for @fenceValidationCompareCurrent.
  ///
  /// In zh, this message translates to:
  /// **'仅看本次'**
  String get fenceValidationCompareCurrent;

  /// No description provided for @fenceValidationBadge.
  ///
  /// In zh, this message translates to:
  /// **'验证中 · {round}/{min}'**
  String fenceValidationBadge(int round, int min);

  /// No description provided for @fenceValidationGpsGood.
  ///
  /// In zh, this message translates to:
  /// **'定位精度 良好'**
  String get fenceValidationGpsGood;

  /// No description provided for @fenceValidationGpsFair.
  ///
  /// In zh, this message translates to:
  /// **'定位精度 一般'**
  String get fenceValidationGpsFair;

  /// No description provided for @fenceValidationGpsUnknown.
  ///
  /// In zh, this message translates to:
  /// **'定位精度 待确认'**
  String get fenceValidationGpsUnknown;

  /// No description provided for @fenceValidationFenceHint.
  ///
  /// In zh, this message translates to:
  /// **'受控验证进行中 · 见「我的 › 围栏验证」'**
  String get fenceValidationFenceHint;

  /// No description provided for @fenceValidationInsufficientExits.
  ///
  /// In zh, this message translates to:
  /// **'有效受控越栏样本不足'**
  String get fenceValidationInsufficientExits;

  /// No description provided for @fenceValidationInsufficientReturns.
  ///
  /// In zh, this message translates to:
  /// **'归栏事件不足'**
  String get fenceValidationInsufficientReturns;

  /// No description provided for @fenceValidationInsufficientReview.
  ///
  /// In zh, this message translates to:
  /// **'自然期告警复核覆盖不足'**
  String get fenceValidationInsufficientReview;

  /// No description provided for @fenceValidationInsufficientHits.
  ///
  /// In zh, this message translates to:
  /// **'检出样本不足'**
  String get fenceValidationInsufficientHits;

  /// No description provided for @fenceValidationCompareExport.
  ///
  /// In zh, this message translates to:
  /// **'导出对比'**
  String get fenceValidationCompareExport;

  /// No description provided for @fenceValidationSiteRequired.
  ///
  /// In zh, this message translates to:
  /// **'请选择验证场地'**
  String get fenceValidationSiteRequired;

  /// No description provided for @fenceValidationParticipantsRequired.
  ///
  /// In zh, this message translates to:
  /// **'请至少选择 1 头牲畜'**
  String get fenceValidationParticipantsRequired;

  /// No description provided for @fenceValidationReadinessRequired.
  ///
  /// In zh, this message translates to:
  /// **'请先完成就绪检查'**
  String get fenceValidationReadinessRequired;

  /// No description provided for @fenceValidationReadinessBlocked.
  ///
  /// In zh, this message translates to:
  /// **'硬门禁未通过，不能开始验证'**
  String get fenceValidationReadinessBlocked;

  /// No description provided for @fenceValidationParamInvalid.
  ///
  /// In zh, this message translates to:
  /// **'参数超出允许范围'**
  String get fenceValidationParamInvalid;

  /// No description provided for @fenceValidationPendingSection.
  ///
  /// In zh, this message translates to:
  /// **'{count} 项待开始'**
  String fenceValidationPendingSection(Object count);

  /// No description provided for @fenceValidationPendingSubtitle.
  ///
  /// In zh, this message translates to:
  /// **'就绪检查已通过，尚未开始受控验证'**
  String get fenceValidationPendingSubtitle;

  /// No description provided for @fenceValidationGuideTitle.
  ///
  /// In zh, this message translates to:
  /// **'围栏验证 · 使用指南'**
  String get fenceValidationGuideTitle;

  /// No description provided for @fenceValidationGuideHeroQuestion.
  ///
  /// In zh, this message translates to:
  /// **'这个功能帮你回答一个问题'**
  String get fenceValidationGuideHeroQuestion;

  /// No description provided for @fenceValidationGuideHeroIntro.
  ///
  /// In zh, this message translates to:
  /// **'「这块围栏的告警，到底准不准、快不快？」你带着牛真实地进出围栏几次，系统自动比对每一次「你做了什么」和「它报了什么」，最后给一份可签字的验证报告。'**
  String get fenceValidationGuideHeroIntro;

  /// No description provided for @fenceValidationGuideFlowSection.
  ///
  /// In zh, this message translates to:
  /// **'四阶段流程'**
  String get fenceValidationGuideFlowSection;

  /// No description provided for @fenceValidationGuideFlowCaption.
  ///
  /// In zh, this message translates to:
  /// **'全程约 3～5 天'**
  String get fenceValidationGuideFlowCaption;

  /// No description provided for @fenceValidationGuideStage1Name.
  ///
  /// In zh, this message translates to:
  /// **'就绪检查'**
  String get fenceValidationGuideStage1Name;

  /// No description provided for @fenceValidationGuideStage2Name.
  ///
  /// In zh, this message translates to:
  /// **'受控验证'**
  String get fenceValidationGuideStage2Name;

  /// No description provided for @fenceValidationGuideStage3Name.
  ///
  /// In zh, this message translates to:
  /// **'自然观察'**
  String get fenceValidationGuideStage3Name;

  /// No description provided for @fenceValidationGuideStage4Name.
  ///
  /// In zh, this message translates to:
  /// **'验证报告'**
  String get fenceValidationGuideStage4Name;

  /// No description provided for @fenceValidationGuideStageSection.
  ///
  /// In zh, this message translates to:
  /// **'每个阶段做什么'**
  String get fenceValidationGuideStageSection;

  /// No description provided for @fenceValidationGuideStage1Badge.
  ///
  /// In zh, this message translates to:
  /// **'阶段 1 · 准备'**
  String get fenceValidationGuideStage1Badge;

  /// No description provided for @fenceValidationGuideStage1Title.
  ///
  /// In zh, this message translates to:
  /// **'选场地 + 就绪检查'**
  String get fenceValidationGuideStage1Title;

  /// No description provided for @fenceValidationGuideStage1You.
  ///
  /// In zh, this message translates to:
  /// **'从牧场围栏里选一块真实围栏作为验证场地（离其它围栏 ≥ 50 m），勾选参与验证的牛，点「开始检查」。'**
  String get fenceValidationGuideStage1You;

  /// No description provided for @fenceValidationGuideStage1Sys.
  ///
  /// In zh, this message translates to:
  /// **'围栏形状/面积/独立性（硬门禁，不过不能开始）；设备在线、GPS 精度（软提示，可强制开始但报告会标注）。'**
  String get fenceValidationGuideStage1Sys;

  /// No description provided for @fenceValidationGuideStage2Badge.
  ///
  /// In zh, this message translates to:
  /// **'阶段 2 · 受控验证'**
  String get fenceValidationGuideStage2Badge;

  /// No description provided for @fenceValidationGuideStage2Title.
  ///
  /// In zh, this message translates to:
  /// **'带牛进出，登记真值（核心）'**
  String get fenceValidationGuideStage2Title;

  /// No description provided for @fenceValidationGuideStage2You.
  ///
  /// In zh, this message translates to:
  /// **'每轮三步：① 把牛赶出围栏 → 在 App 点「赶出」→ ② 在栏外观察 ≥ 2 分钟（等告警）→ ③ 把牛赶回，点「赶回」。系统要求至少 10 个有效轮次。'**
  String get fenceValidationGuideStage2You;

  /// No description provided for @fenceValidationGuideStage2Sys.
  ///
  /// In zh, this message translates to:
  /// **'每次「赶出」后开一个 90 秒告警窗口：窗口内收到越界告警 = 检出（绿色）；没收到 = 自动判漏报（红色，可点「查看轨迹」复核）；登记错了可长按作废。'**
  String get fenceValidationGuideStage2Sys;

  /// No description provided for @fenceValidationGuideStage2Notice.
  ///
  /// In zh, this message translates to:
  /// **'上一条告警还没消失时不要开始下一轮，否则会误判漏报。'**
  String get fenceValidationGuideStage2Notice;

  /// No description provided for @fenceValidationGuideStage3Badge.
  ///
  /// In zh, this message translates to:
  /// **'阶段 3 · 自然观察'**
  String get fenceValidationGuideStage3Badge;

  /// No description provided for @fenceValidationGuideStage3Title.
  ///
  /// In zh, this message translates to:
  /// **'无人为干预跑 72 小时'**
  String get fenceValidationGuideStage3Title;

  /// No description provided for @fenceValidationGuideStage3You.
  ///
  /// In zh, this message translates to:
  /// **'受控轮次够 10 个后，点 ⋯ 菜单「进入自然观察」→ 之后正常放牧，什么都不用做，期间手机偶尔打开 App 标一下自然告警是真是假（复核）。'**
  String get fenceValidationGuideStage3You;

  /// No description provided for @fenceValidationGuideStage3Sys.
  ///
  /// In zh, this message translates to:
  /// **'自动记录 72 小时内的自然告警，计算每天误报次数。到时间后点「完成验证」出报告。'**
  String get fenceValidationGuideStage3Sys;

  /// No description provided for @fenceValidationGuideStage4Badge.
  ///
  /// In zh, this message translates to:
  /// **'阶段 4 · 结论'**
  String get fenceValidationGuideStage4Badge;

  /// No description provided for @fenceValidationGuideStage4Title.
  ///
  /// In zh, this message translates to:
  /// **'看报告，签字归档'**
  String get fenceValidationGuideStage4Title;

  /// No description provided for @fenceValidationGuideStage4Sys.
  ///
  /// In zh, this message translates to:
  /// **'通过 / 未通过 / 样本不足 三种结论 + 8 项指标，可导出 CSV 或对比上次验证。'**
  String get fenceValidationGuideStage4Sys;

  /// No description provided for @fenceValidationGuideLabelYou.
  ///
  /// In zh, this message translates to:
  /// **'你做'**
  String get fenceValidationGuideLabelYou;

  /// No description provided for @fenceValidationGuideLabelSysCheck.
  ///
  /// In zh, this message translates to:
  /// **'系统查'**
  String get fenceValidationGuideLabelSysCheck;

  /// No description provided for @fenceValidationGuideLabelSysDo.
  ///
  /// In zh, this message translates to:
  /// **'系统做'**
  String get fenceValidationGuideLabelSysDo;

  /// No description provided for @fenceValidationGuideLabelSysGive.
  ///
  /// In zh, this message translates to:
  /// **'系统给'**
  String get fenceValidationGuideLabelSysGive;

  /// No description provided for @fenceValidationGuideLabelNotice.
  ///
  /// In zh, this message translates to:
  /// **'注意'**
  String get fenceValidationGuideLabelNotice;

  /// No description provided for @fenceValidationGuideMetricSection.
  ///
  /// In zh, this message translates to:
  /// **'8 项指标怎么看'**
  String get fenceValidationGuideMetricSection;

  /// No description provided for @fenceValidationGuideMetricCaption.
  ///
  /// In zh, this message translates to:
  /// **'达标 = 绿色'**
  String get fenceValidationGuideMetricCaption;

  /// No description provided for @fenceValidationGuideMetricDetectRateTh.
  ///
  /// In zh, this message translates to:
  /// **'≥ 95%'**
  String get fenceValidationGuideMetricDetectRateTh;

  /// No description provided for @fenceValidationGuideMetricDetectRateEx.
  ///
  /// In zh, this message translates to:
  /// **'我们登记的每次赶牛，系统告警了多少次。最重要的指标。'**
  String get fenceValidationGuideMetricDetectRateEx;

  /// No description provided for @fenceValidationGuideMetricMissRateTh.
  ///
  /// In zh, this message translates to:
  /// **'—'**
  String get fenceValidationGuideMetricMissRateTh;

  /// No description provided for @fenceValidationGuideMetricMissRateEx.
  ///
  /// In zh, this message translates to:
  /// **'100% − 检出率。漏报可在事件上复核原因（没信号 or 算法问题）。'**
  String get fenceValidationGuideMetricMissRateEx;

  /// No description provided for @fenceValidationGuideMetricFalseAlarmRateTh.
  ///
  /// In zh, this message translates to:
  /// **'≤ 5%'**
  String get fenceValidationGuideMetricFalseAlarmRateTh;

  /// No description provided for @fenceValidationGuideMetricFalseAlarmRateEx.
  ///
  /// In zh, this message translates to:
  /// **'受控期间牛明明在栏外却没登记就报警的比例。'**
  String get fenceValidationGuideMetricFalseAlarmRateEx;

  /// No description provided for @fenceValidationGuideMetricFalseAlarmsPerDayTh.
  ///
  /// In zh, this message translates to:
  /// **'≤ 2 次/天'**
  String get fenceValidationGuideMetricFalseAlarmsPerDayTh;

  /// No description provided for @fenceValidationGuideMetricFalseAlarmsPerDayEx.
  ///
  /// In zh, this message translates to:
  /// **'自然观察期每天平均多少条假告警。'**
  String get fenceValidationGuideMetricFalseAlarmsPerDayEx;

  /// No description provided for @fenceValidationGuideMetricP95Th.
  ///
  /// In zh, this message translates to:
  /// **'≤ 90s'**
  String get fenceValidationGuideMetricP95Th;

  /// No description provided for @fenceValidationGuideMetricP95Ex.
  ///
  /// In zh, this message translates to:
  /// **'从牛出栏到收到告警，95% 的次数不超过这个时间。'**
  String get fenceValidationGuideMetricP95Ex;

  /// No description provided for @fenceValidationGuideMetricRecoveryRateTh.
  ///
  /// In zh, this message translates to:
  /// **'≥ 90%'**
  String get fenceValidationGuideMetricRecoveryRateTh;

  /// No description provided for @fenceValidationGuideMetricRecoveryRateEx.
  ///
  /// In zh, this message translates to:
  /// **'牛回栏后，告警是否自动解除。'**
  String get fenceValidationGuideMetricRecoveryRateEx;

  /// No description provided for @fenceValidationGuideMetricTypeAccuracyTh.
  ///
  /// In zh, this message translates to:
  /// **'100%'**
  String get fenceValidationGuideMetricTypeAccuracyTh;

  /// No description provided for @fenceValidationGuideMetricTypeAccuracyEx.
  ///
  /// In zh, this message translates to:
  /// **'告警类型对不对（越界报越界、接近报接近）。'**
  String get fenceValidationGuideMetricTypeAccuracyEx;

  /// No description provided for @fenceValidationGuideMetricDuplicateRateTh.
  ///
  /// In zh, this message translates to:
  /// **'≤ 10%'**
  String get fenceValidationGuideMetricDuplicateRateTh;

  /// No description provided for @fenceValidationGuideMetricDuplicateRateEx.
  ///
  /// In zh, this message translates to:
  /// **'同一件事有没有反复轰炸告警。'**
  String get fenceValidationGuideMetricDuplicateRateEx;

  /// No description provided for @fenceValidationGuideFaqSection.
  ///
  /// In zh, this message translates to:
  /// **'常见问题'**
  String get fenceValidationGuideFaqSection;

  /// No description provided for @fenceValidationGuideFaq1Q.
  ///
  /// In zh, this message translates to:
  /// **'为什么我的轮次被判成「漏报」？'**
  String get fenceValidationGuideFaq1Q;

  /// No description provided for @fenceValidationGuideFaq1A.
  ///
  /// In zh, this message translates to:
  /// **'最常见原因：上一轮告警还是进行中就开始了下一轮，或栏外观察时间太短（<2 分钟）。点事件上的「查看轨迹」可确认牛当时的位置。'**
  String get fenceValidationGuideFaq1A;

  /// No description provided for @fenceValidationGuideFaq2Q.
  ///
  /// In zh, this message translates to:
  /// **'点错了「赶出」怎么办？'**
  String get fenceValidationGuideFaq2Q;

  /// No description provided for @fenceValidationGuideFaq2A.
  ///
  /// In zh, this message translates to:
  /// **'在事件流里长按该事件 → 作废。作废的事件不进任何指标，重新登记即可。'**
  String get fenceValidationGuideFaq2A;

  /// No description provided for @fenceValidationGuideFaq3Q.
  ///
  /// In zh, this message translates to:
  /// **'「进入自然观察」是灰的？'**
  String get fenceValidationGuideFaq3Q;

  /// No description provided for @fenceValidationGuideFaq3A.
  ///
  /// In zh, this message translates to:
  /// **'有效轮次还不够 10 个。继续做受控验证，够数后自动变绿。'**
  String get fenceValidationGuideFaq3A;

  /// No description provided for @fenceValidationGuideFaq4Q.
  ///
  /// In zh, this message translates to:
  /// **'中途想放弃怎么办？'**
  String get fenceValidationGuideFaq4Q;

  /// No description provided for @fenceValidationGuideFaq4A.
  ///
  /// In zh, this message translates to:
  /// **'⋯ 菜单 →「中止验证」。中止的会话进历史列表，不影响以后重新发起。'**
  String get fenceValidationGuideFaq4A;

  /// No description provided for @fenceValidationGuideDockButton.
  ///
  /// In zh, this message translates to:
  /// **'返回列表，开始验证'**
  String get fenceValidationGuideDockButton;

  /// No description provided for @fenceValidationGuideEmptyEntry.
  ///
  /// In zh, this message translates to:
  /// **'查看指南'**
  String get fenceValidationGuideEmptyEntry;

  /// No description provided for @fenceValidationDockExitTip.
  ///
  /// In zh, this message translates to:
  /// **'确认牛已离开场地，开始 90 秒告警窗口'**
  String get fenceValidationDockExitTip;

  /// No description provided for @fenceValidationDockReturnTip.
  ///
  /// In zh, this message translates to:
  /// **'确认牛已回到场地，用于核对告警解除'**
  String get fenceValidationDockReturnTip;

  /// No description provided for @livestockMovementTitle.
  ///
  /// In zh, this message translates to:
  /// **'运动信息'**
  String get livestockMovementTitle;

  /// No description provided for @livestockMovementSpeed.
  ///
  /// In zh, this message translates to:
  /// **'当前速度'**
  String get livestockMovementSpeed;

  /// No description provided for @livestockMovementTodayDistance.
  ///
  /// In zh, this message translates to:
  /// **'今日行程'**
  String get livestockMovementTodayDistance;

  /// No description provided for @livestockMovementTodaySteps.
  ///
  /// In zh, this message translates to:
  /// **'今日活动量（步）'**
  String get livestockMovementTodaySteps;

  /// No description provided for @livestockMovementStepsNote.
  ///
  /// In zh, this message translates to:
  /// **'设备加速度计估算，仅供趋势参考'**
  String get livestockMovementStepsNote;

  /// No description provided for @livestockMovementAboveBaseline.
  ///
  /// In zh, this message translates to:
  /// **'高于自身近 7 日均值 {percent}%'**
  String livestockMovementAboveBaseline(int percent);

  /// No description provided for @livestockMovementBelowBaseline.
  ///
  /// In zh, this message translates to:
  /// **'低于自身近 7 日均值 {percent}%'**
  String livestockMovementBelowBaseline(int percent);

  /// No description provided for @livestockMovementOnBaseline.
  ///
  /// In zh, this message translates to:
  /// **'与自身近 7 日均值持平'**
  String get livestockMovementOnBaseline;

  /// No description provided for @livestockMovementNoBaseline.
  ///
  /// In zh, this message translates to:
  /// **'暂无自身基线'**
  String get livestockMovementNoBaseline;

  /// No description provided for @livestockMovementStateSuspended.
  ///
  /// In zh, this message translates to:
  /// **'定位核实中，围栏预警暂缓'**
  String get livestockMovementStateSuspended;

  /// No description provided for @livestockMovementSpeedValue.
  ///
  /// In zh, this message translates to:
  /// **'{value} 公里/小时'**
  String livestockMovementSpeedValue(String value);

  /// No description provided for @livestockMovementKm.
  ///
  /// In zh, this message translates to:
  /// **'{value} 公里'**
  String livestockMovementKm(String value);

  /// No description provided for @livestockMovementMeters.
  ///
  /// In zh, this message translates to:
  /// **'{value} 米'**
  String livestockMovementMeters(String value);

  /// No description provided for @livestockMovementNoData.
  ///
  /// In zh, this message translates to:
  /// **'暂无定位记录'**
  String get livestockMovementNoData;

  /// No description provided for @livestockMovementProfileLearned.
  ///
  /// In zh, this message translates to:
  /// **'按自身轨迹判定（已学习 {days} 天）'**
  String livestockMovementProfileLearned(int days);

  /// No description provided for @livestockMovementProfileDefault.
  ///
  /// In zh, this message translates to:
  /// **'按物种默认阈值（合格日 {days}/{required}，满 {required} 天转个人画像）'**
  String livestockMovementProfileDefault(int days, int required);

  /// No description provided for @livestockMovementThreshold.
  ///
  /// In zh, this message translates to:
  /// **'判定阈值 {value} 米/秒'**
  String livestockMovementThreshold(String value);

  /// No description provided for @fencePhaseApproaching.
  ///
  /// In zh, this message translates to:
  /// **'接近围栏'**
  String get fencePhaseApproaching;

  /// No description provided for @fencePhaseJustLeft.
  ///
  /// In zh, this message translates to:
  /// **'刚离开围栏'**
  String get fencePhaseJustLeft;

  /// No description provided for @fencePhaseFar.
  ///
  /// In zh, this message translates to:
  /// **'已经远离围栏'**
  String get fencePhaseFar;

  /// No description provided for @fenceConfidenceOk.
  ///
  /// In zh, this message translates to:
  /// **'置信正常'**
  String get fenceConfidenceOk;

  /// No description provided for @fenceConfidenceMarginal.
  ///
  /// In zh, this message translates to:
  /// **'置信边缘'**
  String get fenceConfidenceMarginal;

  /// No description provided for @fenceConfidenceLow.
  ///
  /// In zh, this message translates to:
  /// **'低置信'**
  String get fenceConfidenceLow;

  /// No description provided for @fenceQualityReported.
  ///
  /// In zh, this message translates to:
  /// **'设备上报'**
  String get fenceQualityReported;

  /// No description provided for @fenceQualityHistorical.
  ///
  /// In zh, this message translates to:
  /// **'历史估计'**
  String get fenceQualityHistorical;

  /// No description provided for @fenceQualityDefault.
  ///
  /// In zh, this message translates to:
  /// **'未标定默认'**
  String get fenceQualityDefault;

  /// No description provided for @alertFenceDistanceInside.
  ///
  /// In zh, this message translates to:
  /// **'距边界 {meters} 米'**
  String alertFenceDistanceInside(String meters);

  /// No description provided for @alertFenceDistanceOutside.
  ///
  /// In zh, this message translates to:
  /// **'已出界 {meters} 米'**
  String alertFenceDistanceOutside(String meters);

  /// No description provided for @alertFenceRebasedTag.
  ///
  /// In zh, this message translates to:
  /// **'重基线'**
  String get alertFenceRebasedTag;

  /// No description provided for @fenceSmallFenceApproachUnavailable.
  ///
  /// In zh, this message translates to:
  /// **'该围栏较小（缓冲区 D ≥ 等效半径 R），无法计算「接近围栏」预警，仅保留「刚离开围栏」与「已经远离围栏」。'**
  String get fenceSmallFenceApproachUnavailable;

  /// No description provided for @alertDetailConfidenceBasis.
  ///
  /// In zh, this message translates to:
  /// **'置信依据'**
  String get alertDetailConfidenceBasis;

  /// No description provided for @alertFencePhaseTitle.
  ///
  /// In zh, this message translates to:
  /// **'{phase} · {fence}'**
  String alertFencePhaseTitle(String phase, String fence);

  /// No description provided for @deviceQualityTitle.
  ///
  /// In zh, this message translates to:
  /// **'定位质量'**
  String get deviceQualityTitle;

  /// No description provided for @deviceQualityE.
  ///
  /// In zh, this message translates to:
  /// **'定位误差 E（p95）'**
  String get deviceQualityE;

  /// No description provided for @deviceQualityEP50.
  ///
  /// In zh, this message translates to:
  /// **'定位误差 E（p50）'**
  String get deviceQualityEP50;

  /// No description provided for @deviceQualityEStatic.
  ///
  /// In zh, this message translates to:
  /// **'静态误差'**
  String get deviceQualityEStatic;

  /// No description provided for @deviceQualityConfidence.
  ///
  /// In zh, this message translates to:
  /// **'设备置信'**
  String get deviceQualityConfidence;

  /// No description provided for @deviceQualitySource.
  ///
  /// In zh, this message translates to:
  /// **'数据来源'**
  String get deviceQualitySource;

  /// No description provided for @deviceQualitySamples.
  ///
  /// In zh, this message translates to:
  /// **'静止样本'**
  String get deviceQualitySamples;

  /// No description provided for @stationaryCandidatesTitle.
  ///
  /// In zh, this message translates to:
  /// **'静止确认'**
  String get stationaryCandidatesTitle;

  /// No description provided for @stationaryCandidatesEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无静止候选窗口'**
  String get stationaryCandidatesEmpty;

  /// No description provided for @stationaryFeedbackSubmit.
  ///
  /// In zh, this message translates to:
  /// **'提交确认'**
  String get stationaryFeedbackSubmit;

  /// No description provided for @stationaryFeedbackYes.
  ///
  /// In zh, this message translates to:
  /// **'是'**
  String get stationaryFeedbackYes;

  /// No description provided for @stationaryFeedbackNo.
  ///
  /// In zh, this message translates to:
  /// **'否'**
  String get stationaryFeedbackNo;

  /// No description provided for @stationaryFeedbackUnsure.
  ///
  /// In zh, this message translates to:
  /// **'不确定'**
  String get stationaryFeedbackUnsure;

  /// No description provided for @stationaryFeedbackSubmitted.
  ///
  /// In zh, this message translates to:
  /// **'静止确认已提交'**
  String get stationaryFeedbackSubmitted;

  /// No description provided for @stationaryCandidateWindow.
  ///
  /// In zh, this message translates to:
  /// **'窗口 {start} – {end} · {n} 帧 · 散布 {spread} 米'**
  String stationaryCandidateWindow(
    String start,
    String end,
    String n,
    String spread,
  );

  /// No description provided for @deviceQualityUpdated.
  ///
  /// In zh, this message translates to:
  /// **'最近重算'**
  String get deviceQualityUpdated;

  /// No description provided for @deviceQualityMissing.
  ///
  /// In zh, this message translates to:
  /// **'暂无定位质量数据，将在每日重算后生成'**
  String get deviceQualityMissing;

  /// No description provided for @deviceQualityHigh.
  ///
  /// In zh, this message translates to:
  /// **'高'**
  String get deviceQualityHigh;

  /// No description provided for @deviceQualityMedium.
  ///
  /// In zh, this message translates to:
  /// **'中'**
  String get deviceQualityMedium;

  /// No description provided for @deviceQualityLow.
  ///
  /// In zh, this message translates to:
  /// **'低'**
  String get deviceQualityLow;

  /// No description provided for @deviceQualityUncalibrated.
  ///
  /// In zh, this message translates to:
  /// **'未标定'**
  String get deviceQualityUncalibrated;

  /// No description provided for @deviceQualityMeters.
  ///
  /// In zh, this message translates to:
  /// **'{value} 米'**
  String deviceQualityMeters(String value);

  /// No description provided for @sites.
  ///
  /// In zh, this message translates to:
  /// **'`id, farm_id, name, status(ACTIVE/DISABLED), created_at, updated_at`'**
  String get sites;

  /// No description provided for @fences.
  ///
  /// In zh, this message translates to:
  /// **'`id, farm_id, site_id, name, vertices(jsonb), fence_type(sub/boundary), shape, status(ACTIVE/DISABLED), alert_on_exit, buffer_distance, version`'**
  String get fences;

  /// No description provided for @livestock.
  ///
  /// In zh, this message translates to:
  /// **'`site_id` nullable'**
  String get livestock;

  /// No description provided for @fenceSiteTitle.
  ///
  /// In zh, this message translates to:
  /// **'围栏预警区域'**
  String get fenceSiteTitle;

  /// No description provided for @fenceSiteManage.
  ///
  /// In zh, this message translates to:
  /// **'管理 ›'**
  String get fenceSiteManage;

  /// No description provided for @fenceSiteAdd.
  ///
  /// In zh, this message translates to:
  /// **'＋ 新建'**
  String get fenceSiteAdd;

  /// No description provided for @fenceSiteIntro.
  ///
  /// In zh, this message translates to:
  /// **'每个预警区域 = 1 条安全边界（预警区域范围）+ 0..N 个区域。先建预警区域，再配置安全边界和区域。'**
  String get fenceSiteIntro;

  /// No description provided for @fenceSiteReadOnly.
  ///
  /// In zh, this message translates to:
  /// **'只读监控'**
  String get fenceSiteReadOnly;

  /// No description provided for @fenceSiteEmptyTitle.
  ///
  /// In zh, this message translates to:
  /// **'还没有围栏预警区域'**
  String get fenceSiteEmptyTitle;

  /// No description provided for @fenceSiteEmptyBody.
  ///
  /// In zh, this message translates to:
  /// **'点右上「＋ 新建」开始'**
  String get fenceSiteEmptyBody;

  /// No description provided for @fenceSiteEmptyForbidden.
  ///
  /// In zh, this message translates to:
  /// **'还没有围栏预警区域，请联系牧场主配置'**
  String get fenceSiteEmptyForbidden;

  /// No description provided for @fenceSiteDeleteRule.
  ///
  /// In zh, this message translates to:
  /// **'删除约束：预警区域需无区域、无牲畜归属才可删除；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。'**
  String get fenceSiteDeleteRule;

  /// No description provided for @fenceSiteRename.
  ///
  /// In zh, this message translates to:
  /// **'重命名'**
  String get fenceSiteRename;

  /// No description provided for @fenceSiteName.
  ///
  /// In zh, this message translates to:
  /// **'名称'**
  String get fenceSiteName;

  /// No description provided for @fenceSiteNameHint.
  ///
  /// In zh, this message translates to:
  /// **'例如：主放牧区'**
  String get fenceSiteNameHint;

  /// No description provided for @fenceSiteNotes.
  ///
  /// In zh, this message translates to:
  /// **'备注（可选）'**
  String get fenceSiteNotes;

  /// No description provided for @fenceSiteNotesHint.
  ///
  /// In zh, this message translates to:
  /// **'例如：北侧草场，含饮水区'**
  String get fenceSiteNotesHint;

  /// No description provided for @fenceSiteActive.
  ///
  /// In zh, this message translates to:
  /// **'启用'**
  String get fenceSiteActive;

  /// No description provided for @fenceSiteStatusDisabled.
  ///
  /// In zh, this message translates to:
  /// **'停用'**
  String get fenceSiteStatusDisabled;

  /// No description provided for @fenceSiteBoundary.
  ///
  /// In zh, this message translates to:
  /// **'安全边界'**
  String get fenceSiteBoundary;

  /// No description provided for @fenceSiteBoundaryScope.
  ///
  /// In zh, this message translates to:
  /// **'安全边界 · 预警区域范围'**
  String get fenceSiteBoundaryScope;

  /// No description provided for @fenceSiteNoBoundary.
  ///
  /// In zh, this message translates to:
  /// **'未配置安全边界'**
  String get fenceSiteNoBoundary;

  /// No description provided for @fenceSiteZoneCount.
  ///
  /// In zh, this message translates to:
  /// **'区域（{n} 个）'**
  String fenceSiteZoneCount(String n);

  /// No description provided for @fenceSiteZoneSummary.
  ///
  /// In zh, this message translates to:
  /// **'{n} 个 · 参与 {m}'**
  String fenceSiteZoneSummary(String n, String m);

  /// No description provided for @fenceSiteUnassigned.
  ///
  /// In zh, this message translates to:
  /// **'未归属围栏：{n} 个 · 未分配预警区域牲畜：{m} 头'**
  String fenceSiteUnassigned(String n, String m);

  /// No description provided for @fenceSiteNoZones.
  ///
  /// In zh, this message translates to:
  /// **'暂无区域'**
  String get fenceSiteNoZones;

  /// No description provided for @fenceSiteNoZonesSub.
  ///
  /// In zh, this message translates to:
  /// **'仅安全边界聚合'**
  String get fenceSiteNoZonesSub;

  /// No description provided for @fenceSiteBoundaryParticipation.
  ///
  /// In zh, this message translates to:
  /// **'参与方式'**
  String get fenceSiteBoundaryParticipation;

  /// No description provided for @fenceSiteBoundaryParticipationValue.
  ///
  /// In zh, this message translates to:
  /// **'随预警区域启用'**
  String get fenceSiteBoundaryParticipationValue;

  /// No description provided for @fenceSiteDisableSub.
  ///
  /// In zh, this message translates to:
  /// **'停用后全部围栏退出评估，牲畜归属置空'**
  String get fenceSiteDisableSub;

  /// No description provided for @fenceSiteEnableSub.
  ///
  /// In zh, this message translates to:
  /// **'启用后恢复围栏评估'**
  String get fenceSiteEnableSub;

  /// No description provided for @fenceSiteAdjacencySub.
  ///
  /// In zh, this message translates to:
  /// **'已配置相邻关系，跨入按预警区域转移'**
  String get fenceSiteAdjacencySub;

  /// No description provided for @fenceSiteAdjacencySubNone.
  ///
  /// In zh, this message translates to:
  /// **'未配置相邻，跨入按异常'**
  String get fenceSiteAdjacencySubNone;

  /// No description provided for @fenceSiteBoundaryOverlap.
  ///
  /// In zh, this message translates to:
  /// **'边界重叠'**
  String get fenceSiteBoundaryOverlap;

  /// No description provided for @fenceSiteBoundaryOverlapNone.
  ///
  /// In zh, this message translates to:
  /// **'无'**
  String get fenceSiteBoundaryOverlapNone;

  /// No description provided for @fenceSiteDeleteBlocked.
  ///
  /// In zh, this message translates to:
  /// **'有 {zones} 个区域、{livestock} 头牲畜，需先迁移或删除'**
  String fenceSiteDeleteBlocked(String zones, String livestock);

  /// No description provided for @fenceSiteDeleteAvailable.
  ///
  /// In zh, this message translates to:
  /// **'无区域、无牲畜归属，可删除'**
  String get fenceSiteDeleteAvailable;

  /// No description provided for @fenceSiteZoneEmpty.
  ///
  /// In zh, this message translates to:
  /// **'还没有区域。区域可选，先加安全边界也可以。'**
  String get fenceSiteZoneEmpty;

  /// No description provided for @fenceSiteParticipationNote.
  ///
  /// In zh, this message translates to:
  /// **'区域参与方式：参与预警 = 状态 + 区域告警；仅状态 = 只推进状态；不参与 = 退出评估，几何保留。点区域右侧徽标可快速调整。'**
  String get fenceSiteParticipationNote;

  /// No description provided for @fenceSiteDeleteNote.
  ///
  /// In zh, this message translates to:
  /// **'严格删除：无区域、无牲畜归属才能删预警区域；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。'**
  String get fenceSiteDeleteNote;

  /// No description provided for @fenceSiteDeviceQuality.
  ///
  /// In zh, this message translates to:
  /// **'设备定位质量'**
  String get fenceSiteDeviceQuality;

  /// No description provided for @fenceSiteDeviceQualitySummary.
  ///
  /// In zh, this message translates to:
  /// **'设备质量：{n} 台 · {low} 台低置信'**
  String fenceSiteDeviceQualitySummary(String n, String low);

  /// No description provided for @fenceSiteDeviceQualityNone.
  ///
  /// In zh, this message translates to:
  /// **'暂无设备质量数据'**
  String get fenceSiteDeviceQualityNone;

  /// No description provided for @fenceWizardTitle.
  ///
  /// In zh, this message translates to:
  /// **'新建预警区域'**
  String get fenceWizardTitle;

  /// No description provided for @fenceWizardStepBasic.
  ///
  /// In zh, this message translates to:
  /// **'基本信息'**
  String get fenceWizardStepBasic;

  /// No description provided for @fenceWizardStepBoundary.
  ///
  /// In zh, this message translates to:
  /// **'安全边界'**
  String get fenceWizardStepBoundary;

  /// No description provided for @fenceWizardStepZones.
  ///
  /// In zh, this message translates to:
  /// **'区域'**
  String get fenceWizardStepZones;

  /// No description provided for @fenceWizardBasicNote.
  ///
  /// In zh, this message translates to:
  /// **'一个预警区域只有一条安全边界。下一步可配置边界，也可以先跳过、稍后配置。'**
  String get fenceWizardBasicNote;

  /// No description provided for @fenceWizardBoundaryNote.
  ///
  /// In zh, this message translates to:
  /// **'边界预览（虚线 = 预警区域范围）'**
  String get fenceWizardBoundaryNote;

  /// No description provided for @fenceWizardBoundaryGenerated.
  ///
  /// In zh, this message translates to:
  /// **'已生成安全边界预览（多边形，{n} 个顶点）。保存后仍可在管理详情里编辑。'**
  String fenceWizardBoundaryGenerated(String n);

  /// No description provided for @fenceWizardBoundaryMissing.
  ///
  /// In zh, this message translates to:
  /// **'尚未配置安全边界：创建后只运行区域三级，可稍后补配。'**
  String get fenceWizardBoundaryMissing;

  /// No description provided for @fenceWizardGeometryInvalid.
  ///
  /// In zh, this message translates to:
  /// **'几何自交：请删除或拖正造成交叉的顶点后再继续。'**
  String get fenceWizardGeometryInvalid;

  /// No description provided for @fenceWizardOverlap.
  ///
  /// In zh, this message translates to:
  /// **'检测到与「{site}」安全边界重叠约 {percent}%。保存不阻断，但重叠区域归属可能产生歧义。'**
  String fenceWizardOverlap(String site, String percent);

  /// No description provided for @fenceWizardSkip.
  ///
  /// In zh, this message translates to:
  /// **'跳过'**
  String get fenceWizardSkip;

  /// No description provided for @fenceWizardZonesNote.
  ///
  /// In zh, this message translates to:
  /// **'区域可跳过，稍后在管理详情里新增。新增区域时必须完全位于安全边界内。'**
  String get fenceWizardZonesNote;

  /// No description provided for @fenceWizardZoneEmpty.
  ///
  /// In zh, this message translates to:
  /// **'还没有区域，可跳过，创建后在管理详情里添加'**
  String get fenceWizardZoneEmpty;

  /// No description provided for @fenceWizardNoBoundaryWarning.
  ///
  /// In zh, this message translates to:
  /// **'当前未配置安全边界，新增区域时不做包含校验，需要勾选确认。'**
  String get fenceWizardNoBoundaryWarning;

  /// No description provided for @fenceWizardAddZone.
  ///
  /// In zh, this message translates to:
  /// **'＋ 添加区域'**
  String get fenceWizardAddZone;

  /// No description provided for @fenceWizardFinish.
  ///
  /// In zh, this message translates to:
  /// **'完成创建'**
  String get fenceWizardFinish;

  /// No description provided for @fenceWizardCreated.
  ///
  /// In zh, this message translates to:
  /// **'已创建「{name}」'**
  String fenceWizardCreated(String name);

  /// No description provided for @fenceWizardDiscardTitle.
  ///
  /// In zh, this message translates to:
  /// **'放弃新建预警区域？'**
  String get fenceWizardDiscardTitle;

  /// No description provided for @fenceWizardDiscardBody.
  ///
  /// In zh, this message translates to:
  /// **'已填写的内容和已添加的区域将不会保存。'**
  String get fenceWizardDiscardBody;

  /// No description provided for @fenceWizardDiscardConfirm.
  ///
  /// In zh, this message translates to:
  /// **'放弃'**
  String get fenceWizardDiscardConfirm;

  /// No description provided for @fenceWizardSourceNote.
  ///
  /// In zh, this message translates to:
  /// **'几何来源'**
  String get fenceWizardSourceNote;

  /// No description provided for @fenceZoneAddTitle.
  ///
  /// In zh, this message translates to:
  /// **'新增区域'**
  String get fenceZoneAddTitle;

  /// No description provided for @fenceZoneEditTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑区域'**
  String get fenceZoneEditTitle;

  /// No description provided for @fenceZoneStepBasic.
  ///
  /// In zh, this message translates to:
  /// **'基本信息'**
  String get fenceZoneStepBasic;

  /// No description provided for @fenceZoneStepGeometry.
  ///
  /// In zh, this message translates to:
  /// **'几何与校验'**
  String get fenceZoneStepGeometry;

  /// No description provided for @fenceZoneSite.
  ///
  /// In zh, this message translates to:
  /// **'所属预警区域'**
  String get fenceZoneSite;

  /// No description provided for @fenceZoneSiteFromEntry.
  ///
  /// In zh, this message translates to:
  /// **'入口已确定'**
  String get fenceZoneSiteFromEntry;

  /// No description provided for @fenceZoneSiteNote.
  ///
  /// In zh, this message translates to:
  /// **'从向导第 3 步进入时区域随预警区域一起提交；管理详情进入时直接归属当前预警区域。'**
  String get fenceZoneSiteNote;

  /// No description provided for @fenceZoneSiteCreating.
  ///
  /// In zh, this message translates to:
  /// **'{site}（新建中）'**
  String fenceZoneSiteCreating(String site);

  /// No description provided for @fenceZoneChangeSite.
  ///
  /// In zh, this message translates to:
  /// **'更改 ›'**
  String get fenceZoneChangeSite;

  /// No description provided for @fenceZoneName.
  ///
  /// In zh, this message translates to:
  /// **'名称'**
  String get fenceZoneName;

  /// No description provided for @fenceZoneNameHint.
  ///
  /// In zh, this message translates to:
  /// **'例如：3号放牧区'**
  String get fenceZoneNameHint;

  /// No description provided for @fenceZoneParticipation.
  ///
  /// In zh, this message translates to:
  /// **'预警参与方式'**
  String get fenceZoneParticipation;

  /// No description provided for @fenceZoneModeAlert.
  ///
  /// In zh, this message translates to:
  /// **'参与预警'**
  String get fenceZoneModeAlert;

  /// No description provided for @fenceZoneModeStatus.
  ///
  /// In zh, this message translates to:
  /// **'仅状态（默认）'**
  String get fenceZoneModeStatus;

  /// No description provided for @fenceZoneModeOff.
  ///
  /// In zh, this message translates to:
  /// **'不参与'**
  String get fenceZoneModeOff;

  /// No description provided for @fenceZoneModeAlertDesc.
  ///
  /// In zh, this message translates to:
  /// **'推进接近/离开状态，并生成区域告警'**
  String get fenceZoneModeAlertDesc;

  /// No description provided for @fenceZoneModeStatusDesc.
  ///
  /// In zh, this message translates to:
  /// **'只推进状态，不生成区域告警'**
  String get fenceZoneModeStatusDesc;

  /// No description provided for @fenceZoneModeOffDesc.
  ///
  /// In zh, this message translates to:
  /// **'退出告警评估，几何保留，可随时重新启用'**
  String get fenceZoneModeOffDesc;

  /// No description provided for @fenceZoneModeNote.
  ///
  /// In zh, this message translates to:
  /// **'默认「仅状态」。要接收区域告警请选「参与预警」；安全边界随预警区域启用/停用，不单独设置参与方式。'**
  String get fenceZoneModeNote;

  /// No description provided for @fenceZoneGeometryNote.
  ///
  /// In zh, this message translates to:
  /// **'下一步选择几何来源并做包含校验：区域必须完全位于所属安全边界内，且不能与安全边界完全重合。'**
  String get fenceZoneGeometryNote;

  /// No description provided for @fenceZoneBoundaryPreview.
  ///
  /// In zh, this message translates to:
  /// **'边界预览（虚线 = 所属安全边界，不可超出）'**
  String get fenceZoneBoundaryPreview;

  /// No description provided for @fenceZoneNeedVertices.
  ///
  /// In zh, this message translates to:
  /// **'至少需要 3 个顶点。选择轨迹来源后点「使用轨迹生成区域」，或用手动绘制点击地图。'**
  String get fenceZoneNeedVertices;

  /// No description provided for @fenceZoneInside.
  ///
  /// In zh, this message translates to:
  /// **'包含关系校验通过：区域完全位于「{site}」安全边界内 · {area} ha。'**
  String fenceZoneInside(String site, String area);

  /// No description provided for @fenceZoneOutside.
  ///
  /// In zh, this message translates to:
  /// **'包含关系校验：{n} 个顶点超出「{site}」安全边界，保存已禁用。'**
  String fenceZoneOutside(String n, String site);

  /// No description provided for @fenceZoneEqual.
  ///
  /// In zh, this message translates to:
  /// **'区域与安全边界完全重合，保存已禁用：区域离开预警会与预警区域聚合告警重复。请调整顶点或缩小区域。'**
  String get fenceZoneEqual;

  /// No description provided for @fenceZoneNoBoundary.
  ///
  /// In zh, this message translates to:
  /// **'所属预警区域未配置安全边界，本次不做包含校验。'**
  String get fenceZoneNoBoundary;

  /// No description provided for @fenceZoneAckNoBoundary.
  ///
  /// In zh, this message translates to:
  /// **'我已知晓并继续'**
  String get fenceZoneAckNoBoundary;

  /// No description provided for @fenceZoneClipPreview.
  ///
  /// In zh, this message translates to:
  /// **'裁剪预览'**
  String get fenceZoneClipPreview;

  /// No description provided for @fenceZoneApplyClip.
  ///
  /// In zh, this message translates to:
  /// **'应用裁剪'**
  String get fenceZoneApplyClip;

  /// No description provided for @fenceZoneCancelClip.
  ///
  /// In zh, this message translates to:
  /// **'取消'**
  String get fenceZoneCancelClip;

  /// No description provided for @fenceZoneClipResult.
  ///
  /// In zh, this message translates to:
  /// **'裁剪预览：裁剪后区域完全位于「{site}」安全边界内 · {area} ha。'**
  String fenceZoneClipResult(String site, String area);

  /// No description provided for @fenceZoneAdjustVertices.
  ///
  /// In zh, this message translates to:
  /// **'调整顶点'**
  String get fenceZoneAdjustVertices;

  /// No description provided for @fenceZoneChangeSiteButton.
  ///
  /// In zh, this message translates to:
  /// **'更改区域'**
  String get fenceZoneChangeSiteButton;

  /// No description provided for @fenceZoneSave.
  ///
  /// In zh, this message translates to:
  /// **'保存区域'**
  String get fenceZoneSave;

  /// No description provided for @fenceZoneSaved.
  ///
  /// In zh, this message translates to:
  /// **'区域已保存'**
  String get fenceZoneSaved;

  /// No description provided for @fenceZoneAdded.
  ///
  /// In zh, this message translates to:
  /// **'区域已添加'**
  String get fenceZoneAdded;

  /// No description provided for @fenceZoneStaged.
  ///
  /// In zh, this message translates to:
  /// **'区域已添加（随预警区域提交）'**
  String get fenceZoneStaged;

  /// No description provided for @fenceZoneDeleted.
  ///
  /// In zh, this message translates to:
  /// **'区域已删除，相关告警已自动恢复'**
  String get fenceZoneDeleted;

  /// No description provided for @fenceZoneDeleteTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除区域'**
  String get fenceZoneDeleteTitle;

  /// No description provided for @fenceZoneDeleteBody.
  ///
  /// In zh, this message translates to:
  /// **'删除「{name}」后，该区域未恢复的告警将自动恢复；此操作不可撤销。'**
  String fenceZoneDeleteBody(String name);

  /// No description provided for @fenceZoneUseTrack.
  ///
  /// In zh, this message translates to:
  /// **'使用轨迹生成区域'**
  String get fenceZoneUseTrack;

  /// No description provided for @fenceZoneRegenerateTrack.
  ///
  /// In zh, this message translates to:
  /// **'重新生成区域'**
  String get fenceZoneRegenerateTrack;

  /// No description provided for @fenceZoneDeviceTrack.
  ///
  /// In zh, this message translates to:
  /// **'设备 154 · 近 24h'**
  String get fenceZoneDeviceTrack;

  /// No description provided for @fenceZoneDeviceTrackSub.
  ///
  /// In zh, this message translates to:
  /// **'128 个定位点 · 已抽稀'**
  String get fenceZoneDeviceTrackSub;

  /// No description provided for @fenceZonePhoneTrack.
  ///
  /// In zh, this message translates to:
  /// **'手机轨迹 · 近 7 天'**
  String get fenceZonePhoneTrack;

  /// No description provided for @fenceZonePhoneTrackSub.
  ///
  /// In zh, this message translates to:
  /// **'86 个定位点 · 已抽稀'**
  String get fenceZonePhoneTrackSub;

  /// No description provided for @fenceZoneManualTrack.
  ///
  /// In zh, this message translates to:
  /// **'手动绘制'**
  String get fenceZoneManualTrack;

  /// No description provided for @fenceZoneManualSub.
  ///
  /// In zh, this message translates to:
  /// **'点击地图加点，至少 3 个；可拖顶点微调'**
  String get fenceZoneManualSub;

  /// No description provided for @fenceZoneUndoPoint.
  ///
  /// In zh, this message translates to:
  /// **'撤销上一个点'**
  String get fenceZoneUndoPoint;

  /// No description provided for @fenceZoneClearPoints.
  ///
  /// In zh, this message translates to:
  /// **'清空'**
  String get fenceZoneClearPoints;

  /// No description provided for @fenceZoneGpxTitle.
  ///
  /// In zh, this message translates to:
  /// **'导入 GPX / XLSX'**
  String get fenceZoneGpxTitle;

  /// No description provided for @fenceZoneGpxSub.
  ///
  /// In zh, this message translates to:
  /// **'支持 RTK 手簿 XLSX 与 GPX'**
  String get fenceZoneGpxSub;

  /// No description provided for @fenceZoneGpxChoose.
  ///
  /// In zh, this message translates to:
  /// **'选择轨迹文件'**
  String get fenceZoneGpxChoose;

  /// No description provided for @fenceZoneGpxImported.
  ///
  /// In zh, this message translates to:
  /// **'已导入示例轨迹'**
  String get fenceZoneGpxImported;

  /// No description provided for @fenceZoneGpxTitleDialog.
  ///
  /// In zh, this message translates to:
  /// **'导入 GPX 轨迹'**
  String get fenceZoneGpxTitleDialog;

  /// No description provided for @fenceZoneGpxNote.
  ///
  /// In zh, this message translates to:
  /// **'支持 RTK 手簿轨迹检验线路 XLSX（A 列名称、H 列坐标）与外部工具导出的 GPX 轨迹（trkpt/rtept），坐标为 WGS-84。'**
  String get fenceZoneGpxNote;

  /// No description provided for @fenceZoneGpxFile.
  ///
  /// In zh, this message translates to:
  /// **'demo-pasture.gpx'**
  String get fenceZoneGpxFile;

  /// No description provided for @fenceZoneGpxFileSub.
  ///
  /// In zh, this message translates to:
  /// **'24 个轨迹点 · 示例文件'**
  String get fenceZoneGpxFileSub;

  /// No description provided for @fenceZoneGpxSelected.
  ///
  /// In zh, this message translates to:
  /// **'已选择'**
  String get fenceZoneGpxSelected;

  /// No description provided for @fenceZoneGpxImport.
  ///
  /// In zh, this message translates to:
  /// **'导入'**
  String get fenceZoneGpxImport;

  /// No description provided for @fenceZoneChangeSiteTitle.
  ///
  /// In zh, this message translates to:
  /// **'更改所属预警区域'**
  String get fenceZoneChangeSiteTitle;

  /// No description provided for @fenceZoneChangeSiteNote.
  ///
  /// In zh, this message translates to:
  /// **'迁移后会按新预警区域的安全边界重新做包含校验。'**
  String get fenceZoneChangeSiteNote;

  /// No description provided for @fenceZoneChangedSite.
  ///
  /// In zh, this message translates to:
  /// **'所属预警区域已更改，请重新校验'**
  String get fenceZoneChangedSite;

  /// No description provided for @fenceZoneSmallFence.
  ///
  /// In zh, this message translates to:
  /// **'该围栏较小（D ≥ R，R≈{r}m），无法计算「接近围栏」预警，仅保留「刚离开围栏」与「已经远离围栏」。'**
  String fenceZoneSmallFence(String r);

  /// No description provided for @fenceZoneParticipationTitle.
  ///
  /// In zh, this message translates to:
  /// **'区域预警参与方式'**
  String get fenceZoneParticipationTitle;

  /// No description provided for @fenceZoneParticipationCurrent.
  ///
  /// In zh, this message translates to:
  /// **'「{name}」当前：{mode}。'**
  String fenceZoneParticipationCurrent(String name, String mode);

  /// No description provided for @fenceZoneModeSwitchTitle.
  ///
  /// In zh, this message translates to:
  /// **'切换为{mode}？'**
  String fenceZoneModeSwitchTitle(String mode);

  /// No description provided for @fenceZoneModeDowngradeStatus.
  ///
  /// In zh, this message translates to:
  /// **'关闭区域告警后，未恢复的区域告警将自动恢复；状态仍会继续推进。'**
  String get fenceZoneModeDowngradeStatus;

  /// No description provided for @fenceZoneModeDowngradeOff.
  ///
  /// In zh, this message translates to:
  /// **'停用后该区域退出评估，未恢复的区域告警将自动恢复；几何与历史保留，可随时重新启用。'**
  String get fenceZoneModeDowngradeOff;

  /// No description provided for @fenceZoneModeDowngradeStatusTitle.
  ///
  /// In zh, this message translates to:
  /// **'切换为仅状态？'**
  String get fenceZoneModeDowngradeStatusTitle;

  /// No description provided for @fenceZoneModeDowngradeOffTitle.
  ///
  /// In zh, this message translates to:
  /// **'切换为不参与？'**
  String get fenceZoneModeDowngradeOffTitle;

  /// No description provided for @fenceZoneModeSwitched.
  ///
  /// In zh, this message translates to:
  /// **'已切换为{mode}'**
  String fenceZoneModeSwitched(String mode);

  /// No description provided for @fenceZoneModeSwitch.
  ///
  /// In zh, this message translates to:
  /// **'切换'**
  String get fenceZoneModeSwitch;

  /// No description provided for @fenceBoundaryEditTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑安全边界'**
  String get fenceBoundaryEditTitle;

  /// No description provided for @fenceBoundaryConfigTitle.
  ///
  /// In zh, this message translates to:
  /// **'配置安全边界'**
  String get fenceBoundaryConfigTitle;

  /// No description provided for @fenceBoundaryNote.
  ///
  /// In zh, this message translates to:
  /// **'本边界定义「{site}」的范围，一个预警区域仅一条安全边界。多边形边界可拖动任意顶点；保存后所有区域重新校验包含关系。'**
  String fenceBoundaryNote(String site);

  /// No description provided for @fenceBoundaryMapHint.
  ///
  /// In zh, this message translates to:
  /// **'安全边界 · 拖顶点调整'**
  String get fenceBoundaryMapHint;

  /// No description provided for @fenceBoundaryAddVertex.
  ///
  /// In zh, this message translates to:
  /// **'＋ 添加顶点'**
  String get fenceBoundaryAddVertex;

  /// No description provided for @fenceBoundaryDeleteVertex.
  ///
  /// In zh, this message translates to:
  /// **'－ 删除顶点'**
  String get fenceBoundaryDeleteVertex;

  /// No description provided for @fenceBoundaryReset.
  ///
  /// In zh, this message translates to:
  /// **'重置为默认'**
  String get fenceBoundaryReset;

  /// No description provided for @fenceBoundaryResetToast.
  ///
  /// In zh, this message translates to:
  /// **'已重置为默认多边形'**
  String get fenceBoundaryResetToast;

  /// No description provided for @fenceBoundaryVertexCount.
  ///
  /// In zh, this message translates to:
  /// **'当前 {n} 个顶点。添加会在最长边插入中点；至少保留 3 个顶点。'**
  String fenceBoundaryVertexCount(String n);

  /// No description provided for @fenceBoundaryMinVertices.
  ///
  /// In zh, this message translates to:
  /// **'至少保留 3 个顶点'**
  String get fenceBoundaryMinVertices;

  /// No description provided for @fenceBoundaryMaxVertices.
  ///
  /// In zh, this message translates to:
  /// **'最多 12 个顶点'**
  String get fenceBoundaryMaxVertices;

  /// No description provided for @fenceBoundaryAffected.
  ///
  /// In zh, this message translates to:
  /// **'受影响区域'**
  String get fenceBoundaryAffected;

  /// No description provided for @fenceBoundaryInRange.
  ///
  /// In zh, this message translates to:
  /// **'范围内'**
  String get fenceBoundaryInRange;

  /// No description provided for @fenceBoundaryWillCross.
  ///
  /// In zh, this message translates to:
  /// **'将越界'**
  String get fenceBoundaryWillCross;

  /// No description provided for @fenceBoundaryEqual.
  ///
  /// In zh, this message translates to:
  /// **'与边界重合'**
  String get fenceBoundaryEqual;

  /// No description provided for @fenceBoundaryRevalidateOk.
  ///
  /// In zh, this message translates to:
  /// **'全部 {n} 个区域仍完全位于安全边界内，可保存。'**
  String fenceBoundaryRevalidateOk(String n);

  /// No description provided for @fenceBoundaryRevalidateBad.
  ///
  /// In zh, this message translates to:
  /// **'保存后：{inside} 个区域仍在范围内，{outside} 个区域将越界或与边界完全重合（{names}）。不允许保存，请先调整边界或区域。'**
  String fenceBoundaryRevalidateBad(
    String inside,
    String outside,
    String names,
  );

  /// No description provided for @fenceBoundaryNoZones.
  ///
  /// In zh, this message translates to:
  /// **'当前没有区域，可自由调整安全边界；保存后范围立即生效。'**
  String get fenceBoundaryNoZones;

  /// No description provided for @fenceBoundarySave.
  ///
  /// In zh, this message translates to:
  /// **'保存并重校验'**
  String get fenceBoundarySave;

  /// No description provided for @fenceBoundarySaved.
  ///
  /// In zh, this message translates to:
  /// **'安全边界已保存并完成重校验'**
  String get fenceBoundarySaved;

  /// No description provided for @fenceBoundaryRemove.
  ///
  /// In zh, this message translates to:
  /// **'移除边界并降级'**
  String get fenceBoundaryRemove;

  /// No description provided for @fenceBoundaryDelete.
  ///
  /// In zh, this message translates to:
  /// **'删除边界'**
  String get fenceBoundaryDelete;

  /// No description provided for @fenceBoundaryRemoveTitle.
  ///
  /// In zh, this message translates to:
  /// **'移除安全边界并降级？'**
  String get fenceBoundaryRemoveTitle;

  /// No description provided for @fenceBoundaryRemoveBody.
  ///
  /// In zh, this message translates to:
  /// **'移除后「{site}」降级为无边界预警区域，{n} 个区域保留，只运行区域三级。'**
  String fenceBoundaryRemoveBody(String site, String n);

  /// No description provided for @fenceBoundaryDeleteTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除安全边界？'**
  String get fenceBoundaryDeleteTitle;

  /// No description provided for @fenceBoundaryDeleteBody.
  ///
  /// In zh, this message translates to:
  /// **'删除后该预警区域只运行区域三级，可稍后重新配置。'**
  String get fenceBoundaryDeleteBody;

  /// No description provided for @fenceBoundaryRemoved.
  ///
  /// In zh, this message translates to:
  /// **'已移除边界，降级为无边界预警区域'**
  String get fenceBoundaryRemoved;

  /// No description provided for @fenceBoundaryDeleted.
  ///
  /// In zh, this message translates to:
  /// **'安全边界已删除'**
  String get fenceBoundaryDeleted;

  /// No description provided for @fenceBoundaryOverlap.
  ///
  /// In zh, this message translates to:
  /// **'检测到与「{site}」安全边界重叠约 {percent}%。保存不阻断，但重叠区域归属可能产生歧义。'**
  String fenceBoundaryOverlap(String site, String percent);

  /// No description provided for @fenceBoundaryStatus.
  ///
  /// In zh, this message translates to:
  /// **'正常 · {area} ha'**
  String fenceBoundaryStatus(String area);

  /// No description provided for @fenceBoundaryNoBoundaryStatus.
  ///
  /// In zh, this message translates to:
  /// **'未配置安全边界 · 只跑区域三级'**
  String get fenceBoundaryNoBoundaryStatus;

  /// No description provided for @fenceBoundaryD.
  ///
  /// In zh, this message translates to:
  /// **'预警带宽 D'**
  String get fenceBoundaryD;

  /// No description provided for @fenceBoundaryDValue.
  ///
  /// In zh, this message translates to:
  /// **'50 米'**
  String get fenceBoundaryDValue;

  /// No description provided for @fenceBoundaryZones.
  ///
  /// In zh, this message translates to:
  /// **'区域'**
  String get fenceBoundaryZones;

  /// No description provided for @fenceAdjacencyTitle.
  ///
  /// In zh, this message translates to:
  /// **'预警区域相邻关系'**
  String get fenceAdjacencyTitle;

  /// No description provided for @fenceAdjacencyNote.
  ///
  /// In zh, this message translates to:
  /// **'相邻 = 牲畜在 home 预警区域外进入该预警区域时记为「预警区域转移」（WARNING）；未配置相邻按「跨预警区域异常」（CRITICAL）。'**
  String get fenceAdjacencyNote;

  /// No description provided for @fenceAdjacencyAdd.
  ///
  /// In zh, this message translates to:
  /// **'＋ 新增相邻关系'**
  String get fenceAdjacencyAdd;

  /// No description provided for @fenceAdjacencyA.
  ///
  /// In zh, this message translates to:
  /// **'预警区域 A'**
  String get fenceAdjacencyA;

  /// No description provided for @fenceAdjacencyB.
  ///
  /// In zh, this message translates to:
  /// **'预警区域 B'**
  String get fenceAdjacencyB;

  /// No description provided for @fenceAdjacencySave.
  ///
  /// In zh, this message translates to:
  /// **'保存相邻关系'**
  String get fenceAdjacencySave;

  /// No description provided for @fenceAdjacencyRemove.
  ///
  /// In zh, this message translates to:
  /// **'解除'**
  String get fenceAdjacencyRemove;

  /// No description provided for @fenceAdjacencyEmpty.
  ///
  /// In zh, this message translates to:
  /// **'还没有相邻关系。未配置相邻时，跨预警区域进入按 CRITICAL 异常处理。'**
  String get fenceAdjacencyEmpty;

  /// No description provided for @fenceAdjacencySaved.
  ///
  /// In zh, this message translates to:
  /// **'相邻关系已保存'**
  String get fenceAdjacencySaved;

  /// No description provided for @fenceAdjacencyRemoved.
  ///
  /// In zh, this message translates to:
  /// **'相邻关系已解除'**
  String get fenceAdjacencyRemoved;

  /// No description provided for @fenceAdjacencyDuplicate.
  ///
  /// In zh, this message translates to:
  /// **'该相邻关系已存在'**
  String get fenceAdjacencyDuplicate;

  /// No description provided for @fenceAdjacencySelf.
  ///
  /// In zh, this message translates to:
  /// **'不能选择同一个预警区域'**
  String get fenceAdjacencySelf;

  /// No description provided for @fenceAdjacencyNeedTwo.
  ///
  /// In zh, this message translates to:
  /// **'至少需要两个预警区域'**
  String get fenceAdjacencyNeedTwo;

  /// No description provided for @fenceAdjacencyDeleted.
  ///
  /// In zh, this message translates to:
  /// **'已删除'**
  String get fenceAdjacencyDeleted;

  /// No description provided for @fenceSiteDisableTitle.
  ///
  /// In zh, this message translates to:
  /// **'停用预警区域？'**
  String get fenceSiteDisableTitle;

  /// No description provided for @fenceSiteDisableBody.
  ///
  /// In zh, this message translates to:
  /// **'停用后该预警区域下全部围栏退出评估，牲畜归属置空；可随时重新启用。'**
  String get fenceSiteDisableBody;

  /// No description provided for @fenceSiteEnableTitle.
  ///
  /// In zh, this message translates to:
  /// **'启用预警区域？'**
  String get fenceSiteEnableTitle;

  /// No description provided for @fenceSiteEnableBody.
  ///
  /// In zh, this message translates to:
  /// **'启用后恢复围栏评估，从下一帧定位开始计算。'**
  String get fenceSiteEnableBody;

  /// No description provided for @fenceSiteDeleteTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除预警区域？'**
  String get fenceSiteDeleteTitle;

  /// No description provided for @fenceSiteDeleteBody.
  ///
  /// In zh, this message translates to:
  /// **'「{name}」无区域、无牲畜归属，删除后不可恢复。'**
  String fenceSiteDeleteBody(String name);

  /// No description provided for @fenceSiteDeleteBlockedTitle.
  ///
  /// In zh, this message translates to:
  /// **'暂不能删除'**
  String get fenceSiteDeleteBlockedTitle;

  /// No description provided for @fenceSiteDeleteBlockedBody.
  ///
  /// In zh, this message translates to:
  /// **'「{name}」有 {zones} 个区域、{livestock} 头牲畜归属。请先迁移或删除区域、转移牲畜；只想停用可返回详情操作。'**
  String fenceSiteDeleteBlockedBody(
    String name,
    String zones,
    String livestock,
  );

  /// No description provided for @fenceSiteDeleted.
  ///
  /// In zh, this message translates to:
  /// **'预警区域已删除'**
  String get fenceSiteDeleted;

  /// No description provided for @fenceSiteDisabledToast.
  ///
  /// In zh, this message translates to:
  /// **'预警区域已停用'**
  String get fenceSiteDisabledToast;

  /// No description provided for @fenceSiteEnabledToast.
  ///
  /// In zh, this message translates to:
  /// **'预警区域已启用'**
  String get fenceSiteEnabledToast;

  /// No description provided for @fenceSiteRenameTitle.
  ///
  /// In zh, this message translates to:
  /// **'编辑预警区域'**
  String get fenceSiteRenameTitle;

  /// No description provided for @fenceSiteRenameNote.
  ///
  /// In zh, this message translates to:
  /// **'修改名称不影响安全边界、区域与告警历史。'**
  String get fenceSiteRenameNote;

  /// No description provided for @fenceSiteRenamed.
  ///
  /// In zh, this message translates to:
  /// **'名称已保存'**
  String get fenceSiteRenamed;

  /// No description provided for @fenceSiteNameEmpty.
  ///
  /// In zh, this message translates to:
  /// **'名称不能为空'**
  String get fenceSiteNameEmpty;

  /// No description provided for @fenceSiteCreateForbidden.
  ///
  /// In zh, this message translates to:
  /// **'请从围栏预警区域管理创建'**
  String get fenceSiteCreateForbidden;

  /// No description provided for @commonPrevious.
  ///
  /// In zh, this message translates to:
  /// **'上一步'**
  String get commonPrevious;

  /// No description provided for @commonSwitch.
  ///
  /// In zh, this message translates to:
  /// **'切换'**
  String get commonSwitch;

  /// No description provided for @commonDiscard.
  ///
  /// In zh, this message translates to:
  /// **'放弃'**
  String get commonDiscard;

  /// No description provided for @commonGotIt.
  ///
  /// In zh, this message translates to:
  /// **'知道了'**
  String get commonGotIt;

  /// No description provided for @fenceSiteTileSites.
  ///
  /// In zh, this message translates to:
  /// **'预警区域'**
  String get fenceSiteTileSites;

  /// No description provided for @fenceSiteTileSitesSub.
  ///
  /// In zh, this message translates to:
  /// **'含 {n} 个区域'**
  String fenceSiteTileSitesSub(String n);

  /// No description provided for @fenceSiteTileLivestock.
  ///
  /// In zh, this message translates to:
  /// **'牲畜'**
  String get fenceSiteTileLivestock;

  /// No description provided for @fenceSiteTileLivestockSubGps.
  ///
  /// In zh, this message translates to:
  /// **'{n} 无定位'**
  String fenceSiteTileLivestockSubGps(String n);

  /// No description provided for @fenceSiteTileAlerts.
  ///
  /// In zh, this message translates to:
  /// **'告警'**
  String get fenceSiteTileAlerts;

  /// No description provided for @fenceSiteTileAlertsPending.
  ///
  /// In zh, this message translates to:
  /// **'待处理'**
  String get fenceSiteTileAlertsPending;

  /// No description provided for @fenceSiteTileAlertsClear.
  ///
  /// In zh, this message translates to:
  /// **'无告警'**
  String get fenceSiteTileAlertsClear;

  /// No description provided for @commonRename.
  ///
  /// In zh, this message translates to:
  /// **'重命名'**
  String get commonRename;

  /// No description provided for @commonAdd.
  ///
  /// In zh, this message translates to:
  /// **'新增'**
  String get commonAdd;

  /// No description provided for @fenceSiteQuotaUsage.
  ///
  /// In zh, this message translates to:
  /// **'已用 {used}/{limit}'**
  String fenceSiteQuotaUsage(String used, String limit);

  /// No description provided for @fenceWizardNameRequired.
  ///
  /// In zh, this message translates to:
  /// **'请输入预警区域名称'**
  String get fenceWizardNameRequired;

  /// No description provided for @fenceZoneNameRequired.
  ///
  /// In zh, this message translates to:
  /// **'请输入区域名称'**
  String get fenceZoneNameRequired;

  /// No description provided for @fenceZoneModeHintAlert.
  ///
  /// In zh, this message translates to:
  /// **'区域告警开'**
  String get fenceZoneModeHintAlert;

  /// No description provided for @fenceZoneModeHintStatus.
  ///
  /// In zh, this message translates to:
  /// **'只推进状态'**
  String get fenceZoneModeHintStatus;

  /// No description provided for @fenceZoneModeHintOff.
  ///
  /// In zh, this message translates to:
  /// **'退出评估'**
  String get fenceZoneModeHintOff;

  /// No description provided for @fenceSiteLivestockCount.
  ///
  /// In zh, this message translates to:
  /// **'牲畜 {n} 头'**
  String fenceSiteLivestockCount(String n);

  /// No description provided for @fenceSiteBoundaryLine.
  ///
  /// In zh, this message translates to:
  /// **'{area} ha · D=50m · 正常'**
  String fenceSiteBoundaryLine(String area);

  /// No description provided for @fenceSiteNoBoundaryLineTitle.
  ///
  /// In zh, this message translates to:
  /// **'未配置安全边界'**
  String get fenceSiteNoBoundaryLineTitle;

  /// No description provided for @fenceSiteNoBoundaryLineSub.
  ///
  /// In zh, this message translates to:
  /// **'只运行区域三级'**
  String get fenceSiteNoBoundaryLineSub;

  /// No description provided for @fenceSiteEmptyMonitor.
  ///
  /// In zh, this message translates to:
  /// **'还没有围栏预警区域。点「管理 ›」进入配置。'**
  String get fenceSiteEmptyMonitor;

  /// No description provided for @fenceSiteBoundaryNormalPill.
  ///
  /// In zh, this message translates to:
  /// **'边界正常'**
  String get fenceSiteBoundaryNormalPill;

  /// No description provided for @fenceSiteBoundaryMissingPill.
  ///
  /// In zh, this message translates to:
  /// **'未配置边界'**
  String get fenceSiteBoundaryMissingPill;

  /// No description provided for @fenceSiteBoundaryScopeNote.
  ///
  /// In zh, this message translates to:
  /// **'（本预警区域唯一，定义范围）'**
  String get fenceSiteBoundaryScopeNote;

  /// No description provided for @fenceBoundaryLegendEditing.
  ///
  /// In zh, this message translates to:
  /// **'正在编辑的边界'**
  String get fenceBoundaryLegendEditing;

  /// No description provided for @fenceZoneNoOtherSite.
  ///
  /// In zh, this message translates to:
  /// **'没有其他预警区域可迁移'**
  String get fenceZoneNoOtherSite;

  /// No description provided for @fenceZoneClipEmpty.
  ///
  /// In zh, this message translates to:
  /// **'裁剪后没有有效区域，请调整顶点'**
  String get fenceZoneClipEmpty;

  /// No description provided for @fenceAdjacencyModalNote.
  ///
  /// In zh, this message translates to:
  /// **'相邻只影响跨预警区域告警的严重度：相邻记 WARNING，未配置按 CRITICAL。'**
  String get fenceAdjacencyModalNote;

  /// No description provided for @fenceZoneStagedDeleteTitle.
  ///
  /// In zh, this message translates to:
  /// **'删除区域'**
  String get fenceZoneStagedDeleteTitle;

  /// No description provided for @fenceZoneStagedDeleteBody.
  ///
  /// In zh, this message translates to:
  /// **'删除「{name}」后将从本次新建中移除，不影响已保存数据。'**
  String fenceZoneStagedDeleteBody(String name);

  /// No description provided for @fenceZoneStagedDeleted.
  ///
  /// In zh, this message translates to:
  /// **'区域已从草稿移除'**
  String get fenceZoneStagedDeleted;

  /// No description provided for @fenceAdjacencySelectTwo.
  ///
  /// In zh, this message translates to:
  /// **'请选择两个预警区域'**
  String get fenceAdjacencySelectTwo;

  /// No description provided for @fenceZoneClipNoBoundary.
  ///
  /// In zh, this message translates to:
  /// **'未配置安全边界，无需裁剪'**
  String get fenceZoneClipNoBoundary;

  /// No description provided for @fenceZoneClipApplied.
  ///
  /// In zh, this message translates to:
  /// **'已应用裁剪'**
  String get fenceZoneClipApplied;

  /// No description provided for @fenceZoneAdjustHint.
  ///
  /// In zh, this message translates to:
  /// **'拖动红色顶点回到安全边界内'**
  String get fenceZoneAdjustHint;

  /// No description provided for @fenceBoundaryGpxImported.
  ///
  /// In zh, this message translates to:
  /// **'已导入边界轨迹'**
  String get fenceBoundaryGpxImported;

  /// No description provided for @fenceBoundaryNoZonesShort.
  ///
  /// In zh, this message translates to:
  /// **'当前没有区域'**
  String get fenceBoundaryNoZonesShort;

  /// No description provided for @fenceSitePillZones.
  ///
  /// In zh, this message translates to:
  /// **'区域 {n}'**
  String fenceSitePillZones(String n);

  /// No description provided for @fenceSitePillZonesParticipating.
  ///
  /// In zh, this message translates to:
  /// **'区域 {n} · 参与 {m}'**
  String fenceSitePillZonesParticipating(String n, String m);

  /// No description provided for @fenceSitePillLivestock.
  ///
  /// In zh, this message translates to:
  /// **'牲畜 {n}'**
  String fenceSitePillLivestock(String n);

  /// No description provided for @fenceSitePillAlerts.
  ///
  /// In zh, this message translates to:
  /// **'告警 {n}'**
  String fenceSitePillAlerts(String n);

  /// No description provided for @fenceSitePillAdjacency.
  ///
  /// In zh, this message translates to:
  /// **'有相邻关系'**
  String get fenceSitePillAdjacency;

  /// No description provided for @fenceSitePillAdjacencyNone.
  ///
  /// In zh, this message translates to:
  /// **'未配置相邻'**
  String get fenceSitePillAdjacencyNone;

  /// No description provided for @fenceSiteSubtitleBoundary.
  ///
  /// In zh, this message translates to:
  /// **'安全边界 · {area} ha'**
  String fenceSiteSubtitleBoundary(String area);

  /// No description provided for @fenceZoneModeBadgeStatus.
  ///
  /// In zh, this message translates to:
  /// **'仅状态'**
  String get fenceZoneModeBadgeStatus;

  /// No description provided for @fenceZoneSourceSelected.
  ///
  /// In zh, this message translates to:
  /// **'已选'**
  String get fenceZoneSourceSelected;

  /// No description provided for @fenceZoneSourceGenerated.
  ///
  /// In zh, this message translates to:
  /// **'已生成'**
  String get fenceZoneSourceGenerated;

  /// No description provided for @fenceZoneSourceImported.
  ///
  /// In zh, this message translates to:
  /// **'已导入'**
  String get fenceZoneSourceImported;

  /// No description provided for @fenceZoneSourceUnselected.
  ///
  /// In zh, this message translates to:
  /// **'未选择'**
  String get fenceZoneSourceUnselected;

  /// No description provided for @fenceZoneVertexCountShort.
  ///
  /// In zh, this message translates to:
  /// **'{n} 个顶点'**
  String fenceZoneVertexCountShort(String n);

  /// No description provided for @fenceBoundaryLegendOutside.
  ///
  /// In zh, this message translates to:
  /// **'越界顶点'**
  String get fenceBoundaryLegendOutside;

  /// No description provided for @fenceSiteSettingDisable.
  ///
  /// In zh, this message translates to:
  /// **'停用预警区域'**
  String get fenceSiteSettingDisable;

  /// No description provided for @fenceSiteSettingEnable.
  ///
  /// In zh, this message translates to:
  /// **'启用预警区域'**
  String get fenceSiteSettingEnable;

  /// No description provided for @fenceSiteSettingDelete.
  ///
  /// In zh, this message translates to:
  /// **'删除预警区域'**
  String get fenceSiteSettingDelete;

  /// No description provided for @fenceSiteBoundaryOverlapValue.
  ///
  /// In zh, this message translates to:
  /// **'与其他安全边界重叠约 {percent}%'**
  String fenceSiteBoundaryOverlapValue(String percent);

  /// No description provided for @fenceSiteZoneCountShort.
  ///
  /// In zh, this message translates to:
  /// **'{n} 个'**
  String fenceSiteZoneCountShort(String n);

  /// No description provided for @fenceBoundaryRemoveConfirm.
  ///
  /// In zh, this message translates to:
  /// **'移除并降级'**
  String get fenceBoundaryRemoveConfirm;

  /// No description provided for @fenceAdjacencyAddTitle.
  ///
  /// In zh, this message translates to:
  /// **'新增相邻关系'**
  String get fenceAdjacencyAddTitle;

  /// No description provided for @fenceZoneChangeBasic.
  ///
  /// In zh, this message translates to:
  /// **'更改 ›'**
  String get fenceZoneChangeBasic;

  /// No description provided for @fenceZoneCrossing.
  ///
  /// In zh, this message translates to:
  /// **'区域边线穿过「{Site}」安全边界（凹口），保存已禁用。'**
  String fenceZoneCrossing(String Site);

  /// No description provided for @fenceSiteQuotaExceeded.
  ///
  /// In zh, this message translates to:
  /// **'配额不足，无法创建（已用 {used}/{limit}）'**
  String fenceSiteQuotaExceeded(String used, String limit);

  /// No description provided for @fenceZoneClipConcaveUnsupported.
  ///
  /// In zh, this message translates to:
  /// **'当前安全边界为凹多边形，原型暂不支持裁剪预览；请调整顶点或更改预警区域。'**
  String get fenceZoneClipConcaveUnsupported;

  /// No description provided for @fenceZoneMigrationSaved.
  ///
  /// In zh, this message translates to:
  /// **'区域已迁移到「{site}」'**
  String fenceZoneMigrationSaved(String site);

  /// No description provided for @fenceSourceDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备轨迹'**
  String get fenceSourceDevice;

  /// No description provided for @fenceSourcePhone.
  ///
  /// In zh, this message translates to:
  /// **'手机轨迹'**
  String get fenceSourcePhone;

  /// No description provided for @fenceSourceManual.
  ///
  /// In zh, this message translates to:
  /// **'手动绘制'**
  String get fenceSourceManual;

  /// No description provided for @fenceSourceGpx.
  ///
  /// In zh, this message translates to:
  /// **'导入 GPX'**
  String get fenceSourceGpx;

  /// No description provided for @adminDeviceAlertsTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备告警归档'**
  String get adminDeviceAlertsTitle;

  /// No description provided for @adminDeviceAlertsFilterActive.
  ///
  /// In zh, this message translates to:
  /// **'进行中'**
  String get adminDeviceAlertsFilterActive;

  /// No description provided for @adminDeviceAlertsFilterNeedsOnSite.
  ///
  /// In zh, this message translates to:
  /// **'需现场处理'**
  String get adminDeviceAlertsFilterNeedsOnSite;

  /// No description provided for @adminDeviceAlertsFilterArchived.
  ///
  /// In zh, this message translates to:
  /// **'已归档'**
  String get adminDeviceAlertsFilterArchived;

  /// No description provided for @adminDeviceAlertsFilterAll.
  ///
  /// In zh, this message translates to:
  /// **'全部'**
  String get adminDeviceAlertsFilterAll;

  /// No description provided for @adminDeviceAlertsColDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get adminDeviceAlertsColDevice;

  /// No description provided for @adminDeviceAlertsColType.
  ///
  /// In zh, this message translates to:
  /// **'类型'**
  String get adminDeviceAlertsColType;

  /// No description provided for @adminDeviceAlertsColStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get adminDeviceAlertsColStatus;

  /// No description provided for @adminDeviceAlertsColArchiveReason.
  ///
  /// In zh, this message translates to:
  /// **'归档原因'**
  String get adminDeviceAlertsColArchiveReason;

  /// No description provided for @adminDeviceAlertsColArchivedAt.
  ///
  /// In zh, this message translates to:
  /// **'归档时间'**
  String get adminDeviceAlertsColArchivedAt;

  /// No description provided for @adminDeviceAlertsColLastOnline.
  ///
  /// In zh, this message translates to:
  /// **'最后在线'**
  String get adminDeviceAlertsColLastOnline;

  /// No description provided for @adminDeviceAlertsColFarm.
  ///
  /// In zh, this message translates to:
  /// **'牧场'**
  String get adminDeviceAlertsColFarm;

  /// No description provided for @adminDeviceAlertsTenantAll.
  ///
  /// In zh, this message translates to:
  /// **'全部租户'**
  String get adminDeviceAlertsTenantAll;

  /// No description provided for @adminDeviceAlertsFarmAll.
  ///
  /// In zh, this message translates to:
  /// **'全部牧场'**
  String get adminDeviceAlertsFarmAll;

  /// No description provided for @adminDeviceAlertsDeviceHint.
  ///
  /// In zh, this message translates to:
  /// **'设备 ID'**
  String get adminDeviceAlertsDeviceHint;

  /// No description provided for @adminDeviceAlertsEmpty.
  ///
  /// In zh, this message translates to:
  /// **'暂无设备告警'**
  String get adminDeviceAlertsEmpty;

  /// No description provided for @adminDeviceAlertsTotalCount.
  ///
  /// In zh, this message translates to:
  /// **'共 {count} 条'**
  String adminDeviceAlertsTotalCount(int count);

  /// No description provided for @adminDeviceAlertsPrev.
  ///
  /// In zh, this message translates to:
  /// **'上一页'**
  String get adminDeviceAlertsPrev;

  /// No description provided for @adminDeviceAlertsNext.
  ///
  /// In zh, this message translates to:
  /// **'下一页'**
  String get adminDeviceAlertsNext;

  /// No description provided for @adminDeviceAlertsPageOf.
  ///
  /// In zh, this message translates to:
  /// **'第 {page} / {totalPages} 页'**
  String adminDeviceAlertsPageOf(int page, int totalPages);

  /// No description provided for @adminDeviceAlertsHistoryTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备告警历史：{device}'**
  String adminDeviceAlertsHistoryTitle(String device);

  /// No description provided for @deviceAlertStatusActive.
  ///
  /// In zh, this message translates to:
  /// **'进行中'**
  String get deviceAlertStatusActive;

  /// No description provided for @deviceAlertStatusNeedsOnSite.
  ///
  /// In zh, this message translates to:
  /// **'需现场处理'**
  String get deviceAlertStatusNeedsOnSite;

  /// No description provided for @deviceAlertStatusArchived.
  ///
  /// In zh, this message translates to:
  /// **'已归档'**
  String get deviceAlertStatusArchived;

  /// No description provided for @deviceAlertStatusDismissed.
  ///
  /// In zh, this message translates to:
  /// **'已关闭'**
  String get deviceAlertStatusDismissed;

  /// No description provided for @deviceAlertStatusAutoResolved.
  ///
  /// In zh, this message translates to:
  /// **'已自动解除'**
  String get deviceAlertStatusAutoResolved;

  /// No description provided for @deviceAlertReasonOfflineAging.
  ///
  /// In zh, this message translates to:
  /// **'离线超时'**
  String get deviceAlertReasonOfflineAging;

  /// No description provided for @deviceAlertReasonDeviceUnbound.
  ///
  /// In zh, this message translates to:
  /// **'设备已解绑'**
  String get deviceAlertReasonDeviceUnbound;

  /// No description provided for @deviceAlertReasonDeviceDeleted.
  ///
  /// In zh, this message translates to:
  /// **'设备已删除'**
  String get deviceAlertReasonDeviceDeleted;

  /// No description provided for @deviceAlertReasonManualDismiss.
  ///
  /// In zh, this message translates to:
  /// **'手动关闭'**
  String get deviceAlertReasonManualDismiss;

  /// No description provided for @deviceAlertReasonAuto.
  ///
  /// In zh, this message translates to:
  /// **'自动解除'**
  String get deviceAlertReasonAuto;

  /// No description provided for @deviceAlertTypeDeviceOffline.
  ///
  /// In zh, this message translates to:
  /// **'设备离线'**
  String get deviceAlertTypeDeviceOffline;

  /// No description provided for @deviceAlertTypeLinkQuality.
  ///
  /// In zh, this message translates to:
  /// **'链路质量'**
  String get deviceAlertTypeLinkQuality;

  /// No description provided for @deviceAlertTypeDeviceLowBattery.
  ///
  /// In zh, this message translates to:
  /// **'设备低电量'**
  String get deviceAlertTypeDeviceLowBattery;

  /// No description provided for @deviceAlertTypeDeviceTamper.
  ///
  /// In zh, this message translates to:
  /// **'设备防拆报警'**
  String get deviceAlertTypeDeviceTamper;

  /// No description provided for @deviceAlertTypeDeviceClockAbnormal.
  ///
  /// In zh, this message translates to:
  /// **'设备时钟异常'**
  String get deviceAlertTypeDeviceClockAbnormal;

  /// No description provided for @deviceAlertEuiSuffix.
  ///
  /// In zh, this message translates to:
  /// **'EUI 尾号 {suffix}'**
  String deviceAlertEuiSuffix(String suffix);

  /// No description provided for @adminDeviceAlertsHistoryLimit.
  ///
  /// In zh, this message translates to:
  /// **'仅显示最近 20 条'**
  String get adminDeviceAlertsHistoryLimit;

  /// No description provided for @calibrationEntryTileTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备定位校准'**
  String get calibrationEntryTileTitle;

  /// No description provided for @calibrationEntryPendingBadge.
  ///
  /// In zh, this message translates to:
  /// **'{count} 台待标定'**
  String calibrationEntryPendingBadge(int count);

  /// No description provided for @calibrationTitle.
  ///
  /// In zh, this message translates to:
  /// **'设备校准'**
  String get calibrationTitle;

  /// No description provided for @calibrationBaselineCardTitle.
  ///
  /// In zh, this message translates to:
  /// **'型号静态误差基准'**
  String get calibrationBaselineCardTitle;

  /// No description provided for @calibrationBaselineSourceRtk.
  ///
  /// In zh, this message translates to:
  /// **'厂商 RTK 标定 · {date}'**
  String calibrationBaselineSourceRtk(String date);

  /// No description provided for @calibrationBadgeModel.
  ///
  /// In zh, this message translates to:
  /// **'型号基准'**
  String get calibrationBadgeModel;

  /// No description provided for @calibrationBadgePoint.
  ///
  /// In zh, this message translates to:
  /// **'标定点'**
  String get calibrationBadgePoint;

  /// No description provided for @calibrationBadgeReported.
  ///
  /// In zh, this message translates to:
  /// **'P6'**
  String get calibrationBadgeReported;

  /// No description provided for @calibrationBadgeSession.
  ///
  /// In zh, this message translates to:
  /// **'会话标定'**
  String get calibrationBadgeSession;

  /// No description provided for @calibrationBaselineHint.
  ///
  /// In zh, this message translates to:
  /// **'每台设备独立标定后覆盖此基准。标定结果有效期 30 天，到期后误差值将回落到自动估算（精度略降）。建议每月将设备放回标定点刷新一次。'**
  String get calibrationBaselineHint;

  /// No description provided for @calibrationEmptyDevices.
  ///
  /// In zh, this message translates to:
  /// **'当前牧场暂无定位设备'**
  String get calibrationEmptyDevices;

  /// No description provided for @calibrationMyDevicesTitle.
  ///
  /// In zh, this message translates to:
  /// **'我的设备（{count}）'**
  String calibrationMyDevicesTitle(int count);

  /// No description provided for @calibrationSortPendingFirst.
  ///
  /// In zh, this message translates to:
  /// **'待标定在前'**
  String get calibrationSortPendingFirst;

  /// No description provided for @calibrationDeviceLastCalibrated.
  ///
  /// In zh, this message translates to:
  /// **'上次标定：{summary}'**
  String calibrationDeviceLastCalibrated(String summary);

  /// No description provided for @calibrationNeverCalibrated.
  ///
  /// In zh, this message translates to:
  /// **'从未标定 · 使用型号基准'**
  String get calibrationNeverCalibrated;

  /// No description provided for @calibrationStartSessionBtn.
  ///
  /// In zh, this message translates to:
  /// **'开始新标定会话'**
  String get calibrationStartSessionBtn;

  /// No description provided for @calibrationStartSessionHint.
  ///
  /// In zh, this message translates to:
  /// **'把设备停到固定点，站在旁边，用手机定位即可开始'**
  String get calibrationStartSessionHint;

  /// No description provided for @calibrationSessionTitle.
  ///
  /// In zh, this message translates to:
  /// **'正在标定 · {name}（{eui}）'**
  String calibrationSessionTitle(String name, String eui);

  /// No description provided for @calibrationBadgeInProgress.
  ///
  /// In zh, this message translates to:
  /// **'进行中'**
  String get calibrationBadgeInProgress;

  /// No description provided for @calibrationLegendAnchor.
  ///
  /// In zh, this message translates to:
  /// **'锚点（手机定位）'**
  String get calibrationLegendAnchor;

  /// No description provided for @calibrationLegendFrame.
  ///
  /// In zh, this message translates to:
  /// **'设备帧（实时）'**
  String get calibrationLegendFrame;

  /// No description provided for @calibrationLegendCenter.
  ///
  /// In zh, this message translates to:
  /// **'帧群中心（测量基准）'**
  String get calibrationLegendCenter;

  /// No description provided for @calibrationLegendGuardCircle.
  ///
  /// In zh, this message translates to:
  /// **'锚点 50 m 看护圈'**
  String get calibrationLegendGuardCircle;

  /// No description provided for @calibrationStatusGood.
  ///
  /// In zh, this message translates to:
  /// **'采集良好 · 请保持设备不动'**
  String get calibrationStatusGood;

  /// No description provided for @calibrationFramesCollected.
  ///
  /// In zh, this message translates to:
  /// **'已收集 {count} 帧 · 建议至少 {min} 帧'**
  String calibrationFramesCollected(int count, int min);

  /// No description provided for @calibrationSessionElapsed.
  ///
  /// In zh, this message translates to:
  /// **'进行 {elapsed} · 剩余约 {remaining}'**
  String calibrationSessionElapsed(String elapsed, String remaining);

  /// No description provided for @calibrationCenterInRange.
  ///
  /// In zh, this message translates to:
  /// **'帧群中心距锚点 {distance} — 正常（看护圈内）'**
  String calibrationCenterInRange(String distance);

  /// No description provided for @calibrationAbortWarning.
  ///
  /// In zh, this message translates to:
  /// **'⚠ 若设备离开看护圈，会话自动作废'**
  String get calibrationAbortWarning;

  /// No description provided for @calibrationLastCheckOk.
  ///
  /// In zh, this message translates to:
  /// **'上次检测：{time} · 位置正常'**
  String calibrationLastCheckOk(String time);

  /// No description provided for @calibrationAbortBtn.
  ///
  /// In zh, this message translates to:
  /// **'放弃本次标定'**
  String get calibrationAbortBtn;

  /// No description provided for @calibrationFinishBtn.
  ///
  /// In zh, this message translates to:
  /// **'完成标定'**
  String get calibrationFinishBtn;

  /// No description provided for @calibrationResultTitle.
  ///
  /// In zh, this message translates to:
  /// **'标定完成 · {name}（{eui}）'**
  String calibrationResultTitle(String name, String eui);

  /// No description provided for @calibrationResultMeasuredLabel.
  ///
  /// In zh, this message translates to:
  /// **'本次会话测得静态误差（P90）'**
  String get calibrationResultMeasuredLabel;

  /// No description provided for @calibrationResultMetaBadge.
  ///
  /// In zh, this message translates to:
  /// **'会话标定 · {frames} 帧 · {duration}'**
  String calibrationResultMetaBadge(int frames, String duration);

  /// No description provided for @calibrationCompareTitle.
  ///
  /// In zh, this message translates to:
  /// **'与前值对比'**
  String get calibrationCompareTitle;

  /// No description provided for @calibrationCompareOldLabel.
  ///
  /// In zh, this message translates to:
  /// **'原 E（历史估算）'**
  String get calibrationCompareOldLabel;

  /// No description provided for @calibrationCompareOldModelLabel.
  ///
  /// In zh, this message translates to:
  /// **'原 E（型号基准）'**
  String get calibrationCompareOldModelLabel;

  /// No description provided for @calibrationCompareNewLabel.
  ///
  /// In zh, this message translates to:
  /// **'新 E（本次标定）'**
  String get calibrationCompareNewLabel;

  /// No description provided for @calibrationCompareReason.
  ///
  /// In zh, this message translates to:
  /// **'变化原因：原值把牛在栏内的走动算进了误差；新值只反映设备本身的定位误差。'**
  String get calibrationCompareReason;

  /// No description provided for @calibrationAlertImpactTitle.
  ///
  /// In zh, this message translates to:
  /// **'对出栏告警的影响'**
  String get calibrationAlertImpactTitle;

  /// No description provided for @calibrationRulerFenceEdge.
  ///
  /// In zh, this message translates to:
  /// **'围栏边'**
  String get calibrationRulerFenceEdge;

  /// No description provided for @calibrationRulerBufferOutside.
  ///
  /// In zh, this message translates to:
  /// **'50 m 缓冲带外'**
  String get calibrationRulerBufferOutside;

  /// No description provided for @calibrationRulerHoldLabel.
  ///
  /// In zh, this message translates to:
  /// **'暂不告警 · 可能是定位波动'**
  String get calibrationRulerHoldLabel;

  /// No description provided for @calibrationRulerOpenLabel.
  ///
  /// In zh, this message translates to:
  /// **'确认出栏 · 发出告警'**
  String get calibrationRulerOpenLabel;

  /// No description provided for @calibrationAlertImpactExplain.
  ///
  /// In zh, this message translates to:
  /// **'设备定位本身有 ±{e} m 的固有误差。牛的位置看似越界不超过 {e} m 时，先不惊动您，等下一帧位置再确认；超过 {e} m 才判定为出栏并告警。相比原来 {old} m 的门槛，真实出栏能提前约 8 倍距离被发现。'**
  String calibrationAlertImpactExplain(String e, String old);

  /// No description provided for @calibrationAlertImpactExplainToggle.
  ///
  /// In zh, this message translates to:
  /// **'查看说明'**
  String get calibrationAlertImpactExplainToggle;

  /// No description provided for @calibrationApplyBtn.
  ///
  /// In zh, this message translates to:
  /// **'应用本次标定'**
  String get calibrationApplyBtn;

  /// No description provided for @calibrationSaveOnlyBtn.
  ///
  /// In zh, this message translates to:
  /// **'仅保存不生效'**
  String get calibrationSaveOnlyBtn;

  /// No description provided for @calibrationResultInsufficientAppbarTitle.
  ///
  /// In zh, this message translates to:
  /// **'标定未完成 · {name}（{eui}）'**
  String calibrationResultInsufficientAppbarTitle(String name, String eui);

  /// No description provided for @calibrationResultInsufficientTitle.
  ///
  /// In zh, this message translates to:
  /// **'帧数不足，未能完成标定'**
  String get calibrationResultInsufficientTitle;

  /// No description provided for @calibrationResultInsufficientBody.
  ///
  /// In zh, this message translates to:
  /// **'本次会话仅收集 {count} 帧（建议至少 {min} 帧），还不足以测出设备本身的定位误差。请把设备原地停放更久后，重新发起标定。'**
  String calibrationResultInsufficientBody(int count, int min);

  /// No description provided for @calibrationResultInsufficientRetryBtn.
  ///
  /// In zh, this message translates to:
  /// **'重新标定'**
  String get calibrationResultInsufficientRetryBtn;

  /// No description provided for @thresholdOverrideTitle.
  ///
  /// In zh, this message translates to:
  /// **'预警误差调节 · {name}'**
  String thresholdOverrideTitle(String name);

  /// No description provided for @thresholdOverrideCurrentLabel.
  ///
  /// In zh, this message translates to:
  /// **'当前生效阈值'**
  String get thresholdOverrideCurrentLabel;

  /// No description provided for @thresholdOverrideBadgeSessionBased.
  ///
  /// In zh, this message translates to:
  /// **'基于会话标定'**
  String get thresholdOverrideBadgeSessionBased;

  /// No description provided for @thresholdOverrideRangeHint.
  ///
  /// In zh, this message translates to:
  /// **'调节范围：{min} – {max} m（标定值 × 0.5 – × 2.0）'**
  String thresholdOverrideRangeHint(String min, String max);

  /// No description provided for @thresholdOverrideThresholdLabel.
  ///
  /// In zh, this message translates to:
  /// **'越界告警门槛'**
  String get thresholdOverrideThresholdLabel;

  /// No description provided for @thresholdOverrideLowLabel.
  ///
  /// In zh, this message translates to:
  /// **'{min} m（更灵敏）'**
  String thresholdOverrideLowLabel(String min);

  /// No description provided for @thresholdOverrideHighLabel.
  ///
  /// In zh, this message translates to:
  /// **'{max} m（更安静）'**
  String thresholdOverrideHighLabel(String max);

  /// No description provided for @thresholdOverrideHint.
  ///
  /// In zh, this message translates to:
  /// **'默认 {defaultValue} m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。'**
  String thresholdOverrideHint(String defaultValue);

  /// No description provided for @thresholdOverrideEffectiveHint.
  ///
  /// In zh, this message translates to:
  /// **'当前生效 {value} m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。'**
  String thresholdOverrideEffectiveHint(String value);

  /// No description provided for @thresholdOverridePreviewTitle.
  ///
  /// In zh, this message translates to:
  /// **'灵敏度预览'**
  String get thresholdOverridePreviewTitle;

  /// No description provided for @thresholdOverrideRulerHold.
  ///
  /// In zh, this message translates to:
  /// **'暂不告警'**
  String get thresholdOverrideRulerHold;

  /// No description provided for @thresholdOverrideRulerOpen.
  ///
  /// In zh, this message translates to:
  /// **'出栏告警'**
  String get thresholdOverrideRulerOpen;

  /// No description provided for @thresholdOverrideSaveBtn.
  ///
  /// In zh, this message translates to:
  /// **'保存调节'**
  String get thresholdOverrideSaveBtn;

  /// No description provided for @thresholdOverrideInvalidMessage.
  ///
  /// In zh, this message translates to:
  /// **'调节已失效（设备误差已更新），请重新设置'**
  String get thresholdOverrideInvalidMessage;

  /// No description provided for @thresholdOverrideClearInvalidBtn.
  ///
  /// In zh, this message translates to:
  /// **'清除失效调节'**
  String get thresholdOverrideClearInvalidBtn;

  /// No description provided for @thresholdOverrideClearBtn.
  ///
  /// In zh, this message translates to:
  /// **'清除调节'**
  String get thresholdOverrideClearBtn;

  /// No description provided for @thresholdOverrideSaved.
  ///
  /// In zh, this message translates to:
  /// **'调节已保存'**
  String get thresholdOverrideSaved;

  /// No description provided for @thresholdOverrideCleared.
  ///
  /// In zh, this message translates to:
  /// **'调节已清除'**
  String get thresholdOverrideCleared;

  /// No description provided for @thresholdOverrideNoQuality.
  ///
  /// In zh, this message translates to:
  /// **'暂无定位质量数据，设备重算后即可调节'**
  String get thresholdOverrideNoQuality;

  /// No description provided for @navDeviceCalibration.
  ///
  /// In zh, this message translates to:
  /// **'设备校准'**
  String get navDeviceCalibration;

  /// No description provided for @calibrationOverviewCalibratedCard.
  ///
  /// In zh, this message translates to:
  /// **'已会话标定设备'**
  String get calibrationOverviewCalibratedCard;

  /// No description provided for @calibrationOverviewCalibratedSub.
  ///
  /// In zh, this message translates to:
  /// **'{names} · {place}'**
  String calibrationOverviewCalibratedSub(String names, String place);

  /// No description provided for @calibrationOverviewModelCountCard.
  ///
  /// In zh, this message translates to:
  /// **'使用型号基准'**
  String get calibrationOverviewModelCountCard;

  /// No description provided for @calibrationOverviewModelSub.
  ///
  /// In zh, this message translates to:
  /// **'{name}（{eui}）· 建议停放标定'**
  String calibrationOverviewModelSub(String name, String eui);

  /// No description provided for @calibrationOverviewPointsCard.
  ///
  /// In zh, this message translates to:
  /// **'标定点'**
  String get calibrationOverviewPointsCard;

  /// No description provided for @calibrationOverviewPointsValue.
  ///
  /// In zh, this message translates to:
  /// **'{count} 处'**
  String calibrationOverviewPointsValue(int count);

  /// No description provided for @calibrationOverviewPointsSub.
  ///
  /// In zh, this message translates to:
  /// **'{place} · 累计 {count} 次会话'**
  String calibrationOverviewPointsSub(String place, int count);

  /// No description provided for @calibrationColDevice.
  ///
  /// In zh, this message translates to:
  /// **'设备'**
  String get calibrationColDevice;

  /// No description provided for @calibrationColEffectiveE.
  ///
  /// In zh, this message translates to:
  /// **'静态 E（生效）'**
  String get calibrationColEffectiveE;

  /// No description provided for @calibrationColSource.
  ///
  /// In zh, this message translates to:
  /// **'来源'**
  String get calibrationColSource;

  /// No description provided for @calibrationColEnvelopeE.
  ///
  /// In zh, this message translates to:
  /// **'包络 E（诊断）'**
  String get calibrationColEnvelopeE;

  /// No description provided for @calibrationColLastCalibration.
  ///
  /// In zh, this message translates to:
  /// **'上次标定'**
  String get calibrationColLastCalibration;

  /// No description provided for @calibrationColHealth.
  ///
  /// In zh, this message translates to:
  /// **'健康度'**
  String get calibrationColHealth;

  /// No description provided for @qualityLayersEnvelopeSuffix.
  ///
  /// In zh, this message translates to:
  /// **'（含栏内走动）'**
  String get qualityLayersEnvelopeSuffix;

  /// No description provided for @qualityLayersEnvelopeInsufficient.
  ///
  /// In zh, this message translates to:
  /// **'—（休息窗不足）'**
  String get qualityLayersEnvelopeInsufficient;

  /// No description provided for @calibrationNever.
  ///
  /// In zh, this message translates to:
  /// **'从未'**
  String get calibrationNever;

  /// No description provided for @calibrationBadgeHealthy.
  ///
  /// In zh, this message translates to:
  /// **'正常'**
  String get calibrationBadgeHealthy;

  /// No description provided for @calibrationBadgeRecommend.
  ///
  /// In zh, this message translates to:
  /// **'建议标定'**
  String get calibrationBadgeRecommend;

  /// No description provided for @calibrationDetailLink.
  ///
  /// In zh, this message translates to:
  /// **'详情 ›'**
  String get calibrationDetailLink;

  /// No description provided for @calibrationStartLink.
  ///
  /// In zh, this message translates to:
  /// **'发起标定 ›'**
  String get calibrationStartLink;

  /// No description provided for @calibrationBadgeSessionActive.
  ///
  /// In zh, this message translates to:
  /// **'会话标定生效中'**
  String get calibrationBadgeSessionActive;

  /// No description provided for @qualityLayersStaticELabel.
  ///
  /// In zh, this message translates to:
  /// **'静态 E（引擎生效）'**
  String get qualityLayersStaticELabel;

  /// No description provided for @qualityLayersStaticEFootnote.
  ///
  /// In zh, this message translates to:
  /// **'护栏可调 {min} – {max} m · 当前默认'**
  String qualityLayersStaticEFootnote(String min, String max);

  /// No description provided for @qualityLayersEnvelopeLabel.
  ///
  /// In zh, this message translates to:
  /// **'包络 E（诊断 · median 窗 P90）'**
  String get qualityLayersEnvelopeLabel;

  /// No description provided for @qualityLayersEnvelopeFootnote.
  ///
  /// In zh, this message translates to:
  /// **'含栏内真实走动 · 不进引擎'**
  String get qualityLayersEnvelopeFootnote;

  /// No description provided for @qualityLayersBaselineLabel.
  ///
  /// In zh, this message translates to:
  /// **'型号基准'**
  String get qualityLayersBaselineLabel;

  /// No description provided for @qualityLayersBaselineFootnote.
  ///
  /// In zh, this message translates to:
  /// **'厂商 RTK 标定 · 兜底值'**
  String get qualityLayersBaselineFootnote;

  /// No description provided for @qualityLayersDistTitle.
  ///
  /// In zh, this message translates to:
  /// **'30 天休息窗散布分布（每窗 P90）'**
  String get qualityLayersDistTitle;

  /// No description provided for @qualityLayersDistSummary.
  ///
  /// In zh, this message translates to:
  /// **'{count} 窗 · 中位 {median} m · 停放窗 {min} m 以绿显示'**
  String qualityLayersDistSummary(int count, String median, String min);

  /// No description provided for @qualityLayersDistExplain.
  ///
  /// In zh, this message translates to:
  /// **'绿条（{date} 停放窗）≈ 纯传感器误差 — 会话标定即取此类窗口。橙条为佩戴时窗口（含走动），仅供诊断。'**
  String qualityLayersDistExplain(String date);

  /// No description provided for @calibrationHistoryTitle.
  ///
  /// In zh, this message translates to:
  /// **'标定会话历史'**
  String get calibrationHistoryTitle;

  /// No description provided for @calibrationHistoryColTime.
  ///
  /// In zh, this message translates to:
  /// **'时间'**
  String get calibrationHistoryColTime;

  /// No description provided for @calibrationHistoryColPoint.
  ///
  /// In zh, this message translates to:
  /// **'标定点'**
  String get calibrationHistoryColPoint;

  /// No description provided for @calibrationHistoryColFrames.
  ///
  /// In zh, this message translates to:
  /// **'帧数'**
  String get calibrationHistoryColFrames;

  /// No description provided for @calibrationHistoryColDuration.
  ///
  /// In zh, this message translates to:
  /// **'时长'**
  String get calibrationHistoryColDuration;

  /// No description provided for @calibrationHistoryColP90.
  ///
  /// In zh, this message translates to:
  /// **'结果 P90'**
  String get calibrationHistoryColP90;

  /// No description provided for @calibrationHistoryColStatus.
  ///
  /// In zh, this message translates to:
  /// **'状态'**
  String get calibrationHistoryColStatus;

  /// No description provided for @calibrationBadgeApplied.
  ///
  /// In zh, this message translates to:
  /// **'已应用'**
  String get calibrationBadgeApplied;

  /// No description provided for @calibrationBadgeVoidedInsufficient.
  ///
  /// In zh, this message translates to:
  /// **'帧数不足作废'**
  String get calibrationBadgeVoidedInsufficient;

  /// No description provided for @calibrationHistoryInsufficientFrames.
  ///
  /// In zh, this message translates to:
  /// **'不足 {min} 帧'**
  String calibrationHistoryInsufficientFrames(int min);

  /// No description provided for @calibrationAnchorTitle.
  ///
  /// In zh, this message translates to:
  /// **'确认标定锚点'**
  String get calibrationAnchorTitle;

  /// No description provided for @calibrationLat.
  ///
  /// In zh, this message translates to:
  /// **'纬度'**
  String get calibrationLat;

  /// No description provided for @calibrationLng.
  ///
  /// In zh, this message translates to:
  /// **'经度'**
  String get calibrationLng;

  /// No description provided for @calibrationAnchorLocating.
  ///
  /// In zh, this message translates to:
  /// **'正在获取手机定位…'**
  String get calibrationAnchorLocating;

  /// No description provided for @calibrationAnchorAccuracy.
  ///
  /// In zh, this message translates to:
  /// **'定位成功 · 精度约 {accuracy} m'**
  String calibrationAnchorAccuracy(String accuracy);

  /// No description provided for @calibrationAnchorPermDenied.
  ///
  /// In zh, this message translates to:
  /// **'未获得定位权限，请在系统设置中开启定位后重试'**
  String get calibrationAnchorPermDenied;

  /// No description provided for @calibrationAnchorUnavailable.
  ///
  /// In zh, this message translates to:
  /// **'暂时无法获取定位，请到空旷处或开启定位服务后重试'**
  String get calibrationAnchorUnavailable;

  /// No description provided for @calibrationAnchorHint.
  ///
  /// In zh, this message translates to:
  /// **'请把设备停在固定点，站在设备旁，确认锚点后开始'**
  String get calibrationAnchorHint;

  /// No description provided for @calibrationAnchorConfirmBtn.
  ///
  /// In zh, this message translates to:
  /// **'以当前位置开始标定'**
  String get calibrationAnchorConfirmBtn;

  /// No description provided for @calibrationPickDeviceTitle.
  ///
  /// In zh, this message translates to:
  /// **'选择要标定的设备'**
  String get calibrationPickDeviceTitle;

  /// No description provided for @calibrationPickDeviceSearchHint.
  ///
  /// In zh, this message translates to:
  /// **'搜索设备名称或 EUI 后 6 位'**
  String get calibrationPickDeviceSearchHint;

  /// No description provided for @calibrationPickDeviceNoMatch.
  ///
  /// In zh, this message translates to:
  /// **'未找到匹配的设备'**
  String get calibrationPickDeviceNoMatch;

  /// No description provided for @calibrationPickDeviceSessionActive.
  ///
  /// In zh, this message translates to:
  /// **'会话进行中'**
  String get calibrationPickDeviceSessionActive;

  /// No description provided for @calibrationSessionElapsedOnly.
  ///
  /// In zh, this message translates to:
  /// **'进行 {elapsed}'**
  String calibrationSessionElapsedOnly(String elapsed);

  /// No description provided for @calibrationCenterOutOfRange.
  ///
  /// In zh, this message translates to:
  /// **'帧群中心距锚点 {distance} — 已超出看护圈'**
  String calibrationCenterOutOfRange(String distance);

  /// No description provided for @calibrationDurationHm.
  ///
  /// In zh, this message translates to:
  /// **'{hours} 小时 {minutes} 分'**
  String calibrationDurationHm(int hours, int minutes);

  /// No description provided for @calibrationDurationH.
  ///
  /// In zh, this message translates to:
  /// **'{hours} 小时'**
  String calibrationDurationH(int hours);

  /// No description provided for @calibrationDurationM.
  ///
  /// In zh, this message translates to:
  /// **'{minutes} 分钟'**
  String calibrationDurationM(int minutes);

  /// No description provided for @calibrationAbandonedTitle.
  ///
  /// In zh, this message translates to:
  /// **'会话已作废'**
  String get calibrationAbandonedTitle;

  /// No description provided for @calibrationAbandonedLeftCircle.
  ///
  /// In zh, this message translates to:
  /// **'设备离开了锚点 50 m 看护圈，会话自动作废'**
  String get calibrationAbandonedLeftCircle;

  /// No description provided for @calibrationAbandonedTimeout.
  ///
  /// In zh, this message translates to:
  /// **'会话超过 24 小时未完成，已自动作废'**
  String get calibrationAbandonedTimeout;

  /// No description provided for @calibrationAbandonedManual.
  ///
  /// In zh, this message translates to:
  /// **'会话已手动放弃'**
  String get calibrationAbandonedManual;

  /// No description provided for @calibrationAbandonedGeneric.
  ///
  /// In zh, this message translates to:
  /// **'会话已作废'**
  String get calibrationAbandonedGeneric;

  /// No description provided for @calibrationAbandonedBackBtn.
  ///
  /// In zh, this message translates to:
  /// **'返回设备列表'**
  String get calibrationAbandonedBackBtn;

  /// No description provided for @calibrationAbortConfirmTitle.
  ///
  /// In zh, this message translates to:
  /// **'放弃本次标定？'**
  String get calibrationAbortConfirmTitle;

  /// No description provided for @calibrationAbortConfirmBody.
  ///
  /// In zh, this message translates to:
  /// **'已收集的 {count} 帧将作废，不影响已有标定结果。'**
  String calibrationAbortConfirmBody(int count);

  /// No description provided for @calibrationAbortConfirmBtn.
  ///
  /// In zh, this message translates to:
  /// **'放弃标定'**
  String get calibrationAbortConfirmBtn;

  /// No description provided for @errorCalibrationSessionNotFinishable.
  ///
  /// In zh, this message translates to:
  /// **'本次标定会话无法完成：会话不在进行中，或设备已离开看护圈'**
  String get errorCalibrationSessionNotFinishable;

  /// No description provided for @errorThresholdOutOfGuardrail.
  ///
  /// In zh, this message translates to:
  /// **'告警门槛 {meters} m 超出护栏范围（{min} – {max} m）'**
  String errorThresholdOutOfGuardrail(String meters, String min, String max);

  /// No description provided for @calibrationStatusValid.
  ///
  /// In zh, this message translates to:
  /// **'标定有效'**
  String get calibrationStatusValid;

  /// No description provided for @calibrationStatusExpired.
  ///
  /// In zh, this message translates to:
  /// **'标定已过期'**
  String get calibrationStatusExpired;

  /// No description provided for @calibrationStatusInvalidated.
  ///
  /// In zh, this message translates to:
  /// **'标定已失效'**
  String get calibrationStatusInvalidated;

  /// No description provided for @calibrationStatusMissing.
  ///
  /// In zh, this message translates to:
  /// **'未标定'**
  String get calibrationStatusMissing;

  /// No description provided for @calibrationGuideStatusLabel.
  ///
  /// In zh, this message translates to:
  /// **'标定状态'**
  String get calibrationGuideStatusLabel;

  /// No description provided for @calibrationGuideNotIngested.
  ///
  /// In zh, this message translates to:
  /// **'该设备尚未入库，无法直接绑定牲畜。请先选择「{option}」完成入库，完成标定后再重新预检并绑定。'**
  String calibrationGuideNotIngested(String option);

  /// No description provided for @calibrationGuideCalibrateFirst.
  ///
  /// In zh, this message translates to:
  /// **'该设备暂无有效标定记录。建议先完成设备校准，再绑定到牲畜。'**
  String get calibrationGuideCalibrateFirst;

  /// No description provided for @calibrationGuideGoCalibrate.
  ///
  /// In zh, this message translates to:
  /// **'去标定'**
  String get calibrationGuideGoCalibrate;

  /// No description provided for @calibrationQualityInvalidatedNotice.
  ///
  /// In zh, this message translates to:
  /// **'该设备标定已失效（更换硬件或固件升级后登记），历史标定不再参与定位误差估算，建议尽快重新标定。'**
  String get calibrationQualityInvalidatedNotice;

  /// No description provided for @calibrationQualityExpiredNotice.
  ///
  /// In zh, this message translates to:
  /// **'该设备标定已过有效期，历史标定不再参与定位误差估算，建议重新标定。'**
  String get calibrationQualityExpiredNotice;

  /// No description provided for @calibrationRecalibrateHint.
  ///
  /// In zh, this message translates to:
  /// **'建议重新标定'**
  String get calibrationRecalibrateHint;

  /// No description provided for @calibrationExpiryHint.
  ///
  /// In zh, this message translates to:
  /// **'上次标定将于 {date} 过期，届时误差值将回落到估算模式。建议在此之前重新标定。'**
  String calibrationExpiryHint(String date);

  /// No description provided for @calibrationExpiredHint.
  ///
  /// In zh, this message translates to:
  /// **'标定已过期，当前使用自动估算的误差值（精度可能低于标定值）。建议重新标定以恢复精度。'**
  String get calibrationExpiredHint;

  /// No description provided for @tileDeviceSubView.
  ///
  /// In zh, this message translates to:
  /// **'查看告警'**
  String get tileDeviceSubView;

  /// No description provided for @tileFencePhaseApproach.
  ///
  /// In zh, this message translates to:
  /// **'接近'**
  String get tileFencePhaseApproach;

  /// No description provided for @tileFencePhaseJustLeft.
  ///
  /// In zh, this message translates to:
  /// **'刚离开'**
  String get tileFencePhaseJustLeft;

  /// No description provided for @tileFencePhaseFar.
  ///
  /// In zh, this message translates to:
  /// **'远离'**
  String get tileFencePhaseFar;

  /// No description provided for @tileHealthTypeFever.
  ///
  /// In zh, this message translates to:
  /// **'发热'**
  String get tileHealthTypeFever;

  /// No description provided for @tileHealthTypeDigestive.
  ///
  /// In zh, this message translates to:
  /// **'消化'**
  String get tileHealthTypeDigestive;

  /// No description provided for @tileHealthTypeEstrus.
  ///
  /// In zh, this message translates to:
  /// **'发情'**
  String get tileHealthTypeEstrus;

  /// No description provided for @tileHealthTypeEpidemic.
  ///
  /// In zh, this message translates to:
  /// **'疫病'**
  String get tileHealthTypeEpidemic;

  /// No description provided for @tileHealthTypeAi.
  ///
  /// In zh, this message translates to:
  /// **'AI'**
  String get tileHealthTypeAi;

  /// No description provided for @tileHealthTypeCalving.
  ///
  /// In zh, this message translates to:
  /// **'分娩'**
  String get tileHealthTypeCalving;

  /// No description provided for @tileDeviceTypeOffline.
  ///
  /// In zh, this message translates to:
  /// **'离线'**
  String get tileDeviceTypeOffline;

  /// No description provided for @tileDeviceTypeLowBattery.
  ///
  /// In zh, this message translates to:
  /// **'低电'**
  String get tileDeviceTypeLowBattery;

  /// No description provided for @tileDeviceTypeTamper.
  ///
  /// In zh, this message translates to:
  /// **'防拆'**
  String get tileDeviceTypeTamper;

  /// No description provided for @tileDeviceTypeClock.
  ///
  /// In zh, this message translates to:
  /// **'时钟'**
  String get tileDeviceTypeClock;

  /// No description provided for @tileDeviceTypeLink.
  ///
  /// In zh, this message translates to:
  /// **'链路'**
  String get tileDeviceTypeLink;

  /// No description provided for @tileBreakdownMore.
  ///
  /// In zh, this message translates to:
  /// **'+{n} 类'**
  String tileBreakdownMore(int n);

  /// No description provided for @tilePresenceLabel.
  ///
  /// In zh, this message translates to:
  /// **'出场'**
  String get tilePresenceLabel;

  /// No description provided for @tilePresenceSub.
  ///
  /// In zh, this message translates to:
  /// **'离群 / 待归栏 · 点进告警中心'**
  String get tilePresenceSub;

  /// No description provided for @workbenchNeedsOnSite.
  ///
  /// In zh, this message translates to:
  /// **'待现场处理'**
  String get workbenchNeedsOnSite;

  /// No description provided for @workbenchCurrentUnread.
  ///
  /// In zh, this message translates to:
  /// **'{current} 当前告警 · {unread} 未读'**
  String workbenchCurrentUnread(Object current, Object unread);

  /// No description provided for @alertTypeDeviceOffline.
  ///
  /// In zh, this message translates to:
  /// **'设备离线'**
  String get alertTypeDeviceOffline;

  /// No description provided for @alertTypeLinkQuality.
  ///
  /// In zh, this message translates to:
  /// **'链路质量'**
  String get alertTypeLinkQuality;

  /// No description provided for @alertTypeOutlier.
  ///
  /// In zh, this message translates to:
  /// **'离群'**
  String get alertTypeOutlier;

  /// No description provided for @alertTypeReturnHome.
  ///
  /// In zh, this message translates to:
  /// **'待归栏'**
  String get alertTypeReturnHome;
}

class _AppLocalizationsDelegate
    extends LocalizationsDelegate<AppLocalizations> {
  const _AppLocalizationsDelegate();

  @override
  Future<AppLocalizations> load(Locale locale) {
    return SynchronousFuture<AppLocalizations>(lookupAppLocalizations(locale));
  }

  @override
  bool isSupported(Locale locale) =>
      <String>['en', 'zh'].contains(locale.languageCode);

  @override
  bool shouldReload(_AppLocalizationsDelegate old) => false;
}

AppLocalizations lookupAppLocalizations(Locale locale) {
  // Lookup logic when only language code is specified.
  switch (locale.languageCode) {
    case 'en':
      return AppLocalizationsEn();
    case 'zh':
      return AppLocalizationsZh();
  }

  throw FlutterError(
    'AppLocalizations.delegate failed to load unsupported locale "$locale". This is likely '
    'an issue with the localizations generation tool. Please file an issue '
    'on GitHub with a reproducible sample app and the gen-l10n configuration '
    'that was used.',
  );
}
