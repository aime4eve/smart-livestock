# 评审意见：三级围栏预警与围栏空间层次 · 设计规格

| 项 | 值 |
| --- | --- |
| 评审对象 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` v1.0 |
| 上游 | GitLab smart-livestock#78（含 note 3308 / note 3323 决策清单） |
| 评审日期 | 2026-12-07 |
| 结论 | **修订后通过**：决策追溯完整、口径与 #78 20 项勾选一致；存在 1 个 blocker（状态机转换缺口）、4 个 high、若干中低项，修完即可进入 plan 阶段。不写代码。 |
| 用语声明 | 本文引号内均为**规格用语或代码标识，非界面文案**（AGENTS.md §7 界面名词纪律）；v1.0 意见的落实情况见文末“复审（v1.1）”第 1 节。 |

## 事实核对（已独立验证）

- `GpsLogEventConsumer.java:241` `insideAny` / `:265` 全局短路恢复——引用属实。
- `FenceBreachDetector.java:33-36` `isApproaching` 用 `containsBuffer && !contains` 旧口径——引用属实。
- `FenceBreachDetectorTest.java:96` `shouldNotDetectApproachWhenInsideFence`——引用属实，§9.2 已计划按新口径更新。
- 决策表 D1–D9 与 note 3323 汇总逐项一致，无漏项、无改写。

## Blocker

### B1. §4.4 状态机缺 SAFE → JUST_LEFT / SAFE → FAR 转换（漏报）

状态机表只覆盖 `APPROACHING → JUST_LEFT`、`JUST_LEFT → FAR` 两条进入栏外的路径。但牲畜上一帧 `s ≤ -D`（SAFE，栏内深处）、下一帧直接落在栏外（`0 < s < D` 或 `s ≥ D`）是完全可能的：上报间隔 30 分钟 + 动物走出 D 带、运输、GPS 跳变。按当前表，这两条转换无规则，**“刚离开”“已经远离”静默丢失**——恰是本议题要报的核心场景。低频上报（30 分钟）正是 D5 场景的常态，这不是边角。

**要求**：补全转换表——
- `SAFE → JUST_LEFT`：创建 JUST_LEFT（跳过了 APPROACHING）；
- `SAFE → FAR`：创建 FAR；
- `APPROACHING → FAR`：当前表也没写（从接近带直接跳到远处），需补：恢复 APPROACHING、创建 FAR。
并补对应单测用例（§10.1 状态机用例同步扩充）。

## High

### H1. home site boundary 的三级告警与 §4.5 聚合告警重复

boundary 围栏自身也走 §4.4 状态机：牲畜出 home boundary 会先触发 boundary 的 `JUST_LEFT`（WARNING），随后 §4.5 又触发 `SITE_TRANSFER`/`CROSS_SITE_ANOMALY`/`ESCAPE`。同一事件两个告警，用户会看到成对噪声。**要求**：明确 boundary 围栏的 FAR 与聚合判定（ESCAPE 等）的归并规则——建议 boundary 不单独发 JUST_LEFT/FAR（或 FAR=ESCAPE 只发一条），并在 §4.4/§4.5 写明去重归属。

### H2. feature flag 与“取消全局短路”的矛盾

§4.4 要求取消 `GpsLogEventConsumer.java:265` 全局短路，§9.3 又设 `LEGACY | THREE_LEVEL` 灰度。若 flag=LEGACY 时保留短路，则代码里两套状态推进并存，改动面和回归风险大增；若 flag 只控制告警分级不控制短路取消，应写明。**要求**：定义 flag 的精确作用点（建议：只切换告警判定引擎入口，短路取消属 THREE_LEVEL 引擎内部行为，LEGACY 路径零改动），并说明灰度期间双引擎对同一 `alerts` 表的写隔离（phase 字段在 LEGACY 下的取值）。

### H3. `sites` 停用/删除的级联语义未定义

§5.1 有“停用场区”，API 是 `DELETE /api/v1/sites/{siteId}`（说明写"编辑/停用"）。未定义：site 停用后其下 boundary/zone 围栏、`livestock.site_id`、`site_adjacency` 如何处理；`uq_sites_farm_name` 只约束 ACTIVE，停用后同名重建可行，但旧围栏 `site_id` 悬挂在 DISABLED site 上时告警引擎是否忽略该 site 的围栏。**要求**：补停用级联规则（建议：停用即同时停用其围栏的告警参与、牲畜 site_id 置空并提示重分配）。

### H4. `site_adjacency` 缺同 farm 约束

`site_a_id`/`site_b_id` 只有 FK 与 `site_a_id < site_b_id`，没有“两 site 必须同属一个 farm”的 CHECK/触发。API 允许传任意 farm 的 site 对，跨牧场配对会静默生效并污染转移判定。**要求**：迁移里加约束（CHECK 无法跨行取值，可用触发器或应用层强校验 + 集成测试覆盖），`farm_id` 冗余列与 `sites.farm_id` 一致性校验也要写明。

## Medium

- **M1**：§3.2 `alerts` 的 phase/confidence/quality_source CHECK 约束只写在注释里，Flyway 落库时必须真建 CHECK（lessons #19：约束脱测）；`device_gps_quality`/`alert_feedback`/`stationary_feedback` 的 verdict/confidence/source 同理，逐个列 CHECK。
- **M2**：alert“恢复”的落库模型未定义——同一 Alert + phase 是 reopen（清 resolved_at）还是结束旧记录、新建下一条？与“同一 `(livestock, fence, phase)` 不重复创建 active 告警”如何共存需一段明确的状态生命周期描述（active/resolved 字段、时间线）。
- **M3**：置信分档顺序未写明：`E ≥ D` 与 `E ≥ 0.5D` 都命中时取 LOW——建议按“先判 LOW 后判 MARGINAL”写死为判定顺序。
- **M4**：§9.1“按当前可信位置回填 `livestock.site_id`”中“当前可信位置”无定义（最近 N 天 median fix？E 门槛？无位置留空的判定窗口）。plan 阶段要落成可执行规则。
- **M5**：两套置信词汇并存：`device_gps_quality.confidence`（HIGH/MEDIUM/LOW/UNCALIBRATED）与 `alerts.confidence`（OK/MARGINAL/LOW）。功能不同但语义相近，UI 与 API 文档需明确区分，避免前端映射出错。
- **M6**：`stationary_feedback` 无 `(device_id, window_start, window_end, user_id)` 去重，窗口边界由谁定（后端生成候选窗口还是前端自由填）未说明——建议后端生成候选窗口、按窗口幂等。

## Low

- **L1**：`DELETE /api/v1/sites/{siteId}` 实为停用（软操作），建议改 `PUT /api/v1/sites/{siteId}/status` 或文档注明 DELETE 即 disable，避免 REST 语义误导前端真删。
- **L2**：§5.1 boundary 重叠只有"提示"没有禁止；两个 boundary 重叠时 §4.5 归属判定会产生歧义（同时在两个 site 内）。至少写明歧义时的裁决（面积最小/最近 home site）。
- **L3**：§4.3 小围栏 UI 提示文案与 §10 验收均需挂 i18n 键（AGENTS.md §4.1），plan 中补 key 清单。
- **L4**：`device_gps_quality.e_p95_m NUMERIC(8,2)` 上限约 99 万米无实际风险，但 `snr_median NUMERIC(4,1)` 上限 999.9 需确认口径（dB 值不会超，写入注释即可）。
- **L5**：§10.4 建议补充：逐 fix 判定的 fences 集合定义（site 内 sub + home boundary + 相邻 boundary？还是 farm 全量）——围栏多时这是性能主变量，判定范围本身要有边界。

## 做得好的（保持）

1. 决策追溯表与 #78 note 3323 完全对齐，无私自改口径。
2. D1“所画即所判”（渲染带 ≡ 判定带）与 NIX-412 单一几何源一致。
3. 退出归因（§4.4 只推进真正离开的围栏）避免了全牧场扇出，是对 note 3308 第 5 节的正确落地。
4. 兼容策略（type 不变 + phase 增量 + 前端回退）风险可控。
5. 开放项 §12 对 D5-4、相邻配置冷启动、告警量放大的预警务实。

## 后续

按本意见修订 v1.1 后，再出实施计划 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`；编码仍待用户批准（AGENTS.md 硬性规则）。

