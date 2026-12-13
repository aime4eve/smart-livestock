import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:hkt_livestock_agentic/core/models/core_models.dart';
import 'package:hkt_livestock_agentic/core/theme/app_spacing.dart';
import 'package:hkt_livestock_agentic/features/devices/presentation/devices_controller.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:hkt_livestock_agentic/core/api/error_message.dart';

/// F1 (#67): form-local UI state moved from setState to Riverpod
/// (Mobile convention: no setState in Consumer widgets).
class DeviceFormTypeNotifier extends Notifier<DeviceType> {
  @override
  DeviceType build() => DeviceType.gps;

  void select(DeviceType type) => state = type;
}

final deviceFormTypeProvider = NotifierProvider<DeviceFormTypeNotifier, DeviceType>(
  DeviceFormTypeNotifier.new,
);

class DeviceFormSubmittingNotifier extends Notifier<bool> {
  @override
  bool build() => false;

  void set(bool value) => state = value;
}

final deviceFormSubmittingProvider =
    NotifierProvider<DeviceFormSubmittingNotifier, bool>(
      DeviceFormSubmittingNotifier.new,
    );

class DeviceFormSheet extends ConsumerStatefulWidget {
  const DeviceFormSheet({super.key, this.existing});

  final DeviceItem? existing;

  @override
  ConsumerState<DeviceFormSheet> createState() => _DeviceFormSheetState();
}

class _DeviceFormSheetState extends ConsumerState<DeviceFormSheet> {
  late final TextEditingController _codeCtrl;
  late final TextEditingController _euiCtrl;
  bool get _isEdit => widget.existing != null;

  @override
  void initState() {
    super.initState();
    // F3 (#67): seed the devEui field with the existing value so a blind
    // "save" in edit mode cannot wipe the stored EUI by omitting it.
    _codeCtrl = TextEditingController(text: widget.existing?.name ?? '');
    _euiCtrl = TextEditingController(text: widget.existing?.devEui ?? '');
    // Provider writes are not allowed while the tree is building — defer
    // the per-open reset to a microtask.
    Future.microtask(() {
      if (!mounted) return;
      ref
          .read(deviceFormTypeProvider.notifier)
          .select(widget.existing?.type ?? DeviceType.gps);
    });
  }

  @override
  void dispose() {
    _codeCtrl.dispose();
    _euiCtrl.dispose();
    super.dispose();
  }

  String _typeToApi(DeviceType t) => switch (t) {
    DeviceType.gps => 'TRACKER',
    DeviceType.rumenCapsule => 'CAPSULE',
    DeviceType.earTag => 'EAR_TAG',
  };

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    return Padding(
      padding: EdgeInsets.only(
        bottom: MediaQuery.of(context).viewInsets.bottom,
      ),
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(AppSpacing.lg),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Center(
              child: Container(
                width: 40, height: 4,
                decoration: BoxDecoration(
                  color: Colors.grey[300],
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            Text(
              _isEdit ? l10n.deviceEditTitle : l10n.deviceRegisterTitle,
              style: Theme.of(context).textTheme.titleLarge,
            ),
            const SizedBox(height: AppSpacing.lg),
            // Code
            TextField(
              key: const Key('device-form-code'),
              controller: _codeCtrl,
              decoration: InputDecoration(
                labelText: l10n.deviceFormFieldCode,
                border: const OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: AppSpacing.md),
            // Type
            SegmentedButton<DeviceType>(
              segments: [
                ButtonSegment(value: DeviceType.gps, label: Text(l10n.deviceTypeGps)),
                ButtonSegment(value: DeviceType.rumenCapsule, label: Text(l10n.deviceTypeRumenCapsule)),
                ButtonSegment(value: DeviceType.earTag, label: Text(l10n.deviceTypeEarTag)),
              ],
              selected: {ref.watch(deviceFormTypeProvider)},
              onSelectionChanged: _isEdit
                  ? null
                  : (s) =>
                        ref.read(deviceFormTypeProvider.notifier).select(s.first),
            ),
            const SizedBox(height: AppSpacing.md),
            // devEui
            TextField(
              key: const Key('device-form-devEui'),
              controller: _euiCtrl,
              decoration: InputDecoration(
                labelText: l10n.deviceFormFieldDevEui,
                border: const OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: AppSpacing.lg),
            // Actions
            Row(
              children: [
                Expanded(
                  child: TextButton(
                    onPressed: () => Navigator.of(context).pop(),
                    child: Text(l10n.commonCancel),
                  ),
                ),
                const SizedBox(width: AppSpacing.md),
                Expanded(
                  child: FilledButton(
                    key: const Key('device-form-submit'),
                    onPressed: ref.watch(deviceFormSubmittingProvider)
                        ? null
                        : _submit,
                    child: ref.watch(deviceFormSubmittingProvider)
                        ? const SizedBox(height: 20, width: 20, child: CircularProgressIndicator(strokeWidth: 2))
                        : Text(l10n.commonConfirm),
                  ),
                ),
              ],
            ),
            const SizedBox(height: AppSpacing.lg),
          ],
        ),
      ),
    );
  }

  Future<void> _submit() async {
    final l10n = AppLocalizations.of(context)!;
    ref.read(deviceFormSubmittingProvider.notifier).set(true);
    final body = <String, dynamic>{
      'deviceCode': _codeCtrl.text.trim(),
      'deviceType': _typeToApi(ref.read(deviceFormTypeProvider)),
      if (_euiCtrl.text.trim().isNotEmpty) 'devEui': _euiCtrl.text.trim(),
    };
    try {
      final repo = ref.read(devicesRepositoryProvider);
      if (_isEdit) {
        await repo.update(widget.existing!.id, body);
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(l10n.deviceUpdateSuccess)));
          Navigator.of(context).pop();
        }
      } else {
        await repo.create(body);
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(l10n.deviceRegisterSuccess)));
          Navigator.of(context).pop();
        }
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(userFacingErrorMessage(e, l10n))));
      }
    } finally {
      if (mounted) {
        ref.read(deviceFormSubmittingProvider.notifier).set(false);
      }
    }
  }
}
