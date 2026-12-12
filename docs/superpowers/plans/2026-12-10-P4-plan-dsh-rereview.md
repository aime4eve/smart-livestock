# P4 实施计划 · dsh 增量复审（2026-12-10）

> 提示词：`docs/superpowers/plans/2026-12-10-P4-plan-dsh-rereview-prompt.md`。只读复审：除本报告外在工作区未新增或修改任何文件，未部署、未连库、未提交。本轮在本机跑了两组探测（Gradle 目标测试、flutter analyze），产物只落在 build 目录和 /tmp。
> 工作区 `.worktrees/fence-three-level-alert-p2`，分支 `feat/fence-site-management-p4` @ b748df90。
> 引用约定同上轮：『』内是规格或计划用语，尚未实现，非界面文案；规格 §11 的目标 key 不加反引号。
> 缩写（冒号后为行号）：
> - plan = `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`；annex = `docs/superpowers/plans/2026-12-10-P4-plan-substeps.md`；spec = `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`；handoff = `docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`；上轮 = `docs/superpowers/plans/2026-12-10-P4-plan-dsh-review.md`
> - app_route = `Mobile/mobile_app/lib/app/app_route.dart`；router = `Mobile/mobile_app/lib/app/app_router.dart`；route_l10n = `Mobile/mobile_app/lib/core/l10n/app_route_l10n.dart`；shell = `Mobile/mobile_app/lib/app/main_shell.dart`；rdr = `Mobile/mobile_app/lib/app/resource_detail_route.dart`
> - tab = `Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart`；form = `Mobile/mobile_app/lib/features/pages/fence_form_page.dart`；fpage = `Mobile/mobile_app/lib/features/pages/fence_page.dart`；wizard = `Mobile/mobile_app/lib/features/fence_validation/presentation/validation_wizard_page.dart`

## 1. 结论

**PASS_WITH_FIXES：计划主体可执行，但有 2 条 High、5 条 Medium 必须先改进 plan，再开始编码。**

- 上轮 34 项（H1–H5、M1–M14、L1–L8、SI-1–SI-6、审计）：28 条 CLOSED，6 条 PARTIAL（H3、M7、M13、M14、L6、SI-5），0 条 OPEN。
- **能否进入编码**：先改后开工。§7 的 7 条都是文档改动，不需要再评审一轮；改完由主智能体按 §7 逐条核对，再请用户批准编码。
- **阻塞**是两条 High：
  1. S1 列表主体（Site 分组卡片、边界行、区域行三态徽标）和『管理 ›』入口没有 Task，验收项 C1、C2 没有归属（N1）。
  2. 旧路由的验收口径自相矛盾：规格 §9.3 和计划 T13 的内容是『本次全部清理、不保留重定向』，T13 的验证却仍是『无 404 深链』；规格自身还有三处没改干净（N2）。
- 后端第一周就会撞到的是 N3 和 N4：三处验证命令实测不可用，T3 里有一项要到 T5 才能验证。
- 分支前置已满足：P3 已合并 master，P4 分支从合并提交拉出，其上只有文档提交。

## 2. 闭环矩阵

判定口径：CLOSED = 文件可定位且与规格、计划一致；PARTIAL 给出具体行。

