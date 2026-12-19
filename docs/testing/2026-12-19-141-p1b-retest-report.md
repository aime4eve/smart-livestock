# #141 P1b 修复复测报告（D1 / O1 / O2）

- 日期：2026-12-19
- 基线：master `335cc071`（!118）；dev 前端 md5 `0846d740…`（已核对与提示词一致）
- 首轮报告：`docs/testing/2026-12-19-141-p1b-device-positioning-calibration-integration-test.md`
- 证据目录：`docs/testing/evidence/141-p1b-retest/`
- 结论：**R1/R2/R3/R4 全部通过**（R1.5 失效态回归按提示词跳过并注明）

## 用例 × 结果矩阵

| 编号 | 用例 | 结果 | 关键证据 |
|---|---|---|---|
| R1 | 有效 override 的「清除调节」入口 | **通过** | 保存 18.2 m 后「保存调节」旁出现「清除调节」描边按钮；点击后「调节已清除」+ 生效阈值回落 15 m；API 复核 overrideM=null（R1-清除按钮出现.png / R1-清除后回落.png） |
| R1.5 | 失效态回归（清除失效调节按钮+琥珀提示） | **跳过（注明）** | 无法构造设备 E 变化使 override 自然失效；本轮未测 |
| R2 | PUT 响应回显新值 | **通过** | PUT `{"meters":10.0}` → 200，响应体 `thresholdOverrideM:10.00, overrideValid:true`（上轮为 null 旧值）；测完 DELETE 200，GET 回落 |
| R3 | M1 列表剔除不可校准设备 | **通过（渲染口径）** | M1 计数 71 → **37**；渲染行 id 实测 [2,101,106,109,112,114,116-126,129,136]，原 4 台 quality-404 设备（133/135/137/141）与 115 均不在渲染行；正常设备型号基准行仍显示（降级未误伤） |
| R4 | 冒烟 | **通过** | 登录 → M0 入口在 → M1 渲染正常 → 设备详情/调节入口正常；无白屏、无报错弹层 |

## R1 详细（设备 DEV-GPS-012，设备 id=12，无 EUI——列表 devEui 为空，引用以 deviceCode 为准）

1. 拖动滑杆 15 → 18.2 m（真实鼠标拖拽，语义树值同步）；
2. 「保存调节」→ PUT `farms/1/devices/12/threshold-override` 200 → 反馈「调节已保存」→ **「清除调节」描边按钮出现在「保存调节」旁**；
3. 点「清除调节」→ 反馈「调节已清除」→ 当前生效阈值回落 **15 m（型号基准）**；
4. API 复核 `GET /farms/1/devices/12/quality` → `overrideM=null`、`currentBaselineM=null`（该设备从未标定，回落即无 override 态，基线=15 m 型号默认，与首轮保存前状态一致）。

截图：`R1-清除按钮出现.png`（清除按钮+18.2 m+「调节已保存」）、`R1-清除后回落.png`（15 m+「调节已清除」）。

## R2 详细（API，设备 12）

```
PUT /farms/1/devices/12/threshold-override {"meters":10.0} → 200
响应 data: {"thresholdOverrideM":10.00,"overrideValid":true,"guardrailMinM":7.50,"guardrailMaxM":30.00,"eStaticM":15.00}
DELETE → 200；GET 复核 overrideM=null（r2-after-delete.json）
```

## R3 详细

- 新版 M1 计数 **我的设备（37）**（上轮 71）；超高视口全行 dump 映射 id 后，渲染行不含任何 quality-404 设备。
- 观察 O2'（不判缺陷）：M1 仍按"先拉取后过滤"对不可校准设备发起 quality 请求——每个刷新周期仍有 ~34 次 404 请求（nginx 10 分钟窗口 34 个不同 id、每 id ~5 次）。渲染已剔除，但建议后续把可校准过滤前置到拉取侧（日志卫生/请求量）。
- 附带确认：设备 12/104 详情页、M1 均渲染正常，降级路径（quality 200 的正常行带真实值）未受影响。

## 护栏遵守

- ✅ R2 自建 override 已 DELETE 并复核回落；R1 的 UI 往返以「清除调节」收尾（等效清除）。
- ✅ 未修改其他数据；设备引用：DEV-GPS-012（设备 id=12，无 EUI）、HKT-11-01（EUI 后 6 位 `0285d8`，id=104）。

## 结论

**三项修复全部确认**：D1（清除调节入口）已呈现且功能完整；O1（PUT 回显新值）已修复；O2（M1 渲染剔除不可校准设备）已修复（渲染口径；拉取侧冗余请求作为后续优化观察项）。R1.5 失效态回归待可构造场景再补。
