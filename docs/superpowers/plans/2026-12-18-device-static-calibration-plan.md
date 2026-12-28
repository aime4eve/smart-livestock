# 设备静态定位校准 实施计划（P0 + P1a + P1b）

> 依据：spec v1.2（`docs/superpowers/specs/2026-12-18-device-static-calibration-feature-spec.md`，已批准）。
> 执行准则（用户裁决 2026-09-29）：子智能体**串行**逐 Task 实施，每 Task 先过本计划的验证步骤再进下一个；主智能体逐 Task 评审（对照 spec 验收、AGENTS 规范、lessons-learned）；P1b 末尾主智能体内建浏览器端到端验证后才部署 dev。
> 真机验证设备：306（`0fb992`，AGENTIC 通道）、514（`126572`，TB 直连通道）。
> 每个服务端 Task 完成即跑目标单测；分支 `feat/device-static-calibration`，全部完成后一次 precheck + MR。

## Task 0 · 视觉保真准备（feature 流程硬性步骤）

- 从原型 `:root` 提取设计令牌 → `Mobile/mobile_app/lib/core/theme/` 落地映射表（颜色/圆角/阴影/字号）；
- 生成 i18n 键清单（`calibration*`、`thresholdOverride*`、`qualityLayers*` 前缀，中英 arb 骨架）；
- 产出：`docs/prototypes/2026-12-18-device-static-calibration-tokens.md`（令牌→theme→组件对照表）。
- 验证：令牌数与原型 :root 一致；arb 键 `flutter gen-l10n` 零缺失。

## P0 · 接入链（服务端，两 Task）

### Task 1 · 解析 + 落库

- `AgenticPlatformReportData`：白名单加 `hdop`（**合理性校验 0<hdop<50，仿 putAccuracyIfPlausible 防脏值**）、`satelliteNum`→`satelliteCount`（合理性 0<sat<60）；`TbTelemetryFrameParser` 同步，**双键别名**（`"hdop","hdopValue"`、`"satelliteNum","satellites"`——TB 侧键名未实测，仿 accuracy 双键模式防漏）；
- 迁移 `V20261219100000__gps_hdop_satellites.sql`：`gps_logs`、`device_telemetry_logs` 各加 `hdop NUMERIC(4,1)`、`satellite_count INT`（纯增量）；
- 两表 JPA 实体 + 写入链（`TelemetryIngestionService`/`GpsIngestionTaskProcessor` 读 → 持久化）。
- 验证：单测（AGENTIC decodeData 含 hdop/satelliteNum 样本 → readings 键；TB 样本同）；全新库迁移跑通（#20）；部署 dev 后 306 抽样帧 `gps_logs.hdop` 非空。

### Task 2 · 引擎上下文携带

- `FenceAlertContext` 加 `hdop`、`satelliteCount`（`GpsLogEventConsumer` 装配处透传；旧固件 NULL）。
- 验证：单测 context 装配（有值/NULL 两态）+ **3 个旧构造器编译通过且新字段为 null**；`compileJava`。

## P1a · 服务端核心（八 Task）

### Task 3 · e_static_source 列迁移

- `V20261219110000__e_static_source_column.sql`（**单事务**）：加列 `e_static_source VARCHAR(30) NOT NULL DEFAULT 'MODEL_DEFAULT'` + CHECK 四值 + 从 details JSONB 回填（**通用回填 SQL 保留不删**——dev 实测=0，但 test/86/223 未知，只是验收不要求覆盖该分支）；
- `DeviceGpsQualityRecomputeService`：details **停写** staticSource；domain/entity/mapper 加列。
- 验证：迁移测试（Testcontainers）；重算后 details 无 staticSource 键（验收 #8/#10）。

### Task 4 · 会话表

- `V20261219120000__device_calibration_sessions.sql`：spec §3 全字段（status/abort_reason/source 枚举 CHECK；`source` 与 `e_static_source` 正交注释）；
- domain + repository + 实体映射。
- 验证：迁移 + 装配测试。

### Task 5 · StaticErrorResolver + P6

- 新组件 `StaticErrorResolver`：优先级链 CALIBRATION_SESSION(30d, `ended_at`) > CALIBRATION_POINT(LOOKBACK 语义) > REPORTED_ACCURACY(p6-enabled) > MODEL_DEFAULT；读会话表；
- `ReportedAccuracyStaticSource`（P6）：近 7 天 gps_logs.accuracy ≥50 帧 → P90 钳位 [5,50]；**不进 AUTO 包络链**；
- `HistoricalRestQualityProvider.staticEstimate` 改造为 resolver 的 CALIBRATION_POINT 源（帧入参与语义不变，R2）；`AutoDeviceQualityProvider` engine-uses=static 时调 resolver（含 null 回退 MODEL_DEFAULT）；
- `GpsQualityProperties` 加 `p6-enabled=false`。
- 验证：resolver 单测（四优先级矩阵、空回退、新鲜度边界、p6 开关两态）；AUTO 开关既有四用例不回归。

