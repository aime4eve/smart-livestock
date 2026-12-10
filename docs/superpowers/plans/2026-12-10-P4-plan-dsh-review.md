# P4 实施计划 · dsh 独立评审（2026-12-10）

> 提示词：`docs/superpowers/plans/2026-12-10-P4-plan-dsh-review-prompt.md`。只读评审：除本报告外未新增或修改任何文件，未部署、未连库、未提交、未推送。
> 修复记录：`docs/superpowers/plans/2026-12-10-P4-plan-dsh-review-response.md`（计划重写 + 子步 annex + SI 裁决）。
> 工作区 `.worktrees/fence-three-level-alert-p2`，分支 `feat/fence-gps-quality-p3` @ 94d6ecee。
> 引用约定：『』内是规格或计划用语，尚未实现，非界面文案。规格 §11 的目标 key 尚未进入 arb 与 properties，不加反引号；反引号内只放已存在的 key、路径、命令和代码标识符。
> 行号缩写（冒号后为行号）：
> - plan = `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`；spec = `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`；handoff = `docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`
> - FAS = `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java`；FAIS = `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertInvalidationService.java`；engine = `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java`；FCC = `smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java`；SDFR = `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/SpringDataFenceRepository.java`；FCT = `smart-livestock-server/src/test/java/com/smartlivestock/ranch/interfaces/FenceControllerTest.java`
> - DDL = `smart-livestock-server/src/main/resources/db/migration/V20261207100300__fence_site_constraints.sql`；MSG = `smart-livestock-server/src/main/resources/messages.properties`；RITS = `scripts/remote-integration-test.sh`
> - wizard = `Mobile/mobile_app/lib/features/fence_validation/presentation/validation_wizard_page.dart`；tab = `Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart`；form = `Mobile/mobile_app/lib/features/pages/fence_form_page.dart`；fpage = `Mobile/mobile_app/lib/features/pages/fence_page.dart`；rdr = `Mobile/mobile_app/lib/app/resource_detail_route.dart`；shell = `Mobile/mobile_app/lib/app/main_shell.dart`；perm = `Mobile/mobile_app/lib/core/permissions/role_permission.dart`

## 1. 结论

**FAIL：现在不能进入编码。**

- FAIL 的意思是『现在不能开工』，不是方案有问题。后端主干成立：§8.2 的 15 个端点（spec:658–672）都有对应 Task，§8.6 的 10 行后端对象（spec:755–764）有 9 行落点，依赖方向（plan:288）和 T9a1/T9a2 先于 T9b/T9c/T10 的顺序正确。
- 不能开工的四类原因：
  1. **覆盖漏项**。S8 整屏没有 Task；`PUT /fences/{fenceId}` 的契约变更、FenceDto 的 mode、268 个 ARB key、SITE_CHANGED 的写入方法都没有落点（§3 的 MISSING 共 5 项）。
  2. **依赖倒置 3 处**（§4）：T3 先于 T4、T6 用到它们才交付的方法；T2a 先于 T2b 用到错误码 key。
  3. **验证不可执行**。除 T0 外，19 个 Task 的验证没有一条可复制的命令，全是『单测/curl/回归』泛称（H3）。
  4. **粒度超标**。17/20 个 Task 超过 30 分钟且没有子步，违反 plan:81 自述的『按 ≤30 分钟估算』（H4）。
- **前置条件未满足**：P3 还没合并进 master。当前分支领先 origin/master 5 个提交，GitLab 上没有指向这些提交的 MR 引用；plan:62 和 handoff:48、handoff:53 要求 P4 从 P3 合并后的 master 拉新分支。
- **出口**：按 §8 的 10 条修订 plan（纯文档改动，不动规格与原型），P3 MR 合并并从 master 拉出 P4 分支后即可开工。修订后做一次增量核对即可，不需要重审规格或原型，也不需要再走一轮完整 plan 评审。
- **环境事实与提示词不同**：探测时 123 可达（dev 200、GitLab 302、testbed ssh 通且有 Docker），详见 §5。

## 2. Task 表

plan 没有逐 Task 的依赖字段，也没有写 UI Task 的目标文件；『依赖』一列是按 Task 顺序推出来的。验证命令与反例两列是 plan 原文。

