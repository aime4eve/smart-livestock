# 围栏三级告警 P2 T9–T12 独立只读评审（DSH）

> 评审员：DSH 独立只读评审员（lead）。本文所有结论均来自评审员自己在分支 `feat/fence-three-level-alert-p2` 上实际执行的命令与探针，不采信提交信息或作者说明中的自述。评审过程未修改任何仓库文件（探针源码放在 `/tmp/t912-probe/`，Gradle init 脚本放在 `/tmp/t912-probe-init.gradle`）。

## 1. 元数据

| 项 | 值 |
| --- | --- |
| 评审对象 | 分支 `feat/fence-three-level-alert-p2` 的 P2 T9–T12 产出物 |
| 提交区间 | `b2a1489e..b48f747e`（4 个提交，作者 aime4eve，2026-12-08） |
| 提交清单 | `c569fd5b` T9 三级引擎 + `farms.alert_mode` 路由 + `signedDistanceM` 契约；`e1c80568` T10 旧消费方四态 + Flutter phase 渲染 + 小围栏提示；`eaf857b0` T11 几何变更失效（`resolved_type`）；`b48f747e` T12 引擎边界用例 + `message_args` 序列化加固 |
| 工作区 | `/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`，HEAD = `b48f747e`，`git status --porcelain` 为空 |
| 评审时间 | 2026-12-08 14:51–15:35（Asia/Shanghai） |
| 评审环境 | 本机 `hktdeiMac.local`（无 Docker，Testcontainers 用例本地 skip）；远程 `172.22.1.123` 的 `/data/agentic/ci-testbed/`（`scripts/remote-integration-test.sh`） |
| 依据（优先级从高到低） | spec v1.3 `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md`（892 行）> plan v1.3 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`（P2-T9–T12）> 用户已确认的原型 `docs/prototypes/2026-12-08-fence-three-level-alert-prototype.html` > `AGENTS.md`、`WORKFLOW.md` > 既有评审（design-review、P2-T0–T5、P2-T6） |
| 结论 | **不通过**——存在 2 个已用真实引擎 + 真实生命周期服务复现的 High 缺陷（H1、H2），其中 H2 改变了 LEGACY 牧场的既有行为；修复并补测后复审 |

用语声明：SAFE / APPROACHING / JUST_LEFT / FAR 为规格术语（spec §4.2），非界面文案；文中界面文案均加引号并尽量标注 i18n 键，实现正本为 `Mobile/mobile_app/lib/l10n/app_zh.arb` 与 `smart-livestock-server/src/main/resources/messages_zh.properties`。短文件名对应关系见 §3 开头的文件索引。

## 2. 独立验证记录

全部命令在 HEAD = `b48f747e` 上实际执行。失败项贴原始输出。

| # | 命令 / 方式 | 结果 |
| --- | --- | --- |
| 1 | `git log --oneline b2a1489e..b48f747e`、`git diff b2a1489e..b48f747e --stat`、`git status --porcelain` | 4 个提交；工作区干净 |
| 2 | `./gradlew compileJava compileTestJava --rerun-tasks -q`（smart-livestock-server） | `COMPILE_EXIT=0`，仅“使用了未经检查或不安全的操作”提示 |
| 3 | `./gradlew test --tests ThreeLevelFenceAlertEngineTest --tests FenceAlertLifecycleServiceTest --tests FenceAggregationServiceTest --tests FenceAssociationServiceTest --tests FenceStateMachineTest --tests PushDispatchServiceTest --tests GpsLogEventConsumerTest --tests FenceAlertMessagesTest --tests AlertDtoTest --tests FenceApplicationServiceTest --tests PushPropertiesBindingTest --tests FenceAlertEngineRoutingTest` | `BUILD SUCCESSFUL in 34s`，`TEST_EXIT=0`。`FenceAlertEngineRoutingTest` 不存在（Gradle 未报错，路由用例在 `GpsLogEventConsumerTest` 内）。XML 合计 **124 用例，failures 0，errors 0，skipped 0**：PushDispatchServiceTest 11、PushPropertiesBindingTest 2、FenceApplicationServiceTest 14、AlertDtoTest 5、FenceAggregationServiceTest 16、FenceAlertLifecycleServiceTest 9、ThreeLevelFenceAlertEngineTest 15、FenceAlertMessagesTest 5、FenceStateMachineTest 4、GpsLogEventConsumerTest 36 |
| 4 | `./scripts/precheck-ci.sh`（本机，后台） | Backend：`BUILD SUCCESSFUL in 2m 11s`，本地 `build/test-results` 405 个套件 / 2172 用例 / skipped 10（Testcontainers，本地无 Docker）/ failures 0 / errors 0；Flutter analyze：14 个既有 info，无新增；Flutter 全量测试：`03:23 +1074 ~4: All tests passed!`；末行 `🟢 预检全绿，与 CI 行为一致，可以 push.`，`PRECHECK_EXIT=0` |
| 5 | `flutter analyze`（Mobile/mobile_app） | exit 0；仅既有 info（`save_downloaded_file_web.dart`、`estrus_detail_page.dart`、`app_database_shape_migration_test.dart`），本次改动的 dart 文件无任何告警 |
| 6 | `flutter test test/features/alerts test/features/ranch test/features/fence test/features/pages` | `01:05 +343 ~1: All tests passed!`，`FLUTTER_TEST_EXIT=0` |
| 7 | `./scripts/remote-integration-test.sh --target GpsAlertFlowTest`（rsync 工作区到 123 testbed 后执行） | `BUILD SUCCESSFUL in 7s`，`REMOTE_EXIT=0`；远程 XML 3 个套件（`GpsAlertFlowTest$EdgeCases` 3、`$EndToEndFlow` 7、`$PureDomainFlow` 2）共 **12 用例，skipped 0，failures 0，errors 0**。注意：12 个用例全部走 LEGACY 引擎（见 M7） |
| 8 | `./scripts/remote-integration-test.sh --skip-sync`（CI 等效集：unit 全量 + integration 包外 Testcontainers） | `BUILD SUCCESSFUL in 2m 1s`，`REMOTE_DEFAULT_EXIT=0`；远程 XML 405 个套件 / **2172 用例 / skipped 1 / failures 0 / errors 0** |
| 9 | 引擎探针（真实 `ThreeLevelFenceAlertEngine` + 真实 `FenceAlertLifecycleService` + 内存仓库；直接加载 `build/classes/java/main` 与项目运行时 classpath） | 5 批共 18 个场景，`JAVA_EXIT=0`；关键输出见 §3 各条。探针的内存仓库在 `save` 时补 `createdAt`，与 `AlertJpaEntity` 的 `@PrePersist` 行为一致 |
| 10 | LEGACY 引擎“零改动”核对：`git show b2a1489e:<旧 consumer>` 与 `LegacyFenceAlertEngine.java` 归一化逐行比对 | 旧 consumer 的围栏评估代码（activeFences / insideAny / resolveIfInsideAnyFence / evaluateFences / fencesWithActiveApproach / autoResolveFenceAlerts / autoResolveOppositeTypeAlerts / createAlertIfNeeded / toJson）逐行存在，只新增类壳、`@Override`、`onFix` / `onRebaseline` 包装 |
| 11 | Flutter widget 探针（`flutter test` 运行 `/tmp/far-probe/zone_far_probe_test.dart`， pumping `AlertCard` 读取 3px 状态条颜色与文本） | zone FAR（FENCE_APPROACH/WARNING）与 ESCAPE（FENCE_BREACH/CRITICAL）的状态条同为 `AppColors.danger`，标题同为“已经远离围栏 · <围栏名>” |
| 12 | 提交信息断言反查（≥3 条） | 见下表 |

提交信息断言反查：

| 断言 | 核实方式 | 结论 |
| --- | --- | --- |
| “Alerts carry the signed-distance snapshot as the fifth `message_args` element”（`c569fd5b`） | 代码 `ThreeLevelFenceAlertEngine.java:353-368`；探针输出 `args=["C001","sub-200","28.24","112.8408157442589",30.0]`、`[…,125.0]`、`[…,-25.0]`、`[…,300.0]`；`AlertDtoTest` 5/5 | 成立。第五元素为相对“该告警所属围栏”的有符号距离（栏内为负），保留 1 位小数 |
| “falling back to LEGACY on a missing farm row or unknown mode”（`c569fd5b`） | 代码 `GpsLogEventConsumer.java:268-282`；`GpsLogEventConsumerTest.java:216` 只覆盖“牧场行缺失” | 部分成立。“未知模式字符串 → LEGACY 并 warn”分支只有代码，没有测试 |
| “Serialize the alert message args with ObjectMapper instead of hand-built JSON”（`b48f747e`） | 代码 `ThreeLevelFenceAlertEngine.java:353-368`、`LegacyFenceAlertEngine.java:248-250` | 成立。失败时降级为 `[]` 并 warn |
| “unassigned animal is now evaluated against the zones of the site that contains the fix”（`b48f747e`） | 代码 `ThreeLevelFenceAlertEngine.java:265-275`；探针 S13 | 成立，但带出 M2（离开全部 boundary 后不再评估） |
| “Verified: precheck-ci.sh green … remote-integration-test.sh green on the 123 testbed” | 上表 #4、#7、#8 | 本机与远程均复现绿；但远程 `--target GpsAlertFlowTest` 只证明 LEGACY 链路（M7） |

## 3. 问题清单

文件索引（下文用短名）：

| 短名 | 路径 |
| --- | --- |
| 引擎 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java` |
| 生命周期 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertLifecycleService.java` |
| 门控 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceEvaluationGate.java` |
| 聚合 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAggregationService.java` |
| LEGACY 引擎 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/LegacyFenceAlertEngine.java` |
| consumer | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumer.java` |
| 围栏服务 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java` |
| 信号服务 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/signal/SignalQueryService.java` |
| 推送 | `smart-livestock-server/src/main/java/com/smartlivestock/platform/messaging/push/PushDispatchService.java` |
| 告警仓库查询 | `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/SpringDataAlertRepository.java` |
| 引擎单测 | `smart-livestock-server/src/test/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngineTest.java` |
| 集成测试 | `smart-livestock-server/src/test/java/com/smartlivestock/integration/GpsAlertFlowTest.java` |
| 推送单测 | `smart-livestock-server/src/test/java/com/smartlivestock/platform/messaging/push/PushDispatchServiceTest.java` |

### High

#### H1 区域（zone）的 FAR 告警在同一个 fix 内被聚合清扫自动恢复——`alert.fence.escape` 键冲突

- 定位：引擎 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:324-328`（zone 的 FAR 返回 `KEY_ESCAPE` = `alert.fence.escape`）；同文件 `:52-56`（`AGGREGATE_KEYS` 含 `alert.fence.escape`）；生命周期 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertLifecycleService.java:148-160`（`resolveAggregates` 只按“基础键 ∈ AGGREGATE_KEYS”匹配，不区分围栏）；引擎 `:112-121`（`applyFix` 先 `advanceFence` 建 zone 行，再 `applyAggregate`）、`:194`、`:209-210`、`:231`（三条分支都会调用 `resolveAggregates`）。
- 现象（探针，真实引擎 + 真实生命周期服务）：牲畜在 home boundary（400×400 m）内，离开 `alert_on_exit=true` 的 zone（100×100 m）100 m。
  - fix A `(0,0)→(0,150)`：日志先“Created FAR alert … fence [200] key [alert.fence.escape]”，随即“Resolved alert … fence [200] phase [FAR]”；结果 `ACTIVE=0`，该行 `status=AUTO_RESOLVED resolvedType=AUTO`。
  - fix B `(0,150)→(0,160)`：zone 不再产生任何行，唯一 ACTIVE 的是 boundary 的 APPROACHING（“接近围栏”）。即牲畜已离开 zone 110 m，列表里只有一条“接近安全边界”。
  - 长间隔路径同样命中：13 h 间隔后 `(0,80)→(0,150)`，`alert.fence.escape.rebased` 行被创建后立即清扫，同时此前的 `alert.fence.zoneExit.rebased` 行被 `opposite()` 恢复 → 牲畜在 zone 外 100 m 时 **0 条 ACTIVE 告警**。
  - 推送副作用（见 M4）：fix A 的 `AlertCreatedEvent` 在行被恢复之前已经发出，`PushDispatchService` 在 AFTER_COMMIT 读取时该行已是 `AUTO_RESOLVED`，但 `shouldPush` 不检查状态 → 这条“已远离围栏 sub-200”的 WARNING 会被推送并占用 5 分钟合并窗口，而紧接着创建的 ESCAPE（CRITICAL）被合并掉。
- 根因：zone FAR 与聚合 ESCAPE 共用 `alert.fence.escape` 作为 `message_key`；聚合清扫按基础键匹配且显式覆盖“其他围栏”的行（引擎 `:229-230` 注释“everything else (other scenario, phase, fence or rebased variant) is auto-resolved”）。引擎单测把 `FenceAlertLifecycleService` 整体 mock 掉（引擎单测 `:60`），因此单测看不到这个交互。
- 影响：spec §4.2 第 312 行 S2 与 §4.5.1 第 354 行规定 zone FAR = `FENCE_APPROACH` / WARNING 告警，实际永远不会出现在列表里；对“栏舍区 / 隔离区”这类 `alert_on_exit=true` 的 zone，牲畜离开后只有 home boundary 的聚合告警，在 home site 内部远离 zone 时没有任何告警。属于核心功能缺失，不是边角。
- 建议（任选其一，并补“真实生命周期服务”的用例）：
  1. 给 zone FAR 独立的键（例如 `alert.fence.zoneFar`，同步 `messages*.properties` 与 `.rebased` 变体），并把它排除在 `AGGREGATE_KEYS` 之外；
  2. 或把 `resolveAggregates` 限定为“`fence_id ∈ boundaries` 的行”，zone 行永不参与聚合清扫。
- 置信度：高（机制由代码直读，行为由探针复现 4 次，结果稳定）。

#### H2 T11 失效清扫“一刀切”恢复该围栏全部 ACTIVE 告警，仍然成立的 zone / boundary 告警不会自愈，并且波及 LEGACY 牧场

- 定位：围栏服务 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:175`、`:207`（`updateFence` / `forceUpdateFence` 保存新几何后无条件调用 `autoResolveForFence(id, "GEOMETRY_CHANGED")`，不判断 `farms.alert_mode`）；生命周期 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertLifecycleService.java:227-245`（恢复该围栏所有 ACTIVE 行，注释写“No new rows are created here — the next credible fix re-establishes what still holds”）；引擎 `:123-140`（`from == to` 时状态机返回空决策，不重建）。
- 现象（探针）：
  - S11：zone JUST_LEFT 打开 → 清扫 → 下一帧牲畜仍在 zone 外 30–40 m：`ACTIVE=0`，不再重建。
  - S5（LEGACY 牧场）：单围栏牧场，`FENCE_BREACH` 打开 → 清扫 → 下一帧牲畜仍在围栏外 210 m：`ACTIVE=0`，LEGACY 引擎只在“再次走出”时才建告警。
  - S2：聚合 ESCAPE 会在下一帧以**新行**重建（`applyAggregate` 每帧都跑），新行 = 新告警 id，超过合并窗口后会再次推送。
- 根因：清扫既不判断引擎模式，也不按“当前可信位置”重算哪些告警仍然成立；而三级引擎的“无状态推导”只在 `from → to` 发生变化时动作，清扫后 `from == to` 恒成立。
- 影响：spec §4.9 第 462 行要求“用当前可信位置重算；不再成立的 ACTIVE 告警 AUTO_RESOLVED，不新建”，实现是“全部恢复、多数不重建”。对 LEGACY 牧场，这是既有行为变更（spec §9.3 第 675 行、plan P2-T9 第 217 行均要求 LEGACY 零行为变化）。地图编辑器拖拽顶点保存（`forceUpdateFence`）就会触发。
- 建议：
  1. LEGACY 牧场跳过清扫（或保持旧行为），用 `farms.alert_mode` 显式分支；
  2. THREE_LEVEL 牧场：清扫时对受影响牲畜立即按当前可信位置重算（复用引擎的 `rebaseline(false)` 语义），只恢复“不再成立”的行；或给围栏记录“失效时间”，让引擎对该围栏的下一帧按 `from = 未知` 处理（状态 ≠ SAFE 即重建）；
  3. `deleteFence`（围栏服务 `:232`）未接任何失效处理，plan T11 点名的第三个接线点缺失，一并处理；
  4. 补“真实生命周期服务 + 清扫”的用例（LEGACY 与 THREE_LEVEL 各一条）。
- 置信度：高（LEGACY 引擎与三级引擎均在探针中复现）。

### Medium

#### M1 手动 DISMISS 后同一状态不再重建（zone / boundary），与 spec §4.8 规则 4 不一致，且与聚合告警行为不对称

- 定位：引擎 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:123-140`（`from == to` → 不建）；spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:449`（“DISMISS 不视为永久静默；下一条可信 fix 仍按关联规则重新建告警（保留现有行为）”）。
- 现象（探针）：S3c zone JUST_LEFT 被 DISMISS 后下一帧仍在 zone 外 30–40 m：`ACTIVE=0`；U2 boundary APPROACHING 同理；而聚合 ESCAPE 被_DISMISS 后下一帧立即以新行重建（S3），此后不再累积（S3b：再走 3 帧仍是 2 行、1 条 DISMISSED）。LEGACY 引擎是每帧重建。
- 影响：同一条 fix 里，聚合告警“ dismissal 后立刻回来”、zone / boundary 告警“阶段变化前永久静默”，用户会看到不一致的行为；是否保留现有行为需要产品裁决。
- 建议：二选一并同步 spec 与测试——(a) 按规则 4 实现：`from == to` 且该 (livestock, fence, phase) 最近一条是 DISMISSED 时重建；(b) 把规则 4 改成“仅聚合告警在下一帧重建，zone / boundary 在阶段变化前保持静默”，并明确写入 spec。
- 置信度：高（行为），中（应采用哪种口径属产品决策）。

#### M2 未分配牲畜离开全部 boundary 后，刚离开的 zone 告警既不推进到 FAR 也不恢复

- 定位：引擎 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:265-275`（`zoneSiteId` 取**当前位置**所在 site；当前位置不在任何 boundary 内时 zones 为空集）。
- 现象（探针 S13 / U1）：未分配牲畜从 site 2 的 zone 走出 → 走出 site 2 boundary 100 m（距 zone 250–260 m）：行 = zone 400 `JUST_LEFT ACTIVE` + boundary 300 的 `alert.fence.unassignedOutside` 行；再走一帧仍不变；直到重新进入某个 site 且状态变化才被处理。
- 影响：一条“刚离开围栏”长期挂着，真实状态早已是“已经远离”（本应升级并推送）；评估集合随位置在 site 之间切换时，离开的那个 site 的 zone 行无人负责。
- 建议：评估集合取并集——当前位置所在 site 的 zones ∪ 上一点所在 site 的 zones ∪ 该牲畜 ACTIVE 告警所在的 zone（与 M3 一并处理）；或对“不在评估集合内但仍有 ACTIVE 行”的 zone 按当前位置单独推进阶段。
- 置信度：高。

