# 2026-12-28 围栏告警疑似 bug 工单草稿集（已提交 GitLab）

> **工单状态（2026-12-28 20:05 提交）**：T1 → #170（closed，resolution::fixed）；T2 → #171（closed，resolution::fixed）；T3 → #172（closed，resolution::fixed）；T4 → #173（open，待设备/硬件侧核查）。2026-12-28 用户批准：T4 单独建单、T1/T2/T3 建单后按修复与复验证据关闭；原草稿文本如下保留。

> 提交目标：172.22.1.123/hkt-smart-agentic/l3/smart-livestock。界面文案均引 i18n 正本并标键名；规格/设计用语已注"设计用语，非界面文案"。

> **实施状态（2026-12-28 晚，用户批准实施）**：三个主单由同分支 `fix/suspected-bugs-2026-12-28` 一次性修复并附单测（实施记录见 [2026-12-28-suspected-bugs-fix-implementation.md](2026-12-28-suspected-bugs-fix-implementation.md)）。口径：T1 = A1+A2+A3，其中 355（0fb98f）按 **B2 解绑冻结为产品预期**，仅在本文件注明、不改码；T2 = 方案 A 先到先得 ±2 s（不清理存量 460 对）；T3 = STALE 并入未定位 + 空集合/0 头新文案「定位数据未就绪」（键 `fenceTileLivestockSubNoSignal`）。A3 回填 0fba38 在合并部署 test 后执行：`PUT .../calibration/trust-start` 到会话起点 → `POST .../calibration/recompute`（实测 setTrustStart 不触发同步重算，故新增该端点）。

---

## 工单 1（T1）：标定 COMPLETED 后质量分层仍 DEFAULT，告警行显示「低置信」（0fba38）

**标题**：围栏告警置信度异常——0fba38 标定 COMPLETED 却保持 DEFAULT/UNCALIBRATED，告警行显示「低置信」（app_zh.arb 键 fenceConfidenceLow）

### 背景与时间线

- 2026-12-22 11:18:47 UTC（北京 19:18）：设备 328（EUI 后 6 位 0fba38，牲畜 118 胡-fba38）的静态标定会话 COMPLETED，e_p90=9.73 m、72 帧，历史精度应承接该会话。
- 2026-12-23 01:26:23 UTC（北京 09:26）：设备绑定（installations.installed_at 同刻），生命周期语义把此刻写入 device_gps_quality.effective_since，作为 rest 帧取样起点。
- 至 2026-12-28：每日重算 cron 仍在跑（updated_at 2026-12-28 03:20:00 UTC 与每日 11:20 北京吻合），但 device_gps_quality 仍为 source=DEFAULT、confidence=UNCALIBRATED、e_p50_m=e_p95_m=30.00、sample_count=0；e_static_m=9.73、e_static_source=CALIBRATION_SESSION 已有值。
- 12-28 11:52:42 北京：FENCE_APPROACH 告警 12720 以 confidence=LOW、quality_source=DEFAULT 落库，界面显示「低置信」。
- 同形态另有 355（0fb98f，牲畜 35），见影响面。

### 复现步骤（test 库只读，UTC 会话；SQL 原件见 docs/testing/evidence/suspected-bugs-2026-12-28/）

```sql
-- 1) 质量行：应看到 328 source=DEFAULT/UNCALIBRATED、e_p95_m=30、e_static_source=CALIBRATION_SESSION
SELECT device_id, source, confidence, e_p50_m, e_p95_m, e_static_m, e_static_source,
       sample_count, rest_sample_count, effective_since, window_start, updated_at
FROM device_gps_quality WHERE device_id = 328;
-- 2) 标定会话：COMPLETED 存在且 ended_at 早于 effective_since
SELECT device_id, status, e_p90, frame_count, started_at, ended_at
FROM device_calibration_sessions
WHERE device_id = 328 AND status = 'COMPLETED'
ORDER BY ended_at DESC LIMIT 3;
-- 3) rest 帧在信任起点两侧：before 186 帧/53 rest、after 34 帧/5 rest
--    原件：t1-328-rest-frames.sql
-- 4) 合格窗：起点前 4 个 2h 桶（7/11/17/11 帧，步数不变、P90≤100m），起点后 0 个
--    原件：t1-qualified-windows.py
```

