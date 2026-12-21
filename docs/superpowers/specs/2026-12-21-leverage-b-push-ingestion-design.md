# 杠杆 B：入库推送化 设计文档（出栏告警 SLA 路线图落地）

> 日期：2026-12-21
> 状态：**v1.1（评审已回填，待用户批准）**（涉部署配置变更与新增 webhook 通道，按工作区改码契约须确认后才可实施；本文档本身零代码改动）
> SLA 语境：R1 = 越界 GPS 帧 → 首帧告警送达 **P95 ≤ 5 分钟**（用户裁决 2026-12-21，master-todo #11；#75 承诺表已回填 #12）
> 上游正本：`docs/superpowers/specs/2026-12-16-exit-alert-sla-roadmap.md` §3 杠杆 B；工单：master-todo #13
> 硬约束：AGENTS.md §2 —— `TelemetryIngestionService` 主事务只写 `gps_ingestion_tasks`，由 `GpsIngestionTaskScheduler` 异步写 `gps_logs`；**本文所有方案均不违反**。

---

## 0. 结论摘要（TL;DR）

1. **一个关键事实修正**：任务书描述的"5 分钟批量拉取 → 逐条写 gps_logs"链路中，**真正的 5 分钟节拍在 TB REST 拉取通道**（`TbTelemetryChannel`，`smartlivestock.tb.poll-interval-ms:300000`），而 outbox 排空（`GpsIngestionTaskScheduler`）默认就是 **500 ms** 轮询——它从来不是瓶颈。且 **30 秒档提速已于 2026-12-17 在 dev/test 落地并实测达标**（交付记录：`docs/testing/2026-12-16-sync-cadence-speedup.md`、验收：`docs/testing/2026-12-17-sync-cadence-acceptance.md`）；**生产 86/223 仍是 300000 现状**（`docker-compose.release.yml` 零覆盖）。
2. **推荐路径（两段式）**：
   - **Phase 1（配置即所得，无代码）**：生产铺开 30 秒拉取节拍（上游负载评审通过后）。test 实测该档下入库滞后 **P50≈16.9 s / P95≈29.8 s**（24 h 窗 7825 帧，2026-12-21 实测）。
   - **Phase 2（真推送化，需 TB 侧配合）**：TB Rule Chain webhook 推送 + ingest 事务提交后唤醒 outbox processor，把 P50 从 ~17 s 压到 **< 10 s**。拉取通道保留为兜底。
3. **否决**：PG LISTEN/NOTIFY 与 Debezium CDC（选项 c）——实测 outbox 排空仅 0.26 s P50，通知机制最多省这 0.26 s，却引入 4 环境的连接/组件运维负担，不成比例。
4. **对 R1 的诚实定位**：Phase 1 后入库段占 R1 预算 ≤ 30 s，剩余大头是设备上报间隔（生产 30 分钟档，杠杆 A）与上行黑窗（杠杆 D，第一阻断项）。杠杆 B 在 D 解决前不改变 R1 是否可达，但它是**平台侧最后一个还能砍的延迟段**，且 Phase 1 成本≈零。

---

## 1. 现状链路与实测分析

### 1.1 链路分解（file:line 为 2026-12-21 实况）

