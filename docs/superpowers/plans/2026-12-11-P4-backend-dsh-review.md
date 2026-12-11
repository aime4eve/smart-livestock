# P4 后端增量评审 · dsh（T1–T7 + T8i18n）

> 评审对象：分支 `feat/fence-site-management-p4`，后端提交 `8e7b1ee1`…`09fcd0b6`（其后的 `702643b4` 只加了提示词文档），基线 `e02b9494`。
> 方式：只读。本地单测、123 testbed 远程集成脚本、仓库外探针。未连 dev/test/223 数据库，未部署，未提交。
> 评审日期：2026-12-11。

**探针**：放在 /tmp/p4backend/probe 的临时测试类，不入库。真实控制器 + 真实应用服务 + 真实几何校验 + 真实 messages bundle，仓储和外部端口用 mock。编号含义：P = SiteController / LivestockController 的 HTTP 层；S = FenceApplicationService 服务层；A / B / C = FenceController 的 HTTP 层（zh-CN）。原始输出见附录。

## 1. 结论

**PASS_WITH_FIXES。可以进入 T8a。**

- **H1 必须在下一次部署 dev 之前修完**：三级农场仍接受 deleteAlerts=true 并物理删除告警历史。现有前端的删除对话框就能选到这个选项，不需要手工构造请求。
- **M1–M6 与 T8a 并行修，合并前清零。**
- **T8a 直接依赖的契约实测可用**：列表、详情、新建、重命名、停用、删除的角色、归属校验和状态码都符合规格，前端可以按现状开工。
- **3 处与规格 §8.2 的偏离（M5）需要先定口径**，否则前端和规格各写一套。

没有 Blocker。

## 2. 契约矩阵

路径省略公共前缀 `/api/v1/farms/{farmId}`。规格指 docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md，行号见“规格行”列。

| 端点 | 角色 | 归属校验 | 规格行 | 实现 | 验证 | 结果 |
| --- | --- | --- | --- | --- | --- | --- |
| GET /sites | OWNER、B2B_ADMIN；WORKER 与 PLATFORM_ADMIN 403 | 农场 | :657 | SiteController.java:45 | P16 P20 P21 | PASS |
| POST /sites → 201 | 同上 | 农场 | :658 :676 | SiteController.java:52；SiteApplicationService.java:58 | P01–P05；单测 2 个 | PASS，有缺口（M4、M8） |
| GET /sites/{siteId} | 同上 | requireSiteInFarm；跨牧场与不存在同为 404 | :659 | SiteController.java:69；AppOwnershipGuard.java:62 | P09 P14 P17 | PASS |
| PUT /sites/{siteId} | 同上 | 同上 | :660 | SiteController.java:146；SiteApplicationService.java:168 | 单测 3 个 | PASS |
| PUT /sites/{siteId}/status | 同上 | 同上 | :661 :587 | SiteController.java:115；SiteApplicationService.java:94 | P11 P18；单测 1 个 | PASS |
| DELETE /sites/{siteId} | 同上 | 同上 | :662 :643 | SiteController.java:126；SiteApplicationService.java:115 | P06；单测 2 个 | PASS，有缺口（M3、M5） |
| POST /sites/{siteId}/remove-boundary | 同上 | 同上 | :668 | SiteController.java:136 | P07 | 偏离规格（M5） |
| GET /sites/{siteId}/adjacency | 同上 | 同上 | :669 | SiteController.java:78 | P19 | PASS |
| POST /sites/{siteId}/adjacency | 同上 | 两个 Site 都校验 | :670 | SiteController.java:87；SiteApplicationService.java:141 | P08 P12 P15；单测 2 个 | PASS |
| DELETE /sites/{siteId}/adjacency/{otherSiteId} | 同上 | 两个 Site 都校验 | :671 | SiteController.java:103 | P13 | PASS（状态码见 M5） |
| PUT /fences/{fenceId} | OWNER、B2B_ADMIN（T1 新增） | requireFenceInFarm | :664 :767 | FenceController.java:191 | A A2；单测含 WORKER 403 | PASS |
| PUT /fences/{fenceId}/site | 同上 | 围栏 + 目标 Site | :665 | FenceController.java:173；FenceApplicationService.java:229 | 只做了静态阅读 | 未验证（M6） |
| PUT /fences/{fenceId}/participation | 同上 | requireFenceInFarm | :666 | FenceController.java:161；FenceParticipationService.java:31 | 单测 5 个 | PASS |
| DELETE /fences/{fenceId} | OWNER、B2B_ADMIN | requireFenceInFarm | :667 :772 | FenceController.java:250；FenceApplicationService.java:367 | S1 S3 S4 S7；C | **FAIL（H1）** |
| POST /fences | OWNER、B2B_ADMIN | 农场；配额由 FenceController.java:81 的 QuotaCheck 预检 | :663 | FenceApplicationService.java:64 | 单测 2 个 | PASS |
| PUT /livestock/site | OWNER、B2B_ADMIN | requireSiteInFarm | :672 | LivestockController.java:110；LivestockSiteService.java:29 | P10；单测 3 个 | PASS，有缺口（M3、M4） |

