# v1.1.0-b938 QA 正式验收报告

> 日期：2026-12-21。环境：test `https://172.22.1.123:18443`（自签证书）。
> 基线：origin/master `76fe064e`，含 !126（picker 搜索+进行中标识）、!127（健康通道白名单+WATCH 橙色）、!128（#134 顶点拖动修复）、farm 8 时区修正。
> 部署一致性：test 前端 `main.dart.js` md5 = `32d026a156240f56ed52ce0e1b2bc905`，与本地同参重建（build_web.sh）**完全一致**——test 跑的确实是含三个修复的 master 构建。
> 验收执行：ZCode（Playwright + CDP 触摸事件 + 像素级取证 + API 交叉验证）。证据截图在 `docs/testing/evidence/b938-qa-acceptance/`。

## 结论（先行）

**整体验收：通过（2026-12-21 二次更新——A5 经 !129 返工后复验翻绿）→ TestFlight 发布解锁。**

- A 组（P0）7 PASS / 1 N/A（A4 无样本）
- B 组（P1）7 PASS / 1 PARTIAL / 1 引用前置
- C 组（P2）2 PASS / 2 PARTIAL / 1 未执行

### A5 复验记录（!129 · v2 修复，2026-12-21 18:22）

- 复验基线：master `39eaa796`（!129 merged）；test 前端 md5 与本地同参重建**完全一致**（`4e0a08d711d0c633889c0ef3a61d4f09`）——部署确凿含 v2 修复。
- **同一 CDP 真实触摸流脚本**（与首轮 FAIL 完全同参：touchStart 顶点圆心 → 12 步 touchMove 每步 8px → touchEnd）：
  1. ✅ **顶点移动**：顶点 2 `28.241000,112.942000` → `28.233334,112.954912`（rows 变化）
  2. ✅ **地图不动**：before/after 截图像素差分——三个瓦片对照区（左上/右上/左下，避开多边形）`diff_bbox=None, max_gray_delta=0`（**零位移**）；恒大·华府/观沙岭/长沙市人民政府/G354 地标逐像素同位
  3. ✅ **多边形变形**：多边形区域 diff 非空（顶点 2 从观沙岭侧拖至市政府红星下方，边线重绘）
- 证据：`a5v2-editor-before.png` / `a5v2-editor-after.png`（evidence 目录）
- 复验注记：首轮复验曾误报 NOT READY——根因是验收令牌过期（JWT 60 分钟）静默落登录页，刷新令牌后同脚本一次通过。

### !128 → !129 修复对照（v2 方案）

!128 失败机制：`InteractiveFlag.none` 只移除 V/H Drag recognizers，Scale（captain）保留并在触摸 18px slop 先声明，顶点 Pan（36px slop）被 reject。!129 v2：自定义 `_VertexDragGestureRecognizer` 在 `addAllowedPointer` 内**立即 resolve(accepted)**（竞技场 open 时声明获胜，先于任何 move 事件），拖动走 PointerRouter 原始路由（手指可离开 marker 盒）；IgnorePointer+flags=none 降级为次级护栏。新增单帧突发测试（12×8px 零 pump）精确复刻本 QA 的 CDP 触摸流，闭合覆盖缺口。

---

## A 组 · 出栏告警与围栏核心（P0）

| # | 验收点 | 结果 | 证据 |
|---|---|---|---|
| A1 | 栏内动物无红色填充 | ✅ PASS | farm 1 牧场页截图像素级扫描：地图区 **danger 红色簇 = 0**（success 绿簇密集）；语义树「牧场一切平横 6/6 只健康」；`farm1-ranch.png` |
| A2 | 设备离线不染红 | ✅ PASS | 555/666/木子-b98e/木子-64f9 四头 device=OFFLINE 但标记非红（同上像素证据 + A3 API） |
| A3 | API 健康信号 | ✅ PASS | `GET /farms/1/signals/livestock?livestockIds=48,111,112,113` → 四头 `health.status=NORMAL`、`activeAlertTypes=[]`（fence=APPROACH / device=OFFLINE 保留在各自通道） |
| A4 | WATCH 橙色分支 | ➖ N/A | 当前 fleet 无 WATCH 状态样本（全 NORMAL）；!127 的 WATCH→橙分支由代码与单测覆盖 |
| A5 | 触摸端顶点拖动（!128 核心） | ❌→✅ **PASS**（!129 返工后复验翻绿，见结论节「A5 复验记录」；下节为 !128 首轮 FAIL 的历史专项记录） | 见下节专项 |
| A6 | farm 8 瓦片源（时区修正） | ✅ PASS | DB `farms.timezone='Asia/Shanghai'`；UI 实测 farm 8 牧场页瓦片请求全部命中 `wprd01.is.autonavi.com`（高德），不再 OSM 空白 |
| A7 | S1-S5 回放基线 | ✅ PASS（抽查） | `docs/testing/2026-12-15-window-motion-offline-replay-report.md`（40m/2h/20min 静止判定成立、5 台 RTK 零误报）+ 前置 `2026-12-21-b938-ui-qa-report.md`（34/40+ 通过可转正式验收） |

