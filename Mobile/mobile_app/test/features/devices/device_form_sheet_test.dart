import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/widgets/device_form_sheet.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

Widget _wrap(DeviceItem? existing) => ProviderScope(
  child: MaterialApp(
    locale: const Locale('zh'),
    localizationsDelegates: AppLocalizations.localizationsDelegates,
    supportedLocales: AppLocalizations.supportedLocales,
    home: Scaffold(body: DeviceFormSheet(existing: existing)),
  ),
);

DeviceItem _device({String? devEui}) => DeviceItem(
  id: '42',
  name: 'TB-01',
  type: DeviceType.rumenCapsule,
  status: DeviceStatus.online,
  boundLivestockCode: 'HKT01',
  devEui: devEui,
);

void main() {
  // F3 (#67): edit mode must backfill devEui so saving without retyping it
  // cannot wipe the stored EUI (payload omits the field when blank).
  testWidgets('edit mode backfills devEui into the form field', (
    tester,
  ) async {
    await tester.pumpWidget(_wrap(_device(devEui: '70b3d57ed0069a12')));
    await tester.pump();

    final field = tester.widget<TextField>(
      find.byKey(const Key('device-form-devEui')),
    );
    expect(field.controller!.text, '70b3d57ed0069a12');
  });

  testWidgets('create mode leaves devEui empty and resets type to default', (
    tester,
  ) async {
    await tester.pumpWidget(_wrap(null));
    await tester.pump();

    final field = tester.widget<TextField>(
      find.byKey(const Key('device-form-devEui')),
    );
    expect(field.controller!.text, isEmpty);

    final element = tester.element(find.byType(DeviceFormSheet));
    final container = ProviderScope.containerOf(element);
    expect(container.read(deviceFormTypeProvider), DeviceType.gps);
  });

  // F1 (#67): type switching is Riverpod-managed (no setState).
  testWidgets('type segment switch updates Riverpod state and selection', (
    tester,
  ) async {
    await tester.pumpWidget(_wrap(null));
    await tester.pump();

    final element = tester.element(find.byType(DeviceFormSheet));
    final container = ProviderScope.containerOf(element);

    await tester.tap(find.text('耳标'));
    await tester.pump();

    expect(container.read(deviceFormTypeProvider), DeviceType.earTag);
    final segment = tester.widget<SegmentedButton<DeviceType>>(
      find.byType(SegmentedButton<DeviceType>),
    );
    expect(segment.selected, {DeviceType.earTag});
  });

  // F1 (#67): submitting flag is Riverpod-managed and disables the button.
  testWidgets('submitting state disables the confirm button', (tester) async {
    await tester.pumpWidget(_wrap(null));
    await tester.pump();

    final element = tester.element(find.byType(DeviceFormSheet));
    final container = ProviderScope.containerOf(element);

    expect(
      tester.widget<FilledButton>(
        find.byKey(const Key('device-form-submit')),
      ).onPressed,
      isNotNull,
    );

    container.read(deviceFormSubmittingProvider.notifier).set(true);
    await tester.pump();

    expect(
      tester.widget<FilledButton>(
        find.byKey(const Key('device-form-submit')),
      ).onPressed,
      isNull,
    );
  });
}
