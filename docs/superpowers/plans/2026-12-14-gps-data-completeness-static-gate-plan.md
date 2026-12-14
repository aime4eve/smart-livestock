# GPS 数据完整性与静止漂移门控 · 实施计划（P0/P1）

日期：2026-12-14  
分支：`feat/gps-data-static-gate`（基于 GitLab `origin/master` ca221309）  
关联：#72、#75、#78、#121

## 1. 背景与结论

设备 `00956906000fba16`（device 307 / 牲畜 555）的 SW7 报文已包含：

- 经纬度、步数（本帧 0）、三轴加速度（约 1.06 g）、电量、运行配置；
- 新增 `0x63` 精度字段（本帧原始值 515，单位未标定）。

但这帧把静止设备报到了围栏外 101.4 m，触发 `FAR` 告警。链路上的缺口不是“设备没数据”，而是：

1. `0x63` 没有解析、没有入库；
2. 步数/加速度入库了，但没有传给围栏判定；
3. 围栏判定只看单帧经纬度，速度门限是 5 m/s，0.17 m/s 的慢漂全部通过；
4. 设备质量 `E=92.69 m` 只被写成 `LOW` 标签，不参与告警创建与推送。

## 2. 范围

### P0 · 数据完整性（本计划实施）

- 解析并保留 `0x63` 原始值（`accuracyRaw`），不擅自换算为米；
- NS 路径增加 tracker `hexData` 兜底解码，补齐 NS 解码器可能漏掉的字段；
- `enqueueGps` 透传 `readings.accuracy` 到 `gps_ingestion_tasks` / `gps_logs`（仅当上游给出米制 accuracy）；
- `GpsLogUpdatedEvent` 增加 `accuracy` 字段，供围栏消费者使用；
- 修 `TrackerPayloadDecoder` 对 SW7 `0x63` 的支持，文件导入不再整帧丢弃；
- 更新协议文档与培训材料。

### P1 · 静止漂移门控（本计划实施，先影子）

- 新增纯函数 `StaticDriftGate`：步数 0 + 加速度静息 + 最近 N 帧持续静息 + 位移在设备 `E` 的噪声包络内 → 判为静止漂移；
- `GpsLogEventConsumer` 接入三档配置 `OFF / SHADOW / ENFORCE`，默认 `SHADOW`；
- `SHADOW`：只记录 `audit.gps.staticGate`，不改变现有告警；
- `ENFORCE`：把静止漂移帧按不可信帧处理（DRIFT，持有可信位置，不评估围栏）；
- 回放 307 的 12-12～12-14 数据，验收误报下降；回放 277/317 的 12-10 真实移动数据，验收不漏报。

### 不在本计划

- `raw_payload` 原始帧落库（需要 Flyway 迁移，单独确认）；
- 历史 `gps_logs.accuracy` 回填（需要重拉 NS 历史，单独确认）；
- 概览 marker / 轨迹 / 可信位置三套展示口径统一（P2）；
- `0x63` 单位标定（需固件确认 + RTK 静态台对照，单独立项）。

## 3. 任务拆分

### Task 0 · 基线与分支

- 从 `origin/master` 建 `feat/gps-data-static-gate`；
- 编译基线：`./gradlew compileJava`；
- 后端目标测试基线记录。

### Task 1 · 解码器支持 `0x63`

文件：

- `smart-livestock-server/src/main/java/com/smartlivestock/iot/domain/service/TrackerPayloadDecoder.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/domain/service/DecodedTrackerFrame.java`
- `docs/protocols/LoRaWAN 牛羊追踪器上行 Payload 解析协议定义.md`
- `docs/training/04-gat-100-cattle-sheep-tracker-training.md`

要求：

- `0x63` 长度 2，大端 u16，映射 `accuracyRaw`；
- `toReadings()` 输出 `accuracyRaw`，不写 `accuracy`（单位未标定）；
- 用现场 SW7 报文做单测：lat 28.247567 / lng 112.851499 / step 0 / accel 1.06 g / accuracyRaw 515；
- 旧帧（无 `0x63`）仍正常解码。

验收：

- `TrackerPayloadDecoderTest` 全绿；
- 现场报文不再返回 `Optional.empty()`。

### Task 2 · NS 路径兜底与 accuracy 透传

