# 交接提示词（粘贴到 Claude Code 使用）

> 下面整段可直接粘贴。方括号处按需改写。

---

你在智慧畜牧项目仓库工作：`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock`。先读根目录 `AGENTS.md` 并严格遵守（中文输出；代码注释英文；**未经我明确批准不得写任何业务代码**，只出设计/方案/工单；原始 GPS 帧永不修改，只能附加标记或派生）。

## 背景（上一轮会话已完成的调研，全部落盘，请先读）

1. `docs/research/static-model-dossier-2026-12-13/对话全程总结.md` —— 从"GPS 漂移治理"到"设备静止判别模型"的完整研究脉络、三次关键纠偏、悬而未决事项。
2. `docs/research/static-model-dossier-2026-12-13/02-model-design/静止判别计算模型设计.md` —— v1 单点距离法为何失败（把设备 90 判成 92% 运动）、v2 窗口中位数法算法定义与参数、在线状态机衔接设计、四字段（accel_magnitude_g / step_number / activity_class / dt_s）计算链路与能力边界、围栏链路现状。
3. `docs/research/static-model-dossier-2026-12-13/03-conclusions/计算结论.md` —— 三台设备验证结果。
4. `docs/superpowers/specs/2026-12-13-gps-drift-governance-design.md` —— GPS 漂移治理总体设计（裁判/运动员分层、L0~L4、P0~P3 分期），尚未裁决。
5. 原始数据与可复现脚本在 `docs/research/static-model-dossier-2026-12-13/01-raw-data/` 与 `02-model-design/`。

## 当前状态

- 目标：**运行时（在线）判断设备是否静止**，不是离线统计报告。
- v2 算法（2h 窗中位点 vs 前 24h 窗中位点，位移 >40m 且持续 ≥20min 记运动）已在三台设备上离线回放验证：90（08aa2，5min/帧）、454（28590，30min/帧，THINGSBOARD，无加速度）、307（fba16，10min/帧，用户确认近 2 天静止）——三台均 0 个运动区间，与用户真值一致，零误报零漏报（在已提供真值范围内）。
- 已知限制：短暂移动后放回（<2h、<40m）不可见；慢速游走 <20m/h 不可见；阈值宜按设备自标定。
- 数据库：test 环境 `ssh 172.22.1.123` → `docker exec -i smart-livestock-server-postgres-1 psql -U postgres -d smart_livestock`，**只读**。设备 454=dev_eui 0095690600028590，90=0095690a00008aa2，307=00956906000fba16。

## 我要你做的事

[在此写明本轮目标，例如：]
评审 v2 算法与在线状态机设计，指出薄弱假设与漏检风险，然后给出 P0 影子运行（只计算、不打业务告警，3 人日）的详细实施计划。计划需包含：状态存储选型（Redis 实时态 + 历史变更表）、每设备自标定方案、与 GpsLogEventConsumer 的接入点、回放评估方案（用上述三台设备 + test 库 RTK 静态检验台 gps_quality_tests 做滤波前后 A/B）、以及 accuracy 未透传（TbTelemetryFrameParser.java:136-168 未映射固件 0x63 字段）与 GpsLogUpdatedEvent 只有五字段这两个前置缺陷的修复建议。

**只出方案，不要写代码，等我批准。**

---

## 使用说明

- 第 4 条（总体设计）若本轮不涉及可删。
- 若要 Claude 先复算再讨论，加一句："先用 02-model-design 下的脚本对 01-raw-data 重跑，确认数字与 03-conclusions 一致后再开始。"
- 若要它接着做编码，必须明确写："批准按计划实施 P0"，否则按 AGENTS.md 它不会动代码。
- 换模型/换会话时上下文会丢，一切以资料包文件为准，不要让它凭记忆复述数字。
