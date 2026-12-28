# 2026-12-28 围栏告警疑似 bug 根因排查报告（T1–T4，只读调查阶段）

> **阶段声明**：本文件为只读调查产物。全程未改数据库、未造数、未动设备、未碰 86/223 生产、未改业务代码、未 git add/commit/push；三个交付文件与证据目录保持未跟踪，等用户裁决入库。任何修复编码均"待用户批准后实施"。
>
> **环境**：仓库本地 master（只读事实源）；test 库经 `ssh agentic@172.22.1.123` → 容器 `smart-livestock-server-postgres-1`，psql 会话时区 UTC，北京时间 = UTC+8；test 应用容器镜像构建于 2026-12-26（c9ffb30e 时代），上午 MR !154–!157 未部署。test 容器环境变量：`GPS_QUALITY_GNSS_ONLY_FILTER=true`、`GPS_QUALITY_P6_ENABLED=true`，`GPS_QUALITY_ENGINE_USES` 与 `GPS_STATIC_GATE_MODE` 未设置（取默认 static / SHADOW）。
>
> **证据目录**：docs/testing/evidence/suspected-bugs-2026-12-28/（可复放 SQL 为 .sql，原样输出为 .out，截图与复放脚本同目录）
>
> **设备索引（EUI 后 6 位）**：0fba38=328=118 胡-fba38（T1 主角）；0fb9fb=379=117 胡-fb9fb（T2 主角，曾 45 分钟黑窗）；0fb992=306=115 固fb992（对照 HIGH）；1264f9=511=111 木子-64f9（对照 LOW，告警行显示「置信边缘」）；0fb98e=512=112 木子-b98e（对照）；126572=514=116 固26572（对照）；0fb98f=355=35（T1 同病补充）。

## 0. 结论总览

| 项 | 等级 | 判定 | 一句话根因 | 量化影响 |
| --- | --- | --- | --- | --- |
| T1 | 高 | 确认（设计缝隙 + 实现不一致，非刷新管线停摆） | 标定会话只把 e_static 写进静态层（按设计），而 HISTORICAL_REST 的 rest 帧窗口被 effective_since=绑定时刻硬切；0fba38 的合格 rest 窗全部落在绑定之前，每日重算只能落回 DEFAULT；告警置信度又按包络源 UNCALIBRATED 派生为 LOW | 全库 DEFAULT/UNCALIBRATED 仅 4 台，其中标定 COMPLETED 仍 DEFAULT 的正是 328（0fba38）与 355（0fb98f）；0fba38 告警 12720 以 LOW 置信落库，界面显示「低置信」 |
| T2 | 高 | 确认（常态化双写，非一次事故） | THINGSBOARD（REST 通道）与 AGENTIC_PLATFORM（平台同步任务）两条入站各自调用 ingest 并各写一份 gps_logs；去重服务只挂在 TB 通道、且设计注释明确"双轨每帧必须产两行"；唯一键 (device_id, recorded_at) 被毫秒错位绕开 | 近 7 天 3 台设备共 460 对异源同点邻近帧（379=328 对、512=129 对、204=3 对）；379 七天内 TB 613 帧 / AP 326 帧；每对在围栏引擎与运动评估各走两遍 |
| T3 | 高 | 根因改写（主会话假设被反驳，渲染层正常） | 标记已渲染进语义树，不在画面里是因为首帧取景未避让底部弹层：_centerOnFarmOnce 的 padding 是四边 48，而其他相机路径都加了 _sheetOcclusionHeight+16；6 个 32×32 标记的屏幕 y=663–740，全部落在弹层（约 y≥460）之下 | 1440×900 下 6 头牲畜标记全部被遮挡；缩小一级即可见；附带独立小 bug：「全部已定位」在无定位集合为空时也会误报 |
| T4 | 低 | 证据已补充（2026-12-28 晚用户批准另立 #173；原为 #16 评论草稿） | 四台设备 48h 有效上行间隔 p50 578–598 s（约 9.6–10.0 分钟），p95 615–713 s，最大间隙 706–1868 s；设计节拍 30 s，缺口约 95% | 评论草稿见文末 §T4，供直接贴 #16；已建单 #173 |

---

## T1 标定 COMPLETED 未传导质量分层（0fba38 / 0fb98f）

### T1.1 现象与取证

复放 SQL 与输出：evidence 目录 t1-quality-and-sessions.sql / .out、t1-328-rest-frames.sql / .out、t1-328-alerts.sql / .out、t1-default-devices.sql / .out、t1-qualified-windows.py / .out、t1-355-installations.sql / .out。

1）质量行与 30 天标定会话（重绑设备 328/355 现状）：

