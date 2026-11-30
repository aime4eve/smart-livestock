import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/api/api_client.dart';
import 'package:hkt_livestock_agentic/features/ranch/presentation/widgets/livestock_movement_card.dart';
import 'package:hkt_livestock_agentic/l10n/gen/app_localizations.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

/// issue #23：牲畜详情「运动信息」卡片——当前速度 / 今日行程 / 今日活动量。
/// 覆盖步数展示口径（2026-11-30 确认）：缺失显示“—”与真实 0 区分、只与自身
/// 近 7 日均值比较、非 NORMAL 运动状态时提示围栏预警暂缓。
void main() {
  setUp(() {
    // ApiClient reads the access token through secure storage: without the
    // mock the platform channel never answers and the request never completes.
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance.setActiveFarmId('F1');
  });
  tearDown(() => ApiClient.instance.setActiveFarmId(null));

  http.Client replyWith(Map<String, dynamic>? data) => MockClient((req) async {
        expect(req.url.path, endsWith('/livestock/10/movement-summary'));
        return http.Response(
          jsonEncode({'code': 'OK', 'data': data}),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      });

  Future<void> pumpCard(WidgetTester tester, http.Client client) async {
    await http.runWithClient(() async {
      await tester.pumpWidget(const MaterialApp(
        locale: Locale('zh'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(body: LivestockMovementCard(livestockId: '10')),
      ));
      await tester.pumpAndSettle();
    }, () => client);
  }

  testWidgets('完整数据：速度、行程、步数与自身基线比较', (tester) async {
    await pumpCard(tester, replyWith({
      'currentSpeedMps': 0.41,
      'speedAt': '2026-11-30T02:00:00Z',
      'movementState': 'NORMAL',
      'todayDistanceM': 3210.5,
      'todaySteps': 4200,
      'baselineDailyAvgSteps': 5100.0,
      'stepsReported': true,
    }));

    expect(find.text('运动信息'), findsOneWidget);
    expect(find.text('1.5 公里/小时'), findsOneWidget); // 0.41 m/s × 3.6
    expect(find.text('3.2 公里'), findsOneWidget);
    expect(find.text('4200'), findsOneWidget);
    expect(find.text('低于自身近 7 日均值 18%'), findsOneWidget);
    expect(find.text('设备加速度计估算，仅供趋势参考'), findsOneWidget);
    expect(find.text('定位核实中，围栏预警暂缓'), findsNothing);
  });

  testWidgets('活动量高于自身基线', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'todaySteps': 6600,
      'baselineDailyAvgSteps': 5000.0,
      'stepsReported': true,
    }));

    expect(find.text('高于自身近 7 日均值 32%'), findsOneWidget);
    expect(find.text('0 米'), findsOneWidget);
    // 无可信速度（首个定位点）：显示“—”而不是 0
    expect(find.text('—'), findsOneWidget);
  });

  testWidgets('设备不上报步数：显示“—”，不与任何基线比较', (tester) async {
    await pumpCard(tester, replyWith({
      'currentSpeedMps': 1.2,
      'movementState': 'NORMAL',
      'todayDistanceM': 850,
      'todaySteps': null,
      'baselineDailyAvgSteps': null,
      'stepsReported': false,
    }));

    expect(find.text('4.3 公里/小时'), findsOneWidget);
    expect(find.text('850 米'), findsOneWidget);
    expect(find.text('—'), findsOneWidget);
    expect(find.textContaining('自身近 7 日'), findsNothing);
    expect(find.text('暂无自身基线'), findsNothing);
  });

  testWidgets('真实的 0 步与“无数据”区分', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'todaySteps': 0,
      'baselineDailyAvgSteps': 3000.0,
      'stepsReported': true,
    }));

    expect(find.text('0'), findsOneWidget); // 步数 0
    expect(find.text('低于自身近 7 日均值 100%'), findsOneWidget);
  });

  testWidgets('今日无步数但历史有基线：不显示误导性的“暂无自身基线”', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'todaySteps': null,          // device offline today
      'baselineDailyAvgSteps': 3000.0,
      'stepsReported': true,
    }));

    expect(find.text('—'), findsWidgets);   // speed and steps show the dash
    expect(find.text('暂无自身基线'), findsNothing);
    expect(find.textContaining('自身近 7 日'), findsNothing);
  });

  testWidgets('与基线持平（差异不足 5%）', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'todaySteps': 5100,
      'baselineDailyAvgSteps': 5000.0,
      'stepsReported': true,
    }));

    expect(find.text('与自身近 7 日均值持平'), findsOneWidget);
  });

  testWidgets('有今日步数但没有自身基线', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'todaySteps': 1200,
      'baselineDailyAvgSteps': null,
      'stepsReported': true,
    }));

    expect(find.text('暂无自身基线'), findsOneWidget);
  });

  testWidgets('运输中等非 NORMAL 状态：提示围栏预警暂缓', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'TRANSPORT',
      'todayDistanceM': 0,
      'stepsReported': false,
    }));

    expect(find.text('定位核实中，围栏预警暂缓'), findsOneWidget);
  });

  testWidgets('新牲畜尚无定位点：三项都显示“—”，无基线提示', (tester) async {
    await pumpCard(tester, replyWith({
      'currentSpeedMps': null,
      'speedAt': null,
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'todaySteps': null,
      'baselineDailyAvgSteps': null,
      'stepsReported': false,
    }));

    expect(find.text('—'), findsNWidgets(2)); // 速度、步数；行程为 0 米
    expect(find.text('0 米'), findsOneWidget);
    expect(find.textContaining('自身'), findsNothing);
    expect(find.text('定位核实中，围栏预警暂缓'), findsNothing);
  });

  testWidgets('接口不可用（如 404）：显示“暂无定位记录”而不是报错裸露', (tester) async {
    await pumpCard(tester, MockClient((req) async => http.Response(
          jsonEncode({'code': 'NOT_FOUND', 'message': 'error.livestockNotFound'}),
          404,
          headers: {'content-type': 'application/json; charset=utf-8'},
        )));

    expect(find.text('暂无定位记录'), findsOneWidget);
    expect(find.text('运动信息'), findsOneWidget);
  });

  testWidgets('画像行：未学满时显示物种默认阈值与进度', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'stepsReported': false,
      'profileSource': 'DEFAULT',
      'profileQualifiedDays': 3,
      'profileRequiredDays': 7,
      'thresholdMps': 5.0,
    }));

    expect(find.text('按物种默认阈值（合格日 3/7，满 7 天转个人画像） · 判定阈值 5.0 米/秒'), findsOneWidget);
  });

  testWidgets('画像行：已学到个人画像时显示自身轨迹与个性化阈值', (tester) async {
    await pumpCard(tester, replyWith({
      'movementState': 'NORMAL',
      'todayDistanceM': 0,
      'stepsReported': false,
      'profileSource': 'LEARNED',
      'profileQualifiedDays': 9,
      'profileRequiredDays': 7,
      'profileSpeedP95Mps': 0.167,
      'thresholdMps': 2.0,
    }));

    expect(find.text('按自身轨迹判定（已学习 9 天） · 判定阈值 2.0 米/秒'), findsOneWidget);
  });
}
