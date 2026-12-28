# 2026-12-28 疑似 bug 修复实施记录（T1 / T2 / T3）

> 分支 `fix/suspected-bugs-2026-12-28`（基于 master，单分支同时解决 T1/T2/T3 —— 用户 2026-12-28 裁决"单分支全量抢今天"）。T4（#16 评论）仅文案，无编码。
> 前置：根因见 [2026-12-28-suspected-bugs-root-cause.md](2026-12-28-suspected-bugs-root-cause.md)，方案/工单见同目录 `fix-design` 与 `tickets` 两份；证据与 SQL 原文在 `docs/testing/evidence/suspected-bugs-2026-12-28/`。

## 0. 用户裁决（2026-12-28）

- **T1**：A1（仅 HISTORICAL_REST 取样下界对"已完成且未失效标定会话"开例外，不改 effective_since 语义）＋ A2（UNCALIBRATED 且静态源为 CALIBRATION_SESSION 时按 e_static 分档）＋ A3（test 库回填 0fba38）。**355（0fb98f）按修复提示 v3 的 B2 处理**：解绑即冻结质量行为产品预期，不改码、不纳入重算（tickets 中补说明）。
- **T2**：方案 A 先到先得、±2 s 同坐标异源判重；**不清理存量 460 对**（只止血增长）。
- **T3**：STALE 并入"未定位"集合；空集合/0 头不得显示「全部已定位」，新增中英文 arb 键。
- **纪律**：#168 世界时语义不碰、不动设备端/代理、不改 TB/AP 抓取协议；Flyway 迁移为零（无 schema 改动）。

## 1. T1 实现

### 1.1 A1：绑定在会话之后时，历史 rest 取样下界回落到会话起点

- 文件：smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/quality/HistoricalRestQualityProvider.java
- 逻辑：estimate() 先按原逻辑取 trustStart 与采样下界；新增私有方法 completedSessionStartBeforeTrust(deviceId, trustStart, now) —— 读该设备最新一条 `COMPLETED` 且未失效的会话，经 CalibrationProperties.getSessionValidityDays() 判新鲜（endedAt 晚于 `now - validityDays`）、eP90M 非空、且 startedAt.isBefore(trustStart) 时返回 startedAt；此时 from = TrustStartPolicy.sampleWindowFrom(now.minus(LOOKBACK), sessionStart)（仍受 30 天 lookback 下限约束）。**不写 `effective_since`**，不改变信任起点语义与失效/重算触发链；只作用于 estimate 路径，candidates() 保持原豁免。
- 效果（test 库推演）：0fba38（328）会话 2026-12-22 01:34:28Z 开始、11:18:47Z 结束，绑定（effective_since=12-23 01:26:23Z）在会话之后；改后下界回到 max(now-30d, 12-22 01:34:28Z)，4 个合格窗（7/11/17/11 帧）进入估计 → 不再回退 DEFAULT。
- 构造参数：新增 `DeviceCalibrationSessionRepository` 与 `CalibrationProperties`（与 `StaticErrorResolver` 共用同一新鲜度权威）。

### 1.2 A2：告警置信度识别"已完成的静态标定"

- 文件：smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java（confidence 方法）
- 逻辑：新增 useSessionStatic 判定 —— `deviceConfidence == UNCALIBRATED`、estimate.eStaticM != null、estimate.staticSource == CALIBRATION_SESSION 三者同时成立时，不再直接判 LOW；改用 `e_static` 与围栏 buffer 的既有比例分档（e ≥ d → LOW；e ≥ 0.5d → MARGINAL；否则 OK；小围栏 OK→MARGINAL 规则不变）。staticSource 为 `MODEL_DEFAULT`/`CALIBRATION_POINT` 或为空时仍走原 UNCALIBRATED→LOW 规则。
- 影响：328 这类"质量行仍是 DEFAULT/UNCALIBRATED、但静态层已有 CALIBRATION_SESSION"的设备，告警 confidence 反映真实静态精度；qualitySource 仍由 source 映射（DEFAULT/HISTORICAL/REPORTED），文案键不变。

