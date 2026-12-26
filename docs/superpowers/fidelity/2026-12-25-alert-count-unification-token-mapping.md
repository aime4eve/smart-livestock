# 告警数量口径统一为“当前告警” · 令牌映射与组件-原型对照清单（Task 0 产物）

> 日期：2026-12-25 ｜ 状态：**已确认（2026-12-25），2026-12-26 按零偏差核对更正**——B 节的图例行与小节标题行两行、A 节补彩色态描边与琥珀行间距、出场入口行副标文案，均改为原型的实测值；小节标题行原写“已有、只换文案”是错的，现值与原型不符，已随 T9 修正
> 依据：plan Task 0（`docs/superpowers/plans/2026-12-25-alert-count-unification-plan.md`）
> 视觉真源：原型 `docs/prototypes/2026-12-25-alert-count-ui-design.html`（`:root` 第 8–54 行；四块手机屏 = 概览 / 告警中心 / 围栏页签 / 站点管理页）
> 规格锚点：spec §5.1 设计令牌表、§5.4 概览与三色瓷砖、§5.5 告警中心（`docs/superpowers/specs/2026-12-25-alert-count-unification-spec.md`）
> Flutter 落点核实对象：`Mobile/mobile_app/lib/core/theme/` 下的 app_colors.dart / app_spacing.dart / app_radius.dart / app_shadows.dart，以及共享瓷砖组件 `Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart`
> 生成方法：prototype-to-flutter-fidelity 的令牌提取脚本对原型跑出原始表，再逐条人工映射，Flutter 常量逐个 grep 核实；组件级数值取自原型 CSS 与 spec。
> 比例约定：原型 px 值 1:1 映射 Flutter 逻辑像素；390×844 手机框、地图占位、页面说明卡是展示脚手架，不参与保真核对。

---

## 第一部分　令牌映射

### 1.1 新增令牌（本次加进 AppColors：两个渐变、四个颜色）

| # | 原型令牌（行号） | 原型值 | spec §5.1 | Flutter 落点 | 现状证据（收编前各写一份） |
|---|---|---|---|---|---|
| 1 | `--color-tile-red-1`（:33） | `#B3453B` | 同值 | AppColors.tileRed1（T9 新增） | `Mobile/mobile_app/lib/features/pages/ranch_page.dart:804`、`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:90`、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:142` |
| 2 | `--color-tile-red-2`（:34） | `#C9664F` | 同值 | AppColors.tileRed2（T9 新增） | `Mobile/mobile_app/lib/features/pages/ranch_page.dart:805`、`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:91`、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:142` |
| 3 | `--color-tile-orange-1`（:35） | `#C07A22` | 同值 | AppColors.tileOrange1（T9 新增） | `Mobile/mobile_app/lib/features/pages/ranch_page.dart:806`、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:153` |
| 4 | `--color-tile-orange-2`（:36） | `#DB9C40` | 同值 | AppColors.tileOrange2（T9 新增） | `Mobile/mobile_app/lib/features/pages/ranch_page.dart:807`、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:153` |

