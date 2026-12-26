# 告警数量口径统一为“当前告警” 实施计划（T0–T13）

> 状态：**v1.4（2026-12-26 裁决执行回填，明细见文末 v1.4 记录；T1–T12 已完成，T13 等合并与 test 部署通知）**
> 依据：spec v2.12（`docs/superpowers/specs/2026-12-25-alert-count-unification-spec.md`，高保真已定稿，#34 / #154 已并入；v2.9、v2.10 为两轮评审回填，v2.10 更正了 #34 胶囊的位置，v2.11 为零偏差核对回填）。
> 惯例范本：`docs/superpowers/plans/2026-12-19-calibration-lifecycle-plan.md`（T0 起的分 Task 结构）。
> 执行准则（AGENTS 2026-09-29 裁决）：子智能体**串行**逐 Task 实施，每个 Task 先过本计划的验证步骤再进下一个；主智能体逐 Task 评审（对照 spec 验收、AGENTS 规范、lessons-learned），评审意见由子智能体先评估再执行；全部 Task 完成后由主智能体用内建浏览器完成端到端走查（T12），通过后才进入合并与部署。
> 分支：`feat/alert-count-unification`（自 master 拉出，master 已含 MR !139）。
> **上下文启动验证条款（!115 事故教训，硬性）**：凡涉 Spring 装配的 Task（新 Bean、构造器注入、JPQL 新查询）——T1、T2、T3、T4、T5、T6——验证必须含全上下文启动证据，二选一：`./scripts/remote-integration-test.sh`，或部署 dev 冒烟（健康检查 502→401 轨迹 + 种子账号登录 200）。禁止以排除集成测试的方式绕过。给 Spring 管理的类加第二个构造器必须标注 Autowired 并补装配测试。
> 服务端每个 Task 完成即跑目标单测（加 cleanTest，防 gradle 复用旧结果的假通过）与编译；前端每个 Task 完成跑 gen-l10n、analyze 与相关 widget 测试。本机同一时间只允许一个 gradle 进程。
> 影响面速览：后端 1 条新迁移（只新增一张表，不改 alerts 表结构）、约 12 个主代码类；前端约 12 个文件 + 两份 arb；需重建网页与 App。

---

## 0. 先读：排查得到的现状（决定本计划怎么写）

以下均为 2026-12-25 在 master（含 !139）上实际读到的代码事实，行号见各 Task。

1. **四处角标现在都是未读口径，没有一处是当前告警。** 底部导航「牧场」角标与牧场页「告警」页签角标读未读总数；概览围栏瓷砖与围栏页签「告警」瓷砖的角标读围栏未读。
2. **区域围栏的所有阶段写入的告警类型都是 FENCE_APPROACH，阶段存在独立的 phase 列里。** 所以“接近 / 刚离开 / 远离”的拆解必须按 phase 列统计；告警类型只在 phase 为空的旧引擎行上用作回退。
3. **围栏告警被忽略后，下一帧就会重建**：引擎把“最近一条同阶段告警是已忽略”当作要重建的条件，聚合行则每帧无条件走创建（创建时的去重只认活跃行）。链路质量、低电、防拆、时钟同样只按活跃行去重。
4. **设备离线老化成的 NEEDS_ON_SITE 行现在落在工作台的“今日已处理”桶**（判定写的是“非活跃且今天有解除时间”）；摘要接口与农场告警列表都不含这类行；领域模型的忽略方法只接受活跃行。
5. **低电、防拆、时钟三类告警只有创建分支，没有任何恢复解除**；遥测入库里没有一处调用自动解除。防拆列在遥测日志表上存在但从不写入。
6. **#34**：区域行的告警徽标可点（MR !81，已含于 v1.0.1-b919），围栏页签的「告警」瓷砖与站点卡的「告警 {n}」胶囊不可点；瓷砖数字只数带围栏 id 的行。带胶囊的站点卡只在**站点管理页**渲染（标题「围栏预警区域」，从围栏页签的「管理 ›」进入，仅牧场主与 B2B 管理员可达），围栏页签上是分组卡加区域行；胶囊只在 n > 0 时渲染；共享瓷砖组件已带点击参数，围栏页签只是没传。spec v2.8–v2.9 把胶囊写成了围栏页签，v2.10 已更正。
7. **#154**：概览严重告警弹层点开的详情单，副标题在类型未映射时回落显示类型码；旧详情单「所在围栏」为空即显示“-”，后端告警详情里没有围栏名称字段，而前端早已在解析该字段。
8. **两处口径漏洞顺带修**：概览在摘要未到时的客户端回退只数了 2 种设备告警（服务端是 5 种）；工作台的设备类型集合只有 3 种（缺链路质量与时钟异常）。
9. **围栏告警有两套逻辑，按牧场切换，默认是旧的一套。** 牧场表有一列告警模式（farms.alert_mode），取值 LEGACY 或 THREE_LEVEL，是 #78 改造时留的灰度开关，新建牧场默认 LEGACY（迁移 `smart-livestock-server/src/main/resources/db/migration/V20261207100000__fence_sites_hierarchy.sql:33`）。全代码库只有读取、没有任何写入路径——没有管理界面、没有接口、没有迁移脚本会把它切成 THREE_LEVEL，要切只能手工改库。test 上 10 个牧场只有农场 1 是 THREE_LEVEL（2026-12-12 验证时手工切的），其余 9 个都是 LEGACY。旧逻辑是：牲畜在围栏内无论离边界多近都不预警，只有出栏后落在栏外 50 米缓冲带才报接近，出了缓冲带才报越界（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/LegacyFenceAlertEngine.java:96`）。

---

## Task 0 · 视觉保真准备（feature 流程硬性步骤）