#### M3 ACTIVE 告警超过 7 天关联窗口后，其围栏退出评估集合，阶段无法再推进

- 定位：引擎 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:290-299`（关联 = 上一点 / 当前点在栏内或 APPROACHING 的围栏 ∪ 近 7 天有 FENCE_* 告警的围栏）；告警仓库查询 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/SpringDataAlertRepository.java:36-39`（`createdAt >= :since`，任意状态）。
- 现象（探针 V1 vs V3）：zone JUST_LEFT 建立后把该行 `createdAt` 置为 8 天前，再走 `(0,80)→(0,160)`：zone 行保持 `JUST_LEFT ACTIVE`，不产生 FAR；对照组（未超窗）同一动作正确推进。
- 影响：现实场景是“离开栏舍区（JUST_LEFT，不推送）→ 项圈离线 8 天 → 恢复时已在 500 m 外”：应升级 FAR 并推送，实际没有任何新告警，旧的“刚离开”永久 ACTIVE，直到人工处理。围栏内活动的牲畜项圈离线一周并不罕见。
- 建议：关联集合加入“该牲畜当前 ACTIVE FENCE_* 告警所在的围栏”（不限 7 天）；7 天窗口只用于已关闭告警（spec §4.8 规则 1 的本意），并同步修订 spec 文字。
- 置信度：高。