```
 device_id |     dev_eui      | source  |  confidence  | e_p50_m | e_p95_m | e_static_m |   e_static_source   | sample_count | rest_sample_count |    effective_since_utc     |      window_start_utc      |       updated_at_utc
-----------+------------------+---------+--------------+---------+---------+------------+---------------------+--------------+-------------------+----------------------------+----------------------------+----------------------------
       355 | 00956906000fb98f | DEFAULT | UNCALIBRATED |   30.00 |   30.00 |      12.01 | CALIBRATION_SESSION |            0 |                 0 | 2026-12-20 13:16:39.862227 | 2026-12-20 13:16:39.862227 | 2026-12-20 23:08:52.599479
       328 | 00956906000fba38 | DEFAULT | UNCALIBRATED |   30.00 |   30.00 |       9.73 | CALIBRATION_SESSION |            0 |                 0 | 2026-12-23 01:26:23.511368 | 2026-12-23 01:26:23.511368 | 2026-12-28 03:20:00.16691
(2 rows)
```

会话清单（COMPLETED）：8 台可复现，328 会话结束 2026-12-22 11:18:47 UTC（e_p90=9.73、72 帧），355 会话结束 2026-12-20 23:08:52 UTC（e_p90=12.01、23 帧）；同批 306（e_p90 5.87、29 帧）、379（13.26、273 帧）、511（5.00、23 帧）等均为 HISTORICAL_REST。

2）全库"标定 COMPLETED 但质量分层仍 DEFAULT"清单（4 台 DEFAULT 中只有 2 台有 COMPLETED 会话）：

```
 device_id | source  |  confidence  |   e_static_source   | completed_sessions
-----------+---------+--------------+---------------------+--------------------
       191 | DEFAULT | UNCALIBRATED | MODEL_DEFAULT       |                  0
       328 | DEFAULT | UNCALIBRATED | CALIBRATION_SESSION |                  1
       355 | DEFAULT | UNCALIBRATED | CALIBRATION_SESSION |                  1
       454 | DEFAULT | UNCALIBRATED | MODEL_DEFAULT       |                  0
(4 rows)
```

3）328 的 rest 帧在信任起点两侧的分布（motion_intensity ≤ 0.15 g，30 天，UTC）：

```
      segment       | frames | rest_frames |       first_utc        |        last_utc
--------------------+--------+-------------+------------------------+------------------------
 before_trust_start |    186 |          53 | 2026-12-22 01:34:28+00 | 2026-12-23 01:25:19+00
 after_trust_start  |     34 |           5 | 2026-12-23 01:35:29+00 | 2026-12-28 06:11:34+00
(2 rows)
```

4）按 HistoricalRestQualityProvider 的资格条（2 h UTC 桶 ≥5 帧 + 步数不变 + 窗内 P90 散度 ≤100 m）用 Python 重算（t1-qualified-windows.py / .out 实跑）：

```
328 before 2026-12-22T04:00:00+00:00 frames 7  distinct_steps 1 stepUnchanged True p90 27.5
328 before 2026-12-22T06:00:00+00:00 frames 11 distinct_steps 1 stepUnchanged True p90 13.8
328 before 2026-12-22T08:00:00+00:00 frames 17 distinct_steps 1 stepUnchanged True p90 2.8
328 before 2026-12-22T10:00:00+00:00 frames 11 distinct_steps 1 stepUnchanged True p90 7.5
（328 after 没有任何 ≥5 帧的桶；355 则有大量 after 合格窗，见 T1.2 第 4 条）
```

5）328 告警行（告警行显示「低置信」= app_zh.arb 键 fenceConfidenceLow；quality_source=DEFAULT）：

```
  id   |      type      |  status   | confidence | quality_source | fence_id | livestock_id |          created_utc          |        created_bjt
-------+----------------+-----------+------------+----------------+----------+--------------+-------------------------------+----------------------------
 12720 | FENCE_APPROACH | ACTIVE    | LOW        | DEFAULT        |       63 |          118 | 2026-12-28 03:52:42.488589+00 | 2026-12-28 11:52:42.488589
 12695 | DEVICE_OFFLINE | DISMISSED |            |                |          |          118 | 2026-12-23 04:20:50.510773+00 | 2026-12-23 12:20:50.510773
 12688 | FENCE_BREACH   | DISMISSED | LOW        | DEFAULT        |       63 |          118 | 2026-12-23 01:48:23.564016+00 | 2026-12-23 09:48:23.564016
(3 rows)
```

