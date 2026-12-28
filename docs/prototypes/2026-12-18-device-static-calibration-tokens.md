# 设备静态定位校准 · 设计令牌与视觉规格（Task 0 产物）

> **来源原型**：`docs/prototypes/2026-12-18-device-static-calibration-prototype.html`（2026-12-18 · 议题 #141 产品化 · 双端 M0–M4 / W1–W2）
> **流程位置**：feature 流程第 2 步输入——spec 阶段令牌锁定的蓝本 + 编码阶段 prototype-to-flutter-fidelity 的保真对照。
> **文案纪律声明**：本文档所有中英文界面文案均为**原型稿草稿值（规格用语，非界面文案）**，尚未进入 `app_zh.arb` / `app_en.arb`；实现正本以落键后的 arb 为准。
> **判定图例**：✅ 沿用既有令牌 ｜ ⚠️ 语义对应但数值不同（决策项）｜ 🆕 新增令牌（项目现状无对应）｜ ❓ 需 spec 阶段裁决。

---

## 一、令牌 → Flutter theme 映射表

### 1.0 现状主题文件与总体判定

项目现有主题（`Mobile/mobile_app/lib/core/theme/`，全部先读核实）：

| 文件 | 内容 | 与本原型关系 |
| --- | --- | --- |
| `app_colors.dart` | `AppColors` 静态色板（暖绿系 #2F6B3B 主色 + feature 追加先例：`heroG1..G3`、`fever`、`drinking` 等） | 色板色系不同，见 1.1 |
| `app_radius.dart` | `AppRadius` sm=8 / md=12 / lg=16 / pill=999 | sm/md 与原型不一致 |
| `app_spacing.dart` | `AppSpacing` 4/8/12/16/24/32 | 与原型完全一致 |
| `app_shadows.dart` | `AppShadows.card / elev / dock`（镜像旧原型） | 结构对应、alpha 微差 |
| `app_typography.dart` | `AppTypography.build()` 仅调色/字重/行高，**无像素字号常量** | 原型字号多数非 Material 标准值 |
| `app_theme.dart` | `AppTheme.light()`：ColorScheme + Card/Input/ElevatedButton/Chip 主题 | 见 1.6 |

**总体判定**：本原型采用冷绿色板（主色 #2E7D32），与全局暖绿色板（#2F6B3B，scaffold 暖白底 #F8F6F0）**不是同一色系**。按项目先例（`heroG*`、`fever`、`drinking` 均以 feature 令牌追加进 `AppColors`，不动全局 ColorScheme），本 feature 的色彩令牌建议**新增 feature 局部常量**（`calibration` 前缀或独立 `CalibrationPalette`），间距沿用全局，圆角/阴影/字号的差异列为决策项 D1–D5（见 §四）。**禁止为单 feature 修改全局 `AppTheme.light()`**。

### 1.1 色彩令牌（17 个）

| CSS 令牌 | 原型值 | Flutter 落点建议 | 判定 | 语义用途（原型实际用法） |
| --- | --- | --- | --- | --- |
| `--color-primary` | `#2E7D32` | `ColorScheme.primary` 语义位；feature 局部常量（如 `calibrationPrimary`） | ⚠️ 决策 D1 | 主操作按钮（M1 开始会话 / M3 应用 / M4 保存）、进度环进度弧（M2）、对比卡箭头与新值（M3）、滑杆 fill/knob 边（M4）、条图冷色边（W2）、Web 导航高亮（W1/W2） |
| `--color-primary-weak` | `#E8F5E9` | feature 局部常量（`calibrationPrimaryWeak`） | ⚠️ 决策 D1 | 条图常规柱底色（W2）、M0 头像圆底 |
| `--color-on-primary` | `#FFFFFF` | `Colors.white` | ✅ 沿用（`ColorScheme.onPrimary` 已是白） | 主按钮文字 |
| `--color-surface` | `#FFFFFF`（卡片面） | **语义翻转注意**：对应现有 `AppColors.surfaceAlt`（白卡面） | ⚠️ 决策 D1 | 卡片背景、appbar/topbar/表格底 |
| `--color-surface-alt` | `#F5F7F5`（次级面/分区底） | 对应现有 `AppColors.surface` 的角色（scaffold/body 背景），值不同 | ⚠️ 决策 D1 | M0–M4 body 背景、W1 桌面框底、表头底 |
| `--color-outline` | `#DDE3DD` | feature 局部常量（对应角色 `AppColors.border` #D7D2C6 值不同） | ⚠️ 决策 D1 | 分隔线/卡片边/滑杆轨道/进度环底弧 |
| `--color-text` | `#1C231C` | 对应角色 `AppColors.textPrimary` #263126，值不同 | ⚠️ 决策 D1 | 主文本 |
| `--color-text-2nd` | `#5C675C` | 对应角色 `AppColors.textSecondary` #617061，值不同 | ⚠️ 决策 D1 | 次级文本（muted） |
| `--color-text-3rd` | `#8A948A` | **无现有对应** → 新增 `calibrationTextTertiary` | 🆕 | 弱文本（tiny）、标尺刻度、th 表头、旧值删除线（M3）、W2 型号基准值 |
| `--color-accent-amber` | `#F59E0B` | 对应角色 `AppColors.warning` #D28A2D，值不同 | ⚠️ 决策 D1 | 进行中/待确认：badge.stale（M0 待标定 / M2 进行中 / W1 建议标定 / W2 帧数不足作废）、标尺暂不告警箭头、W2 包络 E 大数字 |
| `--color-accent-amber-weak` | `#FEF3E2` | 对应角色 `AppColors.warningSoft` #FFF2E2，值不同 | ⚠️ 决策 D1 | badge.stale 底、标尺暂不告警段底、条图 hot 柱底 |
| `--color-danger` | `#D93025` | 对应角色 `AppColors.danger` #C2564B，值不同 | ⚠️ 决策 D1 | 作废/异常：作废横幅边与文字（M2）、放弃按钮（M2）、标尺确认出栏箭头、badge.dead |
| `--color-danger-weak` | `#FDECEA` | 对应角色 `AppColors.dangerSoft` #FBE8E6，值不同 | ⚠️ 决策 D1 | 作废横幅底（M2）、标尺确认出栏段底、badge.dead 底 |
| `--color-info` | `#1A73E8` | 对应角色 `AppColors.info` #4A7F9D，值不同 | ⚠️ 决策 D1 | 锚点：地图锚点 pin/外圈（M2）、图例、badge.model（M1/W1/W2） |
| `--color-info-weak` | `#E8F0FE` | 对应角色 `AppColors.infoSoft` #E7F1F6，值不同 | ⚠️ 决策 D1 | badge.model 底 |
| `--color-ok` | `#2E7D32` | 与 `--color-primary` **同值**——实现共用同一常量，仅语义别名 | ⚠️ 决策 D1 | 成功态：帧群中心描边（M2）、停放窗绿条边（W2，inline 覆盖底色后边框仍走 primary）、badge.session |
| `--color-ok-weak` | `#E8F5E9` | 与 `--color-primary-weak` 同值，同上共用 | ⚠️ 决策 D1 | badge.session 底、W2 停放窗绿条底（inline 覆盖） |

