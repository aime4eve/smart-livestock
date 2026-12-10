# P4 实施计划 · dsh 增量复审提示词（只读）

你是独立复审者。上一轮计划评审为 **FAIL**（H1–H5、M1–M14、L1–L8、SI-1–SI-6）；作者已按修复记录重写 P4 计划、补 30 分钟子步、同步规格与用户裁决。P3 已合并 master，P4 分支已从 master 拉出。

本轮只做**增量复审**：核 H1–H5、M1–M14、L1–L8、SI 是否真实闭环；计划是否可执行；是否还有编码前阻塞。不重审冻结规格/原型（除非发现计划与规格矛盾）。

只读，不改文件、不部署、不连库、不提交。所有结论附证据；不采信作者自述。

## 0. 工作区与输入

工作区：
`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`

必读：
1. 上轮计划评审：`docs/superpowers/plans/2026-12-10-P4-plan-dsh-review.md`
2. 修复记录：`docs/superpowers/plans/2026-12-10-P4-plan-dsh-review-response.md`
3. 更新计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`
4. 子步 annex：`docs/superpowers/plans/2026-12-10-P4-plan-substeps.md`
5. 规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`
6. 原型：`docs/prototypes/fence-site-hierarchy-prototype.html`、`...-interactive.html`
7. 交接：`docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`
8. 代码事实：`FenceController`、`FenceApplicationService`、`LivestockRepository`、
   `AppOwnershipGuard`、`ranch_fence_tab.dart`、`fence_form_page.dart`、`fence_page.dart`、
   `app_router.dart`、`validation_wizard_page.dart`。

## 1. 分支/前置

- P3 MR !30 已合并 master，merge commit `e02b9494`。
- P4 分支 `feat/fence-site-management-p4` 从 `e02b9494` 拉出，当前 HEAD 为 P4 文档提交（无业务代码）。
- 计划必须写明：P4 从 P3 合并后的 master 拉分支；不得堆在 P3 分支。
- 核验 `git log`/`git status`，确认当前分支与 base；不要只看作者声明。

## 2. 必查闭环矩阵

| ID | 上轮问题 | 作者处置 | 独立证据 | CLOSED/PARTIAL/OPEN |
| --- | --- | --- | --- | --- |
| H1 | S8 无 Task | T8c | ... | ... |
| H2 | 依赖倒置 3 处 | T4 前移；SITE_CHANGED 落 T3；T2a 拿 error keys | ... | ... |
| H3 | 验证命令泛称 | 验证命令速查表 + 子步命令 | ... | ... |
| H4 | 17/20 Task >30min 无子步 | substeps annex | ... | ... |
| H5 | 环境阻塞未标 | 前置条件 + T3/T11/T12 BLOCKED | ... | ... |
| M1–M14 | 逐条 | ... | ... | ... |
| L1–L8 | 逐条 | ... | ... | ... |
| SI-1–SI-6 | 用户裁决 | ... | ... | ... |

判定：CLOSED=文件可定位且与规格/计划一致；PARTIAL/OPEN 给出具体行。

重点：
- T4 是否真的排在 T3 前；T3 是否不再依赖 T6；T6 依赖 T3。
- T2a 是否落 nameRequired/nameExists/notFound；T2b 是否单条 POST /fences、配额 409、全部未删除行。
- T5 是否 PUT 契约、FenceDto.mode、冲突 key、边界子区域越界 400。
- T6 批量契约 200/全有或全无；T7 审计事件；T8i18n；T8c；T9pre；T13 五调用方与全部清理。
- 每 Task 是否有可复制命令；子步是否 ≤30min 且可独立验证。
- 环境：123 当前可用；若不可达 T3/T11/T12 的远程验证必须 BLOCKED；本机无 Docker；223 不是构建机。

## 3. 必跑检查

```bash
cd /Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2

git log --oneline -3
git status --short --branch | head
git merge-base --is-ancestor e02b9494 HEAD && echo BASE_OK

rg -n "^#### P4-T|P4-T2c|P4-T8i18n|P4-T8c|P4-T9pre|P4-T13|BLOCKED|场区|/alert-on-exit|T2/T3|T3.*T6" \
  docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md

rg -n "PUT /livestock/site|error.site.quotaExceeded|error.boundary.zonesOutside|error.fence.invalidField|本次全部清理|SITE_CHANGED" \
  docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md

rg -n "P4-T1|P4-T13|T1～T12" docs/superpowers/plans/2026-12-09-P3-P4-handoff.md
```

原型指纹/HTML/JS 若未改动可只抽查；若计划修订改了原型，再跑 shasum 与 HTML/JS。

## 4. 输出

保存到：
`docs/superpowers/plans/2026-12-10-P4-plan-dsh-rereview.md`

结构：
1. **结论**：PASS / PASS_WITH_FIXES / FAIL；能否进入编码；阻塞。
2. **闭环矩阵**：H1–H5、M1–M14、L1–L8、SI-1–SI-6。
3. **Task 表**：T0–T13（含 T2c/T8i18n/T8c/T9pre），估时、依赖、验证命令、子步、判定 READY/NEEDS_SPLIT/MISSING/BLOCKED。
4. **新 Findings**：只报新问题/未闭环项；Blocker/High/Medium/Low。
5. **分支/环境核实**。
6. **未运行项**。
7. **最小修复集**：无则写“无”。

## 5. 约束

- 只读；不改文件、不部署、不连库、不碰环境。
- 不重审冻结规格/原型；发现计划与规格矛盾时单独标 spec issue。
- 不把“未运行”写成“通过”；环境不可用标 BLOCKED。
- 已 CLOSED 项一行带过；不写“建议更详细”这类空话。