- **0.1 令牌表** `docs/superpowers/fidelity/2026-12-25-alert-count-unification-token-mapping.md`（放在 fidelity 目录，沿用 11 月围栏草图功能的先例；用 prototype-to-flutter-fidelity 的令牌提取脚本对原型跑出原始表，再逐条映射并用 grep 核实 Flutter 常量）：
  - 颜色：瓷砖渐变现在在三个文件里各写一份私有常量（`Mobile/mobile_app/lib/features/pages/ranch_page.dart:804`、`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:88`、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:142`），本次收编为 AppColors 令牌：tileRed1 #B3453B、tileRed2 #C9664F、tileOrange1 #C07A22、tileOrange2 #DB9C40、tileGreen1 #2F6B3B、tileGreen2 #3E7F4C；其余沿用 `Mobile/mobile_app/lib/core/theme/app_colors.dart:6` 起的现有令牌（对照原型 ：root）。
  - 字级与间距：瓷砖标签 12 / w700 / 行高 1.2；右上大数字 18 / w800；迷你行 8 / 行高 1.4 / 不换行，标签左、数字右，数字与标签间距 6，行距 1；琥珀分隔线上边线 1px（彩色瓷砖白色 35% 透明度，未着色瓷砖用描边色），文字 #FFE0A3（彩色）/ warningStrong（未着色）；图例 9px；出场行 11 / 14 / 9px；站点卡胶囊尺寸颜色不变，右尖括号与文字同色。
- **0.2 原型两屏“围栏页签”与“站点管理页”（#34）**：在 `docs/prototypes/2026-12-25-alert-count-ui-design.html` 页面底部增加第三个分区，并排两块手机屏，支持中英切换、随既有状态切换联动——左屏是牧场页的「围栏」页签（三块瓷砖沿用同一瓷砖样式：「预警区域」「在养」保持现状，「告警」瓷砖显示围栏组当前告警数与阶段构成三行、整块可点、无未读角标；下方是“围栏预警区域”分组卡与区域行的「{count} 条告警」徽标），右屏是从「管理 ›」进入的站点管理页（站点卡的「告警 {n}」胶囊末尾带右尖括号，大于 0 才显示）。数字全部由脚本从同一份告警构成数据推算，页面内置隐藏自检。用无头浏览器逐状态导出 DOM 核对，截图存为同目录的 -C-fencetab.png、-C-fencetab-en.png、-C-fencetab-fence0.png、-C-fencetab-en-fence0.png，并回填 spec §12 对应行的实测值。
- **0.3 l10n 键表**：下表新增到两份 arb 末尾（`Mobile/mobile_app/lib/l10n/app_zh.arb`、`Mobile/mobile_app/lib/l10n/app_en.arb`，两文件行号不同步，各自追加）。既有键里，secNeedsAttention 的取值由旧叫法“需要处理”改为“当前告警”/“Current alerts”（v1.3：英文大小写按原型更正），另有 tileDevice 的英文取值由 Device 改 Devices、两个键只改英文取值（见表中标注）；alertSumActive、alertSumUnread、workbenchActiveUnread、tileDeviceAbnormal、tileFenceSub、tileHealthSubFever、tileHealthSubDigestive、tileHealthSubEstrus、fenceTileAlertSub、fenceTileAlertClear 不再引用，引用清零后在 T11 删除。

| 键 | 中文 | English |
|---|---|---|
| tileFenceSubClear（改英文取值） | 无越界 | No breaches |
| tileHealthSubNone（改英文取值） | 暂无异常 | No anomalies |
| tileDeviceSubView | 查看告警 | View alerts |
| tileFencePhaseApproach / JustLeft / Far | 接近 / 刚离开 / 远离 | Near / Just left / Far |
| tileHealthTypeFever / Digestive / Estrus / Epidemic / Ai / Calving | 发热 / 消化 / 发情 / 疫病 / AI / 分娩 | Fever / Digest / Estrus / Epidemic / AI / Calving |
| tileDeviceTypeOffline / LowBattery / Tamper / Clock / Link | 离线 / 低电 / 防拆 / 时钟 / 链路 | Offline / Battery / Tamper / Clock / Link |
| tileBreakdownMore | +{n} 类 | +{n} more |
| tileBreakdownLegend（v1.3 删除：原型的方案 C 隐藏图例，键已从两份 arb 移除） | — | — |
| tilePresenceLabel | 出场 | Presence |
| tilePresenceSub（v1.3 按原型补后缀） | 离群 / 待归栏 · 点进告警中心 | Outliers / return pending · tap to view |
| workbenchCurrentUnread | {current} 当前告警 · {unread} 未读 | {current} current alerts · {unread} unread |
| workbenchNeedsOnSite | 待现场处理 | On-site |
| alertTypeDeviceOffline / LinkQuality / Outlier / ReturnHome | 设备离线 / 链路质量 / 离群 / 待归栏 | Device offline / Link quality / Outlier / Return home |

- 验证：`cd Mobile/mobile_app && flutter gen-l10n` 零缺失；`flutter analyze` 无新增问题；`python3 -I tools/verify_claims.py` 跑令牌表与 spec 均 0 FAIL。
- **0.4 保真验证流程**（AGENTS feature 流程第 4 步，按 prototype-to-flutter-fidelity 的三阶段执行）：阶段一，令牌提取（0.1）；阶段二，原型基线截图（清单在令牌表第二部分）；阶段三，T9、T10 每个任务完成后、以及 T12 部署 dev 后各跑一次——`flutter build web` 后以 390 逻辑宽按基线状态截图，与基线并排比对并过检查清单（背景色、文字层级、间距、颜色、描边与圆角、投影、图标、布局、标签样式、不溢出，至少 5 项通过），比对脚本 compare_screenshots.py 的相似度不低于 85%，有差异当场修。该 skill 装在 Codex 的技能目录，本环境的技能清单里没有它，执行时按它的 SKILL.md 手工走、两个脚本直接运行。
- **门禁**：原型两屏（围栏页签、站点管理页）与令牌表需用户确认后才进入 T9 的围栏页签部分；T1–T8 不依赖它，可先行。用户若对这两屏有修改意见，只返工 T9。
- 依赖：无。估时 0.5 天。

---

## P1a · 服务端（T1–T7）

### Task 1 · 静默表与仓储

- **迁移** `smart-livestock-server/src/main/resources/db/migration/V20261225100000__alert_suppressions.sql`（当前最新版本为 V20261220110000；命名沿用 V 加 14 位时间戳、双下划线、snake_case 描述）：
  - 表 alert_suppressions：id、farm_id、alert_type、livestock_id、fence_id、device_id（三个定位列可空）、scene（场景键，非空）、scope_key（规范化作用域键，非空）、suppressed_phase_rank（0–3，加 CHECK）、suppressed_severity、suppressed_alert_id（被忽略的 NEEDS_ON_SITE 行 id，其余为空）、suppressed_by、suppressed_at、cleared_at、cleared_reason。
  - 索引：生效唯一索引 uq_alert_suppressions_active（farm_id，scope_key）带条件 cleared_at 为空；按 suppressed_alert_id、fence_id、device_id 各一条带 cleared_at 为空条件的普通索引。
  - **不建外键**：删围栏时会直接删告警行或清空告警上的围栏 id（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/FenceApplicationService.java:460` 的删除分支），已读状态表对告警的外键就是不级联的；静默行的清理由 T4 的显式调用负责。
  - 只新增，不改 alerts 表、不改既有 CHECK；Flyway 配置允许乱序（application.yml 的 out-of-order 为 true），存量库与全新库都能跑。