执行命令模板：

```bash
ssh agentic@172.22.1.123 'docker exec -i smart-livestock-server-postgres-1 sh -c "psql -U \$POSTGRES_USER -d \$POSTGRES_DB"' < <SQL文件>
```

### 证据

- 质量行与全库 DEFAULT 清单：docs/testing/evidence/suspected-bugs-2026-12-28/t1-quality-and-sessions.out、t1-default-devices.out
- rest 帧分布与合格窗重算输出：t1-328-rest-frames.out、t1-qualified-windows.out
- 告警行 12720（LOW/DEFAULT，created 2026-12-28 03:52:42 UTC = 11:52:42 北京）：t1-328-alerts.out
- 安装与 355 解绑：t1-355-installations.out
- 关键代码：`HistoricalRestQualityProvider.java:131-132`（取样窗口起点=max(now−30d, effective_since) 硬切）、`DeviceGpsQualityRecomputeService.java:54-60`（null 回退 DEFAULT）、`DeviceGpsQualityRecomputeService.java:41-50`（只扫已安装设备）、`ThreeLevelFenceAlertEngine.java:838-864`（UNCALIBRATED→LOW 的置信派生）、`GpsLogEventConsumer.java:331`（静态漂移门读 e_p95_m）、`StaticDriftGate.java:68`
- 界面文案：告警行标签「低置信」= app_zh.arb 键 fenceConfidenceLow（对照 1264f9 的「置信边缘」= fenceConfidenceMarginal）
- 规格对照（设计用语，非界面文案）：docs/superpowers/specs/2026-12-18-device-static-calibration-feature-spec.md:20（〔B2〕e_static 不进 AUTO 包络链）、docs/superpowers/specs/2026-12-19-calibration-lifecycle-e-semantics-spec.md:117-125（binding 写 effective_since=now）、:194（会话窗例外，未覆盖历史 rest 窗）

### 影响面

- 全库 DEFAULT/UNCALIBRATED 4 台（191、328、355、454）；其中"有 COMPLETED 会话却仍 DEFAULT"的 2 台：328（0fba38，牲畜 118 胡-fba38）、355（0fb98f，牲畜 35，已解绑）。
- 328：每日重算命中"起点后无合格窗"（after 34 帧仅 5 个 rest、分 3+2 两桶），持久行在该口径下回退 DEFAULT；围栏引擎 E 因 engine-uses=static 仍用 e_static=9.73（阈值未坏），12-28 上午告警 confidence 与 quality_source 是 LOW/DEFAULT，逐条告警显示「低置信」，围栏卡片低置信计数 2 台中含它。**16:15 第三轮 QA 复查补充**：16:02 新告警 12728 已因实时估计首次凑出绑定后合格 rest 窗而自然翻为 MARGINAL/HISTORICAL（界面「置信边缘」），无代码/数据面变更；持久行仍是 03:20 cron 的 DEFAULT 快照。因此"低置信不再复现"不能作为本次修复验收证据，A1/A3 的价值在遥测稀疏、新窗攒不起来仍卡 DEFAULT 的场景。
- 静态漂移门（GpsLogEventConsumer.java:331 读 e_p95_m=30）包络放大到 1.5×30=45 m（标定后应为 1.5×9.73≈14.6 m），当前 GPS_STATIC_GATE_MODE 默认 SHADOW 只记日志；切 ENFORCE 后会把 14.6–45 m 的真实位移当静态漂移抑制。
- 355：12-20 13:16 绑定、42 秒后解绑，已不在已安装集合，recomputeAll 不再扫它；质量行冻结在解绑时刻的会话后重算，即使后续有合格窗也不刷新（行停在 12-20 23:08:52 UTC）。

