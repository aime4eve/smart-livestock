# #126 平台管理的设备告警归档状态展示——设计文档

- 日期：2026-12-16
- 议题：GitLab #126（[需求][平台管理] 设备告警归档状态展示）
- 状态：**待用户确认后才编码**（含 Flyway 迁移，硬闸）
- 分支（预留）：`feat/issue126-device-alert-archive`（基于 master `a74d41f9`）

## 1. 前提更正（与议题描述的差异，2026-12-16 代码实证）

议题把"离线超 N 天转归档/需现场处理"当作 #125 既有口径引用，实际：

- #125（v1.0.1-b920）只落地了**解绑/删除自动 resolve**：`DeviceAlertLifecycleService`
  在解绑/删设备时把 ACTIVE 设备级告警置 `AUTO_RESOLVED`，`resolved_type` 记
  `DEVICE_UNBOUND` / `DEVICE_DELETED`；**无迁移**。
- "离线超 N 天转归档/需现场处理"明确并入 #126 且**完全未实现**：
  `docs/api-contracts/changelog.md:17`；`AlertStatus` 仅
  `ACTIVE / DISMISSED / AUTO_RESOLVED`（`AlertStatus.java:3-7`）；离线侧只有
  开/关票调度器（`DeviceOfflineAlertScheduler`，`alerts.device-offline.silence-hours=2`
  是判离线阈值，非归档阈值）。

因此本任务 = **补齐状态模型（迁移）+ 离线老化任务 + 平台查询端点 + 平台前端页**，
不是纯展示。

## 2. 方案（推荐口径，等用户确认）

### 2.1 状态模型与老化规则

- `AlertStatus` 扩展两个值：`NEEDS_ON_SITE`（需现场处理，平台运维待办语义）、
  `ARCHIVED`（已归档，纯历史）。
- 归档原因继续走 `resolved_type`（VARCHAR(20) 足够）：既有
  `DEVICE_UNBOUND` / `DEVICE_DELETED`，新增 `OFFLINE_AGING`。
- 离线老化（就地转换，不开新票）：`DEVICE_OFFLINE` 且 ACTIVE 的行，静默时长超阈值时
  就地转换——默认 **7 天 → NEEDS_ON_SITE**，**30 天 → ARCHIVED**（可配：
  `alerts.device-offline.needs-attention-days` / `archive-days`，env
  `ALERTS_DEVICE_OFFLINE_NEEDS_ATTENTION_DAYS` / `_ARCHIVE_DAYS`）。
- **N 天数为产品决策，默认 7/30 天待用户确认或改值。**
- 迁移：新 Flyway `V20261216xxxxxx__alert_archive_status.sql`——
  `ALTER TABLE alerts MODIFY status` 枚举约束重建（`V26__alert_notification_model.sql:64-65`
  的 `chk_alerts_status` 先 DROP 再重建，纳入新状态）；无列新增
  （`resolved_at` 复用为归档时间）。
- 牧场主侧零变化：`getAlertSummary` 只把 ACTIVE 计入 activeTotal
  （`AlertApplicationService.java:171`），新状态天然不计入；工作台 resolved 桶只显当天，
  历史归档本就不可见——维持现状。NEEDS_ON_SITE 也不计入牧场主 ACTIVE（平台运维待办）。

### 2.2 后端平台查询

- 新增 `GET /api/v1/admin/device-alerts`：类级
  `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`（照 `DeviceAdminController` 模式）；
  筛选：status（ACTIVE/NEEDS_ON_SITE/ARCHIVED/ALL）、tenantId、farmId、deviceId、
  类型（设备级五类）、分页。
- 新增 `GET /api/v1/admin/devices/{deviceId}/device-alerts`：单设备历史（含归档）。
- 行内字段 join `devices`：`dev_eui`（前端截后 6 位展示）、`last_online_at`、
  `deleted_at`；告警行含 `resolved_type`（归档原因）、`resolved_at`（归档时间）。
- 需要新建跨租户查询方法（现有告警查询全部 farm-scoped）：按筛选可选租户/牧场过滤，
  PLATFORM_ADMIN 无 TenantContext 约束（既有 admin 模式）。
- 顺手修（小型同类遗留，按用户 2026-12-05 裁决随单处理）：`B2bController.java:69-71,122-124`
  统计用 V26 已废弃的 `PENDING/ACKNOWLEDGED` 状态，恒为 0——改为现役状态口径。

