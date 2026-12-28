# 2026-12-14 Web 回归报告（v1.0.1-b918 已关议题）

- 环境：test 公网入口 https://livestock.hkttech.cn ，前端构建 v1.0.1-b918。
- 执行日：2026-12-14；结论：**92 条验证记录（90 个议题）：PASS 56 / FAIL 9 / 未纳入 27**；9 条 FAIL 全部经独立换人复核维持；另 #86 初判 FAIL 经独立复核未复现、改判 PASS。92 条工单回帖全部发布成功。
- 本文由各批次执行材料汇总而成，与 docs/testing/2026-12-14-v1.0.1-b918-release-and-closed-issues-audit.md 互为对照。

## ① 回归范围与环境

- **被测对象**：v1.0.1-b918 已关议题的 Web 端回归，共 90 个议题、92 条验证记录（#55、#100 各含两条口径，详见 ⑥）。
- **账号角色**：owner（牧场主）、worker（牧工）、b2b（企业端管理员）、platform（平台管理员）四类种子账号；凭据以 docs/reference/deployment.md 为准，本文不写账号密码与密钥值。
- **方法**：无头 Chrome（Playwright，390/375 移动视口）UI 实测为主，配合登录态同源 fetch、curl 接口对照与源码正本比对；争议项安排换人独立复核；以截图+网络日志+DOM/语义树断言取证。
- **数据纪律**：默认全程只读；议题明确要求写操作的项（新建/删除预警区域、网关标记、新增设备配置规则、疫病处置登记、API Key 创建/禁用/删除、GPX 解析等）按单据执行，测后清理或注明保留；不混淆真实来源数据。
- **证据存档**：截图统一存 docs/testing/evidence/web-regression-2026-12-14/（808 个文件，本文引用的截图均已核对该目录下存在）；自动化脚本为执行会话 /tmp/web-regression/ 临时产物，不随仓库保留。
- **部署构建说明**：#59 独立复核抓取线上 main.dart.js md5=01b5518b209ace12cd06538859b1b3f1，且发现部署版行为与所有已提交 commit 均对不上（详见 #59 复核结论），属本次回归的取证缺口。

## ② 汇总表

| 判定 | 记录数 | 议题号 |
| --- | --- | --- |
| PASS | 56 | ③ 清单 |
| FAIL | 9 | #6 #34 #59 #70 #101 #113 #115 #116 #117（全部独立复核维持） |
| 未纳入 | 27 | 26 条批次失败项 + #55 占位条目（⑤ 清单） |
| 合计 | 92 条 / 90 个议题 | #55、#100 各拆两条记录 |

已执行 65 条记录中通过 56 条（约 86%）。FAIL 集中在两类：界面重构后入口不可达/修复面成死代码（#6 #34 #59）、验收面依赖项缺失或文案/视觉收口未挂载（#70 #101 #113 #115 #116 #117）。

## ③ PASS 清单（#iid + 一句证据）