```
设备 → NS → ThingsBoard (TB)
  │
  │ ①TB REST 拉取：TbTelemetryChannel（smart-livestock-server/src/main/java/com/smartlivestock/iot/application/TbTelemetryChannel.java:61-75）
  │    smartlivestock.tb.poll-interval-ms = ${SMARTLIVESTOCK_TB_POLL_INTERVAL_MS:300000}
  │    dev/test compose 已覆盖 30000（docker-compose.dev.yml:92 / docker-compose.test.yml:92）
  │    生产 release compose 无覆盖 → 300000（现状）
  ▼
②ingest 主事务：TelemetryIngestionService.ingestWithDedup/ingest()
  （iot/application/TelemetryIngestionService.java:91-103,113）
  写 device_telemetry_logs + gps_ingestion_tasks（enqueue，:438-487）——AGENTS §2 硬约束锚点
  ▼
③outbox 排空：GpsIngestionTaskScheduler（iot/application/GpsIngestionTaskScheduler.java:38-57）
  gps.ingestion.poll-ms = ${GPS_INGESTION_POLL_MS:500}，专用单线程 executor，fixedDelay
  逐条 GpsIngestionTaskProcessor.processTask → gps_logs 落库 + 删任务（同事务，
  GpsIngestionTaskProcessor.java:26-52）→ 发 GpsLogUpdatedEvent
  ▼
④Spring → MQ 桥：SpringEventPublisher.onGpsLogUpdated（iot/infrastructure/event/SpringEventPublisher.java:36-39）
  → RocketMQ topic `gps-log-updated`
  ▼
⑤围栏评估：GpsLogEventConsumer（ranch/infrastructure/mq/GpsLogEventConsumer.java:66-71）
  consumerGroup=ranch-gps-consumer，牲畜行 PESSIMISTIC_WRITE 串行（:151），
  stale 帧跳过（recorded_at ≤ lastFixAt，:170-174）
```

并行通道：Blade 批量同步 `AgenticPlatformSyncDispatcher`（`agentic-platform.sync.dispatch-interval-ms` = `${AGENTIC_PLATFORM_SYNC_INTERVAL_MS:300000}`，application.yml:171），dev/test 同步覆盖 30000，与 TB 通道同待遇。

### 1.2 实测（test 库 172.22.1.123 / smart-livestock-server-postgres-1，2026-12-21）

**口径说明（对任务书的勘误）**：任务书建议用 `gps_ingestion_tasks.created_at` vs `gps_logs.created_at` 差值测量——**该口径不可行且测错段**：
- `processTask` 成功后**同事务删除任务行**（`GpsIngestionTaskProcessor.java:50`），已完成的任务不留痕，无法回溯 join；
- 该差值即使可测，量的是 ②→③ 段（outbox 排空），而瓶颈从来不在这一段。

**正确口径**：入库滞后 = `gps_logs.created_at − gps_logs.recorded_at`（③ 段完成时刻 − 设备帧时戳，即 ①+②+③ 全段）；分两段归因 = TB 拉取等待（`device_telemetry_logs.created_at − report_time`，TB source 帧）与 outbox 排空（`gps_logs.created_at − device_telemetry_logs.created_at`，按 device_id + recorded_at join）。SQL 全文见 §6.3。

**实测结果**：

| 窗口/分段 | P50 | P95 | 最坏 | 帧数 | 说明 |
|---|---|---|---|---|---|
| 入库滞后（近 24 h 全量） | **16.9 s** | **29.8 s** | 63.6 s | 7825 | 30 s 节拍下的稳态 |
| 入库滞后（12-14，提速前） | 159.1 s | 291.5 s | 301.1 s | 8074 | 与路线图"平均 2.5 min"前提吻合 |
| 入库滞后（12-17 起，逐日） | 15.0–17.6 s | 27.8–29.9 s | 51.7 s | ~8k/日 | 稳态；12-19 有一次性毛刺（P95=485 s，重启积压回放型，24 h 窗已回稳） |
| TB 拉取等待 ①（近 24 h，TB source） | **15.2 s** | **29.0 s** | 30.6 s | 839 | **剩余延迟的绝对主导段** |
| outbox 排空 ③（近 4 h join） | **0.26 s** | 0.49 s | 0.58 s | 1042 | 可忽略；500 ms 轮询的数学体现 |
| gps_ingestion_tasks 积压 | — | — | — | **0 行** | PENDING/FAILED 均为 0 |

**三个定量结论**：

