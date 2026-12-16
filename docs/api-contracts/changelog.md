# API 契约变更日志

> 跟踪 `docs/api-contracts/` 下所有文档的变更。

---

## 2026-12-17 — 设备告警归档状态与平台查询端点（GitLab issue #126）

**来源**: GitLab issue #126（[需求][平台管理] 设备告警归档状态展示），spec `docs/superpowers/specs/2026-12-16-issue126-device-alert-archive.md`，2026-12-16 用户批准推荐口径（阈值 7/30 天）。

**变更**:
- **新端点（平台管理，仅 PLATFORM_ADMIN，照 `/api/v1/admin/*` 既有鉴权模式）**：
  - `GET /api/v1/admin/device-alerts?status=active|needs_on_site|archived|all&deviceId=&tenantId=&farmId=&page=1&pageSize=20`：跨租户设备级告警列表（类型限定五类设备级告警）。`status` 缺省 `active`。响应 `items` / `page` / `pageSize` / `total`；行字段 `alertId`、`deviceId`、`deviceName`、`devEui`（前端只展示后 6 位）、`lastOnlineAt`、`deletedAt`（软删设备仍返回 = LEFT JOIN 语义）、`type`、`severity`、`status`、`resolvedType`（归档原因：`OFFLINE_AGING` / `DEVICE_UNBOUND` / `DEVICE_DELETED` / `MANUAL_DISMISS` / `AUTO`）、`resolvedAt`（归档时间）、`createdAt`、`farmId`、`livestockId`（可空）。非法 `status` 返回 400 `VALIDATION_ERROR`。
  - `GET /api/v1/admin/devices/{deviceId}/device-alerts?status=all&page=1&pageSize=20`：单设备全生命周期告警历史（含已归档行），字段同上。
- **行为变更（服务端内部，离线老化）**：`alerts` 状态枚举扩至 5 值（迁移 `V20261217100000` 重建 `chk_alerts_status`）：`ACTIVE / DISMISSED / AUTO_RESOLVED / NEEDS_ON_SITE / ARCHIVED`。`DeviceOfflineAlertScheduler` 对安装中设备的 `DEVICE_OFFLINE` 行就地老化：静默 ≥7 天 → `NEEDS_ON_SITE`（`resolved_type=OFFLINE_AGING`），≥30 天 → `ARCHIVED`（同原因）。阈值可用 `ALERTS_DEVICE_OFFLINE_NEEDS_ATTENTION_DAYS` / `ALERTS_DEVICE_OFFLINE_ARCHIVE_DAYS` 调整。
- **开票判据（episode 边界，2026-12-17 评审补）**：仅当设备不存在任何状态的 `DEVICE_OFFLINE` 行、或 `lastSeenAt` 晚于该设备最近一张 `DEVICE_OFFLINE` 行的 `createdAt` 时才开新票——已归档 episode 不会反复开票造成推送风暴。
- **恢复收口（2026-12-17 评审裁决）**：设备恢复上报时，进行中票与 `NEEDS_ON_SITE` 待办一并 `AUTO_RESOLVED`（恢复上报即收口需现场处理待办；否则待办会挂到 30 天归档，并抑制二次离线开票）。
- **牧场主侧零变化**：`getAlertSummary` 只认 ACTIVE（老化两态不计入 active 也不计入 resolved）；牧场告警列表空白筛选保持三状态口径。

---

## 2026-12-15 — 设备解绑或删除时自动解除设备级告警（GitLab issue #125）

**来源**: GitLab issue #125（设备解绑后设备级告警长期保持进行中），2026-12-15 用户裁决先出仅后端补丁，并入 1.0.1-b920。

**变更**:
- **行为变更（服务端内部）**：三条让设备离开牧场监控范围的路径，现在会自动解除该设备进行中的五类设备级告警，即 LINK_QUALITY、DEVICE_OFFLINE、DEVICE_LOW_BATTERY、DEVICE_TAMPER、DEVICE_CLOCK_ABNORMAL。状态置为 AUTO_RESOLVED，并刷新牧场的告警修订号。
  - `PUT /api/v1/farms/{farmId}/installations/{installationId}/uninstall`：关闭原因 `DEVICE_UNBOUND`。
  - `DELETE /api/v1/farms/{farmId}/devices/{deviceId}`：关闭原因 `DEVICE_DELETED`，先于解绑执行。
  - 删除牲畜时批量解绑它的设备：关闭原因 `DEVICE_UNBOUND`。
