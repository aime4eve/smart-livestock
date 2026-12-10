# P4 规格 + 两套高保真 · dsh 复审报告（第三轮，只读）

- 复审范围：核对上轮 5 条 PARTIAL（H1、H4、M7、M9、M11）与 12 条新发现（N1–N12）是否真实闭环，并检查修复有没有引入新矛盾。
- 上轮评审：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview.md`；作者处置记录：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview-response.md`（65 行，下文 response:N）
- 被评版本（与规格指纹行 spec:23-24 一致）：
  - 规格 `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`（1400 行，下文 spec:N）
  - 静态原型 `docs/prototypes/fence-site-hierarchy-prototype.html`（722 行，下文 static:N），sha256 b2c77f49c49c3d411ed314e4bf3cc7b6bf50e2c45e72b0fc080d14b24f9f4d17
  - 交互原型 `docs/prototypes/fence-site-hierarchy-interactive.html`（1265 行，下文 int:N），sha256 0d8bcc0936f93cb462510d4959b7ce743e9c0c94e9916944b640d742f285b35e
  - 计划 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`（483 行，下文 plan:N），P4-T0～T13 在 plan:279-368
- 工作区 `.worktrees/fence-three-level-alert-p2`，分支 feat/fence-gps-quality-p3，HEAD 94d6ecee。全程只读：没有改任何被评审文件，没有部署、连库、提交；本会话在仓库内的唯一写入是本报告。
- 方法：交互原型用 Playwright（headless Chromium，390×844）实际点走 28 组流程共 108 项检查，上轮 22 条流程全部包含在内，结果 101 PASS / 7 FAIL，JS 错误 0。裁剪算法的“真值”用逐格栅格化（1 格 = 1 px²）独立求交得到，不依赖原型自己的函数。规格、计划、两份 properties、ARB 全部用脚本逐行比对。脚本与日志在仓库外：`/tmp/p4flows/run_v3.py`、`/tmp/p4r3/flows_v3.json`、`/tmp/p4r3/flows_v3.log`。
- **引用约定**：『』内 = 规格或原型用语，**尚未实现，非界面文案**；其中写成“（Site 名）”的地方原文是 Site 名称占位。`反引号` 内只放已存在于实现正本的 key、路径和命令。本文不给操作指引。
- **口径更正**：上轮报告结论写“23 条、18 条 CLOSED”，其矩阵实际是 24 行（H×4、M×14、L×6）、19 条 CLOSED、5 条 PARTIAL。本轮按 24 行口径，19 条已闭环项在 §2.3 每条一行。
- 独立性：所有判定来自本会话自己定位到的行和自己跑出的结果；处置记录里的“已处置”“92 条断言通过”只作为被核对的说法，不作为证据。
- **修复记录**：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-rereview2-response.md`（R-01～R-14 处置 + 96 条交互断言复验）。

## 1. 结论

**PASS_WITH_FIXES（无 Blocker、无 High）。**

| 问题 | 回答 |
| --- | --- |
| 上轮 5 条 PARTIAL 是否闭环 | **5 条全部 CLOSED**，0 条 PARTIAL，0 条 OPEN |
| 上轮 12 条新发现是否闭环 | **12 条全部 CLOSED**，0 条 PARTIAL，0 条 OPEN |
| 修复有没有引入新矛盾 | 没有引入 Blocker/High。新增 14 条：3 条 Medium、11 条 Low。3 条 Medium 是同一类问题：规格已经写明、计划没有承接 |
| 能否开始 P4 plan 评审 | **可以。** 建议先把 R-01～R-03 补进计划再评审，否则 plan 评审会重复指出同一批缺口 |
| 能否开始编码 | 只读复审不授予编码。规格与两套原型已达到可编码质量；编码仍需用户明确批准，并建议先落 R-01～R-03 |

## 2. 闭环矩阵

判定标准同上轮：CLOSED = 修复点可定位，且与规格、另一套原型、计划一致；PARTIAL = 只改了声明、只改了一侧，或仍有可复现矛盾；OPEN = 未改或改错。