- **#5**：三账号 UI 实测+接口对照，平台租户卡 HKT-Ranch 牧场 3 · 用户 5 · 设备 460 非 0，b2b 运营概览 设备总数 5 / 设备在线率 60% 实算非恒 0，owner 设备页 总数 460 在线 2 离线 18（iid5-02-platform-tenants.png、iid5-03-b2b-overview.png、iid5b-03-b2b-farms.png、iid5b-04-owner-devices.png）；5 vs 460 的口径差按议题口径不判 FAIL。
- **#23**：木子2 详情运动信息卡非空（当前速度 0.2 公里/小时、今日行程 3.6 公里），告警中心 4 条围栏行全部归因 v077验证围栏1、无一次出界扇出，界面无 关联/绑定/加入/归属围栏 类编辑入口（iid23-01-muzi2-detail.png、iid23-02-alert-rows.png）。
- **#26**：实时信号挂起/放行/中断三场景下围栏列表均由总览兜底即时齐全（3 条+多边形），降级横幅「正在连接实时信号…」→「实时信号同步中断，正在自动恢复」+「立即重试」按状态机出现、解除后 5 秒内恢复（iid26-02-hang-fallback-list.png、iid26b-01-connecting-banner.png、iid26-05-stale-banner.png）；iOS 真机专属项不在 Web 回归范围。
- **#27**：已绑定 EUI 预检后确认步出现警示瓦片「该设备已存在，重复提交只会更新绑定，不会重复创建设备。」及已安装牲畜警示（模板 tbWizardInstalledLivestockWarning），未绑定设备显示「可开通采集」属条件化正确（iid66-07-preflight-bound-eui-tile.png、iid66-04-preflight-device-exists.png）。
- **#28**：围栏验证入口带「进行中」徽标可达，会话大卡阶段条/10 轮受控/迷你指标与接口一致，历史会话详情与「报告」页签（「样本不足」结论、8 项指标、事件配对表）齐全，「导出 CSV」实际下载 fence-validation-15.csv（2213B）表头完整；通过/未通过 两态因环境无已完成会话未实拍（iid28-01-session-list.png、iid28f-01-report-tab.png）。
- **#29**：30 天窗可信/原始切换双向复现：可信 578/592 点、14.22 km，原始 592/592、27288.81 km（漂移点虚增约 1900 倍），切回精确复现 14.22 km，同源剔除 14 个不可信点与前置漂移样本数一致；24h 干净窗无切换 Chip 属设计（trajectory_sheet.dart:176）（i29-30d-trusted.png、i29-30d-raw.png、i29-30d-trusted-again.png）。
- **#30**：555 四处时间渲染与 API 原始值逐点吻合（newest recordedAt=2026-12-14T04:47:58Z ↔ 本地 12:47:58），无裸 UTC 串、无 8 小时错位；数据时间与刷新时刻文案解耦（dataUpdatedAt / dataRefreshedAt）；如实注记：轨迹抽屉末端采样较最新 GPS 点滞后约 7h 为服务端抽稀窗口数据侧现象（iid30-detail-bottom.png、iid30-trajectory-tall.png、iid30-device-detail-tall.png）。
- **#33**：搜索 安格斯/555 后返回我的再重进，搜索框空、恢复全量 8 条（API total 对照一致），跨牧场 Pampas Steppe 关键词不带入（i33-list-full-1st.png、i33-list-full-reentry.png、i33d-pampas-list.png）。
- **#35**：经三步向导真实新建空白预警区域 回归-35-2026-12-14，站点卡计数连续 3 轮刷新稳定为 牲畜 0（真实空栏语义），既有三区域读数跨会话稳定；按议题保留站点未删除（i35-site-list-after-create.png、i35-stability-round1.png）。
- **#36**：「谁最需要关注」排行弹层为空态提示 aiNotReady（0 行），无围栏/设备行、无围栏 null 错配；同一时刻工作台设备过滤 已显示 2/2 生效（alert_workbench_view.dart:835），按议题空态分支判定（i36-ranking-modal.png）。
- **#37**：375x667 视口下牲畜详情弹层顶部占屏比 0.91（0.82±0.12 内），滚动到底「查看轨迹」「地图定位」、关联告警(1) 全可见，右上角关闭可收起；告警行点击实际打开告警详情页，按议题许可回退从地图标记开同一弹层（iid37-04-sheet-top.png、iid37-05-sheet-bottom.png、iid37-06-after-close.png）。
- **#45**：平台管理员在 /admin/api-auth 实测创建/禁用/启用/删除全流程：无租户创建被拦截（提示「请选择该 Key 归属的租户」，api_auth_page.dart:360），禁用/启用落库且每步有提示（PUT /api/v1/admin/api-keys/{keyId}/status 200，toast「已更新 Key 状态」），REVOKED 行无按钮仅提示；自建 4 把测试 Key 清理后列表恢复原状（iid45e-snackbar-1s.png、iid45-disable-toast-1s.png、iid46-api-auth-page.png）。
- **#46**：对生效中 Key 点禁用必弹二次确认框（标题「禁用这个 API Key？」），取消无任何状态变更请求；快速双击确认仅产生一次 PUT 200（在途锁生效），随后启用恢复；REVOKED 行无禁用/启用按钮（iid46-disable-confirm-dialog.png、iid46-after-cancel.png、iid46-after-confirm-disabled.png、iid46-restored-active.png）。
- **#47**：登录页输入邮箱前缀无 +86 且图标切换邮件形，输入手机号出现 +86 ▾，清空后保持（login_page.dart:85）；nuance 如实记录：冷加载初始空态不显示 +86，首次交互后按设计显示（iid47-email.png、iid47-phone.png、iid47-empty-initial.png）。
- **#48**：b2b 账号落 /b2b/admin，运营概览 KPI 渲染正常，点设备 跳转 /devices 页面渲染完成，对照 合同 跳转正常，无点击无响应复现（iid48-1-b2b-dashboard.png、iid48-2-contract-control.png、iid48-3-devices-page.png）。
- **#49**：设备配置管理新增规则全流程走通：TB 配置下拉选中后手动输入配置名自动带出（device_profile_rule_form_sheet.dart:260 回写），保存后统计由 2 条规则变 3 条（+1），列表出现新规则；原单指定配置在下拉中带 已添加 标签且禁用属数据事实，改用可用配置验证（iid49d-name-autofilled.png、iid49d-after-save.png）。
- **#50**：三种标识+错误密码各提交一次均 401，页面 inline 红字与后端 auth.invalidIdentifierOrPassword 文案「账号/手机号/邮箱或密码错误」逐字一致（messages_zh.properties:326），无红底 SnackBar、无异常串；前端三套兜底文案键 errorLoginCheckPhone/Email/Account 实际值为「登录失败，请检查手机号和密码」，实现明确优先显示后端原因（login_page.dart:91、login_page.dart:161）（iid50-phone.png、iid50-email.png、iid50-diag.png）。
- **#51**：登录走 https 同源 POST 200，全程 0 个 http:// 明文请求、无 mixed-content 告警、证书受信（payload 含 identifier/password 字段，值不在本文复述）；可选加固复验：11 次错误密码均 401 未触发限流，冷却 70 秒后正常登录——限流在 test 公网入口未生效，与审计文档一致，如实记录为环境差异，不构成本单 FAIL 口径（i51-rate-limit.png、i51-recovered-login.png）。
- **#52**：开通设备向导预检已绑定设备后，警告以模板 tbWizardInstalledLivestockWarning（「该设备已安装在牲畜 {livestockId}；更换目标前请先解绑。」）渲染为可读编号 555 而非裸 id 48（DOM 断言 HAS_555=true / HAS_RAW_ID_48=false），只读未提交（iid52-1-wizard-open.png、iid52-3-warning.png）。
- **#54**：围栏状态卡、概览统计、数据面接口三处同刻一致（3 个围栏在养 8 含 3 头无GPS；/fences、/signals/map、/ranch-overview 同刻取数吻合），三个消费方同走 FenceLivestockCounter（FenceApplicationService.java:53、RanchOverviewApplicationService.java:69、SignalQueryService.java:65）；基线 22=3 已随牲畜移动漂移为 22=2 属数据漂移非回归；观察项如实记录：区域持久化列计数 22=0 与实时计数差 2（SiteApplicationService.java:233 直读实体列），当前不展示在围栏页签区域卡、无用户可见错配（i54-fence-tab-1st.png、i54b-overview-1st.png）。
- **#55**：轨迹围栏全链实测：以 555 近 7 天 548 有效点生成 7 顶点围栏（POST /api/v1/farms/{farmId}/sites 201）→ 轨迹抽屉显示该围栏 → 删区域+删站点（DELETE /api/v1/farms/{farmId}/fences/{fenceId}、/api/v1/farms/{farmId}/sites/{siteId} 均 200）→ 重开抽屉多边形与名称即时消失，API 与围栏页签复核无残留（fenceController 缓存同步 + trajectory_sheet.dart:199 抽屉打开刷新）（iid55B-created.png、iid55C-drawer-before.png、iid55C-zone-del-dialog.png、iid55C-drawer-after.png、iid55C-fence-tab-after.png）。
- **#57**：概览无越栏 chip 也无越栏区块（仅 count>0 渲染，ranch_page.dart:837），summary API（GET /api/v1/farms/{farmId}/alerts/summary）active.total=6、FENCE_BREACH=0，活跃围栏事件 2 条均为接近围栏/刚离开围栏 phase 文案（fence_phase_style.dart:16），告警中心 KPI 立即处置 0 / 现场巡检 6 与口径一致——看着越栏却无告警 的表象未复现（iid57-1-overview.png、iid57-2-alert-center-active.png）。
- **#58**：围栏卡面积 3.9/4.4/12.7 公顷与接口（3.93/4.37/12.69）一致（±0.1 ha），无 0.0 公顷，地图三多边形渲染正常（iid58-01-fence-tab.png、iid58-02-fence-tab-scrolled.png）。
- **#60**：跨牧场围栏探测（GET /api/v1/farms/{farmId}/fences/{fenceId}，实测 fenceId=42/999999）：两响应均 404 RESOURCE_NOT_FOUND 且 code/结构完全一致（存在性 oracle 关闭），本牧场围栏 27 正常 200 返回，前后列表无变化；环境限制如实说明：b2b 账号 3 个牧场 tenantId 同为 1，租户级隔离未能在本轮直接构造，写端点由后端跨租户集成测试覆盖（iid60-01-owner-hkt-ranch.png、iid60-03-owner-after-probes.png）。
- **#61**：实时长连接异常面：无 ticket 直连 400 VALIDATION_ERROR（「缺少必填参数: {0}」模板，非 500）；限内连接 200 各收首帧，超限 429 RATE_LIMIT_EXCEEDED（signal.stream.connectionLimit，边界与每用户每牧场 5 条一致）；cursor=0 带 SSE Accept 409（GlobalExceptionHandler.java:96、GlobalExceptionHandler.java:114）；全程零 500、零业务数据变化。
- **#62**：worker UI 无牧场档案/成员/变更牧场主/工人管理入口；空 payload 写端点组全部 403 AUTH_FORBIDDEN（「无权管理该牧场」「权限不足」「无权查看该牧场成员」、PUT /api/v1/farms/{farmId}/workers/{workerId}/reset-password 等），无数据变化；owner 对照 PUT（空名）200 且数据未变；worker GET /api/v1/farms/{farmId}/members 被更严门禁拒绝（非该牧场成员），无手机号泄露（iid62-worker-mine.png、iid62-platform-tiles-status.png）。
- **#63**：四场景注入实测：超时红条「连接服务器超时，请检查网络，或关闭 VPN、代理后重试」、离线「网络连接不可用，请检查网络设置」、错误密码业务提示照常上屏、错误态+「重试」可读中文，全部无 TimeoutException/SocketException 类名裸串（iid63-01-timeout-banner.png、iid63-02-offline-banner.png、iid63-03-wrong-password.png、iid63b-02-final-state.png）。
- **#66**：已绑定设备预检出现专用警示瓦片 tbWizardDeviceExists 与安装牲畜提示（同 #27/#52），未绑定设备显示「可开通采集」条件化正确；非法 EUI 得本地化校验文案（EUI 必须是 16 位十六进制字符）无裸异常；设备总数前后一致 460→460（iid66-07-preflight-bound-eui-tile.png、iid66-04-preflight-device-exists.png、iid66-05-devices-after.png）。
- **#71**：「最近24小时」档请求窗口恰好 24 小时，牲畜端点 0 条时按代码兜底走设备端点（同窗 curl 实证 140 点），UI 渲染完整轨迹（轨迹点数 100/100、2.27km）；时间轴本地时区无 8 小时偏移；「自定义日期」按所选两日 00:00–23:59:59.999 精确取窗、未拉长到 now（iid71-2-trajectory-24h.png、iid71-4-custom.png）。
- **#74**：接口全量分页 total=115 全部 livestockId=38 零串牛；UI 详情 6 条证据全为木子2 围栏告警；「牛详情」按钮存在且点击后打开牲畜详情（含运动信息卡）（iid74-01-alert-center.png、iid74-02-alert-detail.png、iid74-03-cattle-detail-after-jump.png）。
- **#76**：地图弹层名称后状态位=「正常」(绿)、健康状态卡 正常/DEVICE_OFFLINE，列表行状态 chip=「健康」，两处均无 在栏/栏外 状态位，与不采纳裁决一致；健康/正常 文案差异如实注明（iid76-01-marker-detail-sheet.png、iid76-03-list-rows-scrolled.png）。
- **#77**：底部导航角标=未读口径 3，活跃列表=6（差值 3 为已读未关单条目），重进后角标即时等于最新未读、无陈旧值滞后；牧场 sheet 告警页签角标 2 与主导航 3 分属两种口径，均如实记录未作判定依据（iid77-1-badge-before.png、iid77-3-back-to-ranch.png、iid77-4-after-reenter.png）。
- **#79**：deployment-info 拦截下「云端托管版」隐藏、console 恰 3 次重试后静默，登录 15 秒内不受阻；解除拦截后应用内退出登录回登录页，标识约 0 秒自动回归（iid79c-01-login-no-badge.png、iid79c-02-badge-selfhealed.png）。
- **#80**：应用内切英文后错误前缀=commonLoadFailedWith（Load failed: Network unavailable...），中文=加载失败: 网络连接不可用，请检查网络设置，两环境均无异常类名裸串；残留如实记录：b2b 牧场列表错误态未能只读制造、仅浏览器 locale=en 时平台租户列表错误前缀仍中文（tenant_list_page.dart:31 经 L10n.instance 未随 setLocale 更新）、租户列表「重试」按钮硬编码中文（tenant_list_page.dart:36）（iid80-10-platform-en-toggle-error.png、iid80-04-platform-zh-error.png）。
- **#81**：https 登录正常（POST /api/v1/auth/login 200 且返回 accessToken，无 CORS 403）；内网 http 明文端口 18080/19080 均 308 跳 https（18443/19443 TLS 入口可达）——明文承载已消除（iid81-1-login-page.png、iid81-2-after-login.png）。
- **#82**：两次网关标记闭环：POST /api/v1/farms/{farmId}/gateways/{gatewayId}/position 200、提示「网关位置已登记」、行态 去标记→已登记（按钮变「重新标记」）、计数 13→12 / 4→5，page.reload 后不回退；服务端 GET /api/v1/farms/{farmId}/gateways 复核 registered=true 且坐标一致（8ee66915 修复实证）（iid82b-1-list-before.png、iid82b-3-snackbar.png、iid82b-4-row-after.png、iid82b-5-after-reload.png）。
- **#83**：设备管理搜索提示=「搜索设备编号或 EUI」（devicesSearchHint）；不存在词返回「未找到匹配的设备」空态；真实设备编号命中 1 条；性别词返回空态符合 不提供性别检索、属预期非缺陷 裁决（iid83-03-search-notexist.png、iid83-06-search-sex.png、iid83-10-farm1-realcode-hit.png）。
- **#84**：搜索 0095690a00008a5f 后返回我的再重进：设备概览恢复 总数 460 在线 2 离线 18、搜索框空、无「查看全部」横幅与搜索结果残留（API total 对照一致）（i84-devices-searched.png、i84-devices-full-reentry.png、i84-devices-full-1st.png）。
- **#85**：木子2 详情进入疫病防控工作台（路由 /twin/epidemic?sourceLivestockId=38），点「继续追踪」返回服务端判重具体原因（已有进行中的同名任务），非笼统「登记失败，请重试」；本步未新增写入（后端判重拦截）（i85-list-muzi2.png、i85-workbench.png、i85-toast.png）。
- **#86**：初判 FAIL 经独立复核未复现、改判 PASS：四种浏览器配置下链路图节点点击均导航到牲畜详情（详情页全套 API 200），初审 URL 不变 属误判依据（SPA 导航不回写地址栏但页面已渲染，初审自己的截图也全是详情页）；部署版反解确认含 master 修复 3f641b3c，本地 widget 测试 2/2 通过；遗留建议（为图节点补充语义化点击）仍然有效（iid86-1-network-tab.png、iid86-recheck-a-04-after-click-contact.png）。
- **#88**：品种词检索 安格斯=2/西门塔尔=2/利木赞=1/安格=2，UI 与 API total 逐一相等、清空恢复 8 条，修复前 中文品种名检索恒 0 未复现；ANGUS=1 与议题预期 2 之差为议题笔误（2 号按名称命中、ANGUS 按品种代码仅 1 条），如实注记（i88-search-anqls.png、i88-search-xmet.png、i88-search-ANGUS.png）。
- **#89**：不存在词显示 搜索结果 0 条 +「查看全部」+「未找到匹配的牲畜」空态，全页无「暂无设备」误用；点「查看全部」后清空搜索恢复全量 8 条（iid89-03-search-empty.png、iid89-04-restored-full-list.png）。
- **#94**：疫病防控工作台头部疑似源头正确，全部 时间窗下点「继续追踪」成功登记（toast 含任务名与到期时间），未出现「登记失败，请重试」（epidemicDispositionRegisterFailed 未触发）；本步按议题为验收必需写入并已声明副作用（i94-workbench.png、i94i-workbench-all-tall.png、i94g-toast.png）。
- **#95**：边界编辑器工具行单行、保存按钮独立成行完整可见（草稿改动后仍可见，aria-disabled 随校验态变化），UI 实测与活代码 boundary_editor_page.dart 一致；注记：材料引用的 fence_edit_toolbar.dart 属未挂载路由的 legacy 页面（全库 0 import），线上可达编辑器为 boundary_editor_page.dart（issue95-03-boundary-editor.png、issue95-06-editor-bottom.png、issue95-07-draft-add.png）。
- **#96**：b2b 牧场列表 3 个牧场逐一点击全部渲染详情（牧工/牲畜/设备/围栏计数、离线瓦片 16 个包已就绪），5 类 XHR 全 200×3（non2xx=0）；/b2b/admin/farms/999 显示「暂无数据」友好空态无崩溃（issue96-01-farm-list.png、issue96-farm-HKT_Main_Ranch.png、issue96-09-farm-999.png）。
- **#97**：全页面「编辑边界」文本节点=0（围栏页签基线、进出编辑器、侧栏面板各态均 0），地图区无悬浮编辑 FAB，编辑路径唯一（围栏页签→管理→预警区域卡→「配置安全边界」）；MR !44 删除的入口仅存于未挂载的 legacy FencePage（issue97-01-fence-tab.png、issue97-08-baseline-fab.png）。
- **#98**：会话#15「报告」页签点「导出 CSV」触发浏览器下载 fence-validation-15.csv（2213B、43 非空行、表头 9 列），页面无导出失败提示；会话状态以中文 进行中/已中止 渲染（issue98-02-session-list.png、issue98-04-report-tab.png、issue98-05-after-export.png）。
- **#99**：点健康管理 全部›（语义节点为「查看全部健康告警」）有响应并跳告警中心（健康过滤预选生效，alerts_page.dart:54 asset=health→{livestock,herd}），修复代码 ranch_page.dart:1795 由纯文本改 InkWell；第二入口（查看健康告警记录，键 ranchCriticalAlertHistory）仅 critical>0 可达，当前无样本，目的地一致性为代码级核对而非实测，已如实注明（iid99-02-after-all-click.png）。
- **#100（自定义轨迹查询）**：当日无 未归提醒 类告警，按 steps 允许口径改走同一修复面：自定义日期两轮（12-11~12-13、12-01~12-05）均正确——档位 chip 显示具体区间（livestockTrajectoryRangeCustomDates）、轨迹点数与回放区间随窗口变化、移动距离不同于初始档（issue102-11-picker-1113.png、issue102-12-traj-1113.png、issue102-14-traj-0105.png）。
- **#100（今日已处理牛详情）**：已处理告警详情无死按钮（处理/标记已读/设备=0），仅保留「牛详情」与「轨迹」且点击「牛详情」正常跳转牲畜详情（体温、绑定设备渲染正常）；对照组活跃告警主按钮按状态可见（issue100-01-resolved-detail.png、issue100-02-livestock-detail.png、issue100-04-active-detail.png）。
- **#103**：切 Pampas Steppe 后我的页「时区」行=「自动（跟随牧场）」 · America/Argentina/Buenos_Aires，切回 HKT 后无上一牧场残留，两轮往返行值随 active 牧场即时更新（15cac2a1 响应式跟随实证）（iid103-2-pampas-mine.png、iid103-3-hkt-mine.png、iid103-4-final-hkt-mine.png）。
- **#105**：「今日已处理」详情→牛详情→浏览器后退回告警中心且分桶/卡片保持、列表未重置；再重进详情后退回列表非空白（SPA 页内状态导航，后退经浏览器 history 正常）（issue105-01-alert-center.png、issue105-02-resolved-bucket.png、issue105-03-after-back.png、issue105-04-after-back2.png）。
- **#106**：owner「我的」资料卡=当前登录账号（姓名/手机号/角色 OWNER/订阅 ACTIVE），登出回登录页；b2b 三个页面检索 owner 姓名与手机号 0 命中、无串号残留；种子数据 Rancher Zhang1/「企业版」与基线 Rancher Zhang/「高级版」为账号数据差异非身份渲染缺陷（issue106-01-owner-mine-profile.png、issue106-02-logout-confirm.png、issue106-03-b2b-landing.png）。
- **#107**：操作类型下拉穷举 23 项与预期集合逐项比对一致（missingFromUI/extraInUI 均空）；UI 过滤 AUTH_CONTEXT_SWITCHED 发出带 action 参数的请求 200、页 1 全部匹配、API 全量 total=102 allMatch；PILOT_LICENSE_GRANT 以同参数 API 直证 total=12（iid107-1-audit-page.png、iid107-2-options-open.png、iid107-3-filter-auth-context.png）。
- **#109**：合同信息页点「联系续签」新标签打开 hktlora.com（title=IoT Device & Sensor, Gateway Manufacturer | HKT LORA 与预期一致），原页面无报错（issue109-01-contract-page.png、issue109-02-new-tab.png、issue109-03-contract-after-click.png）。
- **#114**：区域表单两步 stepper + 四类富来源卡（「设备轨迹」/手机轨迹/「手动绘制」/「导入 GPX」，各含定位点数与抽稀标注）+ 必填未完成时保存 aria-disabled=true + 所属预警区域只读提示；站点向导三步、设备轨迹来源富流、放弃对话框零残留；偏差注记：无 牧场› 面包屑、无独立图例文字块、站点向导比议题引用多一步（issue114-14-zone-geo-step.png、issue114-05-step2-boundary.png、issue114-08-discard-dialog.png）。