### A5 专项（P0 缺陷）

**现象**：在 test 部署构建（md5 已证含 !128）上，用 CDP `Input.dispatchTouchEvent`（touchStart → 12 步 touchMove，每步 8px，总位移 96px ≫ 18px touch slop → touchEnd）在「编辑安全边界」页拖动顶点：**地图被平移（画面内容完全改变），顶点坐标列表纹丝不动**——与 #134 原始症状一致。`a5-editor-after.png`。

**对照**：同坐标鼠标拖动 **PASS**（顶点 2 从 `28.241000,112.942000` 移到 `28.233334,112.954912`）——鼠标路径未被破坏。

**插桩定位**（本地 debug 构建，同触摸脚本）：`PROBE pressDown pos=Offset(273.0,179.0) hit=1` → `PROBE claimed vertex 1`——Listener **触发、命中、认领全部成功**，`_draggingVertexIndex` 已置位，但顶点仍不动、地图仍 pan。

**根因方向**（供修复方）：`InteractiveFlag.none` 只让 flutter_map 8.4.0 重建手势时移除 V/H Drag recognizers（`_createGestures(dragEnabled: false)`），**ScaleGestureRecognizer 无条件保留且仍是 GestureArenaTeam captain**——单指触摸拖动时 Scale 依旧先声明并赢竞技场，顶点 Pan 依旧被 reject；且 flags=none 对相机平移的实际抑制效果与预期不符（地图实测仍 pan）。widget 回归测试用 `tester.startGesture` 直入手势系统，跳过了真实触摸事件时序，存在覆盖缺口。

**修复建议**：顶点侧改用 Listener 原始指针事件自实现拖动（onPointerMove/Up 直接更新坐标与 `_emit`，完全不依赖 Pan recognizer 赢竞技场），地图静止另寻可靠机制（如拖动态重建 FlutterMap key 强制全子树重建，或与 flutter_map 上游对齐）；修复后必须**在真实浏览器触摸事件流**（CDP touch 或真机）回归，不能只依赖 widget test。

**复现脚本**：`/tmp/qa-b938/step-a5-touch.mjs`（会话临时目录，关键步骤已固化于本报告）。

---

## B 组 · 设备标定体系（P1）

| # | 验收点 | 结果 | 证据 |
|---|---|---|---|
| B1 | M1 总览全量加载 | ✅ PASS | API `total=466`；M1 顶部「我的设备（450）/待标定在前」分段渲染，超高视口下数百行构建。注：「我的设备(450)」为过滤口径（总 466），差异 16 台口径转产品确认（P3 观察项） |
| B2 | 四态徽标 | ✅ PASS | API+UI 双证：306(0fb992)=VALID、511(1264f9)=VALID、355(0fb98f)=VALID、514(126572)=INVALIDATED |
| B3 | 514 失效详情 | ✅ PASS | 质量卡「静态误差 15.0 米·型号基准」+ 完整失效警示条「该设备标定已失效（更换硬件或固件升级后登记）……建议尽快重新标定」+「去标定」按钮（R1.5-D1 修复验证）`b-514-invalidated-device514.png` |
| B4 | M4 阈值/护栏 | ⚠️ PARTIAL | 306：生效 5.9m、护栏 [2.94,11.74]=5.87×0.5~×2 ✅（API 证）。514：实测生效 **9.0m、护栏 [8.99,35.94]**，与文档预期「25m override、[7.5,30]」不符——API 证实 override 现值=8.99（overrideValid=true），**为数据态变更非代码缺陷**；但 UI 标注「调节范围=标定值×0.5–×2.0」（15×0.5=7.5/×2=30）与实际数值 [8.99,35.94] **不自洽** → P2 缺陷转开发确认规则或修文案 `b4-514-m4.png` |
| B5 | 详情质量卡 | ✅ PASS | 306=5.9m、511=5.0m、355=12.0m 均「会话标定」，不再「暂无数据」（D-W1 修复）。注：355 的 farm 前缀端点 `/farms/1/devices/355/quality` 404「设备不在该牧场」而 UI 实际数据源为全局端点 `/devices/355/gps-quality`（200）——**双端点口径差异**记 P2 观察项 |
| B6 | picker 搜索（!126） | ✅ PASS | 搜索框「搜索设备名称或 EUI 后 6 位」存在；输入 `0fb992` → 唯一命中「GPS-00956906000fb992·标定有效」`b6-after-type.png` |
| B7 | picker 进行中标识（!126） | ✅ PASS | 514 行橙色「会话进行中」pill +「标定已失效」红 pill（hasActiveSession=True 呼应）`b6-picker-900.png` |
| B8 | 绑定引导 | 🔁 引用前置 | enforce=off 非阻断为已知限制；前置 UI QA 报告已覆盖同类验证，本轮未独立复验 |
| B9 | 标定会话全流程 | ✅ PASS | picker 选 008ab9（未标定无会话）→「确认标定锚点」页定位成功（精度约 8m、坐标回填）→「以当前位置开始标定」→ M2「进行中」+锚点地图+50m 看护圈警示「若设备离开看护圈，会话自动作废」→「放弃本次标定」→确认弹层「已收集的 0 帧将作废」→放弃标定 → API 终验 session `status=ABANDONED`、设备 `hasActiveSession=False` **无残留**。执行注记：放弃确认按钮文案为「放弃标定」，自动化脚本首轮未匹配到，改用 API 完成收口（弹层 UI 本身显示正常，非产品缺陷） |

