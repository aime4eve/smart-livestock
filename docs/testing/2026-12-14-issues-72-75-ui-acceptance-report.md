# #72/#75 轨迹与概览同源一致性 · UI 验收报告（2026-12-14）

- 执行：zcode 视觉验收代理（按 `docs/testing/2026-12-14-issues-72-75-ui-acceptance-prompt.md` 正本执行；浏览器按裁决偏差用无头 Chrome + playwright-core 1.66.0，`channel:'chrome'`、`--force-renderer-accessibility`、viewport 390x844 DPR2、ignoreHTTPSErrors）
- 环境：test `https://172.22.1.123:18443`，发布版本 v1.0.1-b918；账号 13800138000（牧场主）；登录后用右上角切换器切到 `HKT Main Ranch`（页面可见名即「HKT Main Ranch」，farm id 1；登录默认落在 farm 6 `test-muchang`，已记录切换）
- 时间基准：Asia/Shanghai（UTC+8）；下文时间均为本地时间 CST，括号内补 UTC
- 只读约束：全程未改代码、未提交推送、未写库、未注入遥测、未删除业务数据；仅页面导航与查看
- 证据目录：`docs/testing/evidence/72-75-ui-2026-12-14/`（文件名时间以正文记录为准）

## 1. 判定表

| 验收项 | 判定 | 截图路径（evidence/72-75-ui-2026-12-14/ 下） | 页面可见文案与 i18n key | marker 位置（截图时刻） | 轨迹最后点时间（UI「当前」） | 两次截图时间差 | 围栏归属（UI 目视 / 服务端几何） | 网络证据 | 控制台错误 | 复现步骤 |
|---|---|---|---|---|---|---|---|---|---|---|
| #72 · 木子2(38) | `NOT REPRODUCED` | `E1-overview-38.png`(15:23:20)、`aux-38-cluster-crop-1523.png`、`A2-overview-peek.png`(14:33:17) | 概览 `navOverview`；最后定位 `livestockSheetLastLoc`；实时位置 `livestockSheetCurrentPos`；接近围栏告警条「牲畜 [木子2] 接近围栏 [v077验证围栏1]」 | 14:33/15:23 在 v077验证围栏1 多边形内（15:46 已沿北界移出，仍与几何一致） | 不适用（#72 看概览 marker） | 不适用 | UI=v077内→北界移出；服务端=14:26 内、15:22 外，一致 | `/api/v1/farms/1/ranch-overview` 200；`/api/v1/farms/1/signals/map` ~1s 轮询 200 | 无（仅 409 网关距离，见 §6） | 未复现，不适用；复核路径见 §4.B |
| #72 · 木子3(52) | `NOT REPRODUCED` | `E1-aux-overview-52-fitted.png`(15:46:03)、`aux-52-cluster-fitted.png`、`E1-overview-52.png`(15:50:57) | 同上（告警条：木子3 无活跃告警横幅） | 全程在 v077验证围栏1 内（14:33/15:00/15:23/15:46/15:50 五次观测） | 不适用 | 不适用 | UI=v077内；服务端=内，一致 | 同上 | 无 | 未复现，不适用 |
| #75 · 木子2 同刻 | `INCONCLUSIVE` | `B1-overview-38.png`(14:33:18)+`B3-traj-38-trusted.png`(14:33:42)；`E2-traj-38-last.png`(15:49:02) | 移动轨迹 `livestockTrajectoryTitle`；轨迹点数 `livestockTrajectoryPoints`；当前 `livestockTrajectoryCurrentTime`；最近24小时 `livestockTrajectoryRange24h` | 14:33 marker 在 v077 内 | 12-13 19:21:13（14:33 拉）／12-13 20:32:17（15:49 拉）；均滞后约 19 小时 | B1→B3 Δ24s（同刻对成立，但轨迹数据本身非同时刻） | 轨迹尾点=栏内、marker=栏内（14:33 时）；无同刻不一致 → 按「时间差不一致」规则判 INCONCLUSIVE | `GET /api/v1/farms/1/livestock/38/gps-logs?startTime=…&endTime=…` 200，仅返回窗口内最旧 100 行（12-14 零点），详见 §5-1 | 无 | 未复现出「同刻轨迹栏内+marker栏外」；数据层截断事实见 §5-1 |
| #75 · 木子3 同刻 | `NOT REPRODUCED` | `E1-overview-52.png`(15:50:57)+`E2-traj-52-last.png`(15:51:22)；`E2-aux-detail-52.png` | 同上 | 15:50 在 v077 内 | 12-14 15:31:57（新鲜，早于截图 20 分钟） | Δ25s（≤60s） | 轨迹尾点=栏内、marker=栏内，一致 | `gps-logs` 200；`/gps-logs/latest` 317@12-14 06:31:44Z 与轨迹尾点同源一致 | 无 | 未复现，不适用 |
| #75 · 12-10 历史回放 | `NOT REPRODUCED` | `F1-traj-38-1210.png`(15:42:24)、`F2-traj-52-1210.png`(15:43:25)；`F1-aux-traj-38-1210-raw.png`、`F2-aux-traj-52-1210-raw.png` | 自定义日期 `livestockTrajectoryRangeCustom`；可信轨迹 `trajectoryTrustedToggle`；原始轨迹 `trajectoryRawToggle`；全览按钮为纯图标（`livestockTrajectoryFitAll`=「全览」key 存在但页面未显示该文字） | 不适用（回放历史轨迹） | F1 当前=12-10 16:30:20（子集定位）；F2 当前=12-10 16:29:26 | 不适用 | 服务端判定 12-10 08:20~08:35Z 段在栏内（v918 核验）；UI 在 16:24~16:35 CST 段把轨迹画在 v077 多边形内，一致 | `gps-logs`（custom 窗口）200；F1 36/64 点、F2 94/100 点（存在不可信点，「可信轨迹」chip 显示） | 无 | 未复现，不适用 |
| #73 双设备同步 | 不在范围 | 不适用 | 不适用 | 不适用 | 不适用 | 不适用 | 不适用 | 不适用 | 不适用 | 需两台设备实际同时移动，属现场复测；见议题 73 回帖 |

