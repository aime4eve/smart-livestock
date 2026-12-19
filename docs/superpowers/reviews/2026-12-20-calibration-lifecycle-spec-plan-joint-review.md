# 第三轮联合评审：标定生命周期 spec v1.2 + plan v1.2（成对冷审）

- 日期：2026-12-20
- 评审对象：spec v1.2（已批准）+ plan v1.2（待批准执行），成对冷审（全新视角独立代理 + 主评审联合）
- 前轮：v1.0→v1.1（ISS-01～09）、v1.1→v1.2（S1–S7+勘误）、P-a/P-d 已回填、**P-j 本轮确认已正确回填**（spec 验收 10 :281 与 plan T12 :167 双侧改为联合条件判定，措辞与复审建议一致）
- 结论：**发现 8 项前两轮未捕获的真问题（2 P1 + 4 P2 + 2 P3）——P1 两项为设计级阻断，须第三轮回填后方可批准执行**

## 真错清单

### P1-1【P1】A7 放行后未绑定设备读取不存在任何租户防线——S6 的"既有租户校验链保留"在代码上不成立

`DeviceQualityController.java:43-48`：该端点唯一的租户校验就是 `installedSignals()` 过滤后取 `signal.farmId()` 再 `verifyFarmOwnership`；链外无第二道防线，iot 标准护栏 `AppResourceOwnershipGuard.requireDeviceInTenant`（按 devices.tenant_id 校验，`iot/interfaces/support/AppResourceOwnershipGuard.java:42`）此控制器未接入。

推演：按 spec A7（:216）/plan T7 字面实现——未绑定设备无 signal → 无 farmId → 校验不触发 → 任意租户已认证用户可顺序枚举自增 deviceId，读到他租户设备 E_static/confidence/window/details（跨租户泄露+存在性 oracle）。T7 验证清单的"跨租户 403/404"按文档**写不出来**。

修法：A7 放行分支显式补 `requireDeviceInTenant(deviceId)`（现成组件、含平台管理员旁路），写进 spec A7 行与 T7 验证清单。

### P1-2【P1】enforce=on 时 W2/W3 绑前标定引导死胡同：gate 回滚连设备行一起消失

W2（`TbDeviceProvisioningService.provision` :188 事务内 :260-266 自建设备行）与 W3（`DeviceHubProvisioningService` :90-100 事务内 :203-208 自建）——enforce=on 后未标定 EUI 走向导自然流程：gate 在建安装前抛 409 → 事务回滚 → **设备行一并消失** → 标定总览（按租户设备列表）无此设备 → 无法创建会话 → 无法满足 gate → 无法再次 provision。A4 preflight 引导"请先完成标定"无的放矢。唯一逃生路径（不带 livestockId 的 provision 先入库 → 标定 → 再带牛 provision）spec/plan 均未写明、无测试覆盖；若实现把 gate 提前或 UI 收紧必选牛，W2/W3 新设备彻底卡死。

修法：A4 引导按 preflight `localDeviceId` 是否为空分流（未入库→先无牛入库/导入→标定→再绑）；T5/T6 集成测试补"未标定 EUI 经 W2 无牛 provision 入库→A2 会话→带牛 provision 成功"全链断言。**待人工走查**：无牛 provision 入口在真实 UI 的可发现性（若不可发现，升级为完全死锁）。

### P2-1【P2】markTrustStart"影响行数=0 时 INSERT"与"仅 NULL 时写入"互斥，重绑路径必踩坑

plan T2（影响 0 行→定向 INSERT 最小行）+T3（仅 NULL 时写入）：解绑→再绑（验收 5 明文场景）时行已存在且 effective_since=T0 → 条件 UPDATE 影响 0 行 → 字面 INSERT → 主键冲突 → `install()` @Transactional 整体回滚 → **绑定 500**。修法：写明判别逻辑（0 行=行不存在则 INSERT；行存在但非 NULL=幂等 no-op，需先 SELECT 判存在）+ 补"已存在行重绑"单测。

### P2-2【P2】T8 把下界落到 candidates()（:142），与 T9 边界、验收 9 直接冲突

