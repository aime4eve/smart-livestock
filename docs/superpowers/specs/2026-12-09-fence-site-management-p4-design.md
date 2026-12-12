# P4 围栏空间层次管理设计规格（Site / 安全边界 / 区域）

- 状态：v1.0 已冻结（2026-12-10 dsh 终审复跑 PASS，135/135，无编码前阻塞）
- 关联：issue #78；P2 已合并（MR !27）；P3 分支冻结；P4-T0 原型评审通过
- UI 基线（同时生效，必须逐字、逐流程一致）：
  1. 静态分屏：`docs/prototypes/fence-site-hierarchy-prototype.html`（11 屏：1、2、3a、3b、3c、4、5a、5b、5c、6、7）
  2. 可交互：`docs/prototypes/fence-site-hierarchy-interactive.html`（同一套流程的真实状态机，含拖拽、弹层、toast、降级确认）
- 领域基线：`docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` §4（告警状态机）与 §5（空间层次）
- 实施计划：`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` P4-T1～T13；本规格细化为可验收的 UI/交互/API 契约
- 交接记录：`docs/superpowers/plans/2026-12-09-P3-P4-handoff.md`

---

## 0. 一致性契约（硬规则）

1. **两套原型同时是 UI 正本**：静态版定义版式与文案，交互版定义行为与状态。实现不得只参考其中一套。
2. **冲突裁决**：版式/文案冲突以静态版为准；交互/状态/校验冲突以交互版为准；发现冲突必须在同一次变更中同时修正两套原型与本规格，不允许带差异进入开发。
3. **逐屏验收**：本规格 §3 的 11 屏（S1–S8 及其子步骤）与 §13 的验收项一一对应；每个实现 PR 必须附 390×844 截图，与静态原型逐屏对照。
4. **逐流程验收**：本规格 §5–§7 的交互必须能在交互原型中复现；实现 PR 必须附关键流程录屏或集成测试证据。
5. **文案逐字一致**：所有面向用户的中文文案以 §11 的 i18n 表为准；表内 `zh` 值必须与两套原型逐字一致。改文案必须同时改两套原型、本规格和 ARB。
6. **原型不是生产代码**：原型中的坐标、面积、示例设备号、告警数仅为演示；生产值来自 API 与几何计算。两套原型的示例数据（面积、zone 数、告警数）允许不同，**一致性核对的是结构、文案与交互，不是示例数值**。
7. **基线指纹**（本规格 v1.0 冻结时）：
   - 静态版：`1d31905f7482505956cf5033df9a79490719328d153ede5796a529c4dfcf263d`
   - 交互版：`19d9eefa84637f6e509685674ed7c411467aafbaa5f3fe2a7dccce07965a7369`
   - 任何原型改动必须同步更新本规格与指纹；实现 PR 合入前用 `shasum -a 256` 核对，指纹不一致即视为 UI 基线漂移。

---

## 1. 范围

### 1.1 本规格覆盖

- 牧场页围栏 Tab 的只读监控与「管理 ›」入口；
- 围栏预警区域（Site）管理列表、创建三步向导、管理详情；
- 安全边界（Boundary）配置/编辑、多边形顶点编辑、子区域重校验；
- 区域（Zone）新增/编辑两步表单、参与三态、轨迹/手动/GPX 几何来源；
- 区域包含校验、完全重合阻断、越界裁剪预览；
- 预警参与方式徽标与快速切换弹层；
- 预警区域相邻关系；
- 严格删除、停用/启用、移除边界降级；
- 旧「新建围栏 / 编辑围栏」的入口处置与路由兼容；
- 上述功能的 API、鉴权、错误码、i18n、设计令牌、验收清单。

### 1.2 不做

- 牲畜归属的批量分配/转移 UI（P4-T6 只交付 API；本原型仅显示牲畜计数与删除阻塞原因）；
- 告警引擎内部状态机改动（P2 已交付；本规格只定义参与方式到 `active`/`alert_on_exit` 的映射）；
- 设备质量 E（P3）；
- 独立审计表（沿用 P4-T7 结构化日志结论）；
- 离线编辑、草稿跨设备同步；
- 其他几何类型（圆形/矩形）作为边界默认形状：矩形仅作为多边形特例，不再作为默认模板。

---

## 2. 术语与层次

```
Farm 牧场
└── Site 围栏预警区域（原“场区”）
    ├── Boundary 安全边界（每个 Site 最多 1 条 ACTIVE；定义预警区域范围）
    └── Zone 区域（0..N；位于 Boundary 内，可单独配置参与方式）
Adjacency：Site 对之间的相邻关系（无向）
```

| 术语 | 禁止用语 | 说明 |
| --- | --- | --- |
| 围栏预警区域 | 场区、安全区 | Site 的唯一界面名词 |
| 安全边界 | 安全区域、边界围栏 | Boundary 的唯一界面名词 |
| 区域 | 子围栏、内围栏 | Zone 的唯一界面名词 |
| 参与预警 | 启用告警 | Zone 的三态之一，含状态推进与区域告警 |
| 仅状态 | 关闭告警 | Zone 只推进状态，不生成区域告警 |
| 不参与 | 停用围栏 | Zone 退出评估，几何保留 |

### 2.1 参与三态（Zone）

| UI | 后端映射 | 状态推进 | 区域告警 | 站点聚合 |
| --- | --- | --- | --- | --- |
| 参与预警 | `status=ACTIVE`（active=true），`alert_on_exit=true` | 是 | 是 | 不受 Zone 影响 |
| 仅状态（默认） | `status=ACTIVE`（active=true），`alert_on_exit=false` | 是 | 否 | 不受 Zone 影响 |
| 不参与 | `status=DISABLED`（active=false，保留 `alert_on_exit` 原值） | 否 | 否 | 不受 Zone 影响 |

- Boundary 不单独设置参与方式：随 Site 启用/停用；Site 停用后该 Site 下全部围栏退出评估。
- Zone 新建默认「仅状态」，与现有 `alert_on_exit` 默认 false 对齐。
- 降级（参与预警→仅状态、任意→不参与）必须二次确认，并说明该 Zone 未恢复告警将自动恢复。

---

## 3. 屏幕清单与原型映射

