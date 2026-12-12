# 三级围栏预警与围栏空间层次 · 实施计划

| 项 | 值 |
| --- | --- |
| 文档 | `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` |
| 版本 | v1.4（2026-12-10，P4 计划增量复审 H1–H5/M1–M14/L1–L8/SI 修订） |
| 上游 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` v1.3 |
| 评审 | `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan-review.md`；spec 评审第三轮 R1–R12 |
| 决策 | GitLab #78 note 3308 / note 3323 |
| 执行顺序 | **P1 数据 → P2 告警引擎 → P3 设备质量 → P4 层次管理 → P5 反馈 → P6 固件** |
| PR 策略 | 每阶段一个 PR；P1 先合并（`application.yml` 已 `out-of-order: true`） |
| 分支 | P4：`feat/fence-site-management-p4`（P3 合并 master 后拉出；master 禁直推） |
| 状态 | P4 计划待 dsh 增量复审；编码需用户批准 |
| 基线 | 19 个既有失败（14 Testcontainers + 5 AlertReadStatus mock）；回归对比失败集合 |

---

## 0. 前置与门禁

### 0.1 编码批准时需逐项书面确认（P-L4）

用户 2026-12-07 **批准本计划**（含以下四项口径）；编码自 2026-12-07 起：

1. **Flyway**：`sites` / `site_id` / 复合外键 / `farms.alert_mode` / 数据回填。
2. **鉴权**：新增端点的角色矩阵与归属校验（spec §8.2）。
3. **默认阈值**：过渡期 `rest_max_motion=0.15g`、默认 E=30m。
4. **vendoring**：`calibrate-device.py`/`calibrations.json` 的处理方式（复制进本仓或只用默认值）。

### 0.2 编码门禁

- 本计划经用户批准后才开始编码。
- 每个 Task：编译 → 目标测试 → 记录输出；不通过不进下一个 Task。
- 每个 Phase 结束：`./scripts/precheck-ci.sh` + 显式目标的 `remote-integration-test.sh`（见 0.4）。
- 部署只到 dev：`cd smart-livestock-server && ./scripts/deploy.sh dev`；test/86/223 等用户通知。
- 不在部署前跑集成测试（AGENTS §1）。
- **串行执行**：子智能体逐 Task 串行，不并发（AGENTS §3 执行准则 1）。

### 0.3 基线命令

```bash
cd smart-livestock-server && ./gradlew compileJava
./gradlew test --tests "*.ranch.domain.service.*"
./scripts/precheck-ci.sh
cd smart-livestock-server && ./scripts/deploy.sh dev
```

### 0.4 集成测试门禁（P-H2）

`build.gradle:124-126` 在 `excludeIntegrationTests` 下排除 `com/smartlivestock/integration/**`；`precheck-ci.sh:40` 与 `remote-integration-test.sh:18-21` 默认 `-PexcludeIntegrationTests=true`。因此：

- 新增/更新的 IT 保留在 `integration/**`；
- 阶段出口**显式**指定目标：
  ```bash
  ./scripts/remote-integration-test.sh --target FenceSiteMigrationIT
  ./scripts/remote-integration-test.sh --target GpsAlertFlowTest
  ```
- **P-R1（必须先修）**：`remote-integration-test.sh:47` 设置 `GRADLE_PROPS="-PexcludeIntegrationTests=true"`，`:50` 的 `--target` 分支不清空它 → 目标类在 `integration/**` 会被排除。P1-T10 先改为 `TARGET="$2"; GRADLE_PROPS=""; shift 2`，再跑 `--target`；验证 `test-results` XML 出现目标类。
- P1-T10 修正 `remote-integration-test.sh` 里“与 backend-ci.yml 逐字一致”的过时注释。

### 0.5 每阶段 PR

- P1 合并后再开 P2 分支；P2 合并后再 P3，依此类推。
- 每阶段 PR 描述附：本阶段 Task 验证输出、`precheck-ci` 结果、远程集成结果。
- P1 的 Flyway 版本号先占位，后续阶段晚到版本不冲突（`application.yml:28` `out-of-order: true`）。

---

## 1. 阶段总览

| 阶段 | 目标 | 主要产物 | 出口条件 |
| --- | --- | --- | --- |
| **P1** | 数据模型 + 迁移 | Flyway、实体、DTO、回填 | 全新库/存量库迁移通过；约束生效；site_id 全非空 |
| **P2** | 三级告警引擎 | 有符号距离、状态机、聚合、flag、失效事件 | 单测/集成通过；灰度可切 |
| **P3** | 设备质量 E | Provider、置信、质量页 | E/置信可见；不阻塞告警 |
| **P4** | 层次管理 | site/adjacency/归属 API + UI + 鉴权 | 页面可达；角色校验通过 |
| **P5** | 客户反馈 | 告警复核 + 静止确认 | 反馈写库并影响 E |
| **P6** | 新固件字段 | accuracy/HDOP/卫星数接入 | 研发确认后启动 |

---

## 2. 任务清单（Task 级估算；≤30 分钟子步见 `2026-12-10-P4-plan-substeps.md`；验收以每个 Task 的验证步骤为准）

### P1 · 数据模型与迁移

#### P1-T0 基线记录（≤15min）
- 建分支 `feat/fence-three-level-alert`；`./gradlew test` 保存失败清单到 `.local/baseline-tests.txt`；记录 19 个既有失败。
- **验证**：基线清单可对比。

#### P1-T1 `sites` + `farms.alert_mode`（≤30min）
- 文件：`V20261207100000__fence_sites_hierarchy.sql`
- 内容：`sites` + `uq_sites_farm_name` + `uq_sites_id_farm`；`farms.alert_mode` + CHECK。
- **验证**：全新库 Flyway；`\d sites`、`\d farms`。

#### P1-T2 `site_id` / `alert_on_exit` 加列（≤20min）
- 文件：`V20261207100100__fence_site_columns.sql`
- 内容：`fences.site_id`、`fences.alert_on_exit`、`livestock.site_id`；索引；先允许 NULL。
- **验证**：Flyway；列存在。

#### P1-T3a SQL 回填（≤20min）
- 文件：`V20261207100200__fence_site_backfill.sql`
- 规则（P-H1/R1/R7）：
  1. 每个 farm 先建**兜底 site**（`name=farm.name`；重名加 `#2`）。
  2. 每个 active boundary → 一个 site（`name=boundary.name`；重名加 `#2`）。
  3. active boundary → 自身 site；DISABLED boundary 及其他 fences → 兜底 site（占位）。
  4. 无 boundary farm：所有 fences 挂兜底 site。
  5. 幂等。
- **验证**：`site_id` 无 NULL。

#### P1-T3b Java 回填（≤30min）
- 文件：`V20261207100201__FenceSiteBackfill.java`（JTS）
- 规则：
  1. sub 围栏按 JTS 包含关系挂到最小 boundary site；无包含 → 兜底 site。
  2. 有 boundary farm 的 `livestock.site_id` 按 §6.2；无法判定 → 兜底 site。
  3. 无 boundary farm 的牲畜 → 兜底 site。
  4. 幂等：不覆盖已填值。
- **验证**：`site_id IS NULL` = 0；`livestock.site_id IS NULL` = 0。

#### P1-T3c 存量数据迁移验证（≤30min，P-M7）
- 步骤：`pg_dump` dev → 在 123 Testcontainers 库恢复 → 跑 Flyway → 断言 sites/fences/livestock 计数与 `site_id` 非空。
- **验证**：恢复库迁移成功；断言输出留档。

#### P1-T4 约束 + `alerts` 新列（≤30min）
- 文件：`V20261207100300__fence_site_constraints.sql`
- 内容：`fences` 复合外键 + `CHECK site_id IS NOT NULL`；`livestock` 复合外键；`site_adjacency`；`alerts.phase/confidence/quality_source` + CHECK；`alerts.last_pushed_at`（P2-T8b）；`uq_alerts_active_episode`；boundary partial unique。
- **验证**：非法插入/重复 ACTIVE 失败。

#### P1-T5 质量/反馈表（≤20min）
- 文件：`V20261207100400__fence_quality_feedback.sql`
- 内容：`device_gps_quality`、`alert_feedback`、`stationary_feedback` + CHECK。
- **验证**：Flyway；约束测试。

#### P1-T6a `Site` 实体（≤30min）
- `Site` domain / JPA entity / mapper / repository。
- **验证**：compile + `@DataJpaTest` 装配。

#### P1-T6b `Fence`/`Livestock` site 字段（≤30min）
- 实体/映射增加 `siteId`、`alertOnExit`；DTO 字段后续 P1-T7。
- **验证**：compile + 装配。

#### P1-T6c `Farm.alertMode` + `Alert` 新字段（≤30min，P-M1）
- `Farm.alertMode`；`Alert.phase/confidence/qualitySource`。
- **验证**：compile + 装配。

#### P1-T6d 质量/反馈实体（≤30min，P-M1）
- `DeviceGpsQuality` / `AlertFeedback` / `StationaryFeedback` 实体与仓库。
- **验证**：compile + 装配。

#### P1-T7 DTO 映射（≤30min，P-M1）
- `AlertDto{phase, alertConfidence, qualitySource}`、`FenceDto{siteId, siteName, alertOnExit, smallFence, approachUsable}`、`LivestockDto{siteId, siteName}`、`DeviceQualityDto`。
- **验证**：单测序列化。

#### P1-T8 迁移 IT + fixture（≤30min，P-H1/P-H2）
- `integration/FenceSiteMigrationIT`；fixture：DISABLED 围栏、sub 在所有 boundary 外、同名 boundary、无 boundary farm 的牲畜。
- **验证**：`./scripts/remote-integration-test.sh --target FenceSiteMigrationIT`；`test-results` XML 实际出现该类（P-R1）。

#### P1-T9 Java 迁移验证（≤30min，P-M7）
- 验证 `V...__FenceSiteBackfill.java` 被 `classpath:db/migration` 扫到、发布镜像内生效；测 JTS 投影在 Flyway 事务内的启动耗时（86/223 `gps_logs` 体量）。
- **验证**：打包镜像跑一次；耗时记录。

#### P1-T10 修正脚本 `--target` 与注释（≤20min，P-H2/P-R1）
- `:50` 的 `--target` 分支改为 `TARGET="$2"; GRADLE_PROPS=""; shift 2`（`--target` 已用 `--tests` 精确限定，无需再排除）。
- 改 `remote-integration-test.sh:18-21` 的“与 backend-ci.yml 逐字一致”过时注释。
- **验证**：`--target FenceSiteMigrationIT` 的 `test-results` XML 实际出现该类；脚本可运行。

---

### P2 · 三级告警引擎

#### P2-T0 `DeviceQualityProvider` + Default + Auto（≤30min，P-M4）
- 接口 `{eMeters, confidence, source, sampleCount, updatedAt}`。
- `DefaultQualityProvider`（E=30m，UNCALIBRATED，DEFAULT）。
- `AutoDeviceQualityProvider`：按 `smartlivestock.gps-quality.source` 选择 REPORTED → HISTORICAL → DEFAULT；P6 未交付时自动落历史/默认。
- 在 P2-T9 之前注入引擎；P3-T1 只新增 Historical 实现，P6-T3 只新增 Reported 实现，引擎不改。
- **验证**：接口契约单测；accuracy 全 NULL 时回退到 Default。

#### P2-T1 共享投影 + 有符号距离（≤30min，P-L2）
- 抽取 `FenceValidationReadinessChecker.java:320` 的私有 `Projection` 为 `LocalMetricProjection`；`SignedDistanceService` 用同一投影计算 inside/dist（N15）。
- 加 NIX-412 回归：`buffer_polygon` 渲染带 vs 有符号距离判定带宽一致。
- **验证**：栏内/外/边界/凹多边形；回归测试。

#### P2-T2 三级分类器（≤20min）
- `s` → SAFE/APPROACHING/JUST_LEFT/FAR；D 来自 `buffer_distance`。
- **验证**：边界值 -D/0/D 单测。

#### P2-T3 小围栏（≤30min，N14）
- `R=2A/P`；`D≥R` 栏内一律 SAFE；负 buffer 面积=0 次级判据。
- **验证**：43×37m、171×230m、20×200m。

#### P2-T4 状态机全矩阵（≤30min，B1）
- 4×4 转换；boundary 例外；zone `alert_on_exit` 门控。
- **验证**：全矩阵单测。

#### P2-T5 关联/首帧/重基线/恢复帧（≤30min，N1/R2/R3）
- 首帧只建关联；长间隔重基线；恢复帧 `RECOVERY`；DISMISS 不永久静默；7 天历史告警算关联；不可信 fix 不推进。
- **验证**：DRIFT/TRANSPORT/长间隔/首帧/DISMISS 五类单测。

#### P2-T6 聚合/覆盖/转移（≤30min，N2/N3/N17）
- home/相邻/非相邻/无 boundary/未分配；phase 取自 boundary 状态；type 由 phase 推导；重叠裁决；UNASSIGNED_SITE 为状态、UNASSIGNED_OUTSIDE 仅 farm 有 boundary。
- **验证**：spec §10.1 聚合用例。

#### P2-T7 告警生命周期（≤30min，M2/N16/N13）
- episode 键 `(livestock, fence, phase, message_key)`；旧行 resolved + 新行新建；唯一索引冲突处理。
- **验证**：生命周期单测 + 并发唯一键。

#### P2-T8a 后端 i18n（≤20min，P-M3）
- `messages_zh/en.properties` 补 `alert.fence.*`、`fence.phase.*`、`.rebased`。
- **验证**：后端本地化单测。

#### P2-T8b 推送策略 + 合并机制（≤30min，P-M3/R5/L2）
- `alerts.last_pushed_at`（P1-T4）落库；`PushDispatchService:72-87` 只推 JUST_LEFT/FAR；同牲畜 5 分钟内已有推送则合并（跳过）；payload 带 phase/messageKey。
- 合并持久化：`last_pushed_at` 落库，重启/MQ 重投安全；不用纯内存缓存。
- **验证**：推送去重单测；重启后仍不重复；payload 断言。

#### P2-T9 引擎接口 + flag + consumer 集成（≤30min，H2/N8/P-M2）
- `FenceAlertEngine` / `LegacyFenceAlertEngine` / `ThreeLevelFenceAlertEngine`；`farms.alert_mode` 选择。
- `GpsLogEventConsumer` 集成：`:213-225`（`:222`）、`:246-251` 在 THREE_LEVEL 下由 `onRebaseline` 替代；`:265-267` 取消短路；LEGACY 路径零改动。
- 创建告警时把 `signedDistanceM` 写入 `message_args` 第五元素（旧 localizer 只用前四个，向后兼容）；`FenceDto`/overview 暴露实时 `realtimeSignedDistanceM`（`SignedDistanceService` 计算，不落库）。
- **验证**：flag 切换；LEGACY 现有测试全部通过；列表/状态卡距离字段非空。

#### P2-T10a HTML 高保真原型（≤30min 初稿，B 方案）
- **B 方案 = 完整 HTML 高保真原型；A 方案 = 轻量视觉规格**（本原型附录已含 A 方案的 key/令牌表）。
- 产出 `docs/prototypes/2026-12-08-fence-three-level-alert-prototype.html`：告警列表三级、置信标签、质量来源、详情时间线、围栏状态卡、地图标记四态，以及 LEGACY/空/重基线/未分配/小围栏/未标定样张。
- 页面含 `:root` 设计令牌，与 `AppColors` / `AppSpacing` / `AppRadius` 同源；文案 key 提案见原型页脚。
- **验证**：用户 2026-12-08 确认原型（四屏 + 状态样张）；P2-T10 可进入。

#### P2-T10 旧消费方 + 前端 phase 渲染（≤30min，N4/N12/P-M2）
- `SignalQueryService:315-321`、#28 sweeper、`L3Verdict`/Metrics、Pairing。
- 前端 `alert_card.dart:257,276`、`alert_detail_sheet.dart:578,654`、`fence_status_card.dart:43-53`、`livestock_map_marker.dart:62,95,224` 改读 phase+severity+messageKey；视觉按 P2-T10a 原型。
- `AlertDto.signedDistanceM`（告警快照）与 `FenceDto.realtimeSignedDistanceM` 驱动列表/详情/状态卡距离；置信依据卡用 `DeviceQualityDto.eP95M` 标「当前设备误差」。
- **验证**：相关单测/前端测试；截图；完成后跑 `python3 -I tools/verify_claims.py` 复核前端行号（L5）。

#### P2-T11 失效事件（≤30min，P-H3）
- 在 `FenceApplicationService:92/:125/:162` 接线；livestock site 变更的执行点在 P4-T6 联调接线（P2 阶段只预留接口）；`resolved_type` = GEOMETRY_CHANGED / SITE_CHANGED / FENCE_DISABLED / SITE_DISABLED。
- **验证**：几何变更后 ACTIVE 告警 AUTO_RESOLVED 且 resolved_type 正确。

#### P2-T12 引擎测试（≤30min）
- `GpsAlertFlowTest` 更新/新增；多 site/无 boundary/相邻/未分配；flag 切换；告警量对比。
- **P6 未交付降级**：所有 accuracy/hdop/satellites 为 NULL，Auto 返回 HISTORICAL/DEFAULT，告警照常生成。
- **验证**：`./scripts/remote-integration-test.sh --target GpsAlertFlowTest`；`test-results` XML 实际出现该类；`precheck-ci.sh`。

---

### P3 · 设备质量 E

#### P3-T1 历史静止 Provider（≤30min，D5-1）
- 窗口级静止：rest + motion（默认 0.15g）+ step 不变 + GPS 散布；稳健分位；数据不足 UNCALIBRATED。
- 注册为 `HISTORICAL_REST`，Auto 自动选中；**不依赖 P6 字段**。
- **验证**：构造窗口单测；dev 离线核对。

#### P3-T1b 校准脚本 vendoring（≤30min，N19；串行）
- 复制 `calibrate-device.py`/必要参数到 `smart-livestock-server/scripts/gps-quality/`，或明确只用默认 0.15g 并在文档注明。
- **验证**：脚本可运行/默认值测试。

#### P3-T2 定时重算 + 持久化（≤30min）
- `@Scheduled`；写 `device_gps_quality`；滚动 30 天；幂等。
- **验证**：测试环境跑一次；表数据正确。

#### P3-T3 置信分级/上限/映射（≤30min，N11/R6）
- HIGH/MEDIUM/LOW/UNCALIBRATED 阈值；告警置信上限；source 映射；E 取 p95；无估计时 alert=LOW。
- **验证**：分档单测；边界用例。

#### P3-T4 质量 API（≤30min）
- `GET /devices/{id}/gps-quality`、`GET /farms/{farmId}/gps-quality`。
- **验证**：curl；鉴权。

#### P3-T5 前端质量页 + 围栏提示（≤30min）
- 设备质量卡；围栏页按设备显示 E/置信/低置信；小围栏文案；i18n 同 Task。
- **验证**：`flutter analyze`；截图；i18n 无缺失。

#### P3-T6 质量测试（≤20min）
- Provider/置信/API 单测；边界用例。
- **accuracy 全 NULL**：Historical 无样本 → Default；Auto 不抛错。
- **验证**：目标测试通过。

---

### P4 · 围栏空间层次管理

#### P4-T0 HTML 高保真原型（≤30min 初稿，P-L3；新增页面必做）
- 正本规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`（2026-12-09，已按两套原型固化）。
- 静态分屏：`docs/prototypes/fence-site-hierarchy-prototype.html`（11 屏）。
- 可交互：`docs/prototypes/fence-site-hierarchy-interactive.html`（同一套流程的真实状态机）。
- **视觉保真准备**：确认 390×844 截图基线、浏览器走查工具、C1–C21 对照表；本 Task 不写业务代码。
- **验证**：用户已确认两套原型；dsh 三轮 + 终审均为 PASS_WITH_FIXES，终审 F-01～F-07 已修，复跑 **PASS（135/135，无编码前阻塞）**；规格/原型基线已冻结。实现与截图必须逐屏逐流程一致（见规格 §12 核对表）。

#### P4 前置条件（2026-12-10 用户裁决）

- **分支**：P3 MR 先合并 master；P4 从 master 拉 `feat/fence-site-management-p4`，不得堆在 `feat/fence-gps-quality-p3`。
- **执行**：子智能体串行逐 Task；每 Task 完成由主智能体评审；子智能体先评估评审意见再修（AGENTS §3）。
- **粒度**：每个 Task 的 ≤30min 子步见 `docs/superpowers/plans/2026-12-10-P4-plan-substeps.md`；计划块只保留 Task 级验收。
- **环境**（2026-12-10 dsh 探测）：123 dev 200、GitLab 302、testbed ssh+Docker 可用；223 上轮 ssh 超时未复测；按其 ONPREM 发布验收定位，不得当构建/开发机；本机有 Java/Flutter/Node、无 Docker。若 123 不可达，T3/T11/T12 中标 BLOCKED 的验证不得标记通过。
- **裁决**：边界缩小导致子区域越界 → 后端 400 `error.boundary.zonesOutside`；zoneCount/配额统计全部未删除行；旧 l10n 本次全部清理；审计用结构化日志。

#### P4 验证命令速查

| Task | 命令 |
| --- | --- |
| T1 | `./gradlew test --tests '*AppOwnershipGuardTest' --tests '*FenceControllerTest'` |
| T2a | `./gradlew test --tests '*SiteApplicationServiceTest' --tests '*LivestockRepositoryTest'` |
| T2b | `./gradlew test --tests '*FenceApplicationServiceTest' --tests '*SiteApplicationServiceTest'` |
| T2c | `rg -n '场区|安全区域' smart-livestock-server/src/main/resources/messages*.properties`；逐 key 对照 spec §11.0 目标值 |
| T3 | `./gradlew test --tests '*SiteApplicationServiceTest' --tests '*FenceApplicationServiceTest'`；`./scripts/remote-integration-test.sh --target 'SiteManagementPersistenceTest'`（123 不可达→BLOCKED） |
| T4 | `./gradlew test --tests '*SiteControllerTest'` |
| T5 | `./gradlew test --tests '*FenceParticipationServiceTest' --tests '*FenceApplicationServiceTest' --tests '*FenceControllerTest'` |
| T6 | `./gradlew test --tests '*LivestockSiteServiceTest'` |
| T7 | `docker logs sl-dev-app-1 2>&1 | rg 'audit\.(site|boundary|zone|adjacency|livestock)'` |
| T8i18n | `cd Mobile/mobile_app && flutter gen-l10n && flutter analyze --no-fatal-infos --no-fatal-warnings` |
| T8a/T8b/T8c | `cd Mobile/mobile_app && flutter test test/features/ranch/site_management` |
| T9a1/T9a2 | `cd Mobile/mobile_app && find test -name '*_test.dart' -not -path 'test/e2e/*' | xargs env CI=true flutter test --exclude-tags=golden`（记录通过数） |
| T9b/T9c | `cd Mobile/mobile_app && flutter test test/features/fence/geometry test/features/ranch/site_management` |
| T10 | 截图对照 S1/S3b/S5b/S6/S7（C13） |
| T11 | `./gradlew test --tests '*FenceControllerTest' --tests '*SiteControllerTest'`（参数化） |
| T12 | `./gradlew test` + `./scripts/remote-integration-test.sh --target 'LivestockRepositoryTest'，再跑 --target 'SiteManagementPersistenceTest'`（123 不可达→BLOCKED） |
| T13 | `cd Mobile/mobile_app && flutter test test/app test/features/ranch`；旧路由 404 为预期；向导用例 |


#### P4 UI 目标目录

| Task | lib | test |
| --- | --- | --- |
| T8a | `lib/features/ranch/presentation/site_management/`、`lib/features/ranch/data/site_repository.dart` | `test/features/ranch/site_management/` |
| T8b | `lib/features/ranch/presentation/site_management/site_detail_page.dart` | `test/features/ranch/site_management/` |
| T8c | `lib/features/ranch/presentation/site_management/adjacency_page.dart` | `test/features/ranch/site_management/` |
| T9a1/T9a2 | `lib/features/fence/presentation/geometry/` | `test/features/fence/geometry/` |
| T9pre | `lib/features/fence/presentation/widgets/fence_geometry_layer.dart` | `test/features/fence/geometry/` |
| T9b | `lib/features/ranch/presentation/site_management/wizard/` | `test/features/ranch/site_management/` |
| T9c | `lib/features/ranch/presentation/site_management/boundary_editor_page.dart` | `test/features/ranch/site_management/` |
| T10 | `lib/features/ranch/presentation/widgets/site_map_layers.dart` | `test/features/ranch/site_management/` |
| T13 | `lib/features/ranch/presentation/widgets/ranch_fence_tab.dart`、`lib/app/app_router.dart`、`lib/app/app_route.dart` | `test/app/`、`test/features/ranch/` |

#### P4-T1 共享归属校验（≤45min，P-M5）
- 文件：`AppOwnershipGuard`、`FenceController`。
- 步骤：`requireSiteInFarm(siteId,farmId)`；`PUT /fences/{fenceId}` 补 OWNER/B2B_ADMIN；依赖方向 `SiteApplicationService → FenceApplicationService → SiteRepository`。
- 验证：`./gradlew test --tests '...AppOwnershipGuardTest' --tests '...FenceControllerTest'`；WORKER 403、OWNER/B2B_ADMIN 200。
- 依赖：无。

#### P4-T2a Site CRUD / DTO + livestock site 查询（≤1.5h）
- 文件：`CreateSiteCommand`、`SiteApplicationService`、`SiteController`、`SiteSummaryDto`、`SiteDetailDto`、`LivestockRepository`。
- 内容：list/get/rename；Livestock 三方法前移；§11.9 的 `nameRequired/nameExists/notFound` 在本 Task 落库；ACTIVE 名称唯一、farm 归属。
- 验证：`./gradlew test --tests '...SiteApplicationServiceTest' --tests '...LivestockRepositoryTest'`；GET/PUT curl；重名 409、跨 farm 404、按 site 计数。
- 依赖：T1。

#### P4-T2b 原子创建 Site + 单条 Fence（≤2h）
- 文件：`FenceApplicationService`、`CreateFenceCommand`、`SiteApplicationService`、几何领域服务、properties。
- 内容：几何合法性（<3→tooFew；自相交/面积 0→invalidGeometry）；`createBoundary/createZone`；`CreateFenceCommand.alertOnExit`；Boundary 拒绝 alertOnExit；`POST /sites` 原子创建 + `POST /fences` 单条；配额按全部未删除 fence 行 1+N，超额 409 `error.site.quotaExceeded`，无部分创建。
- 验证：`./gradlew test --tests '...FenceApplicationServiceTest' --tests '...SiteApplicationServiceTest'`；curl 单条/原子创建；配额/包含/几何反例。
- 依赖：T2a。

#### P4-T2c 术语清理（≤30min）
- 文件：`messages_zh.properties`、`messages_en.properties`、`messages.properties`（默认 bundle）、`FenceApplicationService.java:173`。
- 内容：§11.0 的 10 个 key 三文件同步；默认站点名改「默认围栏预警区域」；存量站点名不改。
- 验证：三文件 grep 禁用词 0 处；T11 加断言。
- 依赖：无。

#### P4-T4 Adjacency API（≤1h，H4）——**排在 T3 之前**
- 文件：`SiteAdjacencyRepository`、`JpaSiteAdjacencyRepositoryImpl`、`SiteController`。
- 内容：save/delete/findPairs/deleteBySiteId；GET/POST/DELETE；自连 400、重复 409、跨 farm **404**。
- 验证：仓储单测 + `SiteControllerTest`；跨 farm 404；自连/重复反例。
- 依赖：T1。

#### P4-T3 Site 状态 + 级联 + 删除约束（≤2h，N9）
- 文件：`SiteApplicationService`、`FenceApplicationService`、`FenceAlertInvalidationService`、`LivestockRepository`。
- 内容：`SITE_CHANGED` 归属变更入口（AUTO_RESOLVED + 重基线）；停用置空并触发；deleteSite 校验**全部 Zone 行**（含 OFF）与牲畜，先删 boundary/adjacency，FK 冲突 409 `error.site.notEmpty`；deleteZone/deleteBoundary/removeBoundary；三级农场拒绝 deleteAlerts=true。边界 PUT 子区域越界 400 归 T5。
- 验证：`SiteApplicationServiceTest`、`FenceApplicationServiceTest`；三个删除用例 + deleteAlerts=true 返回 400；`./scripts/remote-integration-test.sh --target 'SiteManagementPersistenceTest'`（123 不可达→BLOCKED）；只剩 OFF 区域、FK 无级联用例。
- 依赖：T2a、T2b、T4（SITE_CHANGED 入口由本 Task 交付，T6 复用）。

#### P4-T5 参与方式 + 迁移 + 更新几何（≤2.5h）
- 文件：`FenceParticipationService`、`FenceApplicationService`、`UpdateFenceCommand`、`FenceController`、`FenceDto`。
- 内容：三态；Boundary 拒绝；降级 ZONE_ALERT_OFF/ZONE_DISABLED；`PUT /fences/{id}/site` 迁移；`updateGeometry`/`updateSite`；边界缩小导致子区域越界→400 `error.boundary.zonesOutside`；PUT 带 siteId/alertOnExit→400 `error.fence.invalidField`，旧 status 忽略；三处硬编码冲突文案换 `error.fence.versionConflict`；FenceDto 增 mode。
- 验证：`FenceParticipationServiceTest`、`FenceControllerTest`；升级不回溯反例；版本冲突 409；curl。
- 依赖：T3。

#### P4-T6 Livestock site 归属（≤1h，P-M5）
- 文件：`LivestockSiteService`/Controller、`LivestockRepository`（方法已在 T2a）。
- 契约：`PUT /livestock/site` body `{livestockIds:[...], siteId}`，最多 200，全有或全无；任一条 404 整体回滚；调用 T3 的 SITE_CHANGED 入口。
- 验证：`LivestockSiteServiceTest`；curl 批量；`SITE_CHANGED` 写入断言。
- 依赖：T3。

#### P4-T7 审计（≤20min，P-M5）
- 事件：`audit.site.create/rename/disable/enable/delete`、`audit.boundary.remove`、`audit.zone.participation`、`audit.zone.siteTransfer`、`audit.adjacency.add/remove`、`audit.livestock.siteBatch`。
- 结构化应用日志；不建 audit_log 表。
- 验证：日志字段可检索。

#### P4-T8i18n i18n 基线（≤2h，新增）
- 文件：`app_zh.arb`、`app_en.arb`、`app_localizations*.dart`。
- 内容：§11.1–11.8 的 268 个 ARB key 分四批落 zh/en；不硬编码中文。
- 验证：`flutter gen-l10n`、`flutter analyze --no-fatal-infos --no-fatal-warnings` 无未定义引用；键表无缺失。
- 依赖：T2c 之后、T8a 之前。

#### P4-T8a 前端 S1 列表主体 + S2（≤2h）
- 文件：`lib/features/ranch/data/site_repository.dart`、`lib/features/ranch/presentation/site_management/`、`test/features/ranch/site_management/`。
- 内容：S1 的 tiles『预警区域』/空态/只读标签、Site 分组卡片（边界行、区域行、参与三态徽标）、「管理 ›」入口；S2 列表/重命名/删除阻塞/配额；数据层继承 FarmScoped + `watchActiveFarmId()`。
- 验证：`flutter analyze --no-fatal-infos --no-fatal-warnings`；Widget 测试按 Key；截图 C1/C2/C3；可达性。
- 依赖：T2a、T5、T8i18n。

#### P4-T8b 前端 Site 详情（≤1h）
- 内容：S4 边界卡/区域区/设置卡；O1/O2 弹层本体；O8 toast 组件；S5–S8 路由壳（可达性最终在 T13 倒查）。
- 验证：截图 C5；入口可达（路由壳）。
- 依赖：T8a。

#### P4-T8c S8 相邻关系页（≤1h，新增）
- 内容：S8 页面、路由、解除、O7 弹层（自连/重复/未选满）。
- 验证：Widget 测试；C9；§12.1 流程 10。
- 依赖：T4、T8a、T8i18n。

#### P4-T9a1 几何编辑器抽取（绘制/轨迹/导入）（≤2h）
- 内容：记录基线后抽取来源卡、手动坐标、GPX/XLSX、设备/手机轨迹。
- 验证：`cd Mobile/mobile_app && find test -name '*_test.dart' -not -path 'test/e2e/*' | xargs env CI=true flutter test --exclude-tags=golden` 基线通过数不回退；`flutter analyze --no-fatal-infos --no-fatal-warnings`。
- 依赖：T8i18n。

#### P4-T9a2 几何编辑器抽取（顶点/版本/未保存）（≤1.5h）
- 内容：顶点拖拽/增删/平移、版本冲突、未保存确认；与 T9a1 合并。
- 验证：同 T9a1 全量基线命令 + `flutter analyze --no-fatal-infos --no-fatal-warnings`。
- 依赖：T9a1。

#### P4-T9pre 几何基础 + 多边形图层（≤1.5h，前移）
- 内容：Dart 几何基础（点在多边形/面级包含/重合/凹口穿越）；编辑态/越界态/裁剪预览图层，样式按 §10.5；与 `fence_buffer_layer` 协调。
- 验证：Widget 测试；地图走查截图。
- 依赖：T9a2。

#### P4-T9b 向导 + 区域表单（≤2h）
- 内容：S3 三步向导；S5/S6 两步表单；复用 T9pre 几何做裁剪/面积；无边界确认；接 T2b API。
- 验证：Dart 几何单测；截图 C4/C6/C7；`flutter analyze`。
- 依赖：T9pre、T8b、T8i18n。

#### P4-T9c 边界编辑（≤1h）
- 内容：S7 顶点拖拽/加删/重置；子区域重校验；AppBar/底部同步禁用；保存走 updateGeometry。
- 验证：Widget/单测；截图 C8。
- 依赖：T9pre。

#### P4-T10 地图分层（≤1h）
- 内容：S1/S3b/S5b/S6/S7 多边形分层；接入 T9pre 样式；不再默认矩形。
- 验证：地图走查截图；C13。
- 依赖：T9b、T9c、T9pre。

#### P4-T11 鉴权/角色测试（≤1.5h，N10）
- 内容：复用 `FenceControllerTest` 的 Mockito+standalone MockMvc+方法安全代理；3 角色 × 端点矩阵；术语断言；二次确认归 UI Task。
- 验证：`./gradlew test --tests '*FenceControllerTest' --tests '*SiteControllerTest'` 参数化；BLOCKED 若改为集成测试且 123 不可达。
- 依赖：T2–T6。

#### P4-T12 层次测试（≤2h）
- 内容：Java 几何单测（JTS 求交/包含/重合）；服务层 CRUD/级联/相邻/归属/三态；Testcontainers 集成类（FK/唯一/级联/删除约束）；与 19 个既有失败对比。
- 验证：本地单测；`./scripts/remote-integration-test.sh --target 'LivestockRepositoryTest'，再跑 --target 'SiteManagementPersistenceTest'`；123 不可达→BLOCKED。
- 依赖：T2–T6。

#### P4-T13 入口切换/旧路由/旧 l10n 清理（≤2h）
- 文件：`ranch_fence_tab.dart`、`fence_form_page.dart`、`fence_page.dart`、`validation_wizard_page.dart`、`app_route.dart`、`app_router.dart`、`app_route_l10n.dart`、`main_shell.dart`、`resource_detail_route.dart`、旧页面/旧测试。
- 内容：五个调用方（tab:334、tab:834、fpage:405、form:210、wizard:192）逐个处置；移除 `_AddFenceButton` 与行内编辑/删除；删除旧 `/fence/form`、`/fence` 路由与旧 l10n（用户裁决，旧深链 404 为预期）；`fenceConflict` 路由保留（离线冲突仍用）；旧页面/旧测试逐个迁移或删除（fence_form_deep_link_init、fence_form_screen_space_roundtrip、fence_form_vertex_exit、fence_generation_source_card、track_draft_entry、fence_form_locate）；新路由登记（rdr/shell 特判）。
- 验证：旧路由未注册（访问返回统一 404/错误页为预期）；向导用例；可达性倒查；无旧 key 引用。
- 依赖：T8–T10。

---

### P5 · 客户反馈

#### P5-T1 告警反馈 API（≤30min）
- `POST /alerts/{id}/feedback`；`(alert,user)` 幂等；归属校验。
- **验证**：curl；重复提交；单测。

#### P5-T2 静止候选 API（≤30min，R10）
- `GET /farms/{farmId}/quality/stationary-candidates`；后端生成候选；限定 farm。
- **验证**：curl；候选与 P3 窗口一致。

#### P5-T3 静止反馈 API（≤30min，M6）
- `POST /quality/stationary-feedback`；`(device,window,user)` 幂等。
- **验证**：curl；重复提交；单测。

#### P5-T4 前端告警反馈（≤30min）
- 告警卡三按钮；i18n 同 Task。
- **验证**：交互测试；截图。

#### P5-T5 前端静止确认（≤30min）
- 候选窗口卡（是/否/不确定）；i18n 同 Task。
- **验证**：交互测试；截图。

#### P5-T6 反馈→E 规则（≤30min，P-L3）
- **明确规则**：某设备近 30 天告警复核 FALSE 率 >30% → E × 1.2（上限 2×）或 device confidence 降一档；YES 率高 → 允许置信回升。规则写入配置，可解释。
- **验收**：构造反馈样例，E/置信变化符合规则；单测。
- **依赖**：P5-T1/T3。

---

### P6 · 新固件字段（可选增强；研发确认后启动，不阻塞 P1–P5）

> P6 不交付时，Auto Provider 保持 HISTORICAL/DEFAULT；P1–P5 的验收与上线不依赖本阶段。

#### P6-T0 研发确认（D5-4）
- 9 项书面答案；否则 P6 不启动。
- **兼容前提**：所有 P6 字段 nullable；P1–P5 不读取；Auto 缺失时回退。

#### P6-T1 DDL（≤30min）
- `gps_logs`、`gps_ingestion_tasks`、`device_telemetry_logs` 加 HDOP/卫星数（accuracy 已有）。
- **验证**：Flyway。

#### P6-T2 解析/事件/透传（≤30min）
- 解码器、`TelemetryIngestionService`、`GpsIngestionTask`、`GpsLogUpdatedEvent`、consumer。
- **验证**：单测/集成。

#### P6-T3 自报 accuracy Provider（≤30min）
- `ReportedAccuracyQualityProvider`；逐 fix 优先；HDOP/卫星数兜底。
- **验证**：单测；灰度。

#### P6-T4 固件联调（≤30min）
- 新固件设备端到端；更新 D5-4 文档。
- **验证**：真实数据；报告。

---

## 3. 阶段出口与验证矩阵

| Phase | 编译 | 单元 | 集成（显式 target） | 前端 | 部署 | 用户验收 |
| --- | --- | --- | --- | --- | --- | --- |
| P1 | ✅ | ✅ | `FenceSiteMigrationIT` | — | dev | 表/约束核对 |
| P2 | ✅ | ✅ | `GpsAlertFlowTest` | ✅ | dev | 告警走查 |
| P3 | ✅ | ✅ | Provider/质量 | ✅ | dev | 质量页 |
| P4 | ✅ | ✅ | site/adjacency/归属 | ✅ | dev | 页面走查 |
| P5 | ✅ | ✅ | 反馈 | ✅ | dev | 反馈 |
| P6 | ✅ | ✅ | 固件 | — | dev | 固件联调 |

---

## 4. 灰度与回滚

- `farms.alert_mode` 默认 `LEGACY`；按 farm 切换。
- 切换前执行 spec §9.3 幂等 phase 映射；观察 24h。
- 回滚：`UPDATE farms SET alert_mode='LEGACY'`；不删列、不删数据。
- 监控：围栏告警量、误报复核率、consumer 延迟、迁移耗时。

---

## 5. 完成定义（DoD）

- 所有 Task 验证通过；失败集合未超出基线。
- `precheck-ci.sh` + 显式 target 的 `remote-integration-test.sh` 绿。
- dev 部署完成，用户集成测试通过。
- 每阶段 PR 合并到 master（不直推）。
- #78 更新实施记录；spec/plan 归档。
- 已知限制写入 spec §12。
- P6 未交付时 P1–P5 仍通过验收（accuracy 全 NULL 的降级用例）。

---

## 6. 开放项

1. ~~P4-T0 HTML 原型~~：已终审复跑 PASS，基线冻结。
2. **P6 研发确认**：D5-4 的 9 项。
3. **P3-T1b vendoring**：复制脚本还是只用默认 0.15g。
4. ~~P4-T7 审计~~：用户裁决结构化日志，不建 `audit_log` 表。
5. **P5-T6 反馈规则**：30% 阈值与 1.2 系数需用户确认。
6. **`fence_zones`/`ZONE_APPROACH`**：本议题不动，另立工单。
7. **P6 未交付兼容**：由 Auto Provider 保证；P1–P5 验收不依赖 P6。
8. **P2-T10a 原型**：`docs/prototypes/2026-12-08-fence-three-level-alert-prototype.html`，待用户确认后再实现 P2-T10 前端。

---

## 7. 第二轮复核修订记录（P-R1 / L1–L5）

| 编号 | 修订 |
| --- | --- |
| P-R1 | §0.4 + P1-T10：`--target` 分支清空 `GRADLE_PROPS`；P1-T8/P2-T12 验证 test-results XML |
| L1 | P1-T3a：active boundary → 自身 site；DISABLED boundary → 兜底 site |
| L2 | P2-T8 拆为 T8a i18n / T8b 推送；合并用 `alerts.last_pushed_at` 落库，不用内存缓存 |
| L3 | §2 标题改为“按 ≤30 分钟估算；验收以验证步骤为准” |
| L4 | P2-T11 措辞改为“P4-T6 联调接线，P2 阶段只预留接口” |
| L5 | P2-T10 完成后跑 `verify_claims.py` 复核前端行号 |
