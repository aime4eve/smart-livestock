# Web 回归测试笔记 — 回归测试员-6（2026-12-14，公网 test 环境 livestock.hkttech.cn，BoviScout v1.0.1-b918）

执行方式：无头 Chrome（playwright-core 1.66.0，channel=chrome，viewport 390×844；iid37 用 375×667）。
账号：owner=+8613800138000/123、platform=13700000000/123、b2b=13900139000/123（登录接口均 200）。
登录后经右上角牧场切换器切至 HKT Main Ranch（farm id=1）后再断言。本目录另含其他议题批次截图（i33/i35/i36/i54/iid113 等），与本笔记无关。
接口对照均以 curl 直连 https://livestock.hkttech.cn/api/v1 实测。

---

## iid89 牲畜管理搜索空态 — PASS
- owner 登录 → 我的 → 牲畜管理（第 1/1 页，共 8 条）。搜索 `ZZZ-NOT-EXIST-9999` 后页面显示：横幅「搜索结果： 0 条」+右侧「查看全部」、居中空态「未找到匹配的牲畜」；全页无「暂无设备」字样；「暂无牲畜」未出现（farm1 有 8 头，符合仅无牲畜牧场出现的口径）。
- 点「查看全部」后搜索框清空、列表恢复「第 1 / 1 页，共 8 条」（截图可见 木子2/555/木子3 行）。
- 截图：iid89-01-mine-page.png、iid89-02-livestock-list.png、iid89-03-search-empty.png、iid89-04-restored-full-list.png

## iid76 牲畜状态位=健康语义 — PASS
- 地图点牲畜标记（实际命中相邻标记安格斯1号，同一弹层）打开详情弹层：名称后状态位为「正常」（绿），健康状态卡显示「正常 / DEVICE_OFFLINE」；无「在栏/栏外/围栏外」状态位。牲畜管理列表行（截图）状态 chip 为「健康」（另见「接近围栏」「关注」事件 chip），无围栏内外状态位。文案差异如实注明：列表 chip=「健康」(livestockHealthHealthy)，弹层健康状态=「正常」(NORMAL 的健康语义展示)，两者均为健康语义，无围栏内外状态位，与"不采纳关闭"裁决一致。
- 截图：iid76-01-marker-detail-sheet.png、iid76-02-list-rows-top.png、iid76-03-list-rows-scrolled.png（可见 <script>alert(1)</script>、wehgv@@&)$27 等 XSS 测试命名牲畜行均显示「健康」chip）

## iid74 牛维度告警不串牛 + 牛详情入口 — PASS
- 接口对照：GET /farms/1/alerts?livestockId=38 → total=115（分页 3 页全量核验 113+ 条全部 livestockId=38，零串牛）。
- UI：经 /alerts 进入告警中心，点木子2 告警行打开告警详情（id 12223 ACTIVE FENCE_APPROACH）：技术证据 6 条全部为「牲畜 [木子2] 接近/刚离开围栏 [v077验证围栏1]」，无其他牛（555/安格斯1号/2号/木子3 等）出现；底部「牛详情」按钮存在，点击后跳转「牲畜详情 木子2 健康 品种 利木赞…」页（含运动信息卡），可正常打开。
- 截图：iid74-01-alert-center.png、iid74-02-alert-detail.png、iid74-03-cattle-detail-after-jump.png

## iid79 deployment-info 失败自愈 — PASS
- 请求拦截 abort GET /api/v1/deployment-info：登录页「云端托管版」标识消失；控制台逐条输出 `[deployment-info] fetch failed: ClientException: Failed to fetch` → `retry 1/3 in 2s` → `retry 2/3 in 5s` → `retry 3/3 in 10s` → `retries exhausted; will retry on next foreground / re-login`（重试恰 3 次后静默）。
- 注入保持下正常登录 → 15s 内进入 /ranch（不受拖慢）。
- 解除拦截 → 应用内「我的 → 退出登录」（确认弹窗「确认退出/退出」）→ 回到 /login（SPA 内导航，URL 变化、无整页刷新）→「云端托管版」立即回归（≈0s）。
- 截图：iid79-01/02/03（第一轮全量）、iid79c-01-login-no-badge.png、iid79c-02-badge-selfhealed.png、iid79b-02-mine-scrolled.png

