# 实施计划：围栏预警试商用验证（issue #28）

| 项 | 值 |
| --- | --- |
| spec | `docs/superpowers/specs/2026-11-27-fence-validation-pilot-spec.md`（v2.1，已收口） |
| 高保真 | `docs/prototypes/fence-validation-pilot-prototype.html`（v2.1，8 屏） |
| 分支 | `feature/fence-validation-pilot`（从 master 拉，禁直推 master） |
| 规模 | 8 个 Task，串行；后端 6.5 + 前端 4 + 联调 1 ≈ **11.5 人日** |
| 执行方式 | 子智能体逐 Task 串行实施 → 主智能体评审 → 放行下一个；每 Task 必须先过本 Task 验证步骤 |

---

## 0. 前置与红线

1. **迁移与鉴权**：本 plan 获用户批准即视为对 Flyway 迁移（`V20261127100000`）与新增端点鉴权的编码授权；实施中若发现必须改 `shared/` 层，**停下来先问**。
2. **迁移一次成型**：T1 的 SQL 落库后不再修改（避免 checksum mismatch；改结构一律新增迁移）。
3. **不碰判定算法**：`FenceBreachDetector` 与 `GpsLogEventConsumer` 的判定分支保持原样，只在其告警创建处追加会话归属。
4. **测试基线**：后端全量有 19 个既有失败（14 Testcontainers + 5 `AlertReadStatusTest`），每 Task 只跑目标测试，判断是否新增失败。
5. **前端环境**：一律 `HOME=/private/tmp FLUTTER_SUPPRESS_ANALYTICS=true`（iOS 签名构建除外，本 plan 不涉及）。
6. **视觉保真**：每屏完成后截图与原型对比（颜色/间距/圆角/字号），偏差记录在 Task 交付说明里。
7. 每 Task 完成产物：改动文件清单 + 实际执行的命令与结果 + 截图（前端 Task）。

---

## Task 0 · 视觉保真准备（0.5 人日）

**目标**：把原型 `:root` token 落到 Dart 常量与 4 个基础组件，避免后续每屏各造一套。

**改动文件**
- 比对 `Mobile/mobile_app/lib/core/theme/app_colors.dart`、`app_spacing.dart`、`app_typography.dart` 与原型 `:root`；缺的常量就地补（不新建主题体系）
- 新增 `Mobile/mobile_app/lib/features/fence_validation/presentation/widgets/`
  - `validation_status_chip.dart`（验证中 / 通过 / 未通过 / 样本不足 / 强制开验）
  - `section_header.dart`（左侧 4px 主色竖条 + 标题 + 右侧动作）
  - `metric_cell.dart`（值 + 单位 + 门槛副文案 + 语义色）
  - `bottom_dock.dart`（吸底操作条，上边框 + shadow）

**实现要点**
- 色值一律引用 `AppColors`，禁止硬编码 HEX（原型是给对照用的）
- `metric_cell` 支持 `valueColor` 三态：达标 success / 未达标 danger / 中性 textPrimary

**验证**
```bash
cd Mobile/mobile_app && HOME=/private/tmp FLUTTER_SUPPRESS_ANALYTICS=true flutter analyze
```
- 临时预览页渲染 4 组件，截图与原型令牌表对比：主色 `#2F6B3B`、surface `#F8F6F0`、border `#D7D2C6`、圆角 12/16、间距 4/8/12/16/24/32
- **完成判据**：analyze 0 error；色值与原型一致；预览页截图留档

---

## Task 1 · 数据层（1 人日）

**目标**：迁移脚本 + 3 张表的实体/仓储，可读写。

**改动文件**
- `smart-livestock-server/src/main/resources/db/migration/V20261127100000__fence_validation_pilot.sql`
  - `fence_validation_sessions`（含 `participant_livestock_ids JSONB`）、`fence_validation_events`（含 `livestock_id`、`void_reason`）、`fence_validation_alert_reviews`
  - `alerts.validation_session_id` + 索引
  - `uq_fvs_active_per_farm` 部分唯一索引、`uq_fve_matched_alert`、`idx_fve_pending`、`idx_fve_livestock`