计数：`REPRODUCED` 0、`NOT REPRODUCED` 4、`INCONCLUSIVE` 1（另有 #73 不在范围）。

## 2. 与服务端基准的对照（生成提示词时 14:08 CST 基线 + 本次复核）

| 时刻（CST） | 木子2 | 木子3 | 555 | 安格斯1号/2号 | 数据来源 |
|---|---|---|---|---|---|
| 14:08（基线） | 28.246688,112.851096 → v077内 | 28.246641,112.851196 → v077内 | 不在任何围栏 | 不在任何围栏（12-10 旧点） | 提示词基准表 |
| 14:26 复核 | 28.246623,112.851142 → v077内 | 同基线 → v077内 | 28.247567,112.851499 → 无 | 同基线 | `ranch-overview` API |
| 15:22 复核 | 28.246759,112.851117 → **不在任何围栏（已北移出界）** | 28.246639,112.851202 → v077内 | 同上 → 无 | 同上 | `ranch-overview` API |

UI 在以上各时刻的 marker 位置均与服务端几何一致（内时画在内、出界后画在边界外），未观测到「画进别的围栏」或「画在归属多边形外」。

## 3. 取证过程记录（A~G）

### A. 准备与基线
- 14:32:49 登录成功（`/login` → `/ranch`）；14:33:02 切换到 HKT Main Ranch（farm 1）。
- `A-overview-base.png`（14:33:08，默认半开弹层）：可见围栏 测试围栏 / 新环光网 / v077验证围栏1（当时另有当日临时回归围栏「回归-55-20261214b」，约 15:0x 前被创建者删除，见 §5-4）；marker 5 个（木子2/木子3/555/安格斯1号/安格斯2号）；角标：告警 2、围栏 2「1 个围栏越界」、设备 2 待处理、牧场导航徽标 3。
- `A2-overview-peek.png`（14:33:17）：整场适配视角，三个围栏与全部 marker 完整可见。
- 概览自动刷新（A.4）：marker 数据由 `/api/v1/farms/1/signals/map` 高频轮询驱动，实测 20.07s 窗口内 12 次调用、中位间隔 1.001s；`ranch-overview` 快照仅在进入/切场时加载（两次爆发共 4 次 200），约 4 分钟会话内未见周期性重取 → 概览快照层自动刷新间隔 `INCONCLUSIVE`（如实记录，不猜测）。