### 2.1 上轮 5 条 PARTIAL

| ID | 原问题（摘要） | 作者声称 | 独立证据 | 判定 |
| --- | --- | --- | --- | --- |
| H1 | 不存在的类被写成“沿用”；工作量低估。上轮未清：没有依赖方向说明；移除边界、删除区域、更新命令契约在计划里无承接 | spec §8.6 增依赖方向；plan T1 写依赖方向 | plan:288 写明依赖方向并禁止反向依赖；plan:305 承接移除边界端点与 ZONE_DELETED 重载。更新命令契约（spec:756）现状已满足，不需要新 Task：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/command/UpdateFenceCommand.java:11` 只有 name、vertices、color、shape、expectedVersion 五个字段，shape 白名单已存在（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:58`）。规格里的“依赖方向”只在 §14 顺序表标签（spec:1354），见 R-10 | CLOSED |
| H4 | §11 键表缺 12+ 组；§4–§10 至少 13 处独立文案无 key | §11.8 补键，覆盖全部缺项 | §11.8 在 spec:1200-1229，实际 25 行（处置记录写 24），zh、en 均无空值；25 个 zh 都能在至少一套原型中逐字定位，表面未命中的 3 条是模板字符串（int:440、int:455、int:621、int:726 的“个顶点”，int:456 与 static:408 的“重叠约 8%”，int:489、int:623、static:461、static:627 的“个”），按去掉占位符后的核心串核对通过。§11 全表 289 个唯一 key，唯一重复是 `error.fence.boundaryExists` 同时列在 §11.0（spec:918）与 §11.9（spec:1234），见 R-11 | CLOSED |
| M7 | 术语清理只列 3 个 error；漏了代码里硬编码的默认站点名；§11.0 没有目标英文 | §11.0 扩为 10 行并补 en 与代码行 | spec:906-920 共 10 个 properties key 加 1 行代码。10 个 key 正是 `smart-livestock-server/src/main/resources/messages_zh.properties` 含禁用词的全部 10 行（第 109、110、112、115、116、118、121、122、123、283 行），ARB 与英文 properties 均 0 处；代码行 spec:920 对应 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:173`；强制句在 spec:904 | CLOSED（规格侧；计划承接见 R-01） |
| M9 | 删除语义未对齐现有代码；“ZONE_DELETED 或复用 FENCE_DISABLED”；硬删返回码未定 | 固定 deleteAlerts=false；各路径 resolved_type；三级农场拒绝硬删 | spec:575 写明 ZONE_DELETED；spec:761 写明三级农场对硬删请求返回 400；spec:762-764 写明三条路径各自的 resolved_type；全文“或复用”0 处、“服务端强制”0 处；plan:305 同步 | CLOSED |
| M11 | 备注字段交叉引用失效；“不出 key”与 fenceSiteNotes 自相矛盾 | 明确不落库、不出 key；key 改作输入框标题 | spec:536 写明本版不落库、不出 key；fenceSiteNotes（spec:940）的 zh 是『备注（可选）』，是输入框标题；全文“由 API 决定”0 处 | CLOSED |

### 2.2 上轮 12 条新发现（N1–N12）

| ID | 原问题（摘要） | 作者声称 | 独立证据 | 判定 |
| --- | --- | --- | --- | --- |
| N1 | High。交互版一个字段同时承担表单模式与参与方式，编辑态永不成立，O4 整条路径不可达 | 拆成两个字段 | 流程 14z/14t：从 S4 的『编辑』进入，标题与面包屑为『编辑区域』，出现『更改 ›』。流程 23a/23b/23c：向导上下文的草稿编辑 toast 为『区域已添加（随预警区域提交）』并回到第 3 步；新建态不出现『更改 ›』，只显示『入口已确定』；保存 toast 为『区域已保存』 | CLOSED |
| N2 | High。O4 迁移没有端点契约与规则 | 补端点行、§7.6、plan T5 | spec:662、spec:597-603、plan:313-316。流程 14a/14b/14c/24a/24b/24c/24d/25a/25b/25c 实测：迁移后区域的归属、参与方式、来源都保持，不出现重复归属；目标 Site 没有边界时出现『所属预警区域未配置安全边界，本次不做包含校验。』与“知晓并继续”勾选，勾选前保存禁用、勾选后恢复；移除边界后区域保留 | CLOSED（残留两条 Low：R-05、R-13） |
| N3 | High。裁剪用延长线求交，产生错误多边形 | 改为直线求交的 Sutherland–Hodgman | 见 §4 裁剪表：凸边界 5 例与真值相差不超过 6 px²，结果没有越界格；流程 22b 在演示边界上的裁剪预览得到整个边界（8.87 ha）。凹边界仍不准，规格已限定仅作演示（R-12） | CLOSED |
| N4 | High。顶点全在内但边跨凹口被判为在内 | 增加 crossing 状态、文案与按钮 | spec:545-546、spec:550。流程 26a/26b：注入凹边界后状态文案为『区域边线穿过（Site 名）安全边界（凹口），保存已禁用。』，动作恰为『调整顶点』『裁剪预览』，底部与 AppBar 保存同时禁用；独立计算为 3 个顶点都在界内、边与边界相交、结果有 186/9519 格落在边界外。流程 27a：两端点都落在边界边上的弦同样判为 crossing。流程 21b：边界缩到与区域相等时，该区域被判受影响并禁用保存 | CLOSED |
| N5 | Medium。§4–§10 至少 13 处文案无 key | 并入 §11.8 | 同 H4：spec:1200-1229 共 25 个 key，全部能在原型中逐字定位 | CLOSED |
| N6 | Medium。后端错误码只有 key 没有文案，未落库 | §11.9 加 plan T2b | §11.9 在 spec:1234-1248，共 15 行；标“新增”的 13 个里有 12 个在两份 properties 均 0 处，第 13 个 `error.fence.deleteBlocked` 已存在（R-04）；plan:299 承接 | CLOSED（残留三条 Low：R-04、R-06、R-07） |
| N7 | Medium。几何校验、参与方式、迁移在计划里无承接 | plan T1、T2b、T3、T5 同步 | plan:286（归属校验）、plan:298（完整几何包含与几何合法性）、plan:305（移除边界、ZONE_DELETED、拒绝硬删）、plan:313-316（参与三态与迁移） | CLOSED（单条创建与更新路径的承接另见 R-03） |
| N8 | Medium。SITE_CHANGED 由谁写入不清 | 规格与 plan T6 对齐 | spec:592；plan:320、plan:322 | CLOSED（T3 的置空路径见 R-02） |
| N9 | Low。O8 清单含两条不可达提示 | 删两行与对应 key | O8 表 spec:516-526 现为 9 行；spec:512 写明不可达提示不纳入验收；流程 2b/2b2/2b3/2c/4c/6d/6e 实测禁用时 AppBar 没有动作、没有 toast | CLOSED |
| N10 | Medium。交互版缺配额行与参与计数 | 补齐 | 流程 28a：S2 依次为说明卡、配额行、3 张卡片、说明。流程 28c：S2 卡片为『区域 2 · 参与 1』与『区域 1』，没有参与预警的区域时不显示“参与”。流程 28d：S4 区域标题为『2 个 · 参与 1』 | CLOSED（数值口径见 R-08，参与 M 的定义见 R-09，配额不足态见 R-14） |
| N11 | Medium。两套原型的入口文案与规格不符 | 统一并补 key | 流程 28g：静态 S6 有『更改 ›』、没有『修改 ›』；流程 23b/25a：交互版入口文案随上下文切换；key fenceZoneChangeBasic 在 spec:1223 | CLOSED |
| N12 | Medium。工时估算不足 | 拆分 T2、T8、T9，上调 T11、T12 | plan:291、plan:296（T2a、T2b）；plan:328、plan:332（T8a、T8b）；plan:336、plan:341、plan:346（T9a～T9c）；plan:355（T11 ≤1.5h）；plan:359-362（T12 ≤2h，含远程集成测试） | CLOSED |

### 2.3 上轮已 CLOSED 的 19 条（回归面，每条一行）

| ID | 本轮证据 |
| --- | --- |
| H2 | plan:316 仍写旧端点由三态端点取代；T13 在 plan:364-368；计划全文“场区”0 处 |
| H3 | plan:287、spec:755；PUT 端点仍无角色注解（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java:159`，同文件其余写端点都有）；T11 在 plan:355-357 |
| M1 | spec:719 明确不设“无边界确认”错误码；流程 2b/2b3/2c 本轮通过 |
| M2 | static 中『已配置相邻关系，跨入按预警区域转移』1 处，旧串 0 处 |
| M3 | static 中『有相邻关系』1 处；『非相邻 · 跨入按异常』『与主放牧区相邻』均 0 处 |
| M4 | static 中『待处理』『区域（2 个）』各 1 处；『2 个围栏』『区域（位于安全边界内）』均 0 处 |
| M5 | fenceSiteEmptyMonitor、fenceSiteEmptyForbidden 各 1 处；流程 17a/17b 本轮通过 |
| M6 | fenceAdjacencyModalNote 1 处，交互版说明句 1 处；流程 10e 本轮通过 |
| M8 | spec:635-636 写 status（ACTIVE/DISABLED） |
| M10 | spec:590 有 SITE_DISABLED 行，spec:766 写明无需迁移；`smart-livestock-server/src/main/resources/db/migration/V26__alert_notification_model.sql` 第 34 行该列为无约束的 VARCHAR(20) |
| M12 | §11.6（spec:1150）在 §12（spec:1252）之前，§15.1 在文末（spec:1395）；C5 在 spec:1262 |
| M13 | spec:672、spec:731、spec:1317 |
| M14 | 流程 2b/2b3/4c/6d/6e 本轮通过；spec:512 |
| L1 | 流程 13a/13b 本轮通过 |
| L2 | O8 表 9 行（spec:518-526）；对应流程 2b2/4c/10f/13b/14b/15c/16c/20a/22b 本轮全部通过 |
| L3 | 流程 19a 本轮通过 |
| L4 | `--shadow-elev` 在两套原型各 1 处；`Mobile/mobile_app/lib/core/theme/app_colors.dart:9` 的 accent 为 0xFF8BA95A，与规格一致 |
| L5 | C19～C21 在 spec:1276-1278 |
| L6 | static:665 有无权限态文字卡；spec:1303 的 A01 写明文字验收 |