> badge 四变体速查：`session`=ok-weak/ok（绿）、`model`=info-weak/info（蓝）、`stale`=amber-weak/amber（橙）、`dead`=danger-weak/danger（红，**原型 HTML 未实际使用，为作废/失效场景预留**）。

### 1.2 字号令牌（6 个声明 + 内联补充）

`AppTypography` 无像素常量；Material 3 默认 role 值：titleLarge=22 / titleMedium=16 / bodyLarge=16 / bodyMedium=14 / bodySmall=12 / labelLarge=14。

| CSS 令牌 | 原型值 | 原型实际引用点 | Flutter 落点建议 | 判定 |
| --- | --- | --- | --- | --- |
| `--font-display` | 22px | **仅声明未引用**（注释"页标题"；画面中无 22px 页标题实例） | `titleLarge`（默认即 22） | ✅ 沿用 role |
| `--font-title` | 17px | `.appbar .title`、进度环百分数（17px w700） | 非 Material 值 → feature 局部常量 17 / w600（或靠 `titleMedium` 16，差 1px） | ❓ 决策 D4 |
| `--font-body` | 15px | 仅声明未直接引用（`.btn-outlined`、`.web-topbar` 硬编码同值 15px） | feature 局部常量 15（或 `bodyLarge` 16 / `bodyMedium` 14 二选一） | ❓ 决策 D4 |
| `--font-caption` | 13px | `.muted` | feature 局部常量 13（或 `bodySmall` 12） | ❓ 决策 D4 |
| `--font-metric` | 28px | `.metric`（W2 三层值卡默认值、M1 基准卡 15m、M4 当前阈值） | 新增 feature 局部大数字样式 28 / w700 | 🆕 |
| `--font-metric-unit` | 13px | `.metric .unit`（w500，text-2nd，左间距 2px） | 随 metric 样式内置 unit 子样式 | 🆕 |

**原型内联字号补充**（不走 var，编码时按值提取）：列表行数值 22px（M1）、结果大数字 44px（M3 hero）、对比卡数值 24px（M3）、M4 门槛值 20px、W1 统计卡值 24px、表格强数值 16px（W1/W2 加粗）、表格正文 14px、表头 12px、badge/刻度/图例 11px、tiny 12px、箭头 12px、M0 头像字 26px、作废横幅标题 14px、`.btn-primary` 16px。

### 1.3 间距令牌（6 个）

| CSS 令牌 | 原型值 | Flutter 落点 | 判定 |
| --- | --- | --- | --- |
| `--space-xs` | 4px | `AppSpacing.xs` | ✅ 完全一致，沿用 |
| `--space-s` | 8px | `AppSpacing.sm` | ✅ 沿用 |
| `--space-m` | 12px | `AppSpacing.md` | ✅ 沿用 |
| `--space-l` | 16px | `AppSpacing.lg` | ✅ 沿用 |
| `--space-xl` | 24px | `AppSpacing.xl` | ✅ 沿用 |
| `--space-2xl` | 32px | `AppSpacing.xxl` | ✅ 沿用 |

### 1.4 圆角令牌（4 个）

| CSS 令牌 | 原型值 | Flutter 落点 | 判定 |
| --- | --- | --- | --- |
| `--radius-s` | 6px | `AppRadius.sm`=8，差 2px | ❓ 决策 D2（图例、W1 桌面框 label 用） |
| `--radius-m` | 10px | `AppRadius.md`=12，差 2px | ❓ 决策 D2（地图、滑杆条图容器、stat-card、表格） |
| `--radius-l` | 16px | `AppRadius.lg`=16；`CardTheme` shape 亦为 16 | ✅ 沿用 |
| `--radius-pill` | 999px | `AppRadius.pill`=999 | ✅ 沿用 |

### 1.5 阴影令牌（2 个）

| CSS 令牌 | 原型值 | Flutter 落点 | 判定 |
| --- | --- | --- | --- |
| `--shadow-card` | `0 1px 3px rgba(28,35,28,.08), 0 1px 2px rgba(28,35,28,.05)` | `AppShadows.card`（结构同：两层 0/1px/3+2blur；基底色 textPrimary #263126、alpha .06/.04） | ❓ 决策 D3（alpha 微差） |
| `--shadow-float` | `0 4px 16px rgba(28,35,28,.14)` | `AppShadows.elev`（结构同 0/4px/16blur；alpha .12） | ❓ 决策 D3（用于锚点 pin 浮起、原型手机框） |

