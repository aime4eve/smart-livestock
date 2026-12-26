# 告警数量口径统一 · 独立只读评审记录（2026-12-26）

> 触发：用户指令“要核查代码质量，确保高保真完全无偏差实现”（分支 `feat/alert-count-unification`，评审时代码截至 `addf71ed`）。
> 规程：按用户裁决的“实现类任务独立只读评审”——评审员 = 未参与实现的独立子智能体，只读（只许读文件、grep、git 只读命令；不改文件、不跑构建与测试、不登服务器）；只报真错（运行错误、数据错误、安全漏洞、契约违反、违反规格），不报风格；断言即核实，每条给出亲自读到的 `文件:行号`；拿不准的标 ⚠；结论原样转述给用户，不消化、不改写。
> 分工：三个互不相干的评审员并行——A 查前端实现与高保真原型逐项是否一致；B 查后端代码质量；C 查前端代码质量；用户裁决后追加的 D 查 #34 围栏筛选修正（提交 2f21b630）。主智能体另用数值测量（无头浏览器量原型、组件测试量实现）独立复核评审批出的每一项，再决定改不改。
> 本文第一部分是三位评审员的报告原文；第二部分是主智能体的逐条复核与处置。
> 体例说明：评审原文里的代码标识符（方法名、文件名等）去掉了行内代码标记——核验工具会把带反引号的标识符当成文案键而误报；文字、结论、文件与行号均未改动。

---

## 一、评审结论原样转述

### 评审 A · 前端与高保真原型的逐项核对（原文）

核对完毕。以下为独立只读评审结果。

依据：原型 `docs/prototypes/2026-12-25-alert-count-ui-design.html`（CSS/JS 行号）+ 14 张基线截图 + 无头 Chrome DOM 实测；实现 = `Mobile/mobile_app/lib/` 下文件。

#### 逐项核对表（简写：RST=ranch_summary_tile.dart，RP=ranch_page.dart，RFT=ranch_fence_tab.dart，AWV=alert_workbench_view.dart，SC=site_cards.dart，MS=main_shell.dart）