### B. 木子2（38）· 14:33
- `B1-overview-38.png`（14:33:18）→ 点 marker 开详情 `B2-detail-38.png`（14:33:25）：「最后定位」=28.25°/112.85°（卡片 sub 标签为「实时位置」；概览快照口径为 2 位小数），健康状态=正常，活跃告警条「牲畜 [木子2] 接近围栏 [v077验证围栏1]，位置: (28.2466, 112.851231)」，运动信息：当前速度 0.1 公里/小时、今日行程 4.1 公里。
- 「查看轨迹」`alertActionTrajectory` → `B3-traj-38-trusted.png`（14:33:42）：标题「移动轨迹 #木子2」，范围 chip「最近24小时」，全览为图标按钮；轨迹点数 100/100；「当前」=12-13 19:21:13；滑块两端 12-13 14:33:31 ~ 12-13 19:21:13（起点即查询窗口起点=now-24h，终点=数据尾点）。
- 「可信轨迹/原始轨迹」切换 chip **未渲染**（24h 窗口 100 点全部 trusted，组件按设计仅在有不可信点时出现）→ `B4-traj-38-raw.png` 为同视角留证。
- `B5-overview-38-return.png`（14:33:46，B1→B5 Δ28s）；概览无可见刷新入口（无 RefreshIndicator/刷新按钮，源码核对一致）→ `B6-overview-38-refresh.png` 留证「无刷新入口」。

### C. 木子3（52）· 说明
- 14:40 会话按 B 步骤执行时，木子3 marker 与木子2 的语义节点完全重叠（两点相距约 4 米，32px marker 在围栏可见缩放下必然互相覆盖），真实点击被木子2 顶层节点拦截，force 点击命中木子2 → 该轮 C2/C3/C4 为木子2 内容，**已作为无效证据删除**。
- 木子3 的等效取证改由 E/F 系列与深链路径完成：`E1-overview-52.png`（概览基线，等价 C1）、`sf2-E-detail-52`（详情值：最后定位 28.25°/112.85°，无活跃告警横幅，等价 C2 的可见值记录）、`E2-traj-52-last.png`（24h 轨迹，等价 C3）、`C5-overview-52-return.png`/`C6-overview-52-refresh.png`（14:41 返回概览与无刷新入口留证）。

### D. 其他 marker（只记录不判定）
- `D1-overview-others.png`（14:41:41，默认视角）+ `D5/D6/D7-aux-*-fitted.png`（15:46 特写）：555 位于新环光网与 v077 之间的空地带，**不在任何围栏内**（与基准一致）；安格斯1号、安格斯2号 位于 v077 北界外的旧点位置（12-10 起未再上报，marker 带透明度衰减），**不在任何围栏内**（与基准一致）。
- 未发现任何「其他 marker 落进某围栏多边形」的异常；无需标异常项。
- 附注：这三台的 marker 渲染为红色填充+虚线边框，见 §5-2 观察项。

### E. 同一时刻对比（#75 同刻）
- 木子3（成对）：`E1-overview-52.png` 15:50:57 → 详情 → 查看完整轨迹 → 全览 → 滑块右端 → `E2-traj-52-last.png` 15:51:22，**Δ25s ≤ 60s**。「当前」=12-14 15:31:57（56/56 点，窗口 12-13 16:01:42 ~ 12-14 15:31:57，尾点新鲜且与 `/gps-logs/latest` 的 317 最新点同源），轨迹尾点与 marker 同在 v077 内 → 关系一致，`NOT REPRODUCED`。
- 木子2（成对）：`B1-overview-38.png` 14:33:18 → `B3-traj-38-trusted.png` 14:33:42，Δ24s。「当前」=12-13 19:21:13，滞后当时时刻约 19 小时（数据层原因见 §5-1）→ 不满足「同一时刻」前提；两时刻各自与围栏关系均为「栏内」，未见不一致 → 按判定细则判 `INCONCLUSIVE` 并说明时间差。
- E3（原始轨迹切换）：24h 窗口下两台均「全部点可信」→ chip 不渲染，无法切换；`E3-traj-38-raw-last.png`/`E3-traj-52-raw-last.png` 为同视角留证（12-10 回放场景 chip 存在且切换成功，见 F）。
- E2 的轨迹图内围栏多边形覆盖在部分会话未渲染（ intermittently，见 §5-3）；围栏内外关系改以 `E1-aux-overview-52-fitted.png`/`E1-overview-38.png` 的概览适配图 + 坐标同一性（轨迹尾点坐标 = `/gps-logs/latest` marker 坐标，同一数据源）佐证。

