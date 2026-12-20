# 任务：标定生命周期功能 集成测试（#141 后继 P1a+P1b）

> 用途：交给 ZCode 执行的集成测试提示词（2026-12-20 生成）。
> 基线：master `fa258385`（!120 P1a + !121 P1b）；test = `https://172.22.1.123:18443`（自签证书「高级→继续」），前端已含全部生命周期功能；三开关默认 off/rolling/off。

你是测试执行者。对「设备标定生命周期 + E 时间语义」做端到端集成测试，产出结构化报告。**只测试、不修码**；除提示词明确许可的写操作外不改任何数据。

## 环境

| 项 | 值 |
|---|---|
| UI + API | `https://172.22.1.123:18443`（curl 加 -k） |
| owner 账号 | `+8613800138000` / `123` |
| **平台管理员账号**（admin 端点必用） | `+8613800000000` / `123` |
| 入口 | 「我的」→「设备定位校准」（M0）；设备管理→设备详情→「设备定位校准」 |

## 验证设备（EUI 后 6 位引用）

| 设备 | ID | 状态要点 |
|---|---|---|
| `0fb992` | 306 | 已会话标定 5.87 m、VALID——基准参照 |
| `126572` | 514 | 已会话标定 7.59 m、VALID——基准参照 |
| `1264f9` | 511 | 新硬件、帧密（~26/h）、会话 #5 攒帧中——**勿动它的会话** |
| `0fb98e` | 512 | 已被 A5 失效登记（换硬件演练）、E=15.00/MODEL_DEFAULT——失效态观察对象 |
| `0fb98f` | 355 | 未绑定、会话 #4 攒帧中——**勿动** |

## Part A：UI 走查（每步截图，M0-入口.png 起名）

1. **四态徽标**：M1 总览——306/514 行绿「标定有效」；512 相关行/详情出现「标定已失效」或未标定灰徽标（512 无会话记录，A3 应显示 MISSING——核对实际显示与语义：无 COMPLETED 会话=未标定，曾有会话才显示失效）；
2. **总览单请求化**：打开 M1 → 浏览器 devtools Network 面板确认**只有一次 devices 请求、零次逐设备 quality 请求**（截图 Network）；
3. **待标定排序与角标**：M0「我的」入口待标定角标数 = M1 列表 MISSING 行数；M1 待标定设备排前；
4. **绑定引导**：设备管理→选一台未标定 TRACKER（如 355）→ 绑定弹窗出现警示条 + 「去标定」→ 点击跳转校准页；TB 向导 preflight 卡的「标定状态」行 + 未入库设备（如查无则跳过注明）的分流引导文案；
5. **失效警示**：512 详情页（ livestock 112 木子-b98e 的设备）质量卡警示条两态文案核对（INVALIDATED 场景——若 512 显示 MISSING 则记录实际态并注明）；
6. **会话进行页**（只看不操作）：若 #4/#5 进行中，观察 M2 的进度环 n/20 与地图锚点。

## Part B：API 断言（curl -k，先登录取 token，Header `Authorization: Bearer <token>`）

1. `GET /api/v1/farms/1/devices?page=1&pageSize=50`（owner）→ 断言 items 含三元组 `calibrationStatus/lastSessionAt/eStaticSource`；306=VALID、514=VALID；
2. `GET /api/v1/devices/512/gps-quality` → `eStaticM=15.00`、`eStaticSource=MODEL_DEFAULT`（A5 失效+信任起点剪除后的回落值）；
3. `GET /api/v1/devices/355/gps-quality` → 404「暂无定位质量数据」（无行未绑定设备=正确行为）；
4. **A5 失效登记（对 514 做一次并恢复）**：平台管理员 `POST /api/v1/admin/devices/514/calibration/invalidation` body `{"reason":"MANUAL","operator":"zcode-test"}` → 200 `invalidatedCount=1` → owner `GET /farms/1/devices` 514 变 **INVALIDATED** → `GET /api/v1/devices/514/gps-quality` E 跌落（非 CALIBRATION_SESSION）→ **恢复**：平台管理员无法"反失效"——恢复=重标定。**测完不恢复 514 的会话状态前，用 owner 在 UI 记录 INVALIDATED 徽标+详情警示截图，然后告知主会话 514 需重标定（或等其自动过期）**。⚠️ 此项会破坏 514 的 VALID 态——若不想破坏，改用只读验证（跳过 A5 写操作，514 保持 VALID，全项改查 512 现成失效态）——**默认建议走只读**；
5. **A6 信任起点（对 306 做并恢复）**：平台管理员 `PUT /api/v1/admin/devices/306/calibration/trust-start` body `{"since":"2026-12-20T00:00:00Z","operator":"zcode-test"}` → 200；触发重算的观测途径有限（storage-only，下次 recompute 生效）→ **恢复**：同端点 body `{"since":null,"operator":"zcode-test"}` → 200（置 NULL 清除）；断言两次 200 + 未来时刻（如 2027-01-01）→ 400；
6. **A5/A6 权限**：owner token 调 A5 → 403（PLATFORM_ADMIN 专属）；
7. **enforce 现状（off）**：owner `POST /farms/1/installations` 对 355 绑定到牲畜 35（body `{"deviceId":355,"livestockId":35,"deviceType":"TRACKER"}`）→ **应成功**（enforce=off 放行）→ **测完必须解绑**（无 DELETE 端点，跳过此项或测完告知主会话清理）——**默认建议跳过写操作**，enforce=on 的 409 行为已有 API 层证据（2026-12-20 演练记录）。

## 已知语义（不算缺陷）

- 512 的 INVALIDATED/MISSING 显示取决于它是否曾有 COMPLETED 会话（它没有——A5 时 invalidatedCount=0），故 UI 应显示 MISSING/未标定而非失效——**这是正确语义**；
- A6 是 storage-only：设值后 E 不立即变（下次 03:20 UTC 重算生效）；
- enforce=off 时绑定引导条仅为建议不阻断；
- M1 基线卡恒 15 m（A3 不含数值，详情页才有真值）。

## 护栏

- **只读优先**：Part B 第 4/7 两项默认跳过写操作（除非明确要验证破坏路径且愿意负责恢复）；
- 第 5 项（A6 对 306）是唯一许可的写操作，测完必须置 NULL 恢复；
- 勿动 511（#5 会话）与 355（#4 会话）；设备引用带 EUI 后 6 位。

## 产出

`docs/testing/` 下报告（markdown）：用例×结果矩阵、截图（`docs/testing/evidence/lifecycle-zcode-2026-12-20/`）、API 实际响应摘录、缺陷清单（编号/复现/期望vs实际/截图）、结论。发现 UI 文案与实际不符以界面为准记录并标注。
