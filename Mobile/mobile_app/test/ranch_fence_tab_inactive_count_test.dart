import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:latlong2/latlong.dart';

import 'package:hkt_livestock_agentic/app/session/app_session.dart';
import 'package:hkt_livestock_agentic/app/session/session_controller.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/fence_validation/presentation/fence_validation_controller.dart';
import 'package:hkt_livestock_agentic/features/ranch/domain/ranch_models.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/ranch_fence_tab.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

import 'features/fence_validation/fake_fence_validation_repository.dart';

RanchFenceData _fence(String id, String name, {required bool active}) {
  final fence = RanchFenceData(
    id: id,
    name: name,
    active: active,
    type: 'POLYGON',
    colorValue: 0xFF4C9A5F,
    points: const [
      LatLng(28.0, 112.0),
      LatLng(28.01, 112.0),
      LatLng(28.01, 112.01),
    ],
    areaHectares: 1,
    // Backend ships 0 for inactive fences (issue #35): the counter returns
    // zero there, so the card must not read it as "0 inside".
    livestockCount: active ? 3 : 0,
    version: 1,
  );
  return fence;
}

Widget _wrap(Widget child) => ProviderScope(
  overrides: [
    initialSessionProvider.overrideWithValue(
      const AppSession.authenticated(
        role: UserRole.owner,
        accessToken: 'test-token',
        activeFarmId: '7',
      ),
    ),
    fenceValidationRepositoryProvider.overrideWithValue(
      FakeFenceValidationRepository(),
    ),
  ],
  child: MaterialApp(
    localizationsDelegates: const [AppLocalizations.delegate],
    supportedLocales: const [Locale('en'), Locale('zh')],
    home: Scaffold(body: child),
  ),
);

Widget _tab({
  String? selectedFenceId,
  void Function(String)? onFenceSelected,
}) => SingleChildScrollView(
  child: RanchFenceTab(
    fences: [
      _fence('f1', 'Zone A', active: true),
      _fence('f2', 'Zone B', active: false),
    ],
    alerts: const [],
    noGpsCount: 0,
    outsideFenceCount: 0,
    noPositionCodes: const [],
    totalLivestock: 5,
    fenceUnread: 0,
    fenceStatusMap: const {},
    livestockMarkers: const [],
    selectedFenceId: selectedFenceId,
    onFenceSelected: onFenceSelected ?? (_) {},
  ),
);

void main() {
  testWidgets('inactive fence card shows "not counted", never "0 in fence"', (
    tester,
  ) async {
    await tester.pumpWidget(_wrap(_tab()));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    final l10n = AppLocalizations.of(
      tester.element(find.byType(RanchFenceTab)),
    )!;

    // Positive control: the active card still reports its count.
    expect(find.textContaining(l10n.ranchFenceInFenceCount(3)), findsOneWidget);
    // Issue #35: the inactive card must not render a misleading zero count…
    expect(find.textContaining(l10n.ranchFenceInFenceCount(0)), findsNothing);
    // …and must show the dedicated "not counted" label instead.
    expect(
      find.textContaining(l10n.ranchFenceInFenceCountInactive),
      findsOneWidget,
    );

    // Detail card (opened by selecting the fence) shows the same label as
    // the "in fence" value instead of "0". (The alerts summary tile shows a
    // bare "0" by design, so absence is asserted on the count phrase.)
    await tester.pumpWidget(_wrap(_tab(selectedFenceId: 'f2')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(find.text(l10n.ranchFenceInFenceCountInactive), findsOneWidget);
    expect(find.textContaining(l10n.ranchFenceInFenceCount(0)), findsNothing);
  });
}
