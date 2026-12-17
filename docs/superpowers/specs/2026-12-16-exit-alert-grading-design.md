# 出栏告警分级与开案缺口修复设计（杠杆 C）— v3

日期：2026-12-16（v2 2026-12-17 吸收第一轮评审；v3 2026-12-17 吸收第二轮评审 D1/R1-R4）
状态：**已批准并实现（2026-12-17，分支 `fix/exit-alert-grading`；实施记录 `docs/testing/2026-12-17-exit-alert-grading-implementation.md`）**
关联：`2026-12-16-exit-alert-sla-roadmap.md` 杠杆 C；`2026-12-16-fence22-verification-redesign.md` §5 回放

## 0. 修订摘要

| 轮次 | 修订 |
|---|---|
| v2 | B1/B2/H1-H3/M1-M4（见 v2 记录） |
| v3 | D1：EXIT_HELD 补 CHECK 迁移、upsert 适配 UNIQUE、写入范围 zone+alertOnExit、"7 天过期"改为查询过滤表述、迁移先行部署；R1：谓词作用域 zone-only，聚合路径沿用现行 `exitConfirmed`；R2：JUST_LEFT→FAR 升级不重算 (a)；R3：`previousRaw==null` 遗留兼容分支保留；R4：3.3 加 `!isBoundary` |

## 1. 目标

1. 修复语义缺口（**含关联门**）：持续栏外的帧能开案，兑现"第二帧确认"意图；
2. 分级首帧告警：明确越界 + 运动证据 → 首帧即报，省一个上报周期；
3. 尖峰抑制：静止态尖峰不报；**运动态深越界单帧尖峰接受有限误报**（决策 2 已确认），accuracy 有效性为主要判别器，`audit.gps.exitGrading` 监控闭环。加速度佐证不用于 H2（行走单帧可落静止带，无效且拖慢真实出栏）；仅当未来需要压 M3（残留步数+静止漂移）时再单独引入。

## 2. 现行语义与缺口

（同 v2 §2，要点）zone 围栏上真实出栏：帧 1 的前一原始帧必在栏内 → 条件 (b) 不满足被扣；帧 2 起 `from==to → none()` 不开案（因素一）；且 previous/current 均栏外 → 位置关联失效，围栏建成 >7 天无告警时 `advanceFence` 不执行（因素二）。聚合路径（边界围栏）无此两缺口。

## 3. 设计

### 3.0 zone 开案谓词（独立方法 `zoneExitConfirmed`，不复用聚合调用的 `exitConfirmed`——R1）

按分支写死规则，避免公式歧义：

- **A. 首次开案**（`from ∈ {SAFE, APPROACHING}`，`to ∈ {JUST_LEFT, FAR}`）：
  `previousRaw == null` → 通过（遗留兼容：活帧消费者总提供 raw——R3）；
  否则要求 `(a) excursion > max(10, E, accuracy)` **且**（`(b) previousRaw 栏外` **或** `分级条件`）。
  分级条件 = `!isBoundary && excursion > max(2E, 30) && stepNumber != null && stepNumber > 0 && accuracy != null && accuracy <= 100`。
- **B. 状态迁移/升级**（`from ∈ {JUST_LEFT, FAR}` 且 `from != to`，如 JUST_LEFT→FAR）：沿用现行早退放行，**不重算 (a)**——已确认栏外的升级不被大 E 卡死（R2）。
- **C. 持续栏外开案**（`from == to ∈ {JUST_LEFT, FAR}`）：谓词与 A 完全一致（帧 2+ 的 previousRaw 已栏外，故实际等价于 (a) 独立把关——修复 B1）。
- **聚合路径**：现行 `exitConfirmed`（含 from-栏外早退与 `previousRaw==null` 分支）**原样保留，不做任何修改**（H3/R1）。

E 来源：`qualityProvider.estimate(deviceId).eMeters()`，null → 0（与现行 `exitConfirmed` 同源；与 StaticDriftGate 默认 30 的差异写入部署说明）。判定顺序：先 (a) 后 (b)/分级。

### 3.1 持续栏外开案（from==to 分支）

