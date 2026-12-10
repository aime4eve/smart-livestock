# 三级围栏预警与围栏空间层次 · 设计规格（issue #78）

| 项 | 值 |
| --- | --- |
| 文档 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` |
| 版本 | v1.3（2026-12-07，第三轮复核修订：R1–R12，见 §16） |
| 上游 | [issue #78](http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/78) note 3308 决策清单 + note 3323 决策汇总 |
| 评审 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design-review.md`（v1.0 + v1.1 两轮） |
| 关联 | docs/program#10（锚单）；#52（多围栏语义历史）；#28（围栏验证） |
| 状态 | 设计稿 v1.3，已通过第四轮复核（S1–S5 为 low）；不写代码 |
| 编码前置 | 按 AGENTS.md：Flyway / 鉴权 / shared 改动需用户确认后编码 |

---

## 0. 决策追溯

本规格严格按 #78 note 3308 勾选结果执行：

| 编号 | 决策 |
| --- | --- |
| D1 | `D = fence.buffer_distance`（默认 50m），不新增配置 |
| D2 | 小围栏判据 `D ≥ R = 2A/P` |
| D3-0 | 完整的围栏空间定义与层次管理 |
| D3-1 | 双层 + 每个 zone 独立 `alert_on_exit`，不内置分类默认值 |
| D3-2-1 | `livestock.site_id` 显式归属场区 |
| D3-2-2 | 相邻场区 = 转移（WARNING）；远距离场区 = 异常（CRITICAL/待确认） |
| D3-2-3 | 显式配置场区相邻关系（`site_adjacency`） |
| D3-2-4 | 新建 `sites` 表 |
| D3-2-5 | 按包含关系回填；无 boundary 的农场回退并提示 |
| D3-3 | 报告所有包含区域；当前区域按面积最小优先 |
| D4 | 一个 Alert + `phase` 字段 |
| D5-1 | 过渡期窗口级静止判定 |
| D5-1a | 用 `calibrations.json` 量化分类器误差 + 客户确认校准 |
| D5-2 | 新固件到位后：自报 accuracy 为主 |
| D5-3 | E 按置信分级参与，D 不变 |
| D5-6 | 告警复核 + 静止确认反馈 |
| D6 | 两档低置信：`E≥D` 不可靠；`E≥0.5D` 边缘 |
| D7 | 小围栏二/三级保留，带低置信标记 |
| D8 | 「已经远离」独立告警 |
| D9 | 「接近」进告警列表 |

---

## 1. 目标与非目标

### 1.1 目标

1. **三级围栏预警**：栏内接近（APPROACHING）、刚离开（JUST_LEFT）、已经远离（FAR），按有符号距离逐帧判定。
2. **围栏空间层次**：牧场 → 场区/边界（site/boundary）→ 管理区域（zone），支持多场区、多 boundary、区域间转移。
3. **设备级质量 E**：过渡期用后端活动分类 + 步数 + GPS 散布估计；新固件到位后切自报 accuracy/HDOP/卫星数。
4. **置信标记**：E 参与告警可信度（LOW/MARGINAL/OK），不改变 D、不抑制告警。
5. **客户反馈**：告警对错 + 静止确认，用于验证和优化 E。
6. **可迁移**：现有围栏、告警、牲畜数据可回填；不破坏既有 `FENCE_APPROACH`/`FENCE_BREACH` 消费方。

### 1.2 非目标

- 不按设备上报频率（1 分钟 / 30 分钟）分级。
- 不做跨帧确认（收到一条判一条）。
- 不因 E 而加宽带或抑制告警（D5-3-A）。
- 不做新的行为识别/轨迹平滑算法（只做告警判定与质量标记）。
- 不把新固件字段作为本议题前置条件（D5-4 只阻塞"切换自报 accuracy"）。

---

## 2. 术语

| 术语 | 定义 |
| --- | --- |
| `s` | GPS 点到围栏边界的有符号距离（栏内为负、栏外为正，`s=0` 归入栏内） |
| `D` | 预警带宽 = `fence.buffer_distance`（默认 50m） |
| `R` | 围栏特征半径 = `2A/P`（A=面积，P=周长） |
| `E_d` | 设备 d 的经验定位误差（米），由 `DeviceQualityProvider` 提供；判定取 p95 |
| Site | 场区/地块，安全范围，对应一个 `boundary` 围栏 |
| Zone | 场区内的管理区域，对应 `sub` 围栏 |
| Home site | 牲畜所属场区（`livestock.site_id`） |
| Phase | 三级告警阶段：APPROACHING / JUST_LEFT / FAR |
| Association | 牲畜与某围栏已建立关联（首帧在内/接近，或存在 ACTIVE FENCE_* 告警） |

---

## 3. 领域模型与数据模型

### 3.1 关系

```
Farm
 ├─ Site (1..N)
 │   ├─ Boundary fence (0..1 active)
 │   └─ Zone fence (0..N)
 ├─ SiteAdjacency (0..N, 显式相邻关系)
 └─ Livestock (1..N) ── home site (0..1)
```

### 3.2 表结构

#### `sites`（新）

```sql
CREATE TABLE sites (
  id          BIGSERIAL PRIMARY KEY,
  farm_id     BIGINT NOT NULL REFERENCES farms(id),
  name        VARCHAR(100) NOT NULL,
  status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_at  TIMESTAMP NOT NULL DEFAULT now(),
  updated_at  TIMESTAMP NOT NULL DEFAULT now(),
  CONSTRAINT chk_sites_status CHECK (status IN ('ACTIVE','DISABLED'))
);
CREATE INDEX idx_sites_farm ON sites(farm_id, status);
CREATE UNIQUE INDEX uq_sites_farm_name ON sites(farm_id, name) WHERE status='ACTIVE';
-- 复合外键锚点（N6）
CREATE UNIQUE INDEX uq_sites_id_farm ON sites(id, farm_id);
```

#### `fences`（改，N6）

```sql
ALTER TABLE fences ADD COLUMN site_id BIGINT;
ALTER TABLE fences ADD COLUMN alert_on_exit BOOLEAN NOT NULL DEFAULT false;
-- 回填完成后：
ALTER TABLE fences
  ADD CONSTRAINT fk_fences_site_farm FOREIGN KEY (site_id, farm_id) REFERENCES sites(id, farm_id);
ALTER TABLE fences ADD CONSTRAINT chk_fences_site_not_null CHECK (site_id IS NOT NULL);
CREATE INDEX idx_fences_site ON fences(site_id);
-- 每个 site 最多 1 个 active boundary（回填后 site_id 已 NOT NULL）
CREATE UNIQUE INDEX uq_fences_site_boundary
  ON fences(site_id) WHERE fence_type='boundary' AND status='ACTIVE';
```

- `fence_type` 继续使用 `sub` / `boundary`。
- `boundary`：该 site 的安全范围；`site_id` 必填。
- `sub`：该 site 的管理区域；`site_id` 必填；`alert_on_exit` 由用户配置，默认 false。
- `buffer_distance` 继续作为 D；`buffer_polygon` 继续用于地图渲染。
- DDL 顺序见 §3.4。

#### `livestock`（改，N6）

```sql
ALTER TABLE livestock ADD COLUMN site_id BIGINT;
ALTER TABLE livestock
  ADD CONSTRAINT fk_livestock_site_farm FOREIGN KEY (site_id, farm_id) REFERENCES sites(id, farm_id);
CREATE INDEX idx_livestock_site ON livestock(site_id);
```

- `site_id` 为 home site；可空（未分配）。

#### `farms`（改，N8）

