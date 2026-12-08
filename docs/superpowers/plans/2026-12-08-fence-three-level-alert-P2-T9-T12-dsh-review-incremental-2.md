# P2 T9–T12 增量复审（第 2 轮，1e16daba）— 独立只读评审

> 评审对象：`feat/fence-three-level-alert-p2` 上的提交 `1e16daba`（区间 `2a71814c..1e16daba`）。
> 只复审三点：N1（boundary 守卫）、N2（失效判定只对 boundary 判聚合键）、N3（`RanchAlertData.copyWith` 丢字段），并确认已修项未回归。
> 上一轮全文：`docs/superpowers/plans/2026-12-08-fence-three-level-alert-P2-T9-T12-dsh-review.md`（第 268 行起为第 1 轮增量评审）。

## 1. 元数据

| 项 | 值 |
|---|---|
| 仓库 / 分支 | `L3-smart-livestock` / `feat/fence-three-level-alert-p2` |
| worktree | `.worktrees/fence-three-level-alert-p2` |
| 复审区间 | `2a71814c..1e16daba`，共 1 个提交：`1e16daba` “fix(ranch): close the incremental T9–T12 review findings”，9 files，+101 / −9 |
| HEAD | `1a45a09c`（仅评审文档，不属于复审对象） |
| 执行环境 | 本机 `hktdeiMac.local`，JDK 21.0.4，Flutter 3.41.5；本机无 Docker，Testcontainers 用例本地 skip |
| 评审员 | lead（独立只读；未修改任何仓库文件，未 commit / push；`git status --porcelain` 执行前后均为空） |
| **结论** | **通过**。N1、N2、N3 均已修复并经反向探针独立复现确认；未发现新的 High；新增 1 项 Low（N10，存量行为）与两处测试缺口，不阻塞 |
| 用语声明 | 文中界面文案一律标注 i18n 键；键名见 `Mobile/mobile_app/lib/l10n/app_zh.arb`、后端 `messages_zh.properties`。未引用任何界面入口或操作步骤 |

依据优先级：spec v1.3（§4.3–§4.9、§9.2、§9.4、§10.2）> plan v1.3（P2-T9–T12）> 已确认原型 > `AGENTS.md` / `WORKFLOW.md`。本轮只判“是否修掉、是否引入回归”，不提新的业务流程设计。

## 2. 独立验证记录

全部命令由评审员在本机实际执行（2026-12-08 18:20–18:43，Asia/Shanghai）。探针源码在 `/tmp/t912-probe/scratch/`、`/tmp/t912-inc2/`，不入仓。

| # | 命令 | 实际结果 |
|---|---|---|
| 1 | `git log --oneline 2a71814c..1e16daba`；`git show --stat 1e16daba`；`git status --porcelain` | 1 个提交（`1e16daba`）；9 files changed, 101 insertions(+), 9 deletions(-)；工作区为空 |
| 2 | `cd smart-livestock-server && ./gradlew compileJava compileTestJava --rerun-tasks -q` | 退出码 0（18:20:35–18:21:35），无 error |
| 3 | `./gradlew test --tests 'ThreeLevelFenceAlertEngineLifecycleTest' --tests 'FenceAlertInvalidationServiceTest' --tests 'ThreeLevelFenceAlertEngineTest' --tests 'FenceAlertLifecycleServiceTest' --tests 'FenceAggregationServiceTest' --tests 'FenceApplicationServiceTest' --tests 'PushDispatchServiceTest' --tests 'GpsLogEventConsumerTest' --tests 'AlertDtoTest' --tests 'FenceAlertMessagesTest' --tests 'SignalQueryServiceTest'` | `BUILD SUCCESSFUL in 45s`，`TEST_EXIT=0`；XML 合计 **11 个类 / 138 用例 / failures 0 / errors 0 / skipped 0**（时间戳 18:24:31） |
| 4 | `cd Mobile/mobile_app && flutter analyze` | 14 info / 0 warning / 0 error，退出码 1（analyze 把 info 记为致命，属存量）；**本次改动文件 0 告警** |
| 5 | `flutter test test/features/ranch/ranch_models_test.dart test/features/alerts test/features/ranch test/features/fence test/features/pages` | `01:04 +351 ~1: All tests passed!`，退出码 0（含新增用例 `copyWith(read:) keeps the three-level fields`） |
| 6 | `flutter gen-l10n`（N6 抽查） | 退出码 0；执行后 `git status --porcelain` 仍为空（生成物与 arb 一致） |
| 7 | `./scripts/remote-integration-test.sh`（123 testbed，rsync 当前 worktree） | `BUILD SUCCESSFUL in 1m 53s`，“远程测试全绿”，退出码 0（18:31:35–18:33:31） |
| 8 | `./scripts/remote-integration-test.sh --target GpsAlertFlowTest --skip-sync` | `BUILD SUCCESSFUL in 4s`，“远程测试全绿”，退出码 0；远端 XML（只读 ssh 读取）：3 个套件 / **12 用例 / failures 0 / errors 0 / skipped 0**（`PureDomainFlow` 2、`EdgeCases` 3、`EndToEndFlow` 7，时间戳 10:33:37Z） |
| 9 | `./scripts/precheck-ci.sh` | 后端全量 `BUILD SUCCESSFUL in 4m 10s`（本地 XML 407 套件 / 2192 用例 / failures 0 / errors 0 / **skipped 10**）；Flutter analyze 通过；Flutter 全量 `03:31 +1082 ~4: All tests passed!`；“预检全绿”，`PRECHECK_EXIT=0`（18:33:36–18:43:08） |

