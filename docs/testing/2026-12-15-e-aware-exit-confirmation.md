# E 感知越界确认 · 实施记录

日期：2026-12-15  
议题：#78  
分支：feat/gps-static-evidence（MR !87 之后的新增提交）

## 1. 规则

围栏越界告警从“单帧 signed distance > 0 就报”改为：

```text
新越界 = 内侧帧 → 外侧帧（SAFE/APPROACHING → JUST_LEFT/FAR）
必须同时满足：
1. 越界距离 > max(设备 E, accuracy, 10m)
2. 上一原始 GPS 帧也在栏外（连续 2 帧）
```

- 设备 E 来自 device_gps_quality 的 p95；
- accuracy 来自 GpsLogUpdatedEvent，没给就忽略；
- 10m 是下限，避免 E/accuracy 都为空时 1m 抖动报警；
- 已经在外侧的帧（JUST_LEFT → FAR）不再要求确认，只推进阶段；
- 静止漂移先由 StaticDriftGate 抑制，本规则处理剩下的单帧边界抖动。

## 2. 接入点

- ThreeLevelFenceAlertEngine.advanceFence：区域越界；
- ThreeLevelFenceAlertEngine.applyAggregate：站点边界/ESCAPE 聚合告警；
- GpsLogEventConsumer 在 recordFix 前捕获上一原始帧，连同 accuracy 放进 FenceAlertContext；
- 旧构造器保留：没有 previousRaw 的上下文按旧行为处理，避免测试和旧调用被破坏。

## 3. 验证

新增 3 个引擎测试：

| 场景 | 期望 | 结果 |
|---|---|---|
| 上一原始帧在栏内，当前帧 30m 外 | 不告警 | 通过 |
| 上一原始帧在栏外，当前帧 35m 外 | 告警 JUST_LEFT | 通过 |
| 连续两帧在栏外，但只越界 1.5m | 不告警（低于 10m 下限） | 通过 |

全量目标测试：199 个用例，0 失败，0 错误。

## 4. 当前边界

- ESCAPE 聚合告警也经过确认，站点边界不会因单帧漂移直接 CRITICAL；
- 长间隔 rebaseline 路径保持原行为，不在本次范围；
- accuracy 目前只从事件读取，历史 gps_logs.accuracy 仍可能为空；
- 参数需要 dev SHADOW 观察后再考虑是否调整 10m 下限或连续帧数。

## 5. 下一步

- 部署 dev SHADOW，观察 audit.gps.staticGate / audit.gps.windowMotion / 越界确认日志；
- 回放 307 的单帧漂移与 277/317 的真实移动，确认无误报、无漏报；
- 再评估是否进入 ENFORCE。
