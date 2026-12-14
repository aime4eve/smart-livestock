# GPS 数据完整性与静止漂移门控 · 实施记录（P0/P1）

日期：2026-12-14  
分支：feat/gps-data-static-gate（基于 GitLab origin/master ca221309）  
计划：docs/superpowers/plans/2026-12-14-gps-data-completeness-static-gate-plan.md

## 1. 现场报文

设备 00956906000fba16（device 307 / 牲畜 555）的 SW7 周期帧：

text
68 6B 74 00 B8 01 04 07 03 63 10 01 AF 06 0F 11 06 B9 FA 2B 15 00 00
0B FF 67 0C FF 67 0D 00 99 39 00 00 00 00 00 00 00 00 00 00 00 00 00 00 0A 63 02 03


解码结果：

| 字段 | 值 |
|---|---|
| 版本 | HW 4 / SW 7 |
| 电量 | 99% |
| 纬度 | 28.247567 |
| 经度 | 112.851499 |
| 步数 | 0 |
| 三轴加速度 | -153 / -153 / 153 raw，合成约 1.06 g |
| 运行配置 | runMode=0，空闲上报 10 分钟 |
| 0x63 | 515（accuracy 原始值，单位待确认） |

该坐标与服务端告警 12241 的 signedDistanceM=101.4、phase=FAR 完全对应；前一帧坐标 28.246704,112.851278，两帧相距约 98.4 m、间隔 566 秒，隐含速度约 0.17 m/s，低于牛 5 m/s 的速度上限。

## 2. P0 实施内容

### 2.1 解码器支持 0x63

- TrackerPayloadDecoder 新增 TYPE_ACCURACY=0x63，长度 2，大端 u16；
- DecodedTrackerFrame 新增 accuracyRaw，toReadings() 输出 accuracyRaw；
- 不写 accuracy，避免把未标定的 515 当成 515 米；
- 协议文档与 GAT-100 培训材料补充该字段和“单位待确认”说明。

### 2.2 NS 路径兜底与 accuracy 透传

- AgenticPlatformReportData 对 tracker 的 hexData 做兜底解码，按“NS 已解字段优先、缺失字段补齐”合并；
- NS 若提供米制 accuracy/gpsAccuracy，且值在 (0, 500] 米内，才写入 readings.accuracy；
- TelemetryIngestionService.enqueueGps 把 readings.accuracy 写入 gps_ingestion_tasks.accuracy（列已存在，无迁移）；
- 0x63 原始值仍只以 accuracyRaw 形式存在于解码结果，不冒充米。

### 2.3 事件携带 accuracy

- GpsLogUpdatedEvent 新增可空 accuracy 字段；
- 保留原五参构造器（委托为 accuracy=null），旧调用不变；
- GpsLogApplicationService 发布会带上 accuracy。

## 3. P1 静止漂移门控

### 3.1 判据

新增纯函数 StaticDriftGate：

text
staticEvidence =
  stepNumber == 0
  AND accelMagnitudeG ∈ [0.7, 1.3]
  AND 最近 5 帧中至少 3 帧为静息

envelope = 1.5 × max(deviceE, 10m)
suppress = staticEvidence AND 0 < excursion < envelope


deviceE 读 device_gps_quality.e_p95_m（每日预计算），不调用历史重算链，避免每帧扫 30 天数据。

### 3.2 接入方式

GpsLogEventConsumer 新增 smartlivestock.gps.static-gate.mode：

| 模式 | 行为 |
|---|---|
| OFF | 不查询、不计算 |
| SHADOW | 只输出 audit.gps.staticGate 日志，告警与位置不变（默认） |
| ENFORCE | 判定为静止漂移时按不可信帧处理：DRIFT、持有可信位置、不评估围栏 |

数据来源为 device_telemetry_logs 的步数与 accel_magnitude_g，通过 ranch IoTQueryPort.findMotionEvidence 读取；原始 GPS 行不修改。

## 4. 实际执行与结果

### 4.1 编译

text
cd smart-livestock-server
./gradlew compileJava
BUILD SUCCESSFUL


### 4.2 目标测试