## 3. 新 Findings（14 条：3 Medium、11 Low）

| ID | 严重度 | 类型 | 文件:行 | 问题 | 证据 | 影响 | 建议 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| R-01 | Medium | plan | plan:291-368；spec:904、spec:906-920 | 术语清理没有承接的 Task | 规格写明 P4 必须把 10 个 key 的中英文案改掉（spec:904），计划全文“术语”“§11.0”“场区”均 0 处；plan:299 只承接 §11.9 的新增错误码。这 10 条文案已随 P2 合入 master | 进入编码后用户仍会看到“场区”，A15 与术语裁决无法达成；T13 只清理前端 l10n | 改计划：在 T2b（或新增一个 ≤30min 的 Task）写明按 §11.0 修改 10 个 key 的 zh、en，并在 T11 加断言 |
| R-02 | Medium | plan | plan:292-293、plan:303、plan:320；spec:654、spec:754、spec:765 | T2a、T3 依赖排在 T6 才交付的方法；T3 的牲畜置空没有写 SITE_CHANGED | 列表 DTO 的 livestockCount（T2a）、删除约束 livestockCount 为 0 与停用置空（T3）都需要按 site 查询、计数、清空；规格 spec:754 把这三件事与批量分配一起归到 T6，计划 plan:320 也在 T6。现有 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repository/LivestockRepository.java` 没有任何按 site 的方法。T3（plan:303）只写“牲畜 site_id 置空”，没有 spec:592 要求的 SITE_CHANGED 与重基线 | 串行执行时 T2a、T3 要么临时加方法、T6 再改一遍，要么无法验证；停用 Site 改了牲畜归属却不重基线，留下与 P2 相同的缺口 | 改计划：把三个 Repository 方法前移到 T2a，T6 只做端点与批量分配；T3 写明置空后写 SITE_CHANGED 并触发重基线，验证项加断言 |
| R-03 | Medium | plan | plan:296-306；spec:660、spec:753、spec:767 | 单条创建与更新路径的规格要求没有承接的 Task | POST /fences 需要新增 alertOnExit 入参（现有 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/command/CreateFenceCommand.java:18` 没有）、Boundary 拒绝该入参、Zone 包含校验、配额预检、自相交与面积校验；更新路径同样要补几何合法性（spec:767 写“创建/更新围栏时”，并指定“T2/T3 落地”）。计划里 T2b 只写 POST /sites（plan:297-298），T3（plan:303-305）没有任何几何字样；spec:753 列出的 createBoundary、createZone、updateGeometry、deleteZone、deleteBoundary 在计划全文 0 处。现有 validateVertices（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:360`）只检查顶点数不少于 3 | 单条创建与更新端点现有 4 个调用文件：`Mobile/mobile_app/lib/features/fence/data/fence_api_repository.dart:31`、`Mobile/mobile_app/lib/features/pages/fence_form_page.dart:962`、`Mobile/mobile_app/lib/features/farm_creation/presentation/wizard_step_fence_drawing.dart:195`、`Mobile/mobile_app/lib/features/offline_fences/data/fence_sync_service.dart:106`。T9b 的新表单对接时，参与方式入参与包含校验无人实现；更新路径仍可写入自相交多边形 | 改计划：T2b 写明同时覆盖 POST /fences 单条创建；T3 或 T5 增加“更新路径几何合法性”；把 spec:753 的五个方法名分配到具体 Task，并把 spec:756 标注为现状已满足 |
| R-04 | Low | spec | spec:1248；`smart-livestock-server/src/main/resources/messages_zh.properties:272` | `error.fence.deleteBlocked` 标为“新增”，实际已存在且文案不同 | 现有 zh 为“围栏删除失败：仍有关联数据阻止删除，请刷新后重试”，§11.9 的目标 zh 为“围栏仍被引用，无法删除” | 实现者可能在同一份 properties 里写出重复 key，或在不知情的情况下改掉旧删除路径的提示 | 改规格：状态改为“现有（改文案）”，并说明旧删除路径是否一并改 |
| R-05 | Low | spec | spec:600-603、spec:702-715 | 迁移的三个失败分支没有进错误表 | §7.6 只写跨 farm 与未知 Site 返回 404、越界返回 400；目标 Site 已停用、Zone 与新边界重合没有写规则（`error.fence.siteNotFound` 的目标文案含“或已停用”，但规则句没有）。版本冲突 409（spec:603）与 `error.fence.siteNotFound`、`error.fence.deleteBlocked` 都不在 §8.4 表内；现有冲突提示是硬编码中文（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:219`）；spec:603 要求的前端提示在 §11 没有 key | 已停用的目标 Site 可能被实现成 400 而不是 404；版本冲突的前端提示无 key 可用，违反 A15 | 改规格：§7.6 补两句，§8.4 补三行，§11 补版本冲突提示的 key（或声明沿用通用刷新提示） |
| R-06 | Low | spec | spec:710、spec:545 | “文案同 §7.2”与 §11.9 对不上 | §7.2 的越界文案带顶点数与 Site 名（spec:545），§11.9 的服务端 zh 是固定文案『区域未完全位于安全边界内』 | 两处都要求“逐字一致”时无法同时满足 | 改规格：删掉“文案同 §7.2”，注明服务端使用固定文案 |
| R-07 | Low | spec | spec:708、spec:767 | 顶点数不足对应两个错误码 | spec:708 把少于 3 个顶点映射到 `error.fenceTooFewVertices`，spec:767 把“顶点不少于 3”并入 invalidGeometry | 同一失败有两种提示，T11 的反例用例无法确定断言对象 | 改规格：spec:767 写明少于 3 个顶点仍用 `error.fenceTooFewVertices`，invalidGeometry 只用于自相交与面积为 0（§11.9 的 zh 已是此含义） |
| R-08 | Low | spec 与两套原型 | spec:672、spec:731、spec:1386；int:425；static:306 | 配额示例值与口径矛盾 | 规则与代码都按全部围栏计数（`smart-livestock-server/src/main/java/com/smartlivestock/commerce/application/service/FarmFenceUsageResolver.java:25`）；演示数据是 3 个边界加 4 个区域（交互）或 5 个区域（静态），两套原型却都显示『已用 3/20』（流程 28b、28e） | 实现在同样数据下会显示 7/20；硬规则 6 虽然不核对示例数值，但示例值与原型自身的数据都对不上，容易被照抄进测试夹具或验收说明 | 改两套原型并更新指纹：改为『已用 7/20』与『已用 8/20』，或在 §12 注明该数值仅为示意 |
| R-09 | Low | spec | spec:206、spec:287、spec:654、spec:680 | “参与 M”的口径没有定义 | 三态下“参与”可以只指 ALERTS，也可以含 STATUS_ONLY；规格没有定义。交互版按 ALERTS 计：S2 在 M 大于 0 时显示（int:411），S4 恒显示（int:492） | 后端 participatingZoneCount 与前端口径可能不一致 | 改规格：§8.3 写明 participatingZoneCount 等于 status 为 ACTIVE 且 alert_on_exit 为 true 的区域数，并写明 S2、S4 的显示条件 |
| R-10 | Low | 处置记录 | response:11、response:27 | 两处“已处置”与事实不符 | “spec §8.6 增依赖方向”：规格全文“依赖方向”只在 §14 顺序表标签（spec:1354），§8.6（spec:745-756）没有。“T2b/T3 增几何合法性”：T2b 属实（plan:298），T3 不属实（plan:303-305） | 后续读者按记录去规格或 T3 找会找不到 | 改处置记录：两处改成与文件一致的说法 |
| R-11 | Low | spec | spec:918、spec:1234 | `error.fence.boundaryExists` 的目标英文两处不同 | §11.0 写 “The alert area already has a safety boundary”，§11.9 写 “This alert area already has a safety boundary” | 中英同步时二选一没有依据 | 改规格：统一成一处 |
| R-12 | Low | 交互原型 | int:800（凸分支 int:803 之后的回退分支）、int:1141 | 凹边界裁剪的近似结果能通过包含检查并变为可保存 | 注入凹边界后实测：18-A、18-I、18-J 的结果比真值大 16.7%～23.2%，有 14.5%～18.9% 落在边界外，却都判为通过；18-B 返回 0 个顶点并误报『裁剪后没有有效区域，请调整顶点』；流程 26c 经界面应用裁剪后状态变为 inside、保存可用（数字见 §4） | 只影响手工画出的凹边界：演示数据里两个带边界的 Site 都是凸多边形，流程 22b 与用例 H 走的是凸分支。规格 spec:553 与 A06（spec:1308）已限定生产必须真实求交，不影响实现口径 | 可接受残留。若要原型自洽：边界非凸时禁用『裁剪预览』并给出提示，或在该分支改用真实求交；改动后同步指纹 |
| R-13 | Low | spec | spec:392、spec:484 | 迁移保存后的落点没有定义 | 交互版保存后回到原 Site 的 S4（流程 14b、25b），此时该区域已不在原 Site 下 | 实现若落到新 Site 的 S4，会与原型行为不同，A16 对照时产生争议 | 改规格：S6 与 O4 写明保存后回到哪个 Site 的 S4，并让交互版与之一致 |
| R-14 | Low | spec 与两套原型 | spec:731 | “配额不足时创建入口禁用并提示”没有 key，也没有原型状态 | 规格 §11 没有这条提示的 key（全文“配额不足”只出现在规则句），两套原型只有『已用 3/20』一行 | T8a 实现该状态时需要临时造 key，违反 A15 | 改规格与原型：补 1 个 key 与 1 个禁用态样张；或写明本版不做禁用态，只靠服务端错误文案 |

