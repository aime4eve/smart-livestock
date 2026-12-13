# b780 三批 · 数据一致性专项取证报告（#71/72/73/75/77/53/57）

- 日期：2026-12-13
- 取证人：fixer-a（AgentTeams b780-batch3）
- 范围：**只读取证，未改任何业务代码**
- 证据源：主 checkout 代码（fccc0426 基线）+ dev 库（172.22.1.123，sl-dev-postgres-1/smart_livestock，只读查询）
- 结论速览：7 单全部收敛到 **一条共性根因链** —— 设备时钟/时间基准与可信轨迹状态机两条线叠加，造成遥测原始数据（gps_logs）与围栏判定/概览展示/告警触发三条消费路径不一致。逐单判定见 §2。

---

## 1. 共性根因链（三段）

### R1 时间基准病：同一时刻有三种口径

| 口径 | 谁在用 | 证据 |
|---|---|---|
| 真实 UTC | 服务端存储（gps_logs.recorded_at 是 timestamptz，dev 库 max(recorded_at)=now-4min，真实 UTC） | dev 库实测 |
| 本地墙钟标成 UTC | 前端轨迹查询 trajectory_sheet.dart ts()：DateTime.utc(本地年月日时分) 再发 ISO 串 | `Mobile/mobile_app/lib/features/livestock/presentation/widgets/trajectory_sheet.dart:281-287` |
| 设备侧可能 +8h 未来戳 | 若现场设备把北京时间当 UTC 上报，recordedAt 比真实时间快 8h | 需现场帧证据（dev 的 THINGSBOARD/HTTP 帧时间戳均正确 UTC） |

### R2 可信轨迹状态机的冻结语义（设计使然，非新 bug）

