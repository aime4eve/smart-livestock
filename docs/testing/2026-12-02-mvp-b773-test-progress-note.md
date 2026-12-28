# 以下是**智慧畜牧 MVP 测试进展**（数据来自提测单表格 + 群聊记录，截至今晚 21:30）：

## 总体计划
- 提测 12-02，测试周期 1 周（**12-02 ~ 12-09**），计划发版 **12-16**，版本 0.7.7+b773
- 欧总要求：本周完成验证并产品基线化；提测单共 **81 个功能点**，另附 19 条“围栏验证专项”实测用例

## 量化进展（提测单“工作事项”表）
| 状态            | 数量   | 占比    | 说明                                                         |
| --------------- | ------ | ------- | ------------------------------------------------------------ |
| 已测完          | 20     | 25%     | 登录、围栏列表、告警中心列表、牲畜管理、轨迹回放、设备管理等 |
| 测试中          | 16     | 20%     | 围栏表单（GPX/走边界）、告警详情/通知、订阅管理、信号覆盖诊断、疫病防控等 |
| 存在 Bug 待复测 | 1      | 1%      | 晨报卡（健康率/在养头数统计，稿面数字口径问题）              |
| **未开始**      | **44** | **54%** | 集中在：数智孪生 7 项（发热/消化/发情/分娩/饮水/AI 异常）、B 端控制台 6 项、平台后台 18 项、Open API 4 项、服务端引擎 8 项、缺陷回归 2 项 |

**围栏专项**：19 条户外实测用例“实际结果”列**全部空白**——尚无一条正式执行通过记录。12-04 实测发现的 14 个问题（50m 缓冲带不告警、告警角标/详情串号、轨迹漂移等）仍待伍总修复后复验。

## 时间线与阻塞
- **12-08**：计划第一轮 12-09 完成（因测试经理投入科创已顺延一天）
- **12-09 全天**：因机房停电→云平台故障，畜牧 App 不可用，**测试实际中断一整天**，且服务器硬盘告警待更换，可能继续影响 12-10
- **今晚 19:26**：李永雪承诺“明天（12-10）测完发出结果”

## 结论与风险
- 完成率约 **46%**（已测完+测试中），周期已到截止日，**进度已确定落后计划 1 天以上**
- 最大风险链：服务器故障未闭环 → 12-10 复测存疑 → 44 个未开始项（尤其平台后台/服务端引擎）排期吃紧 → **12-16 发版和产品基线化目标受威胁**
- 建议：12-10 恢复后优先补围栏专项 19 条用例（核心验收链路），未开始项按“服务端引擎→数智孪生→后台管理”排优先级，同时向欧总同步基线化时间调整方案（与复盘报告 P0-3 行动项一致）

需要的话，我可以把这份进展同步成一段消息发到群里，或在复盘报告里追加“测试进展”章节。



# 以下是对高级测试人员产出的评价：

以下这段话基于群聊记录和提测单的真实数据整理，站在公司立场、以交付目标为锚点，可直接发给李永雪：---李永雪：围栏功能是智慧畜牧解决方案面向客户的核心价值（资产防走失），也是本次产品基线化的首要验收项。作为高级测试人员，你在这项任务上有几个问题需要正视：一是**测试执行无标准记录**，提测单“围栏验证专项”19 条用例的实际结果至今全部空白，12-04 的实地测试只做了阶段性口头同步，周总当场明确要求“按测试部标准出测试结果”，你答复“全部测完后再出报告”，至今没有任何标准产出，用例不逐条记录、问题不闭环验证，测试质量就无法衡量，这不是高级测试应有的工作方式；二是**缺陷管理不严谨**，实测发现的 14 个问题以叙事形式发在群里，未按议题单规范落单、缺少复现步骤和证据附件，12-07 还需要伍总提醒你去议题单补充“事实证据”，直接影响开发定位效率和回归统计；三是**进度与风险意识不足**，测试周期 12-02 至 12-09 今日已到期、第一轮原定 12-09 完成，你 12-08 才通报因投入科创顺延，12-09 环境故障导致测试中断一整天，你未主动上报、未评估对 12-16 发版和产品基线化的冲击，直到周总追问才回复——测试受阻第一时间同步风险并给出应对建议，是高级测试的基本职责；四是对核心缺陷（50 米缓冲带不告警、告警详情串号、轨迹漂移）采取“等修复后再验证”的被动态度，未跟进修复计划、未约定回归时间。请你 12-10 内补齐围栏专项 19 条用例的执行记录并按测试部标准输出阶段报告（通过/失败/阻塞分类、附证据），14 个问题全部落议题单，此后凡影响测试目标的事项第一时间在群里同步。---说明：每个问题点都有真实出处（19 条用例结果空白来自提测单“围栏验证专项”表；标准报告要求见 12-04 周艳原话；顺延与被动同步见 12-08、12-09 群消息）。如需调整语气（更严厉/更缓和）、压缩成更短的版本，或直接通过钉钉发给她，告诉我即可。