- 围栏告警与其他设备不受影响。响应字段 `resolvedType` 新增两个取值，字段长度与接口结构不变。
- 长期离线告警的老化策略、解绑后围栏告警的处理、关闭原因在界面上的可读显示，并入 issue #126。

## 2026-12-15 — 牲畜 GPS 历史轨迹默认整窗返回（GitLab issue #122）

**来源**: GitLab issue #122（约 3 分钟一个点的高频设备，24 小时轨迹只返回最旧 100 行，尾点滞后近一天），2026-12-15 用户裁决先出仅后端的补丁。

**变更**:
- `app-api.md` **`GET /farms/{farmId}/livestock/{livestockId}/gps-logs` 行为变更（只影响默认请求）**：请求只带时间窗、查询里没有 `page` / `pageSize` / `sampleSize` 时，改为整个时间窗按 500 点预算等距抽点（首尾点必含；窗口内不超过 500 行时全量返回，超过时按步长抽点，实际最多 999 点）；请求不带时间窗（两个时间参数都没带，或只带了其中一个）且没有分页 / 采样参数时，改为返回最新 500 个点（时间升序）。两种默认请求此前都只返回最旧的 100 条。
- **不变**：带 `sampleSize` 的请求（只有大于 0 才生效，0 或负数视同未带；带时间窗时抽点，不带时间窗时返回设备全部历史）；查询里出现 `page` 或 `pageSize` 的请求（仍按时间升序分页、返回最旧一页，响应字段 `items` / `page` / `pageSize` / `total` 不变，空值按缺省 1 / 100）；开放平台同名接口 `GET /open/farms/{farmId}/livestock/{livestockId}/gps-logs`（始终分页）；设备轨迹接口 `GET /farms/{farmId}/devices/{deviceId}/gps-logs`。
- 默认请求的响应字段为 `items` + `total`（`total` = 返回点数），与带 `sampleSize` 的请求一致；牲畜没有活跃安装时的空响应仍是 `items` / `page` / `pageSize` / `total` 四个字段。

## 2026-11-30 — 牲畜运动概要端点 + 牲畜 species 字段 + 围栏告警运动口径（issue #23）

**来源**: GitLab issue #23（设备绑定牲畜后多围栏告警扇出、静止牲畜 GPS 跳变 5 分钟 24 条告警），2026-11-30 用户确认转场/运输/步数三项口径（note_2104）及物种档分层（note_2126）。

**变更**:
- `app-api.md` §3.1 新增 **`GET /farms/{farmId}/livestock/{livestockId}/movement-summary`** 的字段表（鉴权与同组既有 GET 一致）：`currentSpeedMps` / `speedAt` / `movementState` / `todayDistanceM` / `todaySteps` / `baselineDailyAvgSteps` / `stepsReported`，以及运动画像 `profileSource` / `profileQualifiedDays` / `profileRequiredDays` / `profileSpeedP95Mps` / `thresholdMps`；未知牲畜 404 `RESOURCE_NOT_FOUND`。
- `app-api.md` §3.1 牲畜对象新增 **`species`**（`CATTLE` / `SHEEP` / `HORSE` / `CAMEL`，迁移 `V20261130100000`，存量行默认 CATTLE）；`POST /farms/{farmId}/livestock` 请求体 `species` 可选，缺省或未知值按 CATTLE。
- **行为变更（围栏告警，服务端内部，口径见 GitLab issue #23 note_2154 / note_2156）**：`gps-log-updated` 消费端改为退出归因——仅对"上一可信定位点在内、当前点在外"的围栏报 `FENCE_BREACH`，且仅当当前点落在全部启用围栏多边形+缓冲带之外；栏间转场不告警。定位点是否可信按**每头牲畜自己的运动画像**判定（`livestock_movement_profiles`：10 个牧场当地日内满 7 个合格日转个人画像，阈值 min(max(3 × P95, 2 m/s), 物种上限)；不足时用物种上限，牛 5 m/s，其余物种暂沿用 15 m/s 待标定）。不可信点为 GPS 漂移：不移动可信位置；连续 3 个漂移点朝同一方向（相邻两步航向夹角 ≤ 60°）判为运输，位置跟随。**只有"正常 → 正常"的可信连续定位点才做围栏归因**：漂移、运输、或间隔超过 12 小时之后的第一个可信点只重新基线、不告警（回栏则消解既有告警）。首个定位点不告警；乱序/重复帧整体跳过。新表 `livestock_movement_logs`（月分区）与 `livestock_movement_profiles`。datagen 的围栏越界/接近场景由一步瞬移改为分步走出（每拍 ≤ max(40 米, 4 m/s × 设备上报间隔)，事件起始拍即开始位移）。运动记录表 `livestock_movement_logs` 纳入 30 天数据清理。
- 语义影响：此前"牲畜在任一启用围栏外即对每个未包含该点的围栏各报一条"的扇出行为不再出现；依赖"新绑定设备首个定位点立即告警"的流程需知悉。

