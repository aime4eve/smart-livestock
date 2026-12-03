import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:latlong2/latlong.dart';
import 'package:hkt_livestock_agentic/core/models/view_state.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_item.dart';
import 'package:hkt_livestock_agentic/features/fence/domain/fence_repository.dart';
import 'package:hkt_livestock_agentic/features/fence/presentation/fence_controller.dart';

/// Review fix on the trajectory-drawer fence cache (ensureLoaded entry):
/// when a reload fails after fences were already loaded (e.g. the network
/// drops while the drawer is open), the controller must KEEP the in-memory
/// fences and only flip the view state to error — wiping the list also
/// blanks the fence layer inside the open drawer and empties the fence page.
/// A first-load failure (no data yet) still yields an empty list in error
/// state, same as before.

void main() {
  Future<void> waitFor(bool Function() condition) async {
    for (var i = 0; i < 100 && !condition(); i++) {
      await Future<void>.delayed(const Duration(milliseconds: 10));
    }
  }

  FenceItem fence(String id) => FenceItem(
        id: id,
        name: '放牧区$id',
        type: FenceType.rectangle,
        alarmEnabled: false,
        active: true,
        areaHectares: 1,
        livestockCount: 0,
        colorValue: 0xFF4C9A5F,
        points: const [
          LatLng(28.0, 112.0),
          LatLng(28.0, 112.1),
          LatLng(28.1, 112.1),
          LatLng(28.1, 112.0),
        ],
      );

  test('ensureLoaded 失败时保留已加载的围栏，仅置错误态', () async {
    final repo = _ScriptedRepo([
      () async => [fence('a'), fence('b')],
      () async => throw Exception('network lost'),
    ]);
    final container = ProviderContainer(
      overrides: [fenceRepositoryProvider.overrideWithValue(repo)],
    );
    addTearDown(container.dispose);

    container.read(fenceControllerProvider);
    final controller = container.read(fenceControllerProvider.notifier);
    await waitFor(
      () => container.read(fenceControllerProvider).fences.length == 2,
    );
    expect(container.read(fenceControllerProvider).viewState, ViewState.normal);

    await controller.ensureLoaded();

    final state = container.read(fenceControllerProvider);
    expect(state.fences.map((f) => f.id), ['a', 'b']);
    expect(state.viewState, ViewState.error);
    expect(state.message, isNotNull);
  });

  test('首次加载失败时围栏为空且为错误态', () async {
    final repo = _ScriptedRepo([
      () async => throw Exception('network lost'),
    ]);
    final container = ProviderContainer(
      overrides: [fenceRepositoryProvider.overrideWithValue(repo)],
    );
    addTearDown(container.dispose);

    container.read(fenceControllerProvider);
    await waitFor(
      () => container.read(fenceControllerProvider).viewState == ViewState.error,
    );

    final state = container.read(fenceControllerProvider);
    expect(state.fences, isEmpty);
    expect(state.viewState, ViewState.error);
  });
}

/// Queue-driven fake: each loadAll() call consumes the next scripted step,
/// so the test can model "first load succeeds, second load throws".
class _ScriptedRepo implements FenceRepository {
  _ScriptedRepo(this._script);
  final List<Future<List<FenceItem>> Function()> _script;
  int _calls = 0;

  @override
  Future<List<FenceItem>> loadAll() => _script[_calls++]();

  @override
  Future<FenceItem> loadDetail(String id) async => throw UnimplementedError();
  @override
  Future<FenceItem> create(Map<String, dynamic> body) async =>
      throw UnimplementedError();
  @override
  Future<FenceItem> update(String id, Map<String, dynamic> body) async =>
      throw UnimplementedError();
  @override
  Future<void> delete(String id) async => throw UnimplementedError();
  @override
  Future<FenceItem> forceUpdate(String fenceId, Map<String, dynamic> body) async =>
      throw UnimplementedError();
}