1. **P50 ~150 s → ~17 s 已经发生**（dev/test，2026-12-17 起逐日稳定），任务书的"P50 ~150 s"是提速前的真实数字（12-14 实测 159.1 s 精确印证），不再是现状。
2. **30 s fixedDelay 是当前分布的形状决定者**：帧到达时刻在周期内均匀分布 → 期望等待 ≈ 半个周期（15 s），P95 贴着周期上限（30 s）。这就是实测 P50≈15-17 s / P95≈29-30 s 的来源。**选项 a 的收益下限由此锁定：无论把配置调多小，批处理档的 P50 ≥ 半个周期。**
3. **outbox 层（③ 段）已优化到位**：0.26 s P50、0 积压。任何针对 ③ 段的方案（包括任务书选项 b 的"事务后触发 processor"、选项 c 的 CDC 通知）单独实施的收益上限就是 0.26 s——**不值得为其单独立项**。推送化的真正标的必须是 ① 段（TB → 平台）。

### 1.3 平台侧下游（④⑤ 段）

按路线图 §2 与 fb98e 实测（`docs/testing/2026-12-16-fb98e-exit-test-analysis.md`），gps_logs 之后的围栏评估链为秒级（全平台链 12–30 s 含上游）。本杠杆不触碰该段：事件格式、topic、consumer 逻辑全部不动（§4）。

---

## 2. 方案设计（三选项比较）

### 2.1 选项 a：调度缩短（5 min → 30 s）——**已完成 dev/test，剩生产铺开**

**实施事实**（先于本文档发生，2026-12-16/17 交付）：两键本就参数化，无 Java 改动——

| 通道 | 配置键 | env 覆盖 | 代码默认 | dev/test 现值 | 生产现值 |
|---|---|---|---|---|---|
| TB REST 拉取 | `smartlivestock.tb.poll-interval-ms` | `SMARTLIVESTOCK_TB_POLL_INTERVAL_MS` | 300000 | **30000**（compose 覆盖） | 300000（无覆盖） |
| Blade 批量同步 | `agentic-platform.sync.dispatch-interval-ms` | `AGENTIC_PLATFORM_SYNC_INTERVAL_MS` | 300000 | **30000**（compose 覆盖） | 300000（无覆盖） |

**本设计剩余工作（Phase 1）**：
1. **前置评审**：上游调用量 ×10（TB 每设备每周期 1 次 timeseries 拉取 + token 维持；Blade 每设备 lastActive + 分页）。生产设备规模与 TB 部署形态（谁运维、容量余量）是评审输入——**这是开放问题 OQ-1**。`.env.release.example` 现有约定"未经上游负载评审不得设置"继续有效。
2. **铺开方式**：86/223 的 release compose（或部署机 `.env.release`）设置两键 = 30000。回退 = 去掉覆盖（零代码）。
3. **进一步压到 10 s/15 s 的评估**：上游调用再 ×3，收益上限 P50 从 ~15 s 降到 ~5-7 s。**不建议现在做**：R1 预算里 15 s 已不是主要矛盾（生产档上报间隔 0–30 min 才是），留给 Phase 2 之后再评估。

**风险与护栏**（沿用 speedup 交付记录 §4 观测点，全部仍有效）：
- fixedDelay 背压：单轮耗时 > 30 s 时 `[PlatformSync] previous cycle still running` 出现即回退 60000；
- TB 失败率：`[TB] device X page failed` 频率；
- 消费侧行锁：入库突发更密 → 牲畜行 PESSIMISTIC_WRITE 等待上升（!101 教训，属设计内串行化），观测 `skipping stale GPS log` 与锁超时。

### 2.2 选项 b：事务后触发 / 推送化——**分两层评估，b1 否决单独做，b2 是真正的推送化**

#### b1：ingest 事务提交后发 Spring 事件 / 直接调 processor

任务书原意是消灭 outbox 等待。**实测否决其单独价值**：排空段 P50 = 0.26 s（§1.2），消灭它对 R1 无感知。若用"事务内直接调 processor"还会把 gps_logs 写进 ingest 事务——**直接违反 AGENTS §2 硬约束**，明确禁止。若用 afterCommit 事件异步处理，则引入并发写 gps_logs 的锁竞争（§4.3），收益却只有 0.26 s。**结论：b1 不单独立项；其 afterCommit 机制只作为 b2 的组成部分。**

#### b2：TB webhook 推送 + 提交后唤醒（Phase 2 主方案）