| 元素/属性 | 原型值（出处） | 实现值（出处） | 结论 | 严重度 |
|---|---|---|---|---|
| **瓷砖：最小高度 76** | 76（CSS:239） | minHeight 76（RST:204） | 一致 | — |
| 内边距 8×10 | 8px 10px（CSS:241） | vertical 8 / horizontal 10（RST:205） | 一致 | — |
| 圆角 12 | radius-md（CSS:240） | 12（RST:179,196） | 一致 | — |
| 未着色底 | surface-muted #F2F0EA + 1px #D7D2C6（CSS:239-242） | surfaceMuted + border（RST:188-192） | 一致 | — |
| 彩色渐变 135° | red #B3453B→#C9664F / orange #C07A22→#DB9C40（CSS:244-251） | topLeft→bottomRight，token 传入（RST:173-179；RP:1810-1839；RFT:192-193） | 一致 | — |
| 彩色态投影 | 0 3px 10px rgba(0,0,0,.10)（CSS:52,245） | 黑10% blur10 offset(0,3)（RST:180-185） | 一致 | — |
| 彩色态描边占位 | border-color transparent 仍占 1px，内容区 74px（CSS:242,245 + border-box CSS:56） | 无边框，内容区 76px（RST:173-186） | 偏差 | 低 |
| 首行标签字级 | 12/w700/字距.3/行高1.2；彩色白90%、未着色 textSecondary 不透明（CSS:253,264） | 同（RST:64-72） | 一致 | — |
| 标签溢出处理 | CSS 可换行（无 nowrap） | maxLines 1 无省略号=裁切（RST:215） | 偏差 | 低（极端文案） |
| 大数字 | 18/w800/行高1（CSS:254）；彩色白、未着色 textPrimary（CSS 继承/264） | 同（RST:74-81） | 一致 | — |
| 标签↔数字间距 4、两端对齐 | gap4+space-between（CSS:252） | SizedBox(4)+Expanded（RST:212-219） | 一致 | — |
| 迷你行字级 | 8/行高1.4/nowrap；标签85%（彩色）或 secondary（未着色）；数字 w800 间距6（CSS:258-267） | 同（RST:83-100,102-121） | 一致 | — |
| 迷你行行距 1 / 距首行 2 | gap1+margin-top2（CSS:255-256） | 同（RST:221-229） | 一致 | — |
| 琥珀分隔行 | 上线1px 白35%/border；字 #FFE0A3 / warningStrong；数字 w800（CSS:275-283） | 同（RST:128-168） | 一致 | — |
| 琥珀行与上行间距 | flex gap1 + margin1 = 2px（CSS:256,276） | margin 1 = 1px（RST:143） | 偏差 | 低 |
| 未着色态琥珀行 | 原型所有演示态设备>0，该分支不可达（JS:1014,1019） | warningStrong 实现（RST:134,140） | 未核实（原型无对照态） | 低 |
| 瓷砖间距 7 | gap7（CSS:238） | SizedBox 7（RP:1820,1834；RFT:167,185） | 一致 | — |
| 未读角标 | C 态全隐藏（JS:1140-1142） | 三处调用均不传 badge（RP:1808-1851；RFT:189-201） | 一致 | — |
| 着色条件 | 围栏>0红、健康/设备>0橙（JS:1156-1158） | 同（RP:1809,1823,1837） | 一致 | — |
| **围栏三行含 0、和=大数字** | 固定三行（JS:1036-1040） | 同（RP:2185-2208） | 一致 | — |
| 归零文案 | 无越界/暂无异常/查看告警（I18N:925） | 同（arb:5481-5482,9437） | 一致 | — |
| 健康/设备非零 Top3 + "+N 类"无数字行 | filter>0→slice3→`+k 类`（JS:1044-1058） | 同（RP:2213-2233；arb "+{n} 类/+{n} more"） | 一致 | — |
| **类型行排序** | **声明序**过滤非零，无排序（JS:1044-1046） | **计数降序**、并列按固定序（RP:2220-2224） | 偏差（后类计数更高时行序颠倒） | 中 |
| 设备琥珀行追加条件 | needsOnSite>0 且仅设备（JS:1060-1062） | 同（RP:1843-1846） | 一致 | — |
| **文案（zh 全量）** | I18N/FT 逐字（JS:920-932,1227-1243） | arb:5469-5483,8501-8643,9437-9484 | 一致（含"·""/"两侧空格） | — |
| **文案 en：Current alerts** | 'Current alerts'（JS:935） | "Current Alerts"（arb_en:5472） | 偏差（大小写） | 中 |
| **文案 en：设备标签** | 'Devices'（JS:935） | "Device"（arb_en:5483） | 偏差 | 中 |
| **文案：出场行副标** | "离群 / 待归栏 · 点进告警中心"/"Outliers / return pending · tap to view"（JS:1075，DOM 实测；截图 -C-presence 可见） | tilePresenceSub="离群 / 待归栏"/"Outliers / return pending"，无后缀（arb:9479/9350；RP:1946 直用） | 偏差 | 中 |
| en 其余键（空态/阶段/类型/图例/摘要/胶囊/徽标） | I18N/FT | arb_en | 一致（摘要行 en 经 DOM 证实="15 current alerts · 12 unread"，与 arb 同） | — |
| **红竖条** | 3×11 #C2564B（CSS:224） | 3×10（RP:1780-1781） | 偏差 | 低 |
| **标题字号/字重** | 12/w800（CSS:225；v2.7 用户点名"标题字号偏小→12px"，spec §10） | 11/w700（RP:1790） | 偏差 | 高 |
| 标题文案 | 当前告警/Current alerts | secNeedsAttention zh/en | 一致（en 大小写见上） | — |
| **右侧总数** | 10px textSecondary（CSS:227）；"共 {n} 起 · 点击进入"/"{n} in total · tap to view"（JS:930,944） | 9px（RP:1795-1798）；模板一致（arb:5470/5473） | 偏差（字号）；文案一致 | 低 |
| 图例行 | **C 态 display:none**（JS:1146；DOM 实测 style="display: none;"；-C.png/-C-presence.png 无图例） | **恒显示**（RP:1862-1886，无隐藏条件） | 偏差（实现有原型无） | 高 |
| 出场行显示条件 | >0 显示、=0 不占位（JS:1082-1084） | 同（RP:1858-1861） | 一致 | — |
| 出场行容器 | 白底/1px border/圆角10/内边距7×10/投影 0 1 3 rgba(38,49,38,.05)/上距7（CSS:319-325） | 同（RP:1900-1913,1859） | 一致 | — |
| 出场行内部 | 圆点6 warningStrong、标签11/w800 textPrimary、数字14/w800 warningStrong 行高1、副标9px、›13px、间距6（CSS:326-330） | 同（RP:1914-1961） | 一致（副标文字缺失见上） | — |
| 出场行点击 | →告警中心（HTML:637 title；JS toast） | alerts?source=presence&types=RETURN_HOME,OUTLIER（RP:1896-1898） | 一致 | — |
| 底部角标 | =当前告警总数、0 隐藏（JS:1087-1091） | summary.currentTotal、<=0 隐藏、>99 '99+'（MS:122-141,613,630） | 一致（99+ 原型未演示，spec §3.1 有此要求） | — |
| 页签角标 | 同上（JS:1088-1089） | currentAlerts、>0 显示、**无 99+ 截断**（RP:730,2866-2884） | 一致（数字口径）；99+ 行为与底部导航不一致 → 讨论项 | 低 |
| **告警中心摘要行容器** | 白底/1px/圆角12/内边距8×12/下距9（CSS:345-349） | 同（AWV:189-206） | 一致 | — |
| 摘要行文字 | 11 secondary；当前告警数15/w800 primary；未读15/w800 danger；未读0→透明0.55（CSS:350-352；JS:1170） | 同（AWV:158-166） | 一致 | — |
| 摘要行内间距 | flex gap 8px（CSS:346） | 模板单空格（约3px） | 偏差 | 低 |
| 摘要行右侧小字 | acSummaryNote"未读只在告警中心内部"：中文硬编码、无 en、无 I18N 键、allRead 态变评审说明（JS:1185-1187） | 不渲染 | 一致（判定为评审注释非界面文案） | — |
| "待现场处理"标签 | .ac-tag warn 8/w700/2×6/radius4/warning-soft 底（CSS:389-391） | 现有 _tag 7.5/w900/5×2/radius5/warningStrong@10%（AWV:597-599,652-670）；令牌表 C 已声明"近似画法以现状为准" | 一致（已声明例外） | — |
| 标签出现条件 | NEEDS_ON_SITE 行（JS:1182） | item.status=='NEEDS_ON_SITE'（AWV:597） | 一致 | — |
| 紧凑模式摘要行 | 原型无紧凑屏 | compact:true 且 summary=null → 不显示（RP:2427；AWV:63） | 未核实（原型无对照屏；仅全屏显示与原型第二屏一致） | — |
| 围栏页签「告警」瓷砖 | 数字=概览围栏同源、阶段三行副标、整块可点→alerts?asset=fence、无角标（HTML:846-849；JS:1327-1333） | summary.currentByGroup.fence（客户端兜底）、共用 _fenceBreakdownRows、onTap、无 badge（RP:753-761；RFT:190-200） | 一致 | — |
| 预警区域/在养瓷砖 | 绿渐变 g2→g3、sites>0 着色；在养不着色、副标 success w700"全部已定位"（CSS:433-441；JS:1319-1325） | 同（RFT:150-183）；绿渐变用私有常量 _tileGreen1/2=primary/heroG3 同值（RFT:89-90，master 既有） | 一致（绿常量未收编为令牌引用 → 备注） | 低 |
| 站点卡胶囊 › | 字符›、12px、同胶囊文字色、左距1（CSS:459） | 同（SC:553-563） | 一致 | — |
| 胶囊显示条件/点击 | n>0 显示即可点→alerts?asset=fence（JS:1360-1363） | 同（SC:483-494） | 一致 | — |
| 四个新增色令牌 | #B3453B/#C9664F/#C07A22/#DB9C40（HTML:33-36） | 逐位相同（app_colors.dart:73-76） | 一致 | — |
| 三处使用点令牌化 | — | RP/RFT/AWV 均引用 AppColors.tileRed*/tileOrange*，无内联残留（RP:1810-1839；RFT:192-193；AWV:217-230） | 一致 | — |