## ④ FAIL 明细（现象 / 方法 / 证据 / 复核结论）

### #6 告警枚举码泄露 + 告警详情 发生时间/所在围栏 显示 "-"
- **现象（议题）**：枚举码 TEMPERATURE_ABNORMAL 泄露到中文界面；旧「告警详情」弹窗的「发生时间」「所在围栏」显示 "-"。
- **方法**：owner 实测告警中心与牧场页工作台详情；源码对照（全库 grep showAlertDetailSheet 调用点、hero 严重告警 chip 渲染条件）；因当前构建无 CRITICAL 与体温异常样本，按议题原步骤无法打开指定弹窗逐项断言。
- **证据**：可达的工作台详情面（iid6-1-alert-detail.png）无枚举码回显（正则断言 false，级别=「警告」、状态徽章 未读/低置信 均中文），发生时间以真实时间呈现、围栏名在标题行；而含「发生时间」「所在围栏」两行字段的旧告警详情弹窗（alert_detail_sheet.dart:400）唯一入口是牧场页 hero 严重告警 chip（渲染条件 critical>0，ranch_page.dart:982-988；isCalm 判据 ranch_page.dart:841-846），实测两牧场 critical=0、hero 显示「牧场一切平稳」，入口为空无法打开；告警中心 6/6 条活跃告警均为围栏与设备类、无体温异常样本（byGroup.health=0）， TemperatureAbormal 子项无样本既无法复现也无法证伪。
- **复核结论**：独立复核维持 FAIL（换人重跑同构建同数据形状，卡点复现）。定性：非字段级回归实证，而是界面重构后按议题原步骤无法完成验证的卡点（旧弹窗仅剩 hero critical chip 一个入口 + 无体温告警样本），按纪律报 FAIL；全程只读。

