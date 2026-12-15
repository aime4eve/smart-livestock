# GPS 模型独立复核 · 修复记录

日期：2026-12-15  
来源：`docs/testing/2026-12-15-gps-model-independent-review.md`  
分支：fix/gps-review-findings（基于 origin/master）

## 已修

### R1 HIGH：0x63 原始值被当成米

- 当固件 hex 解出 accuracyRaw 时，丢弃 decodeData 的 accuracy/gpsAccuracy；
- 单位确认前，0x63 帧的 accuracy 一律不进入出箱与 gps_logs；
- 新增用例：decodeData accuracy=290 + hex 0x63=0x0122 → accuracy 不存在，accuracyRaw=290。

### R3 MEDIUM：证据查询异常导致丢帧

- GpsLogEventConsumer 对静止门/窗口证据查询加 try/catch；
- 查询失败按“无证据”处理，记录 warn，定位帧照常推进；
- 新增用例：findMotionEvidence 抛异常，当前帧位置仍更新。

### R2 MEDIUM：转场后 12 小时不抑制（门控侧缓解）

- 窗口放行条件从“短长中位距 <=40m”扩展为“短长中位距 <=40m 或当前帧距短窗中位 <=40m”；
- 动物搬到新位置后静止，当前帧靠近新位置中位，仍可抑制；移动中当前帧偏离中位，不抑制；
- 分类器状态本身在转场后仍会显示 MOVING，完整状态修复留待下一步；门控不再因此失效。

### R5 LOW：hex 的 stepCount 不落 telemetry

- TelemetryIngestionService 写 telemetry 时，stepNumber 为空则用 stepCount 兜底；
- 静止门不会因平台 decodeData 缺 stepNumber 而静默失效。

### R6 LOW：2 秒容差把邻帧当当前帧

- findMotionEvidence 的 reportTime 容差从 2 秒收紧到 1 毫秒；
- 只覆盖 DB/MQ 精度，不再接受 1–2 秒邻帧。

### R10 LOW：静息带两处硬编码

- IoTQueryPortImpl 的 isRestFrame 复用 StaticDriftGate.isRestAcceleration。

### R13 LOW：NaN 进入审计日志

- 距离 NaN 输出 n/a，不再出现 NaNm。

### R4 LOW：测试命名与注释

- lowQualityDeviceWithLargeExcursion 改名为 accurateDeviceWithLargeExcursion；
- StaticDriftGate 注释写明“只在设备自身噪声包络内抑制，更大跳点依赖窗口证据”。

## 未修 / 后置

| 项 | 原因 | 计划 |
|---|---|---|
| R7 尾部 TLV 截断整帧丢弃 | 既有策略，改动会影响解码边界 | 单独立项 |
| R8 decodeData 与 hex 不一致不告警 | 属平台解码器观测问题 | 加 warn 即可，后置 |
| R9 字符串 accuracy 被丢弃 | 低风险 | 可随下个 MR 带上 |
| R11 RECOVERING 遇抑制帧进 TRANSPORT | 状态机来源区分，需设计 | ENFORCE 前处理 |
| R12 高噪声静止 22% UNKNOWN | 分类器状态问题；门控用 shortToLong/currentToShort 已缓解 | 与 R2 状态修复一起 |
| R3 26h 查询无行数上限/source 过滤 | 当前 test 3min 约 520 行，可接受 | 观测 Campaign 前补上限 |

## 验证

- 目标测试 202 个，0 失败，0 错误；
- 新增/调整用例：R1 raw 290、R3 查询异常、R2 relocated-but-stationary、R6 邻帧容差由既有测试覆盖。