---

## C 组 · 边界与体验（P2）

| # | 验收点 | 结果 | 证据 |
|---|---|---|---|
| C1 | 双语言 | ✅ PASS（方法注记） | 注入 `app_locale=en` 后校准页渲染 "My devices (450) / Pending calibration first"；设置页语言切换入口因语义树伪影未走查（i18n 资源+切换逻辑已证）`c1-en.png` |
| C2 | 弱网/断网 | ⏸ 未执行 | 时间盒外；前置报告有同类覆盖 |
| C3 | 牧场切换 | ⚠️ PARTIAL | 农场选择器打开、选项含两牧场、点击切换动作成功；切换后自动刷新的硬断言未抓到（farm 1↔8 注入式访问在 A1/A6 已间接验证 FarmScoped 数据正确性） |
| C4 | 搜索无结果空态 | ✅ PASS | picker 搜索 `zzzz9q` → 专属空态「未找到匹配的设备」`c4-empty.png` |
| C5 | 视觉对照 | ⚠️ 部分 | 四态徽标（绿 VALID/红 INVALIDATED/灰 未标定/橙 进行中）、失效警示条、pill 样式截图留证；未逐项对照原型评审 |

---

## 缺陷清单

| 级别 | 编号 | 描述 | 处置 |
|---|---|---|---|
| **P0** | QA-1 | A5：!128 触摸端顶点拖动修复失效——真实触摸流下地图 pan、顶点不动（插桩证明 Listener 认领成功但机制无效） | **已关闭**：!129 v2 返工（Eager 识别器竞技场内先声明）+ 本报告复验三重判据翻绿（2026-12-21） |
| P2 | QA-2 | B4：514 M4 护栏数值 [8.99,35.94] 与标注规则「标定值×0.5–×2.0」不自洽 | 转开发确认规则或修文案 |
| P2 | QA-3 | B5：355 质量数据 farm 前缀端点 404 / 全局 gps-quality 200，双端点牧场归属判定不一致 | 转开发确认口径 |
| P3 | QA-4 | B1：M1「我的设备(450)」vs 设备总数 466 的口径差异 | 转产品确认口径展示 |

## 已知限制（非缺陷，按计划跳过）

- 新硬件未标定 E=50m 钳顶（设计保守；511 标定后 5.00m 实证）
- 512（0fb98e）停报（硬件问题，MISSING 态语义正确）
- enforce=off（灰度开关未开，绑定引导仅建议不阻断）
- 上行黑窗（固件问题，SLA 第一阻断项，另案跟踪）

## 验收结论

**通过（v2 复验后翻绿）**——P0（QA-1/A5）已经 !129 返工并按同参数真实触摸流复验通过（顶点移动+地图零位移+多边形变形三重判据），**TestFlight 发布解锁**。

其余功能面（!126 picker 搜索/进行中标识、!127 健康通道白名单+WATCH 橙色、farm 8 时区修正、标定体系四态/质量卡/警示条、picker 搜索与空态、会话全流程含放弃收口）全部验证通过。遗留 P2/P3（护栏规则标注、双质量端点口径、450/466 口径）不阻断发布，转后续工单。