文件：

- `smart-livestock-server/src/main/java/com/smartlivestock/iot/application/AgenticPlatformReportData.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/application/TelemetryIngestionService.java`
- 对应测试。

要求：

- tracker 且 `hexData` 非空时，用 `TrackerPayloadDecoder` 解码，按“NS 已有字段优先、缺失字段补齐”合并；
- `accuracy` 仅当上游给出米制值时透传，`accuracyRaw` 不冒充米；
- `enqueueGps` 写 `accuracy` 到出箱任务（列已存在，无迁移）。

验收：

- 单测覆盖：NS 缺 `accuracy` 时由 hex 补 `accuracyRaw`；`enqueueGps` 在 `readings.accuracy` 存在时写入任务；
- `gps_ingestion_tasks` 无 schema 变化。

### Task 3 · 事件携带 accuracy

文件：

- `smart-livestock-server/src/main/java/com/smartlivestock/iot/domain/event/GpsLogUpdatedEvent.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/application/GpsLogApplicationService.java`
- 测试。

要求：

- 增加可空 `accuracy` 字段，旧构造器保留（五参重载）；
- MQ 消费者对缺失字段保持兼容。

验收：

- 事件序列化/反序列化单测；
- 现有消费路径编译通过。

### Task 4 · 静止漂移门控（影子）

文件：

- 新增 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/quality/StaticDriftGate.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumer.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/port/IoTQueryPort.java`
- iot 侧端口实现与 telemetry 查询
- `application.yml` 增加 `smartlivestock.gps.static-gate.mode`

判据（第一版）：

```text
staticEvidence =
  stepCount == 0
  AND accelMagnitudeG ∈ [0.7, 1.3]
  AND 最近 3 帧均为静息（step 0 + 上述加速度带）

noiseEnvelope = max(deviceE, 10m)
suppress = staticEvidence AND excursion < 1.5 * noiseEnvelope
```

- `SHADOW`：只打日志 `audit.gps.staticGate device=... livestock=... excursion=... envelope=... wouldSuppress=...`；
- `ENFORCE`：`suppress=true` 时按不可信帧处理（DRIFT，持有可信位置，不评估围栏）；
- 默认 `SHADOW`，dev 先观察 3 天。

验收：

- 纯函数单测：307 的 101.4 m / E=92.69 / step0 / 1.06g → suppress；3 m 边界抖动 → suppress；step>0 → 不 suppress；E=5m 且 101m → 不 suppress；
- 回放 307 12-12～12-14：当前 116 条告警，影子判定应覆盖其中绝大多数；`ENFORCE` 回放目标 ≤5 条；
- 回放 277/317 12-10 真实出栏：不得漏报。

### Task 5 · 文档与交付

- 实施记录：`docs/testing/2026-12-14-gps-data-static-gate-implementation.md`
- 记录实际执行的编译/测试命令与结果；
- 不提交、不推送，等待评审。

## 4. 风险

| 风险 | 处置 |
|---|---|
| `0x63` 单位未知 | 只存原始值；不写 `gps_logs.accuracy`，待固件确认 |
| 步数传感器失灵（192 号全 0） | 门控同时要求加速度静息 + 最近 3 帧；仍可能漏判，影子期评估 |
| `ENFORCE` 误压真实越界 | 先 SHADOW 3 天；回放真实移动数据验收后才切换 |
| 事件字段变更影响消费者 | 保留旧构造器，新增可空字段；消费端忽略未知/缺失 |
| telemetry 查询增加消费者耗时 | 按 `(device_id, report_time)` 单行查询，加索引确认 |

## 5. 验收口径

- 编译：`./gradlew compileJava`
- 目标测试：decoder、ingestion、event、gate 四组单测
- 回放：307 静止窗口误报下降 ≥90%；277/317 真实移动窗口召回 100%
- 生产行为：默认 `SHADOW`，告警数量与内容不变

## 6. 执行顺序

```text
Task 1 解码器
  → Task 2 NS 兜底/透传
  → Task 3 事件字段
  → Task 4 门控影子
  → Task 5 文档与回放
```

每个 Task 完成后先跑该 Task 的验证，再进入下一个；涉及 Flyway 的原始帧落库与历史回填保持阻塞，等待单独确认。