### 1.3 A3：手工同步重算管理端点（实测 A6 不触发重算）

- 发现：CalibrationLifecycleAdminService.setTrustStart 只写 `effective_since` 并写审计，**不触发同步重算**（注释明确交给 nightly 03:20 UTC 任务或会话结束重算）；原设计文档"setTrustStart 内含重算"与代码事实不符。回填若不补这一步，持久化质量行不会立即变化，验收会误判。
- 新增：CalibrationLifecycleAdminService.RecomputeResult 记录 + @Transactional public RecomputeResult recompute(Long deviceId, String operator, Long operatorId)：校验设备存在与 operator，调用 DeviceGpsQualityRecomputeService.recompute(deviceId)，写审计动作 `GPS_QUALITY_RECOMPUTED`（details 含各层字段），返回持久化行各层字段 + effectiveSince。
- 新增端点：smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/admin/CalibrationLifecycleAdminController.java 的 `POST /api/v1/admin/devices/{deviceId}/calibration/recompute`，body `{"operator": "调用者与原因留痕"}`，`PLATFORM_ADMIN` 权限校验与既有 set-trust-start 同款；幂等，可重复调用。
- 回填顺序（test 环境，merge+部署后）：先 `PUT /api/v1/admin/devices/{deviceId}/calibration/trust-start`（A3 期望起点，或使用接口语义把 effective_since 设为会话起点），再 `POST /api/v1/admin/devices/{deviceId}/calibration/recompute`；SQL 复核 `device_gps_quality`（source/confidence/e_p95/e_static_source/rest_sample_count/window_start）与围栏告警 confidence。回填前旧值已记录在证据目录。

## 2. T2 实现（gps_logs 跨源去重）

- 主收敛点：smart-livestock-server/src/main/java/com/smartlivestock/iot/application/GpsLogApplicationService.java 的 logGps。入库前，当 source 属于双轨源（`THINGSBOARD` / `AGENTIC_PLATFORM`）时查询同设备 ±2 s 内、**另一源**、坐标全等的既有行；命中则不入库、不发 `GpsLogUpdatedEvent`（下游围栏/运动/质量统计只见一帧），返回 null，并累加 crossSourceDuplicatesDropped（有 getter 可观测）；命中前写 debug 日志。
- 窗口可配：smartlivestock.iot.gps-cross-source-dedup-window-seconds（默认 2 s）。
- 仓库：`GpsLogRepository` / `JpaGpsLogRepositoryImpl` / `SpringDataGpsLogRepository` 新增 existsCrossSourceNearDuplicate 与 JPQL countCrossSourceNearDuplicates（deviceId + recordedAt BETWEEN + source IN ('THINGSBOARD','AGENTIC_PLATFORM') + source <> :source + latitude/longitude 等值），走既有 `idx_gps_logs_device_time` 索引；`MANUAL_IMPORT` / `DATAGEN` 既不参与也不被抑制。
- 语义：先到先得（不区分源优先级），不区分毫秒/整秒；无 schema 改动、无存量清理。
- 注释/规格同步：`TelemetryDedupApplicationService` 类注释补"GPS 路径自 2026-12-28 起在 `GpsLogApplicationService` 跨源去重，gps_logs 一帧一行；tb-rest 遥测双轨双写保持原设计"。
- 残留风险（记入 tickets）：并发任务下两源在查询后同时入库的窄竞态（节拍 30 s、两链错位 0.1–4 s，实际概率低）；同秒真实双帧（设备通常 30 s 节拍）不在本次范围。

## 3. T3 实现（web 地图首帧避让 + 定位状态文案）

