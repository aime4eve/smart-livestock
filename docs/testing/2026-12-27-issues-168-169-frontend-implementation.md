# 议题 #168 / #169 前端包 实施记录

| 项 | 内容 |
|---|---|
| 日期 | 2026-12-27 |
| 议题 | GitLab #168 第 1、2、3 项；GitLab #169 第 1、2、3、4 项 |
| 分支 | fix/issues-168-169-frontend（自 master 322e8dbc 拉出） |
| 范围 | 仅前端（Flutter），中英文文案同步；不改后端、不改接口 |
| 证据目录 | `docs/testing/evidence/issues-168-169-frontend-2026-12-27/`（13 张截图、2 份实测结果） |
| 执行 | 子智能体按任务串行实施（F1–F5），主智能体逐任务评审并独立复核；主智能体在 dev 上做浏览器实测 |

## 一、结论

七项全部修复并通过验证：单元与组件测试、全量预检、dev 上中英文实测。同议题的其余三项不在本包：#168 第 4 项（鉴权）单独一个合并请求，#168 第 6 项（后端）单独一个合并请求，#168 第 5 项是 test 环境数据，未处理。

## 二、逐项改动

| 议题.项 | 改动 | 文件 |
|---|---|---|
| 168.1 严重告警弹层的时间早 8 小时 | 那一行改走统一的时间入口（parseApiTime）；抽出一个可测试的小函数并加单测 | lib/features/pages/ranch_page.dart |
| 168.2 英文「我的」页未翻译 | 订阅状态在数据入口统一转小写（后端发大写枚举名）；补免费版、已暂停、续费失败三种状态的文案与配色；“无限制”改用已有文案键；编辑按钮的读屏名称、编辑资料弹窗里的写死中文全部改为文案键 | lib/core/models/subscription_tier.dart、subscription_status_card.dart、usage_progress_bar.dart、lib/features/pages/mine_page.dart、lib/core/widgets/phone_field.dart |
| 168.3 告警中心分组卡英文副标题被截断 | 三张卡改用瓷片专用的英文短标签键（中文不变） | lib/features/alerts/presentation/widgets/alert_workbench_view.dart |
| 169.1 审计日志时间列显示世界时原始串 | 走统一时间入口，显示到分钟；解析失败回显原串 | lib/features/admin/audit_log/presentation/audit_log_page.dart |
| 169.2 展开后的三个标签写死中文 | 新增三个文案键 | 同上 |
| 169.3 「操作类型」下拉缺类型 | 补 8 种、去掉 2 个无效选项（23 → 29）；对齐测试同步 | 同上；audit_log_action_filter_test.dart |
| 169.4 日期范围无法清除 | 选了范围后在日期按钮旁出现清除按钮（有读屏名称）；清除后需按「查询」才生效，与页面既有交互一致 | 同上 |

### 与原议题不同的三处

| # | 原议题写法 | 实际处理 | 原因 |
|---|---|---|---|
| 1 | 168.2 “英文界面三处未翻译” | 根因是一个大小写问题：后端发的订阅状态是大写，界面按小写比较。修复后，状态徽标恢复显示文案，订阅卡片上的续订、取消按钮与有效期这一行也开始显示——它们此前从未显示过 | 用户已拍板“连同按钮一起修” |
| 2 | 169.3 “缺 4 种” | 实际缺 8 种（另有仿真数据控制台的五种操作），并且有 2 个选项是事件类型而不是操作类型，选了永远筛不出记录 | 用户已拍板“补 8 去 2” |
| 3 | 168.3 “英文副标题被截断” | 用瓷片专用的英文短标签：Breach · tamper、Near · offline、AI · no ticket | 用户已拍板；省略了“疫病”“低电”两个词 |

### dev 实测时发现并一并处理的两处（议题里没有）

- 编辑资料弹窗的字段标签显示不全。中文界面下“用户账号（登录用，改需验···”等三条本来就显示不全（存量问题），英文同样被截断。处理：标签用短词，说明挪到输入框下方的辅助文字，中英文一起理顺。为此给公共的手机号输入组件加了一个可选的辅助文字参数（默认不传，其他调用处不受影响）。
- 英文“Upgrade Plan”按钮在手机宽度下折成两行。这个按钮此前从未显示过，英文排版没人调过。处理：两个按钮的宽度分配由 1:1 改为 3:2（网页端实际字体比打包字体更宽，等宽仍会折行）。

## 三、验证记录（实际执行的命令与结果）

| 步骤 | 命令 | 结果 |
|---|---|---|
| 文案生成 | flutter gen-l10n | 零缺失、零报错 |
| 静态检查 | flutter analyze（改动文件） | 改动文件零问题；全工程 66 条均为既有的信息与警告级提示 |
| 目标测试 | flutter test（审计日志、告警中心、订阅、「我的」页、模型与契约测试） | 排版收尾前 231 项通过；排版收尾后相关目录 98 项通过 |
| 全量预检 | 仓库根目录 ./scripts/precheck-ci.sh（排版收尾之前） | 全绿：后端全量单测通过；前端测试 1373 项通过 |
| 全量测试（排版收尾之后） | 与预检同一条命令：排除 test/e2e 与 golden 标签，CI=true | 1375 项通过，4 项跳过 |
| 构建网页包 | Mobile/mobile_app/build_web.sh | 成功；安装包目录已打进网页包 |
| 部署 dev | 仅网页：同步网页包到服务器部署目录，只重建 dev 的 nginx 容器 | 容器内网页包校验值等于本地构建；dev 的后端容器与 test 的网页包均未改动 |
| 浏览器实测（dev，中英文各一遍） | 见下表 | 七项全部通过 |