---

---

## 2026-11-03 — 订阅健康度临期阈值可配置化 + health 块 snoozeAllowed

**来源**: NIX-324 后续，2026-10-31 spec §7 开放问题用户裁决（"阈值 14/7/3 改为可配置"），2026-11-03 plan 批准实施。

**变更**:
- `admin-api.md` 新增 **§16 订阅健康度阈值配置**：`GET/PUT /admin/subscription-health-settings`（platform_admin），单行表 `subscription_health_settings`（迁移 `V20261103100000`，种子 14/7/3 = 改造前硬编码行为）；PUT 校验 warn>caution>danger>0，审计 `SUBSCRIPTION_HEALTH_SETTINGS_UPDATED`，写后判定器缓存即失效。
- `app-api.md` `GET /subscription` 补 **health 块字段表**，新增 **`snoozeAllowed`**（Boolean）：仅 EXPIRING_SOON 非空，`level > danger 档` 时 true——"稍后提醒"按钮门控改为后端判定，前端 `showsSnooze` 硬编码档位数字随之废弃；其他状态恒 null。同批新增 **`severity`**（"info"/"warn"/"danger"）：横幅颜色档由后端按配置阈值判定，前端颜色分档硬编码（level≤3/≤7）随之废弃；在 level 非空的状态（TRIAL/EXPIRING_SOON）非空——TRIAL 横幅按 spec §2 仍随 level 升级颜色（不随级别降档退化为 info），其余状态恒 null；`snoozeAllowed` 维持仅 EXPIRING_SOON 非空（spec v1.3：TRIAL 无稍后提醒）。
- 语义影响：`level` 取值与临期窗口随平台配置变化（默认 14/7/3 下行为与此前完全一致）；消费方不得再假设档位恒为 14/7/3。

---

## 2026-10-29 — Open API 归属校验六处清零（NIX-333）

**来源**: NIX-323 changelog 记录的既有欠账 + 2026-10-29 用户裁决"六处同类一次清零"。

**变更**（`open-api.md` 六端点补 Error 段）:
- `GET /open/farms/{farmId}/livestock/{id}`、`.../livestock/{id}/gps-logs`、`.../fences/{id}`、`.../alerts/{id}`：资源必须属于 path farm，跨牧场 id 与未知 id 一律 **404 `RESOURCE_NOT_FOUND`**（不泄露存在性，与 NIX-323 遥测端点同语义）。**行为变更：此前跨牧场 id 返回 200。**
- `GET /open/farms/{farmId}/gps-logs/latest`：**行为变更（安全修复）**——此前 `findAllActive()` 返回**全部租户**活跃安装位置（跨租户泄漏），现按 path farm 的牲畜集合过滤，仅返回本牧场位置。
- `GET /open/farms/{farmId}/devices/{id}`：校验 `device.tenantId == Key.tenantId`，他租户设备 **403 `AUTH_FORBIDDEN`**（设备只挂租户不挂牧场，与遥测端点同口径）；此前任意 id 可读。
- 牧场门（farm ∉ 租户 → 403）与列端点语义不变。

