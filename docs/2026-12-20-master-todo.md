# 主 TODO 清单（2026-12-20 起）

> 唯一权威清单；完成即勾销并注明日期。格式：`# [归属/触发] 事项 —— 备注`。
> 生成背景：#141 产品化 + 标定生命周期 P1a/P1b 收口期。

## A · 在途（本会话执行中）

- [x] 1（2026-12-20 完成）. [主智能体] T15 标定总览改造（A3 数据源切换 + A3 遗留优化合流 + 失效警示）——执行中
- [x] 2（2026-12-20 完成）. [主智能体] T16 端到端走查（Playwright 需会话重启加载 MCP；或人工走 dev）+ verify_claims 零 FAIL
- [x] 3（2026-12-20 完成：T15 !121 / T16 冒烟+走查顺延重启 / T17 precheck🟢+合并 fa258385）. [主智能体] T17 收尾：precheck → MR（P1b）→ 合并 → dev 部署；含 A5/A6 两个小 commit
  - A5：#142 fence PUT expectedVersion 装箱缺陷（一行 Objects.equals 级）——**2026-12-25 更正：装箱缺陷证伪**（`Fence.getVersion()` 返回 int，`int != Integer` 必然拆箱值比较；test 实测匹配 version PUT 200、过期 409 均正常），#142 以"无法复现+疑点证伪"关闭（note 5909）；遗留线索=`FenceMapper.java:47` 对 @Version 实体手工 setVersion 属坏味道
  - A6：DEFAULT 行 `eStaticM=null` 但 source=MODEL_DEFAULT 的展示口径微瑕

## B · test 部署批（T17 完成后，等用户通知部署）

- [x] 27. [前端小改进] picker EUI 搜索（2026-12-21 !125：搜索框+尾 6 位 endsWith+名称子串）（用户 2026-12-20 实测 `0fb98f`/355 找不到设备——picker 无 EUI 查询；临时绕行=API 直建会话）

- [x] 4. [用户通知→主智能体] test 上线（2026-12-20：P1a+P1b+DL-1 修复全上，前端 md5 双验）：后端（P1a+P1b）+ **前端两版一起**（test 现为 b922 旧包，缺 !117 校准 UI 与 lifecycle P1b）
- [x] 5. [主智能体] enforce=on 活体观测（2026-12-20：409 双语文案 + force-bind 201 豁免链实证，演练清理完毕回 off）：三路 409 + 引导跳转 + 双语文案（顺带补 T13 顺延项）；**灰度时机由用户拍**
- [x] 6. [主智能体] grandfather 抽验（2026-12-21：9/11 ACTIVE 绑定无有效会话，enforce=off 不受影响——与 off 集成套件一致）：enforce=on 后既有绑定不受影响（spec §4.1）抽一条
- [x] 7. R1.5（2026-12-21 全收：第一态 UI 验证+R1.5-D1 !124 修复；第二态=会话 #6 finish→E 15→7.13→护栏 [7.5,30]→[3.57,14.26]→25 出界 400 拒绝 API 实证；UI 失效态三件套由 widget 测试覆盖；override 已清除恢复基线 7.13）
- [x] 8. A-M2 会话流走查（2026-12-22 关闭：QA 正在 App 上执行标定全流程，涵盖此走查——B9 会话全流程含放弃收口已在 ZCode QA 验收通过）
- [x] 9. [主智能体] ZCode lifecycle 集成测试（2026-12-20/21 两轮完成：W1/W2 通过、D-W1 P2 已修在途 !123、DL-2 澄清=设计口径（91=TRACKER 型 MISSING，463 含胶囊）、W3② 转产品项 #28）
- [x] 10. [观察] P6 现场证明：gnss-only 开 on 后观察是否有设备自然落 rank 3（LBS 帧被滤 → CALIBRATION_POINT 难点亮）——可能无需专门找设备（**2026-12-24 关闭：12-23 重算后 307/319 保住 CALIBRATION_POINT（E_static 27.56/28.77m）；全体 SESSION=8/POINT=2/MODEL=6，无设备落 rank 3**——过滤生效且不伤害既有档位，P6 现场证明达成（否定性结论），后续随 #20 灰度评估一并看）
  - 2026-12-22 基线（gnss-only 开关 ~06:45 UTC 生效，早于当日 03:20 重算，故次日重算才是首个带过滤窗口）：分布 SESSION=6（7,306,355,511,512,514）/ POINT=2（307 E=27.56、319 E=28.77）/ MODEL=6（191,255,277,282,317,454）/ REPORTED_ACCURACY=0；50/86 未安装不在表。**观察点：12-23 03:20 UTC 重算后 307/319 的 POINT 是否保住**——若 LBS 点被滤且 accuracy 帧充足则落 rank 3 = P6 现场证明

