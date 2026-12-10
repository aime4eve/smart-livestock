# P4 规格 + 两套高保真 · dsh 终审报告（2026-12-10）

> 提示词：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review-prompt.md`。
> 工作区 `.worktrees/fence-three-level-alert-p2`，分支 feat/fence-gps-quality-p3 @ 94d6ecee。只读评审：除本报告外未新增或修改任何文件，评审前后 `git status --porcelain` 输出一致。
> 修复记录：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review-response.md`（F-01～F-07 处置 + 96 条断言复验）。
> 引用约定：『』内是规格或原型用语，**尚未实现，非界面文案**。文中 key 名是规格 §11 的目标 key，尚未进入 arb 与 properties，因此不加反引号。`反引号` 内只放路径、命令和已存在的代码标识符。
> 行号缩写：spec:N = `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`；static:N = `docs/prototypes/fence-site-hierarchy-prototype.html`；int:N = `docs/prototypes/fence-site-hierarchy-interactive.html`；plan:N = `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`。

## 1. 终审结论

**PASS_WITH_FIXES。**

| 终审问题 | 回答 |
| --- | --- |
| R-01～R-14 是否全部 CLOSED | 是，14 条全部 CLOSED，无 PARTIAL、无 OPEN（§2） |
| 此前各轮是否有回归 | 无回归。重点抽查的 H1–H4、M9/M10/M14、N1–N4 均未被破坏（§3） |
| 规格、静态、交互、plan、i18n 是否一致 | 结构、状态、任务、指纹一致。文案层有 6 处静态原型与规格整值不一致（F-01～F-06），另有 1 处规格残留（F-07） |
| 能否进入 P4 plan 评审 | 可以。plan 的任务拆分、依赖方向、工时与规格 §14 一致，本轮没有 plan 侧问题 |
| 是否存在编码前必须修的问题 | 有 7 条，全部是文档与原型级（§7）：改静态原型文案、改规格一处落点。不改设计，不改 plan。清零并更新指纹后即可冻结 |
| Blocker / High | 无 |

Playwright 实测（10:46，/tmp/p4final/run_v5.py，日志 /tmp/p4final/flows_v5.log）：32 组流程共 **135 项检查，127 PASS / 8 FAIL，JS errors 0**。8 个 FAIL 全部是 §4 新 Findings 的证据，其余流程断言全部 PASS。

## 2. R-01～R-14 闭环矩阵

判定口径：CLOSED = 能定位到文件行，且与规格、原型、plan 一致。

