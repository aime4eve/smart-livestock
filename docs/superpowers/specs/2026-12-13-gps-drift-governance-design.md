# GPS 漂移治理设计提案 —— 数据质量模块内的「轨迹派生」子域

> 状态：提案（未编码，待裁决）｜日期：2026-12-13｜作者：lead
> 关联：NIX-220（原始 GPS 帧不可变）、`docs/reference/gps-quality-criteria.md`
> 实证数据：test 环境设备 `0095690600028590`（device_id=454，畜只 AU-TEST-001 / livestock 16，牧场 4），2026-11-13 ~ 2026-12-09（UTC）

## 0. 结论（TL;DR）

1. **能，但不是「在质量评分里加一个滤波函数」。** 现在的数据质量模块是离线裁判（拿 RTK 真值给设备打分），没有运行时位置输出；要解决漂移，必须新增一条**派生链路**：读原始 `gps_logs` → 产出可直接用于围栏/地图/里程的位置序列，原始行一行不改（NIX-220）。
2. **漂移要分两种治。** 稀疏尖峰（一次 40~220 m、几天一次）用门限+中值；常态噪声（半径 5~20 m）只能靠**静止段质心**压；Kalman 只负责运动段，不要指望它压静止漂移。
3. **28590 是最有力的证据。** 静止 26 天、1275 个点：原始径向偏差 P50 6.0 m / P95 17.0 m / 最远 216.8 m；同一序列离线做 5 点中值后 P95 9.0 m / 最远 18.8 m（离线模拟，非上线实测）。同期这头「不动的牛」产生了 **18 条 CRITICAL 越栏 + 25 条接近围栏误报**（43 条 / 26 天）。
4. **现有防护没拦住，是量纲问题。** 速度门控的判据是物种上限 5.0 m/s（`LivestockSpecies.CATTLE(5.0)`），而 30 分钟漂 216 m 的隐含速度只有 0.12 m/s；单步 200 m 规则在 1274 步里只命中 1 步。用运动学上限去拦静止漂移，数学上不可能成立。
5. **建议先做 P0**（逐点标记 + 静止判定 + 质心 + 评估台，约 3 人日，零新依赖），用 28590 做回归基线、用现有 RTK 测试台做动态 A/B；Kalman 等 P0 的数据说话再上。不建议引入地图匹配、IMM、PostGIS，也不引入任何 GPL/AGPL 代码。
6. **一个前置事实：** `gps_logs.accuracy` **全库 0 / 214,665 非空**，不是 28590 个例。根因在代码而不是固件：`TelemetryIngestionService.enqueueGps`（:412-418）只把 deviceId/lat/lon/recordedAt/source 五个字段放进出箱任务，从不读 `readings` 里的 accuracy。在补这一步之前，所有「按精度加权」只能用残差自估 σ（MAD），不能信厂商字段。

## 1. 问题与边界

### 1.1 固件侧为什么避免不了

- 多径与低仰角卫星在牧场（树、棚、畜体遮挡）是持续存在的；差分/RTK 只在有基准站时成立，项圈成本与功耗不支持。
- 静态解算的误差是**时间相关**的（多径缓慢变化），不是白噪声。设备端能做的是「多星座+长时间平均」，一旦上报间隔是 30 分钟，固件已没有足够样本做主平均。
- 低功耗策略会在静止时降采样/降压，定位质量进一步不可控。

### 1.2 导航系统为什么「看起来没有漂移」

导航的三件套本项目一件都没有：**1 Hz 级采样**、**道路网约束（地图匹配）**、**IMU 航位推算**。它的平滑不是「算法更聪明」，而是「约束更多」。

- 地图匹配把点吸附到道路上，本质是用路网当先验；牧场没有路网，牛是二维自由运动（吃草、绕圈、蹭树），匹配器会把点吸到几公里外的公路上。
- 车道/转弯约束对车辆成立，对牲畜不成立。
- 所以正确做法不是抄导航，而是抄**动物遥测（movement ecology）**：停留点聚合 + 连续时间运动模型 + 异常步长清洗。详见 §6。

### 1.3 本项目可用的信号

