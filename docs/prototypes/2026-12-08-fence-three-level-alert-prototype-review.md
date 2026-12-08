# 三级围栏预警高保真原型 评审（P2-T10a）

| 项 | 内容 |
| --- | --- |
| 评审对象 | `docs/prototypes/2026-12-08-fence-three-level-alert-prototype.html`（442 行，提交 `f6df5535` “docs(ui): add three-level fence alert high-fidelity prototype (P2-T10a)”） |
| 分支 / 基线 | `feat/fence-three-level-alert-p2`（worktree `.worktrees/fence-three-level-alert-p2`） |
| 依据 | `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md` v1.3、`docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md` v1.3（P2-T10a :219-222、P2-T10 :224-226、P4-T0 :276-278）、`AGENTS.md` §3 feature 流程第 1 步、`Mobile/AGENTS.md` |
| 评审方式 | 只读：通读 HTML/CSS；用 Playwright（chromium，1440×1000 @2x）实际渲染 4 台手机、取计算样式与尺寸、截图；逐项比对 `AppColors` / `AppSpacing` / `AppRadius` / `app_zh.arb` / spec §4.5、§4.6、§8.3、§10.5 |
| 结论 | **修订后通过**：1 项 high（hero 渐变变量未定义导致详情页头部不可读）必须先修；4 项 medium（圆角令牌、置信依据示例、距离字段无数据契约、i18n key 对照表不完整）需在用户确认原型（plan :222 门禁）前对齐 |
| 用语声明 | 本文引用的界面文案一律用 “” 标注，均为**规格/原型用语，非界面文案**；界面名词正本以 `Mobile/mobile_app/lib/l10n/app_zh.arb` 与后端 `messages_zh.properties` 为准。 |

## 1. 元数据

- 原型范围（plan P2-T10a :219-222）：告警列表三级与置信标签、告警详情阶段时间线与置信依据、围栏状态卡三级聚合、地图标记四态。场区/围栏层级管理页面按 plan P4-T0 :276-278 另出原型，**不在本原型范围内**，本文不按缺失计。
- 下游消费方（plan P2-T10 :224-226）：`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_card.dart:257`、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_card.dart:276`（`features/ranch/…/alert_card.dart` 为同名另一文件）、`Mobile/mobile_app/lib/features/alerts/presentation/widgets/alert_detail_sheet.dart:578`、`alert_detail_sheet.dart:654`、`fence_status_card.dart:43-53`、`livestock_map_marker.dart:62`、`livestock_map_marker.dart:95`、`livestock_map_marker.dart:224`。
- 未改动任何代码与原型文件；截图与探测脚本仅在 `/tmp/proto-review/`。

## 2. 独立验证记录

| 命令 / 方法 | 结果 |
| --- | --- |
| `git log --oneline -3`（worktree p2） | `f6df5535` 为 HEAD；工作区干净 |
| `grep -n -- "--hero-g" docs/prototypes/2026-12-08-fence-three-level-alert-prototype.html` | 仅 1 处命中（:86 使用），`:root`（:8-27）**未定义** `--hero-g1/2/3` |
| Playwright `render.py`：console 监听 | 0 error / 0 warning |
| Playwright：4 台手机 `.scroll` 的 `scrollHeight == clientHeight`（751） | 全部相等，无被裁切内容 |
| Playwright：`.hero` 计算样式 | `backgroundColor = rgba(0, 0, 0, 0)`，`backgroundImage = none`，`--hero-g1 = (undefined)` → 头部透明、白字落在 `#F8F6F0` 上 |
| Playwright：手机内字号统计 | < 11px 文本节点 38 个（9px 1 / 9.5px 17 / 10px 14 / 10.5px 6） |
| Playwright：点击目标尺寸 | 筛选胶囊 46×28，反馈按钮 107×34，返回键 24×25，操作图标 18–24×26（均 < 44pt） |
| 对比度（WCAG，按 `:root` 实际值计算） | 白/`--primary` 6.39 ✓；白/`--warning #D28A2D` **2.83 ✗**；白/`--danger` 4.44；白/`--success` 3.45（继承）；`--warning-strong`/`--warning-soft` **3.81 ✗**；danger-strong/soft 5.14 ✓；info-strong/soft 6.02 ✓；text-secondary 白/面/弱面 5.25 / 4.86 / 4.61 ✓ |
| 颜色令牌 vs `Mobile/mobile_app/lib/core/theme/app_colors.dart:6-66` | 24 个颜色值逐一相等（含 `heroG1/G2/G3` = `#1C3F25/#2F6B3B/#3E7F4C`，`app_colors.dart:14-16`） |
| 间距令牌 vs `Mobile/mobile_app/lib/core/theme/app_spacing.dart:4-9` | 4/8/12/16/24/32 相等 |
| 圆角令牌 vs `Mobile/mobile_app/lib/core/theme/app_radius.dart:8-11` | **不等**：原型 md 10 / lg 12，AppRadius md 12 / lg 16 |
| 字体 vs `Mobile/mobile_app/lib/core/theme/app_theme.dart:26` | `NotoSansSC` 一致 |
| 深色模式 | `lib/` 内无 `darkTheme` / `ThemeMode` / `Brightness.dark`，应用本身无深色模式，原型无深色变体不扣分 |
| key 对照表 vs `Mobile/mobile_app/lib/l10n/app_zh.arb` | `alertTypeFenceBreach`（:3492）、`alertTypeFenceApproach`（:3494）存在；其余新文案见 §3 M4 |
| `tools/verify_claims.py` | 见 §9 |

