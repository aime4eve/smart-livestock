# P4 规格 + 两套高保真 独立评审报告（dsh，只读）

- 评审对象：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`（下文简称 spec:N）、`docs/prototypes/fence-site-hierarchy-prototype.html`（静态，static:N）、`docs/prototypes/fence-site-hierarchy-interactive.html`（交互，int:N）
- 对照基线：P2 设计 `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md`、实施计划 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`（plan:N）、交接记录 `docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`
- 工作区：`.worktrees/fence-three-level-alert-p2`，分支 feat/fence-gps-quality-p3，HEAD 94d6ecee（评审全程未改任何被评审文件，未部署、未连库、未提交）
- 评审方式：只读。全部结论来自本会话实际执行的 grep/读取/脚本输出（见 §4 独立验证输出）。交互原型 12 条流程用 Playwright（headless Chromium，390×844）实际点走，50 项断言。
- **引用约定**：「」内 = 实现正本已有文案（app_zh.arb / messages_zh.properties 全值）；『』内 = 规格或原型用语，**非界面文案**，尚未实现。
- **修复记录**：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-review-response.md`（2026-12-09，逐条处置 + 76 条交互断言复验）。

## 1. 结论

**PASS_WITH_FIXES。**

| 问题 | 回答 |
| --- | --- |
| 规格与两套原型是否完全一致 | 否。静态原型有 4 处文案与规格/交互版不一致（M2–M4）；规格自身有 3 处自相矛盾（M5、M6、M12）；交互版有 3 处行为/文案未入规格（M14、L1、L2） |
| 领域规则是否正确 | 是。三态映射、降级确认、严格删除、包含校验、边界重校验与 P2 已实现代码无冲突（引擎确实过滤 active，见 §3） |
| 是否可实现 | 有隐藏阻塞。规格把 3 个不存在的类写成“沿用”，4 个任务的工作量被低估（H1）；后端 PUT 缺角色校验与规格陈述不符（H3）；§11 键表缺至少 12 组（H4） |
| 是否可以开始 P4 plan | **可以开始 plan 修订**（以 §5 最小修复集为输入）；现有 plan.md 的 P4-T1～T13 不能直接执行（H1、H2） |
| 是否可以开始编码 | **不可以**。H1–H4 修复并经用户确认 plan 之前不编码（AGENTS.md §3 硬性规则） |

无 Blocker。

## 2. Findings（共 23 条，按严重度排序）

| ID | 严重度 | 类型 | 文件:行 | 问题 | 证据 | 影响 | 建议 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| H1 | High | code-contract | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:610`、`:690-693`；`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:285`、`:289` | 规格与计划把不存在的类写成“沿用”：FarmResourceAccessGuard、SiteApplicationService、SiteController 均不存在 | 仓库仅有 `AppOwnershipGuard`；`FenceController.java:51` 的归属校验是控制器私有方法；`SiteAdjacencyRepository.java:13` 只有读方法；LivestockRepository 无任何 site 查询（grep SiteId = 0）；FenceApplicationService 无 remove-boundary / 停用启用 / 删 Site / 参与方式方法 | T1–T4、T6 标注“≤30min”严重失实；按计划执行会找不到落点，或各自临时造类导致命名/分层漂移 | 把 spec §8.6 改写为“新建清单”：类名 + 方法签名（SiteApplicationService 的 create/updateName/updateStatus/delete、SiteController、SiteAdjacency 写接口、FenceParticipationService 或并入 FenceApplicationService、Livestock 归属查询）；plan T1–T6 按新清单重估 |
| H2 | High | legacy | `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:301`；`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:621`、`:1162`、`:1168`、`:1173` | plan.md 未同步规格：P4-T5 仍写两个旧端点（归属、alert-on-exit），规格已改为单一参与方式端点；规格新增的 P4-T13 在计划中不存在；计划 T2/T8/T9 仍用旧术语“场区卡片” | plan:301-303 原文两端点；spec:621 为 PUT /fences/{fenceId}/participation；spec:1173 注明旧端点被取代；spec §14 第 14 行 T13 | 子智能体按 plan.md 编码会实现错误契约 | 编码前先改 plan.md：T5 改参与方式 API，新增 T13，全文替换术语 |
| H3 | High | code-contract | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java:159` | 后端 PUT /fences/{fenceId} 没有角色注解，只校验农场归属；规格称“后端现有注解允许 OWNER/B2B_ADMIN”，对 PUT 不成立 | 同文件 POST（:78）、track-parse（:104）、track-draft（:119）、:136、DELETE（:215）都有 OWNER/B2B_ADMIN 注解，:159-164 没有；规格陈述在 spec:130、spec:682 | 现状 WORKER 可通过 API 直接改名/改几何；P4 新增的参与方式、Site 端点若“沿用现有风格”会漏角色校验 | T1 明确给 PUT 补角色注解并列出全部新端点的注解矩阵；A14（spec:1121）增加 B2B_ADMIN（API 允许、前端隐藏）与 WORKER 直连 API 应 403 两行 |
| H4 | High | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:830`（§11 键表起点） | §11 键表不完整：规格正文定义了、键表却没有对应 key 的用户可见文案至少 12 组 | 见下方“H4 明细” | 键表被当作冻结令牌；实现时被迫现场造键，命名漂移且 gen-l10n 对账无基准；spec:685 明称配额文案“见 §11”但表内无此键 | 逐条补键（中英），或在 §11 顶部明确“实现时按 fence 前缀补键，以 PR 为准” |
| M1 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:668` | 错误码“Zone 无边界且未确认 → 400”服务端无法判定 | “是否勾选确认”是客户端状态，请求体（spec:614-616）无确认标志 | 实现者要么跳过该校验，要么各自发明字段 | 二选一：删除该错误码；或请求体增加确认布尔字段并写入 §8.2 |
| M2 | Medium | static-prototype | `docs/prototypes/fence-site-hierarchy-prototype.html:476` | S4 相邻关系副文案与规格、交互版不一致 | 静态：『当前：与相邻隔离区相邻』；规格 spec:297 与交互版：『已配置相邻关系，跨入按预警区域转移』/『未配置相邻，跨入按异常』 | 静态原型是视觉保真基线，文案错会被逐字复制 | 改静态原型（规格与交互版是对的，二者一致且语义完整）；改后更新 spec:23-24 指纹 |
| M3 | Medium | static-prototype | `docs/prototypes/fence-site-hierarchy-prototype.html:332`、`:344`、`:311` | S2 卡片 meta 与规格不符 | 静态 pills：『与主放牧区相邻』/『非相邻 · 跨入按异常』；规格 spec:206 与交互版：『有相邻关系』/『未配置相邻』。静态副标题『安全边界 · 6 顶点 · 16.0 ha』，规格只定义『安全边界 · {area} ha』 | 同上 | 改静态原型 3 处，更新指纹 |
| M4 | Medium | static-prototype | `docs/prototypes/fence-site-hierarchy-prototype.html:264`、`:275` | S1 文案与规格不符 | 静态告警 tile 副文案『2 个围栏』，规格 spec:172 与交互版为『待处理』/『无告警』；静态区域标题『区域（位于安全边界内）』，规格 spec:184 为『区域（N 个）』 | 同上 | 改静态原型 2 处，更新指纹 |
| M5 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:186` | S1 空列表文案自相矛盾且无 key | spec:186 写『点右上“管理 ›”进入配置』，但 spec:173 与 spec:119 规定“管理 ›”在**列表标题行右侧**、AppBar 不放管理；交互版 int:397 照抄了错误位置；§11 只有 S2 空态键（spec:841-843），无 S1 空列表整句 | 用户按文案找不到入口 | 规格改为不含方位的『还没有围栏预警区域。点“管理 ›”进入配置。』，同步交互版，补键 |
| M6 | Medium | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:954` | O7 新增相邻关系弹层说明与规格不一致 | 规格 spec:502 写“说明同 S8”（长句：相邻 = 牲畜在 home 预警区域外进入…记 WARNING；未配置按 CRITICAL）；交互版是另一句短文案『相邻只影响跨预警区域告警的严重度：相邻记 WARNING，未配置按 CRITICAL。』 | 两处文案只能留一个 | 规格没有 O7 弹层专用 key，建议以交互版短句为准写入 spec §6 O7 并补键 |
| M7 | Medium | legacy | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:830` | 术语清理清单不全：只列 3 个 error 键，漏 7 个仍含“场区”的告警文案键 | `smart-livestock-server/src/main/resources/messages_zh.properties:109`、`:110`、`:112`、`:115`、`:116`、`:118`、`:283`：`alert.fence.siteTransfer`、`alert.fence.crossSite`、`alert.fence.unassignedOutside` 及 3 个 rebased 变体、`alert.livestock.returnHome.v2`；这些文案经 `Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_detail_sheet.dart:372`、`:475`、`:694` 直接渲染给用户 | P4 上线后告警详情仍出现禁用词 | 清单扩到 10 行，中英 properties 同步；rebased 变体一并改 |
| M8 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:595` | §8.1 数据表把围栏列写成 active，实际库列是 status | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/entity/FenceJpaEntity.java:42`：列名 status，值 ACTIVE/DISABLED，无 active 列；边界唯一索引也是 WHERE status = 'ACTIVE'（`smart-livestock-server/src/main/resources/db/migration/V20261207100300__fence_site_constraints.sql:30`） | “每 Site 至多 1 条 ACTIVE boundary”的判定口径易被写成实体字段比较 | §8.1 改为 status（ACTIVE/DISABLED，对应领域 Fence.active），并注明唯一索引条件 |
| M9 | Medium | code-contract | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:622` | 删除语义未对齐现有代码：没写是否保留按参硬删告警的旧参数，也没写各路径的 resolved_type | 现有 deleteFence() 带布尔参数：为真则连告警与已读状态物理删除，为假则 resolveAll() 以 FENCE_DISABLED 结案（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:318`）；规格 spec:622 请求列为“-”；删 Site 还需先删 site_adjacency（外键无级联删除，同迁移文件 :48-49） | 各路径恢复语义不一致；删 Site 会撞外键 | §8.2 写明：Zone 删除 = 物理删除围栏 + 未恢复告警 AUTO_RESOLVED（ZONE_DELETED）；Boundary 且无 Zone = 删除；移除边界 = 复用 deleteFence(…) 的非硬删分支；删 Site 先清相邻关系；旧布尔参数对三级围栏农场禁用或删除 |
| M10 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:562` | Site 停用级联只写“见 design §5.2”，P4 规格全文没有 SITE_DISABLED，状态端点行也没有级联说明 | P2 设计 `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:491`：停用需 (1) 围栏退出评估 (2) 未恢复告警 AUTO_RESOLVED 且 resolved_type = SITE_DISABLED (3) 牲畜归属置空 (4) 相邻关系保留但忽略；spec:617 该端点行无级联列，spec:548 只出现 ZONE_ALERT_OFF | 实现者要跨文档拼规则，易漏第 2、3 步 | spec §7.5 增加一张“事件 → resolved_type → 附带动作”总表（ZONE_ALERT_OFF / ZONE_DISABLED / SITE_DISABLED / FENCE_DISABLED），并在 §8.2 状态端点行引用 |
| M11 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:227` | 向导“备注”字段的交叉引用失效 | spec:227 写“见 §11”，§11 没有该字段的键或决定；spec:1198 把它列为待确认 | 无法判断是否要做这个输入框 | 按 spec:1198 的裁决写成“仅占位、不落库、不出 key”，删除失效引用 |
| M12 | Medium | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:1203` | 章节顺序错误 + 计数口径不一 | §11.6（spec:1203）排在 §15.1（spec:1195）之后；spec:1070 写“边界卡 6 行”，spec:276-283 实为 6 个信息行 + 主/次按钮 2 行 | 交叉引用与验收清点对不上 | §11.6 移回 §11 末尾；C5 改为“边界卡 6 个信息行 + 2 个按钮” |
| M13 | Medium | testability | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:1121`、`:614` | 验收缺关键反例；原子创建未定义配额行为 | A14 只有 OWNER 与 WORKER；配额注解目前只在单条创建围栏端点（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java:79`），POST /sites 一次创建 1 边界 + N 区域时如何计数、超额是否整体 409、拆调用部分成功如何回滚均未写 | 角色回归与配额绕过无验收抓手 | A14 补 B2B_ADMIN 与 WORKER 直连 API 两行；§8.2 写明配额按 1+N 计、超额整体拒绝；补“配额不足”反例 |
| M14 | Medium | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:599`、`:741` | 校验不通过时只有底部按钮置灰，AppBar 右上“保存”仍可点（点了只弹拦截 toast） | 底部按钮：int:610、int:736 带 disabled + 0.42（CSS int:130），刷新逻辑 int:846、int:854；AppBar 是 span，无禁用态；规格 spec:315、spec:379、spec:399 定义了 AppBar“保存”，spec:820 只说“按钮 disabled” | 实现时 AppBar 行为无依据 | 规格明确 AppBar“保存”在校验失败时同样 0.42 且点击无操作；交互版同步 |
| L1 | Low | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:998` | 向导内删区域的弹窗与 toast 是另一个版本，规格只定义了一版 | int:998 正文无『此操作不可撤销』、toast『区域已删除』；int:1013 与规格是『…相关告警已自动恢复』 | 键表可能漏一个变体 | 统一为规格版，或在 §6 O2 注明向导上下文用短版并补键 |
| L2 | Low | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:1181` | 交互版有 8 条反馈文案规格未定义、无 key | int:1181『请勾选“我已知晓并继续”』（弯引号）、int:1142『仍有区域越界，保存已禁用』、int:1056『请选择两个预警区域』、int:1099『未配置安全边界，无需裁剪』、int:1106『已应用裁剪』、int:1110『拖动红色顶点回到安全边界内』、int:1150『已导入边界轨迹』、int:591『当前没有区域』 | 实现者自行决定是否保留 | 并入 §6 O8 清单并补键，或注明“演示专用” |
| L3 | Low | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:265` | 演示数据与三态映射矛盾 | int:265 区域“育肥栏”同时是 alert:true 与 mode:'status'，而规格 spec:78 规定“仅状态”对应 alert_on_exit=false；int:245 的回退逻辑会把无 mode 的旧数据当作“参与预警” | 照搬演示数据会写错映射 | 演示数据改成互斥；int:245 注释“仅演示” |
| L4 | Low | interactive-prototype | `docs/prototypes/fence-site-hierarchy-interactive.html:9` | 交互版 :root 令牌不全，S1 底部面板的 elev 阴影无令牌可解析 | 交互版 :root 30 个令牌、只有 --shadow-card；静态版 42 个、含 --shadow-card 与 --shadow-elev；规格 spec:763 要求 AppShadows.elev | 保真解析工具从交互版取不到阴影令牌 | 交互版 :root 补齐静态版令牌；另外 spec:814 的手机轨迹色 #8BA95A 应写成令牌名（AppColors 的 accent 常量） |
| L5 | Low | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:1062` | §12 核对表缺 O3（GPX）、O5（重命名）、O8（toast）行；§13 未按屏号引用 S3/S5/S6/S7 | 脚本统计：O3、O5、O8 在 §12 与 §13 出现 0 次（§13 以名称覆盖于 A05、A12、A03） | 追溯矩阵断链 | §12 补 3 行，§13 相关条目加屏号 |
| L6 | Low | spec | `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md:819` | 无权限态没有原型屏 | 规格 §10.6 定义了无权限隐藏规则并有专用键（spec:843），两套原型都没有该状态画面；A01“无权限时不可见”无视觉基线 | 只能靠文字验收 | 静态原型补一张无权限态 S1，或 A01 注明“文字验收、无截图对照” |

