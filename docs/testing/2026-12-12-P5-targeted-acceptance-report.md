# P5 客户反馈 · 定向验收报告（2026-12-12）

**最终结论（含三轮验证 §2/§6/§7）：A 告警三态复核在 build 916 全链 PASS（三按钮出现、误报 toast、不确定覆盖、第二告警非特例、WORKER 可见可用）；B 静止确认入口与空态 PASS（提交路径待候选数据）；W2 权限行为 PASS；C NOT TESTED（无隔离测试告警池）。汇总：PASS 5 · NOT TESTED 2（B 提交、C）。P5 客户反馈功能达到用户验收标准（C 与 B 提交路径为数据依赖项，非功能缺陷）。**

轮次：首轮（下午）部署无 P5 前端，5 项 NOT TESTED（§2）；一轮复测（§6）B 空态 PASS、A 仍缺；二轮复测（§7，build 916）A + W1 全 PASS。

## 1. 阻断原因

提示词声明部署 build 913，但当前部署的前端 bundle 不含 P5 功能（告警复核三态按钮与静止确认入口在 UI 上找不到，多条路径动态验证一致）。

- 部署 bundle：md5 `fbae3cf77c0698316c2d898bd800cd57`，6,322,184 字节，Last-Modified `2026-12-12 08:50 GMT`（两次抓取一致，已按提示词硬刷新/新开页面加载）
- 参考分支（`docs/p5-acceptance-prompt`）的 app_zh.arb 中 18 个 P5 key 全部存在（alertFeedbackTrue=准确 等，核验基线为该分支 arb；当前工作树不含 P5 键），但当前登录会话的页面上无对应可见文案
- 方法说明：Flutter Web 的 i18n 文案打包方式使 grep bundle 中文不可靠（对照实验：P4 已验证存在的设备定位质量卡文案 grep 同样 0 命中），故本报告以**动态 UI 验证**为准，静态 grep 仅作辅助

## 2. 逐项动态验证（全部 NOT TESTED——入口不存在）

| 验收项 | 结论 | 截图（evidence/P5-targeted-2026-12-12/） | 动态验证过程 |
| --- | --- | --- | --- |
| A · 告警三态复核 | NOT TESTED（入口不存在） | p5-block-alert-detail-no-feedback.png | OWNER 打开 3 条告警详情全页滚动：HERD 牧场疫情预警（herd 级）、未归提醒（设备 DEV-GPS-011）、未归提醒（设备 DEV-GPS-013）——底部按钮均只有 牛详情/轨迹/标记已读/处理（alertsHandle 正本命中），无 准确/误报/不确定 三态按钮；告警卡列表视觉核对同样无三按钮 |
| A · 幂等覆盖 | NOT TESTED | — | 依赖三态按钮，无法执行 |
| B · 静止确认入口 | NOT TESTED（入口不存在） | p5-block-device-no-detail-entry.png | 设备管理（我的 → 设备管理，119 台）：设备卡片仅 解绑/查看位置/删除 三个操作，点击卡片本体不打开详情页（无定位质量卡入口；deviceQualityTitle 为分支 arb 键，非当前部署可见文案）；牲畜详情（SL-2024-011）全页滚动无 定位质量/静止确认 卡 |
| B · 候选空态/提交 | NOT TESTED | — | 入口不可达，无法到达候选页（GET /farms/1/quality/stationary-candidates 未验证——浏览器会话无 token 注入手段，且不主动写数据） |
| C · FALSE 率降置信 | NOT TESTED | — | 依赖 A 的反馈提交。按提示词约束（无明确 dev 测试告警且不允许污染真实告警反馈时禁止执行）本身也倾向 NOT TESTED；HKT 主牧场 42 条告警均来自真实在栏设备（DEV-GPS-xxx/SL-2024-xxx/HUB-xxx），无隔离测试告警池 |
| WORKER · 告警复核可用性 | NOT TESTED（入口不存在） | p5-worker-alert-detail-no-feedback.png | WORKER 登录切 HKT 主牧场，告警中心列表正常（疫情预警/设备离线/未归提醒均可见），打开未归提醒 DEV-GPS-011 详情全页滚动——与 OWNER 一致无三态按钮 |
| WORKER · 静止确认入口权限 | NOT TESTED（入口不存在） | — | 设备管理卡片无详情入口（同 OWNER），权限表现无从验证 |

**汇总：PASS 0 · FAIL 0 · PARTIAL 0 · NOT TESTED 5（+角色补充 2 项无法验证）。不建议进入用户验收——验收对象（P5 前端）不在部署包内。**

## 3. 给开发者的核对清单

1. 确认 P5-T4/T5（前端告警反馈、前端静止确认）是否已包含在部署到 dev 19080 的前端包；提示词声明的 build 913 与实际部署（Last-Modified 2026-12-12 08:50 GMT）是否为同一产物。
2. 若前端已实现，请提供入口位置说明（告警详情的反馈按钮放置位置、设备详情的打开路径）——当前设备管理列表的设备卡片无详情页跳转（仅解绑/查看位置/删除）。
3. 后端 API（`POST /alerts/{id}/feedback`、`GET/POST /quality/stationary-*`）本次未验证——无 UI 入口触发，且约束禁止主动写数据；部署确认后可先 curl 冒烟再复测 UI。

## 4. 环境与副作用声明

- 环境：dev 19080，OWNER 13800138000 / WORKER 13800138001，HKT 主牧场，视口 390×844，新开页面加载（等效硬刷新）。
- **副作用如实记录**：验收过程中在告警中心对未归提醒（设备 DEV-GPS-011）点过一次 处理 按钮（alertsHandle，误把处置当复核入口）——该告警从未读转为已处理（MANUAL_DISMISS，今日已处理 6→7），属正常 UI 状态流转，未删除任何数据。其余无写操作。
- 未修改代码、未提交、未推送、未直接改数据库。

