---
id: REQ-LVS-002
type: requirement
title: 告警信息模型——归属、计数与可见性
status: accepted
version: "1.0"
scope: LVS
linear:
  - "docs/program#12"
updated: 2026-12-05
---

# REQ-LVS-002 告警信息模型——归属、计数与可见性

## 背景

同一批测试（v1.0.0-b780，2026-11-27 至 12-04）在告警上暴露了四个互不相同的表象，但代码核查显示它们是同一个结构问题的四种形态：

- **三套计数口径并存**：导航角标走 `AlertApplicationService.getAlertSummary`（按告警条数，10s 缓存）；告警工作台走 `AlertWorkbenchService.groupKey`（`kind:assetId:active|resolved`，**按资产聚合一行**）；旧列表走 `listByFarmPaged`（按条分页）。于是出现「角标 2 / 列表 1 行」（`l3#77`）。
- **归属字段不完整**：`listByFarmPaged` 只有 `fenceId` 过滤，**没有 `livestockId`**。牛维度的告警页只能拿牧场级列表再过滤，漏过即「别的牛的告警」（`l3#74`）。
- **可见性绑定在处置权限上**：`alert_workbench_detail_sheet.dart:802` 的「牛详情」入口与稍后动作共用 `canHandleAlert` 门控；围栏详情卡的活跃告警是纯展示、整卡操作区被管理权限包住，牧工无任何入口（`l3#34`、`l3#74`）。
- **AI 视图跨主体兜底**：`AlertWorkbenchService.toItem` 中非牲畜行 `aiLivestockId` 取「组内第一条带 livestockId 的告警」，导致围栏行/设备行挂上某头牛的 AI 评分，行头却是围栏名（`l3#36`）。

四单已并入锚单 `docs/program#12`，本节四章即其子单划分依据。

## 目标

1. 每条告警有**唯一主归属**，且归属决定它出现在哪里；
2. 角标、工作台分桶、列表筛选的**数字同源同单位**；
3. 「能否看到」与「能否处置」是**两个权限**；
4. 评分与视图只挂在其主体上，不跨主体兜底。

## 非目标

- 不改告警生成规则（阈值、去重、升级链 `autoResolveOppositeTypeAlerts`）；
- 不改推送通道与推送去重；
- 不重写告警工作台交互（分桶仍为 immediate/field/observe/resolved）；
- 不做跨牧场/跨租户的告警聚合（farmId 仍是强边界）。

## 需求条目

### .1 归属字段

- 告警写入时确定 `assetKind ∈ {livestock, fence, device, herd}`，由字段完整性决定：`livestockId` 非空 → livestock；否则 `fenceId` 非空 → fence；否则 `deviceId` 非空 → device；都为空 → herd（farm 级）。
- 允许一条告警同时携带 `livestockId` 与 `fenceId`（例如「某牛越界某围栏」）：**主归属仍按上述顺序取 livestock**，即该告警出现在该牛的行、该牛的告警列表，以及该围栏的活跃告警计数中。
- 禁止部分填充：写入后不得出现「有 livestockId 却标成 fence 行」这类不一致。

### .2 查询过滤

`AlertApplicationService.listByFarmPaged(...)` 增加 `livestockId`、`deviceId` 过滤参数（`fenceId` 已有），并在牛详情告警区使用；牛维度只返回 `.1` 判定归属为该牛（含带该 `livestockId` 的围栏类告警）的条目。

### .3 计数口径

- **单位统一为「告警条数」**（不是行数）：导航角标、工作台三个桶、列表的未读筛选，三处必须相等（同 farmId + 同 userId + 同过滤条件下）。
- 工作台一行仍按资产聚合，但行内必须显示「N 条」，让行数 ≠ 条数这件事对用户可见。
- 「未读」定义不变：ACTIVE 且该用户无已读记录。桶的 unread 改为**条数之和**而非行数之和。
- 10 秒缓存可保留；读状态写操作（标记已读/忽略）后必须失效对应 key，避免角标落后于列表。

### .4 可见性权限

- 新增 `canViewAlert`：所有已登录角色可看（跨牧场仍由 farmId 强制隔离）；`canHandleAlert` 只控制标记已读、忽略、上报、处置等动作。
- 以下入口一律使用 `canViewAlert`，与实际处置权限解耦：工作台行点击、详情弹层「牛详情/围栏详情」导航、围栏详情卡的活跃告警区、牛详情告警区。
- 无处置权限的角色：可见、可点开、可查看证据，处置动作置灰并给一句说明（不隐藏入口）。

### .5 行语义

- AI 评分只挂在 `assetKind == livestock` 的行，`aiLivestockId = assetId`；
- 围栏/设备行不再兜底取组内第一头牛的评分，改显示「影响 N 头牲畜」（N = 该行告警涉及的 distinct livestockId 数，无则显示 farm-wide）；
- 「谁最需要关注」排行只纳入牲畜行，避免「围栏名 + 别的牛分数」的组合。

## 验收

| 编号 | 条件 | 方法 |
| --- | --- | --- |
| A1 | 角标数字 == 工作台三桶未读之和 == 未读筛选列表条数 | 造 3 条告警（2 条同牛、1 条围栏级），三处数字均为 3 |
| A2 | 牛维度列表只出现本牛归属的告警 | 两牛各 1 条，进 A 牛告警区只见 1 条；越界告警（两字段都有）在 A 牛区可见 |
| A3 | 牧工可打开围栏卡活跃告警与牛详情，处置按钮置灰 | 以 worker 角色走查两处入口 |
| A4 | 围栏/设备行无 AI 评分、显示「影响 N 头牲畜」 | 围栏行含 2 头牛告警时不显示单一分数 |
| A5 | 标记已读后角标在 1 次刷新内下降 | 标记后立即下拉刷新 |

## 关联

- 锚单：`docs/program#12`
- 子单：`l3#74`（.1/.2）、`l3#77`（.3）、`l3#34`（.4）、`l3#36`（.5）
- 追溯矩阵：`docs/traceability/`（实现后补行）