## 4. 已核实项

**指纹与文件**

- `shasum -a 256` 的两个结果与规格指纹行（spec:23-24）逐字符一致。
- HTML 标签配对：两套原型均无未闭合标签；脚本块通过 `node --check`。
- 108 项检查全程 JS 错误 0。

**键表（脚本逐行）**

- §11 共 290 行、289 个唯一 key：ARB 类 265 个，properties 类 24 个。唯一重复是 `error.fence.boundaryExists`（spec:918 与 spec:1234）。
- §11.8（spec:1200-1229）25 行，zh、en 均无空值；§11.9（spec:1234-1248）15 行，标“新增”的 13 个里 12 个确为新增。
- 两套原型的用户可见文本中禁用术语 0 处；ARB 与英文 properties 中禁用术语 0 处。

**运行时（Playwright，390×844）**

| 范围 | 检查数 | 结果 |
| --- | --- | --- |
| 流程 1～17（上轮已覆盖） | 71 | 全部 PASS |
| 流程 18（裁剪函数级，10 例） | 10 | 6 PASS / 4 FAIL |
| 流程 19～28（本轮新增） | 27 | 24 PASS / 3 FAIL |
| 合计 | 108 | 101 PASS / 7 FAIL |

7 个 FAIL 全部有归属：18-A、18-B、18-I、18-J、26c 属于 R-12；28b、28e 属于 R-08。

