# 议题 #34 与 #154 验收测试报告（test 环境）

| 项 | 内容 |
|---|---|
| 日期 | 2026-12-27（北京时间 00:36–01:50） |
| 执行 | ZCode（代替人工 QA） |
| 环境 | test（`https://<内网地址>:18443`），网页版 |
| 被测构建 | v1.0.1-b950（构建号以交接信息为准；应用容器于 2026-12-27 00:16 启动，测试从 00:36 开始） |
| 账号 | 牧场主种子账号、牧工种子账号（凭据见部署参考文档） |
| 操作方式 | 浏览器手机视口 390×844；真实鼠标点击；界面文字取自页面语义树，界面状态取自截图与像素取色 |
| 议题 | GitLab #34 围栏告警四处入口 + 围栏筛选非空；GitLab #154 类型名称本地化 + 详情字段 |
| 证据目录 | `docs/testing/evidence/2026-12-27-issues-34-154-qa/`（截图 37 张 + 4 份结构化结果 JSON） |

## 一、结论

- **#154：四条用例全部通过，可以关闭。** 告警列表、三种类型的详情单、严重告警弹层、旧式详情单，中英文界面都不再出现英文类型码；旧式详情单的「所在围栏」显示围栏名称，不再是“-”。
- **#34：七条用例中五条通过（A1、A2、A4、A6、A7），两条在 test 上按现有数据无法原样执行（A3、A5），以替代证据覆盖，没有发现功能缺陷；经负责人确认后按替代证据关单（2026-12-27）。** 原因都是测试数据前置不满足，不是产品问题：
  - A3（区域行的告警徽标）：test 农场 1 的两个站点当前都没有区域（区域数 0），徽标没有可渲染的行。
  - A5（牧工三处入口）：牧工种子账号在农场 1 的成员关系是“停用”，登录后只能进入牧场 2（Pampas Steppe），而牧场 2 没有任何围栏告警。
  - 两条都已取到替代证据（见第五节）。负责人裁决：接受替代证据关单，不改 test 数据、不新建账号；严格补测的条件保留在第五节，供日后补数据后复测参考。

测试全程只做了查看类操作：没有忽略、处理、已读任何告警，没有改任何配置；农场 1 当前告警 12 起、未读 9 条，测试前后一致。

## 二、结果总览

| 议题 | 用例 | 结果 | 一句话说明 |
|---|---|---|---|
| #34 | A1 概览「围栏」瓷砖 | **通过** | 进入告警中心，「围栏」芯片选中，列表 1 条 |
| #34 | A2 围栏页签「告警」瓷砖 | **通过** | 同 A1 |
| #34 | A3 区域行告警徽标 | **未执行** | test 无区域行；徽标要打开的页面以直达地址验证通过（替代证据） |
| #34 | A4 站点卡「告警 {n}」胶囊 | **通过** | 进入告警中心，「围栏」芯片选中，列表 1 条 |
| #34 | A5 牧工 | **部分执行** | 牧工在牧场 2：无「管理 ›」、直访站点管理页被拦、两处瓷砖可进（列表 0 条）；“列表非空”未能用牧工身份验证，以牧工令牌读取农场 1 接口的结果佐证 |
| #34 | A6 角标与总数一致 | **通过** | 页签角标 12 = “共 12 起” = 接口 10 + 2 |
| #34 | A7 英文重复 A1 | **通过** | 英文界面完整，芯片选中，列表 1 条 |
| #154 | B1 列表与详情无类型码 | **通过** | 11 条列表 + 3 种类型详情单，无类型码 |
| #154 | B2 「所在围栏」 | **通过** | 围栏告警显示“高速旁边安全预警”；牲畜类告警的接口返回场区边界围栏名 |
| #154 | B3 严重告警弹层进详情 | **通过** | 中文名称，无类型码 |
| #154 | B4 英文重复 B1、B2 | **通过** | 英文名称完整，无类型码、无中文残留 |

