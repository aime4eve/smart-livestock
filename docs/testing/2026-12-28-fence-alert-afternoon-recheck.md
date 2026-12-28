# 2026-12-28 围栏告警下午复采（QA 验证进行中 · test 环境增量报告)

**任务**：QA 围栏验证持续进行中，按用户要求基于 test 环境当前状态对四段（采集/治理/引擎/界面）再做一轮核查。本文是[上午核验报告](2026-12-28-fence-alert-live-verification.md)的**增量**：只写与上午基线的差异与新证据，未变项不再重复。
**环境**：test（172.22.1.123:18443，web 同构建走查 + 只读 SQL）。**全程只读**：不造数、不改库、不动设备。
**设备映射**（EUI 后 6 位 = device id = 牲畜）：`0fb9fb`=379=117、`0fba38`=328=118、`0fb992`=306=115、`1264f9`=511=111；对照 `0fb98e`=512=112、`126572`=514=116。
**时区声明**：psql 会话 UTC（`now()`=2026-12-28 04:29:26 UTC），北京时间=UTC+8。下文 SQL 结果保持 UTC，行文时间用北京。
**观测窗**：约 12:05–12:29 北京（04:05–04:29 UTC）。web 会话含一次整页 reload。

## 结论速览（对上午基线的差异）

| 层 | 判定 | 相对上午的变化 |
| --- | --- | --- |
| ① 采集 | 正常回传，G2 持续 | 6 台设备 12:20–12:24(北京) 仍在回传栏内定位；379 双源重复**未停**（90 分钟内新增 5 对，间隔 0.4–0.7s） |
| ② 治理 | G1 持续且已上界面 | 328 质量分层仍 UNCALIBRATED/DEFAULT，且在告警列表以「低置信」标签直接可见（fenceConfidenceLow） |
| ③ 引擎 | 新一波 FENCE_APPROACH 全部正确 | 11:23–12:01(北京) fence 63 上 7 条接近告警：5 条 ACTIVE、2 条被 QA 忽略；几何独立验算与引擎边距一致；抑制生命周期（#37）再闭环两轮 |
| ④ 界面 | 数字全部对上；**O1 升级为 web 确认 bug** | 概览 5/0/0、工作台 现场巡检 5、今日已处理 9（14 行→9 组口径闭合）、详情北京时间正确；地图零牲畜标记在"数据前提全部满足"下复现 |

**环境未变**：test 容器仍为 12-26 构建（c9ffb30e 时代），上午合入 master 的 4 个 MR（!154–!157）未部署——本报告全部结论针对**当前部署版**；已核对标记渲染相关前后端代码在部署版与 master 一致（见 O1 节）。

## ③ 新一波接近告警（QA 物理驱赶牛群靠近边界）

自然事件（非脚本、非造数）：牛群 11:23 起向 fence 63（高速旁边安全预警）南缘靠近，触发一波 FENCE_APPROACH：

| 告警 | 牲畜(device) | 创建(北京) | 当前状态 | 边距(引擎 message_args) |
| --- | --- | --- | --- | --- |
| 12717 | 固26572(514/`126572`) | 11:40 | ACTIVE | 45 米 |
| 12718 | 固fb992(306/`0fb992`) | 11:44 | ACTIVE | 43 米 |
| 12719 | 胡-fb9fb(379/`0fb9fb`) | 11:50 | ACTIVE | 41 米 |
| 12720 | 胡-fba38(328/`0fba38`) | 11:52 | ACTIVE | 44 米 |
| 12721 | 木子-64f9(511/`1264f9`) | 12:01 | ACTIVE | 14 米 |
| 12715 | 木子-b98e(512/`0fb98e`) | 11:24 创建 | DISMISSED 11:24（QA） | — |
| 12716 | 木子-64f9(511) | 11:45 创建 | DISMISSED 11:45（QA） | — |

- **几何独立验算吻合**：告警帧位置均在栏内 41–45 米（111 最近 14 米），与本机射线法+边距计算一致（误差 ≤0.2 米，与上午方法同）。
- **#37 抑制生命周期再实证两轮**：12715(112)、12716(111) 被 QA 忽略后各建抑制（alert_suppressions 行 8/9），牲畜回栏安全区后 FENCE_BACK_TO_SAFE 自动清抑制（11:43 / 11:49），111 再接近 → 12:01 重建 12721。忽略→不重建→回栏清静默→再接近可重建，全链路与上午 12713/12714 实证一致。
- 112 无新告警：其 11:43 定位距南缘约 70 米，在 50 米缓冲带外，不触发——引擎判定与几何一致。