### #34 围栏卡活跃告警不可查看、牧工无入口
- **现象（议题）**：围栏卡活跃告警不可查看，牧工角色无告警入口。
- **方法**：owner 与 worker 双账号无头 Chrome 实测 + 源码对照（git show f833b71e、ranch_fence_tab.dart、site_cards.dart、alerts_api_repository.dart、后端 AlertWorkbenchController.java）。
- **证据**：部署版围栏页签已改版为只读站点监控行（区域行无 onTap，site_cards.dart:208-246），f833b71e 修复面（fence-alert-chip key ranch_fence_tab.dart:499、告警计数 InkWell ranch_fence_tab.dart:1114、「围栏告警」按钮 ranch_fence_tab.dart:1151）所在组件自 6d4044cb 改版删除唯一实例化后成死代码；HKT 有 2 起围栏活跃告警时页签上无任何可点告警计数或入口（可点节点仅 13 个，iid34-fence-list-deepscroll.png）；告警中心 fenceId 过滤参数仍在（alerts_api_repository.dart:23、AlertWorkbenchController.java:36）但 UI 无入口传参（setFilterFenceId 零调用方，probe 深链 ?fenceId=probe 透传 API 返回 Malformed parameter）。部分通过项：工作台行详情主按钮按资产类型一致（设备行=「设备」、牲畜行=「牛详情」），worker 围栏页签只读无管理入口（iid34-device-row-detail-real.png、iid34-worker-fence-tab.png）。
- **复核结论**：独立复核维持 FAIL，初审各项断言全部独立复现；与初审差异仅数据时序（告警数据集有新增行），结构性结论不受影响且复现更充分（有活跃告警的围栏页签上依旧零入口）；部署构建版本号未在 UI 暴露、未做 main.dart.js md5 对比，但线上围栏页签结构与 6d4044cb 改版后代码完全一致，属决定性事实。全程只读。

