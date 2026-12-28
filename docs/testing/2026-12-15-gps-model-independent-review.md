# GPS 数据完整性 / 静止漂移门控 / 窗口中位分类 —— 独立代码级复核报告

| 项 | 值 |
|---|---|
| 日期 | 2026-12-15 |
| 复核对象 | MR !85（`feat/gps-fence-model`），基线 master `2fc4785d` |
| 复核方式 | 只读：读代码 + 实跑目标测试 + 仓库外临时分析脚本直接驱动基线类 + 只读查询 dev/test 库 |
| 未做 | 不改代码、不提交、不推送、不部署；不评审 !87 / !88 本身（仅在 §5 记录它们与本报告发现的交互） |
| 结论摘要 | 无 BLOCKER；**1 条 HIGH（潜伏）**、2 条 MEDIUM、其余 LOW。默认 SHADOW 模式下可继续使用当前实现；HIGH 项须在 ENFORCE 或依赖 accuracy 的判定生效前修复 |

## 1. 实跑结果

### 1.1 目标测试（基线 2fc4785d，`/tmp/gps-review-85`）

命令：`./gradlew test --tests <下列类>`，`BUILD SUCCESSFUL in 2m 42s`，结果取自 `build/test-results/test/TEST-*.xml`：

| 测试类 | 用例 | 失败 | 错误 | 跳过 |
|---|---|---|---|---|
| TrackerPayloadDecoderTest | 12 | 0 | 0 | 0 |
| AgenticPlatformReportDataTest | 4 | 0 | 0 | 0 |
| TelemetryIngestionServiceTest | 23 | 0 | 0 | 0 |
| StaticDriftGateTest | 7 | 0 | 0 | 0 |
| WindowedMotionClassifierTest | 6 | 0 | 0 | 0 |
| GpsLogEventConsumerTest | 37 | 0 | 0 | 0 |
| GpsLogEventConsumerRealDataReplayTest | 3 | 0 | 0 | 0 |
| GpsAlertFlowTest（3 个嵌套类） | 12 | 0 | 0 | 0 |
| **合计** | **104** | **0** | **0** | **0** |

说明：任务书列出的 `GpsLogUpdatedEventTest` 在该基线不存在（`find src/test -name 'GpsLogUpdatedEvent*'` 无结果，`src/test` 下也没有任何文件引用 `GpsLogUpdatedEvent`），因此没有它的结果集，已计入 §4 测试缺口。

### 1.2 临时分析脚本（仓库外 `/tmp/gps-review-harness/`）

- `printcp.init.gradle`：经 `./gradlew -I` 打印 main/test 运行时类路径，不改仓库。
- `Harness.java` / `Relocate.java`：直接调用基线编译产物（`build/classes/java/main`）中的 `TrackerPayloadDecoder`、`AgenticPlatformReportData`、`StaticDriftGate`、`WindowedMotionClassifier`、`IoTQueryPortImpl`（仓储用 Mockito 桩）。本文引用的 A/B/C/D/F 编号即其输出编号，完整输出见 §6。

### 1.3 只读数据核对（2026-12-15 08:30 前后）

- test 库 `device_gps_quality`：307 → E_p95=92.69、282 → 80.73、255 → 59.76、277 → 57.38、317 → 49.90（均 HIGH / HISTORICAL_REST），其余设备 DEFAULT 30.00（UNCALIBRATED）；dev 库全部 DEFAULT 30.00。
- dev、test 两库 `gps_logs` 中 `accuracy IS NOT NULL` 的行数均为 0。
- test 库近 3 天 `device_telemetry_logs.step_number`：277 → 1508 行有值且全部为 0；307 → 340 行、327 行为 0、最大 7；317 → 167 行全部为 0。即实际数据里 `step_number` 是**周期值**而非累计值。

## 2. 逐项核查结论

### A. 0x63 解码

