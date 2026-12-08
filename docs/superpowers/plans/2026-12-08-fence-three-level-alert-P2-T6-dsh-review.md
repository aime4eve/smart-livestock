# P2-T6 站点级围栏聚合 评审（dsh，只读）

| 项 | 内容 |
| --- | --- |
| 分支 / base | `feat/fence-three-level-alert-p2` / `master 5b90a461`（P1 已合并） |
| 被评提交 | `2ce1c488` “feat(ranch): add site-level fence aggregation (P2-T6)”（aime4eve，2026-12-08 09:48 +0800）；仅新增 2 个文件，+286 行 |
| 前置阶段 | `b2e56e76` (T0)、`96650de1` (T1)、`f3ca7b11` (T2–T4)、`eea84db6` (T5)、`178564d5`（T0–T5 评审修复：`FenceDistance.valid`、s=0 归栏内、隔离坏围栏） |
| 评审范围 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAggregationService.java`（158 行）、`smart-livestock-server/src/test/java/com/smartlivestock/ranch/application/fence/FenceAggregationServiceTest.java`（128 行）；上下文只读：`SignedDistanceService`、`FenceStateClassifier`、`FenceStateMachine`、`Fence`、`Site`、`Severity`、`FenceAreaCalculator`、`LocalMetricProjection` |
| 依据 | spec v1.3 §4.5、§4.5.1–§4.5.5、§4.8、§10.1；plan v1.3 P2-T6（:197-199）；`AGENTS.md`、`WORKFLOW.md`；前两份 P2 评审 |
| 结论 | **修订后通过**：1 项 high（home boundary 无效时误报 ESCAPE CRITICAL）必须先修；4 项 medium（`boundariesBySite` 契约、重叠平局裁决、null 防御、缺少目标 site id）需在 T9 接入前落地。**建议继续 T7**（T7 生命周期不依赖聚合逻辑，可与 H1 修复并行） |
| 用语声明 | 本文引用的界面/规格文案用 “” 标注，均为**规格用语，非界面文案**；界面名词正本以 `Mobile/mobile_app/lib/l10n/app_zh.arb` 与后端 `messages_zh.properties` 为准。 |

## 1. 元数据

- 评审方式：只读。通读被评提交的两个文件与依赖；用 `javac`/`java` 直接对 `build/classes/java/main` 编译运行一段探测程序（`/tmp/t6-probe/scratch/T6Probe.java`，JTS 1.19.0 + slf4j-api 2.0.13，与工程解析到的同一组 jar），复现下文每条结论；未改动任何仓库文件，worktree 干净。
- T7–T12（生命周期、i18n/推送、引擎接入、旧消费方、失效事件、集成测试）未实现，本文**不按缺失计**；只评 T6 自身正确性、边界处理与给 T9 的接口契约。

## 2. 独立验证记录

| 命令 / 方法 | 结果 |
| --- | --- |
| `git log --oneline 5b90a461..HEAD` | HEAD = `2ce1c488`；`git status --porcelain` 空 |
| `git show --stat 2ce1c488` | 仅 `FenceAggregationService.java` +158、`FenceAggregationServiceTest.java` +128 |
| `./gradlew compileJava compileTestJava --rerun-tasks -q`（主机 `hktdeiMac.local`，无 Docker、无远程） | `COMPILE_EXIT=0`，`error:` 0 条（日志 `/tmp/t6-review-compile.log`） |
| `./gradlew test --tests 'FenceAggregationServiceTest' --tests 'FenceAssociationServiceTest' --tests 'FenceStateMachineTest'` | `BUILD SUCCESSFUL in 18s`，`TEST_EXIT=0` |
| `build/test-results/test/TEST-com.smartlivestock.ranch.application.fence.FenceAggregationServiceTest.xml` | tests=8 skipped=0 failures=0 errors=0（timestamp 2026-12-08T01:57:29Z） |
| `…/application/fence/FenceAssociationServiceTest.xml` | tests=7 skipped=0 failures=0 errors=0 |
| `…/domain/service/FenceStateMachineTest.xml` | tests=4 skipped=0 failures=0 errors=0 |
| 探测程序 `T6Probe`（连续运行 3 次） | 见 §3 各条「证据」；三次结果一致，但 R6 的平局结果随 Map 迭代顺序翻转（见 M2） |

## 3. 问题清单

### High

**H1 home boundary 无效时误报 ESCAPE CRITICAL**
- 位置：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAggregationService.java:74-84`、`FenceAggregationService.java:107-110`
- 现象：`homeDistance.valid()==false`（顶点 <3、自相交等坏围栏，`SignedDistanceService.java:36-47` 返回 `valid=false`）时，代码仍走 `phase(home, homeDistance)` → `FenceState.FAR`（:108-110），再对其他 boundary 做 `containing()`；若不在任何其他 boundary 内就返回 `ESCAPE / FAR / CRITICAL / alert.fence.escape`，`fenceId` = 坏围栏 id。探测 R1：home 为 2 个顶点的坏围栏、牲畜实际站在原围栏几何中心 → `ESCAPE/phase=FAR/fence=9/CRITICAL`。
- 根因：`containing()`/`nearest()` 都跳过 `valid=false`，唯独 home 路径没有；`178564d5` 的修复目标是“坏围栏不中止整条 fix”，这里变成了“不中止、但发 CRITICAL”。按 spec §4.5.4 的精神，home site 没有**可用**的 active boundary 应当整表不适用（NONE，只跑 zone 三级）。
- 影响：坏围栏修复前，该 site 每头牲畜每条可信 fix 都触发一条 CRITICAL 聚合告警（T9 接入后），比中止更糟。当前 dev/test 库无坏围栏（上一轮只读核查：`lt3_vertices=0`、`null_vertices=0`），属潜在风险，但机制已在探测中复现。
- 建议：`if (!homeDistance.valid()) { log.warn("Home boundary {} of site {} is invalid; zone-only", …); return AggregateDecision.none(); }`；若 UI 需要区分“未配置安全边界”与“安全边界无效”，可加一个 `Scenario.HOME_BOUNDARY_INVALID`（不建告警）。补单测：坏 home boundary + 牲畜在栏内 → NONE，且不产生任何 CRITICAL。
- 置信度：高（探测复现）。