| Task | 估时 | 覆盖对象 | 改动文件/类（plan 原文） | 验证命令（plan 原文） | 反例（plan 原文） | 依赖 | 判定 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| T0 | ≤30min | 规格 + 两套原型冻结 | 规格、两套原型 HTML | 终审复跑 PASS（135/135）；实现与截图逐屏逐流程一致（plan:283） | — | — | READY |
| T1 | ≤45min | requireSiteInFarm；FenceController.updateFence 补注解；依赖方向 | AppOwnershipGuard、FenceController | 单测；未授权 403（plan:289） | 未授权 403 | — | NEEDS_SPLIT |
| T2a | ≤1.5h | Site 的 list/get/rename；DTO；LivestockRepository 三个 site 方法 | CreateSiteCommand、SiteApplicationService、SiteController、LivestockRepository | curl；单测；重名/跨 farm/按 site 计数反例（plan:295） | 重名、跨 farm、按 site 计数 | T1 | NEEDS_SPLIT |
| T2b | ≤2h | `POST /sites` 原子创建；`POST /fences` 单条；几何合法性；§11.9 错误码 | SiteApplicationService、FenceApplicationService、CreateFenceCommand、properties | curl；单测；配额/包含/几何/单条创建反例（plan:302） | 配额不足、包含、几何、单条创建 | T2a | NEEDS_SPLIT |
| T2c | ≤30min | §11.0 的 10 个 key + 默认站点名 | messages zh/en、FAS | grep 禁用词 0 处；T11 加断言（plan:306） | — | — | READY（先改 M5） |
| T3 | ≤2h | status 与停用级联；删 Site；deleteZone/deleteBoundary/removeBoundary | SiteApplicationService、FenceApplicationService | 断言告警/归属/相邻/SITE_CHANGED；删除约束 409；远程集成测试（plan:312） | 删除约束 409 | T2b；实际还依赖 T4、T6（倒置） | NEEDS_SPLIT |
| T4 | ≤1h | Adjacency 写方法 + 三个端点 | SiteAdjacencyRepository、JpaSiteAdjacencyRepositoryImpl | 跨 farm 400；相邻/非相邻单测（plan:317） | 跨 farm、自连、重复 | T1 | NEEDS_SPLIT |
| T5 | ≤2.5h | 参与三态；迁移；更新几何 | FenceParticipationService、FenceApplicationService | curl；单测；三态/降级/迁移/更新几何/告警重算（plan:324） | 三态、降级、迁移、更新几何、告警重算 | T3 | NEEDS_SPLIT |
| T6 | ≤1h | `PUT /livestock/{id}/site` + 批量；SITE_CHANGED | 未写类 | curl；批量；联调；SITE_CHANGED 写入断言（plan:329） | — | T2a | NEEDS_SPLIT |
| T7 | ≤20min | 结构化审计日志 | 未写 | 日志字段可检索（plan:333） | — | — | READY |
| T8a | ≤1h | S2、重命名入口、O6、配额用量 | 未写 | flutter analyze；可达性；截图对照 S2（plan:337） | — | T2a、T5 | NEEDS_SPLIT |
| T8b | ≤1h | S4；O1/O2/O4/O7 入口 | 未写 | 截图对照 S4；入口可达性（plan:341） | — | T8a | NEEDS_SPLIT |
| T9a1 | ≤1h | 抽绘制、轨迹、GPX/XLSX、手动坐标 | FenceFormPage、FencePage（目标文件未写） | 旧能力回归；flutter analyze（plan:346） | — | — | NEEDS_SPLIT |
| T9a2 | ≤1h | 抽顶点、版本冲突、未保存确认 | 同上 | 同上（plan:350） | — | T9a1 | NEEDS_SPLIT |
| T9b | ≤2h | S3 向导；S5/S6 区域表单 | 未写 | 表单校验；关键路径截图/录屏；几何算法单测（plan:355） | — | T9a2 | NEEDS_SPLIT |
| T9c | ≤1h | S7 | 未写 | 截图/交互；几何算法单测（plan:359） | — | T9a2 | NEEDS_SPLIT |
| T10 | ≤1h | S1/S3b/S5b/S6/S7 多边形分层 | 未写 | 地图走查截图（plan:364） | — | T9b、T9c | NEEDS_SPLIT |
| T11 | ≤1.5h | 端点角色矩阵；术语断言 | 未写 | 参数化 403/200 用例；术语 grep 断言（plan:369） | WORKER 403 | T2–T6 | NEEDS_SPLIT |
| T12 | ≤2h | 单测 + 集成 + 几何单测 | 未写 | 目标测试通过 + 远程集成测试输出（plan:374） | — | T2–T6 | NEEDS_SPLIT；BLOCKED 未标 |
| T13 | ≤1h | S1 入口移除；旧路由重定向；死路径清理 | 未写文件名（只点名 `_AddFenceButton`） | 路由测试；可达性倒查；无 404 深链（plan:380） | 旧路由 404 | T8–T10 | NEEDS_SPLIT |

合计：READY 3 个（T0、T2c、T7），NEEDS_SPLIT 17 个，另有 S8 无 Task。

每个 Task 的问题与最小修订：

| Task | 问题 | 最小修订 |
| --- | --- | --- |
| T0 | 没有『视觉保真准备』子步（截图基线、走查工具）。令牌已同源：抽检 14 个派生令牌在 `AppColors` 中全部存在 | 加一条截图基线准备（L7） |
| T1 | 验证无测试类名（H3）；45 分钟无子步 | 按 §7 拆 2 步 |
| T2a | 重命名先用错误码 key，key 在 T2b 才落（H2c）；DTO 类名、Livestock 落点类未写；验证泛称 | §11.9 的 nameRequired、nameExists、notFound 挪到 T2a；写明 SiteSummaryDto、SiteDetailDto |
| T2b | 配额错误码、HTTP 状态、计数口径未定（M10）；验证泛称 | 补口径；按 §7 拆 4 步 |
| T2c | 漏默认 bundle messages.properties（M5） | 三个文件一起改，验证给路径 |
| T3 | 依赖 T4 的 deleteBySiteId、T6 的 SITE_CHANGED 方法（H2a、H2b）；zoneCount 口径未定（M9）；远程集成未标 BLOCKED（H5） | 顺序调整；新增方法落点；补口径 |
| T4 | 『跨 farm 400』与规格 404 矛盾（M6）；排序在 T3 之后（H2a） | 改 404；提前到 T3 之前 |
| T5 | `PUT /fences/{fenceId}` 契约变更无落点（M1）；升级不回溯无反例；FenceDto 的 mode（M2） | 补契约条目与反例；按 §7 拆 5 步 |
| T6 | 端点无契约（M7）；类未写 | 先定契约再编码 |
| T7 | 未列审计事件清单（L2） | 列事件名 |
| T8a | 无数据层、无 FarmScoped 控制器（M4）；i18n 无 key 分配（M3）；无 widget 测试 | 加数据层子步 |
| T8b | 入口可达性依赖 T9b/T9c 才建的页面（M11）；S8 缺失（H1） | 先注册路由壳；新增 S8 Task |
| T9a1 | 估时缺依据（L4）；验证无命令 | 先记基线再抽取 |
| T9a2 | 同上 | 同上 |
| T9b | 截图验证依赖 T10 的图层（L5）；估时偏紧 | 图层前移；按 §7 拆 8 步 |
| T9c | 同上 | 同上，拆 3 步 |
| T10 | S1 新增元素无落点（M14） | 补 S1 tiles、空态、只读标签 |
| T11 | 测试装配未写明（M12）；BLOCKED 未标（H5） | 写明复用 `FenceControllerTest` 的装配 |
| T12 | 与 T2b/T5/T9b 的几何单测范围重叠（M13）；基线对比未写（L1）；BLOCKED 未标（H5） | 划清归属；加基线对比 |
| T13 | 漏 P2 验证向导的旧入口（M8）；l10n 清理范围与规格不一致（L3）；新路由未登记（M4） | 列调用方清单逐个处置 |

