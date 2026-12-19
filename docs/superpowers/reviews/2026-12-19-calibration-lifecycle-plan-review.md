# 评审：标定生命周期与 E 时间语义 实施计划 v1.1（T0–T17）

- 日期：2026-12-19
- 评审对象：`docs/superpowers/plans/2026-12-19-calibration-lifecycle-plan.md`（v1.1，状态"评审已回填，待批准执行"）
- 依据文档：spec v1.2（`docs/superpowers/specs/2026-12-19-calibration-lifecycle-e-semantics-spec.md`）+ 本轮 spec 评审（S1–S7，`reviews/2026-12-19-calibration-lifecycle-e-semantics-spec-review.md`）
- 评审方式：语义走查（Task 依赖序/验收覆盖/边界与豁免逐条推演）+ 独立只读核验（14 项 file:line 引用逐一比对）

## 1. 总评

**结构完整、覆盖无缺口、引用准确——建议批准执行，附 3 处 minor 修订（文字级，不动 Task 结构）。**

- spec 验收 1–12 → Task 覆盖索引完整；spec v1.2 第二轮评审的 S1–S7 全部正确落到 Task（S1→T2 仓储失效条件、S2→T6 全部 COMPLETED 失效+验收 4② 断言、S3→T10 窗数保护、S4→T3/T6 双向钳位、S6→T7 租户守卫保留、S7→T6 operator 审计必填、勘误→:37-48）。
- 14 项 file:line 引用核验：13 项命中、1 项半命中（目录归属表述，见 F3）；plan 引用行号全部准确（含 `updateThresholdOverride :28–31`——本轮同时勘误了上一轮 spec 评审记录中的 `:46-49` 错误行号，以 plan 为准）。
- 工程质量亮点：上下文启动验证条款（!115 事故教训落为硬性条款，涉装配 Task 双证据）；T8/T9 的 window_start 双分量断言拆分与复验衔接；T3 单一口径化（SESSION_LOOKBACK 常量删除改配置，消除双口径静默漂移）；T6 仅豁免标定校验一项（既有校验全保留）；T13 回放定参遵守 MANUAL_IMPORT + 清理纪律；两期两 MR 分期理由充分（硬门槛隔离/服务端独立灰度/前端依赖后置）。

## 2. 发现清单

| # | 级别 | 位置 | 问题 | 建议 |
|---|---|---|---|---|
| P-a | minor | plan 头部"依据" | 称"spec v1.2（**已批准**）"，但 spec 状态行仍为"**待用户批准**"——两文档状态口径不一致 | 用户批准 spec 后统一状态行；或 plan 措辞改"已两轮评审回填、待批准"如实对齐 |
| P-d | minor | T8 依赖 | T8 验收含"重绑不重置"断言，该断言依赖 T5 接通的 markTrustStart——依赖列表只写 T2、T6，缺 T5 | T8 依赖补 T5（串行执行下实际顺序无影响，声明应完整） |
| P-j | minor | T12 / 验收 10 | 判据"radius=50 时 CALIBRATION_POINT 不再点亮或值回落真值量级"未言明成立条件：307 污染点 34.43 m **仍在 50 m 半径内**，半径收窄单独不剪除该污染；点亮与否取决于 T9 滑窗 maxAge/滑窗对旧污染帧的剪除（随实施时点可能自然老化出窗） | 判定改写为联合条件（radius=50 + 滑窗生效后的窗内近点帧集），或改用受控夹具隔离半径变量；预期写法避免把 T9 的效应记到 T12 头上 |
| F3 | 提示（非缺陷） | T3 组织先例措辞 | RanchQueryPortImpl 不在 ranch/infrastructure/acl/（分布在 iot/identity/health/commerce 各 BC acl 下）；plan 仅称"照组织方式"未断言目录，先例成立 | 执行 T3 时按"iot Port + 消费方 BC acl 适配器"同构理解，勿按目录字面找参照 |

## 3. 核过无问题（摘要）

Task 拆分与依赖序（T1 基座 → T2 迁移/定向写 → T3 Port/校验组件 → T4 放行 → T5 三路挂载 → T6 admin → T7 读取 → T8–T12 E 语义 → T13 部署回放 → T14–T16 前端 → T17 收尾）无环、无缺失；spec §5 验收 1–12 全覆盖且断言拆分合理（T8 单分量 + T9 双分量复验不重复）；S1–S7 落点逐一比对正确；`enforceBeforeInstall=off` 时三路逐字一致的灰度载体明确；`importDevices` 批量激活不触发校验的表态与代码事实一致；T6 仅豁免标定校验（ACTIVE/无活跃安装/牛无同类型安装等既有校验保留）；`staticMinFrames=20` 维持（OQ9）；T15 前端 404 分支收窄为"无数据"而非剔除（与 A7 放行口径对齐）；T16 verify_claims FAIL=0 门禁；T17 遗留 A5/A6 单列独立 commit 不混功能面；里程碑回滚点与开关灰度顺序（enforce 最后开、gnss-only 最先开）合理。

## 4. 处置建议

1. P-a：批准 spec（或确认已口头批准）后统一两文档状态行。
2. P-d/P-j：一行文字修订，可在批准 plan 时附带，或授权实施会话执行到对应 Task 时落实。
3. F3：无需改 plan，执行 T3 时注意即可（本评审已留档）。

## 5. 与 spec 评审的衔接

- spec v1.2 已吸收本轮前评审（S1–S7 + 勘误）；本 plan 评审未发现新的 spec 级缺口——spec 与 plan 可同批批准。
- 遗留观察项（不阻塞）：M1 拉取侧 quality 404 冗余请求（首轮复测 O2'）已由 T7+T15 的数据源切换路径吸收；R1.5 失效态回归待可构造场景（spec §6 A4 维持）。