- **领域层**：`ranch/domain/model/AlertSuppression`（实体）与 `AlertSuppressionScope`（唯一的作用域键构造处：按告警类型与定位列生成 scope_key、场景键、阶段等级；FenceState 的声明顺序 SAFE、APPROACHING、JUST_LEFT、FAR 即等级 0–3）；端口 `ranch/domain/repository/AlertSuppressionRepository`（按作用域查生效记录、按牲畜加围栏查全部生效记录、按农场查被忽略的告警 id 集合、upsert、按条件清除）。
- **基础设施层**：`AlertSuppressionJpaEntity`（时间列用带时区类型，与 alerts 表一致）、`SpringDataAlertSuppressionRepository`（upsert 用原生 SQL 的 INSERT … ON CONFLICT … DO UPDATE，冲突目标须带上与唯一索引相同的条件谓词；先例见 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/SpringDataAlertReadStatusRepository.java:22`）、`JpaAlertSuppressionRepositoryImpl`、对应 Mapper。清除与 upsert 是修改型查询，必须开启执行前清空一级缓存。
- 边界：本 Task 只建表与读写通道，不接入任何业务调用方。
- 验证：编译；仓储单测（同一作用域第二次 upsert 更新而不新增、清除后可重新建、三个索引存在）；**全新库跑通迁移并通过 Hibernate 校验**（远程集成测试）。
- 上下文启动验证：**是**（新实体与仓储 Bean）。
- 依赖：无。估时 0.5 天。

### Task 2 · 静默服务与忽略入口

- **新服务** `ranch/application/service/AlertSuppressionService`：
  - 忽略时登记：按（牧场、告警类型、定位列、场景）upsert 一条生效静默，记录阶段等级与严重度；同键已有生效记录则更新，不叠加多条。围栏行没有围栏 id 时无法确定作用域，不登记（保持旧行为）。
  - 创建前判定，按类型：
    - 设备五类（DEVICE_OFFLINE、LINK_QUALITY、DEVICE_LOW_BATTERY、DEVICE_TAMPER、DEVICE_CLOCK_ABNORMAL）：按（设备、类型）判定，场景键固定。其中离线分成两个互不压制的作用域，与 spec §2.2 表格一致：活跃的离线告警一个作用域，老化成的 NEEDS_ON_SITE 行另一个作用域——离线告警被忽略压不住 7 天后的升级，NEEDS_ON_SITE 行被忽略后不再建。其余四类只有一档，存在生效静默即压。
    - 围栏（spec §2.2 表格的精确化）。设 S 为该牲畜在该围栏上的全部生效静默。场景键：区域围栏的所有行共用一个场景；边界围栏按消息键基名分场景；旧引擎行按消息键分场景。阶段等级取 phase；旧引擎行没有 phase，按类型取（接近类 1，越界类 3）。要创建阶段 p、严重度 s、场景 c 的行时：
      1. S 为空 → 创建。
      2. S 里有场景 c 的记录 r：等级 p 不高于 r 且严重度 s 不高于 r → 压（重复）；否则创建（升级）。
      3. S 里没有场景 c：等级 p 低于 S 的最高等级且严重度 s 不高于 S 的最高严重度 → 压（回退）；否则创建（换场景）。
    - 举例：区域围栏忽略了“刚离开”后仍在外不重建；升到“远离”重新告警；退回“接近”不提醒；回到安全状态后再次接近重新告警。
  - 清除：按（牲畜、围栏）、按围栏、按牲畜、按（设备、类型）四种范围清除，均幂等。
- **领域模型**：`Alert` 增加“确认待现场处理”方法——只接受 NEEDS_ON_SITE，状态不变，记录确认人与时间（复用现有的确认人与确认时间两列）。现有 dismiss 方法保持只接受活跃行（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/model/Alert.java:81`）。另加一个**工厂方法**，直接构造出状态为 NEEDS_ON_SITE 的新行，供 T3 的离线升级分支使用：入参同设备告警构造器，外加原因与时间（升级路径传离线老化原因常量与当前时间，和老化成的行外观一致）。现有的老化转换方法只接受已处于活跃状态的行、语义是“把活跃行老化”，不能拿来建新行（`Alert.java:131`）。
- **忽略入口**：`AlertApplicationService` 的 dismiss（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/AlertApplicationService.java:311`）改为：活跃行 → 忽略并登记静默；NEEDS_ON_SITE 行 → 确认并登记静默（静默行记下该告警 id）；其它状态照旧抛状态冲突。两个接口的路径、角色限制、请求响应都不变：`/api/v1/farms/{farmId}/alerts/{alertId}/dismiss` 与 `/api/v1/farms/{farmId}/alerts/batch-dismiss`（批量接口逐条调用单条逻辑，失败计入 skipped，见 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/AlertController.java:136`）。
  - 静默服务构造器注入到应用服务（Lombok 构造器，测试里手写的 3 处构造调用要同步加参数）。
- 边界：不动创建路径（T3）与解除路径（T4）；不改接口契约；发布前已经处于已忽略状态的历史行不补静默记录——它们仍会在下一帧重建一次，用户再忽略一次即进入静默。
- 验证：单测——围栏判定矩阵（同场景重复压、同场景升级建、跨场景回退压、跨场景同级或升严重度建、S 为空建）；登记的 upsert 语义；NEEDS_ON_SITE 确认后状态不变且有确认人；对活跃行与 NEEDS_ON_SITE 行调用忽略接口均返回 200；其它状态返回冲突；缓存按用户驱逐（现有逻辑）。
- 上下文启动验证：**是**（新 Bean 与新构造器依赖）。
- 依赖：T1。估时 0.5–1 天。

### Task 3 · 创建路径接入静默

- **三级围栏引擎**：`ThreeLevelFenceAlertEngine` 的 createEpisode（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java:357`）是五条创建路径的唯一汇合点（状态转移、持续栏外开案、已忽略重建、重置线、聚合行），在方法入口做判定，被压则直接返回。已忽略重建那条路径（同文件 :230）在被压时仍会每帧查一次历史行，加一次前置判定短路以免无谓查询。
- **旧引擎**：`LegacyFenceAlertEngine` 的创建方法（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/LegacyFenceAlertEngine.java:194`）入口做同样判定；该类是手写构造器（:40），加依赖要显式改构造器。
- **设备离线调度器**（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/service/DeviceOfflineAlertScheduler.java:70`）。现有循环每轮先取该设备开着的行（活跃与 NEEDS_ON_SITE 两态）；本次只动“开着的行为空”这一支，分两步：
  - 先按现有的开单判定（同文件 :127）决定是否建活跃的离线告警；要建时再过静默判定，离线告警作用域已有生效静默则不建。其余分支（老化、恢复）不改。
  - **新增升级分支**：没有建活跃行时，若**设备离线时长**——自设备最后在线时间起算（同文件 :159），不是静默记录的年龄——已达到“需现场处理”阈值（默认 7 天，同文件 :48）、且未到归档阈值（默认 30 天，同文件 :52），则**照常升级**：新建一条直接处于 NEEDS_ON_SITE 的告警。这条升级按 NEEDS_ON_SITE 作用域过静默判定：离线告警的静默压不住它；NEEDS_ON_SITE 作用域已有生效静默（牧场把待现场处理的行也忽略了）则不建。“未到归档阈值”是必需的上限：没有它，离线满 30 天、上一条已归档的设备每一轮都会重建一条待现场处理行。设备最后在线时间为空的不升级（没有可起算的时间）。新行用 T2 的工厂方法建，不经过活跃状态；与老化路径保持一致——不另发创建推送，只推进信号版本号（现有的开单方法会发推送，升级分支不复用它）。
- **链路质量**：`DeviceLinkQualityService` 创建前判定（`smart-livestock-server/src/main/java/com/smartlivestock/iot/application/DeviceLinkQualityService.java:81`）。
- **遥测三类**：`TelemetryIngestionService` 的创建辅助方法（`smart-livestock-server/src/main/java/com/smartlivestock/iot/application/TelemetryIngestionService.java:511`）入口做判定，三处调用全部覆盖。防拆与低电两处调用只在两个实时来源下执行，这个门控不变（同文件 :200）；时钟异常那处调用在门控之前、任何来源都会建（同文件 :164）。静默判定放在辅助方法入口，所以三类无论来源一律生效，不需要再按来源区分。
- 边界：不改分类阈值、离场确认、状态机决策矩阵；不动出场类告警；#132 的回栏守卫（三级引擎 :162）不碰。
- 验证：引擎单测——静默后下一帧不重建；升级阶段创建新行；回退阶段不创建；旧引擎同三类用例；调度器单测——被静默的离线不重开、活跃行被忽略后离线满 7 天升级出一条 NEEDS_ON_SITE、离线满 30 天不再升级、NEEDS_ON_SITE 被静默后不再建；链路质量与遥测各补“被静默不创建”用例。以上测试类里手写的构造调用同步加参数（三级引擎 2 个测试文件、旧引擎 1 个、调度器 1 个、遥测 2 个）。
- 上下文启动验证：**是**（五个类各加一个构造器依赖）。
- 依赖：T2。估时 1 天。

### Task 4 · 解除路径：清静默、三类恢复自动解除、设备离场收口

- **围栏回到安全状态时清静默**：
  - 三级引擎 NORMAL 帧：advanceFence 算出目标状态为 SAFE 时清除该（牲畜、围栏）全部场景静默（同文件 :139）；重置线路径同样处理（同文件 :257）。只认“回到安全状态”，退回到接近带不清除、也不补开接近告警（spec M2）。
  - 旧引擎：在判定牲畜位于某围栏内、该围栏告警被自动解除的分支清除对应静默（`LegacyFenceAlertEngine.java:83` 与 :96 两处，行号实施时复核）。
- **围栏自身变化时清静默**：`FenceAlertInvalidationService` 的三个公开方法（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAlertInvalidationService.java:41`、:59、:70）各加一次清除——几何变更与停用清该围栏全部静默，牲畜场区变更清该牲畜全部围栏静默。必须在方法级清除而不能挂在逐行解除里：这三个方法只遍历活跃行，行已被忽略时循环为空。删围栏时直接删告警的分支（`FenceApplicationService.java:460`）同样清该围栏静默。
- **设备恢复时清静默**：离线调度器的在线分支（`DeviceOfflineAlertScheduler.java:87`）无论是否有开着的行，都清除该设备的全部静默；链路质量恢复稳定档位处（`DeviceLinkQualityService.java:99`）清除该设备链路质量静默。
- **三类恢复自动解除**（spec §2.3），落在 `TelemetryIngestionService` 的设备告警检测（`TelemetryIngestionService.java:489`）：
  - 低电：电量 ≥ 25 → 解除活跃的低电告警，原因记 BATTERY_RECOVERED，**并清除该设备的低电静默记录（无论当时有没有活跃行）**；20 到 25 之间不动。
  - 防拆：连续 3 帧上报 0 → 解除，原因记 TAMPER_CLEARED，**并清除该设备的防拆静默记录（无论当时有没有活跃行）**；中途出现非 0 则重新计数。固件是否为锁存型尚待固件组确认，本次按“重新装好后会上报 0”实现（spec §9 的明示假设）。
  - 时钟：连续 3 帧时间戳正常 → 解除，原因记 CLOCK_SYNCED，**并清除该设备的时钟静默记录（无论当时有没有活跃行）**；中途出现被拒收的未来时间戳帧则重新计数。给 `DeviceClockDefenseService` 增加记录正常帧并返回连续数的方法（`smart-livestock-server/src/main/java/com/smartlivestock/iot/application/DeviceClockDefenseService.java:56` 现在只有记录拒收的方法）。
  - 帧计数用进程内按设备的计数器（与现有拒收计数同一做法，重启重新计）；字段缺失按未知处理，不当作恢复；只在两个实时来源下生效。
  - 清静默必须与解除同时做：被牧场忽略过的告警没有活跃行可解除；只解除不清静默的话，条件恢复后再次触发（电量再掉到 20 以下、再次拆机、时钟再次异常）会被静默压住，从此不再告警。
  - 三个原因值作为常量加到 `DeviceAlertLifecycleService` 现有的原因常量旁（`DeviceAlertLifecycleService.java:37`），长度均不超过列宽 20。