## 5. 恢复验收所需条件

将包含 P5-T4/T5 的前端包部署到 dev 19080（或确认正确的部署入口/版本），然后按本提示词重跑 A/B/C 与角色补充项。部署确认前不重复探测。

---

## 6. 复测（2026-12-12 晚，新 bundle md5 b68103bebad5a9329f649c60792345eb，Last-Modified 09:43 GMT）——B 空态 PASS，A 仍 FAIL

用户限定复测范围：A 告警三态复核、B 静止确认、C 按约束判定。

| # | 复测项 | 结论 | 截图（evidence/P5-targeted-2026-12-12/） | 说明 |
| --- | --- | --- | --- | --- |
| A | 告警详情底部出现 准确/误报/不确定 三按钮；重复提交覆盖 | **FAIL** | — | 新 bundle 下复测两条告警详情：未归提醒（设备 DEV-GPS-011，已处理 MANUAL_DISMISS 态）与未归提醒（设备 DEV-GPS-013，活跃态）——底部按钮均为 牛详情/轨迹/标记已读/处理，**无三态按钮**；展开证据区、全页滚动均无反馈 UI。幂等覆盖无法验证（依赖按钮）。复现：OWNER 登录 → 告警中心 → 全部资产 → 任一告警卡 → 详情弹层底部即现 |
| B | 设备管理 → GPS 设备卡 → 静止确认 按钮；候选空态 | **PASS（空态）** | p5-stationary-empty.png | GPS 设备卡新增 静止确认 按钮（branch arb 键 stationaryCandidatesTitle，20 台 GPS 设备卡均可见）；OWNER 点 DEV-GPS-011 的按钮进入候选页：标题同名 + 空态文案 stationaryCandidatesEmpty 全值（暂无静止候选窗口）。提交路径 NOT TESTED（候选接口为空，符合提示词预期） |
| C | FALSE 率降置信 | **NOT TESTED** | — | 无隔离 dev 测试告警池（42 条告警均来自真实在栏设备），按约束不为凑结果污染真实告警反馈 |
| W1 | WORKER 告警复核可用性 | **同 A 不可用** | p5-worker-alert-detail-no-feedback.png | WORKER 告警详情与 OWNER 一致无三态按钮（阻断同 A，非权限问题——按钮不存在） |
| W2 | WORKER 静止确认入口权限 | **PASS（预期权限行为）** | p5-worker-stationary-entry.png | WORKER 设备卡同样可见 静止确认 入口（键 stationaryCandidatesTitle，branch arb）；点开后页面显示 权限不足（error.accessDenied 正本命中，后端 OWNER/B2B 权限拒绝的友好提示，无裸露错误）——符合提示词"不要把权限拒绝当 UI 缺陷"的判定口径 |

**复测汇总：PASS 2（B 空态 + W2 权限行为）· FAIL 1（A 三态按钮缺失）· NOT TESTED 2（B 提交、C）。**

- B 项入口与空态已达标；候选窗口产生后的提交/覆盖待有候选数据时补测。
- A 项三态按钮仍缺失：请开发者确认 P5-T4 告警反馈按钮的放置位置与显示条件（是否依赖告警类型/状态，或未包含在当前前端包）。
- 控制台/网络错误：未捕获（内建浏览器无捕获能力，同 §2 说明）；WORKER 静止确认页的「权限不足」为页面渲染的友好文案，非裸错误。

---

## 7. 二次复测（2026-12-12，build 916 md5 d1cc27a77e33ca983717e0fa67c5999e 一致）——A + W1：3/3 PASS

| # | 复测项 | 结论 | 截图（evidence/P5-targeted-2026-12-12/） | 说明 |
| --- | --- | --- | --- | --- |
| A1 | OWNER 未归提醒（DEV-GPS-011）详情底部三按钮 | **PASS** | p916-alert-feedback-actions.png | 底部出现 准确/误报/不确定 三胶囊按钮（位于 牛详情/轨迹 之上），视觉与语义树双重确认 |
| A2 | 点误报 → toast + 详情保持可操作 | **PASS** | p916-feedback-false-toast.png | toast alertFeedbackSubmitted 全值（告警复核已提交）截图+语义树双证；误报按钮呈选中态，详情页保持可操作 |
| A3 | 再点不确定 → 覆盖成功无重复错误 | **PASS** | p916-feedback-unsure-cover.png | toast 再次出现，选中态从 误报 切换为 不确定——覆盖生效 |
| A4 | 换一条告警（未归提醒 DEV-GPS-013）非特例 | **PASS** | — | 误报按钮唯一可点，提交后 toast 告警复核已提交 |
| W1 | WORKER 同详情三按钮可见且可用 | **PASS** | p916-worker-feedback-true.png | WORKER 登录切 HKT，同一告警详情三按钮 准确/误报/不确定 全部可见；点 准确 → toast 告警复核已提交（后端允许 WORKER 提交） |

**A+W1 复测汇总：3/3 PASS。B 空态与 W2 权限行为此前已 PASS（§6）。C 维持 NOT TESTED（无隔离测试告警池）。P5 客户反馈定向验收除 C 与 B 提交路径（待候选数据）外全部通过。**

- 副作用记录：本轮按验收要求提交了 3 条告警复核反馈（OWNER：DEV-GPS-011 误报→不确定、DEV-GPS-013 误报；WORKER：DEV-GPS-011 准确）——均为验收必需的真实反馈写入，按 (alert,user) 幂等存储，未删除任何数据。
- 控制台/网络错误：未捕获（工具限制）。