## 3. 覆盖矩阵

### 3.1 后端类/方法（§8.6，spec:755–764）

| 规格对象 | 落点 | 状态 |
| --- | --- | --- |
| requireSiteInFarm（spec:755） | T1（plan:286） | 有 |
| FenceController.updateFence 补注解（spec:763） | T1（plan:287） | 有 |
| CreateSiteCommand（spec:756） | T2a（plan:293）；createSite 在 T2b（plan:298） | 有 |
| SiteApplicationService：list/get/rename（spec:757） | T2a（plan:293） | 有 |
| SiteApplicationService：updateStatus/deleteSite | T3（plan:309、plan:310） | 有 |
| SiteController（spec:758） | T2a（plan:293）；status 在 T3；adjacency 子资源在 T4（plan:316） | 有 |
| SiteAdjacencyRepository 写方法（spec:759） | T4（plan:315） | 有，但 T3 先用（H2a） |
| LivestockRepository 的 site 查询/计数/清空（spec:762） | T2a（plan:293） | 有 |
| FenceParticipationService（spec:760） | T5（plan:320） | 有 |
| createBoundary、createZone（spec:761） | T2b（plan:301） | 有 |
| updateGeometry、updateSite（spec:761） | T5（plan:322） | 有 |
| deleteZone、deleteBoundary、removeBoundary（spec:761） | T3（plan:311） | 有 |
| `UpdateFenceCommand` 与 `FenceController` 的 PUT 契约（spec:764） | 无 | **MISSING**（M1） |
| 牲畜归属变更写 SITE_CHANGED 并重基线（spec:592） | T3（plan:309）和 T6（plan:327）都要求，没有 Task 交付方法 | **MISSING**（H2b） |

### 3.2 端点（§8.2，spec:658–672）

| 端点 | 落点 | 状态 |
| --- | --- | --- |
| GET /sites、GET /sites/{siteId}、PUT /sites/{siteId} | T2a | 有 |
| POST /sites | T2b（plan:298） | 有 |
| PUT /sites/{siteId}/status、DELETE /sites/{siteId} | T3 | 有 |
| POST /fences | T2b（plan:299） | 有 |
| PUT /fences/{fenceId} | T5（plan:322），只写了几何合法性 | 部分落点（M1） |
| PUT /fences/{fenceId}/site、PUT /fences/{fenceId}/participation | T5（plan:320、plan:321） | 有 |
| DELETE /fences/{fenceId}、POST /fences/{fenceId}/remove-boundary | T3（plan:311） | 有 |
| adjacency 的 GET/POST/DELETE | T4（plan:316） | 有 |
| livestock 归属端点与批量（不在 §8.2） | T6（plan:327） | 计划有、规格无（SI-2）；契约未定（M7） |

### 3.3 UI（§5）

| 对象 | 落点 | 状态 |
| --- | --- | --- |
| S1 | 图层 T10（plan:362）；入口移除 T13（plan:377） | 部分落点：tiles『预警区域』、两种空态、『只读监控』标签没有 Task（M14） |
| S2 | T8a（plan:336） | 有 |
| S3（3a/3b/3c） | T9b（plan:353） | 有 |
| S4 | T8b（plan:340） | 有 |
| S5、S6 | T9b（plan:353） | 有 |
| S7 | T9c（plan:358） | 有 |
| S8（spec:99、spec:125、spec:426） | 无。plan:277–380 没有出现 S8 | **MISSING**（H1） |
| O1、O2、O4 | T8b 只写『入口』（plan:340） | 部分落点：弹层本体未写 |
| O3 GPX 导入弹层 | T9a1（plan:344） | 有（隐含）；C19 验证未写 |
| O5 重命名弹层 | T8a 只写『入口』（plan:336） | 部分落点 |
| O6 | T8a（plan:336） | 有 |
| O7 新增相邻关系弹层（spec:435） | T8b 只写『入口』 | **MISSING** 本体（随 S8） |
| O8 Toast（spec:107） | 无 | **MISSING**（L6） |
| 旧入口、旧路由（spec:148–154、spec:801–808） | T13（plan:377–380） | 部分落点（M8） |

### 3.4 文案、术语、数据与错误

| 规格对象 | 落点 | 状态 |
| --- | --- | --- |
| §11.0 的 10 个 properties key + 默认站点名（spec:916–928） | T2c（plan:305） | 部分落点：漏默认 bundle（M5） |
| §11.9 的 16 个后端 key（spec:1243–1260） | T2b（plan:301） | 部分落点：T2a 先用（H2c） |
| §11.1–11.8 的 268 个 ARB key 与英文同步 | 只有 plan:336 一句『i18n 同 Task』 | **MISSING** 分配与 `flutter gen-l10n`（M3） |
| 参与三态映射（spec:647–649） | T5 | 有 |
| resolved_type 总表（spec:586–592） | ZONE_ALERT_OFF、ZONE_DISABLED 在 T5；ZONE_DELETED、FENCE_DISABLED、SITE_DISABLED 在 T3 | 部分落点：SITE_CHANGED 无方法（H2b） |
| 停用 Site 后围栏退出评估 | 引擎已按 ACTIVE Site 过滤（engine:275–289） | 已具备，T3 不需改引擎 |
| 几何合法性 | T2b（plan:300）、T5（plan:322）、T12（plan:372） | 有 |
| 配额 1+N（spec:676） | T2b（plan:298） | 部分落点（M10） |
| 版本冲突 409（spec:719） | T5 只写了请求体带 expectedVersion（plan:321） | 部分落点：未写 409 与新 key |