### 建议方案（待用户批准后实施）

1. 先做修复设计评审（见 docs/testing/2026-12-28-suspected-bugs-fix-design.md T1，选项 A1/A2/A3），规格裁决后再编码：
   - A1：标定后绑定/重绑时，若设备存在未失效 COMPLETED 会话且会话先于绑定，effective_since 取 min(now, 会话起点)（或仅对 HISTORICAL_REST 取样例外），让 328 恢复 4 个合格窗（12-22 04:00–10:00）→ 重算转 HISTORICAL_REST；
   - A2：告警置信度派生考虑静态层来源（e_static_source=CALIBRATION_SESSION 时不再因包络 UNcalibrated 直接 LOW），需改 ThreeLevelFenceAlertEngine.confidence；两者可并行，但都涉及规格语义，需用户拍板。
   - A3（运维/数据面，不改码）：用管理端信任起点回填接口把 328 的 effective_since 调到会话起点后触发重算；需用户批准后执行。355 若需修复，需重新安装或在重算集合中补"有质量行的解绑设备"（另行裁决）。
2. 回归验收（结合 16:15 第三轮 QA 报告，避免把实时自愈误记为修复效果）：①持久化行 device_gps_quality 在 A3 回填+recompute 后 source=HISTORICAL_REST 且 window_start 回到 12-22 会话起点之后（若该行已由 03:20 cron 翻层，记录前后值并注明属 cron 自愈预期）；②实时引擎仍为 MARGINAL/HISTORICAL（逐条告警显示「置信边缘」，fenceConfidenceMarginal）；③A2 的 UNCALIBRATED 分支由单测覆盖（稀疏遥测、绑定晚于会话场景），部署后用该场景设备或单测复验；④静态漂移门在 ENFORCE 下按 e_p95=9.73 的 14.6 m 包络判定。原"告警行不再显示「低置信」"对 328 只作辅助观察、不作主验收证据。

### 关联单

- #141（静态标定/静态误差权威、包络链设计）
- #78（device quality provider、质量表）
- #37（抑制生命周期；本单为置信度/质量分层问题，非抑制生命周期，但同属告警可信度范围，可挂关联）
- #16（硬件上行，本单不涉及）；#168（世界时，本单不涉及，勿动）

---

## 工单 2（T2）：THINGSBOARD 与 AGENTIC_PLATFORM 双源每帧双写 gps_logs，毫秒错位绕过唯一键（0fb9fb/0fb98e/1264ef）

**标题**：GPS 定位双源重复帧常态化——双源写入 gps_logs 绕过 (device_id, recorded_at) 唯一键（0fb9fb 7 天 328 对）

### 背景与时间线

- 2026-12-28 上午核验发现 0fb9fb（379，牲畜 117 胡-fb9fb）同一时刻定位出现两条：THINGSBOARD 06:10:11.551 / AGENTIC_PLATFORM 06:10:11.000（UTC），说明不是一次事故。
- 下午续证 03:11–04:21 UTC（北京 11:11–12:21）又新增 5 对（间隔 0.4–0.7 s）。
- 本次只读复核（12-28 14:20 北京）：379 仍在双写（06:10:11.551/.000），近 7 天 379 有 328 对、512 有 129 对、204 有 3 对，合计 460 对。
- gps_ingestion_tasks 近 7 天 0 行（任务异步处理已消化），说明重复已落进 gps_logs。

### 复现步骤（test 库只读）

```sql
-- 1) 7 天按设备×来源（379: tb 613 / ap 326；512: 283/128；204: 6/3）
--    原件：t2-dual-source-and-pairs.sql 第 1 段
-- 2) ±5s 同坐标异源邻近对：379=328 对（p50 0.564s）、512=129 对（0.572s）、204=3 对（0.866s）
--    原件：t2-dual-source-and-pairs.sql 第 2 段
-- 3) 样本：AP 整秒 vs TB 毫秒，最近 12 行成对出现
--    原件：t2-dual-source-and-pairs.sql 第 3 段
-- 4) gps_ingestion_tasks 7 天行数=0
```

