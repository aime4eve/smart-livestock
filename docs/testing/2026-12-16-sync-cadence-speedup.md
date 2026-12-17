# 入库同步节奏配置化并提速（30 秒档）——交付记录

- 日期：2026-12-16
- 背景：出栏告警 SLA 路线图（`docs/superpowers/specs/2026-12-16-exit-alert-sla-roadmap.md`）
  §2 延迟预算实测——TB 批量拉取节奏 5 分钟，GPS 入库滞后典型 2–5.5 分钟（最坏 5 分 32 秒，
  `docs/testing/2026-12-16-fb98e-exit-test-analysis.md` §3.4）。本任务只改拉取节奏，
  不改解析与写入路径，是无固件依赖的第一步提速。
- 分支：`feat/sync-cadence-config`（基于 master `a74d41f9`）
- 生产影响：**86/223 默认值保持 300000（现状）**，配置说明已写入三份 env 示例。

## 1. 事实核查（改前实测，2026-12-16）

两个拉取间隔**本就参数化**，无需新增 Java 代码：

| 通道 | 配置键 | env 覆盖 | 代码默认 | 部署实测生效值 |
|---|---|---|---|---|
| Blade（report-record 批量同步） | `agentic-platform.sync.dispatch-interval-ms`（application.yml:161） | `AGENTIC_PLATFORM_SYNC_INTERVAL_MS` | 300000 | test/dev 容器均显式 300000（来源=部署机 `/data/agentic/smart-livestock-server/.env` 与 `.env.dev`） |
| TB（timeseries 轮询） | `smartlivestock.tb.poll-interval-ms`（application.yml:191） | `SMARTLIVESTOCK_TB_POLL_INTERVAL_MS` | 300000 | 全链路未设置 → 走默认 300000 |

- 两个调度都是 `fixedDelay`（间隔从上一轮结束起算）：`TbTelemetryChannel.java:61-75`
  （专用单线程 executor）、`AgenticPlatformSyncDispatcher.java:78`（@Scheduled）。
- "Blade 约 4 分钟"无 repo 内硬编码来源（全仓无 240000），系 5 分钟 fixedDelay 与
  逐设备扫描耗时的观感叠加，或当日 Nacos 覆盖；以本次配置化后的实测为准。
- 部署目录实况（123）：test `.env:21` / dev `.env.dev:23` 各有
  `AGENTIC_PLATFORM_SYNC_INTERVAL_MS=300000`；compose `environment:` 段优先级高于
  env_file，因此本次把 dev/test 覆盖放进 compose（随 deploy.sh 自动生效，不依赖远程手工改 env）。

## 2. 改动清单（无 Java 逻辑改动）

| 文件 | 改动 |
|---|---|
| `docker-compose.dev.yml` / `docker-compose.test.yml` | app 服务 `environment:` 新增 `SMARTLIVESTOCK_TB_POLL_INTERVAL_MS: "30000"`、`AGENTIC_PLATFORM_SYNC_INTERVAL_MS: "30000"`（含"生产勿抄"注释） |
| `src/main/resources/application.yml` | 两键旁补注释（fixedDelay 语义、生产默认、dev/test 覆盖点、上游调用量放大提示）；默认值不动 |
| `.env.example` / `.env.dev.example` | 两键注释示例（覆盖约定：compose environment > env_file > yml 默认） |
| `.env.release.example` | 写明生产两通道保持 300000 默认、未经上游负载评审不得设置 |
| `docker-compose.release.yml`（86/223） | **零改动** → 生产回落 300000 现状 |

## 3. 改前验证（实际执行）

YAML 解析断言（本机无 Docker，按 CI 教训用解析校验替代 compose config）：

```
docker-compose.dev.yml   -> TB=30000 AGENTIC=30000
docker-compose.test.yml  -> TB=30000 AGENTIC=30000
release.yml INTERVAL keys: 无（保持默认 300000）
yml 默认值: agentic.sync.dispatch-interval-ms = ${AGENTIC_PLATFORM_SYNC_INTERVAL_MS:300000}
yml 默认值: smartlivestock.tb.poll-interval-ms = ${SMARTLIVESTOCK_TB_POLL_INTERVAL_MS:300000}
```

部署生效判据（dev/test 部署后执行）：