### H4 明细（规格正文有、§11 键表无）

| # | 文案（规格用语，非界面文案） | 规格位置 |
| --- | --- | --- |
| 1 | 『已用 X/Y』（配额；spec:685 称“见 §11”） | spec:685 |
| 2 | 『请输入预警区域名称』 | spec:231 |
| 3 | 区域行副标题三态提示：『区域告警开』/『只推进状态』/『退出评估』（键表只有带后半句的描述版） | spec:183、spec:254、spec:288 |
| 4 | 『· 牲畜 N 头』 | spec:180 |
| 5 | 『{area} ha · D=50m · 正常』 | spec:181 |
| 6 | 『未配置安全边界 / 只运行区域三级』（S1 无边界行） | spec:181 |
| 7 | S1 空列表整句 | spec:186 |
| 8 | S2 pills：『边界正常』/『未配置边界』 | spec:206 |
| 9 | 『（本预警区域唯一，定义范围）』 | spec:276 |
| 10 | 图例『正在编辑的边界』 | spec:407 |
| 11 | toast『没有其他预警区域可迁移』 | spec:484 |
| 12 | toast『裁剪后没有有效区域，请调整顶点』 | spec:535 |

## 3. 已核实一致项

**独立验证命令输出**（评审提示 §3 的 1–5 项，本会话实际执行，完整输出见 §4）