第 3 项逐类结果：

| 测试类 | 用例 | 失败 / 错误 / 跳过 |
|---|---|---|
| `ThreeLevelFenceAlertEngineLifecycleTest` | 3 | 0 / 0 / 0 |
| `FenceAlertInvalidationServiceTest` | 5 | 0 / 0 / 0 |
| `ThreeLevelFenceAlertEngineTest` | 18 | 0 / 0 / 0 |
| `FenceAlertLifecycleServiceTest` | 11 | 0 / 0 / 0 |
| `FenceAggregationServiceTest` | 16 | 0 / 0 / 0 |
| `FenceApplicationServiceTest` | 17 | 0 / 0 / 0 |
| `PushDispatchServiceTest` | 14 | 0 / 0 / 0 |
| `GpsLogEventConsumerTest` | 36 | 0 / 0 / 0 |
| `AlertDtoTest` | 6 | 0 / 0 / 0 |
| `FenceAlertMessagesTest` | 5 | 0 / 0 / 0 |
| `SignalQueryServiceTest` | 7 | 0 / 0 / 0 |

未跑 / 无法在本机验证的部分见第 7 节。本地 skip 的 10 条为 Testcontainers 用例（本机无 Docker），由第 7、8 项在 123 testbed 的真实 Docker 上覆盖并全绿。

### 2.1 反向探针（评审员自建，不入仓）

探针均使用**真实的** `ThreeLevelFenceAlertEngine`、`FenceAlertLifecycleService`、`FenceAlertInvalidationService`（或 `FenceApplicationService`），仅把仓储替换为按 JPQL 语义实现的内存实现。夹具：以纬度 28.240、经度 112.840 为中心的正方形，`D = 50 m`。

**探针 A/B/C（`T912IncProbe2.java`，JDK 21，退出码 0，无未实现的仓储调用）**

| 场景 | 步骤 | 实际输出（节选） |
|---|---|---|
| A1 | boundary 100（400×400）+ zone 200（100×100）；从栏内走到栏外 300 m → 生成 zone FAR 行与 ESCAPE 行；把 ESCAPE 行置为 `DISMISSED`；下一帧同状态（300 m → 310 m） | `A1_RESULT boundaryActiveRows=1 escapeRows=1 ghostBoundaryApproachRows=0 zoneFarRows=1`；本帧事件数 = 1 |
| A2 | 同上，走到 220 m（JUST_LEFT）后 DISMISS，下一帧同状态 | `A2_RESULT boundaryActiveRows=1 escapeRows=1 ghostBoundaryApproachRows=0 lastPhase=JUST_LEFT` |
| A3 | 只有 boundary；APPROACHING 被 DISMISS；下一帧同状态 | `A3_RESULT boundaryApproachRecreated=1` |
| A4 / A4B | 只有 zone；APPROACHING / JUST_LEFT 被 DISMISS；下一帧同状态 | `zoneApproachingRecreated=1` / `zoneJustLeftRecreated=1` |
| A5 | 只有 zone（100×100）；FAR 被 DISMISS；下一帧同状态 | `zoneFarRecreated=1` |
| B1 | zone FAR 行生效时修改该 zone 几何，牲畜仍在栏外 150 m（≥ D） | `B1_RESULT resolved=0 zoneRowActive=1 zoneRowPhase=FAR` |
| B2 | zone JUST_LEFT 行；三次几何编辑（60 m 外、120 m 外、500 m 外），再把可信位置移回栏内后编辑 | 前三次 `resolved=0`；移回栏内后 `resolved=1 active=0 resolvedType=GEOMETRY_CHANGED` |
| B3 | boundary 的 ESCAPE 行；编辑 boundary 几何；下一帧 | `B3_RESULT boundaryEscapeResolved=1 recreatedActive=1` |
| C1 | 13 小时间隔后的重基线帧（栏外 300 m），随后一条正常帧 | 重基线帧生成键为 `alert.fence.escape.rebased` 的行，事件 1；下一帧该行被自动恢复（`resolvedType=AUTO`）并新建键为 `alert.fence.escape` 的行，本帧事件 1 |

