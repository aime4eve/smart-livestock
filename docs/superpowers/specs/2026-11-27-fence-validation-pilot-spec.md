# 围栏预警试商用验证 · 设计规格（issue #28）

| 项 | 值 |
| --- | --- |
| 文档 | `docs/superpowers/specs/2026-11-27-fence-validation-pilot-spec.md` |
| 版本 | v2（2026-11-27，按 note 1941 需求变更 + note 1942 评审修订） |
| 上游 | [issue #28](http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/28) D1–D12 决策 + note 1920 架构草案 + note 1922/1924/1926 高保真 |
| 高保真 | `docs/prototypes/fence-validation-pilot-prototype.html`（8 屏，v2.1 定稿） |
| 状态 | v2 待确认 → 拆 plan |
| 编码前置 | 按 AGENTS.md：Flyway / 鉴权 / shared 改动需用户确认后编码 |

---

## 1. 目标与非目标

### 1.1 目标

在真实牧场里，以**一块指定围栏**为验证场地，跑完一次可审计的围栏预警效果验证：

1. 场地可指定（已有围栏或新建），开验前有就绪检查（几何/面积/围栏独立性硬门禁；设备在线/GPS 精度仅提示，允许强制开验做 POC）；
2. 通过「人工赶出 / 带回 + 一键登记真值」采集受控样本，系统自动把真值与告警配对、算延迟；
3. 受控样本达标后进入 72h 自然观察，人工复核告警真假，算误报；
4. 产出 8 项指标 + 三态结论 + 可导出报告，并支持同一围栏跨会话对比；
5. 全程不把仿真数据混入真实效果（AGENTS.md §2）。

### 1.2 非目标

- 不改 `FenceBreachDetector` 的判定算法（breach/approach/return 逻辑保持现状）；
- 不做多牧场汇总看板（P2）；
- 不做自动赶牛 / 行为识别；
- 不替代 datagen 的研发侧评估（那条链路继续走 `EvaluationService`）。

---

## 2. 术语与真值模型

| 层 | 名称 | 作用 | 谁产生 |
| --- | --- | --- | --- |
| L1 | 受控事件登记 | **真值主源**：人赶牛出栏/带回时点一下 | 操作员 |
| L2 | 告警复核 | 自然观察期逐条判 TRUE/FALSE，用于误报率 | 操作员 |
| L3 | 轨迹复核 | 漏报下钻：看该时段 GPS 轨迹，区分数据缺失 / 算法漏报 / 结构性未告警 | 操作员 + 系统辅助 |

**结构性未告警（STRUCTURAL_MISS）**：牛越出 A 栏后进入 B 栏，`GpsLogEventConsumer` 的 `insideAnyFence` 短路会跳过告警（`GpsLogEventConsumer.java:116-131`）。这属于既定产品行为，不计入算法漏报，但会在报告中单列。

**真值来源限定**：只有 `source='RULE'` 的告警参与配对、归属与全部指标计算；`source='DATAGEN'`（合成数据）与 `source='AI'` 一律排除，并在报告页披露验证期内检测到的合成数据活动（AGENTS.md §2、D6 拍板）。

---

## 3. 用户旅程与页面映射

| 屏 | 页面 | 路由 | 主要组件 |
| --- | --- | --- | --- |
| 1 | 我的 · 入口 | 既有 `/mine` | 新增 `ListTile`（业务管理分组，`mine_page.dart` L52-66 区域） |
| 2 | 会话列表 | `/fence-validation` | 进行中卡 + 历史项 + 新建 |
| 3 | 向导 · 选场地 | `/fence-validation/new?step=site` | 双入口选项 + 地图预览 + 参数预览 |
| 4 | 向导 · 就绪检查 | `/fence-validation/new?step=readiness` | 5 项检查 + 结论条 |
| 5 | 详情 · 过程 | `/fence-validation/:id`（Tab 0） | 阶段条 + 轮次 + 事件流 + 地图 + 吸底操作条 |
| 6 | 详情 · 报告 | `/fence-validation/:id`（Tab 1） | 结论卡 + 8 指标 + 明细表 + 导出 |
| 7 | 报告对比 | `/fence-validation/compare?a=&b=` | 双选卡 + 8 行对比表 |
| 8 | 围栏列表徽标 | 既有 `/ranch` 围栏 Tab | `validationStatus` 徽标（「验证中 · 7/10」+「定位精度 良好」） |

**参数步**（屏 3 与屏 4 之间）：6 个参数沿用默认值可直接下一步，另含「参与牲畜」多选（至少 1 头，默认预填最近 7 天在场地内出现过的牛）；向导用 `PageView` 三步，不单独出屏。

---

## 4. 数据模型

### 4.1 `fence_validation_sessions`

```sql
CREATE TABLE fence_validation_sessions (
    id                        BIGSERIAL PRIMARY KEY,
    farm_id                   BIGINT       NOT NULL REFERENCES farms(id),
    site_fence_id             BIGINT       NOT NULL REFERENCES fences(id),
    site_source               VARCHAR(20)  NOT NULL CHECK (site_source IN ('EXISTING','NEW')),
    status                    VARCHAR(20)  NOT NULL CHECK (status IN
                              ('DRAFT','READY','RUNNING','NATURAL','COMPLETED','ABORTED')),
    -- 参数（创建时快照，RUNNING 后不可改）
    alert_timeout_seconds     INT          NOT NULL DEFAULT 90,
    min_detect_rate           NUMERIC(5,2) NOT NULL DEFAULT 95.00,
    max_false_alarm_rate      NUMERIC(5,2) NOT NULL DEFAULT 5.00,
    max_false_alarms_per_day  NUMERIC(5,2) NOT NULL DEFAULT 2.00,
    min_controlled_events     INT          NOT NULL DEFAULT 10,
    observation_hours         INT          NOT NULL DEFAULT 72,
    max_latency_seconds       INT          NOT NULL DEFAULT 90,
    -- 参与牲畜名单（创建时确认，至少 1 头；就绪检查、事件登记、配对都以它为准）
    participant_livestock_ids JSONB        NOT NULL DEFAULT '[]'::jsonb,
    -- 就绪检查快照
    readiness_snapshot        JSONB,
    -- 生命周期
    started_at                TIMESTAMPTZ,
    controlled_ended_at       TIMESTAMPTZ,
    natural_started_at        TIMESTAMPTZ,
    completed_at              TIMESTAMPTZ,
    abort_reason              TEXT,
    conclusion                VARCHAR(24) CHECK (conclusion IN ('PASS','FAIL','INSUFFICIENT_SAMPLE')),
    conclusion_snapshot       JSONB,
    created_by                BIGINT,
    created_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    version                   BIGINT      NOT NULL DEFAULT 0
);

-- 全牧场同时只能有一个进行中会话
CREATE UNIQUE INDEX uq_fvs_active_per_farm
    ON fence_validation_sessions (farm_id)
    WHERE status IN ('RUNNING','NATURAL');

CREATE INDEX idx_fvs_farm_created ON fence_validation_sessions (farm_id, created_at DESC);
CREATE INDEX idx_fvs_site_fence   ON fence_validation_sessions (site_fence_id);
```

### 4.2 `fence_validation_events`

```sql
CREATE TABLE fence_validation_events (
    id                    BIGSERIAL PRIMARY KEY,
    session_id            BIGINT      NOT NULL REFERENCES fence_validation_sessions(id) ON DELETE CASCADE,
    livestock_id          BIGINT      NOT NULL REFERENCES livestock(id),
    kind                  VARCHAR(10) NOT NULL CHECK (kind IN ('EXIT','RETURN')),
    occurred_at           TIMESTAMPTZ NOT NULL,          -- T0，真值时点
    window_end_at         TIMESTAMPTZ NOT NULL,          -- occurred_at + alert_timeout_seconds
    expected_alert_type   VARCHAR(40),                    -- EXIT→FENCE_BREACH；RETURN→NULL
    expected_fence_id     BIGINT,                        -- 快照，防止围栏删除后失真
    outcome               VARCHAR(10) NOT NULL DEFAULT 'PENDING'
                          CHECK (outcome IN ('PENDING','HIT','MISS','VOID')),  -- VOID=误登记作废，不进任何指标分母
    void_reason           TEXT,
    matched_alert_id      BIGINT,
    matched_at            TIMESTAMPTZ,
    latency_seconds       INT,
    l3_verdict            VARCHAR(20) CHECK (l3_verdict IN
                          ('NONE','DATA_GAP','ALGORITHM','STRUCTURAL_MISS')),
    l3_note               TEXT,
    created_by            BIGINT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_fve_session  ON fence_validation_events (session_id, occurred_at);
CREATE INDEX idx_fve_livestock ON fence_validation_events (session_id, livestock_id, occurred_at);
CREATE INDEX idx_fve_pending  ON fence_validation_events (window_end_at) WHERE outcome = 'PENDING';
CREATE UNIQUE INDEX uq_fve_matched_alert ON fence_validation_events (matched_alert_id)
    WHERE matched_alert_id IS NOT NULL;
```

### 4.3 `fence_validation_alert_reviews`

```sql
CREATE TABLE fence_validation_alert_reviews (
    id           BIGSERIAL PRIMARY KEY,
    session_id   BIGINT      NOT NULL REFERENCES fence_validation_sessions(id) ON DELETE CASCADE,
    alert_id     BIGINT      NOT NULL,
    verdict      VARCHAR(10) NOT NULL CHECK (verdict IN ('TRUE','FALSE','UNSURE')),
    note         TEXT,
    reviewed_by  BIGINT,
    reviewed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (session_id, alert_id)
);
```

### 4.4 `alerts` 变更

```sql
ALTER TABLE alerts
    ADD COLUMN validation_session_id BIGINT REFERENCES fence_validation_sessions(id) ON DELETE SET NULL;
CREATE INDEX idx_alerts_validation_session
    ON alerts (validation_session_id) WHERE validation_session_id IS NOT NULL;
```

### 4.5 Flyway 迁移

- 文件：`V20261127100000__fence_validation_pilot.sql`（当前最新 `V20261124100000`）
- 只新增表/列/索引，不改既有列；`alerts` 加列允许 NULL，回滚只需 `DROP COLUMN`（写进回滚说明）
- **编码前置**：按 AGENTS.md §0，迁移需用户确认

---

## 5. API 契约

### 5.1 通用

- 前缀 `/api/v1/farms/{farmId}/fence-validation`
- 鉴权：复用 `FenceController` 的 `verifyFarmOwnership(farmId)` 模式（`TenantContext` + `IdentityQueryPort`），写操作 `@PreAuthorize("hasAnyRole('OWNER','B2B_ADMIN','WORKER')")`；参数调整/中止仅 OWNER/B2B_ADMIN
- 响应：`ApiResponse<T>`（`{code, message, data}`）
- 时间：ISO-8601 带偏移（`OffsetDateTime`）；与 `alerts.created_at`（无时区 `TIMESTAMP`）比较时一律归一为 UTC `Instant`，避免会话时区换算导致窗口错位
- 告警口径：**只处理 `source='RULE'`** 的 `FENCE_BREACH` / `FENCE_APPROACH`；`DATAGEN` / `AI` 来源不参与配对、归属与指标

### 5.2 端点清单

| # | 方法 | 路径 | 说明 |
| --- | --- | --- | --- |
| 1 | GET | `/sessions` | 会话列表（`status`、`page`、`pageSize`） |
| 2 | POST | `/sessions` | 创建（DRAFT） |
| 3 | GET | `/sessions/{id}` | 详情（参数、快照、计数、时间线） |
| 4 | PATCH | `/sessions/{id}` | 改参数（仅 DRAFT/READY） |
| 5 | POST | `/sessions/{id}/readiness-check` | 执行就绪检查 |
| 6 | POST | `/sessions/{id}/start` | 开始受控（READY→RUNNING） |
| 7 | POST | `/sessions/{id}/events` | 登记 EXIT/RETURN |
| 8 | PATCH | `/sessions/{id}/events/{eventId}/l3` | 漏报下钻结论 |
| 8b | POST | `/sessions/{id}/events/{eventId}/void` | 作废误登记事件（PENDING/MISS 操作员可作废；已 HIT 限 OWNER/B2B_ADMIN，需 reason） |
| 9 | GET | `/sessions/{id}/alerts` | 会话关联告警（含复核状态） |
| 10 | POST | `/sessions/{id}/alert-reviews` | 告警复核 TRUE/FALSE/UNSURE |
| 11 | POST | `/sessions/{id}/enter-natural` | 结束受控（→NATURAL） |
| 12 | POST | `/sessions/{id}/complete` | 结束观察（→COMPLETED，算结论） |
| 13 | POST | `/sessions/{id}/abort` | 中止 |
| 14 | GET | `/sessions/{id}/report` | 报告（指标 + 结论 + 明细分页） |
| 15 | GET | `/sessions/{id}/report.csv` | 导出 CSV（复用 `DataExportApplicationService` 作业模式） |
| 16 | GET | `/active` | 当前活跃会话摘要（围栏页徽标用） |
| 17 | GET | `/sessions/compare?a=&b=` | 两次会话对比 |

### 5.3 关键端点

**POST /sessions**

```json
// request
{ "siteFenceId": 12, "siteSource": "EXISTING",
  "participantLivestockIds": [2101, 2102, 2103],
  "params": { "alertTimeoutSeconds": 90, "minDetectRate": 95, "maxFalseAlarmRate": 5,
              "maxFalseAlarmsPerDay": 2, "minControlledEvents": 10,
              "observationHours": 72, "maxLatencySeconds": 90 } }
// response (data)
{ "id": 41, "status": "DRAFT", "siteFenceId": 12, "siteFenceName": "东区 3 号栏", ... }
```

创建时校验：farm 无活跃会话；fence 属于该 farm 且 `active=true`；`participantLivestockIds` 非空且全部属于该 farm（下游就绪检查与事件登记只认这批牛）。

**POST /sessions/{id}/readiness-check**

```json
// response
{ "passed": false, "blocked": false, "forced": true, "checkedAt": "2026-11-27T14:20:00+08:00",
  "items": [
    { "key": "GEOMETRY", "passed": true, "blocking": true, "value": "通过", "detail": "闭合 6 顶点，无自交" },
    { "key": "AREA", "passed": true, "blocking": true, "value": "3.2 ha", "detail": "门槛 ≥ 2 ha" },
    { "key": "FENCE_INDEPENDENCE", "passed": true, "blocking": true, "value": "68 m", "detail": "与相邻围栏最小间距 ≥ 50 m" },
    { "key": "DEVICE_ONLINE", "passed": false, "blocking": false, "value": "2/3", "detail": "2103 号设备离线 4h12m（仅提示，可强制开验）" },
    { "key": "GPS_ACCURACY", "passed": true, "blocking": false, "value": "CEP 6.8 m", "detail": "近 24h 样本 412 条 ≤ 15 m（仅提示）" }
  ] }
```

- **硬项**（GEOMETRY / AREA / FENCE_INDEPENDENCE）任一失败 → `blocked=true`，保持 DRAFT，`start` 返回 409
- **软项**（DEVICE_ONLINE / GPS_ACCURACY）失败 → `blocked=false`，仍可 READY 并 `start`（note 1941：POC 允许强制开验），结论条显示「设备/定位状态未达标，结果可能偏乐观」，`forced=true` 记入 `readiness_snapshot`
- 报告页与对比页在 `forced=true` 时显示角标「强制开验」

**POST /sessions/{id}/events**

```json
// request
{ "kind": "EXIT", "livestockId": 2101, "occurredAt": "2026-11-27T14:02:31+08:00", "note": "第 7 轮" }
// response
{ "id": 88, "kind": "EXIT", "outcome": "PENDING",
  "occurredAt": "...", "windowEndAt": "2026-11-27T14:04:01+08:00" }
```

校验：会话 RUNNING；`livestockId` 在 `participant_livestock_ids` 内且属于该 farm；`occurredAt` 不得晚于 now+60s。存在未 RETURN 的 EXIT 时仍允许登记新 EXIT（前端只暴露一个按钮，第二个按钮需长按确认并提示「上一轮未登记带回」）——避免现场误操作把流程锁死；误登记用 8b 作废。

**POST /sessions/{id}/events/{eventId}/void**

```json
{ "reason": "误点，牛未出栏" }
```

PENDING/MISS 可由操作员作废；已 HIT 需 OWNER/B2B_ADMIN（避免事后删样本）。作废后 `outcome='VOID'`、`void_reason` 落库、保留 `matched_alert_id`（告警本身不动），**不计入任何指标分母**。

**POST /sessions/{id}/alert-reviews**

```json
{ "alertId": 9001, "verdict": "FALSE", "note": "牛在栏内被误报" }
```

**GET /active**

```json
{ "sessionId": 41, "siteFenceId": 12, "siteFenceName": "东区 3 号栏",
  "status": "RUNNING", "controlledRounds": 7, "minControlledEvents": 10,
  "gpsAccuracyLabel": "良好", "forced": false }
```

无活跃会话时返回 200 + `data: null`（前端按空态渲染，不用 404 分支）。

### 5.4 错误码

| 场景 | code | HTTP |
| --- | --- | --- |
| 已有活跃会话 | `FENCE_VALIDATION_ALREADY_ACTIVE` | 409 |
| 状态不允许该操作 | `FENCE_VALIDATION_ILLEGAL_STATE` | 409 |
| 硬项未通过仍 start | `FENCE_VALIDATION_NOT_READY` | 409 |
| 受控样本不足仍 enter-natural | `FENCE_VALIDATION_INSUFFICIENT_EVENTS` | 409 |
| 场地围栏不存在/不属于该牧场 | `RESOURCE_NOT_FOUND` | 404 |
| 参数越界 | `VALIDATION_ERROR` | 400 |

---

## 6. 领域逻辑

### 6.1 状态机

```
DRAFT ──readiness全过──> READY ──start──> RUNNING ──enter-natural──> NATURAL ──complete──> COMPLETED
  │                        │                 │                          │
  └────────abort───────────┴─────────────────┴──────────────────────────┴──> ABORTED
```

- `DRAFT`：可改场地/参数/参与牲畜；`READY`：可改参数（PATCH 后自动回 DRAFT，必须重跑检查才能再 start）；`RUNNING`/`NATURAL`：参数与参与名单冻结
- `READY` 判据：无硬项失败（软项失败不影响 READY，见 6.2）
- `RUNNING → NATURAL` 前置：有效 EXIT（HIT+MISS，不含 STRUCTURAL_MISS/VOID）≥ `min_controlled_events`；切换前对全部 PENDING 事件强制跑一次超时判定（避免最后一个 EXIT 永久悬挂）
- `NATURAL → COMPLETED` 前置：`now() ≥ natural_started_at + observation_hours`（未到期返回错误码，前端置灰）
- `ABORTED` 保留已采数据，报告标记「已中止，不作结论」

### 6.2 就绪检查规则

| key | 规则 | 数据来源 | 阻断 |
| --- | --- | --- | --- |
| GEOMETRY | `vertices ≥ 3` 且闭合、无自交、面积 > 0；地图坐标系为 WGS-84（tileserver 未降级 GCJ-02） | `Fence` + JTS `Polygon.isValid()` + 地图源配置 | 硬 |
| AREA | `areaHectares ≥ 2` | `FenceAreaCalculator` | 硬 |
| FENCE_INDEPENDENCE | 与同 farm 其它 `active` 围栏最小间距 ≥ `max(50, bufferDistance*1.5)` m，且多边形不相交 | JTS `distance()` / `intersects()` | 硬 |
| DEVICE_ONLINE | `participant_livestock_ids` 绑定设备 `status='ACTIVE'` 且（`runtime_status='online'` 或 `last_online_at ≥ now()-10min`），要求全部在线 | `devices.status` / `devices.runtime_status` / `devices.last_online_at`（`DeviceStatus`：INVENTORY/ACTIVE/DECOMMISSIONED，**无 OFFLINE**，运行态看 `runtime_status`） | 软（note 1941） |
| GPS_ACCURACY | `participant_livestock_ids` 绑定设备近 24h `gps_logs.accuracy` 中位数 ≤ 15 m，样本 ≥ 30 | `gps_logs.accuracy` + `idx_gps_logs_device_time` | 软（note 1941） |

结果写入 `readiness_snapshot`（JSONB，含每项 value/detail/blocking/checkedAt 与总体 forced），供报告引用；`GET /active` 的 `gpsAccuracyLabel` 由 GPS_ACCURACY 项派生（≤15 m 良好 / ≤30 m 一般 / 其它 差）。

### 6.3 事件登记与配对

配对入口：监听 `AlertCreatedEvent(Long farmId, Long alertId)`（`com.smartlivestock.ranch.application.signal`，`record` 仅两字段——**必须按 alertId 重新加载 Alert**）。沿用现有信号监听的事务后（AFTER_COMMIT）模式。

```
onAlertCreated(farmId, alertId):        // @TransactionalEventListener(AFTER_COMMIT, fallbackExecution=true)
  alert = load(alertId)                   // 事件只有 farmId/alertId 两字段，必须重载
  if alert.source != 'RULE': return       // DATAGEN/AI 一律排除（AGENTS.md §2）
  if alert.type not in (FENCE_BREACH, FENCE_APPROACH): return

  session = findActive(farmId)            // RUNNING 或 NATURAL
  if session == null or alert.fenceId != session.siteFenceId: return
  if alert.livestockId not in session.participant_livestock_ids: return

  tx(REQUIRES_NEW):                       // AFTER_COMMIT 里写库必须自开事务，否则静默丢失
    alert.validationSessionId = session.id
    if session.status == NATURAL: return  // 观察期只归属，人工复核

    // 同窗口已被命中的后续告警 = 重复告警，不配对、不算误报
    if exists(HIT where livestock=alert.livestockId and occurred<=alert.createdAt<=windowEnd): return

    ev = findPendingExit(session.id, alert.livestockId, alert.createdAt)  // 牲畜一致 + 时间窗内
    if ev == null: return                 // 自发性告警 → 受控误报候选

    // 条件更新防「两告警抢一事件」
    updated = UPDATE fence_validation_events
              SET outcome='HIT', matched_alert_id=?, matched_at=?, latency_seconds=?
              WHERE id=? AND outcome='PENDING'
    if updated == 0: return               // 已被另一条告警抢走
```

- **同窗口 BREACH 优先**：一个 EXIT 窗口内先到 APPROACH 再到 BREACH 时，APPROACH 命中后 BREACH 视为重复告警（挂到已命中事件、不新配），不重复扣误报。
- **类型正确率**：配对不按 type 过滤，命中后比对 `expected_alert_type`，一致才计正确。
- **唯一索引** `uq_fve_matched_alert` 防「一告警配两事件」；并发「两告警抢一事件」由条件更新兜住。
- RETURN 事件不参与配对；「恢复确认率」在 `complete` 时按 `livestock_id` 找到该牛在该 RETURN 窗口内的 BREACH 告警，`resolved_at` 非空即确认。

### 6.4 超时扫描

`@Scheduled(fixedDelay = 30_000)`：

```sql
-- 找出过期仍未命中的 EXIT
SELECT e.* FROM fence_validation_events e
JOIN fence_validation_sessions s ON s.id = e.session_id
WHERE e.outcome = 'PENDING' AND e.window_end_at < now() AND s.status = 'RUNNING'
```

逐条：先做结构性判定（6.5），再落 `outcome='MISS'`（`l3_verdict` 已由判定给出）。`enter-natural` / `abort` 前对 PENDING 强制跑一遍本判定，避免最后一个 EXIT 永久悬挂。

### 6.5 结构性未报判定

MISS 前查：该事件的 `livestock_id` 在 `[occurred_at, window_end_at]` 内是否有 `gps_logs` 点落在**其它 active 围栏**内（`fences.status='ACTIVE'`）。

- 命中 → `l3_verdict='STRUCTURAL_MISS'`，`outcome='MISS'`，不计入算法漏报分母，报告单列
- 未命中 → `l3_verdict='NONE'`（待人工复核可改为 `DATA_GAP`/`ALGORITHM`）

### 6.6 自然观察与误报复核

- NATURAL 期间 `source='RULE'` 的 FENCE_* 告警自动归属（`validation_session_id`），进入待复核列表；DATAGEN/AI 不归属
- 复核 TRUE/FALSE/UNSURE；UNSURE 与 VOID 都不计入误报分母
- 观察期结束（`complete`）时若复核覆盖率（已复核 / 应复核）< 50% → 结论 `INSUFFICIENT_SAMPLE`
- `complete` 时统计验证窗口内被排除的合成数据告警数（`source='DATAGEN'` 且 type ∈ FENCE_*），写入 `conclusion_snapshot.datagenExcluded`；> 0 时报告页显示提示条

---

## 7. 指标与结论

### 7.1 8 项指标

所有指标只统计 `source='RULE'` 的告警与 `outcome != 'VOID'` 的事件。

| 指标 | 公式 | 门槛 |
| --- | --- | --- |
| 检出率 detectRate | `HIT / (HIT + MISS − STRUCTURAL_MISS)`；分母 < 1 不做除法，直接判样本不足 | ≥ `min_detect_rate`(95%) |
| 漏报率 missRate | `1 − detectRate`（STRUCTURAL_MISS 单列，不进分母） | 参考 |
| 受控误报率 falseAlarmRate | `RUNNING 期间 RULE 来源 FENCE_* 告警中「无真值匹配且非同窗口重复」的条数 / 该类告警总数` | ≤ `max_false_alarm_rate`(5%) |
| 自然日均误报 falseAlarmsPerDay | `Σ(review=FALSE) / max(1, ceil(observation_hours/24))` | ≤ `max_false_alarms_per_day`(2.0) |
| P95 延迟 p95Latency | `percentile_cont(0.95)` over HIT.latency_seconds（HIT ≥ 1） | ≤ `max_latency_seconds`(90s) |
| 恢复确认率 recoveryRate | `RETURN 中 window 内该牲畜 BREACH 告警已 resolved 的比例` | ≥ 90% |
| 类型正确率 typeAccuracy | `HIT 中 alert.type == expected_alert_type 的比例`（HIT=0 判样本不足） | ≥ 95% |
| 重复告警率 duplicateRate | `同一 EXIT 窗口内产生 ≥2 条 BREACH 的 EXIT 数 / EXIT 总数` | ≤ 10% |

### 7.2 三态结论

```java
if (effectiveExits < minControlledEvents || effectiveExits < 1) return INSUFFICIENT_SAMPLE;
if (returns < 5) return INSUFFICIENT_SAMPLE;
if (naturalReviewCoverage < 0.5) return INSUFFICIENT_SAMPLE;
if (hits == 0) return INSUFFICIENT_SAMPLE;   // 全漏报也要有样本才判 FAIL

boolean pass = detectRate >= minDetectRate
    && falseAlarmRate <= maxFalseAlarmRate
    && falseAlarmsPerDay <= maxFalseAlarmsPerDay
    && p95Latency <= maxLatencySeconds
    && recoveryRate >= 0.90
    && typeAccuracy >= 0.95
    && duplicateRate <= 0.10;
return pass ? PASS : FAIL;
```

`conclusion_snapshot` 存 8 指标值 + 门槛 + 未达标清单（供报告与对比页复用，避免历史数据被后续改动影响）。

### 7.3 对比

`GET /sessions/compare` 返回两次会话的 `conclusion_snapshot` 逐项差值，并校验 `siteFenceId` 相同（不同场地允许但标注「跨场地对比仅供参考」）；任一会话 `forced=true` 时标注「含强制开验会话，条件不严格可比」。

---

## 8. 前端设计

### 8.1 路由（`Mobile/mobile_app/lib/app/app_route.dart`）

```dart
fenceValidation('/fence-validation', 'fence-validation', '围栏验证'),
fenceValidationDetail('/fence-validation/:sessionId', 'fence-validation-detail', '验证详情'),
fenceValidationCompare('/fence-validation/compare', 'fence-validation-compare', '报告对比'),
```

`app_router.dart` 注册 3 个 `GoRoute`；`/fence-validation/new` 用详情页的向导模式（query `step`）避免第 4 条路由。**静态路由（`/fence-validation/compare`、`/fence-validation/new`）必须声明在 `/fence-validation/:sessionId` 之前**，否则被动态段吞掉。

### 8.2 控制器

- `FenceValidationListController extends FarmScopedAsyncNotifier<List<SessionSummary>>`
- `FenceValidationDetailController extends FarmScopedAsyncNotifier<SessionDetail>`（`family(sessionId)`，若现有基类不支持 family 则用普通 `AsyncNotifierProvider.family` + 手动 `watchActiveFarmId()`）
- 每个 `build()` 开头调用 `watchActiveFarmId()`（AGENTS.md §5）

### 8.3 页面与组件（对照 8 屏）

| 屏 | 文件（建议） | 关键组件 |
| --- | --- | --- |
| 1 | `mine_page.dart`（改） | `ListTile` + 状态徽标；业务管理分组门控扩为含 WORKER（组内 `SubscriptionStatusCard` 仍 owner 门控），WORKER 点击直达进行中会话 |
| 2 | `features/fence_validation/presentation/validation_list_page.dart` | `_LiveSessionCard`、`_HistoryItem`、`_NewSessionButton` |
| 3/4 | `.../validation_wizard_page.dart` | `_SiteOptionCard`、`_SitePreviewMap`、`_ReadinessCheckList`、`_VerdictBar` |
| 5 | `.../validation_detail_page.dart` + `process_tab.dart` | `_StageStrip`、`_RoundCard`、`_EventTile`、`_DockActions`（吸底） |
| 6 | `.../report_tab.dart` | `_ConclusionCard`、`_MetricGrid`、`_PairingTable` |
| 7 | `.../validation_compare_page.dart` | `_PickCard`、`_CompareTable` |
| 8 | `ranch_fence_tab.dart`（改） | 徽标 `验证中 · n/m` + 第二行入口提示 |

### 8.4 令牌与组件规格

直接取 `AppColors` / `AppSpacing`；高保真 `:root` 已一一映射：

| 组件 | 规格 |
| --- | --- |
| 入口 ListTile | 左侧 3px `primary` 条 + `primarySoft` 底；图标 28×28 圆角 8 |
| 进行中卡 | 渐变 `#1C3F25→#2F6B3B→#3E7F4C`，圆角 16，白字，迷你指标 3 列 |
| 阶段条 | 13px 圆点 + 1.5px 连线；done `success`，now 白底 |
| 事件卡 | 左侧 3px 语义色条；HIT 绿 / MISS 红 / RETURN 蓝 |
| 吸底操作条 | 白底 + 上边框 + `shadow-dock`；按钮高 44，主按钮 `primary` |
| 指标卡 | 2 列 × 4 行；值 17sp/800，门槛 8.5sp |
| 对比表 | 4 列：指标 / 上次 / 本次 / 变化；上行绿、下行红 |

### 8.5 i18n 清单（中英同步）

前缀 `fenceValidation*`，约 70 个 key（v2 增：软门禁/强制开验/事件作废/合成数据提示/角色无权限）：标题/入口/状态（6）/阶段（4）/检查项（5）/按钮（8）/指标（8）/结论（3）/提示（10）/错误（6）。逐条在 plan 阶段落 `app_zh.arb` / `app_en.arb`。

---

## 9. 兼容、权限、性能

- **权限矩阵**：

  | 操作 | OWNER | B2B_ADMIN | WORKER | 其他 |
  | --- | --- | --- | --- | --- |
  | 入口可见 | 是 | 是 | 是 | 否 |
  | 创建 / 改参 / 中止会话 | 是 | 是 | 否 | 否 |
  | 就绪检查 / 开始 / 登记事件 / 复核告警 / 进入自然 | 是 | 是 | 是 | 否 |
  | 作废已 HIT 事件 | 是 | 是 | 否 | 否 |
  | 查看报告 / 导出 / 对比 | 是 | 是 | 是 | 否 |
- **不影响既有功能**：`alerts` 加列可空；`FenceDto` 不改，围栏页徽标走 `GET /active`（一次请求拿全 farm 活跃会话）。
- **性能**：`/sessions` 分页 20；报告明细分页 50；`/active` 走部分唯一索引；超时扫描 30s 一轮，单轮最多处理 200 条。
- **数据一致性**：指标全部从事件/复核表现算，不落冗余计数（避免漂移）；`conclusion_snapshot` 仅在 `complete` 时写入。

---

## 10. 验收标准（可执行）

| # | 场景 | 判据 |
| --- | --- | --- |
| A1 | 创建会话 | `POST /sessions` 201，状态 DRAFT；同 farm 再造第二个 → 409 |
| A2 | 就绪检查（软项） | 设备离线时 `passed=false, blocked=false, items[DEVICE_ONLINE].blocking=false`，仍可 READY 并 `start`（200），报告角标「强制开验」 |
| A2b | 就绪检查（硬项） | 围栏自交或与邻栏重叠 → `blocked=true`，保持 DRAFT，`start` 返回 409 |
| A3 | 开始验证 | READY 下 `POST /start` 200；DRAFT 下 → 409 |
| A4 | 事件登记 + 配对 | `POST /events` 后 90s 内产生 BREACH 告警 → 事件 `outcome=HIT`、`latencySeconds` 有值 |
| A5 | 超时判漏 | 登记 EXIT 后不产生告警，90s 后事件变 `MISS`（扫描 ≤ 60s 内落库） |
| A6 | 结构性未报 | 使牛越出后进入邻栏，事件 `l3_verdict=STRUCTURAL_MISS` 且报告单列 |
| A7 | 自然观察 | `enter-natural` 后新告警自动归属会话，`POST /alert-reviews` 后误报率变化 |
| A8 | 结论 | `complete` 返回 `conclusion` + 8 指标，与手工计算一致（±0.01） |
| A9 | 导出 | `GET /report.csv` 200，含 8 指标 + 明细行 |
| A10 | 对比 | 两次会话 `compare` 返回逐项差值，结论变化正确 |
| A11 | 围栏徽标 | 围栏 Tab 显示「验证中 · 7/10」+「定位精度 良好」，点击进详情 |
| A12 | 入口角色矩阵 | OWNER/B2B_ADMIN/WORKER 可见入口；WORKER 点击直达进行中会话且无「新建」按钮；其他角色不可见 |
| A13 | 牧场切换 | 切牧场后列表/详情自动刷新（FarmScoped 校验） |
| A14 | i18n | 中英切换无缺失 key，`flutter analyze` 无未定义引用 |
| A15 | 告警来源隔离 | 验证期运行 datagen 场景：DATAGEN 告警不参与配对/归属/指标，报告显示「已排除 N 条合成数据告警」 |
| A16 | 事件作废 | 误登记 EXIT → `POST /events/{id}/void` 200，`outcome=VOID`，8 项指标分母均不含它 |
| A17 | 并发配对 | 两条告警并发命中同一 EXIT → 仅一条落 `matched_alert_id`，另一条计入重复告警，不重复扣误报 |

---

## 11. 实施拆解与估时

| Task | 内容 | 依赖 | 估时 |
| --- | --- | --- | --- |
| T1 | Flyway 迁移 + 3 实体 + Repository | — | 1 人日 |
| T2 | 会话应用服务（创建/改参/就绪检查硬软门禁/状态迁移/角色矩阵） | T1 | 2 人日 |
| T3 | 事件登记/作废 + `AlertCreatedEvent` 监听配对（来源过滤/并发条件更新/REQUIRES_NEW）+ 超时扫描 + 结构性判定 | T1,T2 | 2 人日 |
| T4 | 指标计算 + 结论 + 报告 + CSV 导出 + 对比 | T3 | 1.5 人日 |
| T5 | 前端列表 + 向导（3 步） | T1 | 2 人日 |
| T6 | 前端详情（过程/报告/吸底）+ 对比 | T5 | 2 人日 |
| T7 | i18n + 视觉保真 + 端到端验证 | T4,T6 | 1 人日 |

合计：后端 6.5 人日 + 前端 4 人日 + 联调 1 人日 ≈ **11.5 人日**。

---

## 12. 风险与未决

| 风险 | 应对 |
| --- | --- |
| `insideAnyFence` 导致结构性未报比例高，稀释检出率 | 已设计 STRUCTURAL_MISS 单列，不混入算法漏报；报告显式提示 |
| 现场操作员忘记登记真值 | 事件流留空 → 告警全部记为「无真值」；报告样本不足三态兜底 |
| GPS 抖动导致边界误报 | 就绪检查 CEP 门槛 + 报告显示场地精度标签 |
| 观察期 72h 无人复核 | `complete` 前检查覆盖率 < 50% → INSUFFICIENT_SAMPLE |
| 历史会话数据被参数改动影响 | `conclusion_snapshot` 冻结当时参数与结果 |
| 强制开验导致结论偏乐观 | `forced=true` 写进会话与报告角标，对比页标注条件不可比；结论仍按门槛判 |
| 合成数据混入真实结论 | 全链路 `source='RULE'` 过滤 + 报告披露排除条数（A15） |

已定（note 1941 / note 1942）：

1. 报告 CSV：**同步**流式下载，加响应超时与行数硬上限（1 万行），超限回退异步作业
2. 会话列表：MVP 不做筛选 Tab
3. 新建围栏：先建围栏再回选；向导跳转前暂存已填参数，返回后恢复

仍需确认：

1. note 1941 的「可强制开验」范围是否就限 DEVICE_ONLINE / GPS_ACCURACY 两项？spec 现按「仅这两项软门禁，其余三项硬阻断」实现
2. 参与牲畜名单：创建时手动选（spec 现写法），还是默认预填「近 7 天在场地内出现过的牛」？