#### M4 推送合并跨类型，且已自动恢复的行照推——CRITICAL 推送会被 WARNING 推送挤掉

- 定位：推送 `smart-livestock-server/src/main/java/com/smartlivestock/platform/messaging/push/PushDispatchService.java:157-162`（`shouldPush` 只看 phase，不检查 `status`）、`:174-179`；告警仓库查询 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/SpringDataAlertRepository.java:43-46`（`findRecentlyPushedByLivestockId` 无 type 过滤）。
- 说明：`PushDispatchService` 不在本次提交区间内改动（属 P2-T8b 产物），但在本次核对清单 C（“推送只 JUST_LEFT/FAR、5 分钟合并、payload”）范围内。
- 现象：
  - 探针（`message_args` 批）：同一牲畜 15 分钟内 4 个 `AlertCreatedEvent`：zone JUST_LEFT（推送）→ zone FAR（行已被 H1 清扫，仍推送）→ boundary APPROACHING（不推送）→ ESCAPE CRITICAL（在 5 分钟窗口内，被合并，**不推送**）。
  - 合并查询不限类型：该牲畜 5 分钟内任何推送过的告警（设备离线、体温、LEGACY 的 phase 为空的行）都会抑制新的三级 JUST_LEFT / FAR 推送；反向不成立（合并只作用于三级围栏告警）。
  - 合并只在单 JVM 的单线程 executor 内串行，多实例部署会重复推送（低）。
- 建议：`doDispatch` 跳过非 ACTIVE 行；合并窗口限定为三级围栏告警（`type IN (FENCE_APPROACH, FENCE_BREACH) AND phase IS NOT NULL`）；CRITICAL 不被 WARNING 抑制（或按严重度分级合并）；补“跨类型不合并”“已恢复不推送”“严重度优先”三条单测（推送单测 `:205`、`:213`、`:223`、`:235`、`:246` 未覆盖）。
- 置信度：高（代码直读 + 事件顺序探针），中（真机 APNs 行为未验证）。

#### M5 `SignalQueryService` 的位置兜底未按 `alert_mode` 门控；新增的 `FAR` / `JUST_LEFT` 状态串有 3 个未列入 spec §9.2 的前端消费方

- 定位：信号服务 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/signal/SignalQueryService.java:371-403`（无 phase 告警时 `:403` 仍返回 `outsideAnyFence ? "BREACH" : "NORMAL"`，方法不知道牧场模式）；`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:402-403`、`Mobile/mobile_app/lib/features/livestock/presentation/widgets/livestock_signal_summary.dart:106`、`:116`、`Mobile/mobile_app/lib/features/pages/ranch_page.dart:1145`（只识别 `BREACH` / `APPROACH`）。
- 现象：
  - THREE_LEVEL 下，牲畜在所有围栏外但当前没有 ACTIVE 行（已 DISMISS、被 H2 清扫、仅 `alert_on_exit=false` 的 zone、首帧在外）→ 列表无告警，地图仍是红色脉冲的 `BREACH`；
  - `FAR` / `JUST_LEFT` 牲畜在牧场围栏页、牲畜信号摘要、牧场页按“正常态”显示（落入 default 分支），牧场页 `!= 'BREACH'` 的越界高亮过滤也会漏掉 FAR。
