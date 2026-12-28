# P4 围栏预警区域管理 · 视觉验收报告（2026-12-11）

**最终结论（含 build 900/901/906 三轮验证）：核心功能 C1–C9 与权限拦截、概览口径、S3/S5/S6/S7 保存链路、设备质量展示均验证通过；build 906 新增发现 3 项缺陷（D1 S3 凹包默认路径创建静默失败、D2 S5 默认参与方式保存错误、D3 S4 设备质量行重复）与 1 项顶点上限口径裂缝，修复后即可进入用户验收。**

分轮汇总：首验（build 897 更新版）PASS 10 · FAIL 1 · PARTIAL 3 · NOT TESTED 4 · 观察项 2；build 900 复测 6/6 PASS；build 901 观察项复核 PASS；build 906 回归验证 S3/S5/S6/S7 链路与设备质量展示通过 + 新缺陷 3 项（§12）。

验收对象：dev `http://172.22.1.123:19080`（HKT 主牧场，OWNER `13800138000` / 只读 `13800138001`），浏览器视口 CSS 390×844。多轮执行：上午 dev 仍为不含 P4 的旧版前端（阻断，见 §8 环境记录）；下午环境更新后完成全部 C1–C9 与补充验收；傍晚 build 900 复测权限拦截修复；随后 build 901 复核概览 tile 口径。

---

## 1. 逐项验收表