### 1.6 其他 ThemeData 落点

| 主题面 | 原型事实 | 落点与判定 |
| --- | --- | --- |
| CardTheme | `.card`：白底、radius 16、padding 16、gap 12、shadow-card；另有 `padding:0` 变体（M0 列表卡、M2 地图卡）与 danger 变体（M2 横幅，见 §2.6） | ✅ 沿用全局 CardTheme（radius 16 一致）；gap 12 组件内自行排；danger 变体组件内覆写，不改全局 |
| InputDecorationTheme | **M0–M4 / W1–W2 无任何 TextField**；唯一输入类控件是 GuardrailSlider | 本 feature 不触 InputDecoration；滑杆走自定义组件（§2.9），不套 Material `Slider` 默认外观 |
| ElevatedButtonTheme | `.btn-primary` 是**胶囊形**（pill 999、padding 14/24、16px w600）；全局是 radius 14 圆角矩形 | ❓ 决策 D4 附带：feature 内按钮按原型用 pill 形状局部覆写，不改全局 |
| OutlinedButton | `.btn-outlined`：1.5px 边、pill、padding 12/24、15px w600；danger 变体边/字均 danger（M2 放弃） | 同上，feature 局部样式 |
| AppBarTheme | `.appbar`：高 56、白底、底部 1px outline 分隔、padding 0 16、返回符 20px、标题 17px w600 | 高度 56 与全局 AppBar 一致；底部 1px 分隔线 feature 内用 BottomBorder/Container 实现 |
| Scaffold 背景 | M0–M4 body 底 = `--color-surface-alt` #F5F7F5（冷灰）vs 全局 scaffold = #F8F6F0（暖白） | ⚠️ 并入决策 D1 |
| Web 端载体 | `.desktop` max-width 1180、radius 16、1px outline 边、shadow-card；`.phone` 390×844 边框 8 radius 28 为原型演示载体 | 载体规格不进 App；Flutter Web 共用同一 arb（W1/W2 键落同一 `app_*.arb`） |

---

## 二、组件视觉规格清单

> 全部数值自原型 CSS/内联样式实际提取；"状态"列覆盖任务要求的正常 / 进行中 / 作废 / 失效标灰四态。

### 2.1 公共基底（多画面复用，先行锁定）

| 项 | 规格（原型 CSS） |
| --- | --- |
| 卡片 `.card` | 白底；radius 16；padding 16；内部纵向 gap 12；shadow-card。变体：`padding:0`（列表卡/地图卡）；M2 作废横幅改底/边（见 2.6） |
| 分隔 `.divider` | 高 1px，`--color-outline` |
| appbar | 高 56；白底；底边 1px outline；padding 0 16；gap 12；返回符 20px；标题 17px w600（--font-title） |
| 主按钮 `.btn-primary` | 底 primary、字 on-primary；pill；padding 14px 24px；字号 16px w600；居中 |
| 描边按钮 `.btn-outlined` | 1.5px primary 边、primary 字、白底；pill；padding 12px 24px；15px w600；danger 变体=边/字换 danger（M2 放弃按钮） |
| 徽标 `.badge` | 11px w600；padding 2px 8px；pill；内部 gap 4；四变体色见 §1.1 速查 |
| Web 顶栏 `.web-topbar` | 高 60；白底；底边 1px outline；gap 24；padding 0 32；字 15px；brand 16px w700；`nav-active` primary 色 + 2.5px primary 底边（padding-bottom 18 / margin-bottom -20 实现下沿贴合） |
| muted / tiny | muted=13px text-2nd；tiny=12px text-3rd |

### 2.2 CalibrationEntryTile（M0 · 「我的」页入口行）

- **令牌**：outline（行分隔）、badge.stale 色（amber-weak/amber）、text 主/次级。
- **尺寸**：整卡 `padding:0` 的 card 内行，每行 padding 16（--space-l）、横向 space-between、行间 1px outline 分隔；行内图标与文字 gap 10px（内联）；右侧箭头字符用 tiny（12px text-3rd）。
- **内容结构**：左侧 📍 图标 + 标题（w600，原型未标字号 → 浏览器默认 16px）；右侧 badge stale 文本 + › 箭头。
- **状态**：入口徽标用 stale（amber）= 有设备待标定的**提醒态**；无待标定时徽标不显示或换 badge.session（正常态，实现裁决）。
- **备注**：📍/🔔/🐄 为原型 emoji 占位，实现换 Material Icons；头像块 64×64 圆形、底 primary-weak、字 26px w700 primary（首字符取用户名，动态数据）。

### 2.3 ModelBaselineCard（M1 · 型号静态误差基准卡）

- **令牌**：surface 卡面、metric（28px w700）、unit（13px w500 text-2nd）、badge.model（info-weak/info）、muted/tiny、divider。
- **尺寸**：标准 card（padding 16 / gap 12 / radius 16 / shadow-card）；标题行 space-between，左列内 gap 2px（内联）；metric 与 badge 同行 gap 6px（内联）；下接 1px divider 后 tiny 说明。
- **状态**：唯一态（型号基准兜底，badge.model 蓝色）；设备逐台标定后覆盖此值。

### 2.4 DeviceCalibrationListRow（M1 · 我的设备行 ×N）

- **令牌**：badge.session（ok-weak/ok）或 badge.model；metric 内联 22px；muted；divider 行分隔。
- **尺寸**：card 内行，标题列 gap 2px、右列右对齐 gap 2px（内联）；数值 22px w700 + unit 13px；行间 1px divider。
- **状态三态**：
  1. **会话标定（正常）**：badge.session 绿 + 个体误差值；
  2. **型号基准（未标定）**：badge.model 蓝 + 基准值，muted 文案标注"从未标定"；
  3. **排序**：按误差从小到大（muted 排序说明，列表逻辑非视觉态）。