### #59 选中围栏后地图应定位到对应围栏区域
- **现象（议题）**：选中围栏后地图应定位，使该围栏完整呈现在可视区。
- **方法**：owner 多个独立只读会话的地图交互实测（点击多边形/标签/空白、切换、取消）+ 源码对照 + 几何求解（API 实取围栏顶点、WGS84→GCJ02、Web Mercator 预测标签位置并与截图逐帧比对）。
- **证据**：①列表点选入口不存在——围栏页签为只读站点监控行（site_cards.dart:208 无 onTap），语义树仅 13 个可点节点；②地图点选可选中（橙色 50 米缓冲环，iid59v2-click-ceshi-poly.png）但相机仅在一次首次点击时做与所选围栏无关的全牧场 refit，此后选中/切换/取消相机零响应（iid59v2-initial.png；零点击等待 30 秒相机不动）；③目标围栏 v077验证围栏1 在底部面板遮挡下 4 次尝试均未能选中（点其内部反而清除旧选中）；fitCamera 定位逻辑（ranch_page.dart:638 的 onFenceSelected）仅被死代码调用（ranch_fence_tab.dart，f833b71e 修复面被 6d4044cb 改版移除）。
- **复核结论**：独立复核维持 FAIL，并对初审三点修正：a) 相机零移动 表述不准——首次点击确有一次全图 refit，但与点击目标无关，终态结论（选中不定位）成立；b) 初审引用行号对 HEAD/master 成立，但部署版行为与所有已提交版本对不上（b780 tag 的原始 bug 路径与 master 的相机修复均未出现）——部署构建很可能出自未提交的工作区状态，现网构建出处无法对齐任何 commit，属初审未察觉的取证缺口；c) 取消仅环消失、相机不恢复全牧场视角。线上 main.dart.js md5=01b5518b209ace12cd06538859b1b3f1 与初审同构建。