**Dart 探针（`copywith_probe2_test.dart`，`flutter test` 退出码 0）**

输入一行含全部字段的数据（含 `deviceCode`、`livestockId`、`fenceId`、`distance`、`direction`、`phase=FAR`、`alertConfidence=LOW`、`qualitySource=DEFAULT`、`signedDistanceM=120.0`、`messageKey=alert.fence.escape.rebased`），执行 `copyWith(read: true)`：

`COPYWITH_PROBE2 phase=FAR conf=LOW source=DEFAULT dist=120.0 key=alert.fence.escape.rebased isRebased=true read=true deviceCode=C001 livestockId=10 fenceId=100 distance=12.5 direction=NE | legacy after copy: phase=null isRebased=false read=true`

**探针 D（`T912IncProbe3.java`，Mockito 5.11.0，退出码 0）— `deleteFence` 接线**

| 场景（牧场 `alert_mode`） | `resolveAll` 调用 | `clearFenceReference` 调用 | 顺序 |
|---|---|---|---|
| `THREE_LEVEL`，保留历史 | 1 | 1 | 先 `resolveAll(5, "FENCE_DISABLED")` 后 `clearFenceReference(5)`（`InOrder` 校验通过） |
| `THREE_LEVEL`，连同告警删除 | 0 | 0 | — |
| `LEGACY`，保留历史 | 0 | 1 | — |
| 查不到牧场记录，保留历史 | 0 | 1 | — |
| 未知模式字符串 `WHATEVER`，保留历史 | 0 | 1 | — |
| 小写 `three_level`，保留历史 | 1 | 1 | 同上 |

**探针 E（`T912IncProbe4.java`，退出码 0）— 围栏角色变更（第 5 节备注的证据；该场景经现行 API 不可达）**

| 场景 | 实际输出 |
|---|---|
| R1：boundary 的 ESCAPE 行生效时，把角色改为 `sub` 并触发失效 | `R1_RESULT resolved=0 activeRows=1 boundaryRoleRowsKeptOnSubFence=1`（该行仍为 `FENCE_BREACH / CRITICAL`，下一帧不变） |
| R2：zone 的 JUST_LEFT 行生效时，把角色改为 `boundary` 并触发失效 | `R2_RESULT resolved=0 activeRows=1 zoneExitRowsOnBoundaryFence=1` |

## 3. N1 / N2 / N3 逐条判定

### N1 — boundary 守卫：**已修复**

- **代码**：`ThreeLevelFenceAlertEngine.java:129-133` 在“同状态、无新建”时调用 `recreateIfDismissed`；`ThreeLevelFenceAlertEngine.java:137-141` 新增守卫 `if (isBoundary(fence) && phase != FenceState.APPROACHING) return;`，`isBoundary` 见 `ThreeLevelFenceAlertEngine.java:400-402`。聚合行此后只由 `applyAggregate` 的 `createIfAbsent` 重建。
- **复现证据**：探针 A1、A2 —— DISMISS 聚合行后下一帧，boundary 上恰 1 条 ACTIVE 行，键仍为 `alert.fence.escape`，没有出现 `alert.fence.boundaryApproach` 幽灵行，同一牲畜不再有两行。上一轮同场景会多出一条 `WARNING` 的幽灵行。
- **规则 4 未被误伤**：探针 A3（boundary APPROACHING）、A4（zone APPROACHING）、A4B（zone JUST_LEFT）、A5（zone FAR）在 DISMISS 后下一帧均重建 1 条。
- **推送影响（推演，未接 APNs）**：修复前一次 DISMISS 后的下一帧产生 2 个 `AlertCreatedEvent`（幽灵行 + ESCAPE 行），幽灵行是 `FAR` 且 `ACTIVE`，会以键 `alert.fence.boundaryApproach` 的文案推送，随后 ESCAPE 行因“`WARNING` 不能吞掉 `CRITICAL`”再推一次，共 2 条；修复后只有 1 个事件、1 条 `CRITICAL` 行，同一牲畜 5 分钟内已推过 `CRITICAL` 时合并，否则推 1 条。
- **残余风险**：单测 `dismissedBoundaryAggregateIsRebuiltWithoutAGhostApproachRow`（`ThreeLevelFenceAlertEngineLifecycleTest.java:154`）只覆盖 FAR；JUST_LEFT 仅由评审探针 A2 覆盖，建议补一条单测。另：DISMISS 后下一帧立即重建属于既定口径（spec §4.8 规则 4，与旧引擎行为一致），但用户体感是“刚忽略又出现”，该口径取舍留给用户（上一轮已列为决策项，本轮不重复）。