### 证据

- docs/testing/evidence/suspected-bugs-2026-12-28/t2-dual-source-and-pairs.sql 与 .out
- 索引：gps_logs 唯一键 (device_id, recorded_at) 存在，但毫秒错位绕开
- 代码路径（均为只读核对）：
  - TB 入站：`TelemetryIngestionService.java:481-528` enqueueGps 只写 gps_ingestion_tasks；`DeviceHubChannelConsumer.java:174`、`TbTelemetryChannel.java:230-242`（TbTelemetryChannel 走 ingestWithDedup，只压 TB 自身）
  - AP 入站：`AgenticPlatformTelemetrySyncJob.java:218` ingest(... TelemetrySource.AGENTIC_PLATFORM)（整秒 reportTime）
  - 落地：`GpsLogApplicationService.java:29-42` 保存 gps_logs 并发 GpsLogUpdatedEvent
  - 去重边界：`TelemetryDedupApplicationService.java:33-34` 注释（设计用语）"dual-track write is an existing design and must keep producing two rows per frame"——去重只覆盖 tb-rest 通道
  - 下游：`GpsLogEventConsumer.java:114-170` 的 onMessage 只按"recordedAt 不晚于 lastFixAt 则丢弃"的 guard，重复帧中较晚的 TB 帧会继续进入围栏引擎/运动日志/投影
- 对照：0fb992、0fba38、1264f9 无配对（本次 7 天统计里只有 204/379/512）

### 影响面

- 7 天 3 台 460 对异源重复帧；379 每帧双写（7 天 tb 613 + ap 326）。
- 围栏引擎对同一位置评估两遍（先 AP 整秒、后 TB 毫秒）；状态机、告警动作可能重复/提前结算；运动日志与轨迹投影出现 <1 s 近重复点，里程类统计双计。
- 质量统计：device_telemetry_logs 也双源写入，质量重算的 rest 帧/桶样本被重复帧污染（379 近 48 h 250 行、其中 86 对近重复、有效间隔 161 个）。
- 设备 379 曾出现 45 分钟黑窗（另案），双写导致时间轴语义更模糊。
- 与数据库唯一键的关系：唯一键本身正常，问题是两源时间戳粒度不同（整秒 vs 毫秒）且没有跨源去重。

### 建议方案（三选一，详见修复设计文档 T2）

- 方案 A（推荐）：入库前跨源去重——在 enqueueGps 或 logGps 之前，按 (device_id, ±2 s, 同坐标) 查已有 gps_logs，异源命中则跳过/标记；与现有 TelemetryDedupApplicationService 的 ±2 s+核心字段逻辑对齐。代价：需一次索引查询/帧，需定义哪一源为准（建议保留 TB 毫秒帧，AP 整秒仅补缺；或先到先得）。
- 方案 B：幂等键加时间容窗（表达式唯一索引/落库前时间归整到秒）。代价：唯一约束与历史数据迁移风险，且归整后真实 30 s 节拍的正常帧不会被误合并；需回归全部 gps_logs 查询。
- 方案 C：查询侧过滤（围栏引擎消费、轨迹/报表 SQL 去重）。代价：所有消费方都要改，漏一处仍重复；不动入库。
- 方案 A 优先，B/C 作为备选或叠加；实施待用户批准。

### 关联单

- #168（世界时单，相关但不同，本单不动；双源整秒/毫秒差异与时间语义相关，可互相引用）
- #37（抑制生命周期；如确认重复帧会导致重复告警/抑制动作，补挂本单）
- #141 / #78（质量统计被污染，挂参考）
- #16（硬件上行，本单不涉及）

---

## 工单 3（T3）：web 地图零牲畜标记——首帧取景未避让底部弹层（+「全部已定位」空集合误报）

