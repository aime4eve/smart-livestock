# P4 实施计划 · dsh 独立评审提示词（只读）

你是独立评审者。P4 规格与两套高保真已由 dsh 终审复跑 **PASS（135/135，无编码前阻塞）** 并冻结；本轮只评审 **P4 实施计划是否可执行**，不重审规格与原型。

只读：不修改文件、不部署、不连数据库、不碰 223/86/dev/test、不提交代码。所有结论必须附实际证据（`file:line`、命令输出）；没有实际核对的项不得写“通过”。不采信作者自述。

## 0. 工作区与输入

工作区：
`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`

必读：
1. 实施计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` P4-T0～T13
2. 冻结规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`
3. 两套原型：`docs/prototypes/fence-site-hierarchy-prototype.html`、`...-interactive.html`
4. 终审复跑：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review-rerun.md`
5. 交接：`docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`
6. 工作区规范：`AGENTS.md` §1/§3/§5b/§5c、`Mobile/AGENTS.md`
7. 代码事实（只核对计划落点，不重审 P2/P3）：
   `SiteRepository`、`SiteAdjacencyRepository`、`LivestockRepository`、
   `AppOwnershipGuard`、`FenceApplicationService`、`CreateFenceCommand`、
   `UpdateFenceCommand`、`FenceController`、`FenceJpaEntity`、
   `ranch_fence_tab.dart`、`fence_form_page.dart`、`fence_page.dart`、
   `app_router.dart`、`role_permission.dart`。

## 1. 评审目标

回答：

1. 计划是否覆盖冻结规格 §8.6 的全部新建/扩展类、§8.2 的全部端点、§5 的 S1–S8/O1–O8、§11 的 key 与术语清理？
2. 每个 Task 是否**可独立交给一个子智能体执行**：输入明确、改动文件/类明确、验证命令明确、失败反例明确、估时可信？
3. Task 依赖与顺序是否成立；是否存在“排在后面的 Task 才交付前面 Task 需要的方法”的倒置？
4. 是否标明环境阻塞（123/testbed 不可达、本机无 Docker、Testcontainers 不可跑）与不可标记通过的验证？
5. 是否满足工作区 30 分钟拆解粒度、串行执行、主智能体评审、Task 0 视觉保真准备等硬规则？
6. 是否可以从 plan 评审进入编码；若不能，给出最小 plan 修订集。

## 2. 必查项

### A. 规格覆盖矩阵

把规格中的以下对象逐个映射到 Task；没有落点的列为 MISSING：

- 后端类/方法（§8.6）：`SiteApplicationService`（create/list/get/rename/status/delete）、`SiteController`、`CreateSiteCommand`、`SiteAdjacencyRepository` 写方法、`AppOwnershipGuard.requireSiteInFarm`、`FenceParticipationService`、`FenceApplicationService` 的 `createBoundary/createZone/updateGeometry/updateSite/deleteZone/deleteBoundary/removeBoundary`、`LivestockRepository` 的 site 查询/计数/清空。
- 端点（§8.2）：Site CRUD/status/delete；Fence POST/PUT/PUT participation/PUT site/DELETE/remove-boundary；Adjacency GET/POST/DELETE。
- UI（§5）：S1–S8、O1–O8、T13 旧入口/旧路由。
- 文案/术语（§11）：T2c 的 10 个 properties + 默认站点名；§11.7/11.8/11.9 新 key；英文同步。
- 数据/错误（§8.1/§8.4/§7.5）：status 列、resolved_type 总表、几何合法性、配额 1+N、版本冲突 409。

### B. Task 可执行性

对 T0～T13 逐项输出：

| Task | 估时 | 覆盖对象 | 改动文件/类 | 验证命令 | 反例 | 依赖 | 判定 |
| --- | --- | --- | --- | --- | --- | --- | --- |
判定：READY / NEEDS_SPLIT / MISSING / BLOCKED。

重点：
- **30 分钟粒度**：计划 Task 可 >30min，但执行时必须能拆成 ≤30min 且可独立验证的子步。若计划没有子步，标 NEEDS_SPLIT 并给出建议拆法。
- T2a/T2b/T2c、T3、T4、T5、T6 的依赖：Repository 方法必须早于消费 Task；T2b 的单条 `POST /fences` 与 T5 的更新几何不能漏。
- T8a/T8b、T9a1/T9a2/T9b/T9c、T10 的 UI 拆分是否覆盖 S1–S8 与 O1–O8。
- T11 角色矩阵（OWNER/B2B_ADMIN/WORKER）与 T12 集成测试/远程脚本是否写明命令。
- T13 旧路由重定向、入口移除、死 l10n 清理是否可验证。

### C. 顺序/依赖/分支

- P4 必须从 P3 合并后的 master 拉分支；不得堆在 `feat/fence-gps-quality-p3`。
- 依赖方向：`SiteApplicationService → FenceApplicationService → SiteRepository`，禁止反向。
- T9a1/T9a2 必须先于 T9b/T9c/T10。
- T13 在 UI 入口切换后执行；旧路由保留一个版本。
- 是否要求每 Task 完成后主智能体评审、子智能体先评估评审意见再修。

### D. 环境与验证真实性

当前事实（需在报告中核对，不得默认）：
- 123 dev/GitLab/testbed 不可达（`dev:19080`/GitLab 返回 000）；223 为 ONPREM 发布验收机，无 JDK/Flutter/Gradle/git，只有 Docker，不能当开发/构建机。
- 本机有 Java/Flutter/Node，但当前 shell 无 Docker；Testcontainers/真库集成测试不可跑。
- 计划 T12 写“Testcontainers/远程集成脚本”，必须明确：123 恢复前该验证是 BLOCKED，不能标记通过；可先跑本地单测/编译，集成测试留待 123 或替代 testbed。
- T2b/T3 涉及真库约束（Site 名称唯一、boundary 唯一、删除约束、参与降级）必须有真库验证计划，不能只用 mock。
- T9 前端验证需要 `flutter analyze`/目标测试/截图；当前无实现，计划需写明。
- 是否有任何 Task 的“验证”依赖不可用环境却未标 BLOCKED。

### E. 验收/证据

- 每 Task 是否有具体命令（不是“单测/curl”泛称）。
- 是否要求实际运行输出；是否禁止“未运行标记通过”。
- 是否覆盖反例：重名、跨 farm、配额不足、越界/重合、无边界确认、Boundary 有 Zone 删除、三级农场硬删、参与降级告警恢复、迁移版本冲突、WORKER 403、旧路由 404。
- 是否覆盖 UI 入口可达性与截图对照（C1–C21）。
- 是否保留 P2/P3 回归基线（19 个既有失败；目标测试失败集合不扩大）。

### F. 风险与回滚

- 旧 FenceFormPage/FencePage 抽取是否列为独立 Task，旧能力不降级。
- 旧 `/fence/form`、`/fence` 深链重定向是否保留一个版本。
- 旧「启用告警/启用状态」死路径清理是否在 T13。
- 是否有数据回滚/flag？P4 是否可安全灰度？如不需要，说明理由。

## 3. 必须实际运行

```bash
cd /Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2

