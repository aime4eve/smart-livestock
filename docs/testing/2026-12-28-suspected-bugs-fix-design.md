# 2026-12-28 疑似 bug 修复方案设计（待用户批准后实施）

> 状态：**方案已获用户批准并于 2026-12-28 晚实施**（分支 `fix/suspected-bugs-2026-12-28`）。按 AGENTS §3 硬性规则，以下编码项须先经用户明确批准再动手；涉及 Flyway 迁移/共享 `shared/` 的部分另需单独确认（§0）。T4 只有 #16 评论，无编码项。本文件与 root-cause、tickets 两份文档配套，引用证据均在 docs/testing/evidence/suspected-bugs-2026-12-28/。

> **裁决与实施（2026-12-28 晚，用户批准）**：T1 = A1（仅 HISTORICAL_REST 取样下界例外）+ A2（UNCALIBRATED + CALIBRATION_SESSION 按 e_static 分档）+ A3（test 回填 0fba38）；355（0fb98f）按 **B2** 处理（解绑冻结属预期，不改码、不纳入重算）。T2 = 方案 A（先到先得 ±2 s 同坐标异源判重，不清理存量 460 对）。T3 = STALE 并入未定位集合 + 空集合/0 头不显示「全部已定位」+ 新增中英文 arb 键 `fenceTileLivestockSubNoSignal`。用户裁决"单分支全量抢今天（QA 17:00 结束）"，已实现；**实测 setTrustStart 不触发同步重算**（与上方 A3 描述"接口含重算"不符），故新增 `POST /api/v1/admin/devices/{deviceId}/calibration/recompute` 端点，回填顺序改为 set-trust-start → recompute。实施细节与验证见 [2026-12-28-suspected-bugs-fix-implementation.md](2026-12-28-suspected-bugs-fix-implementation.md)。

---

## T1：设备质量分层停在 DEFAULT / 告警行显示「低置信」（0fba38；0fb98f 同形态）

### 1. 需求理解与目标

让有有效标定会话的设备，其质量分层能正常从历史 rest 帧重算（source=HISTORICAL_REST），使围栏告警的置信度反映真实精度；同时不破坏 lifecycle spec 已定的信任起点语义。

现状三句话：

- 328（0fba38，牲畜 118 胡-fba38）会话 12-22 11:18:47 UTC 结束，绑定时（12-23 01:26:23 UTC）writer 1 把 effective_since 写成绑定时刻；历史 rest 窗口硬切在绑定后，只剩 34 帧/5 rest→0 个合格窗→回退 DEFAULT/UNCALIBRATED/30 m；告警行以 LOW/DEFAULT 显示「低置信」（app_zh.arb 键 fenceConfidenceLow）。
- 355（0fb98f，牲畜 35）12-20 13:16:39 绑定、13:17:21 解绑；recomputeAll 只扫已安装设备（DeviceGpsQualityRecomputeService.java:41-50），质量行冻结在 12-20 23:08:52（会话结束那次重算）。
- 引擎侧 E 仍取 e_static=9.73 m（engine-uses=static 默认，GpsQualityProperties.java:41），围栏判定阈值不受 DEFAULT 影响；受影响的是置信度派生（ThreeLevelFenceAlertEngine.java:838-864 的 UNCALIBRATED→LOW）与静态漂移门（GpsLogEventConsumer.java:331 读 e_p95_m=30→包络 45 m，当前 SHADOW 模式只记日志）。

### 2. 方案选项（需用户裁决，三选或组合）

**A1：绑定时的信任起点对"已完成会话"做例外（推荐作为根治方向，但改口径）**

- 语义：若设备存在未被失效的 COMPLETED 标定会话，且会话结束早于绑定时刻，则 writer 1 写 effective_since 时取 min(bindingNow, 会话起点)（或会话窗起点前移）；另一实现粒度是只对 HISTORICAL_REST 取样下界做例外（"会话已 COMPLETED 时 max(now−30d, sessionStart) 取代 max(now−30d, effective_since)"），不影响标定点/上报精度窗口的信任起点语义。
- 改动点（较小粒度版本）：
  - CalibrationQueryAdapter.markTrustStart（CalibrationQueryAdapter.java:135-165）：现有逻辑为"已有 effective_since 则 no-op、否则 clamp 后写现在"；例外需要在 writer 1 三个调用方之前/之内能读到最新 COMPLETED 会话。更清晰的做法是在三个绑定点先解析会话起点再传参：
  - `DeviceHubProvisioningService.java:240`、`TbDeviceProvisioningService.java:345`、`InstallationApplicationService.java:92`：`markTrustStart(deviceId, Instant.now())` 改为传解析后的起点；
  - `CalibrationQueryPort`（CalibrationQueryPort.java:46-50）文档契约与语义注释同步修改；
  - 规格：docs/superpowers/specs/2026-12-19-calibration-lifecycle-e-semantics-spec.md §2.1（:117-125）与 §:194 的会话窗例外条款需更新；
  - 单测：`CalibrationQueryAdapter` 多场景（已有起点 no-op、会话先于/晚于绑定、无会话）、`HistoricalRestQualityProvider` 窗口口径。