### Task 6 · 引擎演进

- `ThreeLevelFenceAlertEngine`：①帧质量闸门〔P3 落点明确〕——**在引擎两个入口前置判定**〔N1〕（`onFix` **与 `onRebaseline`**——consumer 分别分发两入口，RECOVERY/LONG_GAP 首帧经 `rebaseline()→stateAt()` 重设基线，同样不得用坏几何帧：`context.hdop()>5 || satelliteCount()<4` → 直接 return，不评估不重设基线）；**不落 consumer**（降 effectiveTrusted 会连带 DRIFT 状态机/driftStreak/TRANSPORT 判定，影响面超出围栏）；raw fix 的推进由 consumer 既有路径自然完成，闸门不干预；②门槛 `T = max(10, E, min(accuracy,100)) × HDOP系数(≤2→1.0 / 2–4→1.5 / 4–5→3.0，缺失→1.0)`；③速度证据：区间推算速度 ≥0.3 m/s 且 5–30 min 时距，可替代步数进快速路径；④accuracy 准入（快速路径）与参与封顶两套逻辑分开实现（复审小项）。
- 验证：**S1–S5 全绿回归**；新维度单测：**坏几何帧跳过且不改变 movementState/driftStreak**〔P3〕、**RECOVERY 分支坏几何帧不重设基线**〔N1〕、系数三档、accuracy=300→T 按 100（B3）、速度证据替代步数、旧固件 NULL 帧行为与现状逐字节一致（验收 #3/#5）。

### Task 7 · 会话 API + 生命周期

- POST/GET/finish/abandon（farm-scoped，owner 权限）；finish 409 规则（仅 IN_PROGRESS 未离圈）；帧到达挂钩：IN_PROGRESS 会话入帧、离圈自动 ABANDONED；TTL 24h 惰性判定（配置并入 `GpsQualityProperties`（Task 5 已改该类）：`session-timeout-hours=24`，避免新建第二个 properties 类）；finish → 同步 `recompute(deviceId)`（§5.6 单一权威）；
- 锚尺分离计算：会话帧中位数基准 P90，钳位 [5,50]，≥20 帧合格。
- 验证：API 单测（合格/帧不足/离圈/TTL/409 五路径）；i18n 错误键双语。

### Task 8 · threshold-override

- `device_gps_quality.threshold_override_m` 列（并入 Task 3 迁移亦可）；PUT/DELETE + PUT 时护栏校验（400 `error.thresholdOutOfGuardrail`）；
- 引擎取值链〔N3 注入点〕：**override 在 `AutoDeviceQualityProvider.applyEngineUses()` 注入**（读 override + 读侧校验 ∈[0.5×E,2×E] → `withEMeters`）——引擎只经 `qualityProvider.estimate()` 取值，**不改引擎签名**；GET 返回 `overrideValid`。
- 验证：单测（写入/失效/删除/引擎取值三态，B4 全路径）。

### Task 9 · admin 检验会话回写 + E 口径展示〔P1/P2 重写〕

- **挂钩点 = STATIC 检查创建时**（admin 检验会话是回溯式的：`endedAt` 必填、无 end 端点）：`GpsQualityTestService.create()` 成功后，若 `testType==STATIC && rtkPointId!=null` → 以该 RTK 点位为基准计算 P90（钳位 [5,50]）→ 经 **`CalibrationSessionWriteback` 服务**〔N2〕写 `device_calibration_sessions(source=ADMIN_SESSION, ended_at=会话结束时间)` → 同步 `recompute(deviceId)`（§5.6 单一权威，resolver 顺位 1 生效）；**`testRepository.save()` 共 5 处写入点**（手工 create 仅 1 处；`GpsQualityBatchImportService:219/315`、`TrajectoryImportService:218`、`TrajectoryReportService:207`、`TrackLineCheckService:170`）——**批量导入的 STATIC+RTK 行必须同样调用 Writeback 服务**，否则 e_static 不更新违反单一权威；
- **E 口径展示收窄〔P2/N4〕**：`GpsQualityCalculator` **新增 p90 输出**（现仅 p50/p95/p99/max，`GpsQualityStats` record 同步加字段）；仅 STATIC 报告新增 `eP90` 展示字段；**admin 路径与自助会话路径的帧过滤统一为 step=0**（calculator 现以 stepNumber>0 剔除可疑帧——同一设备两条来源的 E 必须可比）；**`p95` 字段与 15/25/40 分级阈值一律不动**（P90 数值天然低于 P95，沿用旧阈值会把设备普遍抬高一档）；DYNAMIC 报告不涉；报告页标注「E 口径：P90（2026-12-18 起）」，历史不回溯。
- 〔N5〕**模块依赖方向**：`GpsQualityTestService`（iot）→ `DeviceGpsQualityRecomputeService`（ranch.application.quality）无先例——Writeback 服务按 `ranch.domain.port` 风格**由 iot 定义端口、ranch 提供实现**，不添 iot→ranch.application 直连。
- 验证：创建 STATIC 检验（endedAt 已填）→ e_static 更新且 e_static_source=CALIBRATION_SESSION（验收 #7）；批量导入 STATIC 行同样触发；报告 p95 分级与改动前一致。

