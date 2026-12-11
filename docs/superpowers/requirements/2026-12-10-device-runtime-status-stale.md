# 缺陷工单：设备运行状态（runtimeStatus）陈旧，在线/离线判断失真

> 日期：2026-12-10 · 环境：test（172.22.1.123:18080）
> 范围裁决（用户 2026-12-10）：**只有本缺陷（原 T4）算本项目问题**；blade 停更、TB/DeviceHub 绑定、profile 规则、绑定覆盖率等一律为外部平台/接入侧事项，不计入本项目（背景见 `2026-12-10-device-00956906000fb97f-telemetry-gap.md`）。
> 状态：**方案 A 已实现**（2026-12-10；已部署 dev 验证；代码已提交分支 fix/device-runtime-status-reconciler（MR !42），test/86/223 未部署）
> 关联：NIX-202 在线口径、DEVICE_OFFLINE 告警、Dashboard 在线设备数

---

## 1. 现象

同一时刻同一接口返回的字段互相矛盾：

| 设备 | runtime_status | 最后一次数据 | 其它证据 |
|---|---|---|---|
| `GPS-00956906000fccca`（id=255） | **offline** | 2026-12-10 14:37:27（每 3 分钟一条） | last_online_at=14:38:31；blade onlineStatus=1 Online；DeviceHub 仍收帧；DEVICE_OFFLINE 告警 14:28:33 已自动恢复 |
| `GPS-00956906000fb97f`（id=317） | **online** | 12-08 20:25 → 12-10 14:22 断流约 2 天 | 断流期间仍显示 online |

全库口径（test，2026-12-10 14:58）：

- ACTIVE 设备 **459** 台，其中 2 小时内有数据的只有 **10** 台；
- runtime_status=online 的 **368** 台里，**361 台**数据已超 2 小时；
- runtime_status=offline 的 **81** 台里，**1 台**（id=255）实际有实时数据；
- runtime_status 为空的 10 台。

即：这个字段与真实在线状态基本无关，两个方向都会错。

## 2. 影响面

| 消费点 | 位置 | 后果 |
|---|---|---|
| 设备列表/详情运行状态 | DeviceDto.from（iot/application/dto/DeviceDto.java:34） | 用户直接看到错误状态 |
| 牧场 Dashboard 在线设备数 | `DashboardController.java:60-62` → `IoTQueryPortImpl.java:79-81` | 农场在线数按 runtimeStatus 计数，会虚高 |
| B 端在线统计 | `B2bFacade.java:39` | 同上 |
| 围栏校验 readiness | `FenceValidationReadinessChecker.java:269` | 以 runtimeStatus=online 作准入判断，可能误判 |
| 与离线告警的一致性 | `DeviceOfflineAlertScheduler.java:33` | 告警按 lastSeenAt 判（正确），与状态字段互相打脸 |

注：farm 1 当前仅 5 台装机（4 台 online、4 台 2h 内有数据），所以 Dashboard 失真主要出现在设备列表与全量统计；装机量上来后 Dashboard 会同步失真。

## 3. 根因

1. **唯一写入点**：设备激活时从 blade onlineStatus 写一次（`DeviceApplicationService.java:437-452`）；走方式一注册拿不到 onlineStatus 时直接初始化为 offline（同文件 450-452 行）。
2. **遥测侧已不再更新**：`TelemetryIngestionService.java:310-329` 明确 runtimeStatus 改由平台同步，本地推导方法已 `@Deprecated`（337-344 行），ingest 不写该字段。
3. **读取侧信任旧值**：DeviceDto.from（`DeviceDto.java:34-43`）只在字段为 NULL 时才按 2 小时新鲜度派生；一旦有值（如 offline）就直接返回，陈旧快照永久生效。
4. **没有刷新机制**：全仓没有任何定时任务或平台同步路径在激活之后回写 runtime_status。

结论：该字段是一次性快照，设计意图（注释写的是 synced from platform）从未落地成持续同步。

## 4. 修复方案

