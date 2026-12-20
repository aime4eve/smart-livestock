import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/widgets/tb_device_wizard_sheet.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

const _eui = '00956906000fb9c4';

// Expected zh copy from lib/l10n/app_zh.arb (single source of truth for UI
// wording): calibrationGuideNotIngested interpolated with tbWizardNoLivestock,
// calibrationGuideCalibrateFirst / calibrationGuideGoCalibrate, plus the
// backend DEVICE_CALIBRATION_REQUIRED message from
// smart-livestock-server messages_zh.properties (error.deviceCalibrationRequired)
// that must surface verbatim through the ApiException passthrough.
const _notIngestedText =
    '该设备尚未入库，无法直接绑定牲畜。请先选择「暂不安装」完成入库，完成标定后再重新预检并绑定。';
const _calibrateFirstText = '该设备暂无有效标定记录。建议先完成设备校准，再绑定到牲畜。';
const _goCalibrateText = '去标定';
const _gate409Text = '设备尚未完成有效标定，无法安装: 153，请先完成标定';

/// Finite pumps only: the sheet contains animated pickers, so pumpAndSettle
/// may never return (same pattern as tb_device_wizard_feedback_test).
Future<void> _pumpWizard(
  WidgetTester tester, {
  required _FakeDevicesRepository repo,
  bool withRouter = false,
}) async {
  final router = GoRouter(
    initialLocation: '/',
    routes: [
      GoRoute(
        path: '/',
        builder: (_, __) => const Scaffold(body: SizedBox.shrink()),
      ),
      GoRoute(
        path: '/calibration',
        builder: (_, __) =>
            const Scaffold(body: Center(child: Text('CALIBRATION_PAGE'))),
      ),
    ],
  );
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        devicesRepositoryProvider.overrideWithValue(repo),
        livestockRepositoryProvider.overrideWithValue(_FakeLivestockRepository()),
        sessionControllerProvider.overrideWith(_FakeSessionController.new),
      ],
      child: withRouter
          ? MaterialApp.router(
              locale: const Locale('zh'),
              localizationsDelegates: AppLocalizations.localizationsDelegates,
              supportedLocales: AppLocalizations.supportedLocales,
              routerConfig: router,
            )
          : const MaterialApp(
              locale: Locale('zh'),
              localizationsDelegates: AppLocalizations.localizationsDelegates,
              supportedLocales: AppLocalizations.supportedLocales,
              home: Scaffold(body: TbDeviceWizardSheet()),
            ),
    ),
  );
  await tester.pump();
  if (withRouter) {
    // Open the sheet the same way the devices page does, so the guidance
    // "go" action can legitimately pop a modal route. Settle the entrance
    // animation first or the preflight tap lands on the modal barrier
    // (enterText bypasses hit-testing, taps do not).
    final context = tester.element(find.byType(Scaffold).first);
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      builder: (_) => const TbDeviceWizardSheet(),
    );
    await tester.pumpAndSettle();
  }
  await tester.enterText(find.byKey(const Key('tb-wizard-eui')), _eui);
  await tester.pump();
  await tester.tap(find.byKey(const Key('tb-wizard-preflight')));
  await tester.pump();
  await tester.pump();
}