- **设备离场收口**：`DeviceAlertLifecycleService` 的按设备解除（`DeviceAlertLifecycleService.java:56`）现在只关活跃行；改为活跃与 NEEDS_ON_SITE 都关，并清除该设备全部静默——否则新口径下已解绑设备的待现场处理行会一直挂在当前告警里。
- 边界：不改老化阈值（7 天 / 30 天）与配置项；不写遥测日志表的防拆列；不处理出场类告警。
- 验证：单测——回安全后静默清除且再次接近能重新告警（与 T3 用例对偶）；停用、删除、场区变更后静默被清；设备恢复后静默被清；低电 24 不解除、25 解除；防拆 0、0、非 0、0、0、0 只在第 6 帧解除；时钟同理；null 不触发解除；非实时来源不触发；设备离场把 NEEDS_ON_SITE 一并关掉；三类各补一条“先忽略、后恢复、再触发”——恢复时静默被清，再次触发能重新建告警。**真实事故序列回放**：把 test 库 2026-12-16 设备 `1264f9`（37 分钟零帧）与 `0fb98e`（40 分钟零帧）两段的帧序列导出做成回放夹具，断言恢复后不产生误解除、静默按预期清除。
- 上下文启动验证：**是**（多个类加构造器依赖）。
- 依赖：T3。估时 1 天。

### Task 5 · 摘要接口扩展与列表口径

- **新增两条统计查询**（`SpringDataAlertRepository`，现有两条的写法见 `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/persistence/SpringDataAlertRepository.java:107`）：
  - 按状态、类型、phase 分组的当前告警计数：状态为活跃或 NEEDS_ON_SITE，且不存在指向该告警的生效静默（子查询静默表）。
  - NEEDS_ON_SITE 的按用户未读计数：同样排除被静默的行。现有未读查询（同文件 :113）写死了只算活跃行，**保持不动**，旧 App 读到的活跃未读不变。
  - 端口与实现同步（`JpaAlertRepositoryImpl`），新增投影接口。
- **响应扩展**（`AlertSummaryDto`，只增不改）：保留 active 与 resolved 原样；新增 needsOnSite、needsOnSiteByGroup、needsOnSiteUnread，以及三个拆解：fenceBreakdown（approaching、justLeft、far）、healthBreakdown（六类）、deviceBreakdown（offline、lowBattery、tamper、clockAbnormal、linkQuality、needsOnSite）。
  - 围栏拆解按 phase 列；phase 为空的旧引擎行按类型回退（接近类算接近，越界类算远离）。
  - 设备拆解里的 offline 统计活跃与 NEEDS_ON_SITE 两种状态的设备离线行；needsOnSite 是它的子集计数，单独给出、不参与类型求和（与原型一致）。
  - 恒等：五类设备之和等于当前设备组数；围栏三行之和等于当前围栏组数；健康六类之和等于当前健康组数。
- **组装**：摘要组装方法 getAlertSummary（`AlertApplicationService.java:163`）在现有循环后加一段，用新查询拼出上述字段；缓存键、10 秒有效期、驱逐点都不变。发布瞬间缓存里可能还是不含新字段的旧值，要能按 0 反序列化（用单测锁定，避免部署后 10 秒窗口内接口报错）。
- **列表口径**：状态解析方法 resolveStatuses（`AlertApplicationService.java:238`）只增加 NEEDS_ON_SITE 一个取值，不新增其它筛选值（spec §6 没有定义“活跃加待现场处理”的合并筛选值，现有调用方也没有这种用法；要当前告警列表的调用方走工作台接口）。不传状态时返回活跃、NEEDS_ON_SITE、已忽略、已自动解除四类；列表与计数查询（`SpringDataAlertRepository.java:123`）加上“排除被静默的 NEEDS_ON_SITE 行”。开放接口的列表走同一方法，随之包含这类行。
- **注释同步**：AlertStatus 类注释、`AlertApplicationService.java:176` 与 :233 两处口径注释、`AlertSummaryDto.java:19` 的说明，都从“老化状态不进牧场口径”改为新口径。
- 边界：不改 critical / warning / info 的算法；不改 resolved 的含义。
- 验证：AlertSummaryTest 新增——NEEDS_ON_SITE 计入且被静默的排除；拆解里类型为 FENCE_APPROACH 而 phase 为 FAR 的行计入远离（test 库真实存在这种行，如告警 12663）；旧引擎行回退映射；恒等式；未读两段之和；既有的枚举守卫用例继续通过；不含新字段的旧缓存值可反序列化。列表过滤测试按新口径更新。
- 上下文启动验证：**是**（JPQL 启动时校验）。
- 依赖：T1。估时 0.5–1 天。

### Task 6 · 工作台口径与告警详情富化（#154）