| ID | 原问题 | 作者声称 | 独立证据 | 判定 |
| --- | --- | --- | --- | --- |
| R-01 | 术语清理没有承接的 Task | plan 新增 T2c；T11 加术语断言；spec §14 同步 | plan:304–306（T2c：10 个 properties 的 zh/en 加默认站点名）；plan:369（T11 术语 grep 断言）；spec:1369（§14 行 5）；spec:918–928 共 10 行；代码现状 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:173` 仍为『默认场区』 | CLOSED |
| R-02 | T2a、T3 依赖 T6 才交付的方法；T3 置空没写 SITE_CHANGED | 三个方法前移 T2a；T6 只留端点与批量；T3 写 SITE_CHANGED | plan:293（findByFarmIdAndSiteId、countByFarmIdAndSiteId、clearSiteId 前移）；plan:309（置空后写 SITE_CHANGED 并触发重基线）；plan:312（断言）；plan:327（T6 注明查询已前移） | CLOSED |
| R-03 | 单条创建与更新路径没有 Task 承接 | T2b 覆盖单条创建与 createBoundary、createZone；T3 承接 deleteZone、deleteBoundary、removeBoundary；T5 承接 updateGeometry、updateSite | plan:299；plan:301；plan:311；plan:322（更新路径同样做几何合法性）；plan:319（T5 ≤2.5h） | CLOSED |
| R-04 | deleteBlocked 标为新增，实为现有 | 状态改为现有（改文案） | spec:1259；spec:720 | CLOSED |
| R-05 | 迁移的三个失败分支不在错误表 | §7.6 补 404、400、409；§8.4 增行；新增 versionConflict | spec:603、spec:604、spec:605；spec:717、spec:718、spec:719；spec:1260 | CLOSED |
| R-06 | “文案同 §7.2”与 §11.9 对不上 | 改为服务端固定文案 | spec:714；全文“文案同 §7.2”0 处 | CLOSED |
| R-07 | 顶点不足对应两个错误码 | 少于 3 用 tooFewVertices；自相交与面积 0 用 invalidGeometry | spec:712、spec:713；plan:322 同口径 | CLOSED |
| R-08 | 配额示例值与口径矛盾 | 静态 8/20、交互 7/20，指纹同步 | static:306『已用 8/20』（边界 3 + 区域 5）；int:425『已用 7/20』（边界 3 + 区域 4）；流程 29a、29b PASS；两文件 sha256 与 spec:23、spec:24 一致 | CLOSED |
| R-09 | “参与 M”的口径没有定义 | 给出定义；S2 仅 M>0 显示，S4 恒显示 | spec:644；spec:206；int:411、int:492；流程 28c、29c、29d PASS。静态 S2 没有同步，记为 F-01 | CLOSED |
| R-10 | 处置记录两处与事实不符 | 已更正 | `docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview-response.md` 第 11、26、27 行现与 plan:288、plan:297–303、plan:319–325 一致。规格自身仍残留旧说法，记为 F-07 | CLOSED |
| R-11 | boundaryExists 的目标英文两处不同 | 已统一 | spec:926 与 spec:1245 的 en 相同 | CLOSED |
| R-12 | 凹边界裁剪的近似结果能通过包含检查 | 凹边界禁用裁剪并提示；函数返回 null；生产仍用 JTS | int:803（非凸直接返回 null；isConvex 定义在 int:773）、int:1141（提示）；spec:553。函数级 5 个凹用例 A、B、D、I、J 全部返回 null，反向也返回 null。流程 26b：凹口态只有『调整顶点』『裁剪预览』，保存禁用；点击裁剪只出提示，不出现可用的应用按钮，状态保持 crossing。凸对照 C、E、F、G、H 的面积误差不超过 0.02% | CLOSED |
| R-13 | 迁移保存后的落点没有定义 | 回新 Site 的 S4；交互版父视图切换 | spec:145、spec:484；int:1238、int:1240；流程 14d、24d、25c：归属唯一，回到新 Site 的 S4 | CLOSED |
| R-14 | 配额不足提示没有 key，也没有原型状态 | 增 key；静态 variant；§8.5 禁用态 | spec:1233（key）、spec:1181（用量 key）、spec:739（禁用态，位于 §8.5）；static:665（variant 卡）；流程 32j PASS | CLOSED |

## 3. 回归抽查

逐项核对结论：无回归。提示词点名的 H1–H4、M9、M10、M14、N1–N4 本轮全部重新定位并实测，见下表。第一轮的 M1–M8、M11–M13 与第二轮的 N5–N12 本轮没有逐条重验，只做了能机械覆盖的部分（表末一行）；它们的闭环判定以第三轮报告为准。

| 项 | 独立证据 | 结论 |
| --- | --- | --- |
| H1 依赖方向 | plan:288（SiteApplicationService → FenceApplicationService → SiteRepository，禁止反向）；spec:1366（§14 行 2）；§8.6 新建清单在 spec:741 起，T2a、T2b、T2c、T3、T5 均有承接（§2 的 R-01～R-03）；全文“循环依赖”0 处，靠 plan:288 的禁反向规则约束 | 无回归 |
| H2 旧入口处置 | 规格 §9 四个小节都在（spec:779–810）；plan:376（T13 入口切换、旧路由重定向、清理）；spec:1384（§14 行 20）；plan:323（旧端点由三态端点取代）；plan 全文“场区”0 处 | 无回归 |
| H3 PUT 补角色注解 | spec:738 仍在；spec:1328（A14 角色矩阵）仍在；plan:287 仍在。代码现状与描述一致：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java:159` 的 PUT 没有 @PreAuthorize，POST、DELETE 有 | 无回归 |
| H4 键表 | 提示词正则：271 个 key，无重复。含点号共 297 个，唯一 296 个，跨表重复只有 error.fence.boundaryExists（spec:926、spec:1245），en 已一致。en 空值 0。§4–§10 反引号中文逐条对照，未发现无 key 可映射的界面文案（§5） | 无回归 |
| M9、M10 删除语义 | spec:774、spec:1412（resolved_type 四个新值，无 CHECK，无需迁移）；spec:1370（T3 承接硬删拒绝）；plan:311 | 无回归 |
| M14 AppBar 保存随校验禁用 | 流程 30a（拖拽越界后 opacity 0.42，无 data-action，点击无操作）、30b（拖回后恢复）；流程 2b、4a、6d、21b、26b 同样 PASS | 无回归 |
| N1 formMode 与 participation 分离 | 流程 14z：编辑态标题『编辑区域』，出现『更改 ›』；流程 23b：向导上下文不出现『更改 ›』；流程 23c：向导内编辑保存后草稿无重复 | 无回归 |
| N2 迁移端点与规则 | spec:600–605；plan:322；int:1238–1240；流程 14d、24c、24d、25b、25c | 无回归 |
| N3、N4 凸裁剪与凹边界 | spec:553；流程 26a、26b、27a；函数级 metrics（§2 的 R-12） | 无回归 |
| 其余条目的机械核对 | M1：规格全文“未确认”0 处。M5：四个空态 key 在（spec:941、spec:942、spec:943、spec:1190），流程 32a、32b PASS。M8：fences 行写的是 status（spec:638）。M11：备注字段三处口径一致，均为不落库、不出 key（spec:227、spec:536、spec:1404）。M13：配额预检与 A14b 在（spec:676、spec:1329）。N8：“P2 既有”只剩 GEOMETRY_CHANGED 一处（spec:591），属实 | 无回归 |