## 三、全文修复版（含出处标注）

> **【智慧畜牧 1.0.0 测试情况｜截至 12-09】**
>
> **一句话：围栏是核心测试任务，但到截止日没验出“能不能用”；81 项只测了四分之一；12-16 发版风险大。**
>
> **先说明“怎样才算测过”**：一条用例执行完，要有实际结果（看到什么）、结论（通过或不通过）、证据（截图、录屏、时间地点）、缺陷号，四样齐了才算测过；只勾“通过”或只在群里说，都不算。
>
> **一、她懂不懂“围栏是核心测试任务”？** 业务是懂的。12-04 一天在现场找出 14 个真问题：牛出栏不报警、报警乱串、位置乱飘。 但不懂怎么验。判断围栏能不能用，需求里写了七条规则： ① 越界判定：点在多边形内判断，离开即越界（PRD §6.3.3）； ② 50 米缓冲带：后端统一计算，画在围栏外侧（PRD §6.3.2、SRS REQ-RCH-004）； ③ 告警时延：早期需求是“<3 秒”，验证方案按“90 秒内出告警、超时判漏”（需求分析 §6.3、验证方案 A4/A5）； ④ 去抖：围栏事件冷却 2–5 分钟，重复告警率 ≤10%（SRS REQ-IOT-005、验证方案 §5）； ⑤ 多户隔离：租户间零可见，跨租户查询返回空（SRS REQ-IDT-001）； ⑥ 进入围栏、区域限制、时间策略（PRD §6.3.2）； ⑦ 冲突检测：围栏间距 ≥max(50, 缓冲×1.5) 米且不相交（验证方案 FENCE_INDEPENDENCE、PRD 页面结构）。 对照这七条，她的 5 张问题单只碰到 3 条：#57 越界推送（只验“有没有推”，没验时延、冷却、重复）、#58 面积显示 0、#59 位置偏；#55 删除残留、#56 新建缺当前位置属可用性问题，没有需求条款可依。七条核心规则，一条没验。 再加上：19 条现场专项一条结果没写（实际结果、结论、证据全空）；14 个问题只在群里口头说；5 张单是 12-03 一个多小时里点界面点出来的。 结论：**会找毛病，不会按标准验。**
>
> **二、81 项做到哪、围栏覆盖多少？** 81 项：测完 20（25%）、测一半 16、没开始 44。注意“测完 20”在提测单上也只是勾“通过”，没有一行写怎么测、看到什么。 围栏直接相关 7 项，真正完成并留记录的只有 1 项：围栏列表——只是展示页，不验证告警准不准、轨迹准不准、出栏报不报。已测 20 项里围栏只有这 1 项；告警列表、轨迹回放算沾边，同样只证明“页面能打开”。所以验证“围栏可用性”实际是 0 项。 围栏问题单 14 张，开发修了 11 张，测试复验 0 张。
>
> **三、应该怎么做、实际怎么做？** 应该：3 月就定下上述七条规则的口径（包括把“<3 秒”和“90 秒”的冲突定下来），12-02 起按规则逐条验——造真值事件测时延、测冷却去抖、测重复率、测租户隔离、测缓冲带判定——每条留记录，失败落单，修完复验。9 个月足够。 实际：9 个月没建规则、没建用例；12-03 点一遍界面提 5 条；12-04 口头报 14 条；12-05 被科创抽走；12-08 顺延、12-09 停电一天没上报；到截止日说“明天测完”。 结果：**只有问题，没有结论**——老板问“围栏到底能不能用”，没人答得出来。 责任两边都有：管理上，测试没排进计划、没验收标准、没人追记录；测试上，9 个月没建标准、没交结论、出事不报告。
>
> **建议：** 12-10 交三样——围栏 7 项按上述规则逐项写“实际结果＋通过/不通过＋证据”；修完的 11 张单逐张写复验结论；81 项在提测单上写清“测了/没测、证据在哪”。12-16 发不发，12-10 晚按这三样定，别按“开发修完了”就发版。