| 核查点 | 结论 | 依据 |
|---|---|---|
| A1 2 字节大端 u16；0x39 之后对齐 | 正确 | `TrackerPayloadDecoder.java:91,116,129-131`；真实 SW7 帧 `… 39 + 15 字节 … 0A | 63 02 03` 解出 accuracyRaw=515（输出 A1）；协议文档 `docs/protocols/LoRaWAN 牛羊追踪器上行 Payload 解析协议定义.md` 第 58–59、259 行一致。旧帧（7 月）以 15 字节 0x39 结尾才能完整解出，反证 0x39 长度为 15 |
| A2 未知类型 / 截断 / 旧帧 | 行为与改动前一致：未知类型或任一 TLV 截断 → 整帧 `Optional.empty()`；旧帧无 0x63 → accuracyRaw 为 null、readings 无该键 | `TrackerPayloadDecoder.java:74-81`；输出 A2、A7、A8。副作用见 R7 |
| A3 accuracyRaw 绝不写成米制 accuracy | 解码器与 readings 层成立；**合并层不成立**（见 R1） | `DecodedTrackerFrame.java:93`；输出 B2、B3 |
| A4 协议文档与代码一致、无单位误标 | 一致：文档写明 0x63 为 u16、单位待确认、平台只存原始值 | 文档第 59、263–266 行 |

### B. NS 路径与透传

| 核查点 | 结论 | 依据 |
|---|---|---|
| B1 hex 兜底只对 TRACKER 生效 | 成立，胶囊路径不受影响 | `AgenticPlatformReportData.java:75-78,115-116`；输出 B14（CAPSULE + tracker hex → 全空） |
| B2 合并顺序 | decodeData 已有的键永远优先，hex 只补缺（`readings::putIfAbsent`，`AgenticPlatformReportData.java:119`）。不会出现“hex 覆盖平台值”；反过来平台值也不会被 hex 纠正（R8） |
| B3 合理范围过滤 | (0, 500] 之外的值被丢弃；raw 515 被拒绝（B1）。**raw ≤ 500 会被当米接受**（R1） | `AgenticPlatformReportData.java:184-195` |
| B4 enqueueGps 的 accuracy | `parseAccuracy` 同样只放行 (0, 500]，负数/0/超大/不可解析一律 null；出箱表 `gps_ingestion_tasks.accuracy DECIMAL(6,2)`、`gps_logs.accuracy DECIMAL(6,2)`，≤500 不会溢出 | `TelemetryIngestionService.java:439,506-518`；迁移 `V20260822200000__gps_ingestion_outbox.sql:8`、`V3__create_iot_tables.sql:62` |
| B5 三处语义 | telemetry 表不存 accuracy；出箱任务与 gps_logs 存的都是“米”语义（若来源可信）；accuracyRaw 只存在于 readings，不落库。语义一致，但前提是 R1 不发生 |

### C. 事件兼容

| 核查点 | 结论 | 依据 |
|---|---|---|
| C1 五参构造器 | 仍存在，委托六参并传 accuracy=null | `GpsLogUpdatedEvent.java:25-29` |
| C2 MQ 兼容 | `RocketMQEventPublisher` 用 Jackson 整体序列化（`RocketMQEventPublisher.java:47`），新字段只是多一个 JSON 键；消费者用 `JsonNode.path` 只读 deviceId/latitude/longitude/source/recordedAt（`GpsLogEventConsumer.java:116-156`），旧消息缺 accuracy 不受影响 | 代码阅读；无测试覆盖（§4） |
| C3 构造器歧义 / 漏改 | 只有 5 参与 6 参两个构造器，参数个数不同无歧义；生产代码唯一调用点是 `GpsLogApplicationService.java:33-36`（六参） | 代码阅读 |

### D. StaticDriftGate