## 4. 新 Findings

本轮只报新问题。没有 Blocker，没有 High。F-01～F-06 同属一类：静态原型是版式与文案的基线，Task 0 的视觉保真准备和验收项 C3 都拿它做对照，静态与规格整值不一致会让实现者拿到两个版本。

### Medium

**F-01 静态 S2 的『参与 M』没有随 R-09 同步**
- 位置：static:318。
- 证据：主放牧区卡的 pill 是『区域 3』。spec:206 与 spec:644 规定有参与时显示『区域 N · 参与 M』。静态自己的 S4 写的是『3 个 · 参与 1』（面包屑 static:455『牧场 › 主放牧区』，区域标题 static:467），所以同一份数据下 S2 应为『区域 3 · 参与 1』。交互版 int:411 已按规则实现，流程 29c PASS。检查 32k FAIL。
- 改哪一侧：改静态原型。static:318 改为『区域 3 · 参与 1』。

**F-02 静态 S7 的越界状态条比 key 多一句**
- 位置：static:626、static:715。
- 证据：静态是『…（隔离栏）。两种情况都不允许保存，请先调整边界或区域。』；文末对照表 static:715 也是『两种情况都不允许保存。』。规格 spec:410 与 key fenceBoundaryRevalidateBad（spec:1094）是『…（{names}）。不允许保存，请先调整边界或区域。』。交互版 int:597 与 key 一致。检查 32l FAIL。
- 改哪一侧：改静态原型，两处删去『两种情况都』。