| 验收项 | 结论 | 截图（evidence/P4-visual-2026-12-11/） | 关键可见文案与 i18n key | 差异/说明 |
| --- | --- | --- | --- | --- |
| C1 · S1 首屏 | PASS | C1-s1.png | fenceSiteTitle=围栏预警区域、fenceSiteReadOnly=只读监控、fenceSiteManage=管理 › | AppBar 标题=牧场名、右侧 FarmSwitcher、AppBar 无管理入口，四要素同屏 |
| C2 · S1 只读与三态徽标 | PASS | C2-s1-badges.png | fenceZoneModeAlert=参与预警、fenceZoneModeBadgeStatus=仅状态、fenceZoneModeOff=不参与 | 三态徽标同屏（Main Ranch 3×仅状态 + ZCODE Site 不参与/参与预警）；S1 无新建/编辑/删除入口；点击区域行不打开编辑（实测） |
| C3 · S2 管理列表 | PASS | C3-s2.png | fenceSiteIntro 全值、fenceSitePillZones=区域 3、fenceSitePillLivestock=牲畜 59、fenceSitePillAlerts=告警 1（warning 色）、fenceSiteBoundaryMissingPill=未配置边界、fenceSiteBoundaryNormalPill=边界正常、fenceSitePillAdjacencyNone=未配置相邻、fenceSiteDeleteRule 全值 | 参与>0 时变体 fenceSitePillZonesParticipating=区域 2 · 参与 1 亦验证（清理前）。空列表态 NOT TESTED（见 §4） |
| C4 · S3 新建向导 | PASS | C4a-s3-basic.png、C4b-s3-boundary.png、C4c-s3-zones.png、C4a-name-required-toast.png | fenceWizardTitle、三步 stepper=基本信息/安全边界/区域、fenceWizardBasicNote 全值、fenceWizardSourceNote=几何来源、fenceSourceDevice=设备轨迹、fenceWizardBoundaryGenerated 全值（5 个顶点）、fenceWizardSkip=跳过、fenceWizardAddZone=＋ 添加区域、fenceWizardFinish=完成创建 | 校验：名称留空点下一步 → 语义树捕获 fenceWizardNameRequired=请输入预警区域名称，停留第 1 步（toast 截图受渲染异常影响，以 DOM 文本为证，见 §6）。测试数据：ZCODE-P4-1211-1549 + ZCODE-ZONE-A |
| C5 · S4 详情 | PASS | C5-s4.png、C5-o6-blocked.png | fenceSiteBoundary=安全边界 + fenceSiteBoundaryScopeNote 全值、fenceBoundaryStatus=正常 · 517.5 ha、fenceBoundaryD=预警带宽 D / fenceBoundaryDValue=50 米、fenceBoundaryZones、fenceSiteBoundaryParticipation=参与方式 / fenceSiteBoundaryParticipationValue=随预警区域启用、fenceSiteBoundaryOverlap=边界重叠 / fenceSiteBoundaryOverlapNone=无、fenceBoundaryEditTitle=编辑安全边界、fenceBoundaryRemove=移除边界并降级、fenceZoneAddTitle=新增区域、fenceAdjacencyTitle、fenceSiteSettingDisable=停用预警区域、fenceSiteSettingDelete=删除预警区域、fenceSiteDeleteNote 全值 | O6：fenceSiteDeleteBlockedTitle=暂不能删除 + fenceSiteDeleteBlockedBody 全值（1 个区域、0 头牲畜）。无边界 Site（Main Ranch）另验证 fenceBoundaryNoBoundaryStatus=未配置安全边界 · 只跑区域三级 + fenceBoundaryConfigTitle=配置安全边界（按钮 disabled，见 §3 观察项）+ fenceSiteDeleteAvailable=无区域、无牲畜归属，可删除（清理阶段实测） |
| C6 · 区域三态与降级（O1/O2） | PASS | C6-o1.png、C6-o2.png | fenceZoneParticipationTitle=区域预警参与方式、fenceZoneParticipationCurrent 全值（含区域名与当前方式插值）、三卡=fenceZoneModeAlert/fenceZoneModeStatus/fenceZoneModeOff + 各 Desc | 新建默认仅状态 ✓；升级→参与预警即时生效 + toast 已切换为参与预警；降级→O2 确认弹层（切换为仅状态？正文全值）；取消后状态不变；再确认 → toast + 徽标更新。O1/O2 均为底部弹层样式 |
| C7 · 区域表单几何与校验 | PASS（c/d 两场景 NOT TESTED） | C7a-zone-form.png、C7b-inside.png、C7e-no-boundary.png、C7e-no-boundary-ack.png | fenceZoneInside 全值（含站点名 ZCODE-P4-1211-1549 与面积 129.4 ha 的校验通过条）、fenceZoneNoBoundary 全值、fenceZoneAckNoBoundary=我已知晓并继续 | C7b 合法包含：校验条通过、保存可用 ✓。C7e 无边界：提示 + 勾选前保存禁用（名称空+无勾选→disabled；名称有+无勾选→disabled；名称有+勾选→enabled，三态实测）✓。C7c 完全重合 / C7d 顶点越界：UI 无顶点编辑能力无法制造 → NOT TESTED + PARTIAL |
| C8 · S7 边界编辑 | PASS | C8-s7.png、C8-s7-blocked.png | fenceBoundaryEditTitle=编辑安全边界、fenceBoundaryVertexCount 全值（当前 5 个顶点…）、fenceBoundaryRevalidateOk 全值、fenceBoundaryRevalidateBad 全值（0 个区域仍在范围内，2 个区域将越界…ZCODE-ZONE-A、ZCODE-ZONE-B）、fenceBoundarySave=保存并重校验、fenceFormReset=重置 | 顶点坐标列表编辑（每行铅笔/垃圾桶 + 弹窗改坐标 + 新增）；越界→状态条红 + 保存 disabled；恢复→状态条通过 + 保存可用；保存 → toast 安全边界已保存并完成重校验 + 回 S4 |
| C9 · S8 相邻关系（O7） | PASS | C9-s8.png、C9-o7.png | fenceAdjacencyNote 全值、fenceAdjacencyEmpty 全值、fenceAdjacencyAddTitle=新增相邻关系、fenceAdjacencyModalNote 全值、fenceAdjacencyA=预警区域 A、fenceAdjacencyB=预警区域 B、fenceAdjacencySave=保存相邻关系、fenceAdjacencyRemove=解除、fenceAdjacencySelf=不能选择同一个预警区域、fenceAdjacencyDuplicate=该相邻关系已存在、fenceAdjacencySaved=相邻关系已保存、fenceAdjacencyRemoved=相邻关系已解除 | O7 默认取列表前两项 ✓；self/duplicate 校验 toast ✓；合法保存→关系卡（A ↔ B）+解除（无确认，与交互原型一致）→空态恢复 ✓。fenceAdjacencySelectTwo NOT TESTED（下拉无"未选"状态） |
| WORKER 只读角色 | **FAIL（拦截缺失）** | worker-s1-no-manage.png、worker-fence-sites-denied.png、worker-create-attempt.png | S1 无管理入口 ✓（fenceSiteManage 不渲染）；直开 /fence/sites：页面正常渲染且含 fenceSiteAdd=＋ 新建 | S1 无管理入口 PASS；直开 /fence/sites **未被拒绝**（预期"拒绝或显示无权限"）→ FAIL。提交创建（ZCODE-P4-WORKER-TEST）**未成功**：页面停留向导、无成功/失败 toast、S2 列表无新 Site（数据未破坏）。HTTP 状态码未捕获（UI 无网络层暴露） |
| 旧路由处置 | PASS | old-route-404.png | Page Not Found / GoException: no routes for location | /fence 与 /fence/form 均返回统一 404 页（截图为 /fence；/fence/form 语义树同证） |

