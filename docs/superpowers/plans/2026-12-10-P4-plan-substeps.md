# P4 执行子步（≤30min，2026-12-10）

> 配套 `2026-12-07-fence-three-level-alert-plan.md` P4 修订；每步独立验证，串行执行。
> 测试类名是实现建议名；命令以仓库实际路径为准。123 不可达时远程项标 BLOCKED，不得标记通过。

## T1（2 步）
1. `AppOwnershipGuard.requireSiteInFarm` + 单测 `AppOwnershipGuardTest`。
2. `FenceController.updateFence` 补 `@PreAuthorize`；`FenceControllerTest` WORKER 403、OWNER/B2B_ADMIN 200。

## T2a（3 步）
1. `LivestockRepository` 三方法 + 仓储单测。
2. `CreateSiteCommand`、`SiteSummaryDto/SiteDetailDto`、`listSites/getSite`、GET 两端点；`SiteApplicationServiceTest`。
3. `renameSite` + PUT；落 `nameRequired/nameExists/notFound`；重名 409、跨 farm 404。

## T2b（5 步）
1. JTS 几何有效性（≥3/自相交/面积 0）；单测。
2. JTS 面级包含/重合容差/凹口边穿越；单测。
3. `createBoundary/createZone`、`CreateFenceCommand.alertOnExit`、`POST /fences`；invalidGeometry/outsideBoundary/identicalBoundary 用例。
4. `POST /sites` 原子创建 + 1+N 配额（全部未删除行，409 `error.site.quotaExceeded`）；无部分创建。
5. dev 部署后 curl 单条/原子创建；反例 400/409。

## T2c（2 步）
1. 三个 properties（zh/en/default）10 个 key + 默认站点名；`rg -n '场区|安全区域' messages*.properties` 0 处。
2. T11 术语断言接入。

## T4（2 步，排在 T3 前）
1. `SiteAdjacencyRepository` save/delete/findPairs/deleteBySiteId + 仓储单测。
2. GET/POST/DELETE 端点；自连 400、重复 409、跨 farm 404；`SiteControllerTest`。

## T3（5 步）
1. `FenceAlertInvalidationService` 新增归属变更入口：AUTO_RESOLVED `SITE_CHANGED` + 重基线；单测。
2. `updateStatus`：`SITE_DISABLED`、`clearSiteId`、调用入口、adjacency 保留；单测。
3. `deleteSite`：全部 Zone 行（含 OFF）、牲畜、删 boundary/adjacency、FK 409 `error.site.notEmpty`；单测。
4. `deleteZone/deleteBoundary/removeBoundary` 两端点；三级农场拒绝 `deleteAlerts=true`；验证三个删除用例 + `deleteAlerts=true` 400。
5. 真库用例：只剩 OFF 区域、FK 无级联；`./scripts/remote-integration-test.sh --target 'SiteHierarchyIntegrationTest'`；123 不可达→BLOCKED。

## T5（7 步）
1. `FenceParticipationService.changeMode` 三态、Boundary 拒绝、降级 `resolveAll`；单测。
2. participation 端点；升级不回溯反例。
3. `updateSite` 迁移：同 farm、完整包含、409、告警重算/信号 bump；单测。
4. `updateGeometry` 更新路径；单测含边界缩小越界 400。
5. PUT 契约（siteId/alertOnExit→400 `error.fence.invalidField`，旧 status 忽略）；`FenceControllerTest`。
6. 三处冲突文案换 `error.fence.versionConflict`；`FenceDto.mode`；单测/序列化断言。
7. dev curl 冒烟与反例。

## T6（3 步）
1. 写契约：`PUT /livestock/site` `{livestockIds,siteId}` 最多 200、全有或全无；用户确认。
2. 端点 + 批量 + 调用 SITE_CHANGED 入口；`LivestockSiteServiceTest`。
3. curl 批量冒烟；`SITE_CHANGED` 写入断言。

## T7（1 步）
- 结构化日志事件清单（site create/rename/disable/enable/delete、boundary.remove、zone.participation/siteTransfer）；日志检索验证。