- 入口：GpsLogEventConsumer.onMessage（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumer.java:95`）
- 判速不可信 → NORMAL→DRIFT；**DRIFT 不推进可信位置**（MovementState.advancesPosition()，`MovementState.java:61`），只有连续 3 个同向 drift 才升 TRANSPORT 恢复推进。
- **过期戳静默丢弃**：recordedAt <= livestock.lastFixAt 直接 skip（`GpsLogEventConsumer.java:142-145`）。若设备时钟 +8h 未来戳，第一条被 FUTURE_FIX_TOLERANCE(5min) 钳到 now+5min 写入 last_fix_at，**其后 ~8 小时内所有真实帧都会被判 stale 丢弃** → 位置冻结、position_revision 不 bump、围栏告警链不评估。
- 告警只在 NORMAL→NORMAL 且 trusted 且 continuous 评估（MovementState.evaluatesAlerts）；DRIFT/长间隔一律 rebaseline 不告警。

### R3 两条互不相同的围栏口径

- **概览/统计口径**：FenceBreachDetector（`ranch/domain/service/FenceBreachDetector.java:22`）直接拿 `livestock.last_latitude/longitude` 对多边形求值，无任何门控（仅 FenceLivestockCounter.POSITION_MAX_AGE=24h 时效）。
- **告警口径**：ThreeLevelFenceAlertEngine.onFix 需过 FenceEvaluationGate（trusted+continuous+NORMAL→NORMAL）**且围栏已关联**（FenceAssociationService：只有前/当前可信点在栏内/APPROACHING，或 7 天内有该栏 FENCE 告警才关联，#78 §4.8 防扇出）。
- 结果：**概览可以显示"越栏"，而告警引擎因（a）帧被判 SKIP/DRIFT、（b）围栏从未被关联（动物入栏早于建栏）、（c）position 冻结在栏内，一条都不触发**。概览越栏数与告警列表天然可能不一致。

---

## 2. 逐单判定

### #71 最近 24 小时轨迹为空（实际有数据）→ **可定位：前端时区漂移 bug**

- 根因：trajectory_sheet.dart ts() 把**本地墙钟**按 DateTime.utc(...) 编码发给后端（注释自称"匹配后端 reportTime-as-UTC 存储口径"，但 dev 库实测存储是**真实 UTC**，见 §1-R1）。UTC+8 手机上查询窗口整体 +8h 平移：报告人"昨天 17 点有数据、今天 11 点查 24h 为空"——昨天 17:00 本地=09:00Z，窗口起点=昨天 11:00Z（假 UTC），该点被截在窗外。**任何 >16h 前的本地数据都会消失**。
- 修复建议：ts() 改发真实 UTC（dt.toUtc().toIso8601String()），并全仓排查同类 DateTime.utc(本地字段) 模式；建议转回 bug 单修复（涉及 lesson #17 的对称面：前端同样不得换算）。
- 反证风险：若历史上有设备确实以本地墙钟入库，改真 UTC 会让旧数据偏 8h——修时需按 source 分组核对入库时间基准（dev: DATAGEN/THINGSBOARD/HTTP 均真 UTC）。

### #72 设备重新入网当前围栏，概览地图仍显示在其他围栏 → **方向可定位，缺现场帧证据**

- 代码层：概览地图围栏归属 = livestock/livestock_location_snapshots 的**可信位置**对多边形求值（R2/R3）。重新入网后到下一帧被投影之前，可信位置仍在旧围栏；且若该帧被判 stale（R1 设备未来戳）或 DRIFT，投影**永远不更新**，24h 内一直按旧点计入旧栏。
- 判定：机制成立，但**需要现场证据定哪一支**：出问题时该牲畜的 `movement_state/drift_streak/last_fix_at`（对照墙钟是否超前）、设备近 3 帧的 recorded_at vs 服务器接收时间。需反馈人提供设备号/时间点，或在其 on-prem 环境跑附录 A 的 SQL。

### #73 两设备在栏内行走，定位未同步显示 → **方向可定位，需现场证据**

- 代码层：定位显示走 signal 通道（前端 3s 轮询 + revision 游标，`signal_sync_controller.dart:14`），刷新本身不慢；同步不动 = 服务端没 bump position_revision，即帧被 skip（stale/DRIFT/MANUAL_IMPORT/无 active installation，`GpsLogEventConsumer.java:122-145`）。THINGSBOARD 真实上报周期约 3 分钟（dev 帧距实测 3~4min），"行走中地图不动 3 分钟"部分属预期，但**持续不动**即触发 R1/R2 冻结。
- 判定：同 #72，需现场 SQL/日志（附录 A）区分上报周期预期vsstale 冻结 bug。

### #75 轨迹已在围栏中，地图定位还在围栏外 → **可高度怀疑 R2 冻结（DRIFT），需现场证据定案**

- 代码层：**这正是 DRIFT 冻结的表征**——原始 gps_logs 持续前进（轨迹画出来在栏内），可信位置（livestock.last_latitude）被钉在旧点（栏外），地图画可信位置。另一支是 stale-skip（R1 未来戳）。
- 判定：机制成立；需现场 `movement_state/drift_streak` + 设备时钟核对定案（附录 A）。

### #77 告警角标 2 vs 列表 1 条 → **方向可定位：缓存窗口 + 口径差，需截图补充定案**

- 口径：角标 = `/alerts/summary` 的 unreadCount（ACTIVE 且**当前用户未读**，`AlertApplicationService.getAlertSummary:187-192`）；告警中心列表默认 status=ACTIVE（含已读，`alerts_controller.dart:19`）。稳态下 unread ≤ ACTIVE 列表数，**角标 2 > 列表 1 不可能稳态成立**。
- 候选解释：(a) summary 有 10s Redis 缓存（`AlertApplicationService.java:200`）+ 前端 silentRefresh，两次读之间有一条 ACTIVE 被处置/自动解决；(b) 角标界面用的是 ranch 全域 summary 而列表带着分类 tab 过滤（scopedAlertSummaryProvider）；(c) AlertReadStatus 表脏数据（该模块有既有 mock 测试债）。
- 判定：**需反馈人补充**——角标所在界面截图、出现时刻前后是否有告警被处置、列表页顶部分类 tab 状态。若是 (a) 属可接受的最终一致，建议 UI 侧打开告警中心时强制 silentRefresh() 消除窗口。

### #53 超出围栏有轨迹但没收到告警 → **共性根因 R2+R3 成立，需现场证据选支**

- 代码层（按可能性排序）：
  1. 帧被判 SKIP/DRIFT（R2），越栏全程引擎未评估；
  2. **围栏未关联**（R3）：动物入栏早于该围栏创建，FenceAssociationService.associate 从未把它加入关联集，出去永远不告警——这是设计防扇出规则 (#78 §4.8) 的已知副作用，**新建围栏包住已有动物**的场景必现；
  3. recordedAt 未来戳 stale-skip（R1）。
- 判定：机制成立；需现场证据：该围栏创建时间 vs 牲畜入栏时间、期间 movement_state 变化、fence_alert 相关日志。若确认是支 2，修复建议转 bug 单：建栏时对栏内现存牲畜做一次**初始化关联**（对 livestock_location_snapshots 做批量 inside 判定并入关联集）。

### #57 概览显示 2 头牛越栏但没有推送告警 → **可定位：R3 两口径不一致（概览口径无门控）**

- 代码层：概览越栏数 = FenceBreachDetector 直接对可信位置求值（无 trusted/association 门控）；告警 = 门控引擎。任何一支 SKIP（DRIFT/未关联/stale）都会造成"概览越栏 > 0、告警 0"，与 #53 同根。
- 判定：**结构性口径不一致成立**（概览统计与告警引擎用两套判定）。修复方向二选一，需裁决：A) 概览越栏数改用告警引擎的 episode 口径（数据同源，推荐）；B) 保持概览直算，但在告警中心补"未关联围栏不告警"的可见性提示。转回 bug 单/裁决单。

---

## 3. 共性结论与修复建议汇总

1. **前端轨迹时区漂移（#71）**：唯一已完全定案、可直接修的 bug——ts() 改真 UTC，转 bug 单。
2. **建栏初始化关联缺失（#53 支 2）**：设计副作用，可修——建栏时批量预关联栏内牲畜，转 bug 单/裁决。
3. **概览与告警双口径（#57，波及 #72/75 显示面）**：架构性不一致，建议概览统计切到告警 episode 口径，需裁决。
4. **summary 缓存窗口（#77）**：低危最终一致，建议打开列表时强制刷新，转 bug 单（小改）。
5. **现场设备时钟基准（#72/73/75/53 的共同前置）**：需要反馈人/现场提供附录 A 证据才能定案哪几单是 stale-skip/DRIFT 冻结。若坐实"设备 +8h 未来戳"，应在接入层（TelemetryIngestionService）加未来戳钳制 + 设备时钟异常告警，单独立单。

## 附录 A：现场取证 SQL（on-prem 环境执行，只读）

```sql
-- 1) 时钟基准：设备帧 recorded_at 与服务器墙钟差（>0 为未来戳）
SELECT d.id, g.source, max(g.recorded_at) AS last_frame,
       now() - max(g.recorded_at) AS lag
FROM gps_logs g JOIN devices d ON d.id = g.device_id
WHERE g.source <> 'DATAGEN'
GROUP BY d.id, g.source ORDER BY lag LIMIT 20;

-- 2) 冻结嫌疑：movement_state 非 NORMAL / drift_streak>0 的牲畜
SELECT id, farm_id, movement_state, drift_streak,
       last_fix_at, last_position_at, last_latitude, last_longitude
FROM livestock WHERE movement_state <> 'NORMAL' OR drift_streak > 0;

-- 3) 快照 vs 可信位置一致性
SELECT s.livestock_id, s.recorded_at snap_at, l.last_position_at, l.movement_state
FROM livestock_location_snapshots s JOIN livestock l ON l.id = s.livestock_id
WHERE s.recorded_at < now() - interval '10 min';

-- 4) 告警与概览口径差：ACTIVE FENCE 告警数 vs 概览越栏计算输入
SELECT status, count(*) FROM alerts WHERE type LIKE 'FENCE%' GROUP BY 1;
```
