# P4 围栏预警区域管理 · zcode 视觉验收提示词

你是视觉验收代理。请用你自带的内建浏览器，对智慧畜牧 P4 围栏预警区域管理做 C1–C9 的逐屏截图与交互验收，并输出证据。只做验收，不改代码、不提交、不推送。

## 环境与账号

- dev 地址：`http://172.22.1.123:19080`
- 当前部署版本：build `897`
- 浏览器视口：CSS `390 x 844`，DPR 2；每屏至少一张首屏截图，长页面补一张滚动到底截图
- 主账号（OWNER）：`13800138000` / `123`
- 只读角色（WORKER）：`13800138001` / `123`
- 进入后确认当前牧场为 `HKT 主牧场`；不是则用右上角 FarmSwitcher 切换
- 只操作 dev，所有新建测试数据统一命名 `ZCODE-P4-<时间戳>`，验收结束通过 UI 删除；删不掉的在报告中列出 id 与原因

## 参考文件

- 规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`
  - 页面规格：§5.1–§5.8
  - 弹层：§6 O1–O8
  - 验收项：§12 C1–C9
- 静态高保真原型：`docs/prototypes/fence-site-hierarchy-prototype.html`，锚点 `#screen-1` 到 `#screen-8`
- 交互高保真原型：`docs/prototypes/fence-site-hierarchy-interactive.html`
- 当前实现路由：
  - `/ranch`（牧场页，底部「围栏」Tab）
  - `/fence/sites`（S2 管理列表）
  - `/fence/sites/new`（S3 新建向导）
  - `/fence/sites/{siteId}`（S4 详情）
  - `/fence/sites/{siteId}/adjacency`（S8 相邻关系）
  - 区域表单与边界编辑没有独立路由，分别从 S4 的「新增区域」「编辑区域」「编辑安全边界」按钮进入
- UI 文案以实现为准，核对时同时记录 app_zh.arb 的 key 与页面可见文字。主要 key：
  - S1：`fenceSiteTitle`、`fenceSiteReadOnly`、`fenceSiteManage`、`fenceSiteEmptyMonitor`、`fenceSiteTileSites`、`fenceSiteTileSitesSub`
  - S2：`fenceSiteAdd`、`fenceSiteIntro`、`fenceSiteDeleteRule`、`fenceSitePillZones`、`fenceSitePillZonesParticipating`、`fenceSitePillLivestock`、`fenceSitePillAlerts`、`fenceSiteBoundaryNormalPill`、`fenceSiteBoundaryMissingPill`、`fenceSitePillAdjacency`、`fenceSitePillAdjacencyNone`
  - S3：`fenceWizardTitle`、`fenceWizardStepBasic`、`fenceWizardStepBoundary`、`fenceWizardStepZones`、`fenceWizardBasicNote`、`fenceWizardSourceNote`、`fenceSourceDevice`、`fenceSourcePhone`、`fenceSourceManual`、`fenceSourceGpx`、`fenceWizardBoundaryGenerated`、`fenceWizardBoundaryMissing`、`fenceWizardSkip`、`fenceWizardAddZone`、`fenceWizardFinish`、`fenceWizardNameRequired`
  - S4：`fenceSiteBoundary`、`fenceSiteBoundaryScopeNote`、`fenceBoundaryStatus`、`fenceBoundaryNoBoundaryStatus`、`fenceBoundaryD`、`fenceBoundaryDValue`、`fenceBoundaryZones`、`fenceSiteBoundaryParticipation`、`fenceSiteBoundaryParticipationValue`、`fenceSiteBoundaryOverlap`、`fenceSiteBoundaryOverlapNone`、`fenceBoundaryEditTitle`、`fenceBoundaryConfigTitle`、`fenceBoundaryRemove`、`fenceBoundaryDelete`、`fenceZoneAddTitle`
  - S4 设置：`fenceAdjacencyTitle`、`fenceSiteAdjacencySub`、`fenceSiteAdjacencySubNone`、`fenceSiteSettingDisable`、`fenceSiteSettingEnable`、`fenceSiteSettingDelete`、`fenceSiteDeleteBlocked`、`fenceSiteDeleteAvailable`、`fenceSiteDeleteNote`
  - 区域表单：`fenceZoneModeAlert`、`fenceZoneModeStatus`、`fenceZoneModeOff`、`fenceZoneModeAlertDesc`、`fenceZoneModeStatusDesc`、`fenceZoneModeOffDesc`、`fenceZoneInside`、`fenceZoneOutside`、`fenceZoneEqual`、`fenceZoneNoBoundary`、`fenceZoneAckNoBoundary`
  - 边界编辑：`fenceBoundaryEditTitle`、`fenceBoundaryVertexCount`、`fenceBoundaryRevalidateOk`、`fenceBoundaryRevalidateBad`、`fenceBoundarySave`、`fenceFormReset`
  - S8：`fenceAdjacencyNote`、`fenceAdjacencyEmpty`、`fenceAdjacencyAddTitle`、`fenceAdjacencyModalNote`、`fenceAdjacencyA`、`fenceAdjacencyB`、`fenceAdjacencySave`、`fenceAdjacencyRemove`、`fenceAdjacencySelf`、`fenceAdjacencyDuplicate`、`fenceAdjacencySelectTwo`
  - O1/O2/O5/O6/O8：`fenceZoneParticipationTitle`、`fenceZoneParticipationCurrent`、`fenceSiteRenameTitle`、`fenceSiteRenameNote`、`fenceSiteNameEmpty`、`fenceSiteDeleteBlockedTitle`、`fenceSiteDeleteBlockedBody`、`fenceSiteDisableTitle`、`fenceSiteEnableTitle`、`fenceSiteDeleted`、`fenceSiteDisabledToast`、`fenceSiteEnabledToast`

