# 设备静态定位校准 Feature Spec（#141 产品化）

> 状态：**v1.2，待用户批准**（v1.0 评审 B1–B8、v1.1 复审 R1–R3 均已回填，标注见各节〔B#/R#〕）。
> 前置：#141 服务端已合并（MR !111，engine-uses=static 默认）；原型 v1 已确认（`docs/prototypes/2026-12-18-device-static-calibration-prototype.html`，M0–M4 + W1–W2）。关联：`2026-12-18-e-estimation-recalibration-design.md` 的"语义切换开放问题"已被 #141 服务端裁决（静态层）取代，翻旧文档时以本 spec 为准。
> 本 spec 覆盖：牧场主自助校准功能 + 引擎演进（速度证据/HDOP 质量闸门）+ P6 落地 + 三层体系整合。

## 1. 三层体系与数据流

```
① 度量（已有·admin「GPS 质量检查」/admin/gps-quality）── RTK 点库 + 检验会话 + 报告
                              │ 会话结束回写（新链路，§5.3）
③ 自助（本 feature·牧场主）── 锚尺分离会话 + 护栏内调节
                              │ 会话结束写入（新链路）
                              ▼
② 生效（服务端）── device_gps_quality.e_static_m + engine-uses=static
                              ▼
                   围栏告警引擎（越界深度 > 门槛 才告警）
```

**〔B2〕静态层选择链独立于 AUTO 包络链**：`AutoDeviceQualityProvider` 的包络链（REPORTED_ACCURACY → HISTORICAL_REST → DEFAULT，决定 e_p95 诊断值）**保持不变**；e_static 由新的 **`StaticErrorResolver`** 独立求解（engine-uses=static 时由 AUTO 层调用），P6 **不进** 包络链。任一来源返回空 → 顺位下落，全部为空 → MODEL_DEFAULT（永不为空）。

e_static 优先级（`e_static_source` 列的值域）：

| 优先级 | 来源标记 | 条件 | 说明 |
|---|---|---|---|
| 1 | `CALIBRATION_SESSION` | 显式标定会话（admin 检验会话或牧场主自助会话）合格且最近 30 天 | 显式、新鲜，最高 |
| 2 | `CALIBRATION_POINT` | 标定点近点帧被动自标定（!111 已有逻辑），最近 30 天 | 免会话的被动路径，**保留原名不与 1 合并**（数据来源不同） |
| 3 | `REPORTED_ACCURACY`（P6） | `p6-enabled=true` 且近 7 天 ≥50 帧带 accuracy → P90 | 灰度开关控制，默认 off〔B6〕 |
| 4 | `MODEL_DEFAULT` | 型号常数 15 m（RTK 抽样，可配置） | 兜底 |

> 旧 HISTORICAL_REST 包络估算（e_p95_m 列）保留为诊断层，不进引擎（#141 裁决）。

## 2. 判定公式（引擎演进后的完整口径）

```
帧质量闸门（先于一切）：
  hdop > 5 或 satelliteNum < 4        → 该帧不参与评估（同 DRIFT 路径：lastFix 仍更新）
  hdop/satelliteNum 缺失（旧固件）     → 不闸门，走现行逻辑（向后兼容）

运动证据（(b) 之外新增，用于分级首帧快速路径）：
  步数 > 0（帧自带）
  或 区间推算速度 ≥ 0.3 m/s 且 5 min ≤ 时距 ≤ 30 min   ← 上限防稀疏帧平均速度低估瞬时移动

当帧门槛：
  T = max(10, E_static, min(accuracy, 100)) × HDOP系数
      〔B3〕accuracy 参与值钳位 ≤100 m（与引擎既有 GRADED_ACCURACY_MAX 一致），
            防固件虚报大 accuracy 使告警静默失效
      HDOP ≤ 2 → ×1.0；2 < HDOP ≤ 4 → ×1.5；4 < HDOP ≤ 5 → ×3.0
      HDOP 缺失 → ×1.0

分级首帧快速路径：越界 > max(2×E_static, 30) 且 运动证据 ✓ 且（accuracy ≤ 100 或 HDOP ≤ 4）
      〔实现注〕此处 accuracy 是**准入条件**、与 T 公式里的**参与值封顶**是两套独立逻辑，实现时勿合并
确认后档位（buffer，不变）：越界 ≤ buffer → JUST_LEFT；> buffer → FAR；迁移不重查 (a)（规则 B 不变）
```

