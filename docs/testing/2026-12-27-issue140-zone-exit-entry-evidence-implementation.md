# 议题 #140 区域围栏出栏位置证据门 实施记录

| 项 | 内容 |
|---|---|
| 日期 | 2026-12-27 |
| 议题 | GitLab #140 [BUG][模型] 恢复帧对从未进入的关联围栏创建 FAR 告警 |
| 分支 | fix/issue140-zone-exit-entry-evidence（自 master 322e8dbc 拉出）；合并请求 !154 |
| dev 部署 | 2026-12-27 19:50（北京时间）完成，仅后端；判活见第八节 |
| 设计与计划 | `docs/superpowers/specs/2026-12-27-issue140-zone-exit-entry-evidence-spec.md`（v1.1）、`docs/superpowers/plans/2026-12-27-issue140-zone-exit-entry-evidence-plan.md`（v1.1） |
| 证据目录 | `docs/testing/evidence/issue-140-2026-12-27/`（7 份文本） |
| 执行 | 子智能体串行实施 T1–T5，主智能体逐任务评审并复核；T6 全量验证由主智能体执行 |

## 一、结论

修复已实现，本机与远程测试床的验证全部通过，并已部署 dev（判活通过）。没有表结构变更，没有前端与界面文案改动。合并请求 !154 等待批准；test 部署等通知。

修复内容一句话：区域围栏要新开出栏告警、或先扣留之前，必须有“这头牲畜进过当前轮廓”的位置证据；没有证据就不开案、不扣留。

## 二、改动清单

生产代码（9 个文件，均在 smart-livestock-server 下）：

| 文件 | 改动 |
|---|---|
| ranch/application/fence/ThreeLevelFenceAlertEngine.java | 在 createEpisode（开新案）与 holdZoneExit（扣留）两个入口加证据门，只对区域围栏的 JUST_LEFT / FAR 相位生效；每次判定记审计日志；帧质量门的两个阈值抽成包内常量 |
| ranch/application/fence/FenceEntryEvidenceService.java（新增） | 位置证据判断：上一条或当前可信定位在内 → 该围栏上有进行中的告警 → 该牲畜近 7 天有栏内可信定位；命中即停，无状态 |
| ranch/application/fence/FenceAssociationService.java | 在内判定由私有改为公开（isInsideOrApproaching），语义不变 |
| ranch/domain/port/IoTQueryPort.java、ranch/infrastructure/acl/IoTQueryPortImpl.java | 新增按牲畜取定位的查询：按佩戴区间逐段取数，排除 MANUAL_IMPORT |
| ranch/domain/port/dto/GpsFixSample.java（新增） | 定位样本的只读投影 |
| iot/domain/repository/GpsLogRepository.java、iot/infrastructure/persistence/SpringDataGpsLogRepository.java、JpaGpsLogRepositoryImpl.java | 新增设备级的“时间窗加经纬度包围盒”查询 |

测试：

| 类型 | 文件 |
|---|---|
| 新增 | RanchIoTQueryPortImplGpsFixesTest、FenceEntryEvidenceServiceTest、Issue140ReplayFixture、Issue140ReplayFixtureTest、Issue140FenceMovedAwayReplayTest（真库真上下文）、GpsLogEventConsumerIssue140ReplayTest（消费端级）、夹具 fixtures/issue140/device-307-gps-7d.csv |
| 修改 | GpsLogRepositoryIntegrationTest（追加 5 个真库用例）、FenceAssociationServiceTest（追加 4 个）、ThreeLevelFenceAlertEngineTest（新增 6 个用例、6 处补证据夹具）、ThreeLevelFenceAlertEngineLifecycleTest（1 处补夹具）、GpsLogEventConsumerHistoricalReplayTest（3 处补夹具） |

## 三、验证记录（实际执行的命令与结果）