**逐条比对小结**：四色与 spec §5.1 逐位同值，无不一致项。围栏页签的绿色瓷砖不新增令牌——它用的就是主色到 heroG3 的既有渐变（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:88`）。

### 1.2 继承令牌 → 既有 Flutter 常量（逐个 grep 核实，不新建）

| 原型令牌（行号） | 原型值 | Flutter 常量（出处） | 本功能用在哪 |
|---|---|---|---|
| `--color-primary`（:10） | `#2F6B3B` | AppColors.primary（`Mobile/mobile_app/lib/core/theme/app_colors.dart:6`） | 围栏页签绿色瓷砖起点、告警中心当前告警数 |
| `--color-primary-dark`（:11） | `#244F2D` | AppColors.primaryDark（`Mobile/mobile_app/lib/core/theme/app_colors.dart:7`） | 既有元素，不改 |
| `--color-primary-soft`（:12） | `#E3F0E4` | AppColors.primarySoft（`Mobile/mobile_app/lib/core/theme/app_colors.dart:8`） | 既有元素，不改 |
| `--color-surface`（:13） | `#F8F6F0` | AppColors.surface（`Mobile/mobile_app/lib/core/theme/app_colors.dart:18`） | 页面底 |
| `--color-surface-alt`（:14） | `#FFFFFF` | AppColors.surfaceAlt（`Mobile/mobile_app/lib/core/theme/app_colors.dart:19`） | 卡片底、出场入口行底 |
| `--color-surface-muted`（:15） | `#F2F0EA` | AppColors.surfaceMuted（`Mobile/mobile_app/lib/core/theme/app_colors.dart:20`） | 数值为 0 的瓷砖底（见 1.3 的 A-8）、标签底 |
| `--color-border`（:16） | `#D7D2C6` | AppColors.border（`Mobile/mobile_app/lib/core/theme/app_colors.dart:21`） | 瓷砖描边、琥珀分隔线（未着色瓷砖）、摘要行描边 |
| `--color-text-primary`（:17） | `#263126` | AppColors.textPrimary（`Mobile/mobile_app/lib/core/theme/app_colors.dart:27`） | 主文字 |
| `--color-text-secondary`（:18） | `#617061` | AppColors.textSecondary（`Mobile/mobile_app/lib/core/theme/app_colors.dart:28`） | 次文字、迷你行（未着色瓷砖） |
| `--color-text-tertiary`（:19） | `#8A948A` | **无对应常量** | 原型里只用于告警中心摘要行右侧的说明小字，属原型注释，不进实现 |
| `--color-success`（:20） | `#4C9A5F` | AppColors.success（`Mobile/mobile_app/lib/core/theme/app_colors.dart:30`） | 围栏页签「在养」瓷砖的副标「全部已定位」 |
| `--color-success-soft`（:21） | `#E4F3E8` | AppColors.successSoft（`Mobile/mobile_app/lib/core/theme/app_colors.dart:32`） | 站点状态标签（既有，不改） |
| `--color-success-strong`（:22） | `#2F7D44` | AppColors.successStrong（`Mobile/mobile_app/lib/core/theme/app_colors.dart:31`） | 同上 |
| `--color-warning`（:23） | `#D28A2D` | AppColors.warning（`Mobile/mobile_app/lib/core/theme/app_colors.dart:33`） | 既有元素，不改 |
| `--color-warning-strong`（:24） | `#B36A16` | AppColors.warningStrong（`Mobile/mobile_app/lib/core/theme/app_colors.dart:34`） | 琥珀分隔行文字（未着色瓷砖）、出场入口的圆点与数字、站点卡告警胶囊的字 |
| `--color-warning-soft`（:25） | `#FFF2DE` | AppColors.warningSoft（`Mobile/mobile_app/lib/core/theme/app_colors.dart:35`） | 站点卡告警胶囊的底 |
| `--color-danger`（:26） | `#C2564B` | AppColors.danger（`Mobile/mobile_app/lib/core/theme/app_colors.dart:36`） | 两处角标、区域行徽标、摘要行未读数、概览小节标题红竖条 |
| `--color-danger-strong`（:27） | `#B3352C` | AppColors.dangerStrong（`Mobile/mobile_app/lib/core/theme/app_colors.dart:37`） | 既有元素，不改 |
| `--color-danger-soft`（:28） | `#FBE8E6` | AppColors.dangerSoft（`Mobile/mobile_app/lib/core/theme/app_colors.dart:38`） | 区域行徽标的底（半透明）、既有标签 |
| `--color-info`（:29） | `#4A7F9D` | AppColors.info（`Mobile/mobile_app/lib/core/theme/app_colors.dart:39`） | 告警中心“持续观察”桶（不改） |
| `--color-hero-g1` / g2 / g3（:30–:32） | `#1C3F25` / `#2F6B3B` / `#3E7F4C` | AppColors.heroG1 / heroG2 / heroG3（`Mobile/mobile_app/lib/core/theme/app_colors.dart:14` 起） | 概览顶部统计条；绿色瓷砖 = heroG2 → heroG3 |
| `--color-map-green`（:39） | `#DCE8D5` | AppColors.mapGreen（`Mobile/mobile_app/lib/core/theme/app_colors.dart:61`） | 原型地图占位，不进实现 |
| `--color-map-bg`（:37）/ `--color-map-road`（:38）/ `--color-shadow`（:40）/ `--font-sans`（:53） | — | 不映射 | 地图、手机框、页面底色的展示脚手架；字体用平台默认 |
| `--shadow-card`（:52） | `0 3px 10px rgba(0,0,0,.10)` | 瓷砖彩色态的内联投影（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:44`，模糊 10、纵向偏移 3、黑 10%，现状已一致） | **不要映射到 AppShadows.card**——那是另一组更浅的卡片投影 |
| `--space-xs` … `--space-xl`（:43–:47） | 4 / 8 / 12 / 16 / 24 | AppSpacing.xs … xl（`Mobile/mobile_app/lib/core/theme/app_spacing.dart:4` 起） | 瓷砖内边距；迷你行间距 1、图例上距 6、出场行上距 7 是数值常量 |
| `--radius-sm` / md / lg / pill（:48–:51） | 8 / 12 / 16 / 999 | AppRadius.sm / md / lg / pill 及 smAll / mdAll / lgAll / pillAll（`Mobile/mobile_app/lib/core/theme/app_radius.dart:8` 起） | 瓷砖圆角 12、胶囊 999；出场行圆角 10 是数值常量 |

说明：为覆盖站点状态标签，原型 `:root` 补了 success-soft 与 success-strong 两个**既有**常量（:21、:22），不是新色。

### 1.3 组件级数值（本次改动的组件；“现状”列为改动前的实现值）

**A. 瓷砖**（共享组件；概览三块、围栏页签三块共用）

| # | 属性 | 原型值（CSS 行号） | 现状实现 | 落点 |
|---|---|---|---|---|
| A-1 | 高度 | 76（:239） | 无固定高度，行内等高取最高一块（`Mobile/mobile_app/lib/features/pages/ranch_page.dart:1794`、`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_fence_tab.dart:155`） | T9：最小高度 76，行内仍等高 |
| A-2 | 内边距 | 8 × 10（:239） | 10 × 9（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:63`） | T9 |
| A-3 | 圆角 | 12（:239） | 12（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:40`） | 不变 |
| A-4 | 首行标签 | 12 号 / w700 / 字距 0.3 / 行高 1.2（:253） | 9 号 / w600 / 字距 0.3（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:70`），单独一行 | T9 |
| A-5 | 大数字 | 18 号 / w800 / 行高 1，首行右对齐，与标签间距 4（:254） | 19 号 / w800 / 行高 1.15，纵排第二行（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:79`） | T9 |
| A-6 | 构成迷你行 | 8 号 / 行高 1.4 / 不换行，行距 1，数字 w800、与标签间距 6（:255–:263） | 副标单行，8 号 / 行高 1.3（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:87`） | T9 |
| A-7 | 琥珀分隔行 | 上边线 1：彩色瓷砖为白 35%、未着色为描边色；文字彩色为 `#FFE0A3`、未着色为 warning-strong（:275–:281）；与上一行间距 2 = 列表间距 1（:256）+ 上外边距 1（:276），其后依次为分隔线 1、内边距 1 | 无 | T9；仅设备瓷砖有待现场处理时出现（间距 2026-12-26 按实测更正） |
| A-11 | 彩色态描边 | 保留 1px 透明描边（:242、:245），内容区距左 11、距上 9，与未着色瓷砖一致 | T9 首版彩色态没有描边（内容区距左 10、距上 8） | 2026-12-26 修正 |
| A-8 | 未着色底 | surface-muted + 描边（:239–:241） | AppColors.surface + 描边（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:49`） | T9：改为 surfaceMuted（spec §5.4“0 为 muted 底+描边”） |
| A-9 | 未读角标 | 不显示 | 概览与围栏页签两处调用传入未读数（`Mobile/mobile_app/lib/features/pages/ranch_page.dart:1809`） | T8：不再传入 |
| A-10 | 彩色态投影 | shadow-card | 同值（`Mobile/mobile_app/lib/features/ranch/presentation/widgets/ranch_summary_tile.dart:44`） | 不变 |

**B. 概览页其它**

| 元素 | 原型值（CSS 行号） | 现状实现 | 落点 |
|---|---|---|---|
| 图例行 | 样式表里有（:284–:288），但方案 C 的渲染脚本把它隐藏（:1146），定稿截图均无图例 | T9 首版恒显示 | **不实现**；2026-12-26 移除并删除文案键 |
| 出场入口行 | 上距 7；圆角 10；内边距 7 × 10；白底、1px 描边、投影 0 1 3 rgba(38,49,38,.05)；圆点 6 warning-strong；标签 11 号 / w800；数字 14 号 / w800 warning-strong；副标 9 号 text-secondary，文案为副标加后缀“点进告警中心”（英文 tap to view，:1075）；右侧尖括号 13 号 text-secondary（:319–:330） | 无 | T9；仅出场大于 0 时显示（副标后缀 2026-12-26 按实测补上） |
| 小节标题行 | 红竖条 3 × 11、与标题间距 6、标题 12 号 / w800、右侧 10 号（:221–:227） | 已有，但数值是 3 × 10、间距 5、11 号 / w700、9 号——与本表写的原型值不符 | T9 首版只换了文案；2026-12-26 补正为原型值 |

**C. 告警中心**

| 元素 | 原型值（CSS 行号） | 现状实现 | 落点 |
|---|---|---|---|
| 摘要行 | 白底、1px 描边、圆角 12、内边距 8 × 12、下距 9；文字 11 号 text-secondary；当前告警数 15 号 / w800 主色；未读数 15 号 / w800 danger，未读为 0 时不透明度 0.55（:345–:352） | 无 | T10 |
| “待现场处理”标签 | 8 号 / w700、内边距 2 × 6、圆角 4（:389–:391）——近似画法 | 沿用条目现有标签方法（内边距 5 × 2、圆角 5、7.5 号字，`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:582`） | T10；以现有标签方法为准，不新增令牌 |
| 分桶卡 | 不改 | 两处内联渐变（`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:142`、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_workbench_view.dart:153`） | T9：换成 AppColors 令牌，值不变 |

