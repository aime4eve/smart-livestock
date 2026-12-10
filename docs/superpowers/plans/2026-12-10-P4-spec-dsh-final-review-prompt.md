# P4 规格 + 两套高保真 · dsh 终审提示词（只读）

你是独立终审者。此前三轮均为 `PASS_WITH_FIXES`；作者已处置 H/M/L、N1–N12、R-01–R-14。本轮只做终审：
1) 核实 R-01～R-14 是否真实闭环；
2) 回归抽查此前 High/Medium（H1–H4、M1–M14、N1–N4、M9/M10/M14）是否被后续修改破坏；
3) 判断规格/两套原型/plan/i18n 是否达到“可进入 plan 评审”的质量，是否还有编码前必须修的项。

只读：不修改文件、不部署、不连数据库、不碰 223/86/dev/test、不提交代码。所有结论必须附实际证据（file:line、命令输出、Playwright 结果）；没有实际运行的检查不得写“通过”。不采信作者自述。

## 0. 工作区与输入

工作区：
`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`

必读：
1. 第三轮复审：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-rereview2.md`
2. 第三轮修复记录：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-rereview2-response.md`
3. 前两轮报告与修复记录：
   - `2026-12-09-P4-spec-dsh-review.md`
   - `2026-12-09-P4-spec-dsh-review-response.md`
   - `2026-12-09-P4-spec-dsh-rereview.md`
   - `2026-12-09-P4-spec-dsh-rereview-response.md`
4. 规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`
5. 静态原型：`docs/prototypes/fence-site-hierarchy-prototype.html`
6. 交互原型：`docs/prototypes/fence-site-hierarchy-interactive.html`
7. 计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` P4-T0～T13
8. 交接：`docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`
9. 代码事实（只核对契约，不重审 P2/P3）：
   `AppOwnershipGuard`、`SiteRepository`、`SiteAdjacencyRepository`、
   `LivestockRepository`、`FenceApplicationService`、`CreateFenceCommand`、
   `UpdateFenceCommand`、`FenceController`、`FenceJpaEntity`、
   `V20261207100300` 迁移、`FarmFenceUsageResolver`、
   `ranch_fence_tab.dart`、`fence_form_page.dart`、`fence_page.dart`、
   `app_router.dart`、`role_permission.dart`、`AppColors/AppShadows/AppRadius`。

## 1. 终审结论要回答

- R-01～R-14 是否全部 CLOSED？有 PARTIAL/OPEN 的给出最小修复。
- 此前 24 条 + 12 条是否有回归？重点抽查 H1–H4、M9/M10/M14、N1–N4。
- 规格、静态原型、交互原型、plan、i18n 是否互相一致（结构/文案/状态/任务/指纹）。
- 是否可以进入 P4 plan 评审？
- 是否存在编码前必须修的问题？若没有，明确写“无编码前阻塞”。

## 2. 必查项

### A. R-01～R-14 闭环矩阵

逐条输出：

| ID | 原问题 | 作者声称 | 独立证据 | CLOSED/PARTIAL/OPEN |
| --- | --- | --- | --- | --- |
| R-01 | 术语清理无 Task | ... | ... | ... |
... R-14

判定：CLOSED=文件可定位且与规格/原型/plan 一致；PARTIAL=只改声明或只改一侧；OPEN=未改/改错。

重点核实：
- R-01：plan 是否有 T2c；T11 是否有术语断言；spec §14 是否同步。
- R-02：T2a 是否前移 LivestockRepository 三个方法；T3 是否写 SITE_CHANGED + 重基线；T6 是否只留端点/批量。
- R-03：T2b 是否覆盖 POST /fences 单条创建；T3/T5 是否承接 delete*/update*/remove*；T5 是否含更新路径几何校验。
- R-04～R-07：§11.9 状态、迁移失败分支、服务端固定文案、tooFew vs invalidGeometry。
- R-08：静态「已用 8/20」、交互「已用 7/20」；指纹。
- R-09：participatingZoneCount 定义与 S2/S4 显示条件。
- R-10：第二轮 response 是否已更正三处不实说法。
- R-11：boundaryExists 英文两处是否一致。
- R-12：凹边界裁剪是否禁用/返回 null；生产是否仍要求 JTS；是否还有静默错误结果。
- R-13：迁移保存后是否回新 Site S4；交互版父视图是否切换。
- R-14：quota key、静态 variant、§8.5 禁用态是否齐全。

### B. 回归抽查

- H1：§8.6 新建清单与 plan T1–T6（含 T2a/b/c、T3/T5）是否仍一致；有无循环依赖说明。
- H3：PUT 补角色注解、A14 角色矩阵是否仍在。
- H4：§11 键表是否无重复、en 无空值、§4–§10 文案是否有 key 可映射。
- M9/M10：删除语义、resolved_type 总表、硬删拒绝是否仍统一。
- M14：AppBar 保存是否仍随校验禁用（拖拽后动态）。
- N1：formMode/participation 是否仍分离；编辑态/O4 可达。
- N2：迁移端点/规则/交互保存是否仍一致。
- N3/N4：凸裁剪、凹边界 crossing、生产 JTS 口径是否仍一致。

### C. 原型/规格/计划一致性