**F-03 静态 S5c 的重合状态条与 key 不是同一句**
- 位置：static:595。
- 证据：静态是『与安全边界完全重合同样阻断：区域离开预警会与预警区域聚合告警重复。』。规格 spec:547 与 key fenceZoneEqual（spec:1026）是『区域与安全边界完全重合，保存已禁用：区域离开预警会与预警区域聚合告警重复。请调整顶点或缩小区域。』。交互版 int:712 与 key 一致。检查 32m FAIL。
- 改哪一侧：改静态原型，换成 key 全文。

**F-04 静态 S7 的地图区一处缺失、一处多出**
- 位置：static:606 起的 screen-6，具体是 static:615。
- 证据：spec:406 规定地图角标『安全边界 · 拖顶点调整』（key fenceBoundaryMapHint，spec:1081），静态 0 处，交互版在 int:588，流程 32d PASS。静态另有标题『边界预览（虚线 = 正在编辑的安全边界）』（static:615），规格 S7 表（spec:402–412）没有这一行，交互版也没有。图例已有『正在编辑的边界』（spec:407）。检查 32i、32o FAIL。
- 改哪一侧：改静态原型。地图区左上补角标；删掉 static:615 的标题。

**F-05 静态 S5c 的小围栏提示缺参数**
- 位置：static:596。
- 证据：静态是『该围栏较小（D ≥ R），无法计算…』。key fenceZoneSmallFence（spec:1065）是『该围栏较小（D ≥ R，R≈{r}m），无法计算…』。交互版 int:339 含 R≈（源码核对；本轮没有针对这条提示的流程断言）。检查 32n FAIL。
- 改哪一侧：改静态原型，换成 key 全文并填入 R 值。

**F-06 静态原型有规格和交互版都没有的屏内文案**
- 位置与证据（检查 32p FAIL；交互版屏内均为 0 处）：
  - static:438（S3c）：『添加区域走独立的两步表单：基本信息 → 几何（叠加安全边界校验）。』。规格 S3c 表（spec:249–264）没有这一行。
  - static:554（S5b）：『若几何越界或与安全边界完全重合，保存立即禁用，并给出“调整顶点 / 裁剪预览 / 更改预警区域”三条出路。』。规格 S5b 表（spec:345–358）没有说明行。
  - static:471（S4）、static:631（S7）：区域行副文案『0.1 ha · 小围栏』。规格的副文案只有『{area} · 区域告警开/只推进状态/退出评估』（spec:183、spec:288）。
- 影响：这些句子没有 key。留在基线里，T8b 实现时要么硬编码，要么临时造 key。
- 改哪一侧：二选一。建议删掉这四处。如果要保留，则规格对应表补行、§11 补 key、交互版同步。

### Low

**F-07 规格残留『T2/T3 落地』**
- 位置：spec:775。
- 证据：该行写“现有创建/更新路径没有该校验，P4 必须补；T2/T3 落地”。plan 的实际落点是 T2b（plan:297–303）和 T5（plan:322），T3（plan:308–312）不涉及。作者的 R-10 更正记录也写的是 T2b/T5。全文“T2/T3”只此一处。检查 32q FAIL。
- 改哪一侧：改规格，改成『T2b/T5 落地』。

## 5. 已核实项

**指纹与语法**
- `shasum -a 256`：静态 4fbff1b2…d92f5，交互 19d9eefa…a7369，与 spec:23、spec:24 逐字一致。
- 提示词自带的 HTMLParser 脚本：两个文件 errors 均为 0。`node --check` 交互版脚本通过。

