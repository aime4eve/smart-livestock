# P4 实施计划 dsh 评审 · 修复记录（2026-12-10）

- 评审报告：`docs/superpowers/plans/2026-12-10-P4-plan-dsh-review.md`（FAIL；H1–H5、M1–M14、L1–L8、SI-1–SI-6）
- 用户裁决（2026-12-10）：边界缩小越界 → 后端 400；zoneCount/配额统计全部未删除行；旧 l10n 本次全部清理；审计用结构化日志。
- 本记录：计划修订 + 子步 annex；未开始编码、未部署、未连库。

## 1. High

| ID | 处置 |
| --- | --- |
| H1 S8 无 Task | 新增 T8c：S8 页面、路由、解除、O7 弹层；C9/流程 10 验收 |
| H2 依赖倒置 | T4 提到 T3 之前；T3 交付 SITE_CHANGED 入口，T6 复用（移除 T3→T6 反向依赖）；§11.9 的 nameRequired/nameExists/notFound 前移 T2a |
| H3 验证泛称 | 计划新增“P4 验证命令速查”表，按 Task 给出测试类/命令；子步 annex 每步附验证 |
| H4 粒度超标 | 新增 `2026-12-10-P4-plan-substeps.md`，17 个 Task 拆到 ≤30min 子步；T9a1/T9a2 重估 2h/1.5h |
| H5 环境阻塞未标 | 计划前置条件写明 123/GitLab/testbed/223/本机 Docker 现状；T3/T11/T12 明确 123 不可达→BLOCKED，不得标记通过 |

## 2. Medium

| ID | 处置 |
| --- | --- |
| M1 PUT 契约 | T5 增：shape 白名单、siteId/alertOnExit→400 `error.fence.invalidField`、旧 status 忽略；三处硬编码冲突文案换 `error.fence.versionConflict` |
| M2 FenceDto.mode | T5 增 |
| M3 268 ARB key | 新增 T8i18n（2h）：四批 zh/en、`flutter gen-l10n`、`flutter analyze`；排在 T8a 前 |
| M4 数据层/路由 | T8a 增 FarmScoped + `watchActiveFarmId()`；T13 增 rdr/shell 新路由登记 |
| M5 默认 bundle | T2c 写明 `messages_zh/en.properties` + `messages.properties` + 默认站点名 |
| M6 T4 400→404 | T4 改为跨 farm 404 |
| M7 T6 契约 | T6 定义 `PUT /livestock/site` `{livestockIds,siteId}`，最多 200，全有或全无；先定契约 |
| M8 T13 调用方 | T13 列五个：tab:334/834、fpage:405、form:210、wizard:192；加向导用例 |
| M9 zoneCount | T3 明确统计全部 Zone 行（含 OFF），只剩 OFF 区域删除→409 `error.site.notEmpty`，不撞 FK |
| M10 配额 | T2b 明确 409 `error.site.quotaExceeded`、全部未删除 fence 行、无部分创建 |
| M11 T8b 可达性 | T8b 先注册路由壳；最终可达性倒查移到 T13 |
| M12 T11 装配 | T11 写明复用 `FenceControllerTest` 的 Mockito+standalone MockMvc+方法安全代理；二次确认归 UI |
| M13 几何测试归属 | Java JTS 归 T12；Dart 几何归 T9b/T9c |
| M14 S1 元素 | T8a 补 S1 tiles/空态/只读标签；T10 只做图层 |

## 3. Low

- L1：T12 写明与 19 个既有失败对比。
- L2：T7 列 8 个审计事件。
- L3：T13 本次全部清理旧 l10n（用户裁决），不再保留一个版本。
- L4：T9a1/T9a2 重估 2h/1.5h，子步含基线命令。
- L5：新增 T9pre 多边形图层，排在 T9b/T9c 前。
- L6：T8b 增 O8 toast；计划加验证命令表、Task 依赖、UI 文件/Key/测试方向；子步 annex。
- L7：T0 增视觉保真准备（390×844 截图基线、C1–C21、走查工具）。
- L8：handoff 的 `P4-T1～T12` 改为 `P4-T1～T13`。

## 4. 用户裁决（SI）

- SI-1：PUT 带 siteId/alertOnExit → 400 `error.fence.invalidField`；旧 status 忽略。
- SI-2：§8.2 增 `PUT /livestock/site` 批量端点。
- SI-3：zoneCount/配额统计全部未删除行（含 OFF、停用 Site 的围栏）。
- SI-4：配额不足 409 `error.site.quotaExceeded`；管理页同一口径。
- SI-5：旧 l10n/旧路由本次全部清理，发布说明提示旧深链失效。
- SI-6：边界缩小导致子区域越界，后端 400 `error.boundary.zonesOutside`。
- 审计：结构化应用日志，不建 audit_log 表。

## 5. 产物

- 计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` P4 段重写。
- 子步：`docs/superpowers/plans/2026-12-10-P4-plan-substeps.md`（119 行）。
- 规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md` 增 SI 裁决、错误行、§14 顺序表。
- 未改原型；未跑实现测试。

## 6. 下一步

建议 dsh 做一轮**增量计划复审**（只核 H1–H5/M1–M14/L1–L8/SI 是否闭环与 Task 依赖/命令/子步），通过后再由用户批准编码。P4 分支必须等 P3 MR 合并后从 master 拉出。