以 E=9、HDOP=1.2、accuracy=12 为例：T = max(10,9,12)×1.0 = 12 m；HDOP=3 时 T = 18 m；accuracy=300 时按 100 计。

## 3. 数据模型变更

| 变更 | 对象 | 说明 |
|---|---|---|
| 加列 | `gps_logs` + `device_telemetry_logs`：`hdop NUMERIC(4,1)`、`satellite_count INT` | 纯增量；旧固件为 NULL |
| 新表 | `device_calibration_sessions`：id, device_id, farm_id, anchor_lat/lng（手机锚点）, basis_lat/lng（帧中位数基准，结束时写）, started_at, ended_at, status(`IN_PROGRESS/COMPLETED/ABANDONED/INSUFFICIENT`), frame_count, e_p90, abort_reason(`LEFT_ANCHOR_RADIUS/FRAMES_INSUFFICIENT/MANUAL/SESSION_TIMEOUT`), source(`RANCHER_SESSION/ADMIN_SESSION`), created_by | 〔小建议2〕注意：表内 `source` 是**会话发起方维度**（①admin/③牧场主），与 `e_static_source` 的 CALIBRATION_SESSION（**生效来源维度**）是两个正交概念，勿混 |
| **〔B1〕staticSource 升格为独立列** | `device_gps_quality.e_static_source VARCHAR(30) NOT NULL DEFAULT 'MODEL_DEFAULT'` + CHECK `IN ('CALIBRATION_SESSION','CALIBRATION_POINT','REPORTED_ACCURACY','MODEL_DEFAULT')` | 迁移：新建列 → 从既有 details JSONB `staticSource` 回填（现存值 CALIBRATION_POINT/MODEL_DEFAULT **原值保留，不改名**——所以无破坏性改值）→ details 中该键停写（保留历史键做审计）。**回滚**：DROP COLUMN 即可，details 旧键未删、可恢复 |
| 加列 | `device_gps_quality.threshold_override_m NUMERIC(8,2)` | M4 护栏调节落点，可空 |

## 4. API 设计（前缀 /api/v1，farm-scoped，i18n 走 messages_*.properties）

| 端点 | 方法 | 说明 |
|---|---|---|
| `/farms/{farmId}/calibration/sessions` | POST | 创建自助会话：body `{deviceId, anchorLat, anchorLng}`；校验设备 ACTIVE + 有安装 |
| `/farms/{farmId}/calibration/sessions/{id}` | GET | 会话详情 + 实时统计（帧数、帧群中位、散布 P90、距锚点距离） |
| `/farms/{farmId}/calibration/sessions/{id}/finish` | POST | **仅 IN_PROGRESS 且未离圈的会话可调用，否则 409 `error.calibrationSessionNotFinishable`**；帧数 ≥20 → COMPLETED 回写 e_static；帧数不足 → INSUFFICIENT（曾离圈会话早已自动 ABANDONED，不进 finish 分支） |
| `/farms/{farmId}/calibration/sessions/{id}/abandon` | POST | 手动作废 |
| `/farms/{farmId}/devices/{deviceId}/quality` | GET | 三层值 + e_static_source + 上次会话 + 当前门槛 T + override 及其**有效性标记** |
| `/farms/{farmId}/devices/{deviceId}/threshold-override` | PUT / DELETE | PUT：`{meters}`，服务端校验 ∈ [0.5×E_static, 2×E_static]，越界 400 `error.thresholdOutOfGuardrail`；DELETE 清除恢复 E |

**〔B4〕override 时效规则（写读双侧校验）**：PUT 时校验；**读取时复核**——若当前 override ∉ [0.5×E_current, 2×E_current]（E 被新标定更新后常见），引擎**忽略 override 用 E_static**，GET 返回 `overrideValid=false`，UI 将滑杆标灰并提示「调节已失效（设备误差已更新），请重新设置」。不自动删除（留审计轨迹）。

会话后台判定（随帧处理增量，无新调度）：每帧到达时若设备有 IN_PROGRESS 会话 → 帧入会话；帧群中位距锚 >50 m → 自动 ABANDONED(LEFT_ANCHOR_RADIUS)。**〔B5〕TTL**：IN_PROGRESS 超 24 h（`calibration.session-timeout-hours` 可配）→ 惰性判定为 ABANDONED(SESSION_TIMEOUT)（下次帧到达或 GET 时触发，无需定时器）。

## 5. 关键机制

### 5.1 锚尺分离（已确认的理解）

