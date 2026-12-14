# #59 围栏选中定位 · 修复记录

日期：2026-12-14  
分支：fix/issue-59-zone-select（基于 origin/master b6fa0280）  
议题：#59 牧场-围栏页面，选中围栏后地图应定位到对应围栏区域

## 1. 根因

站点监控改版（6d4044cb）移除了围栏列表的选中入口后，#59 只剩两条路径：

1. 地图多边形点选：25fdaf5c 已接入 _fitCameraToFence，可用；
2. 下方围栏行点选：站点卡片的区域行 _ZoneRow 没有 onTap，选中态无法从下方触发。

zcode 回归复测的“选中态/取消恢复 ✗”正是第 2 条：下方没有可点的围栏行，无法完成“选中围栏 → 地图定位 → 再次点击取消 → 恢复全图”的完整交互。

## 2. 修复

把站点卡片的区域行接回既有 onFenceSelected 相机链路：

- _ZoneRow 与站点边界行增加 onTap、选中态高亮；点击未选中的行回调 fenceId，点击已选中的行回调空串；
- SiteGroupCard / SiteMonitorList 透传 selectedFenceId 与 onZoneSelected（区域行 + 站点边界行）；
- RanchFenceTab 把 widget.onFenceSelected 接到区域行；
- RanchPage.onFenceSelected 复用既有逻辑：选中时 _fitCameraToFence，空串时 _restoreFarmCamera。

告警徽标仍是独立入口：点徽标进 fenceId 过滤的告警中心，不触发行选中。

## 3. 验证

命令：

text
cd Mobile/mobile_app
HOME=/private/tmp flutter test test/features/ranch/site_management/site_zone_alert_badge_test.dart --exclude-tags=golden
HOME=/private/tmp flutter test test/features/ranch --exclude-tags=golden


结果：

- 区域行测试 3/3 通过：选中回调 fenceId、已选行回调空串、告警徽标不触发行选中；
- ranch 全量 119/119 通过；
- flutter analyze 仅剩仓库既有的死代码/const info，本次新增代码无 error。

## 4. dev 实机验证

部署：dev 2026-12-15，build 921，release 1.0.1-b918；前端 bundle md5 dfaed709b3b499845decc8616a90c45e。

用 Playwright 在 dev 实测：

1. 登录 HKT 主牧场，进入围栏页签，滚动站点卡片到区域行；
2. 点击 NIX410-矩形验证 区域行：地图从全牧场视图 fit 到该围栏，行出现持久边框和浅色底（鼠标移开仍保留）；
3. 再次点击同一行：地图恢复全牧场视图，行恢复白底无边框。

截图：

- docs/testing/evidence/issue-59-2026-12-14/iid59-dev-hardened-before.png
- docs/testing/evidence/issue-59-2026-12-14/iid59-dev-hardened-selected.png
- docs/testing/evidence/issue-59-2026-12-14/iid59-dev-hardened-restored.png

告警徽标独立性由单元测试覆盖（点徽标不触发行选中）。

若牧场主围栏 bounds 与牧场 bounds 几乎相同，fit 前后画面可能近似；以行高亮、相机 center/zoom 或小围栏牧场为准，不以画面相似判失败。