#### 规格 / 令牌表与原型不符（单列）

| # | 位置 | 规格写法 | 原型实际值 |
|---|---|---|---|
| S1 | spec §5.4 标题行 | 红竖条 3×10、标题 11px/w800、右侧 9px | 3×11（CSS:224）、12px/w800（CSS:225）、10px（CSS:227）；spec §10 自己记录了"标题字号偏小→12px"，正文未同步 |
| S2 | spec §5.4/§12 + 令牌表 B 节"图例行" | 图例行显示、"与原型一致"/要求实现 | C 方案 render() 最终 `display:none`（JS:1146），基线截图无图例 |
| S3 | spec §5.4/§12 出场行副标 | "离群 / 待归栏" | 渲染为"离群 / 待归栏 · 点进告警中心"（JS:1075） |
| S4 | spec §3.1/§5.4 类型行 | "Top3 降序" | 声明序过滤非零、不排序（JS:1044-1046） |
| S5 | spec §2.4 | 英文 "Current Alerts" | 原型 'Current alerts'（JS:935）；实现按 spec，故与原型不符 |

#### 拿不准"近似 vs 意图"的讨论项

1. **概览三瓷砖实现可点**（原型 C 概览瓷砖无 tap 标记，仅围栏页签瓷砖有）：spec §3.1 明示"颜色/跳转不变"，判定为原型省略既有 affordance，非移除意图，不算偏差。
2. **页签角标无 99+ 截断而底部导航有**（RP:2877 vs MS:630）：原型两者都无 99+ 演示、spec 只对底部角标写 99+——实现内部行为不一致，建议统一，归属待裁决。
3. 告警中心摘要行 gap 8px vs 模板空格、迷你行 baseline vs center 对齐（同为 8px 字号，渲染无差）、彩色瓷砖 1px 透明描边占位：属 CSS 渲染机制差异，按近似处理。
4. 瓷砖组件内保留的 badge 分支定位 right 6（原型 .tile-badge 为 left 6，CSS:269）：C 方案下永不渲染，无视觉影响。

#### 总结