## 三、#34 逐条结果

### 数据基线（接口，牧场主，农场 1 HKT Main Ranch）

- 摘要接口：当前告警 = 活跃 10 + 待现场处理 2 = 12 起；其中围栏组 1 起（远离 1、接近 0、刚离开 0）；未读 9。
- 告警中心围栏筛选：工作台接口（类前缀 `/api/v1/farms/{farmId}` + 方法映射 `/alerts/workbench`，参数 `bucket=all&asset=fence`）返回 1 条——“牲畜 [胡-fb9fb] 已远离围栏 [高速旁边安全预警]，位置: (28.245398, 112.850264)”（告警 12709，设备 EUI 后 6 位 0fb9fb）。
- 站点列表：`GET /api/v1/farms/{farmId}/sites` 两个站点，区域数均为 0；站点“HKT高速旁边安全预警围栏”活跃告警数 1。

### A1 概览「围栏」瓷砖 — 通过

- 步骤：牧场页 →「概览」页签 →「当前告警」段 → 点整块「围栏」瓷砖（瓷砖文字：围栏 / 1 / 接近 0 / 刚离开 0 / 远离 1）。
- 实际：进入「告警中心」；资产芯片中「围栏」为选中态（描边与文字为绿色，绿色像素占比 0.0999，其余四个芯片为 0）；列表“已显示 1 / 1”，条目标题“牲畜 [胡-fb9fb] 已远离围栏 [高速旁边安全预警]，位置: (…)”；本次点击触发的请求带 `asset=fence`，返回 200。
- 证据：`A1-01-overview-current-alerts-fence-tile.png`、`A1-02-alert-centre-fence-chip-selected.png`；`run-a-owner-zh.json` 的 A1 节。

### A2 围栏页签「告警」瓷砖 — 通过

- 步骤：牧场页 →「围栏」页签 → 点「告警」瓷砖（告警 / 1 / 接近 0 / 刚离开 0 / 远离 1）。
- 实际：同 A1——进入「告警中心」，「围栏」芯片选中，“已显示 1 / 1”，请求带 `asset=fence` 返回 200。
- 证据：`A2-01-fence-tab-alert-tile.png`、`A2-02-alert-centre-from-fence-tab-tile.png`。

### A3 区域行的告警徽标 — 未执行（数据前置不满足）

- 原因：徽标只渲染在“区域行”上，且只在该区域的围栏有生效围栏告警时出现。test 农场 1 两个站点的区域数都是 0（接口 `zones` 为空数组），围栏页签里没有任何区域行；牧场主名下其余牧场也没有“区域行 + 围栏告警”的组合。
- 现场对照：QA 在 2026-12-15 议题截图里，农场 1 的站点还有 3 个区域；现在已被清空，属于期间数据变动。
- 替代证据（见第四节）：徽标点击后要打开的目标页面（按围栏编号筛选的告警中心）已用直达地址实测通过。
- 证据：`A3-01-deeplink-alerts-asset-fence-fenceId-63.png`。

### A4 站点卡「告警 {n}」胶囊 — 通过

- 步骤：「围栏」页签 →「管理 ›」→ 站点管理页（标题「围栏预警区域」）→ 站点卡“HKT高速旁边安全预警围栏”上的「告警 {n}」胶囊（实际显示“告警 1 ›”，末尾带 ›）→ 点击。
- 实际：进入「告警中心」，「围栏」芯片选中，“已显示 1 / 1”，请求带 `asset=fence` 返回 200。
- 证据：`A4-01-fence-tab-manage-button.png`、`A4-02-site-management-page.png`、`A4-03-site-card-alert-pill.png`、`A4-04-alert-centre-from-site-card-pill.png`。

### A5 牧工 — 部分执行

已验证（真实牧工账号，登录后落在它所属的牧场 2 Pampas Steppe）：