| 信号 | 来源 | 可用性 |
|---|---|---|
| 位置序列 + 时间 | `gps_logs`（`V3__create_iot_tables.sql:57`） | 有，30 min 一帧 |
| 定位精度 | `gps_logs.accuracy` | **全库 0 / 214,665 非空**（写入侧未透传，见 §2.3），当前不可依赖 |
| 设备静态误差 E | `device_gps_quality.e_p95_m` | 有，但只对高采样率设备合格（见 §2.3） |
| 活动量 | `activity_logs.activity_index` | 有，可做静止判定的第二票 |
| 加速度/运动强度 | `device_telemetry_logs.accel_* / motion_intensity` | 有，分区表 |
| 围栏几何与 buffer | `fences.vertices / buffer_distance / buffer_polygon` | 有 |
| 数据来源 | `gps_logs.source` | 有（THINGSBOARD / MANUAL_IMPORT / DATAGEN） |

## 2. 现状盘点

### 2.1 已实现的能力（代码事实）

| 机制 | 位置 | 做了什么 | 缺口 |
|---|---|---|---|
| 原始落库 | `TelemetryIngestionService` → `gps_ingestion_tasks` → `GpsIngestionTaskScheduler` | 幂等键 `(device_id, recorded_at)` | 不降噪，设计如此 |
| 速度门控 | `shared/domain/MovementPhysics.java:35` `assess()` + `MovementProfileService.thresholdFor()` | 隐含速度 > 阈值（学习型 profile 优先，否则物种上限）则 `trusted=false` | 28590 的 profile 是 DEFAULT/threshold NULL → 实际 5.0 m/s；静止漂移永远不触发 |
| 查询期可信标记 | `iot/application/TrajectoryTrustService.java` | 200 m 单步、速度上限、非法坐标 → 返回 `trusted/reason` | 只标记，不产出替代位置；200 m 只覆盖极端尖峰 |
| 状态机 | `ranch/infrastructure/mq/GpsLogEventConsumer.java:155` | DRIFT 时**保持**可信位置、原始 lastFix 继续推进；3 次同向漂移判 TRANSPORT | 30 min 间隔下几乎不进 DRIFT（见 §2.3） |
| 规则标记 | `iot/application/GpsDataGovernanceService.java` | 坐标范围、无 fix、不可信移动 → `gps_quality_flags` 日聚合 | 聚合计数，不是逐点派生位置 |
| 质量评分 | `iot/domain/service/GpsQualityCalculator.java`、`DynamicQualityCalculator.java` | 静态 RTK 真值点打分（P95 15/25/40 分档）、动态路线 30 m 匹配 | 离线裁判，不参与运行时 |
| 设备静态误差 E | `ranch/application/quality/HistoricalRestQualityProvider.java` | 近 30 天 2 h 静止窗口散度 p95 → `device_gps_quality.e_p95_m` | 窗口固定 2 h/最少 5 帧，30 min 采样设备永不达标（见 §2.3） |

结论：现有能力全是**「事后标记 / 持有」**，没有任何平滑、轨迹重建、偏差校正；围栏等消费者拿到的仍是原始点。

### 2.2 28590 实测基线（test 环境，只读查询）

数据源：`smart-livestock-server-postgres-1` / `smart_livestock`，`SELECT recorded_at, latitude, longitude FROM gps_logs WHERE device_id=454 ORDER BY recorded_at`（1275 行全部导出本地计算）。

| 指标 | 数值 |
|---|---|
| 设备 / 畜只 | device 454 / `0095690600028590`，livestock 16 `AU-TEST-001`，farm 4，source=THINGSBOARD |
| 窗口 | 2026-11-13 00:15 ~ 2026-12-09 01:17 UTC，跨 26.0 天，25 个有数据日历日 |
| 点数 | 1275，日均中位 53（≈30 min 一帧） |
| `accuracy` 非空 | **0 / 1275**（全库亦为 0 / 214,665） |
| 设备静态误差 E | 30.00 m，source=DEFAULT，confidence=UNCALIBRATED，sample_count=0 |
| 径向偏差（距质心） | mean 7.8 m｜P50 6.0 m｜P95 17.0 m｜P99 39.4 m｜max 216.8 m |
| 分布 | ≤25 m 占 97.9%（1248 点）；>25 m 27 点；>40 m 13 点；>100 m 2 点 |
| 相邻步长 | P50 7.4 m｜P95 24.0 m｜max 218.6 m；>40 m 25 步；>100 m 5 步；>200 m 1 步 |
| 日质心最大互距（26 天） | 7.9 m → 确属真静止，无真实位移 |
| 点位包络 | 南北 304 m × 东西 194 m（被尖峰撑大） |
| 治理 flags | 仅 `gateway_missing` 334 次 / 7 天；`gps_untrusted_move` **0 次** |
| 告警（livestock 16） | FENCE_BREACH 18｜FENCE_APPROACH 25｜DEVICE_OFFLINE 5 |
| 围栏 | `fences` id=8「TEST」，约 30 m × 40 m 小多边形，buffer_distance=50，alert_on_exit=false |