- 影响：spec §9.2 第 659 行“无法推导时仅 LEGACY 有效”未实现；第 664 行只列了 4 个前端文件，漏了 3 个消费方。
- 建议：`fenceStatus` 增加 `alertMode` 入参（THREE_LEVEL 且无 phase 时返回 `NORMAL` 或新增 `UNKNOWN`）；3 个前端消费方补 `FAR` / `JUST_LEFT` 分支；写入 spec §9.2 清单。
- 置信度：高（代码直读；前端三处分支为静态阅读，未做浏览器走查）。

#### M6 前端忽略 severity：zone FAR / UNASSIGNED_OUTSIDE（WARNING）与 ESCAPE（CRITICAL）渲染完全相同

- 定位：`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_card.dart:30-33`（有 phase 时颜色只取 phase，`severity` 被忽略）；`Mobile/mobile_app/lib/features/alerts/presentation/widgets/fence_phase_style.dart:23-27`（FAR 一律 `AppColors.danger`）；spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:356`（“前端必须用 severity + phase 渲染”）。
- 现象（widget 探针）：zone FAR（`FENCE_APPROACH` / WARNING）→ 红色状态条 + 标题“已经远离围栏 · f-z”（`fencePhaseFar`，`Mobile/mobile_app/lib/l10n/app_zh.arb:7557`）+ “已出界 120 米”；ESCAPE（CRITICAL）→ 完全相同的红色与标题；UNASSIGNED_OUTSIDE（`FENCE_BREACH` / WARNING）→ 同样红色。LEGACY 行（phase 为空）仍按 severity 取色，正确。
- 影响：设计评审 N12 指出的“ZONE_EXIT FAR 以 FENCE_BREACH + WARNING 落库、前端按类型渲染成红色”在 spec 里被约束为“必须用 severity + phase”，实现没有做到；今天因 H1 zone FAR 不可见，但 UNASSIGNED_OUTSIDE 已经受影响，H1 修复后 zone FAR 也会红色满屏。
- 建议：颜色 = f(severity, phase)：WARNING 的 FAR 用 `warningStrong`，只有 CRITICAL 用 `danger`；标题区分“聚合告警”与“区域告警”（`alertFenceUnassigned` 等 key 已备好但 0 引用，见 L3）。
- 置信度：高（widget 探针）。

#### M7 T12 未按计划落地：集成测试只做了构造器适配、只跑 LEGACY；引擎单测 mock 了生命周期服务，H1 因此不可见

- 定位：集成测试 `smart-livestock-server/src/test/java/com/smartlivestock/integration/GpsAlertFlowTest.java:41`（区间内 diff 仅为把 `LegacyFenceAlertEngine` + mock `IdentityQueryPort` 接进 consumer，12 个用例全部断言 LEGACY 的 `FENCE_BREACH`）；引擎单测 `smart-livestock-server/src/test/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngineTest.java:60`（`@Mock FenceAlertLifecycleService`）；plan `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:236-240`（要求多 site / 无 boundary / 相邻 / 未分配、flag 切换、告警量对比、P6 未交付降级，全部落在集成测试里）。
- 现象：`remote-integration-test.sh --target GpsAlertFlowTest` 远程 12/12 绿，但没有任何用例经过“consumer → 三级引擎 → 真实生命周期服务 → 数据库唯一索引”这条链路；“引擎边界用例”是 mock 单测（15 条，几何边界覆盖不错），flag 切换、告警量对比、`accuracy/hdop/satellites` 全 NULL 的降级用例均缺失（单测里设备质量恒为 `HIGH`）。
- 影响：作者“T12 完成”的自述与计划不符；H1、H2、M3 这类只有在引擎与生命周期服务（或真库）联动时才出现的问题没有任何测试能拦住。
- 建议：新增 Testcontainers 集成用例（真实 Spring 上下文）至少覆盖：首帧、离开 zone、离开 boundary、>12 h 间隔、几何变更后下一帧、LEGACY 牧场并存；把 `./scripts/remote-integration-test.sh --target <新类>` 写进 P2 出口门禁。
- 置信度：高。

### Low

#### L1 小围栏的 D7 置信未实现

- 定位：引擎 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:390-412`（`confidence()` 不看围栏是否小围栏）；spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:317`、`:420`（小围栏的 JUST_LEFT / FAR 带 LOW / MARGINAL）。
- 建议：`confidence(fence, deviceId)` 在 `SmallFenceEvaluator.evaluateStatic(fence).small()` 时把上限压到 MARGINAL。

#### L2 `.rebased` 告警在前端不可辨识，`message_args` 也未注明“重基线”

- 定位：`Mobile/mobile_app/lib/l10n/app_zh.arb:7577`（`alertFenceRebasedTag` “重基线”，`lib/` 内 0 引用）；`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_card.dart:41`（卡片标题用 phase 标题替换了后端文案，`.rebased` 文案差异被盖掉）；spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:447`（要求 `message_args` 注明）。
- 建议：卡片与详情加“重基线”标签（按 `messageKey.endsWith('.rebased')`），`message_args` 增加第 6 个元素或改用对象。

#### L3 置信依据卡未按 plan T10 展示“当前设备误差 eP95M”；5 个 arb key 0 引用；低置信文案重复

- 定位：`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_detail_sheet.dart:295-351`（`_buildConfidenceBasis` 只有距离、置信、来源三个 chip，`:351` 把 chip 文案“低置信”再显示一遍）；plan `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:229`（要求用 `DeviceQualityDto.eP95M` 标“当前设备误差”）；`Mobile/mobile_app/lib/l10n/app_zh.arb:7575`、`:7577`、`:7579`（`alertFenceLowConfidenceNote` / `alertFenceRebasedTag` / `alertFenceUnassigned`）及 `alertDetailDeviceError` / `alertDetailBand` 在 `lib/` 内均 0 引用。
- 建议：按 plan 接 `DeviceQualityDto`，或从 arb 删除未用 key（AGENTS §4.1 要求资源与界面对齐）。

