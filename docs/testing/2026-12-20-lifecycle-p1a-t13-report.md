# 标定生命周期 P1a（T1–T13）集成收口报告

> 分支 feat/calibration-lifecycle（12 commits，T1–T12）。spec v1.3 / plan v1.3（三轮评审终验放行）。

## 1. 全量门禁

| 门 | 结果 |
|---|---|
| precheck（后端全量 + flutter analyze/全量） | 🟢 三段全绿 |
| 远程集成（123 testbed，2830 tests） | 唯一失败 DeviceLicenseJpaTest（tenant_id=7 既有夹具债，单跑复现坐实非本次引入；另立小工单） |
| dev 部署 | ✅ 登录 200；迁移 V20261220100000/11000000 落库（M1/M4 按 spec 无迁移） |
| **逐行相等回归** | ✅ device_gps_quality 60 行、device_calibration_sessions 会话行，迁移前后逐行逐列相等（除新增列） |

## 2. 三开关灰度序位（上线默认）

`enforceBeforeInstall=off`、`eWindowSemantics=rolling`、`gnssOnlyFilter=off`——全默认 = 现状等价（off 集成测试钉死三路逐字等价 + markTrustStart 照常落值）。

## 3. OQ7 回放定参（test 库只读 SQL，2026-12-20）

| 设备 | rolling 窗数/中位 | sliding(8/7d) 窗数/中位 | 结论 |
|---|---|---|---|
| 307（666） | 25 / 26.9 | 8 / 23.0 | 温和改善 |
| 319（555） | 19 / 18.9 | 8 / 19.5 | 基本不变（LBS 污染时间均匀——滑窗剪不动的部分由 T11 GNSS 过滤解决） |
| 511（`1264f9`） | 6 / 41.6 | 6 / 41.6 | 全窗在 7d 内，无变化 |

**默认值维持**：N=8/K=3/ratio=0.5/maxAge=7/tier-min=1——回放数据不支持调整，无回填 commit。511 的 GNSS-only 收益已在 T11 研究实证（GNSS 帧 P90≈7 m vs 全帧 164 m）。

## 4. 验收 1-10 抽测覆盖方式（如实记录）

- 验收 1（绑定阻断）：**enforce=on 的三路 409 由远程集成套件覆盖**（InstallGateEnforceOnIntegrationTest：真实 Spring 上下文 + 真实 DB + 真实 gate bean，W1/W2/W3 三路 + 409 码/文案/双语断言）+ 控制器 MockMvc 套件。**dev 环境临时置 on 的活体观测顺延至 test 环境灰度时**（届时 enforce 真正开 on，观测即生产验证）——本阶段 dev 保持 off（灰度序位），避免为观测而扰动序位。
- 验收 2/3/4/5/6/7/8/9/10：T2–T12 各 Task 定向测试 + 远程集成全绿（对应关系见各 Task 报告与 plan 验证清单）。

## 5. P1a 交付面（一句话/Task）

T1 配置 11 键 → T2 迁移+写保护 → T3 Port/Gate → T4 绑前会话+租户闸 → T5 三路挂载+P1-2 逃生链 → T6 admin 三端点 → T7 未绑定读取+列表状态+preflight → T8 信任起点硬剪除 → T9 滑窗 → T10 变点 → T11 GNSS 分档 → T12 半径 50+措辞清扫 → T13 本报告。

## 6. 待办移交

- P1b（T14–T16 前端 + T17 收尾）待启动；
- DeviceLicenseJpaTest 夹具债工单；
- test 环境部署等用户通知（P1a + P1b 一起或分批，建议 P1b 完成后一次上）。