| 核查点 | 结论 | 依据 |
|---|---|---|
| D1 stepNumber 为空 / 为 0 / 语义混用 | 为空 → 无静止证据（安全）；为 0 → 进入判定；语义依赖见 R5 | `StaticDriftGate.java:39-43`；输出 C7 |
| D2 静息带 0.7–1.3 g | test 库 277 号设备静息帧实测 0.841 g、“light”活动帧 1.294 g 仍在带内、1.357 g 在带外。带宽于 `activityClass='rest'` 的口径，但有 step==0 作为主判据，未见误判路径 | §1.3 数据查询 |
| D3 restFrameCount | 包含当前帧（输出 F1：只有当前帧时 restFrameCount=1）；minRestFrames=3、采样 5 帧，可达 | `IoTQueryPortImpl.java:272-283`；输出 F6（5 帧 4 帧静息） |
| D4 默认 E=30 m | 校准过的 5 台设备 E_p95 为 49.9–92.7 m，默认 30 m 偏保守（欠抑制方向），单位米、来源 `device_gps_quality.e_p95_m NUMERIC(8,2)` 正确 | §1.3；迁移 `V20261207100400__fence_quality_feedback.sql:19` |
| D5 excursion 基准 | 从**上一可信位置**（`livestock.lastLatitude/Longitude`）计算，不是上一原始帧 | `GpsLogEventConsumer.java:176-191`（`assessment.distanceMeters()`） |
| D6 ENFORCE 自洽 | 被抑制帧：不推进可信位置、不计入同向判据（`sameHeading` 含 `!staticSuppressed`，`GpsLogEventConsumer.java:221`）、`onRebaseline` 对 DRIFT 帧不关告警（`LegacyFenceAlertEngine.java:69`）。RECOVERING 态有一处状态迂回（R11） |
| D7 SHADOW 零变化 / OFF 不查询 | 正常路径零变化；**故障路径不成立**（R3）。OFF 时静止门不查询（`GpsLogEventConsumer.java:294`）；窗口影子是独立开关（`smart-livestock-server/src/main/resources/application.yml:177`，默认 false） |

### E. WindowedMotionClassifier

| 核查点 | 结论 | 依据 |
|---|---|---|
| E1 窗口边界 | 短窗 `[now-2h, now]` 闭区间，长窗 `[now-26h, now-2h)`，不重叠不漏段；`now-2h` 归短窗 | `WindowedMotionClassifier.java:94-113`；输出 D10 |
| E2 中位数 | 奇偶均正确，经纬度分别取中位（小范围内可接受） | `WindowedMotionClassifier.java:141-159`；输出 D11（4 点时因样本不足返回 UNKNOWN，偶数中位算法未被该用例触达） |
| E3 乱序 / 重复 / 未来帧 / 断档 / 样本不足 | 乱序与重复不影响结果；未来帧被忽略；样本不足返回 UNKNOWN 且两个距离为 NaN | 输出 D7、D8、D9、D11、D12 |
| E4 t-20min 持续判定 | 用同一 `windowDistance` 在 `now-20min` 处重算，窗口定义一致 | `WindowedMotionClassifier.java:80-82` |
| E5 四类输入 | 单帧跳点 → UNKNOWN（D14）；短时移动 → UNKNOWN；慢速漂移（短窗中位不动）→ STATIONARY；真实移动 → 2 h 后才 MOVING，且**转场后 12–13 小时仍判 MOVING**（R2） | 输出 D1、D5、D6、D14；`Relocate` 输出 |
| E6 currentToShort | 高噪声静止设备（每轴 σ≈24.5 m，约对应径向 P95 60 m）有 26/120 ≈ 22% 的时刻判 UNKNOWN（R12） | 输出 D13 |
| E7 时区 | 全程 `Instant`，无本地时区混入 | 代码阅读 |
| E8 NaN/Infinity | 样本不足时 NaN 会进入 `audit.gps.windowMotion` 日志（R13）；比较方向安全（`NaN <= 40` 为 false） | `WindowedMotionClassifier.java:61,117` |