- 「围栏」页签可以打开，显示「只读监控」站点列表；**没有**「管理 ›」按钮（逐屏滚动核对）。
- 直接访问站点管理页地址（`/fence/sites`）被拦：浏览器地址被改回 `/ranch`，页面是牧场页，没有出现站点管理页。
- 「概览」页签的「围栏」瓷砖（围栏 0 /「无越界」）可点，进入「告警中心」，「围栏」芯片选中，“已显示 0 / 0”（牧场 2 没有围栏告警，属合理情形 4）。
- 「围栏」页签的「告警」瓷砖（告警 0 /「无越界」）可点，结果同上。
- 证据：`A5-01-real-worker-farm2-01-fence-tab.png`、`-02-direct-fence-sites.png`、`-03a-overview-fence-tile.png`、`-03b-alert-centre-from-overview-tile.png`、`-04a-fence-tab-alert-tile.png`、`-04b-alert-centre-from-fence-tab-tile.png`。

未能验证：牧工在“有围栏告警的牧场”里三处入口点进去列表非空。

- 原因：test 上牧工种子账号的牧场归属只有牧场 2；它在农场 1 的成员关系记录状态为“停用”（只读查库核实），而牧场 2 没有围栏也没有围栏告警。应用只允许进入牧场列表里的牧场，所以牧工在界面上到不了农场 1。
- 区域行徽标（第三处入口）同 A3，当前无数据。
- 证据目录里 `A5-02-*` 一组截图已删除：那是尝试“把界面角色改成牧工”的产物，应用启动后以服务端角色为准，实际仍是牧场主视角，不能作为牧工证据。

### A6 角标与总数一致 — 通过

- 记录（点击前）：「告警」页签角标 12；「当前告警」段右侧“共 12 起 · 点击进入”（界面文字来自 `secNeedsAttentionTotal` 模板）；底部导航角标同为 12；「围栏」瓷砖大数字 1。
- 接口对照：活跃 10 + 待现场处理 2 = 12；围栏组 1。
- 证据：`A6-01-ranch-overview-top.png`。

### A7 英文重复 A1 — 通过

- 语言切换经界面完成：「我的」→「语言」→ English（弹窗选项：中文 / English /「跟随系统」），切换后底部导航变为 Ranch / Profile。
- 实际：「概览」的 Fence 瓷砖（Fence / 1 / Near 0 / Just left 0 / Far 1）点击后进入 Alert Center；芯片 Fence 选中（绿色像素占比 0.0892，其余为 0）；“Showing 1 / 1”；条目标题“Livestock [胡-fb9fb] is far away from fence [高速旁边安全预警], location: (…)”。页面文字中除用户数据（围栏名称、牲畜编号）外没有中文，没有类型码。
- 证据：`A7-00-language-dialog-zh.png`、`A7-00b-profile-after-switch-en.png`、`A7-01-overview-fence-tile-en.png`、`A7-02-alert-centre-fence-chip-selected-en.png`；`run-en-owner.json`。

## 四、#154 逐条结果

### B1 列表与详情无类型码 — 通过

- 告警中心「全部资产」下共 11 条（12 起告警按条目聚合），逐条滚动读取标题，没有形如类型码的文字。
- 点开三条不同类型的条目详情单：围栏类（牲畜 胡-fb9fb，设备 0fb9fb）、设备离线类（牲畜 胡-fba38，设备 0fba38）、信号弱类（设备 0fb98e）。详情单里的类型标签、证据行、生命周期都是中文（如「已经远离围栏」「置信正常」「设备离线」），没有类型码。
- 证据：`B1-01-alert-centre-all-assets-top.png`、`B1-02-detail-fence-item.png`、`B1-03-detail-device-offline-item.png`、`B1-04-detail-link-quality-item.png`；`run-b-owner-zh.json`。

### B2 「所在围栏」 — 通过