```sql
ALTER TABLE farms ADD COLUMN alert_mode VARCHAR(20) NOT NULL DEFAULT 'LEGACY';
ALTER TABLE farms ADD CONSTRAINT chk_farms_alert_mode
  CHECK (alert_mode IN ('LEGACY','THREE_LEVEL'));
```

#### `site_adjacency`（新，N6 已含同 farm 约束）

```sql
CREATE TABLE site_adjacency (
  id         BIGSERIAL PRIMARY KEY,
  farm_id    BIGINT NOT NULL REFERENCES farms(id),
  site_a_id  BIGINT NOT NULL,
  site_b_id  BIGINT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT now(),
  CHECK (site_a_id < site_b_id),
  UNIQUE (site_a_id, site_b_id),
  FOREIGN KEY (site_a_id, farm_id) REFERENCES sites(id, farm_id),
  FOREIGN KEY (site_b_id, farm_id) REFERENCES sites(id, farm_id)
);
CREATE INDEX idx_site_adj_farm ON site_adjacency(farm_id);
```

- 无向关系，规范化为 `site_a_id < site_b_id`。
- 复合外键保证两个 site 同属一个 farm；应用层仍校验 site 为 ACTIVE。

#### `alerts`（改，含 N13 唯一约束）

```sql
ALTER TABLE alerts ADD COLUMN phase VARCHAR(20);
ALTER TABLE alerts ADD COLUMN confidence VARCHAR(10);
ALTER TABLE alerts ADD COLUMN quality_source VARCHAR(20);
ALTER TABLE alerts ADD COLUMN last_pushed_at TIMESTAMPTZ;  -- 推送合并（P2-T8b）

ALTER TABLE alerts ADD CONSTRAINT chk_alerts_phase
  CHECK (phase IS NULL OR phase IN ('APPROACHING','JUST_LEFT','FAR'));
ALTER TABLE alerts ADD CONSTRAINT chk_alerts_confidence
  CHECK (confidence IS NULL OR confidence IN ('OK','MARGINAL','LOW'));
ALTER TABLE alerts ADD CONSTRAINT chk_alerts_quality_source
  CHECK (quality_source IS NULL OR quality_source IN ('REPORTED','HISTORICAL','DEFAULT'));

-- N13：episode 唯一 ACTIVE；LEGACY（phase NULL）不受约束
CREATE UNIQUE INDEX uq_alerts_active_episode
  ON alerts (livestock_id, fence_id, phase, message_key)
  WHERE status='ACTIVE' AND phase IS NOT NULL;
```

- 新告警映射（type 由 phase 推导）：APPROACHING / JUST_LEFT → `FENCE_APPROACH`；FAR → `FENCE_BREACH`。
- 历史告警迁移**不在 Flyway 全局执行**；只在 farm 切换到 THREE_LEVEL 时按 §9.3 执行。
- **生命周期（M2/N16）**：见 §4.7。

#### `device_gps_quality`（新）

```sql
CREATE TABLE device_gps_quality (
  device_id           BIGINT PRIMARY KEY REFERENCES devices(id),
  e_p50_m             NUMERIC(8,2),
  e_p95_m             NUMERIC(8,2),
  confidence          VARCHAR(20) NOT NULL,
  source              VARCHAR(20) NOT NULL,
  sample_count        INTEGER NOT NULL DEFAULT 0,
  rest_sample_count   INTEGER NOT NULL DEFAULT 0,
  snr_median          NUMERIC(4,1),  -- dB；设备 SNR 一般在 -30..30
  window_start        TIMESTAMPTZ,
  window_end          TIMESTAMPTZ,
  details             JSONB,
  updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT chk_dgq_confidence
    CHECK (confidence IN ('HIGH','MEDIUM','LOW','UNCALIBRATED')),
  CONSTRAINT chk_dgq_source
    CHECK (source IN ('HISTORICAL_REST','REPORTED_ACCURACY','DEFAULT'))
);
```

#### `alert_feedback`（新）

```sql
CREATE TABLE alert_feedback (
  id         BIGSERIAL PRIMARY KEY,
  alert_id   BIGINT NOT NULL REFERENCES alerts(id) ON DELETE CASCADE,
  user_id    BIGINT NOT NULL REFERENCES users(id),
  verdict    VARCHAR(10) NOT NULL,
  note       TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (alert_id, user_id),
  CONSTRAINT chk_alert_feedback_verdict
    CHECK (verdict IN ('TRUE','FALSE','UNSURE'))
);
```

#### `stationary_feedback`（新，M6）

```sql
CREATE TABLE stationary_feedback (
  id           BIGSERIAL PRIMARY KEY,
  device_id    BIGINT NOT NULL REFERENCES devices(id),
  livestock_id BIGINT REFERENCES livestock(id),
  window_start TIMESTAMPTZ NOT NULL,
  window_end   TIMESTAMPTZ NOT NULL,
  user_id      BIGINT NOT NULL REFERENCES users(id),
  verdict      VARCHAR(10) NOT NULL,
  note         TEXT,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (device_id, window_start, window_end, user_id),
  CONSTRAINT chk_stationary_feedback_verdict
    CHECK (verdict IN ('YES','NO','UNSURE'))
);
```

### 3.3 两套置信词汇（M5）

| 字段 | 取值 | 含义 | 使用方 |
| --- | --- | --- | --- |
| `device_gps_quality.confidence` | HIGH / MEDIUM / LOW / UNCALIBRATED | **设备 E 估计本身**的可信度 | 设备质量页、围栏可用性评估 |
| `alerts.confidence` | OK / MARGINAL / LOW | **这条告警**的置信度（E 与 D 的比较） | 告警列表、告警详情 |

API/DTO 用不同字段名（`deviceQualityConfidence` / `alertConfidence`），禁止复用。

### 3.4 迁移 DDL 顺序（N6/N7）

1. 建 `sites`、`uq_sites_id_farm`；
2. `fences.site_id` / `livestock.site_id` 加列（先允许 NULL）；
3. 回填（§9.1）；
4. 加 `fences` 复合外键 + `CHECK (site_id IS NOT NULL)`；
5. 加 `livestock` 复合外键（可空）；
6. 建 `site_adjacency`（依赖 `uq_sites_id_farm`）；
7. 其余新表/列。

### 3.5 与既有质量表的关系（N20）

| 表 | 作用 | 与本设计的关系 |
| --- | --- | --- |
| `gps_quality_flags` | 按设备/规则/日的治理计数 | 作为 E 的质量协变量（如频繁触发的规则） |
| `gateway_distance_profiles` | RSSI 分桶 → 距离分位 | 可作 E 的 RSSI 兜底/诊断，不作为主来源 |
| `device_gps_quality`（新） | 运行时逐设备 E | 主结果表，不合并前两者 |

---

## 4. 告警判定模型

### 4.1 有符号距离（N15）

对每个 active 围栏 f，使用**同一份局部米制 JTS 投影多边形**同时计算 inside 与 dist：

```
poly   = projectLocalMeters(f.vertices)     // 与 FenceValidationReadinessChecker 同一投影
inside = poly.contains(point)
dist   = poly.boundary().distance(point)
s      = inside ? -dist : dist
```

- 不得混用 `Fence.contains`（经纬度 BigDecimal 射线法）与 JTS 距离；边界附近二者会不一致。
- 边界上的点（`s=0`）归入栏内。
- `buffer_polygon` 保留用于地图渲染；判定用本投影，二者以 D 对齐。

### 4.2 三级分类

| 条件 | 状态 | 告警 |
| --- | --- | --- |
| `s ≤ -D` | SAFE | 无 |
| `-D < s ≤ 0` | APPROACHING | 接近围栏（WARNING） |
| `0 < s < D` | JUST_LEFT | 刚离开围栏（WARNING） |
| `s ≥ D` | FAR | 已经远离围栏（CRITICAL） |

