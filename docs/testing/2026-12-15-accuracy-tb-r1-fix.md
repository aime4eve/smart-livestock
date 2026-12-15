# accuracy 溯源与修复：TB 映射 + 0x63 单位校正

日期：2026-12-15  
议题：#128（TB 未映射）、#129（R1 误丢 Blade accuracy）

## 1. 溯源结论

设备 319（EUI 后 6 位 `0fba3f`）经 Blade 拉取 200 条原始记录：

| 层 | 结果 |
|---|---|
| NS 原始帧 | 200/200 带 0x63 |
| Blade decodeData | 200/200 带 accuracy |
| raw 0x63 vs accuracy | 200 对全部满足 accuracy = raw / 10 |
| 平台 TB parser | 未映射 accuracy（TB 设备会丢，319 不走 TB） |
| 平台 Blade parser | 收到 accuracy，但 R1 规则一律丢弃 |
| gps_logs | 仅 7 条 accuracy，01:38 后全空 |

结论：**NS/Blade 侧有准确精度；TB 路径缺映射；Blade 路径被 R1 过宽规则误丢。**

## 2. 修复

### TB

TbTelemetryFrameParser.mapResultProperties 增加：

- accuracy -> readings.accuracy
- gpsAccuracy -> readings.accuracy

### Blade / hex

0x63 单位确认 0.1m：

- DecodedTrackerFrame 输出 accuracy = accuracyRaw / 10（仅 raw > 0）；
- AgenticPlatformReportData 按 raw/10 校验 Blade 值：
  - Blade accuracy 与 raw/10 一致 -> 保留；
  - 明显不一致（如 raw 290 当 290）-> 丢弃；
  - Blade 未给 -> 用 raw/10 补。

### 文档

- 协议文档：0x63 单位从“待确认”改为 0.1m；
- 培训文档同步。

## 3. 验证

- decoder：raw 515 -> accuracy 51.5；
- Blade accuracy 9.4 + raw 94 -> 保留 9.4；
- Blade accuracy 290 + raw 290 -> 丢弃；
- hex-only raw 94 -> accuracy 9.4；
- TB tracker properties accuracy 9.4 -> readings.accuracy 9.4；
- 相关目标测试通过。

## 4. 影响

- 319 的 accuracy 可恢复为 9.4–57.7m；
- 307 的 raw 515 对应 51.5m，可用于 E 感知阈值；
- 0x63 不再被当作“未知单位”整体丢弃。