注：告警时间列为 timestamp without time zone 存 UTC 墙钟，展示北京时间经 AT TIME ZONE 'UTC' AT TIME ZONE 'Asia/Shanghai' 换算；12720 即 12-28 11:52:42 北京时间。

### T1.2 根因（代码层）

**写入方与刷新触发**（grep device_gps_quality / HISTORICAL_REST / CALIBRATION_SESSION / DeviceGpsQuality 汇编）：

- 唯一写入口是 DeviceGpsQualityRecomputeService.recompute：先调 HistoricalRestQualityProvider.estimate，为空则回退 DefaultQualityProvider（DEFAULT_E_METERS=30、confidence=UNCALIBRATED、source=DEFAULT）；随后做静态层 overlay 并整体 upsert（`DeviceGpsQualityRecomputeService.java:54-117`）。
- 触发点四处：每日 cron `DeviceGpsQualityRecomputeScheduler.java:22`（默认 `0 20 3 * * *`，即服务器本地时区 03:20 北京时间 11:20）；标定会话 COMPLETED 时立即重算 `CalibrationSessionService.java:185`；管理写回后 `CalibrationLifecycleAdminService.java:96`；质量页读取到过期行时懒刷新 `QualityLayersService.java:66`。
- 管线没有停：328 的 updated_at=2026-12-28 03:20:00 UTC 与每日 cron 的 11:20 北京时间吻合，说明当天重算跑过，结果仍是 DEFAULT。

**328 为什么重算不出 HISTORICAL_REST**：

1. 会话 COMPLETED（12-22 11:18:47 UTC）只调用 recompute。HistoricalRestQualityProvider 的取样窗口起点 = max(now−30 d, effective_since)（`HistoricalRestQualityProvider.java:131-132`），而 328 的 effective_since=2026-12-23 01:26:23 UTC，恰好等于其设备绑定时刻（installations.installed_at=2026-12-23 01:26:23.510685，见下），晚于会话结束约 14 h。
2. 于是重算只看到 12-23 01:26 之后的 34 帧、5 个 rest 帧，且分成两个桶（12-28 04:00 桶 3 帧、06:00 桶 2 帧，均 <5）；用 328 历史数据核验，合格窗全部在信任起点之前（12-22 04:00–10:00 UTC 有 4 个：7/11/17/11 帧，步数不变、P90 散度 27.5/13.8/2.8/7.5 m）——被 effective_since 硬切掉。
3. 无合格窗 → 返回 null → 回退 DEFAULT；静态层 overlay 仍保留会话 e_static=9.73、来源 CALIBRATION_SESSION（日志注释里称为 #141 上线核验修复后的持久化 overlay 路径）→ 行呈现"e_static 有值、包络与置信度 DEFAULT"的混合态。
4. 绑定为什么在标定之后：328 的绑定行与 effective_since 的毫秒一致（12-23 01:26:23.510685 vs .511368），符合标定生命周期规范"绑定成功写 now 作 effective_since"的语义（`docs/superpowers/specs/2026-12-19-calibration-lifecycle-e-semantics-spec.md:117-125`），即先标定、后绑定的日常流程会必然出现"会话早于信任起点"。

```
 device_id |     dev_eui      | livestock_id |         removed_at         | device_type |        installed_at
-----------+------------------+--------------+----------------------------+-------------+----------------------------
       328 | 00956906000fba38 |          118 |                            | TRACKER     | 2026-12-23 01:26:23.510685
       355 | 00956906000fb98f |           35 | 2026-12-20 13:17:21.637307 | TRACKER     | 2026-12-20 13:16:39.833592
(2 rows)
```

**355 是另一个子形态**：355 在 12-20 13:16:39 UTC 绑定、42 秒后（13:17:21）被解绑，从此不在"已安装设备"集合里，`recomputeAll()` 不会再扫到它（`DeviceGpsQualityRecomputeService.java:42-50` 仅取 findInstalledDeviceSignals）；它的质量行停在 12-20 23:08:52 UTC（会话 COMPLETED 触发的最后一次重算），当时信任起点之后还没有合格窗。现在它其实已有多个合格窗（12-21 10:00、12-22 06:00、12-26 12:00、12-27 10:00 等，见 t1-qualified-windows.out），但没有任何触发点会再重算它——解绑设备的质量行冻结。该台牲畜 35 已不在栏，不作为本次主证，附列供排查参考。

**设计意图对照**：

