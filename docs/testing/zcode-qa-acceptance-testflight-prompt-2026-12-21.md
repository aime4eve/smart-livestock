# 任务：v1.1.0-b938 QA 正式验收 + TestFlight 发布

> 日期：2026-12-21。test = `https://172.22.1.123:18443`（自签证书「高级→继续」）。
> 基线：master 含 !126（picker 搜索+进行中标识）+ !127（健康通道白名单+WATCH 橙色）+ !128（#134 顶点拖动修复）+ farm 8 时区修正。前端 md5 双环境已核 MATCH。

你是 QA 验收执行者 + TestFlight 发布操作者。分两阶段：**先 QA 验收，通过后打包发布 TestFlight**。

---

## 第一阶段：QA 正式验收

### 账号

| 角色 | 凭据 |
|---|---|
| owner（牧场主） | `+8613800138000` / `123` |
| 平台管理员 | `+8613800000000` / `123` |

### 验收范围（本轮新增/修复的功能，按优先级排序）

#### A. 出栏告警与围栏核心（P0——必须全过）

| # | 验收点 | 预期 | 验证方式 |
|---|---|---|---|
| A1 | 牲畜地图标记颜色：栏内动物=绿色/默认色 | **不再有红色填充**（!127 修复）；有临床告警才橙/红 | UI：farm 1 牧场页，逐头确认 555/666/木子-b98e/木子-64f9 标记 |
| A2 | 设备离线不染红：停更设备（555/666/木子） | 标记颜色与健康状态一致，设备离线仅影响 device 通道（灰色芯片/离线标签） | 同上 |
| A3 | API 健康信号：`GET /farms/1/signals/livestock?livestockIds=48,111,112,113&cursor=0` | 四头 `health.status=NORMAL`、`activeAlertTypes=[]` | curl |
| A4 | WATCH 橙色分支：如有任何 WATCH 状态设备 | 橙色（非红色）；当前 fleet 可能无 WATCH（全 NORMAL），记录即可 | UI 观察 |
| A5 | 围栏边界编辑器顶点拖动（**!128 核心修复**） | **触摸端（iPad/触屏）拖动顶点→多边形变形、顶点列表坐标更新、地图不随动**；鼠标端行为不变 | UI：进入「编辑安全边界」页（需有 boundary 围栏的站点）|
| A6 | farm 8 地图瓦片（**时区修正**） | 中国瓦片源（高德），不再空白格；如 farm 8 已删除则跳过 | UI：farm 8 牧场页 |
| A7 | S1-S5 回放测试基线 | 全绿（后台已验，QA 抽查日志即可） | CI 日志或测试报告 |

#### B. 设备标定体系（P1——新功能验收）

| # | 验收点 | 预期 | 验证方式 |
|---|---|---|---|
| B1 | M1 总览全量加载 | 466+ 台设备全部可见，可滚动/搜索到达任意设备 | UI：校准总览页 |
| B2 | 四态徽标：306（`0fb992`）/511（`1264f9`）/355（`0fb98f`）= 绿「标定有效」；514（`126572`）= 红「标定已失效」 | 逐台核对 | UI |
| B3 | 514 失效详情：质量卡=15.0 m·型号基准 + **失效警示条**（含「换硬件/固件升级」场景文案）+「去标定」 | R1.5-D1 修复验证 | UI：514 设备详情 |
| B4 | M4 调节页：306 生效阈值 5.9 m、护栏 [2.9, 11.7]、滑杆可用 | 514：25 m（override 有效）、护栏 [7.5, 30] | UI |
| B5 | 设备详情质量卡（D-W1 修复）：306/511/355 显示「静态误差 X m·会话标定」 | 不再显示「暂无数据」 | UI 逐台 |
| B6 | **picker 搜索框**（!126）：输入 EUI 后 6 位或名称子串能过滤 | 搜索 `0fb992` 命中 306；清空恢复全量 | UI：开始标定→picker |
| B7 | **picker 进行中标识**（!126）：有 IN_PROGRESS 会话的设备显示橙色「会话进行中」pill | 如 514 有会话 #6 进行中则显示 | UI 同上 |
| B8 | 绑定引导：未标定设备→绑定弹窗警示条+「去标定」→跳转 | enforce=off 不阻断 | UI：任一未标定设备 |
| B9 | 标定会话全流程（可创建一个测试会话后放弃） | 锚点定位→M2 地图+进度环→放弃→返回 | UI：picker 选设备→走完流程→放弃 |

#### C. 边界与体验（P2）

| # | 验收点 | 预期 |
|---|---|---|
| C1 | 双语言：切 English 全部新功能文案英文、切回中文恢复 | 逐字核对 5 关键词 |
| C2 | 弱网/断网：M1 不白屏、优雅降级 | 断网 12s 测试 |
| C3 | 牧场切换：列表自动刷新（FarmScoped） | 切第二牧场再切回 |
| C4 | 搜索无结果空态 | 专属文案 |
| C5 | 视觉：四态徽标颜色（绿/红/灰/橙）、警示条样式、进度环尺寸 | 目视对照原型 |

