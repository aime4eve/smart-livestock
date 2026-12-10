# P4 规格 dsh 评审 · 修复记录（2026-12-09）

- 评审报告：`docs/superpowers/plans/2026-12-09-P4-spec-dsh-review.md`（PASS_WITH_FIXES，23 条）
- 本记录：逐条处置 + 复验证据；未开始 P4 编码，未部署，未连库，未改 223/86/dev/test。
- 结论：H1–H4、M1–M14、L1–L6 均已处置；无遗留 Blocker/High；P4 plan 已同步，等待用户确认后进入计划评审。

## 1. 逐条处置

| ID | 处置 | 落点 |
| --- | --- | --- |
| H1 | 规格 §8.6 改为“可复用 / 必须新建或扩展”清单，列出 `SiteApplicationService`、`SiteController`、`CreateSiteCommand`、`FenceParticipationService`、`SiteAdjacencyRepository` 写方法、`AppOwnershipGuard.requireSiteInFarm`、`LivestockRepository` site 查询/清空；plan T1–T6 重估（45min/2h/2h/1h/1.5h/1h），不再写不存在的 `FarmResourceAccessGuard` | spec §8.6；plan P4-T1～T6 |
| H2 | plan P4-T5 改为 `PUT /fences/{id}/participation` 三态端点；新增 P4-T13 入口切换/旧路由重定向/清理；P4-T8/T9 术语改为「围栏预警区域」 | plan P4-T5/T8/T9/T13 |
| H3 | 规格明确 `PUT /fences/{fenceId}` 当前缺 `@PreAuthorize`，P4 必修；所有 Site/Participation/Adjacency 写端点统一 OWNER/B2B_ADMIN；A14 增 B2B_ADMIN 直连 API、WORKER 直连 403 | spec §8.5/§8.6/A14；plan T1/T11 |
| H4 | §11.7 补齐 15 个正文引用但键表缺失的 key（配额、名称必填、参与徽标短文案、边界行、空态、边界卡标题、图例、迁移/裁剪提示等） | spec §11.7 |
| M1 | 删除服务端 `error.zone.boundaryMissing`；明确无边界是合法状态，确认仅为客户端防误操作，请求体不携带确认字段 | spec §8.4 |
| M2 | 静态 S4 相邻关系副文案改为「已配置相邻关系，跨入按预警区域转移」 | static S4 |
| M3 | 静态 S2 meta 改为「有相邻关系」/「未配置相邻」；三张卡片副标题去掉顶点数，统一「安全边界 · {area} ha」 | static S2 |
| M4 | 静态 S1 告警 tile 副文案「待处理」；区域标题「区域（2 个）」 | static S1 |
| M5 | S1 空态改为「还没有围栏预警区域。点「管理 ›」进入配置。」；交互版同步；补 `fenceSiteEmptyMonitor`。S2 空态仍保留「点右上「＋ 新建」开始」 | spec S1；int S1；§11.7 |
| M6 | O7 弹层说明改用交互版短句「相邻只影响跨预警区域告警的严重度：相邻记 WARNING，未配置按 CRITICAL。」并补 `fenceAdjacencyModalNote` | spec O7；§11.7 |
| M7 | 术语清理扩为 §11.0 的 10 行完整清单（7 个告警/rebased + 3 个 error），中英 properties 同步要求 | spec §11.0 |
| M8 | §8.1 `fences` 列改为 `status(ACTIVE/DISABLED)`，注明对应领域 `Fence.active` 与唯一索引条件；三态映射同步 | spec §2.1/§8.1 |
| M9 | 补删除/恢复语义：`deleteAlerts=false` 固定；Zone=`ZONE_DELETED`、Boundary=`FENCE_DISABLED`、移除边界不删 Zone、删 Site 先删 boundary/adjacency；三级农场拒绝硬删 | spec §7.5/§8.6；plan T3 |
| M10 | 增加「事件 → resolved_type → 附带动作」总表：ZONE_ALERT_OFF/ZONE_DISABLED/ZONE_DELETED/SITE_DISABLED/FENCE_DISABLED/GEOMETRY_CHANGED/SITE_CHANGED | spec §7.5 |
| M11 | 备注字段明确“仅占位、不落库、不出 key”；移除失效 §11 引用；§15.1 改为已定实现细节 | spec S3a/§15.1 |
| M12 | §11.6 移回 §11 末尾；C5 改为“标题 + 5 个信息行 + 2 个按钮” | spec §11.6/§12 |
| M13 | 补配额 1+N 规则：超额整体 409、无部分创建；A14b 增配额验收；plan T2 同步 | spec §8.2/A14b；plan T2 |
| M14 | AppBar「保存」与底部按钮同 disabled：0.42 且点击无操作；交互版 `refreshZone/refreshBoundary` 动态同步 AppBar；静态 S5c/S6 AppBar 置 0.42 | spec S5b/S6/S7；int refresh 函数；static 5c/6 |
| L1 | 向导草稿删区域改为短版：正文「…将从本次新建中移除，不影响已保存数据」，toast「区域已从草稿移除」；补 3 个 key | int wizDeleteZone；spec O2；§11.7 |
| L2 | 8 条交互反馈文案并入 §6 O8 toast 清单并补 key（未勾选/仍越界/未选两个/无需裁剪/已应用裁剪/拖回边界/导入边界轨迹/当前没有区域） | spec O8；§11.7 |
| L3 | 交互演示数据 `育肥栏` 改为 `alert:false, mode:'status'`；`zoneMode` 回退加“demo-only”注释 | int data |
| L4 | 交互版 `:root` 补 `--shadow-elev`；规格手机轨迹色改为 `AppColors.accent (#8BA95A)` | int CSS；spec §10.5 |
| L5 | §12 增 C19（O3 GPX）、C20（O5 重命名）、C21（O8 toast）；§13 A03/A04/A05/A06/A07/A12/A13 补屏号 | spec §12/§13 |
| L6 | 静态原型增「S1 无权限态」variant 卡；A01 注明文字验收、无独立截图基线 | static variants；spec A01 |

## 2. 复验证据

- 两套原型 HTML 标签平衡：errors 0。
- 交互版 `node --check`：OK。
- 交互断言：
  - 主流程 27 条 PASS；
  - 无边界/GPX/删除约束 18 条 PASS；
  - 参与三态 13 条 PASS；
  - 多边形边界 14 条 PASS；
  - AppBar 保存禁用/启用同步 4 条 PASS；
  - 合计 76 PASS / 0 FAIL。
- 原型指纹（更新后）：
  - 静态：`7e529e1a0387a71baff867d62ff852f4fea8f0b9e4483c0dd58831d51c866740`
  - 交互：`221f3c9d9ac8f72ab314d8c8ec32be208057a938f3bcbf1de4dd72efa66bcdf8`
  - 已写入 spec §0.7。
- §11 键表：245 key，无重复，en 列无空值。
- 用户可见「场区/安全区域」仅存在于术语对照/清理说明；原型与规格正文无禁用词。

## 3. 未执行

- 未运行 Flutter/后端测试、precheck、remote-integration：无业务代码改动，且 123/testbed 仍不可达。
- 未做 Flutter 实现截图对照：P4 尚未编码。
- 未覆盖交互原型中手机轨迹、O4 更改区域、凹边界裁剪、完全重合拖拽、无权限态的实际点击；规格已定义，留待实现验收。
- 未审核 en 译文语义质量。

## 4. 下一步

1. 用户确认本修复记录与更新后的 plan（P4-T1～T13）。
2. 进入 plan 评审/确认；确认后才开始编码。
3. 编码前再核对 spec §0.7 指纹与 §12 核对表。