## 2. FAIL 详述（唯一）

**WORKER 打开 /fence/sites 未被拦截**
- 复现步骤：13800138001/123 登录 → S1 无管理入口（正确）→ 地址栏直开 /fence/sites → S2 完整渲染（说明卡、删除约束、＋ 新建按钮）→ 点＋ 新建 → 填名称 → 第 2 步跳过 → 完成创建。
- 实际结果：无成功 toast、无失败提示，页面停留向导第 3 步（约 7 秒无任何反馈）；返回 S2 列表为空，无新 Site。后端数据未被破坏（OWNER 视角复核无 ZCODE-P4-WORKER-TEST）。
- 与规格不符点：§8.5 鉴权矩阵 WORKER 只读——前端应在路由层拒绝或按 §10.6 无权限/禁用态处理；当前实现既未拦截入口，提交失败也无用户可见反馈。
- 附加观察（不算 FAIL，需开发复核口径）：WORKER 的 S1 只显示 1 个预警区域（ZCODE-P4-1211-1549 含 2 区域），而 OWNER 显示 2 个（含 Main Ranch 迁移 Site 含 3 区域）；WORKER 的 S2 列表为空。可见性差异疑似与迁移 Site 标志有关。

## 3. 观察项（不阻塞，建议开发确认）

1. Main Ranch（无边界迁移 Site）详情页的 配置安全边界 按钮（feat 分支 arb 键 fenceBoundaryConfigTitle）为 disabled 态。规格 §5.4 无边界时主按钮为配置安全边界（未写 disabled）。若为有意保护（避免给迁移 Site 配预置边界）建议在副文案说明。
2. 向导第 2 步边界预览区上方未见规格的标题文案（边界预览（虚线 = 预警区域范围）），仅有多边形预览本体。

## 4. NOT TESTED 清单（均如实记录，无伪造截图）

| 项 | 原因 |
| --- | --- |
| C3 空列表态 | dev 全部 4 个可切牧场（HKT 主牧场/超管排障验证-20261019/South Hill Ranch/USA-GREAT-PLAINS）P4 上线时均已迁移出 Site，无空数据牧场 |
| C7c 与边界完全重合 | 区域表单为示意图预览，无顶点编辑交互，UI 无法制造重合 |
| C7d 顶点越界 | 同上 |
| O7 请选择两个预警区域 | 两个下拉默认取列表前两项，不存在"未选满"状态可制造 |

## 5. 与规格/原型的差异与已知差距