- **Zone 例外（S2）**：zone 的 FAR 是 `FENCE_APPROACH` / WARNING（§4.5.1），不按本表 FAR→CRITICAL。

### 4.3 小围栏（N14）

- `R = 2A/P`。
- **`D ≥ R` → 栏内一律 SAFE**（不落 APPROACHING）；APPROACHING 不生成；JUST_LEFT / FAR 保留，带低置信标记（D7）。
- **次级判据**：对多边形向内 buffer D；若所得面积为 0（整栏都在边界 D 内），也按小围栏处理。D2 不变。
- `D < R` 且内 buffer 面积 > 0 → 三级正常。
- UI 提示 i18n 见 §10.5。

### 4.4 逐围栏状态机

每个 active 围栏 f 独立维护 `SAFE / APPROACHING / JUST_LEFT / FAR`。**完整转换矩阵（B1）**：

| from \ to | SAFE | APPROACHING | JUST_LEFT | FAR |
| --- | --- | --- | --- | --- |
| **SAFE** | — | 创建 APPROACHING | **创建 JUST_LEFT** | **创建 FAR** |
| **APPROACHING** | 恢复 APPROACHING | — | 恢复 APPROACHING，创建 JUST_LEFT | **恢复 APPROACHING，创建 FAR** |
| **JUST_LEFT** | 恢复 JUST_LEFT | 恢复 JUST_LEFT，创建 APPROACHING | — | 恢复 JUST_LEFT，创建 FAR |
| **FAR** | 恢复 FAR | 恢复 FAR，创建 APPROACHING | **恢复 FAR，创建 JUST_LEFT** | — |

- 加粗项为 v1.1 补齐的 B1 转换。
- **Boundary 例外（H1）**：boundary 按矩阵推进状态，但 JUST_LEFT/FAR **只推进状态、不直接建告警**；告警由 §4.5 的 SITE_TRANSFER / CROSS_SITE_ANOMALY / ESCAPE 产生。boundary 的 APPROACHING 照常发。
- **Zone 例外**：`alert_on_exit=true` 才产生 APPROACHING/JUST_LEFT/FAR 告警；false 只更新状态（N12）。
- 每条 fix 立即推进，不做跨帧确认（入口门控见 §4.8）。
- **退出归因**：只对上一帧已关联（§4.8）且当前帧在外的围栏推进离开状态；未关联的围栏不报。

### 4.5 覆盖、场区转移与告警归并

#### 4.5.1 聚合告警的 phase 来源（N3）

聚合告警的 phase **取自 home boundary 状态机**（由 `s` 决定），不是场景硬编码：

| home boundary 的 s | 聚合 phase | type |
| --- | --- | --- |
| `0 < s < D` | JUST_LEFT | FENCE_APPROACH |
| `s ≥ D` | FAR | FENCE_BREACH |

- `message_key` / severity 由场景决定：
  - SITE_TRANSFER：WARNING，`alert.fence.siteTransfer`；**JUST_LEFT / FAR 两个 phase 都定义**。
  - CROSS_SITE_ANOMALY：CRITICAL，`alert.fence.crossSite`；两个 phase 都定义。
  - ESCAPE：CRITICAL，`alert.fence.escape`；两个 phase 都定义。
- **Zone 告警**：`alert_on_exit=true` 时才产生；type 统一为 `FENCE_APPROACH`（APPROACHING / JUST_LEFT / FAR 三个 phase 都是），severity WARNING；避免 FAR 被前端渲染成红色越栏（R11/N12）。
- phase 推进时按 §4.7 旧行 resolved + 新行新建。
- **前端必须用 severity + phase 渲染**，不能只看 type（§9.4）。

#### 4.5.2 场区归属

| 位置 | 判定 | 级别 |
| --- | --- | --- |
| 在 home site boundary 内 | 安全（再看 zone） | — |
| home site 外，在相邻 site 内 | SITE_TRANSFER | WARNING |
| home site 外，在非相邻 site 内 | CROSS_SITE_ANOMALY | CRITICAL |
| 不在任何 site boundary 内 | ESCAPE | CRITICAL |
| 未分配 site，在任一 boundary 内 | UNASSIGNED_SITE（状态属性，不建告警） | — |
| 未分配 site，在所有 boundary 外 | UNASSIGNED_OUTSIDE（仅当 farm 有 boundary） | WARNING |

- 相邻 = `site_adjacency` 中存在该对 site；未配置按非相邻处理。
- home site 为空 → 按「在任一 boundary 内」回退，标记未分配；不发送 CROSS_SITE_ANOMALY。
- **聚合告警的 `fence_id`（R8）**：home boundary 存在时取 home boundary；不存在时取有符号距离最近的 active boundary（到边界距离，不是质心）。
- **UNASSIGNED_SITE（R8）**：只是牲畜状态属性（UI 展示「未分配场区」），**不产生 Alert 行**，没有 type/phase/message_key。
- **UNASSIGNED_OUTSIDE（N17）**：type `FENCE_BREACH`、phase `FAR`、`fence_id` = 最近 active boundary（到边界距离）、message_key `alert.fence.unassignedOutside`、severity WARNING；**仅在 farm 至少有一个 boundary 时适用**（无 boundary 的 farm 见 §4.5.4）。

#### 4.5.3 Boundary 重叠的归属裁决（L2）

一个 fix 同时在多个 site boundary 内时：

1. home site 的 boundary 包含该 fix → 归属 home site；
2. 否则取包含该 fix 的 site 中**面积最小**者；
3. 面积相同/无法判定 → 取边界有符号距离最近者（`s` 最小）；
4. 记录 `ambiguousSite=true`；UI 可提示「多个场区重叠」。
- site 创建/编辑时 boundary 重叠给出**警告**（不硬阻断，兼容历史数据）。

#### 4.5.4 无 boundary 的降级（N2/R1）

- **home site 没有 active boundary，或 farm 没有任何 active boundary**：§4.5.2 整表（含 UNASSIGNED_SITE / UNASSIGNED_OUTSIDE）不适用；只跑 zone 三级（按 `alert_on_exit`）；UI 提示「未配置安全边界」；**不产生 ESCAPE、UNASSIGNED_OUTSIDE 或任何聚合告警**。
- **无 boundary 的 farm**：迁移时牲畜直接归默认 site（§9.1），运行时不会因未归属触发 UNASSIGNED_OUTSIDE。
- **迁移兜底 site 无 boundary（S4）**：有 boundary 的 farm 中，牲畜迁移时无法定位会归兜底 site；兜底 site 无 boundary，按本节永久 zone-only，直到人工改派到有 boundary 的 site。
- 本节统一替代 v1.1/v1.2 的回退描述。

#### 4.5.5 逐 fix 评估的围栏集合（L5）

1. home site 的 boundary（若有）；
2. home site 的所有 active zone；
3. 其他 site 的 active boundary（仅用于跨场区判定，不评估其 zone）。

未分配 site：评估所有 active site boundary + 包含该 fix 的 site 的 zone（面积最小优先）。

- 几何按 farm 缓存；site/fence 变更失效。
- 复杂度上界：`O(#sites + #zones(home))`。

### 4.6 E 与置信（N11）

- **E 取 `e_p95_m`**；`e_p50_m` 仅展示。
- **判定顺序**：
  0. 无估计（UNCALIBRATED）→ LOW
  1. `E ≥ D` → LOW
  2. 否则 `E ≥ 0.5D` → MARGINAL
  3. 否则 → OK