### dev 浏览器实测（牧场主种子账号，手机视口宽 390；审计日志用平台管理员，桌面视口）

| 议题.项 | 英文界面 | 中文界面 | 截图 |
|---|---|---|---|
| 168.1 | 严重告警弹层显示“12/8 15:20”；接口里这条告警的时间是 12 月 8 日 07:20（世界时），换成北京时间正是 15:20 | 同左 | 07、08 |
| 168.2 | 徽标“Active”；“Valid until 2027-01-07”；“Unlimited”；“Upgrade Plan”“Renew”“Cancel Subscription”均一行显示；编辑资料弹窗标题、标签、辅助文字、取消、保存全部英文，页面无中文残留（牧场名除外） | “已订阅”“有效期至”“无限制”；“升级套餐”“续费”“取消订阅”；弹窗标签与辅助文字完整 | 01–04 |
| 168.3 | 四张卡副标题“Breach · tamper”“Near · offline”“AI · no ticket”“Closed today”完整显示，无省略号 | 四条中文副标题与改动前一致 | 05、06 |
| 169.1 | 时间列显示“2026-12-26 06:33”这样的本地时间，没有原始串 | 同左 | 09、10 |
| 169.2 | 展开后标签为“Event ID / Event Type / Details” | “事件ID / 事件类型 / 详情” | 09、10 |
| 169.3 | 下拉共 29 项，与代码清单一致；两个无效选项不在，8 个新增项都在（高视口下读全清单） | 同左 | 11 |
| 169.4 | （中文界面走通）选范围后清除按钮出现；点击后回到「选择范围」、按钮消失；再点「查询」，请求里不再带时间参数 | 已验证 | 12、13 |

说明：169.4 的英文界面没有在浏览器里走通，原因是实测脚本没有正确定位英文日期选择器里的保存按钮，属脚本问题；该控件的行为由组件测试覆盖（英文与中文各自的用例）。

## 四、已知限制与遗留

- dev 上这个网页包的登录页版本串仍是 1.0.1-b922（取自仓库里的发布号文件，本次没有发版）。
- App（iOS、Android）要等下次发版才会带上这些前端改动。
- 三个原有的长副标题文案键保留未删（代码里已无引用）。
- 审计动作在后端没有集中定义，前端的下拉清单与对齐测试仍需人工与后端保持同步；后端集中定义并接口下发属于后续待办。
- 168.2 恢复显示的订阅按钮（升级、续订、取消订阅）此前从未在界面上出现过，本次只验证了“显示出来、文案正确、一行排布”，没有在 dev 上实际点击走完续订或取消流程（会改订阅数据）。建议 test 部署后由 QA 点一遍。
- 「我的」页订阅卡片显示“合计 $220.80”，而牲畜数量是“无限制”——属业务数据展示，未在本次范围内核对。

## 五、上线所需

- 日志与监控：无新增后端日志；纯前端改动。
- 回滚：回退本合并请求并重新构建、部署网页包即可。
- 部署注意：dev 与 test 在服务器上共用同一个部署目录，网页包也在其中。本次为验证只把网页包部署到了 dev；test 的网页包没有变化，但共用目录里现在是这次的网页包，下次对 test 做仅后端部署时会一并带上，部署前需要按既有做法核对网页包校验值。

<details><summary>研发核对用（QA 可跳过）</summary>

- 168.1：ranch_page.dart 里新增顶层函数 formatSevereAlertOccurredAt，内部用 parseApiTime 与 formatMdhm。
- 168.2：SubscriptionStatus.fromJson 对 status 做 trim 与 toLowerCase；契约测试的断言同步改为小写。
- 168.3：新增 workbenchImmediateTileSub、workbenchFieldTileSub、workbenchObserveTileSub；组件测试在 390 宽、真实字体下断言副标题的 RenderParagraph 没有超出最大行数。
- 169.1：parseApiTime + formatYmdhm。169.4：Key 为 audit-log-clear-range 的 IconButton，tooltip 取 auditLogClearRange。
- 新增文案键：auditLogDetailEventId、auditLogDetailEventType、auditLogDetailDetails、auditLogClearRange、mineEditProfile、mineEditFieldName、mineEditFieldAccount、mineEditFieldPhone、mineEditFieldEmail、mineEditFieldCurrentPassword、mineEditHintAccount、mineEditHintPhone、mineEditHintEmail、mineEditHintCurrentPassword、mineProfileAccount、mineProfileEmail、mineProfileUpdated、subscriptionStatusFree、subscriptionStatusSuspended、subscriptionStatusRenewalFailed、workbenchImmediateTileSub、workbenchFieldTileSub、workbenchObserveTileSub。
- 实测脚本的一个教训：在 testWidgets 里直接等待真实文件读取（加载字体）会永久挂起，要放进 tester.runAsync。

</details>