### 2.3 前端（Flutter 平台管理后台）

- 新路由 `platformDeviceAlerts('/admin/device-alerts')`（`app_route.dart`）；
  platformAdmin 守卫已放行 `/admin/*`（`app_router.dart:122-127`），**b2bAdmin allowlist
  不加入**（议题范围=平台管理员）。
- `_PlatformAdminShell` 侧栏新增入口（`main_shell.dart:268-375` icon 列表）。
- 新页面 `features/admin/device_alerts/`：
  - 状态筛选芯片（进行中 / 需现场处理 / 已归档 / 全部）+ 租户/牧场/设备筛选；
  - 行内：设备名 + **EUI 后 6 位**、告警类型、状态、归档原因（resolved_type → l10n）、
    归档时间、最后在线时间；
  - 设备维度历史：行点开或独立设备告警页（走 `/admin/devices/{id}/device-alerts`）。
- 前端 Device 模型补 `lastOnlineAt` 解析（后端 `DeviceDto` 已有该字段，前端模型缺）。
- i18n `app_zh.arb`/`app_en.arb` 同步新增 `deviceAlertArchive*` / `adminDeviceAlerts*` 系列。
- 平台端点非 farm-scoped：用 ApiClient 普通-get（不是 farmGet），平台管理员无 activeFarmId
  依赖，不受牧场切换刷新规则约束。

## 3. 明确不做

- 不改牧场主/牧工告警入口与计数（议题范围条款）；
- 不动 #125 解绑/删除收口路径（`DEVICE_UNBOUND`/`DEVICE_DELETED` 语义不变）；
- 不动 SHADOW/ENFORCE；不注入/不改历史告警数据（307/`0fba16` 的存量 AUTO_RESOLVED 行
  保持在 resolved 语义内，其展示归属由状态筛选覆盖）；
- B2B_ADMIN 不放行本页（议题只提平台管理员）。

## 4. 验收（议题原文逐条映射）

| 议题验收 | 实现方式 |
|---|---|
| 平台管理员能筛选已归档/需现场处理 | 状态筛选芯片 + admin 端点 status 参数 |
| 307（`0fba16`）这类已解绑设备残留告警出现在归档视图而非牧场主 ACTIVE 视图 | DEVICE_UNBOUND 行 status=AUTO_RESOLVED → 归档/历史筛选可见；牧场主 ACTIVE 天然不含 |
| 归档原因、时间、最后在线、EUI 后 6 位可见 | 行内四字段 |
| 与 #125 状态口径一致，无重复计数 | 同一 `resolved_type` 模型；`getAlertSummary` 不改 |

## 5. 测试计划

后端：

- 老化任务单测：**测试自推进时间**（注入 Clock，防真实时钟短窗口 flake）——
  静默 7 天→NEEDS_ON_SITE、30 天→ARCHIVED、幂等（重复扫描不重复转换）、
  非 DEVICE_OFFLINE 类型不受影响、解绑原因行不被老化覆盖。
- MockMvc 切片：PLATFORM_ADMIN 200 / OWNER、B2B_ADMIN、WORKER 403；筛选与分页参数。
- 迁移：`remote-integration-test.sh` 全新库 schema validate + fixture CHECK 对账（强制）。
- `B2bController` 顺手修的回归断言。

前端：页面组件测试（筛选芯片、行字段渲染、EUI 后 6 位截取）、路由守卫测试
（platformAdmin 放行 / b2bAdmin 拒绝）、`flutter analyze` + `gen-l10n` + `flutter test`。

浏览器实证（Flutter Web 连 test）：platform_admin 筛选三态、307/`0fba16` 归档视图、
牧场主侧 ACTIVE 无变化，截图留证。

## 6. 决策记录（本 spec 即推荐口径，等用户确认）

1. 两状态 `ARCHIVED` + `NEEDS_ON_SITE`，原因走 `resolved_type`；
2. 阈值默认离线 7 天→需现场处理、30 天→已归档（**可改，待拍板**）；
3. 老化就地转换 DEVICE_OFFLINE 行，不开新票；
4. 仅 PLATFORM_ADMIN（b2bAdmin 不放行）；
5. 入口挂平台管理侧栏新条目；
6. NEEDS_ON_SITE / ARCHIVED 均不计入牧场主 ACTIVE；
7. 顺手修 B2bController 废弃状态统计（小型同类遗留）。
