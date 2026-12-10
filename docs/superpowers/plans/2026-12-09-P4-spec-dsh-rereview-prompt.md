# P4 规格 + 两套高保真 · dsh 复审提示词（只读）

你是独立复审者。上一轮你已给出 `PASS_WITH_FIXES`（23 条）；作者已提交修复记录并更新规格/原型/plan。本轮只做**复审**：逐条核实修复是否真的落地、修复是否引入新问题、plan 是否可执行。只读，不修改文件、不部署、不连数据库、不碰 223/86/dev/test、不提交代码。

所有结论必须附实际证据（`file:line`、命令输出、Playwright 结果）；没有实际运行的检查不得写“通过”。不采信作者自述。

## 0. 工作区与输入

工作区：
`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`

必读：

1. 上轮评审：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-review.md`
2. 作者修复记录：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-review-response.md`
3. 被评审规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`
4. 静态原型：`docs/prototypes/fence-site-hierarchy-prototype.html`
5. 交互原型：`docs/prototypes/fence-site-hierarchy-interactive.html`
6. 实施计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` P4-T1～T13
7. 交接记录：`docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`
8. 代码事实（只核对契约，不重审 P2/P3）：
   `AppOwnershipGuard`、`SiteRepository`、`SiteAdjacencyRepository`、`FenceApplicationService`、
   `UpdateFenceCommand`、`FenceController`、`FenceJpaEntity`、`V20261207100300` 迁移、
   `ranch_fence_tab.dart`、`fence_form_page.dart`、`fence_page.dart`、`app_router.dart`、
   `role_permission.dart`、`app_colors.dart` / `app_shadows.dart` / `app_radius.dart`

## 1. 复审目标

回答三个问题：

1. 上轮 23 条（H1–H4、M1–M14、L1–L6）是否**逐条真实闭环**？作者是否只改了文字、没改到根因？
2. 修复是否引入新的规格/原型/plan/i18n/领域矛盾？
3. 现在是否可以开始 P4 plan 评审？是否可以开始编码（只读复审不授予编码，但可给结论）？

## 2. 逐条闭环矩阵（必须做）

对 23 条逐条输出：

| ID | 原问题（摘要） | 作者声称修复 | 独立证据（file:line / 命令输出） | 判定 |
| --- | --- | --- | --- | --- |
| H1 | 不存在的类被写成“沿用”；工作量低估 | ... | ... | CLOSED / PARTIAL / OPEN |
| H2 | plan 未同步 T5/T13/术语 | ... | ... | ... |
| H3 | PUT 缺角色注解 | ... | ... | ... |
| H4 | §11 键表缺 12+ 组 | ... | ... | ... |
| M1 | 无边界确认服务端无法判定 | ... | ... | ... |
| M2 | 静态 S4 相邻副文案不一致 | ... | ... | ... |
| M3 | 静态 S2 meta 不一致 | ... | ... | ... |
| M4 | 静态 S1 tile/区域标题不一致 | ... | ... | ... |
| M5 | S1 空态“右上”矛盾 | ... | ... | ... |
| M6 | O7 说明与规格不一致 | ... | ... | ... |
| M7 | 术语清理只列 3 个 error | ... | ... | ... |
| M8 | 数据表 active vs status | ... | ... | ... |
| M9 | 删除语义未对齐现有代码 | ... | ... | ... |
| M10 | Site 停用级联未落到本规格 | ... | ... | ... |
| M11 | 备注字段交叉引用失效 | ... | ... | ... |
| M12 | 章节顺序/C5 行数 | ... | ... | ... |
| M13 | 验收缺反例/配额未定义 | ... | ... | ... |
| M14 | AppBar 保存未随校验禁用 | ... | ... | ... |
| L1 | 向导删区域弹窗/toast 变体 | ... | ... | ... |
| L2 | 8 条反馈文案无 key | ... | ... | ... |
| L3 | 演示数据三态矛盾 | ... | ... | ... |
| L4 | 交互版令牌不全 | ... | ... | ... |
| L5 | §12 缺 O3/O5/O8；§13 无屏号 | ... | ... | ... |
| L6 | 无权限态无原型 | ... | ... | ... |

判定标准：
- **CLOSED**：修复点在文件里可定位，且与规格/另一套原型/plan 一致。
- **PARTIAL**：只改了声明或只改了一侧，仍有可复现矛盾。
- **OPEN**：未改或改错。

## 3. 必查重点

### A. H1 新建清单可执行性

- 规格 §8.6 是否列出真实类/方法签名；是否仍出现不存在的 `FarmResourceAccessGuard`。
- `SiteRepository` 现有方法是否够用；`SiteAdjacencyRepository` 写方法是否明确；`AppOwnershipGuard` 是否说明如何注入 SiteRepository。
- plan T1–T6 是否按新清单重估、是否仍有“≤30min”失实描述。
- 是否有循环依赖风险（SiteApplicationService ↔ FenceApplicationService）说明。

### B. H2/T13 plan 同步