**键表与禁用词**
- 提示词脚本输出 keys 271 dups []；场区 14、安全区域 2、子围栏 1。这 17 处逐条看过，全部在合法位置：术语对照表的旧词列（spec:59、spec:67–69）、术语清理规则句（spec:912）、§11.0 的旧文案列（spec:918–928）。
- 自写脚本（/tmp/p4final/keys.py，输出 keys.out）：arb 类 key 268 个，en 空值 0；properties 26 个，其中 §11.0 10 个、§11.9 16 个。
- 整值核对（keycheck.py）：268 个 arb 类 key 逐一与静态渲染文本、交互源码比对。静态缺 111 个，都是静态没有描绘的状态变体（空态、弹层、错误态）。交互缺 5 个：fenceSiteEmptyForbidden（spec:943，A01 文字验收）、fenceZoneModeStatus（spec:1015，int:732 组合出『（默认）』，流程 32c PASS）、fenceSiteCreateForbidden（spec:1146）、fenceSiteBoundaryOverlapValue（spec:1227，演示数据无重叠）、fenceSiteQuotaExceeded（spec:1233，交互版没有配额不足态，R-14 由静态 variant 满足）。
- 反向核对（keycheck_reverse.py）：静态 11 屏的叶子文案逐条找可覆盖的 §11 模板，没有被模板覆盖的句子就是 F-01～F-06 所列，另有纯示例数据（Site 名、数字）。

**plan 任务结构**
- P4-T0～T13 都在，全部不超过 2.5h：T5 2.5h（plan:319），T11 1.5h（plan:366），T12 2h（plan:371），T2c 30min（plan:304），T9a1 与 T9a2 已拆分（plan:343、plan:348）。
- 规格 §14 表 21 行编号连续（spec:1365–1385），含 T2c（行 5）、T9a1（行 13）、T9a2（行 14），工时与 plan 一致。
- plan 残留核对：`/alert-on-exit` 只剩 plan:323（写明由三态端点取代）；`remove-boundary` 在 plan:311；ZONE_DELETED 在 plan:311；SITE_CHANGED 在 plan:309、plan:312、plan:327、plan:329；plan 全文“场区”0 处。

**规格结构**
- §11.6（spec:1158）在 §12（spec:1264）之前；§15.1（spec:1409）在文末，全文 1414 行；C1–C21 编号连续（spec:1270–1290）。

**代码事实（只核对契约）**
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repository/LivestockRepository.java:44`：目前没有按 site 的查询、计数、清空方法，与“T2a 前移”是新工作的描述一致。
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/support/AppOwnershipGuard.java:32`：类存在，未引用 SiteRepository，与 T1 新增 requireSiteInFarm 一致。

**运行时与交互（提示词 §2.D 的 8 项，全部实测 PASS）**

| 项 | 流程 | 实测 |
| --- | --- | --- |
| 1 S2 配额行 | 29a、29b | 交互『已用 7/20』；静态『已用 8/20』 |
| 2 S4 标题行、S2 仅 M>0 显示参与 | 29d、29c、28c | S4 三个 Site 依次为『2 个 · 参与 1』『1 个 · 参与 1』『1 个 · 参与 0』；S2 的 M=0 卡只显示『区域 1』 |
| 3 编辑区域 | 14z、23b、23c | 编辑态标题『编辑区域』且有『更改 ›』；向导上下文不出现，显示『入口已确定』 |
| 4 迁移保存 | 14d、24d、25c | 回到新 Site 的 S4，原 Site 不再有该区域，新 Site 恰好一份 |
| 5 凹边界 | 26b、函数级 metrics | 见 §2 的 R-12，没有“应用裁剪后变 inside” |
| 6 配额不足 variant | 32j | 『已用 20/20』，『＋ 新建』禁用 |
| 7 AppBar 保存 | 30a、30b | 越界后 0.42 且无 data-action；拖回后恢复 |
| 8 向导草稿删区域 | 31a | toast『区域已从草稿移除』，草稿 1→0，仍在向导第 3 步 |

