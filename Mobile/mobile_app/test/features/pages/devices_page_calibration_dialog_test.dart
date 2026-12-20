import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/devices/domain/devices_repository.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';
import 'package:hkt_livestock_agentic/features/pages/devices_page.dart';
import 'package:hkt_livestock_agentic/features/livestock/domain/livestock_repository.dart';
import 'package:hkt_livestock_agentic/features/livestock/presentation/livestock_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Expected zh copy from lib/l10n/app_zh.arb (single source of truth for UI
// wording): calibrationGuideCalibrateFirst / calibrationGuideGoCalibrate.
const _calibrateFirstText = '该设备暂无有效标定记录。建议先完成设备校准，再绑定到牲畜。';
const _goCalibrateText = '去标定';

Widget _buildApp(List<DeviceItem> devices) {
  final router = GoRouter(
    initialLocation: '/',
    routes: [
      GoRoute(
        path: '/',
        builder: (_, __) => const DevicesPage(),
      ),
      GoRoute(
        path: '/calibration',
        builder: (_, __) =>
            const Scaffold(body: Center(child: Text('CALIBRATION_PAGE'))),
      ),
    ],
  );
  return ProviderScope(
    overrides: [
      devicesRepositoryProvider.overrideWithValue(_FakeDevicesRepository(devices)),
      livestockRepositoryProvider.overrideWithValue(_FakeLivestockRepository()),
      sessionControllerProvider.overrideWith(_FakeSessionController.new),
    ],
    child: MaterialApp.router(
      locale: const Locale('zh'),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: AppLocalizations.supportedLocales,
      routerConfig: router,
    ),
  );
}

Future<void> _openInstallDialog(WidgetTester tester) async {
  await tester.pumpWidget(_buildApp(const [_uncalibratedTracker]));
  await tester.pumpAndSettle();
  await tester.ensureVisible(find.byKey(const Key('device-install-7')));
  await tester.pumpAndSettle();
  await tester.tap(find.byKey(const Key('device-install-7')));
  await tester.pumpAndSettle();
}

const _uncalibratedTracker = DeviceItem(
  id: '7',
  name: 'TRK-007',
  type: DeviceType.gps,
  status: DeviceStatus.online,
  boundLivestockCode: '',
  lifecycleStatus: 'ACTIVE',
  calibrationStatus: 'EXPIRED',
);

void main() {
  testWidgets(
    'the install dialog of an uncalibrated tracker shows the badge and the calibrate-first guide',
    (tester) async {
      await _openInstallDialog(tester);

      expect(find.byKey(const Key('install-device-dialog')), findsOneWidget);
      // The badge renders on the tile behind AND in the dialog title; scope
      // the expectation to the dialog itself.
      expect(
        find.descendant(
          of: find.byType(AlertDialog),
          matching: find.byKey(const Key('calibration-badge-expired')),
        ),
        findsOneWidget,
      );
      expect(find.byKey(const Key('calibration-guide-banner')), findsOneWidget);
      expect(find.text(_calibrateFirstText), findsOneWidget);
      expect(find.text(_goCalibrateText), findsOneWidget);
    },
  );

  testWidgets(
    'the guide jump closes the dialog and pushes the calibration route',
    (tester) async {
      await _openInstallDialog(tester);

      await tester.tap(find.byKey(const Key('calibration-guide-go')));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('install-device-dialog')), findsNothing);
      expect(find.text('CALIBRATION_PAGE'), findsOneWidget);
    },
  );

  testWidgets(
    'a validly calibrated device installs without any guidance banner',
    (tester) async {
      const calibrated = DeviceItem(
        id: '7',
        name: 'TRK-007',
        type: DeviceType.gps,
        status: DeviceStatus.online,
        boundLivestockCode: '',
        lifecycleStatus: 'ACTIVE',
        calibrationStatus: 'VALID',
      );
      await tester.pumpWidget(_buildApp(const [calibrated]));
      await tester.pumpAndSettle();
      await tester.ensureVisible(find.byKey(const Key('device-install-7')));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('device-install-7')));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('install-device-dialog')), findsOneWidget);
      expect(
        find.descendant(
          of: find.byType(AlertDialog),
          matching: find.byKey(const Key('calibration-badge-valid')),
        ),
        findsOneWidget,
      );
      expect(find.byKey(const Key('calibration-guide-banner')), findsNothing);
    },
  );

  testWidgets(
    'a capsule device installs without calibration guidance (outside the gate)',
    (tester) async {
      const capsule = DeviceItem(
        id: '7',
        name: 'CAP-007',
        type: DeviceType.rumenCapsule,
        status: DeviceStatus.online,
        boundLivestockCode: '',
        lifecycleStatus: 'ACTIVE',
        calibrationStatus: 'EXPIRED',
      );
      await tester.pumpWidget(_buildApp(const [capsule]));
      await tester.pumpAndSettle();
      await tester.ensureVisible(find.byKey(const Key('device-install-7')));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('device-install-7')));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('install-device-dialog')), findsOneWidget);
      expect(
        find.byWidgetPredicate(
          (w) => w.key?.toString().contains('calibration-badge') ?? false,
        ),
        findsNothing,
      );
      expect(find.byKey(const Key('calibration-guide-banner')), findsNothing);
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
  _FakeDevicesRepository(this.devices);

  final List<DeviceItem> devices;

  @override
  Future<DevicesListData> loadDevices({
    int page = 1,
    int pageSize = 20,
    String? keyword,
    bool? unboundOnly,
  }) async => DevicesListData(
    items: devices,
    total: devices.length,
    page: page,
    pageSize: pageSize,
  );

  @override
  Future<List<Installation>> loadInstallations({
    int? pageSize,
    String? livestockId,
  }) async => const [];

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError();
}