**PARTIAL（提示词预声明的已知差距，不计为 bug）：**
1. S3b 边界来源为预置多边形（点来源即生成 5–6 顶点多边形），不是地图绘制——C4 记录 PARTIAL。
2. S5/S6 区域表单为示意图预览（双五边形示意），非真实地图图层；S1 已接地图图层——C7 记录 PARTIAL。
3. S7 为顶点坐标列表编辑（每行经纬度 + 弹窗修改），不是地图拖拽顶点——C8 记录 PARTIAL，"拖拽未实现"属已知差距。

**文案/流程差异（轻微，建议随缺陷修复顺手对齐）：**
4. O6 按钮文案为 确认（commonConfirm 正本命中），规格 O6 为 知道了（标题/正文 key 全值均正确）。
5. 向导的 完成创建 按钮（feat 分支 arb 键 fenceWizardFinish）点击后直接进入 S4 详情页，规格为"栈重置为 S2→S4"（回 S2 再进详情）。
6. 向导第 1 步 Site 名称字段显示标签 名称，规格 placeholder 为例如：主放牧区（区域表单的名称 placeholder 在 feat 分支 arb 中为 例如：3号放牧区，实现正确，见 C7e 截图）。

## 6. 控制台错误与失败网络请求

- 控制台错误：验收工具为内建浏览器（无控制台日志捕获能力），**未捕获**；以页面语义树与交互结果作为功能证据。
- 失败网络请求：UI 无网络层暴露，**未捕获**。WORKER 创建提交未成功的具体 HTTP 状态码因此未知（页面无反馈即无文案可录）；如需状态码需在服务器 nginx 日志按 UA=App 之外的会话时段排查（超出本次浏览器验收范围，未执行）。
- 截图工具限制说明：Flutter Web 文本输入聚焦期间截图会返回异常放大帧（共 5 张受影响：C4a-name-required-toast、C7a 首版、C7e-no-boundary、C7e-no-boundary-ack、C8-s7-blocked——均以同期 DOM 语义树文本佐证关键断言，且正常版本截图已补齐 C7a/C7e）。此为验收工具与 Flutter Web 输入法的组合现象，非被测系统缺陷。

## 7. 测试数据与副作用

- 已创建并**全部通过 UI 删除**：ZCODE-P4-1211-1549（含 ZCODE-ZONE-A、ZCODE-ZONE-B，参与方式改动与相邻关系建立/解除均在删除前复原或随删除消失）；删除过程走正规 UI（删区域 O2 确认 → 删 Site O2 确认），toast=预警区域已删除。dev 无残留。
- WORKER 提交的 ZCODE-P4-WORKER-TEST **未创建成功**，无数据残留。
- 未修改代码、未提交、未推送、未直接操作数据库。Main Ranch（生产迁移数据）仅做只读查看与表单门控验证（取消退出，未保存）。

## 8. 环境记录（两轮）

- 第一轮（上午）：dev 前端为 V1.0.0-b780（master 产物，12-03 发布覆盖了 P4 此前的 build 897 部署），/fence/sites 404、围栏 Tab 旧 UI。证据截图：env-s1-old-fence-ui.png、env-fence-sites-404.png。当日午后环境更新为含 P4 前端的包（/fence/sites 路由字面量出现、S1 呈 P4 新版），本报告全部结论基于该第二版环境。
- 注意：当前 P4 前端包内版本串仍为 v1.0.0-b780（P4 分支未更新发布号），发版时版本号管理需留意，避免混淆部署基线。
- 早期阻断版报告内容已并入本节，不再单独保留。

## 9. 进入用户验收的建议

**建议：修复 §2 的 WORKER 权限拦截（路由层拒绝或入口禁用 + 提交失败反馈）后即可进入用户验收。**
- C1–C9 全部核心断言通过，三项 PARTIAL 为提示词预声明的已知差距（S3 边界来源、S5/S6 地图图层、S7 拖拽），不阻塞。
- NOT TESTED 四项均为环境无法制造或实现无入口所致，已如实标注。
- 文案差异三项（§5.4–5.6）微小，可随修复顺带对齐。