越栏告警原文坐标 `(-31.548212, 115.642344)`，正是距质心 213 m 的那个尖峰点；即**一条 CRITICAL 告警完全由一次 GPS 跳点制造**。

### 2.3 六个关键发现

1. **`accuracy` 全库不可用，根因在写入侧。** `enqueueGps` 不透传 `readings.accuracy`，所以不是固件没给，而是没搬进 `gps_logs`。两件事要分开：① 一行透传（代码修复，见 §10 第 7 项）；② 上游是否真有 HDOP/accuracy（固件/接入侧，需查报文核实）。在两者落地前，替代方案是用窗口残差的 MAD 自估 σ（本设备实测 σ≈8 m 量级）。
2. **速度门控对静止漂移量纲失效。** 30 min 漂 216 m = 0.12 m/s；即使 1 min 漂 200 m 也只有 3.3 m/s < 5.0 m/s。它只能拦住「真·瞬移」，拦不住漂移。
3. **200 m 单步规则只覆盖极端尾部。** 1274 步中命中 1 步；40~200 m 的 24 步全部放行——而这批点足以造成越栏告警。
4. **flags 是聚合计数，不是逐点派生。** 围栏、地图、里程消费者仍读原始点，所以「标记了」并不等于「不误报」。
5. **E 校准对 30 min 采样设备结构性失效。** `HistoricalRestQualityProvider` 固定窗口 2 h、每窗最少 5 帧、窗口散度上限 100 m、回看 30 天；2 h 内最多 4 帧，永远凑不满 5 帧。28590 因此拿到的 E 是兜底 30 m / UNCALIBRATED。全库只有 `HISTORICAL_REST`+HIGH 的 5 台高采样率测试设备有真值（平均 E 68.3 m），其余是 DEFAULT。**结论：E 不能直接当静止门控的 σ**，要么按采样间隔改窗口口径（≥5 帧≈2.5 h），要么用窗口 MAD 自估。
6. **围栏路径缺「慢漂移」判据。** 200 m/2 h 的 `SINGLE_STEP_JUMP` 只存在于读路径 `TrajectoryTrustService`；围栏消费链只有速度上限。低于物种上限的慢漂移（30 min 漂 150 m ≈ 0.083 m/s）会被判 trusted/NORMAL 并推进可信位置，这正是 §2.2 那 18 条误报的产生机理。

## 3. 模块定位：这件事该放在哪

### 3.1 能解决 / 不能解决

| 事项 | 结论 |
|---|---|
| 固件误差源、精度字段缺失 | **不能**（硬件/固件域，只能提需求） |
| 原始帧的可用性标注 | 能（已有，扩展规则即可） |
| 静止/运动判别、派生位置、停留点 | 能（本提案核心） |
| 平滑算法参数标定与回归验收 | 能，且**应该**由质量模块拥有 |
| 围栏告警口径调整 | 能，但要改消费者，需灰度 |

### 3.2 建议的归属：裁判与运动员分离（推荐）

用户问「能否在数据质量模块解决」，准确的回答是：**质量模块应当拥有这个问题的「标准、参数、验收」，但不应拥有运行时输出。**

- 质量模块（ranch/quality）现在给设备打分；如果它同时生产「被评分的平滑位置」，就是用自己加工过的数据给自己打分，评估会失真，且评分口径与 RTK 真值测试绑定，混入运行时会破坏可比性。
- 运行时派生属于 GPS 读取链路（iot），因为 `gps_logs` 的 owner 是 iot，消费者（围栏/地图）也主要经 iot 的查询路径拿点。
- 落地形态：**质量模块新增「派生产物评估」能力**（A/B 报告、静止基线回归、参数标定），**iot 新增「轨迹派生」服务**产出派生表；两边通过派生表 + 算法版本号解耦。

若用户坚持「全部塞进质量模块」，技术上可行（跨上下文读 `gps_logs`），但会形成质量模块 → 围栏的运行时依赖，并在评分链路上引入自评，**不建议**。

### 3.3 与 2026-07-13 未落地方案的关系