| ID | 静态原型 | 交互原型流程 | 用途 |
| --- | --- | --- | --- |
| S1 | [屏 1](../../prototypes/fence-site-hierarchy-prototype.html#screen-1) | 初始页 | 牧场页 · 围栏 Tab 只读监控 |
| S2 | [屏 2](../../prototypes/fence-site-hierarchy-prototype.html#screen-2) | 围栏 Tab「管理 ›」 | 围栏预警区域管理列表 |
| S3 | [屏 3a](../../prototypes/fence-site-hierarchy-prototype.html#screen-3a) / [3b](../../prototypes/fence-site-hierarchy-prototype.html#screen-3b) / [3c](../../prototypes/fence-site-hierarchy-prototype.html#screen-3c) | 列表「＋ 新建」 | 新建预警区域三步向导 |
| S4 | [屏 4](../../prototypes/fence-site-hierarchy-prototype.html#screen-4) | 列表点卡片 | 预警区域管理详情 |
| S5 | [屏 5a](../../prototypes/fence-site-hierarchy-prototype.html#screen-5a) / [5b](../../prototypes/fence-site-hierarchy-prototype.html#screen-5b) | 向导第 3 步或详情「＋ 新增区域」 | 新增区域两步表单 |
| S6 | [屏 5c](../../prototypes/fence-site-hierarchy-prototype.html#screen-5c) | 详情区域行「编辑」 | 编辑区域（复用 S5 第二步） |
| S7 | [屏 6](../../prototypes/fence-site-hierarchy-prototype.html#screen-6) | 详情「编辑安全边界」/「配置安全边界」 | 安全边界多边形编辑 |
| S8 | [屏 7](../../prototypes/fence-site-hierarchy-prototype.html#screen-7) | 详情「预警区域相邻关系」 | 相邻关系管理 |
| O1 | 屏 4/5a 的参与卡 | 点区域徽标 | 参与方式快速切换弹层 |
| O2 | 多屏确认弹窗 | 各种降级/删除/停用 | 二次确认弹层 |
| O3 | 屏 5b/5c 的来源卡 | 点「选择轨迹文件」 | GPX 导入弹层 |
| O4 | 屏 5a | 编辑区域第一步「更改 ›」 | 更改所属预警区域弹层 |
| O5 | 屏 4 | 点「重命名」 | 重命名弹层 |
| O6 | 屏 4 | 点删除阻塞行 | 暂不能删除说明弹层 |
| O7 | 屏 7 | 点「＋ 新增相邻关系」 | 新增相邻关系弹层 |
| O8 | 全局 | 保存/切换/删除后 | Toast |

> 静态原型共 11 屏，可直接用上表深链定位；交互原型不新增页面，只增加 O1–O8 弹层/反馈。本规格后续用 S1–S8 + O1–O8 指代。

---

## 4. 导航、入口与权限

### 4.1 入口矩阵

| 目标 | 入口 | 条件 |
| --- | --- | --- |
| S2 管理列表 | S1 围栏列表标题右侧「管理 ›」 | `RolePermission.canEditFence(role)==true` |
| S3 新建向导 | S2 右上「＋ 新建」 | 同上 |
| S4 管理详情 | S2 点任一 Site 卡片 | 只读角色不可进入管理页，故天然无入口 |
| S5 新增区域 | S3 第 3 步「＋ 添加区域」；S4「＋ 新增区域」 | 同上 |
| S6 编辑区域 | S4 区域行「编辑」 | 同上 |
| S7 编辑/配置边界 | S4 边界卡「编辑安全边界」/「配置安全边界」 | 同上 |
| S8 相邻关系 | S4 设置「预警区域相邻关系」 | 同上 |
| O1 参与方式 | S4 区域行右侧徽标（点击） | 同上 |

- **AppBar 不放「管理」**：S1 的 AppBar 标题为牧场名（缺失时「牧场」），右侧保留现有 `FarmSwitcher`；管理入口只出现在围栏列表标题行，避免与牧场切换器冲突。
- 无编辑权限角色（worker 等）看不到「管理 ›」，也看不到任何 CRUD；S1 仍可只读查看。
- 前端沿用 `RolePermission.canEditFence`（当前仅 OWNER）；后端 `@PreAuthorize` 沿用 OWNER/B2B_ADMIN，P4 不扩大前端角色可见范围，除非另行裁决。

### 4.2 返回/取消

| 场景 | 行为 |
| --- | --- |
| S1 → S2 | push；S2 返回 S1 |
| S2 → S3/S4 | push；返回列表 |
| S3 步骤间 | 同页 `stepper` 状态切换，不压栈；`上一步` 逐级回退 |
| S3 取消 | 有名称/边界/区域时 O2「放弃新建预警区域？」；无内容直接返回 S2 |
| S3 完成 | 创建 Site，栈重置为「S2 → S4」，toast「已创建「{name}」」 |
| S4 → S5/S6/S7/S8 | push；保存/取消后返回 S4 |
| S5/S6 取消 | 直接丢弃草稿返回来源页（不做二次确认，与交互原型一致） |
| S7 取消 | 直接丢弃边界草稿返回 S4（与交互原型一致） |
| S5 保存 | 向导上下文：回到 S3 并把区域标记「已添加」；详情上下文：回到 S4，列表 +1 |
| S6 保存 | 未迁移：回原 Site S4；已迁移：回新 Site S4（区域已从原 Site 移除，出现在新 Site 列表） |
| S3 第 3 步新增区域 | 区域暂存于 `draft.zones`，随 Site 一起提交；Site 创建失败则区域不落库 |

### 4.3 旧入口处置（已确认）

- 牧场围栏 Tab 不再有「＋」新建、行内编辑/删除；`_AddFenceButton` 与 `_openFullEditor` 从监控页移除。
- 旧 `/fence/form` 与 `/fence`：用户裁决**本次全部移除，不保留重定向**；旧深链访问返回统一 404/错误页，属预期；发布说明提示旧链接失效。旧 l10n 本版本全部清理。
- 现有 `FenceFormPage` / `FencePage` 的几何能力抽成内部编辑器复用（见 §10），不再作为用户入口。


---

## 5. 页面与交互规格

### 5.1 S1 牧场页 · 围栏 Tab（只读监控）

**结构**

| 区域 | 内容 | 规格 |
| --- | --- | --- |
| AppBar | 标题 = 当前牧场名；右侧 = 现有 `FarmSwitcher` | 不放「管理」；标题缺失回退「牧场」 |
| 地图 | 全屏地图 + 底部面板 | 边界多边形：`#454F45` 2px 虚线（dash 6-4）、低透明填充；Zone 多边形：`#2F6B3B` 1.4–2px 实线、低透明填充；牲畜计数圆点 `#2F7D44` 白描边 |
| 底部面板 | 56% 高度（half）、圆角 22 顶部、阴影 elev | 可拖动展开（沿用现有 RanchPage 三档），Tab 内容只在展开后显示 |
| Tab | 概览 / 围栏 / 告警 | 本规格只定义「围栏」；概览/告警沿用现状 |
| 概览 tiles | 预警区域 N（含 M 个区域）/ 牲畜 N（2 无定位）/ 告警 N（待处理/无告警） | 数值来自 `overview`；原型 3/22/2 仅为示例 |
| 列表标题 | 竖线 +「预警区域」+「只读监控」+ 右侧「管理 ›」 | 管理按钮 `sec-action` 胶囊；仅 `canEditFence` 显示 |

**Site 分组卡片（只读）**

| 元素 | 文案/值 | 说明 |
| --- | --- | --- |
| 图标/名称 | `⌂` + Site 名称 + `启用`/`停用` | 停用用灰色 tag |
| 副标题 | `安全边界 · {area} ha` 或 `未配置安全边界` + `· 牲畜 N 头` | 面积多边形计算 |
| 边界行 | `安全边界 · 预警区域范围`；副：`{area} ha · D=50m · 正常` | 无边界时改为 `未配置安全边界 / 只运行区域三级`，背景 warning-soft |
| 区域标题 | `区域（N 个）` | |
| 区域行 | `◇` + 名称 + 副 `{area} · 区域告警开/只推进状态/退出评估` + 右侧参与徽标 | 徽标：`参与预警`(success) / `仅状态`(warning) / `不参与`(muted) |
| 空区域 | `暂无区域 / 仅安全边界聚合` | |
| 底部说明 | `未归属围栏：0 个 · 未分配预警区域牲畜：0 头` | 生产值来自 API |
| 空列表 | `还没有围栏预警区域。点「管理 ›」进入配置。` | 入口在列表标题行右侧，不在 AppBar；无权限时改为 `还没有围栏预警区域，请联系牧场主配置` |

**交互**：只读。除「管理 ›」外无任何创建/编辑/删除入口；点区域/边界不打开编辑。地图可缩放，Zone/Boundary 点击可高亮（沿用现有地图交互），不弹编辑。

---

### 5.2 S2 围栏预警区域管理 · 列表

**AppBar**：`‹` 返回 + 标题「围栏预警区域」+ 右侧「＋ 新建」。

**说明卡**（primary-soft）：
> 每个预警区域 = 1 条安全边界（预警区域范围）+ 0..N 个区域。先建预警区域，再配置安全边界和区域。

**Site 卡片**

| 元素 | 文案/值 |
| --- | --- |
| 名称 | Site 名称 + `启用`/`停用` pill |
| 副标题 | `安全边界 · {area} ha` 或 `未配置安全边界` |
| 右侧 | `›` |
| Meta pills | `区域 N`（有参与时 `区域 N · 参与 M`）、`牲畜 N`、`告警 N`（有告警时 warning）、`边界正常`/`未配置边界`、`有相邻关系`/`未配置相邻` |
| 点击整卡 | → S4 管理详情 |
| 空列表 | 大图标 + `还没有围栏预警区域` + `点右上「＋ 新建」开始` |

**底部说明**：
> 删除约束：预警区域需无区域、无牲畜归属才可删除；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。

**交互**：仅「＋ 新建」→ S3；卡片 → S4。列表本身不提供删除/停用快捷项。

---

### 5.3 S3 新建预警区域 · 三步向导

**AppBar**：`✕` + 标题「新建预警区域」+ 右侧「取消」。
**Stepper**：1 基本信息 → 2 安全边界 → 3 区域；已完成步骤显示 `✓`，当前步骤实心圆。

#### S3a 第 1 步：基本信息

| 字段 | 规格 |
| --- | --- |
| 名称 | 单行输入，必填，trim 后非空；placeholder `例如：主放牧区` |
| 备注（可选） | 单行输入，placeholder `例如：北侧草场，含饮水区`；本版仅占位，不落库、不出 key，提交时忽略 |
| 提示 | `一个预警区域只有一条安全边界。下一步可配置边界，也可以先跳过、稍后配置。` |
| 按钮 | `取消` / `下一步` |

校验：名称为空点「下一步」→ toast「请输入预警区域名称」并聚焦输入框，不进入下一步。

#### S3b 第 2 步：安全边界（可跳过）

| 元素 | 规格 |
| --- | --- |
| 几何来源 | 四选一：`设备轨迹` / `手机轨迹` / `手动绘制` / `导入 GPX`；选中态 primary 填充 |
| 边界预览 | 虚线多边形 + 顶点小圆点；标题 `边界预览（虚线 = 预警区域范围）` |
| 来源选择 | 点任一来源立即生成该来源的预置多边形（5–6 顶点），同时记录 `boundarySource`；`导入 GPX` 先弹 O3，导入成功后生成 |
| 成功提示 | `已生成安全边界预览（多边形，{n} 个顶点）。保存后仍可在管理详情里编辑。` |
| 未配置提示 | `尚未配置安全边界：创建后只运行区域三级，可稍后补配。`（warning） |
| 重叠提示 | `检测到与「相邻隔离区」安全边界重叠约 8%。保存不阻断，但重叠区域归属可能产生歧义。`（warning；生产需计算，见 §10） |
| 按钮 | `上一步` / `跳过` / `下一步` |
| `跳过` | 清空 `draft.boundary` 与 `boundarySource`，直接进入第 3 步 |
| `下一步` | 保留当前边界（可为空）进入第 3 步 |

> 边界可以是任意多边形，不再默认矩形；矩形只是四点多边形的特例。原型预置为 5–6 顶点不规则多边形。

#### S3c 第 3 步：区域（可选）

| 元素 | 规格 |
| --- | --- |
| 提示 | `区域可跳过，稍后在管理详情里新增。新增区域时必须完全位于安全边界内。` |
| 区域列表 | 名称 + `{area} · 区域告警开/只推进状态/退出评估` + 参与徽标 + `编辑` / `删除` |
| 空态 | `还没有区域，可跳过，创建后在管理详情里添加` |
| 添加 | `＋ 添加区域` → S5 第一步；区域暂存 `draft.zones` |
| 未配置边界提示 | `当前未配置安全边界，新增区域时不做包含校验，需要勾选确认。`（warning，当 `draft.boundary==null`） |
| 按钮 | `上一步` / `完成创建` |
| 完成 | 校验名称非空 → 创建 Site（含边界、区域、参与方式）→ 栈重置为 S2→S4，toast `已创建「{name}」` |
| 编辑暂存区域 | 点「编辑」→ S5/S6 草稿模式，保存回 S3c |
| 删除暂存区域 | O2「删除区域」，确认后从 `draft.zones` 移除 |

**取消**：有名称/边界/区域时 O2「放弃新建预警区域？」（正文：`已填写的内容和已添加的区域将不会保存。`）；无内容直接返回。

---

### 5.4 S4 预警区域管理详情

**AppBar**：`‹` 返回 + 标题 Site 名称 + 右侧「重命名」。
**面包屑**：`牧场 › {Site 名称}`。

#### 边界卡

| 行/按钮 | 文案 |
| --- | --- |
| 标题 | `安全边界`（副：`（本预警区域唯一，定义范围）`） |
| 状态 | `正常 · {area} ha`；未配置时 `未配置安全边界 · 只跑区域三级`（warning 色） |
| 预警带宽 D | `50 米` |
| 区域 | `N 个` |
| 参与方式 | `随预警区域启用` |
| 边界重叠 | `无`；有重叠时显示 `与其他安全边界重叠约 {percent}%`（warning） |
| 主按钮 | 有边界：`编辑安全边界`；无边界：`配置安全边界` |
| 次按钮 | 有边界且 `zones>0`：`移除边界并降级`；有边界且 `zones==0`：`删除边界`；无边界不显示 |

#### 区域区

- 标题行：`区域` + 右侧 `N 个 · 参与 M`；
- 行：`◇` + 名称 + 副 `{area} · 区域告警开/只推进状态/退出评估` + 参与徽标（可点击，→ O1）+ `编辑` + `删除`；
- 底部：`＋ 新增区域`（primary 整行按钮）；
- 空态：`还没有区域。区域可选，先加安全边界也可以。`；
- 说明：`区域参与方式：参与预警 = 状态 + 区域告警；仅状态 = 只推进状态；不参与 = 退出评估，几何保留。点区域右侧徽标可快速调整。`

#### 设置卡

| 行 | 文案 | 行为 |
| --- | --- | --- |
| 相邻关系 | 标题 `预警区域相邻关系`；副 `已配置相邻关系，跨入按预警区域转移` / `未配置相邻，跨入按异常` | → S8 |
| 停用/启用 | `停用预警区域` / `启用预警区域`；副 `停用后全部围栏退出评估，牲畜归属置空` / `启用后恢复围栏评估` | O2 确认 |
| 删除 | `删除预警区域`；副 `有 N 个区域、M 头牲畜，需先迁移或删除` / `无区域、无牲畜归属，可删除` | 阻塞时 → O6；可删时 O2 确认后删除 |

**底部说明**：
> 严格删除：无区域、无牲畜归属才能删预警区域；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。

**交互**：
- 「重命名」→ O5；保存后标题与列表立即更新。
- 区域徽标点击 → O1；区域行「编辑」→ S6；「删除」→ O2。
- 空区域且无牲畜时删除 Site：O2 确认后删除，栈回 S2，toast `预警区域已删除`。
- 有区域/牲畜时点删除：O6 说明弹层，不执行删除。


---

### 5.5 S5 新增区域 · 两步表单

**AppBar**：`✕` + 标题「新增区域」+ 右侧「下一步」/「保存」。
**Stepper**：1 基本信息 → 2 几何与校验。

#### S5a 第 1 步：基本信息

| 元素 | 规格 |
| --- | --- |
| 面包屑 | `牧场 › {Site} › 新增区域`；向导上下文 Site 显示 `{name}（新建中）` |
| 所属预警区域 | 只读输入：`{Site}` + 右侧 `入口已确定`；编辑模式显示 `更改 ›`（→ O4） |
| 说明 | `从向导第 3 步进入时区域随预警区域一起提交；管理详情进入时直接归属当前预警区域。` |
| 名称 | 必填，placeholder `例如：3号放牧区` |
| 预警参与方式 | 三张单选卡，见下表 |
| 默认说明 | `默认「仅状态」。要接收区域告警请选「参与预警」；安全边界随预警区域启用/停用，不单独设置参与方式。` |
| 几何说明 | `下一步选择几何来源并做包含校验：区域必须完全位于所属安全边界内，且不能与安全边界完全重合。` |
| 按钮 | `取消` / `下一步` |

**参与方式单选卡**

| 选项 | 标题 | 副文案 | 选中态 |
| --- | --- | --- | --- |
| alert | `参与预警` | `推进接近/离开状态，并生成区域告警` | primary 边框 + 浅绿底 + 实心圆点 |
| status | `仅状态（默认）` | `只推进状态，不生成区域告警` | 同上 |
| off | `不参与` | `退出告警评估，几何保留，可随时重新启用` | 同上 |

- 新建默认 `status`。
- 选择降级（alert→status、任意→off）时先弹 O2；确认后才更新选中态。
- 升级（status→alert、off→alert/status）直接生效，不弹确认。

校验：名称为空点「下一步」→ toast「请输入区域名称」并聚焦。

#### S5b 第 2 步：几何与包含校验

| 元素 | 规格 |
| --- | --- |
| 几何来源 | `设备轨迹` / `手机轨迹` / `手动绘制` / `导入 GPX` 四选一 |
| 来源卡（设备） | `设备 154 · 近 24h` / `128 个定位点 · 已抽稀` + tag `已选`/`已生成` + 按钮 `使用轨迹生成区域` / `重新生成区域` |
| 来源卡（手机） | `手机轨迹 · 近 7 天` / `86 个定位点 · 已抽稀` + 同上 |
| 来源卡（手动） | `手动绘制` / `点击地图加点，至少 3 个；可拖顶点微调` + `N 个顶点` + `撤销上一个点` / `清空` |
| 来源卡（GPX） | `导入 GPX / XLSX` / `支持 RTK 手簿 XLSX 与 GPX` + `已导入/未选择` + `选择轨迹文件` |
| 地图 | 虚线安全边界多边形 + 小顶点；区域多边形/折线；区域顶点 6.5r，越界红 `#C2564B`，范围内绿 `#2F6B3B` |
| 地图标题 | `边界预览（虚线 = 所属安全边界，不可超出）` |
| 图例 | `安全边界` / `区域` / `越界顶点` |
| 状态条 | 见 §7.2 |
| 小围栏提示 | 见 §7.8 |
| 按钮 | `上一步` / `保存区域`（不满足校验时 `disabled` + 0.42 透明度）；AppBar「保存」同样 0.42 且点击无操作 |

**来源行为**

- 设备/手机：选中时地图显示示例轨迹虚线；点「使用轨迹生成区域」后生成 4 顶点区域；可拖顶点。
- 手动：点击地图空白处加点；最多 12 个；可撤销/清空；≥3 才可保存。
- GPX：点「选择轨迹文件」→ O3；导入成功后生成 4 顶点区域并标记来源 `gpx`。
- 切换来源会清空当前区域顶点与裁剪预览；不自动保留旧几何。

**保存**

- 向导上下文：区域写入 `draft.zones`，返回 S3c，toast `区域已添加（随预警区域提交）`；
- 详情上下文：写入 Site.zones，返回 S4，toast `区域已添加`；
- 编辑：更新原区域，toast `区域已保存`。
- 名称为空：回到第一步并聚焦。

---

### 5.6 S6 编辑区域（复用 S5 第二步）

**AppBar**：`✕` + 标题「编辑区域」+ 右侧「保存」。

| 元素 | 规格 |
| --- | --- |
| Stepper | 1 基本信息（✓）→ 2 几何与校验（当前） |
| 基本信息摘要 | `基本信息` / `{名称} · {参与方式}` + `更改 ›`（回第一步） |
| 几何来源 | 同 S5b；已有区域默认来源按保存值 |
| 地图 | 同 S5b；已有顶点可拖动 |
| 越界状态 | 红顶点 + 状态条 `包含关系校验：N 个顶点超出...` + `更改区域`（非向导上下文）+ `裁剪预览` |
| 完全重合 | 红状态条 + `调整顶点` |
| 小围栏 | 同 §7.8 |
| 按钮 | `取消` / `保存区域`（disabled 规则同 S5b）；AppBar「保存」同样 0.42 且点击无操作 |

- 「更改区域」→ O4；选择新 Site 后按新边界重新校验。
- 编辑保存后返回 S4；告警影响按 §7.4/§7.5 由后端处理。

---

### 5.7 S7 安全边界编辑（多边形）

**AppBar**：`✕` + 标题「编辑安全边界」/「配置安全边界」+ 右侧「保存」。
**面包屑**：`牧场 › {Site} › 安全边界`。

| 元素 | 规格 |
| --- | --- |
| 说明 | `本边界定义「{Site}」的范围，一个预警区域仅一条安全边界。多边形边界可拖动任意顶点；保存后所有区域重新校验包含关系。` |
| 地图 | 边界多边形：`#4A7F9D` 2px 虚线、极低透明填充；顶点 6.5r 白底蓝描边，选中 8r 绿底；子区域多边形在范围内绿/将越界红 |
| 地图角标 | `安全边界 · 拖顶点调整`（左上固定） |
| 图例 | `正在编辑的边界` / `区域（范围内）` / `区域（将越界）` |
| 顶点工具 | `＋ 添加顶点`（最长边插入中点）、`－ 删除顶点`（选中或最后一个）、`重置为默认`（当前来源预置） |
| 顶点计数 | `当前 {n} 个顶点。添加会在最长边插入中点；至少保留 3 个顶点。` |
| 状态条 | 无区域：`当前没有区域，可自由调整安全边界；保存后范围立即生效。`；越界：`保存后：{inside} 个区域仍在范围内，{outside} 个区域将越界或与边界完全重合（{names}）。不允许保存，请先调整边界或区域。`；通过：`全部 {n} 个区域仍完全位于安全边界内，可保存。` |
| 受影响区域 | 列表：名称 + 面积 + `范围内`/`将越界`/`与边界重合` |
| 按钮 | `取消` / `保存并重校验`（有受影响区域时 disabled）；AppBar「保存」同样 0.42 且点击无操作 |

**顶点约束**

- 最少 3 个，最多 12 个；
- 删除不足 3 → toast `至少保留 3 个顶点`；添加超过 12 → toast `最多 12 个顶点`；
- 拖拽坐标限制在 0..360 / 0..240 画布内；
- 生产端需拒绝自相交/无效多边形（JTS），前端在保存失败时展示后端错误；原型不演示自相交拦截。

**保存**：`boundary.pts` 与 `source` 写入；返回 S4；toast `安全边界已保存并完成重校验`。
**重置**：`已重置为默认多边形`；仅重置草稿，不落库直到保存。

---

### 5.8 S8 预警区域相邻关系

**AppBar**：`‹` + 标题「预警区域相邻关系」+ 右侧「＋」。

| 元素 | 规格 |
| --- | --- |
| 说明 | `相邻 = 牲畜在 home 预警区域外进入该预警区域时记为「预警区域转移」（WARNING）；未配置相邻按「跨预警区域异常」（CRITICAL）。` |
| 关系卡 | A 名称 ↔ B 名称 + `解除` |
| 空态 | `还没有相邻关系。未配置相邻时，跨预警区域进入按 CRITICAL 异常处理。` |
| 新增 | `＋ 新增相邻关系` → O7 |
| 解除 | 直接移除并 toast `相邻关系已解除`（不弹确认，与交互原型一致） |

- 关系无向、不可自连、不可重复；
- 删除 Site 时同时移除包含它的 adjacency；列表中若引用已删除 Site 显示 `已删除`（正常不应出现）。

---

## 6. 弹层与反馈（O1–O8）

### O1 区域预警参与方式

- 底部弹层，标题 `区域预警参与方式`；
- 副：`「{Zone}」当前：{当前方式}。`
- 三张单选卡：`参与预警` / `仅状态` / `不参与`，文案同 S5a；
- 点选：
  - 同级/升级：立即应用，关闭弹层，toast `已切换为{方式}`；
  - 降级：替换为 O2 确认；确认后应用；取消则关闭，不改变。
- 底部 `取消`。

### O2 二次确认（统一底部弹层）

| 场景 | 标题 | 正文 | 确认按钮 |
| --- | --- | --- | --- |
| 区域降级→仅状态 | `切换为仅状态？` | `关闭区域告警后，未恢复的区域告警将自动恢复；状态仍会继续推进。` | `切换` |
| 区域降级→不参与 | `切换为不参与？` | `停用后该区域退出评估，未恢复的区域告警将自动恢复；几何与历史保留，可随时重新启用。` | `切换`（danger） |
| 删除区域（详情上下文） | `删除区域` | `删除「{name}」后，该区域未恢复的告警将自动恢复；此操作不可撤销。` | `删除`（danger） |
| 删除区域（向导草稿） | `删除区域` | `删除「{name}」后将从本次新建中移除，不影响已保存数据。` | `删除`（danger） |
| 停用 Site | `停用预警区域？` | `停用后该预警区域下全部围栏退出评估，牲畜归属置空；可随时重新启用。` | `停用`（danger） |
| 启用 Site | `启用预警区域？` | `启用后恢复围栏评估，从下一帧定位开始计算。` | `启用` |
| 删除 Site | `删除预警区域？` | `「{name}」无区域、无牲畜归属，删除后不可恢复。` | `删除`（danger） |
| 移除边界（有区域） | `移除安全边界并降级？` | `移除后「{name}」降级为无边界预警区域，{n} 个区域保留，只运行区域三级。` | `移除并降级`（danger） |
| 删除边界（无区域） | `删除安全边界？` | `删除后该预警区域只运行区域三级，可稍后重新配置。` | `删除`（danger） |
| 放弃新建 | `放弃新建预警区域？` | `已填写的内容和已添加的区域将不会保存。` | `放弃`（danger） |

- 取消按钮统一 `取消`；点击遮罩关闭。

### O3 导入 GPX 轨迹

- 标题 `导入 GPX 轨迹`；
- 说明 `支持 RTK 手簿轨迹检验线路 XLSX（A 列名称、H 列坐标）与外部工具导出的 GPX 轨迹（trkpt/rtept），坐标为 WGS-84。`；
- 示例文件行 `demo-pasture.gpx` / `24 个轨迹点 · 示例文件` / `已选择`；
- 按钮 `取消` / `导入`；
- 导入成功：区域来源→`gpx`，生成四点区域，toast `已导入示例轨迹`；边界向导导入则生成预置多边形边界并回 S3b。

### O4 更改所属预警区域

- 标题 `更改所属预警区域`；
- 说明 `迁移后会按新预警区域的安全边界重新做包含校验。`；
- 列出除当前 Site 外的 Site（名称 + 边界状态）；点击即迁移并关闭，toast `所属预警区域已更改，请重新校验`；保存后回新 Site 的 S4。
- 没有其他 Site → toast `没有其他预警区域可迁移`。

### O5 编辑预警区域（重命名）

- 标题 `编辑预警区域`；
- 说明 `修改名称不影响安全边界、区域与告警历史。`；
- 单行输入，初始为当前名称；空名 → toast `名称不能为空`；
- 按钮 `取消` / `保存`；保存后 toast `名称已保存`。

### O6 暂不能删除

- 标题 `暂不能删除`；
- 正文 `「{name}」有 {zones} 个区域、{livestock} 头牲畜归属。请先迁移或删除区域、转移牲畜；只想停用可返回详情操作。`；
- 按钮 `知道了`。

### O7 新增相邻关系

- 标题 `新增相邻关系`；
- 说明：`相邻只影响跨预警区域告警的严重度：相邻记 WARNING，未配置按 CRITICAL。`
- 两个下拉：`预警区域 A` / `预警区域 B`，默认取列表前两项；
- 校验：相同 → `不能选择同一个预警区域`；重复 → `该相邻关系已存在`；
- 按钮 `取消` / `保存相邻关系`；成功 toast `相邻关系已保存`。

### O8 Toast

- 位置：底部、左右 16、bottom 18；深色 `rgba(30,40,30,.92)`，白字 11px，圆角 10，2.2s 自动消失；
- 不阻断操作；同一时刻只保留最新一条。
- AppBar/底部按钮禁用时点击无操作，不弹 toast；`saveZone`/`saveBoundary` 内部的防御性提示不可达，不纳入 UI 验收。

**toast 清单（新增键见 §11.7）**

| 触发 | 文案 |
| --- | --- |
| 相邻弹层未选满 | `请选择两个预警区域` |
| 无边界点裁剪 | `未配置安全边界，无需裁剪` |
| 应用裁剪 | `已应用裁剪` |
| 顶点越界提示 | `拖动红色顶点回到安全边界内` |
| GPX 导入边界 | `已导入边界轨迹` |
| 边界无区域 | `当前没有区域` |
| 向导删除草稿区域 | `区域已从草稿移除` |
| 无其他可迁移 Site | `没有其他预警区域可迁移` |
| 裁剪无有效区域 | `裁剪后没有有效区域，请调整顶点` |

---

## 7. 规则与校验

### 7.1 命名

- Site 名称：必填，trim；ACTIVE Site 同一牧场内唯一（沿用现有 design §5.2）；重名由后端返回 `error.site.nameExists`，前端表单错误。
- Zone 名称：必填，trim；本版不强制同 Site 内唯一（原型未表达），若后端已有唯一约束则按后端错误展示。
- 备注：原型仅展示输入框，不参与校验；本版明确不落库、不出 key。

### 7.2 区域包含校验

| 条件 | 状态条 | 保存 |
| --- | --- | --- |
| 无边界 | `所属预警区域未配置安全边界，本次不做包含校验。` + 勾选 `我已知晓并继续` | 勾选后可保存 |
| 顶点 <3 | `至少需要 3 个顶点。选择轨迹来源后点「使用轨迹生成区域」，或用手动绘制点击地图。` | 禁用 |
| 完整几何包含且非重合 | `包含关系校验通过：区域完全位于「{Site}」安全边界内 · {area} ha。` | 可用 |
| 有顶点在边界外 | `包含关系校验：{n} 个顶点超出「{Site}」安全边界，保存已禁用。` + `裁剪预览`/`更改区域` | 禁用 |
| 顶点全在内但边穿过凹边界 | `区域边线穿过「{Site}」安全边界（凹口），保存已禁用。` + `调整顶点`/`裁剪预览` | 禁用 |
| 与边界完全重合 | `区域与安全边界完全重合，保存已禁用：区域离开预警会与预警区域聚合告警重复。请调整顶点或缩小区域。` + `调整顶点` | 禁用 |
| 裁剪预览中 | `裁剪预览：裁剪后区域完全位于「{Site}」安全边界内 · {area} ha。` + `应用裁剪`/`取消` | 应用后重新判定 |

- **生产判定口径（N4）**：必须用完整几何包含（JTS `contains`/`within` 或等价），不是“仅顶点在边界内”；凹边界下顶点全在内但边跨越凹口也必须判为越界。原型中的“顶点 + 边交叉”检查只是演示近似，不能作为生产实现依据。
- 点在多边形边上视为在内（0.75px 容差）。
- 重合判定：顶点数相同且与边界顶点一一对应（8px 容差，任意起点/顺序）；生产可用 JTS `equalsTopo`。
- **裁剪（N3/N4）**：生产必须用真实多边形求交（JTS `Intersection`），不得用“延长线/近似排序”替代；结果 <3 点或面积≈0 则 toast `裁剪后没有有效区域，请调整顶点`。原型的凸 S-H 仅用于交互演示；凹边界在原型中禁用裁剪预览并提示 `fenceZoneClipConcaveUnsupported`，生产用 JTS 实现。
- UI 状态与文案不因算法替换而变化。

### 7.3 边界编辑重校验

- 拖任意顶点、添加/删除顶点后立即重校验所有 Zone；前端保存禁用只是前置提示，后端 PUT 边界时也必须校验，子区域越界返回 400 `error.boundary.zonesOutside`。
- 任一 Zone 越界或与边界重合 → 保存禁用，受影响区域标红并列出；
- 保存成功后更新 Site.boundary，所有 Zone 几何不变，下一帧告警按新边界评估。

### 7.4 参与方式变更

- 降级必须二次确认；
- 后端在降级时对未恢复的区域告警执行 AUTO_RESOLVED：
  - →status：`resolved_type=ZONE_ALERT_OFF`；
  - →off：`resolved_type=ZONE_DISABLED`；
- 升级不回溯历史，不补发告警；
- Boundary 不提供参与方式入口；Site 停用/启用覆盖全部。

### 7.5 删除与停用

| 对象 | 约束 | 动作 |
| --- | --- | --- |
| Zone | 无子对象 | O2 确认 → 删除 → 未恢复告警 AUTO_RESOLVED（`ZONE_DELETED`） |
| Boundary | `zones==0` 才可直接删除 | O2 → 删除边界，Site 保留为无边界 |
| Boundary（有区域） | 不允许直接删 | `移除边界并降级` → O2 → boundary=null，Zone 保留 |
| Site（有区域或牲畜） | 不可删除 | 点击 → O6 说明，不执行 |
| Site（无区域无牲畜） | 可删除 | O2 → 删除 → 移除 adjacency → 回 S2 |
| Site 停用 | 可逆 | O2 → status=DISABLED；级联见 design §5.2；重新启用需重新分配牲畜 |

**事件 → resolved_type → 附带动作**

| 事件 | resolved_type | 附带动作 |
| --- | --- | --- |
| Zone 参与预警→仅状态 | `ZONE_ALERT_OFF` | 该 Zone 的 ACTIVE 区域告警 AUTO_RESOLVED；状态继续推进 |
| Zone 任意→不参与 | `ZONE_DISABLED` | 该 Zone 的 ACTIVE 区域告警 AUTO_RESOLVED；退出评估，几何保留 |
| 删除 Zone | `ZONE_DELETED` | 告警 AUTO_RESOLVED 后删除围栏；历史保留 |
| 删除/移除 Boundary | `FENCE_DISABLED` | Boundary 的 ACTIVE 告警 AUTO_RESOLVED；Zone 保留 |
| 停用 Site | `SITE_DISABLED` | 该 Site 下全部围栏 ACTIVE 告警 AUTO_RESOLVED；`livestock.site_id` 置空；adjacency 保留但忽略 |
| 围栏几何变更 | `GEOMETRY_CHANGED` | P2 既有；重算后不再成立的告警恢复 |
| 牲畜 home site 变更 | `SITE_CHANGED` | P2 设计定义；当前代码未写入；P4-T3 交付归属变更入口，T6 复用并写 `SITE_CHANGED` + 重基线 |

- 所有 `AUTO_RESOLVED` 必须写 `resolved_type`；不得留下 ACTIVE 行挂在已删除/停用的围栏上。
- 删除 Site 的 adjacency 是物理删除（FK 无级联）；停用 Site 的 adjacency 保留。

### 7.6 区域迁移（O4）

- 仅 Zone 可迁移；Boundary 不提供入口。
- `PUT /fences/{fenceId}/site` body `{siteId, expectedVersion}`；跨 farm/未知 Site 404。
- 目标 Site 无 Boundary 时允许迁移（Zone 进入无边界状态）；有 Boundary 时必须通过完整几何包含校验，否则 400 `error.zone.outsideBoundary`。
- 成功后从原 Site 移出、加入新 Site；触发该 Zone 告警重算（不再成立的 AUTO_RESOLVED，`GEOMETRY_CHANGED`）与信号 bump。
- 目标 Site 已停用/未知：404 `error.fence.siteNotFound`。
- Zone 与新边界完全重合：400 `error.zone.identicalBoundary`。
- 版本冲突 409 `error.fence.versionConflict`；前端提示刷新后重试。

### 7.7 相邻关系

- 无向、不可自连、不可重复；
- 未配置相邻的跨 Site 进入按 CRITICAL；
- 删除 Site 时同步清理；停用 Site 的 adjacency 保留但忽略，重新启用恢复。

### 7.8 小围栏

- 计算 `R = 2A/P`（A 为多边形面积，P 为周长，单位米）；
- 若 `D=50 >= R`，显示：
  > 该围栏较小（D ≥ R，R≈{r}m），无法计算「接近围栏」预警，仅保留「刚离开围栏」与「已经远离围栏」。
- 该提示只影响文案与可用 phase，不阻断保存。

### 7.9 边界重叠

- 原型为静态 warning（与「相邻隔离区」重叠约 8%）；生产必须由几何计算得出，文案模板：
  > 检测到与「{otherSite}」安全边界重叠约 {percent}%。保存不阻断，但重叠区域归属可能产生歧义。
- 无重叠不显示；多个重叠取最大或逐个列出（实现可选，但文案风格一致）。


---

## 8. 数据模型与 API 契约

### 8.1 数据模型

沿用 P1 已建表，无新增 Flyway 迁移（参与方式所需列已存在）：

| 实体/表 | 关键字段 | 说明 |
| --- | --- | --- |
| `sites` | `id, farm_id, name, status(ACTIVE/DISABLED), created_at, updated_at` | ACTIVE 名称唯一；停用可同名新建 |
| `fences` | `id, farm_id, site_id, name, vertices(jsonb), fence_type(sub/boundary), shape, status(ACTIVE/DISABLED), alert_on_exit, buffer_distance, version` | Boundary/Zone 共用；`status` 对应领域 `Fence.active`（ACTIVE=参与评估），`alert_on_exit`=是否发区域告警；唯一索引条件是 `fence_type='boundary' AND status='ACTIVE'` |
| `livestock` | `site_id` nullable | 删除/停用约束使用 |
| `site_adjacency` | `farm_id, site_a_id, site_b_id` | 无向、复合外键、同 farm |

**参与三态映射**

> `participatingZoneCount` 的定义：`status=ACTIVE` 且 `alert_on_exit=true` 的 Zone 数（不含仅状态）。S2 仅在 M>0 时显示“区域 N · 参与 M”；S4 恒显示“N 个 · 参与 M”。
>
> `zoneCount` 与围栏配额统计该 Site 下**全部未删除的 Zone 行**（含 `status=DISABLED` 的“不参与”区域）；配额统计全部未删除 fence 行（含停用 Site 的围栏）。只剩 OFF 区域的 Site 不可删除，删除请求应返回 409 `error.site.notEmpty`，不能撞 FK 500。

```
ALERTS      -> status=ACTIVE,   alert_on_exit=true   （领域 active=true）
STATUS_ONLY -> status=ACTIVE,   alert_on_exit=false  （领域 active=true）
OFF         -> status=DISABLED, alert_on_exit 保留原值（领域 active=false）
```

### 8.2 端点清单

所有端点均在 `/api/v1/farms/{farmId}` 下，farm 归属校验复用 `AppOwnershipGuard` 并新增 `requireSiteInFarm(siteId,farmId)`（P4-T1）。

| 方法 | 路径 | 用途 | 请求要点 | 响应 |
| --- | --- | --- | --- | --- |
| GET | `/sites` | 管理列表 | - | `SiteSummaryDto[]`（id/name/status/boundaryAreaHectares/zoneCount/participatingZoneCount/livestockCount/activeAlertCount/hasAdjacency） |
| POST | `/sites` | 新建 Site | `{name, boundary?:{vertices, source}, zones?:[{name, vertices, source, mode}]}` | `SiteDetailDto` |
| GET | `/sites/{siteId}` | 管理详情 | - | `SiteDetailDto`（含 boundary/zone 列表/adjacency） |
| PUT | `/sites/{siteId}` | 重命名 | `{name}` | `SiteDetailDto` |
| PUT | `/sites/{siteId}/status` | 停用/启用 | `{status: ACTIVE|DISABLED}` | `SiteDetailDto` |
| DELETE | `/sites/{siteId}` | 删除 Site | - | 200（统一 `ApiResponse` 信封，data=null）；有区域/牲畜 → 409；先删 boundary/adjacency |
| POST | `/fences` | 新建 Boundary/Zone | `{name, siteId, fenceType: boundary|sub, vertices, shape:"polygon", alertOnExit?}` | `FenceDto` |
| PUT | `/fences/{fenceId}` | 编辑几何/名称 | `{name, vertices, shape, expectedVersion}` | `FenceDto` |
| PUT | `/fences/{fenceId}/site` | 迁移 Zone 到另一 Site（O4） | `{siteId, expectedVersion}` | `FenceDto`；跨 farm 404；Zone 未完全落入新边界 400 `error.zone.outsideBoundary`；版本冲突 409 |
| PUT | `/fences/{fenceId}/participation` | 参与三态 | `{mode: ALERTS|STATUS_ONLY|OFF}` | `FenceDto` |
| DELETE | `/fences/{fenceId}` | 删除 Zone；Boundary 需先满足约束 | `deleteAlerts=false` 固定；三级农场拒绝 true | 200（统一 `ApiResponse` 信封，data=null）；Boundary 有 Zone → 409；告警按 §7.5 恢复 |
| POST | `/fences/{fenceId}/remove-boundary` | 移除边界并降级 | - | `SiteDetailDto`；有 Zone 时允许 |
| GET | `/sites/{siteId}/adjacency` | 相邻列表 | - | `SiteSummaryDto[]` |
| POST | `/sites/{siteId}/adjacency` | 新增相邻 | `{otherSiteId}` | 204/200 |
| DELETE | `/sites/{siteId}/adjacency/{otherSiteId}` | 解除 | - | 200（统一 `ApiResponse` 信封，data=null） |
| PUT | `/livestock/site` | 批量分配/转移牲畜归属 | `{livestockIds:[...], siteId}`；最多 200 条 | 全成功 200（统一 `ApiResponse` 信封，data=null）；任一条不在 farm/不存在 404；部分失败整体回滚 |

> `POST /sites` 的嵌套 `boundary/zones` 是向导的原子创建；若后端不采纳嵌套，前端可拆成 1+N 次调用，但必须保证失败回滚/提示，且用户看到的结果与原型一致。推荐后端提供原子创建。
>
> **配额**：一次 `POST /sites` 按 `1（boundary，若有）+ N（zones）` 计入 `fence_management`；预检剩余额度不足时整体 409 `error.site.quotaExceeded`，不得部分创建。`POST /fences` 单条创建同样先预检。管理列表显示 `已用 X/Y`。

### 8.3 DTO 要点

```text
SiteSummaryDto {
  id, name, status,
  boundaryAreaHectares?: number,
  zoneCount, participatingZoneCount,
  livestockCount, activeAlertCount,
  hasAdjacency
}

SiteDetailDto {
  id, name, status,
  boundary?: {fenceId, vertices, source, areaHectares},
  zones: [{
    fenceId, name, vertices, source,
    mode: ALERTS|STATUS_ONLY|OFF,
    areaHectares, alertOnExit, active
  }],
  livestockCount,
  adjacency: [SiteSummaryDto]
}

FenceDto 增补：mode（由 active/alertOnExit 推导）
```

### 8.4 校验与错误

| 场景 | HTTP | 错误码/文案 key |
| --- | --- | --- |
| Site 名称空/重复 | 400/409 | `error.site.nameRequired` / `error.site.nameExists` |
| Site 有区域/牲畜删除 | 409 | `error.site.notEmpty` |
| Boundary 有 Zone 直接删 | 409 | `error.boundary.hasZones` |
| Boundary 重复（同 Site） | 409 | `error.fence.boundaryExists` |
| Boundary 顶点 <3 | 400 | `error.fenceTooFewVertices`（现有） |
| 自相交/无效多边形 | 400 | `error.fence.invalidGeometry` |
| Zone 顶点越界 | 400 | `error.zone.outsideBoundary`（服务端固定文案，不含顶点数/Site 名；前端可再拼详情） |
| Zone 与边界重合 | 400 | `error.zone.identicalBoundary` |
| 跨 farm site/fence | 403/404 | 统一 404 防止枚举 |
| 迁移目标 Site 已停用/未知 | 404 | `error.fence.siteNotFound` |
| 迁移后 Zone 与新边界重合 | 400 | `error.zone.identicalBoundary` |
| 迁移/更新版本冲突 | 409 | `error.fence.versionConflict` |
| 删除仍有引用 | 409 | `error.fence.deleteBlocked`（现有，改文案） |
| 配额不足 | 409 | `error.site.quotaExceeded` |
| 边界缩小导致子区域越界 | 400 | `error.boundary.zonesOutside` |
| PUT 带 siteId/alertOnExit | 400 | `error.fence.invalidField` |
| 参与方式非法 | 400 | `error.fence.invalidParticipation` |
| Boundary 设置参与方式 | 400 | `error.boundary.participationNotAllowed` |
| 相邻自连/重复 | 400/409 | `error.adjacency.self` / `error.adjacency.exists` |

错误响应使用现有 `ApiResponse` / `ApiException` 结构；前端展示 `Accept-Language` 对应文案，不允许裸露 `e.toString()`。

> 无安全边界是合法状态；「我已知晓并继续」只是客户端防误操作，请求体不携带确认字段，服务端不校验，因此不设 `error.zone.boundaryMissing`。

### 8.5 鉴权矩阵

| 操作 | OWNER | B2B_ADMIN | WORKER | 其他 |
| --- | --- | --- | --- | --- |
| 查看监控/详情 | ✓ | ✓ | ✓ | 按现有 ranch 权限 |
| 管理列表/创建/编辑/删除 | ✓ | ✓（后端现有注解允许） | ✗ | ✗ |
| 前端「管理 ›」 | ✓ | 当前 `canEditFence` 仅 OWNER，故不显示 | ✗ | ✗ |

- P4 不扩大前端角色可见范围；如要允许 B2B_ADMIN，需单独裁决并同步 `RolePermission`。
- **现有安全债（P4 必修）**：`PUT /fences/{fenceId}` 目前没有 `@PreAuthorize`（POST/DELETE 有 OWNER/B2B_ADMIN）。P4 必须给该端点补角色注解，并保证所有新增写端点（Site、Participation、Adjacency）都带 OWNER/B2B_ADMIN；WORKER 直连 API 必须 403。
- 配额：Boundary 与 Zone 都计入 `fence_management` 配额，统计全部未删除 fence 行（含 OFF 区域、停用 Site 的围栏）；管理列表说明卡下方显示 `已用 X/Y`。配额不足时创建入口禁用并显示 `fenceSiteQuotaExceeded`；服务端返回 409 `error.site.quotaExceeded`。

### 8.6 后端缺口与新建清单（必须在 P4 补齐）

**可复用（已存在）**

- `Site` 实体、`SiteRepository`（save/findById/findByFarmId/findByFarmIdAndStatus/findByFarmIdAndNameAndStatus/deleteById/countByFarmId）、`SiteJpaEntity`/`JpaSiteRepositoryImpl`。
- `SiteAdjacencyJpaEntity`、`SiteAdjacencyRepository`（当前只有 `findAdjacentSiteIds` 读方法）、`SpringDataSiteAdjacencyRepository`。
- `AppOwnershipGuard`（fence/livestock/alert），但不含 Site。
- `FenceApplicationService`（创建/更新/删除/强制更新）、`FenceAlertInvalidationService`、`FenceAlertLifecycleService`。
- `FenceStateMachine` 已支持 `alertOnExit` 门控，`ThreeLevelFenceAlertEngine` 已按 `Fence::isActive` 过滤。

**必须新建/扩展**

| 类型 | 类/方法 | 职责 | 备注 |
| --- | --- | --- | --- |
| 扩展 | `AppOwnershipGuard.requireSiteInFarm(siteId, farmId)` | 注入 `SiteRepository`；跨 farm/未知 id 统一 404 | 供 Site/Adjacency/参与端点复用 |
| 新建 | `CreateSiteCommand` record | `farmId,name,notes?,boundary?,zones?` | notes 不落库；zones 含 name/vertices/source/mode |
| 新建 | `SiteApplicationService` | `createSite`, `listSites`, `getSite`, `renameSite`, `updateStatus`, `deleteSite` | `createSite` 事务内校验 quota（1+N）、boundary 唯一、zone 包含；`deleteSite` 校验 zones/livestock、先删 boundary/adjacency 再删 site |
| 新建 | `SiteController` | `GET/POST /sites`, `GET/PUT/DELETE /sites/{id}`, `PUT /sites/{id}/status`, adjacency 子资源 | 全部 `@PreAuthorize("hasAnyRole('OWNER','B2B_ADMIN')")`；用 `requireSiteInFarm`；remove-boundary 在 `FenceController`（`POST /fences/{fenceId}/remove-boundary`，返回 `SiteDetailDto`） |
| 扩展 | `SiteAdjacencyRepository` + `JpaSiteAdjacencyRepositoryImpl` | `save(farmId,a,b)`（内部保证 a<b）、`delete(farmId,a,b)`、`findPairs(farmId)`、`deleteBySiteId(siteId)` | 无向、同 farm、幂等；删 Site 先清 |
| 新建 | `FenceParticipationService` | `changeMode(farmId,fenceId,ParticipationMode)` | 校验 fence 属于 farm；Boundary 拒绝；写 status/alert_on_exit；降级时 `resolveAll(fenceId, ZONE_ALERT_OFF/ZONE_DISABLED)` |
| 扩展 | `FenceApplicationService` | `createBoundary`, `createZone`, `updateGeometry`, `updateSite`, `deleteZone`, `deleteBoundary`, `removeBoundary` | 复用现有 `createFence/updateFence/deleteFence`；Boundary 拒绝 alertOnExit；Zone 校验包含；`updateSite` 校验 Zone 完全落入新边界、更新 site_id、触发几何失效/重基线 |
| 扩展 | `LivestockRepository` 或 `LivestockSiteService` | `findByFarmIdAndSiteId`, `countByFarmIdAndSiteId`, `clearSiteId(siteId)`；批量分配 `PUT /livestock/site`（最多 200，全有或全无） | Site 删除约束 / 停用置空；批量分配 P4-T6 |
| 修改 | `FenceController.updateFence` | 补 `@PreAuthorize("hasAnyRole('OWNER','B2B_ADMIN')")` | 现有安全债；见 §8.5 |
| 修改 | `UpdateFenceCommand` / `FenceController` | 接收 `shape` 白名单；`siteId`/`alertOnExit` 出现在 PUT body 时返回 400 `error.fence.invalidField`；旧 `status` 字段忽略以兼容旧客户端 | 迁移走 `PUT /fences/{id}/site`，参与走 participation |

**删除/恢复语义（对齐现有代码）**

- 现有 `FenceApplicationService.deleteFence(id, deleteAlerts)`：`deleteAlerts=true` 物理删除围栏 + 告警 + 已读状态；`false` 对三级农场先 `resolveAll(id,"FENCE_DISABLED")` 再清 `alert.fence_id`，最后删围栏。
- P4 UI 一律调用 `deleteAlerts=false`；三级农场对 `deleteAlerts=true` 返回 400，避免历史丢失。
- Zone 删除：`deleteFence(zoneId,false)`，但 `resolved_type` 改为 `ZONE_DELETED`（需给 `deleteFence` 增加重载或内部参数）。
- Boundary 删除（`zones==0`）：`deleteFence(boundaryId,false)`，`resolved_type=FENCE_DISABLED`。
- 移除边界（`zones>0`）：同样 `deleteFence(boundaryId,false)`；不删 Zone，不删 Site。
- 删除 Site：校验 `zoneCount==0 && livestockCount==0`；先删 Boundary（如有）与 `site_adjacency`（FK 无级联），再删 Site；任一步失败整体回滚。
- `resolved_type` 列为无 CHECK 的 VARCHAR(20)，新增 `ZONE_ALERT_OFF`/`ZONE_DISABLED`/`ZONE_DELETED`/`SITE_DISABLED` 不需要迁移。
- **几何合法性校验（N6）**：创建/更新围栏时，顶点少于 3 用 `error.fenceTooFewVertices`；自相交或面积 0 用 `error.fence.invalidGeometry`（JTS `isValid` 或等价）。Boundary/Zone 都走同一校验入口。现有创建/更新路径没有该校验，P4 必须补；T2b/T5 落地。
- **区域迁移（O4）**：只允许 Zone；必须同 farm；服务端按目标 Site 的 boundary 做完整几何包含校验；成功后更新 `site_id`，按新边界重新评估该 Zone 的告警（不再成立的 ACTIVE 告警 AUTO_RESOLVED，`resolved_type=GEOMETRY_CHANGED`），并 bump 信号；失败整单回滚。
---

## 9. 旧「新建围栏 / 编辑围栏」处置

### 9.1 入口

- 删除 S1 的 `_AddFenceButton` 与行内编辑/删除入口；`RanchFenceTab` 只读。
- 所有创建/编辑从 S2/S4 进入。
- 旧 `FenceFormPage` / `FencePage` 不再作为用户可直达页面。

### 9.2 代码复用

抽取/保留以下能力到内部几何编辑器（名称可实现时定）：

| 能力 | 现状 | 复用方式 |
| --- | --- | --- |
| 地图绘制 + 矩形/圆形/多边形模板 | `FenceFormPage` | Boundary/Zone 几何步骤复用；Boundary 默认多边形 |
| 设备轨迹/手机轨迹/GPX/XLSX/手动坐标 | `FenceFormPage` | 来源选择卡复用 |
| 顶点拖拽/增删/整体平移 | `FencePage` | 几何步骤复用 |
| 版本冲突/未保存确认/配额预检/权限 | 两页 | 新表单保留同等保护 |
| 「启用告警/启用状态」开关 | `FenceFormPage` | **不复用**：改为参与三态；旧开关是死路径 |
| 独立「围栏类型」下拉 | `FenceFormPage` | **不复用**：类型由入口决定（Boundary/Zone） |
| 无 Site 上下文创建 | `FenceFormPage` | **不复用**：新流程必须带 siteId |

### 9.3 路由兼容

| 旧路由 | 新行为 | 保留期 |
| --- | --- | --- |
| `/fence/form`（无参数） | 本次移除；旧深链失效 | 本版本 |
| `/fence/form?fenceId=X` | 本次移除；旧深链失效 | 本版本 |
| `/fence`（startEditing 会话） | 本次移除；旧深链失效 | 本版本 |
| 旧 l10n key（含旧 `/fence/form` 深链相关 key） | **本次全部清理**（用户 2026-12-10 裁决）；旧深链随之失效 | 本版本 |

### 9.4 数据兼容

- P1 `V20261207100200` 已把旧 fence 分配到 Site：`boundary` → 自己的 Site，`sub` → fallback/包含 Site；无需新增迁移。
- `POST/PUT /fences` 保留内部兼容；旧客户端不带 `siteId` 时后端仍走 `resolveSite` fallback（现有行为），但新前端必须显式传。
- 旧 `alarmEnabled` 前端字段无后端来源，停止使用；统一用 `mode`。


---

## 10. 设计令牌与组件规格

### 10.1 颜色（与 `AppColors` 完全同源）

| 原型变量 | 值 | Flutter token | 用途 |
| --- | --- | --- | --- |
| `--primary` | `#2F6B3B` | `AppColors.primary` | 主按钮、选中态、区域描边 |
| `--primary-dark` | `#244F2D` | `AppColors.primaryDark` | 标题、边界行文字 |
| `--primary-soft` | `#E3F0E4` | `AppColors.primarySoft` | 选中底、说明卡 |
| `--surface` | `#F8F6F0` | `AppColors.surface` | 页面底 |
| `--surface-alt` | `#FFFFFF` | `AppColors.surfaceAlt` | 卡片 |
| `--surface-muted` | `#F2F0EA` | `AppColors.surfaceMuted` | 次级底、空态 |
| `--border` | `#D7D2C6` | `AppColors.border` | 描边、分隔 |
| `--text-primary` | `#263126` | `AppColors.textPrimary` | 主文字 |
| `--text-secondary` | `#617061` | `AppColors.textSecondary` | 副文字 |
| `--success` / `--success-strong` / `--success-soft` | `#4C9A5F` / `#2F7D44` / `#E4F3E8` | `AppColors.success/successStrong/successSoft` | 参与预警、通过状态 |
| `--warning` / `--warning-strong` / `--warning-soft` | `#D28A2D` / `#B36A16` / `#FFF2DE` | `AppColors.warning/warningStrong/warningSoft` | 仅状态、无边界、小围栏 |
| `--danger` / `--danger-strong` / `--danger-soft` | `#C2564B` / `#B3352C` / `#FBE8E6` | `AppColors.danger/dangerStrong/dangerSoft` | 越界、删除、重合 |
| `--info` / `--info-strong` / `--info-soft` | `#4A7F9D` / `#315F79` / `#E7F1F6` | `AppColors.info/infoStrong/infoSoft` | 边界虚线、选中顶点 |
| `--map-green` | `#DCE8D5` | `AppColors.mapGreen` | 地图底 |
| `--fence-approach` | `#454F45` | `AppColors.fenceApproach` | 监控页边界虚线 |

### 10.2 间距/圆角/阴影

- 间距：`AppSpacing.xs=4 / sm=8 / md=12 / lg=16 / xl=24 / xxl=32`。
- 圆角：`AppRadius.sm=8 / md=12 / lg=16 / pill=999`。
- 阴影：`AppShadows.card`（0 1px 3px 6% + 0 1px 2px 4%）、`AppShadows.elev`（0 4px 16px 12%）。
- 手机画布：390×844（原型）；实际按设备宽度自适应，上下留白按 SafeArea。

### 10.3 字体

| 用途 | 字号/字重 |
| --- | --- |
| AppBar 标题 | 17px / 800 |
| 页面/卡标题 | 13px / 800 |
| 卡片正文 | 12px / 700–800 |
| 次级说明 | 10–11px / 500–700 |
| 微型标签/图例 | 8–9px / 800 |
| 大数字（tiles） | 18px / 800 |
| 按钮 | 12px / 700 |
| Toast | 11px / 400–500 |

> 字号为原型逻辑像素；实现优先复用 `AppTypography`，缺失时在 feature 内定义局部 TextTheme，不允许散落硬编码颜色。

### 10.4 组件规格

| 组件 | 规格 |
| --- | --- |
| 页面 AppBar | 高 48；返回 40×44 热区；右侧 action 13px/800 primary |
| 底部面板（S1） | 高 56%；顶部圆角 22；handle 36×4；阴影 elev |
| Tabs | 3 等分；高 34；选中 primary 填充/白字；未选中 surfaceAlt/border |
| Tiles | 3 等分；内边距 8/9；圆角 10；主 tile 用 hero 渐变 `#1C3F25→#2F6B3B` |
| Site block | 白卡；圆角 12；边界 1；阴影 card；边界行 primary-soft |
| 区域行 | 高约 38；图标 22；名称 11/800；副 9；分隔 1 |
| Pill/标签 | 圆角 999；8–9px/800；success/warning/danger/muted 四态 |
| Sec head | 3×12 竖线 + 标题 13/800 + 右侧 10px 说明 + 可选胶囊按钮 |
| Stepper | 3 步；圆点 22；连线 2px；完成 ✓ |
| 单选卡 | 圆角 12；边框 1；选中 primary 边框 + primary-soft 底；圆点 16 |
| 输入 | 高 42；圆角 8；边框 1；12px |
| 主/次按钮 | 最小高 44；圆角 8；主 primary/白字；危险 danger-soft/danger-strong |
| 状态条 | 圆角 8；内边距 8；10px；success/danger/muted 三态 |
| 地图画布（表单） | 高 230；圆角 12；边框 1；`touch-action:none` 支持拖拽 |
| 底部弹层 | 顶部圆角 20；最大高 78%；遮罩 45% 黑；从底部滑入 |
| Toast | 左右 16；bottom 18；深色 92%；圆角 10；2.2s |
| 空态 | 居中；大图标 30px；11px 说明 |

### 10.5 地图图层

| 图层 | 样式 |
| --- | --- |
| 监控页边界 | `#454F45` 1.6–2px 虚线（dash 5-3 或 6-4），填充 `rgba(47,107,59,.06)` |
| 监控页 Zone | `#2F6B3B` 1.4px 实线，填充 `rgba(47,107,59,.14)` |
| 编辑中边界 | `#4A7F9D` 2px 虚线 6-4，填充 `rgba(47,107,59,.04~.08)` |
| 边界顶点 | r=6.5 白底、info 3px 描边；选中 r=8 primary 底/描边 |
| 区域（范围内） | `#2F6B3B` 2px，填充 `rgba(47,107,59,.16)` |
| 区域（越界） | `#C2564B`，填充 `rgba(194,86,75,.16)`；越界顶点红 |
| 裁剪预览 | `#2F7D44` 2.5px 虚线 5-3，填充 `rgba(76,154,95,.28)` |
| 轨迹示例 | 设备 `AppColors.info (#4A7F9D)`、手机 `AppColors.accent (#8BA95A)` 2px 虚线 3-3 + 2.4r 点 |
| 牲畜计数 | `#2F7D44` 圆 r=9，白描边 1.5，白字 8/800 |

### 10.6 无权限/禁用态

- 无 `canEditFence`：隐藏「管理 ›」、所有创建/编辑/删除按钮；S1 只读；S2–S8 不可达。
- 保存禁用：按钮 `disabled` + 0.42 透明度；不隐藏，必须让用户看到原因状态条。
- 删除阻塞：设置行保留可点击，透明度 0.5，点击 O6 说明；不允许静默禁用。


---

## 11. i18n 文案清单（新增 key）

> 规则：`zh` 必须与两套原型逐字一致；`en` 为提案，实现时同步 `app_en.arb`。未列出的通用词复用 `common.*`。后端错误文案同步 `messages_zh/en.properties`，key 与 §8.4 对齐。
>
> **术语清理**：完整清单见 §11.0（10 个 key，含 3 个 error 与 7 个告警文案/rebased 变体）。P4 必须中英 properties 同步改为「围栏预警区域/安全边界」，不得在用户可见文案中保留「场区/安全区域」。

### 11.0 术语清理（P4 必须改，中英 properties 同步）

| key | 现 zh（含禁用词） | P4 zh | en（目标） |
| --- | --- | --- | --- |
| `alert.fence.siteTransfer` | 牲畜 [{0}] 离开围栏 [{1}] 进入相邻场区，位置: ({2}, {3}) | 牲畜 [{0}] 离开围栏 [{1}] 进入相邻围栏预警区域，位置: ({2}, {3}) | Livestock [{0}] left fence [{1}] and entered an adjacent alert area at ({2}, {3}) |
| `alert.fence.crossSite` | 牲畜 [{0}] 离开围栏 [{1}] 进入非相邻场区，位置: ({2}, {3}) | 牲畜 [{0}] 离开围栏 [{1}] 进入非相邻围栏预警区域，位置: ({2}, {3}) | Livestock [{0}] left fence [{1}] and entered a non-adjacent alert area at ({2}, {3}) |
| `alert.fence.unassignedOutside` | 牲畜 [{0}] 在围栏 [{1}] 外活动（未分配场区），位置: ({2}, {3}) | 牲畜 [{0}] 在围栏 [{1}] 外活动（未分配围栏预警区域），位置: ({2}, {3}) | Livestock [{0}] is outside fence [{1}] (unassigned alert area) at ({2}, {3}) |
| `alert.fence.siteTransfer.rebased` | 牲畜 [{0}] 重基线后处于相邻场区，位置: ({2}, {3}) | 牲畜 [{0}] 重基线后处于相邻围栏预警区域，位置: ({2}, {3}) | After rebaseline, livestock [{0}] is in an adjacent alert area at ({2}, {3}) |
| `alert.fence.crossSite.rebased` | 牲畜 [{0}] 重基线后处于非相邻场区，位置: ({2}, {3}) | 牲畜 [{0}] 重基线后处于非相邻围栏预警区域，位置: ({2}, {3}) | After rebaseline, livestock [{0}] is in a non-adjacent alert area at ({2}, {3}) |
| `alert.fence.unassignedOutside.rebased` | 牲畜 [{0}] 重基线后位于围栏 [{1}] 外（未分配场区），位置: ({2}, {3}) | 牲畜 [{0}] 重基线后位于围栏 [{1}] 外（未分配围栏预警区域），位置: ({2}, {3}) | After rebaseline, livestock [{0}] is outside fence [{1}] (unassigned alert area) at ({2}, {3}) |
| `error.fence.siteNotFound` | 指定的场区不存在或已停用 | 指定的围栏预警区域不存在或已停用 | The alert area does not exist or is disabled |
| `error.fence.siteRequired` | 牧场未配置场区，无法创建围栏 | 牧场未配置围栏预警区域，无法创建围栏 | The farm has no alert area, so the fence cannot be created |
| `error.fence.boundaryExists` | 该场区已存在安全边界围栏 | 该围栏预警区域已存在安全边界围栏 | This alert area already has a safety boundary |
| `alert.livestock.returnHome.v2` | 未归提醒: {0} 距场区约{1}米 | 未归提醒: {0} 距围栏预警区域约{1}米 | Return-home reminder: {0} is about {1} m from the alert area |
| 代码硬编码（非 properties） | `FenceApplicationService.java:173` 新建站点名 `默认场区` | `默认围栏预警区域`；存量站点名不改，UI 显示原名 | Default alert area (new sites only; existing names unchanged) |

> 以上 10 个 properties 键为评审确认的完整清单（`messages_zh.properties:109/110/112/115/116/118/121/122/123/283`）；`messages_en.properties` 同步改为 area/safety-boundary 术语（英文目标：`adjacent alert area`、`non-adjacent alert area`、`unassigned alert area`、`alert area`）。第 11 行为 `FenceApplicationService.java:173` 的硬编码默认站点名，必须改为「默认围栏预警区域」；存量站点名保持原名，不做批量改名。告警详情直接渲染这些键，漏改会在 P4 上线后暴露禁用词。

### 11.1 Site / 导航 / 监控

| ARB key | zh | en |
| --- | --- | --- |
| `fenceSiteTitle` | 围栏预警区域 | Fence alert areas |
| `fenceSiteManage` | 管理 › | Manage › |
| `fenceSiteAdd` | ＋ 新建 | + New |
| `fenceSiteIntro` | 每个预警区域 = 1 条安全边界（预警区域范围）+ 0..N 个区域。先建预警区域，再配置安全边界和区域。 | Each area = one safety boundary + 0..N zones. Create the area first, then its boundary and zones. |
| `fenceSiteReadOnly` | 只读监控 | Read-only monitoring |
| `fenceSiteEmptyTitle` | 还没有围栏预警区域 | No fence alert areas yet |
| `fenceSiteEmptyBody` | 点右上「＋ 新建」开始 | Tap "+ New" in the top right to start |
| `fenceSiteEmptyForbidden` | 还没有围栏预警区域，请联系牧场主配置 | No fence alert areas yet. Contact the farm owner. |
| `fenceSiteDeleteRule` | 删除约束：预警区域需无区域、无牲畜归属才可删除；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。 | Delete rule: an area needs zero zones and zero livestock. A boundary with zones cannot be deleted; remove it to downgrade to a boundary-less area. |
| `fenceSiteRename` | 重命名 | Rename |
| `fenceSiteName` | 名称 | Name |
| `fenceSiteNameHint` | 例如：主放牧区 | e.g. Main pasture |
| `fenceSiteNotes` | 备注（可选） | Notes (optional) |
| `fenceSiteNotesHint` | 例如：北侧草场，含饮水区 | e.g. North pasture, includes water zone |
| `fenceSiteActive` | 启用 | Active |
| `fenceSiteStatusDisabled` | 停用 | Disabled |
| `fenceSiteBoundary` | 安全边界 | Safety boundary |
| `fenceSiteBoundaryScope` | 安全边界 · 预警区域范围 | Safety boundary · site extent |
| `fenceSiteNoBoundary` | 未配置安全边界 | No safety boundary |
| `fenceSiteZoneCount` | 区域（{n} 个） | Zones ({n}) |
| `fenceSiteZoneSummary` | {n} 个 · 参与 {m} | {n} zones · {m} alerting |
| `fenceSiteUnassigned` | 未归属围栏：{n} 个 · 未分配预警区域牲畜：{m} 头 | Unassigned fences: {n} · Unassigned livestock: {m} |
| `fenceSiteNoZones` | 暂无区域 | No zones |
| `fenceSiteNoZonesSub` | 仅安全边界聚合 | Boundary aggregation only |
| `fenceSiteBoundaryParticipation` | 参与方式 | Participation |
| `fenceSiteBoundaryParticipationValue` | 随预警区域启用 | Follows the area status |
| `fenceSiteDisableSub` | 停用后全部围栏退出评估，牲畜归属置空 | Disabling removes all fences from evaluation and clears livestock assignment |
| `fenceSiteEnableSub` | 启用后恢复围栏评估 | Enabling restores fence evaluation |
| `fenceSiteAdjacencySub` | 已配置相邻关系，跨入按预警区域转移 | Adjacency configured; entries are SITE_TRANSFER |
| `fenceSiteAdjacencySubNone` | 未配置相邻，跨入按异常 | No adjacency; entries are cross-site anomalies |
| `fenceSiteBoundaryOverlap` | 边界重叠 | Boundary overlap |
| `fenceSiteBoundaryOverlapNone` | 无 | None |
| `fenceSiteDeleteBlocked` | 有 {zones} 个区域、{livestock} 头牲畜，需先迁移或删除 | Has {zones} zones and {livestock} livestock; migrate or delete first |
| `fenceSiteDeleteAvailable` | 无区域、无牲畜归属，可删除 | No zones or livestock; safe to delete |
| `fenceSiteZoneEmpty` | 还没有区域。区域可选，先加安全边界也可以。 | No zones yet. Zones are optional; you can add a boundary first. |
| `fenceSiteParticipationNote` | 区域参与方式：参与预警 = 状态 + 区域告警；仅状态 = 只推进状态；不参与 = 退出评估，几何保留。点区域右侧徽标可快速调整。 | Zone participation: Alerting = state + zone alerts; Status only = state only; Off = removed from evaluation with geometry kept. Tap the badge to change. |
| `fenceSiteDeleteNote` | 严格删除：无区域、无牲畜归属才能删预警区域；安全边界有区域时不可删，只能“移除边界降级为无边界预警区域”。 | Strict delete: the area needs zero zones and zero livestock; a boundary with zones can only be downgraded. |

### 11.2 向导

| ARB key | zh | en |
| --- | --- | --- |
| `fenceWizardTitle` | 新建预警区域 | New fence alert area |
| `fenceWizardStepBasic` | 基本信息 | Basics |
| `fenceWizardStepBoundary` | 安全边界 | Safety boundary |
| `fenceWizardStepZones` | 区域 | Zones |
| `fenceWizardBasicNote` | 一个预警区域只有一条安全边界。下一步可配置边界，也可以先跳过、稍后配置。 | An area has one safety boundary. Configure it next, or skip and add it later. |
| `fenceWizardBoundaryNote` | 边界预览（虚线 = 预警区域范围） | Boundary preview (dashed = area extent) |
| `fenceWizardBoundaryGenerated` | 已生成安全边界预览（多边形，{n} 个顶点）。保存后仍可在管理详情里编辑。 | Boundary preview generated (polygon, {n} vertices). You can edit it later in the area detail. |
| `fenceWizardBoundaryMissing` | 尚未配置安全边界：创建后只运行区域三级，可稍后补配。 | No safety boundary yet: only zone-level evaluation runs; you can add it later. |
| `fenceWizardOverlap` | 检测到与「{site}」安全边界重叠约 {percent}%。保存不阻断，但重叠区域归属可能产生歧义。 | Overlaps the "{site}" boundary by about {percent}%. Saving is allowed, but overlapping ownership may be ambiguous. |
| `fenceWizardSkip` | 跳过 | Skip |
| `fenceWizardZonesNote` | 区域可跳过，稍后在管理详情里新增。新增区域时必须完全位于安全边界内。 | Zones are optional; add them later in the area detail. A zone must be fully inside the safety boundary. |
| `fenceWizardZoneEmpty` | 还没有区域，可跳过，创建后在管理详情里添加 | No zones yet. Skip, or add them after creation. |
| `fenceWizardNoBoundaryWarning` | 当前未配置安全边界，新增区域时不做包含校验，需要勾选确认。 | No safety boundary: zone containment is not checked; confirm before saving. |
| `fenceWizardAddZone` | ＋ 添加区域 | + Add zone |
| `fenceWizardFinish` | 完成创建 | Create |
| `fenceWizardCreated` | 已创建「{name}」 | Created "{name}" |
| `fenceWizardDiscardTitle` | 放弃新建预警区域？ | Discard the new area? |
| `fenceWizardDiscardBody` | 已填写的内容和已添加的区域将不会保存。 | Entered data and added zones will not be saved. |
| `fenceWizardSourceNote` | 几何来源 | Geometry source |

### 11.3 区域表单

| ARB key | zh | en |
| --- | --- | --- |
| `fenceZoneAddTitle` | 新增区域 | New zone |
| `fenceZoneEditTitle` | 编辑区域 | Edit zone |
| `fenceZoneStepBasic` | 基本信息 | Basics |
| `fenceZoneStepGeometry` | 几何与校验 | Geometry & checks |
| `fenceZoneSite` | 所属预警区域 | Parent area |
| `fenceZoneSiteFromEntry` | 入口已确定 | Set by entry point |
| `fenceZoneSiteNote` | 从向导第 3 步进入时区域随预警区域一起提交；管理详情进入时直接归属当前预警区域。 | From the wizard the zone is submitted with the area; from the detail it belongs to the current area. |
| `fenceZoneSiteCreating` | {site}（新建中） | {site} (creating) |
| `fenceZoneChangeSite` | 更改 › | Change › |
| `fenceZoneName` | 名称 | Name |
| `fenceZoneNameHint` | 例如：3号放牧区 | e.g. Pasture 3 |
| `fenceZoneParticipation` | 预警参与方式 | Alert participation |
| `fenceZoneModeAlert` | 参与预警 | Alerting |
| `fenceZoneModeStatus` | 仅状态（默认） | Status only (default) |
| `fenceZoneModeOff` | 不参与 | Off |
| `fenceZoneModeAlertDesc` | 推进接近/离开状态，并生成区域告警 | Advances approach/leave state and creates zone alerts |
| `fenceZoneModeStatusDesc` | 只推进状态，不生成区域告警 | Advances state without zone alerts |
| `fenceZoneModeOffDesc` | 退出告警评估，几何保留，可随时重新启用 | Removed from evaluation; geometry kept and can be re-enabled |
| `fenceZoneModeNote` | 默认「仅状态」。要接收区域告警请选「参与预警」；安全边界随预警区域启用/停用，不单独设置参与方式。 | Defaults to Status only. Choose Alerting to receive zone alerts; the boundary follows the area status and has no separate setting. |
| `fenceZoneGeometryNote` | 下一步选择几何来源并做包含校验：区域必须完全位于所属安全边界内，且不能与安全边界完全重合。 | Next choose a geometry source and run containment: the zone must be fully inside the boundary and must not equal it. |
| `fenceZoneBoundaryPreview` | 边界预览（虚线 = 所属安全边界，不可超出） | Boundary preview (dashed = parent boundary; must not exceed) |
| `fenceZoneNeedVertices` | 至少需要 3 个顶点。选择轨迹来源后点「使用轨迹生成区域」，或用手动绘制点击地图。 | At least 3 vertices. Use a track and tap "Use track", or tap the map in manual mode. |
| `fenceZoneInside` | 包含关系校验通过：区域完全位于「{site}」安全边界内 · {area} ha。 | Containment passed: fully inside the "{site}" boundary · {area} ha. |
| `fenceZoneOutside` | 包含关系校验：{n} 个顶点超出「{site}」安全边界，保存已禁用。 | Containment failed: {n} vertices are outside the "{site}" boundary; saving is disabled. |
| `fenceZoneEqual` | 区域与安全边界完全重合，保存已禁用：区域离开预警会与预警区域聚合告警重复。请调整顶点或缩小区域。 | The zone exactly matches the boundary; saving is disabled because zone alerts would duplicate site aggregation. Adjust vertices or shrink the zone. |
| `fenceZoneNoBoundary` | 所属预警区域未配置安全边界，本次不做包含校验。 | The parent area has no safety boundary; containment is not checked this time. |
| `fenceZoneAckNoBoundary` | 我已知晓并继续 | I understand and want to continue |
| `fenceZoneClipPreview` | 裁剪预览 | Clip preview |
| `fenceZoneApplyClip` | 应用裁剪 | Apply clip |
| `fenceZoneCancelClip` | 取消 | Cancel |
| `fenceZoneClipResult` | 裁剪预览：裁剪后区域完全位于「{site}」安全边界内 · {area} ha。 | Clip preview: the clipped zone is fully inside the "{site}" boundary · {area} ha. |
| `fenceZoneAdjustVertices` | 调整顶点 | Adjust vertices |
| `fenceZoneChangeSiteButton` | 更改区域 | Change area |
| `fenceZoneSave` | 保存区域 | Save zone |
| `fenceZoneSaved` | 区域已保存 | Zone saved |
| `fenceZoneAdded` | 区域已添加 | Zone added |
| `fenceZoneStaged` | 区域已添加（随预警区域提交） | Zone added (submitted with the area) |
| `fenceZoneDeleted` | 区域已删除，相关告警已自动恢复 | Zone deleted; related alerts were auto-resolved |
| `fenceZoneDeleteTitle` | 删除区域 | Delete zone |
| `fenceZoneDeleteBody` | 删除「{name}」后，该区域未恢复的告警将自动恢复；此操作不可撤销。 | Deleting "{name}" auto-resolves its unresolved alerts. This cannot be undone. |
| `fenceZoneUseTrack` | 使用轨迹生成区域 | Use track to generate zone |
| `fenceZoneRegenerateTrack` | 重新生成区域 | Regenerate zone |
| `fenceZoneDeviceTrack` | 设备 154 · 近 24h | Device 154 · last 24h |
| `fenceZoneDeviceTrackSub` | 128 个定位点 · 已抽稀 | 128 fixes · simplified |
| `fenceZonePhoneTrack` | 手机轨迹 · 近 7 天 | Phone track · last 7 days |
| `fenceZonePhoneTrackSub` | 86 个定位点 · 已抽稀 | 86 fixes · simplified |
| `fenceZoneManualTrack` | 手动绘制 | Manual drawing |
| `fenceZoneManualSub` | 点击地图加点，至少 3 个；可拖顶点微调 | Tap the map to add at least 3 vertices; drag to adjust |
| `fenceZoneUndoPoint` | 撤销上一个点 | Undo last point |
| `fenceZoneClearPoints` | 清空 | Clear |
| `fenceZoneGpxTitle` | 导入 GPX / XLSX | Import GPX / XLSX |
| `fenceZoneGpxSub` | 支持 RTK 手簿 XLSX 与 GPX | Supports RTK handheld XLSX and GPX |
| `fenceZoneGpxChoose` | 选择轨迹文件 | Choose track file |
| `fenceZoneGpxImported` | 已导入示例轨迹 | Sample track imported |
| `fenceZoneGpxTitleDialog` | 导入 GPX 轨迹 | Import GPX track |
| `fenceZoneGpxNote` | 支持 RTK 手簿轨迹检验线路 XLSX（A 列名称、H 列坐标）与外部工具导出的 GPX 轨迹（trkpt/rtept），坐标为 WGS-84。 | Supports RTK XLSX (name in column A, coordinates in H) and GPX trkpt/rtept in WGS-84. |
| `fenceZoneGpxFile` | demo-pasture.gpx | demo-pasture.gpx |
| `fenceZoneGpxFileSub` | 24 个轨迹点 · 示例文件 | 24 points · sample file |
| `fenceZoneGpxSelected` | 已选择 | Selected |
| `fenceZoneGpxImport` | 导入 | Import |
| `fenceZoneChangeSiteTitle` | 更改所属预警区域 | Change parent area |
| `fenceZoneChangeSiteNote` | 迁移后会按新预警区域的安全边界重新做包含校验。 | After moving, containment is re-checked against the new boundary. |
| `fenceZoneChangedSite` | 所属预警区域已更改，请重新校验 | Parent area changed; re-check containment |
| `fenceZoneSmallFence` | 该围栏较小（D ≥ R，R≈{r}m），无法计算「接近围栏」预警，仅保留「刚离开围栏」与「已经远离围栏」。 | This fence is small (D ≥ R, R≈{r}m), so approach alerts are unavailable; only just-left and far remain. |
| `fenceZoneParticipationTitle` | 区域预警参与方式 | Zone alert participation |
| `fenceZoneParticipationCurrent` | 「{name}」当前：{mode}。 | "{name}" is currently: {mode}. |
| `fenceZoneModeSwitchTitle` | 切换为{mode}？ | Switch to {mode}? |
| `fenceZoneModeDowngradeStatus` | 关闭区域告警后，未恢复的区域告警将自动恢复；状态仍会继续推进。 | Turning off zone alerts auto-resolves unresolved ones; state still advances. |
| `fenceZoneModeDowngradeOff` | 停用后该区域退出评估，未恢复的区域告警将自动恢复；几何与历史保留，可随时重新启用。 | Disabling removes the zone from evaluation and auto-resolves unresolved alerts; geometry and history are kept. |
| `fenceZoneModeSwitched` | 已切换为{mode} | Switched to {mode} |
| `fenceZoneModeSwitch` | 切换 | Switch |

### 11.4 安全边界

| ARB key | zh | en |
| --- | --- | --- |
| `fenceBoundaryEditTitle` | 编辑安全边界 | Edit safety boundary |
| `fenceBoundaryConfigTitle` | 配置安全边界 | Configure safety boundary |
| `fenceBoundaryNote` | 本边界定义「{site}」的范围，一个预警区域仅一条安全边界。多边形边界可拖动任意顶点；保存后所有区域重新校验包含关系。 | This boundary defines "{site}". An area has exactly one boundary. Drag any polygon vertex; saving re-checks every zone. |
| `fenceBoundaryMapHint` | 安全边界 · 拖顶点调整 | Safety boundary · drag vertices |
| `fenceBoundaryAddVertex` | ＋ 添加顶点 | + Add vertex |
| `fenceBoundaryDeleteVertex` | － 删除顶点 | − Delete vertex |
| `fenceBoundaryReset` | 重置为默认 | Reset to default |
| `fenceBoundaryResetToast` | 已重置为默认多边形 | Reset to the default polygon |
| `fenceBoundaryVertexCount` | 当前 {n} 个顶点。添加会在最长边插入中点；至少保留 3 个顶点。 | {n} vertices. Adding inserts the midpoint of the longest edge; keep at least 3. |
| `fenceBoundaryMinVertices` | 至少保留 3 个顶点 | Keep at least 3 vertices |
| `fenceBoundaryMaxVertices` | 最多 12 个顶点 | At most 12 vertices |
| `fenceBoundaryAffected` | 受影响区域 | Affected zones |
| `fenceBoundaryInRange` | 范围内 | Inside |
| `fenceBoundaryWillCross` | 将越界 | Will be outside |
| `fenceBoundaryEqual` | 与边界重合 | Matches boundary |
| `fenceBoundaryRevalidateOk` | 全部 {n} 个区域仍完全位于安全边界内，可保存。 | All {n} zones remain fully inside; ready to save. |
| `fenceBoundaryRevalidateBad` | 保存后：{inside} 个区域仍在范围内，{outside} 个区域将越界或与边界完全重合（{names}）。不允许保存，请先调整边界或区域。 | After saving: {inside} zones stay inside, {outside} will be outside or match the boundary ({names}). Saving is blocked; adjust the boundary or zones first. |
| `fenceBoundaryNoZones` | 当前没有区域，可自由调整安全边界；保存后范围立即生效。 | No zones; adjust freely. The new extent applies immediately after saving. |
| `fenceBoundarySave` | 保存并重校验 | Save & re-check |
| `fenceBoundarySaved` | 安全边界已保存并完成重校验 | Safety boundary saved and re-checked |
| `fenceBoundaryRemove` | 移除边界并降级 | Remove boundary & downgrade |
| `fenceBoundaryDelete` | 删除边界 | Delete boundary |
| `fenceBoundaryRemoveTitle` | 移除安全边界并降级？ | Remove the safety boundary and downgrade? |
| `fenceBoundaryRemoveBody` | 移除后「{site}」降级为无边界预警区域，{n} 个区域保留，只运行区域三级。 | "{site}" becomes a boundary-less area; its {n} zones remain and only zone-level evaluation runs. |
| `fenceBoundaryDeleteTitle` | 删除安全边界？ | Delete the safety boundary? |
| `fenceBoundaryDeleteBody` | 删除后该预警区域只运行区域三级，可稍后重新配置。 | The area will run zone-level evaluation only; you can configure a boundary later. |
| `fenceBoundaryRemoved` | 已移除边界，降级为无边界预警区域 | Boundary removed; downgraded to a boundary-less area |
| `fenceBoundaryDeleted` | 安全边界已删除 | Safety boundary deleted |
| `fenceBoundaryOverlap` | 检测到与「{site}」安全边界重叠约 {percent}%。保存不阻断，但重叠区域归属可能产生歧义。 | Overlaps the "{site}" boundary by about {percent}%. Saving is allowed, but ownership may be ambiguous. |
| `fenceBoundaryStatus` | 正常 · {area} ha | OK · {area} ha |
| `fenceBoundaryNoBoundaryStatus` | 未配置安全边界 · 只跑区域三级 | No boundary · zone-level only |
| `fenceBoundaryD` | 预警带宽 D | Alert band D |
| `fenceBoundaryDValue` | 50 米 | 50 m |
| `fenceBoundaryZones` | 区域 | Zones |

### 11.5 相邻关系 / Site 操作 / 通用

| ARB key | zh | en |
| --- | --- | --- |
| `fenceAdjacencyTitle` | 预警区域相邻关系 | Area adjacency |
| `fenceAdjacencyNote` | 相邻 = 牲畜在 home 预警区域外进入该预警区域时记为「预警区域转移」（WARNING）；未配置相邻按「跨预警区域异常」（CRITICAL）。 | Adjacent = entering from outside home is SITE_TRANSFER (WARNING); without adjacency it is CROSS_SITE_ANOMALY (CRITICAL). |
| `fenceAdjacencyAdd` | ＋ 新增相邻关系 | + Add adjacency |
| `fenceAdjacencyA` | 预警区域 A | Area A |
| `fenceAdjacencyB` | 预警区域 B | Area B |
| `fenceAdjacencySave` | 保存相邻关系 | Save adjacency |
| `fenceAdjacencyRemove` | 解除 | Remove |
| `fenceAdjacencyEmpty` | 还没有相邻关系。未配置相邻时，跨预警区域进入按 CRITICAL 异常处理。 | No adjacency yet. Without it, cross-area entries are CRITICAL anomalies. |
| `fenceAdjacencySaved` | 相邻关系已保存 | Adjacency saved |
| `fenceAdjacencyRemoved` | 相邻关系已解除 | Adjacency removed |
| `fenceAdjacencyDuplicate` | 该相邻关系已存在 | This adjacency already exists |
| `fenceAdjacencySelf` | 不能选择同一个预警区域 | Cannot select the same area twice |
| `fenceAdjacencyNeedTwo` | 至少需要两个预警区域 | At least two areas are required |
| `fenceAdjacencyDeleted` | 已删除 | Deleted |
| `fenceSiteDisableTitle` | 停用预警区域？ | Disable the area? |
| `fenceSiteDisableBody` | 停用后该预警区域下全部围栏退出评估，牲畜归属置空；可随时重新启用。 | Disabling removes every fence in the area from evaluation and clears livestock assignment; it can be re-enabled. |
| `fenceSiteEnableTitle` | 启用预警区域？ | Enable the area? |
| `fenceSiteEnableBody` | 启用后恢复围栏评估，从下一帧定位开始计算。 | Enabling restores evaluation from the next position fix. |
| `fenceSiteDeleteTitle` | 删除预警区域？ | Delete the area? |
| `fenceSiteDeleteBody` | 「{name}」无区域、无牲畜归属，删除后不可恢复。 | "{name}" has no zones or livestock. Deletion cannot be undone. |
| `fenceSiteDeleteBlockedTitle` | 暂不能删除 | Cannot delete yet |
| `fenceSiteDeleteBlockedBody` | 「{name}」有 {zones} 个区域、{livestock} 头牲畜归属。请先迁移或删除区域、转移牲畜；只想停用可返回详情操作。 | "{name}" has {zones} zones and {livestock} livestock. Migrate or delete zones, move livestock, or disable the area instead. |
| `fenceSiteDeleted` | 预警区域已删除 | Area deleted |
| `fenceSiteDisabledToast` | 预警区域已停用 | Area disabled |
| `fenceSiteEnabledToast` | 预警区域已启用 | Area enabled |
| `fenceSiteRenameTitle` | 编辑预警区域 | Edit fence alert area |
| `fenceSiteRenameNote` | 修改名称不影响安全边界、区域与告警历史。 | Renaming does not affect the boundary, zones, or alert history. |
| `fenceSiteRenamed` | 名称已保存 | Name saved |
| `fenceSiteNameEmpty` | 名称不能为空 | Name cannot be empty |
| `fenceSiteCreateForbidden` | 请从围栏预警区域管理创建 | Create from Fence alert areas |
| `commonCancel` | 取消 | Cancel |
| `commonSave` | 保存 | Save |
| `commonNext` | 下一步 | Next |
| `commonPrevious` | 上一步 | Back |
| `commonDelete` | 删除 | Delete |
| `commonSwitch` | 切换 | Switch |
| `commonDiscard` | 放弃 | Discard |
| `commonGotIt` | 知道了 | Got it |
| `commonDone` | 完成 | Done |


### 11.6 监控页/通用补充

| ARB key | zh | en |
| --- | --- | --- |
| `navRanch` | 牧场 | Ranch |
| `ranchTabOverview` | 概览 | Overview |
| `ranchTabFence` | 围栏 | Fences |
| `ranchTabAlerts` | 告警 | Alerts |
| `fenceSiteTileSites` | 预警区域 | Alert areas |
| `fenceSiteTileSitesSub` | 含 {n} 个区域 | {n} zones |
| `fenceSiteTileLivestock` | 牲畜 | Livestock |
| `fenceSiteTileLivestockSubGps` | {n} 无定位 | {n} without GPS |
| `fenceSiteTileAlerts` | 告警 | Alerts |
| `fenceSiteTileAlertsPending` | 待处理 | Pending |
| `fenceSiteTileAlertsClear` | 无告警 | No alerts |
| `commonEdit` | 编辑 | Edit |
| `commonRename` | 重命名 | Rename |
| `commonAdd` | 新增 | Add |

### 11.7 评审补键（H4 + L1 + L2）

| ARB key | zh | en |
| --- | --- | --- |
| `fenceSiteQuotaUsage` | 已用 {used}/{limit} | Used {used}/{limit} |
| `fenceWizardNameRequired` | 请输入预警区域名称 | Enter an alert area name |
| `fenceZoneModeHintAlert` | 区域告警开 | Zone alerts on |
| `fenceZoneModeHintStatus` | 只推进状态 | Status only |
| `fenceZoneModeHintOff` | 退出评估 | Removed from evaluation |
| `fenceSiteLivestockCount` | 牲畜 {n} 头 | {n} livestock |
| `fenceSiteBoundaryLine` | {area} ha · D=50m · 正常 | {area} ha · D=50m · OK |
| `fenceSiteNoBoundaryLineTitle` | 未配置安全边界 | No safety boundary |
| `fenceSiteNoBoundaryLineSub` | 只运行区域三级 | Zone-level only |
| `fenceSiteEmptyMonitor` | 还没有围栏预警区域。点「管理 ›」进入配置。 | No alert areas yet. Tap "Manage ›" to configure. |
| `fenceSiteBoundaryNormalPill` | 边界正常 | Boundary OK |
| `fenceSiteBoundaryMissingPill` | 未配置边界 | No boundary |
| `fenceSiteBoundaryScopeNote` | （本预警区域唯一，定义范围） | (one per area; defines the extent) |
| `fenceBoundaryLegendEditing` | 正在编辑的边界 | Editing boundary |
| `fenceZoneNoOtherSite` | 没有其他预警区域可迁移 | No other area to move to |
| `fenceZoneClipEmpty` | 裁剪后没有有效区域，请调整顶点 | Clipping left no valid area; adjust vertices |
| `fenceAdjacencyModalNote` | 相邻只影响跨预警区域告警的严重度：相邻记 WARNING，未配置按 CRITICAL。 | Adjacency only changes cross-area severity: adjacent = WARNING, otherwise CRITICAL. |
| `fenceZoneStagedDeleteTitle` | 删除区域 | Delete zone |
| `fenceZoneStagedDeleteBody` | 删除「{name}」后将从本次新建中移除，不影响已保存数据。 | Deleting "{name}" removes it from this draft; saved data is unaffected. |
| `fenceZoneStagedDeleted` | 区域已从草稿移除 | Zone removed from the draft |
| `fenceAdjacencySelectTwo` | 请选择两个预警区域 | Choose two alert areas |
| `fenceZoneClipNoBoundary` | 未配置安全边界，无需裁剪 | No safety boundary; no clipping needed |
| `fenceZoneClipApplied` | 已应用裁剪 | Clip applied |
| `fenceZoneAdjustHint` | 拖动红色顶点回到安全边界内 | Drag the red vertices back inside the boundary |
| `fenceBoundaryGpxImported` | 已导入边界轨迹 | Boundary track imported |
| `fenceBoundaryNoZonesShort` | 当前没有区域 | No zones currently |

### 11.8 复审补键（N5）

| ARB key | zh | en |
| --- | --- | --- |
| `fenceSitePillZones` | 区域 {n} | Zones {n} |
| `fenceSitePillZonesParticipating` | 区域 {n} · 参与 {m} | Zones {n} · {m} alerting |
| `fenceSitePillLivestock` | 牲畜 {n} | Livestock {n} |
| `fenceSitePillAlerts` | 告警 {n} | Alerts {n} |
| `fenceSiteSubtitleBoundary` | 安全边界 · {area} ha | Safety boundary · {area} ha |
| `fenceZoneModeBadgeStatus` | 仅状态 | Status only |
| `fenceZoneSourceSelected` | 已选 | Selected |
| `fenceZoneSourceGenerated` | 已生成 | Generated |
| `fenceZoneSourceImported` | 已导入 | Imported |
| `fenceZoneSourceUnselected` | 未选择 | Not selected |
| `fenceZoneVertexCountShort` | {n} 个顶点 | {n} vertices |
| `fenceBoundaryLegendOutside` | 越界顶点 | Outside vertices |
| `fenceSiteSettingDisable` | 停用预警区域 | Disable area |
| `fenceSiteSettingEnable` | 启用预警区域 | Enable area |
| `fenceSiteSettingDelete` | 删除预警区域 | Delete area |
| `fenceSiteBoundaryOverlapValue` | 与其他安全边界重叠约 {percent}% | Overlaps another boundary by about {percent}% |
| `fenceSiteZoneCountShort` | {n} 个 | {n} |
| `fenceBoundaryRemoveConfirm` | 移除并降级 | Remove & downgrade |
| `fenceAdjacencyAddTitle` | 新增相邻关系 | Add adjacency |
| `fenceZoneChangeBasic` | 更改 › | Change › |
| `fenceZoneCrossing` | 区域边线穿过「{Site}」安全边界（凹口），保存已禁用。 | Zone edges cross the "{Site}" boundary (concave notch); saving is disabled. |
| `fenceSiteQuotaExceeded` | 配额不足，无法创建（已用 {used}/{limit}） | Quota exceeded; cannot create ({used}/{limit} used) |
| `error.site.quotaExceeded` | 围栏配额不足，无法创建（已用 {used}/{limit}） | Fence quota exceeded; cannot create ({used}/{limit} used) |
| `error.boundary.zonesOutside` | 安全边界缩小后仍有区域越界，保存已拒绝 | Shrinking the boundary would leave zones outside; rejected |
| `error.fence.invalidField` | 请求包含不允许的字段 | Request contains a field that is not allowed |
| `fenceZoneClipConcaveUnsupported` | 当前安全边界为凹多边形，原型暂不支持裁剪预览；请调整顶点或更改预警区域。 | Concave boundaries do not support clip preview in this prototype; adjust vertices or change the area. |
| `fenceZoneMigrationSaved` | 区域已迁移到「{site}」 | Zone moved to "{site}" |
| `fenceSourceDevice` | 设备轨迹 | Device track |
| `fenceSourcePhone` | 手机轨迹 | Phone track |
| `fenceSourceManual` | 手动绘制 | Manual drawing |
| `fenceSourceGpx` | 导入 GPX | Import GPX |

### 11.9 后端错误文案（N6）

| properties key | zh | en | 状态 |
| --- | --- | --- | --- |
| `error.fence.boundaryExists` | 该围栏预警区域已存在安全边界围栏 | This alert area already has a safety boundary | 现有，改术语 |
| `error.fenceTooFewVertices` | 围栏至少需要 3 个顶点 | A fence needs at least 3 vertices | 现有 |
| `error.site.nameRequired` | 预警区域名称不能为空 | Alert area name is required | 新增 |
| `error.site.nameExists` | 同牧场已存在同名启用预警区域 | An active alert area with this name already exists | 新增 |
| `error.site.notEmpty` | 预警区域仍有区域或牲畜，无法删除 | The area still has zones or livestock | 新增 |
| `error.site.notFound` | 预警区域不存在或已停用 | Alert area not found or disabled | 新增 |
| `error.boundary.hasZones` | 安全边界下仍有区域，无法直接删除 | The boundary still has zones | 新增 |
| `error.fence.invalidGeometry` | 围栏几何无效（自相交或面积为 0） | Invalid fence geometry (self-intersection or zero area) | 新增 |
| `error.zone.outsideBoundary` | 区域未完全位于安全边界内 | The zone must be fully inside the safety boundary | 新增 |
| `error.zone.identicalBoundary` | 区域不能与安全边界完全重合 | The zone must not exactly match the boundary | 新增 |
| `error.fence.invalidParticipation` | 参与方式不合法 | Invalid participation mode | 新增 |
| `error.boundary.participationNotAllowed` | 安全边界不支持参与方式设置 | A boundary does not support participation settings | 新增 |
| `error.adjacency.self` | 预警区域不能与自身相邻 | An area cannot be adjacent to itself | 新增 |
| `error.adjacency.exists` | 该相邻关系已存在 | This adjacency already exists | 新增 |
| `error.fence.deleteBlocked` | 围栏仍被引用，无法删除 | The fence is still referenced | 现有（改文案；旧删除路径一并统一） |
| `error.fence.versionConflict` | 数据已更新，请刷新后重试 | Data changed; refresh and retry | 新增 |

---

## 12. 原型一致性核对表

开发前、提测前、验收前各执行一次；任何一项不一致必须在同一次变更中修正两套原型与本规格。

| # | 核对项 | 判定 |
| --- | --- | --- |
| C1 | S1 屏：AppBar 无「管理」；右侧为 FarmSwitcher；列表标题右侧为「管理 ›」 | 截图逐字对照 |
| C2 | S1 屏：只读，无任何创建/编辑/删除；参与徽标三态正确 | 点击走查 |
| C3 | S2 屏：说明卡、Site 卡 meta pills、删除约束文案逐字一致 | 截图 + 文案 diff |
| C4 | S3a/3b/3c：stepper、来源卡、跳过、重叠提示、完成创建逐字一致 | 截图 + 交互走查 |
| C5 | S4：边界卡标题 + 5 个信息行（状态/D/区域/参与方式/边界重叠）+ 2 个按钮、区域行徽标、设置三行、删除阻塞原因逐字一致 | 截图 + 点击 |
| C6 | S5a：参与三态单选卡、默认仅状态、降级确认逐字一致 | 截图 + 交互 |
| C7 | S5b/S6：来源卡、地图图层、包含/重合/裁剪/小围栏文案逐字一致 | 交互走查 |
| C8 | S7：多边形顶点拖拽、添加/删除/重置、子区域重校验、保存禁用 | 交互走查 + 截图 |
| C9 | S8：相邻关系说明、增删、重复/自连校验 | 交互走查 |
| C10 | O1–O7：标题、正文、按钮文案逐字一致 | 截图 + 文案 diff |
| C11 | 颜色/间距/圆角/阴影与 §10 完全同源；无硬编码色值 | 代码 grep + 视觉走查 |
| C12 | i18n 表 zh 与原型逐字一致；en 无缺失；无硬编码中文 | `flutter gen-l10n`、`verify_claims` |
| C13 | 监控页边界/区域为多边形（默认至少 5 顶点），不是矩形 | 截图 |
| C14 | 区域默认参与方式为「仅状态」，与后端 `alert_on_exit=false` 一致 | 代码 + 数据断言 |
| C15 | 旧「新建围栏/编辑围栏」入口已移除；旧路由重定向符合 §9.3 | 路由测试 |
| C16 | 无权限角色看不到「管理 ›」与任何 CRUD | 角色走查 |
| C17 | 面积由多边形计算，不沿用原型示例 16.0/8.9 ha | 单测 |
| C18 | 删除/停用/降级后的 toast、告警恢复说明与原型一致 | 交互 + 日志 |
| C19 | O3 GPX 导入弹层的标题/说明/示例文件/按钮逐字一致 | 截图 + 交互 |
| C20 | O5 重命名的标题/说明/空名拦截/保存 toast 一致 | 截图 + 交互 |
| C21 | O8 toast 清单（§6 O8/§11.7）逐条对应，无遗漏 | 交互 + 文案 diff |

### 12.1 交互原型必走流程

1. S1 →「管理 ›」→ S2；S2 →「＋ 新建」→ S3 三步；第 2 步选设备轨迹生成多边形；第 3 步添加一个区域；完成创建 → S4。
2. S3 第 2 步点「跳过」→ 第 3 步添加区域 → 勾选「我已知晓并继续」→ 完成创建 → S4 显示「未配置安全边界」。
3. S4 →「＋ 新增区域」→ 手动绘制点 4 个点 → 保存 → 区域列表 +1。
4. S4 → 区域「编辑」→ 拖一个顶点越界 → 保存禁用 →「裁剪预览」→「应用裁剪」→ 保存可用 → 保存。
5. S4 → 区域徽标 → 切「仅状态」→ 降级确认 → 徽标更新；再切「不参与」→ 确认；再切回「参与预警」→ 直接生效。
6. S4 →「编辑安全边界」→ 拖顶点或缩小多边形 → 子区域标红、保存禁用；恢复 → 保存。
7. S4 →「移除边界并降级」→ 确认 → 边界卡变「未配置」；Zone 保留。
8. S4 →「停用预警区域」→ 确认 → 状态停用；S1 显示停用。
9. S4 →「删除预警区域」→ O6（有区域/牲畜）；无区域无牲畜的新 Site → 确认删除。
10. S4 →「预警区域相邻关系」→ 新增/解除；重复/自连提示。
11. 完成创建后点 S4「重命名」→ 修改名称 → 标题/列表更新。
12. 「重置演示」→ 回到初始 S1。

---

## 13. 验收标准

### 13.1 功能验收

| ID | 场景 | 通过标准 |
| --- | --- | --- |
| A01 | S1 只读 | 无 CRUD 入口；有权限时「管理 ›」可达 S2；无权限时不可见（无权限态为文字验收，无独立截图基线；静态原型 variant 卡「S1 无权限态」可对照） |
| A02 | 管理列表 | 卡片字段、计数、状态、相邻 pill 与 API 一致；点卡进详情 |
| A03 | 向导正常路径（S3/S4） | 名称→边界→区域→完成；Site/边界/区域落库；回 S4；toast |
| A04 | 向导跳过边界（S3b/S5b/S4） | Site 无边界；S4 显示「未配置安全边界」；新增区域需勾选确认 |
| A05 | 区域新增（S5a/S5b；轨迹/手动/GPX） | 三种来源均可生成几何；区域落库；参与方式默认仅状态 |
| A06 | 区域包含校验（S5b/S6） | 全程在内可存；越界/重合禁用；凹边界“顶点全在内但边跨凹口”必须禁用；裁剪预览可应用；生产裁剪用真实求交；文案逐字 |
| A07 | 边界多边形编辑（S7） | 拖任意顶点、加/删顶点、重置；≥3、≤12；子区域重校验；保存禁用/恢复 |
| A08 | 参与三态 | 三态切换；降级确认；告警自动恢复；默认仅状态；徽标/文案正确 |
| A09 | 删除约束 | Zone 删除确认；Boundary 有 Zone 只能降级；Site 有 Zone/牲畜不可删；空 Site 可删 |
| A10 | 停用/启用 | 停用确认与级联；S1 状态更新；启用恢复 |
| A11 | 相邻关系 | 新增/解除；自连/重复拒绝；未配置按 CRITICAL |
| A12 | 重命名（S4/O5） | 名称保存并即时更新列表/详情 |
| A13 | 旧入口处置（S1/S2/旧路由） | S1 无「＋/编辑/删除」；旧路由未注册，访问返回统一 404/错误页（预期）；无旧 l10n 引用 |
| A14 | 权限 | OWNER 全通；B2B_ADMIN 直连 API 200 但前端无「管理 ›」；WORKER 前端无入口且直连写 API 403；跨 farm 404/403 |
| A14b | 配额 | 一次建 Site（1+N）超额时整体拒绝，无部分创建；管理页显示已用/上限 |
| A15 | i18n | 新增 key 中英齐全；无硬编码中文；文案与原型逐字一致 |
| A16 | 视觉保真 | S1–S8 截图与静态原型逐屏一致；O1–O7 与交互原型一致 |
| A17 | 地图/面积 | 边界为多边形；面积按顶点计算；边界/区域图层颜色线型符合 §10.5 |
| A18 | 错误路径 | 网络/400/409/403 显示友好文案，无 `e.toString()`；保存失败可重试 |

### 13.2 必跑命令

```bash
cd Mobile/mobile_app
flutter analyze --no-fatal-infos --no-fatal-warnings
flutter gen-l10n
flutter test test/features/fence test/features/ranch   # 目标测试
cd ../..
./scripts/precheck-ci.sh
./scripts/remote-integration-test.sh --target SiteHierarchyIntegrationTest   # 涉及实体/约束/迁移时
```

- 后端目标测试：Site/Fence/Participation/Adjacency/Guard 单测 + 集成测试；真库验证 boundary 唯一、删除约束、参与降级 AUTO_RESOLVED。
- 端点冒烟：每个新增端点 curl 200 且业务字段非空；409/403 反例。
- UI 验收：内建浏览器走查 §12.1 的 12 条流程并截图；截图与原型冲突以原型为准并报差。
- 回归：P2 三级告警测试、P3 设备质量测试不扩大失败集合。

### 13.3 交付物

- 本规格 + 两套原型（已存在）；
- P4 plan（下一步产出）；
- 实现 PR（分支 → PR → 非作者 approve → merge）；
- 验收报告（截图目录 + 命令输出 + 差异说明）。

---

## 14. 实施顺序（对现有 P4 计划的增补）

| 顺序 | 任务 | 说明 |
| --- | --- | --- |
| 1 | P4-T0 规格/原型冻结 | 本文件 + 两套原型；视觉保真准备 |
| 2 | P4-T1 共享归属校验 | `AppOwnershipGuard.requireSiteInFarm`、PUT 补注解、依赖方向 |
| 3 | P4-T2a Site CRUD / DTO | 列表/详情/重命名；重名、跨 farm；error keys |
| 4 | P4-T2b 原子创建 Site + 单条 Fence | boundary+zones、单条 POST、配额 1+N、完整几何、错误文案 |
| 5 | P4-T2c 术语清理 | 三个 properties + 默认站点名 |
| 6 | P4-T4 Adjacency API | 写方法、自连/重复、跨 farm 404（先于 T3） |
| 7 | P4-T3 状态/级联/删除约束 | SITE_CHANGED、牲畜置空、adjacency、remove-boundary、ZONE_DELETED、硬删拒绝 |
| 8 | P4-T5 参与方式+迁移+更新几何 | 三态、O4、PUT 契约、FenceDto.mode、告警重算 |
| 9 | P4-T6 Livestock site | 批量契约 200 上限、全有或全无、SITE_CHANGED |
| 10 | P4-T7 审计 | 结构化日志事件 |
| 11 | P4-T8i18n i18n 基线 | 268 ARB key、gen-l10n、analyze |
| 12 | P4-T8a 前端列表 | S1 tiles/空态、S2、O5/O6、配额 |
| 13 | P4-T8b 前端详情 | S4、O1/O2、O8、路由壳 |
| 14 | P4-T8c S8 相邻关系页 | S8、O7、C9 |
| 15 | P4-T9a1 几何编辑器抽取（绘制/轨迹/导入） | 旧能力不降级 |
| 16 | P4-T9a2 几何编辑器抽取（顶点/版本/未保存） | 与 T9a1 合并 |
| 17 | P4-T9pre 多边形图层 | 编辑/越界/裁剪图层（先于 T9b/T9c） |
| 18 | P4-T9b 向导 + 区域表单 | S3/S5/S6；Dart 几何；接 T2b |
| 19 | P4-T9c 边界编辑 | S7；顶点/重校验 |
| 20 | P4-T10 地图分层 | S1/S3b/S5b/S6/S7；多边形 |
| 21 | P4-T11 鉴权/角色测试 | FenceControllerTest 装配；参数化 |
| 22 | P4-T12 层次测试 | Java 几何/服务/集成；19 失败对比 |
| 23 | P4-T13 入口切换/旧路由/旧 l10n | 五调用方；本次全部清理（用户裁决） |
| 24 | 验收 + 合并 | 按 §13 |


> `PUT /fences/{id}/site` 为 O4 迁移端点（旧版无契约，按本规格实现）。

---

## 15. 风险与决策记录

| 风险/决策 | 结论 |
| --- | --- |
| 两套原型漂移 | 以 §0 一致性契约为准；每个 PR 必须同时核对 C1–C21 |
| 旧深链 404 | 用户裁决本版本全部清理；发布说明提示旧链接失效（§9.3） |
| 旧几何能力丢失 | 抽取编辑器复用；抽取任务单列，不允许重写降级 |
| 旧「启用告警/启用状态」死路径 | 明确不复用；统一参与三态 |
| Boundary 与 Zone 共用 `fences` | 用 `fenceType` 区分；Boundary 拒绝参与方式端点 |
| 配额口径 | Boundary 与 Zone 都计入 `fence_management`；管理页显示用量 |
| 默认参与方式 | 仅状态（对齐 `alert_on_exit=false`） |
| 顶点上限 | 12（原型实现）；下限 3 |
| 面积/重叠 | 生产计算；原型数值仅演示 |
| 备注字段 | 原型展示但不落库；如后续要落库，单独加列/字段，不在 P4 偷偷写 |
| B2B_ADMIN 前端入口 | 当前前端仅 OWNER；不扩大，另行裁决 |
| 自相交多边形 | 前端不演示拦截；后端 JTS 必须拒绝并返回 `error.fence.invalidGeometry` |
| 裁剪算法 | 原型凸 S-H、凹近似；生产可用 JTS，但 UI 文案/状态不变 |

### 15.1 已定实现细节

- `POST /sites` 采用嵌套原子创建；失败整体回滚；不采用前端 1+N 补偿。
- 降级/删除 `resolved_type`：`ZONE_ALERT_OFF` / `ZONE_DISABLED` / `ZONE_DELETED` / `SITE_DISABLED` / `FENCE_DISABLED`；无 CHECK，无需迁移。
- 备注字段仅占位，不落库、不出 key。
- 配额展示：管理列表说明卡下方（唯一位置）；一次建 Site 按 1+N 计。
