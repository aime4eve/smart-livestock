# 围栏三级预警 plan 评审意见

| 项 | 值 |
| --- | --- |
| 评审对象 | `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`（410 行，对应 spec v1.2） |
| 评审方式 | 独立只读评审：逐 Task 对照 spec v1.2 与仓库现状（`smart-livestock-server/build.gradle`、CI 工作流、现有消费者/服务、Flyway 目录），不采信 plan 自述 |
| 结论 | **修订后通过**：Task 拆分与验证意识整体不错，但有 3 个 high（迁移回填会被 NOT NULL 约束打断；新增集成测试落在默认被排除的 `integration/**` 包；§4.9 失效事件无人承接）和 7 个 medium 必须在提请用户批准编码前修订。**本评审不授权编码**；spec 残留 R1（无 boundary 牧场告警风暴）需同步补一段。 |
| 关联 | spec 评审：`docs/superpowers/specs/2026-12-07-fence-three-level-alert-design-review.md`（第三轮复核 R1–R12） |
| 用语声明 | 本文引号内均为**规格/计划用语或代码标识，非界面文案**。 |

## 1. High

### P-H1 迁移回填覆盖不全，P1-T4 的 `CHECK (site_id IS NOT NULL)` 会在第一条 NULL 上中断迁移

- **现象**：P1-T3 只为 *active* boundary 建 site（:99），其余情况没有确定性兜底：
  - `status='DISABLED'` 的围栏行同样要过 P1-T4 :112 的 CHECK，但没有分配规则；
  - 有 boundary 的 farm 里，落在所有 boundary 之外的 sub 围栏：spec :614 写“无包含 boundary → 默认 site”，但这种 farm 根本没有默认 site（只有无 boundary 的 farm 才建，:615）；
  - 同名 boundary（不同 farm 内允许，同 farm 内 `fences` 无名称唯一约束）→ 直接拿 boundary.name 当 site 名会撞 spec :109 的 `uq_sites_farm_name`；
  - 无 boundary farm 的牲畜：spec :616“不在任何 site 内 → 留空”，P1-T3 :103 原样照搬 → 这些 farm 全部牲畜 `site_id` 为 NULL，切 THREE_LEVEL 后每条 fix 触发 UNASSIGNED_OUTSIDE（spec 复核 R1）。
- **后果**：Flyway 在 P1-T4 失败 → 服务起不来（86/223 升级中断）；或牲畜全部未归属 → dev/test 切换当天告警风暴。
- **要求**：
  1. P1-T3 增加“每个 farm 一个兜底 site（名称取 farm 名，撞名时加后缀）”，所有 `fences` 行不论 status 都归入（含 boundary → 自身 site，sub → 包含它的最小 boundary 的 site → 兜底 site）；
  2. 无 boundary farm 的牲畜直接归默认 site（同步修 spec :616）；
  3. P1-T7 增加 fixture：DISABLED 围栏、无包含的 sub、同名 boundary、无 boundary farm 的牲畜；
  4. 删除 :105 验证里的“（或记录例外）”——有 NOT NULL CHECK 就没有例外。

### P-H2 新增集成测试落在默认被排除的包里，阶段出口门禁不会跑到它们

- **证据**：`smart-livestock-server/build.gradle:124-126` 在 `excludeIntegrationTests` 属性下排除 `com/smartlivestock/integration/**`；`scripts/precheck-ci.sh:40` 与 `scripts/remote-integration-test.sh:18-21` 默认传 `-PexcludeIntegrationTests=true`。只有 GitHub CI 的 `./gradlew test`（`.github/workflows/backend-ci.yml:50-51`）会在 push 之后跑它们。
- **影响**：P1-T7 `FenceSiteMigrationIT` 和 P3-T10 更新的 `GpsAlertFlowTest` 都放在 `integration/` 下 → plan 的 P1/P3 出口门禁（§0.3 命令）不会执行，第一次真正运行是在 push 后的 CI。
- **要求**：二选一。(a) 新 IT 放在 `integration/**` 之外（仓库先例：`ContactAnalysisServiceIntegrationTest`）；(b) P1/P3 出口门禁显式加 `./scripts/remote-integration-test.sh --target <TestClass>`。顺带把 `remote-integration-test.sh:18-21` 注释“与 backend-ci.yml 逐字一致”改掉，它已经不一致。

### P-H3 spec §4.9 的失效事件没有任务承接