## 3. 问题清单

### High

**H1 告警详情头部不可读：hero 渐变变量未定义**
- 位置：`docs/prototypes/2026-12-08-fence-three-level-alert-prototype.html:86`（`background:linear-gradient(135deg,var(--hero-g1),var(--hero-g2),var(--hero-g3))`），`:root` :8-27 无定义；应用正本 `Mobile/mobile_app/lib/core/theme/app_colors.dart:14-16` 已有 `heroG1/G2/G3`。
- 现象：第 2 屏（告警详情）的 kicker、标题 “已经远离围栏”、副标题与两枚胶囊全部为白字，落在页面底色 `#F8F6F0` 上，截图 `/tmp/proto-review/phone-2-top.png` 肉眼不可辨。
- 根因：令牌表漏写三个渐变色变量（页面副标题 :169 声称颜色与 AppColors 同源，此处不成立）。
- 建议：在 `:root` 补 `--hero-g1:#1C3F25; --hero-g2:#2F6B3B; --hero-g3:#3E7F4C`；补一张第 2 屏截图作为用户确认材料。
- 置信度：高（计算样式已取证）。

### Medium

**M1 圆角令牌与 AppRadius 不一致，页面声明失实**
- 位置：原型 :21-22 `--radius-sm:8px; --radius-md:10px; --radius-lg:12px`；正本 `Mobile/mobile_app/lib/core/theme/app_radius.dart:8-11` sm 8 / md 12 / lg 16 / pill 999。
- 影响：卡片、手机框、状态胶囊全部按 md/lg 取值，照原型落地会引入一套新的圆角刻度；页面副标题 :169 “圆角与 AppColors / AppSpacing 同源” 与事实不符。
- 建议：改为 8/12/16/999，并在对照表里加一行圆角来源 `app_radius.dart`。
- 置信度：高。