`advanceFence` 中 `from == to ∈ {JUST_LEFT, FAR}` 且 `zoneExitConfirmed` 通过（含 (a)）且 `!isBoundary` 且 `isAlertOnExit` 且该 (livestock, fence, **phase**) 无 ACTIVE 行（phase 级检查，防 `.rebased` 共存误判——M1）→ `createEpisode`（正常 messageKey）。

### 3.2 EXIT_HELD 关联行（修复 B2；实施细节 v3 补齐）

**触发**：zone 围栏（`!isBoundary && isAlertOnExit`）在 `advanceFence` 中因 `zoneExitConfirmed` 失败被扣（A 或 C 路径）→ 写/刷新关联行。

**写入方式：upsert，不是条件插入**（适配 `uq_fla_fence_livestock UNIQUE (fence_id, livestock_id)`——D1-2）：
- 行存在（含过期的 `FENCE_CREATE_INIT` 行）→ 更新 `source='EXIT_HELD'`、`created_at=now()`；
- 行不存在 → 插入 `('EXIT_HELD', now())`；
- 幂等：同帧重投、后续被扣帧重复触发均收敛为刷新。

**库表前提（需用户放行）**：现行 `chk_fla_source CHECK (source IN ('FENCE_CREATE_INIT'))` 只允许一个值，直接写 `EXIT_HELD` 会触发 `DataIntegrityViolationException` → 消费者事务回滚 → **毒消息循环**（D1-1）。必须新增 Flyway 迁移：

```sql
ALTER TABLE fence_livestock_associations DROP CONSTRAINT chk_fla_source;
ALTER TABLE fence_livestock_associations
  ADD CONSTRAINT chk_fla_source CHECK (source IN ('FENCE_CREATE_INIT', 'EXIT_HELD'));
```

**部署顺序（硬性）**：迁移先于代码上线；交付清单中列为发布前置检查项（D1-5）。

**过期表述修正（D1-4）**："7 天"是 `findFenceIdsByLivestockSince` 的查询过滤，**没有清理任务、行不删除**；被扣帧通过 upsert 刷新窗口。表行数上界 = (fence, livestock) 对数（UNIQUE 保证），作为风险缓解依据。

**仓储**：`FenceLivestockAssociationRepository` 新增 `upsertExitHeld(fenceId, livestockId)`（现仅有 `replaceForFence`）。

### 3.3 分级首帧（仅 zone）

A 分支的分级通道。**加 `!isBoundary` 守卫**（R4）：边界围栏分级放行会经 `decide` 提前 resolve APPROACHING 行，属聚合路径行为微改，与 H3 不符；边界围栏持续走现行语义。

### 3.4 数据流与可观测性

- `FenceAlertContext` 增加 `stepNumber`（`Long` 可空）；保留原 13 参构造器委托 null（或全量更新 7 处调用点，实现时定，测试同步）；
- 步数证据获取独立于 staticGateMode：消费者在 zone 首帧栏外候选时调 `findMotionEvidence`；查询空/失败 → stepNumber=null → 分级退化第二帧；
- `audit.gps.exitGrading` 日志（触发/退化各一条），上线统计命中率 ≥4 周。

### 3.5 语义总表

| 场景 | 现行为 | 新行为 |
|---|---|---|
| 静止态单帧尖峰（步数 0） | 不告警 | 不告警（不变） |
| 运动态深越界单帧尖峰（分级条件满足） | 永不告警 | 首帧开案，回栏自动解除（决策 2 已确认接受） |
| 浅越界持续（excursion ≤ max(10,E,accuracy)） | 不告警 | 不告警（(a) 全程生效） |
| 深越界快速出栏（分级不满足，如无步数/E 过大） | 永不告警 | 第二帧确认开案 |
| 深越界快速出栏（分级满足） | 永不告警 | 首帧开案 |
| 渐进出栏（经 JUST_LEFT 带） | 部分路径 | 第二帧起可靠开案 |
| **JUST_LEFT→FAR 升级**（已开案后深入） | 早退放行 | 不变（不重算 (a)——R2） |
| 回栏 | 解除 | 不变（#132 另修） |
| 边界围栏聚合（ESCAPE） | 现状 | **完全不变**（含 from-栏外早退与 previousRaw==null 分支） |