- **失效标灰**：本组件无灰态；"作废"语义只在 W2 会话历史表（2.10）与 M2 横幅出现。

### 2.5 AnchorMap（M2 · 标定地图）

- **令牌**：info（锚点）、primary/ok（设备帧系）、outline（外边）、shadow-float（pin 浮起）、radius-m（10px）。
- **尺寸**：容器高 **300px**、radius 10、1px outline 边、overflow 裁切；网格底纹=双向 repeating-linear-gradient，周期 40px（39px 底 `#E9EFE9` + 1px 线 `#DEE7DE`，非令牌色，实现取近似或入 feature 常量）。
- **元素**（定位示例取 M2 实例）：
  - 锚点 pin：18×18 圆、底 info、3px 白边、外圈 `0 0 0 2px info` + shadow-float；位置 50%/46%。
  - 看护圈 `--anchor-ring`：**190×190** 圆（代表 50 m 半径）、2px dashed `rgba(26,115,232,.5)`、填充 `rgba(26,115,232,.06)`；与 pin 同心。
  - 帧群中心：12×12 圆、透明底、3px ok 描边（示例 51.2%/47.5%）。
  - 设备帧点：7×7 圆、`rgba(46,125,50,.75)`（示例 10 个散布点）。
  - 图例：左下 left/bottom 12px；白底 `rgba(255,255,255,.94)`；radius 6；padding 8px 10px；纵向 gap 4；字号 11px text-2nd；图例圆点 8×8（margin-right 5）。
- **状态**：进行中常态=中心在圈内（示例文案）；离圈即触发自动作废（文案见 §3 M2），地图无独立作废视觉态（作废即退出本画面）。

### 2.6 AbortWarningBanner（M2 · 离圈作废预警横幅）

- **令牌**：danger / danger-weak；radius 16（继承 card）。
- **尺寸**：card 变体——底 danger-weak、1px danger 边、padding 16、纵向 gap 6（内联覆盖 card 默认 gap 12）；标题 14px w600 danger（⚠ 前缀）；副行 tiny 12px danger。
- **状态**：唯一告警常态；"上次检测：10 秒前 · 位置正常"为动态副行。

### 2.7 SessionProgressRing（M2 · 采集进度环）

- **令牌**：outline（底弧）、primary（进度弧）、title 字号档（17px w700）。
- **尺寸**：整体 **92×92**；SVG r=40、stroke **8**、`stroke-linecap: round`、旋转 -90°；周长 2π×40≈251，示例 `dasharray "176 251"` = 70%；中心百分数 17px w700 居中。
- **实现建议**：Flutter 用 `CustomPainter` 或 `CircularProgressIndicator` 定值绘制；底弧 outline、进度弧 primary。
- **状态**：进行中=primary 弧随帧数增长；本画面无失败态（失败走作废横幅/退出）。

### 2.8 BeforeAfterCompare（M3 · 新旧 E 对比卡）

- **令牌**：text-3rd（旧值+删除线）、primary（箭头与新值）、metric 档、muted、divider、tiny。
- **尺寸**：三列布局——旧值列 flex:1 居中（内 gap 2）、箭头 22px primary、新值列 flex:1 居中（内 gap 2）；数值 24px w700（unit 13px）；旧值 24px text-3rd + `line-through`；下接 divider + tiny 长说明。
- **状态**：失效标灰范例——旧值用 text-3rd + 删除线表达"被取代"；新值 primary 表达生效值。

### 2.9 ThresholdRuler（M3 判定可视化 / M4 灵敏度预览 共用）

- **令牌**：amber-weak + amber（暂不告警段）、danger-weak + danger（确认出栏段）、text-3rd（刻度）、radius-pill（bar 圆角）。
- **尺寸**：容器高 **64px**；bar 绝对定位 top 26、高 **12**、全宽 pill 圆角、内部 flex 分段；seg-hold=底 amber-weak + 1px amber 边；seg-open=底 danger-weak + 1px danger 边（border-left 无，两段拼接）；刻度竖线 tickmark=top 22、宽 2、高 20、text-3rd；刻度字 tick=top 42、11px、text-3rd、水平居中锚点；判定文案 arrow=top 0、12px w600、按段取色（amber/danger）。
- **M3 实例参数**：hold 20% / open 80%；tickmark 与数值 9.9 m @20%；"围栏边"@2%；"50 m 缓冲带外"@60%；amber 文案@24%；danger 文案@66%。
- **M4 实例参数**：hold 25% / open 75%；12.4 m @25%；短文案 amber@29%、danger@69%。
- **状态**：两段式即状态本体——**暂不告警（amber，正常波动）** / **确认出栏（danger，告警）**；无灰态。

### 2.10 GuardrailSlider（M4 · 护栏内调节滑杆）

- **令牌**：outline（轨道）、primary（fill/knob 边）、text-3rd（护栏虚线）、shadow-card（knob）、tiny（两端标签）。
- **尺寸**：轨道高 **10px**、pill 圆角、底 outline；fill 高 100%、primary、左起 pill 圆角；**knob 26×26** 圆、白底、3px primary 边、shadow-card、垂直居中（示例 50%）；护栏 guard=宽 **3**、高 **22**、top -6、text-3rd 竖虚线（`repeating-linear-gradient 180deg：3px 实 + 3px 空`）、位于轨道两端（left:0 / right:0）；布局上下 margin 16 / 24（内联）。
- **两端标签**：tiny 12px——"4.95 m（更灵敏）" / "19.8 m（更安静）"（= 标定值 ×0.5 / ×2.0）。
- **状态**：护栏内可调（正常）；越界提交触发 `error.thresholdOutOfGuardrail`（§3.8）；30 天内可改回（文案）。