ENFORCED 登记（ResourceOwnershipGateTest.java:144）与代码一致：登记的 8 个带第二 id 的 /sites 映射，以及 participation、site 两个映射，都在 SiteController.java 和 FenceController.java 里存在，规则 3 测试（ResourceOwnershipGateTest.java:457）通过。登记值只是说明文字，真正的保证来自代码里的守卫调用，已逐条核对。

## 3. Findings

严重度：High 1 条，Medium 8 条，Low 4 条。标注为静态推导的条目没有在真库复现。

### High

**H1 三级农场没有拒绝 deleteAlerts=true，告警历史会被物理删除**

- 规格 :667 要求 deleteAlerts 固定为 false、三级农场拒绝 true，:772 写明返回 400。计划子步 docs/superpowers/plans/2026-12-10-P4-plan-substeps.md:34 把它列为 T3.4 的验证项。
- 实现：FenceController.java:255 接收参数，:258 原样传给服务；FenceApplicationService.java:368 的 deleteFence 没有任何三级农场判断；FenceApplicationService.java:421 在 true 分支直接删已读状态和告警。
- 证据：探针 S1（THREE_LEVEL 牧场、Zone、true）不抛异常，deletedAlerts=12；探针 C（HTTP 层）返回 200，deletedAlerts=12。
- 可达性：Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:346 和 Mobile/mobile_app/lib/features/pages/fence_page.dart:1164 的删除对话框都能选出 true。后端一旦部署，三级牧场的用户现在就能触发。
- 测试：FenceApplicationServiceTest.java:110 只固化了 LEGACY 牧场的硬删路径；没有“三级牧场传 true 应返回 400”的用例。
- 建议：在 deleteFence 取到围栏后加判断，true 且 isThreeLevel 时抛 400，复用已存在的 isThreeLevel（FenceApplicationService.java:196）；补两个用例（三级 + true 拒绝，LEGACY + true 保持原行为）。

### Medium

**M1 error.boundary.zonesOutside 在三套后端 bundle 里都不存在**

- FenceGeometryValidator.java:42 抛这个键，但 messages_zh、messages_en、messages.properties 都没有它。它是 ranch 主代码里唯一缺文案的错误键。
- 证据：探针 A（zh-CN）返回 400，message 是裸键名。
- 这是用户 2026-12-10 裁决的路径（规格 :722），提交 09fcd0b6 刚切到这个键，并且没有任何测试断言它。
- 建议：三套 bundle 补文案（规格 :1238 已给中英文）；补一个 requireZonesInsideBoundary 的用例。

**M2 T8i18n 漏了规格 §11.8 的 3 个键**

- 规格 :1237–:1239 要求 ARB 有 `error.site.quotaExceeded`、`error.fence.invalidField` 和 M1 那个键，zh/en 都没有，也没有生成的 getter。
- 计数：规格 §11.1–11.8 共 271 行，提交 1c42a8df 每个 ARB 新增 261 个键，另有 7 个是既有键，合计 268 个在册，缺 3 个。提示词里的 261 是新增数，不是规格总数。
- 影响：S1 的配额提示（已用 X/Y）和向导的错误提示没有文案可用。
- 建议：补 3 个键后重跑 flutter gen-l10n。

**M3 已软删除的牲畜能被分配到 Site，并会让 Site 删不掉（静态推导）**