| ID | 上轮问题 | 作者处置 | 独立证据 | 判定 |
| --- | --- | --- | --- | --- |
| H1 | S8 无 Task | 新增 T8c | plan:386–389；annex:67–69；spec:1387 | CLOSED（依赖漏 T8a，N9） |
| H2 | 依赖倒置 3 处 | T4 前移；SITE_CHANGED 落 T3；key 前移 T2a | T4 在 plan:340，T3 在 plan:346，T3 依赖含 T4（plan:350）；入口在 T3（plan:348），T6 依赖 T3（plan:362）；三个 key 在 T2a（plan:324） | CLOSED（新引入 1 处，N4） |
| H3 | 验证命令泛称 | 速查表 + 子步命令 | 表在 plan:294–314。实测：三个点前缀匹配不到测试，T2c 的 grep 恒为 0，不带参数的 analyze 基线即失败 | PARTIAL（N3） |
| H4 | 17/20 个 Task 超 30 分钟且无子步 | annex 75 步 | annex 覆盖 22 个 Task；T9a1、T9a2 已重估（plan:391、plan:396）；3 步没有验证（annex:33、annex:40、annex:94） | CLOSED |
| H5 | 环境阻塞未标 | 前置条件 + BLOCKED | plan:291；plan:349；plan:423；plan:428；annex:4 | CLOSED（223 工具链的出处写错，N11） |
| M1 | PUT 契约无落点 | T5 增 | plan:354；annex:40；spec:726；spec:770 | CLOSED |
| M2 | FenceDto 的 mode | T5 增 | plan:353–354；spec:704 | CLOSED |
| M3 | 268 个 ARB key 无分配 | T8i18n | plan:369–373；annex:51–55 | CLOSED |
| M4 | 数据层与路由登记 | T8a、T13 增 | plan:376；plan:432 | CLOSED |
| M5 | 漏默认 bundle | T2c 三文件 | plan:335 | CLOSED（验证命令见 N3） |
| M6 | T4 写 400 | 改 404 | plan:342；spec:719 | CLOSED |
| M7 | T6 端点无契约 | PUT /livestock/site | plan:360；spec:675；annex:44 含用户确认 | PARTIAL：超过 200 条、空列表、目标预警区域已停用时的错误码没写 |
| M8 | T13 漏调用方 | 列五个 | plan:432；五行号在本分支逐一复核仍有效（tab:334、tab:834、fpage:405、form:210、wizard:192） | CLOSED |
| M9 | zoneCount 口径 | 全部未删除行 | plan:348；annex:32；spec:646 | CLOSED |
| M10 | 配额细节 | 409 + 全部未删除行 | plan:330；spec:724；spec:745 | CLOSED（spec:679 残留 409/400） |
| M11 | T8b 可达性依赖后建页面 | 路由壳 | plan:382–383 | CLOSED |
| M12 | T11 装配未写 | 复用 FenceControllerTest | plan:422 | CLOSED（命令缺类，N8） |
| M13 | 几何单测重叠 | Java 归 T12，Dart 归 T9 | annex:111 与 annex:16 都写 JTS 单测；annex:112 与 T2a–T6 的逐步单测重复 | PARTIAL |
| M14 | S1 新增元素无落点 | T8a 补 tiles、空态、标签 | plan:377；『管理 ›』和 S1 分组卡片仍无落点 | PARTIAL（N1） |
| L1 | 基线对比未写 | T12 写明 | plan:427；annex:114 | CLOSED |
| L2 | T7 未列审计事件 | 列 8 个 | plan:365 | CLOSED |
| L3 | l10n 清理时点 | 用户裁决本次清理 | plan:432；spec:814 | CLOSED（带来的矛盾见 N2） |
| L4 | T9a 估时缺依据 | 重估 2h、1.5h | plan:391；plan:396 | CLOSED（基线命令见 N5） |
| L5 | 截图早于图层 | T9pre 前移 | plan:401–404；plan:409；plan:414 | CLOSED |
| L6 | O8、依赖字段、UI 文件与 Key | 部分采纳 | O8 在 plan:382；每个 Task 有依赖；UI Task 仍无文件路径和测试目录 | PARTIAL（N7） |
| L7 | T0 缺视觉保真准备 | 已加 | plan:283 | CLOSED |
| L8 | handoff 写 T1～T12 | 已改 | handoff:46；handoff:50 | CLOSED |
| SI-1 | PUT 非法字段 | 400 | spec:726；spec:770；plan:354 | CLOSED |
| SI-2 | 批量端点 | §8.2 增行 | spec:675；spec:768 | CLOSED |
| SI-3 | zoneCount 口径 | 全部未删除行 | spec:646 | CLOSED |
| SI-4 | 配额错误码 | 409 | spec:724；spec:745 | CLOSED（spec:679 残留 409/400） |
| SI-5 | 旧路由与旧 l10n | 本次全部清理 | plan:432 与 spec:811–814 已改；plan:433 与 annex:119 仍要求『无 404 深链』；spec:152–153、spec:1336 未改 | PARTIAL（N2） |
| SI-6 | 边界缩小越界 | 400 | spec:558；spec:725；plan:354 | CLOSED（plan:348 重复列入 T3，N4） |
| 审计 | 日志还是建表 | 结构化日志 | plan:364–367 | CLOSED（plan §6 开放项 4 未结案，N11） |

## 3. Task 表

