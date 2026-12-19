# 任务：设备定位校准功能（#141 P1b）集成测试

> 用途：交给 ZCode 执行的集成测试提示词（2026-12-19 生成）。
> 生成时环境基线：master 38f57d3a（!117 已合并）；dev 含新前端（main.dart.js md5 已核）；test 含真实标定数据（306=5.87 / 514=7.59 / 511=50.00）。

你是测试执行者。对智慧畜牧「设备定位校准」新功能做端到端集成测试，产出结构化测试报告。**只测试、不修码**；发现缺陷如实记录并附证据。

## 环境

| 项 | 值 |
|---|---|
| UI（dev，含新前端） | `https://172.22.1.123:19443`（自签证书，浏览器需点「高级→继续前往」） |
| API（test，含真实标定数据） | `https://172.22.1.123:18443/api/v1`（curl 加 -k） |
| 登录账号 | 手机号 `+8613800138000` / 密码 `123`（owner 角色，两个环境通用） |

功能入口：App 底部「我的」→「设备定位校准」（M0）；设备管理→设备详情→「设备定位校准」卡片（入口 2）。

## Part A：UI 走查（dev，19443）

按序走完并**每步截图**（文件名 M0-入口.png、M1-概览.png…）：

1. **M0**：「我的」页存在「设备定位校准」入口行；有待标定设备时显示橙色角标。
2. **M1 概览**：型号基准卡（15 m）；设备列表每行 = 设备名 · 类型 · EUI 后 6 位（如 0fba16）+ E 值 + 来源徽标（会话标定=绿 / 标定点=蓝 / P6=蓝 / 型号基准=蓝）+ 上次标定时间或「从未标定」。点行进设备详情。
3. **M4 调节**（设备详情页内嵌）：当前生效阈值卡 + 护栏滑杆（两端虚线护栏，区间标注）；拖动滑杆→「保存调节」→ 出现保存反馈；再「清除调节」→ 回落基线值。
4. **会话流（创建→放弃）**：M1「开始新标定会话」→ 选设备 → 锚点获取页（浏览器会请求定位权限——**允许**；若拒绝走失败文案路径也记录）→ 创建成功进 M2：地图（蓝锚点 + 50 m 虚线圈 + 帧群中心环）、进度环（n/20）、作废警告卡 → 点「放弃本次标定」→ 确认弹窗 → 返回 M1。**M2 不要点「完成标定」**（帧数不足会走 INSUFFICIENT 态，可以走一次记录该态截图，但不要反复）。
5. **牧场切换回归**（若有第二牧场）：切换后 M1 列表数据应自动刷新。

## Part B：API 断言（test，18443，curl -k，先 POST /auth/login 拿 accessToken，Header `Authorization: Bearer <token>`）

1. `GET /farms/1/devices/306/quality` → 断言 `eStaticM=5.87`、`eStaticSource="CALIBRATION_SESSION"`、`lastSession` 非空；
2. `GET /farms/1/devices/514/quality` → `eStaticM=7.59`、source 同上（该设备包络 source 应为 DEFAULT——已知特性）；
3. `GET /farms/1/devices/511/quality` → `eStaticM=50.00`（钳顶）、`eStaticSource="CALIBRATION_POINT"`；
4. **override 往返**（用设备 306）：读 quality 拿 `threshold.guardrailMinM/MaxM` → `PUT /farms/1/devices/306/threshold-override` body `{"meters": <区间内某值如 8.0>}` → 200 → GET 复核 `threshold.overrideM=8.0, overrideValid=true, currentBaselineM=8.0` → **测试完必须** `DELETE` 同端点 → GET 复核 overrideM=null、currentBaselineM 回 5.87；
5. **护栏 400**：PUT `{"meters": 999}` → 400，消息含「护栏区间」与合法范围；
6. `GET /farms/1/devices/999999/quality` → 404。

## 已知特性（不算缺陷，核对呈现即可）

- 514 类 TB 通道设备包络显示 DEFAULT/30 m 而静态层正常——设计如此；
- 511 的 50 m 是 [5,50] 钳位上限（新硬件误差大）；
- M3「仅保存不生效」按钮不存在——服务端 finish 即生效，原型差异已裁决；
- 进度环超 20 帧显示如 24/20（弧封顶）——诚实显示设计。

## 护栏（必须遵守）

- 测完**必须删除**自建的 override；会话只创建后放弃，不 finish；
- 不改任何数据、不调用写接口（除上述 override 往返与会话创建/放弃）；
- 设备一律带 EUI 后 6 位引用（306=0fb992、514=126572、511=1264f9）。

## 产出

`docs/testing/` 下新增测试报告（markdown），含：用例×结果矩阵（通过/失败/阻塞）、每步截图（存 `docs/testing/evidence/` 对应子目录）、API 断言的实际响应摘录、缺陷清单（编号/复现步骤/期望vs实际/截图）、整体结论。发现 UI 文案与实际不符的，以界面实际文案记录并标注。