# 1. 计划任务与残留
rg -n "^#### P4-T|场区|/alert-on-exit|remove-boundary|ZONE_DELETED|SITE_CHANGED|P4-T2c|P4-T9a1|P4-T9a2" \
  docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md

# 2. 规格对象
rg -n "SiteApplicationService|SiteController|CreateSiteCommand|FenceParticipationService|requireSiteInFarm|createBoundary|createZone|updateGeometry|updateSite|deleteZone|deleteBoundary|removeBoundary" \
  docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md

# 3. 代码事实
rg -n "record CreateFenceCommand|record UpdateFenceCommand" smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/command
rg -n "PreAuthorize|hasAnyRole" smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java
rg -n "interface LivestockRepository|findByFarmIdAndSiteId|clearSiteId" smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repository/LivestockRepository.java
rg -n "class AppOwnershipGuard|SiteRepository" smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/support/AppOwnershipGuard.java

# 4. 环境（只探测，不改）
curl -s -o /dev/null -w 'dev:%{http_code}\n' --max-time 6 http://172.22.1.123:19080/
curl -s -o /dev/null -w 'gitlab:%{http_code}\n' --max-time 6 http://172.22.1.123/
ssh -o BatchMode=yes -o ConnectTimeout=5 hkt@172.17.10.223 'echo 223_OK; for c in java flutter gradle git node docker; do printf "%s:" $c; command -v $c || echo missing; done' 2>&1 | head
docker info --format '{{.ServerVersion}}' 2>&1 | head -2
```

不要求运行 Flutter/后端测试（本轮没有实现）；上述命令用于验证计划的环境假设与落点。

## 4. 输出

保存到：
`docs/superpowers/plans/2026-12-10-P4-plan-dsh-review.md`

结构：

1. **结论**：PASS / PASS_WITH_FIXES / FAIL；能否进入编码；不能则列阻塞。
2. **Task 表**：T0～T13，每行估时、判定（READY/NEEDS_SPLIT/MISSING/BLOCKED）、问题、最小修订。
3. **覆盖矩阵**：规格对象 → Task；MISSING 单列。
4. **依赖/顺序**：是否成立；给出必须调整的顺序。
5. **环境阻塞**：123/testbed/Docker/223 的具体影响；哪些验证必须标 BLOCKED。
6. **Findings**：按 Blocker/High/Medium/Low；文件:行 + 证据 + 建议。
7. **30 分钟拆解建议**：对 NEEDS_SPLIT 的 Task 给出 ≤30min 子步（不写代码）。
8. **最小修复集**：进入编码前必须改的 plan 条目；无则写“无”。

## 5. 约束

- 只读；不改文件、不部署、不连库、不碰环境。
- 不重审冻结规格/原型；如发现规格矛盾，单独标 spec issue，不计入 plan 缺陷。
- 不把“未运行”写成“通过”；环境不可用必须标 BLOCKED。
- 不写“建议更详细”这类空话；要么指出缺哪个 Task/命令/反例，要么不写。