- 分配：JpaLivestockRepositoryImpl.java:37 的 findById 不过滤软删行，LivestockJpaEntity.java:17 也没有全局过滤，LivestockSiteService.java:37 只按牧场过滤。
- 删除：SiteApplicationService.java:119 的计数排除了软删行（SpringDataLivestockRepository.java:60），计数为 0 就放行；SiteApplicationService.java:130 删 Site 时撞外键 fk_livestock_site_farm（smart-livestock-server/src/main/resources/db/migration/V20261207100300__fence_site_constraints.sql:33，没有 ON DELETE 动作），经 GlobalExceptionHandler.java:321 变成通用的数据冲突 409。
- 正常业务就能走到：牲畜分配到 Site，之后被删除，再删这个 Site。规格 :643 要求这种情况返回 `error.site.notEmpty`。
- 绕行：先停用再删除可以成功，因为清空归属的语句（SpringDataLivestockRepository.java:63）不区分软删行。
- 建议：分配时排除软删牲畜；删除前对残留引用置空，或改用包含软删行的计数。补一个真库用例。

**M4 输入校验：非法输入返回 500，部分输入被静默改写**

| 输入 | 结果 | 位置 |
| --- | --- | --- |
| lat 为非数字字符串 | 500（P03） | SiteController.java:210 |
| 顶点缺 lat 或 lng | 500 空指针（P05） | FenceGeometryValidator.java:66 |
| 畸形 JSON | 500（P04） | GlobalExceptionHandler.java:355 兜底；全项目没有 HttpMessageNotReadableException 的处理，属既有缺口 |
| boundary 没有 vertices | 静默忽略，按无边界创建（P02） | SiteController.java:159 |
| 嵌套 zone 的 mode 不合法 | 静默当作 STATUS_ONLY；P02 传 BOGUS 返回 201 | SiteController.java:173；SiteApplicationService.java:88 |
| livestockIds 含非数字 | 静默丢弃，P10 传 ["12",34] 只收到 [34] | LivestockController.java:115 |

- mode 这一条和单条路径不一致：PUT /fences/{fenceId}/participation 对非法 mode 返回 400。
- 嵌套创建也无法表达 OFF：传 OFF 会建成 STATUS_ONLY。
- 建议：前 3 项返回 400；第 4 项返回 400；mode 只接受 ALERTS 和 STATUS_ONLY，其余 400；livestockIds 含非数字时返回 400。

**M5 与规格 §8.2 的 3 处偏离，需要定口径**

- remove-boundary：规格 :668 的路径是 fences/{fenceId}/remove-boundary，响应为 SiteDetailDto；实现是 SiteController.java:136 的 sites/{siteId}/remove-boundary，响应 data 为 null（P07）。
- 204 对 200：DELETE /sites/{siteId}（P06）、DELETE adjacency（P13）、PUT /livestock/site（P10）、DELETE /fences/{fenceId}（C）都返回 200 加统一信封，规格写 204。
- 缺 siteId：PUT /fences/{fenceId}/site（FenceController.java:182）和 PUT /livestock/site（LivestockController.java:118）返回 400，但文案用的是 `error.site.notFound`。
- 建议：200 加信封是全项目既有约定，前端的删除方法也按 JSON 解析，建议保留实现、改规格 §8.2。remove-boundary 的路径和响应二选一后同步规格。

**M6 测试缺口**

- 计划点名的 4 个测试类不存在：LivestockRepositoryTest、SiteControllerTest、SiteHierarchyIntegrationTest、FenceParticipationIntegrationTest。
  - T4 的命令（docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:303）实测失败，exit 1：No tests found for given includes。
  - T3 的远程命令（同文件 :302）实测失败，exit 1，同样的原因。T12（同文件 :313）是同一个模式，未单独运行。
  - T2a 的命令（同文件 :299）能通过，是因为同一条命令里的另一个过滤条件匹配到了测试；LivestockRepositoryTest 这一半是空转。
- 完全没有测试的路径：updateSite（Zone 迁移）、边界缩小的越界校验、clearSiteId 的 JPQL、JpaSiteAdjacencyRepositoryImpl、SiteController 和 participation / site 端点的 HTTP 层。
- 真库约束零覆盖，见第 4 节。

**M7 新代码里有硬编码的中文错误文案**

- AppOwnershipGuard.java:68 和 :71：围栏预警区域不存在。
- LivestockSiteService.java:42：牲畜不存在。
- FenceApplicationService.java:233、:370、:382、:393：围栏不存在（:233、:382、:393 在本次新增的方法里）。
- 证据：P09、P14、P15 在任何语言下都返回中文，而同一批响应里的 P08 是按语言解析的英文。
- AGENTS §4.1 禁止硬编码。前两处是新端点的用户可见文案，应改成 `error.site.notFound` 和一个牲畜不存在的键。

**M8 几何来源 source 被解析后丢弃**

