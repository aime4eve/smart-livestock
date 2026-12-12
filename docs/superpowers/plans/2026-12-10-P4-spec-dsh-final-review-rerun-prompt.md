# P4 规格 + 两套高保真 · dsh 终审复跑提示词（只读）

你是独立终审者。上一轮终审为 `PASS_WITH_FIXES`，只有 F-01～F-07（静态原型文案/规格落点），作者已修复。
本轮只做**终审复跑**：核实 F-01～F-07 是否真实闭环、修复是否引入新问题、135 项终审脚本是否全绿。
只读，不改文件、不部署、不连数据库、不碰 223/86/dev/test、不提交代码。所有结论附证据；不采信作者自述。

## 0. 工作区与输入

工作区：
`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`

必读：
1. 终审报告：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review.md`
2. 终审修复记录：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review-response.md`
3. 规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`
4. 静态原型：`docs/prototypes/fence-site-hierarchy-prototype.html`
5. 交互原型：`docs/prototypes/fence-site-hierarchy-interactive.html`
6. plan：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`
7. 终审脚本（若仍在）：`/tmp/p4final/run_v5.py`，日志 `/tmp/p4final/flows_v5.log`

## 1. 必查 F-01～F-07

| ID | 检查点 |
| --- | --- |
| F-01 | 静态 S2 主放牧区 pill 是否为『区域 3 · 参与 1』，且与规格 §5.2/§11 的 S2 规则一致 |
| F-02 | 静态 S7 状态条与文末 key 表是否已无『两种情况都』；是否为『…不允许保存，请先调整边界或区域。』/『…不允许保存。』 |
| F-03 | 静态 S5c 重合状态条是否为 `fenceZoneEqual` 全文：『区域与安全边界完全重合，保存已禁用：…请调整顶点或缩小区域。』 |
| F-04 | 静态 S7 地图左上是否有『安全边界 · 拖顶点调整』；规格外标题『边界预览（虚线 = 正在编辑的安全边界）』是否已删除 |
| F-05 | 静态 S5c 小围栏提示是否含 `R≈30m`（或与 key 模板 `R≈{r}m` 一致） |
| F-06 | 静态 S3c『添加区域走独立的两步表单…』、S5b『若几何越界…三条出路』、S4/S7『· 小围栏』是否已删除；规格/交互是否也没有这些句子 |
| F-07 | 规格 §8.6 是否已改『T2b/T5 落地』；全文『T2/T3』是否为 0 处 |

判定：CLOSED = 文件可定位且与规格/另一套原型一致；PARTIAL/OPEN 给出具体行。

## 2. 回归与一致性

- 指纹：`shasum -a 256` 两套原型，静态应为 `1d31905f7482505956cf5033df9a79490719328d153ede5796a529c4dfcf263d`，交互应为 `19d9eefa84637f6e509685674ed7c411467aafbaa5f3fe2a7dccce07965a7369`；与 spec §0.7 逐字一致。
- HTML 标签平衡：两套原型 errors 0；交互版 JS `node --check` 通过。
- §11 key：271 个，无重复；en 无空值；禁用词仅在术语表/清理说明/“现 zh”列。
- 静态/交互一致性抽检：S2 pill、S4 参与计数、S5c 重合/小围栏、S7 地图角标/图例/状态条、S6『更改 ›』。
- plan：P4-T0～T13 无 >2.5h Task；T2c/T9a1/T9a2 在；T2b/T5 承接单条创建/更新几何；T3 承接 remove-boundary/ZONE_DELETED/SITE_CHANGED。
- 规格 §14 表 21 行编号连续，含 T2c/T9a1/T9a2。

## 3. 必跑终审脚本

- 若 `/tmp/p4final/run_v5.py` 仍在：原样复跑，预期 **135 项全部 PASS**。
- 上一轮的 125 项基线断言不得回退；F-01～F-07 对应的 32k～32q 应从 FAIL 转 PASS。
- 若脚本不在：按上一轮 32 组流程重建等价检查，至少覆盖：
  1) S2 配额 8/20（静态）、7/20（交互）；
  2) S4 参与计数、S2 M>0 才显示参与；
  3) 编辑区域标题/更改入口；
  4) 迁移保存回新 Site S4；
  5) 凹边界裁剪禁用/函数返回 null；
  6) 配额不足 variant；
  7) AppBar 保存动态禁用；
  8) 向导草稿删区域 toast。
- 没有浏览器能力则明确写“未运行”，不得写通过。

## 4. 输出

保存到：
`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review-rerun.md`

结构：
1. **终审复跑结论**：PASS / PASS_WITH_FIXES / FAIL；是否可冻结规格/原型；是否可进入 plan 评审；是否存在编码前阻塞（PASS 时明确写“无编码前阻塞”）。
2. **F-01～F-07 闭环矩阵**：CLOSED/PARTIAL/OPEN + 证据。
3. **终审脚本结果**：135/135 或实际 PASS/FAIL；失败逐条归属。
4. **回归与新 Findings**：只报新问题/未闭环项；按 Blocker/High/Medium/Low。
5. **已核实项**：指纹、HTML/JS、键表、静态/交互抽检、plan 结构。
6. **未运行项**。
7. **最小修复集**：无则写“无”。

## 5. 约束

- 只读；不改文件、不部署、不连库、不碰环境。
- 已 CLOSED 项一行带过，不重复长篇论证。
- 不接受“作者已改”作为证据；必须自己定位到行/运行到结果。
- 发现新矛盾时明确改规格/改原型/改 plan/三者都改。
- 不写“建议更详细”这类空话。