`docs/superpowers/plans/2026-07-13-gps-jitter-governance-plan.md` 设计过 `GpsGovernanceService` + `DeviceCalibration` + Redis 位置缓存 + `alert_sensitivity`，代码中不存在（未实施）。本提案不复用其架构，原因：

- 它把「标定」「缓存」「告警灵敏度」耦合在一个服务里，边界过重，一次上线风险大；
- Redis 位置缓存是性能优化，不是漂移治理的必要条件（单设备历史重算 <1 s）；
- 它没有「评估台」这一环，无法证明「平滑没有换来精度损失」。

可复用的是它的结论：**先速度门控、再中值、最后稳定位置**；以及「围栏 buffer 30 m」的口径。

## 4. 目标架构

### 4.1 分层

```
L0  gps_logs（原始，永不改）
      │
L1  逐点质量标记（规则，可重算）───────► gps_point_marks（可选持久化）
      │
L2  静止/运动判别（状态机 + 滞回）
      ├── 静止段 → 加权质心 + 95% 置信椭圆 ──► gps_stay_segments
      └── 运动段 → CV Kalman + 软 ZUPT ──────► gps_track_snapshots
      │
L3  派生位置读取（供围栏 / 地图 / 里程 / 报表）
      │
L4  评估台（质量模块）：静止基线回归 + RTK 动态 A/B + 参数标定
```

### 4.2 数据流与触发

- **在线（近实时）**：`GpsIngestionTaskScheduler` 落库后发事件 → 派生服务按设备增量计算 L1/L2，写派生表；**不在 ingest 主事务里做**（避免拖慢写入，避免与原始写入耦合）。
- **离线（重算）**：按 `(device_id, 天)` 窗口整段重算，用于参数调整、算法升级、历史回填；幂等 upsert。
- **RTS 平滑只在离线**跑，用于历史轨迹页；实时链路只到 Kalman。

### 4.3 数据模型（新增，需批准迁移）

**`gps_track_snapshots`**（派生点，与原始一一对应可选）

| 列 | 类型 | 说明 |
|---|---|---|
| device_id | bigint | |
| recorded_at | timestamptz | 与原始对齐 |
| raw_log_id | bigint | 溯源 |
| latitude / longitude | decimal(10,7) | 派生位置 |
| method | varchar(16) | RAW / CENTROID / KALMAN / RTS |
| sigma_m | decimal(6,2) | 估计 1σ |
| ellipse_major_m / minor_m / azimuth_deg | decimal | 95% 椭圆 |
| algo_version | varchar(16) | 重算依据 |
| created_at | timestamptz | |

唯一键 `(device_id, recorded_at, algo_version)`；索引 `(device_id, recorded_at DESC)`。

三个必须一起处理的约束：

1. **保留期**：`gps_logs` 非分区、`DataRetentionService` 按 `datagen.retention-days:30` 物理 DELETE，派生表不能假设更长的回看窗口；超过 30 天的停留段/轨迹需独立保留策略或明确「随原始一起过期」。
2. **原始可被覆盖**：`ON CONFLICT (device_id, recorded_at) DO UPDATE SET latitude, longitude, accuracy, source`（`SpringDataGpsLogRepository:26-30`）意味「原始不可变」是约定而非数据库约束。同键重投必须让派生行**失效重算**，不能只 insert-ignore。
3. **算法版本**：`algo_version` 进唯一键，参数调整可并存新版本做影子对账，切换即改消费者读哪一版。

**`gps_stay_segments`**（停留段）

| 列 | 说明 |
|---|---|
| device_id, start_at, end_at | 段边界 |
| center_lat / center_lon | 加权质心 |
| radius_m | 95% 半径 |
| n_points | 参与点数 |
| confidence | HIGH / MEDIUM / LOW（点数、时长、活动量） |

**`gps_point_marks`**（可选，逐点标记）

- `device_id, recorded_at, rule_name, severity, reason, algo_version`，唯一 `(device_id, recorded_at, rule_name)`。
- 与现有 `gps_quality_flags` 的分工：后者是**日聚合计数**（运营看板），前者是**逐点证据**（排障与审计）。若不想加表，可只在查询期计算（现状），但无法跨天对账。

### 4.4 消费者改造