## iid63 网络异常提示本地化 — PASS
- S1 挂起 POST /auth/login：约 15s 后红条逐字显示「连接服务器超时，请检查网络，或关闭 VPN、代理后重试」；S2 改为立即 reject：红条「网络连接不可用，请检查网络设置」；S3 错误密码：服务端业务提示「账号/手机号/邮箱或密码错误」照常逐字上屏；三步均无 TimeoutException/SocketException/Failed to fetch/ClientException 等异常类名。
- S4 注入 abort GET /farms/1/livestock*：牲畜管理先转圈重试（6 次 abort），约 30s 后错误态显示「网络连接不可用，请检查网络设置」+「重试」按钮，可读中文、无异常类名。
- 截图：iid63-01-timeout-banner.png、iid63-02-offline-banner.png、iid63-03-wrong-password.png、iid63b-02-final-state.png（另 iid63-04/iid63b-01 为重试中的转圈态）

## iid58 围栏面积非 0 — PASS
- 牧场底部面板切「围栏」页签：3 张围栏卡面积 显示 3.9 / 4.4 / 12.7 公顷，与接口 GET /farms/1/fences（测试围栏 3.93、新环光网 4.37、v077验证围栏1 12.69）一致（±0.1 ha）；全页无 0.0 公顷。
- 地图多边形渲染正常（测试围栏/新环光网/v077验证围栏1 三个多边形+标签可见）。
- 截图：iid58-01-fence-tab.png、iid58-02-fence-tab-scrolled.png；多边形另见 iid74-probe1-alerttab.png、iid26b-01-connecting-banner.png

## iid37 越栏详情弹层小屏（375×667）— PASS
- 入口：概览「需要处理」→ 围栏卡「1 个围栏越界」进入告警中心；告警行（牲畜 [木子2] 接近围栏 [v077验证围栏1]）点击后打开的是告警详情页（非牲畜弹层）——与议题给定入口形态不同，按议题许可回退：从地图点越栏中的木子2标记打开同一牲畜详情弹层。
- 弹层断言：a) 弹层顶部 y≈58px、占屏比≈0.91（0.82 口径 ±0.12 容差内）；b) 滚动到底「查看轨迹」「地图定位」「关联告警 (1)」全部可见，关联告警为该木子2 围栏告警，无溢出截断；c) 右上角圆形关闭图标 @ (337,58) 24×24、距右缘恰 14px，点击后弹层收起回到牧场页。
- 截图：iid37-01-fence-detail-entry.png、iid37-03-after-row.png（告警行→告警详情实况）、iid37-04-sheet-top.png、iid37-05-sheet-bottom.png、iid37-06-after-close.png

## iid26 围栏列表总览兜底 + 信号连接提示 — PASS
- 基线：围栏页签 3 条围栏齐全（iid26-01）。
- 注入挂起 GET */signals/map* 首帧并刷新：围栏列表由总览兜底立即齐全（3 条+地图多边形，iid26-02）；t=+6s 出现「正在连接实时信号…」横幅（iid26b-01-connecting-banner.png）；t=+19s 转为「实时信号同步中断，正在自动恢复」+「立即重试」（客户端 15s 超时转 stale，状态机预期，iid26b-02）。
- 解除拦截：5s 内横幅消失、数据恢复（iid26b-03-released.png）。
- 注入首帧直接 abort：出现「实时信号同步中断，正在自动恢复」+「立即重试」，围栏 3 条仍在（iid26-05-stale-banner.png；路由 abort 日志 3 次=自动重试）。
- 截图：iid26-01~05、iid26b-01~03

## iid5 设备统计口径 — PASS（一处口径注明）
- 接口基线：GET /admin/tenants → HKT-Ranch deviceCount=460；GET /admin/dashboard → summary.deviceCount=467；GET /b2b/dashboard → totalDevices=5（HKT Main Ranch deviceCount=5，其余牧场 0）。
- UI：platform 登录落 /ops/admin 租户管理，租户卡「HKT-Ranch 牧场:3 · 用户:5 · 设备:460」非 0（iid5-02-platform-tenants.png）；左栏共 13 页（租户管理/设备配置管理/GPS 质量检查/遥测数据导入/仿真控制/对账/合同信息/订阅服务管理/租户订阅健康度/部署授权/API授权管理/用量分析/审计日志/功能门控管理），**平台后台无"仪表盘"页面**，467 仅 API 可证（/dashboard 旧路由重定向回 /ops/admin）——如实注明，恒 0 矛盾点已消。
- b2b /b2b/admin 运营概览：「设备总数 5」「设备在线率 60%」（实算非恒 0%，iid5-03-b2b-overview.png）；/b2b/admin/farms 旗下牧场汇总「3 牧场/60 牲畜/5 设备」且 HKT Main Ranch 卡「8牲畜 2牧工 5设备」（iid5b-03-b2b-farms.png）。
- owner 对账：设备管理「设备概览 总数 460 在线 2 离线 18」「第 1/23 页，共 460 条」（iid5b-04-owner-devices.png），与平台租户卡同量级。