### F. 12-10 历史回放（#75 回放）
- 路径：牲畜详情页（深链 `/livestock/38`、`/livestock/52`）→「查看完整轨迹」`livestockViewTrajectory` → 范围菜单「自定义日期」`livestockTrajectoryRangeCustom` → 输入模式填 2026/12/10 → 确定 → chip 显示「12-10 ~ 12-10」→ 全览 → 滑块定位到服务端已验证在栏内的 08:20~08:35Z 子集（38：idx 34/63≈0.545；52：idx 90/93≈0.95）。
- `F1-traj-38-1210.png`（15:42:24）：轨迹点数 36/64（64 点载入、36 可信），「当前」=12-10 16:30:20（=08:30:20Z，服务端判定栏内），空心当前点画在 v077 多边形内；滑块两端 12-10 14:24:11 ~ 12-10 17:50:30（如实记录，未假设等于所选日 24h）。
- `F2-traj-52-1210.png`（15:43:25）：轨迹点数 94/100，「当前」=12-10 16:29:26（=08:29:26Z，栏内），当前点画在 v077 多边形内；两端 12-10 14:22:34 ~ 12-10 16:29:26（52 的 12-10 数据恰好 100 行，触到接口 100 行上限，尾点可能被截，如实记录）。
- 该日轨迹的进出界振荡（38：19 内/45 外；52：29 内/71 外）与服务端逐点几何一致，UI 忠实绘制（可信模式灰色不可信点也按设计显示）。
- 结论：服务端认为在栏内的 12-10 轨迹段，UI 画在多边形内 → `NOT REPRODUCED`。可信/原始双态在该窗口可用：`F1/F2-aux-traj-*-1210-raw.png` 为原始轨迹留证。
- 备注：按正本不做 12-10 16:29 的概览 marker 复现（概览只显示实时位置）。

### G. 网络与控制台
- 请求统计（以 15:41 会话日志为准，其余会话一致）：`/ranch-overview` 仅进入/切场时 200×4；`/signals/map` ~1s 轮询全部 200；`/livestock/{38,52}/gps-logs` 每次 200（24h 一次 + 自定义窗口一次）；`/gps-logs/latest` 未在页面会话出现（概览 marker 走 signals 通道，latest 端点为 API 复核用）。
- 失败请求（全部会话唯一复现的失败）：`GET /api/v1/farms/1/devices/359/gateway-distances` → **409**，每次打开牲畜详情时触发（14:33、14:41、15:33、15:41 均复现）；对应页面=牲畜详情弹层/详情页「通讯距离」卡片（设备 359 无网关绑定，属数据态非本次议题范围）。
- 控制台错误：仅上述 409 的资源加载报错（每个会话 0~1 条），无 JS 异常/未捕获错误。

## 4. 页面可见文案与 i18n key 对照（app_zh.arb 核对，key=全值）

| key | 全值 | 页面是否可见 | 备注 |
|---|---|---|---|
| `navOverview` | 概览 | 是 | 概览底部弹层 tab |
| `livestockSheetLastLoc` | 最后定位 | 是 | 详情弹层统计卡标签（值 2 位小数） |
| `livestockSheetCurrentPos` | 实时位置 | 是 | 同卡 sub 标签 |
| `alertActionTrajectory` | 查看轨迹 | 是 | 详情弹层快捷按钮 |
| `livestockTrajectoryTitle` | 移动轨迹 | 是 | 轨迹弹层标题 |
| `livestockTrajectoryPoints` | 轨迹点数 | 是 | 统计卡（如 100/100、36/64） |
| `livestockTrajectoryCurrentTime` | 当前 | 是 | 滑块上方当前时间标签 |
| `trajectoryTrustedToggle` | 可信轨迹 | 视数据 | 24h 全可信时不渲染；12-10 窗口渲染 |
| `trajectoryRawToggle` | 原始轨迹 | 视数据 | 切换后显示 |
| `livestockTrajectoryFitAll` | 全览 | **否** | key 存在但全览按钮为纯图标（fit_screen），文案未上屏 |
| `livestockTrajectoryRangeCustom` | 自定义日期 | 是 | 范围菜单项 |
| `livestockTrajectoryRange24h` | 最近24小时 | 是 | 范围 chip 默认文案 |
| `livestockViewTrajectory` | 查看完整轨迹 | 是 | 牲畜详情页轨迹按钮 |

## 5. 异常观察项（不影响上表判定，供后续排查）

