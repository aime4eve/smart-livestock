# #141 P1b 设备定位校准——集成测试报告

- 日期：2026-12-19
- 执行者：ZCode（自动化集成测试；只测试不修码）
- 提示词：`docs/testing/zcode-integration-test-prompt-2026-12-19.md`
- 环境基线：master `38f57d3a`（!117）；dev UI=19443（含校准前端）、test API=18443（真实标定数据：306=5.87 / 514=7.59 / 511=50.00）
- 证据目录：`docs/testing/evidence/141-p1b/`（ui/ + api/）

## 1. 用例 × 结果矩阵

| 编号 | 用例 | 结果 | 备注 |
|---|---|---|---|
| A-M0 | 「我的」页入口行 + 待标定角标 | **通过** | 入口行「设备定位校准」+「71 台待标定」；`calibrationEntryTileTitle`/`calibrationEntryPendingBadge` 与界面逐字一致（M0-入口.png） |
| A-M1 | 概览页：型号基准卡 / 设备行格式 / 排序 | **通过（部分覆盖）** | 型号静态误差基准 15 m 卡、「我的设备（71）按误差从小到大」、行=名称·类型·EUI 尾号+徽标+从未标定/上次标定；**来源徽标多样性未覆盖**（dev 库 71 台全部未标定，仅有「型号基准」徽标；test 网页包为 b922 不含校准前端）——见缺陷/缺口 #4 |
| A-M1b | 行点击 → 调节页（M4 入口） | **通过** | M1 行点击打开「预警误差调节 · {设备名}」独立页（带返回键）；实际落地为列表中另一行设备（自动化坐标偏移，人工无此问题，见观察 O3） |
| A-M4 | 调节页要素：生效阈值 / 护栏滑杆 / 区间标注 / 灵敏度预览 / 保存 | **通过** | 当前生效阈值 15 m+「型号基准」徽标；调节范围 7.5–30 m（标定值 × 0.5 – × 2.0）；滑杆两端虚线护栏+区间标注 7.5 m（更灵敏）/30 m（更安静）；灵敏度预览「暂不告警↔出栏告警」渐变条；未改动时保存按钮置灰（诚实 UX） |
| A-M4b | 拖动滑杆 → 保存调节 → 反馈 | **通过** | 滑杆拖动 15 → 19.8 m；保存后 PUT 200（nginx 日志实测）、生效阈值更新为 19.8 m、反馈文案「调节已保存」 |
| A-M4c | 清除调节 → 回落基线 | **缺陷候选 D1** | 保存成功后页面**未出现「清除调节」入口**（提示词 M4 预期存在；API `DELETE /threshold-override` 功能正常，Part B 已验）。已在无标定基线设备上验证；若产品定义"清除入口仅标定设备呈现"需在提示词/原型澄清。dev 自建 override 已按护栏用 API 删除并复核回落 |
| A-M4d | 基线提示文案方向 | **通过** | 语义树精确串=「默认 15 m。调高减少误报但延迟发现；调低更快发现但可能多报。30 天内可随时改回。」与 arb `thresholdOverrideHint` 一致、物理语义正确（初看截图小字误读为方向颠倒，以语义树正本为准） |
| A-M2 | 会话流：创建→锚点→M2→放弃 | **阻塞** | 「开始新标定会话」按钮在自动化下无法激活（语义 dispatch / 真实鼠标 / focus+Enter / focus+Space 四法均未触发；超高视口下该节点语义 rect 为占位值致坐标不可靠——AXMode 大列表语义已知怪癖）。人工点击应可用；建议人工走查补此场景（含浏览器定位授权） |
| A-M2b | 完成标定 INSUFFICIENT 态 | **阻塞** | 同上（依赖会话创建） |
| A-牧场切换 | 切换后 M1 自动刷新 | **通过** | farmId 注入切换 HKT 主牧场 → South Hill Ranch：页头牧场名切换、列表按新牧场重新拉取（两牧场同名种子设备、均未标定，数量相同属种子设计）；farm 3 对 owner 为 AUTH_FORBIDDEN（跨租户正确拒绝） |
| B1 | 306（0fb992）quality | **通过** | `eStaticM=5.87`、`eStaticSource=CALIBRATION_SESSION`、`lastSession` 非空（29 帧 P90=5.87） |
| B2 | 514（126572）quality | **通过** | `eStaticM=7.59`、source 同上；**quality 响应中无包络字段**——"包络 DEFAULT/30 m"属设备详情 UI 呈现，dev 库无此设备、test 无新前端 → 未覆盖（见缺口 #4） |
| B3 | 511（1264f9）quality | **通过** | `eStaticM=50.0`（[5,50] 钳顶）、`eStaticSource=CALIBRATION_POINT`；护栏联动 [25,100] |
| B4 | override 往返（306） | **通过** | PUT 8.0（区间 [2.94,11.74] 内）→ 200；GET `overrideM=8.0 / overrideValid=true / currentBaselineM=8.0`；**DELETE 200 → GET overrideM=null、currentBaselineM=5.87 回落**（清理完成，护栏遵守） |
| B5 | 护栏 400 | **通过** | PUT 999 → 400 `VALIDATION_ERROR「调节值超出护栏区间：合法范围 2.94 – 11.74 米」`——含"护栏区间"与合法范围 |
| B6 | 未知设备 404 | **通过** | GET 999999 → 404 `RESOURCE_NOT_FOUND「设备不在该牧场或未安装」` |