- 围栏类告警（界面实测）：牧场页「{count} 条严重告警」（实际显示“1 条严重告警”）→ 严重告警弹层 → 点该行 → 旧式详情单。「所在围栏」一栏显示“高速旁边安全预警”（之前恒为“-”）；同一张单里「发生时间」显示“12/25 09:29”，也顺带复验通过。
- 牲畜类告警（接口证据）：旧式详情单只接受“严重”级别的告警入口，农场 1 当前只有这一条严重告警，没有可点开的牲畜类条目。详情单的「所在围栏」取自详情接口的围栏名称字段，用同一接口核对：
  - 告警 12711（设备离线，牲畜 胡-fb9fb）→ 围栏名称“高速旁边安全预警”（取牲畜所属场区的边界围栏）；
  - 告警 12695（设备离线，牲畜 胡-fba38）→ “高速旁边安全预警”；
  - 告警 12698（设备信号弱，无牲畜）→ 空，界面显示“-”（纯设备告警，属设计）。
- 证据：`B2-01-legacy-detail-fence-name.png`；`run-b-owner-zh.json` 的 api 节。

### B3 严重告警弹层进详情 — 通过

- 步骤：牧场页 →“1 条严重告警”→ 弹层（标题「严重告警」，提示「点击查看告警详情」，一行告警）→ 点该行。
- 实际：进入旧式详情单，标题“已经远离围栏 · 高速旁边安全预警”，标签为「已经远离围栏」「置信正常」「严重」「活跃」「规则触发」，全部是中文名称，没有类型码。
- 证据：`B3-00-ranch-severe-alert-chip.png`、`B3-01-severe-alert-sheet.png`、`B3-02-detail-from-severe-sheet.png`。

### B4 英文重复 B1、B2 — 通过

- B1 部分：英文列表 11 条无类型码；三条详情单（围栏类、设备离线类、信号弱类）标签为 Far away / Confidence OK / Critical 等，无类型码。
- B2 部分：英文严重告警弹层（Severe alerts）→ 旧式详情单，Fence 一栏为“高速旁边安全预警”，Occurred At 为“12/25 09:29”。
- 中文残留核对：列表、三类详情单、弹层、旧式详情单的每一行文字逐行检查，除围栏名称与牲畜编号这类用户数据外没有中文。
- 证据：`EN-B1-01`…`EN-B1-04`、`EN-B2-01-legacy-detail-fence-name.png`、`EN-B3-00`、`EN-B3-01`、`EN-B3-02`；`run-en-owner.json`。

## 五、未执行项的替代证据与补测条件

| 用例 | 已有的替代证据 | 严格补测需要什么 |
|---|---|---|
| A3 区域行徽标 | 徽标点击后打开的目标页面已用直达地址实测：`/alerts?asset=fence&fenceId=63&source=fence` → 告警中心、「围栏」芯片选中、“已显示 1 / 1”，请求带 `asset=fence&fenceId=63` 返回 200；研发在 dev 的走查截图 14 覆盖了徽标本身 | 农场 1 某个站点下有至少一个区域，且该区域的围栏有生效围栏告警（需要新建区域 + 设备相对该区域产生告警） |
| A5 牧工三处入口 | 牧工令牌对农场 1 的接口可读：工作台接口（类前缀 `/api/v1/farms/{farmId}` + 方法映射 `/alerts/workbench`，参数 `asset=fence`）返回 200、1 条，站点读取 200；真实牧工在牧场 2 的界面证据见第三节 | 牧工账号在农场 1 有生效的成员关系（或另一个在农场 1 的牧工账号）。注意：被移除的牧工无法经产品的新增成员功能加回同一牧场（见第七节第 6 条），所以只能改库把那条停用记录临时置为生效、测完改回，或新建一个牧工账号（会留下残留用户） |

处置结果（2026-12-27）：负责人裁决接受替代证据关单，不改 test 数据、不新建账号；议题 #34 已留验收通过评论并关闭。上表的补测条件保留，供日后补齐数据后复测参考。