**目标**：消灭 ① 段的 15-30 s 批量等待，帧到 gps_logs 端到端 ≤ 数秒。

**架构**（保持 outbox 不变，AGENTS §2 全程满足）：

```
TB Rule Chain (device telemetry 节点)
  → HTTP POST 平台新端点 /api/v1/iot/telemetry/tb-webhook（token 鉴权）
  → 校验 + 复用 TbTelemetryFrameParser 解析 + clampGps + 原子读数转换（与拉取通道同一预处理）
  → ingestionService.ingestWithDedup(...)   ← 主事务仍只写 telemetry + tasks（硬约束不变）
  → TransactionSynchronization.afterCommit:
      GpsIngestionTaskScheduler.wakeup()    ← 只发"唤醒信号"，不做并发消费
  → 现行单线程排空循环立刻醒来排空（500 ms 轮询降级为兜底节拍）
```

**关键设计决策：唤醒（signal），不是并行（parallel）**：

- 现行 `GpsIngestionTaskScheduler` 是**专用单线程** executor（2026-09-30 共享调度池静默死亡事故的修复，类注释有案）。若 webhook 路径绕过它并发调 processor，会出现两个写者并发 upsert `gps_logs` 同一 `(device_id, recorded_at)`、并发删同一任务行——锁竞争与竞态重新引入，违背事故修复的初衷。
- 设计：`wakeup()` = 向排空线程的等待句柄发信号（`Semaphore.release()` 或对 `scheduleWithFixedDelay` 的轮询循环加 `LinkedBlockingQueue` signal + 带超时的 `poll()`——**推荐后者**：把 `pollMs` 固定等待改为 `signalQueue.poll(pollMs)`，唤醒即刻、超时兜底、消费串行性原样保留）。webhook 高频到达时信号合并（队列容量 1，满则丢弃——排空循环本来就会全量拉）。
- 由此**不存在"批量 vs 单条交错写 gps_logs"的死锁面**：写者永远只有一个（排空线程）。`recordFailure` 已是 `REQUIRES_NEW`（`GpsIngestionTaskProcessor.java:54`），无需改动。分区锁/信号量并发方案**不需要**——这是本设计相对任务书预想的一个重要简化。

**端点与安全**：
- 新端点走 TB → 平台的固定 token（`smartlivestock.tb.webhook.token`，env 注入，不落库不落 git）；网络路径仅限 TB 所在网段（防火墙/compose 层限制）；
- 载荷 = TB telemetry 原始 ts/keyValue，服务端**不信任客户端时戳语义之外的字段**，recordedAt 以 TB ts 为准（与拉取通道一致）；
- 限流：每设备每秒 ≤ N 帧（超限 429，拉取兜底会补齐——幂等键保证不丢）。

**与拉取通道共存（双通道去重）**：
- 幂等三层全部保留：telemetry_dedup registry（±2 s 窗 + 核心字段指纹，NIX-370）→ `existsByDeviceIdAndReportTime` 精确时戳 → `gps_logs` 唯一键 `uq_gps_logs_device_recorded_at`（`V20260720120000__dedupe_gps_logs_and_unique_constraint.sql:32`）→ tasks 唯一键 `(device_id, recorded_at)`（`V20260822200000__gps_ingestion_outbox.sql:17`）。
- webhook 先到的帧：拉取通道下一轮会重复取到 → dedup 判 DUPLICATE 跳过，cursor 照常推进（`TbTelemetryChannel.ingestFrame` 已把 DUPLICATE 视为成功，:240-245——不会楔死 cursor）。
- **已知残留行为差**（须接受或处置，OQ-3）：webhook 帧先入 gps_logs 后，拉取通道迟到的同设备更早帧会在 consumer 侧被 stale-skip（`recordedAt ≤ lastFixAt`，`GpsLogEventConsumer.java:170-174`）——该帧的**围栏评估被跳过**。对出栏告警语义无损：退出归因只依赖"前一可信帧在栏内 + 当前帧在栏外"，跳过的是中间栏内帧，退出帧本身仍正常告警；损失的是 movement_log 的一条中间段。处置选项见 OQ-3。

