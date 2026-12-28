# 动物追踪器“看得见在动” · 原型交付说明

日期：2026-12-02　范围：第 2 项“平台呈现” + 第 3 项“平台配置能力”
原型：`docs/prototypes/2026-12-02-tracker-movement-reporting-config-prototype.html`
本说明只供决策，未改 Flutter / 后端。

## 一、怎么看

浏览器打开原型。四屏按顺序排：牧场地图 → 移动轨迹 → 设备详情 → 上报配置。

- 屏 1：点 SL-031 / SL-018 / SL-045，尾迹、卡片、新鲜度会跟着切换；SL-045 是延迟态。
- 屏 2：拖滑块或点播放，回放头会沿真实采样点移动；1× / 2× / 4× / 8× 可切；可信/原始可切，跳首尾、跟随/全图保留。
- 屏 3：设备详情里的“上报配置”卡是新增入口。
- 屏 4：切固定/双时段、点档位，续航会实时重算；点“下发配置”弹确认层，确认后出现逐台回执。

## 二、四屏对应关系

| 屏 | 解决的问题 | 关键内容 |
|---|---|---|
| 1 牧场地图 | 30 分钟一个点也看得出在动 | 选中牲畜尾迹、最后定位、近 6 小时移动距离、本周期步数、按周期判断的新鲜度 |
| 2 移动轨迹 | 全屏页替换旧弹层，看完整轨迹与回放 | 近6小时 / 最近24小时 / 最近7天 / 最近30天 / 自定义日期；可信/原始、跳首尾、1/2/4/8 倍速、跟随/全图；点数/距离/活动范围 |
| 3 设备详情 | 找到配置入口 | 当前模式/间隔/预计续航/最近下发，配置历史 |
| 4 上报配置 | 安全地改周期 | 固定周期或双时段、续航估算、应用范围、二次确认、离线排队与回执 |

## 三、复用的既有界面文案

- 设备详情页标题：`deviceDetailTitle` = 「设备详情」
- 轨迹页标题：`livestockTrajectoryTitle` = 「移动轨迹」
- 牧场底部 sheet：`ranchTabOverview` / `ranchTabFence` / `ranchTabAlerts` = 「概览」「围栏」「告警」
- 通用按钮：`commonCancel` / `commonConfirm` = 「取消」「确认」
- 轨迹范围：`livestockTrajectoryRange24h` / `livestockTrajectoryRange7d` / `livestockTrajectoryRange30d` / `livestockTrajectoryRangeCustom` = 「最近24小时」「最近7天」「最近30天」「自定义日期」

原型新增的“尾迹/本周期步数/上报配置/双时段”等文案尚未入 arb，原型末尾已列出建议键名，不冒充现有界面文案。

## 四、关键代码事实

- 0x39 运行配置当前被跳过：`smart-livestock-server/src/main/java/com/smartlivestock/iot/domain/service/TrackerPayloadDecoder.java:42`
- 位置新鲜度固定 120 / 600 秒：`smart-livestock-server/src/main/java/com/smartlivestock/ranch/application/signal/SignalQueryService.java:485`
- 客户端同一口径：`Mobile/mobile_app/lib/core/sync/signal_models.dart:288`
- STALE 标记透明度 0.45：`Mobile/mobile_app/lib/features/ranch/presentation/widgets/livestock_map_marker.dart:28`
- 轨迹入口在牲畜详情弹层，地图本身没有尾迹：`Mobile/mobile_app/lib/features/pages/ranch_page.dart:1910`

## 五、需要拍板的六件事

1. 地图尾迹默认窗口：推荐 6 小时（12 个点，清爽）；24 小时只放轨迹页。
2. 新鲜度口径：推荐按设备上报周期的 1.5× / 3× 动态计算，替代固定 120 / 600 秒。
3. 配置权限：推荐 owner + 平台管理员可改，worker 只读。
4. 批量范围：推荐单设备 + 同草场 12 台；全场所有追踪器（按实际设备数，不是 128 头存栏）另开批量配置工单（审批/分批/回滚）。
5. 下发语义：推荐“排队 + 逐台回执 + 24 小时超时告警”；失败重试二期做。
6. 下行通道未打通时：推荐只读展示 + 配置单（参数/二维码），不做可点的假下发。

## 六、下一步

屏 2 已按 B 定为全屏页替换旧弹层，5 个用户入口 + 设备轨迹共用，不保留两套。
用户确认六项默认值后，按 feature 流程出 spec 与 plan；编码需另行批准。第 3 项若不做 LoRaWAN 下行，则按第 6 条退化为只读 + 配置单，原型四屏仍可用于第 2 项。