**关联缺陷（另立单 NIX-337 待修）**: API Key id 被 `PasswordChangeRequiredInterceptor` 误当用户 id，撞号 Key 全端点 403 PASSWORD_CHANGE_REQUIRED（首个 Open API 端到端测试实证）。

---

## 2026-10-26 — Open API 遥测端点 + 订阅语义（NIX-323）

**来源**: NIX-323（定位 A 裁决：平台增值；到期行为裁决：降档不拒绝）。

**变更**:
- `open-api.md`：端点总数 11 → 13，新增 §6 遥测历史与导出（`GET /open/farms/{farmId}/livestock/{id}/telemetry`、`GET /open/farms/{farmId}/devices/{id}/telemetry`）。每类遥测独立分页（pageSize ≤ 100）；档位差异=时间窗（retention_days 7/30/180/365）+ 24h 调用预算（1000/10000/100000/不限）。
- 订阅语义落地：`ApiKeyAuthFilter` 认证后附加订阅快照（status+降档后 tier，60s 缓存）；到期/无订阅租户回落 basic 档仍可访问（不 403）。
- 数据真实性修复：`/health/stats` 三条 7 天趋势由 `Math.random()` 占位改为真实聚合（app-api.md 已订正）。
- 既有欠账记录（~~不在本单范围~~ → 2026-10-29 NIX-333 已清偿，见顶部条目）：`GET /open/livestock/{id}` 与 `GET /open/livestock/{id}/gps-logs` 未校验牲畜归属 path farm（租户内跨 farm 可达），新遥测端点已做归属校验。

---

## 2026-05-07 — 契约重设计（v1.0）

**来源**: 旧契约文档 `docs/superpowers/specs/2026-05-07-multi-client-api-contract-design.md` 废弃，从头重写。

**变更范围**: 全部文档。

**修正的 P0/P1 问题**（来自三份评审报告）:

| 问题编号 | 修正内容 |
|---------|---------|
| B1 | code 字段统一为全字符串枚举（`"OK"`、`"AUTH_TOKEN_EXPIRED"` 等） |
| B2 | ID 统一为 BIGSERIAL，JSON 序列化为字符串 |
| H1 | 设备 API 路径统一为 `/farms/{farmId}/devices` |
| H2 | GPS 写入通道明确为主路径 MQTT→RocketMQ，Phase 1 保留 `@Deprecated` REST 端点 |
| H4 | device-licenses 移至租户级路径 `/device-licenses`（JWT tid 隔离），解决 INVENTORY 设备无 farm 可挂和多牧场许可证汇总问题 |
| H6 | Device 模型增加 `runtimeStatus` 字段（online/offline/low_battery） |
| C1 | 补充牧场切换从 header 到 path 的完整过渡路径和 Flutter 变更清单 |
| C2 | 补充初始种子数据方案（platform_admin + 租户 + owner + demo API Key） |
| C3 | 错误码扩展至 17 个（新增 QUOTA_EXCEEDED、LICENSE_EXPIRED、DEVICE_NOT_ACTIVE、RESOURCE_DELETED） |
| C5 | 补充 Idempotency-Key 实现规范（Redis 存储、TTL 24h、key 冲突返回 409） |
| C6 | 全部 81 个端点补充 JSON 请求/响应示例 |
| C7 | 补充读操作 header 兼容模式的精确行为规范（等效性、403、不返回 farmId） |
| C10 | 在总览 §2.3 增加 HTTP 方法语义统一约定 |
| C12 | 在总览 §2.4 增加客户端枚举值容错要求 |

**架构决策**:
- 三端隔离架构保留（`/api/v1/`、`/api/v1/admin/`、`/api/v1/open/`）
- Farm Scope 硬约束保留（写操作仅路径、读操作二选一、双来源 422）
- API Key 首次发放仅返回一次明文，之后仅显示 keyId + prefix

**新增文档**:
- `api-overview.md` — 总览
- `app-api.md` — App API 49 端点
- `admin-api.md` — Admin API 21 端点
- `open-api.md` — Open API 11 端点 + 专属约定
- `migration-guide.md` — Mock Server → Spring Boot 迁移指南
- `changelog.md` — 本文件

---

## 2026-09-03 — NIX-184 部署授权与试点授权（licensing 端点）