- [ ] 28. [产品打磨·P3] M1 行增加"会话进行中"徽标 + M2 只读入口（O-UI；另：会话 liveStats 与 DB 持久列 frame_count 的差异曾致误读，入口设计时一并展示实时值）
  - 2026-12-22 编码完成 `feat/m2-read-entry-and-badge`（e5c4e240）→ **MR !131 已建待 approve**（pipeline：unit-test 绿，mr-gates 唯一 FAIL=待非作者 approve 属预期）：M1 行琥珀徽标 + 行点击进 M2 只读（隐藏放弃、≥20 帧保留完成按钮）；后端无按设备查活跃会话端点 → 前端 `ActiveCalibrationSessionStore` 本地映射（create 记/终态删，跨安装降级进 M4）；校准套件 86/86 绿、precheck-ci.sh 全绿（前端 1284 测试）。主智能体评审三项声明独立核实通过。遗留登记：后端补 `GET /farms/{farmId}/calibration/devices/{deviceId}/active-session` 可彻底去掉本地映射（另立工单，非阻塞）
  - 2026-12-22 **已合并部署 test（b944）**：MR !131（M1 行徽标 + M2 只读）→ 推 dev/test 双环境，容器 main.dart.js md5 与本地一致、含 `calibration.activeSession` 特征；deploy 探针 502 系启动窗口期（#23），19443/18443 登录 200 收口
  - 2026-12-22 **部署后发现既有会话跨端不可完成**：旧 App（b922）picker 选进行中设备 → 锚点流 → create 409 无恢复分支；新 web（b944）本地映射按安装隔离，App 建的会话浏览器无映射 → 行点击降级 M4。三个会话全部经 API finish 收场（UI 同款端点）：**0fb9fb E=13.26m（273 帧）、0fba38 E=9.73m（72 帧）、0fb98e E=7.89m（32 帧，#21 监控到 20 帧后完成）**——三台全部 CALIBRATION_SESSION 就绪，供 12-23 围栏预警验证
  - ⏰ 顺带核查记录：379 有 13.5h 零帧黑窗（#16 固件问题新证据）

- [x] 36. [修复·已批准 2026-12-23] 「新建预警区域」手机轨迹自交几何致保存 400（QA 12-22 test 实测截图在案）：①向导第 2 步/zone_form 实时校验 `SiteGeo.isSimpleRing`+`isValidBoundary`，自交→红提示（新 i18n 键）+禁「下一步」；②converter `_tightenHull` 自检回退凸包（hullMethod 如实记录）；③（可选）后端文案分拆 selfIntersect/zeroArea。不动 PolygonMapEditor/校验规则/采样算法。分支 `fix/wizard-geometry-self-intersect-guard`，独立 worktree 实施（主树留给 #35 并行线）。
  - 2026-12-23 **完成收口：MR !133 合并 12ffb0029**——i18n 键 `fenceWizardGeometryInvalid`；附带修复 hull chips 按 method 去重（回退槽标签 convex 与真凸包槽合并，消除 Key 重复/双高亮/假凹包标签）；探针证明 guard 下「挖空到 25㎡ 地板」场景不可达（挖空环必先自交回退），5 个既有测试按新契约对齐；precheck 全绿（1295 过/4 跳过）；dev 已部署；真机触摸走圈复测待 QA
  - 2026-12-24 **test 已部署**（用户通知）：18443 登录 200 + 容器 main.dart.js md5=本地（4714d42f…）双验通过；#36 全部收口（余 QA 真机复测一项随下次测试做）