> **评审 M-1 前提修正（2026-12-21）**：围栏语义无损的结论带前提——生产 30 分钟上报档成立（帧间隔≫拉取周期）；测试 1 分钟档存在 ≤30s 竞态窗（出栏帧 webhook 秒入库时，最后一个栏内帧可能仍在未拉取窗口内被 stale-skip → 若此前无其他栏内帧在库，退出归因失败）；杠杆 D 黑窗重传场景乱序面更大。处置选项补充：**陈旧帧拒收**（webhook 仅接受 ts ≥ now−N 小时，更老帧 202 拒收交拉取通道——同时缩小 m-2 伪造面）+ **迟到帧补评估**（stale 帧不更新可信位置但仍做围栏判定，P2 候选）。

**灰度**：`smartlivestock.tb.webhook.enabled=false` 默认（现状等价）；先 test 环境开、按设备白名单放量；拉取通道**不撤**，作为 webhook 故障时的兜底（webhook 端点 5xx/超时由 TB rule chain 重试，同时 poll 照常）。回退 = 关开关，零代码。

### 2.3 选项 c：gps_ingestion_tasks 作 outbox + LISTEN/NOTIFY 或 Debezium CDC——**否决**

- **收益侧**：通知能消灭的只有 ③ 段轮询粒度——实测 0.26 s P50（§1.2）。表本就只是 ②→③ 间的缓冲，"用 CDC 把它推送化"推的是一段本来就不构成瓶颈的路径。
- **成本侧**：NOTIFY 需要表触发器 + 常驻监听连接（连接池兼容性、断线重连、事务内 NOTIFY 的提交时机语义）；Debezium 需 Kafka + Connect + WAL 逻辑解码，四个部署环境（dev/test/86 HOSTED/223 ONPREM）全量背上这套运维，其中 223 是现场离线形态——组件越多，现场故障面越大。
- **结论**：运维复杂度与 0.26 s 的收益不成比例。任务书预判"c 不推荐"成立，且现在有实测数据支撑。**若未来 outbox 真成为瓶颈（积压常态化），正确动作是调 `GPS_INGESTION_POLL_MS`/`GPS_INGESTION_BATCH_SIZE`（部署参考已列，`docs/reference/deployment.md:157`），而不是上 CDC。**

### 2.4 对比与推荐

| 维度 | a 调度缩短（Phase 1） | b2 webhook 推送（Phase 2） | c NOTIFY/CDC |
|---|---|---|---|
| 砍掉的段 | ① 300 s → ~15 s | ① ~15 s → ~0 s（秒级入站） | （③ 段 0.26 s） |
| 改动量 | 零代码，配置 | 新端点 + 唤醒机制 + TB 侧配置 | 触发器/监听 或 Kafka 全家桶 |
| 依赖 | 上游负载评审 | TB Rule Chain 配置权限 + 网络路径（OQ-2） | 无外部依赖，重自建 |
| 风险 | 上游 API 压力 ×10 | 双通道去重、token 安全（均有既有三层幂等兜底） | 四环境运维面扩大 |
| AGENTS §2 | 合规 | 合规（outbox 原样） | 合规 |
| P50 < 10 s 可达 | ✗（下限 ≈ 半周期 15 s） | ✓ | 无关 |
| 建议 | **立即执行**（评审后） | **评审通过后二期** | **否决** |

---

## 3. 兼容性核对（逐条硬约束）