### F. 消费者与查询

| 核查点 | 结论 | 依据 |
|---|---|---|
| F1 26h 查询性能与事务 | 基线上默认关闭（`shadow-enabled:false`），开启后**每个定位帧**都查、且在消费者事务内、无行数上限、无来源过滤（R3） | `GpsLogEventConsumer.java:206,277-290`；`IoTQueryPortImpl.java:295-314` |
| F2 findRecentByDeviceId | `report_time <= :atOrBefore ORDER BY report_time DESC` + `PageRequest.of(0, limit)`，排序与 limit 正确 | `SpringDataDeviceTelemetryLogRepository.java:18-27`；`JpaDeviceTelemetryLogRepositoryImpl.java:51-56` |
| F3 reportTime 等值 2 秒容差 | telemetry 与 GPS 出箱任务同一事务写入、同一 Instant；两表都是 TIMESTAMP(µs)，精度不会漏。但容差会把 1–2 秒内的邻帧当成当前帧（R6） | `V20260822200000__gps_ingestion_outbox.sql:9`；`V20260709120000__phase3_device_extension.sql:54`；输出 F1–F5 |
| F4 多设备 / 多安装 / DATAGEN | 证据查询按 deviceId，单设备；窗口查询按 livestock 的全部在装设备合并、且不过滤 source（手工导入与仿真数据会混入中位） | `IoTQueryPortImpl.java:300-313` |
| F5 空结果 / 异常 | 空结果：门返回无证据、分类器返回 UNKNOWN，消费者继续；异常：向上抛，整帧处理失败（R3） | `GpsLogEventConsumer.java:271-274` |

## 3. 发现清单