**出处汇总**（发群时放文末或直接给追问的人）：

- PRD v2.5：`docs/product/smart-livestock-prd-v2.5.md` §6.3.1/§6.3.2/§6.3.3/§6.3.4（行 2012/2023/2037/2048）、§6.5（行 2123 起）、围栏冲突检测（行 287）
- 需求分析：`Mobile/docs/requirements/2026-03-27-虚拟围栏应用需求分析.md` §4.1/§4.2/§4.3（行 83/95/106）、§6.3 性能（行 271-276）
- SRS：`docs/requirements/srs-smart-livestock.md` REQ-RCH-002/003/004/006（行 8-12）；`docs/requirements/srs-module-ranch-iot.md` REQ-IOT-005（行 30）；`docs/requirements/srs-module-identity-commerce.md` REQ-IDT-001（行 9）
- 围栏验证方案：`docs/superpowers/specs/2026-11-27-fence-validation-pilot-spec.md` §5 指标（行 397-402）、A4/A5（行 505-506）、FENCE_INDEPENDENCE（行 316、235）
- 提测单：`docs/testing/【畜牧MVP】提测申请单-V1.0.0-20261202.xlsx`，Sheet1 行 16-94（81 项）、“围栏验证专项”19 行

这样，每一句“应按需求验什么”都能落到文档、章节、行号上；她如果反驳，只能反驳文档本身，反驳不了“没有按这些规则验”这个事实









你是一名资深 Spring Security / 后端架构评审专家。请评审以下「多租户 SaaS 牧场管理系统」的鉴权修复方案。你的职责是找薄弱假设、盲点和会出事故的细节，不是附和——如果方案有问题必须直说，没有问题也要说明为什么你认为它成立。

## 背景
- 技术栈：Spring Boot 3 + Spring Security，JWT 无状态认证；多租户靠 TenantContext（线程变量）+ 拦截器做租户隔离。
- 角色模型：OWNER（牧场主）/ WORKER（牧工）/ B2B_ADMIN / PLATFORM_ADMIN / SUPER_ADMIN / API_CONSUMER。 authorities 由 JwtAuthenticationFilter 从 token 的 role claim 铸出（"ROLE_"+role）；超级管理员可签发 switched-context token（模拟某角色，带目标租户，无成员行）。
- 既有先例：
  1. FarmController.createFarm 已用 hasAuthority("ROLE_OWNER")/ROLE_B2B_ADMIN 判定（按 token 而非库内用户行，为了让 switched-context 直通）；
  2. SignalFarmAccessPolicy 按「牧场 ACTIVE 成员行 + switched-context 放行 + 根超管拒绝 + API key 拒绝」判定读权限；
  3. AppResourceOwnershipGuard 做资源归属校验（跨租户/不存在一律 404 防存在性泄露），已覆盖 34 个 IoT 端点。
- 用户已裁决：WORKER 允许读牧场成员列表。

## 待评审方案
---

# #62+#65+#70 鉴权批次修复方案（v1）

## 一、取证结论（修正一处预期）