### 验收产出

`docs/testing/2026-12-21-b938-qa-acceptance-report.md`：
- A/B/C 三组用例×结果矩阵（通过/失败/不适用）
- 截图存 `docs/testing/evidence/b938-qa-acceptance/`
- 缺陷清单（P0 阻塞/P1 重要/P2 一般），P0 存在则**不进入第二阶段**
- 整体验收结论（通过/有条件通过/不通过）

### 已知限制（非缺陷，验收时跳过）

- 新硬件（511 类）未标定时 E=50 m 钳顶（设计保守）；标定后恢复真值（511 已实证 5.00 m）
- 512（`0fb98e`）停报（硬件问题，MISSING 态语义正确）
- enforce=off（灰度开关未开，绑定引导仅建议不阻断）
- 上行黑窗（固件问题，SLA 第一阻断项，另案跟踪）

---

## 第二阶段：TestFlight 发布（QA 验收通过后）

### 前提条件确认

| 项 | 确认方式 |
|---|---|
| QA 验收结论 = 通过或有条件通过 | 读第一阶段报告 |
| Apple Developer Program 有效 | Xcode → Settings → Accounts |
| App Store Connect 有已注册的 App | appstoreconnect.apple.com |

### 打包步骤

1. **同步版本号**：
   ```bash
   cd Mobile/mobile_app
   # 确认 release.number 与 build.number
   cat ../../smart-livestock-server/release.number  # 应为 922，如需改版先更新
   ```

2. **修改 ExportOptions.plist**（如当前 method=development 需改 app-store）：
   ```bash
   # 文件：ios/ExportOptions.plist
   # <key>method</key> → <string>app-store</string>
   # teamID 保持 QQC56X32GR
   ```

3. **构建 IPA（连 test 环境）**：
   ```bash
   cd Mobile/mobile_app
   DEVELOPMENT_TEAM=QQC56X32GR ./build_ios.sh test
   # 输出：build/ios/ipa/smart-livestock-*.ipa
   ```

4. **上传 App Store Connect**：
   ```bash
   xcrun altool --upload-app --type ios \
     -f build/ios/ipa/smart-livestock-*.ipa \
     --apiKey "$APP_STORE_CONNECT_KEY" \
     --apiIssuer "$APP_STORE_ISSUER_ID"
   ```
   或用 Xcode → Organizer → Distribute App → App Store Connect（TestFlight）

5. **TestFlight 处理**：上传后 Apple 处理 ~10-15 分钟，然后：
   - appstoreconnect.apple.com → My Apps → TestFlight
   - 确认新构建出现在 TestFlight 标签页
   - 添加测试者（内部/外部测试组）
   - 填写"测试内容"描述

### 版本信息

| 项 | 值 |
|---|---|
| 版本号 | 从 `build.gradle` majorVersion 读取（当前 1.0.1，如需升 1.1.0 先改） |
| 构建号 | 从 `release.number` 读取 |
| 连接环境 | test（`https://172.22.1.123:18443/api/v1`） |

### 发布后验证

- TestFlight 中新构建状态 = "可以测试"
- 测试设备安装后能登录（自签证书提示处理：首次需在 Safari 访问 `https://172.22.1.123:18443` 并信任证书，或 App 内置忽略——查 `network_security_config`）
- 核心功能冒烟：登录→牧场页→校准总览→一台设备详情

### 发布产出

`docs/testing/2026-12-21-b938-testflight-release-record.md`：版本号、构建号、上传时间、TestFlight 链接、测试者列表、冒烟结果。

---

## 护栏

- QA 验收阶段除 B9（创建后放弃测试会话）外**全程只读**；
- TestFlight 发布需确认 Apple 账号凭据可用，凭据不写入报告；
- 设备引用一律 EUI 后 6 位；
- 发现 P0 缺陷→停止第二阶段→报告并等待修复。

## 关键配置文件路径

| 文件 | 路径 | 用途 |
|---|---|---|
| ExportOptions.plist | `Mobile/mobile_app/ios/ExportOptions.plist` | 签名方法 |
| build_ios.sh | `Mobile/mobile_app/build_ios.sh` | IPA 构建脚本 |
| release.number | `smart-livestock-server/release.number` | 构建号 |
| build.gradle | `smart-livestock-server/build.gradle` | majorVersion |
| network_security_config | `Mobile/mobile_app/android/app/src/main/res/xml/` | 自签证书信任（Android） |
| Info.plist | `Mobile/mobile_app/ios/Runner/Info.plist` | iOS ATS 例外（如有） |