**M2 “置信依据” 示例与 spec §4.6 矛盾**
- 位置：原型 :187（列表提示）、:308-315（置信依据卡）。
- 现象：卡片同时给出 “定位误差 E（p95）约 68m”“判定 E ≥ D，低置信”“数据来源 未标定默认”“样本 0 个静止窗口”。按 spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:411`：无估计 → 设备 UNCALIBRATED、告警 LOW 是**第 0 步**，默认 E=30m 仅展示/兜底，**不得把默认值代入 E≥0.5D**。因此 “未标定默认” 不可能对应 68m，也不应出现 “E ≥ D” 的推导文案；有 68m 真实估计时来源应是 HISTORICAL_REST / REPORTED_ACCURACY。
- 影响：这是整套 UI 里唯一解释 “为什么低置信” 的地方，示例错了会把实现带偏（P2-T10 会照抄）。
- 建议：二选一——(a) 来源改 “历史估计”、样本改 “3 个静止窗口 · 2 小时前”，判定文案保留；(b) 保留 “未标定默认”，E 显示 “—（默认 30m）”、判定改 “设备未标定，按低置信处理”。两种状态各画一张更好。
- 置信度：高。

**M3 原型展示的距离没有任何数据契约**
- 位置：列表副标题 “距边界 18m / 已出界 12m / 已出界 420m”（:189-244）、时间线（:287-306）、状态卡 “已经远离 · 420m”（:332-384）。
- 事实：spec §8.3 `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:631-634` 的 `AlertDto` 只加 `phase / alertConfidence / qualitySource`；`DeviceQualityDto`（:635）按设备取当前值；`fenceStatus`（:659）“改由 phase 推导”，不含距离；`message_args` 仍是旧四元组。即前端拿不到 s。
- 影响：距离是本原型三级可读性的核心信息（18 < 50 在栏内、12 < 50 刚出、420 ≥ 50 远离），不能在 P2-T10 时临时去掉。
- 建议：spec §8.3 增 `AlertDto.signedDistanceM`（告警创建时快照，写入 `message_args` 或新列）与 `fenceStatus` 载荷的实时 `signedDistanceM`；置信依据卡里的 E 要么持久化 `e_used`，要么标注 “当前设备误差”，否则会与告警上已存的 `alertConfidence` 打架。
- 置信度：高（契约缺口），中（具体字段方案）。

**M4 i18n key 对照表不完整，且与 spec §10.5 不对齐**
- 位置：原型 :418-439。
- 事实：
  - 原型新增但**无 key 提案**的文案：“今日已恢复”“阶段时间线”“置信依据”“定位误差 E（p95）”“预警带宽 D”“判定”“样本 / 更新”“这条告警是否正确？”“正确 / 误报 / 不确定”（spec §7 的复核三值，后端 `alert_feedback`）、“当前 1 头已远离 · 2 头接近（按牲畜去重）”“2 个场区”“1 头已远离 · 40ha”“安全”（图例）、两条提示条、地图说明、hero kicker。
  - 原型提案 `fence.qualitySource.reported/.historical/.default`，spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:742-751` 没有这一族；spec 有的 `fence.deviceQuality.*`、`fence.smallFence.approachUnavailable`、`fence.boundaryOverlap.warning`、`alert.fence.unassignedOutside` 原型未列。
  - 对照表 “阶段 3 … type=FENCE_BREACH，severity=CRITICAL” 过于笼统：spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:373` 的 UNASSIGNED_OUTSIDE 是 FAR / WARNING。
- 影响：AGENTS §4.1 要求所有面向用户文本走 i18n；P2-T10 实现者会被迫临时造 key，造成列表、详情、状态卡三处各写一套。
- 建议：对照表补齐到 “每条可见文案一行”，列 = 文案 / key / 复用或新增 / 出现屏；`qualitySource` 一族与 spec §10.5 二选一归并。
- 置信度：高。

### Low

**L1 文案与层级不自洽**
- 状态卡头部 “2 头接近（按牲畜去重）” 下面的行是 1 头接近 + 1 头刚离开，围栏列表又写 “2 头接近/刚离开”——三处口径不一。建议头部拆成 “1 头已远离 · 1 头接近 · 1 头刚离开”。
- “围栏列表 · 2 个场区” 列了 3 行（牧场安全范围 / 3号放牧区 / 栏舍区）却看不出谁属于哪个场区；:372 说明 “按所属场区与区域显示”，但没有把 Farm → Site(boundary) → Zone 的核心层级画出来。建议按场区分组或加缩进/标签。

**L2 小字与点击目标（部分为继承债）**
- 9–10.5px 文本 38 处；现有 `alert_card.dart` 本就用 7/8/9/11 号字，属继承；但原型是把标签体系扩到 4 类新标签的地方，建议借机把胶囊文字抬到 ≥ 11px。
- 点击目标均 < 44pt（`design_review` 移动端规范：iOS 44pt / Android 48dp）；实现时需用 `hitSlop`/最小尺寸约束，原型应注明热区与视觉尺寸分离。

**L3 对比度**
- 白字压在 `--warning #D28A2D` 上 2.83（地图标记 “2”）；`--warning-strong` 压 `--warning-soft` 3.81（“置信边缘”“刚离开”胶囊与提示条正文，10.5px）。地图标记字号 11px 加粗，可接受但应标注为已知妥协；胶囊与提示条建议换 `--warning-strong` 更深一档或加大字号。

**L4 地图样例几何**
- 标记 1（“已经远离 · 420m”）落在围栏 f2 **内部**：按 spec §4.5.1 这是 “进入其他场区”（CROSS_SITE_ANOMALY，CRITICAL），不是单纯的远离；要么把它移到所有围栏外，要么把文案改成跨场区。
- f1 与 f2 在右下角有叠压，spec §4.5.3 要求叠压时提示 `fence.boundaryOverlap.warning`，原型未体现。
- 说明写 “已经远离叠加红色脉冲”，原型是静态的，没有给出脉冲的时长/循环/`prefers-reduced-motion` 行为；现有 `livestock_map_marker.dart:95-129` 已有 breach 动画，需在对照表写清复用或替换。
- 围栏改成了虚线描边（`--fence-approach` 55% 透明），现有实现是实线彩色，这是新的视觉决定，应在令牌对照表里声明。

**L5 状态变体缺失**
- 全部安全 / 无告警时状态卡怎么显示（现有 `fence_status_card.dart:64` 为空时直接隐藏）；LEGACY 牧场 `phase = NULL` 时按 type 回退的外观；`.rebased` 重基线告警、UNASSIGNED 聚合告警、小围栏 `approachUnavailable` 提示——这些 spec 里有的状态在原型里都没有样张，P2-T10 实现时会临场发挥。

