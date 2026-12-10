# P4 规格 dsh 复审（第三轮）· 修复记录（2026-12-10）

- 复审报告：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-rereview2.md`（PASS_WITH_FIXES；14 条：R-01～R-14，无 High）
- 本记录：逐条处置 + 复验。未开始编码，未部署，未连库。
- 结论：R-01～R-14 全部处置；可进入 plan 评审；编码仍需用户确认。

## 1. 逐条处置

| ID | 处置 |
| --- | --- |
| R-01 | plan 新增 P4-T2c 术语清理（≤30min）：§11.0 的 10 个 properties + 默认站点名；T11 增术语 grep 断言；spec §14 顺序表同步 |
| R-02 | `LivestockRepository` 的按 site 查询/计数/清空前移到 T2a；T6 只留端点/批量；T3 写明停用置空后写 `SITE_CHANGED` 并重基线，验证加断言 |
| R-03 | T2b 覆盖 `POST /fences` 单条创建（alertOnExit、Boundary 拒绝、Zone 包含、配额、几何合法性）；`createBoundary/createZone` 落 T2b；`deleteZone/deleteBoundary/removeBoundary` 落 T3；`updateGeometry/updateSite` 落 T5；T5 工时 2.5h |
| R-04 | §11.9 `error.fence.deleteBlocked` 状态改“现有（改文案；旧删除路径一并统一）” |
| R-05 | §7.6 补目标 Site 停用/未知 404、Zone 与新边界重合 400、版本冲突 409；§8.4 增 4 行；§11.9 增 `error.fence.versionConflict` |
| R-06 | §8.4 Zone 越界改为“服务端固定文案，不含顶点数/Site 名；前端可再拼详情”，删“文案同 §7.2” |
| R-07 | §8.6 明确：<3 顶点用 `error.fenceTooFewVertices`；自相交/面积 0 用 `error.fence.invalidGeometry` |
| R-08 | 静态 S2 改「已用 8/20」，交互 S2 改「已用 7/20」；指纹同步 |
| R-09 | §8.3/§5 明确 `participatingZoneCount = status=ACTIVE && alert_on_exit=true`；S2 仅 M>0 显示，S4 恒显示 |
| R-10 | 处置记录更正：依赖方向在 plan T1/spec §14，不在 §8.6；几何合法性 T2b/T5，T3 不涉及；§11.8 为 25 行 |
| R-11 | `error.fence.boundaryExists` 的 en 两处统一为 “This alert area already has a safety boundary” |
| R-12 | 原型凹边界禁用裁剪预览并提示 `fenceZoneClipConcaveUnsupported`；`clipPolygonToPolygon` 对凹边界返回 null，不再输出错误近似；生产仍要求 JTS |
| R-13 | 规格 S6/O4 明确迁移保存后回**新 Site 的 S4**；交互版 `saveZone` 迁移后把父视图 siteId 切到新 Site，toast「区域已迁移到「{site}」」 |
| R-14 | §11.8 增 `fenceSiteQuotaExceeded`；静态原型增“配额不足（S2）”variant 卡（已用 20/20 + ＋新建禁用）；§8.5 写明禁用态 |

## 2. 复验证据

- HTML 标签平衡：静态/交互 errors 0；交互 JS `node --check` OK。
- 交互断言：
  - 主流程 27；
  - 无边界/GPX/删除约束 18；
  - 参与三态 13；
  - 多边形 14；
  - AppBar 4；
  - O4 迁移/编辑态 7；
  - 裁剪几何 5；
  - 凹边界 crossing 4；
  - 迁移回新 Site + 凹裁剪 null 4；
  - 合计 **96 PASS / 0 FAIL**。
- 指纹：
  - 静态 `4fbff1b2421ab7d04bc86bcdda3b8bba6252a3059e1626ee76d88c8cdb9d92f5`
  - 交互 `19d9eefa84637f6e509685674ed7c411467aafbaa5f3fe2a7dccce07965a7369`
  - 已写入 spec §0.7。
- §11 键表：271 key，无重复（新增 `fenceSiteQuotaExceeded`/`fenceZoneClipConcaveUnsupported`/`fenceZoneMigrationSaved`/`error.fence.versionConflict`）。

## 3. 未执行

- Flutter/后端测试、precheck、远程集成：无业务代码改动，123 testbed 未访问。
- 真机/有头浏览器：仅 headless Chromium。
- 英文语义质量未审。

## 4. 下一步

1. 用户确认本记录与更新后的 spec/plan。
2. 可再跑一轮 dsh 复审；通过后进入 plan 评审。
3. 编码前核对 spec §0.7 指纹与 §12 核对表。