- `ranch/domain/model/`：`FenceValidationSession`、`FenceValidationEvent`、`FenceValidationAlertReview`（含状态枚举 `ValidationStatus`、`EventOutcome`、`L3Verdict`、`ReviewVerdict`）
- `ranch/infrastructure/persistence/entity/` + `repository/`：JPA 实体与 Spring Data 接口
- `ranch/domain/model/Alert.java` + `AlertJpaEntity.java`：加 `validationSessionId`

**实现要点**
- 实体字段类型与 DDL 严格对齐（JSONB → `@Column(columnDefinition = "jsonb")`；`TIMESTAMPTZ` → `Instant`；`NUMERIC(5,2)` → `BigDecimal`）
- `participant_livestock_ids` 用 converter 存 `List<Long>`
- 枚举用 `@Enumerated(EnumType.STRING)`，值域与 CHECK 一致

**验证**
```bash
cd smart-livestock-server && ./gradlew compileJava
./scripts/remote-integration-test.sh          # 借 123 Docker 跑 schema validate（本机无 Docker）
```
- **完成判据**：compileJava 通过；schema validate 通过（或本机 Testcontainers 可用时用 `./gradlew test --tests '*Schema*'`）；新旧迁移 checksum 无冲突

---

## Task 2 · 会话应用服务（2 人日）

**目标**：会话 CRUD + 就绪检查（硬/软门禁）+ 状态机 + 角色矩阵 + `GET /active`。

**改动文件**
- `ranch/application/dto/`：`FenceValidationSessionDto`、`ReadinessCheckDto`、`ActiveSessionDto`
- `ranch/application/service/FenceValidationApplicationService.java`
- `ranch/domain/service/FenceValidationReadinessChecker.java`（JTS 几何/面积/独立性 + 设备在线 + GPS CEP）
- `ranch/interfaces/FenceValidationController.java`（前缀 `/api/v1/farms/{farmId}/fence-validation`）
- `ranch/interfaces/FenceController.java`：加 `GET /active`（或放新 controller，最终以职责清晰为准）

**实现要点**
- 鉴权复用 `verifyFarmOwnership(farmId)`；写操作 `@PreAuthorize("hasAnyRole('OWNER','B2B_ADMIN')")`，登记/复核类 `hasAnyRole('OWNER','B2B_ADMIN','WORKER')`
- 就绪检查 5 项，GEOMETRY 含坐标系校验；`blocking` 硬/软见 spec §6.2；结果写 `readiness_snapshot`
- 状态机：DRAFT→READY（无硬项失败）→RUNNING→NATURAL→COMPLETED；PATCH 参数自动回 DRAFT；`start` 校验 READY + `uq_fvs_active_per_farm`
- 创建校验：fence 属于 farm、`participantLivestockIds` 非空且属于 farm

**验证**
```bash
cd smart-livestock-server && ./gradlew compileJava
./gradlew test --tests "com.smartlivestock.ranch.application.FenceValidation*"
```
- 部署 dev 后 curl 冒烟（真实 farmId/token）：
  - `POST /sessions` → 201 DRAFT；再建第二个 → 409 `FENCE_VALIDATION_ALREADY_ACTIVE`
  - `POST /sessions/{id}/readiness-check` → `items` 5 项带 `blocking`
  - 断网设备场景 → `blocked=false`，`start` 200（强制开验）
  - 自交围栏场景 → `blocked=true`，`start` 409
- **完成判据**：curl 四条全过；目标测试绿；无新增失败

---

## Task 3 · 事件与配对（2 人日）

**目标**：事件登记/作废 + `AlertCreatedEvent` 配对 + 超时扫描 + 结构性未报判定。

**改动文件**
- `ranch/application/service/FenceValidationEventService.java`
- `ranch/application/service/FenceValidationAlertMatcher.java`（AFTER_COMMIT 监听 + `REQUIRES_NEW`）
- `ranch/infrastructure/scheduler/FenceValidationTimeoutScanner.java`（`@Scheduled(fixedDelay=30_000)`）
- `ranch/domain/service/StructuralMissDetector.java`
- `GpsLogEventConsumer`：告警创建处追加会话归属（约 6 行，不改判定分支）