- 原型指纹：静态版与交互版 SHA-256 与 spec:23-24 记录**逐字一致**。
- HTML 标签平衡：两份原型 errors 0。交互版脚本 `node --check` 通过。
- §11 键表：217 个 key，无重复；en 列无空值。
- 禁用词在规格中出现 8 次，全部位于术语对照表（spec:59、spec:67-69）与清理说明（spec:830），未混入用户可见文案。

**代码事实（grep 实证）**

- `UpdateFenceCommand` 只有 name / vertices / color / shape / expectedVersion（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/command/UpdateFenceCommand.java:11`）——规格 §8.6 第 1 条属实。
- 引擎确实过滤停用围栏：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:287`；仅状态门控在 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/FenceStateMachine.java:46`——“不参与 ⇒ active=false 即退出评估”与“仅状态 ⇒ alert_on_exit=false”两条映射成立。
- resolved_type 是无 CHECK 的 VARCHAR(20)（`smart-livestock-server/src/main/resources/db/migration/V26__alert_notification_model.sql:34`）——新增 ZONE_* / SITE_DISABLED 取值**不需要迁移**。
- P1 回填迁移存在（`smart-livestock-server/src/main/resources/db/migration/V20261207100200__fence_site_backfill.sql`）；site_id 非空约束、(site_id, farm_id) 复合外键、边界唯一索引、site_adjacency 表均在 `V20261207100300__fence_site_constraints.sql:26-51`。
- 前端编辑权仅 OWNER（`Mobile/mobile_app/lib/core/permissions/role_permission.dart:6`）——规格 §8.5 属实。
- 设计令牌：§10.1 列出的 20 个颜色名与色值和 `Mobile/mobile_app/lib/core/theme/app_colors.dart:18`（至第 65 行） **全部一致**；AppShadows 的 card / elev 存在（`Mobile/mobile_app/lib/core/theme/app_shadows.dart:11`、`:25`）；AppRadius sm/md/lg/pill 与规格一致。

**规格 ↔ 静态原型**

- §3 映射的 11 个屏锚点（screen-1、2、3a、3b、3c、4、5a、5b、5c、6、7）与静态原型一一对应。
- S1 AppBar 无“管理”按钮；S3 三步 AppBar 统一为“新建预警区域 + 取消”；S4 边界卡信息行与主/次按钮、设置卡三行齐全；S5a 默认“仅状态”；S6 顶点工具栏、无几何来源 chips；S7（相邻关系）为“按钮 + 弹层”而非页内表单——与规格一致。
- 键表与静态原型逐字比对：静态版缺 O1–O8 弹层与 toast 文案属预期（静态版不画弹层），除 M2–M4 所列外无差异。

**规格 ↔ 交互原型（12 条流程实际点走，50 项断言全部通过，JS 报错 0）**

- 流程 1–2：向导建 Site（设备轨迹边界 / 跳过边界）→ 添加区域 → 完成；无边界时未勾选被拦、勾选后可存；S4 显示未配置安全边界。
- 流程 3：S4 新增区域，默认“仅状态（默认）”，升级直接生效，降级二次确认。
- 流程 4：拖顶点越界 → 底部保存禁用 + 状态条 → 裁剪预览 → 应用 → 保存成功。
- 流程 5：徽标切三态；两次降级均确认并说明自动恢复；升级直接生效；Boundary 无参与徽标。
- 流程 6：添加顶点 = 最长边中点、上限 12、下限 3；缩边界后子区域标红并禁用保存；重置恢复；保存并重校验。
- 流程 7–9：移除边界并降级且区域保留；停用后 S1 显示停用；有区域/牲畜时 O6 说明，空 Site 二次确认后删除。
- 流程 10–12：相邻关系自连/重复拦截、新增、解除；重命名空名拦截；向导取消（无内容直接返回、有内容确认）；重置演示。
- 几何算法读码核实：边上点 0.75px 容差（int:520）、顶点集合重合判定 8px 容差、包含判定（int:669-676）与规格 §7.2 一致。

## 4. 独立验证输出

### 4.1 提示 §3 第 1–5 项

```text
HEAD 94d6ecee  feat/fence-gps-quality-p3
原型指纹  静态 bce006acff2488b9f1ac616b672b87317c0d9cd3b2b38c1298ae189ba2f52e10
          交互 460f19bfa62ab4ab5ecd6ea467b4bc43e48ceeb02ac5a3414fb337fac9101a04
          （与 spec:23-24 记录逐字一致）