- plan P4-T5 是否已是 `PUT /fences/{id}/participation`；是否还残留 `/alert-on-exit` 作为用户入口。
- P4-T13 是否存在，是否覆盖 S1 移除 +/编辑/删除、旧路由重定向、死 l10n 清理。
- plan 全文是否还有「场区」等旧术语。

### C. H3/H4 安全与键表

- spec §8.5 是否明确 `PUT /fences/{id}` 补 `@PreAuthorize`；A14 是否覆盖 B2B_ADMIN/WORKER 直连 API。
- §11.7 是否补齐上轮 H4 的 15 组 key；§11 总 key 是否无重复、en 无空值。
- 新增 key 的 zh 是否与原型逐字一致；是否存在“规格有正文、键表无 key”。

### D. M9/M10 删除与恢复

- §7.5 是否给出 `ZONE_ALERT_OFF / ZONE_DISABLED / ZONE_DELETED / SITE_DISABLED / FENCE_DISABLED` 总表。
- 删除 Site 是否明确先删 boundary/adjacency（FK 无级联）；Zone 删除是否固定 `deleteAlerts=false`；三级农场硬删是否拒绝。
- 是否仍把 `resolved_type` 写成待定/可复用。

### E. M14 AppBar

- 规格 S5b/S6/S7 是否写明 AppBar 保存与底部同禁用（0.42、点击无操作）。
- 交互原型是否在**拖拽后动态**更新 AppBar（不是只在首次渲染）；静态 S5c/S6 是否置灰。
- 实际点走：越界后 AppBar 无 data-action/0.42；裁剪后恢复；边界缩小后同理。

### F. 原型一致性/新回归

- 静态 vs 交互：
  - S1/S2 空态文案是否各自正确（S1「管理 ›」，S2「右上 ＋新建」）。
  - S1 无权限 variant 卡是否存在。
  - S2 meta、S4 边界卡 5 信息行 + 2 按钮、S7 相邻按钮+弹层。
  - 静态 S5c/S6 AppBar 置灰；交互 AppBar 动态置灰。
- 规格 §11.6 是否在 §12 之前；§15.1 是否在文末；C5 行数口径。
- 原型指纹是否与 spec §0.7 一致。
- 演示数据 `育肥栏` 是否 `alert:false, mode:'status'`。

### G. 术语/文案

- 用户可见文案是否仍有「场区/安全区域/子围栏」。
- §11.0 是否覆盖 10 个 properties key；中英同步要求是否写明。
- 规格中出现的禁用词是否仅在术语表/清理说明/“现 zh”列。

## 4. 必须实际运行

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

# 4. plan 残留
rg -n "PUT /fences/\{id\}/alert-on-exit|/alert-on-exit|场区|P4-T13" docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md

# 5. 代码事实
rg -n "record UpdateFenceCommand|PreAuthorize|hasAnyRole" smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java
rg -n "interface SiteAdjacencyRepository|findAdjacentSiteIds" smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/repository/SiteAdjacencyRepository.java
rg -n "class AppOwnershipGuard|requireFenceInFarm|SiteRepository" smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/support/AppOwnershipGuard.java
```

**交互复跑**（如果 dsh 有 Playwright/Chromium，沿用上轮 390×844 的方式）：

- 上轮 12 条流程 + 50 项断言应仍 PASS。
- 新增/必测：
  1. S5b 越界后 AppBar「保存」无 data-action 且 opacity 0.42；裁剪后恢复可点。
  2. S7 缩边界后 AppBar「保存」同样禁用；恢复后启用。
  3. S1 空态（清空 Site 后）文案为「点「管理 ›」进入配置」；S2 空态为「点右上「＋ 新建」开始」。
  4. 向导草稿删区域弹窗/ toast 为「区域已从草稿移除」。
  5. `育肥栏` 为仅状态且 alert:false。
- 若没有浏览器能力，明确写“未运行”，不得写通过。

## 5. 输出

保存到：
`docs/superpowers/plans/2026-12-09-P4-spec-dsh-rereview.md`

结构：

1. **结论**：PASS / PASS_WITH_FIXES / FAIL；能否开始 plan 评审；能否开始编码。
2. **闭环矩阵**：23 条逐条 CLOSED/PARTIAL/OPEN + 证据。
3. **新 Findings**：只报新问题或未闭环项；按 Blocker/High/Medium/Low；文件:行 + 证据 + 建议。
4. **已核实项**：指纹、HTML/JS、键表、12 流程、AppBar、静态/交互一致性。
5. **未运行项**。
6. **最小修复集**：进入 plan/编码前必须做的；无则写“无”。
7. **对计划的可执行性判断**：T1–T13 是否可直接拆给子智能体；哪些 Task 仍需拆分（若 >2h）。

## 6. 约束

- 只读；不改文件、不部署、不连库、不碰环境。
- 不重复上轮已 CLOSED 的内容长篇论证；用证据一行带过。
- 不接受“作者已改”作为证据；必须自己定位到行/运行到结果。
- 发现修复引入新矛盾时，明确是“改规格/改原型/改 plan/三者都改”。
- 不写“建议更详细”这类空话；要么指出具体缺失，要么不写。