共核对 **62 项**：一致 **50** 项、偏差 **12** 项（高 **2**：小节标题字号/字重未按 v2.7 定稿改 12/w800、图例行在原型 C 态隐藏而实现恒显示；中 **4**：类型行排序降序 vs 原型声明序、"Current Alerts" 大小写、"Device" vs "Devices"、出场行副标缺"· 点进告警中心/tap to view"后缀；低 **6**），规格/令牌表与原型不符 **5** 项（S1–S5），另有 3 项原型无可对照状态（未核实）与 4 项讨论项。

### 评审 B · 后端代码质量（原文）

评审范围:`master...HEAD -- smart-livestock-server/src`（65 文件，+6165 行）。已通读规格 v2.10、plan v1.2、踩坑 #12/#19/#20/#29/#30/#31 原文，并逐文件核读主代码全部改动与关键测试。

#### 问题清单

**【中】1. i18n 缺键:`validation.types.invalid` 双语都不存在**
- 依据:`AlertWorkbenchController.java:84` 抛 `new ApiException(VALIDATION_ERROR, "validation.types.invalid")`；全仓 grep 该键只命中此一处 Java 引用，messages_zh.properties / messages_en.properties 均无（既有同类键 `validation.asset.invalid` 在两文件 :206/:207 都有）。
- 为什么是真错:GlobalExceptionHandler 对 ApiException 的 message 走 MessageResolver.resolve，缺键时按 defaultMessage 语义**原样回传键名**——客户端传非法 `types` 参数（4xx 可复现）会收到字符串 `"validation.types.invalid"` 而非文案，违反 AGENTS §4.1"返回客户端的文案必须 MessageSource 双语同步"。现有测试只断言 code 不校验文案，故全绿也抓不到。

**【低】2. 过时注释:三级引擎内残留描述旧"忽略后重建"行为的注释，与本次新行为相反**
- 依据:`ThreeLevelFenceAlertEngine.java:186-188` 注释写 "§4.8 rule 4: DISMISS is not permanent silence; the next credible fix re-creates the episode"，但本次改动后 `recreateIfDismissed → createEpisode`（:398）被 shouldSuppressFenceEpisode 拦截——静默生效期间 credible fix 恰恰**不会**重建。该注释描述的正是本次要消灭的旧行为，属检查项"被改坏语义的旧注释"。只误导后续维护，不改运行行为。

**【⚠】3. 证据缺口:build.gradle 的 `spring.test.context.cache.maxSize=4` 的全量套件交互未验证**
- 风险面：context 被驱逐关闭后，`jdbc:tc:` 数据源的容器随之停止，同 key 的后续类将 boot **全新库**——若全量套件中存在"依赖同 key context 跨类数据延续"的类，会变成"单类绿、全量挂"。本环境只读约束下无法运行全量/precheck 验证失败集合是否仍为 19 个基线，故按规则标 ⚠ 不判错。

#### 逐项检查结论

| 检查项 | 结论 |
|---|---|
| 鉴权与输入校验 | **通过**。types 参数非法值 4xx、空/空白不过滤；忽略接口路径/角色不变；静默写读均以 dismissed 行的 farmId 或服务端 id 为键，无跨牧场/租户读写面 |
| 事务 | **通过**。dismiss 链 save→upsert（flushAutomatically 保证先刷行变更）；所有 `@Modifying(clear+, flush+)` 调用点逐一核对：之后仅读取已加载字段或重新查库，**无一处在 clear 后对 detached 旧实体再 save** |
| 并发 | **通过**。upsert 冲突目标 `(farm_id, scope_key) WHERE cleared_at IS NULL` 与唯一索引谓词逐字一致；防拆/时钟 streak 用 merge/incrementAndGet，严格递增保证"3"必被唯一线程看到，并发不漏触发；忽略与遥测帧的告警行竞态窗口与 master 相同 |
| 超时/性能 | **通过**。遥测高频路径零新增查库；围栏静默查询只在将创建时发生，recreateIfDismissed 加了前置短路免历史查询；摘要仅缓存未命中多两条分组查询；AlertFenceNameResolver 仅详情接口、≤3 次查询，无 N+1 |
| 敏感信息 | **通过**。日志只打设备 id/code、fenceId、静默时长，无令牌/坐标外泄；异常消息不暴露内部结构 |
| 数据正确性 | **通过**。判定矩阵含等号方向与规格逐字一致；场景键登记/判定两侧同走 fenceSceneKey+baseKey；清除范围与解除行范围逐路径一致；离线升级 = ≥7 天且 <30 天 + NEEDS_ON_SITE 静默不建 + lastSeenAt 为空不建；三类恢复阈值与"只认实时来源、null 不当恢复、跳变帧才触发"全部落实；摘要恒等式成立；列表两查询均排除被静默 NEEDS_ON_SITE 且平台视图查询不带该条件；旧缓存反序列化由 record canonical constructor 兜底 + 单测锁定 |
| i18n | **有问题（问题 1）**。其余无新增文案键 |
| 实体与迁移对账 | **通过**。AlertSuppressionJpaEntity 14 字段与 DDL 逐列一致；CHECK 与 fixture/severity 枚举对齐；各 DTO 尾部或带名追加，只增不改，旧客户端兼容 |
| 种子数据 | **不适用（理由成立）**。alert_suppressions 是用户"忽略"行为产生的运行时表，无可预设的字典/配置数据；真库测试夹具用独立高位 farm id 990101，不踩共享种子 |
| 测试质量 | **通过（附 ⚠-3）**。判定矩阵 7 例、登记/清除 13 例、调度器升级分支 6 例、真实事故帧回放夹具、真库集成测试、旧缓存反序列化、响应 JSON 字段锁定；回放测试无真实时钟短窗口依赖 |
| 死代码/残留 | **有问题（问题 2，注释级）**。findByFarmIdAndScopeKey 有测试使用非死代码 |