- **无估计（R6）**：`device_gps_quality.confidence=UNCALIBRATED`，`alerts.confidence=LOW`（判定第 0 步）；默认 E=30m（note 3308）仅作展示/兜底，`source=DEFAULT`，**不改变 UNCALIBRATED**；不得把默认 30m 代入 `E≥0.5D` 判成 MARGINAL。
- `device_gps_quality.confidence` 分级：
  - HIGH：`sample_count ≥ 100` 且 `rest_sample_count ≥ 30`；
  - MEDIUM：`sample_count ≥ 50` 且 `rest_sample_count ≥ 15`；
  - LOW：`sample_count > 0` 且低于 MEDIUM；
  - UNCALIBRATED：无样本。
- **告警置信上限**：device=LOW → alert 最高 MARGINAL；device=UNCALIBRATED → alert=LOW。
- **source 映射**：`REPORTED_ACCURACY→REPORTED`、`HISTORICAL_REST→HISTORICAL`、`DEFAULT→DEFAULT`。
- D 不变、告警不抑制（D5-3-A）；置信写入 `alerts.confidence` / `quality_source`。
- 小围栏：APPROACHING 不生成；JUST_LEFT/FAR 带 LOW/MARGINAL（D7）。

### 4.7 告警生命周期（M2/N16）

- **episode 键**：`(livestock_id, fence_id, phase, message_key)`。
- **同一键同一时刻只允许一条 ACTIVE**（N13 库级唯一索引兜底）；并发冲突捕获唯一键冲突后跳过。
- **状态推进**：
  - 进入新 phase：恢复旧 phase 的 ACTIVE 行（`status=AUTO_RESOLVED`、`resolved_at=now`），**新建**新 phase 行。
  - **同 phase、不同 message_key**（如 CROSS_SITE_ANOMALY → ESCAPE）：同样旧行 resolved、新行新建（N16）。
  - 回到 SAFE：恢复当前 phase 的 ACTIVE 行；不新建。
  - 重新进入同一 phase（如 JUST_LEFT → SAFE → JUST_LEFT）：旧行已 resolved，新建新行。
- **不做 reopen**：不清空已 resolved 行的 `resolved_at`。

### 4.8 引擎入口、MovementState 门控与重基线（N1）

新引擎不绕过既有运动可信度门，而是在其上增加逐围栏状态：

- 入口继续读 `MovementPhysics.assess` 与 `MovementState`；`trusted` / `continuous` / `NORMAL→NORMAL` 判定不变。
- **`onFix(ctx)`**：仅在 `evaluatesAlerts(from, to, continuous)` 为 true 时推进逐围栏状态、创建/恢复告警。
- **`onRebaseline(ctx)`**：`continuous=false`（首帧或间隔 >12h）时调用；不按旧状态推进，直接把已关联围栏的状态设为当前几何状态，并按下面规则处理告警。
- **不可信 fix（trusted=false，DRIFT/TRANSPORT）**：不推进状态、不创建/恢复告警；只更新 raw last fix（现有逻辑）。

重基线规则：

1. **首帧**（无 previous credible）：只建立关联，不产生 JUST_LEFT/FAR。关联 = 首帧落在栏内/APPROACHING 的围栏 ∪ 该牲畜对该围栏近 **7 天**内任意 FENCE_* 告警（含 DISMISSED/AUTO_RESOLVED）对应的围栏（R2）。
2. **长间隔**（continuous=false，trusted=true）：
   - 当前在栏内：状态设为 SAFE/APPROACHING，恢复该围栏 ACTIVE 的 JUST_LEFT/FAR；
   - 当前在栏外：按 `s` 设为 JUST_LEFT/FAR，并各发**一条**告警；`message_key` 加 `.rebased` 后缀，`message_args` 注明「重基线」；不重复发。
3. **恢复帧**（from=DRIFT/TRANSPORT，to=NORMAL，continuous=true）：走 `onRebaseline(reason=RECOVERY)`；按当前位置重设状态、恢复不再成立的告警，**不产生 `.rebased` 告警**；后续 NORMAL→NORMAL 再按 `onFix` 推进（R3）。
4. **DISMISS**：不视为永久静默；下一条可信 fix 仍按关联规则重新建告警（保留现有行为，R2）。
5. **不可信 fix** 不参与状态推进，避免 GPS 跳变直接造成 ESCAPE。

关联的持久化：一期用无状态推导（§4.9）；重启后若牲畜在栏外且无 ACTIVE 告警，视为未关联、不报——已知限制，写入 §12。

### 4.9 逐围栏状态的持久化与失效（N5）

- 一期采用**无状态推导**：上一状态由 `livestock.last_latitude/longitude/last_position_at`（上一可信位置）对当前围栏几何计算 `s` 得出；不引入内存状态，consumer 重启/MQ 重投安全。
- 关联由首帧落点 + 当前 ACTIVE FENCE_* 告警推导；重启后若无 ACTIVE 告警且当前在栏外，视为未关联（已知限制）。
- **失效事件**：

| 事件 | 处理 |
| --- | --- |
| 围栏几何 / D 变更 | 用当前可信位置重算；不再成立的 ACTIVE 告警 AUTO_RESOLVED（`resolved_type=GEOMETRY_CHANGED`），不新建 |
| home site 变更 | 重基线；旧 site 的 ACTIVE 告警 AUTO_RESOLVED（`resolved_type=SITE_CHANGED`） |
| 围栏停用 | ACTIVE 告警 AUTO_RESOLVED（`resolved_type=FENCE_DISABLED`） |
| 围栏启用 | 按当前位置重基线 |
| site 停用 | 见 §5.2 |

- 失效事件的执行者见 plan P2-T11；`alerts.resolved_type` 为 String，无需新增 CHECK（R12）。

---

## 5. 围栏空间层次管理（D3-0）

> P4 的界面、交互与 API 正本已拆到 `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`（2026-12-09，按两套已评审原型固化）。本节保留领域规则；P4 UI/交互如有冲突，以 P4 规格 + `docs/prototypes/fence-site-hierarchy-prototype.html` + `docs/prototypes/fence-site-hierarchy-interactive.html` 为准。

### 5.1 功能

- **Site 管理**：创建/编辑/停用场区；名称、状态。
- **Boundary**：每个 site 最多 1 个 active boundary；绘制多边形、buffer、面积。
- **Zone**：在 site 下创建/编辑/移动；`alert_on_exit` 开关（默认 false）；名称由用户定义，不内置分类。
- **相邻关系**：配置 site 对；未配置按异常。
- **牲畜归属**：将牲畜分配到 site；支持批量分配/转移。
- **地图分层**：site boundary、zone 分图层渲染；不同颜色/线型。
- **校验**：
  - zone 必须完全落在所属 site 的 boundary 内；
  - site 无 boundary 时提示「未配置安全边界」（§4.5.4 降级）；
  - D2 小围栏提示；
  - site 名称唯一（ACTIVE）；
  - boundary 重叠警告（L2）。

### 5.2 Site 停用/删除的级联（H3/N9）

- **只做软停用**：`PUT /api/v1/sites/{siteId}/status`（L1），`status=DISABLED`。
- 停用时：
  1. 该 site 下所有围栏退出告警评估（引擎按 `sites.status` 过滤），几何与历史保留；
  2. **对该 site 围栏的 ACTIVE FENCE_* 告警执行 AUTO_RESOLVED**（`resolved_type=SITE_DISABLED`），避免永久 ACTIVE（N9）；
  3. `livestock.site_id` 指向该 site 的牲畜置空，UI 提示重新分配；
  4. 涉及该 site 的 `site_adjacency` 行保留但忽略；重新启用后恢复。
- 重新启用：围栏恢复参与；牲畜需重新分配。
- 名称唯一索引只约束 ACTIVE；停用后允许同名新建，UI 提示同名历史场区存在。