- `docs/superpowers/specs/2026-12-18-device-static-calibration-feature-spec.md:20`（设计用语，非界面文案，〔B2〕）：标定会话只写 e_static，不进 AUTO 包络链，包络链与旧行为一致；同文件 :100 静态源组件不进 AUTO 包络链。328 的 e_static=9.73/CALIBRATION_SESSION 已按此设计落库，**这不是断点**。
- 生命周期规范 :117-125：effective_since 绑定成功写 now、上界钳位 now、下界 2026-12-18 12:00 UTC；:194 会话锚定窗不受 effective_since 影响（但 HISTORICAL_REST 的 2 h 滚动窗受它硬切，见 `HistoricalRestQualityProvider.java:124-132` 注释）；:83 失效事件也写 effective_since。规范只写了会话窗例外，没写"标定后绑定"时历史 rest 帧是否应继续可用 → 规格缝隙。
- 结论：T1 不是单点代码 bug，而是"e_static 分层设计 + effective_since 硬切 + 置信度仍按 AUTO 包络派生"三者拼出的用户可见缺陷；是否把"绑定晚于已 COMPLETED 会话"纳入例外需要用户/规格裁决（见修复方案设计文档 A1/A2 选项）。

### T1.3 界面与下游影响

- 告警行置信标签：`ThreeLevelFenceAlertEngine.java:838-864` 的 confidence 方法：estimate.confidence 为 UNCALIBRATED 时直接判 LOW；否则按引擎 E 与围栏 D 比：E≥D → LOW、E≥0.5D → MARGINAL、否则 OK，LOW 设备置信叠加 OK 会抬到 MARGINAL。328 的质量行 confidence=UNCALIBRATED → LOW（界面文案「低置信」，键 fenceConfidenceLow；对照 511 为 LOW、界面显示「置信边缘」= fenceConfidenceMarginal，可复证）。
- quality_source：`ThreeLevelFenceAlertEngine.java:838-864` 一带 null→DEFAULT；328 的 FENCE_APPROACH 12720 即落库 LOW/DEFAULT。
- 围栏卡片低置信计数 2 台与告警工作台标签均由该派生而来；328 是这 2 台的主体之一。
- 引擎阈值：`AutoDeviceQualityProvider.java:98-140` 的 applyEngineUses：engine-uses=static（默认，`GpsQualityProperties.java:41`）时，把 e_static=9.73 覆盖为引擎 E（QualityEstimate.withEMeters 保留 eStaticM）。所以**围栏引擎实际用 9.73 m 做 E，不是 30 m**；test 容器未设 GPS_QUALITY_ENGINE_USES，走默认 static。
- 但**静态漂移门**读的是库里的 e_p95_m=30：`GpsLogEventConsumer.java:331` deviceE=quality.getEP95M()，`StaticDriftGate.java:68` 包络 = 1.5 × max(e, 10) = 45 m（若用 9.73 则应为 14.6 m），抑制判据在该类 :79-80（staticEvidence 且 excursion>0 且 excursion<envelope 且（窗不可用或窗稳定））。即 DEFAULT 30 m 会把静态漂移门的抑制阈值放大到 45 m，覆盖 14.6–45 m 的真实位移；不过 default 模式 SHADOW（application.yml 第 243-246 行默认 `${GPS_STATIC_GATE_MODE:SHADOW}`，test 容器 env 无该键），当前只记日志、不改围栏判定；一旦切 ENFORCE 才生效。
- 影响面（全库）：DEFAULT/UNCALIBRATED 共 4 台，其中 2 台（328 0fba38、355 0fb98f）有 COMPLETED 会话却仍 DEFAULT；其余 2 台（191、454）无标定会话，属正常 DEFAULT。全库历史 rest 层 HIGH=11 台、LOW=1 台（同批分层查询输出见 t1-quality-and-sessions.out 第 1 段两行之外的全量统计）。

---

## T2 双源重复帧绕过 GPS 幂等键（0fb9fb / 0fb98e / 1264ef）

### T2.1 现象规模（近 7 天，SQL 见 t2-dual-source-and-pairs.sql / .out）

1）按设备×来源的 gps_logs 行数（7 天）：

```
 device_id |     dev_eui      | tb  | ap
-----------+------------------+-----+-----
       204 | 00956906001264ef |   6 |   3
       379 | 00956906000fb9fb | 613 | 326
       512 | 00956906000fb98e | 283 | 128
(3 rows)
```

2）±5 秒同坐标异源"邻近对"（每对按 id 小者计一次；p50/min/max 为两帧 recorded_at 差）：

```
 device_id | pairs | p50_s | min_s | max_s
-----------+-------+-------+-------+-------
       204 |     3 | 0.866 | 0.771 | 0.872
       379 |   328 | 0.564 | 0.106 | 4.084
       512 |   129 | 0.572 | 0.080 | 3.848
(3 rows)
```

→ 7 天合计 460 对；379 占 328 对（p50 0.564 s）。