### 2.11 fleet 表（W1 设备总览表 / W2 会话历史表 共用）

- **令牌**：surface（表底）、surface-alt（表头底）、outline（行分隔/内嵌表边）、radius-m（10px）、shadow-card、text-3rd（th）、muted、badge 四变体。
- **尺寸**：全宽、collapse 合边、整体 radius 10 + overflow 裁切 + shadow-card、字号 **14px**；th=左对齐、12px w600 text-3rd、padding **12px 16px**、底边 1px outline；td=padding **13px 16px**、底边 1px outline；末行 td 无底边。
- **内嵌变体**（W2 历史表在 stat-card 内）：shadow 移除（`box-shadow:none`）+ 改 1px outline 外边。
- **强数值**：td 内加粗值 16px（静态 E 列）。
- **W1 列**：设备 / 静态 E（生效） / 来源 / 包络 E（诊断） / 上次标定 / 健康度 / 操作（详情›）。
- **W2 历史列**：时间 / 标定点 / 帧数 / 时长 / 结果 P90 / 状态。
- **状态四态落位**：
  - 正常 → badge.session（"正常"、"已应用"）；
  - 建议标定 → badge.stale（amber，"建议标定"）；
  - 作废 → badge.stale（amber，"帧数不足作废"；**注意原型作废用的是 stale 而非 dead**）；
  - 失效标灰 → 包络 E 不足时 muted 灰（"—（休息窗不足）"）、上次标定"从未"用 muted；
  - badge.dead（danger-weak/danger）原型 HTML 未使用，为离圈自动作废等场景**预留**。

### 2.12 三层值卡（W2 stat-card ×3；W1 统计卡 ×3 同基底）

- **令牌**：surface、radius-m（10）、padding 16、shadow-card；metric（28px w700，W1 内联改 24px）+ unit；muted 标签；tiny 脚注；W2 纵排 gap 8（col）。
- **W2 三层语义与配色**：
  1. 静态 E（引擎生效）——默认 text 色（9.9 m）；脚注护栏范围；
  2. 包络 E（诊断）——值 **amber 色**（39.5 m，示警但非错误）；脚注"含栏内真实走动 · 不进引擎"；
  3. 型号基准——值 **text-3rd 灰色**（15 m，兜底/降级语义，失效标灰范例）。
- **W1 三卡**：已会话标定设备（2/3）、使用型号基准（1）、标定点（1 处）；值 24px，标签 muted、脚注 tiny。
- **状态**：值色即状态——text=生效、amber=诊断警示、text-3rd=兜底灰。

### 2.13 窗口分布条图（W2 · 30 天休息窗散布）

- **令牌**：primary-weak + primary（常规柱冷绿）、amber-weak + amber（hot 柱）、ok-weak（停放窗绿柱底，内联覆盖、**边框仍为 primary**）。
- **尺寸**：容器高 **90px**、flex 底对齐、gap **5px**；单柱宽 **14px**、顶部圆角 **3px**（3 3 0 0）；示例 25 根：24 根 hot（高 30%–92%）+ 1 根绿柱（高 5%）；与标题行间距 12px（内联 margin-top）。
- **状态语义**：橙柱=佩戴时窗口（含走动，诊断用）；绿柱=停放窗（≈纯传感器误差，会话标定取值来源）；无作废/灰态。

---

## 三、i18n 键清单

### 3.0 键名约定

- **前缀**（承 spec §6）：`calibration*`（会话与总览）、`thresholdOverride*`（预警误差调节）、`qualityLayers*`（静态/包络/基准三层展示与窗口分布）。
- **前端 arb 键名**：项目既有约定为 camelCase 无点号（如 `errorAuthFailed`）。任务/spec 中的点分错误码（`error.calibrationSessionNotFinishable`）是**后端 properties 键**（spec §4"i18n 走 messages_*.properties"）；前端对应键转 camelCase：`errorCalibrationSessionNotFinishable` / `errorThresholdOutOfGuardrail`，值与后端保持同义。
- **占位符**：Flutter arb 用 `{name}` 语法；数值/EUI/相对时间均为运行时参数。徽标数量类可升格为 plural（实现时决定）。
- **复用键**（已核实存在于 `app_zh.arb`，不新增）：`navMine`=我的、`navRanch`=牧场、`navFence`=围栏、`navAlerts`=告警。角色名疑似复用 `mineProfileRole`（实现时核对值）。App 名"智慧畜牧"走应用显示名，不进本 feature。
- **动态数据不进 i18n**：设备名/EUI 后 6 位、误差数值、农场名、用户名、标定点名称、时间戳。

### 3.1 M0 · 入口（我的）

| 键名 | 中文草稿 | 英文草稿 | 备注 |
| --- | --- | --- | --- |
| calibrationEntryTileTitle | 设备定位校准 | Device Location Calibration | 📍 为原型 emoji 占位，实现用 icon |
| calibrationEntryPendingBadge | {count} 台待标定 | {count} to calibrate | count 动态；可升 plural |
| alertNotifySettings | 告警通知设置 | Alert Notification Settings | **非本 feature 引入**：M0 背景菜单项，实现时如已有入口键请复用 |
| mineMyHerd | 我的畜群 | My Herds | 同上，非本 feature 范围 |

复用：navMine（我的）、角色名（mineProfileRole 核对）。"华宽通主牧场"/"Rancher Zhang"为动态数据。

### 3.2 M1 · 校准入口（设备列表）