## T8i18n（4 步）
1. §11.1–11.2 落 zh/en；`flutter gen-l10n`。
2. §11.3；同上。
3. §11.4–11.5；同上。
4. §11.6–11.8；`flutter gen-l10n` + `flutter analyze` 无未定义引用。

## T8a（5 步）
1. Dart 数据层/Controller 继承 FarmScoped，build 开头 `watchActiveFarmId()`；ProviderContainer 单测。
2. S1 分组卡片：Site 头、边界行、区域行、参与三态徽标、空区域行、底部说明；Widget 测试。
3. S1「管理 ›」入口跳 S2；S1 tiles/空态/只读标签；Widget 测试 C1/C2。
4. S2 骨架：AppBar、说明卡、卡片、空态、路由；Widget 测试按 Key。
5. O5 重命名、O6 删除阻塞、配额用量；截图 C3。

## T8b（3 步）
1. S4 边界卡；截图。
2. S4 区域区/设置卡；截图。
3. O1/O2 弹层本体；S5–S8 路由壳；入口可达（壳）。

## T8c（2 步）
1. S8 页面、路由、解除；Widget 测试。
2. O7 弹层（自连/重复/未选满）；C9/流程 10。

## T9a1（4 步）
1. 记录基线：`cd Mobile/mobile_app && find test -name '*_test.dart' -not -path 'test/e2e/*' | xargs env CI=true flutter test --exclude-tags=golden`。
2. 抽来源卡/手动坐标；基线不回退。
3. 抽 GPX/XLSX/设备/手机轨迹；同上。
4. 合并回归 + `flutter analyze`。

## T9a2（3 步）
1. 抽顶点拖拽/增删/平移；基线不回退。
2. 抽版本冲突/未保存确认；同上。
3. 合并内部编辑器；基线 + analyze。

## T9pre（3 步，前移）
1. Dart 几何基础（点在多边形、面级包含、重合容差、凹口穿越）；单测。
2. 多边形图层组件（编辑/越界/裁剪预览）复用 T9pre.1；Widget 测试。
3. 与 `fence_buffer_layer` 协调；地图截图。

## T9b（7 步）
1. Dart 裁剪/面积；单测 C17（几何基础来自 T9pre.1）。
2. S3 向导骨架/草稿状态机；Widget 测试。
3. S3 边界步骤；截图。
4. S3 区域步骤/草稿删除/O2；截图 C4。
5. S5/S6 第一步三态/更改区域；截图 C6。
6. S5/S6 第二步几何/七态/裁剪；截图 C7。
7. 无边界确认与两种提交接入 T2b API；接口测试。

## T9c（3 步）
1. S7 顶点拖拽/加删/重置；Widget 测试。
2. 子区域重校验 + AppBar/底部同步禁用；单测。
3. 保存 updateGeometry + toast；截图 C8。

## T10（2 步）
1. S1/S3b/S5b/S6/S7 多边形分层；截图 C13。
2. 将 T9pre 图层接入 S1/S3b/S5b/S6/S7 并核对 §10.5；截图 C13。

## T11（3 步）
1. 复用 `FenceControllerTest` 装配；3 角色 × 端点夹具。
2. Site/adjacency 矩阵；全部用例。
3. Fence 矩阵、PUT 回归、术语断言；全部用例。

## T12（4 步）
1. Java 几何单测（JTS 求交/包含/重合）。
2. 服务层 CRUD/级联/相邻/归属/三态单测。
3. Testcontainers 集成类（FK/唯一/级联/删除约束）；本机 BLOCKED。
4. `./scripts/remote-integration-test.sh --target <IT>` + 19 个既有失败对比；123 不可达→BLOCKED。

## T13（5 步）
1. 结构文件：app_route 枚举、router 路由、route_l10n、shell 特判、rdr；新路由登记；路由测试。
2. 旧 `/fence/form`、`/fence` 路由移除；旧深链 404 为预期；`fenceConflict` 去向；路由测试。
3. 五个调用方（tab:334/834、fpage:405、form:210、wizard:192）处置；移除 `_AddFenceButton`/行内编辑删除；向导用例。
4. 旧页面/旧测试删除清单；旧 l10n 删除后无引用断言。
5. 可达性倒查 + 截图 + 发布说明旧链接失效。