### N2 — 失效判定只对 boundary 判聚合键：**已修复**

- **代码**：`FenceAlertInvalidationService.java:72-74` 改为 `if (isBoundary(fence) && FenceAlertKeys.isAggregate(alert.getMessageKey())) return false;`，`isBoundary` 见 `FenceAlertInvalidationService.java:89-91`；其余路径（`ThreeLevelFenceAlertEngine.java` 的 `isBoundary`）口径一致。
- **复现证据**：探针 B1 —— zone 的 FAR 行在修改 zone 几何后 `resolved=0`、仍为 `ACTIVE / FAR`（上一轮同场景被误恢复且不再重建）。B2 —— zone JUST_LEFT 行按相位保留，相位仍成立时 0 恢复，可信位置回到栏内后以 `GEOMETRY_CHANGED` 恢复。B3 —— boundary 上的聚合行仍被恢复，并在下一帧由 `applyAggregate` 重建。
- **LEGACY 不触发失效**：`FenceApplicationService.java:122-127` 的 `isThreeLevel` 以 `equalsIgnoreCase` 匹配；更新路径 :184-185、:218-219 与删除路径 :259-261 均先过该判断。单测 `updateFence_onLegacyFarmKeepsTheOldAlertBehaviour`（`FenceApplicationServiceTest.java:310`）通过；删除路径由探针 D 确认 `LEGACY`、牧场记录缺失、未知模式均不触发。
- **残余风险**：未发现。（评审中顺带探查了“告警生效期间变更围栏角色”的情形，经核实现行 API 不会改变已有围栏的角色，见第 5 节备注。）

### N3 — `RanchAlertData.copyWith` 丢字段：**已修复**

- **代码**：`ranch_models.dart:484-490` 在 `copyWith` 中透传 `phase`、`alertConfidence`、`qualitySource`、`signedDistanceM`、`messageKey`（`ranch_models.dart:462-492`）。`RanchAlertData` 只有 `fromJson`（:438-460）与 `copyWith` 两个构造路径，`copyWith` 的唯一调用点是 `ranch_controller.dart:63` 的已读标记，因此缺口已闭合。
- **复现证据**：Dart 探针 —— `copyWith(read: true)` 后五个字段全部保留，`isRebased` 仍为 `true`，`read` 变为 `true`，`deviceCode`、`livestockId`、`fenceId`、`distance`、`direction` 均不丢；旧引擎行（字段为空）复制后仍为空、不误判为三级行。单测 `ranch_models_test.dart:59` 通过。
- **残余风险**：单测未直接断言 `messageKey` 与 `deviceCode`（探针已覆盖），可顺手补上。

## 4. 回归抽查

| 项 | 结论 | 证据 |
|---|---|---|
| H1 zone FAR 行不被聚合清扫误恢复 | 未回归 | `resolveAggregates` 相关代码本次未改；`zoneFarSurvivesTheAggregateReconciliation`（`ThreeLevelFenceAlertEngineLifecycleTest.java:135`）通过；探针 A1 中 DISMISS 聚合行再推进后 zone FAR 行仍为 1 |
| H2 LEGACY 不触发失效 / 三级失效按相位 | 未回归 | 见 N2；`FenceAlertInvalidationServiceTest` 5 条通过 |
| M1 DISMISS 后重建 | 未回归 | 探针 A1–A5 |
| M2 / M3 未分配牲畜的区域集合、ACTIVE 行不限 7 天 | 未回归 | 引擎这两段代码本次未改；`ThreeLevelFenceAlertEngineTest` 18 条通过 |
| M4 推送规则 | 未回归 | `PushDispatchService` 本次未改；`PushDispatchServiceTest` 14 条通过 |
| M5 / M6 几何回退仅 LEGACY、相位配色含 severity | 未回归 | `SignalQueryService`、`fence_phase_style.dart` 及 3 个消费方本次未改；Flutter 351 条通过 |
| N6 孤儿元数据 | 已清除 | 用脚本解析 arb：`zh` / `en` 的孤儿 `@` 仅剩 `@locale`（合法项）；生成文件对已删 4 个键 0 引用；`flutter gen-l10n` 后工作区无差异 |
| `deleteFence` 接线 | 符合 | 探针 D + 单测 `deleteFenceOnThreeLevelFarmResolvesActiveAlertsBeforeDetaching`（`FenceApplicationServiceTest.java:293`） |
| L3（`eP95M`）、N4、N5、N7、N8 | 未恶化 | 相关文件不在本次提交的改动范围内 |