**两套原型与规格一致性（提示词 §2.C）**
- S1、S2、S8 空态：交互版三处整句与规格一致（32a、32b、32g）。静态版没有描绘这三处空态（流程 32 的统计输出里三项均为 False）。这符合 spec:16 的分工（静态版定义版式与文案，交互版定义行为与状态），静态 variant 卡（static:664–677）也没有空态卡，不列为问题。
- S5a 默认『仅状态（默认）』：交互 32c，静态 32h。
- S6『更改 ›』：静态 28g，交互 14z。
- S7：交互 32d（标题、面包屑、工具栏三项、角标、图例三项）；静态工具栏与图例在（32h），角标缺失见 F-04。
- S8：交互 32e（标题、AppBar『＋』、按钮『＋ 新增相邻关系』）、32f（弹层说明句与 spec:503 一致）、32g（空态与 spec:434 一致）；静态画的是非空态，标题与按钮在（32h），静态按约定不画弹层。

**harness 修正说明**
- 09:59 的首轮运行是 125 PASS / 3 FAIL。其中 2 个 FAIL 是 harness 自身问题，已修正：32e 把视图期望写成了 adjacency/None，实际是 adjacency/s1；32h 要求静态画出弹层说明句，而静态按约定不画弹层。
- 其余 125 项断言未改动，重跑仍 PASS。新增的 32k～32q 共 7 项是 F-01～F-07 的机械证据，按设计应当 FAIL，修复后应转 PASS。

## 6. 未运行项

- 没有运行任何后端或 Flutter 构建与测试。本轮是纯文档与原型评审，没有代码改动，不适用。
- 没有运行 Testcontainers、远程集成测试、CI 预检，理由同上。
- 生产实现的 JTS 求交没有运行。目前没有实现，只核对了规格口径（spec:553）和原型行为。
- 浏览器只用了 Chromium headless（视口 480×900）。没有在 WebKit、Firefox 内核和真机上运行。
- 静态缺的 111 个状态变体 key 没有做像素级比对。静态本就不描绘这些状态，只做了渲染文本的整值覆盖检查。
- plan 的工时估算是否合理没有实证，只核对了都不超过 2.5h，且与规格 §14 一致。
- 没有连接数据库，没有部署，没有触碰 dev、test、86、223 环境。

## 7. 最小修复集

1. **改静态原型** static:318：『区域 3』改为『区域 3 · 参与 1』（F-01）。
2. **改静态原型** static:626、static:715：删去『两种情况都』，与 fenceBoundaryRevalidateBad 全文一致（F-02）。
3. **改静态原型** static:595：换成 fenceZoneEqual 全文（F-03）。
4. **改静态原型** S7 地图区：左上补『安全边界 · 拖顶点调整』；删掉 static:615 的标题『边界预览（虚线 = 正在编辑的安全边界）』（F-04）。
5. **改静态原型** static:596：换成 fenceZoneSmallFence 全文，补上 R≈{r}m（F-05）。
6. **改静态原型** static:438、static:554、static:471、static:631：删除规格外文案。若要保留，则改为三者都动：规格对应表补行、§11 补 key、交互版同步（F-06）。
7. **改规格** spec:775：『T2/T3 落地』改为『T2b/T5 落地』（F-07）。
8. 完成后重算静态原型的 sha256 并更新 spec:23；交互原型本轮无修改项，指纹不变。

以上 8 步不涉及设计与 plan。修复后复跑 /tmp/p4final/run_v5.py，预期 135 项全部 PASS。harness 放在临时目录 /tmp/p4final/，需要留档请转存。

## 附：verify_claims 门禁

命令：`python3 -I tools/verify_claims.py docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review.md`

在 `.worktrees/fence-three-level-alert-p2` 根目录执行，2026-12-10 10:57。全文共 4 处路径加行号的引用，全部 PASS。本报告没有引用任何已实现的界面文案，没有反引号包住的 key，也没有写接口路径，所以这三类检查项为 0 条。规格与原型用语一律用『』，已在文首声明，不在本工具的核验范围内。

```
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/Fenc
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repositor
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/Fence
PASS | smart-livestock-server/src/main/java/com/smartlivestock/ | smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/suppo

== 4 PASS / 0 FAIL ==
```