- 语义影响与风险：effective_since 的通用语义（信任起点）会被放宽到会话起点；若产品认为"绑定前数据不可信"是刻意规则，则不应在全局改，只能按 HISTORICAL_REST 专用例外；需要更新 spec 决策记录并接受测试基线相应变化。
- 预期效果：328 恢复 12-22 04:00–10:00 的 4 个合格窗（7/11/17/11 帧）→ 重算命中 HISTORICAL_REST（e_p95 约为重算值而非 30）；后续重算持续有窗。355 仍需解绑冻结方案配合（下方）。

**A2：告警置信度派生识别"已标定"（可与 A1 独立，改动集中）**

- 位置：`ThreeLevelFenceAlertEngine.java:838-864`：confidence 派生当前只看置信度枚举；对 confidence=UNCALIBRATED 但 `e_static_source=CALIBRATION_SESSION`（即已有静态标定权威）的设备，不再直接判 LOW，改用 e_static 与围栏 buffer 的比例（小围栏→MARGINAL 等既有规则）。
- 需要：质量行 DTO/实体把 e_static_source 或等价标志传到引擎；补引擎单测（UNCALIBRATED+已标定→按 e 与 D 比例；UNCALIBRATED+无标定→LOW）；规格中置信度派生表同步。
- 局限：只改告警文案语义，不改质量分层（告警/报表里 source 仍是 DEFAULT）；若要与"质量分层正确性"一并验收，建议 A1+A2 组合。

**A3：数据面回填（不改码，立即缓解，推荐先做）**

- 走管理端信任起点回填接口（CalibrationLifecycleAdminController.java:81-88 的 setTrustStart，writer 2 无条件写 effective_since 并触发重算）——批准后在 test 环境对 328 把 effective_since 设为会话起点（12-22 04:00:00 UTC 或会话 started_at），等待/触发重算并复核 source / confidence / 告警行；
- 355 是否回填/是否允许对解绑设备重算，属运维口径，需用户裁决；若走接口无该设备权限或编号不同需先核。

### 3. 解绑冻结子问题（355）方案

- 选项 B1：recomputeAll 的扫描集合从 findInstalledDeviceSignals 改为"有 device_gps_quality 行的设备 ∪ 已安装设备"（DeviceGpsQualityRecomputeService.java:41-50 + 仓储查询）。语义：解绑设备继续按 trusted 数据重算（对回看历史有意义）；代价：无人使用的设备持续占用每日重算。
- 选项 B2：绑定/解绑生命周期明确"解绑即冻结质量行"，文档写明这是预期（那 355 的 DEFAULT 只是停机前未重算的结果，不算 bug）。需用户确认哪种符合产品预期。
- 选项 B3：让解绑前先强制一次重算（在解绑事务后触发；与现有事件时序相关，改动在 InstallationApplicationService 解绑路径），最轻。

### 4. 验收标准（编码后）

- 0fba38：重算后 device_gps_quality.source=HISTORICAL_REST，confidence 非 UNCALIBRATED；下一批围栏告警 confidence≠LOW（或告警行不再显示「低置信」）；静态漂移门（ENFORCE 模式）包络从 45 m 收敛到 1.5×e_static。
- 0fb98f：按用户裁决的 B 方案落地后可查或不查（写明口径）。
- 回归：现有质量/告警单测与新增单测全过；`ApplicationContextBootTest`（若改装配）取上下文启动证据；precheck-ci 通过；改前端文案时 flutter analyze + gen-l10n 无缺失键。
- 规则：任何改变 effective_since 语义的代码改动前，先更新 spec 并让用户签字。

### 5. 风险与回滚

- 风险：改写信任起点口径影响所有设备的质量分层（历史帧提前纳入）；A2 可能让"未标定但已有静态源"的告警从 LOW 升为 MARGINAL，改变告警噪声。
- 回滚：A1/A2 为纯代码回滚（无 schema 变更）；A3 为数据操作，回填前记录旧 effective_since，可按记录恢复并再触发重算。

---

## T2：双源写入导致 gps_logs 重复帧（0fb9fb / 0fb98e / 1264ef）

### 1. 需求理解与目标