- 首帧取景：Mobile/mobile_app/lib/features/pages/ranch_page.dart 的 `_centerOnFarmOnce` 中 CameraFit.bounds padding 由 EdgeInsets.all(48) 改为 EdgeInsets.fromLTRB(48, 48, 48, min(_sheetOcclusionHeight(context) + 16, 屏高/2))，与 `_fitCameraToFence` / `_restoreFarmCamera` 的底部避让规则对齐；clamp 防止极端弹层高度把取景压扁。默认 snap=1（40% 屏高）时，1440×900 下标记不再落到弹层遮挡区。
- 未定位集合：signalNoPositionCodes 除"位置为 null / freshness=missing"外，**纳入 freshness=stale**；围栏页 tile 副文案改为 noPositionCodes 非空 → 既有 `fenceTileLivestockSubGps` 计数；为空且 `totalLivestock > 0` → 「全部已定位」（success 色）；为空且 0 头 → **新增键 `fenceTileLivestockSubNoSignal`**「定位数据未就绪」（中性色）。中英 arb 同步 + `flutter gen-l10n` 重新生成。
- 未改动：marker 绘制与信号接口；DELAYED（≤600 s）仍算已定位（与产品口径一致）。

## 4. 单测与验证

- 新增/调整单测：
  - `HistoricalRestQualityProviderTest`：新增"较早的已完成会话作为下界"与"过期会话不拉低下界"两用例；provider 构造切 7 参（注入 session 仓库与 `CalibrationProperties`）。
  - `DeviceGpsQualityRecomputeServiceTest`：同步 provider 构造参数。
  - `ThreeLevelFenceAlertEngineTest`：新增"UNCALIBRATED + CALIBRATION_SESSION 静态 e 落 OK 档"与"落 MARGINAL 档"两用例；保留"MODEL_DEFAULT 仍 LOW"用例。
  - `CalibrationLifecycleAdminServiceTest`：新增 `Recompute` 嵌套组（成功返回各层 + 审计、缺 operator 400、未知设备 404）。
  - `GpsLogApplicationServiceTest`：新增跨源同帧丢弃（不 save/不发事件/counter+1）、首到入库发事件、MANUAL_IMPORT 不参与去重三用例。
- 实际执行（记录以命令输出为准）：
  - 见本会话交付消息中的 ./scripts/precheck-ci.sh 结果与 `flutter analyze` 结果；单类回归见下述"验证日志"节（如无输出即当时未留存则重跑补齐）。

## 4b. 第三轮 QA 复查补充（2026-12-28 16:15 时点，报告 `/Volumes/DEV/tmp/lvs-ev/afternoon-delta-round3-2026-12-28.md`）

- 0fba38（328）的 G1「低置信」在 16:02 新告警 12728 已自然变为 MARGINAL / HISTORICAL（界面「置信边缘」）；机制是引擎每次实时调用 AutoDeviceQualityProvider.estimate() 重算，随今日 35 帧 GPS 在 08:02 UTC 首次凑出绑定后合格 rest 窗而翻层，非代码/数据面变更所致，也不是本次修复的效果。
- 看板/管理端读持久化行 `device_gps_quality`，该行仍是 12-23 的 DEFAULT 快照，直到次日 03:20 UTC 定时重算才会翻；故 **A3 回填执行时若发现 328 行已为 HISTORICAL_REST，属 cron 自愈预期，照常记录前后值即可**。A1/A2 的价值在遥测稀疏/设备停用、新窗攒不起来仍卡 DEFAULT 的场景（A2 让告警置信度在该场景下按已完成的静态标定分档）。
- 其余对账无异常：今日累计 18 行告警、第四波 15:38–16:02 新增 5 行 ACTIVE；总览/工作台计数与 DB 一致；T2 双源重复继续增长（方案 A 落地前既有趋势）。

## 5. 待用户/运维动作（合并与部署后）