## iid23 运动信息卡 + 围栏告警单一归因 — PASS
- 木子2（id=38，设备 277）详情弹层含「运动信息」卡且非空：当前速度 0.2 公里/小时、今日行程 3.6 公里、活动量阈值说明；movement-summary 接口 200（GET /farms/1/livestock/38/movement-summary，含 todayDistanceM=3352.04 等）。
- 注明：该设备无 GPS 定位，「距围栏」卡以「通讯距离 未知（无定位）」兜底卡呈现（弹层含最后定位坐标）。
- 围栏告警归因：告警中心 4 条围栏行全部点名单一围栏 [v077验证围栏1]（木子2×2、555×2）；API 中木子2 仅 1 条 ACTIVE FENCE_APPROACH、115 条历史事件全部指向 v077验证围栏1——无一次出界扇出多条不同围栏。
- 界面无「关联围栏/绑定围栏/加入围栏/归属围栏」编辑入口（弹层与告警中心均无）。
- 截图：iid23-01-muzi2-detail.png、iid23-02-alert-rows.png

## iid28 围栏验证试商用 — PASS（两处环境限制如实注明）
- 入口：我的 →「围栏验证 试商用场地指定、受控验证与验证报告 进行中」→ 会话列表打开：进行中大卡显示 v077验证围栏1、阶段条 就绪→受控(当前)→自然→报告、「10 / 10 受控验证轮次」、迷你指标「检出率 10% / P95 延迟 24s / 误报率 17 次」、下一步 1 完成受控验证 2 进入自然观察(72h) 3 生成验证报告(8 项指标与最终结论)、「继续验证」按钮、历史会话 (11) 列表（iid28-01-session-list.png）。接口 GET /fence-validation/sessions 共 12 会话：16 RUNNING（v077验证围栏1、participants=[38,52]）+11 ABORTED，与大卡一致。
- 详情（历史中止会话 15，同一围栏）：阶段进度条、第 15/10 轮 100%、事件流（已赶出/超时未告警/已自动判漏报/查看轨迹复核）逐条可查（iid28d-01）。
- 报告页签：结论三态徽标「样本不足」+「强制开验 样本不足原因·检出样本不足」、8 项指标对照门槛（检出率 0%≥95%、漏报率 100%、受控误报率 100%≤5%、自然日均误报 0≤2、P95 —、恢复确认率 83.3%≥90%、类型正确率 —、重复告警率 0%≤10%）、事件配对明细表、「导出 CSV」「复制结论摘要」（iid28f-01-report-tab.png）。
- CSV 导出：点击「导出 CSV」实际下载 fence-validation-15.csv 2213B，表头「事件时间,轮次,牲畜,真值,配对告警,结果,延迟（秒）,结构性命中,L2 复核,备注」内容完整（iid28g-02-export-fence-validation-15.csv）。
- 注明①：RUNNING 会话 16 的详情需经「继续验证」（轮次确认为业务写入），只读回归未进入；就绪检查 5 项（围栏几何✓/面积✓/独立性✓/设备在线✓/GPS 精度✗ 样本不足 forced=true）以接口 GET /fence-validation/sessions 实测核对一致，UI 侧就绪检查列表在该构建中仅写入流可达。注明②：环境无已完成会话，「通过/未通过」两态无成品可验，「样本不足」态已实拍。

---

## 环境事实与通用注记
- 站点判活：登录页/接口全程可达；页面版本标识「BoviScout v1.0.1-b918」（iid63-01 截图头部）。
- Flutter web 语义树限制：部分控件（牧场切换下拉项、进行中验证大卡、平台后台租户卡、b2b 牧场卡、围栏页签 chip 行）文本仅像素渲染不进语义树，断言以截图为准；点击采用 flt-semantics DOM getBoundingClientRect 坐标。
- 只读纪律：未删除任何围栏/设备/牲畜，未点击删除/处理/继续验证等写入按钮；CSV 导出为只读下载留证。
