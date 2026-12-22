import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/features/calibration/domain/active_session_store.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// TODO #28: the local deviceId→sessionId map feeding the M1 read-only
/// entry — persistence roundtrip, forget-on-terminal, per-device isolation.
void main() {
  late ActiveCalibrationSessionStore store;

  setUp(() {
    SharedPreferences.setMockInitialValues({});
    store = const ActiveCalibrationSessionStore();
  });

  test('remember then sessionIdFor roundtrips the id', () async {
    await store.remember(deviceId: '12', sessionId: '101');

    expect(await store.sessionIdFor('12'), '101');
  });

  test('unknown device resolves to null (falls back to the M4 entry)',
      () async {
    expect(await store.sessionIdFor('404'), isNull);
  });

  test('forget drops the mapping so a later session cannot hit the old id',
      () async {
    await store.remember(deviceId: '12', sessionId: '101');
    await store.forget('12');

    expect(await store.sessionIdFor('12'), isNull);
  });

  test('mappings are per-device — one remember never leaks to another row',
      () async {
    await store.remember(deviceId: '12', sessionId: '101');
    await store.remember(deviceId: '13', sessionId: '205');

    expect(await store.sessionIdFor('12'), '101');
    expect(await store.sessionIdFor('13'), '205');

    await store.forget('12');
    expect(await store.sessionIdFor('12'), isNull);
    expect(await store.sessionIdFor('13'), '205');
  });

  test('a newer remember overwrites the previous session id for the device',
      () async {
    await store.remember(deviceId: '12', sessionId: '101');
    await store.remember(deviceId: '12', sessionId: '330');

    expect(await store.sessionIdFor('12'), '330');
  });
}