## 六、合理情形核对（未当缺陷）

1. 「围栏」筛选下的条目标题是“牲畜 [编号] …”而不是围栏名——符合既有归类规则，未报。
2. 「围栏」芯片上的条目数（1）不大于概览「围栏」瓷砖数字（1）——本次两者相等，未报。
3. 「全部资产」的计数大于各芯片之和——本次 12 起告警聚合为 11 个条目，未报。
4. 无围栏告警时进入「围栏」筛选列表为空——牧工在牧场 2 见到“已显示 0 / 0”，未报。
5. 牧工看不到「管理 ›」与站点管理页——权限设计，未报。

## 七、范围外观察项（不属于这两张议题，已立单 #168 跟踪）

1. **严重告警弹层里的时间显示的是世界时**：弹层那一行显示“12/25 01:29”，而同一告警在列表、两种详情单里都显示“12/25 09:29”（接口发生时间 2026-12-25T01:29:40Z，即北京时间 09:29）。相差 8 小时。证据：`B3-01-severe-alert-sheet.png` 对比 `B3-02-detail-from-severe-sheet.png`。
2. **英文界面下「我的」页有三处未本地化**：订阅卡片的状态徽标直接显示英文状态码 RENEWAL_FAILED；“Livestock Count”右侧显示中文“无限制”；编辑按钮的无障碍名称是中文。与 #154 的告警两处无关，但性质相同（类型码/中文残留）。证据：`OBS-01-profile-top-en.png`。
3. **告警中心四个分组卡在英文下副标被截断**（390 宽）：“Breach · epid…”“Approach · ba…”“AI watch · no …”。中文完整，仅英文受影响。证据：`A7-02-alert-centre-fence-chip-selected-en.png`。
4. **牧工账号的数据与接口可见性**：牧工种子账号在农场 1 的成员关系为“停用”，但其登录令牌仍能读到农场 1 的摘要、站点、围栏和告警（接口按租户校验，不按牧场成员校验）。是否有意如此需要研发确认。
5. **test 农场 1 的区域数据已变化**：12-15 时站点有 3 个区域，现在为 0。后续围栏预警相关测试如果依赖区域行，需要先补数据。
6. **被移除的牧工无法经新增成员功能加回同一牧场**（按代码核实，未实测）：新增成员时的“是否已在牧场”判断不区分状态，停用的记录也会让接口返回冲突并提示“用户已在该牧场中”（`FarmController.java:201`）。这直接导致本报告 A5 的严格补测不能走产品功能。

处置结果（2026-12-27）：负责人裁决合成一张新单跟踪，以上六项已列入 #168（第 4 项作为“待研发确认是否为设计”，第 5 项作为环境数据知会）。

## 八、测试过程说明

- 登录令牌通过登录接口获取后注入浏览器会话，等同于登录；每个账号令牌缓存复用。过程中我的脚本曾因每次调用都重新登录触发一次登录限流（HTTP 429），改为缓存后恢复，对测试结果无影响。
- 文字证据以页面语义树为准；芯片选中态用截图像素取色判断；截图为 2 倍清晰度。目检截图时曾把分组卡的“10”误读为“7”，经裁剪放大与语义树双重核对后确认是“10”，未计入任何结论。
- 结果 JSON（`run-a-owner-zh.json`、`run-b-owner-zh.json`、`run-en-owner.json`、`run-a5-worker.json`）保存了每一步的页面文字、芯片取色、触发的接口请求与接口摘录；内网地址与手机号已脱敏。
- 议题动作记录（均为 2026-12-27，北京时间）：#154 验收通过评论（note 6491，附 4 张截图）并于 01:54 关闭；#34 验收通过评论（note 6533，附 4 张截图，写明两条以替代证据覆盖及负责人确认的收口方式）并于 10:06 关闭；范围外观察项合成新单 #168。