### Medium

**M1 `boundariesBySite` 的 ACTIVE / boundary / 键值一致性契约未声明也未防御**
- 位置：`FenceAggregationService.java:60-63`（参数无 javadoc 约束）、`:69`、`:123-125`
- 现象：服务只用 Map 的 key 当 siteId，完全不读 `Fence.isActive()`（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/model/Fence.java:117`）、`getFenceType()`（`Fence.java:18`）、`getSiteId()`（`Fence.java:31`）。探测 R9：把已 `disable()` 的 home boundary 传进来，牲畜在栏内 → `SAFE`。T9 若把 DISABLED site 的 boundary（或 zone）一并传入，会把停用场区当成安全包络，或把已停用的场区判成 SITE_TRANSFER。
- 根因：契约只存在于类注释 :17-26 的描述里，没有写成参数契约，也没有防御性过滤。
- 建议（二选一，推荐前者）：(a) 在 `evaluate` 入口过滤 `fence != null && fence.isActive() && "boundary".equals(fence.getFenceType()) && siteId.equals(fence.getSiteId())`，测试用 `enable()` 构造；(b) 只写 javadoc（`boundariesBySite` 只传 ACTIVE boundary，key 必须等于 `fence.siteId`，value 非 null），并在 T9 用 `JpaSiteRepositoryImpl.findByFarmIdAndStatus(farmId, "ACTIVE")`（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/JpaSiteRepositoryImpl.java:48`）取 active site 后再取各自 boundary。`adjacentSiteIds` 同样注明“只含 ACTIVE 相邻关系，null 等价于空集（spec :369 未配置按非相邻处理）”。
- 置信度：高。