**标题**：web 牧场地图首帧取景未避让底部弹层，牲畜标记全部被遮挡（0fba38 等 6 头）；围栏页「全部已定位」在不新鲜/空集合误报

### 背景与时间线

- 2026-12-28 上午/下午 QA 核验：web 概览/围栏页地图零牲畜标记，而数据前提齐全（6 头快照全有、last_lat/lng 全非空、安装全 ACTIVE）；主会话已定案为 web bug。
- 本次只读复放（本机 dev 构建 web + test 库数据，Playwright）：6 个牲畜标记节点已存在于 flt-semantics 语义树（32×32），缩小地图后全部可见 → 渲染链正常；默认视图标记屏幕 y=663–740，位于底部弹层（约 y≥460）之下 → 判定为首帧取景 padding 未避让弹层。
- 12-28 14:20 北京补证：围栏页「全部已定位」文案在 3 头 STALE（112 停 03:43:39 UTC、113/48 停 12-18）+ 5 头 DELAYED 的实时数据下仍显示，且无定位集合为空时也会显示 → 独立小 bug。

### 复现步骤

1. 打开 web 牧场概览页（HKT Main Ranch），等地图加载完成：围栏气泡可见，但不见任何牲畜标记（默认 1440×900 视口）。
2. 在页面内查 flt-semantics：6 个牲畜码节点在树中，bbox top=663–740、left=627–663、32×32；底部弹层「概览」tab 框 top≈495、「当前告警」行 top≈698 → 标记全被弹层盖住。（复放脚本：docs/testing/evidence/suspected-bugs-2026-12-28/repro_t3_bbox.py，输出 t3-repro-marker-bboxes.out）
3. 地图上滚轮缩小 4 格：6 个标记全部出现在围栏内（t3-ranch-zoomout-markers-visible.png）。
4. 围栏页在 3 头 STALE 数据下仍显示「全部已定位」（t3-map-api-ranch.json 显示 112/113/48 停更；UI 文案键 fenceTileLivestockSubOk）。

### 证据

- 截图：docs/testing/evidence/suspected-bugs-2026-12-28/t3-ranch-default-view.png（默认视图零标记）、t3-ranch-zoomout-markers-visible.png（缩小后可见）、t3-crop-default.png；下午报告 pm-01/pm-02/pm-03 与 O1 节原录
- 数据：t3-map-api-ranch.json（cursor=69757:179802:128、8 条 livestockSignals、19 条位置更新；112 STALE 8546 s、113/48 STALE ~10 天、117/115/118/116/111 DELAYED 197–403 s）
- 语义与几何：t3-repro-semantics-and-zoom.out、t3-repro-marker-bboxes.out、t3-signal-cursor-and-semantics.out
- 代码：ranch_page.dart 第 2603 行（首帧取景 padding 四边 48）、`ranch_page.dart:2577-2620`（_centerOnFarmOnce）、`ranch_page.dart:170` 与 `ranch_page.dart:2509-2514`（其他相机路径用 fromLTRB(48,48,48,_sheetOcclusionHeight+16)）、`ranch_page.dart:620-627`（弹层遮挡高度）、`ranch_page.dart:368-373`（noPositionCodes 只认 null/missing，STALE 不算）、`ranch_page.dart:479-486`（MarkerLayer 门控，本次已通过）、`ranch_fence_tab.dart:175-180`（noPositionCodes 空→「全部已定位」）、`SignalQueryService.java:575-578`（FRESH≤120 s、DELAYED≤600 s、STALE>600 s）
- 文案：围栏页 tile 文案「全部已定位」= app_zh.arb 键 fenceTileLivestockSubOk

### 影响面

- 默认视图（1440×900）下 6 头牲畜标记全部落在弹层遮挡区，用户首屏看不到任何牲畜；缩小/移动地图后可找到，易被误判为"无数据"。只在 web 首帧/切牧场触发（围栏页路径已有避让）。
- 「全部已定位」误报：当前 3 头 STALE 仍被算作"已定位"，5 头 DELAYED 也不计入；如果信号集合为空（加载中/接口失败）或牧场无牲畜，同样显示「全部已定位」，掩盖无信号事实。
- 与真机差异待 QA 核对（若真机有标记，符合"web 首帧 padding"根因）。

