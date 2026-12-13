import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:hkt_livestock_agentic/core/models/user_role.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/site_management/site_management_list_page.dart';
import 'package:hkt_livestock_agentic/features/pages/ranch_page.dart';

import '../helpers/pump_app.dart';

void main() {
  // Issue #25: /fence/sites participates in the ranch tab group, so the
  // switch must be instant — the default Cupertino transition kept the
  // outgoing map-heavy ranch page compositing (iOS ghost map).
  testWidgets('牧场→围栏站点 Tab 级切换一帧完成（issue #25）', (tester) async {
    await pumpAppWithRole(tester, UserRole.owner);
    expect(find.byKey(const Key('page-ranch')), findsOneWidget);

    final context = tester.element(find.byType(RanchPage));
    final router = GoRouter.of(context);
    router.go('/fence/sites');
    // Single frame: if a Cupertino slide transition were still active the
    // outgoing page-ranch would still be in the tree here.
    await tester.pump();

    expect(find.byType(SiteManagementListPage), findsOneWidget);
    expect(find.byKey(const Key('page-ranch')), findsNothing);
  });
}
