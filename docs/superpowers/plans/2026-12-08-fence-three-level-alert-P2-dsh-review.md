# P2 前半段（T0–T5）只读评审 — fence three-level alert（DSH 第二意见）

> 评审对象：分支 `feat/fence-three-level-alert-p2` 的 P2 T0–T5。只读评审：未修改任何代码、未 commit/push。
> 本文档为评审记录，非操作指引；文中引用的界面/状态名词均为规格用语或代码标识符，不是界面文案。

## 1. 元数据

| 项 | 值 |
|---|---|
| 工作区 | `/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2` |
| 分支 / 基线 | `feat/fence-three-level-alert-p2`；基线 master `5b90a461`（P1 已合并，PR #214） |
| 评审提交 | `b2e56e76`（T0）、`96650de1`（T1）、`f3ca7b11`（T2–T4）、`eea84db6`（T5），均为 2026-12-08 07:21–07:28 +0800，作者 aime4eve |
| 变更规模 | 23 个文件，+1040 / −60；工作区干净（`git status --porcelain` 无输出） |
| 范围 | T0 Provider 链；T1 `LocalMetricProjection` / `SignedDistanceService` 与 ReadinessChecker 投影抽取；T2 `FenceStateClassifier`；T3 `SmallFenceEvaluator`；T4 `FenceStateMachine`；T5 `FenceEvaluationGate` / `FenceAssociationService` |
| 不在范围 | T6–T12（聚合告警、生命周期、i18n/推送、引擎接入、旧消费方、失效事件、集成测试）尚未实现，本文不按“缺失功能”报缺陷，只评 T0–T5 本身及其给 T6–T12 留下的接口 |
| 参照 | spec v1.3 `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md`、plan v1.3 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`、P1 评审两份 |

## 2. 独立验证记录（本机实际执行，主机名 `hktdeiMac.local`，无 Docker、未用远程测试床）

### 2.1 编译

| 命令 | 结果 |
|---|---|
| `./gradlew compileJava compileTestJava` | 首次 BUILD SUCCESSFUL in 33s，但两个任务均为 UP-TO-DATE（命中缓存） |
| `./gradlew compileJava compileTestJava --rerun-tasks` | `> Task :compileJava`、`> Task :compileTestJava` 真实执行，BUILD SUCCESSFUL in 43s，`COMPILE_RERUN_EXIT=0`（日志 `/tmp/p2-review-compile-rerun.log`） |

### 2.2 单元测试

命令（在 `smart-livestock-server/` 下）：

```
./gradlew test --tests 'AutoDeviceQualityProviderTest' --tests 'SignedDistanceServiceTest' \
  --tests 'FenceStateClassifierTest' --tests 'SmallFenceEvaluatorTest' --tests 'FenceStateMachineTest' \
  --tests 'FenceEvaluationGateTest' --tests 'FenceAssociationServiceTest' --tests 'FenceValidationReadinessCheckerTest'