统计：**通过 13 / 缺陷候选 1 / 阻塞 2**（阻塞均因自动化限制，附人工走查指引）。

## 2. API 断言实际响应摘录（完整原文在 `evidence/141-p1b/api/`）

```jsonc
// B1 GET /farms/1/devices/306/quality（quality-306.json）
{"eStaticM":5.87,"eStaticSource":"CALIBRATION_SESSION","lastSession":{"startedAt":"2026-12-18T16:09:50Z","endedAt":"2026-12-19T01:14:25Z","frameCount":29,"eP90M":5.87},
 "threshold":{"overrideM":null,"overrideValid":false,"guardrailMinM":2.94,"guardrailMaxM":11.74}}

// B4 PUT /farms/1/devices/306/threshold-override {"meters":8.0} → 200
//     GET 复核：overrideM=8.0, overrideValid=true, currentBaselineM=8.0
//     DELETE → 200；GET 复核：overrideM=null, currentBaselineM=5.87

// B5 PUT {"meters":999} → 400
{"code":"VALIDATION_ERROR","message":"调节值超出护栏区间：合法范围 2.94 – 11.74 米"}

// B6 GET /farms/1/devices/999999/quality → 404
{"code":"RESOURCE_NOT_FOUND","message":"设备不在该牧场或未安装"}
```

## 3. 缺陷 / 候选清单

| 编号 | 级别 | 标题 | 复现 | 期望 vs 实际 | 证据 |
|---|---|---|---|---|---|
| D1 | 中（候选） | M4 保存成功后无「清除调节」入口 | dev：M1 → 任一设备行 → 调节页 → 拖滑杆 → 保存调节（PUT 200、提示「调节已保存」）→ 页面仅剩「保存调节」，无「清除调节」 | 提示词预期保存后可「清除调节」回落基线；实际无入口，用户只能拖回基线值再保存（留下 override=基线值记录，无法真正清除）。API DELETE 功能正常 | M4-保存后-19.8m-调节已保存.png；清理记录 api/override-delete（dev id=12，已复核回落） |
| O1 | 观察（非缺陷） | PUT 响应体回显旧值 | PUT override 后响应 `thresholdOverrideM:null` | 提示词断言以 GET 为准（已通过）；建议 PUT 响应回显新值 | api/override-put-306.txt |
| O2 | 观察（非缺陷） | M1 列表含 quality 404 的设备 | dev M1 加载时 devices 133/135/137/141 的 quality 404（"不在该牧场或未安装"），前端按型号基准兜底显示 | 设备清单与 quality 归属口径不一致，属数据一致性观察 | nginx 访问日志（12-19 08:29 UTC 段） |
| O3 | 观察（非缺陷） | 自动化坐标点击存在行偏移 | 脚本点击 A 行打开 B 行调节页 | 人工点击无此问题（AXMode 语义层自动化已知怪癖） | — |

## 4. 覆盖缺口（环境/自动化限制，非缺陷）

1. **来源徽标多样性**（会话标定=绿 / 标定点=蓝 / P6=蓝）：dev 库 71 台全未标定、test 网页包为 b922 无校准前端 → 未能在 UI 呈现，仅「型号基准」徽标有截图。
2. **514 包络 DEFAULT/30 m 呈现**：同上（test 无新前端；quality API 亦无包络字段）。
3. **M2 会话流 / INSUFFICIENT**：自动化受阻（A-M2/A-M2b），需人工走查：M1 → 开始新标定会话 → 选设备 → 允许浏览器定位 → M2（蓝锚点+50 m 虚线圈+帧群中心环+n/20 进度环+作废警告卡）→ 放弃本次标定 → 确认；另走一次 完成标定 看 INSUFFICIENT（一次即可）。

## 5. 护栏遵守情况

- ✅ dev 自建 override（DEV-GPS-012，19.8 m）已用 API DELETE 删除并复核回落（无 override 态）。
- ✅ test 306 的 override 往返已完成删除并复核（5.87 回落）。
- ✅ 未创建任何已 finish 的标定会话（会话流自动化受阻，未产生会话数据）。
- ✅ 除提示词许可的写操作外无任何数据修改。

## 6. 整体结论

**后端 API（Part B）6/6 全部通过**——静态误差三层来源（会话标定/标定点/型号基准）、钳顶、护栏校验、override 往返与清理、错误路径均符合预期，真实标定数据链路可信。**前端 UI（Part A）核心路径通过**：入口/概览/调节页要素完整且 i18n 文案与实现正本逐字一致，滑杆拖动-保存-反馈链路真实可用；**1 个缺陷候选（D1 清除调节入口缺失）+ 2 项自动化阻塞场景**待人工走查补充。发现的 404 设备混入列表（O2）建议开发侧核对设备清单与 quality 归属的一致性口径。