**D. 站点卡「告警 {n}」胶囊**（站点管理页）

| 元素 | 原型值（CSS 行号） | 现状实现 | 落点 |
|---|---|---|---|
| 胶囊本体 | 不改 | 内边距 7 × 2、胶囊圆角、warning-soft 底 warning-strong 字（`Mobile/mobile_app/lib/features/ranch/presentation/site_management/widgets/site_cards.dart:519`、`Mobile/mobile_app/lib/features/ranch/presentation/site_management/widgets/site_cards.dart:521`） | T9 |
| 尾随右尖括号 | 字符 ›、12 号、与胶囊文字同色、左距 1（:459） | 无 | T9；胶囊只在 n 大于 0 时渲染，渲染即带尖括号 |

**E. 比对时排除的既有元素**：底部导航角标（:310）、页签角标（:193）、站点分组卡与区域行徽标、站点管理页的说明卡与删除约束文字、地图与手机框。

---

## 第二部分　原型基线截图 → 实现任务

截图在 `docs/prototypes/` 下、与本原型同名的后缀文件（2 倍像素密度，视口宽 390 逻辑像素）。

| 截图后缀 | 画面与状态 | 对应实现 | 任务 |
|---|---|---|---|
| -C.png | 概览屏，当前态 | 牧场页概览“当前告警”段与三色瓷砖 | T9 |
| -C-allread / -C-needs / -C-presence / -C-fence0 / -C-health | 概览屏五个演示态（全部已读 / 待现场处理 / 出场 / 围栏解除 / 健康） | 同上；待现场处理态含设备瓷砖琥珀行，出场态含出场入口行 | T9 |
| -C-en.png 与 -C-en-needs / -C-en-health / -C-en-presence | 概览屏，英文 | 同上 | T9 |
| -C-fencetab.png / -C-fencetab-fence0.png | 围栏页签 + 站点管理页，当前态 / 围栏解除态 | 围栏页签「告警」瓷砖与区域行徽标；站点管理页站点卡胶囊 | T9 |
| -C-fencetab-en.png / -C-fencetab-en-fence0.png | 同上，英文 | 同上 | T9 |
| 告警中心屏（页面第二屏，随上述各状态一起变化） | 摘要行、分桶未读角标、“待现场处理”标签条目 | 告警中心非紧凑模式 | T10 |

