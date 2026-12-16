# #132 边界 APPROACHING 告警回栏后不自动解除——修复记录

- 日期：2026-12-16
- 议题：GitLab #132（[BUG][后端] 回栏后边界 APPROACHING 告警不自动解除）
- 分支：`fix/issue132-boundary-approach-resolve`（基于 master `a74d41f9`）
- 影响面：仅边界围栏 NORMAL fix 路径的生命周期收口；不改状态机决策、不改分类阈值、不改 AGGREGATE 清扫集合

## 1. 现象（议题实例）

666（livestock 113，设备 307 / EUI 后 6 位 `0fba16`，fence 22）：

- 2026-12-16 01:49:59 UTC 创建告警 12306（`alert.fence.boundaryApproach`，phase=APPROACHING）
- 03:10:47 UTC 真实帧回栏（围栏内），03:14:59 FAR 告警 12307 自动解除
- 12306 不解除，直到 03:31:41 UTC 人工 dismiss（`MANUAL_DISMISS`）

完整实测时间线见 `docs/testing/2026-12-16-666-movement-test-closure.md` §5.2。

## 2. 根因（代码级，三段）

1. `FenceStateMachine.decide`（`domain/service/FenceStateMachine.java:37-39`）的 `toResolve`
   只含 `from` 相位——边界 `FAR→SAFE` 产生 `Decision(toCreate=[], toResolve=[FAR])`，
   遗留的 APPROACHING 行不在其中。
2. 聚合兜底 `FenceAlertLifecycleService.resolveAggregates` 只清扫
   `FenceAlertKeys.AGGREGATE`（SITE_TRANSFER/CROSS_SITE/ESCAPE/UNASSIGNED_OUTSIDE，
   `FenceAlertKeys.java:22`），不含 `BOUNDARY_APPROACH`。
3. 唯一的显式解除在 `rebaseline` 边界分支（`ThreeLevelFenceAlertEngine.java:179-187`，
   `to != APPROACHING` 时 `resolvePhases(APPROACHING)`）；本次是 NORMAL fix
   （`applyFix → advanceFence`），不经过该分支。

## 3. 修复

`ThreeLevelFenceAlertEngine.advanceFence`（原 114-139 行）：在既有 `toResolve` 清扫之后
增加边界守卫（与 rebaseline 分支 :182 同语义、同调用形态）：

```java
if (boundary && to != FenceState.APPROACHING
        && !decision.toResolve().contains(FenceState.APPROACHING)) {
    // Issue #132: decide() only reports the from-phase, so a boundary
    // NORMAL fix that leaves the approach band (typically FAR -> SAFE
    // on return) must retire the stale boundaryApproaching row here —
    // same semantics as the rebaseline branch below.
    lifecycleService.resolvePhases(context.livestock().getId(), fence.getId(),
            List.of(FenceState.APPROACHING));
}
```

要点：

- 幂等：`resolvePhases` 只对 ACTIVE+同 fence+同 phase 的行生效，无匹配行时 no-op；
  `toResolve` 已含 APPROACHING 时（APPROACHING→FAR）守卫跳过，不重复调用。
- 不改 `FenceAlertKeys.AGGREGATE` 集合：把 BOUNDARY_APPROACH 塞进集合会在
  ESCAPE/SITE_TRANSFER 场景误扫并存的 APPROACHING 行（keep 三元组只保 aggregate
  episode），已按探查结论排除该改法。
- zone 围栏不受影响：守卫以 `boundary` 为前置条件。

## 4. 测试（实际执行）

新增 4 个引擎级用例（`ThreeLevelFenceAlertEngineTest`，几何真实、仓库与生命周期 mock）：

| 用例 | 验收点 |
|---|---|
| `returningToSafeResolvesTheStaleBoundaryApproaching` | 边界 FAR→SAFE：APPROACHING 行被解除（复现 12306 场景），FAR 照常解除，无新 episode |
| `approachingToFarResolvesTheApproachExactlyOnce` | APPROACHING→FAR：from 相位经 decide() 解除且恰好一次（守卫不重复触发），escape aggregate 完整 |
| `approachCanBeRaisedAgainAfterAReturnResolvedIt` | 回栏解除后再次接近，boundaryApproach 可重建（DISMISS 重建语义不受影响） |
| `zoneFarToSafeStillResolvesOnlyTheZonePhase` | zone 围栏 FAR→SAFE：只解 FAR、绝无 APPROACHING 清扫（守卫不外溢） |

实际执行的命令与结果（工作树 `/private/tmp/fix-132-boundary-approach`）：

```
./gradlew test --tests "com.smartlivestock.ranch.application.fence.ThreeLevelFenceAlertEngineTest" \
  --tests "com.smartlivestock.ranch.domain.service.FenceStateMachineTest" \
  --tests "com.smartlivestock.ranch.application.fence.ThreeLevelFenceAlertEngineLifecycleTest"
```

结果（test-results XML 实测，2026-12-16 19:55）：

- `ThreeLevelFenceAlertEngineTest`：tests=29（25 存量 + 4 新增），failures=0，errors=0
- `FenceStateMachineTest`：tests=4，failures=0（状态机零改动佐证）
- `ThreeLevelFenceAlertEngineLifecycleTest`：tests=4，failures=0（DISMISS 重建行为不变佐证）

## 5. 部署后真数据验证计划（不回注数据）

1. test 部署后，用 livestock 113 / 666 当日历史时间线（01:49 APPROACHING → 03:10:47
   回栏 → 03:14 FAR 解除）逐帧核对修复路径的对应关系（代码路径映射，不注数据）。
2. 观察自然事件：任何牲畜在边界围栏触发 APPROACHING 后回栏，告警应在回栏帧
   NORMAL fix 时自动 resolve（查 alerts 表 status/resolved_type + 通知中心）；
   出栏接近缓冲区时仍正常创建 APPROACHING。
3. 已人工 dismiss 的 12306 保持原样（数据不回改）。

## 6. 明确不做

- 不改 `FenceStateMachine.decide` 决策矩阵与阈值（议题方案 B 否决：误伤面大且无必要）；
- 不动 SHADOW/ENFORCE、E 感知、聚合场景语义；
- 不改围栏评估的任何分类行为（`FenceStateClassifier` 零改动）。