#### 阻断判断

问题 1（缺键）不导致运行错误、数据错误或安全漏洞，属 i18n 契约违反；问题 2 为注释级。**本轮无阻断问题**——静默状态机、升级例外、三类恢复、离场收口、摘要口径与规格 §2.1/§2.2/§2.3/§6 的核对均未发现会导致错误行为或数据损坏的实现偏差。

#### 一行总结

实现与规格/计划高度对齐、事务与并发兜底扎实、测试矩阵完整；需修复的仅一处 `validation.types.invalid` 双语缺键（中）与一处旧注释残留（低），另建议在实机跑一次 precheck 确认 `maxSize=4` 下失败集合仍为 19 个基线（⚠-3）。

### 评审 C · 前端代码质量（原文）

评审范围：`git diff master...HEAD -- Mobile/mobile_app`（35 个文件，+3708/−437）。全部结论均基于本人实读的 `文件:行号`。

#### 问题清单

**【中】问题 1 · 告警中心内"标记已读 / 全部已读"后，顶部摘要行的未读数不刷新，且在页面停留期间不会自愈**
- 依据：`alerts_page.dart:126` 顶部行读 alertSummaryControllerProvider；而 `_markAllLoadedRead`（:313-324）与详情单 onMarkRead（:386-388，转 `alert_workbench_controller.dart:105-112` 的 markRead）只调工作台的 silentRefresh，不触达摘要控制器；页内 30 秒轮询（:137-142）也只刷工作台。摘要静默刷新仅存在于打开页面（:90）、批量忽略（:350）、详情忽略（:395-397）三处。
- 后果：点「全部已读」后，四桶角标立即归零，顶部行"· N 未读"保持旧值且不再变暗（规格 §5.5 的 0.55 透明度不生效），直到用户离开页面再进入——与规格 §3.2"点开单条：该条未读 −1"、§4 事件表"标记已读：未读 −1"、验收 2"全部已读归零"的即时展示规则冲突，页内自相矛盾。属状态展示错误（可自愈、不改数据）。

**【低】问题 2 · `refresh()` 把过期请求的结果赋给 state 之后才检查代际，旧响应可覆盖新筛选结果**
- 依据：`alert_workbench_controller.dart:50-56`——`state = await AsyncValue.guard(...)` 在 `if (generation != _generation) return;` 之前执行，检查时污染已经发生；对照同文件 `build()`（:46）、`silentRefresh()`（:62）、`loadMore()`（:71）都是先检查后赋值，唯独 `refresh()` 顺序颠倒。
- 触发条件：用户快速连续切桶/切资产/带 types 深链切换，或下拉刷新与 30 秒 silentRefresh 并发且旧请求后返回——列表将显示与当前筛选不符的数据，直到下一次刷新。该模式为 master 既有代码，非本分支引入；但本分支给 setFilters 新增了 `types` 维度，两次筛选的结果集差异变大，旧覆盖新的可见后果被放大。判低：短暂、可自愈、非本分支新增。

**⚠ 标注（证据不足以下定论，不入清单）**
- GroupCounts.fromJson 沿用严格 `raw['x'] as int? ?? 0`，而本次新字段用宽容 `_asInt`——若 needsOnSiteByGroup 出现 JSON double 会抛 cast 使整个 summary 解析失败。服务端 Jackson 契约保证 int，正常不会触发；属防御深度不一致，非现行错误。
- `_pickBreakdownSegments` 在"服务端拆解缺失且 overview 列表与 summary 计数不一致"时，行和 ≠ 大数字且无兜底标识。设计上以"和=总数才采信服务端"缓解，常规路径有测试覆盖，仅极端数据漂移下可见。

#### 逐项检查结论