1. **#62 全部 8 类端点确认无角色门禁**，现状：
   - `FarmController.java`（identity/interfaces）：`PUT /farms/{farmId}`(:111 改档案)、`GET /farms/{farmId}/members`(:137)、`POST /farms/{farmId}/members`(:164 加成员)、`DELETE .../members/{userId}`(:180 移除)、`PUT /farms/{farmId}/owner`(:195 变更牧场主)——除 owner 变更校验“新 owner 同租户”外，**任何登录用户（含 WORKER）都能改档案、拉人踢人**。
   - `OwnerWorkerController.java`：`POST /farms/{farmId}/workers`(:28 创建工人=创建账号！)、`PUT .../workers/{userId}`(:100)、`PUT .../status`(:127 停用账号)、`PUT .../reset-password`(:153 **改任意本租户工人密码**)——只有租户隔离，无角色校验。**任何 WORKER 可给自己同牧场其他工人重置密码**，这是 #62 里最重的一条。
   - 附加发现（超出 #62 清单但同病）：`TileAdminController`（`/admin/tiles/*` 8 个端点，瓦片区域/任务 CRUD）与 `TileController /admin/tiles/status` **完全无鉴权**——任何登录用户可增删瓦片区域和触发生成任务。前端仅平台管理员/B2B 有入口（`app_router.dart:145-152`）。建议随本批一并加 `ROLE_PLATFORM_ADMIN / ROLE_B2B_ADMIN` 门禁。
2. **#65**：`DeviceController` 全部 7 个写/读端点已挂 `requireDeviceInTenant`（batch 1, `846e8ffa`）——具备核销条件，缺的是它要求的集成测试证据。
3. **#70**：`OpenOwnershipGuard` 已统一 404 文案（`38b0a001`）——核销即可。
4. **#60 遗留缺口确认**：`GET /farms/{farmId}/installations?livestockId=`（`InstallationController.java:40`）——当带 `livestockId` 参数时**跳过了 farm 归属校验**（只有 POST/{id} 分支挂了 guard），跨牧场 livestockId 可探测。这是 read-batch-2 唯一实缺口。
5. 测试基建：`AbstractJourneyTest`（Testcontainers）已有 `ownerToken/workerToken/b2bAdminToken/platformAdminToken` 四角色 + getApi/putRaw/deleteApi 助手，`WorkerJourneyTest` 已有权限边界 Nested 组——新测试直接扩展这套。
6. 前端佐证：工人管理页路由仅 OWNER 可入（`app_router.dart:153-156`）；members 读被 `ranch_page.dart`、worker 仓库使用——**WORKER 端不调 members 读**，你裁决的“牧工可读成员列表”与前端现状兼容（后端放行、前端没有入口）。

## 二、设计：`FarmRoleGate`（identity 上下文，仿 AppResourceOwnershipGuard 模式）

`identity/application/FarmRoleGate.java`，注入式组件（不用拦截器/注解，与 batch 1 风格一致、易单测）：

```java
// 门禁矩阵（token authorities 判定，与 FarmController:58 先例同源——
// 按签发角色放行，super-admin switched-context 凭 ROLE_* authority 自然通过）
void requireFarmAdmin(Long farmId)   // OWNER 或 B2B_ADMIN（写档案/成员/owner/工人）
void requireFarmMember(Long farmId)  // 该牧场 ACTIVE 成员（读 members 列表）
```

语义要点：
- **写操作（requireFarmAdmin）**：OWNER / B2B_ADMIN；平台管理员走 switched-context（token 带 ROLE_OWNER）自动放行，与 createFarm 先例完全一致；API key（`ApiKeyAuthFilter` 的 ROLE_ADMIN）**拒绝**——管理面是 app-facing。
- **读成员列表（requireFarmMember）**：牧场 ACTIVE 成员（含 WORKER，按你裁决）+ switched-context 放行；成员校验复用 `UserFarmAssignmentRepository.existsByUserIdAndFarmIdAndStatus`，当前 userId 取 principal。
- 拒绝统一 `AUTH_FORBIDDEN` + MessageSource 键（中英双语补 properties）。