**M2 重叠裁决缺 spec §4.5.3 第 3、4 步：面积平局随 Map 迭代顺序在 WARNING / CRITICAL 之间翻转**
- 位置：`FenceAggregationService.java:116-135`（`containing()` 只比较 `area < best.area()`，:130）
- 现象：spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:381` 规定“面积相同/无法判定 → 取边界有符号距离最近者（s 最小）”，:382 规定记录 `ambiguousSite=true`；实现两者都没有。探测 R6b/R6c：相邻 site 2 与非相邻 site 3 面积相同、同时包含该 fix，`LinkedHashMap` 先放 3 再放 2 → `CROSS_SITE_ANOMALY/CRITICAL`；先放 2 再放 3 → `SITE_TRANSFER/WARNING`。`Map.of` 的迭代顺序未规定，三次运行恰好一致只是巧合。
- 影响：同一条 fix 在不同 JVM 运行/不同 Map 实现下可能判成不同 severity，且 UI 没有 `ambiguousSite` 可用来提示“多个场区重叠”。
- 建议：`containing()` 平局时比较 `distance.signedDistance()`，再平局按 siteId 升序；`AggregateDecision` 增 `boolean ambiguousSite`（或单独返回 `List<Long> containingSiteIds`）；补单测“两个等面积 boundary 同时包含，一个相邻一个不相邻”。
- 置信度：高。

**M3 null 防御：Map value 为 null 或 position 为 null 直接 NPE**
- 位置：`FenceAggregationService.java:123-125`、`:74-75`；`LocalMetricProjection.java:37-41` 对 `p.longitude()` 无空判断
- 现象：探测 R2（非 home site 的 value 为 null）→ `NullPointerException: Cannot invoke "Fence.getVertices()" because "fence" is null`；R4（position 为 null）→ NPE。同类 `FenceAssociationService.inside()`（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAssociationService.java:54-56`）已经对 null point 返回 false，T6 没有对齐。
- 影响：T9 接入后一次 NPE 会被 consumer 外层 `catch (Exception)` 吞掉，整条 fix 静默丢失；更糟的是难以从日志定位到 T6。
- 建议：`position == null` → 抛 `IllegalArgumentException` 或返回 NONE（在 javadoc 写明）；遍历时跳过 null value 并 `log.warn` 一次；补两条单测。
- 置信度：高。

**M4 决策结果缺少“目标 site id”，T9 无法执行 spec §4.5.5 的未分配评估集合**
- 位置：`FenceAggregationService.java:46-55`（record 字段）、`:95-98`
- 现象：spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:398` 规定“未分配 site：评估所有 active site boundary + **包含该 fix 的 site 的 zone**（面积最小优先）”；`UNASSIGNED_SITE` 决策的 `fenceId`/site 均为 null，T9 要么重新算一遍 `containing()`（重复几何），要么拿不到该评估哪些 zone。同理 `SITE_TRANSFER` / `CROSS_SITE_ANOMALY` 若文案要带“进入 X 场区”，也需要目标 site。
- 建议：record 增 `Long targetSiteId`（SAFE/NONE/ESCAPE/UNASSIGNED_OUTSIDE 为 null）；`Containment` 已持有 `siteId`，直接透出即可。
- 置信度：中（接口缺口，不影响当前单测）。

### Low

**L1 单测覆盖缺口**（`FenceAggregationServiceTest.java:35-105`，8 例）
- 缺：home boundary 无效（H1）、null value / null position（M3）、等面积重叠（M2）、spec §10.1 明列的“栏外 20m → ESCAPE phase=JUST_LEFT”（探测 R7 已验证实现正确：`ESCAPE/JUST_LEFT`）、SITE_TRANSFER 的 FAR phase（R8 正确）、CROSS_SITE 的 JUST_LEFT phase、`adjacentSiteIds == null`、DISABLED 契约（M1）。
- `unassignedOutsideIsWarningAttachedToNearestBoundary`（:83-91）只断言 `fenceId().isNotNull()`，应断言等于最近的 `distant.getId()`（3L），否则“到边界距离而非质心”没有被测试锁住。

**L2 `@Slf4j` 未使用**：`FenceAggregationService.java:27` 引入但全文无 `log.`；若按 H1/M3 建议加日志则自然消解。

**L3 重复几何计算**：`containing()`（:124-125）与 `nearest()`（:140-141）各对每个 boundary 调一次 `evaluate()`（每次新建 `LocalMetricProjection` + JTS polygon），`FenceAreaCalculator.areaM2` 每 fix 重算（:129），加上 T9 自己为 home boundary 状态机再算一次，同一围栏每 fix 构造 2–3 次。spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:400` 要求“几何按 farm 缓存”，属 T9/T11 范围，但 T6 的 API 可考虑接受预先算好的 `FenceDistance` 或把面积挂在 `Fence` 上。不是 T6 缺陷，记为接口提示。

**L4 `phase()` 的 `SAFE → FAR` 分支不可达**：`FenceAggregationService.java:112`——`inside()==false` 时 s ≥ 0，分类结果只会是 APPROACHING/JUST_LEFT/FAR。属防御性死代码，可改为 `Objects.requireNonNull` 或注释说明；s=0 现已归栏内（`SignedDistanceService.java:52`，探测 R5 → SAFE），与 spec :300 一致。

**L5 平局边界情况未定义**：两个 boundary 面积相同且到边界距离也相同（完全重叠）——M2 建议的 siteId 升序兜底即可。

## 4. 与 T6 计划的逐项对照