裁剪函数级对比（单位 px²，1 格 = 1 px²；真值 = 两个多边形各自栅格化后逐格求交）：

| 用例 | 边界 | 原型结果 | 真值 | 判定 |
| --- | --- | --- | --- | --- |
| C | 凸 | 10000 | 10000 | PASS |
| E | 凸 | 15400 | 15400 | PASS |
| F | 凸 | 45238 | 45237 | PASS |
| G | 凸，三角形区域盖住整个边界 | 21576 | 21578 | PASS |
| H | 凸五边形 | 31315 | 31321 | PASS |
| 18-D | L 形，只跨一条边 | 5000 | 5000 | PASS |
| 18-A | L 形（面积 30400） | 12600，14.5% 在边界外，判为通过 | 10800 | FAIL |
| 18-B | L 形，区域盖住整个边界 | 0 个顶点，判为无有效区域 | 30400 | FAIL |
| 18-I | 单侧凹口（面积 33600） | 11202，15.9% 在边界外，判为通过 | 9422 | FAIL |
| 18-J | 单侧凹口 | 12000，18.8% 在边界外，判为通过 | 9740 | FAIL |

流程 26c（界面路径，单侧凹口边界）：应用裁剪后原型保留 9570 格，真值 9381 格，189 格在边界外，状态变为 inside。

