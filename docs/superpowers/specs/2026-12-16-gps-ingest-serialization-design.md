# GPS 入队消费串行化设计（并发丢更新修复）

日期：2026-12-16
状态：已实现（2026-12-16，分支 `fix/gps-consumer-serialization`）
关联：`docs/testing/2026-12-16-666-movement-test-closure.md` §5.1

## 1. 现象与证据

2026-12-16 03:10:02 与 03:10:47 两帧 GPS 入库仅差 9 ms，`livestock_movement_logs` 记录：

| 帧时间 | 位移 | 速度 | 前值 |
|---|---|---|---|
| 03:10:02 | 214.33 m | 0.17 m/s | 02:49 合成点 |
| 03:10:47 | 148.85 m | 0.11 m/s | 02:49 合成点 |

两帧位移都是相对同一个旧可信点计算的，说明两个消费事务都读到了 02:49 的位置，随后各自提交；最终可信位置由最后提交者决定（本次是 03:10:47 真实帧）。

## 2. 根因

1. `GpsLogEventConsumer` 使用 `@RocketMQMessageListener` 默认并发消费模式，同一队列的消息分派到线程池并行处理；消息发送顺序不保证处理顺序。
2. `@Transactional` 的默认隔离级别下，两个事务在对方提交前都读到相同的 `livestock.last_fix_at` 与 `last_latitude/longitude`，陈旧校验同时通过。
3. 位置更新是“读-改-写”，没有行级锁或版本校验，属于典型的 lost update。

## 3. 影响

- 批量补传（PlatformSync 一次拉多帧）时，最终可信位置可能落在较旧或较远的一帧上，结果不可复现；
- 围栏评估使用的 `previous` 位置可能不是真实上一帧，导致状态机与告警相位错误；
- 移动日志的位移链断裂，离线回放与模型评估失真。

## 4. 方案

### 4.1 推荐：牲畜行悲观锁 + 锁后复核

在事务开头对 `livestock` 行加 `PESSIMISTIC_WRITE` 锁，同一牲畜的帧严格串行，不同牲畜互不阻塞。

改动点：

1. `LivestockRepository` 新增：
   ```java
   @Lock(LockModeType.PESSIMISTIC_WRITE)
   @Query("select l from Livestock l where l.id = :id")
   Optional<Livestock> findByIdForUpdate(@Param("id") Long id);
   ```
2. `GpsLogEventConsumer` 用 `findByIdForUpdate` 替换 `findById`；陈旧校验保持在取得锁之后（当前顺序已满足）。
3. 不改 RocketMQ 消费模式；不改表结构。

取舍：

- 锁持有期间包含静态门证据查询（最近 5 帧遥测 + 可疑帧的 26 h 查询），单次通常 < 10 ms；同一牲畜的上报间隔为分钟级，实际争用只出现在批量补传的突发窗口；
- 若后续压测发现锁等待明显，可把证据查询移到锁外，但需要接受“证据与位置快照略不同步”的代价。

### 4.2 备选（不采用）：ORDERLY 消费

`consumeMode = ORDERLY` 会把整个 topic 串行化，牺牲不同牲畜之间的并行度；多实例部署时还需要保证队列数与实例绑定关系，运维复杂度高于行锁。当前单实例 + 低帧率场景没有必要。

## 5. 测试计划

1. 并发用例（Testcontainers / 远程 testbed）：
   - 远点帧与真实帧同时投递，两个线程各自独立事务；
   - 断言最终可信位置对应**时间戳更晚**的帧，且不出现两帧共用同一前值的移动日志；
   - 覆盖两种提交顺序与两种投递顺序。
2. 陈旧帧用例：后到的旧帧必须被锁后复核丢弃。
3. 回归：现有 `GpsLogEventConsumerTest` 全量通过；`remote-integration-test.sh` 跑实体/迁移相关用例。

## 6. 行为变化与已知边界

串行化后，今天这次“并发恰好让真实帧后提交”的结果不再依赖运气。但按时间顺序串行处理时：

- 03:10:02 远点相对 02:49 前值速度 0.17 m/s，属可信范围，会先成为可信位置（围栏外）；
- 03:10:47 真实帧相对远点 255 m / 45 s ≈ 5.7 m/s，判为不可信，可信位置暂留在远点；
- 该帧走 `onRebaseline` 的 RECOVERY 分支，按围栏内位置解除越界相位，不产生新的 FAR 告警；
- 下一帧真实上报（约 10 分钟后）相对远点速度回落到可信范围，可信位置回到围栏内。

即：**不会误报告警，但可信位置可能在围栏外停留一个上报周期**。这是“单帧可信远点”的既有模型边界，不是本次串行化引入的新问题。

## 7. 后续可选增量（不在本 MR）

“近期跳变纠正”：新帧不可信、但相对**上一次跳变之前**的可信位置在合理速度内时，回滚上一次跳变并采纳新帧。可消除上述一个周期的围栏外停留。涉及位置历史回溯与告警相位回滚，风险高于串行化，建议单独立项、单独评审。

## 8. 交付与验证

- 分支：`fix/gps-consumer-serialization` → MR → 合并（master 禁直推）；
- 验证：目标测试 + `./scripts/precheck-ci.sh` + `./scripts/remote-integration-test.sh`；
- 部署 dev 后观察 24 h：重点看批量补传窗口的可信位置与移动日志链；
- 不改变 `static-gate.mode`（保持 SHADOW），不调整 ENFORCE 白名单。

## 9. 实施记录（2026-12-16）

- `SpringDataLivestockRepository.findByIdForUpdate`：`PESSIMISTIC_WRITE` + `SELECT ... FOR UPDATE`；
- `LivestockRepository` / `JpaLivestockRepositoryImpl` 暴露同一方法；
- `GpsLogEventConsumer` 改用 `findByIdForUpdate`，陈旧校验保持在锁后；
- 新增 `LivestockRepositoryTest.findByIdForUpdateBlocksUntilTheOtherTransactionCommits`：
  两个独立事务，第二个在第一个释放前阻塞 ≥ 300 ms，验证行锁真实生效；
- 消费链路单测的仓储桩同步改为 `findByIdForUpdate`（`GpsLogEventConsumerTest`、
  `GpsLogEventConsumerRealDataReplayTest`、`GpsAlertFlowTest`）；
- 本地目标测试通过；远程 Testcontainers 执行 `LivestockRepositoryTest` 全绿。

未做（按设计边界）：全链路并发双帧回放用例（需要装配真实告警引擎），
以及 §7 的“近期跳变纠正”。前者由本次行锁测试 + 消费桩覆盖到锁的取得与调用点，
后者单独立项。