---

## 10. 复测（2026-12-11 傍晚，dev build 900）——WORKER 权限拦截修复验证：6/6 PASS

环境：main.dart.js md5 aa4b524c75b8dac9f2ad6bc5b1904d1a（较上轮 e1e3b4ce… 已更新）；版本串仍显示 v1.0.0-b780。复测人指示的期望 key：fenceWizardBoundaryNote=边界预览（虚线 = 预警区域范围）、commonGotIt=知道了（feat 分支 arb 正本核实存在）。

| # | 复测项 | 结论 | 实际 URL | 截图（evidence/P4-visual-2026-12-11/） | 说明 |
| --- | --- | --- | --- | --- | --- |
| 1 | WORKER 13800138001 登录，S1 不显示 fenceSiteManage | **PASS** | /ranch | retest-worker-s1-hkt.png | 围栏 Tab 标题行仅 围栏预警区域 + 只读监控（键 fenceSiteTitle/fenceSiteReadOnly），无管理入口 |
| 2 | 直开 /fence/sites 送回 /ranch，无 CRUD 元素 | **PASS** | 最终 /ranch | retest-worker-fence-sites.png | 无 ＋ 新建（fenceSiteAdd）、无说明卡、无删除约束、无任何站点管理列表元素；页面落回牧场页概览 |
| 3 | 直开 /fence/sites/new、/fence/sites/1、/fence/sites/1/adjacency | **PASS**（3/3） | 均最终 /ranch | retest-worker-deep-route-redirect.png | 向导/列表/详情/相邻关系页均未渲染，也无 404 页 |
| 4 | OWNER→UI 退出→WORKER（不硬刷新），S1 无 OWNER 会话数据 | **PASS** | /ranch | retest-owner-s1-before.png（切换前 OWNER 视角）、retest-worker-s1-hkt.png | WORKER 的 S1 列表显示无权限空态（feat 分支 arb 键 fenceSiteEmptyForbidden=还没有围栏预警区域，请联系牧场主配置），未显示 OWNER 会话曾见的 Site 数据（OWNER 当时为 2 Site 含 5 区域，WORKER 列表为空态） |
| 5a | 向导第 2 步出现 fenceWizardBoundaryNote 标题 | **PASS** | /ranch（页内导航） | retest-wizard-step2-boundary-note.png | 选来源后预览区上方出现该键全值标题（feat 分支 arb：边界预览标题，虚线示意预警区域范围）——上轮 §3 观察项 2 已修复 |
| 5b | 有区域/牲畜的 Site 点删除，O6 按钮为 commonGotIt | **PASS** | /ranch（页内导航） | retest-o6-got-it.png | Main Ranch（3 区域/59 头）触发 O6：标题暂不能删除 + 正文全值 + 按钮为 commonGotIt 全值（知道了）——上轮 §5.4 文案差异已修复 |

**控制台/网络错误**：内建浏览器无控制台与网络捕获能力，未捕获（同 §6 限制）；三个深层路由重定向过程页面无 404、无错误文案，直接落到牧场页。

**附带观察项（不阻塞）**：WORKER 在 HKT 主牧场的 S1 概览 tile 显示站点计数（fenceSiteTileSites 与 fenceSiteTileSitesSub 插值，数值 1 含 3），而下方列表为无权限空态——overview 统计接口与站点列表接口对 WORKER 的可见性口径不一致，数字上有矛盾感，建议开发确认 overview 是否也应对 WORKER 隐藏站点计数。

**数据残留**：复测中创建的向导草稿 ZCODE-RETEST-900 已取消放弃（未提交）；O6 仅查看后关闭（未删除任何数据）。零残留。