- **锚** = 牧场主手机 GPS 点：仅作会话合法性判据（50 m 看护圈），防"设备被带走"假标定；
- **尺** = 会话内设备帧中位数位置：E 的计算基准——手机误差（±5–15 m）被消除（RTK 实证：52 帧中位数距真值 ~4 m）；
- E_static = 会话帧相对尺的 P90，钳位 [5, 50] m。

### 5.2 会话合格线（原型暂定值，可调）

≥20 帧；建议时长 4 h（不强制）；全程看护圈内；TTL 24 h〔B5〕。

### 5.3 admin 检验会话回写（打通①）

现有「检验会话」（GPS 质量检查页）结束时新增动作：以 RTK 点位为基准计算 P90 回写 e_static（e_static_source=CALIBRATION_SESSION）。报告口径 P95 → **P90 统一**；〔小建议3〕W1/W2 与既有报告页标注口径切换时间点（2026-12-18 起），历史报告数值不回溯。

### 5.4 P6：ReportedAccuracyStaticSource（灰度）

- 实现**独立的静态源组件**（非 DeviceQualityProvider、不进 AUTO 包络链〔B2〕），由 `StaticErrorResolver` 在优先级 3 调用；
- 逻辑：近 7 天 `gps_logs.accuracy` 非空帧 ≥50 → P90（钳位 [5,50]）→ e_static 候选；
- **〔B6〕灰度开关** `smartlivestock.gps-quality.p6-enabled`，**默认 false**；开启仅影响静态层顺位 3 的取值，不影响包络与 DEFAULT 兜底。上线后先在 test 对设备 86 验证，再决定全量。

### 5.5 接入链路（P0 前置）

`AgenticPlatformReportData`：白名单加 `hdop`、`satelliteNum`（映射 satellite_count）；TB 解析器同步；两表落库；`FenceAlertContext` 携带三值。旧固件 NULL → 全部规则退化（§2 已注明）。**设备 86（新固件）已在实发三字段（中台 decodeData 实测），无需等固件团队。**

### 5.6 写入路径与重算共存规则〔R1/R2〕

**唯一求解权威 = `StaticErrorResolver`**，两条写入路径收敛到同一逻辑，无写竞争：

| 路径 | 触发 | 动作 |
|---|---|---|
| 会话生效 | finish 端点 | **同步**调用既有 `DeviceGpsQualityRecomputeService.recompute(deviceId)`（单设备） |
| 周期重算 | 夜间 cron（03:20） | 同一服务逐设备（fleet） |

- Resolver 求解时**读取会话表**：最近 30 天（时间戳以会话 `ended_at` 为准）存在 COMPLETED 会话 → 优先级 1 胜出。因此周期重算**结构上不可能**用低优先级来源覆盖会话值——同一数据、同一逻辑、同一结果。
- 〔R2〕**CALIBRATION_SESSION 新鲜度** = `ended_at` ∈ 滚动 30 天；**CALIBRATION_POINT 新鲜度沿用现有 LOOKBACK=30 天滚动窗口语义**（rest 帧窗口内有近点帧即生效）——Resolver 继续消费 provider 的同一帧入参，语义与 !111 现状不变。
- 优先级 1 与 2 同时有效时 SESSION > POINT（显式胜被动）。
- 〔R3〕迁移（§3 e_static_source 列）在**单事务**内完成 ADD COLUMN + 回填（Flyway PostgreSQL 默认事务 DDL，中间态不可见）；**事实核查（2026-12-18）**：存量 CALIBRATION_POINT = **0 台**（dev 59 台全 DEFAULT——dev 遥测无合格休息窗；test 未部署 !111）→ 回填分支为空操作，仅 details 停写需生效。

## 6. UI 规格

### 6.1 设计令牌（随原型 v1 锁定）

| 令牌 | 值 | 用途 |
|---|---|---|
| --color-primary / --color-primary-weak | #2E7D32 / #E8F5E9 | 主操作 / 选中态 |
| --color-info / --color-info-weak | #1A73E8 / #E8F0FE | 锚点 / 型号基准徽标 |
| --color-accent-amber(-weak) | #F59E0B / #FEF3E2 | 进行中 / 暂不告警区 |
| --color-danger(-weak) | #D93025 / #FDECEA | 出栏告警区 / 作废 |
| --radius-l / --radius-pill | 16px / 999px | 卡片 / 徽标按钮 |
| --font-metric | 28px bold | E 大数字 |
| --shadow-card | 0 1px 3px rgba(28,35,28,.08) | 卡片 |

（完整集以原型 `:root` 为准，实现时进 theme；中英 arb 同步。）

