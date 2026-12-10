# P4 规格 + 两套高保真 独立评审（dsh，只读）

你是独立评审者，不是实现者。只读评审，不修改任何文件、不部署、不连数据库、不改 223/86/dev/test 环境、不提交代码。所有结论必须附实际证据（`file:line`、命令输出、截图/HTML 片段）；没有实际运行的检查不得写“通过”。

## 0. 工作区与输入

工作区：
`/Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2`

必读（按顺序）：

1. 被评审规格：`docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`
2. 静态高保真（11 屏）：`docs/prototypes/fence-site-hierarchy-prototype.html`
3. 可交互高保真：`docs/prototypes/fence-site-hierarchy-interactive.html`
4. 领域基线：`docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` §4/§5
5. 实施计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` P4-T1～T12
6. 交接记录：`docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`
7. 相关代码（只读核对，不评审 P2/P3 本身）：
   - `smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/model/Fence.java`
   - `.../domain/model/Site.java`
   - `.../domain/service/FenceStateMachine.java`
   - `.../application/fence/ThreeLevelFenceAlertEngine.java`
   - `.../application/fence/FenceAlertLifecycleService.java`
   - `.../application/FenceApplicationService.java`
   - `.../application/command/CreateFenceCommand.java`
   - `.../application/command/UpdateFenceCommand.java`
   - `.../application/dto/FenceDto.java`
   - `.../interfaces/FenceController.java`
   - `smart-livestock-server/src/main/resources/db/migration/V20261207100000__fence_sites_hierarchy.sql`
   - `V20261207100100__fence_site_columns.sql`
   - `V20261207100200__fence_site_backfill.sql`
   - `V20261207100300__fence_site_constraints.sql`
   - `Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart`
   - `Mobile/mobile_app/lib/features/pages/fence_form_page.dart`
   - `Mobile/mobile_app/lib/features/pages/fence_page.dart`
   - `Mobile/mobile_app/lib/app/app_router.dart`
   - `Mobile/mobile_app/lib/core/permissions/role_permission.dart`
   - `Mobile/mobile_app/lib/core/theme/app_colors.dart` / `app_radius.dart` / `app_shadows.dart`

## 1. 评审目标

回答一个问题：**这份 P4 规格 + 两套原型，是否足以支撑 P4 plan 和后续编码，且规格与两套原型完全一致、领域规则正确、可实现、无隐藏阻塞？**

不要泛泛评价“写得好/不够详细”。只报可执行的问题。

## 2. 必查项

### A. 规格 ↔ 静态原型（逐屏）

- 规格 §3 的 11 屏/锚点是否与静态原型实际屏幕一一对应（S1、S2、S3a/3b/3c、S4、S5a/5b、S5c、S6、S7）。
- 逐屏核对：AppBar 标题/右侧 action、stepper、字段、按钮、空态、状态条、徽标、说明文案。
- 重点：S1 无「管理」AppBar 按钮；S3 向导 AppBar 统一「新建预警区域 + 取消」；S4 边界卡 6 行与两按钮；S5a 默认「仅状态」；S6 多边形顶点工具栏、无几何来源 chips；S7 相邻关系为「按钮 + 弹层」而非页内表单。
- 静态原型中的示例数据（面积/zone 数/告警数）允许与交互版不同；只核对结构、文案、交互，不把样例数值当缺陷。

### B. 规格 ↔ 交互原型（逐流程）

- 交互版 §12.1 的 12 条必走流程是否都能在规格中找到对应规则与文案。
- 参与三态：`参与预警 / 仅状态（默认） / 不参与` ↔ `active/alert_on_exit` 映射；降级确认、未恢复告警自动恢复、Boundary 不单独设置、Site 停用级联。
- 多边形边界：默认 5–6 顶点；拖任意顶点；添加（最长边中点）/删除/重置；最少 3、最多 12；包含校验 point-in-polygon；完全重合按顶点集合；裁剪预览（凸 S-H / 凹近似）；边界编辑重校验。
- 严格删除：Zone 删除；Boundary 有 Zone 只能「移除并降级」；Site 有 Zone/牲畜不可删；空 Site 可删；停用/启用。
- 弹层 O1–O7 与 toast 的标题/正文/按钮/触发条件是否与规格 §6 一致。
- 交互原型的真实状态机是否与规格描述一致（不是只看静态截图）。

### C. 规格自身完整性/一致性

- 章节交叉引用是否正确（§0/§5/§6/§7/§11/§12/§13）。
- 屏幕 ID、S1–S8/O1–O8、验收项 A01–A18 是否覆盖所有页面与交互；有无孤立章节/未引用规则。
- i18n：key 是否重复；`zh` 是否与两套原型逐字一致；是否有原型出现但表内缺失的用户可见文案；`en` 是否缺失。
- 术语：用户可见文案是否仍出现「场区/安全区域/子围栏」等禁用词。
- 设计令牌：颜色/间距/圆角/阴影是否与 `AppColors/AppSpacing/AppRadius/AppShadows` 同源；是否有硬编码色值或与原型不一致。
- 原型基线指纹：用 `shasum -a 256` 核对规格 §0.7 与实际文件；不一致即报。

### D. 领域正确性（对照 P2 设计）

- Site/Boundary/Zone 层次、每 Site 最多 1 条 ACTIVE boundary、Zone 必须完全在 Boundary 内。
- Boundary/Zone 的告警语义：Boundary 只发 APPROACHING + 聚合；Zone `alert_on_exit` 门控；不参与时退出评估。
- 参与方式降级是否错误地影响 Site 聚合/其他 Zone；停用/启用/删除的 AUTO_RESOLVED 语义是否完整。
- 无 Boundary 降级（只跑 Zone 三级）、小围栏 D≥R、边界重叠警告、相邻关系 WARNING/CRITICAL 口径。
- 是否存在与 P2 已实现代码冲突的假设（例如 `Fence.active` 是否真被引擎过滤、Boundary 是否拒绝 alertOnExit）。

### E. 可实现性/后端契约

- API 端点、DTO、错误码、鉴权矩阵是否与现有代码风格/路径一致；是否有缺失端点（如 Site 删除、参与方式、原子创建、移除边界）。
- `UpdateFenceCommand`/`FenceController` 的现状是否如规格所述不接收 status/alertOnExit；参与三态 API 是否真的能落地。
- P1 迁移是否已回填 site_id；是否还需要新迁移；Boundary 唯一约束/外键是否支持规格中的删除/停用/移除边界。
- 删除 Site/Boundary/Zone 的级联与告警恢复是否有可调用的现有服务；`resolved_type` 取值是否明确。
- 配额、角色、farm 归属、跨 farm 404/403、事务/原子性是否有漏洞。
- 旧「新建围栏/编辑围栏」处置：入口移除、几何组件复用、旧路由重定向、深链 fenceType 分流、旧开关死路径清理是否完整且不丢功能。

### F. 可测试/可验收

- §13 的验收项是否可执行、可判定；是否缺少关键反例（越界/重合/无边界/降级/停用/旧路由/权限/配额）。
- 必跑命令是否与仓库现状一致；是否有“未运行却标记通过”的风险。
- 是否明确要求截图与两套原型逐屏对照。

## 3. 必须实际运行的独立验证

在 dsh 环境中尽量执行；不能执行的，明确写“未运行/环境不具备”，不得写通过。

```bash
cd /Volumes/DEV/00-products-dev/hkt-smart-agentic/L3-smart-livestock/.worktrees/fence-three-level-alert-p2