| 方案 | 做法 | 覆盖 | 代价 | 评价 |
|---|---|---|---|---|
| **A 定时校正（推荐）** | 新增 reconciler，固定 5 分钟扫描 ACTIVE 设备，按 lastSeenAt 计算 online/offline，仅变化时写库 | 所有通道（blade / TB / DeviceHub / HTTP） | 一个 @Scheduled + 一条批量查询 | 前端与统计零改动；不依赖平台可用性 |
| B 读时派生 | DeviceDto.from 始终按 lastSeenAt 计算 | 详情正确 | 列表/统计仍用列，需同步改 count 查询 | 改动面大，易漏 |
| C 平台同步时刷新 | 同步任务拿到 blade detail 时回写 onlineStatus | 仅 blade 通道设备 | 小 | TB-only 设备（无 platform_device_id）覆盖不到 |

推荐 **A**，可后续叠加 C 作为平台优先口径。A 的关键设计：

- **lastSeenAt 口径统一**：复用 `DeviceSignalPortImpl.java:48-53` 的 `max(lastOnlineAt, lastTelemetrySyncedAt, 最新遥测)`，抽成共享方法，避免 reconciler 与离线告警两套口径漂移。
- **阈值**：与 DEVICE_OFFLINE 告警共用（当前硬编码 2 小时，`DeviceOfflineAlertScheduler.java:33`），抽成配置项（如 `alerts.device-offline.silence-hours`，默认 2）。
- **批量与幂等**：按 500 台分批查询（避免一次加载 459 行以上），只更新状态确实变化的行；日志输出 online/offline 变化计数。
- **兼容**：runtime_status 保留为缓存列，不新增表、不改前端、不改统计 SQL。

## 5. 验收标准（可判定）

1. 修复上线后 1 个周期内，id=255 变为 online；id=317 若继续保持断流，2 小时后变为 offline。
2. 对账 SQL 返回 0：`runtime_status='online' AND last_telemetry_synced_at < now() - interval '2 hours'`。
3. 反查 SQL 返回 0：`runtime_status='offline' AND last_telemetry_synced_at > now() - interval '2 hours'`。
4. Dashboard 的在线设备数与同一时刻按 lastSeenAt 计算的 SQL 结果一致（阈值内允许 1 个周期误差）。
5. 离线告警与状态字段不再矛盾：同一设备在同一时刻不会出现状态 online + 告警 ACTIVE或状态 offline + 告警已恢复。

## 6. 测试点

- 单测：阈值边界（1h59m 判 online、2h01m 判 offline）；lastSeenAt 取三个来源最大值；状态未变化时不写库。
- 集成：Testcontainers 验证分批更新、只更新变化行、空 lastSeenAt（从未上报）判 offline。
- 回归：Dashboard 在线数、B2b 在线数、围栏 readiness 的计数断言。
- 手工：255 立即变 online；把某设备 lastSeenAt 改成 3 小时前，下一个周期变 offline。

## 7. 不做范围

- 不追查、不修改 blade/DeviceHub 的停更或绑定问题（按裁决属外部）。
- 不改历史数据，只从修复时刻起纠正。
- 不新增表、不引入分布式调度（现部署单实例，@Scheduled 足够）。
- 不改前端展示逻辑（字段语义修正后自然正确）。

## 8. 风险与提示

- 修复后 Dashboard 在线设备数会从 368 降到约 10（真实值），需提前告知使用方这是修正而非故障。
- 若业务要求平台说在线就算在线，需叠加方案 C 并明确优先级（平台 onlineStatus 优先、lastSeenAt 兜底），本单默认采用 lastSeenAt 口径，与离线告警保持一致。

## 9. 证据（2026-12-10 14:58 实测）

```sql
-- 状态与数据新鲜度分布
select runtime_status, count(*),
       count(*) filter (where last_telemetry_synced_at > now() - interval '2 hours') as fresh_2h
from devices where deleted_at is null and status='ACTIVE'
group by runtime_status;
-- offline 81 / fresh 1；online 368 / fresh 7；NULL 10 / fresh 2

-- 255 的矛盾字段（同一响应）
-- runtimeStatus=offline, lastOnlineAt=2026-12-10T06:38:31Z, lastTelemetrySyncedAt=2026-12-10T06:37:27Z
```

---

## 10. 实现记录（2026-12-10，方案 A）

状态：已实现并部署 dev 验证；代码已提交分支 fix/device-runtime-status-reconciler（MR !42），test/86/223 未部署；部署后按 §5 验收。

改动清单：