| # | 严重度 | 文件与行号 | 问题一句话 | 失败场景（输入/状态 → 错误结果） | 证据 | 建议修法 | 确认 |
|---|---|---|---|---|---|---|---|
| R1 | **HIGH（潜伏）** | `AgenticPlatformReportData.java:97-98,184-195` | 平台解码器把 0x63 原始值以 `accuracy` 字段下发，原始值 ≤500 时会被当成“米”接受并写入出箱与 gps_logs | decodeData `accuracy: 290` + hex 0x63=0x0122 → readings 同时含 `accuracy=290`（米语义）与 `accuracyRaw=290`；该值经 `parseAccuracy` 放行进入 `gps_ingestion_tasks` / `gps_logs.accuracy` / `GpsLogUpdatedEvent.accuracy`。后续 `AUTO` 质量来源优先取 REPORTED_ACCURACY，E 被抬高 → 包络 1.5E 抬高（过度抑制）；b919 中 !88 的出界确认阈值 `max(E, accuracy, 10 m)` 被抬到数百米 → 数百米内的真实出界不告警 | 协议文档第 263 行：`gat-100_chirpstack_v1.2.0.js` 把该字段命名为 `accuracy`；过滤只判 `(0, 500]`（`AgenticPlatformReportData.java:192`、`TelemetryIngestionService.java:511`）；输出 B2、B3。改动前（`83295c2a`）该类不读 accuracy、`enqueueGps` 不设 accuracy，整条链路由 !85 引入。当前 dev/test 两库 accuracy 行数为 0、已观测原始值 515 > 500，故尚未触发 | hex 解出 0x63（SW7+ 帧）时，丢弃与 accuracyRaw 相等或来源同为该字段的 decodeData `accuracy`/`gpsAccuracy`；单位确认前对带 0x63 的帧一律不信任 decodeData 的 accuracy。补用例：raw 290 / 500 / 0x0000 | CONFIRMED |
| R2 | MEDIUM | `WindowedMotionClassifier.java:92-130` | 真实转场后约 12–13 小时内，动物已静止仍被判 MOVING | 10 分钟或 3 分钟点频，动物在 now-3h 前从 A 移到 222 m 外的 B 后一直静止 → `classify` 返回 MOVING（shortToLong=222.4）；直到转场约 14–15 小时后才转 STATIONARY。基线上只影响 `audit.gps.windowMotion` 日志；b919 中 !87 以 `shortToLong ≤ 40` 作为放行条件 → 每次转场后约 12 小时内静止漂移门被否决、不抑制 | `Relocate` 输出：2/3/6/10/13 h 前 → MOVING；14 h → shortToLong 111.2 仍 MOVING；15 h → STATIONARY。原因：长窗 `[now-26h, now-2h)` 跨越了转场时刻 | 长窗改为“上一段稳定停留”的中位（如长窗内部也做稳定性判定，或以最近一次位移为界截断）；或对长窗按时间加权/取众数 | CONFIRMED |
| R3 | MEDIUM | `GpsLogEventConsumer.java:190-206,271-274,292-306`；`IoTQueryPortImpl.java:295-314` | 证据/影子查询在消费者事务内执行且异常不隔离，SHADOW“零行为变化”在故障路径不成立 | SHADOW 模式下 `findMotionEvidence` 或 `qualityRepository.findById` 抛异常（连接超时等）→ `onMessage` 捕获后重抛 → 事务回滚、该定位帧不更新位置、RocketMQ 重投；改动前这些查询不存在。基线开启窗口影子后每帧一次 26h 全量 GPS 行加载（无 limit、无 source 过滤），高频或仿真设备下每帧加载数万实体 | `GpsLogEventConsumer.java:113,271-274`（单事务 + 重抛）、`:206,277-290`（每帧调用）、`:297-303`（两处查询）；`IoTQueryPortImpl.java:310-311`（`findByDeviceIdAndRecordedAtBetween` 无上限） | 证据与影子查询包 try/catch，异常按“无证据”处理并记 warn；26h 查询移出事务或加行数上限与 source 过滤（仅 AGENTIC_PLATFORM / THINGSBOARD） | CONFIRMED |
| R4 | LOW | `StaticDriftGate.java:45-47` | 抑制范围以 1.5E 为上界，E 小或未标定设备 45 m 以上的静止漂移不抑制，与类注释“数百米漂移”的目标不一致；测试名 `lowQualityDevice…` 用的是 E=5.0（高质量值），命名与语义相反 | E=null（未标定）、step=0、1.06 g、静止但漂移 101.4 m → `suppress=false`，帧按原逻辑受信并推进位置 → 仍可能误告警 | 输出 C3、C4（E=57.38 时 86.0 抑制、86.1 不抑制）、C5；`StaticDriftGateTest.java:54-60` | 改测试名并在注释写明“只在设备自身噪声包络内抑制”；若目标是百米级漂移，应改为下限触发 + 窗口证据（!87 已朝此方向改），而不是 1.5E 上限 | CONFIRMED |
| R5 | LOW | `IoTQueryPortImpl.java:280`；`StaticDriftGate.java:40-41` | 静止判据的 `stepNumber` 只来自 decodeData 的 `stepNumber`，hex 兜底产生的 `stepCount` 不落 telemetry 表；语义（周期/累计）无任何断言 | 平台 decodeData 缺 `stepNumber`（只有 hex 可解）→ `device_telemetry_logs.step_number` 为 NULL → `staticEvidence` 恒 false，门控静默失效；若某版本平台下发累计步数 → `stepNumber==0` 几乎不出现，门控同样静默失效 | `TelemetryIngestionService.java:388`（只存 stepNumber）；`DecodedTrackerFrame.java:92`（hex 写 stepCount）；输出 B11、C7。实际数据为周期值（§1.3） | hex 解出 stepCount 且 decodeData 无 stepNumber 时写入同一语义字段；在 `MotionEvidence` 上写明周期语义并加守护用例 | CONFIRMED |
| R6 | LOW | `IoTQueryPortImpl.java:264-271` | reportTime 匹配的 2 秒容差会把 1–2 秒内的邻帧当成当前帧 | 设备 1 帧/秒，当前帧的 telemetry 行缺失但 GPS 事件存在（任何只写 GPS 不写 telemetry 的路径）→ 取到前一帧的步数/加速度当作当前证据 | 输出 F2、F3（邻帧 T-1s、T-2s 均返回证据）、F4（T-3s 返回空） | 容差收紧到 <1 个最小上报间隔，或改用 `(deviceId, reportTime)` 精确匹配（两表同一 Instant 写入，无需容差） | CONFIRMED |
| R7 | LOW | `TrackerPayloadDecoder.java:74-81` | 尾部 TLV 截断或未知类型时整帧丢弃，已正确解出的位置一并丢失（既有策略，!85 把 SW7 帧加长到 51 字节，正好是 DR0 上限） | SW7 帧最后 1 字节丢失 → 返回 empty → 该次定位完全不入库；有效 lat/lng 之后出现未知类型 0x30 → 同样整帧丢弃 | 输出 A2、A7、A8；真实 SW7 帧长度 51（输出 A1） | 位置类 TLV 解出后，尾部可选 TLV 截断时保留已解字段并记 warn；未知类型维持拒绝 | CONFIRMED |
| R8 | LOW | `AgenticPlatformReportData.java:115-120` | 平台 decodeData 的值永远优先，hex 解码只补缺，无法纠正平台解码器的已知偏差 | decodeData `latitude=28.100000` 与 hex `28.247567` 不一致 → 取 28.1 | 输出 B4 | 两路都存在且不一致时记 warn（或以固件帧为准），便于发现平台解码器回退 | CONFIRMED |
| R9 | LOW | `AgenticPlatformReportData.java:188` | 字符串型 accuracy 被静默丢弃 | decodeData `accuracy: "12.5"` → readings 无 accuracy | 输出 B5 | 接受可解析的数字字符串，或至少记 debug | CONFIRMED |
| R10 | LOW | `IoTQueryPortImpl.java:286-293`；`StaticDriftGate.java:23-24` | 静息带 0.7–1.3 g 在两处分别硬编码 | 任一处调参另一处不随动 → `restFrameCount` 与 `isRestAcceleration` 口径分叉 | 代码阅读 | `isRestFrame` 复用 `StaticDriftGate.isRestAcceleration` | CONFIRMED |
| R11 | LOW | `MovementState.java:53-57`；`GpsLogEventConsumer.java:226-227` | ENFORCE 下 RECOVERING 态遇到被抑制帧会落入 TRANSPORT | 动物处于 RECOVERING，卧下静止（step 0）且抖动超出阈值 → 帧 untrusted → `next(RECOVERING, false, …)` 走 default 分支 → TRANSPORT，告警评估暂停直到下一帧受信 | 代码阅读；无用例 | 状态机对“静止抑制”与“速度漂移”区分来源，或 RECOVERING 遇静止抑制保持 RECOVERING | PLAUSIBLE |
| R12 | LOW | `WindowedMotionClassifier.java:67-74` | 高噪声静止设备约 22% 的时刻判 UNKNOWN，恰是需要抑制的离群帧 | 每轴 σ≈24.5 m 的静止设备，120 个时刻里 26 个 UNKNOWN（σ≤12 m 时 0 个） | 输出 D13 | 阈值随设备 E 自适应（如 `max(40, 0.67·E)`）；!87 的放行条件用 shortToLong 而非 state，当前不受影响 | CONFIRMED |
| R13 | LOW | `WindowedMotionClassifier.java:61,117`；`GpsLogEventConsumer.java:285-289` | 样本不足时 NaN 距离被格式化进审计日志 | 长窗 <3 点 → 日志出现 `shortToLong=NaNm` | 输出 D11、D12；代码阅读 | 日志前判断 `hasEnoughSamples`，或输出 `n/a` | CONFIRMED |

