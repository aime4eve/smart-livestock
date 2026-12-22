import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_exception.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/active_session_store.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/calibration_models.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_controller.dart';
import 'package:hkt_livestock_agentic/features/calibration/presentation/calibration_session_controller.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_calibration_repositories.dart';

void main() {
  late FakeCalibrationRepository repo;

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    // The controllers write the TODO #28 deviceId→sessionId map through the
    // real store — backed by the official SharedPreferences mock here.
    SharedPreferences.setMockInitialValues({});
    repo = FakeCalibrationRepository(
      createdSession: calibrationSessionJson(id: 101, deviceId: 1),
    );
  });

  ProviderContainer setupContainer() {
    return ProviderContainer(overrides: [
      calibrationRepositoryProvider.overrideWithValue(repo),
    ]);
  }

  group('CalibrationSessionCreationController', () {
    test('createSession success resolves the created detail', () async {
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionCreationControllerProvider, (_, __) {});

      await container
          .read(calibrationSessionCreationControllerProvider.future);

      final created = await container
          .read(calibrationSessionCreationControllerProvider.notifier)
          .createSession(
            deviceId: '1',
            anchorLat: 28.228,
            anchorLng: 112.94,
          );

      expect(created, isNotNull);
      expect(created!.id, '101');
      expect(created.deviceId, '1');
      expect(created.anchorLat, 28.228);
      expect(created.isInProgress, isTrue);
      expect(repo.createCallCount, 1);
      // The controller state carries the same detail for the page.
      expect(
        container.read(calibrationSessionCreationControllerProvider).value,
        same(created),
      );
      // TODO #28: the created pair is remembered so the M1 row tap can
      // resolve the read-only M2 entry later.
      expect(
        await container
            .read(activeCalibrationSessionStoreProvider)
            .sessionIdFor('1'),
        '101',
      );
      sub.close();
    });

    test('createSession failure returns null and keeps the error on state',
        () async {
      repo.createError = Exception('create failed');
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionCreationControllerProvider, (_, __) {});

      await container
          .read(calibrationSessionCreationControllerProvider.future);

      final created = await container
          .read(calibrationSessionCreationControllerProvider.notifier)
          .createSession(
            deviceId: '1',
            anchorLat: 28.228,
            anchorLng: 112.94,
          );

      expect(created, isNull);
      expect(
        container.read(calibrationSessionCreationControllerProvider).hasError,
        isTrue,
      );
      sub.close();
    });
  });

  group('CalibrationSessionController', () {
    test('build loads the session detail', () async {
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 3),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      final detail =
          await container.read(calibrationSessionControllerProvider('101').future);

      expect(detail.id, '101');
      expect(detail.frameCount, 3);
      expect(repo.loadSessionCallCount, 1);
      sub.close();
    });

    test('refreshStats updates the stats and reports success', () async {
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 3, anchorDistanceM: 4),
        calibrationSessionJson(
          id: 101,
          frameCount: 12,
          anchorDistanceM: 5.5,
          basisLat: 28.22803,
          basisLng: 112.94002,
        ),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      final ok = await container
          .read(calibrationSessionControllerProvider('101').notifier)
          .refreshStats();

      expect(ok, isTrue);
      expect(
        container.read(calibrationSessionControllerProvider('101')).value!.frameCount,
        12,
      );
      expect(repo.loadSessionCallCount, 2);
      sub.close();
    });

    test('refreshStats failure keeps the previous stats and reports failure',
        () async {
      // First GET succeeds, the rest fail (flaky link injection).
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 3),
      ];
      repo.failLoadSessionAfter = 1;
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      final ok = await container
          .read(calibrationSessionControllerProvider('101').notifier)
          .refreshStats();

      expect(ok, isFalse);
      // Previous data survives the failed poll — the in-progress page must
      // not blank on a flaky link.
      expect(
        container.read(calibrationSessionControllerProvider('101')).value!.frameCount,
        3,
      );
      sub.close();
    });

    test('poll flips the state to ABANDONED when the GET says so', () async {
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 3),
        calibrationSessionJson(
          id: 101,
          frameCount: 3,
          status: 'ABANDONED',
          abortReason: 'LEFT_ANCHOR_RADIUS',
          endedAt: '2026-12-19T08:12:00Z',
        ),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      expect(
        container.read(calibrationSessionControllerProvider('101')).value!.isInProgress,
        isTrue,
      );

      await container
          .read(calibrationSessionControllerProvider('101').notifier)
          .refreshStats();

      final detail =
          container.read(calibrationSessionControllerProvider('101')).value!;
      expect(detail.isAbandoned, isTrue);
      expect(detail.abortReason, 'LEFT_ANCHOR_RADIUS');
      sub.close();
    });

    test('abandon flips the state to the ABANDONED detail', () async {
      // The anchor flow had remembered this session; abandon must drop it.
      SharedPreferences.setMockInitialValues({
        'calibration.activeSession.1': '101',
      });
      repo.abandonedSession = calibrationSessionJson(
        id: 101,
        frameCount: 3,
        status: 'ABANDONED',
        abortReason: 'MANUAL',
        endedAt: '2026-12-19T08:05:00Z',
      );
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 3),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      await container
          .read(calibrationSessionControllerProvider('101').notifier)
          .abandon();

      final detail =
          container.read(calibrationSessionControllerProvider('101')).value!;
      expect(detail.isAbandoned, isTrue);
      expect(detail.abortReason, 'MANUAL');
      expect(repo.abandonCallCount, 1);
      // TODO #28: the terminal verdict drops the M1-entry mapping.
      expect(
        await container
            .read(activeCalibrationSessionStoreProvider)
            .sessionIdFor('1'),
        isNull,
      );
      sub.close();
    });

    test('abandon rethrows so the page can surface the error', () async {
      repo.abandonError = Exception('abandon failed');
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 3),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      await expectLater(
        container
            .read(calibrationSessionControllerProvider('101').notifier)
            .abandon(),
        throwsException,
      );
      // State stays IN_PROGRESS after a failed abandon.
      expect(
        container.read(calibrationSessionControllerProvider('101')).value!.isInProgress,
        isTrue,
      );
      sub.close();
    });

    test('finish returns the COMPLETED detail and updates the state',
        () async {
      // TODO #28: a remembered M1-entry mapping is dropped on the terminal
      // verdict so the row cannot reopen the finished session read-only.
      SharedPreferences.setMockInitialValues({
        'calibration.activeSession.1': '101',
      });
      repo.finishedSession = calibrationSessionJson(
        id: 101,
        frameCount: 28,
        status: 'COMPLETED',
        eP90M: 9.9,
        endedAt: '2026-12-19T12:00:00Z',
      );
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 20),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      final routed = await container
          .read(calibrationSessionControllerProvider('101').notifier)
          .finish();

      expect(repo.finishCallCount, 1);
      expect(routed, isNotNull);
      expect(routed!.status, CalibrationSessionStatus.completed);
      expect(routed.eP90M, 9.9);
      expect(
        container.read(calibrationSessionControllerProvider('101')).value!.status,
        CalibrationSessionStatus.completed,
      );
      // TODO #28: the mapping is gone after the terminal verdict.
      expect(
        await container
            .read(activeCalibrationSessionStoreProvider)
            .sessionIdFor('1'),
        isNull,
      );
      sub.close();
    });

    test('finish returns the INSUFFICIENT detail for too few frames',
        () async {
      repo.finishedSession = calibrationSessionJson(
        id: 101,
        frameCount: 12,
        status: 'INSUFFICIENT',
        endedAt: '2026-12-19T12:00:00Z',
      );
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 12),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      final routed = await container
          .read(calibrationSessionControllerProvider('101').notifier)
          .finish();

      expect(routed, isNotNull);
      expect(routed!.status, CalibrationSessionStatus.insufficient);
      sub.close();
    });

    test('finish 409 re-GETs: ABANDONED verdict returns null (stay here), '
        'COMPLETED verdict routes to M3', () async {
      repo.finishError = const ConflictException(message: 'not finishable');
      repo.sessionDetailQueue = [
        calibrationSessionJson(id: 101, frameCount: 20),
        // Re-GET #1: the session had already been voided.
        calibrationSessionJson(
          id: 101,
          frameCount: 20,
          status: 'ABANDONED',
          abortReason: 'SESSION_TIMEOUT',
        ),
        // Re-GET #2 (second test call): completed elsewhere.
        calibrationSessionJson(
          id: 101,
          frameCount: 26,
          status: 'COMPLETED',
          eP90M: 11.2,
        ),
      ];
      final container = setupContainer();
      addTearDown(container.dispose);
      final sub = container.listen(
          calibrationSessionControllerProvider('101'), (_, __) {});

      await container.read(calibrationSessionControllerProvider('101').future);
      final notifier = container
          .read(calibrationSessionControllerProvider('101').notifier);

      final abandoned = await notifier.finish();
      expect(abandoned, isNull);
      expect(
        container.read(calibrationSessionControllerProvider('101')).value!.isAbandoned,
        isTrue,
      );

      final completed = await notifier.finish();
      expect(completed, isNotNull);
      expect(completed!.status, CalibrationSessionStatus.completed);
      expect(completed.eP90M, 11.2);
      expect(repo.loadSessionCallCount, 3);
      sub.close();
    });
  });
}
