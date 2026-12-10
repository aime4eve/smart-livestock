# P4 规格 + 两套高保真 · dsh 复审报告（第二轮，只读）

- 复审提示词：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview-prompt.md`
- 上轮评审：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-review.md`（PASS_WITH_FIXES，23 条）；作者修复记录：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-review-response.md`
- 被评版本（与规格指纹行一致）：
  - 规格 `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`（1335 行，下文 spec:N）
  - 静态原型 `docs/prototypes/fence-site-hierarchy-prototype.html`（720 行，static:N），sha256 `7e529e1a0387a71baff867d62ff852f4fea8f0b9e4483c0dd58831d51c866740`
  - 交互原型 `docs/prototypes/fence-site-hierarchy-interactive.html`（1225 行，int:N），sha256 `221f3c9d9ac8f72ab314d8c8ec32be208057a938f3bcbf1de4dd72efa66bcdf8`
  - 计划 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`（461 行，plan:N），P4-T1～T13 在 plan:285-346
- 工作区 `.worktrees/fence-three-level-alert-p2`，分支 feat/fence-gps-quality-p3，HEAD 94d6ecee。全程只读：未改任何被评审文件、未部署、未连库、未提交；本会话在仓库内的唯一写入是本报告。
- 方法：提示词 §4 的五组命令全部实际执行；交互原型用 Playwright（headless Chromium，390×844）实际点走 22 条流程 87 项断言，上轮 12 条流程全部包含在内。脚本与日志在仓库外的临时目录：`/tmp/p4flows/run_v2.py`、`/tmp/p4rr/flows_v2.final.log`、`/tmp/p4rr/clip_metrics.log`、`/tmp/p4rr/cmd.log`。
- **引用约定**：『』内 = 规格或原型用语，**尚未实现，非界面文案**；`反引号` 内 = key 名、代码符号或路径。本文不给操作指引，不引用任何现有界面文案。
- **修复记录**：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview-response.md`（第二轮处置 + 92 条交互断言复验）。
- 独立性：所有判定来自本会话自己定位到的行和自己跑出的结果；作者修复记录里的“已处置”“76 条断言 PASS”只作为被核对的说法，不作为证据。

## 1. 结论

**PASS_WITH_FIXES（无 Blocker）。**

| 问题 | 回答 |
| --- | --- |
| 上轮 23 条是否逐条真实闭环 | **18 条 CLOSED，5 条 PARTIAL，0 条 OPEN。** PARTIAL 的是 H1、H4、M7、M9、M11，都属于“主体已改、根因或残留未清”：H4 仍有 13 处正文文案没有 key；M7 漏了代码里硬编码的站点默认名；M9、M11 各剩一两句“或复用/待定”的措辞；H1 的新建清单已真实，但计划没有承接其中 3 行 |
| 修复是否引入新矛盾 | **有。** 3 处由修复直接产生：O8 里两条“仍点保存”的 toast 在 M14 之后成为不可达路径（N9）；新补的 fenceSiteZoneSummary 与 S2 实际文案格式对不上（N5）；`SITE_CHANGED` 被写成“P2 既有”，代码里 0 处写入（N8）。另有 4 条与修复无关但此前未被点到的 High：交互版区域表单的字段冲突使 S6 标题错误、O4 不可达（N1）；区域迁移没有后端契约（N2）；裁剪算法在演示数据上可复现算错（N3）；包含判定只看顶点，凹边界下会放过越界区域（N4） |
| 是否可以开始 P4 plan 评审 | **可以**，但须把 N2、N6、N7 作为计划修订输入一并评审 |
| 是否可以开始编码 | **不可以。** N1–N4 四条 High 闭环并经用户确认前不编码（AGENTS.md §3 硬性规则）；本轮是只读复审，不授予编码 |

## 2. 闭环矩阵（23 条）

判定标准按提示词 §2：CLOSED = 修复点可定位且与规格、另一套原型、计划一致；PARTIAL = 只改了声明、只改了一侧，或仍有可复现矛盾；OPEN = 未改或改错。

| ID | 原问题（摘要） | 作者声称 | 独立证据 | 判定 |
| --- | --- | --- | --- | --- |
| H1 | 不存在的类被写成“沿用”；工作量低估 | §8.6 改为可复用/必须新建清单；plan T1–T6 重估 | spec:725-746 逐个核对，“可复用”里的 6 个类均真实存在（源文件路径见 §4“可复用类存在性”）；`SiteRepository` 现有 7 个方法与 spec:727 逐字一致（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repository/SiteRepository.java`）；spec:738 写明注入 `SiteRepository`；spec:741 写明 save/delete/findPairs/deleteBySiteId；规格全文 `FarmResourceAccessGuard` 0 处；plan:285-314 工时为 45min/2h/2h/1h/1.5h/1h，无 ≤30min。**未清**：规格与计划都没有循环依赖说明（各 0 处）；spec:743 的 removeBoundary/deleteZone、spec:746 的 siteId/shape 白名单在 P4-T1～T13 里没有承接任务 | PARTIAL |
| H2 | 计划未同步 T5/T13/术语 | T5 改参与三态端点；新增 T13；术语替换 | plan:305-310 T5 为 `PUT /fences/{id}/participation`，`/alert-on-exit` 只在 plan:308 作为“被取代”出现；plan:342-346 T13 覆盖 S1 移除新增/编辑/删除、旧路由重定向、死 l10n 清理；计划全文“场区”0 处 | CLOSED |
| H3 | PUT 缺角色注解 | §8.5/§8.6/A14 写明；plan T1/T11 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java:159` 的 PUT 确无注解（同文件 :78、:104、:119、:136、:215 都有）；spec:720 列为 P4 必修；spec:745；spec:1255 A14 含 B2B_ADMIN 直连 200 但前端无入口、WORKER 直连 403、跨 farm 404/403；plan:287、plan:334-337 | CLOSED |
| H4 | §11 键表缺 12+ 组 | §11.7 补 15 个 key | spec:1156-1187 实际新增 28 行；28 个 zh 里 27 个在两套原型中逐字命中（逐行脚本比对，唯一未命中见 N10）；总 key 255 个（ARB 245 + properties 10）无重复，ARB en 无空值。**未清**：规格 §4–§10 仍有至少 13 处独立文案匹配不到任何 key（清单见 N5） | PARTIAL |
| M1 | 无边界确认服务端无法判定 | 删除 error.zone.boundaryMissing，请求体不带确认字段 | spec:709 明确不设该错误码；该串在两套原型 0 处；流程 2b/2b3/2c 实测：未勾选时底部与 AppBar 保存均禁用，勾选后恢复并可保存 | CLOSED |
| M2 | 静态 S4 相邻副文案不一致 | 改为长句 | static:476 已是『已配置相邻关系，跨入按预警区域转移』；旧串『当前：与相邻隔离区相邻』三处文件均 0 处；与 spec:293-311、int:495 一致 | CLOSED |
| M3 | 静态 S2 meta 不一致 | pills 与副标题改写 | static:316-319、:332、:344 为『区域 3』『牲畜 12』『告警 2』『边界正常』『有相邻关系』『未配置相邻』；旧串『非相邻 · 跨入按异常』『与主放牧区相邻』0 处；卡片副标题 static:311/:328/:340 不含顶点数；与 spec:204-206、int:416 一致 | CLOSED |
| M4 | 静态 S1 tile/区域标题不一致 | 改为『待处理』『区域（2 个）』 | 两串在 static 各 1 处；旧串『2 个围栏』『区域（位于安全边界内）』0 处 | CLOSED |
| M5 | S1 空态“右上”矛盾 | S1 改指向『管理 ›』，补 fenceSiteEmptyMonitor | spec:186 空列表句已指向列表标题行的『管理 ›』，不再写“右上”；key 在 spec:1169，无权限变体 fenceSiteEmptyForbidden 在 spec:922；流程 17a/17b 注入空数据实测 S1、S2 空态文案各自正确 | CLOSED |
| M6 | O7 说明与规格不一致 | 采用交互版短句并补 key | spec:503-504 与 fenceAdjacencyModalNote（spec:1176）一致；流程 10e 实测弹层说明句逐字相等 | CLOSED |
| M7 | 术语清理只列 3 个 error | §11.0 扩为 10 行 | spec:894-907 列的 10 个 key 正是 `smart-livestock-server/src/main/resources/messages_zh.properties` 含“场区”的全部 10 行（:109、:110、:112、:115、:116、:118、:121、:122、:123、:283，grep 计数 10）；`Mobile/mobile_app/lib/l10n/app_zh.arb` 0 处；spec:892 写明中英同步。**未清**：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:173` 硬编码 `"默认场区"`，规格与计划均未提及；§11.0 表只有“现 zh / P4 zh”两列，没有目标英文 | PARTIAL |
| M8 | 数据表 active vs status | §8.1 改 `status(ACTIVE/DISABLED)` | spec:627；spec:76-82 三态映射写 `status` + `alert_on_exit`；与 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/entity/FenceJpaEntity.java:42` 的 `status` 列、:29 的 `alert_on_exit` 列一致 | CLOSED |
| M9 | 删除语义未对齐现有代码 | `deleteAlerts=false` 固定；各路径 resolved_type；删 Site 先删 boundary/adjacency | spec:748-755 与现有 `deleteFence(Long id, boolean deleteAlerts)`（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:302`，:318 写 `FENCE_DISABLED`）对齐；plan:295-299 同步。**未清**：spec:574 仍写『ZONE_DELETED 或复用 FENCE_DISABLED』，与 spec:587、spec:752、spec:1332 三处矛盾；spec:751『返回 400/409（或服务端强制 false）』未定 | PARTIAL |
| M10 | Site 停用级联未落到本规格 | 增加 resolved_type 总表 | spec:580-591 总表含 `SITE_DISABLED`（:589），附带动作与 `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:496`–:499 一致；`resolved_type` 列确为无 CHECK 的 VARCHAR(20)（`smart-livestock-server/src/main/resources/db/migration/V26__alert_notification_model.sql:34`），新增值不需迁移 | CLOSED |
| M11 | 备注字段交叉引用失效 | 不落库、不出 key；移除失效引用 | spec:227 已去掉“见 §11”；spec:1325、spec:1334 写明不落库。**未清**：spec:537 仍是『是否落库由 API 决定（当前建议不落库）』；“不出 key”与键表里的 fenceSiteNotes（spec:927）自相矛盾 | PARTIAL |
| M12 | 章节顺序 / C5 行数 | §11.6 移回；C5 改口径 | §11.6 在 spec:1137，§12 在 spec:1191；§15.1 在 spec:1330（文末）；C5（spec:1201）为“标题 + 5 个信息行 + 2 个按钮”，与 static:456-462 实际结构一致 | CLOSED |
| M13 | 验收缺反例 / 配额未定义 | 配额 1+N 规则；A14b；plan T2 | spec:661-662（1+N、超额整体拒绝、不部分创建）、spec:721、spec:1256；plan:292-293；后端确有 `fence_management` 配额键（`smart-livestock-server/src/main/java/com/smartlivestock/commerce/application/service/FarmFenceUsageResolver.java:20`） | CLOSED |
| M14 | AppBar 保存未随校验禁用 | 三处规格写明；交互版动态同步；静态置灰 | spec:359、spec:390、spec:412 写明同禁用（0.42、点击无操作）；int:843 的 refreshZone 每次重绘同步 AppBar；流程 2b/2b3/4c/6d/6e 实测置灰后恢复；static:567、static:609 的 AppBar 保存为 0.42，底部按钮 static:595、static:631 为 disabled | CLOSED |
| L1 | 向导删区域弹窗/toast 变体 | 短版 + 3 个 key | spec:462、spec:525；key 在 spec:1177-1179；流程 13a/13b 实测 | CLOSED |
| L2 | 8 条反馈文案无 key | 并入 O8 清单并补 key | O8 清单 spec:514-526 共 11 行，key 在 spec:1174-1187 齐全；实测 toast：2b2、4c、10f、13b、14b、15c、16c、20a、22b。附注：其中 2 条已因 M14 不可达，见 N9 | CLOSED |
| L3 | 演示数据三态矛盾 | `育肥栏` 改 `alert:false, mode:'status'` | int:266；流程 19a 实测徽标与副文案 | CLOSED |
| L4 | 交互版令牌不全 | 补 `--shadow-elev`；轨迹色改 accent | `--shadow-elev` 两套原型各 1 处；spec:876 为 `AppColors.accent (#8BA95A)`，`Mobile/mobile_app/lib/core/theme/app_colors.dart:9` 为 `Color(0xFF8BA95A)` | CLOSED |
| L5 | §12 缺 O3/O5/O8；§13 无屏号 | 增 C19–C21；A 项补屏号 | C19/C20/C21 在 spec:1215-1217；A03–A07、A12、A13 带屏号（spec:1244-1248、spec:1253-1254） | CLOSED |
| L6 | 无权限态无原型 | 静态增文字样张卡；A01 注明文字验收 | static:663 有『S1 无权限态』文字卡；spec:1242 明示文字验收、无截图基线；交互版无此态 | CLOSED |

