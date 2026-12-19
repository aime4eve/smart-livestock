# 标定生命周期与 E 时间语义 实施计划（T0–T17）

> 状态：**v1.3（第三轮联合评审 P1×2/P2×4/P3×2 已回填，待批准执行；spec v1.3 已批准基线上的增补）**（v1.0 → v1.1：plan 评审 ISS-01～ISS-09 全部回填——2 major + 7 minor，无异议保留项；specCoverage 五处漏项分别落 T1/T6/T9/T11/T15，Task 总数不变）。
> v1.3 变更（2026-12-20 第三轮联合评审回填 8 项：P1-1 T7 放行分支显式接入 `AppResourceOwnershipGuard.requireDeviceInTenant(deviceId)` + 验证补"跨租户 403（requireDeviceInTenant 生效）+ 平台管理员旁路"断言；P1-2 T5 补"未标定 EUI 经 W2 无牛 provision 入库 → A2 会话标定 → 带牛 provision 成功"全链集成测试 + T14/T15 各加无牛 provision 入口可发现性待人工走查；P2-1 T3 markTrustStart 判别逻辑改写——先 SELECT 判行存在（INSERT / UPDATE / 幂等 no-op 三分支）+ 已存在行重绑幂等单测；P2-2 T8 删去 :142 引用（candidates() 非 E 源，列入 T8/T9 豁免清单）；P2-3 T6 A6 显式支持置 NULL 清除 + 单测；P2-4 T6 与头部 OQ8 权限口径统一为类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`（不授 B2B_ADMIN）；P3-1 T2/T3 定向 INSERT 带 ON CONFLICT (device_id) DO NOTHING 防 recomputeAll 竞态；P3-2 为 spec §3.3 补键，plan T1 已有该键无 plan 改动）。
> 依据：spec v1.3（`docs/superpowers/specs/2026-12-19-calibration-lifecycle-e-semantics-spec.md`，已批准基线上的增补，三轮评审回填）。
> 惯例范本：`docs/superpowers/plans/2026-12-18-device-static-calibration-plan.md`（T0–T17 结构）。
> OQ 取值：按 spec §7 建议默认值执行（OQ1=方案 A、OQ2=一次性校验、OQ4=人工 admin API、OQ5=不处理恶化向、OQ6=半开桶、OQ11=重绑不重置、OQ12=最小租户口径、OQ8=独立 admin 端点+类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`+审计必填（第三轮评审 P2-4 更正：仓内无"超管"角色，不授 B2B_ADMIN——**由 T6 承载实现**，评审 ISS-01 回填））；用户批准 plan 时若推翻某条 OQ，仅调整对应 Task，不影响整体结构。
> 执行准则（AGENTS 2026-09-29 裁决）：子智能体**串行**逐 Task 实施，每 Task 先过本计划验证步骤再进下一个；主智能体逐 Task 评审（对照 spec 验收、AGENTS 规范、lessons-learned）；T16 主智能体内建浏览器端到端走查后才收尾部署。
> 分支：`feat/calibration-lifecycle-e-semantics`（自 master 拉出；**master 禁直推**，最终走 MR）。涉及 Flyway/实体/装配改动 → 全量 precheck + 远程集成测试（硬门槛）。
> **上下文启动验证条款（!115 事故教训，硬性）**：凡涉 Spring 装配的 Task（新 Bean/Port/适配器、构造器注入、properties 绑定——T1/T2/T3/T5/T6/T7/T9/T11/T12），验证必须含**全上下文启动证据**，二选一：`./scripts/remote-integration-test.sh`（123 testbed 借 Docker 跑上下文类测试）或部署 dev 冒烟（`/actuator/health` 502→401 轨迹 + 种子账号登录 200）；**禁止以 excludeIntegrationTests 方式排除上下文类测试**。不涉装配的 Task 在验证步骤中显式注明"不涉装配"。
> 服务端每 Task 完成即跑目标单测 + `./gradlew compileJava`；前端每 Task 完成 `flutter gen-l10n` + `flutter analyze` + 相关 widget 测试。

## Task 0 · 视觉保真准备（feature 流程硬性步骤）

- 本期前端改动为**引导性 UI**（徽标/引导条/总览过滤变化），**沿用 #141 已锁定设计令牌**：`docs/prototypes/2026-12-18-device-static-calibration-tokens.md`（颜色/圆角/阴影/字号对照表）——不新造令牌；如走查时发现缺口，先补令牌表再写组件。
- 产出 i18n 键清单：`calibrationStatus*`（四态徽标）、`deviceCalibrationRequired`（透出后端 i18n，前端不重复定义文案）、TB 向导引导步 `calibrationGuide*` 前缀，中英 arb 骨架（`Mobile/mobile_app/lib/l10n/app_zh.arb` / `app_en.arb`）。
- 产出：`docs/prototypes/2026-12-19-calibration-lifecycle-tokens.md`（沿用声明 + 新增键对照表）。
- 验证：`cd Mobile/mobile_app && flutter gen-l10n` 零缺失；新增键中英对齐。
- 依赖：无。估时 0.5 天内。

## P1a · 服务端（T1–T13）

### Task 1 · 配置基座（键全量就位，默认值=现状行为）

- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/quality/GpsQualityProperties.java`：新增字段 `calibrationRadiusM=50`、`staticWindow`（嵌套：`maxWindows=8`、`maxAgeDays=7`、`changepointK=3`、`changepointRatio=0.5`）、`gnssTierMinFrames=1`、`gnssOnlyFilter=false`、`eWindowSemantics="rolling"`；
- 新增 `ranch/application/quality/CalibrationProperties.java`（`@ConfigurationProperties(prefix = "smartlivestock.calibration")`，前缀已核实空闲）：`enforceBeforeInstall=false`、`sessionValidityDays=30`（OQ7 可配化载体）、`locatingDeviceTypes=[TRACKER]`（绑定校验定位类型白名单——spec §1.3 规则 1「白名单可配」的配置键载体，评审 ISS-08 回填；T3 消费）；
- `src/main/resources/application.yml`：`smartlivestock.gps-quality:` 块（:177 起）补齐新键与默认值（**键前缀必须完整，配错层级=开关默认值失效，见 spec §3.3 警示**）；`smartlivestock.calibration:` 新块（含 `locating-device-types`，ISS-08）；
- 边界：**本 Task 只加键不改行为**——所有新键默认值下任何消费方读到均产生与现状一致的结果；`CALIBRATION_RADIUS_M` 常量暂不动（T12 处理）；application.yml :188 "charged" 措辞暂不动（T12 同步清理）。
- 验证：`./gradlew compileJava`；配置绑定单测（默认值断言：radius=50、N=8、K=3、ratio=0.5、maxAge=7、tier-min=1、gnss=off、semantics=rolling、enforce=off、validity=30、locating-types=[TRACKER]）。
- **上下文启动验证：是**（新增 properties Bean）→ remote-integration 或部署前冒烟。
- 依赖：无。估时 0.5 天内。

### Task 2 · Flyway M1–M4 迁移 + effective_since 定向写保护

- 迁移（编号建议 `V2026121920xx` 序列，单事务、纯增量）：
  - **M1**：OQ1 方案 A → **无迁移**；若用户裁决方案 B → `ALTER TABLE device_calibration_sessions ALTER COLUMN farm_id DROP NOT NULL`（回滚前须确认无 NULL 行）；
  - **M2**：`device_calibration_sessions` 加 `invalidated_at TIMESTAMPTZ`、`invalidation_reason VARCHAR(30)` + CHECK 四值（HARDWARE_SWAP/FIRMWARE_UPGRADE/LOCATION_PARAM_CHANGE/MANUAL）；
  - **M3**：`device_gps_quality` 加 `effective_since TIMESTAMPTZ`（可空）；
  - **M4**（本期拍死，评审 ISS-06）：**不建** `gnss_link_tier` 列、走运行时判定（与 spec §3.1 M4 行「若本期用运行时判定可不建」一致；分档规则见 T11，**原「T11 决定」悬置消除**）——若 C2 预留后续启用物化列，彼时 plan 另行补迁移 + 实体字段（Hibernate validate 对齐）并重过硬门槛（remote-integration）。
- JPA 实体：`ranch/infrastructure/persistence/entity/DeviceCalibrationSessionJpaEntity.java`（M2 两列）、`DeviceGpsQualityJpaEntity.java`（M3 列，注释照 `threshold_override_m` 先例 ：43 明示"仅定向写、整行保存不携带"）；
- **定向写保护（评审 ISS-02，硬约束）**：
  - `ranch/infrastructure/persistence/SpringDataDeviceGpsQualityRepository.java`：新增 `@Modifying` 定向 `updateEffectiveSince(deviceId, instant)`（照 `updateThresholdOverride` :28–31 先例）；
  - `ranch/infrastructure/persistence/JpaDeviceGpsQualityRepositoryImpl.java`：暴露定向写 + "影响行数=0 时定向 INSERT 最小行（补齐 NOT NULL 列默认值）"——定向 INSERT **带 `ON CONFLICT (device_id) DO NOTHING`**（第三轮评审 P3-1：防与 03:20 `recomputeAll()` 整批单事务竞态撞唯一键导致整批回滚）；行存在性判别顺序见 T3 markTrustStart（P2-1：先 SELECT 判存在再选 INSERT/UPDATE/no-op，不得以"影响行数=0"直接回退 INSERT）；
  - `ranch/infrastructure/persistence/mapper/DeviceGpsQualityMapper.java`：`updateEntity`（:36）**不拷贝** effective_since，注释按 threshold_override_m 同款明示豁免；recompute 构建的 domain 对象**不含**该字段。
- 会话仓储失效条件（评审 S1）：`ranch/domain/repository/DeviceCalibrationSessionRepository.java` 的 `findTopByDeviceIdAndStatusOrderByEndedAtDesc`（:26）查询签名加 `invalidated_at IS NULL` 条件（改方法名或 `@Query` 显式化，调用方 `StaticErrorResolver.java:82` 与绑定校验同源更新）；存量调用处逐一核对（grep 该方法名）。
- 边界：不动 `device_calibration_sessions` 既有列语义与 status CHECK；不动 `devices.status` 状态机；**window_start 真实窗下界改造不在本 Task**（T9）；`StaticErrorResolver` 只随查询签名更新调用，失效判定细节不在此处。
- 验证：Testcontainers 迁移测试（全新库 Flyway 跑通 + Hibernate validate，#20）；**定向写保护单测**（写 effective_since → 跑单设备 recompute 与 `recomputeAll` 各一次 → 断言列值不变）；失效条件单测（invalidated 会话不被 findTop 命中）；存量库 checksum 不破坏（只加列）。`./gradlew compileJava` + 目标单测。
- **上下文启动验证：是**（实体/仓储变更）→ **必跑** `./scripts/remote-integration-test.sh`（涉迁移/实体，硬门槛）。
- 依赖：T1（无强依赖，可并行，但串行纪律下随后）。估时 0.5–1 天（上限：M2+M3+定向写+失效条件四件）。

### Task 3 · CalibrationQueryPort + ranch 适配器 + 绑定校验组件

- 新增 Port：`iot/domain/port/CalibrationQueryPort.java`（依赖方向 ranch→iot 单向，照 `CalibrationWritebackPort` 先例）：
  - 读：`hasValidCalibration(deviceId)`（存在性判断，不重算 E）、`calibrationStatus(deviceId)`（VALID/EXPIRED/INVALIDATED/MISSING + lastSessionAt/eStaticSource）；
  - 写：`markTrustStart(deviceId, instant)`（评审 ISS-03 写方向补齐）。
- 新增 ranch 侧适配器：`ranch/infrastructure/acl/CalibrationQueryAdapter.java`（实现上述，照 `RanchQueryPortImpl`/`CalibrationWritebackAdapter` 组织方式）：
  - `hasValidCalibration`：最新 COMPLETED 会话（**已带 invalidated 排除的仓储方法**，T2）+ `ended_at ≥ now − sessionValidityDays`（读 CalibrationProperties，替代硬编码口径的调用侧）+ `e_p90` 非空；
  - **同源约束（评审 ISS-05）**：`StaticErrorResolver.SESSION_LOOKBACK`（`StaticErrorResolver.java:47-48` 硬编码 30）的新鲜度判定**本 Task 同改读** `CalibrationProperties.sessionValidityDays`（单一口径，默认 30 行为不变；`SESSION_LOOKBACK` 常量删除、留注释指向配置）——否则配置改值后出现「绑定认 45 天前会话、E 不认（跌 MODEL_DEFAULT）」的双口径静默漂移；
  - `markTrustStart`（判别逻辑第三轮评审 P2-1 改写）：**先 SELECT 判行存在**——行不存在 → 定向 INSERT 最小行（**ON CONFLICT (device_id) DO NOTHING**，防与 recomputeAll 批事务竞态撞唯一键，第三轮评审 P3-1 一并落）；行存在且 `effective_since` 非 NULL → 幂等 no-op（重绑不重置，ISS-05——原"仅 NULL 时写入 + 影响 0 行回退 INSERT"的字面组合在解绑→再绑路径必撞主键冲突、`install()` @Transactional 整体回滚绑定 500）；行存在且 NULL → 定向 UPDATE 写入。钳位不变：**下界** `≥ 2026-12-18 12:00 UTC`（`V20261219100000` 生效时刻）+ **上界** `≤ now`（S4）。
- 新增绑定校验组件：`iot/application/CalibrationGateService.java`（或按既有命名惯例落位）：单一组件三路复用（§1.3）——设备类型白名单（读 `CalibrationProperties.locatingDeviceTypes`，默认 `TRACKER`——T1 配置键，评审 ISS-08；OQ10 EAR_TAG 型号待验证，型号能力表核实后**改配置即生效、不改码**）+ `hasValidCalibration` 存在性判断；读 `CalibrationProperties.enforceBeforeInstall`，**off 时直接放行**。
- 边界：iot 层不 import ranch 任何类（只经 Port）；不实现失效登记（T6）；不动 `CalibrationSessionService` 现有会话流。
- 验证：适配器单测（valid 四态矩阵：有效/过期/失效/缺失；markTrustStart 三钳位 + 判别三分支语义——行不存在 INSERT / 行存在且 NULL UPDATE / 行存在且非 NULL 幂等 no-op，**含已存在行重绑幂等单测**，第三轮评审 P2-1）；校验组件单测（白名单内外、白名单改配生效、开关两态）；resolver 新鲜度单口径单测（`sessionValidityDays` 改值后新鲜度边界随之移动、`SESSION_LOOKBACK` 无残留引用——ISS-05）；`./gradlew compileJava`。
- **上下文启动验证：是**（新 Port+适配器 Bean 装配）→ remote-integration。
- 依赖：T2（仓储失效条件 + 定向写）、T1（CalibrationProperties）。估时 0.5 天。

### Task 4 · A2 绑前会话放行 + 租户从属校验（OQ1 方案 A）

- `ranch/application/quality/CalibrationSessionService.java`：
  - `requireCalibratableDevice`（:328–336）拆分——ACTIVE 必查保留；活跃安装检查改为**可选**：`source == RANCHER_SESSION` 时未绑定 ACTIVE 设备放行，admin 回写路径（ADMIN_SESSION）维持现逻辑不动；
  - farm 归属方案 A：未绑定设备会话 `farm_id` 落请求路径 farmId（无迁移）；绑定校验不比对会话 farm 与绑定 farm（换牧场标定→另一牧场绑定不阻断）；
  - **租户从属校验（评审 ISS-08，最小口径 OQ12）**：会话创建时校验设备所属租户 = 路径 farm 租户——经既有查询端口补设备租户读取（`ranch/infrastructure/acl/IoTQueryPortImpl.java` 补读操作；现 `findDeviceLifecycleStatus` :328 是裸 findById 无租户过滤）。
- 边界：不动会话锚尺分离计算、finish 409 规则、离圈自动 ABANDONED、TTL（#141 已上线语义）；不动 admin 回写跳过逻辑（`CalibrationWritebackAdapter.java:76–83,145–151`）。
- 验证：单测——未绑定 ACTIVE 设备创建会话成功且 farm_id=路径值；跨租户设备创建被拒（错误码/双语 message）；ADMIN_SESSION 未安装设备行为与现状一致（回归）；已绑定设备创建不受影响。
- **上下文启动验证：是**（服务方法与查询端口变更）→ remote-integration。
- 依赖：T2（会话表列在位，farm_id 方案 A 无迁移）；T3 不强依赖。估时 0.5 天。

### Task 5 · A1 三路绑定校验挂载 + markTrustStart 接通 + 错误码/i18n

- 三路写入点（grep 证实全仓仅此三处 `new Installation(`）经 `CalibrationGateService` 挂同一校验（ACTIVE 校验后、写安装前）：
  - **W1** `iot/application/InstallationApplicationService.java`（`install()` :36–57，new Installation :53）；
  - **W2** `iot/application/TbDeviceProvisioningService.java`（`provision()` :305–317，new Installation :309；在 INVENTORY 自动 activate 之后、建安装之前）；
  - **W3** `iot/application/DeviceHubProvisioningService.java`（`persistProvisionedDevice()` :222–231，new Installation :225）；
- **markTrustStart 接通**：三路安装保存成功后调用 Port 写操作（§2.1 写者 1；仅 NULL 写入 + 钳位在适配器内，T3）；
- 失败语义：`shared/common/ErrorCode.java` 新增 `DEVICE_CALIBRATION_REQUIRED`（409 STATE_CONFLICT 族，实现时对齐现有习惯）+ `messages_zh.properties` / `messages_en.properties` 新增 `error.deviceCalibrationRequired` 双语（zh 参考 ：535 deviceNotActiveForInstall 邻域措辞）；
- 边界：开关 `enforceBeforeInstall` **默认 off，off 时三路行为与现状逐字一致**（灰度载体）；**不动** `TbDeviceProvisioningService.importDevices`（:133–144 只激活不建安装，批量置 ACTIVE 是合法中间态，spec §1.3 已表态）；不动引擎与告警判定。
- 验证：**三路各一条集成测试**（Testcontainers 或远程 testbed，验收 1）：未标定 ACTIVE TRACKER 绑定失败 + 错误码/双语文案正确；已标定设备三路成功（验收 1 后半）；类型豁免（CAPSULE 绑定成功不报错，验收 2）；开关 off 三路与现状一致；markTrustStart 在三路绑定后落值断言（验收 5 重绑不重置前半：解绑→再绑保留原值）；**无牛 provision 全链集成测试（第三轮评审 P1-2）**：未标定 EUI 经 W2 无 livestockId provision 入库 → A2 会话标定 → 带牛 provision 成功（防 enforce=on 死锁的正向逃生链路——gate 409 会连事务内自建设备行一起回滚，无此链路则 W2/W3 新设备彻底卡死）。
- **上下文启动验证：是（最高优先）**——三处构造器注入 GateService/Port，**正是 !115 事故模式（多构造器无 @Autowired）**：必须 remote-integration **加**部署 dev 冒烟双证据。
- 依赖：T3（组件+Port）、T1（开关）。估时 0.5–1 天。

### Task 6 · A5 admin 失效登记 + A6 手动信任起点 + OQ8 强制绑定豁免通道

- 新增端点：`POST /admin/devices/{deviceId}/calibration/invalidation`（落 `iot/interfaces/admin/` 或按既有 admin 控制器组织），body `{reason, operator}`（reason 四值校验；operator 审计必填，评审 S7；**权限 = 类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`**（第三轮评审 P2-4，OQ8 口径——照 `DeviceAdminController.java:29` 先例，仓内无"超管"角色，`AdminControllerPreAuthorizeCoverageTest` 守护；**不授 B2B_ADMIN**；若未来需要租户级管理员则必须 in-body device 归属校验（requireDeviceInTenant 模式））；
- 语义：**失效范围 = 该设备全部 COMPLETED 会话**（评审 S2：仅失效最新一条会让次新会话回落优先级 1）→ 批量写 `invalidated_at` + `invalidation_reason`；联动写 `effective_since = 事件时刻`（经 T2 定向路径 + 双向钳位）；写审计日志；触发该设备 `recompute(deviceId)`（resolver 顺位下落 CALIBRATION_POINT → P6 → MODEL_DEFAULT 可观测）；
- A6：admin 手动信任起点设置端点（并入 A5 端点 `effectiveSince` 可选字段或独立端点，实现时定，倾向独立 `PUT /admin/devices/{deviceId}/trust-start` 语义更清）；同走定向路径 + 双向钳位（上界 ≤now 请求校验挡在写入前，S4；下界 ≥2026-12-18 12:00 UTC）；**显式支持置 NULL（清除）**（第三轮评审 P2-3——请求不传/显式传 null 即清空 effective_since，照 `updateThresholdOverride`「A null clears the column」先例；作为 spec §4.3 回退通道：灰度期 A6 误设过近起点后可经此恢复，三开关切回无法剪除该值）；
- **OQ8 强制绑定豁免通道（评审 ISS-01，plan 头部 OQ8 取值的实现落点——spec §1.7 + §3.2 A1 行「admin force 通道见 OQ8」）**：新增 `POST /admin/farms/{farmId}/installations/force`（与 A5/A6 同族 admin 控制器），body `{deviceId, livestockId, operator, reason}`——operator/reason **审计均必填**（缺一 400）+ 写审计日志；**角色校验 = 类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`**（其余角色 403；第三轮评审 P2-4——仓内无"超管"角色，**不授 B2B_ADMIN**；若未来授租户级管理员必须 in-body device 归属校验，requireDeviceInTenant 模式）；复用 W1 写安装路径但**仅豁免 `CalibrationGateService` 一项**（设备 ACTIVE / 无活跃安装 / 牛无同类型活跃安装等既有校验全保留）；**强制绑定不产生有效标定**——仅越过校验，绑定后设备 `calibrationStatus` 仍 MISSING/EXPIRED（spec §1.7 明示语义）；markTrustStart 随绑定成功照常落值（§2.1 写者 1「绑定成功」语义与标定无关；若评审对强制绑定是否落信任起点有异议，先回 spec 消歧再动码）；
- 边界：不做固件版本 diff / 硬件序列号自动监听（OQ4，P2 候选）；不删除任何会话行（失效≠删除）；M4 已由 T2 拍死本期不建列（ISS-06），本 Task 无列操作。
- 验证：单测——A5 后未满 30 天会话**全部**失效（含次新会话，验收 4② resolver 跌落断言）；钳位两向（未来时刻 400、早于下界被钳位）；operator 缺失 400；重算触发；A6 设值后滑窗/点检测样本下界变化（与 T8 联测亦可）；**A6 置 NULL 清除单测（第三轮评审 P2-3）**：设值 → 置 NULL → 断言列回 NULL 且 E 计算回退现行为（回退通道可走通）。i18n 错误键双语。**强制绑定集成测试（ISS-01）**：未标定 TRACKER 经 force 端点绑定成功且其 `calibrationStatus` 仍 MISSING（「不产生有效标定，仅越过校验」断言）；非 PLATFORM_ADMIN 角色 403（**含 B2B_ADMIN 亦 403**——第三轮评审 P2-4 口径）；operator/reason 缺失 400；审计日志落值断言。
- **上下文启动验证：是**（新控制器/服务 Bean）→ remote-integration。
- 依赖：T2（列+定向写）、T3（适配器钳位路径复用 + Gate 豁免对象）。估时 0.5–1 天（ISS-01 增补强制绑定通道）。

### Task 7 · A7 未绑定读取放行 + A3 列表 calibrationStatus + A4 preflight

- **A7**：`ranch/interfaces/DeviceQualityController.java`（`deviceQuality` :42–53）——仅放行 `installedSignals()` 过滤（:74），放行分支**显式接入 `AppResourceOwnershipGuard.requireDeviceInTenant(deviceId)`**（评审 S6：放行安装过滤 ≠ 放行租户过滤；第三轮评审 P1-1 升级——现行唯一租户校验就是 installedSignals 过滤本身，无 farmId 即无校验，跨租户枚举可读他租户设备；`iot/interfaces/support/AppResourceOwnershipGuard.java:42` 现成组件，含平台管理员旁路）；设备存在、ACTIVE、定位白名单类型即返回 quality 行（无行设备 404 保留）；**`/farms/{farmId}/gps-quality` 维持仅已安装设备不变**；夜间 `recomputeAll()` 维持仅遍历已安装（`DeviceGpsQualityRecomputeService.java:38`，勘误口径——未绑定设备 quality 行仅由会话完成同步 recompute 与 A5/A6 创建/刷新）；
- **A3**：设备列表端点（`iot/interfaces/DeviceController.java`，`/farms/{farmId}/devices`）响应加 `calibrationStatus`（四态 + `lastSessionAt` + `eStaticSource`），推导经 `CalibrationQueryPort.calibrationStatus`（从会话表推导，天然覆盖未绑定设备）；
- **A4**：`iot/application/TbDeviceProvisioningService.java` Preflight record（:541）加 `calibrationStatus` 字段（赋值经 Port）。
- 边界：不动三层查询 API（#141 T10 产物）；不动 farm 级列表过滤；**遗留项 A3（M1 拉取侧 404 优化）在本 Task 只完成服务端放行部分，前端过滤移除归 T15**。
- 验证：单测——未绑定已标定设备 `GET /devices/{deviceId}/gps-quality` 200 且含质量行（验收 11 服务端半）；跨租户设备 403/404（S6 断言，加显式测试；**第三轮评审 P1-1 升级**：断言 403 由 `requireDeviceInTenant` 生效产生——A7 放行分支接入后跨租户枚举被租户防线拦截，**含平台管理员旁路断言**：PLATFORM_ADMIN 可读他租户未绑定设备、普通租户账号 403）；列表四态推导正确（各造一行夹具）；preflight 字段透出。
- **上下文启动验证：是**（控制器/record 变更）→ remote-integration。
- 依赖：T3（Port 读操作）。估时 0.5 天。

### Task 8 · effective_since 剪除接线（三源下界 + window_start 真实窗）

- 样本查询下界 `max(effective_since, now − 窗长)` 落到三个 E 源（独立于 `e-window-semantics` 开关，rolling/sliding 均生效，ISS-04）：
  - rest 帧滑窗查询调用侧：`ranch/application/quality/HistoricalRestQualityProvider.java`（**仅 estimate() :77** 调 `findRestFrames` 的 from 参数改下界；第三轮评审 P2-2 删去 :142——:141-142 在 `candidates()`（静置确认消费者，**不是 E 源**）内，与 T9 边界、验收 9 逐字段一致要求不能同时成立）；
  - 点检测：`ranch/application/quality/CalibrationPointStaticSource.java`（近点计数窗口下界）；
  - P6：`ranch/application/quality/ReportedAccuracyStaticSource.java`（:48 采样下界，7d ∩ effective_since）；
- `DeviceGpsQualityRecomputeService.java`：`window_start` 从装饰性 `now−30d`（:83–84，R8）改写真实估算窗下界（真实起点 = `max(effective_since, 窗集最老合格窗起点)`，窗集构成随 T9/T10 落地后本改造的取值源就位——本 Task 先落写入口径与 effective_since 分量，窗集分量 T9 补齐并在其验证清单**双分量复验**，评审 ISS-02）；
- 边界：**不动** `CalibrationSessionService.java:170` 会话完成同步 recompute 载体；不动 `iot/infrastructure/persistence/SpringDataDeviceTelemetryLogRepository.findRestFrames` 查询本体签名（下界在调用侧传参实现）；CALIBRATION_SESSION 锚定窗不受 effective_since 影响（spec §2.6 注）；**candidates()/静置确认链路列入豁免清单**（`HistoricalRestQualityProvider.candidates()` :141-142 零改动——逐字段一致要求维持，同 T9 边界与验收 9，第三轮评审 P2-2）。
- 验证：**验收 5 夹具**——"起点前大误差帧 + 起点后良好帧"，E 只反映起点后（rolling 模式即测，不依赖 sliding）；定向写保护复测（T2 用例在接线后复跑）；钳位（T6）与三源下界联测；`window_start` 落真实下界断言。
- 上下文启动验证：否（既有 Bean 内逻辑，装配不变）——显式注明；但**涉 E 数值语义，部署 dev 后以 307@`0fba16` / 512@`0fb98e` 真实数据抽查**。
- 依赖：T2、T5（重绑不重置断言依赖 markTrustStart 接通）、T6（写者就位才有值可剪）。估时 0.5 天。

### Task 9 · 滑窗 §2.2（N 合格窗 + maxAge + 半开桶 + 总开关）

- `HistoricalRestQualityProvider.java`：窗口集从纯 30 天日历窗（LOOKBACK :48）改为**最近 N 合格窗 + maxAge 停止收集**（N/maxAge 读 T1 配置）；合格判定沿用 ≥5 帧 + stepUnchanged + P90≤100m + motion≤0.15g（:49–54,92–98）**不动**；输出仍跨窗中位数（#141 D1 语义不变）；
- **点检测同步**：`CalibrationPointStaticSource.java` `staticMinFrames=20` 计数从滚动 30 天累计（:81–83）改滑窗范围内计数（R4）；
- **P6 同步收窗**：`ReportedAccuracyStaticSource.java` 7 天窗叠加下界（T8 已落）+ GNSS-only 过滤**不在本 Task**（T11）；`p6Enabled=false` 不变；
- **半开桶策略（OQ6 建议）**：起点所在桶起点前帧剔除、桶内剩余帧参与"≥5 帧"判定；
- **总开关接线**：`eWindowSemantics=rolling` → 走现行 30 天日历窗（**行为与现状逐字一致**）；`sliding` → 新窗口集（§4.2 灰度载体）；
- 边界：**不动** 2h 桶 UTC epoch 对齐（`HistoricalRestQualityProvider.java:84,148`、`CalibrationPointStaticSource.java:76–78`）；不为凑数放宽合格线；`candidates()`/静置确认链路零改动（#141 B1 约定，逐字段一致要求维持——验收 9；第三轮评审 P2-2 复核维持，T8 下界落点已剔除 candidates()）。
- 验证：**验收 6 夹具**——30 天前若干大误差合格窗 + 近期良好窗：rolling 下 E 被抬高（现状复现）、sliding 下 E 只取最近 N 窗；**window_start 双分量复验（评审 ISS-02，验收 6 末句）**：sliding 模式断言 `window_start = max(effective_since, 窗集最老合格窗起点)` 双分量齐备（含 `effective_since=NULL` 时仅窗集分量的退化态）——窗集分量由本 Task 落地，T8 阶段的单分量断言在本清单复跑；**验收 9 断言**——`candidates()`/`StationaryFeedbackService` 输出与改动前逐字段一致（夹具回归）；半开桶边界单测（起点落桶中/桶界两态）；开关 rolling 两态逐字一致断言。
- **上下文启动验证：是**（properties 注入 Provider/Source 构造器——静态引用转实例读取）→ remote-integration。
- 依赖：T1（配置）、T8（下界口径）。估时 0.5–1 天。

### Task 10 · 变点规则 §2.3（最近 K 窗政权切换）

- 在 T9 窗口集之上（建议落 `HistoricalRestQualityProvider` 或独立小类按实现惯例）：`recent` = 最近 K 合格窗中位数 vs `trailing` = 全集中位数；`recent < ratio × trailing` → E 采用 recent；**窗数保护（S3）**：合格窗数 ≤ K 不判定维持全集；方向单侧改善向（OQ5 不处理恶化向）；K/ratio 读 T1 配置；
- 边界：与 effective_since 互不替代（先剪除后变点）；恶化向不写任何自动降 E 逻辑；**仅 sliding 模式生效**（rolling 下不判定，与开关语义一致）。
- 验证：**验收 7**——K=3 窗中位数 < 0.5×trailing → E 采用 recent；ratio 不满足 → 维持全集；窗数 ≤K（如 3 窗）不判定；rolling 下无变点行为。
- 上下文启动验证：否（纯逻辑，无新装配）——显式注明。
- 依赖：T9。估时 0.5 天内。

### Task 11 · GNSS-only 窗过滤 §2.4（四查询 + 分档 + 开关）

- **四条查询加过滤**（`hdop IS NOT NULL` presence 闸门，数值闸门不混用；effective_since 下界逐条消歧，评审 ISS-04——spec §2.4 表头「四条 + 下界」与 §2.6 注「会话锚定窗不受影响」的张力按 §2.6 注裁决）：
  1. rest 帧滑窗：`iot/infrastructure/persistence/SpringDataDeviceTelemetryLogRepository.findRestFrames`（:84–95，查询加可选过滤参数；effective_since 下界已由 T8 调用侧落，本查询只加过滤参数；**off 时参数缺省行为与现状逐字一致**）；
  2. 会话 liveStats：`ranch/infrastructure/acl/IoTQueryPortImpl.findTrackPoints`（:337–344，**仅加 GNSS presence 过滤、不加 effective_since 下界**——§2.6 注：会话自身即信任证据，锚定窗 [started_at, ended_at] 不受影响）；
  3. admin 回写窗：`ranch/infrastructure/acl/CalibrationWritebackAdapter.java`（:87–101，同第 2 条**仅过滤、不下界**）；
  4. P6 accuracy 采样：`SpringDataGpsLogRepository.findAccuraciesByDeviceIds`（:123–131，加过滤 + 7 天 ∩ effective_since 下界——下界 T8 已落，此处对齐）；
- **设备级分档（LEGACY 退化路径，fleet 主路径保护）**：判定按评审 ISS-06 三要素——观察期 = 当前估算窗（rolling=30 天滚动 / sliding=滑窗集 / 会话取会话窗），随 recompute 滚动重判；观察窗内带 hdop 帧 ≥ `gnssTierMinFrames`（默认 1，presence 语义）判 GNSS 档，0 帧降 LEGACY（固件退化停发 hdop 自动降档不中断）；**M4 运行时判定（T2 已拍死本期不建列，ISS-06）**：分档随每次 recompute 重算、不落列（同规则同结果，仅多一次查询开销）；C2 启用物化列时彼时 plan 另补迁移 + 实体并重过硬门槛；
- **标定会话不依赖 hdop**：绑定必要条件的会话帧质量判定不以 hdop 为前提，LEGACY 走现行口径；
- 开关：`gnssOnlyFilter=off` → 四条查询行为与现状逐字一致（§4.2 默认）；on → GNSS 档过滤生效、LEGACY 档不过滤（照 `ThreeLevelFenceAlertEngine.java:110–124` "NULL=unknown 永不跳过"语义）；
- 边界：**不用** hdop>5 数值阈值（511@`1264f9` 反例 0.93 HDOP + 283 m 坏 fix）；HDOP 数值分档归 P2/C2；**不动**围栏引擎闸门（#141 T6 产物）；会话侧两条（liveStats/回写窗）**实现时确需下界的，先回 spec 消歧再动码**（ISS-04）。
- 验证：**验收 8**——①GNSS 档设备混入无 hdop 帧的窗被过滤（以 511@`1264f9` P90 7→164 m 实测差异作断言参照，夹具构造两档帧集）；②LEGACY 档（全无 hdop）估算/标定链路不中断；③off 逐字一致（同夹具 off/on 双跑对比）；分档升降档单测（≥1 帧/0 帧翻转、观察窗滚动重判）。
- **上下文启动验证：是**（查询参数与分档服务装配）→ remote-integration。
- 依赖：T1（配置）、T9（窗口集/估算窗就位）。估时 0.5–1 天。

### Task 12 · 半径调优 §2.5（100 → 50 m + 静态别名清除 + 措辞清理）

- `GpsQualityProperties.java`：**删除** `public static final double CALIBRATION_RADIUS_M = 100.0`（:90），消费方改注入实例读 `calibrationRadiusM`（T1 已备）；
- 静态别名逐一处理（评审 ISS-09，已核实现状）：
  - `CalibrationSessionService.COLLECT_RADIUS_M`（:50，`private static final` 静态初始化别名）→ 删除改实例字段/构造传参；
  - `CalibrationPointStaticSource.java:73` → 构造注入 `GpsQualityProperties`；
  - `CalibrationWritebackAdapter.java:99,106` → 构造注入（日志里 `(int) CALIBRATION_RADIUS_M` 同步改为配置值）；
  - **grep 双查兜底**：`CALIBRATION_RADIUS_M` 引用清零 + 字面 `100.0` 半径语义残留清零（spec 待验证项闭环）；
- 措辞清理：`application.yml:188` "Devices parked/charged within 100 m…" 改写（裁决①设备不支持充电）；`grep -rn "charged\|充电"` 全仓清扫活代码同类措辞（**docs 归档历史快照不改**，前端文案甄别归 T15——评审 ISS-09 更正跨引用，原文误指 T14）；所有引用处（静态点近点判定、会话 liveStats 半径、admin 回写）统一读同一配置值；
- 边界：默认 50 已在 T1 落值，本 Task 只切换读取路径；`staticMinFrames=20` 不动（OQ9 维持，回放后复核）；**不动**静态点坐标配置（11F 34/35）。
- 验证：`./gradlew compileJava`；grep 断言（常量与别名清零、引用统一）；**验收 10（联合条件判定，复审 P-j）**——radius=50 **且** T9 滑窗/时间窗生效后的窗内近点帧集共同判定：307@`0fba16` 放牧污染场景（34.43 m 污染点**仍在 50 m 半径内**，radius=50 单独剪除不了它）——验收用受控夹具隔离半径变量（固定窗集、只动 radius），判定记录注明滑窗/时间窗状态；勿把 T9 的滑窗效应记到 T12 头上；默认值单测。
- **上下文启动验证：是（构造注入变更，!115 同型）**→ remote-integration + 部署前冒烟。
- 依赖：T1。估时 0.5 天。

### Task 13 · P1a 集成回归 + dev 部署 + 灰度准备

- 全量 `./scripts/precheck-ci.sh`（失败集合 ≤ 既有 19 项基线，验收 12）+ `./scripts/remote-integration-test.sh`；
- 部署 dev：`cd smart-livestock-server && ./scripts/deploy.sh dev`；迁移落库验证（`flyway_schema_history` 四条新迁移 + 全新库已由远程集成覆盖）；**迁移前后 `device_gps_quality` / `device_calibration_sessions` 行数与既有列值逐行相等（除新增列）——最便宜的回归证据**（沿用 #141 P1a 判据）；
- **OQ7 回放定参**（dev，真实设备）：306@`0fb992` / 514@`126572` 会话前后数据回放 N/K/maxAge/ratio 与 `gnssTierMinFrames`；511@`1264f9` 验证 GNSS-only 过滤收益（P90 7→164 m 对照）；复核「`session-validity-days` 与 resolver 新鲜度两口径一致」（ISS-05——T3 已单一口径化，此处确认无残留硬编码）；结论回填 `GpsQualityProperties` 默认值（如有调整，单 commit 注明回放依据）；
- 三开关灰度序位确认（见里程碑表）：`enforceBeforeInstall=off`、`eWindowSemantics=rolling`、`gnssOnlyFilter=off` 全默认上线；
- 边界：**不动**真机数据；回放用明确时间窗与 `MANUAL_IMPORT` source，结束后清理并恢复设备快照（AGENTS §2 纪律）；test 环境部署**等用户通知**。
- 验证：spec 验收 1–10 于 dev 抽测（curl 带真实数据逐端点冒烟 200 且业务字段非空，#25）；**验收 1 的 dev 观测方式（评审 ISS-03：dev 灰度序位 enforce=off 时三路放行、阻断不可观测，照字面抽测会卡壳或误判通过）**——临时置 `enforceBeforeInstall=on` 抽测三路 409 + 双语文案，随即回 off（配置变更轨迹记录进测试篇）；off 期间只抽已标定设备正向绑定路径；结果记入 `docs/testing/` 新篇。
- **上下文启动验证：是（部署冒烟兜底本阶段全部装配变更）**。
- 依赖：T1–T12 全部。估时 0.5 天（回放定参视数据量可延至 1 天）。

## P1b · Mobile 前端（T14–T16）

### Task 14 · i18n 落地 + 列表/preflight 徽标与绑定引导

- T0 键清单补全中英 arb（`Mobile/mobile_app/lib/l10n/app_zh.arb` / `app_en.arb`）；
- 设备列表与牛详情候选行：`calibrationStatus` 徽标（四态，"待标定/已失效"红档；令牌沿用 T0 表）——挂点 `devices_page.dart`（绑定弹窗 :439–493）、`livestock_detail_page.dart`（候选列表 :965–972、`_install` :1102–1133）；
- TB 向导：`tb_device_wizard_sheet.dart` preflight 响应新字段 → 选牛前"请先完成标定"引导步（`tb_device_wizard_controller.dart:49–63`、`devices_api_repository.dart:270–297` 接线）；
- 错误透出验证：`ApiException.message` 自动透出后端 i18n（`core/api/api_exception.dart:10–13`）——两处绑定入口**不改文案逻辑**，仅验证透出链路 + "去标定"跳转挂既有路由 `AppRoute.calibration`（`app_route.dart:62`，入口卡 Key `device-detail-calibration-entry`）；
- 边界：**不改**绑定请求契约（失败靠后端 409）；文案全部走 arb 禁止硬编码；i18n 引用标注键名（AGENTS 界面名词纪律）；**无牛 provision 入口（无 livestockId 的 provision/导入）在真实 UI 的可发现性——待人工走查（第三轮评审 P1-2；不可发现则 enforce=on 死锁升级）**。
- 验证：`flutter gen-l10n` + `flutter analyze` 零问题；widget 测试（徽标四态、引导步出现/跳过、绑定失败 toast）；FarmScoped 切换刷新纪律核对（§5 checklist——Repository 用 farmGet、Controller 继承 FarmScoped*）。
- 上下文启动验证：不适用（前端）；`flutter test` 目标文件全绿。
- 依赖：T7（契约字段就位）、T13（dev 服务端可联调）。估时 0.5–1 天。

### Task 15 · 标定总览改造（**遗留项 A3 合流入本 Task**）

- `Mobile/mobile_app/lib/features/calibration/presentation/calibration_controller.dart`：移除/改写 `DeviceNotCalibratableException` 404 过滤（:74–80，spec §1.6 行 5 + §6 遗留项 A3——**spec 已改标"被本 spec 吸收"，此处就是其落点**）；总览改读 `/farms/{farmId}/devices` 列表 `calibrationStatus`（A3 契约，天然覆盖未绑定设备），未绑定待标定设备进总览并可发起会话；失效态（INVALIDATED）徽标与"重标定"引导；
- **设备质量详情页失效警示（评审 ISS-07，spec §1.5.4「已绑定设备的 UI 呈现（质量页警示）归前端任务」的本 plan 落点）**：`device_detail_page.dart` 质量区在 `calibrationStatus ∈ {INVALIDATED, EXPIRED}`（含已绑定设备）时呈现失效/过期警示条 + "去标定"跳转（挂既有 `AppRoute.calibration` 路由，参照 `device-detail-calibration-entry` 入口卡先例）；数据源经 A3 列表字段或单设备查询推导，实现时按既有加载链选取，不新增端点；
- 未绑定读取闭环联调：未绑定已标定设备进详情页 `GET /devices/{deviceId}/gps-quality` 200（A7 放行链路，前端 404 过滤同步解除——:74 的 on DeviceNotCalibratableException 分支按新语义收窄为"无数据"而非"剔除"）；
- 边界：不动会话进行中/结果页（#141 M2–M4）；不动 `d.type==gps` 能力过滤先例（:60–66，OQ10 白名单服务端裁决后前端跟随）；措辞清理前端部分（charged/充电字样活代码清扫，T12 指向本 Task——评审 ISS-09 更正）在本 Task 一并执行；质量详情页失效警示按 ISS-07 选型②**补挂点于本 Task**（不采「本期不做、偏离留档」选项，与 spec §1.5.4 前端任务归属保持一致）；**无牛 provision 入口在真实 UI 的可发现性——待人工走查（第三轮评审 P1-2，同 T14；不可发现则死锁升级）**。
- 验证：widget 测试（未绑定设备出现在总览、发起会话可达、失效态呈现、**质量详情页 INVALIDATED/EXPIRED 警示条与跳转**——ISS-07）；**可达性倒查（#25）**：owner 从哪个入口几击达"未绑定待标定设备"会话发起；联调 dev 真数据冒烟。
- 上下文启动验证：不适用（前端）；`flutter test` 全绿。
- 依赖：T7、T13、T14。估时 0.5 天。

### Task 16 · 端到端浏览器走查（主智能体）

- Playwright MCP 走主旅程并截图留证：绑前会话创建（未绑定设备）→ 完成 → 绑定通过（enforce 灰度 on 的 dev 环境或 off 旁路观察）→ 失效登记（A5）→ 重标定引导 → 总览失效态；对照 spec 验收 11 与 T0 令牌保真；
- 机械门禁：操作指引/验收交付文本附 `python3 -I tools/verify_claims.py <文本.md>` 输出报告，**FAIL=0 才可交付**（「」文案全值、i18n 键、file:line、/api/v1 路径四类核验）；
- 验证：走查记录 + 截图归档 `docs/testing/evidence/calibration-lifecycle-2026-12/`。
- 依赖：T14、T15。估时 0.5 天。

### Task 17 · 收尾 + 遗留小项（**A5/A6 单列**）

- **遗留项 A5（#142 expectedVersion 装箱）与 A6（DEFAULT 行展示口径）**：与本期改动面**不重叠**（fence PUT 乐观锁版本比对缺陷 / 既有质量行展示口径，均非本 spec 触碰的代码路径）→ 单列本 Task 收尾，**独立小 MR 或收尾 MR 的独立 commit**，不混入功能改动面：
  - A5：复现 `expectedVersion=1` STATE_CONFLICT（b923 战役 9.4 步骤 2 记录），定位版本比对装箱/语义缺陷并修复，回归 fence PUT 全路径；
  - A6：核对 MODEL_DEFAULT 行展示口径与预期，修正或关闭（结论记回 b923 战役文档收尾清单）；
- spec §6 状态回填：A1/B4 标"已落 spec→已落 plan"，FR1–FR5 行更新，遗留项 A3 行标"已并入 T15"；
- 流程收口：`build_web.sh` + dev 部署 → 用户集成测试 → 全量 precheck + remote-integration 复跑（失败集合不扩大）→ MR（mr_gates，需用户批准）→ 关联议题更新；86/223 升级走既有 playbook（C4），**等用户通知**。
- 验证：A5 修复的 fence PUT 回归测试；verify_claims 终版 FAIL=0；MR CI 绿。
- 依赖：T16。估时 0.5–1 天。

## 里程碑与回滚

| 里程碑 | 判据 | 回滚点 |
|---|---|---|
| M-基座（T1–T2） | 配置绑定单测 + 迁移测试绿 + 远程集成过 | 迁移纯增量可 `DROP COLUMN`；新键默认值=现状，行为零变化 |
| M-生命周期（T3–T7） | 三路绑定集成测试 + 强制绑定豁免集成测试（OQ8 通道，ISS-01）+ A2/A5/A6/A7 单测绿 | `enforceBeforeInstall=off` + A5/A6/force 端点不调用即零影响；A7 放行是行为变更——回滚靠 MR revert（无开关） |
| M-E 语义（T8–T12） | 验收 5–10 夹具全绿 + 验收 9 零回归 | `eWindowSemantics=rolling` + `gnssOnlyFilter=off` + radius 默认 50（可配回 100）——三者键切回即回现状，零代码 |
| M-P1a 部署（T13） | precheck 绿 + dev 迁移落库 + 行级逐行相等 + 回放定参回填 | 三开关切回默认值；effective_since/invalidated 历史值保留可审计（storage-only） |
| M-P1b（T14–T16） | 前端 widget 全绿 + 端到端走查 + verify_claims FAIL=0 | 前端独立 MR 可单独 revert；UI 依赖 A3/A4/A7 字段，服务端字段保留不影响 |
| 收尾（T17） | MR 合并 + 用户集成测试通过 | MR revert 兜底；A5/A6 独立 commit 可单独 revert |

**开关灰度顺序（spec §4.2，dev → test → 86/223 逐环境）与回退路径**：

1. `smartlivestock.calibration.enforce-before-install`：off 上线（先验证绑前会话 A2 + 前端引导）→ 确认无卡死投诉 → **最后**开 on（影响运营动作面最大，放最后）；回退 = 切回 off，已绑定关系不受影响。
2. `smartlivestock.gps-quality.e-window-semantics`：rolling 上线 → dev 回放定参（T13）→ 切 sliding；**effective_since 硬剪除独立于本开关**——rolling 阶段 A6 指定起点纠偏即可用；回退 = 切回 rolling，滑窗/变点行为消失、硬剪除保留。
3. `smartlivestock.gps-quality.gnss-only-filter`：off 上线 → dev 以 511@`1264f9` 验证收益 → 切 on（三开关中风险最小，可最先切 on）；回退 = 切回 off，LEGACY/GNSS 分档判定停用但不中断链路。

回滚红线：M1 若走方案 B（farm_id 可空）回滚前必须确认无 NULL 行；`markTrustStart` 仅 NULL 写入 + 定向写保护保证开关回退后 recompute 不会抹写残留值。

## 分期建议（答复：P1a/P1b 两 MR 分期，不建议单 MR）

**建议两期两 MR**：**P1a = T1–T13（服务端）**，**P1b = T14–T16（前端，T17 收尾随 P1b 后提交）**。理由：

1. **硬门槛隔离**：P1a 涉 4 项迁移 + 实体 + 多处构造注入，必须全量 precheck + 远程集成 + 全上下文启动验证（!115 条款）；与 Flutter 测试混在一个 MR 会使 mr_gates 与"失败集合 ≤19 基线"对比变钝，定位成本上升。
2. **服务端可独立灰度**：三开关全默认（off/rolling/off）上线时行为与现状等价，P1a 合并即可先部署 dev 验证迁移、定向写保护与回滚路径，不必等前端。
3. **前端倒逼后置**：前端 T14/T15 读 A3/A4/A7 新契约字段与放行后的 404 语义，dev 服务端就绪才能联调——依赖方向天然要求 P1a 先行。
4. **不建议三段以上**：T3–T7（生命周期）与 T8–T12（E 语义）共享 T1/T2 基座且同批过硬门槛，拆多 MR 只增加迁移前后回归对比次数；#141 的 P1a/P1b 先例（!111 / !112+!117..）证明两段节奏可控。

## 验收对照（spec §5 → Task 覆盖索引）

| spec 验收 | 覆盖 Task |
|---|---|
| 1 三路绑定阻断 | T5 |
| 2 类型豁免 | T5 |
| 3 绑前标定闭环 | T4 + T5（+T14/T16 前端） |
| 4 有效期与失效 | T2（仓储条件）+ T6（②全部失效）+ T3（①） |
| 5 钳位与剪除 + 定向写保护 + 重绑不重置 | T2 + T3 + T6 + T8 |
| 6 滑窗语义 | T8（写入口径 + effective_since 分量）+ T9（窗集分量 + 双分量复验，ISS-02） |
| 7 变点规则 | T10 |
| 8 GNSS-only | T11 |
| 9 静置零回归 | T9（夹具断言）+ T13（precheck） |
| 10 半径调优 | T12 |
| 11 前端引导 + 未绑定读取闭环 | T7（服务端）+ T14 + T15 + T16 |
| 12 回归基线 | T13 + T17 |

> 表外覆盖补记（评审 v1.1 回填）：OQ8 强制绑定豁免通道（spec §1.7 + §3.2 A1 行「admin force 通道见 OQ8」，非 §5 编号验收）→ T6（ISS-01）；spec §1.5.4 已绑定设备质量页失效警示 → T15（ISS-07）；§1.3 规则 1 类型白名单「可配」配置键载体 → T1 键 + T3 消费（ISS-08）；§2.4 会话侧两条查询的下界消歧 → T11 按 §2.6 注裁决（ISS-04）；验收 6 window_start 窗集分量断言 → T9 双分量复验（ISS-02）。