| # | 约束/不变量 | 核对结果 |
|---|---|---|
| 1 | AGENTS §2：主事务只写 `gps_ingestion_tasks`，不直写 GPS | b2 的 webhook 路径复用 `ingestWithDedup` → `ingest()`，enqueue 逻辑（`TelemetryIngestionService.java:438-487`）原样；gps_logs 仍只由排空线程写。**合规** |
| 2 | 幂等键 `(device_id, recorded_at)` 不变 | tasks 唯一键与 gps_logs 唯一键均不动；双通道重复投递由既有四层去重吸收（§2.2） |
| 3 | RocketMQ 下游无感知 | `GpsLogUpdatedEvent` 字段与 topic `gps-log-updated` 不动；consumer 收到消息的格式、顺序语义（stale-skip 兜底）不变。**gps_logs 写入时机提前，事件格式零变化** |
| 4 | 标定生命周期 / E 时间语义（`2026-12-19-calibration-lifecycle-e-semantics-spec.md`，已上线）不受影响 | 该体系全部时态主语是 **recorded_at（设备帧时戳）**：enforce gate 走 installations、信任起点/滑窗/变点/有效裁剪均按设备时间。推送化只改变 **created_at（入库时刻）**，不触碰 recorded_at。**无影响** |
| 5 | S1–S5 围栏引擎已验证语义 | 引擎与 consumer 逻辑零改动；Phase 1/2 验收均含 S1–S5 回放全绿（§5） |
| 6 | 数据治理/时钟防御链 | `GpsDataGovernanceService`、`DeviceClockDefenseService`、`TelemetryDedupApplicationService` 挂在 ingest() 内，webhook 路径天然继承全部守卫（未来时戳拒收、 governance flag、dedup） |
| 7 | 并发写 gps_logs 死锁风险 | 唤醒式设计保证**单写者**（§2.2），批量/单条交错不存在；`REQUIRES_NEW` 失败记录已具备。**无需分区锁/信号量并发方案** |
| 8 | 牲畜行锁密度（!101） | Phase 1 使入库突发更密 → consumer 内 PESSIMISTIC_WRITE 等待上升，属既有设计内串行化；观测点已有（speedup 记录 §4）；Phase 2 webhook 到达更平滑（逐帧而非 30 s 批），反而摊平突发 |

---

## 4. 配置项

**与任务书要求的对应关系（重要勘误）**：任务书要求新增 `gps-ingestion.pull-interval-ms`（默认 300000，灰度 30000）。**该语义的键已存在**（`smartlivestock.tb.poll-interval-ms` + env `SMARTLIVESTOCK_TB_POLL_INTERVAL_MS`），且 dev/test 已灰度至 30000（2026-12-17）。**再立新键会形成双键漂移**（两个键控制同一个节拍，改一漏一——speedup 交付记录维护双键映射表的教训同类）。**决定：不新增 `gps-ingestion.pull-interval-ms`，复用现有键。**若用户坚持键名迁移，属重命名工程（yml + compose + 三份 env 示例 + 文档同步），收益为零，登记开放问题 OQ-5。

最终配置面（全量清单）：

| 键 | env | 默认 | 生效值（现状→目标） | 说明 |
|---|---|---|---|---|
| `smartlivestock.tb.poll-interval-ms` | `SMARTLIVESTOCK_TB_POLL_INTERVAL_MS` | 300000 | dev/test=30000 已生效；**生产铺开=30000（Phase 1）** | TB 拉取节拍，fixedDelay |
| `agentic-platform.sync.dispatch-interval-ms` | `AGENTIC_PLATFORM_SYNC_INTERVAL_MS` | 300000 | 同上待遇 | Blade 通道节拍 |
| `gps.ingestion.poll-ms` | `GPS_INGESTION_POLL_MS` | 500 | 不动 | outbox 排空节拍（Phase 2 中降级为兜底节拍，数值可放宽，暂不动） |
| `gps.ingestion.batch-size` / `max-attempts` / `retry-delay` | 同名 env | 100 / 10 / 30s | 不动 | 排空容量/重试 |
| `smartlivestock.tb.webhook.enabled` | `SMARTLIVESTOCK_TB_WEBHOOK_ENABLED` | false | Phase 2 灰度开 | webhook 通道总开关（新） |
| `smartlivestock.tb.webhook.token` | `SMARTLIVESTOCK_TB_WEBHOOK_TOKEN` | 无 | Phase 2 环境注入 | 端点鉴权 token（新，不落 git） |