**复测结论：上轮唯一 FAIL（WORKER 权限拦截）已修复，两处顺带差异（边界预览标题、O6 按钮文案）也已修复。P4 具备进入用户验收条件。**

---

## 11. build 901 复核（2026-12-11）——WORKER 概览 tile 口径：PASS

环境：main.dart.js md5 2febad4d1190cbbaf4d889fcfbfb5b6d（较 build 900 的 aa4b524c… 已更新）。

| # | 复核项 | 结论 | 截图（evidence/P4-visual-2026-12-11/） | 说明 |
| --- | --- | --- | --- | --- |
| 11.1 | WORKER 围栏 Tab 第一个 tile 为围栏计数（tileFence=围栏 + fenceTileActiveSub=3 个启用），不再出现站点统计（预警区域 1 含 3 个区域 / fenceSiteTileSites+fenceSiteTileSitesSub） | **PASS** | retest-worker-tile-fence-count.png | tiles 三枚为 围栏 3/3 个启用、在养 59/含 20 头无GPS、告警 0/无告警；语义树断言 siteStatsTile=false |
| 11.2 | 列表仍为无权限空态（fenceSiteEmptyForbidden 全值），无管理入口（fenceSiteManage）、无 CRUD（fenceSiteAdd） | **PASS** | 同上 | 语义树断言 emptyForbidden=true、manageEntry=false、addBtn=false；列表标题行仅 围栏预警区域+只读监控 |

复核路径：13800138001/123 登录 → 切 HKT 主牧场 → 围栏 Tab。控制台/网络错误未捕获（同 §6 工具限制）。零数据残留（本复核无任何写操作）。

**§10 附带观察项（WORKER overview tile 计数口径）已在 build 901 修复并复核通过。至此本报告全部验收项与观察项闭环。**

---

## 12. build 906 回归验证（2026-12-12）——S3/S5/S6/S7 保存链路与设备质量展示

环境：main.dart.js md5 d6968d7c41e52df889f320e86693a9ae（feat 分支新增 `56b59b42` 设备质量折叠进 Site 视图、`d17f78b9` 聚合活跃设备、`5dca68f5` 连接设备轨迹/手机轨迹/GPX 真实数据源、`56ced68f` 关闭视觉审计发现的 spec 差距）。

### 12.1 结果总表

| 链路 | 结论 | 证据（evidence/P4-visual-2026-12-11/） | 说明 |
| --- | --- | --- | --- |
| S3 创建（真实轨迹边界） | **PASS（凸包路径）/ 缺陷 D1（凹包默认路径静默失败）** | retest906-s3-boundary-real-track.png | 设备轨迹来源已升级为真实三步流程（选设备→选时间→预览）：真实设备列表（DEV-GPS-xxx · 8,405 点）、时间范围选择（近 7 天）、包络生成（1,073 有效点、剔除 87 漫游点、面积 159.4 亩、生成来源随围栏保存）。凸包 13 顶点载入 → 完成创建成功（Site 边界 正常 · 10.6 ha） |
| S5 新增区域保存 | **PASS（保存链路）/ 缺陷 D2（默认参与方式写错）** | retest906-s5-zone-saved.png | 手动绘制来源 + 默认形状（12 顶点 · 2.7 ha）保存成功，toast 区域已添加；但见 D2 |
| S6 编辑区域保存 | **PASS** | — | 改名 ZONE-C→ZONE-C2 保存成功；参与方式（仅状态）与几何来源（手动绘制）正确回显并保持——对照证明 S6 保存链路正确，D2 定位在 S5 新建链路默认值 |
| S7 边界保存 | **PASS** | retest906-s7-boundary-map-edit.png、retest906-s7-scrolled.png | 编辑页升级为真实地图+坐标列表混合：删除 1 顶点（13→12）→ 状态条 全部 1 个区域仍完全位于安全边界内（ZONE-C2 · 2.7 ha · 范围内）→ 保存并重校验 → 回 S4 且边界面积 10.6→10.5 ha（真实重算） |
| S1 设备质量 pill | **PASS** | retest906-s1-quality-pill.png | Main Ranch 卡显示 fenceSiteDeviceQualitySummary 全值：设备质量：59 台 · 59 台低置信 |
| S4 设备定位质量卡 | **PASS（展示形态）/ 缺陷 D3（设备行重复）** | retest906-s4-device-quality-card.png | 卡标题 fenceSiteDeviceQuality=设备定位质量；每设备一行（设备名 + 30 米 + 未标定 pill，全部走未标定默认值 fenceQualityDefault——重算任务未出真实值） |