## 4. 测试计划

1. 快速深出栏 SAFE→FAR 单帧 + 步数>0 + 2E + accuracy 有效 → 首帧开案（含 `!isBoundary` 断言：同场景边界围栏不开）；
2. 同上但步数=0 / stepNumber=null → 首帧不开，第二帧开；
3. 浅越界持续：帧 1 被 (a) 拦截、帧 2 同点 → 不开案（B1）；
4. 无关联行场景：围栏建成 >7 天无告警，帧 1 栏内→栏外停住 → EXIT_HELD 写入，帧 2 开案（B2）；
5. 静止态单帧尖峰 → 不开案；
6. `from==to` 已有同 phase ACTIVE 行（含 `.rebased` 变体共存）→ 不重复开（M1）；
7. 边界围栏 `from==to` 栏外 → 无 boundaryApproach 幽灵行，聚合行唯一（H1）；
8. `alertOnExit=false` zone 持续栏外 → 不开案、不写 EXIT_HELD；
9. E null→0 / accuracy>100 / accuracy 介于 base 与 2E 之间 → 按 §3.0 断言（M2）；
10. staticGateMode=OFF / 证据查询空 → 退化第二帧 + audit 日志（M3）；
11. 边界 ESCAPE 首帧行为与现状逐字节一致（H3 回归）；
12. **JUST_LEFT→FAR 升级**：E 大/accuracy 大时不被 (a) 卡死，正常升级（R2）；
13. `previousRaw==null`（现有测试构造器）→ 开案行为与现状一致（R3，等价于测试 12 的存量回归）；
14. **EXIT_HELD upsert**：已存在过期 `FENCE_CREATE_INIT` 行 → 刷新 created_at 与 source；第 7 天后再次被扣仍能刷新（D1-2）;
15. 毒消息防护：交付清单含"迁移先行"发布前置项（流程断言，非单测）；
16. 现有 `GpsLogEventConsumerTest` / 引擎 / 生命周期测试全绿。

## 5. 验证方案（实现后）

1. 单测覆盖 §4 全部场景；
2. test 受控注入复演三场景（首帧分级开案 / 浅越界持续不开 / 无关联行开案；合成帧标 HTTP，验后清理，注入前单独找用户确认）；
3. 历史回放重跑（v7 + 新语义）：`fb98e`/666 当日数据对照表更新至 fence22 验证文档；
4. `audit.gps.exitGrading` 命中率统计 ≥4 周。

## 6. 风险

| 风险 | 评估与缓解 |
|---|---|
| 运动态深越界单帧尖峰误报（H2） | 已确认接受；实测远点伪迹（277、319）accuracy 全部缺失/无效被过滤；监控超阈值再收紧 |
| 残留步数 + 静止漂移（M3） | 与 H2 分开评估：静止漂移主体步数为 0 不受影响；如需再压，单独引入加速度非静止条件（对 M3 有效、对 H2 无效——评审结论） |
| EXIT_HELD 行 | 行数上界 = (fence,livestock) 对数；7 天查询过滤 + upsert 刷新；无清理任务需求 |
| **迁移未先行 → 毒消息循环** | 交付清单硬性前置项（测试 15）；迁移本身只放宽 CHECK，向后兼容 |
| E 过大设备首帧分级失效 | 走第二帧确认，不劣于现状 |
| 静态门 ENFORCE 叠加 | ENFORCE 上线后静止远点先被压为 untrusted，双保险 |
| 聚合路径被误改 | 独立 `zoneExitConfirmed` + 测试 11 逐字节回归 |

## 7. 不做范围

- 不改 `FenceStateMachine` 转移矩阵；
- **不改聚合路径与现行 `exitConfirmed`**；
- 不动 APPROACHING 语义（#132 范围）；
- 不改 E 计算与更新规则；
- 不为分级加配置开关；
- 不引入加速度条件（除非未来 M3 数据要求）。