---

# 复审（v1.1，2026-12-07 第二轮）

| 项 | 值 |
| --- | --- |
| 评审对象 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` v1.1（675 行） |
| 结论 | **修订后通过（第二轮）**：v1.0 的 16 项意见全部落实（逐项独立复核见下节，不采信 §14 自述）。但 v1.1 把“取消全局短路 + 逐围栏状态机”写实后，暴露出 3 个新的 high（N1 与现有 MovementState 门控/冷启动的衔接、N2 无 boundary 牧场每条 fix 都是 ESCAPE——dev 现网全部命中、N3 聚合告警 phase 与 boundary 状态硬绑）、9 个 medium、8 个 low。v1.2 关闭 N1–N3 与 N4–N12 后可进 plan。不写代码。 |
| 用语声明 | 本文引号内均为**规格用语或代码标识，非界面文案**；界面文案正本仍是 `app_zh.arb` / `messages_zh.properties`。 |

## 1. v1.0 意见落实复核（逐项独立核对）

| 编号 | 复核 | 证据（spec 行号） | 备注 |
| --- | --- | --- | --- |
| B1 | 已解决 | :293-298 4×4 全矩阵；:565 单测要求 | — |
| H1 | 已解决 | :304、:310-321 boundary 只发 APPROACHING，聚合告警替代 | 但引出 N3 |
| H2 | 已解决 | :548-555 flag 只切引擎入口、LEGACY 零改动、不双写 | 存储未定义 → N8 |
| H3 | 已解决 | :412-421 软停用 + 级联四条 | 引出 N9 |
| H4 | 部分解决 | :150-152 `site_adjacency` 复合外键 | `fences` / `livestock` 仍缺 → N6 |
| M1 | 已解决 | :168-173、:202-205、:220-221、:239-240 四组 CHECK | — |
| M2 | 已解决 | :382-391 episode 键 + 不 reopen | 库级保障 → N13 |
| M3 | 已解决 | :374-377 先 LOW 后 MARGINAL | 未标定 → N11 |
| M4 | 已解决 | :468-473 7 天 / 30 天规则 + 归属裁决 | 细节 → N18 |
| M5 | 已解决 | :246-253 词汇表；:521-524 DTO 字段分名 | — |
| M6 | 已解决 | :244、:493 后端生成候选窗口，按 (device, window, user) 幂等 | — |
| L1 | 已解决 | :508 `PUT .../status` | — |
| L2 | 已解决 | :341-350 home → 面积最小 → 距离最近 | — |
| L3 | 已解决 | :597-610 i18n key 清单 | — |
| L4 | 已解决 | :197 dB 注释 | — |
| L5 | 已解决 | :352-363 评估集合 + 复杂度上界 | 冷启动 → N1 |

## 2. 事实核对（本轮新增，均独立验证）

- **dev 库实测**（容器 `sl-dev-postgres-1`，只读查询）：`fences` 共 **8** 行（farm 1/2/3/4/6 分别 3/2/1/1/1），全部 `fence_type=sub`、`status=ACTIVE`、`buffer_distance=50`；`sites` 表尚不存在；`fence_zones` 0 行；`alerts` 中 FENCE_APPROACH：ACTIVE 1 / AUTO_RESOLVED 1134，FENCE_BREACH：AUTO_RESOLVED 1776。→ spec:634 写的“现有 6 个围栏”数字不准（dev 为 8），但“全 sub、无 boundary”的结论成立，且 **N2 在 dev 现网 100% 命中**。
- `MovementState.java:66-68`：`evaluatesAlerts = from == NORMAL && to == NORMAL && continuous`；`GpsLogEventConsumer.java:213-225` 不满足时重基线且 :222 调 `resolveIfInsideAnyFence`。spec 全文未出现 MovementState / trusted / 冷启动 / 首帧字样。
- 前端按 **type** 而非 severity 决定颜色与图标：`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_card.dart` 第 257、276 行（与 `features/ranch/presentation/widgets/alert_card.dart` 同名，故写全路径）、`alert_detail_sheet.dart:578`、`alert_detail_sheet.dart:654`、`fence_status_card.dart:43-53`（`isOut: type == 'FENCE_BREACH'`）、`livestock_map_marker.dart:62`/`:95`/`:224`（`fenceStatus` BREACH / APPROACH）。
- #28 围栏验证把短路写进了判定：`FenceValidationTimeoutSweeper.java:84-89`（在别的围栏内超时 → STRUCTURAL_MISS）、`L3Verdict.java:6-7`、`FenceValidationMetricsCalculator.java:348`；`FenceValidationPairingService.java:75` 是 `alert.validationSessionId` 的唯一写入点。
- `feature_gates` 是订阅档位键 `(tier, feature_key)`（`V6__create_commerce_tables.sql:106-118`），库内没有按 farm 的开关存储。
- spec:651 引用的 `business-platform/hkt-blade-device-docking/scripts/calibrate-device.py` 本机不存在（无 `business-platform/` 目录，`L1-biz-platform/` 下也无该仓库），GitLab 项目搜索 `hkt-blade-device-docking` 无结果。
- 并行 zone 概念仍在：`V26__alert_notification_model.sql:17-31` `fence_zones`、`FenceZoneController.java:39`/`:48`、`AlertType.ZONE_APPROACH`（后端无生产者，前端 `alert_filter_bar.dart:84`、`ranch_fence_tab.dart:93` 仍展示）。spec 未提。

## 3. High（新）

### N1. 新引擎与 MovementState 门控、冷启动的衔接未定义

- spec:58“收到一条判一条”、:301“每条 fix 立即推进”、:303 只取消了 `GpsLogEventConsumer.java:265-267` 的 insideAny 短路；**没有写引擎入口是否仍在 `evaluatesAlerts` 门后**（只在 NORMAL→NORMAL、trusted、continuous 的 fix 上评估）。
- 两种读法都出问题：
  - **仍在门后**：DRIFT / TRANSPORT / 间隔 >12h 后的第一条 fix 不评估并重基线（:213-225、:222）。逐围栏状态在这条路径上怎么重基线没写。“出栏后设备离线 1 天再上线”会被重基线成 SAFE，JUST_LEFT / FAR 永不触发——这正是 30 分钟上报场景。
  - **绕过门**：一条已被判为不可信的跳变（`GpsLogEventConsumer.java:163-168`）就能推进 SAFE→FAR，触发 ESCAPE CRITICAL，与 #23 漂移保护目标相反。
- **初始状态未定义**：默认 SAFE 时，首帧在某围栏外即 SAFE→FAR，对 §4.5.4 评估集合内所有围栏扇出，与 :302“从未关联的围栏不报”自相矛盾；默认“未关联”时，新分配 / 被盗后从未在栏内出现过的牲畜永远不报。
- **要求**：(1) 写明引擎入口受 `evaluatesAlerts` 约束（建议：受约束，previous = 可信位置，不可信 fix 不推进状态）；(2) 定义重基线路径的逐围栏状态处理；(3) 定义初始状态规则（建议：首帧只建立关联、不产生 JUST_LEFT / FAR；关联 = 首帧 inside / APPROACHING 的围栏 ∪ 该牲畜 ACTIVE FENCE_* 告警对应的围栏）；(4) §10.1 补 DRIFT / TRANSPORT / 长间隔 / 首帧四类用例。

### N2. 无 boundary 的牧场在新引擎下每条 fix 都是 ESCAPE（dev 现网全部命中）

- §4.5.2 :333“不在任何 site boundary 内 → ESCAPE CRITICAL”在 farm 没有任何 boundary 时**空集成立**：所有牲畜、所有 fix 都“不在任何 boundary 内”。
- :322 的回退行只定义了 `fence_id`，没定义这种情况下是否还做聚合判定；:339“home site 为空 → 按‘在任一 boundary 内’回退”在无 boundary 时字面上无法满足；:407“boundary 必填（否则…回退）”与 :534“否则 site 无 boundary，标记回退”说明这是迁移后的**默认状态**，不是边角。
- 后果：灰度切到 THREE_LEVEL 的第一天，未画 boundary 的牧场每头牲畜都挂一条 ACTIVE ESCAPE；进任何 zone 即恢复、再出又新建——dev 现有 2910 条 AUTO_RESOLVED 围栏告警的翻版。
- **要求**：定义无 boundary farm 的降级行为（建议：home site 无 active boundary 时不做 SITE_TRANSFER / CROSS_SITE_ANOMALY / ESCAPE 聚合，只跑 zone 三级，UI 提示未配置安全边界），并把 :322 / :339 / :407 / :534 统一成同一条规则；§10.2 :575 已列“无 boundary”用例但未写断言，补上。

### N3. 聚合告警的 phase 按场景硬编码，与 boundary 状态机会打架

- :315 SITE_TRANSFER 固定 `phase=JUST_LEFT`；:316-317 CROSS_SITE_ANOMALY / ESCAPE 固定 `phase=FAR`；而 :304 boundary 自身按矩阵推进状态。
- **反例 1**：牲畜在 home boundary 外 20m、不在任何 site 内 → boundary 状态 JUST_LEFT，但表要求 ESCAPE / FAR：UI 显示“已经远离”（实际 20m），且与同一事件里 boundary 的状态不一致。
- **反例 2**：牲畜走进相邻 site 深处（boundary 状态 FAR）→ 只能发 SITE_TRANSFER / JUST_LEFT；状态 JUST_LEFT→FAR 时按 :387 恢复 JUST_LEFT 行、新建 FAR 行，但 SITE_TRANSFER 没有 FAR 行定义——**转移告警被自动恢复且无替代**。
- **要求**：phase 取自 boundary 状态机输出（由 s 决定），type 按 :176-179 由 phase 映射，message_key / severity 由场景决定；SITE_TRANSFER 在 JUST_LEFT 与 FAR 两个 phase 都要定义（或明确 FAR 时并入哪种展示）；§10.1 补这两个反例。

## 4. Medium（新）

### N4. 未列入的旧口径消费方

- 除 `GpsLogEventConsumer.java:265-267` 外至少还有：`GpsLogEventConsumer.java:222` 与 :246-251 的 `resolveIfInsideAnyFence`（重基线路径的第二次短路）；`SignalQueryService.java:315-321` 用“有围栏且 !insideAnyFence → BREACH”的位置口径产出 `fenceStatus`；#28 的 `FenceValidationTimeoutSweeper.java:84-89`、`L3Verdict.java:6-7`、`FenceValidationMetricsCalculator.java:348`。spec:544 只说“readiness 规则继续复用”。
- 后果：取消短路后“在别的围栏内超时”的事件会有告警，但 sweeper 仍标 STRUCTURAL_MISS 并从召回率剔除 → 验证报告失真；THREE_LEVEL 下告警列表有“接近”而地图标记仍是 SAFE（栏内 30m）。
- **要求**：§9.2 增加“旧口径消费方清单 + 逐项处置”（改读 phase / 保持 / 仅 LEGACY 有效）；sweeper 的 STRUCTURAL_MISS 规则按引擎模式分支；`fenceStatus` 改由 phase 推导或声明只在 LEGACY 有效。

### N5. 逐围栏状态的持久化与失效规则未定义

- :291“每个 active 围栏 f 独立维护状态”没说存在哪：内存（consumer 重启 / MQ 重投即丢）还是由“上一可信位置”逐帧重算（无状态，但要定义 previous 的来源与间隔上限）。episode 中途修改围栏几何 / D、改牲畜 home site、停用再启用围栏时的状态处理均未写。
- **要求**：选定一种（建议无状态：由 livestock 可信位置 + 当前 ACTIVE 告警行推导，重启安全），并列失效事件表（几何变更 / D 变更 / home site 变更 / 围栏启停）。

### N6. `fences.site_id` / `livestock.site_id` 缺同 farm 约束；boundary 的 site 必填未落库

- :116 / :132 是裸 FK，跨 farm 挂 site 不会被拦；:125-126“site_id 必填”没有 CHECK；:120-121 局部唯一索引的谓词带 `site_id IS NOT NULL`，NULL site 的 boundary 可以无限建。
- **要求**：与 :151-152 同样用复合外键 `(site_id, farm_id) REFERENCES sites(id, farm_id)`（`fences`、`livestock` 都有 `farm_id`）；回填完成后加 `CHECK (site_id IS NOT NULL)`；写明 DDL 顺序（先建索引 → 回填 → 再加 NOT NULL / CHECK）。

### N7. §9.1 迁移步骤在多 boundary / 存量数据下不成立

- :532-534“每个 farm 一个默认 site；boundary 作为该 site 的 boundary”：farm 若有 ≥2 个 active boundary 会撞 :120-121 唯一索引；分属不同 boundary 的 sub 围栏应各自归属。
- :532 默认 site 名“farm 名 + 默认场区”是 Flyway 里的硬编码中文（AGENTS §4.1），且 `farms.name VARCHAR(100)`（`V1__create_identity_tables.sql:21`）加后缀会超出 `sites.name VARCHAR(100)`（spec:101）。
- **要求**：改为“每个 active boundary 一个 site（名称取 boundary 围栏名）；无 boundary 的 farm 才建一个默认 site，名称直接用 farm 名，后缀由应用层 i18n 渲染”；写明 DDL 与回填顺序。

### N8. flag 存储、切换时序、历史告警归属

- :548“按 farm”的 `fence.alert.mode` 没有存储定义：库内没有 farm 级配置表，`feature_gates` 是订阅档位键（`V6__create_commerce_tables.sql:106-118`，Commerce 上下文），不适合做运维灰度开关。
- LEGACY 产生的 ACTIVE 告警 `phase=NULL`（:550），新引擎按键 `(livestock, fence, phase, message_key)`（:384）恢复——切到 THREE_LEVEL 后这些旧行永远不会被恢复。反向：THREE_LEVEL 的 ACTIVE 告警切回 LEGACY 后由 `autoResolveFenceAlerts`（`GpsLogEventConsumer.java:367-389`）按 type 全量恢复，行为可接受但要写明。
- phase 映射在两处定义：:536（迁移全局）与 :554（切换前对该 farm 执行）。全局迁移会给 LEGACY farm 的 ACTIVE 告警标上 JUST_LEFT，而 LEGACY 引擎此后仍不写 phase——同一 farm 两种 phase 口径并存。
- **要求**：给出存储方案（farm 级设置表或 `farms` 加列，需用户确认）；phase 映射只保留切换时一处，写成幂等语句（`WHERE phase IS NULL AND farm_id = ?`），迁移脚本不动 `alerts.phase`；补切换 runbook。

### N9. site 停用时已有 ACTIVE 告警不会“按常规恢复”

- :416 围栏退出评估 + :419“已有 ACTIVE 告警按常规恢复”：围栏不再被评估，就没有状态推进来触发恢复，这些告警会**永久 ACTIVE**。
- **要求**：停用动作内对该 site 围栏的 ACTIVE FENCE_* 告警执行 AUTO_RESOLVED（`resolved_type` 或 details 注明原因），并处理 home 指向该 site 的聚合告警。

### N10. 新端点的鉴权与牧场隔离未定义

- §8 :504-517 的端点中 9 个是资源 id 路径、不带 farmId（省略 `/api/v1` 前缀）：`/sites/{siteId}`、`/sites/{siteId}/status`、`/fences/{fenceId}/site`、`/fences/{fenceId}/alert-on-exit`、`/livestock/{livestockId}/site`、`/devices/{deviceId}/gps-quality`、`/alerts/{alertId}/feedback`、`/quality/stationary-candidates`、`/quality/stationary-feedback`，需逐个写资源归属校验。`devices` 只有 `tenant_id`（`V3__create_iot_tables.sql:8`），device → farm 只能经 installations → livestock 推导，未安装设备的质量数据谁能看要定。
- 角色矩阵（OWNER / WORKER / B2B_ADMIN …）未写；批量分配牲畜、停用 site 属高风险操作。AGENTS §0：鉴权改动需用户确认——spec 应把这块显式列出来供确认，而不是留给 plan。

### N11. E 的默认值与分档口径不完整

- :380“未标定 → DEFAULT / LOW”与 :375-377 的顺序判定冲突：note 3308 的默认 E=30m 代入 D=50 得 30 ≥ 25 → MARGINAL，不是 LOW。应写成判定第 0 步（无估计 → LOW），并写明默认 E 的数值来源。
- `device_gps_quality.confidence` 的 HIGH / MEDIUM / LOW 由什么决定（样本量阈值？分位宽度？）未写；它是否让 `alerts.confidence` 降档未写；两表 source 词汇不同（REPORTED / HISTORICAL / DEFAULT 对 HISTORICAL_REST / REPORTED_ACCURACY / DEFAULT），需给映射。
- `e_p50_m` / `e_p95_m` 两列都存，但判定只用一个 E：note 3308 是“p95 优先”，需在 §4.6 写明用哪一列。

### N12. `alert_on_exit=true` 的 zone 告警定义不完整；按 type 硬编码的 UI 呈现未盘点

- :323 `alert_on_exit=false` 时三级全部只更新状态；=true 时 APPROACHING 是否产生告警未写（D3-1 是“离开需告警”，接近算不算）。
- :319 ZONE_EXIT 的 FAR 用 `FENCE_BREACH / WARNING`：前端按 type 决定颜色与图标（`features/alerts/presentation/widgets/alert_card.dart` 第 257、276 行、`alert_detail_sheet.dart:578`、`alert_detail_sheet.dart:654`、`fence_status_card.dart:43-53`），这条 WARNING 会渲染成红色“越栏”样式。同理 APPROACHING 与 JUST_LEFT 同为 FENCE_APPROACH，无 phase 的消费点（:542 回退到 type）无法区分“接近”与“刚离开”。
- **要求**：§9.2 列出按 type 硬编码的消费点清单并逐个决定改读 phase / severity；ZONE_EXIT 的 FAR 改 CRITICAL 或保持 FENCE_APPROACH + FAR，二选一写明。
- 并行 zone 概念：`fence_zones` / `ZONE_APPROACH`（见 §2）spec 未提，明确“保留不动 / 退役 / 映射到 zone”之一。

## 5. Low（新）

- **N13** :385“同键唯一 ACTIVE”目前无库级保障（`alerts` 只有普通索引，迁移里无唯一索引 / 触发器）；RocketMQ 并发消费同一牲畜时可重复。建议 partial unique index `(livestock_id, fence_id, phase, message_key) WHERE status='ACTIVE'`（NULL phase 不受约束，LEGACY 不受影响）。
- **N14** §4.3 小围栏：栏内且 `D ≥ R` 时状态仍会落 APPROACHING（:278）但“不生成”（:285）——应直接写“小围栏栏内一律 SAFE”。另 R 是面积等效半径、恒 ≥ 内切圆半径，`D < R` 不保证栏内存在 SAFE 区（20×200m：内切半径 10m，R≈18.2m，D=15 满足 D<R 但整栏都是 APPROACHING）；可用负 buffer 面积作次级判据（不改 D2 决策）。
- **N15** §4.1 :264-265 的 `inside` 与 `dist` 应取自同一投影几何：现有 `Fence.contains` 是经纬度 BigDecimal 射线法（`Fence.java:44-92`），`BufferPolygonCalculator.java:43` 是 SRID 4326 的 JTS，二者与 `FenceValidationReadinessChecker.java:320-326` 的米制结果在边界附近会不一致。
- **N16** :571 场景切换（CROSS_SITE → ESCAPE）只出现在验收，§4.7 正文未写“同 phase 换 message_key”的规则。
- **N17** :335“未分配 site，在所有 boundary 外 → WARNING”没有 type / phase / fence_id / message_key；:322“最近 active 围栏”的距离口径（到边界还是到质心）未定义。
- **N18** :470“最近一条来源不是 MANUAL_IMPORT”：`livestock` 表无 source 列（`V2__create_ranch_tables.sql:6-22`），需查 `gps_logs` 最新一条；建议写成可执行 SQL 口径。
- **N19** :651 的 `calibrate-device.py` / `calibrations.json` 路径无法验证（见 §2）；§6.2 :462 的 `rest_max_motion` 依赖它——请给出实际仓库路径或说明默认值来源。
- **N20** 命名邻近：库内已有 `gps_quality_flags`（`V20260918100000__gateway_registry_and_governance.sql:42`，按设备 / 规则 / 日的治理计数）与 `gateway_distance_profiles`（同文件 :25，RSSI 分桶 → 距离分位）；新表 `device_gps_quality` 需在文档里说明三者关系，后者可作为 E 的协变量 / 兜底来源。

## 6. 做得好（v1.1 新增，保持）

1. 4×4 矩阵 + 退出归因同时封住“漏报”和“扇出”两个方向。
2. 两套置信词汇显式分名（`deviceQualityConfidence` / `alertConfidence`），并写进 DTO。
3. 候选窗口后端生成、按 (device, window, user) 幂等，堵住了前端自由填窗的造假面。
4. §9.3 双引擎隔离 + 不双写 + 回滚只切 flag，是低风险的灰度设计。

## 7. 结论与后续

- v1.0 的 16 项意见全部落实，可以关闭。
- 进入 plan 前需再出一版 v1.2：至少关闭 N1、N2、N3（High）与 N4–N12（Medium）；其中 N6 / N7 / N8 涉 Flyway、N10 涉鉴权，按 AGENTS §0 需用户确认后才能编码。
- 不写代码。

---

# 复核（v1.2，2026-12-07 第三轮）

| 项 | 值 |
| --- | --- |
| 评审对象 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` v1.2（808 行） |
| 结论 | **修订后通过（第三轮）**：N1–N20 中 17 项已解决，3 项部分解决并留下 1 个 high 残留（R1：无 boundary 牧场的未分配牲畜仍会每条 fix 触发 UNASSIGNED_OUTSIDE）。R1 改一段文字即可关闭，不阻塞 plan 评审；plan 评审见 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan-review.md`。 |
| 用语声明 | 本文引号内均为**规格用语或代码标识，非界面文案**。 |

## 1. N1–N20 落实复核（独立核对 spec 行号）

| 编号 | 复核 | 证据 | 残留 |
| --- | --- | --- | --- |
| N1 | 部分解决 | :426-444 §4.8 入口受 `evaluatesAlerts` 约束、首帧只建关联、长间隔重基线 | R2、R3 |
| N2 | 部分解决 | :379-383 §4.5.4 不做三类聚合、不产生 ESCAPE | **R1** |
| N3 | 已解决 | :338-352 phase 取自 boundary 状态；type 由 phase 推导；两 phase 都定义 | — |
| N4 | 已解决 | :620-635 消费方清单含 `:222`、`SignalQueryService`、sweeper | R4（:634 与“LEGACY 零改动”矛盾） |
| N5 | 已解决 | :446-458 无状态推导 + 失效事件表 | R12（执行者缺位，见 plan 评审） |
| N6 | 已解决 | :120-122、:139-140 复合外键；:122 CHECK；:265-273 DDL 顺序 | — |
| N7 | 已解决 | :611-618 每个 boundary 一个 site、名称不拼中文 | R7 |
| N8 | 已解决 | :146-152 `farms.alert_mode`；:643-655 幂等 runbook；不在 Flyway 全局映射 | — |
| N9 | 已解决 | :479-488 停用即 AUTO_RESOLVED | — |
| N10 | 已解决 | :583-598 归属校验 + 角色矩阵（待用户确认） | R10 |
| N11 | 已解决 | :396-413 E 取 p95、0 步 LOW、分级与上限、source 映射 | R6 |
| N12 | 已解决 | :332 zone 由 `alert_on_exit` 门控；:631-632 前端消费点 | R11 |
| N13 | 已解决 | :188-191 partial unique index | — |
| N14 | 已解决 | :311-317 | — |
| N15 | 已解决 | :287-300 同投影 | — |
| N16 | 已解决 | :421 同 phase 换 message_key | — |
| N17 | 已解决 | :367 UNASSIGNED_OUTSIDE 五要素齐全 | R1、R8 |
| N18 | 已解决 | :531-536 可执行口径 | — |
| N19 | 已解决 | :538-542 默认 `0.15g`、不可达路径不作唯一依据 | — |
| N20 | 已解决 | :275-281 | — |

## 2. 残留（v1.2）

### R1（high，N2 残留）无 boundary 牧场的未分配牲畜仍会每条 fix 触发告警

- :379-383 只豁免了 SITE_TRANSFER / CROSS_SITE_ANOMALY / ESCAPE；:363 的 UNASSIGNED_OUTSIDE（“未分配 site，在所有 boundary 外”，`FENCE_BREACH / FAR / WARNING`）与 :366 的回退描述没改，“在所有 boundary 外”在无 boundary 的 farm 里仍然空集成立。
- 迁移会把这个空集变成全量：:616 牲畜回填“不在任何 site 内 → 留空”，而 :613 无 boundary 的 farm 只建默认 site、没有 boundary 可供 :354-367 的包含判定 → 这些 farm 的**全部牲畜**回填后都是未分配。
- 后果：切到 THREE_LEVEL 后，dev / test（全部无 boundary）每头牲畜每条 fix 一条 ACTIVE `FENCE_BREACH` WARNING。
- **要求**：(1) :379-383 改为“home site 无 active boundary 或 farm 无任何 boundary 时，§4.5.2 整表（含 UNASSIGNED_*）不适用，只跑 zone 三级”；(2) :616 补“无 boundary 的 farm：牲畜直接归默认 site”；(3) :668 验收补“不产生 UNASSIGNED_OUTSIDE”。

### R2（medium，N1/N5 残留）手动 DISMISS 会变成永久静默

- :437、:449 关联 = 上一可信位置在栏内/接近 ∪ 存在 ACTIVE FENCE_* 告警。牲畜在栏外时工作人员 DISMISS 告警后，两个条件都不成立 → 之后所有 fix 都“未关联、不报”，直到牲畜重新进栏。现有链路 DISMISS 后下一条 fix 会重新建 FENCE_BREACH，这是行为回退。
- **要求**：二选一并写进 §4.7/§4.8：关联额外包含“该牲畜对该围栏 N 天内有任意 FENCE_* 告警（含 DISMISSED/AUTO_RESOLVED）”；或明确“DISMISS = 静默直到重新进栏”为产品决策并写进 §12。

### R3（medium，N1 残留）DRIFT/TRANSPORT 恢复帧的路径未定义

- :441 写“DRIFT/TRANSPORT 后的可信 fix 按普通 `onFix` 推进”，但 :431 `onFix` 的前置是 `evaluatesAlerts(from, to, continuous)`，而 `MovementState.java:66-68` 要求 from 与 to 同为 NORMAL → 恢复帧（from=DRIFT，to=NORMAL，continuous=true）既不满足 `onFix`，也不属于 :432 的 `onRebaseline`（仅 continuous=false）。
- **要求**：明确恢复帧走哪条（建议：走 `onRebaseline` 的“长间隔”分支，不发 `.rebased`），并补单测用例。

### R4（medium）:634 与“LEGACY 零改动”矛盾

- :634 要把旧测试 `shouldNotDetectApproachWhenInsideFence`“按新口径更新”，但 :641 规定 `LegacyFenceAlertEngine` 现有路径零改动、保留 `FenceBreachDetector`。旧测试正是 LEGACY 行为的回归门，不应改；新口径在新引擎测试里覆盖。

### R5（medium）推送副作用未提

- `PushDispatchService.java:72-87` 对每条 `AlertCreatedEvent` 推送一次，无去重，payload 只带 type/severity。按 phase 建行的模型下一次出栏 = APPROACHING + JUST_LEFT + FAR 三条推送，再加 `.rebased` 与场景切换（CROSS_SITE → ESCAPE）各一条。
- **要求**：§9.2 增加 `PushDispatchService` 一行：推送策略（如只推 JUST_LEFT/FAR、N 分钟内合并、payload 带 phase/messageKey）。

### R6–R12（low）

- **R6** :404 默认 E=30m 写“confidence=LOW（未标定）”，但按 :399-403 顺序 30 ≥ 0.5×50 应为 MARGINAL，再按 :410 上限仍是 MARGINAL；需明确 DEFAULT 来源到底是 LOW 还是 UNCALIBRATED。
- **R7** :614 “无包含 boundary → 默认 site”在有 boundary 的 farm 里没有默认 site 可挂；所有 `fences` 行（含 DISABLED）都要有 `site_id` 才能过 :122 的 CHECK；同名 boundary 会撞 :109 的 `uq_sites_farm_name`。
- **R8** :338-352 没写聚合告警的 `fence_id`（v1.1 写过 = home boundary）；:362 UNASSIGNED_SITE“状态提示”没有 type/phase/message_key，是告警行还是牲畜属性未定。
- **R9** :440 的 `.rebased` 后缀 message_key 不在 :702-712 i18n 清单；`message_args` 的“重基线”注记也要走 i18n。
- **R10** :579 `GET /api/v1/quality/stationary-candidates` 不带 farmId，候选窗口的范围（哪个 farm 的设备）未定义。
- **R11** :800 修订记录写“zone 告警统一 FENCE_APPROACH + phase”，与正文 :194/:345（FAR → FENCE_BREACH）矛盾，以正文为准并改记录。
- **R12** :454-456 新 `resolved_type` 值（GEOMETRY_CHANGED / SITE_CHANGED / FENCE_DISABLED / SITE_DISABLED）：`alerts.resolved_type` 无 CHECK、`Alert.java:33` 是 String，DDL 不用改，但失效事件的执行者在 plan 里没有任务承接（见 plan 评审 P-H3）。

---

# 复核（v1.3，第四轮）

| 项 | 值 |
| --- | --- |
| 评审对象 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` v1.3（840 行） |
| 结论 | **通过**：R1–R12 全部落实，无 high / medium 残留；仅 5 条 low 记录在案，可在编码时顺手改，不阻断批准。plan 评审见 `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan-review.md`（第二轮复核）。 |
| 用语声明 | 本文引号内均为**规格/代码标识，非界面文案**。 |