- 两套原型：S1/S2 空态、S2 配额行、S4 参与计数、S5a 默认仅状态、S6「更改 ›」、S7 工具栏、S8 按钮+弹层。
- 规格 §11.6 在 §12 前、§15.1 在文末、C1–C21；§14 任务编号连续且覆盖 T2c/T9a1/T9a2。
- plan：P4-T0～T13 无超过 2.5h 的 Task；T9a1/T9a2 拆分；T11/T12 工时；T2c 存在。
- i18n：§11.0 10 个 properties + 默认站点名；§11.8/11.9 新 key；无重复、en 无空值。

### D. 运行时/交互

如果 dsh 有 Playwright/Chromium，沿用上一轮 28 组流程，并补：
1. S2 配额行：静态 8/20、交互 7/20。
2. S4 区域标题「N 个 · 参与 M」；S2 仅 M>0 显示参与。
3. 编辑区域标题「编辑区域」，出现「更改 ›」；新建态不出现。
4. 迁移保存后回到**新 Site 的 S4**，原 Site 不再有该区域，新 Site 恰好一份。
5. 凹边界：裁剪入口提示不支持或不可用；函数级 `clipPolygonToPolygon(concave)` 返回 null；不得出现“应用裁剪后变 inside”。
6. 配额不足静态 variant：已用 20/20 + ＋新建禁用。
7. 拖拽越界后 AppBar 保存 0.42 且无 data-action；恢复后可用。
8. 向导草稿删区域 toast「区域已从草稿移除」。
没有浏览器则明确“未运行”，不得写通过。

## 3. 必须实际运行

```bash
cd /Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2

# 1. 指纹
shasum -a 256 docs/prototypes/fence-site-hierarchy-prototype.html \
                 docs/prototypes/fence-site-hierarchy-interactive.html
# 与 spec §0.7 比对

# 2. HTML + JS
python3 -I - <<'PY'
from html.parser import HTMLParser
for p in ['docs/prototypes/fence-site-hierarchy-prototype.html',
          'docs/prototypes/fence-site-hierarchy-interactive.html']:
    s=open(p,encoding='utf-8').read()
    void={'meta','br','img','input','hr','link','source','area','base','col','embed','param','track','wbr'}
    st=[];errs=[]
    class P(HTMLParser):
        def handle_starttag(self,t,a):
            if t not in void: st.append((t,self.getpos()))
        def handle_endtag(self,t):
            if t in void: return
            if not st: errs.append('extra '+t); return
            x,pos=st.pop()
            if x!=t: errs.append(f'{x}@{pos} closed by {t}@{self.getpos()}')
    P().feed(s)
    for t,pos in st: errs.append(f'unclosed {t}@{pos}')
    print(p,'errors',len(errs))
PY
python3 -I - <<'PY'
s=open('docs/prototypes/fence-site-hierarchy-interactive.html',encoding='utf-8').read()
open('/tmp/fence-proto.js','w',encoding='utf-8').write(s.split('<script>',1)[1].rsplit('</script>',1)[0])
PY
node --check /tmp/fence-proto.js

# 3. key 重复/en 空值/禁用词
python3 -I - <<'PY'
import re
from collections import Counter
s=open('docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md',encoding='utf-8').read()
keys=re.findall(r'^\| `([A-Za-z][A-Za-z0-9]*)` \|',s,re.M)
print('keys',len(keys),'dups',[k for k,c in Counter(keys).items() if c>1])
for w in ['场区','安全区域','子围栏']: print(w,s.count(w))
PY

# 4. 计划残留/任务
rg -n "场区|/alert-on-exit|remove-boundary|ZONE_DELETED|P4-T2c|P4-T9a1|SITE_CHANGED" \
  docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md

# 5. 代码事实
rg -n "PreAuthorize|hasAnyRole" smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java
rg -n "interface LivestockRepository|findByFarmIdAndSiteId|clearSiteId" smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repository/LivestockRepository.java
rg -n "class AppOwnershipGuard|SiteRepository" smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/support/AppOwnershipGuard.java
```

## 4. 输出

保存到：
`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review.md`

结构：

1. **终审结论**：PASS / PASS_WITH_FIXES / FAIL；能否进入 plan 评审；是否存在编码前阻塞；若 PASS 明确写“无编码前阻塞”。
2. **R-01～R-14 闭环矩阵**：逐条 CLOSED/PARTIAL/OPEN + 证据。
3. **回归抽查**：H1–H4、M1–M14、N1–N4 中被破坏的项；没有则写“无回归”。
4. **新 Findings**：只报本轮新问题/未闭环项；按 Blocker/High/Medium/Low；文件:行 + 证据 + 建议。
5. **已核实项**：指纹、HTML/JS、键表、交互流程、静态/交互一致性、plan 任务结构。
6. **未运行项**。
7. **最小修复集**：无则写“无”。

## 5. 约束

- 只读；不改文件、不部署、不连库、不碰环境。
- 不重复长篇论证已 CLOSED 项；用证据一行带过。
- 不接受“作者已改”作为证据；必须自己定位到行/运行到结果。
- 发现新矛盾时明确改规格/改原型/改 plan/三者都改。
- 不写“建议更详细”这类空话；要么指出具体缺失，要么不写。