同一帧遥测经 THINGSBOARD（毫秒时间）与 AGENTIC_PLATFORM（整秒时间）两条入站链落成两条 gps_logs，时间错位 0.1–4.1 s 绕过 (device_id, recorded_at) 唯一键；7 天 460 对，围栏引擎/运动日志/质量统计对同一位置重复评估。目标：同一报告帧只保留一条业务 GPS 记录（或下游只见一条），且不动 #168 的世界时语义、不改设备端/代理。

### 2. 方案选项

**方案 A（推荐）：入库前跨源判重（同设备 ±2 s 同坐标异源已存在则跳过后到者）**

- 位置：GpsLogApplicationService.logGps（GpsLogApplicationService.java:29-42）在 save 前查"同 device_id 且 recorded_at 在 ±2 s 内、异源、坐标相同（或距离 ≤ 0.5 m）"的既有行；命中则不入库、不发 GpsLogUpdatedEvent，并写入 meter/counter 日志（可观测重复率）。
- 或更早层：TelemetryIngestionService.enqueueGps（TelemetryIngestionService.java:481-528）入队前判断，减少 gps_ingestion_tasks 处理开销；但两处都可（先在 logGps 收敛最小改动面）。TB 侧现有 `TelemetryDedupApplicationService`（TelemetryDedupApplicationService.java:33-34 注释说 dual-track 双行是既有设计）只覆盖 tb-rest 通道，本方案明确把它改为跨源唯一，需同步修注释与规格（设计用语更新）。
- 保留规则（需用户拍板）：建议**先到先得**（先入库者保留，后续异源帧丢弃），不区分源优先级——理由：两条链共享同一物理帧，替换会抖动且需要处理已发事件回撤；若产品更偏好毫秒帧，可改为"TB 优先：AP 帧入库前先查 TB 存在则丢弃；TB 帧后到时若已有 AP 帧在 ±2 s 内同坐标则替换/丢弃"——复杂度更高，不推荐首发。
- 改动文件：GpsLogApplicationService.java（或 TelemetryIngestionService.java）、新增/复用 `GpsLogRepository` 查询（现有 idx_gps_logs_device_time 可用）、`TelemetryDedupApplicationService` 注释/规格同步、新增单测（双源同帧、异坐标不丢、±2 s 边界、30 s 正常节拍不丢）。
- 验收：7 天统计口径下 379/512/204 双源行数不再增长、近邻对归零（或仅余真实再次上报）；新帧在围栏/质量统计中只出现一条。

**方案 B：唯一键容窗（表达式唯一索引/入库前时间归整到秒）**

- 需 Flyway 迁移清理历史 460 对 + 建表达式唯一索引（date_trunc('second', recorded_at)）；风险高：同秒真实两帧会被合并，30 s 节拍场景安全但极端上报补发会误杀；需改查询侧与迁移回滚方案。列入备选，除非 A 不可行。

**方案 C：查询侧去重（围栏引擎、轨迹/报表 SQL）**

- 所有消费方都要改，漏一处仍重复；不动入库，不推荐单独使用。

**立即缓解（不改码）**：无（只读阶段不做数据清理；若批准，可对 test 环境存量 460 对按方案 A 规则清理并留审计，需另行批准）。

### 3. 验收标准（编码后）

- 379 新帧：同一 (device_id, 秒级) 只 1 行；`t2` 近邻对查询归零；
- 不丢真实 30 s 帧（对照 306/328 无重复设备，行数/帧数不变）；
- 围栏告警与运动日志近重复点消失；
- 回归：gps_logs 写入/去重单测、`GpsLogEventConsumer` 去重与运动评估单测；仅改后端→precheck-ci；若涉迁移→加跑远程集成测试并全新库验证（AGENTS §5b）/#20。
- 不做：不动 #168 时间解析、不改 TB/AP 抓取协议、不改设备端。

### 4. 风险与回滚

- 风险：±2 s 窗口若过宽在"设备 1 秒内连续两个真实定位"时误杀（现有设备 30 s 节拍，实际风险低；建议阈值可配并默认 2 s）；若某源延迟大，跨源配对窗口可能错过（保持慢路径）。
- 回滚：代码回滚无 schema 变更（方案 A）；方案 B 需迁移回滚脚本与 460 对数据备份。

---

## T3：web 地图初始取景未避让底部弹层 + 「全部已定位」空集合误报

### 1. 需求理解与目标

默认视口下 6 头牲畜标记位于底部弹层遮挡区（y=663–740，弹层自约 y=460 起）；取景逻辑与其他两条相机路径的遮挡避让不一致。同时围栏页 tile 副文案「全部已定位」（app_zh.arb 键 fenceTileLivestockSubOk）只按 noPositionCodes 为空判断，3 头 STALE、5 头 DELAYED 或空信号集合均显示同一文案，掩盖定位状态。

### 2. 修复设计