估时、依赖取自 plan 各 Task 原文；验证命令取自速查表（plan:298–314）；子步数取自 annex。

| Task | 估时 | 依赖 | 验证命令（速查表行） | 子步 | 判定 |
| --- | --- | --- | --- | --- | --- |
| T0 | ≤30min | — | 终审复跑 PASS（135/135） | — | READY |
| T1 | ≤45min | 无 | 两个目标测试类（plan:298） | 2 | READY（命令先改，N3a） |
| T2a | ≤1.5h | T1 | plan:299 | 3 | READY（同上） |
| T2b | ≤2h | T2a | plan:300 | 4 | READY（同上；JTS 是现有依赖，后端构建脚本第 94 行） |
| T2c | ≤30min | 无 | plan:301 | 2 | READY（grep 先改，N3b） |
| T4 | ≤1h | T1 | plan:303 | 2 | READY（命令先改，N3a） |
| T3 | ≤2h | T2a、T2b、T4 | plan:302 | 5 | NEEDS_SPLIT：T3.4 含『边界 PUT 越界 400』且无验证（N4）；T3.5 远程项按 123 可达性标 BLOCKED |
| T5 | ≤2.5h | T3 | plan:304 | 5 | NEEDS_SPLIT：T5.4 无验证且过载（N12） |
| T6 | ≤1h | T3 | plan:305 | 3 | READY（契约缺口见 M7） |
| T7 | ≤20min | 无 | plan:306（日志路径是占位符） | 1 | READY |
| T8i18n | ≤2h | T2c 之后、T8a 之前 | plan:307 | 4 | READY（analyze 先加参数，N3c） |
| T8a | ≤1.5h | T2a、T5、T8i18n | plan:308 | 3 | MISSING：S1 分组卡片与『管理 ›』（N1）；测试目录未定（N7） |
| T8b | ≤1h | T8a | plan:308 | 3 | READY（测试目录未定，N7） |
| T8c | ≤1h | T4、T8i18n | plan:308 | 2 | READY（依赖补 T8a，N9） |
| T9a1 | ≤2h | T8i18n | plan:309 | 4 | READY（基线命令先换，N5） |
| T9a2 | ≤1.5h | T9a1 | plan:309 | 3 | READY（同上） |
| T9pre | ≤1h | T9a2 | 无（速查表缺行） | 2 | READY（越界态要用 T9b.1 的几何，N12） |
| T9b | ≤2h | T9pre、T8b、T8i18n | plan:310 | 8 | READY（T9b.8 无验证，N12） |
| T9c | ≤1h | T9pre | plan:310 | 3 | READY |
| T10 | ≤1h | T9b、T9c、T9pre | plan:311（截图对照） | 2 | READY |
| T11 | ≤1.5h | T2–T6 | plan:312 | 3 | READY（命令只选一个类，N8） |
| T12 | ≤2h | T2–T6 | plan:313 | 4 | READY（与 T2b.1 重叠，M13；T12.3 本机 BLOCKED；T12.4 按 123 可达性） |
| T13 | ≤1h | T8–T10 | plan:314 | 3 | NEEDS_SPLIT：验收口径矛盾（N2）；清单与估时不足（N6） |

速查表里 T9pre 没有单独一行。T9a1/T9a2 共用 plan:309，T9b/T9c 共用 plan:310。

## 4. 新 Findings

只报新问题和未闭环项。已 CLOSED 的见 §2。

### Blocker

无。

### High

**N1 S1 列表主体和『管理 ›』入口没有 Task**

- 证据：规格要求列表标题行右侧有『管理 ›』，仅 canEditFence 显示（spec:173）；下面是 Site 分组卡片，含边界行、区域行、三态参与徽标、空区域行和底部说明（spec:175–185）。它是 S2 的唯一入口（spec:119）。C1 要求『列表标题右侧为管理 ›』，C2 要求『参与徽标三态正确』（spec:1279–1280）。
- plan 与 annex 里 S1 只出现在三处：plan:377（tiles、空态、只读标签）、plan:417 和 annex:102（地图分层）。现有 tab 文件没有任何按 Site 分组的代码，全文只有第 239 行一处 site，是验证会话的字段。所以整块都是新 UI。
- 影响：S1 是落地屏。不做，C1、C2 不成立，S2–S8 在界面上没有入口。T13 的可达性倒查会暴露问题，但那时没有 Task 承接。
- 上轮 M14 只点了 tiles、空态、标签和『管理 ›』，没有把分组卡片列进去，这是上轮的遗漏。
- 修订：T8a 增加 2 个子步——S1 分组卡片（边界行、区域行徽标）；『管理 ›』入口跳 S2。验证挂 C1、C2。