## 4. 测试缺口（不判为 bug）

| 测试类 | 缺口 |
|---|---|
| GpsLogUpdatedEventTest | 不存在；事件类无任何测试（五参委托 null、Jackson 序列化含 accuracy、消费者忽略新字段均无用例） |
| TrackerPayloadDecoderTest | 无 0x63 值截断、0x63 位于帧中、重复 0x63、0x63=0 的用例（输出 A2–A5 均无断言覆盖） |
| AgenticPlatformReportDataTest | 无“decodeData 与 hex 同时存在”的优先级用例（R8）；无 raw ≤500（R1）、字符串 accuracy（R9）、`gpsAccuracy` 与 `accuracy` 并存的用例 |
| TelemetryIngestionServiceTest | accuracy 仅断言 5.5 透传（`TelemetryIngestionServiceTest.java:194-207`）；无负数/0/500 以上/不可解析；无“accuracyRaw 不进 task.accuracy”的断言 |
| StaticDriftGateTest | 边界用例齐，但 `lowQualityDeviceWithLargeExcursion_isNotSuppressed` 的命名与取值相反（R4）；无 `minRestFrames=0`、`accelMagnitudeG=null` 用例 |
| WindowedMotionClassifierTest | 无“转场落在长窗内”（R2）、乱序、重复时间、未来帧、断档、真实噪声幅度、数值距离断言的用例；`sustainedTwoHundredMetreShift` 只覆盖转场发生在 2 h 之前的情况 |
| GpsLogEventConsumerTest | ENFORCE 仅 1 个用例（`GpsLogEventConsumerTest.java:409-430`）；无抑制解除后的重建基线、被抑制帧不成 transport、OFF 不查询、窗口影子、查询异常传播的用例 |
| IoTQueryPortImpl | `findMotionEvidence` 与 `findGpsPointsByLivestockId` 无单元测试（时间容差、当前帧计数、多设备合并） |
| GpsAlertFlowTest / RealDataReplayTest | !85 只改了构造器接线，没有新增与门控相关的断言 |