## ④ 界面对账（web，owner 账号，8 张截图留证）

| 检查点 | 界面显示 | 库内对账 | 判定 |
| --- | --- | --- | --- |
| 概览-当前告警（reload 后） | 共 5 起；围栏 5（接近 5/刚离开 0/远离 0）；健康 0；设备 0；8/8 只健康 | farm1 ACTIVE 恰 5 条（12717–12721） | ✓ |
| 工作台三桶 | 立即处置 0 / 现场巡检 5 / 持续观察 0；5 当前告警 · 5 未读 | 5 条 ACTIVE 全为 WARNING 级接近告警 → 现场巡检桶；read_status 无已读 | ✓ |
| 今日已处理 | 9 · 今日关单 | 今日已解决 14 行 → **9 个资产组**：6 牲畜组（111/112/115/116/117/118，同牲畜跨告警类型并组）+ 3 设备组（LINK_QUALITY 12682/12698/12710 分属 328/512/379）。上午 12 行→9 组、下午 14 行→仍 9 组，组键口径（AlertWorkbenchService groupKey=kind:assetId:active|resolved）完全闭合 | ✓ |
| 告警列表 5 行 | 牲畜码 · 11:40–12:01(北京) · 距边界 45/43/41/44/14 米 · 全部未读 | 与 alerts 表逐条一致 | ✓ |
| 置信标签 | 胡-fba38 行「低置信」（fenceConfidenceLow）；木子-64f9 行「置信边缘」（fenceConfidenceMarginal） | 328 UNCALIBRATED/DEFAULT、511 LOW——**G1 已从数据层问题显性为界面可见** | ✓（标签本身正确反映质量层） |
| 详情弹层（12720） | 发生 12-28 11:52；生命周期 规则引擎触发告警→活跃；距边界 44 米；按钮 准确/误报/不确定/牛详情/轨迹/标记已读/处理 全挂载 | created_at 03:52 UTC +8=11:52 ✓ | ✓ 北京时间正确，web 端无 #168 世界时问题 |

## O1 升级：web 地图零牲畜标记 → 确认为 bug（上午为"待真机判别"）

> **⚠️ 勘误（2026-12-28 晚，T3 根因定案 + 修复复验后）**：本节"定 bug"的结论成立，但第 4/5 条的机制证据与假设**已被推翻**：
>
> 1. 第 4 条"flt-semantics 树中牲畜码节点 0 个"是**本会话扫描脚本的过滤伪零**——扫描时自加了 y<440 的区域过滤，而标记实际渲染在 y≈554–571（弹层遮挡区内），一直在渲染树内。部署版（12-26 构建）几何复核：默认视口 6 个标记 32×32 全部命中，弹层顶约 y=460，拖拽弹层下落后标记簇即露出（证据 docs/testing/evidence/suspected-bugs-2026-12-28/ 下 t3-deployed-default-view-markers-occluded.png、t3-deployed-sheet-collapsed-markers-visible.png、t3-deployed-recheck.out）。
> 2. 第 5 条"signal store 有 positions 但 signals 为空"的假设**不成立**——真因是首帧取景（`_centerOnFarmOnce`）padding 只按围栏边界等距留白、未避让底部弹层（约 40% 屏高），把牲畜标记框进了遮挡区；「全部已定位」（fenceTileLivestockSubOk）空集合误报是独立的第二处缺陷，两者在 root-cause 报告分别定案为 T3。
> 3. 机制正本以 docs/testing/2026-12-28-suspected-bugs-root-cause.md T3 节与修复实施（!162 取景避让 + STALE/空集合文案 guard，!163 牲畜标记入取景 bounds）为准；修复后 test 部署版实测（1600×757）6 标记 top 307–350、底沿 382，弹层标签行 409——全部可见无重叠（复核记录见 docs/testing/2026-12-28-suspected-bugs-fix-implementation.md §7）。
>
> 以下原文保留作审计轨迹，阅读时以上述勘误为准。

上午定位：地图不画牲畜标记，但设备新鲜定位存在，待判 bug 或设计。下午做了判别性核查，**web 侧证据链闭合**：