### 建议方案（待用户批准后实施）

- 修复点 1（必做）：ranch_page.dart 第 2603 行 的首帧取景 padding 改为与围栏/恢复相机一致的 EdgeInsets.fromLTRB(48, 48, 48, _sheetOcclusionHeight(context) + 16)；若首帧画布尺寸在弹层状态确定前不可用，先以当前弹层高度取景再在弹层就绪后重 fit。验收：默认视图 6 个标记 bbox 落在可见地图区（y < 弹层顶），且围栏几何完整。
- 修复点 2（并入本单）：noPositionCodes 纳入 STALE（或按产品定义新增"无信号/定位过期"分组文案，需补中英 arb 键）；空集合/未加载/无牲畜时不得显示「全部已定位」，改为中性加载态或不显示。验收：3 头 STALE 时显示非"全部已定位"状态；空 store 时不误报。
- 实施约束：改 Mobile/mobile_app 后需 flutter analyze + 相关 widget 测试 + 重新 build_web/deploy dev 验证（本阶段不编码）。

### 关联单

- 无既有同题单；O1 主会话定案为本单前置。
- 真机核对结果由 QA 跟进后补充到本单。

---

## T4：已另立工单 #173

2026-12-28 用户批准单独建单（原计划只贴 #16 评论）：#173（open）。证据与统计同 docs/testing/2026-12-28-suspected-bugs-root-cause.md 文末 §T4.2，另附 48 h SQL 与输出；#16 评论草稿仍可粘贴（#168 世界时单勿动）。

---

## 附：verify_claims 核验输出（交付前实跑）

命令：`python3 -I tools/verify_claims.py docs/testing/2026-12-28-suspected-bugs-tickets.md`（退出码 0）

```
PASS | 低置信                                                      | 正本全值命中: fenceConfidenceLow
PASS | 全部已定位                                                    | 正本全值命中: fenceTileLivestockSubOk
PASS | 当前告警                                                     | 正本全值命中: secNeedsAttention
PASS | 概览                                                       | 正本全值命中: navOverview,ranchTabOverview
PASS | 置信边缘                                                     | 正本全值命中: fenceConfidenceMarginal
PASS | AgenticPlatformTelemetrySyncJob.java:218                 | smart-livestock-server/src/main/java/com/smartlivestock/iot/application/Agenti
PASS | DeviceHubChannelConsumer.java:174                        | smart-livestock-server/src/main/java/com/smartlivestock/iot/infrastructure/mq/
PASS | GpsLogEventConsumer.java:331                             | smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/m
PASS | StaticDriftGate.java:68                                  | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/qual
PASS | ranch_page.dart:170                                      | .claude/worktrees/fix-wizard-geometry-self-intersect/Mobile/mobile_app/lib/fea

== 10 PASS / 0 FAIL ==
```

---

## 收尾记录（2026-12-28 18:40，test 复测）

- T1：A3 回填后 328（0fba38）持久行 HISTORICAL_REST / LOW（e_p95=27.49、rest_sample_count=13），最新告警 12728 MARGINAL / HISTORICAL；355（0fb98f）保持 DEFAULT（B2 预期）。详见实施记录 §6。
- T2：test 部署后新增 286 帧、跨源近邻对新增 0（此前 7 天累计 460 对）。
- T3：首轮留白修复（MR !162）后复测标记仍被裁到弹层下方（top 486–518），追加 MR !163 把牲畜标记点纳入首帧取景 bounds；复测 6 个可见标记 top 378–436 位于弹层上方可见区，2 个 STALE 不渲染地图标记、围栏页显示 `fenceTileLivestockSubGps` 计数文案（8 头均 STALE 时显示含 8 头无GPS，不再误报「全部已定位」）。