### #70 开放平台归属校验两种拒绝文案不同（存在性 oracle）
- **现象（议题）**：据两种 404 文案差异可判断某资源 ID 是否存在于别的牧场。
- **方法**：platform 会话创建 Open API Key（响应体 rawKey 不在本文复述），无头 Chrome 内以 X-API-Key 对 牲畜/围栏/告警 三类资源各做一对 GET 比对状态码/错误码/message；测后按状态机清理 Key（禁用 200 → 删除 200，直接删除曾 409 且提示「不能删除仍有效的 API Key，请先吊销」，identity.cannotDeleteActiveApiKey）。
- **证据**：三对请求均 404 RESOURCE_NOT_FOUND 且错误码逐对相同，但 message 逐字不同："牲畜不存在: 99999999" vs "牲畜不存在于该牧场: 48"、"围栏不存在: 99999999" vs "围栏不存在于该牧场: 22"、"告警不存在: 99999999" vs "告警不存在于该牧场: 12219"——据文案即可判定 48/22/12219 存在于别的牧场（iid70-pairs-h.png）；源码正本复核：三组双分支文案硬编码于 OpenOwnershipGuard.java:36-58（"牲畜不存在"/"牲畜不存在于该牧场" 等拼接）、OpenTelemetryController.java:151 助手同型，且与该 Guard Javadoc 自述（跨牧场 id 应答 404、不泄露存在性）自相矛盾，master 原样存在。
- **复核结论**：独立复核维持 FAIL（换人重跑逐字复现，仅 Key 随机值/时间戳自然不同，数据与时序无差异），可作为 reopen 依据。

### #101 地图牲畜详情弹层设备离线枚举码两语言均未翻译
- **现象（议题）**：弹层设备状态裸显枚举 DEVICE_OFFLINE，未按语言翻译。
- **方法**：中文环境与经登录页 setLocale 切换的英文环境分别点击同一标记（安格斯1号），断言弹层文本并截图。
- **证据**：中文弹层健康状态卡显示「正常」+灰色原始枚举 DEVICE_OFFLINE（未译「离线」）；英文弹层同位置仍为 DEVICE_OFFLINE（无 Offline），页面其余文案已随语言切换（Health/Normal 等），仅该设备状态字段漏接 l10n；译名键 highfiStateOffline 在 arb 存在（app_zh.arb 第 213 行）但弹层设备状态位未接线（iid101-01-zh-popup-offline.png、iid101-06-en-popup.png）。
- **复核结论**：独立复核维持 FAIL（同构建复现，含英文路径；另观察到该状态行仅设备离线时出现，在线个体同位置显示围栏事件文案），缺陷稳定复现、非数据/时序偶发。