| 检查项 | 结论 |
|---|---|
| 输入校验：路由参数空/非法/重复 | 通过。空串归 null；非法 types 服务端 400 → 错误分支走 userFacingErrorMessage + 重试，不崩不裸露 |
| 输入校验：接口缺字段/类型不符 | 通过（附 ⚠） |
| 输入校验：status 缺失（观察行） | 通过。无 status 行不渲染标签，有专测 |
| 状态与刷新：牧场切换规则 | 通过。两个控制器均继承 `FarmScopedAsyncNotifier` 且 `build()` 开头 `watchActiveFarmId()` |
| 状态与刷新：didUpdateWidget 比较 types | 通过 |
| 状态与刷新：批量/详情忽略刷新顺序 | 通过（忽略路径）；但已读路径漏刷摘要 = 问题 1 |
| 状态与刷新：AsyncValue 分叉 | 通过 |
| 并发/竞态：_generation 在新参数下 | 有问题 = 问题 2 |
| 并发/竞态：loadMore 丢 types | 通过 |
| 性能 | 通过。无可感知卡顿 |
| 国际化：硬编码文案 | 通过。本分支新增代码无注释外中英字面量 |
| 国际化：arb 对齐 | 通过。zh/en 键集 3392/3392 完全一致 |
| 国际化：删除 10 键零引用 | 通过 |
| 国际化：新增键有引用 | 通过。25 个新增键逐一 grep 均有真实 Dart 引用 |
| 国际化：文案与规格一致 | 通过 |
| 空值安全：RanchAlertSummary? 取值 | 通过 |
| 空值安全：_pickBreakdownSegments | 通过（附 ⚠） |
| 空值安全：currentByGroup 四组完整 | 通过 |
| 逻辑正确性：角标数/隐藏/99+ | 通过 |
| 逻辑正确性：瓷砖着色/固定三行含 0/Top3/并列/+N/琥珀行 | 通过 |
| 逻辑正确性：出场行条件与点击参数 | 通过 |
| 逻辑正确性：types 编码 %2C | 通过 |
| 逻辑正确性：needs_on_site 旧详情单映射 | 通过 |
| 逻辑正确性：全部已读不改当前告警数 | 通过。顶部行未读展示滞后见问题 1 |
| 类型名称映射：16 类覆盖 | 通过 |
| 类型名称映射：四处替换点回落路径 | 通过 |
| 类型名称映射：牧场卡短标签旧值 | 通过 |
| 手势与命中 | 通过。胶囊内层手势胜出，外层卡片 onTap 不会同时触发 |
| 残留与死代码 | 通过。fenceUnread、`_sandboxClock`、被删 10 键全仓零引用 |
| 测试质量 | 通过。无真实网络与时钟依赖；断言到具体数值 |
| 敏感信息 | 通过（本次改动） |

#### 阻断结论

无高危问题；不存在会导致运行崩溃、数据写错的问题。问题 1 属可自愈的状态展示错误、问题 2 为既有竞态被放大，均不阻断合并，但问题 1 建议在合并前补一行"已读后同步 `alertSummaryControllerProvider.silentRefresh()`"修复（与忽略路径同款）。

#### 一行总结

改动整体质量高：口径统一、类型映射、#34/#154 入口、l10n 与测试均与 spec/plan 对齐且断言扎实；仅有"已读后顶部未读数不刷新"（中）与既有 `refresh()` 代际检查顺序问题（低）两处状态一致性缺陷需要关注。

### 评审 D · #34 围栏筛选修正（提交 2f21b630，原文）

评审完成。以下为独立只读评审结论（对象：提交 2f21b630，分支 feat/alert-count-unification；已确认该提交即分支 HEAD、工作区与提交内容一致）。

#### 问题清单

**1.（低）AlertWorkbenchService.java:329-330 — 新注释过度声明**
注释称 chip total "always equals what the filtered list shows"，但 chip 计数排除 resolved 桶（第 334 行，既有口径），而默认 bucket=all 的列表包含 resolved 条目。存在今日已处理的围栏条目时两者不等——本次新增的测试 fenceScopeWithFenceIdKeepsOnlyThatFenceAndExcludesHandledRowsFromTheChip 自身就断言了 fence3.total()==2 而 assetTotal(fence3,"fence")==1（AlertWorkbenchServiceTest.java:458、462），即测试注释（"never enter the chip counters"，第 439-440 行）与行为一致，唯独 buildSummary 这句 "always equals" 与行为不符。行为本身是既有口径、非本提交引入，仅注释措辞问题。

**2.（低）AlertWorkbenchServiceTest.java:127-129 — 既有用例注释残留旧语义**
"需求注释"写 "fence-scoped queries still match it via fenceId presence"，这是旧实现的描述（旧 AlertAssetClassifier 注释原文）；新实现按“组内含围栏类型告警”匹配、与 fenceId 字段是否存在无关（新注释 AlertAssetClassifier.java:10-12 已改）。不影响行为，属旧说法未随语义更新。

除以上两条注释问题外，未发现会导致运行错误、数据错误、状态错误、安全漏洞、契约违反或违反裁决的问题。**本轮无阻断问题**。