**实现要点**
- 配对：`source='RULE'` 过滤 → 牲畜在名单内 → 同窗口已有 HIT 则算重复 → `findPendingExit`（牲畜一致 + 时间窗）→ **条件更新** `WHERE outcome='PENDING'`，影响行数 0 视为被抢
- 作废：PENDING/MISS 操作员可作废；已 HIT 限 OWNER/B2B_ADMIN；`outcome='VOID'` + `void_reason`
- 超时：扫 `window_end_at < now() AND status='RUNNING'`；`enter-natural`/`abort` 前对 PENDING 强制跑一次
- 结构性判定：MISS 前查该 `livestock_id` 窗口内是否进过其它 ACTIVE 围栏 → `STRUCTURAL_MISS`

**验证**
```bash
./gradlew compileJava
./gradlew test --tests "com.smartlivestock.ranch.application.FenceValidationAlertMatcher*"
./gradlew test --tests "com.smartlivestock.ranch.domain.service.StructuralMissDetector*"
```
- 单测覆盖：窗口边界（早 1s / 晚 1s）、并发两告警抢一事件（条件更新返回 0）、DATAGEN 告警不配对、同窗口重复告警不计误报
- 部署后 curl：登记 EXIT → 造 BREACH 告警 → 事件变 HIT 且 `latencySeconds` 有值；不造告警 → 90s 后变 MISS
- **完成判据**：单测绿；curl 两条链路通；`GpsLogEventConsumer` diff ≤ 10 行

---

## Task 4 · 指标与报告（1.5 人日）

**目标**：8 指标 + 三态结论 + 报告 + CSV + 对比。

**改动文件**
- `ranch/domain/service/FenceValidationMetricsCalculator.java`
- `ranch/application/service/FenceValidationReportService.java`
- `ranch/application/dto/FenceValidationReportDto.java`
- 复用 `identity/application/DataExportApplicationService` 的 CSV 模式（同步流式 + 1 万行上限）

**实现要点**
- 全部指标限定 `source='RULE'`、`outcome != 'VOID'`；分母保护（<1、HIT=0 → INSUFFICIENT_SAMPLE）
- `days = max(1, ceil(observation_hours/24))`
- `conclusion_snapshot` 冻结 8 指标 + 门槛 + 未达标清单 + `datagenExcluded`
- CSV 超时/超限回退异步作业

**验证**
```bash
./gradlew test --tests "com.smartlivestock.ranch.domain.service.FenceValidationMetricsCalculator*"
```
- 单测用固定 fixture 断言 8 个指标数值（含全 MISS、全 STRUCTURAL、HIT=0 三种边界）
- curl：`GET /report` 200 且 8 项非空；`GET /report.csv` 200 且行数 = 1 + 明细数；`GET /sessions/compare` 逐项差值正确
- **完成判据**：单测数值与手算一致（±0.01）；CSV 可下载且列齐

---

## Task 5 · 前端列表 + 向导（2 人日）

**目标**：入口 + 会话列表 + 三步向导（选场地/参数+参与牲畜/就绪检查）。

**改动文件**
- `lib/app/app_route.dart`：3 条路由（`fenceValidation`、`fenceValidationDetail`、`fenceValidationCompare`）
- `lib/app/app_router.dart`：注册；**静态路由声明在 `/fence-validation/:sessionId` 之前**
- `lib/features/fence_validation/data/`（repository + api client，用 `farmGet/farmPost`）
- `lib/features/fence_validation/application/`（`FarmScopedAsyncNotifier`，`build()` 开头 `watchActiveFarmId()`）
- `lib/features/fence_validation/presentation/validation_list_page.dart`、`validation_wizard_page.dart`（PageView 3 步）
- `lib/features/pages/mine_page.dart`：业务管理分组加条目（门控含 WORKER）

**实现要点**
- 向导第 2 步含「参与牲畜」手动多选（至少 1 头）
- 就绪检查页：硬项失败整条阻断；软项失败显示「可继续，结果可能偏乐观」
- 跳围栏表单前暂存参数，返回恢复