text
./gradlew test
  --tests 'com.smartlivestock.iot.domain.service.TrackerPayloadDecoderTest'
  --tests 'com.smartlivestock.iot.application.AgenticPlatformReportDataTest'
  --tests 'com.smartlivestock.iot.application.TelemetryIngestionServiceTest'
  --tests 'com.smartlivestock.iot.domain.event.GpsLogUpdatedEventTest'
  --tests 'com.smartlivestock.ranch.application.quality.StaticDriftGateTest'
  --tests 'com.smartlivestock.ranch.infrastructure.mq.GpsLogEventConsumerTest'
  --tests 'com.smartlivestock.ranch.infrastructure.mq.GpsLogEventConsumerRealDataReplayTest'
  --tests 'com.smartlivestock.integration.GpsAlertFlowTest'
BUILD SUCCESSFUL


测试结果统计：**100 个用例，0 失败，0 错误**。

覆盖点：

- SW7 现场帧解码出 lat 28.247567、lng 112.851499、step 0、accel 约 1.06 g、accuracyRaw 515；
- 旧帧（无 0x63）仍正常；
- accuracy 只在合理米制范围内透传；
- 事件新旧构造器均可用；
- 门控判据：静止 101.4 m 漂移 → suppress；3 m 边界抖动 → suppress；有步数/高加速度 → 不 suppress；E=5 m 且 101 m → 不 suppress；
- ENFORCE 下静止漂移帧保持可信位置、不生成围栏告警。

### 4.3 test 环境告警距离回放（逻辑层）

用 2026-12-12～12-14 test 环境 fence 22 告警距离与设备 E 做包络核对：

| 牲畜 | 告警数（有距离） | 最大距离 | 设备 E | 包络 1.5E | 包络内 |
|---|---|---|---|---|---|
| 38 木子2 | 86 | 76.4 m | 57.38 m | 86.1 m | 86 |
| 48 555 | 105 | 101.4 m | 92.69 m | 139.0 m | 105 |
| 52 木子3 | 0（该窗口无距离行） | — | 49.90 m | 74.9 m | — |

如果这些帧同时满足“步数 0 + 加速度静息 + 最近 3 帧静息”，门控会把它们全部纳入 suppress 范围。该结论是距离与设备质量的逻辑核对，不是运行时全量回放；全量回放需要部署 dev 后用真实 device_telemetry_logs 跑。

## 5. P1.5 窗口中位运动分类（影子）

新增 WindowedMotionClassifier：

- 短窗最近 2 小时、长窗此前 24 小时，各自取经纬度中位；
- 短长中位距 > 40 m 且持续 20 分钟 → MOVING；≤ 40 m 且当前帧靠近短窗中位 → STATIONARY；其余 UNKNOWN；
- 单帧 100 m 跳点不会移动中位，也不会被误判为 MOVING；
- 纯函数单测 5/5（静止、持续位移、短时位移、样本不足、空输入）；
- 消费者新增 smartlivestock.gps.window-motion.enabled，默认 true；只有“步数 0 + 加速度静息 + 位移 >=30m”的可疑帧才查 26h 窗口，记录 audit.gps.windowMotion；
- 窗口中位已接入 StaticDriftGate：窗口可用且短长中位距 >40m 时，否决静止漂移抑制；窗口稳定时才允许抑制。

## 6. 当前边界

- 0x63 单位未确认：只保存 accuracyRaw，不写米制 accuracy；
- 原始 hex 落库、历史 accuracy 回填仍需 Flyway 迁移/历史重拉，尚未执行；
- 门控默认 SHADOW，线上告警不变；需观察 3 天后再评估 ENFORCE；
- 概览 marker / 轨迹 / 可信位置三套展示口径统一不在本次范围。

## 7. 后续

1. 部署 dev（SHADOW），观察 audit.gps.staticGate 日志与 307/38 的误报；
2. 回放 277/317 的 12-10 真实移动数据，确认 ENFORCE 不漏报；
3. 与固件确认 0x63 单位，必要时用 RTK 静态台标定；
4. 单独评审 raw payload 落库与历史回填的 Flyway 迁移。