| 键名 | 中文草稿 | 英文草稿 | 备注 |
| --- | --- | --- | --- |
| calibrationTitle | 设备校准 | Device Calibration | appbar 标题；W1 导航项复用此文案或用 navDeviceCalibration |
| calibrationBaselineCardTitle | 型号静态误差基准 | Model Static-Error Baseline | |
| calibrationBaselineSourceRtk | 厂商 RTK 标定 · {date} | Factory RTK calibration · {date} | |
| calibrationBadgeModel | 型号基准 | Model baseline | badge.model 文案；M1/M2? 无，W1/W2 复用 |
| calibrationBadgeSession | 会话标定 | Session calibrated | badge.session 文案；M1/M3/W1/W2 复用 |
| calibrationBaselineHint | 每台设备独立校准后覆盖此基准。定期把设备放回标定点充电，误差自动刷新。 | Per-device calibration overrides this baseline. Park devices at the calibration point to charge regularly and the error refreshes automatically. | |
| calibrationMyDevicesTitle | 我的设备（{count}） | My devices ({count}) | |
| calibrationSortByError | 按误差从小到大 | Sorted by error, smallest first | |
| calibrationDeviceLastCalibrated | 上次标定：{summary} | Last calibration: {summary} | summary=相对时间+地点（如"昨天 11 楼停放点"），控制器拼装 |
| calibrationNeverCalibrated | 从未标定 · 使用型号基准 | Never calibrated · using model baseline | |
| calibrationStartSessionBtn | 开始新标定会话 | Start new calibration session | 主按钮 |
| calibrationStartSessionHint | 把设备停到固定点，站在旁边，用手机定位即可开始 | Park the device at a fixed spot, stand nearby, and start with your phone's location. | |

### 3.3 M2 · 标定会话进行中

| 键名 | 中文草稿 | 英文草稿 | 备注 |
| --- | --- | --- | --- |
| calibrationSessionTitle | 正在标定 · {name}（{eui}） | Calibrating · {name} ({eui}) | appbar |
| calibrationBadgeInProgress | 进行中 | In progress | badge.stale 语义（amber） |
| calibrationLegendAnchor | 锚点（手机定位） | Anchor (phone location) | 地图图例 |
| calibrationLegendFrame | 设备帧（实时） | Device frames (live) | |
| calibrationLegendCenter | 帧群中心（测量基准） | Frame-group center (measurement basis) | |
| calibrationLegendGuardCircle | 锚点 50 m 看护圈 | Anchor 50 m guard circle | |
| calibrationStatusGood | 采集良好 · 请保持设备不动 | Good collection · keep the device still | |
| calibrationFramesCollected | 已收集 {count} 帧 · 建议至少 {min} 帧 | {count} frames collected · at least {min} recommended | |
| calibrationSessionElapsed | 进行 {elapsed} · 剩余约 {remaining} | Elapsed {elapsed} · about {remaining} left | 时长串控制器拼装 |
| calibrationCenterInRange | 帧群中心距锚点 {distance} — 正常（看护圈内） | Frame-group center is {distance} from the anchor — normal (inside guard circle) | |
| calibrationAbortWarning | ⚠ 若设备离开看护圈，会话自动作废 | ⚠ If the device leaves the guard circle, the session is voided automatically | 作废横幅标题；⚠ 是否保留实现裁决 |
| calibrationLastCheckOk | 上次检测：{time} · 位置正常 | Last check: {time} · position OK | |
| calibrationAbortBtn | 放弃本次标定 | Abandon this calibration | danger 描边按钮 |

### 3.4 M3 · 标定结果

| 键名 | 中文草稿 | 英文草稿 | 备注 |
| --- | --- | --- | --- |
| calibrationResultTitle | 标定完成 · {name}（{eui}） | Calibration complete · {name} ({eui}) | appbar |
| calibrationResultMeasuredLabel | 本次会话测得静态误差（P90） | Static error measured this session (P90) | |
| calibrationResultMetaBadge | 会话标定 · {frames} 帧 · {duration} | Session calibrated · {frames} frames · {duration} | badge.session |
| calibrationCompareTitle | 与前值对比 | Compared with previous value | |
| calibrationCompareOldLabel | 原 E（历史估算） | Old E (historical estimate) | 旧值灰+删除线 |
| calibrationCompareNewLabel | 新 E（本次标定） | New E (this calibration) | 新值 primary |
| calibrationCompareReason | 变化原因：原值把牛在栏内的走动算进了误差；新值只反映设备本身的定位误差。 | Why it changed: the old value counted the animal's in-pen movement as error; the new value reflects only the device's own positioning error. | |
| calibrationAlertImpactTitle | 对出栏告警的影响 | Impact on exit alerts | |
| calibrationRulerFenceEdge | 围栏边 | Fence edge | 标尺刻度 |
| calibrationRulerBufferOutside | 50 m 缓冲带外 | Beyond 50 m buffer | 标尺刻度 |
| calibrationRulerHoldLabel | 暂不告警 · 可能是定位波动 | No alert yet · possible location drift | 标尺 amber 文案 |
| calibrationRulerOpenLabel | 确认出栏 · 发出告警 | Exit confirmed · alert raised | 标尺 danger 文案 |
| calibrationAlertImpactExplain | 设备定位本身有 ±{e} m 的固有误差。牛的位置看似越界不超过 {e} m 时，先不惊动您，等下一帧位置再确认；超过 {e} m 才判定为出栏并告警。相比原来 {old} m 的门槛，真实出栏能提前约 8 倍距离被发现。 | The device's own positioning has an inherent error of about ±{e} m. If an animal seems to cross the fence by no more than {e} m, we hold the alert and wait for the next position to confirm; only beyond {e} m is it judged an exit and alerted. Compared with the previous {old} m threshold, a real exit can be detected about 8x sooner. | 长句多占位 |
| calibrationApplyBtn | 应用本次标定 | Apply this calibration | 主按钮 |
| calibrationSaveOnlyBtn | 仅保存不生效 | Save only (not applied) | 描边按钮 |

