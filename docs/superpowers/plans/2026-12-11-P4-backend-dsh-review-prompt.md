# P4 后端增量评审 · dsh 提示词（只读）

你是独立评审者。P4 规格/原型已冻结；本轮只评审 **T1–T7 + T8i18n 的后端实现**，不审前端（尚未开始），不重审规格/原型。

只读：不修改文件、不部署、不连 dev/test/223 数据库、不提交。允许运行本地测试与 123 CI testbed 的远程集成脚本（只用于测试容器，不部署应用）。所有结论附证据（file:line、命令输出）；未运行不得写通过；不采信作者自述。

## 0. 工作区与输入

工作区：
`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`

分支：`feat/fence-site-management-p4`，基于 P3 合并 master `e02b9494`；后端提交 `8e7b1ee1`…`09fcd0b6`。

必读：
1. 冻结规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md` §7/§8/§11
2. 计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` P4-T1～T8i18n
3. 根 `AGENTS.md`、`smart-livestock-server/AGENTS.md`、`Mobile/AGENTS.md`
4. 代码：
   - `SiteApplicationService`、`SiteController`、`CreateSiteCommand`
   - `SiteSummaryDto`/`SiteDetailDto`、`FenceDto`
   - `FenceApplicationService`、`FenceParticipationService`、`FenceGeometryValidator`
   - `LivestockSiteService`、`LivestockRepository` + JPA impl
   - `SiteAdjacencyRepository` + JPA impl
   - `AppOwnershipGuard`、`FenceController`
   - messages zh/en/default；ARB + gen-l10n
   - 新增/修改测试。

## 1. 评审目标

回答：
1. T1–T7 + T8i18n 是否按冻结规格实现？有无偏离/漏项？
2. 归属、角色、事务、配额、几何、删除/停用、参与三态、SITE_CHANGED 是否有真实缺陷？
3. 测试是否足以证明？哪些只靠 mock，真库约束是否覆盖？
4. 是否可以在前端 T8a 上继续？必须先修哪些？

## 2. 必查项

### A. API 与鉴权
- `SiteController` 的 list/get/create/rename/status/delete/remove-boundary/adjacency 路径、方法、状态码、响应体是否与 spec §8.2 一致。
- 每个带第二 id 的端点是否调用 `AppOwnershipGuard.requireSiteInFarm`/`requireFenceInFarm`；跨 farm 是否 404；WORKER 是否 403；B2B_ADMIN/OWNER 是否 200。
- `PUT /fences/{id}` 是否拒绝 siteId/alertOnExit，旧 status 是否忽略；`PUT /fences/{id}/participation`、`/site` 是否覆盖。
- `PUT /livestock/site` 是否批量、≤200、全有或全无、同 farm、目标 Site ACTIVE。
- `ResourceOwnershipGateTest` 的 ENFORCED 注册是否真实对应代码。

### B. 事务与数据
- `createSite` 是否原子：site/boundary/zones 失败是否整体回滚；是否先查重名；配额 1+N 是否按全部未删除 fence 行；超额是否 409；有无部分创建。
- zoneCount 是否包含 OFF 区域；只剩 OFF 区域 deleteSite 是否 409 而不是 FK 500。
- deleteSite 是否先删 boundary/adjacency；boundary 有 zones 是否拒绝；`deleteFence` 对 sub/boundary 的 resolved_type 是否按 spec；三级农场硬删是否拒绝。
- `clearSiteId` 的 `@Modifying` 是否有事务；disable 是否 resolveAll(SITE_DISABLED)、清 livestock、保留 adjacency。
- `SITE_CHANGED` 入口是否真被 T6 调用；软删除牲畜是否可能被分配（当前实现有没有排除）。
- `@Transactional` 是否覆盖 `createFence` 调用链；self-invocation 是否破坏事务。

### C. 几何/参与
- JTS 校验：<3、自相交、面积 0；zone 完整包含/重合；boundary 缩小是否校验全部子区域并返回 `error.boundary.zonesOutside`。
- 单条 POST /fences 的 zone 是否校验 active boundary；无 boundary 时是否允许。
- 参与三态映射；降级 reason/顺序；OFF 是否保留 alertOnExit；Boundary 是否拒绝；升级是否不回溯。
- `FenceDto.mode` 是否与 active/alertOnExit 一致；旧构造器/JSON 是否兼容。

### D. 测试与回归
- 新增测试是否真断言业务结果；是否只 mock 掉关键约束（Site 名唯一、boundary 唯一、FK、删除约束、配额）。
- 远程集成是否实际覆盖新增真库约束；如果没有用例，列为缺口。
- 既有 `FenceApplicationServiceTest`/`FenceControllerTest` 语义变化（sub 删除变 ZONE_DELETED、boundary 有 zones 拒绝）是否合理、是否破坏旧客户端。
- `./gradlew test -PexcludeIntegrationTests=true` 是否绿；全量 test 的失败是否只是 Docker/既有债务。
- 是否有 N+1/明显性能问题（listSites 按 Site 扫全 farm fences/alerts）。

### E. i18n/术语
- messages zh/en/default 是否三套对齐；新 key 是否齐全、无重复；用户可见文案是否仍有「场区/安全区域」。
- `FenceApplicationService` 默认站点名是否已改；后端硬编码中文错误是否可接受/是否应 key 化。
- ARB 261 keys 是否与 spec §11 一致；gen-l10n 生成是否成功；是否有 key 覆盖冲突。

## 3. 必跑命令

```bash
cd /Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2
git log --oneline e02b9494..HEAD
git diff --stat e02b9494..HEAD

cd smart-livestock-server
./gradlew test -PexcludeIntegrationTests=true
./gradlew test --tests '*SiteApplicationServiceTest' --tests '*FenceApplicationServiceTest' \
  --tests '*FenceParticipationServiceTest' --tests '*LivestockSiteServiceTest' \
  --tests '*FenceGeometryValidatorTest' --tests '*FenceControllerTest' \
  --tests '*AppOwnershipGuardTest' --tests '*ResourceOwnershipGateTest'

cd ..
./scripts/remote-integration-test.sh   # 123 testbed；不可达则标 BLOCKED

cd Mobile/mobile_app
flutter gen-l10n
flutter analyze --no-fatal-infos --no-fatal-warnings
```

## 4. 输出

保存到：
`docs/superpowers/plans/2026-12-11-P4-backend-dsh-review.md`

结构：
1. **结论**：PASS / PASS_WITH_FIXES / FAIL；能否进入 T8a；必须修的前置项。
2. **契约矩阵**：端点/角色/归属/spec 依据 → 实现 → 验证命令 → PASS/FAIL。
3. **Findings**：按 Blocker/High/Medium/Low；文件:行 + 证据 + 影响 + 建议。
4. **测试缺口**：只 mock 未真库覆盖的约束。
5. **回归**：旧 delete/create/update 行为变化。
6. **已核实项**。
7. **未运行项**。
8. **最小修复集**（无则“无”）。

## 5. 约束

- 只读；不改文件、不部署、不连 dev/test/223 数据库、不提交。
- 不重审冻结规格/原型；发现规格矛盾单独标 spec issue。
- 不把“未运行”写成“通过”。
- 不写空泛建议；指出具体端点/方法/测试。
