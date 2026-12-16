# #131 牲畜分配到围栏预警区域（Site）的 UI 入口——设计文档

- 日期：2026-12-16
- 议题：GitLab #131（[需求][牧场主] 牲畜分配到围栏预警区域的 UI 入口）
- 状态：**待用户确认后才编码**（feature 流程；硬约束：智能体设计的新功能未经用户明确允许不写代码）
- 分支（预留）：`feat/issue131-livestock-site-ui`（基于 master `a74d41f9`）

## 1. 现状事实（2026-12-16 探查实证）

后端"分配"端点已存在并上线（P4-T6，commit dab11e87）：

- `PUT /api/v1/farms/{farmId}/livestock/site`，body `{siteId, livestockIds[]}`，
  权限 `@PreAuthorize("hasAnyRole('OWNER','B2B_ADMIN')")`（`LivestockController.java:112-124`）；
  批量 ≤200、全有全无、逐头触发 `invalidateLivestockSiteChange`（ACTIVE 围栏告警按
  SITE_CHANGED 收口，`FenceAlertInvalidationService.java:57-66`）。
- 站点列表端点已存在且 WORKER 可读：`GET /api/v1/farms/{farmId}/sites`
  （`SiteController.java:46-53`，#124 牧工只读先例）。

真实缺口三处：

1. **无"移出站点"能力**：`siteId=null` 抛 `error.site.idRequired`；
2. **详情 DTO 缺站点名**：`LivestockDto.from()/detail()` 的 `siteName` 恒 null（`LivestockDto.java:83,123`）；
3. **Flutter 零入口**：`LivestockDetail` 模型不解析 `siteId/siteName`，页面无任何站点交互。

背景案例：2026-12-16 移动测试牲畜 666（livestock 113）绑定设备 00956906000fba16
（后 6 位 `0fba16`）后需分配 site 1 才能正常评估 v077验证围栏1（fence 22）；
UI 无入口只能走 API。牲畜 112（设备 512，EUI 后 6 位 `0fb98e`）全天未分配站点。

## 2. 方案

### 2.1 后端（小改，复用既有权限模型）

1. **移出语义**：`PUT /livestock/site` 放行 `siteId=null` = 移出。行为：
   `livestockIds` 内所有牲畜 `site_id → NULL` + 逐头 `invalidateLivestockSiteChange`；
   分配路径（非空）保持现状完全不动。≤200 上限、全有全无、OWNER/B2B_ADMIN 不变。
2. **DTO 补站点名**：`LivestockDto.from()/detail()` 填充 `siteName`（注入
   `SiteRepository`，批量一次查询避免 N+1）；字段已存在（`LivestockDto.java:34-35`），仅补赋值。
3. **修正** `LivestockController.java:108-110` 的错误 Javadoc（现写"Update livestock info"，实为 /site 端点）。
4. 无新增消息键、无迁移、无权限模型变化。

### 2.2 前端（Flutter，牧场主操作路径）

入口 A——**牲畜详情页**（单头分配/更换/移出）：

- `_LivestockInfoCard` 增加"所属预警区域"信息项：已分配显示站点名；未分配显示既有
  `fenceSiteUnassigned` 文案（i18n 键复用，不新造）。
- 管理角色（owner / b2bAdmin）该项带操作：**分配/更换** → bottom sheet 站点选择器
  （照 `zone_form_page.dart:408-467` `_changeSite` 模式：列出 ACTIVE 站点、当前站点禁选、
  选择即调用 `assignSite([id], siteId)`）；**移出站点** → 确认弹窗 → `unassignSite([id])`。
- worker：只读显示站点名，无任何操作控件（隐藏模式照 `mark_diseased_action_row.dart:34-48`）。

入口 B——**站点详情页**（批量添加）：

- 管理角色可见"添加牲畜到本区域"：bottom sheet 多选列表（复用设备绑定 sheet 的分页+搜索
  交互骨架 `livestock_detail_page.dart:636-875`），每行显示当前归属（站点名/未分配），
  确认后 `assignSite(选中的 id 列表, 本站点 id)`。
- 批量失败（后端全有全无）按整批失败提示原因（站点失效/超 200/无权限），并说明"逐条结果
  退化为整批结果"的语义——议题验收的"逐条结果"与后端全有全无冲突，本方案按整批原因展示。

权限口径：`role_permission.dart` 新增 `canAssignLivestockSite = owner || b2bAdmin`
（对齐后端既有注解；与 `canManageSites` 同口径）。

i18n：`app_zh.arb`/`app_en.arb` 同步新增 `livestockSite*` 系列（分配/更换/移出/确认/
toast/选择器标题/批量添加入口/空态提示），编码时按 arb 既有命名模式细化，`gen-l10n`
零缺失。

Controller/数据层：`livestock_detail_page` 的刷新走既有 `livestockDetailControllerProvider`
（FarmScopedAsyncNotifier，牧场切换自动重建）；站点列表数据源复用
`SiteApiRepository.loadSites()`（farmGet，已存在）。

## 3. 明确不做

- 不改后端权限模型（议题范围条款）；不做列表页多选批量（站点侧入口已覆盖批量）；
- 不改三级围栏告警计算逻辑（`invalidateLivestockSiteChange` 为既有收口路径，原样复用）；
- 不做归属历史/审计展示；不动 SQL 已有的数据。

## 4. 验收清单（议题原文逐条映射）

| 议题验收 | 实现方式 |
|---|---|
| 牧场主不调 API 即可分配 | 详情页入口 A（单头）+ 站点详情页入口 B（批量） |
| 分配后 site_id 正确、Site 计数更新 | 复用既有 PUT /site；计数随 `loadSites()` 刷新 |
| 未分配牲畜有明确提示 | 信息项空态文案（`fenceSiteUnassigned`） |
| 批量失败给结果 | 整批失败原因展示（全有全无语义，已声明差异） |
| worker 只读不可分配 | 控件按 `canAssignLivestockSite` 隐藏 + 后端 403 兜底 |
| 变更后 ACTIVE 围栏告警按 SITE_CHANGED 收口 | 复用 `invalidateLivestockSiteChange`（分配+移出都触发） |
| flutter analyze / gen-l10n 干净 | 交付门禁 |

## 5. 测试计划

后端：`LivestockControllerTest` 补 PUT /site 切片（OWNER 200 分配/移出、WORKER 403、
跨 farm 404、未知 site 失败、>200 拒绝）；`LivestockSiteServiceTest` 补 unassign
（置 null + 收口逐头触发 + 空列表拒绝）。

前端：`livestock_detail_page_test.dart` 补（owner 可见入口、worker 无入口、分配流程
repository 调用断言、移出确认流程、未分配空态）；站点选择器/批量 sheet 组件测试；
`flutter analyze` + `flutter gen-l10n` + `flutter test` 全绿。

浏览器实证（Flutter Web 连 test）：owner 分配/移出/站点计数变化/告警 SITE_CHANGED
收口各走一遍并截图；worker 只读核对。

## 6. 决策记录（本 spec 即推荐口径，等用户确认）

1. 移出 = 复用 `PUT /site` 的 `siteId=null`（不新增端点）；
2. 入口 = 牲畜详情页（单头）+ 站点详情页（批量添加）；
3. worker 只读可见站点名（站点读端点本就对 WORKER 开放）；
4. 权限 = owner + b2bAdmin（对齐后端注解）；
5. 移出同样触发 SITE_CHANGED 收口；
6. 批量"逐条结果"按整批失败原因展示（后端全有全无语义）。