| 消费者 | 现状 | 目标 |
|---|---|---|
| 围栏评估 `GpsLogEventConsumer` / `FenceEvaluationGate` | 原始点直接判 | 读派生位置；静止态用质心；加 buffer + dwell + vote-two |
| 轨迹回放 | 原始点 | 默认派生序列，可切原始（灰显） |
| 里程/活动统计 | 原始点 | 派生序列，减少虚增 |
| 最新位置 `GET /gps-logs/latest`（`GpsLogController:40-53`） | 原始点，**完全不打信任标记** | 返回派生位置 + `quality` 字段，或至少带 `trusted` |
| 健康分析 `GpsTrajectoryPortImpl:31-44` | 直接读原始 `gps_logs`，无任何质量过滤 | 读派生序列，或在 ACL 层加静止/尖峰过滤 |
| 数据导出 `DataExportFileWriter:177` | 全量导出，含 DATAGEN 仿真行 | 导出标注 source；轨迹查询补 `source <> 'DATAGEN'` 过滤（现状未过滤） |
| 质量评分 | RTK 真值对比 原始 | 保持口径，增加「滤波前/后」两列 |

## 5. 算法与参数

### 5.1 逐点标记（L1，零依赖）

1. **非法点**：空 / (0,0) / 越界 → INVALID（已有）。
2. **瞬移**：隐含速度 > max(5 m/s, 3σ/dt) → SPEED（已有，但注意它拦不住静止漂移）。
3. **单步尖峰**：相邻步长 > 200 m → JUMP（已有）。
4. **孤立尖峰（新增）**：`d(i-1,i) + d(i,i+1) > 1.8 × d(i-1,i+1)` 且该点距两邻点中位 > 40 m → SPIKE。三角不等式判据，专抓「跳出去又跳回来」。
5. **静止期位移（新增）**：设备处于 STATIONARY 时，单点距质心 > max(40 m, 4σ) → STATIC_OUTLIER。
6. **量级塌缩（新增，独立于漂移）**：相邻两帧小数部分高度吻合（纬度或经度的小数位差 < 0.01°）但整数度变化 > 1°，即前导位丢失（真实案例 `112.851088 → 0.851088`，39/93,662 帧、14 台设备）→ SCALE_COLLAPSE。现有三条规则一条都命中不了，属治理规则缺口。

原则：**只标记、不删除、不覆盖原始**（NIX-220）。

### 5.2 静止/运动判别（L2）

- 窗口：最近 6 帧（30 min 采样 ≈ 3 h）；最少 3 帧。
- 静止判据：窗口内**最大成对距离 ≤ max(30 m, 3×MAD)**，且（有活动量时）`activity_index` 低于该畜只 P20。
- 滞回：连续 2 个窗口满足才进 STATIONARY；出现「连续 2 帧位移 > 40 m 且同向」或活动量跃升才退出。
- 输出：STATIONARY / MOVING / UNKNOWN（点数不足或数据中断）。

**为什么不用单点速度判静止**：30 min 间隔下，1 帧位移 20 m 既可能是走也可能是漂，必须看窗口统计与活动量。

### 5.3 静止段：加权质心 + 椭圆（L2，核心收益）

- 质心：`Σ(pᵢ/σᵢ²)/Σ(1/σᵢ²)`；σ 优先级：`accuracy`（当前全库为 NULL）> 已校准的 E（`device_gps_quality`，当前仅高采样率设备可用）> 窗口 MAD（不低于 3 m）。
- 输出不是「最新一帧」，而是「当前停留段的中心」；停留段内位置**保持不变**，直到退出静止。
- 95% 椭圆：残差协方差特征分解，半轴 `sqrt(5.991·λᵢ)`，前端按椭圆画范围而不是一个点。
- 边界：停留段最长 12 h 强制重估一次，避免把「极慢真实移动」永久钉死。

**离线验证（28590，5 点中值近似质心效果）**：P50 6.0→3.7 m、P95 17.0→9.0 m、P99 39.4→13.3 m、max 216.8→18.8 m。这是**用全窗口质心的乐观上界**，上线版是滑动窗口，效果会略低，但量级可信。

### 5.4 运动段：CV Kalman（P1，可选依赖）

- 状态 `[x, y, vx, vy]`；`A(dt)` 用**真实 dt**（30 min 采样下 dt 抖动是头号杀手，绝不能假设等间隔）。
- 过程噪声：`σa = 0.3 m/s²`（走）/ `1.0`（跑），`Q = G·σa²·Gᵀ`。
- 观测噪声：`R = σ²`（accuracy 或 MAD 自估）。
- 坐标：先投影到以牧场中心为原点的 ENU 米制平面（等距圆柱近似），再滤波；避免经纬度直接进 KF。
- 抗差：新息 > 3σ 时**降权并标记**，不硬拒绝（与 NIX-220 一致）。
- 数值：协方差用 Joseph 形式或对称化，防止长时间运行发散。

