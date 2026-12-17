# 出栏告警分级与开案缺口修复 · 实施记录

日期：2026-12-17
设计正本：`docs/superpowers/specs/2026-12-16-exit-alert-grading-design.md`（v3，两轮评审后批准）
分支：`fix/exit-alert-grading`
前置：zcode #132（边界 APPROACHING 收口）已入 master，本分支基于其上。

## 1. 改动清单

| 文件 | 内容 |
|---|---|
| `V20261217100100__widen_fla_source_check.sql` | `chk_fla_source` 放宽至 `('FENCE_CREATE_INIT','EXIT_HELD')`；版本号 100100 因 zcode #126 已占用 100000 |
| `FenceAlertContext` | 新增 `stepNumber`（Integer 可空）组件；保留 13/14 参兼容构造器 |
| `ThreeLevelFenceAlertEngine` | ① `zoneExitConfirmed`（规则 A/B/C）；② `holdZoneExit`（被扣 zone 出栏写 EXIT_HELD upsert）；③ `openPersistentOutsideEpisode`（from==to 持续栏外开案，phase 级 ACTIVE 检查）；④ `audit.gps.exitGrading` 触发/退化日志 |
| `FenceLivestockAssociationRepository` + JPA 实现 | `upsertExitHeld`：存在则刷新 source+created_at（含过期 FENCE_CREATE_INIT 行），否则插入 |
| `GpsLogEventConsumer` | 运动证据查询提升到消费者层（staticGateMode=OFF 也查询），stepNumber 注入 context |

## 2. 语义要点（对照设计 v3）

- 条件 (a)（excursion > max(10, E, accuracy)）在 zone 首次开案与持续栏外开案**永不豁免**（B1）；
- JUST_LEFT→FAR 升级不重算 (a)（R2，大 E 不卡死升级）；
- 分级首帧：excursion > max(2E, 30) 且步数 > 0 且 accuracy ∈ (0, 100]，仅 zone 路径（H3/R4）；
- 边界围栏与聚合路径完全走原 `exitConfirmed`，逐字节不变；
- `previousRaw == null` 遗留兼容分支保留（R3）。

## 3. 验证（实际执行）

- `./gradlew test --tests 'com.smartlivestock.ranch.application.fence.ThreeLevelFenceAlertEngineTest'` → 40 个测试全绿（含新增 11 个分级/开案用例）；
- `./gradlew test --tests 'com.smartlivestock.ranch.infrastructure.mq.GpsLogEventConsumerTest'` → 全绿（含 stepNumber 传递、OFF 模式证据独立两个新用例）；
- `./gradlew test --tests '...GpsLogEventConsumerRealDataReplayTest' --tests '...fence.*'` → 全绿（聚合路径回归）；
- `./scripts/remote-integration-test.sh --target com.smartlivestock.integration.FenceLivestockAssociationRepositoryTest` → **远程真库全绿**：CHECK 接受 EXIT_HELD、插入后刷新 created_at、过期 FENCE_CREATE_INIT 行被原地刷新、行数上限 1（唯一键）；
- `./scripts/precheck-ci.sh` → 结果见 MR（后端全量 + Flutter analyze/全量测试）。

实施中发现并处理：
1. 迁移版本号与 zcode #126 的 `V20261217100000__alert_archive_status.sql` 撞车 → 改为 100100；
2. 测试夹具 fences 插入缺 `site_id`（违反 `chk_fences_site_not_null`）→ 补 sites+fence site 插入；
3. 原生查询 timestamptz 返回 `Instant` 而非 `Timestamp` → 修测试断言类型。

## 4. 部署注意

- 迁移随包先行（Flyway 启动期执行，先于消费者）——毒消息防护；
- 上线后按 `audit.gps.exitGrading` 统计首帧分级命中率（FIRST_FRAME vs DEGRADED_TO_SECOND_FRAME），≥4 周；
- E 来源与 StaticDriftGate 默认值差异（estimate null→0 vs 30）为已知设计取舍。

## 5. 待办（本 MR 外）

- test 受控注入复演三场景（首帧分级开案 / 浅越界持续不开 / 无关联行开案）——合并部署后执行，注入前单独确认；
- 历史回放重跑（v7 + 新语义）更新 fence22 验证文档 §5 对照表。