3）379 样本（AP 整秒、TB 毫秒，持续逐帧双写；12 条样本）：

```
      source      |    recorded_bjt    |    recorded_utc
------------------+--------------------+--------------------
 THINGSBOARD      | 12-28 14:10:11.551 | 12-28 06:10:11.551
 AGENTIC_PLATFORM | 12-28 14:10:11.000 | 12-28 06:10:11.000
 THINGSBOARD      | 12-28 14:00:09.768 | 12-28 06:00:09.768
 THINGSBOARD      | 12-28 13:50:41.073 | 12-28 05:50:41.073
 AGENTIC_PLATFORM | 12-28 13:50:40.000 | 12-28 05:50:40.000
 THINGSBOARD      | 12-28 13:40:09.993 | 12-28 05:40:09.993
 AGENTIC_PLATFORM | 12-28 13:40:09.000 | 12-28 05:40:09.000
 THINGSBOARD      | 12-28 13:30:12.195 | 12-28 05:30:12.195
 AGENTIC_PLATFORM | 12-28 13:30:11.000 | 12-28 05:30:11.000
 THINGSBOARD      | 12-28 13:20:18.025 | 12-28 05:20:18.025
 THINGSBOARD      | 12-28 13:11:22.189 | 12-28 05:11:22.189
 AGENTIC_PLATFORM | 12-28 13:11:21.000 | 12-28 05:11:21.000
(12 rows)
```

gps_logs 现有索引：主键 gps_logs_pkey(id)、idx_gps_logs_device_time(device_id, recorded_at DESC)、uq_gps_logs_device_recorded_at(device_id, recorded_at) 唯一——毫秒错位使双方都过唯一键，不是索引缺失导致，而是两条写入路径没有跨源去重。

（v2 续证：12-28 03:11–04:21 UTC 新增 5 对仍在产生，见上午/下午报告的 q25 复放；本次 12:10 北京仍见 06:10:11.551/.000 相邻双行，说明至今持续。）

### T2.2 根因（两条入站 + 落库入口）

- AGENTS.md §2 既定事实：TelemetryIngestionService 主事务只写 gps_ingestion_tasks，GpsIngestionTaskScheduler 异步写 gps_logs。核对代码：`TelemetryIngestionService.java:481-528` enqueueGps 只写 gps_ingestion_tasks；`GpsIngestionTaskProcessor` 处理任务时调用 GpsLogApplicationService.logGps（`GpsLogApplicationService.java:29-42` 保存 GpsLog 并发布 GpsLogUpdatedEvent），然后删除任务；全链路无跨源去重。
- 入站路径 1（THINGSBOARD）：设备本体 TelemetryRestController → ingest → enqueueGps；另有两个旁路也汇入同一 ingest：`DeviceHubChannelConsumer.java:174`（MQ 回调，TelemetrySource.THINGSBOARD）和 `TbTelemetryChannel.java:230-242`（轮询拉取，走 ingestWithDedup，TelemetrySource.THINGSBOARD）。TB 侧 reportTime 带毫秒（如 06:10:11.551）。
- 入站路径 2（AGENTIC_PLATFORM）：`AgenticPlatformTelemetrySyncJob.java:218` 调 ingest(deviceId, readings, reportTime, TelemetrySource.AGENTIC_PLATFORM)，reportTime 由平台报文解析（整秒，如 06:10:11.000）；同样 enqueueGps → 另一行 gps_logs。
- 现有去重只管 TB 通道：`TelemetryDedupApplicationService.java:33-34` 注释（设计用语）明确"the AGENTIC_PLATFORM + THINGSBOARD dual-track write is an existing design and must keep producing two rows per frame"——该服务只被 TbTelemetryChannel 调用，只压 TB 自身（tb-rest 与其它 TB 入口的 ±2 s 同核心字段重复）；AP 通道完全不经过它，且注释把"每帧产两行"写成既定设计，意味着跨源去重不是"补漏"而是需要先裁决设计。
- 两源时间戳差异：AP 整秒 vs TB 毫秒（差值 0.08–4.08 s 分布，p50 ≈0.56 s），所以只看 (device_id, recorded_at) 的唯一键永远拦不住 AP 帧。

### T2.3 下游影响评估