- [x] 35（2026-12-24 收口）. [主智能体·新立 2026-12-23] 空库交付基线 + 超级用户随 license + tileserver 瓦片打包（背景：2026-12-10 223 全新 ONPREM 验收发现种子账号可登录/demo 数据残留/瓦片不在包内；用户四点确认：①保留 1 条空租户 Default 作部署租户 ②证书诞生 SUPER_ADMIN ③空库用安装器一次性清理脚本 ④批准编码）——empty-baseline.sql（保留 tenant 1+瓦片 Worker Key+订阅骨架行，清 demo）+ install-release.sh（EMPTY_BASELINE 开关 + tileserver 数据导入）+ build-release-package.sh（瓦片进包）+ verify-release-bundle.sh（瓦片校验）+ provisionAdmin 改 SUPER_ADMIN + AdminBootstrapWindow 同步 + issuer credentials 随包下载 + 安装指南/checklist 更新；223 用新项目名验证后替换现栈（旧卷保留回滚）
  - 2026-12-23 编码完成：`feat/empty-baseline-delivery` → **MR !132 已建（用户已 approve，待合并）**；empty-baseline.sql 四次真库撞 FK 后改收敛式三段（动态循环兜住未来迁移新表）；precheck 全绿、issuer pytest 54 绿+冒烟、944 包 123 构建 verify 16/16（瓦片 787M/16 mbtiles 进包，包 1.7G→2.3G）；verify_claims FAIL 集合与 master 一致
  - 2026-12-24 **223 端到端验证通过 → 两缺陷修复（MR !134 合并 d1e40ab8）→ 945 重建包复测零干预全过，#35 收口**：TC-O-01/01b/01c/03/04 首轮（944 包）暴露 2 分支缺陷（订阅骨架误删致 ACTIVE 首签 `SUBSCRIPTION_NOT_FOUND`；§9.5 全新 volume 瓦片导入死锁）+ 944 包构建树陈旧（empty-baseline.sql 旧 101 行版）→ 修复入 !134 → 123 重建 945 包（前端 4714d42f… 与 test 一致，md5 5697421b…）→ 223 `down -v` 全新安装复测：瓦片自动导入 OK、订阅骨架在位、**ACTIVE 首签一次导入 VALID**、SUPER_ADMIN 闭环（登录 200→守卫 403→改密 200→业务 200）。报告 `docs/testing/2026-12-24-223-empty-baseline-validation-report.md`（含 945 复测节）。issuer 使用坑备忘：签发时间按 UTC。剩余外部项：旧栈 `fresh-onprem-20261210` 卷处置等用户裁决；加密镜像补录凭据
  - 2026-12-25 **原始栈 4 卷清账（用户授权）**：`smart-livestock-release_*` 4 卷删除（最终 dump 2.3M 入加密镜像 `release-893-final.sql.gz`；tileserver/behavior-models/exports 无独有数据）——223 现仅剩现役 `sl-onprem-empty_*` 4 卷；MR !136 已合并（a426f69b，PUT /merge 路由坑：该 GitLab 18.4.2 实例合并端点收 PUT 不收 POST，合并走全局 gitlab.token）
  - 2026-12-24 **遗留三项清账（用户"剩余挂账你来完成"授权）**：①issuer 签发表单加实时 UTC 提示 + 坑说明（MR !136，pytest 54 绿 + 模板渲染配衡）；②`sl-onprem-fresh-20261210` 4 卷已删（删除前 pg_dump 最终快照 1.1M 入加密镜像 `fresh-20261210-final.sql.gz`；更早 `smart-livestock-release_*` 4 卷保留未动）；③加密镜像补录 945 现役凭据集（`hosts/223/sl-onprem-empty-945-credentials.md`：installationId `2131f33e…`、licenseId `30e31f42…`、管理员 `13900000001`、env 副本、授权文件导出；管理员明文密码不入镜像，兜底 = `reset-admin-password.sh`）。本会话 223 残留（empty-baseline-20261224 目录 + 944.tar.gz）已清，磁盘恢复 60G