```

结果：BUILD SUCCESSFUL in 16s，`TEST_EXIT=0`。`build/test-results/test/*.xml`（时间戳 2026-12-08T00:45:06–08Z）逐文件读取：

| 测试类 | tests | failures | errors | skipped |
|---|---|---|---|---|
| FenceAssociationServiceTest | 6 | 0 | 0 | 0 |
| FenceEvaluationGateTest | 7 | 0 | 0 | 0 |
| AutoDeviceQualityProviderTest | 5 | 0 | 0 | 0 |
| FenceStateClassifierTest | 1 | 0 | 0 | 0 |
| FenceStateMachineTest | 3 | 0 | 0 | 0 |
| FenceValidationReadinessCheckerTest（回归） | 8 | 0 | 0 | 0 |
| SignedDistanceServiceTest | 3 | 0 | 0 | 0 |
| SmallFenceEvaluatorTest | 3 | 0 | 0 | 0 |
| **合计** | **36** | **0** | **0** | **0** |

### 2.3 两个指定真实风险的实证

**风险 ①：`AutoDeviceQualityProvider` 的 `List<DeviceQualityProvider>` 自注入 / 循环依赖 — 不成立。**
用项目实际解析到的同一组 jar（Spring 6.1.8、Spring Boot 3.3.0，见 `smart-livestock-server/build.gradle:3`）写了最小复现：`AnnotationConfigApplicationContext` + `@ComponentScan`，注册 Default、Historical、Auto（`@Primary`，构造器注入 `List<DeviceQualityProvider>`）和一个注入单个 `DeviceQualityProvider` 的 Engine。输出：`rawListContainedSelf=false delegateCount=2 delegateSources=[DEFAULT, HISTORICAL_REST] engineProvider=AutoProvider providerBeanCount=3`。Spring 的 `DefaultListableBeanFactory.findAutowireCandidates` 在集合注入时会排除自引用，所以不会成环；`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/quality/AutoDeviceQualityProvider.java:29-31` 的 `instanceof` 过滤是冗余但无害的兜底。复现代码在 `/tmp/spring-selfref/scratch/SelfRefProbe.java`（未入库）。

**风险 ②：`buffer_distance` = 0 / NULL 时 `FenceStateClassifier` 抛异常 — NULL 安全，0 或负值是新的失败模式，但当前数据零暴露。**
- DDL：`smart-livestock-server/src/main/resources/db/migration/V26__alert_notification_model.sql:38` `buffer_distance INTEGER DEFAULT 50`，无 NOT NULL、无 CHECK。
- NULL 路径：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/entity/FenceJpaEntity.java:59-60`（`@Column(name = "buffer_distance") Integer`），`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/mapper/FenceMapper.java:71-73` 判空后才 set，因此回落到 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/model/Fence.java:133` 的默认值 50 → NULL 永远到不了领域对象。
- 0/负值路径：API 不可达（`CreateFenceCommand` / `UpdateFenceCommand` 没有 bufferDistance 字段；`src/main/java` 中该字段只出现在 Fence、FenceMapper、FenceJpaEntity、RanchOverviewDto、FenceDto、FenceApplicationService、ReadinessChecker），只能靠手工 SQL / datagen 写入。
- 数据核查（只读，`ssh agentic@172.22.1.123` 后 `docker exec -i <容器> psql -At`）：TEST `smart-livestock-server-postgres-1` 库 `smart_livestock` fences_total=6、null_buffer=0、zero_or_neg=0、lt3_vertices=0、null_vertices=0、null_buffer_polygon=0，全部 D=50；DEV `sl-dev-postgres-1` fences_total=8，各项均为 0，全部 D=50。两库 fences 表的 CHECK 只有 `chk_fences_fence_type`、`chk_fences_shape`、`chk_fences_status`，没有 buffer_distance 的约束。
- 失败链：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/FenceStateClassifier.java:19-21` 抛 `IllegalArgumentException("bufferDistance must be positive")` ← `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAssociationService.java:46-49` 在 `:31-38` 的循环里逐栏调用、无 try/catch → 一条坏栏会让整个 fix 的关联计算中断；T9 接入后会被消费者的外层 catch（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumer.java:231-232`，只打 error 日志）吞掉 → 该牧场三级引擎静默停摆。旧引擎免疫：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/BufferPolygonCalculator.java:34` 对 `<= 0` 直接返回空列表，`Fence.contains` 返回 false。
- 同类：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/SignedDistanceService.java:24-26` 顶点 <3 抛、`:29-31` 环无效抛（消息带 fence id，便于定位）。

### 2.4 NIX-412“渲染的带 ≡ 触发的带”实测

探针 `/tmp/nix412-probe/scratch/Nix412Probe.java`（对 `build/classes/java/main` 直接调用 `SignedDistanceService` + `BufferPolygonCalculator`，jts-core 1.19.0）：100 m × 100 m 正方形围栏，D=50，`buffer_polygon` 37 个顶点（JTS 每象限 8 段圆弧）。

- 直边方向与东北角对角线（45°，恰为圆弧顶点）：d=47…49.9 两者均为 true，d≥50.0 均为 false → 一致。
- 圆弧段中点方向（距东 5.625° / 16.875° / 39.375°）：d=49.8、49.9 时 `buffer_polygon` 渲染为 false，而有符号距离判定 `s < D` 为 true（不一致带宽 ≈ 0.24 m = R·(1−cos(π/32))，只出现在四个圆角）。
- 直边 d=50.0 恰在带边缘：浮点 s=49.9999…，`s < D` 为 true 而渲染为 false（刀锋点）。

结论：对齐误差 ≤ 0.25 m 且仅在圆角，相对设备误差 E ≥ 2.8 m 可忽略；但 `smart-livestock-server/src/test/java/com/smartlivestock/ranch/domain/service/SignedDistanceServiceTest.java:43-55` 只采样了中心、带外 10 m、带外 60 m 三个点，没有覆盖圆角与边界。

### 2.5 全量预检（可选，已执行）

`./scripts/precheck-ci.sh`（仓库根目录，后台任务）：后端 compile + 全量单元测试 `> Task :test` 真实执行，BUILD SUCCESSFUL in 2m 12s；`build/test-results/test/*.xml` 汇总 399 个套件、2104 个用例、failures=0、errors=0、skipped=10（golden/字体类 CI skip）；Flutter analyze 通过、全量测试 `+1071` All tests passed；脚本末行“预检全绿，与 CI 行为一致，可以 push”，`PRECHECK_EXIT=0`。日志 `/tmp/p2-review-precheck.log`。

## 3. 问题清单

严重度：blocker / high / medium / low。本轮无 blocker、无 high。

### M1（medium）单条坏围栏会让整个 fix 的关联计算抛未捕获异常

- 位置：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/FenceStateClassifier.java:19-21`、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/SignedDistanceService.java:24-31`、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAssociationService.java:31-51`
- 现象：`buffer_distance <= 0`、顶点 <3、环无效时 `evaluate` / `classify` 抛 `IllegalArgumentException`；`associate` 在循环内逐栏调用且不捕获，一条坏栏导致返回前整体抛出。
- 根因：校验语义从“旧引擎静默忽略（BufferPolygonCalculator.java:34 返回空、contains=false）”变成“快速失败”，但快速失败没有在单栏粒度收口；T9 接入后会被 `GpsLogEventConsumer.java:231-232` 的外层 catch 吞掉，形成按牧场的静默停摆（比旧引擎更差）。
- 暴露面：当前为零（见 2.3 数据核查；API 不可写，NULL 已被 mapper 兜住），所以不是 high；但 DDL 无 CHECK、datagen / 手工 SQL 可写入，属于潜伏缺陷。
- 建议：① `FenceAssociationService` 按栏降级（catch 后记一次 warn 并视为未关联），或把 `SignedDistanceService.evaluate` 改成返回 `Optional`/带 `invalid` 标记的结果，由调用方决定；② 补三条单测：D=0、顶点 <3、自交环；③ 可选：Flyway 加 `CHECK (buffer_distance > 0)`（涉迁移，需用户确认后再做）；④ T9 评审时核对“单栏异常不扩散”。
- 置信度：机制 high；暴露面 low。

### M2（medium）小围栏判定出现两套语义：`FenceDto` 与 `SmallFenceEvaluator` 结果不一致

- 位置：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/dto/FenceDto.java:75-93`（P1 遗留，`isSmallFence` 只算 `D >= R`）对比 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/SmallFenceEvaluator.java:41-52`（`D >= R` 之外还做负缓冲区“没有安全内部”判定）。
- 现象：20 m × 200 m、D=15 的窄栏：R≈18.18 > 15，`FenceDto` 返回 smallFence=false / approachUsable=true，而引擎判为小围栏（`SmallFenceEvaluatorTest.java:34` 已固定该语义）。前端会显示“可用接近预警”而引擎实际跳过 APPROACHING。
- 根因：P1 时评估器尚不存在，DTO 自带了一份近似实现；P2-T3 引入正本后没有回收。
- 建议：`FenceDto` 委托 `SmallFenceEvaluator`（FenceDto 是 record，可在 `FenceApplicationService` 组装处注入评估器，或把评估器改为无状态静态工具）；补一条“DTO 与评估器对同一组围栏结果一致”的测试。
- 置信度：high（代码可读出分歧）。

### M3（medium）门控把“时钟回拨/重放定位”与“长间隔”混为一谈，会触发 `.rebased` 告警

- 位置：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceEvaluationGate.java:23-25`（`!continuous → LONG_GAP`）；上游 `smart-livestock-server/src/main/java/com/smartlivestock/shared/domain/MovementPhysics.java:42-46`（elapsed ≤ 0 → `Assessment.NO_PREVIOUS`，`:32` 该结果 trusted=true、speedMps=null）、`:49-51`（>12h 也返回 speedMps=null）；消费者 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumer.java:170-171` 用 `speedMps != null` 定义 continuous。
- 现象：设备时间戳超前（`FUTURE_FIX_TOLERANCE` 路径）时，下一条定位的 elapsed ≤ 0，门控得到 trusted=true、continuous=false、hasPrevious=true → LONG_GAP。按 spec §4.8 规则 2，T9 会对每个已关联且在栏外的围栏各发一条 `.rebased` 的 JUST_LEFT / FAR 告警；旧引擎对这种 fix 只做重基线（恢复告警、不新建）。
- 根因：门控只拿到布尔三元组，拿不到“为什么 continuous=false”；代码里对 clock-reversed 的既有语义是“不做推断、不抑制”，门控把它当成了 12 小时断档。
- 建议：T9 在 LONG_GAP 分支用真实间隔判定（`Duration.between(previousAt, recordedAt) > 12h` 才按规则 2 发 `.rebased`，否则按 SKIP 或只重基线）；或给 `decide` 增加间隔/`Assessment` 参数并补“clock-reversed → SKIP”单测。
- 置信度：medium（需要设备时钟缺陷才触发，但代码明确预期这种输入）。

### L1（low）`Decision.toResolve` 只带 `from`，不自愈残留告警

- 位置：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/FenceStateMachine.java:25-27`、`:31-33`
- 说明：`from == to` 返回 none，所以同相位只换 message_key 的场景（spec §4.7 CROSS_SITE_ANOMALY → ESCAPE）必须由 T6/T9 在状态机之外处理；`toResolve` 只有 `from`，若创建与恢复之间崩溃，残留的另一相位行不会被下一帧清理（唯一索引按相位各自一条，同一栏可同时持两相位）。这不是 T4 的错——状态机职责是“本帧决策”——但 T9 的契约必须写明：恢复时按 (livestock, fence) 恢复所有 ≠ to 的相位；聚合告警挂在 home boundary 的 fence_id 上（spec §4.5.1），boundary 相位推进时顺带恢复 SITE_TRANSFER / CROSS_SITE / ESCAPE 是预期行为，需在 T9 注释里点明。

### L2（low）`FenceDistance.inside` 在 s=0 时为 false，与规格口径相反

- 位置：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/SignedDistanceService.java:33`（JTS `contains` 对边界点返回 false，探针输出 `inside=false signed=0.0`）；spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:300` 写“s=0 归入栏内”。
- 影响：分类器对 0 仍判 APPROACHING，所以结果正确；但 T9 若直接用 `inside` 标志会与分类器矛盾。建议 T9 只依赖 `FenceStateClassifier`，或在 javadoc 标注该标志是“严格内部”。

### L3（low）NIX-412 回归测试采样过粗

- 位置：`smart-livestock-server/src/test/java/com/smartlivestock/ranch/domain/service/SignedDistanceServiceTest.java:43-55`
- 建议：在测试注释里写明容差（圆角 ≤ 0.25 m），补一条沿圆弧段中点方向、d=49.7/49.9/50.1 的采样断言“误差 ≤ 0.25 m”；另补服务级 s=0 用例（plan T1 验证项列了“边界”）。

### L4（low）配置健壮性与 Provider 测试

- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/quality/AutoDeviceQualityProvider.java:45-49`：`default -> "DEFAULT"` 会把 `REPORTED_ACCURACY`、拼写错误等静默映射到 DEFAULT（“宽容解析 + 兜底默认值让错误隐身”）。建议未知值打 warn，或改用枚举绑定。spec `:561` 的取值 `AUTO | REPORTED | HISTORICAL | DEFAULT` 与实现一致，不算偏差。
- `:80-81` 与 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/quality/DefaultQualityProvider.java:15`、`:23-26` 重复了 30 m / UNCALIBRATED 字面量，建议引用同一常量。
- `smart-livestock-server/src/test/java/com/smartlivestock/ranch/application/quality/AutoDeviceQualityProviderTest.java:29-72` 五个用例全部手工 `new`，没有覆盖 Spring 装配（`@Primary` + 列表注入）。本轮已用探针证明装配安全（2.3），建议把探针固化成 `ApplicationContextRunner` 用例，防止将来新增 `DeviceQualityProvider` 实现时回归。

### L5（low）TRANSPORT ↔ RECOVERING 期间不再有“进栏即恢复”的等价行为

- 位置：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceEvaluationGate.java:17-19`、`:32`；旧路径 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumer.java:214-224`（位置推进时 `:221-222` 调 `resolveIfInsideAnyFence`）。
- 说明：新门控对这些转换返回 SKIP，与 spec §4.8 “不可信/DRIFT/TRANSPORT 不创建也不恢复”一致，属于规格决定而非缺陷；但效果是运输期间告警恢复最多推迟到回到 NORMAL。建议在 T9/T10 验收里写明，避免被当作回归。

### L6（low）关联接口的参数契约与性能注记

- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAssociationService.java:28-40`：`alertedFenceIds` 的查询条件（7 天内任意状态 FENCE_*，spec `:444`）没有写在参数 javadoc 里，而 spec `:457`（§4.9）又写成“当前 ACTIVE 告警”，规格自身不一致；实现遵循 `:444`（R2 结论）。建议 T9 实现查询时以 `:444` 为准，并在参数 javadoc 写明由调用方负责时间窗与状态过滤。
- `inside()` 每次调用 `SignedDistanceService.evaluate` 都重新投影多边形；关联阶段对每个围栏投影两次（previous、current），T9 评估阶段再投影一次。当前围栏数 ≤ 8 可忽略，建议 T9 评审时按 fence 缓存投影几何（按 version 失效）。
- 测试缺口：`smart-livestock-server/src/test/java/com/smartlivestock/ranch/domain/service/FenceStateMachineTest.java:42-59` 没有 boundary + alertOnExit=false 用例（实现 `:38-42` boundary 分支优先，语义正确，但未被固定）。

## 4. 与计划 P2-T0–T5 逐项对照

| 任务 | 计划要求（plan v1.3） | 实际 | 判定 |
|---|---|---|---|
| T0 | record 五字段；Default E=30m/UNCALIBRATED/DEFAULT；Auto 按 `smartlivestock.gps-quality.source` 选择；验证“accuracy 全 NULL 回退 Default” | `QualityEstimate.java:11-17` 五字段齐全；`DefaultQualityProvider.java:15`、`:23-26`；`AutoDeviceQualityProvider.java:41-60`；`AutoDeviceQualityProviderTest.java:40`、`:62` 覆盖回退 | 已实现 |
| T1 | 抽出 `LocalMetricProjection`；ReadinessChecker 行为不变；NIX-412 回归测试；验证项含“边界” | 抽取逐行等价（常量/公式/`polygon`/`sameCoordinate` 一致），`FenceValidationReadinessCheckerTest` 8/8；回归测试存在但采样粗、无 s=0 用例 | 已实现，测试覆盖偏差（L3） |
| T2 | `classify(s, D)` 四段 | `FenceStateClassifier.java:18-32`，测试 7 个边界值 = spec §4.2 | 已实现 |
| T3 | R=2A/P、D≥R、负缓冲区；三组样例 | `SmallFenceEvaluator.java:23-54`，三用例与 spec §4.3 一致 | 已实现；但 P1 的 `FenceDto` 近似实现未回收（M2） |
| T4 | 4×4 矩阵；boundary 只发 APPROACHING；zone alertOn_exit=false 只推进状态 | `FenceStateMachine.java:23-44`，三组测试 | 已实现（L1、L6 测试缺口） |
| T5 | 首帧/长间隔/恢复帧/不可信 四类门控 + 首帧关联；7 天历史告警算关联；DISMISS 不永久静默；五类单测 | 门控 + 关联已实现并有 13 个用例；“7 天窗口”与“DISMISS 不静默”都依赖 T9 传入的 `alertedFenceIds`，T5 本身不查库 | 部分实现（按分工属 T9）；接口契约需补文档（L6） |

## 5. 为 T6–T12 留下的接口是否合理

| 接口 | 评价 |
|---|---|
| `DeviceQualityProvider.source()/estimate(deviceId)` + `QualityEstimate` | 足够：T9 只需 `eMeters` 与 `source`；`null` 表示无估计的约定清晰。`Auto` 作为唯一注入点（`@Primary`）的设计成立。 |
| `SignedDistanceService.evaluate(fence, point) → FenceDistance(signedDistance, inside)` | 足够：同一投影里算 inside 与距离，T9 可直接喂 `FenceStateClassifier`。异常语义需在 M1 收口后才能交给消费者。 |
| `FenceStateClassifier.classify(s, D)` | 足够，纯函数。 |
| `SmallFenceEvaluator.evaluate(fence) → Result(small, radiusMeters)` | 足够，`radiusMeters` 可供前端展示；需与 `FenceDto` 合流（M2）。 |
| `FenceStateMachine.decide(from, to, boundary, alertOnExit) → Decision(toCreate, toResolve)` | 够用但偏窄：T9 需要自己处理同相位换 message_key、残留相位清理（L1）。可接受，前提是把契约写进 T9。 |
| `FenceEvaluationGate.decide(from, to, trusted, continuous, hasPrevious)` | 五种模式与 spec §4.8 对齐；对 clock-reversed 无能为力（M3），T9 需要额外用真实间隔判定。 |
| `FenceAssociationService.associate(previous, current, fences, alertedFenceIds)` | 签名足够：`fences` 由 T9 按 spec §4.5.4 计算每帧评估集合，`alertedFenceIds` 由 T9 查 7 天窗口。`previous` 应是消费者的可信位置（credible position），不是上一条原始 fix——与 T9 的现有语义一致。 |

架构分层：`ranch.application.fence` / `ranch.application.quality` 只依赖 `ranch.domain.{model,service}`；`SmallFenceEvaluator` 引用 `shared.domain.MovementPhysics` 与 `ranch/domain` 既有的 13 处引用一致；未触碰 `smart-livestock-server/shared/`；所有新服务无实例状态（线程安全）；未发现未使用的 import；编译干净。仓库没有 ArchUnit，分层靠约定。

## 6. 做得好

- 投影抽取是逐行等价的重构，ReadinessChecker 的 8 个测试保持绿色，且把 `sameCoordinate` 变成可复用的静态方法。
- 判定不再依赖 `buffer_polygon`：两库当前 `null_buffer_polygon=0` 只是巧合，新引擎对 NULL 渲染几何天然免疫。
- 异常消息带 fence id，便于线上定位。
- 状态机测试覆盖完整 4×4 矩阵，boundary 优先于 alert_on_exit 的语义被固定。
- Provider 链用仓库既有的 `@Component + @ConfigurationProperties` 模式（11 处先例），yml 缩进正确、环境变量可覆盖。
- Spring 自注入风险经实证不存在，`instanceof` 过滤作为防御性代码保留合理。

## 7. 结论

**修订后通过。** T0–T5 的实现与 spec v1.3 / plan v1.3 一致，36 个单测全部通过，两个指定风险一个不成立（Spring 自注入）、一个是潜伏缺陷（D=0 异常扩散）。

- 建议在 T9 接入消费者之前修 M1（单栏降级）、M2（`FenceDto` 合流）、M3（LONG_GAP 用真实间隔判定）；L1/L2/L6 的契约类内容应写进 T9 的任务说明。
- 建议继续 T6–T12；M1–M3 可作为独立小提交随 T6 一起落地，不阻塞 T6/T7（聚合与生命周期不经过 `FenceAssociationService`），但 T9 开始前必须合入。

## 8. 无法在本机验证的断言

- 未运行 `remote-integration-test.sh`（任务要求不跑远程测试床）；`@DataJpaTest` / Testcontainers 装配未验证——本轮无实体与迁移改动，风险为零。
- 未在 dev 部署，未用真实 MQ 流量观察新服务（T0–T5 尚未接入消费者，线上行为不变）。
- M3 的触发需要设备时间戳超前（`FUTURE_FIX_TOLERANCE`）的真实样本，本机只用代码路径推演，未用真库数据复现。

## 9. 收口清单

- 评审期间工作区保持干净：`git status --porcelain` 仍为空（本文档为未跟踪新文件）。
- 探针与日志只写在 `/tmp`（`spring-selfref/`、`nix412-probe/`、`p2-review-*.log`），未进入仓库。