优先级约定沿用 speedup 记录：compose `environment:` > env_file > yml 默认；生产（release compose）未经评审不得设置拉取节拍覆盖。

---

## 5. 验收标准（分阶段）

### 5.1 Phase 1（生产铺开 30 s 节拍）

1. **入库滞后（生产库，铺开后 24 h 稳态窗）**：P50 ≤ 20 s 且 P95 ≤ 35 s（test 实测 16.9/29.8 s 外推 + 余量）；口径 = §6.3 SQL-①。
2. **无积压**：`gps_ingestion_tasks` 稳态 PENDING≈0、FAILED=0（SQL-③）。
3. **无背压**：铺开后 24 h 日志窗口内 `[PlatformSync] previous cycle still running` = 0 次；`[TB] ... page failed` 无持续增长；消费侧无锁等待超时、`skipping stale GPS log` 无异常增长。
4. **围栏告警行为零变化**：铺开前后各 ≥ 24 h 对照窗，围栏告警（类型/等级/条数）逐项对比，差异 = 0；S1–S5 回放全绿。
5. **R1 全链复测**（有条件时，受控出栏）：端到端 P95 ≤ 5 min 维持（本杠杆不使其退化）。

### 5.2 Phase 2（webhook 试点，test 环境）

1. **入库滞后（webhook 白名单设备）**：P50 < 10 s 且 P95 < 15 s（任务书目标"P50 < 10 s"在本阶段达成；Phase 1 档的数学下限 ~15 s 决定它不可能在 Phase 1 达成）。
2. **双通道一致性**：webhook 帧 + 拉取通道重复帧的 dedup 判定正确（DUPLICATE 跳过、cursor 推进、无楔死）；`telemetry_ingestion_dedup` 重复率无异常跳升。
3. **围栏告警行为零变化**：S1–S5 回放全绿；受控出栏对照（webhook 开 vs 关，各一轮回放）告警结论一致。
4. **回退演练实际执行**：关 `webhook.enabled` → 拉取通道独立承载 ≥ 1 h，滞后回到 30 s 档水平，无帧丢失（幂等键口径核对）。
5. **端点安全**：无 token 请求 401；token 错误 401；限流 429 生效记录可查。

### 5.3 测量 SQL（验收与日常观测共用，test/prod 通用）

```sql
-- ① 入库滞后分布（P50/P90/P95/最坏；窗口参数按验收窗替换）
SELECT round(percentile_cont(0.5)  WITHIN GROUP (ORDER BY lag_s)::numeric,1) p50_s,
       round(percentile_cont(0.9)  WITHIN GROUP (ORDER BY lag_s)::numeric,1) p90_s,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY lag_s)::numeric,1) p95_s,
       round(max(lag_s)::numeric,1) worst_s, count(*) frames
FROM (SELECT EXTRACT(EPOCH FROM ((created_at AT TIME ZONE 'UTC') - recorded_at)) lag_s
      FROM gps_logs
      WHERE created_at >= :window_start AND created_at <= :window_end) t;

-- ② 分段归因：TB 拉取等待（应随 Phase 1/2 收敛）
SELECT round(percentile_cont(0.5)  WITHIN GROUP (ORDER BY lag_s)::numeric,1) p50_s,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY lag_s)::numeric,1) p95_s,
       count(*) frames
FROM (SELECT EXTRACT(EPOCH FROM (created_at - report_time)) lag_s
      FROM device_telemetry_logs
      WHERE created_at >= :window_start AND source = 'THINGSBOARD'
        AND latitude IS NOT NULL) t;

-- ③ outbox 积压（应恒为 PENDING≈0 / FAILED=0）
SELECT status, count(*) FROM gps_ingestion_tasks GROUP BY status;

-- ④ outbox 排空段（应保持 ~0.5 s 量级；若劣化先查积压与批次大小）
SELECT round(percentile_cont(0.5)  WITHIN GROUP (ORDER BY lag_s)::numeric,2) p50_s,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY lag_s)::numeric,2) p95_s
FROM (SELECT EXTRACT(EPOCH FROM ((g.created_at AT TIME ZONE 'UTC') - t.created_at)) lag_s
      FROM gps_logs g JOIN device_telemetry_logs t
        ON t.device_id = g.device_id
       AND t.report_time AT TIME ZONE 'UTC' = g.recorded_at
      WHERE g.created_at >= now() - interval '4 hours') u;
```