### 3.5 M4 · 预警误差调节（thresholdOverride*）

| 键名 | 中文草稿 | 英文草稿 | 备注 |
| --- | --- | --- | --- |
| thresholdOverrideTitle | 预警误差调节 · {name} | Alert Error Tuning · {name} | appbar |
| thresholdOverrideCurrentLabel | 当前生效阈值 | Currently effective threshold | |
| thresholdOverrideBadgeSessionBased | 基于会话标定 | Based on session calibration | badge.session |
| thresholdOverrideRangeHint | 调节范围：{min} – {max} m（标定值 × 0.5 – × 2.0） | Adjustable range: {min} – {max} m (calibrated value × 0.5 – × 2.0) | |
| thresholdOverrideThresholdLabel | 越界告警门槛 | Exit alert threshold | |
| thresholdOverrideLowLabel | {min} m（更灵敏） | {min} m (more sensitive) | 滑杆左端 tiny |
| thresholdOverrideHighLabel | {max} m（更安静） | {max} m (quieter) | 滑杆右端 tiny |
| thresholdOverrideHint | 默认 {default} m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。 | Default is {default} m. Higher means fewer false alerts but later detection; lower detects sooner but may over-alert. Revert any time within 30 days. | |
| thresholdOverridePreviewTitle | 灵敏度预览 | Sensitivity preview | |
| thresholdOverrideRulerHold | 暂不告警 | No alert yet | 预览标尺 amber |
| thresholdOverrideRulerOpen | 出栏告警 | Exit alert | 预览标尺 danger |
| thresholdOverrideSaveBtn | 保存调节 | Save tuning | 主按钮 |

### 3.6 W1 · Web 校准总览

| 键名 | 中文草稿 | 英文草稿 | 备注 |
| --- | --- | --- | --- |
| navDeviceCalibration | 设备校准 | Device Calibration | W1/W2 顶导航项；与 calibrationTitle 同文案，独立成 nav 键 |
| calibrationOverviewCalibratedCard | 已会话标定设备 | Devices session-calibrated | 统计卡 1 标签 |
| calibrationOverviewCalibratedSub | {names} · {place} | {names} · {place} | 动态拼装 |
| calibrationOverviewModelCountCard | 使用型号基准 | Using model baseline | 统计卡 2 标签 |
| calibrationOverviewModelSub | {name}（{eui}）· 建议停放标定 | {name} ({eui}) · parking calibration recommended | |
| calibrationOverviewPointsCard | 标定点 | Calibration points | 统计卡 3 标签 |
| calibrationOverviewPointsValue | {count} 处 | {count} site(s) | |
| calibrationOverviewPointsSub | {place} · 累计 {count} 次会话 | {place} · {count} sessions in total | |
| calibrationColDevice | 设备 | Device | 表头 |
| calibrationColEffectiveE | 静态 E（生效） | Static E (effective) | |
| calibrationColSource | 来源 | Source | |
| calibrationColEnvelopeE | 包络 E（诊断） | Envelope E (diagnostic) | |
| calibrationColLastCalibration | 上次标定 | Last calibration | |
| calibrationColHealth | 健康度 | Health | |
| qualityLayersEnvelopeSuffix | （含栏内走动） | (incl. in-pen movement) | 包络值尾注 |
| qualityLayersEnvelopeInsufficient | —（休息窗不足） | — (insufficient rest windows) | 失效标灰 |
| calibrationNever | 从未 | Never | 上次标定列 |
| calibrationBadgeHealthy | 正常 | Normal | badge.session 健康度 |
| calibrationBadgeRecommend | 建议标定 | Calibration suggested | badge.stale |
| calibrationDetailLink | 详情 › | Details › | 行操作 |
| calibrationStartLink | 发起标定 › | Start calibration › | 行操作 |

复用：navRanch（牧场）、navFence（围栏）、navAlerts（告警）。"畜群"无既有 nav 键 → 草稿 `navHerd`（畜群 / Herds），**非本 feature 引入**，实现时与导航层统一裁决；"分析"与既有 `statsAnalysis`（统计分析）值不同 → 裁决复用或另立。"Rancher Zhang · Owner" 动态。

### 3.7 W2 · Web 设备校准详情（qualityLayers*）

| 键名 | 中文草稿 | 英文草稿 | 备注 |
| --- | --- | --- | --- |
| calibrationBadgeSessionActive | 会话标定生效中 | Session calibration active | topbar 徽标 |
| qualityLayersStaticELabel | 静态 E（引擎生效） | Static E (engine-effective) | 三层卡 1 |
| qualityLayersStaticEFootnote | 护栏可调 {min} – {max} m · 当前默认 | Guardrail range {min} – {max} m · currently default | |
| qualityLayersEnvelopeLabel | 包络 E（诊断 · median 窗 P90） | Envelope E (diagnostic · median-window P90) | 三层卡 2；值 amber |
| qualityLayersEnvelopeFootnote | 含栏内真实走动 · 不进引擎 | Real in-pen movement included · not fed to the engine | |
| qualityLayersBaselineLabel | 型号基准 | Model baseline | 三层卡 3；值灰。与 calibrationBadgeModel 同文案异键（徽标 vs 卡标题场景），实现可合并裁决 |
| qualityLayersBaselineFootnote | 厂商 RTK 标定 · 兜底值 | Factory RTK calibration · fallback | |
| qualityLayersDistTitle | 30 天休息窗散布分布（每窗 P90） | 30-day rest-window spread (P90 per window) | 条图卡标题 |
| qualityLayersDistSummary | {count} 窗 · 中位 {median} m · 停放窗 {min} m 以绿显示 | {count} windows · median {median} m · parking windows ({min} m) in green | |
| qualityLayersDistExplain | 绿条（{date} 停放窗）≈ 纯传感器误差 — 会话标定即取此类窗口。橙条为佩戴时窗口（含走动），仅供诊断。 | Green bars ({date} parking window) ≈ pure sensor error — session calibration uses this window type. Orange bars are worn-time windows (incl. movement), for diagnosis only. | |
| calibrationHistoryTitle | 标定会话历史 | Calibration session history | |
| calibrationHistoryColTime | 时间 | Time | |
| calibrationHistoryColPoint | 标定点 | Calibration point | |
| calibrationHistoryColFrames | 帧数 | Frames | |
| calibrationHistoryColDuration | 时长 | Duration | |
| calibrationHistoryColP90 | 结果 P90 | Result P90 | |
| calibrationHistoryColStatus | 状态 | Status | |
| calibrationBadgeApplied | 已应用 | Applied | badge.session |
| calibrationBadgeVoidedInsufficient | 帧数不足作废 | Voided · too few frames | badge.stale（作废态） |
| calibrationHistoryInsufficientFrames | 不足 {min} 帧 | Under {min} frames | 结果列灰字 |