1. **轨迹数据源 100 行截断（#75 相关背景）**：`GET /api/v1/farms/1/livestock/{id}/gps-logs` 对任意窗口最多返回 100 行且按时间升序（最旧优先）。设备 277（木子2）约 3 分钟/点 → 24h 窗口约 480 行，UI 只拿到最旧 100 行，轨迹尾点恒定滞后约 19 小时（实测 14:33 拉=12-13 19:21:13 尾、15:49 拉=12-13 20:32:17 尾）；设备 317（木子3）上报稀疏（24h 56 点）未触顶、尾点新鲜。宽窗口复测（12-13T00:00Z~12-14T07:00Z，31h）同样只回 100 行最旧段（00:02:59Z~04:49:42Z），证实是接口截断而非设备断报。这是「概览新鲜、轨迹陈旧」观感的直接来源，建议后端改采样（UI 已支持 sampleSize 参数但 24h 档不发送，因预期 48 点≤500 阈值）或分页。
2. **概览 marker 填充色与设计映射不符**：Signal Store 分支把 `health.activeAlertTypes`（含围栏 APPROACH 告警类型）传入 `livestockHealthColor` 的 switch，未匹配类型走 default → danger 红色填充。health=NORMAL 的牲畜因「接近围栏」告警整圆变红（截图 B1/D1 可见），健康色通道被围栏告警挤占。属展示层映射问题，另立工单建议。
3. **轨迹弹层围栏覆盖层间歇性不渲染**：同一 v1.0.1-b918 会话中，14:33（B3）与 15:42/15:43（F1/F2，详情页路径）轨迹图内 v077 多边形+名称 chip+高德瓦片正常；15:00~15:51 多个会话的轨迹图仅灰底网格、无围栏多边形（`/api/v1/farms/1/fences` 均 200，响应体核对含 3 围栏真实 vertices）。触发条件未定位（与打开路径/时序相关），建议前端排查 fenceController 状态与 PolygonLayer 挂载时序。判定未受影响：F1/F2 已提供带围栏的 12-10 回放证据；E2 的围栏关系由概览适配图+坐标同一性佐证。
4. **环境变动记录**：当日他方回归测试在 test 环境动态建删数据——「回归-55-20261214b」围栏在 14:33 会话可见、约 15:0x 被删（A2 截图含其标签）；围栏 tab 出现站点级「回归-35-2026-12-14」（不在 `/fences` 围栏列表，属站点/区域）；概览存在 3 头无定位测试牲畜（XSS 文本测试数据）。本报告全部判定以截图时刻的 UI 状态+当时 API 复核为准。
5. **围栏颜色值异常**：`v077验证围栏1` 的 color="#2D"、`新环光网` color="#9A5F" 为非标准 hex（`#2D` 解析为 Color(45) 深藏青），概览/轨迹渲染呈深灰/暗紫而非预期围栏色板；建议数据修正或前端容错。

## 6. 结论与建议

- `REPRODUCED` 0 项、`NOT REPRODUCED` 4 项、`INCONCLUSIVE` 1 项（#75 木子2 同刻，根因指向 §5-1 接口截断，属数据层/契约层）。
- #72（概览围栏归属）：当前数据下未复现，两台牲畜 marker 均与所属围栏 `v077验证围栏1` 的服务端几何一致，且未被画入其他围栏。**未复现不等于关闭**：客户现场为多设备运动场景，建议以现场复测（多设备同时移动时的概览画面）作为关闭依据；另建议将 §5-2（marker 红色填充）与 §5-5（围栏色值）另立工单跟踪。
- #75（轨迹 vs marker 一致性）：同刻对比在数据新鲜侧（木子3）一致、12-10 回放一致，均未复现客户现象；木子2 因轨迹接口 100 行截断无法同刻对比（INCONCLUSIVE）。建议：先修 §5-1 截断（后端采样/分页），再在现场多设备运动场景复测后决定 #75 是否关闭。
- #73：不在本次范围，维持「现场复测」结论；补充数据事实见议题回帖。

## 7. 证据文件清单（evidence/72-75-ui-2026-12-14/）

A-overview-base.png, A2-overview-peek.png, B1-overview-38.png, B2-detail-38.png, B3-traj-38-trusted.png, B4-traj-38-raw.png, B5-overview-38-return.png, B6-overview-38-refresh.png, C1-overview-52.png, C5-overview-52-return.png, C6-overview-52-refresh.png, D1-overview-others.png, D1-aux-555-closeup.png, D1-aux-angus-closeup.png, D4-aux-others-fitted.png, D5-aux-555-fitted.png, D6-aux-angus-fitted.png, D7-aux-angus2-fitted.png, E1-overview-38.png, E1-aux-marker-closeup-38.png, E1-overview-52.png, E1-aux-overview-52-fitted.png, aux-52-cluster-fitted.png, aux-38-cluster-crop-1523.png, E2-aux-detail-38.png, E2-aux-detail-52.png, E2-traj-38-last.png, E2-traj-52-last.png, E3-traj-38-raw-last.png, E3-traj-52-raw-last.png, F1-traj-38-1210.png, F1-aux-traj-38-1210-last.png, F1-aux-traj-38-1210-raw.png, F2-traj-52-1210.png, F2-aux-traj-52-1210-last.png, F2-aux-traj-52-1210-raw.png, aux-52-fence-tab.png, aux-cluster-zoomed.png
