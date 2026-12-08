# P1 实施评审 · 第二轮（PR #214 修复提交 efcbaff7）

- 评审对象：PR <https://github.com/aime4eve/smart-livestock/pull/214>
- 被评提交：`efcbaff7`（P1 评审修复），前一提交 `6225e7c7`（P1 主体）；base `master` `a08ed8ff`
- 分支：`feat/fence-three-level-alert`；worktree：`.worktrees/fence-three-level-alert`（HEAD = efcbaff7）
- 评审范围：仅 P1（围栏场区层次数据模型与迁移）；P2–P6 未实现不按「缺失功能」报缺陷
- 评审性质：只读评审，未修改代码、未 commit/push
- 结论：**通过（建议合并）** —— 上一轮 M1/M2/L1 已修复，无 blocker/high/medium；残留 low 已逐条跟踪

---

## 1. 独立验证记录（实际执行，非采信作者自述）

| # | 命令 | 结果 |
| --- | --- | --- |
| 1 | `./gradlew compileJava compileTestJava` | BUILD SUCCESSFUL（2m12s，仅既有 dep-ann 警告） |
| 2 | `./gradlew test --tests 'com.smartlivestock.ranch.interfaces.FenceControllerTest' --tests 'com.smartlivestock.ranch.infrastructure.persistence.mapper.DeviceGpsQualityMapperTest'` | BUILD SUCCESSFUL；`FenceControllerTest` 5 个嵌套类合计 **15/15** 通过、`DeviceGpsQualityMapperTest` **1/1** 通过（见下） |
| 3 | `./scripts/remote-integration-test.sh --target FenceSiteMigrationIT`（123 Docker） | BUILD SUCCESSFUL；`tests=1 skipped=0 failures=0 errors=0`，hostname `vm-172-22-1-123` |
| 4 | `./scripts/precheck-ci.sh` | **通过**（exit 0，预检全绿）：后端 `test -PexcludeIntegrationTests=true` 通过 + flutter analyze 通过 + flutter 全量测试 **1071 通过** |

test-results XML 实测数字（`build/test-results/test/*.xml`）：

| 类 | tests | skipped | failures | errors |
| --- | --- | --- | --- | --- |
| FenceControllerTest$FarmOwnershipGuard | 2 | 0 | 0 | 0 |
| FenceControllerTest$FenceResourceOwnershipGuard | 5 | 0 | 0 | 0 |
| FenceControllerTest$MethodSecurityGuard | 3 | 0 | 0 | 0 |
| FenceControllerTest$OwnerAllowed | 3 | 0 | 0 | 0 |
| FenceControllerTest$RequestValidation | 2 | 0 | 0 | 0 |
| DeviceGpsQualityMapperTest | 1 | 0 | 0 | 0 |

远程迁移 IT（123）XML：`tests="1" skipped="0" failures="0" errors="0"`，`timestamp="2026-12-07T16:59:58"`，`hostname="vm-172-22-1-123"`（本次实测，非缓存）。

> 本机无 Docker，`FenceSiteMigrationIT` 本地必然 skip；以 123 testbed 的远程 XML 为准。`--target` 分支（`remote-integration-test.sh:52` 已清空 `-PexcludeIntegrationTests=true`）使集成测试真正跑通。

---

## 2. 与上一轮 P1 评审（M1/M2/L1–L5）交叉核对

| 上轮编号 | 状态 | 证据 |
| --- | --- | --- |
| **M1**（gps_logs 30 天回退无夹具覆盖） | ✅ **已修** | `FenceSiteMigrationIT.java:57,85-88,110` 新增 `fallbackAnimal`（`insertLivestockWithoutPosition` → `insertDevice` → `insertInstallation` → `insertGpsLog(source='THINGSBOARD')`），断言 `siteOfLivestock(fallbackAnimal) == boundaryASite`。远程 IT 实测通过，证明 Java 回填的 `latestFix` 分支被真正执行 |
| **M2**（`sample_count/rest_sample_count` 缺默认值） | ✅ **已修** | `DeviceGpsQuality.java:17-18` 与 `DeviceGpsQualityJpaEntity.java:35,38` 均 `= 0`；`DeviceGpsQualityMapper.java:18-19,31-32` 增加 `null→0` 兜底；新增 `DeviceGpsQualityMapperTest` 覆盖插入/更新两条路径，实测 1/1 通过 |
| **L1**（快照脚本库名硬编码） | ✅ **已修** | `scripts/fence-site-migration-snapshot-check.sh:15-16` 改为 `DB_CONTAINER="${DB_CONTAINER:-sl-dev-postgres-1}"`、`DB_NAME="${DB_NAME:-smart_livestock}"`，可环境覆盖 |
| **L2**（N+1 `latestFix`） | ⏳ **已记录·有意延迟** | `V20261207100201__FenceSiteBackfill.java:138-140` 加注释说明一次性迁移、dev/test 量小、86/223 升级耗时由 P1-T9 实测。非修复，但已显式跟踪 |
| **L3**（postgres:16-alpine vs 生产 PG） | ⏳ **仍存在（low）** | 迁移均为标准 DDL，跨版本风险低；生产 PG 大版本仍未核对 |
| **L4**（GitLab 无 dind，迁移 IT 不进自动门禁） | ⏳ **已开工单** | 已建 GitLab 议题 **#90**（title「ci: 激活后端流水线并为迁移 IT 增加 dind 门禁」，state=opened，label=enhancement），目标覆盖「激活 server 流水线 + dind 两件事」 |
| **L5**（GitHub 零 check） | ✅ **已确认·非缺陷** | 见 §3 流程核对：GitHub CI 已删（#213），GitLab pipeline 1601 只跑 sandbox stub |