- [ ] 37. [主智能体·新立 2026-12-25] 告警数量口径统一为“当前告警”（spec **v2.10**：v2.7 定稿 + #34 / #154 并入 + 两轮评审回填；高保真已定稿）——基线 MR !139 已合并；spec `docs/superpowers/specs/2026-12-25-alert-count-unification-spec.md`（verify_claims 36/0）；原型 `docs/prototypes/2026-12-25-alert-count-ui-design.html`（方案 C 定稿 + 2026-12-25 补出的围栏页签、站点管理页两屏）。**当前（2026-12-25）：用户已确认原型两屏与令牌表，并批准按 plan v1.2 编码（OQ-A–F 按默认）——分支 `feat/alert-count-unification`（已含 spec v2.10 / plan v1.2 / 原型 / 令牌表），Task 1–6（后端全部）已于 2026-12-26 完成并逐个评审通过、提交在分支上（5b842092 / f46d5469 / 14beeaa4 / d123d7e0 / 805ef79a / 81c401db / 87c84510）；Task 7 服务端收口验证已通过（2026-12-26，远程全量集 2983/0；顺带修了测试上下文缓存无上限导致全量集内存溢出的问题，提交 6b98cf18）；Task 8–T11 已完成（094616c0、3264c2ac，预检全绿）；T12 dev 部署与走查已完成（报告 `docs/testing/2026-12-26-alert-count-unification-dev-walkthrough.md`：8 组通过，2 项待用户裁决——见下）；**2026-12-26 零偏差核对与独立评审修正完成（用户指令“要核查代码质量，确保高保真完全无偏差实现”；提交 9e3965c2，规格 v2.11 / 计划 v1.3，评审记录 `docs/superpowers/reviews/2026-12-26-alert-count-unification-independent-review.md`；15 处问题全部修正，数值锁定测试 114 项逐项等于原型值，预检全绿，dev 已重新部署并重拍证据）**；合并与 test 部署等用户通知**
  - 2026-12-25 MR !139 **已合并**（合并提交 `7a3412be`；hkt1251 批准 → mr-gates 重试转绿 → sha 钉定合并）
  - 2026-12-25 **六议题对账**（围栏告警域，用户指令）：#34 部分修复（区域行徽标可点进告警中心；围栏页签「告警」瓷砖与站点卡告警胶囊仍不可点）｜#154 部分修复（严重告警单副标题仍可能显示枚举码、旧详情单「所在围栏」恒“-”）→ 两项建议小修并入本 plan；#78、#132 代码已修待关单；#135 固件外部依赖（见 #15/#16）；#140 **未修**（7 天关联 + rebaseline 开案不查是否进过围栏），保留独立工单
  - 2026-12-25 **用户裁决**：① #34、#154 并入本 spec（spec 升 v2.8；两议题处置评论已发：#34 note 5946、#154 note 5947）；② #140 不在本 spec 处理；③ #78、#132 不由研发关单，由 QA 自己关
  - 2026-12-25 **plan 终评回填（v1.1）**：P2-1 三类恢复补“清静默”｜P2-2 离线升级口径改为“设备离线时长”并补 30 天归档上限｜P2-3 删 CURRENT 筛选值｜L-1 T12 补造数方法（dev 实测：设备类告警只能经 DeviceHub 的 RocketMQ 通道造数，候选设备 008ab8；dev 5 个牧场全是旧引擎）｜L-2 行号更正｜OQ-D / OQ-E 同步写进 spec v2.9
  - 2026-12-25 **二审终评（通过）+ Task 0 完成**：spec 残留“静默 ≥7 天”两处已清；plan 补保真三阶段与 NEEDS_ON_SITE 工厂方法；**自查更正一处事实错误——站点卡「告警 {n}」胶囊在站点管理页（仅牧场主与 B2B 管理员可达），不在围栏页签**，spec §3.1 / §5.4 / §7 / §8 / §13 与 plan 的 §0、T0.2、T9、T12 已改。产出：令牌表 `docs/superpowers/fidelity/2026-12-25-alert-count-unification-token-mapping.md`（verify_claims 49/0）；原型新增围栏页签与站点管理页两屏 + 四张截图（DOM 自检六状态一致，已定稿两屏前后一致）
  - ✅ **2026-12-26 两项裁决已执行（用户都选甲）**——原始问题记录：：① #34 的三处围栏入口都能点、都进告警中心，但“围栏”筛选下列表为空——既有归类规则（REQ-LVS-002.1 / #74：带牲畜的围栏告警归牲畜名下），概览围栏瓷砖与区域行徽标此前同样如此；修法甲（推荐）= 后端“围栏”筛选改为“含围栏类告警的条目都算”，乙 = 四处入口改走类型筛选参数。② 第 6 组三类恢复在 dev 未做：dev 的 DeviceHub 消费者默认连共享外部总线 172.17.10.206:9876，注帧需用户同意（甲=往共享总线发约 30 帧 / 乙=临时改 dev 环境变量指向本地队列 / 丙=留到 test 用真实设备验）。 **执行结果**：① 提交 2f21b630、0b6ede10——告警中心“围栏”资产筛选与计数卡改为“条目内含围栏类告警”（越界 / 接近 / 区域接近），带围栏编号时同样适用，归类规则与前端不动；工作台服务单元测试 13 项全过（两个新用例红绿对照成立），独立只读评审查后无阻断问题；dev 部署 b949 后用接口造一条带牲畜的围栏告警，工作台接口与四处入口实测均非空（截图 12–15）。② 发帧前只读核对共享总线消费者组只有 dev 应用一个客户端，随后对设备 1264ef 发 29 帧（低电 6 / 防拆 9 / 时钟 14），三类都走通“建告警 → 忽略 → 不重建 → 恢复清静默 → 再发 → 自动解除”；测试行已删、设备快照逐列恢复。规格升 v2.12、计划升 v1.4、走查报告 10 组全部通过。
  - 2026-12-26 **零偏差核对与独立评审修正（完成，提交 9e3965c2）**：起因是 T12 走查第 10 组只做了人工目检。做法=三位独立只读评审（前端对原型逐项 / 后端代码 / 前端代码）+ 主智能体数值复核（无头浏览器量原型、组件测试量真实页面）。共 15 处问题全部修正：概览标题行 4 个数值、彩色瓷砖透明描边、琥珀行间距、图例行（原型隐藏而实现恒显示，已移除）、出场副标后缀、英文 Current alerts / Devices、围栏页签副标行高、告警中心已读后摘要行不刷新、工作台错误文案键缺三份语言资源、请求代际检查顺序、三级引擎过时注释。规格升 v2.11、计划升 v1.3、令牌表更正；评审原文与逐条处置见 `docs/superpowers/reviews/2026-12-26-alert-count-unification-independent-review.md`。**请用户知情（可推翻）**：核对后不改的四项——健康/设备类型行按计数降序（原型脚本按声明序）、告警中心「待现场处理」标签保持琥珀色（原型画成灰色）、摘要行右侧小字属评审注释不实现、文字行高 0.2–0.4 像素差属渲染引擎取整；另报备：牧场页「告警」页签角标超过 99 不截断（规格沿用既有页签角标样式，只有底部导航角标显示 99+）。
  - ⏳ **遗留回填**：本 spec 实现并部署后，回到 #34、#154 回复实现情况与验收建议（plan T13）；#140 另立工单待办