- spec :446-458 要求几何/D 变更、围栏停用/启用、归属变更时恢复 ACTIVE 告警（`resolved_type` = GEOMETRY_CHANGED / SITE_CHANGED / FENCE_DISABLED）并重基线；plan 里只有 P2-T5 :173 一句“触发重基线（P3 集成）”。
- 挂载点已存在于 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:92`（updateFence）、`:125`（forceUpdateFence）、`:162`（deleteFence），但 P2-T4 没有改它们，P3 也没有任务。
- **要求**：新增 P3-T11“失效事件”：在上述三处 + 归属变更处调用生命周期服务；补单测（几何变更后 ACTIVE 告警被 AUTO_RESOLVED 且 `resolved_type` 正确）；P2-T4/P2-T5 的验证步骤加“P3-T11 完成后回填联调”。

## 2. Medium

### P-M1 实体任务缺口

P1-T6（:125-131）没有列 `Farm.alertMode`（P3-T8 :250 读它）、`Alert.phase / confidence / qualitySource`（P3-T7 写它们），spec §8.3 的 DTO 增量（`AlertDto{phase,…}`、`FenceDto{siteId,…}`、`LivestockDto{siteId,…}`、`DeviceQualityDto`）也没有任何 Task。→ P1-T6 补 a/b/c 三项，DTO 映射放 P2-T7 或独立 Task。

### P-M2 消费者改造范围写少了

spec :624-625 要求 THREE_LEVEL 下用 `onRebaseline` 替换重基线路径上的第二次短路：`GpsLogEventConsumer.java:213-225`（`:222 resolveIfInsideAnyFence`）与 `:246-251`。P3-T8 只写“注入引擎”，P3-T9 只列 `SignalQueryService`/sweeper/前端。→ P3-T8 验证步骤明确列出这三处，并写明“LEGACY 路径现有测试零改动全部通过”（与 spec 复核 R4 配套：旧测试 `shouldNotDetectApproachWhenInsideFence` 不改）。

### P-M3 推送与后端 i18n 在 P3 之前必须有策略

- `PushDispatchService.java:72-87` 对每条 `AlertCreatedEvent` 推送一次，无去重，payload 只带 type/severity。phase 模型下一次出栏 = APPROACHING + JUST_LEFT + FAR 三条推送，再加 `.rebased` 与场景切换。
- P3 没有任何 i18n Task：`alert.fence.siteTransfer / crossSite / escape / zoneExit`、`fence.phase.*`、`.rebased` 等后端 key 要先进 `messages_zh/en.properties`，否则 `AlertMessageLocalizer` 在 P3 部署 dev 时就返回 key。P2-T10 只覆盖 §10.5 前端 key。
- **要求**：P3 增加“后端 i18n + 推送策略”Task（只推 JUST_LEFT/FAR、N 分钟内同牲畜合并、payload 带 phase/messageKey），排在 P3-T8 之前。

### P-M4 置信度接线顺序倒置

P3 引擎要写 `alerts.confidence / quality_source`，但 `DeviceQualityProvider` 在 P4-T1/T2 才出现。→ 把 P4-T1（接口）+ P4-T2（默认实现 30m / DEFAULT）前移到 P3-T8 之前并从第一天注入；P4-T5 写明“修改引擎与生命周期服务的取数”，而不是新接线。

### P-M5 鉴权后补、审计无载体、批量分配与 spec 冲突

- P2-T1–T5 先建端点，P2-T6 事后补鉴权 → 应先做“加载资源 → farm → 校验”的公共方法 + 角色矩阵，后续每个端点 Task 都用它。
- P2-T1 :152“写审计日志”：仓库没有通用审计设施（grep `audit` 只命中 commerce 配置、tile、导出等无关处）。要么新建 `audit_log` 表（扩大范围，需用户确认），要么明确为结构化应用日志。
- P2-T5 :172 批量分配“可选”，spec §5.1 是必选 → 对齐为必做。

### P-M6 阶段顺序把 #78 的修复排在 11 个 UI Task 之后

P2（场区管理 UI/CRUD）夹在 P1 与 P3 之间。dev/test 全部无 boundary，只需要 zone 三级 + flag 就能验收 #78；P3 依赖 P2 的仅是 site 归属，而迁移回填已经提供。→ 建议 P1 → P3 → P4 → P2 → P5 → P6。另外一条分支跨 6 个阶段不合适 → 每阶段一个 PR，P1 先合并（`smart-livestock-server/src/main/resources/application.yml:28` 已是 `out-of-order: true`，晚到的版本号不冲突）。

### P-M7 存量数据迁移验证不可执行

P1-T3 :105 写“dev 快照 + 全新库各跑一次”，但本机无 Docker，`remote-integration-test.sh` 没有快照恢复模式（只有 `--with-journey / --target / --skip-sync`）。→ 定义为：`pg_dump` dev → 在 123 的 Testcontainers 库恢复 → 跑 Flyway → 断言各类计数（lessons-learned #20：只在存量库跑过 ≠ 通过）。同时 P1-T3 是仓库第一个 Java 迁移（`db/migration` 下目前 0 个 `.java`；`smart-livestock-server/build.gradle:76-77` 为 flyway-core + postgresql），要验证：类被 `classpath:db/migration` 扫到、在发布镜像里同样生效、JTS 投影在 Flyway 事务内的启动耗时（86/223 的 `gps_logs` 体量）。

## 3. Low

- **P-L1** §2 :67“每项 ≤30 分钟”与 P1-T6（5 个实体）、P2-T7、P3-T8/T9 不符；P4-T2b :283“可与 P1 并行”违反 AGENTS §3 执行准则 1（子智能体串行）。重切或删掉这句承诺。
- **P-L2** P3-T1 应把 `FenceValidationReadinessChecker.java:320` 的私有 `Projection` 抽成共享 `LocalMetricProjection`，两处共用而不是复制；NIX-412“渲染的带 ≡ 触发的带”（`buffer_polygon` 仍是 SRID 4326 度）的回归没有 Task。
- **P-L3** i18n 作为 P2-T10 收尾不符合 AGENTS §4.1（每个 Task 自带 key）；P5-T6“反馈 → E 调整（初版）”没有规则与验收；P2-T0 把 HTML 原型设为“可选”，AGENTS feature 流程第 1 步对新增页面是必做 → 在 P2 开始前定下来（含 Task 0 视觉保真准备）。
- **P-L4** §0.1 :17-23 声明“用户已同意”Flyway / 鉴权 / N19 默认 `0.15g` / P4-T2b vendoring——本会话无法核实。AGENTS §0/§3 要求编码前明确确认，请在批准编码时一并逐项确认并记录。

## 4. 做得好

- 每个 Task 都带验证步骤，P1-T3/P1-T7 明确“全新库 + 存量快照”的意图，P3-T10 有告警量对比，P4 有 `calibrations.json` vendoring 的判断。
- `fence.alert.mode` 不在 Flyway 里全局映射，交给 runbook（spec :645-651）。
- P3-T7/P3-T9 把前端消费点列出来了，与 spec §9.2 :631 对齐。

## 5. 结论与后续

1. 修订 plan：关闭 P-H1～P-H3、P-M1～P-M4（P-M5～P-M7 可在批准时一并裁决）；同步 spec 补 R1 那一段。
2. 修订后由用户逐项确认 §0.1 的四项前置同意（Flyway 迁移、鉴权、默认阈值、vendoring），再批准编码。
3. 不写代码。

## 6. 机械门禁报告

`python3 -I tools/verify_claims.py` 对本文：4 PASS / 7 FAIL。PASS = 工具能解析的全部 `file:line` 载体（`FenceValidationReadinessChecker.java:320`、`FenceApplicationService.java:92/:125/:162`、`application.yml:28`——后者按文件名匹配到了 business-platform 下的同名文件，属工具的基名歧义，实际路径已核为 `smart-livestock-server/src/main/resources/application.yml:28`）。工具不解析 `build.gradle` / `.yml` 工作流 / `scripts/*.sh` 的行号，文中 `smart-livestock-server/build.gradle:76-77`、`:124-126`、`.github/workflows/backend-ci.yml:50-51`、`scripts/precheck-ci.sh:40`、`scripts/remote-integration-test.sh:18-21` 均为人工核对。FAIL 7 条全部是反引号内代码标识被启发式当作 i18n 键（`Farm.alertMode`、`build.gradle`、`calibrations.json`、`excludeIntegrationTests`、`fence.alert.mode`、`onRebaseline`、`shouldNotDetectApproachWhenInsideFence`），无界面文案类 FAIL。本文是设计评审，不是操作指引，机械门禁不严格适用，如实记录。

---

# 第二轮复核（plan v1.2）

| 项 | 值 |
| --- | --- |
| 评审对象 | `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` v1.2（406 行，对应 spec v1.3） |
| 结论 | **修订后通过**：P-H1–P-H3、P-M1–P-M7、P-L1–P-L4 全部落实；本轮新发现 **1 个 medium（P-R1）** 集成门禁自相矛盾，需修脚本一行；另有 5 条 low。不阻断用户批准，但 P-R1 必须在 P1-T8 / P2-T12 执行前修掉。 |
| 用语声明 | 本文引号内均为**计划/规格用语或代码标识，非界面文案**。 |

## 1. 上轮意见落实复核

| 编号 | 状态 | 证据 |
| --- | --- | --- |
| P-H1 | ✅ | P1-T3a/T3b 兜底 site + 含 DISABLED + 无 boundary 牲畜归兜底；P1-T4 约束在回填后；P1-T8 四类 fixture |
| P-H2 | ✅ | §0.4 显式 `--target`；P1-T10 修注释 |
| P-H3 | ✅ | P2-T11 失效事件挂 `FenceApplicationService:92/:125/:162` |
| P-M1 | ✅ | P1-T6c/T6d/T7 补齐 `Farm.alertMode`、`Alert` 新字段、质量/反馈实体、DTO |
| P-M2 | ✅ | P2-T9 列 `:213-225(:222)`、`:246-251`、`:265-267`，LEGACY 零改动 |
| P-M3 | ✅ | P2-T8 后端 i18n + 推送策略 |
| P-M4 | ✅ | P2-T0 Provider 接口 + 默认实现，P2-T9 前注入 |
| P-M5 | ✅ | P4-T1 共享守卫在前；P4-T6 批量必做；P4-T7 审计=结构化日志 |
| P-M6 | ✅ | 顺序改为 P1→P2(引擎)→P3(质量)→P4(管理)→P5→P6；每阶段 PR |
| P-M7 | ✅ | P1-T3c 快照恢复迁移；P1-T9 Java 迁移 classpath/镜像/耗时 |
| P-L1 | ✅ | 去掉「可与 P1 并行」，串行已明示；「≤30min」仍存疑（见 low L3） |
| P-L2 | ✅ | P2-T1 抽取 `LocalMetricProjection` + NIX-412 回归 |
| P-L3 | ✅ | i18n 逐 Task；P5-T6 有规则（FALSE 率>30%→E×1.2 上限 2×）；P4-T0 HTML 原型必做 |
| P-L4 | ✅ | §0.1 改为「批准编码时逐项确认并记录」 |

## 2. 本轮新发现

### P-R1（medium）集成门禁自相矛盾：`--target` 不清除 `-PexcludeIntegrationTests=true`

- **证据**：`scripts/remote-integration-test.sh:47` `GRADLE_PROPS="-PexcludeIntegrationTests=true"`；`:50` `--target) TARGET="$2"; shift 2 ;;` **不清空** `GRADLE_PROPS`（只有 `:51` `--with-journey` 才清空）；`:69-70` 最终命令 `./gradlew test $GRADLE_PROPS --tests '$TARGET'`。
- **后果**：P1-T8 的 `--target FenceSiteMigrationIT`、P2-T12 的 `--target GpsAlertFlowTest` 目标类都在 `com/smartlivestock/integration/**`，而 `smart-livestock-server/build.gradle:124-126` 在该属性下排除整个包 → 目标类被排除。结果要么「No tests found」误红，要么 `failOnNoMatchingTests` 关闭时 0 用例假绿——**门禁根本没跑到新 IT**。
- **要求（三选一，推荐 1）**：
  1. 改脚本 `--target` 分支为 `TARGET="$2"; GRADLE_PROPS=""; shift 2 ;;`（`--target` 已用 `--tests` 精确限定，无需再排除）；
  2. 或新增 `--target-integration` 参数；
  3. 或把新 IT 移出 `integration/**`（先例 `ContactAnalysisServiceIntegrationTest`），继续用 `--target`。
- 新增计划项：P1-T10 的验证步骤加一条「`--target` 目标类实际执行（test-results 里出现该类的 XML）」。

## 3. 本轮 low 记录

- **L1**：P1-T3a 第 3 步「boundary fences → 自身 site」未覆盖 DISABLED boundary（没有「自身 site」）；应明确「active boundary → 自身 site；其余（含 DISABLED boundary）→ 兜底 site」。
- **L2**：P2-T8 推送「同牲畜 5 分钟合并」的合并机制未定义（内存缓存非重启安全、MQ 重投去重）；≤30min 与实际实现量不符。
- **L3**：「每项 ≤30 分钟」对 P2-T9/T10/T11、P4-T8/T9/T10 仍不现实；建议改成「≤30min 的拆分粒度为估算，验收以验证步骤为准」。
- **L4**：P2-T11 文案「livestock site 变更处」在 P2 尚不存在（P4-T6 才建）；措辞改为「P4-T6 联调接线」。
- **L5**：前端消费点行号（`alert_card.dart:257,276`、`fence_status_card.dart:43-53` 等）作为 spec/plan 共同事实源，此前已独立核对；建议 P2-T10 完成后跑 `verify_claims.py` 复核。