配额行：

| 原型 | 显示 | 演示数据实际围栏数（边界 + 区域） |
| --- | --- | --- |
| 交互 int:425 | 『已用 3/20』 | 3 + 4 = 7 |
| 静态 static:306 | 『已用 3/20』 | 3 + 5 = 8 |

**静态与交互一致性抽检**

- S4 区域标题：交互『2 个 · 参与 1』（2 个区域，1 个参与预警）；静态『参与 1』（3 个区域，1 行标为参与预警）。结构一致，数值不同属于硬规则 6 允许的范围。
- S6 入口：两套原型都是『更改 ›』，没有『修改 ›』（流程 28g）。
- 禁用态：底部保存禁用时，AppBar 保存都是不可点的静态元素、透明度 0.42（流程 2b、2b3、4c、6d、6e、26b）。

**作者说法核对**

| 处置记录里的说法 | 核对结果 |
| --- | --- |
| 两套原型指纹已更新 | 属实 |
| §11.8 新增 24 个 key | 实际 25 行 |
| O8 清单删除两条不可达提示及对应 key | 属实，现为 9 行 |
| spec §8.6 增依赖方向（response:11） | 不属实，只有 plan:288 |
| T2b、T3 增几何合法性（response:27） | T2b 属实，T3 不属实 |
| 92 条交互断言全部通过 | 本轮没有按原脚本复跑，不作为证据；独立脚本结果见上表 |