- [x] 38（2026-12-25 收口）. [主智能体·新立 2026-12-25] **非告警/非 GPS bug 单核验批次 A**（用户 2026-12-25 指令：告警/GPS 域单暂缓，按 #142 模式逐单"读单→定位→test 实测→留证关闭或评估修复"，串行）：
  - 顺序：**#101 设备离线 i18n → #96 B 端牧场跳转 → #83 按性别查设备为空 → #45 API KEY 启用无提示 → #110 iOS 杀进程停重设密码页**（#110 iOS 真机行为受限，预期结论=代码推演+web 对照+待现场复验）
  - 2026-12-25 前置收口：#123 审计日志日期范围已修（!137 ca79b8b3，dev 浏览器实测 + test 部署双验，issue note 5897，证据 `docs/testing/evidence/issue-123-2026-12-24/` 归档 MR !138）；#142 已关闭（见 #3 A5 更正）
  - 2026-12-25 **#101 已关闭**（note 5949）：双层修复验证通过——前端 !81 f0e8ba72（`_alertLabel` 设备类映射）+ 后端 a76993f2 白名单（DEVICE_* 不再进 health 通道）；test 实测牲畜 48（设备 7，EUI 尾 8c93）详情面板全 DOM 原始枚举 0 命中；证据 `docs/testing/evidence/issue-101-2026-12-25/`
  - 2026-12-25 **#96 已关闭**（note 6004）：!141 合并部署 dev（b922）复测三项全过——既有场详情正常、新建场 AU-Repro-96c-dev（id=20）点卡正常渲染不再整页空态、直访不存在场为框架完整友好空态；复现场已软删清理；证据 `docs/testing/evidence/farm-detail-empty-96-2026-12-25/`（!143 已合并）；test 侧复测待 test 部署授权
  - 2026-12-25 **#83 已关闭**（note 6022）：残留点=设备安装向导牲畜选择步（!39 漏修处），提示键 `tbWizardLivestockSearchHint` 承诺性别检索但匹配串只拼 MALE/FEMALE 原始值；!142（a3a91e60）按 note 3621 裁决改提示为「搜索编号或设备」并移除 gender 匹配 + 回归测试；预检全绿（1216 过）、dev b946 实测（EUI 尾号 0fb9c4）：提示无「性别」、「公」/male 0 命中标准空态、真实编号 08aea 命中 1/59；证据 `docs/testing/evidence/wizard-search-hint-83-2026-12-25/`（!144 已合并 0e7bb5b0）；test 侧复测待 test 部署授权
  - 2026-12-25 **#45 已关闭**（note 6034）：主诉已修（!29/!31 启用走管理端点 + 提示条）；QA 4230 复报定性=误归因——截图网络面板 status 无红叉（三 Key 均「生效中」），红叉是 `/portal/keys/dashboard`（note 3582 已知限制：平台管理员无租户上下文 401 无法识别租户，前端静默吞掉）+ 提示条约 4s 自动消失（note 4060）；dev b946 平台管理员实测禁用/启用均出「已更新 Key 状态」提示条（截图在帧），API 层 status/建 Key（选租户）全 200，dashboard 401 逐字复现；测试 Key 已清理（列表回 4 把）；证据 `docs/testing/evidence/api-key-enable-45-2026-12-25/`（!145 已合并 384e9931）；test 侧复测待 test 部署授权
  - 2026-12-25 **#110 已关闭**（note 6042，按设计关单）：现象属实=设计行为——管理台建号置 must_change_password（B2B 自建牧工不置，note 4072 已判 QA 超管建牧场主手法 PRD 外）+ token 持久化（web localStorage/iOS NSUserDefaults）+ NIX-191 恢复会话还原标志（不还原则 403 误渲染「暂无关联牧场…」）+ 路由门强制 /me/password-change；dev b946 web 对照四步全过（登录直落改密页→刷新仍停=QA 现象复现→改密直达 /ranch→再刷新不锁回，!52 复验成立）；测试 OWNER 号已停用清理；证据 `docs/testing/evidence/pwdchange-restart-110-2026-12-25/`（!146 已合并 2a9d21e4）；iOS 真机待现场复验；若产品坚持"杀进程回登录页"需另立产品工单改会话策略
  - ✅ **批次 A 五单全部收口**（#101/#96/#83/#45/#110，2026-12-25）；test 侧同构建复测统一待 test 部署授权
