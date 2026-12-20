# 标定生命周期与 E 时间语义 Spec（#141 后继：绑前强制标定 + 重标定触发 + E 滑窗/变点/GNSS-only）

> 状态：**v1.3（第三轮联合评审已回填，已批准基线上的增补）**（未批准不动码；本文涉 Flyway 迁移与会话创建语义变更，按工作区改码契约属"须用户确认后才能编码"清单）。
> v1.3 变更（2026-12-20 第三轮联合评审回填 8 项：P1-1 A7 放行分支显式接入 `AppResourceOwnershipGuard.requireDeviceInTenant`（§3.2 A7，纠正 v1.2 S6"保留租户守卫"在代码上不成立的判断）、P1-2 未入库设备分流防 enforce=on 死锁（§1.6 注 + §3.2 A4）、P2-3 §4.3 括号注残留错误删除 + A6 显式支持置 NULL 清除（§3.2 A6）、P2-4 OQ8/§1.7 权限口径统一为类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`、P3-2 §3.3 补 `locating-device-types` 键；P2-1/P2-2/P3-1 为 plan 侧修订（markTrustStart 判别逻辑 / T8 下界落点 / INSERT 防竞态），见 plan v1.3）。
> v1.2 变更（2026-12-19 第二轮语义走查评审回填：S1 绑定校验排除失效会话落仓储层、S2 A5 失效范围=全部 COMPLETED+验收 4② 断言、S3 变点窗数 ≤K 不判定、S4 effective_since ≤now 上界钳位、S6 A7 仅放行安装过滤保留租户守卫、S7 A5 补 operator 审计、勘误 :37-48）。
> v1.1 变更（2026-12-19 只读评审回填，代码引用均已复核）：ISS-01～ISS-09 全部应用，无异议项——3 major：§3.2 A7 未绑定设备读取/重算载体、§2.1+M3+验收 5 effective_since 定向写保护（threshold_override_m 先例）、§2.1+§3.4 markTrustStart 写 Port；6 minor：§2.1/§4.2 剪除与开关互作用、§2.1/OQ11 重绑不重置、§2.4 分档观察期与降档/刷新时机、§3.3 配置键 `smartlivestock.` 前缀、§1.2/OQ12 租户从属校验、§2.5 静态别名与充电注释清理；forgottenItems 6 条并入 §6（FR1–FR5 行 + A3 行改标）。
> 用户要求依据（2026-12-19 裁决四条，本 spec 全部章节的源头）：
> ① **标定是设备关联牛只前的必要条件**（设备不支持充电，无"充电标定"一说，废止 `2026-12-18-e-estimation-recalibration-design.md` §3"充电即标定"运营约定）；
> ② **硬件更换 / 固件升级 / 定位参数调整时需重新标定**；
> ③ **E 计算支持指定起点时间或滑动窗口——历史大误差不得影响当前 E**，引入数学统计方法；
> ④ **栏舍有顶棚无 GPS——栏舍帧多为 LBS/降级定位，GNSS/LBS 需区分对待**。
> 前置：#141 已上线（MR !111 服务端 + !112 P0/P1a + !117/!118/!119 P1b 及复测收章）；正本链：`2026-12-18-e-estimation-recalibration-design.md`（语义）→ `2026-12-18-device-static-calibration-feature-spec.md` v1.2（产品化）→ `2026-12-18-device-static-calibration-plan.md`（实施）。关联：`2026-12-13-gps-drift-governance-design.md`、`2026-12-16-exit-alert-sla-roadmap.md`。
> 本文断言来源：2026-12-19 三路只读研究（绑定流程 / E 估算时间语义 / GNSS 判别，含 test 库 172.22.1.123 SQL 实测），file:line 均已抽查核对；凡研究未覆盖处显式标注**待验证**。

## 0. 范围与不做范围

**本 spec 覆盖**：设备标定生命周期（绑前强制 + 重标定触发）、E 估算时间语义重构（信任起点 / 滑窗 / 变点 / GNSS-only 过滤 / 半径调优）、配套数据模型 / API / 配置 / 兼容回滚。

**不做**（防蔓延）：不写任何实现代码；不改引擎 (a)/(b) 告警判定逻辑与 S1–S5 已验证语义；不动 `candidates()` 静置确认链路（#141 B1 约定延续）；不实现固件升级自动监听（事件载体先走人工 API，见 OQ4）；HDOP 分档标定细化归 P2/C2；Web 端 W1/W2 归 P2/C1；三层轨迹架构归 C6。

---

## 1. 设备生命周期模型（裁决①②）

### 1.1 目标生命周期

```
入库 INVENTORY → 激活 ACTIVE → 【强制标定会话 COMPLETED】→ 绑定牛只（installation）
    → 使用（E_static 生效，引擎门槛随 E）
    → [换硬件 | 固件升级 | 定位参数调整] → 标定失效（invalidated）→ 重标定 → 重新生效
    → 解绑 →（设备回到"已标定未绑定"态，可直接再绑定直至标定失效）