## 5. 未运行项

- 后端：没有运行任何测试、编译或服务。本轮没有代码变更，评审对象是文档与原型。
- 作者自带的 92 条断言脚本：没有原样复跑，改用本会话的独立脚本。
- 凹边界用例使用的是注入的边界数据，不是演示预设；演示数据里带边界的两个 Site 均为凸多边形。
- 凸边界用例只做了函数级对比；界面上只点走了默认演示边界（流程 22a、22b）。
- 英文文案只核对有无空值，没有评审措辞质量。
- 没有运行 ARB 生成、后端编译、移动端静态分析：没有可运行的新实现。
- 没有在真机或其他视口运行。

## 6. 最小修复集

进入 plan 评审与编码之前：

1. **改计划（必须）**：R-01、R-02、R-03。三条都是在现有 Task 里补一句话或调整一处归属，不需要新增阶段。
2. **改规格（建议在 plan 评审前一次改完）**：R-04、R-05、R-06、R-07、R-09、R-11、R-13、R-14。
3. **改两套原型并更新指纹（与规格同一次提交）**：R-08；R-12 可选，若改必须同步指纹。
4. **改处置记录**：R-10。

除以上 14 条外无其他必须项。

## 7. 对计划的可执行性判断

没有超过 2h 的 Task。逐个判断：