## 4. 依赖、顺序与分支

成立的部分：

- 依赖方向 `SiteApplicationService` → `FenceApplicationService` → `SiteRepository`（plan:288）正确。
- LivestockRepository 的 site 方法在 T2a 前移，早于 T6（plan:293、plan:327）。
- T9a1/T9a2（plan:343、plan:348）先于 T9b/T9c/T10（plan:352、plan:357、plan:361）。
- T13 排在 UI 入口切换之后；旧路由保留一个版本（plan:378）。
- 串行执行有明文（plan:36）；『主智能体评审、子智能体先评估再修』没有在 plan 重申，按 AGENTS §3 默认生效（L6）。

必须调整的部分：

1. **T4 提到 T3 之前**，或把 deleteBySiteId 挪进 T3（H2a）。
2. **SITE_CHANGED 的方法落点放进 T3**，T6 复用（H2b）。
3. **§11.9 的 key 按使用它的 Task 落**，T2a 先拿 nameRequired、nameExists、notFound（H2c）。
4. **新增 S8 的 Task**，排在 T13 之前（H1）。
5. **新增 i18n 基线 Task**，排在 T8a 之前（M3）。
6. **多边形图层前移**到 T9b 之前，或写明 T9b/T9c 的截图验证以 T10 完成后为准（L5）。
7. **T8b 的入口可达性验证**移到目标页面存在之后，或先注册路由壳（M11）。

调整后的建议顺序：T0 → T1 → T2a → T2b → T2c → T4 → T3 → T5 → T6 → T7 → i18n 基线 → T8a → T8b → S8 → T9a1 → T9a2 → 图层 → T9b → T9c → T10 余下部分 → T11 → T12 → T13。

分支：

- 工作区在 `feat/fence-gps-quality-p3`，领先 origin/master（ac83a17d）5 个提交，落后 0 个。
- P1（efcbaff7）、P2（2a71814c、1e16daba）已在 origin/master；P3 头提交 94d6ecee 不在。
- `git ls-remote origin 'refs/merge-requests/*/head'` 返回 27 个引用，没有一个指向 P3 的提交；handoff:19 也写明『本分支未推送、未开 MR』。
- 所以 P4 现在不能开工：plan:62、handoff:48、handoff:53 要求先合并 P3，再从 master 拉 P4 分支。plan 的 P4 段没有写这个前置条件，也没有写 P4 分支名。

## 5. 环境阻塞

| 环境 | 提示词所述 | 本轮实测（2026-12-10 15:08–15:13） | 影响 |
| --- | --- | --- | --- |
| 123 dev :19080 | 不可达，返回 000 | HTTP 200 | dev 部署与 curl 冒烟可用；本轮未部署 |
| 123 GitLab :80 | 返回 000 | HTTP 302 | MR 流程可用 |
| 123 testbed（/data/agentic/ci-testbed） | 不可达 | ssh 通；目录在；Docker server 29.10.0，47 个容器在跑；Java 17.0.21.1 | 远程集成脚本可达；本轮未实跑 |
| 223 | 只有 Docker，不能当构建机 | ssh 20 秒超时（Connection timed out during banner exchange），exit 255 | 工具链无法核实；与『不能当构建机』不冲突 |
| 本机 | 有 Java/Flutter/Node，无 Docker | docker: command not found；Java 21.0.4、Flutter 3.41.5、Node v24.22.3、Gradle 8.7 | Testcontainers 和真库集成本机跑不了 |

- 提示词里『123 不可达』是断电期间的事实，探测时已恢复。plan 不应写死某一种状态，而要写清三种口径。
- 本机 Java 21、testbed Java 17，工程 `sourceCompatibility = '17'`，两边都能编译。

必须标 BLOCKED 的验证：

| 验证 | 位置 | 123 可达时 | 123 不可达时 |
| --- | --- | --- | --- |
| 远程集成测试（Testcontainers） | plan:312、plan:374 | `./scripts/remote-integration-test.sh --target <IT 类名>` | **BLOCKED**，不得标记通过 |
| 角色矩阵 | plan:369 | 复用 `FenceControllerTest` 的装配（Mockito + standalone MockMvc + 方法安全代理，FCT:79、FCT:141、FCT:511）则本机可跑 | 写成集成测试则 BLOCKED；plan 未写明是哪一种 |
| curl 冒烟 | plan:295、plan:302、plan:324、plan:329 | 先 `./scripts/deploy.sh dev` 再逐端点打 | **BLOCKED** |
| 截图与走查 | plan:337、plan:341、plan:355、plan:359、plan:364 | 本机 Flutter 可用，或部署后走查 | 不受 123 影响 |

- RITS 已修 P-R1：`--target` 分支清空了 GRADLE_PROPS（RITS:52），目标类在 integration 包下不会被排除。
- T2b/T3 涉及的真库约束（Site 名称唯一、boundary 唯一、FK 无级联、删除约束）只有真库能验证；plan 只写了『远程集成测试』，没写用例名和失败口径（H5、M9）。

## 6. Findings

### Blocker

无。

### High

**H1 S8『预警区域相邻关系』整屏没有 Task**

- 证据：规格有 S8（spec:99、spec:125、spec:426–435），验收有 C9（spec:1278）、A11（spec:1325）、A16 的『S1–S8 截图』（spec:1331）、§12.1 流程 10（spec:1303）。plan:277–380 没有出现 S8；UI Task 只覆盖 S2（plan:336）、S4（plan:340）、S3/S5/S6（plan:353）、S7（plan:358）和图层（plan:362）。T4（plan:315）只有后端 API；T8b 的『O7 入口』（plan:340）不是页面。
- 影响：相邻关系只能靠 API 配置，O7 弹层和 C9 无法交付。
- 建议：新增 T8c，交付 S8 页面、路由、O7 弹层、解除操作、自连与重复提示；文案用 §11.5 的 14 个 fenceAdjacency key（spec:1117–1130）；验证含 C9 和流程 10。