- 围栏引擎帧序列：`GpsLogEventConsumer.java:114-170` 的 onMessage 对每条 gps_logs 都跑完整链路（MovementPhysics.assess、静态门证据查询、位置投影、运动日志、围栏告警引擎 onFix）。去重 guard 是"仅丢弃 recordedAt 不晚于 livestock.lastFixAt 的帧"（同方法内：latestProcessedAt 非空且 recordedAt 不晚于 lastFixAt 则 return）——由于 TB 帧（+0.55 s）晚于 AP 帧，两帧都通过 guard，同一位置被评估两次：
  - 围栏引擎在同一位置收到两帧，对接近/越界边沿判定、状态机与告警动作可能重复或提前结算（案发时段与告警工作台可见 FENCE_APPROACH 计数偏多风险）；是否实际触发重复告警需按告警/抑制日志核对，本次只确认链路被双评估（代码路径事实，未落库证明重复告警）。
  - 运动日志（movement log）两条记录、轨迹投影服务两次写入，报表/轨迹查询出现近重复点（相同坐标、相差 <1 s），前端轨迹与里程统计可能双计。
- 质量统计：device_telemetry_logs 也是双源写入（379 近 48 h 250 行，其中含 86 对近重复、有效间隔 161 个），质量重算把双源重复帧计入 rest 帧与桶样本，抬高 sample_count，可能影响置信度/窗口资格（本次未观察到已导致分层翻转，但统计基数被污染）。
- 轨迹/报表查询：以 recorded_at 时间段查询会返回成对点；对"最新位置"影响小（取 max），对里程/速度类聚合影响显著。
- 设备 379 对 AP 整秒帧的依赖：AP 帧早 0.5 s 到达，使 lastFixAt 先被 AP 帧推进，之后 TB 帧仍被接受——两者互为因果，单纯改 guard 不能去重。

---

## T3 web 地图零牲畜标记——根因定位（0fba38 汇总页）

### T3.1 对主会话最佳假设的验证结论：被反驳

主会话假设"signal store 持有 positions 但 livestock signals 集合为空，前端门控逐条因 signal 查空被跳过"——**不成立**。本地用 dev 前端构建 + test 库数据（web 直连 test 后端）做 Playwright 复放（脚本 repro_ranch.py、repro_ranch2.py、repro_t3_bbox.py，输出 t3-repro-semantics-and-zoom.out、t3-repro-marker-bboxes.out，截图 t3-ranch-default-view.png、t3-ranch-zoomout-markers-visible.png）：

1）打开牧场概览页并等地图加载后，flt-semantics 语义树中**已包含** 6 个牲畜码节点（胡-fb9fb、木子-b98e、木子-64f9、固fb992、胡-fba38、固26572），节点矩形均为 32×32，说明前端门控通过、LivestockMapMarker 正常渲染进树：`ranch_page.dart:479-486` 的 MarkerLayer 分支实际走的是 signalPositions 遍历 + signalByLivestock 查空跳过（而不是 overview.livestockMarkers 兜底分支），且每个都能查到对应 signal。
2）t3-map-api-ranch.json 的实请求响应：cursor=69757:179802:128，livestockSignals 8 条，全部 8 头有坐标/时效；cursor 增量请求持续返回 304/空增量不代表 store 空（初始快照已含 8 条）。
3）用鼠标缩小地图（wheel -4）后截图，6 个牲畜标记圆点全部出现且位置与围栏内分布一致（t3-ranch-zoomout-markers-visible.png）——渲染链、样式、动画控制器都正常。

### T3.2 真根因：首帧取景 padding 未避让底部弹层

1）代码对照（Mobile/mobile_app/lib/features/pages/ranch_page.dart）：
- 首帧取景 `ranch_page.dart:2577-2620` 的 _centerOnFarmOnce，第 2603 行 `padding: const EdgeInsets.all(48)`——四边等距 48。
- 其余相机入口都避让了底部弹层：围栏自适应 `ranch_page.dart:170` 是 EdgeInsets.fromLTRB(48, 48, 48, _sheetOcclusionHeight(context) + 16)；恢复相机 `ranch_page.dart:2509-2514` 同式；遮挡高度 `ranch_page.dart:620-627`：snap 0→80、snap 1→height×0.40、snap 2→height×0.85，默认 snap=1。
- 也就是：首帧只把围栏几何装进"整个地图 widget（约 y=56–900）"的中心，没有减去底部弹层占的 40%（约 340 px），而围栏中心（含牲畜）恰好落在弹层覆盖区。
2）实测几何（t3-repro-marker-bboxes.py / .out，视口 1440×900）：6 个标记 bbox top=663–740、left=627–663；底部弹层 tab 文本「概览」/「围栏」框 top≈495，概览内容「牧场一切平稳」top≈582，红色「当前告警」行 top≈698，围栏 tile top≈722——弹层约从 y≈460 起覆盖到屏底，6 个标记全在其下（不可见）。两图验证：t3-ranch-default-view.png（零标记）vs t3-ranch-zoomout-markers-visible.png（标记可见）。
3）与下午报告 O1 的对应：pm-01/pm-02 的"地图上零牲畜标记、围栏气泡正常"正是同一遮挡关系（围栏标签在围栏北侧、y 较小而可见；牲畜集中在围栏南缘、y 落入弹层区）。与部署版一致的前提（task 已确认部署版与 master 一致）由此得到解释：不是版本问题。
4）与真机差异的解释（供 QA 真机比对参考）：根因是 web 端首帧取景 padding 未计入弹层高度；若真机有标记，差异来自屏幕高度/弹层占比或触发了围栏页码路径（该路径 padding 已避让），不能反证 web 代码无误。