### Task 10 · 三层查询 API

- GET `/farms/{farmId}/devices/{deviceId}/quality`：三层值 + 来源 + 上次会话 + 当前 T + override 状态。**不与既有 `DeviceQualityController` 的 `/devices/{id}/gps-quality`、`/farms/{id}/gps-quality` 合并或重构——新端点只服务三层展示**。
- 验证：API 单测 + 306 真机数据冒烟（curl 200 业务字段非空，#25）。

### Task 11 · P1a 集成回归 + dev 部署

- 全量 precheck（后端 + flutter analyze/test）+ remote-integration（失败集合不扩大）；
- 部署 dev：迁移、306 落库抽样 ≥70%、514 TB 通道 hdop/satelliteNum 抽样、（p6 off 状态）fleet e_static 无变化；**迁移前后 `device_gps_quality` 行数与 `e_static_m` 值逐行相等（除 e_static_source 新列）——P1a 最便宜的回归证据**。
- 验证：spec 验收 #1/#3/#5/#8/#10 于 dev 落地；结果记入战役文档新篇。

## P1b · Mobile（五 Task）

### Task 12 · i18n + theme 落地
- Task 0 产出的 arb 键值补全（中英同步）+ theme 令牌进代码。
- 验证：`flutter gen-l10n` + `flutter analyze` 零问题。

### Task 13 · M0 入口 + M1 概览
- 「我的」菜单 `CalibrationEntryTile`（待标定 badge）+ 设备详情入口卡 + M1 列表（E 值 + 来源徽标四态）+ API 接线（FarmScoped 基类，§5 切换刷新纪律）。
- 验证：widget 测试 + 假数据可达性倒查（#25：owner 从「我的」2 击达 M1）。

### Task 14 · M2 会话进行中
- `AnchorMap`（flutter_map：锚 pin/50m 虚线圈/帧点/帧群中心环）+ `SessionProgressRing` + 离圈警告 + GET 轮询实时统计；创建/放弃。
- 验证：widget 测试（含作废态）；地图层复用不新建栈。

### Task 15 · M3 结果 + M4 调节
- `BeforeAfterCompare`、`ThresholdRuler`（刻度 max(10,E,min(acc,100))、白话两区文案+可展开解释）；`GuardrailSlider`（0.5×–2×、失效标灰态）+ PUT/DELETE 接线。
- 验证：widget 测试（含 overrideValid=false 态）；文案全部走 arb（机械门禁 verify_claims 零 FAIL）。

### Task 16 · 端到端浏览器走查（主智能体）

- Playwright MCP 走 M0→M4 主旅程 + 截图留证（对照原型保真 + spec 验收 #9）。
- 验证：走查记录 + 截图归档 `docs/testing/evidence/calibration-2026-12/`。

### Task 17 · 收尾

- dev 部署 → 用户集成测试 → precheck → MR（mr-gates 需用户批准）→ 关联议题更新。

## 里程碑与回滚

| 里程碑 | 判据 | 回滚点 |
|---|---|---|
| P0 完成 | Task 1–2 验证绿 + dev 306 抽样 | 独立 MR 可单独回滚（列纯增量，解析白名单无行为变化） |
| P1a 完成 | Task 3–11 + S1–S5 回归 | `engine-uses=p95` 一键回退 E 取值层；**注意 override 与新引擎规则（HDOP 系数、速度证据、质量闸门）不随该开关关闭，独立回退靠 MR revert**；p6 默认 off |
| P1b 完成 | Task 12–17 + 端到端走查 | UI 独立 MR |

P2（Web W1/W2、HDOP 分档标定、P6 灰度全量）待 P1a 语料积累后另行出计划。