### #113 瓦片管理 牧场分配 Tab 数据展示为空
- **现象（议题）**：平台管理员/B 端进入瓦片管理的牧场分配页签，数据内容展示为空。
- **方法**：platform 与 b2b 两账号进入 /admin/tiles「牧场分配」页签，页面文本 + XHR 捕获 + API 直探 + 根因代码逐文件独立复核。
- **证据**：4 行全部渲染为「区域: {region} | 状态: {status}」模板下的占位横杠、牧场名空白（tileAdminRegionInfo，iid113-03-farm-allocation-tab.png、iid113-rerun-03-platform-farm-allocation.png），而同页 XHR GET /api/v1/admin/tiles/farm-tasks 返回 200 且数据非空（4 个牧场、regions 含 ready 项）——排除 test 环境无数据的解释；定性为前后端契约不匹配：后端 FarmTileStatusDto.java:5-15 顶层无 farmName 字段，前端 tile_admin_api_repository.dart:75-83 读顶层 farmName/tileStatus/regionName/lastDownloadAt 全部 null，渲染层 tile_admin_page.dart:269-270 输出空白与横杠。
- **复核结论**：独立复核维持 FAIL；两轮差异仅 farmId 集合漂移（6/1/2/5 → 6/1/3/2，数据增删），缺陷表现两轮稳定复现；另注：复核以部署文档事实源中的平台账号登录成功（初审配方写法疑为笔误），不影响结论。

### #115 O8 toast 清单两项业务代码零挂载
- **现象（议题）**：toast 清单中 fenceBoundaryResetToast「已重置为默认多边形」与 fenceBoundaryNoZonesShort「当前没有区域」无法触发。
- **方法**：编辑器/相邻关系/向导逐步触发 + 仓库静态挂载核查（git grep，与 origin/master 对比）+ 阳性对照实验。
- **证据**：两键仅 arb 与 gen 文件命中、业务代码零挂载；边界编辑器「重置」按钮（实际文案为「重置」，键 fenceFormReset）仅 setState 无 toast（boundary_editor_page.dart:70-78、polygon_map_editor.dart:202），实地点击后以 120-150ms 轮询 3.6 秒窗口零命中，并以顶点数变化证明重置处理器确实执行；toast 通用机制代码符合（site_toast.dart:8-27）；阳性对照「请输入预警区域名称」可被同法捕获（iid115-recheck-c1-name-required-toast-firsthit-97ms.png）。挂载项复核修正：fenceBoundaryGpxImported「已导入边界轨迹」实际可触发且工作正常（初审卡点系其 GPX fixture 用错 lng 属性被服务端 400 拒绝，不构成产品缺陷）；fenceAdjacencySelectTwo 因弹层下拉自动预填、null 分支不可达（测后已解除试保存并恢复为未配置相邻）；fenceZoneStagedDeleted/fenceZoneClipApplied 挂载但本轮未能驱动触发。
- **复核结论**：独立复核维持 FAIL（零挂载项无法触发=按本单口径 FAIL）；全程草稿态未保存、最终状态核对无泄漏。

### #116 安全边界重叠改 JTS 精确计算（覆盖不完整）
- **现象（议题）**：议题步骤 3/4（重叠提示出现/消失与精确百分比）无法执行。
- **方法**：向导手动绘制草稿走查 + 重叠计算链代码实核（前端→API→后端 JTS）+ 无状态计算端点合成多边形直测 + 本地单测。
- **证据**：计算链在位——site_wizard_page.dart:351 对已保存边界调 POST /api/v1/farms/{farmId}/sites/overlap（site_api_repository.dart:188），后端 SiteController.java:53 → ZoneClipService.java:49 用 JTS Polygon.intersection().getArea() 精确求交，旧 80×80 采样版 site_geometry.dart:105 全库零调用方；S4 边界卡「边界重叠」显示 无（fenceSiteBoundaryOverlap/fenceSiteBoundaryOverlapNone，与未配置安全边界状态口径一致）；卡点为数据前置：该部署全部 3 个牧场共 4 个站点 boundary 均为 null，向导重叠检查只比对已保存边界，UI 无法触发提示，而为对照站点配置边界=写业务数据违反只读约束。补充正向证据：向无状态端点提交合成多边形实测 半重叠=50.00000000000355、相离=0、包含=100——后端 JTS 精确计算已部署且数值精确；本地 ZoneClipServiceTest BUILD SUCCESSFUL（issue116-01-card-detail.png、issue116-04-manual-map.png、issue116-05-draft-polygon.png）。
- **复核结论**：独立复核维持 FAIL（覆盖不完整），非发现产品回归；所有可观测面（S4 卡、向导交互、计算端点、单测）均无异常。

### #117 S7 边界编辑视觉与交互收口两项缺失
- **现象（议题）**：任一视觉项缺失即 FAIL——图例缺「越界顶点」项、重置后无「已重置为默认多边形」toast。
- **方法**：编辑器语义树断言 + 截图逐项核对 + 源码逐行实核（草稿态未保存退出）。
- **证据**：图例区仅「正在编辑的边界」一项（polygon_map_editor.dart:372），fenceBoundaryLegendOutside 业务代码零挂载、语义树 aria-label 含 越界顶点 的节点数=0；重置按钮实际文案为「重置」（fenceFormReset）而非规格键 fenceBoundaryReset「重置为默认」，按钮行与 AppBar 两处重置均仅 setState、MutationObserver+7 秒轮询均无 toast。PASS 项复核一致：「安全边界 · 拖顶点调整」角标（polygon_map_editor.dart:352）、选中顶点大圆绿底/非选中小圆白底蓝描边、虚线 #4A7F9D（boundary_editor_page.dart:89 → app_colors.dart:39）、重校验失败提示 fenceBoundaryRevalidateBad 与逐区域红色「将越界」（boundary_editor_page.dart:309）、保存与删除灰禁 aria-disabled（iid117-11-boundary-editor.png、iid117-20-editor-save-area.png）。
- **复核结论**：独立复核维持 FAIL（两个 FAIL 项全部复现，PASS 项一致）；Flutter web 语义暴露不稳定，判定以截图视觉+语义树双通道为准；全程只读、未点保存/删除。

