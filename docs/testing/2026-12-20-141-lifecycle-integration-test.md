# 标定生命周期功能 集成测试报告（#141 后继 P1a+P1b）

- 日期：2026-12-20
- 基线：master `fa258385`（!120 P1a + !121 P1b）；test=`https://172.22.1.123:18443`（三开关默认 off/rolling/off）
- 提示词：`docs/testing/zcode-lifecycle-test-prompt-2026-12-20.md`
- 执行者：ZCode（只读优先；实际写操作仅 A6 信任起点对 306 一次并已置 NULL 恢复）
- 证据：`docs/testing/evidence/lifecycle-zcode-2026-12-20/`（ui/ 9 张截图 + api/ 10 份响应原文）

## 1. 用例 × 结果矩阵

### Part B：API 断言

| 编号 | 用例 | 结果 | 实测 |
|---|---|---|---|
| B1 | devices 列表三元组（calibrationStatus/lastSessionAt/eStaticSource） | **通过** | 306=VALID（12-19 会话）、514=VALID、511=VALID（会话 #5 攒帧中 13:42）、512=**MISSING**/MODEL_DEFAULT、355=**MISSING**/MODEL_DEFAULT——与提示词已知语义一致（512 无 COMPLETED 会话→MISSING 非失效，正确） |
| B2 | 512 回落态可见性 | **通过（端点口径偏差，见 DL-4）** | farm 级 `GET /farms/1/devices/512/quality` = `eStaticM=15.0 / MODEL_DEFAULT` ✓；提示词指定的 `GET /devices/512/gps-quality` DTO **无 eStatic 字段**（返回 source=DEFAULT / UNCALIBRATED 空行）——回落语义可观测但字段名与提示词不符 |
| B3 | 无行未绑定设备 404 | **通过（提示词前提过时）** | 355 实际有行（会话 #4 攒帧驱动）→ 200 DEFAULT 空行；真无行设备 id=143 → **404「设备暂无定位质量数据: 143」** ✓（A7 无行语义已实现）；读操作不触发行创建/更新（二次读取 updatedAt 不变） |
| B5 | A6 信任起点往返（306，唯一许可写） | **通过** | 设值 2026-12-20T00:00:00Z → 200（响应回显 effectiveSince）；未来时刻 2027-01-01 → **400**「信任起点不能晚于当前时刻: 2027-01-01T00:00:00Z」；置 null 清除 → 200；**DB 复核 effective_since=NULL（已清）** |
| B6 | A5 权限 | **通过** | owner → POST invalidation → **403**（PLATFORM_ADMIN 专属） |
| B4 | A5 失效登记破坏路径 | **按提示词默认跳过** | 只读替代：512 现成失效/缺失态核对（Part A 步骤 5） |
| B7 | enforce=off 绑定写 | **按提示词默认跳过** | enforce=on 的 409 已有 2026-12-20 演练记录 |

### Part A：UI 走查

| 编号 | 用例 | 结果 | 实测 |
|---|---|---|---|
| A-M0 | 入口行 + 待标定角标 | **通过** | 「设备定位校准」入口行 + **「91 台待标定」**角标（M0-入口.png） |
| A-M1 | 概览渲染 + 徽标 | **通过（部分覆盖）** | 型号基准卡 15 m、行格式=名称·类型·EUI 尾号+徽标；实测可见徽标：**未标定 / 标定点 / 型号基准** 三种（首行 008c93 即带「标定点」徽标）；「标定有效」徽标因 DL-1 分页缺陷未能滚动到达，「标定已失效」因 test 无 INVALIDATED 会话设备未覆盖 |
| A-M1 单请求化 | **一次 devices 请求、零次逐设备 quality** | **通过** | 网络清单实测：`/farms/1/devices?page=1&pageSize=100` ×1、`/quality` ×0（M1-Network-requests.txt 留证）——上轮 M1 拉取侧 404 冗余请求问题已随单请求化消失 |
| A-M0/M1 角标对照 | 角标数 = M1 MISSING 行数 | **缺陷候选 DL-2** | M0 角标=**91**；M1 首页（pageSize=100）MISSING=**100**；API 全库 MISSING=**463**——三个数字互不相等，角标统计口径待澄清 |
| A-M1 分页 | — | **缺陷候选 DL-1** | M1 仅发 `page=1&pageSize=100` 且无分页控件；test 牧场 466 台下第 101 台起（含全部 VALID 设备与五台验证设备）在总览不可见（超高视口 98 行全为未标定；306/514/511/512 行 0 命中） |
| A-绑定引导 | 绑定弹窗警示条 + 去标定跳转 | **阻塞（自动化限制）** | 设备页搜索框语义未命中、466 行无法滚动/翻页到达目标未标定 TRACKER；人工走查指引见 §4 |
| A-失效警示 | 512 详情质量卡警示条 | **通过（按 T15 设计记录）** | 512=MISSING（无 COMPLETED 会话）→ 质量卡显示「暂无定位质量数据，将在每日重算后生成」，无警示条——符合 plan T15 设计（警示仅 INVALIDATED/EXPIRED）；「标定已失效」警示条因 test 无该态设备未覆盖；定位校准入口卡正常（512-详情标定呈现.png） |
| A-M2 观察 | 进行中会话进度环/地图 | **阻塞** | 511 会话 #5 攒帧中，但 511 行因 DL-1 不可达；设备详情层无进行中会话视图（511-详情.png） |