**H2 依赖倒置 3 处**

- H2a：T3 删 Site 要先删 site_adjacency（plan:310），因为 FK 无级联（DDL:48、DDL:49）；但 deleteBySiteId 在 T4 才建（plan:315）。
- H2b：T3 停用 Site 要『牲畜 site_id 置空后写 SITE_CHANGED 并触发 P2-T11 重基线』（plan:309），而这个执行点在 T6（plan:327；spec:592）。代码里没有这个方法：FAIS 只有 invalidateGeometry（FAIS:41）和 resolveAll（FAIS:59）；engine 的 rebaseline 是 private（engine:163）；main 下没有 SITE_CHANGED 的写入。
- H2c：T2a 的重命名需要 error.site.nameRequired 和 error.site.nameExists（spec:708），plan:301 却把『后端错误码按 §11.9 落库』放在 T2b。
- 建议：见 §4 的调整 1–3。H2b 还要定义可验证的行为：旧 Site 的 ACTIVE 告警被 AUTO_RESOLVED 且 resolved_type=SITE_CHANGED，下一帧按新归属评估（基础设计 `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` 第 463 行）。

**H3 验证命令全是泛称**

- 证据：plan:289『单测；未授权 403』、plan:295『curl；单测』、plan:346 与 plan:350『旧能力回归；flutter analyze』、plan:369『参数化 403/200 用例』、plan:374『目标测试通过 + 远程集成测试输出』。没有测试类名、curl 路径或目标测试路径。
- 影响：子智能体无法独立判定通过；plan:32 的『编译 → 目标测试 → 记录输出』没有目标可执行；与 AGENTS §0 的红线（交付必须附实际执行过的命令）冲突。
- 建议：每个 Task 写出可复制的命令，例如：

```bash
cd smart-livestock-server && ./gradlew test --tests 'com.smartlivestock.ranch.interfaces.support.AppOwnershipGuardTest'
./scripts/remote-integration-test.sh --target <IT 类名>
cd Mobile/mobile_app && flutter analyze --no-fatal-infos --no-fatal-warnings
cd Mobile/mobile_app && flutter test test/features/fence test/features/ranch test/features/pages/fence_form_locate_test.dart
cd Mobile/mobile_app && flutter gen-l10n
```

**H4 17/20 个 Task 超过 30 分钟且无子步**

- 证据：plan:81 写明『按 ≤30 分钟估算』，P1–P3 的 Task 都是 ≤30min。P4 只有 T0、T2c、T7 达标，其余从 45 分钟到 2.5 小时，没有子步。
- 建议：按 §7 拆解。

**H5 环境阻塞没有标注**

- 证据：plan:277–380 没有出现 BLOCKED 或『不可标记通过』；plan:312、plan:374 依赖 123 testbed；plan:369 依赖方法安全容器。
- 建议：T3、T11、T12 各写三行：本机能跑什么、必须远程跑什么、123 不可达时标 BLOCKED。

### Medium

**M1 `PUT /fences/{fenceId}` 的契约变更没有落点**

- 证据：spec:764 要求接收 shape 白名单、siteId 不入 update、不接收 alertOnExit、旧 status 忽略。plan:277–380 没有出现 UpdateFenceCommand；T5 只写了『更新路径同样做几何合法性』（plan:322）。现有 updateFence 的冲突文案是硬编码中文（FAS:221、FAS:248、FAS:282），前端编辑仍在发 `body['status']`（form:952）。
- 建议：T5 加一条契约条目；把三处冲突文案换成新 key error.fence.versionConflict；反例覆盖 PUT 带 siteId、alertOnExit、status。

**M2 FenceDto 的 mode 没有落点**

- 证据：spec:701『FenceDto 增补：mode（由 active/alertOnExit 推导）』；plan:277–380 没有出现 FenceDto。
- 建议：放进 T5，前端徽标依赖它。

**M3 268 个 ARB key 没有分配，也没有 gen-l10n**

- 证据：§11.1–11.8 共 268 个 ARB key，其中只有 10 个通用词已在 app_zh.arb。plan 只有 plan:336 一句『i18n 同 Task』；`flutter gen-l10n` 是规格必跑命令（spec:1281、spec:1340），plan:277–380 没有出现。
- 建议：T8a 之前新增 i18n 基线 Task，按 §11 分四批落 zh/en，跑 gen-l10n 和 analyze；UI Task 只引用。

**M4 前端数据层与牧场切换规则缺失**

- 证据：AGENTS §5 要求使用 farm-scoped API 的控制器继承 FarmScoped 基类并在 build 开头调用 `watchActiveFarmId()`；plan:277–380 没有出现 Repository、Provider、FarmScoped、watchActiveFarmId。rdr:29 把 `/fence/form` 列为切牧场必须离开的草稿页，新的草稿页 S3、S5、S6、S7 需要同样登记；shell:72、shell:80 对 `/fence` 的特判，重定向后的 S6/S7 也要处理。
- 建议：T8a 加数据层子步；T13 加路由登记子步。

**M5 T2c 会漏默认 bundle**

- 证据：plan:305 写『修改 10 个 properties key 的 zh/en』。默认 bundle messages.properties 也含旧词，共 9 处（MSG:94、MSG:95、MSG:97、MSG:100、MSG:101、MSG:103、MSG:106、MSG:107、MSG:108）。plan:306 的验证『grep 禁用词 0 处』会失败。
- 建议：写明三个文件；验证给全路径和修后计数（三个文件均为 0）。

**M6 T4 的『跨 farm 400』与规格矛盾**

- 证据：规格统一 404（spec:716、spec:755）；T1 也写 404（plan:286）；plan:317 却写 400。
- 建议：改为 404。

**M7 T6 的端点没有契约**