### 3.8 错误码文案（spec §4 语义）

| 后端 properties 键 | 前端 arb 键（camelCase 映射） | 中文草稿 | 英文草稿 | 触发语义（spec 原文） |
| --- | --- | --- | --- | --- |
| `error.calibrationSessionNotFinishable` | errorCalibrationSessionNotFinishable | 本次标定会话无法完成：会话不在进行中，或设备已离开看护圈 | This calibration session cannot be finished: it is not in progress, or the device has left the guard circle. | finish 仅限 IN_PROGRESS 且未离圈会话，否则 409 |
| `error.thresholdOutOfGuardrail` | errorThresholdOutOfGuardrail | 告警门槛 {meters} m 超出护栏范围（{min} – {max} m） | Threshold {meters} m is outside the guardrail range ({min} – {max} m). | threshold-override PUT 越界 [0.5×E, 2×E]，400 |

### 3.9 原型内不进 i18n 的文字

| 文字 | 处理 |
| --- | --- |
| 画面标签（M0 · 入口…、W1 · Web…） | 原型画布标注，非界面元素 |
| M0 底部"入口 2：设备详情页 →…（同内容直达 M1）" | 原型导航注释，非界面文案 |
| 顶部 h1 与 note 说明行 | 原型画布标注 |
| 用户名/农场名/设备名/EUI/数值/时间/标定点名（如"11 楼充电点（34 号）"） | 运行时数据 |
| "Rancher Zhang · 牧场主"中的角色词 | 复用既有角色键（mineProfileRole 实现时核对） |
| "智慧畜牧" | 应用显示名，非 arb 键 |
| 单位符号 m | 不本地化 |

---

## 四、数量统计与遗留决策项

### 4.1 统计

- **设计令牌**：35 个（色彩 17、字号 6、间距 6、圆角 4、阴影 2）。
  - ✅ 沿用既有：10 个（间距 6 全部、圆角 lg/pill、on-primary 白、font-display 22=titleLarge）；
  - ⚠️ 语义对应·数值不同（并入决策 D1）：15 个（全部弱色/主色/中性色）；
  - ❓ 决策项：7 个（字号档 title/body/caption 3 个 D4、圆角 sm/md 2 个 D2、阴影 card/float 2 个 D3）；
  - 🆕 无对应需新增：3 个（text-3rd、metric 28、metric-unit 13）。
- **组件规格**：13 段 = 12 个业务组件（任务清单全数）+ 公共基底 1 段（含 card/divider/appbar/双按钮/badge/web-topbar/muted-tiny 8 类）。
- **i18n 草稿键**：97 个 = calibration* 71 + thresholdOverride* 12 + qualityLayers* 11 + error 映射 2 + navDeviceCalibration 1（计入 calibration* 口径则为 72/12/11/2）。
  - 另：复用既有键 4（navMine/navRanch/navFence/navAlerts）+ 待对齐 3（角色 mineProfileRole、navHerd、分析 nav）+ 非本 feature 背景项 2（alertNotifySettings/mineMyHerd）。

### 4.2 遗留决策项（spec 令牌锁定时裁决）

| 编号 | 议题 | 选项与建议 |
| --- | --- | --- |
| D1 | **色系**：原型冷绿系（primary #2E7D32、outline #DDE3DD、amber #F59E0B、danger #D93025、info #1A73E8）vs 全局暖绿系（#2F6B3B/#D7D2C6/#D28A2D/#C2564B/#4A7F9D） | 建议：按 `heroG*`/`fever` 先例在 `AppColors` 追加 calibration 局部色板（含 weak 底与 text-3rd），不动全局 ColorScheme/scaffold；若用户倾向全 App 统一冷色系则属全局改版，另立任务 |
| D2 | 圆角 sm/md：原型 6/10 vs `AppRadius` 8/12 | 建议：feature 内组件直接用局部常量 6/10 保真；或沿用全局 8/12（视觉差 2px） |
| D3 | 阴影 alpha：原型 card .08/.05、float .14 vs `AppShadows` .06/.04、.12 | 建议：沿用全局（结构一致，视觉差微小） |
| D4 | 非标字号 17/15/13 与胶囊按钮 | 建议：feature 局部 TextStyle 常量 + 按钮局部 pill 形状，不改全局 TextTheme/ButtonTheme |
| D5 | badge 作废态用色：原型"帧数不足作废"用 stale（amber）而非 dead；dead 变体未被使用 | 建议：帧数不足=stale（可重试的软作废）、离圈自动作废=dead（硬作废），spec 明确两态边界 |
| D6 | `calibrationBadgeModel`（徽标）与 `qualityLayersBaselineLabel`（卡标题）同文案异键 | 实现时可合并为一键，spec 定稿 |
