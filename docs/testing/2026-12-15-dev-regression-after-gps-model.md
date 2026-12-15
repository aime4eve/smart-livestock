# dev 回归验证 · GPS 模型与 TRANSPORT 修复后

日期：2026-12-15  
环境：dev https://172.22.1.123:19443  
版本：前端 1.0.1-b919；app 容器创建 2026-12-15 06:34 UTC

## 1. 判活

- 登录 owner：200
- nginx 首页：200
- 容器：app / nginx / postgres / redis / RocketMQ / tileserver 全部 Up
- 前端 bundle 版本串：1.0.1-b919

## 2. 数据流

| 项 | 结果 |
|---|---|
| 最近 telemetry | 2026-12-15 06:59:51 UTC |
| 最近 GPS | 2026-12-15 06:59:51 UTC |
| farm 1 牲畜 | 59 |
| farm 1 活跃绑定 | 59 |
| 概览 marker | 39（仅有定位的牲畜） |
| 近 30 分钟 telemetry | 多设备持续写入 |

## 3. 概览 marker 与最新 GPS 一致性

按 farm 1 的 59 条活跃绑定逐一对比 ranch-overview.livestockMarkers 与 gps-logs/latest：

- 坐标差 > 0.0001° 的：**0 条**
- 结论：dev 地图 marker 与最新 GPS 同源一致。

## 4. 接口 smoke

| 角色 | 接口 | 状态 |
|---|---|---|
| owner | ranch-overview / fences / sites / alerts / gps-logs/latest / devices / gps-quality | 7/7 200 |
| worker | sites / sites/1 | 2/2 200 |
| platform admin | gps-quality/tests / gps-quality/devices | 2/2 200 |

worker 站点读权限为 #124 修复后的预期行为。

## 5. 告警与围栏引擎

- 最近 100 条告警：94 AUTO_RESOLVED、6 ACTIVE；
- 类型：FENCE_APPROACH 68、TEMPERATURE_ABNORMAL 24、OUTLIER 5、DEVICE_OFFLINE 3；
- 近 2 小时新增 3 条；
- 围栏告警仍在正常产生与收敛。

## 6. 日志

- 近 30 分钟 ERROR / Failed to process GPS / undecodable：0；
- audit.gps.staticGate / audit.gps.windowMotion：0 条。

模型日志为 0 的原因：dev 当前为 datagen 数据，accel_magnitude_g 为空，静止门不会产生静息证据；这是数据限制，不是模型异常。真实设备观察以 test 为准。

## 7. 结论

- dev 回归 smoke：**PASS**；
- 登录、前端入口、数据流、地图一致性、owner/worker/admin 关键接口、围栏告警均正常；
- 无接入错误；
- 模型 SHADOW 在 dev 未被 datagen 数据触发，需在 test 真实设备上观察。

## 8. 未覆盖

- 前端可视化逐页走查（本次只做接口与数据一致性 smoke）；
- 模型 SHADOW 的实机触发（dev 无带加速度的真实设备）；
- TRANSPORT 修复的实机复发观察（需要 277 新数据）。