- SiteController.java:169 和 :184 解析了 source，CreateSiteCommand.java:12 也带了这个字段，但 SiteApplicationService.java:80 传给 createFence 的元数据是 null，FenceDto 也没有 source 字段。
- 规格 :418 要求保存 source，:382 要求编辑时按保存值回显默认来源。后端不存，前端做不到回显。
- 建议：把 source 放进已有的 generationMetadata 并在 FenceDto 回显；或者改规格去掉这个要求。属于需要裁决的规格问题。

### Low

- **L1 列表有 N+1**：SiteApplicationService.java:50 对每个 Site 调 4 次查询，其中整场加载围栏（:227）和告警（:251）各一次；adjacentSites（:138）会把整个列表再算一遍。量级受配额上限约束，当前可接受。
- **L2 审计事件名与计划 T7 不一致**：实际记录的是 audit.site.status 并带 status 字段，计划要的是 disable / enable 两个事件；audit.zone.siteTransfer 缺失（updateSite 没有日志）。其余 8 个事件都在。
- **L3 名称没有长度和空值校验（静态推导）**：Site 名超过 100 字符会撞列约束（smart-livestock-server/src/main/resources/db/migration/V20261207100000__fence_sites_hierarchy.sql:21），返回通用数据冲突；Zone 名为空或超长时，FenceApplicationService.java:107 把所有完整性异常都报成 `error.fence.boundaryExists`，文案误导。
- **L4 文案与规格表有出入**：英文有 13 处与规格目标值不同（§11.0 的 9 个键、ranchTabFence、§11.9 的 3 个键），中文只有 `error.fence.deleteBlocked` 一处；默认 bundle 缺 `alert.livestock.returnHome.v2`、`error.fenceTooFewVertices`、`error.fence.deleteBlocked`。默认 bundle 本来就只有 242 个键（zh/en 各 447），前两个是否要补由你们定。

## 4. 测试缺口

仓库里没有任何集成测试碰到 Site、邻接、参与方式或牲畜归属；相对基线，integration 目录的测试文件零改动。所以远程集成全绿只证明没有回归，不证明新约束正确。

| 约束或行为 | 现有覆盖 | 缺什么 |
| --- | --- | --- |
| Site 同名唯一索引 | 无（服务层先查重，仓储是 mock） | 真库用例，含并发撞索引 |
| 每个 Site 只有一个活动边界 | 只有 createFence 的 catch 分支，没有测试触发它 | 真库用例 |
| 牲畜到 Site 的外键 + 软删行 | 无 | M3 的两条路径 |
| 邻接表的唯一约束和顺序 CHECK | 无（仓储实现没有测试） | 仓储或集成用例 |
| 清空归属的 JPQL | 只断言了它被调用过一次（SiteApplicationServiceTest.java:154） | 语句本身的用例 |
| 配额 1+N 超额返回 409 | mock（SiteApplicationServiceTest.java:221） | FenceQuotaPort 真实实现未测 |
| 原子创建失败回滚 | mock（SiteApplicationServiceTest.java:187 只验证调用顺序） | 真事务回滚用例 |
| Zone 迁移 | 无 | 服务层用例：边界拒绝、跨牧场、越界、版本冲突 |
| 边界缩小越界 | 无 | 断言返回的键 |
| 三级农场 deleteAlerts=true | 无 | H1 |
| SiteController 的角色、归属、状态码 | 只有登记测试和本次探针 | 仓库内补控制器测试 |
| participation / site 端点的 HTTP 层 | 无 | 控制器测试 |

## 5. 回归：旧客户端会感受到的变化

| 行为 | 变化 | 位置 |
| --- | --- | --- |
| 删除有 Zone 的边界 | 原先连 Zone 一起删；现在 409 `error.boundary.hasZones`（S3、S7） | FenceApplicationService.java:372 |
| 三级农场删 Zone，deleteAlerts=false | 恢复原因从 FENCE_DISABLED 改为 ZONE_DELETED | FenceApplicationService.java:371 |
| 单条创建 Zone | 必须落在所属 Site 的活动边界内，否则 400；边界带 alertOnExit 返回 400 | FenceApplicationService.java:82、:85 |
| 单条创建未传 siteId | 依次取最小 id 的活动 Site、任意 Site、或新建名为“默认围栏预警区域”的 Site；显式传入时必须是同牧场的活动 Site | FenceApplicationService.java:166 |
| PUT /fences/{fenceId} 的角色 | WORKER 由可修改变为 403（计划 T1 要求） | FenceController.java:192 |
| PUT /fences/{fenceId} 的校验 | 带 siteId 或 alertOnExit 返回 400；边界缩小越界返回 400；Zone 必须在边界内 | FenceController.java:199；FenceApplicationService.java:266 |
| FenceDto | 新增 mode 字段，取值为 ALERTS / STATUS_ONLY / OFF，其余字段不变，旧客户端兼容 | FenceDto.java:40 |