## 必须完成的 C1–C9

### C1 · S1 首屏

1. 打开 `/ranch`，切到「围栏」Tab。
2. 截图：AppBar 标题应为当前牧场名，右侧是 FarmSwitcher；AppBar 没有管理入口。
3. 列表标题右侧应有管理入口，对应 key `fenceSiteManage`。
4. 截图保存为 `C1-s1.png`。
5. 判定：截图中必须能同时看到 AppBar、FarmSwitcher、列表标题行和管理入口；缺一即 FAIL。

### C2 · S1 只读与三态徽标

1. OWNER 身份进入 S1。
2. 走查：S1 内不得出现新建、编辑、删除入口；点区域/边界不应打开编辑。
3. 若当前数据没有同时覆盖 ALERTS、STATUS_ONLY、OFF 三种区域，先在 S2/S4 新建或调整一个测试 Site，使三种徽标同时出现，再截图。
4. 三态徽标应分别对应 `fenceZoneModeAlert`、`fenceZoneModeBadgeStatus`、`fenceZoneModeOff`。
5. 截图保存为 `C2-s1-badges.png`；点击走查结论写入报告。

### C3 · S2 管理列表

1. 从 S1 点管理入口进入 `/fence/sites`。
2. 截图 `C3-s2.png`，核对：
   - 说明卡 `fenceSiteIntro`
   - Site 卡名称与启用/停用 pill
   - meta pills：`fenceSitePillZones` 或 `fenceSitePillZonesParticipating`、`fenceSitePillLivestock`、有告警时的 `fenceSitePillAlerts`、`fenceSiteBoundaryNormalPill`/`fenceSiteBoundaryMissingPill`、`fenceSitePillAdjacency`/`fenceSitePillAdjacencyNone`
   - 底部删除约束 `fenceSiteDeleteRule`
3. 空列表态：若可造一个空农场不可行，至少用只读角色或现有空数据截图；没有空数据时在报告中标注 NOT TESTED，不要伪造截图。

### C4 · S3 新建向导

1. 从 S2 点右上新建按钮进入 `/fence/sites/new`。
2. 截图 `C4a-s3-basic.png`：stepper 三步、名称输入、备注输入、`fenceWizardBasicNote`。
3. 名称留空点下一步，确认 `fenceWizardNameRequired` toast，再填 `ZCODE-P4-<时间戳>`。
4. 第 2 步任选一个来源（设备轨迹/手机轨迹/手动绘制/导入 GPX），截图 `C4b-s3-boundary.png`，核对来源卡、`fenceWizardBoundaryGenerated`、`fenceWizardSkip`。
5. 第 3 步截图 `C4c-s3-zones.png`，点新增区域，在区域表单填名称、选「仅状态」、保存；确认草稿卡出现。
6. 点「完成创建」，确认回到 S2 并 以实际可见的创建成功 toast 文案记录，再进入该 Site 详情。
7. 注意：当前实现的边界来源使用预置多边形，不是地图绘制；这是已知差距，记录为 PARTIAL，不作为新增 bug。

### C5 · S4 详情

1. 打开刚创建或已有 Site 的 `/fence/sites/{siteId}`。
2. 截图 `C5-s4.png`，核对：
   - 面包屑：牧场 › Site 名
   - 边界卡标题 `fenceSiteBoundary` + `fenceSiteBoundaryScopeNote`
   - 5 个信息行：`fenceBoundaryStatus` 或 `fenceBoundaryNoBoundaryStatus`、`fenceBoundaryD`/`fenceBoundaryDValue`、`fenceBoundaryZones`、`fenceSiteBoundaryParticipation`/`fenceSiteBoundaryParticipationValue`、`fenceSiteBoundaryOverlap`/`fenceSiteBoundaryOverlapNone`
   - 主按钮 `fenceBoundaryEditTitle` 或 `fenceBoundaryConfigTitle`；次按钮 `fenceBoundaryRemove`/`fenceBoundaryDelete`
   - 区域区每行徽标、编辑/删除按钮、`fenceZoneAddTitle`
   - 设置三行：`fenceAdjacencyTitle`、`fenceSiteSettingDisable`/`fenceSiteSettingEnable`、`fenceSiteSettingDelete`
3. 有区域/牲畜时点删除，截图 O6 `C5-o6-blocked.png`，核对 `fenceSiteDeleteBlockedTitle`/`fenceSiteDeleteBlockedBody`。