### 5.3 页面

| 页面 | 内容 |
| --- | --- |
| 牧场页 · 场区列表 | site 卡片：boundary、zone 数、牲畜数、状态 |
| 场区详情 | 地图（boundary + zones）、zone 列表、牲畜归属 |
| 围栏创建/编辑 | 选择 site、类型 boundary/zone、`alert_on_exit`、几何 |
| 相邻关系 | site 对配置 |
| 设备质量 | E、置信度、样本数、更新时间 |

（UI 高保真原型是否先行，见 §12。）

---

## 6. 设备质量 E（D5）

### 6.1 Provider 抽象（D5-5）

```java
public interface DeviceQualityProvider {
    QualityEstimate estimate(Long deviceId);
}
```

| 实现 | 阶段 | 说明 |
| --- | --- | --- |
| `HistoricalRestQualityProvider` | 过渡期 | 窗口级静止判定 + GPS 散布 |
| `ReportedAccuracyQualityProvider` | 新固件（可选） | 自报 accuracy/HDOP/卫星数聚合 |
| `DefaultQualityProvider` | 兜底 | 默认 30m + LOW |
| `AutoDeviceQualityProvider` | 组合 | **逐设备/逐 fix 选择：自报 → 历史 → 默认**；P6 未交付时自动落到历史/默认 |

告警引擎只注入 `AutoDeviceQualityProvider`；P3 新增 Historical、P6 新增 Reported，引擎代码不变。

### 6.2 过渡期静止判定（D5-1-A）

窗口（建议 2h 或 ≥5 fix）同时满足：

1. 窗口内多数样本 `activity_class='rest'`；
2. `motion_intensity` ≤ 该设备本底阈值（`rest_max_motion`；无标定时默认 **0.15g**，N19）；
3. `step_number` 在窗口内不变；
4. 窗口内 GPS 散布 p95 低于宽松上限（如 100m）。

通过后，窗口内 GPS 点到中位中心的 p95 作为窗口散布；设备 `E_d` = 候选窗口散布的稳健分位（分位参数用内部 RTK 静态测试校准）。数据不足标 `UNCALIBRATED`。

**`livestock.site_id` 回填的「当前可信位置」（M4/N18，可执行口径）**：

1. 取该牲畜 active installation 的 device；
2. 查 `gps_logs` 最近一条 `source != 'MANUAL_IMPORT'` 且坐标有效；优先 7 天内，其次 30 天内；
3. 都没有 → 留空；
4. 落点按 §4.5.3 归属裁决；有 boundary 的 farm 无法判定 → 兜底 site（不留空）；无 boundary 的 farm → 直接归默认 site（R1/R7）。

### 6.3 分类器误差（D5-1a/N19）

- `activity_class`/`motion_intensity` 是后端 `AccelerometerConverter` 计算，不是固件。
- `false_active_rate` 实测 25%–33%；必须窗口级多信号，不得单帧判定。
- `calibrate-device.py` / `calibrations.json` 目前在 **smart-livestock 仓外**（workspace 的 `business-platform/hkt-blade-device-docking/scripts/`），GitLab 仓内不可引用。plan 阶段二选一：把脚本/参数样本 vendored 进 `smart-livestock-server/scripts/`，或使用默认值（`rest_max_motion=0.15g`）并在文档标明来源。**不得在 spec 里引用不可达路径作为唯一依据。**

### 6.4 新固件（D5-2）——可选增强与降级

**P6 是可选增强，不是 P1–P5 的前置条件。** 设备上报 accuracy/HDOP/卫星数缺失时，系统按以下链路自动降级：

1. **选择器**：`smartlivestock.gps-quality.source = AUTO | REPORTED | HISTORICAL | DEFAULT`（默认 `AUTO`）。
2. **AUTO 组合 Provider**（逐设备、逐 fix）：
   - 有设备上报 accuracy → `REPORTED_ACCURACY`；
   - 否则有历史 rest 窗口估计 → `HISTORICAL_REST`；
   - 否则默认 30m → `DEFAULT` + `UNCALIBRATED` / `LOW`。
3. **字段级降级**（P6 部分交付也能用）：
   - accuracy 有 → 直接用；
   - accuracy 无、HDOP 有 → `HDOP × UERE`（系数由内部 RTK 校准），`sourceDetail=HDOP`；
   - 只有卫星数 → 弱信号，回退历史估计。
4. **Schema 兼容**：`gps_logs.accuracy` 已存在且全 NULL；`hdop/satellites` 在 P6 才加，均 nullable。P1–P5 不读取它们，也没有 NOT NULL 或迁移依赖。
5. **引擎不变**：`GpsLogEventConsumer` 只消费 `QualityEstimate`；`alerts.quality_source` 已有 REPORTED/HISTORICAL/DEFAULT 三值，P6 未交付时只出现后两者。
6. **新旧设备混跑**：有上报的设备走自报，老设备走历史/默认；不需要全局切换或数据迁移。
7. **P6 永远不交付**：三级预警、D1–D9、客户反馈、历史/默认置信全部可用；仅缺少「逐 fix 自报精度 / HDOP / 卫星数诊断」。UI 不显示「设备上报精度」，显示「历史估计 / 未标定」。
8. **验收（无 P6）**：所有 accuracy/hdop/satellites 为 NULL 时，Provider 返回 HISTORICAL 或 DEFAULT；告警照常生成；置信标签正确；无 NPE。P2/P3 测试必须覆盖此场景。
9. **P6 交付时**：只新增 `ReportedAccuracyQualityProvider` 和字段接入；不改 D1–D5、不改告警引擎、不改 P1–P5 的验收；通过 `source=AUTO` 自动启用，可回滚到 `HISTORICAL`。
10. **不允许**：把 P6 字段设为 NOT NULL、让 P1–P5 依赖它们、或在 P6 未交付时阻塞上线。

待研发确认（D5-4）：accuracy 语义、HDOP 单位、卫星数口径、DataType 码点、逐 fix/逐包、平台透传、机型范围、raw accel/step 语义。这些只影响 P6 的精度，不影响 P1–P5 的可用性。

### 6.5 质量表关系（N20）

见 §3.5；`gps_quality_flags` 作协变量，`gateway_distance_profiles` 作 RSSI 兜底/诊断。

---

## 7. 客户反馈（D5-6）

- **告警复核**：`POST /alerts/{id}/feedback`，TRUE / FALSE / UNSURE。
- **静止确认**：后端从 §6.2 生成候选窗口，`GET /quality/stationary-candidates` 返回；客户端对候选窗口提交 `POST /quality/stationary-feedback`（YES/NO/UNSURE），按 `(device, window, user)` 幂等（M6）。不接受前端自由填时间窗。
- 用途：验证自报 accuracy / 分类器；修正 E；提升样本覆盖率与置信度。

---

## 8. API 草案与鉴权（N10）

### 8.1 端点

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET/POST | `/api/v1/farms/{farmId}/sites` | 场区列表/创建 |
| PUT | `/api/v1/sites/{siteId}` | 编辑 |
| PUT | `/api/v1/sites/{siteId}/status` | 启用/停用（软操作） |
| GET/POST/DELETE | `/api/v1/farms/{farmId}/site-adjacency` | 相邻关系 |
| PUT | `/api/v1/fences/{fenceId}/site` | 围栏归属场区 |
| PUT | `/api/v1/fences/{fenceId}/alert-on-exit` | 区域离开告警开关 |
| PUT | `/api/v1/livestock/{livestockId}/site` | 牲畜归属场区 |
| GET | `/api/v1/devices/{deviceId}/gps-quality` | 设备质量 |
| GET | `/api/v1/farms/{farmId}/gps-quality` | 场区设备质量列表 |
| GET | `/api/v1/farms/{farmId}/quality/stationary-candidates` | 静止确认候选窗口（限定 farm，R10） |
| POST | `/api/v1/alerts/{alertId}/feedback` | 告警复核 |
| POST | `/api/v1/quality/stationary-feedback` | 静止确认 |

