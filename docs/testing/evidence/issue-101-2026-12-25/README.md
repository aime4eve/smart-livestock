# #101 牲畜详情健康卡设备离线未翻译 — 2026-12-25 复核证据

议题：hkt-smart-agentic/l3/smart-livestock#101（地图点牲畜详情，健康状态显示原始枚举 `DEVICE_OFFLINE` 未翻译；已关，note 5949）

## 数据条件

test 172.22.1.123:18443，test-muchang 牧场（牧场主账号）：牲畜 48（livestockId 102）挂设备 7（EUI `0095690a00008c93`，尾 6 位 `8c93`），ACTIVE 告警 12662（DEVICE_OFFLINE）。

## 走查序列（Chrome CDP 无头）

| 截图 | 步骤 |
| --- | --- |
| ev-101-02-after-login.png | 牧场主登录后地图/概览（52 头在养、设备在线 99%、告警 1） |
| ev-101-05-alert-hub.png | 告警中心：「现场巡检」列 1 条离线告警 |
| ev-101-06-alert-detail.png | 点开告警 → 牲畜 48 详情面板：健康状态「正常」，告警横幅显示翻译后文案「设备离线: GPS-0095690a00008c93 超过 2 小时无数据」 |
| ev-101-07-sheet-final.png | 详情面板终态（同上，全页 DOM 扫描 DEVICE_OFFLINE/TAMPER/LOW_BATTERY/LINK_QUALITY/FENCE_BREACH 原始枚举 0 命中） |

## 双层修复链

1. 前端：!81（f0e8ba72，合并 81275c09）`_alertLabel` 补设备类分支（livestock_detail_sheet.dart:475）；
2. 后端：a76993f2（2026-12-21）健康通道白名单，DEVICE_* 只进 device 通道（SignalQueryService.java:306），`health.activeAlertTypes` 不再含设备类枚举。