| plan P2-T6 要求（:197-199） | 状态 | 说明 |
| --- | --- | --- |
| home / 相邻 / 非相邻 / 无 boundary / 未分配 | 已实现 | `:64-66`、`:68-91`、`:93-104`；8 个单测覆盖主路径 |
| phase 取自 boundary 状态 | 已实现 | `:107-113` 走 `FenceStateClassifier`，未硬编码；R7/R8 验证 ESCAPE=JUST_LEFT、SITE_TRANSFER=FAR |
| type 由 phase 推导 | 留给 T9（合理） | 决策不返回 `AlertType`，避免 T6 越权；T9 按 spec :345-348 由 phase 推 type |
| 重叠裁决 | 部分偏差 | home 优先 ✓、面积最小 ✓、s 平局 ✗、`ambiguousSite` ✗（M2） |
| UNASSIGNED_SITE 为状态 | 已实现 | `:95-98` 无 phase / key / fenceId，severity INFO |
| UNASSIGNED_OUTSIDE 仅 farm 有 boundary | 已实现 | `:64-66` 空 Map → NONE；`:99-104` 最近 boundary 用 `|s|`（到边界距离）✓ |
| N2/R1 降级 | 已实现（home 无效除外） | `:70-73` home site 无 boundary → NONE；坏 boundary 误报见 H1 |
| 验证：spec §10.1 聚合用例 | 部分 | 见 L1 |

## 5. 给 T9 的接口契约是否足够

- `evaluate(homeSiteId, boundariesBySite, adjacentSiteIds, position)` → `AggregateDecision` 的**返回契约**清楚：NONE/SAFE/UNASSIGNED_SITE 无告警字段；其余 scenario 带 phase / fenceId / severity / messageKey，type 由 T9 按 phase 推导。✓
- **输入契约不够**（M1/M3）：需在 javadoc 写明 `boundariesBySite` 只含 ACTIVE boundary、key == `fence.siteId`、value 非 null；`adjacentSiteIds` 只含 ACTIVE 相邻关系、null 视为空集；`position` 非 null。
- **返回缺字段**（M4）：`targetSiteId`（含 `ambiguousSite`），否则 T9 无法按 §4.5.5 :398 组装未分配牲畜的 zone 集合，也无法在重叠时提示。
- 性能提示（L3）：T9 若按 §4.5.5 :400 做几何缓存，需要 `SignedDistanceService` 提供可缓存的入口；现有签名每调用重建几何。

## 6. 做得好（保持）

- 聚合 phase 真正来自 home boundary 的 `s`（N3 已闭合），不是场景硬编码；`SITE_TRANSFER` 在 JUST_LEFT 与 FAR 两个 phase 都有定义（R8）。
- N2/R1 降级干净：空 Map 与 home 无 boundary 都返回 NONE，未分配牲畜在 farm 无 boundary 时不会被判 UNASSIGNED_OUTSIDE。
- 未分配最近 boundary 用 `|s|`（到边界距离）而非质心，坏围栏在 `containing()`/`nearest()` 中被跳过，全部坏时返回 NONE 而不是误报。
- 决策不返回 `AlertType`，边界清晰；`none()`/`safe()` 工厂方法让“无告警”的 severity 语义一致。
- 无状态、`@Component` + 构造注入、无实例字段，线程安全；分层正确（application → domain.service / domain.model，无 shared 反向依赖）。
- 测试用真实经纬度构造 100 m 方形，断言到 phase / fenceId / severity / messageKey 级别，不是只断言非空（除 L1 指出的一例）。

## 7. 结论与后续

**修订后通过。**
1. 立即修 H1（预计 ≤10 分钟）：home `valid=false` → NONE + 日志 + 单测。这是 T9 接入前**必须**落地的项，否则坏围栏会变成 CRITICAL 风暴。
2. T9 接入前完成 M1–M4：写清输入契约（或加防御过滤）、补 s 平局与 `ambiguousSite`、null 防御、`targetSiteId`；补 L1 列出的单测。
3. **建议继续 T7**：告警生命周期（episode 键、旧行 resolved + 新行）与聚合逻辑无依赖，可与 H1 修复并行推进；T9 开工前回头核对 M1–M4 已落地。

## 8. 无法验证的断言

- 坏围栏在真实库中的分布：只复核了顶点数/空值（上一轮只读 SQL），自相交多边形需 PostGIS 或应用侧逐个校验，未做。
- `Map.of` 迭代顺序在运行期间是否稳定：三次运行一致，但 JDK 未承诺；M2 的结论基于 `LinkedHashMap` 对照实验，不依赖 `Map.of` 的具体顺序。
- `ambiguousSite` 的 UI 提示（spec :382 “可提示”）属于前端范围，未评。