## 5. 新发现

**N10（Low，存量行为，非本次引入）— 重基线行在下一条正常帧即被替换**

- 现象：长间隔重基线生成的 `.rebased` 行，在下一条正常帧被自动恢复（`resolvedType=AUTO`）并新建一行同相位的普通行（探针 C1）。
- 影响：同一事件多一行、多一个 `AlertCreatedEvent`；若下一条正常帧落在 5 分钟合并窗口之外，会再推一次。
- 建议：同相位 `.rebased` 行仍 `ACTIVE` 时原地保留（或只改键），不“恢复 + 新建”；补单测。

**备注（不计缺陷）— 若将来允许修改已有围栏的角色，失效判定需补一处守卫**

- 评审探针 E 模拟了“告警生效期间把 boundary 改成 `sub`”：`stillHolds` 只看围栏当前的角色（`FenceAlertInvalidationService.java:72`、:89-91），原有的 ESCAPE 行（`FENCE_BREACH / CRITICAL`）会按区域规则保留为 `ACTIVE`（探针 R1）。
- 经核实，**现行代码没有修改已有围栏角色的路径**：`updateFence` 只改名称、顶点、颜色、形状（`FenceApplicationService.java:156-172`），`setFenceType` 只在创建时调用（`FenceApplicationService.java:67`）与数据库装载时使用。因此该场景目前不可达，不计入缺陷。
- 建议：将来若上线角色 / 所属场区编辑接口（plan 的 P2-T4、P4 范围），在 `stillHolds` 中把“非 boundary 上的 `FENCE_BREACH` 行”也视为聚合行，或角色变更时直接 `resolveAll`，并补用例。

**测试缺口（Low）**：boundary JUST_LEFT 的 DISMISS 重建无用例（N1 残余）；`deleteFence_keepAlerts_detachesReferencesInsteadOfDeleting`（`FenceApplicationServiceTest.java:129`）未显式断言失效服务未被调用，LEGACY 删除路径不触发目前只由探针 D 佐证。

## 6. 结论

**通过。**

- N1、N2、N3 均已修复，判定来自评审员自行执行的探针（真实引擎 + 真实生命周期 / 失效服务）与 138 条定向用例，不依赖提交信息。
- 未出现 N1 / N2 / N3 的回归，未发现新的 High；上一轮的 H1、H2、M1–M6、N6 均未回归。
- 作者声称的 “precheck-ci.sh green（后端全量 + 1082 Flutter 用例）、remote-integration-test.sh green、定向用例通过” 均已独立复现。
- 不阻塞合并的跟进项：N10、两处测试缺口，以及作者已计划另立工单的 L3（`eP95M`）、L4、L5、L7、L8。建议在进入 P3 前把 N10 登记为后续工单。

## 7. 无法验证的断言

1. **新查询的数据库语义**：`findAssociatedFenceIds`、`findActiveFenceAlerts`、`findByLivestockIdAndFenceId`、`findRecentlyPushedByLivestockId` 的 JPQL（含 `phase IS NOT NULL`、类型过滤）没有任何用例在 PostgreSQL 上执行——远程默认集只校验了上下文能启动（JPQL 语法合法），`GpsAlertFlowTest` 仍只走 LEGACY 引擎（上一轮 M7 / L4 未处理）。本轮探针用的是按 JPQL 语义手写的内存实现。
2. **APNs 推送**：无 APNs 环境，合并窗口与 `CRITICAL` / `WARNING` 规则只有单元测试与推演。
3. **界面实际渲染**：没有 widget 测试或浏览器走查；相位卡片的配色与标签只由 `fence_phase_style_test` 与模型单测间接覆盖。
4. **本地 Testcontainers**：10 条本地 skip（无 Docker），由 123 testbed 的两次远程运行覆盖；`--target GpsAlertFlowTest` 的用例数来自只读 ssh 读取远端 XML。
5. **Flyway**：本次提交没有迁移，无可验证项。