### C6 · 区域三态与降级确认

1. 在 S4 区域区点某区域徽标，打开 O1 参与方式弹层；截图 `C6-o1.png`，核对 `fenceZoneParticipationTitle`、`fenceZoneParticipationCurrent`、三张单选卡。
2. 确认默认新建区域为「仅状态」。
3. 从 ALERTS 降到 STATUS_ONLY 或 OFF，确认出现 O2 确认弹层；截图 `C6-o2.png`。
4. 取消后状态不变；再确认一次，记录 toast 与最终徽标。
5. 当前 O1/O2 的底部弹层样式必须与交互原型一致；只截图，不改样式。

### C7 · 区域表单几何与校验

1. 在 S4 点新增区域进入区域表单。
2. 截图 `C7a-zone-form.png`：名称、三态单选、几何来源、预览区、校验条。
3. 分别制造：
   - 合法包含：截图 `C7b-inside.png`
   - 与边界完全重合：截图 `C7c-equal.png`
   - 顶点越界：截图 `C7d-outside.png`
   - Site 无边界：截图 `C7e-no-boundary.png`，确认 `fenceZoneAckNoBoundary` 勾选前保存禁用
4. 当前实现用示意图预览，不是真实地图图层；T9pre 地图图层已接入 S1，但 S5/S6 尚未接地图。此项记录 PARTIAL，并写明差距。

### C8 · S7 边界编辑

1. 在 S4 有边界的 Site 点「编辑安全边界」进入边界编辑。
2. 截图 `C8-s7.png`：顶点列表、当前顶点数、重置、保存。
3. 尝试添加/删除/编辑顶点，使某个区域越界，确认出现 `fenceBoundaryRevalidateBad` 且保存按钮禁用；截图 `C8-s7-blocked.png`。
4. 恢复合法边界，确认 `fenceBoundaryRevalidateOk` 且保存可用；保存后截图 toast 与 S4 更新。
5. 当前实现是顶点坐标列表编辑，不是地图拖拽；记录 PARTIAL，并明确“拖拽未实现”属于已知差距。

### C9 · S8 相邻关系

1. 从 S4 设置卡「预警区域相邻关系」进入 `/fence/sites/{siteId}/adjacency`。
2. 截图 `C9-s8.png`，核对说明 `fenceAdjacencyNote`、空态 `fenceAdjacencyEmpty`、关系卡与「解除」按钮。
3. 点右上加号打开 O7，截图 `C9-o7.png`，核对 `fenceAdjacencyAddTitle`、`fenceAdjacencyModalNote`、两个下拉、`fenceAdjacencySave`。
4. 选择同一个 Site，确认 `fenceAdjacencySelf`；选择已有相邻关系，确认 `fenceAdjacencyDuplicate`；未选满确认 `fenceAdjacencySelectTwo`。
5. 新增一条合法关系，确认 toast `fenceAdjacencySaved`；解除，确认 `fenceAdjacencyRemoved`。

## 角色与旧路由补充

- 用 WORKER 账号登录：
  - S1 不应显示管理入口。
  - 直接打开 `/fence/sites` 应被拒绝或显示无权限；不得出现 CRUD 成功操作。
  - 记录实际状态码/页面/可见文案。
- 旧路由 `/fence`、`/fence/form` 现在应返回统一 404/错误页，不再进入旧围栏表单；截图 `old-route-404.png`。

## 截图与报告格式

- 截图目录：`docs/testing/evidence/P4-visual-2026-12-11/`
- 文件命名：`C1-s1.png`、`C2-s1-badges.png`、`C3-s2.png`、`C4a-s3-basic.png`、`C4b-s3-boundary.png`、`C4c-s3-zones.png`、`C5-s4.png`、`C5-o6-blocked.png`、`C6-o1.png`、`C6-o2.png`、`C7a-zone-form.png`、`C7b-inside.png`、`C7c-equal.png`、`C7d-outside.png`、`C7e-no-boundary.png`、`C8-s7.png`、`C8-s7-blocked.png`、`C9-s8.png`、`C9-o7.png`、`old-route-404.png`
- 报告文件：`docs/testing/2026-12-11-P4-visual-acceptance-report.md`
- 报告表格列：验收项、结论（PASS/FAIL/PARTIAL/NOT TESTED）、截图路径、可见文案与 i18n key、与静态/交互原型的差异、控制台错误、失败网络请求、复现步骤
- 控制台错误与失败请求必须逐条记录；403 在 WORKER 场景是预期，需标注。
- 任何 FAIL 必须给出可复现步骤、页面 URL、截图、控制的台报错；不要只写“样式不对”。
- 最后给出汇总：PASS 数、FAIL 数、PARTIAL 数、NOT TESTED 数，以及是否建议进入用户验收。

## 约束

- 只验收，不修改代码、不提交、不推送、不直接改数据库。
- 不把测试数据留在 dev；删除失败时在报告列出 Site id、区域 id。
- 不把规格语言当成界面文案；可见文案以页面和 app_zh.arb 为准。
- 如页面无法打开或构建版本不符，先记录环境证据，不要用推测替代截图。