| 步骤 | 命令 | 结果 |
|---|---|---|
| 基线（改动前） | 本机目标测试 7 个类 | 101 项，0 失败 |
| 基线（改动前） | 远程测试床定点跑 FenceInitAssociationExitJourneyTest | 失败：期望 1 条越界告警，实际 0 条（存量问题，见第六节） |
| T1 查询与端口 | 本机单测；远程定点跑 GpsLogRepositoryIntegrationTest | 本机 5 项 0 失败；远程 8 项 0 失败 |
| T2 证据服务 | 本机目标测试 | 证据服务 19、关联服务 13、引擎 57 项，0 失败 |
| T3 真库回放（引擎接入前） | 远程定点跑 Issue140FenceMovedAwayReplayTest | 主用例失败（期望 0 条告警，实际 1 条）；对照用例通过 |
| T4 引擎接入 | 本机目标测试；远程复跑 T3 的类 | 第一次跑出 10 个失败，与独立评审的清单逐条一致，全部确认为“缺位置证据”，补证据夹具后 122 项 0 失败；远程主用例转为通过（10 次开案尝试全部被拒） |
| T5 消费端级回放 | 本机目标测试 | 3 个场景 3 项，0 失败 |
| T6 目标测试 | 14 个类，加 cleanTest 强制重跑 | 172 项，0 失败 |
| T6 本机预检 | 仓库根目录 ./scripts/precheck-ci.sh | 全绿：后端全量 3034 项 0 失败（74 项需要 Docker 的用例本机跳过）；前端静态检查 64 条提示（信息与警告级，不致命，本次没有改前端）；前端测试 1350 项通过 |
| T6 远程集成 | 仓库根目录 ./scripts/remote-integration-test.sh（默认集） | 502 个结果文件，3034 项，0 失败，1 跳过 |

上下文启动证据：默认集里的 ApplicationContextBootTest 通过，测试床日志为“Started ApplicationContextBootTest in 19.544 seconds”。

红绿对照（证据 05）：

- 引擎接入前，围栏被移走后回放事发 12 帧，日志出现“Created FAR alert … key [alert.fence.escape]”，缺陷在真库、真实消费链上复现。
- 引擎接入后，同一用例 10 帧（第 1–8、10、11 帧）每次开案尝试都是“result=DENIED source=NONE”，没有告警；对照用例第 8 帧出栏时“result=GRANTED source=POSITION”，正常开出告警，回栏后解除。

## 四、与最初方案不同的地方

| # | 最初方案 | 实际实现 | 原因 |
|---|---|---|---|
| 1 | 证据 3 按当前设备查近 7 天定位 | 按牲畜的佩戴区间查：对每段与窗口重叠的安装记录，只读该设备装在这头牲畜身上期间的定位 | 按设备查的话，项圈换绑后 7 天内新项圈下没有这头牛进过区域的记录，“先扣留、第二帧开案”会漏报；按佩戴区间同时避免新牛继承旧牛的记录 |
| 2 | 可信定位要求精度不超过 100 米 | 精度不参与排除，只看 HDOP（有值时不超过 5）与卫星数（有值时不少于 4） | 独立评审指出部分固件上报的精度虚高（实测有 300 米），保留这个条件会让这类设备的区域出栏告警永远开不出来；引擎对精度本来就是封顶参与、不作排除 |
| 3 | 证据 2 取该牲畜全部进行中的围栏告警 | 取该牲畜在该围栏上的告警行并按状态过滤 | 查询更聚焦，与引擎里同一对“牲畜、围栏”的既有读法一致 |
| 4 | 回放夹具用真实坐标 | 坐标统一平移（纬度加 0.3、经度加 0.4） | 与议题 #23 回放夹具的惯例一致：仓库会同步到公开镜像，真实位置不进仓库 |
| 5 | 把 FenceInitAssociationExitJourneyTest 当作端到端门禁 | 不作为门禁，另记待办 | 该用例在改动之前就失败，且它建的是边界围栏，不经过证据门；区域围栏的端到端证据由新增的真库回放提供 |

## 五、行为变化与审计日志

| # | 变化 | 现状 | 修复后 |
|---|---|---|---|
| ① | 真出栏后超过 7 天没再进过该区域，且出栏告警已全部解除 | 每次解除后下一帧重建，没有期限 | 不再自动重开 |
| ② | 围栏被移走后，原先在栏内、现在栏外的牲畜 | 有的报、有的不报 | 一律不报 |
| ③ | 上一条与当前可信定位都在栏外，且近 7 天没有可信的栏内定位 | 靠扣留关联行开案 | 不开案 |

不变的部分：真实出栏的两条确认路径、扣留后第二帧开案、进行中告警的升级与解除、回栏清除忽略、边界围栏聚合、没开出栏告警的区域、LEGACY 模式牧场。

审计日志：每次开案尝试与扣留各记一条 audit.fence.zoneExitEvidence，含牲畜编号、围栏编号、相位、路径（CREATE 或 HOLD）、结果（GRANTED 或 DENIED）与命中的证据来源。