### 6.2 画面与组件（对应原型）

| 画面 | 关键组件 | 备注 |
|---|---|---|
| M0 我的菜单入口 | `CalibrationEntryTile`（badge：待标定数） | 入口 2：设备详情「定位校准」卡片 |
| M1 校准概览 | `ModelBaselineCard`、`DeviceCalibrationListRow`（E 值 + 来源徽标） | 徽标：会话/标定点/P6/型号四态 |
| M2 会话进行中 | `AnchorMap`（锚 pin + 50 m 虚线圈 + 帧点 + 帧群中心环）、`SessionProgressRing`、`AbortWarningBanner` | 地图复用现有 flutter_map 栈 |
| M3 结果 | `BeforeAfterCompare`、`ThresholdRuler`（刻度= max(10,E,min(acc,100))，两区文案：「暂不告警 · 可能是定位波动」/「确认出栏 · 发出告警」+ 可展开解释） | 含 B4 失效提示态 |
| M4 调节 | `GuardrailSlider`（0.5×–2×，双虚线护栏端点）+ `SensitivityPreviewRuler`；**失效态：滑杆标灰 + 重新设置引导** | 保存 → PUT threshold-override |
| W1/W2 | fleet 表 + 三层值卡 + 窗口分布条图 + 会话历史表；口径切换时间点标注 | Web 与 Mobile 共用 API |

i18n 键前缀：`calibration*`（会话）、`thresholdOverride*`（调节）、`qualityLayers*`（三层展示）——arb 双语同步，实现文案唯一来源。

### 6.3 权限

- owner：会话 + 调节 + 只读三层；
- worker：只读（沿用现有角色模型）；
- admin（平台）：①金标准全套 + 点位库。

## 7. 分期〔B7 拆分〕

| 期 | 内容 | 依赖 | 可独立验收 |
|---|---|---|---|
| **P0 接入链** | hdop/satelliteNum 解析+落库+上下文携带 | 无 | 单测 + 设备 86 抽样 |
| **P1a 服务端** | 引擎演进（§2 全部）+ StaticErrorResolver/P6（开关 off）+ 会话表/API/回写 + threshold-override + admin 回写 | P0 | S1–S5 加维度回归全绿；**上线即开始积累 P2 语料** |
| **P1b Mobile** | M0–M4 全画面 | P1a | 原型保真走查 + verify_claims |
| **P2** | Web W1/W2 + HDOP 分档标定（E 按 HDOP 档实测，替代 §2 系数表）+ P6 灰度全量评估 | P1a 语料 | — |

## 8. 验收标准

1. 〔B8 修订〕hdop/satellite_count 解析+落库链路单测绿；**真机抽样两台、双通道（用户指定，2026-12-18）**：306（`0fb992`，AGENTIC，三字段已实发实证）、514（`126572`，**TB 直连通道**，accuracy 已达、hdop/satelliteNum 待 P0 后抽样）——306 落库率 ≥70%；fleet 级覆盖率待新固件铺开后复验（标注在 W1）；
2. 自助会话全旅程（M0→M3）真机走通（验证设备：`0fb992`/306 或 `126572`/514 执行一次完整标定停放）：≥20 帧合格会话回写 e_static；离圈会话自动作废；**杀 App 后 24 h 会话自动 ABANDONED(SESSION_TIMEOUT)**〔B5〕；
3. 门槛回归：S1–S5 全绿 + 新维度用例（坏几何帧跳过、HDOP 系数三档、速度证据替代步数、**accuracy=300 帧的 T 按 100 封顶**〔B3〕）；
4. 护栏：PUT 越界 400；**E 更新后 override 失效路径**（引擎忽略 + GET overrideValid=false + UI 标灰）〔B4〕；DELETE 恢复；
5. 旧固件设备行为与现状逐字节一致（三字段 NULL 退化路径单测）；
6. P6：开关 off 时 fleet 无变化；on 后验证设备（306/514 任一积累 ≥50 帧 accuracy）的 e_static_source=REPORTED_ACCURACY 且值=近 7 天 accuracy P90〔B6〕；
7. admin 检验会话结束后 e_static 更新（①打通，e_static_source=CALIBRATION_SESSION）；
8. `e_static_source` 列迁移：存量 details JSONB 值回填正确（CALIBRATION_POINT 原值保留）〔B1〕；**重算后新写入的 details 不再含 staticSource 键**〔R3〕；
9. UI：双端对照原型走查（prototype-to-flutter-fidelity）+ verify_claims 门禁零 FAIL。