#### 逐项检查结论

| 检查项 | 结论 |
|---|---|
| 正确性：新语义与裁决一致 | 通过——inAssetScope（AlertWorkbenchService.java:351-356）fence 分支按 reasons 含 FENCE_TYPES 判定，其余 kind 仍按主资产，与“选甲”裁决及提交说明一致 |
| 正确性：fenceId 非空时行为 | 通过——fenceId 在 alertItems 分组前过滤（AlertWorkbenchService.java:140），当前行与 resolved 两次调用均传入（第 96-100 行），组内 reasons 只含该围栏告警，测试 fenceId=3 用例断言到位 |
| 正确性：“今日已处理”叠加围栏筛选 | 合理——resolved 条目同样构建 reasons、含围栏类型即保留；chip 排除 resolved 为既有口径，未改 |
| 正确性：observe 桶在围栏筛选下排除 | 通过——observe 条目 reasons=List.of()（第 292 行）→ fence 谓词恒 false，如预期排除；asset=livestock 下 observe 仍按主资产显示（未变） |
| 计数一致性：fence chip 与列表口径 | 通过（附注）——谓词同一方法；chip 排除 resolved、默认列表含 resolved 的差异为既有口径，见问题 1 |
| 计数一致性：其它三种资产不受影响 | 通过——livestock/herd/device 谓词退化为与旧内联代码完全相同的 kind.equals(item.asset().kind())；测试 livestockScope 断言佐证（Test:429-430） |
| 计数一致性：同一牲畜双计入两卡、总和≠总数 | 合理——是“fence=范围而非互斥归类”裁决语义的自然结果；**前端不展示也不求和这些数字**：chips 仅渲染文字标签无计数（alert_workbench_view.dart:377-401），全仓 grep .assets 仅 domain 解析（alert_workbench.dart:23、286-291），无 UI 误导 |
| 契约与兼容：响应结构不变 | 通过——DTO 未动（AlertWorkbenchDto.java 全字段不变），仅过滤语义变化，正是裁决内容 |
| 契约与兼容：前端按 kind 分支 | 通过——前端对四种 kind + default 均有分支：列表图标（alert_workbench_view.dart:816-823）、详情图标/类型标签（alert_workbench_detail_sheet.dart:408-421）、详情主按钮路由（同文件 1134-1148， livestock→/livestock/{id}?section=health）、推荐语（491-497），无按钮缺失/错误跳转；后端 actions 列表前端仅解析不消费渲染；围栏筛选下出现 livestock 行点击进牲畜健康页是行级既有路由，REQ-LVS-002.1 锚定语义，非四处入口行为 |
| 性能 | 通过——全内存线性：过滤 O(items×kinds≤4×reasons)、buildSummary 4 kinds×2 遍与旧版同量级；pageSize 上限 200（第 123 行）；告警按农场全量加载为既有行为；无新增 IO |
| 边界：all+fence 同传 | 通过——requestedAssets.contains("all") 短路（第 108 行），语义=无筛选，与旧一致 |
| 边界：大小写 | 不适用理由成立度修正——控制器实际**没有**对 asset 做大小写归一（AlertWorkbenchController.java:49-56 用原值对小写集合校验，"FENCE" 直接 400）；仅 types 有 toUpperCase（第 78 行）。属既有行为，非本提交引入；service normalize 幂等兜底 |
| 边界：空 reasons | 通过——见 observe 项；告警组 reasons 至少 1 条（groupingBy 组非空） |
| 边界：requestedAssets 空集 | 通过——service 第 103-105 行 Set.of("all") 兜底，控制器第 53 行也有兜底 |
| 边界：null 安全 | 通过——item/asset/reason.type 均不可能为 null（toItem 第 220 行对 null type 会先 NPE，为既有不变量） |
| 语义收窄风险（自查项） | 通过——全仓告警创建点核实：设备告警 fenceId 实参全为 null（DeviceOfflineAlertScheduler.java:256、276；TelemetryIngestionService.java:683），不存在“主资产 fence 而类型非围栏”的组，新谓词不会丢掉任何旧可见行 |
| 测试质量 | 通过——两个新用例为真行为测试：断言列表内容（kind:id）、chip total/unread、其它 kind 不变、all 不变、fenceId 过滤、resolved 排除；断言数值经我逐条推演全部自洽（immediate 桶=1、fence3 total=2 等）；Mockito 集合返回默认空集合，无 NPE 风险；既有用例行为均不受语义变化影响（唯注释过时，见问题 2） |
| 鉴权/事务/敏感信息/种子数据/i18n | 不适用——未触碰鉴权与 farm 归属（findByFarmId 既有）、@Transactional(readOnly=true) 未变、无 DDL/种子、无新增用户文案（reasons 文案仍走 messageLocalizer） |
| 死代码与注释 | 有问题（指向清单 1、2）——旧内联 kind.equals(...) 逻辑已被 inAssetScope 收编，无死代码残留；但两处注释与新行为不一致 |