FenceDto 的 mode 由 active 和 alertOnExit 推导（FenceDto.java:92），与规格一致；旧的两参构造器保留并有兼容构造（CreateFenceCommand.java:22）。

## 6. 已核实项

### 必跑命令

| 命令 | 结果 |
| --- | --- |
| git log / diff --stat | 11 个后端提交加 5 个文档提交；71 个文件，+13920 / −147（含文档和原型） |
| ./gradlew test -PexcludeIntegrationTests=true | exit 0，BUILD SUCCESSFUL；2273 个测试，0 失败，0 错误，10 跳过（跳过项未逐个核对，属既有） |
| 提示词里的 8 类目标测试 | BUILD SUCCESSFUL |
| ./scripts/remote-integration-test.sh | exit 0，BUILD SUCCESSFUL in 1m 49s，远程全绿；计数未采集 |
| flutter gen-l10n | exit 0 |
| flutter analyze --no-fatal-infos --no-fatal-warnings | exit 0；14 条 info 加 1 条 warning，全部在既有文件，l10n 相关文件 0 条 |

### 逐项核对通过

- **归属与角色**：所有带第二 id 的 /sites 端点都调用 requireSiteInFarm（AppOwnershipGuard.java:62），跨牧场与不存在返回同样的 404（P09、P14、P15）；WORKER 403（P16–P19），B2B_ADMIN 200（P20），PLATFORM_ADMIN 403（P21）。
- **原子创建**：createSite 带 @Transactional，先查重名（SiteApplicationService.java:65），配额按 1+N 对全部未删除围栏行计数（:69–:75，JpaFenceRepositoryImpl.java:58），超额 409；边界和 Zone 经另一个 bean 的 createFence 创建，事务加入外层，没有自调用断裂。单条 POST /fences 的配额由 FenceController.java:81 的 QuotaCheck 拦截器预检。
- **删除与停用**：zoneCount 包含 OFF 区域（SiteApplicationService.java:240 不看状态），只剩 OFF 区域的 Site 返回 `error.site.notEmpty`；删除顺序是先边界、再邻接、最后 Site（:123–:130）；停用时对 Site 下每个围栏以 SITE_DISABLED 恢复告警、清空牲畜归属、保留邻接（:102–106），与规格 :587 一致；清空归属的 JPQL 在事务内执行。
- **SITE_CHANGED**：LivestockSiteService.java:47 调用 FenceAlertInvalidationService.java:57 的入口，是全仓库唯一调用点。
- **批量分配**：最多 200 条（LivestockSiteService.java:31），目标 Site 必须是同牧场的活动 Site（:34），先查全再写，任一条不存在整体回滚。
- **几何**：少于 3 点（FenceGeometryValidator.java:25）、自相交或面积为 0（:29）、Zone 完全包含、与边界重合（:54）、越界（:57）都有断言业务结果的用例；单条创建 Zone 会校验活动边界，Site 没有边界时允许（FenceApplicationService.java:85）。
- **参与三态**：映射正确；降级时先恢复告警再改状态（FenceParticipationService.java:42）；OFF 保留 alertOnExit（:49）；边界被拒绝（:31）；非法 mode 返回 400；升级只改状态不恢复告警，所以不回溯。
- **PUT /fences/{fenceId}**：siteId 和 alertOnExit 出现即 400（探针 A2 文案正确解析）；旧 status 字段不读取，等于忽略；版本冲突返回 409 并带 serverVersion 和 serverVertices（FenceController.java:214）。
- **i18n**：zh 与 en 的 properties 各 447 个键，完全对齐，无重复；ARB zh 与 en 各 3110 个键，无单边键，无重复；五个文件里禁用词（场区、安全区域）都是 0 处；默认站点名已改为“默认围栏预警区域”（FenceApplicationService.java:189）。

## 7. 未运行项

