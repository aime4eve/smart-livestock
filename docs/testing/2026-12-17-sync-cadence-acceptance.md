# 入库同步节奏提速（30 秒档）——test 环境 2 小时验收报告

- 日期：2026-12-17（采集窗 2026-12-16 15:08:21Z → 17:10Z，约 2 小时 03 分）
- 对应交付：`docs/testing/2026-12-16-sync-cadence-speedup.md`（MR !104）
- 结论：**验收通过**——P95 = 29.0 s（目标 ≤ 60 s），全判据绿

## 1. 验收数据（test 环境，窗口内 559 帧 GPS）

| 判据 | 基线（提速前） | 窗口实测 | 目标 | 结果 |
|---|---|---|---|---|
| 入库滞后 P50 | 2–5.5 分钟 | **14.0 s** | — | ✅ |
| 入库滞后 P95 | 2–5.5 分钟 | **29.0 s** | ≤ 60 s | ✅ |
| 入库滞后最坏 | 5 分 32 秒 | **31.4 s** | — | ✅ |
| 每设备 P95（8 台活跃设备） | — | 全部 ≤ 30.5 s，无个体劣化 | — | ✅ |
| 拉取轮间隔 | 300 s | 232 轮 / 2h05m ≈ **30.7 s** | 30–60 s | ✅ |
| outbox 积压 | — | `gps_ingestion_tasks` 0 行（PENDING/FAILED 均 0） | PENDING≈0 | ✅ |
| 背压 | — | `[PlatformSync] previous cycle still running` 0 次 | 0 | ✅ |
| 消费异常 | — | ERROR 0、批次 failed 0、锁等待/超时/死锁关键字 0、stale GPS 0 | 0 | ✅ |

口径说明：

1. 滞后 = `gps_logs.created_at − recorded_at`（秒），`created_at` 为无时区列（容器 UTC），会话时区显式置 UTC。
2. "活跃设备游标滞后"原判据（TB 绑定表 `telemetry_cursor_ms`）经查证对本次帧**不适用**：窗口 559 帧 source 100% = `AGENTIC_PLATFORM`（Blade 通道），活跃设备为 blade 绑定；TB 通道的 39 个绑定是其它（静默）设备。Blade 侧游标 `devices.last_telemetry_synced_at` 实测全部在最近数分钟内持续推进，逐设备 `synced N records (ingested=…)` 日志健康。
3. 收益来源：双通道节奏同时 300 s → 30 s；实测帧走 Blade 通道。TB 通道同节奏运行，生产（86/223）默认保持 300 s 不变（release compose 零改动）。
4. 老问题记录：`tb_device_bindings` 存在已删设备的残留绑定（启动 WARN `bound device 28/215 missing locally`），属存量数据卫生，与本提速无关，另行处理。

## 2. 复核方式

窗口中点与结束时各做一轮 SQL + 日志双核对；统计口径与 SQL 全文见对应交付文档 §5（本报告为实测回填）。
