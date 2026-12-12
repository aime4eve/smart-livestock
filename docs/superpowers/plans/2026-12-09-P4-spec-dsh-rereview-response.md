# P4 规格 dsh 复审 · 修复记录（第二轮，2026-12-09）

- 复审报告：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview.md`（PASS_WITH_FIXES；18 CLOSED / 5 PARTIAL / 12 新 Findings）
- 本记录：对 5 条 PARTIAL 与 N1–N12 的处置 + 复验证据。未开始编码，未部署，未连库。
- 结论：5 条 PARTIAL 与 N1–N12 均已处置；无遗留 Blocker/High。可进入计划评审；编码仍需用户确认。

## 1. PARTIAL 闭环

| ID | 未清项 | 处置 |
| --- | --- | --- |
| H1 | 循环依赖未写；removeBoundary/deleteZone/siteId/shape 无 Task 承接 | plan T1 写 `SiteApplicationService → FenceApplicationService → SiteRepository`；spec §8.6 仅列新建/扩展类，依赖方向在 plan 与 spec §14 顺序表；T3 接 remove-boundary/ZONE_DELETED 重载/硬删拒绝；T5 接迁移端点；T2b 接几何合法性；T3 不涉及 |
| H4 | §4–§10 仍有 13 处正文文案无 key | §11.8 增 25 个 key（S2 pills、边界副标题、徽标短文案、来源标签、顶点数、图例、设置标题、重叠值、移除并降级、新增相邻、更改、四种来源页签）；`fenceSiteZoneSummary` 保留 S4 用法，S2 改用专用 pill keys |
| M7 | 硬编码 `默认场区` 未列；en 无目标列 | §11.0 增第 11 行 `FenceApplicationService.java:173` → `默认围栏预警区域`，存量名称不改；术语表增 `en（目标）` 列（10 个 properties key + 硬编码行） |
| M9 | 仍有“ZONE_DELETED 或复用 FENCE_DISABLED”“或服务端强制 false” | §7.5 固定 `ZONE_DELETED`；§8.6 固定三级农场 `deleteAlerts=true` 返回 400；规范不再出现“或复用/或强制” |
| M11 | 仍有“是否落库由 API 决定”；fenceSiteNotes 自相矛盾 | §7.1 改为“本版明确不落库、不出 key”；保留 `fenceSiteNotes` 仅作输入框标题，不表示持久化；§15.1 已定 |

## 2. 新 Findings 处置

| ID | 处置 |
| --- | --- |
| N1 | 交互版 `zoneDraft` 拆分 `formMode` 与 `participation`；标题/面包屑/更改入口用 `formMode`，参与三态用 `participation`；`saveZone` 同步；O4 与「编辑区域」标题恢复可达（专项 7 断言 PASS） |
| N2 | spec §8.2 增 `PUT /fences/{fenceId}/site`（siteId+expectedVersion、同 farm、新边界完整包含、告警重算）；§7.6 增迁移规则；§8.6 增 `FenceApplicationService.updateSite`；plan T5 承接；交互版 `saveZone` 迁移时从原 Site 移除、加入新 Site（专项 7 断言 PASS，无重复） |
| N3 | 交互版 S-H 改用 `lineIntersectInfinite`（去掉裁剪边 segment 范围判断）；覆盖/正方形/三角用例（5 断言 PASS）；spec §7.2 规定生产必须用 JTS Intersection |
| N4 | 交互版 `zoneInsideBoundary` 增加边交叉检查并新增 `crossing` 状态（4 断言 PASS）；spec §7.2 改为生产完整几何包含（JTS contains/within），顶点判定仅原型演示；A06 增凹口反例；§11.8 增 `fenceZoneCrossing` |
| N5 | 见 H4：§11.8 补齐 24 key；S2 pills 使用 `fenceSitePill*`，S4 保留 `fenceSiteZoneSummary` |
| N6 | §11.9 增 15 行错误文案（12 新增 + 3 现有/改术语）；§8.6 增创建/更新几何合法性校验（≥3、非自相交、面积>0，JTS isValid），plan T2b/T5 落地 |
| N7 | plan T1 依赖方向；T3 增 remove-boundary/ZONE_DELETED 重载/硬删拒绝/adjacency 清理；T5 增迁移端点；T2b/T5 增几何合法性；T13 不变 |
| N8 | §7.5 `SITE_CHANGED` 改为“P2 设计定义；当前代码未写入，P4-T6 写入并重基线”；plan T6 增写入断言；删除“或复用/或服务端强制”措辞 |
| N9 | O8 删除“无边界未勾选/越界仍点保存”两行与对应 key；注明 AppBar/底部禁用时点击无操作，函数内部防御性 toast 不可达、不纳入 UI 验收 |
| N10 | 静态 S2 与交互 S2 均增「已用 3/20」；spec §8.5/§15.1 统一为“管理列表说明卡下方”；A14b 有视觉基准 |
| N11 | spec S6「修改 ›」改「更改 ›」；§11.8 增 `fenceZoneChangeBasic`；静态 S4「参与 2」改「参与 1」；静态 S5c 摘要改「更改 ›」 |
| N12 | plan T9 拆 T9a/T9b/T9c；T11 改 1.5h 参数化；T12 改 2h 并写远程集成测试命令；T8 拆 T8a/T8b；T2 拆 T2a/T2b；几何算法单测挂 T9b/T12 |

## 3. 复验证据

- HTML 标签平衡：静态/交互 errors 0。
- 交互版 `node --check`：OK。
- 交互断言：
  - 主流程 27 PASS；
  - 无边界/GPX/删除约束 18 PASS；
  - 参与三态 13 PASS；
  - 多边形 14 PASS；
  - AppBar 4 PASS；
  - O4 迁移/编辑态 7 PASS；
  - 裁剪几何 5 PASS；
  - 凹边界 crossing 4 PASS；
  - 合计 92 PASS / 0 FAIL。
- 指纹：
  - 静态 `b2c77f49c49c3d411ed314e4bf3cc7b6bf50e2c45e72b0fc080d14b24f9f4d17`
  - 交互 `0d8bcc0936f93cb462510d4959b7ce743e9c0c94e9916944b640d742f285b35e`
  - 已写入 spec §0.7。
- §11 键表：268 key，无重复。
- 用户可见禁用词：原型 0 处；规格仅在术语表/清理说明/“现 zh”列。

## 4. 未执行

- Flutter/后端测试、precheck、远程集成：无业务代码改动，123 testbed 未访问。
- 交互原型未覆盖：手机轨迹、O3 GPX 弹层、凹边界 UI 点击（函数级已测）、无权限态真实角色。
- en 译文语义质量未审。

## 5. 下一步

1. 用户确认本记录、更新后的 spec/plan。
2. 可再跑一轮 dsh 复审；若通过，进入 plan 评审。
3. 编码前核对 spec §0.7 指纹与 §12 核对表。