**N2 旧路由的验收口径矛盾**

- 裁决与已改的地方：spec:151、spec:154、spec:811–814、spec:1409 都是本次移除、不保留重定向、旧深链失效；plan:432 已按裁决写。
- 没改的地方一：plan:433 和 annex:119 仍写『无 404 深链』。路由移除后旧深链必然 404，这条验证不可能通过，除非偷偷加重定向。
- 没改的地方二：规格自身。spec:152–153 仍描述 /fence/form 跳 S2、按 fenceType 跳 S6 或 S7；A13（spec:1336）仍要求『旧路由重定向；深链按 fenceType 分流』。
- 影响：子智能体在 T13 面对互斥的验收，A13 无法判定。
- 修订：plan T13 的验证改为『旧路由未注册，访问返回统一错误页；发布说明写明旧深链失效』。规格删除 spec:152–153，改写 A13。需要用户确认一句：旧深链 404 是预期。

### Medium

**N3 三处验证命令实测不可用**

- (a) Gradle 过滤前缀。速查表 8 行（T1、T2a、T2b、T3、T4、T5、T6、T11）用三个点加类名。实测 `./gradlew test --tests '...AppOwnershipGuardTest' -PexcludeIntegrationTests=true` 失败，报 No tests found for given includes，exit 1；换成星号前缀后 BUILD SUCCESSFUL，exit 0，生成 3 个结果 XML。plan:42 的基线命令用的就是星号写法。日志在 /tmp/p4plan_rereview/ 下的 gradle_dots.log 与 gradle_star.log。
- (b) T2c 的 grep（plan:301）。rg 里反斜杠加竖线是字面竖线，不是『或』。实测现状：原写法 0 行，改成竖线不加反斜杠后 19 行（zh 10 行，默认 bundle 9 行）。也就是说，这条验证在任何改动之前就会通过，证明不了清理完成。
- (c) flutter analyze（plan:307、plan:309）。实测本机基线 15 issues（0 error、1 warning、14 info），exit 1，见同目录的 flutter_analyze_plain.log。`scripts/precheck-ci.sh` 第 43 行用的是 --no-fatal-infos --no-fatal-warnings。
- 另有三个小点：T3、T12 的 IT 类名和 T7 的日志路径是占位符；T5 行缺 FenceApplicationServiceTest，T5.3 的迁移逻辑按 plan:353 属于该类；T11 行缺 SiteControllerTest（N8）。
- 修订：8 行改成星号前缀或全限定类名；T2c 改成竖线写法，并逐 key 断言三个文件的值等于 §11.0 的目标值；analyze 加上 precheck 的两个参数；占位符在对应 Task 开工时填具体值并写回速查表。

**N4 T3 里有一项到 T5 才能验证**

- 证据：plan:348 和 annex:33 把『边界 PUT 子区域越界 400』列在 T3。实现它的 updateGeometry 和 PUT 契约在 T5（plan:354、annex:40），而 T5 依赖 T3（plan:356）。T3.4 本身也没写验证。
- 修订：从 T3 删掉这一项，T5 已有；T3.4 补上验证——三个删除用例加 deleteAlerts=true 返回 400。

**N5 抽取任务的基线命令漏了 4 个测试文件**

- 证据：命令（plan:309、annex:72）只跑 test/features/fence、test/features/ranch 和 1 个单独文件。引用被重构三个文件的测试里，还有 4 个不在范围内：test 根目录的 ranch_fence_tab_alert_nav_test、ranch_fence_tab_inactive_count_test、ranch_fence_tab_select_test，以及 test/features/fence_validation 下的 ranch_fence_validation_badge_test。它们都覆盖 tab 文件。
- 说明：这条命令是上轮我在 §7 给的建议，作者照搬；漏项是建议本身的错。
- 修订：基线改用 precheck 的全量命令（见下）。T9a1.1 记录通过数，T9a2.3 和 T13 复跑对比。