**来源**: NIX-184 市场测试版发布准备（部署授权设计 §7/§8/§9/§11）；实现为 `DeploymentLicenseAdminController` / `CloudPilotLicenseController`（licensing 上下文）。

**变更范围**: `admin-api.md` 新增 §14「部署授权与试点授权」5 端点。

**新增端点**:

| 端点 | 模式 | 说明 |
|------|------|------|
| POST /admin/tenants/{tenantId}/pilot-license | HOSTED（需 pilot 开关） | 365 天云端试点开通/延长（TRIAL，now+365d 或 max 不缩短） |
| GET /admin/deployment-license/mode | 通用 | 报告 `{mode, pilotLicenseEnabled}`，前端功能探测 |
| GET /admin/deployment-license/enrollment | ONPREM | 安装登记：installationId / 实时指纹 / 公钥 ID |
| POST /admin/deployment-license | ONPREM | multipart 导入 .sllicense（file + confirm=true），驱动订阅映射 |
| GET /admin/deployment-license/current | ONPREM | 授权 / 运行时状态 / 订阅映射 / 防篡改锚点全景 |

**新增错误码与 HTTP 映射**（`ErrorCode` + `GlobalExceptionHandler`）:

| 错误码 | HTTP | 触发场景 |
|--------|------|---------|
| LICENSE_REQUIRED | 403 | ONPREM 未激活/挂起阻断业务 API；ONPREM 下自助订阅端点禁用 |
| LICENSE_INVALID | 403 | envelope 结构/摘要/验签/keyId 失败 |
| LICENSE_BINDING_MISMATCH | 403 | tenant/installation/指纹绑定三元组不匹配 |
| LICENSE_TIME_ROLLBACK | 409 | 系统时间回拨超容差（保护性 SUSPENDED） |
| LICENSE_QUOTA_EXCEEDED | 403 | 导入预检：用量超 payload 配额 |

**行为约束**: HOSTED/ONPREM 模式互斥（`SMARTLIVESTOCK_LICENSE_MODE`）；试点授权仅 HOSTED + `SMARTLIVESTOCK_PILOT_LICENSE_ENABLED=true`；runtime 状态机 PENDING_ACTIVATION / VALID / EXPIRED / SUSPENDED（调度器默认每 5 分钟重验）；ONPREM 下 commerce 自助订阅端点被 `requireSelfServiceAllowed()` 拒绝（LICENSE_REQUIRED）。详见 `admin-api.md` §14。

---

## 2026-09-04 — 集成测试修正：牲畜规范值与 API Key 契约对齐

**来源**: NIX-184 双机集成测试发现（86/223 实测 + 契约与实现比对）。

**修正内容**:

| 位置 | 修正 |
|------|------|
| `app-api.md` / `open-api.md` 牲畜示例 | breed/gender 统一为 DB CHECK 约束的规范码（`ANGUS/WAGYU/SIMMENTAL/LIMOUSIN/OTHER`、`MALE/FEMALE`）；后端服务层同步做别名规范化（中文别名 → 规范码）与校验（未知值 400 `VALIDATION_ERROR`，不再 500） |
| `admin-api.md` §6 API Key 管理 | 按实现修正字段：创建响应为 `id/keyName/prefix/role/rawKey/scopes`（原 `keyId/apiKey` 为笔误）；`scopes` 接受数组或逗号串并逐个校验；限流默认 60 rpm / 20000 日；DELETE 前须先置 `disabled` |
| 门户 `POST /portal/keys` | 创建响应补回一次性 `rawKey`（此前响应丢失密钥明文，key 创建后不可获得） |

---

## 2026-09-16 — NIX-214 设备配置规则管理（admin 端点）

**来源**: 设备开通向导 TB profile 白名单由硬编码改为平台级配置（NIX-214）。

**新增**:

| 位置 | 内容 |
|------|------|
| `admin-api.md` §15 | `DeviceProfileRuleAdminController` 5 端点（列表/创建/更新/删除/TB 配置透传），权限 platform_admin+b2b_admin，表 `device_profile_rules`，种子迁移 V20260916100000 保持现行白名单行为不变；写操作审计 `DEVICE_PROFILE_RULE_*` |