---

## 3. 流程 / P6 兼容 / 安全核对

### 3.1 GitLab 流水线实际状态

- 项目 `ci_config_path = None`（GitLab API 实测）→ **实际只跑仓库根 `.gitlab-ci.yml` 的 sandbox stub**。
- 根 `.gitlab-ci.yml`：`unit-test`（`echo sandbox-tests-ok`）+ `mr-gates`（`python .gitlab/ci/mr_gates.py`），无真实编译/测试。
- `smart-livestock-server/.gitlab-ci.yml` 存在完整 `build/test/docker/deploy` 四阶段，但**未被激活**（`ci_config_path` 未指向它）。
- pipeline 1601（ref `feat/fence-three-level-alert`，sha `efcbaff7`，source=push，status=success）：**仅 1 个 job** `unit-test | test | success`（即 sandbox echo），`mr-gates` 因非 MR 事件未跑。
- 结论：本提交在 GitLab 上没有跑任何真实编译/测试；真正常绿依赖 `remote-integration-test.sh`（本次已实测跑通迁移 IT）。**该 gap 已由议题 #90 显式跟踪**（覆盖「激活 server 流水线 + dind」），不重复上轮 L4。

### 3.2 P6 兼容

- `gps_logs.accuracy DECIMAL(6,2)`（`V3__create_iot_tables.sql:62`）**nullable**；`hdop/satellites` 尚未存在。P1 的 `latestFix` 查询只用 `latitude/longitude/recorded_at/source`，**不依赖 P6 字段**。✅
- `AutoDeviceQualityProvider`：**当前代码中不存在**（grep 无命中）。PR 描述里「AutoDeviceQualityProvider 逐设备/逐字段降级，P6 不交付不阻塞」属设计意图声明，非 P1 代码——列「无法验证断言」（见 §6），P4/P6 交付时再核，不报缺陷。

### 3.3 安全

- P1 未新增任何 `@RestController` / 端点（diff 中 `interfaces/` 下仅 `FenceControllerTest.java` 测试文件；无新增 `@GetMapping/@PostMapping` 等）。✅
- 迁移为纯 DDL/回填，无敏感数据、无默认凭据、无种子账号。✅

---

## 4. 迁移链与回填边界（复核对账）

- **顺序**：`100000`（sites + farms.alert_mode）→ `100100`（可空列）→ `100200`（SQL 回填）→ `100201`（Java 回填）→ `100300`（NOT NULL/复合 FK）→ `100400`（质量/反馈表）。可空列先行、回填后收紧，存量库不会因 NULL 中断 Flyway 链；Java 迁移在 SQL 回填之后、约束之前执行，依赖顺序正确。
- **Flyway 扫描**：`V20261207100201__FenceSiteBackfill.java` 位于 `package db.migration`，`application.yml` 的 `locations: classpath:db/migration` 同时扫 SQL 目录与 `db.migration` 包；**实证**：远程 IT 中 `fallbackAnimal` 走的是 Java 迁移独有的 `latestFix` 分支并断言通过，证明 Java 迁移确实被 Flyway 发现并执行。`bootJar` 内包含 `db/migration/*.class`（标准 Spring Boot 打包，类在 `src/main/java` 编译产物内）。
- **JTS 投影一致**：`toCoordinate(lng*111320, lat*111320)`（`V20261207100201__FenceSiteBackfill.java:257-259`）全迁移统一使用同一等距投影，`contains` 与面积排序在同一坐标系下进行，绝对面积不参与判定（注释已声明）。✅
- **幂等**：sub 仅在 `currentSiteId == fallback` 时才移动（`assignSubFences`，不覆盖用户值）；livestock 仅 `WHERE site_id IS NULL` 更新。✅
- **回填边界**（逐一核对，全部正确）：
  - DISABLED boundary → 不进入 step 2（仅 ACTIVE），落 `MIN(id)` 兜底 site；
  - DISABLED sub → 落兜底，Java 迁移不再移动（已非 fallback 的 sub 不动）；
  - 同 farm 同名 boundary → `#n` 去重（`100200` step 2 循环），IT 有「两个同名 boundary 得不同 site」断言；
  - 无 boundary 的 farm → 仅兜底 site，全部 fence/livestock 归兜底；
  - sub 落在所有 boundary 外 → `findFirst` 无命中，留在兜底；
  - 牲畜 7 天 `last_position` 新鲜 → 直接用；否则 30 天 `gps_logs` 回退（`latestFix`，`gl.source <> 'MANUAL_IMPORT'`、`removed_at IS NULL`、排除 0,0）；
  - 无任何位置 → `containingSite` 返回 null → 兜底 site。