```bash
cd Mobile/mobile_app && find test -name '*_test.dart' -not -path 'test/e2e/*' | xargs env CI=true flutter test --exclude-tags=golden
```

**N6 T13 的清单和估时不足**

- 证据一：移除两条旧路由不只是改 5 个调用方，还要动 5 个结构文件——app_route 第 8、15 行的枚举；router 第 344、349、654 行的路由定义；route_l10n 第 39–41 行的 switch；shell 第 72、80–81 行的特判；rdr 第 29 行。
- 证据二：两个旧页面当前直接引用 55 个 key，其中约 43 个只被这两个页面使用（按 l10n. 直接引用统计，抽取后会减少）。
- 证据三：fenceConflict 路由（app_route:68、router:654）在版本冲突抽进内部编辑器之后是否保留，没写；旧页面文件和旧测试的删除清单也没写。
- 估时：3 个子步、≤1h 承载不了上面这些。
- 修订：T13 拆成 4 到 5 步并重估；写明结构文件清单、fenceConflict 去向、旧页面与旧测试的删除清单；l10n 清理口径写成『删除后无引用的 key』。

**N7 UI Task 没有文件路径和测试目录**

- 证据：T8b、T8c、T9a1、T9a2、T9pre、T9b、T9c、T10、T13 都没有『文件』行，T8a 只有类名。速查表的 T8a/b/c 行只跑 test/features/ranch 与 test/features/fence。新页面如果放在新的 feature 目录，新写的 Widget 测试不会被执行，命令照样通过。
- 修订：每个 UI Task 写出目标目录，lib 与 test 成对；速查表补上对应目录。

### Low

- **N8** T11 的命令只选 FenceControllerTest，而 Site 与 adjacency 矩阵按 T4 的行在 SiteControllerTest。命令补类。
- **N9** T8c 的依赖只写 T4、T8i18n（plan:389）；页面要用 T8a 交付的数据层和控制器。依赖补 T8a。
- **N10** T7 的 8 个事件没有相邻关系增删和牲畜批量分配。前者决定跨区告警是 WARNING 还是 CRITICAL，后者改 home site 基线，建议补两个事件。
- **N11** 计划文本残留：
  - plan:81 的标题仍写『按 ≤30 分钟估算』，而 P4 的 Task 是 45 分钟到 2.5 小时，子步在 annex。
  - plan:12 的分支字段还是 feat/fence-three-level-alert。
  - plan §6 开放项 1、4 已结案（plan:529、plan:532）。
  - plan:291 把『223 无 JDK/Flutter/Gradle/git』记成 dsh 探测。我的探测只拿到 ssh 超时，这个事实来自任务提示词。
- **N12** 子步问题：
  - 三步过载：T2b.1、T5.4、T13.1，各拆 2 步。
  - 三步无验证：annex:33、annex:40、annex:94。
  - T9pre 的『越界态』要用 T9b.1 才交付的 Dart 几何。
  - T10.2 与 T9pre 都写 §10.5 样式。
- **N13** 上轮报告被插入一行：第 4 行加了修复记录指针。行数从我写出的 511 变成 512，其余各节行号整体后移 1，内容未动。评审报告是独立文档，后续请把指针写在修复记录里。

### 规格问题（不计 plan 缺陷，随 plan 一起改，不重开规格评审）

- **S-1** spec:152–153 与 spec:151 矛盾；A13（spec:1336）与 §9.3 矛盾。
- **S-2** spec:679 仍写『整体 409/400』，spec:724 已定 409。
- **S-3** spec:592 仍写『P4-T6 必须在归属变更时写入并重基线』，§8.6 清单也没有这一行。计划现在是 T3 交付入口、T6 复用，规格应同步。
- **S-4** spec:1400 说旧 PUT /fences/{id}/alert-on-exit 由 participation 取代。代码里没有这个端点，前后端全文检索都是 0 处，这是计划草稿期的遗留，删除这句。
- **S-5** 必跑命令（spec:1346–1353）：远程集成脚本没带 --target，按 plan §0.4 的 P-R1，默认会排除 integration 包；flutter analyze 没带 --no-fatal 参数。

## 5. 分支与环境核实

分支：