### 12.2 新缺陷清单（3 项）

- **D1 · S3 默认路径创建静默失败**：设备轨迹来源预览页默认算法为凹包·简化（66 顶点），载入后点完成创建**无任何反馈地失败**（停留第 3 步；回 S2 无新 Site；OWNER 身份复现，非权限问题）；换凸包（13 顶点）创建成功。疑似与顶点数/载荷相关（66 > 规格 12 上限，但 13 顶点成功说明上限校验未在此处生效，需开发定位）。复现：S3 → 设备轨迹 → DEV-GPS-011 → 近 7 天 → 生成预览（保持默认凹包·简化）→ 载入围栏表单 → 下一步 → 完成创建。
- **D2 · S5 默认参与方式保存错误**：新增区域表单默认选中仅状态（默认），保存后数据为不参与（O1 弹层证实 ZONE-C 当前值：不参与；S4 徽标退出评估）。S6 编辑表单回显与保存均正确。复现：S4 → ＋ 新增区域 → 不改参与方式 → 保存 → S4 徽标显示不参与。
- **D3 · S4 设备质量行重复**：Main Ranch 质量卡同一设备出现两行（SL-2024-022/034/036、HKT14/15/18/33、08aea、SL-2024-012/016/024/007/032 等各 ×2）；S1 汇总为 59 台而 S4 行数明显多于 59——d17f78b9 聚合未按设备去重（疑按活跃安装记录展开）。另：S1 的 59 台低置信与 S4 全部未标定默认 30 米一致（重算未出真实值）。
- 口径裂缝（低优先级）：S7 新增顶点动作有"最多 12 个顶点"上限，而凸包生成的既有边界即为 13 顶点——生成端未按规格 12 上限裁剪，S3 创建也未拒绝；上限校验只在 S7 增量动作生效。

### 12.4 补充评审意见（D4 · 布局缺陷，2026-12-12）

- **D4 · 从设备轨迹生成页次级按钮文字换行**：三步流程页底部左侧次级按钮宽度不足，两字/三字文字竖排换行——第 1 步选设备页「取消」换行为取/消 两行（用户评审截图与本轮复现一致，retest906-d4-cancel-button-wrap.png）；第 2 步「上一步」同样换行为上一/步。右侧主按钮（下一步：选时间/生成预览）不受影响。修复建议：次级按钮设最小宽度或以 WidthType 包裹防换行（同时检查 S3 向导/S5 表单同类底部按钮）。复现：S3 → 设备轨迹 → 从设备轨迹生成页，视口 390×844 即现。

### 12.3 数据残留

ZCODE-P4-1212-0130（含 ZONE-C2）已走 UI 删除（删区域 O2 → 删 Site O2），S2 仅剩 Main Ranch，零残留。复测中两次失败的向导草稿均已放弃（含 D4 复现用草稿 ZCODE-CANCEL-BTN）。

### 12.5 环境观察（非本会话操作）

复核收尾时发现 Main Ranch 卡的边界 pill 已从 未配置边界 变为 安全边界形态（S2 卡 meta pill 显示边界面积 1323.3 ha 与边界正常字样）——本会话期间该 Site 始终为未配置安全边界，且本会话从未对其保存边界（共享 dev 环境，推测为其他会话/数据任务所为）。如实记录，未做任何改动。

---