## 2. API 实际响应摘录（完整原文在 evidence/api/）

```jsonc
// B1（节选）306/514/511 = VALID；512/355 = MISSING
page3: 306 | calibrationStatus=VALID | lastSessionAt=2026-12-19T01:14:25 | eStaticSource=CALIBRATION_SESSION
page5: 512 | calibrationStatus=MISSING | eStaticSource=MODEL_DEFAULT

// B2 farm 级 quality（512 失效回落）
GET /farms/1/devices/512/quality → eStaticM=15.0 | eStaticSource=MODEL_DEFAULT

// B3 真无行设备
GET /devices/143/gps-quality → 404 {"code":"RESOURCE_NOT_FOUND","message":"设备暂无定位质量数据: 143"}

// B5 A6 往返（306）
PUT /admin/devices/306/calibration/trust-start {"since":"2026-12-20T00:00:00Z","operator":"zcode-test"} → 200 {"data":{"deviceId":306,"effectiveSince":"2026-12-20T00:00:00Z"}}
PUT 同端点 {"since":"2027-01-01T00:00:00Z"} → 400 {"code":"VALIDATION_ERROR","message":"信任起点不能晚于当前时刻: 2027-01-01T00:00:00Z"}
PUT {"since":null,"operator":"zcode-test"} → 200 {"data":{"effectiveSince":null}}
DB 复核：device_gps_quality.device_id=306 → effective_since = NULL（已清）

// B6 权限
owner → POST /admin/devices/514/calibration/invalidation → 403
```

## 3. 缺陷 / 候选清单

| 编号 | 级别 | 标题 | 复现/证据 | 期望 vs 实际 |
|---|---|---|---|---|
| DL-1 | **P2** | M1 标定总览无分页，>100 台牧场其余设备不可见 | test 牧场 466 台：M1 仅发 `page=1&pageSize=100`，超高视口渲染 98 行全 MISSING；306/514/511/512（page 3–5）0 命中 | 期望：总览覆盖全部可校准设备或提供分页/筛选；实际：第 101 台起不可见且无翻页控件 |
| DL-2 | P3（候选） | M0 角标数与 M1/API 口径不一致 | 角标=91 台待标定；M1 首页 MISSING=100；API 全库 MISSING=463 | 期望三者同口径或角标注明统计基数；实际口径未明 |
| DL-3 | 观察 | gps-quality 端点 DTO 无 eStaticM/eStaticSource 字段 | B2：512 返回 source=DEFAULT/UNCALIBRATED 空行 | 提示词 B2 期望字段与该端点契约不符；回落语义经 farm 级 quality 端点证实（15.0/MODEL_DEFAULT） |
| DL-4 | 观察 | 读路径不触发行创建/更新（正常） | 355 二次读取 updatedAt 不变；143 无行 → 404 | A7「无行 404」语义按 spec 实现 ✓（提示词 B3 以 355 为例的前提过时——355 有会话 #4 驱动的行） |

## 4. 阻塞场景的人工走查指引（自动化受 AXMode 语义层限制）

1. **绑定引导**：设备管理 → 搜索一台未标定 TRACKER（如 355/`0fb98f`）→ 绑定弹窗 → 核对警示条与「去标定」跳转 → 校准页；
2. **M2 进行中会话**：511（`1264f9`）会话 #5 攒帧中——从其设备详情「设备定位校准」卡进入观察进度环 n/20 与地图锚点（只看不操作）；
3. **「标定有效」徽标**：M1 搜索 306/`0fb992`（分页缺陷修复前建议加搜索或筛选）。

## 5. 结论

**后端 API（Part B）核心断言全部通过**：列表三元组与五设备状态精确符合已知语义；A5 失效回落（512→15.0/MODEL_DEFAULT）可观测；A6 信任起点设置/未来 400/置 NULL 清除往返完整且已恢复；权限隔离（owner 403）正确；A7 无行 404 语义按 spec 实现。**前端（Part A）M0/M1/512 详情通过，发现 1 个 P2 尺度缺陷（DL-1 总览无分页，>100 台牧场设备不可见）与 1 个口径缺陷候选（DL-2）**；三项场景因自动化限制阻塞需人工走查。唯一许可写操作（A6 对 306）已按护栏置 NULL 恢复并 DB 复核。