---

<details><summary>研发核对用（QA 可跳过）</summary>

- 被测修法对应实现：概览「围栏」瓷砖与围栏页签「告警」瓷砖的跳转在 `ranch_fence_tab.dart:197`（`/alerts?asset=fence&source=fence`）；区域行徽标在 `site_cards.dart:338`（`/alerts?asset=fence&fenceId={id}&source=fence`），站点卡胶囊在 `site_cards.dart:491`；站点管理页路由守卫在 `app_router.dart:169`（仅牧场主与 B 端管理员）。
- 「管理 ›」只对可管理角色渲染：`site_monitor_list.dart:62`。
- 旧式详情单入口只有严重告警弹层：`ranch_page.dart:1648`；打开后重新请求 `GET /api/v1/farms/{farmId}/alerts/{alertId}` 并取围栏名称字段：`alert_detail_sheet.dart:88`，空值显示“-”：`alert_detail_sheet.dart:417`。后端解析顺序（告警自带围栏 → 牲畜所属场区的边界围栏）在 `AlertFenceNameResolver.java:34`。
- 围栏筛选接口：`AlertWorkbenchController.java:37`（类前缀一段 `/api/v1/farms/{farmId}`，方法映射一段 `/alerts/workbench`）。
- 牧场列表按生效成员关系过滤：`FarmApplicationService.java:123`；牧场范围拦截器只校验租户归属：`FarmScopeInterceptor.java:99`。
- 观察项 1 的位置：严重告警弹层行用 `ranch_page.dart:1579` 解析接口时间，`ranch_page.dart:1620` 直接格式化，`app_time.dart:49` 不做时区转换。
- 观察项 2 里“无限制”的位置：`usage_progress_bar.dart:43` 写死了中文字符串（文案键 `gateTypeNone` 已有英文 Unlimited）。
- 文案键：`ranchTabOverview`、`ranchTabFence`、`ranchTabAlerts`、`secNeedsAttention`、`secNeedsAttentionTotal`、`tileFenceSubClear`、`fenceSiteManage`、`fenceSiteTitle`、`fenceSiteReadOnly`、`fenceSitePillAlerts`、`alertFenceAlertCount`、`alertCenterTitle`、`workbenchAllAssets`、`workbenchLivestock`、`workbenchHerd`、`workbenchFence`、`workbenchDevice`、`workbenchShownOf`、`heroAttentionAlerts`、`ranchSevereAlertTitle`、`ranchSevereAlertHint`、`ranchSevereAlertCenter`、`alertDetailFence`、`alertDetailOccurredAt`、`alertDetailLivestockCode`、`alertDetailSource`、`fencePhaseFar`、`alertTypeFenceBreach`、`alertTypeDeviceOffline`、`fenceConfidenceOk`、`alertSourceRule`、`navMine`、`navRanch`、`settingsLanguage`、`settingsLanguageZh`、`settingsLanguageEn`、`settingsLanguageSystem`、`alertActionMarkAllRead`、`alertBatchTitle`、`fenceSiteTileSites`、`alertFenceStatusTitle`、`fenceTileLivestock`、`tileFencePhaseApproach`、`tileFencePhaseJustLeft`、`tileFencePhaseFar`、`tileHealth`、`tileHealthSubNone`、`tileDevice`、`tileDeviceTypeOffline`、`tileDeviceTypeLink`、`workbenchNeedsOnSite`、`heroAttentionOutside`、`fenceSiteZoneCount`、`fenceSiteTileSitesSub`、`alertFencePhaseTitle`、`fenceSiteNoBoundaryLineTitle`、`fenceSiteNoBoundaryLineSub`、`alertDetailDevice`、`workbenchImmediate`、`workbenchField`、`workbenchKeyMetrics`。
- 自动化脚本在会话临时目录，不入库；复跑方式见结果 JSON 的 requests 字段（每个入口触发的接口）。

</details>