## 1. R1–R12 落实复核（独立核对行号）

| 编号 | 状态 | 证据 |
| --- | --- | --- |
| R1 | ✅ | §4.5.4:384「§4.5.2 整表不适用」+ §9.1:622 无 boundary 牲畜归默认 site + §10.2:692 / §10.1:678 断言 |
| R2 | ✅ | §4.8:440 关联含近 7 天历史告警；:445 DISMISS 不永久静默 |
| R3 | ✅ | §4.8:444 恢复帧 `onRebaseline(RECOVERY)` 不发 `.rebased` |
| R4 | ✅ | §9.2:642 旧测试不改、作 LEGACY 回归 |
| R5 | ✅ | §9.2:639 `PushDispatchService:72-87` 只推 JUST_LEFT/FAR、5 分钟合并 |
| R6 | ✅ | §4.6:407 默认 30m 不改变 UNCALIBRATED、不代入 `E≥0.5D` |
| R7 | ✅ | §9.1:619-623 兜底 site、含 DISABLED、同名加 `#2` |
| R8 | ✅ | §4.5.2:368 聚合 fence_id；:369 UNASSIGNED_SITE 为状态不建告警 |
| R9 | ✅ | §10.5:723 `.rebased` key |
| R10 | ✅ | §8.1:585 候选窗口改 farm 限定路径 |
| R11 | ✅ | §4.5.1:351 zone 三级统一 `FENCE_APPROACH` |
| R12 | ✅ | §4.9:464 执行者指向 plan P2-T11 |

## 2. 本轮 low 记录

- **S1**：:10 状态行仍写「设计稿 v1.2」→ 改 v1.3。
- **S2**：§4.2:309 FAR→CRITICAL 与 §4.4 矩阵「创建 FAR」未注明 zone 例外（zone FAR 是 `FENCE_APPROACH`/WARNING，见 §4.5.1:351）；建议在 §4.2 表下加一句「zone 例外见 §4.5.1」。
- **S3**：§9.2:635 THREE_LEVEL 下「timeout 在别的围栏内」不再标 STRUCTURAL_MISS 后，替代 verdict 是什么未定义（N/A 还是新值）；#28 验证口径需补一句。
- **S4**：farm 有 boundary 但牲畜在迁移时无法定位 → 归兜底 site；兜底 site 无 boundary → §4.5.4:384 令其永久 zone-only，直到人工改派。合理但应显式写一句（§4.5.4 或 §12.9）。
- **S5**：§9.1:619-620 名称加 `#2` 后缀，若 `fences.name` 已达 100 字符会超 `sites.name VARCHAR(100)`；极端情况，建议加截断或注明。