**验证**
```bash
cd Mobile/mobile_app && HOME=/private/tmp FLUTTER_SUPPRESS_ANALYTICS=true flutter analyze && flutter test
```
- 内建浏览器走查：我的 → 围栏验证 → 新建 → 选场地 → 参数 → 就绪检查，截图与原型屏 1/2/3/4 对比
- **完成判据**：analyze 0 error；三屏截图与原型偏差（颜色/间距/字重）逐项说明

---

## Task 6 · 前端详情 + 对比（2 人日）

**目标**：过程 Tab（阶段条/轮次/事件流/地图/吸底）+ 报告 Tab（结论/8 指标/明细）+ 对比页 + 围栏徽标。

**改动文件**
- `.../presentation/validation_detail_page.dart`、`process_tab.dart`、`report_tab.dart`
- `.../presentation/validation_compare_page.dart`
- `lib/features/ranch/presentation/widgets/ranch_fence_tab.dart`：徽标 `验证中 · n/m` + 「定位精度 良好」

**实现要点**
- 吸底操作条：赶出/带回按 `bottom_dock` 组件实现；未 RETURN 时第二次 EXIT 长按确认
- 事件卡三态色条（HIT/MISS/RETURN）；MISS 可下钻 L3 复核
- 报告页 `forced=true` 显示「强制开验」角标；对比页显示变化表与条件不可比提示

**验证**
```bash
cd Mobile/mobile_app && HOME=/private/tmp FLUTTER_SUPPRESS_ANALYTICS=true flutter analyze && flutter test
```
- 内建浏览器截图对比原型屏 5/6/7/8
- **完成判据**：四屏截图保真说明；吸底条在长列表下行为正确（滚动时固定）

---

## Task 7 · i18n + 端到端（1 人日）

**目标**：中英双语齐套 + 全链路验收 A1–A17 + 视觉回归。

**改动文件**
- `lib/l10n/app_zh.arb` / `app_en.arb`：`fenceValidation*` 约 70 key
- 后端 `messages_zh.properties` / `messages_en.properties`：错误码文案

**验证**
```bash
cd Mobile/mobile_app && HOME=/private/tmp FLUTTER_SUPPRESS_ANALYTICS=true flutter gen-l10n && flutter analyze
```
- 内建浏览器完成 spec §10 的 A1–A17 逐条走查，截图留证
- 部署 dev：`cd smart-livestock-server && ./scripts/deploy.sh dev`，种子账号登录 200，前端 `main.dart.js` md5 一致
- **完成判据**：17 条验收全过（含强制开验 A2/A2b、来源隔离 A15、作废 A16、并发 A17）

---

## 验收映射

| 验收 | Task |
| --- | --- |
| A1 创建 / 409 | T2 |
| A2 软门禁可强制、A2b 硬门禁阻断 | T2 |
| A3 状态机 start | T2 |
| A4 配对 + 延迟 | T3 |
| A5 超时判漏 | T3 |
| A6 结构性未报 | T3 |
| A7 自然观察归属 + 复核 | T3/T6 |
| A8 结论与手算一致 | T4 |
| A9 CSV 导出 | T4 |
| A10 对比 | T4/T6 |
| A11 围栏徽标 | T6 |
| A12 角色矩阵 | T2/T5 |
| A13 牧场切换刷新 | T5/T6 |
| A14 i18n | T7 |
| A15 来源隔离 | T3/T4 |
| A16 事件作废 | T3 |
| A17 并发配对 | T3 |

---

## 风险与回滚

| 风险 | 应对 |
| --- | --- |
| 迁移在存量库执行失败 | 先 `./scripts/remote-integration-test.sh` 全新库验证；失败只允许新增修正迁移，不改已发布脚本 |
| AFTER_COMMIT 内写库丢失 | `REQUIRES_NEW` + 单测断言归属已落库（T3 用例） |
| 前端保真偏差累积 | 每 Task 截图对比，偏差写进交付说明，T7 统一回归 |
| 时间估算偏乐观 | T2/T3 为高风险项，若超时先保 A1–A7 主链路，A10/A15 细节可后补 |

**回滚**：`alerts.validation_session_id` 与 3 张新表均不影响既有读写；回滚 = 下线 3 条前端路由 + 停用 controller（迁移保留退档，`DROP TABLE` 单独走一次维护窗口）。