### 5.5 软 ZUPT（P1）

静止态给滤波器追加伪观测 `v=0`，`R_v=(0.2 m/s)²`。这不是真 ZUPT（没有陀螺），作用是把速度状态钉住，防止滤波器把静止噪声解释成慢速移动。

### 5.6 离线 RTS（P2）

按 `(device, day)` 反向递推，仅用于历史轨迹展示与回放；不进入实时链路。

### 5.7 围栏侧降噪（与算法同等重要）

- **buffer**：接近围栏用 30~50 m buffer（已有 `buffer_distance=50`），但判定应基于**派生位置**。
- **dwell**：连续 2 帧（或 ≥30 min）在界外才判 BREACH；单帧尖峰不触发。
- **vote-two**：最近 3 帧中 ≥2 帧在界外才确认。
- **静止抑制**：STATIONARY 且质心在界内时，任何单点越界只记 mark，不发 CRITICAL。
- **冷却**：同一围栏同类型告警 30 min 内合并（若已有冷却机制则复用）。

### 5.8 参数表（初值，需 P0 标定）

| 参数 | 初值 | 依据 |
|---|---|---|
| 速度上限 | 5.0 m/s | `LivestockSpecies.CATTLE`，不变 |
| 单步尖峰 | 200 m | 现值，保留 |
| 孤立尖峰 | 1.8× 三角比 + 40 m | 经验值，P0 调 |
| 静止窗口 | 6 帧 / 3 h | 30 min 采样 |
| 静止半径 | max(30 m, 3×MAD) | 28590 实测 P95 17 m |
| 质心 σ 下限 | 3 m | 防止权重爆炸 |
| Kalman σa | 0.3 / 1.0 m/s² | 文献常用量级 |
| ZUPT R_v | 0.2 m/s | 文献常用量级 |
| 椭圆置信度 | 95%（χ²=5.991） | 标准 |

## 6. 开源选型与许可证

| 项目 | 语言/许可 | 用途判断 |
|---|---|---|
| Apache Commons Math 3.6.1 | Java / Apache-2.0 | **可嵌入**，有线性 KF，无 RTS（RTS 自写约 30 行）；3.x 自 2016 冻结 |
| UltimateKalman | Java / LGPL-3 或 GPL-3 或 Apache-2.0 三选一 | 可选；选 Apache-2.0 可闭源，论文引用要求需注意；小众需自测 |
| filterpy / pykalman | Python / MIT / BSD | **仅离线标定与评估**，不进生产 |
| ctmm（R / GPL-3） | 连续时间运动模型，天然吃不规则采样 | **只借思想**（dt 进状态转移），代码不入 JVM |
| amt（R / GPL-3） | 步长/往返/重复点清洗 | 只借方法论（`flag_fast_steps` 等），离线使用 |
| movingpandas（Python / BSD-3） | KalmanSmootherCV | 离线评估可参考 |
| PostGIS `ST_ClusterDBSCAN` | GPL-2.0 扩展 | 需给库加扩展（部署层改动），仅 P3 可选 |
| Valhalla Meili / OSRM / GraphHopper / barefoot | MIT / BSD / Apache | **地图匹配不适用**（无路网、自由运动、30 min 断轨） |
| ELKI | **AGPL-3.0** | **禁用**（网络服务触发开源义务） |
| Smile | **GPLv3 / 商业双许可** | **禁用**（闭源嵌入需付费） |
| gpsbabel | GPL-2.0 | 只能当外部 CLI，不链接 |
| RTKLIB | BSD-2 | 吃原始观测，本库只有解算后经纬度，无法回炉 |

**结论**：P0 零新依赖（纯 Java + SQL）；P1 若上 Kalman，优先自写或 Commons Math（Apache-2.0）。所有 GPL/AGPL 只允许离线脚本形态。

## 7. 评估与验收

### 7.1 静止基线回归（28590，必须）

| 指标 | 现状 | 通过线 |
|---|---|---|
| 派生序列径向 P95 | 17.0 m | **≤ 10 m** |
| 派生序列最大偏差 | 216.8 m | **≤ 30 m** |
| 伪移动（相邻派生点 >40 m） | 25 步 | **0 步** |
| 日质心漂移 | 7.9 m | ≤ 5 m |
| FENCE_BREACH（26 天） | 18 条 | **≤ 1 条** |
| FENCE_APPROACH（26 天） | 25 条 | ≤ 3 条 |