HTML 平衡 fence-site-hierarchy-prototype.html errors 0 / fence-site-hierarchy-interactive.html errors 0
node --check 交互版脚本: OK
i18n 键表 keys 217 dups []  en 空值 0
禁用词计数 场区 4 / 安全区域 2 / 子围栏 1（全部在术语表与清理说明内）
UpdateFenceCommand(name, vertices, color, shape, expectedVersion)  —— 无 status / alertOnExit
FenceController 注解: POST:78 / track-parse:104 / track-draft:119 / :136 OWNER+B2B_ADMIN；PUT:159 无；force:193 PLATFORM_ADMIN；DELETE:215 OWNER+B2B_ADMIN
引擎: ThreeLevelFenceAlertEngine filter(Fence::isActive) :287；FenceStateMachine alertOnExit 门控 :46
S/O/A 引用统计: C 行 18 / A 行 18；O3、O5、O8 在 §12、§13 出现 0 次
```

### 4.2 交互原型 12 条流程（Playwright headless Chromium 390×844）

```text
[1a] PASS | S1→管理→S2 列表 | 
[1b] PASS | S3 第1步 名称 | 
[1c] PASS | 第2步 四来源 | 
[1d] PASS | 设备轨迹生成边界预览 | 
[1e] PASS | 第3步 可添加区域 | 
[1f] PASS | S5a 默认仅状态（默认） | 仅状态（默认） / 只推进状态，不生成区域告警
[1g] PASS | S5b 几何步 | 
[1h] PASS | 区域暂存 toast | pts=4 区域已添加（随预警区域提交）
[1i] PASS | 完成创建→S4 | 已创建『测试区』 | S4=True
[2a] PASS | 跳过边界→第3步 无边界提示 | 
[2b] PASS | 未勾选→保存被拦 toast | 请勾选“我已知晓并继续”
[2c] PASS | 勾选后可保存 | 区域已添加（随预警区域提交）
[2d] PASS | S4 显示未配置安全边界 | 
[3a] PASS | S5a 升级(仅状态→参与预警)直接生效 | 
[3b] PASS | S5a 降级(→不参与)二次确认 | 切换为不参与？ /  / 停用后该区域退出评估，未恢复的区域告警将自动恢复；几何与历史保留，可随时重新启用。 /  / 取消 / 切换
[3c] PASS | S4 新增区域 4 点保存→列表+1 | 区域已添加 | 2->3
[4a] PASS | 拖顶点越界→底部保存禁用+状态条(AppBar保存仍可点但被拦) | vertices=4 pts=[[214,80],[322.5,30],[254,115],[214,115]] btnDisabled=True appbarToast=请先让区域完全位于安全边界内
[4b] PASS | 裁剪预览 | 
[4c] PASS | 应用裁剪后保存可用 | 
[4d] PASS | 保存 toast | 区域已保存
[5a] PASS | Boundary 无参与徽标(徽标数=区域数) | 2
[5b] PASS | →仅状态 降级确认 | 切换为仅状态？ /  / 关闭区域告警后，未恢复的区域告警将自动恢复；状态仍会继续推进。 /  / 取消 / 切换
[5c] PASS | 确认后 toast | 已切换为仅状态
[5d] PASS | →不参与 降级确认 | 切换为不参与？ /  / 停用后该区域退出评估，未恢复的区域告警将自动恢复；几何与历史保留，可随时重新启用。 /  / 取消 / 切换
[5e] PASS | 确认后 toast | 已切换为不参与
[5f] PASS | →参与预警 升级直接生效 | 已切换为参与预警 | modal=''
[5g] PASS | 徽标更新为参与预警 | 参与预警
[6a] PASS | S7 顶点工具栏 | 
[6b] PASS | 添加顶点=最长边中点 + 上限12 | 6->7, max=12, 最多 12 个顶点
[6c] PASS | 删除顶点下限3 | 3, 至少保留 3 个顶点
[6d] PASS | 缩边界→子区域将越界+保存禁用 | v0=[132.5,110] btnDisabled=True appbarToast=仍有区域越界，保存已禁用
[6e] PASS | 重置→恢复可保存 | 已重置为默认多边形
[6f] PASS | 保存并重校验 | 安全边界已保存并完成重校验
[7a] PASS | 移除边界确认(有区域) | 移除安全边界并降级？ /  / 移除后『主放牧区』降级为无边界预警区域，2 个区域保留，只运行区域三级。 /  / 取消 / 移除并降级
[7b] PASS | 降级为无边界, 区域保留 | 已移除边界，降级为无边界预警区域
[8a] PASS | 停用确认 | 停用预警区域？ /  / 停用后该预警区域下全部围栏退出评估，牲畜归属置空；可随时重新启用。 /  / 取消 / 停用
[8b] PASS | 停用 toast | 预警区域已停用
[8c] PASS | S1 显示停用 | 主放牧区 停用
[9a] PASS | 有区域/牲畜→O6 暂不能删除 | 暂不能删除 /  / 『主放牧区』有 2 个区域、12 头牲畜归属。请先迁移或删除区域、转移牲畜；只想停用可返回详情操作。 /  / 知道了
[9b] PASS | 新建空 Site | 已创建『空区』
[9c] PASS | 空 Site→二次确认 | 删除预警区域？ /  / 『空区』无区域、无牲畜归属，删除后不可恢复。 /  / 取消 / 删除
[9d] PASS | 删除→回列表 | 预警区域已删除
[10a] PASS | S8 相邻页(按钮+弹层) | 
[10b] PASS | 自连/重复提示 | 不能选择同一个预警区域 / 该相邻关系已存在
[10c] PASS | 新增相邻 | 相邻关系已保存 rows=2
[10d] PASS | 解除相邻 | 相邻关系已解除
[11] PASS | 重命名: 空名拦截 + 保存后标题更新 | 名称不能为空 / 名称已保存
[12a] PASS | 向导取消(无内容)直接返回 | modal=''
[12b] PASS | 向导取消(有内容)→放弃确认 | 放弃新建预警区域？ /  / 已填写的内容和已添加的区域将不会保存。 /  / 取消 / 放弃
[12c] PASS | 重置演示→回初始 S1 | 演示已重置
== 50 PASS / 0 FAIL / 50 checks; JS errors: 0 ==
```

### 4.3 机械门禁（tools/verify_claims.py 对本报告自身的输出）

```text
PASS | alert.fence.crossSite                                    | messages_zh.properties 键存在
PASS | alert.fence.siteTransfer                                 | messages_zh.properties 键存在
PASS | alert.fence.unassignedOutside                            | messages_zh.properties 键存在
PASS | alert.livestock.returnHome.v2                            | messages_zh.properties 键存在
PASS | FenceController.java:51                                  | smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/Fence
PASS | Mobile/mobile_app/lib/core/permissions/role_permission.d | Mobile/mobile_app/lib/core/permissions/role_permission.dart 共 70 行
PASS | Mobile/mobile_app/lib/core/theme/app_colors.dart:18      | Mobile/mobile_app/lib/core/theme/app_colors.dart 共 81 行
PASS | Mobile/mobile_app/lib/core/theme/app_shadows.dart:11     | Mobile/mobile_app/lib/core/theme/app_shadows.dart 共 41 行
PASS | Mobile/mobile_app/lib/features/alerts/presentation/widge | Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_det
PASS | SiteAdjacencyRepository.java:13                          | smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repositor
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/Fenc
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/comm
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fenc
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/F
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/p
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/Fence
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/Fence
PASS | smart-livestock-server/src/main/resources/messages_zh.pr | smart-livestock-server/src/main/resources/messages_zh.properties 共 465 行