深链：原型地址后加 #C-ft 只显示围栏页签与站点管理页两屏；加 #C-ft-en、#C-ft-fence0、#C-ft-en-fence0 切语言与状态。

---

## 第三部分　保真验证步骤（按 prototype-to-flutter-fidelity 的三阶段）

1. **阶段一　令牌提取（已完成）**：提取脚本对原型跑出原始表，加上本文档的人工映射。编码时不得凭记忆写颜色、间距、圆角、字号，一律查本表；表里没有的值先回原型 CSS 取。
2. **阶段二　原型基线截图（已完成）**：第二部分的清单。
3. **阶段三　截图比对**（T9、T10 每个任务完成后各跑一次；T12 部署 dev 后再跑一次）：
   1. flutter build web，以 390 逻辑宽打开实现页面，按基线的状态逐个截图；
   2. 与基线并排比对，逐项过检查清单——背景色、文字层级、间距、颜色令牌、描边与圆角、投影、图标、布局结构、标签样式、390 宽不溢出——至少 5 项通过；
   3. 比对脚本 compare_screenshots.py 输出相似度，整体不低于 85%；
   4. 有可见差异当场修，修完重拍；不过不进下一个任务。
4. **skill 的可用性**：该 skill 装在 Codex 的技能目录，本环境的技能清单里没有它，不能经技能机制调用；以上按它的 SKILL.md 手工执行，两个脚本直接运行。11 月围栏草图功能也是这样处理的（本目录的 2026-11-11 令牌映射文档）。

---

## 第四部分　覆盖与待确认

- **覆盖**：概览三色瓷砖（含琥珀分隔行）、小节标题行、出场入口行、告警中心摘要行与“待现场处理”标签、围栏页签「告警」瓷砖、站点卡「告警 {n}」胶囊。
- **不在本次改动内、比对时排除**：地图、手机框、页面说明卡、底部导航样式、站点分组卡内部。
- **待用户确认（plan T0 门禁）**：原型的围栏页签与站点管理页两屏（截图 -C-fencetab 与 -C-fencetab-en）、本表。