覆盖端点（9 个）：

| 端点                                                         | 门禁                                                         |
| ------------------------------------------------------------ | ------------------------------------------------------------ |
| `PUT /farms/{farmId}`                                        | requireFarmAdmin                                             |
| `POST /farms/{farmId}/members`                               | requireFarmAdmin                                             |
| `DELETE /farms/{farmId}/members/{userId}`                    | requireFarmAdmin                                             |
| `PUT /farms/{farmId}/owner`                                  | requireFarmAdmin + B2B_ADMIN 专属语义保留（现注释即 B2B 用） |
| `POST/PUT/status/reset-password /farms/{farmId}/workers*`（4 个） | requireFarmAdmin                                             |
| `GET /farms/{farmId}/members`                                | requireFarmMember（WORKER 可读）                             |
| `GET /farms/{farmId}/installations?livestockId=`（#60 缺口） | 补 `appOwnershipGuard.requireLivestockInFarm`（404 语义，不泄露存在性） |
| `/admin/tiles/*`（TileAdminController 8 端点 + TileController status） | `hasAuthority(ROLE_PLATFORM_ADMIN 或 ROLE_B2B_ADMIN)`（附加项，你不同意就砍掉） |

## 三、验收与测试

1. **新 Journey 测试** `FarmAuthorizationJourneyTest`：owner 改档案 200 / worker 改档案 403；worker 加踢成员 403；worker 重置工人密码 403；worker 读 members 200（你的裁决落测试）；B2B 变更 owner 200；跨租户 owner 变更仍 403。
2. **回归**：`WorkerJourneyTest` 全跑（确认 worker 只读路径不被误伤）；`#60` 的 `AppResourceOwnershipGuardTest` 保留绿。
3. **核销流程**：#65 按 issue 验收标准跑跨租户设备访问矩阵（404+归属+集成测试证据）补 note；#70 验证 open 端点 foreign-id 404 文案一致补 note；两单过关后关闭；#60 待本批合并+dev 验证后一并收口。
4. **流程**：precheck-ci.sh 全量 → MR → 流水线绿 + 你 approve → 合并 → deploy dev → journey 冒烟（worker 403/owner 200 实测）→ 关单。

## 四、风险与不做范围

- **风险**：若存在未梳理的内部调用方以 WORKER 身份调写端点会被拒——已核对前端（工人管理页仅 OWNER 入口）；开放平台 API key 本就不该走这些端点。`:reset-password` 收紧后 B 端“重置工人密码”功能仍可用（OWNER 入口）。
- **不做**：#68 网关归属模型、#61 stream 500 映射、#69 许可证 409——另批。
- 不动 `shared/` 鉴权过滤器（只在 identity/ranch 接口层加组件），不动 Flyway。



---

## 请你回答
1. FarmRoleGate 用「token authorities」而非「库内成员行+角色」判定写权限，与 createFarm 先例一致——这种做法在 switched-context、token 签发后角色被改、token 过期窗口三种场景下各有什么风险？是否可接受？
2. requireFarmMember 对 WORKER 放行读成员列表：成员列表返回姓名+手机号，这个裁决有什么隐私/最小化建议？
3. 门禁做成控制器内注入组件逐端点调用（9 个端点手动挂），而不是拦截器/注解切面：遗漏风险和可维护性如何评价？有没有更防漏的做法？
4. 拒绝码用 403（AUTH_FORBIDDEN）区分于归属校验的 404：这个组合会不会造成新的信息泄露（比如用 403/404 差异探测资源存在性）？
5. 附加项：/admin/tiles/* 全组端点加 ROLE_PLATFORM_ADMIN/B2B_ADMIN 门禁——评估是否该并入本批。
6. 测试计划是否覆盖了最可能出回归的场景？缺什么？
7. 给出你的结论：批准 / 修改后批准（列出必须修改项）/ 反对（说明理由）。

输出用中文，按题号组织，每题先给结论再给理由。不要复述方案原文。