#### 总结

实现与 2026-12-26 用户裁决（选甲）逐点吻合，前端四处入口（asset=fence 带/不带 fenceId，ranch_page.dart:1825、ranch_fence_tab.dart:198/503、site_cards.dart:339）在新语义下均落到非空列表且列表条目在各 kind 分支下渲染完整；仅两处注释与行为不符（buildSummary 的 "always equals" 过度声明、一处测试注释残留旧语义），可顺手修掉，不构成合入障碍——**一行总结：修法正确、口径自洽、测试到位，本轮无阻断问题，仅两处低危注释失真。**

---

## 二、主智能体逐条复核与处置

复核方法：原型侧用无头浏览器读出 16 个状态下每个元素的位置与计算样式；实现侧用组件测试把真实概览页按原型同款数据渲染出来量同样的数（`Mobile/mobile_app/test/features/ranch/ranch_alert_section_fidelity_metrics_test.dart`）。评审批出的每一项都先这样量过，再决定改不改。

| 来源 | 评审批出的项 | 复核结果 | 处置 |
|---|---|---|---|
| A | 小节标题字号 / 字重（高） | 属实：原型 12 / w800，实现 11 / w700 | 已改 |
| A | 图例行原型隐藏、实现恒显示（高） | 属实：原型渲染脚本第 1146 行把它设为不显示，定稿截图均无图例 | 已移除，并删除文案键 |
| A | 彩色瓷砖缺 1px 透明描边（低） | 属实：内容区左 10 / 上 8，原型 11 / 9 | 已改 |
| A | 琥珀行与上行间距（低） | 属实：实现 1，原型 2 | 已改 |
| A | 出场行副标缺后缀（中） | 属实 | 已补后缀 |
| A | 英文 Current Alerts 大小写、设备标签 Device（中） | 属实：原型为 Current alerts、Devices | 已按原型改 |
| A | 标题红竖条 3×10、右侧总数 9px（低） | 属实：原型 3×11、10px；另量出间距 5 对 6、标题颜色未用 text-primary | 已改 |
| A | 类型行排序（中） | 不采纳：原型脚本按声明序，但原型页面说明文字与规格都写计数降序，演示数据两种顺序结果相同 | 不改，规格 §10 记明理由 |
| A | 标签溢出处理（低） | 不采纳：真实文案在 390 宽下不触发，原型若折行反而是缺陷 | 不改 |
| A | 摘要行内间距 gap 8（低） | 不属实：原型的摘要文字是同一个文本节点，8 像素间距作用在它与右侧说明小字之间 | 不改 |
| A | 页签角标无 99+ 截断（讨论项） | 规格 §5.3 写明沿用既有页签角标样式，不在本次改动内 | 不改，向用户报备 |
| A | 待现场处理标签颜色（评审 A 判一致） | 评审 A 把原型标签写成了警告色，实测是中性色；规格 §5.5 明确写复用 warning 色系 | 保持琥珀色，规格 §10 记明理由 |
| A | 瓷砖组件里不再使用的未读角标分支（讨论项） | 属实：已无调用方传入 | 已删除该参数与分支 |
| B | `validation.types.invalid` 缺双语资源（中） | 属实：三份语言资源均无此键，缺失时原样返回键名 | 已补中英默认三份，控制器测试断言中英文案 |
| B | 三级引擎过时注释（低） | 属实 | 已改写 |
| B | 测试上下文缓存上限的全量套件交互（⚠） | 证据已有：该设置是在远程测试床跑全量集时为治内存溢出加的，加上后全量集 2983 项 0 失败 | 无需处理 |
| C | 已读后摘要行未读数不刷新（中） | 属实：读代码确认两条已读路径都没刷摘要；首轮走查看到的“归零”是牧场页实时信号监听顺手刷的 | 已补刷新，两个新测试锁定；红绿对照成立 |
| C | `refresh()` 代际检查顺序（低） | 属实：主干既有 | 已改为先检查后写入，新测试用乱序响应锁定；红绿对照成立 |
| C | 两条 ⚠ 标注 | 不构成现行错误：服务端按整数输出；拆解回退逻辑常规路径有测试 | 不改 |
| D | 计数卡注释说得过满（低） | 属实：计数卡沿用既有口径，不计“今日已处理”的行，而默认列表包含 | 已改注释 |
| D | 旧测试注释残留旧判定方式（低） | 属实 | 已改注释 |
| D | 控制器对资产筛选值不做大小写归一（检查项附注） | 属实，既有行为，不在裁决范围 | 不改，记录备查 |

数值测试结果：修正前，当前态 18 项不等；修正后，三个状态共 114 项逐项相等。文字行高因 Flutter 渲染引擎取整到整像素，与原型有 0.2–0.4 像素差，这类项按半个像素容差核对。