- 证据：plan:327 有 `PUT /livestock/{id}/site` 和『批量分配必做』，但批量路径、请求体、上限、部分失败语义、错误码都没写，也没写类。T5 有『由本 Task 正式定义』（plan:323），T6 没有对应句。
- 建议：T6 先定契约并经用户确认，再编码。

**M8 T13 漏了 P2 验证向导的旧入口**

- 证据：wizard:192 的 `_openFenceForm()` push `/fence/form`，返回后立刻弹出 `fenceValidationBackfillNotice`；入口卡 Key 是 wizard-new-fence-option（wizard:261）。T13 把 `/fence/form` 重定向到 S2（plan:378）后，这个 await 立即返回，提示会在用户还没创建时弹出，用户也不会回到向导。plan:377–380 没有列任何调用方。
- 建议：T13 列出全部调用方并逐个处置，至少五个：tab:334、tab:834、fpage:405、form:210、wizard:192；验证加向导用例。

**M9 删 Site 的 zoneCount 口径与 FK 冲突**

- 证据：plan:310 写『校验 zones/livestock』。规格只定义了 participatingZoneCount（spec:644），zoneCount（spec:684）没说是否含『不参与』的区域。OFF 区域保留为 status=DISABLED 的行（spec:649）；fk_fences_site_farm 无级联（DDL:25），site_id 又不能置空（DDL:28）。如果 zoneCount 只数 ACTIVE，只剩 OFF 区域的 Site 会通过校验，然后删 Site 时撞 FK。
- 建议：T3 写明 zoneCount 等于该 Site 全部未删除的 Zone 行，FK 冲突映射为 409 error.site.notEmpty；真库用例覆盖『只剩 OFF 区域』。

**M10 配额 1+N 的细节未定**

- 证据：plan:298 只写『不足整体拒绝』。规格写『整体 409/400』未定（spec:676），§11.9 没有配额 key。现有计数不分 status（SDFR:14），OFF 区域和停用 Site 的围栏仍占额度；S2 的『已用 X/Y』必须用同一口径。
- 建议：T2b 写明错误码、HTTP 状态、计数口径，以及 service 预检与现有拦截器的关系。

**M11 T8b 的入口可达性验证依赖后建的页面**

- 证据：plan:340–341 要验证 O1/O2/O4/O7 入口可达，而 S5/S6/S7 在 T9b/T9c（plan:353、plan:358），S8 无 Task，T8b 还排在 T9a1 之前（plan:339）。
- 建议：T8b 先注册路由壳，或把可达性验证移到 T13 的可达性倒查。

**M12 T11 的测试装配没有写明**

- 证据：`@PreAuthorize` 需要方法安全代理。现有 `FenceControllerTest` 已解决（FCT:79、FCT:141、FCT:511），本机可跑；plan:369 没说用哪种装配，也没给测试类名。『二次确认』是前端行为，不属于后端角色测试。
- 建议：T11 写明复用该装配；二次确认归 UI Task。

**M13 T12 的几何单测与 T2b/T5/T9b 重叠**

- 证据：T2b（plan:300）、T5（plan:322）、T9b（plan:355）、T12（plan:372）都写了几何。
- 建议：Java 侧（JTS：求交、包含、重合容差）归 T12；Dart 侧归 T9b/T9c。

**M14 S1 的新增元素没有落点**

- 证据：S1 要加 tiles『预警区域』、『还没有围栏预警区域』空态、无权限空态、『只读监控』标签、『管理 ›』（spec:937–943、spec:1166–1172、spec:1190；C1、C2、C13 在 spec:1270–1282）。T10 只做图层（plan:362），T13 只写『管理 › 接管』（plan:377）。
- 建议：在 T10 或 T8a 补这些元素。

### Low

- **L1** 回归基线：plan:14 的『对比失败集合』是全计划规则，T12 的验证（plan:374）没有重申与 19 个既有失败对比。
- **L2** T7 没有列审计事件清单（plan:332），T11 的『高风险操作审计』（plan:367）没有依据。
- **L3** l10n 清理时点：规格写旧 l10n key 保留一个版本、下一版本清理（spec:808、spec:154）；plan:379 在本版本清理。死开关的两个 key `fenceFormEnableAlarm`、`fenceFormEnableStatus` 只有 form:1552、form:1559 引用，可以随死开关删；其余需要列精确清单（SI-5）。
- **L4** T9a1/T9a2 估时缺依据：fence_form_page.dart 1719 行、fence_page.dart 1423 行、ranch_fence_tab.dart 1363 行；引用旧页面的测试文件分别有 5、1、7 个，引用 fence-form-* Key 的测试文件有 4 个。各 1 小时且无回归命令，估时不可信。
- **L5** T9b/T9c 的截图验证（plan:355、plan:359）早于 T10 的图层样式（plan:362）。
- **L6** 其他：O8 Toast 无落点（spec:107、C21 在 spec:1290）；plan 没有逐 Task 依赖字段；UI Task 没有文件/类、没有 widget 测试与 Key 约定（Mobile/AGENTS.md）；『主智能体评审』没有在 plan 重申。
- **L7** T0 没有『视觉保真准备』子步（AGENTS §3 的 feature 流程第 3 步）：截图基线与走查工具没列。
- **L8** handoff:48 写『P4-T1～T12』，plan 有 T13（plan:376）。文档不一致，不计 plan 缺陷。

### 规格问题（不计 plan 缺陷，进入编码前需用户裁决）

- **SI-1** PUT 带 siteId 或 alertOnExit 是忽略还是 400，规格只对旧 status 写了『忽略』（spec:764）。
- **SI-2** §8.2 没有 livestock 归属端点（spec:658–672），§8.6 却要求 P4 交付含批量（spec:762）。
- **SI-3** zoneCount 是否含『不参与』的区域（spec:684 与 spec:578）。
- **SI-4** 配额拒绝的错误码与 HTTP 状态（spec:676），以及 OFF 区域、停用 Site 的围栏是否占额度。
- **SI-5** 旧 l10n 清理放在本版本还是下一版本（spec:808 与 plan:379）。
- **SI-6** 直接调 API 把边界改小、导致区域越界时，服务端是否拒绝（spec:559 只在前端禁用保存）。