### 8.2 鉴权与归属校验（N10）

- **每个资源 id 端点**先加载资源 → 推导 farm → 校验调用者对该 farm 的访问权；禁止仅凭 id 直接操作。
- 角色矩阵（需用户确认，AGENTS §0）：

| 操作 | OWNER / B2B_ADMIN | WORKER | 平台管理员 |
| --- | --- | --- | --- |
| site / fence / adjacency 配置 | ✅ | ❌ | 只读/跨 farm |
| 停用 site | ✅ | ❌ | ✅ |
| 牲畜归属分配 | ✅ | ❌ | ✅ |
| 设备质量查看 | ✅ | ✅ | ✅ |
| 告警复核 / 静止确认 | ✅ | ✅ | ✅ |

- **device → farm 推导**：device 只有 `tenant_id`；经 active installation → livestock → farm。未安装设备的质量数据仅 tenant 管理员可见。
- 批量分配牲畜、停用 site 属高风险操作，需二次确认/审计日志。
- 鉴权改动按 AGENTS §0 需用户单独确认。

### 8.3 DTO 增量

- `AlertDto`：`phase`、`alertConfidence`、`qualitySource`、`signedDistanceM`。
  - `signedDistanceM` 是**告警创建时的 s 快照**（用于列表/详情里的「距边界 / 已出界」）；提案载体：`message_args` 第五元素（现有 localizer 只用前四个，向后兼容）；legacy 告警为 null。
- `FenceDto`：`siteId`、`siteName`、`alertOnExit`、`smallFence`、`approachUsable`、`realtimeSignedDistanceM`。
  - `realtimeSignedDistanceM` 是读取时的实时 s（由 `SignedDistanceService` 计算，不落库），供状态卡/地图使用。
- `LivestockDto`：`siteId`、`siteName`。
- `DeviceQualityDto`：`eP50M`、`eP95M`、`deviceQualityConfidence`、`source`、`sampleCount`、`updatedAt`。
- 置信依据卡：`E` 用 `DeviceQualityDto.eP95M` 并标注「当前设备误差」；告警上的 `alertConfidence` 是创建时快照，两者不一致时以告警快照解释该条告警。

---

## 9. 迁移与兼容

### 9.1 数据迁移（N7）

1. 每个 farm 先建一个**兜底 site**：`name = farm.name`；同 farm 重名时加 SQL 后缀 `#2`（不拼中文）。
2. 每个 active boundary → 一个 site：`name = boundary.name`；同 farm 重名时加 `#2`。
3. **所有 fences（含 DISABLED）**：boundary → 自身 site；sub → 包含它的最小 boundary 的 site；没有包含 boundary → 兜底 site。保证 `site_id` 非空。
4. **无 boundary 的 farm**：所有 fences → 兜底 site；牲畜 → 兜底 site（不留空，R1）。
5. **有 boundary 的 farm**：`livestock.site_id` 按 §6.2 回填；无法判定 → 兜底 site（不留空）。
6. **不在 Flyway 里全局迁移 `alerts.phase`**；只在 farm 切换到 THREE_LEVEL 时按 §9.3 执行。
7. DDL 顺序见 §3.4；回填后再加 NOT NULL / 复合外键。
- **名称长度（S5）**：`sites.name` 为 `VARCHAR(100)`；加 `#2` 后缀前先截断到 97 字符，避免超长。

### 9.2 兼容与旧口径消费方（N4/N12）

| 消费方 | 现状 | THREE_LEVEL 处置 |
| --- | --- | --- |
| `GpsLogEventConsumer:222` `resolveIfInsideAnyFence` | 重基线路径全局恢复 | 由 §4.8 `onRebaseline` 替代；不再全局恢复 |
| `GpsLogEventConsumer:246-251` | 同上 | 同上 |
| `GpsLogEventConsumer:265-267` 全局短路 | 在任一围栏内恢复全部 | THREE_LEVEL 取消；LEGACY 保留 |
| `SignalQueryService:315-321` `fenceStatus` | 有围栏且 !insideAny → BREACH | 改由 phase 推导；无法推导时仅 LEGACY 有效 |
| `FenceValidationTimeoutSweeper:84-89` | 别的围栏内超时 → STRUCTURAL_MISS | 按引擎模式分支：THREE_LEVEL 不再标 STRUCTURAL_MISS；L3 verdict 记 `N/A`（或新值 `NO_SHORT_CIRCUIT`），#28 报告注明口径差异（S3） |
| `L3Verdict` / `FenceValidationMetricsCalculator:348` | 依赖短路 | 按引擎模式调整 |
| `FenceValidationPairingService:75` | `alert.validationSessionId` 唯一写入点 | 新 phase 告警照常配对 |
| 前端 `alert_card.dart:257,276`、`alert_detail_sheet.dart:578,654`、`fence_status_card.dart:43-53`、`livestock_map_marker.dart:62,95,224` | 按 type 决定颜色/图标/`isOut` | 改为优先读 `phase` + `severity` + `messageKey`，type 仅兜底 |
| `PushDispatchService:72-87` | 每条 AlertCreatedEvent 推送一次，无去重 | THREE_LEVEL 下只推 JUST_LEFT/FAR；同牲畜 N 分钟（默认 5）合并；payload 带 phase/messageKey（R5） |
| `alert_filter_bar.dart:84`、`ranch_fence_tab.dart:93` | 展示 `ZONE_APPROACH` | 本议题不动；`fence_zones`/`ZONE_APPROACH` 是并行概念（无生产者），另立退役/映射工单 |

- `FenceBreachDetector` 旧方法保留；旧测试 `shouldNotDetectApproachWhenInsideFence` **不改**，作为 LEGACY 回归；新口径在新引擎测试中覆盖（R4）。
- 围栏验证（#28）readiness 继续复用；GPS_ACCURACY 在新固件到位后才有样本。
- `alerts.resolved_type` 为 String，无需新增 CHECK；失效事件执行者见 plan P2-T11（R12）。

### 9.3 上线策略、flag 存储与切换（H2/N8）

- **存储**：`farms.alert_mode`（`LEGACY` | `THREE_LEVEL`，默认 LEGACY）；不使用 `feature_gates`（订阅档位键）。
- **作用点**：只切换引擎入口。`GpsLogEventConsumer` 注入 `FenceAlertEngine`：
  - `LegacyFenceAlertEngine`：现有路径零改动；保留全局短路；不写 phase/confidence/quality_source。
  - `ThreeLevelFenceAlertEngine`：§4 全量；取消短路；写 phase/confidence/quality_source。
- **切换 runbook（幂等）**：
  1. 对该 farm 的 ACTIVE 告警补 phase：
     ```sql
     UPDATE alerts SET phase = CASE
       WHEN type='FENCE_APPROACH' THEN 'JUST_LEFT'
       WHEN type='FENCE_BREACH'   THEN 'FAR'
     END
     WHERE farm_id = ? AND phase IS NULL AND type IN ('FENCE_APPROACH','FENCE_BREACH');
     ```
  2. `UPDATE farms SET alert_mode='THREE_LEVEL' WHERE id=?;`
  3. 观察 24h；回滚 `UPDATE farms SET alert_mode='LEGACY' WHERE id=?;`。