> 注：`created_at` 为 naive UTC 存储（§1.2 实测口径），统一 `AT TIME ZONE 'UTC'` 后与 timestamptz 的 `recorded_at` 相减。任务书原口径（tasks.created_at vs gps_logs.created_at）废弃，理由见 §1.2。

---

## 6. 实施边界（不做范围）

- 本设计**不改**：`TelemetryIngestionService.ingest()` 事务内容、`GpsIngestionTaskProcessor` 事务语义、`GpsLogUpdatedEvent`/topic/consumer、围栏引擎、S1–S5 语义、标定生命周期任何部分。
- 不做：固件上报策略（杠杆 A）、黑窗（杠杆 D，SLA 第一阻断项）、分级首帧告警（杠杆 C，另文 `2026-12-16-exit-alert-grading-design.md`）。
- 不做：生产拉取节拍进一步压到 10 s/15 s（Phase 2 后再评估，§2.1）。
- Phase 2 未获 TB 侧配置权限前不启动编码（OQ-2）。

## 7. 开放问题

| # | 问题 | 影响 | 建议归属 |
|---|---|---|---|
| OQ-1 | 生产 TB/Blade 上游负载评审：生产设备规模、TB 容量余量、×10 调用增量是否可接受 | Phase 1 铺开的唯一前置 | 用户 + TB 运维方 |
| OQ-2 | TB Rule Chain webhook 配置权限与网络路径（TB 部署在谁手上、平台端点可达性、token 下发方式） | Phase 2 可行性前提 | 用户 + TB 运维方 |
| OQ-3 | 双通道下更早帧被 stale-skip（中间栏内帧的围栏评估跳过、movement_log 缺中间段）：接受、或按设备单通道化（webhook 激活设备放宽其拉取节拍） | 围栏语义无损已论证（§2.2），仅观测颗粒度问题 | 二期设计定稿时裁决 |
| OQ-4 | Blade 通道是否与 TB 同步铺开生产 30 s（生产 tracker 走哪条通道的分布待盘点） | Phase 1 覆盖面 | 与 OQ-1 同批评审 |
| OQ-5 | 任务书键名 `gps-ingestion.pull-interval-ms` 是否坚持（本文建议不新增，复用现有键，理由 §4） | 配置面整洁性 | 用户裁决 |
| OQ-6 | `gps.ingestion.poll-ms` 在 Phase 2 后是否从 500 ms 放宽（如 5 s）以省空轮询 | 纯优化，非本杠杆目标 | 二期收尾时顺手评估 |
| OQ-7 | 12-19 的 P95=485 s 一次性毛刺根因（重启积压回放型推断未定位到具体事件）是否需要专项盯防 | 无设计动作；若生产铺开后同类毛刺频发需回看 | 铺开后观测期结论 |

## 8. 关联

- 路线图正本：`docs/superpowers/specs/2026-12-16-exit-alert-sla-roadmap.md`（§3 杠杆 B 行"设计文档待产出"由本文关闭）
- 前序交付：`docs/testing/2026-12-16-sync-cadence-speedup.md`、`docs/testing/2026-12-17-sync-cadence-acceptance.md`（选项 a 的 dev/test 实现）
- 延迟基线：`docs/testing/2026-12-16-fb98e-exit-test-analysis.md`（提速前 2–5.5 min 实测）
- 杠杆 C：`docs/superpowers/specs/2026-12-16-exit-alert-grading-design.md`；标定体系：`docs/superpowers/specs/2026-12-19-calibration-lifecycle-e-semantics-spec.md`
- 工单：master-todo #13（本文交付后可勾选；OQ-1 评审与 Phase 1 生产铺开另立执行项）
