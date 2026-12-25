# #96 B 端新建牧场详情「暂无数据」— 2026-12-25 复现与修复证据

议题：hkt-smart-agentic/l3/smart-livestock#96（B 端管理员点击旗下新建牧场，详情页整页「暂无数据」；QA note 4202 于 b918 复测仍存在）

## 复现序列（2026-12-25，test 172.22.1.123:18443，当前 master 构建，全程 in-app 导航无整页重载）

| 截图 | 步骤 |
| --- | --- |
| ev-96-04-list-5farms.png | B2B 管理员登录 → 牧场管理列表（dashboard provider 首次构建，5 场含 API 预建的 AU-Repro-96） |
| ev-96-06-creation-page.png | 先点开存量场详情（暖 worker-mgmt 快照）→ 回列表 → 点「新建牧场」进入创建页 |
| ev-96-09b-form-clean.png | 选 changsha 瓦片 → 填坐标 28.246/112.852 → 名称 AU-Repro-96b |
| ev-96-10-after-submit.png | 提交成功回列表，统计变「6 牧场」——dashboard 已 invalidateSelf 刷新 |
| ev-96-11-click-96b.png | **点击新场 AU-Repro-96b → /b2b/admin/farms/10 整页「暂无数据」——缺陷复现** |

## 根因

- 列表页 watch `b2bDashboardControllerProvider`（建场后 `createFarm` 内 `invalidateSelf` 刷新）；
- 详情页 `B2bWorkerDetailPage.build()` 从 **keep-alive** 的 `b2bWorkerManagementControllerProvider` 快照解析 farmId（`farm == null` → 整页 `B2bEmptyView`）；
- 该 provider 仅在牧场「编辑信息」对话框成功后失效（b2b_worker_detail_page.dart 原 :175），**建场路径不失效** → 新场 id 不在旧快照 → 整页空态。

## 修复（fix/b2b-farm-detail-stale-cache-96）

1. `b2b_farm_creation_page.dart`：建场成功后同步 `ref.invalidate(b2bWorkerManagementControllerProvider)`（源头修复）；
2. `b2b_worker_detail_page.dart`：initState post-frame 失效同 provider（进入即重取，覆盖 API 建场/他处删除等一切快照过期路径）；build() 空态分支加 `isRefreshing` 守卫（重取期间显示 loading，不闪现空态）。

回归测试：`test/features/b2b_admin/b2b_farm_detail_stale_snapshot_test.dart`（旧快照无目标场 → 进详情 → 重取 → 渲染内容，断言 not-found 空态不出现）。