== 18 PASS / 0 FAIL ==
```

## 5. 未运行项

- 未运行 `flutter analyze` / `flutter gen-l10n` / `flutter test`、后端测试、`./scripts/precheck-ci.sh`、`./scripts/remote-integration-test.sh`：本次只读评审文档与原型，无代码改动，这些命令不构成对规格的验证。
- 未部署、未连任何环境的数据库：库内是否仍有 site_id 为空的围栏、配额现值、B2B_ADMIN 实际运行时表现均只做了代码阅读，未实测。
- 未做 Flutter 截图与静态原型的像素对照（规格 A16）：尚无 P4 实现。
- 交互原型未点走的分支：手机轨迹来源、O3 GPX 导入弹层、O4 更改所属预警区域、凹边界裁剪（只跑了凸六边形）、与边界完全重合的拦截（仅读码）、无权限态（原型无此态）。
- en 译文只核了非空，未核语义质量。
- P2/P3 实现质量不在本次范围（按提示 §5 约束不重审）。

## 6. 建议的最小修复集（进入 P4 plan 修订前必须做）

1. **H1**：spec §8.6 改为“新建清单”（类 + 方法签名），plan T1–T6 据此重估。
2. **H2**：同步 plan.md——T5 改参与方式 API、新增 T13、术语替换。
3. **H3**：§8.5 与 A14 写明 PUT 补角色注解，补 B2B_ADMIN / WORKER 直连 API 两条验收。
4. **H4**：补齐 §12 组 key（或声明实现时补键的前缀规则）。
5. **M1、M9、M10、M13**：修正后端契约文字（确认标志、删除与恢复语义、停用级联总表、原子创建配额）。
6. **M2、M3、M4**：改静态原型 6 处文案，随后更新 spec:23-24 指纹。
7. **M5、M6、M14**：三处二选一并同步另一侧（S1 空列表文案、O7 说明句、AppBar“保存”禁用态）。
8. **M7**：术语清理清单扩到 `messages_zh.properties:109-123`、`:283` 共 10 行，中英同步。
9. **M8**：§8.1 的 active 改为 status（ACTIVE/DISABLED）。

其余 Medium/Low 可在 plan 修订时顺带处理，不阻塞。