- 同一 farm 不双写；切回 LEGACY 后新引擎停止写入，历史 phase 保留（LEGACY 忽略）。
- 灰度顺序：测试农场 → 单租户 → 全量。

---

## 10. 验收标准

### 10.1 单元测试

- 有符号距离：栏内/栏外/边界，凹多边形；inside 与 dist 同投影（N15）。
- **状态机全矩阵**（B1）：4×4 转换；含 `SAFE→JUST_LEFT`、`SAFE→FAR`、`APPROACHING→FAR`、`FAR→JUST_LEFT`。
- **引擎入口/重基线（N1）**：首帧在外不报；DRIFT/TRANSPORT 不推进；长间隔在外发一条重基线告警；长间隔在内恢复；不可信 fix 不推进。
- **恢复帧/DISMISS（R2/R3）**：DRIFT→NORMAL 恢复帧不产生 `.rebased`；DISMISS 后下一条可信 fix 重新建告警；7 天内历史告警仍算关联。
- **小围栏（N14）**：`D≥R` 栏内一律 SAFE；负 buffer 面积为 0 也按小围栏。
- 覆盖/转移：home site、相邻/非相邻、未分配、boundary 重叠裁决。
- **无 boundary 降级（N2/R1）**：不产生 SITE_TRANSFER/CROSS_SITE/ESCAPE/UNASSIGNED_OUTSIDE；zone 三级仍工作。
- **聚合 phase（N3）**：栏外 20m → ESCAPE phase=JUST_LEFT、type=FENCE_APPROACH、severity=CRITICAL；SITE_TRANSFER 的 JUST_LEFT→FAR 有定义。
- **Zone FAR（R11）**：zone 三级统一 type=FENCE_APPROACH（含 FAR），severity WARNING。
- Boundary 与聚合归并（H1）：boundary 只发 APPROACHING；JUST_LEFT/FAR 由聚合替代，同事件一条。
- 置信（N11）：无估计→LOW；E≥D→LOW；E≥0.5D→MARGINAL；device 置信上限；source 映射。
- Provider：历史/自报/默认。
- 生命周期（M2/N16）：episode 键含 message_key；同键唯一 ACTIVE；旧行 resolved + 新行新建；同 phase 换 message_key 也新建。

### 10.2 集成测试

- 多 site（相邻/远距离/无 boundary）聚合。
- **site 停用级联（H3/N9）**：围栏退出评估；ACTIVE 告警 AUTO_RESOLVED（SITE_DISABLED）；牲畜 site_id 置空；adjacency 忽略。
- **site_adjacency 同 farm（H4）**：跨 farm 配对插入失败。
- **Flyway CHECK 约束（M1）** + **N13 唯一索引**：非法值/重复 ACTIVE 插入失败。
- 迁移（N7/P-H1）：多 boundary、DISABLED 围栏、sub 落在所有 boundary 外、同名 boundary、无 boundary farm 的牲畜、名称长度；断言 site_id 全非空。
- **flag 切换（N8）**：幂等 phase 映射；切回 LEGACY；历史告警归属。
- **推送（R5）**：只推 JUST_LEFT/FAR；同牲畜 5 分钟内合并；payload 带 phase/messageKey。
- 反馈：复核/静止确认写库并影响 E；候选窗口幂等。
- 既有 LEGACY 测试（含 `shouldNotDetectApproachWhenInsideFence`）**不改**并全部通过；新引擎测试另建。

### 10.3 端到端

- 围栏页：场区/区域树、地图分层、小围栏提示、boundary 重叠警告、无 boundary 提示。
- 告警页：三级 phase、severity、低置信标签、反馈按钮；同事件不重复；ZONE_EXIT 不被渲染成红色「越栏」。
- UI 高保真：`docs/prototypes/2026-12-08-fence-three-level-alert-prototype.html`（P2-T10a，B 方案）；实现前需用户确认。
- 设备质量页：E、置信度、样本数、更新时间。
- 新端点逐个 curl 冒烟（AGENTS.md #25）；鉴权/归属校验逐端点验证（N10）。
- 新页面可达性倒查（角色、入口、点击次数）。

### 10.4 性能与数据

- 单 fix 只评估 §4.5.5 的围栏集合；缓存 site/fence 几何；批量消息不放大。
- 全新库 + 存量库各跑一次 Flyway；`gps_logs`/`alerts` 无 `SELECT *` 生成列问题。
- `precheck-ci.sh` + `remote-integration-test.sh` 通过。

### 10.5 i18n（L3）

| 前缀 | 内容 |
| --- | --- |
| `fence.phase.approaching` / `justLeft` / `far` | 三级名称 |
| `fence.confidence.ok` / `marginal` / `low` | 告警置信 |
| `fence.qualitySource.reported` / `historical` / `default` | 质量来源（设备上报 / 历史估计 / 未标定默认） |
| `fence.deviceQuality.high` / `medium` / `low` / `uncalibrated` | 设备质量置信 |
| `fence.smallFence.approachUnavailable` | 小围栏提示 |
| `fence.boundaryOverlap.warning` | boundary 重叠提示 |
| `fence.noBoundary.warning` | 未配置安全边界提示 |
| `alert.fence.boundaryApproach` / `siteTransfer` / `crossSite` / `escape` / `zoneExit` / `unassignedOutside` | 告警文案 |
| `alert.fence.*.rebased` / `alert.fence.rebasedNote` | 重基线告警与注记（R9） |
| `alert.fence.lowConfidenceNote` | 列表低置信解释条 |
| `alert.fence.aggSub` | 状态卡聚合副标题（far / near / justLeft） |
| `alert.fence.distanceInside` / `distanceOutside` | 「距边界 / 已出界」距离文案 |
| `alert.fence.empty` / `unassigned` | 无告警 / 未分配场区样张 |
| `alert.detail.kicker` / `timeline` / `confidenceBasis` / `eP95` / `bandD` / `verdict` / `source` / `samples` / `lowConfidenceVerdict` / `uncalibratedVerdict` | 详情与置信依据 |
| `alert.feedback.title` / `true` / `false` / `unsure` | 告警复核三键 |
| `fence.state.farWithDistance` / `approachingWithDistance` / `justLeftWithDistance` / `safe` | 状态卡行 |
| `fence.list.scopeCount` / `site` / `zone` / `summary` | 围栏列表层级与行摘要 |
| `fence.status.aggregateNote` | 状态卡聚合说明 |
| `fence.map.safe` / `approaching` / `justLeft` / `far` / `note` | 地图图例与说明 |
| `fence.site.status.active` / `disabled` | 场区状态 |
| `quality.stationary.confirm` | 静止确认 |

plan 阶段落 `app_zh.arb` / `app_en.arb` 与 `messages_zh/en.properties`，中英同步。

---

## 11. 分阶段实施

| 阶段 | 内容 | 依赖 |
| --- | --- | --- |
| P1 | 数据模型 + Flyway + 迁移回填（含 N6/N7/N8 存储） | — |
| P2 | site/adjacency/归属 API + 管理 UI + 鉴权（N10） | P1 |
| P3 | 三级告警引擎（flag、N1/N2/N3/N5） | P1 |
| P4 | DeviceQualityProvider（历史）+ 置信（N11）+ 小围栏 UI | P1, P3 |
| P5 | 客户反馈 API + UI | P4 |
| P6 | 新固件 accuracy/HDOP/卫星数接入 | 研发确认 |

每阶段：编译 → 单测/集成 → `precheck-ci.sh` → `remote-integration-test.sh` → 部署 dev → 用户集成测试。

---

## 12. 开放项与风险