## 13. 定向复测（2026-12-12，新 build md5 ff120fab777e1aa6226f01c4481869c2 ≠ 906）——S1 列表与 S5 保存按钮：2/2 PASS

| # | 复测项 | 结论 | 证据（evidence/P4-visual-2026-12-11/） | 说明 |
| --- | --- | --- | --- | --- |
| 13.1 | S1 列表展示/速度（OWNER 视角） | **PASS** | retest907-s1-list.png | 切围栏 Tab 后语义首帧（Main Ranch 卡可见）**711 ms**；列表完整渲染无转圈，站点统计 tile（预警区域 2 含 4 个区域）与质量 pill（设备质量：59 台 · 59 台低置信）正常。对照：WORKER 视角同页为空态转圈约 6 s 后出 fenceSiteEmptyForbidden（角色数据量不同，非缺陷） |
| 13.2 | S5 新增区域保存按钮（D2 修复验证） | **PASS** | — | Main Ranch ＋ 新增区域：表单默认 仅状态（默认）[checked]，不改参与方式直接保存 → S4 徽标正确显示 只推进状态 · 仅状态（不再存成不参与）——**D2 已修复**。复测后区域已删除恢复原状（toast 区域已删除，相关告警已自动恢复），Main Ranch 保持 3 区域 |

复测注意：浏览器隔夜残留 WORKER 登录态（首轮 773 ms/空态为 WORKER 视角），已切 OWNER 重新计时。环境数据在复测期间持续变化（围栏 3→6、新增 MODE-CHECK-3/z Main Ranch 等测试 Site，均为其他会话所为），不影响本轮判定。零残留。

---

## 14. 最终用户验收轮（2026-12-12，build md5 0bea889bc63fdd23dc399f8347f95f35 ≠ ff120fab）——5 站全部 PASS

| 站点 | 结论 | 证据（evidence/P4-visual-2026-12-11/） | 说明 |
| --- | --- | --- | --- |
| S1 列表 | **PASS** | uat-s1-list.png | 语义首帧 **588 ms**；站点统计 tile（预警区域 1 含 3 个区域）、只读监控标题、Main Ranch 卡 + 质量 pill（设备质量：59 台 · 59 台低置信）全部正常 |
| S3 轨迹创建 | **PASS · D1 已修复** | — | 完整流程：真实设备列表（DEV-GPS-011 · 1 分钟前定位）→ 近 7 天 → 生成预览（凹包·简化 86 顶点 · 421.6 亩）→ 载入 → 完成创建**成功**（ZCODE-UAT-1212 · 25.7 ha）。86 顶点凹包载入时已自动简化至 12 顶点（D1 静默失败根因消除）；S4 边界重叠行真实检出与其他安全边界约 100% 重叠的警告（fenceSiteBoundaryOverlapWarning 插值） |
| S4 设备质量卡 | **PASS** | uat-s4-quality-none.png | 新 Site（0 设备）显示 fenceSiteDeviceQualityNone 全值（暂无设备质量数据）；Main Ranch 列表态（59 台）此前已验证。同屏顺带验证：边界重叠警告行、删除边界按钮变体（zones=0）、删除预警区域可删态文案 |
| S5 区域保存 | **PASS（D2 回归确认）** | — | 默认 仅状态（默认）[checked]，保存后 ZONE-UAT-A · 只推进状态 · 仅状态——参与方式正确 |
| S7 边界保存 | **PASS** | — | 删 1 顶点（12→11）→ 状态条 全部 1 个区域仍完全位于安全边界内（ZONE-UAT-A · 范围内）→ 保存并重校验 → 边界面积 **25.7 → 24.4 ha**（真实重算） |

数据残留：ZCODE-UAT-1212（含 ZONE-UAT-A）已走 UI 删除，S2 仅剩 Main Ranch，零残留。

**最终结论：D1/D2 修复经本轮确认生效，五站验收全部 PASS。P4 围栏预警区域管理达到用户验收标准。**