void main() {
  testWidgets(
    'an un-ingested tracker is routed to the livestock-less provision first and stays unblocked',
    (tester) async {
      final repo = _FakeDevicesRepository(localDeviceIngested: false);
      await _pumpWizard(tester, repo: repo);

      // The P1-2 triage banner names the picker's livestock-less option.
      expect(find.byKey(const Key('calibration-guide-banner')), findsOneWidget);
      expect(find.text(_notIngestedText), findsOneWidget);
      // No "去标定" here: leaving the wizard mid-guidance would lose context.
      expect(find.byKey(const Key('calibration-guide-go')), findsNothing);

      // Advisory only — the provision action stays enabled (enforce=off must
      // not be blocked by UI).
      final provision = tester.widget<FilledButton>(
        find.byKey(const Key('tb-wizard-provision')),
      );
      expect(provision.onPressed, isNotNull);
    },
  );

  testWidgets(
    'an ingested uncalibrated tracker gets the calibrate-first guide with a working jump',
    (tester) async {
      final repo = _FakeDevicesRepository(calibrationStatus: 'MISSING');
      await _pumpWizard(tester, repo: repo, withRouter: true);

      expect(find.text(_calibrateFirstText), findsOneWidget);
      expect(find.text(_goCalibrateText), findsOneWidget);
      expect(find.byKey(const Key('calibration-guide-go')), findsOneWidget);
      // The preflight card renders the lifecycle badge.
      expect(
        find.byKey(const Key('calibration-badge-missing')),
        findsOneWidget,
      );

      await tester.ensureVisible(find.byKey(const Key('calibration-guide-go')));
      await tester.pump();
      await tester.tap(find.byKey(const Key('calibration-guide-go')));
      // The sheet exit transition and the route push need pumped frames.
      await tester.pumpAndSettle();

      // Sheet closed, calibration page pushed.
      expect(find.byType(TbDeviceWizardSheet), findsNothing);
      expect(find.text('CALIBRATION_PAGE'), findsOneWidget);
    },
  );

  testWidgets('a validly calibrated tracker shows no guidance banner', (
    tester,
  ) async {
    final repo = _FakeDevicesRepository(calibrationStatus: 'VALID');
    await _pumpWizard(tester, repo: repo);

    expect(find.byKey(const Key('calibration-guide-banner')), findsNothing);
    expect(find.byKey(const Key('calibration-badge-valid')), findsOneWidget);
  });

  testWidgets(
    'capsule candidates sit outside the gate and never see guidance',
    (tester) async {
      final repo = _FakeDevicesRepository(
        calibrationStatus: 'MISSING',
        localDeviceIngested: false,
        deviceType: 'CAPSULE',
      );
      await _pumpWizard(tester, repo: repo);

      expect(find.byKey(const Key('calibration-guide-banner')), findsNothing);
    },
  );

  testWidgets(
    'a DEVICE_CALIBRATION_REQUIRED 409 surfaces the backend i18n message verbatim',
    (tester) async {
      final repo = _FakeDevicesRepository(
        calibrationStatus: 'EXPIRED',
        provisionException: const ConflictException(
          message: _gate409Text,
          statusCode: 409,
          code: 'DEVICE_CALIBRATION_REQUIRED',
        ),
      );
      await _pumpWizard(tester, repo: repo);

      // The banner guides first, and the provision attempt falls through to
      // the backend copy (no frontend remapping for this error code).
      expect(find.text(_calibrateFirstText), findsOneWidget);
      await tester.ensureVisible(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.tap(find.byKey(const Key('tb-wizard-provision')));
      await tester.pump();
      await tester.pump();

      expect(find.text(_gate409Text), findsOneWidget);
    },
  );
}

class _FakeSessionController extends SessionController {
  @override
  AppSession build() => const AppSession.authenticated(
    role: UserRole.owner,
    accessToken: 'test-token',
    userId: 1,
    userName: 'Test User',
    phone: '13800138000',
    tenantId: 1,
    username: 'testuser',
    activeFarmId: '1',
  );
}

class _FakeLivestockRepository implements LivestockRepository {
  @override
  Future<LivestockListData> loadAll({
    int page = 1,
    int pageSize = 20,
    String? status,
    String? keyword,
  }) async => const LivestockListData(items: [], total: 0, page: 1, pageSize: 20);

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError();
}

class _FakeDevicesRepository implements DevicesRepository {
  _FakeDevicesRepository({
    this.calibrationStatus,
    this.localDeviceIngested = true,
    this.deviceType = 'TRACKER',
    this.provisionException,
  });

  /// A4 calibration status name returned by the fake preflight.
  final String? calibrationStatus;
  final bool localDeviceIngested;
  final String deviceType;
  final Object? provisionException;

  @override
  Future<TbDevicePreflight> preflightTbDevice(String eui) async => TbDevicePreflight(
    eui: eui,
    status: localDeviceIngested ? 'PENDING_INSTALLATION' : 'READY_TO_INGEST',
    nsProjectId: 89,
    nsAppId: 18,
    candidates: [
      TbDeviceCandidate(
        tbDeviceId: 'f80c52a0-a295-11f1-8ac2-9b57e1be74c1',
        tbDeviceName: eui,
        profileId: 'a687f540-3334-11f1-8ac2-9b57e1be74c1',
        profileName: '定位追踪器-OC-配置-v2',
        deviceType: deviceType,
        profileValid: true,
      ),
    ],
    latestTelemetryAt: '2026-12-20 09:31',
    localDeviceId: localDeviceIngested ? '153' : null,
    localDeviceCode: localDeviceIngested ? '153' : null,
    bindingStatus: null,
    activeInstallation: false,
    activeInstallationLivestockId: null,
    calibrationStatus: calibrationStatus,
    localDeviceIngested: localDeviceIngested,
  );

  @override
  Future<TbDeviceProvisionResult> provisionTbDevice({
    required String eui,
    String? deviceCode,
    String? deviceType,
    String? livestockId,
  }) async {
    final exception = provisionException;
    if (exception != null) throw exception;
    return TbDeviceProvisionResult(
      eui: eui,
      localDeviceId: '153',
      deviceCode: deviceCode ?? '',
      deviceStatus: 'ACTIVE',
      bindingStatus: 'RESOLVED',
      livestockId: livestockId,
      installationCreated: livestockId != null,
      deviceType: deviceType,
      firstTelemetryTrigger: 'TB_TRIGGERED',
    );
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError();
}