> 说明：≤10 m 的依据是 5 点中值离线模拟 9.0 m，留 10% 余量；不是拍脑袋的承诺。

**前置条件**：§7.1 的回归只用原始序列 + 自估 σ 即可跑通，不依赖 E。若要把 E 用于门控或加权，必须先解决 §2.3 第 5 条的窗口口径问题，否则 28590 这类 30 min 设备拿到的是兜底 30 m。

### 7.2 静态真值标定台（现有 RTK 数据，必须）

test 库已有一套"已知真值点 + 静止设备"的现成标定集，正好补上 28590 缺的那一半：

- `gps_quality_tests`：55 条 STATIC 测试 / 48 台设备，窗口 2026-12-03T22:00Z ~ 12-11T15:59Z；其中 **45 条在窗口内有 gps_logs 落点**（38 台设备），每条 2~2378 点。
- 真值：`rtk_reference_points`（id 34/35/37/79/80/81/88/89/90 等），每条测试绑定一个已知坐标点，设备静止放在点上。
- 实测径向误差（距真值点）：多数设备 P50 4.3~12.7 m、P95 12~67 m；长窗口设备（316/508/321/509/313/311，12-07 起）P95 19.6~54.6 m；317/316/321/313 出现 3,135~11,066 km 级坏坐标（(0,0) 哨兵/经纬度串位样本），正好用来验 L1 标记。
- 用途：① 每台设备 σ、静止半径、检测阈值的**真值标定**（真值位移恒为 0，可直接算误报率）；② 验收 §7.1 的通过线是否跨设备成立；③ 坏坐标/accuracy 缺失的回归样本。
- 与 28590 的分工：28590 提供 26 天超长静止序列（无真值，只能自标定 + 误报统计）；RTK 台架提供短窗口真值（可算绝对误差 + 误报率）。

### 7.3 动态 A/B（复用现有 RTK 测试台）

- 用 `GpsQualityCalculator` 的静态真值点与 `DynamicQualityCalculator` 的路线匹配，跑「原始 vs 派生」两套：
- 指标：CEP50 / CEP95、覆盖率、里程误差、乱序率。
- 通过线：**静止抖动 ↓≥40%，且动态 CEP95 恶化 ≤10%**。后者是防「平滑换精度」的假优化。

### 7.4 业务指标

- 每设备每日误报数（分类型）；
- 日里程虚增率（静止设备应为 0）；
- 围栏停留/越界判定与人工标注的一致率（抽样）。

### 7.5 方法

1. **离线回放**：只读原始表，本地/测试库算派生序列，输出报告；不改运行时。
2. **影子模式**：派生表上线但消费者仍读原始，连续 2 周对账差异。
3. **灰度切换**：按牧场/设备白名单切消费者，观察误报与投诉。
4. 全程可用 28590 与 5 台历史验证设备做回归集。

## 8. 分阶段落地

| 阶段 | 内容 | 人日 | 依赖 | 风险 |
|---|---|---|---|---|
| P0 | 逐点标记规则 + 静止判定 + 质心原型 + 离线回放报告（28590 基线） | 3 | 无 | 低（不改运行时） |
| P1 | `gps_track_snapshots` / `gps_stay_segments` 迁移 + 派生服务 + 影子模式 + 评估台接入 | 4 | P0 参数 | 中（新表/新任务） |
| P2 | CV Kalman + 软 ZUPT + 围栏消费切换（灰度） | 4 | P1 数据 | 中高（告警口径变化） |
| P3 | 离线 RTS 历史重算 + 地图/里程切换 + （可选）PostGIS 停留簇 | 3 | P2 | 低 |

> 人日为量级估算，不含评审与部署。P0 的产出是**报告 + 参数表 + 可复用原型**，不是生产代码。

## 9. 风险与反模式

**风险**