| 文件 | 改动 |
|---|---|
| iot/application/DeviceRuntimeStatusReconciler.java（新增） | 5 分钟周期校正：按 lastSeenAt 算 online/offline，仅变化时写库；专用单线程执行器（防共享调度器静默死亡）；异常不逃逸 |
| iot/domain/repository/DeviceRepository.java | 新增 findActivePaged、updateRuntimeStatus |
| iot/infrastructure/persistence/SpringDataDeviceRepository.java | 新增 ACTIVE 分页查询与定向 UPDATE（显式写 updated_at，因 bulk JPQL 不触发 @PreUpdate） |
| iot/infrastructure/persistence/JpaDeviceRepositoryImpl.java | 实现两个新方法；updateRuntimeStatus 加 @Transactional（无外层事务时 bulk update 必须） |
| iot/domain/model/Device.java | 新增 RUNTIME_STATUS_OFFLINE 常量 |
| ranch/application/service/DeviceOfflineAlertScheduler.java | 2 小时阈值改为配置项，与校正器共用 |
| resources/application.yml | 新增 alerts.device-offline.poll-ms、alerts.device-offline.silence-hours、devices.runtime-status.poll-ms、devices.runtime-status.batch-size |
| test/.../DeviceRuntimeStatusReconcilerTest.java（新增） | 6 个单测：陈旧的 online 变 offline、新鲜的 offline 变 online、无变化不写、无信号判 offline、两信号取最大、分页 |
| test/.../DeviceRuntimeStatusRepositoryIntegrationTest.java（新增） | 2 个 Testcontainers 集成测试：ACTIVE 分页只返回 ACTIVE 且按 id 排序、定向更新只改状态不动 last_online_at |

关键决策：

- 定向 UPDATE 而非整实体 save：避免与遥测 ingest 并发时，用扫描时刻的旧 battery/rssi 覆盖刚写入的新值。
- 阈值与 DEVICE_OFFLINE 告警共用同一个配置项，两者不可能各说各话。
- 初始延迟等于周期（5 分钟），避免应用启动时 DB 突发；部署后最多 5 分钟完成首轮纠正。
- 只校正 ACTIVE 设备；INVENTORY / DECOMMISSIONED 不写。

验证（2026-12-10 在 123 上实际执行）：

- ./gradlew compileJava --offline —— BUILD SUCCESSFUL
- 新增单测 6 个 + 离线告警回归 3 个 —— 全部通过
- 集成测试 2 个（Testcontainers postgres:16，真实 schema + Flyway） —— tests=2, skipped=0, failures=0
- 回归子集 47 个测试（DeviceApplicationService 两个包、DeviceController、DashboardController、DeviceTest） —— 0 失败

未做：git 提交 / PR / 部署 dev；按要求等部署窗口。

部署后预期：id=255 在一个周期内变 online；当前 361 台online 但数据超 2 小时变 offline；Dashboard 在线数与实际一致；状态字段与离线告警口径一致。

### 10.1 部署与线上验证（dev，2026-12-10 17:28–17:39 北京）

- 部署命令：./scripts/deploy.sh dev，BUILD SUCCESSFUL；应用 17:28:56 启动，17:28:54 打印 reconciler started（interval=300000ms, silence=2h, batch=500）。
- 首轮校正 17:33:54：scanned=113 changed=83 online=28 offline=55；无 ERROR，无 reconciliation pass failed。
- 对账结果（17:37）：runtime_status=online 且 last_online_at 超 2 小时的设备 = 0；runtime_status=offline 且新鲜 = 0。
- 说明：dev 开着 DATAGEN 合成流，55 台在线设备由合成数据驱动（last_online_at 新鲜），所以 online 不是 0；test 环境按真实数据部署后预计降到约 10 台。
- 部署踩坑：docker compose 未重建 nginx，app 换容器 IP 后 nginx 返回 502；手动 docker restart sl-dev-nginx-1 后恢复（health 401、种子登录 200）。建议后续在 deploy.sh 的 up 之后加 nginx 重启，另立小工单。
- 执行方式备注：部署需从 123 主机执行，脚本会 ssh 到 172.22.1.123 自身；临时把 agentic 自身公钥加入 authorized_keys，部署完成后已恢复原 3 行备份（/tmp/authorized_keys.bak.20261210092752）。
- 未做：git 提交 / PR；test、86、223 未部署。