连带影响：出栏分级验证用过的“围栏杠杆”手法（设备不动、移动围栏造越界）不再有保证，除非牲畜近 7 天的定位恰好落在新轮廓或缓冲带内；以后验证出栏分级改用回放注帧或真实移动。

## 六、遗留与已知风险

- FenceInitAssociationExitJourneyTest（integration 包）在改动前就失败：它建的是边界围栏、只注入一帧栏外定位，2026-12-15 的两帧确认上线后没有更新。与本次无关，已记入主 TODO 的低优先挂账。
- 修复前已生效的误报行不会自动消失；人工解除后不会再重开。
- 该围栏上仍有进行中的告警时，证据门不拦截（刻意保留的升级通道）。
- 定位历史里也有被消费端判为漂移的原始点；偶发落进区域轮廓或缓冲带的漂移点会授予证据，方向是多报一次、不是漏报。
- 牲畜贴着缓冲带外侧长期活动时，每帧要对包围盒内的全部样本做多边形判断；量受上报频率与 7 天窗口限制，上线后靠审计日志观察。

## 七、上线所需

- 日志：关注 audit.fence.zoneExitEvidence 里 result=DENIED 的数量与分布；真实出栏若被误拒，会表现为某个“牲畜、围栏”组合持续出现 DENIED 且 source=NONE。
- 回滚：没有表结构变更，回退本合并请求并重新部署即可；已产生的告警行与关联行不需要处理。
- 部署后核对：容器内程序包的校验值等于本地构建产物；种子账号登录成功；随后观察审计日志。

## 八、dev 部署与判活（2026-12-27 19:50，北京时间）

部署前的只读核对：

- 网页包：dev 容器、test 容器与服务器共用部署目录三处 main.dart.js 的校验值一致，只部署后端不会改动网页。
- 证书：dev 容器与共用目录里的证书一致；部署前把这份证书取到工作树，脚本没有新生成。
- 迁移基线：dev 库已应用的迁移与本分支一致（多出的 3 个版本是代码里的 Java 迁移），没有待执行的新迁移。
- 最近 20 分钟 dev 的请求全部来自监控探针，没有人在用。
- 部署脚本的同步带删除选项，而服务器共用目录里有一批不在版本库里的文件（瓦片地图数据、App 安装包与版本清单、工具残留）。先把它们从主检出补齐到工作树，再用与脚本相同参数做试运行同步，确认只会删除缓存与残留文件，才执行部署。

部署结果：

| 检查项 | 结果 |
|---|---|
| 容器内程序包的校验值 | 与本地构建产物一致（bc393800…） |
| 网页包 | 校验值与部署前一致，网页没有变化 |
| 应用启动 | Started SmartLivestockApplication in 19.511 seconds |
| 迁移 | Successfully validated 153 migrations；Schema is up to date. No migration necessary. |
| 应用错误日志 | 启动以来 0 条 ERROR |
| 种子账号登录 | HTTP 200 |
| 接口冒烟（牧场、围栏、告警、牲畜、告警汇总） | 全部 HTTP 200 |
| 前端入口、瓦片服务 | 入口验证通过；瓦片服务 healthy |

过程说明：部署脚本在“验证前端入口”一步因应用仍在启动窗口而假失败（入口探针拿到 502），按既有做法等应用就绪后手动补做了入口验证与瓦片数据同步两步；镜像清理一步没有执行，留给下次部署。构建序号在部署后会加一，已还原。

说明：程序包文件名里的构建号不是发布号；dev 当前运行的是本分支的工作树构建，不含版本号。

<details><summary>研发核对用（QA 可跳过）</summary>

- 证据门的落点：createEpisode 在“相位为空或 SAFE”的早退之后、静默检查之前；holdZoneExit 在既有的三个早退条件之后、写扣留关联行之前。四个开案入口（状态迁移、持续栏外开案、解除后重建、重新基线的区域分支）都汇到 createEpisode。
- 证据 3 的取数：端口实现遍历 installationRepository.findByLivestockId（含已移除的安装记录），对每段用 [窗口起点与安装时间较晚者, 窗口终点与移除时间较早者] 调设备级包围盒查询；不做多设备合并查询。
- 事件时序：定位行写入与事件发布在同一事务里、事件在提交前发出，证据 3 可能读不到当前帧；它依赖的是早已提交的历史行，方向安全。
- 证据 3 的查询失败不捕获、不放行，与引擎里其他查询一致。
- 现有用例里“只靠历史关联、没有位置证据”的 10 个用例清单与补的夹具，见实施计划 Task 4。

</details>