### T3.3 附带独立小 bug：「全部已定位」空集合误报

判定：**独立 UI 缺陷**，不是 O1 衍生。

- 数据前提：t3-map-api-ranch.json 的 8 头中 3 头 STALE（113 停 12-18 07:44:47Z、48 停 12-18 07:45:06Z、112 停 03:43:39Z，即 12-18 与 03:43 停更），5 头 DELAYED（197–403 s）；freshness 阈值由 `SignalQueryService.java:575-578` 定义：FRESH≤120 s、DELAYED≤600 s、STALE>600 s。
- 前端计算：`ranch_page.dart:368-373` 的 noPositionCodes 只把 signalPositions 中"缺失"或 freshness==missing 的牲畜算作无定位；STALE 不在其列。于是 noPositionCodes 为空（实际 3 头明显停更 >10 天/9 小时）；围栏页 `ranch_fence_tab.dart:175-180` 在 noPositionCodes.isEmpty 时显示 fenceTileLivestockSubOk「全部已定位」（app_zh.arb 键 fenceTileLivestockSubOk）。
- 更严重的一层：当 signal 集合本身为空（首次加载/接口失败/空农场）时，循环遍历空集合也得到空 noPositionCodes，同样显示「全部已定位」——空集合被当成"全部正常"的默认真。下午报告 pm-03 的截图即此现象（与当前 3 头 STALE 的实时状态叠加）。
- 修复点：应把 STALE 纳入"无定位"（或新增 stale 独立文案），并对"signal 集合未加载/为空/牲畜列表为空"增加 guard（见修复方案设计 T3-B）。

---

## T4 附：#16 上行稀疏证据补充（评论草稿）

### T4.1 统计（近 48 h，device_telemetry_logs，UTC 会话 → 北京=UTC+8；SQL/输出见 t4-uplink-intervals-48h.sql / .out；脚本对同 report_time 异源近重复做了去重，379 另记 near_duplicate_pairs）

```
 device_id | gaps | real_gaps | p50_s | p95_s | max_gap_s | near_duplicate_pairs |   last_report_utc
-----------+------+-----------+-------+-------+-----------+----------------------+---------------------
       306 |   26 |        26 | 578.5 | 657.8 |     706.0 |                    0 | 2026-12-28 06:12:47
       328 |   27 |        27 | 598.0 | 686.6 |     719.0 |                    0 | 2026-12-28 06:11:34
       379 |  247 |       161 | 576.2 | 615.0 |    1868.0 |                   86 | 2026-12-28 06:10:11
       511 |   28 |        28 | 579.0 | 712.9 |    1040.9 |                    0 | 2026-12-28 06:09:27
(4 rows)
```

四台 48h 的 device_telemetry_logs 行数与首末时间（补充输出）：

```
 device_id | rows_48h |        first_rt         |         last_rt
-----------+----------+-------------------------+-------------------------
       306 |       27 | 2026-12-28 02:30:26     | 2026-12-28 06:12:47
       328 |       29 | 2026-12-28 02:30:18     | 2026-12-28 06:22:25
       379 |      250 | 2026-12-27 06:12:16     | 2026-12-28 06:20:57
       511 |       30 | 2026-12-28 02:12:15.994 | 2026-12-28 06:20:16.848
(4 rows)
```

最大间隙发生时段（UTC → 北京）：306 12-28 04:12:59→04:24:45 UTC = 12:12:59→12:24:45；328 05:41:26→05:53:25 UTC = 13:41:26→13:53:25；379 12-27 20:13:13→20:44:21 UTC = 12-28 04:13:13→04:44:21（31.1 分钟）；511 02:12:29→02:29:49 UTC = 10:12:29→10:29:49。对照 379 去重后有效 p50 599.1 s、p95 626.0 s。

### T4.2 #16 评论草稿（可直接粘贴；设备标识带 EUI 后 6 位）