1. 用户合并 MR 后，执行 dev + test 部署（前端先 Mobile/mobile_app/build_web.sh，随后 cd smart-livestock-server && ./scripts/deploy.sh dev 与 ./scripts/deploy.sh test）。
2. test 环境 A3 回填（328 / 0fba38）：set-trust-start 到会话起点 → recompute → SQL 复核 + 浏览器复走默认视图与围栏页截图。
3. QA 17:00 后按 tickets 的复验步骤关闭 T1/T2/T3；主 TODO #44 勾销。
4. 355（0fb98f）按 B2 口径在 tickets 中注明"解绑冻结为预期"，不纳入本次回填。

## 6. 验证日志与收尾（2026-12-28 晚）

- 预检：`./scripts/precheck-ci.sh` 全绿（后端全量单测 0 失败；flutter analyze 66 条既有 info；Flutter 全量测试 1375 通过 4 跳过；日志 `/tmp/precheck-2026-12-28.log`）。预检跑在分支 `fix/suspected-bugs-2026-12-28`，内容与合入 master 一致。
- 合并与 follow-up：MR !162 → master 422b2eb0；T3 复测发现仅改底部留白不够，追加 MR !163（5e5e5ae9：首帧取景 bounds 纳入牲畜标记点 + tickets 轮次修订）→ master e55bce7c。
- 部署：dev（19443）与 test（18443）均重新构建前端并部署；两侧 nginx 容器内 main.dart.js md5 与本地一致（12acbdaf2efc3e5bf3d45350cda5c142）；种子账号登录 200。部署脚本末尾的前端入口探针两次均报 502，均为 app 启动窗口瞬时态（AGENTS #23），等待约 20–25 s 后登录 200、md5 双验通过。
- T1 A3 回填（test，设备 328 / 0fba38）：先 `PUT /api/v1/admin/devices/{deviceId}/calibration/trust-start`（deviceId=328，since `2026-12-22T01:43:38.441961Z`）→ 再 `POST /api/v1/admin/devices/{deviceId}/calibration/recompute`（deviceId=328），均 200。回填前 device_gps_quality：DEFAULT / UNCALIBRATED / e_p95=30 / e_static=9.73 / e_static_source=CALIBRATION_SESSION / effective_since=2026-12-23 01:26:23.511368Z。回填后：HISTORICAL_REST / LOW / e_p50=11.01 / e_p95=27.49 / e_static=9.73 / sample_count=27 / rest_sample_count=13 / effective_since=window_start=2026-12-22 01:43:38.441961Z，updated 2026-12-28 09:24:34.63Z；355（0fb98f）保持 DEFAULT 未动（B2 解冻预期）。审计：audit_logs id 285 CALIBRATION_TRUST_START_SET、id 286 GPS_QUALITY_RECOMPUTED。回填后最新告警 12728 为 MARGINAL / HISTORICAL（与引擎实时自愈口径一致）。
- T2 部署验证（test）：新代码自 test app 重启（2026-12-28 09:23:40Z）生效；至复查时 gps_logs 新增 286 行（17 台设备），跨源 ±5 s 同坐标近邻对新增 0（部署前 7 天累计 460 对）。证据 `docs/testing/evidence/suspected-bugs-2026-12-28/t2-postdeploy-verify.out`。
- T3 浏览器复测（test，1440×900，owner）：MR !162 单独上线时 6 个标记 top 486–518，仍在弹层（顶约 466–470）下方；MR !163 上线后复测 6 个可见标记 top 378–436，全部位于弹层上方可见区；2 个 STALE 信号不渲染地图标记，围栏页在养 tile 显示 `fenceTileLivestockSubGps` 计数文案「含 {n} 头无GPS」（数据老化后 8 头均 stale），未再出现「全部已定位」误报。证据 `t3-deployed-recheck-after-mr163.out`、`t3-deployed-default-view-markers-visible-after-mr163.png`、`t3-deployed-fence-tab-no-position-after-mr163.png`。
- 遗留：T4（上行空档）本次未处理（用户裁决本次只修 T1/T2/T3）；T2 并发窄竞态已记录于 tickets。主 TODO #44 于 2026-12-28 勾销。