| Task | 工时 | 判断 | 说明 |
| --- | --- | --- | --- |
| T1 | ≤45min | 可直接拆 | 依赖方向已写（plan:288） |
| T2a | ≤1h | 修 R-02 后可拆 | 需要的按 site 计数方法现在排在 T6 |
| T2b | ≤1.5h | 修 R-03 后可拆 | 还要承接单条创建与几何校验；并入后建议 2h |
| T3 | ≤2h | 修 R-02 后可拆 | 删除约束与停用置空同样依赖 T6 的方法；置空后要写 SITE_CHANGED |
| T4 | ≤1h | 可直接拆 | — |
| T5 | ≤2h | 修 R-03 后可拆 | 若并入更新路径几何校验，建议 2.5h |
| T6 | ≤1h | 可直接拆 | Repository 方法前移后只剩端点与批量分配 |
| T7 | ≤20min | 可直接拆 | — |
| T8a、T8b | 各 ≤1h | 可直接拆 | 依赖后端 Task 完成 |
| T9a | ≤1h | 需再拆 | 要从 1719 行的 `Mobile/mobile_app/lib/features/pages/fence_form_page.dart` 抽出绘制、轨迹、GPX/XLSX、手动坐标、顶点拖拽增删、版本冲突、未保存确认等能力，1h 明显偏紧；建议按能力拆成 2～3 个小步，各自回归 |
| T9b、T9c、T10 | 2h、1h、1h | 可拆 | 依赖 T9a |
| T11、T12 | 1.5h、2h | 可直接拆 | 建议把 R-01 的术语断言加进 T11 |
| T13 | ≤1h | 可直接拆 | 只清理前端 l10n；后端术语见 R-01 |

## 8. 机械门禁

命令：`python3 -I tools/verify_claims.py docs/superpowers/plans/2026-12-10-P4-spec-dsh-rereview2.md`

结果（2026-12-10 01:49 CST，Asia/Shanghai）：**18 PASS / 0 FAIL，退出码 0**。

核验对象共 18 个：4 个已存在于实现正本的 properties key（`error.fence.boundaryExists`、`error.fence.deleteBlocked`、`error.fence.siteNotFound`、`error.fenceTooFewVertices`）和 14 处路径行号引用（后端 Java、properties 与前端 Dart）。

范围说明：规格、计划、原型里的提案 key 与尚未实现的符号一律不加反引号，不作为核验对象；『』内的文案尚未实现，同样不作为核验对象。全文没有使用直角引号载体，也没有接口路径载体。