## ⑤ 未纳入清单与原因（27 条）

**批次失败项 26 条**（对应测试批次未完成，属规划或执行批次失败，非逐条判定为缺陷）：
#24 #32 #38 #39 #40 #42 #43 #53 #64 #65 #67 #69 #87 #90 #91 #92 #93 #102 #104 #108 #110 #112 #118 #119 #120 #121

**占位条目 1 条**：
- **#55（第二条记录）**：议题标题为"重复占位"，下发的步骤与预期均为空串，审计文档亦无对应条目；无可执行的 Web 回归内容，未纳入（evidence 目录中 iid55-* 截图为其他批次产物，与本单无对应关系）。

## ⑥ 回帖对照（#iid → 工单回帖 note id）

92 条回帖全部发布成功（postOutcomes 无失败项）。

| 议题 | 判定 | note id | 备注 |
| --- | --- | --- | --- |
| #5 | pass | 4040 | |
| #6 | fail | 4041 | 独立复核维持 |
| #23 | pass | 4042 | |
| #24 | na | 4043 | 批次失败项 |
| #26 | pass | 4044 | |
| #27 | pass | 4045 | |
| #28 | pass | 4046 | |
| #29 | pass | 4047 | |
| #30 | pass | 4048 | |
| #32 | na | 4049 | 批次失败项 |
| #33 | pass | 4050 | |
| #34 | fail | 4051 | 独立复核维持 |
| #35 | pass | 4052 | |
| #36 | pass | 4053 | |
| #37 | pass | 4054 | |
| #38 | na | 4055 | 批次失败项 |
| #39 | na | 4056 | 批次失败项 |
| #40 | na | 4057 | 批次失败项 |
| #42 | na | 4058 | 批次失败项 |
| #43 | na | 4059 | 批次失败项 |
| #45 | pass | 4060 | |
| #46 | pass | 4061 | |
| #47 | pass | 4062 | |
| #48 | pass | 4063 | |
| #49 | pass | 4064 | |
| #50 | pass | 4065 | |
| #51 | pass | 4066 | |
| #52 | pass | 4068 | |
| #53 | na | 4069 | 批次失败项 |
| #54 | pass | 4070 | |
| #55（轨迹围栏删除） | pass | 4071 | |
| #55（占位条目） | na | 4107 | 已注明未纳入原因 |
| #57 | pass | 4108 | |
| #58 | pass | 4109 | |
| #59 | fail | 4110 | 独立复核维持（含三点修正） |
| #60 | pass | 4111 | |
| #61 | pass | 4112 | |
| #62 | pass | 4113 | |
| #63 | pass | 4114 | |
| #64 | na | 4115 | 批次失败项 |
| #65 | na | 4116 | 批次失败项 |
| #66 | pass | 4117 | |
| #67 | na | 4118 | 批次失败项 |
| #69 | na | 4119 | 批次失败项 |
| #70 | fail | 4121 | 独立复核维持，可作 reopen 依据 |
| #71 | pass | 4122 | |
| #74 | pass | 4124 | |
| #76 | pass | 4125 | |
| #77 | pass | 4127 | |
| #79 | pass | 4128 | |
| #80 | pass | 4129 | |
| #81 | pass | 4130 | |
| #82 | pass | 4132 | |
| #83 | pass | 4133 | |
| #84 | pass | 4134 | |
| #85 | pass | 4136 | |
| #86 | pass | 4137 | 初判 FAIL 经独立复核未复现，改判 PASS |
| #87 | na | 4138 | 批次失败项 |
| #88 | pass | 4139 | |
| #89 | pass | 4140 | |
| #90 | na | 4141 | 批次失败项 |
| #91 | na | 4142 | 批次失败项 |
| #92 | na | 4073 | 批次失败项 |
| #93 | na | 4074 | 批次失败项 |
| #94 | pass | 4075 | |
| #95 | pass | 4076 | |
| #96 | pass | 4077 | |
| #97 | pass | 4078 | |
| #98 | pass | 4079 | |
| #99 | pass | 4080 | |
| #100（自定义轨迹查询） | pass | 4081 | 第 1 条 |
| #100（今日已处理牛详情） | pass | 4082 | 第 2 条 |
| #101 | fail | 4083 | 独立复核维持 |
| #102 | na | 4084 | 批次失败项 |
| #103 | pass | 4085 | |
| #104 | na | 4086 | 批次失败项 |
| #105 | pass | 4087 | |
| #106 | pass | 4088 | |
| #107 | pass | 4090 | |
| #108 | na | 4091 | 批次失败项 |
| #109 | pass | 4092 | |
| #110 | na | 4093 | 批次失败项 |
| #112 | na | 4094 | 批次失败项 |
| #113 | fail | 4095 | 独立复核维持 |
| #114 | pass | 4097 | |
| #115 | fail | 4098 | 独立复核维持 |
| #116 | fail | 4099 | 独立复核维持 |
| #117 | fail | 4100 | 独立复核维持 |
| #118 | na | 4101 | 批次失败项 |
| #119 | na | 4102 | 批次失败项 |
| #120 | na | 4103 | 批次失败项 |
| #121 | na | 4104 | 批次失败项 |
