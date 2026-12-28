# 议题 #140 区域围栏出栏位置证据门 实施计划（T0–T7）

> 状态：**v1.1（T0–T6 已完成，验证全部通过；T7 部署与收口进行中）**；依据 spec v1.1：`docs/superpowers/specs/2026-12-27-issue140-zone-exit-entry-evidence-spec.md`。v1.1 相对 v1：证据 3 改为按牲畜佩戴区间取数并去掉精度排除；证据 2 改为按该牲畜在该围栏上的告警行判断；新增“真库真上下文回放”并安排在引擎接入之前先跑红；消费端级回放与引擎接入拆成两个 Task；现有用例的失败清单按独立评审补齐到 10 个；去掉“FenceInitAssociationExitJourneyTest 必须保持通过”这一步（该用例基线即失败，与本次无关）。
> 执行准则（AGENTS.md“plan 确认后的执行准则”，用户裁决 2026-09-29）：子智能体**串行**逐 Task 实施，每 Task 先过本计划的验证步骤再进下一个；主智能体逐 Task 评审（对照 spec 验收、AGENTS.md 规范、lessons-learned），评审意见由子智能体先评估再执行；全部 Task 完成后主智能体做端到端验证，再部署 dev。
> 分支：`fix/issue140-zone-exit-entry-evidence`（自 origin/master 322e8dbc 拉出，工作树 `.agents/worktrees/issue140`；**master 禁直推**，最终走 MR）。
> 改动性质：纯后端规则改动。**不涉及** Flyway 迁移、实体、`smart-livestock-server/shared/`、鉴权逻辑、部署脚本、前端、界面文案。**涉及 Spring 装配**（引擎构造器新增依赖、新增一个 Bean、端口新增方法）→ 目标测试、全量预检、远程集成测试（含 ApplicationContextBootTest）是硬门槛。
> 服务端每 Task 完成即跑目标单测加编译；主智能体复核时加 cleanTest 任务强制重跑，并核对结果 XML 的写入时间。
> 本机跑预检或 gradle 测试期间，不让其他进程在同一工程目录并发跑 gradle。本机没有 Docker，Testcontainers 用例只在远程测试床上跑。

## Task 0 · 视觉保真准备（feature 流程硬性步骤）

- **不适用**：本次没有前端改动、没有界面文案、没有设计令牌。
- 多方案对比图解（真实数据驱动）已归档在 `docs/prototypes/2026-12-27-issue140-exit-licence-options.html`，随本分支入库，作为方案裁决的留档。
- 验证：不适用。依赖：无。

## Task 1 · 历史定位查询：iot 仓储与 ranch 端口

