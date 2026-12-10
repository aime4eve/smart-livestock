# P4 计划增量复审 · 修复记录（2026-12-10）

- 复审报告：`docs/superpowers/plans/2026-12-10-P4-plan-dsh-rereview.md`（PASS_WITH_FIXES；N1–N13、S-1–S-5）
- 结论：2 High、5 Medium、Low 与规格问题均已处置；仅文档改动，未开始编码。
- 分支：`feat/fence-site-management-p4`，基于 P3 合并 master `e02b9494`；HEAD 为文档提交。

## 1. High

| ID | 处置 |
| --- | --- |
| N1 S1 列表主体无 Task | T8a 扩为 5 子步：S1 Site 分组卡片（边界行、区域行、参与三态徽标）、「管理 ›」入口、tiles/空态/只读标签、S2、O5/O6/配额；验证 C1/C2/C3 |
| N2 旧路由验收矛盾 | 用户裁决本次全部清理；T13 验证改为「旧路由未注册，404/统一错误页为预期」；spec §4.3 删除重定向描述，A13 同步；annex T13 同步 |

## 2. Medium

| ID | 处置 |
| --- | --- |
| N3 命令不可用 | 速查表 8 行改 `*ClassName`；T2c 改 `rg '场区|安全区域'` 并逐 key 断言；analyze 加 `--no-fatal-infos --no-fatal-warnings`；T5 补 `FenceApplicationServiceTest`，T11 补 `SiteControllerTest`；T3/T12 IT 填 `SiteHierarchyIntegrationTest`/`FenceParticipationIntegrationTest`；T7 日志路径改 `docker logs sl-dev-app-1` |
| N4 T3 越界项 | 从 T3 删除「边界 PUT 越界 400」（归 T5）；T3.4 补「三个删除用例 + deleteAlerts=true 400」验证 |
| N5 基线漏测试 | T9a1/T9a2 改用全量 `find test ... flutter test --exclude-tags=golden`；T9a2/T13 对比通过数 |
| N6 T13 范围/估时 | T13 扩为 5 子步、≤2h：结构文件（app_route/router/route_l10n/shell/rdr）、旧路由移除、五调用方、旧页面/旧测试清单、旧 l10n 清理；`fenceConflict` 保留（离线冲突）；列 6 个旧测试迁移/删除 |
| N7 UI 文件/测试目录 | 新增「P4 UI 目标目录」表：site_management、fence/geometry、site_map_layers 等 lib/test 成对 |
| M7 T6 契约 | 已写 `PUT /livestock/site` 200 上限、全有或全无；未选/停用目标 Site 的 404/400 由 T6 开工时补进契约 |
| M10 配额口径 | spec 残留 409/400 改为 409 `error.site.quotaExceeded` |
| M13 几何测试归属 | Java JTS 归 T12；Dart 归 T9pre/T9b；T2b 只做服务层用例 |
| M14 S1 元素 | 同 N1 |
| L6 UI 文件/Key | 同 N7；T8b 增 O8 toast |

## 3. Low

- N8：T11 命令补 `SiteControllerTest`。
- N9：T8c 依赖补 T8a。
- N10：T7 增 `audit.adjacency.add/remove`、`audit.livestock.siteBatch`。
- N11：计划版本 v1.4、分支字段改 P4、Task 估算说明指向 annex、§6 开放项 1/4 结案、223 表述改为「上轮 ssh 超时未复测，不作为构建机」。
- N12：T2b.1/T5.4/T13.1 拆步；annex 无验证三步补验证；Dart 几何前移 T9pre；T10.2 改为「接入 T9pre 样式」。
- N13：移除误插入 dsh 报告中的修复记录指针；plan rereview 的缩写行恢复。

## 4. 规格问题

- S-1：spec §4.3 旧路由改为「本次全部移除、404 预期」；A13 同步。
- S-2：spec 配额 409/400 → 409。
- S-3：SITE_CHANGED 改为「T3 交付入口，T6 复用」。
- S-4：删除 `alert-on-exit` 旧端点说明。
- S-5：spec 必跑命令补 `--target SiteHierarchyIntegrationTest` 与 analyze 参数。

## 5. 未执行

- 未运行后端/Flutter 测试、部署、远程集成（本轮纯文档）。
- 未再跑 dsh；按复审报告 §7，改完由主智能体逐条核对，再请用户批准编码。