## 7. 独立复核与二次核对（2026-12-28 19:55 / 20:00）

> 复核报告：`/Volumes/DEV/tmp/lvs-ev/dsh-fix-completion-review-2026-12-28.md`（只读独立复核，证据自采 git / test 库 SQL / 容器 / CDP UI）；结论：**报告采信，关键断言全部独立复核通过**。复核后我方于 20:00 做二次采样，结论一致，无需改码。

### 7.1 复核通过项（摘要）

- 三笔合并均在 origin/master：!162 → 422b2eb0、!163 → e55bce7c、!164 → 46e13fc5。
- dev/test 两侧 nginx 容器 main.dart.js md5 = 12acbdaf2efc3e5bf3d45350cda5c142。
- 328（0fba38）回填后行逐字段一致：HISTORICAL_REST / LOW、e_p95 27.49、e_p50 11.01、sample 27 / rest 13、effective_since 2026-12-22 01:43:38.441961Z（updated 09:24:34Z）；355（0fb98f）保持 DEFAULT/UNCALIBRATED 未动。
- 管理端端点 `POST /api/v1/admin/devices/{deviceId}/calibration/recompute` 在 master 存在。
- T2：复核时（约 19:55）自 09:23:40Z 起 530 新行 / 20 设备；我方 20:00 再查：**565 行 / 20 设备**，跨源 ±5 s 同坐标近邻对 **0**。
- T3：master 上首帧取景三处 `_sheetOcclusionHeight(context) + 16` 与 !163 的牲畜点 bounds 合入；test 实测（1600×757）6 个标记 top 307–350（底沿 382），弹层标签行 409 / 表头 465，无重叠；新文案 `fenceTileLivestockSubGps` / `fenceTileLivestockSubNoSignal` 已上线。
- A2：12737（牲畜 118）FENCE_BREACH = MARGINAL / HISTORICAL（09:32 UTC，部署后首行）；我方复查 12738（117）OK / HISTORICAL、12739（111）MARGINAL / HISTORICAL。

### 7.2 补充观察（给 QA 的复验提示）

1. **质量行 LOW ≠ 修复失败**：328 回填后 `device_gps_quality.confidence=LOW`（HISTORICAL_REST 源下 e_p95 27.49 仍偏大）属正常；看修复是否生效看 `source=HISTORICAL_REST` 与告警行置信标签——12737 已是「置信边缘」`fenceConfidenceMarginal`，不再是「低置信」`fenceConfidenceLow`。
2. **T4 上行空档已显形**：11:23 UTC 起 12740 / 12741 / 12742 为 DEVICE_OFFLINE，分别对应牲畜 115（EUI 尾号 `0fb992`）、116（EUI 尾号 `126572`）、112（EUI 尾号 `0fb98e`）；8 头牲畜定位全部 STALE，围栏页显示「含 {n} 头无GPS」（`fenceTileLivestockSubGps` 模板代入 n=8 后的渲染文案）属正常渲染，不是回归；T4 已另立 #173。
3. **复核“未复核项”已补核**：precheck 全量日志在案（`/tmp/precheck-2026-12-28.log` 结尾 `🟢 预检全绿，与 CI 行为一致，可以 push。`，503391 字节，17:18）；dev/test 种子账号登录 20:00 重新探测均 200。

### 7.3 工单与收尾（2026-12-28 20:05）

- T1 → #170（closed，resolution::fixed）；T2 → #171（closed，resolution::fixed）；T3 → #172（closed，resolution::fixed）；T4 → #173（open，待设备/硬件侧核查）。各单均已写入关闭/复验注释，草稿与工单号对照见 [2026-12-28-suspected-bugs-tickets.md](2026-12-28-suspected-bugs-tickets.md)。
