import 'package:flutter_test/flutter_test.dart';

import 'package:hkt_livestock_agentic/features/alerts/domain/alert_summary.dart';

/// Model tests for the summary endpoint's needsOnSite extension
/// (alert-count unification, Task 5 contract + Task 8 parse):
/// full payloads parse every new field, legacy payloads without the
/// needsOnSite family parse as zeros, and mistyped values degrade to 0
/// instead of throwing.
///
/// Note: the breakdown classes do not override ==, so assertions compare
/// field by field instead of by instance.
void main() {
  Map<String, dynamic> fullJson() => {
        'active': {
          'total': 14,
          'unread': 11,
          'critical': 5,
          'warning': 9,
          'info': 0,
          'byGroup': {'fence': 5, 'health': 0, 'device': 7, 'presence': 0},
          'byGroupUnread': {
            'fence': 5,
            'health': 0,
            'device': 5,
            'presence': 0,
          },
        },
        'resolved': 3,
        'needsOnSite': 2,
        'needsOnSiteByGroup': {
          'fence': 0,
          'health': 0,
          'device': 2,
          'presence': 0,
        },
        'needsOnSiteUnread': 1,
        'fenceBreakdown': {'approaching': 1, 'justLeft': 1, 'far': 3},
        'healthBreakdown': {
          'fever': 2,
          'digestive': 0,
          'estrus': 1,
          'epidemic': 0,
          'ai': 0,
          'calving': 0,
        },
        'deviceBreakdown': {
          'offline': 7,
          'lowBattery': 1,
          'tamper': 0,
          'clockAbnormal': 0,
          'linkQuality': 0,
          'needsOnSite': 2,
        },
      };

  void expectGroup(GroupCounts g, int fence, int health, int device,
      int presence) {
    expect(g.fence, fence, reason: 'fence');
    expect(g.health, health, reason: 'health');
    expect(g.device, device, reason: 'device');
    expect(g.presence, presence, reason: 'presence');
  }

  void expectFence(FenceBreakdown b, int approaching, int justLeft, int far) {
    expect(b.approaching, approaching, reason: 'approaching');
    expect(b.justLeft, justLeft, reason: 'justLeft');
    expect(b.far, far, reason: 'far');
  }

  void expectHealth(
    HealthBreakdown b, {
    int fever = 0,
    int digestive = 0,
    int estrus = 0,
    int epidemic = 0,
    int ai = 0,
    int calving = 0,
  }) {
    expect(b.fever, fever, reason: 'fever');
    expect(b.digestive, digestive, reason: 'digestive');
    expect(b.estrus, estrus, reason: 'estrus');
    expect(b.epidemic, epidemic, reason: 'epidemic');
    expect(b.ai, ai, reason: 'ai');
    expect(b.calving, calving, reason: 'calving');
  }

  void expectDevice(
    DeviceBreakdown b, {
    int offline = 0,
    int lowBattery = 0,
    int tamper = 0,
    int clockAbnormal = 0,
    int linkQuality = 0,
    int needsOnSite = 0,
  }) {
    expect(b.offline, offline, reason: 'offline');
    expect(b.lowBattery, lowBattery, reason: 'lowBattery');
    expect(b.tamper, tamper, reason: 'tamper');
    expect(b.clockAbnormal, clockAbnormal, reason: 'clockAbnormal');
    expect(b.linkQuality, linkQuality, reason: 'linkQuality');
    expect(b.needsOnSite, needsOnSite, reason: 'needsOnSite');
  }

  test('full JSON parses all new fields and the current-alert getters', () {
    final s = RanchAlertSummary.fromJson(fullJson());

    expect(s.needsOnSite, 2);
    expectGroup(s.needsOnSiteByGroup, 0, 0, 2, 0);
    expect(s.needsOnSiteUnread, 1);
    expectFence(s.fenceBreakdown, 1, 1, 3);
    expectHealth(
      s.healthBreakdown,
      fever: 2,
      estrus: 1,
    );
    expectDevice(
      s.deviceBreakdown,
      offline: 7,
      lowBattery: 1,
      needsOnSite: 2,
    );

    // Merged current-alert scope: ACTIVE + NEEDS_ON_SITE.
    expect(s.currentTotal, 16);
    expectGroup(s.currentByGroup, 5, 0, 9, 0);
    expect(s.currentUnread, 12);
  });

  test('legacy JSON without the needsOnSite fields parses as zeros', () {
    final s = RanchAlertSummary.fromJson(const {
      'active': {
        'total': 9,
        'unread': 9,
        'critical': 2,
        'warning': 7,
        'info': 0,
        'byGroup': {'fence': 0, 'health': 0, 'device': 9, 'presence': 0},
        'byGroupUnread': {'fence': 0, 'health': 0, 'device': 9, 'presence': 0},
      },
      'resolved': 3,
    });

    expect(s.needsOnSite, 0);
    expectGroup(s.needsOnSiteByGroup, 0, 0, 0, 0);
    expect(s.needsOnSiteUnread, 0);
    // Breakdown objects are never null; missing payloads are all-zero
    // const instances.
    expectFence(s.fenceBreakdown, 0, 0, 0);
    expectHealth(s.healthBreakdown);
    expectDevice(s.deviceBreakdown);

    // Legacy scope: current == active-only.
    expect(s.currentTotal, 9);
    expectGroup(s.currentByGroup, 0, 0, 9, 0);
    expect(s.currentUnread, 9);
  });

  test('absent active/resolved blocks also degrade to zeros', () {
    final s = RanchAlertSummary.fromJson(const {});

    expect(s.activeTotal, 0);
    expect(s.unread, 0);
    expect(s.resolved, 0);
    expect(s.currentTotal, 0);
    expectGroup(s.currentByGroup, 0, 0, 0, 0);
    expect(s.currentUnread, 0);
    expectFence(s.fenceBreakdown, 0, 0, 0);
    expectHealth(s.healthBreakdown);
    expectDevice(s.deviceBreakdown);
  });

  test('mistyped needsOnSite-family values degrade to 0', () {
    final base = fullJson();
    base['needsOnSite'] = '3'; // string instead of int
    base['needsOnSiteUnread'] = 1.5; // num double instead of int
    base['needsOnSiteByGroup'] = <String>['not', 'a', 'map'];
    base['fenceBreakdown'] = 'garbage'; // not a map
    base['healthBreakdown'] = {'fever': '2', 'estrus': null}; // mistyped fields
    base['deviceBreakdown'] = {'offline': 7.0, 'needsOnSite': true};

    final s = RanchAlertSummary.fromJson(base);

    // Scalar values of an unexpected type count as 0.
    expect(s.needsOnSite, 0);
    expect(s.needsOnSiteUnread, 1); // double 1.5 is still a usable num
    expectGroup(s.needsOnSiteByGroup, 0, 0, 0, 0);
    expectFence(s.fenceBreakdown, 0, 0, 0);
    // Mistyped members inside a valid map fall back to 0 per field.
    expectHealth(s.healthBreakdown);
    // num doubles inside a valid map are accepted; bool is not.
    expectDevice(s.deviceBreakdown, offline: 7);
  });

  test('const constructor keeps compiling without the new arguments', () {
    // Existing call sites must keep working with the new zero defaults.
    const s = RanchAlertSummary(
      activeTotal: 14,
      unread: 11,
      critical: 5,
      warning: 9,
      info: 0,
      byGroup: GroupCounts(fence: 5, health: 0, device: 7, presence: 0),
      byGroupUnread: GroupCounts(fence: 5, health: 0, device: 5, presence: 0),
      resolved: 0,
    );

    expect(s.needsOnSite, 0);
    expectGroup(s.needsOnSiteByGroup, 0, 0, 0, 0);
    expect(s.needsOnSiteUnread, 0);
    expect(s.currentTotal, 14);
    expect(s.currentUnread, 11);
    expectFence(s.fenceBreakdown, 0, 0, 0);
    expectHealth(s.healthBreakdown);
    expectDevice(s.deviceBreakdown);
  });
}