1. **D5-4 研发确认**：只阻塞 P6，不阻塞 P1–P5。
2. **`site_adjacency` 启动配置**：未配置时跨场区按异常；上线要引导客户配置。
3. **分类器误差**：`false_active_rate` 25%–33%；过渡期 E 可能偏乐观，需 D5-1a 校准。
4. **`sites` 迁移**：dev 库 8 个围栏、测试环境 6 个，全部 `sub`、无 boundary；回退路径必须验证。
5. **告警量**：取消全局短路后，多围栏农场告警可能增加；用 flag 灰度观察。
6. **性能**：逐 fix 只评估 §4.5.5 集合；围栏多时缓存几何。
7. **前端工作量**：层次管理页、phase/severity 渲染、反馈按钮、i18n。
8. **历史告警 phase 映射**：只在切换 farm 时执行；报告/统计需注明。
9. **未分配 site 的牲畜**：回退到「在任一 boundary 内」，无法区分「正常在场」和「跑错场区」；重启后未关联限制见 §4.8。
10. **地图与判定一致性**：`buffer_polygon` 渲染 vs 有符号距离判定；同一 D，回归验证。
11. **N19 外部脚本**：`calibrate-device.py`/`calibrations.json` 在 smart-livestock 仓外；plan 前需 vendored 或改用默认值。
12. **N20 质量表关系**：`gps_quality_flags`/`gateway_distance_profiles` 作为协变量/兜底，不合并。
13. **N10 鉴权**：新增端点需用户确认角色矩阵与归属校验。

---

## 13. 参考

- #78 note 3308（决策清单）、note 3323（决策汇总）
- `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design-review.md`
- `FenceBreachDetector.java`、`GpsLogEventConsumer.java`、`Fence.java`、`MovementState.java`
- `FenceValidationReadinessChecker.java`（R、面积、独立性）
- `AccelerometerConverter.java`（活动分类）
- `docs/reference/gps-quality-criteria.md`

---

## 14. 评审修订记录（v1.0 → v1.1）

| 编号 | 修订 |
| --- | --- |
| B1 | §4.4 4×4 全矩阵；§10.1 全矩阵单测 |
| H1 | §4.4/§4.5.1 boundary 不发 JUST_LEFT/FAR，由聚合替代；episode 键含 message_key |
| H2 | §9.3 flag 只切引擎入口；LEGACY 零改动；THREE_LEVEL 取消短路 |
| H3 | §5.2 site 停用级联 |
| H4 | §3.2 site_adjacency 复合外键 |
| M1 | §3.2 四组 CHECK |
| M2 | §4.7 生命周期；不 reopen |
| M3 | §4.6 置信顺序 |
| M4 | §6.2/§9.1 当前可信位置 |
| M5 | §3.3 两套置信词汇 |
| M6 | §7/§8 候选窗口幂等 |
| L1 | §8 PUT status |
| L2 | §4.5.3 重叠裁决 |
| L3 | §10.5 i18n |
| L4 | §3.2 snr 注释 |
| L5 | §4.5.5 评估集合 |

---

## 15. 第二轮评审修订记录（v1.1 → v1.2）

| 编号 | 修订 |
| --- | --- |
| N1 | §4.8 引擎入口受 `evaluatesAlerts` 约束；不可信 fix 不推进；首帧只建关联；长间隔重基线在外发一条；补四类用例 |
| N2 | §4.5.4 无 boundary 降级：不做聚合，只跑 zone；不产生 ESCAPE；UI 提示；统一回退口径 |
| N3 | §4.5.1 聚合 phase 取自 boundary 状态机；type 由 phase 推导；SITE_TRANSFER 两 phase 都有定义；前端按 severity+phase |
| N4 | §9.2 旧口径消费方清单 + 逐项处置（含 `:222`、`SignalQueryService`、#28 sweeper） |
| N5 | §4.9 无状态推导 + 失效事件表 |
| N6 | §3.2 `fences`/`livestock` 复合外键；`CHECK site_id NOT NULL`；DDL 顺序 |
| N7 | §9.1 每个 boundary 一个 site；sub 按包含归属；无 boundary 默认 site；名称不拼中文 |
| N8 | §3.2 `farms.alert_mode`；§9.3 幂等切换 runbook；不在 Flyway 全局迁移 phase |
| N9 | §5.2 停用即 AUTO_RESOLVED 该 site 的 ACTIVE 告警（SITE_DISABLED） |
| N10 | §8.2 鉴权/归属/角色矩阵；device→farm 推导；高风险操作审计 |
| N11 | §4.6 E 取 p95；默认 30m；0 步判 LOW；device 置信分级与告警上限；source 映射 |
| N12 | §4.4 zone 告警由 `alert_on_exit` 门控；zone 告警统一 FENCE_APPROACH + phase；前端消费点清单；`fence_zones` 另立工单 |
| N13 | §3.2 partial unique index `uq_alerts_active_episode` |
| N14 | §4.3 `D≥R` 栏内一律 SAFE；负 buffer 面积次级判据 |
| N15 | §4.1 inside/dist 同投影（JTS 米制） |
| N16 | §4.7 同 phase 换 message_key 也旧行 resolved + 新行新建 |
| N17 | §4.5.2 UNASSIGNED_OUTSIDE 的 type/phase/fence_id/message_key/severity；最近按边界距离 |
| N18 | §6.2 回填用 gps_logs 最近非 MANUAL_IMPORT，7/30 天 |
| N19 | §6.3 外部校准脚本路径不可引用；默认 `rest_max_motion=0.15g`；plan 前 vendored 或改默认 |
| N20 | §3.5 `gps_quality_flags`/`gateway_distance_profiles` 关系与用途 |

---

## 16. 第三轮复核修订记录（v1.2 → v1.3）

| 编号 | 修订 |
| --- | --- |
| R1 | §4.5.4 无 boundary 时 §4.5.2 整表（含 UNASSIGNED_*）不适用；§9.1 无 boundary farm 牲畜归默认 site；§10.1/10.2 补断言 |
| R2 | §4.8 关联包含近 7 天任意 FENCE_* 告警；DISMISS 不永久静默 |
| R3 | §4.8 增加恢复帧 `onRebaseline(RECOVERY)`，不发 `.rebased` |
| R4 | §9.2 旧测试不改，作为 LEGACY 回归；新口径新引擎测试覆盖 |
| R5 | §9.2 增加 PushDispatchService 行；§10.2 推送合并测试 |
| R6 | §4.6 无估计=UNCALIBRATED + alert LOW；默认 30m 不改变状态 |
| R7 | §9.1 每个 farm 兜底 site；所有 fences（含 DISABLED）；同名 boundary 后缀；无 boundary 牲畜归默认 site |
| R8 | §4.5.2 聚合 fence_id；UNASSIGNED_SITE 改为状态属性不建告警；UNASSIGNED_OUTSIDE 仅 farm 有 boundary |
| R9 | §10.5 增加 `.rebased` i18n key |
| R10 | §8.1 静止候选改为 farm 限定路径 |
| R11 | §4.5.1 zone 三级统一 FENCE_APPROACH；§15 N12 记录对齐 |
| R12 | §4.9 注明执行者见 plan P2-T11；resolved_type 不加 CHECK |

---

## 17. 第四轮复核 low 记录（S1–S5）

| 编号 | 修订 |
| --- | --- |
| S1 | 状态行改为 v1.3 |
| S2 | §4.2 增加 zone 例外说明（zone FAR = FENCE_APPROACH / WARNING） |
| S3 | §9.2 sweeper 的 L3 verdict 记 `N/A` / `NO_SHORT_CIRCUIT`，#28 报告注明口径 |
| S4 | §4.5.4 兜底 site 无 boundary 时永久 zone-only，直到人工改派 |
| S5 | §9.1 `sites.name` 加 `#2` 前截断到 97 字符 |