- `smart-livestock-server/src/main/java/com/smartlivestock/iot/domain/repository/GpsLogRepository.java`：新增设备级查询 findByDeviceIdAndRecordedAtBetweenInBox（设备、起止时间、纬度下上限、经度下上限）。
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/infrastructure/persistence/SpringDataGpsLogRepository.java`：新增 JPQL 查询——设备编号、recordedAt 闭区间、source 不等于 MANUAL_IMPORT、纬度与经度落在范围内、排除 (0, 0) 坐标（写法与同文件其他查询一致），按 recordedAt 升序。
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/infrastructure/persistence/JpaGpsLogRepositoryImpl.java`：实现并映射为领域对象。
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/port/dto/GpsFixSample.java`（新增）：记录（纬度、经度、精度米、HDOP、卫星数、定位时间）。
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/port/IoTQueryPort.java`：新增 List<GpsFixSample> findGpsFixesInBoxForLivestock（牲畜编号、起止时间、纬度下上限、经度下上限）。Javadoc 写明按佩戴区间取数的规则、排除 MANUAL_IMPORT 的原因、参数无效时返回空列表。
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/acl/IoTQueryPortImpl.java`（注意 identity 包下有一个同名类，不要动）：实现——参数校验；遍历 installationRepository.findByLivestockId（含已移除的安装记录）；对每段安装计算查询区间 [窗口起点与安装时间较晚者, 窗口终点与移除时间较早者]，结束早于起始则跳过；调用设备级查询；映射为 GpsFixSample。不做多设备合并查询（各段区间不同）。
- 边界：只加方法，不改既有查询；不动消费端；不加索引。
- 验证：
  - `smart-livestock-server/src/test/java/com/smartlivestock/iot/infrastructure/persistence/GpsLogRepositoryIntegrationTest.java` 追加真库用例：时间窗闭区间两端、纬度或经度出界被过滤、MANUAL_IMPORT 被排除、字段映射正确。
  - 新增 `smart-livestock-server/src/test/java/com/smartlivestock/ranch/infrastructure/acl/RanchIoTQueryPortImplGpsFixesTest.java`：参数为空或窗口无效时不查询；单段在佩戴的安装；安装时间晚于窗口起点；移除时间早于窗口终点；区间不重叠；两段安装（换绑）各查一次并合并。
  - 编译与上述本机可跑的目标测试 0 失败。
- 依赖：无。

## Task 2 · 证据服务 FenceEntryEvidenceService

- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceAssociationService.java`：把私有的在内判定公开为 isInsideOrApproaching（围栏、定位点），associate 与 filterInsideLivestock 改为调用它；语义不变（多边形内或缓冲带内，即 SAFE 或 APPROACHING；缓冲带不大于 0 或几何无效时为 false）。
- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/FenceEntryEvidenceService.java`（新增，@Component）：
  - 对外方法接收 FenceAlertContext 与 Fence，返回证据枚举：POSITION、ACTIVE_EPISODE、HISTORY、NONE。
  - 证据 1 位置：上一条可信定位或当前定位 isInsideOrApproaching。
  - 证据 2 进行中告警：alertRepository.findByLivestockIdAndFenceId（牲畜编号、围栏编号）中存在状态为 ACTIVE 的行（任意相位）。
  - 证据 3 历史定位：时间窗 [当前帧 recordedAt − 7 天, recordedAt]（recordedAt 为空取当前时间）；包围盒 = 顶点经纬度最小最大值外扩一个缓冲带再加 20 米余量，换算用保守常量（每度 110,000 米，经度再除以围栏中心纬度的余弦）；调用 findGpsFixesInBoxForLivestock（按牲畜编号）；逐点做可信过滤（spec 4.3：HDOP 有值时不超过 5、卫星数有值时不少于 4、精度不参与排除）后 isInsideOrApproaching。
  - 常量：回看窗口 7 天、包围盒余量 20 米、每度 110,000 米；HDOP 与卫星数门槛引用引擎抽出的包内常量。
- 边界：证据服务不做任何写入；不保存状态；不处理边界围栏的判断（由调用方限定作用对象）；证据 3 的查询失败不捕获、不放行，与引擎其他查询一致。
- 验证：
  - `smart-livestock-server/src/test/java/com/smartlivestock/ranch/application/fence/FenceAssociationServiceTest.java` 追加：公开方法对多边形内、缓冲带内、缓冲带外、几何无效四种输入的结果。
  - 新增 `smart-livestock-server/src/test/java/com/smartlivestock/ranch/application/fence/FenceEntryEvidenceServiceTest.java`：三类证据各自的成立与不成立；短路顺序（证据 1 成立时不查告警与历史，证据 2 成立时不查历史）；可信过滤边界（HDOP 5 与 5.1、卫星 4 与 3、空值不排除、精度 300 不排除）；时间窗基准与空值回退；牲畜编号与包围盒按预期传给端口（用一个矩形围栏算出预期经纬度范围）；端口返回为空时证据 3 为 NONE。
  - 编译与目标测试 0 失败。
- 依赖：T1。

## Task 3 · 真库真上下文回放测试（引擎接入之前，必须跑红）

- 新增 `smart-livestock-server/src/test/java/com/smartlivestock/ranch/infrastructure/mq/Issue140FenceMovedAwayReplayTest.java`：照 ApplicationContextBootTest 的方式启动完整上下文（MOCK web 环境、test 配置档、带 disabledWithoutDocker 的 Testcontainers、Redis 边车、DirtiesContext AFTER_CLASS）；放在 integration 包之外，远程脚本的默认集会跑。
- 夹具资源：`smart-livestock-server/src/test/resources/fixtures/issue140/device-307-gps-7d.csv`（spec 7.1，143 行，主智能体已从 test 库只读导出生成，内容不改）。
- 夹具步骤：用 SQL 插入设备（TRACKER）、站点、牲畜（绑定站点）、安装记录；把农场 1 的告警模式设为三级预警；每次喂帧都先用 iot 仓储把定位行写库、再调用真实的 GpsLogEventConsumer.onMessage（与生产顺序一致）。
- 主用例（复现 #140 的机制）：在对照轮廓位置建区域围栏（经产品应用服务，开出栏告警、缓冲带 50 米、绑定牲畜所在站点）→ 回放事发前的抽稀定位 → 经产品应用服务把围栏移到西南角替代轮廓位置 → 回放事发 12 帧 → 断言该牲畜在该围栏上没有任何围栏告警，且关联行来源仍是建栏初始化、创建时间没有被刷新。
- 对照用例：同样准备但不移动围栏 → 第 8 帧后存在一条进行中的出栏告警 → 第 10 帧后该告警已解除。
- 类注释写明：替代轮廓、夹具来源、为什么放在 integration 包之外。
- 验证：本机编译通过；远程测试床用 target 参数单独跑这个类——**主用例必须失败**（现有代码在第 1 帧就新建远离告警），对照用例必须通过；把失败输出留存作为红的一侧。主用例失败的原因必须是“出现了不该有的出栏告警”，否则先修夹具。
- 依赖：T1（不依赖 T2）。

## Task 4 · 引擎接入（转绿）与现有用例补夹具

- `smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java`：
  - 构造器新增依赖 FenceEntryEvidenceService。
  - 把帧质量门里的 HDOP 上限 5 与卫星数下限 4 抽成包内常量，skipPoorGeometryFrame 改用常量（行为不变），供证据服务引用同一口径。
  - createEpisode：在“相位为空或 SAFE”的早退之后、静默检查之前，对区域围栏的 JUST_LEFT / FAR 相位调用证据服务；结果为 NONE 时记审计日志后返回（不建行、不做静默检查）。
  - holdZoneExit：在既有三个条件之后追加“证据不为 NONE”，否则返回，不写扣留关联行。
  - 审计日志按 spec 4.7：audit.fence.zoneExitEvidence，含 livestock、fence、phase、path（CREATE / HOLD）、result、source。
  - 更新类注释与 holdZoneExit、openPersistentOutsideEpisode 的注释：区域围栏的出栏告警需要位置证据；openPersistentOutsideEpisode 的返回值表示“尝试过开案”，是否建行以证据门为准。
- 三个手工构造引擎的测试类补构造器参数：ThreeLevelFenceAlertEngineTest、ThreeLevelFenceAlertEngineLifecycleTest、`smart-livestock-server/src/test/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumerHistoricalReplayTest.java`（用全限定名构造）。证据服务用真实的 FenceAssociationService 加 mock 的告警仓储与 IoTQueryPort 组装，保证证据 1 按真实几何判断。
- 独立评审推演出的失败清单（10 个）。**逐条先确认失败原因确实是“缺位置证据”，再补证据夹具，不改断言**；实际失败清单与之不同时，以实际为准并在报告里列出差异：
  - ThreeLevelFenceAlertEngineTest：dismissedEpisodeIsRecreatedOnTheNextCredibleFix（补：历史栏内定位）、anActiveEpisodeOlderThanSevenDaysStillAdvances（补：该围栏上 ACTIVE 的告警行）、deepExitWithoutStepsIsHeldThenOpensOnTheSecondFrame（补：历史栏内定位）、shallowPersistentOutsideNeverOpensAnEpisode（补：历史栏内定位，否则第 2 帧不再扣留）、exitHeldAssociationRowLetsAnOldFenceOpenOnTheSecondFrame（补：历史栏内定位）、justLeftToFarUpgradeSkipsTheExcursionThreshold（补：该围栏上 ACTIVE 的告警行）；
  - ThreeLevelFenceAlertEngineLifecycleTest：dismissedZoneEpisodeIsRecreated（补：历史栏内定位）；
  - GpsLogEventConsumerHistoricalReplayTest：s2_fb98e_shallowExcursionHeldTwiceWithExitHeldRow（补：历史定位查询返回 07:18:26 栏内帧）、s3_morningWalk_gradedFirstFrameOpensFarAndReturnResolves（补：历史定位查询返回 02:18 栏内帧）、s4_justLeftToFarUpgradeSkipsExcursionThreshold（补：历史定位查询返回栏内帧）。
  - 夹具要贴着场景的真实数据补（该场景里牲畜确实在栏内的那一帧），不要随便塞一个栏内点。
- 新增引擎用例：恢复帧仅历史关联不开案不扣留；长时间断档同理；持续栏外开案无证据不开、有证据开；解除后重建无证据不重建；进行中告警由刚离开升级到远离照旧；未获证据的扣留不写关联行；边界围栏与没开出栏告警的区域不调用证据服务（验证零交互）。
- 边界：不改关联集算法、不改确认谓词、不改解除与清静默逻辑、不改 FenceAlertLifecycleService 与聚合服务、不改 LEGACY 引擎。
- 验证：编译；目标测试 ThreeLevelFenceAlertEngineTest、ThreeLevelFenceAlertEngineLifecycleTest、GpsLogEventConsumerHistoricalReplayTest、FenceEntryEvidenceServiceTest、FenceAlertLifecycleServiceTest、FenceStateMachineTest、FenceAssociationServiceTest 加 cleanTest 重跑 0 失败，并核对结果 XML 时间；远程测试床重跑 Task 3 的类，主用例必须转为通过。
- 依赖：T2、T3。

## Task 5 · 消费端级回放（真实序列，设备误差取事发值）

- 新增 `smart-livestock-server/src/test/java/com/smartlivestock/ranch/infrastructure/mq/GpsLogEventConsumerIssue140ReplayTest.java`：写法照 GpsLogEventConsumerHistoricalReplayTest——真实消费端、真实引擎（真实几何、分类器、状态机、关联、聚合），只对仓储打桩；读同一个夹具资源文件；设备误差取 93.94 米；端口的历史定位查询用夹具数据按请求的包围盒过滤后返回；模型假设（没有进行中的告警，关联只有历史来源）写在类注释里。
- 断言按 spec 7.2：替代轮廓下第 1–8、10、11 帧不创建告警、不写扣留关联行；对照轮廓下第 8 帧被扣留并写扣留关联行、第 10 帧不创建；对照轮廓下在第 8 帧后补一帧合成栏外定位（10 分钟后同一位置，标明是合成帧）后创建远离告警、第 10 帧回栏后解除。
- 边界：只新增测试，不改生产代码。
- 验证：该测试类 0 失败；红的一侧由 Task 3 的真库真上下文用例提供，这里不再做短路证据门的反向验证。
- 依赖：T4。

## Task 6 · 全量验证

- 顺序执行，前一步通过才进下一步：
  1. 在 smart-livestock-server 目录执行编译。
  2. 同目录执行目标测试并加 cleanTest 强制重跑：Task 1–5 涉及的测试类。
  3. 回到仓库根目录执行 `./scripts/precheck-ci.sh`（约 6–17 分钟），0 失败。
  4. 仓库根目录执行 `./scripts/remote-integration-test.sh`（默认的 CI 等效集，含 integration 包以外的 Testcontainers 用例：包围盒查询真库用例、Task 3 的真库真上下文回放），0 失败。
  5. 同脚本加 target 参数单独指定 ApplicationContextBootTest，取上下文启动证据（保留输出中的启动成功行）。
- 说明：integration 包的 Journey 批次长期未维护、不在默认集里；其中 FenceInitAssociationExitJourneyTest 在改动之前就失败（边界围栏的两帧确认，与本次无关），本次不修、不作为门禁，另记待办。
- 验证：各步的实际命令与结果摘要写入交付说明；出现失败按最近提交定位，不带失败进入 Task 7。
- 依赖：T5。

## Task 7 · 部署、复验与收口

- **7a 提交与评审**：主智能体做端到端验证后提交（conventional 提交），推送分支到本地 GitLab，建 MR；MR 描述含“工单完成结果清单”一节，不写 Closes / Fixes 关键词，不写内网地址。合并请求须由你批准。
- **7b dev 部署**：在 smart-livestock-server 目录执行 `./scripts/deploy.sh dev`。只部署后端时按既有做法处理网页包与证书，生效判据为容器内程序包的哈希与种子账号登录 200。
- **7c dev 实机回放（可选，需你明确同意后才做，会改 dev 数据）**：
  1. 只读核对 dev 各牧场的告警模式与可用的测试设备；
  2. **先查这台测试设备近 7 天的真实定位是否落在替代轮廓的包围盒（含缓冲带与余量）内**——有交点时证据 3 会放行，“预期不开案”就不成立，要换设备或换轮廓；
  3. 在你同意的范围内准备三级预警牧场与一台测试设备；
  4. 建对照轮廓区域（开出栏告警、缓冲带 50 米），让设备落在栏内；注入一帧栏内可信定位建立历史；再把区域移到西南角替代轮廓的位置；
  5. 用 HTTP 遥测通道按 12-17 序列注帧：预期不开出栏告警、不写扣留关联行；
  6. 对照：把区域移回原位，注一帧栏外定位与其后一帧：预开出栏告警；
  7. 清理：删除测试区域与测试告警，删除本次注入的定位记录（按明确时间窗与来源），恢复设备快照，恢复牧场告警模式。
  说明：Task 3 的真库真上下文回放已经在真实数据库与真实消费链上覆盖了同一场景，dev 实机回放的价值是“部署包里再看一次”，可以不做。
- **7d test 部署**：等你通知后执行；部署后 QA 复验（回放测试报告加自然数据观察），复验通过后在议题 #140 留评论并关单（沿用 2026-12-25“不由研发关单、由 QA 关”的做法；如要换人关请说明）。
- **7e 文档**：主 TODO 勾销并注明日期，并把 FenceInitAssociationExitJourneyTest 基线失败记入低优先挂账；图解、spec、plan 随 MR 入库；实施记录写入 `docs/testing/`（命令与结果）。
- 依赖：T6。

## 可选项（默认不做，除非你明确要）

- **运行开关**：给证据门加一个配置项（关闭 / 只记录不拦截 / 拦截，默认拦截）。代价是多一个配置键、三种模式的测试与配置绑定验证，约增加半天。不做开关时的回退方式是回退提交并重新部署。

## 里程碑与回滚

| 里程碑 | 内容 | 判据 |
|---|---|---|
| M1 | T1–T2 完成 | 查询与证据服务单测全绿 |
| M2 | T3 完成 | 真库真上下文回放：主用例红、对照用例绿 |
| M3 | T4–T5 完成 | 引擎新旧用例全绿，T3 主用例转绿，消费端级回放全绿 |
| M4 | T6 完成 | 预检与远程集成测试 0 失败，上下文启动证据到手 |
| M5 | MR 合并、dev 部署判活 | 你批准合并；dev 判活通过 |
| M6 | QA 复验、关单 | test 部署后复验通过 |

- 回滚：没有表结构变更，回退合并提交并重新部署即可；已产生的告警行与关联行不需要处理。
- 风险点：T4 修改现有用例夹具时必须逐条确认失败原因；T6 预检耗时长，等待期间保持会话不结束。

## 验收对照（spec 第 6 节 → Task）

| 验收点 | 覆盖任务 |
|---|---|
| AC1 恢复帧在从未进过的区域上不开案、不扣留 | T3 主用例（真库真上下文）、T5（消费端级，替代轮廓） |
| AC2 对照轮廓下出栏后开案、回栏解除 | T3 对照用例、T5 |
| AC3 真实出栏两条确认路径不变 | T4 既有用例全绿 |
| AC4 扣留与扣留后第二帧开案不变 | T4 补夹具的既有用例、T5 |
| AC5 进行中告警的升级、解除、清静默不变 | T4 新增与既有用例 |
| AC6 解除后重建 | T4 新增用例 |
| AC7 边界围栏、没开出栏告警的区域、LEGACY 零变化 | T4 新增用例（零交互）、LEGACY 引擎既有用例 |
| AC8 目标测试、预检、远程集成测试、上下文启动证据 | T6 |
| AC9 真库真上下文回放，改动前红、改动后绿 | T3（红）→ T4（绿）→ T6（默认集复跑） |
| AC10 dev 实机回放（可选） | T7 7c |
| AC11 test 部署后 QA 复验 | T7 7d |