- 全量单测的 10 个跳过项没有逐个确认原因。
- 远程集成的测试计数没有采集；该集合不含任何 P4 新约束用例。
- 没有连库、没有部署；T7 的审计日志只做了事件名的静态核对，没有用 docker logs 实测。
- M3、L3 是读代码推导的，没有在真库复现。
- 版本冲突的 409 文案没有取到：探针 B 被几何校验的 400 截断（探针用的夹具本身在边界外，不是缺陷）。代码路径已静态核对（FenceApplicationService.java:285、FenceController.java:214）。
- PUT /fences/{fenceId}/site 和 participation 的 HTTP 层没有探针，只有服务层单测和静态阅读。
- 没有 QuotaCheck 拦截器本身的测试。
- flutter test 没有跑（提示词未要求）；223 没有复测。

## 8. 最小修复集

**部署 dev 之前**

1. H1：deleteFence 增加三级农场对 true 的拒绝，补 2 个用例。

**合并之前**

2. M1：三套 bundle 补 error.boundary.zonesOutside 的文案，补 1 个用例。
3. M2：ARB 补 3 个键，重跑 gen-l10n。
4. M3：分配时排除软删牲畜；删除 Site 前处理残留引用；补 1 个真库用例。
5. M4：上表 6 项全部改成 400 或拒绝，不再静默改写。
6. M5：定 remove-boundary 的口径；把 200 加信封写回规格 §8.2；缺 siteId 改用校验类文案。
7. M6：计划里 3 条验证命令换成存在的测试类，或补上这 4 个类；至少补 Zone 迁移、边界缩小越界、SiteController 的控制器测试，以及 Site 同名、边界唯一、软删牲畜 3 个真库用例。

**建议一并处理**

8. M7：3 处新硬编码中文改成键。
9. M8：裁决 source 是否落库。
10. L2：补 audit.zone.siteTransfer，事件名改成和计划一致或改计划。

## 附录：探针原始输出

```
P01 POST /sites valid -> HTTP 201
P02 POST /sites boundary={} + zone mode=BOGUS + non-map zone -> HTTP 201
    service received: boundary=null zones=1 zone[0].mode=BOGUS
P03 POST /sites boundary lat="abc" -> HTTP 500 NumberFormatException
P04 POST /sites malformed JSON -> HTTP 500 HttpMessageNotReadableException
P05 POST /sites boundary vertices=[{},{},{}] -> HTTP 500 NullPointerException
P06 DELETE /sites/3 -> HTTP 200
P07 POST /sites/3/remove-boundary -> HTTP 200（data 缺省）
P08 POST /sites/3/adjacency {} -> HTTP 400（自连）
P09 GET /sites/9 cross-farm -> HTTP 404（中文文案）
P10 PUT /livestock/site ids=["12",34] -> HTTP 200；service received livestockIds=[34]
P11 PUT /sites/3/status DISABLED -> HTTP 200
P12 POST /sites/3/adjacency other=5 -> HTTP 200
P13 DELETE /sites/3/adjacency/5 -> HTTP 200
P14 GET /sites/404 unknown -> HTTP 404（中文文案）
P15 POST /sites/9/adjacency other=5 -> HTTP 404
P16–P19 WORKER：GET /sites、GET /sites/3、PUT status、GET adjacency -> HTTP 403
P20 B2B_ADMIN GET /sites -> HTTP 200
P21 PLATFORM_ADMIN GET /sites -> HTTP 403

S1 deleteZone deleteAlerts=true（THREE_LEVEL）-> 不抛异常；deletedAlerts=12；deleteByFenceId 调用 1 次；resolveAll 调用 0 次
S4 deleteZone deleteAlerts=false（THREE_LEVEL）-> resolveAll(61,"ZONE_DELETED") 与 clearFenceReference(61) 均被调用
S3 边界有 Zone，deleteAlerts=false -> 409 error.boundary.hasZones
S7 边界有 Zone，deleteAlerts=true（THREE_LEVEL）-> 409 error.boundary.hasZones
S6 PUT 边界缩小（Zone 落在外面）-> 400 error.boundary.zonesOutside

A  PUT 边界缩小（zh-CN）-> HTTP 400，message 为裸键 error.boundary.zonesOutside
A2 PUT 带 siteId（zh-CN）-> HTTP 400，文案已解析
B  PUT 陈旧版本（zh-CN）-> HTTP 400，被几何校验截断（夹具问题）
C  DELETE Zone deleteAlerts=true（THREE_LEVEL，zh-CN）-> HTTP 200，deletedAlerts=12
```

原始文件：/tmp/p4backend/probe-result.txt、probe2-result.txt、probe3-result.txt。