```

设备生命周期状态机（`devices.status` CHECK `IN('INVENTORY','ACTIVE','OFFLINE','DECOMMISSIONED')`，`smart-livestock-server/src/main/resources/db/migration/V3__create_iot_tables.sql:12-13`）不变；**标定维度是叠加在设备之上的独立资格态**，不新增 devices.status 枚举值。

### 1.2 结构性冲突：绑前标定 vs 现行"已绑定才能标定"（须先裁决，OQ1）

裁决①要求标定先于绑定，而 #141 已上线逻辑顺序倒置：

- 会话创建守卫 `CalibrationSessionService.requireCalibratableDevice`（`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/quality/CalibrationSessionService.java:327-336`）= 设备 ACTIVE **且** `findActiveInstallation(deviceId).isPresent()`，否则 `DEVICE_NOT_ACTIVE`（i18n 佐证 `messages_zh.properties:535`"…或当前没有未移除的安装"）。
- `device_calibration_sessions.farm_id BIGINT NOT NULL REFERENCES farms(id)`（`V20261219120000__device_calibration_sessions.sql:36-56`），farm 归属靠安装链解析；admin 回写路径未安装设备直接跳过写行（`ranch/infrastructure/acl/CalibrationWritebackAdapter.java:76-83,145-151`）。

**放行方案（建议，待裁决 OQ1）**：

- `requireCalibratableDevice` 拆分：ACTIVE 必查；活跃安装检查改为**可选**——未绑定 ACTIVE 设备允许创建会话（仅限 `RANCHER_SESSION` source；admin 回写仍按现逻辑）。
- farm 归属：**方案 A（推荐）**——会话创建请求路径已带 `farmId`（现有 POST 语义），未绑定设备会话的 `farm_id` 直接落请求路径 farmId；绑定校验（§1.3）只认设备维度有效会话，不校验会话 farm 与绑定 farm 一致（换牧场标定→另一牧场绑定不阻断；**待验证**：是否需要"跨牧场绑定要求重标定"的从严口径）。**方案 B**——`farm_id` 放宽为可空，绑定时回填；迁移与回填逻辑更重，不推荐。
- 从属校验缺口补齐（评审 ISS-08）：现行会话创建只做 `verifyFarmOwnership`（牧场存在 + 租户匹配，`CalibrationSessionController.java:39`），对设备仅查 ACTIVE + 安装存在——`findDeviceLifecycleStatus` 是裸 `findById` 无租户过滤（`ranch/infrastructure/acl/IoTQueryPortImpl.java:328-334`）。绑前放行后，任意 ACTIVE 未绑定设备可被落到路径 farmId 名下写 `farm_id NOT NULL` 行（可跨牧场、潜在跨租户）。因此**会话创建时必须校验设备所属租户与路径 farm 的租户一致**（经既有查询端口补设备租户读取）；是否需要更强的设备↔牧场从属校验登记 OQ12。

### 1.3 绑定校验规则（三路写入点同时挂，缺一即旁路）

全仓主代码仅 3 处 `new Installation(` 写入点（grep 证实；`iot/infrastructure/persistence/mapper/InstallationMapper.java:22` 为读映射）：

| # | 写入点 | 现行校验链 | 本 spec 增挂 |
|---|---|---|---|
| W1 | `InstallationApplicationService.install()`（`iot/application/InstallationApplicationService.java:36-57`） | 设备存在(37-39)→ACTIVE(40-43)→设备无活跃安装(44-47)→牛无同类型活跃安装(48-52)→写安装(53-55) | 在 ACTIVE 校验之后、写安装之前插入标定校验 |
| W2 | `TbDeviceProvisioningService.provision()`（`iot/application/TbDeviceProvisioningService.java:305-317`，直接 new Installation 保存） | TB profile/familyPrior/validateLivestock(212,477-485)/已装冲突(215-220)/INVENTORY 自动 activate(267-273) | 同一标定校验组件，activate 之后、建安装之前 |
| W3 | `DeviceHubProvisioningService.persistProvisionedDevice()`（`iot/application/DeviceHubProvisioningService.java:222-231`） | INVENTORY 自动 activate(212-218)→带 livestockId 直接建安装(222-231) | 同上 |

**校验规则（单一组件，三路复用）**：

1. **设备类型白名单**：仅对有定位能力的设备类型强制（`TRACKER`；是否含带定位的 EAR_TAG 型号**待验证** OQ10——前端标定总览已按 `d.type==gps` 过滤先例，`Mobile/mobile_app/lib/features/calibration/presentation/calibration_controller.dart:60-66`）。非白名单类型（CAPSULE/无定位 EAR_TAG）直接放行，不得错误卡死。
2. **有效标定判定**：复用 `StaticErrorResolver` 优先级 1 同源查询——最新 `COMPLETED` 会话（`DeviceCalibrationSessionRepository.findTopByDeviceIdAndStatusOrderByEndedAtDesc(deviceId,"COMPLETED")`，`ranch/domain/repository/DeviceCalibrationSessionRepository.java:26-27`）+ `ended_at` 在有效期内（§1.4）+ `e_p90` 非空 + **`invalidated_at IS NULL`**（评审 S1：失效排除必须落在**仓储查询本身**——若仅 resolver 内存过滤，绑定校验先经同一查询命中"已失效但最新"的会话，裁决②被换硬件绕过；查询签名同步加条件，绑定校验与 resolver 同源防层级断裂）。**绑定校验是"存在有效会话"的存在性判断，不重算 E**。
3. **失败语义**：抛新错误码 `DEVICE_CALIBRATION_REQUIRED`（HTTP 409 STATE_CONFLICT 族或 422，实现时对齐现有 ErrorCode 习惯）+ 双语 message `error.deviceCalibrationRequired`（`messages_zh/en.properties` 同步）；Mobile `ApiException.message` 即后端 i18n 文案自动透出（`Mobile/mobile_app/lib/core/api/api_exception.dart:10-13`），两处绑定入口（牛详情 `livestock_detail_page.dart:1113-1133`、设备页 `devices_page.dart:463-466`）无需改文案逻辑。
4. **校验时机口径**：**绑定时刻一次性校验**（存在有效会话即可绑定）；绑定后标定自然过期（30 天滚动失效）不回溯阻断已绑定关系，仅触发"重标定待办"提示 + 下次绑定时再校验。持续强校验（过期即强制解绑）**不建议**（误伤运营；若用户要求从严升级为裁决项，见 OQ2）。

**admin 批量导入表态**（研究风险项闭环）：`TbDeviceProvisioningService.importDevices`（133-144）只激活不建安装、自动 activate（381-388）——批量激活**不触发也不要求**标定（标定要求只挂在"建安装"这一步）；未标定设备被批量置 ACTIVE 是合法中间态，后续任何建安装路径（含 W2/W3）都会被校验拦住，无静默绕过。

### 1.4 有效标定的定义与有效期

| 维度 | 定义 | 依据 |
|---|---|---|
| 会话级有效期 | `COMPLETED` 且 `ended_at ≥ now − 30 天`（沿用 `StaticErrorResolver.SESSION_LOOKBACK`，`ranch/application/quality/StaticErrorResolver.java:47-48`） | #141 已上线口径，不引入新常量；是否可配（`smartlivestock.calibration.session-validity-days`，§3.3）归 OQ7 |
| "已标定"≠"永久有效" | 30 天滚动窗意味着绑定时有效、随时间自然失效 | 研究绑定流程风险项 3 |
| 事件级失效 | 换硬件 / 固件升级 / 定位参数调整 → 立即失效（不等 30 天），载体见 §1.5 | 裁决② |

### 1.5 重标定触发（裁决②）

**事实约束**：现行系统对三类触发**无任何事件载体**——`devices.firmware_version`（`V3__create_iot_tables.sql:15`）字段存在但无变更监听；换硬件保留原 `device_id` 时，旧硬件测得的 COMPLETED 会话继续作为最高优先级 E_static 长达 30 天（估算器研究风险 R6）。

**设计（初期人工载体 + 为自动监听预留）**：

1. **失效载体**：`device_calibration_sessions` 加 `invalidated_at TIMESTAMPTZ` + `invalidation_reason VARCHAR(30) CHECK IN ('HARDWARE_SWAP','FIRMWARE_UPGRADE','LOCATION_PARAM_CHANGE','MANUAL')`。`StaticErrorResolver` 的会话新鲜度判定增加"`invalidated_at IS NULL`"条件——失效会话立即跌出优先级 1，E 顺位下落至 CALIBRATION_POINT → P6 → MODEL_DEFAULT（现链语义，`StaticErrorResolver.java:25-41`）。
2. **联动失效**：失效事件同时写 per-device `effective_since`（§2.1）= 事件时刻，切断旧帧对滑窗/点检测/P6 的影响——否则 512@`0fb98e` 式降级期旧帧会混入新窗口（GNSS 判别研究风险项）。
3. **写者**：初期**人工 admin API**（§3.2 端点 5）；换硬件/固件升级由现场或运营在事件发生后手动登记。自动监听（固件版本 diff、硬件序列号变更检测）**明确不做进本期**，列为 P2 候选（OQ4）。
4. **重标定引导**：失效后设备回到"待标定"态；已绑定设备的 UI 呈现（质量页警示）归前端任务，本 spec 只保证查询 API（§3.2 端点 3）能表达"标定失效"状态。

### 1.6 阻断与引导语义（前端挂点，研究事实映射）

| 挂点 | 现状 | 本 spec 动作 |
|---|---|---|
| 牛详情绑定（`livestock_detail_page.dart:965-972` 候选列表 `loadDevices(unboundOnly:true)`，Key `bind-device-{id}` :1094，`_install` :1102→1113-1133） | 候选列表不带标定状态，用户最后一步才收到失败 | `/devices` 列表响应加 `calibrationStatus`（§3.2 端点 3），候选行标"待标定"徽标；点击仍可能失败时错误文案自动透出（§1.3 规则 3） |
| 设备页绑定弹窗（`devices_page.dart:439-493`） | 同上 | 同上；错误 toast 直接可用 |
| TB 向导（`tb_device_wizard_sheet.dart` 扫码→preflight→选牛 :42,117-125；`tb_device_wizard_controller.dart:49-63`；`devices_api_repository.dart:270-297`） | Preflight record（`TbDeviceProvisioningService.java:541-548`）无标定字段 | preflight 响应加 `calibrationStatus`，向导在选牛前给出"请先完成标定"步骤引导 |
| 引导跳转 | 设备详情页已有标定入口卡片 Key `device-detail-calibration-entry`（`device_detail_page.dart:296-309`），路由 `AppRoute.calibration('/calibration')`（`app_route.dart:62`） | 错误提示中的"去标定"跳转挂既有路由，不新增页面 |
| 标定总览 | 未安装设备 404（`DeviceNotCalibratableException`）被剔除（`calibration_controller.dart:60-80`） | §1.2 放行后此过滤失效——总览需包含未绑定待标定设备；**前端改造随本 spec 前端任务执行** |

**未入库设备分流（第三轮评审 P1-2，防 enforce=on 死锁）**：TB 向导 preflight `localDeviceId` 为空（设备未入库）→ 引导先走**无 livestockId 的 provision/导入**入库 → 标定 → 再带牛 provision——enforce=on 时 gate 抛 409 会连事务内自建设备行一起回滚（W2 `TbDeviceProvisioningService.provision` :188 事务内 :260-266 自建设备行；W3 `DeviceHubProvisioningService` :90-100 事务内 :203-208 同构），设备不存在则标定无从谈起（死锁）。无牛 provision 入口在真实 UI 的可发现性**待人工走查**（不可发现则死锁升级）。

### 1.7 豁免边界

| 豁免 | 规则 | 备注 |
|---|---|---|
| 非定位设备类型 | 白名单外直接放行 | §1.3 规则 1 |
| admin 强制绑定 | 建议走独立 admin 通道（或 install 请求带 `force=true` + 类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")` 限制，权限口径随 OQ8——第三轮评审 P2-4），写审计字段（操作人/原因） | 是否需要、权限口径归 OQ8；强制绑定不产生有效标定，仅越过校验 |
| 存量已绑定设备 | grandfather，见 §4.1 | 不回溯 |

---

## 2. E 时间语义（裁决③④）

### 2.1 per-device effective_since 信任边界

**语义**：E 各来源（滑窗/点检测/P6）的样本查询下界从固定 `now − 窗长` 改为 `max(effective_since, now − 窗长)`——起点之前的帧一律不参与，历史大误差期可被整体剪除。

**开关独立性（评审 ISS-04）**：effective_since 硬剪除**独立于** `smartlivestock.gps-quality.e-window-semantics` 开关——rolling（上线默认）与 sliding 两模式下均作为滑窗 / 点检测 / P6 样本查询的下界；因此 rolling 阶段 A6 指定起点纠偏即可用，不依赖 sliding 灰度进度，灰度期即可完成裁决③的"指定起点纠偏"。

- **存储**：`device_gps_quality` 加列 `effective_since TIMESTAMPTZ`（可空；NULL = 未设置，回退现行为，兼容开关的载体之一）。
- **写者三处**：
  1. **绑定成功时**：三路安装写入点（W1/W2/W3）在安装保存成功后经 §3.4 Port 写操作 `markTrustStart(deviceId, now)` 落值（ranch 侧适配器实现，评审 ISS-03——iot 层不直写 ranch 表；语义：绑定即"设备进入当前工作环境"的信任起点；不早于 hdop 列生效时刻，见下）。**重绑不重置（评审 ISS-05）**：`markTrustStart` 仅在现有 `effective_since` 为 NULL（首次绑定）时写入；未发生失效事件的解绑→再绑（同牧场换绑/误操作重绑）**保留原值**——标定未失效即环境信任未变，重置会清零 E 样本窗、短窗期 E 落 MODEL_DEFAULT 15 m、阈值护栏随之上抬告警收窄；绑定牧场变更场景是否刷新归 OQ11。
  2. **硬件事件**：§1.5 失效登记时写 `effective_since = 事件时刻`。
  3. **手动 API**：admin 对污染期显式剪除（如 307@`0fba16` 式放牧污染段），`effective_since = 指定起点`——即裁决③"指定起点时间"的运营入口；滑窗是常态，指定起点是纠偏手段，二者叠加而非二选一。
  - 写者 2/3 均在 ranch 侧（A5/A6 admin 端点），与写者 1 共用同一持久化保护路径（见下）。
- **上界钳位（评审 S4）**：服务端强制 `effective_since ≤ now`——A6 请求校验 + 全部写者定向写入前钳位；误录未来时刻会剪除全部帧、E 静默落 MODEL_DEFAULT 15 m（护栏上抬、告警收窄且无告警可观测），必须挡在写入前。
- **下界钳位**：服务端强制 `effective_since ≥ 2026-12-18 12:00 UTC`（P0 部署、hdop/satellite_count 列生效时刻，`V20261219100000__gps_hdop_satellites.sql`；SQL 实测首批 hdop 帧 306@`0fb992` 12:42:45 UTC 起）——此前历史帧无法回溯分类（NULL 四种成因不可区分），GNSS-only 过滤对其无意义。钳位作用于全部三个写者（markTrustStart / A5 / A6）。
- **持久化保护（评审 ISS-02，照 `threshold_override_m` 先例）**：`device_gps_quality` 的保存走 findById→`DeviceGpsQualityMapper.updateEntity` 整行逐字段拷贝（`ranch/infrastructure/persistence/JpaDeviceGpsQualityRepositoryImpl.java:24-29`），且 recompute 构建的是不含新列的新 domain 对象——若把 `effective_since` 纳入 mapper 拷贝路径，夜间 03:20 cron、会话完成同步 recompute、confidence 降级等每次整行保存都会把它写回 NULL，信任起点静默失效，裁决③硬剪除被掏空。因此：① `effective_since` **不进** `updateEntity` 拷贝路径（mapper 注释按 threshold_override_m 同款明示豁免）；② recompute 构建的 domain 对象**不含**该字段；③ 写入仅经定向 update（如 `updateEffectiveSince(deviceId, instant)`，影响行数 = 0 时定向 INSERT 最小行、补齐 NOT NULL 列默认值）——"recompute 后 effective_since 保留"写入验收 5。
- **持久化行语义升级**：`DeviceGpsQualityRecomputeService` 现将 `window_start/end` 写为装饰性 `now−30d/now`（`ranch/application/quality/DeviceGpsQualityRecomputeService.java:83-84`，估算器研究 R8）；effective_since 生效后 `window_start` 改写真实估算窗下界（真实起点 = `max(effective_since, 滑窗最老合格窗起点)`），使三层接口展示可解释。

### 2.2 样本滑窗（最近 N 合格窗 + 最大年龄）

**替代纯 30 天日历窗**（现状：`HistoricalRestQualityProvider` `LOOKBACK=30d`、起点恒为调用时刻回滚（:48,75-77），窗内所有合格 2h 窗等权进跨窗中位数（:109-110），一次历史大误差期可持续抬高 E 最长 30 天——研究风险 R1 主路径）：

- **窗口集选择规则**：从最新 2h 桶向过去扫描，收集**最近 N 个合格窗**（合格判定沿用：≥5 帧 + stepUnchanged + 窗散布 P90 ≤ 100 m + motion ≤ 0.15g，`HistoricalRestQualityProvider.java:49-54,92-98`）；单窗 `report_time` 距今超过 **maxAge**（默认 7 天，待验证）则停止收集。输出仍为跨窗中位数（#141 D1 语义不变，变的只是窗口集构成）。
- **N 默认 8**（= 约 16 h 有效静态样本；数据无支撑，标注**待验证**，上线前用 306@`0fb992`/514@`126572` 会话前后数据回放定参，OQ7）。
- **帧数不足退化**：滑窗内合格窗数 = 0 → 该源返回空，`StaticErrorResolver` 正常顺位下落（不为凑数放宽合格线）。
- **点检测同步改造**（研究风险 R4）：`CalibrationPointStaticSource` 的 `staticMinFrames=20` 计数从"滚动 30 天累计近点帧"（:81-83）改为**滑窗范围内计数**——杜绝四周前的 20 个劣质近点帧单独点亮 CALIBRATION_POINT 并把旧窗 P90 带进中位数。
- **P6 同步收窗**（研究风险 R5）：`ReportedAccuracyStaticSource` 7 天窗（:34-38）叠加 `effective_since` 下界与 GNSS-only 过滤（§2.4）；该源默认关（`p6Enabled=false`）不变。
- **半开桶策略**（研究风险 R9，OQ6）：2h 桶按 UTC epoch 对齐（`HistoricalRestQualityProvider.java:84,148`、`CalibrationPointStaticSource.java:76-78`），effective_since/指定起点几乎必落桶中间——**建议**：起点所在桶的起点前帧剔除、桶内剩余帧正常参与"≥5 帧"判定（半开桶），保证起点语义精确；备选（实现更简）：起点所在桶整桶剔除。待用户裁决。

### 2.3 变点规则（最近 K 窗政权切换）

在 §2.2 滑窗之上：

```
recent  = 最近 K 个合格窗的（窗散布 P90）中位数
trailing = 滑窗全集（N 窗）中位数
若 recent < ratio × trailing（默认 ratio=0.5，K=3，均待验证）：
    E 采用新近政权——只用最近 K 窗计算（跨窗中位数改为 recent）
```

- 方向**单侧**（改善向）：历史大误差（trailing 高）被近期良好窗（recent 低）按规则切掉——直接落实"历史大误差不得影响当前 E"。恶化向（recent > 2×trailing 之类）**本期不处理**（恶化应走重标定流程与告警，自动降 E 反而收窄门槛增加误报；见 OQ5）。
- **窗数保护（评审 S3）**：合格窗数 ≤ K 时 recent 与 trailing 集合重合，比值判定无意义——此时**不做变点判定，维持全集中位数**；仅当合格窗数 > K 时执行比较。
- 与 effective_since 关系：变点是窗集内的自动统计，effective_since 是硬剪除——先剪除后变点，互不替代。

### 2.4 GNSS-only 窗过滤（裁决④）

**判别器（GNSS 判别研究结论）**：`hdop IS NOT NULL` 作为 GNSS 帧正向判别器**可靠但仅对 ≥2026-12-18 12:00 UTC 数据成立**——4.7 固件 hdop/satellite_count/accuracy 三字段 100% 同生同灭（12-19 当天 314/314/314，0 个 accuracy-only）；有 hdop 帧散布 P50=3 m，同设备（511@`1264f9`）无 hdop 帧 P50=33–73 m，差一个数量级。`hdop IS NULL` **不能**反推 LBS（列生效前老固件/无 fix/服务器旧链路四种成因混杂不可回溯）。

**应用范围（四条查询全部加过滤 + effective_since 下界）**：

| 查询 | 位置 | 现状 |
|---|---|---|
| rest 帧滑窗 | `iot/infrastructure/persistence/SpringDataDeviceTelemetryLogRepository.findRestFrames`（:84-95） | 仅 activityClass='rest'+motion+坐标非空非零，无定位方式过滤 |
| 会话 liveStats | `IoTQueryPortImpl.findTrackPoints`（:337-344） | 仅 100 m 半径，无精度/activity/fix-type 过滤 |
| admin 回写窗 | `CalibrationWritebackAdapter`（:87-101，连 step/motion/activity 都不过滤，注释明示 step-agnostic） | 100 m 半径 + ≥20 帧 + 最近秩 P90 |
| P6 accuracy 采样 | `SpringDataGpsLogRepository.findAccuraciesByDeviceIds`（:123-131） | 仅 recordedAt BETWEEN + accuracy IS NOT NULL——老固件降级帧声称值（声称 15-37 m、实散 89-184 m，512@`0fb98e`）会系统性低估 e_static |

**旧固件退化路径（关键，否则 fleet 大多数设备无法标定/估算）**：

- **设备级分档**：设备在观察期内从无 hdop 键 → 判为旧固件链路（LEGACY 档），GNSS-only 过滤对该设备**禁用**，回退现行无过滤逻辑（与围栏闸门"hdop NULL=unknown 永不跳过"语义一致，`ThreeLevelFenceAlertEngine.java:110-124`）；有 hdop 键 → GNSS 档，过滤生效。分档判定三要素落字（评审 ISS-06）：
  - **观察期**：判定窗口 = 该设备当前估算窗（rolling = 30 天滚动窗；sliding = §2.2 滑窗集；标定会话取会话窗本身），随 recompute 滚动重判——不是自 2026-12-18 起的一次性固定窗口。
  - **升档（→GNSS）/降档（→LEGACY）翻转条件**：观察窗内带 hdop 帧数 ≥ `gnss-tier-min-frames`（默认 1，presence 语义：新链路证据一帧即足）判 GNSS 档；recompute 时观察窗内 0 带hdop 帧则降 LEGACY（GNSS 档设备固件退化停发 hdop 自动降档、过滤停用，估算/标定链路不中断），LEGACY 设备升级固件后随新帧出现自动回升。`gnss-tier-min-frames` 默认值并入 OQ7 回放定参。
  - **M4 物化列刷新时机**：`gnss_link_tier` 随每次 recompute（夜间 cron / 会话完成同步 / A5 失效触发）随行重算写入；M4 不建列时走运行时判定（同规则、结果一致，仅多一次查询开销）。
- **标定会话不依赖 hdop 存在**：绑定必要条件（§1）的会话帧质量判定不得以 hdop 为前提，老固件设备按 LEGACY 档走现行口径；HDOP 分档标定细化归 P2/C2。
- **数值闸门不混用**：hdop>5 数值阈值无现网触发样本，且存在"好 HDOP 0.93 + 283 m 坏 fix"反例（511@`1264f9`，`docs/testing/2026-12-19-p1a-verification-report.md` §1）——本 spec 只用**presence 闸门**（有无 hdop），HDOP 数值分档留 P2/C2。
- **开关**：`smartlivestock.gps-quality.gnss-only-filter = on | off`（默认 off 灰度起步，§4.2；键前缀说明见 §3.3）；off 时四条查询行为与现状逐字一致。

### 2.5 点检测半径调优 100 → 50 m（并入）

- **依据**：P1a 现场实证 CALIBRATION_POINT 受畜栏放牧污染——307@`0fba16` = 34.43 m ≈ 3× RTK 真值 9.9（`docs/testing/2026-12-19-p1a-verification-report.md` §5；会话是准源，点检测半径调优已在 P1a 待办）。
- **改造**：`GpsQualityProperties.CALIBRATION_RADIUS_M=100.0` 从编译期常量（`ranch/application/quality/GpsQualityProperties.java:90`，public static final）改为可配 `smartlivestock.gps-quality.calibration-radius-m`（§3.3），**默认 50**；所有引用处（静态点近点判定、会话 liveStats 100 m 半径 `CalibrationSessionService.java:249`、admin 回写 100 m `CalibrationWritebackAdapter.java:99`）统一引用同一配置值——**待验证**：引用处逐一确认（研究列了三处，实现时 grep `CALIBRATION_RADIUS_M` 与字面 100.0 双查）。
- **静态别名处理（评审 ISS-09，具体障碍点名）**：`CALIBRATION_RADIUS_M` 被静态别名引用，转实例配置需逐一处理——`CalibrationSessionService.COLLECT_RADIUS_M`（:50，`private static final` 静态初始化别名，须删除改实例字段/构造传参）、`CalibrationPointStaticSource.java:73`、`CalibrationWritebackAdapter.java:99,106`（静态引用，改为注入 `GpsQualityProperties` 实例读取）；处理方式 = 常量移除 + 构造注入，不留静态旁路。
- **措辞同步清理（评审 ISS-09）**：`application.yml:188` 注释 "Devices parked/charged within 100 m of one self-calibrate" 与裁决①"设备不支持充电、无充电标定"相抵，半径/配置化改造时同步改写；并 `grep -rn "charged\|充电"` 全仓清扫同类措辞（含前端文案与 docs 归档件的甄别——归档历史快照不改，只清活代码）。
- **与 §2.2 联动**：半径收窄 + 近点计数改滑窗内，双保险防放牧污染。

### 2.6 各 E 来源时间语义汇总（改造后）

| 来源 | 窗口/起点 | GNSS-only | 备注 |
|---|---|---|---|
| CALIBRATION_SESSION | 会话锚定窗 [started_at, ended_at]（唯一真起点窗，不变）+ 30 天滚动有效 + invalidated_at NULL | 会话内按设备分档（GNSS 档过滤 / LEGACY 档不过滤） | 权重因绑前标定升高，LBS 混入风险随之放大（研究风险 R10）——50 m keep-in 只防"搬走"不防"原地漂移"，本期靠 §2.4 分档缓解，彻底解法归 C6 三层轨迹 |
| CALIBRATION_POINT | 滑窗（N 窗 + maxAge）+ effective_since | 同上 | 近点计数改窗内（R4）；半径 50 m（§2.5） |
| REPORTED_ACCURACY（P6，默认 off） | 7 天 ∩ effective_since | 开启灰度时同步启用过滤（R5） | — |
| MODEL_DEFAULT | 无时间语义 | — | 兜底不变 |

> 注（评审 ISS-04）：表中 CALIBRATION_POINT / P6 行的 effective_since 硬剪除独立于 `e-window-semantics` 开关，rolling / sliding 均生效；CALIBRATION_SESSION 锚定窗不受 effective_since 影响（会话自身即信任证据）。

---

## 3. 数据模型与 API 变更清单

### 3.1 Flyway 迁移（编号实现时定，均纯增量可回滚）

| # | 迁移 | 内容 | 回滚 |
|---|---|---|---|
| M1 | `device_calibration_sessions` 放宽/归属方案 | 按 OQ1 裁决：方案 A 无迁移（farm_id 落路径值）或方案 B `DROP NOT NULL` | 方案 B：`SET NOT NULL`（前提无 NULL 行） |
| M2 | `device_calibration_sessions` 加 `invalidated_at TIMESTAMPTZ`、`invalidation_reason VARCHAR(30)` + CHECK | §1.5 失效载体 | DROP COLUMN |
| M3 | `device_gps_quality` 加 `effective_since TIMESTAMPTZ` | §2.1 信任起点（可空回退）；**随附持久化保护**：不进 `DeviceGpsQualityMapper.updateEntity` 拷贝路径、recompute 构建对象不含该字段、仅定向 update/insert 写入（照 `threshold_override_m` 豁免先例，评审 ISS-02，详见 §2.1） | DROP COLUMN |
| M4 | （可选，随 C2 预留）`device_gps_quality` 加 `gnss_link_tier VARCHAR(20)`（GNSS/LEGACY） | §2.4 设备分档物化，避免每次请求重算分档 | DROP COLUMN；若本期用运行时判定可不建 |

### 3.2 API / 端点（前缀 /api/v1，i18n 走 messages_*.properties）

| # | 端点/契约 | 变更 |
|---|---|---|
| A1 | `POST /farms/{farmId}/installations`（W1）及 TB/DeviceHub 建安装路径（W2/W3） | 增挂标定校验；失败 `error.deviceCalibrationRequired` 双语新增；admin force 通道见 OQ8 |
| A2 | `POST /farms/{farmId}/calibration/sessions` | 放行未绑定 ACTIVE 定位设备（§1.2）；`farm_id` 归属按 OQ1 |
| A3 | `/farms/{farmId}/devices` 列表响应 | 加 `calibrationStatus`（`VALID / EXPIRED / INVALIDATED / MISSING` + `lastSessionAt`、`eStaticSource`）——绑前引导与失效呈现共用 |
| A4 | TB preflight 响应 record | 加 `calibrationStatus` 字段（`TbDeviceProvisioningService.java:541-548` 扩展）；**未入库分流**（第三轮评审 P1-2）：preflight `localDeviceId` 为空（设备未入库）→ 引导先走无 livestockId 的 provision/导入入库 → 标定 → 再带牛 provision（enforce=on 时 gate 409 会连事务内自建设备行一起回滚，设备不存在则标定无从谈起——死锁，分流详见 §1.6） |
| A5 | admin 失效登记：`POST /admin/devices/{deviceId}/calibration/invalidation`，body `{reason, operator}`（reason ∈ HARDWARE_SWAP/FIRMWARE_UPGRADE/LOCATION_PARAM_CHANGE/MANUAL；operator 审计标识，口径对齐 §1.7——评审 S7） | **失效范围 = 该设备全部 `COMPLETED` 会话**（评审 S2：旧硬件测得的每一次会话均不可信，仅失效最新一条会让次新会话回落优先级 1、E 跳回旧硬件值）；写 invalidated_at（+reason）+ effective_since（§1.5/§2.1 联动）+ 审计日志；触发该设备 quality 重算 |
| A6 | admin 手动信任起点：`effective_since` 的手动设置并入 A5 或独立端点（实现时定） | §2.1 写者 3；**显式支持置 NULL（清除）**（第三轮评审 P2-3——照 `updateThresholdOverride`「A null clears the column」先例，作为 §4.3 回退通道） |
| A7 | `GET /devices/{deviceId}/gps-quality` | **放行未绑定设备**（评审 ISS-01，绑前标定读取闭环的承载端点）：现行 `DeviceQualityController.deviceQuality`（`ranch/interfaces/DeviceQualityController.java:42-53`）经 `installedSignals` 过滤，未安装设备直接 404"设备未安装或不存在"；未绑定设备即使完成会话（finish 同步 `recompute(deviceId)` 写行，`CalibrationSessionService.java:170`），前端读取仍被 `calibration_controller.dart:74` 的 404 过滤剔除，§1.6 行 5 闭环断裂。放行口径：**仅放行 `installedSignals` 过滤；放行分支显式接入 `AppResourceOwnershipGuard.requireDeviceInTenant(deviceId)`**（评审 S6 放行安装过滤 ≠ 放行租户过滤；第三轮评审 P1-1 升级——现行唯一租户校验就是 installedSignals 过滤本身，无 farmId 即无校验，跨租户枚举可读他租户设备；`iot/interfaces/support/AppResourceOwnershipGuard.java:42` 现成组件，含平台管理员旁路；跨租户 403（requireDeviceInTenant 生效）+ 平台管理员旁路行为加测试）；设备存在、ACTIVE、定位白名单类型即返回其 quality 行（"设备暂无定位质量数据" 404 保留给无行设备）；`GET /farms/{farmId}/gps-quality` 维持仅已安装设备不变。**重算载体口径**：未绑定设备的 quality 行仅由会话完成同步 recompute 与 A5/A6 写入路径创建/刷新；夜间 `recomputeAll()` 维持仅遍历已安装设备（`DeviceGpsQualityRecomputeService.java:37-48`，勘误自 :31-33）——未绑定设备无告警消费方，不纳入夜间滚动；标定总览列表数据走 A3 的 devices 列表 `calibrationStatus`（从会话表推导，天然覆盖未绑定设备），单设备质量详情走本端点，两条读取路径都不再被 404 过滤截断 |

### 3.3 配置项（`GpsQualityProperties` + application.yml，全部带默认值=可回滚）

> 键名前缀说明（评审 ISS-07）：现网真实读取块为 `smartlivestock.gps-quality:`（`application.yml:177`，`GpsQualityProperties` 绑定该前缀）——下表键名均为**完整前缀**（`smartlivestock.gps-quality.*` / `smartlivestock.calibration.*`），实现时不得照抄裸键，配错层级会导致开关默认值失效（开关类配置配错 = 灰度失控）。

| 键 | 默认 | 说明 |
|---|---|---|
| `smartlivestock.gps-quality.calibration-radius-m` | 50 | §2.5，替代编译期常量 100 |
| `smartlivestock.gps-quality.static-window.max-windows` | 8（待验证） | §2.2 N |
| `smartlivestock.gps-quality.static-window.max-age-days` | 7（待验证） | §2.2 maxAge |
| `smartlivestock.gps-quality.static-window.changepoint-k` | 3（待验证） | §2.3 K |
| `smartlivestock.gps-quality.static-window.changepoint-ratio` | 0.5 | §2.3 ratio |
| `smartlivestock.gps-quality.gnss-tier-min-frames` | 1 | §2.4 分档升档阈值（OQ7 回放复核） |
| `smartlivestock.gps-quality.gnss-only-filter` | off | §2.4 |
| `smartlivestock.gps-quality.e-window-semantics` | rolling | rolling=现行 30 天日历窗；sliding=§2.2/§2.3 新语义——E 语义总开关（effective_since 硬剪除独立于本开关，§2.1） |
| `smartlivestock.calibration.enforce-before-install` | off | §1.3 绑定强制总开关 |
| `smartlivestock.calibration.session-validity-days` | 30（可选） | OQ7：是否把 SESSION_LOOKBACK 硬编码常量提升为可配 |
| `smartlivestock.calibration.locating-device-types` | `[TRACKER]` | §1.3 规则 1 绑定校验定位类型白名单（plan T1 `CalibrationProperties.locatingDeviceTypes` 消费；第三轮评审 P3-2 补登记——本表自称配置全量清单，防逐键对账报"多出键"） |

### 3.4 跨上下文 Port（依赖方向：ranch → iot 单向）

绑定校验组件需要 ranch 层（标定查询）被 iot 层（安装写入）调用——沿用既有 Port+ACL 先例：iot→ranch 读有 `RanchQueryPort` + `RanchQueryPortImpl`（`iot/infrastructure/acl/RanchQueryPortImpl.java:17-33` 直接 import ranch 仓储）；ranch→iot 写有 `CalibrationWritebackPort`（`iot/domain/port/CalibrationWritebackPort.java:30-48`）+ ranch 侧适配器。**新增**：`CalibrationQueryPort`（iot/domain/port）+ ranch 侧适配器实现，暴露"设备是否存在有效标定"与"calibrationStatus"两个读操作；W1/W2/W3 只依赖 Port，不反向 import ranch。

**写方向补齐（评审 ISS-03）**：§2.1 写者 1（绑定成功写 effective_since）是 iot 层动作，仅读 Port 无法承载——`CalibrationQueryPort` 增加**写操作** `markTrustStart(deviceId, instant)`，由 ranch 侧适配器实现（内部走 §2.1 持久化保护的定向 update/insert 路径，含下界钳位与"仅 NULL 时写入"的重绑不重置口径）；三路安装写入点在安装保存成功后调用之。W1/W2/W3 对 effective_since 的依赖同样只经 Port，不直写 ranch 表。写者 2/3（A5/A6 admin 端点）本在 ranch 侧，不经此 Port。

---

## 4. 兼容与回滚

### 4.1 grandfather（存量绑定设备）

- 存量已绑定设备**不回溯强制补标定**：绑定事实豁免 §1.3 校验（校验只在"建安装"时发生，存量安装不受影响）。
- 存量 `COMPLETED` 会话继续按 30 天滚动有效；`invalidated_at` 对存量行恒 NULL（不失效）。
- 存量 `device_gps_quality` 行 `effective_since` 恒 NULL = 回退现行为，直到该设备发生绑定/失效登记/手动设置之一。
- 86/223 ONPREM 生产存量与 dev/test 同规则（OQ3 确认口径）。

### 4.2 开关与灰度

三个独立开关，按 dev → test → 86/223 顺序逐环境灰度（4 环境部署链沿用既有 playbook）：

1. `smartlivestock.calibration.enforce-before-install`：off 上线（先放行 A2 绑前标定 + 前端引导），确认无卡死投诉后开 on。
2. `smartlivestock.gps-quality.e-window-semantics`：rolling 上线，`sliding` 先在 dev 对 306/514 回放定参（OQ7）后再切。effective_since 硬剪除独立于本开关（§2.1）——rolling 阶段 A6 指定起点纠偏即可用，不依赖 sliding 切换。
3. `smartlivestock.gps-quality.gnss-only-filter`：off 上线，dev 对 511@`1264f9`（有 hdop 692 帧 P90 7 m vs 无 hdop 358 帧 P90 164 m 的同设备对照）验证过滤收益后切 on。

### 4.3 回滚路径

- 行为回滚 = 三个开关切回默认值，零代码。
- 数据回滚 = M2–M4 `DROP COLUMN`；M1 方案 B 需先确认无 NULL 行；effective_since 写入的历史值保留可审计——**effective_since 剪除无独立开关**（硬剪除独立于 `e-window-semantics`，rolling/sliding 均生效，与 §2.1/§2.6 注一致，第三轮评审 P2-3 删除本行原"storage-only，不参与逻辑当开关 off"残留错误）；回退通道 = 经 A6 恢复较早值或**置 NULL（清除）**——A6 显式支持传 null 语义清空（照 `updateThresholdOverride` threshold_override_m「A null clears the column」先例）。
- `candidates()`/静置确认链路回归断言延续 #141 B1 约定：同一输入输出逐字段一致（§5 验收 9）。

---

## 5. 验收标准（可测条目）

| # | 条目 | 判定 |
|---|---|---|
| 1 | 三路绑定阻断 | 未标定 ACTIVE TRACKER 经 W1（POST /installations）/ W2（TB 向导）/ W3（DeviceHub）建安装均失败且错误码/双语文案正确；已标定设备三路绑定成功——三路各一条集成测试（Testcontainers 或远程 testbed） |
| 2 | 类型豁免 | 白名单外设备（CAPSULE）无标定绑定成功，不报 deviceCalibrationRequired |
| 3 | 绑前标定闭环 | 未绑定 ACTIVE 设备创建会话 → 完成（≥20 帧）→ 绑定通过；会话 `farm_id` 按 OQ1 落值可查 |
| 4 | 有效期与失效 | ①`ended_at` 超 30 天会话不满足绑定校验；②A5 登记 FIRMWARE_UPGRADE 后，未满 30 天的会话**全部**立即失效（含次新会话——resolver 跌落优先级 2/3/4 可观测，评审 S2 断言） |
| 5 | effective_since 钳位与剪除 | 请求起点早于 2026-12-18 12:00 UTC 被钳位；构造"起点前大误差帧 + 起点后良好帧"夹具，E 只反映起点后；**定向写保护**（评审 ISS-02）：夹具设定 effective_since 后跑一次 recompute（单设备与 `recomputeAll` 各一），断言该列值不变（不被整行保存抹回 NULL）；**重绑不重置**（评审 ISS-05）：解绑→再绑（无失效事件）后 effective_since 保留原值 |
| 6 | 滑窗语义 | 夹具：30 天前若干大误差合格窗 + 近期良好窗——rolling 下 E 被抬高、sliding 下 E 只取最近 N 合格窗；`window_start` 落真实估算窗下界 |
| 7 | 变点规则 | 夹具：最近 K=3 窗中位数 < 0.5×trailing → E 采用 recent；ratio 不满足 → 维持全集中位数 |
| 8 | GNSS-only 过滤 | ①GNSS 档设备混入无 hdop 帧的窗被过滤（以 511@`1264f9` P90 7→164 m 实测差异作断言参照）；②LEGACY 档设备（全无 hdop）估算/标定链路不中断；③off 时与现状逐字一致 |
| 9 | 静置确认零回归 | `candidates()`/`StationaryFeedbackService` 输出与改动前逐字段一致（#141 B1 断言延续） |
| 10 | 半径调优 | **联合条件判定（复审 P-j）**：radius=50 且 T9 滑窗生效后的窗内近点帧集共同作用（34.43 m 污染点仍在 50 m 半径内，单独 radius 剪除不了）；验收用受控夹具隔离半径变量，判定注明滑窗状态；三处引用半径值一致（grep 验证） |
| 11 | 前端引导 | 两处绑定入口错误文案透出（i18n key 核对）；设备列表/ preflight `calibrationStatus` 呈现；标定总览含未绑定待标定设备；**未绑定读取闭环**（评审 ISS-01）：未绑定已标定设备 `GET /devices/{deviceId}/gps-quality` 返回 200 且含质量行（A7 放行，不再被 404 过滤剔除）；`python3 -I tools/verify_claims.py` 报告 FAIL=0 |
| 12 | 回归基线 | 后端全量单测失败集合不大于既有 19 项基线；`./scripts/precheck-ci.sh` 绿；涉实体/迁移改动加跑 `./scripts/remote-integration-test.sh` |

---

## 6. 未完成事项映射表（防遗忘；相关项映射到本 spec，无关项在尾部原样保留）

| 编号 | 事项 | 与本 spec 关系 |
|---|---|---|
| A1 | E 时间语义 spec | **即本 spec**（§2）；批准后本行状态更新为"已落 spec" |
| B4 | 标定=绑定前必要条件 + 重标定触发 | **本 spec 核心**（§1）；批准后进入 plan 阶段 |
| B2 | 新硬件重尾反馈（134-182 m、HDOP 失真、TB 缺 hdop） | **部分相关**：其实测证据是 §2.4 判别器设计的输入（511@`1264f9` 重尾/HDOP 失真、512@`0fb98e` TB 载荷缺 hdop 键）；处置动作（硬件/固件团队反馈）不在本 spec 范围，原事项继续跟踪 |
| C2 | P2：HDOP 分档标定 | **衔接项**：本 spec §2.4 只做 presence 分档（GNSS/LEGACY），数值分档细化归 C2；本 spec 为其预留 M4 列与 §2.4 边界 |
| C3 | P2：P6 全量 | **衔接项**：P6 开启前提新增本 spec §2.4 过滤与 §2.1 下界（R5 低估修复是其前置） |
| C4 | P2：86-223 发布 | **流程衔接**：本 spec 三开关灰度的最终一站（§4.2） |
| FR1 | 未绑定设备的质量读取与重算载体（`GET /devices/{deviceId}/gps-quality` 对未安装设备 404、farm 级列表仅含已安装、`recomputeAll()` 仅遍历已安装） | **本 spec 吸收**（评审 forgottenItems）：§3.2 A7 放行 + 会话完成同步 recompute 载体口径 + 总览走 A3 |
| FR2 | effective_since 整行 upsert 保全（`DeviceGpsQualityMapper.updateEntity` 全字段拷贝，threshold_override_m 先例为定向写 + 排除映射） | **本 spec 吸收**（评审 forgottenItems）：§2.1 持久化保护 + §3.1 M3 + 验收 5 |
| FR3 | iot→ranch 的 effective_since 写机制（§3.4 原仅定义读 Port，写者 1 悬空） | **本 spec 吸收**（评审 forgottenItems）：§3.4 `markTrustStart` 写操作（三选一中的 Port 增写方案） |
| FR4 | effective_since 与 e-window-semantics 开关互作用（rolling 阶段 A6 指定起点是否可用） | **本 spec 吸收，建议已落字**（评审 forgottenItems）：硬剪除独立于开关、两模式均生效（§2.1/§4.2；批准时可推翻） |
| FR5 | GNSS/LEGACY 分档观察期窗口、翻转条件与 M4 物化列刷新时机 | **本 spec 吸收，建议已落字**（评审 forgottenItems）：观察期=估算窗滚动重判、≥1 hdop 帧升档、0 帧降档、recompute 随行刷新（§2.4；min-frames 并入 OQ7） |
| — | （以下无关，原样保留） | |
| A2 | test 前端部署 P1b | 无关（P1b 已收章后的环境动作） |
| A3 | M1 拉取侧 404 优化 | **被本 spec 吸收/替代**（评审 forgottenItems 勘误）：其针对的标定总览 404 过滤（`calibration_controller.dart:74`）正是 §1.6 行 5 与 §3.2 A7 改造的对象，原"无关"标注有误，不再保留为独立无关项 |
| A4 | R1.5 失效态复测 | 无关（#141 override 失效态回归，待构造场景） |
| A5 | #142 expectedVersion 装箱 | 无关 |
| A6 | DEFAULT 行展示口径 | 无关 |
| A7 | Playwright 走查 | 无关 |
| B1 | 512 停报现场 | 无关（现场排查） |
| B3 | A-M2 人工走查 | 无关（#141 会话流走查） |
| B5 | SLA 数字拍板 | 无关（#75） |
| B6 | 上行黑窗固件 | 无关（固件团队） |
| C1 | P2：Web（W1/W2） | 无关（admin Web 面板，另行排期） |
| C5 | P2：杠杆 B 设计 | 无关（入库推送化） |
| C6 | P2：三层轨迹架构 | 无关（本 spec §2.6 LBS 彻底解法指向它，但本体独立） |
| D1 | #132 回栏 APPROACHING 残留 | 无关 |
| D2 | #140 | 无关 |
| D3 | fence22 重画 | 无关 |
| D4 | 型号样本量 | 无关（MODEL_DEFAULT 15 m 的样本扩充，独立进行） |
| D5 | #131/#126 走查 | 无关 |

---

## 7. 开放问题（待用户裁决；批准 spec 时逐条拍板或授权默认值）

| # | 问题 | 建议 |
|---|---|---|
| OQ1 | 绑前标定的会话 farm 归属：方案 A（路径 farmId 承接，无迁移）vs 方案 B（farm_id 放宽可空） | 方案 A |
| OQ2 | 有效标定口径：绑定时刻一次性校验（建议）vs 持续强校验（过期阻断/解绑） | 一次性校验 + 失效提示 |
| OQ3 | grandfather 是否 86/223 与 dev/test 同规则 | 同规则 |
| OQ4 | 重标定触发初期人工 admin API 登记（自动监听列 P2）是否可接受 | 可接受 |
| OQ5 | 变点规则是否处理恶化向（recent > 阈值×trailing） | 本期不处理 |
| OQ6 | effective_since/指定起点落在 2h 桶中间的半开桶策略：半开桶（建议）vs 整桶剔除 | 半开桶 |
| OQ7 | 滑窗/变点参数默认值（N=8、K=3、maxAge=7d、ratio=0.5）与 SESSION_LOOKBACK 可配化 | 上线前用 306/514 数据回放定参（标注待验证） |
| OQ8 | admin 强制绑定豁免：是否需要、通道与权限、审计字段 | 独立 admin 端点 + 类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`（照 `DeviceAdminController.java:29` 先例，仓内无"超管"角色；`AdminControllerPreAuthorizeCoverageTest` 守护）+ 审计必填——**不授 B2B_ADMIN**；若未来需要租户级管理员则必须 in-body device 归属校验（requireDeviceInTenant 模式）（第三轮评审 P2-4） |
| OQ9 | 半径收窄 + 近点计数改窗内后，`staticMinFrames=20` 是否同步调整 | 维持 20，回放后复核 |
| OQ10 | 设备类型白名单：TRACKER 之外是否含带定位的 EAR_TAG 型号 | 按型号能力表核实（待验证） |
| OQ11 | 解绑→再绑（同牧场换绑/误操作重绑）是否重置 effective_since（评审 ISS-05：重置会清零 E 样本窗、短窗期 E 落 MODEL_DEFAULT 15 m、阈值护栏上抬告警收窄；绑定牧场变更场景是否区别对待） | 不重置——markTrustStart 仅在 NULL 时写入，标定未失效即环境信任未变，滑窗自然收敛；牧场变更暂不区别对待（若实测发现换牧场后 E 长期失真，再升级为"环境变更即刷新"） |
| OQ12 | 设备↔牧场/租户从属校验强度（评审 ISS-08）：会话创建校验设备租户与路径 farm 租户一致（最小口径）之外，是否要求更强的从属校验（如设备入库牧场 = 路径牧场） | 最小口径先行（租户一致即可）；更强校验待出现实际越权案例再升级 |