1. **伪静止**：牛只 30 min 内真实移动 <30 m 会被判静止 → 活动量第二票 + 停留段 12 h 强制重估 + 围栏内位移不敏感，可接受。
2. **过度平滑**：真实小位移被抹掉 → 保守阈值、保留原始切换、A/B 门禁。
3. **精度字段缺失**：权重失真 → MAD 自估 + 固件提单（HDOP/accuracy）。
4. **自评污染**：用平滑后的数据给自己打分 → 裁判/运动员分离（§3.2）。
5. **晚到/重投数据**：派生表需幂等与乱序保护，沿用 `(device_id, recorded_at)` 语义。
6. **性能**：单设备 1275 点重算 <1 s；按天增量 + 设备并行；先不做全量实时。
7. **告警口径变化**：切换必须灰度 + 对账，且需与客户沟通「为什么告警变少」。
8. **保留期边界**：`gps_logs` 只留 30 天且非分区，派生表回填超过 30 天无源数据；停留段跨月需单独讨论。
9. **同键覆盖**：重投会覆盖原始 lat/lon，派生行必须按 `(device_id, recorded_at)` 失效重算，否则影子对账会拿到脏的派生值。
10. **E 不可用**：当前 E 对 30 min 设备是兜底值，任何依赖 E 的门控都会退化成「统一 30 m」，对小围栏（缓冲区 15~20 m）可能吃掉真实越界。

**反模式（明确不做）**

- 把地图匹配当主方案（无路网）；
- 第一版就上 IMM（收益低、参数多）；
- 强依赖 PostGIS（部署层改动，P3 才考虑）；
- 在 ingest 主事务里同步算派生（拖慢写入）；
- 直接修改/删除 `gps_logs`（违反 NIX-220）；
- 对 UI 承诺「精度提升 N 倍」（相关误差下质心改善远低于 √n）；
- 用 `accuracy` 直接当 1σ（语义未标定）。

## 10. 待裁决事项

1. **归属**：接受「质量模块当裁判（标准/参数/验收）+ iot 派生当运动员（运行时输出）」的分离？还是坚持全部塞进质量模块？
2. **迁移**：是否批准 P1 新增 2~3 张派生表（含分区/索引）？
3. **依赖**：P1 的 Kalman 是引入 Commons Math（Apache-2.0）还是自写（约 150 行）？
4. **固件**：是否推动接入侧/固件补 HDOP 或 accuracy？没有它，权重只能自估。
5. **验收阈值**：§7.1 的通过线（P95 ≤10 m、max ≤30 m、伪移动 0、BREACH ≤1/26 天）是否认可？
6. **围栏口径**：是否允许改「dwell + buffer + vote-two」？这会直接减少告警量，需确认客户预期。
7. **accuracy 透传**：是否批准先改 `enqueueGps` 把 `readings.accuracy` 透传到出箱任务（约 1 行 + 单测）？这是所有「按精度加权」方案的数据前提，不改则只能用 MAD。
8. **E 窗口口径**：是否批准把 `HistoricalRestQualityProvider` 的窗口从固定 2 h 改为「按采样间隔凑够 ≥5 帧」（约 2.5 h 起）？不改则 E 对现网 30 min 设备永久 UNCALIBRATED。

## 附录 A：本次实证查询

```sql
-- 设备
SELECT id, tenant_id, dev_eui, device_code FROM devices WHERE dev_eui LIKE '%28590%';
-- 点位（导出后本地计算 Haversine 与分位数）
SELECT recorded_at, latitude, longitude FROM gps_logs WHERE device_id=454 ORDER BY recorded_at;
-- 治理标记
SELECT rule_name, sum(flag_count) FROM gps_quality_flags WHERE device_id=454 GROUP BY 1;
-- 告警
SELECT type, count(*) FROM alerts WHERE livestock_id=16 GROUP BY 1;
-- 精度字段可用性（全库）
SELECT count(*) AS total, count(accuracy) AS with_acc FROM gps_logs;
-- 设备静态误差
SELECT device_id, e_p95_m, e_p50_m, confidence, source, sample_count FROM device_gps_quality ORDER BY device_id;
```

库：`smart-livestock-server-postgres-1` / `smart_livestock`（test）。全部只读，未写入任何数据。

## 附录 B：参考

- 停留点：Li et al. 2008, ACM SIGSPATIAL, doi:10.1145/1463434.1463477
- 动物遥测清洗：Bjørneraas et al. 2010, JWM, doi:10.1111/j.1937-2817.2010.tb01258.x
- ctmm：Calabrese et al. 2016, doi:10.1111/2041-210X.12559
- 项目内：`docs/research/gps-jitter-5device-validation-2026-07-13.md`、`docs/research/gps-jitter-best-practices-research-2026-07-11.md`、`docs/reference/gps-quality-criteria.md`
- 既有未落地计划：`docs/superpowers/plans/2026-07-13-gps-jitter-governance-plan.md`