1. **数据前提全部满足**（03:43–04:24 UTC 实测）：
   - `livestock_location_snapshots`：6 头全有快照，最新 04:20–04:22 UTC（观测前约 7 分钟，FRESH）；
   - `livestock.last_latitude/last_longitude`：6 头全非空（03:43–04:13 UTC 更新）；
   - `installations`：6 头各有 status=ACTIVE、device_type=TRACKER 设备（removed_at 空）。
2. **后端两条出数路径都会给标记**：overview 的 livestockMarkers（trackedLivestock=6，坐标非空过滤通过）；signals 快照位置（locationFreshness 最差 STALE）。
3. **前端门控逐条应通过**：signal 分支要求 signal 非空且 freshness≠MISSING；回退分支画 overview 标记；透明度最低 0.45（STALE 仍可见）。部署版（c9ffb30e）与 master 该段代码一致，非版本差。
4. **实际渲染 0 个**：同一 MarkerLayer 内围栏名称气泡正常渲染（1228新增区域、高速旁边安全预警均可见），牲畜标记 0 个；flt-semantics 树中牲畜码节点在地图区 0 个；reload 后等 5 秒复测同样 0 个（pm-01/pm-02）。
5. **最佳吻合假设（待 T3 代码级定案）**：signal store 持有 positions 但 livestock signals 为空——每条 position 在 `ranch_page.dart:483-486` 因 signal==null 被跳过；而围栏页「全部已定位」（fenceTileLivestockSubOk）的统计在 signals 集合为空时遍历空集合、误报正常（`ranch_fence_tab.dart:175-179` + `ranch_page.dart:368-373`）。旁证：signals/map 轮询 cursor 冻结（69757:179736:128 连续多秒无新帧）。
6. 代码指针（供 T3/dsh 根因排查直接使用）：`Mobile/mobile_app/lib/features/pages/ranch_page.dart:479-486`（门控）、`Mobile/mobile_app/lib/core/sync/signal_models.dart:296-307`（fromJson 缺 freshness 键默认 MISSING）、`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:175-179`（空集合误报已定位）、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/RanchOverviewApplicationService.java:91-103`（TRACKER 过滤）、`smart-livestock-server/src/main/java/com/smartlivestock/ranch/infrastructure/acl/IoTQueryPortImpl.java:109-139`（安装关联）。

结论：**web 端该画没画，定 bug**（真机 App 是否同病仍待 QA 核对——若真机有标记则为 web 独有）。已并入 dsh 委托任务 T3 的输入。

## 疑似 bug / 待裁决清单（更新版）

1. ~~DRIFT 吞真实出栏~~（已排除，见上午报告）。
2. **G1**：328（`0fba38`）标定 COMPLETED 未传导质量分层——持续存在，且已在告警列表显性为低置信标签。
3. **G2**：379（`0fb9fb`）双源重复帧——持续发生（90 分钟 5 对新重复），dsh T2 输入。
4. **O1（已定案，机制勘误）**：web 地图默认视图看不到牲畜标记——bug 定性成立，机制勘误为**弹层遮挡 + 首帧取景未避让**（原"零渲染/信号库为空"假设已推翻，见 O1 节勘误）；已由 !162/!163 修复并在 test 复验可见（#172 关闭），真机核对仍待 QA。
5. **#16**：上行稀疏（硬件侧既有单）——本轮回传正常段供新证。
6. O2 #168 世界时：web 端再次核验（列表+详情）无问题；真机复验仍待 QA。

## 证据

- SQL：`docs/testing/evidence/fence-alert-live-verification-2026-12-28/q20–q25.sql`（波次告警、围栏归属、抑制状态、今日已解决明细、重复帧、最终快照）。
- 截图：同目录 `pm-01-reload.png`（reload 后概览）、`pm-02-map-late.png`（等 5s 后地图，围栏可见/标记为零）、`pm-03-fence-tab.png`（围栏页 在养 8 · 全部已定位）、`pm-04-alert-tab.png`（工作台瓷砖）、`pm-05-inspect-list.png`、`pm-06-workbench.png`（告警中心 5 行列表）、`pm-07-detail.png`（12720 详情）、`pm-08-evidence.png`（生命周期与按钮）。
- 环境：psql `now()`=2026-12-28 04:29:26 UTC；web 走查会话与之同窗。