#### L4 LEGACY → THREE_LEVEL 切换后，回填的旧行与新聚合告警并存

- 定位：引擎 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:52-56`（`AGGREGATE_KEYS` 不含 `alert.fence.breach`）；spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:680`（runbook 步骤 1 只回填 `phase`）。
- 现象（探针 U3）：回填行（phase FAR、key `alert.fence.breach`）+ 新引擎首帧 → 同一事实 2 条 ACTIVE（标题分别为“围栏越界”与“已远离围栏”），直到状态变化才一起恢复。
- 建议：回填 SQL 同时把 boundary 行的 `message_key` 改为对应聚合键，或切换时直接恢复旧行。

#### L5 每个 fix 对每个围栏重复投影

- 定位：引擎 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:308`、`:353-368`（关联 1 次 + `stateAt` 2 次 + `messageArgs` 1 次，各自 `new LocalMetricProjection`）；spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:400`（按 farm 缓存，site / fence 变更失效）。plan 把缓存归到 T9 / T11，未见实现。
- 建议：按 (fenceId, version) 缓存投影后的 polygon；未压测，暂不升级严重度。

#### L6 `deleteFence` 未接失效处理

- 定位：围栏服务 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:232`（只有 `deleteAlerts=true` 时物理删告警，`:241`）；plan `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md:232`（T11 点名的第三个接线点，旧行号 :162 即 `deleteFence`）。
- 建议：删除围栏时对遗留 ACTIVE 行打 `FENCE_DISABLED` 并清空 `fence_id`（仓库已有 `clearFenceReference`）。

#### L7 表单页的小围栏判定与服务端不一致，且对 boundary 也显示提示

- 定位：`Mobile/mobile_app/lib/features/pages/fence_form_page.dart:628-650`（只用 `D ≥ R`，`D` 固定 50；无“负缓冲后面积为 0”的二次判定；`:1328` 的显示条件不区分围栏类型）；服务端 `SmallFenceEvaluator.java:41-52`（含负缓冲判定）。
- 现象（代码推导，未运行）：60×600 m 的狭长围栏 R ≈ 54.5 m，服务端因负缓冲后为空判“小围栏”，表单页判“可用”，两者结论相反。
- 建议：表单页复用同一判定（把 `FenceDto.smallFence` 回填到编辑态），并限定提示只对 `boundary` 之外的类型显示或按类型换文案。

## 4. 与 spec / plan 逐项对照

| 任务 | spec / plan 要求 | 状态 | 说明 |
| --- | --- | --- | --- |
| T9 引擎路由 | plan 第 216 行：`farms.alert_mode` 选择引擎，LEGACY 零改动 | 已实现 | consumer `:268-282`；未知模式分支无测试；LEGACY 引擎代码逐行一致，但 T11 改变了 LEGACY 牧场行为（H2） |
| T9 consumer 重基线 | spec §9.2 第 657 行：`:222` / `:246-251` 由 `onRebaseline` 替代 | 已实现 | consumer `:210-221`；LEGACY 引擎的 `onRebaseline` 保留 `resolveIfInsideAnyFence` |
| T9 取消全局短路 | spec §9.2 第 658 行：`:265-267` 在 THREE_LEVEL 下取消 | 已实现 | 探针 S1：在 boundary 内仍产出 zone 行 |
| T9 门控 | spec §4.8 第 437–452 行：五类帧 | 已实现 | 门控 `:23-50`；时钟回拨帧 SKIP、>12 h LONG_GAP、恢复帧 RECOVERY（探针 S10、S12）；上一轮评审 M3 已修 |
| T9 `signedDistanceM` | plan 第 218 行：`message_args` 第五元素 | 已实现 | 探针输出见 §2 断言反查 |
| T9 `realtimeSignedDistanceM` | plan 第 218 行：`FenceDto` / overview 暴露 | 已实现 | 围栏服务 `:95`、`:117`、`:131`；`?livestockId` 跨牧场返回 null，不泄漏 |
| T10 phase 推导 | spec §9.2 第 659 行：“无法推导时仅 LEGACY 有效” | 偏差 | 位置兜底未按模式门控（M5） |
| T10 #28 验证链路 | spec §9.2 第 660–663 行：sweeper / L3Verdict / Metrics / Pairing | 未实现 | 区间内这些文件无改动，`alertMode` 无引用 |
| T10 前端 4 文件 | spec §9.2 第 664 行、第 666 行：phase + severity + messageKey | 部分 | phase 已接；severity 未用（M6）；`.rebased` 未展示（L2）；另有 3 个消费方未处理（M5） |
| T10 置信依据卡 | plan 第 229 行：用 `DeviceQualityDto.eP95M` 标“当前设备误差” | 未实现 | L3 |
| T11 接线 | plan 第 232 行：`updateFence` / `forceUpdateFence` / `deleteFence` 三处 | 部分 | 前两处已接（围栏服务 `:175`、`:207`），`deleteFence` 未接（L6） |
| T11 语义 | spec §4.9 第 462 行：“重算；不再成立的恢复，不新建” | 偏差 | 实现为全部恢复、多数不重建（H2） |
| T11 四种 `resolved_type` | plan 第 234 行：GEOMETRY_CHANGED / SITE_CHANGED / FENCE_DISABLED / SITE_DISABLED | 部分 | 只有 GEOMETRY_CHANGED 有执行点；其余等 P4-T6（与 plan 一致） |
| T12 集成测试 | plan 第 236–240 行 | 未按计划 | 见 M7 |

## 5. 测试有效性

- 数量：后端定向 124 用例全绿；本机 precheck 后端 2172 用例 0 失败（skip 10 为 Testcontainers）；远程 CI 等效集 2172 用例 0 失败（skip 1）；远程 `--target GpsAlertFlowTest` 12 用例全绿；Flutter 343 用例全绿、analyze 无新增。
- 有效性缺口：
  1. 引擎单测把 `FenceAlertLifecycleService` mock 掉，只断言“调用了 `createIfAbsent`”，引擎与生命周期服务的交互（聚合清扫 vs zone 键、恢复顺序）没有任何测试 → H1 漏网。
  2. 没有“consumer → 三级引擎 → 真实生命周期服务 → 数据库”的集成用例；`GpsAlertFlowTest` 只跑 LEGACY（M7）。
  3. 引擎单测未覆盖：zone FAR、zone `.rebased`、RECOVERY 帧、DISMISS 后行为、小围栏置信、超过 7 天的 episode、几何清扫后的下一帧、场景切换（CROSS_SITE → ESCAPE）。
  4. 推送单测未覆盖：跨类型合并、已恢复行、事件顺序（M4）。
  5. 前端没有 widget 测试覆盖 phase 渲染（本次只加了模型 / 仓库测试）；M5 / M6 靠评审探针才发现。
  6. 真库行为（唯一索引并发冲突、Hibernate flush 顺序、`@TransactionalEventListener` 时序、RocketMQ 重投）本机与远程都未在真库上验证。

## 6. 做得好

- LEGACY 引擎是旧 consumer 代码的逐行搬迁，36 条 consumer 单测不改断言全绿；路由回落（牧场行缺失 / 未知模式 → LEGACY 并 warn）稳健。
- 7 天关联查询按“任意状态”实现（`SpringDataAlertRepository.java:36-39`），R2“DISMISS 不永久静默”的关联部分成立。
- 门控把上一轮评审的 M3（时钟回拨帧）修掉了：`elapsed ≤ 0 → SKIP`，>12 h 才 LONG_GAP。
- `message_args` 用 `ObjectMapper` 序列化且向后兼容（4 元素旧告警解析为 null 距离，`AlertDtoTest` 覆盖）；`FenceDto` 改用 `SmallFenceEvaluator`（上一轮 M2 已修）。
- `?livestockId` 做了牧场归属校验，跨牧场返回 null 而不是泄漏坐标。
- 中英文 arb 19 个新 key 全部成对、带 `@` 元数据，`alertFenceAggSub` 参数签名一致；新增 dart 代码无硬编码中文。
- 聚合服务修掉了 T6 评审的 H1 / M1 / M2 / M4（home 无效 → NONE、按面积 → |s| → siteId 决胜、`targetSiteId` 供未分配牲畜取 zone）。
- 远程 `--target` 分支已清空 `excludeIntegrationTests`（`scripts/remote-integration-test.sh:52`），P1 评审的 P-R1 已落实。

## 7. 结论

**不通过。** 合并前必做：

1. 修 H1：zone FAR 独立键或聚合清扫限定 boundary（补真实生命周期服务的用例）。
2. 修 H2：失效清扫按 `alert_mode` 分支，THREE_LEVEL 下按当前位置重算“仍然成立”的告警；补 `deleteFence` 接线。
3. 修 M3（关联集合纳入 ACTIVE 告警所在围栏）与 M4（已恢复行不推送、合并限三级围栏告警、CRITICAL 不被抑制）。
4. 修 M5 / M6（`fenceStatus` 按模式门控、3 个前端消费方、severity 参与渲染）。
5. 按 M7 补集成用例，并把远程 `--target` 纳入 P2 出口门禁。

M1、M2 需要产品 / spec 裁决后实现；L1–L7 可随修复顺带处理或登记为后续工单。不建议在 H1、H2 修复前合并或继续 P3。

## 8. 无法验证的断言

- 作者“precheck-ci.sh green”：后端、Flutter analyze、Flutter 全量测试（`+1074 ~4`）均已在本机复现（§2 #4）。
- 真库与真 MQ 行为（唯一索引并发冲突后的重投、Hibernate 自动 flush 顺序、`AFTER_COMMIT` 推送时序）只在内存仓库探针中模拟，未在 Testcontainers / 真环境验证。
- 多实例部署下的推送合并（单 JVM 单线程 executor）未验证。
- 原型保真与浏览器端到端走查未做（本次只做了 widget 探针）。
- L7 的 60×600 m 结论为代码推导，未运行；性能（每 fix 投影次数）未压测。
- 作者在 T10 中“verify_claims 通过”的自述无法复核（提交中没有报告）。

---

# 增量复审：提交 2a71814c（2026-12-08 16:55–17:25，第四轮）

> 同一评审员、同一只读纪律：未修改任何仓库文件（探针源码在 `/tmp/t912-probe/`、`/tmp/t912-inc/`）。范围按作者建议限定为“该提交本身 + H1/H2/M1–M6 回归”，L 级问题只做抽查。原 H/M/L 编号保持不变，新问题用 N 编号。行号均为 HEAD = `2a71814c` 上的实际行号。

## 9. 增量元数据

| 项 | 值 |
| --- | --- |
| 评审对象 | 提交 `2a71814c` `fix(ranch): close the P2 T9–T12 review findings`（父提交 `b48f747e`；40 个文件，+1370/−167；作者 aime4eve，2026-12-08 16:53） |
| 工作区 | 同上 worktree，HEAD = `2a71814c`，评审开始时 `git status --porcelain` 为空 |
| 评审时间 | 2026-12-08 16:55–17:25（Asia/Shanghai） |
| 评审环境 | 本机 `hktdeiMac.local`；远程 `172.22.1.123` testbed（`scripts/remote-integration-test.sh`） |
| 结论 | **不通过（增量）**——H1 已修复并有真实生命周期测试，M2/M3/M4/M5/M6 已落实；但 M1 的修法在一个未覆盖的交叉场景引入 1 个新的 High（N1），H2 的修法对区域 FAR 行仍然失效（N2），另有 1 个被本提交扩大的存量前端缺陷（N3）。三处都是小改动，修复后只需复审这三点。 |

## 10. 增量验证记录

| # | 命令 | 结果 |
| --- | --- | --- |
| 1 | `git log --oneline -3`、`git show --stat 2a71814c`、`git status --porcelain` | 仅 1 个新提交；开始时工作区干净，结束时只有本文是未提交修改 |
| 2 | `./gradlew compileJava compileTestJava --rerun-tasks -q` | `COMPILE_EXIT=0` |
| 3 | `./gradlew test --tests` 本提交涉及的 15 个测试类（引擎、引擎+生命周期、生命周期、失效服务、聚合、关联、状态机、推送 ×2、消费者、文案、AlertDto、FenceApplicationService、SignalQueryService、FenceVersion） | `BUILD SUCCESSFUL in 1m 8s`，`TEST_EXIT=0`；XML 合计 151 条，failures 0 / errors 0 / skipped 0 |
| 4 | Java 探针 `T912IncProbe`（真实引擎 + 真实 `FenceAlertLifecycleService` + 真实 `FenceAlertInvalidationService`，内存仓库按新 JPQL 语义实现） | 11 个场景全部按预期复现，`JAVA_EXIT=0`，日志 `/tmp/t912-inc/probe.log` |
| 5 | `flutter analyze` | 14 条 info，`ANALYZE_EXIT=1`（info 致命），**没有一条落在本提交改动的文件里**（存量：`api_client.dart:63`、`save_downloaded_file_web.dart`、`estrus_detail_page.dart` 等） |
| 6 | `flutter test test/features/alerts test/features/ranch test/features/fence test/features/pages` | `01:07 +350 ~1: All tests passed!` |
| 7 | Dart 探针（`/tmp/t912-inc/dartprobe/copywith_probe_test.dart`） | `COPYWITH_PROBE before: phase=FAR isRebased=true distance=120.0 | after copyWith(read:true): phase=null isRebased=false distance=null read=true` |
| 8 | `./scripts/precheck-ci.sh`（17:10–17:17） | 后端全量 `BUILD SUCCESSFUL in 1m 52s`（本机 XML 407 suites / 2189 tests / failures 0 / errors 0 / skipped 10）；Flutter analyze（info 不致命）；Flutter 全量 `02:33 +1081 ~4: All tests passed!`；“🟢 预检全绿”；`PRECHECK_EXIT=0` |
| 9 | `./scripts/remote-integration-test.sh`（17:12，rsync 本工作区到 123 testbed） | `BUILD SUCCESSFUL in 1m 55s`，“🟢 远程测试全绿”，`REMOTE_DEFAULT_EXIT=0`（其 XML 随即被第 10 项覆盖，计数不可得） |
| 10 | `./scripts/remote-integration-test.sh --target GpsAlertFlowTest --skip-sync` | `BUILD SUCCESSFUL in 4s`，`REMOTE_TARGET_EXIT=0`；远程 XML 3 suites / 12 tests / failures 0 / errors 0 / skipped 0（仍全部是 LEGACY 用例） |
| 11 | `python3 -I tools/verify_claims.py <本文>` | 32 PASS / 54 FAIL；`file:line` 与 `/api/v1` 两类 0 FAIL；FAIL 全部是反引号内的类名 / 方法名 / 字段名 / 已删除的 arb 键被启发式当成 i18n 键（误报）；本文不含“”界面全值断言 |

## 11. 提交自述反向核对

| 提交信息中的自述 | 独立核实 | 结论 |
| --- | --- | --- |
| H1 “聚合清扫只触及挂在 boundary 上的行，区域的 FAR 行得以保留” | `FenceAlertLifecycleService.java:149-160`；探针 S1、S12；`ThreeLevelFenceAlertEngineLifecycleTest.java:135` | ✅ 属实 |
| H2 “失效按 THREE_LEVEL 门控” | `FenceApplicationService.java:122-126`、`:184-185`、`:218-219`；`FenceApplicationServiceTest.java:293` | ✅ 属实 |
| H2 “只恢复新几何下确实失效的行” | 区域 JUST_LEFT / APPROACHING 行按当前位置保留（探针 S2 前半段，`FenceAlertInvalidationServiceTest.java:66`、`:78`）；**区域 FAR 行必被恢复**（探针 S2 后半段） | ⚠️ 对区域 FAR 行不属实（N2） |
| M1 “DISMISSED 行在下一条可信 fix 重建” | 区域与 boundary 的 APPROACHING 成立（探针 S1c、S3）；boundary 的 JUST_LEFT / FAR 生成幽灵行（探针 S1、S1b） | ⚠️ 部分属实（N1） |
| M2、M3 | 探针 S4、S5 | ✅ 属实 |
| M4 | `PushDispatchServiceTest.java:254`、`:263`、`:275` | ✅ 属实（查询层过滤见 N9） |
| M5 | 探针 S7（后端门控）；3 个前端消费方为代码阅读 | ✅ 属实（无测试） |
| M6 | `fence_phase_style.dart:25-45`、`fence_phase_style_test.dart:8-12` | ✅ 属实 |
| “新增引擎 + 真实生命周期集成测试” | `ThreeLevelFenceAlertEngineLifecycleTest.java:73` 用真实生命周期服务 + 内存仓库 | ✅ 属实，但属单测级，不是 Testcontainers |
| “precheck-ci.sh green（后端全量 + 1081 Flutter）” | 第 10 节 #8，数字一致 | ✅ 属实 |
| “remote-integration-test.sh green” | 第 10 节 #9、#10 | ✅ 属实 |

## 12. 增量问题清单

### High

#### N1 手动 DISMISS 边界上的聚合告警后，下一条 fix 会生成一条挂在 boundary 上的幽灵 `alert.fence.boundaryApproach` 行

- 现象：牲畜离开 home boundary 后，boundary 行的 phase 是 JUST_LEFT 或 FAR，行本身是聚合告警（键为 `alert.fence.escape` 等，挂在 home boundary 的 `fence_id` 上）。用户手动 DISMISS 它。下一条同状态 fix 里，`ThreeLevelFenceAlertEngine.java:129-132` 的条件成立（`from == to`、`to != SAFE`、boundary 的 `toCreate` 为空），`recreateIfDismissed`（`:136-148`）在（牲畜, boundary, phase）的历史里取到的“最新一行”正是刚被 DISMISS 的聚合行，于是用 `messageKey(fence, phase)` = `alert.fence.boundaryApproach`、`FENCE_APPROACH`、`WARNING` 新建一行（`:144-147`）；紧接着 `applyAggregate` 又新建一条真正的 ESCAPE 行。
- 证据：探针 S1（FAR）与 S1b（JUST_LEFT）——日志 `Created FENCE_APPROACH alert … fence [100] phase [FAR] key [alert.fence.boundaryApproach]`，同一条 fix 内 ESCAPE 也被重建，boundary 上 ACTIVE 行数 = 2；之后不再累积；回到栏内才一起被恢复。
- 影响：(a) 告警列表多出一张“已经远离围栏 · <boundary>”或“刚离开围栏 · <boundary>”的琥珀色卡片（`fence_phase_style.dart:29`），聚合清扫不认 `boundaryApproach` 键（`FenceAlertKeys.java:22-26`），它会一直留到 boundary 状态变化；(b) 幽灵行是 ACTIVE 且 phase = FAR，能通过 `PushDispatchService.java:163` 的 `shouldPush`，推送正文按 `alert.fence.boundaryApproach` 本地化成“接近围栏”——而牲畜实际在栏外；随后新建的 ESCAPE（CRITICAL）不会被 WARNING 推送合并（`:190-194`），一次离开推两条；(c) 围栏状态卡把同一头牲畜计成两行。
- 根因：`recreateIfDismissed` 没有“boundary 只重建 APPROACHING”的守卫，与主路径不对称（状态机对 boundary 会过滤掉非 APPROACHING 的新建，`FenceStateMachine.java:38-42`）；聚合行本就由 `applyAggregate` 负责重建，不需要在这里再建。
- 建议：在 `:144` 的判定之前加 `if (isBoundary(fence) && phase != FenceState.APPROACHING) return;`；补一条引擎 + 真实生命周期用例（DISMISS ESCAPE 后下一条 fix：恰 1 行、键仍是聚合键）。
- 置信度：高（真实引擎 + 真实生命周期服务复现，FAR / JUST_LEFT 两种）。

### Medium

#### N2 编辑区域几何时，区域 FAR 行必定被当作聚合行恢复，且之后不再重建（H2 在区域 FAR 行上原样存在）

- 现象：区域 FAR 行的键是 `alert.fence.escape`（`ThreeLevelFenceAlertEngine.java:386`）。`FenceAlertInvalidationService.java:69-71` 只按 message key 判断是否聚合行（`FenceAlertKeys.java:41-43`），所以修改该区域的几何或缓冲距离时，这行一律以 `GEOMETRY_CHANGED` 恢复。
- 证据：探针 S2——区域 JUST_LEFT 行编辑后保留（`resolved=0`）；推进到 FAR 后再编辑，`resolved=1`；之后的 fix 不再重建（同状态且状态是 AUTO_RESOLVED 而非 DISMISSED）。结果是牲畜在区域外 60 m 却没有任何 ACTIVE 告警，直到重新进入再离开。
- 影响：H2 的核心风险（仍然成立的告警丢失）在区域 FAR 行上没有修掉；这是原 H1 键冲突的第三个受影响点。
- 建议：聚合判定同时要求围栏类型为 boundary（把 `boundaryIds` 或 `fence.getFenceType()` 传入失效服务）——`AGGREGATE` 的注释“only boundary fences carry them”正是这个前提，但代码没有强制。给区域 FAR 单独键更彻底，但涉及 spec/文案口径，先打补丁即可。
- 置信度：高。

#### N3 `RanchAlertData.copyWith` 不透传三级字段：牧场页标记已读后，卡片立刻退回 legacy 渲染

- 现象：`ranch_models.dart:462-484` 的 `copyWith` 只传 `read / distance / direction / resolvedType / resolvedAt`，不传 `phase / alertConfidence / qualitySource / signedDistanceM / messageKey`；牧场页标记已读（`ranch_controller.dart:58-70`，`:63`）后，该行直到下一次刷新都按类型渲染。
- 证据：第 10 节 #7 的探针输出。
- 影响：已读后标题从“已经远离围栏 · X”变回类型文案，距离消失，`isRebased` 变 false、重基线标签消失（`ranch/alert_card.dart:114`）。前四个字段自 T10（`e1c80568`）起就缺失——这是我在上一轮评审漏掉的；本提交新增 `messageKey` 时没有一并修复，缺口扩大。
- 建议：`copyWith` 透传 5 个字段；`ranch_models_test.dart` 补一条断言。
- 置信度：高。

### Low

#### N4 每个 fix 加载（牲畜, 围栏）的全部告警历史

`recreateIfDismissed`（`ThreeLevelFenceAlertEngine.java:137-139`）通过 `findByLivestockIdAndFenceId`（`SpringDataAlertRepository.java:53`）取全量历史再在内存里取最新一行；同状态是该引擎最常见的分支，每个关联围栏每条 fix 都执行一次，历史越多越慢（dev 库已 AUTO_RESOLVED 约 2900 行）。建议改成“最新一行”查询，或只查 DISMISSED。

#### N5 几何变更对 boundary 上的聚合行一律“恢复 + 下一 fix 新建”

`FenceAlertInvalidationService.java:25-26` 的类注释明确这是有意取舍。后果是时间线多出一对“已恢复 / 新建”，合并窗口（默认 5 分钟）后会再次推送。spec §4.9 的口径是只恢复不再成立的行；建议用 `FenceAggregationService` 按当前位置重算场景，仍成立的保留。

#### N6 arb 残留 4 组孤儿 `@` 元数据

本提交删除了 `alertFenceLowConfidenceNote`、`alertFenceUnassigned`、`alertDetailDeviceError`、`alertDetailBand` 的值，但保留了元数据（`app_zh.arb:7575`、`:7578`、`:7583`、`:7584`；`app_en.arb:7446`、`:7449`、`:7454`、`:7455`）。gen-l10n 目前容忍，属于死数据，建议一并删除。

#### N7 `fenceStatus` 的 THREE_LEVEL 门控没有测试，且位置偏后

`SignalQueryService.java:419-423` 的门控放在 legacy 类型判断之后：THREE_LEVEL 牧场若残留 phase 为空的旧行，仍返回 BREACH / APPROACH（探针 S7 第 3 段）。按 §9.3 runbook 先回填 phase 可以规避，但 `SignalQueryServiceTest` 只改了构造器，门控本身零覆盖；建议门控前移并补 3 条用例（无行 / 有旧行 / 有 phase 行）。

#### N8 牧场页“场外”口径随 M5 扩大

`ranch_page.dart:1146-1148` 把 JUST_LEFT 并入“场外”，`signalOutsideFenceCount`（`:251`）与“场外”面板随之包含仍在预警带内的牲畜；面板里的行对 FAR 仍是琥珀色圆点（`:1346`），与地图的红色脉冲不一致。需要用户确认“场外”是否包含刚离开；若包含，圆点颜色应随 severity。

#### N9 测试缺口

以下交叉场景仍无用例：boundary 的 JUST_LEFT / FAR 被 DISMISS 后的重建（N1）、区域 FAR 行与失效服务（N2）、`forceUpdateFence` 与 `deleteFence` 的接线、`fenceStatus` 门控、3 个前端 `fenceStatus` 消费方。`findRecentlyPushedByLivestockId` 的 JPQL 类型 / phase 过滤只有 mock 层验证；远程跑的是 schema / 装配集，不覆盖该查询语义。

## 13. H1/H2/M1–M6 回归对照

| 编号 | 作者修法 | 独立证据 | 结论 |
| --- | --- | --- | --- |
| H1 | `resolveAggregates` 增加 `boundaryFenceIds`，只清扫挂在 boundary 上的行 | 探针 S1、S12；`ThreeLevelFenceAlertEngineLifecycleTest.java:135` | ✅ 已修复 |
| H2 | 失效处理按 `farms.alert_mode` 门控；按当前位置判断是否保留；`deleteFence` 接线 | LEGACY 隔离 `FenceApplicationServiceTest.java:293`；按位置保留 探针 S2 前半段；`deleteFence` 探针 S10 | ⚠️ 部分：区域 FAR 行必被恢复（N2） |
| M1 | 同状态且无新建时，若最新一行是 DISMISSED 则重建 | 区域 / APPROACHING：探针 S1c、S3；`ThreeLevelFenceAlertEngineLifecycleTest.java:154` | ⚠️ 部分：boundary 的 JUST_LEFT / FAR 生成幽灵行（N1） |
| M2 | 区域集合 = 当前 site ∪ previous 所在 site ∪ 有 ACTIVE 告警的 site | 探针 S4 | ✅ 已修复 |
| M3 | 关联集合 = 7 天内任意状态 ∪ 全部 ACTIVE | 探针 S5 | ✅ 已修复 |
| M4 | 非 ACTIVE 行不推；合并窗口只看三级围栏行；WARNING 不吞 CRITICAL | `PushDispatchServiceTest.java:254`、`:263`、`:275` | ✅ 已修复（查询过滤未在真库验证，N9） |
| M5 | 位置兜底仅 LEGACY 生效；3 个前端消费方识别 FAR / JUST_LEFT | 探针 S7；`livestock_signal_summary.dart:106`、`:116-117`；`ranch_fence_tab.dart:403-404`；`ranch_page.dart:1146-1148` | ✅ 已修复（无测试，N7 / N8） |
| M6 | FAR 按 severity 取色 | `fence_phase_style.dart:25-45`；`fence_phase_style_test.dart:8-12` | ✅ 已修复 |
| L1 | 小围栏 OK → MARGINAL | 引擎单测（40×40 用例期望改为 MARGINAL） | ✅ |
| L2 | `AlertDto.messageKey` + 列表 / 牧场卡片重基线标签 | `AlertDtoTest`；`features/alerts/presentation/widgets/alert_card.dart`（`if (alert.isRebased)` 分支）；`features/ranch/presentation/widgets/alert_card.dart:114` | ⚠️ 部分：标记已读后字段丢失（N3） |
| L3 | 删除 4 个 0 引用 key | arb diff | ⚠️ 部分：“当前设备误差 eP95M”仍未展示 |
| L6 | `deleteFence`（保留历史）接线 | 探针 S10 | ✅（无用例） |
| M7、L4、L5、L7 | 未处理 | — | ⏸ 作者建议另开工单；M7（T12 集成测试仍只跑 LEGACY）不建议推迟到 P3 之后 |

## 14. 做得好

- 新增 `ThreeLevelFenceAlertEngineLifecycleTest`，用真实生命周期服务覆盖 H1 / M1——这是这一轮最有价值的测试资产，正是它让 H1 的修复可被独立验证。
- 失效处理按牧场模式门控，LEGACY 牧场的行为回到 #78 之前，不再被三级逻辑波及。
- 推送三条规则（非 ACTIVE 不推、WARNING 不吞 CRITICAL、合并限定三级围栏行）都有单测；颜色按 severity 区分并配了测试。
- 查询过滤把推送合并限定在三级围栏行，语义清楚，便于后续加索引。
- 提交信息逐条对应评审编号，可核对；只有 H2、M1 两处表述比实际乐观。

## 15. 增量结论

**不通过（增量）。** 合并前必做：N1（一行守卫）、N2（聚合判定加围栏类型）、N3（`copyWith` 透传）。三者修完只需复审这三点。M7 与 L3 的 eP95M 部分建议不要推迟到 P3 之后；L4 / L5 / L7 可按作者建议开后续工单。

## 16. 增量：无法验证的断言

- `findRecentlyPushedByLivestockId` 等三条 JPQL 在真库的语义（远程跑的是 schema / 装配集）。
- 推送端到端（无 APNs 凭据，只有单测与代码推演）。
- N1 / N2 在真库 + 唯一索引下的行为：探针为内存仓库，按新 JPQL 语义手工实现。
- 性能（每 fix 查询次数、历史加载）未压测。