## 7. 30 分钟拆解建议

每行一个 ≤30min 子步，箭头后是该步的验证。测试类名是实现时的建议名。

**T1（2 步）**

1. AppOwnershipGuard.requireSiteInFarm → `AppOwnershipGuardTest`
2. FenceController.updateFence 补注解 → `FenceControllerTest` 加 WORKER 403、OWNER 200

**T2a（3 步）**

1. LivestockRepository 的三个 site 方法与实现 → 仓储单测
2. CreateSiteCommand、SiteSummaryDto、SiteDetailDto、listSites、getSite，GET /sites 与 GET /sites/{siteId} → `SiteApplicationServiceTest`
3. renameSite 与 PUT /sites/{siteId}，落 nameRequired、nameExists、notFound 的 zh/en → 重名 409、跨 farm 404

**T2b（4 步）**

1. 几何领域服务（JTS）：有效性、面级包含、重合容差 → 单测含『凹边界顶点全在内但边跨凹口』
2. createBoundary、createZone，CreateFenceCommand 增 alertOnExit，POST /fences → invalidGeometry、outsideBoundary、identicalBoundary 用例
3. createSite 原子创建与 1+N 配额预检 → 不足时整体拒绝、无部分创建
4. dev 部署后 curl 冒烟 → 单条创建 200，反例 400、409

**T3（5 步）**

1. FAIS 新增牲畜归属变更入口（SITE_CHANGED + 重基线） → 单测断言 resolved_type
2. updateStatus：resolveAll(SITE_DISABLED)、clearSiteId、触发入口、adjacency 保留 → 单测
3. deleteSite：校验全部 Zone 行、删 boundary、删 adjacency、事务回滚 → 409 用例
4. deleteZone、deleteBoundary、removeBoundary 与两个端点，三级农场拒绝 deleteAlerts=true → 单测
5. 真库用例：只剩 OFF 区域、adjacency FK 无级联 → `./scripts/remote-integration-test.sh --target <IT 类名>`；123 不可达则 BLOCKED

**T4（2 步）**

1. SiteAdjacencyRepository 与实现的 save、delete、findPairs、deleteBySiteId → 仓储单测
2. 三个 adjacency 端点 → 自连 400、重复 409、跨 farm 404

**T5（5 步）**

1. FenceParticipationService.changeMode：三态映射、Boundary 拒绝、降级 resolveAll → 单测
2. PUT /fences/{fenceId}/participation → 升级不回溯：已恢复告警不复活，下一帧新建
3. updateSite：同 farm、完整包含、expectedVersion 冲突 409、告警重算与信号 bump → 单测
4. updateGeometry 与 PUT 契约（shape 白名单、siteId、alertOnExit、旧 status），替换硬编码冲突文案，FenceDto 增 mode → 单测
5. dev 部署后 curl 冒烟与反例

**T6（3 步）**

1. 契约写进 plan 并经用户确认（文档步）
2. 端点与批量分配，调用 SITE_CHANGED 入口 → 写入断言
3. curl 批量冒烟

**T7（1 步，已达标）**：补事件清单后原样执行 → 日志字段可检索

**i18n 基线（新增，4 步）**

1. §11.1–11.2 → gen-l10n 通过
2. §11.3 → 同上
3. §11.4–11.5 → 同上
4. §11.6–11.8 → gen-l10n 通过且 `flutter analyze` 无未定义引用

**T8a（3 步）**

1. Dart 数据层与 SiteController（继承 FarmScoped 基类，build 开头 `watchActiveFarmId()`）→ ProviderContainer 单测
2. S2 骨架：AppBar、说明卡、Site 卡、空态、路由 → Widget 测试按 Key
3. 重命名弹层（空名拦截）、删除阻塞说明、配额用量 → 截图对照 S2（C3）

**T8b（3 步）**

1. S4 边界卡（标题、5 个信息行、2 个按钮、状态 pill）→ 截图
2. S4 区域区与设置卡（三行与删除阻塞原因）→ 截图
3. O1 快速切换弹层、O2 统一确认弹层、S5–S8 路由壳 → 入口可达

**T8c S8（新增，2 步）**

1. S8 页面：说明、相邻列表、解除、路由 → Widget 测试
2. O7 新增相邻关系弹层（自连、重复、未选满）→ 交互走查（C9、流程 10）

**T9a1（4 步，估时需重估）**

1. 记录基线：跑 `flutter test test/features/fence test/features/ranch test/features/pages/fence_form_locate_test.dart` 并保存通过数
2. 抽来源选择卡与手动坐标输入 → 基线命令不回退
3. 抽 GPX/XLSX 导入与设备/手机轨迹选择 → 同上
4. 合并回归 → 同一命令对比 + `flutter analyze`

**T9a2（3 步）**

1. 抽顶点拖拽、增删、平移 → 基线不回退
2. 抽版本冲突处理与未保存确认 → 同上
3. 与 T9a1 合并为内部编辑器 → 基线命令对比 + `flutter analyze`

**图层（从 T10 前移，2 步）**

1. 多边形图层组件（编辑态、越界态、裁剪预览，样式按 §10.5）→ Widget 测试
2. 与 `fence_buffer_layer` 协调 → 地图走查截图

**T9b（8 步）**