> **补充证据（2026-12-28，test 环境，近 48 h）**：按 device_telemetry_logs 统计四台上行间隔（UTC 窗口，括号内为北京时段）：
> - 0fb992（306）：26 个间隔，p50 578.5 s（9.6 min），p95 657.8 s（11.0 min），最大 706.0 s（11.8 min）；48 h 仅 27 行，集中在 12-28 02:30–06:12 UTC。
> - 0fba38（328）：27 个间隔，p50 598.0 s（10.0 min），p95 686.6 s（11.4 min），最大 719.0 s（12.0 min，13:41:26→13:53:25 北京时间）。
> - 0fb9fb（379）：去重后有效间隔 161 个，p50 599.1 s（10.0 min），p95 626.0 s（10.4 min），最大 1868.0 s（31.1 min，12-28 04:13→04:44 北京时间）；另有 86 对双源近重复帧（T2 工单）。
> - 1264f9（511）：28 个间隔，p50 579.0 s（9.7 min），p95 712.9 s（11.9 min），最大 1040.9 s（17.3 min）。
> 结论：当前节拍稳定在约 10 分钟量级（p50），延迟尾部最高 31 分钟，与设计 30 s 节拍差异很大；请硬件侧核查上报周期配置/被服端是否限频。数据来自 test 库只读查询，SQL 可复放（docs/testing/evidence/suspected-bugs-2026-12-28/t4-uplink-intervals-48h.sql）。#168 世界时单已有跟进，本条不涉及媒体时间语义。

---

## 附：本次实际执行的关键命令（节选）

```bash
# T1 质量行与标定会话
ssh agentic@172.22.1.123 'docker exec -i smart-livestock-server-postgres-1 sh -c "psql -U \$POSTGRES_USER -d \$POSTGRES_DB"' < t1-quality-and-sessions.sql
# T1 328 rest 帧 与 合格窗重算
... < t1-328-rest-frames.sql
python3 t1-qualified-windows.py
# T1 告警行 / DEFAULT 清单 / 安装信息
... < t1-328-alerts.sql ; ... < t1-default-devices.sql ; ... < t1-355-installations.sql
# T2 双源计数与邻近对
... < t2-dual-source-and-pairs.sql
# T3 map API 抓包 + Playwright 语义/放大核验（本机，dev web 构建）
python3 repro_ranch2.py ; python3 repro_t3_bbox.py
# T4 48h 上行间隔
... < t4-uplink-intervals-48h.sql
# 结构与环境核对
ssh agentic@172.22.1.123 'docker exec smart-livestock-server-app-1 sh -c "env | grep -i -E \"GPS_QUALITY|ENGINE_USES|WINDOW|STATIC_GATE\" || true"'
```

全部上述 SQL 与输出已原样保存在 docs/testing/evidence/suspected-bugs-2026-12-28/，可由命令直接复放。所有结论与代码行号为只读核验结果，未运行任何修复或写库操作。

---

## 附：verify_claims 核验输出（交付前实跑）

命令：`python3 -I tools/verify_claims.py docs/testing/2026-12-28-suspected-bugs-root-cause.md`（退出码 0）

```
PASS | 低置信                                                      | 正本全值命中: fenceConfidenceLow
PASS | 全部已定位                                                    | 正本全值命中: fenceTileLivestockSubOk
PASS | 围栏                                                       | 正本全值命中: navFence,ranchTabFence,tileFence
PASS | 当前告警                                                     | 正本全值命中: secNeedsAttention
PASS | 概览                                                       | 正本全值命中: navOverview,ranchTabOverview
PASS | 牧场一切平稳                                                   | 正本全值命中: heroTitleCalm
PASS | 置信边缘                                                     | 正本全值命中: fenceConfidenceMarginal
PASS | AgenticPlatformTelemetrySyncJob.java:218                 | smart-livestock-server/src/main/java/com/smartlivestock/iot/application/Agenti
PASS | CalibrationLifecycleAdminService.java:96                 | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/qual
PASS | CalibrationSessionService.java:185                       | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/qual
PASS | DeviceGpsQualityRecomputeScheduler.java:22               | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/qual
PASS | DeviceHubChannelConsumer.java:174                        | smart-livestock-server/src/main/java/com/smartlivestock/iot/infrastructure/mq/
PASS | GpsLogEventConsumer.java:331                             | smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/m
PASS | GpsQualityProperties.java:41                             | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/qual
PASS | QualityLayersService.java:66                             | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/qual
PASS | StaticDriftGate.java:68                                  | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/qual
PASS | ranch_page.dart:170                                      | .claude/worktrees/fix-wizard-geometry-self-intersect/Mobile/mobile_app/lib/fea

== 17 PASS / 0 FAIL ==
```