- **工作台**（`AlertWorkbenchService`，`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/service/AlertWorkbenchService.java:69`）：
  - 取数过滤（同文件 :120）：当前桶收活跃行与未被静默的 NEEDS_ON_SITE 行；“今日已处理”只收已忽略、已自动解除与当日归档的行，不再把 NEEDS_ON_SITE 算进去。
  - 分桶（同文件 :151）：NEEDS_ON_SITE 固定进“现场巡检”桶；分组键（同文件 :297）把它与活跃行同样视为当前行。
  - 条目增加 status 字段（`AlertWorkbenchDto.java:36`）；NEEDS_ON_SITE 条目保留已读与忽略动作。
  - 设备类型集合（同文件 :55）由 3 种补齐为 5 种，与摘要接口一致。
  - 工作台接口新增可选的按类型过滤参数（类前缀 `/api/v1/farms/{farmId}`，方法映射 `/alerts/workbench`，见 `AlertWorkbenchController.java:31`），供出场条件入口按出场两类筛选；不传时行为不变。
- **告警详情富化**：`AlertDto`（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/dto/AlertDto.java:9`）末尾增加 fenceName；两处内部构造（同文件 :57、:86）同步；详情查询方法 getAlertWithReadStatus（`AlertApplicationService.java:97`）解析名称：告警带围栏 id 用围栏名；否则带牲畜且该牲畜已归属场区、该场区有边界围栏时用该边界围栏名；其余为空。解析逻辑收在一个小组件里（只注入一个依赖），实现时若仓储缺“按场区取边界围栏”的方法则补一条派生查询。前端已在解析该字段（`Mobile/mobile_app/lib/features/alerts/data/alerts_api_repository.dart:153`），旧版 App 同样受益。
- 边界：平台设备告警视图（`/api/v1/admin/device-alerts`）不改，NEEDS_ON_SITE 行照常可见；不新增“牧场已确认”标记（spec 列为可选，本次不做）。
- 验证：AlertWorkbenchServiceTest——NEEDS_ON_SITE 进现场巡检桶且带状态字段、不进今日已处理；被牧场静默的 NEEDS_ON_SITE 在牧场工作台不出现；按类型过滤生效、不传不变；设备五类都能正确归桶。AlertDtoTest——围栏名三种来源。平台设备告警查询测试不变且通过。
- 上下文启动验证：**是**（新字段、新参数、新依赖）。
- 依赖：T1、T5。估时 0.5–1 天。

### Task 7 · 服务端收口验证（硬门槛）

- 编译 + 目标单测（加 cleanTest）全绿；`./scripts/remote-integration-test.sh` 通过（迁移、唯一索引、上下文启动、Hibernate 校验）；与基线对比失败集合不扩大（基线为 19 个既有失败：14 个容器环境初始化 + 5 个已读状态 mock 债）。
- 产出：目标测试结果清单与结果 XML 的修改时间（作为真实运行的证据）。
- 依赖：T1–T6。估时 0.5 天。

---

## P1b · 前端（T8–T11）

### Task 8 · 模型与角标口径

- **模型** `Mobile/mobile_app/lib/features/alerts/domain/alert_summary.dart:17`：新增 needsOnSite、needsOnSiteByGroup、needsOnSiteUnread 与三个拆解的解析；新增三个取值——当前告警总数、当前分组数、当前未读数。
- **角标**：底部导航（`Mobile/mobile_app/lib/app/main_shell.dart:132`）与牧场页「告警」页签（`Mobile/mobile_app/lib/features/pages/ranch_page.dart:639`）改读当前告警总数；0 隐藏、超过 99 显示 99+ 的现有逻辑不动。
- **去未读角标**：概览围栏瓷砖不再传角标（`ranch_page.dart:1809`）；围栏页签「告警」瓷砖的未读入参（`ranch_page.dart:755`、`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:205`）移除。
- **回退计数修正**：`_clientGroupCount`（`ranch_page.dart:1996`）设备组补齐为 5 种。
- 验证：重写 `Mobile/mobile_app/test/features/ranch/ranch_page_alert_badge_test.dart`（现断言角标显示未读数 11，见 :194）——角标等于当前告警总数；全部已读后不变；NEEDS_ON_SITE 计入；模型解析单测（新字段缺失时按 0）；导航角标同源。
- 依赖：T5（字段契约）。估时 0.5 天。

### Task 9 · 瓷砖重构、概览接线与围栏页签入口（#34）

- **令牌收编**：`Mobile/mobile_app/lib/core/theme/app_colors.dart` 增加六色瓷砖渐变令牌，三处私有常量改为引用。
- **瓷砖组件** `Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:7`：结构改为首行“标签（左）+ 大数字（右上）”，下方为迷你行列表（标签左、数字右、不换行），可选琥珀分隔行；保留单行副标用法供其它调用点使用；字级按 T0 令牌表。六个调用点全部过一遍（概览 3 个、围栏页签 3 个）。
- **概览接线**（`ranch_page.dart:1741` 起）：三色瓷砖改读当前分组数；副标改为构成拆解迷你行——围栏固定三行（接近、刚离开、远离，含 0），健康与设备按类型取前三、超出追加一行“+N 类”，空态分别为无越界、暂无异常、查看告警；设备组有待现场处理时末尾追加琥珀分隔行。摘要未到时用概览告警列表在客户端按 phase 回退计算。瓷砖下方加图例行；出场组大于 0 时加条件入口行（点击进告警中心并按出场两类筛选）；小节标题随键取值变为“当前告警”。
- **围栏页签入口（#34）**：
  - 「告警」瓷砖（`ranch_fence_tab.dart:193`）：数字改读摘要的围栏组当前告警数（与概览围栏瓷砖同源），副标改为同样的阶段构成三行，整块可点（共享瓷砖组件已带点击参数，这里传入即可），进入告警中心并按围栏资产过滤（与概览围栏瓷砖同一路由写法，`ranch_page.dart:1810`）。
  - 站点卡「告警 {n}」胶囊（`Mobile/mobile_app/lib/features/ranch/presentation/site_management/widgets/site_cards.dart:483`）：先说明位置——这个胶囊在**站点管理页**（标题「围栏预警区域」，从围栏页签的「管理 ›」进入，只有牧场主与 B2B 管理员能到），不在围栏页签上；改动位置不变（组件在站点卡里）。胶囊只在大于 0 时渲染，渲染即可点，末尾加右尖括号；点击进入告警中心并按围栏资产过滤。胶囊组件（同文件 :510）增加可选的点击与尾随字符。
  - 区域行徽标（同文件 :331）不改，作为回归项。
- 验证：瓷砖 widget 测试——中文与英文在 390 宽度下逐行完整、无溢出异常、三行数字之和等于大数字、琥珀行仅在需要时出现；围栏页签瓷砖点击后的路由；站点卡胶囊点击后的路由（为 0 时根本不渲染胶囊）；`Mobile/mobile_app/test/features/ranch/site_management/site_zone_alert_badge_test.dart` 回归通过；按 0.4 的阶段三与原型基线做一次截图比对。
- 依赖：T0、T6（类型过滤参数）、T8。估时 1 天。

### Task 10 · 告警中心与类型名称（#154）

- **模型**：`Mobile/mobile_app/lib/features/alerts/domain/alert_workbench.dart:126` 的条目增加 status 并解析（同文件 :307 附近）。
- **告警中心视图** `Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:52`：非紧凑模式在顶部加一行摘要（当前告警数与未读取摘要接口，注意不是桶里的行数——桶计的是聚合后的行，与告警条数本来就不相等）；未读为 0 时数字半透明；条目状态为 NEEDS_ON_SITE 时显示“待现场处理”标签（标签样式沿用同文件 :580 的现有标签方法）。牧场页「告警」页签内嵌的是紧凑模式，不显示摘要行。
- **刷新联动**：告警中心的批量操作与详情单里的忽略（`Mobile/mobile_app/lib/features/pages/alerts_page.dart:311`、:360）完成后让摘要失效重取——现在只有从牧场页打开的详情单会这么做，批量忽略后牧场角标要等下一轮刷新才变。
- **类型名称单一映射**：新建 `Mobile/mobile_app/lib/features/alerts/domain/alert_type_labels.dart`，一个函数覆盖后端全部 16 类，中英同步；替换四处各自的 switch——严重告警详情单副标题的回落（`ranch_page.dart:1639`）、旧详情单类型标签（`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_detail_sheet.dart:784`）、牧场告警卡（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/alert_card.dart:202`）、告警卡类型徽标（`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_card.dart` 里的类型徽标类）。现有的健康类专用标签函数保留（别处仍按它判空），只去掉“为空就显示类型码”的用法。
- **旧详情单状态**：`alerts_api_repository.dart:118` 的状态映射补 needs_on_site（按当前处理中显示）。
- 「所在围栏」前端不用改：旧详情单已按字段显示（`alert_detail_sheet.dart:415`），后端补字段后自动变好。
- 验证：守卫测试——16 类在中、英文下都得到非类型码的名称（直接列举后端枚举全量，新增类型未配名称时测试失败）；工作台测试——待现场处理标签、摘要行、未读为 0 的透明度；`Mobile/mobile_app/test/features/ranch/critical_alert_label_test.dart` 随改动更新；按 0.4 的阶段三与原型基线做一次截图比对。
- 依赖：T6、T8。估时 0.5–1 天。