```bash
docker exec sl-dev-app-1 env | grep -E 'TB_POLL_INTERVAL|SYNC_INTERVAL'
docker exec smart-livestock-server-app-1 env | grep -E 'TB_POLL_INTERVAL|SYNC_INTERVAL'
# 期望两者都是 =30000；启动日志应出现：
#   "[TB] telemetry poll started on a dedicated executor (fixedDelay=30000ms)"
```

## 4. 下游影响评估与观测点

| 影响面 | 评估 | 观测 |
|---|---|---|
| 上游 API 压力 | 300000→30000 = 调用 ×10；dev/test 设备个位数，绝对量极小（TB 每设备每周期 1 次 timeseries；Blade 每设备 lastActive 检查+分页） | `[TB] device X page failed`、`[PlatformSync] report-record fetch failed`、token 刷新 `evicting and retrying` 频率 |
| 拉取周期不够用 | fixedDelay 下若单轮耗时 > 30s 会出现背压 | `[PlatformSync] previous cycle still running ... skipping this cycle`——出现即需回退到 60000 |
| gps_ingestion_tasks | 500ms×100 条/轮的处理能力远超 30s 批量 | `SELECT status,count(*) FROM gps_ingestion_tasks GROUP BY status;` 稳态 PENDING≈0、FAILED=0 |
| RocketMQ 消费（!101 行锁） | 入库突发更密 → 同牲畜行锁（PESSIMISTIC_WRITE）等待上升，属 ed760f67 设计内的串行化保护 | 消费日志无锁超时；`gps-log-updated` 堆积与 `ranch-gps-consumer` 位点（dev 19082 dashboard） |
| 幂等/去重/游标 | 全部不动 | 去重表 `telemetry_ingestion_dedup` 重复率无异常跳升 |

## 5. 验收（部署 test 后 ≥2 小时采集窗）

目标：`gps_logs` 的 `(created_at − recorded_at)` **P95 ≤ 60 秒**；同步无积压；消费无锁超时。

```sql
-- ① 入库滞后分布（P50/P95/最坏），窗口≥2h
SELECT percentile_cont(0.5)  WITHIN GROUP (ORDER BY lag_s) AS p50_s,
       percentile_cont(0.95) WITHIN GROUP (ORDER BY lag_s) AS p95_s,
       max(lag_s) AS worst_s, count(*) AS frames
FROM (
  SELECT EXTRACT(EPOCH FROM (created_at - to_timestamp(recorded_at/1000.0))) AS lag_s
  FROM gps_logs
  WHERE created_at >= :window_start AND created_at <= :window_end
) t;

-- ② outbox 无积压
SELECT status, count(*) FROM gps_ingestion_tasks GROUP BY status;

-- ③ TB 游标持续前移（无冻结）
SELECT device_id, to_timestamp(telemetry_cursor_ms/1000.0) AS cursor_at, last_poll_at, consecutive_failures
FROM tb_device_bindings ORDER BY cursor_at DESC;

-- ④ Blade 游标持续前移
SELECT id, last_telemetry_synced_at FROM devices
WHERE last_telemetry_synced_at IS NOT NULL ORDER BY last_telemetry_synced_at DESC;
```

日志判据（部署后 `docker logs` 窗口内）：

- 不允许出现 `[PlatformSync] previous cycle still running`；
- 无 `skipping stale GPS log` 异常增长、无行锁等待超时；
- `GPS ingestion batch complete: succeeded=N, failed=0` 持续、`failed` 累计=0。

## 6. 实际执行的验证（实测回填，2026-12-17）

- YAML 解析断言：见 §3（全部通过）。
- `./scripts/precheck-ci.sh`：全绿（后端全量 + flutter analyze + 全量 flutter，"可以 push"）。
- 部署生效判据：dev/test 容器 env 双键 =30000；启动日志 `[TB] telemetry poll started
  ... (fixedDelay=30000ms)`；相邻轮实测 30.4 s / 30.2 s。
- 2 小时窗口统计（15:08:21Z → 17:10Z，559 帧）：**P50=14.0 s、P95=29.0 s、最坏 31.4 s**
  （目标 P95 ≤ 60 s，通过）；outbox 0；背压/ERROR/批次失败/锁关键字全 0。
  完整口径与修正说明见 `2026-12-17-sync-cadence-acceptance.md`。
- 窗口纪律：窗内未对 test 做任何部署。