1. Dart 几何算法：点在多边形内、面级包含、重合容差、凹口穿越 → 单测
2. Dart 裁剪与面积计算 → 单测（C17：面积按顶点算）
3. S3 向导骨架：三步 stepper、基本信息、草稿状态机 → Widget 测试
4. S3 边界步骤：来源卡、预览、跳过、重叠提示 → 截图
5. S3 区域步骤：暂存区、草稿内删除、O2 放弃确认 → 截图（C4）
6. S5/S6 第一步：参与三态单选、更改所属预警区域 → 截图（C6）
7. S5/S6 第二步：几何来源、地图、七态状态条、裁剪预与应用 → 截图（C7）
8. 无边界确认勾选与两种上下文的提交 → 集成到 T2b 的 API

**T9c（3 步）**

1. S7 顶点拖拽、添加（最长边中点）、删除（至少 3 个）、重置（上限 12）→ Widget 测试
2. 子区域重校验：越界与重合标红，AppBar 与底部保存同步禁用 → 单测
3. 保存走 updateGeometry 与 toast → 截图（C8）

**T10 余下部分（1 步）**：S1 新增元素（tiles、空态、只读标签）→ 截图（C1、C2、C13）

**T11（3 步）**

1. 参数化夹具：3 角色 × 端点表 → 装配跑通
2. Site 与 adjacency 端点矩阵 → 全部用例通过
3. Fence 端点矩阵、PUT 回归、术语断言 → 全部用例通过

**T12（4 步）**

1. Java 几何服务单测 → 通过
2. 服务层单测补齐（CRUD、级联、相邻、归属、三态）→ 通过
3. Testcontainers 集成类：FK、唯一约束、级联、删除约束 → 本机 BLOCKED
4. `./scripts/remote-integration-test.sh --target <IT 类名>`，与 19 个既有失败对比 → 123 不可达则 BLOCKED

**T13（3 步）**

1. 新路由登记（含 rdr、shell 的特判）与旧路由重定向（按 fenceType 分流）→ 路由测试
2. 五个调用方处置，移除 `_AddFenceButton` 与行内编辑删除 → 向导用例与可达性倒查
3. 死开关与死 l10n 清单清理 → 无 404 深链测试

## 8. 最小修复集

进入编码前必须改的 plan 条目：

1. **补 S8**：新增 T8c，写明页面、路由、O7；O1、O2、O4、O5 从『入口』改成『弹层本体』；O8 指定落点（H1）。
2. **调顺序**：T4 提到 T3 之前；SITE_CHANGED 的方法落点写进 T3；§11.9 的 key 按 Task 分配（H2）。
3. **写命令**：每个 Task 给出可复制的验证命令和反例清单，覆盖提示词 E 列的 11 个反例（H3）。
4. **标 BLOCKED**：T3、T11、T12 写明本机、远程、123 不可达三种口径（H5）。
5. **拆子步**：17 个超 30 分钟的 Task 按 §7 补子步（H4）。
6. **补契约落点**：PUT 契约与硬编码冲突文案、FenceDto 的 mode、配额错误码与计数口径、T6 端点契约（M1、M2、M10、M7）。
7. **补 i18n 基线 Task**：268 个 ARB key 的 zh/en、`flutter gen-l10n`、`flutter analyze`（M3）。
8. **补前端数据层与路由登记**：FarmScoped 控制器、`watchActiveFarmId()`、rdr、shell（M4）。
9. **改三处口径**：T2c 纳入 messages.properties；T4 跨 farm 改 404；T3 的 zoneCount 含 OFF 区域并把 FK 冲突映射为 409（M5、M6、M9）。
10. **写前置与清单**：P4 段写明『P3 MR 合并后从 master 拉 P4 分支』及分支名；T13 列五个调用方与死 l10n 精确清单；补逐 Task 依赖字段、UI Task 的文件/类（M8、L3、L6）。

进入编码前需要用户裁决的事项：SI-1、SI-3、SI-5、T6 批量分配契约（M7）、是否建 audit_log 表（plan:332 已标）。

## 9. 未运行项

- 没有运行后端或 Flutter 的构建与测试，也没有运行 `./scripts/precheck-ci.sh`：本轮无实现。
- 没有运行 `./scripts/remote-integration-test.sh`：它会 rsync 源码到 123 testbed，本轮只读。testbed 只做了 ssh 探测。
- 没有部署、没有连库、没有提交或推送。
- 223 的工具链未能核实（ssh 不通）。
- 旧页面测试的通过数基线没有实测，只数了文件。
- 没有跑浏览器与截图。

## 附 A：必跑命令实测

- **命令 1（plan 残留）**：P4-T 标题 20 个（plan:279–376）；『场区』0 处；/alert-on-exit 只在 plan:323；remove-boundary 与 ZONE_DELETED 在 plan:311；SITE_CHANGED 在 plan:233、plan:309、plan:327。
- **命令 2（规格对象）**：SiteApplicationService 在 spec:757；SiteController 在 spec:758；CreateSiteCommand 在 spec:756；FenceParticipationService 在 spec:760；requireSiteInFarm 在 spec:654、spec:755、spec:758、spec:1366；createBoundary、createZone、updateGeometry、updateSite、deleteZone、deleteBoundary、removeBoundary 都在 spec:761。
- **命令 3（代码）**：CreateFenceCommand 的 record 在第 18 行，UpdateFenceCommand 的 record 在第 11 行。FCC 的 `@PreAuthorize` 在 78、104、119、136、193、215 行；`@PutMapping("/{fenceId}")` 在 FCC:159，没有注解。LivestockRepository 只命中接口声明，没有 site 方法。AppOwnershipGuard 只有 requireLivestockInFarm（42）、requireFenceInFarm（59）、requireAlertInFarm（76）。
- **命令 4（环境）**：dev:200；gitlab:302；223 的 ssh 失败（Connection timed out during banner exchange，exit 255）；本机 docker: command not found。

## 附 B：verify_claims 门禁

```
PASS | fenceFormEnableAlarm                                     | arb 键存在
PASS | fenceFormEnableStatus                                    | arb 键存在
PASS | fenceValidationBackfillNotice                            | arb 键存在

== 3 PASS / 0 FAIL ==
```