---

## 5. 实体 / Mapper / DTO 对齐（AGENTS §5b.4）

- `DeviceGpsQualityJpaEntity.details`：`@Column(columnDefinition="jsonb")` + `@ColumnTransformer(write="?::jsonb")` ✅（读由 PG JDBC 原生返回 String，无需 read transformer）。
- NUMERIC 精度：`e_p50_m/e_p95_m` precision=8 scale=2 ↔ `NUMERIC(8,2)`；`snr_median` precision=4 scale=1 ↔ `NUMERIC(4,1)` ✅。
- TIMESTAMPTZ：`window_start/window_end/updated_at`、`alerts.last_pushed_at` 均为 `Instant` ↔ `TIMESTAMPTZ` ✅。
- NOT NULL 默认值：`sample_count/rest_sample_count` 实体 `= 0`（M2 修复）✅；`farm.alert_mode = "LEGACY"` 与 DDL DEFAULT 一致 ✅；`fence.alert_on_exit = false` 与 DDL DEFAULT 一致 ✅。
- CHECK 与实体一致：`chk_alerts_phase/confidence/quality_source`、`chk_dgq_confidence/source`、`chk_alert_feedback_verdict`、`chk_stationary_feedback_verdict` 均与 DDL 值域一致 ✅。
- Mapper 双向完整：`AlertMapper`/`FenceMapper`/`LivestockMapper`/`FarmMapper`/`DeviceGpsQualityMapper`/`SiteMapper`/`AlertFeedbackMapper`/`StationaryFeedbackMapper` 新字段双向映射无遗漏 ✅。
- DTO 增量**不破坏既有 JSON 消费方**：均为 record 末尾追加字段（`AlertDto` 追加 `source/phase/alertConfidence/qualitySource`；`FenceDto` 追加 `siteId/siteName/alertOnExit/smallFence/approachUsable`；`LivestockDto` 追加 `siteId/siteName`），JSON 消费方忽略未知字段，无破坏。
- `DeviceQualityDto.deviceQualityConfidence` 与 `AlertDto.alertConfidence` 命名已区分（后者在 `AlertDto`），符合 spec §3.3 的两套词汇表 ✅。
- 已知延迟（非 P1 缺陷）：`FenceDto.siteName` / `LivestockDto.siteName` 在 P1 恒为 `null`（`from()` 传 null），P2 填充 site 名称。

---

## 6. 无法验证的断言（单列）

| 断言 | 说明 |
| --- | --- |
| PR 描述「AutoDeviceQualityProvider 逐设备/逐字段降级」 | 代码中无该类（P4/P6 交付物），当前仅设计意图，无法验证 |
| PR 描述「可选 dev 快照 IT」 | `FenceSiteMigrationSnapshotIT` 为 opt-in（需 `-Dsnapshot.sql` 真实 dev dump），本次未跑（评审范围只要求 `--target FenceSiteMigrationIT`）；其覆盖的是存量库回填路径，建议合并前用真实 dump 跑一次 |

---

## 7. 结论

**通过，建议合并。** 上轮 medium（M1/M2）与 low（L1）均已修复并经实测验证；L2 已显式记录延迟到 P1-T9 实测，L3/L4 由低优先级跟踪（L4 已开工单 #90）。本次未发现新引入的 blocker/high/medium 缺陷。

合并前建议（不阻断）：
1. 用真实 dev 快照跑一次 `FenceSiteMigrationSnapshotIT`，补上「存量库回填」这条路径的实测证据（当前只有全新库路径实测）。
2. 收尾确认 precheck-ci.sh 结果（19 个既有失败基线内是否新增失败）。

> 注：本文档为代码评审，非操作指引；文中 `sample_count`、`FenceSiteMigrationIT`、`AutoDeviceQualityProvider` 等为代码标识符/类名，非界面文案。