**Fix 1（必做，根因）：首帧取景避让弹层**

- ranch_page.dart 第 2603 行 的 `const EdgeInsets.all(48)` 改为 `EdgeInsets.fromLTRB(48, 48, 48, _sheetOcclusionHeight(context) + 16)`（与 `_fitCameraToFence`（ranch_page.dart:170）和 `_restoreFarmCamera`（ranch_page.dart:2509-2514）一致）。
- 时序核查：首帧 `_centerOnFarmOnce` 执行时弹层高度（ranch_page.dart:620-627）是否已由当前快照状态确定；若可能在弹层状态变化后才可用，需在弹层就绪/状态切换时重新 fit（只补一次，不覆盖用户手动缩放）。验收：默认 1440×900 下 6 个标记 bbox 全部落在可见地图区（y < 弹层顶），围栏几何仍完整。
- 影响范围：仅 Mobile/mobile_app 前端；不改数据/API。

**Fix 2（并入本单，独立小 bug）：定位状态文案**

- `ranch_page.dart:368-373` 的 noPositionCodes 只认位置 null 或 freshness=missing；STALE 不算"未定位"（SignalQueryService.java:575-578 判定 FRESH≤120 s、DELAYED≤600 s、STALE>600 s）。建议：区分"无定位"与"定位过期/无信号"两种集合，或在 noPositionCodes 纳入 STALE（按产品语义）。
- `ranch_fence_tab.dart:175-180`：noPositionCodes.isEmpty 命中「全部已定位」；需加"信号集合非空且已加载"（以及围栏内牲畜数>0）门控，否则不显示或显示其它既有状态文案。
- 新文案须先补中英 arb 键（建议键名 fencetile 前缀新键，如 fenceTileLivestockSubNoSignal / fenceTileLivestockSubUnpositioned），不得硬编码；实施时用 gen-l10n 校键。
- 验收：3 头 STALE 时不再显示「全部已定位」；空 store/加载中不误报；中英对齐。

### 3. 验证与部署（编码后）

- `flutter analyze` + 相关 widget 测试（含 marker bbox 回归或 golden 按环境 skip 规则）；
- 重新 `Mobile/mobile_app/build_web.sh` → `./scripts/deploy.sh dev` 部署，浏览器复走默认视图+围栏页，截图留证；与 PM 截图基线对照。
- 本阶段不编码；修复后由主智能体内建浏览器端到端验收（AGENTS §3 执行准则）。

### 4. 风险与回滚

- Fix 1 属布局参数修正，风险低；注意小屏/极端弹层高度下相机 fit 是否溢出（用 clamp 限制 padding ≤ 高度一半）；回滚为单文件改动。
- Fix 2 涉及文案与状态判断，需产品确认 STALE 语义是否等同于"未定位"。

---

## 依赖、优先级与裁决清单（待用户）

1. **T3 先修**（纯前端、根因确定、验收直观）；同时可推进 T2 方案 A（后端、影响面最大但路径清晰）；T1 依赖用户裁决（A1/A2/A3 取舍 + 355 解绑口径 + 是否先做 A3 数据面回填）。
2. 需用户拍板：
   - T1：选 A1（含语义改动+spec 更新）还是 A2（仅置信度派生）还是 A1+A2；是否先执行 A3 数据回填（test 环境、留审计）；355 解绑设备按 B1/B2/B3 哪条口径。
   - T2：方案 A 的保留规则（先到先得 vs TB 优先）与 ±2 s 阈值；是否需要清理存量 460 对。
   - T3：STALE 是否并入"未定位"以及新文案措辞；空集合显示什么状态。
   - 全部：任何改动均按分支→PR→合并（§5c），编码前补四条输出与影响面评审；Flyway 迁移类另等单独确认。
3. 已关闭/不改项的确认：T4 不建单、DRIFT 已关、#168 世界时不碰、O1 真机差异由 QA 回填。

---

## 附：verify_claims 核验输出（交付前实跑）

命令：`python3 -I tools/verify_claims.py docs/testing/2026-12-28-suspected-bugs-fix-design.md`（退出码 0）

```
PASS | 低置信                                                      | 正本全值命中: fenceConfidenceLow
PASS | 全部已定位                                                    | 正本全值命中: fenceTileLivestockSubOk
PASS | DeviceHubProvisioningService.java:240                    | smart-livestock-server/src/main/java/com/smartlivestock/iot/application/Device
PASS | InstallationApplicationService.java:92                   | smart-livestock-server/src/main/java/com/smartlivestock/iot/application/Instal
PASS | TbDeviceProvisioningService.java:345                     | smart-livestock-server/src/main/java/com/smartlivestock/iot/application/TbDevi

== 5 PASS / 0 FAIL ==
```