# 1. 原型基线指纹
shasum -a 256 docs/prototypes/fence-site-hierarchy-prototype.html \
                 docs/prototypes/fence-site-hierarchy-interactive.html

# 2. HTML 标签平衡（python3）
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
    for e in errs[:5]: print(' ',e)
PY

# 3. 交互版 JS 语法
python3 -I - <<'PY'
s=open('docs/prototypes/fence-site-hierarchy-interactive.html',encoding='utf-8').read()
open('/tmp/fence-proto.js','w',encoding='utf-8').write(s.split('<script>',1)[1].rsplit('</script>',1)[0])
PY
node --check /tmp/fence-proto.js

# 4. i18n key 重复 + 禁用词 + 规格哈希
python3 -I - <<'PY'
import re
from collections import Counter
s=open('docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md',encoding='utf-8').read()
keys=re.findall(r'^\| `([A-Za-z][A-Za-z0-9]*)` \|',s,re.M)
print('keys',len(keys),'dups',[k for k,c in Counter(keys).items() if c>1])
for w in ['场区','安全区域']:
    print(w, s.count(w))
PY

# 5. 代码事实核对（示例）
rg -n "record UpdateFenceCommand|alertOnExit|status" smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/command/UpdateFenceCommand.java smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/FenceController.java
rg -n "filter\\(Fence::isActive\\)|alertOnExit" smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/fence/ThreeLevelFenceAlertEngine.java smart-livestock-server/src/main/java/com/smartlivestock/ranch/domain/service/FenceStateMachine.java
```

如果 dsh 具备浏览器/Node 交互能力，可再执行交互原型的 12 条流程；不具备就只做代码/静态核对，并注明未运行。

## 4. 输出

保存报告到：
`docs/superpowers/plans/2026-12-09-P4-spec-dsh-review.md`

报告结构：

1. **结论**：PASS / PASS_WITH_FIXES / FAIL；是否可以开始 P4 plan；是否可以开始编码（只读评审不涉及编码授权）。
2. **Findings**（按严重度排序，最多 30 条）：
   | ID | 严重度 | 类型 | 文件:行 | 问题 | 证据 | 影响 | 建议 |
   - 严重度：Blocker / High / Medium / Low。
   - 类型：spec / static-prototype / interactive-prototype / code-contract / legacy / testability。
   - 每条必须能在指定文件定位；不得凭印象。
3. **已核实一致项**：列出你实际核对过的屏幕/流程/哈希/代码事实，证明覆盖范围。
4. **未运行项**：明确写哪些检查因环境不具备而未运行。
5. **建议的最小修复集**：只列进入 P4 plan 前必须修的；风格/润色不列。

## 5. 约束

- 只读；不修改文件、不部署、不连数据库、不碰 223/86/dev/test。
- 不重审 P2/P3 的实现质量；只核对 P4 规格是否与它们冲突。
- 不采信作者自述；所有可验证断言自行跑命令/grep。
- 发现规格与原型不一致时，先判断哪一方是错的，再给出“改规格/改原型/两者都改”的具体建议。
- 不要用“建议补充更详细”这类空话；要么指出缺哪一屏/哪一条规则/哪一个 key，要么不写。