### Task 11 · 前端收口与全量预检（硬门槛）

- 清理不再引用的 l10n 键（T0 列出的十个，先全仓确认零引用再删）；gen-l10n 零缺失。
- `./scripts/precheck-ci.sh` 全绿（后端全量单测 + analyze + 前端全量测试）；与基线对比失败集合不扩大。运行期间本机不得有其它 gradle 进程。
- `python3 -I tools/verify_claims.py` 跑 spec、本计划、T0 令牌表，均 0 FAIL。
- 依赖：T7、T9、T10。估时 0.5 天。

---

## 收口（T12–T13）

### Task 12 · dev 部署与端到端走查（主智能体）

- 部署：先 `Mobile/mobile_app/build_web.sh`，再 `cd smart-livestock-server && ./scripts/deploy.sh dev`（本计划含前端改动，必须重建网页）。注意 dev 与 test 共用服务器上的部署目录，这次全量部署会替换共用目录里的网页包，后续对 test 做仅后端部署前要重新核对网页包一致。
- 走查前准备（dev 上实测，2026-12-25）：
  - **设备类告警只有一条造数路径。** dev 后端开着 DeviceHub 消费者，这条通道入库的帧按 THINGSBOARD 实时来源处理，会评估设备类告警；HTTP 遥测接口入库的帧是 HTTP 来源，不评估设备类告警。方法：在 dev 的 RocketMQ 容器里用 mqadmin 的 sendMessage 往主题 DEVICEHUB_TELEMETRY_FRAME 发 DeviceHub 格式消息（字段 frameId、devEui、tbDeviceId、ts、version、properties；version 须为 1；设备须有 DeviceHub 绑定；电量读 battery，防拆读 antiDisassemblyStatus）。
  - **造数对象**：须是已绑定、激活且已安装的设备。2026-12-25 实测 dev 上 13 台已绑定设备里，已安装、且离线窗口落在 7 到 30 天之间的只有 008ab8（EUI 后 6 位，装在农场 1；其余在装且已绑定的设备，要么当天有真实帧，要么已离线超过 30 天进入归档）：它自 2026-12-21 起无帧，当时有一条活跃的离线告警，满 7 天是 2026-12-28，满 30 天归档是 2027-01-20。本组走查须在 2027-01-20 之前完成；走查当天先复核这些状态。
  - **数据来源提醒**：这样写入的遥测行来源是 THINGSBOARD，与真实帧无法区分。只对这一台设备、只发个位数帧，走查报告记下每帧的时间点；结束后按时间窗清理这些遥测行，并把设备的最后在线时间、最后同步时间、电量三列按记录的原值恢复（恢复后它会重新回到“离线满 7 天”的自然状态）。
  - **dev 上没有三级预警牧场。** 2026-12-25 实测 dev 的 5 个牧场全是旧引擎。围栏静默要在两种引擎上各走一遍：走查前把其中一个牧场手工切成 THREE_LEVEL（与 12-12 在 test 农场 1 上的做法相同），优先选没有在线设备上报的牧场；切换语句与原值记入走查报告，走查后切回原值。
- 走查（内建浏览器，对照 spec §8，截图留证）：
  1. 摘要接口字段：`/api/v1/farms/{farmId}/alerts/summary`（以农场 1 为例）返回新字段，恒等式成立。
  2. 底部角标 = 页签角标 = 概览总数 = 三色瓷砖之和 + 出场行；中文与英文各截一组。
  3. #34 的三处入口进入告警中心且过滤正确：围栏页签「告警」瓷砖与区域行徽标用牧场主、牧工两个角色各验一次；站点卡「告警 {n}」胶囊在站点管理页（从围栏页签「管理 ›」进入），只用牧场主验——牧工进不了这个页面。
  4. 静默全链路：用 HTTP 遥测接口回放构造帧序列（围栏评估不按来源门控，这条路可用）——忽略后不重建；升级后重新告警；回到安全状态后清除、再次接近重新告警。三级与旧引擎各走一遍，牧场的告警模式见走查前准备。
  5. 设备离线：出现待现场处理的离线告警；牧场忽略后牧场侧消失、平台设备告警视图仍可见；设备恢复后自动解除并清除静默。造数方法：用走查前准备里选定的设备 008ab8——它离线满 7 天是 2026-12-28，届时调度器自己会把活跃的离线告警升为待现场处理，不需要造数，走查当天等一轮调度（10 分钟）确认即可。牧场忽略这条待现场处理的告警，核对摘要计数与告警中心都不再出现它、平台设备告警视图仍在；再经 DeviceHub 通道给它发一帧当前时间的报文，下一轮调度判它在线，告警自动解除、静默被清。“活跃行满 7 天升为待现场处理”这个时间跳变由调度器单测用可拨动的时钟证明，dev 上验的是升级后的结果与后续行为。
  6. 三类恢复：各验证一次自动解除。造数方法——接第 5 组之后，在同一台设备上经 DeviceHub 通道逐帧发送（每帧 ts 不同，等上一帧入库再发下一帧）。低电：一帧 battery 为 10，出现低电告警；再一帧 battery 为 80，自动解除。防拆：一帧 antiDisassemblyStatus 为 1，出现告警；接着三帧为 0，第三帧后自动解除。时钟：三帧 ts 为未来 6 分钟（超出 5 分钟容差，被拒收），第三帧后出现时钟异常告警；接着三帧 ts 正常，自动解除。每类之后再走一遍“先忽略、后恢复、再触发”，确认恢复时静默被清、再次触发能重新告警。
  7. 告警中心：摘要行、待现场处理标签、全部已读不改当前告警数、批量忽略后牧场角标立即更新。
  8. #154：严重告警弹层详情单副标题不再出现类型码；「所在围栏」显示名称。
  9. 新端点与新参数逐个用真实数据冒烟。
  10. 视觉保真：按令牌表第二部分的基线，390 逻辑宽逐状态截图，与原型基线并排比对（0.4 阶段三的最后一次）。
- 验证：以上 10 组全部通过并出报告；不通过则回到对应 Task 修复后重跑。
- 依赖：T11。估时 1 天。

### Task 13 · 合并、部署与议题回填

- 分支推 origin，建合并请求；描述按规范附工单完成结果清单（spec §8 每项对应的产出与证据、#34 与 #154 的完成结果）。mr-gates 需要非作者批准：批准后重试门禁作业，转绿后用完整提交号钉定合并；合并前再核一次 master 是否被并行线推进。
- 合并后按用户通知部署 test（本计划含前端，test 需重建网页；App 需随下次发版）。
- **议题回填**：在 #34、#154 本日评论之下回复实现情况（合并提交、部署的构建号、改动点）与一步步的验收建议；外发文本先过 `python3 -I tools/verify_claims.py`，0 FAIL 才发。
- 更新 spec 与本计划的状态行、主 TODO #37、知识库。
- 依赖：T12。估时 0.5 天。

