import 'dart:io' show File;

import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter/services.dart' show ByteData, FontLoader;
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/models/subscription_tier.dart';
import 'package:hkt_livestock_agentic/features/subscription/domain/subscription_repository.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/subscription_controller.dart';
import 'package:hkt_livestock_agentic/features/subscription/presentation/widgets/subscription_status_card.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';

// Issue #168: SubscriptionStatusCard's badge showed the raw backend status
// code (e.g. RENEWAL_FAILED) for any status outside trial/active/cancelled/
// expired, and the renew/cancel actions never rendered because isActive
// compared lowercase values against the raw uppercase backend value.
// The model now normalizes status to lowercase; these tests feed the
// backend-shaped uppercase payloads through fromJson and assert the English
// badge labels plus the restored renew/cancel visibility.

SubscriptionStatus _statusFrom(String rawStatus) => SubscriptionStatus.fromJson({
      'id': 1,
      'tenantId': 1,
      'tier': 'PREMIUM',
      'status': rawStatus,
      'trialEndsAt': '2026-06-01T00:00:00.000Z',
      'currentPeriodEnd': '2026-06-30T00:00:00.000Z',
      'livestockCount': 12,
      'livestockCap': 99,
      'currency': 'USD',
    });

class _FakeRepo implements SubscriptionRepository {
  _FakeRepo(this._status);

  final SubscriptionStatus _status;

  @override
  Future<SubscriptionStatus> loadCurrent() async => _status;

  @override
  Future<List<PlanInfo>> loadPlans() async => const [];

  @override
  Future<SubscriptionStatus> checkout(
          {required String tier, required int livestockCount}) async =>
      _status;

  @override
  Future<SubscriptionStatus> changeTier(String tier) async => _status;

  @override
  Future<void> cancel() async {}

  @override
  Future<SubscriptionUsage> loadUsage() async =>
      SubscriptionUsage(livestockCount: _status.livestockCount);
}

/// Loads the same real font faces the alert workbench test uses, so the
/// no-wrap assertions below measure actual glyph widths instead of the Ahem
/// test font (which is wider than production fonts and would produce false
/// failures).
Future<void> _ensureActionFonts() {
  Future<void> loadFont(String family, List<String> paths) async {
    final loader = FontLoader(family);
    for (final path in paths) {
      final bytes = await File(path).readAsBytes();
      loader.addFont(Future.value(ByteData.view(bytes.buffer)));
    }
    await loader.load();
  }

  return Future.wait([
    loadFont('Roboto', [
      'assets/fonts/Roboto-Regular.ttf',
      'assets/fonts/Roboto-Medium.ttf',
      'assets/fonts/Roboto-Bold.ttf',
    ]),
    loadFont('NotoSansSC', [
      'assets/fonts/NotoSansSC-Regular.ttf',
      'assets/fonts/NotoSansSC-Medium.ttf',
      'assets/fonts/NotoSansSC-Bold.ttf',
    ]),
  ]);
}

Future<void> _pumpCard(
  WidgetTester tester,
  String rawStatus, {
  EdgeInsets pagePadding = EdgeInsets.zero,
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        subscriptionRepositoryProvider.overrideWithValue(_FakeRepo(
          _statusFrom(rawStatus),
        )),
      ],
      child: MaterialApp(
        locale: const Locale('en'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: Padding(
            padding: pagePadding,
            child: const SingleChildScrollView(
              child: SubscriptionStatusCard(),
            ),
          ),
        ),
      ),
    ),
  );
  await tester.pumpAndSettle();
}

void main() {
  // One standalone testWidgets per status: re-pumping a second status into
  // the same tester left the card stuck in the loading state (the fresh
  // AsyncNotifier never surfaced its data), so a loop over one tester is
  // not a reliable harness here.
  final badgeCases = <String, String>{
    'ACTIVE': 'Active',
    'TRIAL': 'Trial',
    'FREE': 'Free',
    'SUSPENDED': 'Suspended',
    'RENEWAL_FAILED': 'Renewal failed',
    'CANCELLED': 'Cancelled',
    'EXPIRED': 'Expired',
  };
  badgeCases.forEach((raw, label) {
    testWidgets('$raw → 徽标显示英文 "$label"，不出现状态码原文', (tester) async {
      await _pumpCard(tester, raw);
      expect(find.text(label), findsOneWidget,
          reason: 'status $raw should render "$label"');
      expect(find.text(raw), findsNothing,
          reason: 'raw status code $raw must never be shown');
    });
  });

  testWidgets('ACTIVE 下续订/取消订阅与有效期行恢复渲染', (tester) async {
    await _pumpCard(tester, 'ACTIVE');
    expect(find.text('Renew'), findsOneWidget);
    expect(find.text('Cancel Subscription'), findsOneWidget);
    expect(find.textContaining('Valid until'), findsOneWidget);
  });

  testWidgets('TRIAL 下续订渲染、取消订阅不渲染、显示试用截止行', (tester) async {
    await _pumpCard(tester, 'TRIAL');
    expect(find.text('Renew'), findsOneWidget);
    expect(find.text('Cancel Subscription'), findsNothing);
    expect(find.textContaining('Trial ends'), findsOneWidget);
  });

  testWidgets('CANCELLED 下续订与取消订阅均不渲染', (tester) async {
    await _pumpCard(tester, 'CANCELLED');
    expect(find.text('Renew'), findsNothing);
    expect(find.text('Cancel Subscription'), findsNothing);
  });

  testWidgets('390lp ACTIVE 英文界面下 Upgrade Plan 与 Renew 均单行完整渲染', (tester) async {
    // Real file I/O must run outside the fake-async zone, or the awaited
    // font load never completes and the test hangs until its timeout.
    await tester.runAsync(_ensureActionFonts);
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    // Mirror the mine-page embedding: AppSpacing.lg (16) page padding around
    // the card, so the action row gets the same width as on the real screen.
    await _pumpCard(tester, 'ACTIVE', pagePadding: const EdgeInsets.all(16));

    const labels = ['Upgrade Plan', 'Renew'];
    for (final label in labels) {
      final matched = find.text(label);
      expect(matched, findsOneWidget, reason: '$label must be findable in full');
      final paragraph = tester.renderObject<RenderParagraph>(matched);
      expect(paragraph.didExceedMaxLines, isFalse,
          reason: '$label must not be clipped on a 390lp viewport');
      // A wrapped label lays out at the constraint width, strictly below the
      // single-line intrinsic width; equality proves it stayed on one line.
      expect(
        paragraph.size.width,
        moreOrLessEquals(
          paragraph.getMaxIntrinsicWidth(double.infinity),
          epsilon: 0.1,
        ),
        reason: '$label must render on a single line',
      );
    }
  });
}