## 5. 与 b919 发布内容（!87 / !88）的交互（范围外观察，未评审其本身）

- !87 以 `shortToLong ≤ 40` 作为静止抑制的放行条件并把窗口查询默认打开（`GPS_WINDOW_MOTION_ENABLED:true`），查询只在 step 0 + 静息加速度 + 位移 ≥30 m 的可疑帧触发。R2 在该逻辑下表现为：每次真实转场后约 12 小时内静止漂移门不抑制（不产生新告警，只是功能失效）。
- !88 读取事件里的 `accuracy` 参与出界确认阈值。R1 一旦触发，阈值会被伪米值抬高。当前库内 accuracy 行数为 0，阈值实际为 `max(E, 10 m)`。
- R3 的 26h 查询在 !87 中仍在消费者事务内且无行数上限；test 现网 3 分钟点频（26h 约 520 行）无压力，高频或仿真设备环境需留意。

## 6. 结论与建议

1. **是否继续使用当前实现**：可以。默认 SHADOW 模式下，正常路径的行为变化只有日志与两次轻量查询；解码与合并层的 correctness（0x63 对齐、raw 515 拒绝、胶囊路径隔离、事件兼容）经代码与脚本核实无问题。
2. **必须先修的 BLOCKER / HIGH**：无 BLOCKER；HIGH 仅 R1，须在以下任一情况出现前修复：开启 ENFORCE、依赖事件 accuracy 的出界确认对真实 SW7 设备生效、SW7 设备上报 raw ≤500 的帧。
3. **可以后置的项**：R2（建议开启 ENFORCE 前处理）、R3（异常隔离可先做，行数上限随观测 Campaign 再定）、R4–R13。
4. **覆盖不足的测试**：见 §4。

## 7. 临时脚本输出（节选，2026-12-15）