---

## 验收对照表（spec §8 → 落点）

| spec 验收项 | 实现落点 | 验证 |
|---|---|---|
| 1 恒等式（角标 = 总数 = 分组之和） | T5、T8、T9 | AlertSummaryTest、角标 widget 测试、T12 第 2 组 |
| 1a 瓷砖构成恒等与完整显示 | T9 | 瓷砖 widget 测试、T12 第 2 组 |
| 1b 中英逐行完整不折行 | T0、T9 | 390 宽度 widget 测试、原型双语 DOM |
| 2 未读仅在告警中心 | T5、T10 | 摘要未读测试、工作台测试、T12 第 7 组 |
| 3 新告警与自动解除加减 | 现有行为 | T12 第 4、6 组 |
| 4 忽略即静默（各类型） | T2、T3、T4 | 引擎、调度器、链路、遥测单测；T12 第 4–6 组 |
| 5 三类恢复自动解除 | T4 | 遥测单测、回放夹具、T12 第 6 组 |
| 6 老化与归档 | T3、T6 | 调度器单测、工作台测试、T12 第 5 组 |
| 7 平台视图不受影响、并发不重复 | T1、T6 | 唯一索引真库测试、平台查询测试 |
| 8 文案统一“当前告警” | T0、T9、T10 | verify_claims、浏览器双语走查 |
| 9 空态 | T9 | 瓷砖 widget 测试 |
| 10 围栏页签告警入口（#34） | T9 | 路由测试、T12 第 3 组 |
| 11 类型名称全量映射（#154） | T10 | 守卫测试、T12 第 8 组 |
| 12 「所在围栏」显示名称（#154） | T6 | AlertDtoTest、T12 第 8 组 |

---

## 风险清单

- **安全**：不新增端点权限；忽略接口的角色限制不变；静默行记录操作人。平台视图始终可见 NEEDS_ON_SITE 行。
- **性能**：摘要接口每次缓存未命中多两条分组查询（走农场索引，10 秒缓存不变）；围栏创建前多一次按牲畜加围栏的索引查询，只在要创建时发生；静默表体量小于告警表，带条件索引覆盖全部查询。
- **并发**：静默 upsert 靠生效唯一索引兜底；忽略与遥测帧并发时，帧处理按牲畜加行锁串行，告警行的活跃唯一索引保证不重复；消息重投幂等。
- **兼容**：
  - 旧版 App：摘要接口的 active 字段原样保留，旧角标继续显示活跃未读；新字段被忽略；旧 App 里 NEEDS_ON_SITE 条目会出现在现场巡检桶并可被忽略（后端接受）；告警详情里的「所在围栏」会直接变好。
  - 开放接口的告警列表在默认状态下会多出 NEEDS_ON_SITE 行，外部调用方若按状态枚举解析需知悉。
  - 发布前已忽略的历史告警不补静默记录，会再重建一次。
  - 帧计数在进程内存里，服务重启后需重新累计 3 帧才解除（只会更晚解除，不会误解除）。
- **部署**：迁移只新增表，回滚旧版本程序包时该表留存无害；dev 与 test 共用部署目录（见 T12）。

## 回滚方案

- 程序：重新部署上一个版本的后端包与网页包即可；alert_suppressions 表保留，旧代码不读它。
- 数据：已被忽略的行状态不变；如需恢复旧行为，清空 alert_suppressions 表即可（下一帧会按旧逻辑重建告警）。

## 未决项（计划按默认值执行，批准时可推翻）

| 编号 | 事项 | 默认 |
|---|---|---|
| OQ-A | 围栏页签「告警」瓷砖的副标是否也改成阶段构成三行（现状是“{n} 个围栏涉及”） | 改，与概览围栏瓷砖一致 |
| OQ-B | 站点卡「告警 {n}」胶囊点击后显示的范围 | 全部围栏类告警（按场区过滤需要新增接口，本次不做） |
| OQ-C | 三类恢复的帧计数存放位置 | 进程内存，重启重新计 |
| OQ-D | 旧语义模式的牧场（告警模式为 LEGACY，即新建牧场的默认值；test 上 10 个牧场里有 9 个，dev 上 5 个牧场全部是）是否也接入围栏静默 | 接入。spec 原文只写了三级预警引擎；旧引擎同样有“忽略后下一帧重建”的毛病。不接入的后果是这些牧场上点忽略，围栏告警照旧回来。设备类告警的静默与牧场模式无关，不受此项影响。已同步写进 spec §2.2（旧语义模式同样适用围栏静默规则） |
| OQ-E | 农场告警列表接口是否纳入 NEEDS_ON_SITE | 纳入，与摘要一致。已同步写进 spec §6 |
| OQ-F | 发布前已忽略的历史告警是否补静默记录 | 不补 |

---

## v1.1 评审回填记录（2026-12-25）

| 编号 | 评审意见 | 回填 |
|---|---|---|
| P2-1 | T4 三类恢复只解除、不清静默 | T4 三条恢复各补“并清除该设备的该类静默记录（无论当时有没有活跃行）”，并写明原因；验证补“先忽略、后恢复、再触发” |
| P2-2 | T3“静默时长达到阈值”口径不清 | 改为“设备离线时长（自设备最后在线时间起算）达到阈值照常升级”；T2 同步改为与 spec §2.2 一致的两个作用域 |
| P2-3 | T5 新增的 CURRENT 筛选值超出 spec §6 | 删掉 CURRENT，只保留 NEEDS_ON_SITE |
| L-1 | T12 第 5 组没有造数方法 | 补走查前准备与第 4、5、6 组的造数方法（dev 实测：设备类告警只能经 DeviceHub 通道造数；dev 没有三级预警牧场） |
| L-2 | 三处行号差 1 | 改为方法签名行；连同自查发现的同类行号一并更正 |
| OQ-D | 建议 spec §2.2 补一句 | 已补；OQ-E 也同步补进 spec §6 |

复核评审意见时另发现并一并修正的三处：

- T3 原文称遥测三类“只在两个实时来源下生效”。实际时钟异常的创建调用在来源门控之前，任何来源都会建。静默判定放在辅助方法入口后三类无论来源一律生效，已改写。
- T3 的离线升级分支缺“未到 30 天归档阈值”的上限，不加会每轮重建；已补。
- T12 原文默认 dev 上有三级预警牧场，实际 5 个牧场全是旧引擎；已写进走查前准备。

---

## v1.2 二审终评回填记录（2026-12-25）

| 编号 | 评审意见 | 回填 |
|---|---|---|
| P2 | spec 残留“静默 ≥7 天”两处（§1.3、§2.2 表） | spec 升 v2.10，改为“设备离线 ≥7 天（自最后在线时间起算）” |
| L-1 | plan 未点名 prototype-to-flutter-fidelity | T0 增 0.4 保真验证流程（三阶段）；令牌表放到 fidelity 目录并写明各阶段做法；T9、T10 的验证各加一次截图比对；T12 增第 10 组 |
| L-2 | 直接建 NEEDS_ON_SITE 行需要域工厂方法 | T2 领域模型增加工厂方法；T3 升级分支指明用它，不走“先建活跃行再老化” |

执行 T0 时自查出并更正的一处事实错误：