- [ ] 38b. [主智能体·新立 2026-12-25，自 #45 派生] **平台管理员用量看板聚合口径待产品裁决**：/admin/api-auth 页对平台管理员每次加载+每次状态操作自动请求 /api/v1/portal/keys/dashboard 必 401（无法识别租户），前端 catch 静默吞掉不显看板卡片但网络面板可见红叉（QA 误归因来源）；选项：a) 平台管理员跳过该请求并显示说明 b) 后端出跨租户聚合端点 c) 维持现状——**等用户裁决**，裁决前不动码
- [ ] 39. [分析立项·批次 B，批次 A 后] #155 NIX-202 设备统计 KPI 恒 0 口径断层诊断（KPI 数据源 vs 设备页数据源）｜#156 NIX-203 web 首访空白——与 #4 重复，先用户裁决去重再立项
- [ ] 40. [挂起·等外部] #123 等 QA 在 test 复验后关闭（单已就绪）｜#31 扫码绑定建议——产品增强非 bug，等用户裁决是否立项
- [x] 29. [设备侧观察] 355（2026-12-21 解除：设备在线、会话 #4 健康——"0 帧"系读 DB 持久列非实时统计的误读；实时 9/20 帧、P90 18.6 m、距锚 3.5 m，预计 10h 内达标）

- [x] 30. picker 进行中标识（2026-12-21 !126：hasActiveSession 字段 + 橙色 pill + QA B7 验证通过；409 文案走既有 MessageSource 链路）
- [x] 31. #134（2026-12-21 全收：①症状1=符合设计 ②farm 8 时区已修 UTC→Asia/Shanghai ③症状2=!128→!129 v2 Eager 识别器修复，QA A5 真实触摸流翻绿；QA 验收整体通过）
- [x] 32. 红色图标修复（2026-12-21 !127：healthAlerts 白名单化六类临床告警 + WATCH→橙 + QA A1/A2/A3 四头 NORMAL 实证通过）
- [x] 33. b938 QA 正式验收通过（2026-12-21：A5 经 !129 v2 翻绿；!126/!127/farm 8/标定体系全过；TestFlight 解锁——发布由 ZCode 按提示词执行 docs/testing/zcode-qa-acceptance-testflight-prompt-2026-12-21.md）；**TestFlight 已发：v1.0.1-b922 VALID（2026-12-21 19:07:53，用户拍板版本组合，内部测试组自动可见；发布记录 docs/testing/2026-12-21-b922-testflight-release-record.md；**用户 2026-12-21 确认 TestFlight 安装包冒烟通过——发布收口**；What to Test 纯 ASCII 稿待用户网页粘贴）**

## C · 外部依赖批（等用户/现场/硬件团队）

- [x] 11. [用户] **B5 SLA 数字拍板**（2026-12-21：**P95 ≤ 5 分钟**——从越界 GPS 帧到首帧告警送达，95% 出栏事件 ≤5 min；用户确认）
- [x] 12. [主智能体] #75 承诺表回填（2026-12-21：实测数据+分级时限+SLA 达成分析已发议题评语——平台侧 ~30s 远优于 5min，上行黑窗唯一超标 6-8×）（SLA 拍板后，把实测结果回填议题 #75）
- [x] 13. [用户排期] 杠杆 B 设计文档（2026-12-21 完成：`docs/superpowers/specs/2026-12-21-leverage-b-push-ingestion-design.md`——两阶段：Phase 1 生产铺开 30s 节拍（配置即得，dev/test 已跑通）+ Phase 2 TB webhook 唤醒排空（单写者不变，§2 合规）；实测 P50 159s→16.9s（Phase 1）→<10s（Phase 2 目标）；OQ-1/OQ-2 待用户/平台团队裁决）
- [x] 14. 512 恢复（2026-12-22 **收口：重标定完成**——会话 #21（QA 10:06 建 @牧场锚点）13:17 API finish，32 帧、散布 P90 7.89 m、锚距 6.65 m，**E 48.77→7.89 m** 已写回 CALIBRATION_SESSION；前史：#18 用户裁决弃掉归 QA，17 帧/48h、hdop 100%）
- [ ] 15. [用户转达→硬件团队] B2：新硬件静态误差重尾（P90 134–182 m、HDOP 失真 0.92/位置飘 283 m、512 TB 载荷缺 hdop 键）——数据在 `docs/testing/2026-12-19-p1a-verification-report.md` §1
- [ ] 16. [设备团队] B6：上行黑窗固件问题（fb98e 两次出栏 30–40 min 零帧，SLA 第一阻断项）
- [ ] 17. [用户指令] C4：86/223 生产发布（#141 全部 + lifecycle）——**建议等 #15 有结论**（否则新硬件 50 m 钳顶常态化上线）
- [ ] 41. [需用户裁决·新立 2026-12-25] **三级围栏预警只对手工切换过的牧场生效**——牧场表 alert_mode 列是 #78 留的灰度开关，新建牧场默认 LEGACY（旧语义：栏内不预警、出栏后落在栏外 50 米才报接近），全代码库只有读取、没有任何切换入口（无管理界面、无接口、无迁移脚本），只能手工改库；test 上 10 个牧场仅农场 1 是 THREE_LEVEL（2026-12-12 验证时手工切），其余 9 个都是旧语义；86/223 各牧场是哪种模式未查（生产库只读查询需用户同意）。待裁决：①是否把三级预警设为默认 ②存量牧场如何切换（自动随场区配置 / 管理入口 / 一次性数据脚本）③生产现网先查清现状。与 #78 的“已解决”口径直接相关

## D · 排期批（P2 与后续）

- [ ] 18. [语料积累后] C1：Web W1/W2（校准总览/详情桌面端）
- [ ] 34. [P2·新立 2026-12-22] 后端补 `GET /farms/{farmId}/calibration/devices/{deviceId}/active-session`，前端 !131 的本地映射改为服务端解析——**当天实证痛点**：会话跨安装不可见（App 建的会话 web 打不开、反之亦然），QA 三台设备会话全部无法从界面完成，靠 API finish 收场；旧 App picker 选中进行中设备走 create 409 无恢复分支的问题一并评估（409 响应体带 sessionId 也可解）
- [ ] 19. [语料积累后] C2：HDOP 分档标定（E 按 HDOP 档实测，替代 1.0/1.5/3.0 系数表）
- [ ] 20. [评估后] C3：P6 灰度全量评估（现仅 test 单环境 on）
- [x] 21. 三层架构（2026-12-22 确认关闭：核心语义已由 #141 + lifecycle 实质落地，详见 TODO 早前更新——原始层 gps_logs+GNSS 指示器、判定层 livestock_movement_logs、结果层围栏引擎+E 三层值、驻留段=标定会话+滑窗+变点）
- [x] 22. [另立工单] DeviceLicenseJpaTest 夹具债（2026-12-21 !125：自建租户+createdAt 真库断言修复，远程首绿）（硬编码 tenant_id=7 无种子，testbed 持久库跑必挂——改用 tenant 1 或测试内自建）

## E · 维护批（随手/收口时）

- [x] 23. [主智能体] lessons-learned 沉淀（2026-12-21：#29-34 六条入库——testbed 持久/JPA 缓存/多构造器/视图列序/git add 圈定/回填断言）：①共享 testbed DB 跨 run 持久（新集成测试自建设备高位 id）②JPA 一级缓存 vs @Modifying 需 flushAutomatically+clearAutomatically ③多构造器必须 @Autowired（!115 事故）④CREATE OR REPLACE VIEW 只能尾加列（canonical 视图事故）⑤git add 路径圈定防漏（T3/T4 两次）⑥文字回填必须锚点 assert + grep 双验（P-j 事故）
- [x] 24. [用户裁决] 脏文件（2026-12-21：AGENTS.md 本就干净；build.number 938 随部署提交）（会话前即存在，一路 stash/pop）——commit / 丢弃 / 拆分
- [x] 25. [主智能体] workstream 记忆瘦身（2026-12-21：重写为概要+关键决策，指向 TODO 正本）
- [ ] 26. [低优先挂账] D1 #132 回栏 APPROACHING 残留｜D2 #140 7 天关联过久｜D3 fence 22 重画｜D4 型号常数样本扩充（随新设备入网）｜D5 #131/#126 可视化走查（随 #2 一起）

## 已关闭（防重复）

- ✅ B4 运营约定——被生命周期 spec ① 制度化取代（绑定前强制标定）
- ✅ 11 楼 RTK 点 96/97/103/104 无需加 yml——半径 50 m 内 34/35 已覆盖全簇（各点相距 ~15 m）
- ✅ A3 拉取侧 404 优化——T15 合流解决
- ✅ 无牛 provision 可发现性——T14 侦查确认默认选中「暂不安装」+ 引导指路，死锁风险降级
- ✅ O2' 拉取侧冗余——随 A3 数据源切换消除