```
A1 real SW7 frame bytes=51 -> present lat=28.247567 lng=112.851499 stepCount=0 accuracyRaw=515
A2 SW7 minus last byte (0x63 value truncated to 1 byte) -> EMPTY (frame rejected)
A3 0x63 mid-frame -> present ... accuracyRaw=515
A4 two 0x63 TLVs (515 then 256) -> ... accuracyRaw=256
A5 0x63 = 0x0000 -> ... accuracyRaw=0 (readings 含 accuracyRaw=0)
A7 valid lat/lng then unknown type 0x30 -> EMPTY (frame rejected)
A8 SW7 + one trailing 0x00 byte -> EMPTY (frame rejected)

B1 decodeData.accuracy = raw 515 (same as hex 0x63) -> accuracy=null accuracyRaw=515
B2 decodeData.accuracy = raw 290 (hex 0x63=0x0122) -> accuracy=290 accuracyRaw=290
B3 decodeData.accuracy = raw 500 (hex 0x63=0x01F4) -> accuracy=500 accuracyRaw=500
B4 decodeData lat differs from hex lat -> ... lat=28.1
B5 accuracy as string "12.5" -> accuracy=null
B7 accuracy 0 -> accuracy=null        B8 accuracy -3 -> accuracy=null
B9 accuracy 500.01 -> accuracy=null   B10 accuracy 500 (boundary) -> accuracy=500
B11 decodeData stepNumber=1234 + hex stepCount=0 -> stepNumber=1234 stepCount=0
B14 CAPSULE + tracker hex -> accuracy=null accuracyRaw=null lat=null

C1 E=null excursion 44.99 -> suppress=true     C2 E=null excursion 45.00 -> suppress=false
C3 E=57.38 excursion 86.0 -> suppress=true envelope=86.07
C4 E=57.38 excursion 86.1 -> suppress=false
C5 E=5 excursion 101.4 static -> suppress=false (staticEvidence=true)
C7 stepNumber null -> staticEvidence=false

D1 relocation 3 h ago, static since -> MOVING shortToLong=222.4 currentToShort=0.0 n=(13,144)
D2 relocation 23 h ago -> STATIONARY    D5 relocation 70 min ago -> UNKNOWN
D7 shuffled input -> MOVING (same)     D8 every point duplicated -> MOVING n=(26,288)
D9 plus two far-away future points -> MOVING (same)
D10 26 h of points spanning [now-26h, now] -> STATIONARY n=(13,144)
D11 four points only -> UNKNOWN shortToLong=NaN n=(2,2)
D12 stale now (last point 10 h old) -> UNKNOWN n=(0,97)
D13 static device sigma=4.0 -> {STATIONARY=120}; sigma=12.0 -> {STATIONARY=120}; sigma=24.5 -> {STATIONARY=94, UNKNOWN=26}
D14 static + single 100 m spike at now -> UNKNOWN currentToShort=100.2

Relocate (3-minute cadence): moved 2/3/6/10/13 h ago -> MOVING shortToLong=222.4; 14 h -> MOVING shortToLong=111.2; 15/20/23/25 h -> STATIONARY

F1 current frame at T -> MotionEvidence[stepNumber=0, accelMagnitudeG=1.06, restFrameCount=1, sampledFrameCount=1]
F2 only an older frame at T-1s -> Optional[MotionEvidence[...]] (邻帧被当成当前帧)
F3 only an older frame at T-2s -> Optional[MotionEvidence[...]]
F4 only an older frame at T-3s -> Optional.empty
F6 current + 4 older (1.35 g 一帧不在带内) -> restFrameCount=4 sampledFrameCount=5
```

复核用工作树 `/tmp/gps-review-85`（detached @ `2fc4785d`）与脚本目录 `/tmp/gps-review-harness/` 未对仓库做任何修改；本报告是唯一写入仓库的文件，未提交。