- 当前分支 feat/fence-site-management-p4，跟踪 origin 同名分支。工作区干净，只有 5 项未跟踪的 P2 验收产物，与 P4 无关。
- HEAD b748df90。它的父提交 e02b9494 是 P3 合并进 master 的 merge commit；git merge-base --is-ancestor e02b9494 HEAD 输出 BASE_OK。
- P3 头提交 94d6ecee 已在 origin/master，MR !30 的 head 指向它。
- e02b9494 之后只有 3 个文档提交。git diff --stat e02b9494 HEAD 只含 docs/ 与 prototypes。
- 计划已写明『P4 从 master 拉、不得堆在 P3 分支』（plan:288）。
- 本地 master 分支停在 4abbd272，落后 origin/master。在本机切 master 之前要先拉取，否则会从旧基线开分支。

环境（17:14 复测）：

| 环境 | 实测 | 对计划的影响 |
| --- | --- | --- |
| 123 dev :19080 | HTTP 200 | dev 部署与 curl 冒烟可用 |
| 123 GitLab :80 | HTTP 302 | MR 流程可用 |
| 123 testbed | ssh 通；Docker server 29.10.0，47 个容器在跑 | T3.5、T12.4 的远程集成当前可跑；不可达时按 plan:291 标 BLOCKED |
| 本机 | 没有 Docker；Java 21.0.4、Flutter 3.41.5 | T12.3 的 Testcontainers 本机必然 BLOCKED |
| 223 | 本轮未测（上轮 ssh 超时） | 不是构建机 |

原型指纹未变，与 spec:23–24 一致：静态 1d31905f…cf263d，交互 19d9eefa…a7369。规格只核了与计划相关的章节，没有重审。

## 6. 未运行项

- 没有运行计划里的目标测试，只跑了 AppOwnershipGuardTest 的 3 个测试类，目的是验证过滤写法。
- flutter analyze 只跑了不带参数的一种写法，用来取基线。
- 没有运行 flutter test：T9a1 的通过数基线没有实测，只核对了命令覆盖的文件范围。
- 没有运行 `./scripts/remote-integration-test.sh`：它会向 123 同步源码，本轮只读。
- 没有部署、没有连库、没有提交或推送。
- 没有跑浏览器与截图。
- 223 未复测。

## 7. 最小修复集

进入编码前，按顺序落实，均为文档改动：

1. **N1**：T8a 增加 S1 分组卡片和『管理 ›』入口两个子步，验证挂 C1、C2。
2. **N2**：T13 的验证改成『旧路由未注册，返回统一错误页』；规格删除 spec:152–153、改写 A13；用户确认旧深链 404 是预期。
3. **N3**：速查表 8 行的过滤前缀改成星号；T2c 的 grep 改成竖线并逐 key 断言；analyze 加两个参数；T5 行补类；占位符填值。
4. **N4**：从 T3 删掉『边界 PUT 越界 400』，T3.4 补验证。
5. **N5**：T9a1、T9a2 的基线命令换成 precheck 的全量命令。
6. **N6**：T13 重拆并重估，补结构文件清单、fenceConflict 去向、旧页面与旧测试的删除清单。
7. **N7**：UI Task 写出 lib 与 test 的目标目录，速查表补目录。

N8–N13 在对应 Task 开工前改。规格 S-1 到 S-5 随 plan 一起改。

## 附 A：必跑检查实测

- git log 前三条：b748df90、69f40dea、32025fea，均为文档提交；BASE_OK。
- plan 检索：P4-T 标题 23 个（plan:279–431）；BLOCKED 出现在 plan:291、plan:302、plan:313、plan:423、plan:428；『场区』只剩 plan:301 的 grep 命令本身；/alert-on-exit 0 处；T4 标题写明排在 T3 之前（plan:340），T3 依赖 T4（plan:350），T6 依赖 T3（plan:362）。
- 规格检索：批量端点在 spec:675 与 spec:768；配额 409 在 spec:724 与 spec:1240；越界 400 在 spec:558、spec:725、spec:1241；非法字段 400 在 spec:726 与 spec:1242；本次全部清理在 spec:151 与 spec:814；SITE_CHANGED 在 spec:592 与 spec:1380。
- handoff 检索：P4-T1～T13 在 handoff:46 与 handoff:50；T1～T12 已无。
- 原型指纹：见 §5。

## 附 B：verify_claims 门禁

```

== 0 PASS / 0 FAIL ==
```