- **站点卡「告警 {n}」胶囊不在围栏页签上，而在站点管理页**（标题「围栏预警区域」，从围栏页签的「管理 ›」进入，路由守卫只放行牧场主与 B2B 管理员）。带胶囊的站点卡组件只在站点管理列表页实例化，围栏页签上是分组卡加区域行。spec v2.8–v2.9 与本计划 v1.0–v1.1 都把位置写成了“围栏页签站点卡”，两轮评审也未发现，是画原型两屏、对照实现正本时暴露的。已更正：spec §3.1、§5.4、§7、§8 验收 10、§13；本计划 §0 第 6 条、T9、T12 第 3 组。对 #34 的目标不变——“牧工无入口”由「告警」瓷砖与区域行徽标解决（两个角色都能点），胶囊是给管理者的补充入口。12-25 在 #34 发的处置评论里“牧场主和牧工都能点”一句只对瓷砖成立，实现后回填时说明清楚。
- 同次核实：胶囊本来就只在 n > 0 时渲染，所以是“显示即可点”，不存在数字为 0 的胶囊；共享瓷砖组件已带点击参数，围栏页签只是没传。

T0 完成情况（2026-12-25）：

- 令牌表 `docs/superpowers/fidelity/2026-12-25-alert-count-unification-token-mapping.md`。
- 原型新增围栏页签、站点管理页两屏与四张截图；页面内置隐藏自检，六个状态下数字恒等、中英文无文字截断；已定稿的两屏在 12 个状态下前后逐字一致。
- verify_claims：令牌表、spec v2.10、本计划均 0 FAIL。
- 待办：两屏与令牌表等用户确认（T0 门禁）；Task 1 起的编码等用户明确批准。

---

## v1.3 零偏差核对回填记录（2026-12-26）

用户指令：核查代码质量，确保高保真完全无偏差实现。做法：三个独立只读子智能体分别评审后端代码、前端代码、前端与原型的逐项一致性；主智能体用无头浏览器读出原型 16 个状态下每个元素的位置与计算样式，再用组件测试把真实页面按同一份数据渲染出来量同样的数，逐条复核评审批出的每一项后才改。下列修正全部已在分支上落地并验证。

**原型与实现不符、已按原型修正（均属 T9 / T10 范围）**

| 项 | 原型实测 | 修正前实现 | 修正后 |
|---|---|---|---|
| 概览小节标题红竖条 | 3×11 | 3×10 | 3×11 |
| 竖条与标题间距 | 6 | 5 | 6 |
| 标题字号 / 字重 / 颜色 | 12 / w800 / text-primary | 11 / w700 / 继承主题默认色 | 12 / w800 / text-primary |
| 右侧总数字号 | 10 | 9 | 10 |
| 彩色瓷砖描边 | 保留 1px（透明），内容区左 11 / 上 9 | 无描边，内容区左 10 / 上 8 | 加 1px 透明描边 |
| 琥珀分隔行与上一行间距 | 2（列表间距 1 + 上外边距 1） | 1 | 2 |
| 瓷砖下方图例行 | 方案 C 下隐藏 | 恒显示 | 移除，并删除文案键 |
| 出场入口副标 | 离群 / 待归栏 · 点进告警中心（英文带 tap to view） | 离群 / 待归栏 | 补后缀 |
| 英文标题 / 设备标签 | Current alerts / Devices | Current Alerts / Device | 按原型更正 |
| 围栏页签无数字副标行高 | 1.4 | 1.3 | 1.4 |

**独立评审查出的真错、已修正**

- 告警中心点「全部已读」或详情里的「标记已读」后，顶部摘要行的未读数不刷新（只刷了列表）——补上摘要刷新，两个新测试锁定；红绿对照成立。
- 工作台控制器 `refresh()` 先写状态后检查请求代际，慢的旧响应会盖掉新筛选结果（主干既有，本分支因新增类型筛选而放大）——改为先检查后写入，新测试用乱序响应锁定。
- 后端工作台类型参数校验抛出的错误文案键 `validation.types.invalid` 在三份语言资源里都不存在，客户端会收到原始键名——补中英默认三份，控制器测试断言中英文案。
- 三级围栏引擎一处注释仍在描述“忽略后下一帧重建”的旧行为——改写。

**核对后不改、理由如下**

- 类型行排序：原型脚本按声明顺序取非零前三，但原型页面的说明文字与本计划、规格都写的是计数降序，演示数据恰好两种顺序结果相同——按设计意图降序实现。
- 告警中心“待现场处理”标签颜色：原型画成中性色，令牌表已声明标签为近似画法、规格 §5.5 明确复用 warning 色系——保持琥珀色。
- 摘要行右侧说明小字与列表下方脚注：只在原型里出现、没有英文版——是给评审看的说明，不是界面文案。
- 字体行高 0.2–0.4 像素差：Flutter 渲染引擎把文字行高取整到整像素，属渲染机制，代码层消不掉；数值测试对这类项按半个像素容差核对。

**验证证据**

- 新增 `Mobile/mobile_app/test/features/ranch/ranch_alert_section_fidelity_metrics_test.dart`：概览“当前告警”段三个状态共 114 项实测值逐项等于原型值，全部通过（修正前同一测试在当前态报 18 项不等）。
- `flutter test test/features/ranch test/features/alerts test/app`：307 项全部通过（含新增 6 项）。
- 后端 `AlertWorkbenchControllerTest` 5 项、三级围栏引擎两组测试通过（cleanTest 后重跑）。

---

## v1.4 裁决执行记录（2026-12-26）

用户对 dev 走查报告里的两项待决事项都选了甲。

**① #34：改后端筛选（提交 `2f21b630`、`0b6ede10`）**

- 改动：告警中心工作台里，“围栏”资产筛选与资产计数卡的判定，由“条目的主资产是围栏”改为“条目内含至少一条围栏类告警”（越界 / 接近 / 区域接近）；带围栏编号时同样适用。归类规则 REQ-LVS-002.1 不动，前端四处入口不动，其它资产筛选不变。
- 验证：工作台服务单元测试 13 项全过，其中两个新用例做了红绿对照（换回修正前的实现恰好这两个变红）；独立只读评审查后无阻断问题，指出的两处注释措辞已改；部署 dev（构建 b949）后，用接口造一条带牲畜的围栏越界告警（设备 `1264be`、牲畜 SL-2024-051、围栏 Watering Zone），工作台接口带 asset=fence 由 0 条变 1 条，四处入口点进去都是「围栏」芯片选中、列表“已显示 1 / 1”。
- 文档：规格升 v2.12（§6 / §8 / §10 / §13）。

**② 三类恢复在 dev 验证（往共享设备接入总线发帧）**

- 发帧前的只读核对：共享总线上消费者组 devicehub-livestock 只有 dev 应用一个客户端（10.255.2.7）；服务器上只有 dev 应用的环境变量开了设备接入总线，test 应用与停车应用都没开，test 应用日志无消费者启动记录。
- 做法：设备 `1264ef` 临时装到牲畜 311（农场 1），逐帧发送并等上一帧落地再发下一帧（总线不保证顺序）。帧不带定位，只带电量与防拆状态，避免定位、轨迹与围栏评估的副作用。共 29 帧：低电 6 帧、防拆 9 帧、时钟 14 帧（未来时间戳的帧会被拒收，不写任何数据）。
- 结果：三类都走通了“建告警 → 忽略 → 同条件不重建 → 条件恢复后静默被清除 → 再次发生重新告警 → 恢复后自动解除”；解除原因分别为 BATTERY_RECOVERED / TAMPER_CLEARED / CLOCK_SYNCED；电量在 20–25 之间不触发也不恢复。
- 恢复：卸载；删除 21 行遥测、6 条测试告警、3 条静默记录、2 行质量标记；设备行与测试前快照逐列相同，各表计数回到基线。