## 3. 新 Findings（12 条，只报新问题或未闭环项）

| ID | 严重度 | 类型 | 文件:行 | 问题 | 证据 | 影响 | 建议 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| N1 | High | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:621`、`:716`、`:700` | zoneDraft.mode 一个字段承担两种含义：返回对象里先写表单模式 `mode`，又在 :622 被参与方式 `mode: zone ? zoneMode(zone) : 'status'` 覆盖，`zoneDraft.mode === 'edit'` 永不成立 | 流程 14t：从 S4 点『编辑』进入，AppBar 标题与面包屑都是『新增区域』而非规格 spec:379 的『编辑区域』；流程 14z/4a：『更改 ›』与『更改区域』不出现，O4 整条路径不可达；把 zoneDraft.mode 强制改成 `edit` 后 14z2/14a 才通过 | 规格 A16 要求 O1–O7 与交互原型一致，O4 与 S6 标题现在无法对照；照抄该逻辑的实现会丢掉编辑态 | 改交互原型：表单模式与参与方式拆成两个字段（如 formMode / `participation`），saveZone（:1199）同步改；改后重跑流程 4、14 并更新 spec:24 指纹。规格不用改 |
| N2 | High | spec + plan + interactive-prototype | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:480`、`:652`、`:746`、`:1308`；`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:308` | 区域迁移（O4）只有交互描述，没有后端契约，且三处说法互相矛盾：spec:652 的 PUT 请求体没有 siteId；spec:746 说 `UpdateFenceCommand` 接收 siteId；spec:1308 与 plan:308 说用 `PUT /fences/{id}/site`“作为实现细节”。没有任何 Task 承接 | 现有 updateFence 只改名称/顶点/形状，不能改归属（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:214`）；交互版演示里迁移后保存会把区域复制到新站点而不从原站点移除（int:1201-1204 用新站点数组配旧下标；流程 14c 结果为 `s1:z1,z2 / s2:z3,z2 / s3:z4`，同一 id 出现两次） | 实现者要么自己发明端点，要么漏掉服务端按新边界重校验与告警重算；区域重复是静默数据错误 | 改规格 §8.2：定一个端点（建议独立的 `PUT /fences/{fenceId}/site`，带 expectedVersion），写明服务端按新站点边界做包含校验、失败 400 码、迁移后触发该围栏告警重算（invalidateGeometry）、从原站点移除并加入新站点；改计划：指派给 T3 或 T5；改交互版 saveZone |
| N3 | High | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:767`、`:788`、`:789` | 凸边界裁剪的 Sutherland–Hodgman 调用的 lineIntersect 是“线段 × 线段”求交（:772 对两个参数都做了范围判断），交点落在裁剪边延长线上时返回空并被直接丢弃 | 以逐像素 even-odd 判定作独立参照（`/tmp/p4rr/clip_metrics.log`）：**演示数据可达**——手绘一个盖住整个演示安全边界的矩形后点『裁剪预览』，提示『裁剪后没有有效区域，请调整顶点』，而真实交集就是整条边界（流程 22a/22b，参照 45237 格 vs 结果 0）；同法对演示边界 B 得到空集（18-H，真值 31321）；斜跨的三角形被裁掉 16.8% 且静默通过（18-G，17952 vs 21578）；对照用例正方形被裁掉 25%（18-C，7500 vs 10000） | 任何人在演示里画一个大一点的多边形都会看到假的“没有有效区域”；按原型照搬会丢面积 | 改交互原型：S-H 内部改用裁剪边所在直线求交（去掉第二段范围判断），或直接换成熟的多边形裁剪库；补 18-C/F/G/H 四个用例作回归 |
| N4 | High | spec + interactive-prototype | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:545`、`:552`、`:553`、`:1328`；`docs/prototypes/fence-site-hierarchy-interactive.html:541`、`:794` | 规格允许凹边界（:552 给了凹边界裁剪规则），但包含判定只要求“全部顶点在边界内”（:545，交互版 :541 同）；“生产实现可替换为 JTS”是可选措辞（:553、:1328）。凹边界的裁剪兜底（内部顶点 + 边交点 + 角度排序）不是真实求交 | 凹边界用例 A（边界带凹口，区域盖住凹口）：裁剪结果 12600，真值 10800，结果里 14.5% 的面积在边界之外，而顶点判定 `vertexOnlyCheckPass=true`——按规格口径会被判为“完全位于边界内”并保存；用例 B（区域包住整个凹边界）得到空集，真值 30400（18-A/18-B） | 按规格原文实现，区域可以有一部分落在安全边界外却被判为合法，三级告警的“区域内/外”语义随之失真 | 改规格 §7.2：判定口径写明“区域的完整几何被边界多边形包含（JTS `contains`/`within`），重合为几何拓扑相等”，顶点判定只作为原型演示；裁剪写明生产必须用真实求交（JTS `Intersection`），删掉“可替换”；A06 增凹口与“边跨凹口”两个反例。交互版对凹边界改为显式提示不支持或换库 |
| N5 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:206`、`:935` 等 | H4 未清部分：13 处正文文案没有 key，另有 1 个 key 的文案格式与正文不一致（明细见下） | 脚本把 §4–§10 反引号内的中文与 §11 全部 key 做模板匹配，剩 45 处；逐条人工排除组合写法后为 13 处独立文案 | A15 要求“文案与原型逐字一致、无硬编码”，实现时只能现场造键，命名与句式会漂移 | 补键（中英）并修正 fenceSiteZoneSummary；或在这 13 处旁注明复用的既有 key |
| N6 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:693`–`:705`、`:699` | 后端错误契约不完整：§8.4 的 13 个错误码里只有 `error.fence.boundaryExists` 存在于 properties，其余 12 个既没有中英文案，也没说前端如何映射；error.fence.invalidGeometry 要求后端拒绝自相交，但现有创建/更新路径没有任何几何合法性校验，§8.6 新建清单和计划里也没有这一项 | 逐个 grep `smart-livestock-server/src/main/resources/`：仅 `error.fence.boundaryExists` 命中；isValid 只出现在 `FenceValidationReadinessChecker.java:129`（就绪度检查），`FenceApplicationService` 的创建/更新没有 | 计划 T2/T3 会漏掉文案与校验，错误路径（A18）无法验收 | 规格 §11 增一张 properties 键表（12 个新键的 zh/en，并注明哪些是新增）；§8.6 增加“创建/更新围栏时做几何合法性校验（自相交、少于 3 点、面积为 0）”；计划落到 T2/T3 |
| N7 | Medium | plan | `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:290`–`:310` | 计划没有承接规格 §8.6 的三行：`POST /fences/{fenceId}/remove-boundary` 与 deleteZone 的 `ZONE_DELETED` 重载（spec:743、spec:654-655）；`UpdateFenceCommand` 的 siteId 与 `shape` 白名单（spec:746）；区域迁移端点（见 N2）。也没有循环依赖约束 | 计划全文 `remove-boundary`、`ZONE_DELETED`、`shape` 0 处；规格与计划“循环依赖”0 处 | 子智能体按 Task 执行时这些端点会被漏掉，或被塞进不相关的 Task | T3 增补移除边界/删除区域的 resolved_type 重载与硬删拒绝；T5 增补迁移端点；T1 或 T2 写一句依赖方向：`SiteApplicationService` → `FenceApplicationService` → `SiteRepository`，包含校验放领域服务，禁止 `FenceApplicationService` 反向依赖 `SiteApplicationService` |
| N8 | Low | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:591`、`:574`、`:751`、`:537` | 总表把 `SITE_CHANGED` 写成“P2 既有”，代码里没有任何地方写入这个值；另有多处“或/待定”措辞残留 | 服务端主代码与测试 grep `SITE_CHANGED`：只在该 Javadoc 注释里出现（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/model/Alert.java:102`），0 处写入；`GEOMETRY_CHANGED` 有写入（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertInvalidationService.java:46`） | 按表实现归属变更时，要么漏掉结案原因，要么各自发明 | 要么在 T6 写明“归属变更时以 `SITE_CHANGED` 结案不再成立的告警”，要么删掉该行；删掉 spec:574 的“或复用”、spec:751 的“或服务端强制 false”、spec:537 的“是否落库由 API 决定” |
| N9 | Low | spec + interactive-prototype | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:516`、`:517`、`:359`、`:412`；`docs/prototypes/fence-site-hierarchy-interactive.html:1157`、`:1196` | O8 里“无边界未勾选”“越界仍点保存”两条 toast，与 M14 之后“AppBar 点击无操作 + 底部按钮 disabled”互斥，正常操作下触发不到 | 交互版这两句只在 saveBoundary/saveZone 内部；流程 2b2 只有直接调用函数才出现，UI 上 AppBar 无动作、底部按钮禁用 | 实现者不知道该保留提示还是保持无操作；两个 key 可能成为死键 | 二选一并三处同步：保留 AppBar 可点并弹说明 toast（推荐，用户知道为什么不能存）；或删掉这两行与 fenceZoneAckRequired、fenceBoundaryStillOutside |
| N10 | Low | spec + 两套原型 | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:721`、`:1160`、`:1335` | 配额用量『已用 X/Y』两套原型都没有画出来，且展示位置前后不一：spec:721 写“管理列表顶部/创建按钮附近”，spec:1335 写“管理列表顶部 + 创建按钮附近” | fenceSiteQuotaUsage 的 zh 在交互、静态原型命中数均为 0（§11.7 新增 28 个 key 里唯一未命中的） | A14b“管理页显示已用/上限”和 A16 截图对照没有视觉基准 | 静态 S2 补一处用量展示并定下唯一位置，更新指纹；或把 A14b 的展示部分降为文字验收 |
| N11 | Low | spec + static-prototype | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:384`；`docs/prototypes/fence-site-hierarchy-prototype.html:465` | 两处文案自相矛盾：规格 S6 摘要写『修改 ›』，交互版是『更改 ›』（int:718）；静态 S4 区域标题写『区域 3 个 · 参与 2』，但同屏三行里只有一行标『参与预警』（static:467-469） | grep：规格『修改 ›』1 处、交互版 0 处；交互版『更改 ›』1 处 | 逐字验收时必有一方不过；计数错会被照抄 | 规格 :384 改为『更改 ›』并补键；静态 :465 改为『参与 1』并更新指纹 |
| N12 | Low | plan | `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:323`、`:334`、`:338` | 工时与验证方式失实：T9 标 ≤3h；T11 对约 15 个端点 × 3 角色做正反例标 ≤30min；T12 的 CRUD/级联/相邻/归属/三态“单测与集成”标 ≤30min，且没写集成测试怎么跑；几何算法（真实求交、包含、重合容差）没有 Task 负责单测 | plan:323-328、plan:334-341；AGENTS.md §5b.2：本机无 Docker 时集成测试须走远程集成测试脚本 | 低估会导致跳过验证；几何算法无单测则 N3/N4 的问题会在实现里复现 | T9 拆三段（见 §7）；T11 改 1.5h 并写参数化用例；T12 改 2h 并写明远程集成测试命令；几何算法单测挂到 T9a 或 T12 |

**N5 明细（规格正文有、键表没有）**

1. S2 pills『区域 N』『区域 N · 参与 M』『牲畜 N』『告警 N』（spec:206；int:416）。键表只有 fenceSiteZoneSummary，文案是『{n} 个 · 参与 {m}』（spec:935），格式对不上。
2. S1/S2 副标题『安全边界 · {area} ha』（spec:180、spec:204）。
3. 徽标短文案『仅状态』（spec:183、spec:449；int:242）。键表只有带“（默认）”的 fenceZoneModeStatus（spec:994）。
4. 来源卡状态标签『已选』『已生成』『已导入』『未选择』（spec:350、spec:353；int:706-709）。现有 fenceZoneGpxSelected 是『已选择』（spec:1039）。
5. 『N 个顶点』（spec:352；int:708）。
6. 图例『越界顶点』（spec:356；int:220、int:733）。
7. 设置行标题『停用预警区域』『启用预警区域』『删除预警区域』（spec:298-299），键表只有带“？”的弹层标题。
8. 边界卡重叠行『与其他安全边界重叠约 {percent}%』（spec:281）。
9. 区域行『N 个』（spec:279）。
10. O2 确认按钮『移除并降级』（spec:466；int:1040），键表只有 S4 按钮键 fenceBoundaryRemove（spec:1077）。
11. O7 标题『新增相邻关系』（spec:502；int:515、int:969），键表只有带“＋”的按钮键 fenceAdjacencyAdd（spec:1098）。
12. S6 摘要『修改 ›』（spec:384），交互版为『更改 ›』（int:718），两边不一致且都无键（同 N11）。
13. 来源页签『设备轨迹』『手机轨迹』『导入 GPX』（spec:237、spec:349；int:450、int:729），§11 无键；现有 arb 只有『从设备轨迹生成』（`fenceTrackDraftMethodDeviceTrack`，`Mobile/mobile_app/lib/l10n/app_zh.arb:6810`），规格没说是否复用。

## 4. 已核实项

| 项 | 结果 | 怎么核的 |
| --- | --- | --- |
| 原型指纹 | 与 spec:23-24 一致 | `shasum -a 256`，值见文首 |
| 可复用类存在性 | 6 个类都有源文件 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/JpaSiteRepositoryImpl.java:1`、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/SpringDataSiteAdjacencyRepository.java:1`、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/entity/SiteAdjacencyJpaEntity.java:1`、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertInvalidationService.java:1`、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertLifecycleService.java:1`、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repository/LivestockRepository.java:1` |
| HTML 标签平衡 | 静态 0 错、交互 0 错 | 提示词 §4 第 2 组脚本 |
| 交互版 JS 语法 | `node --check` 通过 | 同上 |
| 键表 | 255 个 key 无重复；ARB 245 个 en 无空值 | 提示词 §4 第 3 组脚本 + 逐列检查（§11.0 的 10 行是三列的 properties 清理表，不计 en） |
| 禁用词 | 规格 16 处“场区/安全区域/子围栏”全部在术语表、清理说明、“现 zh”列；交互版 0 处；静态版仅 :228 的说明文字里出现“不再使用…”一句，不在样机内 | grep 逐行定位 |
| 计划残留 | `/alert-on-exit` 仅 plan:308 一处且为“被取代”；“场区”0 处；T13 在 plan:342 | rg |
| 交互流程总计 | **76 PASS / 11 FAIL / 87 项，22 条流程，JS 报错 0** | `/tmp/p4rr/flows_v2.final.log` |
| 上轮 12 条流程 | 对应断言 53 PASS / 1 FAIL（4a，由 N1 导致） | 同上，按流程号统计 |
| 新增必测 1：S5b 越界后 AppBar | 无 data-action、opacity 0.42；裁剪应用后恢复（4b/4c） | 实际拖顶点 |
| 新增必测 2：S7 缩边界后 AppBar | 同上；重置后恢复（6d/6e） | 实际拖顶点 |
| 新增必测 3：S1/S2 空态 | 各自文案正确（17a/17b） | 注入空数据后点走 |
| 新增必测 4：向导删区域 toast | 文案正确且草稿数减一（13a/13b） | 实际点走 |
| 新增必测 5：`育肥栏` | `alert:false, mode:'status'`，徽标『仅状态』（19a） | 读 int:266 + 实际渲染 |
| 其余实测通过 | 三步向导（1a–1i）、跳过边界（2a–2d）、三态切换与降级确认（3a–3c、5a–5g）、边界顶点增删与上下限提示（6a–6f）、移除边界（7a–7b）、停用（8a–8c）、删除约束与 O6（9a–9d）、相邻关系与 O7（10a–10f）、重命名（11）、取消与放弃确认（12a–12c）、GPX 导入（15a–15d）、与边界完全重合拦截与 8px 容差（16a–16c）、单站点时新增相邻的提示（20a）、无区域时编辑边界（21a–21b） | 逐条断言 |
| O4（强制进入编辑态后） | 弹层列出其他站点及边界状态、迁移后 toast 与按新边界重校验正确（14a/14b）；保存后区域重复（14c，见 N2） | 强制 `zoneDraft.mode=edit` 后点走 |
| 静态/交互一致性 | S2 pills 与副标题、S4 边界卡 5 行 + 2 按钮、S8 相邻按钮与弹层样张、S5c/S6 AppBar 置灰、§11.6 位置、§15.1 位置、C5 口径均一致 | 抽取文本对照 |
| 演示边界形状 | 三套演示边界都是凸多边形，凹分支在演示里点不到（18-demo） | 页内 isConvex |

## 5. 未运行项

- Flutter / 后端测试、precheck、远程集成测试：没有代码改动，本轮不涉及；123 testbed 未访问。
- 有头浏览器与真机：只用了 headless Chromium 390×844。
- 真实角色登录下的无权限态：原型没有该态，流程 17a/17b 的空态是注入数据得到的。
- O4 的 UI 可达性：被 N1 阻断，无法在不改页内状态的前提下点走；14a–14c 是强制进入编辑态后的结果。
- 凹边界裁剪的 UI 点击：演示数据没有凹边界，只做了函数级测量（18-A/18-B/18-D）。
- N3 的 UI 复现只做了演示边界 A（流程 22）；演示边界 B 与三角形用例是函数级测量。
- 上轮第一版断言脚本在 v1.1 原型上的结果没有采用：它的流程 2/4/6 假设 AppBar 保存始终可点，在 M14 修复后会在禁用按钮上超时，结论以本轮 87 项为准。
- 英文译文的语义质量没有审。

## 6. 最小修复集（进入 plan 评审/编码前）

1. **改交互原型**：拆分 zoneDraft 的表单模式与参与方式字段（N1）；saveZone 的迁移语义（N2）；裁剪改真实求交或直线求交（N3）；凹边界下不再用顶点判定放行（N4）。改后重跑 22 条流程，更新 spec:24 指纹。
2. **改规格**：§8.2 补区域迁移端点与语义（N2）；§7.2 把判定口径改为完整几何包含、裁剪改为必须真实求交（N4）；补 13 组键并修正 fenceSiteZoneSummary（N5）；新增后端错误码 zh/en 表并把几何合法性校验写进 §8.6（N6）；清掉“或复用/或/待定”与“P2 既有”的不实表述（M9、M11、N8）；O8 两条死 toast 定性（N9）；配额展示补原型或降为文字验收（N10）；S6『更改 ›』统一（N11）；§11.0 补“默认场区”硬编码与目标英文，并说明存量站点名的处理方式（M7）。
3. **改计划**：为移除边界、删除区域的 resolved_type 重载、硬删拒绝、区域迁移端点、几何合法性校验、后端错误码指定 Task；写一句依赖方向（N7）；T9 拆分，T11/T12 工时与集成测试运行方式写清（N12）。
4. **三者都要改的只有一处**：区域迁移（规格 §8.2、计划 Task、交互版 saveZone）。

## 7. 对计划可执行性的判断

T1、T4、T5、T7、T10、T13 可以直接拆给子智能体；T2、T3、T8 需要补范围或拆分；T9 必须拆；T11、T12 工时失实；T6 需要对齐口径。

| Task | 工时 | 判断 | 说明 |
| --- | --- | --- | --- |
| P4-T1 共享归属校验 | ≤45min | 可直接拆 | 范围清楚：requireSiteInFarm、PUT 补注解、403 用例 |
| P4-T2 Site CRUD | ≤2h | 需拆分 | T2a：Site CRUD、DTO、重名与跨 farm 反例。T2b：原子创建（边界 + 区域、配额 1+N、包含校验、几何合法性、12 个错误码文案）。2h 偏紧，且包含校验口径要先按 N4 定稿 |
| P4-T3 状态/级联/删除约束 | ≤2h | 需补范围 | 加入移除边界端点、删除区域的 `ZONE_DELETED` 重载、硬删拒绝、区域迁移（N2、N7）；级联断言需要 Testcontainers，写明用远程集成测试脚本 |
| P4-T4 Adjacency API | ≤1h | 可直接拆 | — |
| P4-T5 参与方式 API | ≤1.5h | 可直接拆 | 迁移端点若并入需加工时 |
| P4-T6 Livestock site 归属 | ≤1h | 需对齐口径 | 计划写“批量分配必做”，规格写“本规格不做 UI”，二者取一；`SITE_CHANGED` 归属见 N8 |
| P4-T7 审计 | ≤20min | 可直接拆 | — |
| P4-T8 前端 Site 列表/详情 | ≤2h | 需拆分 | T8a：S2 列表、重命名、O6。T8b：S4 详情（边界卡/区域区/设置卡）与 O1/O2/O4/O7 入口。依赖 N5 补键 |
| P4-T9 几何编辑器抽取 + 表单 | ≤3h | 必须拆 | T9a：从旧表单抽取编辑器（旧能力不降级，单独验证）。T9b：S3 向导、S5/S6 区域表单、包含/重合/裁剪。T9c：S7 边界编辑与重校验。T9a 必须先于 T9b/T9c/T10；几何算法单测挂在这里 |
| P4-T10 地图分层 | ≤1h | 可直接拆 | 依赖 T9a |
| P4-T11 鉴权/角色测试 | ≤30min | 工时失实 | 约 15 个端点 × 3 角色正反例，建议 1.5h 并参数化 |
| P4-T12 层次测试 | ≤30min | 工时失实 | 集成测试需 Testcontainers，本机无 Docker 时走远程集成测试脚本；建议 2h |
| P4-T13 入口切换/旧路由/清理 | ≤1h | 可直接拆 | — |

依赖顺序不变：T1 → T2/T3/T4/T5 → T6 → T8/T9/T10 → T11/T12 → T13。

## 8. 机械门禁

- 命令：`python3 -I tools/verify_claims.py docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview.md`
- 结果：**18 PASS / 0 FAIL**，退出码 0（2026-12-09 23:53 实际执行）。核验对象为 2 个现有 i18n 键与 16 处带行号的源码路径。
- 写法约定：规格里的提案键与原型/后端的代码符号尚未实现，不是界面文案，本文一律不加反引号；只有已存在于实现正本的键和路径才加反引号接受核验。