**L6 占位图标与文档口径**
- 图标用 Unicode 字形（⌂ ↗ ⚠ ✓ ⌗ ⌕ ⌖）占位，落地须映射到应用图标集（`design_review`：不要用字形/emoji 作结构图标）；对照表应加 “图标 → Icons.xxx” 列。
- 页头写 “B 方案”，plan :219 只有标签没有定义，读者无法得知 A/B 是什么。
- `prototype-to-flutter-fidelity` skill 不在本会话技能目录，无法实际验证解析；结构上 `:root` 自定义属性齐备，满足 AGENTS §3 第 1 步的形式要求。

## 4. 与计划 P2-T10a 逐项对照

| plan P2-T10a 要求（:219-222） | 状态 | 说明 |
| --- | --- | --- |
| 告警列表三级 | 已实现 | 三张卡 + 已恢复区；颜色随阶段升级（amber / 深 amber / red） |
| 置信标签、质量来源 | 已实现，示例有误 | 见 M2；三档置信 + 三种来源齐 |
| 详情时间线 | 已实现 | 三节点带距离与时刻；距离字段的契约缺口见 M3 |
| 围栏状态卡 | 已实现 | 四态胶囊；聚合口径文案见 L1 |
| 地图标记四态 | 已实现 | 光晕/虚线边框区分；几何与动画见 L4 |
| `:root` 令牌与 AppColors / AppSpacing 同源 | 部分偏差 | 颜色、间距一致；圆角不一致（M1）；渐变色缺失（H1） |
| 页脚 key 提案 | 部分 | 见 M4 |
| 验证：用户确认原型后才进入 P2-T10 | 未到 | 本评审即确认前检查 |

## 5. 为 P2-T10 留下的接口是否合理

- 读取顺序 “`phase` + `severity` + `messageKey`，type 仅兜底”（spec `docs/superpowers/specs/2026-12-07-fence-three-level-alert-design.md:663`）与原型一致：三级的颜色/图标都能从 `phase` 推出，`alertTypeFenceApproach` / `alertTypeFenceBreach` 兜底 key 已在 arb。
- 状态卡沿用现有 (牲畜, 围栏) 去重结构，只把 `isOut` 二值扩成四态，`fence_status_card.dart:42-57` 的排序与去重逻辑可原样保留；但现有组件是 `StatefulWidget` + `setState`（`fence_status_card.dart:36`，违反 `Mobile/AGENTS.md`），P2-T10 顺手改成 `ConsumerStatefulWidget` 或把展开态交给父级。
- 胶囊/状态 pill 的 4×3（阶段 × 置信 × 来源）组合原型只画了 3 种，实现前应补一张组合矩阵，否则 “已远离 + 置信边缘”“接近 + 未标定默认” 的配色无人定义。
- 告警复核三键（正确/误报/不确定）直接对应 spec §7 的 TRUE/FALSE/UNSURE，合理；需在 key 表补齐并注明写入 `alert_feedback` 的幂等键 `(alert_id, user_id)`。

## 6. 做得好

- 颜色与间距令牌逐值与 `AppColors` / `AppSpacing` 相等，字体与 `app_theme.dart` 一致，是可被保真工具消费的结构。
- 页头与页脚两处明确声明 key 为提案、正本以 arb / properties 为准，符合 “界面名词纪律”。
- 数字自洽：18m 在栏内接近、12m 刚出、420m 远离，与 D=50 的判定一致；时间线 10:20 → 10:50 → 11:20 讲清了同一头牲畜的阶段推进。
- 反馈按钮、已恢复区、置信标签都直接落在 spec 已定义的概念上，没有发明新业务。
- 4 台手机在 390×844 内无裁切、无控制台错误；范围严格对齐 P2-T10 要改的四个 widget，场区管理页正确地留给 P4-T0。

## 7. 结论与后续

**修订后通过。** 进入用户确认（plan :222）前必须完成：H1 补渐变变量；M1 圆角改 8/12/16；M2 重做置信依据示例；M3 在 spec §8.3 补距离字段（或从原型去掉距离）；M4 补齐 key 对照表并与 §10.5 归并。L1–L5 可在 P2-T10 实现前一次性补样张。

## 8. 无法验证的断言

- `prototype-to-flutter-fidelity` skill 能否解析该 `:root` 结构：skill 不在本会话目录，未实际运行。
- 阴影令牌只核对了名称（`app_shadows.dart` 的 card / elev / dock），未逐值比对。
- 现有 `livestock_map_marker.dart` 的围栏描边是否全部为实线：只查看了标记动画段，未逐行核对图层绘制。

## 9. 机械门禁报告

`python3 -I tools/verify_claims.py docs/prototypes/2026-12-08-fence-three-level-alert-prototype-review.md`：见本次评审回复中的输出摘要。本文为设计评审而非操作指引，`file:line` 载体为核验重点；出现的 FAIL 若为代码标识符误判或未实现的提案路径，按此前惯例归类说明，不计为界面文案问题。