plan T8 引 `HistoricalRestQualityProvider.java`（:77/**:142**）——:141-142 在 `candidates()`（静置确认消费者，**不是 E 源**）内；T9 边界与验收 9 都要求 candidates() 零改动（逐字段一致）。两处要求不能同时成立。修法：T8 删去 :142，下界仅落 estimate() 的 :77 与点检测/P6；candidates 列入豁免清单。

### P2-3【P2】effective_since 无开关、无清 NULL 通道；spec §4.3 与 §2.1 自相矛盾，回滚声明失真

spec :263（§4.3"storage-only，不参与逻辑当开关 off"）↔ :112/:191/:257（"硬剪除独立于开关，rolling/sliding 均生效"）——直接矛盾（effective_since 根本没有自己的开关，§4.3 括号注是残留错误）。且 A6 只定义设值无清 NULL 语义（对照 `updateThresholdOverride` 先例"A null clears the column"）。推演：灰度期 A6 误设过近起点 → fleet E 静默落 15 m → 想回退时三开关无效、重设更早值被下界钳位挡住 → 只剩 DB 手术。修法：删改 §4.3 括号注为"剪除无开关，回退=经 A6 恢复或置 NULL"；A6 显式支持置 NULL，写回 plan T6。

### P2-4【P2】A5/A6/force 权限口径与现有 admin 先例冲突，且无租户从属校验

全部现存 `/api/v1/admin` 控制器为类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`（DeviceAdminController.java:29 等三处先例 + `AdminControllerPreAuthorizeCoverageTest` 守护）；角色域**不存在"超管"角色**。plan T6"权限=超管/B2B_ADMIN"且三端点未提租户校验——若授 B2B_ADMIN 且无 in-body 归属校验 → 租户 A 的 B2B_ADMIN 可对自增 deviceId 跨租户失效会话/重置信任起点/强制绑定写他租户安装。修法：T6 明确类级 @PreAuthorize + 实际角色名；若含 B2B_ADMIN 必须 in-body 校验 device/farm 归属当前租户（照 requireDeviceInTenant 模式）；同步修 spec OQ8"超管"为实际角色名。

### P3-1【P3】recompute 建行与 markTrustStart 定向 INSERT 的窄窗口竞态

03:20 `recomputeAll()`（整批单事务）对无行设备 merge-SELECT 未命中 → 此刻 markTrustStart INSERT 提交 → recompute INSERT 撞唯一键 → 整批回滚。修法：定向 INSERT 用 `ON CONFLICT (device_id) DO NOTHING` 或捕获重复键降级。

### P3-2【P3】plan T1 新增键 `smartlivestock.calibration.locating-device-types` 未回填 spec §3.3 配置表

spec §3.3 自称配置全量清单，逐键对账会报"多出键"。修法：§3.3 表补一行（默认 `[TRACKER]`）。

## 核过无问题（15 方向，摘要）

配置键逐键比对全一致；验收 1–12 覆盖无漏；M1–M4↔T2 一致；hdop 三表载体齐备（T11 过滤可行）；A3 实际按租户枚举、天然覆盖未绑定设备成立；A5→未绑定设备重算无安装依赖；绑定并发被 `idx_installations_active` 部分唯一索引互斥；绑定路径无 recompute 调用（无"旧下界首算"问题）；半开桶×maxAge×≥5 帧交互自洽；rolling+effective_since 组合自洽（矛盾仅在 §4.3）；验收 5/6 夹具在 test 库可构造（分区预建含 2026_11、459 台未绑定设备、MANUAL_IMPORT 可用）；半径引用面恰好三处+一别名；window_start 单分量中间态不达生产；sessionValidityDays 单口径无遗漏调用方；W2/W3 挂点位置与 W1 一致无旁路。

## 处置建议

1. P1-1/P1-2 为**批准阻断项**：spec A7/A4 行与 plan T5/T6/T7 需第三轮回填（文字级，不动设计骨架）——回填后本评审做终验。
2. P2-1/P2-2/P2-3/P2-4 随第三轮回填一并落（P2-3 需裁决一处：回退语义选"A6 恢复/置 NULL"）。
3. P3-1/P3-2 一行级修订。
4. 回填完成后：spec 建议 v1.3、plan 建议 v1.3，状态"第三轮联合评审已回填，待批准执行"。

## 前两轮发现的维持状态

ISS-01～09、S1–S7、P-a/P-d/P-j 的回填经本轮复核**全部维持有效**（P-j 本轮确认双侧落位）；本轮 8 项为新增发现，不推翻前两轮结论。

---

## 终验记录（2026-12-20，v1.3）

**结论：终验通过——spec v1.3 + plan v1.3 放行（可批准执行）。**

8 项回填逐一核验（v1.3 变更声明与实际文本双确认）：

| 项 | 落点核验 | 判定 |
|---|---|---|
| P1-1 | spec A7 行 + plan T7：「仅放行 installedSignals 过滤」改为「放行分支显式接入 `AppResourceOwnershipGuard.requireDeviceInTenant(deviceId)`」+ 验证补「跨租户 403（requireDeviceInTenant 生效）+ 平台管理员旁路」断言 | ✅ |
| P1-2 | spec §1.6 分流注（:97，含死锁机制推演与"可发现性待人工走查"）+ §3.2 A4 分流（:216）+ plan T5 无牛 provision 全链集成测试（:86）+ T14/T15 人工走查标注（:191/:201） | ✅ |
| P2-1 | plan T3 markTrustStart 判别逻辑改写：先 SELECT 判存在 → INSERT（ON CONFLICT DO NOTHING）/ UPDATE / 幂等 no-op 三分支 + 已存在行重绑幂等单测（:59/:62） | ✅ |
| P2-2 | plan T8「仅 estimate() :77」+ :142 删去并注明理由 + candidates() 列入 T8/T9 豁免清单（:114/:118/:130 三处一致） | ✅ |
| P2-3 | spec §4.3 矛盾括号注删除，改写「effective_since 剪除无独立开关…回退通道 = 经 A6 恢复较早值或置 NULL（清除）」（:267）；A6 显式置 NULL（plan :94、spec :218）+ 置 NULL 清除单测（plan :97） | ✅ |
| P2-4 | 权限口径统一类级 `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`（不授 B2B_ADMIN；注明仓内无"超管"角色 + AdminControllerPreAuthorizeCoverageTest 守护 + 未来租户级管理员须 in-body 归属校验）——spec OQ8/:104、plan 头部/:92/:97 四处一致 | ✅ |
| P3-1 | 定向 INSERT 带 `ON CONFLICT (device_id) DO NOTHING`（plan T2 :43 + T3 :59） | ✅ |
| P3-2 | spec §3.3 补 `smartlivestock.calibration.locating-device-types` 行（:237，含补登记理由） | ✅ |

哨兵回归：S1/S2/S3/S4/S6/S7、ISS 系列、P-a/P-d 全部既有修订完好（抽查 12 项哨兵全在）；23:47→02:31/02:19 的变更仅落在 8 项回填点，零波及。

随行遗留（不阻塞）：①无牛 provision 入口可发现性——T14/T15 人工走查项（不可发现则 P1-2 死锁风险升级，届时回 spec 消歧）；②验收 8 断言参照以实施时重跑口径为准；③R1.5 失效态回归待可构造场景；④DeviceLicenseJpaTest 测试床债另案。
